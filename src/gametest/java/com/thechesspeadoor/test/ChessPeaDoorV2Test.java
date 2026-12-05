package com.thechesspeadoor.test;

import com.thechesspeadoor.block.entity.ChessStatueBlockEntity;
import com.thechesspeadoor.chess.MoveGrade;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterArmEntity;
import com.thechesspeadoor.entity.MonsterPhase;
import com.thechesspeadoor.entity.companion.CompanionKnightEntity;
import com.thechesspeadoor.entity.companion.KnightMood;
import com.thechesspeadoor.entity.piece.BishopEntity;
import com.thechesspeadoor.entity.piece.QueenEntity;
import com.thechesspeadoor.game.ChessGameManager;
import com.thechesspeadoor.lab.LabLayout;
import com.thechesspeadoor.lab.LabMechanics;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.story.NightProgress;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v2 in-game test: the chess lab (generation, 4941 keypad, generator knight: feeding + freeing),
 * night 6 rematch with move grading, night 7 secret (statue) and normal (scout) endings, night 8 siege,
 * chess gear. Logs "[RESULT]" lines; failed checks are collected and thrown at the end.
 */
public class ChessPeaDoorV2Test implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorV2");
    final List<String> failures = new ArrayList<>();

    void check(boolean ok, String what) {
        LOG.info("[RESULT] {} : {}", ok ? "PASS" : "FAIL", what);
        if (!ok) failures.add(what);
    }

    static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    static ChessMonsterEntity monster(MinecraftServer s) {
        List<ChessMonsterEntity> l = s.overworld().getEntitiesOfClass(ChessMonsterEntity.class,
                new AABB(-400, -100, -400, 400, 400, 400));
        return l.isEmpty() ? null : l.get(0);
    }

    static void mode(TestServerContext server, GameType t) {
        server.runOnServer(s -> player(s).setGameMode(t));
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("effect give @p resistance 99999 4 true");
            server.runCommand("effect give @p regeneration 99999 4 true");
            server.runCommand("effect give @p saturation 99999 4 true");
            boolean only = System.getenv("V2_ONLY_SIEGE") != null;
            if (!only) {
                lab(context, sp, server);
                gear(context, sp, server);
                rematch(context, sp, server);
                secretEnding(context, sp, server);
            }
            normalEnding(context, sp, server);
        }
        if (!failures.isEmpty()) throw new AssertionError("v2 failures: " + failures);
    }

    // ------------------------------------------------------------------------------------- lab

    private void lab(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("time set 6000");
        server.runCommand("tp @p 500.5 -60 500.5 0 0");
        context.waitTicks(20);
        mode(server, GameType.CREATIVE);
        server.runCommand("chesspeadoor lab @p");
        context.waitTicks(40);
        // origin: x = px + 3 - MAIN_SHAFT.x, z = pz - MAIN_SHAFT.z ; find y by the staff keypad
        BlockPos origin = server.computeOnServer(s -> {
            ServerLevel l = s.overworld();
            int ox = 500 + 3 - LabLayout.MAIN_SHAFT.getX(), oz = 500 - LabLayout.MAIN_SHAFT.getZ();
            for (int y = -64; y < 100; y++) {
                BlockPos o = new BlockPos(ox, y, oz);
                if (l.getBlockState(o.offset(LabLayout.STAFF_KEYPAD)).is(ModBlocks.LAB_KEYPAD)) return o;
            }
            return null;
        });
        check(origin != null, "lab generated (staff keypad found)");
        if (origin == null) return;
        LOG.info("[RESULT] lab origin {}", origin.toShortString());
        int glass = server.computeOnServer(s -> count(s.overworld(), origin, origin.offset(60, 12, 60), ModBlocks.LAB_GLASS));
        int cracked = server.computeOnServer(s -> count(s.overworld(), origin, origin.offset(60, 12, 60), ModBlocks.CRACKED_LAB_GLASS));
        int chests = server.computeOnServer(s -> count(s.overworld(), origin.offset(-2, -3, -2), origin.offset(62, 12, 62), net.minecraft.world.level.block.Blocks.CHEST));
        int pieces = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(com.thechesspeadoor.entity.piece.AbstractChessPieceEntity.class,
                new AABB(origin).inflate(70)).size());
        LOG.info("[RESULT] lab: glass {}, cracked glass {}, chests {}, dormant pieces {}", glass, cracked, chests, pieces);
        check(glass > 20 && cracked > 0 && chests >= 8 && pieces >= 6, "lab has chambers, a broken chamber, chests and dormant pieces");
        context.runOnClient(mc -> mc.options.hideGui = true);
        shot(context, server, origin.offset(12, 1, 11), 200, 10, "v2_01_lab_specimen_hall");
        shot(context, server, origin.offset(45, 2, 26), 180, 30, "v2_02_lab_observation_board");
        shot(context, server, origin.offset(40, 2, 57), -120, 15, "v2_03_lab_generator_hall");
        shot(context, server, origin.offset(30, 1, 45), 0, 10, "v2_04_lab_staff_keypad");

        CompanionKnightEntity knight0 = server.computeOnServer(s -> knight(s, origin));
        check(knight0 != null && knight0.getMood().isCaptive(), "captive knight lies in the generator chamber");
        float energy = knight0 == null ? -1 : knight0.getEnergy();
        LOG.info("[RESULT] knight energy {}", energy);
        check(Math.abs(energy - 0.66F) < 0.011F, "knight energy = 66% in 2026");

        // survival from here: the knight notices the player
        mode(server, GameType.SURVIVAL);
        server.runCommand(tp(origin.offset(44, 1, 50), 0, 0));
        context.waitTicks(60);
        KnightMood m1 = server.computeOnServer(s -> knight(s, origin).getMood());
        LOG.info("[RESULT] knight mood when player enters: {}", m1);

        // feeding through the hatch
        server.runOnServer(s -> {
            ServerLevel l = s.overworld();
            BlockPos h = origin.offset(LabLayout.HATCH);
            BlockState st = l.getBlockState(h);
            if (st.hasProperty(net.minecraft.world.level.block.TrapDoorBlock.OPEN)) {
                l.setBlock(h, st.setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true), 3);
            }
            ItemEntity bread = new ItemEntity(l, h.getX() + 0.5, h.getY() + 0.3, h.getZ() + 0.5, new ItemStack(Items.BREAD));
            bread.setDeltaMovement(0, -0.2, 0);
            l.addFreshEntity(bread);
        });
        List<KnightMood> moods = new ArrayList<>();
        for (int t = 0; t < 600; t++) {
            context.waitTick();
            KnightMood m = server.computeOnServer(s -> knight(s, origin).getMood());
            if (moods.isEmpty() || moods.get(moods.size() - 1) != m) moods.add(m);
            if (m == KnightMood.CAPTIVE_EATING && t % 5 == 0 && moods.size() < 6) {
                server.runCommand(tp(origin.offset(43, 1, 54), -90, 20));
                context.takeScreenshot("v2_05_knight_eating");
            }
            if (m == KnightMood.CAPTIVE_BUMP) break;
        }
        LOG.info("[RESULT] knight moods after feeding: {}", moods);
        check(moods.contains(KnightMood.CAPTIVE_EATING), "knight eats food dropped through the hatch");
        check(moods.contains(KnightMood.CAPTIVE_BUMP), "after eating the knight bumps the glass");

        // keypad: wrong code, then 4941
        server.runCommand(tp(origin.offset(30, 1, 46), 180, 10));
        context.waitTicks(5);
        BlockPos keypad = origin.offset(LabLayout.STAFF_KEYPAD);
        context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.KeypadCode(keypad, "1234")));
        context.waitTicks(10);
        boolean solvedWrong = server.computeOnServer(s -> LabMechanics.isKeypadSolvedNear(s.overworld(), keypad, 2));
        context.waitTicks(220);
        context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.KeypadCode(keypad, "4941")));
        context.waitTicks(10);
        boolean solved = server.computeOnServer(s -> LabMechanics.isKeypadSolvedNear(s.overworld(), keypad, 2));
        boolean doorOpen = server.computeOnServer(s -> {
            BlockState d = s.overworld().getBlockState(origin.offset(LabLayout.STAFF_DOOR));
            return d.hasProperty(net.minecraft.world.level.block.DoorBlock.OPEN) && d.getValue(net.minecraft.world.level.block.DoorBlock.OPEN);
        });
        LOG.info("[RESULT] keypad: wrong code solved={}, 4941 solved={}, staff door open={}", solvedWrong, solved, doorOpen);
        check(!solvedWrong && solved, "keypad rejects a wrong code and accepts 4941");

        // generator switch frees the knight
        server.runOnServer(s -> {
            BlockPos sw = origin.offset(LabLayout.SWITCH);
            LabMechanics.pullSwitch(player(s), sw, s.overworld().getBlockState(sw));
        });
        context.waitTicks(80);
        KnightMood freed = server.computeOnServer(s -> knight(s, origin).getMood());
        boolean glassGone = server.computeOnServer(s -> !s.overworld().getBlockState(origin.offset(LabLayout.CHAMBER_MIN).offset(0, 1, 0)).is(ModBlocks.LAB_GLASS));
        LOG.info("[RESULT] after switch: knight mood {}, chamber open {}", freed, glassGone);
        check(freed == KnightMood.FREED || freed == KnightMood.POUNCING, "generator shutdown frees the knight");
        shot(context, server, origin.offset(42, 1, 54), -90, 15, "v2_06_knight_freed");
        // the freed knight follows the player
        server.runCommand(tp(origin.offset(30, 1, 53), -90, 10));
        context.waitTicks(200);
        double d = server.computeOnServer(s -> (double) knight(s, origin).distanceTo(player(s)));
        LOG.info("[RESULT] companion distance after the player moved: {}", String.format(Locale.ROOT, "%.1f", d));
        check(d < 8, "freed knight follows its owner");
        server.runCommand("kill @e[type=thechesspeadoor:companion_knight]");
        context.runOnClient(mc -> mc.options.hideGui = false);
    }

    static CompanionKnightEntity knight(MinecraftServer s, BlockPos origin) {
        List<CompanionKnightEntity> l = s.overworld().getEntitiesOfClass(CompanionKnightEntity.class, new AABB(origin).inflate(90));
        return l.isEmpty() ? null : l.get(0);
    }

    static int count(ServerLevel l, BlockPos a, BlockPos b, net.minecraft.world.level.block.Block block) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(a, b)) if (l.getBlockState(p).is(block)) n++;
        return n;
    }

    static String tp(BlockPos p, float yaw, float pitch) {
        return String.format(Locale.ROOT, "tp @p %.1f %d %.1f %.1f %.1f", p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, pitch);
    }

    void shot(ClientGameTestContext context, TestServerContext server, BlockPos at, float yaw, float pitch, String name) {
        server.runCommand(tp(at, yaw, pitch));
        context.waitTicks(25);
        context.takeScreenshot(name);
    }

    // ------------------------------------------------------------------------------------- gear

    private void gear(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("tp @p 300.5 -60 300.5 0 0");
        mode(server, GameType.SURVIVAL);
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.getInventory().clearContent();
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.KNIGHT_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.KNIGHT_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.KNIGHT_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.KNIGHT_BOOTS));
            p.getInventory().setItem(0, new ItemStack(ModItems.BISHOP_SWORD));
            p.getInventory().setItem(1, new ItemStack(ModItems.KING_PICKAXE));
            p.getInventory().setItem(2, new ItemStack(ModItems.QUEEN_TRIBOW));
            p.getInventory().setItem(3, new ItemStack(ModItems.ROOK_SHIELD));
            p.getInventory().setItem(4, new ItemStack(ModItems.LAB_DOCUMENT));
            p.getInventory().setItem(5, new ItemStack(Items.ARROW, 64));
            p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.ROOK_SHIELD));
        });
        context.waitTicks(40);
        boolean jump = server.computeOnServer(s -> player(s).hasEffect(net.minecraft.world.effect.MobEffects.JUMP_BOOST));
        check(jump, "full knight armour gives Jump Boost");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("v2_07_knight_armor_third_person");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        // tribow: three arrows from one shot
        int arrowsBefore = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class,
                new AABB(250, -70, 250, 350, 0, 400)).size());
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            ItemStack bow = p.getInventory().getItem(2);
            bow.releaseUsing(s.overworld(), p, bow.getUseDuration(p) - 25);
        });
        context.waitTicks(3);
        int arrows = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class,
                new AABB(250, -70, 250, 350, 0, 400)).size()) - arrowsBefore;
        LOG.info("[RESULT] queen tribow arrows per shot: {}", arrows);
        check(arrows == 3, "queen tribow fires three arrows");
        // hotbar screenshot
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        context.waitTicks(10);
        context.takeScreenshot("v2_08_gear_hotbar");
        server.runOnServer(s -> player(s).getInventory().clearContent());
        server.runOnServer(s -> {
            for (EquipmentSlot sl : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) {
                player(s).setItemSlot(sl, ItemStack.EMPTY);
            }
        });
        server.runCommand("kill @e[type=arrow]");
    }

    // ------------------------------------------------------------------------------------- night 6

    private void rematch(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("time set 14000");
        server.runCommand("tp @p 0.5 -60 -40.5 0 0");
        mode(server, GameType.SURVIVAL);
        server.runCommand("chesspeadoor night 6 @p");
        context.waitTicks(20);
        server.runCommand("chesspeadoor chess @p");
        context.waitTicks(20);
        ChessGameManager.Session ses = server.computeOnServer(s -> ChessGameManager.get(player(s)));
        check(ses != null && ses.rematch && ses.graded, "night 6 starts a graded rematch game");
        if (ses == null) return;
        int gameId = ses.gameId;
        // 1. e4 then a blunder-ish 2. Qh5 then 3. Qxf7+ style moves: play whatever is legal and collect grades
        String[] moves = {"e2e4", "d1h5", "f1c4"};
        for (String mv : moves) {
            context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.ChessMove(gameId, mv)));
            int waited = 0;
            context.waitTicks(5);
            while (waited++ < 400 && server.computeOnServer(s -> {
                ChessGameManager.Session x = ChessGameManager.get(player(s));
                return x != null && x.isThinking();
            })) context.waitTick();
            context.waitTicks(60);
        }
        context.waitTicks(100);
        List<String> grades = server.computeOnServer(s -> {
            ChessGameManager.Session x = ChessGameManager.get(player(s));
            List<String> out = new ArrayList<>();
            if (x != null) for (MoveGrade g : x.grades) out.add(String.valueOf(g));
            return out;
        });
        LOG.info("[RESULT] night 6 grades per ply: {}", grades);
        check(grades.stream().filter(g -> !"null".equals(g)).count() >= 4, "moves of the rematch are graded");
        context.takeScreenshot("v2_09_rematch_grades");
        context.runOnClient(mc -> ClientPlayNetworking.send(new ModPayloads.ChessResign(gameId)));
        context.waitTicks(20);
        context.setScreen(() -> null);
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(10);
    }

    // ------------------------------------------------------------------------------------- night 7

    private void secretEnding(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("time set 14000");
        server.runCommand("tp @p 100.5 -60 100.5 0 0");
        mode(server, GameType.SURVIVAL);
        server.runCommand("chesspeadoor night 7 @p");
        server.runCommand("chesspeadoor secret true @p");
        server.runCommand("chesspeadoor trigger @p");
        float hp0 = server.computeOnServer(s -> player(s).getHealth());
        BlockPos statue = null;
        boolean petrifying = false;
        for (int t = 0; t < 900 && statue == null; t++) {
            context.waitTick();
            if (!petrifying) {
                petrifying = server.computeOnServer(s -> monster(s) != null && monster(s).getPhase() == MonsterPhase.PETRIFYING);
                if (petrifying) {
                    server.runOnServer(s -> {
                        ChessMonsterEntity m = monster(s);
                        ServerPlayer p = player(s);
                        double yaw = Math.toDegrees(Math.atan2(-(m.getX() - p.getX()), m.getZ() - p.getZ()));
                        p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) yaw, 0);
                    });
                    context.waitTicks(30);
                    context.takeScreenshot("v2_10_petrifying");
                }
            }
            if (t % 10 == 0) statue = server.computeOnServer(s -> findBlock(s.overworld(), new BlockPos(100, -60, 100), 12, ModBlocks.CHESS_STATUE));
        }
        float hp1 = server.computeOnServer(s -> player(s).getHealth());
        LOG.info("[RESULT] secret ending: petrifying seen {}, statue at {}, health {} -> {}", petrifying, statue, hp0, hp1);
        check(petrifying && statue != null, "secret night 7: the monster turns into a statue block");
        check(hp1 >= hp0, "the petrifying monster does no damage");
        int stage = server.computeOnServer(s -> NightProgress.get(player(s)).stage());
        check(stage == NightProgress.COMPLETED, "secret ending completes the story (stage " + stage + ")");
        if (statue != null) {
            BlockPos st = statue;
            server.runCommand(tp(st.offset(0, 0, -4), 0, 5));
            context.waitTicks(20);
            context.takeScreenshot("v2_11_statue");
            // mine it with a diamond pickaxe -> drops itself with the pose
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                p.gameMode.destroyBlock(st);
            });
            context.waitTicks(10);
            boolean dropped = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(st).inflate(3))
                    .stream().anyMatch(e -> e.getItem().is(ModBlocks.CHESS_STATUE.asItem())));
            check(dropped, "statue mined with a diamond pickaxe drops as an item");
            // place it back elsewhere and check the pose survived
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                ItemEntity ie = s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(st).inflate(3)).stream()
                        .filter(e -> e.getItem().is(ModBlocks.CHESS_STATUE.asItem())).findFirst().orElse(null);
                if (ie == null) return;
                p.setItemInHand(InteractionHand.MAIN_HAND, ie.getItem().copy());
                ie.discard();
                BlockPos target = new BlockPos(100, -61, 108);
                p.gameMode.useItemOn(p, s.overworld(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(target).add(0, 0.5, 0),
                                net.minecraft.core.Direction.UP, target, false));
            });
            context.waitTicks(10);
            String pose = server.computeOnServer(s -> s.overworld().getBlockEntity(new BlockPos(100, -60, 108)) instanceof ChessStatueBlockEntity be
                    ? be.getPose() + "@" + be.getPoseTime() : "none");
            LOG.info("[RESULT] re-placed statue pose: {}", pose);
            check(pose.startsWith("PETRIFYING"), "placed statue keeps its pose");
            server.runCommand(tp(new BlockPos(100, -60, 104), 0, 5));
            context.waitTicks(20);
            context.takeScreenshot("v2_12_statue_replaced");
        }
        server.runCommand("chesspeadoor reset @p");
        server.runCommand("chesspeadoor secret false @p");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(10);
    }

    static BlockPos findBlock(ServerLevel l, BlockPos c, int r, net.minecraft.world.level.block.Block b) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -4, -r), c.offset(r, 6, r))) {
            if (l.getBlockState(p).is(b)) return p.immutable();
        }
        return null;
    }

    // ------------------------------------------------------------------------------------- night 7/8 normal

    private void normalEnding(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("time set 14000");
        mode(server, GameType.SURVIVAL);
        // a tall tower base: room at y = 20 (80 blocks above the flat ground), window on the north side
        mode(server, GameType.CREATIVE);
        server.runCommand("tp @p -199.5 40 -201.5 180 0");
        context.waitTicks(60);
        sp.getClientWorld().waitForChunksRender();
        server.runCommand("fill -205 -61 -205 -195 18 -195 stone_bricks");
        server.runCommand("fill -205 19 -205 -195 23 -195 oak_planks hollow");
        server.runCommand("fill -201 20 -205 -200 21 -205 air");
        server.runCommand("setblock -200 22 -200 glowstone");
        server.runCommand("tp @p -199.5 20 -201.5 180 0");
        mode(server, GameType.SURVIVAL);
        boolean tower = server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(-200, 0, -200)).is(net.minecraft.world.level.block.Blocks.STONE_BRICKS));
        check(tower, "test tower built");
        server.runCommand("chesspeadoor night 7 @p");
        server.runCommand("chesspeadoor trigger @p");
        boolean scout = false;
        for (int t = 0; t < 400 && !scout; t++) {
            context.waitTick();
            if (t % 10 == 0) scout = server.computeOnServer(s -> !s.overworld().getEntitiesOfClass(BishopEntity.class,
                    new AABB(-300, -70, -300, -100, 100, -100), BishopEntity::isScout).isEmpty());
        }
        check(scout, "normal night 7: the monster sends a scout bishop");
        context.takeScreenshot("v2_13_scout_night");
        server.runCommand("kill @e[type=!player]");

        // night 8: siege of the learned base
        server.runCommand("chesspeadoor night 8 @p");
        server.runCommand("chesspeadoor trigger @p");
        List<MonsterPhase> phases = new ArrayList<>();
        int arms = 0;
        for (int t = 0; t < 1800; t++) {
            context.waitTick();
            if (t % 100 == 0) {
                server.runCommand("chesspeadoor status @p");
                LOG.info("[RESULT] siege t={} monster at {}", t, (Object) server.computeOnServer(s -> monster(s) == null ? "none" : monster(s).blockPosition().toShortString()));
            }
            if (t % 5 != 0) continue;
            MonsterPhase ph = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
            if (ph != null && (phases.isEmpty() || phases.get(phases.size() - 1) != ph)) {
                phases.add(ph);
                if (ph == MonsterPhase.CLIMBING) context.takeScreenshot("v2_14_climbing");
            }
            arms = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(MonsterArmEntity.class,
                    new AABB(-300, -70, -300, -100, 100, -100)).size());
            if (arms >= 2) break;
        }
        LOG.info("[RESULT] siege phases: {}, arms inside: {}", phases, arms);
        check(phases.contains(MonsterPhase.CLIMBING), "night 8: the monster climbs the tower wall");
        check(arms >= 2, "night 8: two long arms reach into the base");
        if (arms >= 2) {
            context.waitTicks(10);
            context.takeScreenshot("v2_15_arms_inside");
            // beat both arms (holding a block = 2 hits)
            server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 64)));
            for (int round = 0; round < 6; round++) {
                server.runOnServer(s -> {
                    ServerPlayer p = player(s);
                    for (MonsterArmEntity arm : s.overworld().getEntitiesOfClass(MonsterArmEntity.class,
                            new AABB(-300, -70, -300, -100, 100, -100))) {
                        p.attack(arm);
                        p.resetAttackStrengthTicker();
                    }
                });
                context.waitTicks(15);
                LOG.info("[RESULT] round {} arms/hits: {} ; {}", round, (Object) server.computeOnServer(s -> s.overworld().getEntitiesOfClass(MonsterArmEntity.class,
                        new AABB(-300, -70, -300, -100, 100, -100)).stream().map(a -> a.getHits() + "@" + a.blockPosition().toShortString()).toList().toString()),
                        (Object) server.computeOnServer(s -> monster(s) == null ? "-" : monster(s).getPhase().name()));
            }
            server.runCommand("chesspeadoor status @p");
            List<MonsterPhase> after = new ArrayList<>();
            for (int t = 0; t < 400; t++) {
                context.waitTick();
                MonsterPhase ph = server.computeOnServer(s -> monster(s) == null ? null : monster(s).getPhase());
                if (ph != null && (after.isEmpty() || after.get(after.size() - 1) != ph)) after.add(ph);
                if (ph == MonsterPhase.UNCONSCIOUS) break;
            }
            LOG.info("[RESULT] after beating both arms: {}", after);
            check(after.contains(MonsterPhase.UNCONSCIOUS), "both arms beaten at a > 70 block base: the monster falls unconscious");
            if (after.contains(MonsterPhase.UNCONSCIOUS)) {
                server.runOnServer(s -> {
                    ChessMonsterEntity m = monster(s);
                    ServerPlayer p = player(s);
                    p.connection.teleport(m.getX() + 8, m.getY(), m.getZ(), 90, 15);
                });
                context.waitTicks(20);
                context.takeScreenshot("v2_16_unconscious");
                // sword hit -> one shadow queen at a high base
                server.runOnServer(s -> {
                    ServerPlayer p = player(s);
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                    p.resetAttackStrengthTicker();
                    p.attack(monster(s));
                });
                context.waitTicks(60);
                int queens = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(QueenEntity.class,
                        new AABB(-300, -70, -300, -100, 100, -100), QueenEntity::isShadow).size());
                LOG.info("[RESULT] shadow queens after a sword hit (high base): {}", queens);
                check(queens == 1, "sword hit at a high base summons one shadow queen");
                context.takeScreenshot("v2_17_shadow_queen");
            }
        }
        server.runCommand("kill @e[type=!player]");
    }
}
