package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.reality.AetherDistillerBlockEntity;
import com.infinitystones.tensura.compat.create.reality.RealityFanBlockEntity;
import com.infinitystones.tensura.compat.create.reality.UncrafterBlockEntity;
import com.infinitystones.tensura.compat.create.reality.RewritePressBlockEntity;
import com.infinitystones.tensura.compat.create.reality.ChromaMixerBlockEntity;
import com.infinitystones.tensura.compat.create.reality.FormLatheBlockEntity;
import com.infinitystones.tensura.compat.create.reality.PhaseChuteBlockEntity;
import com.infinitystones.tensura.compat.create.reality.TransmuterBlockEntity;
import com.infinitystones.tensura.compat.create.reality.GenesisGroveBlockEntity;
import com.infinitystones.tensura.compat.create.reality.IllusionProjectorBlockEntity;
import com.infinitystones.tensura.compat.create.reality.LawPylonBlockEntity;
import com.infinitystones.tensura.compat.create.reality.BiomePainterBlockEntity;
import com.infinitystones.tensura.compat.create.reality.MatterPrinterBlockEntity;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlock;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import com.infinitystones.tensura.compat.create.reality.RealitySounds;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renderers of the Reality line: same Create grammar as the Space line (moving partials driven by the network speed,
 * glowing level in the glass), with the Reality signature on top: crimson Aether ribbons twisting up the still.
 */
public final class RealityRenderers {
    private static final float DEG = (float) (Math.PI / 180);
    static final int CRIMSON = 0xE22B3B, PALE = 0xFF9AA2;

    /** A flat ring of light around {@code c} in the plane spanned by {@code u} and {@code v} (unit vectors). */
    static void ring(com.mojang.blaze3d.vertex.VertexConsumer vc, org.joml.Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, double r, float w, int rgb, float a, double spin) {
        Vec3 prev = null;
        for (int i = 0; i <= 28; i++) {
            double t = spin + i * Math.PI * 2 / 28;
            Vec3 q = c.add(u.scale(Math.cos(t) * r)).add(v.scale(Math.sin(t) * r));
            if (prev != null) SocketLinkFx.ribbon(vc, m, cam, prev, q, w, rgb, a);
            prev = q;
        }
    }

    public static final class Distiller extends SafeBlockEntityRenderer<AetherDistillerBlockEntity> {
        private static final Map<AetherDistillerBlockEntity, float[]> DIAL = new WeakHashMap<>();

        public Distiller(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(AetherDistillerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            SpaceRenderers.shaftBelow(be, ms, buf, light);
            float rpm = be.getSpeed() != 0 ? be.getSpeed() : be.socketPowered() ? 24 : 0;
            CachedBuffers.partial(SpacePartials.DISTILLER_ROTOR, be.getBlockState())
                    .center().rotateY(SpaceRenderers.angle(be, rpm, pt)).uncenter()
                    .light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
            float fill = be.fill();
            float[] d = DIAL.computeIfAbsent(be, k -> new float[]{fill, 0});
            d[0] += (fill - d[0]) * 0.08F;
            d[1] += ((be.running() ? 1F : 0F) - d[1]) * 0.05F;          // how hard the still is boiling, eased
            float px = 8 / 16F, py = 1.5F / 16F, pz = -0.6F / 16F;
            CachedBuffers.partial(SpacePartials.DISTILLER_NEEDLE, be.getBlockState())
                    .translate(px, py, pz).rotateZ((70 - d[0] * 140) * DEG).translate(-px, -py, -pz)
                    .light(SpaceRenderers.glow(light)).renderInto(ms, buf.getBuffer(RenderType.solid()));
            if (d[0] > 0.01F) {
                float y0 = 6.25F / 16F;
                CachedBuffers.partial(SpacePartials.DISTILLER_HAZE, be.getBlockState())
                        .translate(0, y0, 0).scale(1, Math.max(0.04F, d[0]), 1).translate(0, -y0, 0)
                        .light(SpaceRenderers.glow(light)).renderInto(ms, buf.getBuffer(RenderType.translucent()));
            }
            if (d[0] > 0.01F || d[1] > 0.02F) ribbons(be, pt, ms, buf, d[0], d[1], rpm);
            if (be.running()) Hum.ensure(be.getBlockPos(), RealitySounds.DISTILLER_LOOP.get(), 0.5F, b -> b instanceof AetherDistillerBlockEntity d2 && d2.running());
        }

        /**
         * The Aether as ribbons: three crimson bands spiralling up the column round the rotor (a double-helix feel), each
         * a chain of short camera-facing segments that fade at both ends; boiling makes them climb and twist faster and
         * throws bright motes off the crests. Idle and full, they drift lazily in the settled haze.
         */
        private static void ribbons(AetherDistillerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, float level, float boil, float rpm) {
            if (be.getLevel() == null) return;
            float t = be.getLevel().getGameTime() + pt;
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            org.joml.Matrix4f m = ms.last().pose();
            var vc = buf.getBuffer(RenderType.lightning());
            float speed = 0.02F + boil * (0.05F + Math.min(1F, Math.abs(rpm) / 64F) * 0.08F);
            double bottom = 6.4 / 16, top = 13.6 / 16;
            double reach = bottom + (top - bottom) * Math.max(level, boil);
            int seg = 22;
            for (int k = 0; k < 3; k++) {
                double phase = k * Math.PI * 2 / 3;
                Vec3 prev = null;
                for (int i = 0; i <= seg; i++) {
                    double u = i / (double) seg;
                    double y = bottom + (reach - bottom) * u;
                    double r = 0.17 + 0.05 * Math.sin(u * 9 + t * 0.07 + k);
                    double a = phase + u * Math.PI * 3.2 + t * speed * 3;
                    Vec3 p = new Vec3(0.5 + Math.cos(a) * r, y + 0.015 * Math.sin(t * 0.2 + u * 12), 0.5 + Math.sin(a) * r);
                    if (prev != null) {
                        float fade = (float) Math.min(1, Math.min(u, 1 - u) * 5);
                        float w = 0.018F + 0.012F * boil;
                        SocketLinkFx.ribbon(vc, m, camLocal, prev, p, w, CRIMSON, (0.35F + 0.5F * boil) * fade);
                        SocketLinkFx.ribbon(vc, m, camLocal, prev, p, w * 0.35F, PALE, (0.25F + 0.45F * boil) * fade);
                    }
                    prev = p;
                }
            }
            int motes = (int) (6 + 14 * boil);
            for (int i = 0; i < motes; i++) {
                double h = ((i * 0.618034) + t * speed * 0.6) % 1.0;
                double a = i * 2.39996 + t * 0.05;
                double r = 0.08 + 0.2 * ((i * 0.381966) % 1.0);
                Vec3 p = new Vec3(0.5 + Math.cos(a) * r, bottom + (reach - bottom) * h, 0.5 + Math.sin(a) * r);
                float tw = 0.55F + 0.45F * Mth.sin(t * 0.45F + i * 2.1F);
                float edge = (float) Math.min(1, Math.min(h, 1 - h) * 6);
                SocketLinkFx.flare(vc, m, p, cam.getLeftVector(), cam.getUpVector(), 0.02F + 0.015F * tw, PALE, (0.4F + 0.5F * boil) * tw * edge);
            }
        }
    }

    /**
     * The Uncrafter's show, one job from 0 to 1:
     * wind-up (0-.45): the item rises in the glass, spins faster and faster, the arms and four Aether ribbons tighten on it;
     * break (.45-.55): a crimson flash, the item is gone (the shatter sound plays on the client);
     * unravel (.5-.85): its ingredients fly out of the light up to a ghost crafting grid drawn over the block, each into the
     * cell it has in the recipe, trailing ribbons;
     * settle (.85-1): they hang in the grid, then sink into the machine (the output).
     */
    public static final class Uncrafter extends SafeBlockEntityRenderer<UncrafterBlockEntity> {
        public Uncrafter(BlockEntityRendererProvider.Context c) {}

        private static float clamp01(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
        private static float smooth(float v) { v = clamp01(v); return v * v * (3 - 2 * v); }

        @Override
        protected void renderSafe(UncrafterBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            var level = be.getLevel();
            if (level == null) return;
            SpaceRenderers.shaftBelow(be, ms, buf, light);
            float rpm = be.getSpeed() != 0 ? be.getSpeed() : be.socketPowered() ? 32 : 0;
            float p = be.phase(pt);
            float ang = SpaceRenderers.angle(be, rpm, pt);
            CachedBuffers.partial(SpacePartials.UNCRAFTER_RING, be.getBlockState()).center().rotateY(ang).uncenter()
                    .light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
            float grip = p < 0 ? 0 : p < 0.45F ? smooth(p / 0.45F) : p < 0.6F ? 1 - smooth((p - 0.45F) / 0.15F) : 0;
            CachedBuffers.partial(SpacePartials.UNCRAFTER_ARMS, be.getBlockState()).center().rotateY(-ang * 0.5F - grip * 30 * DEG).uncenter()
                    .light(SpaceRenderers.glow(light)).renderInto(ms, buf.getBuffer(RenderType.cutoutMipped()));
            float t = level.getGameTime() + pt;
            var ir = Minecraft.getInstance().getItemRenderer();
            int glow = SpaceRenderers.glow(light);
            if (p < 0) {
                if (!be.input().isEmpty()) item(ms, buf, ir, be.input(), level, 0.5, 0.48, 0.5, 0.38F, t * 1.5F, light, overlay);
                return;
            }
            Hum.ensure(be.getBlockPos(), RealitySounds.UNCRAFTER_LOOP.get(), 0.45F, b -> b instanceof UncrafterBlockEntity u && u.running());
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            org.joml.Matrix4f m = ms.last().pose();
            Vec3 core = new Vec3(0.5, 0.42 + 0.2 * smooth(p / 0.45F), 0.5);
            // wind-up: the item spins up and shivers, ribbons from the arm tips coil onto it
            if (p < 0.5F) {
                float a = clamp01(p / 0.45F);
                float spin = t * (3 + 40 * a * a);
                float shake = a > 0.75F ? (a - 0.75F) * 0.04F : 0;
                float scale = 0.42F * (p < 0.45F ? 1 : 1 - smooth((p - 0.45F) / 0.05F));
                item(ms, buf, ir, be.job(), level, core.x + Mth.sin(t * 3.1F) * shake, core.y, core.z + Mth.cos(t * 2.7F) * shake, scale, spin, glow, overlay);
                var vc = buf.getBuffer(RenderType.lightning());
                for (int k = 0; k < 4; k++) {
                    double base = k * Math.PI / 2 - ang + grip * 0.5;
                    Vec3 tip = new Vec3(0.5 + Math.cos(base) * 0.3, 0.6, 0.5 + Math.sin(base) * 0.3);
                    Vec3 prev = tip;
                    int seg = 12;
                    for (int i = 1; i <= seg; i++) {
                        double u = i / (double) seg;
                        double r = 0.3 * (1 - u) + 0.04;
                        double aa = base + u * Math.PI * (1.5 + 2 * a) + t * 0.2;
                        Vec3 q = new Vec3(0.5 + Math.cos(aa) * r, tip.y + (core.y - tip.y) * u, 0.5 + Math.sin(aa) * r);
                        float f = (float) Math.min(1, Math.min(u, 1 - u) * 5 + 0.2);
                        SocketLinkFx.ribbon(vc, m, camLocal, prev, q, 0.012F + 0.01F * a, CRIMSON, (0.2F + 0.6F * a) * f);
                        prev = q;
                    }
                }
            }
            // break: the flash that eats the item
            if (p > 0.42F && p < 0.62F) {
                float f = 1 - Math.abs(p - 0.5F) / 0.12F;
                var vc = buf.getBuffer(RenderType.lightning());
                SocketLinkFx.flare(vc, m, core, cam.getLeftVector(), cam.getUpVector(), 0.12F + 0.4F * f, CRIMSON, 0.8F * f);
                SocketLinkFx.flare(vc, m, core, cam.getLeftVector(), cam.getUpVector(), 0.06F + 0.18F * f, PALE, 0.9F * f);
            }
            // unravel + settle: ingredients to their cells of a ghost grid over the block, then down into it
            if (p >= 0.5F) {
                float grid = smooth((p - 0.5F) / 0.1F) * (1 - smooth((p - 0.9F) / 0.1F));
                double gy = 1.22;
                var vc = buf.getBuffer(RenderType.lightning());
                if (grid > 0.01F) for (int i = 0; i < 4; i++) {
                    double o = -0.435 + i * 0.29;
                    SocketLinkFx.ribbon(vc, m, camLocal, new Vec3(0.065, gy, 0.5 + o), new Vec3(0.935, gy, 0.5 + o), 0.008F, CRIMSON, 0.55F * grid);
                    SocketLinkFx.ribbon(vc, m, camLocal, new Vec3(0.5 + o, gy, 0.065), new Vec3(0.5 + o, gy, 0.935), 0.008F, CRIMSON, 0.55F * grid);
                }
                var plan = be.plan();
                for (int i = 0; i < 9; i++) {
                    var st = plan.get(i);
                    if (st.isEmpty()) continue;
                    float delay = i * 0.012F;
                    float fly = smooth((p - 0.5F - delay) / 0.22F);
                    float sink = smooth((p - 0.9F) / 0.1F);
                    if (fly <= 0) continue;
                    Vec3 cell = new Vec3(0.5 + (i % 3 - 1) * 0.29, gy + 0.08, 0.5 + (i / 3 - 1) * 0.29);
                    double arc = Math.sin(fly * Math.PI) * 0.25;
                    Vec3 pos = core.add(cell.subtract(core).scale(fly)).add(0, arc, 0);
                    pos = new Vec3(pos.x, pos.y + Math.sin(t * 0.15 + i) * 0.015 - sink * (pos.y - 0.9), pos.z);
                    if (fly < 0.98F) SocketLinkFx.ribbon(vc, m, camLocal, core, pos, 0.01F, CRIMSON, 0.5F * (1 - fly));
                    float sc = 0.24F * fly * (1 - sink);
                    if (sc > 0.01F) item(ms, buf, ir, st, level, pos.x, pos.y, pos.z, sc, t * 2 + i * 40, glow, overlay);
                }
            }
        }

        private static void item(PoseStack ms, MultiBufferSource buf, net.minecraft.client.renderer.entity.ItemRenderer ir, net.minecraft.world.item.ItemStack st,
                                 net.minecraft.world.level.Level level, double x, double y, double z, float scale, float spinDeg, int light, int overlay) {
            ms.pushPose();
            ms.translate(x, y, z);
            ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(spinDeg));
            ms.scale(scale, scale, scale);
            ir.renderStatic(st, ItemDisplayContext.FIXED, light, overlay, ms, buf, level, 0);
            ms.popPose();
        }
    }

    /** Rewrite Press: Create's shaft and stroke, our crimson head; the rune under it flares as it meets the item. */
    public static final class Press extends SafeBlockEntityRenderer<RewritePressBlockEntity> {
        public Press(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(RewritePressBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            BlockState state = be.getBlockState();
            var vb = buf.getBuffer(RenderType.solid());
            KineticBlockEntityRenderer.standardKineticRotationTransform(
                    CachedBuffers.block(KineticBlockEntityRenderer.shaft(KineticBlockEntityRenderer.getRotationAxisOf(be))), be, light).renderInto(ms, vb);
            float off = be.getPressingBehaviour().getRenderedHeadOffset(pt);
            Direction facing = state.getValue(com.simibubi.create.content.kinetics.base.HorizontalKineticBlock.HORIZONTAL_FACING);
            float hit = Mth.clamp((off - 0.75F) / 0.25F, 0, 1);              // 1 when the head is at the bottom of its stroke
            CachedBuffers.partialFacing(SpacePartials.PRESS_HEAD, state, facing).translate(0, -off, 0)
                    .light(hit > 0 ? SpaceRenderers.glow(light) : light).renderInto(ms, buf.getBuffer(RenderType.cutoutMipped()));
            if (hit > 0.05F && be.getLevel() != null) {
                var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
                Vec3 at = new Vec3(0.5, -off + 0.02, 0.5);
                var vc = buf.getBuffer(RenderType.lightning());
                SocketLinkFx.flare(vc, ms.last().pose(), at, cam.getLeftVector(), cam.getUpVector(), 0.25F + 0.35F * hit, CRIMSON, 0.7F * hit);
                Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
                double rr = 0.2 + 0.45 * hit;
                ring(vc, ms.last().pose(), camLocal, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), rr, 0.02F, CRIMSON, 0.6F * hit, 0);
                ring(vc, ms.last().pose(), camLocal, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), rr * 0.6, 0.008F, PALE, 0.8F * hit, 0);
            }
        }
    }

    /** Chroma Mixer: the whisk turns, the vat takes the dye's colour, the stack swims in it and changes colour halfway. */
    public static final class Chroma extends SafeBlockEntityRenderer<ChromaMixerBlockEntity> {
        public Chroma(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(ChromaMixerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            var level = be.getLevel();
            if (level == null) return;
            float rpm = be.getSpeed() != 0 ? be.getSpeed() : be.socketPowered() ? 48 : 0;
            CachedBuffers.partial(SpacePartials.CHROMA_WHISK, be.getBlockState()).center().rotateY(SpaceRenderers.angle(be, rpm, pt)).uncenter()
                    .light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
            var colour = ChromaMixerBlockEntity.colourOf(be.dye());
            int rgb = colour == null ? 0xC8C8D0 : colour.getTextureDiffuseColor() & 0xFFFFFF;
            float t = level.getGameTime() + pt;
            float p = be.phase(pt);
            if (colour != null || !be.input().isEmpty() || !be.output().isEmpty())
                CachedBuffers.partial(SpacePartials.CHROMA_LIQUID, be.getBlockState())
                        .translate(0.5F, 0.22F, 0.5F).scale(1F, p >= 0 ? 1F + 0.1F * Mth.sin(t * 0.35F) : 1F, 1F).translate(-0.5F, -0.22F, -0.5F)
                        .color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255)
                        .light(SpaceRenderers.glow(light)).renderInto(ms, buf.getBuffer(RenderType.translucent()));
            var shown = !be.output().isEmpty() ? be.output() : p > 0.5F ? ChromaMixerBlockEntity.recolour(be.input(), colour) : be.input();
            if (!shown.isEmpty()) {
                ms.pushPose();
                ms.translate(0.5, 0.42 + Mth.sin(t * 0.12F) * 0.03, 0.5);
                ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(t * (p >= 0 ? 8 : 1.5F)));
                ms.scale(0.42F, 0.42F, 0.42F);
                Minecraft.getInstance().getItemRenderer().renderStatic(shown, ItemDisplayContext.FIXED, light, overlay, ms, buf, level, 0);
                ms.popPose();
            }
            if (p >= 0) {
                Hum.ensure(be.getBlockPos(), RealitySounds.CHROMA_LOOP.get(), 0.4F, b -> b instanceof ChromaMixerBlockEntity c && c.running());
                var bp = be.getBlockPos();
                if (level.random.nextInt(3) == 0) {   // dye drips from the whisk collar, bubbles rise through the vat
                    var dust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F), 1.1F);
                    level.addParticle(dust, bp.getX() + 0.5 + (level.random.nextDouble() - 0.5) * 0.15, bp.getY() + 0.7, bp.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * 0.15, 0, -0.05, 0);
                }
                if (level.random.nextInt(4) == 0)
                    level.addParticle(net.minecraft.core.particles.ParticleTypes.BUBBLE_POP, bp.getX() + 0.2 + level.random.nextDouble() * 0.6, bp.getY() + 0.58, bp.getZ() + 0.2 + level.random.nextDouble() * 0.6, 0, 0.02, 0);
                var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
                Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
                var vc = buf.getBuffer(RenderType.lightning());
                org.joml.Matrix4f m = ms.last().pose();
                for (int k = 0; k < 3; k++) {
                    Vec3 prev = null;
                    for (int i = 0; i <= 16; i++) {
                        double u = i / 16.0;
                        double a = k * Math.PI * 2 / 3 + u * Math.PI * 2.5 + t * 0.25;
                        double r = 0.18 + 0.2 * u;
                        Vec3 q = new Vec3(0.5 + Math.cos(a) * r, 0.25 + u * 0.32, 0.5 + Math.sin(a) * r);
                        if (prev != null) {
                            float f = (float) Math.min(1, Math.min(u, 1 - u) * 5);
                            SocketLinkFx.ribbon(vc, m, camLocal, prev, q, 0.02F, rgb, 0.55F * f);
                            SocketLinkFx.ribbon(vc, m, camLocal, prev, q, 0.007F, CRIMSON, 0.6F * f);
                        }
                        prev = q;
                    }
                }
            }
        }
    }

    /** Form Lathe: the table turns with the shaft, the crimson blade spins fast, the block on it shows the shape it becomes. */
    public static final class Lathe extends SafeBlockEntityRenderer<FormLatheBlockEntity> {
        public Lathe(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(FormLatheBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            SpaceRenderers.shaftBelow(be, ms, buf, light);           // Create's own input shaft, turning in the bottom plate
            var level = be.getLevel();
            if (level == null) return;
            float rpm = be.getSpeed() != 0 ? be.getSpeed() : be.socketPowered() ? 64 : 0;
            float table = SpaceRenderers.angle(be, rpm * 0.25F, pt);
            var vb = buf.getBuffer(RenderType.cutoutMipped());
            CachedBuffers.partial(SpacePartials.LATHE_TABLE, be.getBlockState()).center().rotateY(table).uncenter().light(light).renderInto(ms, vb);
            float p = be.phase(pt);
            // the arm swings the blade down into the block and back while it cuts (pivot on the gantry crossbar)
            float swing = p >= 0 ? -14F * Mth.sin(Math.min(1F, p * 1.25F) * Mth.PI) : 0F;
            float py = 21 / 16F, pz = 13.5F / 16F, hy = 14.5F / 16F, hz = 0.5F;
            CachedBuffers.partial(SpacePartials.LATHE_ARM, be.getBlockState())
                    .translate(0, py, pz).rotateXDegrees(swing).translate(0, -py, -pz)
                    .light(light).renderInto(ms, vb);
            CachedBuffers.partial(SpacePartials.LATHE_BLADE, be.getBlockState())
                    .translate(0, py, pz).rotateXDegrees(swing).translate(0, -py, -pz)
                    .translate(0, hy, hz).rotateX(SpaceRenderers.angle(be, rpm * 3, pt)).translate(0, -hy, -hz)
                    .light(p >= 0 ? SpaceRenderers.glow(light) : light).renderInto(ms, vb);
            var shown = !be.input().isEmpty() ? (p > 0.5F ? be.preview() : be.input()) : be.output();
            if (!shown.isEmpty()) {
                ms.pushPose();
                ms.translate(0.5, 0.86, 0.5);
                ms.mulPose(com.mojang.math.Axis.YP.rotation(table));
                ms.scale(0.4F, 0.4F, 0.4F);
                Minecraft.getInstance().getItemRenderer().renderStatic(shown, ItemDisplayContext.FIXED, light, overlay, ms, buf, level, 0);
                ms.popPose();
            }
            if (p >= 0) {
                Hum.ensure(be.getBlockPos(), RealitySounds.LATHE_LOOP.get(), 0.35F, b -> b instanceof FormLatheBlockEntity f && f.running());
                var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
                Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
                var vc = buf.getBuffer(RenderType.lightning());
                org.joml.Matrix4f m = ms.last().pose();
                // the cut line: a thin crimson plane of light sweeping across the block as it is shaped
                double z = 0.25 + 0.5 * p, y = 0.84;
                SocketLinkFx.ribbon(vc, m, camLocal, new Vec3(0.22, y, z), new Vec3(0.78, y, z), 0.012F, CRIMSON, 0.85F);
                SocketLinkFx.ribbon(vc, m, camLocal, new Vec3(0.22, y, z), new Vec3(0.78, y, z), 0.04F, CRIMSON, 0.25F);
                // the contact point glows where the blade bites
                SocketLinkFx.flare(vc, m, new Vec3(0.5, y + 0.06, z), cam.getLeftVector(), cam.getUpVector(), 0.14F + 0.05F * Mth.sin((level.getGameTime() + pt) * 1.7F), CRIMSON, 0.8F);
                if (level.random.nextInt(2) == 0)
                    level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 0.9,
                            be.getBlockPos().getZ() + z, (level.random.nextDouble() - 0.5) * 0.25, 0.1, -0.15);
                if (level.random.nextInt(4) == 0 && !shown.isEmpty())
                    level.addParticle(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, shown), be.getBlockPos().getX() + 0.5,
                            be.getBlockPos().getY() + 0.88, be.getBlockPos().getZ() + z, (level.random.nextDouble() - 0.5) * 0.15, 0.12, 0.08);
            }
        }
    }

    /** Phase Chute: the last item sent glides through the wall as a ghost, trailing a crimson thread to where it lands. */
    public static final class Chute extends SafeBlockEntityRenderer<PhaseChuteBlockEntity> {
        public Chute(BlockEntityRendererProvider.Context c) {}

        @Override public boolean shouldRenderOffScreen(PhaseChuteBlockEntity be) { return true; }

        @Override
        protected void renderSafe(PhaseChuteBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            float f = be.flight(pt);
            Direction d = be.facing();
            if (be.getLevel() != null) {
                Vec3 n = Vec3.atLowerCornerOf(d.getNormal());
                Vec3 u = Math.abs(n.y) > 0.5 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), v = n.cross(u);
                Vec3 face = new Vec3(0.5, 0.5, 0.5).add(n.scale(0.52));
                var cam0 = Minecraft.getInstance().gameRenderer.getMainCamera();
                Vec3 cl = cam0.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
                float tt = be.getLevel().getGameTime() + pt;
                var vc0 = buf.getBuffer(RenderType.lightning());
                float busy = f >= 0 ? 1 - f : 0;
                ring(vc0, ms.last().pose(), cl, face, u, v, 0.36 + 0.02 * Mth.sin(tt * 0.15F), 0.012F, CRIMSON, 0.25F + 0.5F * busy, tt * 0.05);
                if (busy > 0) {
                    ring(vc0, ms.last().pose(), cl, face.add(n.scale(0.08)), u, v, 0.26, 0.015F, PALE, 0.7F * busy, -tt * 0.2);
                    ring(vc0, ms.last().pose(), cl, face.add(n.scale(0.16)), u, v, 0.18, 0.01F, CRIMSON, 0.8F * busy, tt * 0.3);
                    Vec3 land = new Vec3(0.5, 0.5, 0.5).add(n.scale(be.distance()));
                    if (f > 0.7F) ring(vc0, ms.last().pose(), cl, land, u, v, 0.15 + (f - 0.7) * 1.6, 0.02F, CRIMSON, (1 - f) * 2.5F, 0);
                }
            }
            if (f < 0 || be.lastSent().isEmpty() || be.getLevel() == null) return;
            Vec3 dir = Vec3.atLowerCornerOf(d.getNormal());
            Vec3 start = new Vec3(0.5, 0.5, 0.5).add(dir.scale(0.5)), end = new Vec3(0.5, 0.5, 0.5).add(dir.scale(be.distance()));
            float e = 1 - (1 - f) * (1 - f);                              // ease out: leaps in, settles at the far side
            Vec3 at = start.lerp(end, e);
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            float fade = Math.min(1, (1 - f) * 4);
            SocketLinkFx.ribbon(vc, m, camLocal, start, at, 0.05F, CRIMSON, 0.22F * fade);
            SocketLinkFx.ribbon(vc, m, camLocal, start, at, 0.012F, 0xFFD0D0, 0.7F * fade);
            SocketLinkFx.flare(vc, m, at, cam.getLeftVector(), cam.getUpVector(), 0.32F, CRIMSON, 0.5F * fade);
            ms.pushPose();
            ms.translate(at.x, at.y, at.z);
            ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees((be.getLevel().getGameTime() + pt) * 12));
            ms.scale(0.4F, 0.4F, 0.4F);
            // ghostly: drawn through a translucent entity buffer so it reads as passing through the stone
            Minecraft.getInstance().getItemRenderer().renderStatic(be.lastSent(), ItemDisplayContext.FIXED, SpaceRenderers.glow(light), overlay, ms,
                    t -> buf.getBuffer(RenderType.entityTranslucentEmissive(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)), be.getLevel(), 0);
            ms.popPose();
        }
    }

    /** Transmuter: two crimson rings rise out of the vat and gyre round the matter; it dissolves into ribbons and re-forms as the result. */
    public static final class Transmuter extends SafeBlockEntityRenderer<TransmuterBlockEntity> {
        public Transmuter(BlockEntityRendererProvider.Context c) {}

        @Override public boolean shouldRenderOffScreen(TransmuterBlockEntity be) { return true; }

        @Override
        protected void renderSafe(TransmuterBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            SpaceRenderers.shaftBelow(be, ms, buf, light);           // Create's own input shaft, turning in the bottom plate
            var level = be.getLevel();
            if (level == null) return;
            float t = level.getGameTime() + pt;
            float p = be.phase(pt);
            float lift = p >= 0 ? Math.min(1F, p * 5F) : 0F;                 // rings rise in the first fifth of the job
            float spin = t * (p >= 0 ? 6F + 10F * p : 0.6F);
            var vb = buf.getBuffer(RenderType.cutoutMipped());
            int glow = SpaceRenderers.glow(light);
            CachedBuffers.partial(SpacePartials.TRANSMUTER_RING_A, be.getBlockState())
                    .translate(0, lift * 0.55F, 0).center().rotateYDegrees(spin).rotateXDegrees(18F * lift).rotateZDegrees(8F * lift * Mth.sin(t * 0.05F)).uncenter()
                    .light(glow).renderInto(ms, vb);
            CachedBuffers.partial(SpacePartials.TRANSMUTER_RING_B, be.getBlockState())
                    .translate(0, lift * 0.6F, 0).center().rotateYDegrees(-spin * 1.6F).rotateZDegrees(-32F * lift).uncenter()
                    .light(glow).renderInto(ms, vb);
            var in = be.input(); var res = be.shownResult();
            var shown = p > 0.55F && !res.isEmpty() ? res : !in.isEmpty() ? in : be.output();
            if (!shown.isEmpty()) {
                float s = p < 0 ? 0.35F : p < 0.5F ? 0.42F * (1 - p * 1.6F) + 0.06F : p < 0.55F ? 0.08F : 0.08F + 0.38F * Math.min(1F, (p - 0.55F) * 3F);
                float y = 0.85F + lift * 0.45F + Mth.sin(t * 0.1F) * 0.03F;
                ms.pushPose();
                ms.translate(0.5, y, 0.5);
                ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(t * (p >= 0 ? 4 + 20 * p : 1.5F)));
                ms.scale(s, s, s);
                Minecraft.getInstance().getItemRenderer().renderStatic(shown, ItemDisplayContext.FIXED, p >= 0 ? glow : light, overlay, ms, buf, level, 0);
                ms.popPose();
            }
            if (p < 0) return;
            Hum.ensure(be.getBlockPos(), RealitySounds.TRANSMUTER_LOOP.get(), 0.5F, b -> b instanceof TransmuterBlockEntity x && x.running());
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            Vec3 core = new Vec3(0.5, 0.85 + lift * 0.45, 0.5);
            // ribbons spiral from the vat surface up into the matter, tighter and brighter as it dissolves
            float pull = p < 0.5F ? p * 2 : 2 - p * 2;
            for (int k = 0; k < 4; k++) {
                Vec3 prev = null;
                for (int i = 0; i <= 18; i++) {
                    double u = i / 18.0;
                    double a = k * Math.PI / 2 + u * Math.PI * 3 + t * 0.2;
                    double r = 0.42 * (1 - u) + 0.05;
                    Vec3 q = new Vec3(0.5 + Math.cos(a) * r, 0.7 + u * (core.y - 0.7), 0.5 + Math.sin(a) * r);
                    if (prev != null) {
                        float f = (float) Math.min(1, Math.min(u, 1 - u) * 6) * (0.3F + 0.7F * pull);
                        SocketLinkFx.ribbon(vc, m, camLocal, prev, q, 0.025F, CRIMSON, 0.45F * f);
                        SocketLinkFx.ribbon(vc, m, camLocal, prev, q, 0.008F, PALE, 0.7F * f);
                    }
                    prev = q;
                }
            }
            float burst = 1 - Math.min(1F, Math.abs(p - 0.52F) * 12F);       // the moment of rewriting: a white-hot flash
            SocketLinkFx.flare(vc, m, core, cam.getLeftVector(), cam.getUpVector(), 0.2F + 0.15F * pull + 0.6F * burst, burst > 0 ? 0xFFE4E6 : CRIMSON, 0.45F + 0.5F * burst);
            if (burst > 0) ring(vc, m, camLocal, core, new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.2 + 0.6 * (1 - burst), 0.03F, CRIMSON, burst, 0);
        }
    }

    /** Genesis Grove: the crystal bloom breathes and turns; every growth pulse sends a crimson wave out over its whole area. */
    public static final class Grove extends SafeBlockEntityRenderer<GenesisGroveBlockEntity> {
        public Grove(BlockEntityRendererProvider.Context c) {}

        @Override public boolean shouldRenderOffScreen(GenesisGroveBlockEntity be) { return true; }

        @Override
        protected void renderSafe(GenesisGroveBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            SpaceRenderers.shaftBelow(be, ms, buf, light);           // Create's own input shaft, turning in the bottom plate
            var level = be.getLevel();
            if (level == null) return;
            float t = level.getGameTime() + pt;
            boolean on = be.running();
            float since = be.sincePulse() + pt;
            float kick = since < 12 ? 1 - since / 12F : 0;                       // the bloom flares on each pulse
            float breathe = 1F + (on ? 0.06F * Mth.sin(t * 0.12F) : 0) + 0.25F * kick;
            float by = 15.5F / 16F;
            CachedBuffers.partial(SpacePartials.GROVE_BLOOM, be.getBlockState())
                    .translate(0.5F, by + (on ? 0.03F * Mth.sin(t * 0.08F) : 0), 0.5F).rotateYDegrees(t * (on ? 2.5F : 0.4F)).scale(breathe).translate(-0.5F, -by, -0.5F)
                    .light(on ? SpaceRenderers.glow(light) : light).renderInto(ms, buf.getBuffer(RenderType.cutoutMipped()));
            // the harvest orb: a red spark arcing from the bloom into the inventory that just got the crop (16 ticks)
            float flew = be.sinceSent(pt);
            if (be.sentTo() != null && flew < 16) {
                var cam0 = Minecraft.getInstance().gameRenderer.getMainCamera();
                Vec3 to = Vec3.atCenterOf(be.sentTo()).subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
                Vec3 from = new Vec3(0.5, by, 0.5);
                float k = flew / 16F;
                Vec3 at = from.lerp(to, k).add(0, Math.sin(k * Math.PI) * (0.6 + from.distanceTo(to) * 0.15), 0);
                var vco = buf.getBuffer(RenderType.lightning());
                for (int tr = 0; tr < 4; tr++) {      // a short fading tail
                    float kk = Math.max(0, k - tr * 0.04F);
                    Vec3 p = from.lerp(to, kk).add(0, Math.sin(kk * Math.PI) * (0.6 + from.distanceTo(to) * 0.15), 0);
                    SocketLinkFx.flare(vco, ms.last().pose(), p, cam0.getLeftVector(), cam0.getUpVector(), 0.22F - tr * 0.04F, CRIMSON, (1 - k * 0.5F) * (1 - tr * 0.22F));
                }
                SocketLinkFx.flare(vco, ms.last().pose(), at, cam0.getLeftVector(), cam0.getUpVector(), 0.12F, PALE, 0.9F);
            }
            if (!on && kick <= 0) return;
            if (on) Hum.ensure(be.getBlockPos(), RealitySounds.GROVE_LOOP.get(), 0.35F, b -> b instanceof GenesisGroveBlockEntity g && g.running());
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            Vec3 bloom = new Vec3(0.5, by, 0.5);
            SocketLinkFx.flare(vc, m, bloom, cam.getLeftVector(), cam.getUpVector(), 0.3F + 0.5F * kick, CRIMSON, 0.4F + 0.5F * kick);
            // the wave: a ring sweeping out to the edge of the area over 30 ticks, fading as it goes
            if (since < 30) {
                float w = since / 30F;
                double r = 0.4 + w * (GenesisGroveBlockEntity.RADIUS + 0.5);
                ring(vc, m, camLocal, new Vec3(0.5, 0.15, 0.5), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r, 0.06F, CRIMSON, 0.55F * (1 - w), 0);
                ring(vc, m, camLocal, new Vec3(0.5, 0.15, 0.5), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * 0.92, 0.02F, PALE, 0.7F * (1 - w), 0);
            }
            // slow motes rising from the planter while it works
            if (on && level.random.nextInt(3) == 0) {
                var bp = be.getBlockPos();
                double a = level.random.nextDouble() * Math.PI * 2, rr = 0.5 + level.random.nextDouble() * GenesisGroveBlockEntity.RADIUS;
                level.addParticle(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR, bp.getX() + 0.5 + Math.cos(a) * rr, bp.getY() + 0.3, bp.getZ() + 0.5 + Math.sin(a) * rr, 0, 0.02, 0);
            }
        }
    }

    /** Illusion Projector: the fake wall builds up row by row behind a crimson scan line, and dissolves the same way. */
    public static final class Projector extends SafeBlockEntityRenderer<IllusionProjectorBlockEntity> {
        public Projector(BlockEntityRendererProvider.Context c) {}

        @Override public boolean shouldRenderOffScreen(IllusionProjectorBlockEntity be) { return true; }

        @Override
        protected void renderSafe(IllusionProjectorBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            var level = be.getLevel();
            if (level == null) return;
            float shown = be.shown(pt);
            if (shown <= 0) return;
            var cells = be.cells();
            int top = 0;
            for (BlockPos c : cells) top = Math.max(top, c.getY() - be.getBlockPos().getY());
            float scan = shown * (top + 1);                                     // height (in blocks) built so far
            var br = Minecraft.getInstance().getBlockRenderer();
            BlockPos origin = be.getBlockPos();
            for (BlockPos c : cells) {
                if (!level.getBlockState(c).isAir()) continue;                  // never over real blocks
                float dy = c.getY() - origin.getY();
                if (dy >= scan) continue;
                ms.pushPose();
                ms.translate(c.getX() - origin.getX(), dy, c.getZ() - origin.getZ());
                float grow = Math.min(1, scan - dy);                            // the row being built rises out of a sliver
                if (grow < 1) { ms.translate(0, 0, 0); ms.scale(1, grow, 1); }
                br.renderSingleBlock(be.mimic(), ms, buf, net.minecraft.client.renderer.LevelRenderer.getLightColor(level, c), OverlayTexture.NO_OVERLAY);
                ms.popPose();
            }
            if (shown >= 1) return;
            // the scan line and the beam from the lens while it builds or dissolves
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(origin));
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            var f = be.facing();
            Vec3 lens = new Vec3(0.5 + f.getStepX() * 0.5, 6.5 / 16, 0.5 + f.getStepZ() * 0.5);
            BlockPos a = cells.get(0), b = cells.get(cells.size() - 1);
            double x0 = Math.min(a.getX(), b.getX()) - origin.getX(), x1 = Math.max(a.getX(), b.getX()) + 1 - origin.getX();
            double z0 = Math.min(a.getZ(), b.getZ()) - origin.getZ(), z1 = Math.max(a.getZ(), b.getZ()) + 1 - origin.getZ();
            double zMid = (z0 + z1) / 2, xMid = (x0 + x1) / 2;
            boolean alongX = f.getAxis() == net.minecraft.core.Direction.Axis.Z;
            Vec3 l = alongX ? new Vec3(x0, scan, zMid) : new Vec3(xMid, scan, z0), r = alongX ? new Vec3(x1, scan, zMid) : new Vec3(xMid, scan, z1);
            float al = 0.7F * (1 - Math.abs(shown - 0.5F));
            SocketLinkFx.ribbon(vc, m, camLocal, l, r, 0.05F, CRIMSON, al);
            SocketLinkFx.ribbon(vc, m, camLocal, lens, l, 0.02F, CRIMSON, al * 0.5F);
            SocketLinkFx.ribbon(vc, m, camLocal, lens, r, 0.02F, CRIMSON, al * 0.5F);
            SocketLinkFx.flare(vc, m, lens, cam.getLeftVector(), cam.getUpVector(), 0.25F, CRIMSON, al);
        }
    }

    /** Law Pylon: the crystal floats and turns over its prongs, a slow ring of light circles the column, the area shell motes. */
    public static final class Pylon extends SafeBlockEntityRenderer<LawPylonBlockEntity> {
        public Pylon(BlockEntityRendererProvider.Context c) {}

        @Override public boolean shouldRenderOffScreen(LawPylonBlockEntity be) { return true; }
        @Override public int getViewDistance() { return 160; }

        @Override
        protected void renderSafe(LawPylonBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            var level = be.getLevel();
            if (level == null) return;
            float t = level.getGameTime() + pt;
            boolean on = be.active();
            float lift = on ? 0.12F + 0.05F * Mth.sin(t * 0.07F) : 0;
            float cy = 17F / 16F;
            CachedBuffers.partial(SpacePartials.LAW_CRYSTAL, be.getBlockState())
                    .translate(0.5F, cy + lift, 0.5F).rotateYDegrees(t * (on ? 1.5F : 0)).translate(-0.5F, -cy, -0.5F)
                    .light(on ? SpaceRenderers.glow(light) : light).renderInto(ms, buf.getBuffer(RenderType.cutoutMipped()));
            if (!on) return;
            Hum.ensure(be.getBlockPos(), RealitySounds.LAW_LOOP.get(), 0.3F, b -> b instanceof LawPylonBlockEntity p && p.active());
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            be.motes(cam.getPosition());
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            Vec3 crystal = new Vec3(0.5, cy + lift, 0.5);
            SocketLinkFx.flare(vc, m, crystal, cam.getLeftVector(), cam.getUpVector(), 0.45F + 0.08F * Mth.sin(t * 0.2F), CRIMSON, 0.55F);
            float ry = 0.3F + ((t * 0.01F) % 1F) * 0.65F;                       // a ring climbing the column, over and over
            ring(vc, m, camLocal, new Vec3(0.5, ry, 0.5), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.42, 0.025F, CRIMSON, 0.5F * Mth.sin(((t * 0.01F) % 1F) * Mth.PI), t * 2);
            // a thin beam up from the crystal, the law going out
            SocketLinkFx.ribbon(vc, m, camLocal, crystal, crystal.add(0, 3 + 0.4 * Mth.sin(t * 0.05F), 0), 0.03F, CRIMSON, 0.25F);
        }
    }

    /** Biome Painter: the globe turns; each stroke throws an arc of the biome's colour out to the column it paints. */
    public static final class Painter extends SafeBlockEntityRenderer<BiomePainterBlockEntity> {
        public Painter(BlockEntityRendererProvider.Context c) {}

        @Override public boolean shouldRenderOffScreen(BiomePainterBlockEntity be) { return true; }
        @Override public int getViewDistance() { return 96; }

        @Override
        protected void renderSafe(BiomePainterBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            SpaceRenderers.shaftBelow(be, ms, buf, light);           // Create's own input shaft, turning in the bottom plate
            var level = be.getLevel();
            if (level == null) return;
            float t = level.getGameTime() + pt;
            boolean on = be.running();
            float since = be.sinceStroke() + pt, kick = since < 10 ? 1 - since / 10F : 0;
            float gy = 11.5F / 16F;
            CachedBuffers.partial(SpacePartials.PAINTER_GLOBE, be.getBlockState())
                    .translate(0.5F, gy, 0.5F).rotateYDegrees(t * (on ? 3F + 12F * kick : 0.3F)).rotateZDegrees(12).scale(1 + 0.08F * kick).translate(-0.5F, -gy, -0.5F)
                    .light(on ? SpaceRenderers.glow(light) : light).renderInto(ms, buf.getBuffer(RenderType.cutoutMipped()));
            if (!on) return;
            Hum.ensure(be.getBlockPos(), RealitySounds.PAINTER_LOOP.get(), 0.3F, b -> b instanceof BiomePainterBlockEntity p && p.running());
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            Vec3 globe = new Vec3(0.5, gy, 0.5);
            SocketLinkFx.flare(vc, m, globe, cam.getLeftVector(), cam.getUpVector(), 0.3F + 0.4F * kick, be.color(), 0.35F + 0.4F * kick);
            BlockPos br = be.brush();
            if (br == null || since > 24) return;
            Vec3 end = Vec3.atCenterOf(br).subtract(Vec3.atLowerCornerOf(be.getBlockPos())).add(0, 0.6, 0);
            float a = 0.7F * (1 - since / 24F);
            // an arc: a few straight pieces through a raised midpoint, the stroke flying out
            Vec3 prev = globe;
            double lift = 2 + end.horizontalDistance() * 0.25;
            for (int i = 1; i <= 8; i++) {
                double k = i / 8.0;
                Vec3 p = globe.lerp(end, k).add(0, Math.sin(k * Math.PI) * lift, 0);
                SocketLinkFx.ribbon(vc, m, camLocal, prev, p, 0.06F, be.color(), a);
                SocketLinkFx.ribbon(vc, m, camLocal, prev, p, 0.02F, CRIMSON, a);
                prev = p;
            }
            ring(vc, m, camLocal, end.add(0, -0.4, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.5 + since * 0.08, 0.05F, be.color(), a, t * 3);
        }
    }

    /** Matter Printer: the head rasters over the bed, a crimson beam lays the copy down layer by layer. */
    public static final class Printer extends SafeBlockEntityRenderer<MatterPrinterBlockEntity> {
        public Printer(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(MatterPrinterBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            SpaceRenderers.shaftBelow(be, ms, buf, light);           // Create's own input shaft, turning in the bottom plate
            var level = be.getLevel();
            if (level == null) return;
            float t = level.getGameTime() + pt, p = be.phase(pt);
            boolean on = p >= 0;
            float hx = on ? 0.22F * Mth.sin(t * 0.55F) : 0, hz = on ? 0.22F * Mth.sin(t * 0.13F) : 0;
            float hy = on ? -0.3F * (1 - p) : 0;                                 // the head climbs as the copy grows
            CachedBuffers.partial(SpacePartials.PRINTER_HEAD, be.getBlockState())
                    .translate(0, hy, hz).light(light).renderInto(ms, buf.getBuffer(RenderType.cutoutMipped()));
            ItemStack shown = on ? be.template() : be.output();
            if (shown.getItem() instanceof net.minecraft.world.item.BlockItem bi) {
                float grow = on ? p : 1;
                ms.pushPose();
                ms.translate(0.5, 6.5 / 16, 0.5);
                ms.scale(0.42F, 0.42F * Math.max(0.02F, grow), 0.42F);
                ms.translate(-0.5, 0, -0.5);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(bi.getBlock().defaultBlockState(), ms, buf, light, OverlayTexture.NO_OVERLAY);
                ms.popPose();
            }
            if (!on) return;
            Hum.ensure(be.getBlockPos(), RealitySounds.PRINTER_LOOP.get(), 0.3F, b -> b instanceof MatterPrinterBlockEntity m && m.phase(0) >= 0);
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            Vec3 tip = new Vec3(0.5 + hx * 0, 10.5 / 16 + hy, 0.5 + hz);
            Vec3 spot = new Vec3(0.5 + hx * 0.8, 6.5 / 16 + 0.42 * p, 0.5 + hz * 0.8);
            SocketLinkFx.ribbon(vc, m, camLocal, tip, spot, 0.025F, CRIMSON, 0.85F);
            SocketLinkFx.flare(vc, m, spot, cam.getLeftVector(), cam.getUpVector(), 0.12F, CRIMSON, 0.8F);
            SocketLinkFx.ribbon(vc, m, camLocal, new Vec3(0.29, 6.5 / 16 + 0.42 * p, 0.5 + hz * 0.8), new Vec3(0.71, 6.5 / 16 + 0.42 * p, 0.5 + hz * 0.8), 0.01F, PALE, 0.5F);
            if (level.random.nextInt(3) == 0) level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    be.getBlockPos().getX() + spot.x, be.getBlockPos().getY() + spot.y, be.getBlockPos().getZ() + spot.z, 0, 0.02, 0);
        }
    }

    /** A machine's working loop: swells in, dies out, linear falloff (gone past ~16 blocks); one per block. */
    static final class Hum extends AbstractTickableSoundInstance {
        private static final Map<BlockPos, Hum> PLAYING = new HashMap<>();
        private final BlockPos pos;
        private final java.util.function.Predicate<net.minecraft.world.level.block.entity.BlockEntity> on;
        private final float max;

        private Hum(BlockPos pos, net.minecraft.sounds.SoundEvent sound, float max, java.util.function.Predicate<net.minecraft.world.level.block.entity.BlockEntity> on) {
            super(sound, SoundSource.BLOCKS, RandomSource.create());
            this.pos = pos.immutable(); this.on = on; this.max = max;
            looping = true; delay = 0; volume = 0.01F; pitch = 1F;
            attenuation = SoundInstance.Attenuation.LINEAR;
            x = pos.getX() + 0.5; y = pos.getY() + 0.6; z = pos.getZ() + 0.5;
        }

        static void ensure(BlockPos p, net.minecraft.sounds.SoundEvent sound, float max, java.util.function.Predicate<net.minecraft.world.level.block.entity.BlockEntity> on) {
            Hum h = PLAYING.get(p);
            if (h != null && !h.isStopped()) return;
            h = new Hum(p, sound, max, on);
            PLAYING.put(h.pos, h);
            Minecraft.getInstance().getSoundManager().play(h);
        }

        @Override
        public void tick() {
            var lvl = Minecraft.getInstance().level;
            boolean active = lvl != null && on.test(lvl.getBlockEntity(pos));
            volume += ((active ? max : 0F) - volume) * 0.1F;
            if (!active && volume < 0.01F) { stop(); PLAYING.remove(pos); }
        }
    }

    public static final class Fan extends SafeBlockEntityRenderer<RealityFanBlockEntity> {
        public Fan(BlockEntityRendererProvider.Context c) {}

        @Override
        protected void renderSafe(RealityFanBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            var level = be.getLevel();
            if (level == null) return;
            BlockState state = be.getBlockState();
            Direction facing = state.getValue(EncasedFanBlock.FACING);
            var vb = buf.getBuffer(RenderType.cutoutMipped());
            int behind = LevelRenderer.getLightColor(level, be.getBlockPos().relative(facing.getOpposite()));
            int front = LevelRenderer.getLightColor(level, be.getBlockPos().relative(facing));
            // Create's own half shaft at the back, our crimson propeller at Create's speed curve
            KineticBlockEntityRenderer.standardKineticRotationTransform(CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, facing.getOpposite()), be, behind).renderInto(ms, vb);
            float t = level.getGameTime() + pt;
            float speed = be.getSpeed() * 5;
            if (speed > 0) speed = Mth.clamp(speed, 80, 64 * 20);
            if (speed < 0) speed = Mth.clamp(speed, -64 * 20, -80);
            float angle = (t * speed * 3 / 10F % 360) * DEG;
            KineticBlockEntityRenderer.kineticRotationTransform(CachedBuffers.partialFacing(SpacePartials.FAN_PROPELLER, state, facing.getOpposite()), be, facing.getAxis(), angle, front).renderInto(ms, vb);
            // the catalyst floats at the hub, turning slowly, lit by the mode it sets
            if (!be.catalyst().isEmpty()) {
                ms.pushPose();
                ms.translate(0.5 + facing.getStepX() * 0.47, 0.5 + facing.getStepY() * 0.47, 0.5 + facing.getStepZ() * 0.47);
                ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(t * 2F));
                ms.scale(0.32F, 0.32F, 0.32F);
                Minecraft.getInstance().getItemRenderer().renderStatic(be.catalyst(), ItemDisplayContext.FIXED, SpaceRenderers.glow(front), overlay, ms, buf, level, 0);
                ms.popPose();
            }
            FanProcessingType type = be.rewritten();
            if (type != null && be.getSpeed() != 0) {
                ribbons(be, t, ms, buf, type);
                Hum.ensure(be.getBlockPos(), RealitySounds.FAN_LOOP.get(), 0.4F, b -> b instanceof RealityFanBlockEntity f && f.rewritten() != null && f.getSpeed() != 0);
            }
        }

        /** Colour of a processing's air: fire orange, smoke grey, water blue, soul cyan, anything else crimson. */
        static int tint(FanProcessingType type) {
            var k = com.simibubi.create.api.registry.CreateBuiltInRegistries.FAN_PROCESSING_TYPE.getKey(type);
            String p = k == null ? "" : k.getPath();
            if (p.contains("blast")) return 0xFF7A1E;
            if (p.contains("smok")) return 0xA8A2A0;
            if (p.contains("splash") || p.contains("wash")) return 0x3AA0FF;
            if (p.contains("haunt")) return 0x3FE0E8;
            if (p.contains("freez") || p.contains("ice") || p.contains("snow")) return 0xBFEFFF;
            if (p.contains("sand")) return 0xE8D08A;
            return CRIMSON;
        }

        /**
         * The rewritten air: four Aether ribbons leave the grille and spiral down the current, widening, in the colour of
         * the processing they carry with a crimson core, fading out where the air ends. Sucking reverses their flow.
         */
        private static void ribbons(RealityFanBlockEntity be, float t, PoseStack ms, MultiBufferSource buf, FanProcessingType type) {
            Direction out = be.blowDirection();
            if (out == null) return;
            float len = be.getAirCurrent() == null ? 6F : Math.max(1.5F, Math.min(be.getAirCurrent().maxDistance, 20F));
            boolean pushing = out == be.getBlockState().getValue(EncasedFanBlock.FACING);
            Vec3 d = new Vec3(be.getBlockState().getValue(EncasedFanBlock.FACING).step());
            Vec3 u = Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 v = d.cross(u).normalize(); u = v.cross(d).normalize();
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vec3 camLocal = cam.getPosition().subtract(Vec3.atLowerCornerOf(be.getBlockPos()));
            org.joml.Matrix4f m = ms.last().pose();
            var vc = buf.getBuffer(RenderType.lightning());
            int col = tint(type);
            float flow = (pushing ? 1 : -1) * Math.min(1F, Math.abs(be.getSpeed()) / 64F) * 0.08F + (pushing ? 0.02F : -0.02F);
            Vec3 origin = new Vec3(0.5, 0.5, 0.5).add(d.scale(0.52));
            int seg = Math.max(10, (int) (len * 4));
            for (int k = 0; k < 4; k++) {
                Vec3 prev = null;
                for (int i = 0; i <= seg; i++) {
                    double s = i / (double) seg;
                    double along = s * len;
                    double r = 0.28 + 0.22 * s;
                    double a = k * Math.PI / 2 + along * 1.6 - t * flow * 6;
                    Vec3 p = origin.add(d.scale(along)).add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
                    if (prev != null) {
                        float fade = (float) (Math.min(1, s * 6) * Math.pow(1 - s, 1.3));
                        float pulse = 0.65F + 0.35F * Mth.sin((float) (along * 2.2 - t * flow * 40) + k);
                        SocketLinkFx.ribbon(vc, m, camLocal, prev, p, 0.035F, col, 0.4F * fade * pulse);
                        SocketLinkFx.ribbon(vc, m, camLocal, prev, p, 0.012F, CRIMSON, 0.55F * fade * pulse);
                    }
                    prev = p;
                }
            }
        }
    }

    private RealityRenderers() {}
}
