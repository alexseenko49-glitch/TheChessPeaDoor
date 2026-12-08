package com.thechesspeadoor.entity.hostile;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v7 hostile (ARCHITECTURE.md §42): Чёрный часовой — guard of Black Castles and outposts: a hulking black
 * armoured knight-rook hybrid with a tower shield and a flail; blocks frontal arrows with the shield,
 * shield-bash (DASH) knocks the player back.
 * RENDER CONTRACT: {@link #getAction()}/{@link #getActionTicks()} (IDLE, WALK, WINDUP raise flail, DASH shield
 * bash, STUNNED), {@link #isShielding()} (shield raised in front).
 */
public class BlackSentinelEntity extends Monster {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(BlackSentinelEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SHIELD =
            SynchedEntityData.defineId(BlackSentinelEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int WINDUP_TICKS = 14;
    private static final int DASH_TICKS = 8;
    private int actionStart;
    private int bashCooldown = 40;
    private int stateTicks;
    private boolean bashHit;

    public BlackSentinelEntity(EntityType<? extends BlackSentinelEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60.0).add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ARMOR, 10.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
        builder.define(DATA_SHIELD, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) actionStart = tickCount;
    }

    public PieceAction getAction() { return PieceAction.byId(this.entityData.get(DATA_ACTION)); }

    public void setAction(PieceAction a) {
        if (getAction() != a) { this.entityData.set(DATA_ACTION, (byte) a.ordinal()); actionStart = tickCount; }
    }

    public int getActionTicks() { return Math.max(0, tickCount - actionStart); }

    public boolean isShielding() { return this.entityData.get(DATA_SHIELD); }

    public void setShielding(boolean b) { if (isShielding() != b) this.entityData.set(DATA_SHIELD, b); }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() { return stateTicks == 0 && super.canUse(); }

            @Override
            public boolean canContinueToUse() { return stateTicks == 0 && super.canContinueToUse(); }
        });
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (bashCooldown > 0) bashCooldown--;
        LivingEntity target = getTarget();
        PieceAction action = getAction();
        if (action == PieceAction.WINDUP) {
            getNavigation().stop();
            if (target != null) getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (++stateTicks >= WINDUP_TICKS) {
                if (target == null || !target.isAlive()) { resetState(); return; }
                Vec3 d = target.position().subtract(position());
                Vec3 flat = new Vec3(d.x, 0, d.z).normalize();
                setDeltaMovement(flat.x * 0.75, 0.05, flat.z * 0.75);
                hurtMarked = true;
                setAction(PieceAction.DASH);
                stateTicks = 1;
                bashHit = false;
                level.playSound(null, getX(), getY(), getZ(), ModSounds.BLACK_SENTINEL_BASH, SoundSource.HOSTILE, 1.0F, 1.0F);
            }
            setShielding(true);
            return;
        }
        if (action == PieceAction.DASH) {
            stateTicks++;
            if (!bashHit && target != null && getBoundingBox().inflate(0.6).intersects(target.getBoundingBox())) {
                bashHit = true;
                if (doHurtTarget(level, target)) {
                    Vec3 push = target.position().subtract(position());
                    Vec3 flat = new Vec3(push.x, 0, push.z);
                    if (flat.lengthSqr() < 1.0E-4) flat = getLookAngle();
                    flat = flat.normalize();
                    target.push(flat.x * 1.6, 0.45, flat.z * 1.6);
                    target.hurtMarked = true;
                }
            }
            if (stateTicks >= DASH_TICKS || bashHit && stateTicks >= 3) {
                resetState();
                bashCooldown = 70 + random.nextInt(40);
            }
            setShielding(true);
            return;
        }
        if (action == PieceAction.STUNNED) {
            getNavigation().stop();
            if (++stateTicks >= 30) resetState();
            setShielding(false);
            return;
        }
        // Not in a special state: raise the shield while a target is at range (blocks frontal projectiles).
        boolean hasTarget = target != null && target.isAlive();
        double dist = hasTarget ? distanceTo(target) : 99;
        setShielding(hasTarget && dist > 3.0);
        if (hasTarget && bashCooldown == 0 && onGround() && dist > 2.0 && dist < 6.0 && hasLineOfSight(target)) {
            setAction(PieceAction.WINDUP);
            stateTicks = 1;
            return;
        }
        Vec3 v = getDeltaMovement();
        setAction(v.x * v.x + v.z * v.z > 0.0004 ? PieceAction.WALK : PieceAction.IDLE);
    }

    private void resetState() {
        stateTicks = 0;
        setAction(PieceAction.IDLE);
    }

    /** True if the damage comes from in front (within ~100° of where the sentinel faces). */
    private boolean isFrontal(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null) return false;
        Vec3 to = from.subtract(position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        if (flat.lengthSqr() < 1.0E-4) return false;
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        return flat.normalize().dot(look) > 0.35;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_PROJECTILE) && getAction() != PieceAction.STUNNED && isFrontal(source)) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1.0F,
                    0.8F + random.nextFloat() * 0.2F);
            setShielding(true);
            Entity direct = source.getDirectEntity();
            if (direct != null && !(direct instanceof LivingEntity)) direct.setDeltaMovement(direct.getDeltaMovement().scale(-0.2));
            return false;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        // A heavy blow from behind while winding up staggers it.
        if (hurt && getAction() == PieceAction.WINDUP && !isFrontal(source)) {
            setAction(PieceAction.STUNNED);
            stateTicks = 1;
        }
        return hurt;
    }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.BLACK_SENTINEL_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.BLACK_SENTINEL_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.BLACK_SENTINEL_DEATH; }
}
