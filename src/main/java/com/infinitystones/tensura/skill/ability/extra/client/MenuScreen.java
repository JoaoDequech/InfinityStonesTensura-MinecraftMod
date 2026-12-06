package com.infinitystones.tensura.skill.ability.extra.client;

import com.infinitystones.tensura.skill.Stone;
import com.infinitystones.tensura.skill.ability.extra.MenuNet;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Radial choice menu in the stone's colour: options around a glowing ring, description under the cursor's choice.
 * When the server sends models (Reincarnate Companion), each option shows its entity as a spinning hologram instead of the
 * icon: drawn into an off-screen image, laid over the menu tinted and see-through, with scanlines and flicker.
 */
public final class MenuScreen extends Screen {
    private final MenuNet.Open msg;
    private final int color;
    private final ItemStack[] icons;
    private final long opened = System.currentTimeMillis();
    private int hover = -1;
    private final float[] grow;
    /** Hologram bodies (null = icon); built once while the screen is open. */
    private final LivingEntity[] models;
    private static TextureTarget dim, bright;

    MenuScreen(MenuNet.Open msg) {
        super(Component.translatable(msg.title()));
        this.msg = msg;
        this.color = Stone.values()[Mth.clamp(msg.stone(), 0, 5)].color() & 0xFFFFFF;
        this.icons = new ItemStack[msg.options().size()];
        this.grow = new float[msg.options().size()];
        for (int i = 0; i < icons.length; i++) {
            ResourceLocation id = ResourceLocation.tryParse(msg.options().get(i).icon());
            var item = id == null ? Items.BARRIER : BuiltInRegistries.ITEM.get(id);
            icons[i] = new ItemStack(item == Items.AIR ? Items.BARRIER : item);
        }
        this.models = new LivingEntity[icons.length];
        for (int i = 0; i < models.length && i < msg.models().size(); i++) models[i] = body(msg.models().get(i));
    }

    private static LivingEntity body(CompoundTag tag) {
        if (tag.isEmpty() || Minecraft.getInstance().level == null) return null;
        try {
            var e = EntityType.create(tag.copy(), Minecraft.getInstance().level).orElse(null);
            if (!(e instanceof LivingEntity le)) return null;
            le.setYRot(180F); le.yBodyRot = le.yBodyRotO = 180F; le.yHeadRot = le.yHeadRotO = 180F; le.setXRot(0F);
            le.hurtTime = 0; le.deathTime = 0;
            return le;
        } catch (Exception ex) { return null; }
    }

    private boolean holo() { for (LivingEntity m : models) if (m != null) return true; return false; }

    @Override public void removed() {
        if (dim != null) { dim.destroyBuffers(); dim = null; }
        if (bright != null) { bright.destroyBuffers(); bright = null; }
    }

    @Override public boolean isPauseScreen() { return false; }

    private float anim() { return Mth.clamp((System.currentTimeMillis() - opened) / 180F, 0, 1); }

    private int radius() { return Math.min(width, height) / 4 + (holo() ? 22 : 10); }

    private int half(int i) { return models[i] != null ? (int) (20 + 10 * grow[i]) : (int) (14 + 6 * grow[i]); }

    private double[] pos(int i, float k) {
        int n = msg.options().size();
        double a = -Math.PI / 2 + Math.PI * 2 * i / n;
        double r = radius() * k;
        return new double[]{width / 2.0 + Math.cos(a) * r, height / 2.0 + Math.sin(a) * r};
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        float k = anim(), ease = 1 - (1 - k) * (1 - k) * (1 - k);
        int cx = width / 2, cy = height / 2;
        g.fill(0, 0, width, height, ((int) (110 * k) << 24));
        float t = (System.currentTimeMillis() % 100000L) / 1000F;
        // glowing rings
        int R = (int) (radius() * ease);
        ring(g, cx, cy, R + 26, 2, (int) (90 * k), t * 0.3F);
        ring(g, cx, cy, R - 26, 1, (int) (70 * k), -t * 0.5F);
        ring(g, cx, cy, 34, 2, (int) (120 * k), t);
        // hover detection: nearest option by angle when the cursor leaves the centre
        hover = -1;
        double dx = mx - cx, dy = my - cy;
        int n = msg.options().size();
        if (dx * dx + dy * dy > 30 * 30 && n > 0) {
            double ang = Math.atan2(dy, dx) + Math.PI / 2;
            if (ang < 0) ang += Math.PI * 2;
            hover = (int) Math.round(ang / (Math.PI * 2) * n) % n;
        }
        for (int i = 0; i < n; i++) {
            grow[i] = Mth.lerp(0.25F, grow[i], i == hover ? 1 : 0);
            double[] p = pos(i, ease);
            int x = (int) p[0], y = (int) p[1];
            int s = half(i);
            boolean sel = msg.options().get(i).selected();
            int glowA = (int) ((40 + 120 * grow[i] + (sel ? 60 : 0)) * k);
            for (int j = 3; j >= 1; j--) g.fill(x - s - j * 2, y - s - j * 2, x + s + j * 2, y + s + j * 2, ((glowA / (j + 1)) << 24) | color);
            g.fill(x - s, y - s, x + s, y + s, ((int) (200 * k) << 24) | 0x0C0A12);
            int edge = ((int) ((150 + 105 * grow[i]) * k) << 24) | (sel ? 0xFFFFFF : color);
            g.fill(x - s, y - s, x + s, y - s + 1, edge); g.fill(x - s, y + s - 1, x + s, y + s, edge);
            g.fill(x - s, y - s, x - s + 1, y + s, edge); g.fill(x + s - 1, y - s, x + s, y + s, edge);
            if (models[i] == null) {
                g.pose().pushPose();
                float sc = 1 + 0.4F * grow[i];
                g.pose().translate(x, y, 0);
                g.pose().scale(sc, sc, 1);
                g.renderItem(icons[i], -8, -8);
                g.pose().popPose();
            }
            Component label = Component.translatable(msg.options().get(i).label());
            int lw = font.width(label);
            g.drawString(font, label, x - lw / 2, y + s + 4, sel ? 0xFFFFFFFF : (0xFF000000 | lighten(color)), true);
        }
        if (holo()) holograms(g, ease, k);
        // centre: title + description of the hovered option
        g.drawCenteredString(font, getTitle(), cx, cy - 10, 0xFF000000 | lighten(color));
        if (hover >= 0) {
            Component d = Component.translatable(msg.options().get(hover).desc());
            var lines = font.split(d, Math.min(260, width - 40));
            int y = cy + radius() + 46;
            for (var l : lines) { g.drawCenteredString(font, l, cx, y, 0xFFEDEDED); y += 10; }
            LivingEntity m = models[hover];
            if (m != null) {
                Component st = m.getType().getDescription().copy().append("  \u00b7  \u2665 " + (int) m.getMaxHealth());
                if (m.isBaby()) st = st.copy().append("  \u00b7  ").append(Component.translatable("infinity.extra.v2d.pet.baby"));
                g.drawCenteredString(font, st, cx, y + 2, 0xFF000000 | lighten(color));
            }
        }
        g.drawCenteredString(font, Component.translatable("infinity.extra.menu.hint"), cx, cy + 4, 0xFF9A9AA8);
    }

    // ------------------------------------------------------------ holograms

    /** Spinning see-through bodies: the hovered one bigger and brighter. A body that fails to draw falls back to its icon. */
    private void holograms(GuiGraphics g, float ease, float k) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
        dim = target(dim, w, h);
        bright = target(bright, w, h);
        g.flush();
        float spin = (System.currentTimeMillis() % 7200L) / 7200F * (float) Math.PI * 2;
        for (TextureTarget tt : new TextureTarget[]{dim, bright}) {
            tt.setClearColor(0, 0, 0, 0);
            tt.clear(Minecraft.ON_OSX);
            tt.bindWrite(true);
            for (int i = 0; i < models.length; i++) {
                if (models[i] == null || (i == hover) != (tt == bright)) continue;
                drawBody(g, i, ease, spin);
            }
        }
        mc.getMainRenderTarget().bindWrite(true);
        long ms = System.currentTimeMillis();
        float flick = 0.88F + 0.12F * Mth.sin(ms / 70F) * Mth.sin(ms / 230F);
        if ((ms / 90) % 37 == 0) flick *= 0.55F; // brief glitch
        int tint = lighten(lighten(color));
        blit(g, dim, tint, 0.55F * flick * k);
        blit(g, bright, lighten(tint), 0.9F * flick * k);
        // scanlines + a sweeping bar over each body
        int line = (int) ((ms / 60) % 3);
        for (int i = 0; i < models.length; i++) {
            if (models[i] == null) continue;
            double[] p = pos(i, ease);
            int x = (int) p[0], y = (int) p[1], s = half(i) - 1;
            int la = (int) ((i == hover ? 40 : 28) * k);
            for (int yy = y - s + line; yy < y + s; yy += 3) g.fill(x - s, yy, x + s, yy + 1, (la << 24) | 0x000000);
            int bar = y - s + (int) (((ms + i * 400) % 1800L) / 1800F * 2 * s);
            g.fill(x - s, bar, x + s, bar + 1, ((int) (70 * k) << 24) | lighten(color));
        }
    }

    private void drawBody(GuiGraphics g, int i, float ease, float spin) {
        LivingEntity m = models[i];
        double[] p = pos(i, ease);
        float size = Math.max(m.getBbHeight(), m.getBbWidth());
        float scale = (half(i) * 1.6F) / Math.max(0.3F, size);
        try {
            Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI).rotateY(spin + i * 0.7F);
            InventoryScreen.renderEntityInInventory(g, (float) p[0], (float) p[1], scale, new Vector3f(0, m.getBbHeight() / 2F, 0), rot, null, m);
        } catch (Exception ex) {
            models[i] = null; // shows the icon from the next frame
            while (!g.pose().clear()) g.pose().popPose();
            Lighting.setupFor3DItems();
        }
    }

    private static TextureTarget target(TextureTarget t, int w, int h) {
        if (t != null && t.width == w && t.height == h) return t;
        if (t != null) t.destroyBuffers();
        return new TextureTarget(w, h, true, Minecraft.ON_OSX);
    }

    /** Lays an off-screen image over the whole screen, tinted and see-through. */
    private void blit(GuiGraphics g, TextureTarget t, int rgb, float alpha) {
        float r = ((rgb >> 16) & 255) / 255F, gr = ((rgb >> 8) & 255) / 255F, b = (rgb & 255) / 255F;
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, t.getColorTextureId());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        Matrix4f m = g.pose().last().pose();
        var buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buf.addVertex(m, 0, 0, 0).setUv(0, 1).setColor(r, gr, b, alpha);
        buf.addVertex(m, 0, height, 0).setUv(0, 0).setColor(r, gr, b, alpha);
        buf.addVertex(m, width, height, 0).setUv(1, 0).setColor(r, gr, b, alpha);
        buf.addVertex(m, width, 0, 0).setUv(1, 1).setColor(r, gr, b, alpha);
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private void ring(GuiGraphics g, int cx, int cy, int r, int th, int alpha, float phase) {
        if (r <= 0 || alpha <= 0) return;
        int segs = 90;
        for (int i = 0; i < segs; i++) {
            if (i % 6 == 5) continue;
            double a = phase + Math.PI * 2 * i / segs;
            int x = cx + (int) (Math.cos(a) * r), y = cy + (int) (Math.sin(a) * r);
            g.fill(x - th, y - th, x + th, y + th, (alpha << 24) | color);
        }
    }

    private static int lighten(int c) {
        int r = (((c >> 16) & 255) + 255) / 2, g = (((c >> 8) & 255) + 255) / 2, b = ((c & 255) + 255) / 2;
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 1) { onClose(); return true; }
        if (hover >= 0) {
            PacketDistributor.sendToServer(new MenuNet.Pick(msg.stone(), msg.node(), hover));
            Minecraft.getInstance().player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.4F);
            onClose();
        }
        return true;
    }
}
