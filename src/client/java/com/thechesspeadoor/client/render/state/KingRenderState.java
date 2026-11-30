package com.thechesspeadoor.client.render.state;

/** Render state of the king. */
public class KingRenderState extends ChessPieceRenderState {
    /** 0..1 while COMMAND (crown raised, cross aglow), 0 otherwise. */
    public float commandProgress;
}
