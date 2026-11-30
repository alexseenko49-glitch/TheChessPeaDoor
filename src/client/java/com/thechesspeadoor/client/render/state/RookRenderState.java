package com.thechesspeadoor.client.render.state;

/** Render state of a rook. */
public class RookRenderState extends ChessPieceRenderState {
    /** 0..1 normalised speed while charging (DASH); drives the battering-ram lean and rattle. */
    public float chargeSpeed;
}
