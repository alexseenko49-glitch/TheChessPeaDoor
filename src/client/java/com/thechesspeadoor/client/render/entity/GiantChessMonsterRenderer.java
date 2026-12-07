package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.GiantChessMonsterModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.state.GiantChessMonsterRenderState;
import com.thechesspeadoor.entity.boss.BossPhase;
import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The Giant Chess Monster boss (ARCHITECTURE.md §36): the Chess Monster's model and textures (+ emissive eyes)
 * scaled x{@link GiantChessMonsterEntity#SCALE}, sunk so its hips sit at the entity position (the ground point
 * where the waist comes out): legs stay in the ground, torso, head and the long arms (resting on the surface
 * ~21 blocks in front of it) loom ~20 blocks high. EMERGING raises it from below, DYING sinks it back
 * ({@link GiantChessMonsterEntity#getEmergeProgress}); nothing is clipped, the ground simply hides what is below.
 * Kicks up block dust around the waistline while it rises/sinks and when a slam lands.
 */
public class GiantChessMonsterRenderer
        extends MobRenderer<GiantChessMonsterEntity, GiantChessMonsterRenderState, GiantChessMonsterModel> {
    /** Model px from the feet up to the hips' pivot (ChessMonsterModel: hips at y = 24 - 21). */
    private static final float HIP_HEIGHT_PX = 21.0F;
    /** Extra depth below the waist-at-ground pose when fully sunk (blocks): the whole body is underground. */
    private static final float SUNK_DEPTH = 24.0F;
    /** Culling box half width / height around the entity (blocks): arms reach ~22 blocks forward or up. */
    private static final double CULL_RADIUS = 26.0;
    private static final double CULL_UP = 34.0;
    private static final double CULL_DOWN = 18.0;
    private static final int MIN_BLOCK_LIGHT = 7;

    private final EntityTrackers<GiantChessMonsterEntity, Tracker> trackers = new EntityTrackers<>();

    public GiantChessMonsterRenderer(EntityRendererProvider.Context context) {
        super(context, new GiantChessMonsterModel(context.bakeLayer(ModModelLayers.CHESS_MONSTER)), 6.0F);
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, state -> ChessMonsterRenderer.EYES_TEXTURE, (state, age) -> state.eyeGlow, this.getModel(),
                RenderTypes::eyes, true));
    }

    @Override
    public GiantChessMonsterRenderState createRenderState() {
        return new GiantChessMonsterRenderState();
    }

    @Override
    public Identifier getTextureLocation(GiantChessMonsterRenderState state) {
        return ChessMonsterRenderer.TEXTURE;
    }

    @Override
    public void extractRenderState(GiantChessMonsterEntity entity, GiantChessMonsterRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        BossPhase phase = entity.getBossPhase();
        Tracker tr = this.trackers.get(entity, e -> new Tracker(phase, entity.tickCount));
        if (tr.phase != phase) {
            tr.previous = tr.phase;
            tr.previousTimeAtSwitch = Math.max(0, entity.tickCount - tr.phaseStartTick);
            tr.phase = phase;
            tr.phaseStartTick = entity.tickCount;
        }
        float phaseTime = Math.max(0.0F, entity.getPhaseTicks() + partialTick);
        state.phase = phase;
        state.previousPhase = tr.previous;
        state.phaseTime = phaseTime;
        state.previousPhaseTime = tr.previousTimeAtSwitch + phaseTime;
        float emerge = entity.getEmergeProgress(partialTick);
        state.emerge = Float.isFinite(emerge) ? Mth.clamp(emerge, 0.0F, 1.0F) : 1.0F;
        state.seed = (entity.getId() * 7919) % 1000;
        state.eyeGlow = eyeGlow(state);
        // vanilla death flip / red flash would look silly at this size: DYING animates the death itself
        state.deathTime = 0.0F;
        int light = state.lightCoords;
        state.lightCoords = LightTexture.pack(Math.max(LightTexture.block(light), MIN_BLOCK_LIGHT), LightTexture.sky(light));
        if (entity.tickCount != tr.lastDustTick) {
            tr.lastDustTick = entity.tickCount;
            dust(entity, state);
        }
    }

    private static float eyeGlow(GiantChessMonsterRenderState s) {
        int step = (int) s.ageInTicks;
        return switch (s.phase) {
            case EMERGING -> 0.25F + 0.75F * PoseBlender.smooth(0.4F, 0.95F, s.emerge);
            case ROAR, SUMMON -> (step & 2) == 0 ? 1.0F : 0.7F;
            case STAGGER -> PoseBlender.hash(step / 2, s.seed) < 0.4F ? 0.2F : 0.6F;
            case DYING -> Math.max(0.0F, 1.0F - s.phaseTime / 80.0F);
            case SLAM_LEFT, SLAM_RIGHT, GRAB, SWEEP -> 1.0F;
            default -> 0.85F + 0.15F * Mth.sin(s.ageInTicks * 0.07F);
        };
    }

    /** Block dust where the body breaks the surface (rising/sinking) and a burst when a slam lands. */
    private static void dust(GiantChessMonsterEntity entity, GiantChessMonsterRenderState s) {
        Level level = entity.level();
        boolean moving = s.phase == BossPhase.EMERGING || s.phase == BossPhase.DYING || s.phase == BossPhase.SINKING;
        boolean impact = (s.phase == BossPhase.SLAM_LEFT || s.phase == BossPhase.SLAM_RIGHT)
                && s.phaseTime >= 25.0F && s.phaseTime < 27.0F;
        if (!moving && !impact && entity.getRandom().nextFloat() > 0.15F) {
            return;
        }
        BlockState ground = level.getBlockState(BlockPos.containing(entity.getX(), entity.getY() - 0.5, entity.getZ()));
        if (ground.isAir()) {
            return;
        }
        BlockParticleOption particle = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        int count = moving ? 10 : impact ? 30 : 2;
        for (int i = 0; i < count; i++) {
            double a = entity.getRandom().nextDouble() * Math.PI * 2.0;
            double r = impact ? 4.0 + entity.getRandom().nextDouble() * 14.0 : 2.0 + entity.getRandom().nextDouble() * 2.5;
            double x = entity.getX() + Math.cos(a) * r;
            double z = entity.getZ() + Math.sin(a) * r;
            if (impact) {
                // in front of the body, where the fists land
                double yaw = Math.toRadians(entity.yBodyRot);
                double fwd = 14.0 + entity.getRandom().nextDouble() * 10.0;
                x = entity.getX() - Math.sin(yaw) * fwd + Math.cos(a) * 3.0;
                z = entity.getZ() + Math.cos(yaw) * fwd + Math.sin(a) * 3.0;
            }
            level.addParticle(particle, x, entity.getY() + 0.1, z, Math.cos(a) * 0.15, 0.25 + entity.getRandom().nextDouble() * 0.3,
                    Math.sin(a) * 0.15);
        }
        if (moving && entity.getRandom().nextFloat() < 0.5F) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, entity.getX(), entity.getY() + 0.5, entity.getZ(), 0.0, 0.05, 0.0);
        }
    }

    @Override
    protected void scale(GiantChessMonsterRenderState state, PoseStack poseStack) {
        // the pose stack is flipped here (+y = down): sink so the hips are at the entity position, then scale up
        float scale = GiantChessMonsterEntity.SCALE;
        float sink = HIP_HEIGHT_PX / 16.0F * scale + (1.0F - state.emerge) * SUNK_DEPTH;
        poseStack.translate(0.0F, sink, 0.0F);
        poseStack.scale(scale, scale, scale);
    }

    @Override
    protected AABB getBoundingBoxForCulling(GiantChessMonsterEntity entity) {
        return new AABB(entity.getX() - CULL_RADIUS, entity.getY() - CULL_DOWN, entity.getZ() - CULL_RADIUS,
                entity.getX() + CULL_RADIUS, entity.getY() + CULL_UP, entity.getZ() + CULL_RADIUS);
    }

    @Override
    protected float getShadowRadius(GiantChessMonsterRenderState state) {
        return super.getShadowRadius(state) * state.emerge;
    }

    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    private static final class Tracker {
        BossPhase phase;
        BossPhase previous;
        int phaseStartTick;
        int previousTimeAtSwitch;
        int lastDustTick = -1;

        Tracker(BossPhase phase, int tick) {
            this.phase = phase;
            this.previous = phase;
            this.phaseStartTick = tick;
        }
    }
}
