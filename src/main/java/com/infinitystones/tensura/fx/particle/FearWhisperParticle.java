package com.infinitystones.tensura.fx.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * Dark ghostly particle for the Fear Dimension. Drifts slowly upward with
 * gentle horizontal wander, pulsing alpha to simulate a whisper-like flicker.
 */
public final class FearWhisperParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float driftX;
    private final float driftZ;
    private final float pulseSpeed;

    FearWhisperParticle(ClientLevel level, double x, double y, double z,
                        double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx * 0.3, dy, dz * 0.3);
        this.sprites = sprites;
        this.lifetime = 35 + random.nextInt(20);
        this.gravity = -0.008F; // Slow upward drift
        this.friction = 0.96F;
        this.quadSize = 0.16F;
        this.hasPhysics = false;
        this.driftX = (random.nextFloat() - 0.5F) * 0.02F;
        this.driftZ = (random.nextFloat() - 0.5F) * 0.02F;
        this.pulseSpeed = 0.15F + random.nextFloat() * 0.1F;
        // Dark purple-grey tint
        this.rCol = 0.15F + random.nextFloat() * 0.1F;
        this.gCol = 0.05F + random.nextFloat() * 0.05F;
        this.bCol = 0.2F + random.nextFloat() * 0.15F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
        // Gentle horizontal wander
        this.xd += this.driftX;
        this.zd += this.driftZ;
        float progress = (float) this.age / this.lifetime;
        // Pulsing alpha: base fade modulated by sine wave
        float baseFade = progress < 0.2F ? progress / 0.2F : (1F - progress) / 0.8F;
        float pulse = 0.5F + 0.5F * Mth.sin(this.age * this.pulseSpeed);
        this.alpha = baseFade * (0.4F + 0.6F * pulse);
        this.quadSize = 0.16F * (1F + progress * 0.5F);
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
            return new FearWhisperParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}