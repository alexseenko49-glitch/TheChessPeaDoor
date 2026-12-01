package com.thechesspeadoor.entity.companion;

import com.thechesspeadoor.block.GeneratorHatchBlock;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The knight from the lab generator. Captive (energy drained since 1992) until the generator is shut down,
 * then a companion that protects its owner from the Chess Monster (ARCHITECTURE.md section 13).
 *
 * <p>Captive behaviour (server state machine, see {@link KnightMood}): a player entering the generator hall is
 * noticed once per visit; an arrow stuck in the chamber glass startles it; a player staying within 6 blocks for
 * 30 s makes it twitch; food thrown into the chamber through the open {@code generator_hatch} makes it shuffle to
 * the food, eat it, rest and then bump the glass on the player's side.
 *
 * <p>Freed ({@link #free(ServerPlayer)}, by the generator switch): tamed to that player, follows (teleports when
 * far), sits on right-click, and pounces on a Chess Monster within 16 blocks: rides it (monster PINNED) and
 * bites until it is thrown off.
 *
 * RENDER CONTRACT: {@link #getMood()}, {@link #getMoodTicks()}, {@link #getEnergy()} (0..1), {@link #isSitting()}.
 */
public class CompanionKnightEntity extends PathfinderMob {
    private static final EntityDataAccessor<Byte> DATA_MOOD =
            SynchedEntityData.defineId(CompanionKnightEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_ENERGY =
            SynchedEntityData.defineId(CompanionKnightEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_SITTING =
            SynchedEntityData.defineId(CompanionKnightEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int YEAR_OF_THE_EXPERIMENT = 1992;
    private static final double NOTICE_RANGE = 14.0;
    private static final double TWITCH_RANGE = 6.0;
    private static final int TWITCH_AFTER_TICKS = 30 * 20;
    private static final double DEFEND_RANGE = 16.0;

    private int moodStartTick;

    // ---- saved
    @Nullable
    private UUID ownerId;
    @Nullable
    private BlockPos chamberMin;
    @Nullable
    private BlockPos chamberMax;
    @Nullable
    private BlockPos hatchPos;

    // ---- runtime
    private boolean playerWasNear;
    private int awayTicks = 1000;
    private int nearTicks;
    private int moodTimer;
    @Nullable
    private ItemEntity food;
    private final Set<UUID> seenArrows = new HashSet<>();
    private int pounceCooldown;
    private int stunTicks;
    private int biteTimer;
    @Nullable
    private ChessMonsterEntity prey;

    public CompanionKnightEntity(EntityType<? extends CompanionKnightEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    /** Energy left since the experiment: 1% per year (2026 -> 66%). */
    public static float energyForYear(int year) {
        return Mth.clamp(1.0F - (year - YEAR_OF_THE_EXPERIMENT) / 100.0F, 0.05F, 1.0F);
    }

    public static float currentEnergy() {
        return energyForYear(LocalDate.now().getYear());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MOOD, (byte) KnightMood.CAPTIVE_DORMANT.ordinal());
        builder.define(DATA_ENERGY, 0.66F);
        builder.define(DATA_SITTING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_MOOD.equals(accessor)) this.moodStartTick = this.tickCount;
    }

    public KnightMood getMood() {
        return KnightMood.byId(this.entityData.get(DATA_MOOD));
    }

    public void setMood(KnightMood mood) {
        if (getMood() != mood) {
            this.entityData.set(DATA_MOOD, (byte) mood.ordinal());
            this.moodStartTick = this.tickCount;
        }
    }

    public int getMoodTicks() {
        return Math.max(0, this.tickCount - this.moodStartTick);
    }

    /** Remaining life energy 0..1 (66% in 2026: 1% lost per year since 1992). */
    public float getEnergy() {
        return this.entityData.get(DATA_ENERGY);
    }

    public void setEnergy(float energy) {
        this.entityData.set(DATA_ENERGY, energy);
    }

    /** Freed knight sitting (owner's order). */
    public boolean isSitting() {
        return this.entityData.get(DATA_SITTING);
    }

    public void setSitting(boolean sitting) {
        this.entityData.set(DATA_SITTING, sitting);
    }

    @Nullable
    public UUID getOwnerId() {
        return ownerId;
    }

    /** Sets up a captive knight in its generator chamber (lab generation). */
    public void setCaptive(BlockPos chamberMin, BlockPos chamberMax, @Nullable BlockPos hatchPos) {
        this.chamberMin = chamberMin.immutable();
        this.chamberMax = chamberMax.immutable();
        this.hatchPos = hatchPos == null ? null : hatchPos.immutable();
        this.ownerId = null;
        setSitting(false);
        setMood(KnightMood.CAPTIVE_DORMANT);
        setEnergy(currentEnergy());
        setPersistenceRequired();
    }

    /** The chamber (inclusive block box) or null for a knight spawned elsewhere. */
    @Nullable
    public AABB getChamber() {
        if (chamberMin == null || chamberMax == null) return null;
        return new AABB(Vec3.atLowerCornerOf(chamberMin), Vec3.atLowerCornerOf(chamberMax).add(1, 1, 1));
    }

    @Nullable
    public BlockPos getChamberMin() {
        return chamberMin;
    }

    @Nullable
    public BlockPos getChamberMax() {
        return chamberMax;
    }

    /** The generator was shut down: the knight belongs to {@code player} now. */
    public void free(ServerPlayer player) {
        ownerId = player.getUUID();
        chamberMin = chamberMax = null;
        hatchPos = null;
        setSitting(false);
        setMood(KnightMood.FREED);
        setEnergy(currentEnergy());
        setPersistenceRequired();
        playSound(ModSounds.KNIGHT_HAPPY, 1.2F, 1.0F);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.6, getZ(), 6, 0.4, 0.3, 0.4, 0.0);
        }
    }

    /** The Chess Monster threw the knight off its back. */
    public void onThrownOff() {
        prey = null;
        stunTicks = 50;
        pounceCooldown = 20 * 15;
        setMood(KnightMood.FREED);
        playSound(ModSounds.KNIGHT_STARTLE, 1.0F, 0.8F);
    }

    @Nullable
    private ServerPlayer owner(ServerLevel level) {
        if (ownerId == null) return null;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(ownerId);
        return p != null && p.level() == level ? p : null;
    }

    // ---------------------------------------------------------------- interaction

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        KnightMood mood = getMood();
        if (mood.isCaptive()) {
            return InteractionResult.PASS;
        }
        if (!player.getUUID().equals(ownerId)) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        if (stack.has(DataComponents.FOOD) && getHealth() < getMaxHealth()) {
            heal(6.0F);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            playSound(ModSounds.KNIGHT_EAT, 1.0F, 1.0F);
            return InteractionResult.SUCCESS_SERVER;
        }
        setSitting(!isSitting());
        getNavigation().stop();
        player.displayClientMessage(Component.translatable(isSitting() ? "entity.thechesspeadoor.companion_knight.sit"
                : "entity.thechesspeadoor.companion_knight.follow"), true);
        playSound(ModSounds.KNIGHT_HAPPY, 0.6F, isSitting() ? 0.8F : 1.2F);
        return InteractionResult.SUCCESS_SERVER;
    }

    // ---------------------------------------------------------------- AI

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (pounceCooldown > 0) pounceCooldown--;
        KnightMood mood = getMood();
        if (mood.isCaptive()) {
            tickCaptive(level, mood);
        } else {
            tickFreed(level, mood);
        }
    }

    private void holdStill() {
        getNavigation().stop();
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
    }

    // ---- captive

    private void tickCaptive(ServerLevel level, KnightMood mood) {
        Player nearest = level.getNearestPlayer(this, 32.0);
        if (nearest != null && (nearest.isSpectator())) nearest = null;
        double dist = nearest == null ? Double.MAX_VALUE : distanceTo(nearest);

        // one notice per visit: the player came into the hall after being away
        boolean near = dist < NOTICE_RANGE;
        if (near) {
            if (!playerWasNear && awayTicks > 400 && mood == KnightMood.CAPTIVE_DORMANT) {
                setMood(KnightMood.CAPTIVE_NOTICE);
                moodTimer = 70;
                playSound(ModSounds.KNIGHT_WHIMPER, 0.5F, 1.1F);
                mood = KnightMood.CAPTIVE_NOTICE;
            }
            awayTicks = 0;
        } else {
            awayTicks++;
        }
        playerWasNear = near;

        checkArrows(level);
        mood = getMood();

        // long stay close to the glass: a barely visible twitch
        if (dist < TWITCH_RANGE) {
            nearTicks++;
        } else {
            nearTicks = 0;
        }
        if (nearTicks >= TWITCH_AFTER_TICKS && mood == KnightMood.CAPTIVE_DORMANT) {
            nearTicks = 0;
            setMood(KnightMood.CAPTIVE_TWITCH);
            moodTimer = 30;
            mood = KnightMood.CAPTIVE_TWITCH;
        }

        // food through the hatch
        if (food != null && (food.isRemoved() || !inChamber(food.position()))) food = null;
        if (food == null && (mood == KnightMood.CAPTIVE_DORMANT || mood == KnightMood.CAPTIVE_NOTICE
                || mood == KnightMood.CAPTIVE_TWITCH)) {
            food = findFood(level);
            if (food != null) {
                setMood(KnightMood.CAPTIVE_APPROACH_FOOD);
                mood = KnightMood.CAPTIVE_APPROACH_FOOD;
            }
        }

        switch (mood) {
            case CAPTIVE_DORMANT -> holdStill();
            case CAPTIVE_NOTICE, CAPTIVE_STARTLED, CAPTIVE_TWITCH -> {
                holdStill();
                if (nearest != null && mood != KnightMood.CAPTIVE_TWITCH) getLookControl().setLookAt(nearest, 10.0F, 10.0F);
                if (--moodTimer <= 0) setMood(KnightMood.CAPTIVE_DORMANT);
            }
            case CAPTIVE_APPROACH_FOOD -> {
                if (food == null) {
                    setMood(KnightMood.CAPTIVE_DORMANT);
                    return;
                }
                getLookControl().setLookAt(food, 10.0F, 10.0F);
                if (distanceToSqr(food) < 1.0) {
                    getNavigation().stop();
                    setMood(KnightMood.CAPTIVE_EATING);
                    moodTimer = 50;
                } else if (getNavigation().isDone() || tickCount % 20 == 0) {
                    // slow shuffle: it has little energy left
                    getNavigation().moveTo(food.getX(), food.getY(), food.getZ(), 0.35 + 0.3 * getEnergy());
                }
            }
            case CAPTIVE_EATING -> {
                holdStill();
                if (food != null && !food.isRemoved()) {
                    getLookControl().setLookAt(food, 10.0F, 30.0F);
                    if (moodTimer % 10 == 0) {
                        playSound(ModSounds.KNIGHT_EAT, 0.8F, 0.9F + random.nextFloat() * 0.2F);
                        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food.getItem()), food.getX(), food.getY() + 0.2,
                                food.getZ(), 4, 0.1, 0.1, 0.1, 0.05);
                    }
                }
                if (--moodTimer <= 0) {
                    if (food != null && !food.isRemoved()) {
                        ItemStack s = food.getItem();
                        s.shrink(1);
                        if (s.isEmpty()) food.discard();
                        else food.setItem(s);
                    }
                    food = null;
                    heal(4.0F);
                    setMood(KnightMood.CAPTIVE_REST);
                    moodTimer = 120;
                }
            }
            case CAPTIVE_REST -> {
                holdStill();
                if (--moodTimer <= 0) {
                    setMood(KnightMood.CAPTIVE_BUMP);
                    moodTimer = 80;
                }
            }
            case CAPTIVE_BUMP -> tickBump(level, nearest);
            default -> setMood(KnightMood.CAPTIVE_DORMANT);
        }
        keepInChamber();
    }

    /** Pushes against the glass on the side of the nearest player and bumps it with its body. */
    private void tickBump(ServerLevel level, @Nullable Player nearest) {
        AABB ch = getChamber();
        if (nearest == null || ch == null) {
            if (--moodTimer <= 0) setMood(KnightMood.CAPTIVE_DORMANT);
            return;
        }
        Vec3 c = ch.getCenter();
        Vec3 dir = new Vec3(nearest.getX() - c.x, 0, nearest.getZ() - c.z);
        Vec3 side;
        if (Math.abs(dir.x) > Math.abs(dir.z)) side = new Vec3(Math.signum(dir.x), 0, 0);
        else side = new Vec3(0, 0, Math.signum(dir.z));
        Vec3 target = new Vec3(c.x + side.x * (ch.getXsize() / 2 - 0.5), getY(), c.z + side.z * (ch.getZsize() / 2 - 0.5));
        getLookControl().setLookAt(nearest, 10.0F, 10.0F);
        if (distanceToSqr(target) > 0.3) {
            if (tickCount % 10 == 0) getNavigation().moveTo(target.x, target.y, target.z, 0.5);
        } else {
            getNavigation().stop();
            if (moodTimer % 20 == 0) {
                playSound(ModSounds.KNIGHT_BUMP, 1.0F, 0.9F + random.nextFloat() * 0.2F);
                setDeltaMovement(side.x * 0.15, 0.05, side.z * 0.15);
            }
        }
        if (--moodTimer <= 0) setMood(KnightMood.CAPTIVE_DORMANT);
    }

    private boolean inChamber(Vec3 p) {
        AABB ch = getChamber();
        return ch != null && ch.inflate(0.2).contains(p);
    }

    private void keepInChamber() {
        AABB ch = getChamber();
        if (ch == null) return;
        double x = Mth.clamp(getX(), ch.minX + 0.4, ch.maxX - 0.4);
        double z = Mth.clamp(getZ(), ch.minZ + 0.4, ch.maxZ - 0.4);
        if (x != getX() || z != getZ()) setPos(x, getY(), z);
    }

    @Nullable
    private ItemEntity findFood(ServerLevel level) {
        AABB ch = getChamber();
        if (ch == null || !isHatchOpen(level)) return null;
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, ch.inflate(0.2),
                e -> e.isAlive() && e.getItem().has(DataComponents.FOOD));
        return items.isEmpty() ? null : items.get(0);
    }

    private boolean isHatchOpen(ServerLevel level) {
        if (hatchPos == null) return true;
        BlockState s = level.getBlockState(hatchPos);
        return s.is(ModBlocks.GENERATOR_HATCH) && s.getValue(GeneratorHatchBlock.OPEN);
    }

    /** An arrow stuck in the chamber glass startles the knight. */
    private void checkArrows(ServerLevel level) {
        AABB ch = getChamber();
        if (ch == null || tickCount % 5 != 0) return;
        for (AbstractArrow arrow : level.getEntitiesOfClass(AbstractArrow.class, ch.inflate(1.6))) {
            if (seenArrows.contains(arrow.getUUID())) continue;
            if (arrow.getDeltaMovement().lengthSqr() > 1.0E-3 && !arrow.onGround()) {
                // still flying: check next time
                Vec3 v = arrow.getDeltaMovement();
                if (v.lengthSqr() > 0.01) continue;
            }
            seenArrows.add(arrow.getUUID());
            BlockPos hit = BlockPos.containing(arrow.position().add(arrow.getDeltaMovement().normalize().scale(0.3)));
            boolean glass = false;
            for (BlockPos bp : BlockPos.betweenClosed(hit.offset(-1, -1, -1), hit.offset(1, 1, 1))) {
                BlockState s = level.getBlockState(bp);
                if (s.is(ModBlocks.LAB_GLASS) || s.is(ModBlocks.CRACKED_LAB_GLASS)) {
                    glass = true;
                    break;
                }
            }
            if (glass) {
                setMood(KnightMood.CAPTIVE_STARTLED);
                moodTimer = 50;
                playSound(ModSounds.KNIGHT_STARTLE, 1.2F, 1.0F);
                setDeltaMovement(getDeltaMovement().add(0, 0.25, 0));
            }
        }
        if (seenArrows.size() > 64) seenArrows.clear();
    }

    // ---- freed

    private void tickFreed(ServerLevel level, KnightMood mood) {
        if (stunTicks > 0) {
            stunTicks--;
            holdStill();
            return;
        }
        ServerPlayer owner = owner(level);
        if (mood == KnightMood.PINNING) {
            tickPinning(level);
            return;
        }
        if (mood == KnightMood.POUNCING) {
            tickPouncing(level);
            return;
        }
        if (!isSitting() && pounceCooldown == 0 && tickCount % 10 == 0) {
            ChessMonsterEntity target = findPrey(level, owner);
            if (target != null) {
                startPounce(level, target);
                return;
            }
        }
        if (isSitting()) {
            holdStill();
            return;
        }
        if (owner == null) {
            if (getNavigation().isDone() && random.nextInt(200) == 0) {
                getNavigation().moveTo(getX() + random.nextInt(9) - 4, getY(), getZ() + random.nextInt(9) - 4, 0.6);
            }
            return;
        }
        double d = distanceTo(owner);
        if (d > 24.0 && owner.onGround()) {
            teleportToOwner(level, owner);
        } else if (d > 5.0) {
            if (tickCount % 10 == 0) getNavigation().moveTo(owner, 1.1 + 0.4 * getEnergy());
        } else {
            getNavigation().stop();
            getLookControl().setLookAt(owner, 10.0F, 10.0F);
            if (onGround() && random.nextInt(160) == 0) {
                // happy hop
                setDeltaMovement(getDeltaMovement().add(0, 0.42, 0));
                playSound(ModSounds.KNIGHT_HAPPY, 0.5F, 1.1F + random.nextFloat() * 0.2F);
            }
        }
    }

    private void teleportToOwner(ServerLevel level, ServerPlayer owner) {
        for (int i = 0; i < 12; i++) {
            int dx = random.nextInt(7) - 3, dz = random.nextInt(7) - 3;
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
            BlockPos p = owner.blockPosition().offset(dx, 0, dz);
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos f = p.above(dy);
                if (level.getBlockState(f.below()).isFaceSturdy(level, f.below(), net.minecraft.core.Direction.UP)
                        && level.noCollision(this, getType().getSpawnAABB(f.getX() + 0.5, f.getY(), f.getZ() + 0.5))) {
                    snapTo(f.getX() + 0.5, f.getY(), f.getZ() + 0.5, getYRot(), getXRot());
                    getNavigation().stop();
                    return;
                }
            }
        }
    }

    @Nullable
    private ChessMonsterEntity findPrey(ServerLevel level, @Nullable ServerPlayer owner) {
        List<ChessMonsterEntity> list = level.getEntitiesOfClass(ChessMonsterEntity.class, getBoundingBox().inflate(DEFEND_RANGE),
                m -> m.isAlive() && m.canBePinned() && m.getPassengers().isEmpty()
                        && (owner == null || owner.getUUID().equals(m.getTargetId()) || m.distanceTo(owner) < 24.0));
        ChessMonsterEntity best = null;
        double bd = Double.MAX_VALUE;
        for (ChessMonsterEntity m : list) {
            double d = distanceToSqr(m);
            if (d < bd && hasLineOfSight(m)) {
                bd = d;
                best = m;
            }
        }
        return best;
    }

    private void startPounce(ServerLevel level, ChessMonsterEntity target) {
        prey = target;
        setMood(KnightMood.POUNCING);
        playSound(ModSounds.KNIGHT_STARTLE, 1.0F, 1.4F);
        getNavigation().moveTo(target, 1.6);
    }

    private void tickPouncing(ServerLevel level) {
        ChessMonsterEntity m = prey;
        if (m == null || !m.isAlive() || m.isRemoved() || getMoodTicks() > 200) {
            prey = null;
            pounceCooldown = 100;
            setMood(KnightMood.FREED);
            return;
        }
        getLookControl().setLookAt(m, 30.0F, 30.0F);
        double d = distanceTo(m);
        if (d < 2.6) {
            if (m.beginPinned(this) && startRiding(m, true, true)) {
                setMood(KnightMood.PINNING);
                biteTimer = 0;
                level.playSound(null, getX(), getY(), getZ(), ModSounds.KNIGHT_BUMP, SoundSource.NEUTRAL, 1.4F, 0.7F);
            } else {
                pounceCooldown = 60;
                setMood(KnightMood.FREED);
            }
            return;
        }
        if (d < 7.0 && onGround()) {
            // the leap
            Vec3 dir = new Vec3(m.getX() - getX(), 0, m.getZ() - getZ()).normalize();
            setDeltaMovement(dir.x * 0.9, 0.55, dir.z * 0.9);
            hurtMarked = true;
        } else if (tickCount % 5 == 0) {
            getNavigation().moveTo(m, 1.6);
        }
    }

    private void tickPinning(ServerLevel level) {
        Entity v = getVehicle();
        if (!(v instanceof ChessMonsterEntity m) || !m.isAlive()) {
            if (isPassenger()) stopRiding();
            prey = null;
            pounceCooldown = 200;
            setMood(KnightMood.FREED);
            return;
        }
        if (++biteTimer % 20 == 0) {
            m.hurtServer(level, damageSources().mobAttack(this), 3.0F);
            level.sendParticles(ModParticles.CHESS_SHARD, m.getX(), m.getY() + 2.2, m.getZ(), 6, 0.3, 0.2, 0.3, 0.05);
        }
    }

    // ---------------------------------------------------------------- misc

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(level, source);
        if (source.is(DamageTypeTags.IS_FALL)) return true;
        // the captive knight cannot be hurt through its glass prison; the owner cannot hurt it
        if (getMood().isCaptive()) return true;
        if (ownerId != null && source.getEntity() != null && ownerId.equals(source.getEntity().getUUID())) return true;
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean isPushable() {
        return !getMood().isCaptive() && super.isPushable();
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        KnightMood mood = getMood();
        if (mood == KnightMood.CAPTIVE_DORMANT) return random.nextInt(3) == 0 ? ModSounds.KNIGHT_WHIMPER : null;
        return mood == KnightMood.FREED && !isSitting() ? ModSounds.KNIGHT_HAPPY : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.KNIGHT_STARTLE;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.PIECE_BREAK;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    // ---------------------------------------------------------------- persistence

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        KnightMood mood = getMood();
        // transient moods are saved as their resting mood
        KnightMood saved = mood.isCaptive() ? KnightMood.CAPTIVE_DORMANT : KnightMood.FREED;
        output.putByte("KnightMood", (byte) saved.ordinal());
        output.putBoolean("Sitting", isSitting());
        output.storeNullable("Owner", UUIDUtil.CODEC, ownerId);
        output.storeNullable("ChamberMin", BlockPos.CODEC, chamberMin);
        output.storeNullable("ChamberMax", BlockPos.CODEC, chamberMax);
        output.storeNullable("Hatch", BlockPos.CODEC, hatchPos);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setMood(KnightMood.byId(input.getByteOr("KnightMood", (byte) KnightMood.CAPTIVE_DORMANT.ordinal())));
        setSitting(input.getBooleanOr("Sitting", false));
        ownerId = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        chamberMin = input.read("ChamberMin", BlockPos.CODEC).orElse(null);
        chamberMax = input.read("ChamberMax", BlockPos.CODEC).orElse(null);
        hatchPos = input.read("Hatch", BlockPos.CODEC).orElse(null);
        setEnergy(currentEnergy());
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount == 1) setEnergy(currentEnergy());
    }

    /** Debug helper. */
    public String describe() {
        return getMood() + " energy=" + getEnergy() + " owner=" + Optional.ofNullable(ownerId).map(UUID::toString).orElse("-");
    }
}
