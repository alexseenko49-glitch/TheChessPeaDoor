package com.thechesspeadoor.entity.hostile;

import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v7 hostile (ARCHITECTURE.md §42): Клетчатый призрак — the ghost of a captured piece haunting the Fallen
 * Crypts: a translucent hooded shroud with a checkered hem, no legs, hollow glowing eyes, floats and phases through
 * one-block walls, its touch inflicts Weakness.
 * RENDER CONTRACT: translucent body + emissive eyes; {@link #isCharging()} (arms forward, eyes brighter),
 * bobbing = tickCount.
 */
public class CheckerWraithEntity extends Monster {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_CHARGING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(CheckerWraithEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final double CHARGE_RANGE = 12.0;
    private int chargeTicks;
    private int chargeCooldown = 40;
    private int touchCooldown;
    @Nullable
    private Vec3 wanderTarget;
    /** Keep phasing until fully out of the wall we passed into. */
    private boolean phasing;

    public CheckerWraithEntity(EntityType<? extends CheckerWraithEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FLYING_SPEED, 0.4).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGING, false);
    }

    public boolean isCharging() { return this.entityData.get(DATA_CHARGING); }

    public void setCharging(boolean b) { if (isCharging() != b) this.entityData.set(DATA_CHARGING, b); }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        // Vex-style phasing: collisions are skipped only while charging (through thin walls) or still inside one.
        this.noPhysics = isCharging() || phasing;
        super.tick();
        this.noPhysics = false;
        setNoGravity(true);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (chargeCooldown > 0) chargeCooldown--;
        if (touchCooldown > 0) touchCooldown--;
        phasing = (isCharging() || phasing) && insideSolid(level);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.level() != level)) { setTarget(null); target = null; }

        if (isCharging()) {
            chargeTicks++;
            if (target == null || chargeTicks > 40) { stopCharge(); }
            else {
                steer(target.getEyePosition().add(0, -0.4, 0), 0.5, 0.12);
                tryTouch(level, target);
            }
            return;
        }
        if (target != null) {
            double dist = distanceTo(target);
            if (chargeCooldown == 0 && dist < CHARGE_RANGE && dist > 1.5 && solidBlocksBetween(level, target) <= 1) {
                setCharging(true);
                chargeTicks = 0;
                level.playSound(null, getX(), getY(), getZ(), ModSounds.CHECKER_WRAITH_CHARGE, SoundSource.HOSTILE, 1.0F, 1.0F);
                return;
            }
            // Drift around the target at a distance, bobbing.
            double ang = (tickCount * 0.03) + getId();
            Vec3 hover = target.position().add(Math.cos(ang) * 4.0, 1.5 + Math.sin(tickCount * 0.1) * 0.5, Math.sin(ang) * 4.0);
            steer(hover, 0.25, 0.05);
            tryTouch(level, target);
            getLookControl().setLookAt(target, 30.0F, 30.0F);
            return;
        }
        // Idle: slow wander around where it is.
        if (wanderTarget == null || tickCount % 100 == 0 || position().distanceToSqr(wanderTarget) < 1.0) {
            BlockPos p = blockPosition().offset(random.nextInt(11) - 5, random.nextInt(5) - 2, random.nextInt(11) - 5);
            wanderTarget = level.getBlockState(p).isAir() ? Vec3.atCenterOf(p) : null;
        }
        if (wanderTarget != null) steer(wanderTarget, 0.12, 0.03);
        else setDeltaMovement(getDeltaMovement().scale(0.8));
    }

    private void steer(Vec3 to, double maxSpeed, double accel) {
        Vec3 d = to.subtract(position());
        double len = d.length();
        if (len < 1.0E-3) return;
        Vec3 v = getDeltaMovement().add(d.scale(accel / len));
        if (v.length() > maxSpeed) v = v.normalize().scale(maxSpeed);
        if (horizontalCollision && !isCharging()) v = v.add(0, 0.08, 0);
        setDeltaMovement(v);
        float yaw = (float) (-Math.toDegrees(Math.atan2(v.x, v.z)));
        setYRot(yaw);
        yBodyRot = yaw;
    }

    private void tryTouch(ServerLevel level, LivingEntity target) {
        if (touchCooldown > 0 || !getBoundingBox().inflate(0.3).intersects(target.getBoundingBox())) return;
        touchCooldown = 20;
        doHurtTarget(level, target);
        if (isCharging()) {
            stopCharge();
            setDeltaMovement(getDeltaMovement().scale(-0.5));
        }
    }

    private void stopCharge() {
        setCharging(false);
        chargeCooldown = 50 + random.nextInt(40);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
        }
        return hit;
    }

    private boolean insideSolid(ServerLevel level) {
        return !level.noCollision(this, getBoundingBox().deflate(0.05));
    }

    /** Distinct collidable blocks crossed by the straight line to the target's eye (thin walls = 1). */
    private int solidBlocksBetween(ServerLevel level, LivingEntity target) {
        Vec3 from = getEyePosition();
        Vec3 to = target.getEyePosition();
        double len = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(len * 4));
        int count = 0;
        BlockPos last = null;
        boolean inRun = false;
        int runs = 0;
        for (int i = 1; i < steps; i++) {
            Vec3 p = from.lerp(to, (double) i / steps);
            BlockPos bp = BlockPos.containing(p);
            if (bp.equals(last)) continue;
            last = bp;
            BlockState s = level.getBlockState(bp);
            boolean solid = !s.getCollisionShape(level, bp).isEmpty();
            // Hard blocks (unbreakable, e.g. bedrock / reinforced) cannot be phased.
            if (solid && s.getDestroySpeed(level, bp) < 0) return 99;
            if (solid) { count++; if (!inRun) runs++; }
            inRun = solid;
        }
        // A wall thicker than one block shows up as more than one solid cell in a single run.
        return runs > 1 ? 99 : count;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALL)) return false;
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) { return false; }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean isSensitiveToWater() { return false; }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.CHECKER_WRAITH_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.CHECKER_WRAITH_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.CHECKER_WRAITH_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}
}
