package com.infinitystones.tensura.fx;

import com.infinitystones.tensura.registry.ModMisc;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Static factory methods for spawning custom Infinity Stones particles.
 * All methods are client-side safe — they no-op when level is not a ClientLevel.
 */
public final class InfinityParticles {

    private static final int MAX_PER_CALL = 64;

    public static void spawnSparkColored(ClientLevel level, Vec3 pos, GemFamily family, int count) {
        if (level == null) return;
        int n = Math.min(count, MAX_PER_CALL);
        int color = family.lerpColor(level.random.nextFloat());
        float r = family.red(color);
        float g = family.green(color);
        float b = family.blue(color);
        for (int i = 0; i < n; i++) {
            double dx = (level.random.nextDouble() - 0.5) * 0.4;
            double dy = level.random.nextDouble() * 0.3;
            double dz = (level.random.nextDouble() - 0.5) * 0.4;
            level.addParticle(ModMisc.SPARK_COLORED.get(), pos.x, pos.y, pos.z, dx, dy, dz);
        }
    }

    public static void spawnPlasmaOrbit(ClientLevel level, Vec3 center, GemFamily family, int count) {
        if (level == null) return;
        int n = Math.min(count, MAX_PER_CALL);
        int color = family.primaryColor();
        float r = family.red(color);
        float g = family.green(color);
        float b = family.blue(color);
        for (int i = 0; i < n; i++) {
            double radius = 0.5 + level.random.nextDouble() * 1.5;
            double speed = 0.05 + level.random.nextDouble() * 0.1;
            double yOff = (level.random.nextDouble() - 0.5) * 0.5;
            level.addParticle(ModMisc.PLASMA_ORBIT.get(), center.x, center.y, center.z, radius, speed, yOff);
        }
    }

    public static void spawnStardustSuck(ClientLevel level, Vec3 center, GemFamily family, int count) {
        if (level == null) return;
        int n = Math.min(count, MAX_PER_CALL);
        int color = family.secondaryColor();
        float r = family.red(color);
        float g = family.green(color);
        float b = family.blue(color);
        for (int i = 0; i < n; i++) {
            double radius = 1.0 + level.random.nextDouble() * 2.0;
            double yDrift = (level.random.nextDouble() - 0.5) * 0.3;
            double rotSpeed = 0.06 + level.random.nextDouble() * 0.08;
            level.addParticle(ModMisc.STARDUST_SUCK.get(), center.x, center.y, center.z, radius, yDrift, rotSpeed);
        }
    }

    public static void spawnEmberDrop(ClientLevel level, Vec3 pos, int count) {
        if (level == null) return;
        int n = Math.min(count, MAX_PER_CALL);
        for (int i = 0; i < n; i++) {
            double dx = (level.random.nextDouble() - 0.5) * 0.3;
            double dy = level.random.nextDouble() * 0.2;
            double dz = (level.random.nextDouble() - 0.5) * 0.3;
            level.addParticle(ModMisc.EMBER_DROP.get(), pos.x, pos.y, pos.z, dx, dy, dz);
        }
    }

    public static void spawnShockwaveRing(ClientLevel level, Vec3 pos, int count) {
        if (level == null) return;
        int n = Math.min(count, 8);
        for (int i = 0; i < n; i++) {
            level.addParticle(ModMisc.SHOCKWAVE_RING.get(), pos.x, pos.y, pos.z, 0, 0, 0);
        }
    }

    public static void spawnFearWhisper(ClientLevel level, Vec3 pos, int count) {
        if (level == null) return;
        int n = Math.min(count, MAX_PER_CALL);
        for (int i = 0; i < n; i++) {
            double dx = (level.random.nextDouble() - 0.5) * 0.2;
            double dy = level.random.nextDouble() * 0.1;
            double dz = (level.random.nextDouble() - 0.5) * 0.2;
            level.addParticle(ModMisc.FEAR_WHISPER.get(), pos.x, pos.y, pos.z, dx, dy, dz);
        }
    }

    private InfinityParticles() {}
}