package com.thechesspeadoor.lab;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.block.GeneratorHatchBlock;
import com.thechesspeadoor.block.GeneratorSwitchBlock;
import com.thechesspeadoor.block.LabConsoleBlock;
import com.thechesspeadoor.block.LabKeypadBlock;
import com.thechesspeadoor.block.LabLampBlock;
import com.thechesspeadoor.block.entity.LabKeypadBlockEntity;
import com.thechesspeadoor.chess.Position;
import com.thechesspeadoor.entity.companion.CompanionKnightEntity;
import com.thechesspeadoor.item.LabDocuments;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.List;

/**
 * Builds the abandoned chess lab block by block (ARCHITECTURE.md section 14). Used by the natural structure
 * (one call per generated chunk, clipped to that chunk) and by {@code /chesspeadoor lab} (unclipped).
 * Layout constants live in {@link LabLayout}; everything is relative to the lab origin (min corner, floor at y=0).
 */
public final class LabBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ServerLevelAccessor level;
    private final BlockPos o;
    private final BoundingBox clip;
    private final int mainShaftTop;
    private final int exitShaftTop;
    private final RandomSource random;

    /**
     * @param mainShaftTop absolute Y of the surface above the entrance shaft (exclusive top of the shaft)
     * @param exitShaftTop absolute Y of the surface above the emergency exit shaft
     */
    public LabBuilder(ServerLevelAccessor level, BlockPos origin, BoundingBox clip, int mainShaftTop, int exitShaftTop) {
        this.level = level;
        this.o = origin.immutable();
        this.clip = clip;
        this.mainShaftTop = mainShaftTop;
        this.exitShaftTop = exitShaftTop;
        this.random = RandomSource.create(origin.asLong() ^ 0x4941L);
    }

    /** Full bounding box of a lab at {@code origin} (incl. the shafts up to the surface). */
    public static BoundingBox boundingBox(BlockPos origin, int mainShaftTop, int exitShaftTop) {
        int top = Math.max(origin.getY() + LabLayout.HALL_TOP + 1, Math.max(mainShaftTop, exitShaftTop) + 2);
        return new BoundingBox(origin.getX() - 1, origin.getY() - 2, origin.getZ() - 1,
                origin.getX() + LabLayout.SIZE, top, origin.getZ() + LabLayout.SIZE);
    }

    // ================================================================== primitives

    private BlockPos at(int x, int y, int z) {
        return o.offset(x, y, z);
    }

    private boolean inside(BlockPos p) {
        return clip.isInside(p);
    }

    private void set(int x, int y, int z, BlockState s) {
        BlockPos p = at(x, y, z);
        if (inside(p)) level.setBlock(p, s, FLAGS);
    }

    private void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    set(x, y, z, s);
                }
            }
        }
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        fill(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
    }

    private void air(int x1, int y1, int z1, int x2, int y2, int z2) {
        fill(x1, y1, z1, x2, y2, z2, Blocks.AIR);
    }

    @org.jetbrains.annotations.Nullable
    private BlockEntity blockEntity(int x, int y, int z) {
        BlockPos p = at(x, y, z);
        return inside(p) ? level.getBlockEntity(p) : null;
    }

    /** A room: lab_floor at y=0, air y=1..top, lamps in the ceiling (y=top+1). */
    private void room(int x1, int z1, int x2, int z2, int top) {
        fill(x1, 0, z1, x2, 0, z2, ModBlocks.LAB_FLOOR);
        air(x1, 1, z1, x2, top, z2);
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                if (Math.floorMod(x, 5) == 2 && Math.floorMod(z, 5) == 2) {
                    set(x, top + 1, z, ModBlocks.LAB_LAMP.defaultBlockState().setValue(LabLampBlock.LIT, random.nextInt(4) != 0));
                }
            }
        }
    }

    private void chest(int x, int y, int z, Direction facing, List<ItemStack> items) {
        set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        if (blockEntity(x, y, z) instanceof BaseContainerBlockEntity c) {
            int slot = 0;
            for (ItemStack s : items) {
                if (slot >= c.getContainerSize()) break;
                // scatter the items a little
                int target = Math.min(c.getContainerSize() - 1, slot * 2 + random.nextInt(2));
                while (!c.getItem(target).isEmpty() && target < c.getContainerSize() - 1) target++;
                c.setItem(target, s);
                slot++;
            }
        }
    }

    private static MutableComponent tr(String key) {
        return Component.translatable("lab.thechesspeadoor." + key);
    }

    private void signText(int x, int y, int z, DyeColor color, boolean glow, Component... lines) {
        BlockPos p = at(x, y, z);
        if (!inside(p) || !(level.getBlockEntity(p) instanceof SignBlockEntity sign)) return;
        Component[] front = new Component[4];
        Component[] back = new Component[4];
        for (int i = 0; i < 4; i++) {
            front[i] = i < lines.length ? lines[i] : Component.empty();
            back[i] = Component.empty();
        }
        SignText text = new SignText(front, back, color, glow);
        CompoundTag tag = new CompoundTag();
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        SignText.DIRECT_CODEC.encodeStart(ops, text).result().ifPresent(t -> tag.put("front_text", t));
        tag.putBoolean("is_waxed", true);
        sign.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        sign.setChanged();
    }

    /** Sign on the wall block behind it; {@code facing} = the way the text faces. */
    private void wallSign(int x, int y, int z, Direction facing, DyeColor color, Component... lines) {
        set(x, y, z, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        signText(x, y, z, color, true, lines);
    }

    /** Standing sign; rotation 0 = text faces south (+z), 4 = west, 8 = north, 12 = east. */
    private void standingSign(int x, int y, int z, int rotation, DyeColor color, boolean glow, Component... lines) {
        set(x, y, z, Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation));
        signText(x, y, z, color, glow, lines);
    }

    private void ladder(int x, int y1, int y2, int z, Direction facing) {
        for (int y = y1; y <= y2; y++) set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
    }

    private void door(int x, int y, int z, Direction facing, Block door) {
        BlockState s = door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
                .setValue(DoorBlock.OPEN, false);
        set(x, y, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void bed(int x, int z, Direction headDir) {
        BlockState s = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, headDir);
        set(x, 1, z, s.setValue(BedBlock.PART, BedPart.FOOT));
        set(x + headDir.getStepX(), 1, z + headDir.getStepZ(), s.setValue(BedBlock.PART, BedPart.HEAD));
    }

    private void console(int x, int y, int z, Direction facing) {
        set(x, y, z, ModBlocks.LAB_CONSOLE.defaultBlockState().setValue(LabConsoleBlock.FACING, facing));
    }

    private void cobwebs(int x1, int y1, int z1, int x2, int y2, int z2, int count) {
        for (int i = 0; i < count; i++) {
            int x = x1 + random.nextInt(x2 - x1 + 1), y = y1 + random.nextInt(y2 - y1 + 1), z = z1 + random.nextInt(z2 - z1 + 1);
            BlockPos p = at(x, y, z);
            if (inside(p) && level.getBlockState(p).isAir()) level.setBlock(p, Blocks.COBWEB.defaultBlockState(), FLAGS);
        }
    }

    /** A dormant (NoAI, silent, invulnerable, persistent) mob at the centre of block (x,z) standing on y. */
    private <T extends Mob> T dormant(EntityType<T> type, double x, int y, double z, float yaw) {
        BlockPos p = at((int) Math.floor(x), y, (int) Math.floor(z));
        if (!inside(p)) return null;
        T mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null) return null;
        mob.snapTo(o.getX() + x, o.getY() + y, o.getZ() + z, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.setInvulnerable(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    // ================================================================== build

    public void build() {
        shell();
        reception();
        corridor();
        specimenHall();
        medicalBay();
        offices();
        observationHall();
        archive();
        equipment();
        staffSection();
        emergencyExit();
        generatorHall();
        shafts();
    }

    /** One big block of lab wall; the rooms are carved out of it. */
    private void shell() {
        fill(0, -1, 0, LabLayout.SIZE - 1, 6, LabLayout.SIZE - 1, ModBlocks.LAB_WALL);
        fill(38, 7, 49, LabLayout.SIZE - 1, LabLayout.HALL_TOP + 1, LabLayout.SIZE - 1, ModBlocks.LAB_WALL);
    }

    private void reception() {
        room(22, 1, 37, 8, 5);
        console(30, 1, 6, Direction.NORTH);
        console(31, 1, 6, Direction.NORTH);
        fill(29, 1, 7, 32, 1, 7, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        wallSign(30, 3, 1, Direction.SOUTH, DyeColor.LIGHT_BLUE, tr("sign.lab_name.1"), tr("sign.lab_name.2"), tr("sign.lab_name.3"));
        chest(36, 1, 2, Direction.WEST, List.of(LabDocuments.create(LabDocuments.RECEPTION_MEMO),
                LabDocuments.create(LabDocuments.PERSONNEL_NOTICE), LabDocuments.create(LabDocuments.PROJECT_HISTORY),
                new ItemStack(Items.BREAD, 3), new ItemStack(Items.TORCH, 8), new ItemStack(Items.PAPER, 5)));
        set(26, 1, 8, Blocks.BARREL);
        set(27, 1, 8, Blocks.BARREL);
        cobwebs(22, 3, 1, 37, 5, 8, 6);
    }

    private void corridor() {
        room(28, 9, 31, 48, 5);
        // door openings (3 high, 2 wide) into the side rooms
        for (int z : new int[]{17, 32, 43}) {
            air(27, 1, z, 27, 3, z + 1);
            air(32, 1, z, 32, 3, z + 1);
        }
        wallSign(28, 4, 17, Direction.EAST, DyeColor.WHITE, tr("sign.specimens"));
        wallSign(31, 4, 17, Direction.WEST, DyeColor.WHITE, tr("sign.observation"));
        wallSign(28, 4, 32, Direction.EAST, DyeColor.WHITE, tr("sign.medical"));
        wallSign(31, 4, 32, Direction.WEST, DyeColor.WHITE, tr("sign.archive"));
        wallSign(28, 4, 43, Direction.EAST, DyeColor.WHITE, tr("sign.personnel"));
        wallSign(31, 4, 43, Direction.WEST, DyeColor.WHITE, tr("sign.equipment"));
        // scratches of the monster on the way out
        fill(28, 1, 24, 28, 1, 26, Blocks.GRAVEL.defaultBlockState());
        cobwebs(28, 4, 9, 31, 5, 48, 10);
        // the staff section: iron door + keypad (LabLayout.STAFF_DOOR / STAFF_KEYPAD)
        door(29, 1, 49, Direction.NORTH, Blocks.IRON_DOOR);
        set(30, 1, 49, ModBlocks.LAB_WALL);
        set(LabLayout.STAFF_KEYPAD.getX(), LabLayout.STAFF_KEYPAD.getY(), LabLayout.STAFF_KEYPAD.getZ(),
                ModBlocks.LAB_KEYPAD.defaultBlockState().setValue(LabKeypadBlock.FACING, Direction.NORTH));
        if (blockEntity(LabLayout.STAFF_KEYPAD.getX(), LabLayout.STAFF_KEYPAD.getY(), LabLayout.STAFF_KEYPAD.getZ())
                instanceof LabKeypadBlockEntity k) {
            k.setCode(LabPuzzle.STAFF_CODE);
            k.setStaff(true);
            k.setLabOrigin(o);
        }
        wallSign(28, 3, 48, Direction.NORTH, DyeColor.RED, tr("sign.staff.1"), tr("sign.staff.2"), tr("sign.staff.3"));
    }

    private void specimenHall() {
        room(1, 9, 26, 26, 5);
        String[] names = {"pawn", "knight", "bishop", "rook", "queen", "king"};
        EntityType<?>[] types = {ModEntities.PAWN, ModEntities.KNIGHT, ModEntities.BISHOP, ModEntities.ROOK, ModEntities.QUEEN, ModEntities.KING};
        // west row: chambers facing east
        for (int i = 0; i < 3; i++) {
            int z0 = 10 + 5 * i;
            fill(1, 0, z0, 5, 4, z0 + 4, ModBlocks.LAB_WALL);
            air(2, 1, z0 + 1, 4, 3, z0 + 3);
            fill(2, 0, z0 + 1, 4, 0, z0 + 3, ModBlocks.LAB_FLOOR);
            fill(5, 1, z0 + 1, 5, 3, z0 + 3, ModBlocks.LAB_GLASS);
            wallSign(6, 4, z0 + 2, Direction.EAST, DyeColor.WHITE, tr("sign.specimen"), Component.literal("0" + (i + 1)),
                    tr("piece." + names[i]), tr("sign.dormant"));
            dormant((EntityType<? extends Mob>) types[i], 3.5, 1, z0 + 2.5, -90.0F);
        }
        // north row: chambers facing south
        for (int j = 0; j < 3; j++) {
            int x0 = 8 + 5 * j;
            fill(x0, 0, 9, x0 + 4, 4, 13, ModBlocks.LAB_WALL);
            air(x0 + 1, 1, 10, x0 + 3, 3, 12);
            fill(x0 + 1, 0, 10, x0 + 3, 0, 12, ModBlocks.LAB_FLOOR);
            fill(x0 + 1, 1, 13, x0 + 3, 3, 13, ModBlocks.LAB_GLASS);
            wallSign(x0 + 2, 4, 14, Direction.SOUTH, DyeColor.WHITE, tr("sign.specimen"), Component.literal("0" + (j + 4)),
                    tr("piece." + names[j + 3]), tr("sign.dormant"));
            dormant((EntityType<? extends Mob>) types[j + 3], x0 + 2.5, 1, 11.5, 0.0F);
        }
        // the broken chamber (subject zero): cracked glass with holes, debris everywhere
        int bx1 = 14, bz1 = 17, bx2 = 22, bz2 = 25;
        for (int x = bx1; x <= bx2; x++) {
            for (int z = bz1; z <= bz2; z++) {
                boolean edge = x == bx1 || x == bx2 || z == bz1 || z == bz2;
                for (int y = 1; y <= 5; y++) {
                    if (edge) {
                        int r = random.nextInt(10);
                        set(x, y, z, r < 4 ? Blocks.AIR.defaultBlockState() : ModBlocks.CRACKED_LAB_GLASS.defaultBlockState());
                    }
                }
            }
        }
        // the hole it broke through, facing the door
        air(bx2, 1, 20, bx2, 4, 22);
        for (int i = 0; i < 18; i++) {
            int x = bx1 - 3 + random.nextInt(bx2 - bx1 + 7), z = bz1 - 2 + random.nextInt(bz2 - bz1 + 4);
            if (x < 1 || x > 26 || z < 9 || z > 26) continue;
            BlockPos p = at(x, 1, z);
            if (inside(p) && level.getBlockState(p).isAir()) {
                int r = random.nextInt(4);
                set(x, 1, z, r == 0 ? Blocks.GRAVEL.defaultBlockState() : r == 1 ? ModBlocks.CRACKED_LAB_GLASS.defaultBlockState()
                        : r == 2 ? Blocks.IRON_BARS.defaultBlockState() : Blocks.COBWEB.defaultBlockState());
            }
        }
        fill(bx1 + 3, 1, bz1 + 3, bx1 + 5, 1, bz1 + 5, Blocks.AIR.defaultBlockState());
        set(bx1 + 4, 0, bz1 + 4, Blocks.CRACKED_STONE_BRICKS);
        wallSign(24, 3, 26, Direction.NORTH, DyeColor.RED, tr("sign.subject_zero.1"), tr("sign.subject_zero.2"), tr("sign.subject_zero.3"));
        cobwebs(1, 3, 9, 26, 5, 26, 14);
    }

    private void medicalBay() {
        room(1, 28, 26, 37, 5);
        BlockPos sink = LabLayout.MEDICAL_SINK;
        set(sink.getX(), sink.getY(), sink.getZ(), Blocks.WATER_CAULDRON.defaultBlockState());
        bed(2, 35, Direction.NORTH);
        bed(4, 35, Direction.NORTH);
        bed(6, 35, Direction.NORTH);
        for (int x = 10; x <= 14; x += 2) set(x, 1, 28, Blocks.BREWING_STAND);
        fill(16, 1, 28, 20, 1, 28, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        // rugs: one of them hides the doctor's stash (LabLayout.STASH_TRAPDOOR)
        BlockPos td = LabLayout.STASH_TRAPDOOR;
        set(td.getX(), td.getY() - 1, td.getZ(), Blocks.AIR);
        chest(td.getX(), td.getY() - 1, td.getZ(), Direction.NORTH, List.of(new ItemStack(ModItems.KING_PICKAXE),
                new ItemStack(ModItems.KNIGHT_BOOTS), new ItemStack(Items.GOLDEN_APPLE, 2),
                LabDocuments.create(LabDocuments.VOLUNTEER_LETTER)));
        set(td.getX(), td.getY(), td.getZ(), Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH).setValue(TrapDoorBlock.OPEN, false));
        set(td.getX(), 1, td.getZ(), Blocks.WHITE_CARPET);
        set(12, 1, 30, Blocks.WHITE_CARPET);
        set(3, 1, 31, Blocks.WHITE_CARPET);
        set(20, 1, 34, Blocks.WHITE_CARPET);
        set(15, 1, 36, Blocks.WHITE_CARPET);
        ItemStack sedative = PotionContents.createItemStack(Items.POTION, Potions.WEAKNESS);
        sedative.set(DataComponents.CUSTOM_NAME, tr("vial.sedative").withStyle(ChatFormatting.WHITE));
        ItemStack stimulant = PotionContents.createItemStack(Items.POTION, Potions.SLOWNESS);
        stimulant.set(DataComponents.CUSTOM_NAME, tr("vial.stimulant").withStyle(ChatFormatting.WHITE));
        ItemStack serum = PotionContents.createItemStack(Items.POTION, Potions.STRONG_HEALING);
        serum.set(DataComponents.CUSTOM_NAME, tr("vial.control").withStyle(ChatFormatting.WHITE));
        chest(24, 1, 36, Direction.NORTH, List.of(LabDocuments.create(LabDocuments.DOCTOR_LOG), sedative, stimulant, serum,
                new ItemStack(Items.GLASS_BOTTLE, 4)));
        wallSign(sink.getX(), 3, 28, Direction.SOUTH, DyeColor.WHITE, tr("sign.medical"));
        cobwebs(1, 3, 28, 26, 5, 37, 6);
    }

    private void offices() {
        // office A (open)
        room(14, 39, 26, 48, 5);
        console(20, 1, 41, Direction.WEST);
        console(20, 1, 46, Direction.WEST);
        set(21, 1, 41, Blocks.OAK_STAIRS);
        set(21, 1, 46, Blocks.OAK_STAIRS);
        chest(25, 1, 39, Direction.SOUTH, List.of(LabDocuments.create(LabDocuments.PERSONNEL_NOTICE), new ItemStack(Items.CLOCK),
                new ItemStack(Items.PAPER, 3)));
        // office B (the personnel files) behind its own keypad
        room(1, 39, 12, 48, 5);
        door(13, 1, 43, Direction.EAST, Blocks.IRON_DOOR);
        BlockPos kp = LabLayout.OFFICE_KEYPAD;
        set(kp.getX(), kp.getY(), kp.getZ(), ModBlocks.LAB_KEYPAD.defaultBlockState().setValue(LabKeypadBlock.FACING, Direction.EAST));
        if (blockEntity(kp.getX(), kp.getY(), kp.getZ()) instanceof LabKeypadBlockEntity k) {
            k.setCode(LabPuzzle.OFFICE_CODE);
            k.setStaff(false);
        }
        wallSign(14, 2, 42, Direction.EAST, DyeColor.YELLOW, tr("sign.office.1"), tr("sign.office.2"), tr("sign.office.3"), tr("sign.office.4"));
        for (int z = 39; z <= 48; z += 2) set(1, 1, z, Blocks.BARREL);
        console(6, 1, 44, Direction.EAST);
        chest(2, 1, 46, Direction.EAST, List.of(LabDocuments.create(LabDocuments.SUBJECT_DOSSIER), new ItemStack(Items.PAPER, 2)));
        cobwebs(1, 3, 39, 26, 5, 48, 6);
    }

    private void observationHall() {
        room(33, 9, 57, 26, 5);
        // the floor board: 8x8 squares of 2x2 blocks, a1 at the south-west (LabLayout.boardSquare)
        for (int f = 0; f < 8; f++) {
            for (int r = 0; r < 8; r++) {
                BlockPos sq = LabLayout.boardSquare(f, r);
                Block b = (f + r) % 2 == 0 ? Blocks.BLACK_CONCRETE : Blocks.WHITE_CONCRETE;
                fill(sq.getX(), 0, sq.getZ(), sq.getX() + 1, 0, sq.getZ() + 1, b);
            }
        }
        // coordinates
        for (int f = 0; f < 8; f++) {
            BlockPos sq = LabLayout.boardSquare(f, 0);
            standingSign(sq.getX(), 1, sq.getZ() + 2, 0, DyeColor.WHITE, false, Component.literal(String.valueOf((char) ('a' + f))));
        }
        for (int r = 0; r < 8; r++) {
            BlockPos sq = LabLayout.boardSquare(0, r);
            standingSign(sq.getX() - 1, 1, sq.getZ() + 1, 0, DyeColor.WHITE, false, Component.literal(String.valueOf(r + 1)));
        }
        // the position: a sign on every occupied square, the black pieces stand there as dormant statues
        Position pos = new Position(LabPuzzle.FLOOR_FEN);
        String[] keys = {"pawn", "knight", "bishop", "rook", "queen", "king"};
        EntityType<?>[] types = {ModEntities.PAWN, ModEntities.KNIGHT, ModEntities.BISHOP, ModEntities.ROOK, ModEntities.QUEEN, ModEntities.KING};
        for (int sqi = 0; sqi < 64; sqi++) {
            int piece = pos.board[sqi];
            if (piece == Position.NO_PIECE) continue;
            int f = sqi & 7, r = sqi >>> 3;
            BlockPos sq = LabLayout.boardSquare(f, r);
            boolean white = Position.colorOf(piece) == Position.WHITE;
            int type = Position.typeOf(piece);
            standingSign(sq.getX(), 1, sq.getZ() + 1, 0, white ? DyeColor.WHITE : DyeColor.GRAY, white,
                    tr(white ? "board.white" : "board.black").withStyle(white ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY),
                    tr("piece." + keys[type]));
            if (!white) {
                dormant((EntityType<? extends Mob>) types[type], sq.getX() + 1.5, 1, sq.getZ() + 0.6, 180.0F);
            }
        }
        wallSign(45, 3, 26, Direction.NORTH, DyeColor.LIGHT_BLUE, tr("sign.board.1"), tr("sign.board.2"), tr("sign.board.3"), tr("sign.board.4"));
        cobwebs(33, 4, 9, 57, 5, 26, 8);
    }

    private void archive() {
        room(33, 28, 57, 37, 5);
        for (int x = 34; x <= 56; x++) {
            if (x == 45 || x == 46) continue;
            fill(x, 1, 37, x, 3, 37, Blocks.BOOKSHELF);
        }
        for (int z = 30; z <= 35; z++) {
            fill(40, 1, z, 40, 2, z, Blocks.BOOKSHELF);
            fill(51, 1, z, 51, 2, z, Blocks.BOOKSHELF);
        }
        chest(35, 1, 36, Direction.NORTH, List.of(LabDocuments.create(LabDocuments.PROTOCOL_F92),
                LabDocuments.create(LabDocuments.ARCHIVE_NOTE), LabDocuments.create(LabDocuments.PROJECT_HISTORY),
                LabDocuments.create(LabDocuments.INFECTION_REPORT),
                new ItemStack(Items.PAPER, 6)));
        // the head archivist's cabinet: 5 levers on the north wall (LabLayout.LEVERS), hidden chest in the east wall
        for (BlockPos l : LabLayout.LEVERS) {
            set(l.getX(), l.getY(), l.getZ(), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                    .setValue(LeverBlock.FACING, Direction.SOUTH).setValue(LeverBlock.POWERED, false));
        }
        wallSign(46, 3, 28, Direction.SOUTH, DyeColor.YELLOW, tr("sign.cabinet.1"), tr("sign.cabinet.2"));
        cabinet(LabLayout.CABINET_CHEST, List.of(new ItemStack(ModItems.QUEEN_TRIBOW), new ItemStack(ModItems.KNIGHT_HELMET),
                new ItemStack(Items.ARROW, 32), new ItemStack(Items.SPECTRAL_ARROW, 8)));
        cobwebs(33, 3, 28, 57, 5, 37, 6);
    }

    /** A hidden chest in the east outer wall; the wall cells in front of it open when the riddle is solved. */
    private void cabinet(BlockPos chestPos, List<ItemStack> items) {
        set(chestPos.getX(), chestPos.getY() + 1, chestPos.getZ(), Blocks.AIR);
        chest(chestPos.getX(), chestPos.getY(), chestPos.getZ(), Direction.WEST, items);
        set(chestPos.getX() - 1, chestPos.getY(), chestPos.getZ(), ModBlocks.LAB_WALL);
        set(chestPos.getX() - 1, chestPos.getY() + 1, chestPos.getZ(), ModBlocks.LAB_WALL);
    }

    private void equipment() {
        room(33, 39, 57, 48, 5);
        console(34, 1, 39, Direction.SOUTH);
        console(35, 1, 39, Direction.SOUTH);
        set(37, 1, 39, Blocks.DROPPER.defaultBlockState());
        set(38, 1, 39, Blocks.PISTON.defaultBlockState());
        set(39, 1, 39, Blocks.CHIPPED_ANVIL.defaultBlockState());
        set(41, 1, 39, Blocks.CAULDRON.defaultBlockState());
        set(36, 1, 48, Blocks.SCAFFOLDING.defaultBlockState());
        chest(34, 1, 47, Direction.EAST, List.of(LabDocuments.create(LabDocuments.TECHNICIAN_NOTE), new ItemStack(Items.IRON_INGOT, 4),
                new ItemStack(Items.REDSTONE, 6), new ItemStack(Items.IRON_NUGGET, 9)));
        // the knight's-tour plates (5x5 grid, files a-e west->east, ranks 1-5 south->north)
        for (String sq : LabPuzzle.KNIGHT_PATH) plate(sq);
        for (String sq : LabPuzzle.KNIGHT_DECOYS) plate(sq);
        for (int f = 0; f < 5; f++) {
            BlockPos p = LabLayout.gridSquare((char) ('a' + f) + "1");
            standingSign(p.getX(), 1, p.getZ() + 1, 0, DyeColor.WHITE, false, Component.literal(String.valueOf((char) ('a' + f))));
        }
        for (int r = 1; r <= 5; r++) {
            BlockPos p = LabLayout.gridSquare("a" + r);
            standingSign(p.getX() - 1, 1, p.getZ(), 0, DyeColor.WHITE, false, Component.literal(String.valueOf(r)));
        }
        wallSign(57, 3, 43, Direction.WEST, DyeColor.YELLOW, tr("sign.locker.1"), tr("sign.locker.2"));
        cabinet(LabLayout.LOCKER_CHEST, List.of(new ItemStack(ModItems.BISHOP_SWORD), new ItemStack(ModItems.KNIGHT_CHESTPLATE),
                new ItemStack(Items.COOKED_BEEF, 4)));
        cobwebs(33, 3, 39, 57, 5, 48, 6);
    }

    private void plate(String square) {
        BlockPos p = LabLayout.gridSquare(square);
        set(p.getX(), p.getY(), p.getZ(), Blocks.STONE_PRESSURE_PLATE);
    }

    private void staffSection() {
        room(22, 50, 37, 57, 5);
        air(38, 1, 53, 38, 3, 54);
        air(21, 1, 54, 21, 3, 55);
        bed(23, 51, Direction.EAST);
        bed(23, 53, Direction.EAST);
        set(26, 1, 57, Blocks.BARREL);
        set(27, 1, 57, Blocks.BARREL);
        console(33, 1, 50, Direction.SOUTH);
        chest(36, 1, 56, Direction.WEST, List.of(new ItemStack(ModItems.ROOK_SHIELD), new ItemStack(ModItems.KNIGHT_LEGGINGS),
                LabDocuments.create(LabDocuments.INCIDENT_REPORT), LabDocuments.create(LabDocuments.KNIGHT_NOTE),
                new ItemStack(Items.BREAD, 4)));
        wallSign(29, 3, 50, Direction.SOUTH, DyeColor.RED, tr("sign.staff_inside.1"), tr("sign.staff_inside.2"));
        cobwebs(22, 3, 50, 37, 5, 57, 5);
    }

    private void emergencyExit() {
        fill(2, 0, 54, 20, 0, 55, ModBlocks.LAB_FLOOR);
        air(2, 1, 54, 20, 3, 55);
        set(10, 4, 54, ModBlocks.LAB_LAMP.defaultBlockState().setValue(LabLampBlock.LIT, false));
        wallSign(5, 2, 55, Direction.NORTH, DyeColor.GREEN, tr("sign.exit.1"), tr("sign.exit.2"));
        for (int x = 4; x <= 18; x += 4) {
            BlockPos p = at(x, 1, 55);
            if (inside(p)) level.setBlock(p, random.nextBoolean() ? Blocks.COBWEB.defaultBlockState() : Blocks.GRAVEL.defaultBlockState(), FLAGS);
        }
    }

    private void generatorHall() {
        int top = LabLayout.HALL_TOP;
        room(39, 50, 57, 58, top);
        // generator body
        fill(48, 0, 51, 55, 7, 57, ModBlocks.GENERATOR_CASING);
        for (int z : new int[]{52, 56}) set(48, 5, z, ModBlocks.GENERATOR_CORE);
        set(48, 5, 54, ModBlocks.GENERATOR_CORE);
        fill(51, 8, 53, 52, 8, 55, ModBlocks.GENERATOR_CORE);
        for (int x : new int[]{50, 53}) {
            for (int y = 8; y <= top; y++) set(x, y, 52, Blocks.IRON_CHAIN.defaultBlockState());
        }
        fill(56, 1, 51, 57, 1, 51, Blocks.IRON_BARS.defaultBlockState());
        // the knight's glass chamber, attached to the generator's west face
        BlockPos min = LabLayout.CHAMBER_MIN, max = LabLayout.CHAMBER_MAX;
        fill(min.getX() - 1, 0, min.getZ() - 1, max.getX() + 1, 0, max.getZ() + 1, ModBlocks.GENERATOR_CASING);
        fill(min.getX() - 1, 1, min.getZ() - 1, min.getX() - 1, max.getY() + 1, max.getZ() + 1, ModBlocks.LAB_GLASS);
        fill(min.getX() - 1, 1, min.getZ() - 1, max.getX(), max.getY() + 1, min.getZ() - 1, ModBlocks.LAB_GLASS);
        fill(min.getX() - 1, 1, max.getZ() + 1, max.getX(), max.getY() + 1, max.getZ() + 1, ModBlocks.LAB_GLASS);
        fill(min.getX() - 1, max.getY() + 1, min.getZ() - 1, max.getX(), max.getY() + 1, max.getZ() + 1, ModBlocks.LAB_GLASS);
        air(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
        BlockPos hatch = LabLayout.HATCH;
        set(hatch.getX(), hatch.getY(), hatch.getZ(), ModBlocks.GENERATOR_HATCH.defaultBlockState()
                .setValue(GeneratorHatchBlock.HALF, Half.TOP).setValue(GeneratorHatchBlock.FACING, Direction.WEST)
                .setValue(GeneratorHatchBlock.OPEN, false));
        // wires from the generator into the chamber
        set(max.getX(), max.getY(), min.getZ(), Blocks.IRON_CHAIN.defaultBlockState());
        set(max.getX(), max.getY(), max.getZ(), Blocks.IRON_CHAIN.defaultBlockState());
        // ladder up to the chamber roof (to reach the hatch)
        ladder(min.getX() - 2, 1, max.getY() + 1, min.getZ() + 1, Direction.WEST);
        // the switch (needs the staff keypad)
        BlockPos sw = LabLayout.SWITCH;
        set(sw.getX(), sw.getY(), sw.getZ(), ModBlocks.GENERATOR_SWITCH.defaultBlockState()
                .setValue(GeneratorSwitchBlock.FACING, Direction.WEST).setValue(GeneratorSwitchBlock.POWERED, false));
        wallSign(sw.getX(), 3, 50, Direction.SOUTH, DyeColor.RED, tr("sign.switch.1"), tr("sign.switch.2"), tr("sign.switch.3"));
        // the knight
        BlockPos kp = at(min.getX() + 1, min.getY(), min.getZ() + 1);
        if (inside(kp)) {
            CompanionKnightEntity knight = ModEntities.COMPANION_KNIGHT.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (knight != null) {
                knight.snapTo(kp.getX() + 0.5, kp.getY(), kp.getZ() + 0.5, 90.0F, 0.0F);
                knight.setCaptive(at(min.getX(), min.getY(), min.getZ()), at(max.getX(), max.getY(), max.getZ()),
                        at(hatch.getX(), hatch.getY(), hatch.getZ()));
                level.addFreshEntity(knight);
            }
        }
        cobwebs(39, top - 2, 50, 57, top, 58, 8);
    }

    private void shafts() {
        // entrance: 2x2 shaft from the reception up to the surface, ladder on the north side
        shaft(23, 1, 24, 2, mainShaftTop, Direction.SOUTH, 23, 1);
        // emergency exit at the west end of the escape corridor, ladder on the west side
        shaft(2, 54, 3, 55, exitShaftTop, Direction.EAST, 2, 54);
    }

    private void shaft(int x1, int z1, int x2, int z2, int surfaceY, Direction ladderFacing, int lx, int lz) {
        int topRel = surfaceY - o.getY();
        if (topRel <= 6) topRel = 7;
        // lining
        fill(x1 - 1, 6, z1 - 1, x2 + 1, topRel, z2 + 1, ModBlocks.LAB_WALL);
        air(x1, 1, z1, x2, topRel + 1, z2);
        ladder(lx, 1, topRel, lz, ladderFacing);
        // the shaft head on the surface: a ring of mossy cobblestone
        for (int x = x1 - 1; x <= x2 + 1; x++) {
            for (int z = z1 - 1; z <= z2 + 1; z++) {
                boolean ring = x == x1 - 1 || x == x2 + 1 || z == z1 - 1 || z == z2 + 1;
                if (ring) set(x, topRel + 1, z, Blocks.MOSSY_COBBLESTONE_SLAB);
            }
        }
        TheChessPeaDoor.LOGGER.debug("Lab shaft at {} up to {}", at(x1, 0, z1), surfaceY);
    }
}
