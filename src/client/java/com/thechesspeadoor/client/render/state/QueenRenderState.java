package com.thechesspeadoor.client.render.state;

/** Render state of a queen. */
public class QueenRenderState extends ChessPieceRenderState {
    /** 0..1 how high she floats while gliding fast. */
    public float hover;
    /** Night 8 shadow variant: translucent smoky body. */
    public boolean shadow;
    /** Overall opacity of the shadow variant (flickers). */
    public float shadowAlpha = 1.0F;
}
