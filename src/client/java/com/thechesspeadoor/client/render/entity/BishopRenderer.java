package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.BishopModel;
import com.thechesspeadoor.client.render.state.BishopRenderState;
import com.thechesspeadoor.entity.piece.BishopEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class BishopRenderer extends ChessPieceRenderer<BishopEntity, BishopRenderState, BishopModel> {
    /** Same thresholds as the server-side freeze rule (look.dir > 0.95 within 32 blocks). */
    private static final double STARE_DOT = 0.95;
    private static final double STARE_RANGE = 32.0;

    public BishopRenderer(EntityRendererProvider.Context context) {
        super(context, new BishopModel(context.bakeLayer(ModModelLayers.BISHOP)), 0.5F, "bishop");
    }

    @Override
    public BishopRenderState createRenderState() {
        return new BishopRenderState();
    }

    @Override
    protected void extractPiece(BishopEntity entity, BishopRenderState state, float partialTick, Tracker tracker) {
        float target = 0.0F;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            Vec3 eye = player.getEyePosition(partialTick);
            Vec3 to = entity.getPosition(partialTick).add(0.0, entity.getBbHeight() * 0.6, 0.0).subtract(eye);
            double dist = to.length();
            if (dist > 0.01 && dist <= STARE_RANGE && player.getViewVector(partialTick).dot(to.scale(1.0 / dist)) > STARE_DOT) {
                target = 1.0F;
            }
        }
        state.watched = tracker.ease(target, 0.25F);
    }

    @Override
    protected float eyeGlow(BishopRenderState s) {
        float base = super.eyeGlow(s);
        if (s.action == PieceAction.PEEK) {
            // the peek is the player's chance to spot it: eyes at full burn, slow throb
            return 0.9F + 0.1F * Mth.sin(s.ageInTicks * 0.25F);
        }
        // stared at, it plays dead: eyes go dim; look away and they burn again
        return Mth.lerp(s.watched * 0.6F, base, 0.3F);
    }
}
