package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The mining job of a white piece holding a pickaxe (ARCHITECTURE.md §47): walk to a spot just outside the base,
 * dig a staircase down to {@link #BRANCH_Y}, then a branch tunnel (turning every {@link #BRANCH_LENGTH} blocks).
 * Vanilla tool rules; never breaks block entities (chests…), beds, doors, unbreakable blocks, the base area or
 * blocks next to fluids. Keeps ore drops (and some stone) in the 9-slot bag; returns every
 * {@link #RETURN_TICKS} or when the bag is full / the pickaxe broke, deposits, then goes back to the tunnel.
 */
public final class PieceMiner {
    public static final int BRANCH_Y = 20;
    public static final int BRANCH_LENGTH = 24;
    public static final int RETURN_TICKS = 3600;
    public static final int START_DISTANCE = WhitePieceEntity.BASE_RADIUS + 4;
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));

    enum State { WALK, DIG, RETURN }

    private final WhitePieceEntity piece;
    private State state = State.WALK;
    @Nullable
    private BlockPos cursor;
    private Direction dir = Direction.NORTH;
    private int branchLen;
    private int obstacles;
    private int sinceDeposit;
    private int walkTicks;
    @Nullable
    private BlockPos breakPos;
    private int breakTicks;
    private int breakNeeded;
    private int lastStage = -1;
    /** v8 §50: the tunnel was started at the owner's mine flag (dig straight in its facing direction). */
    private boolean atFlag;
    private Direction flagDir = Direction.NORTH;
    @Nullable
    private BlockPos flagPos;

    PieceMiner(WhitePieceEntity piece) { this.piece = piece; }

    public String statusKey() {
        return switch (state) {
            case WALK -> "walk";
            case DIG -> "dig";
            case RETURN -> "return";
        };
    }

    void reset() {
        clearBreak();
        state = State.WALK;
    }

    private static boolean isPickaxe(ItemStack s) { return !s.isEmpty() && s.is(ItemTags.PICKAXES); }

    /** One server tick of the job (only while the piece's effective order is MINE and it has a base). */
    void tick(ServerLevel level, BlockPos base) {
        ItemStack tool = piece.pickaxe();
        sinceDeposit++;
        if (!isPickaxe(tool) && state != State.RETURN) { clearBreak(); state = State.RETURN; walkTicks = 0; }
        if (state == State.RETURN && !piece.bag().isEmpty() && piece.deliveryTarget(level) != null) {
            // §54: bring the ores to the owner instead of the base chest, then go back to the tunnel
            piece.setDepositPending(true);
            sinceDeposit = 0;
            walkTicks = 0;
            state = State.WALK;
            if (!isPickaxe(tool)) cursor = null;
            return;
        }
        switch (state) {
            case WALK -> walk(level, base);
            case DIG -> dig(level, base, tool);
            case RETURN -> goHome(level, base);
        }
    }

    private void walk(ServerLevel level, BlockPos base) {
        // a flag placed (or moved) after this tunnel was started: start again at the flag
        if (cursor != null && walkTicks % 20 == 0) {
            ArmyData.Flag f = flag(level);
            if (f != null ? !atFlag || f.facing() != flagDir || flagPos != null && !flagPos.equals(f.pos()) : atFlag) cursor = null;
        }
        if (cursor == null) chooseStart(level, base);
        if (cursor == null) return;
        if (!level.isLoaded(cursor)) return;
        walkTicks++;
        double d = piece.position().distanceToSqr(Vec3.atBottomCenterOf(cursor));
        if (d < 2.5) { state = State.DIG; walkTicks = 0; return; }
        if (walkTicks % 20 == 1) piece.getNavigation().moveTo(cursor.getX() + 0.5, cursor.getY(), cursor.getZ() + 0.5, 1.0);
        if (walkTicks > 300) {
            if (standable(level, cursor)) { piece.teleportNear(cursor, false); state = State.DIG; }
            else cursor = null; // tunnel got blocked: start a new one
            walkTicks = 0;
        }
    }

    /** The owner's mine flag if it is in this dimension and still there (loaded chunks). */
    @Nullable
    ArmyData.Flag flag(ServerLevel level) {
        java.util.UUID owner = piece.ownerUUID();
        if (owner == null) return null;
        ArmyData data = ArmyData.get(level.getServer());
        ArmyData.Flag f = data.flag(owner);
        if (f == null || f.dimension() != level.dimension()) return null;
        if (level.isLoaded(f.pos()) && !level.getBlockState(f.pos()).is(com.thechesspeadoor.registry.ModBlocks.MINE_FLAG)) {
            data.clearFlag(owner, f.dimension(), f.pos());
            return null;
        }
        return f;
    }

    private void chooseStart(ServerLevel level, BlockPos base) {
        ArmyData.Flag flag = flag(level);
        if (flag != null) {
            // §50: enter at the flag, tunnels fan out one block apart (lanes -1, 0, +1) in the flag's direction
            int lane = Math.floorMod(piece.getId(), 3) - 1;
            // v9 L3 shared memory: every smart miner gets its own lane
            if (piece.getIntellect() >= 3 && piece.ownerUUID() != null) lane = ArmyMemory.claimLane(piece.ownerUUID(), piece.getId(), level.getGameTime());
            Direction side = flag.facing().getClockWise();
            BlockPos start = flag.pos().relative(flag.facing()).relative(side, lane * 2);
            if (!level.isLoaded(start)) return;
            int y = Math.min(flag.pos().getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, start.getX(), start.getZ()));
            cursor = new BlockPos(start.getX(), y, start.getZ());
            dir = flag.facing();
            flagDir = flag.facing();
            flagPos = flag.pos();
            branchLen = 0;
            obstacles = 0;
            atFlag = true;
            return;
        }
        atFlag = false;
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(piece.getRandom());
        int dist = piece.getBaseRadius() + 4;
        int x = base.getX() + d.getStepX() * dist + piece.getRandom().nextInt(7) - 3;
        int z = base.getZ() + d.getStepZ() * dist + piece.getRandom().nextInt(7) - 3;
        BlockPos col = new BlockPos(x, base.getY(), z);
        if (!level.isLoaded(col)) return;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        cursor = new BlockPos(x, y, z);
        dir = d;
        branchLen = 0;
        obstacles = 0;
    }

    private static boolean standable(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
    }

    private void dig(ServerLevel level, BlockPos base, ItemStack tool) {
        if (cursor == null) { state = State.WALK; return; }
        if (sinceDeposit > RETURN_TICKS || piece.bag().getContainerSize() > 0 && bagFull()) {
            clearBreak();
            state = State.RETURN;
            walkTicks = 0;
            return;
        }
        // v9 L2: ores within reach (±4, also up/down/diagonal) are dug first
        if (piece.getIntellect() >= 2) {
            BlockPos ore = oreTarget(level, base, tool);
            if (ore != null) {
                breakBlock(level, ore, level.getBlockState(ore), tool);
                return;
            }
        }
        BlockPos next = cursor.relative(dir);
        boolean descend = cursor.getY() > BRANCH_Y;
        if (descend) next = next.below();
        if (!level.isLoaded(next)) return;
        // Cells to clear: feet + head of the next cell, plus headroom above it while descending.
        BlockPos[] cells = descend ? new BlockPos[]{next.above(2), next.above(), next} : new BlockPos[]{next.above(), next};
        for (BlockPos c : cells) {
            BlockState s = level.getBlockState(c);
            if (s.getCollisionShape(level, c).isEmpty() && s.getFluidState().isEmpty()) continue;
            if (!mayBreak(level, c, s, base, tool)) { turn(); return; }
            breakBlock(level, c, s, tool);
            return;
        }
        // Floor under the next cell: keep walking on something (place cobble from the bag if it is a hole).
        BlockState floor = level.getBlockState(next.below());
        if (floor.getCollisionShape(level, next.below()).isEmpty()) {
            if (!placeFloor(level, next.below())) { turn(); return; }
        }
        // Step into the next cell.
        piece.getNavigation().stop();
        Vec3 target = Vec3.atBottomCenterOf(next);
        Vec3 delta = target.subtract(piece.position());
        if (delta.horizontalDistanceSqr() < 0.09 && Math.abs(delta.y) < 0.6) {
            cursor = next;
            branchLen++;
            walkTicks = 0;
            if (atFlag) {
                // §50: after going around an obstacle, head back in the flag's direction
                if (dir != flagDir && branchLen >= 4) { dir = flagDir; branchLen = 0; }
            } else if (!descend && branchLen >= BRANCH_LENGTH) { dir = dir.getClockWise(); branchLen = 0; }
            return;
        }
        if (++walkTicks > 30) { piece.snapTo(target.x, target.y, target.z, piece.getYRot(), piece.getXRot()); walkTicks = 0; return; }
        piece.getMoveControl().setWantedPosition(target.x, target.y, target.z, 0.8);
    }

    private int oreScan;
    @Nullable
    private BlockPos oreTarget;

    /** v9 L2: the ore block being dug or a new one within reach; L3 respects the army's shared claims. */
    @Nullable
    private BlockPos oreTarget(ServerLevel level, BlockPos base, ItemStack tool) {
        java.util.UUID owner = piece.ownerUUID();
        boolean shared = piece.getIntellect() >= 3 && owner != null;
        if (oreTarget != null) {
            BlockState s = level.getBlockState(oreTarget);
            if (s.is(ORES) && mayBreak(level, oreTarget, s, base, tool) && piece.getEyePosition().distanceToSqr(Vec3.atCenterOf(oreTarget)) < 30) {
                return oreTarget;
            }
            if (shared) ArmyMemory.releaseOre(owner, oreTarget);
            oreTarget = null;
        }
        if (--oreScan > 0) return null;
        oreScan = 20;
        BlockPos at = piece.blockPosition();
        double best = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -4, -4), at.offset(4, 4, 4))) {
            BlockState s = level.getBlockState(p);
            if (!s.is(ORES)) continue;
            double d = piece.getEyePosition().distanceToSqr(Vec3.atCenterOf(p));
            if (d >= 30 || d >= best || !mayBreak(level, p, s, base, tool)) continue;
            if (shared && ArmyMemory.oreClaimedByOther(owner, p, piece.getId(), level.getGameTime())) continue;
            best = d;
            oreTarget = p.immutable();
        }
        if (oreTarget != null && shared) ArmyMemory.claimOre(owner, oreTarget, piece.getId(), level.getGameTime());
        return oreTarget;
    }

    private boolean bagFull() {
        for (int i = 0; i < piece.bag().getContainerSize(); i++) {
            ItemStack s = piece.bag().getItem(i);
            if (s.isEmpty() || s.getCount() < s.getMaxStackSize()) return false;
        }
        return true;
    }

    private void turn() {
        clearBreak();

        dir = dir.getClockWise();
        branchLen = 0;
        if (++obstacles > 6) {
            // Boxed in: abandon this tunnel, bring the bag home, start a new one afterwards.
            cursor = null;
            obstacles = 0;
            state = State.RETURN;
            walkTicks = 0;
        }
    }

    private boolean mayBreak(ServerLevel level, BlockPos p, BlockState s, BlockPos base, ItemStack tool) {
        if (s.hasBlockEntity() || s.getBlock() instanceof BedBlock || s.getBlock() instanceof DoorBlock) return false;
        if (!s.getFluidState().isEmpty()) return false;
        if (s.getDestroySpeed(level, p) < 0) return false;
        if (s.is(BlockTags.WITHER_IMMUNE) || s.is(BlockTags.FEATURES_CANNOT_REPLACE)) return false;
        double dx = p.getX() - base.getX(), dz = p.getZ() - base.getZ();
        int protect = atFlag ? 6 : piece.getBaseRadius(); // with a flag the player chose the spot: only the base centre is kept
        if (dx * dx + dz * dz < protect * protect) return false;
        if (s.is(com.thechesspeadoor.registry.ModBlocks.MINE_FLAG)) return false;
        for (Direction d : Direction.values()) {
            if (!level.getFluidState(p.relative(d)).isEmpty()) return false; // would let water/lava flow in
        }
        return !s.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(s);
    }

    private void breakBlock(ServerLevel level, BlockPos p, BlockState s, ItemStack held) {
        // v9 L4 tool switching: shovel for dirt/sand/gravel, axe for wood, the pickaxe for stone and ores
        ItemStack tool = piece.bestToolFor(s, held);
        if (!p.equals(breakPos)) {
            clearBreak();
            breakPos = p;
            float hardness = s.getDestroySpeed(level, p);
            float speed = Math.max(1.0F, tool.getDestroySpeed(s));
            breakNeeded = Math.max(2, (int) Math.ceil(hardness * 30.0F / speed));
            breakTicks = 0;
        }
        piece.setAction(PieceAction.MINE);
        piece.getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        if (breakTicks % 5 == 0) piece.swing(piece.pickaxeSlot() == EquipmentSlot.OFFHAND
                ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
        breakTicks++;
        int stage = Math.min(9, breakTicks * 10 / breakNeeded);
        if (stage != lastStage) { level.destroyBlockProgress(piece.getId(), p, stage); lastStage = stage; }
        if (breakTicks < breakNeeded) return;
        BlockEntity be = level.getBlockEntity(p);
        java.util.List<ItemStack> drops = Block.getDrops(s, level, p, be, piece, tool);
        boolean ore = s.is(ORES);
        if (ore) piece.addOreXp(s); // v9 L4 enchanting points
        level.levelEvent(2001, p, Block.getId(s));
        level.removeBlock(p, false);
        clearBreak();
        for (ItemStack d : drops) {
            boolean keep = ore || !(d.getItem() instanceof BlockItem) || piece.getRandom().nextInt(4) == 0;
            if (!keep) continue;
            ItemStack rest = piece.bag().addItem(d);
            if (!rest.isEmpty()) {
                piece.spawnAtLocation(level, rest);
                state = State.RETURN;
                walkTicks = 0;
            }
        }
        EquipmentSlot slot = piece.pickaxeSlot();
        if (tool != held) tool.hurtAndBreak(1, level, null, item -> {});
        else tool.hurtAndBreak(1, piece, slot == null ? EquipmentSlot.MAINHAND : slot);
    }

    private boolean placeFloor(ServerLevel level, BlockPos p) {
        if (!level.getBlockState(p).canBeReplaced()) return false;
        for (int i = 0; i < piece.bag().getContainerSize(); i++) {
            ItemStack s = piece.bag().getItem(i);
            if (s.getItem() instanceof BlockItem bi && bi.getBlock().defaultBlockState().isCollisionShapeFullBlock(level, p)
                    && !bi.getBlock().defaultBlockState().hasBlockEntity()) {
                level.setBlockAndUpdate(p, bi.getBlock().defaultBlockState());
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    private void clearBreak() {
        if (breakPos != null && piece.level() instanceof ServerLevel sl) sl.destroyBlockProgress(piece.getId(), breakPos, -1);
        breakPos = null;
        breakTicks = 0;
        lastStage = -1;
    }

    private void goHome(ServerLevel level, BlockPos base) {
        walkTicks++;
        if (piece.position().distanceToSqr(Vec3.atBottomCenterOf(base)) < 36.0) {
            ArmyManager.deposit(level, piece, base);
            sinceDeposit = 0;
            walkTicks = 0;
            state = State.WALK;
            if (!isPickaxe(piece.pickaxe())) cursor = null;
            return;
        }
        if (walkTicks % 20 == 1) piece.getNavigation().moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 1.1);
        if (walkTicks > 400) {
            // Deep in the tunnel the path home is often too long: climb out (teleport near the base).
            piece.teleportNear(base, true);
            walkTicks = 0;
        }
    }

    void save(ValueOutput out) {
        out.putInt("MineState", state.ordinal());
        out.storeNullable("MineCursor", BlockPos.CODEC, cursor);
        out.putInt("MineDir", dir.get3DDataValue());
        out.putInt("MineBranch", branchLen);
        out.putInt("MineSince", sinceDeposit);
        out.putBoolean("MineAtFlag", atFlag);
        out.putInt("MineFlagDir", flagDir.get2DDataValue());
    }

    void load(ValueInput in) {
        int st = in.getIntOr("MineState", 0);
        state = st >= 0 && st < State.values().length ? State.values()[st] : State.WALK;
        cursor = in.read("MineCursor", BlockPos.CODEC).orElse(null);
        Direction d = Direction.from3DDataValue(in.getIntOr("MineDir", 2));
        dir = d.getAxis().isHorizontal() ? d : Direction.NORTH;
        branchLen = in.getIntOr("MineBranch", 0);
        sinceDeposit = in.getIntOr("MineSince", 0);
        atFlag = in.getBooleanOr("MineAtFlag", false);
        flagDir = Direction.from2DDataValue(in.getIntOr("MineFlagDir", 2));
    }
}
