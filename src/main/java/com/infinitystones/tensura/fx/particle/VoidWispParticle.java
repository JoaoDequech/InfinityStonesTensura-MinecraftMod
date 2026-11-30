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
 * Amber void wisp particle for the Hollow Warden boss.
 * Drifts slowly downward with gentle horizontal wander and pulsing alpha fade.
 * Color: warm amber (#c4956a). No vanilla particles used per TASTE-GUIDE §1.
 */
public final class VoidWispParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float driftX;
    private final float driftZ;
    private final float pulseSpeed;

    VoidWispParticle(ClientLevel level, double x, double y, double z,
                     double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx * 0.2, dy, dz * 0.2);
        this.sprites = sprites;
        this.lifetime = 20 + random.nextInt(11); // 20-30 ticks
        this.gravity = 0.006F; // Slight downward drift
        this.friction = 0.94F;
        this.quadSize = 0.18F;
        this.hasPhysics = false;
        this.driftX = (random.nextFloat() - 0.5F) * 0.015F;
        this.driftZ = (random.nextFloat() - 0.5F) * 0.015F;
        this.pulseSpeed = 0.12F + random.nextFloat() * 0.08F;
        // Warm amber tint (#c4956a → r=0.769, g=0.584, b=0.416)
        this.rCol = 0.72F + random.nextFloat() * 0.1F;
        this.gCol = 0.55F + random.nextFloat() * 0.08F;
        this.bCol = 0.38F + random.nextFloat() * 0.08F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
        this.xd += this.driftX;
        this.zd += this.driftZ;
        float progress = (float) this.age / this.lifetime;
        // Smooth fade in/out with pulsing modulation
        float baseFade = progress < 0.15F ? progress / 0.15F : (1F - progress) / 0.85F;
        float pulse = 0.6F + 0.4F * Mth.sin(this.age * this.pulseSpeed);
        this.alpha = baseFade * pulse;
        this.quadSize = 0.18F * (1F + progress * 0.3F);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0; // Full brightness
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
            return new VoidWispParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}