package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.MonsterArmModel;
import com.thechesspeadoor.client.render.state.MonsterArmRenderState;
import com.thechesspeadoor.entity.MonsterArmEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Chess Monster arm pushed into the player's base: the hand sits at the entity position, the long
 * arm trails back {@code getReach()} blocks against the entity's yaw. Bruises and cracks accumulate
 * per beating ({@code getHits()}, separate textures), the claw clenches while grabbing.
 */
public class MonsterArmRenderer extends MobRenderer<MonsterArmEntity, MonsterArmRenderState, MonsterArmModel> {
    private static final Identifier[] TEXTURES = {
            TheChessPeaDoor.id("textures/entity/chess_monster/monster_arm.png"),
            TheChessPeaDoor.id("textures/entity/chess_monster/monster_arm_hits_1.png"),
            TheChessPeaDoor.id("textures/entity/chess_monster/monster_arm_hits_2.png"),
            TheChessPeaDoor.id("textures/entity/chess_monster/monster_arm_hits_3.png"),
    };
    private static final int MIN_BLOCK_LIGHT = 7;

    private final Map<MonsterArmEntity, float[]> grabEase = new WeakHashMap<>();

    public MonsterArmRenderer(EntityRendererProvider.Context context) {
        super(context, new MonsterArmModel(context.bakeLayer(ModModelLayers.MONSTER_ARM)), 0.25F);
    }

    @Override
    public MonsterArmRenderState createRenderState() {
        return new MonsterArmRenderState();
    }

    @Override
    public Identifier getTextureLocation(MonsterArmRenderState state) {
        return TEXTURES[Mth.clamp(state.hits, 0, 3)];
    }

    @Override
    public void extractRenderState(MonsterArmEntity entity, MonsterArmRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.left = entity.isLeft();
        state.reach = entity.getReach();
        state.hits = entity.getHits();
        state.armYaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        state.armPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        state.seed = (entity.getId() * 7919) % 1000;
        // ease the claw open/closed instead of snapping (about 4 ticks)
        float[] ease = this.grabEase.computeIfAbsent(entity, e -> new float[] {0.0F, state.ageInTicks});
        float dt = Mth.clamp(state.ageInTicks - ease[1], 0.0F, 5.0F);
        ease[1] = state.ageInTicks;
        ease[0] += ((entity.isGrabbing() ? 1.0F : 0.0F) - ease[0]) * Math.min(1.0F, dt * 0.3F);
        state.grab = ease[0];
        int light = state.lightCoords;
        state.lightCoords = LightTexture.pack(Math.max(LightTexture.block(light), MIN_BLOCK_LIGHT), LightTexture.sky(light));
    }

    @Override
    protected void setupRotations(MonsterArmRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        // aim along the entity's own yaw (a Mob's body yaw lags behind and would swing the arm)
        super.setupRotations(state, poseStack, state.armYaw, scale);
    }

    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    @Override
    protected AABB getBoundingBoxForCulling(MonsterArmEntity entity) {
        // the visible arm extends far behind the tiny hand hitbox
        float reach = entity.getReach();
        Vec3 back = Vec3.directionFromRotation(entity.getXRot(), entity.getYRot()).scale(-reach);
        return entity.getBoundingBox().expandTowards(back).inflate(0.3);
    }
}
