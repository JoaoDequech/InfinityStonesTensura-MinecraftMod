package com.infinitystones.tensura.skill.ability.extra.fx;

import com.infinitystones.tensura.client.render.GlowFx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Additive glow primitives (RenderType.lightning: position + colour, blended with ONE). World coordinates. */
final class Draw {
    private final VertexConsumer vc;
    private final Matrix4f m;
    private final Vec3 cam;
    private float r, g, b;
    private int rgb;
    private final float ak; // alpha scale: 1 for the glow pass, lower for the translucent core pass
    boolean post;           // pass drawn after the glow (dark details that additive light would wash out)

    Draw(VertexConsumer vc, Matrix4f m, Vec3 cam) { this(vc, m, cam, 1F); }
    Draw(VertexConsumer vc, Matrix4f m, Vec3 cam, float ak) { this.vc = vc; this.m = m; this.cam = cam; this.ak = ak; }

    void color(int c) { rgb = c; r = ((c >> 16) & 255) / 255F; g = ((c >> 8) & 255) / 255F; b = (c & 255) / 255F; }

    // ------------------------------------------------------------------ basics

    private void v(Vec3 p, float al, boolean white) {
        float k = white ? 0.55F : 0;
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r + (1 - r) * k, g + (1 - g) * k, b + (1 - b) * k, Mth.clamp(al * ak, 0, 1));
    }

    void quad(Vec3 a, Vec3 b2, Vec3 c, Vec3 d, float al) { quad(a, b2, c, d, al, false); }

    void quad(Vec3 a, Vec3 b2, Vec3 c, Vec3 d, float al, boolean white) {
        v(a, al, white); v(b2, al, white); v(c, al, white); v(d, al, white);
        v(d, al, white); v(c, al, white); v(b2, al, white); v(a, al, white);
    }

    /** Camera-facing strip between two points. */
    void ribbon(Vec3 p0, Vec3 p1, float half, float al, boolean white) {
        Vec3 seg = p1.subtract(p0);
        Vec3 toCam = cam.subtract(p0.add(seg.scale(0.5)));
        Vec3 n = seg.cross(toCam);
        if (n.lengthSqr() < 1e-10) return;
        n = n.normalize().scale(half);
        v(p0.add(n), al, white); v(p1.add(n), al, white); v(p1.subtract(n), al, white); v(p0.subtract(n), al, white);
    }

    /** Glowing line: soft halo + bright core. */
    void line(Vec3 a, Vec3 b2, float width, float al) {
        soft(a, b2, width * 3.2F, al * 0.3F, 0F);
        soft(a, b2, width * 1.3F, al * 0.75F, 0F);
        soft(a, b2, width * 0.45F, al, 0.9F);
    }

    void spark(Vec3 p, float s, float al) {
        Vec3 up = new Vec3(0, s, 0);
        ribbon(p.subtract(up), p.add(up), s * 0.4F, al, true);
        Vec3 toCam = cam.subtract(p).normalize();
        Vec3 side = toCam.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() > 1e-6) { side = side.normalize().scale(s); ribbon(p.subtract(side), p.add(side), s * 0.4F, al, true); }
    }

    // ------------------------------------------------------------------ soft glow (cinematic look: white-hot core, colour falling off to nothing)

    /** One vertex with its own alpha; w = how far toward white (0 = stone colour, 1 = white). */
    private void va(Vec3 p, float al, float w) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r + (1 - r) * w, g + (1 - g) * w, b + (1 - b) * w, Mth.clamp(al * ak, 0, 1));
    }

    /** Camera-facing strip whose alpha peaks on its centre line and fades to zero at both edges. */
    void soft(Vec3 p0, Vec3 p1, float half, float al, float white) {
        Vec3 seg = p1.subtract(p0);
        Vec3 n = seg.cross(cam.subtract(p0.add(seg.scale(0.5))));
        if (n.lengthSqr() < 1e-10) return;
        n = n.normalize().scale(half);
        va(p0.add(n), 0, white); va(p1.add(n), 0, white); va(p1, al, white); va(p0, al, white);
        va(p0, al, white); va(p1, al, white); va(p1.subtract(n), 0, white); va(p0.subtract(n), 0, white);
    }

    /** Camera-facing disc: bright centre, fading rim. */
    void dot(Vec3 c, float radius, float al, float white) {
        Vec3 toCam = cam.subtract(c);
        if (toCam.lengthSqr() < 1e-8) return;
        al *= (float) Mth.clamp((toCam.length() - radius * 0.5) / (radius * 1.5 + 0.3), 0, 1);   // no screen-filling blobs up close
        if (al <= 0.005F) return;
        Vec3 u = perp(toCam.normalize()), w = toCam.normalize().cross(u).normalize();
        int n = 14;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            Vec3 e0 = c.add(u.scale(Math.cos(a0) * radius)).add(w.scale(Math.sin(a0) * radius));
            Vec3 e1 = c.add(u.scale(Math.cos(a1) * radius)).add(w.scale(Math.sin(a1) * radius));
            va(c, al, white); va(c, al, white); va(e0, 0, white); va(e1, 0, white);
            va(e1, 0, white); va(e0, 0, white); va(c, al, white); va(c, al, white);
        }
    }

    /** Lens glint: bloom, white centre and a thin four-point star. */
    void glint(Vec3 c, float size, float al) {
        dot(c, size * 1.6F, al * 0.55F, 0F);
        dot(c, size * 0.45F, al, 1F);
        Vec3 toCam = cam.subtract(c);
        if (toCam.lengthSqr() < 1e-8) return;
        Vec3 u = perp(toCam.normalize()), w = toCam.normalize().cross(u).normalize();
        float arm = size * 3.2F;
        soft(c.subtract(u.scale(arm)), c.add(u.scale(arm)), size * 0.07F, al * 0.8F, 1F);
        soft(c.subtract(w.scale(arm)), c.add(w.scale(arm)), size * 0.07F, al * 0.8F, 1F);
    }

    // ------------------------------------------------------------------ shapes

    /** Energy beam: wide bloom, coloured body, white-hot core, pulses running a->b, a twin helix and glints at both ends. */
    void beam(Vec3 a, Vec3 b2, float width, float al, float time) {
        Vec3 d = b2.subtract(a);
        double len = d.length();
        if (len < 0.05) return;
        float w = width * BEAM_BODY;
        Vec3 dir = d.scale(1 / len);
        Vec3 side = perp(dir), up = side.cross(dir).normalize();
        int segs = Mth.clamp((int) (len * 2.5), 4, 160);
        float flick = 0.88F + 0.12F * Mth.sin(time * 41F);
        for (int i = 0; i < segs; i++) {
            double t0 = (double) i / segs, t1 = (double) (i + 1) / segs;
            Vec3 p0 = a.add(d.scale(t0)), p1 = a.add(d.scale(t1));
            soft(p0, p1, w * 5F, al * 0.22F * flick, 0F);
            soft(p0, p1, w * 1.8F, al * 0.7F * flick, 0.1F);
            soft(p0, p1, w * 0.55F, al, 1F);
            for (int s = 0; s < 2; s++) {
                double a0 = time * 8 + t0 * len * 2.2 + s * Math.PI, a1 = time * 8 + t1 * len * 2.2 + s * Math.PI;
                double rr = w * 1.7;
                Vec3 h0 = p0.add(side.scale(Math.cos(a0) * rr)).add(up.scale(Math.sin(a0) * rr));
                Vec3 h1 = p1.add(side.scale(Math.cos(a1) * rr)).add(up.scale(Math.sin(a1) * rr));
                soft(h0, h1, w * 0.3F, al * 0.45F, 0.5F);
            }
        }
        int pulses = Mth.clamp((int) (len / 3), 2, 12);
        for (int k = 0; k < pulses; k++) {
            float tc = ((time * 1.7F) + (float) k / pulses) % 1F;
            dot(a.add(d.scale(tc)), w * 3.2F, al * 0.6F, 0.4F);
        }
        glint(a, w * 3.4F, al * 0.9F);
        glint(b2, w * 4.6F, al);
    }

    /** Beams read thicker than their nominal width: Minecraft scenes are bright, a thin line vanishes at range. */
    private static final float BEAM_BODY = 1.9F;

    void chain(Vec3 a, Vec3 b2, float al, float time) {
        Vec3 d = b2.subtract(a);
        double len = d.length();
        if (len < 0.1) return;
        Vec3 dir = d.scale(1 / len), side = perp(dir), up = side.cross(dir).normalize();
        double sag = Math.min(1.2, len * 0.08);
        int links = Mth.clamp((int) (len / 0.42), 2, 120);
        Vec3 prev = a;
        for (int i = 1; i <= links; i++) {
            double t = (double) i / links;
            Vec3 p = a.add(d.scale(t)).add(0, -Math.sin(Math.PI * t) * sag + Math.sin(time * 4 + t * 12) * 0.03, 0);
            // alternate link orientation
            Vec3 axis = (i % 2 == 0 ? side : up).scale(0.09);
            Vec3 mid = prev.add(p).scale(0.5);
            ribbon(prev, p, 0.05F, al * 0.35F, false);
            ribbon(mid.subtract(axis), mid.add(axis), 0.05F, al * 0.9F, true);
            prev = p;
        }
        ribbon(a, b2, 0.12F, al * 0.08F, false);
    }

    /** Horizontal shock ring (normal = +Y): soft heat bloom, coloured band, white leading edge, a faint fill toward the centre. */
    void ring(Vec3 c, float radius, float width, float al, float phase) {
        int n = Mth.clamp((int) (radius * 10), 24, 160);
        float out = width * 1.4F;
        for (int i = 0; i < n; i++) {
            double a0 = phase + Math.PI * 2 * i / n, a1 = phase + Math.PI * 2 * (i + 1) / n;
            double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
            Vec3 m0 = c.add(c0 * radius, 0, s0 * radius), m1 = c.add(c1 * radius, 0, s1 * radius);
            Vec3 o0 = c.add(c0 * (radius + out), 0, s0 * (radius + out)), o1 = c.add(c1 * (radius + out), 0, s1 * (radius + out));
            float rin = Math.max(0, radius - out * 1.6F);
            Vec3 i0 = c.add(c0 * rin, 0, s0 * rin), i1 = c.add(c1 * rin, 0, s1 * rin);
            va(i0, 0, 0); va(m0, al * 0.75F, 0.1F); va(m1, al * 0.75F, 0.1F); va(i1, 0, 0);     // inner falloff
            va(i1, 0, 0); va(m1, al * 0.75F, 0.1F); va(m0, al * 0.75F, 0.1F); va(i0, 0, 0);
            va(m0, al * 0.75F, 0.1F); va(o0, 0, 0); va(o1, 0, 0); va(m1, al * 0.75F, 0.1F);     // outer bloom
            va(m1, al * 0.75F, 0.1F); va(o1, 0, 0); va(o0, 0, 0); va(m0, al * 0.75F, 0.1F);
            soft(m0, m1, Math.max(0.03F, width * 0.22F), al, 1F);                                 // white leading edge
            va(c, al * 0.18F, 0); va(c, al * 0.18F, 0); va(i0, 0, 0); va(i1, 0, 0);                  // faint fill
            va(i1, 0, 0); va(i0, 0, 0); va(c, al * 0.18F, 0); va(c, al * 0.18F, 0);
        }
    }

    /** Ring in the plane with normal n. */
    void ringN(Vec3 c, Vec3 n, float radius, float width, float al, float phase) {
        Vec3 u = perp(n), w = n.cross(u).normalize();
        int segs = Mth.clamp((int) (radius * 10), 20, 140);
        for (int i = 0; i < segs; i++) {
            double a0 = phase + Math.PI * 2 * i / segs, a1 = phase + Math.PI * 2 * (i + 1) / segs;
            Vec3 p0 = c.add(u.scale(Math.cos(a0) * radius)).add(w.scale(Math.sin(a0) * radius));
            Vec3 p1 = c.add(u.scale(Math.cos(a1) * radius)).add(w.scale(Math.sin(a1) * radius));
            soft(p0, p1, width * 2.2F, al * 0.4F, 0F);
            soft(p0, p1, width * 0.9F, al * 0.8F, 0.1F);
            soft(p0, p1, width * 0.3F, al, 1F);
        }
    }

    void dome(Vec3 c, float r, float al, float time) {
        int mer = 14, par = 7;
        for (int k = 0; k < mer; k++) {
            double phi = Math.PI * 2 * k / mer + time * 0.15;
            Vec3 prev = null;
            for (int j = 0; j <= 16; j++) {
                double th = Math.PI * j / 16;
                Vec3 p = c.add(Math.sin(th) * Math.cos(phi) * r, Math.cos(th) * r, Math.sin(th) * Math.sin(phi) * r);
                if (prev != null) ribbon(prev, p, 0.035F, al * 0.45F, false);
                prev = p;
            }
        }
        for (int j = 1; j < par; j++) {
            double th = Math.PI * j / par;
            ring(c.add(0, Math.cos(th) * r, 0), (float) (Math.sin(th) * r), 0.03F, al * 0.4F, time * 0.2F);
        }
        // shimmer band sweeping down
        double sweep = (time * 0.6) % 2.0 - 1.0;
        float sr = (float) Math.sqrt(Math.max(0, 1 - sweep * sweep)) * r;
        ring(c.add(0, sweep * r, 0), sr, 0.12F, al * 0.8F, 0);
        // faint shell
        int lat = 10, lon = 20;
        for (int j = 0; j < lat; j++) {
            double t0 = Math.PI * j / lat, t1 = Math.PI * (j + 1) / lat;
            for (int k = 0; k < lon; k++) {
                double p0 = Math.PI * 2 * k / lon, p1 = Math.PI * 2 * (k + 1) / lon;
                quad(sph(c, r, t0, p0), sph(c, r, t0, p1), sph(c, r, t1, p1), sph(c, r, t1, p0), al * 0.05F);
            }
        }
    }

    private static Vec3 sph(Vec3 c, double r, double th, double ph) {
        return c.add(Math.sin(th) * Math.cos(ph) * r, Math.cos(th) * r, Math.sin(th) * Math.sin(ph) * r);
    }

    void cube(Vec3 c, float h, float al, float time) {
        float pulse = 0.75F + 0.25F * Mth.sin(time * 5);
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) v[i] = c.add((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -h : h);
        int[][] e = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] k : e) line(v[k[0]], v[k[1]], 0.05F, al * pulse);
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] f : faces) quad(v[f[0]], v[f[1]], v[f[2]], v[f[3]], al * 0.09F);
        // scanning plane
        double y = ((time * 0.8) % 1.0) * 2 * h - h;
        quad(c.add(-h, y, -h), c.add(h, y, -h), c.add(h, y, h), c.add(-h, y, h), al * 0.12F);
    }

    boolean corePass() { return ak < 1F; }

    /** Camera-facing ellipse in plain alpha (only meaningful in the post pass): rx along screen-right, ry along up. */
    private void darkBlob(Vec3 c, Vec3 right, Vec3 up, float rx, float ry, float al) {
        int n = 12;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            Vec3 e0 = c.add(right.scale(Math.cos(a0) * rx)).add(up.scale(Math.sin(a0) * ry));
            Vec3 e1 = c.add(right.scale(Math.cos(a1) * rx)).add(up.scale(Math.sin(a1) * ry));
            va(c, al, 0); va(c, al, 0); va(e0, al * 0.4F, 0); va(e1, al * 0.4F, 0);
            va(e1, al * 0.4F, 0); va(e0, al * 0.4F, 0); va(c, al, 0); va(c, al, 0);
        }
    }

    /**
     * Time gyroscope: segmented bands of light with tick marks, each turning in its own tilted plane that itself
     * slowly precesses, around a hot centre. open = 0..1 (bands unfold outward).
     */
    void gyro(Vec3 c, float radius, float al, float time, float open) {
        if (corePass() || post) return;
        float[][] bands = { {1.0F, 1.2F, 0.3F, 3, 0.12F, 0.9F, 0.07F}, {0.8F, 0.4F, 1.1F, 4, 0.2F, -1.3F, 0.055F},
                {0.58F, -0.7F, 0.6F, 6, 0.25F, 1.9F, 0.045F}, {1.26F, 1.45F, 0F, 8, 0.4F, -0.5F, 0.03F} };
        float ease = 1 - (1 - open) * (1 - open) * (1 - open);
        for (int b = 0; b < bands.length; b++) {
            float[] k = bands[b];
            float R = radius * k[0] * (0.3F + 0.7F * ease), w = k[6] * (0.6F + 0.4F * radius / 2F);
            double tilt = k[1] + 0.25 * Math.sin(time * 0.4 + b), yaw = k[2] + time * 0.3 * (b % 2 == 0 ? 1 : -1);
            Vec3 n = new Vec3(Math.sin(tilt) * Math.cos(yaw), Math.cos(tilt), Math.sin(tilt) * Math.sin(yaw));
            Vec3 u = perp(n), v = n.cross(u).normalize();
            int segs = (int) k[3];
            double spin = time * k[5];
            for (int s = 0; s < segs; s++) {
                double a0 = spin + s * Math.PI * 2 / segs, a1 = a0 + Math.PI * 2 / segs * (1 - k[4]);
                Vec3 prev = null;
                for (int j = 0; j <= 12; j++) {
                    double a = a0 + (a1 - a0) * j / 12;
                    Vec3 p = c.add(u.scale(Math.cos(a) * R)).add(v.scale(Math.sin(a) * R));
                    if (prev != null) {
                        soft(prev, p, w * 3F, al * 0.25F, 0F);
                        soft(prev, p, w, al * 0.8F, 0.2F);
                        soft(prev, p, w * 0.3F, al * 0.95F, 1F);
                    }
                    prev = p;
                }
                for (int t = 0; t <= 5; t++) {     // tick marks across the band: a mechanism, not letters
                    double a = a0 + (a1 - a0) * t / 5;
                    Vec3 dir = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
                    soft(c.add(dir.scale(R - w * 1.8)), c.add(dir.scale(R + w * 1.8)), 0.012F, al * 0.6F, 0.6F);
                }
            }
        }
        dot(c, radius * 0.45F, al * 0.5F, 0F);
        dot(c, radius * 0.12F, al, 1F);
        if (open < 1) glint(c, radius * 0.5F * (1 - open) + 0.15F, al * (1 - open));
    }

    /**
     * Stilled time around c (ground point): ripples that race out and freeze mid-expansion, crystal slivers hanging
     * in the air catching light, and dashed afterimage streaks of motion that stopped. prog = 0..1.
     */
    void still(Vec3 c, float radius, float al, float time, float prog) {
        if (corePass() || post) return;
        float freeze = Mth.clamp(prog / 0.18F, 0, 1), ease = 1 - (1 - freeze) * (1 - freeze) * (1 - freeze);
        for (int k = 0; k < 3; k++) {
            float R = radius * (0.4F + 0.3F * k) * ease;
            float shimmer = 0.85F + 0.15F * Mth.sin(time * 6 + k * 2);
            ring(c.add(0, 0.06 + k * 0.01, 0), Math.max(0.05F, R), 0.18F, al * (0.75F - k * 0.15F) * shimmer, 0);
        }
        java.util.Random rnd = new java.util.Random(Double.doubleToLongBits(c.x * 31 + c.z));
        for (int k = 0; k < 44; k++) {       // suspended slivers
            double ang = rnd.nextDouble() * Math.PI * 2, rr = Math.sqrt(rnd.nextDouble()) * radius * ease;
            double h = 0.2 + rnd.nextDouble() * 2.4;
            Vec3 p = c.add(Math.cos(ang) * rr, h + 0.03 * Math.sin(time * 1.5 + k), Math.sin(ang) * rr);
            double yaw = rnd.nextDouble() * Math.PI + time * 0.05, pitch = rnd.nextDouble() * Math.PI;
            Vec3 d = new Vec3(Math.cos(yaw) * Math.sin(pitch), Math.cos(pitch), Math.sin(yaw) * Math.sin(pitch)).scale(0.08 + rnd.nextDouble() * 0.14);
            soft(p.subtract(d), p.add(d), 0.03F, al * 0.85F, 0.55F);
            if (rnd.nextFloat() < 0.3F) dot(p, 0.09F, al * (0.5F + 0.5F * Mth.sin(time * 4 + k)), 1F);
        }
        for (int k = 0; k < 5; k++) {        // afterimage streaks: motion stopped mid-air
            double ang = rnd.nextDouble() * Math.PI * 2, rr = rnd.nextDouble() * radius * 0.8 * ease;
            Vec3 head = c.add(Math.cos(ang) * rr, 0.6 + rnd.nextDouble() * 1.6, Math.sin(ang) * rr);
            Vec3 dir = new Vec3(rnd.nextDouble() - 0.5, 0, rnd.nextDouble() - 0.5).normalize().scale(0.22);
            for (int j = 0; j < 6; j++)
                soft(head.subtract(dir.scale(j * 1.4)), head.subtract(dir.scale(j * 1.4 + 0.9)), 0.025F, al * 0.75F * (1 - j / 6F), 0.6F);
        }
    }

    /**
     * Psychic burst around c (usually a head): thin camera-facing wavefronts racing out with a slight colour split,
     * a hot centre, and thought-lines curling in toward it. prog = 0..1 over the effect's life.
     */
    void psi(Vec3 c, float radius, float al, float time, float prog) {
        if (corePass() || post) return;
        Vec3 toCam = cam.subtract(c);
        if (toCam.lengthSqr() < 1e-6) return;
        Vec3 f = toCam.normalize(), right = perp(f), up = f.cross(right).normalize();
        int keep = rgb;
        for (int k = 0; k < 5; k++) {
            float t = Mth.clamp(prog * 1.6F - k * 0.14F, 0, 1);
            if (t <= 0 || t >= 1) continue;
            float R = radius * (0.15F + 0.85F * (1 - (1 - t) * (1 - t))), a = al * (1 - t) * (1 - k * 0.12F);
            ellipse(c, right, up, R + 0.05F, R + 0.05F, 0.35F, a * 0.25F, 0F, 48, 0);
            color(mix(keep, 0xFF6A10, 0.5F)); ellipse(c, right, up, R - 0.045F, R - 0.045F, 0.03F, a * 0.6F, 0.2F, 48, 0);
            color(mix(keep, 0xFFFFC0, 0.5F)); ellipse(c, right, up, R + 0.045F, R + 0.045F, 0.03F, a * 0.6F, 0.2F, 48, 0);
            color(keep); ellipse(c, right, up, R, R, 0.035F, a, 0.9F, 48, 0);
        }
        float hot = al * (1 - prog * 0.7F);
        dot(c, radius * 0.22F, hot * 0.7F, 0F);
        dot(c, radius * 0.07F, hot, 1F);
        for (int k = 0; k < 9; k++) {          // thought-lines curling inward
            double a0 = k * 2.39996 + time * 0.6, R0 = radius * (0.7 + 0.3 * Math.sin(k * 1.3));
            Vec3 prev = null;
            for (int j = 0; j <= 18; j++) {
                double t = j / 18.0, ang = a0 + t * 1.2, rr = R0 * (1 - t * 0.88);
                Vec3 p = c.add(right.scale(Math.cos(ang) * rr)).add(up.scale(Math.sin(ang) * rr * 0.85));
                if (prev != null) soft(prev, p, 0.022F, al * 0.6F * (float) t * (1 - prog * 0.5F), 0.5F);
                prev = p;
            }
        }
    }

    /**
     * Wraiths: spirits of light rising from the ground and twisting, each with a hooded head of light and a dark,
     * screaming face (eyes + open mouth drawn in the post pass). Loops while alive.
     */
    void wraiths(Vec3 base, float radius, float height, float al, float time, int count) {
        if (corePass()) return;
        Vec3 toCam = cam.subtract(base);
        Vec3 right = toCam.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = new Vec3(0, 1, 0);
        for (int k = 0; k < count; k++) {
            float life = (time * 0.38F + k / (float) count) % 1F;            // each spirit's own rise, staggered
            double ang = k * 2.39996 + Math.floor(time * 0.38F + k / (float) count) * 1.7;
            Vec3 foot = base.add(Math.cos(ang) * radius * 0.7, 0, Math.sin(ang) * radius * 0.7);
            float rise = height * (0.35F + 0.65F * life), fadeA = al * (float) Math.sin(Math.PI * life);
            double ph = k * 1.9 + time * 2.2, amp = 0.18 + 0.12 * Math.sin(k);
            Vec3 prev = null, head = foot;
            int steps = 22;
            for (int j = 0; j <= steps; j++) {
                double t = (double) j / steps;
                Vec3 p = foot.add(right.scale(Math.sin(t * 5 + ph) * amp * (0.4 + t))).add(0, t * rise, 0)
                        .add(Math.cos(ph + t * 3) * amp * 0.5 * t, 0, Math.sin(ph + t * 3) * amp * 0.5 * t);
                if (j == steps - 3) head = p;
                if (prev != null && j <= steps - 3 && !post) {
                    float w = (float) (0.07 + 0.16 * Math.sin(Math.min(t, 0.8) / 0.8 * Math.PI * 0.5) * (1 - t * 0.6));
                    soft(prev, p, w * 2.4F, fadeA * 0.2F, 0F);
                    soft(prev, p, w * 0.8F, fadeA * 0.55F, 0.25F);
                    soft(prev, p, w * 0.22F, fadeA * 0.7F, 1F);
                }
                prev = p;
            }
            float hs = 0.2F + 0.06F * (float) Math.sin(k);
            float scream = 0.5F + 0.5F * (float) Math.abs(Math.sin(time * 3.1 + k));
            if (post) {
                int keep = rgb;
                color(0x0A0402);
                Vec3 face = head.add(toCam.normalize().scale(0.05));
                darkBlob(face.add(right.scale(-hs * 0.38)).add(0, hs * 0.18, 0), right, up, hs * 0.16F, hs * 0.22F, fadeA * 0.9F);
                darkBlob(face.add(right.scale(hs * 0.38)).add(0, hs * 0.18, 0), right, up, hs * 0.16F, hs * 0.22F, fadeA * 0.9F);
                darkBlob(face.add(0, -hs * 0.35, 0), right, up, hs * 0.18F, hs * (0.18F + 0.3F * scream), fadeA * 0.85F);
                color(keep);
            } else {
                dot(head, hs * 2.4F, fadeA * 0.6F, 0F);                   // hood of light
                dot(head, hs * 1.3F, fadeA * 0.85F, 0.45F);
                soft(head, head.add(0, hs * 2.2, 0), hs * 0.9F, fadeA * 0.4F, 0.2F);   // the hood trails upward
            }
        }
    }

    /**
     * Portal: a crisp white-hot rim with a coloured bloom, a dark window (core pass), depth rings sliding inward like a
     * tunnel, a segmented inner ring turning the other way and sparks shed off the rim. open = 0..1 snap-open progress.
     */
    void portal(Vec3 c, Vec3 normal, float s, float al, float time, float open) {
        Vec3 n = normal.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : normal.normalize();
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = n.cross(u).normalize(), up = side.cross(n).normalize();
        float sx = s * 0.72F, sy = s;
        int seg = 72;
        if (corePass()) {           // the dark window: hides the world behind, so the rim reads as an opening
            int keep = rgb;
            color(mix(rgb, 0x05030A, 0.86F));
            for (int i = 0; i < seg; i++) {
                double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
                Vec3 e0 = c.add(side.scale(Math.cos(a0) * sx)).add(up.scale(Math.sin(a0) * sy));
                Vec3 e1 = c.add(side.scale(Math.cos(a1) * sx)).add(up.scale(Math.sin(a1) * sy));
                va(c, al * 2F, 0); va(c, al * 2F, 0); va(e0, al * 1.7F, 0); va(e1, al * 1.7F, 0);
                va(e1, al * 1.7F, 0); va(e0, al * 1.7F, 0); va(c, al * 2F, 0); va(c, al * 2F, 0);
            }
            color(keep);
            return;
        }
        // depth rings: born at the rim, sliding to the centre and fading, like looking down a tunnel
        for (int k = 0; k < 5; k++) {
            float t = (time * 0.55F + k / 5F) % 1F, rk = 1 - t * 0.9F;
            float ak2 = al * 0.55F * t * (1 - t) * 4F * open;
            ellipse(c, side, up, sx * rk, sy * rk, 0.05F, ak2, 0.2F, 40, 0);
        }
        // segmented inner ring, counter-rotating (gives the opening a built, defined edge)
        for (int arc = 0; arc < 6; arc++) {
            double a0 = -time * 1.3 + arc * Math.PI / 3, a1 = a0 + Math.PI / 3 * 0.62;
            for (int i = 0; i < 8; i++) {
                double b0 = a0 + (a1 - a0) * i / 8, b1 = a0 + (a1 - a0) * (i + 1) / 8;
                Vec3 p0 = c.add(side.scale(Math.cos(b0) * sx * 0.88)).add(up.scale(Math.sin(b0) * sy * 0.88));
                Vec3 p1 = c.add(side.scale(Math.cos(b1) * sx * 0.88)).add(up.scale(Math.sin(b1) * sy * 0.88));
                soft(p0, p1, 0.08F, al * 0.7F, 0.4F);
            }
        }
        // the rim: wide bloom, coloured body, white-hot core, a faint living wobble
        float wob = 0.012F;
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
            double w0 = 1 + wob * Math.sin(a0 * 7 + time * 9), w1 = 1 + wob * Math.sin(a1 * 7 + time * 9);
            Vec3 p0 = c.add(side.scale(Math.cos(a0) * sx * w0)).add(up.scale(Math.sin(a0) * sy * w0));
            Vec3 p1 = c.add(side.scale(Math.cos(a1) * sx * w1)).add(up.scale(Math.sin(a1) * sy * w1));
            soft(p0, p1, 0.55F, al * 0.3F, 0F);
            soft(p0, p1, 0.2F, al * 0.85F, 0.15F);
            soft(p0, p1, 0.065F, al, 1F);
        }
        // sparks shed off the rim, flying out along the tangent
        for (int k = 0; k < 14; k++) {
            float t = (time * 1.6F + k * 0.137F) % 1F;
            double ang = k * 2.39996 + Math.floor(time * 1.6F + k * 0.137F) * 1.3;
            Vec3 rim = c.add(side.scale(Math.cos(ang) * sx)).add(up.scale(Math.sin(ang) * sy));
            Vec3 tan = side.scale(-Math.sin(ang) * sx).add(up.scale(Math.cos(ang) * sy)).normalize();
            Vec3 outw = rim.subtract(c).normalize();
            Vec3 head = rim.add(tan.scale(t * 0.9)).add(outw.scale(t * 0.5));
            Vec3 tail = rim.add(tan.scale(Math.max(0, t - 0.18) * 0.9)).add(outw.scale(Math.max(0, t - 0.18) * 0.5));
            soft(tail, head, 0.035F, al * (1 - t), 0.85F);
        }
        if (open < 1) glint(c, s * 0.6F * (1 - open) + 0.2F, al * (1 - open));     // snap-open flash
    }

    private void ellipse(Vec3 c, Vec3 side, Vec3 up, float rx, float ry, float half, float al, float white, int seg, double phase) {
        for (int i = 0; i < seg; i++) {
            double a0 = phase + Math.PI * 2 * i / seg, a1 = phase + Math.PI * 2 * (i + 1) / seg;
            soft(c.add(side.scale(Math.cos(a0) * rx)).add(up.scale(Math.sin(a0) * ry)),
                    c.add(side.scale(Math.cos(a1) * rx)).add(up.scale(Math.sin(a1) * ry)), half, al, white);
        }
    }

    static int mix(int c1, int c2, float k) {
        int r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255, r2 = (c2 >> 16) & 255, g2 = (c2 >> 8) & 255, b2 = c2 & 255;
        return ((int) (r1 + (r2 - r1) * k) << 16) | ((int) (g1 + (g2 - g1) * k) << 8) | (int) (b1 + (b2 - b1) * k);
    }

    /**
     * Branching energy bolt a->b: jagged midpoint-displaced path re-rolled every 2 ticks (flicker), thick soft body,
     * white-hot core and two side forks. seed keeps several bolts of one burst from looking alike.
     */
    void bolt(Vec3 a, Vec3 b2, float width, float al, float time, int seed, float age) {
        java.util.Random rnd = new java.util.Random(seed * 7919L + (age < STRIKE ? 0 : (long) (time * 10F)));
        java.util.List<Vec3> pts = jag(a, b2, 5, 0.26, rnd);
        float w = width * 1.6F;
        if (age < STRIKE) {         // the leader races from a to b; nothing else lights until it lands
            int n = Math.max(2, (int) (pts.size() * age / STRIKE));
            strokes(pts.subList(0, n), w * 0.8F, al);
            glint(pts.get(n - 1), w * 2.2F, al);
            return;
        }
        float since = age - STRIKE;
        if (since < 1.5F) { al *= 1.5F; glint(b2, w * 7F * (1 - since / 1.5F) + w * 3F, al); }   // return stroke: the flash on arrival
        else al *= 0.65F + 0.35F * rnd.nextFloat();                                             // then it flickers out
        strokes(pts, w, al);
        for (int f = 0; f < 2; f++) {
            Vec3 from = pts.get(pts.size() / 3 + rnd.nextInt(Math.max(1, pts.size() / 3)));
            Vec3 dir = b2.subtract(a);
            Vec3 off = perp(dir.normalize()).scale((rnd.nextDouble() - 0.5) * dir.length() * 0.5);
            Vec3 to = from.add(dir.scale(0.18 + rnd.nextDouble() * 0.2)).add(off);
            strokes(jag(from, to, 4, 0.3, rnd), w * 0.55F, al * 0.75F);
        }
        glint(b2, w * 3F, al * 0.9F);
    }

    private static final float STRIKE = 2.5F;

    private java.util.List<Vec3> jag(Vec3 a, Vec3 b2, int depth, double rough, java.util.Random rnd) {
        java.util.List<Vec3> pts = new java.util.ArrayList<>(java.util.List.of(a, b2));
        Vec3 dir = b2.subtract(a);
        if (dir.lengthSqr() < 1e-6) return pts;
        Vec3 s1 = perp(dir.normalize()), s2 = s1.cross(dir.normalize()).normalize();
        for (int d = 0; d < depth; d++) {
            java.util.List<Vec3> next = new java.util.ArrayList<>();
            for (int i = 0; i < pts.size() - 1; i++) {
                Vec3 p = pts.get(i), q = pts.get(i + 1);
                double len = q.distanceTo(p) * rough;
                Vec3 mid = p.add(q).scale(0.5).add(s1.scale((rnd.nextDouble() - 0.5) * 2 * len)).add(s2.scale((rnd.nextDouble() - 0.5) * 2 * len));
                next.add(p); next.add(mid);
            }
            next.add(pts.get(pts.size() - 1));
            pts = next;
        }
        return pts;
    }

    private void strokes(java.util.List<Vec3> pts, float w, float al) {
        for (int i = 0; i < pts.size() - 1; i++) {
            Vec3 p = pts.get(i), q = pts.get(i + 1);
            soft(p, q, w * 4F, al * 0.22F, 0F);
            soft(p, q, w * 1.4F, al * 0.8F, 0.15F);
            soft(p, q, w * 0.45F, al, 1F);
        }
    }

    /**
     * Aether: thick liquid ribbons winding around c. Core pass draws the dark, blood-red fluid body; the glow pass only
     * lights the two edges and sheds droplets, so it reads as fluid, not neon.
     */
    void aether(Vec3 c, float radius, float al, float time, float reveal) {
        int ribbons = 4, steps = 34;
        for (int k = 0; k < ribbons; k++) {
            double ph = k * 1.57, tilt = 0.5 + 0.35 * Math.sin(k * 2.1), spin = (k % 2 == 0 ? 1 : -1) * (0.9 + 0.15 * k);
            Vec3 prev = null; Vec3 prevN = null;
            int last = Math.max(1, (int) (steps * reveal));
            for (int j = 0; j <= last; j++) {
                double t = (double) j / steps;
                double ang = ph + t * Math.PI * 1.6 + time * spin;
                double rr = radius * (0.55 + 0.45 * Math.sin(t * 3 + time * 1.2 + ph));
                Vec3 p = c.add(Math.cos(ang) * rr, Math.sin(t * Math.PI * 2 + ph + time * 1.3) * radius * tilt * 0.6, Math.sin(ang) * rr);
                if (prev != null) {
                    float taper = (float) Math.sin(Math.PI * t);
                    float w = radius * 0.075F * taper + 0.02F;
                    if (corePass()) {
                        int keep = rgb;
                        color(mix(rgb, 0x200006, 0.62F));
                        soft(prev, p, w * 1.25F, al * 2F, 0F);
                        color(keep);
                    } else {
                        Vec3 seg = p.subtract(prev);
                        Vec3 nrm = seg.cross(cam.subtract(p)).normalize().scale(w);
                        soft(prev.add(prevN == null ? nrm : prevN), p.add(nrm), 0.025F + w * 0.15F, al * 0.9F, 0.55F);
                        soft(prev.subtract(prevN == null ? nrm : prevN), p.subtract(nrm), 0.02F + w * 0.1F, al * 0.5F, 0.3F);
                        soft(prev, p, w * 2.4F, al * 0.12F, 0F);
                        prevN = nrm;
                    }
                }
                prev = p;
            }
        }
        if (corePass()) return;
        for (int k = 0; k < 26; k++) {          // droplets flung off the ribbons
            float t = (time * 0.7F + k * 0.0731F) % 1F;
            double ang = k * 2.39996 + time * 0.4;
            double rr = radius * (0.7 + t * 0.9);
            Vec3 p = c.add(Math.cos(ang) * rr, (Math.sin(k * 3.7) * 0.8 - t * 0.6) * radius * 0.6, Math.sin(ang) * rr);
            dot(p, 0.05F + 0.05F * (1 - t), al * (1 - t), 0.4F);
        }
    }

    void crown(Vec3 top, float r, float al, float time) {
        ring(top, r, 0.05F, al, time);
        int spikes = 8;
        for (int i = 0; i < spikes; i++) {
            double a0 = time * 1.6 + Math.PI * 2 * i / spikes;
            Vec3 base = top.add(Math.cos(a0) * r, 0, Math.sin(a0) * r);
            ribbon(base, base.add(0, 0.22 + 0.05 * Math.sin(time * 6 + i), 0), 0.035F, al, true);
        }
    }

    void pillar(Vec3 base, float radius, float height, float al, float time) {
        Vec3 top = base.add(0, height, 0);
        ribbon(base, top, radius, al * 0.25F, false);
        ribbon(base, top, radius * 0.4F, al * 0.6F, false);
        ribbon(base, top, radius * 0.12F, al, true);
        for (int i = 0; i < 4; i++) {
            float y = (float) (((time * 0.35 + i * 0.25) % 1.0) * height);
            ring(base.add(0, y, 0), radius * 1.6F, 0.04F, al * 0.7F * (1 - y / height), time * (i % 2 == 0 ? 1 : -1));
        }
    }

    void tunnel(Vec3 a, Vec3 b2, float radius, float al, float prog, float time) {
        Vec3 d = b2.subtract(a);
        double len = d.length();
        if (len < 0.5) return;
        Vec3 n = d.scale(1 / len);
        int rings = Mth.clamp((int) (len / 2.2), 3, 40);
        for (int i = 0; i <= rings; i++) {
            double t = (double) i / rings;
            float reveal = Mth.clamp((float) (prog * 3 - t), 0, 1);
            if (reveal <= 0) continue;
            float k = (float) (0.6 + 0.4 * Math.sin(Math.PI * t));
            ringN(a.add(d.scale(t)), n, radius * k * reveal, 0.05F, al * reveal, time * 2 + (float) t * 3);
        }
        beam(a, b2, 0.05F, al * 0.6F, time);
    }

    void panel(Vec3 c, Vec3 normal, float h, float al, float time) {
        Vec3 n = normal.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : normal.normalize();
        Vec3 side = n.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(n).normalize();
        Vec3 p00 = c.subtract(side.scale(h)).subtract(up.scale(h)), p10 = c.add(side.scale(h)).subtract(up.scale(h));
        Vec3 p11 = c.add(side.scale(h)).add(up.scale(h)), p01 = c.subtract(side.scale(h)).add(up.scale(h));
        line(p00, p10, 0.05F, al); line(p10, p11, 0.05F, al); line(p11, p01, 0.05F, al); line(p01, p00, 0.05F, al);
        quad(p00, p10, p11, p01, al * 0.1F);
        // ripples from the centre
        for (int i = 0; i < 3; i++) {
            float rr = (float) (((time * 0.7 + i / 3.0) % 1.0) * h * 1.3);
            if (rr > h) continue;
            ringN(c, n, rr, 0.025F, al * 0.6F * (1 - rr / h), 0);
        }
        // grid shimmer
        for (int i = -3; i <= 3; i++) {
            double k = i / 3.0 * h;
            float w = 0.4F + 0.6F * Mth.sin(time * 3 + i);
            ribbon(c.add(side.scale(k)).subtract(up.scale(h)), c.add(side.scale(k)).add(up.scale(h)), 0.01F, al * 0.25F * w, false);
            ribbon(c.add(up.scale(k)).subtract(side.scale(h)), c.add(up.scale(k)).add(side.scale(h)), 0.01F, al * 0.25F * w, false);
        }
    }

    void clock(Vec3 c, float r, float al, float time) {
        ring(c, r, 0.08F, al, 0);
        ring(c, r * 0.88F, 0.025F, al * 0.6F, 0);
        for (int i = 0; i < 12; i++) {
            double a0 = Math.PI * 2 * i / 12;
            Vec3 o = c.add(Math.cos(a0) * r * 0.86, 0, Math.sin(a0) * r * 0.86);
            Vec3 in = c.add(Math.cos(a0) * r * (i % 3 == 0 ? 0.68 : 0.76), 0, Math.sin(a0) * r * (i % 3 == 0 ? 0.68 : 0.76));
            ribbon(in.add(0, 0.01, 0), o.add(0, 0.01, 0), i % 3 == 0 ? 0.06F : 0.03F, al, true);
        }
        double hm = time * 1.2, hh = time * 0.1;
        Vec3 c1 = c.add(0, 0.03, 0);
        line(c1, c1.add(Math.cos(hm) * r * 0.75, 0, Math.sin(hm) * r * 0.75), 0.05F, al);
        line(c1, c1.add(Math.cos(hh) * r * 0.45, 0, Math.sin(hh) * r * 0.45), 0.08F, al);
    }

    void spiral(Vec3 base, float radius, float height, float al, float prog, float time) {
        boolean down = height < 0;
        float hgt = Math.abs(height);
        int arms = 3;
        for (int arm = 0; arm < arms; arm++) {
            Vec3 prev = null;
            for (int j = 0; j <= 30; j++) {
                double t = j / 30.0;
                double vis = down ? 1 - prog : prog;
                if (Math.abs(t - vis) > 0.35) { prev = null; continue; }
                double ang = arm * Math.PI * 2 / arms + t * 9 + time * 3;
                double rr = radius * (1 - t * 0.5);
                Vec3 p = base.add(Math.cos(ang) * rr, t * hgt, Math.sin(ang) * rr);
                if (prev != null) ribbon(prev, p, 0.06F, al * (float) (1 - Math.abs(t - vis) / 0.35), true);
                prev = p;
            }
        }
    }

    void orb(Vec3 c, float s, float al, float time) {
        for (int i = 0; i < 3; i++) {
            Vec3 n = new Vec3(Math.sin(time * (1.3 + i) + i), Math.cos(time * (0.9 + i * 0.5)), Math.sin(time * 0.7 + i * 2)).normalize();
            ringN(c, n, s * (1.15F + i * 0.12F), 0.03F, al * 0.8F, time * 3);
        }
        for (int k = 0; k < 12; k++) {
            double a0 = time * 2 + k * 0.52, a1 = k * 1.7 + time;
            Vec3 p = c.add(Math.cos(a0) * Math.sin(a1) * s * 0.8, Math.cos(a1) * s * 0.8, Math.sin(a0) * Math.sin(a1) * s * 0.8);
            spark(p, 0.07F, al);
        }
    }

    // ------------------------------------------------------------------ textured (eyes render type)

    void ground(PoseStack ps, MultiBufferSource buf, ResourceLocation tex, Vec3 c, float radius, int color, float al, float spin) {
        ps.pushPose();
        ps.translate(c.x, c.y, c.z);
        GlowFx.groundQuad(ps, buf, tex, radius, color, al, spin);
        ps.popPose();
    }

    void flare(PoseStack ps, MultiBufferSource buf, Vec3 c, float size, int color, float al, float spin) {
        GlowFx.billboard(ps, buf, GlowFx.FLARE, true, (float) c.x, (float) c.y, (float) c.z, size, color, al, spin);
        GlowFx.billboard(ps, buf, GlowFx.HALO, true, (float) c.x, (float) c.y, (float) c.z, size * 0.7F, color, al * 0.6F, 0);
    }

    static Vec3 perp(Vec3 dir) {
        Vec3 s = dir.cross(new Vec3(0, 1, 0));
        if (s.lengthSqr() < 1e-4) s = dir.cross(new Vec3(1, 0, 0));
        return s.normalize();
    }
}
