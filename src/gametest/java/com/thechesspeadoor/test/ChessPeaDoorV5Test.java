package com.thechesspeadoor.test;

import com.thechesspeadoor.entity.boss.BossPhase;
import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
import com.thechesspeadoor.entity.miner.CopperBishopMinerEntity;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** v5 in-game test: chessboard terrain + 4 biomes, chess-stone ores, giant boss, Extreme Mode, copper bishop fix. */
public class ChessPeaDoorV5Test implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorV5");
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
            copperBishop(context, sp, server);
            boss(context, sp, server);
            extreme(context, sp, server);
            realm(context, sp, server);
        }
        if (!failures.isEmpty()) throw new AssertionError("v5 failures: " + failures);
    }

    // ------------------------------------------------------------ §38 copper bishop after killing the player

    private void copperBishop(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
        server.runCommand("tp @p 100.5 -60 100.5 0 0");
        context.waitTicks(30);
        UUID id = server.computeOnServer(s -> {
            CopperBishopMinerEntity m = ModEntities.COPPER_BISHOP_MINER.create(s.overworld(), EntitySpawnReason.COMMAND);
            m.snapTo(100.5, -60, 104.5, 180, 0);
            s.overworld().addFreshEntity(m);
            return m.getUUID();
        });
        server.runOnServer(s -> player(s).setHealth(1.0F));
        boolean died = false;
        for (int t = 0; t < 600 && !died; t++) {
            context.waitTick();
            died = server.computeOnServer(s -> player(s).isDeadOrDying());
        }
        check(died, "copper bishop miner kills a weak player");
        context.waitTicks(30);
        context.runOnClient(mc -> { if (mc.player != null) mc.player.respawn(); });
        context.waitTicks(60);
        server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
        server.runOnServer(s -> {
            var m = s.overworld().getEntity(id);
            if (m != null) player(s).connection.teleport(m.getX(), m.getY(), m.getZ() - 4.5, 0, 10);
        });
        context.waitTicks(30);
        context.runOnClient(mc -> mc.options.hideGui = true);
        context.takeScreenshot("v5_01_copper_bishop_after_kill");
        context.runOnClient(mc -> mc.options.hideGui = false);
        // the client-side model must have only finite transforms
        boolean finite = context.computeOnClient(mc -> {
            if (mc.level == null) return false;
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof CopperBishopMinerEntity b) {
                    return Float.isFinite(b.getYRot()) && Float.isFinite((float) b.getX()) && Float.isFinite((float) b.getDeltaMovement().length());
                }
            }
            return true;
        });
        check(finite, "copper bishop miner state is sane on the client after the kill");
        server.runCommand("kill @e[type=!player]");
    }

    // ------------------------------------------------------------ §36 giant boss

    private void boss(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
        server.runCommand("effect give @p resistance 99999 4 true");
        server.runCommand("effect give @p regeneration 99999 4 true");
        server.runCommand("tp @p 300.5 -60 300.5 0 -10");
        context.waitTicks(40);
        sp.getClientWorld().waitForChunksRender();
        server.runCommand("chesspeadoor boss @p");
        context.waitTicks(10);
        UUID boss = server.computeOnServer(s -> {
            List<GiantChessMonsterEntity> l = s.overworld().getEntitiesOfClass(GiantChessMonsterEntity.class, new AABB(300, -64, 300, 300, 0, 300).inflate(80));
            return l.isEmpty() ? null : l.get(0).getUUID();
        });
        check(boss != null, "/chesspeadoor boss summons the Giant Chess Monster");
        if (boss == null) return;
        // look at it
        server.runOnServer(s -> {
            var b = s.overworld().getEntity(boss);
            ServerPlayer p = player(s);
            double yaw = Math.toDegrees(Math.atan2(-(b.getX() - p.getX()), b.getZ() - p.getZ()));
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) yaw, -25);
        });
        context.waitTicks(60);
        context.takeScreenshot("v5_02_boss_emerging");
        Map<BossPhase, Integer> seen = new HashMap<>();
        boolean slamShot = false, bossBar = false;
        for (int t = 0; t < 900; t++) {
            context.waitTick();
            BossPhase ph = server.computeOnServer(s -> s.overworld().getEntity(boss) instanceof GiantChessMonsterEntity g ? g.getBossPhase() : null);
            if (ph == null) break;
            seen.merge(ph, 1, Integer::sum);
            if (!slamShot && (ph == BossPhase.SLAM_LEFT || ph == BossPhase.SLAM_RIGHT)) {
                context.waitTicks(16);
                context.takeScreenshot("v5_03_boss_slam");
                slamShot = true;
            }
            if (t % 50 == 0) {
                server.runOnServer(s -> {
                    var b = s.overworld().getEntity(boss);
                    ServerPlayer p = player(s);
                    if (b == null) return;
                    double yaw = Math.toDegrees(Math.atan2(-(b.getX() - p.getX()), b.getZ() - p.getZ()));
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) yaw, -25);
                });
                bossBar |= context.computeOnClient(mc -> {
                    try {
                        var f = net.minecraft.client.gui.components.BossHealthOverlay.class.getDeclaredField("events");
                        f.setAccessible(true);
                        return !((java.util.Map<?, ?>) f.get(mc.gui.getBossOverlay())).isEmpty();
                    } catch (ReflectiveOperationException e) {
                        return false;
                    }
                });
            }
        }
        LOG.info("[RESULT] boss phases seen (ticks): {}", seen);
        check(seen.containsKey(BossPhase.EMERGING) && seen.size() >= 3, "boss emerges and uses several attacks");
        check(bossBar, "boss bar is shown");
        context.takeScreenshot("v5_04_boss_fight");
        // finish it
        server.runOnServer(s -> {
            var b = (GiantChessMonsterEntity) s.overworld().getEntity(boss);
            if (b != null) b.hurtServer(s.overworld(), s.overworld().damageSources().genericKill(), 100000F);
        });
        boolean drops = false;
        for (int t = 0; t < 220 && !drops; t++) {
            context.waitTick();
            if (t % 20 == 0) drops = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class,
                    new AABB(300, -64, 300, 300, 0, 300).inflate(80), e -> e.getItem().is(block("rookite_block").asItem())).size() > 0);
        }
        check(drops, "defeated boss drops rookite blocks");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("effect clear @p");
    }

    // ------------------------------------------------------------ §37 extreme mode

    private void extreme(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("gamerule thechesspeadoor:extreme_mode true");
        server.runOnServer(s -> player(s).setGameMode(GameType.SURVIVAL));
        server.runCommand("tp @p 500.5 -60 500.5 0 0");
        context.waitTicks(40);
        server.runCommand("setblock 500 -60 502 oak_log");
        server.runCommand("setblock 501 -60 502 oak_log");
        // bare hands: no log drop
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.gameMode.destroyBlock(new BlockPos(500, -60, 502));
        });
        context.waitTicks(10);
        boolean logDropped = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(500, -61, 502, 501, -58, 503).inflate(2),
                e -> e.getItem().is(net.minecraft.tags.ItemTags.LOGS)).size() > 0);
        check(!logDropped, "Extreme: punching a log drops nothing");
        // flint knife on a log gives wood chips (try a few logs because of the 25 % miss chance)
        int chips = 0;
        for (int i = 0; i < 6 && chips == 0; i++) {
            final int x = 502 + i;
            server.runCommand("setblock " + x + " -60 502 oak_log");
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("flint_knife")));
                p.gameMode.destroyBlock(new BlockPos(x, -60, 502));
            });
            context.waitTicks(5);
            chips += server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(500, -62, 500, 510, -56, 505),
                    e -> e.getItem().is(item("wood_chips"))).stream().mapToInt(e -> e.getItem().getCount()).sum());
        }
        LOG.info("[RESULT] Extreme: wood chips from the knife: {}", chips);
        check(chips > 0, "Extreme: the flint knife scrapes wood chips off logs");
        double maxHp = server.computeOnServer(s -> player(s).getAttributeValue(Attributes.MAX_HEALTH));
        LOG.info("[RESULT] Extreme: max health {}", maxHp);
        check(maxHp <= 14.0, "Extreme: max health reduced to 7 hearts");
        boolean recipes = server.computeOnServer(s -> s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.RECIPE, Identifier.fromNamespaceAndPath("thechesspeadoor", "flint_knife"))).isPresent());
        check(recipes, "Extreme: flint knife recipe exists");
        server.runCommand("gamerule thechesspeadoor:extreme_mode false");
        context.waitTicks(5);
    }

    // ------------------------------------------------------------ §34/§35 realm

    private void realm(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runOnServer(s -> player(s).setGameMode(GameType.CREATIVE));
        server.runCommand("chesspeadoor realm @p");
        context.waitTicks(80);
        sp.getClientWorld().waitForChunksRender();
        String dim = server.computeOnServer(s -> player(s).level().dimension().identifier().toString());
        check(dim.contains("chess_realm"), "arrived in the Chess Realm (" + dim + ")");
        boolean onGround = server.computeOnServer(s -> {
            ServerPlayer p = player(s);
            return !p.level().getBlockState(p.blockPosition().below()).isAir() && p.getY() > p.level().getMinY() + 5;
        });
        check(onGround, "arrival is on solid ground (not in a chasm or the void)");
        context.runOnClient(mc -> mc.options.hideGui = true);
        context.takeScreenshot("v5_05_realm_arrival");
        // view from above: the giant chessboard
        server.runOnServer(s -> {
            ServerPlayer p = player(s);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.connection.teleport(p.getX(), p.getY() + 45, p.getZ(), 30, 55);
        });
        context.waitTicks(60);
        sp.getClientWorld().waitForChunksRender();
        context.takeScreenshot("v5_06_realm_from_above");
        // biomes: locate each, visit, screenshot
        String[] biomes = {"zashakhmatye", "ladvosye", "posland", "presensky"};
        int found = 0;
        for (String b : biomes) {
            BlockPos at = server.computeOnServer(s -> {
                ServerLevel l = player(s).level();
                var holder = l.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                        .getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, Identifier.fromNamespaceAndPath("thechesspeadoor", b)));
                var r = l.findClosestBiome3d(h -> h.equals(holder), player(s).blockPosition(), 2000, 32, 64);
                return r == null ? null : r.getFirst();
            });
            LOG.info("[RESULT] biome {} at {}", b, at);
            if (at == null) continue;
            found++;
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.connection.teleport(at.getX() + 0.5, 140, at.getZ() + 0.5, 30, 40);
            });
            context.waitTicks(80);
            sp.getClientWorld().waitForChunksRender();
            context.takeScreenshot("v5_07_biome_" + b);
        }
        check(found == 4, "all four realm biomes exist (" + found + "/4)");
        // ores: chess-stone ores present, vanilla stone ores absent in loaded realm chunks around
        int[] counts = server.computeOnServer(s -> {
            ServerLevel l = player(s).level();
            BlockPos c = player(s).blockPosition();
            int chess = 0, vanilla = 0;
            Block[] chessOres = {block("chess_coal_ore"), block("chess_iron_ore"), block("chess_copper_ore"), block("chess_gold_ore"),
                    block("chess_redstone_ore"), block("chess_lapis_ore"), block("chess_diamond_ore"), block("chess_emerald_ore")};
            Block[] vanillaOres = {Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE};
            for (BlockPos p : BlockPos.betweenClosed(c.getX() - 24, l.getMinY(), c.getZ() - 24, c.getX() + 24, c.getY(), c.getZ() + 24)) {
                var st = l.getBlockState(p);
                for (Block b : chessOres) if (st.is(b)) chess++;
                for (Block b : vanillaOres) if (st.is(b)) vanilla++;
            }
            return new int[]{chess, vanilla};
        });
        LOG.info("[RESULT] realm ores near the player: chess-stone {}, vanilla stone {}", counts[0], counts[1]);
        check(counts[0] > 20 && counts[1] == 0, "realm generates chess-stone ores instead of vanilla ores");
        context.runOnClient(mc -> mc.options.hideGui = false);
    }
}
