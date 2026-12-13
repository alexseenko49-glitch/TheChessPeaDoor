package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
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
