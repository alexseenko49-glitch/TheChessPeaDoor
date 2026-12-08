package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * v8 armour of the white pieces (ARCHITECTURE.md §55/§57): vanilla armour worn in the head/chest/legs/feet slots is
 * drawn as extra plates fitted to each piece model. One layer per piece kind; every layer has four static slot parts
 * ({@code helmet}, {@code chestplate}, {@code leggings}, {@code boots}) whose cubes are written in the local space of
 * the piece part they ride on ({@link #attach}): the renderer moves the pose to that part of the animated piece model
 * and submits the slot part there, so the armour follows hops, leans and squashes without copying any pose.
 *
 * <p>Textures {@code textures/entity/white_piece/armor/<kind>_<material>.png} (128x64, painted by
 * tools/textures/texlib/v8_armor.py from the cubes below; the per-kind sections are the {@code private static void
 * <kind>(PartDefinition)} methods). The boxes sit 0.25-0.5 px outside the piece surface and keep the glowing eyes free.
 */
public final class PieceArmorModel {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;
    /** Slot part names, index = {@link #HELMET} .. {@link #BOOTS}. */
    public static final String[] SLOT_NAMES = {"helmet", "chestplate", "leggings", "boots"};
    public static final int HELMET = 0;
    public static final int CHESTPLATE = 1;
    public static final int LEGGINGS = 2;
    public static final int BOOTS = 3;
    /** Piece model part a slot rides on (see {@link ChessPieceModel#translateTo}). */
    public static final int BODY = 0;
    public static final int UPPER = 1;
    public static final int HEAD = 2;

    private final ModelPart[] slots = new ModelPart[4];
    private final int[] attach;

    public PieceArmorModel(ModelPart root, PieceKind kind) {
        for (int i = 0; i < 4; i++) {
            this.slots[i] = root.getChild(SLOT_NAMES[i]);
        }
        this.attach = attach(kind);
    }

    public ModelPart slot(int slot) {
        return this.slots[slot];
    }

    /** {@link #BODY} / {@link #UPPER} / {@link #HEAD} for a slot. */
    public int attachOf(int slot) {
        return this.attach[slot];
    }

    /** Which piece part each slot (helmet, chestplate, leggings, boots) is modelled on. */
    public static int[] attach(PieceKind kind) {
        return switch (kind) {
            case PAWN, ROOK -> new int[] {HEAD, BODY, BODY, BODY};
            default -> new int[] {HEAD, UPPER, BODY, BODY};
        };
    }

    public static LayerDefinition createLayer(PieceKind kind) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();
        switch (kind) {
            case PAWN -> pawn(r);
            case KNIGHT -> knight(r);
            case BISHOP -> bishop(r);
            case ROOK -> rook(r);
            case QUEEN -> queen(r);
            case KING -> king(r);
        }
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    // ------------------------------------------------------------------------------------------ per-kind fittings
    // pawn: cap with a brim right above the eye slit + crest; cuirass on the stem, gorget under the collar;
    //       band + front/back tassets on the base ring; boots = band round the foot with a toe cap
    // knight: forehead cap, brow plate, chanfron on the muzzle, a small spike; peytral on the chest, crinet + collar
    //       bands on the neck; plinth band; base band
    // bishop: band under the mitre + side/back cheek plates (the slit eyes stay free); cuirass on the upper stem with
    //       pauldrons over the blade arms; stem band; base band
    // rook: caps on the four merlons + a rim round the battlements; breastplate band on the tower under the arrow
    //       slits with a boss; band over the base ring; base band
    // queen / king: cheek, back and brow plates under the crown; cuirass on the bodice with pauldrons; waist band +
    //       skirt band; base band

    private static void pawn(PartDefinition r) {
        r.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helm_cap", -4.0F, -7.5F, -4.0F, 8, 3, 8, 0, 13)
                .addBox("helm_brim", -4.5F, -5.0F, -4.5F, 9, 1, 9, 32, 13)
                .addBox("helm_crest", -0.5F, -9.5F, -2.5F, 1, 2, 5, 108, 0),
                PartPose.ZERO);
        r.addOrReplaceChild("chestplate", CubeListBuilder.create()
                .addBox("chest_cuirass", -3.5F, -9.5F, -3.5F, 7, 5, 7, 44, 0)
                .addBox("chest_gorget", -4.5F, -11.75F, -4.5F, 9, 1, 9, 68, 13)
                .addBox("chest_plate", -2.5F, -8.5F, -4.25F, 5, 4, 1, 104, 13),
                PartPose.ZERO);
        r.addOrReplaceChild("leggings", CubeListBuilder.create()
                .addBox("legs_band", -4.5F, -4.25F, -4.5F, 9, 2, 9, 72, 0)
                .addBox("legs_tasset_f", -2.5F, -4.5F, -5.25F, 5, 3, 1, 116, 13)
                .addBox("legs_tasset_b", -2.5F, -4.5F, 4.25F, 5, 3, 1, 0, 24),
                PartPose.ZERO);
        r.addOrReplaceChild("boots", CubeListBuilder.create()
                .addBox("boots_band", -5.5F, -2.25F, -5.5F, 11, 2, 11, 0, 0)
                .addBox("boots_toe", -2.0F, -1.75F, -6.25F, 4, 1, 1, 12, 24),
                PartPose.ZERO);
    }

    private static void knight(PartDefinition r) {
        r.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helm_cap", -3.5F, -6.5F, -4.5F, 7, 1, 7, 32, 15)
                .addBox("helm_chanfron", -2.5F, -4.5F, -9.5F, 5, 1, 6, 76, 15)
                .addBox("helm_brow", -3.5F, -5.5F, -4.5F, 7, 2, 1, 98, 15)
                .addBox("helm_spike", -0.5F, -8.5F, -4.0F, 1, 2, 1, 120, 0),
                PartPose.ZERO);
        r.addOrReplaceChild("chestplate", CubeListBuilder.create()
                .addBox("chest_peytral", -3.5F, -7.5F, -6.0F, 7, 7, 1, 60, 15)
                .addBox("chest_crinet", -4.0F, -11.0F, -4.0F, 8, 2, 8, 88, 0)
                .addBox("chest_collar", -4.0F, -3.0F, -4.0F, 8, 2, 8, 0, 15),
                PartPose.ZERO);
        r.addOrReplaceChild("leggings", CubeListBuilder.create()
                .addBox("legs_band", -4.5F, -7.25F, -4.5F, 9, 2, 9, 52, 0),
                PartPose.ZERO);
        r.addOrReplaceChild("boots", CubeListBuilder.create()
                .addBox("boots_band", -6.5F, -2.75F, -6.5F, 13, 2, 13, 0, 0)
                .addBox("boots_toe", -2.5F, -2.25F, -7.25F, 5, 1, 1, 114, 15),
                PartPose.ZERO);
    }

    private static void bishop(PartDefinition r) {
        r.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helm_band", -4.5F, -3.5F, -4.5F, 9, 2, 9, 0, 17)
                .addBox("helm_side_r", -5.25F, -7.25F, -3.0F, 1, 4, 6, 36, 17)
                .addBox("helm_side_l", 4.25F, -7.25F, -3.0F, 1, 4, 6, 50, 17)
                .addBox("helm_back", -4.0F, -7.25F, 4.25F, 8, 4, 1, 92, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("chestplate", CubeListBuilder.create()
                .addBox("chest_cuirass", -3.5F, -7.25F, -3.5F, 7, 6, 7, 60, 0)
                .addBox("chest_pauldron_r", -6.5F, -9.5F, -2.5F, 2, 2, 5, 64, 17)
                .addBox("chest_pauldron_l", 4.5F, -9.5F, -2.5F, 2, 2, 5, 78, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("leggings", CubeListBuilder.create()
                .addBox("legs_band", -4.5F, -8.25F, -4.5F, 9, 3, 9, 88, 0),
                PartPose.ZERO);
        r.addOrReplaceChild("boots", CubeListBuilder.create()
                .addBox("boots_band", -7.5F, -2.75F, -7.5F, 15, 2, 15, 0, 0)
                .addBox("boots_toe", -3.0F, -2.25F, -8.25F, 6, 1, 1, 110, 17),
                PartPose.ZERO);
    }

    private static void rook(PartDefinition r) {
        r.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helm_cap_0", -6.5F, -6.5F, -6.5F, 5, 1, 5, 104, 0)
                .addBox("helm_cap_1", 1.5F, -6.5F, -6.5F, 5, 1, 5, 96, 17)
                .addBox("helm_cap_2", -6.5F, -6.5F, 1.5F, 5, 1, 5, 0, 31)
                .addBox("helm_cap_3", 1.5F, -6.5F, 1.5F, 5, 1, 5, 20, 31)
                .addBox("helm_rim", -6.5F, -1.5F, -6.5F, 13, 1, 13, 0, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("chestplate", CubeListBuilder.create()
                .addBox("chest_plate", -5.5F, -15.0F, -5.5F, 11, 6, 11, 60, 0)
                .addBox("chest_boss", -2.0F, -13.5F, -6.25F, 4, 3, 1, 116, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("leggings", CubeListBuilder.create()
                .addBox("legs_band", -5.5F, -8.0F, -5.5F, 11, 2, 11, 52, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("boots", CubeListBuilder.create()
                .addBox("boots_band", -7.5F, -2.75F, -7.5F, 15, 2, 15, 0, 0)
                .addBox("boots_toe", -3.0F, -2.25F, -8.25F, 6, 1, 1, 40, 31),
                PartPose.ZERO);
    }

    private static void queen(PartDefinition r) {
        r.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helm_side_r", -5.25F, -5.25F, -3.5F, 1, 4, 7, 104, 0)
                .addBox("helm_side_l", 4.25F, -5.25F, -3.5F, 1, 4, 7, 36, 17)
                .addBox("helm_back", -4.5F, -5.25F, 4.25F, 9, 4, 1, 108, 17)
                .addBox("helm_brow", -4.5F, -5.25F, -5.25F, 9, 1, 1, 0, 30),
                PartPose.ZERO);
        r.addOrReplaceChild("chestplate", CubeListBuilder.create()
                .addBox("chest_cuirass", -4.5F, -4.25F, -4.5F, 9, 4, 9, 0, 17)
                .addBox("chest_pauldron_r", -6.5F, -6.5F, -2.5F, 2, 2, 5, 80, 17)
                .addBox("chest_pauldron_l", 4.5F, -6.5F, -2.5F, 2, 2, 5, 94, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("leggings", CubeListBuilder.create()
                .addBox("legs_waist", -3.5F, -14.25F, -3.5F, 7, 3, 7, 52, 17)
                .addBox("legs_skirt", -5.5F, -11.25F, -5.5F, 11, 2, 11, 60, 0),
                PartPose.ZERO);
        r.addOrReplaceChild("boots", CubeListBuilder.create()
                .addBox("boots_band", -7.5F, -2.75F, -7.5F, 15, 2, 15, 0, 0)
                .addBox("boots_toe", -3.0F, -2.25F, -8.25F, 6, 1, 1, 20, 30),
                PartPose.ZERO);
    }

    private static void king(PartDefinition r) {
        r.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helm_side_r", -6.25F, -5.75F, -4.0F, 1, 5, 8, 100, 0)
                .addBox("helm_side_l", 5.25F, -5.75F, -4.0F, 1, 5, 8, 44, 17)
                .addBox("helm_back", -5.5F, -5.75F, 5.25F, 11, 5, 1, 0, 30)
                .addBox("helm_brow", -5.5F, -5.75F, -6.25F, 11, 1, 1, 24, 30),
                PartPose.ZERO);
        r.addOrReplaceChild("chestplate", CubeListBuilder.create()
                .addBox("chest_cuirass", -5.0F, -4.25F, -5.0F, 10, 4, 10, 60, 0)
                .addBox("chest_pauldron_r", -7.5F, -6.75F, -3.0F, 2, 2, 6, 94, 17)
                .addBox("chest_pauldron_l", 5.5F, -6.75F, -3.0F, 2, 2, 6, 110, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("leggings", CubeListBuilder.create()
                .addBox("legs_waist", -4.0F, -17.5F, -4.0F, 8, 3, 8, 62, 17)
                .addBox("legs_skirt", -5.5F, -14.25F, -5.5F, 11, 2, 11, 0, 17),
                PartPose.ZERO);
        r.addOrReplaceChild("boots", CubeListBuilder.create()
                .addBox("boots_band", -7.5F, -3.25F, -7.5F, 15, 2, 15, 0, 0)
                .addBox("boots_toe", -3.0F, -2.75F, -8.25F, 6, 1, 1, 48, 30),
                PartPose.ZERO);
    }

}
