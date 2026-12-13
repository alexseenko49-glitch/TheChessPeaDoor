package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.RealmClock;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v7 rare WHITE chess piece of the Chess Realm (ARCHITECTURE.md §46). Tamed with gold, never attacks a player
 * unless that player hurt it first; obeys the owner's White King army orders (§47). One class for all six kinds;
 * the entity type decides the kind.
 *
 * RENDER CONTRACT: {@link #getKind()}, {@link #isTame()} (vanilla), {@link #getAction()} / {@link #getActionTicks()}
 * (same {@link PieceAction} animations as the black pieces), {@link #getOrder()} (e.g. small banner/visor tint),
 * main-hand item = the pickaxe/sword the player gave it (render it in the piece's "hand"), {@link #isAggressive()}.
 */
public class WhitePieceEntity extends TamableAnimal {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(WhitePieceEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_ORDER =
            SynchedEntityData.defineId(WhitePieceEntity.class, EntityDataSerializers.BYTE);
    /** v9 §60 intelligence level 1..5. RENDER CONTRACT: {@link #getIntellect()}. */
    private static final EntityDataAccessor<Integer> DATA_INTELLECT =
            SynchedEntityData.defineId(WhitePieceEntity.class, EntityDataSerializers.INT);
    private static final net.minecraft.resources.Identifier HP_BONUS = com.thechesspeadoor.TheChessPeaDoor.id("intellect_health");
    /** Guard / base radius (blocks). */
    public static final int BASE_RADIUS = 24;
    public static final int BAG_SIZE = 9;
    /** v8 §51: radius of a base set with the Black Crown. */
    public static final int CROWN_BASE_RADIUS = 32;

    private final PieceKind kind;
    private int actionStart;

    @Nullable
    private BlockPos base;
    private int baseRadius = BASE_RADIUS;
    private final SimpleContainer bag = new SimpleContainer(BAG_SIZE);
    private final PieceMiner miner = new PieceMiner(this);
    private boolean depositPending;
    @Nullable
    private BlockPos raidChest;
    private int raidChestTicks;
    private int specialCooldown = 40;
    private int specialTicks;
    private boolean specialHit;
    // v8
    /** Ticks the current one-shot action (EAT, THROW, CRAFT, BUILD…) is kept before WALK/IDLE take over again. */
    private int actionHold;
    private int lastEatTick = -1000;
    private ItemStack eatStack = ItemStack.EMPTY;
    private final PathBreaker pathBreaker = new PathBreaker(this);
    private final PieceCrafter crafter = new PieceCrafter(this);
    /** v9 §60 L2+ behaviours. */
    private final PieceSmarts smarts = new PieceSmarts(this);
    /** v9 §60 L3/L4 side jobs. */
    private final PieceJobs jobs = new PieceJobs(this);
    /** v9 L3 hidden desire: 0 none, 1 armour, 2 netherite, 3 sword, 4 house (never shown to the player). */
    private int desire;
    private int wakeCooldown;
    /** v9 L4 axe jump attack in progress. */
    private boolean axeJump;
    private boolean knightL;
    /** §54 delivery state. */
    private boolean deliveryAnnounced;
    private boolean noDeclineOffer;
    private int deliverTicks;
    private int waitMsgTicks;
    /** §52 garrison: territory id (0 = none) and its box. */
    private int garrisonId;
    @Nullable
    private net.minecraft.world.level.levelgen.structure.BoundingBox garrisonBox;

    public WhitePieceEntity(EntityType<? extends WhitePieceEntity> type, Level level, PieceKind kind) {
        super(type, level);
        this.kind = kind;
        for (EquipmentSlot slot : EquipmentSlot.values()) setDropChance(slot, 2.0F);
        // v9 §59: every white piece can open (and close behind itself) wooden doors
        if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
            nav.getNodeEvaluator().setCanPassDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes(PieceKind kind) {
        double hp = switch (kind) { case PAWN -> 20; case KNIGHT -> 30; case BISHOP -> 30; case ROOK -> 50; case QUEEN -> 60; case KING -> 80; };
        double dmg = switch (kind) { case PAWN -> 3; case KNIGHT -> 5; case BISHOP -> 5; case ROOK -> 7; case QUEEN -> 8; case KING -> 6; };
        return TamableAnimal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, hp)
                .add(Attributes.ATTACK_DAMAGE, dmg)
                .add(Attributes.MOVEMENT_SPEED, kind == PieceKind.KNIGHT ? 0.33 : 0.28)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ARMOR, kind == PieceKind.ROOK ? 8.0 : 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
        builder.define(DATA_ORDER, (byte) ArmyOrder.FOLLOW.ordinal());
        builder.define(DATA_INTELLECT, Intellect.MIN);
    }

    // ------------------------------------------------------------------ v9 intellect (§60)

    public int getIntellect() { return this.entityData.get(DATA_INTELLECT); }

    /** v9 L3: asleep at night (action SLEEP). */
    public boolean isPieceSleeping() { return getAction() == PieceAction.SLEEP; }

    public void setIntellect(int level) {
        int l = Math.max(Intellect.MIN, Math.min(Intellect.MAX, level));
        this.entityData.set(DATA_INTELLECT, l);
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            if (l >= 3) {
                hp.addOrReplacePermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(HP_BONUS, 0.25,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            } else {
                hp.removeModifier(HP_BONUS);
            }
            if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
        }
        if (l >= 3 && desire == 0) desire = 1 + random.nextInt(4);
    }

    public PieceJobs jobs() { return jobs; }

    // ------------------------------------------------------------------ v9 L3 desires & sleep

    /** L3+: items kept in the bag for the piece's own hidden desire (up to 32 of them). */
    public boolean keeps(ItemStack s) {
        if (getIntellect() < 3 || s.isEmpty()) return false;
        return switch (desire) {
            case 1, 3 -> s.is(Items.IRON_INGOT) || s.is(Items.DIAMOND) || s.is(Items.STICK);
            case 2 -> s.is(Items.NETHERITE_SCRAP) || s.is(Items.NETHERITE_INGOT) || s.is(Items.ANCIENT_DEBRIS) || s.is(Items.GOLD_INGOT);
            case 4 -> s.is(ItemTags.PLANKS);
            default -> false;
        };
    }

    private int keptCount() {
        int n = 0;
        for (int i = 0; i < bag.getContainerSize(); i++) if (keeps(bag.getItem(i))) n += bag.getItem(i).getCount();
        return n;
    }

    /** Is there anything in the bag to hand over (kept desire items excepted, unless more than 32 of them)? */
    public boolean hasDeliverable() {
        boolean overKeep = keptCount() > 32;
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack s = bag.getItem(i);
            if (!s.isEmpty() && (overKeep || !keeps(s))) return true;
        }
        return false;
    }

    /** Should slot {@code i} be handed over now? */
    public boolean deliverSlot(int i) {
        ItemStack s = bag.getItem(i);
        return !s.isEmpty() && (!keeps(s) || keptCount() > 32);
    }

    /** L3: a fulfilled desire is acted upon (crafting, house) and a new one chosen. */
    private void tickDesire(ServerLevel level) {
        if (getIntellect() < 3 || desire == 0 || crafter.active() || depositPending) return;
        int iron = 0, diamonds = 0, planks = 0;
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack s = bag.getItem(i);
            if (s.is(Items.IRON_INGOT)) iron += s.getCount();
            if (s.is(Items.DIAMOND)) diamonds += s.getCount();
            if (s.is(ItemTags.PLANKS)) planks += s.getCount();
        }
        boolean done = switch (desire) {
            case 1 -> iron >= 24 || diamonds >= 8;
            case 3 -> iron >= 2 || diamonds >= 2;
            case 2 -> upgradeToNetherite();
            case 4 -> planks >= 32;
            default -> false;
        };
        if (!done) return;
        if (desire == 1 || desire == 3) crafter.start();
        if (desire == 4 && base != null && ownerUUID() != null) {
            BaseBuild b = BaseBuilder.build(level, ownerUUID());
            if (b != null) { b.housesQueued = Math.min(10, b.housesQueued + 1); ArmyData.get(level.getServer()).setDirty(); }
            int d = desire;
            desire = 5; // deliver the planks now
            ArmyManager.deposit(level, this, base);
            desire = d;
        }
        desire = 1 + random.nextInt(4);
    }

    /** Diamond gear in hand / armour slots + a netherite ingot in the bag → netherite gear (simplified smithing). */
    public boolean upgradeToNetherite() {
        boolean any = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = getItemBySlot(slot);
            net.minecraft.world.item.Item to = netheriteOf(s);
            if (to == null) continue;
            int ingot = -1;
            for (int i = 0; i < bag.getContainerSize(); i++) if (bag.getItem(i).is(Items.NETHERITE_INGOT)) { ingot = i; break; }
            if (ingot < 0) break;
            bag.getItem(ingot).shrink(1);
            setItemSlot(slot, s.transmuteCopy(to));
            any = true;
            if (level() instanceof ServerLevel sl) sl.playSound(null, getX(), getY(), getZ(), SoundEvents.SMITHING_TABLE_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
        return any;
    }

    @Nullable
    private static net.minecraft.world.item.Item netheriteOf(ItemStack s) {
        if (s.is(Items.DIAMOND_SWORD)) return Items.NETHERITE_SWORD;
        if (s.is(Items.DIAMOND_PICKAXE)) return Items.NETHERITE_PICKAXE;
        if (s.is(Items.DIAMOND_AXE)) return Items.NETHERITE_AXE;
        if (s.is(Items.DIAMOND_SHOVEL)) return Items.NETHERITE_SHOVEL;
        if (s.is(Items.DIAMOND_HELMET)) return Items.NETHERITE_HELMET;
        if (s.is(Items.DIAMOND_CHESTPLATE)) return Items.NETHERITE_CHESTPLATE;
        if (s.is(Items.DIAMOND_LEGGINGS)) return Items.NETHERITE_LEGGINGS;
        if (s.is(Items.DIAMOND_BOOTS)) return Items.NETHERITE_BOOTS;
        return null;
    }

    /** L3: sleeps at night while guarding / staying (in its room if it has one), not fighting or busy. */
    private boolean wantsSleep(ServerLevel level) {
        if (getIntellect() < 3 || !isTame() || wakeCooldown > 0 || getTarget() != null || depositPending || crafter.active() || jobs.active()) return false;
        ArmyOrder o = getOrder();
        if (o != ArmyOrder.GUARD && o != ArmyOrder.STAY) return false;
        if (roomMode() && !inRoom()) return false;
        return Intellect.isNight(level) && (onGround() || isPieceSleeping());
    }

    /** Wakes up (owner's RMB or a hit); no more sleep for a minute. */
    public void wakeUp() {
        if (!isPieceSleeping()) return;
        setAction(PieceAction.IDLE);
        wakeCooldown = 1200;
        playSound(SoundEvents.ARMOR_STAND_HIT, 0.4F, 1.6F);
    }

    // ------------------------------------------------------------------ v9 L4 tools

    private static final net.minecraft.resources.Identifier MIMIC_SPEED = com.thechesspeadoor.TheChessPeaDoor.id("mimic_sprint");

    /** L4 per tick: sword for fights (tool switching) and mimicking the owner's movement style while following. */
    private void tickL4(ServerLevel level) {
        LivingEntity t = getTarget();
        if (t != null && t.isAlive() && !getMainHandItem().is(ItemTags.SWORDS) && !getMainHandItem().is(ItemTags.AXES) && tickCount % 10 == 0) {
            equipFromBag(ItemTags.SWORDS);
        }
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        UUID owner = ownerUUID();
        if (effectiveOrder() == ArmyOrder.FOLLOW && owner != null && t == null) {
            int f = Mimicry.flags(owner, 12);
            boolean sprint = (f & Mimicry.SPRINT) != 0;
            setSprinting(sprint);
            if (speed != null) {
                if (sprint) speed.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(MIMIC_SPEED, 0.3,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                else speed.removeModifier(MIMIC_SPEED);
            }
            if ((f & Mimicry.JUMP) != 0 && onGround()) getJumpControl().jump();
            setShiftKeyDown((f & Mimicry.SNEAK) != 0);
        } else if (isShiftKeyDown() || isSprinting()) {
            setShiftKeyDown(false);
            setSprinting(false);
            if (speed != null) speed.removeModifier(MIMIC_SPEED);
        }
    }

    /** L4: puts the first bag item with {@code tag} into the main hand (the old main-hand item goes into the bag). */
    public boolean equipFromBag(net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag) {
        if (getIntellect() < 4 || getMainHandItem().is(tag)) return getMainHandItem().is(tag);
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack s = bag.getItem(i);
            if (!s.is(tag)) continue;
            ItemStack old = getMainHandItem();
            bag.setItem(i, old.copy());
            setItemSlot(EquipmentSlot.MAINHAND, s);
            playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.5F, 1.2F);
            return true;
        }
        return false;
    }

    /** L4 tool switching for digging: the fastest tool for {@code state} among {@code current} and the bag. */
    public ItemStack bestToolFor(BlockState state, ItemStack current) {
        if (getIntellect() < 4) return current;
        ItemStack best = current;
        float bs = current.getDestroySpeed(state);
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack s = bag.getItem(i);
            if (s.isEmpty() || !s.isDamageableItem()) continue;
            float sp = s.getDestroySpeed(state);
            if (sp > bs && (!state.requiresCorrectToolForDrops() || s.isCorrectToolForDrops(state))) { best = s; bs = sp; }
        }
        return best;
    }


    /** Short id shown in the King menu (last 4 hex digits of the UUID). */
    public String shortId() {
        String u = getUUID().toString();
        return u.substring(u.length() - 4);
    }

    /** v9: items given by hand into the bag (Shift+RMB): anything that is not a tool, weapon, armour or food. */
    public static boolean isBaggable(ItemStack s) {
        if (s.isEmpty()) return false;
        if (s.is(ItemTags.PICKAXES) || s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SHOVELS) || s.is(ItemTags.HOES)) return false;
        if (s.has(net.minecraft.core.component.DataComponents.FOOD)) return false;
        var eq = s.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        if (eq != null && eq.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR) return false;
        return !s.is(ModItems.BLACK_CROWN);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) actionStart = tickCount;
    }

    public PieceKind getKind() { return kind; }

    public PieceAction getAction() { return PieceAction.byId(this.entityData.get(DATA_ACTION)); }

    public void setAction(PieceAction a) {
        if (getAction() != a) { this.entityData.set(DATA_ACTION, (byte) a.ordinal()); actionStart = tickCount; }
    }

    public int getActionTicks() { return Math.max(0, tickCount - actionStart); }

    /** Plays a one-shot action for {@code ticks} (restarts it if it is already playing). */
    public void holdAction(PieceAction a, int ticks) {
        if (getAction() == a) { this.entityData.set(DATA_ACTION, (byte) PieceAction.IDLE.ordinal()); }
        setAction(a);
        actionHold = ticks;
    }

    public ArmyOrder getOrder() { return ArmyOrder.byId(this.entityData.get(DATA_ORDER)); }

    public void setOrder(ArmyOrder o) {
        this.entityData.set(DATA_ORDER, (byte) o.ordinal());
        setOrderedToSit(o == ArmyOrder.STAY);
        setInSittingPose(o == ArmyOrder.STAY);
        if (o != ArmyOrder.RAID) raidChest = null;
        if (o == ArmyOrder.RAID) crafter.stop();
        if (o == ArmyOrder.MINE) { miner.reset(); jobs.onMineOrder(); }
        if (o == ArmyOrder.RAID || o == ArmyOrder.FOLLOW) jobs.stop();
        if (o != ArmyOrder.GUARD && o != ArmyOrder.STAY) wakeUp();
        updateHome();
    }

    // ------------------------------------------------------------------ army data

    @Nullable
    public BlockPos getBase() { return base; }

    public void setBase(@Nullable BlockPos pos) { setBase(pos, BASE_RADIUS); }

    /** v8: a crown base (§51) has radius {@link #CROWN_BASE_RADIUS}. */
    public void setBase(@Nullable BlockPos pos, int radius) {
        this.base = pos == null ? null : pos.immutable();
        this.baseRadius = Math.max(4, radius);
        updateHome();
    }

    public int getBaseRadius() { return baseRadius; }

    // ------------------------------------------------------------------ v9 room (§59)
    @Nullable
    private net.minecraft.world.level.levelgen.structure.BoundingBox room;
    private boolean roomLoaded;

    /** Reloads this piece's room from {@link ArmyData} (server side). */
    public void refreshRoom() {
        roomLoaded = true;
        if (!(level() instanceof ServerLevel sl)) return;
        ArmyData.Room r = ArmyData.get(sl.getServer()).room(getUUID());
        room = r != null && r.dimension() == sl.dimension() ? r.box() : null;
        updateHome();
    }

    @Nullable
    public net.minecraft.world.level.levelgen.structure.BoundingBox getRoom() { return room; }

    /** Guarding / staying with a room nearby: the piece keeps to its room. */
    public boolean roomMode() {
        if (room == null || !isTame()) return false;
        ArmyOrder o = getOrder();
        return (o == ArmyOrder.GUARD || o == ArmyOrder.STAY) && room.getCenter().distToCenterSqr(position()) < 128 * 128;
    }

    public boolean inRoom() { return room != null && room.inflatedBy(0).isInside(blockPosition()); }

    private void updateHome() {
        ArmyOrder o = effectiveOrder();
        if (roomMode()) {
            setHomeTo(new BlockPos(room.getCenter().getX(), room.minY(), room.getCenter().getZ()),
                    Math.max(1, Math.min(room.getXSpan(), room.getZSpan()) / 2));
            return;
        }
        if (o == ArmyOrder.GARRISON && garrisonBox != null) {
            setHomeTo(garrisonBox.getCenter(), Math.max(8, Math.max(garrisonBox.getXSpan(), garrisonBox.getZSpan()) / 2));
        } else if (base != null && (o == ArmyOrder.GUARD || o == ArmyOrder.BUILD)) setHomeTo(base, baseRadius + (o == ArmyOrder.BUILD ? 8 : 0));
        else clearHome();
    }

    // ------------------------------------------------------------------ v8 garrison (§52)

    public int getGarrisonId() { return garrisonId; }

    @Nullable
    public net.minecraft.world.level.levelgen.structure.BoundingBox getGarrisonBox() { return garrisonBox; }

    /** Stays in {@code terr} as its garrison (order GARRISON). */
    public void setGarrison(Territories.Territory terr) {
        garrisonId = terr.id();
        garrisonBox = terr.box();
        setDepositPending(false);
        setOrder(ArmyOrder.GARRISON);
    }

    /** Released from the garrison: guard the base if there is one, else follow. */
    public void clearGarrison() {
        garrisonId = 0;
        garrisonBox = null;
        setOrder(base != null ? ArmyOrder.GUARD : ArmyOrder.FOLLOW);
    }

    /** Pieces that obey army-wide orders (garrisons stay where they are). */
    public boolean isCommandable() { return getOrder() != ArmyOrder.GARRISON || garrisonBox == null; }

    public SimpleContainer bag() { return bag; }

    public void setDepositPending(boolean b) {
        depositPending = b;
        if (!b) { deliveryAnnounced = false; noDeclineOffer = false; }
        deliverTicks = 0;
    }

    public boolean isDepositPending() { return depositPending; }

    public PieceCrafter crafter() { return crafter; }

    /** §55: the owner declined the loot: keep the bag and go crafting. False if there is nothing to keep. */
    public boolean decline() {
        if (bag.isEmpty() || crafter.active()) return false;
        setDepositPending(false);
        crafter.start();
        return true;
    }

    /** §55 leftovers after crafting: back to the delivery logic (without another «Не надо мне» offer). */
    void deliverLeftovers() {
        depositPending = true;
        noDeclineOffer = true;
        deliveryAnnounced = true;
        deliverTicks = 0;
    }

    /**
     * §54: the owner to throw the loot to (delivery mode «игроку», online, same dimension, within 256 blocks), or
     * null = deposit into the base chest.
     */
    @Nullable
    public ServerPlayer deliveryTarget(ServerLevel level) {
        UUID owner = ownerUUID();
        if (owner == null || !ArmyData.get(level.getServer()).deliverToPlayer(owner)) return null;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p == null || p.level() != level || !p.isAlive() || p.isSpectator() || p.distanceToSqr(this) > 256 * 256) return null;
        return p;
    }

    private static int freeSlots(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (s.isEmpty()) n++;
        return n;
    }

    /** One tick of walking to the owner and throwing the bag at them, one stack per 10 ticks. */
    private void tickDeliver(ServerLevel level, ServerPlayer to) {
        deliverTicks++;
        if (!deliveryAnnounced) {
            deliveryAnnounced = true;
            if (!noDeclineOffer) {
                net.minecraft.network.chat.MutableComponent decline = net.minecraft.network.chat.Component
                        .translatable("gui.thechesspeadoor.army.deliver.decline")
                        .withStyle(st -> st.withColor(net.minecraft.ChatFormatting.RED).withUnderlined(true)
                                .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/chesspeadoor army decline " + getId()))
                                .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(
                                        net.minecraft.network.chat.Component.translatable("gui.thechesspeadoor.army.deliver.decline.hover"))));
                to.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.thechesspeadoor.army.deliver.start",
                        getDisplayName()).withStyle(net.minecraft.ChatFormatting.GOLD).append(" ").append(decline), false);
            }
        }
        double d = distanceToSqr(to);
        if (d > 9.0) {
            if (deliverTicks % 20 == 1) getNavigation().moveTo(to, 1.2);
            if (d > 64 * 64 || deliverTicks > 600) {
                teleportNear(to.blockPosition(), false);
                deliverTicks = 2;
            }
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(to);
        if (freeSlots(to) < 3) {
            if (--waitMsgTicks <= 0) {
                waitMsgTicks = 40;
                to.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.thechesspeadoor.army.deliver.full")
                        .withStyle(net.minecraft.ChatFormatting.YELLOW), true);
            }
            return;
        }
        if (deliverTicks % 10 != 0) return;
        for (int i = 0; i < bag.getContainerSize(); i++) {
            if (!deliverSlot(i)) continue;
            ItemStack s = bag.removeItemNoUpdate(i);
            if (s.isEmpty()) continue;
            net.minecraft.world.entity.item.ItemEntity e = new net.minecraft.world.entity.item.ItemEntity(level, getX(), getEyeY() - 0.2, getZ(), s);
            Vec3 v = to.getEyePosition().subtract(e.position());
            e.setDeltaMovement(v.x * 0.12, v.y * 0.12 + 0.18, v.z * 0.12);
            e.setNoPickUpDelay();
            level.addFreshEntity(e);
            holdAction(PieceAction.THROW, 10);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.ARMY_DELIVER, SoundSource.NEUTRAL, 0.9F, 0.9F + random.nextFloat() * 0.2F);
            break;
        }
        if (!hasDeliverable()) setDepositPending(false);
    }

    @Nullable
    public UUID ownerUUID() {
        EntityReference<LivingEntity> ref = getOwnerReference();
        return ref == null ? null : ref.getUUID();
    }

    /** v8 §53: a pickaxe in either hand counts. */
    public boolean hasPickaxe() { return pickaxeSlot() != null; }

    public boolean hasSword() { return getMainHandItem().is(ItemTags.SWORDS) || getOffhandItem().is(ItemTags.SWORDS); }

    /** The hand holding a pickaxe (main first), or null. */
    @Nullable
    public EquipmentSlot pickaxeSlot() {
        if (getMainHandItem().is(ItemTags.PICKAXES)) return EquipmentSlot.MAINHAND;
        if (getOffhandItem().is(ItemTags.PICKAXES)) return EquipmentSlot.OFFHAND;
        return null;
    }

    /** The held pickaxe (either hand) or EMPTY. */
    public ItemStack pickaxe() {
        EquipmentSlot s = pickaxeSlot();
        return s == null ? ItemStack.EMPTY : getItemBySlot(s);
    }

    public PathBreaker pathBreaker() { return pathBreaker; }

    public PieceSmarts smarts() { return smarts; }

    /** v9 L4: experience points collected from mined ores (spent on enchanting). */
    private int oreXp;

    public int oreXp() { return oreXp; }

    public void spendOreXp(int n) { oreXp = Math.max(0, oreXp - n); }

    void addOreXp(BlockState ore) {
        int xp = ore.is(net.minecraft.world.level.block.Blocks.DIAMOND_ORE) || ore.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_DIAMOND_ORE)
                || ore.is(net.minecraft.world.level.block.Blocks.EMERALD_ORE) ? 5 : ore.is(net.minecraft.tags.BlockTags.COAL_ORES) ? 1 : 3;
        oreXp = Math.min(1000, oreXp + xp);
    }

    /**
     * v8 §53 equip rules: a pickaxe given to a piece holding a sword goes to the off-hand; a sword given to a piece
     * holding a pickaxe becomes the main-hand item and the pickaxe moves to the off-hand. The replaced item is returned
     * (EMPTY if none) so the caller can drop / hand it back.
     */
    public ItemStack equipTool(ItemStack tool) {
        ItemStack main = getMainHandItem(), off = getOffhandItem();
        if (tool.is(ItemTags.PICKAXES)) {
            if (main.is(ItemTags.SWORDS)) {
                setItemSlot(EquipmentSlot.OFFHAND, tool);
                return off;
            }
            setItemSlot(EquipmentSlot.MAINHAND, tool);
            return main;
        }
        // sword (or anything else): main hand; a pickaxe there moves to the off-hand
        if (main.is(ItemTags.PICKAXES)) {
            setItemSlot(EquipmentSlot.OFFHAND, main);
            setItemSlot(EquipmentSlot.MAINHAND, tool);
            return off;
        }
        setItemSlot(EquipmentSlot.MAINHAND, tool);
        return main;
    }

    public String minerStatus() { return miner.statusKey(); }

    /** The order actually carried out (MINE without a pickaxe or base → GUARD/FOLLOW; RAID without a raid → GUARD/FOLLOW). */
    public ArmyOrder effectiveOrder() {
        ArmyOrder o = getOrder();
        if (o == ArmyOrder.GUARD && base == null) return ArmyOrder.FOLLOW;
        if (o == ArmyOrder.MINE && (base == null || !hasPickaxe())) return base != null ? ArmyOrder.GUARD : ArmyOrder.FOLLOW;
        if (o == ArmyOrder.RAID && raid() == null) return base != null ? ArmyOrder.GUARD : ArmyOrder.FOLLOW;
        if (o == ArmyOrder.GARRISON && garrisonBox == null) return base != null ? ArmyOrder.GUARD : ArmyOrder.FOLLOW;
        if (o == ArmyOrder.BUILD && (base == null || !BaseBuilder.hasJob(this))) return base != null ? ArmyOrder.GUARD : ArmyOrder.FOLLOW;
        return o;
    }

    @Nullable
    public ArmyRaid raid() {
        WhiteKingEntity king = king();
        return king == null ? null : king.getRaid();
    }

    @Nullable
    public WhiteKingEntity king() {
        if (this instanceof WhiteKingEntity k) return k;
        UUID owner = ownerUUID();
        return owner == null ? null : ArmyManager.kingOf(level(), owner);
    }

    // ------------------------------------------------------------------ goals

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(4, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this) {
            @Override
            public boolean canUse() { return !crafter.active() && !depositPending && (!roomMode() || inRoom()) && super.canUse(); }

            @Override
            public boolean canContinueToUse() { return !crafter.active() && !depositPending && super.canContinueToUse(); }
        });
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true) {
            @Override
            public boolean canUse() { return specialTicks == 0 && !smarts.golemActive() && super.canUse(); }

            @Override
            public boolean canContinueToUse() { return !smarts.golemActive() && super.canContinueToUse(); }
        });
        this.goalSelector.addGoal(3, new ArmyTaskGoal());
        this.goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.1, 10.0F, 3.0F) {
            @Override
            public boolean canUse() { return effectiveOrder() == ArmyOrder.FOLLOW && super.canUse(); }
        });
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                ArmyOrder o = effectiveOrder();
                if (isPieceSleeping()) return false;
                return (!isTame() || o == ArmyOrder.GUARD || o == ArmyOrder.GARRISON || o == ArmyOrder.FOLLOW && getOwner() == null)
                        && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this, WhitePieceEntity.class).setAlertOthers(WhitePieceEntity.class));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false,
                (e, level) -> isTame() && isArmyEnemy(e)));
    }

    /** Hostiles the army attacks on its own, depending on the current order. */
    private int id() { return getId(); }

    public boolean isArmyEnemy(LivingEntity e) {
        if (e instanceof WhitePieceEntity || e instanceof TamableAnimal t && t.isTame()) return false;
        if (e instanceof AbstractChessPieceEntity a && a.isPrisoner()) return false;
        ArmyOrder o = effectiveOrder();
        return switch (o) {
            case GUARD -> e instanceof Enemy && base != null && base.distToCenterSqr(e.position()) < baseRadius * baseRadius;
            case MINE, BUILD -> e instanceof Enemy && distanceToSqr(e) < 64.0;
            case GARRISON -> (e instanceof Enemy || TerritoryManager.isBlackGarrison(e)) && garrisonBox != null
                    && garrisonBox.inflatedBy(8).isInside(e.blockPosition());
            case RAID -> {
                ArmyRaid r = raid();
                if (r == null || r.phase == ArmyRaid.Phase.RETURN) yield e instanceof Enemy && distanceToSqr(e) < 64.0;
                boolean foe = e instanceof Enemy || e instanceof AbstractChessPieceEntity || r.village() && e instanceof IronGolem;
                yield foe && (distanceToSqr(e) < 24 * 24 || r.box.inflatedBy(8).isInside(e.blockPosition()));
            }
            default -> false;
        };
    }

    /** v9 L5: a beaten black piece (below 35 % health) is taken prisoner instead of being killed. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && getIntellect() >= 5 && target instanceof AbstractChessPieceEntity a && a.isAlive() && !a.isPrisoner()
                && !a.getTags().contains(com.thechesspeadoor.world.structure.RealmBuilder.CASTLE_KING_TAG)
                && a.getHealth() < a.getMaxHealth() * 0.35F && ownerUUID() != null) {
            a.makePrisoner(ownerUUID());
            if (getTarget() == a) setTarget(null);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, a.getX(), a.getY() + 1, a.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
            level.playSound(null, a.getX(), a.getY(), a.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.0F, 0.8F);
            if (getOwner() instanceof ServerPlayer sp) {
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.thechesspeadoor.city.msg.prisoner", a.getDisplayName())
                        .withStyle(net.minecraft.ChatFormatting.GOLD), false);
            }
        }
        return hit;
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target == owner) return false;
        if (target instanceof WhitePieceEntity w && w.isTame()) return false;
        if (target instanceof TamableAnimal t && t.isOwnedBy(owner)) return false;
        if (target instanceof Player p && owner instanceof Player op && !op.canHarmPlayer(p)) return false;
        return true;
    }

    // ------------------------------------------------------------------ tick

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (specialCooldown > 0) specialCooldown--;
        if (!roomLoaded || tickCount % 100 == 3) refreshRoom();
        if (wakeCooldown > 0) wakeCooldown--;
        if (tickCount % 20 == 11) {
            if (wantsSleep(level)) {
                if (!isPieceSleeping()) { setAction(PieceAction.SLEEP); getNavigation().stop(); }
            } else if (isPieceSleeping()) {
                setAction(PieceAction.IDLE);
            }
        }
        if (isPieceSleeping()) {
            getNavigation().stop();
            getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
            if (tickCount % 60 == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.NOTE, getX(), getY() + getBbHeight() * 0.7, getZ(), 1, 0.1, 0.1, 0.1, 0.0);
            return;
        }
        jobs.consider(level);
        if (tickCount % 200 == 37) tickDesire(level);
        if (getIntellect() >= 4) tickL4(level);
        smarts.tick(level);
        if (smarts.holdsPosition()) getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
        if (smarts.golemActive()) {
            if (actionHold > 0) actionHold--;
            return;
        }
        if (garrisonId != 0 && tickCount % 200 == 17 && Territories.get(level.getServer()).byId(garrisonId) == null) clearGarrison();
        LivingEntity target = getTarget();
        if (target != null && isTame() && isOwnedBy(target)) { setTarget(null); target = null; }
        // §53: in a raid fight the melee goal walks into walls when the foe is indoors: dig through
        if (target != null && target.isAlive() && getOrder() == ArmyOrder.RAID && raid() != null
                && raid().phase == ArmyRaid.Phase.FIGHT && distanceToSqr(target) > 6.25) {
            pathBreaker.tick(level, target.position());
        }
        if (specialTicks > 0) {
            tickSpecial(level, target);
            return;
        }
        if (target != null && target.isAlive() && specialCooldown == 0 && onGround() && !isOrderedToSit()) {
            double d = distanceTo(target);
            if (d > 3.0 && d < 8.0 && hasLineOfSight(target) && startSpecial(target)) return;
        }
        if (target != null && target.isAlive() && getOrder() == ArmyOrder.RAID && raid() != null) {
            pathBreaker.tick(level, target.position()); // §53: dig towards an enemy behind a wall
        }
        if (actionHold > 0) {
            actionHold--;
            tickHeldAction(level);
            return;
        }
        if (isInSittingPose()) { setAction(PieceAction.IDLE); return; }
        if (getAction() == PieceAction.MINE && tickCount - actionStart < 10) return;
        Vec3 v = getDeltaMovement();
        setAction(v.x * v.x + v.z * v.z > 0.0004 ? PieceAction.WALK : PieceAction.IDLE);
    }

    /** Effects of a held action (EAT crumbs and munching). */
    private void tickHeldAction(ServerLevel level) {
        if (getAction() == PieceAction.EAT && !eatStack.isEmpty()) {
            if (actionHold % 4 == 0) {
                Vec3 look = getLookAngle();
                level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, eatStack),
                        getX() + look.x * 0.4, getEyeY() - 0.2, getZ() + look.z * 0.4, 4, 0.12, 0.08, 0.12, 0.05);
            }
            if (actionHold % 8 == 0) playSound(ModSounds.PIECE_EAT, 0.7F, 0.9F + random.nextFloat() * 0.2F);
            if (actionHold == 0) eatStack = ItemStack.EMPTY;
        }
    }

    /** Piece-specific move (as the black pieces): knight leaps, bishop dashes diagonally, rook charges, queen dashes. */
    private boolean startSpecial(LivingEntity target) {
        Vec3 d = target.position().subtract(position());
        Vec3 flat = new Vec3(d.x, 0, d.z).normalize();
        axeJump = false;
        knightL = false;
        if (getIntellect() >= 4 && getMainHandItem().is(ItemTags.AXES) && kind != PieceKind.KNIGHT) {
            // v9 L4 axe jump attack: leap up and chop down
            setDeltaMovement(flat.x * 0.45, 0.78, flat.z * 0.45);
            setAction(PieceAction.LEAP);
            axeJump = true;
            hurtMarked = true;
            specialTicks = 1;
            specialHit = false;
            specialCooldown = 60 + random.nextInt(40);
            getNavigation().stop();
            return true;
        }
        switch (kind) {
            case KNIGHT -> {
                if (getIntellect() >= 4) {
                    // v9 L4 knight L-jump: two forward, then one to the side mid-air
                    setDeltaMovement(flat.x * 0.6, 0.6, flat.z * 0.6);
                    setAction(PieceAction.LEAP);
                    knightL = true;
                    break;
                }
                setDeltaMovement(flat.x * 0.75, 0.62, flat.z * 0.75);
                setAction(PieceAction.LEAP);
            }
            case BISHOP -> {
                double sx = Math.signum(flat.x == 0 ? 1 : flat.x), sz = Math.signum(flat.z == 0 ? 1 : flat.z);
                Vec3 diag = new Vec3(sx, 0, sz).normalize();
                setDeltaMovement(diag.x * 1.0, 0.1, diag.z * 1.0);
                setAction(PieceAction.DASH);
            }
            case ROOK -> {
                Vec3 axis = Math.abs(flat.x) > Math.abs(flat.z) ? new Vec3(Math.signum(flat.x), 0, 0) : new Vec3(0, 0, Math.signum(flat.z));
                setDeltaMovement(axis.x * 0.9, 0.05, axis.z * 0.9);
                setAction(PieceAction.DASH);
            }
            case QUEEN -> {
                setDeltaMovement(flat.x * 1.1, 0.1, flat.z * 1.1);
                setAction(PieceAction.DASH);
            }
            default -> {
                return false;
            }
        }
        hurtMarked = true;
        specialTicks = 1;
        specialHit = false;
        specialCooldown = 80 + random.nextInt(40);
        getNavigation().stop();
        return true;
    }

    private void tickSpecial(ServerLevel level, @Nullable LivingEntity target) {
        specialTicks++;
        if (knightL && specialTicks == 7) {
            Vec3 v = getDeltaMovement();
            Vec3 side = new Vec3(-v.z, 0, v.x).normalize().scale(random.nextBoolean() ? 0.35 : -0.35);
            setDeltaMovement(v.x * 0.5 + side.x, v.y, v.z * 0.5 + side.z);
            hurtMarked = true;
        }
        if (!specialHit && target != null && getBoundingBox().inflate(axeJump ? 1.0 : 0.5).intersects(target.getBoundingBox())) {
            specialHit = true;
            doHurtTarget(level, target);
            if (axeJump) {
                target.hurtServer(level, damageSources().mobAttack(this), 4.0F);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, target.getX(), target.getY() + 1, target.getZ(), 12, 0.4, 0.4, 0.4, 0.2);
            }
        }
        if (specialTicks > 25 || specialTicks > 4 && onGround()) {
            specialTicks = 0;
            setAction(PieceAction.IDLE);
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return distance > 5.0 && super.causeFallDamage(distance - 3.0, multiplier, source);
    }

    // ------------------------------------------------------------------ damage

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (isInvulnerable() && jobs.away()) return false;
        wakeUp();
        if (isTame() && attacker != null) {
            if (isOwnedBy(attacker instanceof LivingEntity l ? l : null)) return false;
            if (attacker instanceof WhitePieceEntity w && w.isTame() && w.ownerUUID() != null && w.ownerUUID().equals(ownerUUID())) return false;
            if (source.getDirectEntity() instanceof Projectile pr && pr.getOwner() instanceof LivingEntity o && isOwnedBy(o)) return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean isOwnedBy(@Nullable LivingEntity e) {
        return e != null && super.isOwnedBy(e);
    }

    // ------------------------------------------------------------------ interaction

    private static boolean isGold(ItemStack s) { return s.is(Items.GOLD_INGOT) || s.is(Items.GOLD_BLOCK); }

    /** Base chance per gold ingot (§46). */
    public static double tameChance(PieceKind kind) {
        return switch (kind) {
            case PAWN -> 0.33;
            case KNIGHT, BISHOP -> 0.20;
            case ROOK -> 0.15;
            case QUEEN -> 0.10;
            case KING -> 0.08;
        };
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level().isClientSide()) {
            boolean mine = isTame() && isOwnedBy(player);
            return mine || !isTame() && isGold(stack) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!isTame()) {
            if (!isGold(stack)) return super.mobInteract(player, hand);
            double chance = tameChance(kind) * (stack.is(Items.GOLD_BLOCK) ? 4 : 1) * (RealmClock.isTrian(level()) ? 2 : 1);
            stack.consume(1, player);
            if (random.nextDouble() < chance) {
                tame(player);
                setTarget(null);
                getNavigation().stop();
                setOrder(ArmyOrder.FOLLOW);
                setHealth(getMaxHealth());
                level().broadcastEntityEvent(this, (byte) 7);
                playSound(ModSounds.WHITE_PIECE_TAME, 1.0F, 1.0F);
            } else {
                level().broadcastEntityEvent(this, (byte) 6);
                playSound(ModSounds.WHITE_PIECE_TAME_FAIL, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!isOwnedBy(player)) return InteractionResult.PASS;
        if (isPieceSleeping()) {
            wakeUp();
            return InteractionResult.SUCCESS_SERVER;
        }
        if (this instanceof WhiteKingEntity king && stack.is(ModItems.BLACK_CROWN) && player instanceof ServerPlayer sp) {
            // §51: the crown of a castle on your own White King -> that castle is yours
            if (BaseManager.crownOnKing(sp, king, stack)) setAction(PieceAction.COMMAND);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (player.isShiftKeyDown() && isBaggable(stack)) {
            // v9: Shift+RMB with a plain item puts it into the piece's bag
            ItemStack rest = bag.addItem(stack.copy());
            int given = stack.getCount() - rest.getCount();
            if (given <= 0) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.thechesspeadoor.army.bag_full")
                        .withStyle(net.minecraft.ChatFormatting.YELLOW), true);
                return InteractionResult.SUCCESS_SERVER;
            }
            if (!player.getAbilities().instabuild) stack.shrink(given);
            playSound(SoundEvents.ITEM_PICKUP, 0.6F, 0.8F);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.thechesspeadoor.army.bag_given", given,
                    rest.isEmpty() ? stack.getHoverName() : rest.getHoverName()), true);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (player.isShiftKeyDown() && stack.isEmpty()) {
            if (this instanceof WhiteKingEntity king && player instanceof ServerPlayer sp) {
                setAction(PieceAction.COMMAND);
                ArmyManager.sendStatus(sp, king, true);
                return InteractionResult.SUCCESS_SERVER;
            }
            // §53: the off-hand item first, then the main hand
            EquipmentSlot from = !getOffhandItem().isEmpty() ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
            ItemStack held = getItemBySlot(from);
            if (!held.isEmpty()) {
                setItemSlot(from, ItemStack.EMPTY);
                player.setItemInHand(hand, held);
                playSound(SoundEvents.ITEM_PICKUP, 0.6F, 1.0F);
                if (getOrder() == ArmyOrder.MINE) miner.reset();
                return InteractionResult.SUCCESS_SERVER;
            }
            return InteractionResult.PASS;
        }
        // armour put on by hand: right-click with a helmet / chestplate / leggings / boots
        net.minecraft.world.item.equipment.Equippable eq = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        if (eq != null && eq.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
            ItemStack old = getItemBySlot(eq.slot());
            setItemSlot(eq.slot(), stack.split(1));
            setDropChance(eq.slot(), 2.0F);
            if (!old.isEmpty() && !player.getInventory().add(old) && level() instanceof ServerLevel sl) spawnAtLocation(sl, old);
            playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8F, 1.0F);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SWORDS)) {
            ItemStack old = equipTool(stack.split(1));
            if (!old.isEmpty() && level() instanceof ServerLevel sl) spawnAtLocation(sl, old);
            playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8F, 1.0F);
            if (getOrder() == ArmyOrder.MINE) miner.reset();
            updateHome();
            return InteractionResult.SUCCESS_SERVER;
        }
        net.minecraft.world.food.FoodProperties food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
        if (food != null) {
            // §56: any food; max once per 2 s
            if (tickCount - lastEatTick < 40) return InteractionResult.SUCCESS_SERVER;
            lastEatTick = tickCount;
            eatStack = stack.copyWithCount(1);
            boolean hurt = getHealth() < getMaxHealth();
            heal(food.nutrition() * 2.0F);
            stack.consume(1, player);
            getNavigation().stop();
            holdAction(PieceAction.EAT, 30);
            playSound(ModSounds.PIECE_EAT, 1.0F, 1.0F);
            if (hurt) {
                level().broadcastEntityEvent(this, (byte) 7);
            } else {
                // happy bounce
                if (onGround()) setDeltaMovement(getDeltaMovement().add(0, 0.32, 0));
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight(), getZ(), 6, 0.3, 0.2, 0.3, 0.0);
                }
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if ((stack.is(Items.GOLD_NUGGET) || stack.is(ModItems.CHESS_BERRIES)) && getHealth() < getMaxHealth()) {
            heal(4.0F);
            stack.consume(1, player);
            level().broadcastEntityEvent(this, (byte) 7);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (stack.isEmpty()) {
            boolean sit = !isOrderedToSit();
            setOrder(sit ? ArmyOrder.STAY : ArmyOrder.FOLLOW);
            jumping = false;
            getNavigation().stop();
            setTarget(null);
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }

    // ------------------------------------------------------------------ helpers

    /** Teleport to a free spot within 3 blocks of {@code pos} (at the surface if {@code surface}). */
    public boolean teleportNear(BlockPos pos, boolean surface) {
        if (!(level() instanceof ServerLevel level) || !level.isLoaded(pos)) return false;
        for (int i = 0; i < 12; i++) {
            int x = pos.getX() + (i == 0 ? 0 : random.nextIntBetweenInclusive(-3, 3));
            int z = pos.getZ() + (i == 0 ? 0 : random.nextIntBetweenInclusive(-3, 3));
            int y = surface ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : pos.getY() + (i == 0 ? 0 : random.nextIntBetweenInclusive(-1, 1));
            BlockPos p = new BlockPos(x, y, z);
            if (!level.isLoaded(p)) continue;
            BlockState below = level.getBlockState(p.below());
            if (below.getCollisionShape(level, p.below()).isEmpty() || !below.getFluidState().isEmpty()) continue;
            Vec3 at = Vec3.atBottomCenterOf(p);
            if (!level.noCollision(this, getBoundingBox().move(at.subtract(position())))) continue;
            snapTo(at.x, at.y, at.z, getYRot(), getXRot());
            getNavigation().stop();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ save / death

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Order", getOrder().ordinal());
        out.putInt("Intellect", getIntellect());
        out.putInt("OreXp", oreXp);
        out.putInt("Desire", desire);
        jobs.save(out);
        out.storeNullable("Base", BlockPos.CODEC, base);
        out.putInt("BaseRadius", baseRadius);
        out.putBoolean("DepositPending", depositPending);
        bag.storeAsItemList(out.list("Bag", ItemStack.CODEC));
        miner.save(out);
        crafter.save(out);
        out.putBoolean("NoDeclineOffer", noDeclineOffer);
        out.putBoolean("DeliveryAnnounced", deliveryAnnounced);
        out.putInt("GarrisonId", garrisonId);
        out.storeNullable("GarrisonBox", net.minecraft.world.level.levelgen.structure.BoundingBox.CODEC, garrisonBox);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        base = in.read("Base", BlockPos.CODEC).orElse(null);
        baseRadius = in.getIntOr("BaseRadius", BASE_RADIUS);
        this.entityData.set(DATA_ORDER, (byte) ArmyOrder.byId(in.getIntOr("Order", 0)).ordinal());
        this.entityData.set(DATA_INTELLECT, Math.max(Intellect.MIN, Math.min(Intellect.MAX, in.getIntOr("Intellect", Intellect.MIN))));
        depositPending = in.getBooleanOr("DepositPending", false);
        in.list("Bag", ItemStack.CODEC).ifPresent(bag::fromItemList);
        miner.load(in);
        crafter.load(in);
        noDeclineOffer = in.getBooleanOr("NoDeclineOffer", false);
        deliveryAnnounced = in.getBooleanOr("DeliveryAnnounced", false);
        garrisonId = in.getIntOr("GarrisonId", 0);
        oreXp = in.getIntOr("OreXp", 0);
        desire = in.getIntOr("Desire", 0);
        jobs.load(in);
        if (getIntellect() >= 3 && desire == 0) desire = 1;
        garrisonBox = in.read("GarrisonBox", net.minecraft.world.level.levelgen.structure.BoundingBox.CODEC).orElse(null);
        updateHome();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        crafter.stop();
        if (level() instanceof ServerLevel sl) {
            for (ItemStack s : bag.removeAllItems()) spawnAtLocation(sl, s);
        }
    }

    @Override
    public boolean isFood(ItemStack stack) { return false; }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }

    @Override
    public boolean removeWhenFarAway(double d) { return false; }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.WHITE_PIECE_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ARMOR_STAND_HIT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ARMOR_STAND_BREAK; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.STONE_STEP, 0.3F, 1.3F);
    }

    @Override
    public int getAmbientSoundInterval() { return 300; }

    // ------------------------------------------------------------------ order behaviour

    /** Carries out GUARD (stay inside the base), MINE, RAID and pending deposits. */
    private class ArmyTaskGoal extends Goal {
        private int recalc;
        @Nullable
        private BlockPos fightGoal;
        private int fightStuck;
        private double fightBest = Double.MAX_VALUE;

        ArmyTaskGoal() { setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK)); }

        @Override
        public boolean canUse() {
            if (!isTame() || isPassenger() || smarts.golemActive() || isPieceSleeping()) return false;
            if (crafter.active() || depositPending || jobs.active()) return true;
            if (roomMode()) return !inRoom();
            if (isOrderedToSit()) return false;
            return switch (effectiveOrder()) {
                case GUARD -> base != null && base.distToCenterSqr(position()) > (baseRadius - 2) * (baseRadius - 2);
                case GARRISON -> garrisonBox != null && !garrisonBox.inflatedBy(-2).isInside(new BlockPos(getBlockX(), garrisonBox.getCenter().getY(), getBlockZ()));
                case MINE, RAID, BUILD -> true;
                default -> false;
            };
        }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void start() {
            recalc = 0;
            // a sitting (STAY) piece still stands up to deliver its loot or to craft, then sits back down
            if (isOrderedToSit()) { setOrderedToSit(false); setInSittingPose(false); }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            if (getOrder() == ArmyOrder.STAY) { setOrderedToSit(true); setInSittingPose(true); }
        }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        /** moveTo, but a far goal (beyond the path range) is approached through a waypoint 20 blocks towards it. */
        private void approach(BlockPos p, double speed) {
            double dx = p.getX() + 0.5 - getX(), dz = p.getZ() + 0.5 - getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist <= 28 || !(level() instanceof ServerLevel sl)) { moveTo(p, speed); return; }
            int wx = (int) Math.floor(getX() + dx / dist * 20), wz = (int) Math.floor(getZ() + dz / dist * 20);
            int wy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
            moveTo(new BlockPos(wx, Math.min(wy, p.getY() + 8), wz), speed);
        }

        private void moveTo(BlockPos p, double speed) {
            if (--recalc <= 0) {
                recalc = 20;
                getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, speed);
            }
        }

        @Override
        public void tick() {
            if (!(level() instanceof ServerLevel level)) return;
            if (crafter.active()) {
                crafter.tick(level);
                return;
            }
            if (depositPending) {
                if (!hasDeliverable()) { setDepositPending(false); return; }
                ServerPlayer to = deliveryTarget(level);
                if (to != null) {
                    tickDeliver(level, to);
                    return;
                }
                BlockPos dest = base;
                WhiteKingEntity k = king();
                if (dest == null && k != null) dest = k.blockPosition();
                if (dest == null) { setDepositPending(false); return; }
                if (position().distanceToSqr(Vec3.atBottomCenterOf(dest)) < 49.0) {
                    ArmyManager.deposit(level, WhitePieceEntity.this, dest);
                    setDepositPending(false);
                } else {
                    moveTo(dest, 1.0);
                    if (position().distanceToSqr(Vec3.atBottomCenterOf(dest)) > 96 * 96) teleportNear(dest, true);
                }
                return;
            }
            if (jobs.active()) {
                jobs.tick(level);
                return;
            }
            if (roomMode() && !inRoom()) {
                BlockPos to = new BlockPos(room.getCenter().getX(), room.minY(), room.getCenter().getZ());
                moveTo(to, 1.0);
                if (position().distanceToSqr(Vec3.atBottomCenterOf(to)) > 48 * 48 && level.isLoaded(to)) teleportNear(to, false);
                return;
            }
            switch (effectiveOrder()) {
                case GUARD -> { if (base != null) moveTo(base, 1.0); }
                case MINE -> { if (base != null) miner.tick(level, base); }
                case BUILD -> BaseBuilder.tickPiece(level, WhitePieceEntity.this);
                case GARRISON -> {
                    if (garrisonBox != null) {
                        BlockPos c = garrisonBox.getCenter();
                        BlockPos to = new BlockPos(c.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()), c.getZ());
                        moveTo(to, 1.0);
                        if (position().distanceToSqr(Vec3.atCenterOf(to)) > 96 * 96 && level.isLoaded(to)) teleportNear(to, true);
                    }
                }
                case RAID -> tickRaid(level);
                default -> {}
            }
        }

        private void tickRaid(ServerLevel level) {
            WhiteKingEntity k = king();
            ArmyRaid r = raid();
            if (k == null || r == null) return;
            if (pathBreaker.busy()) { pathBreaker.tick(level, position()); return; }
            if (WhitePieceEntity.this == k && (r.phase == ArmyRaid.Phase.MARCH || r.phase == ArmyRaid.Phase.RETURN)) {
                pathBreaker.tick(level, Vec3.atBottomCenterOf(r.destination()));
                k.leadMarch(level, r);
                return;
            }
            double toKing = distanceToSqr(k);
            switch (r.phase) {
                case MARCH, RETURN -> {
                    if (toKing > 40 * 40) teleportNear(k.blockPosition(), false);
                    else if (toKing > 25) { moveTo(k.blockPosition(), 1.25); pathBreaker.tick(level, k.position()); }
                }
                case FIGHT -> {
                    // pick a foe inside the structure even without line of sight (the castle king sits on his throne indoors)
                    LivingEntity foe = getTarget();
                    LivingEntity near = null;
                    if ((foe == null || !foe.isAlive()) && tickCount % 20 == id() % 20) {
                        near = level.getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.of(r.box.inflatedBy(8)),
                                        e -> e.isAlive() && isArmyEnemy(e))
                                .stream().min(java.util.Comparator.comparingDouble(WhitePieceEntity.this::distanceToSqr)).orElse(null);
                        // close enough for the melee goal to path to it: make it the target
                        if (near != null && distanceToSqr(near) < 24 * 24) { setTarget(near); foe = near; }
                        else if (near != null) fightGoal = near.blockPosition();
                    }
                    BlockPos aim = foe != null && foe.isAlive() ? foe.blockPosition() : fightGoal;
                    if (aim != null) {
                        // no way found to the foe for 10 s (cliffs, walls): get in next to it, like stragglers on the march
                        double dAim = distanceToSqr(Vec3.atCenterOf(aim));
                        if (dAim < fightBest - 4) { fightBest = dAim; fightStuck = 0; }
                        else if (++fightStuck > 200 && dAim > 36) {
                            teleportNear(aim, false);
                            fightStuck = 0;
                            fightBest = Double.MAX_VALUE;
                        }
                    } else { fightStuck = 0; fightBest = Double.MAX_VALUE; }
                    if (foe != null && foe.isAlive()) {
                        // the melee goal could not find a path: walk / dig towards the foe
                        approach(foe.blockPosition(), 1.15);
                        pathBreaker.tick(level, foe.position());
                    } else if (fightGoal != null && level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(fightGoal).inflate(3),
                            e -> e.isAlive() && isArmyEnemy(e)).size() > 0) {
                        approach(fightGoal, 1.15);
                        pathBreaker.tick(level, Vec3.atBottomCenterOf(fightGoal));
                    } else {
                        fightGoal = null;
                        BlockPos c = r.box.getCenter();
                        BlockPos centre = r.village()
                                ? new BlockPos(c.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()), c.getZ())
                                : r.target;
                        if (distanceToSqr(Vec3.atCenterOf(centre)) > 36) { approach(centre, 1.1); pathBreaker.tick(level, Vec3.atBottomCenterOf(centre)); }
                    }
                    if (toKing > 64 * 64) teleportNear(k.blockPosition(), false);
                }
                case LOOT -> {
                    if (raidChest == null || r.looted.contains(raidChest)) {
                        raidChest = bagIsFull() ? null : r.claimChest(blockPosition());
                        raidChestTicks = 0;
                    }
                    if (raidChest == null) {
                        if (WhitePieceEntity.this != k && toKing > 25) moveTo(k.blockPosition(), 1.0);
                        return;
                    }
                    raidChestTicks++;
                    if (distanceToSqr(Vec3.atCenterOf(raidChest)) < 9.0) {
                        ArmyManager.lootContainer(level, WhitePieceEntity.this, raidChest, r);
                        raidChest = null;
                    } else if (raidChestTicks > 400) {
                        r.looted.add(raidChest); // unreachable: skip it
                        raidChest = null;
                    } else {
                        moveTo(raidChest, 1.1);
                        pathBreaker.tick(level, Vec3.atCenterOf(raidChest));
                    }
                }
            }
        }
    }

    public boolean bagIsFull() {
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack s = bag.getItem(i);
            if (s.isEmpty() || s.getCount() < s.getMaxStackSize()) return false;
        }
        return true;
    }
}
