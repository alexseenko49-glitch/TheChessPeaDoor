package com.thechesspeadoor.story;

import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterPhase;
import com.thechesspeadoor.game.ChessGameManager;
import com.thechesspeadoor.network.ModPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Keeps each client's {@code ClientHorrorState} up to date via the {@code horror_state} payload. */
public final class HorrorSync {
    private static final Map<UUID, ModPayloads.HorrorState> LAST = new HashMap<>();

    private HorrorSync() {}

    public static float intensityOf(MonsterPhase phase) {
        return switch (phase) {
            case IDLE -> 0.0F;
            case WATCHING -> 0.25F;
            case FLEEING -> 0.35F;
            case OFFERING -> 0.35F;
            case PLAYING -> 0.3F;
            case COUNTING -> 0.65F;
            case HUNTING -> 0.85F;
            case STALKING -> 0.45F;
            case FRENZY -> 0.95F;
            case SCREAMING, BRILLIANT -> 1.0F;
            case EMERGING -> 0.75F;
            case COMMANDING -> 0.85F;
            case DEFEATED -> 0.3F;
            case PINNED -> 0.6F;
            case CLIMBING, REACHING -> 0.95F;
            case FALLING -> 0.7F;
            case UNCONSCIOUS -> 0.15F;
            case PETRIFYING -> 0.5F;
        };
    }

    /** Sends the current state if it changed (always when {@code flash}). */
    public static void sync(ServerPlayer player, boolean flash) {
        ModPayloads.HorrorState state = compute(player);
        ModPayloads.HorrorState last = LAST.get(player.getUUID());
        if (!flash && state.equals(last)) return;
        LAST.put(player.getUUID(), state);
        if (!ServerPlayNetworking.canSend(player, ModPayloads.HorrorState.TYPE)) return;
        ServerPlayNetworking.send(player, flash
                ? new ModPayloads.HorrorState(state.night(), state.beingHunted(), state.inChess(), state.targetIntensity(), true)
                : state);
    }

    private static ModPayloads.HorrorState compute(ServerPlayer player) {
        NightEvent ev = NightDirector.getEvent(player.getUUID());
        NightProgress prog = NightProgress.get(player);
        boolean night = player.level().dimension() == Level.OVERWORLD && NightDirector.isNight(player.level());
        int nightNo = ev != null ? ev.stage : (night && !prog.isCompleted() ? prog.stage() : 0);
        boolean inChess = ChessGameManager.isInGame(player);
        float intensity = 0.0F;
        boolean hunted = false;
        if (ev != null) {
            ChessMonsterEntity m = ev.monster;
            if (m != null && !m.isRemoved()) {
                intensity = intensityOf(m.getPhase());
                hunted = m.getPhase().isChase();
            }
            if (ev.piecesSummoned && !ev.checkmated && ev.hasLivePieces()) {
                intensity = Math.max(intensity, 0.7F);
                hunted = true;
            }
        } else if (inChess) {
            intensity = 0.3F;
        }
        return new ModPayloads.HorrorState(nightNo, hunted, inChess, intensity, false);
    }

    public static void forget(UUID playerId) {
        LAST.remove(playerId);
    }

    public static void clear() {
        LAST.clear();
    }
}
