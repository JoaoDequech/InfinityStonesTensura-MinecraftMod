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
 * Stardust that spirals inward toward its spawn point, simulating a suction vortex.
 * dx/dy/dz encode the initial orbit radius, vertical drift and rotation speed.
 */
public final class StardustSuckParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final double originX;
    private final double originY;
    private final double originZ;
    private float radius;
    private float angle;
    private final float rotSpeed;
    private final float yDrift;

    StardustSuckParticle(ClientLevel level, double x, double y, double z,
                         double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.originX = x;
        this.originY = y;
        this.originZ = z;
        this.radius = (float) Math.max(0.3, Math.abs(dx));
        this.yDrift = (float) dy;
        this.rotSpeed = (float) Math.max(0.04, Math.abs(dz));
        this.angle = random.nextFloat() * Mth.TWO_PI;
        this.lifetime = 25 + random.nextInt(15);
        this.gravity = 0F;
        this.hasPhysics = false;
        this.quadSize = 0.1F;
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
        // Spiral inward: radius shrinks to zero
        this.radius *= 0.94F;
        this.angle += this.rotSpeed * (1F + progress);
        this.x = this.originX + Mth.cos(this.angle) * this.radius;
        this.y = this.originY + this.yDrift * progress;
        this.z = this.originZ + Mth.sin(this.angle) * this.radius;
        // Fade in then out
        this.alpha = progress < 0.15F ? progress / 0.15F : (progress > 0.6F ? (1F - progress) / 0.4F : 1F);
        this.quadSize = 0.1F * (1F - progress * 0.6F);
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
            return new StardustSuckParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}