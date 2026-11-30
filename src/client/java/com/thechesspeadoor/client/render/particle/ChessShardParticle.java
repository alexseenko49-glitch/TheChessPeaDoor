package com.thechesspeadoor.client.render.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Small tumbling shards of black lacquer and ivory: pieces being hit, breaking or summoned.
 * Bursts outward from the given velocity, falls with gravity and stops spinning on the ground.
 */
public class ChessShardParticle extends SingleQuadParticle {
    private final float spin;

    protected ChessShardParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                 TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        this.xd = xd + (this.random.nextFloat() - 0.5F) * 0.16F;
        this.yd = yd + 0.06F + this.random.nextFloat() * 0.14F;
        this.zd = zd + (this.random.nextFloat() - 0.5F) * 0.16F;
        this.gravity = 1.1F;
        this.friction = 0.95F;
        this.lifetime = 14 + this.random.nextInt(14);
        this.quadSize = 0.05F + this.random.nextFloat() * 0.07F;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spin = (this.random.nextFloat() - 0.5F) * 0.9F;
        this.setSize(0.08F, 0.08F);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        super.tick();
        if (!this.onGround) {
            this.roll += this.spin;
        }
    }

    @Override
    public float getQuadSize(float partialTick) {
        // shrink away during the last quarter of its life
        float life = (this.age + partialTick) / this.lifetime;
        return this.quadSize * (life < 0.75F ? 1.0F : Math.max(0.0F, 1.0F - (life - 0.75F) * 4.0F));
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.OPAQUE;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            return new ChessShardParticle(level, x, y, z, xd, yd, zd, this.sprites.get(random));
        }
    }
}
