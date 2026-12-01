package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.ChessMonsterModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.state.ChessMonsterRenderState;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterPhase;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.LightTexture;
import com.mojang.math.Axis;
import org.jspecify.annotations.Nullable;

/**
 * Renders the Chess Monster: procedural phase animation, emissive eyes, rising through the floor
 * while EMERGING and sinking/shrinking/dissolving while DEFEATED.
 */
public class ChessMonsterRenderer extends MobRenderer<ChessMonsterEntity, ChessMonsterRenderState, ChessMonsterModel> {
    public static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/chess_monster/chess_monster.png");
    public static final Identifier EYES_TEXTURE = TheChessPeaDoor.id("textures/entity/chess_monster/chess_monster_eyes.png");

    /** How far below its standing position the model starts while EMERGING (blocks). */
    public static final float EMERGE_DEPTH = 3.2F;
    public static final float HUNCH_DEGREES = 40.0F;
    /** Duration of the DEFEATED phase in ticks. */
    public static final float DEFEAT_TICKS = 60.0F;
    /** Duration of the PETRIFYING phase in ticks (stone spreads over the body). */
    public static final float PETRIFY_TICKS = 60.0F;
    /** How far it tips over backwards while FALLING. */
    public static final float FALL_TILT_DEGREES = 165.0F;
    /** Lying flat: lift (the shoulder blades stick out 3 px behind the pivot) and shift to centre the body. */
    private static final float LYING_LIFT = 0.19F;
    private static final float LYING_SHIFT = 1.45F;
    /** Phases that never hunch under a low ceiling. */
    private static final java.util.Set<MonsterPhase> NO_HUNCH = java.util.EnumSet.of(
            MonsterPhase.CLIMBING, MonsterPhase.REACHING, MonsterPhase.FALLING, MonsterPhase.UNCONSCIOUS,
            MonsterPhase.PETRIFYING, MonsterPhase.EMERGING);

    /** Per-entity memory (previous phase, countdown changes) for smooth transitions. */
    private final Map<ChessMonsterEntity, Tracker> trackers = new WeakHashMap<>();

    public ChessMonsterRenderer(EntityRendererProvider.Context context) {
        super(context, new ChessMonsterModel(context.bakeLayer(ModModelLayers.CHESS_MONSTER)), 0.55F);
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this,
                state -> EYES_TEXTURE,
                (state, age) -> state.eyeGlow,
                this.getModel(),
                RenderTypes::eyes,
                true));
        this.addLayer(new PetrifyLayer(this));
    }

    @Override
    public ChessMonsterRenderState createRenderState() {
        return new ChessMonsterRenderState();
    }

    @Override
    public Identifier getTextureLocation(ChessMonsterRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(ChessMonsterEntity entity, ChessMonsterRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        MonsterPhase phase = entity.getPhase();
        float phaseTime = entity.getPhaseTicks() + partialTick;
        int countdown = entity.getCountdown();

        Tracker tracker = this.trackers.computeIfAbsent(entity, e -> new Tracker(phase, countdown, entity.tickCount));
        if (tracker.phase != phase) {
            tracker.previous = tracker.phase;
            tracker.previousTimeAtSwitch = entity.tickCount - tracker.phaseStartTick;
            tracker.phase = phase;
            tracker.phaseStartTick = entity.tickCount;
        }
        if (tracker.countdown != countdown) {
            tracker.countdown = countdown;
            tracker.countChangeTick = entity.tickCount;
        }

        state.phase = phase;
        state.previousPhase = tracker.previous;
        state.phaseTime = phaseTime;
        state.previousPhaseTime = tracker.previousTimeAtSwitch + phaseTime;
        state.emergeProgress = entity.getEmergeProgress(partialTick);
        state.defeatProgress = phase == MonsterPhase.DEFEATED ? Mth.clamp(phaseTime / DEFEAT_TICKS, 0.0F, 1.0F) : 0.0F;
        state.countdown = countdown;
        state.ticksSinceCount = tracker.countChangeTick < 0 ? 1000.0F : entity.tickCount - tracker.countChangeTick + partialTick;
        double dx = entity.getX() - entity.xOld;
        double dz = entity.getZ() - entity.zOld;
        state.horizontalSpeed = (float) Math.sqrt(dx * dx + dz * dz);
        state.side = (entity.getId() & 1) == 0 ? 1.0F : -1.0F;
        state.seed = (entity.getId() * 7919) % 1000;
        state.alpha = phase == MonsterPhase.DEFEATED ? 1.0F - PoseBlender.smooth(0.55F, 1.0F, state.defeatProgress) : 1.0F;
        state.petrify = phase == MonsterPhase.PETRIFYING ? Mth.clamp(phaseTime / PETRIFY_TICKS, 0.0F, 1.0F) : 0.0F;
        state.lying = phase == MonsterPhase.UNCONSCIOUS ? PoseBlender.smooth(phaseTime / 10.0F) : 0.0F;
        state.fallTilt = phase == MonsterPhase.FALLING ? FALL_TILT_DEGREES * PoseBlender.smooth(phaseTime / 25.0F) : 0.0F;
        state.eyeGlow = eyeGlow(state) * state.alpha;

        // Never pitch black: the pale skin keeps a faint glow so the silhouette reads at night.
        int light = state.lightCoords;
        state.lightCoords = LightTexture.pack(Math.max(LightTexture.block(light), MIN_BLOCK_LIGHT), LightTexture.sky(light));

        // Hunch under low ceilings: the 0.6 x 1.9 hitbox squeezes through 1x2 doorways, the 3-block model bends.
        boolean lowCeiling = !entity.level().noCollision(entity,
                new AABB(entity.getX() - 0.25, entity.getY() + 1.95, entity.getZ() - 0.25,
                        entity.getX() + 0.25, entity.getY() + 2.95, entity.getZ() + 0.25));
        float target = lowCeiling && !NO_HUNCH.contains(phase) ? 1.0F : 0.0F;
        float dt = Math.max(0.0F, Math.min(5.0F, state.ageInTicks - tracker.lastAge));
        tracker.lastAge = state.ageInTicks;
        tracker.hunch += (target - tracker.hunch) * Math.min(1.0F, dt * 0.25F);
        state.hunch = tracker.hunch;
    }

    private static final int MIN_BLOCK_LIGHT = 9;

    /** Eye brightness per phase: steady while watching, flickering in chases, strobing while screaming. */
    private static float eyeGlow(ChessMonsterRenderState s) {
        float age = s.ageInTicks;
        int step = (int) age;
        return switch (s.phase) {
            case WATCHING -> 0.85F + 0.15F * Mth.sin(age * 0.08F);
            case OFFERING, PLAYING -> 0.75F + 0.1F * Mth.sin(age * 0.05F);
            case COUNTING -> s.ticksSinceCount < 6.0F ? 1.0F : 0.7F;
            case HUNTING -> PoseBlender.hash(step / 2, s.seed) < 0.08F ? 0.35F : 0.95F;
            case FRENZY -> PoseBlender.hash(step, s.seed) < 0.2F ? 0.25F : 1.0F;
            case BRILLIANT -> 1.0F;
            case SCREAMING -> (step & 1) == 0 ? 1.0F : 0.55F;
            case EMERGING -> 0.3F + 0.7F * PoseBlender.smooth(0.3F, 0.9F, s.emergeProgress);
            case COMMANDING -> 0.85F + 0.15F * Mth.sin(age * 0.6F);
            case DEFEATED -> 1.0F - s.defeatProgress;
            case FLEEING -> 0.6F;
            case PINNED -> PoseBlender.hash(step / 3, s.seed) < 0.25F ? 0.5F : 1.0F;
            case CLIMBING -> 0.9F;
            case REACHING -> 0.85F + 0.15F * Mth.sin(age * 0.3F);
            case FALLING -> PoseBlender.hash(step, s.seed) < 0.35F ? 0.3F : 0.9F;
            case UNCONSCIOUS -> 0.06F + 0.04F * Mth.sin(age * 0.028F);
            case PETRIFYING -> 1.0F - PoseBlender.smooth(0.2F, 0.85F, s.petrify);
            default -> 0.8F;
        };
    }

    @Override
    protected void setupRotations(ChessMonsterRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state.fallTilt > 0.0F) {
            // tumbling over backwards around the middle of the body
            poseStack.translate(0.0F, 1.5F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(state.fallTilt));
            poseStack.translate(0.0F, -1.5F, 0.0F);
        }
        if (state.lying > 0.0F) {
            // flat on its back: face up, head away from where it faced, centred on the hitbox
            poseStack.translate(0.0F, LYING_LIFT * state.lying, -LYING_SHIFT * state.lying);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F * state.lying));
        }
    }

    @Override
    public Vec3 getRenderOffset(ChessMonsterRenderState state) {
        Vec3 base = super.getRenderOffset(state);
        float down = 0.0F;
        if (state.phase == MonsterPhase.EMERGING) {
            down = (1.0F - state.emergeProgress) * EMERGE_DEPTH;
        } else if (state.phase == MonsterPhase.DEFEATED) {
            float sink = PoseBlender.smooth(0.35F, 1.0F, state.defeatProgress);
            down = sink * sink * 2.2F;
        }
        return down == 0.0F ? base : base.add(0.0, -down, 0.0);
    }

    @Override
    protected void scale(ChessMonsterRenderState state, PoseStack poseStack) {
        if (state.hunch > 0.001F) {
            // bend forward from the feet and compress: ~1.8 blocks tall when fully hunched
            poseStack.translate(0.0F, 1.501F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-HUNCH_DEGREES * state.hunch));
            poseStack.scale(1.0F, 1.0F - 0.22F * state.hunch, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
        }
        if (state.phase == MonsterPhase.DEFEATED) {
            float shrink = 1.0F - 0.45F * PoseBlender.smooth(0.3F, 1.0F, state.defeatProgress);
            poseStack.scale(shrink, shrink, shrink);
        }
    }

    @Override
    protected float getShadowRadius(ChessMonsterRenderState state) {
        float radius = super.getShadowRadius(state);
        if (state.phase == MonsterPhase.EMERGING) {
            radius *= state.emergeProgress;
        } else if (state.phase == MonsterPhase.DEFEATED) {
            radius *= state.alpha;
        }
        return radius;
    }

    @Override
    protected @Nullable RenderType getRenderType(ChessMonsterRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible && state.alpha < 0.999F) {
            return RenderTypes.entityTranslucent(this.getTextureLocation(state));
        }
        return super.getRenderType(state, bodyVisible, translucent, glowing);
    }

    @Override
    protected int getModelTint(ChessMonsterRenderState state) {
        return state.alpha < 0.999F ? ARGB.white(Math.max(state.alpha, 0.0F)) : -1;
    }

    @Override
    protected float getFlipDegrees() {
        return 0.0F;  // never flips over like vanilla mobs; DEFEATED handles its own collapse
    }

    private static final class Tracker {
        MonsterPhase phase;
        MonsterPhase previous;
        float hunch;
        float lastAge;
        int phaseStartTick;
        int previousTimeAtSwitch;
        int countdown;
        int countChangeTick = -1;

        Tracker(MonsterPhase phase, int countdown, int tick) {
            this.phase = phase;
            this.previous = phase;
            this.phaseStartTick = tick;
            this.countdown = countdown;
        }
    }
}
