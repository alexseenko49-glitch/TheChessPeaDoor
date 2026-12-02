package com.thechesspeadoor.entity;

import com.thechesspeadoor.config.ModConfig;
import com.thechesspeadoor.game.ChessGameManager;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.story.HorrorSync;
import com.thechesspeadoor.story.MonsterLines;
import com.thechesspeadoor.story.NightDirector;
import com.thechesspeadoor.story.NightEvent;
import com.thechesspeadoor.util.SoundHelper;
import com.thechesspeadoor.util.WorldHelper;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The Chess Monster. A thin humanoid, 3 blocks tall, with very long arms.
 *
 * RENDER CONTRACT (used by client renderers; keep these signatures stable):
 * <ul>
 *   <li>{@link #getPhase()} - current {@link MonsterPhase} (synced)</li>
 *   <li>{@link #getPhaseTicks()} - ticks since the phase last changed (works on both sides)</li>
 *   <li>{@link #getEmergeProgress(float)} - 0..1 while {@link MonsterPhase#EMERGING}, 1 otherwise</li>
 *   <li>{@link #getCountdown()} - 3,2,1 while {@link MonsterPhase#COUNTING}, else 0 (synced)</li>
 * </ul>
 *
 * <p>Server behaviour is a phase-driven state machine ({@link #customServerAiStep(ServerLevel)}); the
 * night director ({@link NightDirector}) spawns it and starts the stage-specific phase.
 */
public class ChessMonsterEntity extends Monster {
    public static final int EMERGE_DURATION_TICKS = 60;
    public static final int SCREAM_DURATION_TICKS = 60;
    /** Duration of {@link MonsterPhase#DEFEATED} before the monster dissolves. */
    public static final int DEFEATED_DURATION_TICKS = 60;
    /** One count ("1...", "2...", "3...") per second. */
    public static final int COUNT_INTERVAL_TICKS = 20;
    /** Night 5: how long the monster commands its pieces before sinking away. */
    public static final int COMMAND_DURATION_TICKS = 100;
    public static final int OFFER_TIMEOUT_TICKS = 60 * 20;
    public static final int WATCH_TIMEOUT_TICKS = 90 * 20;
    public static final int WATCH_STARE_TICKS = 60;
    public static final double WATCH_FLEE_DISTANCE = 9.0;
    public static final int HUNT_DURATION_TICKS = 3 * 60 * 20;
    public static final int BRILLIANT_DURATION_TICKS = 2 * 60 * 20;

    // Speed modifiers relative to MOVEMENT_SPEED 0.3: blocks/s ~= 44 * (0.3 * modifier)^2
    public static final double SPEED_STALK = 0.711;      // ~2 b/s
    public static final double SPEED_HUNT = 1.281;       // ~6.5 b/s
    public static final double SPEED_FRENZY = 1.508;     // ~9 b/s
    public static final double SPEED_BRILLIANT = 1.741;  // ~12 b/s
    public static final double SPEED_FLEE = 1.508;       // ~9 b/s

    private static final EntityDataAccessor<Byte> DATA_PHASE =
            SynchedEntityData.defineId(ChessMonsterEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_COUNTDOWN =
            SynchedEntityData.defineId(ChessMonsterEntity.class, EntityDataSerializers.BYTE);

    private int phaseStartTick;

    // ---- server-only state (never saved: event monsters are not saved at all)
    @Nullable
    private UUID targetId;
    private int stage;
    private boolean eventEntity;
    @Nullable
    private NightEvent event;
    private int stareTicks;
    private int attackCooldown;
    private int repathCooldown;
    private int musicDelayTicks = -1;
    private long musicStartTime = -1L;
    private int chaseDurationTicks;
    @Nullable
    private Vec3 fleeTarget;
    private boolean vanishing;
    private boolean freeGame;
    // ---- v2
    /** Night 7 secret ending: the lunge petrifies instead of hurting. */
    private boolean petrifyOnTouch;
    /** Night 8 siege AI, or null. */
    @Nullable
    private MonsterSiege siege;
    /** Phase to return to after a companion knight was thrown off. */
    private MonsterPhase phaseBeforePin = MonsterPhase.HUNTING;
    @Nullable
    private Entity pinner;
    private int pinDuration;
    private boolean traitorSaid;

    public static final int PETRIFY_DURATION_TICKS = 60;

    public ChessMonsterEntity(EntityType<? extends ChessMonsterEntity> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 4.0F);
        this.setPathfindingMalus(PathType.LAVA, -1.0F);
        this.setPathfindingMalus(PathType.DANGER_FIRE, 8.0F);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.ARMOR, 8.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) MonsterPhase.IDLE.ordinal());
        builder.define(DATA_COUNTDOWN, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PHASE.equals(accessor)) {
            this.phaseStartTick = this.tickCount;
        }
    }

    // ---------------------------------------------------------------- render contract

    public MonsterPhase getPhase() {
        return MonsterPhase.byId(this.entityData.get(DATA_PHASE));
    }

    /** Server side: change phase (resets {@link #getPhaseTicks()} on both sides). */
    public void setPhase(MonsterPhase phase) {
        if (getPhase() != phase) {
            this.entityData.set(DATA_PHASE, (byte) phase.ordinal());
        }
        this.phaseStartTick = this.tickCount;
        if (!level().isClientSide()) {
            ServerPlayer p = getTargetPlayer();
            if (p != null) HorrorSync.sync(p, false);
        }
    }

    public int getPhaseTicks() {
        return Math.max(0, this.tickCount - this.phaseStartTick);
    }

    public float getEmergeProgress(float partialTick) {
        if (getPhase() != MonsterPhase.EMERGING) {
            return 1.0F;
        }
        return Mth.clamp((getPhaseTicks() + partialTick) / EMERGE_DURATION_TICKS, 0.0F, 1.0F);
    }

    public int getCountdown() {
        return this.entityData.get(DATA_COUNTDOWN);
    }

    public void setCountdown(int value) {
        this.entityData.set(DATA_COUNTDOWN, (byte) value);
    }

    // ---------------------------------------------------------------- event wiring (server)

    /** Marks this monster as a story-event entity hunting/watching {@code target}. */
    public void setupEvent(@Nullable NightEvent event, ServerPlayer target, int stage) {
        this.event = event;
        this.targetId = target.getUUID();
        this.stage = stage;
        this.eventEntity = true;
    }

    @Nullable
    public NightEvent getEvent() {
        return event;
    }

    public boolean isEventEntity() {
        return eventEntity;
    }

    @Nullable
    public UUID getTargetId() {
        return targetId;
    }

    public int getStage() {
        return stage;
    }

    @Nullable
    public ServerPlayer getTargetPlayer() {
        if (targetId == null || !(level() instanceof ServerLevel sl)) return null;
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(targetId);
        return p != null && p.level() == level() ? p : null;
    }

    /** Ticks since the night-3 music started, or -1. */
    public long getMusicTicks() {
        return musicStartTime < 0 ? -1L : level().getGameTime() - musicStartTime;
    }

    // ---------------------------------------------------------------- phase entry points

    public void beginWatching() {
        stareTicks = 0;
        setPhase(MonsterPhase.WATCHING);
    }

    public void beginOffering() {
        setPhase(MonsterPhase.OFFERING);
        ServerPlayer p = getTargetPlayer();
        if (p != null) {
            SoundHelper.playTo(p, ModSounds.MONSTER_STING, SoundSource.HOSTILE, getX(), getY(), getZ(), 1.2F, 1.0F);
            MonsterLines.sayRaw(p, MonsterLines.offer());
        }
    }

    /** Starts a game immediately (command / free game with an idle monster). */
    public void beginPlaying(ServerPlayer p, boolean free) {
        this.targetId = p.getUUID();
        this.freeGame = free;
        setPhase(MonsterPhase.PLAYING);
        ChessGameManager.start(p, this);
    }

    public void beginStalking() {
        musicDelayTicks = 100 + random.nextInt(201); // 5..15 s
        musicStartTime = -1L;
        setPhase(MonsterPhase.STALKING);
    }

    public void beginScreaming() {
        setPhase(MonsterPhase.SCREAMING);
        ServerPlayer p = getTargetPlayer();
        level().playSound(null, getX(), getY() + 2.5, getZ(), ModSounds.MONSTER_SCREAM, SoundSource.HOSTILE, 8.0F, 1.0F);
        if (p != null) {
            MonsterLines.say(p, MonsterLines.BRILLIANT);
            HorrorSync.sync(p, true);
        }
    }

    public void beginEmerging() {
        setPhase(MonsterPhase.EMERGING);
        getNavigation().stop();
        level().playSound(null, getX(), getY(), getZ(), ModSounds.MONSTER_EMERGE, SoundSource.HOSTILE, 2.5F, 1.0F);
    }

    /** Night 7 secret ending: rises through the floor, then lunges; touching the player petrifies it. */
    public void beginSecretLunge() {
        petrifyOnTouch = true;
        beginEmerging();
    }

    public boolean isPetrifyOnTouch() {
        return petrifyOnTouch;
    }

    private void beginPetrifying(ServerPlayer p) {
        if (getPhase() == MonsterPhase.PETRIFYING) return;
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        setPhase(MonsterPhase.PETRIFYING);
        MonsterLines.say(p, MonsterLines.PETRIFY);
        level().playSound(null, getX(), getY() + 1.5, getZ(), ModSounds.MONSTER_PETRIFY, SoundSource.HOSTILE, 3.0F, 1.0F);
        HorrorSync.sync(p, true);
    }

    /** Night 8: siege the player's base ({@code learnedHeight} = scout-learned base height or -1). */
    public void beginSiege(int learnedHeight) {
        siege = new MonsterSiege(this, learnedHeight);
        setPhase(MonsterPhase.HUNTING);
    }

    public boolean isSieging() {
        return siege != null;
    }

    public boolean isKnockedOut() {
        return getPhase() == MonsterPhase.UNCONSCIOUS;
    }

    /** A freed companion knight jumped on the monster (PINNED until it throws the knight off). */
    public boolean beginPinned(Entity knight) {
        if (!canBePinned()) return false;
        phaseBeforePin = getPhase();
        pinner = knight;
        pinDuration = 60 + random.nextInt(60);
        getNavigation().stop();
        setPhase(MonsterPhase.PINNED);
        return true;
    }

    /** Phases in which a knight can pounce on the monster (it stands on the ground, not in a game). */
    public boolean canBePinned() {
        if (!onGround() || vanishing || isRemoved()) return false;
        return switch (getPhase()) {
            case IDLE, WATCHING, HUNTING, STALKING, FRENZY, BRILLIANT, COMMANDING, COUNTING -> true;
            default -> false;
        };
    }

    private void tickPinned(ServerLevel level) {
        holdStill();
        // thrashing
        float jitter = (random.nextFloat() - 0.5F) * 50.0F;
        setYRot(getYRot() + jitter * 0.3F);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot() + jitter);
        if (getPhaseTicks() % 10 == 0) {
            level.playSound(null, getX(), getY() + 2.0, getZ(), ModSounds.MONSTER_HURT, SoundSource.HOSTILE, 1.5F, 0.7F + random.nextFloat() * 0.3F);
        }
        Entity rider = pinner;
        boolean riding = rider != null && rider.isAlive() && rider.getVehicle() == this;
        if (!riding || getPhaseTicks() >= pinDuration) {
            if (riding) {
                rider.stopRiding();
                Vec3 dir = Vec3.directionFromRotation(0, getYRot() + 180.0F + (random.nextFloat() - 0.5F) * 90.0F);
                rider.setDeltaMovement(dir.x * 0.9, 0.55, dir.z * 0.9);
                rider.hurtMarked = true;
                if (rider instanceof com.thechesspeadoor.entity.companion.CompanionKnightEntity knight) knight.onThrownOff();
                level.playSound(null, getX(), getY() + 2.0, getZ(), ModSounds.MONSTER_SCREAM, SoundSource.HOSTILE, 2.0F, 1.3F);
            }
            pinner = null;
            MonsterPhase back = phaseBeforePin == MonsterPhase.PINNED ? MonsterPhase.HUNTING : phaseBeforePin;
            if (back.isChase()) {
                startHunting(back, Math.max(20 * 30, chaseDurationTicks - 20 * 10));
            } else {
                setPhase(back);
            }
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPhase() == MonsterPhase.PINNED || super.canAddPassenger(passenger);
    }

    public void beginDefeated() {
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        setPhase(MonsterPhase.DEFEATED);
    }

    public void startHunting(MonsterPhase chasePhase, int durationTicks) {
        chaseDurationTicks = durationTicks;
        attackCooldown = 20;
        repathCooldown = 0;
        setPhase(chasePhase);
    }

    /** Runs away from the target and vanishes after a few seconds. */
    public void startFleeing() {
        if (getPhase() == MonsterPhase.FLEEING || vanishing) return;
        boolean wasPlaying = getPhase() == MonsterPhase.PLAYING;
        fleeTarget = null;
        setCountdown(0);
        setPhase(MonsterPhase.FLEEING);
        if (wasPlaying && targetId != null) {
            ChessGameManager.abort(targetId, "chess.thechesspeadoor.reason.monster_gone");
        }
        level().playSound(null, getX(), getY() + 1.5, getZ(), ModSounds.MONSTER_FLEE, SoundSource.HOSTILE, 1.5F, 1.0F);
        stopMusicIfOwner(60);
    }

    /** Disappears in a burst of void motes (dawn, end of a sighting, end of a chase). */
    public void vanish() {
        if (vanishing || isRemoved()) return;
        vanishing = true;
        if (level() instanceof ServerLevel sl) {
            WorldHelper.particles(sl, ModParticles.VOID_MOTE, this, 60, 0.05);
        }
        stopMusicIfOwner(60);
        if (getPhase() == MonsterPhase.PLAYING && targetId != null) {
            ChessGameManager.abort(targetId, "chess.thechesspeadoor.reason.monster_gone");
        }
        NightDirector.onMonsterGone(this);
        discard();
        ServerPlayer p = getTargetPlayer();
        if (p != null) HorrorSync.sync(p, false);
    }

    private void stopMusicIfOwner(int fadeTicks) {
        if (musicStartTime >= 0) {
            musicStartTime = -1L;
            ServerPlayer p = getTargetPlayer();
            if (p != null) NightDirector.sendMusic(p, false, fadeTicks);
        }
    }

    // ---------------------------------------------------------------- chess callbacks

    public boolean acceptOffer(ServerPlayer p) {
        if (getPhase() != MonsterPhase.OFFERING || !p.getUUID().equals(targetId)) return false;
        setPhase(MonsterPhase.PLAYING);
        ChessGameManager.start(p, this);
        return true;
    }

    public boolean declineOffer(ServerPlayer p) {
        if (getPhase() != MonsterPhase.OFFERING || !p.getUUID().equals(targetId)) return false;
        startCounting();
        return true;
    }

    /** Called by {@link ChessGameManager} when the game with this monster ends. */
    public void onChessFinished(@Nullable ServerPlayer p, ChessGameManager.Outcome outcome) {
        if (getPhase() != MonsterPhase.PLAYING) return;
        switch (outcome) {
            case PLAYER_WIN -> {
                if (p != null) MonsterLines.say(p, MonsterLines.WIN);
                startFleeing();
            }
            case DRAW -> {
                if (p != null) MonsterLines.say(p, MonsterLines.DRAW);
                startFleeing();
            }
            case PLAYER_LOSS -> startCounting();
            case ABORTED -> startFleeing();
        }
    }

    private void startCounting() {
        setCountdown(3);
        setPhase(MonsterPhase.COUNTING);
        getNavigation().stop();
    }

    // ---------------------------------------------------------------- interaction & damage

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        MonsterPhase phase = getPhase();
        if (phase != MonsterPhase.OFFERING && phase != MonsterPhase.PLAYING && phase != MonsterPhase.IDLE) {
            return super.mobInteract(player, hand);
        }
        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        switch (phase) {
            case OFFERING -> {
                return acceptOffer(sp) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
            }
            case PLAYING -> {
                if (sp.getUUID().equals(targetId) && ChessGameManager.reopen(sp)) return InteractionResult.SUCCESS_SERVER;
                return InteractionResult.PASS;
            }
            default -> {
                // an idle monster (spawn egg / summon) offers a free game to whoever touches it
                if (ChessGameManager.isInGame(sp)) return InteractionResult.PASS;
                beginPlaying(sp, true);
                return InteractionResult.SUCCESS_SERVER;
            }
        }
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(level, source);
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)) {
            return true;
        }
        MonsterPhase phase = getPhase();
        if (phase == MonsterPhase.EMERGING || phase == MonsterPhase.DEFEATED || phase == MonsterPhase.PETRIFYING || vanishing) return true;
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypass && amount >= getHealth()) {
            amount = Math.max(0.0F, getHealth() - 1.0F);
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && !bypass && isAlive()) {
            Entity attacker = source.getEntity();
            MonsterPhase phase = getPhase();
            if (attacker instanceof ServerPlayer sp && sp.getUUID().equals(targetId)) {
                if (siege != null && source.getDirectEntity() == sp) siege.onHurtByPlayer(level, sp);
                if (phase == MonsterPhase.OFFERING) {
                    startCounting();
                } else if (phase == MonsterPhase.PLAYING) {
                    ChessGameManager.forfeit(sp, "chess.thechesspeadoor.reason.attacked");
                }
            }
            if (getHealth() <= getMaxHealth() * 0.25F && getPhase() != MonsterPhase.FLEEING
                    && getPhase() != MonsterPhase.DEFEATED && getPhase() != MonsterPhase.PETRIFYING) {
                startFleeing();
            }
        }
        return hurt;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return getPhase() == MonsterPhase.IDLE;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !eventEntity && super.removeWhenFarAway(distSqr);
    }

    @Override
    public boolean requiresCustomPersistence() {
        return eventEntity || super.requiresCustomPersistence();
    }

    @Override
    public boolean shouldBeSaved() {
        return !eventEntity && super.shouldBeSaved();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        MonsterPhase phase = getPhase();
        return phase == MonsterPhase.PLAYING || phase == MonsterPhase.COUNTING || phase == MonsterPhase.SCREAMING
                ? null : ModSounds.MONSTER_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MONSTER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MONSTER_DEATH;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide()) {
            if (getPhase() == MonsterPhase.PLAYING && targetId != null) {
                ChessGameManager.abort(targetId, "chess.thechesspeadoor.reason.monster_gone");
            }
            if (musicStartTime >= 0) stopMusicIfOwner(40);
            if (siege != null) siege.onRemoved();
            NightDirector.onMonsterGone(this);
        }
        super.remove(reason);
    }

    // ---------------------------------------------------------------- AI

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (vanishing) return;
        if (attackCooldown > 0) attackCooldown--;
        ServerPlayer target = getTargetPlayer();
        MonsterPhase phase = getPhase();
        if (phase != MonsterPhase.IDLE && target == null) {
            // the target left / died / changed dimension
            if (phase == MonsterPhase.FLEEING) {
                if (getPhaseTicks() > 40) vanish();
            } else {
                vanish();
            }
            return;
        }
        if (target != null && !target.isAlive() && phase != MonsterPhase.DEFEATED && phase != MonsterPhase.UNCONSCIOUS) {
            vanish();
            return;
        }
        if (siege != null && target != null && phase != MonsterPhase.PINNED && phase != MonsterPhase.FLEEING
                && phase != MonsterPhase.DEFEATED) {
            siege.tick(level, target);
            return;
        }
        switch (phase) {
            case PINNED -> tickPinned(level);
            case PETRIFYING -> tickPetrifying(level, target);
            case IDLE -> tickIdle(level);
            case WATCHING -> tickWatching(target);
            case FLEEING -> tickFleeing(level, target);
            case OFFERING -> tickOffering(target);
            case PLAYING -> tickPlaying(target);
            case COUNTING -> tickCounting(level, target);
            case HUNTING, FRENZY, BRILLIANT -> tickChase(level, target, phase);
            case STALKING -> tickStalking(level, target);
            case SCREAMING -> tickScreaming(target);
            case EMERGING -> tickEmerging(level, target);
            case COMMANDING -> tickCommanding(level, target);
            case DEFEATED -> tickDefeated(level);
        }
    }

    void holdStill() {
        getNavigation().stop();
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
    }

    private void tickIdle(ServerLevel level) {
        if (tickCount % 10 == 0) {
            Player nearest = level.getNearestPlayer(this, 16.0);
            if (nearest != null && !nearest.isSpectator()) getLookControl().setLookAt(nearest, 10.0F, 10.0F);
        }
    }

    private void tickWatching(ServerPlayer p) {
        holdStill();
        getLookControl().setLookAt(p, 6.0F, 6.0F);
        double dist = distanceTo(p);
        if (WorldHelper.isLookingAt(p, this, 0.97)) {
            stareTicks++;
        } else if (stareTicks > 0) {
            stareTicks--;
        }
        if (dist < WATCH_FLEE_DISTANCE || stareTicks >= WATCH_STARE_TICKS || getPhaseTicks() >= WATCH_TIMEOUT_TICKS) {
            startFleeing();
        }
    }

    private void tickFleeing(ServerLevel level, @Nullable ServerPlayer p) {
        int t = getPhaseTicks();
        if (fleeTarget == null || (t % 20 == 0 && getNavigation().isDone())) {
            Vec3 away = p == null ? Vec3.directionFromRotation(0, getYRot()) : WorldHelper.horizontalDir(p.position(), position());
            if (away == Vec3.ZERO) away = new Vec3(1, 0, 0);
            double ang = Math.atan2(away.z, away.x) + (random.nextDouble() - 0.5) * 0.8;
            double tx = getX() + Math.cos(ang) * 40.0, tz = getZ() + Math.sin(ang) * 40.0;
            int ty = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
            fleeTarget = new Vec3(tx, ty, tz);
            getNavigation().moveTo(tx, ty, tz, SPEED_FLEE);
        }
        boolean farEnough = p == null || distanceTo(p) > 48.0;
        if (t >= 80 || (t >= 30 && farEnough) || (t >= 40 && getNavigation().isDone())) {
            vanish();
        }
    }

    private void tickOffering(ServerPlayer p) {
        holdStill();
        getLookControl().setLookAt(p, 10.0F, 10.0F);
        if (getPhaseTicks() >= OFFER_TIMEOUT_TICKS) {
            // ignored the invitation: counts as a loss
            startCounting();
        }
    }

    private void tickPlaying(ServerPlayer p) {
        holdStill();
        getLookControl().setLookAt(p.getX(), p.getEyeY() - 0.6, p.getZ(), 10.0F, 10.0F);
        if (getPhaseTicks() > 40 && !ChessGameManager.isInGame(p)) {
            // game ended without a callback (e.g. aborted by an admin)
            startFleeing();
        }
    }

    private void tickCounting(ServerLevel level, ServerPlayer p) {
        holdStill();
        getLookControl().setLookAt(p, 10.0F, 10.0F);
        int t = getPhaseTicks();
        if (t % COUNT_INTERVAL_TICKS == 0 && t < 3 * COUNT_INTERVAL_TICKS) {
            int spoken = t / COUNT_INTERVAL_TICKS + 1; // 1, 2, 3
            setCountdown(4 - spoken);                    // 3, 2, 1
            MonsterLines.say(p, spoken == 1 ? MonsterLines.COUNT_1 : spoken == 2 ? MonsterLines.COUNT_2 : MonsterLines.COUNT_3);
            level.playSound(null, getX(), getY() + 2.5, getZ(), ModSounds.MONSTER_COUNT, SoundSource.HOSTILE, 2.0F,
                    0.9F + 0.05F * spoken);
        } else if (t >= 3 * COUNT_INTERVAL_TICKS) {
            setCountdown(0);
            if (NightDirector.isNight(level) || !eventEntity || event == null || !event.nightBound) {
                SoundHelper.playTo(p, ModSounds.MONSTER_STING, SoundSource.HOSTILE, getX(), getY(), getZ(), 1.0F, 0.8F);
                startHunting(MonsterPhase.HUNTING, HUNT_DURATION_TICKS);
            } else {
                // daylight already: it does not hunt in the sun
                vanish();
            }
        }
    }

    private void tickChase(ServerLevel level, ServerPlayer p, MonsterPhase phase) {
        double speed = switch (phase) {
            case FRENZY -> SPEED_FRENZY;
            case BRILLIANT -> SPEED_BRILLIANT;
            default -> SPEED_HUNT;
        };
        getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (--repathCooldown <= 0) {
            repathCooldown = distanceTo(p) > 24.0 ? 10 : 4;
            if (!getNavigation().moveTo(p, speed)) {
                // unreachable (hiding indoors): circle closer anyway
                getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), speed);
            }
        }
        tryAttack(level, p);
        if (getPhaseTicks() >= chaseDurationTicks) {
            if (phase == MonsterPhase.FRENZY) stopMusicIfOwner(80);
            vanish();
        }
    }

    void tryAttack(ServerLevel level, ServerPlayer p) {
        if (attackCooldown > 0) return;
        double dx = p.getX() - getX(), dz = p.getZ() - getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        double dy = p.getY() - getY();
        if (petrifyOnTouch) {
            // secret ending: the touch does no damage - the monster turns to stone instead
            if (horiz <= 1.4 + p.getBbWidth() * 0.5 && dy > -1.5 && dy < 2.8) beginPetrifying(p);
            return;
        }
        // very long arms: generous reach
        if (horiz <= 2.6 + p.getBbWidth() * 0.5 && dy > -1.5 && dy < 2.8 && hasLineOfSight(p)) {
            swing(InteractionHand.MAIN_HAND);
            doHurtTarget(level, p);
            attackCooldown = 16;
        }
    }

    private void tickStalking(ServerLevel level, ServerPlayer p) {
        getLookControl().setLookAt(p, 10.0F, 10.0F);
        int t = getPhaseTicks();
        double dist = distanceTo(p);
        if (t % 10 == 0) {
            if (dist > 15.0) {
                getNavigation().moveTo(p, SPEED_STALK);
            } else if (dist < 10.0) {
                Vec3 away = WorldHelper.horizontalDir(p.position(), position());
                Vec3 to = position().add(away.scale(4.0));
                getNavigation().moveTo(to.x, to.y, to.z, SPEED_STALK);
            } else {
                getNavigation().stop();
            }
        }
        if (musicStartTime < 0 && musicDelayTicks >= 0 && t >= musicDelayTicks) {
            musicStartTime = level.getGameTime();
            NightDirector.sendMusic(p, true, 0);
        }
        if (musicStartTime >= 0 && level.getGameTime() - musicStartTime >= ModConfig.get().kocmocDropTicks()) {
            // the drop: sharp acceleration
            long started = musicStartTime;
            startHunting(MonsterPhase.FRENZY, ModConfig.get().kocmocChaseSeconds * 20);
            musicStartTime = started;
            level.playSound(null, getX(), getY() + 2.0, getZ(), ModSounds.MONSTER_STING, SoundSource.HOSTILE, 2.0F, 0.7F);
            HorrorSync.sync(p, true);
        }
    }

    private void tickScreaming(ServerPlayer p) {
        holdStill();
        getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (getPhaseTicks() >= SCREAM_DURATION_TICKS) {
            startHunting(MonsterPhase.BRILLIANT, BRILLIANT_DURATION_TICKS);
        }
    }

    private void tickEmerging(ServerLevel level, ServerPlayer p) {
        holdStill();
        getLookControl().setLookAt(p, 10.0F, 10.0F);
        int t = getPhaseTicks();
        if (t % 3 == 0) {
            WorldHelper.floorCrack(level, blockPosition(), 0.6, 12);
            level.sendParticles(ModParticles.VOID_MOTE, getX(), getY() + 0.3, getZ(), 4, 0.5, 0.2, 0.5, 0.02);
        }
        if (t >= EMERGE_DURATION_TICKS && petrifyOnTouch) {
            // night 7 secret ending: the final lunge
            SoundHelper.playTo(p, ModSounds.MONSTER_STING, SoundSource.HOSTILE, getX(), getY(), getZ(), 1.5F, 0.6F);
            startHunting(MonsterPhase.BRILLIANT, BRILLIANT_DURATION_TICKS);
            return;
        }
        if (t >= EMERGE_DURATION_TICKS) {
            setPhase(MonsterPhase.COMMANDING);
            MonsterLines.say(p, MonsterLines.CHECK);
            level.playSound(null, getX(), getY() + 2.5, getZ(), ModSounds.MONSTER_CHECK, SoundSource.HOSTILE, 4.0F, 1.0F);
            SoundHelper.playTo(p, ModSounds.CHESS_CHECK, SoundSource.HOSTILE, p.getX(), p.getY(), p.getZ(), 1.0F, 0.8F);
            HorrorSync.sync(p, true);
            NightDirector.summonPieces(this, p);
        }
    }

    private void tickCommanding(ServerLevel level, ServerPlayer p) {
        holdStill();
        getLookControl().setLookAt(p, 10.0F, 10.0F);
        int t = getPhaseTicks();
        if (t >= COMMAND_DURATION_TICKS - 20 && t % 2 == 0) {
            WorldHelper.floorCrack(level, blockPosition(), 0.5, 8);
        }
        if (t >= COMMAND_DURATION_TICKS) {
            level.playSound(null, getX(), getY(), getZ(), ModSounds.MONSTER_EMERGE, SoundSource.HOSTILE, 1.5F, 0.6F);
            vanish();
        }
    }

    private void tickPetrifying(ServerLevel level, @Nullable ServerPlayer p) {
        holdStill();
        setDeltaMovement(Vec3.ZERO);
        int t = getPhaseTicks();
        if (t % 4 == 0) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),
                    getX(), getY() + 1.5 * Math.min(1.0, t / (double) PETRIFY_DURATION_TICKS) + 0.2, getZ(), 6, 0.35, 0.4, 0.35, 0.05);
        }
        if (t >= PETRIFY_DURATION_TICKS) {
            NightDirector.onPetrified(this, p);
        }
    }

    /** The statue's hunch (0..1): 1 when the monster stands under a low ceiling. */
    public float computeHunch() {
        BlockPos head = blockPosition().above(2);
        return level().getBlockState(head).getCollisionShape(level(), head).isEmpty() ? 0.0F : 1.0F;
    }

    private void tickDefeated(ServerLevel level) {
        holdStill();
        if (getPhaseTicks() % 4 == 0) {
            WorldHelper.particles(level, ModParticles.VOID_MOTE, this, 3, 0.02);
        }
        if (getPhaseTicks() >= DEFEATED_DURATION_TICKS) {
            vanish();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount % 4 == 0 && getPhase() != MonsterPhase.IDLE && !vanishing
                && level() instanceof ServerLevel sl) {
            // glowing motes, forced so they are visible from far away in the dark (up to 512 blocks)
            sl.sendParticles(ModParticles.VOID_MOTE, true, true, getX(), getY() + 1.6, getZ(), 2, 0.35, 1.0, 0.35, 0.01);
        }
        if (!level().isClientSide() && level() instanceof ServerLevel sl && !vanishing) {
            if (siege != null) siege.particles(sl);
            if (eventEntity && !traitorSaid && tickCount % 20 == 0) checkTraitor(sl);
        }
    }

    /** Seeing a freed companion knight: "Ты?! Предатель..." (once per appearance). */
    private void checkTraitor(ServerLevel level) {
        ServerPlayer p = getTargetPlayer();
        if (p == null) return;
        for (com.thechesspeadoor.entity.companion.CompanionKnightEntity k : level.getEntitiesOfClass(
                com.thechesspeadoor.entity.companion.CompanionKnightEntity.class, getBoundingBox().inflate(16.0),
                k -> k.isAlive() && !k.getMood().isCaptive())) {
            if (hasLineOfSight(k)) {
                traitorSaid = true;
                MonsterLines.say(p, MonsterLines.TRAITOR);
                level.playSound(null, getX(), getY() + 2.0, getZ(), ModSounds.MONSTER_TRAITOR, SoundSource.HOSTILE, 2.0F, 1.0F);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- persistence

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        // event monsters are never saved; a saved (egg/summoned) monster always comes back IDLE
        output.putByte("ChessPhase", (byte) MonsterPhase.IDLE.ordinal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setPhase(MonsterPhase.byId(input.getByteOr("ChessPhase", (byte) 0)));
    }

    /** Debug/status helper. */
    public String describe() {
        return getPhase() + " t=" + getPhaseTicks() + " stage=" + stage + (freeGame ? " free" : "")
                + (siege != null ? " " + siege.describe() : "") + (petrifyOnTouch ? " secret" : "")
                + " hp=" + Mth.floor(getHealth()) + " at " + BlockPos.containing(position()).toShortString();
    }
}
