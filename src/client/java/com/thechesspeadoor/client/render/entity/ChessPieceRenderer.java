package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.RenderHooks;
import com.thechesspeadoor.client.render.model.PieceArmorModel;
import com.thechesspeadoor.client.render.model.ShackleChainModel;
import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.thechesspeadoor.client.render.model.ChessPieceModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.state.ChessPieceRenderState;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Shared renderer of the living chess pieces: black lacquer body, an emissive eyes layer and an
 * emissive inlay layer that flares up to telegraph wind-ups (and the king's command / pawn's promotion).
 */
public abstract class ChessPieceRenderer<T extends AbstractChessPieceEntity, S extends ChessPieceRenderState, M extends ChessPieceModel<S>>
        extends MobRenderer<T, S, M> {
    private final Identifier texture;
    private final Identifier eyesTexture;
    private final Identifier glowTexture;
    private final EntityTrackers<AbstractChessPieceEntity, Tracker> trackers = new EntityTrackers<>();

    protected ChessPieceRenderer(EntityRendererProvider.Context context, M model, float shadowRadius, String name) {
        this(context, model, shadowRadius, "piece", name);
    }

    /** Textures under {@code textures/entity/<folder>/<name>{,_eyes,_glow}.png}. */
    protected ChessPieceRenderer(EntityRendererProvider.Context context, M model, float shadowRadius, String folder, String name) {
        super(context, model, shadowRadius);
        this.texture = TheChessPeaDoor.id("textures/entity/" + folder + "/" + name + ".png");
        this.eyesTexture = TheChessPeaDoor.id("textures/entity/" + folder + "/" + name + "_eyes.png");
        this.glowTexture = TheChessPeaDoor.id("textures/entity/" + folder + "/" + name + "_glow.png");
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, this::glowTexture, (state, age) -> state.inlayGlow, model, RenderTypes::eyes, false));
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, this::eyesTexture, (state, age) -> state.eyeGlow, model, RenderTypes::eyes, true));
    }

    @Override
    public Identifier getTextureLocation(S state) {
        return this.texture;
    }

    /** Emissive eyes texture (variants override). */
    protected Identifier eyesTexture(S state) {
        return this.eyesTexture;
    }

    /** Emissive inlay texture (variants override). */
    protected Identifier glowTexture(S state) {
        return this.glowTexture;
    }

    @Override
    public void extractRenderState(T entity, S state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        PieceAction action = entity.getAction();
        Tracker tracker = this.trackers.get(entity, e -> new Tracker(action, entity.tickCount, entity.onGround()));
        if (tracker.action != action) {
            tracker.previous = tracker.action;
            tracker.previousTimeAtSwitch = Math.max(0, entity.tickCount - tracker.actionStartTick);
            tracker.action = action;
            tracker.actionStartTick = entity.tickCount;
        }
        if (tracker.onGround != entity.onGround()) {
            tracker.onGround = entity.onGround();
            if (tracker.onGround) {
                tracker.landTick = entity.tickCount;
            }
        }
        float actionTime = entity.getActionTicks() + partialTick;
        state.kind = entity.getKind();
        state.action = action;
        state.previousAction = tracker.previous;
        state.actionTime = actionTime;
        state.previousActionTime = tracker.previousTimeAtSwitch + actionTime;
        state.verticalSpeed = (float) (entity.getY() - entity.yOld);
        double dx = entity.getX() - entity.xOld;
        double dz = entity.getZ() - entity.zOld;
        state.horizontalSpeed = (float) Math.sqrt(dx * dx + dz * dz);
        state.airborne = !entity.onGround();
        state.side = (entity.getId() & 1) == 0 ? 1.0F : -1.0F;
        state.seed = (entity.getId() * 7919) % 1000;
        state.prisoner = RenderHooks.isPrisonerTagged(entity);
        this.extractPiece(entity, state, partialTick, tracker);
        state.eyeGlow = Mth.clamp(this.eyeGlow(state), 0.0F, 1.0F);
        state.inlayGlow = Mth.clamp(this.inlayGlow(state), 0.0F, 1.0F);
    }

    /** Piece-specific render state values. */
    protected abstract void extractPiece(T entity, S state, float partialTick, Tracker tracker);

    /** Eye brightness: dim while hiding, flaring on wind-up, flickering when stunned. */
    protected float eyeGlow(S s) {
        float age = s.ageInTicks;
        return switch (s.action) {
            case IDLE -> 0.8F + 0.12F * Mth.sin(age * 0.07F + s.seed);
            case WALK -> 0.9F;
            case WINDUP -> PoseBlender.hash((int) age, s.seed) < 0.15F ? 0.6F : 1.0F;
            case DASH, LEAP, PEEK, COMMAND, PROMOTE -> 1.0F;
            case STUNNED -> PoseBlender.hash((int) (age / 2.0F), s.seed) < 0.5F ? 0.15F : 0.6F;
            case HIDE -> 0.25F;
            case MINE -> 0.9F;
            case CRASHED -> 0.2F;
            // v8 work actions (only the white army uses them; WhitePieceRenderer has its own glow)
            case EAT -> 0.55F;
            case BUILD, CRAFT, THROW -> 0.95F;
            // v9: eyes closed while asleep
            case SLEEP -> 0.0F;
            // constants appended later by the gameplay side
            default -> 0.9F;
        };
    }

    /** Inlay brightness: the telegraph before an attack. */
    protected float inlayGlow(S s) {
        return switch (s.action) {
            case WINDUP -> PoseBlender.smooth(s.actionTime / 6.0F) * (0.75F + 0.25F * Mth.sin(s.ageInTicks * 2.3F));
            case DASH -> 0.55F;
            case LEAP -> 0.35F;
            default -> 0.0F;
        };
    }

    /**
     * v9 (§60/§63): adds the prisoner shackles layer — a rusty iron band round the base (the {@code boots} plate of the
     * white pieces' {@link PieceArmorModel} for this kind, textured {@code textures/entity/piece/shackles/<kind>.png})
     * plus a chain trailing back to an iron ball ({@link ShackleChainModel}). {@code bandHalf} / {@code bandY}: the
     * band's half width and middle height in body space (px), where the chain starts at the back.
     */
    protected final void addShackles(EntityRendererProvider.Context context, PieceKind kind, ModelLayerLocation armorLayer,
                                     float bandHalf, float bandY) {
        this.addLayer(new ShacklesLayer(new PieceArmorModel(context.bakeLayer(armorLayer), kind),
                new ShackleChainModel(context.bakeLayer(ModModelLayers.SHACKLE_CHAIN)),
                TheChessPeaDoor.id("textures/entity/piece/shackles/" + kind.name().toLowerCase(java.util.Locale.ROOT) + ".png"),
                bandHalf, bandY));
    }

    private final class ShacklesLayer extends RenderLayer<S, M> {
        private final PieceArmorModel band;
        private final ShackleChainModel chain;
        private final Identifier bandTexture;
        private final Identifier chainTexture = TheChessPeaDoor.id("textures/entity/piece/shackle_chain.png");
        private final float bandHalf;
        private final float bandY;

        ShacklesLayer(PieceArmorModel band, ShackleChainModel chain, Identifier bandTexture, float bandHalf, float bandY) {
            super(ChessPieceRenderer.this);
            this.band = band;
            this.chain = chain;
            this.bandTexture = bandTexture;
            this.bandHalf = bandHalf;
            this.bandY = bandY;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (!state.prisoner || state.isInvisible) {
                return;
            }
            poseStack.pushPose();
            ChessPieceRenderer.this.getModel().translateTo(poseStack, PieceArmorModel.BODY);
            collector.order(1).submitModelPart(this.band.slot(PieceArmorModel.BOOTS), poseStack,
                    RenderTypes.entityCutoutNoCull(this.bandTexture), light, OverlayTexture.NO_OVERLAY, null, -1, null);
            poseStack.translate(0.0F, this.bandY / 16.0F, this.bandHalf / 16.0F);
            // the chain drags behind and sways a little as the prisoner shuffles along
            poseStack.mulPose(Axis.YP.rotation(Mth.sin(state.walkAnimationPos * 0.4F) * 0.25F * Math.min(1.0F, state.walkAnimationSpeed * 2.0F)));
            collector.order(1).submitModelPart(this.chain.chain(), poseStack,
                    RenderTypes.entityCutoutNoCull(this.chainTexture), light, OverlayTexture.NO_OVERLAY, null, -1, null);
            poseStack.popPose();
        }
    }

    /** Per-entity memory used for smooth transitions. */
    protected static final class Tracker {
        PieceAction action;
        PieceAction previous;
        int actionStartTick;
        int previousTimeAtSwitch;
        boolean onGround;
        int landTick = -1000;
        /** Free smoothed value for subclasses. */
        float smoothed;

        Tracker(PieceAction action, int tick, boolean onGround) {
            this.action = action;
            this.previous = action;
            this.actionStartTick = tick;
            this.onGround = onGround;
        }

        public int landTick() {
            return this.landTick;
        }

        /** Eases {@link #smoothed} toward a target and returns it. */
        public float ease(float target, float rate) {
            this.smoothed += (target - this.smoothed) * rate;
            return this.smoothed;
        }
    }
}
