package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.HollowWardenEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import static com.infinitystones.tensura.entity.boss.client.HollowWardenFx.orb;
import static com.infinitystones.tensura.entity.boss.client.HollowWardenFx.pillar;
import static com.infinitystones.tensura.entity.boss.client.HollowWardenFx.quad;
import static com.infinitystones.tensura.entity.boss.client.HollowWardenFx.ring;

/**
 * The residue of each stone turns the arena into that stone's domain while the Warden draws on it: Reality bleeds
 * red and shatters, Time lays a giant clock under the arena and stops it, Space tears a star-filled portal open
 * behind him, Mind opens an eye in the sky, Power calls lightning into the gauntlet, Soul pulls spirits out of the
 * ground and chains the players. Drawn in world space around the boss's feet (additive), plus a screen layer.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class HollowWardenDomains {

    private HollowWardenDomains() {}

    enum Stone { NONE, POWER, MIND, SPACE, REALITY, SOUL, TIME }

    static Stone stoneOf(int atk) {
        return Stone.values()[HollowWardenEntity.stone(atk)];
    }

    /** How long a domain lingers after the blow, in ticks. */
    private static float hold(Stone s) {
        return switch (s) {
            case TIME -> 70F;
            case REALITY -> 50F;
            case SPACE -> 26F;
            default -> 40F;
        };
    }

    // what the screen layer and the camera read (the strongest domain near the player this frame)
    private static Stone screenStone = Stone.NONE;
    private static float screenK, screenStrike;
    private static long screenAt;

    /** Called from HollowWardenFx.render (pose at the boss's feet, world axes). */
    static void render(HollowWardenEntity e, HollowWardenModel.Track tr, float t, Matrix4f m, VertexConsumer vc, MultiBufferSource buffers) {
        // the Tempest outlives the usual domain: the stolen storm keeps raging for ~5 s after the cast
        if (tr.atk == HollowWardenEntity.ATK_NONE && tr.last == HollowWardenEntity.ATK_TEMPEST && tr.storm < tr.strikeStart + 90F) tr.storm = tr.strikeStart + 95F;   // the wind-up keeps storm ~t+2, so compare past it
        if (tr.atk == HollowWardenEntity.ATK_TEMPEST) tr.storm = Math.max(tr.storm, t + 2F);
        if (t < tr.storm) storm(e, t, Math.min(1F, (tr.storm - t) / 15F), m, vc);
        Stone st;
        float k, w = 0F, s = -1F;
        if (tr.atk != HollowWardenEntity.ATK_NONE) {
            st = stoneOf(tr.atk);
            w = Mth.clamp((t - tr.start) / HollowWardenEntity.windupTicks(tr.atk), 0F, 1F);
            k = ease(w);
        } else if (tr.last != HollowWardenEntity.ATK_NONE) {
            st = stoneOf(tr.last);
            s = t - tr.strikeStart;
            float h = hold(st);
            if (s < 0F || s > h) return;
            w = 1F;
            k = s < h * 0.45F ? 1F : 1F - (s - h * 0.45F) / (h * 0.55F);
        } else return;
        if (st == Stone.NONE || k <= 0.01F) return;
        int c = HollowWardenEntity.gemColor(tr.atk != HollowWardenEntity.ATK_NONE ? tr.atk : tr.last);

        var mc = Minecraft.getInstance();
        Vec3 toP = mc.player == null ? new Vec3(0, 0, 1) : mc.player.position().subtract(e.position()).multiply(1, 0, 1);
        if (toP.lengthSqr() < 0.01) toP = new Vec3(0, 0, 1);
        toP = toP.normalize();
        if (mc.player != null && mc.player.distanceTo(e) < 64F && k >= screenK - 0.05F) {
            screenStone = st;
            screenK = k;
            screenStrike = s;
            screenAt = mc.level.getGameTime();
        }
        switch (st) {
            case REALITY -> reality(t, k, s, c, toP, m, vc);
            case TIME -> time(t, k, s, c, toP, m, vc);
            case SPACE -> space(t, k, s, c, toP, m, vc, buffers);
            case MIND -> mind(t, k, s, c, m, vc);
            case POWER -> power(e, t, k, s, c, m, vc);
            case SOUL -> soul(e, t, k, s, c, m, vc);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ TEMPEST: rain lashing sideways, a churning cloud ceiling
    static float stormK;
    static long stormAt;

    private static void storm(HollowWardenEntity e, float t, float k, Matrix4f m, VertexConsumer vc) {
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null && mc.player.distanceTo(e) < 64F) { stormK = k; stormAt = mc.level.getGameTime(); }
        float wind = 0.35F + 0.15F * Mth.sin(t * 0.05F);
        // the rain falls around the viewer, wherever they are looking (coordinates are relative to the boss's feet)
        var cam = mc.gameRenderer.getMainCamera().getPosition().subtract(e.position());
        float ox = (float) cam.x, oy = (float) cam.y - 8F, oz = (float) cam.z;
        for (int i = 0; i < 520; i++) {                                   // rain streaks, falling 1.8 blocks a tick
            float rx = ox + (rand(i * 3 + 1) - 0.5F) * 40F, rz = oz + (rand(i * 3 + 2) - 0.5F) * 40F;
            float y = oy + 26F - ((t * 1.8F + rand(i * 3 + 3) * 26F) % 26F);
            float x = rx + (oy + 26F - y) * wind * 0.25F;
            float len = 2.2F, wd = 0.07F, sl = len * wind * 0.25F;
            float dx = x - ox, dz = rz - oz, dl = Mth.sqrt(dx * dx + dz * dz) + 1e-4F;
            float px = -dz / dl * wd, pz = dx / dl * wd;                     // widen across the line of sight, so it never goes edge-on
            HollowWardenFx.quad(m, vc, new float[]{x - px, y, rz - pz}, new float[]{x + px, y, rz + pz},
                    new float[]{x + px + sl, y - len, rz + pz}, new float[]{x - px + sl, y - len, rz - pz},
                    0xB4CCF4, (int) (150 * k), (int) (30 * k));
        }
        for (int i = 0; i < 26; i++) {                                    // churning cloud bands overhead, lit from within
            float a0 = i * Mth.TWO_PI / 26F + t * 0.004F;
            float r0 = 6F + 22F * rand(i + 77), r1 = r0 + 6F + 6F * rand(i + 91);
            float y = 26F + 2F * rand(i + 13) + Mth.sin(t * 0.03F + i) * 0.8F;
            float a1 = a0 + 0.3F;
            int glow = rand(i + (int) (t / 3F) * 31) > 0.93F ? 0xC8E0FF : 0x2A3448;   // flickers of lightning inside
            HollowWardenFx.quad(m, vc, new float[]{Mth.cos(a0) * r0, y, Mth.sin(a0) * r0}, new float[]{Mth.cos(a1) * r0, y, Mth.sin(a1) * r0},
                    new float[]{Mth.cos(a1) * r1, y + 1F, Mth.sin(a1) * r1}, new float[]{Mth.cos(a0) * r1, y + 1F, Mth.sin(a0) * r1},
                    glow, (int) (120 * k), (int) (40 * k));
        }
    }

    // ------------------------------------------------------------------ REALITY: the world bleeds red and shatters
    private static void reality(float t, float k, float s, int c, Vec3 toP, Matrix4f m, VertexConsumer vc) {
        int a = (int) (230 * k);
        // a storm of jagged shards of broken reality orbiting him
        for (int i = 0; i < 46; i++) {
            float seed = rand(i * 7 + 1), r = 8F + 12F * rand(i * 7 + 2), y = 1F + 18F * rand(i * 7 + 3);
            float ang = seed * Mth.TWO_PI + t * (0.01F + 0.03F * rand(i * 7 + 4)) * (i % 2 == 0 ? 1 : -1);
            float x = Mth.cos(ang) * r, z = Mth.sin(ang) * r, sz = 0.6F + 1.8F * rand(i * 7 + 5);
            float spin = t * 0.08F + i;
            float[] p1 = {x + Mth.cos(spin) * sz, y + sz * 1.4F, z + Mth.sin(spin) * sz};
            float[] p2 = {x - Mth.sin(spin) * sz * 0.5F, y - sz, z + Mth.cos(spin) * sz * 0.5F};
            float[] p3 = {x - Mth.cos(spin) * sz * 0.7F, y + sz * 0.2F, z - Mth.sin(spin) * sz * 0.7F};
            boolean flick = Mth.sin(t * 1.7F + i * 3.1F) > -0.6F;
            if (!flick) continue;
            quad(m, vc, p1, p2, p3, p3, i % 5 == 0 ? 0xFFFFFF : c, a, a / 2);
        }
        // a cage of red curtains that glitch in height
        for (int i = 0; i < 28; i++) {
            float ang = i * Mth.TWO_PI / 28F + t * 0.004F;
            float h = 10F + 22F * Math.abs(Mth.sin(t * 0.21F + i * 1.3F)) * (rand(i + (int) (t / 3F)) > 0.15F ? 1F : 0.2F);
            pillar(m, vc, Mth.cos(ang) * 24F, Mth.sin(ang) * 24F, 0.9F, h * k, c, (int) (140 * k));
        }
        // inverted, stuttering rings: reality being overwritten
        for (int i = 0; i < 4; i++) {
            float rr = ((t * 0.5F + i * 6F) % 24F);
            ring(m, vc, 0.2F + i * 0.02F, 24F - rr - 0.5F, 24F - rr, i % 2 == 0 ? c : 0xFFFFFF, (int) (180 * k * (rr / 24F)));
        }
        if (s >= 0F && s < 10F) {                               // the blow: a red sphere of rupture
            float r = 4F + s * 2.6F;
            int al = (int) (220 * (1F - s / 10F));
            for (int j = -3; j <= 3; j++) {
                float yy = j / 3F;
                ring(m, vc, 7.5F + yy * r, r * Mth.sqrt(1F - yy * yy) - 0.6F, r * Mth.sqrt(1F - yy * yy), j == 0 ? 0xFFFFFF : c, al);
            }
        }
    }

    // ------------------------------------------------------------------ TIME: a clock under the arena, then it stops
    private static void time(float t, float k, float s, int c, Vec3 toP, Matrix4f m, VertexConsumer vc) {
        int a = (int) (210 * k);
        float stop = s >= 0F ? 1F : 0F;                       // after the blow the hands freeze
        float tt = s >= 0F ? t - s : t;
        float R = 22F;
        // the face: rims, minute ticks, hour blocks
        ring(m, vc, 0.12F, R - 0.8F, R, c, a);
        ring(m, vc, 0.12F, R - 1.6F, R - 1.3F, 0xFFFFFF, a / 2);
        ring(m, vc, 0.13F, R * 0.55F - 0.3F, R * 0.55F, c, a / 2);
        ring(m, vc, 0.13F, 0F, 1.2F, 0xFFFFFF, a);
        for (int i = 0; i < 60; i++) {
            float ang = i * Mth.TWO_PI / 60F;
            boolean hour = i % 5 == 0;
            float len = hour ? 3.2F : 1.1F, wdt = hour ? 0.55F : 0.12F;
            tick(m, vc, ang, R - 1.8F - len, R - 1.8F, wdt, 0.14F, hour ? 0xFFFFFF : c, hour ? a : a / 2);
        }
        // hands: spinning backwards while it charges, frozen once it lands
        float minute = -tt * 0.9F, hourHand = -tt * 0.075F;
        tick(m, vc, minute, 0F, R * 0.86F, 0.45F, 0.16F, 0xFFFFFF, a);
        tick(m, vc, hourHand, 0F, R * 0.55F, 0.8F, 0.17F, c, a);
        // a great gear standing behind him, turning (stopped after the blow)
        Vec3 side = new Vec3(-toP.z, 0, toP.x);
        Vec3 cen = toP.scale(-7.5F).add(0, 11F, 0);
        float g = tt * 0.03F;
        gear(m, vc, cen, side, 7.5F, 24, g, c, a);
        gear(m, vc, cen.add(side.scale(8.5F)).add(0, -4F, 0), side, 4F, 14, -g * 1.9F, c, a * 2 / 3);
        gear(m, vc, cen.add(side.scale(-8F)).add(0, 3F, 0), side, 3.2F, 12, -g * 2.3F, 0xFFFFFF, a / 2);
        // sand rising upward instead of falling
        for (int i = 0; i < 40; i++) {
            float ang = rand(i * 3) * Mth.TWO_PI, r = 3F + 17F * rand(i * 3 + 1);
            float y = ((rand(i * 3 + 2) * 30F + (stop > 0 ? 0F : t * 0.25F)) % 26F);
            orb(m, vc, Mth.cos(ang) * r, y, Mth.sin(ang) * r, 0.12F, i % 3 == 0 ? 0xFFFFFF : c, (int) (200 * k));
        }
        if (s >= 0F && s < 14F) {                               // the instant time stops: a white-green shell freezes
            float r = 6F + s * 2.2F;
            int al = (int) (240 * (1F - s / 14F));
            ring(m, vc, 0.3F, r - 2F, r, 0xFFFFFF, al);
            ring(m, vc, 6F, r * 0.9F - 0.5F, r * 0.9F, c, al);
            ring(m, vc, 12F, r * 0.6F - 0.5F, r * 0.6F, c, al / 2);
        }
    }

    // ------------------------------------------------------------------ SPACE: a star-filled portal tears open behind him
    private static void space(float t, float k, float s, int c, Vec3 toP, Matrix4f m, VertexConsumer vc, MultiBufferSource buffers) {
        // charge: the portal grows behind him; the blow: it collapses into a point, then a small one opens where he lands
        float open = s < 0F ? k : (s < 6F ? 1F - s / 6F : Math.max(0F, 1F - (s - 6F) / 20F) * 0.55F);
        if (open <= 0.01F) return;
        Vec3 side = new Vec3(-toP.z, 0, toP.x);
        Vec3 cen = s < 6F ? toP.scale(-6F).add(0, 8F, 0) : new Vec3(0, 8F, 0);
        float R = 8.5F * open;
        // the void inside (opaque-ish dark disc, alpha blended)
        VertexConsumer dark = buffers.getBuffer(RenderType.debugQuads());
        disc(m, dark, cen, side, R * 0.92F, 0x05030C, 235);
        VertexConsumer add = buffers.getBuffer(com.infinitystones.tensura.skill.ability.extra.fx.FxRT.GLOW);
        // stars falling into it, spiralling
        for (int i = 0; i < 70; i++) {
            float ang = rand(i * 5) * Mth.TWO_PI + t * (0.02F + 0.05F * rand(i * 5 + 1));
            float rr = R * 0.9F * ((rand(i * 5 + 2) + t * 0.004F * (1 + i % 3)) % 1F);
            Vec3 p = cen.add(side.scale(Mth.cos(ang) * rr)).add(0, Mth.sin(ang) * rr, 0).add(toP.scale(0.05));
            float tw = 0.5F + 0.5F * Mth.sin(t * 0.7F + i);
            orb(m, add, (float) p.x, (float) p.y, (float) p.z, 0.06F + 0.1F * rand(i * 5 + 3), i % 4 == 0 ? c : 0xFFFFFF, (int) (230 * tw * open));
        }
        // accretion rims spinning in opposite directions, lightning on the edge
        for (int j = 0; j < 3; j++) {
            float rr = R * (1F + j * 0.12F);
            int al = (int) ((230 - j * 60) * open);
            rim(m, add, cen, side, rr - 0.45F, rr, j == 1 ? 0xFFFFFF : c, al);
        }
        for (int i = 0; i < 10; i++) {
            float ang = i * Mth.TWO_PI / 10F + t * 0.15F * (i % 2 == 0 ? 1 : -1);
            Vec3 p0 = cen.add(side.scale(Mth.cos(ang) * R)).add(0, Mth.sin(ang) * R, 0);
            Vec3 p1 = cen.add(side.scale(Mth.cos(ang + 0.3F) * R * 1.35F)).add(0, Mth.sin(ang + 0.3F) * R * 1.35F, 0);
            if (Mth.sin(t * 2.1F + i * 5F) > 0.2F) bolt(m, add, p0, p1, 0.12F, 0xE8F0FF, (int) (220 * open), i + (int) t);
        }
        // space bending on the ground: rings pulled toward the portal
        for (int i = 0; i < 5; i++) {
            float rr = 18F - ((t * 0.6F + i * 3.6F) % 18F);
            ring(m, add, 0.1F, rr - 0.3F, rr, c, (int) (150 * open * (1F - rr / 18F)));
        }
    }

    // ------------------------------------------------------------------ MIND: an eye opens in the sky
    private static void mind(float t, float k, float s, int c, Matrix4f m, VertexConsumer vc) {
        int a = (int) (230 * k);
        float y = 24F, W = 14F, lid = 4.5F * k * (0.85F + 0.15F * Mth.sin(t * 0.3F));
        // almond outline: two arcs; iris ring; burning pupil
        int seg = 28;
        for (int i = 0; i < seg; i++) {
            float u0 = -1F + 2F * i / seg, u1 = -1F + 2F * (i + 1) / seg;
            float h0 = lid * (1F - u0 * u0), h1 = lid * (1F - u1 * u1);
            vband(m, vc, u0 * W, y + h0, u1 * W, y + h1, 0.35F, c, a);
            vband(m, vc, u0 * W, y - h0, u1 * W, y - h1, 0.35F, c, a);
        }
        float ir = Math.min(lid, 3.6F);
        rimXY(m, vc, 0F, y, ir - 0.5F, ir, c, a);
        rimXY(m, vc, 0F, y, ir * 0.45F - 0.3F, ir * 0.45F, 0xFFFFFF, a);
        orb(m, vc, 0F, y, 0F, 0.8F + 0.3F * Mth.sin(t * 0.9F), 0xFFFFFF, a);
        // a turning circle of runes around the eye
        for (int i = 0; i < 16; i++) {
            float ang = i * Mth.TWO_PI / 16F + t * 0.02F;
            float x = Mth.cos(ang) * (W + 3F), yy = y + Mth.sin(ang) * (W + 3F) * 0.55F;
            orb(m, vc, x, yy, 0F, 0.4F, i % 2 == 0 ? c : 0xFFFFFF, a / 2);
        }
        // psychic waves rolling outward at several heights
        for (int i = 0; i < 6; i++) {
            float rr = (t * 0.8F + i * 5F) % 30F;
            ring(m, vc, 2F + (i % 3) * 5F, rr - 0.5F, rr, c, (int) (190 * k * (1F - rr / 30F)));
        }
        // threads from the eye down to the ground: puppet strings
        for (int i = 0; i < 8; i++) {
            float ang = i * Mth.TWO_PI / 8F + t * 0.01F;
            float x = Mth.cos(ang) * 16F, z = Mth.sin(ang) * 16F;
            quad(m, vc, new float[]{-0.05F, y, 0}, new float[]{0.05F, y, 0}, new float[]{x + 0.05F, 0, z}, new float[]{x - 0.05F, 0, z}, c, a / 2, a / 5);
        }
    }

    // ------------------------------------------------------------------ POWER: lightning into the gauntlet, a dome of force
    private static void power(HollowWardenEntity e, float t, float k, float s, int c, Matrix4f m, VertexConsumer vc) {
        int a = (int) (230 * k);
        // rune circle on the ground: rings and six spokes, turning
        ring(m, vc, 0.1F, 11F, 11.6F, c, a);
        ring(m, vc, 0.1F, 7F, 7.3F, 0xFFFFFF, a / 2);
        for (int i = 0; i < 6; i++) tick(m, vc, i * Mth.TWO_PI / 6F + t * 0.03F, 2F, 11F, 0.35F, 0.11F, c, a);
        for (int i = 0; i < 12; i++) orb(m, vc, Mth.cos(i * Mth.TWO_PI / 12F - t * 0.05F) * 9.2F, 0.4F, Mth.sin(i * Mth.TWO_PI / 12F - t * 0.05F) * 9.2F, 0.35F, 0xFFFFFF, a);
        // lightning from the ground into the raised gauntlet (right hand ~ 13 high while charging)
        float yaw = (180F - e.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 hand = new Vec3(-3F, 13F, 0).yRot(yaw);
        if (s < 0F) {
            for (int i = 0; i < 6; i++) {
                if (Mth.sin(t * 3.1F + i * 2.3F) < 0F) continue;
                float ang = rand(i + (int) (t / 2F) * 13) * Mth.TWO_PI;
                Vec3 g = new Vec3(Mth.cos(ang) * 11F, 0, Mth.sin(ang) * 11F);
                bolt(m, vc, g, hand, 0.16F, i % 2 == 0 ? c : 0xFFFFFF, a, i * 31 + (int) t);
            }
            orb(m, vc, (float) hand.x, (float) hand.y, (float) hand.z, 1F + k * 1.5F, c, a);
        }
        Vec3 vel = e.position().subtract(e.xo, e.yo, e.zo).multiply(1, 0, 1);
        if (s >= 0F && s < 8F && vel.lengthSqr() > 0.04) {    // the dash: purple speed streaks trailing behind him
            Vec3 back = vel.normalize().scale(-1);
            float len = (float) vel.length() * 5F;
            for (int i = 0; i < 14; i++) {
                float y = 1F + 13F * rand(i * 3), off = (rand(i * 3 + 1) - 0.5F) * 5F;
                Vec3 sd = new Vec3(-back.z, 0, back.x).scale(off);
                Vec3 p0 = sd.add(0, y, 0), p1 = p0.add(back.scale(len * (0.6F + rand(i * 3 + 2))));
                quad(m, vc, new float[]{(float) p0.x, (float) p0.y - 0.15F, (float) p0.z}, new float[]{(float) p0.x, (float) p0.y + 0.15F, (float) p0.z},
                        new float[]{(float) p1.x, (float) p1.y + 0.02F, (float) p1.z}, new float[]{(float) p1.x, (float) p1.y - 0.02F, (float) p1.z},
                        i % 3 == 0 ? 0xFFFFFF : c, 220, 0);
            }
        }
        if (s >= 0F && s < 16F) {                               // the dome of force
            float r = 3F + s * 1.6F;
            int al = (int) (230 * (1F - s / 16F));
            for (int j = 0; j <= 5; j++) {
                float yy = j / 5F;
                ring(m, vc, yy * r, r * Mth.sqrt(1F - yy * yy) - 0.7F, r * Mth.sqrt(1F - yy * yy), j == 0 ? 0xFFFFFF : c, al);
            }
        }
    }

    // ------------------------------------------------------------------ SOUL: spirits torn from the ground, chains on the players
    private static void soul(HollowWardenEntity e, float t, float k, float s, int c, Matrix4f m, VertexConsumer vc) {
        int a = (int) (220 * k);
        float yaw = (180F - e.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 hand = new Vec3(-3F, 8F, -2F).yRot(yaw);
        for (int i = 0; i < 26; i++) {                            // souls spiralling up into his hand, with trails
            float ph = (rand(i * 3) + t * 0.012F) % 1F;
            float ang = rand(i * 3 + 1) * Mth.TWO_PI + ph * 5F;
            float r = 16F * (1F - ph);
            Vec3 p = new Vec3(Mth.cos(ang) * r, ph * (float) hand.y + Mth.sin(ph * 9F) * 1.5F, Mth.sin(ang) * r).lerp(hand, ph * ph);
            for (int j = 0; j < 4; j++) {
                float pj = Math.max(0F, ph - j * 0.02F), aj = ang - j * 0.1F, rj = 16F * (1F - pj);
                Vec3 q = new Vec3(Mth.cos(aj) * rj, pj * (float) hand.y, Mth.sin(aj) * rj).lerp(hand, pj * pj);
                orb(m, vc, (float) q.x, (float) q.y, (float) q.z, 0.35F - j * 0.07F, j == 0 ? 0xFFF0D8 : c, a / (j + 1));
            }
        }
        // soul flames on a ring
        for (int i = 0; i < 18; i++) {
            float ang = i * Mth.TWO_PI / 18F;
            float h = 3F + 4F * Math.abs(Mth.sin(t * 0.3F + i));
            pillar(m, vc, Mth.cos(ang) * 15F, Mth.sin(ang) * 15F, 0.6F, h, c, a);
        }
        // chains of soul to every nearby player
        var mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (var p : mc.level.players()) {
                if (p.distanceTo(e) > 30F) continue;
                Vec3 to = p.position().add(0, 1.2, 0).subtract(e.position());
                chain(m, vc, new Vec3(0, 7.5, 0), to, c, a, t);
            }
        }
    }

    // ------------------------------------------------------------------ screen layer + camera
    @SubscribeEvent
    public static void screen(RenderGuiEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float t = mc.level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (mc.level.getGameTime() - stormAt <= 2 && stormK > 0.01F) {     // the storm: dark, cold, torn by flashes
            g.fill(0, 0, w, h, ((int) (95 * stormK) << 24) | 0x0A1020);
            vignette(g, w, h, 0x050810, stormK * 0.8F);
            int slot = (int) (t / 2F);
            if (rand(slot * 13) > 0.94F) g.fill(0, 0, w, h, ((int) (150 * stormK * rand(slot)) << 24) | 0xDCE8FF);
        }
        if (screenStone == Stone.NONE || mc.level.getGameTime() - screenAt > 2) { screenStone = Stone.NONE; screenK = 0F; return; }
        float k = screenK;
        switch (screenStone) {
            case REALITY -> {
                vignette(g, w, h, 0xFF1010, k * 0.75F);
                g.fill(0, 0, w, h, ((int) (60 * k) << 24) | 0x600000);
                for (int i = 0; i < 9; i++) {                    // glitch bars, chromatic split
                    if (rand(i + (int) (t / 2F) * 17) > 0.55F) continue;
                    int y = (int) (rand(i * 3 + (int) t) * h), bh = 1 + (int) (rand(i * 5 + (int) t) * 6);
                    int off = (int) ((rand(i * 7 + (int) t) - 0.5F) * 30);
                    g.fill(off, y, w + off, y + bh, ((int) (110 * k) << 24) | (i % 2 == 0 ? 0xFF2020 : 0x20FFFF));
                }
            }
            case TIME -> {
                vignette(g, w, h, 0x40FF70, k * 0.55F);
                if (screenStrike >= 0F) g.fill(0, 0, w, h, ((int) (70 * k) << 24) | 0x9AA89E);   // the world drained of colour
            }
            case SPACE -> vignette(g, w, h, 0x3C8CFF, k * 0.6F);
            case MIND -> vignette(g, w, h, 0xFFD040, k * 0.5F);
            case POWER -> vignette(g, w, h, 0xA040FF, k * 0.55F);
            case SOUL -> {
                float beat = Math.max(0F, Mth.sin(t * 0.55F));
                vignette(g, w, h, 0xFF6A10, k * (0.45F + 0.3F * beat * beat * beat));
            }
            default -> { }
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (screenStone == Stone.NONE || screenK <= 0.01F) return;
        float t = (float) (Minecraft.getInstance().level.getGameTime() + e.getPartialTick());
        if (screenStone == Stone.MIND) e.setRoll(e.getRoll() + Mth.sin(t * 0.13F) * 5F * screenK);        // the mind sways
        if (screenStone == Stone.REALITY && screenStrike >= 0F && screenStrike < 12F) e.setRoll(e.getRoll() + (rand((int) t) - 0.5F) * 6F * screenK);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (screenStone == Stone.SPACE && screenK > 0.01F) e.setFOV(e.getFOV() * (1F + 0.12F * screenK));       // space stretches
        if (screenStone == Stone.TIME && screenStrike >= 0F) e.setFOV(e.getFOV() * (1F - 0.06F * screenK));
    }

    private static void vignette(GuiGraphics g, int w, int h, int col, float k) {
        if (k <= 0.01F) return;
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            int a = (int) (k * 150 * (1F - i / (float) steps) * (1F - i / (float) steps));
            int c = (a << 24) | col;
            int d = i * Math.max(2, Math.min(w, h) / 40);
            g.fill(0, d, w, d + Math.max(2, Math.min(w, h) / 40), c);
            g.fill(0, h - d - Math.max(2, Math.min(w, h) / 40), w, h - d, c);
            g.fill(d, 0, d + Math.max(2, Math.min(w, h) / 40), h, c);
            g.fill(w - d - Math.max(2, Math.min(w, h) / 40), 0, w - d, h, c);
        }
    }

    // ------------------------------------------------------------------ primitives
    private static float ease(float x) {
        return x * x * (3F - 2F * x);
    }

    static float rand(int n) {
        int h = n * 374761393 + 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }

    /** Flat radial bar on the ground from r0 to r1 at angle ang. */
    private static void tick(Matrix4f m, VertexConsumer vc, float ang, float r0, float r1, float wdt, float y, int col, int a) {
        float c = Mth.cos(ang), s = Mth.sin(ang), px = -s * wdt * 0.5F, pz = c * wdt * 0.5F;
        quad(m, vc, new float[]{c * r0 + px, y, s * r0 + pz}, new float[]{c * r1 + px, y, s * r1 + pz},
                new float[]{c * r1 - px, y, s * r1 - pz}, new float[]{c * r0 - px, y, s * r0 - pz}, col, a, a);
    }

    /** Toothed ring standing in the vertical plane spanned by 'side' and up, centred at cen. */
    private static void gear(Matrix4f m, VertexConsumer vc, Vec3 cen, Vec3 side, float r, int teeth, float rot, int col, int a) {
        rim(m, vc, cen, side, r * 0.78F, r * 0.86F, col, a);
        rim(m, vc, cen, side, r * 0.2F, r * 0.28F, col, a);
        for (int i = 0; i < teeth; i++) {
            float ang = rot + i * Mth.TWO_PI / teeth, hw = Mth.PI / teeth * 0.5F;
            Vec3 a0 = pt(cen, side, ang - hw, r * 0.86F), a1 = pt(cen, side, ang + hw, r * 0.86F);
            Vec3 b0 = pt(cen, side, ang - hw * 0.7F, r), b1 = pt(cen, side, ang + hw * 0.7F, r);
            quad(m, vc, f(a0), f(a1), f(b1), f(b0), col, a, a);
        }
        for (int i = 0; i < 6; i++) {
            float ang = rot + i * Mth.TWO_PI / 6F;
            Vec3 p0 = pt(cen, side, ang - 0.05F, r * 0.28F), p1 = pt(cen, side, ang + 0.05F, r * 0.28F);
            Vec3 q0 = pt(cen, side, ang - 0.03F, r * 0.78F), q1 = pt(cen, side, ang + 0.03F, r * 0.78F);
            quad(m, vc, f(p0), f(p1), f(q1), f(q0), col, a / 2, a / 2);
        }
    }

    private static Vec3 pt(Vec3 cen, Vec3 side, float ang, float r) {
        return cen.add(side.scale(Mth.cos(ang) * r)).add(0, Mth.sin(ang) * r, 0);
    }

    /** Vertical annulus in the side/up plane. */
    private static void rim(Matrix4f m, VertexConsumer vc, Vec3 cen, Vec3 side, float r0, float r1, int col, int a) {
        if (a <= 2 || r1 <= 0F) return;
        int seg = Math.max(24, (int) (r1 * 6));
        for (int i = 0; i < seg; i++) {
            float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
            quad(m, vc, f(pt(cen, side, a0, r1)), f(pt(cen, side, a1, r1)), f(pt(cen, side, a1, r0)), f(pt(cen, side, a0, r0)), col, a, a);
        }
    }

    private static void disc(Matrix4f m, VertexConsumer vc, Vec3 cen, Vec3 side, float r, int col, int a) {
        int seg = 32, cr = (col >> 16) & 255, cg = (col >> 8) & 255, cb = col & 255;
        for (int i = 0; i < seg; i++) {
            float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
            Vec3 p0 = pt(cen, side, a0, r), p1 = pt(cen, side, a1, r);
            for (Vec3[] q : new Vec3[][]{{cen, p0, p1, p1}, {p1, p1, p0, cen}}) {
                for (Vec3 v : q) vc.addVertex(m, (float) v.x, (float) v.y, (float) v.z).setColor(cr, cg, cb, a);
            }
        }
    }

    /** Annulus in the vertical XY plane (world axes), used by the eye. */
    private static void rimXY(Matrix4f m, VertexConsumer vc, float x, float y, float r0, float r1, int col, int a) {
        int seg = 28;
        for (int i = 0; i < seg; i++) {
            float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
            quad(m, vc, new float[]{x + Mth.cos(a0) * r1, y + Mth.sin(a0) * r1, 0}, new float[]{x + Mth.cos(a1) * r1, y + Mth.sin(a1) * r1, 0},
                    new float[]{x + Mth.cos(a1) * r0, y + Mth.sin(a1) * r0, 0}, new float[]{x + Mth.cos(a0) * r0, y + Mth.sin(a0) * r0, 0}, col, a, a);
        }
    }

    private static void vband(Matrix4f m, VertexConsumer vc, float x0, float y0, float x1, float y1, float wd, int col, int a) {
        quad(m, vc, new float[]{x0, y0 - wd, 0}, new float[]{x1, y1 - wd, 0}, new float[]{x1, y1 + wd, 0}, new float[]{x0, y0 + wd, 0}, col, a, a);
    }

    /** Jagged lightning from p0 to p1 (crossed ribbons). */
    private static void bolt(Matrix4f m, VertexConsumer vc, Vec3 p0, Vec3 p1, float w, int col, int a, int seed) {
        int n = 7;
        Vec3 prev = p0, d = p1.subtract(p0);
        Vec3 up = Math.abs(d.normalize().y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 n1 = d.cross(up).normalize(), n2 = d.cross(n1).normalize();
        for (int i = 1; i <= n; i++) {
            float u = i / (float) n, jit = i == n ? 0F : (float) d.length() * 0.08F;
            Vec3 cur = p0.add(d.scale(u)).add(n1.scale((rand(seed * 11 + i) - 0.5F) * 2F * jit)).add(n2.scale((rand(seed * 13 + i) - 0.5F) * 2F * jit));
            for (Vec3 nn : new Vec3[]{n1, n2}) {
                quad(m, vc, f(prev.subtract(nn.scale(w))), f(prev.add(nn.scale(w))), f(cur.add(nn.scale(w))), f(cur.subtract(nn.scale(w))), col, a, a);
            }
            prev = cur;
        }
    }

    /** A chain of glowing links from a to b, links drifting along it. */
    private static void chain(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, int col, int al, float t) {
        Vec3 d = b.subtract(a);
        float len = (float) d.length();
        int links = Math.max(4, (int) (len / 0.9F));
        for (int i = 0; i < links; i++) {
            float u = (i + (t * 0.08F) % 1F) / links;
            Vec3 p = a.add(d.scale(u)).add(0, -Mth.sin(u * Mth.PI) * len * 0.12F, 0);
            orb(m, vc, (float) p.x, (float) p.y, (float) p.z, i % 2 == 0 ? 0.28F : 0.18F, i % 2 == 0 ? col : 0xFFF0D8, al);
        }
    }

    private static float[] f(Vec3 v) {
        return new float[]{(float) v.x, (float) v.y, (float) v.z};
    }
}
