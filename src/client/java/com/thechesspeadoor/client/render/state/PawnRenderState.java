package com.thechesspeadoor.client.render.state;

/** Render state of a pawn. */
public class PawnRenderState extends ChessPieceRenderState {
    /** 0..1 while PROMOTE (spinning up into a queen), 0 otherwise. */
    public float promoteProgress;
}
