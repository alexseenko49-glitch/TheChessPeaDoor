package com.thechesspeadoor.client.render.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Slow dark-violet motes drifting upward with a lazy wander, glowing faintly and fading out
 * (the Chess Monster's aura, emerging, vanishing at dawn).
 */
public class VoidMoteParticle extends SingleQuadParticle {
    private static final int FULL_BRIGHT = 0xF000F0;
    private final SpriteSet sprites;
    private final float wanderPhase;
    private final float baseSize;

    protected VoidMoteParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                               SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = xd * 0.3 + (this.random.nextFloat() - 0.5F) * 0.01F;
        this.yd = yd * 0.3 + 0.006F + this.random.nextFloat() * 0.012F;
        this.zd = zd * 0.3 + (this.random.nextFloat() - 0.5F) * 0.01F;
        this.gravity = 0.0F;
        this.friction = 0.97F;
        this.hasPhysics = false;
        this.lifetime = 40 + this.random.nextInt(50);
        this.baseSize = 0.07F + this.random.nextFloat() * 0.09F;
        this.quadSize = this.baseSize;
        this.wanderPhase = this.random.nextFloat() * Mth.TWO_PI;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        float tint = 0.8F + this.random.nextFloat() * 0.2F;
        this.setColor(tint, tint * 0.9F, 1.0F);
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        super.tick();
        if (this.removed) {
            return;
        }
        float t = this.age * 0.08F + this.wanderPhase;
        this.xd += Mth.sin(t) * 0.0012F;
        this.zd += Mth.cos(t * 0.8F) * 0.0012F;
        this.yd += 0.0004F;
        this.roll += 0.02F;
        float life = (float) this.age / this.lifetime;
        // fade in quickly, linger, fade out
        this.setAlpha(Mth.clamp(life * 6.0F, 0.0F, 1.0F) * Mth.clamp((1.0F - life) * 2.2F, 0.0F, 1.0F) * 0.85F);
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float life = (this.age + partialTick) / this.lifetime;
        return this.baseSize * (1.0F - life * 0.45F);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return FULL_BRIGHT;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            return new VoidMoteParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
