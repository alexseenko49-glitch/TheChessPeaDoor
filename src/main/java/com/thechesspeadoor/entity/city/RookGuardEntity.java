package com.thechesspeadoor.entity.city;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModSounds;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v7 gate guard of the Chess City (ARCHITECTURE.md §45): a big armoured WHITE rook with a halberd, two of them
 * stand at the city gate. Attacks hostile mobs; attacks a player only after that player hurt it or a citizen
 * (stays angry at that player for {@link #ANGER_TICKS}). Always returns to its post.
 * RENDER CONTRACT: {@link #getAction()}/{@link #getActionTicks()}
 * (IDLE at post, WALK, DASH = halberd swing), {@link #isAggressive()}.
 */
public class RookGuardEntity extends PathfinderMob {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(RookGuardEntity.class, EntityDataSerializers.BYTE);
    public static final int ANGER_TICKS = 6000;
    /** Max distance from the post a guard will chase. */
    public static final double LEASH = 32.0;
    private int actionStart;
    private int swingTicks;

    @Nullable
    private BlockPos post;
    @Nullable
    private UUID angryAt;
    private long angryUntil;

    public RookGuardEntity(EntityType<? extends RookGuardEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 120.0).add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ARMOR, 14.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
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

    public void setPost(net.minecraft.core.BlockPos pos) { this.post = pos == null ? null : pos.immutable(); }

    @Nullable
    public BlockPos getPost() { return post; }

    // ------------------------------------------------------------------ anger

    /** Called when {@code attacker} hurt this guard or a citizen: hostile mobs are fought, players only after this. */
    public void provoke(LivingEntity attacker) {
        if (attacker == this || attacker instanceof RookGuardEntity || attacker instanceof ChessCitizenEntity) return;
        if (attacker instanceof Player p) {
            if (p.isCreative() || p.isSpectator()) return;
            angryAt = p.getUUID();
            angryUntil = level().getGameTime() + ANGER_TICKS;
        }
        if (getTarget() == null || !getTarget().isAlive()) setTarget(attacker);
    }

    public boolean isAngryAt(LivingEntity e) {
        return e instanceof Player && angryAt != null && angryAt.equals(e.getUUID()) && level().getGameTime() < angryUntil;
    }

    private boolean nearPost(Entity e) {
        return post == null || post.distToCenterSqr(e.position()) < LEASH * LEASH;
    }

    // ------------------------------------------------------------------ AI

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.addGoal(4, new ReturnToPostGoal());
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, RookGuardEntity.class, ChessCitizenEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                (e, level) -> isAngryAt(e) && nearPost(e)));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false,
                (e, level) -> e instanceof Enemy && !(e instanceof RookGuardEntity) && nearPost(e)));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = getTarget();
        if (target != null) {
            boolean drop = !target.isAlive() || target.level() != level || !nearPost(target) && !nearPost(this)
                    || target instanceof Player p && (p.isCreative() || p.isSpectator())
                    || target instanceof Player && !isAngryAt(target) && getLastHurtByMob() != target;
            if (post != null && post.distToCenterSqr(position()) > (LEASH + 8) * (LEASH + 8)) drop = true;
            if (drop) setTarget(null);
        }
        if (angryAt != null && level.getGameTime() >= angryUntil) angryAt = null;
        if (swingTicks > 0) {
            if (--swingTicks == 0) setAction(PieceAction.IDLE);
            return;
        }
        Vec3 v = getDeltaMovement();
        setAction(v.x * v.x + v.z * v.z > 0.0004 ? PieceAction.WALK : PieceAction.IDLE);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        setAction(PieceAction.DASH);
        swingTicks = 12;
        level.playSound(null, getX(), getY(), getZ(), ModSounds.ROOK_GUARD_SWING, SoundSource.NEUTRAL, 1.0F, 0.9F + random.nextFloat() * 0.2F);
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            Vec3 d = living.position().subtract(position());
            Vec3 flat = new Vec3(d.x, 0, d.z);
            if (flat.lengthSqr() > 1.0E-4) {
                flat = flat.normalize();
                living.push(flat.x * 0.6, 0.25, flat.z * 0.6);
                living.hurtMarked = true;
            }
        }
        return hit;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity attacker) {
            ChessCitizenEntity.alertGuards(level, this, attacker);
        }
        return hurt;
    }

    @Override
    public boolean removeWhenFarAway(double d) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.storeNullable("Post", BlockPos.CODEC, post);
        out.storeNullable("AngryAt", UUIDUtil.CODEC, angryAt);
        out.putLong("AngryUntil", angryUntil);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        post = in.read("Post", BlockPos.CODEC).orElse(null);
        angryAt = in.read("AngryAt", UUIDUtil.CODEC).orElse(null);
        angryUntil = in.getLongOr("AngryUntil", 0L);
    }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.ROOK_GUARD_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP, 0.6F, 0.8F);
    }

    @Override
    public int getAmbientSoundInterval() { return 400; }

    /** Walk back to the post when idle; face out of the gate once there. */
    private class ReturnToPostGoal extends Goal {
        private int recalc;

        ReturnToPostGoal() { setFlags(EnumSet.of(Goal.Flag.MOVE)); }

        @Override
        public boolean canUse() {
            return post != null && getTarget() == null && post.distToCenterSqr(position()) > 2.25;
        }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void start() { recalc = 0; }

        @Override
        public void tick() {
            if (post == null) return;
            if (--recalc <= 0) {
                recalc = 20;
                if (post.distToCenterSqr(position()) > 96 * 96) {
                    if (level().isLoaded(post)) snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, getYRot(), getXRot());
                } else {
                    getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.9);
                }
            }
        }

        @Override
        public void stop() { getNavigation().stop(); }
    }
}
