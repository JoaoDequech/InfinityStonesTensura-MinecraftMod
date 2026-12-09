package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.space.FoldControllerBlockEntity;
import com.infinitystones.tensura.compat.create.space.StoneSocketBlockEntity;
import com.infinitystones.tensura.compat.create.space.VoidCondenserBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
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

/** Renderers of the Space line: the Create half-shaft turning under each machine, and the stone floating in its socket. */
public final class SpaceRenderers {

    /** The input shaft coming up from below, turning at the network speed (drawn with Create's own shaft model). */
    static void shaftBelow(KineticBlockEntity be, PoseStack ms, MultiBufferSource buf, int light) {
        SuperByteBuffer shaft = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, be.getBlockState(), Direction.DOWN);
        KineticBlockEntityRenderer.kineticRotationTransform(shaft, be, Direction.Axis.Y, KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y), light)
                .renderInto(ms, buf.getBuffer(RenderType.solid()));
    }

    public static final class Condenser extends SafeBlockEntityRenderer<VoidCondenserBlockEntity> {
        public Condenser(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(VoidCondenserBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            shaftBelow(be, ms, buf, light);
        }
    }

    public static final class Controller extends SafeBlockEntityRenderer<FoldControllerBlockEntity> {
        public Controller(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(FoldControllerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            shaftBelow(be, ms, buf, light);
        }
    }

    public static final class Socket extends SafeBlockEntityRenderer<StoneSocketBlockEntity> {
        public Socket(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(StoneSocketBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            if (be.stone().isEmpty() || be.getLevel() == null) return;
            float t = be.getLevel().getGameTime() + pt;
            ms.pushPose();
            ms.translate(0.5, 1.25 + Math.sin(t / 14.0) * 0.06, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(t * 2.2F));
            ms.scale(0.75F, 0.75F, 0.75F);
            Minecraft.getInstance().getItemRenderer().renderStatic(be.stone(), ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, overlay, ms, buf, be.getLevel(), 0);
            ms.popPose();
        }
    }

    private SpaceRenderers() {}
}
