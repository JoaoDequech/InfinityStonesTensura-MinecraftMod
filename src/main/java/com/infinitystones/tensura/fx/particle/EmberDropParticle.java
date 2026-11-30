package com.infinitystones.tensura.fx.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Incandescent ember that falls with gravity and leaves a fading trail.
 * Velocity encodes the initial ejection direction; gravity pulls it down.
 */
public final class EmberDropParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    EmberDropParticle(ClientLevel level, double x, double y, double z,
                      double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz);
        this.sprites = sprites;
        this.lifetime = 22 + random.nextInt(12);
        this.gravity = 0.06F;
        this.friction = 0.94F;
        this.quadSize = 0.14F;
        this.hasPhysics = true;
        this.rCol = 1F;
        this.gCol = 0.6F + random.nextFloat() * 0.3F;
        this.bCol = 0.1F + random.nextFloat() * 0.15F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
        float progress = (float) this.age / this.lifetime;
        this.alpha = 1F - progress;
        // Cool down: shift from bright orange to dark red
        this.gCol *= 0.97F;
        this.bCol *= 0.95F;
        this.quadSize = 0.14F * (1F - progress * 0.4F);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new EmberDropParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}