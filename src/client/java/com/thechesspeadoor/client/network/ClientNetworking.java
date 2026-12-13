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

    /** Camera shake: small random view jolts that fade out. */
    private static void tickShake(Minecraft mc) {
        if (ClientHorrorState.shakeTicks <= 0) return;
        float s = ClientHorrorState.shakeNow();
        ClientHorrorState.shakeTicks--;
        if (mc.player == null || mc.isPaused()) return;
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        float amp = 1.6F * s;
        mc.player.setYRot(mc.player.getYRot() + (float) (r.nextDouble() - 0.5) * amp);
        mc.player.setXRot(net.minecraft.util.Mth.clamp(mc.player.getXRot() + (float) (r.nextDouble() - 0.5) * amp, -90.0F, 90.0F));
    }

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
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.ArmyStatus.TYPE,
                (payload, ctx) -> com.thechesspeadoor.client.screen.ArmyCommandScreen.onStatus(payload));
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.KingPage.TYPE,
                (payload, ctx) -> com.thechesspeadoor.client.screen.KingPagesScreen.onPage(payload));
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.BaseStatus.TYPE,
                (payload, ctx) -> com.thechesspeadoor.client.screen.BaseCommandScreen.onStatus(payload));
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
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.Shake.TYPE, (payload, ctx) -> {
            float s = Math.max(0.0F, Math.min(1.0F, payload.strength()));
            if (s >= ClientHorrorState.shakeNow()) {
                ClientHorrorState.shakeStrength = s;
                ClientHorrorState.shakeTicks = Math.max(1, payload.ticks());
                ClientHorrorState.shakeTotal = ClientHorrorState.shakeTicks;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.ExtremeTitle.TYPE, (payload, ctx) -> {
            ClientHorrorState.extremeMode = payload.on();
            com.thechesspeadoor.extreme.ExtremeMode.clientFlag = payload.on();
            if (payload.on()) {
                Minecraft mc = ctx.client();
                mc.gui.setTimes(10, 70, 25);
                mc.gui.setSubtitle(net.minecraft.network.chat.Component.translatable("title.thechesspeadoor.extreme.sub")
                        .withStyle(net.minecraft.ChatFormatting.DARK_RED));
                mc.gui.setTitle(net.minecraft.network.chat.Component.translatable("title.thechesspeadoor.extreme")
                        .withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD));
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        com.thechesspeadoor.registry.ModSounds.EXTREME_STING, 1.0F, 1.0F));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            com.thechesspeadoor.client.sound.BossMusic.tick(client);
            tickShake(client);
            KocmocMusic.tick();
            ExtremeBrilliantMusic.tick();
            InfectionClient.tick(client);
            RealmSkySync.tick(client);
            com.thechesspeadoor.client.sound.TrianMusic.tick(client);
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.RealmTime.TYPE, (payload, ctx) -> RealmSkySync.onPayload(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            KocmocMusic.stopNow();
            ExtremeBrilliantMusic.stopNow();
            com.thechesspeadoor.client.sound.BossMusic.stopNow();
            com.thechesspeadoor.client.sound.TrianMusic.stopNow();
            RealmSkySync.reset();
            com.thechesspeadoor.extreme.ExtremeMode.clientFlag = false;
            InfectionClient.reset();
            ChessScreen.clear();
            ClientHorrorState.reset();
        }));
    }
}
