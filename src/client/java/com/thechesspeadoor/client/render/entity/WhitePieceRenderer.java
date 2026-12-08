package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.BishopModel;
import com.thechesspeadoor.client.render.model.ChessPieceModel;
import com.thechesspeadoor.client.render.model.KingModel;
import com.thechesspeadoor.client.render.model.KnightModel;
import com.thechesspeadoor.client.render.model.PawnModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.model.QueenModel;
import com.thechesspeadoor.client.render.model.RookModel;
import com.thechesspeadoor.client.render.state.BishopRenderState;
import com.thechesspeadoor.client.render.state.ChessPieceRenderState;
import com.thechesspeadoor.client.render.state.KingRenderState;
import com.thechesspeadoor.client.render.state.KnightRenderState;
import com.thechesspeadoor.client.render.state.PawnRenderState;
import com.thechesspeadoor.client.render.state.QueenRenderState;
import com.thechesspeadoor.client.render.state.RookRenderState;
import com.thechesspeadoor.entity.army.WhitePieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import java.util.function.Supplier;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * v7 white pieces (ARCHITECTURE.md §46): the black pieces' models and animations with ivory-marble + gold textures
 * ({@code textures/entity/white_piece/white_<kind>{,_tamed,_eyes,_glow}.png}). Tamed pieces switch to the
 * {@code _tamed} texture (gold collar / crest). The main-hand item (pickaxe / sword) floats at the piece's right side
 * as if held by an invisible hand: it follows the body's hop/lean, bobs gently and swings with the melee attack.
 *
 * <p>One class for all six kinds (they share {@link WhitePieceEntity}); {@link #create} builds each.
 */
public class WhitePieceRenderer<S extends ChessPieceRenderState, M extends ChessPieceModel<S>>
        extends MobRenderer<WhitePieceEntity, S, M> {
    private final Supplier<S> stateFactory;
    private final Identifier texture;
    private final Identifier tamedTexture;
    private final Identifier eyesTexture;
    private final Identifier glowTexture;
    /** Item anchor ("hand") relative to the model's upper pivot, in model px, and the item scale. */
    private final float handX;
    private final float handY;
    private final float handZ;
    private final float itemScale;
    private final EntityTrackers<WhitePieceEntity, Tracker> trackers = new EntityTrackers<>();

    public WhitePieceRenderer(EntityRendererProvider.Context context, M model, Supplier<S> stateFactory, float shadow,
                              String kind, float handX, float handY, float handZ, float itemScale) {
        super(context, model, shadow);
        this.stateFactory = stateFactory;
        String base = "textures/entity/white_piece/white_" + kind;
        this.texture = TheChessPeaDoor.id(base + ".png");
        this.tamedTexture = TheChessPeaDoor.id(base + "_tamed.png");
        this.eyesTexture = TheChessPeaDoor.id(base + "_eyes.png");
        this.glowTexture = TheChessPeaDoor.id(base + "_glow.png");
        this.handX = handX;
        this.handY = handY;
        this.handZ = handZ;
        this.itemScale = itemScale;
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> this.glowTexture, (s, age) -> s.inlayGlow, model,
                RenderTypes::eyes, false));
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> this.eyesTexture, (s, age) -> s.eyeGlow, model,
                RenderTypes::eyes, false));
        this.addLayer(new HeldItemLayer());
    }

    /** The renderer of one white piece kind ("pawn" .. "king"). */
    public static WhitePieceRenderer<?, ?> create(EntityRendererProvider.Context ctx, String kind) {
        return switch (kind) {
            case "pawn" -> new WhitePieceRenderer<>(ctx, new PawnModel(ctx.bakeLayer(ModModelLayers.PAWN)),
                    PawnRenderState::new, 0.35F, kind, -5.0F, -1.0F, -1.0F, 0.7F);
            case "knight" -> new WhitePieceRenderer<>(ctx, new KnightModel(ctx.bakeLayer(ModModelLayers.KNIGHT)),
                    KnightRenderState::new, 0.4F, kind, -4.5F, -4.0F, -2.0F, 0.8F);
            case "bishop" -> new WhitePieceRenderer<>(ctx, new BishopModel(ctx.bakeLayer(ModModelLayers.BISHOP)),
                    BishopRenderState::new, 0.5F, kind, -6.0F, -1.0F, -1.5F, 0.9F);
            case "rook" -> new WhitePieceRenderer<>(ctx, new RookModel(ctx.bakeLayer(ModModelLayers.ROOK)),
                    RookRenderState::new, 0.55F, kind, -6.5F, 9.0F, -1.5F, 1.0F);
            case "queen" -> new WhitePieceRenderer<>(ctx, new QueenModel(ctx.bakeLayer(ModModelLayers.QUEEN)),
                    QueenRenderState::new, 0.45F, kind, -5.0F, 3.0F, -1.5F, 0.95F);
            default -> new WhitePieceRenderer<>(ctx, new KingModel(ctx.bakeLayer(ModModelLayers.KING)),
                    KingRenderState::new, 0.5F, "king", -5.5F, 4.0F, -1.5F, 1.0F);
        };
    }

    @Override
    public S createRenderState() {
        return this.stateFactory.get();
    }

    @Override
    public Identifier getTextureLocation(S state) {
        return state.tamed ? this.tamedTexture : this.texture;
    }

    @Override
    public void extractRenderState(WhitePieceEntity entity, S state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        PieceAction action = entity.getAction();
        Tracker tr = this.trackers.get(entity, e -> new Tracker(action, entity.tickCount, entity.onGround()));
        if (tr.action != action) {
            tr.previous = tr.action;
            tr.previousTimeAtSwitch = Math.max(0, entity.tickCount - tr.actionStartTick);
            tr.action = action;
            tr.actionStartTick = entity.tickCount;
        }
        if (tr.onGround != entity.onGround()) {
            tr.onGround = entity.onGround();
            if (tr.onGround) {
                tr.landTick = entity.tickCount;
            }
        }
        tr.smooth.frame(state.ageInTicks);
        float actionTime = entity.getActionTicks() + partialTick;
        state.kind = entity.getKind();
        state.action = action;
        state.previousAction = tr.previous;
        state.actionTime = actionTime;
        state.previousActionTime = tr.previousTimeAtSwitch + actionTime;
        state.verticalSpeed = (float) (entity.getY() - entity.yOld);
        double dx = entity.getX() - entity.xOld;
        double dz = entity.getZ() - entity.zOld;
        state.horizontalSpeed = (float) Math.sqrt(dx * dx + dz * dz);
        state.airborne = !entity.onGround();
        state.side = (entity.getId() & 1) == 0 ? 1.0F : -1.0F;
        state.seed = (entity.getId() * 7919) % 1000;
        state.tamed = entity.isTame();
        state.attackTime = entity.getAttackAnim(partialTick);
        this.itemModelResolver.updateForLiving(state.heldItem, entity.getMainHandItem(),
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);

        // per-kind extras of the shared piece models
        if (state instanceof PawnRenderState p) {
            p.promoteProgress = action == PieceAction.PROMOTE ? Mth.clamp(actionTime / PawnRenderer.PROMOTE_TICKS, 0.0F, 1.0F) : 0.0F;
        } else if (state instanceof KnightRenderState k) {
            k.ticksSinceLanding = Mth.clamp(entity.tickCount - tr.landTick + partialTick, 0.0F, 100.0F);
        } else if (state instanceof BishopRenderState b) {
            b.watched = 0.0F;
            b.scout = false;
        } else if (state instanceof RookRenderState r) {
            float target = action == PieceAction.DASH ? Mth.clamp(state.horizontalSpeed / 0.7F, 0.0F, 1.0F) : 0.0F;
            r.chargeSpeed = tr.smooth.ease(0, target, 0.3F);
        } else if (state instanceof QueenRenderState q) {
            q.hover = tr.smooth.ease(0, Mth.clamp((state.horizontalSpeed - 0.12F) / 0.3F, 0.0F, 1.0F), 0.08F);
            q.shadow = false;
            q.shadowAlpha = 1.0F;
        } else if (state instanceof KingRenderState k) {
            k.commandProgress = action == PieceAction.COMMAND ? PoseBlender.smooth(actionTime / 10.0F) : 0.0F;
        }
        state.eyeGlow = Mth.clamp(eyeGlow(state, entity.isAggressive()), 0.0F, 1.0F);
        state.inlayGlow = Mth.clamp(inlayGlow(state), 0.0F, 1.0F);
    }

    /** Calm azure eyes; brighter when fighting, flickering when stunned. */
    private static float eyeGlow(ChessPieceRenderState s, boolean aggressive) {
        float age = s.ageInTicks;
        float base = aggressive ? 1.0F : 0.7F + 0.12F * Mth.sin(age * 0.06F + s.seed);
        return switch (s.action) {
            case STUNNED -> PoseBlender.hash((int) (age / 2.0F), s.seed) < 0.5F ? 0.15F : 0.6F;
            case HIDE, CRASHED -> 0.25F;
            case DASH, LEAP, COMMAND, PROMOTE, WINDUP -> 1.0F;
            default -> base;
        };
    }

    /** Gold inlay glow: wind-up telegraph, the king's command, promotion. */
    private static float inlayGlow(ChessPieceRenderState s) {
        return switch (s.action) {
            case WINDUP -> PoseBlender.smooth(s.actionTime / 6.0F) * (0.75F + 0.25F * Mth.sin(s.ageInTicks * 2.3F));
            case DASH -> 0.55F;
            case LEAP -> 0.35F;
            case COMMAND -> (s instanceof KingRenderState k ? k.commandProgress : 1.0F) * (0.8F + 0.2F * Mth.sin(s.ageInTicks * 0.9F));
            case PROMOTE -> s instanceof PawnRenderState p ? 0.35F + 0.65F * p.promoteProgress : 0.8F;
            default -> 0.0F;
        };
    }

    /** The held pickaxe / sword, hanging at the piece's right side. */
    private final class HeldItemLayer extends RenderLayer<S, M> {
        HeldItemLayer() {
            super(WhitePieceRenderer.this);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (state.heldItem.isEmpty()) {
                return;
            }
            WhitePieceRenderer<S, M> r = WhitePieceRenderer.this;
            poseStack.pushPose();
            r.getModel().translateToUpper(poseStack);
            float bob = Mth.sin(state.ageInTicks * 0.09F + state.seed) * 0.4F;
            poseStack.translate(r.handX / 16.0F, (r.handY + bob) / 16.0F, r.handZ / 16.0F);
            poseStack.scale(r.itemScale, r.itemScale, r.itemScale);
            // an invisible 10 px "arm" from a virtual shoulder: the vanilla third-person hand transform below
            // expects the pose at the shoulder; the melee swing rotates the arm forward and down
            poseStack.translate(0.0F, -10.0F / 16.0F, 0.0F);
            float swing = state.attackTime > 0.0F ? Mth.sin(state.attackTime * Mth.PI) : 0.0F;
            float armX = -0.25F - 1.4F * swing + Mth.sin(state.ageInTicks * 0.07F + state.seed) * 0.05F;
            poseStack.mulPose(Axis.XP.rotation(armX));
            poseStack.mulPose(Axis.ZP.rotation(0.12F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.translate(1.0F / 16.0F, 0.125F, -0.625F);
            state.heldItem.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    private static final class Tracker {
        PieceAction action;
        PieceAction previous;
        int actionStartTick;
        int previousTimeAtSwitch;
        boolean onGround;
        int landTick = -1000;
        final Smoother smooth = new Smoother(1);

        Tracker(PieceAction action, int tick, boolean onGround) {
            this.action = action;
            this.previous = action;
            this.actionStartTick = tick;
            this.onGround = onGround;
        }
    }
}
