package com.thechesspeadoor.client.render.sky;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Draws the Trian "sun": the green triangle emblem with its halo, on an arc across the sky that rises in the
 * east at the start of Trian and sets in the west at its end. Same space and pipeline as vanilla's sun
 * (CELESTIAL: additive, no depth write), called at the tail of {@code SkyRenderer.renderSunMoonAndStars}.
 */
public final class TrianSkyRenderer {
    public static final Identifier EMBLEM = TheChessPeaDoor.id("textures/environment/trian.png");
    public static final Identifier HALO = TheChessPeaDoor.id("textures/environment/trian_halo.png");
    /** Half-size of the emblem quad at distance 100 (vanilla sun: 30). */
    private static final float EMBLEM_SIZE = 34.0F;
    private static final float HALO_SIZE = EMBLEM_SIZE * 2.4F;
    /** Arc from just below the eastern horizon to just below the western one (degrees from the zenith). */
    private static final float ARC_START = -97.0F;
    private static final float ARC_END = 97.0F;
    /** Tilt of the arc so it passes beside, not through, the zenith (keeps the emblem's "up" well defined). */
    private static final float ARC_TILT = 22.0F;
    private static final float DEG = (float) (Math.PI / 180.0);

    private static GpuBuffer quad;

    private TrianSkyRenderer() {}

    public static void render(PoseStack poseStack) {
        float alpha = TrianSky.frameBlend * TrianSky.frameRain;
        if (alpha <= 0.002F) {
            return;
        }
        if (quad == null) {
            quad = buildQuad();
        }
        Minecraft mc = Minecraft.getInstance();
        TextureManager textures = mc.getTextureManager();
        AbstractTexture emblem = textures.getTexture(EMBLEM);
        AbstractTexture halo = textures.getTexture(HALO);

        float angle = (ARC_START + (ARC_END - ARC_START) * TrianSky.frameProgress) * DEG;
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(ARC_TILT));
        poseStack.mulPose(Axis.XP.rotation(angle));
        // spin the quad in its plane so the emblem's point faces the zenith wherever it is on the arc
        Vector3f up = new Matrix4f(poseStack.last().pose()).invert().transformDirection(new Vector3f(0.0F, 1.0F, 0.0F));
        poseStack.mulPose(Axis.YP.rotation((float) Math.atan2(-up.x, -up.z)));
        // a slow "breathing" of the halo
        float t = mc.level != null ? (float) (mc.level.getGameTime() % 100000L) : 0.0F;
        float pulse = 0.85F + 0.15F * (float) Math.sin(t * 0.04F);
        draw("Trian halo", halo, poseStack, HALO_SIZE * (0.97F + 0.03F * pulse), alpha * pulse);
        draw("Trian emblem", emblem, poseStack, EMBLEM_SIZE, alpha);
        poseStack.popPose();
    }

    private static void draw(String label, AbstractTexture texture, PoseStack poseStack, float size, float alpha) {
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.mul(poseStack.last().pose());
        mv.translate(0.0F, 100.0F, 0.0F);
        mv.scale(size, 1.0F, size);
        GpuBufferSlice transform = RenderSystem.getDynamicUniforms()
                .writeTransform(mv, new Vector4f(1.0F, 1.0F, 1.0F, Math.min(alpha, 1.0F)), new Vector3f(), new Matrix4f());
        GpuTextureView color = Minecraft.getInstance().getMainRenderTarget().getColorTextureView();
        GpuTextureView depth = Minecraft.getInstance().getMainRenderTarget().getDepthTextureView();
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indexBuffer = indices.getBuffer(6);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> label, color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            pass.setPipeline(RenderPipelines.CELESTIAL);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, quad);
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(0, 0, 6, 1);
        }
        mv.popMatrix();
    }

    /** Unit quad in the XZ plane, v = 0 at z = -1 (the emblem's point). Lives for the whole session. */
    private static GpuBuffer buildQuad() {
        VertexFormat format = DefaultVertexFormat.POSITION_TEX;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(4 * format.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, format);
            builder.addVertex(-1.0F, 0.0F, -1.0F).setUv(0.0F, 0.0F);
            builder.addVertex(1.0F, 0.0F, -1.0F).setUv(1.0F, 0.0F);
            builder.addVertex(1.0F, 0.0F, 1.0F).setUv(1.0F, 1.0F);
            builder.addVertex(-1.0F, 0.0F, 1.0F).setUv(0.0F, 1.0F);
            try (MeshData mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "Trian quad", 32, mesh.vertexBuffer());
            }
        }
    }
}
