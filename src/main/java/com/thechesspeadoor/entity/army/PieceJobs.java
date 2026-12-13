package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModItems;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v9 §60 side jobs of smart white pieces, run by the army task goal between orders:
 * L3 {@code SMELT} (raw ores in a furnace near the base, places one from 8 cobblestone if there is none) and
 * {@code TABLE} (before mining: chop a tree, place a crafting table, work at it, break it again);
 * L4 {@code FARM} (hoe: farmland + seeds near water, harvest ripe crops), {@code ENCHANT} (enchanting table + lapis + ore
 * XP), {@code MECHANISM} (pressure plates on both sides of a base door = an automatic door) and {@code NETHER} (a trip
 * through a nearby nether portal for ancient debris — simplified: the piece vanishes into the portal for 2 minutes and
 * comes back with netherite scrap, turning scrap + gold into netherite and upgrading its diamond gear).
 */
public final class PieceJobs {
    enum Job { NONE, SMELT, TABLE, FARM, ENCHANT, MECHANISM, NETHER }

    private static final int NETHER_TRIP = 2400, NETHER_COOLDOWN = 24000;

    private final WhitePieceEntity piece;
    private Job job = Job.NONE;
    @Nullable
    private BlockPos target;
    private int ticks, step, walk, cooldown = 100;
    private int fuel;
    private boolean tableDone;
    private long lastNether = -NETHER_COOLDOWN;
    private int away;

    PieceJobs(WhitePieceEntity piece) { this.piece = piece; }

    public boolean active() { return job != Job.NONE; }

    public boolean away() { return away > 0; }

    public String name() { return job.name(); }

    /** A MINE order was given: chop a tree for a crafting table first (L3). */
    void onMineOrder() { tableDone = false; }

    void stop() {
        if (away > 0) returnFromNether();
        job = Job.NONE;
        target = null;
    }

    private void set(Job j, @Nullable BlockPos t) {
        job = j;
        target = t == null ? null : t.immutable();
        ticks = 0;
        step = 0;
        walk = 0;
    }

    private void done(int cool) {
        job = Job.NONE;
        target = null;
        cooldown = cool;
        piece.getNavigation().stop();
    }

    // ------------------------------------------------------------------ choosing a job

    /** Every tick from the entity: picks a job now and then while the piece is free. */
    void consider(ServerLevel level) {
        if (job != Job.NONE || --cooldown > 0) return;
        cooldown = 100;
        int iq = piece.getIntellect();
        if (iq < 3 || piece.getTarget() != null || piece.isDepositPending() || piece.crafter().active() || piece.isPieceSleeping()) return;
        ArmyOrder o = piece.effectiveOrder();
        BlockPos base = piece.getBase();
        boolean home = base != null && piece.position().distanceToSqr(Vec3.atCenterOf(base)) < 40 * 40;
        if (o == ArmyOrder.MINE && !tableDone) {
            if (findBlock(level, piece.blockPosition(), 16, 8, s -> s.is(Blocks.CRAFTING_TABLE)) != null) { tableDone = true; }
            else {
                BlockPos log = findBlock(level, piece.blockPosition(), 16, 8, s -> s.is(BlockTags.LOGS));
                tableDone = true;
                if (log != null) { set(Job.TABLE, log); return; }
            }
        }
        if (!home || o != ArmyOrder.GUARD && o != ArmyOrder.MINE) return;
        if (smeltables() > 0 && fuelUnits() > 0) {
            BlockPos furnace = findBlock(level, base, 24, 8, s -> s.getBlock() instanceof AbstractFurnaceBlock);
            if (furnace != null || count(Items.COBBLESTONE) + count(Items.COBBLED_DEEPSLATE) >= 8) { set(Job.SMELT, furnace); return; }
        }
        if (iq < 4 || o != ArmyOrder.GUARD) return;
        if (piece.oreXp() >= 30 && count(Items.LAPIS_LAZULI) >= 3 && enchantable() != null) {
            BlockPos table = findBlock(level, base, 24, 8, s -> s.is(Blocks.ENCHANTING_TABLE));
            if (table != null) { set(Job.ENCHANT, table); return; }
        }
        if (hasTool(ItemTags.HOES) && (seeds() != null || findRipe(level, base) != null)) {
            BlockPos t = farmTarget(level, base);
            if (t != null) { set(Job.FARM, t); return; }
        }
        BlockPos door = doorWithoutPlates(level, base, piece.getBaseRadius());
        if (door != null) { set(Job.MECHANISM, door); return; }
        if (level.getGameTime() - lastNether > NETHER_COOLDOWN && piece.getRandom().nextInt(6) == 0
                && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            Optional<BlockPos> portal = level.getPoiManager().findClosest(h -> h.is(PoiTypes.NETHER_PORTAL), base, 48, PoiManager.Occupancy.ANY);
            if (portal.isPresent()) set(Job.NETHER, portal.get());
        }
    }

    // ------------------------------------------------------------------ running

    void tick(ServerLevel level) {
        ticks++;
        switch (job) {
            case SMELT -> tickSmelt(level);
            case TABLE -> tickTable(level);
            case FARM -> tickFarm(level);
            case ENCHANT -> tickEnchant(level);
            case MECHANISM -> tickMechanism(level);
            case NETHER -> tickNether(level);
            default -> {}
        }
        if (ticks > 2400 && job != Job.NETHER) done(1200);
    }

    /** Walks next to {@code p}; true once within reach. */
    private boolean reach(ServerLevel level, BlockPos p) {
        double d = piece.position().distanceToSqr(Vec3.atBottomCenterOf(p));
        if (d < 6.5) { piece.getNavigation().stop(); piece.getLookControl().setLookAt(Vec3.atCenterOf(p)); return true; }
        if (walk++ % 20 == 0) piece.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0);
        if (walk > 400) { piece.teleportNear(p.above(), false); walk = 1; }
        return false;
    }

    // --- SMELT
    private static boolean isSmeltable(ItemStack s) {
        return s.is(Items.RAW_IRON) || s.is(Items.RAW_GOLD) || s.is(Items.RAW_COPPER) || s.is(Items.ANCIENT_DEBRIS) || s.is(ModItems.RAW_ROOKITE)
                || s.is(Items.IRON_ORE) || s.is(Items.GOLD_ORE) || s.is(Items.DEEPSLATE_IRON_ORE) || s.is(Items.DEEPSLATE_GOLD_ORE);
    }

    private int smeltables() {
        int n = 0;
        for (int i = 0; i < piece.bag().getContainerSize(); i++) if (isSmeltable(piece.bag().getItem(i))) n += piece.bag().getItem(i).getCount();
        return n;
    }

    private static int fuelValue(ItemStack s) {
        if (s.is(Items.COAL) || s.is(Items.CHARCOAL)) return 8;
        if (s.is(Items.COAL_BLOCK)) return 80;
        if (s.is(ItemTags.LOGS)) return 2;
        if (s.is(ItemTags.PLANKS)) return 1;
        return 0;
    }

    private int fuelUnits() {
        int n = fuel;
        for (int i = 0; i < piece.bag().getContainerSize(); i++) n += fuelValue(piece.bag().getItem(i)) * piece.bag().getItem(i).getCount();
        return n;
    }

    private boolean burnFuel() {
        if (fuel > 0) { fuel--; return true; }
        for (int i = 0; i < piece.bag().getContainerSize(); i++) {
            ItemStack s = piece.bag().getItem(i);
            int v = fuelValue(s);
            if (v > 0) { s.shrink(1); fuel = v - 1; return true; }
        }
        return false;
    }

    private void tickSmelt(ServerLevel level) {
        if (target == null || !(level.getBlockState(target).getBlock() instanceof AbstractFurnaceBlock)) {
            // no furnace: place one near the base from 8 cobblestone
            BlockPos base = piece.getBase();
            if (base == null) { done(600); return; }
            BlockPos spot = freeSpot(level, base, 3, 8);
            if (spot == null || !take(Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, 8)) { done(1200); return; }
            level.setBlockAndUpdate(spot, Blocks.FURNACE.defaultBlockState());
            level.playSound(null, spot, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
            target = spot;
            return;
        }
        if (!reach(level, target)) return;
        BlockState f = level.getBlockState(target);
        if (step == 0) {
            level.setBlockAndUpdate(target, f.setValue(AbstractFurnaceBlock.LIT, true));
            step = 1;
        }
        piece.setAction(PieceAction.CRAFT);
        if (ticks % 40 != 0) return;
        for (int i = 0; i < piece.bag().getContainerSize(); i++) {
            ItemStack s = piece.bag().getItem(i);
            if (!isSmeltable(s)) continue;
            SingleRecipeInput in = new SingleRecipeInput(s.copyWithCount(1));
            var recipe = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, in, level);
            if (recipe.isEmpty() || !burnFuel()) break;
            ItemStack out = recipe.get().value().assemble(in, level.registryAccess());
            s.shrink(1);
            ItemStack rest = piece.bag().addItem(out);
            if (!rest.isEmpty()) piece.spawnAtLocation(level, rest);
            level.playSound(null, target, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.FLAME, target.getX() + 0.5, target.getY() + 0.6, target.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.01);
            return;
        }
        BlockState now = level.getBlockState(target);
        if (now.getBlock() instanceof AbstractFurnaceBlock) level.setBlockAndUpdate(target, now.setValue(AbstractFurnaceBlock.LIT, false));
        done(200);
    }

    // --- TABLE
    private void tickTable(ServerLevel level) {
        if (target == null) { done(200); return; }
        switch (step) {
            case 0 -> { // chop the trunk (up to 3 logs)
                if (!level.getBlockState(target).is(BlockTags.LOGS)) { step = 1; return; }
                if (!reach(level, target)) return;
                piece.setAction(PieceAction.MINE);
                if (ticks % 15 != 0) return;
                BlockState s = level.getBlockState(target);
                level.destroyBlock(target, false, piece);
                piece.bag().addItem(new ItemStack(s.getBlock().asItem()));
                piece.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                BlockPos up = target.above();
                if (level.getBlockState(up).is(BlockTags.LOGS) && up.getY() - piece.getBlockY() < 3) target = up;
                else step = 1;
            }
            case 1 -> { // the table
                BlockPos spot = freeSpot(level, piece.blockPosition(), 1, 2);
                if (spot == null) { done(1200); return; }
                level.setBlockAndUpdate(spot, Blocks.CRAFTING_TABLE.defaultBlockState());
                level.playSound(null, spot, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
                target = spot;
                step = 2;
                ticks = 0;
                piece.holdAction(PieceAction.CRAFT, 60);
            }
            case 2 -> {
                piece.getLookControl().setLookAt(Vec3.atCenterOf(target));
                if (ticks % 20 == 0) level.playSound(null, target, com.thechesspeadoor.registry.ModSounds.ARMY_CRAFT, SoundSource.NEUTRAL, 0.8F, 1.0F);
                if (ticks < 60) return;
                if (level.getBlockState(target).is(Blocks.CRAFTING_TABLE)) {
                    level.destroyBlock(target, false, piece);
                    piece.bag().addItem(new ItemStack(Items.CRAFTING_TABLE));
                    piece.bag().addItem(new ItemStack(Items.STICK, 4));
                }
                done(100);
            }
            default -> done(100);
        }
    }

    // --- FARM
    @Nullable
    private Item seeds() {
        for (Item i : new Item[]{Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.CARROT, Items.POTATO}) if (count(i) > 0) return i;
        return null;
    }

    private static Block cropOf(Item seed) {
        if (seed == Items.BEETROOT_SEEDS) return Blocks.BEETROOTS;
        if (seed == Items.CARROT) return Blocks.CARROTS;
        if (seed == Items.POTATO) return Blocks.POTATOES;
        return Blocks.WHEAT;
    }

    @Nullable
    private BlockPos findRipe(ServerLevel level, BlockPos base) {
        return findBlock(level, base, piece.getBaseRadius(), 6, s -> s.getBlock() instanceof CropBlock c && c.isMaxAge(s));
    }

    @Nullable
    private BlockPos farmTarget(ServerLevel level, BlockPos base) {
        BlockPos ripe = findRipe(level, base);
        if (ripe != null) return ripe;
        if (seeds() == null) return null;
        BlockPos empty = findBlock(level, base, piece.getBaseRadius(), 6, s -> s.is(Blocks.FARMLAND));
        if (empty != null && level.getBlockState(empty.above()).isAir()) return empty;
        return findBlock(level, base, piece.getBaseRadius(), 6, s -> s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT));
    }

    private static boolean nearWater(ServerLevel level, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-4, 0, -4), p.offset(4, 1, 4))) if (level.getFluidState(q).is(FluidTags.WATER)) return true;
        return false;
    }

    private void tickFarm(ServerLevel level) {
        if (target == null) { done(600); return; }
        if (!reach(level, target)) return;
        if (ticks % 20 != 0) return;
        piece.equipFromBag(ItemTags.HOES);
        BlockState s = level.getBlockState(target);
        piece.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (s.getBlock() instanceof CropBlock c && c.isMaxAge(s)) {
            for (ItemStack d : Block.getDrops(s, level, target, null, piece, ItemStack.EMPTY)) piece.bag().addItem(d);
            level.destroyBlock(target, false, piece);
            Item seed = seeds();
            if (seed != null && take(seed, null, 1)) level.setBlockAndUpdate(target, cropOf(seed).defaultBlockState());
        } else if ((s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT)) && level.getBlockState(target.above()).isAir() && nearWater(level, target)) {
            level.setBlockAndUpdate(target, Blocks.FARMLAND.defaultBlockState());
            level.playSound(null, target, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            piece.getMainHandItem().hurtAndBreak(1, piece, EquipmentSlot.MAINHAND);
            Item seed = seeds();
            if (seed != null && take(seed, null, 1)) level.setBlockAndUpdate(target.above(), cropOf(seed).defaultBlockState());
        } else if (s.is(Blocks.FARMLAND) && level.getBlockState(target.above()).isAir()) {
            Item seed = seeds();
            if (seed != null && take(seed, null, 1)) level.setBlockAndUpdate(target.above(), cropOf(seed).defaultBlockState());
        }
        BlockPos base = piece.getBase();
        BlockPos next = base == null || step++ > 12 ? null : farmTarget(level, base);
        if (next == null || next.equals(target)) { done(1200); return; }
        target = next;
        walk = 0;
    }

    // --- ENCHANT
    @Nullable
    private EquipmentSlot enchantable() {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) {
            ItemStack s = piece.getItemBySlot(slot);
            if (!s.isEmpty() && s.isEnchantable() && !s.isEnchanted()) return slot;
        }
        return null;
    }

    private void tickEnchant(ServerLevel level) {
        if (target == null || !level.getBlockState(target).is(Blocks.ENCHANTING_TABLE)) { done(1200); return; }
        if (!reach(level, target)) return;
        piece.setAction(PieceAction.CRAFT);
        level.sendParticles(ParticleTypes.ENCHANT, target.getX() + 0.5, target.getY() + 1.4, target.getZ() + 0.5, 3, 0.4, 0.3, 0.4, 0.5);
        if (ticks < 60) return;
        EquipmentSlot slot = enchantable();
        if (slot != null && take(Items.LAPIS_LAZULI, null, 3)) {
            Optional<HolderSet.Named<net.minecraft.world.item.enchantment.Enchantment>> tag =
                    level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.IN_ENCHANTING_TABLE);
            ItemStack s = piece.getItemBySlot(slot);
            ItemStack out = EnchantmentHelper.enchantItem(piece.getRandom(), s, 10 + piece.getRandom().nextInt(21), level.registryAccess(), tag);
            piece.setItemSlot(slot, out);
            piece.spendOreXp(30);
            level.playSound(null, target, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        done(2400);
    }

    // --- MECHANISM
    @Nullable
    private static BlockPos doorWithoutPlates(ServerLevel level, BlockPos base, int radius) {
        BlockPos door = findBlock(level, base, radius, 6, s -> s.getBlock() instanceof DoorBlock && s.is(BlockTags.WOODEN_DOORS)
                && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER);
        if (door == null) return null;
        Direction f = level.getBlockState(door).getValue(DoorBlock.FACING);
        for (BlockPos side : new BlockPos[]{door.relative(f), door.relative(f.getOpposite())}) {
            BlockState s = level.getBlockState(side);
            if (s.canBeReplaced() && !s.is(BlockTags.PRESSURE_PLATES) && level.getBlockState(side.below()).isFaceSturdy(level, side.below(), Direction.UP)) return door;
        }
        return null;
    }

    private void tickMechanism(ServerLevel level) {
        if (target == null || !(level.getBlockState(target).getBlock() instanceof DoorBlock)) { done(2400); return; }
        if (!reach(level, target)) return;
        if (ticks % 20 != 0) return;
        Direction f = level.getBlockState(target).getValue(DoorBlock.FACING);
        for (BlockPos side : new BlockPos[]{target.relative(f), target.relative(f.getOpposite())}) {
            BlockState s = level.getBlockState(side);
            if (!s.canBeReplaced() || s.is(BlockTags.PRESSURE_PLATES) || !level.getBlockState(side.below()).isFaceSturdy(level, side.below(), Direction.UP)) continue;
            level.setBlockAndUpdate(side, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
            level.playSound(null, side, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 1.2F);
            piece.holdAction(PieceAction.BUILD, 20);
            take(Items.OAK_PLANKS, null, 2);
            return;
        }
        done(2400);
    }

    // --- NETHER
    private void tickNether(ServerLevel level) {
        if (target == null) { done(1200); return; }
        if (away > 0) {
            away--;
            piece.getNavigation().stop();
            if (away == 0) returnFromNether();
            return;
        }
        if (!level.getBlockState(target).is(Blocks.NETHER_PORTAL)) { done(6000); return; }
        if (!reach(level, target)) return;
        // into the portal
        lastNether = level.getGameTime();
        away = NETHER_TRIP;
        level.sendParticles(ParticleTypes.PORTAL, piece.getX(), piece.getY() + 1, piece.getZ(), 40, 0.4, 0.8, 0.4, 0.5);
        level.playSound(null, target, SoundEvents.PORTAL_TRAVEL, SoundSource.NEUTRAL, 0.4F, 1.4F);
        piece.setInvisible(true);
        piece.setInvulnerable(true);
    }

    private void returnFromNether() {
        away = 0;
        piece.setInvisible(false);
        piece.setInvulnerable(false);
        if (!(piece.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.PORTAL, piece.getX(), piece.getY() + 1, piece.getZ(), 40, 0.4, 0.8, 0.4, 0.5);
        int scrap = 1 + piece.getRandom().nextInt(3);
        piece.bag().addItem(new ItemStack(Items.NETHERITE_SCRAP, scrap));
        piece.bag().addItem(new ItemStack(Items.GOLD_INGOT, 2 + piece.getRandom().nextInt(4)));
        piece.bag().addItem(new ItemStack(Items.QUARTZ, 4 + piece.getRandom().nextInt(8)));
        // 4 scrap + 4 gold = a netherite ingot
        if (count(Items.NETHERITE_SCRAP) >= 4 && count(Items.GOLD_INGOT) >= 4) {
            take(Items.NETHERITE_SCRAP, null, 4);
            take(Items.GOLD_INGOT, null, 4);
            piece.bag().addItem(new ItemStack(Items.NETHERITE_INGOT));
        }
        piece.upgradeToNetherite();
        done(1200);
    }

    // ------------------------------------------------------------------ helpers

    private int count(Item item) {
        int n = 0;
        for (int i = 0; i < piece.bag().getContainerSize(); i++) if (piece.bag().getItem(i).is(item)) n += piece.bag().getItem(i).getCount();
        return n;
    }

    private boolean hasTool(net.minecraft.tags.TagKey<Item> tag) {
        if (piece.getMainHandItem().is(tag) || piece.getOffhandItem().is(tag)) return true;
        for (int i = 0; i < piece.bag().getContainerSize(); i++) if (piece.bag().getItem(i).is(tag)) return true;
        return false;
    }

    /** Takes {@code n} of {@code a} (or {@code b}) from the bag; false (nothing taken) if there are not enough. */
    private boolean take(Item a, @Nullable Item b, int n) {
        if (n <= 0) return true;
        if (count(a) + (b == null ? 0 : count(b)) < n) return false;
        int left = n;
        for (int i = 0; i < piece.bag().getContainerSize() && left > 0; i++) {
            ItemStack s = piece.bag().getItem(i);
            if (s.is(a) || b != null && s.is(b)) {
                int t = Math.min(left, s.getCount());
                s.shrink(t);
                left -= t;
            }
        }
        return true;
    }

    /** A free surface spot (replaceable, sturdy floor) within {@code min..max} blocks of {@code c}. */
    @Nullable
    private BlockPos freeSpot(ServerLevel level, BlockPos c, int min, int max) {
        for (int i = 0; i < 24; i++) {
            int r = min + piece.getRandom().nextInt(Math.max(1, max - min + 1));
            double a = piece.getRandom().nextDouble() * Math.PI * 2;
            int x = c.getX() + (int) Math.round(Math.cos(a) * r), z = c.getZ() + (int) Math.round(Math.sin(a) * r);
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(p.getY() - c.getY()) > 4 || !level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()) continue;
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            return p;
        }
        return null;
    }

    /** Nearest block matching {@code test} within {@code radius} (±{@code dy}) in loaded chunks. */
    @Nullable
    static BlockPos findBlock(ServerLevel level, BlockPos from, int radius, int dy, Predicate<BlockState> test) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        int minY = from.getY() - dy, maxY = from.getY() + dy;
        for (int cx = (from.getX() - radius) >> 4; cx <= (from.getX() + radius) >> 4; cx++) {
            for (int cz = (from.getZ() - radius) >> 4; cz <= (from.getZ() + radius) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int si = 0; si < sections.length; si++) {
                    LevelChunkSection sec = sections[si];
                    int baseY = level.getSectionYFromSectionIndex(si) << 4;
                    if (baseY + 15 < minY || baseY > maxY || sec.hasOnlyAir() || !sec.maybeHas(test)) continue;
                    for (int y = 0; y < 16; y++) {
                        int wy = baseY + y;
                        if (wy < minY || wy > maxY) continue;
                        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                            if (!test.test(sec.getBlockState(x, y, z))) continue;
                            BlockPos p = new BlockPos((cx << 4) + x, wy, (cz << 4) + z);
                            double d = p.distSqr(from);
                            if (d <= (double) radius * radius && d < bd) { bd = d; best = p; }
                        }
                    }
                }
            }
        }
        return best;
    }

    void save(ValueOutput out) {
        out.putInt("JobFuel", fuel);
        out.putLong("JobLastNether", lastNether);
        out.putInt("JobAway", away);
        out.putBoolean("JobTableDone", tableDone);
        out.storeNullable("JobTarget", BlockPos.CODEC, job == Job.NETHER ? target : null);
    }

    void load(ValueInput in) {
        fuel = in.getIntOr("JobFuel", 0);
        lastNether = in.getLongOr("JobLastNether", -NETHER_COOLDOWN);
        away = in.getIntOr("JobAway", 0);
        tableDone = in.getBooleanOr("JobTableDone", true);
        if (away > 0) {
            set(Job.NETHER, in.read("JobTarget", BlockPos.CODEC).orElse(piece.blockPosition()));
        }
    }
}
