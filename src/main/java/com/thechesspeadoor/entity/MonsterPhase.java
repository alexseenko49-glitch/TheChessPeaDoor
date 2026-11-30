package com.thechesspeadoor.entity;

/**
 * Visual/behavioural phase of the Chess Monster. Synced to clients (ordinal as a byte);
 * the renderer/model animate procedurally from {@link ChessMonsterEntity#getPhase()} and
 * {@link ChessMonsterEntity#getPhaseTicks()}.
 *
 * CONTRACT: do not reorder or remove constants (ordinal is synced and saved).
 */
public enum MonsterPhase {
    /** Spawned without an event (egg/command). Stands, sways slightly. */
    IDLE,
    /** Night 1: half hidden behind a tree trunk, staring at the player. Head tilted, motionless. */
    WATCHING,
    /** Runs away on all fours / long strides, then vanishes. */
    FLEEING,
    /** Night 2: stands near the player, one long arm extended, offering a chess game. */
    OFFERING,
    /** Chess game in progress: crouched/kneeling, hands hovering as if over a board. */
    PLAYING,
    /** Player lost: counting "1... 2... 3..." (head twitches on each count). */
    COUNTING,
    /** Normal hunt (night 2 after a lost game). Fast sprint, arms dragging. */
    HUNTING,
    /** Night 3 before the music drop: slow, swaying, unsettling walk (dancing to the track). */
    STALKING,
    /** Night 3 after the drop at 0:46: frantic, very fast chase, arms flailing. */
    FRENZY,
    /** Night 4: "BRILIAAAAANT" scream. Stationary, head thrown back, arms spread wide. */
    SCREAMING,
    /** Night 4 after the scream: fastest chase stage. */
    BRILLIANT,
    /** Night 5: rising up through the floor. See {@link ChessMonsterEntity#getEmergeProgress(float)}. */
    EMERGING,
    /** Night 5: arms raised, commanding summoned chess pieces ("CHECK"). */
    COMMANDING,
    /** Checkmated: collapsing / dissolving before removal. */
    DEFEATED;

    private static final MonsterPhase[] VALUES = values();

    public static MonsterPhase byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : IDLE;
    }

    public boolean isChase() {
        return this == HUNTING || this == FRENZY || this == BRILLIANT;
    }
}
