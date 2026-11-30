package com.thechesspeadoor.client.render.state;

/** Render state of a knight. */
public class KnightRenderState extends ChessPieceRenderState {
    /** Ticks (with partial tick) since it last touched down (landing squash after a leap); large if long ago. */
    public float ticksSinceLanding = 100.0F;
}
