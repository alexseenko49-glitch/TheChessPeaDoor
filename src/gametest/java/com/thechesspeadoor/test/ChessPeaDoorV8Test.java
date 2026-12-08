package com.thechesspeadoor.test;

import com.thechesspeadoor.client.screen.BaseCommandScreen;
import com.thechesspeadoor.entity.army.WhiteKingEntity;
import com.thechesspeadoor.entity.army.WhitePieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModBlocks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** v8 in-game test: feeding, dual wield, mine flag, loot delivery, crafting, crown base menu, houses. */
public class ChessPeaDoorV8Test implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorV8");
    final List<String> failures = new ArrayList<>();

    void check(boolean ok, String what) {
        LOG.info("[RESULT] {} : {}", ok ? "PASS" : "FAIL", what);
        if (!ok) failures.add(what);
    }

    static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }

    static List<WhitePieceEntity> pieces(MinecraftServer s) {
        ServerPlayer p = player(s);
        return p.level().getEntitiesOfClass(WhitePieceEntity.class, new AABB(p.blockPosition()).inflate(40));
    }

    static WhitePieceEntity nearestPawn(MinecraftServer s) {
        ServerPlayer p = player(s);
        return pieces(s).stream().filter(w -> !(w instanceof WhiteKingEntity))
                .min(Comparator.comparingDouble(w -> w.distanceToSqr(p))).orElseThrow();
    }

    static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack st : p.getInventory().getNonEquipmentItems()) if (st.is(item)) n += st.getCount();
        return n;
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
            server.runCommand("time set 1000");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("effect give @p resistance 100000 10 true");
            context.runOnClient(mc -> mc.options.hideGui = true);

            server.runCommand("execute as @p at @p run chesspeadoor army spawn");
            context.waitTicks(20);
            int members = server.computeOnServer(s -> pieces(s).size());
            check(members >= 7, "army spawned (" + members + ")");
            server.runCommand("execute as @p at @p run chesspeadoor army stay");
            context.waitTicks(10);

            // ---- §56 feeding
            String fed = server.computeOnServer(s -> {
                ServerPlayer p = player(s);
                WhitePieceEntity w = nearestPawn(s);
                w.setHealth(w.getMaxHealth() - 6);
                float before = w.getHealth();
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 4));
                w.mobInteract(p, InteractionHand.MAIN_HAND);
                return w.getAction() + " " + before + "->" + w.getHealth() + " bread=" + p.getMainHandItem().getCount();
            });
            check(fed.startsWith("EAT") && fed.endsWith("bread=3"), "feeding a piece with bread plays EAT and consumes it (" + fed + ")");
            context.waitTicks(8);
            context.takeScreenshot("v8_01_feeding");

            // ---- §53 dual wield
            String hands = server.computeOnServer(s -> {
                ServerPlayer p = player(s);
                WhitePieceEntity w = nearestPawn(s);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                w.mobInteract(p, InteractionHand.MAIN_HAND);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
                w.mobInteract(p, InteractionHand.MAIN_HAND);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                return w.getMainHandItem().getItem() + " / " + w.getOffhandItem().getItem();
            });
            check(hands.contains("sword") && hands.contains("pickaxe"), "sword + pickaxe held in both hands (" + hands + ")");
            context.waitTicks(10);
            context.takeScreenshot("v8_02_dual_wield");

            // ---- §50 mine flag
            BlockPos flagPos = server.computeOnServer(s -> player(s).blockPosition().east(3));
            server.runCommand("setblock " + flagPos.getX() + " " + flagPos.getY() + " " + flagPos.getZ() + " thechesspeadoor:mine_flag[facing=east]");
            context.waitTicks(5);
            boolean flag = server.computeOnServer(s -> player(s).level().getBlockState(flagPos).is(ModBlocks.MINE_FLAG));
            check(flag, "mine flag block places");
            context.waitTicks(10);
            context.takeScreenshot("v8_03_mine_flag");
            server.runCommand("setblock " + flagPos.getX() + " " + flagPos.getY() + " " + flagPos.getZ() + " air");

            // ---- §54 delivery
            server.runCommand("execute as @p at @p run chesspeadoor army delivery player");
            server.runCommand("execute as @p at @p run chesspeadoor army give_loot minecraft:iron_ingot 64");
            server.runCommand("execute as @p at @p run chesspeadoor army deliver");
            int got = 0;
            for (int i = 0; i < 20 && got < 64; i++) {
                context.waitTicks(20);
                got = server.computeOnServer(s -> count(player(s), Items.IRON_INGOT));
                if (i == 1) { context.runOnClient(mc -> mc.options.hideGui = false); context.takeScreenshot("v8_04_delivery"); context.runOnClient(mc -> mc.options.hideGui = true); }
            }
            check(got >= 64, "piece throws the loot to the player (" + got + " iron)");
            server.runCommand("clear @p");

            // ---- §55 crafting after decline
            BlockPos table = server.computeOnServer(s -> player(s).blockPosition().north(6));
            server.runCommand("setblock " + table.getX() + " " + table.getY() + " " + table.getZ() + " crafting_table");
            server.runOnServer(s -> {
                WhitePieceEntity w = nearestPawn(s);
                for (EquipmentSlot sl : EquipmentSlot.values()) if (sl != EquipmentSlot.BODY && sl != EquipmentSlot.SADDLE) w.setItemSlot(sl, ItemStack.EMPTY);
            });
            server.runCommand("execute as @p at @p run chesspeadoor army give_loot minecraft:iron_ingot 40");
            server.runCommand("execute as @p at @p run chesspeadoor army give_loot minecraft:stick 8");
            server.runCommand("execute as @p at @p run chesspeadoor army craft");
            String gear = "";
            for (int i = 0; i < 40; i++) {
                context.waitTicks(20);
                gear = server.computeOnServer(s -> {
                    WhitePieceEntity w = nearestPawn(s);
                    return w.getMainHandItem().getItem() + "|" + w.getOffhandItem().getItem() + "|" + w.getItemBySlot(EquipmentSlot.CHEST).getItem() + "|" + w.getAction();
                });
                if (i == 3) context.takeScreenshot("v8_05_crafting");
                if (gear.contains("sword") && gear.contains("chestplate")) break;
            }
            check(gear.contains("sword") && gear.contains("chestplate"), "declined piece crafts a sword and armour at the table (" + gear + ")");
            context.takeScreenshot("v8_06_crafted_gear");

            // ---- §51 base menu + house
            server.runCommand("execute as @p at @p run chesspeadoor base claim");
            server.runCommand("execute as @p at @p run chesspeadoor base menu");
            context.waitTicks(20);
            boolean menu = context.computeOnClient(mc -> mc.screen instanceof BaseCommandScreen);
            check(menu, "crown base menu opens");
            context.runOnClient(mc -> mc.options.hideGui = false);
            context.takeScreenshot("v8_07_base_menu");
            context.runOnClient(mc -> { mc.setScreen(null); mc.options.hideGui = true; });
            BlockPos chest = server.computeOnServer(s -> player(s).blockPosition().south(3));
            server.runCommand("setblock " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " chest");
            server.runCommand("item replace block " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " container.0 with oak_planks 64");
            server.runCommand("item replace block " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " container.1 with thechesspeadoor:ivory_bricks 64");
            server.runCommand("item replace block " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " container.2 with glass 16");
            server.runCommand("execute as @p at @p run chesspeadoor base house 1");
            int used = 0;
            for (int i = 0; i < 90 && used < 40; i++) {
                context.waitTicks(20);
                used = server.computeOnServer(s -> {
                    var be = player(s).level().getBlockEntity(chest);
                    if (!(be instanceof net.minecraft.world.Container c)) return -1;
                    int left = 0;
                    for (int k = 0; k < c.getContainerSize(); k++) left += c.getItem(k).getCount();
                    return 144 - left;
                });
            }
            check(used >= 40, "builders take materials and build a house (" + used + " used)");
            server.runCommand("tp @p ~ ~12 ~-14 facing ~ ~-8 ~");
            context.waitTicks(30);
            sp.getClientWorld().waitForChunksRender();
            context.takeScreenshot("v8_08_house");
        }
        LOG.info("[RESULT] v8 failures: {}", failures);
        if (!failures.isEmpty()) throw new AssertionError("v8 failures: " + failures);
    }
}
