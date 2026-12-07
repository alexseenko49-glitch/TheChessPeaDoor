package com.thechesspeadoor.client.render.sky;

import com.thechesspeadoor.client.RealmSkyState;
import com.thechesspeadoor.world.ChessRealm;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector4f;

/**
 * v6 Trian look (ARCHITECTURE.md §41): the green sky, fog and stars of the Chess Realm's third time of day.
 * Reads {@link RealmSkyState} (filled by the Code side), only ever in {@link ChessRealm#REALM}; everything is
 * blended by {@code trianBlend}, so at 0 the realm (and every other dimension) looks exactly as before.
 * Called from {@code mixin.client.render.SkyRendererMixin} / {@code AtmosphericFogEnvironmentMixin}.
 * Colours are mirrored in {@code tools/textures/preview_v6.py}.
 */
public final class TrianSky {
    /** Deep emerald: the sky disc (zenith). */
    public static final int SKY = 0x15573A;
    /** Pale mint: fog / horizon / clear colour. */
    public static final int FOG = 0x86D3A6;
    /** Green haze replacing the orange dawn fan at the horizon. */
    public static final int HAZE = 0x5FE89A;
    /** Alpha of that haze at full Trian. */
    private static final float HAZE_ALPHA = 0.38F;

    // captured per frame in extractRenderState, read by the sky pass of the same frame (render thread)
    static float frameBlend;
    static float frameProgress;
    static float frameRain = 1.0F;

    private TrianSky() {}

    /** 0..1 strength of the Trian look in this level (0 outside the Chess Realm). */
    public static float blend(ClientLevel level) {
        if (level == null || level.dimension() != ChessRealm.REALM) {
            return 0.0F;
        }
        return Mth.clamp(RealmSkyState.trianBlend, 0.0F, 1.0F);
    }

    /** Rewrites the extracted sky state (tail of {@code SkyRenderer.extractRenderState}). */
    public static void applySky(ClientLevel level, float partialTick, SkyRenderState s) {
        float b = blend(level);
        frameBlend = b;
        if (b <= 0.0F) {
            return;
        }
        frameProgress = Mth.clamp(RealmSkyState.trianProgress, 0.0F, 1.0F);
        frameRain = s.rainBrightness;
        s.skyColor = ARGB.srgbLerp(b, ARGB.opaque(s.skyColor), ARGB.opaque(SKY));
        // the dawn fan turns into a faint green haze
        int orig = s.sunriseAndSunsetColor;
        float a = Mth.lerp(b, ARGB.alphaFloat(orig), HAZE_ALPHA);
        s.sunriseAndSunsetColor = ARGB.color(a, ARGB.srgbLerp(b, orig, HAZE));
        // sun and moon fade out completely by blend 0.5 (the triangle takes their place)
        s.rainBrightness = frameRain * (1.0F - smoothstep(0.25F, 0.5F, b));
        // faint green shimmering stars
        float t = level.getGameTime() + partialTick;
        float shimmer = 0.26F + 0.06F * Mth.sin(t * 0.05F) + 0.04F * Mth.sin(t * 0.137F + 1.3F);
        s.starBrightness = Mth.lerp(b, s.starBrightness, shimmer * frameRain);
    }

    /** Tints the star colour modulator green (stars pipeline, additive). */
    public static Vector4f tintStars(Vector4f color) {
        float b = frameBlend;
        if (b <= 0.0F) {
            return color;
        }
        return new Vector4f(color.x() * Mth.lerp(b, 1.0F, 0.45F), color.y(), color.z() * Mth.lerp(b, 1.0F, 0.62F), color.w());
    }

    /** Tints the atmospheric fog / horizon colour (return of {@code AtmosphericFogEnvironment.getBaseColor}). */
    public static int tintFog(ClientLevel level, int color) {
        float b = blend(level);
        if (b <= 0.0F) {
            return color;
        }
        return ARGB.srgbLerp(b, ARGB.opaque(color), ARGB.opaque(FOG));
    }

    static float smoothstep(float e0, float e1, float x) {
        float t = Mth.clamp((x - e0) / (e1 - e0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
