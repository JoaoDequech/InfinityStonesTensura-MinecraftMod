package com.infinitystones.tensura.client.render;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.client.wheel.WheelScreen;
import com.infinitystones.tensura.skill.Stone;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Screen-edge glow in the stone's colour for a moment after a power is cast (pairs with GauntletFx.pulse). */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class CastFx {
    private static final long MS = 420;
    private static long at;
    private static int color;

    static void cast(Stone s) {
        at = Util.getMillis();
        color = s.color();
        com.infinitystones.tensura.fx.GameFeel.triggerShake(0.05F, 5);
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post e) {
        if (at == 0) return;
        float t = (Util.getMillis() - at) / (float) MS;
        if (t >= 1F || t < 0F || Minecraft.getInstance().options.hideGui) return;
        float a = t < 0.15F ? t / 0.15F : 1F - (t - 0.15F) / 0.85F;
        GuiGraphics g = e.getGuiGraphics();
        float w = g.guiWidth(), h = g.guiHeight(), diag = Mth.sqrt(w * w + h * h) / 2F;
        int rgb = color & 0xFFFFFF;
        WheelScreen.ringGrad(g, w / 2, h / 2, diag * (0.62F - 0.08F * a), diag * 1.05F, 0, Mth.TWO_PI, rgb, rgb | ((int) (110 * a) << 24));
    }

    private CastFx() {}
}
