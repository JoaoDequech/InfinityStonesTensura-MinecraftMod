package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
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
 * The Hollow Warden's own boss bar: a cracked stone plate with bone trim, a heartbeat-pulsing life bar
 * with a white damage trail, cracks that spread as it weakens, a phase notch at half, and the six empty
 * gem sockets of the gauntlet (they flicker with the stones' colours in phase 2). Shakes when hit.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class HollowWardenBossBar {

    private HollowWardenBossBar() {}

    private static final int W = 200, H = 9;
    private static final int[] GEMS = {0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};

    private static final class State {
        float shown = 1F, trail = 1F, last = 1F;
        long hitAt = -100;
        long deadAt = -1;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, Long> FIRST_SEEN = new HashMap<>();
    private static final int TITLE_TICKS = 140;

    static boolean isWarden(BossEvent ev) {
        return ev.getName().getContents() instanceof TranslatableContents tc && tc.getKey().equals("entity.infinity.hollow_warden");
    }

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress e) {
        LerpingBossEvent ev = e.getBossEvent();
        if (!isWarden(ev)) return;
        e.setCanceled(true);
        e.setIncrement(66);
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        GuiGraphics g = e.getGuiGraphics();
        Font font = mc.font;
        long now = mc.level.getGameTime();
        float t = now + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean phase2 = ev.getColor() == BossEvent.BossBarColor.BLUE;

        long first = FIRST_SEEN.computeIfAbsent(ev.getId(), k -> now);
        if (now - first < TITLE_TICKS && !HollowWardenCinematic.active() && now - HollowWardenCinematic.introAt > 200)
            titleCard(g, font, ev.getName().getString(), now - first + e.getPartialTick().getGameTimeDeltaPartialTick(false));
        State st = STATES.computeIfAbsent(ev.getId(), k -> new State());
        if (STATES.size() > 8) STATES.keySet().removeIf(k -> !k.equals(ev.getId()));
        float prog = Mth.clamp(ev.getProgress(), 0F, 1F);
        if (prog < st.last - 0.0005F) st.hitAt = now;
        st.last = prog;
        st.shown += (prog - st.shown) * 0.35F;
        if (now - st.hitAt > 12) st.trail += (st.shown - st.trail) * 0.08F;   // trail waits, then drains
        if (st.trail < st.shown) st.trail = st.shown;

        int cx = e.getX() + 91;
        int x = cx - W / 2, y = e.getY() + 32;
        float since = now - st.hitAt + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float hp0 = st.shown;
        float per0 = Mth.lerp(1F - hp0, 28F, 10F), tb0 = (t % per0) / per0;
        float beat0 = (float) Math.exp(-Math.pow((tb0 - 0.15F) * 12F, 2)) + 0.4F * (float) Math.exp(-Math.pow((tb0 - 0.45F) * 8F, 2));
        if (st.deadAt < 0) dread(g, mc.getWindow().getGuiScaledWidth(), beat0, hp0, phase2);
        if (hp0 < 0.3F && st.deadAt < 0) {                                  // near death it can't keep still
            float k = (0.3F - hp0) / 0.3F;
            x += Math.round((hash((int) (t * 1.7F)) - 0.5F) * 2F * k);
            y += Math.round((hash((int) (t * 1.3F) + 77) - 0.5F) * 2F * k);
        }
        if (since < 8) {
            float k = 1F - since / 8F;
            x += (int) (Mth.sin(t * 9.1F) * 3F * k);
            y += (int) (Mth.cos(t * 7.3F) * 2F * k);
        }

        if (prog <= 0.0005F && st.deadAt < 0) st.deadAt = now;
        float dying = st.deadAt < 0 ? -1F : now - st.deadAt + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (dying >= 0F) {
            deathBar(g, font, ev.getName().getString(), x, y, cx, dying, t);
            return;
        }

        // --- which stone it is gathering right now (the telegraph): only that socket burns
        int active = activeStone(mc);

        // --- frame: wings of bone at both ends, iron rail with gold rivets, chains, the crowned skull in the middle
        float flare = Math.max(0F, 1F - since / 10F);
        frame(g, x, y, t, phase2, flare);

        // --- name over the skull's crown, amber with a dark halo; phase mark
        String name = ev.getName().getString();
        int nw = font.width(name);
        int amber = phase2 ? 0xFFB8D4FF : 0xFFE0B070;
        String shownName = corrupt(name, t, 1F - hp0 + (since < 10 ? 0.5F : 0F));
        g.drawString(font, shownName, cx - nw / 2 + 1, y - 31 + 1, 0xFF120806, false);
        if (hash((int) (t / 3F) + 5) > 0.7F)
            g.drawString(font, shownName, cx - nw / 2 - 1, y - 31, 0x90FF1020, false);   // chromatic tear
        g.drawString(font, shownName, cx - nw / 2, y - 31, amber, false);
        if (phase2) g.drawString(font, "II", cx + nw / 2 + 5, y - 31, 0xFFFF5050, false);
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF050304);

        // --- damage trail (white, drains after a pause), then the life bar
        int trailW = (int) (W * st.trail), lifeW = (int) (W * st.shown);
        if (trailW > lifeW) g.fill(x + lifeW, y, x + trailW, y + H, 0xFFF4EEE0);
        float hp = st.shown;
        float period = Mth.lerp(1F - hp, 28F, 10F);
        float tb = (t % period) / period;
        float beat = (float) Math.exp(-Math.pow((tb - 0.15F) * 12F, 2)) + 0.4F * (float) Math.exp(-Math.pow((tb - 0.45F) * 8F, 2));
        int top = phase2 ? lerpColor(0xFF5A86C8, 0xFFB8D8FF, beat) : lerpColor(0xFFB0281E, 0xFFFF6A3C, beat);
        int bottom = phase2 ? 0xFF1C2E52 : 0xFF4A0A08;
        if (lifeW > 0) {
            g.fillGradient(x, y, x + lifeW, y + H, top, bottom);
            g.fill(x, y, x + lifeW, y + 1, 0x60FFFFFF);                      // wet highlight
            g.fill(x + lifeW - 1, y, x + lifeW, y + H, 0xFFFFE0C0);           // hot edge
            veins(g, x, y, lifeW, beat, phase2);
            drips(g, x, y, lifeW, t, phase2);
        }

        // --- cracks spread as it weakens (fixed pattern, revealed by missing health)
        int cracks = (int) ((1F - hp) * 14) + (phase2 ? 4 : 0);
        for (int k = 0; k < cracks; k++) {
            int cx0 = x + 8 + (int) (hash(k * 7 + 1) * (W - 16));
            int cy0 = y + (int) (hash(k * 13 + 3) * H);
            int len = 3 + (int) (hash(k * 17 + 5) * 6);
            for (int i = 0; i < len; i++) {
                int px = cx0 + i * (hash(k + 11) > 0.5F ? 1 : -1);
                int py = cy0 + (int) (Mth.sin(i * 1.7F + k) * 1.5F);
                if (py >= y && py < y + H) g.fill(px, py, px + 1, py + 1, 0xC0080404);
            }
        }

        // --- phase notch at half
        g.fill(x + W / 2, y - 3, x + W / 2 + 1, y + H + 3, 0xFFC4956A);

        // --- the six sockets of the gauntlet, each holding a cut gem (ghostly in phase 1, burning in phase 2)
        for (int k = 0; k < 6; k++) {
            int sx = cx - 55 + k * 22, sy = y + H + 10;
            float lit;
            float base = phase2 ? 0.28F : 0.12F;
            lit = k == active ? 0.75F + 0.25F * Mth.sin(t * 0.9F) : base;   // the stone it is about to use, nothing else
            if (dying >= 0F) lit = dying < 20F ? 1F : 0F;
            gem(g, sx, sy, GEMS[k], lit, t + k * 7);
            if (k == active) {                                                  // a beam of its colour up into the bar
                int al = (int) (90 + 60 * Mth.sin(t * 0.9F));
                g.fill(sx - 1, y + H + 1, sx + 2, sy - 6, (al << 24) | GEMS[k]);
            }
        }
        skull(g, cx, y, t, phase2, flare, active >= 0 ? GEMS[active] : -1, since);
    }

    /** The stone the nearest Hollow Warden is winding up (0..5 in GEMS order), or -1. */
    private static int activeStone(Minecraft mc) {
        if (mc.player == null) return -1;
        for (var en : mc.level.entitiesForRendering()) {
            if (en instanceof com.infinitystones.tensura.entity.boss.HollowWardenEntity w && w.isAlive() && w.distanceTo(mc.player) < 160) {
                var st = HollowWardenDomains.stoneOf(w.getAttackState());
                return st == HollowWardenDomains.Stone.NONE ? -1 : st.ordinal() - 1;
            }
        }
        return -1;
    }

    private static void px(GuiGraphics g, int x, int y, int w, int h, int c) { g.fill(x, y, x + w, y + h, c); }

    /** A dark tide hanging from the top of the screen that swells with its heartbeat, heavier as it nears death. */
    private static void dread(GuiGraphics g, int sw, float beat, float hp, boolean phase2) {
        float k = 0.35F + 0.65F * (1F - hp);
        int tint = phase2 ? 0x02060E : 0x0A0102;
        for (int i = 0; i < 24; i++) {
            float u = 1F - i / 24F;
            int a = (int) (u * u * (60 + 70 * beat) * k);
            g.fill(0, i * 3, sw, i * 3 + 3, (Math.min(a, 220) << 24) | tint);
        }
    }

    /** Black veins under the skin of the bar; they swell on each beat. */
    private static void veins(GuiGraphics g, int x, int y, int lifeW, float beat, boolean phase2) {
        int col = ((int) (90 + 120 * beat) << 24) | (phase2 ? 0x0A1430 : 0x1A0204);
        for (int v = 0; v < 9; v++) {
            int vx = (int) (hash(v * 5 + 2) * 180) + 6, len = 10 + (int) (hash(v * 9 + 4) * 16);
            float yy = y + 2 + hash(v * 3 + 1) * (H - 4);
            for (int i = 0; i < len && vx + i < lifeW; i++) {
                yy += (hash(v * 41 + i) - 0.5F) * 1.4F;
                int py = Mth.clamp((int) yy, y + 1, y + H - 2);
                g.fill(x + vx + i, py, x + vx + i + 1, py + 1, col);
                if (i % 6 == 3 && beat > 0.5F) g.fill(x + vx + i, py - 1, x + vx + i + 1, py, col);
            }
        }
    }

    /** It bleeds: drops gather under the bar, stretch, and fall. */
    private static void drips(GuiGraphics g, int x, int y, int lifeW, float t, boolean phase2) {
        int col = phase2 ? 0x2A4A8A : 0x8A0A08, hi = phase2 ? 0x8AB0FF : 0xE03020;
        for (int d = 0; d < 11; d++) {
            int dx = 4 + (int) (hash(d * 23 + 9) * (W - 8));
            if (dx >= lifeW) continue;
            float cyc = 50F + hash(d * 7 + 3) * 60F, ph = (t + hash(d) * cyc) % cyc;
            int by = y + H + 3;
            if (ph < cyc * 0.6F) {                                          // swelling bead
                int len = (int) (ph / (cyc * 0.6F) * 4F);
                g.fill(x + dx, by, x + dx + 1, by + len, 0xE0000000 | col);
                if (len > 2) g.fill(x + dx - 1, by + len - 1, x + dx + 2, by + len + 1, 0xE0000000 | col);
            } else {                                                        // the drop lets go and falls
                float f = (ph - cyc * 0.6F) / (cyc * 0.4F);
                int fy = by + 4 + (int) (f * f * 28F);
                int a = (int) (230 * (1F - f));
                g.fill(x + dx, fy, x + dx + 1, fy + 2, (a << 24) | col);
                g.fill(x + dx, fy, x + dx + 1, fy + 1, (a << 24) | hi);
            }
        }
    }

    private static final String GLYPHS = "\u2620#%&?!\u2591\u2592\u2593\u00d8\u0416\u046a";

    /** Its name rots: letters flicker into broken glyphs, more often the weaker (or angrier) it is. */
    private static String corrupt(String name, float t, float amount) {
        int slot = (int) (t / 2F);
        StringBuilder b = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean rot = c != ' ' && hash(slot * 31 + i * 7) < amount * 0.18F;
            b.append(rot ? GLYPHS.charAt((int) (hash(slot + i * 13) * GLYPHS.length())) : c);
        }
        return b.toString();
    }

    /** A tapering line of square pixels from (x0,y0) to (x1,y1), thick w0 at the start and w1 at the end. */
    private static void taper(GuiGraphics g, float x0, float y0, float x1, float y1, float w0, float w1, int col) {
        int n = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) + 1;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, w = Mth.lerp(u, w0, w1);
            int xx = (int) Mth.lerp(u, x0, x1), yy = (int) Mth.lerp(u, y0, y1), r = Math.max(0, (int) (w / 2));
            g.fill(xx - r, yy - r, xx + r + 1, yy + r + 1, col);
        }
    }

    /** Iron rail with gold rivets, and at each end a broken wing of bone with torn black membrane, a ram horn and a chain. */
    private static void frame(GuiGraphics g, int x, int y, float t, boolean phase2, float flare) {
        int iron = 0xFF2C2A30, ironHi = 0xFF55525C, gold = 0xFFB08A3A, goldHi = 0xFFE8C46A, bone = 0xFFCFC4A8, boneSh = 0xFF7E7562;
        int memb = phase2 ? 0xE0141C30 : 0xE0180A10;
        px(g, x - 4, y - 4, W + 8, H + 8, 0xF0100C0E);                     // backing
        px(g, x - 4, y - 4, W + 8, 1, ironHi);
        px(g, x - 4, y - 3, W + 8, 2, iron);
        px(g, x - 4, y + H + 1, W + 8, 2, iron);
        px(g, x - 4, y + H + 3, W + 8, 1, 0xFF0A080A);
        for (int k = 0; k <= W; k += 20) {                                  // rivets
            px(g, x + k - 1, y - 3, 2, 2, gold); px(g, x + k - 1, y - 3, 1, 1, goldHi);
            px(g, x + k - 1, y + H + 1, 2, 2, gold); px(g, x + k - 1, y + H + 1, 1, 1, goldHi);
        }
        for (int side = -1; side <= 1; side += 2) {
            float ex = side < 0 ? x - 5 : x + W + 5, ey = y + H / 2F;
            float breathe = Mth.sin(t * 0.06F + (side < 0 ? 0F : 1.3F)) * 1.2F - flare * 2F;
            // four bone fingers fanning out and back, membrane torn between them
            float[][] tips = new float[4][];
            for (int f = 0; f < 4; f++) {
                float a = (-0.55F + f * 0.32F) + breathe * 0.04F;
                float len = 30F - f * 5F;
                tips[f] = new float[]{ex + side * Mth.cos(a) * len, ey + Mth.sin(a) * len * 0.75F - 4F + breathe};
            }
            for (int f = 0; f < 3; f++) {                                   // membrane: fill between two fingers, ragged lower edge
                for (int i = 0; i <= 12; i++) {
                    float u = i / 12F;
                    float ax = Mth.lerp(u, ex, tips[f][0]), ay = Mth.lerp(u, ey, tips[f][1]);
                    float bx = Mth.lerp(u, ex, tips[f + 1][0]), by = Mth.lerp(u, ey, tips[f + 1][1]);
                    float rag = hash(f * 31 + i * 7 + (side < 0 ? 0 : 99)) * 0.35F;
                    taper(g, ax, ay, Mth.lerp(1F - rag, ax, bx), Mth.lerp(1F - rag, ay, by), 1.5F, 1.5F, memb);
                }
            }
            for (int f = 0; f < 4; f++) {
                taper(g, ex, ey, tips[f][0], tips[f][1], 3F, 1F, boneSh);
                taper(g, ex, ey - 1, tips[f][0], tips[f][1] - 1, 2F, 0.5F, bone);
                px(g, (int) tips[f][0] - (side < 0 ? 1 : 0), (int) tips[f][1] - 1, 2, 2, 0xFFE8E0C8);   // claw tip
            }
            // ram horn curling from the rail's end
            for (int i = 0; i < 16; i++) {
                float a = i * 0.36F, r = 7F - i * 0.33F;
                float hx = ex - side * 2 + side * (Mth.sin(a) * r), hy = y - 4 - (1F - Mth.cos(a)) * r * 0.9F;
                px(g, (int) hx - 1, (int) hy - 1, 3 - i / 8, 3 - i / 8, i % 3 == 0 ? 0xFF3A322A : 0xFF5C5044);
            }
            // gold end cap with a socket
            px(g, (int) ex - 3, y - 5, 6, H + 10, iron);
            px(g, (int) ex - 2, y - 4, 4, H + 8, gold);
            px(g, (int) ex - 1, y + H / 2 - 1, 2, 2, 0xFF0A0606);
            // chain hanging under the end, swaying
            float sway = Mth.sin(t * 0.08F + side) * 1.5F;
            for (int l = 0; l < 5; l++) {
                int lx = (int) (ex + side * -10 + sway * l / 4F), ly = y + H + 4 + l * 3;
                px(g, lx - 1, ly, 3, 2, l % 2 == 0 ? 0xFF6A6672 : 0xFF3E3B44);
            }
        }
    }

    /** The Warden's face over the centre of the bar: hood, bone skull, burning sockets, broken gold crown, horns. */
    private static void skull(GuiGraphics g, int cx, int y, float t, boolean phase2, float flare, int stone, float since) {
        int hood = 0xFF0C0A0E, boneC = 0xFFD6CCB0, boneS = 0xFF8E8470, gold = 0xFFB08A3A, goldHi = 0xFFE8C46A;
        int top = y - 12;
        for (int side = -1; side <= 1; side += 2) {                         // horns behind the hood
            for (int i = 0; i < 14; i++) {
                float a = i * 0.32F, r = 8F - i * 0.4F;
                int hx = (int) (cx + side * (6 + Mth.sin(a) * r)), hy = (int) (top + 4 - (1F - Mth.cos(a)) * r);
                px(g, hx - 1, hy - 1, 3 - i / 7, 3 - i / 7, i % 3 == 0 ? 0xFF3A322A : 0xFF5E5246);
            }
        }
        px(g, cx - 9, top, 18, 20, hood);                                    // hood
        px(g, cx - 10, top + 3, 20, 15, hood);
        px(g, cx - 6, top + 4, 12, 11, boneC);                               // skull
        px(g, cx - 6, top + 4, 12, 2, boneS);                                // brow shadow
        int gape = since < 14 ? Math.round(3F * (1F - since / 14F)) : 0;     // the jaw drops in a silent scream when hit
        if (gape > 0) px(g, cx - 4, top + 15, 8, gape, 0xFF050304);
        px(g, cx - 4, top + 15 + gape, 8, 3, boneC);                         // jaw
        for (int k = -3; k <= 3; k += 2) px(g, cx + k, top + 15 + gape, 1, 3, 0xFF2A2420);   // teeth gaps
        px(g, cx - 1, top + 11, 2, 2, 0xFF2A2420);                           // nose
        int eye = stone >= 0 ? (0xFF000000 | stone) : (phase2 ? 0xFF7FC8FF : 0xFFFF9A3C);
        float burn = 0.6F + 0.4F * Mth.sin(t * 0.2F) + flare;
        for (int side = -1; side <= 1; side += 2) {
            int ex = cx + (side < 0 ? -5 : 2);
            px(g, ex, top + 7, 3, 3, 0xFF050304);                            // socket
            px(g, ex + 1, top + 8, 1, 1, eye);                               // the pupil of light
            int ha = (int) (Mth.clamp(burn, 0F, 1.6F) * 70);
            px(g, ex - 1, top + 6, 5, 5, (ha << 24) | (eye & 0xFFFFFF));
            int tear = (int) ((t * 0.4F + side * 3F) % 9F);                 // light leaks down the cheekbones
            px(g, ex + 1, top + 10, 1, tear, (int) (140 * (1F - tear / 9F)) << 24 | (eye & 0xFFFFFF));
        }
        // broken crown: five uneven spikes, one snapped, an empty socket in the band
        px(g, cx - 7, top - 1, 14, 2, gold);
        px(g, cx - 7, top - 1, 14, 1, goldHi);
        int[] hgt = {4, 6, 8, 2, 5};
        for (int k = 0; k < 5; k++) px(g, cx - 6 + k * 3, top - 1 - hgt[k], 2, hgt[k], k == 3 ? 0xFF6E5A30 : gold);
        px(g, cx - 1, top - 1, 2, 2, 0xFF0A0606);
    }

    /** Cinematic name card the first time the boss bar shows: letters drift in, a bone line grows, the epithet fades. */
    static void titleCard(GuiGraphics g, Font font, String rawName, float a) {
        var mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        float in = Mth.clamp(a / 25F, 0F, 1F), out = Mth.clamp((TITLE_TICKS - a) / 25F, 0F, 1F);
        float al = Math.min(in, out);
        if (al <= 0.02F) return;
        int cy = sh / 3;
        // dark band behind, fading at the edges
        int band = (int) (150 * al);
        for (int k = 0; k < 6; k++) {
            int ins = k * sw / 14;
            g.fill(ins, cy - 26, sw - ins, cy + 30, (band / 6) << 24);
        }
        String name = rawName.toUpperCase(java.util.Locale.ROOT);
        float scale = 3F;
        float spread = (1F - in) * 14F;                                  // letters gather into place
        int total = 0;
        for (char c : name.toCharArray()) total += font.width(String.valueOf(c)) + 1;
        float x = sw / 2F - (total * scale + spread * (name.length() - 1)) / 2F;
        int aa = (int) (255 * al) << 24;
        for (int i = 0; i < name.length(); i++) {
            String ch = String.valueOf(name.charAt(i));
            float jitter = (hash((int) a / 2 + i * 13) - 0.5F) * 2F * (1F - in);
            g.pose().pushPose();
            g.pose().translate(x, cy - 14 + jitter, 0);
            g.pose().scale(scale, scale, 1F);
            g.drawString(font, ch, 1, 1, aa | 0x120806, false);
            g.drawString(font, ch, 0, 0, aa | 0xE8C890, false);
            g.pose().popPose();
            x += (font.width(ch) + 1) * scale + spread;
        }
        // bone line growing from the centre, with an amber heart
        int lw = (int) (Mth.clamp((a - 10F) / 30F, 0F, 1F) * 150);
        g.fill(sw / 2 - lw, cy + 14, sw / 2 + lw, cy + 15, aa | 0x8C8270);
        g.fill(sw / 2 - 2, cy + 12, sw / 2 + 2, cy + 17, aa | 0xC4956A);
        float ea = Mth.clamp((a - 30F) / 20F, 0F, 1F) * out;
        if (ea > 0.05F) {
            String ep = net.minecraft.network.chat.Component.translatableWithFallback("boss.infinity.hollow_warden.epithet", "The Scar of the Six").getString();
            g.drawString(font, ep, sw / 2 - font.width(ep) / 2, cy + 21, ((int) (255 * ea) << 24) | 0xB8A890, false);
        }
    }

    /**
     * The bar dies with it: cracks race across the plate, it splits into shards that fall away, the six gems
     * flare and burst, the name dissolves letter by letter and black smoke curls up from where it was.
     */
    private static void deathBar(GuiGraphics g, Font font, String name, int x, int y, int cx, float d, float t) {
        if (d > 90F) return;
        int fade = (int) (255 * Mth.clamp(1F - (d - 60F) / 30F, 0F, 1F));
        // name: letters vanish in random order, flickering red first
        int nw = font.width(name), nx = cx - nw / 2;
        for (int i = 0; i < name.length(); i++) {
            String ch = String.valueOf(name.charAt(i));
            float gone = hash(i * 31 + 7) * 40F + 5F;
            if (d < gone) {
                int col = d > gone - 8F && ((int) (t * 2) % 2 == 0) ? 0xFF6060 : 0xE0B070;
                g.drawString(font, ch, nx, y - 11, (fade << 24) | col, false);
            }
            nx += font.width(ch);
        }
        if (d < 20F) {                                                      // intact plate, cracks spreading
            g.fill(x - 6, y - 3, x + W + 6, y + H + 3, 0xF0141012);
            g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF050304);
            int n = (int) (d * 3);
            for (int k = 0; k < n; k++) {
                int cx0 = x + (int) (hash(k * 7 + 1) * W), cy0 = y + (int) (hash(k * 13 + 3) * H);
                for (int i = 0; i < 6; i++) g.fill(cx0 + i * (hash(k + 11) > 0.5F ? 1 : -1), cy0 + (int) (Mth.sin(i + k) * 2), cx0 + i * (hash(k + 11) > 0.5F ? 1 : -1) + 1, cy0 + (int) (Mth.sin(i + k) * 2) + 1, 0xFFFF4030);
            }
            if (((int) d) % 4 < 2) g.fill(x, y, x + W, y + H, 0x30FF2010);
        } else {                                                            // shards fall and tumble away
            float s = d - 20F;
            for (int k = 0; k < 26; k++) {
                int w0 = 4 + (int) (hash(k * 5) * 10);
                float sx = x + k * (W / 26F) + (hash(k * 3) - 0.5F) * s * 1.5F;
                float sy = y + s * s * 0.04F * (0.6F + hash(k * 9)) + (hash(k) - 0.5F) * s * 0.4F;
                int col = hash(k * 17) > 0.5F ? 0xFF8C8270 : 0xFF141012;
                g.fill((int) sx, (int) sy, (int) sx + w0, (int) sy + 3, (fade << 24) | (col & 0xFFFFFF));
            }
            for (int k = 0; k < 18; k++) {                                  // black smoke curling up
                float px = x + hash(k * 23) * W + Mth.sin(s * 0.1F + k) * 6F;
                float py = y - s * (0.4F + hash(k * 29) * 0.5F);
                int r = 2 + (int) (s * 0.08F);
                g.fill((int) px - r, (int) py - r, (int) px + r, (int) py + r, ((int) (fade * 0.35F) << 24) | 0x0A0408);
            }
        }
        for (int k = 0; k < 6; k++) {                                       // gems flare, then burst into motes
            int gx = cx - 55 + k * 22, gy = y + H + 10;
            float burst = d - 8F - k * 3F;
            if (burst < 0F) gem(g, gx, gy, GEMS[k], 1F, t + k * 7);
            else if (burst < 30F) {
                for (int m = 0; m < 8; m++) {
                    float a = m * Mth.TWO_PI / 8F + k;
                    int px = gx + (int) (Mth.cos(a) * burst * 1.4F), py = gy + (int) (Mth.sin(a) * burst * 1.4F) + (int) (burst * burst * 0.02F);
                    int al = (int) (255 * (1F - burst / 30F));
                    g.fill(px, py, px + 2, py + 2, (al << 24) | GEMS[k]);
                }
                if (burst < 4F) g.fill(gx - 8, gy - 8, gx + 9, gy + 11, ((int) (200 * (1F - burst / 4F)) << 24) | 0xFFFFFF);
            }
        }
    }

    /** A cut gem in a bone-gold bezel: dark outline, facets, table, sparkle, soft halo. 11x13 px. */
    private static void gem(GuiGraphics g, int x, int y, int rgb, float lit, float t) {
        // bezel
        g.fill(x - 6, y - 5, x + 7, y + 8, 0xFF2A2218);
        g.fill(x - 5, y - 6, x + 6, y + 9, 0xFF2A2218);
        g.fill(x - 5, y - 4, x + 6, y + 7, 0xFF8C7A58);
        g.fill(x - 4, y - 5, x + 5, y + 8, 0xFF8C7A58);
        g.fill(x - 4, y - 4, x + 5, y + 7, 0xFF0A0606);
        if (lit > 0.3F) {                                                   // halo
            int ha = (int) (70 * (lit - 0.3F) / 0.7F);
            g.fill(x - 8, y - 7, x + 9, y + 10, (ha / 3 << 24) | rgb);
            g.fill(x - 7, y - 8, x + 8, y + 11, (ha / 3 << 24) | rgb);
        }
        int base = lerpColor(0xFF0A0606, 0xFF000000 | rgb, lit);
        int dark = lerpColor(0xFF050303, 0xFF000000 | dim(rgb, 0.45F), lit);
        int light = lerpColor(0xFF141010, 0xFF000000 | lerpRgb(rgb, 0xFFFFFF, 0.45F), lit);
        // pointed oval: rows of the stone (width per row), facet split down the middle
        int[] rows = {1, 3, 5, 7, 7, 7, 7, 5, 3, 1};
        for (int r = 0; r < rows.length; r++) {
            int hw = rows[r] / 2, yy = y - 3 + r;
            for (int c = -hw; c <= hw; c++) {
                int col = c < 0 ? (r < 5 ? light : base) : (r < 5 ? base : dark);
                if (r == 3 || r == 4) col = (c > -2 && c < 2) ? light : col;          // the table
                g.fill(x + c, yy, x + c + 1, yy + 1, col);
            }
        }
        if (lit > 0.4F) {                                                   // a sparkle that travels across the facets
            int sp = (int) ((t * 0.25F) % 14) - 4;
            if (sp >= -2 && sp <= 2) g.fill(x + sp, y - 1 + Math.abs(sp), x + sp + 1, y + Math.abs(sp), 0xFFFFFFFF);
            g.fill(x - 2, y - 1, x - 1, y, 0xE0FFFFFF);
        }
    }

    private static int lerpRgb(int a, int b, float k) {
        return lerpColor(0xFF000000 | a, 0xFF000000 | b, k) & 0xFFFFFF;
    }

    private static float hash(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff;
    }

    private static int dim(int rgb, float k) {
        return ((int) (((rgb >> 16) & 255) * k) << 16) | ((int) (((rgb >> 8) & 255) * k) << 8) | (int) ((rgb & 255) * k);
    }

    private static int lerpColor(int a, int b, float k) {
        k = Mth.clamp(k, 0F, 1F);
        int aa = (a >>> 24), ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24), br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) Mth.lerp(k, aa, ba) << 24) | ((int) Mth.lerp(k, ar, br) << 16) | ((int) Mth.lerp(k, ag, bg) << 8) | (int) Mth.lerp(k, ab, bb);
    }
}
