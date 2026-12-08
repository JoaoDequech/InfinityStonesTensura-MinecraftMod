package com.infinitystones.tensura.entity.boss.client;

import net.minecraft.util.Mth;

/**
 * Client-only secondary motion for a hanging chain of model parts (Titan's chains, any dangling piece).
 * Each link is a damped pendulum: gravity pulls it back to its rest hang, a spring ties it to the link above (so the
 * chain whips with a delay instead of swinging as one rigid bar; the first link hangs almost free from the wrist, so
 * it keeps hanging when the arm lifts), and the body's real acceleration drives it
 * (start walking = the chain lags behind, stop = it swings forward, turn = it flies outwards). Angles are deviations
 * from the rest pose, in world terms; {@link #pitch(int, float)} / {@link #roll(int, float)} give what to add to each link's local
 * rotation. Runs per rendered frame with fixed sub-steps, so it looks the same at any frame rate.
 */
final class ChainSim {
    private static final float G = 0.045F, C = 0.16F, C0 = 0.03F, D = 0.13F, DRIVE = 0.7F, LIMIT = 1.25F, STEP = 0.25F;
    private final float[] a, va, r, vr;
    private float tPrev = -1, vF, vL, yawPrev;
    private double xPrev, zPrev;

    ChainSim(int links) { a = new float[links]; va = new float[links]; r = new float[links]; vr = new float[links]; }

    /**
     * @param t        render age in ticks (tickCount + partial)
     * @param parentP  pitch deviation of the part the chain hangs from (world, radians; + tips its bottom backwards)
     * @param parentR  roll deviation of that part
     * @param x        entity x at this frame; {@code z} likewise
     * @param yawDeg   body yaw at this frame
     */
    void step(float t, float parentP, float parentR, double x, double z, float yawDeg) {
        float dt = t - tPrev;
        float yaw = yawDeg * Mth.DEG_TO_RAD;
        if (tPrev < 0 || dt <= 0 || dt > 5) {           // first frame, rewind or a long hitch: just settle
            tPrev = t; xPrev = x; zPrev = z; yawPrev = yaw;
            return;
        }
        double vx = (x - xPrev) / dt, vz = (z - zPrev) / dt;
        float fwd = (float) (-vx * Mth.sin(yaw) + vz * Mth.cos(yaw));
        float left = (float) (vx * Mth.cos(yaw) + vz * Mth.sin(yaw));
        float aF = Mth.clamp((fwd - vF) / dt, -0.4F, 0.4F), aL = Mth.clamp((left - vL) / dt, -0.4F, 0.4F);
        float spin = Mth.clamp(Mth.wrapDegrees((yaw - yawPrev) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD / dt, -0.5F, 0.5F);
        tPrev = t; xPrev = x; zPrev = z; yawPrev = yaw; vF = fwd; vL = left;

        int n = Math.max(1, Mth.ceil(dt / STEP));
        float h = dt / n;
        for (int s = 0; s < n; s++) {
            for (int k = 0; k < a.length; k++) {
                float up = k == 0 ? parentP : a[k - 1];
                // +pitch swings the bottom backwards: speeding up forwards pushes it back
                float acc = -G * a[k] + (k == 0 ? C0 : C) * (up - a[k]) - D * va[k] + DRIVE * aF;
                va[k] += acc * h; a[k] = Mth.clamp(a[k] + va[k] * h, -LIMIT, LIMIT);
                float upR = k == 0 ? parentR : r[k - 1];
                // +roll swings the bottom towards -X (the model's right): moving left, or turning, throws it out
                float accR = -G * r[k] + (k == 0 ? C0 : C) * (upR - r[k]) - D * vr[k] + DRIVE * aL + 0.35F * spin;
                vr[k] += accR * h; r[k] = Mth.clamp(r[k] + vr[k] * h, -LIMIT, LIMIT);
            }
        }
    }

    /** Same, reading the interpolated position and body yaw of {@code e} at this frame. */
    void step(net.minecraft.world.entity.LivingEntity e, float t, float parentP, float parentR) {
        float pt = t - (int) t;
        step(t, parentP, parentR, Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.zo, e.getZ()), Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot));
    }

    /** Local pitch to add to link k (its world deviation minus the one of what it hangs from). */
    float pitch(int k, float parentP) { return a[k] - (k == 0 ? parentP : a[k - 1]); }

    float roll(int k, float parentR) { return r[k] - (k == 0 ? parentR : r[k - 1]); }
}
