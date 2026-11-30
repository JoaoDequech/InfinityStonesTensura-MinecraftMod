package com.infinitystones.tensura.fx.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Expanding ring that fades out — used for impact shockwaves.
 * Starts small and grows rapidly while losing opacity. No gravity, no physics.
 */
public final class ShockwaveRingParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    ShockwaveRingParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.lifetime = 12 + random.nextInt(6);
        this.gravity = 0F;
        this.hasPhysics = false;
        this.quadSize = 0.3F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        this.age++;
        if (this.age >= this.lifetime) {
            this.remove();
            return;
        }
        float progress = (float) this.age / this.lifetime;
        // Expand from 0.3 to ~4.0 blocks over lifetime
        this.quadSize = 0.3F + progress * 3.7F;
        // Fast fade out
        this.alpha = 1F - progress;
        this.setSpriteFromAge(this.sprites);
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
            return new ShockwaveRingParticle(level, x, y, z, sprites);
        }
    }
}