package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.StoneTree;
import com.infinitystones.tensura.wheel.WheelClientState;
import com.infinitystones.tensura.wheel.WheelPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Quick-cast bar in the bottom-right corner: the four pinned favourites (wheel key + 1..4) as round glass slots in the
 * power's stone colour, with a cooldown sweep and countdown, and a bright ring flash the moment a power is ready again.
 * Hidden when nothing is pinned or no pinned power is available.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class FavoritesHud {
    private static final long[] READY_AT = new long[4];
    private static final boolean[] WAS_COOLING = new boolean[4];

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null) return;
        WheelPayloads.Entry[] e = new WheelPayloads.Entry[4];
        boolean any = false;
        for (int i = 0; i < 4; i++) {
            String f = WheelActions.favorite(i);
            if (f == null) continue;
            StoneTree.Node n = WheelActions.nodeByMode(f.endsWith("#alt") ? f.substring(0, f.length() - 4) : f);
            if (n == null) continue;
            e[i] = WheelActions.entry(n.stone().ordinal(), n.id());
            any |= e[i] != null;
        }
        if (!any) return;

        GuiGraphics g = event.getGuiGraphics();
        long now = System.currentTimeMillis();
        float sinceSync = (now - WheelClientState.receivedAt()) / 50F; // ticks since the last server update
        int w = g.guiWidth(), h = g.guiHeight();
        float r = 11;
        for (int i = 0; i < 4; i++) {
            float x = w - 16 - (3 - i) * 26, y = h - 42; // above the bottom text line other mods use (FPS counters)
            WheelPayloads.Entry en = e[i];
            if (en == null) { // empty pin: faint socket
                WheelScreen.disc(g, x, y, r, 0x55000000);
                WheelScreen.ring(g, x, y, r - 1, r, 0, Mth.TWO_PI, 0x40FFFFFF);
                continue;
            }
            int col = WheelScreen.color(en.stone());
            float left = Math.max(0F, en.cooldownLeft() - sinceSync);
            float frac = en.cooldownTotal() <= 0 ? 0 : Mth.clamp(left / en.cooldownTotal(), 0, 1);
            boolean cooling = frac > 0;
            if (WAS_COOLING[i] && !cooling) READY_AT[i] = now;
            WAS_COOLING[i] = cooling;

            WheelScreen.ringGrad(g, x, y, 0, r, 0, Mth.TWO_PI, 0xE0101018, (col & 0xFFFFFF) | 0x60000000);
            WheelScreen.disc(g, x, y, r - 2, 0xD00A0A10);
            WheelScreen.icon(g, en, x - 8, y - 8, !cooling);
            if (cooling) {
                WheelScreen.ring(g, x, y, 0, r - 2, 0, Mth.TWO_PI * frac, 0xA0000000);
                String s = left >= 20 ? String.valueOf((int) Math.ceil(left / 20F)) : String.format("%.1f", left / 20F);
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.drawCenteredString(mc.font, s, (int) x, (int) y - 4, 0xFFFFFFFF);
                g.pose().popPose();
            }
            float pulse = 0.5F + 0.5F * Mth.sin(now / 300F + i);
            int edge = cooling ? 0xFF55555E : (col & 0xFFFFFF) | ((int) (200 + 55 * pulse) << 24);
            WheelScreen.ring(g, x, y, r - 1.5F, r, 0, Mth.TWO_PI, edge);
            if (cooling) WheelScreen.ring(g, x, y, r - 1.5F, r, 0, Mth.TWO_PI * (1 - frac), (col & 0xFFFFFF) | 0xFF000000);
            long since = now - READY_AT[i];
            if (READY_AT[i] > 0 && since < 450) { // ready flash: expanding ring
                float t = since / 450F;
                WheelScreen.ring(g, x, y, r + 6 * t, r + 6 * t + 2, 0, Mth.TWO_PI, (col & 0xFFFFFF) | ((int) (220 * (1 - t)) << 24));
            }
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.pose().scale(0.5F, 0.5F, 1);
            g.drawString(mc.font, String.valueOf(i + 1), (int) ((x + r - 5) * 2), (int) ((y + r - 6) * 2), 0xFFE8E8E8, true);
            g.pose().popPose();
        }
    }

    private FavoritesHud() {}
}
