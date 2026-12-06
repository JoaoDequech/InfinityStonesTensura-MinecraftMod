package com.infinitystones.tensura.skill.ability.extra.fear.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import static com.infinitystones.tensura.skill.ability.extra.fear.client.FearGfx.argb;

/** Immediate-mode widgets for the control room and the portable panel: buttons, sliders, dials, ripples, toasts, scan-lines. */
abstract class FearUi extends Screen {
    static final class Btn {
        int x, y, w, h; Component label; Runnable act; boolean on, danger, slider, dial, hidden; int min, max, value; IntConsumer set; float hover, animV;
        Btn(int x, int y, int w, int h, Component label) { this.x = x; this.y = y; this.w = w; this.h = h; this.label = label; }
        boolean in(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    }

    private static final class Ripple { float x, y; int age; }

    protected final List<Btn> btns = new ArrayList<>();
    private final List<Ripple> ripples = new ArrayList<>();
    protected Component toast = Component.empty();
    protected int toastLeft, openAge;
    protected Btn drag;
    protected final int accent;

    protected FearUi(Component title, int accent) { super(title); this.accent = accent; }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() { openAge++; if (toastLeft > 0) toastLeft--; ripples.removeIf(r -> ++r.age > 14); for (Btn b : btns) { float target = b.dial ? (b.value - b.min) / (float) Math.max(1, b.max - b.min) : 0F; b.animV += (target - b.animV) * 0.18F; } }

    protected abstract void layout();

    @Override
    protected void init() { rebuild(); }

    protected void rebuild() { btns.clear(); layout(); }

    protected Btn add(int x, int y, int w, int h, Component label, boolean on, Runnable act) {
        Btn b = new Btn(x, y, w, h, label); b.on = on; b.act = act; btns.add(b); return b;
    }

    protected Btn slider(int x, int y, int w, Component label, int min, int max, int value, IntConsumer set) {
        Btn b = new Btn(x, y, w, 20, label); b.slider = true; b.min = min; b.max = max; b.value = value; b.set = set; btns.add(b); return b;
    }

    /** A circular dial widget: up = more dangerous, down = easier. Size is square (side x side). */
    protected Btn dial(int x, int y, int side, Component label, int min, int max, int value, IntConsumer set) {
        Btn b = new Btn(x, y, side, side, label); b.dial = true; b.min = min; b.max = max; b.value = value; b.set = set; b.animV = (value - min) / (float) Math.max(1, max - min); btns.add(b); return b;
    }

    protected void say(Component c) { toast = c; toastLeft = 50; }

    protected void click(Btn b, double mx, double my) {
        FearClient.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.25F, 0.6F);
        FearClient.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F + (b.x % 7) * 0.08F, 0.35F);
        Ripple r = new Ripple(); r.x = (float) mx; r.y = (float) my; ripples.add(r);
        say(Component.literal("› ").append(b.label));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn b = btns.get(i);
            if (b.hidden || !b.in(mx, my)) continue;
            if (b.dial) { drag = b; dialDrag(b, mx, my); return true; }
            if (b.slider) { drag = b; slide(b, mx); return true; }
            click(b, mx, my);
            if (b.act != null) b.act.run();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void slide(Btn b, double mx) {
        int v = b.min + Math.round((float) Mth.clamp((mx - b.x) / b.w, 0, 1) * (b.max - b.min));
        if (v != b.value) { b.value = v; if (b.set != null) b.set.accept(v); }
    }

    private void dialDrag(Btn b, double mx, double my) {
        float cx = b.x + b.w * 0.5F, cy = b.y + b.h * 0.5F;
        float dx = (float) (mx - cx), dy = (float) (my - cy);
        float angle = (float) Math.atan2(dy, dx);
        float norm = Mth.clamp((angle + Mth.PI) / Mth.TWO_PI, 0, 1);
        int v = b.min + Math.round(norm * (b.max - b.min));
        if (v != b.value) { b.value = v; if (b.set != null) b.set.accept(v); }
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag != null) { if (drag.dial) dialDrag(drag, mx, my); else slide(drag, mx); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override public boolean mouseReleased(double mx, double my, int button) { drag = null; return super.mouseReleased(mx, my, button); }

    protected void drawBtns(GuiGraphics g, int mx, int my, float pt) {
        for (Btn b : btns) {
            if (b.hidden) continue;
            boolean hov = b.in(mx, my);
            b.hover += ((hov ? 1F : 0F) - b.hover) * 0.35F;
            int base = b.danger ? 0xC02828 : accent;
            if (b.dial) {
                drawDial(g, b, mx, my, base);
            } else if (b.slider) {
                drawSlider(g, b, base);
            } else {
                drawButton(g, b, base);
            }
        }
        for (Ripple r : ripples) {
            float k = r.age / 14F;
            FearGfx.disc(g, r.x, r.y, 6 + k * 40, 6 + k * 40, argb(0F, accent), argb((1F - k) * 0.5F, accent), 18, true);
        }
    }

    // ---- premium slider rendering ----
    private void drawSlider(GuiGraphics g, Btn b, int base) {
        float fill = (b.value - b.min) / (float) Math.max(1, b.max - b.min);
        // track background
        g.fill(b.x, b.y, b.x + b.w, b.y + b.h, argb(0.55F, 0x0A0608));
        // inner bevel highlight (top edge)
        g.fill(b.x + 1, b.y + 1, b.x + b.w - 1, b.y + 2, argb(0.12F, 0xFFFFFF));
        // filled portion with gradient
        int fw = (int) (b.w * fill);
        if (fw > 0) {
            FearGfx.vgrad(g, b.x, b.y + 2, b.x + fw, b.y + b.h - 2, argb(0.7F, base), argb(0.45F, base));
        }
        // thumb indicator
        int tx = b.x + fw - 1;
        g.fill(tx, b.y + 1, tx + 3, b.y + b.h - 1, argb(0.95F, 0xFFE8D0));
        // bottom glow line
        g.fill(b.x, b.y + b.h - 1, b.x + fw, b.y + b.h, argb(0.8F + b.hover * 0.2F, base));
        // label + value
        String valStr = ": " + b.value;
        g.drawString(font, b.label, b.x + 6, b.y + 6, 0xFFE6DCD0, false);
        int lw = font.width(b.label);
        g.drawString(font, valStr, b.x + 6 + lw, b.y + 6, argb(0.7F + fill * 0.3F, base), false);
        // hover border
        if (b.hover > 0.05F) {
            g.fill(b.x, b.y, b.x + b.w, b.y + 1, argb(b.hover * 0.5F, base));
            g.fill(b.x, b.y + b.h - 1, b.x + b.w, b.y + b.h, argb(b.hover * 0.5F, base));
            g.fill(b.x, b.y, b.x + 1, b.y + b.h, argb(b.hover * 0.5F, base));
            g.fill(b.x + b.w - 1, b.y, b.x + b.w, b.y + b.h, argb(b.hover * 0.5F, base));
        }
    }

    // ---- premium dial rendering ----
    private void drawDial(GuiGraphics g, Btn b, int mx, int my, int base) {
        float cx = b.x + b.w * 0.5F, cy = b.y + b.h * 0.5F;
        float r = b.w * 0.42F;
        float fill = b.animV;
        // outer ring
        FearGfx.rings(g, cx, cy, new float[]{r * 0.88F, r}, new int[]{argb(0.3F, 0x1A1018), argb(0.6F + b.hover * 0.3F, base)}, 1F, 32);
        // inner disc background
        FearGfx.disc(g, cx, cy, r * 0.82F, r * 0.82F, argb(0.5F, 0x0C0810), argb(0.35F, 0x0C0810), 32, false);
        // arc fill (danger zone visualization: green→yellow→red as value increases)
        int arcColor;
        if (fill < 0.33F) arcColor = 0x40C870;
        else if (fill < 0.66F) arcColor = 0xD0A040;
        else arcColor = 0xE03040;
        // draw filled arc as a series of small segments
        float startAngle = -Mth.PI * 0.75F;
        float endAngle = startAngle + fill * Mth.PI * 1.5F;
        int segs = Math.max(2, (int) (fill * 24));
        for (int i = 0; i < segs; i++) {
            float a0 = startAngle + (endAngle - startAngle) * i / segs;
            float a1 = startAngle + (endAngle - startAngle) * (i + 1) / segs;
            float ix0 = cx + Mth.cos(a0) * r * 0.55F, iy0 = cy + Mth.sin(a0) * r * 0.55F;
            float ix1 = cx + Mth.cos(a1) * r * 0.55F, iy1 = cy + Mth.sin(a1) * r * 0.55F;
            float ox0 = cx + Mth.cos(a0) * r * 0.78F, oy0 = cy + Mth.sin(a0) * r * 0.78F;
            float ox1 = cx + Mth.cos(a1) * r * 0.78F, oy1 = cy + Mth.sin(a1) * r * 0.78F;
            FearGfx.line(g, (ix0 + ox0) * 0.5F, (iy0 + oy0) * 0.5F, (ix1 + ox1) * 0.5F, (iy1 + oy1) * 0.5F, r * 0.22F, argb(0.8F, arcColor));
        }
        // needle
        float needleAngle = startAngle + fill * Mth.PI * 1.5F;
        float nx = cx + Mth.cos(needleAngle) * r * 0.7F;
        float ny = cy + Mth.sin(needleAngle) * r * 0.7F;
        FearGfx.line(g, cx, cy, nx, ny, 2F, argb(0.95F, 0xFFE8D0));
        // centre dot
        FearGfx.disc(g, cx, cy, 3F, 3F, argb(0.9F, 0xFFE8D0), argb(0.4F, base), 12, false);
        // tick marks at min/mid/max
        for (int t = 0; t <= 4; t++) {
            float ta = startAngle + t * Mth.PI * 1.5F / 4;
            float tix = cx + Mth.cos(ta) * r * 0.82F, tiy = cy + Mth.sin(ta) * r * 0.82F;
            float tox = cx + Mth.cos(ta) * r * 0.92F, toy = cy + Mth.sin(ta) * r * 0.92F;
            FearGfx.line(g, tix, tiy, tox, toy, 1.5F, argb(0.5F, 0xA09088));
        }
        // label below
        g.drawString(font, b.label, b.x + (b.w - font.width(b.label)) / 2, b.y + b.h + 2, 0xFFD0C4B8, false);
        // value inside
        String vs = String.valueOf(b.value);
        g.drawString(font, vs, (int) (cx - font.width(vs) * 0.5F), (int) (cy + r * 0.25F), argb(0.85F, arcColor), false);
    }

    // ---- premium button rendering ----
    /** Draws a label inside maxW: shrinks it down to 70% and, if still too wide, cuts it with an ellipsis (small GUI widths). */
    protected void fitLabel(GuiGraphics g, Component label, int x, int y, int maxW, int color) {
        int tw = font.width(label);
        if (tw <= maxW) { g.drawString(font, label, x, y, color, false); return; }
        float s = Math.max(0.7F, maxW / (float) tw);
        String text = label.getString();
        if (tw * s > maxW) text = font.plainSubstrByWidth(text, (int) (maxW / s) - font.width("…")) + "…";
        g.pose().pushPose();
        g.pose().translate(x, y + (1F - s) * 4F, 0F);
        g.pose().scale(s, s, 1F);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private void drawButton(GuiGraphics g, Btn b, int base) {
        float a = 0.22F + b.hover * 0.35F + (b.on ? 0.28F : 0F);
        // background with subtle gradient
        FearGfx.vgrad(g, b.x, b.y, b.x + b.w, b.y + b.h, argb(a * 0.7F, 0x0E0A0C), argb(a, 0x080406));
        // accent tint overlay
        g.fill(b.x, b.y, b.x + b.w, b.y + b.h, argb(a * 0.4F, base));
        // left accent bar
        g.fill(b.x, b.y, b.x + 2, b.y + b.h, argb(0.55F + b.hover * 0.45F, base));
        // top highlight
        g.fill(b.x + 2, b.y, b.x + b.w, b.y + 1, argb(0.08F + b.hover * 0.12F, 0xFFFFFF));
        // text
        fitLabel(g, b.label, b.x + 8, b.y + (b.h - 8) / 2, b.w - 12, b.on ? 0xFFFFF0D8 : 0xFFD0C4B8);
        // active indicator
        if (b.on) {
            g.fill(b.x + b.w - 8, b.y + 4, b.x + b.w - 4, b.y + b.h - 4, argb(0.9F, 0x70FF90));
            FearGfx.disc(g, b.x + b.w - 6, b.y + b.h * 0.5F, 3F, 3F, argb(0.4F, 0x70FF90), argb(0F, 0x70FF90), 8, true);
        }
        // hover bottom glow
        if (b.hover > 0.05F) g.fill(b.x, b.y + b.h - 1, b.x + (int) (b.w * b.hover), b.y + b.h, argb(0.85F, base));
    }

    protected void scanlines(GuiGraphics g, int x0, int y0, int x1, int y1, float a) {
        for (int y = y0; y < y1; y += 3) g.fill(x0, y, x1, y + 1, argb(a, 0));
        int noise = (int) ((x1 - x0) * (y1 - y0) / 4500F);
        for (int i = 0; i < noise; i++) {
            int x = x0 + (int) (FearGfx.hash(i, openAge + (int) (FearState.ticks)) * (x1 - x0)), y = y0 + (int) (FearGfx.hash(i + 99, openAge + (int) (FearState.ticks)) * (y1 - y0));
            g.fill(x, y, x + 1, y + 1, argb(0.12F, 0xFFFFFF));
        }
    }

    protected void drawToast(GuiGraphics g, int x, int y) {
        if (toastLeft <= 0) return;
        float a = Math.min(1F, toastLeft / 15F);
        g.drawString(font, toast, x, y, argb(a, 0xE8D8C0), true);
    }
}