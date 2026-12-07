package com.thechesspeadoor.world.structure;

import com.thechesspeadoor.entity.city.ChessCitizenEntity;
import com.thechesspeadoor.entity.city.RookGuardEntity;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.function.Consumer;

/**
 * Builds the v7 realm structures block by block (ARCHITECTURE.md sections 42 and 45), clipped to one chunk during world
 * generation or unclipped for {@code /chesspeadoor place}. Coordinates are relative to the origin (min x/z corner; y = 0
 * is the floor layer). Surface structures get a foundation down to the ground and the air above their footprint cleared;
 * the crypt is carved underground with a ladder shaft up to the surface.
 */
public final class RealmBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Tag of the black King guarding a castle's throne hall. */
    public static final String CASTLE_KING_TAG = "thechesspeadoor.castle_king";
    public static final int CRYPT_SHAFT_X = 16, CRYPT_SHAFT_Z = 1;
    /** City gate (inside), used by the guards' posts. */
    public static final int CITY_SIZE = 64;

    private final ServerLevelAccessor level;
    private final RealmStructures.Kind kind;
    private final BlockPos o;
    private final BoundingBox clip;
    private final int clearTop;
    private final int entranceTop;
    private final long seed;
    private final RandomSource random;

    public RealmBuilder(ServerLevelAccessor level, RealmStructures.Kind kind, BlockPos origin, BoundingBox clip, int clearTop, int entranceTop,
                        long seed) {
        this.level = level;
        this.kind = kind;
        this.o = origin.immutable();
        this.clip = clip;
        this.clearTop = clearTop;
        this.entranceTop = entranceTop;
        this.seed = seed;
        this.random = RandomSource.create(seed ^ origin.asLong() ^ clip.minX() * 341873128712L ^ clip.minZ() * 132897987541L);
    }

    public static int height(RealmStructures.Kind kind) {
        return switch (kind) {
            case BLACK_OUTPOST -> 18;
            case BLACK_CASTLE -> 16;
            case FALLEN_CRYPT -> 6;
            case TRIAN_SHRINE -> 8;
            case CHESS_CITY -> 15;
        };
    }

    public static BoundingBox boundingBox(RealmStructures.Kind kind, BlockPos origin, int clearTop, int entranceTop) {
        if (kind.underground) {
            return new BoundingBox(origin.getX() - 1, origin.getY() - 2, origin.getZ() - 2, origin.getX() + kind.sizeX,
                    Math.max(origin.getY() + 8, entranceTop + 6), origin.getZ() + kind.sizeZ);
        }
        int top = origin.getY() + Math.max(clearTop, height(kind)) + 2;
        return new BoundingBox(origin.getX() - 1, origin.getY() - 33, origin.getZ() - 1, origin.getX() + kind.sizeX, top,
                origin.getZ() + kind.sizeZ);
    }

    // ================================================================== primitives

    private BlockPos at(int x, int y, int z) {
        return o.offset(x, y, z);
    }

    private boolean inside(BlockPos p) {
        return clip.isInside(p);
    }

    /** Deterministic 0..1 noise per block (same in every chunk pass). */
    private double hash(int x, int y, int z, int salt) {
        long h = seed + x * 0x9E3779B97F4A7C15L + y * 0x632BE59BD9B4E019L + z * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    private void set(int x, int y, int z, BlockState s) {
        BlockPos p = at(x, y, z);
        if (inside(p)) level.setBlock(p, s, FLAGS);
    }

    private void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
    }

    private BlockState get(int x, int y, int z) {
        return level.getBlockState(at(x, y, z));
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                if (!columnInClip(x, z)) continue;
                for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) set(x, y, z, s);
            }
        }
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        fill(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
    }

    private void air(int x1, int y1, int z1, int x2, int y2, int z2) {
        fill(x1, y1, z1, x2, y2, z2, Blocks.AIR.defaultBlockState());
    }

    /** Hollow box: walls of {@code wall} (x1..x2, z1..z2, y1..y2), interior air. */
    private void shell(int x1, int y1, int z1, int x2, int y2, int z2, Block wall, double cracked, Block crackedBlock) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
                for (int y = y1; y <= y2; y++) {
                    if (edge) set(x, y, z, hash(x, y, z, 1) < cracked ? crackedBlock : wall);
                    else set(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    private boolean columnInClip(int x, int z) {
        BlockPos p = at(x, 0, z);
        return p.getX() >= clip.minX() && p.getX() <= clip.maxX() && p.getZ() >= clip.minZ() && p.getZ() <= clip.maxZ();
    }

    /** Fills air/fluids/plants under the floor (y=-1 down) of each column with {@code filler}, at most 32 deep. */
    private void foundation(int x1, int z1, int x2, int z2, BlockState filler) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                if (!columnInClip(x, z)) continue;
                for (int y = -1; y >= -32; y--) {
                    BlockPos p = at(x, y, z);
                    if (p.getY() <= level.getMinY()) break;
                    BlockState s = level.getBlockState(p);
                    if (!s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced() && !s.is(net.minecraft.tags.BlockTags.LEAVES)
                            && !s.is(net.minecraft.tags.BlockTags.LOGS)) break;
                    level.setBlock(p, filler, FLAGS);
                }
            }
        }
    }

    /** Removes everything above the floor in the footprint (hills, trees, spires) up to {@code top}. */
    private void clearAbove(int x1, int z1, int x2, int z2, int top) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                if (!columnInClip(x, z)) continue;
                for (int y = 1; y <= top; y++) {
                    BlockPos p = at(x, y, z);
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
        }
    }

    private void chest(int x, int y, int z, Direction facing, ResourceKey<LootTable> loot) {
        BlockPos p = at(x, y, z);
        if (!inside(p)) return;
        level.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), FLAGS);
        BlockEntity be = level.getBlockEntity(p);
        if (be instanceof ChestBlockEntity c) c.setLootTable(loot, random.nextLong());
    }

    private void barrel(int x, int y, int z, ResourceKey<LootTable> loot) {
        BlockPos p = at(x, y, z);
        if (!inside(p)) return;
        level.setBlock(p, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), FLAGS);
        if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity b) b.setLootTable(loot, random.nextLong());
    }

    private void spawner(int x, int y, int z, EntityType<?> type) {
        BlockPos p = at(x, y, z);
        if (!inside(p)) return;
        level.setBlock(p, Blocks.SPAWNER.defaultBlockState(), FLAGS);
        if (level.getBlockEntity(p) instanceof SpawnerBlockEntity s) s.setEntityId(type, random);
    }

    private BlockState stairs(Block b, Direction facing, boolean top) {
        return b.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
    }

    private BlockState slab(Block b, boolean top) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    private void ladder(int x, int y1, int y2, int z, Direction facing) {
        for (int y = y1; y <= y2; y++) set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
    }

    private void door(int x, int y, int z, Block door, Direction facing) {
        BlockState d = door.defaultBlockState().setValue(DoorBlock.FACING, facing);
        set(x, y, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(x, y + 1, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void bed(int x, int y, int z, Direction facing) {
        BlockState b = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, facing);
        set(x, y, z, b.setValue(BedBlock.PART, BedPart.FOOT));
        set(x + facing.getStepX(), y, z + facing.getStepZ(), b.setValue(BedBlock.PART, BedPart.HEAD));
    }

    private void lantern(int x, int y, int z, boolean hanging, boolean soul) {
        set(x, y, z, (soul ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState().setValue(LanternBlock.HANGING, hanging));
    }

    /** Spawns a persistent mob standing at the centre of block (x, y, z) - once, in the chunk that contains it. */
    private <T extends Mob> T mob(EntityType<T> type, double x, int y, double z, float yaw, Consumer<T> setup) {
        BlockPos p = at((int) Math.floor(x), y, (int) Math.floor(z));
        if (!inside(p)) return null;
        T mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null) return null;
        mob.snapTo(o.getX() + x, o.getY() + y, o.getZ() + z, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setPersistenceRequired();
        if (setup != null) setup.accept(mob);
        level.addFreshEntity(mob);
        return mob;
    }

    private <T extends Mob> T mob(EntityType<T> type, double x, int y, double z) {
        return mob(type, x, y, z, (float) (hash((int) x, y, (int) z, 7) * 360.0), null);
    }

    /** A random black piece type (weights: pawn 5, knight 2, bishop 2, rook 1). */
    private EntityType<? extends Mob> blackPiece(double r) {
        if (r < 0.5) return ModEntities.PAWN;
        if (r < 0.7) return ModEntities.KNIGHT;
        if (r < 0.9) return ModEntities.BISHOP;
        return ModEntities.ROOK;
    }

    // ================================================================== build

    public void build() {
        switch (kind) {
            case BLACK_OUTPOST -> outpost();
            case BLACK_CASTLE -> castle();
            case FALLEN_CRYPT -> crypt();
            case TRIAN_SHRINE -> shrine();
            case CHESS_CITY -> city();
        }
    }

    private void groundwork(Block floor, Block filler) {
        int sx = kind.sizeX, sz = kind.sizeZ;
        foundation(0, 0, sx - 1, sz - 1, filler.defaultBlockState());
        clearAbove(0, 0, sx - 1, sz - 1, Math.max(clearTop, height(kind) + 1));
        fill(0, 0, 0, sx - 1, 0, sz - 1, floor);
    }

    // ------------------------------------------------------------------ black outpost (11 x 11)

    private void outpost() {
        groundwork(ModBlocks.CHESS_TILES, ModBlocks.CHESS_STONE);
        Block wall = ModBlocks.BLACK_BRICKS, cracked = ModBlocks.CRACKED_BLACK_BRICKS;
        // tower 7x7 (x,z 2..8), 3 storeys + roof platform
        shell(2, 1, 2, 8, 15, 8, wall, 0.12, cracked);
        for (int floorY : new int[]{5, 10, 15}) {
            fill(3, floorY, 3, 7, floorY, 7, wall);
            set(3, floorY, 3, Blocks.AIR); // ladder hole
        }
        ladder(3, 1, 15, 3, Direction.SOUTH);
        // door (south) and arrow slits
        air(5, 1, 8, 5, 2, 8);
        for (int y : new int[]{7, 12}) {
            set(5, y, 2, Blocks.AIR);
            set(5, y, 8, Blocks.AIR);
            set(2, y, 5, Blocks.AIR);
            set(8, y, 5, Blocks.AIR);
        }
        // crenellated roof
        for (int x = 2; x <= 8; x++) {
            for (int z = 2; z <= 8; z++) {
                boolean edge = x == 2 || x == 8 || z == 2 || z == 8;
                if (edge && (x + z) % 2 == 0) set(x, 16, z, wall);
            }
        }
        set(3, 16, 3, Blocks.AIR);
        lantern(4, 16, 7, false, true);
        lantern(5, 4, 5, true, true);
        lantern(5, 9, 5, true, true);
        chest(6, 16, 6, Direction.WEST, RealmStructures.chestLoot("black_outpost"));
        // courtyard posts
        for (int[] c : new int[][]{{0, 0}, {10, 0}, {0, 10}, {10, 10}}) {
            fill(c[0], 1, c[1], c[0], 2, c[1], ModBlocks.BLACK_BRICK_WALL);
            lantern(c[0], 3, c[1], false, true);
        }
        // garrison: 1 sentinel at the door, 2-4 pieces
        mob(ModEntities.BLACK_SENTINEL, 5.5, 1, 9.5, 0.0F, null);
        int pieces = 2 + (int) (hash(0, 0, 0, 11) * 3);
        double[][] spots = {{4.5, 1, 4.5}, {6.5, 6, 6.5}, {5.5, 11, 4.5}, {1.5, 1, 6.5}};
        for (int i = 0; i < pieces; i++) {
            double[] s = spots[i];
            mob(blackPiece(hash(i, 3, i, 12)), s[0], (int) s[1], s[2]);
        }
    }

    // ------------------------------------------------------------------ black castle (48 x 48)

    private void castle() {
        groundwork(ModBlocks.CHESS_TILES, ModBlocks.CHESS_STONE);
        Block wall = ModBlocks.BLACK_BRICKS, cracked = ModBlocks.CRACKED_BLACK_BRICKS;
        int n = 47;
        // courtyard: black brick paths in a cross
        fill(22, 0, 2, 25, 0, n - 2, wall);
        fill(2, 0, 22, n - 2, 0, 25, wall);
        // curtain wall (2 thick, 9 high) + walkway + crenellations
        for (int x = 0; x <= n; x++) {
            for (int z = 0; z <= n; z++) {
                boolean ring = x <= 1 || x >= n - 1 || z <= 1 || z >= n - 1;
                if (!ring) continue;
                for (int y = 1; y <= 9; y++) set(x, y, z, hash(x, y, z, 1) < 0.08 ? cracked : wall);
                boolean outer = x == 0 || x == n || z == 0 || z == n;
                if (outer && (x + z) % 2 == 0) set(x, 10, z, wall);
            }
        }
        // gate (south), 4 wide 5 high, with iron bars portcullis teeth
        air(22, 1, n - 1, 25, 5, n);
        for (int x = 22; x <= 25; x++) set(x, 5, n, Blocks.IRON_BARS);
        // gatehouse towers
        for (int gx : new int[]{17, 26}) {
            shell(gx, 1, n - 5, gx + 4, 13, n, wall, 0.08, cracked);
            fill(gx + 1, 7, n - 4, gx + 3, 7, n - 1, wall);
            fill(gx + 1, 13, n - 4, gx + 3, 13, n - 1, wall);
            set(gx + 1, 7, n - 4, Blocks.AIR);
            set(gx + 1, 13, n - 4, Blocks.AIR);
            ladder(gx + 1, 1, 13, n - 4, Direction.SOUTH);
            for (int x = gx; x <= gx + 4; x++) for (int z = n - 5; z <= n; z++) {
                if ((x == gx || x == gx + 4 || z == n - 5 || z == n) && (x + z) % 2 == 0) set(x, 14, z, wall);
            }
            int doorX = gx == 17 ? gx + 4 : gx;
            air(doorX, 1, n - 3, doorX, 2, n - 3);
            lantern(gx + 2, 12, n - 2, true, true);
        }
        // corner towers 7x7, 14 high
        int[][] corners = {{0, 0}, {n - 6, 0}, {0, n - 6}, {n - 6, n - 6}};
        for (int i = 0; i < 4; i++) {
            int tx = corners[i][0], tz = corners[i][1];
            shell(tx, 1, tz, tx + 6, 14, tz + 6, wall, 0.1, cracked);
            for (int fy : new int[]{5, 10, 14}) {
                fill(tx + 1, fy, tz + 1, tx + 5, fy, tz + 5, wall);
                set(tx + 3, fy, tz + 3, Blocks.AIR);
            }
            fill(tx + 3, 1, tz + 4, tx + 3, 14, tz + 4, wall); // ladder backing
            ladder(tx + 3, 1, 14, tz + 3, Direction.NORTH);
            for (int x = tx; x <= tx + 6; x++) for (int z = tz; z <= tz + 6; z++) {
                if ((x == tx || x == tx + 6 || z == tz || z == tz + 6) && (x + z) % 2 == 0) set(x, 15, z, wall);
            }
            // door towards the courtyard
            int dx = tx == 0 ? tx + 6 : tx, dz = tz + 3;
            air(dx, 1, dz, dx, 2, dz);
            if (tx == 0) air(dx + 1, 1, dz, dx + 1, 2, dz); else air(dx - 1, 1, dz, dx - 1, 2, dz);
            lantern(tx + 2, 4, tz + 2, true, true);
            chest(tx + 1, 1, tz + 1 + (i % 2 == 0 ? 0 : 4), Direction.EAST, RealmStructures.chestLoot("black_castle"));
        }
        // keep / throne hall (x 12..35, z 6..23), 12 high
        shell(12, 1, 6, 35, 12, 23, wall, 0.06, cracked);
        fill(13, 12, 7, 34, 12, 22, wall);
        for (int x = 12; x <= 35; x++) for (int z = 6; z <= 23; z++) {
            if ((x == 12 || x == 35 || z == 6 || z == 23) && (x + z) % 2 == 0) set(x, 13, z, wall);
        }
        fill(13, 0, 7, 34, 0, 22, ModBlocks.CHESS_TILES);
        air(23, 1, 23, 24, 3, 23);
        // carpet aisle, pillars with lanterns
        fill(23, 1, 10, 24, 1, 22, Blocks.BLACK_CARPET);
        for (int z = 9; z <= 21; z += 4) {
            for (int x : new int[]{17, 30}) {
                fill(x, 1, z, x, 11, z, ModBlocks.BLACK_BRICK_WALL);
                lantern(x, 10, z + 1, true, true);
            }
        }
        // windows
        for (int z = 9; z <= 20; z += 4) {
            air(12, 5, z, 12, 7, z);
            air(35, 5, z, 35, 7, z);
        }
        // throne (stairs facing south, gold behind) and treasure alcove
        fill(21, 1, 8, 26, 1, 9, ModBlocks.BLACK_BRICK_SLAB);
        set(23, 2, 9, stairs(ModBlocks.BLACK_BRICK_STAIRS, Direction.SOUTH, false));
        set(24, 2, 9, stairs(ModBlocks.BLACK_BRICK_STAIRS, Direction.SOUTH, false));
        fill(23, 2, 8, 24, 4, 8, Blocks.GOLD_BLOCK);
        air(23, 1, 7, 24, 2, 7);
        chest(23, 1, 7, Direction.SOUTH, RealmStructures.chestLoot("black_castle_treasure"));
        chest(14, 1, 21, Direction.EAST, RealmStructures.chestLoot("black_castle"));
        if (hash(1, 2, 3, 4) < 0.5) chest(33, 1, 21, Direction.WEST, RealmStructures.chestLoot("black_castle"));
        // courtyard lights
        for (int[] c : new int[][]{{10, 30}, {37, 30}, {10, 40}, {37, 40}}) {
            fill(c[0], 1, c[1], c[0], 2, c[1], ModBlocks.BLACK_BRICK_WALL);
            lantern(c[0], 3, c[1], false, true);
        }
        // garrison
        mob(ModEntities.KING, 23.5, 3, 10.5, 0.0F, k -> k.addTag(CASTLE_KING_TAG));
        mob(ModEntities.QUEEN, 20.5, 1, 13.5);
        mob(ModEntities.BLACK_SENTINEL, 20.5, 1, 43.5, 0.0F, null);
        mob(ModEntities.BLACK_SENTINEL, 27.5, 1, 43.5, 0.0F, null);
        mob(ModEntities.BLACK_SENTINEL, 23.5, 1, 25.5, 0.0F, null);
        if (hash(5, 5, 5, 5) < 0.6) mob(ModEntities.BLACK_SENTINEL, 27.5, 1, 15.5, 180.0F, null);
        double[][] yard = {{8.5, 30.5}, {14.5, 36.5}, {32.5, 36.5}, {38.5, 30.5}, {12.5, 26.5}, {34.5, 26.5}, {18.5, 40.5}, {29.5, 40.5}};
        EntityType<?>[] garrison = {ModEntities.PAWN, ModEntities.PAWN, ModEntities.PAWN, ModEntities.PAWN, ModEntities.KNIGHT,
                ModEntities.KNIGHT, ModEntities.BISHOP, ModEntities.ROOK};
        for (int i = 0; i < yard.length; i++) {
            @SuppressWarnings("unchecked") EntityType<? extends Mob> t = (EntityType<? extends Mob>) garrison[i];
            mob(t, yard[i][0], 1, yard[i][1]);
        }
        mob(ModEntities.BISHOP, 28.5, 1, 18.5);
    }

    // ------------------------------------------------------------------ fallen crypt (33 x 33, underground)

    private void cryptBox(int x1, int z1, int x2, int z2) {
        // walls/floor/ceiling first
        for (int x = x1 - 1; x <= x2 + 1; x++) {
            for (int z = z1 - 1; z <= z2 + 1; z++) {
                for (int y = 0; y <= 5; y++) {
                    BlockState cur = get(x, y, z);
                    if (cur.isAir() || cur.is(Blocks.COBWEB)) continue; // already carved by another room
                    set(x, y, z, hash(x, y, z, 3) < 0.15 ? ModBlocks.CRACKED_BLACK_BRICKS : ModBlocks.BLACK_BRICKS);
                }
            }
        }
    }

    private void cryptCarve(int x1, int z1, int x2, int z2) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                set(x, 0, z, (x + z) % 2 == 0 ? ModBlocks.CHESS_TILES : ModBlocks.BLACK_BRICKS);
                for (int y = 1; y <= 4; y++) {
                    set(x, y, z, y == 4 && hash(x, y, z, 4) < 0.06 ? Blocks.COBWEB.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** A broken piece statue (pedestal + stub + a fallen head). */
    private void brokenStatue(int x, int z, int salt) {
        set(x, 1, z, ModBlocks.CHESS_TILES);
        int h = 1 + (int) (hash(x, 0, z, salt) * 2);
        for (int y = 2; y < 2 + h; y++) set(x, y, z, ModBlocks.BLACK_BRICK_WALL);
        if (hash(x, 1, z, salt) < 0.5) set(x, 2 + h, z, slab(ModBlocks.BLACK_BRICK_SLAB, false));
    }

    private void crypt() {
        int[][] rooms = {
                {14, 0, 18, 30},   // N-S corridor (3 wide incl. x 15..17)
                {1, 14, 31, 18},   // E-W corridor
        };
        int[][] chambers = {{12, 0, 20, 6}, {12, 25, 20, 31}, {0, 12, 6, 20}, {26, 12, 32, 20}};
        for (int[] r : chambers) cryptBox(r[0], r[1], r[2], r[3]);
        cryptBox(15, 0, 17, 31);
        cryptBox(1, 15, 31, 17);
        for (int[] r : chambers) cryptCarve(r[0] + 1, r[1] + 1, r[2] - 1, r[3] - 1);
        cryptCarve(15, 1, 17, 30);
        cryptCarve(1, 15, 31, 17);
        // statues in the corridors and chambers
        for (int z = 8; z <= 24; z += 4) {
            if (z >= 14 && z <= 18) continue;
            brokenStatue(15, z, 21);
            brokenStatue(17, z + 2, 22);
        }
        for (int x = 8; x <= 24; x += 5) {
            if (x >= 14 && x <= 18) continue;
            brokenStatue(x, 15, 23);
        }
        brokenStatue(2, 13, 24);
        brokenStatue(30, 19, 25);
        // lights (few)
        lantern(16, 4, 16, true, true);
        lantern(16, 4, 3, true, true);
        lantern(3, 4, 16, true, true);
        lantern(29, 4, 16, true, true);
        // spawner room (south)
        set(16, 0, 28, ModBlocks.CHESS_TILES);
        spawner(16, 1, 28, ModEntities.CHECKER_WRAITH);
        chest(14, 1, 30, Direction.NORTH, RealmStructures.chestLoot("fallen_crypt"));
        chest(2, 1, 17, Direction.EAST, RealmStructures.chestLoot("fallen_crypt"));
        if (hash(9, 9, 9, 9) < 0.6) chest(30, 1, 13, Direction.WEST, RealmStructures.chestLoot("fallen_crypt"));
        // ladder shaft up to the surface with a small hut
        int sx = CRYPT_SHAFT_X, sz = CRYPT_SHAFT_Z;
        int topRel = entranceTop - o.getY();
        for (int y = 1; y <= topRel + 3; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    if (y <= 4 && dz >= 0) continue; // opening into the entrance chamber
                    set(sx + dx, y, sz + dz, ModBlocks.BLACK_BRICKS);
                }
            }
            set(sx, y, sz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        set(sx, 1, sz - 1, ModBlocks.BLACK_BRICKS);
        // hut over the shaft
        int hy = topRel;
        shell(sx - 2, hy, sz - 2, sx + 2, hy + 3, sz + 2, ModBlocks.BLACK_BRICKS, 0.2, ModBlocks.CRACKED_BLACK_BRICKS);
        fill(sx - 2, hy + 4, sz - 2, sx + 2, hy + 4, sz + 2, ModBlocks.BLACK_BRICK_SLAB);
        for (int y = hy; y <= hy + 3; y++) set(sx, y, sz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        set(sx, hy, sz - 1, ModBlocks.BLACK_BRICKS);
        air(sx, hy + 1, sz + 2, sx, hy + 2, sz + 2);
        set(sx + 1, hy + 1, sz + 1, ModBlocks.CHESS_TILES);
        lantern(sx - 1, hy + 1, sz + 1, false, true);
    }

    // ------------------------------------------------------------------ trian shrine (17 x 17)

    private void shrine() {
        groundwork(ModBlocks.CHESS_TILES, ModBlocks.CHESS_STONE);
        int c = 8;
        // round platform, rest is grass
        for (int x = 0; x <= 16; x++) {
            for (int z = 0; z <= 16; z++) {
                double d = Math.sqrt((x - c) * (x - c) + (z - c) * (z - c));
                if (d > 7.6) set(x, 0, z, ModBlocks.CHESS_GRASS_BLOCK);
                else if (d > 6.4 && hash(x, 0, z, 30) < 0.3) set(x, 0, z, ModBlocks.CRACKED_BLACK_BRICKS);
            }
        }
        // ring of 9 green-veined pillars (some ruined)
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2.0 / 9.0;
            int px = c + (int) Math.round(Math.cos(a) * 6.0), pz = c + (int) Math.round(Math.sin(a) * 6.0);
            int h = 2 + (int) (hash(px, 0, pz, 31) * 4);
            for (int y = 1; y <= h; y++) {
                set(px, y, pz, y % 2 == 0 ? Blocks.VERDANT_FROGLIGHT : ModBlocks.IVORY_BRICKS);
            }
            if (hash(px, 1, pz, 32) < 0.5) set(px, h + 1, pz, slab(ModBlocks.IVORY_BRICK_SLAB, false));
            else set(px, h + 1, pz, ModBlocks.IVORY_BRICK_WALL);
            if (hash(px, 2, pz, 33) < 0.35) set(px + 1, 1, pz, slab(ModBlocks.IVORY_BRICK_SLAB, false)); // fallen piece
        }
        // triangle dais with the altar
        fill(c - 1, 1, c - 1, c + 1, 1, c + 1, ModBlocks.IVORY_BRICKS);
        set(c, 1, c - 2, stairs(ModBlocks.IVORY_BRICK_STAIRS, Direction.SOUTH, false));
        set(c - 2, 1, c + 1, stairs(ModBlocks.IVORY_BRICK_STAIRS, Direction.EAST, false));
        set(c + 2, 1, c + 1, stairs(ModBlocks.IVORY_BRICK_STAIRS, Direction.WEST, false));
        set(c, 2, c, ModBlocks.TRIAN_ALTAR);
        for (int[] t : new int[][]{{c, c - 3}, {c - 3, c + 2}, {c + 3, c + 2}}) {
            set(t[0], 1, t[1], ModBlocks.TRIAN_LANTERN);
        }
        chest(c, 1, c + 3, Direction.NORTH, RealmStructures.chestLoot("trian_shrine"));
    }

    // ------------------------------------------------------------------ chess city (64 x 64)

    private static final int[][] HOUSES = {{4, 4}, {13, 4}, {43, 4}, {52, 4}, {4, 44}, {13, 44}, {43, 44}, {52, 44}, {4, 14}, {52, 14}};

    private void city() {
        int n = CITY_SIZE - 1;
        groundwork(ModBlocks.CHESS_GRASS_BLOCK, ModBlocks.CHESS_STONE);
        Block wall = ModBlocks.IVORY_BRICKS;
        // streets
        fill(29, 0, 2, 34, 0, n - 1, ModBlocks.CHESS_TILES);
        fill(2, 0, 29, n - 1, 0, 34, ModBlocks.CHESS_TILES);
        fill(2, 0, 11, n - 1, 0, 12, ModBlocks.CHESS_TILES);
        fill(2, 0, 51, n - 1, 0, 52, ModBlocks.CHESS_TILES);
        // plaza: chessboard of tiles and black bricks
        for (int x = 22; x <= 41; x++) {
            for (int z = 22; z <= 41; z++) {
                set(x, 0, z, ((x - 22) / 2 + (z - 22) / 2) % 2 == 0 ? ModBlocks.CHESS_TILES : ModBlocks.BLACK_BRICKS);
            }
        }
        // curtain wall: 2 thick, 8 high, rook crenellations
        for (int x = 0; x <= n; x++) {
            for (int z = 0; z <= n; z++) {
                boolean ring = x <= 1 || x >= n - 1 || z <= 1 || z >= n - 1;
                if (!ring) continue;
                fill(x, 1, z, x, 8, z, wall);
                boolean outer = x == 0 || x == n || z == 0 || z == n;
                if (outer && (x / 2 + z / 2) % 2 == 0) set(x, 9, z, wall);
            }
        }
        // gate (south) 4 wide 5 high and its flanking towers
        air(30, 1, n - 1, 33, 5, n);
        set(30, 5, n, slab(ModBlocks.IVORY_BRICK_SLAB, true));
        set(33, 5, n, slab(ModBlocks.IVORY_BRICK_SLAB, true));
        for (int gx : new int[]{25, 34}) {
            fill(gx, 1, n - 4, gx + 4, 12, n, wall);
            for (int x = gx; x <= gx + 4; x++) for (int z = n - 4; z <= n; z++) {
                if ((x == gx || x == gx + 4 || z == n - 4 || z == n) && (x + z) % 2 == 0) set(x, 13, z, wall);
            }
            lantern(gx + 2, 11, n - 5, true, false);
        }
        air(30, 1, n - 4, 33, 5, n);
        // corner towers 7x7, 13 high, hollow with ladders
        int[][] corners = {{0, 0}, {n - 6, 0}, {0, n - 6}, {n - 6, n - 6}};
        for (int[] t : corners) {
            int tx = t[0], tz = t[1];
            shell(tx, 1, tz, tx + 6, 13, tz + 6, wall, 0.0, wall);
            fill(tx + 1, 13, tz + 1, tx + 5, 13, tz + 5, wall);
            set(tx + 3, 13, tz + 3, Blocks.AIR);
            fill(tx + 3, 1, tz + 4, tx + 3, 13, tz + 4, wall);
            ladder(tx + 3, 1, 13, tz + 3, Direction.NORTH);
            for (int x = tx; x <= tx + 6; x++) for (int z = tz; z <= tz + 6; z++) {
                if ((x == tx || x == tx + 6 || z == tz || z == tz + 6) && (x + z) % 2 == 0) set(x, 14, z, wall);
            }
            int dx = tx == 0 ? tx + 6 : tx;
            air(dx, 1, tz + 3, dx, 2, tz + 3);
            lantern(tx + 2, 12, tz + 2, true, false);
        }
        // houses
        for (int i = 0; i < HOUSES.length; i++) house(i, HOUSES[i][0], HOUSES[i][1], HOUSES[i][1] < 32 ? Direction.SOUTH : Direction.NORTH);
        // plaza statue: a big ivory king
        fill(30, 1, 30, 33, 1, 33, ModBlocks.IVORY_BRICKS);
        fill(31, 2, 31, 32, 2, 32, ModBlocks.IVORY_BRICK_SLAB);
        fill(31, 3, 31, 32, 8, 32, ModBlocks.IVORY_BRICKS);
        fill(31, 6, 31, 32, 6, 32, Blocks.GOLD_BLOCK);
        fill(30, 9, 30, 33, 9, 33, ModBlocks.IVORY_BRICK_SLAB);
        fill(31, 10, 31, 31, 12, 31, ModBlocks.IVORY_BRICK_WALL);
        set(30, 11, 31, ModBlocks.IVORY_BRICK_WALL);
        set(32, 11, 31, ModBlocks.IVORY_BRICK_WALL);
        // bell
        fill(27, 1, 27, 27, 2, 27, ModBlocks.IVORY_BRICK_WALL);
        set(27, 3, 27, Blocks.BELL.defaultBlockState().setValue(BellBlock.FACING, Direction.NORTH)
                .setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        // market: barrels and chests in the plaza's east side
        for (int z = 24; z <= 39; z += 3) {
            barrel(40, 1, z, RealmStructures.chestLoot("chess_city_market"));
            set(39, 1, z, ModBlocks.CHESS_OAK_SLAB.defaultBlockState());
        }
        chest(40, 1, 25, Direction.WEST, RealmStructures.chestLoot("chess_city_market"));
        chest(23, 1, 38, Direction.EAST, RealmStructures.chestLoot("chess_city_market"));
        // street lanterns
        for (int z = 6; z <= 58; z += 8) {
            if (z >= 22 && z <= 41) continue;
            for (int x : new int[]{28, 35}) {
                fill(x, 1, z, x, 2, z, ModBlocks.IVORY_BRICK_WALL);
                lantern(x, 3, z, false, false);
            }
        }
        for (int x = 6; x <= 58; x += 8) {
            if (x >= 22 && x <= 41) continue;
            fill(x, 1, 28, x, 2, 28, ModBlocks.IVORY_BRICK_WALL);
            lantern(x, 3, 28, false, false);
        }
        // gate guards (persistent; they return to these posts)
        BlockPos gateA = at(30, 1, n - 6), gateB = at(33, 1, n - 6);
        mob(ModEntities.ROOK_GUARD, 30.5, 1, n - 5.5, 180.0F, g -> g.setPost(gateA));
        mob(ModEntities.ROOK_GUARD, 33.5, 1, n - 5.5, 180.0F, g -> g.setPost(gateB));
        // plaza citizens
        mob(ModEntities.CHESS_CITIZEN, 26.5, 1, 35.5, 0.0F, ci -> {
            ci.setTrade(3);
            ci.setHome(at(7, 1, 7));
        });
        mob(ModEntities.CHESS_CITIZEN, 37.5, 1, 27.5, 0.0F, ci -> {
            ci.setTrade(0);
            ci.setHome(at(46, 1, 47));
        });
    }

    private void house(int index, int hx, int hz, Direction doorSide) {
        Block planks = index % 2 == 0 ? ModBlocks.CHESS_OAK_PLANKS : ModBlocks.IVORY_BIRCH.planks;
        Block roof = index % 3 == 0 ? ModBlocks.BLACK_BRICK_STAIRS : ModBlocks.IVORY_BRICK_STAIRS;
        // 7x7 walls 4 high, log corners
        shell(hx, 1, hz, hx + 6, 4, hz + 6, planks, 0.0, planks);
        fill(hx + 1, 0, hz + 1, hx + 5, 0, hz + 5, planks);
        for (int[] c : new int[][]{{0, 0}, {6, 0}, {0, 6}, {6, 6}}) fill(hx + c[0], 1, hz + c[1], hx + c[0], 4, hz + c[1], ModBlocks.CHESS_OAK_LOG);
        // gable roof along x (stairs rising from north and south towards the ridge at hz + 3)
        for (int step = 0; step <= 3; step++) {
            int y = 5 + step;
            for (int x = hx - 1; x <= hx + 7; x++) {
                set(x, y, hz - 1 + step, stairs(roof, Direction.SOUTH, false));
                set(x, y, hz + 7 - step, stairs(roof, Direction.NORTH, false));
            }
            for (int z = hz + step; z <= hz + 6 - step; z++) {
                set(hx, y, z, planks);
                set(hx + 6, y, z, planks);
            }
        }
        fill(hx - 1, 9, hz + 3, hx + 7, 9, hz + 3, roof == ModBlocks.BLACK_BRICK_STAIRS ? ModBlocks.BLACK_BRICK_SLAB : ModBlocks.IVORY_BRICK_SLAB);
        fill(hx, 8, hz + 3, hx + 6, 8, hz + 3, planks);
        // door, windows, furniture
        int dz = doorSide == Direction.SOUTH ? hz + 6 : hz;
        door(hx + 3, 1, dz, ModBlocks.CHESS_OAK_DOOR, doorSide);
        set(hx + 3, 0, dz + doorSide.getStepZ(), ModBlocks.CHESS_TILES);
        for (int y = 2; y <= 3; y++) {
            set(hx, y, hz + 3, Blocks.GLASS_PANE);
            set(hx + 6, y, hz + 3, Blocks.GLASS_PANE);
        }
        int backZ = doorSide == Direction.SOUTH ? hz + 1 : hz + 5;
        bed(hx + 1, 1, backZ, Direction.EAST);
        chest(hx + 5, 1, backZ, doorSide, RealmStructures.chestLoot("chess_city_house"));
        set(hx + 5, 1, hz + 3, Blocks.CRAFTING_TABLE);
        lantern(hx + 3, 4, hz + 3, true, false);
        // inhabitants (1, sometimes 2)
        BlockPos home = at(hx + 3, 1, hz + 3);
        int count = hash(hx, 1, hz, 40) < 0.4 ? 2 : 1;
        for (int i = 0; i < count; i++) {
            int trade = (index + i * 2) % ChessCitizenEntity.TRADES;
            double cx = hx + 2.5 + i * 2, cz = hz + 3.5;
            mob(ModEntities.CHESS_CITIZEN, cx, 1, cz, 0.0F, ci -> {
                ci.setTrade(trade);
                ci.setHome(home);
            });
        }
    }

    /** For tests / commands: the guards of a city (unused helper keeping the type referenced). */
    static Class<RookGuardEntity> guardClass() {
        return RookGuardEntity.class;
    }
}
