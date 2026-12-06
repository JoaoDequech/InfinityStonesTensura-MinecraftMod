package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Rift Warden's own health bar: a silver rule with northern knot-ticks, filled with night sky (twinkling stars
 * drifting along it, the Space Stone's blue at the edge). Lost health does not vanish at once: it breaks into little
 * cubes that drift away. The two thirds are small portal rings that flare open when passed. Under the bar a wire
 * tesseract turns, faster with every phase; on death it folds into a point and goes out.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class RiftWardenBossBar {
    private RiftWardenBossBar() {}

    private static final int W = 196, H = 6;
    private static final class State { float shown = 1F, trail = 1F, last = 1F; long hitAt = -100, deadAt = -1, first = -1; int phase = 1; long ringAt = -100; }
    private static final Map<UUID, State> STATES = new HashMap<>();

    static boolean isWarden(BossEvent ev) {
        return ev.getName().getContents() instanceof TranslatableContents tc && tc.getKey().equals("entity.infinity.rift_warden");
    }

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress e) {
        LerpingBossEvent ev = e.getBossEvent();
        if (!isWarden(ev)) return;
        e.setCanceled(true);
        e.setIncrement(60);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        GuiGraphics g = e.getGuiGraphics();
        Font font = mc.font;
        long now = mc.level.getGameTime();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float t = now + pt;
        State st = STATES.computeIfAbsent(ev.getId(), k -> new State());
        if (STATES.size() > 8) STATES.keySet().removeIf(k -> !k.equals(ev.getId()));
        if (st.first < 0) st.first = now;
        float prog = Mth.clamp(ev.getProgress(), 0F, 1F);
        if (prog < st.last - 0.0005F) st.hitAt = now;
        st.last = prog;
        st.shown += (prog - st.shown) * 0.3F;
        if (now - st.hitAt > 10) st.trail += (st.shown - st.trail) * 0.05F;
        if (st.trail < st.shown) st.trail = st.shown;
        float hp = st.shown;
        int phase = hp > 0.66F ? 1 : hp > 0.33F ? 2 : 3;
        if (phase != st.phase) { st.phase = phase; st.ringAt = now; }
        float since = now - st.hitAt + pt;

        int cx = e.getX() + 91, x = cx - W / 2, y = e.getY() + 24;
        if (prog <= 0.0005F && st.deadAt < 0) st.deadAt = now;
        if (now - st.first < 120 && !StoneBossCinematic.active() && now - StoneBossCinematic.introAt > 300) titleCard(g, font, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), now - st.first + pt);
        float dead = st.deadAt >= 0 ? (now - st.deadAt + pt) : -1;
        if (dead > 100) return;
        int fade = dead < 0 ? 255 : (int) (255 * (1 - Mth.clamp((dead - 60) / 40F, 0, 1)));

        // --- silver rule with knot-ticks
        int silver = a(fade, 0xB0BACC), dark = a(fade, 0x161A2C), night = a(fade, 0x05061A);
        g.fill(x - 4, y - 3, x + W + 4, y + H + 3, dark);
        g.fill(x - 3, y - 2, x + W + 3, y + H + 2, silver);
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, night);
        for (int i = 0; i <= 14; i++) {
            int tx = x + i * W / 14;
            g.fill(tx - 1, y - 4, tx + 2, y - 3, a(fade, 0x6A7490));
            g.fill(tx, y - 5, tx + 1, y - 2, a(fade, 0x6A7490));
            g.fill(tx - 1, y + H + 3, tx + 2, y + H + 4, a(fade, 0x6A7490));
        }
        // --- the night sky of the stone; lost health breaks into drifting cubes
        float lifeF = dead < 0 ? hp : Math.max(0, hp - dead / 50F);
        int lifeW = (int) (W * lifeF), trailW = (int) (W * st.trail);
        if (trailW > lifeW) {
            g.fill(x + lifeW, y, x + trailW, y + H, a(fade * 120 / 255, 0x5A7ACC));
            for (int k = 0; k < 6; k++) {
                float ph = (t * 0.04F + k * 0.17F) % 1F;
                int gx = x + lifeW + (int) (hash(k * 31 + (int) (t / 20)) * Math.max(1, trailW - lifeW));
                int gy = y - (int) (ph * 9) + (k % 2 == 0 ? H : 0);
                int al = (int) (fade * (1 - ph));
                g.fill(gx, gy, gx + 2, gy + 2, a(al, 0x9FC8FF));
            }
        }
        if (lifeW > 0) {
            float pulse = 0.5F + 0.5F * Mth.sin(t * (0.08F + phase * 0.04F));
            g.fillGradient(x, y, x + lifeW, y + H, a(fade, lerp(0x14246A, 0x2C4CB0, pulse)), a(fade, 0x080C30));
            for (int k = 0; k < 18; k++) {                                         // stars drifting along the bar
                int sx = x + (int) ((hash(k * 13) * W + t * (0.2F + hash(k * 7) * 0.5F)) % W);
                if (sx >= x + lifeW) continue;
                int sy = y + 1 + (int) (hash(k * 5) * (H - 2));
                float tw = 0.4F + 0.6F * Math.abs(Mth.sin(t * 0.1F + k));
                g.fill(sx, sy, sx + 1, sy + 1, a((int) (fade * tw), 0xE6F2FF));
            }
            g.fill(x, y, x + lifeW, y + 1, a(fade * 100 / 255, 0xBFE0FF));
            g.fill(x + lifeW - 2, y - 1, x + lifeW, y + H + 1, a(fade, 0x7FE8FF));   // the blue edge of the stone
        }
        // --- portal rings at the thirds: flare open when passed
        for (int s = 1; s <= 2; s++) {
            int bx = x + (int) (W * (1 - s / 3F));
            boolean passed = phase > s;
            float fl = passed ? Math.max(0, 1 - (now - st.ringAt + pt) / 40F) : 0;
            int r = 3 + Math.round(fl * 3);
            ring(g, bx, y + H / 2, r, a(fade, passed ? lerp(0x3C8CFF, 0xFFFFFF, fl) : 0x8A94B0));
            if (passed) g.fill(bx - 1, y + H / 2 - 1, bx + 1, y + H / 2 + 1, a(fade, 0x05061A));
        }
        // --- name, soft and starlit
        String name = ev.getName().getString();
        int nw = font.width(name), ny = y - 16;
        int glow = (int) (60 + 50 * Mth.sin(t * 0.07F));
        g.drawString(font, name, cx - nw / 2 + 1, ny + 1, a(fade, 0x04050E), false);
        g.drawString(font, name, cx - nw / 2, ny - 1, a(fade * glow / 255, 0x3C8CFF), false);
        g.drawString(font, name, cx - nw / 2, ny, a(fade, lerp(0xBFE0FF, 0xFFFFFF, since < 6 ? 1 - since / 6 : 0)), false);
        // --- the tesseract under the bar
        tesseract(g, cx, y + H + 15, t, phase, dead, fade);
    }

    private static void ring(GuiGraphics g, int cx, int cy, int r, int col) {
        for (int i = 0; i < 24; i++) {
            double an = i * Math.PI / 12;
            int px = cx + (int) Math.round(Math.cos(an) * r), py = cy + (int) Math.round(Math.sin(an) * r);
            g.fill(px, py, px + 1, py + 1, col);
        }
    }

    /** A wire cube inside a wire cube, both turning; the speed shows the phase, death folds it to a point. */
    private static void tesseract(GuiGraphics g, int cx, int cy, float t, int phase, float dead, int fade) {
        float spin = t * (0.03F + phase * 0.025F);
        float shrink = dead < 0 ? 1 : Math.max(0, 1 - dead / 50F);
        if (shrink <= 0) return;
        drawCube(g, cx, cy, 7 * shrink, spin, 0.5F, a(fade, 0x7FA8E8));
        drawCube(g, cx, cy, 3.5F * shrink, -spin * 1.6F, -0.4F, a(fade, phase == 3 ? lerp(0x3C8CFF, 0xFFFFFF, 0.5F + 0.5F * Mth.sin(t * 0.3F)) : 0x9FE8FF));
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, a(fade, 0xFFFFFF));
    }

    private static final int[][] EDGES = {{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    private static void drawCube(GuiGraphics g, int cx, int cy, float s, float yaw, float pitch, int col) {
        float[][] p = new float[8][2];
        float cyw = Mth.cos(yaw), syw = Mth.sin(yaw), cp = Mth.cos(pitch), sp = Mth.sin(pitch);
        for (int i = 0; i < 8; i++) {
            float vx = (i & 1) == 0 ? -s : s, vy = (i & 2) == 0 ? -s : s, vz = (i & 4) == 0 ? -s : s;
            float x1 = vx * cyw - vz * syw, z1 = vx * syw + vz * cyw;
            float y1 = vy * cp - z1 * sp;
            p[i][0] = cx + x1; p[i][1] = cy + y1;
        }
        for (int[] e : EDGES) line(g, p[e[0]][0], p[e[0]][1], p[e[1]][0], p[e[1]][1], col);
    }

    private static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int col) {
        int n = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) + 1;
        for (int i = 0; i <= n; i++) {
            int px = Math.round(Mth.lerp(i / (float) n, x0, x1)), py = Math.round(Mth.lerp(i / (float) n, y0, y1));
            g.fill(px, py, px + 1, py + 1, col);
        }
    }

    static void titleCard(GuiGraphics g, Font font, int sw, int sh, float age) {
        float al = age < 24 ? age / 24 : age > 90 ? Math.max(0, 1 - (age - 90) / 30) : 1;
        if (al <= 0) return;
        int a = (int) (al * 255);
        String title = Component.translatable("entity.infinity.rift_warden").getString().toUpperCase();
        String epi = Component.translatableWithFallback("boss.infinity.rift_warden.epithet", "She opened every door and never came home").getString();
        g.pose().pushPose();
        g.pose().translate(sw / 2F, sh * 0.32F, 0);
        float sc = 2.0F + (age < 24 ? (1 - age / 24) * 0.3F : 0);
        g.pose().scale(sc, sc, 1);
        int tw = font.width(title);
        // the letters arrive from far apart and settle into place
        float gather = Mth.clamp(age / 30F, 0, 1);
        int cxT = -tw / 2;
        for (int i = 0; i < title.length(); i++) {
            String ch = String.valueOf(title.charAt(i));
            int off = font.width(title.substring(0, i));
            float spread = (1 - gather) * (i - title.length() / 2F) * 6;
            g.drawString(font, ch, Math.round(cxT + off + spread) + 1, 1, a << 24 | 0x04050E, false);
            g.drawString(font, ch, Math.round(cxT + off + spread), 0, a << 24 | 0xBFE0FF, false);
        }
        g.pose().popPose();
        int ew = font.width(epi);
        g.fill(sw / 2 - ew / 2 - 20, (int) (sh * 0.32F) + 24, sw / 2 + ew / 2 + 20, (int) (sh * 0.32F) + 25, (int) (al * 160) << 24 | 0x3C8CFF);
        g.drawString(font, epi, sw / 2 - ew / 2, (int) (sh * 0.32F) + 29, a << 24 | 0xDCE8FF, false);
    }

    private static int a(int alpha, int rgb) { return Mth.clamp(alpha, 0, 255) << 24 | (rgb & 0xFFFFFF); }

    private static int lerp(int a, int b, float f) {
        f = Mth.clamp(f, 0, 1);
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (int) (ar + (br - ar) * f) << 16 | (int) (ag + (bg - ag) * f) << 8 | (int) (ab + (bb - ab) * f);
    }

    private static float hash(int n) { n = (n << 13) ^ n; return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff; }
}
