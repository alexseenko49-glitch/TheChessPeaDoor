package com.thechesspeadoor.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterPhase;
import com.thechesspeadoor.game.ChessGameManager;
import com.thechesspeadoor.story.HorrorSync;
import com.thechesspeadoor.story.NightDirector;
import com.thechesspeadoor.story.NightEvent;
import com.thechesspeadoor.story.NightProgress;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;


/** {@code /chesspeadoor ...} (op level 2, except {@code accept} / {@code decline}). */
public final class ModCommands {
    private ModCommands() {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> register(dispatcher, registryAccess));
    }

    private interface PlayerAction {
        int run(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException;
    }

    /** Adds "literal" and "literal <player>" variants requiring op level 2. */
    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name, PlayerAction action) {
        return Commands.literal(name)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(ctx -> action.run(ctx, ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> action.run(ctx, EntityArgument.getPlayer(ctx, "player"))));
    }

    /** v6 {@code /chesspeadoor trian}: jumps the Chess Realm clock to the start of the Trian of the current cycle. */
    private static int startTrian(CommandContext<CommandSourceStack> ctx) {
        var realm = com.thechesspeadoor.world.RealmClock.realm(ctx.getSource().getServer());
        if (realm == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.realm.failed"));
            return 0;
        }
        var clock = com.thechesspeadoor.world.RealmClock.get(realm);
        long t = clock.time();
        clock.setTime(t - com.thechesspeadoor.world.RealmClock.inCycle(t) + com.thechesspeadoor.world.RealmClock.TRIAN_START);
        com.thechesspeadoor.world.RealmClock.syncAll(realm);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.trian.success"), true);
        return 1;
    }

    /** v6 {@code /chesspeadoor realmtime}: prints the realm clock (phase, ticks into the cycle, mapped vanilla time). */
    private static int realmTime(CommandContext<CommandSourceStack> ctx) {
        var realm = com.thechesspeadoor.world.RealmClock.realm(ctx.getSource().getServer());
        if (realm == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.realm.failed"));
            return 0;
        }
        var clock = com.thechesspeadoor.world.RealmClock.get(realm);
        long t = clock.time();
        long inCycle = com.thechesspeadoor.world.RealmClock.inCycle(t);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.realmtime",
                Component.translatable(clock.phase().key()), inCycle, com.thechesspeadoor.world.RealmClock.CYCLE,
                t / com.thechesspeadoor.world.RealmClock.CYCLE, Math.floorMod(clock.vanillaTime(), 24000L)), false);
        return (int) inCycle;
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher, net.minecraft.commands.CommandBuildContext buildContext) {
        dispatcher.register(Commands.literal("chesspeadoor")
                .then(admin("status", (ctx, p) -> {
                    for (Component line : NightDirector.describe(p)) {
                        ctx.getSource().sendSuccess(() -> line, false);
                    }
                    return 1;
                }))
                .then(Commands.literal("night")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("stage", IntegerArgumentType.integer(1, com.thechesspeadoor.story.NightProgress.COMPLETED))
                                .executes(ctx -> setNight(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> setNight(ctx, EntityArgument.getPlayer(ctx, "player"))))))
                .then(admin("trigger", (ctx, p) -> {
                    NightProgress prog = NightProgress.get(p);
                    if (prog.isCompleted()) {
                        ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.trigger.completed", p.getDisplayName()));
                        return 0;
                    }
                    NightDirector.startEvent(p, prog.stage());
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.trigger.success",
                            prog.stage(), p.getDisplayName()), true);
                    return 1;
                }))
                .then(admin("chess", (ctx, p) -> {
                    ChessMonsterEntity m = NightDirector.startChessNow(p);
                    if (m == null) {
                        ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.chess.failed"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.chess.success", p.getDisplayName()), true);
                    return 1;
                }))
                .then(admin("pieces", (ctx, p) -> {
                    NightDirector.summonPiecesNow(p);
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.pieces.success", p.getDisplayName()), true);
                    return 1;
                }))
                .then(admin("reset", (ctx, p) -> {
                    NightDirector.cancelEvent(p.getUUID());
                    ChessGameManager.abort(p.getUUID(), "chess.thechesspeadoor.reason.aborted");
                    NightProgress.set(p, NightProgress.DEFAULT);
                    NightDirector.sendMusic(p, false, 0);
                    HorrorSync.sync(p, false);
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.reset.success", p.getDisplayName()), true);
                    return 1;
                }))
                .then(Commands.literal("music")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(admin("play", (ctx, p) -> music(ctx, p, true)))
                        .then(admin("stop", (ctx, p) -> music(ctx, p, false))))
                .then(Commands.literal("secret")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("unlocked", com.mojang.brigadier.arguments.BoolArgumentType.bool())
                                .executes(ctx -> setSecret(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> setSecret(ctx, EntityArgument.getPlayer(ctx, "player"))))))
                .then(admin("lab", ModCommands::buildLab))
                .then(admin("crystal", ModCommands::buildCrystal))
                .then(admin("realm", (ctx, p) -> {
                    boolean back = com.thechesspeadoor.world.ChessRealm.isRealm(p.level());
                    if (!com.thechesspeadoor.world.ChessRealm.sendThrough(p)) {
                        ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.realm.failed"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.translatable(back ? "commands.thechesspeadoor.realm.back"
                            : "commands.thechesspeadoor.realm.success", p.getDisplayName()), true);
                    return 1;
                }))
                .then(Commands.literal("trian")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ModCommands::startTrian))
                .then(Commands.literal("realmtime")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ModCommands::realmTime))
                .then(admin("boss", (ctx, p) -> {
                    var boss = com.thechesspeadoor.story.BossDirector.spawnFor(p);
                    if (boss == null) {
                        ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.boss.failed", p.getDisplayName()));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.boss.success", p.getDisplayName()), true);
                    return 1;
                }))
                .then(Commands.literal("grade")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("fen", com.mojang.brigadier.arguments.StringArgumentType.string())
                                .then(Commands.argument("move", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .executes(ModCommands::gradeMove))))
                .then(V7Commands.place())
                .then(V7Commands.army(buildContext))
                .then(V8Commands.base())
                .then(Commands.literal("accept").executes(ctx -> respond(ctx, true)))
                .then(Commands.literal("decline").executes(ctx -> respond(ctx, false))));
    }

    private static int setNight(CommandContext<CommandSourceStack> ctx, ServerPlayer p) {
        int stage = IntegerArgumentType.getInteger(ctx, "stage");
        NightDirector.cancelEvent(p.getUUID());
        NightProgress.set(p, new NightProgress(stage, -1L, -1L, false));
        HorrorSync.sync(p, false);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.night.success", p.getDisplayName(), stage), true);
        return 1;
    }

    private static int setSecret(CommandContext<CommandSourceStack> ctx, ServerPlayer p) {
        boolean unlocked = com.mojang.brigadier.arguments.BoolArgumentType.getBool(ctx, "unlocked");
        com.thechesspeadoor.story.StoryMemory.update(p, m -> m.withSecretEnding(unlocked));
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.secret.success", p.getDisplayName(),
                String.valueOf(unlocked)), true);
        return 1;
    }

    /** {@code /chesspeadoor lab}: builds a chess lab under the player (entrance shaft 3 blocks east). */
    private static int buildLab(CommandContext<CommandSourceStack> ctx, ServerPlayer p) {
        net.minecraft.server.level.ServerLevel level = p.level();
        net.minecraft.core.BlockPos pp = p.blockPosition();
        int ox = pp.getX() + 3 - com.thechesspeadoor.lab.LabLayout.MAIN_SHAFT.getX();
        int oz = pp.getZ() - com.thechesspeadoor.lab.LabLayout.MAIN_SHAFT.getZ();
        int size = com.thechesspeadoor.lab.LabLayout.SIZE;
        int lowest = Integer.MAX_VALUE;
        for (int[] o : new int[][]{{0, 0}, {size - 1, 0}, {0, size - 1}, {size - 1, size - 1}, {size / 2, size / 2}}) {
            lowest = Math.min(lowest, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, ox + o[0], oz + o[1]));
        }
        int y = Math.max(level.getMinY() + 8, lowest - com.thechesspeadoor.lab.ChessLabStructure.DEPTH);
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(ox, y, oz);
        int mainTop = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                ox + com.thechesspeadoor.lab.LabLayout.MAIN_SHAFT.getX(), oz + com.thechesspeadoor.lab.LabLayout.MAIN_SHAFT.getZ());
        int exitTop = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                ox + com.thechesspeadoor.lab.LabLayout.EXIT_SHAFT.getX(), oz + com.thechesspeadoor.lab.LabLayout.EXIT_SHAFT.getZ());
        new com.thechesspeadoor.lab.LabBuilder(level, origin, net.minecraft.world.level.levelgen.structure.BoundingBox.infinite(),
                mainTop, exitTop).build();
        net.minecraft.core.BlockPos shaft = origin.offset(com.thechesspeadoor.lab.LabLayout.MAIN_SHAFT);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.lab.success", origin.toShortString(),
                shaft.getX() + " " + mainTop + " " + shaft.getZ()), true);
        return 1;
    }

    /**
     * v3 {@code /chesspeadoor crystal}: builds a chess crystal (core, cluster, infected patch, infected mine with
     * miner spawn points) centred 18 blocks in front of the player.
     */
    private static int buildCrystal(CommandContext<CommandSourceStack> ctx, ServerPlayer p) {
        net.minecraft.server.level.ServerLevel level = p.level();
        net.minecraft.world.phys.Vec3 look = p.getLookAngle();
        double len = Math.sqrt(look.x * look.x + look.z * look.z);
        double fx = len < 1.0E-3 ? 0.0 : look.x / len, fz = len < 1.0E-3 ? 1.0 : look.z / len;
        int x = (int) Math.floor(p.getX() + fx * 18.0), z = (int) Math.floor(p.getZ() + fz * 18.0);
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        net.minecraft.core.BlockPos center = new net.minecraft.core.BlockPos(x, y, z);
        com.thechesspeadoor.infection.CrystalBuilder b = new com.thechesspeadoor.infection.CrystalBuilder(level, center,
                net.minecraft.world.level.levelgen.structure.BoundingBox.infinite(), false);
        b.build();
        net.minecraft.core.BlockPos core = b.corePos();
        net.minecraft.core.BlockPos shaft = center.offset(com.thechesspeadoor.infection.CrystalBuilder.RING, 0,
                -com.thechesspeadoor.infection.CrystalBuilder.RING + 2);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.crystal.success", core.toShortString(),
                shaft.getX() + " ~ " + shaft.getZ()), true);
        return 1;
    }

    /** {@code /chesspeadoor grade "<fen>" <uci>}: grades a move with the in-game grader (runs off-thread). */
    private static int gradeMove(CommandContext<CommandSourceStack> ctx) {
        String fen = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "fen");
        String uci = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "move");
        com.thechesspeadoor.chess.Position pos;
        try {
            pos = new com.thechesspeadoor.chess.Position(fen);
        } catch (RuntimeException e) {
            ctx.getSource().sendFailure(Component.literal("Bad FEN: " + e.getMessage()));
            return 0;
        }
        int move = pos.parseUci(uci);
        if (move == com.thechesspeadoor.chess.Move.NONE) {
            ctx.getSource().sendFailure(Component.literal("Illegal move " + uci));
            return 0;
        }
        CommandSourceStack source = ctx.getSource();
        net.minecraft.server.MinecraftServer server = source.getServer();
        final com.thechesspeadoor.chess.Position before = pos;
        Thread t = new Thread(() -> {
            com.thechesspeadoor.chess.MoveGrader.Analysis a = new com.thechesspeadoor.chess.MoveGrader().analyze(before, move, true, false);
            server.execute(() -> source.sendSuccess(() -> Component.literal(a.grade().symbol() + " ")
                    .append(Component.translatable(a.grade().translationKey()))
                    .append(" | best " + com.thechesspeadoor.chess.Move.toUci(a.bestMove()) + ", eval " + a.evalBefore()
                            + " -> " + a.evalAfter() + ", loss " + a.loss() + ", shallow loss " + a.shallowLoss()
                            + ", sacrifice " + a.sacrifice()
                            + (a.sacrificedPiece() >= 0 ? " (piece " + "PNBRQ".charAt(a.sacrificedPiece()) + ")" : "")
                            + (a.mateIn() > 0 ? ", mate in " + a.mateIn() : "")
                            + (a.givesCheck() ? ", check" : "") + ", rank " + a.grade().rank()), false));
        }, "TheChessPeaDoor-GradeCommand");
        t.setDaemon(true);
        t.start();
        return 1;
    }

    private static int music(CommandContext<CommandSourceStack> ctx, ServerPlayer p, boolean play) {
        NightDirector.sendMusic(p, play, play ? 0 : 40);
        ctx.getSource().sendSuccess(() -> Component.translatable(play ? "commands.thechesspeadoor.music.play"
                : "commands.thechesspeadoor.music.stop", p.getDisplayName()), true);
        return 1;
    }

    private static int respond(CommandContext<CommandSourceStack> ctx, boolean accept) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        ChessMonsterEntity monster = null;
        NightEvent ev = NightDirector.getEvent(p.getUUID());
        if (ev != null && ev.monster != null && !ev.monster.isRemoved() && ev.monster.getPhase() == MonsterPhase.OFFERING) {
            monster = ev.monster;
        } else {
            for (ChessMonsterEntity m : p.level().getEntitiesOfClass(ChessMonsterEntity.class, new AABB(p.blockPosition()).inflate(32.0),
                    m -> m.getPhase() == MonsterPhase.OFFERING && p.getUUID().equals(m.getTargetId()))) {
                monster = m;
                break;
            }
        }
        if (monster == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.no_offer"));
            return 0;
        }
        boolean ok = accept ? monster.acceptOffer(p) : monster.declineOffer(p);
        return ok ? 1 : 0;
    }
}
