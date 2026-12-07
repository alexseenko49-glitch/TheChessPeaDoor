package com.thechesspeadoor.test;

import com.thechesspeadoor.client.RealmSkyState;
import com.thechesspeadoor.world.RealmClock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** v6 in-game test: the Trian time of day in the Chess Realm (green sky, triangle, sleeping night -> Trian -> day). */
public class ChessPeaDoorV6Test implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorV6");
    final List<String> failures = new ArrayList<>();

    void check(boolean ok, String what) {
        LOG.info("[RESULT] {} : {}", ok ? "PASS" : "FAIL", what);
        if (!ok) failures.add(what);
    }

    static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    static String phase(MinecraftServer s) {
        ServerLevel realm = RealmClock.realm(s);
        return String.valueOf(RealmClock.phaseOf(RealmClock.get(realm).time()));
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runCommand("gamerule advance_time true");
            server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
            server.runCommand("chesspeadoor realm @p");
            context.waitTicks(80);
            sp.getClientWorld().waitForChunksRender();
            long overworldBefore = server.computeOnServer(s -> s.overworld().getDayTime());

            // Trian: jump to it, look at the eastern sky
            server.runCommand("chesspeadoor trian");
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.connection.teleport(p.getX(), p.getY() + 20, p.getZ(), -90, -20);
            });
            context.waitTicks(200);
            context.runOnClient(mc -> mc.options.hideGui = true);
            boolean inTrian = context.computeOnClient(mc -> RealmSkyState.inTrian);
            float blend = context.computeOnClient(mc -> RealmSkyState.trianBlend);
            LOG.info("[RESULT] server phase {}, client inTrian={} blend={}", (Object) server.computeOnServer(ChessPeaDoorV6Test::phase), inTrian, blend);
            check(inTrian && blend > 0.9F, "/chesspeadoor trian starts Trian and the client sees it");
            context.takeScreenshot("v6_01_trian_east");
            server.runOnServer(s -> player(s).connection.teleport(player(s).getX(), player(s).getY(), player(s).getZ(), -90, -60));
            context.waitTicks(10);
            context.takeScreenshot("v6_02_trian_high");
            server.runOnServer(s -> player(s).connection.teleport(player(s).getX(), player(s).getY(), player(s).getZ(), 0, 5));
            context.waitTicks(10);
            context.takeScreenshot("v6_03_trian_landscape");

            // night -> sleep -> wake in Trian
            server.runCommand("time set 14000");
            context.waitTicks(40);
            String night = server.computeOnServer(ChessPeaDoorV6Test::phase);
            BlockPos bed = server.computeOnServer(s -> {
                ServerPlayer p = player(s);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.setGameMode(GameType.SURVIVAL);
                ServerLevel l = p.level();
                BlockPos ground = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition());
                p.connection.teleport(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
                return ground;
            });
            server.runCommand(String.format("execute in thechesspeadoor:chess_realm run fill %d %d %d %d %d %d thechesspeadoor:chess_tiles", bed.getX() - 2, bed.getY() - 1, bed.getZ() - 2, bed.getX() + 2, bed.getY() - 1, bed.getZ() + 3));
            server.runCommand(String.format("execute in thechesspeadoor:chess_realm run setblock %d %d %d red_bed[facing=south,part=foot]", bed.getX(), bed.getY(), bed.getZ() + 1));
            server.runCommand(String.format("execute in thechesspeadoor:chess_realm run setblock %d %d %d red_bed[facing=south,part=head]", bed.getX(), bed.getY(), bed.getZ() + 2));
            context.waitTicks(20);
            long overworldBefore2 = server.computeOnServer(s -> s.overworld().getDayTime());
            String sleep = server.computeOnServer(s -> {
                var r = player(s).startSleepInBed(new BlockPos(bed.getX(), bed.getY(), bed.getZ() + 2));
                return r.left().map(pr -> "PROBLEM " + (pr.message() == null ? "" : pr.message().getString())).orElse("SLEEPING");
            });
            String woke = null;
            for (int t = 0; t < 400; t++) {
                context.waitTick();
                woke = server.computeOnServer(ChessPeaDoorV6Test::phase);
                if (!woke.equals(night) && !server.computeOnServer(s -> player(s).isSleeping())) break;
            }
            LOG.info("[RESULT] night phase {} ; sleep: {} ; woke into {}", night, sleep, woke);
            check(sleep.equals("SLEEPING") && "TRIAN".equals(woke), "sleeping at night in the realm wakes you into Trian");
            long overworldAfter = server.computeOnServer(s -> s.overworld().getDayTime());
            LOG.info("[RESULT] overworld day time across the realm sleep {} -> {}", overworldBefore2, overworldAfter);
            check(overworldAfter - overworldBefore2 < 1000, "realm sleeping does not skip the overworld clock");

            // sleep during Trian -> day
            context.waitTicks(20);
            String sleep2 = server.computeOnServer(s -> {
                var r = player(s).startSleepInBed(new BlockPos(bed.getX(), bed.getY(), bed.getZ() + 2));
                return r.left().map(pr -> "PROBLEM " + (pr.message() == null ? "" : pr.message().getString())).orElse("SLEEPING");
            });
            String woke2 = null;
            for (int t = 0; t < 400; t++) {
                context.waitTick();
                woke2 = server.computeOnServer(ChessPeaDoorV6Test::phase);
                if (!"TRIAN".equals(woke2) && !server.computeOnServer(s -> player(s).isSleeping())) break;
            }
            LOG.info("[RESULT] sleep in Trian: {} ; woke into {}", sleep2, woke2);
            check(sleep2.equals("SLEEPING") && "DAY".equals(woke2), "sleeping during Trian wakes you at the start of day");
            context.runOnClient(mc -> mc.options.hideGui = false);
        }
        if (!failures.isEmpty()) throw new AssertionError("v6 failures: " + failures);
    }
}
