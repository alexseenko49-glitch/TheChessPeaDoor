package com.thechesspeadoor.test;

import com.thechesspeadoor.client.screen.ArmyCommandScreen;
import com.thechesspeadoor.entity.army.ArmyOrder;
import com.thechesspeadoor.entity.army.ArmyRaid;
import com.thechesspeadoor.entity.army.WhiteKingEntity;
import com.thechesspeadoor.entity.army.WhitePieceEntity;
import com.thechesspeadoor.entity.city.ChessCitizenEntity;
import com.thechesspeadoor.entity.city.RookGuardEntity;
import com.thechesspeadoor.entity.creature.TrigonEntity;
import com.thechesspeadoor.entity.hostile.BlackSentinelEntity;
import com.thechesspeadoor.entity.hostile.TrianHunterEntity;
import com.thechesspeadoor.entity.piece.KingEntity;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.world.RealmClock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** v7 in-game test: realm structures, new mobs, Trian life, white pieces and the White King army. */
public class ChessPeaDoorV7Test implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorV7");
    final List<String> failures = new ArrayList<>();

    void check(boolean ok, String what) {
        LOG.info("[RESULT] {} : {}", ok ? "PASS" : "FAIL", what);
        if (!ok) failures.add(what);
    }

    static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }

    static ServerLevel realm(MinecraftServer s) { return RealmClock.realm(s); }

    static <T extends Entity> List<T> around(MinecraftServer s, Class<T> c, double r) {
        ServerPlayer p = player(s);
        return p.level().getEntitiesOfClass(c, new AABB(p.blockPosition()).inflate(r));
    }

    static void tp(TestServerContext server, double x, double y, double z, float yaw, float pitch) {
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.connection.teleport(x, y, z, yaw, pitch);
        });
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
            server.runCommand("chesspeadoor realm @p");
            context.waitTicks(80);
            server.runCommand("time set 1000");
            server.runCommand("gamerule spawn_mobs false");
            sp.getClientWorld().waitForChunksRender();
            context.runOnClient(mc -> mc.options.hideGui = true);
            BlockPos origin = server.computeOnServer(s -> player(s).blockPosition());
            LOG.info("[RESULT] realm origin {}", origin);

            // ---- Chess City
            server.runCommand("execute as @p at @p run chesspeadoor place chess_city");
            context.waitTicks(60);
            int citizens = server.computeOnServer(s -> around(s, ChessCitizenEntity.class, 96).size());
            int guards = server.computeOnServer(s -> around(s, RookGuardEntity.class, 96).size());
            LOG.info("[RESULT] city: citizens={} guards={}", citizens, guards);
            check(citizens >= 6, "chess city has >= 6 citizens");
            check(guards == 2, "chess city has 2 rook guards at the gate");
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
            });
            tp(server, origin.getX() - 14, origin.getY() + 48, origin.getZ() - 14, -45, 42);
            context.waitTicks(60);
            sp.getClientWorld().waitForChunksRender();
            context.takeScreenshot("v7_01_city_air");
            // gate guards close-up
            BlockPos g0 = server.computeOnServer(s -> around(s, RookGuardEntity.class, 128).get(0).blockPosition());
            tp(server, g0.getX() + 0.5, g0.getY() + 2, g0.getZ() - 7.5, 0, 10);
            context.waitTicks(40);
            context.takeScreenshot("v7_02_city_gate");
            // trading UI exists: citizens have offers
            int offers = server.computeOnServer(s -> {
                ChessCitizenEntity c = around(s, ChessCitizenEntity.class, 128).get(0);
                return c.getOffers().size();
            });
            check(offers > 0, "chess citizen has trades (" + offers + ")");
            // white pieces never attack: guard ignores a survival player
            server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
            context.waitTicks(60);
            float hp = server.computeOnServer(s -> player(s).getHealth());
            check(hp >= 19.9F, "rook guards ignore a peaceful player");
            server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));

            // ---- Black castle (far away so the city is out of the way)
            BlockPos castleAt = origin.offset(260, 0, 0);
            tp(server, castleAt.getX(), castleAt.getY() + 40, castleAt.getZ(), 0, 0);
            context.waitTicks(80);
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                int y = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
                p.connection.teleport(p.getX(), y + 1, p.getZ(), 0, 0);
            });
            context.waitTicks(20);
            server.runCommand("execute as @p at @p run chesspeadoor place black_castle");
            context.waitTicks(60);
            int sentinels = server.computeOnServer(s -> around(s, BlackSentinelEntity.class, 96).size());
            int kings = server.computeOnServer(s -> (int) around(s, KingEntity.class, 96).stream().filter(k -> k.getTags().contains("thechesspeadoor.castle_king")).count());
            LOG.info("[RESULT] castle: sentinels={} castle kings={}", sentinels, kings);
            check(sentinels >= 3, "black castle has sentinels");
            check(kings == 1, "black castle has a black king on the throne");
            BlockPos castleFloor = server.computeOnServer(s -> player(s).blockPosition());
            tp(server, castleFloor.getX() - 25, castleFloor.getY() + 28, castleFloor.getZ() - 25, -45, 35);
            context.waitTicks(60);
            sp.getClientWorld().waitForChunksRender();
            context.takeScreenshot("v7_03_black_castle");

            // ---- crypt + shrine + outpost
            BlockPos misc = origin.offset(0, 0, 200);
            tp(server, misc.getX(), misc.getY() + 40, misc.getZ(), 0, 0);
            context.waitTicks(60);
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                int y = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
                p.connection.teleport(p.getX(), y + 1, p.getZ(), 0, 0);
            });
            context.waitTicks(20);
            server.runCommand("execute as @p at @p run chesspeadoor place trian_shrine");
            context.waitTicks(20);
            BlockPos shrineFloor = server.computeOnServer(s -> player(s).blockPosition());
            tp(server, shrineFloor.getX() - 10, shrineFloor.getY() + 18, shrineFloor.getZ() - 10, -45, 45);
            context.waitTicks(40);
            context.takeScreenshot("v7_04_trian_shrine_day");

            // ---- creature lineup
            BlockPos line = origin.offset(-120, 0, 0);
            tp(server, line.getX(), line.getY() + 40, line.getZ(), 0, 0);
            context.waitTicks(60);
            BlockPos ground = server.computeOnServer(s -> {
                ServerPlayer p = player(s);
                int y = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
                return new BlockPos(p.getBlockX(), y, p.getBlockZ());
            });
            server.runCommand("fill " + (ground.getX() - 14) + " " + ground.getY() + " " + (ground.getZ() - 12) + " " + (ground.getX() + 14) + " " + (ground.getY() + 14) + " " + (ground.getZ() + 10) + " air");
            server.runCommand("fill " + (ground.getX() - 12) + " " + (ground.getY() - 1) + " " + (ground.getZ() + 2) + " " + (ground.getX() + 12) + " " + (ground.getY() - 1) + " " + (ground.getZ() + 10) + " thechesspeadoor:ivory_bricks");
            String[] ids = {"black_sentinel", "checker_wraith", "trian_hunter", "checker_boar", "ebony_hen", "chess_citizen", "rook_guard", "white_pawn", "white_knight", "white_bishop", "white_rook", "white_queen", "white_king"};
            for (int i = 0; i < ids.length; i++) {
                int x = ground.getX() - 12 + i * 2;
                server.runCommand("summon thechesspeadoor:" + ids[i] + " " + x + " " + ground.getY() + " " + (ground.getZ() + 6) + " {NoAI:1b,Rotation:[180f,0f],PersistenceRequired:1b}");
            }
            server.runCommand("summon thechesspeadoor:trigon " + (ground.getX() + 13) + " " + (ground.getY() + 2) + " " + (ground.getZ() + 6) + " {NoAI:1b}");
            tp(server, ground.getX() + 0.5, ground.getY() + 1.5, ground.getZ() - 9, 0, 8);
            context.waitTicks(40);
            context.takeScreenshot("v7_05_lineup");
            server.runCommand("kill @e[type=!player,distance=..40]");
            context.waitTicks(5);

            // ---- taming a white pawn with gold
            boolean tamed = server.computeOnServer(s -> {
                ServerPlayer p = player(s);
                p.setGameMode(GameType.SURVIVAL);
                WhitePieceEntity w = ModEntities.WHITE_PAWN.create(p.level(), EntitySpawnReason.COMMAND);
                w.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
                p.level().addFreshEntity(w);
                for (int i = 0; i < 40 && !w.isTame(); i++) {
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT, 1));
                    w.mobInteract(p, InteractionHand.MAIN_HAND);
                }
                boolean t = w.isTame() && w.isOwnedBy(p);
                // give it a sword
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                w.mobInteract(p, InteractionHand.MAIN_HAND);
                LOG.info("[RESULT] pawn holds {}", w.getMainHandItem());
                return t && w.hasSword();
            });
            check(tamed, "white pawn is tamed with gold and takes a sword");
            // untamed white rook next to a survival player: never attacks
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.setHealth(20F);
                WhitePieceEntity w = ModEntities.WHITE_ROOK.create(p.level(), EntitySpawnReason.COMMAND);
                w.snapTo(p.getX() - 2, p.getY(), p.getZ(), 0, 0);
                p.level().addFreshEntity(w);
            });
            context.waitTicks(100);
            check(server.computeOnServer(s -> player(s).getHealth()) >= 19.9F, "untamed white piece doesn't attack the player");
            server.runCommand("kill @e[type=!player,distance=..40]");
            server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));

            // ---- army: spawn, menu, guard, mine
            server.runCommand("execute as @p at @p run chesspeadoor army spawn");
            context.waitTicks(20);
            int members = server.computeOnServer(s -> around(s, WhitePieceEntity.class, 32).size());
            check(members >= 7, "army spawn creates a tamed army (" + members + ")");
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                WhiteKingEntity k = around(s, WhiteKingEntity.class, 32).get(0);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setShiftKeyDown(true);
                k.mobInteract(p, InteractionHand.MAIN_HAND);
                p.setShiftKeyDown(false);
            });
            context.waitTicks(30);
            boolean screen = context.computeOnClient(mc -> mc.screen instanceof ArmyCommandScreen);
            check(screen, "Shift+RMB on the white king opens the army menu");
            context.runOnClient(mc -> mc.options.hideGui = false);
            context.takeScreenshot("v7_06_army_menu");
            context.runOnClient(mc -> { mc.setScreen(null); mc.options.hideGui = true; });

            server.runCommand("execute as @p at @p run chesspeadoor army guard");
            context.waitTicks(20);
            long guarding = server.computeOnServer(s -> around(s, WhitePieceEntity.class, 40).stream().filter(w -> w.getOrder() == ArmyOrder.GUARD).count());
            check(guarding >= members - 1, "army guard order reaches the pieces (" + guarding + ")");
            // a hostile walks into the base -> the army kills it
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                LivingEntity z = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
                z.snapTo(p.getX() + 6, p.getY(), p.getZ() + 6, 0, 0);
                p.level().addFreshEntity(z);
            });
            context.waitTicks(200);
            int zombies = server.computeOnServer(s -> around(s, net.minecraft.world.entity.monster.zombie.Zombie.class, 40).size());
            check(zombies == 0, "guarding army kills a zombie inside the base");

            // base chest for miners
            BlockPos base = server.computeOnServer(s -> around(s, WhiteKingEntity.class, 40).get(0).blockPosition());
            server.runCommand("setblock " + (base.getX() + 2) + " " + base.getY() + " " + base.getZ() + " chest");
            server.runCommand("execute as @p at @p run chesspeadoor army mine");
            context.waitTicks(20);
            long mining = server.computeOnServer(s -> around(s, WhitePieceEntity.class, 60).stream().filter(w -> w.hasPickaxe() && w.effectiveOrder() == ArmyOrder.MINE).count());
            long wrongMiners = server.computeOnServer(s -> around(s, WhitePieceEntity.class, 60).stream().filter(w -> !w.hasPickaxe() && w.effectiveOrder() == ArmyOrder.MINE).count());
            check(mining >= 1 && wrongMiners == 0, "only pieces with pickaxes go mining (" + mining + " miners, " + wrongMiners + " without pickaxe)");
            context.waitTicks(1200);
            String minerInfo = server.computeOnServer(s -> {
                StringBuilder sb = new StringBuilder();
                for (WhitePieceEntity w : realm(s).getEntities(ModEntities.WHITE_PAWN, e -> true)) {
                    sb.append(w.blockPosition()).append(' ').append(w.minerStatus()).append(" bag=").append(w.bag().isEmpty() ? "empty" : "items").append("; ");
                }
                return sb.toString();
            });
            LOG.info("[RESULT] miners after 60 s: {}", minerInfo);
            boolean dug = server.computeOnServer(s -> realm(s).getEntities(ModEntities.WHITE_PAWN, e -> true).stream()
                    .anyMatch(w -> w.getY() < base.getY() - 4 || !w.bag().isEmpty()));
            check(dug, "miners dig down / carry ores after 60 s");

            // ---- natural structure lookup (log only)
            server.runOnServer(s -> {
                for (String id : new String[]{"black_outpost", "black_castle", "chess_city", "fallen_crypt", "trian_shrine"}) {
                    var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                            com.thechesspeadoor.TheChessPeaDoor.id("single/" + id));
                    LOG.info("[RESULT] natural {} nearest: {}", id,
                            com.thechesspeadoor.world.structure.RealmStructures.locate(realm(s), tag, origin, 3000));
                }
            });
            // ---- raid on the black castle: a fresh army 70 blocks from the castle
            server.runCommand("kill @e[type=thechesspeadoor:white_king]");
            server.runCommand("kill @e[type=thechesspeadoor:white_pawn]");
            tp(server, castleFloor.getX() - 70, castleFloor.getY() + 30, castleFloor.getZ(), -90, 0);
            context.waitTicks(60);
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                int y = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
                p.connection.teleport(p.getX(), y + 1, p.getZ(), -90, 0);
            });
            context.waitTicks(20);
            server.runCommand("execute as @p at @p run chesspeadoor army spawn");
            context.waitTicks(20);
            server.runCommand("execute as @p at @p run chesspeadoor army guard");
            context.waitTicks(20);
            server.runCommand("execute as @p at @p run chesspeadoor army raid_castle");
            context.waitTicks(40);
            String raidInfo = server.computeOnServer(s -> {
                WhiteKingEntity k = realm(s).getEntities(ModEntities.WHITE_KING, e -> true).get(0);
                ArmyRaid r = k.getRaid();
                return r == null ? "none" : r.phase + " -> " + r.target;
            });
            LOG.info("[RESULT] raid started: {}", raidInfo);
            check(!raidInfo.equals("none"), "raid_castle starts a raid towards a black castle");
            String last = raidInfo;
            for (int i = 0; i < 30; i++) {
                context.waitTicks(200);
                last = server.computeOnServer(s -> {
                    List<? extends WhiteKingEntity> ks = realm(s).getEntities(ModEntities.WHITE_KING, e -> true);
                    if (ks.isEmpty()) return "king gone";
                    WhiteKingEntity k = ks.get(0);
                    ArmyRaid r = k.getRaid();
                    return (r == null ? "done" : r.phase.toString()) + " king@" + k.blockPosition() + " order=" + k.getOrder();
                });
                LOG.info("[RESULT] raid t={}s: {}", (i + 1) * 10, last);
                if (last.startsWith("done") || last.startsWith("king gone")) break;
            }
            check(!raidInfo.equals("none") && !last.startsWith("MARCH"), "raid progressed past the march (" + last + ")");
            int castleKings = server.computeOnServer(s -> (int) realm(s).getEntities(ModEntities.KING, k -> k.getTags().contains("thechesspeadoor.castle_king")).size());
            LOG.info("[RESULT] castle kings alive after the raid: {}", castleKings);
            server.runOnServer(s -> {
                List<? extends WhiteKingEntity> ks = realm(s).getEntities(ModEntities.WHITE_KING, e -> true);
                if (!ks.isEmpty()) player(s).connection.teleport(ks.get(0).getX(), ks.get(0).getY() + 6, ks.get(0).getZ() - 10, 0, 25);
            });
            context.waitTicks(60);
            context.takeScreenshot("v7_08_after_raid");

            // ---- Trian life
            tp(server, shrineFloor.getX() + 6, shrineFloor.getY() + 10, shrineFloor.getZ() - 6, 45, 10);
            server.runCommand("gamerule spawn_mobs true");
            server.runCommand("execute as @p at @p run chesspeadoor trian");
            context.waitTicks(600);
            int trigons = server.computeOnServer(s -> around(s, TrigonEntity.class, 96).size());
            int hunters = server.computeOnServer(s -> around(s, TrianHunterEntity.class, 96).size());
            long otherHostiles = server.computeOnServer(s -> around(s, net.minecraft.world.entity.monster.Monster.class, 96).stream()
                    .filter(m -> !(m instanceof TrianHunterEntity) && !(m instanceof BlackSentinelEntity) && !m.getTags().contains("thechesspeadoor.castle_king")).count());
            LOG.info("[RESULT] Trian spawns: trigons={} hunters={} other monsters={}", trigons, hunters, otherHostiles);
            check(trigons > 0, "trigons spawn during Trian");
            context.takeScreenshot("v7_07_trian_shrine");
            // end Trian -> they dissolve
            server.runCommand("time set 1000");
            context.waitTicks(200);
            int left = server.computeOnServer(s -> around(s, TrigonEntity.class, 96).size() + around(s, TrianHunterEntity.class, 96).size());
            check(left == 0, "Trian creatures dissolve when Trian ends (" + left + " left)");
        }
        LOG.info("[RESULT] v7 failures: {}", failures);
    }
}
