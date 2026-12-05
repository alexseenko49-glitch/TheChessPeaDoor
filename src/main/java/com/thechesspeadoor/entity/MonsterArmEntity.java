package com.thechesspeadoor.entity;

import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Night 8 siege: one long arm of the Chess Monster pushed through an opening of the player's base.
 * The entity position is the HAND (claw); the arm extends backwards (opposite to the entity's yaw)
 * for {@link #getReach()} blocks towards the outside where the monster clings to the wall.
 *
 * <p>Server behaviour: the hand creeps towards the player (never further than {@link #MAX_REACH} from the
 * shoulder, never through blocks); touching the player grabs them and drags them out through the opening.
 * Each melee hit from a player counts as one hit (two while holding a block); arrows count one. Three hits
 * beat the arm: it lets go and retracts. A block placed into the opening pushes the arm out (not beaten).
 *
 * RENDER CONTRACT: {@link #isLeft()}, {@link #getReach()} (blocks, synced), {@link #isGrabbing()}, {@link #getHits()}.
 */
public class MonsterArmEntity extends Mob {
    public static final int HITS_TO_BEAT = 3;
    /** Max distance shoulder -> hand (also the max of {@link #getReach()}). */
    public static final double MAX_REACH = 6.0;
    private static final double HAND_SPEED = 0.16;
    private static final double RETRACT_SPEED = 0.35;
    private static final int MAX_GRAB_TICKS = 100;

    private static final EntityDataAccessor<Boolean> DATA_LEFT =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_REACH =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_GRABBING =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> DATA_HITS =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.BYTE);

    private enum State { REACH, RETRACT }

    // ---- server state (never saved)
    @Nullable
    private ChessMonsterEntity owner;
    @Nullable
    private UUID targetId;
    @Nullable
    private BlockPos opening;
    private Direction outward = Direction.NORTH;
    private State state = State.REACH;
    private boolean pushedOut;
    private int grabTicks;
    private int grabCooldown;
    private int hitCooldown;
    private int stuckTicks;

    public MonsterArmEntity(EntityType<? extends MonsterArmEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /** Spawns an arm whose hand starts in the opening. */
    @Nullable
    public static MonsterArmEntity spawn(ServerLevel level, ChessMonsterEntity owner, BlockPos opening, Direction outward,
                                         boolean left, ServerPlayer target) {
        MonsterArmEntity arm = ModEntities.MONSTER_ARM.create(level, EntitySpawnReason.EVENT);
        if (arm == null) return null;
        arm.owner = owner;
        arm.opening = opening.immutable();
        arm.outward = outward;
        arm.targetId = target.getUUID();
        arm.setLeft(left);
        Vec3 start = Vec3.atCenterOf(opening).add(arm.sideOffset()).subtract(0, 0.35, 0);
        arm.snapTo(start.x, start.y, start.z, 0, 0);
        arm.updatePose();
        if (!level.addFreshEntity(arm)) return null;
        level.playSound(null, start.x, start.y, start.z, ModSounds.MONSTER_GRAB, SoundSource.HOSTILE, 1.2F, 0.7F);
        return arm;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LEFT, false);
        builder.define(DATA_REACH, 2.0F);
        builder.define(DATA_GRABBING, false);
        builder.define(DATA_HITS, (byte) 0);
    }

    public boolean isLeft() { return this.entityData.get(DATA_LEFT); }
    public void setLeft(boolean left) { this.entityData.set(DATA_LEFT, left); }
    /** Visible arm length behind the hand, in blocks (0.5 .. 6). */
    public float getReach() { return this.entityData.get(DATA_REACH); }
    public void setReach(float reach) { this.entityData.set(DATA_REACH, reach); }
    /** Claw closed around the player. */
    public boolean isGrabbing() { return this.entityData.get(DATA_GRABBING); }
    public void setGrabbing(boolean grabbing) { this.entityData.set(DATA_GRABBING, grabbing); }
    /** Times the player beat this arm (0..3); renderer shows bruises/cracks. */
    public int getHits() { return this.entityData.get(DATA_HITS); }
    public void setHits(int hits) { this.entityData.set(DATA_HITS, (byte) Mth.clamp(hits, 0, HITS_TO_BEAT)); }

    /** Beaten by the player (3 hits). */
    public boolean isBeaten() {
        return getHits() >= HITS_TO_BEAT;
    }

    /** A block placed into the opening pushed the arm out. */
    public boolean isPushedOut() {
        return pushedOut;
    }

    public boolean isRetracting() {
        return state == State.RETRACT;
    }

    // ---------------------------------------------------------------- geometry

    private Vec3 sideOffset() {
        Direction side = outward.getClockWise();
        double s = isLeft() ? 0.28 : -0.28;
        return new Vec3(side.getStepX() * s, 0, side.getStepZ() * s);
    }

    /** Point in the outer face of the opening the arm passes through. */
    private Vec3 anchor() {
        if (opening == null) return position();
        return Vec3.atCenterOf(opening).add(outward.getStepX() * 0.5, -0.2, outward.getStepZ() * 0.5).add(sideOffset());
    }

    private Vec3 shoulder() {
        if (owner != null && !owner.isRemoved()) {
            return owner.position().add(0, 2.2, 0).add(sideOffset().scale(1.6));
        }
        return anchor().add(outward.getStepX() * 1.2, 0.4, outward.getStepZ() * 1.2);
    }

    private void updatePose() {
        Vec3 sh = shoulder();
        Vec3 d = position().subtract(sh);
        double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, horiz) * Mth.RAD_TO_DEG);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setXRot(pitch);
        setReach((float) Mth.clamp(d.length(), 0.5, MAX_REACH));
    }

    /** True if the point is inside a block with collision (the opening cell itself counts too). */
    private boolean blocked(ServerLevel level, Vec3 p) {
        BlockPos bp = BlockPos.containing(p);
        return !level.getBlockState(bp).getCollisionShape(level, bp).isEmpty();
    }

    /** The furthest free point on the segment from {@code from} to {@code to}. */
    private Vec3 clipFree(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1.0E-4) return to;
        Vec3 step = d.scale(0.2 / len);
        Vec3 p = from;
        Vec3 last = from;
        for (double t = 0; t < len; t += 0.2) {
            p = p.add(step);
            if (blocked(level, p)) return last;
            last = p;
        }
        return blocked(level, to) ? last : to;
    }

    // ---------------------------------------------------------------- tick

    @Override
    public void tick() {
        this.noPhysics = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        if (level() instanceof ServerLevel sl) serverTick(sl);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        // no vanilla AI
    }

    private void serverTick(ServerLevel level) {
        if (owner == null || owner.isRemoved() || opening == null) {
            discard();
            return;
        }
        if (grabCooldown > 0) grabCooldown--;
        if (hitCooldown > 0) hitCooldown--;
        ServerPlayer target = targetId == null ? null : level.getServer().getPlayerList().getPlayer(targetId);
        if (target != null && (target.level() != level || !target.isAlive() || target.isSpectator() || target.isCreative())) {
            target = null;
        }
        if (state == State.REACH && (owner.getPhase() != MonsterPhase.REACHING || target == null)) {
            startRetract(false);
        }
        if (state == State.REACH && !level.getBlockState(opening).getCollisionShape(level, opening).isEmpty()) {
            // a block was placed into the opening: the arm is pushed out
            startRetract(true);
        }
        if (state == State.RETRACT) {
            tickRetract(level);
            return;
        }
        if (isGrabbing() && target != null) {
            tickGrab(level, target);
        } else {
            tickReach(level, target);
        }
        updatePose();
    }

    private void tickReach(ServerLevel level, ServerPlayer target) {
        Vec3 sh = shoulder();
        Vec3 anchor = anchor();
        Vec3 want = target.position().add(0, target.getBbHeight() * 0.55, 0);
        // stay inside the reach sphere around the shoulder
        Vec3 fromSh = want.subtract(sh);
        if (fromSh.length() > MAX_REACH) want = sh.add(fromSh.normalize().scale(MAX_REACH));
        Vec3 cur = position();
        Vec3 delta = want.subtract(cur);
        Vec3 next = delta.length() <= HAND_SPEED ? want : cur.add(delta.normalize().scale(HAND_SPEED));
        // the arm passes through the opening: hand must be reachable from the anchor without crossing blocks
        Vec3 free = clipFree(level, anchor, next);
        if (free.distanceToSqr(cur) < 1.0E-4) {
            if (++stuckTicks > 160 && free.distanceTo(anchor) < 0.6) startRetract(true);
        } else {
            stuckTicks = 0;
        }
        setPos(free.x, free.y - getBbHeight() * 0.5, free.z);
        if (tickCount % 30 == 0) {
            level.playSound(null, getX(), getY(), getZ(), ModSounds.MONSTER_AMBIENT, SoundSource.HOSTILE, 0.6F, 1.6F);
        }
        if (grabCooldown == 0 && getBoundingBox().inflate(0.35).intersects(target.getBoundingBox())) {
            setGrabbing(true);
            grabTicks = 0;
            level.playSound(null, getX(), getY(), getZ(), ModSounds.MONSTER_GRAB, SoundSource.HOSTILE, 1.5F, 1.0F);
        }
    }

    private void tickGrab(ServerLevel level, ServerPlayer target) {
        grabTicks++;
        Vec3 anchor = anchor();
        Vec3 out = new Vec3(outward.getStepX(), 0, outward.getStepZ());
        Vec3 pp = target.position();
        double past = pp.subtract(Vec3.atCenterOf(opening)).dot(out);
        if (past > 0.55) {
            // dragged through the opening: fling outwards and let go
            target.setDeltaMovement(out.x * 0.7, 0.25, out.z * 0.7);
            target.hurtMarked = true;
            release(80);
            return;
        }
        if (grabTicks > MAX_GRAB_TICKS) {
            // could not pull the player through (opening too small): scratch and let go
            target.hurtServer(level, damageSources().mobAttack(owner != null ? owner : this), 4.0F);
            release(60);
            return;
        }
        Vec3 goal = anchor.add(out.scale(1.0)).subtract(0, 0.6, 0);
        Vec3 pull = goal.subtract(pp);
        double len = pull.length();
        Vec3 v = len < 1.0E-3 ? Vec3.ZERO : pull.scale(Math.min(0.32, len) / len);
        target.setDeltaMovement(v.x, Math.max(v.y, -0.1) + 0.04, v.z);
        target.hurtMarked = true;
        target.fallDistance = 0;
        Vec3 hand = target.position().add(0, target.getBbHeight() * 0.55, 0);
        setPos(hand.x, hand.y - getBbHeight() * 0.5, hand.z);
        if (grabTicks % 20 == 1) {
            level.sendParticles(ParticleTypes.SMOKE, hand.x, hand.y, hand.z, 4, 0.2, 0.2, 0.2, 0.01);
        }
    }

    private void release(int cooldown) {
        setGrabbing(false);
        grabCooldown = cooldown;
        grabTicks = 0;
    }

    private void startRetract(boolean pushed) {
        if (state == State.RETRACT) return;
        state = State.RETRACT;
        pushedOut = pushed && !isBeaten();
        release(0);
    }

    private int retractTicks;

    private void tickRetract(ServerLevel level) {
        Vec3 goal = shoulder();
        // work with the hand centre (setPos below takes the feet position)
        Vec3 cur = position().add(0, getBbHeight() * 0.5, 0);
        Vec3 d = goal.subtract(cur);
        if (++retractTicks > 60 || d.length() <= RETRACT_SPEED * 1.5 || getReach() <= 0.6) {
            discard();
            return;
        }
        Vec3 next = cur.add(d.normalize().scale(RETRACT_SPEED));
        setPos(next.x, next.y - getBbHeight() * 0.5, next.z);
        updatePose();
    }

    // ---------------------------------------------------------------- damage

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
        Entity attacker = source.getEntity();
        if (!(attacker instanceof Player p) || state == State.RETRACT || hitCooldown > 0) return false;
        boolean melee = source.getDirectEntity() == p;
        int add = melee && p.getMainHandItem().getItem() instanceof BlockItem ? 2 : 1;
        setHits(getHits() + add);
        hitCooldown = 8;
        release(40);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.MONSTER_HURT, SoundSource.HOSTILE, 1.2F, 1.4F);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, getX(), getY() + 0.4, getZ(), 3, 0.2, 0.2, 0.2, 0.1);
        // retreat a little on every hit
        Vec3 back = anchor().subtract(position());
        if (back.lengthSqr() > 1.0E-4) {
            Vec3 n = position().add(back.normalize().scale(Math.min(1.2, back.length())));
            setPos(n.x, n.y, n.z);
        }
        if (isBeaten()) startRetract(false);
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !(source.getEntity() instanceof Player) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
