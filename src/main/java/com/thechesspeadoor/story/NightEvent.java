package com.thechesspeadoor.story;

import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.KingEntity;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One running story event for one player (owned by {@link NightDirector}, server thread only).
 */
public final class NightEvent {
    public final UUID playerId;
    public final int stage;
    public final ServerLevel level;
    /** Started at night: ends at dawn. Command-triggered daytime events end by their own timers. */
    public final boolean nightBound;
    /** Counts for the player's progression (automatic events, or a triggered event matching the stage). */
    public final boolean story;
    public final long startTime;

    @Nullable
    public ChessMonsterEntity monster;
    public final List<AbstractChessPieceEntity> pieces = new ArrayList<>();
    @Nullable
    public KingEntity king;

    /** Night 1: further sightings still to come. */
    public int sightingsLeft;
    /** Game time of the next spawn attempt (sighting / retry), or -1. */
    public long nextSpawnTime = -1L;
    public int spawnAttempts;
    public boolean monsterSpawnedOnce;
    public boolean piecesSummoned;
    public boolean checkmated;
    public int kingRespawns;
    public boolean finished;
    // ---- v2
    /** Night 7 with the secret ending unlocked (statue). */
    public boolean secret;
    /** Night 7 normal ending: the scout bishop. */
    @Nullable
    public com.thechesspeadoor.entity.piece.BishopEntity scout;
    public int scoutSpawns;
    public long scoutRespawnAt = -1L;
    public long nextSampleTime = -1L;
    /** Night 7 secret: the monster turned into the statue. */
    public boolean petrified;

    NightEvent(UUID playerId, int stage, ServerLevel level, boolean nightBound, boolean story) {
        this.playerId = playerId;
        this.stage = stage;
        this.level = level;
        this.nightBound = nightBound;
        this.story = story;
        this.startTime = level.getGameTime();
    }

    public boolean hasLivePieces() {
        pieces.removeIf(p -> p.isRemoved() || !p.isAlive());
        return !pieces.isEmpty();
    }

    public boolean isKingAlive() {
        return king != null && !king.isRemoved() && king.isAlive();
    }
}
