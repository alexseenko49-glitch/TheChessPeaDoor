package com.thechesspeadoor.test;

import com.thechesspeadoor.client.screen.ChessScreen;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterPhase;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.BishopEntity;
import com.thechesspeadoor.entity.piece.KingEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.game.ChessGameManager;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.story.NightProgress;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * In-game gameplay test: bishop ambush dash speed, arrow knockback into a river, chess game with mob
 * protection, and the five night events triggered by command. Results are logged with the prefix
 * "[RESULT]" and failed checks throw.
 */
public class ChessPeaDoorGameplayTest implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorTest");

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runCommand("time set 1000");
            server.runCommand("difficulty normal");
            context.runOnClient(mc -> mc.options.hideGui = false);

            reportedBugs(context, sp, server);
            bishopDash(context, sp, server);
            bishopArrowIntoRiver(context, sp, server);
            chessGame(context, sp, server);
            nights(context, sp, server);
        }
    }

    static void survival(TestServerContext server, boolean on) {
        server.runOnServer(s -> player(s).setGameMode(on ? net.minecraft.world.level.GameType.SURVIVAL : net.minecraft.world.level.GameType.CREATIVE));
        LOG.info("[RESULT] game mode now {}", (Object) server.computeOnServer(s -> String.valueOf(player(s).isCreative())));
    }

    static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    static void check(boolean ok, String what) {
        LOG.info("[RESULT] {} : {}", ok ? "PASS" : "FAIL", what);
        if (!ok) throw new AssertionError(what);
    }

    // ------------------------------------------------------------------------- reported bugs

    private void reportedBugs(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        survival(server, true);
        server.runCommand("effect give @p resistance 9999 4 true");
        server.runCommand("effect give @p regeneration 9999 4 true");
        server.runCommand("time set 14000");

        // 1) sleeping at night must start tonight's event instead of skipping it
        server.runCommand("chesspeadoor reset @p");
        server.runCommand("tp @p 40.5 -60 40.5 0 0");
        server.runCommand("setblock 41 -60 42 red_bed[facing=south,part=foot]");
        server.runCommand("setblock 41 -60 43 red_bed[facing=south,part=head]");
        context.waitTicks(20); // let the sky darken after the time change
        String sleep = server.computeOnServer(s -> {
            var r = player(s).startSleepInBed(new net.minecraft.core.BlockPos(41, -60, 43));
            return r.left().map(pr -> "PROBLEM " + (pr.message() == null ? "" : pr.message().getString())).orElse("SLEPT");
        });
        context.waitTicks(40);
        boolean monsterAfterBed = server.computeOnServer(s -> monster(s) != null);
        LOG.info("[RESULT] bed at night: {} ; monster spawned: {}", sleep, monsterAfterBed);
        check(sleep.startsWith("PROBLEM") && monsterAfterBed, "sleeping before tonight's event starts it (no skipping the story)");

        // 2) night 1: the watcher must be visible in the dark
        context.runOnClient(mc -> mc.options.hideGui = true);
        for (int i = 0; i < 6; i++) {
            server.runCommand("place feature minecraft:oak " + (-114 + i * 6) + " -60 " + (18 + (i % 2) * 4));
        }
        server.runCommand("kill @e[type=thechesspeadoor:chess_monster]");
        server.runCommand("tp @p -99.5 -60 0.5 0 0");
        server.runCommand("chesspeadoor night 1 @p");
        server.runCommand("chesspeadoor trigger @p");
        context.waitTicks(40);
        Vec3 mpos = server.computeOnServer(s -> monster(s) == null ? null : monster(s).position());
        if (mpos != null) {
            float yaw = (float) Math.toDegrees(Math.atan2(-(mpos.x + 99.5), mpos.z - 0.5));
            server.runCommand(String.format(java.util.Locale.ROOT, "tp @p -99.5 -60 0.5 %.1f 0", yaw));
        }
        context.waitTicks(20);
        context.takeScreenshot("b01_night1_watcher_visible");
        double dist = mpos == null ? -1 : Math.hypot(mpos.x + 99.5, mpos.z - 0.5);
        LOG.info("[RESULT] night 1 watcher distance {}", String.format("%.1f", dist));
        check(dist > 0 && dist < 30, "night 1 watcher spawns close enough to be seen");
        context.runOnClient(mc -> mc.options.hideGui = false);
        server.runCommand("kill @e[type=thechesspeadoor:chess_monster]");

        // 3) the monster squeezes through a 1-wide, 2-high doorway
        // room with a 2-high interior (floor -61, air -60..-59, roof -58)
        server.runCommand("fill -40 -61 -44 -30 -58 -36 stone hollow");
        server.runCommand("fill -35 -60 -44 -35 -59 -44 air"); // 1x2 doorway on the north wall
        server.runCommand("setblock -33 -58 -38 glowstone");
        server.runCommand("tp @p -34.5 -60 -37.5 0 0");
        server.runCommand("tp @p -34.5 -60 -56.5 0 0");
        server.runCommand("chesspeadoor night 2 @p");
        server.runCommand("chesspeadoor trigger @p");
        context.waitTicks(20);
        server.runCommand("execute as @p run chesspeadoor decline");
        context.waitTicks(80); // counting 1..2..3 -> HUNTING
        server.runCommand("tp @p -34.5 -60 -37.5 0 0"); // hide inside the room
        UUID mid = server.computeOnServer(s -> monster(s).getUUID());
        LOG.info("[RESULT] door test monster phase {}", (Object) server.computeOnServer(s -> String.valueOf(monster(s).getPhase())));
        boolean inside = false;
        for (int t = 0; t < 400 && !inside; t++) {
            context.waitTick();
            inside = server.computeOnServer(s -> s.overworld().getEntity(mid) instanceof ChessMonsterEntity m
                    && m.getZ() > -43.5 && m.getZ() < -36.5 && m.getX() > -39.5 && m.getX() < -30.5);
        }
        server.runCommand("tp @p -34.5 -60 -39.5 180 15");
        context.waitTicks(10);
        context.takeScreenshot("b02_monster_through_door");
        LOG.info("[RESULT] monster got inside through the 1x2 door: {}", inside);
        check(inside, "the monster squeezes through a 1-block doorway");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill -40 -60 -44 -30 -58 -36 air");
        server.runCommand("chesspeadoor reset @p");
        server.runCommand("time set 1000");
        survival(server, false);
        context.waitTicks(5);
    }

    // ------------------------------------------------------------------------- bishop dash

    private void bishopDash(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        survival(server, true);
        server.runCommand("effect give @p resistance 9999 4 true");
        server.runCommand("effect give @p regeneration 9999 4 true");
        server.runCommand("place feature minecraft:oak 0 -60 22");
        server.runCommand("place feature minecraft:oak 6 -60 26");
        server.runCommand("tp @p 0.5 -60 0.5 0 0");
        UUID id = server.computeOnServer(s -> {
            BishopEntity b = ModEntities.BISHOP.create(s.overworld(), EntitySpawnReason.COMMAND);
            b.snapTo(3.5, -60, 30.5, 180, 0);
            s.overworld().addFreshEntity(b);
            return b.getUUID();
        });
        // let it find a tree and hide/peek while we look at it
        PieceAction seen = null;
        List<PieceAction> actions = new ArrayList<>();
        for (int t = 0; t < 120; t++) {
            context.waitTick();
            PieceAction a = server.computeOnServer(s -> s.overworld().getEntity(id) instanceof BishopEntity b ? b.getAction() : null);
            if (a != seen) { actions.add(a); seen = a; }
        }
        LOG.info("[RESULT] bishop actions while watched: {}", actions);
        context.takeScreenshot("g01_bishop_hiding_watched");
        // turn our back: the ambush should come
        server.runCommand("tp @p 0.5 -60 0.5 180 0");
        double maxStep = 0, dashTicks = 0, dashDist = 0;
        Vec3 prev = null;
        long prevTime = 0;
        boolean dashed = false;
        for (int t = 0; t < 900 && !(dashed && dashTicks > 0 && seen != PieceAction.DASH); t++) {
            context.waitTick();
            Object[] st = server.computeOnServer(s -> s.overworld().getEntity(id) instanceof BishopEntity b
                    ? new Object[]{b.position(), b.getAction(), s.overworld().getGameTime()} : null);
            if (st == null) {
                LOG.info("[RESULT] bishop gone at t={}: {}", t, (Object) server.computeOnServer(s -> {
                    var list = s.overworld().getEntitiesOfClass(BishopEntity.class, new net.minecraft.world.phys.AABB(-100, -70, -100, 100, 0, 100));
                    return "bishops nearby=" + list.size() + " ids=" + list.stream().map(b -> b.getUUID().equals(id) + "/" + b.getRemovalReason()).toList();
                }));
                break;
            }
            Vec3 pos = (Vec3) st[0];
            if (st[1] != seen || t % 100 == 0) LOG.info("[RESULT] bishop t={} action {} at {} target {}", t, st[1], pos,
                    (Object) server.computeOnServer(s -> s.overworld().getEntity(id) instanceof BishopEntity b && b.getTarget() != null ? b.getTarget().getName().getString() : "none"));
            seen = (PieceAction) st[1];
            long time = (long) st[2];
            if (seen == PieceAction.DASH && prev != null && time > prevTime) {
                dashed = true;
                double step = Math.hypot(pos.x - prev.x, pos.z - prev.z);
                maxStep = Math.max(maxStep, step / (time - prevTime));
                dashTicks += time - prevTime;
                dashDist += step;
                if (dashTicks == 3) context.takeScreenshot("g02_bishop_dash");
            }
            prev = pos;
            prevTime = time;
        }
        check(dashed, "bishop ambushed (dashed) when the player turned away");
        LOG.info("[RESULT] bishop dash: {} ticks, {} blocks, max {} blocks/tick (= {} blocks/10s)",
                dashTicks, String.format("%.2f", dashDist), String.format("%.3f", maxStep), String.format("%.1f", maxStep * 200));
        check(maxStep > 0.45 && maxStep < 0.55, "bishop dash speed ~0.5 blocks/tick (100 blocks / 10 s)");
        server.runCommand("kill @e[type=thechesspeadoor:bishop]");
        survival(server, false);
        context.waitTicks(5);
    }

    // ------------------------------------------------------------------------- arrow -> river

    private void bishopArrowIntoRiver(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        // a 3-deep, 8-wide "river" along z
        server.runCommand("fill 8 -63 -10 15 -61 20 water");
        server.runCommand("tp @p -6.5 -59 3.5 -90 10");
        UUID id = server.computeOnServer(s -> {
            BishopEntity b = ModEntities.BISHOP.create(s.overworld(), EntitySpawnReason.COMMAND);
            b.snapTo(4.5, -60, 3.5, 90, 0);
            s.overworld().addFreshEntity(b);
            return b.getUUID();
        });
        context.waitTicks(10);
        context.takeScreenshot("g03_bishop_before_arrow");
        // shoot an arrow owned by the player from the west (player is at x=-6.5)
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            net.minecraft.world.entity.projectile.arrow.Arrow arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(
                    s.overworld(), p, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
            arrow.snapTo(1.5, -58.8, 3.5);
            arrow.setDeltaMovement(3.0, 0.0, 0.0);
            s.overworld().addFreshEntity(arrow);
        });
        double startX = 4.5, maxX = startX;
        boolean inWater = false, died = false, stunned = false;
        for (int t = 0; t < 200; t++) {
            context.waitTick();
            Object[] st = server.computeOnServer(s -> {
                Entity e = s.overworld().getEntity(id);
                return e instanceof BishopEntity b && b.isAlive() ? new Object[]{b.getX(), b.isInWater(), b.getAction()} : null;
            });
            if (st == null) { died = true; break; }
            maxX = Math.max(maxX, (double) st[0]);
            inWater |= (boolean) st[1];
            stunned |= st[2] == PieceAction.STUNNED;
            if (t == 8) context.takeScreenshot("g04_bishop_flying");
            if (t == 40) context.takeScreenshot("g05_bishop_in_river");
        }
        LOG.info("[RESULT] arrow knockback distance {} blocks, inWater={}, stunned={}, died={}",
                String.format("%.1f", maxX - startX), inWater, stunned, died);
        check(stunned, "bishop stunned by the arrow");
        check(maxX - startX > 4.0, "bishop thrown back hard by the arrow");
        check(inWater, "bishop fell into the river");
        check(died, "bishop cannot swim and drowns");
        server.runCommand("fill 8 -63 -10 15 -61 20 grass_block replace water");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(5);
    }

    // ------------------------------------------------------------------------- chess

    private void chessGame(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        survival(server, true);
        server.runCommand("time set 18000");
        server.runCommand("tp @p 0.5 -60 -20.5 0 0");
        server.runCommand("chesspeadoor chess @p");
        context.waitForScreen(ChessScreen.class);
        context.waitTicks(10);
        context.takeScreenshot("g10_chess_open");
        int gameId = server.computeOnServer(s -> ChessGameManager.get(player(s)).gameId);
        // a zombie appears right next to the player: it must not attack during the game
        server.runOnServer(s -> {
            Zombie z = net.minecraft.world.entity.EntityType.ZOMBIE.create(s.overworld(), EntitySpawnReason.COMMAND);
            z.snapTo(1.5, -60, -19.5, 0, 0);
            s.overworld().addFreshEntity(z);
        });
        context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.ChessMove(gameId, "e2e4")));
        float health0 = server.computeOnServer(s -> player(s).getHealth());
        // wait for the engine's answer
        int waited = 0;
        while (waited < 400 && server.computeOnServer(s -> {
            ChessGameManager.Session ses = ChessGameManager.get(player(s));
            return ses != null && ses.isThinking();
        })) { context.waitTick(); waited++; }
        context.waitTicks(100);
        context.takeScreenshot("g11_chess_after_reply");
        float health1 = server.computeOnServer(s -> player(s).getHealth());
        boolean zombieTargets = server.computeOnServer(s -> s.overworld()
                .getEntitiesOfClass(Zombie.class, new AABB(-10, -64, -30, 10, -50, -10)).stream().anyMatch(z -> z.getTarget() != null));
        check(health1 >= health0, "player not damaged by mobs during the chess game (health " + health0 + " -> " + health1 + ")");
        check(!zombieTargets, "nearby zombie does not target the player during the game");
        // resign -> the monster counts 1..2..3 and hunts
        context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.ChessResign(gameId)));
        context.waitTicks(30);
        context.takeScreenshot("g12_chess_lost_counting");
        context.waitTicks(60);
        MonsterPhase phase = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
        LOG.info("[RESULT] phase after loss + 3 s: {}", phase);
        check(phase == MonsterPhase.HUNTING, "after a loss the monster counts to three and hunts");
        context.takeScreenshot("g13_hunting");
        server.runCommand("kill @e[type=!player]");
        survival(server, false);
        context.setScreen(() -> null);
        context.waitTicks(5);
    }

    static ChessMonsterEntity monster(MinecraftServer s) {
        List<ChessMonsterEntity> l = s.overworld().getEntitiesOfClass(ChessMonsterEntity.class, new AABB(-200, -100, -200, 200, 100, 200));
        return l.isEmpty() ? null : l.get(0);
    }

    // ------------------------------------------------------------------------- nights

    private void nights(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        survival(server, true);
        server.runCommand("time set 14000");
        for (int i = 0; i < 6; i++) {
            server.runCommand("place feature minecraft:oak " + (-20 + i * 7) + " -60 " + (30 + (i % 2) * 5));
        }
        // night 1
        server.runCommand("tp @p 0.5 -60 0.5 0 0");
        server.runCommand("chesspeadoor night 1 @p");
        server.runCommand("chesspeadoor trigger @p");
        MonsterPhase p1 = null;
        for (int w = 0; w < 60 && p1 != MonsterPhase.WATCHING; w++) {   // it may flee once stared at for 3 s
            context.waitTick();
            p1 = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
        }
        LOG.info("[RESULT] night 1 phase: {}", p1);
        context.takeScreenshot("g20_night1_watcher");
        check(p1 == MonsterPhase.WATCHING, "night 1: the monster watches from the trees");
        server.runCommand("kill @e[type=thechesspeadoor:chess_monster]");

        // night 2
        server.runCommand("chesspeadoor night 2 @p");
        server.runCommand("chesspeadoor trigger @p");
        context.waitTicks(60);
        MonsterPhase p2 = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
        LOG.info("[RESULT] night 2 phase: {}", p2);
        context.takeScreenshot("g21_night2_offer");
        check(p2 == MonsterPhase.OFFERING, "night 2: the monster offers a game");
        server.runCommand("chesspeadoor decline");
        context.waitTicks(10);
        server.runCommand("kill @e[type=thechesspeadoor:chess_monster]");
        context.waitTicks(10);

        // night 3: music then FRENZY at exactly 920 ticks
        server.runCommand("chesspeadoor night 3 @p");
        server.runCommand("chesspeadoor trigger @p");
        long musicStart = -1;
        int t = 0;
        for (; t < 800; t++) {
            context.waitTick();
            long mt = server.computeOnServer(s -> monster(s) == null ? -1L : monster(s).getMusicTicks());
            if (mt >= 0) { musicStart = mt; break; }
        }
        check(musicStart >= 0, "night 3: the monster turns the music on (after " + t + " ticks)");
        context.waitTicks(905);
        Object[] before = server.computeOnServer(s -> new Object[]{monster(s).getMusicTicks(), monster(s).getPhase()});
        context.waitTicks(20);
        Object[] after = server.computeOnServer(s -> new Object[]{monster(s).getMusicTicks(), monster(s).getPhase()});
        LOG.info("[RESULT] night 3: music tick {} -> {}, music tick {} -> {}", before[0], before[1], after[0], after[1]);
        check(before[1] == MonsterPhase.STALKING && after[1] == MonsterPhase.FRENZY, "night 3: FRENZY starts at the drop (0:46)");
        context.takeScreenshot("g22_night3_frenzy");
        server.runCommand("kill @e[type=thechesspeadoor:chess_monster]");
        server.runCommand("chesspeadoor music stop @p");
        context.waitTicks(10);

        // night 4: scream then BRILLIANT
        server.runCommand("chesspeadoor night 4 @p");
        server.runCommand("chesspeadoor trigger @p");
        MonsterPhase p4 = null;
        for (t = 0; t < 600 && p4 != MonsterPhase.SCREAMING; t++) {
            context.waitTick();
            p4 = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
        }
        context.waitTicks(15);
        context.takeScreenshot("g23_night4_scream");
        context.waitTicks(80);
        MonsterPhase p4b = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
        LOG.info("[RESULT] night 4: {} then {}", p4, p4b);
        check(p4 == MonsterPhase.SCREAMING && p4b == MonsterPhase.BRILLIANT, "night 4: BRILIAAANT scream then faster stage");
        server.runCommand("kill @e[type=thechesspeadoor:chess_monster]");
        context.waitTicks(10);

        // night 5: inside a house -> emerges through the floor, CHECK, pieces; kill the king -> mate
        server.runCommand("fill -4 -61 -24 4 -57 -16 oak_planks hollow");
        server.runCommand("tp @p 0.5 -60 -19.5 180 20");
        server.runCommand("chesspeadoor night 5 @p");
        server.runCommand("chesspeadoor trigger @p");
        MonsterPhase p5 = null;
        for (t = 0; t < 600 && p5 != MonsterPhase.EMERGING; t++) {
            context.waitTick();
            p5 = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
        }
        context.waitTicks(30);
        context.takeScreenshot("g24_night5_emerging_in_house");
        check(p5 == MonsterPhase.EMERGING, "night 5: the monster emerges through the floor");
        context.waitTicks(80);
        context.takeScreenshot("g25_night5_check");
        int pieces = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(AbstractChessPieceEntity.class,
                new AABB(-100, -100, -100, 100, 100, 100)).size());
        LOG.info("[RESULT] night 5 pieces summoned: {}", pieces);
        check(pieces >= 8, "night 5: CHECK summons the chess pieces");
        server.runCommand("fill -4 -61 -24 4 -57 -16 air");
        server.runCommand("tp @p 0.5 -60 -19.5 0 10");
        context.waitTicks(20);
        context.takeScreenshot("g26_night5_pieces");
        server.runOnServer(s -> s.overworld().getEntitiesOfClass(KingEntity.class, new AABB(-100, -100, -100, 100, 100, 100))
                .forEach(k -> k.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1000f)));
        context.waitTicks(40);
        context.takeScreenshot("g27_checkmate");
        context.waitTicks(80);
        int left = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(AbstractChessPieceEntity.class,
                new AABB(-100, -100, -100, 100, 100, 100), Entity::isAlive).size());
        int stage = server.computeOnServer(s -> NightProgress.get(player(s)).stage());
        LOG.info("[RESULT] after king death: pieces left {}, stage {}", left, stage);
        check(left == 0, "checkmate: every piece shatters");
        check(stage == 6, "checkmate advances the story to night 6 (rematch)");
    }
}
