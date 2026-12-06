package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.ChessSpiderModel;
import com.thechesspeadoor.client.render.state.ChessSpiderRenderState;
import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Chess Spider: rotates the model so its feet touch {@link ChessSpiderEntity#getClingFace()} — floor (normal
 * yaw), ceiling (flipped upside down around its forward axis) or a wall (feet against the wall, face pointing
 * up the wall) — and eases between orientations so it visibly crawls over edges. Eyes glint faintly at night.
 */
public class ChessSpiderRenderer extends MobRenderer<ChessSpiderEntity, ChessSpiderRenderState, ChessSpiderModel> {
    public static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/chess_spider/chess_spider.png");
    public static final Identifier EYES = TheChessPeaDoor.id("textures/entity/chess_spider/chess_spider_eyes.png");

    private final Map<ChessSpiderEntity, Tracker> trackers = new WeakHashMap<>();

    public ChessSpiderRenderer(EntityRendererProvider.Context context) {
        super(context, new ChessSpiderModel(context.bakeLayer(ModModelLayers.CHESS_SPIDER)), 0.5F);
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, state -> EYES, (state, age) -> 0.75F + 0.25F * Mth.sin(age * 0.13F + state.seed),
                this.getModel(), RenderTypes::eyes, true));
    }

    @Override
    public ChessSpiderRenderState createRenderState() {
        return new ChessSpiderRenderState();
    }

    @Override
    public Identifier getTextureLocation(ChessSpiderRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(ChessSpiderEntity entity, ChessSpiderRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Tracker tr = this.trackers.computeIfAbsent(entity, e -> new Tracker(state.ageInTicks));
        float dt = Mth.clamp(state.ageInTicks - tr.lastAge, 0.0F, 5.0F);
        tr.lastAge = state.ageInTicks;
        Direction face = entity.getClingFace();
        float w = entity.getBbWidth();
        float h = entity.getBbHeight();
        Quaternionf target = new Quaternionf();
        Vector3f offset = new Vector3f();
        float yaw = 180.0F - state.bodyRot;
        if (face == Direction.UP) {
            target.rotationY(yaw * Mth.DEG_TO_RAD).rotateZ(Mth.PI);
            offset.set(0.0F, h, 0.0F);
        } else if (face.getAxis().isHorizontal()) {
            // feet toward the wall (local up -> away from it), face pointing up the wall (local -z -> world up)
            Vector3f d = new Vector3f(face.getStepX(), face.getStepY(), face.getStepZ());
            Vector3f up = new Vector3f(d).negate();
            Vector3f back = new Vector3f(0.0F, -1.0F, 0.0F);
            Vector3f right = new Vector3f(up).cross(back);
            Matrix3f m = new Matrix3f(right, up, back);
            target.setFromNormalized(m);
            offset.set(d.x * w * 0.5F, h * 0.5F, d.z * w * 0.5F);
        } else {
            target.rotationY(yaw * Mth.DEG_TO_RAD);
        }
        if (!tr.initialised) {
            tr.orientation.set(target);
            tr.offset.set(offset);
            tr.initialised = true;
        } else {
            float k = Math.min(1.0F, dt * 0.35F);
            tr.orientation.slerp(target, k);
            tr.offset.lerp(offset, k);
        }
        state.orientation.set(tr.orientation);
        state.footOffset.set(tr.offset);
        state.clinging = face != Direction.DOWN;
        tr.scared += ((entity.isScared() ? 1.0F : 0.0F) - tr.scared) * Math.min(1.0F, dt * 0.3F);
        tr.dropping += ((entity.isDropping() ? 1.0F : 0.0F) - tr.dropping) * Math.min(1.0F, dt * 0.4F);
        state.scared = tr.scared;
        state.dropping = tr.dropping;
        state.seed = (entity.getId() * 7919) % 1000;
    }

    @Override
    protected void setupRotations(ChessSpiderRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        poseStack.translate(state.footOffset.x, state.footOffset.y, state.footOffset.z);
        poseStack.mulPose(state.orientation);
        if (state.deathTime > 0.0F) {
            // curls up and rolls onto its back
            float f = Mth.sqrt(Math.min(1.0F, (state.deathTime - 1.0F) / 20.0F * 1.6F));
            poseStack.translate(0.0F, 0.25F * f, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(f * 180.0F));
            poseStack.translate(0.0F, -0.25F * f, 0.0F);
        }
    }

    private static final class Tracker {
        final Quaternionf orientation = new Quaternionf();
        final Vector3f offset = new Vector3f();
        boolean initialised;
        float lastAge;
        float scared;
        float dropping;

        Tracker(float age) {
            this.lastAge = age;
        }
    }
}
