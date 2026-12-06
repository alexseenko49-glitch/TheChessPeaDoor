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
 * Chess Cannon light: a full-bright white-gold glow star that keeps a little of the given velocity, pops in
 * large and shrinks / cools from white to gold as it ages (frames cannon_light_0..3 by age). Used for the
 * shot's trail, the muzzle flash and the impact burst (pass velocity for bursts, zero for trails).
 */
public class CannonLightParticle extends SingleQuadParticle {
    private static final int FULL_BRIGHT = 0xF000F0;
    private final SpriteSet sprites;
    private final float baseSize;

    protected CannonLightParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                  SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = xd + (this.random.nextFloat() - 0.5F) * 0.01F;
        this.yd = yd + (this.random.nextFloat() - 0.5F) * 0.01F;
        this.zd = zd + (this.random.nextFloat() - 0.5F) * 0.01F;
        this.gravity = 0.0F;
        this.friction = 0.86F;
        this.hasPhysics = false;
        this.lifetime = 8 + this.random.nextInt(8);
        this.baseSize = 0.12F + this.random.nextFloat() * 0.12F;
        this.quadSize = this.baseSize;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.setColor(1.0F, 1.0F, 1.0F);
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        super.tick();
        if (this.removed) {
            return;
        }
        float life = (float) this.age / this.lifetime;
        // white-hot, cooling toward warm gold
        this.setColor(1.0F, 1.0F - 0.12F * life, 1.0F - 0.45F * life);
        this.setAlpha(Mth.clamp((1.0F - life) * 1.6F, 0.0F, 1.0F));
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float life = Mth.clamp((this.age + partialTick) / this.lifetime, 0.0F, 1.0F);
        return this.baseSize * (1.15F - life * 0.75F);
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
            return new CannonLightParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
