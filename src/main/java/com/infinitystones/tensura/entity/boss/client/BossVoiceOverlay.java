package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.BossVoice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Boss subtitles: the spoken line types itself out under the boss bars. Mad bosses shake, double and stain their
 * letters; calm ones write slowly, steady, with a soft glow. One line at a time (a new line replaces the old one).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class BossVoiceOverlay {
    private BossVoiceOverlay() {}

    private static BossVoice.Line line;
    private static long shownAt;

    static { BossVoice.CLIENT = BossVoiceOverlay::show; }

    public static void show(BossVoice.Line l) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        line = l;
        shownAt = mc.level.getGameTime();
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (line == null || mc.level == null || mc.options.hideGui) return;
        float age = mc.level.getGameTime() - shownAt + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (age > line.life() || age < 0) { line = null; return; }
        GuiGraphics g = e.getGuiGraphics();
        Font font = mc.font;
        String text = Component.translatable(line.key()).getString();
        boolean mad = line.style() == BossVoice.STYLE_MAD;
        float cps = mad ? 1.6F : 0.9F;                                     // characters per tick
        int shown = Math.min(text.length(), (int) (age * cps));
        float fade = Mth.clamp((line.life() - age) / 15F, 0, 1) * Mth.clamp(age / 4F, 0, 1);
        if (fade <= 0.02F) return;
        // subtitles read at a glance, larger than chat, but a long line shrinks to stay on screen
        final float S = Math.min(1.4F, mc.getWindow().getGuiScaledWidth() * 0.9F / Math.max(1, font.width(text) + 20));
        g.pose().pushPose();
        g.pose().scale(S, S, 1);
        int sw = (int) (mc.getWindow().getGuiScaledWidth() / S), sh = (int) (mc.getWindow().getGuiScaledHeight() / S);
        int tw = font.width(text);
        int x0 = sw / 2 - tw / 2, y = (int) (sh * 0.60F);
        int a = (int) (fade * 255);
        int col = line.color();

        // a dark smear behind the words, wider for the mad
        int pad = mad ? 10 : 6;
        g.fillGradient(x0 - pad, y - 4, x0 + tw + pad, y + 12, (int) (fade * 140) << 24, (int) (fade * 90) << 24);
        g.fill(x0 - pad, y + 12, x0 + tw + pad, y + 13, (int) (fade * 120) << 24 | col);

        float t = mc.level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        int x = x0;
        for (int i = 0; i < shown; i++) {
            String ch = String.valueOf(text.charAt(i));
            int cw = font.width(ch);
            float fresh = Mth.clamp((age * cps - i) / 6F, 0, 1);           // newest letters pop in
            int jx = 0, jy = 0;
            if (mad) {
                float k = 0.6F + (Character.isUpperCase(text.charAt(i)) || text.charAt(i) == '!' ? 1.2F : 0);
                jx = Math.round((hash(i * 7 + (int) (t * 2)) - 0.5F) * 2 * k);
                jy = Math.round((hash(i * 13 + (int) (t * 2)) - 0.5F) * 2 * k) - Math.round((1 - fresh) * 3);
                if (hash(i + (int) (t / 3)) > 0.93F) g.drawString(font, ch, x + jx + 1, y + jy, (int) (a * 0.5F) << 24 | 0xFF3070, false);
            } else {
                jy = Math.round((1 - fresh) * -2);
            }
            int c = lerp(0xFFFFFF, col, fresh);
            g.drawString(font, ch, x + jx + 1, y + jy + 1, (int) (a * 0.8F) << 24, false);
            g.drawString(font, ch, x + jx, y + jy, a << 24 | c, false);
            x += cw;
        }
        if (mad && shown < text.length() && ((int) t / 3) % 2 == 0) g.fill(x + 1, y, x + 2, y + 8, a << 24 | col);
        g.pose().popPose();
    }

    private static int lerp(int a, int b, float f) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (int) (ar + (br - ar) * f) << 16 | (int) (ag + (bg - ag) * f) << 8 | (int) (ab + (bb - ab) * f);
    }

    private static float hash(int n) { n = (n << 13) ^ n; return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff; }
}
