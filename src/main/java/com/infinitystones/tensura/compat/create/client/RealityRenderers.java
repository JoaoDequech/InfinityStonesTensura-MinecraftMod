package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.reality.AetherDistillerBlockEntity;
import com.infinitystones.tensura.compat.create.reality.RealityFanBlockEntity;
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
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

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
