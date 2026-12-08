package com.thechesspeadoor.test;

import com.thechesspeadoor.chess.MoveGrade;
import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import com.thechesspeadoor.entity.miner.CopperBishopMinerEntity;
import com.thechesspeadoor.entity.miner.DiamondRookMinerEntity;
import com.thechesspeadoor.entity.miner.GoldenKnightMinerEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.game.ChessGameManager;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * v3 in-game test: move-grade icons in the chess GUI, Chess Infection (lethal in Creative + Resistance V,
 * glue barrier, Chess Cannon cleansing), the three miners, the Diamond Bird and the Chess Spider.
 */
public class ChessPeaDoorV3Test implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorV3");
    final List<String> failures = new ArrayList<>();

    void check(boolean ok, String what) {
        LOG.info("[RESULT] {} : {}", ok ? "PASS" : "FAIL", what);
        if (!ok) failures.add(what);
    }

    static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    static void mode(TestServerContext server, GameType t) {
        server.runOnServer(s -> player(s).setGameMode(t));
    }

    static String tp(double x, double y, double z, float yaw, float pitch) {
        return String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch);
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamerule mob_griefing true");
            server.runCommand("gamerule mobGriefing true");
            grades(context, server);
            infection(context, sp, server);
            miners(context, sp, server);
            bird(context, sp, server);
            spider(context, sp, server);
            lethal(context, sp, server);
        }
        if (!failures.isEmpty()) throw new AssertionError("v3 failures: " + failures);
    }

    // ---------------------------------------------------------------------------- grades

    private void grades(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 14000");
        server.runCommand("tp @p 0.5 -60 -40.5 0 0");
        mode(server, GameType.SURVIVAL);
        server.runCommand("effect give @p resistance 99999 4 true");
        server.runCommand("chesspeadoor night 6 @p");
        server.runCommand("chesspeadoor chess @p");
        context.waitTicks(20);
        ChessGameManager.Session ses = server.computeOnServer(s -> ChessGameManager.get(player(s)));
        check(ses != null, "chess game started");
        if (ses == null) return;
        int gameId = ses.gameId;
        for (String mv : new String[]{"e2e4", "g1f3", "f1c4"}) {
            context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.ChessMove(gameId, mv)));
            context.waitTicks(5);
            int w = 0;
            while (w++ < 400 && server.computeOnServer(s -> {
                ChessGameManager.Session x = ChessGameManager.get(player(s));
                return x != null && x.isThinking();
            })) context.waitTick();
            context.waitTicks(50);
        }
        context.waitTicks(60);
        List<String> grades = server.computeOnServer(s -> {
            ChessGameManager.Session x = ChessGameManager.get(player(s));
            List<String> out = new ArrayList<>();
            if (x != null) for (MoveGrade g : x.grades) out.add(String.valueOf(g));
            return out;
        });
        LOG.info("[RESULT] grades of the first plies: {}", grades);
        check(!grades.isEmpty() && "BOOK".equals(grades.get(0)), "1.e4 is graded as an opening-book move");
        context.takeScreenshot("v3_01_grade_icons_gui");
        context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.ChessResign(gameId)));
        context.waitTicks(20);
        context.setScreen(() -> null);
        server.runCommand("kill @e[type=!player]");
        server.runCommand("chesspeadoor reset @p");
        server.runCommand("time set 6000");
        context.waitTicks(10);
    }

    // ---------------------------------------------------------------------------- infection

    private void infection(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        mode(server, GameType.CREATIVE);
        server.runCommand("tp @p 700.5 -60 700.5 0 10");
        context.waitTicks(60);
        sp.getClientWorld().waitForChunksRender();
        server.runCommand("chesspeadoor crystal @p");
        context.waitTicks(20);
        BlockPos core = server.computeOnServer(s -> find(s.overworld(), new BlockPos(700, -60, 718), 8, ModBlocks.CHESS_CRYSTAL_CORE));
        check(core != null, "chess crystal built (core found)");
        if (core == null) return;
        int infected0 = server.computeOnServer(s -> count(s.overworld(), core, 20, ModBlocks.INFECTED_GROUND));
        LOG.info("[RESULT] crystal core at {}, infected ground around: {}", core.toShortString(), infected0);
        context.runOnClient(mc -> mc.options.hideGui = true);
        server.runCommand(tp(700.5, -59, 700.5, 0, 12));
        context.waitTicks(30);
        context.takeScreenshot("v3_02_crystal");
        context.runOnClient(mc -> mc.options.hideGui = false);

        // glue ring protects a 3x3 patch next to the infected area
        int gx = core.getX() + 8, gz = core.getZ() + 8;
        server.runCommand(String.format(Locale.ROOT, "fill %d -61 %d %d -61 %d thechesspeadoor:chess_glue", gx - 2, gz - 2, gx + 2, gz + 2));
        server.runCommand(String.format(Locale.ROOT, "fill %d -61 %d %d -61 %d grass_block", gx - 1, gz - 1, gx + 1, gz + 1));
        // a control patch without glue at the same distance on the other side
        int cx = core.getX() - 8, cz = core.getZ() + 8;

        // let the infection spread for a while
        LOG.info("[RESULT] before spreading: glue patch infected {}, control patch infected {}",
                (Object) server.computeOnServer(s -> count(s.overworld(), new BlockPos(gx, -61, gz), 1, ModBlocks.INFECTED_GROUND)),
                (Object) server.computeOnServer(s -> count(s.overworld(), new BlockPos(cx, -61, cz), 1, ModBlocks.INFECTED_GROUND)));
        server.runCommand(tp(700.5, -60, 660.5, 0, 0));   // wait far away from the spreading infection
        for (int k = 0; k < 40; k++) {
            context.waitTicks(400);
            if (server.computeOnServer(s -> count(s.overworld(), new BlockPos(cx, -61, cz), 1, ModBlocks.INFECTED_GROUND)) >= 1) break;
            LOG.info("[RESULT] infection blocks within 30: {}", (Object) server.computeOnServer(s -> count(s.overworld(), core, 30, ModBlocks.INFECTED_GROUND)));
        }
        int infected1 = server.computeOnServer(s -> count(s.overworld(), core, 30, ModBlocks.INFECTED_GROUND));
        boolean gluePatchClean = server.computeOnServer(s -> count(s.overworld(), new BlockPos(gx, -61, gz), 1, ModBlocks.INFECTED_GROUND) == 0);
        int controlInfected = server.computeOnServer(s -> count(s.overworld(), new BlockPos(cx, -61, cz), 1, ModBlocks.INFECTED_GROUND));
        LOG.info("[RESULT] infection after 90 s: {} -> {} blocks; glue-ringed patch clean: {}; unprotected control patch infected blocks: {}",
                infected0, infected1, gluePatchClean, controlInfected);
        check(infected1 > infected0, "infection spreads over time");
        check(gluePatchClean && controlInfected > 0, "a glue ring protects the area inside it (the unprotected control patch got infected)");

        // chess cannon cleanses infected ground
        BlockPos target = server.computeOnServer(s -> {
            ServerLevel l = s.overworld();
            for (int dz = 6; dz <= 12; dz++) {
                for (int dx = -3; dx <= 3; dx++) {
                    int x = core.getX() + dx, z = core.getZ() - dz;
                    int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                    BlockPos p = new BlockPos(x, y, z);
                    if (l.getBlockState(p).is(ModBlocks.INFECTED_GROUND)) return p;
                }
            }
            return null;
        });
        LOG.info("[RESULT] cannon target {}", target);
        if (target != null) {
            mode(server, GameType.SURVIVAL);
            // stand on a glass pillar 4 blocks above the ground: safe from the infection below
            server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d glass", target.getX(), target.getY() + 1, target.getZ() - 7,
                    target.getX(), target.getY() + 3, target.getZ() - 7));
            server.runCommand(tp(target.getX() + 0.5, target.getY() + 4, target.getZ() - 6.5, 0, 28));
            server.runCommand("effect clear @p");
            context.waitTicks(10);
            int before = server.computeOnServer(s -> count(s.overworld(), target, 3, ModBlocks.INFECTED_GROUND));
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CHESS_CANNON));
                p.getMainHandItem().use(s.overworld(), p, InteractionHand.MAIN_HAND);
            });
            context.waitTicks(4);
            context.takeScreenshot("v3_04_cannon_shot");
            context.waitTicks(40);
            int after = server.computeOnServer(s -> count(s.overworld(), target, 3, ModBlocks.INFECTED_GROUND));
            LOG.info("[RESULT] chess cannon: infected blocks near the target {} -> {}", before, after);
            check(after < before, "a Chess Cannon shot cleanses infection");
        }
        mode(server, GameType.CREATIVE);
        server.runCommand("kill @e[type=!player]");
    }

    private void lethal(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        mode(server, GameType.CREATIVE);
        server.runCommand("tp @p 700.5 -60 690.5 0 10");
        context.waitTicks(40);
        BlockPos core = server.computeOnServer(s -> find(s.overworld(), new BlockPos(700, -60, 718), 8, ModBlocks.CHESS_CRYSTAL_CORE));
        if (core == null) { check(false, "crystal core still exists for the lethal test"); return; }
        // lethal even in Creative + Resistance V
        server.runCommand("effect give @p resistance 99999 4 true");
        float hp0 = server.computeOnServer(s -> player(s).getHealth());
        BlockPos stand = server.computeOnServer(s -> {
            for (BlockPos p : BlockPos.betweenClosed(core.offset(-8, -3, -8), core.offset(8, 3, 8))) {
                double d = Math.hypot(p.getX() - core.getX(), p.getZ() - core.getZ());
                if (d >= 4 && s.overworld().getBlockState(p).is(ModBlocks.INFECTED_GROUND)
                        && s.overworld().getBlockState(p.above()).isAir() && s.overworld().getBlockState(p.above(2)).isAir()) return p.immutable();
            }
            return null;
        });
        LOG.info("[RESULT] lethal test stands on {}", stand);
        boolean died = false;
        if (stand != null) {
            server.runCommand(tp(stand.getX() + 0.5, stand.getY() + 1, stand.getZ() + 0.5, 0, 30));
            for (int t = 0; t < 200 && !died; t++) {
                context.waitTick();
                died = server.computeOnServer(s -> player(s).isDeadOrDying());
                if (t == 20) context.takeScreenshot("v3_03_standing_in_infection");
                if (t % 20 == 0) LOG.info("[RESULT] lethal t={} hp={} inInfection={} pos={} creative={}", t,
                        (Object) server.computeOnServer(s -> player(s).getHealth()),
                        (Object) server.computeOnServer(s -> com.thechesspeadoor.infection.Infection.isInInfection(player(s))),
                        (Object) server.computeOnServer(s -> player(s).blockPosition().toShortString()),
                        (Object) server.computeOnServer(s -> player(s).isCreative()));
            }
        }
        LOG.info("[RESULT] creative+resistance V player on infected ground: died={} (health before {})", died, hp0);
        check(died, "infection kills even in Creative with Resistance V");
    }

    static BlockPos find(ServerLevel l, BlockPos c, int r, net.minecraft.world.level.block.Block b) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -4, -r), c.offset(r, 6, r))) {
            if (l.getBlockState(p).is(b)) return p.immutable();
        }
        return null;
    }

    static int count(ServerLevel l, BlockPos c, int r, net.minecraft.world.level.block.Block b) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 3, r))) if (l.getBlockState(p).is(b)) n++;
        return n;
    }

    static <T extends Mob> UUID spawn(MinecraftServer s, EntityType<T> type, double x, double y, double z) {
        T m = type.create(s.overworld(), EntitySpawnReason.COMMAND);
        m.snapTo(x, y, z, 0, 0);
        m.setPersistenceRequired();
        boolean ok = s.overworld().addFreshEntity(m);
        if (!ok) LOG.warn("[RESULT] addFreshEntity failed for {}", type);
        return m.getUUID();
    }

    // ---------------------------------------------------------------------------- miners

    private void miners(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("time set 6000");
        mode(server, GameType.CREATIVE);
        server.runCommand("tp @p -300.5 -60 -300.5 180 5");
        context.waitTicks(40);
        sp.getClientWorld().waitForChunksRender();
        // lineup screenshot (frozen)
        server.runOnServer(s -> {
            for (int i = 0; i < 3; i++) {
                EntityType<? extends Mob> t = i == 0 ? ModEntities.DIAMOND_ROOK_MINER : i == 1 ? ModEntities.GOLDEN_KNIGHT_MINER : ModEntities.COPPER_BISHOP_MINER;
                UUID id = spawn(s, t, -303.5 + i * 3, -60, -306.5);
                Mob m = (Mob) s.overworld().getEntity(id);
                m.setNoAi(true);
                m.setYRot(0);
                m.setYBodyRot(0);
                m.setYHeadRot(0);
            }
        });
        context.runOnClient(mc -> mc.options.hideGui = true);
        context.waitTicks(20);
        context.takeScreenshot("v3_05_miners");
        context.runOnClient(mc -> mc.options.hideGui = false);
        server.runCommand("kill @e[type=!player]");

        // diamond rook tunnels into a sealed stone bunker
        mode(server, GameType.SURVIVAL);
        server.runCommand("effect give @p resistance 99999 4 true");
        server.runCommand("effect give @p regeneration 99999 4 true");
        server.runCommand("fill -304 -61 -304 -297 -56 -297 stone hollow");
        server.runCommand(tp(-300.5, -60, -300.5, 0, 0));
        UUID rook = server.computeOnServer(s -> spawn(s, ModEntities.DIAMOND_ROOK_MINER, -300.5, -60, -315.5));
        boolean inside = false;
        boolean mined = false;
        for (int t = 0; t < 1200 && !inside; t++) {
            context.waitTick();
            if (t % 10 != 0) continue;
            Object[] st = server.computeOnServer(s -> s.overworld().getEntity(rook) instanceof DiamondRookMinerEntity r
                    ? new Object[]{r.getX(), r.getZ(), r.getAction()} : null);
            if (st == null) break;
            mined |= st[2] == PieceAction.MINE;
            if (t % 200 == 0) LOG.info("[RESULT] rook t={} at {},{} action {}", t, st[0], st[1], st[2]);
            double x = (double) st[0], z = (double) st[1];
            inside = x > -304 && x < -297 && z > -304 && z < -297;
        }
        LOG.info("[RESULT] diamond rook miner: mined={}, got into the bunker={}", mined, inside);
        check(mined && inside, "Diamond Rook Miner tunnels through the player's fortification");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill -304 -61 -304 -297 -56 -297 air");
        server.runCommand("fill -304 -61 -304 -297 -61 -297 grass_block");

        // golden knight: long leaps with a bonk, 3x1 strip break on landing
        server.runCommand(tp(-300.5, -60, -300.5, 0, 0));
        UUID knight = server.computeOnServer(s -> spawn(s, ModEntities.GOLDEN_KNIGHT_MINER, -300.5, -60, -330.5));
        int leaps = 0;
        PieceAction prev = null;
        double maxJump = 0;
        double lastX = 0, lastZ = 0;
        for (int t = 0; t < 600; t++) {
            context.waitTick();
            Object[] st = server.computeOnServer(s -> s.overworld().getEntity(knight) instanceof GoldenKnightMinerEntity k
                    ? new Object[]{k.getAction(), k.getX(), k.getZ()} : null);
            if (st == null) break;
            PieceAction a = (PieceAction) st[0];
            if (a == PieceAction.LEAP && prev != PieceAction.LEAP) {
                leaps++;
                lastX = (double) st[1];
                lastZ = (double) st[2];
                if (leaps == 1) context.takeScreenshot("v3_06_golden_knight_leap");
            }
            if (t % 100 == 50) {
                double px = -300.5 + ((t / 100) % 2 == 0 ? 16 : -16);
                server.runCommand(tp(px, -60, -300.5, 0, 0));
            }
            if (a != PieceAction.LEAP && prev == PieceAction.LEAP) {
                maxJump = Math.max(maxJump, Math.hypot((double) st[1] - lastX, (double) st[2] - lastZ));
            }
            prev = a;
        }
        LOG.info("[RESULT] golden knight miner: {} leaps in 30 s, longest {} blocks", leaps, String.format(Locale.ROOT, "%.1f", maxJump));
        check(leaps >= 3 && leaps <= 8 && maxJump > 4, "Golden Knight Miner makes long leaps about every 5 s");
        server.runCommand("kill @e[type=!player]");

        // copper bishop: 1x2 tunnel, two blocks placed in its charge path -> crash
        server.runCommand("fill -312 -61 -360 -308 -57 -320 stone");
        server.runCommand("fill -310 -60 -359 -310 -59 -321 air");
        server.runCommand("setblock -310 -58 -340 glowstone");
        server.runCommand(tp(-309.5, -60, -321.5, 180, 0));
        UUID bishop = server.computeOnServer(s -> spawn(s, ModEntities.COPPER_BISHOP_MINER, -309.5, -60, -358.5));
        boolean charging = false;
        for (int t = 0; t < 600 && !charging; t++) {
            context.waitTick();
            charging = server.computeOnServer(s -> s.overworld().getEntity(bishop) instanceof CopperBishopMinerEntity b
                    && b.getAction() == PieceAction.DASH);
        }
        double bz = server.computeOnServer(s -> s.overworld().getEntity(bishop) == null ? 0.0 : s.overworld().getEntity(bishop).getZ());
        int wall = (int) Math.floor(bz) + 6;
        if (charging) {
            server.runCommand(String.format(Locale.ROOT, "fill -310 -60 %d -310 -59 %d cobblestone", wall, wall));
        }
        boolean crashed = false, dead = false;
        for (int t = 0; t < 200 && !crashed; t++) {
            context.waitTick();
            Object st = server.computeOnServer(s -> s.overworld().getEntity(bishop) instanceof CopperBishopMinerEntity b && b.isAlive()
                    ? b.getAction() : null);
            if (st == null) { dead = true; break; }
            crashed = st == PieceAction.CRASHED;
        }
        LOG.info("[RESULT] copper bishop: charged={}, crashed into the 2 blocks={}, died from impact={}", charging, crashed, dead);
        check(charging && (crashed || dead), "Copper Bishop Miner charges and crashes into a 2-block barricade");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill -312 -61 -360 -308 -57 -320 air");
    }

    // ---------------------------------------------------------------------------- diamond bird

    private void bird(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("time set 14000");
        mode(server, GameType.SURVIVAL);
        server.runCommand("effect give @p resistance 99999 4 true");
        server.runCommand("effect give @p regeneration 99999 4 true");
        server.runCommand("tp @p 900.5 -60 900.5 0 -30");
        context.waitTicks(40);
        sp.getClientWorld().waitForChunksRender();
        UUID bird = server.computeOnServer(s -> spawn(s, ModEntities.DIAMOND_BIRD, 900.5, -44, 905.5));
        boolean carried = false;
        for (int t = 0; t < 1200 && !carried; t++) {
            context.waitTick();
            if (t == 40) context.takeScreenshot("v3_07_diamond_bird");
            carried = server.computeOnServer(s -> s.overworld().getEntity(bird) instanceof DiamondBirdEntity b && b.isCarrying());
        }
        check(carried, "Diamond Bird snatches the player");
        if (!carried) return;
        context.waitTicks(20);
        // sneaking does not let the player go
        context.runOnClient(mc -> mc.options.keyShift.setDown(true));
        context.waitTicks(20);
        context.runOnClient(mc -> mc.options.keyShift.setDown(false));
        boolean stillCarried = server.computeOnServer(s -> s.overworld().getEntity(bird) instanceof DiamondBirdEntity b && b.isCarrying()
                && player(s).getVehicle() == b);
        check(stillCarried, "sneaking does not free the carried player");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        context.waitTicks(5);
        context.takeScreenshot("v3_08_bird_carrying");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        // a cannon shot at the bird frees the player
        server.runOnServer(s -> {
            DiamondBirdEntity b = (DiamondBirdEntity) s.overworld().getEntity(bird);
            com.thechesspeadoor.entity.projectile.CannonShotEntity shot =
                    new com.thechesspeadoor.entity.projectile.CannonShotEntity(s.overworld(), player(s));
            shot.setPos(b.getX(), b.getY() + 3.0, b.getZ());
            shot.setDeltaMovement(0, -1.5, 0);
            s.overworld().addFreshEntity(shot);
        });
        boolean freed = false;
        for (int t = 0; t < 60 && !freed; t++) {
            context.waitTick();
            freed = server.computeOnServer(s -> player(s).getVehicle() == null);
        }
        check(freed, "a Chess Cannon shot frees the player from the Diamond Bird");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(80);
    }

    // ---------------------------------------------------------------------------- chess spider

    private void spider(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("time set 6000");
        mode(server, GameType.SURVIVAL);
        server.runCommand("effect give @p resistance 99999 4 true");
        server.runCommand("tp @p -600.5 -60 -600.5 0 0");
        context.waitTicks(40);
        sp.getClientWorld().waitForChunksRender();
        // a low room with a ceiling
        server.runCommand("fill -606 -61 -606 -594 -56 -594 stone_bricks hollow");
        server.runCommand("setblock -600 -57 -597 glowstone");
        server.runCommand("setblock -597 -57 -600 glowstone");
        server.runCommand(tp(-600.5, -60, -603.5, 0, -25));
        UUID spider = server.computeOnServer(s -> spawn(s, ModEntities.CHESS_SPIDER, -600.5, -60, -597.5));
        net.minecraft.core.Direction face = null;
        boolean ceilingOrWall = false;
        for (int t = 0; t < 600 && !ceilingOrWall; t++) {
            context.waitTick();
            if (t % 4 == 0) {
                server.runOnServer(s -> {   // walk around so it hears us
                    ServerPlayer p = player(s);
                    p.setSprinting(true);
                    p.gameEvent(net.minecraft.world.level.gameevent.GameEvent.STEP);
                });
            }
            face = server.computeOnServer(s -> s.overworld().getEntity(spider) instanceof ChessSpiderEntity c ? c.getClingFace() : null);
            ceilingOrWall = face != null && face != net.minecraft.core.Direction.DOWN;
        }
        LOG.info("[RESULT] chess spider cling face: {}", face);
        check(ceilingOrWall, "Chess Spider climbs onto a wall or the ceiling");
        context.takeScreenshot("v3_09_chess_spider");
        // fear of cannon light
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CHESS_CANNON));
            p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getMainHandItem()));
            p.getMainHandItem().use(s.overworld(), p, InteractionHand.MAIN_HAND);
        });
        boolean scared = false;
        for (int t = 0; t < 40 && !scared; t++) {
            context.waitTick();
            scared = server.computeOnServer(s -> s.overworld().getEntity(spider) instanceof ChessSpiderEntity c && c.isScared());
        }
        check(scared, "Chess Spider is scared of the Chess Cannon light");
        server.runCommand("kill @e[type=!player]");
    }
}
