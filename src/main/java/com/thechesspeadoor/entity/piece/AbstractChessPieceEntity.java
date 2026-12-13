package com.thechesspeadoor.entity.piece;

import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.story.NightEvent;
import com.thechesspeadoor.util.WorldHelper;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Base class of the living chess pieces (summoned by the Chess Monster on night 5).
 *
 * RENDER CONTRACT: {@link #getKind()}, {@link #getAction()}, {@link #getActionTicks()}.
 *
 * <p>Each subclass implements its unique behaviour in {@link #tickPiece(ServerLevel, LivingEntity)},
 * driving {@link #setAction(PieceAction)} so that renderers can animate. Pieces spawned by eggs or
 * commands are ordinary hostile mobs (any time of day); pieces of a night event hunt that player and
 * are never saved to disk.
 */
public abstract class AbstractChessPieceEntity extends Monster {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(AbstractChessPieceEntity.class, EntityDataSerializers.BYTE);
    /** v9 §60 L5: taken prisoner by the White army. RENDER CONTRACT: {@link #isPrisoner()} (shackles layer). */
    private static final EntityDataAccessor<Boolean> DATA_PRISONER =
            SynchedEntityData.defineId(AbstractChessPieceEntity.class, EntityDataSerializers.BOOLEAN);
    /** Entity tag also set on prisoners (server side). */
    public static final String PRISONER_TAG = "prisoner";
    @Nullable
    private UUID prisonerOwner;

    public enum DashResult { CONTINUE, HIT, WALL, DONE }

    private int actionStartTick;

    // ---- server-only state
    @Nullable
    private NightEvent event;
    @Nullable
    private UUID eventTargetId;
    private boolean eventEntity;
    protected int attackCooldown;

    // dash state (bishop / rook / queen)
    @Nullable
    protected Vec3 dashDir;
    protected double dashSpeed;
    protected double dashMax;
    protected double dashTraveled;
    protected int dashTicks;

    protected AbstractChessPieceEntity(EntityType<? extends AbstractChessPieceEntity> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.LAVA, -1.0F);
        this.setPathfindingMalus(PathType.DANGER_FIRE, 16.0F);
        this.xpReward = 5;
    }

    public abstract PieceKind getKind();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
        builder.define(DATA_PRISONER, false);
    }

    // ---------------------------------------------------------------- v9 prisoners (§60 L5)

    /** Synced: the piece is a prisoner of a White army (both sides). */
    public boolean isPrisoner() { return this.entityData.get(DATA_PRISONER); }

    @Nullable
    public UUID getPrisonerOwner() { return prisonerOwner; }

    /** Takes the piece prisoner for {@code owner}'s army: it stops fighting and follows the army / sits in the city jail. */
    public void makePrisoner(UUID owner) {
        this.prisonerOwner = owner;
        this.entityData.set(DATA_PRISONER, true);
        addTag(PRISONER_TAG);
        eventEntity = false;
        event = null;
        eventTargetId = null;
        setTarget(null);
        setPersistenceRequired();
        getNavigation().stop();
        stopDash();
        setAction(PieceAction.STUNNED);
    }

    private void tickPrisoner(ServerLevel level) {
        setTarget(null);
        if (getAction() != PieceAction.IDLE && getAction() != PieceAction.WALK) setAction(PieceAction.IDLE);
        if (tickCount % 20 != 0 || prisonerOwner == null) return;
        net.minecraft.core.BlockPos dest = com.thechesspeadoor.entity.army.CityBuilder.prisonerDestination(level, prisonerOwner);
        if (dest == null) return;
        double d = distanceToSqr(Vec3.atBottomCenterOf(dest));
        if (d > 48 * 48 && level.isLoaded(dest)) {
            snapTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, getYRot(), 0);
            getNavigation().stop();
        } else if (d > 6) {
            getNavigation().moveTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, 1.0);
        }
        Vec3 v = getDeltaMovement();
        setAction(v.horizontalDistanceSqr() > 0.0004 ? PieceAction.WALK : PieceAction.IDLE);
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.storeNullable("PrisonerOf", net.minecraft.core.UUIDUtil.CODEC, prisonerOwner);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
        super.readAdditionalSaveData(in);
        prisonerOwner = in.read("PrisonerOf", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        this.entityData.set(DATA_PRISONER, prisonerOwner != null);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) {
            this.actionStartTick = this.tickCount;
        }
    }

    public PieceAction getAction() {
        return PieceAction.byId(this.entityData.get(DATA_ACTION));
    }

    /** Server side: set the current action (resets {@link #getActionTicks()} on both sides). */
    public void setAction(PieceAction action) {
        if (getAction() != action) {
            this.entityData.set(DATA_ACTION, (byte) action.ordinal());
            this.actionStartTick = this.tickCount;
        }
    }

    public int getActionTicks() {
        return Math.max(0, this.tickCount - this.actionStartTick);
    }

    // ---------------------------------------------------------------- goals & targeting

    /** Whether the piece floats in water (the bishop sinks). */
    protected boolean canFloat() {
        return true;
    }

    @Override
    protected void registerGoals() {
        if (canFloat()) this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, AbstractChessPieceEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    public void setupEvent(@Nullable NightEvent event, ServerPlayer target) {
        this.event = event;
        this.eventTargetId = target.getUUID();
        this.eventEntity = true;
        this.setTarget(target);
    }

    @Nullable
    public NightEvent getEvent() {
        return event;
    }

    public boolean isEventEntity() {
        return eventEntity;
    }

    @Nullable
    public UUID getEventTargetId() {
        return eventTargetId;
    }

    /** The living target: the attacker / nearest player, or the event's player. */
    @Nullable
    protected LivingEntity currentTarget(ServerLevel level) {
        LivingEntity t = getTarget();
        if (t != null && t.isAlive() && t.level() == level() && !(t instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            return t;
        }
        if (eventTargetId != null) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(eventTargetId);
            if (p != null && p.isAlive() && p.level() == level && !p.isSpectator() && !p.isCreative()) {
                setTarget(p);
                return getTarget() == p ? p : null;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- AI driver

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (attackCooldown > 0) attackCooldown--;
        sanitizeMotion();
        if (isPrisoner()) {
            tickPrisoner(level);
            return;
        }
        tickPiece(level, currentTarget(level));
    }

    /** v5: never let a NaN/infinite velocity or rotation reach the client (renderers would draw garbage). */
    protected void sanitizeMotion() {
        Vec3 v = getDeltaMovement();
        if (!Double.isFinite(v.x) || !Double.isFinite(v.y) || !Double.isFinite(v.z)) setDeltaMovement(Vec3.ZERO);
        if (dashDir != null && (!Double.isFinite(dashDir.x) || !Double.isFinite(dashDir.z))) dashDir = null;
        if (!Float.isFinite(getYRot())) setYRot(0.0F);
        if (!Float.isFinite(getXRot())) setXRot(0.0F);
        if (!Float.isFinite(getYHeadRot())) setYHeadRot(getYRot());
        if (!Float.isFinite(yBodyRot)) setYBodyRot(getYRot());
    }

    /** Per-tick unique behaviour (server side). {@code target} may be null. */
    protected abstract void tickPiece(ServerLevel level, @Nullable LivingEntity target);

    // ---------------------------------------------------------------- shared helpers

    protected void holdStill() {
        getNavigation().stop();
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
    }

    protected void faceTowards(Vec3 pos) {
        float yaw = (float) (Mth.atan2(pos.z - getZ(), pos.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    protected double horizontalDistanceTo(Entity e) {
        double dx = e.getX() - getX(), dz = e.getZ() - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Melee strike when the target is within {@code reach} (horizontal) and the cooldown has elapsed. */
    protected boolean meleeIfClose(ServerLevel level, LivingEntity target, double reach, int cooldown) {
        if (attackCooldown > 0) return false;
        double dy = target.getY() - getY();
        if (horizontalDistanceTo(target) <= reach + target.getBbWidth() * 0.5 && dy > -1.5 && dy < getBbHeight()
                && hasLineOfSight(target)) {
            swing(InteractionHand.MAIN_HAND);
            doHurtTarget(level, target);
            attackCooldown = cooldown;
            return true;
        }
        return false;
    }

    /** Pushes {@code target} along {@code dir} (horizontal) with {@code strength}, plus some lift. */
    protected static void shove(LivingEntity target, Vec3 dir, double strength, double lift) {
        double res = 1.0;
        var attr = target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (attr != null) res = Math.max(0.0, 1.0 - attr.getValue());
        Vec3 v = target.getDeltaMovement();
        target.setDeltaMovement(v.x * 0.5 + dir.x * strength * res, Math.max(v.y, lift * res), v.z * 0.5 + dir.z * strength * res);
        target.hurtMarked = true;
        target.needsSync = true;
    }

    /**
     * Cardinal-axis movement (pawn, rook): moves along X or Z only, up to {@code maxStep} blocks.
     * {@code align}: move along the axis with the <em>smaller</em> offset (to line up with the target)
     * instead of the larger one.
     */
    protected boolean cardinalMove(LivingEntity target, double speed, double maxStep, boolean align) {
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        if (align) alongX = !alongX;
        double delta = alongX ? dx : dz;
        if (Math.abs(delta) < 0.6) {
            alongX = !alongX;
            delta = alongX ? dx : dz;
        }
        double step = Math.copySign(Math.min(Math.abs(delta), maxStep), delta);
        double tx = alongX ? getX() + step : getX();
        double tz = alongX ? getZ() : getZ() + step;
        return getNavigation().moveTo(tx, getY(), tz, speed);
    }

    protected void startDash(Vec3 dir, double speed, double maxDistance) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        dashDir = flat.lengthSqr() < 1.0E-6 ? Vec3.directionFromRotation(0, getYRot()) : flat.normalize();
        dashSpeed = speed;
        dashMax = maxDistance;
        dashTraveled = 0;
        dashTicks = 0;
        getNavigation().stop();
        setAction(PieceAction.DASH);
    }

    /**
     * Advances a straight dash: the velocity is set every tick so the speed is exact (vanilla travel moves
     * by the current velocity, then applies friction). Hits the first player in the way.
     */
    protected DashResult tickDash(ServerLevel level, float damage, double knockback, double lift) {
        if (dashDir == null) return DashResult.DONE;
        if (dashTicks > 1 && horizontalCollision) return DashResult.WALL;
        AABB box = getBoundingBox().inflate(0.35, 0.1, 0.35);
        for (Player p : level.getEntitiesOfClass(Player.class, box, pl -> pl.isAlive() && !pl.isSpectator() && !pl.isCreative())) {
            swing(InteractionHand.MAIN_HAND);
            p.hurtServer(level, damageSources().mobAttack(this), damage);
            shove(p, dashDir, knockback, lift);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_HIT, SoundSource.HOSTILE, 1.2F, 0.8F);
            return DashResult.HIT;
        }
        if (dashTraveled >= dashMax) return DashResult.DONE;
        Vec3 v = getDeltaMovement();
        setDeltaMovement(dashDir.x * dashSpeed, v.y, dashDir.z * dashSpeed);
        faceTowards(position().add(dashDir));
        dashTicks++;
        dashTraveled += dashSpeed;
        if (dashTicks % 3 == 0) {
            level.sendParticles(ModParticles.VOID_MOTE, getX(), getY() + getBbHeight() * 0.5, getZ(), 2,
                    getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.0);
        }
        return DashResult.CONTINUE;
    }

    protected void stopDash() {
        dashDir = null;
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x * 0.2, v.y, v.z * 0.2);
    }

    /** The eight neighbour block offsets (king step / queen directions). */
    protected static final int[][] EIGHT_DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    protected boolean isSafeGround(ServerLevel level, BlockPos feet) {
        BlockState below = level.getBlockState(feet.below());
        return WorldHelper.isStandable(level, getType(), feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5)
                && below.getFluidState().isEmpty();
    }

    // ---------------------------------------------------------------- damage, sounds, persistence

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL)) return true;
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive()) {
            level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + getBbHeight() * 0.6, getZ(), 6,
                    getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.08);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + getBbHeight() * 0.5, getZ(), 40,
                    getBbWidth() * 0.5, getBbHeight() * 0.4, getBbWidth() * 0.5, 0.12);
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.PIECE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.PIECE_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.PIECE_STEP, 0.35F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !eventEntity && !isPrisoner() && super.removeWhenFarAway(distSqr);
    }

    @Override
    public boolean requiresCustomPersistence() {
        return eventEntity || super.requiresCustomPersistence();
    }

    @Override
    public boolean shouldBeSaved() {
        return !eventEntity && super.shouldBeSaved();
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }
}
