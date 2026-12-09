package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.space.FoldControllerBlockEntity;
import com.infinitystones.tensura.compat.create.space.StoneSocketBlockEntity;
import com.infinitystones.tensura.compat.create.space.VoidCondenserBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renderers of the Space line, Create style: static housing in the block model, moving parts drawn here and driven by
 * the network speed (shaft, rotor, cog, iris), plus the dust level and the socket's claws. Glowing parts use a strong
 * torch level of block light (never full bright), so they glow at night without looking out of place by day.
 */
public final class SpaceRenderers {
    private static final float DEG = (float) (Math.PI / 180);

    /** Block light raised to a strong torch, sky light kept: glows, but within the world's range. */
    static int glow(int light) {
        return LightTexture.pack(Math.max(LightTexture.block(light), 12), LightTexture.sky(light));
    }

    /** Angle of a part turning on Y at {@code rpm} (Create's formula), in radians. */
    static float angle(KineticBlockEntity be, float rpm, float pt) {
        if (be.getLevel() == null || rpm == 0) return 0;
        float t = be.getLevel().getGameTime() + pt;
        return (t * rpm * 3F / 10F % 360F) * DEG;
    }

    /** The input shaft coming up from below, turning at the network speed (drawn with Create's own shaft model). */
    static void shaftBelow(KineticBlockEntity be, PoseStack ms, MultiBufferSource buf, int light) {
        SuperByteBuffer shaft = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, be.getBlockState(), Direction.DOWN);
        KineticBlockEntityRenderer.kineticRotationTransform(shaft, be, Direction.Axis.Y, KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y), light)
                .renderInto(ms, buf.getBuffer(RenderType.solid()));
    }

    public static final class Condenser extends SafeBlockEntityRenderer<VoidCondenserBlockEntity> {
        /** Shown dial value per condenser, eased toward the real fill like Create's gauges. */
        private static final Map<VoidCondenserBlockEntity, float[]> DIAL = new WeakHashMap<>();

        public Condenser(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(VoidCondenserBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            shaftBelow(be, ms, buf, light);
            // the rotor follows the shaft; fed by a seated stone it turns on its own, slowly
            float rpm = be.getSpeed() != 0 ? be.getSpeed() : be.socketPowered() ? 24 : 0;
            CachedBuffers.partial(SpacePartials.ROTOR, be.getBlockState())
                    .center().rotateY(angle(be, rpm, pt)).uncenter()
                    .light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
            float fill = be.fill();
            float[] d = DIAL.computeIfAbsent(be, k -> new float[]{fill});
            d[0] += (fill - d[0]) * 0.08F;
            float px = 8 / 16F, py = 1.5F / 16F, pz = -0.6F / 16F;
            CachedBuffers.partial(SpacePartials.NEEDLE, be.getBlockState())
                    .translate(px, py, pz).rotateZ((70 - d[0] * 140) * DEG).translate(-px, -py, -pz)
                    .light(glow(light)).renderInto(ms, buf.getBuffer(RenderType.solid()));
            if (fill > 0.01F) {
                float y0 = 6 / 16F;
                CachedBuffers.partial(SpacePartials.DUST, be.getBlockState())
                        .translate(0, y0, 0).scale(1, 1 + fill * 4F, 1).translate(0, -y0, 0)
                        .light(glow(light)).renderInto(ms, buf.getBuffer(RenderType.translucent()));
            }
        }
    }

    public static final class Controller extends SafeBlockEntityRenderer<FoldControllerBlockEntity> {
        public Controller(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(FoldControllerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            shaftBelow(be, ms, buf, light);
            // Create's own cogwheel turning inside the windows
            SuperByteBuffer cog = CachedBuffers.partial(AllPartialModels.SHAFTLESS_COGWHEEL, be.getBlockState());
            KineticBlockEntityRenderer.kineticRotationTransform(cog, be, Direction.Axis.Y, KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y), light)
                    .renderInto(ms, buf.getBuffer(RenderType.solid()));
            // the iris on top: half speed, lit while the ring is fed
            boolean on = be.active();
            float rpm = be.getSpeed() != 0 ? be.getSpeed() * 0.5F : on ? 12 : 0;
            CachedBuffers.partial(SpacePartials.IRIS, be.getBlockState())
                    .center().rotateY(-angle(be, rpm, pt)).uncenter()
                    .light(on ? glow(light) : light).renderInto(ms, buf.getBuffer(RenderType.translucent()));
            FilteringRenderer.renderOnBlockEntity(be, pt, ms, buf, light, overlay);
        }
    }

    public static final class Socket extends SafeBlockEntityRenderer<StoneSocketBlockEntity> {
        /** Claw closure per socket, 0 open .. 1 closed, eased each frame. */
        private static final Map<StoneSocketBlockEntity, float[]> CLOSE = new WeakHashMap<>();

        public Socket(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(StoneSocketBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            if (be.getLevel() == null) return;
            float t = be.getLevel().getGameTime() + pt;
            boolean seated = !be.stone().isEmpty();
            float[] c = CLOSE.computeIfAbsent(be, k -> new float[]{seated ? 1 : 0});
            c[0] += ((seated ? 1 : 0) - c[0]) * 0.12F;
            float k = c[0] * c[0] * (3 - 2 * c[0]);
            // four claws hinged at the cradle rim: open leaning out, closed gripping the stone
            float tilt = (-38 + 30 * k) * DEG;
            for (int i = 0; i < 4; i++) {
                CachedBuffers.partial(SpacePartials.CLAW, be.getBlockState())
                        .center().rotateY(i * 90 * DEG).uncenter()
                        .translate(8 / 16F, 9 / 16F, 3.5F / 16F).rotateX(tilt).translate(-8 / 16F, -9 / 16F, -3.5F / 16F)
                        .light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
            }
            if (!seated) return;
            // orbit ring and the stone itself, both glowing
            CachedBuffers.partial(SpacePartials.RING, be.getBlockState())
                    .translate(0.5, 12.25 / 16F, 0.5).rotateY(t * 2.5F * DEG).rotateX(18 * DEG).scale(0.4F + 0.6F * k).translate(-0.5, -12.25 / 16F, -0.5)
                    .light(glow(light)).renderInto(ms, buf.getBuffer(RenderType.translucent()));
            ms.pushPose();
            ms.translate(0.5, 0.95 + Math.sin(t / 14.0) * 0.03, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(t * 2.2F));
            ms.scale(0.75F, 0.75F, 0.75F);
            Minecraft.getInstance().getItemRenderer().renderStatic(be.stone(), ItemDisplayContext.GROUND, glow(light), overlay, ms, buf, be.getLevel(), 0);
            ms.popPose();
        }
    }

    private SpaceRenderers() {}
}
