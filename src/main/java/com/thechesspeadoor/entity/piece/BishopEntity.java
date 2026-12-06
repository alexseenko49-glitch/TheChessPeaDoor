package com.thechesspeadoor.entity.piece;

import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.util.WorldHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Bishop - the ambusher (2 blocks tall, 1 wide).
 * <ul>
 *   <li>Hides behind tree trunks on the far side from the player ({@link PieceAction#HIDE}) and
 *       periodically peeks out ({@link PieceAction#PEEK}).</li>
 *   <li>Ambush when the player is within 24 blocks with line of sight and not looking at it (or within
 *       6 blocks): {@link PieceAction#WINDUP} 10 ticks, then {@link PieceAction#DASH} at exactly
 *       0.5 blocks/tick (velocity set every tick) for up to 40 blocks, 7 damage + knockback on impact,
 *       then a zig-zag retreat to another tree.</li>
 *   <li>Freezes while stared at (look&middot;dir &gt; 0.95, &le; 32 blocks).</li>
 *   <li>An arrow cancels the dash and throws it back hard (1.6 b/t + 0.55 up, away from the shooter),
 *       {@link PieceAction#STUNNED} for 30 ticks.</li>
 *   <li>Cannot swim: in water it sinks, struggles and takes heavy damage until it dies; never paths into water.</li>
 * </ul>
 */
public class BishopEntity extends AbstractChessPieceEntity {
    public static final int WINDUP_TICKS = 10;
    /** Exactly 0.5 blocks per tick = 100 blocks / 10 s. */
    public static final double DASH_SPEED = 0.5;
    public static final double DASH_MAX_DISTANCE = 40.0;
    public static final float DASH_DAMAGE = 7.0F;
    public static final int ARROW_STUN_TICKS = 30;
    public static final double ARROW_KNOCK_HORIZONTAL = 1.6;
    public static final double ARROW_KNOCK_UP = 0.55;
    public static final double AMBUSH_RANGE = 28.0;   // = the farthest tree it may hide behind
    public static final double AMBUSH_CLOSE_RANGE = 6.0;
    public static final double FREEZE_RANGE = 32.0;
    public static final double FREEZE_DOT = 0.95;
    public static final double TREE_SEARCH_RADIUS = 24.0;

    private static final EntityDataAccessor<Boolean> DATA_FROZEN =
            SynchedEntityData.defineId(BishopEntity.class, EntityDataSerializers.BOOLEAN);
    /** v2 night 7: the scout (never attacks, keeps 20-40 blocks away out of sight). RENDER CONTRACT via {@link #isScout()}. */
    private static final EntityDataAccessor<Boolean> DATA_SCOUT =
            SynchedEntityData.defineId(BishopEntity.class, EntityDataSerializers.BOOLEAN);
    public static final double SCOUT_MIN_DIST = 20.0;
    public static final double SCOUT_MAX_DIST = 40.0;

    private enum State { SEEK, HIDE, PEEK, WINDUP, DASH, RETREAT, STUNNED, DROWNING }

    private State state = State.SEEK;
    @Nullable
    private Vec3 seekLastPos;
    private int seekStuck;
    private int stateTicks;
    private int stunTicks;
    private int ambushCooldown = 40;
    private int hideDuration = 60;
    private int peekDuration = 40;
    private int scanCooldown;
    private int repathCooldown;
    private int drownTicks;
    private final List<BlockPos> trees = new ArrayList<>();
    @Nullable
    private BlockPos currentTree;
    @Nullable
    private BlockPos lastTree;
    @Nullable
    private Vec3 spot;
    private final List<Vec3> waypoints = new ArrayList<>();

    public BishopEntity(EntityType<? extends BishopEntity> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.WATER_BORDER, 8.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.BISHOP;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FROZEN, false);
        builder.define(DATA_SCOUT, false);
    }

    /** Night-7 scout variant (synced): darker cloaked look, never attacks, flees when looked at. */
    public boolean isScout() {
        return this.entityData.get(DATA_SCOUT);
    }

    public void setScout(boolean scout) {
        this.entityData.set(DATA_SCOUT, scout);
    }

    /** True while the bishop is frozen by the player's stare (synced; renderers may stop idle motion). */
    public boolean isFrozen() {
        return this.entityData.get(DATA_FROZEN);
    }

    private void setFrozen(boolean frozen) {
        if (isFrozen() != frozen) this.entityData.set(DATA_FROZEN, frozen);
    }

    @Override
    protected boolean canFloat() {
        return false;
    }

    private void setState(State s) {
        state = s;
        stateTicks = 0;
    }

    // ---------------------------------------------------------------- tick

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null && !isScout() && tickCount % 20 == 0) {
            // an ambusher watches its prey even when leaves or a trunk block the direct line of sight
            Player p = level.getNearestPlayer(getX(), getY(), getZ(), 32.0,
                    e -> e instanceof Player pl && !pl.isCreative() && !pl.isSpectator() && pl.isAlive());
            if (p != null) {
                setTarget(p);
                target = p;
            }
        }
        stateTicks++;
        if (ambushCooldown > 0) ambushCooldown--;
        if (isInDeepWater(level)) {
            tickDrowning(level);
            return;
        }
        if (state == State.DROWNING) setState(State.SEEK);
        if (isScout()) {
            tickScout(level);
            return;
        }
        if (stunTicks > 0) {
            stunTicks--;
            setFrozen(false);
            setAction(PieceAction.STUNNED);
            if (onGround()) getNavigation().stop();
            if (stunTicks == 0) startRetreat(level, target);
            return;
        }
        if (state == State.DASH) {
            setFrozen(false);
            tickDashing(level, target);
            return;
        }
        if (--scanCooldown <= 0) {
            scanCooldown = 15 + random.nextInt(10);
            scanTrees(level);
        }
        if (target == null) {
            setFrozen(false);
            if (state != State.HIDE) {
                holdStill();
                setAction(PieceAction.IDLE);
            }
            return;
        }
        double dist = distanceTo(target);
        boolean stared = target instanceof Player p && dist <= FREEZE_RANGE && WorldHelper.isLookingAt(p, this, FREEZE_DOT);
        setFrozen(stared);
        if (stared) {
            // weeping-angel freeze: no movement, no turning, the wind-up is cancelled
            holdStill();
            if (state == State.WINDUP) setState(State.PEEK);
            return;
        }
        switch (state) {
            case SEEK -> tickSeek(level, target, dist);
            case HIDE -> tickHide(level, target, dist);
            case PEEK -> tickPeek(level, target, dist);
            case WINDUP -> tickWindup(level, target);
            case RETREAT -> tickRetreat(level, target);
            default -> setState(State.SEEK);
        }
    }

    private boolean ambushReady(LivingEntity target, double dist) {
        if (ambushCooldown > 0 || dist > AMBUSH_RANGE || !hasLineOfSight(target)) return false;
        if (dist <= AMBUSH_CLOSE_RANGE) return true;
        return !(target instanceof Player p) || !WorldHelper.isLookingAt(p, this, 0.8);
    }

    private void startWindup(ServerLevel level, LivingEntity target) {
        setState(State.WINDUP);
        holdStill();
        faceTowards(target.position());
        setAction(PieceAction.WINDUP);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_WINDUP, SoundSource.HOSTILE, 1.3F, 1.0F);
    }

    private void tickSeek(ServerLevel level, LivingEntity target, double dist) {
        if (stateTicks > 20 && ambushReady(target, dist)) {
            startWindup(level, target);
            return;
        }
        if (currentTree == null || stateTicks % 40 == 0) {
            currentTree = chooseTree(target, null);
        }
        if (currentTree != null) {
            // stuck on the way (spot unreachable behind leaves / a ledge): give up this tree and pick another
            if (stateTicks % 20 == 0) {
                if (seekLastPos != null && position().distanceToSqr(seekLastPos) < 0.09) seekStuck += 20;
                else seekStuck = 0;
                seekLastPos = position();
                if (seekStuck >= 60) {
                    seekStuck = 0;
                    BlockPos other = chooseTree(target, currentTree);
                    lastTree = currentTree;
                    currentTree = other;
                    if (other == null) {
                        getNavigation().stop();
                        stateTicks = 1;   // lurk in the open below; a new tree is chosen again in 2 s
                    }
                    return;
                }
            }
            spot = WorldHelper.behindTrunk(level, getType(), currentTree, target.getEyePosition(), 1.3, 0.0);
            if (spot == null) {
                currentTree = null;
            } else {
                moveTo(spot, 1.25);
                setAction(PieceAction.WALK);
                if (position().distanceToSqr(spot) < 0.8) {
                    holdStill();
                    hideDuration = 40 + random.nextInt(60);
                    setState(State.HIDE);
                }
                return;
            }
        }
        // open field: lurk at 14-20 blocks
        if (stateTicks % 20 == 0) {
            if (dist < 14.0 || dist > 20.0) {
                Vec3 dir = WorldHelper.horizontalDir(target.position(), position());
                if (dir == Vec3.ZERO) dir = new Vec3(1, 0, 0);
                Vec3 want = target.position().add(dir.scale(17.0));
                moveTo(want, 1.1);
            } else {
                getNavigation().stop();
            }
        }
        setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.PEEK);
    }

    private void tickHide(ServerLevel level, LivingEntity target, double dist) {
        setAction(PieceAction.HIDE);
        if (currentTree == null || !level.getBlockState(currentTree).is(BlockTags.LOGS)) {
            setState(State.SEEK);
            return;
        }
        faceTowards(Vec3.atBottomCenterOf(currentTree));
        if (stateTicks % 10 == 0) {
            // keep the trunk between us and the player as they move
            Vec3 s = WorldHelper.behindTrunk(level, getType(), currentTree, target.getEyePosition(), 1.3, 0.0);
            if (s != null && (spot == null || s.distanceToSqr(spot) > 1.0)) {
                spot = s;
                moveTo(s, 1.0);
            }
        }
        if (dist <= AMBUSH_CLOSE_RANGE || stateTicks >= hideDuration) {
            peekDuration = 30 + random.nextInt(31);
            setState(State.PEEK);
        }
    }

    private void tickPeek(ServerLevel level, LivingEntity target, double dist) {
        setAction(PieceAction.PEEK);
        if (currentTree != null && stateTicks == 1) {
            Vec3 s = WorldHelper.behindTrunk(level, getType(), currentTree, target.getEyePosition(), 1.0, 1.0);
            if (s != null) moveTo(s, 0.8);
        }
        if (getNavigation().isDone()) faceTowards(target.position());
        if (ambushReady(target, dist)) {
            startWindup(level, target);
            return;
        }
        if (stateTicks >= peekDuration) {
            hideDuration = 40 + random.nextInt(60);
            if (dist > AMBUSH_RANGE) {
                // hidden too far away to ever strike: creep to a tree closer to the player (or lurk in the open)
                BlockPos closer = chooseTree(target, currentTree);
                if (closer != null && Math.sqrt(closer.distToCenterSqr(target.position())) < dist - 2.0) {
                    lastTree = currentTree;
                    currentTree = closer;
                } else {
                    currentTree = null;
                }
                setState(State.SEEK);
                return;
            }
            setState(currentTree != null ? State.HIDE : State.SEEK);
        }
    }

    private void tickWindup(ServerLevel level, LivingEntity target) {
        holdStill();
        setAction(PieceAction.WINDUP);
        faceTowards(target.position());
        if (stateTicks >= WINDUP_TICKS) {
            Vec3 dir = WorldHelper.horizontalDir(position(), target.position());
            startDash(dir, DASH_SPEED, DASH_MAX_DISTANCE);
            setState(State.DASH);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_DASH, SoundSource.HOSTILE, 1.5F, 1.0F);
        }
    }

    private void tickDashing(ServerLevel level, @Nullable LivingEntity target) {
        DashResult r = tickDash(level, DASH_DAMAGE, 1.3, 0.45);
        switch (r) {
            case CONTINUE -> { }
            case WALL -> {
                stopDash();
                level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_HIT, SoundSource.HOSTILE, 1.0F, 0.6F);
                stunTicks = 12;
                setAction(PieceAction.STUNNED);
                setState(State.STUNNED);
                ambushCooldown = 60;
            }
            case HIT, DONE -> {
                stopDash();
                ambushCooldown = 60;
                startRetreat(level, target);
            }
        }
    }

    private void startRetreat(ServerLevel level, @Nullable LivingEntity target) {
        waypoints.clear();
        lastTree = currentTree;
        BlockPos next = target == null ? null : chooseTree(target, lastTree);
        Vec3 dest;
        if (next != null) {
            Vec3 s = WorldHelper.behindTrunk(level, getType(), next, target.getEyePosition(), 1.3, 0.0);
            dest = s != null ? s : Vec3.atBottomCenterOf(next);
            currentTree = next;
        } else {
            currentTree = null;
            Vec3 away = target == null ? Vec3.directionFromRotation(0, getYRot()) : WorldHelper.horizontalDir(target.position(), position());
            if (away == Vec3.ZERO) away = new Vec3(1, 0, 0);
            dest = position().add(away.scale(16.0));
        }
        // diagonal zig-zag: alternate sides of the straight line
        Vec3 start = position();
        Vec3 line = new Vec3(dest.x - start.x, 0, dest.z - start.z);
        Vec3 perp = line.lengthSqr() < 1.0E-4 ? Vec3.ZERO : new Vec3(-line.z, 0, line.x).normalize();
        int legs = line.length() > 9.0 ? 3 : 2;
        for (int i = 1; i < legs; i++) {
            double side = (i % 2 == 1 ? 1.0 : -1.0) * 3.0;
            waypoints.add(start.add(line.scale(i / (double) legs)).add(perp.scale(side)));
        }
        waypoints.add(dest);
        setState(State.RETREAT);
        repathCooldown = 0;
    }

    private void tickRetreat(ServerLevel level, LivingEntity target) {
        setAction(PieceAction.WALK);
        if (waypoints.isEmpty() || stateTicks > 240) {
            setState(currentTree != null ? State.HIDE : State.SEEK);
            hideDuration = 50 + random.nextInt(60);
            return;
        }
        Vec3 wp = waypoints.get(0);
        if (--repathCooldown <= 0 || getNavigation().isDone()) {
            repathCooldown = 10;
            moveTo(wp, 1.4);
        }
        double dx = wp.x - getX(), dz = wp.z - getZ();
        if (dx * dx + dz * dz < 1.5 || (getNavigation().isDone() && stateTicks % 10 == 0)) {
            waypoints.remove(0);
            repathCooldown = 0;
        }
    }

    private void moveTo(Vec3 p, double speed) {
        getNavigation().moveTo(p.x, p.y, p.z, speed);
    }

    // ---------------------------------------------------------------- scout (night 7)

    private int scoutFleeTicks;
    private int scoutRepath;
    @Nullable
    private Vec3 scoutSpot;

    private void tickScout(ServerLevel level) {
        setTarget(null);
        setFrozen(false);
        LivingEntity p = null;
        if (getEventTargetId() != null) {
            p = level.getServer().getPlayerList().getPlayer(getEventTargetId());
            if (p != null && (p.level() != level || !p.isAlive())) p = null;
        }
        if (stunTicks > 0) {
            stunTicks--;
            setAction(PieceAction.STUNNED);
            if (stunTicks == 0) scoutFleeTicks = 100;
            return;
        }
        if (p == null) {
            holdStill();
            setAction(PieceAction.IDLE);
            return;
        }
        if (--scanCooldown <= 0) {
            scanCooldown = 20 + random.nextInt(10);
            scanTrees(level);
        }
        double dist = distanceTo(p);
        boolean seen = dist <= 56.0 && p instanceof Player pl && WorldHelper.isLookingAt(pl, this, 0.93);
        if ((seen || dist < SCOUT_MIN_DIST * 0.6) && scoutFleeTicks <= 0) {
            scoutFleeTicks = 80;
            scoutSpot = null;
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_STEP, SoundSource.HOSTILE, 0.4F, 0.6F);
        }
        if (scoutFleeTicks > 0) {
            scoutFleeTicks--;
            setAction(PieceAction.WALK);
            if (scoutFleeTicks % 10 == 0 || getNavigation().isDone()) {
                Vec3 away = WorldHelper.horizontalDir(p.position(), position());
                if (away == Vec3.ZERO) away = new Vec3(1, 0, 0);
                Vec3 to = position().add(away.scale(16.0));
                moveTo(to, 1.7);
            }
            return;
        }
        if (scoutSpot == null || --scoutRepath <= 0) {
            scoutRepath = 60;
            scoutSpot = chooseScoutSpot(level, p);
        }
        if (scoutSpot != null) {
            if (position().distanceToSqr(scoutSpot) > 1.0) {
                moveTo(scoutSpot, dist > SCOUT_MAX_DIST ? 1.5 : 1.1);
                setAction(PieceAction.WALK);
            } else {
                holdStill();
                faceTowards(p.position());
                // mostly hidden, now and then a careful peek
                setAction((tickCount / 40) % 3 == 0 ? PieceAction.PEEK : PieceAction.HIDE);
            }
        }
    }

    /** A spot 20-40 blocks from the player, preferably behind a tree trunk and out of the player's sight. */
    @Nullable
    private Vec3 chooseScoutSpot(ServerLevel level, LivingEntity p) {
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos t : trees) {
            double dp = Math.sqrt(t.distToCenterSqr(p.position()));
            if (dp < SCOUT_MIN_DIST || dp > SCOUT_MAX_DIST) continue;
            Vec3 s = WorldHelper.behindTrunk(level, getType(), t, p.getEyePosition(), 1.3, 0.0);
            if (s == null) continue;
            double score = s.distanceTo(position()) + Math.abs(dp - 28.0);
            if (score < bestScore) {
                bestScore = score;
                best = s;
            }
        }
        if (best != null) return best;
        // open field: behind the player's back at ~30 blocks
        Vec3 look = p.getViewVector(1.0F);
        Vec3 back = new Vec3(-look.x, 0, -look.z);
        if (back.lengthSqr() < 1.0E-4) back = new Vec3(1, 0, 0);
        back = back.normalize();
        for (int i = 0; i < 12; i++) {
            double ang = Math.atan2(back.z, back.x) + (random.nextDouble() - 0.5) * 1.6;
            double r = 26.0 + random.nextDouble() * 10.0;
            Vec3 s = WorldHelper.groundAt(level, getType(), p.getX() + Math.cos(ang) * r, p.getZ() + Math.sin(ang) * r, getY(), false);
            if (s != null) return s;
        }
        return null;
    }

    // ---------------------------------------------------------------- trees

    private void scanTrees(ServerLevel level) {
        trees.removeIf(t -> !level.isLoaded(t) || !level.getBlockState(t).is(BlockTags.LOGS)
                || t.distSqr(blockPosition()) > (TREE_SEARCH_RADIUS + 16) * (TREE_SEARCH_RADIUS + 16));
        if (trees.size() >= 16) return;
        for (int i = 0; i < 28; i++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double r = 2.0 + random.nextDouble() * (TREE_SEARCH_RADIUS - 2.0);
            int x = Mth.floor(getX() + Math.cos(ang) * r), z = Mth.floor(getZ() + Math.sin(ang) * r);
            BlockPos base = WorldHelper.trunkBaseAt(level, x, z);
            if (base != null && Math.abs(base.getY() - getY()) < 8 && !trees.contains(base)) {
                trees.add(base);
                if (trees.size() >= 16) break;
            }
        }
    }

    @Nullable
    private BlockPos chooseTree(LivingEntity target, @Nullable BlockPos exclude) {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        // prefer trees from which an ambush is possible (hide spot within ambush range); fall back to farther ones
        for (int pass = 0; pass < 2 && best == null; pass++) {
        double maxDp = pass == 0 ? AMBUSH_RANGE - 2.0 : 28.0;
        for (BlockPos t : trees) {
            if (t.equals(exclude)) continue;
            double dp = Math.sqrt(t.distToCenterSqr(target.position()));
            if (dp < 7.0 || dp > maxDp) continue;
            double db = Math.sqrt(t.distToCenterSqr(position()));
            double score = db + Math.abs(dp - 14.0) * 0.6;
            if (score < bestScore) {
                bestScore = score;
                best = t;
            }
        }
        }
        return best;
    }

    // ---------------------------------------------------------------- water & arrows

    private boolean isInDeepWater(ServerLevel level) {
        return isInWater() && (isUnderWater() || level.getFluidState(blockPosition().below()).is(FluidTags.WATER)
                || level.getFluidState(blockPosition().above()).is(FluidTags.WATER));
    }

    private void tickDrowning(ServerLevel level) {
        if (state != State.DROWNING) {
            setState(State.DROWNING);
            dashDir = null;
            drownTicks = 0;
        }
        setFrozen(false);
        getNavigation().stop();
        setAction(PieceAction.STUNNED);
        Vec3 v = getDeltaMovement();
        // cannot swim: sinks like a stone
        setDeltaMovement(v.x * 0.6, Math.min(v.y, 0.0) - 0.05, v.z * 0.6);
        drownTicks++;
        if (drownTicks % 4 == 0) {
            level.sendParticles(ParticleTypes.BUBBLE, getX(), getY() + 1.2, getZ(), 6, 0.4, 0.5, 0.4, 0.05);
        }
        if (drownTicks % 10 == 0) {
            hurtServer(level, damageSources().drown(), 4.0F);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        Entity direct = source.getDirectEntity();
        if (hurt && isAlive() && direct instanceof AbstractArrow arrow) {
            Entity shooter = source.getEntity();
            Vec3 from = shooter != null ? shooter.position() : arrow.position().subtract(arrow.getDeltaMovement());
            Vec3 dir = WorldHelper.horizontalDir(from, position());
            if (dir == Vec3.ZERO) dir = WorldHelper.horizontalDir(Vec3.ZERO, arrow.getDeltaMovement().reverse()).reverse();
            if (dir == Vec3.ZERO) dir = new Vec3(1, 0, 0);
            dashDir = null;
            getNavigation().stop();
            setDeltaMovement(dir.x * ARROW_KNOCK_HORIZONTAL, ARROW_KNOCK_UP, dir.z * ARROW_KNOCK_HORIZONTAL);
            hurtMarked = true;
            needsSync = true;
            stunTicks = ARROW_STUN_TICKS;
            setState(State.STUNNED);
            setAction(PieceAction.STUNNED);
            ambushCooldown = Math.max(ambushCooldown, 60);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_HIT, SoundSource.HOSTILE, 1.4F, 1.3F);
        }
        return hurt;
    }

    /** Arrow knockback must not be reduced. */
    @Override
    public void knockback(double strength, double x, double z) {
        if (stunTicks > 0 && state == State.STUNNED) return; // keep the arrow launch velocity
        super.knockback(strength, x, z);
    }
}
