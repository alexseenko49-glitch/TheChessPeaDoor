package com.thechesspeadoor.client.render.state;

/** Per-frame snapshot of a v3 miner chess creature (diamond rook / golden knight / copper bishop). */
public class MinerRenderState extends ChessPieceRenderState {
    /** Ticks since it last touched down (large when it never jumped): drives the landing squash/boing. */
    public float sinceLand = 1000.0F;
    /** 0..1 eased: lying on its side (copper bishop CRASHED). */
    public float lie;
    /** Sparkle/glint frame 0..2 (diamond facets / gold shine), advanced every few ticks. */
    public int sparkleFrame;
    /** Brightness of the sparkle layer (0..1). */
    public float sparkle;
    /** Brightness of the headlamp light cone (0..1, copper bishop). */
    public float beam;
}
