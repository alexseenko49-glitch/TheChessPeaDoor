package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.RenderHooks;
import net.minecraft.resources.Identifier;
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
    private static final Identifier SCOUT_TEXTURE = TheChessPeaDoor.id("textures/entity/piece/bishop_scout.png");
    private static final Identifier SCOUT_EYES = TheChessPeaDoor.id("textures/entity/piece/bishop_scout_eyes.png");
    private static final Identifier SCOUT_GLOW = TheChessPeaDoor.id("textures/entity/piece/bishop_scout_glow.png");

    public BishopRenderer(EntityRendererProvider.Context context) {
        super(context, new BishopModel(context.bakeLayer(ModModelLayers.BISHOP)), 0.5F, "bishop");
        this.addShackles(context, com.thechesspeadoor.entity.piece.PieceKind.BISHOP, ModModelLayers.WHITE_ARMOR_BISHOP, 7.5F, -1.75F);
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
        state.scout = RenderHooks.isScout(entity);
    }

    @Override
    public Identifier getTextureLocation(BishopRenderState state) {
        return state.scout ? SCOUT_TEXTURE : super.getTextureLocation(state);
    }

    @Override
    protected Identifier eyesTexture(BishopRenderState state) {
        return state.scout ? SCOUT_EYES : super.eyesTexture(state);
    }

    @Override
    protected Identifier glowTexture(BishopRenderState state) {
        return state.scout ? SCOUT_GLOW : super.glowTexture(state);
    }

    @Override
    protected float eyeGlow(BishopRenderState s) {
        float glow = bishopEyeGlow(s);
        // the scout only watches: two dim embers under the hood, a slow unsettled throb
        return s.scout ? glow * (0.55F + 0.1F * Mth.sin(s.ageInTicks * 0.09F + s.seed)) : glow;
    }

    private float bishopEyeGlow(BishopRenderState s) {
        float base = super.eyeGlow(s);
        if (s.action == PieceAction.PEEK) {
            // the peek is the player's chance to spot it: eyes at full burn, slow throb
            return 0.9F + 0.1F * Mth.sin(s.ageInTicks * 0.25F);
        }
        // stared at, it plays dead: eyes go dim; look away and they burn again
        return Mth.lerp(s.watched * 0.6F, base, 0.3F);
    }
}
