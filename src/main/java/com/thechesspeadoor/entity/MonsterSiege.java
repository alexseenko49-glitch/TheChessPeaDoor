package com.thechesspeadoor.entity;

import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.story.NightDirector;
import com.thechesspeadoor.story.StoryMemory;
import com.thechesspeadoor.util.SoundHelper;
import com.thechesspeadoor.util.WorldHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Night 8 siege AI of the Chess Monster (ARCHITECTURE.md section 12), driven from
 * {@link ChessMonsterEntity#customServerAiStep}. States:
 * <ol>
 *   <li>APPROACH (phase HUNTING): chases the player while reachable; otherwise picks an opening (window /
 *       doorway / glass it can smash) near the player with a free wall column below it outside;</li>
 *   <li>TO_WALL: walks to the foot of that column;</li>
 *   <li>CLIMB (CLIMBING): climbs straight up the wall (gravity off); a block in the column stops it;</li>
 *   <li>REACH (REACHING): clings below the opening and pushes both arms in ({@link MonsterArmEntity});</li>
 *   <li>DROP (FALLING): both arms beaten / pushed out: lets go; from a base &gt; 70 blocks high it lands
 *       UNCONSCIOUS and stays until the player comes close or noon.</li>
 * </ol>
 */
final class MonsterSiege {
    /** Above this many blocks the fall knocks the monster out; it also decides 1 or 3 shadow queens. */
    static final int HIGH_BASE = 70;
    private static final double CLIMB_SPEED = 0.2;
    private static final int QUEEN_COOLDOWN = 600;

    private enum State { APPROACH, TO_WALL, CLIMB, REACH, DROP, KNOCKED_OUT }

    private final ChessMonsterEntity m;
    private State state = State.APPROACH;
    private int stateTicks;
    private int cooldown;
    private int queenCooldown;
    /** Learned base height (night 7 scout), or -1. */
    private final int learnedHeight;
    @Nullable
    private BlockPos opening;
    private Direction outward = Direction.NORTH;
    private int groundY;
    private boolean glass;
    private boolean knockout;
    private int farTicks;
    @Nullable
    private MonsterArmEntity left;
    @Nullable
    private MonsterArmEntity right;
    private final Set<Long> badOpenings = new HashSet<>();

    MonsterSiege(ChessMonsterEntity monster, int learnedHeight) {
        this.m = monster;
        this.learnedHeight = learnedHeight;
    }

    boolean isKnockedOut() {
        return state == State.KNOCKED_OUT;
    }

    private void setState(State s, MonsterPhase phase) {
        state = s;
        stateTicks = 0;
        m.setPhase(phase);
    }

    void tick(ServerLevel level, ServerPlayer p) {
        stateTicks++;
        if (cooldown > 0) cooldown--;
        if (queenCooldown > 0) queenCooldown--;
        switch (state) {
            case APPROACH -> tickApproach(level, p);
            case TO_WALL -> tickToWall(level, p);
            case CLIMB -> tickClimb(level, p);
            case REACH -> tickReach(level, p);
            case DROP -> tickDrop(level, p);
            case KNOCKED_OUT -> tickKnockedOut(level, p);
        }
    }

    // ---------------------------------------------------------------- approach

    private void tickApproach(ServerLevel level, ServerPlayer p) {
        m.setNoGravity(false);
        if (m.getPhase() != MonsterPhase.HUNTING) m.setPhase(MonsterPhase.HUNTING);
        m.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (stateTicks % 10 == 1) {
            Path path = m.getNavigation().createPath(p, 1);
            boolean reachable = path != null && path.canReach() && Math.abs(p.getY() - m.getY()) < 4.0;
            if (reachable) {
                m.getNavigation().moveTo(path, ChessMonsterEntity.SPEED_HUNT);
            } else if (cooldown == 0) {
                if (!planOpening(level, p)) {
                    cooldown = 60;
                    // circle the base below the player
                    m.getNavigation().moveTo(p.getX(), m.getY(), p.getZ(), ChessMonsterEntity.SPEED_HUNT);
                }
            }
        }
        m.tryAttack(level, p);
    }

    private boolean planOpening(ServerLevel level, ServerPlayer p) {
        Opening o = findOpening(level, p);
        if (o == null) return false;
        opening = o.pos;
        outward = o.out;
        groundY = o.groundY;
        glass = o.glass;
        setState(State.TO_WALL, MonsterPhase.HUNTING);
        return true;
    }

    private BlockPos column() {
        return opening.relative(outward);
    }

    private void tickToWall(ServerLevel level, ServerPlayer p) {
        if (opening == null) {
            setState(State.APPROACH, MonsterPhase.HUNTING);
            return;
        }
        BlockPos col = column();
        double tx = col.getX() + 0.5, tz = col.getZ() + 0.5;
        if (stateTicks % 20 == 1) m.getNavigation().moveTo(tx, groundY + 1, tz, ChessMonsterEntity.SPEED_HUNT);
        double dx = tx - m.getX(), dz = tz - m.getZ();
        if (dx * dx + dz * dz < 1.0 && Math.abs(m.getY() - (groundY + 1)) < 2.5) {
            m.getNavigation().stop();
            m.setPos(tx, Math.max(m.getY(), groundY + 1), tz);
            m.setNoGravity(true);
            faceWall();
            setState(State.CLIMB, MonsterPhase.CLIMBING);
            SoundHelper.playTo(p, ModSounds.MONSTER_STING, SoundSource.HOSTILE, m.getX(), m.getY(), m.getZ(), 1.0F, 0.9F);
            return;
        }
        if (stateTicks > 400) {
            markBad();
            setState(State.APPROACH, MonsterPhase.HUNTING);
            cooldown = 40;
        }
        m.tryAttack(level, p);
    }

    private void faceWall() {
        float yaw = outward.getOpposite().toYRot();
        m.setYRot(yaw);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
    }

    // ---------------------------------------------------------------- climb

    private void tickClimb(ServerLevel level, ServerPlayer p) {
        if (opening == null) {
            drop(false);
            return;
        }
        BlockPos col = column();
        double tx = col.getX() + 0.5, tz = col.getZ() + 0.5;
        double targetY = opening.getY() - 1;
        faceWall();
        m.getNavigation().stop();
        BlockPos head = BlockPos.containing(tx, m.getY() + 2.05, tz);
        boolean blockedAbove = !level.getBlockState(head).getCollisionShape(level, head).isEmpty() && m.getY() + 2.05 < targetY + 2.0;
        if (blockedAbove || !openingUsable(level)) {
            // a block in the climbing column (or the opening was closed): give up on this spot
            markBad();
            drop(false);
            return;
        }
        if (m.getY() >= targetY - 0.02) {
            m.setPos(tx, targetY, tz);
            m.setDeltaMovement(Vec3.ZERO);
            startReaching(level, p);
            return;
        }
        double step = Math.min(CLIMB_SPEED, targetY - m.getY());
        m.setPos(tx, m.getY(), tz);
        m.setDeltaMovement(0.0, step, 0.0);
        if (stateTicks % 14 == 0) {
            level.playSound(null, m.getX(), m.getY() + 1.0, m.getZ(), ModSounds.MONSTER_CLIMB, SoundSource.HOSTILE, 1.4F,
                    0.9F + m.getRandom().nextFloat() * 0.2F);
            BlockPos wall = col.relative(outward.getOpposite()).atY(Mth.floor(m.getY() + 1.0));
            BlockState ws = level.getBlockState(wall);
            if (!ws.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ws), wall.getX() + 0.5, wall.getY() + 0.5,
                        wall.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
            }
        }
        if (stateTicks > 20 * 60) {
            markBad();
            drop(false);
        }
    }

    /** The opening is still free (or still smashable glass). */
    private boolean openingUsable(ServerLevel level) {
        BlockState s = level.getBlockState(opening);
        return s.getCollisionShape(level, opening).isEmpty() || (glass && isGlass(s));
    }

    // ---------------------------------------------------------------- reach

    private void startReaching(ServerLevel level, ServerPlayer p) {
        BlockState s = level.getBlockState(opening);
        if (glass && isGlass(s)) {
            level.destroyBlock(opening, false, m);
        }
        glass = false;
        if (!level.getBlockState(opening).getCollisionShape(level, opening).isEmpty()) {
            markBad();
            drop(false);
            return;
        }
        setState(State.REACH, MonsterPhase.REACHING);
        left = MonsterArmEntity.spawn(level, m, opening, outward, true, p);
        right = MonsterArmEntity.spawn(level, m, opening, outward, false, p);
        farTicks = 0;
        level.playSound(null, m.getX(), m.getY() + 2.0, m.getZ(), ModSounds.MONSTER_SCREAM, SoundSource.HOSTILE, 2.0F, 1.4F);
    }

    private void tickReach(ServerLevel level, ServerPlayer p) {
        BlockPos col = column();
        m.setNoGravity(true);
        m.setPos(col.getX() + 0.5, opening.getY() - 1, col.getZ() + 0.5);
        m.setDeltaMovement(Vec3.ZERO);
        m.getNavigation().stop();
        faceWall();
        m.getLookControl().setLookAt(p, 10.0F, 10.0F);
        boolean leftGone = left == null || left.isRemoved();
        boolean rightGone = right == null || right.isRemoved();
        if (p.distanceToSqr(Vec3.atCenterOf(opening)) > 10.0 * 10.0) {
            farTicks++;
        } else {
            farTicks = 0;
        }
        if (leftGone && rightGone) {
            boolean beatenL = left != null && left.isBeaten();
            boolean beatenR = right != null && right.isBeaten();
            if (beatenL && beatenR) {
                int fall = opening.getY() - groundY;
                drop(fall > HIGH_BASE);
                cooldown = 300;
            } else {
                // pushed out (a block in the opening) or the player went away: try another opening
                if ((left != null && left.isPushedOut()) || (right != null && right.isPushedOut())) markBad();
                drop(false);
                cooldown = 60;
            }
            return;
        }
        if (farTicks > 200 || !level.getBlockState(opening).getCollisionShape(level, opening).isEmpty()) {
            // the arms retract by themselves when the phase changes
            if (!level.getBlockState(opening).getCollisionShape(level, opening).isEmpty()) markBad();
            drop(false);
            cooldown = 60;
        }
    }

    // ---------------------------------------------------------------- drop / knock-out

    private void drop(boolean knockout) {
        this.knockout = knockout;
        m.setNoGravity(false);
        setState(State.DROP, MonsterPhase.FALLING);
        if (knockout) {
            m.level().playSound(null, m.getX(), m.getY() + 1.5, m.getZ(), ModSounds.MONSTER_SCREAM, SoundSource.HOSTILE, 3.0F, 0.6F);
        }
    }

    private void tickDrop(ServerLevel level, ServerPlayer p) {
        m.getNavigation().stop();
        if (stateTicks > 3 && (m.onGround() || m.isInWater() || stateTicks > 20 * 20)) {
            level.playSound(null, m.getX(), m.getY(), m.getZ(), ModSounds.MONSTER_FALL, SoundSource.HOSTILE, knockout ? 3.0F : 1.5F, 1.0F);
            WorldHelper.floorCrack(level, m.blockPosition(), knockout ? 1.2 : 0.6, knockout ? 30 : 10);
            if (knockout) {
                setState(State.KNOCKED_OUT, MonsterPhase.UNCONSCIOUS);
                StoryMemory.update(p, StoryMemory::knockedOut);
            } else {
                setState(State.APPROACH, MonsterPhase.HUNTING);
            }
        }
    }

    private void tickKnockedOut(ServerLevel level, ServerPlayer p) {
        m.getNavigation().stop();
        Vec3 v = m.getDeltaMovement();
        m.setDeltaMovement(0.0, v.y, 0.0);
        if (stateTicks % 40 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, m.getX(), m.getY() + 0.4, m.getZ(), 3, 0.6, 0.1, 0.6, 0.0);
        }
        long tod = Math.floorMod(level.getDayTime(), 24000L);
        boolean noon = tod >= 6000L && tod < NightDirector.NIGHT_START;
        if (m.distanceToSqr(p) < 5.0 * 5.0 || noon) {
            // wakes up and is gone in a blink
            m.level().playSound(null, m.getX(), m.getY(), m.getZ(), ModSounds.MONSTER_FLEE, SoundSource.HOSTILE, 1.5F, 0.7F);
            m.vanish();
        }
    }

    // ---------------------------------------------------------------- damage

    /** Called when the target player hurts the monster: a sword hit summons queens from the shadows. */
    void onHurtByPlayer(ServerLevel level, ServerPlayer p) {
        if (queenCooldown > 0 || state == State.KNOCKED_OUT) return;
        if (!p.getMainHandItem().is(ItemTags.SWORDS)) return;
        queenCooldown = QUEEN_COOLDOWN;
        int height = learnedHeight >= 0 ? learnedHeight : opening != null ? opening.getY() - groundY : 0;
        int count = height > HIGH_BASE ? 1 : 3;
        NightDirector.summonShadowQueens(m, p, count);
    }

    void onRemoved() {
        if (left != null && !left.isRemoved()) left.discard();
        if (right != null && !right.isRemoved()) right.discard();
    }

    // ---------------------------------------------------------------- openings

    private record Opening(BlockPos pos, Direction out, int groundY, boolean glass) {}

    private void markBad() {
        if (opening != null) badOpenings.add(opening.asLong());
    }

    static boolean isGlass(BlockState s) {
        return s.is(BlockTags.IMPERMEABLE) || (s.getBlock() instanceof IronBarsBlock && !s.is(Blocks.IRON_BARS));
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty();
    }

    /** Best window / doorway / glass pane next to the player with a free climbing column outside. */
    @Nullable
    private Opening findOpening(ServerLevel level, ServerPlayer p) {
        BlockPos pp = p.blockPosition();
        Opening best = null;
        double bestScore = Double.MAX_VALUE;
        BlockPos.MutableBlockPos o = new BlockPos.MutableBlockPos();
        for (int dy = -1; dy <= 2; dy++) {
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    o.set(pp.getX() + dx, pp.getY() + dy, pp.getZ() + dz);
                    if (!level.hasChunkAt(o) || badOpenings.contains(o.asLong())) continue;
                    BlockState os = level.getBlockState(o);
                    boolean isFree = os.getCollisionShape(level, o).isEmpty() && os.getFluidState().isEmpty();
                    boolean isGlass = !isFree && isGlass(os);
                    if (!isFree && !isGlass) continue;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        Opening c = checkOpening(level, o.immutable(), d, isGlass, p);
                        if (c == null) continue;
                        double score = Math.sqrt(o.distSqr(pp)) + (isGlass ? 2.5 : 0.0) + Math.abs(o.getY() - pp.getY()) * 0.5;
                        if (score < bestScore) {
                            bestScore = score;
                            best = c;
                        }
                    }
                }
            }
        }
        return best;
    }

    @Nullable
    private static Opening checkOpening(ServerLevel level, BlockPos o, Direction d, boolean isGlass, ServerPlayer p) {
        // the player must be on the inner side
        Vec3 toPlayer = p.position().subtract(Vec3.atCenterOf(o));
        if (toPlayer.x * d.getStepX() + toPlayer.z * d.getStepZ() > -0.2) return null;
        BlockPos inner = o.relative(d.getOpposite());
        if (!free(level, inner)) return null;
        // a wall around the opening (left/right or above)
        boolean wall = !free(level, o.relative(d.getClockWise())) || !free(level, o.relative(d.getCounterClockWise()))
                || !free(level, o.above());
        if (!wall) return null;
        // open air outside
        BlockPos a = o.relative(d);
        if (!free(level, a) || !free(level, a.below()) || !free(level, a.relative(d)) || !free(level, a.relative(d, 2))) return null;
        if (!level.canSeeSky(a.relative(d)) && !level.canSeeSky(a.relative(d, 2))) return null;
        // climbing column: free from the ground up to the opening
        int minY = level.getMinY();
        int y = a.getY() - 1;
        BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos(a.getX(), y, a.getZ());
        while (y > minY) {
            c.setY(y);
            BlockState s = level.getBlockState(c);
            if (!s.getFluidState().isEmpty()) return null;
            if (!s.getCollisionShape(level, c).isEmpty()) break;
            y--;
        }
        if (y <= minY) return null;
        return new Opening(o, d, y, isGlass);
    }

    /** Debug text for /chesspeadoor status. */
    String describe() {
        return "siege=" + state + (opening != null ? " opening=" + opening.toShortString() + " out=" + outward + " ground=" + groundY : "")
                + (learnedHeight >= 0 ? " baseHeight=" + learnedHeight : "");
    }

    /** Called from the monster's tick: dark motes while it hangs on the wall. */
    void particles(ServerLevel level) {
        if ((state == State.CLIMB || state == State.REACH) && m.tickCount % 6 == 0) {
            level.sendParticles(ModParticles.VOID_MOTE, m.getX(), m.getY() + 1.0, m.getZ(), 1, 0.3, 0.6, 0.3, 0.0);
        }
    }
}
