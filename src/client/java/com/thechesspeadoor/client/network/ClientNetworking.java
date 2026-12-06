package com.thechesspeadoor.client.network;

import com.thechesspeadoor.client.ClientHorrorState;
import com.thechesspeadoor.client.screen.ChessScreen;
import com.thechesspeadoor.client.sound.ExtremeBrilliantMusic;
import com.thechesspeadoor.client.sound.InfectionClient;
import com.thechesspeadoor.client.sound.KocmocMusic;
import com.thechesspeadoor.network.ModPayloads;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * OWNED BY THE CODE SIDE. Registers S2C payload receivers, opens the chess screen,
 * controls the night-3 music, updates {@link ClientHorrorState}.
 */
public final class ClientNetworking {
    private ClientNetworking() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.ChessOpen.TYPE, (payload, ctx) -> {
            ClientHorrorState.inChessGame = true;
            ChessScreen.onOpen(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.ChessUpdate.TYPE, (payload, ctx) -> ChessScreen.onUpdate(payload));
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.ChessClose.TYPE, (payload, ctx) -> {
            ClientHorrorState.inChessGame = false;
            ExtremeBrilliantMusic.stop(payload.gameId());
            ChessScreen.onClose(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.ChessGrade.TYPE, (payload, ctx) -> ChessScreen.onGrade(payload));
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.GradeMusic.TYPE, (payload, ctx) -> {
            if (payload.play()) {
                ExtremeBrilliantMusic.play(payload.gameId());
            } else {
                ExtremeBrilliantMusic.stop(payload.gameId());
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.KeypadOpen.TYPE,
                (payload, ctx) -> com.thechesspeadoor.client.screen.KeypadScreen.open(payload));
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.KeypadResult.TYPE,
                (payload, ctx) -> com.thechesspeadoor.client.screen.KeypadScreen.onResult(payload));
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.HorrorState.TYPE, (payload, ctx) -> {
            ClientHorrorState.night = payload.night();
            ClientHorrorState.beingHunted = payload.beingHunted();
            ClientHorrorState.inChessGame = payload.inChess();
            ClientHorrorState.targetIntensity = Math.max(0.0F, Math.min(1.0F, payload.targetIntensity()));
            if (payload.flash()) {
                Minecraft mc = ctx.client();
                ClientHorrorState.flashStartTick = mc.level != null ? mc.level.getGameTime() : 0L;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.Music.TYPE, (payload, ctx) -> {
            if (payload.play()) {
                KocmocMusic.play();
            } else {
                KocmocMusic.stop(payload.fadeTicks());
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KocmocMusic.tick();
            ExtremeBrilliantMusic.tick();
            InfectionClient.tick(client);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            KocmocMusic.stopNow();
            ExtremeBrilliantMusic.stopNow();
            InfectionClient.reset();
            ChessScreen.clear();
            ClientHorrorState.reset();
        }));
    }
}
