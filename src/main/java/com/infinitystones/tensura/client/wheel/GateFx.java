package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** What the traveller feels going through a rift: a violet-blue flash, light streaks rushing past and an FOV punch. */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GateFx {
    private static final int LEN = 14;
    private static long start = -100;

    static void traversed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) start = mc.level.getGameTime();
        crossedMs = System.currentTimeMillis();
        GateRemote.startBridge();
    }

    private static long crossedMs;

    /** Crossing done by the client itself (same dimension): just the passing flash, nothing to load. */
    static void crossedHere() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) start = mc.level.getGameTime();
    }

    /** Crossing a gate into another dimension: no "loading terrain" screen, the world just swaps (gate chunks are kept loaded). */
    @SubscribeEvent
    public static void noLoadingScreen(net.neoforged.neoforge.client.event.ScreenEvent.Opening e) {
        if (e.getNewScreen() instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen
                && System.currentTimeMillis() - crossedMs < 3000) e.setCanceled(true);
    }

    /** 1 right after crossing, 0 when done. */
    private static float left(float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0F;
        return Mth.clamp(1F - (mc.level.getGameTime() + pt - start) / LEN, 0F, 1F);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        float k = left((float) e.getPartialTick());
        if (k > 0) e.setFOV(e.getFOV() * (1F + 0.35F * k * k));
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        float k = left(e.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (k <= 0) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float cx = w / 2F, cy = h / 2F;
        g.fill(0, 0, w, h, argb(0.75F * k * k, 0xD8E8FF));
        g.fillGradient(0, 0, w, h / 2, argb(0.45F * k, 0x5A2BC8), 0);
        g.fillGradient(0, h / 2, w, h, 0, argb(0.45F * k, 0x2A5BE8));
        // streaks rushing outwards from the centre
        float travel = 1F - k;
        for (int i = 0; i < 40; i++) {
            float ang = hash(i, 1) * Mth.TWO_PI;
            float r0 = (0.15F + 0.85F * ((hash(i, 2) + travel * 1.6F) % 1F)) * Math.max(w, h) * 0.6F;
            float r1 = r0 + 18F + 40F * hash(i, 3);
            float c = Mth.cos(ang), s = Mth.sin(ang);
            line(g, cx + c * r0, cy + s * r0, cx + c * r1, cy + s * r1, argb(0.7F * k, i % 3 == 0 ? 0xFFFFFF : 0x9FD8FF));
        }
    }

    private static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int col) {
        int steps = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) / 2 + 1;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            int x = (int) (x0 + (x1 - x0) * t), y = (int) (y0 + (y1 - y0) * t);
            g.fill(x, y, x + 2, y + 1, col);
        }
    }

    private static float hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static int argb(float a, int rgb) { return (Mth.clamp((int) (a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF); }

    private GateFx() {}
}
