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
    /**
     * v9 (§60/§63): a black piece captured as a prisoner (shackles layer). Reads the entity's command tags on the
     * client. MERGE: command tags are NOT synced to clients by vanilla; the gameplay side must mirror the tag on the
     * client entity (e.g. a synced data flag whose onSyncedDataUpdated adds/removes the tag client-side), or replace
     * this body with the synced getter (e.g. {@code return piece.isPrisoner();}).
     */
    public static boolean isPrisonerTagged(com.thechesspeadoor.entity.piece.AbstractChessPieceEntity piece) {
        return piece.isPrisoner() || piece.getTags().contains(PRISONER_TAG);
    }

    /** v9 (§60): command tag of a black piece captured as a prisoner by a level-5 white army. */
    public static final String PRISONER_TAG = "thechesspeadoor.prisoner";

    public static float infectionLevel() {
        return com.thechesspeadoor.client.ClientHorrorState.infectionLevel;
    }
}
