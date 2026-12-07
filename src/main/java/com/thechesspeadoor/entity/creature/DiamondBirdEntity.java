package com.thechesspeadoor.entity.creature;

import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v3 Diamond Bird: flying monster that snatches the player and carries them off (ARCHITECTURE.md section 22).
 * RENDER CONTRACT: {@link #isCarrying()} (talons closed around a player), {@link #isDiving()}.
 * Wing flap is animated from tickCount on the client.
 *
 * <p>Behaviour (server, velocity steered every tick, no gravity):
 * CIRCLE high above the target (~16 blocks, radius 12) for 5-10 s &rarr; DIVE (screech, 0.9 b/t) at a player under the
 * open sky &rarr; on contact the player becomes its passenger ({@link #isCarrying()}; sneaking cannot dismount, see
 * {@code PlayerMixin}) &rarr; CARRY in a random direction, climbing, for 6-10 s &rarr; drops the player from height &rarr;
 * RETREAT and circle again. A Chess Cannon shot ({@link #onCannonHit}) frees the player at once and stuns it.
 */
public class DiamondBirdEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
            SynchedEntityData.defineId(DiamondBirdEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DIVING =
            SynchedEntityData.defineId(DiamondBirdEntity.class, EntityDataSerializers.BOOLEAN);

    private enum State { CIRCLE, DIVE, CARRY, RETREAT, STUNNED }

    public static final double CIRCLE_HEIGHT = 16.0;
    public static final double CIRCLE_RADIUS = 12.0;
    public static final double DIVE_SPEED = 0.9;
    public static final double FLY_SPEED = 0.45;
    public static final double SENSE_RANGE = 48.0;

    private State state = State.CIRCLE;
    private int stateTicks;
    private int nextDive = 120;
    private double circleAngle;
    private Vec3 carryDir = Vec3.ZERO;
    private int carryDuration;
    private double carryStartY;
    @Nullable
    private Vec3 home;

    public DiamondBirdEntity(EntityType<? extends DiamondBirdEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CARRYING, false);
        builder.define(DATA_DIVING, false);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    public boolean isCarrying() { return this.entityData.get(DATA_CARRYING); }
    public void setCarrying(boolean v) { this.entityData.set(DATA_CARRYING, v); }
    public boolean isDiving() { return this.entityData.get(DATA_DIVING); }
    public void setDiving(boolean v) { this.entityData.set(DATA_DIVING, v); }

    // ------------------------------------------------------------------ AI

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        stateTicks++;
        if (home == null) home = position();
        LivingEntity target = findTarget(level);
        if (tickCount % 18 == 0 && state != State.STUNNED) {
            level.playSound(null, getX(), getY(), getZ(), ModSounds.BIRD_FLAP, SoundSource.HOSTILE, 0.7F, 0.9F + random.nextFloat() * 0.2F);
        }
        switch (state) {
            case CIRCLE -> circle(level, target);
            case DIVE -> dive(level, target);
            case CARRY -> carry(level);
            case RETREAT -> retreat();
            case STUNNED -> {
                if (stateTicks > 40 || onGround()) {
                    setNoGravity(true);
                    setState(State.RETREAT);
                }
            }
        }
        if (state != State.STUNNED) setNoGravity(true);
        if (tickCount % 3 == 0) {
            level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 0.3, getZ(), 1, 0.4, 0.1, 0.4, 0.0);
        }
    }

    private void setState(State s) {
        state = s;
        stateTicks = 0;
        setDiving(s == State.DIVE);
    }

    @Nullable
    private LivingEntity findTarget(ServerLevel level) {
        LivingEntity t = getTarget();
        if (isValidPrey(t) && distanceTo(t) < SENSE_RANGE * 1.5) return t;
        if (tickCount % 20 != 0) return null;
        Player p = level.getNearestPlayer(getX(), getY(), getZ(), SENSE_RANGE, e -> e instanceof Player pl && isValidPrey(pl));
        setTarget(p);
        return p;
    }

    private static boolean isValidPrey(@Nullable LivingEntity e) {
        return e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.isPassenger();
    }

    /** Steers the velocity toward {@code dest} with {@code speed} (smoothly). */
    private void steer(Vec3 dest, double speed, double agility) {
        Vec3 d = dest.subtract(position());
        Vec3 want = d.lengthSqr() < 1.0E-4 ? Vec3.ZERO : d.normalize().scale(Math.min(speed, d.length()));
        Vec3 v = getDeltaMovement();
        Vec3 nv = v.add(want.subtract(v).scale(agility));
        setDeltaMovement(nv);
        if (nv.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) (Mth.atan2(nv.z, nv.x) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
    }

    private void circle(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 center;
        if (target != null) {
            center = target.position().add(0, CIRCLE_HEIGHT, 0);
        } else {
            BlockPos h = BlockPos.containing(home);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, h.getX(), h.getZ());
            center = new Vec3(home.x, Math.max(home.y, ground + CIRCLE_HEIGHT), home.z);
        }
        circleAngle += 0.045;
        Vec3 dest = center.add(Math.cos(circleAngle) * CIRCLE_RADIUS, Math.sin(circleAngle * 0.7) * 2.0, Math.sin(circleAngle) * CIRCLE_RADIUS);
        steer(dest, FLY_SPEED, 0.12);
        if (target != null && stateTicks > nextDive && hasLineOfSight(target) && level.canSeeSky(target.blockPosition().above())) {
            setState(State.DIVE);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.BIRD_SCREECH, SoundSource.HOSTILE, 2.5F, 1.0F);
        }
    }

    private void dive(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || !isValidPrey(target) || stateTicks > 80) {
            setState(State.RETREAT);
            return;
        }
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.8, 0);
        steer(aim, DIVE_SPEED, 0.35);
        if (horizontalCollision && stateTicks > 10) {
            setState(State.RETREAT);
            return;
        }
        if (getBoundingBox().inflate(0.6).intersects(target.getBoundingBox()) && target instanceof Player p) {
            snatch(level, p);
        }
    }

    private void snatch(ServerLevel level, Player p) {
        p.hurtServer(level, damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (!p.isAlive()) {
            setState(State.RETREAT);
            return;
        }
        if (!p.startRiding(this, true, true)) {
            setState(State.RETREAT);
            return;
        }
        setCarrying(true);
        double a = random.nextDouble() * Math.PI * 2.0;
        carryDir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
        carryDuration = 120 + random.nextInt(81);
        carryStartY = getY();
        setState(State.CARRY);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.BIRD_SCREECH, SoundSource.HOSTILE, 2.0F, 1.3F);
    }

    private void carry(ServerLevel level) {
        if (!isVehicle()) {
            setCarrying(false);
            setState(State.RETREAT);
            return;
        }
        double climb = getY() < carryStartY + 18.0 && getY() < level.getMaxY() - 6 ? 0.22 : 0.0;
        if (horizontalCollision) {
            // turn away from the obstacle and climb harder
            carryDir = new Vec3(-carryDir.z, 0, carryDir.x);
            climb = 0.35;
        }
        Vec3 dest = position().add(carryDir.scale(FLY_SPEED * 6.0)).add(0, climb * 6.0, 0);
        steer(dest, FLY_SPEED, 0.2);
        if (stateTicks >= carryDuration) {
            release(level);
        }
    }

    /** Drops the carried player (they fall from wherever the bird is). */
    public void release(ServerLevel level) {
        for (Entity e : getPassengers()) {
            e.stopRiding();
            e.setDeltaMovement(getDeltaMovement().x * 0.5, -0.1, getDeltaMovement().z * 0.5);
            e.hurtMarked = true;
        }
        setCarrying(false);
        nextDive = 200 + random.nextInt(120);
        setState(State.RETREAT);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.BIRD_SCREECH, SoundSource.HOSTILE, 1.5F, 0.7F);
    }

    private void retreat() {
        steer(position().add(getDeltaMovement().x * 4.0, 4.0, getDeltaMovement().z * 4.0), FLY_SPEED, 0.1);
        if (stateTicks > 60) setState(State.CIRCLE);
    }

    /** Hit by a Chess Cannon shot: lets the carried player go and is stunned (falls for up to 2 s). */
    public void onCannonHit(ServerLevel level, Entity shot) {
        if (isVehicle()) {
            for (Entity e : getPassengers()) {
                e.stopRiding();
                e.hurtMarked = true;
            }
        }
        setCarrying(false);
        setNoGravity(false);
        setState(State.STUNNED);
        nextDive = 160 + random.nextInt(80);
        level.sendParticles(ModParticles.CANNON_LIGHT, getX(), getY() + 0.4, getZ(), 15, 0.5, 0.3, 0.5, 0.1);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.BIRD_SCREECH, SoundSource.HOSTILE, 2.0F, 1.6F);
    }

    // ------------------------------------------------------------------ riding (the player hangs under the bird)

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0.0, -passenger.getBbHeight() - 0.05, 0.0);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    // ------------------------------------------------------------------ misc

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        // falls do nothing; the carried player cannot punch its way out (only a Chess Cannon shot frees them)
        if (source.is(DamageTypeTags.IS_FALL)) return true;
        Entity attacker = source.getEntity();
        if (attacker != null && attacker == getFirstPassenger() && source.getDirectEntity() == attacker) return true;
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive()) {
            level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 0.4, getZ(), 6, 0.4, 0.2, 0.4, 0.08);
        }
        return hurt;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !isVehicle() && super.removeWhenFarAway(distSqr);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.BIRD_SCREECH;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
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
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Spawn rule: monster rules, high up (mountains) or near a chess crystal. */
    public static boolean checkBirdSpawnRules(EntityType<DiamondBirdEntity> type, net.minecraft.world.level.ServerLevelAccessor level,
                                              net.minecraft.world.entity.EntitySpawnReason reason, BlockPos pos,
                                              net.minecraft.util.RandomSource random) {
        if (reason != net.minecraft.world.entity.EntitySpawnReason.NATURAL) return true;
        if (com.thechesspeadoor.world.ChessRealm.isRealm(level.getLevel())) {
            // v4: the realm's birds may start from the ground
            return checkMonsterSpawnRules(type, level, reason, pos, random) && random.nextInt(2) == 0;
        }
        return pos.getY() > level.getSeaLevel() + 40 && checkMonsterSpawnRules(type, level, reason, pos, random)
                && random.nextInt(4) == 0;
    }
}
