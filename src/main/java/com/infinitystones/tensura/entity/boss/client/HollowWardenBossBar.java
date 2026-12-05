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
        e.setIncrement(38);
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        GuiGraphics g = e.getGuiGraphics();
        Font font = mc.font;
        long now = mc.level.getGameTime();
        float t = now + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean phase2 = ev.getColor() == BossEvent.BossBarColor.BLUE;

        long first = FIRST_SEEN.computeIfAbsent(ev.getId(), k -> now);
        if (now - first < TITLE_TICKS) titleCard(g, font, ev, now - first + e.getPartialTick().getGameTimeDeltaPartialTick(false));
        State st = STATES.computeIfAbsent(ev.getId(), k -> new State());
        if (STATES.size() > 8) STATES.keySet().removeIf(k -> !k.equals(ev.getId()));
        float prog = Mth.clamp(ev.getProgress(), 0F, 1F);
        if (prog < st.last - 0.0005F) st.hitAt = now;
        st.last = prog;
        st.shown += (prog - st.shown) * 0.35F;
        if (now - st.hitAt > 12) st.trail += (st.shown - st.trail) * 0.08F;   // trail waits, then drains
        if (st.trail < st.shown) st.trail = st.shown;

        int cx = e.getX() + 91;
        int x = cx - W / 2, y = e.getY() + 12;
        float since = now - st.hitAt + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (since < 8) {
            float k = 1F - since / 8F;
            x += (int) (Mth.sin(t * 9.1F) * 3F * k);
            y += (int) (Mth.cos(t * 7.3F) * 2F * k);
        }

        // --- name: amber, with a dark halo; phase mark
        String name = ev.getName().getString();
        int nw = font.width(name);
        int amber = phase2 ? 0xFFB8D4FF : 0xFFE0B070;
        g.drawString(font, name, cx - nw / 2 + 1, y - 11 + 1, 0xFF120806, false);
        g.drawString(font, name, cx - nw / 2, y - 11, amber, false);
        if (phase2) {
            String ph = "II";
            g.drawString(font, ph, cx + nw / 2 + 6, y - 11, 0xFFFF5050, false);
        }

        // --- plate: jagged stone, bone trim
        g.fill(x - 6, y - 3, x + W + 6, y + H + 3, 0xF0141012);
        g.fill(x - 4, y - 4, x + W + 4, y - 3, 0xFF8C8270);
        g.fill(x - 4, y + H + 3, x + W + 4, y + H + 4, 0xFF5E5648);
        for (int k = 0; k < 2; k++) {                       // horned end caps
            int ex = k == 0 ? x - 9 : x + W + 6;
            g.fill(ex, y - 1, ex + 3, y + H + 1, 0xFF8C8270);
            g.fill(k == 0 ? ex - 2 : ex + 3, y + 2, k == 0 ? ex : ex + 5, y + H - 2, 0xFF6A6254);
        }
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

        // --- six empty sockets of the gauntlet
        for (int k = 0; k < 6; k++) {
            int sx = cx - 50 + k * 20, sy = y + H + 8;
            g.fill(sx - 3, sy - 1, sx + 4, sy + 2, 0xFF8C8270);
            g.fill(sx - 1, sy - 3, sx + 2, sy + 4, 0xFF8C8270);
            int fillC = 0xFF0A0606;
            if (phase2) {
                float fl = 0.5F + 0.5F * Mth.sin(t * 0.3F + k * 1.1F);
                fillC = lerpColor(0xFF0A0606, 0xFF000000 | GEMS[k], fl * (hash((int) (t / 3) + k) > 0.25F ? 1F : 0.2F));
            } else if (((int) (t / 20) % 6) == k) {
                fillC = 0xFF000000 | dim(GEMS[k], 0.35F);                  // a faint ghost of one stone at a time
            }
            g.fill(sx - 2, sy, sx + 3, sy + 1, fillC);
            g.fill(sx, sy - 2, sx + 1, sy + 3, fillC);
        }
    }

    /** Cinematic name card the first time the boss bar shows: letters drift in, a bone line grows, the epithet fades. */
    private static void titleCard(GuiGraphics g, Font font, LerpingBossEvent ev, float a) {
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
        String name = ev.getName().getString().toUpperCase(java.util.Locale.ROOT);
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
