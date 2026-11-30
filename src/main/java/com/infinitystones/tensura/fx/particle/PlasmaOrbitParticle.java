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
 * Emissive particle that orbits around its spawn point. No gravity.
 * dx/dy/dz encode the orbit radius, speed multiplier and vertical offset.
 */
public final class PlasmaOrbitParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final double originX;
    private final double originY;
    private final double originZ;
    private final float radius;
    private final float speed;
    private final float verticalOffset;
    private float angle;

    PlasmaOrbitParticle(ClientLevel level, double x, double y, double z,
                        double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.originX = x;
        this.originY = y;
        this.originZ = z;
        this.radius = (float) Math.max(0.2, Math.abs(dx));
        this.speed = (float) Math.max(0.02, Math.abs(dy));
        this.verticalOffset = (float) dz;
        this.angle = random.nextFloat() * Mth.TWO_PI;
        this.lifetime = 30 + random.nextInt(20);
        this.gravity = 0F;
        this.hasPhysics = false;
        this.quadSize = 0.18F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        this.age++;
        if (this.age >= this.lifetime) {
            this.remove();
            return;
        }
        this.angle += this.speed;
        float progress = (float) this.age / this.lifetime;
        float fadeRadius = this.radius * (1F - progress * 0.4F);
        this.x = this.originX + Mth.cos(this.angle) * fadeRadius;
        this.y = this.originY + this.verticalOffset + Mth.sin(progress * Mth.PI) * 0.3F;
        this.z = this.originZ + Mth.sin(this.angle) * fadeRadius;
        this.alpha = progress < 0.1F ? progress / 0.1F : (progress > 0.7F ? (1F - progress) / 0.3F : 1F);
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
            return new PlasmaOrbitParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}