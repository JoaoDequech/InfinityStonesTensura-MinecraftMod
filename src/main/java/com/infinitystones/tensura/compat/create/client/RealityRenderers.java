package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.reality.AetherDistillerBlockEntity;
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
            if (be.running()) Hum.ensure(be.getBlockPos());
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

    /** The still's boiling loop while it works: swells in, dies out, linear falloff (gone past ~16 blocks). */
    static final class Hum extends AbstractTickableSoundInstance {
        private static final Map<BlockPos, Hum> PLAYING = new HashMap<>();
        private final BlockPos pos;

        private Hum(BlockPos pos) {
            super(RealitySounds.DISTILLER_LOOP.get(), SoundSource.BLOCKS, RandomSource.create());
            this.pos = pos.immutable();
            looping = true; delay = 0; volume = 0.01F; pitch = 1F;
            attenuation = SoundInstance.Attenuation.LINEAR;
            x = pos.getX() + 0.5; y = pos.getY() + 0.7; z = pos.getZ() + 0.5;
        }

        static void ensure(BlockPos p) {
            Hum h = PLAYING.get(p);
            if (h != null && !h.isStopped()) return;
            h = new Hum(p);
            PLAYING.put(h.pos, h);
            Minecraft.getInstance().getSoundManager().play(h);
        }

        @Override
        public void tick() {
            var lvl = Minecraft.getInstance().level;
            boolean on = lvl != null && lvl.getBlockEntity(pos) instanceof AetherDistillerBlockEntity be && be.running();
            volume += ((on ? 0.5F : 0F) - volume) * 0.1F;
            if (!on && volume < 0.01F) { stop(); PLAYING.remove(pos); }
        }
    }

    private RealityRenderers() {}
}
