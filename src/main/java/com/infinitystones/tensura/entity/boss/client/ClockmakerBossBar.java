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
 * The Clockmaker's own health bar: a brass rule engraved with the hours, filled with the Time Stone's green, a clock
 * face in the middle whose hand points to the life left. Lost health does not vanish at once: it runs back like
 * sand. The two thirds are bells that ring (swing) when passed; at Midnight the face burns green and the hand
 * trembles. On death the hand spins backwards and the face goes dark.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class ClockmakerBossBar {
    private ClockmakerBossBar() {}

    private static final int W = 196, H = 6;
    private static final class State { float shown = 1F, trail = 1F, last = 1F; long hitAt = -100, deadAt = -1, first = -1; int phase = 1; long bellAt = -100; }
    private static final Map<UUID, State> STATES = new HashMap<>();

    static boolean isClockmaker(BossEvent ev) {
        return ev.getName().getContents() instanceof TranslatableContents tc && tc.getKey().equals("entity.infinity.clockmaker");
    }

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress e) {
        LerpingBossEvent ev = e.getBossEvent();
        if (!isClockmaker(ev)) return;
        e.setCanceled(true);
        e.setIncrement(56);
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
        if (phase != st.phase) { st.phase = phase; st.bellAt = now; }
        float since = now - st.hitAt + pt;

        int cx = e.getX() + 91, x = cx - W / 2, y = e.getY() + 24;
        if (prog <= 0.0005F && st.deadAt < 0) st.deadAt = now;
        if (now - st.first < 120 && !StoneBossCinematic.active() && now - StoneBossCinematic.introAt > 300) titleCard(g, font, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), now - st.first + pt);
        float dead = st.deadAt >= 0 ? (now - st.deadAt + pt) : -1;
        if (dead > 100) return;
        int fade = dead < 0 ? 255 : (int) (255 * (1 - Mth.clamp((dead - 60) / 40F, 0, 1)));

        // --- brass rule with engraved hour ticks
        int brass = a(fade, 0xB8903C), dark = a(fade, 0x3A2A12), deep = a(fade, 0x0C1410);
        g.fill(x - 4, y - 3, x + W + 4, y + H + 3, dark);
        g.fill(x - 3, y - 2, x + W + 3, y + H + 2, brass);
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, deep);
        for (int i = 0; i <= 24; i++) {
            int tx = x + i * W / 24;
            int len = i % 2 == 0 ? 3 : 1;
            g.fill(tx, y - 2 - len, tx + 1, y - 2, a(fade, 0x7A5C24));
            g.fill(tx, y + H + 2, tx + 1, y + H + 2 + len, a(fade, 0x7A5C24));
        }
        // --- the green of the stone, the sand running back behind it
        float lifeF = dead < 0 ? hp : Math.max(0, hp - dead / 50F);
        int lifeW = (int) (W * lifeF), trailW = (int) (W * st.trail);
        if (trailW > lifeW) {
            g.fill(x + lifeW, y, x + trailW, y + H, a(fade, 0xD8C080));
            for (int k = 0; k < 4; k++) {                                       // falling grains
                int gx = x + lifeW + (int) (hash((int) (t / 2) * 7 + k) * Math.max(1, trailW - lifeW));
                g.fill(gx, y + H + 1 + (int) ((t * 0.5F + k * 3) % 6), gx + 1, y + H + 2 + (int) ((t * 0.5F + k * 3) % 6), a(fade, 0xD8C080));
            }
        }
        if (lifeW > 0) {
            float pulse = 0.5F + 0.5F * Mth.sin(t * (0.1F + phase * 0.05F));
            g.fillGradient(x, y, x + lifeW, y + H, a(fade, lerp(0x30C060, 0x90FFB0, pulse)), a(fade, 0x0C5028));
            g.fill(x, y, x + lifeW, y + 1, a(fade * 120 / 255, 0xFFFFFF));
            g.fill(x + lifeW - 1, y - 1, x + lifeW, y + H + 1, a(fade, 0xE8FFF0));
            int sweep = (int) ((t * 2.2F) % (W + 30)) - 15;                     // the second hand sweeps the bar
            if (sweep > 0 && sweep < lifeW) g.fill(x + sweep, y, x + sweep + 2, y + H, a(fade * 150 / 255, 0xFFFFFF));
        }
        // --- bells at two thirds and one third: swing and ring when passed
        for (int s = 1; s <= 2; s++) {
            int bx = x + (int) (W * (1 - s / 3F));
            boolean rung = phase > s;
            float swing = rung ? Mth.sin((now - st.bellAt + pt) * 0.5F) * Math.max(0, 1 - (now - st.bellAt + pt) / 60F) : 0;
            int ox = Math.round(swing * 3);
            g.fill(bx - 1, y - 6, bx + 1, y + H + 2, a(fade, 0x5A4418));
            g.fill(bx - 3 + ox, y + H + 2, bx + 3 + ox, y + H + 6, a(fade, rung ? 0x6A5A3A : 0xD8B050));
            g.fill(bx - 2 + ox, y + H + 6, bx + 2 + ox, y + H + 7, a(fade, rung ? 0x4A3A22 : 0xA88030));
        }
        // --- name, calm, lit from within
        String name = ev.getName().getString();
        int nw = font.width(name), ny = y - 15;
        int glow = (int) (60 + 50 * Mth.sin(t * 0.08F));
        g.drawString(font, name, cx - nw / 2 + 1, ny + 1, a(fade, 0x06100A), false);
        g.drawString(font, name, cx - nw / 2, ny - 1, a(fade * glow / 255, 0x40FF70), false);
        g.drawString(font, name, cx - nw / 2, ny, a(fade, lerp(0xC8FFD6, 0xFFFFFF, since < 6 ? 1 - since / 6 : 0)), false);
        // --- the clock face under the bar: the hand shows the life left, runs backwards on death
        face(g, cx, y + H + 13, t, hp, phase, dead, fade);
    }

    private static void face(GuiGraphics g, int cx, int cy, float t, float hp, int phase, float dead, int fade) {
        int r = 8;
        int rim = a(fade, 0xB8903C), dial = a(fade, phase == 3 ? lerp(0x1A6A38, 0x40FF70, 0.5F + 0.5F * Mth.sin(t * 0.3F)) : 0xE8E0C8);
        for (int yy = -r - 1; yy <= r + 1; yy++) for (int xx = -r - 1; xx <= r + 1; xx++) {
            int d2 = xx * xx + yy * yy;
            if (d2 <= r * r) g.fill(cx + xx, cy + yy, cx + xx + 1, cy + yy + 1, d2 >= (r - 1) * (r - 1) ? rim : dial);
            else if (d2 <= (r + 1) * (r + 1)) g.fill(cx + xx, cy + yy, cx + xx + 1, cy + yy + 1, a(fade, 0x3A2A12));
        }
        for (int h = 0; h < 12; h++) {
            double ang = h * Math.PI / 6;
            int hx = cx + (int) Math.round(Math.sin(ang) * (r - 2)), hy = cy - (int) Math.round(Math.cos(ang) * (r - 2));
            g.fill(hx, hy, hx + 1, hy + 1, a(fade, h % 3 == 0 ? 0x10A040 : 0x5A4A30));
        }
        double ang = (dead >= 0 ? -dead * 0.4F : hp * Math.PI * 2) + (phase == 3 && dead < 0 ? Math.sin(t * 2.5F) * 0.05 : 0);
        for (int i = 0; i < r - 2; i++) {
            int hx = cx + (int) Math.round(Math.sin(ang) * i), hy = cy - (int) Math.round(Math.cos(ang) * i);
            g.fill(hx, hy, hx + 1, hy + 1, a(fade, 0x10140F));
        }
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, a(fade, 0x40FF70));
    }

    static void titleCard(GuiGraphics g, Font font, int sw, int sh, float age) {
        float al = age < 24 ? age / 24 : age > 90 ? Math.max(0, 1 - (age - 90) / 30) : 1;
        if (al <= 0) return;
        int a = (int) (al * 255);
        String title = Component.translatable("entity.infinity.clockmaker").getString().toUpperCase();
        String epi = Component.translatableWithFallback("boss.infinity.clockmaker.epithet", "He wound himself into his own clock").getString();
        g.pose().pushPose();
        g.pose().translate(sw / 2F, sh * 0.32F, 0);
        float sc = 2.0F + (age < 24 ? (1 - age / 24) * 0.3F : 0);
        g.pose().scale(sc, sc, 1);
        String shown = title.substring(0, Math.min(title.length(), (int) (age * 0.9F)));   // typed out, one tick at a time
        int tw = font.width(title);
        g.drawString(font, shown, -tw / 2 + 1, 1, a << 24 | 0x06100A, false);
        g.drawString(font, shown, -tw / 2, 0, a << 24 | 0xC8FFD6, false);
        g.pose().popPose();
        int ew = font.width(epi);
        g.fill(sw / 2 - ew / 2 - 20, (int) (sh * 0.32F) + 24, sw / 2 + ew / 2 + 20, (int) (sh * 0.32F) + 25, (int) (al * 160) << 24 | 0x40FF70);
        g.drawString(font, epi, sw / 2 - ew / 2, (int) (sh * 0.32F) + 29, a << 24 | 0xE0F0E4, false);
    }

    private static int a(int alpha, int rgb) { return Mth.clamp(alpha, 0, 255) << 24 | (rgb & 0xFFFFFF); }

    private static int lerp(int a, int b, float f) {
        f = Mth.clamp(f, 0, 1);
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (int) (ar + (br - ar) * f) << 16 | (int) (ag + (bg - ag) * f) << 8 | (int) (ab + (bb - ab) * f);
    }

    private static float hash(int n) { n = (n << 13) ^ n; return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff; }
}
