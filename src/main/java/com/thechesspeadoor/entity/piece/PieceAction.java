package com.thechesspeadoor.entity.piece;

/**
 * Synced action of a living chess piece; renderers animate procedurally from
 * {@link AbstractChessPieceEntity#getAction()} + {@link AbstractChessPieceEntity#getActionTicks()}.
 *
 * CONTRACT: do not reorder or remove constants (ordinal is synced).
 */
public enum PieceAction {
    /** Standing still (slight idle wobble). */
    IDLE,
    /** Normal locomotion (hop / glide). */
    WALK,
    /** Telegraph before a dash/charge/leap (shiver, lean back). Bishop: ~10 ticks before dashing. */
    WINDUP,
    /** High-speed straight-line dash (bishop diagonal dash, queen dash, rook charge). */
    DASH,
    /** Knight L-shaped leap (airborne). */
    LEAP,
    /** Knocked back / staggered (e.g. bishop hit by an arrow). Tumbling. */
    STUNNED,
    /** Bishop/others: hidden motionless behind a tree, pressed to the trunk. */
    HIDE,
    /** Bishop: peeking out from behind the tree (this is the player's chance to spot it). */
    PEEK,
    /** King: commanding nearby pieces (raises crown, glows). */
    COMMAND,
    /** Pawn: promoting into a queen (spin + glow). */
    PROMOTE,
    // v3 (append only)
    /** Miner: swinging its pickaxe into blocks (digging a tunnel / breaking a wall). */
    MINE,
    /** Copper bishop miner: crashed into a wall and lies on its side, stunned. */
    CRASHED,
    // v8 (append only) — white army
    /** Eating food the owner gave it: bobbing, crumbs (≈30 ticks). */
    EAT,
    /** Building / rebuilding: hammering motion at a block. */
    BUILD,
    /** Crafting at a crafting table: busy shuffle, sparks. */
    CRAFT,
    /** Throwing loot / armour towards someone: lean back and fling. */
    THROW,
    // v9 (append only)
    /** Asleep at night (L3+ white pieces): lying down, eyes closed, slow breathing. Woken by the owner's RMB or a hit. */
    SLEEP;

    private static final PieceAction[] VALUES = values();

    public static PieceAction byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : IDLE;
    }
}
