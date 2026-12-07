package com.thechesspeadoor.entity.army;

/** Order given to the tamed white army through the White King menu (ARCHITECTURE.md §47). CONTRACT: append only (ordinal synced/saved). */
public enum ArmyOrder {
    /** Follow the owner (default after taming). */
    FOLLOW,
    /** Stay at the current spot. */
    STAY,
    /** Guard the base point (attack every hostile inside the base radius). */
    GUARD,
    /** Go mining for the owner (only pieces holding a pickaxe), deliver ores to the base chest. */
    MINE,
    /** Raid a target structure (Black Castle / village / outpost), loot it, bring the loot home. */
    RAID;

    private static final ArmyOrder[] VALUES = values();

    public static ArmyOrder byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : FOLLOW;
    }
}
