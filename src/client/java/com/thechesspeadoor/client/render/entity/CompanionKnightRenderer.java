package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.CompanionKnightModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.state.CompanionKnightRenderState;
import com.thechesspeadoor.entity.companion.CompanionKnightEntity;
import com.thechesspeadoor.entity.companion.KnightMood;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The generator knight. Captive moods lie on the side (eased {@code lie}), freed moods stand; the eyes
 * glow with the knight's remaining life energy (66 % in 2026), flickering when it runs low.
 */
public class CompanionKnightRenderer extends MobRenderer<CompanionKnightEntity, CompanionKnightRenderState, CompanionKnightModel> {
    public static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/companion_knight/companion_knight.png");
    public static final Identifier EYES_TEXTURE = TheChessPeaDoor.id("textures/entity/companion_knight/companion_knight_eyes.png");
    /** Lying on its side: the axis of the tipped body sits this high (3 px) above the ground. */
    private static final float LIE_PIVOT = 0.19F;
    /** Lying: shift so the ~1.56-block long body stays centred on the entity position. */
    private static final float LIE_CENTRE = 0.97F;

    private final Map<CompanionKnightEntity, Tracker> trackers = new WeakHashMap<>();

    public CompanionKnightRenderer(EntityRendererProvider.Context context) {
        super(context, new CompanionKnightModel(context.bakeLayer(ModModelLayers.COMPANION_KNIGHT)), 0.4F);
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, state -> EYES_TEXTURE, (state, age) -> state.eyeGlow, this.getModel(), RenderTypes::eyes, true));
    }

    @Override
    public CompanionKnightRenderState createRenderState() {
        return new CompanionKnightRenderState();
    }

    @Override
    public Identifier getTextureLocation(CompanionKnightRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(CompanionKnightEntity entity, CompanionKnightRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        KnightMood mood = entity.getMood();
        Tracker tracker = this.trackers.computeIfAbsent(entity, e -> new Tracker(mood, entity.tickCount, state.ageInTicks));
        if (tracker.mood != mood) {
            tracker.previous = tracker.mood;
            tracker.previousTimeAtSwitch = entity.tickCount - tracker.moodStartTick;
            tracker.mood = mood;
            tracker.moodStartTick = entity.tickCount;
        }
        float moodTime = entity.getMoodTicks() + partialTick;
        state.mood = mood;
        state.previousMood = tracker.previous;
        state.moodTime = moodTime;
        state.previousMoodTime = tracker.previousTimeAtSwitch + moodTime;
        state.energy = Mth.clamp(entity.getEnergy(), 0.0F, 1.0F);
        state.seed = (entity.getId() * 7919) % 1000;

        float dt = Mth.clamp(state.ageInTicks - tracker.lastAge, 0.0F, 5.0F);
        tracker.lastAge = state.ageInTicks;
        float rate = mood == KnightMood.CAPTIVE_STARTLED ? 0.5F : 0.15F;
        tracker.lie += (lieTarget(mood) - tracker.lie) * Math.min(1.0F, dt * rate);
        state.lie = tracker.lie;
        state.eyeGlow = eyeGlow(state);
    }

    /** How far it lies on its side per mood (1 = flat on the side, 0 = upright). */
    private static float lieTarget(KnightMood mood) {
        return switch (mood) {
            case CAPTIVE_DORMANT, CAPTIVE_NOTICE, CAPTIVE_TWITCH, CAPTIVE_REST -> 1.0F;
            case CAPTIVE_STARTLED -> 0.85F;
            case CAPTIVE_APPROACH_FOOD -> 0.8F;
            case CAPTIVE_EATING -> 0.7F;
            case CAPTIVE_BUMP -> 0.6F;
            case FREED, POUNCING, PINNING -> 0.0F;
        };
    }

    /** Eye glow = life energy x how awake it is; a weak, sputtering light below full energy. */
    private static float eyeGlow(CompanionKnightRenderState s) {
        float awake = switch (s.mood) {
            case CAPTIVE_DORMANT -> 0.35F;
            case CAPTIVE_NOTICE -> 0.45F + 0.25F * PoseBlender.smooth(s.moodTime / 12.0F);
            case CAPTIVE_STARTLED, FREED, POUNCING, PINNING -> 1.0F;
            case CAPTIVE_TWITCH -> 0.45F;
            case CAPTIVE_APPROACH_FOOD, CAPTIVE_BUMP -> 0.9F;
            case CAPTIVE_EATING -> 0.8F;
            case CAPTIVE_REST -> 0.6F - 0.2F * PoseBlender.smooth(s.moodTime / 60.0F);
        };
        float flicker = 1.0F;
        if (s.energy < 0.95F) {
            float weak = 1.0F - s.energy;
            if (PoseBlender.hash((int) (s.ageInTicks / 2.0F), s.seed) < weak * 0.25F) {
                flicker = 0.55F;
            }
        }
        return Mth.clamp((0.2F + 0.8F * s.energy) * awake * flicker, 0.0F, 1.0F);
    }

    @Override
    protected void setupRotations(CompanionKnightRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state.lie > 0.001F) {
            // tipped over onto its side around a pivot on the floor
            poseStack.translate(LIE_CENTRE * state.lie - LIE_PIVOT, 0.0F, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F * state.lie));
            poseStack.translate(LIE_PIVOT, 0.0F, 0.0F);
        }
    }

    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    private static final class Tracker {
        KnightMood mood;
        KnightMood previous;
        int moodStartTick;
        int previousTimeAtSwitch;
        float lie;
        float lastAge;

        Tracker(KnightMood mood, int tick, float age) {
            this.mood = mood;
            this.previous = mood;
            this.moodStartTick = tick;
            this.lie = lieTarget(mood);
            this.lastAge = age;
        }
    }
}
