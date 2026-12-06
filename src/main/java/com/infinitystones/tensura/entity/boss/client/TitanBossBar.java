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
 * The Titan's own health bar: a cracked basalt slab bound by two chains, violet force crackling inside it, the
 * Power Stone set in the middle. Each phase threshold is a shackle that snaps when its health passes it; the stone
 * cracks deeper with every phase; the name shakes and laughs as it loses its mind. On death the force drains out
 * and the stone tears out of the bar and flies up.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class TitanBossBar {
    private TitanBossBar() {}

    private static final int W = 196, H = 8;
    private static final class State { float shown = 1F, trail = 1F, last = 1F; long hitAt = -100, deadAt = -1, first = -1; }
    private static final Map<UUID, State> STATES = new HashMap<>();

    static boolean isTitan(BossEvent ev) {
        return ev.getName().getContents() instanceof TranslatableContents tc && tc.getKey().equals("entity.infinity.titan");
    }

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress e) {
        LerpingBossEvent ev = e.getBossEvent();
        if (!isTitan(ev)) return;
        e.setCanceled(true);
        e.setIncrement(58);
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
        if (now - st.hitAt > 14) st.trail += (st.shown - st.trail) * 0.07F;
        if (st.trail < st.shown) st.trail = st.shown;
        float hp = st.shown;
        int phase = hp > 0.66F ? 1 : hp > 0.33F ? 2 : 3;
        float since = now - st.hitAt + pt;

        int cx = e.getX() + 91, x = cx - W / 2, y = e.getY() + 26;
        float madness = 1F - hp;
        if (since < 7) { float k = 1 - since / 7F; x += (int) (Mth.sin(t * 8.3F) * 3 * k); y += (int) (Mth.cos(t * 6.1F) * 2 * k); }
        if (phase == 3) { x += Math.round((hash((int) (t * 2)) - 0.5F) * 2); y += Math.round((hash((int) (t * 2) + 9) - 0.5F) * 2); }

        if (prog <= 0.0005F && st.deadAt < 0) st.deadAt = now;
        if (st.deadAt >= 0) { death(g, font, ev.getName().getString(), x, y, cx, now - st.deadAt + pt, t); return; }

        float intro = Mth.clamp((now - st.first + pt) / 30F, 0, 1);
        if (now - st.first < 120 && !StoneBossCinematic.active() && now - StoneBossCinematic.introAt > 300) titleCard(g, font, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), now - st.first + pt);

        // --- slab: dark basalt with chipped edges and violet fissures
        int slab = 0xFF241F2A, edge = 0xFF0E0B12;
        g.fill(x - 6, y - 5, x + W + 6, y + H + 5, edge);
        g.fill(x - 5, y - 4, x + W + 5, y + H + 4, slab);
        for (int i = 0; i < 26; i++) {                                    // chips along the rim
            int px = x - 5 + (int) (hash(i * 3 + 1) * (W + 10));
            boolean top = hash(i * 5 + 2) > 0.5F;
            g.fill(px, top ? y - 5 : y + H + 3, px + 2 + (int) (hash(i) * 3), top ? y - 3 : y + H + 5, edge);
        }
        int fissures = 6 + phase * 4;
        float pulse = 0.5F + 0.5F * Mth.sin(t * (0.12F + phase * 0.06F));
        for (int k = 0; k < fissures; k++) {
            int fx = x - 4 + (int) (hash(k * 7 + 3) * (W + 8)), fy = hash(k * 11) > 0.5F ? y - 4 : y + H + 1;
            int len = 2 + (int) (hash(k * 13) * 4);
            int a = (int) (110 + 120 * pulse);
            for (int i = 0; i < len; i++) g.fill(fx + i, fy + (int) (Mth.sin(i + k) * 1.2F), fx + i + 1, fy + 1 + (int) (Mth.sin(i + k) * 1.2F), a << 24 | 0xB050FF);
        }

        // --- chains wrapped round both ends, links hanging off
        chain(g, x - 14, y - 2, t, 0);
        chain(g, x + W + 6, y - 2, t, 1);

        // --- the bar: trail, violet force with crawling arcs, a white-hot leading edge
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF050307);
        int lifeW = (int) (W * hp * intro), trailW = (int) (W * st.trail * intro);
        if (trailW > lifeW) g.fill(x + lifeW, y, x + trailW, y + H, 0xFFEADCFF);
        if (lifeW > 0) {
            int top = lerp(0xFF6A22D0, 0xFFC890FF, pulse), bottom = 0xFF230848;
            g.fillGradient(x, y, x + lifeW, y + H, top, bottom);
            g.fill(x, y, x + lifeW, y + 1, 0x70FFFFFF);
            g.fill(x + lifeW - 1, y, x + lifeW, y + H, 0xFFF6E8FF);
            int arcs = 2 + phase * 2;                                     // lightning crawling through the force
            for (int k = 0; k < arcs; k++) {
                float seed = (int) (t / 3F) * 31 + k * 17;
                int ax = x + (int) (hash((int) seed) * lifeW);
                int ay = y + 1 + (int) (hash((int) seed + 1) * (H - 2));
                int len = 6 + (int) (hash((int) seed + 2) * 14);
                for (int i = 0; i < len && ax + i < x + lifeW; i++) {
                    ay = Mth.clamp(ay + (hash((int) seed + i * 3) > 0.5F ? 1 : -1), y, y + H - 1);
                    g.fill(ax + i, ay, ax + i + 1, ay + 1, 0xE0FFFFFF);
                }
            }
        }

        // --- shackles at 66% and 33%: closed until passed, then snapped open
        for (int s = 1; s <= 2; s++) {
            int sx = x + (int) (W * (1 - s / 3F));
            boolean broken = phase > s;
            shackle(g, sx, y, broken, t);
        }

        // --- name: violet, shaking more as it loses its mind; a laugh leaks out under heavy hits
        String name = ev.getName().getString();
        int nw = font.width(name);
        int nx = cx - nw / 2, ny = y - 16;
        float shake = madness * 1.5F + (since < 10 ? 1.2F : 0);
        int jx = Math.round((hash((int) (t * 3)) - 0.5F) * shake * 2), jy = Math.round((hash((int) (t * 3) + 5) - 0.5F) * shake);
        g.drawString(font, name, nx + 1 + jx, ny + 1 + jy, 0xFF0A0610, false);
        if (phase == 3 && hash((int) (t / 2)) > 0.6F) g.drawString(font, name, nx - 1 + jx, ny + jy, 0x90FF3070, false);
        g.drawString(font, name, nx + jx, ny + jy, lerp(0xFFC9A0FF, 0xFFFFFFFF, since < 6 ? 1 - since / 6 : 0), false);
        if (since < 16 && phase >= 2 && hash((int) now) > 0.55F) {
            String ha = phase == 3 ? "HAHAHA" : "ha... ha";
            g.drawString(font, ha, cx + nw / 2 + 6 + (int) (Mth.sin(t * 3) * 2), ny + (int) (Mth.cos(t * 2.4F)), 0xB0D080FF, false);
        }

        // --- the Power Stone set in the middle of the slab, cracking per phase
        stone(g, cx, y + H + 8, t, phase, since);
    }

    private static void chain(GuiGraphics g, int x, int y, float t, int side) {
        for (int i = 0; i < 4; i++) {
            int lx = x + (side == 0 ? -i * 3 : i * 3);
            int ly = y + (int) (Mth.sin(t * 0.15F + i * 0.8F + side) * 1.5F) + i * 2;
            int c = (i % 2 == 0) ? 0xFF7A7280 : 0xFF4E4856;
            if (i % 2 == 0) { g.fill(lx, ly, lx + 4, ly + 1, c); g.fill(lx, ly + 3, lx + 4, ly + 4, c); g.fill(lx, ly, lx + 1, ly + 4, c); g.fill(lx + 3, ly, lx + 4, ly + 4, c); }
            else g.fill(lx + 1, ly, lx + 3, ly + 5, c);
        }
    }

    private static void shackle(GuiGraphics g, int sx, int y, boolean broken, float t) {
        int iron = 0xFF8A8294, dark = 0xFF2E2A34;
        g.fill(sx - 1, y - 4, sx + 1, y + H + 4, dark);
        if (!broken) {
            g.fill(sx - 3, y - 6, sx + 3, y - 4, iron); g.fill(sx - 3, y + H + 4, sx + 3, y + H + 6, iron);
            g.fill(sx - 3, y - 6, sx - 2, y + H + 6, iron); g.fill(sx + 2, y - 6, sx + 3, y + H + 6, iron);
        } else {
            int a = (int) (90 + 80 * Mth.sin(t * 0.4F));
            g.fill(sx - 5, y - 8, sx - 3, y - 5, iron); g.fill(sx + 3, y + H + 5, sx + 5, y + H + 8, iron);   // the two halves flung apart
            g.fill(sx, y - 3, sx + 1, y + H + 3, a << 24 | 0xD8A8FF);                                      // force leaking through the break
        }
    }

    private static void stone(GuiGraphics g, int cx, int cy, float t, int phase, float since) {
        float glow = 0.6F + 0.4F * Mth.sin(t * 0.2F) + (since < 8 ? 0.4F * (1 - since / 8) : 0);
        int halo = (int) (Mth.clamp(glow, 0, 1) * 120) << 24 | 0xA040FF;
        g.fill(cx - 7, cy - 6, cx + 7, cy + 6, halo & 0x60FFFFFF);
        g.fill(cx - 5, cy - 5, cx + 5, cy + 5, 0xFF1A0E26);
        // a cut gem: dark rim, violet body, white facet
        g.fill(cx - 4, cy - 3, cx + 4, cy + 3, 0xFF5A1AA8);
        g.fill(cx - 3, cy - 4, cx + 3, cy + 4, 0xFF7A30D8);
        g.fill(cx - 2, cy - 3, cx + 2, cy + 2, lerp(0xFFA060FF, 0xFFE8D0FF, Mth.clamp(glow - 0.4F, 0, 1)));
        g.fill(cx - 2, cy - 3, cx, cy - 1, 0xFFFFFFFF);
        if (phase >= 2) { g.fill(cx + 1, cy - 4, cx + 2, cy + 1, 0xFF14081E); g.fill(cx + 2, cy, cx + 3, cy + 2, 0xFF14081E); }
        if (phase >= 3) { g.fill(cx - 3, cy + 1, cx - 2, cy + 4, 0xFF14081E); g.fill(cx - 2, cy + 2, cx + 1, cy + 3, 0xFF14081E);
            int a = (int) (140 + 100 * Mth.sin(t * 0.9F)); g.fill(cx - 1, cy - 9, cx, cy - 5, a << 24 | 0xE0B0FF); }
    }

    static void titleCard(GuiGraphics g, Font font, int sw, int sh, float age) {
        float a = age < 20 ? age / 20 : age > 90 ? Math.max(0, 1 - (age - 90) / 30) : 1;
        if (a <= 0) return;
        int al = (int) (a * 255);
        String title = Component.translatable("entity.infinity.titan").getString().toUpperCase();
        String epi = Component.translatableWithFallback("boss.infinity.titan.epithet", "What the Stone left of a man").getString();
        g.pose().pushPose();
        g.pose().translate(sw / 2F, sh * 0.32F, 0);
        float sc = 2.2F + (age < 20 ? (1 - age / 20) * 0.6F : 0);
        g.pose().scale(sc, sc, 1);
        int tw = font.width(title);
        int j = age < 40 ? Math.round((hash((int) (age * 2)) - 0.5F) * 3) : 0;
        g.drawString(font, title, -tw / 2 + 1 + j, 1, al << 24 | 0x0A0610, false);
        g.drawString(font, title, -tw / 2 + j, 0, al << 24 | 0xC890FF, false);
        g.pose().popPose();
        int ew = font.width(epi);
        g.fill(sw / 2 - ew / 2 - 20, (int) (sh * 0.32F) + 24, sw / 2 + ew / 2 + 20, (int) (sh * 0.32F) + 25, (int) (a * 160) << 24 | 0xA040FF);
        g.drawString(font, epi, sw / 2 - ew / 2, (int) (sh * 0.32F) + 29, al << 24 | 0xE8DCF0, false);
    }

    private static void death(GuiGraphics g, Font font, String name, int x, int y, int cx, float d, float t) {
        float k = Mth.clamp(d / 50F, 0, 1);
        int a = (int) ((1 - Mth.clamp((d - 70) / 30F, 0, 1)) * 255);
        if (a <= 0) return;
        g.fill(x - 5, y - 4, x + W + 5, y + H + 4, a << 24 | 0x241F2A);
        int left = (int) (W * (1 - k));
        if (left > 0) g.fillGradient(x + (W - left) / 2, y, x + (W + left) / 2, y + H, a << 24 | 0x8A50E0, a << 24 | 0x230848);
        // the stone tears out and rises
        int sy = (int) (y + H + 8 - Mth.clamp((d - 30) / 30F, 0, 1) * 40);
        int al = Math.min(a, 255);
        g.fill(cx - 3, sy - 4, cx + 3, sy + 4, al << 24 | 0x7A30D8);
        g.fill(cx - 1, sy - 3, cx + 1, sy - 1, al << 24 | 0xFFFFFF);
        if (d > 30) g.fill(cx, sy + 4, cx + 1, y + H + 8, (int) (al * 0.5F) << 24 | 0xC890FF);
        int nw = font.width(name);
        g.drawString(font, name, cx - nw / 2, y - 16, a << 24 | 0x8A7A96, false);
    }

    private static int lerp(int a, int b, float f) {
        f = Mth.clamp(f, 0, 1);
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (int) (aa + (ba - aa) * f) << 24 | (int) (ar + (br - ar) * f) << 16 | (int) (ag + (bg - ag) * f) << 8 | (int) (ab + (bb - ab) * f);
    }

    private static float hash(int n) { n = (n << 13) ^ n; return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff; }
}
