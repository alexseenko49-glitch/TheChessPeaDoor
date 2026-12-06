package com.thechesspeadoor.infection;

import com.thechesspeadoor.block.entity.ChessCrystalCoreBlockEntity;
import com.thechesspeadoor.item.LabDocuments;
import com.thechesspeadoor.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a chess crystal (ARCHITECTURE.md section 24) block by block: the crystal cluster around the
 * {@code chess_crystal_core} on the surface, an infected patch around it, and the infected mine below (ladder shaft,
 * a square ring of tunnels with four spokes, a few 1x2 side drifts, a central chamber with the miners' chest).
 * Used by the natural structure (once per generated chunk, clipped) and by {@code /chesspeadoor crystal} (unclipped).
 * Everything is relative to the centre column (x0, z0) and the surface height {@code y0} there; the layout depends
 * only on the centre, so every chunk computes the same mine points.
 */
public final class CrystalBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Half size of the tunnel ring. */
    public static final int RING = 12;
    /** Mine floor depth under the surface. */
    public static final int DEPTH = 14;
    /** Horizontal half extent of everything the builder touches. */
    public static final int EXTENT = RING + 6;
    public static final int SPIKE_TOP = 13;

    private final ServerLevelAccessor level;
    private final BlockPos c;
    private final int y0;
    private final int mineY;
    private final BoundingBox clip;
    private final RandomSource random;
    private final net.minecraft.world.level.levelgen.Heightmap.Types surfaceType;

    /**
     * @param center   centre column at the surface (y = the surface block's y)
     * @param worldgen called from structure generation (uses the world-gen heightmap)
     */
    public CrystalBuilder(ServerLevelAccessor level, BlockPos center, BoundingBox clip, boolean worldgen) {
        this.level = level;
        this.surfaceType = worldgen ? net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG
                : net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        this.c = center.immutable();
        this.y0 = center.getY();
        this.mineY = Math.max(level.getMinY() + 6, y0 - DEPTH);
        this.clip = clip;
        this.random = RandomSource.create(center.asLong() ^ 0xC4E55L);
    }

    public static BoundingBox boundingBox(BlockPos center) {
        return new BoundingBox(center.getX() - EXTENT, center.getY() - DEPTH - 3, center.getZ() - EXTENT,
                center.getX() + EXTENT, center.getY() + SPIKE_TOP + 2, center.getZ() + EXTENT);
    }

    public BlockPos corePos() {
        return c.above();
    }

    // ------------------------------------------------------------------ primitives

    private boolean inside(BlockPos p) {
        return clip.isInside(p);
    }

    private void set(BlockPos p, BlockState s) {
        if (inside(p)) level.setBlock(p, s, FLAGS);
    }

    private BlockPos rel(int dx, int y, int dz) {
        return new BlockPos(c.getX() + dx, y, c.getZ() + dz);
    }

    /** Replaces a solid/fluid block of the mine shell with infected stone (air stays air). */
    private void shell(BlockPos p) {
        if (!inside(p)) return;
        BlockState s = level.getBlockState(p);
        if (s.isAir() || s.is(ModBlocks.INFECTED_STONE) || s.is(Blocks.LADDER) || s.is(ModBlocks.CHESS_CRYSTAL_CORE)
                || s.hasBlockEntity() || s.is(Blocks.BEDROCK)) return;
        if (!s.getFluidState().isEmpty() || s.isSolidRender() || s.canBeReplaced()) {
            level.setBlock(p, ModBlocks.INFECTED_STONE.defaultBlockState(), FLAGS);
        }
    }

    // ------------------------------------------------------------------ build

    public void build() {
        mine();
        surface();
        cluster();
    }

    /** All points of the mine where miners may appear (tunnel floors, y = standing height). */
    public List<BlockPos> minePoints() {
        List<BlockPos> out = new ArrayList<>();
        for (int i = -RING; i <= RING; i += 6) {
            out.add(rel(i, mineY + 1, -RING));
            out.add(rel(i, mineY + 1, RING));
            out.add(rel(-RING, mineY + 1, i));
            out.add(rel(RING, mineY + 1, i));
        }
        for (int i = 6; i < RING; i += 6) {
            out.add(rel(i, mineY + 1, 0));
            out.add(rel(-i, mineY + 1, 0));
            out.add(rel(0, mineY + 1, i));
            out.add(rel(0, mineY + 1, -i));
        }
        return out;
    }

    private void mine() {
        // the square ring (3 wide x 3 high) and the four spokes to the central chamber
        for (int i = -RING; i <= RING; i++) {
            tunnelSlice(i, -RING, true);
            tunnelSlice(i, RING, true);
            tunnelSlice(-RING, i, false);
            tunnelSlice(RING, i, false);
        }
        for (int i = 4; i < RING; i++) {
            tunnelSlice(i, 0, true);
            tunnelSlice(-i, 0, true);
            tunnelSlice(0, i, false);
            tunnelSlice(0, -i, false);
        }
        // 1x2 drifts (where copper bishops crash into barricades)
        drift(RING + 1, -RING + 4, 1, 0, 7);
        drift(-RING - 1, RING - 4, -1, 0, 7);
        drift(4, RING + 1, 0, 1, 6);
        drift(-6, -RING - 1, 0, -1, 6);
        // central chamber 7x7x4 under the crystal
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int y = mineY; y <= mineY + 5; y++) {
                    BlockPos p = rel(dx, y, dz);
                    boolean edge = Math.abs(dx) == 4 || Math.abs(dz) == 4 || y == mineY || y == mineY + 5;
                    if (edge) {
                        if (y == mineY && Math.abs(dx) < 4 && Math.abs(dz) < 4) {
                            set(p, floorBlock(p));
                        } else if (!isTunnel(dx, dz) || y == mineY || y == mineY + 5) {
                            set(p, ModBlocks.INFECTED_STONE.defaultBlockState());
                        }
                    } else {
                        set(p, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        // crystals growing from the chamber ceiling and floor
        set(rel(-3, mineY + 4, -3), ModBlocks.CHESS_CRYSTAL.defaultBlockState());
        set(rel(3, mineY + 4, 3), ModBlocks.CHESS_CRYSTAL.defaultBlockState());
        set(rel(3, mineY + 1, -3), ModBlocks.CHESS_CRYSTAL.defaultBlockState());
        set(rel(-3, mineY + 4, 2), ModBlocks.CHESS_CRYSTAL.defaultBlockState());
        // the miners' chest with the lore
        BlockPos chestPos = rel(-3, mineY + 1, 3);
        if (inside(chestPos)) {
            level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), FLAGS);
            if (level.getBlockEntity(chestPos) instanceof BaseContainerBlockEntity chest) {
                chest.setItem(4, LabDocuments.create(LabDocuments.INFECTION_REPORT));
                chest.setItem(13, LabDocuments.create(LabDocuments.MINER_DIARY));
                chest.setItem(0, new ItemStack(Items.TORCH, 6 + random.nextInt(8)));
                chest.setItem(8, new ItemStack(ModBlocks.CHESS_GLUE.asItem(), 8 + random.nextInt(9)));
                chest.setItem(18, new ItemStack(Items.IRON_PICKAXE));
                chest.setItem(22, new ItemStack(Items.BREAD, 3));
                chest.setItem(26, new ItemStack(Items.DIAMOND, 1 + random.nextInt(3)));
            }
        }
        BlockPos lantern = rel(0, mineY + 4, 0);
        set(lantern, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        // entrance shaft from the surface (east of the crystal) down to the ring
        int sx = RING, sz = -RING + 2;
        if (!clip.intersects(c.getX() + sx - 1, c.getZ() + sz - 1, c.getX() + sx + 1, c.getZ() + sz + 2)) return;
        int top = surfaceY(sx, sz);
        for (int y = mineY + 1; y <= top + 1; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 2; dz++) {
                    BlockPos p = rel(sx + dx, y, sz + dz);
                    if (dx == 0 && dz == 0 || dx == 0 && dz == 1) {
                        if (y > mineY + 3) set(p, Blocks.AIR.defaultBlockState());
                    } else if (y > mineY + 3) {
                        shell(p);
                    }
                }
            }
        }
        for (int y = mineY + 4; y <= top; y++) {
            set(rel(sx, y, sz), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
    }

    /**
     * Mine floors: worn cobbled deepslate with infected patches (~30 %, deterministic per position) - walls and
     * ceilings are infected, so the mine is dangerous but walkable; a Chess Cannon shot cleans a path.
     */
    private static BlockState floorBlock(BlockPos p) {
        long h = net.minecraft.util.Mth.getSeed(p.getX(), p.getY(), p.getZ());
        return Math.floorMod(h >>> 16, 10) < 3 ? ModBlocks.INFECTED_STONE.defaultBlockState() : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    }

    private boolean isTunnel(int dx, int dz) {
        return Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
    }

    /** One 3-wide x 3-high cross-section of a tunnel at column (x, z) running along X ({@code alongX}) or Z. */
    private void tunnelSlice(int x, int z, boolean alongX) {
        for (int w = -2; w <= 2; w++) {
            for (int y = mineY; y <= mineY + 4; y++) {
                int dx = alongX ? x : x + w, dz = alongX ? z + w : z;
                BlockPos p = rel(dx, y, dz);
                boolean wall = Math.abs(w) == 2 || y == mineY || y == mineY + 4;
                if (y == mineY && Math.abs(w) < 2) {
                    set(p, floorBlock(p));
                } else if (wall) {
                    shell(p);
                } else {
                    set(p, Blocks.AIR.defaultBlockState());
                }
            }
        }
        int along = alongX ? x : z;
        // timber supports every 5 blocks, rails down the middle, rare lanterns
        if (Math.floorMod(along, 5) == 0) {
            for (int w = -1; w <= 1; w += 2) {
                for (int y = mineY + 1; y <= mineY + 2; y++) {
                    set(rel(alongX ? x : x + w, y, alongX ? z + w : z), Blocks.OAK_FENCE.defaultBlockState());
                }
            }
            for (int w = -1; w <= 1; w++) set(rel(alongX ? x : x + w, mineY + 3, alongX ? z + w : z), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        } else if (random.nextInt(3) != 0) {
            set(rel(x, mineY + 1, z), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
                    alongX ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH));
        }
        if (Math.floorMod(along, 15) == 7) {
            set(rel(x, mineY + 3, z), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        }
    }

    /** A 1-wide x 2-high drift from (x, z) in direction (sx, sz). */
    private void drift(int x, int z, int sx, int sz, int length) {
        for (int i = 0; i < length; i++) {
            int px = x + sx * i, pz = z + sz * i;
            for (int w = -1; w <= 1; w++) {
                for (int y = mineY; y <= mineY + 3; y++) {
                    int dx = px + (sx == 0 ? w : 0), dz = pz + (sz == 0 ? w : 0);
                    BlockPos p = rel(dx, y, dz);
                    if (w == 0 && (y == mineY + 1 || y == mineY + 2)) {
                        set(p, Blocks.AIR.defaultBlockState());
                    } else if (w == 0 && y == mineY) {
                        set(p, floorBlock(p));
                    } else {
                        shell(p);
                    }
                }
            }
        }
    }

    private int surfaceY(int dx, int dz) {
        BlockPos p = rel(dx, 0, dz);
        return level.getHeight(surfaceType, p.getX(), p.getZ()) - 1;
    }

    private void surface() {
        // the infected patch: radius ~9, ragged edge
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) + random.nextDouble() * 2.0;
                if (d > 10.0) continue;
                BlockPos col = rel(dx, 0, dz);
                if (!inside(new BlockPos(col.getX(), y0, col.getZ()))) continue;
                int sy = surfaceY(dx, dz);
                for (int y = sy; y >= sy - 2; y--) {
                    BlockPos p = new BlockPos(col.getX(), y, col.getZ());
                    BlockState s = level.getBlockState(p);
                    BlockState inf = Infection.infectedFormOf(s);
                    if (inf != null) {
                        level.setBlock(p, inf, FLAGS);
                        BlockState up = level.getBlockState(p.above());
                        if (!up.isAir() && up.canBeReplaced() && up.getFluidState().isEmpty()) {
                            level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), FLAGS);
                        }
                        break;
                    }
                    if (!s.isAir() && !s.canBeReplaced()) break;
                }
            }
        }
    }

    private void cluster() {
        BlockPos core = corePos();
        BlockState crystal = ModBlocks.CHESS_CRYSTAL.defaultBlockState();
        // a pedestal of infected stone under the core
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > 3) continue;
                for (int y = y0 - 2; y <= y0; y++) set(rel(dx, y, dz), ModBlocks.INFECTED_STONE.defaultBlockState());
                for (int y = y0 + 1; y <= y0 + 3; y++) set(rel(dx, y, dz), Blocks.AIR.defaultBlockState());
            }
        }
        // the core, half encased: the north face stays open (a cannon can reach it)
        if (inside(core)) {
            level.setBlock(core, ModBlocks.CHESS_CRYSTAL_CORE.defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(core) instanceof ChessCrystalCoreBlockEntity be) {
                for (BlockPos p : minePoints()) be.addMinePoint(p);
            }
        }
        set(core.east(), crystal);
        set(core.west(), crystal);
        set(core.south(), crystal);
        set(core.above(), crystal);
        set(core.above().east(), crystal);
        set(core.above().south(), crystal);
        // spikes: straight lines leaning outwards from the base
        int spikes = 7 + random.nextInt(4);
        for (int i = 0; i < spikes; i++) {
            double a = (i + random.nextDouble() * 0.6) / spikes * Math.PI * 2.0;
            double lean = 0.25 + random.nextDouble() * 0.45;
            int len = 4 + random.nextInt(i % 3 == 0 ? 9 : 5);
            double bx = Math.cos(a) * (1.5 + random.nextDouble() * 2.0), bz = Math.sin(a) * (1.5 + random.nextDouble() * 2.0);
            for (int k = 0; k < len; k++) {
                int x = (int) Math.round(bx + Math.cos(a) * lean * k);
                int z = (int) Math.round(bz + Math.sin(a) * lean * k);
                BlockPos p = rel(x, y0 + 1 + k, z);
                if (p.equals(core) || (Math.abs(x) <= 0 && z == -1 && k <= 1)) continue;
                set(p, crystal);
                if (k < len / 3) {
                    set(p.east(), crystal);
                    set(p.south(), crystal);
                }
            }
        }
        // the open side in front of the core
        set(core.north(), Blocks.AIR.defaultBlockState());
        set(core.north().north(), Blocks.AIR.defaultBlockState());
        set(core.north().above(), Blocks.AIR.defaultBlockState());
    }
}
