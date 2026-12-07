package com.thechesspeadoor.story;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.config.ModConfig;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterPhase;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.BishopEntity;
import com.thechesspeadoor.entity.piece.KingEntity;
import com.thechesspeadoor.entity.piece.QueenEntity;
import com.thechesspeadoor.block.ChessStatueBlock;
import com.thechesspeadoor.block.entity.ChessStatueBlockEntity;
import com.thechesspeadoor.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import com.thechesspeadoor.game.ChessGameManager;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.util.SoundHelper;
import com.thechesspeadoor.util.WorldHelper;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Schedules and runs the five story nights per player (ARCHITECTURE.md section 6).
 * Server thread only.
 */
public final class NightDirector {
    public static final long NIGHT_START = 13000L;
    public static final long NIGHT_END = 23000L;
    private static final int SPAWN_RETRY_TICKS = 100;
    private static final int MAX_SPAWN_ATTEMPTS = 12;
    /** Daytime (command-triggered) piece sets crumble after this long. */
    private static final int DAY_PIECES_LIFETIME = 10 * 60 * 20;

    private static final Map<UUID, NightEvent> EVENTS = new HashMap<>();
    private static final Map<UUID, Long> SCHEDULE = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static MinecraftServer server;

    private NightDirector() {}

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            EVENTS.clear();
            SCHEDULE.clear();
            HorrorSync.clear();
            server = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(NightDirector::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, srv) -> {
            server = srv;
            ServerPlayer p = handler.player;
            HorrorSync.forget(p.getUUID());
            sendMusic(p, false, 0);
            HorrorSync.sync(p, false);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, srv) -> onLeave(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp) {
                onPlayerDeath(sp);
            } else if (entity instanceof KingEntity king) {
                onKingKilled(king);
            }
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> onChangeWorld(player));
        // Sleeping must not skip the story: trying to sleep before tonight's event starts it right away.
        EntitySleepEvents.ALLOW_SLEEPING.register((player, sleepingPos) -> {
            if (!(player instanceof ServerPlayer sp) || sp.isCreative() || sp.isSpectator()) return null;
            if (!ModConfig.get().nightEventsEnabled) return null;
            ServerLevel overworld = sp.level().getServer().overworld();
            if (sp.level() != overworld || !isNight(overworld)) return null;
            if (EVENTS.containsKey(sp.getUUID())) return WATCHED;
            NightProgress prog = NightProgress.get(sp);
            if (prog.isCompleted() || prog.lastEventNight() == dayIndex(overworld)) return null;
            startEvent(sp, prog.stage());
            return WATCHED;
        });
    }

    private static final Player.BedSleepingProblem WATCHED =
            new Player.BedSleepingProblem(Component.translatable("sleep.thechesspeadoor.watched"));

    // ------------------------------------------------------------------ time helpers

    public static boolean isNight(Level level) {
        if (level.dimensionType().hasFixedTime()) return false;
        long t = Math.floorMod(level.getDayTime(), 24000L);
        return t >= NIGHT_START && t < NIGHT_END;
    }

    public static long dayIndex(Level level) {
        return Math.floorDiv(level.getDayTime(), 24000L);
    }

    @Nullable
    public static NightEvent getEvent(UUID playerId) {
        return EVENTS.get(playerId);
    }

    @Nullable
    public static Long scheduledStart(UUID playerId) {
        return SCHEDULE.get(playerId);
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer srv) {
        server = srv;
        ServerLevel overworld = srv.overworld();
        boolean night = isNight(overworld);
        int t = srv.getTickCount();
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            if (Math.floorMod(t + p.getId(), 20) == 0) {
                updatePlayer(p, overworld, night);
            }
        }
        if (!EVENTS.isEmpty()) {
            for (NightEvent ev : new ArrayList<>(EVENTS.values())) {
                if (!ev.finished) tickEvent(ev, night);
            }
        }
    }

    private static void updatePlayer(ServerPlayer p, ServerLevel overworld, boolean night) {
        NightProgress prog = NightProgress.get(p);
        if (prog.pendingNight() >= 0 && !night) {
            // the secret ending night only ends with the statue: surviving it repeats it
            boolean secretNight = prog.stage() == NightProgress.ENDING && StoryMemory.get(p).secretEnding();
            NightProgress next = secretNight ? prog.markFailed().resolveDawn() : prog.resolveDawn();
            NightProgress.set(p, next);
            if (next.stage() > prog.stage()) {
                if (next.isCompleted()) {
                    showCompletion(p);
                } else {
                    p.displayClientMessage(Component.translatable("dawn.thechesspeadoor.survived", prog.stage())
                            .withStyle(ChatFormatting.GRAY), true);
                }
            } else {
                p.displayClientMessage(Component.translatable("dawn.thechesspeadoor.repeat", prog.stage())
                        .withStyle(ChatFormatting.DARK_RED), true);
            }
            prog = next;
        }
        HorrorSync.sync(p, false);
        UUID id = p.getUUID();
        if (!ModConfig.get().nightEventsEnabled || !night) {
            SCHEDULE.remove(id);
            return;
        }
        if (p.level() != overworld || p.isSpectator() || p.isCreative()) return;
        boolean extreme = com.thechesspeadoor.extreme.ExtremeMode.isOn(overworld);
        // v5 Extreme Mode: the monster comes every night, even after the story is over (a stalking night)
        if ((prog.isCompleted() && !extreme) || EVENTS.containsKey(id)) return;
        if (com.thechesspeadoor.story.BossDirector.isBossNight(p)) return;
        long day = dayIndex(overworld);
        if (prog.lastEventNight() == day) return;
        long now = overworld.getGameTime();
        Long at = SCHEDULE.get(id);
        if (at == null) {
            ModConfig cfg = ModConfig.get();
            int min = cfg.eventDelayMinSeconds * 20, max = cfg.eventDelayMaxSeconds * 20;
            if (extreme) {
                // v5 Extreme Mode: the night event starts within 10 s
                min = 0;
                max = 200;
            }
            SCHEDULE.put(id, now + min + RANDOM.nextInt(Math.max(1, max - min + 1)));
            return;
        }
        if (now >= at) {
            SCHEDULE.remove(id);
            startEvent(p, prog.isCompleted() ? 3 : prog.stage());
        }
    }

    private static void tickEvent(NightEvent ev, boolean night) {
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(ev.playerId);
        if (p == null) {
            finishEvent(ev, true);
            return;
        }
        if (ev.nightBound && !night) {
            dawn(ev);
            return;
        }
        if (p.level() != ev.level) {
            if (ev.story) NightProgress.set(p, NightProgress.get(p).markFailed());
            finishEvent(ev, true);
            return;
        }
        long now = ev.level.getGameTime();
        if (ev.monster != null && ev.monster.isRemoved()) ev.monster = null;

        if (!ev.monsterSpawnedOnce) {
            if (ev.nextSpawnTime < 0 || now >= ev.nextSpawnTime) {
                if (!trySpawn(ev, p)) {
                    ev.spawnAttempts++;
                    ev.nextSpawnTime = now + SPAWN_RETRY_TICKS;
                    if (ev.spawnAttempts >= MAX_SPAWN_ATTEMPTS) {
                        TheChessPeaDoor.LOGGER.info("Night {} event for {} found no spawn position; skipped", ev.stage,
                                p.getName().getString());
                        finishEvent(ev, true);
                    }
                }
            }
            return;
        }

        switch (ev.stage) {
            case 1 -> {
                if (ev.monster == null) {
                    if (ev.sightingsLeft <= 0) {
                        finishEvent(ev, false);
                    } else if (ev.nextSpawnTime < 0) {
                        ev.nextSpawnTime = now + 800 + RANDOM.nextInt(1400); // 40..110 s later
                    } else if (now >= ev.nextSpawnTime) {
                        ev.nextSpawnTime = trySpawn(ev, p) ? -1L : now + SPAWN_RETRY_TICKS * 2L;
                    }
                }
            }
            case 5 -> {
                if (ev.piecesSummoned) {
                    boolean live = ev.hasLivePieces();
                    if (!ev.checkmated && ev.king != null && ev.king.isRemoved()
                            && ev.king.getRemovalReason() != Entity.RemovalReason.KILLED && ev.kingRespawns < 5) {
                        // the king's chunk unloaded: bring it back near the player
                        ev.kingRespawns++;
                        KingEntity king = spawnPiece(ModEntities.KING, ev, p, 14, 22);
                        ev.king = king;
                    }
                    if (!ev.nightBound && now - ev.startTime > DAY_PIECES_LIFETIME) {
                        finishEvent(ev, true);
                        return;
                    }
                    if (ev.monster == null && !live && !ev.isKingAlive()) {
                        finishEvent(ev, false);
                    }
                } else if (ev.monster == null) {
                    finishEvent(ev, false);
                }
            }
            case 7 -> {
                if (ev.secret) {
                    if (ev.monster == null) finishEvent(ev, false);
                } else {
                    tickScoutNight(ev, p, now);
                }
            }
            default -> {
                if (ev.monster == null) {
                    // night 8: the shadow queens leave with the monster
                    if (ev.stage == NightProgress.SIEGE) crumblePieces(ev);
                    finishEvent(ev, false);
                }
            }
        }
    }

    // ------------------------------------------------------------------ night 7: the scout

    private static void tickScoutNight(NightEvent ev, ServerPlayer p, long now) {
        if (ev.nextSampleTime < 0 || now >= ev.nextSampleTime) {
            ev.nextSampleTime = now + 100; // every 5 s
            int flags = (p.isSleeping() ? 1 : 0) | (WorldHelper.isIndoors(ev.level, p) ? 2 : 0) | (p.onGround() ? 4 : 0);
            StoryMemory.update(p, m -> m.withSample(new StoryMemory.ScoutSample(p.blockPosition(), flags)));
        }
        if (ev.scout != null && ev.scout.isRemoved()) {
            ev.pieces.remove(ev.scout);
            ev.scout = null;
        }
        if (ev.scout == null) {
            if (ev.scoutRespawnAt < 0) {
                ev.scoutRespawnAt = now + 600; // the monster sends another one after 30 s
            } else if (now >= ev.scoutRespawnAt && ev.scoutSpawns < 6) {
                ev.scoutRespawnAt = -1;
                spawnScout(ev, p);
            }
        }
        if (!ev.nightBound && now - ev.startTime > 20 * 60 * 3) {
            // command-triggered daytime test: report after 3 minutes
            reportScout(ev, p);
            finishEvent(ev, true);
        }
    }

    private static boolean spawnScout(NightEvent ev, ServerPlayer p) {
        ServerLevel level = ev.level;
        Vec3 pos = WorldHelper.findSpawn(level, ModEntities.BISHOP, p.position(), 26, 36, false, RANDOM, 40);
        if (pos == null) pos = WorldHelper.findSpawn(level, ModEntities.BISHOP, p.position(), 20, 40, true, RANDOM, 40);
        if (pos == null) return false;
        BishopEntity scout = ModEntities.BISHOP.create(level, EntitySpawnReason.EVENT);
        if (scout == null) return false;
        scout.snapTo(pos.x, pos.y, pos.z, yawTowards(pos, p.position()), 0.0F);
        scout.setScout(true);
        scout.setupEvent(ev, p);
        scout.setTarget(null);
        if (!level.addFreshEntity(scout)) return false;
        ev.scout = scout;
        ev.scoutSpawns++;
        ev.pieces.add(scout);
        level.sendParticles(ModParticles.VOID_MOTE, pos.x, pos.y + 1.0, pos.z, 16, 0.4, 0.8, 0.4, 0.02);
        return true;
    }

    /** Dawn of the scout night: the bishop reports what it learned (stored on the player). */
    private static void reportScout(NightEvent ev, ServerPlayer p) {
        StoryMemory mem = StoryMemory.get(p);
        java.util.List<StoryMemory.ScoutSample> samples = new ArrayList<>(mem.scoutSamples());
        ServerPlayer.RespawnConfig bed = p.getRespawnConfig();
        if (bed != null && bed.respawnData().globalPos().dimension() == ev.level.dimension()) {
            // where the player sleeps counts a lot
            BlockPos bp = bed.respawnData().globalPos().pos();
            if (bp.distSqr(p.blockPosition()) < 160 * 160) {
                for (int i = 0; i < 4; i++) samples.add(new StoryMemory.ScoutSample(bp, 1 | 2));
            }
        }
        BaseLearning.Result r = BaseLearning.compute(ev.level, samples, p.blockPosition());
        StoryMemory.set(p, mem.withBase(r.center(), r.height(), r.paths()));
        TheChessPeaDoor.LOGGER.info("Scout learned the base of {}: {} height {} ({} samples)", p.getName().getString(),
                r.center().toShortString(), r.height(), samples.size());
        BishopEntity scout = ev.scout;
        if (scout != null && !scout.isRemoved()) {
            ev.level.sendParticles(ModParticles.VOID_MOTE, scout.getX(), scout.getY() + 1.0, scout.getZ(), 40, 0.4, 1.0, 0.4, 0.05);
            ev.level.sendParticles(ParticleTypes.SMOKE, scout.getX(), scout.getY() + 1.0, scout.getZ(), 20, 0.3, 0.8, 0.3, 0.02);
            ev.level.playSound(null, scout.getX(), scout.getY(), scout.getZ(), ModSounds.MONSTER_FLEE, SoundSource.HOSTILE, 1.2F, 1.4F);
            ev.pieces.remove(scout);
            scout.discard();
        }
        ev.scout = null;
        p.displayClientMessage(Component.translatable("dawn.thechesspeadoor.scout_report").withStyle(ChatFormatting.DARK_GRAY,
                ChatFormatting.ITALIC), false);
    }

    // ------------------------------------------------------------------ events

    /** Starts the stage event for {@code p} now (automatic or {@code /chesspeadoor trigger}). */
    public static NightEvent startEvent(ServerPlayer p, int stage) {
        stage = Mth.clamp(stage, 1, NightProgress.FINAL_STAGE);
        NightEvent old = EVENTS.get(p.getUUID());
        if (old != null) finishEvent(old, true);
        SCHEDULE.remove(p.getUUID());
        ServerLevel level = p.level();
        boolean night = isNight(level) && level.dimension() == Level.OVERWORLD;
        NightProgress prog = NightProgress.get(p);
        boolean story = night && prog.stage() == stage && !prog.isCompleted();
        NightEvent ev = new NightEvent(p.getUUID(), stage, level, night, story);
        if (night && level.dimension() == Level.OVERWORLD) {
            NightProgress.set(p, story ? prog.eventStarted(dayIndex(level))
                    : new NightProgress(prog.stage(), dayIndex(level), prog.pendingNight(), prog.failed()));
        }
        if (stage == 1) ev.sightingsLeft = 2 + RANDOM.nextInt(2);
        ev.secret = stage == NightProgress.ENDING && StoryMemory.get(p).secretEnding();
        EVENTS.put(p.getUUID(), ev);
        if (!trySpawn(ev, p)) {
            ev.spawnAttempts = 1;
            ev.nextSpawnTime = level.getGameTime() + SPAWN_RETRY_TICKS;
        }
        HorrorSync.sync(p, false);
        return ev;
    }

    /** v5 Extreme Mode: a single daytime sighting (the monster watches from behind a tree, then leaves). */
    @Nullable
    public static NightEvent startDaySighting(ServerPlayer p) {
        if (EVENTS.containsKey(p.getUUID())) return null;
        NightEvent ev = startEvent(p, 1);
        ev.sightingsLeft = Math.min(ev.sightingsLeft, 0);
        return ev;
    }

    /** {@code /chesspeadoor chess}: a monster appears in front of the player and the game starts at once. */
    @Nullable
    public static ChessMonsterEntity startChessNow(ServerPlayer p) {
        NightEvent old = EVENTS.get(p.getUUID());
        if (old != null) finishEvent(old, true);
        ServerLevel level = p.level();
        boolean night = isNight(level) && level.dimension() == Level.OVERWORLD;
        NightProgress prog = NightProgress.get(p);
        int chessStage = prog.stage() == NightProgress.REMATCH ? NightProgress.REMATCH : 2;
        boolean story = night && prog.stage() == chessStage;
        NightEvent ev = new NightEvent(p.getUUID(), chessStage, level, night, story);
        if (story) NightProgress.set(p, prog.eventStarted(dayIndex(level)));
        Vec3 look = p.getViewVector(1.0F);
        Vec3 front = p.position().add(look.x * 3.5, 0, look.z * 3.5);
        Vec3 pos = WorldHelper.groundAt(level, ModEntities.CHESS_MONSTER, front.x, front.z, p.getY(), true);
        if (pos == null) pos = WorldHelper.findSpawn(level, ModEntities.CHESS_MONSTER, p.position(), 2.5, 6, true, RANDOM, 30);
        if (pos == null) pos = front;
        ChessMonsterEntity m = createMonster(level, pos, p);
        if (m == null) return null;
        m.setupEvent(ev, p, chessStage);
        level.addFreshEntity(m);
        ev.monster = m;
        ev.monsterSpawnedOnce = true;
        EVENTS.put(p.getUUID(), ev);
        WorldHelper.particles(level, ModParticles.VOID_MOTE, m, 40, 0.05);
        m.beginPlaying(p, false);
        return m;
    }

    /** {@code /chesspeadoor pieces}: summons the night-5 set around the player without the monster. */
    public static void summonPiecesNow(ServerPlayer p) {
        NightEvent old = EVENTS.get(p.getUUID());
        if (old != null) finishEvent(old, true);
        ServerLevel level = p.level();
        boolean night = isNight(level) && level.dimension() == Level.OVERWORLD;
        NightProgress prog = NightProgress.get(p);
        boolean story = night && prog.stage() == 5;
        NightEvent ev = new NightEvent(p.getUUID(), 5, level, night, story);
        if (story) NightProgress.set(p, prog.eventStarted(dayIndex(level)));
        ev.monsterSpawnedOnce = true;
        EVENTS.put(p.getUUID(), ev);
        summonInto(ev, p);
        p.displayClientMessage(MonsterLines.line(MonsterLines.CHECK), false);
        SoundHelper.playTo(p, ModSounds.CHESS_CHECK, SoundSource.HOSTILE, p.getX(), p.getY(), p.getZ(), 1.0F, 0.8F);
        HorrorSync.sync(p, true);
    }

    private static void finishEvent(NightEvent ev, boolean vanishAll) {
        ev.finished = true;
        if (EVENTS.get(ev.playerId) == ev) EVENTS.remove(ev.playerId);
        if (vanishAll) {
            ChessMonsterEntity m = ev.monster;
            ev.monster = null;
            if (m != null && !m.isRemoved()) m.vanish();
            crumblePieces(ev);
        }
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(ev.playerId);
        if (p != null) {
            if (ev.stage == 3) sendMusic(p, false, 60);
            HorrorSync.sync(p, false);
        }
    }

    /** Dawn: every event entity vanishes (a chess game in progress may still be finished). */
    private static void dawn(NightEvent ev) {
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(ev.playerId);
        if (ev.stage == NightProgress.ENDING && !ev.secret && player != null) reportScout(ev, player);
        ChessMonsterEntity m = ev.monster;
        ev.monster = null;
        // a knocked-out monster keeps lying there until the player comes close or noon
        if (m != null && !m.isRemoved() && m.getPhase() != MonsterPhase.PLAYING && m.getPhase() != MonsterPhase.UNCONSCIOUS) {
            m.vanish();
        }
        crumblePieces(ev);
        finishEvent(ev, false);
    }

    /** Ends the player's event (admin reset). */
    public static void cancelEvent(UUID playerId) {
        NightEvent ev = EVENTS.get(playerId);
        if (ev != null) finishEvent(ev, true);
        SCHEDULE.remove(playerId);
    }

    public static void onMonsterGone(ChessMonsterEntity monster) {
        NightEvent ev = monster.getEvent();
        if (ev != null && ev.monster == monster) {
            ev.monster = null;
        }
    }

    private static void onPlayerDeath(ServerPlayer p) {
        NightProgress prog = NightProgress.get(p);
        if (prog.pendingNight() >= 0) NightProgress.set(p, prog.markFailed());
        NightEvent ev = EVENTS.get(p.getUUID());
        if (ev != null) finishEvent(ev, true);
        sendMusic(p, false, 20);
        ChessGameManager.forfeit(p, "chess.thechesspeadoor.reason.died");
    }

    private static void onLeave(ServerPlayer p) {
        NightEvent ev = EVENTS.get(p.getUUID());
        if (ev != null) {
            if (ev.story) NightProgress.set(p, NightProgress.get(p).markFailed());
            finishEvent(ev, true);
        }
        SCHEDULE.remove(p.getUUID());
        HorrorSync.forget(p.getUUID());
    }

    private static void onChangeWorld(ServerPlayer p) {
        NightEvent ev = EVENTS.get(p.getUUID());
        if (ev != null) {
            if (ev.story) NightProgress.set(p, NightProgress.get(p).markFailed());
            finishEvent(ev, true);
        }
        sendMusic(p, false, 20);
        HorrorSync.sync(p, false);
    }

    // ------------------------------------------------------------------ spawning

    @Nullable
    private static ChessMonsterEntity createMonster(ServerLevel level, Vec3 pos, ServerPlayer facing) {
        ChessMonsterEntity m = ModEntities.CHESS_MONSTER.create(level, EntitySpawnReason.EVENT);
        if (m == null) return null;
        com.thechesspeadoor.extreme.ExtremeEvents.buffMonster(m);
        float yaw = yawTowards(pos, facing.position());
        m.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        return m;
    }

    private static float yawTowards(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private static boolean trySpawn(NightEvent ev, ServerPlayer p) {
        ServerLevel level = ev.level;
        if (ev.stage == NightProgress.ENDING && !ev.secret) {
            // normal ending: the monster only sends its scout tonight
            if (!spawnScout(ev, p)) return false;
            ev.monsterSpawnedOnce = true;
            p.displayClientMessage(Component.translatable("sighting.thechesspeadoor.scout")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
            return true;
        }
        EntityType<ChessMonsterEntity> type = ModEntities.CHESS_MONSTER;
        Vec3 pos = null;
        switch (ev.stage) {
            case 1 -> {
                BlockPos trunk = WorldHelper.findTrunk(level, p.position(), 14, 26, RANDOM, 220);
                if (trunk != null) pos = WorldHelper.behindTrunk(level, type, trunk, p.getEyePosition(), 1.0, 0.8);
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 14, 26, false, RANDOM, 40);
            }
            case 2, 6 -> {
                pos = WorldHelper.findSpawnBehind(level, type, p, 6, 10, RANDOM, 40);
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 6, 10, true, RANDOM, 40);
            }
            case 3 -> {
                pos = WorldHelper.findSpawn(level, type, p.position(), 20, 30, false, RANDOM, 40);
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 20, 30, true, RANDOM, 40);
            }
            case 4 -> {
                pos = WorldHelper.findSpawn(level, type, p.position(), 22, 28, false, RANDOM, 40);
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 18, 30, true, RANDOM, 40);
            }
            case 5, 7 -> {
                if (WorldHelper.isIndoors(level, p)) {
                    pos = WorldHelper.findSpawn(level, type, p.position(), 3, 4.5, true, RANDOM, 60);
                    if (pos == null) pos = findLowCeilingSpot(level, p);
                }
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 5, 9, false, RANDOM, 40);
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 3, 9, true, RANDOM, 40);
            }
            case 8 -> {
                StoryMemory mem = StoryMemory.get(p);
                BlockPos base = mem.baseCenter().orElse(p.blockPosition());
                if (base.distSqr(p.blockPosition()) > 64 * 64) base = p.blockPosition();
                Vec3 c = Vec3.atBottomCenterOf(base);
                pos = WorldHelper.findSpawn(level, type, c, 16, 26, false, RANDOM, 40);
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 10, 26, false, RANDOM, 40);
                if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 6, 20, true, RANDOM, 40);
            }
            default -> {
                return false;
            }
        }
        if (pos == null) return false;
        ChessMonsterEntity m = createMonster(level, pos, p);
        if (m == null) return false;
        m.setupEvent(ev, p, ev.stage);
        if (!level.addFreshEntity(m)) return false;
        ev.monster = m;
        ev.monsterSpawnedOnce = true;
        switch (ev.stage) {
            case 1 -> {
                ev.sightingsLeft--;
                m.beginWatching();
                // a quiet hint so the player knows to look around the trees
                SoundHelper.playTo(p, ModSounds.MONSTER_AMBIENT, SoundSource.HOSTILE, m.getX(), m.getY() + 1.5, m.getZ(), 1.6F, 0.8F);
                p.displayClientMessage(Component.translatable("sighting.thechesspeadoor.watched")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
            }
            case 2, 6 -> m.beginOffering();
            case 3 -> m.beginStalking();
            case 4 -> m.beginScreaming();
            case 5 -> m.beginEmerging();
            case 7 -> m.beginSecretLunge();
            case 8 -> {
                StoryMemory mem = StoryMemory.get(p);
                m.beginSiege(mem.hasBase() ? mem.baseHeight() : -1);
                if (ev.story) StoryMemory.update(p, StoryMemory::siegeStarted);
                level.playSound(null, m.getX(), m.getY() + 1.5, m.getZ(), ModSounds.MONSTER_AMBIENT, SoundSource.HOSTILE, 2.0F, 0.6F);
            }
            default -> { }
        }
        return true;
    }

    /** Indoors with a 2-block ceiling: accept a 2-high floor spot (the monster pushes its head through). */
    @Nullable
    private static Vec3 findLowCeilingSpot(ServerLevel level, ServerPlayer p) {
        for (int i = 0; i < 60; i++) {
            double ang = RANDOM.nextDouble() * Math.PI * 2;
            double dist = 3.0 + RANDOM.nextDouble() * 1.5;
            double x = p.getX() + Math.cos(ang) * dist, z = p.getZ() + Math.sin(ang) * dist;
            for (int dy = -1; dy <= 1; dy++) {
                double y = Math.floor(p.getY()) + dy;
                if (WorldHelper.isStandable(level, EntityType.ZOMBIE, x, y, z)) return new Vec3(x, y, z);
            }
        }
        return null;
    }

    /** Night 5, called by the monster when it shouts CHECK. */
    public static void summonPieces(ChessMonsterEntity monster, ServerPlayer p) {
        NightEvent ev = monster.getEvent();
        if (ev == null || ev.piecesSummoned) return;
        summonInto(ev, p);
    }

    private static void summonInto(NightEvent ev, ServerPlayer p) {
        ev.piecesSummoned = true;
        for (int i = 0; i < 4; i++) spawnPiece(ModEntities.PAWN, ev, p, 6, 14);
        spawnPiece(ModEntities.KNIGHT, ev, p, 8, 16);
        spawnPiece(ModEntities.BISHOP, ev, p, 10, 20);
        spawnPiece(ModEntities.BISHOP, ev, p, 10, 20);
        spawnPiece(ModEntities.ROOK, ev, p, 10, 18);
        spawnPiece(ModEntities.QUEEN, ev, p, 12, 20);
        ev.king = spawnPiece(ModEntities.KING, ev, p, 14, 20);
    }

    @Nullable
    private static <T extends AbstractChessPieceEntity> T spawnPiece(EntityType<T> type, NightEvent ev, ServerPlayer p,
                                                                     double minDist, double maxDist) {
        ServerLevel level = ev.level;
        Vec3 pos = WorldHelper.findSpawn(level, type, p.position(), minDist, maxDist, false, RANDOM, 30);
        if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), minDist, maxDist, true, RANDOM, 30);
        if (pos == null) pos = WorldHelper.findSpawn(level, type, p.position(), 3, maxDist, true, RANDOM, 30);
        if (pos == null) return null;
        T piece = type.create(level, EntitySpawnReason.EVENT);
        if (piece == null) return null;
        float yaw = yawTowards(pos, p.position());
        piece.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        piece.setYHeadRot(yaw);
        piece.setupEvent(ev, p);
        if (!level.addFreshEntity(piece)) return null;
        ev.pieces.add(piece);
        level.sendParticles(ModParticles.CHESS_SHARD, pos.x, pos.y + piece.getBbHeight() * 0.5, pos.z, 24,
                piece.getBbWidth() * 0.5, piece.getBbHeight() * 0.4, piece.getBbWidth() * 0.5, 0.08);
        level.sendParticles(ModParticles.VOID_MOTE, pos.x, pos.y + 0.2, pos.z, 12, 0.5, 0.1, 0.5, 0.02);
        level.playSound(null, pos.x, pos.y, pos.z, ModSounds.PIECE_STEP, SoundSource.HOSTILE, 1.0F, 0.6F);
        return piece;
    }

    private static void crumblePieces(NightEvent ev) {
        for (AbstractChessPieceEntity piece : new ArrayList<>(ev.pieces)) {
            if (!piece.isRemoved()) shatter(piece);
        }
        ev.pieces.clear();
        if (ev.king != null && !ev.king.isRemoved()) shatter(ev.king);
    }

    /** Breaks a piece into lacquer shards (no loot). */
    public static void shatter(AbstractChessPieceEntity piece) {
        if (piece.level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.CHESS_SHARD, piece.getX(), piece.getY() + piece.getBbHeight() * 0.5, piece.getZ(),
                    40, piece.getBbWidth() * 0.5, piece.getBbHeight() * 0.4, piece.getBbWidth() * 0.5, 0.12);
            sl.playSound(null, piece.getX(), piece.getY(), piece.getZ(), ModSounds.PIECE_BREAK, SoundSource.HOSTILE, 1.0F,
                    0.9F + sl.getRandom().nextFloat() * 0.2F);
        }
        piece.discard();
    }

    /** Night 7 secret ending: the monster finished turning to stone - it becomes the statue block. */
    public static void onPetrified(ChessMonsterEntity monster, @Nullable ServerPlayer p) {
        if (!(monster.level() instanceof ServerLevel level)) return;
        BlockPos pos = statuePos(level, monster.blockPosition());
        Direction facing = Direction.fromYRot(monster.getYRot());
        if (pos != null) {
            level.setBlock(pos, ModBlocks.CHESS_STATUE.defaultBlockState().setValue(ChessStatueBlock.FACING, facing), 3);
            if (level.getBlockEntity(pos) instanceof ChessStatueBlockEntity be) {
                be.setPose(MonsterPhase.PETRIFYING, ChessMonsterEntity.PETRIFY_DURATION_TICKS, monster.computeHunch(),
                        monster.getYRot(), monster.getXRot());
            }
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 1.5,
                    pos.getZ() + 0.5, 60, 0.5, 1.2, 0.5, 0.1);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 2.0F, 0.5F);
        }
        NightEvent ev = monster.getEvent();
        monster.discard();
        if (p != null) {
            NightProgress.set(p, NightProgress.get(p).advancedTo(NightProgress.COMPLETED));
            showCompletion(p);
            HorrorSync.sync(p, false);
        }
        if (ev != null && !ev.finished) {
            ev.petrified = true;
            finishEvent(ev, false);
        }
    }

    @Nullable
    private static BlockPos statuePos(ServerLevel level, BlockPos feet) {
        for (int dy = 0; dy <= 2; dy++) {
            for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                BlockPos c = feet.offset(o[0], dy, o[1]);
                if (level.getBlockState(c).canBeReplaced() && level.getFluidState(c).isEmpty()) return c;
            }
        }
        return null;
    }

    /** Night 8: the monster was hit with a sword - queens rise from the shadows around the player. */
    public static void summonShadowQueens(ChessMonsterEntity monster, ServerPlayer p, int count) {
        if (!(p.level() instanceof ServerLevel level)) return;
        NightEvent ev = monster.getEvent();
        int alive = 0;
        if (ev != null) {
            for (AbstractChessPieceEntity piece : ev.pieces) {
                if (piece instanceof QueenEntity q && q.isShadow() && q.isAlive()) alive++;
            }
        }
        count = Math.min(count, 3 - alive);
        if (count <= 0) return;
        boolean indoors = WorldHelper.isIndoors(level, p);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.QUEEN_SHADOW_SUMMON, SoundSource.HOSTILE, 2.0F, 1.0F);
        for (int i = 0; i < count; i++) {
            Vec3 pos = WorldHelper.findSpawn(level, ModEntities.QUEEN, p.position(), 4, 10, indoors, RANDOM, 40);
            if (pos == null) pos = WorldHelper.findSpawn(level, ModEntities.QUEEN, p.position(), 3, 12, !indoors, RANDOM, 40);
            if (pos == null) continue;
            QueenEntity q = ModEntities.QUEEN.create(level, EntitySpawnReason.EVENT);
            if (q == null) continue;
            q.snapTo(pos.x, pos.y, pos.z, yawTowards(pos, p.position()), 0.0F);
            q.setShadow(true);
            q.setupEvent(ev, p);
            if (!level.addFreshEntity(q)) continue;
            if (ev != null) ev.pieces.add(q);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.2, pos.z, 40, 0.5, 1.0, 0.5, 0.02);
            level.sendParticles(ModParticles.VOID_MOTE, pos.x, pos.y + 0.2, pos.z, 20, 0.6, 0.1, 0.6, 0.02);
        }
        HorrorSync.sync(p, true);
    }

    /** The King died: checkmate. */
    private static void onKingKilled(KingEntity king) {
        if (!(king.level() instanceof ServerLevel level)) return;
        AABB box = king.getBoundingBox().inflate(64.0);
        for (AbstractChessPieceEntity piece : level.getEntitiesOfClass(AbstractChessPieceEntity.class, box, e -> e != king && e.isAlive())) {
            shatter(piece);
        }
        NightEvent ev = king.getEvent();
        if (ev == null || ev.king != king || ev.finished) return;
        ev.checkmated = true;
        ev.pieces.clear();
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(ev.playerId);
        if (p == null || p.level() != level) return;
        Vec3 pos = WorldHelper.findSpawn(level, ModEntities.CHESS_MONSTER, p.position(), 4, 7, true, RANDOM, 40);
        if (pos == null) pos = WorldHelper.findSpawn(level, ModEntities.CHESS_MONSTER, p.position(), 4, 9, false, RANDOM, 40);
        if (pos == null) pos = king.position();
        ChessMonsterEntity old = ev.monster;
        if (old != null && !old.isRemoved()) old.vanish();
        ChessMonsterEntity m = createMonster(level, pos, p);
        if (m != null) {
            m.setupEvent(ev, p, 5);
            level.addFreshEntity(m);
            ev.monster = m;
            WorldHelper.particles(level, ModParticles.VOID_MOTE, m, 50, 0.05);
            m.beginDefeated();
        }
        MonsterLines.say(p, MonsterLines.MATE);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.MONSTER_DEATH, SoundSource.HOSTILE, 1.5F, 0.8F);
        NightProgress prog = NightProgress.get(p);
        if (ev.story || prog.stage() == NightProgress.LAST_STAGE) {
            // v2: checkmating the King wins night 5; the story continues with the rematch
            NightProgress.set(p, prog.advancedTo(NightProgress.REMATCH));
            p.displayClientMessage(Component.translatable("dawn.thechesspeadoor.survived", NightProgress.LAST_STAGE)
                    .withStyle(ChatFormatting.GRAY), true);
        }
        HorrorSync.sync(p, true);
    }

    private static void showCompletion(ServerPlayer p) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 100, 40));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.thechesspeadoor.survived")
                .withStyle(ChatFormatting.GOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.thechesspeadoor.survived.subtitle")
                .withStyle(ChatFormatting.GRAY)));
        SoundHelper.playTo(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, p.getX(), p.getY(), p.getZ(), 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ music

    public static void sendMusic(ServerPlayer p, boolean play, int fadeTicks) {
        if (ServerPlayNetworking.canSend(p, ModPayloads.Music.TYPE)) {
            ServerPlayNetworking.send(p, new ModPayloads.Music(play, fadeTicks));
        }
    }

    /** Human readable state for {@code /chesspeadoor status}. */
    public static List<Component> describe(ServerPlayer p) {
        List<Component> out = new ArrayList<>();
        NightProgress prog = NightProgress.get(p);
        Level ow = server != null ? server.overworld() : p.level();
        long tod = Math.floorMod(ow.getDayTime(), 24000L);
        out.add(Component.translatable("commands.thechesspeadoor.status.header", p.getDisplayName()));
        out.add(Component.translatable("commands.thechesspeadoor.status.stage",
                prog.isCompleted() ? Component.translatable("commands.thechesspeadoor.status.completed") : Component.literal(String.valueOf(prog.stage()))));
        out.add(Component.translatable("commands.thechesspeadoor.status.time", tod,
                Component.translatable(isNight(ow) ? "commands.thechesspeadoor.status.night" : "commands.thechesspeadoor.status.day")));
        out.add(Component.translatable("commands.thechesspeadoor.status.flags", prog.lastEventNight(), prog.pendingNight(), String.valueOf(prog.failed())));
        Long at = SCHEDULE.get(p.getUUID());
        if (at != null) {
            out.add(Component.translatable("commands.thechesspeadoor.status.scheduled", Math.max(0L, (at - ow.getGameTime()) / 20L)));
        }
        NightEvent ev = EVENTS.get(p.getUUID());
        if (ev == null) {
            out.add(Component.translatable("commands.thechesspeadoor.status.no_event"));
        } else {
            String monster = ev.monster == null ? "-" : ev.monster.describe();
            out.add(Component.translatable("commands.thechesspeadoor.status.event", ev.stage, String.valueOf(ev.story),
                    monster, ev.pieces.size(), String.valueOf(ev.isKingAlive())));
        }
        out.add(Component.translatable("commands.thechesspeadoor.status.chess",
                String.valueOf(ChessGameManager.isInGame(p))));
        StoryMemory mem = StoryMemory.get(p);
        out.add(Component.translatable("commands.thechesspeadoor.status.memory", String.valueOf(mem.secretEnding()),
                Integer.toBinaryString(mem.bestGameGrades()), mem.baseCenter().map(BlockPos::toShortString).orElse("-"),
                mem.baseHeight(), mem.scoutSamples().size(), mem.sieges()));
        return out;
    }
}
