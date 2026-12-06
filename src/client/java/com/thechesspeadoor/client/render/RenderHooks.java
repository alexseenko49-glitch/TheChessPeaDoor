package com.thechesspeadoor.client.render;

import com.thechesspeadoor.entity.piece.BishopEntity;
import com.thechesspeadoor.entity.piece.QueenEntity;

/**
 * Renderer-facing flags that the gameplay side adds in v2. Kept in one place so the renderers compile
 * before the flags exist; at merge time each body becomes a one-line call to the real synced getter:
 * <ul>
 *   <li>{@link #isScout(BishopEntity)} returns {@code bishop.isScout()}</li>
 *   <li>{@link #isShadow(QueenEntity)} returns {@code queen.isShadow()}</li>
 * </ul>
 */
public final class RenderHooks {
    private RenderHooks() {}

    /** Night 7 scout bishop (darker, cloaked, dim amber eyes). Wire to {@code BishopEntity#isScout()}. */
    public static boolean isScout(BishopEntity bishop) {
        return bishop.isScout();
    }

    /** Night 8 queen summoned "from the shadows" (translucent, smoking). Wire to {@code QueenEntity#isShadow()}. */
    public static boolean isShadow(QueenEntity queen) {
        return queen.isShadow();
    }

    /**
     * v3: how strongly the local player is affected by the Chess Infection (0..1), drives the HUD tint.
     * MERGE: wire to {@code return ClientHorrorState.infectionLevel;} (the gameplay side adds the field).
     */
    public static float infectionLevel() {
        return com.thechesspeadoor.client.ClientHorrorState.infectionLevel;
    }
}
