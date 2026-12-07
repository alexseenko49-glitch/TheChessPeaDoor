package com.thechesspeadoor.entity.boss;

/** Synced phase of the Giant Chess Monster (ARCHITECTURE.md §36). CONTRACT: append only. */
public enum BossPhase {
    /** Rising out of the ground (upper body slowly appears, debris). */
    EMERGING,
    /** Looming, swaying, head tracking the player, arms resting on the ground. */
    IDLE,
    /** Left arm raised high then slammed down at the target (shockwave). */
    SLAM_LEFT,
    /** Right arm raised high then slammed down at the target (shockwave). */
    SLAM_RIGHT,
    /** One arm sweeps horizontally across the ground. */
    SWEEP,
    /** Head thrown back, roaring (screen shake, summons). */
    ROAR,
    /** Hand reaches for the player and closes around them. */
    GRAB,
    /** Arms raised: chess pieces erupt from the ground. */
    SUMMON,
    /** Weak point hit: reels back, head dropped. */
    STAGGER,
    /** Defeated: sinks back into the earth. */
    DYING,
    /**
     * v5 Code addition: sinking back into the ground to re-emerge near the player (followed by {@link #EMERGING} at the
     * new spot). {@link GiantChessMonsterEntity#getEmergeProgress(float)} goes 1 -> 0 over
     * {@link GiantChessMonsterEntity#SINK_TICKS}.
     */
    SINKING;

    private static final BossPhase[] VALUES = values();

    public static BossPhase byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : IDLE;
    }
}
