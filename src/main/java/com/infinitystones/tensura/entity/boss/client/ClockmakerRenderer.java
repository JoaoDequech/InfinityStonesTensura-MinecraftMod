package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.ClockmakerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Four-Armed Clockmaker: brass and habit ×1.45 (about 3.7 blocks). An emissive layer for the Time Stone's green
 * (the crystals, the eye, the ring of hours) breathes with his tempo and flickers on Rewind; the real Time Stone
 * turns on the pin of his chest dial; motes of green time drift off the crystals.
 */
public class ClockmakerRenderer extends MobRenderer<ClockmakerEntity, ClockmakerModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(InfinityStones.id("clockmaker"), "main");
    private static final ResourceLocation ALBEDO = InfinityStones.id("textures/entity/clockmaker/clockmaker.png");
    private static final ResourceLocation GLOW = InfinityStones.id("textures/entity/clockmaker/clockmaker_glow.png");
    static final float SCALE = 1.45F;

    public ClockmakerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ClockmakerModel(ctx.bakeLayer(LAYER)), 1.1F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, ClockmakerEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                float tempo = e.phase() == 3 ? 0.3F : e.phase() == 2 ? 0.18F : 0.1F;
                float k = 0.8F + 0.2F * Mth.sin(age * tempo);
                if (e.attack() == ClockmakerEntity.ATK_REWIND) k = 0.55F + 0.45F * Math.abs(Mth.sin(age * 0.9F));
                if (e.attack() == ClockmakerEntity.ATK_LAST) k = 1F;
                if (e.isDeadOrDying()) k *= 1 - Mth.clamp((e.deathTime + pt) / (float) ClockmakerEntity.DEATH_TICKS, 0, 1);
                int c = (int) (Mth.clamp(k, 0, 1) * 255);
                getParentModel().renderToBuffer(ps, bs.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c);
            }
        });
        // the Time Stone itself, turning on the dial pin, always lit
        addLayer(new RenderLayer<>(this) {
            private final ItemStack stone = new ItemStack(com.infinitystones.tensura.registry.ModItems.TIME_STONE.get());
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, ClockmakerEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                if (!e.carriesStone() || e.isDeadOrDying()) return;
                ps.pushPose();
                getParentModel().toStone(ps);
                ps.mulPose(Axis.ZP.rotationDegrees(180));
                ps.mulPose(Axis.YP.rotationDegrees(age * 4));
                float s = 0.28F + 0.03F * Mth.sin(age * 0.2F);
                ps.scale(s, s, s);
                Minecraft.getInstance().getItemRenderer().renderStatic(stone, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, ps, bs, e.level(), e.getId());
                ps.popPose();
            }
        });
    }

    @Override
    protected void scale(ClockmakerEntity e, PoseStack ps, float pt) { ps.scale(SCALE, SCALE, SCALE); }

    @Override
    public void render(ClockmakerEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource bs, int light) {
        getModel().dying = e.isDeadOrDying();
        super.render(e, yaw, pt, ps, bs, light);
        if (Minecraft.getInstance().isPaused() || e.isDeadOrDying()) return;
        // green motes of time drift off the crystals; denser when the stone is in him, and at Midnight
        int every = e.phase() == 3 ? 1 : 2;
        if (e.tickCount % every == 0 && e.getRandom().nextFloat() < (e.carriesStone() ? 0.9F : 0.4F)) {
            var rnd = e.getRandom();
            Vec3 fwd = Vec3.directionFromRotation(0, e.yBodyRot);
            double h = 1.2 + rnd.nextDouble() * 2.6;
            double side = (rnd.nextDouble() - 0.5) * 1.6;
            e.level().addParticle(new DustParticleOptions(new Vector3f(0.35F, 1F, 0.5F), 0.7F + rnd.nextFloat() * 0.5F),
                    e.getX() - fwd.z * side - fwd.x * 0.3, e.getY() + h, e.getZ() + fwd.x * side - fwd.z * 0.3, 0, 0.015, 0);
        }
        if (e.carriesStone() && e.tickCount % 5 == 0) {
            Vec3 fwd = Vec3.directionFromRotation(0, e.yBodyRot);
            e.level().addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    e.getX() + fwd.x * 0.55, e.getY() + 2.75, e.getZ() + fwd.z * 0.55, fwd.x * 0.01, 0.01, fwd.z * 0.01);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ClockmakerEntity e) { return ALBEDO; }

    @Override
    protected float getFlipDegrees(ClockmakerEntity e) { return 0; }
}
