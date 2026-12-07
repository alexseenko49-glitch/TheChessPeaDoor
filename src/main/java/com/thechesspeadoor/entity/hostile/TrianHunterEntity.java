package com.thechesspeadoor.entity.hostile;

import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.TrianLife;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v7 Trian hostile (ARCHITECTURE.md §43): Трианский охотник — a gaunt four-legged stalker with a green
 * triangular mask for a face (three glowing triangle eyes), spawns ONLY during Trian, near-invisible while standing
 * still (cloaked), pounces from up to 6 blocks. Burns away to green ash when Trian ends (in the realm).
 * RENDER CONTRACT: {@link #isCloaked()} (render almost transparent shimmer), {@link #isPouncing()},
 * emissive mask.
 */
public class TrianHunterEntity extends Monster {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> DATA_FLAGS =
            net.minecraft.network.syncher.SynchedEntityData.defineId(TrianHunterEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BYTE);
    public static final double POUNCE_RANGE = 6.0;
    private int pounceCooldown = 40;
    private int pounceTicks;
    private int stillTicks;
    private int dissolveTicks;

    public TrianHunterEntity(EntityType<? extends TrianHunterEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FLAGS, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public boolean isCloaked() { return (this.entityData.get(DATA_FLAGS) & 1) != 0; }

    public boolean isPouncing() { return (this.entityData.get(DATA_FLAGS) & 2) != 0; }

    public void setFlags(boolean cloaked, boolean pouncing) {
        this.entityData.set(DATA_FLAGS, (byte) ((cloaked ? 1 : 0) | (pouncing ? 2 : 0)));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (dissolveTicks > 0) {
            getNavigation().stop();
            if (++dissolveTicks >= 30) {
                TrianLife.dissolveEffect(level, this);
                discard();
            }
            return;
        }
        if (tickCount % 20 == 0 && TrianLife.shouldDissolve(this)) {
            dissolveTicks = 1;
            setFlags(true, false);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.TRIGON_DISSOLVE, SoundSource.HOSTILE, 0.8F, 0.7F);
            return;
        }
        if (pounceCooldown > 0) pounceCooldown--;
        LivingEntity target = getTarget();
        boolean pouncing = false;
        if (pounceTicks > 0) {
            pounceTicks++;
            pouncing = true;
            if (target != null && pounceTicks > 2 && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
                doHurtTarget(level, target);
                pounceTicks = 0;
            } else if ((onGround() && pounceTicks > 4) || pounceTicks > 30) {
                pounceTicks = 0;
            }
        } else if (target != null && target.isAlive() && pounceCooldown == 0 && onGround()) {
            double dist = distanceTo(target);
            if (dist > 2.5 && dist <= POUNCE_RANGE && hasLineOfSight(target)) {
                Vec3 d = target.position().subtract(position());
                Vec3 flat = new Vec3(d.x, 0, d.z).normalize();
                setDeltaMovement(flat.x * 0.9, 0.42, flat.z * 0.9);
                hurtMarked = true;
                pounceTicks = 1;
                pounceCooldown = 60;
                pouncing = true;
                level.playSound(null, getX(), getY(), getZ(), ModSounds.TRIAN_HUNTER_POUNCE, SoundSource.HOSTILE, 1.0F, 1.0F);
            }
        }
        Vec3 v = getDeltaMovement();
        boolean still = v.x * v.x + v.z * v.z < 0.0004 && !pouncing;
        stillTicks = still ? stillTicks + 1 : 0;
        setFlags(stillTicks > 10, pouncing);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) stillTicks = 0;
        return hurt;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return distance > 6.0 && super.causeFallDamage(distance - 3.0, multiplier, source);
    }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.TRIAN_HUNTER_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.TRIAN_HUNTER_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.TRIAN_HUNTER_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}
}
