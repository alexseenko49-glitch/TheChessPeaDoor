package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v8 "Не надо мне" (ARCHITECTURE.md §55): a piece whose loot the owner declined keeps its bag, looks for a crafting
 * table within {@link #SEARCH_RADIUS} blocks (loaded chunks; none → follows the owner and retries every 30 s), walks
 * there and crafts with the vanilla crafting recipes from its bag (2 s per item): a better sword (then a pickaxe if it
 * has none), armour for itself, then weapons/armour for army members lacking them (thrown to them, they equip it);
 * planks/sticks are made from logs as needed. Leftovers go back to the delivery logic.
 */
public final class PieceCrafter {
    public static final int SEARCH_RADIUS = 100;
    public static final int CRAFT_TICKS = 40;
    private static final int RETRY_TICKS = 600;

    enum State { OFF, SEARCH, GOTO, CRAFT, GIFT }

    private final WhitePieceEntity piece;
    private State state = State.OFF;
    @Nullable
    private BlockPos table;
    private int timer;
    private int walkTicks;
    /** GIFT: what to hand to whom. */
    @Nullable
    private ItemStack gift;
    @Nullable
    private UUID giftTo;

    PieceCrafter(WhitePieceEntity piece) { this.piece = piece; }

    public boolean active() { return state != State.OFF; }

    public String statusKey() { return state.name().toLowerCase(java.util.Locale.ROOT); }

    void start() {
        state = State.SEARCH;
        timer = 0;
        table = null;
    }

    void stop() {
        if (gift != null && piece.level() instanceof ServerLevel sl) {
            ItemStack rest = piece.bag().addItem(gift);
            if (!rest.isEmpty()) piece.spawnAtLocation(sl, rest);
        }
        gift = null;
        giftTo = null;
        state = State.OFF;
        table = null;
    }

    // ------------------------------------------------------------------ tick

    void tick(ServerLevel level) {
        switch (state) {
            case SEARCH -> search(level);
            case GOTO -> walkToTable(level);
            case CRAFT -> craft(level);
            case GIFT -> giveGift(level);
            default -> {}
        }
    }

    private void search(ServerLevel level) {
        if (timer-- <= 0) {
            timer = RETRY_TICKS;
            table = findTable(level, piece.blockPosition(), SEARCH_RADIUS);
            if (table != null) {
                state = State.GOTO;
                walkTicks = 0;
                return;
            }
            if (piece.getOwner() instanceof ServerPlayer sp && piece.tickCount > 40) {
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.thechesspeadoor.army.craft.no_table"), true);
            }
        }
        // no table yet: follow the owner
        if (piece.getOwner() instanceof ServerPlayer sp && sp.level() == level) {
            double d = piece.distanceToSqr(sp);
            if (d > 36 && piece.tickCount % 20 == 0) piece.getNavigation().moveTo(sp, 1.1);
            if (d > 48 * 48) piece.teleportNear(sp.blockPosition(), false);
        }
    }

    private void walkToTable(ServerLevel level) {
        if (table == null || !level.isLoaded(table) || !level.getBlockState(table).is(Blocks.CRAFTING_TABLE)) { state = State.SEARCH; timer = 0; return; }
        walkTicks++;
        if (piece.position().distanceToSqr(Vec3.atCenterOf(table)) < 9.0) {
            piece.getNavigation().stop();
            state = State.CRAFT;
            timer = 0;
            return;
        }
        if (walkTicks % 20 == 1) piece.getNavigation().moveTo(table.getX() + 0.5, table.getY() + 1, table.getZ() + 0.5, 1.1);
        if (walkTicks > 600) {
            piece.teleportNear(table, false);
            walkTicks = 0;
        }
    }

    private void craft(ServerLevel level) {
        if (table == null || !level.getBlockState(table).is(Blocks.CRAFTING_TABLE)) { state = State.SEARCH; timer = 0; return; }
        piece.getLookControl().setLookAt(table.getX() + 0.5, table.getY() + 1.0, table.getZ() + 0.5);
        if (timer > 0) {
            timer--;
            if (timer % 8 == 0) level.sendParticles(ParticleTypes.CRIT, table.getX() + 0.5, table.getY() + 1.1, table.getZ() + 0.5, 3, 0.2, 0.05, 0.2, 0.05);
            return;
        }
        Plan plan = nextPlan(level);
        if (plan == null) {
            finish();
            return;
        }
        ItemStack made = execute(level, plan.recipe);
        if (made.isEmpty()) { finish(); return; }
        piece.holdAction(PieceAction.CRAFT, CRAFT_TICKS);
        level.playSound(null, table, ModSounds.ARMY_CRAFT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        timer = CRAFT_TICKS;
        switch (plan.use) {
            case MATERIAL -> addToBag(level, made);
            case SELF -> equipSelf(level, made);
            case GIFT -> {
                gift = made;
                giftTo = plan.recipient;
                state = State.GIFT;
                walkTicks = 0;
            }
        }
    }

    private void finish() {
        state = State.OFF;
        table = null;
        if (!piece.bag().isEmpty()) piece.deliverLeftovers();
    }

    private void giveGift(ServerLevel level) {
        WhitePieceEntity to = giftTo == null ? null : level.getEntity(giftTo) instanceof WhitePieceEntity w && w.isAlive() ? w : null;
        if (gift == null || to == null) {
            if (gift != null) addToBag(level, gift);
            gift = null;
            state = State.CRAFT;
            return;
        }
        walkTicks++;
        double d = piece.distanceToSqr(to);
        if (d > 16.0 && walkTicks < 400) {
            if (walkTicks % 20 == 1) piece.getNavigation().moveTo(to, 1.2);
            return;
        }
        piece.getNavigation().stop();
        piece.getLookControl().setLookAt(to);
        throwVisual(level, piece, to.position().add(0, to.getBbHeight() * 0.6, 0), gift);
        piece.holdAction(PieceAction.THROW, 12);
        level.playSound(null, piece.blockPosition(), ModSounds.ARMY_DELIVER, SoundSource.NEUTRAL, 0.8F, 1.1F);
        ItemStack old = equip(to, gift);
        if (!old.isEmpty()) {
            ItemStack rest = to.bag().addItem(old);
            if (!rest.isEmpty()) to.spawnAtLocation(level, rest);
        }
        gift = null;
        giftTo = null;
        state = State.GOTO; // back to the table for the next item
        walkTicks = 0;
    }

    /** A short-lived, un-pickable item flying from {@code from} to {@code at} (the THROW visual). */
    static void throwVisual(ServerLevel level, WhitePieceEntity from, Vec3 at, ItemStack stack) {
        ItemEntity e = new ItemEntity(level, from.getX(), from.getEyeY() - 0.1, from.getZ(), stack.copyWithCount(1));
        Vec3 v = at.subtract(e.position());
        e.setDeltaMovement(v.x * 0.12, v.y * 0.12 + 0.2, v.z * 0.12);
        e.setNeverPickUp();
        level.addFreshEntity(e);
        VISUALS.add(new Visual(e, level.getGameTime() + 14));
    }

    private record Visual(ItemEntity entity, long until) {}

    private static final List<Visual> VISUALS = new ArrayList<>();

    /** Removes the THROW visuals once they have flown (called every server tick). */
    static void tickVisuals(net.minecraft.server.MinecraftServer server) {
        if (VISUALS.isEmpty()) return;
        VISUALS.removeIf(v -> {
            if (v.entity.isRemoved()) return true;
            if (v.entity.level().getGameTime() < v.until) return false;
            v.entity.discard();
            return true;
        });
    }

    private void addToBag(ServerLevel level, ItemStack s) {
        ItemStack rest = piece.bag().addItem(s);
        if (!rest.isEmpty()) piece.spawnAtLocation(level, rest);
    }

    private void equipSelf(ServerLevel level, ItemStack made) {
        ItemStack old = equip(piece, made);
        if (!old.isEmpty()) addToBag(level, old);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, piece.getX(), piece.getY() + piece.getBbHeight(), piece.getZ(), 5, 0.3, 0.2, 0.3, 0.0);
    }

    /** Puts gear on a piece (tools by the §53 rules, armour in its slot); returns what it replaced. */
    static ItemStack equip(WhitePieceEntity p, ItemStack stack) {
        EquipmentSlot armour = armourSlot(stack);
        if (armour != null) {
            ItemStack old = p.getItemBySlot(armour);
            p.setItemSlot(armour, stack);
            return old;
        }
        if (stack.is(ItemTags.SWORDS)) {
            // replace the sword the piece holds (if any), keep the pickaxe
            if (p.getOffhandItem().is(ItemTags.SWORDS)) {
                ItemStack old = p.getOffhandItem();
                p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                ItemStack other = p.equipTool(stack);
                return other.isEmpty() ? old : mergeDrop(p, old, other);
            }
        }
        if (stack.is(ItemTags.PICKAXES)) {
            EquipmentSlot ps = p.pickaxeSlot();
            if (ps != null) {
                ItemStack old = p.getItemBySlot(ps);
                p.setItemSlot(ps, stack);
                return old;
            }
        }
        return p.equipTool(stack);
    }

    private static ItemStack mergeDrop(WhitePieceEntity p, ItemStack a, ItemStack b) {
        ItemStack rest = p.bag().addItem(b);
        if (!rest.isEmpty() && p.level() instanceof ServerLevel sl) p.spawnAtLocation(sl, rest);
        return a;
    }

    // ------------------------------------------------------------------ planning

    enum Use { MATERIAL, SELF, GIFT }

    record Plan(GearRecipe recipe, Use use, @Nullable UUID recipient) {}

    /** What to craft next (null = nothing useful left). */
    @Nullable
    private Plan nextPlan(ServerLevel level) {
        List<GearRecipe> all = recipes(level);
        SimpleContainer bag = piece.bag();
        // 1. weapon for itself, then a pickaxe if it has none
        GearRecipe sword = best(level, all, Category.SWORD, bag);
        if (sword != null && sword.score > currentScore(piece, Category.SWORD)) return new Plan(sword, Use.SELF, null);
        if (sword == null && needsSticks(level, all, Category.SWORD, bag)) {
            Plan p = materialPlan(level, all, bag);
            if (p != null) return p;
        }
        if (!piece.hasPickaxe()) {
            GearRecipe pick = best(level, all, Category.PICKAXE, bag);
            if (pick != null) return new Plan(pick, Use.SELF, null);
            if (needsSticks(level, all, Category.PICKAXE, bag)) {
                Plan p = materialPlan(level, all, bag);
                if (p != null) return p;
            }
        }
        // 2. armour for itself
        for (Category c : Category.ARMOUR) {
            GearRecipe r = best(level, all, c, bag);
            if (r != null && r.score > currentScore(piece, c)) return new Plan(r, Use.SELF, null);
        }
        // 3. other army members lacking weapons / armour (nearest first)
        UUID owner = piece.ownerUUID();
        if (owner != null) {
            List<WhitePieceEntity> others = level.getEntitiesOfClass(WhitePieceEntity.class, piece.getBoundingBox().inflate(48.0),
                    w -> w != piece && w.isAlive() && w.isTame() && owner.equals(w.ownerUUID()));
            others.sort(Comparator.comparingDouble(piece::distanceToSqr));
            for (WhitePieceEntity w : others) {
                if (!w.hasSword()) {
                    GearRecipe r = best(level, all, Category.SWORD, bag);
                    if (r != null) return new Plan(r, Use.GIFT, w.getUUID());
                }
                for (Category c : Category.ARMOUR) {
                    if (!w.getItemBySlot(c.slot).isEmpty()) continue;
                    GearRecipe r = best(level, all, c, bag);
                    if (r != null) return new Plan(r, Use.GIFT, w.getUUID());
                }
            }
        }
        return null;
    }

    /** Would a recipe of {@code cat} become craftable with sticks (the bag has no sticks but logs/planks)? */
    private static boolean needsSticks(ServerLevel level, List<GearRecipe> all, Category cat, SimpleContainer bag) {
        if (count(bag, s -> s.is(Items.STICK)) >= 2) return false;
        if (count(bag, s -> s.is(ItemTags.LOGS)) == 0 && count(bag, s -> s.is(ItemTags.PLANKS)) < 2) return false;
        SimpleContainer sim = new SimpleContainer(bag.getContainerSize() + 1);
        for (int i = 0; i < bag.getContainerSize(); i++) sim.setItem(i, bag.getItem(i).copy());
        sim.setItem(bag.getContainerSize(), new ItemStack(Items.STICK, 4));
        return best(level, all, cat, sim) != null;
    }

    /** Planks from a log, or sticks from planks. */
    @Nullable
    private static Plan materialPlan(ServerLevel level, List<GearRecipe> all, SimpleContainer bag) {
        Category want = count(bag, s -> s.is(ItemTags.PLANKS)) >= 2 ? Category.STICKS : Category.PLANKS;
        GearRecipe r = best(level, all, want, bag);
        return r == null ? null : new Plan(r, Use.MATERIAL, null);
    }

    private static int count(SimpleContainer c, java.util.function.Predicate<ItemStack> p) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (p.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }

    @Nullable
    private static GearRecipe best(ServerLevel level, List<GearRecipe> all, Category cat, SimpleContainer bag) {
        GearRecipe best = null;
        for (GearRecipe r : all) {
            if (r.category != cat) continue;
            if (best != null && r.score <= best.score) continue;
            if (match(level, r, bag) != null) best = r;
        }
        return best;
    }

    static double currentScore(WhitePieceEntity p, Category c) {
        return switch (c) {
            case SWORD -> Math.max(p.getMainHandItem().is(ItemTags.SWORDS) ? score(p.getMainHandItem(), c) : 0,
                    p.getOffhandItem().is(ItemTags.SWORDS) ? score(p.getOffhandItem(), c) : 0);
            case PICKAXE -> p.hasPickaxe() ? score(p.pickaxe(), c) : 0;
            case HEAD, CHEST, LEGS, FEET -> p.getItemBySlot(c.slot).isEmpty() ? 0 : score(p.getItemBySlot(c.slot), c);
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ recipes

    enum Category {
        SWORD(null), PICKAXE(null), HEAD(EquipmentSlot.HEAD), CHEST(EquipmentSlot.CHEST), LEGS(EquipmentSlot.LEGS), FEET(EquipmentSlot.FEET),
        PLANKS(null), STICKS(null);

        static final Category[] ARMOUR = {CHEST, HEAD, LEGS, FEET};
        @Nullable
        final EquipmentSlot slot;

        Category(@Nullable EquipmentSlot slot) { this.slot = slot; }
    }

    record GearRecipe(CraftingRecipe recipe, Category category, double score, ItemStack result) {}

    private static final Map<RecipeManager, List<GearRecipe>> CACHE = new IdentityHashMap<>();

    @Nullable
    static EquipmentSlot armourSlot(ItemStack s) {
        Equippable e = s.get(DataComponents.EQUIPPABLE);
        if (e == null) return null;
        return switch (e.slot()) {
            case HEAD, CHEST, LEGS, FEET -> e.slot();
            default -> null;
        };
    }

    @Nullable
    static Category categoryOf(ItemStack s) {
        if (s.isEmpty()) return null;
        if (s.is(ItemTags.SWORDS)) return Category.SWORD;
        if (s.is(ItemTags.PICKAXES)) return Category.PICKAXE;
        if (s.is(ItemTags.PLANKS)) return Category.PLANKS;
        if (s.is(Items.STICK)) return Category.STICKS;
        EquipmentSlot slot = armourSlot(s);
        if (slot == null || !s.has(DataComponents.ATTRIBUTE_MODIFIERS)) return null;
        return switch (slot) {
            case HEAD -> Category.HEAD;
            case CHEST -> Category.CHEST;
            case LEGS -> Category.LEGS;
            case FEET -> Category.FEET;
            default -> null;
        };
    }

    static double score(ItemStack s, Category c) {
        if (c == Category.PICKAXE) return s.getDestroySpeed(Blocks.STONE.defaultBlockState()) + (s.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()) ? 4 : 0);
        if (c == Category.PLANKS || c == Category.STICKS) return 1;
        ItemAttributeModifiers mods = s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        double v = 0;
        for (ItemAttributeModifiers.Entry e : mods.modifiers()) {
            if (c == Category.SWORD ? e.attribute().is(Attributes.ATTACK_DAMAGE)
                    : e.attribute().is(Attributes.ARMOR) || e.attribute().is(Attributes.ARMOR_TOUGHNESS)) {
                v += e.modifier().amount();
            }
        }
        return v + 0.001 * s.getMaxDamage() / 100.0;
    }

    static synchronized List<GearRecipe> recipes(ServerLevel level) {
        RecipeManager rm = level.getServer().getRecipeManager();
        List<GearRecipe> cached = CACHE.get(rm);
        if (cached != null) return cached;
        CACHE.clear();
        List<GearRecipe> out = new ArrayList<>();
        var ctx = SlotDisplayContext.fromLevel(level);
        for (RecipeHolder<?> h : rm.getRecipes()) {
            if (!(h.value() instanceof ShapedRecipe || h.value() instanceof ShapelessRecipe)) continue;
            CraftingRecipe r = (CraftingRecipe) h.value();
            ItemStack result;
            try {
                if (r.display().isEmpty()) continue;
                result = r.display().get(0).result().resolveForFirstStack(ctx);
            } catch (RuntimeException e) {
                continue;
            }
            Category c = categoryOf(result);
            if (c == null) continue;
            out.add(new GearRecipe(r, c, score(result, c), result));
        }
        CACHE.put(rm, out);
        return out;
    }

    /** Bag slot per recipe slot (or -1 = empty slot), or null if the bag can't satisfy the recipe. */
    @Nullable
    static int[] match(ServerLevel level, GearRecipe gr, SimpleContainer bag) {
        List<Optional<Ingredient>> slots;
        if (gr.recipe instanceof ShapedRecipe sr) slots = sr.getIngredients();
        else {
            slots = new ArrayList<>();
            for (Ingredient i : gr.recipe.placementInfo().ingredients()) slots.add(Optional.of(i));
        }
        if (slots.isEmpty() || slots.size() > 9) return null;
        int[] left = new int[bag.getContainerSize()];
        for (int i = 0; i < left.length; i++) left[i] = bag.getItem(i).getCount();
        int[] used = new int[slots.size()];
        for (int k = 0; k < slots.size(); k++) {
            Optional<Ingredient> ing = slots.get(k);
            if (ing.isEmpty()) { used[k] = -1; continue; }
            int found = -1;
            for (int i = 0; i < left.length; i++) {
                if (left[i] > 0 && ing.get().test(bag.getItem(i))) { found = i; break; }
            }
            if (found < 0) return null;
            left[found]--;
            used[k] = found;
        }
        return used;
    }

    private static CraftingInput input(GearRecipe gr, int[] used, SimpleContainer bag) {
        List<ItemStack> items = new ArrayList<>();
        for (int u : used) items.add(u < 0 ? ItemStack.EMPTY : bag.getItem(u).copyWithCount(1));
        if (gr.recipe instanceof ShapedRecipe sr) return CraftingInput.of(sr.getWidth(), sr.getHeight(), items);
        return CraftingInput.of(items.size(), 1, items);
    }

    /** Crafts once from the bag (consumes the ingredients, keeps container remainders); EMPTY if it no longer matches. */
    private ItemStack execute(ServerLevel level, GearRecipe gr) {
        SimpleContainer bag = piece.bag();
        int[] used = match(level, gr, bag);
        if (used == null) return ItemStack.EMPTY;
        CraftingInput in = input(gr, used, bag);
        if (!gr.recipe.matches(in, level)) return ItemStack.EMPTY;
        ItemStack result = gr.recipe.assemble(in, level.registryAccess());
        if (result.isEmpty()) return ItemStack.EMPTY;
        NonNullList<ItemStack> remaining = gr.recipe.getRemainingItems(in);
        for (int u : used) if (u >= 0) bag.removeItem(u, 1);
        for (ItemStack r : remaining) if (!r.isEmpty()) addToBag(level, r);
        return result;
    }

    // ------------------------------------------------------------------ crafting table search

    /** Nearest crafting table within {@code radius} blocks (loaded chunks, ±48 blocks of height). */
    @Nullable
    public static BlockPos findTable(ServerLevel level, BlockPos from, int radius) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        int minY = from.getY() - 48, maxY = from.getY() + 48;
        for (int cx = (from.getX() - radius) >> 4; cx <= (from.getX() + radius) >> 4; cx++) {
            for (int cz = (from.getZ() - radius) >> 4; cz <= (from.getZ() + radius) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int si = 0; si < sections.length; si++) {
                    LevelChunkSection sec = sections[si];
                    int baseY = level.getSectionYFromSectionIndex(si) << 4;
                    if (baseY + 15 < minY || baseY > maxY || sec.hasOnlyAir()) continue;
                    if (!sec.maybeHas(s -> s.is(Blocks.CRAFTING_TABLE))) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (!sec.getBlockState(x, y, z).is(Blocks.CRAFTING_TABLE)) continue;
                        BlockPos p = new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z);
                        double d = p.distSqr(from);
                        if (d <= (double) radius * radius && d < bd) { bd = d; best = p; }
                    }
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ save

    void save(ValueOutput out) {
        out.putInt("CraftState", state == State.GIFT ? State.CRAFT.ordinal() : state.ordinal());
        out.storeNullable("CraftTable", BlockPos.CODEC, table);
        if (gift != null) out.store("CraftGift", ItemStack.CODEC, gift);
    }

    void load(ValueInput in) {
        int st = in.getIntOr("CraftState", 0);
        state = st >= 0 && st < State.values().length ? State.values()[st] : State.OFF;
        table = in.read("CraftTable", BlockPos.CODEC).orElse(null);
        in.read("CraftGift", ItemStack.CODEC).ifPresent(s -> piece.bag().addItem(s));
        if (state == State.CRAFT || state == State.GOTO) { state = table == null ? State.SEARCH : State.GOTO; }
    }
}
