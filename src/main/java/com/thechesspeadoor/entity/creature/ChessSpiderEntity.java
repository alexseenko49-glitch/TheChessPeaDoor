package com.thechesspeadoor.entity.creature;

import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * v3 Chess Spider: a rook body on bishop legs, 1 x 0.5 blocks (ARCHITECTURE.md §23).
 * RENDER CONTRACT: {@link #getClingFace()} = the block face it walks on (DOWN = floor, UP = ceiling,
 * horizontal = wall; renderer rotates the model so its feet touch that face), {@link #isScared()},
 * {@link #isDropping()} (falling onto the player).
 *
 * <p>Behaviour (server):
 * <ul>
 *   <li><b>Blind, hears vibrations</b>: a player within {@link #HEARING} blocks is noticed when walking, sprinting,
 *       jumping or breaking blocks ({@link #hearBlockBreak}); sneaking players are silent. It hunts the last heard
 *       position and forgets a silent player after ~6 s.</li>
 *   <li><b>Walls and ceilings</b>: climbs walls like a spider ({@link #getClingFace()} = the wall's direction), and at
 *       the top of a wall under a roof it switches to the ceiling (no gravity, {@code UP}) and crawls along it.</li>
 *   <li><b>Drop attack</b>: on the ceiling right above a heard player it lets go ({@link #isDropping()}) and lands on
 *       them (6 damage, {@code spider.drop}).</li>
 *   <li><b>Fears the Chess Cannon light</b>: a cannon fired within 16 blocks or a shot passing near makes it flee for
 *       5 s ({@link #isScared()}).</li>
 * </ul>
 */
public class ChessSpiderEntity extends Monster {
    private static final EntityDataAccessor<Byte> DATA_FACE =
            SynchedEntityData.defineId(ChessSpiderEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SCARED =
            SynchedEntityData.defineId(ChessSpiderEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DROPPING =
            SynchedEntityData.defineId(ChessSpiderEntity.class, EntityDataSerializers.BOOLEAN);

    public static final double HEARING = 16.0;
    public static final int FORGET_TICKS = 120;
    public static final int SCARE_TICKS = 100;
    public static final float DROP_DAMAGE = 6.0F;

    private final Map<UUID, Vec3> lastPositions = new HashMap<>();
    @Nullable
    private Vec3 heardAt;
    private int sinceHeard = 9999;
    private int scaredTicks;
    @Nullable
    private Vec3 scaredFrom;
    private boolean onCeiling;
    private int attackCooldown;

    public ChessSpiderEntity(EntityType<? extends ChessSpiderEntity> type, Level level) {
        super(type, level);
        this.xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FACE, (byte) Direction.DOWN.get3DDataValue());
        builder.define(DATA_SCARED, false);
        builder.define(DATA_DROPPING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(8, new RandomStrollGoal(this, 0.6));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    public Direction getClingFace() { return Direction.from3DDataValue(this.entityData.get(DATA_FACE)); }
    public void setClingFace(Direction d) {
        if (getClingFace() != d) this.entityData.set(DATA_FACE, (byte) d.get3DDataValue());
    }
    public boolean isScared() { return this.entityData.get(DATA_SCARED); }
    public void setScared(boolean v) { this.entityData.set(DATA_SCARED, v); }
    public boolean isDropping() { return this.entityData.get(DATA_DROPPING); }
    public void setDropping(boolean v) { this.entityData.set(DATA_DROPPING, v); }

    /** Chess Cannon light seen at {@code from}: flee for {@link #SCARE_TICKS}. */
    public void scare(Vec3 from) {
        scaredTicks = SCARE_TICKS;
        scaredFrom = from;
        setScared(true);
        if (onCeiling) leaveCeiling();
        if (level() instanceof ServerLevel sl && random.nextInt(2) == 0) {
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.SPIDER_HISS, SoundSource.HOSTILE, 1.0F, 1.4F);
        }
    }

    /** A block was broken at {@code pos} by {@code player}: every spider within hearing range notices. */
    public static void hearBlockBreak(ServerLevel level, BlockPos pos, Player player) {
        if (player.isSpectator()) return;
        Vec3 at = Vec3.atCenterOf(pos);
        for (ChessSpiderEntity s : level.getEntitiesOfClass(ChessSpiderEntity.class, new AABB(pos).inflate(HEARING),
                sp -> sp.isAlive() && sp.distanceToSqr(at) <= HEARING * HEARING)) {
            s.hear(player, at);
        }
    }

    private void hear(Player player, Vec3 at) {
        if (player.isCreative()) return;
        heardAt = at;
        sinceHeard = 0;
        setTarget(player);
    }

    // ------------------------------------------------------------------ movement: walls and ceilings

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new net.minecraft.world.entity.ai.navigation.WallClimberNavigation(this, level);
    }

    /** Climbing walls like a spider. */
    @Override
    public boolean onClimbable() {
        return !onCeiling && horizontalCollision && !isDropping();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) updateClingFace();
    }

    private void updateClingFace() {
        if (isDropping()) {
            setClingFace(Direction.DOWN);
            return;
        }
        if (onCeiling) {
            setClingFace(Direction.UP);
        } else if (horizontalCollision && !onGround()) {
            setClingFace(wallDirection());
        } else if (horizontalCollision && getDeltaMovement().y > 0.01) {
            setClingFace(wallDirection());
        } else {
            setClingFace(Direction.DOWN);
        }
    }

    /** The horizontal direction of the wall it is touching (towards the wall). */
    private Direction wallDirection() {
        BlockPos p = blockPosition();
        Direction best = getDirection();
        double bestD = Double.MAX_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos w = p.relative(d);
            if (level().getBlockState(w).getCollisionShape(level(), w).isEmpty()) continue;
            double edge = switch (d) {
                case EAST -> (p.getX() + 1) - getBoundingBox().maxX;
                case WEST -> getBoundingBox().minX - p.getX();
                case SOUTH -> (p.getZ() + 1) - getBoundingBox().maxZ;
                default -> getBoundingBox().minZ - p.getZ();
            };
            if (edge < bestD) {
                bestD = edge;
                best = d;
            }
        }
        return best;
    }

    private boolean ceilingAbove() {
        AABB box = getBoundingBox();
        BlockPos above = BlockPos.containing(getX(), box.maxY + 0.2, getZ());
        BlockState s = level().getBlockState(above);
        return !s.getCollisionShape(level(), above).isEmpty();
    }

    private void enterCeiling() {
        onCeiling = true;
        setNoGravity(true);
        setClingFace(Direction.UP);
    }

    private void leaveCeiling() {
        onCeiling = false;
        setNoGravity(false);
    }

    // ------------------------------------------------------------------ AI

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (attackCooldown > 0) attackCooldown--;
        sinceHeard++;
        if (tickCount % 5 == 0) listen(level);
        if (scaredTicks > 0) {
            fleeLight();
            return;
        }
        if (isScared()) setScared(false);
        if (isDropping()) {
            tickDrop(level);
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || sinceHeard > FORGET_TICKS && distanceTo(target) > 3.0
                || target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            setTarget(null);
            target = null;
        }
        Vec3 goal = target != null && sinceHeard < 20 ? target.position() : heardAt;
        if (onCeiling) {
            tickCeiling(level, target, goal);
            return;
        }
        if (goal != null && sinceHeard < FORGET_TICKS) {
            if (tickCount % 10 == 0) getNavigation().moveTo(goal.x, goal.y, goal.z, 1.15);
            if (goal.distanceToSqr(position()) < 1.5 && target == null) heardAt = null;
        }
        // climbed a wall up to a roof: continue on the ceiling
        if (horizontalCollision && ceilingAbove() && !onGround() && goal != null) {
            enterCeiling();
        }
        if (target != null) meleeIfClose(level, target);
    }

    private void meleeIfClose(ServerLevel level, LivingEntity target) {
        if (attackCooldown > 0) return;
        if (getBoundingBox().inflate(0.5, 0.3, 0.5).intersects(target.getBoundingBox())) {
            swing(InteractionHand.MAIN_HAND);
            doHurtTarget(level, target);
            attackCooldown = 20;
        }
    }

    private void tickCeiling(ServerLevel level, @Nullable LivingEntity target, @Nullable Vec3 goal) {
        if (!ceilingAbove()) {
            leaveCeiling();
            return;
        }
        getNavigation().stop();
        Vec3 v = Vec3.ZERO;
        if (goal != null) {
            Vec3 d = new Vec3(goal.x - getX(), 0.0, goal.z - getZ());
            double len = d.length();
            if (len > 0.3) v = d.scale(Math.min(0.22, len) / len);
            if (len > 0.01) {
                float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
                setYRot(yaw);
                setYBodyRot(yaw);
            }
        }
        // a little upward pull keeps it pressed against the ceiling
        setDeltaMovement(v.x, 0.04, v.z);
        if (target != null && sinceHeard < 40) {
            double dx = target.getX() - getX(), dz = target.getZ() - getZ();
            double below = getY() - target.getEyeY();
            if (dx * dx + dz * dz < 2.25 && below > 0.5 && below < 14.0 && hasLineOfSight(target)) {
                startDrop(level);
            }
        }
        if (tickCount % 12 == 0) playSound(ModSounds.SPIDER_SKITTER, 0.4F, 1.1F + random.nextFloat() * 0.2F);
    }

    private void startDrop(ServerLevel level) {
        leaveCeiling();
        setDropping(true);
        setClingFace(Direction.DOWN);
        setDeltaMovement(0.0, -0.6, 0.0);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.SPIDER_DROP, SoundSource.HOSTILE, 1.2F, 1.0F);
    }

    private void tickDrop(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target != null && getBoundingBox().inflate(0.3).intersects(target.getBoundingBox())) {
            target.hurtServer(level, damageSources().mobAttack(this), DROP_DAMAGE);
            level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY(), getZ(), 10, 0.3, 0.2, 0.3, 0.08);
            setDropping(false);
            attackCooldown = 20;
            return;
        }
        if (onGround() || isInWater()) {
            setDropping(false);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.SPIDER_SKITTER, SoundSource.HOSTILE, 1.0F, 0.8F);
        }
    }

    private void fleeLight() {
        scaredTicks--;
        if (scaredTicks == 0) setScared(false);
        if (onCeiling) leaveCeiling();
        if (scaredFrom == null) return;
        Vec3 away = position().subtract(scaredFrom);
        away = new Vec3(away.x, 0, away.z);
        if (away.lengthSqr() < 1.0E-3) away = new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5);
        Vec3 dest = position().add(away.normalize().scale(8.0));
        if (tickCount % 10 == 0) getNavigation().moveTo(dest.x, dest.y, dest.z, 1.5);
    }

    /** Hearing: players moving (not sneaking), sprinting or jumping within {@link #HEARING} blocks. */
    private void listen(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative() || p.distanceToSqr(this) > HEARING * HEARING) {
                lastPositions.remove(p.getUUID());
                continue;
            }
            Vec3 now = p.position();
            Vec3 before = lastPositions.put(p.getUUID(), now);
            if (before == null) continue;
            Vec3 moved = now.subtract(before);
            double horiz = Math.sqrt(moved.x * moved.x + moved.z * moved.z);
            boolean jumping = moved.y > 0.25 && !p.onGround();
            boolean walking = horiz > 0.3 && p.onGround();
            boolean loud = p.isSprinting() || jumping;
            // sneaking is silent (even sneak-jumps barely make a sound)
            if (loud && !p.isShiftKeyDown() || walking && !p.isShiftKeyDown()) hear(p, now);
        }
    }

    // ------------------------------------------------------------------ damage, sounds

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || super.isInvulnerableTo(level, source);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.SPIDER_SKITTER, 0.3F, 1.0F + random.nextFloat() * 0.3F);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.SPIDER_HISS;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SPIDER_HISS;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.PIECE_BREAK;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 0.25, getZ(), 25, 0.4, 0.2, 0.4, 0.1);
        }
    }

    /** Spawn rule: monster rules, in caves (below sea level) - or anywhere dark for spawners/eggs. */
    public static boolean checkSpiderSpawnRules(EntityType<ChessSpiderEntity> type, net.minecraft.world.level.ServerLevelAccessor level,
                                                net.minecraft.world.entity.EntitySpawnReason reason, BlockPos pos,
                                                net.minecraft.util.RandomSource random) {
        if (reason == net.minecraft.world.entity.EntitySpawnReason.NATURAL && pos.getY() > level.getSeaLevel() - 8
                && !com.thechesspeadoor.world.ChessRealm.isRealm(level.getLevel())) return false; // v4: anywhere in the realm
        return checkMonsterSpawnRules(type, level, reason, pos, random);
    }
}
