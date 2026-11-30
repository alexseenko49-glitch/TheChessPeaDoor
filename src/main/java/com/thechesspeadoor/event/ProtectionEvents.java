package com.thechesspeadoor.event;

import com.thechesspeadoor.game.ChessGameManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;

/** Players in a chess game cannot be damaged (except /kill, the void and the world border). */
public final class ProtectionEvents {
    private ProtectionEvents() {}

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer player && ChessGameManager.isInGame(player)) {
                return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)
                        || source.is(DamageTypes.OUTSIDE_BORDER);
            }
            return true;
        });
    }
}
