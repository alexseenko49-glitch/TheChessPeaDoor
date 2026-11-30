package com.thechesspeadoor.client.render.hud;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.ClientHorrorState;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Horror HUD: a heartbeat-pulsing red/black vignette whose strength follows
 * {@link ClientHorrorState#intensity}, film-grain static above 0.5 intensity, and a short
 * white/static jump-scare flash after {@link ClientHorrorState#flashStartTick}.
 */
public final class HorrorOverlay {
    public static final Identifier VIGNETTE = TheChessPeaDoor.id("textures/gui/overlay/vignette.png");
    public static final Identifier STATIC = TheChessPeaDoor.id("textures/gui/overlay/static.png");
    private static final int VIGNETTE_SIZE = 256;
    private static final int STATIC_SIZE = 128;
    /** Jump-scare flash duration in ticks. */
    public static final float FLASH_TICKS = 10.0F;

    private static final RandomSource RANDOM = RandomSource.create();
    private static float heartPhase;

    private HorrorOverlay() {}

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, TheChessPeaDoor.id("horror_vignette"), HorrorOverlay::renderVignette);
        HudElementRegistry.addLast(TheChessPeaDoor.id("horror_flash"), HorrorOverlay::renderFlash);
    }

    /** Advances the smoothed intensity toward the target (frame-rate independent). */
    private static float advanceIntensity(float frameTicks) {
        float target = Mth.clamp(ClientHorrorState.targetIntensity, 0.0F, 1.0F);
        float current = ClientHorrorState.intensity;
        // rises faster than it calms down
        float ratePerTick = target > current ? 0.08F : 0.03F;
        float k = 1.0F - (float) Math.pow(1.0F - ratePerTick, Math.max(0.0F, Math.min(frameTicks, 20.0F)));
        current += (target - current) * k;
        if (Math.abs(target - current) < 0.002F) {
            current = target;
        }
        ClientHorrorState.intensity = current;
        return current;
    }

    /** Lub-dub heartbeat envelope for a phase in 0..1. */
    private static float heartbeat(float phase) {
        float a = (phase - 0.04F) / 0.06F;
        float b = (phase - 0.24F) / 0.07F;
        return Math.min(1.0F, (float) (Math.exp(-a * a) + 0.65 * Math.exp(-b * b)));
    }

    private static void renderVignette(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        float frameTicks = deltaTracker.getRealtimeDeltaTicks();
        float intensity = advanceIntensity(frameTicks);
        if (intensity < 0.01F) {
            return;
        }
        // heartbeat: ~55 bpm when uneasy, ~150 bpm in full panic
        float bpm = 55.0F + 95.0F * intensity;
        heartPhase = (heartPhase + frameTicks * bpm / 1200.0F) % 1.0F;
        float pulse = heartbeat(heartPhase);

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float alpha = Mth.clamp(intensity * (0.6F + 0.4F * pulse), 0.0F, 1.0F);
        graphics.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0.0F, 0.0F, width, height,
                VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, ARGB.white(alpha));

        if (intensity > 0.5F) {
            float s = (intensity - 0.5F) / 0.5F;
            float grain = (0.05F + 0.13F * s) * (0.75F + 0.25F * RANDOM.nextFloat()) + 0.06F * pulse * s;
            drawStatic(graphics, width, height, grain);
        }
    }

    private static void renderFlash(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || ClientHorrorState.flashStartTick < 0L) {
            return;
        }
        float since = (minecraft.level.getGameTime() - ClientHorrorState.flashStartTick)
                + deltaTracker.getGameTimeDeltaPartialTick(false);
        if (since < 0.0F || since >= FLASH_TICKS) {
            return;
        }
        float k = 1.0F - since / FLASH_TICKS;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // a blinding white frame, then a stuttering decay into static
        float white = since < 1.5F ? 0.95F : k * k * (RANDOM.nextFloat() < 0.25F ? 0.35F : 0.8F);
        graphics.fill(0, 0, width, height, ARGB.white(white));
        drawStatic(graphics, width, height, 0.25F + 0.6F * k);
        graphics.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0.0F, 0.0F, width, height,
                VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, ARGB.white(k));
    }

    /** Tiles the noise texture over the screen from a random origin (new grain every frame). */
    private static void drawStatic(GuiGraphics graphics, int width, int height, float alpha) {
        int color = ARGB.white(Mth.clamp(alpha, 0.0F, 1.0F));
        int ox = -RANDOM.nextInt(STATIC_SIZE);
        int oy = -RANDOM.nextInt(STATIC_SIZE);
        for (int x = ox; x < width; x += STATIC_SIZE) {
            for (int y = oy; y < height; y += STATIC_SIZE) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, STATIC, x, y, 0.0F, 0.0F, STATIC_SIZE, STATIC_SIZE,
                        STATIC_SIZE, STATIC_SIZE, STATIC_SIZE, STATIC_SIZE, color);
            }
        }
    }
}
