package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.space.SpaceTankBlockEntity;
import com.infinitystones.tensura.compat.create.space.SpaceTankHorizontalBlockEntity;
import com.infinitystones.tensura.compat.create.space.SpaceVaultBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Space Tank: the fluid inside drawn half see-through in its own texture and colour, with a double helix of motes and a
 *  lens on the lid tinted to match. Space Vault: the round lock on the front and its slowly turning dial. */
public final class SpaceStorageRenderers {
    private static final int FULL = LightTexture.FULL_BRIGHT;
    private static final float PX = 1 / 16f;

    static TextureAtlasSprite sprite(net.minecraft.resources.ResourceLocation rl) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(rl);
    }

    /** Colour the motes and lens take from the fluid: its tint, or a best guess when the texture carries the colour. */
    static int colorOf(FluidStack fs, int tint) {
        if ((tint & 0xFFFFFF) != 0xFFFFFF) return tint & 0xFFFFFF;
        if (fs.is(FluidTags.LAVA)) return 0xFF8A2A;
        String id = BuiltInRegistries.FLUID.getKey(fs.getFluid()).getPath();
        if (id.contains("experience") || id.contains("xp")) return 0x9CFF5A;
        int mc = fs.getFluid().defaultFluidState().createLegacyBlock().getBlock().defaultMapColor().col;
        return mc != 0 ? mc : 0x4B9DFF;
    }

    public static final class Tank extends SafeBlockEntityRenderer<SpaceTankBlockEntity> {
        public Tank(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(SpaceTankBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            FilteringRenderer.renderOnBlockEntity(be, pt, ms, buf, light, overlay);
            if (!be.isController()) return;
            Direction.Axis ax = be instanceof SpaceTankHorizontalBlockEntity h ? h.axis() : Direction.Axis.Y;
            int[] sz = be instanceof SpaceTankHorizontalBlockEntity h ? h.size() : new int[]{Math.max(1, be.getWidth()), Math.max(1, be.getHeight()), Math.max(1, be.getWidth())};
            float t = AnimationTickHolder.getRenderTime(be.getLevel()) / 20f;
            FluidStack fs = be.displayFluid();
            int rgb = 0x4B9DFF;
            VertexConsumer vc = buf.getBuffer(RenderType.translucent());
            // inner margins: 3 px at the capped ends of the long axis, 2 px elsewhere
            float mx = (ax == Direction.Axis.X ? 3 : 2) * PX, my = (ax == Direction.Axis.Y ? 3 : 2) * PX, mz = (ax == Direction.Axis.Z ? 3 : 2) * PX;
            if (!fs.isEmpty()) {
                var ext = IClientFluidTypeExtensions.of(fs.getFluid());
                TextureAtlasSprite still = sprite(ext.getStillTexture(fs));
                int tint = ext.getTintColor(fs);
                rgb = colorOf(fs, tint);
                float fill = be.displayFill(pt);
                float lo = my, hi = sz[1] - my;
                float top = Math.max(lo + 0.05f, lo + (hi - lo) * fill + Mth.sin(t * 2.2f) * 0.03f);
                int fl = LightTexture.pack(Math.max(LightTexture.block(light), fs.getFluid().getFluidType().getLightLevel(fs)), LightTexture.sky(light));
                int argb = (0x9C << 24) | (tint & 0xFFFFFF);
                box(vc, ms.last(), still, mx, lo, mz, sz[0] - mx, top, sz[2] - mz, argb, fl);
                motes(vc, ms, ax, sz, new float[]{mx, my, mz}, top, t, rgb);
            }
            lens(vc, ms, ax, sz, t, rgb);
        }

        /** Two strands of glowing motes spiralling along the tank's long axis, only below the fluid surface. */
        private static void motes(VertexConsumer vc, PoseStack ms, Direction.Axis ax, int[] sz, float[] m, float top, float t, int rgb) {
            TextureAtlasSprite mote = sprite(InfinityStones.id("block/space/tank_mote"));
            Quaternionf cam = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
            int ai = ax.ordinal();                      // X=0, Y=1, Z=2
            int bi = ai == 1 ? 0 : 1, ci = ai == 2 ? 0 : 2;
            float cross = Math.min(sz[bi], sz[ci]);
            float R = cross / 2f - 4.5f * PX, cb = sz[bi] / 2f, cc = sz[ci] / 2f;
            float a0 = m[ai] + PX, len = sz[ai] - 2 * m[ai] - 2 * PX;
            int n = Math.max(6, (int) (len * 14));
            float s = (0.05f + 0.0f) * (cross > 1 ? 1.6f : 1f);
            for (int strand = 0; strand < 2; strand++) for (int k = 0; k < n; k++) {
                float f = (k + (t * 0.35f % 1f)) / n;
                double a = strand * Math.PI + f * Math.PI * 2 * 1.2 * Math.max(1, len) + t * 1.6;
                float[] p = new float[3];
                p[ai] = a0 + len * f;
                p[bi] = cb + (float) Math.cos(a) * R;
                p[ci] = cc + (float) Math.sin(a) * R;
                if (p[1] > top - PX) continue;
                float ss = s * (0.8f + 0.4f * (0.5f + 0.5f * Mth.sin(f * 20 + t * 6)));
                ms.pushPose();
                ms.translate(p[0], p[1], p[2]);
                ms.mulPose(cam);
                Matrix4f mat = ms.last().pose();
                int col = 0xE0 << 24 | rgb;
                v(vc, ms.last(), mat, -ss, -ss, 0, mote.getU0(), mote.getV1(), col, FULL);
                v(vc, ms.last(), mat, ss, -ss, 0, mote.getU1(), mote.getV1(), col, FULL);
                v(vc, ms.last(), mat, ss, ss, 0, mote.getU1(), mote.getV0(), col, FULL);
                v(vc, ms.last(), mat, -ss, ss, 0, mote.getU0(), mote.getV0(), col, FULL);
                ms.popPose();
            }
        }

        /** Turning lens on the lid (the capped end of a lying tank), tinted with the fluid colour. */
        private static void lens(VertexConsumer vc, PoseStack ms, Direction.Axis ax, int[] sz, float t, int rgb) {
            TextureAtlasSprite sw = sprite(InfinityStones.id("block/space/void_swirl"));
            float s = (Math.min(sz[0], sz[2]) > 1 || ax != Direction.Axis.Y && sz[1] > 1 ? 3 : 2) * PX;
            ms.pushPose();
            switch (ax) {
                case X -> { ms.translate(sz[0] + 1.35f * PX, sz[1] / 2f, sz[2] / 2f); ms.mulPose(Axis.ZP.rotationDegrees(-90)); }
                case Z -> { ms.translate(sz[0] / 2f, sz[1] / 2f, -1.35f * PX); ms.mulPose(Axis.XP.rotationDegrees(-90)); }
                default -> ms.translate(sz[0] / 2f, sz[1] + 1.35f * PX, sz[2] / 2f);
            }
            ms.mulPose(Axis.YP.rotation(t * 0.8f));
            int col = 0xFF << 24 | rgb;
            for (int k = 0; k < 2; k++) {   // square + square at 45 = octagon
                ms.mulPose(Axis.YP.rotationDegrees(45 * k));
                Matrix4f mat = ms.last().pose();
                v(vc, ms.last(), mat, -s, 0, -s, sw.getU0(), sw.getV0(), col, FULL);
                v(vc, ms.last(), mat, -s, 0, s, sw.getU0(), sw.getV1(), col, FULL);
                v(vc, ms.last(), mat, s, 0, s, sw.getU1(), sw.getV1(), col, FULL);
                v(vc, ms.last(), mat, s, 0, -s, sw.getU1(), sw.getV0(), col, FULL);
            }
            ms.popPose();
        }

        @Override
        public boolean shouldRenderOffScreen(SpaceTankBlockEntity be) { return true; }
    }

    public static final class Vault extends SafeBlockEntityRenderer<SpaceVaultBlockEntity> {
        public Vault(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(SpaceVaultBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            FilteringRenderer.renderOnBlockEntity(be, pt, ms, buf, light, overlay);
            if (!be.isController()) return;
            int R = Math.min(3, be.radius());
            float t = AnimationTickHolder.getRenderTime(be.getLevel()) / 20f;
            ms.pushPose();
            switch (be.longAxis()) {
                case X -> { ms.translate(0, 0, R); ms.mulPose(Axis.YP.rotationDegrees(90)); }
                case Y -> { ms.translate(0, be.length(), 0); ms.mulPose(Axis.XP.rotationDegrees(90)); }   // lock on the top hatch
                default -> {}
            }
            ms.translate(R / 2f - 0.5f, R / 2f - 0.5f, 0);
            var state = be.getBlockState();
            CachedBuffers.partial(SpacePartials.VAULT_LOCK[R - 1], state).light(light).renderInto(ms, buf.getBuffer(RenderType.cutout()));
            ms.translate(0.5f, 0.5f, 0);
            ms.mulPose(Axis.ZP.rotationDegrees(t * 18f));
            ms.translate(-0.5f, -0.5f, 0);
            CachedBuffers.partial(SpacePartials.VAULT_DIAL[R - 1], state).light(SpaceRenderers.glow(light)).renderInto(ms, buf.getBuffer(RenderType.cutout()));
            ms.popPose();
        }
    }

    // ------------------------------------------------------------------ geometry

    private static void v(VertexConsumer vc, PoseStack.Pose p, Matrix4f m, float x, float y, float z, float u, float vv, int argb, int light) {
        vc.addVertex(m, x, y, z).setColor(argb).setUv(u, vv).setLight(light).setNormal(p, 0, 1, 0);
    }

    /** Box with every face tiled one texture per block and drawn from both sides (seen through the glass from any angle). */
    static void box(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s, float x0, float y0, float z0, float x1, float y1, float z1, int argb, int light) {
        Matrix4f m = p.pose();
        for (float a = x0; a < x1; a = next(a, x1)) for (float b = y0; b < y1; b = next(b, y1)) {
            float a2 = next(a, x1), b2 = next(b, y1);
            face(vc, p, m, s, new float[][]{{a, b, z0}, {a2, b, z0}, {a2, b2, z0}, {a, b2, z0}}, a, b, a2, b2, argb, light);
            face(vc, p, m, s, new float[][]{{a, b, z1}, {a2, b, z1}, {a2, b2, z1}, {a, b2, z1}}, a, b, a2, b2, argb, light);
        }
        for (float a = z0; a < z1; a = next(a, z1)) for (float b = y0; b < y1; b = next(b, y1)) {
            float a2 = next(a, z1), b2 = next(b, y1);
            face(vc, p, m, s, new float[][]{{x0, b, a}, {x0, b, a2}, {x0, b2, a2}, {x0, b2, a}}, a, b, a2, b2, argb, light);
            face(vc, p, m, s, new float[][]{{x1, b, a}, {x1, b, a2}, {x1, b2, a2}, {x1, b2, a}}, a, b, a2, b2, argb, light);
        }
        for (float a = x0; a < x1; a = next(a, x1)) for (float b = z0; b < z1; b = next(b, z1)) {
            float a2 = next(a, x1), b2 = next(b, z1);
            face(vc, p, m, s, new float[][]{{a, y1, b}, {a2, y1, b}, {a2, y1, b2}, {a, y1, b2}}, a, b, a2, b2, argb, light);
        }
    }

    private static float next(float a, float max) {
        return Math.min(max, (float) Math.floor(a + 1e-4f) + 1f);
    }

    private static void face(VertexConsumer vc, PoseStack.Pose p, Matrix4f m, TextureAtlasSprite s, float[][] q,
                             float a, float b, float a2, float b2, int argb, int light) {
        float fa = a - (float) Math.floor(a + 1e-4f), fb = b - (float) Math.floor(b + 1e-4f);
        float fa2 = fa + (a2 - a), fb2 = fb + (b2 - b);
        float u0 = Mth.lerp(fa, s.getU0(), s.getU1()), u1 = Mth.lerp(fa2, s.getU0(), s.getU1());
        float v0 = Mth.lerp(1 - fb2, s.getV0(), s.getV1()), v1 = Mth.lerp(1 - fb, s.getV0(), s.getV1());
        float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
        for (int i = 0; i < 4; i++) v(vc, p, m, q[i][0], q[i][1], q[i][2], uv[i][0], uv[i][1], argb, light);
        for (int i = 3; i >= 0; i--) v(vc, p, m, q[i][0], q[i][1], q[i][2], uv[i][0], uv[i][1], argb, light);
    }

    private SpaceStorageRenderers() {}
}
