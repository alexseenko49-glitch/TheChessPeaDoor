package com.thechesspeadoor.client.render.state;

/** Render state of the bishop (2 blocks tall, 1 wide): the ambusher. */
public class BishopRenderState extends ChessPieceRenderState {
    /** 1 while the local player stares straight at it (it freezes like a statue), else 0. */
    public float watched;
    /** Night 7 scout variant: darker, cloaked, dim amber eyes. */
    public boolean scout;
}
