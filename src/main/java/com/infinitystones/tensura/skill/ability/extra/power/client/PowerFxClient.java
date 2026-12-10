package com.infinitystones.tensura.skill.ability.extra.power.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.client.render.GlowFx;
import com.infinitystones.tensura.skill.ability.extra.power.PowerNet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Draws {@link PowerNet} effects. Client only (reached from the payload handler and client events). */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class PowerFxClient {
    private static final class Inst {
        final PowerNet.Msg f; int age;
        Inst(PowerNet.Msg f) { this.f = f; }
    }

    private static final Map<Integer, Inst> KEYED = new HashMap<>();
    private static final List<Inst> ONE_SHOT = new ArrayList<>();

    public static void accept(PowerNet.Msg f) {
        if (f.kind() == PowerNet.KILL) { KEYED.remove(f.id()); return; }
        if (f.id() != 0) {
            Inst old = KEYED.get(f.id());
            Inst n = new Inst(f);
            // NUKE keeps its own timeline; refreshed circles keep their fade-in finished
            if (old != null) n.age = f.kind() == PowerNet.NUKE ? old.age : Math.min(old.age, 8);
            KEYED.put(f.id(), n);
        } else if (ONE_SHOT.size() < 256) ONE_SHOT.add(new Inst(f));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { KEYED.clear(); ONE_SHOT.clear(); NukeCloud.clear(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        if (Minecraft.getInstance().isPaused()) return;
        for (Iterator<Inst> it = ONE_SHOT.iterator(); it.hasNext(); ) { Inst i = it.next(); if (++i.age > i.f.life()) it.remove(); }
        KEYED.values().removeIf(i -> ++i.age > i.f.life());
        Minecraft mc = Minecraft.getInstance();
        for (Inst i : KEYED.values())
            if (i.f.kind() == PowerNet.NUKE && (i.f.style() & PowerNet.FULL_NUKE) != 0) NukeCloud.tick(mc, i.f, i.age - Math.max(20, (int) i.f.extra()));
        NukeCloud.pumpSounds(mc);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || (KEYED.isEmpty() && ONE_SHOT.isEmpty())) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cp = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PDraw d = new PDraw(buf.getBuffer(PowerRT.GLOW), ps.last().pose(), cp);
        for (Inst i : ONE_SHOT) draw(d, i, pt, null, null);
        for (Inst i : KEYED.values()) draw(d, i, pt, null, null);
        buf.endBatch(PowerRT.GLOW);
        for (Inst i : ONE_SHOT) draw(null, i, pt, ps, buf);
        for (Inst i : KEYED.values()) draw(null, i, pt, ps, buf);
        buf.endBatch();
    }

    private static float fade(Inst i, float pt) {
        float age = i.age + pt, life = Math.max(1, i.f.life());
        return Mth.clamp(age / 6F, 0, 1) * Mth.clamp((life - age) / Math.min(20F, life * 0.35F), 0, 1);
    }

    static float easeOut(float t) { t = Mth.clamp(t, 0, 1); return 1 - (1 - t) * (1 - t) * (1 - t); }

    /** d != null: geometry pass; otherwise textured flare pass (ps/buf). */
    private static void draw(PDraw d, Inst i, float pt, PoseStack ps, MultiBufferSource buf) {
        PowerNet.Msg f = i.f;
        switch (f.kind()) {
            case PowerNet.NUKE -> nuke(d, i, pt, ps, buf);
            case PowerNet.CIRCLE -> {
                float a = fade(i, pt);
                if (a <= 0.01F) return;
                Vec3 c = f.a();
                if (f.entity() >= 0) {
                    Entity e = Minecraft.getInstance().level.getEntity(f.entity());
                    if (e == null) return;
                    c = e.getPosition(pt).add(c);
                }
                float age = i.age + pt;
                float grow = easeOut(age / 12F);
                double ang = age * 0.05 * (f.extra() == 0 ? 1 : f.extra());
                if (d != null) d.magic(new PDraw.P(c, f.b()), f.size() * grow, a, ang, f.id() * 31 + 7, f.style(), f.color(), f.color2());
                else flare(ps, buf, c, f.size() * 0.5F * grow, f.color(), a * 0.5F, ang);
            }
            case PowerNet.BRAID -> {
                float a = fade(i, pt);
                float age = i.age + pt;
                float reveal = easeOut(age / 6F);
                float time = age / 20F;
                if (d != null) d.braid(f.a(), f.b(), f.size(), f.style(), a, time, reveal);
                else {
                    flare(ps, buf, f.a(), f.size() * 3, 0xFFFFFF, a, time);
                    if (reveal > 0.95F) flare(ps, buf, f.b(), f.size() * 5, PowerNet.STONE_COLORS[(int) (time * 4) % 6], a, -time);
                }
            }
            default -> { }
        }
    }

    private static void flare(PoseStack ps, MultiBufferSource buf, Vec3 c, float size, int color, float al, double spin) {
        Vec3 cp = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float x = (float) (c.x - cp.x), y = (float) (c.y - cp.y), z = (float) (c.z - cp.z);
        GlowFx.billboard(ps, buf, GlowFx.FLARE, true, x, y, z, size, color, al, (float) spin);
        GlowFx.billboard(ps, buf, GlowFx.HALO, true, x, y, z, size * 0.7F, color, al * 0.6F, 0);
    }

    // ================================================================== Celestial Nuke

    /** Accumulated spin (ticks): accelerates during the charge (speed 1 → 8), then keeps the top speed. */
    private static double phase(float t, float fire) {
        if (t < fire) { float c = t / fire; return t + 2 * fire * Math.pow(c, 3.5); }
        return 3 * fire + 8 * (t - fire);
    }

    private static void nuke(PDraw d, Inst i, float pt, PoseStack ps, MultiBufferSource buf) {
        PowerNet.Msg f = i.f;
        if ((f.style() & PowerNet.CELESTIAL) != 0) { celestial(d, i, pt, ps, buf); return; }
        // the sky circles live 50 ticks after the impact; the mushroom cloud (NukeCloud) outlasts them
        float t = i.age + pt, F = Math.max(20, f.extra()), L = F + 50;
        Vec3 A = f.a(), B = f.b(), C = f.c();
        float R = f.size();
        int c1 = f.color(), c2 = f.color2();
        float charge = Mth.clamp(t / F, 0, 1);
        float post = t > F ? Mth.clamp((t - F) / (L - F), 0, 1) : 0;
        float alive = (t > F ? 1 - post * post : 1) * Mth.clamp(t / 4F, 0, 1);
        float grow = easeOut(t / 24F);
        double ang = phase(t, F) * 0.035;
        double Rm = R * grow * (1 + post * 0.8);
        float al = alive * (0.7F + 0.3F * charge);
        double H = Math.max(8, A.y - B.y);
        float time = t / 20F;

        if (d == null) { // textured glow pass
            float core = 2 + charge * R * 0.45F;
            if (t < F) flare(ps, buf, A, core * (0.9F + 0.1F * Mth.sin(t * 0.9F)), c1, al, time * (1 + charge * 4));
            if (t < F) flare(ps, buf, A, core * 0.4F, 0xFFFFFF, al * charge, -time * 3);
            if (t >= F && t < F + 30) {
                float k = 1 - (t - F) / 30F;
                flare(ps, buf, B.add(0, 1, 0), R * 1.6F * k + 3, 0xFFFFFF, k, time);
                flare(ps, buf, B.add(0, 1, 0), R * 2.4F * k + 4, c1, k * 0.8F, -time);
            }
            if (t < 40) flare(ps, buf, C.add(0, 1, 0), 2.5F, c1, (1 - t / 40F), time * 2);
            if (t >= F) cloudGlow(ps, buf, B, R, t - F);
            return;
        }
        if (t > L) return;

        // 1) pillar from the caster to the sky
        if (t < 44) {
            float k = easeOut(t / 12F);
            Vec3 top = new Vec3(C.x, C.y + (A.y + 10 - C.y) * k, C.z);
            float pa = t < 30 ? 1 : (44 - t) / 14F;
            d.color(c1);
            d.beam(C.add(0, 0.2, 0), top, 0.55, pa, time);
            d.magic(new PDraw.P(C.add(0, 0.06, 0), PDraw.UP), 2.6 * easeOut(t / 8F), pa * 0.9F, ang * 2, 3, PowerNet.SIMPLE, c1, c2);
        }

        PDraw.P main = new PDraw.P(A, PDraw.UP);
        // 2) the layered circles in the sky
        d.magic(main, Rm, al, ang, 11, PowerNet.RAYS, c1, c2);
        // crown above: wide rim with long ladder rays flaring outward/upward
        PDraw.P crown = main.shift(2.5 + R * 0.1);
        d.magic(crown, Rm * 1.15, al * 0.55F, -ang * 0.7, 23, PowerNet.SIMPLE, c2, c1);
        d.color(c1);
        d.rays(crown, Rm * 1.16, Rm * 2.0, 24, ang * 0.25, 0.55, R * 0.012 + 0.06, al * 0.8F, 5);
        // small high circle
        d.magic(main.shift(6 + R * 0.3), Rm * 0.42, al * 0.85F, ang * 1.8, 31, 0, c1, c2);
        // descending stack of rings (each appears in turn, alternating spin)
        int N = 6;
        double drop = Math.min(H * 0.78, 8 + R * 1.5);
        double lowR = Rm;
        for (int k = 1; k <= N; k++) {
            float ap = easeOut((t - (12 + k * 6)) / 10F);
            if (ap <= 0) continue;
            double y = -drop * k / N - post * 4 * k;
            double rk = Rm * (0.9 - k * 0.1) * ap;
            lowR = rk;
            d.magic(main.shift(y), rk, al * ap * (0.95F - k * 0.07F), ang * (k % 2 == 0 ? 1.35 : -1.55) * (1 + k * 0.12),
                    40 + k, k >= 4 ? PowerNet.SIMPLE : 0, k % 2 == 0 ? c1 : c2, k % 2 == 0 ? c2 : c1);
        }
        // cage struts linking the main circle to the lowest ring
        float cageA = easeOut((t - 30) / 15F) * al;
        if (cageA > 0.01F) {
            d.color(c2);
            for (int s = 0; s < 8; s++) {
                double a = -ang * 0.9 + Math.PI * 2 * s / 8;
                Vec3 top = main.pt(Rm * 0.82, a), low = main.shift(-drop - post * 4 * N).pt(lowR * 0.82, a + 0.4);
                d.line(top, low, 0.04 + R * 0.002, cageA * 0.5F);
            }
        }
        // ground target circle (warning)
        float ga = easeOut((t - 24) / 14F);
        if (ga > 0) d.magic(new PDraw.P(B.add(0, 0.12, 0), PDraw.UP), R * ga * (1 + post * 0.5), al * 0.75F * ga, -ang * 0.6, 77, PowerNet.SIMPLE, c1, c2);
        // 3) charge: sparks sucked into the centre along spirals
        if (t < F + 2) {
            float ca = charge * charge;
            for (int s = 0; s < 64; s++) {
                double ph = (t * 0.018 * (1 + charge * 3) + s * 0.6180339) % 1.0;
                double rad = Rm * 1.7 * (1 - ph);
                double a = s * 2.399 + ph * 5 + ang;
                Vec3 q = main.pt(rad, a).add(0, Math.sin(s * 1.7) * 6 * (1 - ph) - 2 * (1 - ph), 0);
                d.color(s % 3 == 0 ? 0xFFFFFF : c1);
                d.spark(q, 0.12 + R * 0.01, ca * (float) ph * alive);
            }
            // energy threads from ground to the circle
            d.color(c1);
            for (int s = 0; s < 10; s++) {
                double a = s * 0.628 + time * 0.7;
                Vec3 g0 = B.add(Math.cos(a) * R * 0.9, 0.2, Math.sin(a) * R * 0.9);
                float flick = 0.5F + 0.5F * Mth.sin(t * 1.3F + s * 2);
                d.ribbon(g0, main.pt(Rm * 0.3, a), 0.05 + R * 0.004, ca * 0.35F * flick, 0.5F);
            }
            // core orb rings
            d.color(c2);
            for (int k = 0; k < 3; k++) {
                Vec3 nrm = new Vec3(Math.sin(time * (1.3 + k) + k), Math.cos(time * (0.9 + k * 0.5)), Math.sin(time * 0.7 + k * 2));
                d.ring(new PDraw.P(A, nrm), 1.2 + charge * R * 0.12, 0.05, al * 0.8F);
            }
        }
        // 4) the colossal beam
        if (t >= F && t < F + 34) {
            float bt = t - F;
            double w = (R * 0.42 + 1) * Math.min(1, bt / 3) * (1 - Math.pow(bt / 34, 2));
            d.colossal(A.add(0, 6, 0), B, w, 1, time, c1, 0xFFFFFF);
            // ground blast discs
            PDraw.P gp = new PDraw.P(B.add(0, 0.3, 0), PDraw.UP);
            float k = bt / 34F;
            d.color(0xFFFFFF);
            d.ring(gp, R * (0.4 + k * 2.2), 0.3 + R * 0.02, (1 - k));
            d.color(c1);
            d.ring(gp, R * (0.2 + k * 1.5), 0.2 + R * 0.015, (1 - k) * 0.8F);
            d.disk(gp, R * (0.3 + k), (1 - k) * 0.25F);
        }
    }

    private static final int[] VIOLET = {0xA43CE6, 0xD9A6FF, 0xFFFFFF, 0x6E1FC4, 0xF2D02B, 0xC266FF};

    /**
     * The cinematic strike (scales 5 and 6), no magic circles: six stars wheel in over the target and spiral down into a
     * white singularity, beams tie each to the core, lightning threads the ground, a starburst and an accretion disc grow;
     * the core implodes to a point, the world goes dark for a blink, then a braided six-stone beam (scale 6) or a violet
     * colossus (scale 5) falls; shock rings in every colour roll out and halos climb from the blast.
     */
    private static void celestial(PDraw d, Inst i, float pt, PoseStack ps, MultiBufferSource buf) {
        PowerNet.Msg f = i.f;
        boolean six = (f.style() & PowerNet.SIX) != 0;
        int[] pal = six ? PowerNet.STONE_COLORS : VIOLET;
        float t = i.age + pt, F = Math.max(20, f.extra());
        Vec3 A = f.a(), B = f.b(), C = f.c();
        float R = f.size(), time = t / 20F;
        float charge = Mth.clamp(t / F, 0, 1), ce = easeOut(charge);
        float implode = Mth.clamp((t - (F - 16)) / 16F, 0, 1);          // the last 0.8 s: everything collapses to a point
        float in = Mth.clamp(t / 10F, 0, 1);
        double spin = t * 0.02 * (1 + charge * charge * 6);
        double orbR = (R * 1.4 * (1 - ce) + R * 0.12) * (1 - implode * implode);
        Vec3[] star = new Vec3[6];
        for (int k = 0; k < 6; k++) {
            double a = spin + Math.PI * 2 * k / 6;
            star[k] = A.add(Math.cos(a) * orbR, -4 - R * 0.1 + Math.sin(t * 0.07 + k) * 2.5 * (1 - charge), Math.sin(a) * orbR);
        }
        if (d == null) { // glow pass
            if (t < F) {
                for (int k = 0; k < 6; k++) {
                    float sz = (1.6F + R * 0.06F) * (0.85F + 0.15F * Mth.sin(t * 0.5F + k)) * (1 - implode * 0.7F);
                    flare(ps, buf, star[k], sz, pal[k], in, time * 3 + k);
                    flare(ps, buf, star[k], sz * 0.45F, 0xFFFFFF, in * 0.9F, -time * 4);
                }
                float core = (1 + R * 0.18F * ce) * (1 - implode * 0.92F);
                flare(ps, buf, A, core * (1.1F + 0.1F * Mth.sin(t * 1.3F)), pal[0], in * (0.6F + 0.4F * charge), time * 5);
                flare(ps, buf, A, core * 0.5F, 0xFFFFFF, in, -time * 7);
                if (implode > 0) flare(ps, buf, A, 1.5F + 6 * implode, 0xFFFFFF, implode, time * 12); // the pinpoint
            }
            float bt = t - F;
            if (bt >= 0 && bt < 50) {
                float k = 1 - bt / 50F;
                flare(ps, buf, B.add(0, 2, 0), R * 2.8F * k + 6, 0xFFFFFF, k, time);
                flare(ps, buf, B.add(0, 2, 0), R * 3.6F * k + 8, pal[0], k * 0.8F, -time);
                for (int c = 0; c < 6; c++) {
                    double a = Math.PI * 2 * c / 6 + bt * 0.03;
                    double rr = R * (0.4 + 3.2 * easeOut(bt / 50F));
                    flare(ps, buf, B.add(Math.cos(a) * rr, 3 + bt * 0.2, Math.sin(a) * rr), R * 0.35F * k + 2, pal[c], k, time * 2);
                }
            }
            if (bt >= 0 && (f.style() & PowerNet.FULL_NUKE) != 0) cloudGlow(ps, buf, B, R, bt);
            return;
        }
        if (t > F + 120) return;
        // pillar of light from the caster into the sky
        if (t < 44) {
            float k = easeOut(t / 12F), pa = t < 30 ? 1 : (44 - t) / 14F;
            d.color(pal[0]);
            d.beam(C.add(0, 0.2, 0), new Vec3(C.x, C.y + (A.y + 10 - C.y) * k, C.z), 0.55, pa, time);
        }
        PDraw.P core = new PDraw.P(A, PDraw.UP);
        if (t < F) {
            float al = in * (1 - implode);
            for (int k = 0; k < 6; k++) {
                d.color(pal[k]);
                // each star: two gyroscope rings and a beam to the core
                for (int g = 0; g < 2; g++) {
                    Vec3 nrm = new Vec3(Math.sin(time * (2 + g) + k), Math.cos(time * (1.5 + g * 0.7) + k * 2), Math.sin(time + g + k));
                    d.ring(new PDraw.P(star[k], nrm.normalize()), 1.1 + R * 0.04, 0.05 + R * 0.002, al * 0.8F);
                }
                d.beam(star[k], A, 0.06 + R * 0.004, al * (0.25F + 0.6F * charge), time + k);
                // comet trail along its spiral
                for (int s2 = 1; s2 <= 10; s2++) {
                    double a = spin - s2 * 0.06 + Math.PI * 2 * k / 6;
                    double r2 = orbR + s2 * R * 0.012;
                    d.spark(A.add(Math.cos(a) * r2, star[k].y - A.y + s2 * 0.15, Math.sin(a) * r2), 0.25 + R * 0.01, al * (1 - s2 / 11F));
                }
            }
            // starburst and accretion disc round the core
            d.color(0xFFFFFF);
            d.rays(core, R * 0.15, R * (0.5 + charge * 1.1), 48, spin * 0.3, 0.15, 0.04 + R * 0.003, al * charge * 0.55F, 9);
            for (int k = 0; k < 4; k++) {
                d.color(pal[k]);
                d.ring(core, R * (0.18 + 0.12 * k) * ce, 0.08 + R * 0.006, al * 0.6F * charge);
            }
            d.color(pal[0]);
            d.disk(core, R * 0.6 * ce, al * 0.12F);
            // lightning threads from the ground up to the stars
            for (int k = 0; k < 12; k++) {
                float flick = Mth.sin(t * 1.7F + k * 2.3F);
                if (flick < 0.4F) continue;
                double a = k * 0.523 + time * 0.4;
                Vec3 g0 = B.add(Math.cos(a) * R * 1.1, 0.2, Math.sin(a) * R * 1.1);
                d.color(pal[k % 6]);
                d.ribbon(g0, star[k % 6], 0.05 + R * 0.003, al * charge * 0.5F * flick, 0.7F);
            }
            // the ground answers: six coloured rings closing in on the target
            PDraw.P gp = new PDraw.P(B.add(0, 0.15, 0), PDraw.UP);
            for (int k = 0; k < 6; k++) {
                d.color(pal[k]);
                d.ring(gp, R * (1.7 - 0.7 * ce) + k * (0.6 + R * 0.02), 0.12 + R * 0.006, al * 0.7F * ce);
            }
        }
        float bt = t - F;
        if (bt >= 0 && bt < 40) { // the strike
            double w = (R * 0.45 + 1.5) * Math.min(1, bt / 3) * (1 - Math.pow(bt / 40, 2));
            if (six) d.braid(A.add(0, 8, 0), B, w * 1.2, 63, 1, time, 1);
            d.colossal(A.add(0, 8, 0), B, six ? w * 0.45 : w, 1, time, pal[0], 0xFFFFFF);
        }
        if (bt >= 0 && bt < 120) { // shock rings in every colour, halos climbing from the blast
            for (int k = 0; k < 6; k++) {
                float kt = (bt - k * 3) / 60F;
                if (kt < 0 || kt > 1) continue;
                d.color(pal[k]);
                d.ring(new PDraw.P(B.add(0, 0.4 + k * 0.2, 0), PDraw.UP), R * (0.4 + kt * 4.2), 0.3 + R * 0.025, (1 - kt) * 0.9F);
            }
            for (int k = 0; k < 4; k++) {
                float kt = (bt - 8 - k * 10) / 70F;
                if (kt < 0 || kt > 1) continue;
                d.color(pal[(k + 1) % 6]);
                d.ring(new PDraw.P(B.add(0, 4 + kt * R * 3.2, 0), PDraw.UP), R * (0.5 + kt * 0.9), 0.25 + R * 0.015, (1 - kt) * 0.6F);
            }
        }
    }

    /** Hot glow inside the mushroom cloud: the fireball lifting off, the underside of the cap, the base of the stem. */
    private static void cloudGlow(PoseStack ps, MultiBufferSource buf, Vec3 B, float R, float tt) {
        if (tt > 200) return;
        float rise = easeOut(tt / 200F);
        double h = R * 3.0 * rise;
        if (tt < 110) {
            float k = 1 - tt / 110F;
            Vec3 fc = B.add(0, Math.min(h * 0.6, tt * 0.9) + R * 0.25, 0);
            flare(ps, buf, fc, R * 1.3F * k + 2, 0xFF9A3A, k, tt * 0.02);
            flare(ps, buf, fc, R * 0.6F * k + 1, 0xFFE2A0, k, -tt * 0.03);
        }
        if (tt > 8 && tt < 190) {
            float k = Mth.clamp(1 - tt / 190F, 0, 1);
            flare(ps, buf, B.add(0, h - R * 0.1, 0), R * 1.1F * (0.4F + rise * 0.6F), 0xFF7A1A, 0.55F * k, -tt * 0.01F);
        }
        if (tt < 150) flare(ps, buf, B.add(0, R * 0.35, 0), R * 0.9F, 0xFF6A18, 0.5F * (1 - tt / 150F), 0);
    }

    // ================================================================== screen: sky darkens near a charging nuke

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || KEYED.isEmpty()) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        float dark = 0, white = 0;
        for (Inst i : KEYED.values()) {
            if (i.f.kind() != PowerNet.NUKE) continue;
            if ((i.f.style() & PowerNet.FULL_NUKE) != 0) white = Math.max(white, NukeCloud.whiteout(mc, i.f, i.age + pt - Math.max(20, i.f.extra())));
            double dist = mc.player.position().distanceTo(i.f.b());
            if (dist > 110) continue;
            float t = i.age + pt, F = Math.max(20, i.f.extra());
            float k = t < F ? Mth.clamp((t - F * 0.35F) / (F * 0.65F), 0, 1) : Mth.clamp(1 - (t - F) / 8F, 0, 1);
            dark = Math.max(dark, k * (float) (1 - dist / 110 * 0.6));
        }
        if (white > 0.01F) {
            GuiGraphics wg = e.getGuiGraphics();
            wg.fill(0, 0, wg.guiWidth(), wg.guiHeight(), ((int) (white * 255) << 24) | 0xFFF8EC);
        }
        if (dark <= 0.01F) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        g.fill(0, 0, w, h, ((int) (dark * 95) << 24) | 0x12041E);
        int steps = 8;
        for (int s = 0; s < steps; s++) {
            int in = 50 * s / steps, th = Math.max(1, 50 / steps);
            int col = ((int) (dark * 120 * (steps - s) / steps) << 24) | 0x1A0630;
            g.fill(in, in, w - in, in + th, col);
            g.fill(in, h - in - th, w - in, h - in, col);
            g.fill(in, in + th, in + th, h - in - th, col);
            g.fill(w - in - th, in + th, w - in, h - in - th, col);
        }
    }

    private PowerFxClient() {}
}
