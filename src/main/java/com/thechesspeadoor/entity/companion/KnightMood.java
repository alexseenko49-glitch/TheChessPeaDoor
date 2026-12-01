package com.thechesspeadoor.entity.companion;

/**
 * Synced mood/state of the generator knight / companion knight. CONTRACT: append only.
 */
public enum KnightMood {
    /** Captive inside the generator, lying on its side, wires attached, eyes almost closed. */
    CAPTIVE_DORMANT,
    /** Captive: noticed the player (eyes open a little, tries to make a sound, looks, then lowers its gaze). */
    CAPTIVE_NOTICE,
    /** Captive: an arrow hit the glass - jolts awake, frightened (eyes wide, recoils). */
    CAPTIVE_STARTLED,
    /** Captive: the player stayed near for a long time - a barely visible twitch of a few pixels. */
    CAPTIVE_TWITCH,
    /** Captive: food was dropped through the hatch - eyes wide, slowly shuffles to it. */
    CAPTIVE_APPROACH_FOOD,
    /** Captive: eating (head bobbing down). */
    CAPTIVE_EATING,
    /** Captive: lying down again after eating. */
    CAPTIVE_REST,
    /** Captive: pushes against the glass on the player's side and bumps it with its body. */
    CAPTIVE_BUMP,
    /** Freed: bigger eyes, "smiling" eyes (no mouth), follows its owner, hops. */
    FREED,
    /** Freed: leaping onto the Chess Monster. */
    POUNCING,
    /** Freed: sitting on the Chess Monster, pressing it down with its weight (riding it). */
    PINNING;

    private static final KnightMood[] VALUES = values();

    public static KnightMood byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : CAPTIVE_DORMANT;
    }

    public boolean isCaptive() {
        return ordinal() <= CAPTIVE_BUMP.ordinal();
    }
}
