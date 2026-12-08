package com.thechesspeadoor.test;

import com.thechesspeadoor.entity.creature.GoldenRookEntity;
import com.thechesspeadoor.entity.miner.PawnMinerEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModEntities;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** v4 in-game test: oak-log portal + Chess Realm, Golden Rook bartering, Pawn Miner, Chess Oak and Rookite gear. */
public class ChessPeaDoorV4Test implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorV4");
    final List<String> failures = new ArrayList<>();

    void check(boolean ok, String what) {
        LOG.info("[RESULT] {} : {}", ok ? "PASS" : "FAIL", what);
        if (!ok) failures.add(what);
    }

    static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("thechesspeadoor", id));
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("thechesspeadoor", id));
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runCommand("time set 6000");
            server.runCommand("difficulty normal");
            server.runCommand("gamerule mob_griefing true");
            server.runCommand("gamerule spawn_mobs true");
            pawnMiner(context, sp, server);
            gear(context, server);
            portal(context, sp, server);
            realm(context, sp, server);
        }
        if (!failures.isEmpty()) throw new AssertionError("v4 failures: " + failures);
    }

    private void pawnMiner(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
        server.runCommand("effect give @p resistance 99999 4 true");
        server.runCommand("effect give @p regeneration 99999 4 true");
        server.runCommand("tp @p 200.5 -60 200.5 180 10");
        context.waitTicks(40);
        sp.getClientWorld().waitForChunksRender();
        server.runCommand("fill 196 -61 196 204 -56 204 stone hollow");
        server.runCommand("setblock 200 -57 200 glowstone");
        UUID id = server.computeOnServer(s -> {
            PawnMinerEntity m = ModEntities.PAWN_MINER.create(s.overworld(), EntitySpawnReason.COMMAND);
            m.snapTo(200.5, -60, 185.5, 0, 0);
            s.overworld().addFreshEntity(m);
            return m.getUUID();
        });
        int inside = -1;
        boolean mined = false;
        for (int t = 0; t < 900 && inside < 0; t++) {
            context.waitTick();
            Object[] st = server.computeOnServer(s -> s.overworld().getEntity(id) instanceof PawnMinerEntity m
                    ? new Object[]{m.getX(), m.getZ(), m.getAction()} : null);
            if (st == null) break;
            mined |= st[2] == PieceAction.MINE;
            double x = (double) st[0], z = (double) st[1];
            if (x > 196 && x < 204 && z > 196 && z < 204) inside = t;
        }
        LOG.info("[RESULT] pawn miner: mined={}, got inside after {} ticks", mined, inside);
        check(mined && inside > 0, "Pawn Miner digs into the player's bunker");
        server.runCommand("tp @p 200.5 -60 199.5 180 15");
        context.waitTicks(10);
        context.takeScreenshot("v4_01_pawn_miner_inside");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill 196 -61 196 204 -56 204 air");
        server.runCommand("fill 196 -61 196 204 -61 204 grass_block");
    }

    private void gear(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @p 300.5 -60 300.5 0 0");
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(item("rookite_helmet")));
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(item("rookite_chestplate")));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(item("rookite_leggings")));
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(item("rookite_boots")));
            p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item("rookite_sword")));
            p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(item("rookite_shield")));
            String[] hot = {"rookite_pickaxe", "rookite_axe", "rookite_shovel", "rookite_hoe", "rookite_ingot", "raw_rookite", "chess_oak_planks", "chess_oak_log"};
            for (int i = 0; i < hot.length; i++) p.getInventory().setItem(i + 1, new ItemStack(item(hot[i]), 16 > 1 && i >= 4 ? 16 : 1));
        });
        context.waitTicks(5);
        double armor = server.computeOnServer(s -> (double) player(s).getArmorValue());
        float sword = server.computeOnServer(s -> {
            var mods = new ItemStack(item("rookite_sword")).get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
            final float[] dmg = {1.0F};
            if (mods != null) mods.forEach(EquipmentSlot.MAINHAND, (a, m) -> {
                if (a.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) dmg[0] += (float) m.amount();
            });
            return dmg[0];
        });
        LOG.info("[RESULT] rookite: full armour {}, sword damage {}", armor, sword);
        check(armor > 20.0 && sword > 8.0, "Rookite gear is better than netherite (armour > 20, sword > 8)");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("v4_02_rookite_gear");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        // chess oak tree
        server.runCommand("place feature thechesspeadoor:chess_oak 305 -60 308");
        server.runCommand("tp @p 305.5 -60 300.5 0 -10");
        context.waitTicks(20);
        boolean tree = server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(305, -60, 308)).is(block("chess_oak_log")));
        check(tree, "a Chess Oak tree grows (configured feature)");
        context.takeScreenshot("v4_03_chess_oak");
        server.runOnServer(s -> player(s).getInventory().clearContent());
        server.runOnServer(s -> {
            for (EquipmentSlot sl : EquipmentSlot.values()) player(s).setItemSlot(sl, ItemStack.EMPTY);
        });
    }

    private void portal(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("tp @p 400.5 -60 396.5 0 30");
        context.waitTicks(30);
        // 4x4 ring of oak logs with a 2x2 hole, then water poured into the hole
        server.runCommand("fill 399 -60 399 402 -60 402 oak_log");
        server.runCommand("fill 400 -60 400 401 -60 401 air");
        server.runCommand("fill 400 -61 400 401 -61 401 stone");
        for (int[] c : new int[][]{{400, 400}, {401, 400}, {400, 401}, {401, 401}}) {
            server.runCommand("setblock " + c[0] + " -60 " + c[1] + " water");
        }
        context.waitTicks(20);
        int portals = server.computeOnServer(s -> {
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(399, -61, 399, 402, -59, 402)) if (s.overworld().getBlockState(p).is(block("chess_portal"))) n++;
            return n;
        });
        LOG.info("[RESULT] portal blocks after pouring water: {}", portals);
        check(portals == 4, "water poured into a 4x4 oak-log ring becomes a Chess Realm portal");
        context.takeScreenshot("v4_04_portal");
        // walk into the portal
        server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
        server.runCommand("tp @p 400.9 -60 400.9 0 0");
        String dim = null;
        for (int t = 0; t < 200; t++) {
            context.waitTick();
            dim = server.computeOnServer(s -> player(s).level().dimension().identifier().toString());
            if (dim.contains("chess_realm")) break;
        }
        LOG.info("[RESULT] dimension after entering the portal: {}", dim);
        check(dim != null && dim.contains("chess_realm"), "entering the portal takes the player to the Chess Realm");
    }

    private void realm(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        context.waitTicks(60);
        sp.getClientWorld().waitForChunksRender();
        context.runOnClient(mc -> mc.options.hideGui = true);
        context.takeScreenshot("v4_05_chess_realm_arrival");
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.teleportTo(p.level(), p.getX(), p.getY() + 30, p.getZ(), java.util.Set.of(), 45, 35, true);
        });
        context.waitTicks(40);
        sp.getClientWorld().waitForChunksRender();
        context.takeScreenshot("v4_06_chess_realm_view");
        context.runOnClient(mc -> mc.options.hideGui = false);
        boolean returnPortal = server.computeOnServer(s -> {
            ServerLevel l = player(s).level();
            BlockPos c = player(s).blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-12, -40, -12), c.offset(12, 5, 12))) if (l.getBlockState(p).is(block("chess_portal"))) return true;
            return false;
        });
        check(returnPortal, "a return portal is built in the Chess Realm");
        // golden rook bartering
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.teleportTo(p.level(), p.getX(), p.getY() - 30, p.getZ(), java.util.Set.of(), 0, 10, true);
        });
        context.waitTicks(20);
        int got = 0;
        List<String> loot = new ArrayList<>();
        for (int round = 0; round < 4; round++) {
            UUID rook = server.computeOnServer(s -> {
                ServerPlayer p = player(s);
                GoldenRookEntity r = ModEntities.GOLDEN_ROOK.create(p.level(), EntitySpawnReason.COMMAND);
                r.snapTo(p.getX(), p.getY(), p.getZ() + 4, 180, 0);
                p.level().addFreshEntity(r);
                ItemEntity gold = new ItemEntity(p.level(), r.getX(), r.getY() + 0.3, r.getZ(), new ItemStack(Items.GOLD_INGOT));
                p.level().addFreshEntity(gold);
                return r.getUUID();
            });
            boolean bartered = false;
            List<String> early = new ArrayList<>();
            for (int t = 0; t < 200; t++) {
                context.waitTick();
                boolean now = server.computeOnServer(s -> player(s).level().getEntity(rook) instanceof GoldenRookEntity r && r.isBartering());
                if (bartered && !now && early.isEmpty()) {
                    // collect the reward right away (in water it floats off before the end of the window)
                    early.addAll(server.computeOnServer(s -> {
                        List<String> out = new ArrayList<>();
                        for (ItemEntity e : player(s).level().getEntitiesOfClass(ItemEntity.class, new AABB(player(s).blockPosition()).inflate(24))) {
                            if (!e.getItem().is(Items.GOLD_INGOT)) {
                                out.add(BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getPath() + "x" + e.getItem().getCount());
                                e.discard();
                            }
                        }
                        return out;
                    }));
                }
                bartered |= now;
                if (bartered && t % 10 == 0 && round == 0 && t < 60) context.takeScreenshot("v4_07_golden_rook_bartering");
                if (round == 0 && t % 20 == 0) LOG.info("[RESULT] rook dbg t={} {}", t, (Object) server.computeOnServer(s -> {
                    var e = player(s).level().getEntity(rook);
                    var golds = player(s).level().getEntitiesOfClass(ItemEntity.class, new AABB(player(s).blockPosition()).inflate(12));
                    return e == null ? "rook gone" : (e.position() + " bartering=" + ((GoldenRookEntity) e).isBartering() + " hand=" + ((GoldenRookEntity) e).getMainHandItem()
                            + " items=" + golds.stream().map(g -> g.getItem() + "@" + g.blockPosition().toShortString()).toList() + " player=" + player(s).blockPosition().toShortString());
                }));
            }
            List<String> drops = server.computeOnServer(s -> {
                ServerPlayer p = player(s);
                List<String> out = new ArrayList<>();
                for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(24))) {
                    if (!e.getItem().is(Items.GOLD_INGOT)) out.add(BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getPath() + "x" + e.getItem().getCount());
                    e.discard();
                }
                return out;
            });
            drops.addAll(early);
            if (bartered && !drops.isEmpty()) got++;
            loot.addAll(drops);
            server.runOnServer(s -> {
                if (player(s).level().getEntity(rook) != null) player(s).level().getEntity(rook).discard();
            });
        }
        LOG.info("[RESULT] golden rook barter loot over 4 trades: {}", loot);
        check(got >= 3, "Golden Rook takes thrown gold and gives loot back");
        // chess mobs spawn naturally in the realm (night)
        server.runCommand("time set 18000");
        context.waitTicks(600);
        int mobs = server.computeOnServer(s -> player(s).level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                new AABB(player(s).blockPosition()).inflate(96), m -> m.getType().builtInRegistryHolder().key().identifier().getNamespace().equals("thechesspeadoor")).size());
        LOG.info("[RESULT] chess mobs around in the realm after 30 s: {}", mobs);
        check(mobs > 0, "chess mobs spawn naturally in the Chess Realm");
    }
}
