package com.thechesspeadoor.entity.boss;

import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.story.NightDirector;
import com.thechesspeadoor.util.WorldHelper;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * v5 Giant Chess Monster boss (ARCHITECTURE.md §36). Its waist is at ground level: the lower half of the body is
 * buried in the mines, only torso, head and arms rise above the surface. Entity position = the point on the ground
 * where its body comes out; it never walks (no gravity, no physics) - it sinks ({@link BossPhase#SINKING}) and
 * re-emerges ({@link BossPhase#EMERGING}) near the player when they get away.
 *
 * <p>Fight: a server-side state machine on {@link BossPhase}. Slams (shockwave r 5, soft-block breaking when mobGriefing
 * is on) leave the arm down for 3 s ({@link BossPhase#STAGGER}: the head hangs low - melee hits on the body and hits on
 * the hand do full damage); otherwise the body only takes 20 % (melee) and the head (projectiles above the shoulders)
 * 125 %. Sweep, grab-and-throw, roar (shake + a few pieces), summon (a piece wave; forced once at 50 % HP).
 * 60 head damage within 5 s also staggers it. Dying: sinks for 5 s, then drops its loot (rookite blocks, a statue) and
 * a lot of XP. Boss bar «Шахматный Монстр».
 *
 * <p>RENDER CONTRACT: {@link #getBossPhase()}, {@link #getPhaseTicks()}, {@link #getEmergeProgress(float)} (0..1, also
 * for SINKING / DYING), {@link #getActiveArm()} (0 = left, 1 = right: the arm of the current slam / sweep / grab /
 * stagger), {@link #getAimPoint()} (world position the active hand reaches for: slam impact point, grabbing hand, sweep
 * hand; {@code null} if none), {@link #isHolding()} (GRAB: a player is in the hand), {@link #SCALE}. Phase durations:
 * {@link #EMERGE_TICKS}, {@link #SINK_TICKS}, {@link #DEATH_TICKS}, {@link #SLAM_TICKS} (impact at {@link #SLAM_IMPACT}),
 * {@link #SWEEP_TICKS}, {@link #GRAB_TICKS}, {@link #ROAR_TICKS}, {@link #SUMMON_TICKS}, {@link #STAGGER_TICKS}.
 */
public class GiantChessMonsterEntity extends Monster {
    /** 12 × the 3-block monster = 36 blocks tall; ~18 blocks above ground. */
    public static final float SCALE = 12.0F;
    public static final int EMERGE_TICKS = 100;
    public static final int SINK_TICKS = 60;
    public static final int DEATH_TICKS = 100;
    public static final int SLAM_TICKS = 32;
    public static final int SLAM_LOCK = 14;
    public static final int SLAM_IMPACT = 24;
    public static final int SWEEP_TICKS = 30;
    public static final int SWEEP_START = 8;
    public static final int SWEEP_END = 22;
    public static final int GRAB_TICKS = 48;
    public static final int GRAB_CLOSE = 15;
    public static final int GRAB_THROW = 40;
    public static final int ROAR_TICKS = 60;
    public static final int SUMMON_TICKS = 60;
    public static final int STAGGER_TICKS = 60;
    /** Arms reach this far (horizontal, blocks). */
    public static final double REACH = 24.0;
    public static final double SHOCKWAVE_RADIUS = 5.0;
    /** Head zone: hits above this height over the ground count as head hits. */
    public static final double HEAD_HEIGHT = 12.5;
    /** XP points for each fighter when it is defeated (~ 30 levels from zero). */
    public static final int STORY_XP = 1400;

    private static final EntityDataAccessor<Byte> DATA_PHASE =
            SynchedEntityData.defineId(GiantChessMonsterEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_ARM =
            SynchedEntityData.defineId(GiantChessMonsterEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Vector3fc> DATA_AIM =
            SynchedEntityData.defineId(GiantChessMonsterEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Boolean> DATA_HOLDING =
            SynchedEntityData.defineId(GiantChessMonsterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final Vector3f NO_AIM = new Vector3f(0.0F, -10000.0F, 0.0F);

    /** Server: boss hand hit zones (vanilla interaction entities) -> their boss. */
    private static final Map<Interaction, GiantChessMonsterEntity> HANDS = new WeakHashMap<>();
    public static final String HAND_TAG = "thechesspeadoor_boss_hand";

    private int phaseStart;
    private final ServerBossEvent bossEvent = new ServerBossEvent(Component.translatable("entity.thechesspeadoor.giant_chess_monster"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    // ---- server-only fight state
    @Nullable
    private UUID targetId;
    @Nullable
    private UUID summonerId;
    private int cooldown = 60;
    private int farTicks;
    private int noPlayerTicks;
    private boolean halfWaveDone;
    @Nullable
    private Vec3 aim;
    @Nullable
    private Vec3 relocateTo;
    @Nullable
    private UUID heldId;
    private float recentHeadDamage;
    private int headDamageTick;
    private boolean staggerFromSlam;
    @Nullable
    private Interaction hand;
    private final List<UUID> summoned = new ArrayList<>();
    private final Set<UUID> fighters = new HashSet<>();

    public GiantChessMonsterEntity(EntityType<? extends GiantChessMonsterEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = true;
        this.xpReward = 0;
        this.bossEvent.setCreateWorldFog(true);
        this.bossEvent.setDarkenScreen(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, 20.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 128.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) BossPhase.EMERGING.ordinal());
        builder.define(DATA_ARM, (byte) 0);
        builder.define(DATA_AIM, NO_AIM);
        builder.define(DATA_HOLDING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PHASE.equals(accessor)) phaseStart = tickCount;
    }

    // ------------------------------------------------------------------ render contract

    public BossPhase getBossPhase() { return BossPhase.byId(this.entityData.get(DATA_PHASE)); }

    public void setBossPhase(BossPhase p) {
        if (getBossPhase() != p) this.entityData.set(DATA_PHASE, (byte) p.ordinal());
        phaseStart = tickCount;
    }

    public int getPhaseTicks() { return Math.max(0, tickCount - phaseStart); }

    /** 0 = fully underground, 1 = risen to the waist. */
    public float getEmergeProgress(float partial) {
        BossPhase p = getBossPhase();
        float t = getPhaseTicks() + partial;
        return switch (p) {
            case EMERGING -> Math.min(1.0F, t / EMERGE_TICKS);
            case DYING -> Math.max(0.0F, 1.0F - t / DEATH_TICKS);
            case SINKING -> Math.max(0.0F, 1.0F - t / SINK_TICKS);
            default -> 1.0F;
        };
    }

    /** 0 = left arm, 1 = right arm. */
    public int getActiveArm() {
        return this.entityData.get(DATA_ARM);
    }

    /** World position the active hand reaches for, or null. */
    @Nullable
    public Vec3 getAimPoint() {
        Vector3fc v = this.entityData.get(DATA_AIM);
        if (v.y() < -9000.0F || !Float.isFinite(v.x()) || !Float.isFinite(v.y()) || !Float.isFinite(v.z())) return null;
        return new Vec3(v.x(), v.y(), v.z());
    }

    public boolean isHolding() {
        return this.entityData.get(DATA_HOLDING);
    }

    // ------------------------------------------------------------------ setup

    /** The player this boss was raised for (night 12 / command): preferred target. */
    public void setSummoner(ServerPlayer p) {
        this.summonerId = p.getUUID();
        this.targetId = p.getUUID();
    }

    private void setAim(@Nullable Vec3 v) {
        this.aim = v;
        this.entityData.set(DATA_AIM, v == null ? NO_AIM : new Vector3f((float) v.x, (float) v.y, (float) v.z));
    }

    private void setArm(int arm) {
        this.entityData.set(DATA_ARM, (byte) arm);
    }

    // ------------------------------------------------------------------ physics: it is rooted in the ground

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity entity) {
        return isAlive() && getEmergeProgress(1.0F) > 0.5F;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(level, source);
        BossPhase p = getBossPhase();
        if (p == BossPhase.EMERGING && getPhaseTicks() < EMERGE_TICKS / 2 || p == BossPhase.SINKING || p == BossPhase.DYING) return true;
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FIRE)
                || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)
                || source.is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)) return true;
        Entity attacker = source.getEntity();
        if (attacker instanceof AbstractChessPieceEntity || attacker == this) return true;
        return super.isInvulnerableTo(level, source);
    }

    // ------------------------------------------------------------------ damage rules (weak point)

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return hurtBoss(level, source, amount, false);
    }

    /** {@code hand}: the hit landed on the hand hit zone while the arm is down. */
    public boolean hurtBoss(ServerLevel level, DamageSource source, float amount, boolean hand) {
        if (isInvulnerableTo(level, source)) return false;
        BossPhase phase = getBossPhase();
        Entity direct = source.getDirectEntity();
        boolean projectile = direct != null && direct != source.getEntity();
        Vec3 at = source.getSourcePosition();
        boolean headHit = projectile && at != null && at.y - getY() >= HEAD_HEIGHT;
        if (source.getEntity() instanceof ServerPlayer sp && heldId != null && heldId.equals(sp.getUUID())) {
            headHit = true; // in the hand, right in front of its face
        }
        float mult;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) mult = 1.0F;
        else if (hand) mult = 1.0F;
        else if (phase == BossPhase.STAGGER) mult = headHit ? 1.5F : 1.0F;
        else if (headHit) mult = 1.25F;
        else if (source.is(DamageTypeTags.IS_EXPLOSION)) mult = 0.5F;
        else mult = 0.2F;
        if (source.getEntity() instanceof ServerPlayer sp) fighters.add(sp.getUUID());
        boolean ok = super.hurtServer(level, source, amount * mult);
        if (ok) {
            if (projectile || hand) this.invulnerableTime = 0;
            if (headHit || hand) {
                level.sendParticles(ModParticles.CHESS_SHARD, at != null ? at.x : getX(), at != null ? at.y : getY() + 15,
                        at != null ? at.z : getZ(), 12, 0.4, 0.4, 0.4, 0.15);
                if (tickCount - headDamageTick > 100) recentHeadDamage = 0.0F;
                headDamageTick = tickCount;
                recentHeadDamage += amount * mult;
                if (heldId != null && headHit) releaseHeld(level, false);
                if (recentHeadDamage >= 60.0F && phase != BossPhase.STAGGER && isAlive()) {
                    recentHeadDamage = 0.0F;
                    staggerFromSlam = false;
                    startPhase(BossPhase.STAGGER);
                }
            }
            if (isAlive() && !halfWaveDone && getHealth() <= getMaxHealth() * 0.5F) {
                halfWaveDone = true;
                waveForced = true;
                cooldown = 0;
            }
        }
        return ok;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.BOSS_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.BOSS_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 4.0F;
    }

    // ------------------------------------------------------------------ boss bar

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    // ------------------------------------------------------------------ AI

    @Override
    protected void registerGoals() {
        // scripted fight, no goals
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        bossEvent.setProgress(getHealth() / getMaxHealth());
        setDeltaMovement(Vec3.ZERO);
        ServerPlayer target = updateTarget(level);
        if (target == null && getBossPhase() != BossPhase.EMERGING && getBossPhase() != BossPhase.SINKING) {
            if (++noPlayerTicks > 600) {
                // nobody left to fight: it goes back to the mines
                releaseHeld(level, false);
                discardWithSummons(level);
                return;
            }
        } else {
            noPlayerTicks = 0;
        }
        if (target != null) faceTowards(target, getBossPhase() == BossPhase.IDLE ? 4.0F : 1.5F);
        int t = getPhaseTicks();
        switch (getBossPhase()) {
            case EMERGING -> tickEmerging(level, t);
            case IDLE -> tickIdle(level, target);
            case SLAM_LEFT, SLAM_RIGHT -> tickSlam(level, target, t);
            case SWEEP -> tickSweep(level, t);
            case GRAB -> tickGrab(level, target, t);
            case ROAR -> tickRoar(level, target, t);
            case SUMMON -> tickSummon(level, target, t);
            case STAGGER -> tickStagger(level, t);
            case SINKING -> tickSinking(level, t);
            case DYING -> { }
        }
        if (tickCount % 20 == 0) {
            summoned.removeIf(id -> {
                Entity e = level.getEntity(id);
                return e == null || !e.isAlive();
            });
        }
    }

    @Nullable
    private ServerPlayer updateTarget(ServerLevel level) {
        ServerPlayer current = targetId == null ? null : level.getServer().getPlayerList().getPlayer(targetId);
        if (current != null && validTarget(level, current) && current.distanceToSqr(this) < 128 * 128) {
            if (tickCount % 40 != 0) return current;
        } else {
            current = null;
        }
        // prefer the summoner, else the nearest survival player
        ServerPlayer summoner = summonerId == null ? null : level.getServer().getPlayerList().getPlayer(summonerId);
        if (summoner != null && validTarget(level, summoner) && summoner.distanceToSqr(this) < 96 * 96) {
            targetId = summoner.getUUID();
            return summoner;
        }
        ServerPlayer best = current;
        double bestD = best == null ? 96 * 96 : best.distanceToSqr(this);
        for (ServerPlayer p : level.players()) {
            if (!validTarget(level, p)) continue;
            double d = p.distanceToSqr(this);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        targetId = best == null ? null : best.getUUID();
        return best;
    }

    private boolean validTarget(ServerLevel level, ServerPlayer p) {
        return p.isAlive() && p.level() == level && !p.isSpectator() && !p.isCreative();
    }

    private void faceTowards(Entity e, float maxStep) {
        float yaw = (float) (Mth.atan2(e.getZ() - getZ(), e.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float body = Mth.approachDegrees(getYRot(), yaw, maxStep);
        setYRot(body);
        setYBodyRot(body);
        setYHeadRot(Mth.approachDegrees(getYHeadRot(), yaw, maxStep * 2.0F));
        double dy = e.getEyeY() - (getY() + 16.0);
        double dh = Math.sqrt((e.getX() - getX()) * (e.getX() - getX()) + (e.getZ() - getZ()) * (e.getZ() - getZ()));
        setXRot(Mth.clamp((float) (-Mth.atan2(dy, dh) * Mth.RAD_TO_DEG), -60.0F, 60.0F));
    }

    private void startPhase(BossPhase p) {
        setBossPhase(p);
        if (p != BossPhase.STAGGER) removeHand();
        if (p == BossPhase.IDLE || p == BossPhase.ROAR || p == BossPhase.SUMMON || p == BossPhase.EMERGING) setAim(null);
    }

    private boolean extreme(ServerLevel level) {
        return com.thechesspeadoor.extreme.ExtremeMode.isOn(level);
    }

    private void tickEmerging(ServerLevel level, int t) {
        if (t == 0 || t % 20 == 1) {
            level.playSound(null, getX(), getY(), getZ(), t <= 1 ? ModSounds.BOSS_EMERGE : ModSounds.BOSS_ROAR, SoundSource.HOSTILE,
                    t <= 1 ? 6.0F : 2.0F, t <= 1 ? 1.0F : 0.5F);
            shake(level, 0.5F, 20, 48.0);
        }
        if (t % 3 == 0) debris(level, getX(), getY(), getZ(), 4.0, 30);
        if (t >= EMERGE_TICKS) {
            startPhase(BossPhase.ROAR);
        }
    }

    private void tickIdle(ServerLevel level, @Nullable ServerPlayer target) {
        if (target == null) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        double d = horizontalDist(target.position());
        if (d > REACH + 14.0 || Math.abs(target.getY() - getY()) > 30.0) farTicks += 20; else farTicks = 0;
        if (farTicks > 0 && (d > 48.0 || farTicks > 200)) {
            farTicks = 0;
            Vec3 spot = findEmergeSpot(level, target, 16.0, 22.0);
            if (spot != null) {
                relocateTo = spot;
                startPhase(BossPhase.SINKING);
                level.playSound(null, getX(), getY(), getZ(), ModSounds.BOSS_EMERGE, SoundSource.HOSTILE, 4.0F, 0.7F);
                return;
            }
        }
        if (waveForced) {
            // 50 % HP: a full piece wave
            waveForced = false;
            startPhase(BossPhase.SUMMON);
            return;
        }
        int roll = random.nextInt(100);
        if (d <= 9.0) {
            if (roll < 35) beginGrab(target);
            else if (roll < 70) beginSweep(target);
            else beginSlam(target);
        } else if (d <= REACH) {
            if (roll < 70) beginSlam(target);
            else if (roll < 85) beginSweep(target);
            else startPhase(random.nextBoolean() ? BossPhase.ROAR : BossPhase.SUMMON);
        } else {
            startPhase(roll < 55 ? BossPhase.ROAR : BossPhase.SUMMON);
        }
        cooldown = extreme(level) ? 10 + random.nextInt(15) : 25 + random.nextInt(30);
    }

    private boolean waveForced;

    private double horizontalDist(Vec3 p) {
        double dx = p.x - getX(), dz = p.z - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Which arm is closer to a point: right if it is on the boss's right side. */
    private int armToward(Vec3 p) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        // facing vector (-sin, cos); right vector (-cos, -sin)
        double rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        double dot = (p.x - getX()) * rx + (p.z - getZ()) * rz;
        return dot > 0 ? 1 : 0;
    }

    private Vec3 clampReach(Vec3 p) {
        double d = horizontalDist(p);
        if (d <= REACH) return p;
        double k = REACH / d;
        return new Vec3(getX() + (p.x - getX()) * k, p.y, getZ() + (p.z - getZ()) * k);
    }

    // ---- slam
    private void beginSlam(ServerPlayer target) {
        int arm = armToward(target.position());
        setArm(arm);
        setAim(clampReach(target.position()));
        startPhase(arm == 0 ? BossPhase.SLAM_LEFT : BossPhase.SLAM_RIGHT);
        level().playSound(null, getX(), getY() + 16, getZ(), ModSounds.BOSS_ROAR, SoundSource.HOSTILE, 2.5F, 1.3F);
    }

    private void tickSlam(ServerLevel level, @Nullable ServerPlayer target, int t) {
        if (t < SLAM_LOCK && target != null) setAim(clampReach(target.position()));
        if (t == SLAM_LOCK && aim != null) setAim(groundPoint(level, aim));
        if (t >= SLAM_LOCK && t < SLAM_IMPACT && aim != null && t % 2 == 0) {
            // telegraph: dust ring where the hand will land
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6.0 + t * 0.2;
                level.sendParticles(ParticleTypes.SMOKE, aim.x + Math.cos(a) * SHOCKWAVE_RADIUS, aim.y + 0.2,
                        aim.z + Math.sin(a) * SHOCKWAVE_RADIUS, 1, 0, 0.05, 0, 0.0);
            }
        }
        if (t == SLAM_IMPACT && aim != null) {
            shockwave(level, aim, SHOCKWAVE_RADIUS, extreme(level) ? 22.0F : 16.0F, 1.6, true);
        }
        if (t >= SLAM_TICKS) {
            staggerFromSlam = true;
            startPhase(BossPhase.STAGGER);
            spawnHand(level);
        }
    }

    // ---- sweep
    private Vec3 sweepStart;
    private Vec3 sweepEnd;

    private void beginSweep(ServerPlayer target) {
        int arm = armToward(target.position());
        setArm(arm);
        double d = Mth.clamp(horizontalDist(target.position()), 5.0, REACH - 2.0);
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double rx = -Mth.cos(yaw), rz = -Mth.sin(yaw); // its right-hand side
        double side = arm == 1 ? 1.0 : -1.0;
        // sweeps from its own side across the front to the other side
        sweepStart = new Vec3(getX() + (fx * 0.3 + rx * side) * d, target.getY(), getZ() + (fz * 0.3 + rz * side) * d);
        sweepEnd = new Vec3(getX() + (fx * 0.3 - rx * side) * d, target.getY(), getZ() + (fz * 0.3 - rz * side) * d);
        setAim(sweepStart);
        startPhase(BossPhase.SWEEP);
    }

    private final Set<UUID> sweepHit = new HashSet<>();

    private void tickSweep(ServerLevel level, int t) {
        if (sweepStart == null || sweepEnd == null) {
            startPhase(BossPhase.IDLE);
            return;
        }
        if (t == SWEEP_START) {
            sweepHit.clear();
            level.playSound(null, getX(), getY() + 5, getZ(), ModSounds.BOSS_SWEEP, SoundSource.HOSTILE, 4.0F, 1.0F);
        }
        if (t >= SWEEP_START && t <= SWEEP_END) {
            float k = (t - SWEEP_START) / (float) (SWEEP_END - SWEEP_START);
            // arc around the body (slerp-ish: interpolate the angle, keep the radius)
            double a0 = Math.atan2(sweepStart.z - getZ(), sweepStart.x - getX());
            double a1 = Math.atan2(sweepEnd.z - getZ(), sweepEnd.x - getX());
            double da = Mth.wrapDegrees((a1 - a0) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            double r = horizontalDist(sweepStart);
            double a = a0 + da * k;
            Vec3 hand = groundPoint(level, new Vec3(getX() + Math.cos(a) * r, sweepStart.y, getZ() + Math.sin(a) * r));
            setAim(hand);
            // the whole forearm hits: anything between 3 blocks from the body and the hand
            AABB box = new AABB(getX() - r - 2, hand.y - 1, getZ() - r - 2, getX() + r + 2, hand.y + 3.5, getZ() + r + 2);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, this::isVictim)) {
                if (sweepHit.contains(e.getUUID())) continue;
                double ea = Math.atan2(e.getZ() - getZ(), e.getX() - getX());
                double diff = Math.abs(Mth.wrapDegrees((ea - a) * Mth.RAD_TO_DEG));
                double ed = horizontalDist(e.position());
                if (diff < 14.0 && ed > 2.5 && ed < r + 2.5) {
                    sweepHit.add(e.getUUID());
                    e.hurtServer(level, damageSources().mobAttack(this), extreme(level) ? 18.0F : 13.0F);
                    double dir = Math.signum(da);
                    Vec3 push = new Vec3(-Math.sin(a) * dir, 0, Math.cos(a) * dir).scale(2.2);
                    knock(e, push, 0.7);
                }
            }
            if (t % 2 == 0) debris(level, hand.x, hand.y, hand.z, 1.5, 6);
        }
        if (t >= SWEEP_TICKS) startPhase(BossPhase.IDLE);
    }

    // ---- grab
    private void beginGrab(ServerPlayer target) {
        setArm(armToward(target.position()));
        setAim(target.position());
        startPhase(BossPhase.GRAB);
        level().playSound(null, getX(), getY() + 16, getZ(), ModSounds.MONSTER_GRAB, SoundSource.HOSTILE, 3.0F, 0.5F);
    }

    private void tickGrab(ServerLevel level, @Nullable ServerPlayer target, int t) {
        ServerPlayer held = heldId == null ? null : level.getServer().getPlayerList().getPlayer(heldId);
        if (t < GRAB_CLOSE) {
            if (target != null) setAim(target.position());
            return;
        }
        if (t == GRAB_CLOSE) {
            if (target != null && aim != null && target.position().distanceTo(aim) < 3.5 && horizontalDist(target.position()) <= REACH) {
                heldId = target.getUUID();
                entityData.set(DATA_HOLDING, true);
                target.hurtServer(level, damageSources().mobAttack(this), extreme(level) ? 10.0F : 6.0F);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.MONSTER_GRAB, SoundSource.HOSTILE, 2.0F, 0.6F);
            } else {
                // missed: the hand slaps the ground
                if (aim != null) shockwave(level, groundPoint(level, aim), 3.0, 8.0F, 1.0, false);
                startPhase(BossPhase.IDLE);
                return;
            }
        }
        if (held == null) {
            if (heldId != null) releaseHeld(level, false);
            if (t > GRAB_CLOSE) startPhase(BossPhase.IDLE);
            return;
        }
        if (!validTarget(level, held)) {
            releaseHeld(level, false);
            startPhase(BossPhase.IDLE);
            return;
        }
        // lift toward the face, then throw
        float k = Mth.clamp((t - 18) / (float) (GRAB_THROW - 18), 0.0F, 1.0F);
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        Vec3 face = new Vec3(getX() + fx * 5.0, getY() + 14.0, getZ() + fz * 5.0);
        Vec3 start = aim == null ? held.position() : aim;
        Vec3 pos = start.lerp(face, k * k * (3 - 2 * k));
        held.teleportTo(pos.x, pos.y, pos.z);
        held.setDeltaMovement(Vec3.ZERO);
        held.resetFallDistance();
        setAim(pos);
        if (t >= GRAB_THROW) {
            releaseHeld(level, true);
        }
        if (t >= GRAB_TICKS) startPhase(BossPhase.IDLE);
    }

    private void releaseHeld(ServerLevel level, boolean thrown) {
        ServerPlayer held = heldId == null ? null : level.getServer().getPlayerList().getPlayer(heldId);
        heldId = null;
        entityData.set(DATA_HOLDING, false);
        if (held == null) return;
        if (thrown) {
            float yaw = (getYRot() + (random.nextBoolean() ? 50.0F : -50.0F)) * Mth.DEG_TO_RAD;
            Vec3 v = new Vec3(-Mth.sin(yaw) * 2.4, 1.1, Mth.cos(yaw) * 2.4);
            held.setDeltaMovement(v);
            held.hurtMarked = true;
            level.playSound(null, held.getX(), held.getY(), held.getZ(), ModSounds.BOSS_SWEEP, SoundSource.HOSTILE, 2.0F, 1.4F);
        } else {
            held.setDeltaMovement(0, -0.2, 0);
            held.hurtMarked = true;
        }
    }

    // ---- roar / summon
    private void tickRoar(ServerLevel level, @Nullable ServerPlayer target, int t) {
        if (t == 10) {
            level.playSound(null, getX(), getY() + 16, getZ(), ModSounds.BOSS_ROAR, SoundSource.HOSTILE, 6.0F, 1.0F);
            shake(level, 1.0F, 40, 64.0);
            for (ServerPlayer p : level.players()) {
                if (validTarget(level, p) && p.distanceToSqr(this) < 20 * 20) {
                    knock(p, WorldHelper.horizontalDir(position(), p.position()).scale(1.2), 0.4);
                }
            }
        }
        if (t == 30 && target != null && summoned.size() < 6) {
            spawnPieces(level, target, 2 + random.nextInt(2), false);
        }
        if (t >= ROAR_TICKS) startPhase(BossPhase.IDLE);
    }

    private void tickSummon(ServerLevel level, @Nullable ServerPlayer target, int t) {
        if (t == 5) level.playSound(null, getX(), getY() + 16, getZ(), ModSounds.QUEEN_SHADOW_SUMMON, SoundSource.HOSTILE, 4.0F, 0.5F);
        if ((t == 20 || t == 40) && target != null) spawnPieces(level, target, extreme(level) ? 4 : 3, true);
        if (t >= SUMMON_TICKS) startPhase(BossPhase.IDLE);
    }

    private void spawnPieces(ServerLevel level, ServerPlayer target, int count, boolean wave) {
        List<EntityType<? extends AbstractChessPieceEntity>> types = wave
                ? List.of(ModEntities.PAWN, ModEntities.PAWN, ModEntities.KNIGHT, ModEntities.BISHOP, ModEntities.ROOK, ModEntities.PAWN,
                ModEntities.QUEEN)
                : List.of(ModEntities.PAWN, ModEntities.KNIGHT, ModEntities.PAWN);
        for (int i = 0; i < count && summoned.size() < 10; i++) {
            EntityType<? extends AbstractChessPieceEntity> type = types.get(i % types.size());
            Vec3 pos = WorldHelper.findSpawn(level, type, target.position(), 5, 12, false, random, 20);
            if (pos == null) pos = WorldHelper.findSpawn(level, type, target.position(), 3, 12, true, random, 20);
            if (pos == null) continue;
            AbstractChessPieceEntity piece = type.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (piece == null) continue;
            piece.snapTo(pos.x, pos.y, pos.z, random.nextFloat() * 360.0F, 0.0F);
            piece.setTarget(target);
            if (!level.addFreshEntity(piece)) continue;
            summoned.add(piece.getUUID());
            level.sendParticles(ModParticles.CHESS_SHARD, pos.x, pos.y + 0.5, pos.z, 20, 0.5, 0.5, 0.5, 0.1);
            debris(level, pos.x, pos.y, pos.z, 1.0, 10);
        }
    }

    // ---- stagger
    private void tickStagger(ServerLevel level, int t) {
        if (t % 10 == 0) {
            level.sendParticles(ParticleTypes.CRIT, getX(), getY() + (staggerFromSlam ? 9.0 : 14.0), getZ(), 10, 1.5, 1.0, 1.5, 0.1);
        }
        if (t >= STAGGER_TICKS) {
            removeHand();
            startPhase(BossPhase.IDLE);
            cooldown = 10;
        }
    }

    /** During a slam stagger the hand lies on the ground: an interaction entity there takes melee hits. */
    private void spawnHand(ServerLevel level) {
        removeHand();
        if (!staggerFromSlam || aim == null) return;
        Interaction i = EntityType.INTERACTION.create(level, EntitySpawnReason.TRIGGERED);
        if (i == null) return;
        i.setWidth(4.0F);
        i.setHeight(2.5F);
        i.snapTo(aim.x, aim.y, aim.z, 0.0F, 0.0F);
        i.addTag(HAND_TAG);
        if (level.addFreshEntity(i)) {
            hand = i;
            HANDS.put(i, this);
        }
    }

    private void removeHand() {
        if (hand != null) {
            HANDS.remove(hand);
            if (!hand.isRemoved()) hand.discard();
            hand = null;
        }
    }

    /** Called by the interaction mixin when a player punches the boss's hand. */
    public static void onHandAttacked(Interaction interaction, Entity attacker) {
        GiantChessMonsterEntity boss = HANDS.get(interaction);
        if (boss == null || !(attacker instanceof ServerPlayer p) || !(boss.level() instanceof ServerLevel level)) return;
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * p.getAttackStrengthScale(0.5F);
        p.resetAttackStrengthTicker();
        boss.hurtBoss(level, boss.damageSources().playerAttack(p), Math.max(1.0F, dmg), true);
    }

    /** Orphaned hand zones (after a restart) disappear. */
    public static boolean isLiveHand(Interaction interaction) {
        GiantChessMonsterEntity boss = HANDS.get(interaction);
        return boss != null && boss.isAlive() && boss.hand == interaction;
    }

    // ---- relocate
    private void tickSinking(ServerLevel level, int t) {
        if (t % 4 == 0) debris(level, getX(), getY(), getZ(), 4.0, 20);
        if (t >= SINK_TICKS) {
            if (relocateTo != null) {
                snapTo(relocateTo.x, relocateTo.y, relocateTo.z, getYRot(), 0.0F);
                relocateTo = null;
            }
            startPhase(BossPhase.EMERGING);
        }
    }

    /** Ground spot 16-22 blocks from the player in the open, for (re-)emerging. */
    @Nullable
    public static Vec3 findEmergeSpot(ServerLevel level, Entity around, double minDist, double maxDist) {
        net.minecraft.util.RandomSource r = level.getRandom();
        for (int i = 0; i < 40; i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = minDist + r.nextDouble() * (maxDist - minDist);
            int x = Mth.floor(around.getX() + Math.cos(a) * d), z = Mth.floor(around.getZ() + Math.sin(a) * d);
            if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z))) continue;
            level.getChunk(x >> 4, z >> 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= level.getMinY() + 2) continue;
            if (Math.abs(y - around.getY()) > 14) continue;
            BlockPos below = new BlockPos(x, y - 1, z);
            BlockState ground = level.getBlockState(below);
            if (!ground.getFluidState().isEmpty() || ground.isAir()) continue;
            return new Vec3(x + 0.5, y, z + 0.5);
        }
        return null;
    }

    // ------------------------------------------------------------------ effects

    private boolean isVictim(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof AbstractChessPieceEntity || e instanceof GiantChessMonsterEntity) return false;
        return !(e instanceof Player p) || (!p.isCreative() && !p.isSpectator());
    }

    private Vec3 groundPoint(ServerLevel level, Vec3 p) {
        int x = Mth.floor(p.x), z = Mth.floor(p.z);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        // keep the player's floor when they are under a roof / in a cave
        if (y > p.y + 3) y = Mth.floor(p.y);
        return new Vec3(p.x, y, p.z);
    }

    private static void knock(LivingEntity e, Vec3 horizontal, double lift) {
        double res = Math.max(0.0, 1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        e.setDeltaMovement(horizontal.x * res, Math.max(e.getDeltaMovement().y, lift * res), horizontal.z * res);
        e.hurtMarked = true;
        e.needsSync = true;
    }

    /** Slam impact: damage + knockback in a radius, soft blocks break (mobGriefing), debris, sound, camera shake. */
    private void shockwave(ServerLevel level, Vec3 at, double radius, float damage, double knock, boolean breakBlocks) {
        level.playSound(null, at.x, at.y, at.z, ModSounds.BOSS_SLAM, SoundSource.HOSTILE, 6.0F, 0.9F + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 3, 1.5, 0.3, 1.5, 0.0);
        debris(level, at.x, at.y, at.z, radius, 60);
        shake(level, 1.0F, 25, 40.0);
        AABB box = new AABB(at.x - radius, at.y - 2, at.z - radius, at.x + radius, at.y + 4, at.z + radius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, this::isVictim)) {
            double d = e.position().distanceTo(at);
            if (d > radius + 0.5) continue;
            float f = (float) Math.max(0.3, 1.0 - d / (radius + 1.0));
            e.hurtServer(level, damageSources().mobAttack(this), damage * f);
            knock(e, WorldHelper.horizontalDir(at, e.position()).scale(knock * f + 0.3), 0.5 + 0.4 * f);
        }
        if (breakBlocks && level.getGameRules().get(GameRules.MOB_GRIEFING)) breakSoftBlocks(level, at, 3);
    }

    /** Soft blocks around the impact break (never obsidian/bedrock/lab/statue: hardness cap + immune tags + no block entities). */
    private void breakSoftBlocks(ServerLevel level, Vec3 at, int r) {
        BlockPos c = BlockPos.containing(at);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 2, r))) {
            if (p.distSqr(c) > r * r + 1) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            if (!canSmash(level, p, s)) continue;
            if (random.nextFloat() < 0.75F) level.destroyBlock(p, random.nextFloat() < 0.25F, this);
        }
    }

    public static boolean canSmash(ServerLevel level, BlockPos p, BlockState s) {
        float hardness = s.getDestroySpeed(level, p);
        if (hardness < 0.0F || hardness > 0.8F) return false;
        if (s.hasBlockEntity()) return false;
        if (s.is(BlockTags.WITHER_IMMUNE) || s.is(BlockTags.DRAGON_IMMUNE)) return false;
        String ns = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return !ns.startsWith("lab_") && !ns.contains("statue") && !ns.contains("portal") && !ns.contains("generator");
    }

    private void debris(ServerLevel level, double x, double y, double z, double radius, int count) {
        BlockState ground = level.getBlockState(BlockPos.containing(x, y - 0.5, z));
        if (ground.isAir()) ground = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, y + 0.3, z, count, radius * 0.5, 0.3,
                radius * 0.5, 0.15);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 0.5, z, Math.max(1, count / 10), radius * 0.4, 0.2,
                radius * 0.4, 0.01);
    }

    /** Camera shake for players near the boss (strength fades with distance). */
    private void shake(ServerLevel level, float strength, int ticks, double range) {
        for (ServerPlayer p : level.players()) {
            double d = p.distanceTo(this);
            if (d > range) continue;
            float s = strength * (float) (1.0 - d / range * 0.7);
            ServerPlayNetworking.send(p, new ModPayloads.Shake(s, ticks));
        }
    }

    // ------------------------------------------------------------------ death

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel sl) releaseHeld(sl, false);
        removeHand();
        super.die(source);
        if (level() instanceof ServerLevel level) {
            setBossPhase(BossPhase.DYING);
            level.playSound(null, getX(), getY() + 10, getZ(), ModSounds.BOSS_DEATH, SoundSource.HOSTILE, 8.0F, 1.0F);
            for (UUID id : summoned) {
                if (level.getEntity(id) instanceof AbstractChessPieceEntity piece) NightDirector.shatter(piece);
            }
            summoned.clear();
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(this) < 96 * 96) {
                    p.displayClientMessage(Component.translatable("message.thechesspeadoor.boss.defeated")
                            .withStyle(ChatFormatting.DARK_PURPLE), true);
                }
            }
        }
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (level() instanceof ServerLevel level) {
            if (getBossPhase() != BossPhase.DYING) setBossPhase(BossPhase.DYING);
            if (deathTime % 4 == 0) debris(level, getX(), getY(), getZ(), 4.0, 25);
            if (deathTime % 20 == 0) shake(level, 0.5F, 20, 48.0);
            if (deathTime >= DEATH_TICKS && !isRemoved()) {
                // story XP: every player who fought it (or stands close) gets it directly, plus a burst of orbs
                for (ServerPlayer p : level.players()) {
                    if (fighters.contains(p.getUUID()) || p.distanceToSqr(this) < 48 * 48) p.giveExperiencePoints(STORY_XP);
                }
                ExperienceOrb.award(level, new Vec3(getX(), getY() + 1.0, getZ()), 500);
                level.broadcastEntityEvent(this, (byte) 60);
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        removeHand();
        bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    private void discardWithSummons(ServerLevel level) {
        for (UUID id : summoned) {
            if (level.getEntity(id) instanceof AbstractChessPieceEntity piece) NightDirector.shatter(piece);
        }
        summoned.clear();
        discard();
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("HalfWave", halfWaveDone);
        if (summonerId != null) output.putString("Summoner", summonerId.toString());
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        halfWaveDone = input.getBooleanOr("HalfWave", false);
        input.getString("Summoner").ifPresent(s -> {
            try {
                summonerId = UUID.fromString(s);
            } catch (IllegalArgumentException ignored) {
            }
        });
        if (hasCustomName()) bossEvent.setName(getDisplayName());
    }
}
