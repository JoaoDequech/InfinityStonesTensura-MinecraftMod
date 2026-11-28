package com.infinitystones.tensura.skill.ability.extra.fear.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Small immediate-mode drawing kit (gradients, discs, rings, lines) for the fear screens and overlays. */
final class FearGfx {
    static int argb(float a, int rgb) { return (Mth.clamp((int) (a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF); }

    /**
     * All shapes go through the GUI's own batched buffer (RenderType.gui, same path as GuiGraphics.fill). Quads must be
     * counter-clockwise on screen (like fill): the GUI culls back faces, which hid the darkness rings before. "additive" is kept for callers; it now blends normally.
     */
    private static VertexConsumer vc(GuiGraphics g) { return g.bufferSource().getBuffer(RenderType.gui()); }

    private static void quad(VertexConsumer v, Matrix4f m, float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3) {
        v.addVertex(m, x0, y0, 0F).setColor(c0);
        v.addVertex(m, x1, y1, 0F).setColor(c1);
        v.addVertex(m, x2, y2, 0F).setColor(c2);
        v.addVertex(m, x3, y3, 0F).setColor(c3);
    }

    /** Filled ellipse with a colour at the centre and another at the rim. */
    static void disc(GuiGraphics g, float cx, float cy, float rx, float ry, int inner, int outer, int segs, boolean additive) {
        Matrix4f m = g.pose().last().pose();
        VertexConsumer v = vc(g);
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2 * i / segs, a1 = Math.PI * 2 * (i + 1) / segs;
            quad(v, m, cx, cy, inner, cx, cy, inner,
                    cx + (float) Math.cos(a1) * rx, cy + (float) Math.sin(a1) * ry, outer,
                    cx + (float) Math.cos(a0) * rx, cy + (float) Math.sin(a0) * ry, outer);
        }
        g.flush();
    }

    /** Concentric elliptical rings: radii[i] / colours[i]; the last ring is drawn out to {@code far} with the last colour. */
    static void rings(GuiGraphics g, float cx, float cy, float[] radii, int[] colors, float xs, int segs) {
        Matrix4f m = g.pose().last().pose();
        VertexConsumer v = vc(g);
        for (int k = 0; k < radii.length - 1; k++) {
            float r0 = radii[k], r1 = radii[k + 1];
            for (int i = 0; i < segs; i++) {
                double a0 = Math.PI * 2 * i / segs, a1 = Math.PI * 2 * (i + 1) / segs;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                quad(v, m, cx + c0 * r0 * xs, cy + s0 * r0, colors[k], cx + c1 * r0 * xs, cy + s1 * r0, colors[k],
                        cx + c1 * r1 * xs, cy + s1 * r1, colors[k + 1], cx + c0 * r1 * xs, cy + s0 * r1, colors[k + 1]);
            }
        }
        g.flush();
    }

    /** Thick line as a quad. */
    static void line(GuiGraphics g, float x0, float y0, float x1, float y1, float w, int color) {
        float dx = x1 - x0, dy = y1 - y0, len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 0.01F) return;
        float nx = -dy / len * w * 0.5F, ny = dx / len * w * 0.5F;
        Matrix4f m = g.pose().last().pose();
        VertexConsumer v = vc(g);
        // both windings: the GUI culls back faces and the line direction is arbitrary
        quad(v, m, x0 + nx, y0 + ny, color, x0 - nx, y0 - ny, color, x1 - nx, y1 - ny, color, x1 + nx, y1 + ny, color);
        quad(v, m, x1 + nx, y1 + ny, color, x1 - nx, y1 - ny, color, x0 - nx, y0 - ny, color, x0 + nx, y0 + ny, color);
        g.flush();
    }

    /** Quad with a vertical colour gradient. */
    static void vgrad(GuiGraphics g, float x0, float y0, float x1, float y1, int top, int bottom) {
        quad(vc(g), g.pose().last().pose(), x0, y0, top, x0, y1, bottom, x1, y1, bottom, x1, y0, top);
        g.flush();
    }

    static float easeOutBack(float t) { float c1 = 1.70158F, c3 = c1 + 1; float u = t - 1; return 1 + c3 * u * u * u + c1 * u * u; }

    static float easeOutCubic(float t) { float u = 1 - t; return 1 - u * u * u; }

    static float easeInOut(float t) { return t < 0.5F ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2; }

    static float hash(int a, int b) {
        int h = a * 374761393 + b * 668265263; h = (h ^ (h >>> 13)) * 1274126177; h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private FearGfx() {}
}
