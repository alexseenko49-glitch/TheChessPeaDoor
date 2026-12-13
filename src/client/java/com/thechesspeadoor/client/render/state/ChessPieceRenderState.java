package com.thechesspeadoor.client.render.state;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;

/** Common per-frame snapshot of a living chess piece. Piece-specific states extend this. */
public class ChessPieceRenderState extends LivingEntityRenderState {
    public PieceKind kind = PieceKind.PAWN;
    public PieceAction action = PieceAction.IDLE;
    /** Action before the last change (for pose blending); equals {@link #action} if unknown. */
    public PieceAction previousAction = PieceAction.IDLE;
    /** Ticks (with partial tick) since the action changed. */
    public float actionTime;
    /** Ticks the previous action had been running when it ended + time since. */
    public float previousActionTime;
    /** Vertical speed in blocks/tick (positive = rising). */
    public float verticalSpeed;
    /** Horizontal speed in blocks/tick. */
    public float horizontalSpeed;
    /** True while not standing on the ground. */
    public boolean airborne;
    /** -1 or +1: stable per-entity side (e.g. which way it leans out when peeking). */
    public float side = 1.0F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
    /** Brightness of the emissive eyes (0..1). */
    public float eyeGlow = 0.9F;
    /** Brightness of the emissive inlay glow (0..1): telegraphs wind-ups, commands, promotion. */
    public float inlayGlow;

    // ---- v7 white pieces (unused by the black pieces)
    /** Tamed white piece: gold collar/crest texture variant. */
    public boolean tamed;
    /** The main-hand item (pickaxe / sword) a tamed white piece was given; empty otherwise. */
    public final ItemStackRenderState heldItem = new ItemStackRenderState();
    /** Vanilla melee swing progress 0..1 (swings the held item). */
    public float attackTime;

    // ---- v8 white army (§53/§55/§57)
    /** The off-hand item (sword or pickaxe of a dual-wielding piece), drawn on the other side; empty otherwise. */
    public final ItemStackRenderState offhandItem = new ItemStackRenderState();
    /** Armour texture per slot (helmet, chestplate, leggings, boots); null = slot empty / not armour. */
    public final Identifier[] armorTexture = new Identifier[4];
    /** ARGB tint per armour slot (leather dye colour, else white). */
    public final int[] armorColor = new int[4];
    /** Enchantment glint per armour slot. */
    public final boolean[] armorFoil = new boolean[4];
    /** Order GARRISON: carries a little white pennant. */
    public boolean garrison;

    // ---- v9 (§60/§63)
    /** Black piece captured as a prisoner (tag {@code thechesspeadoor.prisoner}): shackles + chain + ball. */
    public boolean prisoner;
}
