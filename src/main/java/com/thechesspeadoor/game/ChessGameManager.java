package com.thechesspeadoor.game;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.chess.ChessGame;
import com.thechesspeadoor.chess.Engine;
import com.thechesspeadoor.chess.EngineProfile;
import com.thechesspeadoor.chess.GameStatus;
import com.thechesspeadoor.chess.Move;
import com.thechesspeadoor.chess.MoveGrade;
import com.thechesspeadoor.chess.MoveGrader;
import com.thechesspeadoor.chess.Position;
import com.thechesspeadoor.chess.SearchResult;
import com.thechesspeadoor.story.MonsterLines;
import com.thechesspeadoor.story.StoryMemory;
import com.thechesspeadoor.config.ModConfig;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.story.HorrorSync;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Server-authoritative chess games (one per player). The player is White and moves first; the
 * Chess Monster answers with the engine, which runs on a single daemon thread and never touches
 * world state - results are handed back with {@code server.execute}.
 * All other methods must be called on the server thread.
 */
public final class ChessGameManager {
    public enum Outcome { PLAYER_WIN, PLAYER_LOSS, DRAW, ABORTED }

    /** Walking further than this from the monster forfeits the game. */
    public static final double FORFEIT_DISTANCE = 12.0;
    private static final double WARN_DISTANCE = 9.0;
    /** Book / instant moves are delayed so the monster appears to think. */
    private static final int MIN_THINK_TICKS = 16;

    public static final class Session {
        public final int gameId;
        public final UUID playerId;
        public final ChessGame game = new ChessGame();
        @Nullable
        public final ChessMonsterEntity monster;
        boolean thinking;
        int searchToken;
        int pendingMove = Move.NONE;
        int pendingToken;
        int applyAtTick;
        int thinkStartTick;
        boolean warned;
        /** Night-6 rematch: weaker engine profile, grades count for the secret ending. */
        public final boolean rematch;
        /** Every move is graded by {@link MoveGrader} on the grading thread. */
        public final boolean graded;
        /** Grade per ply (index = ply), null = not graded yet. Server thread. */
        public final List<MoveGrade> grades = new ArrayList<>();
        /** Grades the player earned in this game (bit mask). Server thread. */
        public int playerGradeMask;
        // grading-thread only: did each colour have a forced mate after its previous move?
        final boolean[] mateAfterLast = new boolean[2];
        /** v3, server thread: consecutive own moves giving check per colour (for CHECKWAVE). */
        final int[] checkStreak = new int[2];
        /** v3, server thread: variant per ply (sacrificed piece / check streak), resent on reopen. */
        final List<Integer> variants = new ArrayList<>();
        /** v3: the EXTREME_BRILLIANT music is playing for this game. */
        boolean extremeMusic;

        Session(int gameId, UUID playerId, @Nullable ChessMonsterEntity monster, boolean rematch, boolean graded) {
            this.gameId = gameId;
            this.playerId = playerId;
            this.monster = monster;
            this.rematch = rematch;
            this.graded = graded;
        }

        @Nullable
        public MoveGrade gradeOf(int ply) {
            return ply >= 0 && ply < grades.size() ? grades.get(ply) : null;
        }

        public boolean isThinking() {
            return thinking;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final AtomicInteger GAME_IDS = new AtomicInteger(1);
    private static final AtomicInteger SEARCHING_GAME = new AtomicInteger(-1);
    private static ExecutorService executor;
    private static ExecutorService gradeExecutor;
    /** Created and used on the engine thread; other threads only call {@link Engine#stop()}. */
    private static volatile Engine engine;
    /** Created and used on the grading thread. */
    private static volatile MoveGrader grader;
    private static int graderGameId = -1;
    private static final Random ENGINE_RANDOM = new Random();
    private static MinecraftServer server;

    private ChessGameManager() {}

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(ModPayloads.ChessMove.TYPE, (payload, ctx) -> onMove(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(ModPayloads.ChessResign.TYPE, (payload, ctx) -> onResign(ctx.player(), payload));
        ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (Session session : new ArrayList<>(SESSIONS.values())) {
                SESSIONS.remove(session.playerId);
            }
            Engine e = engine;
            if (e != null) e.stop();
            MoveGrader g = grader;
            if (g != null) g.stop();
            server = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(ChessGameManager::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, srv) -> {
            Session s = SESSIONS.get(handler.player.getUUID());
            if (s != null) finish(s, Outcome.PLAYER_LOSS, "chess.thechesspeadoor.reason.disconnect");
        });
    }

    private static synchronized ExecutorService executor() {
        if (executor == null) {
            executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "TheChessPeaDoor-Engine");
                t.setDaemon(true);
                t.setPriority(Thread.NORM_PRIORITY - 1);
                return t;
            });
        }
        return executor;
    }

    private static synchronized ExecutorService gradeExecutor() {
        if (gradeExecutor == null) {
            gradeExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "TheChessPeaDoor-Grader");
                t.setDaemon(true);
                t.setPriority(Thread.MIN_PRIORITY);
                return t;
            });
        }
        return gradeExecutor;
    }

    // ------------------------------------------------------------------ queries

    public static boolean isInGame(Player player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    @Nullable
    public static Session get(Player player) {
        return SESSIONS.get(player.getUUID());
    }

    public static int activeGames() {
        return SESSIONS.size();
    }

    // ------------------------------------------------------------------ lifecycle

    /** Starts a new game against {@code monster} (may be null for a monster-less test game). */
    public static Session start(ServerPlayer player, @Nullable ChessMonsterEntity monster) {
        Session old = SESSIONS.get(player.getUUID());
        if (old != null) finish(old, Outcome.ABORTED, "chess.thechesspeadoor.reason.aborted");
        if (server == null) server = player.level().getServer();
        boolean rematch = monster != null && monster.getStage() == com.thechesspeadoor.story.NightProgress.REMATCH;
        // v3: every game is graded (night 2 and night 6 alike); the grader runs on its own low-priority thread
        boolean graded = true;
        Session s = new Session(GAME_IDS.getAndIncrement(), player.getUUID(), monster, rematch, graded);
        SESSIONS.put(player.getUUID(), s);
        sendOpen(player, s);
        HorrorSync.sync(player, false);
        return s;
    }

    /** Re-opens the board GUI for the player's running game (right-click on the monster). */
    public static boolean reopen(ServerPlayer player) {
        Session s = SESSIONS.get(player.getUUID());
        if (s == null) return false;
        sendOpen(player, s);
        return true;
    }

    private static void sendOpen(ServerPlayer player, Session s) {
        ServerPlayNetworking.send(player, new ModPayloads.ChessOpen(s.gameId, s.game.startFen(),
                List.copyOf(s.game.uciMoves()), s.thinking));
        for (int ply = 0; ply < s.grades.size(); ply++) {
            MoveGrade g = s.grades.get(ply);
            if (g != null) ServerPlayNetworking.send(player, new ModPayloads.ChessGrade(s.gameId, ply, g.ordinal(),
                    ply < s.variants.size() ? s.variants.get(ply) : 0));
        }
        if (s.extremeMusic && ServerPlayNetworking.canSend(player, ModPayloads.GradeMusic.TYPE)) {
            ServerPlayNetworking.send(player, new ModPayloads.GradeMusic(s.gameId, true));
        }
    }

    private static void sendUpdate(@Nullable ServerPlayer player, Session s) {
        if (player == null) return;
        ServerPlayNetworking.send(player, new ModPayloads.ChessUpdate(s.gameId, List.copyOf(s.game.uciMoves()), s.thinking));
    }

    /** The player loses the running game (attacked the monster, walked away, died...). */
    public static void forfeit(ServerPlayer player, String reasonKey) {
        Session s = SESSIONS.get(player.getUUID());
        if (s != null) finish(s, Outcome.PLAYER_LOSS, reasonKey);
    }

    /** Ends the player's game without a result (admin / monster vanished). */
    public static void abort(UUID playerId, String reasonKey) {
        Session s = SESSIONS.get(playerId);
        if (s != null) finish(s, Outcome.ABORTED, reasonKey);
    }

    private static void finish(Session s, Outcome outcome, String reasonKey) {
        if (SESSIONS.get(s.playerId) != s) return;
        SESSIONS.remove(s.playerId);
        if (s.thinking && SEARCHING_GAME.get() == s.gameId) {
            Engine e = engine;
            if (e != null) e.stop();
        }
        s.thinking = false;
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(s.playerId);
        if (player != null) {
            int code = switch (outcome) {
                case PLAYER_WIN -> ModPayloads.ChessClose.WIN;
                case PLAYER_LOSS -> ModPayloads.ChessClose.LOSS;
                case DRAW -> ModPayloads.ChessClose.DRAW;
                case ABORTED -> ModPayloads.ChessClose.ABORTED;
            };
            if (s.extremeMusic && ServerPlayNetworking.canSend(player, ModPayloads.GradeMusic.TYPE)) {
                ServerPlayNetworking.send(player, new ModPayloads.GradeMusic(s.gameId, false));
            }
            s.extremeMusic = false;
            ServerPlayNetworking.send(player, new ModPayloads.ChessClose(s.gameId, code, reasonKey));
            String resultKey = switch (outcome) {
                case PLAYER_WIN -> "chess.thechesspeadoor.result.win";
                case PLAYER_LOSS -> "chess.thechesspeadoor.result.loss";
                case DRAW -> "chess.thechesspeadoor.result.draw";
                case ABORTED -> "chess.thechesspeadoor.result.aborted";
            };
            player.sendSystemMessage(Component.translatable(resultKey, Component.translatable(reasonKey))
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            HorrorSync.sync(player, false);
        }
        if (s.monster != null && !s.monster.isRemoved()) {
            s.monster.onChessFinished(player, outcome);
        }
    }

    // ------------------------------------------------------------------ moves

    private static void onMove(ServerPlayer player, ModPayloads.ChessMove msg) {
        Session s = SESSIONS.get(player.getUUID());
        if (s == null || s.gameId != msg.gameId()) {
            ServerPlayNetworking.send(player, new ModPayloads.ChessClose(msg.gameId(), ModPayloads.ChessClose.ABORTED,
                    "chess.thechesspeadoor.reason.aborted"));
            return;
        }
        if (s.thinking || s.game.sideToMove() != Position.WHITE) {
            sendUpdate(player, s);
            return;
        }
        int move = s.game.position().parseUci(msg.uci());
        Position before = s.game.position().copy();
        if (move == Move.NONE || !s.game.play(move)) {
            sendUpdate(player, s); // resync the client
            return;
        }
        submitGrade(s, before, move, s.game.uciMoves().size() - 1, true);
        afterMove(player, s);
    }

    private static void onResign(ServerPlayer player, ModPayloads.ChessResign msg) {
        Session s = SESSIONS.get(player.getUUID());
        if (s != null && s.gameId == msg.gameId()) {
            finish(s, Outcome.PLAYER_LOSS, "chess.thechesspeadoor.reason.resign");
        }
    }

    private static void afterMove(@Nullable ServerPlayer player, Session s) {
        GameStatus status = s.game.status();
        if (status.isOver()) {
            sendUpdate(player, s);
            Outcome o;
            if (status == GameStatus.CHECKMATE) {
                // the side to move is mated
                o = s.game.sideToMove() == Position.BLACK ? Outcome.PLAYER_WIN : Outcome.PLAYER_LOSS;
            } else {
                o = Outcome.DRAW;
            }
            String reason = switch (status) {
                case CHECKMATE -> "chess.thechesspeadoor.reason.checkmate";
                case STALEMATE -> "chess.thechesspeadoor.reason.stalemate";
                case DRAW_FIFTY_MOVE -> "chess.thechesspeadoor.reason.fifty";
                case DRAW_REPETITION -> "chess.thechesspeadoor.reason.repetition";
                case DRAW_INSUFFICIENT_MATERIAL -> "chess.thechesspeadoor.reason.material";
                default -> "chess.thechesspeadoor.reason.aborted";
            };
            finish(s, o, reason);
            return;
        }
        if (s.game.sideToMove() == Position.BLACK) {
            requestEngineMove(s);
        }
        sendUpdate(player, s);
    }

    private static void requestEngineMove(Session s) {
        s.thinking = true;
        int token = ++s.searchToken;
        s.thinkStartTick = server == null ? 0 : server.getTickCount();
        final Position copy = s.game.position().copy();
        final long timeMs = ModConfig.get().engineMoveTimeMs;
        final EngineProfile profile = s.rematch ? EngineProfile.REMATCH : EngineProfile.FULL;
        final int gameId = s.gameId;
        final MinecraftServer srv = server;
        executor().execute(() -> {
            SearchResult result = null;
            SEARCHING_GAME.set(gameId);
            try {
                if (engine == null) {
                    engine = new Engine(32, new Random());
                }
                result = profile.choose(engine, copy, timeMs, ENGINE_RANDOM);
            } catch (Throwable t) {
                TheChessPeaDoor.LOGGER.error("Chess engine failed", t);
            } finally {
                SEARCHING_GAME.set(-1);
            }
            final int move = result == null ? Move.NONE : result.move();
            if (srv != null) {
                srv.execute(() -> onEngineResult(s, token, move));
            }
        });
    }

    private static void onEngineResult(Session s, int token, int move) {
        if (SESSIONS.get(s.playerId) != s || token != s.searchToken || !s.thinking) return;
        if (!s.game.position().isLegal(move)) {
            int[] legal = s.game.position().legalMoves();
            if (legal.length == 0) return;
            move = legal[0];
        }
        s.pendingMove = move;
        s.pendingToken = token;
        int now = server == null ? 0 : server.getTickCount();
        s.applyAtTick = Math.max(now, s.thinkStartTick + MIN_THINK_TICKS);
    }

    private static void applyPending(Session s) {
        int move = s.pendingMove;
        s.pendingMove = Move.NONE;
        s.thinking = false;
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(s.playerId);
        Position before = s.game.position().copy();
        if (!s.game.play(move)) {
            // should never happen: try again
            requestEngineMove(s);
            sendUpdate(player, s);
            return;
        }
        submitGrade(s, before, move, s.game.uciMoves().size() - 1, false);
        afterMove(player, s);
    }

    // ------------------------------------------------------------------ move grading

    private static void submitGrade(Session s, Position before, int move, int ply, boolean byPlayer) {
        if (!s.graded) return;
        while (s.grades.size() <= ply) s.grades.add(null);
        final int color = before.side;
        final int previousChecks = s.checkStreak[color];
        s.checkStreak[color] = s.game.position().inCheck() ? previousChecks + 1 : 0;
        final MinecraftServer srv = server;
        gradeExecutor().execute(() -> {
            MoveGrader.Analysis a = null;
            try {
                if (grader == null) grader = new MoveGrader();
                if (graderGameId != s.gameId) {
                    graderGameId = s.gameId;
                    grader.newGame();
                }
                a = grader.analyze(before, move, new MoveGrader.Context(byPlayer, s.mateAfterLast[color], previousChecks));
                s.mateAfterLast[color] = a.moverHasMate();
            } catch (Throwable t) {
                TheChessPeaDoor.LOGGER.error("Move grading failed", t);
            }
            final MoveGrader.Analysis result = a;
            if (srv != null && result != null) srv.execute(() -> onGraded(s, ply, byPlayer, result));
        });
    }

    private static void onGraded(Session s, int ply, boolean byPlayer, MoveGrader.Analysis a) {
        MoveGrade grade = a.grade();
        if (!byPlayer && grade == MoveGrade.UNCERTAIN) grade = MoveGrade.INTERESTING;
        while (s.grades.size() <= ply) s.grades.add(null);
        s.grades.set(ply, grade);
        int variant = a.grade() == grade ? a.variant() : 0;
        while (s.variants.size() <= ply) s.variants.add(0);
        s.variants.set(ply, variant);
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(s.playerId);
        if (player == null) return;
        if (ServerPlayNetworking.canSend(player, ModPayloads.ChessGrade.TYPE)) {
            ServerPlayNetworking.send(player, new ModPayloads.ChessGrade(s.gameId, ply, grade.ordinal(), variant));
        }
        boolean active = SESSIONS.get(s.playerId) == s;
        // v3: EXTREME_BRILLIANT is silent but starts its music, looping until this game ends
        if (grade == MoveGrade.EXTREME_BRILLIANT && active && !s.extremeMusic) {
            s.extremeMusic = true;
            if (ServerPlayNetworking.canSend(player, ModPayloads.GradeMusic.TYPE)) {
                ServerPlayNetworking.send(player, new ModPayloads.GradeMusic(s.gameId, true));
            }
        }
        if (!byPlayer) return;
        s.playerGradeMask |= grade.bit() | a.secretBits();
        if (grade == MoveGrade.ROOK_SACRIFICE) {
            // "HE SACRIFICES THE ROOOOOOK!" - loud, heard around the board
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.GRADE_ROOK_SACRIFICE,
                    net.minecraft.sounds.SoundSource.MASTER, 4.0F, 1.0F);
            MonsterLines.shout(player, MonsterLines.ROOK_SACRIFICE_SHOUT);
        }
        String line = MonsterLines.gradeReaction(grade, a.threatenedPiece());
        if (line != null && (active || grade.isSecret())) {
            MonsterLines.say(player, line);
        }
        if (s.rematch) {
            StoryMemory before = StoryMemory.get(player);
            StoryMemory after = before.withGameGrades(s.playerGradeMask);
            StoryMemory.set(player, after);
            if (after.secretEnding() && !before.secretEnding()) {
                player.sendSystemMessage(Component.translatable("chess.thechesspeadoor.secret_unlocked")
                        .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
                TheChessPeaDoor.LOGGER.info("{} unlocked the secret ending", player.getName().getString());
            }
        }
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer srv) {
        server = srv;
        if (SESSIONS.isEmpty()) return;
        int now = srv.getTickCount();
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            if (s.pendingMove != Move.NONE && s.pendingToken == s.searchToken && now >= s.applyAtTick) {
                applyPending(s);
                if (SESSIONS.get(s.playerId) != s) continue;
            }
            if ((now + s.gameId) % 10 != 0) continue;
            ServerPlayer player = srv.getPlayerList().getPlayer(s.playerId);
            if (player == null) {
                finish(s, Outcome.PLAYER_LOSS, "chess.thechesspeadoor.reason.disconnect");
                continue;
            }
            if (!player.isAlive()) {
                finish(s, Outcome.PLAYER_LOSS, "chess.thechesspeadoor.reason.died");
                continue;
            }
            ChessMonsterEntity m = s.monster;
            if (m != null) {
                if (m.isRemoved() || !m.isAlive()) {
                    finish(s, Outcome.ABORTED, "chess.thechesspeadoor.reason.monster_gone");
                    continue;
                }
                if (m.level() != player.level()) {
                    finish(s, Outcome.PLAYER_LOSS, "chess.thechesspeadoor.reason.walked_away");
                    continue;
                }
                double d = player.distanceTo(m);
                if (d > FORFEIT_DISTANCE) {
                    finish(s, Outcome.PLAYER_LOSS, "chess.thechesspeadoor.reason.walked_away");
                    continue;
                }
                if (d > WARN_DISTANCE) {
                    if (!s.warned) {
                        player.displayClientMessage(Component.translatable("chess.thechesspeadoor.warn_distance")
                                .withStyle(ChatFormatting.RED), true);
                        s.warned = true;
                    }
                } else {
                    s.warned = false;
                }
            }
            if ((now + s.gameId) % 20 == 0) {
                pacifyMobsAround(player);
            }
        }
    }

    /** No mob may target the player while a game is running. */
    private static void pacifyMobsAround(ServerPlayer player) {
        AABB box = player.getBoundingBox().inflate(48.0);
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, box, m -> !(m instanceof ChessMonsterEntity))) {
            if (mob.getTarget() == player) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
            if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                    && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
            if (mob.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT)
                    && player.getUUID().equals(mob.getBrain().getMemory(MemoryModuleType.ANGRY_AT).orElse(null))) {
                mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
            }
        }
    }
}
