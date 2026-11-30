package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.HollowWardenEntity;
import com.infinitystones.tensura.skill.ability.extra.fear.mob.client.Shaders;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

public class HollowWardenRenderer extends MobRenderer<HollowWardenEntity, HollowWardenModel> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            InfinityStones.id("hollow_warden"), "main");

    private static final ResourceLocation ALBEDO =
            InfinityStones.id("textures/entity/hollow_warden/hollow_warden_albedo.png");
    private static final ResourceLocation EMISSIVE =
            InfinityStones.id("textures/entity/hollow_warden/hollow_warden_mer.png");

    private static final float SCALE = 3.5F;
    private static final float SHADOW_SIZE = 2.0F;

    public HollowWardenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HollowWardenModel(ctx.bakeLayer(LAYER)), SHADOW_SIZE);
    }

    @Override
    public ResourceLocation getTextureLocation(HollowWardenEntity entity) {
        return ALBEDO;
    }

    @Override
    public void render(HollowWardenEntity entity, float yaw, float partial, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.scale(SCALE, SCALE, SCALE);

        // Base albedo pass
        super.render(entity, yaw, partial, pose, buffers, light);

        // Emissive pass (MER texture via eyes render type for Iris compat)
        float cap = Shaders.glowCap();
        int phase = entity.getPhase();
        boolean transitioning = entity.isTransitioning();

        // Pulsing emissive intensity based on phase state
        float pulse;
        if (transitioning) {
            pulse = 0.6F + Mth.sin((entity.tickCount + partial) * 0.4F) * 0.4F;
        } else if (phase == HollowWardenEntity.PHASE_2) {
            pulse = 0.8F + Mth.sin((entity.tickCount + partial) * 0.1F) * 0.2F;
        } else {
            pulse = 0.5F + Mth.sin((entity.tickCount + partial) * 0.06F) * 0.15F;
        }

        float alpha = Mth.clamp(pulse * cap, 0F, 1F);
        int a = (int) (255 * alpha);

        VertexConsumer emissiveVc = buffers.getBuffer(RenderType.eyes(EMISSIVE));
        this.model.renderToBuffer(pose, emissiveVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(a, 255, 255, 255));

        pose.popPose();
    }

    @Override
    protected boolean shouldShowName(HollowWardenEntity entity) {
        return false;
    }
}