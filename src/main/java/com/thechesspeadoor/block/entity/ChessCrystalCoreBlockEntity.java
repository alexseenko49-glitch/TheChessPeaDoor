package com.thechesspeadoor.block.entity;

import com.mojang.serialization.Codec;
import com.thechesspeadoor.infection.Infection;
import com.thechesspeadoor.infection.MinerSpawning;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * v3 crystal core (ARCHITECTURE.md section 24): drives the infection's spread outward along the surface.
 *
 * <p>Server-cheap and persistent: the core keeps a bounded <em>frontier</em> of infected surface blocks. Every
 * {@link #SPREAD_INTERVAL} ticks it picks one frontier block and tries its four horizontal neighbours (2D adjacency,
 * up to two blocks up/down): the first exposed infectable block becomes infected and joins the frontier. A frontier
 * block with no infectable neighbour left is dropped. Never beyond {@link #MAX_RADIUS} blocks, never in unloaded
 * chunks, never through {@code chess_glue} (glue is not infectable, and a block covered by glue is protected), so a
 * ring of glue stops it. {@link #HITS_TO_DESTROY} Chess Cannon hits destroy the core.
 */
public class ChessCrystalCoreBlockEntity extends BlockEntity {
    public static final int MAX_RADIUS = 48;
    /** One conversion attempt every 7 ticks (~3 per second). */
    public static final int SPREAD_INTERVAL = 7;
    public static final int MAX_FRONTIER = 512;
    public static final int HITS_TO_DESTROY = 6;
    /** Frontier blocks examined per spread step (cheap reads; at most one conversion per step). */
    public static final int ATTEMPTS = 6;

    /** Client: core positions seen recently (for the hum ambience). Client thread only. */
    public static final Map<BlockPos, Long> CLIENT_CORES = new HashMap<>();

    private final List<Long> frontier = new ArrayList<>();
    /** Mine tunnel points where miners may appear (set by the crystal builder). */
    private final List<Long> minePoints = new ArrayList<>();
    private int hits;
    private int converted;
    /** Farthest conversion so far (horizontal blocks from the core). */
    private int maxRadius;
    private int age;

    public ChessCrystalCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CHESS_CRYSTAL_CORE_BLOCK_ENTITY, pos, state);
    }

    public int hits() {
        return hits;
    }

    public int converted() {
        return converted;
    }

    public int maxRadius() {
        return maxRadius;
    }

    public int frontierSize() {
        return frontier.size();
    }

    public List<BlockPos> minePoints() {
        List<BlockPos> out = new ArrayList<>(minePoints.size());
        for (long l : minePoints) out.add(BlockPos.of(l));
        return out;
    }

    public void addMinePoint(BlockPos p) {
        if (minePoints.size() < 64) minePoints.add(p.asLong());
        setChanged();
    }

    // ------------------------------------------------------------------ ticking

    public static void clientTick(Level level, BlockPos pos, BlockState state, ChessCrystalCoreBlockEntity be) {
        if ((level.getGameTime() + pos.hashCode()) % 20 == 0) CLIENT_CORES.put(pos.immutable(), level.getGameTime());
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChessCrystalCoreBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        be.age++;
        if (be.age % 20 == 1) Infection.markCoreActive(sl, pos);
        if (com.thechesspeadoor.config.ModConfig.get().infectionSpreadEnabled) {
            int interval = com.thechesspeadoor.extreme.ExtremeMode.isOn(sl)
                    ? Math.max(1, SPREAD_INTERVAL / com.thechesspeadoor.extreme.ExtremeMode.INFECTION_FACTOR) : SPREAD_INTERVAL;
            if (be.age % interval == 0) be.spreadStep(sl);
            // the frontier ran dry (cleansed, chunks unloaded, everything nearby infected): look for the edge again
            if (be.age % 40 == 0 && be.frontier.size() < 8) be.seedRing(sl);
        }
        if (be.age % 200 == 0) MinerSpawning.coreTick(sl, be);
    }

    /** One conversion at most; up to {@link #ATTEMPTS} frontier blocks are examined (a few block reads each). */
    private void spreadStep(ServerLevel level) {
        if (frontier.isEmpty()) {
            seed(level);
            return;
        }
        for (int i = 0; i < ATTEMPTS && !frontier.isEmpty(); i++) {
            if (tryFrontier(level)) return;
        }
    }

    /** Tournament pick (the farther of two random frontier blocks), then try to grow from it. */
    private boolean tryFrontier(ServerLevel level) {
        int idx = level.random.nextInt(frontier.size());
        int other = level.random.nextInt(frontier.size());
        if (horizontalDistance(BlockPos.of(frontier.get(other))) > horizontalDistance(BlockPos.of(frontier.get(idx)))) idx = other;
        BlockPos from = BlockPos.of(frontier.get(idx));
        if (!level.isLoaded(from)) return false;
        if (!Infection.isInfected(level.getBlockState(from))) {
            // cleansed: forget it
            removeFrontier(idx);
            return false;
        }
        boolean pending = false;
        BlockPos outward = null;
        double fromDist = horizontalDistance(from);
        List<Direction> dirs = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        java.util.Collections.shuffle(dirs, new java.util.Random(level.random.nextLong()));
        for (Direction d : dirs) {
            BlockPos col = from.relative(d);
            if (horizontalDistance(col) > MAX_RADIUS) continue;
            if (!level.isLoaded(col)) {
                pending = true;
                continue;
            }
            BlockPos top = exposedTop(level, col, from.getY());
            if (top == null) continue;
            BlockState s = level.getBlockState(top);
            if (Infection.isInfected(s)) {
                // already infected: walk outward through it toward the edge
                if (outward == null && horizontalDistance(top) > fromDist && !frontier.contains(top.asLong())) outward = top;
                continue;
            }
            if (level.getBlockState(top.above()).is(ModBlocks.CHESS_GLUE)) continue;
            if (Infection.infect(level, top)) {
                onInfected(level, top);
                return true;
            }
        }
        if (!pending) removeFrontier(idx);
        if (outward != null) addFrontier(level, outward);
        return false;
    }

    private void onInfected(ServerLevel level, BlockPos target) {
        addFrontier(level, target);
        converted++;
        maxRadius = Math.max(maxRadius, (int) Math.ceil(horizontalDistance(target)));
        setChanged();
        if (level.random.nextInt(5) == 0) {
            level.playSound(null, target, ModSounds.INFECTION_SPREAD, SoundSource.BLOCKS, 0.5F, 0.8F + level.random.nextFloat() * 0.4F);
        }
        if (level.random.nextInt(2) == 0) {
            level.sendParticles(ModParticles.INFECTION_SPORE, target.getX() + 0.5, target.getY() + 1.05, target.getZ() + 0.5,
                    3, 0.3, 0.05, 0.3, 0.01);
        }
    }

    /**
     * The surface block of column {@code col} within two blocks of {@code y}: the highest solid block whose top is
     * open (not under a full block or a fluid). Plants and air are skipped.
     */
    @org.jetbrains.annotations.Nullable
    private static BlockPos exposedTop(ServerLevel level, BlockPos col, int y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy >= -2; dy--) {
            p.set(col.getX(), y + dy, col.getZ());
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty()) continue;
            BlockState above = level.getBlockState(p.above());
            if (above.isSolidRender() || !above.getFluidState().isEmpty()) return null;
            return p.immutable();
        }
        return null;
    }

    /** Starts the spread from the core's surroundings. */
    private void seed(ServerLevel level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -3; dy <= 1; dy++) {
                    p.set(worldPosition.getX() + dx, worldPosition.getY() + dy, worldPosition.getZ() + dz);
                    if (!level.isLoaded(p)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.is(ModBlocks.INFECTED_GROUND) || s.is(ModBlocks.INFECTED_STONE)) {
                        if (!level.getBlockState(p.above()).isSolidRender()) addFrontier(level, p.immutable());
                    }
                }
            }
        }
        if (!frontier.isEmpty()) return;
        // nothing infected yet: infect the ground right next to the core
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos t = exposedTop(level, worldPosition.relative(d), worldPosition.getY() - 1);
            if (t != null && !level.getBlockState(t.above()).is(ModBlocks.CHESS_GLUE) && Infection.infect(level, t)) {
                onInfected(level, t);
                return;
            }
        }
    }

    /** Samples the ring at the current infection radius for exposed infected blocks to continue from. */
    private void seedRing(ServerLevel level) {
        int r0 = Math.max(4, Math.min(MAX_RADIUS, maxRadius));
        for (int i = 0; i < 16 && frontier.size() < 32; i++) {
            double a = level.random.nextDouble() * Math.PI * 2.0;
            int r = Math.max(2, r0 - level.random.nextInt(4));
            int x = worldPosition.getX() + (int) Math.round(Math.cos(a) * r);
            int z = worldPosition.getZ() + (int) Math.round(Math.sin(a) * r);
            BlockPos col = new BlockPos(x, worldPosition.getY(), z);
            if (!level.isLoaded(col)) continue;
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            BlockPos top = new BlockPos(x, y, z);
            if (Infection.isInfected(level.getBlockState(top)) && !frontier.contains(top.asLong())) addFrontier(level, top);
        }
    }

    private void addFrontier(ServerLevel level, BlockPos p) {
        long l = p.asLong();
        if (frontier.size() >= MAX_FRONTIER) {
            frontier.set(level.random.nextInt(frontier.size()), l);
        } else {
            frontier.add(l);
        }
    }

    private void removeFrontier(int idx) {
        int last = frontier.size() - 1;
        frontier.set(idx, frontier.get(last));
        frontier.remove(last);
        setChanged();
    }

    private double horizontalDistance(BlockPos p) {
        double dx = p.getX() - worldPosition.getX(), dz = p.getZ() - worldPosition.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ------------------------------------------------------------------ Chess Cannon

    /** A cannon shot hit the core: crack it; after {@link #HITS_TO_DESTROY} hits it shatters (the spread stops). */
    public void onCannonHit(ServerLevel level) {
        hits++;
        setChanged();
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.5, z = worldPosition.getZ() + 0.5;
        level.sendParticles(ModParticles.CHESS_SHARD, x, y, z, 20, 0.5, 0.5, 0.5, 0.15);
        level.playSound(null, worldPosition, ModSounds.CRYSTAL_HUM, SoundSource.BLOCKS, 1.5F, 0.5F + hits * 0.1F);
        if (hits >= HITS_TO_DESTROY) {
            level.sendParticles(ModParticles.CANNON_LIGHT, x, y, z, 60, 1.0, 1.0, 1.0, 0.3);
            level.sendParticles(ModParticles.INFECTION_SPORE, x, y, z, 80, 1.5, 1.5, 1.5, 0.1);
            level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0F, 0.5F);
            level.playSound(null, worldPosition, ModSounds.MONSTER_SCREAM, SoundSource.HOSTILE, 1.2F, 1.6F);
            Infection.removeCore(level, worldPosition);
            level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            ItemEntity drop = new ItemEntity(level, x, y, z, new ItemStack(ModBlocks.CHESS_CRYSTAL.asItem(), 4));
            level.addFreshEntity(drop);
        }
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Frontier", Codec.LONG.listOf(), List.copyOf(frontier));
        output.store("MinePoints", Codec.LONG.listOf(), List.copyOf(minePoints));
        output.putInt("Hits", hits);
        output.putInt("Converted", converted);
        output.putInt("MaxRadius", maxRadius);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        frontier.clear();
        input.read("Frontier", Codec.LONG.listOf()).ifPresent(frontier::addAll);
        minePoints.clear();
        input.read("MinePoints", Codec.LONG.listOf()).ifPresent(minePoints::addAll);
        hits = input.getIntOr("Hits", 0);
        converted = input.getIntOr("Converted", 0);
        maxRadius = input.getIntOr("MaxRadius", 0);
    }
}
