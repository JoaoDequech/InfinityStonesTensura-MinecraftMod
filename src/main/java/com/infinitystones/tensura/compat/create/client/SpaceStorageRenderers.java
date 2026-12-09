package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.space.SpaceTankBlockEntity;
import com.infinitystones.tensura.compat.create.space.SpaceVaultBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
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
            if (!be.isController()) return;
            int W = Math.max(1, be.getWidth()), H = Math.max(1, be.getHeight());
            float t = AnimationTickHolder.getRenderTime(be.getLevel()) / 20f;
            FluidStack fs = be.getTankInventory().getFluid();
            int rgb = 0x4B9DFF;
            VertexConsumer vc = buf.getBuffer(RenderType.translucent());
            if (!fs.isEmpty()) {
                var ext = IClientFluidTypeExtensions.of(fs.getFluid());
                TextureAtlasSprite still = sprite(ext.getStillTexture(fs));
                int tint = ext.getTintColor(fs);
                rgb = colorOf(fs, tint);
                var lerp = be.getFluidLevel();
                float fill = lerp == null ? be.getFillState() : lerp.getValue(pt);
                float lo = 3 * PX, hi = H - 3 * PX;
                float top = Math.max(lo + 0.05f, lo + (hi - lo) * fill + Mth.sin(t * 2.2f) * 0.03f);
                int fl = LightTexture.pack(Math.max(LightTexture.block(light), fs.getFluid().getFluidType().getLightLevel(fs)), LightTexture.sky(light));
                int argb = (0x9C << 24) | (tint & 0xFFFFFF);
                box(vc, ms.last(), still, 2 * PX, lo, 2 * PX, W - 2 * PX, top, W - 2 * PX, argb, fl);
                motes(vc, ms, W, lo, top, t, rgb);
            }
            lens(vc, ms, W, H, t, rgb);
        }

        /** Two strands of glowing motes spiralling up through the fluid. */
        private static void motes(VertexConsumer vc, PoseStack ms, int W, float lo, float top, float t, int rgb) {
            TextureAtlasSprite mote = sprite(InfinityStones.id("block/space/tank_mote"));
            Quaternionf cam = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
            float c = W / 2f, R = W / 2f - 4.5f * PX, h = top - lo - 2 * PX;
            int n = Math.max(6, (int) (h * 14));
            for (int strand = 0; strand < 2; strand++) for (int m = 0; m < n; m++) {
                float f = (m + (t * 0.35f % 1f)) / n;
                float y = lo + PX + h * f;
                if (y > top - PX) continue;
                double a = strand * Math.PI + f * Math.PI * 2 * 1.2 * Math.max(1, h) + t * 1.6;
                float s = (0.05f + 0.035f * (0.5f + 0.5f * Mth.sin(f * 20 + t * 6))) * (W > 1 ? 1.6f : 1f);
                ms.pushPose();
                ms.translate(c + Math.cos(a) * R, y, c + Math.sin(a) * R);
                ms.mulPose(cam);
                Matrix4f mat = ms.last().pose();
                int col = 0xE0 << 24 | rgb;
                v(vc, ms.last(), mat, -s, -s, 0, mote.getU0(), mote.getV1(), col, FULL);
                v(vc, ms.last(), mat, s, -s, 0, mote.getU1(), mote.getV1(), col, FULL);
                v(vc, ms.last(), mat, s, s, 0, mote.getU1(), mote.getV0(), col, FULL);
                v(vc, ms.last(), mat, -s, s, 0, mote.getU0(), mote.getV0(), col, FULL);
                ms.popPose();
            }
        }

        /** Turning lens on the middle of the lid, tinted with the fluid colour. */
        private static void lens(VertexConsumer vc, PoseStack ms, int W, int H, float t, int rgb) {
            TextureAtlasSprite sw = sprite(InfinityStones.id("block/space/void_swirl"));
            float s = (W > 1 ? 3 : 2) * PX;
            ms.pushPose();
            ms.translate(W / 2f, H + 1.35f * PX, W / 2f);
            ms.mulPose(Axis.YP.rotation(t * 0.8f));
            Matrix4f mat = ms.last().pose();
            int col = 0xFF << 24 | rgb;
            for (int k = 0; k < 2; k++) {   // square + square at 45 = octagon
                ms.mulPose(Axis.YP.rotationDegrees(45 * k));
                mat = ms.last().pose();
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
            if (!be.isController()) return;
            int R = Math.min(3, be.radius());
            float t = AnimationTickHolder.getRenderTime(be.getLevel()) / 20f;
            ms.pushPose();
            if (ItemVaultBlock.getVaultBlockAxis(be.getBlockState()) == Direction.Axis.X) {
                ms.translate(0, 0, R);
                ms.mulPose(Axis.YP.rotationDegrees(90));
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
