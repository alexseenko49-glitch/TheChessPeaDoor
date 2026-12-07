package com.thechesspeadoor.entity.creature;

import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.TrianLife;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v7 Trian creature (ARCHITECTURE.md §43): Тригон — a floating, slowly spinning glowing green triangle
 * (like the Trian sky emblem) with three tiny triangles orbiting its corners and a single eye. Exists only during
 * Trian; flees players, gathers around lit trian altars, dissolves into green motes when Trian ends. Drops
 * {@code trian_shard}. Flies by steering its velocity (no gravity, no navigation).
 * RENDER CONTRACT: fully emissive, spin = tickCount; {@link #getFade(float)} 0..1 (appear / dissolve).
 */
public class TrigonEntity extends PathfinderMob {
    public static final int DISSOLVE_TICKS = 20;
    private static final EntityDataAccessor<Integer> DATA_DISSOLVE =
            SynchedEntityData.defineId(TrigonEntity.class, EntityDataSerializers.INT);

    @Nullable
    private BlockPos altar;
    @Nullable
    private Vec3 wanderTarget;
    private int retargetTicks;

    public TrigonEntity(EntityType<? extends TrigonEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DISSOLVE, 0);
    }

    /** 0 = invisible, 1 = fully materialised. */
    public float getFade(float partial) {
        float appear = Math.min(1.0F, (tickCount + partial) / 20.0F);
        int d = this.entityData.get(DATA_DISSOLVE);
        float dissolve = d <= 0 ? 0.0F : Math.min(1.0F, (d + partial) / DISSOLVE_TICKS);
        return Math.max(0.0F, Math.min(appear, 1.0F - dissolve));
    }

    public boolean isDissolving() {
        return this.entityData.get(DATA_DISSOLVE) > 0;
    }

    /** Called by a lit trian altar nearby: hover around it. */
    public void setAltar(BlockPos pos) {
        this.altar = pos.immutable();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        int d = this.entityData.get(DATA_DISSOLVE);
        if (d > 0) {
            this.entityData.set(DATA_DISSOLVE, d + 1);
            setDeltaMovement(getDeltaMovement().scale(0.8).add(0, 0.01, 0));
            if (d + 1 >= DISSOLVE_TICKS) {
                TrianLife.dissolveEffect(level, this);
                discard();
            }
            return;
        }
        if (tickCount % 20 == 0 && TrianLife.shouldDissolve(this)) {
            this.entityData.set(DATA_DISSOLVE, 1);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.TRIGON_DISSOLVE, SoundSource.AMBIENT, 0.6F, 1.0F + random.nextFloat() * 0.3F);
            return;
        }
        Vec3 goal = null;
        double speed = 0.035;
        Player threat = level.getNearestPlayer(this, 7.0);
        if (threat != null && !threat.isCreative() && !threat.isSpectator()) {
            Vec3 away = position().subtract(threat.position());
            away = new Vec3(away.x, 0.4, away.z);
            if (away.lengthSqr() < 1.0E-4) away = new Vec3(1, 0.4, 0);
            goal = position().add(away.normalize().scale(6.0));
            speed = 0.07;
        } else if (altar != null && altar.distToCenterSqr(position()) < 48 * 48) {
            double a = (tickCount + getId() * 37) * 0.03;
            double r = 2.5 + (getId() % 3);
            goal = new Vec3(altar.getX() + 0.5 + Math.cos(a) * r, altar.getY() + 2.5 + Math.sin(a * 0.7) * 0.6, altar.getZ() + 0.5 + Math.sin(a) * r);
        } else {
            if (wanderTarget == null || --retargetTicks <= 0 || wanderTarget.distanceToSqr(position()) < 1.5) {
                retargetTicks = 80 + random.nextInt(80);
                double tx = getX() + random.nextGaussian() * 6.0, tz = getZ() + random.nextGaussian() * 6.0;
                BlockPos tp = BlockPos.containing(tx, getY(), tz);
                int ground = level.isLoaded(tp) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tp.getX(), tp.getZ()) : (int) getY();
                wanderTarget = new Vec3(tx, ground + 1.5 + random.nextDouble() * 4.0, tz);
            }
            goal = wanderTarget;
        }
        Vec3 dir = goal.subtract(position());
        if (dir.lengthSqr() > 1.0E-4) {
            Vec3 v = getDeltaMovement().scale(0.9).add(dir.normalize().scale(speed));
            if (v.lengthSqr() > 0.09) v = v.normalize().scale(0.3);
            setDeltaMovement(v);
            setYRot(getYRot() + 3.0F);
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.TRIGON_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.TRIGON_AMBIENT; }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.TRIGON_DISSOLVE; }

    @Override
    protected float getSoundVolume() { return 0.5F; }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return true;
    }
}
