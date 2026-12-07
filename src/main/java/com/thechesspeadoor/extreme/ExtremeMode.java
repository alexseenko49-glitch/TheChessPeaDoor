package com.thechesspeadoor.extreme;

import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.fabric.api.gamerule.v1.CustomGameRuleCategory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import org.jetbrains.annotations.Nullable;

/**
 * v5 Extreme Mode (ARCHITECTURE.md section 37): the boolean game rule {@code thechesspeadoor:extreme_mode} (default false,
 * category «TheChessPeaDoor» on the Create World → Game Rules screen, {@code /gamerule thechesspeadoor:extreme_mode true}).
 * The mechanics live in {@link ExtremeEvents} and the mixins.
 */
public final class ExtremeMode {
    public static final CustomGameRuleCategory CATEGORY = new CustomGameRuleCategory(TheChessPeaDoor.id("main"),
            Component.translatable("gamerule.category.thechesspeadoor"));
    public static final GameRule<Boolean> RULE = GameRuleBuilder.forBoolean(false).category(CATEGORY)
            .buildAndRegister(TheChessPeaDoor.id("extreme_mode"));

    /** Tunables. */
    public static final float DURABILITY_FACTOR = 0.33F;
    public static final float BREAK_SPEED_FACTOR = 0.6F;
    public static final float EXHAUSTION_FACTOR = 2.0F;
    public static final double MAX_HEALTH = 14.0;
    public static final float ORE_CRUMBLE_CHANCE = 0.35F;
    public static final int INFECTION_FACTOR = 3;
    public static final float MONSTER_SPEED_FACTOR = 1.25F;

    @Nullable
    private static MinecraftServer server;
    /** Client copy of the rule (sent on join / change) for client-predicted mechanics (break speed). */
    public static volatile boolean clientFlag;

    private ExtremeMode() {}

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
        ExtremeEvents.init();
    }

    public static boolean isOn(@Nullable Level level) {
        if (level instanceof ServerLevel sl) return isOn(sl.getServer());
        return false;
    }

    public static boolean isOn(@Nullable MinecraftServer srv) {
        if (srv == null) return false;
        return srv.overworld().getGameRules().get(RULE);
    }

    /** Server-side check without a level at hand (mixins). */
    public static boolean isOn() {
        return isOn(server);
    }
}
