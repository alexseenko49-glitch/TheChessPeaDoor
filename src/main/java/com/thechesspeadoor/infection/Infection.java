package com.thechesspeadoor.infection;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterArmEntity;
import com.thechesspeadoor.entity.companion.CompanionKnightEntity;
import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModDamageTypes;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * v3 Chess Infection rules (ARCHITECTURE.md section 24), server side:
 * <ul>
 *   <li>which blocks are infected / what they turn into ({@link #infectedFormOf}, {@link #cleansedFormOf});</li>
 *   <li>the lethal zone: one cheap column check per player every 5 ticks and per living mob near an active crystal
 *       core every 20 ticks (never per block). The {@code thechesspeadoor:chess_infection} damage bypasses
 *       invulnerability (creative), armour, resistance, effects and enchantments (damage-type tags);</li>
 *   <li>a registry of the crystal cores that ticked recently (per dimension), used for mob checks and spawning.</li>
 * </ul>
 */
public final class Infection {
    /** Damage per hit; players are hit every 10 ticks (6 HP/s: a creative player with Resistance V dies in ~3.5 s). */
    public static final float PLAYER_DAMAGE = 3.0F;
    /** Mobs are checked every 20 ticks, so they take more per hit. */
    public static final float MOB_DAMAGE = 5.0F;
    /** Radius (blocks) around an active core in which mobs are checked. */
    public static final int MOB_CHECK_RADIUS = 56;
    /** Air above an infected block that still counts as "standing in it". */
    public static final int AIR_ABOVE = 2;

    /** dimension -> core position (as long) -> server tick it last ticked. */
    private static final Map<ResourceKey<Level>, Map<Long, Integer>> ACTIVE_CORES = new HashMap<>();
    /** Consecutive damage ticks per player standing in the infection. */
    private static final Map<java.util.UUID, Integer> EXPOSURE = new HashMap<>();

    private Infection() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Infection::tick);
    }

    // ------------------------------------------------------------------ block rules

    public static boolean isInfected(BlockState state) {
        return state.is(ModBlocks.INFECTED_GROUND) || state.is(ModBlocks.INFECTED_STONE)
                || state.is(ModBlocks.CHESS_CRYSTAL) || state.is(ModBlocks.CHESS_CRYSTAL_CORE);
    }

    /** What {@code state} becomes when the infection reaches it, or null if it resists (glue, ores, wood, ...). */
    @org.jetbrains.annotations.Nullable
    public static BlockState infectedFormOf(BlockState state) {
        if (state.is(ModBlocks.CHESS_GLUE) || isInfected(state) || state.hasBlockEntity()) return null;
        if (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND)) {
            return ModBlocks.INFECTED_GROUND.defaultBlockState();
        }
        if (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)) {
            return ModBlocks.INFECTED_STONE.defaultBlockState();
        }
        return null;
    }

    /** What a Chess Cannon shot turns {@code state} into, or null if it is not cleansable. */
    @org.jetbrains.annotations.Nullable
    public static BlockState cleansedFormOf(BlockState state) {
        if (state.is(ModBlocks.INFECTED_GROUND)) return Blocks.DIRT.defaultBlockState();
        if (state.is(ModBlocks.INFECTED_STONE)) return Blocks.STONE.defaultBlockState();
        return null;
    }

    /** Converts {@code pos} (if infectable) and clears a plant growing on it. */
    public static boolean infect(ServerLevel level, BlockPos pos) {
        BlockState next = infectedFormOf(level.getBlockState(pos));
        if (next == null) return false;
        level.setBlock(pos, next, Block.UPDATE_ALL);
        BlockPos above = pos.above();
        BlockState up = level.getBlockState(above);
        if (!up.isAir() && up.canBeReplaced() && up.getFluidState().isEmpty()) {
            level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        return true;
    }

    /** Cleanses every infected block within {@code radius} of {@code center}; returns how many. */
    public static int cleanse(ServerLevel level, BlockPos center, double radius) {
        int r = (int) Math.ceil(radius);
        double r2 = radius * radius;
        int n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) continue;
                    p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(p)) continue;
                    BlockState clean = cleansedFormOf(level.getBlockState(p));
                    if (clean == null) continue;
                    level.setBlock(p, clean, Block.UPDATE_ALL);
                    n++;
                    if (level.random.nextInt(3) == 0) {
                        level.sendParticles(ModParticles.CANNON_LIGHT, p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 2,
                                0.3, 0.1, 0.3, 0.02);
                    }
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ entities

    /** Chess creatures belong to the infection and are immune to it. */
    public static boolean isImmune(Entity e) {
        if (e instanceof ServerPlayer p) return p.isSpectator();
        return e instanceof AbstractChessPieceEntity || e instanceof ChessMonsterEntity || e instanceof MonsterArmEntity
                || e instanceof CompanionKnightEntity || e instanceof DiamondBirdEntity || e instanceof ChessSpiderEntity;
    }

    /** Is {@code e} standing on / inside infected blocks (or at most {@link #AIR_ABOVE} blocks of air above them)? */
    public static boolean isInInfection(Entity e) {
        Level level = e.level();
        AABB box = e.getBoundingBox();
        // centre first, then the four bottom corners (an entity on an edge still touches the block)
        if (columnInfected(level, e.getX(), box.minY, e.getZ())) return true;
        double i = 0.001;
        return columnInfected(level, box.minX + i, box.minY, box.minZ + i) || columnInfected(level, box.maxX - i, box.minY, box.minZ + i)
                || columnInfected(level, box.minX + i, box.minY, box.maxZ - i) || columnInfected(level, box.maxX - i, box.minY, box.maxZ - i);
    }

    private static boolean columnInfected(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Math.floor(x), Math.floor(y + 0.01), Math.floor(z));
        // the block the feet are in (and the one at head height for entities inside infected blocks)
        for (int dy = 0; dy <= AIR_ABOVE + 1; dy++) {
            BlockState s = level.getBlockState(p);
            if (isInfected(s)) return true;
            if (dy > 0 && !s.getCollisionShape(level, p).isEmpty()) return false;
            p.move(0, -1, 0);
        }
        return false;
    }

    public static DamageSource damageSource(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.CHESS_INFECTION));
    }

    /** Hurts {@code e} with infection damage, ignoring the hurt cooldown (the damage tags do the rest). */
    public static void hurt(ServerLevel level, LivingEntity e, float amount) {
        e.invulnerableTime = 0;
        if (e.hurtServer(level, damageSource(level), amount)) {
            level.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.INFECTION_HURT, SoundSource.HOSTILE, 0.7F,
                    0.9F + level.random.nextFloat() * 0.2F);
            level.sendParticles(ModParticles.INFECTION_SPORE, e.getX(), e.getY() + 0.3, e.getZ(), 6, e.getBbWidth() * 0.4, 0.2,
                    e.getBbWidth() * 0.4, 0.02);
        }
    }

    // ------------------------------------------------------------------ active cores

    public static void markCoreActive(ServerLevel level, BlockPos pos) {
        ACTIVE_CORES.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(pos.asLong(), level.getServer().getTickCount());
    }

    public static void removeCore(ServerLevel level, BlockPos pos) {
        Map<Long, Integer> m = ACTIVE_CORES.get(level.dimension());
        if (m != null) m.remove(pos.asLong());
    }

    /** Cores of {@code level} that ticked within the last 5 seconds. */
    public static List<BlockPos> activeCores(ServerLevel level) {
        Map<Long, Integer> m = ACTIVE_CORES.get(level.dimension());
        if (m == null || m.isEmpty()) return List.of();
        List<BlockPos> out = new ArrayList<>(m.size());
        for (long l : m.keySet()) out.add(BlockPos.of(l));
        return out;
    }

    /** Distance to the nearest active core of {@code level} (horizontal), or {@code Double.MAX_VALUE}. */
    public static double nearestCoreDistance(ServerLevel level, double x, double z) {
        double best = Double.MAX_VALUE;
        for (BlockPos c : activeCores(level)) {
            double dx = c.getX() + 0.5 - x, dz = c.getZ() + 0.5 - z;
            best = Math.min(best, Math.sqrt(dx * dx + dz * dz));
        }
        return best;
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (now % 5 == 0) {
            boolean damageTick = now % 10 == 0;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!p.isAlive() || p.isSpectator()) continue;
                if (!damageTick) continue;
                if (isInInfection(p)) {
                    // escalating: the longer you stay, the faster it eats you, so even Regeneration V cannot outheal it
                    int n = EXPOSURE.merge(p.getUUID(), 1, Integer::sum);
                    hurt(p.level(), p, Math.min(40.0F, PLAYER_DAMAGE + 2.0F * (n - 1)));
                } else {
                    EXPOSURE.remove(p.getUUID());
                }
            }
        }
        if (now % 20 == 0) {
            for (ServerLevel level : server.getAllLevels()) {
                Map<Long, Integer> cores = ACTIVE_CORES.get(level.dimension());
                if (cores == null || cores.isEmpty()) continue;
                for (Iterator<Map.Entry<Long, Integer>> it = cores.entrySet().iterator(); it.hasNext(); ) {
                    Map.Entry<Long, Integer> en = it.next();
                    if (now - en.getValue() > 100) it.remove();
                }
                for (long l : new ArrayList<>(cores.keySet())) {
                    BlockPos c = BlockPos.of(l);
                    AABB box = new AABB(c).inflate(MOB_CHECK_RADIUS, 40, MOB_CHECK_RADIUS);
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                            le -> le.isAlive() && !(le instanceof ServerPlayer) && !isImmune(le))) {
                        if (isInInfection(e)) hurt(level, e, MOB_DAMAGE);
                    }
                }
            }
        }
    }

    static void debug(String msg) {
        TheChessPeaDoor.LOGGER.debug("[infection] {}", msg);
    }
}
