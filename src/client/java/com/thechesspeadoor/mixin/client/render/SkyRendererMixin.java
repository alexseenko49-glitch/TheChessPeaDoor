package com.thechesspeadoor.mixin.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.client.render.sky.TrianSky;
import com.thechesspeadoor.client.render.sky.TrianSkyRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v6 Trian (§41): green sky/haze/stars, sun and moon hidden, the triangle drawn after the stars. Chess Realm only. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void thechesspeadoor$trianSky(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        TrianSky.applySky(level, partialTick, state);
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void thechesspeadoor$trianEmblem(PoseStack poseStack, float sunAngle, float moonAngle, float starAngle,
                                             MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci) {
        TrianSkyRenderer.render(poseStack);
    }

    @ModifyArg(method = "renderStars", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/DynamicUniforms;writeTransform(Lorg/joml/Matrix4fc;Lorg/joml/Vector4fc;Lorg/joml/Vector3fc;Lorg/joml/Matrix4fc;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"),
            index = 1)
    private Vector4fc thechesspeadoor$greenStars(Vector4fc color) {
        return TrianSky.tintStars(new Vector4f(color));
    }
}
