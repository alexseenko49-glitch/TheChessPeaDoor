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
 * Chess Infection spores: tiny violet (and, more rarely, ivory) flecks rising lazily from infected blocks,
 * wandering on a slow sine drift, softly glowing (violet ones are full-bright), fading in and out.
 * Sprite = one of the four infection_spore frames picked at random (0,1 violet, 2 ivory fleck, 3 speck).
 */
public class InfectionSporeParticle extends SingleQuadParticle {
    private static final int FULL_BRIGHT = 0xF000F0;
    private final float wanderPhase;
    private final float baseSize;
    private final boolean glowing;
    private final float spin;

    protected InfectionSporeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                     SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        int frame = this.random.nextFloat() < 0.22F ? 2 : this.random.nextInt(4) == 3 ? 3 : this.random.nextInt(2);
        this.setSprite(sprites.get(frame, 3));
        this.glowing = frame != 2;
        this.xd = xd * 0.2 + (this.random.nextFloat() - 0.5F) * 0.008F;
        this.yd = yd * 0.2 + 0.004F + this.random.nextFloat() * 0.01F;
        this.zd = zd * 0.2 + (this.random.nextFloat() - 0.5F) * 0.008F;
        this.gravity = 0.0F;
        this.friction = 0.96F;
        this.hasPhysics = false;
        this.lifetime = 50 + this.random.nextInt(60);
        this.baseSize = 0.035F + this.random.nextFloat() * 0.05F;
        this.quadSize = this.baseSize;
        this.wanderPhase = this.random.nextFloat() * Mth.TWO_PI;
        this.spin = (this.random.nextFloat() - 0.5F) * 0.08F;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        float tint = 0.85F + this.random.nextFloat() * 0.15F;
        this.setColor(tint, tint, tint);
        this.setAlpha(0.0F);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        super.tick();
        if (this.removed) {
            return;
        }
        float t = this.age * 0.07F + this.wanderPhase;
        this.xd += Mth.sin(t) * 0.0009F;
        this.zd += Mth.cos(t * 0.83F) * 0.0009F;
        this.yd += 0.0002F;
        this.roll += this.spin;
        float life = (float) this.age / this.lifetime;
        float flicker = this.glowing ? 0.8F + 0.2F * Mth.sin(this.age * 0.6F + this.wanderPhase) : 1.0F;
        this.setAlpha(Mth.clamp(life * 5.0F, 0.0F, 1.0F) * Mth.clamp((1.0F - life) * 2.5F, 0.0F, 1.0F) * 0.9F * flicker);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float life = (this.age + partialTick) / this.lifetime;
        return this.baseSize * (1.0F - life * 0.35F);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return this.glowing ? FULL_BRIGHT : super.getLightColor(partialTick);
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
            return new InfectionSporeParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
