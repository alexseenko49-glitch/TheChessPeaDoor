package com.thechesspeadoor.test;

import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterPhase;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModEntities;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;

/**
 * In-game visual test: spawns every creature of the mod as a frozen "statue" in front of the
 * camera, cycles through monster phases and piece actions and takes screenshots
 * (build/run/clientGameTest/screenshots/).
 */
public class ChessPeaDoorClientGameTest implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("ChessPeaDoorTest");
    /** Surface of the default superflat world (players stand at y = -60). */
    static final double Y = -60.0;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            TestServerContext server = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            server.runCommand("time set 1000");
            context.runOnClient(mc -> mc.options.hideGui = true);

            visualLineup(context, sp, server);
            monsterPhases(context, sp, server);
            pieceActions(context, sp, server);
        }
    }

    // ------------------------------------------------------------------------------------ visuals

    private void visualLineup(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("tp @p 0.5 -60 -1.5 0 8");
        List<EntityType<? extends Mob>> types = List.of(ModEntities.PAWN, ModEntities.KNIGHT, ModEntities.BISHOP,
                ModEntities.CHESS_MONSTER, ModEntities.ROOK, ModEntities.QUEEN, ModEntities.KING);
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            double x = -7.5;
            for (EntityType<? extends Mob> type : types) {
                statue(level, type, x, Y, 9.5, 180.0F);
                x += 2.5;
            }
        });
        context.waitTicks(30);
        sp.getClientWorld().waitForChunksRender();
        context.takeScreenshot("01_lineup_day");
        server.runCommand("time set 18000");
        context.waitTicks(10);
        context.takeScreenshot("02_lineup_night");
        server.runCommand("time set 1000");
        // close-ups
        server.runCommand("tp @p 0.5 -60 4.5 0 -12");
        context.waitTicks(10);
        context.takeScreenshot("03_monster_closeup");
        server.runCommand("tp @p -4.5 -60 6 0 5");
        context.waitTicks(10);
        context.takeScreenshot("04_bishop_closeup");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(5);
    }

    private void monsterPhases(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("tp @p 0.5 -60 0.5 0 -8");
        UUID id = server.computeOnServer(s -> statue(s.overworld(), ModEntities.CHESS_MONSTER, 0.5, Y, 6.5, 180.0F).getUUID());
        MonsterPhase[] phases = {MonsterPhase.IDLE, MonsterPhase.WATCHING, MonsterPhase.OFFERING, MonsterPhase.PLAYING,
                MonsterPhase.COUNTING, MonsterPhase.HUNTING, MonsterPhase.STALKING, MonsterPhase.FRENZY,
                MonsterPhase.SCREAMING, MonsterPhase.BRILLIANT, MonsterPhase.EMERGING, MonsterPhase.COMMANDING,
                MonsterPhase.DEFEATED};
        int i = 10;
        for (MonsterPhase phase : phases) {
            server.runOnServer(s -> {
                Entity e = s.overworld().getEntity(id);
                if (e instanceof ChessMonsterEntity m) {
                    m.setPhase(phase);
                    if (phase == MonsterPhase.COUNTING) {
                        m.setCountdown(2);
                    }
                }
            });
            // emerging: capture the middle of the rise; others: let the pose settle
            context.waitTicks(phase == MonsterPhase.EMERGING ? ChessMonsterEntity.EMERGE_DURATION_TICKS / 2
                    : phase == MonsterPhase.DEFEATED ? 30 : 15);
            context.takeScreenshot(String.format("%02d_phase_%s", i++, phase.name().toLowerCase()));
        }
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(5);
    }

    private void pieceActions(ClientGameTestContext context, TestSingleplayerContext sp, TestServerContext server) {
        server.runCommand("tp @p 0.5 -60 0.5 0 0");
        List<EntityType<? extends Mob>> types = List.of(ModEntities.PAWN, ModEntities.KNIGHT, ModEntities.BISHOP,
                ModEntities.ROOK, ModEntities.QUEEN, ModEntities.KING);
        List<UUID> ids = server.computeOnServer(s -> {
            ServerLevel level = s.overworld();
            double x = -5.5;
            java.util.ArrayList<UUID> out = new java.util.ArrayList<>();
            for (EntityType<? extends Mob> type : types) {
                out.add(statue(level, type, x, Y, 7.5, 180.0F).getUUID());
                x += 2.2;
            }
            return out;
        });
        int i = 30;
        for (PieceAction action : PieceAction.values()) {
            server.runOnServer(s -> {
                for (UUID uuid : ids) {
                    if (s.overworld().getEntity(uuid) instanceof AbstractChessPieceEntity piece) {
                        piece.setAction(action);
                    }
                }
            });
            context.waitTicks(6);
            context.takeScreenshot(String.format("%02d_action_%s", i++, action.name().toLowerCase()));
        }
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(5);
    }

    // ------------------------------------------------------------------------------------ helpers

    static <T extends Mob> T statue(ServerLevel level, EntityType<T> type, double x, double y, double z, float yaw) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            throw new AssertionError("Could not create " + type);
        }
        mob.snapTo(x, y, z, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }
}
