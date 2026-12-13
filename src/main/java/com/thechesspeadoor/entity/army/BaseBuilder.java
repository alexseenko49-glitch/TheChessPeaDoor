package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v8 base building (ARCHITECTURE.md §51): converting a captured castle/outpost to white block by block (materials from
 * the base chests: 1 white stone per block, bone meal = ½) and building the queued small white houses (5×5×4, paid up
 * front: 32 planks + 20 white stone + 2 glass, a bed if one is in the chests). Pieces with order BUILD ask
 * {@link #tickPiece} for work; the whole army places at most one block per {@link #PLACE_INTERVAL} ticks (~2 blocks/s).
 */
public final class BaseBuilder {
    private BaseBuilder() {}

    public static final int PLACE_INTERVAL = 10;
    /** Blocks converted per swing while rebuilding in white. */
    static final int CONVERT_BATCH = 8;
    public static final int HOUSE_PLANKS = 32, HOUSE_WHITE = 20, HOUSE_GLASS = 2;

    /** Runtime (not saved) state of an owner's job. */
    static final class Job {
        @Nullable
        Deque<BlockPos> convert;
        int convertLeft;
        @Nullable
        List<Placement> housePlan;
        @Nullable
        BlockPos planFor;
        final Map<Integer, Placement> assigned = new HashMap<>();
        final Map<Integer, Integer> walk = new HashMap<>();
        final Set<BlockPos> claimed = new HashSet<>();
        long nextPlace;
        /** Rebuilding: every builder works at its own pace (houses share {@link #nextPlace}). */
        final Map<Integer, Long> nextConvert = new HashMap<>();
        long lastMaterialCheck = -1000;
        long nextHouseTry;
        int whiteHalves, planks, glass, beds;
        /** Translation key of what the builders are waiting for ("" = nothing). */
        String waiting = "";
        int builders;
        long buildersAt;
        final Set<Integer> builderIds = new HashSet<>();
        int houseTotal, houseDone;
    }

    /** One placement (a second block for doors / beds). */
    record Placement(BlockPos pos, BlockState state, @Nullable BlockPos pos2, @Nullable BlockState state2, boolean convert) {}

    private static final Map<UUID, Job> JOBS = new HashMap<>();

    public static void init() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOBS.clear());
    }

    static Job job(UUID owner) { return JOBS.computeIfAbsent(owner, k -> new Job()); }

    @Nullable
    static BaseBuild build(ServerLevel level, @Nullable UUID owner) {
        if (owner == null) return null;
        BaseBuild b = ArmyData.get(level.getServer()).build(owner);
        return b != null && b.dimension == level.dimension() ? b : null;
    }

    /** Has the piece's owner a building job (rebuild / houses) in the piece's dimension? */
    public static boolean hasJob(WhitePieceEntity p) {
        if (!(p.level() instanceof ServerLevel level)) return true;
        BaseBuild b = build(level, p.ownerUUID());
        return b != null && b.active();
    }

    /** Resets the runtime job (new base / new orders). */
    static void resetJob(UUID owner) { JOBS.remove(owner); }

    // ------------------------------------------------------------------ materials

    public static boolean isWhiteStone(ItemStack s) {
        return s.is(ModBlocks.IVORY_BRICKS.asItem()) || s.is(ModBlocks.IVORY_SAND.asItem()) || s.is(Items.QUARTZ) || s.is(Items.QUARTZ_BLOCK)
                || s.is(Items.DIORITE) || s.is(Items.CALCITE) || s.is(Items.BONE_BLOCK);
    }

    private static boolean isGlass(ItemStack s) { return s.is(Items.GLASS) || s.is(Items.GLASS_PANE); }

    /** Chests and barrels within {@code radius} of {@code base} (loaded chunks). */
    static List<Container> containers(ServerLevel level, BlockPos base, int radius) {
        List<Container> out = new ArrayList<>();
        for (int cx = (base.getX() - radius) >> 4; cx <= (base.getX() + radius) >> 4; cx++) {
            for (int cz = (base.getZ() - radius) >> 4; cz <= (base.getZ() + radius) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) || !(be instanceof Container c)) continue;
                    BlockPos p = be.getBlockPos();
                    double dx = p.getX() - base.getX(), dz = p.getZ() - base.getZ();
                    if (dx * dx + dz * dz <= (double) radius * radius) out.add(c);
                }
            }
        }
        return out;
    }

    private static int count(List<Container> cs, Predicate<ItemStack> p) {
        int n = 0;
        for (Container c : cs) for (int i = 0; i < c.getContainerSize(); i++) if (p.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }

    /** White stone in half units (bone meal = 1, white stone = 2). */
    private static int whiteHalves(List<Container> cs) {
        return count(cs, BaseBuilder::isWhiteStone) * 2 + count(cs, s -> s.is(Items.BONE_MEAL));
    }

    /** Removes {@code n} items matching {@code p}; returns how many were removed. */
    private static int take(List<Container> cs, Predicate<ItemStack> p, int n) {
        int got = 0;
        for (Container c : cs) {
            for (int i = 0; i < c.getContainerSize() && got < n; i++) {
                ItemStack s = c.getItem(i);
                if (s.isEmpty() || !p.test(s)) continue;
                int k = Math.min(n - got, s.getCount());
                c.removeItem(i, k);
                got += k;
            }
            c.setChanged();
            if (got >= n) break;
        }
        return got;
    }

    /** Takes {@code halves} half-units of white stone (whole items first, bone meal for the rest). */
    private static boolean takeWhite(List<Container> cs, int halves) {
        if (whiteHalves(cs) < halves) return false;
        int whole = Math.min(halves / 2, count(cs, BaseBuilder::isWhiteStone));
        take(cs, BaseBuilder::isWhiteStone, whole);
        int rest = halves - whole * 2;
        int meal = take(cs, s -> s.is(Items.BONE_MEAL), rest);
        if (meal < rest) take(cs, BaseBuilder::isWhiteStone, 1); // an odd half: a whole item
        return true;
    }

    private static void refreshMaterials(ServerLevel level, BaseBuild b, Job job, int radius) {
        long t = level.getGameTime();
        if (t - job.lastMaterialCheck < 40) return;
        job.lastMaterialCheck = t;
        List<Container> cs = containers(level, b.base, radius);
        job.whiteHalves = whiteHalves(cs);
        job.planks = count(cs, s -> s.is(ItemTags.PLANKS));
        job.glass = count(cs, BaseBuilder::isGlass);
        job.beds = count(cs, s -> s.is(ItemTags.BEDS));
    }

    // ------------------------------------------------------------------ conversion

    @Nullable
    static Block whiteOf(Block b) {
        if (b == ModBlocks.BLACK_BRICKS || b == ModBlocks.CRACKED_BLACK_BRICKS) return ModBlocks.IVORY_BRICKS;
        if (b == ModBlocks.BLACK_BRICK_STAIRS) return ModBlocks.IVORY_BRICK_STAIRS;
        if (b == ModBlocks.BLACK_BRICK_SLAB) return ModBlocks.IVORY_BRICK_SLAB;
        if (b == ModBlocks.BLACK_BRICK_WALL) return ModBlocks.IVORY_BRICK_WALL;
        if (b == Blocks.BLACK_CARPET) return Blocks.WHITE_CARPET;
        if (b == Blocks.BLACK_WOOL) return Blocks.WHITE_WOOL;
        if (b == Blocks.BLACK_CONCRETE) return Blocks.WHITE_CONCRETE;
        if (b == Blocks.BLACK_TERRACOTTA) return Blocks.WHITE_TERRACOTTA;
        if (b == Blocks.BLACK_STAINED_GLASS) return Blocks.WHITE_STAINED_GLASS;
        if (b == Blocks.BLACK_STAINED_GLASS_PANE) return Blocks.WHITE_STAINED_GLASS_PANE;
        if (b == Blocks.BLACK_BANNER) return Blocks.WHITE_BANNER;
        if (b == Blocks.BLACK_WALL_BANNER) return Blocks.WHITE_WALL_BANNER;
        if (b == Blocks.SOUL_LANTERN) return Blocks.LANTERN;
        if (b == Blocks.SOUL_TORCH) return Blocks.TORCH;
        if (b == Blocks.SOUL_WALL_TORCH) return Blocks.WALL_TORCH;
        return null;
    }

    /** The white equivalent of {@code s} with the same properties, or null. */
    @Nullable
    public static BlockState whiteState(BlockState s) {
        Block w = whiteOf(s.getBlock());
        if (w == null) return null;
        BlockState out = w.defaultBlockState();
        for (Property<?> p : s.getProperties()) out = copy(s, out, p);
        return out;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> p) {
        return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
    }

    /** Scans the loaded part of the box for black blocks, bottom-up. */
    private static Deque<BlockPos> scan(ServerLevel level, BoundingBox box) {
        Deque<BlockPos> out = new ArrayDeque<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int minY = Math.max(box.minY(), level.getMinY());
        int maxY = Math.min(box.maxY(), level.getMaxY());
        for (int y = minY; y <= maxY; y++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    m.set(x, y, z);
                    if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
                    if (whiteOf(level.getBlockState(m).getBlock()) != null) out.add(m.immutable());
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ houses

    /** Finds a free, flat 5×5 spot in the base; returns the floor origin (min corner, y = floor) or null. */
    @Nullable
    static BlockPos findHouseSite(ServerLevel level, BlockPos base, int radius) { return findHouseSite(level, base, radius, null); }

    /**
     * v9 §61: with {@code limit} (the captured castle's territory box) the whole house (with a 1-block margin) must lie
     * inside it — houses are never built outside the castle.
     */
    @Nullable
    static BlockPos findHouseSite(ServerLevel level, BlockPos base, int radius, @Nullable BoundingBox limit) {
        if (limit != null) {
            BoundingBox in = new BoundingBox(limit.minX() + 1, limit.minY(), limit.minZ() + 1, limit.maxX() - 5, limit.maxY(), limit.maxZ() - 5);
            if (in.maxX() < in.minX() || in.maxZ() < in.minZ()) return null;
            // rings around the base first, then a grid over the whole box
            for (int r = 7; r <= radius - 4; r += 3) {
                int steps = Math.max(8, (int) (r * 2 * Math.PI / 6));
                for (int i = 0; i < steps; i++) {
                    double a = (i + (r % 2) * 0.5) * Math.PI * 2 / steps;
                    int x0 = base.getX() + (int) Math.round(Math.cos(a) * r) - 2;
                    int z0 = base.getZ() + (int) Math.round(Math.sin(a) * r) - 2;
                    if (x0 < in.minX() || x0 > in.maxX() || z0 < in.minZ() || z0 > in.maxZ()) continue;
                    BlockPos site = siteAt(level, x0, z0);
                    if (site != null) return site;
                }
            }
            for (int x0 = in.minX(); x0 <= in.maxX(); x0 += 3) {
                for (int z0 = in.minZ(); z0 <= in.maxZ(); z0 += 3) {
                    BlockPos site = siteAt(level, x0, z0);
                    if (site != null) return site;
                }
            }
            return null;
        }
        for (int r = 7; r <= radius - 4; r += 3) {
            int steps = Math.max(8, (int) (r * 2 * Math.PI / 6));
            for (int i = 0; i < steps; i++) {
                double a = (i + (r % 2) * 0.5) * Math.PI * 2 / steps;
                int x0 = base.getX() + (int) Math.round(Math.cos(a) * r) - 2;
                int z0 = base.getZ() + (int) Math.round(Math.sin(a) * r) - 2;
                BlockPos site = siteAt(level, x0, z0);
                if (site != null) return site;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos siteAt(ServerLevel level, int x0, int z0) {
        int h = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 5; dx++) {
            for (int dz = -1; dz <= 5; dz++) {
                int x = x0 + dx, z = z0 + dz;
                if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return null;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                boolean inner = dx >= 0 && dx <= 4 && dz >= 0 && dz <= 4;
                if (h == Integer.MIN_VALUE && inner) h = y;
                if (inner && y != h) return null;
                if (!inner && h != Integer.MIN_VALUE && Math.abs(y - h) > 1) return null;
            }
        }
        for (int dx = 0; dx <= 4; dx++) {
            for (int dz = 0; dz <= 4; dz++) {
                BlockPos ground = new BlockPos(x0 + dx, h - 1, z0 + dz);
                BlockState g = level.getBlockState(ground);
                if (!g.getFluidState().isEmpty() || g.hasBlockEntity() || !g.isFaceSturdy(level, ground, Direction.UP)) return null;
                if (whiteOf(g.getBlock()) != null || g.is(ModBlocks.IVORY_BRICKS) || g.is(ModBlocks.CHESS_OAK_PLANKS)) return null; // not on castles / houses
                for (int y = 0; y <= 4; y++) {
                    BlockState s = level.getBlockState(ground.above(1 + y));
                    if (!s.canBeReplaced() || !s.getFluidState().isEmpty()) return null;
                }
            }
        }
        return new BlockPos(x0, h - 1, z0);
    }

    /** The house plan (floor at origin.y), in build order. {@code facing} = the side of the door. */
    static List<Placement> housePlan(BlockPos o, Direction facing, boolean bed) {
        List<Placement> out = new ArrayList<>();
        BlockState planks = ModBlocks.CHESS_OAK_PLANKS.defaultBlockState();
        BlockState bricks = ModBlocks.IVORY_BRICKS.defaultBlockState();
        // door position: middle of the wall on the facing side
        int doorX = 2, doorZ = 2;
        switch (facing) {
            case NORTH -> doorZ = 0;
            case SOUTH -> doorZ = 4;
            case WEST -> doorX = 0;
            default -> doorX = 4;
        }
        // windows: the middle of the two walls perpendicular to the door wall
        int[][] windows = facing.getAxis() == Direction.Axis.Z ? new int[][]{{0, 2}, {4, 2}} : new int[][]{{2, 0}, {2, 4}};
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) out.add(new Placement(o.offset(x, 0, z), planks, null, null, false));
        for (int y = 1; y <= 3; y++) {
            for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
                boolean edge = x == 0 || x == 4 || z == 0 || z == 4;
                if (!edge) continue;
                if (x == doorX && z == doorZ && y <= 2) continue;
                boolean window = y == 2 && (x == windows[0][0] && z == windows[0][1] || x == windows[1][0] && z == windows[1][1]);
                out.add(new Placement(o.offset(x, y, z), window ? Blocks.GLASS_PANE.defaultBlockState() : bricks, null, null, false));
            }
        }
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) out.add(new Placement(o.offset(x, 4, z), planks, null, null, false));
        BlockState door = ModBlocks.CHESS_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing.getOpposite());
        out.add(new Placement(o.offset(doorX, 1, doorZ), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER),
                o.offset(doorX, 2, doorZ), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), false));
        if (bed) {
            // along the back wall, head towards the back
            Direction head = facing.getOpposite();
            BlockPos foot = o.offset(2, 1, 2).relative(facing.getClockWise());
            BlockState b = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, head);
            out.add(new Placement(foot, b.setValue(BedBlock.PART, BedPart.FOOT), foot.relative(head), b.setValue(BedBlock.PART, BedPart.HEAD), false));
        }
        out.add(new Placement(o.offset(2, 3, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), null, null, false));
        // clear the rest of the inside first
        Set<BlockPos> used = new HashSet<>();
        for (Placement p : out) {
            used.add(p.pos);
            if (p.pos2 != null) used.add(p.pos2);
        }
        List<Placement> clear = new ArrayList<>();
        for (int y = 1; y <= 3; y++) for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) {
            BlockPos q = o.offset(x, y, z);
            if (!used.contains(q)) clear.add(new Placement(q, Blocks.AIR.defaultBlockState(), null, null, false));
        }
        clear.addAll(out);
        return clear;
    }

    private static boolean done(ServerLevel level, Placement p) {
        if (p.convert) return whiteOf(level.getBlockState(p.pos).getBlock()) == null;
        if (p.state.isAir()) return level.getBlockState(p.pos).isAir();
        return level.getBlockState(p.pos).is(p.state.getBlock());
    }

    // ------------------------------------------------------------------ job logic

    /** Next unclaimed task for a builder, or null (also updates the job's waiting status). */
    @Nullable
    private static Placement next(ServerLevel level, UUID owner, BaseBuild b, Job job, int radius) {
        refreshMaterials(level, b, job, radius);
        job.waiting = "";
        if (b.rebuild && b.rebuildBox != null) {
            if (job.convert == null) {
                job.convert = scan(level, b.rebuildBox);
                job.convertLeft = job.convert.size();
            }
            if (job.convert.isEmpty() && job.assigned.values().stream().noneMatch(Placement::convert)) {
                // rescan once to be sure (chunks that were not loaded before)
                Deque<BlockPos> again = scan(level, b.rebuildBox);
                if (again.isEmpty()) {
                    b.rebuild = false;
                    job.convert = null;
                    job.convertLeft = 0;
                    ArmyData.get(level.getServer()).setDirty();
                    tell(level, owner, "gui.thechesspeadoor.base.msg.rebuilt");
                } else {
                    job.convert = again;
                    job.convertLeft = again.size();
                }
            }
            if (b.rebuild && job.convert != null) {
                if (job.whiteHalves < 2) {
                    job.waiting = "gui.thechesspeadoor.base.wait.white";
                } else {
                    while (!job.convert.isEmpty()) {
                        BlockPos p = job.convert.poll();
                        if (job.claimed.contains(p)) continue;
                        BlockState s = level.getBlockState(p);
                        BlockState w = whiteState(s);
                        if (w == null) { job.convertLeft = Math.max(0, job.convertLeft - 1); continue; }
                        return new Placement(p, w, null, null, true);
                    }
                }
            }
        }
        if (b.house == null && b.housesQueued > 0 && level.getGameTime() >= job.nextHouseTry) {
            job.nextHouseTry = level.getGameTime() + 20;
            startHouse(level, owner, b, job, radius);
        }
        if (b.house != null) {
            if (job.housePlan == null || !b.house.equals(job.planFor)) {
                job.housePlan = housePlan(b.house, Direction.from2DDataValue(b.houseFacing), b.houseBed);
                job.planFor = b.house;
                job.houseTotal = job.housePlan.size();
            }
            int doneCount = 0;
            Placement pick = null;
            for (Placement p : job.housePlan) {
                if (done(level, p)) { doneCount++; continue; }
                if (pick == null && !job.claimed.contains(p.pos)) pick = p;
            }
            job.houseDone = doneCount;
            if (doneCount >= job.housePlan.size()) {
                b.house = null;
                b.housesBuilt++;
                job.housePlan = null;
                ArmyData.get(level.getServer()).setDirty();
                tell(level, owner, "gui.thechesspeadoor.base.msg.house_done");
                return null;
            }
            if (pick != null) return pick;
        }
        if (!b.active()) finish(level, owner);
        return null;
    }

    private static void startHouse(ServerLevel level, UUID owner, BaseBuild b, Job job, int radius) {
        List<Container> cs = containers(level, b.base, radius);
        if (count(cs, s -> s.is(ItemTags.PLANKS)) < HOUSE_PLANKS || whiteHalves(cs) < HOUSE_WHITE * 2 || count(cs, BaseBuilder::isGlass) < HOUSE_GLASS) {
            if (job.waiting.isEmpty()) job.waiting = "gui.thechesspeadoor.base.wait.house";
            return;
        }
        BlockPos site = findHouseSite(level, b.base, radius, castleLimit(level, owner, b));
        if (site == null) {
            job.waiting = "gui.thechesspeadoor.base.wait.site";
            return;
        }
        take(cs, s -> s.is(ItemTags.PLANKS), HOUSE_PLANKS);
        takeWhite(cs, HOUSE_WHITE * 2);
        take(cs, BaseBuilder::isGlass, HOUSE_GLASS);
        boolean bed = take(cs, s -> s.is(ItemTags.BEDS), 1) > 0;
        Vec3 toBase = Vec3.atCenterOf(b.base).subtract(Vec3.atCenterOf(site.offset(2, 0, 2)));
        Direction facing = Direction.getApproximateNearest(toBase.x, 0, toBase.z);
        b.house = site;
        b.houseFacing = facing.get2DDataValue();
        b.houseBed = bed;
        b.housesQueued = Math.max(0, b.housesQueued - 1);
        job.lastMaterialCheck = -1000;
        ArmyData.get(level.getServer()).setDirty();
        tell(level, owner, "gui.thechesspeadoor.base.msg.house_start");
    }

    /** v9 §61: the box houses must stay inside (the captured castle / outpost the base is in), or null. */
    @Nullable
    static BoundingBox castleLimit(ServerLevel level, UUID owner, BaseBuild b) {
        Territories.Territory t = TerritoryManager.ownedAt(level, owner, b.base);
        if (t != null && t.kind() != Territories.Kind.VILLAGE) return t.box();
        return b.rebuildBox;
    }

    /** Job done: builders go back to guarding the base. */
    private static void finish(ServerLevel level, UUID owner) {
        BaseBuild b = build(level, owner);
        if (b == null) return;
        for (WhitePieceEntity w : level.getEntitiesOfClass(WhitePieceEntity.class, new net.minecraft.world.phys.AABB(b.base).inflate(96),
                w -> w.getOrder() == ArmyOrder.BUILD && owner.equals(w.ownerUUID()))) {
            w.setOrder(ArmyOrder.GUARD);
        }
    }

    private static void tell(ServerLevel level, UUID owner, String key) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p != null) p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GOLD), false);
    }

    /** One tick of a BUILD piece. */
    static void tickPiece(ServerLevel level, WhitePieceEntity piece) {
        UUID owner = piece.ownerUUID();
        BaseBuild b = build(level, owner);
        if (b == null || owner == null) return;
        Job job = job(owner);
        int radius = piece.getBaseRadius();
        long t = level.getGameTime();
        if (t - job.buildersAt > 40) {
            job.builders = job.builderIds.size();
            job.builderIds.clear();
            job.buildersAt = t;
        }
        job.builderIds.add(piece.getId());
        int id = piece.getId();
        Placement task = job.assigned.get(id);
        if (task != null && (done(level, task) || !level.isLoaded(task.pos))) {
            job.assigned.remove(id);
            job.claimed.remove(task.pos);
            task = null;
        }
        if (task == null) {
            if (piece.tickCount % 10 != id % 10) {
                idle(piece, b.base, radius);
                return;
            }
            task = next(level, owner, b, job, radius);
            if (task == null) {
                idle(piece, b.base, radius);
                return;
            }
            job.assigned.put(id, task);
            job.claimed.add(task.pos);
            job.walk.put(id, 0);
        }
        Vec3 at = Vec3.atCenterOf(task.pos);
        double d = piece.position().distanceToSqr(at);
        int walked = job.walk.merge(id, 1, Integer::sum);
        if (d > (task.convert ? 42.0 : 20.0)) {
            if (walked % 20 == 1) piece.getNavigation().moveTo(task.pos.getX() + 0.5, task.pos.getY(), task.pos.getZ() + 0.5, 1.0);
            if (walked > 300) {
                piece.teleportNear(task.pos.above(), false);
                job.walk.put(id, 0);
            }
            return;
        }
        piece.getNavigation().stop();
        piece.getLookControl().setLookAt(at.x, at.y, at.z);
        if (task.convert ? t < job.nextConvert.getOrDefault(id, 0L) : t < job.nextPlace) return;
        if (task.convert) {
            List<Container> cs = containers(level, b.base, radius);
            if (!takeWhite(cs, 2)) {
                job.whiteHalves = 0;
                job.waiting = "gui.thechesspeadoor.base.wait.white";
                job.assigned.remove(id);
                job.claimed.remove(task.pos);
                if (job.convert != null) job.convert.addFirst(task.pos);
                return;
            }
            job.whiteHalves = Math.max(0, job.whiteHalves - 2);
            b.converted++;
            job.convertLeft = Math.max(0, job.convertLeft - 1);
            // the black blocks in reach around it go along with it (a whole patch of wall per swing);
            // the queue skips them later (already white), which also counts them down
            int extra = 0;
            for (BlockPos n : BlockPos.betweenClosed(task.pos.offset(-2, -1, -2), task.pos.offset(2, 2, 2))) {
                if (extra >= CONVERT_BATCH - 1) break;
                if (n.equals(task.pos) || b.rebuildBox == null || !b.rebuildBox.isInside(n) || job.claimed.contains(n)) continue;
                BlockState w = whiteState(level.getBlockState(n));
                if (w == null) continue;
                if (!takeWhite(cs, 2)) break;
                job.whiteHalves = Math.max(0, job.whiteHalves - 2);
                b.converted++;
                place(level, new Placement(n.immutable(), w, null, null, true));
                extra++;
            }
            job.nextConvert.put(id, t + PLACE_INTERVAL);
        } else {
            job.nextPlace = t + PLACE_INTERVAL;
        }
        place(level, task);
        job.assigned.remove(id);
        job.claimed.remove(task.pos);
        piece.holdAction(PieceAction.BUILD, 12);
        piece.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        level.playSound(null, task.pos, ModSounds.ARMY_BUILD, SoundSource.NEUTRAL, 0.8F, 0.9F + level.random.nextFloat() * 0.2F);
    }

    private static void idle(WhitePieceEntity piece, BlockPos base, int radius) {
        if (piece.tickCount % 40 == 0 && piece.position().distanceToSqr(Vec3.atBottomCenterOf(base)) > (double) radius * radius) {
            piece.getNavigation().moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 1.0);
        }
    }

    private static void place(ServerLevel level, Placement p) {
        BlockState state = p.state;
        if (!state.isAir() && p.pos2 == null) state = Block.updateFromNeighbourShapes(state, level, p.pos);
        BlockState old = level.getBlockState(p.pos);
        level.setBlock(p.pos, state, Block.UPDATE_ALL);
        if (p.pos2 != null && p.state2 != null) level.setBlock(p.pos2, p.state2, Block.UPDATE_ALL);
        BlockState shown = state.isAir() ? old : state;
        if (!shown.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shown), p.pos.getX() + 0.5, p.pos.getY() + 0.5, p.pos.getZ() + 0.5,
                    10, 0.3, 0.3, 0.3, 0.05);
        }
    }

    // ------------------------------------------------------------------ status (for the menu)

    /** Snapshot of the job for {@code BaseStatus}. */
    record Snapshot(int whiteHave, int whiteNeeded, int planks, int glass, int beds, int progress, int builders, String waiting,
                    int housesQueued, int housesBuilt, boolean houseActive, boolean rebuild, int converted) {}

    static Snapshot snapshot(ServerLevel level, UUID owner, BaseBuild b, int radius) {
        Job job = job(owner);
        job.lastMaterialCheck = -1000;
        refreshMaterials(level, b, job, radius);
        if (b.rebuild && b.rebuildBox != null && job.convert == null) {
            job.convert = scan(level, b.rebuildBox);
            job.convertLeft = job.convert.size();
        }
        int left = b.rebuild ? job.convertLeft : 0;
        int progress;
        if (b.rebuild) {
            int total = left + b.converted;
            progress = total == 0 ? 100 : b.converted * 100 / total;
        } else if (b.house != null && job.houseTotal > 0) {
            progress = job.houseDone * 100 / job.houseTotal;
        } else {
            progress = b.active() ? 0 : 100;
        }
        String waiting = job.waiting;
        if (b.housesQueued > 0 && b.house == null && waiting.isEmpty()
                && (job.planks < HOUSE_PLANKS || job.whiteHalves < HOUSE_WHITE * 2 || job.glass < HOUSE_GLASS)) {
            waiting = "gui.thechesspeadoor.base.wait.house";
        }
        long t = level.getGameTime();
        int builders = t - job.buildersAt <= 80 ? Math.max(job.builders, job.builderIds.size()) : 0;
        return new Snapshot(job.whiteHalves / 2, left, job.planks, job.glass, job.beds, progress, builders, waiting,
                b.housesQueued, b.housesBuilt, b.house != null, b.rebuild, b.converted);
    }

    /** Items needed for one house, for the menu. */
    static int[] houseCost() { return new int[]{HOUSE_PLANKS, HOUSE_WHITE, HOUSE_GLASS}; }

    @SuppressWarnings("unused")
    private static boolean isItem(ItemStack s, Item i) { return s.is(i); }
}
