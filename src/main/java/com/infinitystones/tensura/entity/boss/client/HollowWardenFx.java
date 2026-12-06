package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.HollowWardenEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

/**
 * World-space effects of the Hollow Warden, drawn with additive geometry (RenderType.lightning):
 * danger zones while it winds up, shockwaves, light pillars, the slit beam, the time clock in the sky,
 * space rifts and a sky/fog tint for big blows. Driven by the client attack timeline in HollowWardenModel.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class HollowWardenFx {

    private HollowWardenFx() {}

    // ------------------------------------------------------------------ sky / fog tint
    private static int tintColor;
    private static float tintPeak;
    private static long tintStart, tintEnd;

    static void tint(int rgb, float amount, int ticks) {
        long now = gameTime();
        tintColor = rgb;
        tintPeak = amount;
        tintStart = now;
        tintEnd = now + ticks;
    }

    private static long gameTime() {
        var mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    private static float tintNow(float partial) {
        long now = gameTime();
        if (now >= tintEnd) return 0F;
        float t = (now - tintStart + partial) / Math.max(1F, tintEnd - tintStart);
        float in = Math.min(1F, t * 6F), out = 1F - Math.max(0F, (t - 0.5F) * 2F);
        return tintPeak * Math.min(in, out);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        float k = tintNow((float) e.getPartialTick());
        if (k <= 0F) return;
        float r = ((tintColor >> 16) & 255) / 255F, g = ((tintColor >> 8) & 255) / 255F, b = (tintColor & 255) / 255F;
        e.setRed(Mth.lerp(k, e.getRed(), r * 0.55F));
        e.setGreen(Mth.lerp(k, e.getGreen(), g * 0.55F));
        e.setBlue(Mth.lerp(k, e.getBlue(), b * 0.55F));
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog e) {
        float k = tintNow((float) e.getPartialTick());
        if (k <= 0F) return;
        e.setFarPlaneDistance(Mth.lerp(k, e.getFarPlaneDistance(), 48F));
        e.setNearPlaneDistance(Mth.lerp(k, e.getNearPlaneDistance(), 4F));
        e.setCanceled(true);
    }

    // ------------------------------------------------------------------ main entry (renderer, pose at entity feet)
    static void render(HollowWardenEntity e, float partial, PoseStack pose, MultiBufferSource buffers) {
        HollowWardenModel.Track tr = HollowWardenModel.track(e.getId());
        if (tr == null) return;
        float t = e.tickCount + partial;
        VertexConsumer vc = buffers.getBuffer(com.infinitystones.tensura.skill.ability.extra.fx.FxRT.GLOW);
        Matrix4f m = pose.last().pose();

        if (tr.atk != HollowWardenEntity.ATK_NONE) {
            float w = Mth.clamp((t - tr.start) / HollowWardenEntity.windupTicks(tr.atk), 0F, 1F);
            telegraph(e, tr.atk, w, t, m, vc);
        }
        if (tr.last != HollowWardenEntity.ATK_NONE) {
            float s = t - tr.strikeStart;
            if (!tr.fxFired && s >= 0F) {
                tr.fxFired = true;
                onStrike(e, tr.last);
            }
            strike(e, tr, tr.last, s, t, m, vc);
        }
        if (e.isTransitioning()) transition(t - tr.transStart, t, m, vc);
        if (e.isDeadOrDying()) death(e.deathTime + partial, t, m, vc);
        if (e.introLeft() > 0) intro(HollowWardenEntity.INTRO_TICKS - e.introLeft() + partial, t, m, vc);
        if (e.getPhase() == HollowWardenEntity.PHASE_2 && !e.isDeadOrDying() && !e.isTransitioning()) gemMotes(e, t, m, vc);
        if (tr.crackAt > -1000) cracks(t - tr.crackAt, tr.crackColor, tr.crackR, e.getId(), m, vc);
        if (!e.isDeadOrDying()) HollowWardenDomains.render(e, tr, t, m, vc, buffers);   // last: it may switch buffers
    }

    private static void onStrike(HollowWardenEntity e, int atk) {
        var p = Minecraft.getInstance().player;
        if (p == null || p.distanceTo(e) > 48F) return;
        int c = HollowWardenEntity.gemColor(atk);
        HollowWardenModel.Track tr = HollowWardenModel.track(e.getId());
        if (tr != null && (atk == HollowWardenEntity.ATK_GRASP || atk == HollowWardenEntity.ATK_PILLAR_SMASH
                || atk == HollowWardenEntity.ATK_COLLAPSE_STEP || atk == HollowWardenEntity.ATK_LAMENT || atk == HollowWardenEntity.ATK_SHATTER_LAMENT)) {
            tr.crackAt = e.tickCount;
            tr.crackColor = c;
            tr.crackR = Math.max(6F, HollowWardenEntity.telegraphRadius(atk));
        }
        com.infinitystones.tensura.fx.GameFeel.triggerFlash(c, 6);
        switch (atk) {
            case HollowWardenEntity.ATK_PILLAR_SMASH, HollowWardenEntity.ATK_SHATTER_LAMENT,
                 HollowWardenEntity.ATK_UNMAKING_GAZE -> tint(c, 0.75F, 50);
            case HollowWardenEntity.ATK_LAMENT, HollowWardenEntity.ATK_RENDING_GRASP -> tint(c, 0.5F, 30);
            default -> tint(c, 0.25F, 14);
        }
    }

    // ------------------------------------------------------------------ wind-up: show the danger before it lands
    private static void telegraph(HollowWardenEntity e, int atk, float w, float t, Matrix4f m, VertexConsumer vc) {
        int c = HollowWardenEntity.gemColor(atk);
        float r = HollowWardenEntity.telegraphRadius(atk);
        float pulse = 0.6F + 0.4F * Mth.sin(t * (0.6F + w * 1.4F));
        if (r > 0F) {
            ring(m, vc, 0.06F, r - 0.25F, r, c, (int) (200 * pulse));                    // the edge of the zone
            ring(m, vc, 0.05F, 0F, r * w, c, (int) (55 * pulse));                         // filling as it charges
            ring(m, vc, 0.07F, r * w - 0.35F, r * w, 0xFFFFFF, (int) (160 * pulse));      // the charge front
        }
        switch (atk) {
            case HollowWardenEntity.ATK_GAZE, HollowWardenEntity.ATK_UNMAKING_GAZE -> {
                // a thin aiming line flickers out of the slit
                Vec3 dir = Vec3.directionFromRotation(e.getXRot(), e.getYHeadRot());
                float a = (Mth.sin(t * 2.3F) > -0.3F ? 1F : 0.2F) * w;
                beam(e, m, vc, dir, 0.06F, c, (int) (220 * a), 0F, 40F);
            }
            case HollowWardenEntity.ATK_SHATTER_LAMENT -> clock(m, vc, t, w * 0.6F, c);
            case HollowWardenEntity.ATK_ECHO_STEP, HollowWardenEntity.ATK_COLLAPSE_STEP -> rift(m, vc, w * 0.6F, t, c);
            case HollowWardenEntity.ATK_RENDING_GRASP -> {
                for (int k = 0; k < 3; k++) {
                    float rr = 12F * (1F - ((w + k / 3F) % 1F));
                    ring(m, vc, 0.5F + k, rr - 0.3F, rr, c, (int) (150 * w));
                }
            }
            default -> { }
        }
        // the core flares while the stone residue gathers
        orb(m, vc, 0F, 7.5F, 0F, 0.6F + w * 1.4F, c, (int) (90 + 120 * w));
        helix(t, w, c, m, vc);
    }

    // ------------------------------------------------------------------ the blow
    private static void strike(HollowWardenEntity e, HollowWardenModel.Track tr, int atk, float s, float t, Matrix4f m, VertexConsumer vc) {
        int c = HollowWardenEntity.gemColor(atk);
        switch (atk) {
            case HollowWardenEntity.ATK_GRASP -> shock(m, vc, s, 7F, c);
            case HollowWardenEntity.ATK_PILLAR_SMASH -> {
                for (int k = 0; k < 3; k++) shock(m, vc, s - k * 9, 10F + k * 3, c);
                pillars(m, vc, s, 6, 9F, c, t);
            }
            case HollowWardenEntity.ATK_LAMENT -> {
                for (int k = 0; k < 4; k++) {
                    float sk = s - k * 2;
                    if (sk < 0 || sk > 18) continue;
                    float rr = 3F + sk * 1.2F;
                    ring(m, vc, 1F + k * 2.2F, rr - 0.5F, rr, c, (int) (200 * (1 - sk / 18F)));
                }
                pillars(m, vc, s, 8, 7F, c, t);
            }
            case HollowWardenEntity.ATK_SHATTER_LAMENT -> {
                float a = s < 34 ? 1F : 1F - (s - 34) / 10F;
                clock(m, vc, t, 0.6F + 0.4F * Math.min(1F, s / 4F), c);
                if (a < 1F) clock(m, vc, t, a, c);
                shock(m, vc, s, 24F, c);
            }
            case HollowWardenEntity.ATK_ECHO_STEP, HollowWardenEntity.ATK_COLLAPSE_STEP -> {
                float local = s % 10F;
                if (local < 8F) rift(m, vc, 1F - local / 8F, t, c);
                if (s >= (atk == HollowWardenEntity.ATK_COLLAPSE_STEP ? 23 : 3)) shock(m, vc, s - (atk == HollowWardenEntity.ATK_COLLAPSE_STEP ? 23 : 3), 5F, c);
            }
            case HollowWardenEntity.ATK_GAZE, HollowWardenEntity.ATK_UNMAKING_GAZE -> {
                int dur = atk == HollowWardenEntity.ATK_UNMAKING_GAZE ? HollowWardenEntity.GAZE_TICKS : HollowWardenEntity.GAZE_TICKS / 2;
                if (s <= dur + 3) {
                    float yaw = HollowWardenEntity.gazeYaw(tr.beamYaw, atk, s);
                    Vec3 dir = Vec3.directionFromRotation(tr.beamPitch, yaw);
                    float a = s > dur ? 1F - (s - dur) / 3F : 1F;
                    float flick = 0.85F + 0.15F * Mth.sin(t * 4.1F);
                    beam(e, m, vc, dir, 1.3F, c, (int) (110 * a * flick), 0F, 40F);
                    beam(e, m, vc, dir, 0.45F, 0xFFE0D0, (int) (230 * a * flick), 0F, 40F);
                    orb(m, vc, 0F, 11.8F, 0F, 1.6F, c, (int) (200 * a));
                }
            }
            case HollowWardenEntity.ATK_RENDING_GRASP -> {
                for (int k = 0; k < 4; k++) {
                    float sk = s - k * 2;
                    if (sk < 0 || sk > 12) continue;
                    float rr = 12F * (1F - sk / 12F);
                    ring(m, vc, 0.4F + k * 1.5F, Math.max(0F, rr - 0.6F), rr, c, (int) (200 * (sk / 12F)));
                }
                if (s > 10 && s < 22) orb(m, vc, 0F, 7.5F, 0F, 2.5F * (1F - (s - 10) / 12F), c, 220);
            }
            default -> { }
        }
    }

    private static final int[] GEMS = {0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};

    /** Phase break: the six stones leave the core one by one, orbit wider and wider with trails, then slam back. */
    private static void transition(float k, float t, Matrix4f m, VertexConsumer vc) {
        float core = 7.5F;
        float out = k < 24F ? 0F : (k < 90F ? Math.min(1F, (k - 24F) / 50F) : Math.max(0F, 1F - (k - 90F) / 14F));
        for (int g = 0; g < 6; g++) {
            float born = k - (24F + g * 10F);
            if (born < 0F) continue;
            float tear = Math.min(1F, born / 8F);
            for (int tr = 0; tr < 8; tr++) {                         // the stone and its trail
                float tt = t - tr * 0.8F;
                float a = tt * 0.09F + g * Mth.TWO_PI / 6F;
                float r = (1.5F + 7.5F * out) * tear;
                float x = Mth.cos(a) * r, z = Mth.sin(a) * r, y = core + 1.5F * out + Mth.sin(tt * 0.12F + g) * 2F * out;
                orb(m, vc, x, y, z, (tr == 0 ? 0.7F : 0.45F) * (1F - tr / 9F), tr == 0 ? 0xFFFFFF : GEMS[g], (int) (230 * (1F - tr / 8F)));
                if (tr == 0) {
                    orb(m, vc, x, y, z, 1.4F, GEMS[g], 90);
                    pillar(m, vc, x, z, 0.12F, 50F, GEMS[g], (int) (120 * out));
                }
            }
            if (born < 4F) orb(m, vc, 0F, core, 0F, 3.5F * (1F - born / 4F), GEMS[g], 220);   // the tear-out flash
        }
        ring(m, vc, 0.1F, 0F, 9F * out + 2F, 0x0A0612, (int) (200 * Math.max(out, 0.3F)));
        ring(m, vc, 0.12F, 9F * out + 1.5F, 9F * out + 2F, 0xC4956A, 180);
        if (k > 88F && k < 108F) {                                  // converging: beams from each stone into the core
            float c = (k - 88F) / 20F;
            for (int g = 0; g < 6; g++) {
                float a = t * 0.09F + g * Mth.TWO_PI / 6F, r = 9F * (1F - c);
                float x = Mth.cos(a) * r, z = Mth.sin(a) * r;
                quad(m, vc, new float[]{x, core - 0.15F, z}, new float[]{x, core + 0.15F, z}, new float[]{0, core + 0.15F, 0}, new float[]{0, core - 0.15F, 0}, GEMS[g], 220, 220);
            }
            orb(m, vc, 0F, core, 0F, 1F + 2F * c, 0xFFFFFF, (int) (150 + 100 * c));
        }
        if (k >= 108F) {
            float s = k - 108F;
            shock(m, vc, s, 26F, 0xFFFFFF);
            for (int g = 0; g < 6; g++) shock(m, vc, s - g * 0.8F, 14F + g * 2.5F, GEMS[g]);
            pillar(m, vc, 0F, 0F, 2.5F * Math.max(0F, 1F - s / 12F), 90F, 0xFFFFFF, 230);
        }
    }

    /** Death: the stones tear out as beams into the sky, a dark vortex, the implosion, the white detonation. */
    private static void death(float d, float t, Matrix4f m, VertexConsumer vc) {
        float core = 7.5F;
        for (int g = 0; g < 6; g++) {
            float s = d - (10F + g * 12F);
            if (s < 0F) continue;
            float a = g * Mth.TWO_PI / 6F + 0.3F;
            float fly = Math.min(1F, s / 30F);
            float x = Mth.cos(a) * (2F + 10F * fly), z = Mth.sin(a) * (2F + 10F * fly), y = core + 22F * fly * fly;
            if (fly < 1F) {
                quad(m, vc, new float[]{0, core - 0.12F, 0}, new float[]{0, core + 0.12F, 0}, new float[]{x, y + 0.12F, z}, new float[]{x, y - 0.12F, z}, GEMS[g], (int) (220 * (1F - fly)), 200);
                orb(m, vc, x, y, z, 0.8F, 0xFFFFFF, 240);
                orb(m, vc, x, y, z, 1.8F, GEMS[g], 120);
            }
            if (s < 5F) orb(m, vc, 0F, core, 0F, 4F * (1F - s / 5F), GEMS[g], 230);
            if (s < 10F) pillar(m, vc, 0F, 0F, 0.6F * (1F - s / 10F), 80F, GEMS[g], 200);
        }
        if (d > 20F && d < 172F) {                                  // a slow black vortex on the ground
            float a = Math.min(1F, (d - 20F) / 30F);
            for (int k = 0; k < 5; k++) {
                float r = 3F + k * 3F + Mth.sin(t * 0.05F + k) * 0.6F;
                ring(m, vc, 0.08F + k * 0.01F, r - 0.6F, r, k % 2 == 0 ? 0x0A0410 : 0x3A1030, (int) (190 * a));
            }
        }
        if (d > 140F && d < 172F) {                                 // implosion: rings collapsing into the heart
            float c = (d - 140F) / 32F;
            for (int k = 0; k < 4; k++) {
                float r = 18F * (1F - ((c * 2F + k * 0.25F) % 1F));
                ring(m, vc, core + (k - 1.5F) * 1.5F, r - 0.3F, r, 0xFFFFFF, (int) (200 * c));
            }
            orb(m, vc, 0F, core, 0F, 0.4F + 2.2F * c, 0x000000, 255);
            orb(m, vc, 0F, core, 0F, 0.6F + 2.6F * c, 0xFFE0C0, (int) (120 + 120 * c));
        }
        if (d >= 172F) {                                            // detonation
            float s = d - 172F;
            orb(m, vc, 0F, core, 0F, 2F + s * 2.2F, 0xFFFFFF, (int) (255 * Math.max(0F, 1F - s / 10F)));
            shock(m, vc, s, 40F, 0xFFFFFF);
            for (int g = 0; g < 6; g++) shock(m, vc, s - 1F - g, 18F + g * 4F, GEMS[g]);
            pillar(m, vc, 0F, 0F, 3F * Math.max(0F, 1F - s / 14F), 120F, 0xFFFFFF, 240);
            if (s > 4F) pillar(m, vc, 0F, 0F, 0.5F, 60F, 0xFFD890, (int) (160 * Math.max(0F, 1F - (s - 4F) / 24F)));
        }
    }

    /** Two strands of light spiralling in from the ground and sucked into the core while it charges. */
    private static void helix(float t, float w, int c, Matrix4f m, VertexConsumer vc) {
        int n = 18;
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < n; i++) {
                float u = ((i / (float) n) + t * 0.035F * (1F + w * 2F)) % 1F;   // 0 = far/low, 1 = in the core
                float r = 7F * (1F - u) * (1F - u) + 0.3F;
                float ang = u * 9F + s * Mth.PI + t * 0.08F;
                float y = 0.3F + u * 7.2F;
                int al = (int) (220 * w * Math.min(1F, u * 4F));
                orb(m, vc, Mth.cos(ang) * r, y, Mth.sin(ang) * r, 0.18F + 0.25F * u, i % 3 == 0 ? 0xFFFFFF : c, al);
            }
        }
    }

    /** Glowing cracks left in the ground by a slam, cooling over three seconds. */
    static void cracks(float age, int c, float rMax, int seed, Matrix4f m, VertexConsumer vc) {
        if (age < 0F || age > 60F) return;
        float grow = Math.min(1F, age / 5F);
        int al = (int) (230 * (1F - age / 60F));
        int hot = age < 15F ? 0xFFFFFF : c;
        for (int k = 0; k < 11; k++) {
            float ang = k * Mth.TWO_PI / 11F + rand(seed + k) * 0.5F;
            float x = 0F, z = 0F, len = rMax * (0.55F + 0.45F * rand(seed * 3 + k)) * grow;
            int segs = 7;
            for (int i = 0; i < segs; i++) {
                float a2 = ang + (rand(seed + k * 17 + i) - 0.5F) * 0.9F;
                float step = len / segs;
                float nx = x + Mth.cos(a2) * step, nz = z + Mth.sin(a2) * step;
                float w = 0.32F * (1F - i / (float) segs) + 0.06F;
                float px = -Mth.sin(a2) * w, pz = Mth.cos(a2) * w;
                quad(m, vc, new float[]{x - px, 0.08F, z - pz}, new float[]{x + px, 0.08F, z + pz},
                        new float[]{nx + px, 0.08F, nz + pz}, new float[]{nx - px, 0.08F, nz - pz}, i < 2 ? hot : c, al, (int) (al * 0.8F));
                x = nx;
                z = nz;
            }
        }
        ring(m, vc, 0.09F, 0F, 2.2F * grow, hot, al / 2);
    }

    private static float rand(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff;
    }

    /** Phase 2: the six ghost stones orbit the core, tied to it by flickering arcs. */
    private static void gemMotes(HollowWardenEntity e, float t, Matrix4f m, VertexConsumer vc) {
        for (int k = 0; k < 6; k++) {
            int c = HollowWardenEntity.gemColor(new int[]{HollowWardenEntity.ATK_GRASP, HollowWardenEntity.ATK_LAMENT, HollowWardenEntity.ATK_ECHO_STEP,
                    HollowWardenEntity.ATK_GAZE, HollowWardenEntity.ATK_RENDING_GRASP, HollowWardenEntity.ATK_SHATTER_LAMENT}[k]);
            float a = t * 0.06F + k * Mth.TWO_PI / 6F;
            float r = 4.2F + Mth.sin(t * 0.09F + k) * 0.6F;
            float x = Mth.cos(a) * r, z = Mth.sin(a) * r, y = 7.5F + Mth.sin(t * 0.13F + k * 1.7F) * 2F;
            orb(m, vc, x, y, z, 0.5F, c, 230);
            orb(m, vc, x, y, z, 1.1F, c, 70);
            if (rand((int) (t / 2) + k * 7 + e.getId()) > 0.55F) {          // arc to the core, jagged
                float px = 0F, py = 7.5F, pz = 0F;
                for (int i = 1; i <= 4; i++) {
                    float u = i / 4F;
                    float j = i == 4 ? 0F : (rand((int) t + k * 31 + i) - 0.5F) * 1.2F;
                    float nx = x * u + j, ny = 7.5F + (y - 7.5F) * u + j * 0.5F, nz = z * u - j;
                    quad(m, vc, new float[]{px, py - 0.07F, pz}, new float[]{px, py + 0.07F, pz},
                            new float[]{nx, ny + 0.07F, nz}, new float[]{nx, ny - 0.07F, nz}, i % 2 == 0 ? 0xFFFFFF : c, 200, 200);
                    px = nx; py = ny; pz = nz;
                }
            }
        }
    }

    /** Entrance: the void opens, a column of light, rings climbing with it, then the roar shockwave. */
    private static void intro(float el, float t, Matrix4f m, VertexConsumer vc) {
        float open = Math.min(1F, el / 10F);
        float close = el > 66F ? 1F - (el - 66F) / 14F : 1F;
        ring(m, vc, 0.06F, 0F, 6F * open, 0x0A0612, (int) (230 * close));          // the void hole
        ring(m, vc, 0.08F, 6F * open - 0.5F, 6F * open, 0xC4956A, (int) (220 * close));
        pillar(m, vc, 0F, 0F, 2.4F * open, 70F, 0xC4956A, (int) (150 * close));
        pillar(m, vc, 0F, 0F, 0.8F * open, 90F, 0xFFFFFF, (int) (200 * close));
        for (int k = 0; k < 5; k++) {
            float y = ((el * 0.35F + k * 3F) % 15F);
            ring(m, vc, y, 3.2F - 0.2F, 3.2F + y * 0.12F, k % 2 == 0 ? 0xC4956A : 0xFFFFFF, (int) (160 * close * (1F - y / 15F)));
        }
        if (el >= 66F) {
            float s = el - 66F;
            shock(m, vc, s, 22F, 0xC4956A);
            shock(m, vc, s - 3F, 30F, 0xFFFFFF);
        }
    }

    // ------------------------------------------------------------------ primitives (additive, both windings)
    static void quad(Matrix4f m, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d, int col, int alA, int alB) {
        int r = (col >> 16) & 255, g = (col >> 8) & 255, bl = col & 255;
        vc.addVertex(m, a[0], a[1], a[2]).setColor(r, g, bl, alA);
        vc.addVertex(m, b[0], b[1], b[2]).setColor(r, g, bl, alA);
        vc.addVertex(m, c[0], c[1], c[2]).setColor(r, g, bl, alB);
        vc.addVertex(m, d[0], d[1], d[2]).setColor(r, g, bl, alB);
        vc.addVertex(m, d[0], d[1], d[2]).setColor(r, g, bl, alB);
        vc.addVertex(m, c[0], c[1], c[2]).setColor(r, g, bl, alB);
        vc.addVertex(m, b[0], b[1], b[2]).setColor(r, g, bl, alA);
        vc.addVertex(m, a[0], a[1], a[2]).setColor(r, g, bl, alA);
    }

    /** Flat annulus at height y between radii r0 and r1. */
    static void ring(Matrix4f m, VertexConsumer vc, float y, float r0, float r1, int col, int alpha) {
        if (r1 <= 0F || alpha <= 2) return;
        r0 = Math.max(0F, r0);
        int seg = Math.max(24, (int) (r1 * 6));
        alpha = Mth.clamp(alpha, 0, 255);
        for (int i = 0; i < seg; i++) {
            float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(m, vc, new float[]{c0 * r1, y, s0 * r1}, new float[]{c1 * r1, y, s1 * r1},
                    new float[]{c1 * r0, y, s1 * r0}, new float[]{c0 * r0, y, s0 * r0}, col, alpha, alpha);
        }
    }

    /** Expanding ground shockwave that fades as it grows (s = ticks since it fired). */
    static void shock(Matrix4f m, VertexConsumer vc, float s, float rMax, int col) {
        if (s < 0F || s > 12F) return;
        float k = 1F - (1F - s / 12F) * (1F - s / 12F);
        float r = rMax * k;
        int a = (int) (230 * (1F - s / 12F));
        ring(m, vc, 0.15F, r - 1.2F, r, col, a);
        ring(m, vc, 0.18F, r - 0.3F, r, 0xFFFFFF, a);
        ring(m, vc, 1.2F + s * 0.25F, r * 0.92F - 0.4F, r * 0.92F, col, a / 2);
    }

    static void pillar(Matrix4f m, VertexConsumer vc, float x, float z, float w, float h, int col, int alpha) {
        alpha = Mth.clamp(alpha, 0, 255);
        quad(m, vc, new float[]{x - w, 0, z}, new float[]{x + w, 0, z}, new float[]{x + w, h, z}, new float[]{x - w, h, z}, col, alpha, 0);
        quad(m, vc, new float[]{x, 0, z - w}, new float[]{x, 0, z + w}, new float[]{x, h, z + w}, new float[]{x, h, z - w}, col, alpha, 0);
    }

    /** Light pillars slamming down around the boss, in a slowly turning circle. */
    private static void pillars(Matrix4f m, VertexConsumer vc, float s, int n, float r, int col, float t) {
        if (s < 0F || s > 20F) return;
        float a = s < 2F ? s / 2F : 1F - (s - 2F) / 18F;
        for (int k = 0; k < n; k++) {
            float ang = k * Mth.TWO_PI / n + t * 0.02F;
            pillar(m, vc, Mth.cos(ang) * r, Mth.sin(ang) * r, 0.5F, 50F, col, (int) (200 * a));
        }
    }

    /** Small glowing star: three crossed squares. */
    static void orb(Matrix4f m, VertexConsumer vc, float x, float y, float z, float r, int col, int alpha) {
        alpha = Mth.clamp(alpha, 0, 255);
        quad(m, vc, new float[]{x - r, y - r, z}, new float[]{x + r, y - r, z}, new float[]{x + r, y + r, z}, new float[]{x - r, y + r, z}, col, alpha, alpha);
        quad(m, vc, new float[]{x, y - r, z - r}, new float[]{x, y - r, z + r}, new float[]{x, y + r, z + r}, new float[]{x, y + r, z - r}, col, alpha, alpha);
        quad(m, vc, new float[]{x - r, y, z - r}, new float[]{x + r, y, z - r}, new float[]{x + r, y, z + r}, new float[]{x - r, y, z + r}, col, alpha / 2, alpha / 2);
    }

    /** Beam out of the face slit along dir, stopped by the first solid block. */
    private static void beam(HollowWardenEntity e, Matrix4f m, VertexConsumer vc, Vec3 dir, float w, int col, int alpha, float from, float len) {
        if (alpha <= 2) return;
        Vec3 o = new Vec3(0, 11.8, 0);
        Vec3 wo = e.position().add(o);
        HitResult hit = e.level().clip(new ClipContext(wo.add(dir.scale(2)), wo.add(dir.scale(len)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
        if (hit.getType() != HitResult.Type.MISS) len = (float) hit.getLocation().distanceTo(wo);
        Vec3 a = o.add(dir.scale(from)), b = o.add(dir.scale(len));
        Vec3 up = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 p1 = dir.cross(up).normalize().scale(w), p2 = dir.cross(p1).normalize().scale(w);
        for (Vec3 p : new Vec3[]{p1, p2}) {
            quad(m, vc, f(a.subtract(p)), f(a.add(p)), f(b.add(p)), f(b.subtract(p)), col, alpha, alpha);
        }
        if (hit.getType() != HitResult.Type.MISS) orb(m, vc, (float) b.x, (float) b.y, (float) b.z, w * 2.2F, col, alpha);
    }

    private static float[] f(Vec3 v) {
        return new float[]{(float) v.x, (float) v.y, (float) v.z};
    }

    /** Time: a clock face high above the arena, its hand turning backwards. */
    private static void clock(Matrix4f m, VertexConsumer vc, float t, float a, int col) {
        if (a <= 0.01F) return;
        float y = 22F, r = 16F;
        int al = (int) (200 * a);
        ring(m, vc, y, r - 0.5F, r, col, al);
        ring(m, vc, y, r * 0.7F - 0.25F, r * 0.7F, col, al / 2);
        for (int k = 0; k < 12; k++) {
            float ang = k * Mth.TWO_PI / 12F;
            float c = Mth.cos(ang), s = Mth.sin(ang);
            float len = k % 3 == 0 ? 2.4F : 1.2F;
            quad(m, vc, new float[]{c * (r - len) - s * 0.2F, y, s * (r - len) + c * 0.2F}, new float[]{c * (r - len) + s * 0.2F, y, s * (r - len) - c * 0.2F},
                    new float[]{c * r + s * 0.2F, y, s * r - c * 0.2F}, new float[]{c * r - s * 0.2F, y, s * r + c * 0.2F}, col, al, al);
        }
        float hand = -t * 0.25F;
        float hc = Mth.cos(hand), hs = Mth.sin(hand);
        quad(m, vc, new float[]{-hs * 0.3F, y, hc * 0.3F}, new float[]{hs * 0.3F, y, -hc * 0.3F},
                new float[]{hc * r * 0.85F + hs * 0.3F, y, hs * r * 0.85F - hc * 0.3F}, new float[]{hc * r * 0.85F - hs * 0.3F, y, hs * r * 0.85F + hc * 0.3F}, 0xFFFFFF, al, al / 3);
        pillar(m, vc, 0F, 0F, 0.25F, y, col, al / 2);
    }

    /** Space: a vertical tear that opens and closes where the boss stands. */
    private static void rift(Matrix4f m, VertexConsumer vc, float a, float t, int col) {
        if (a <= 0.01F) return;
        float h = 15F, w = 0.2F + a * 2.2F;
        int al = (int) (220 * a);
        for (int k = 0; k < 2; k++) {
            float ww = k == 0 ? w : w * 0.35F;
            int cc = k == 0 ? col : 0xE8F0FF;
            float yaw = t * 0.03F;
            float cx = Mth.cos(yaw) * ww, cz = Mth.sin(yaw) * ww;
            quad(m, vc, new float[]{0, 0, 0}, new float[]{cx, h * 0.5F, cz}, new float[]{0, h, 0}, new float[]{-cx, h * 0.5F, -cz}, cc, al, al);
        }
    }
}
