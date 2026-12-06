package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.TitanEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Titan of Magma and Chains: basalt body ×2 scale (about 4 blocks) with an emissive magma layer that pulses, flares on the open core and cools down on death. */
public class TitanRenderer extends MobRenderer<TitanEntity, TitanModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(InfinityStones.id("titan"), "main");
    private static final ResourceLocation ALBEDO = InfinityStones.id("textures/entity/titan/titan.png");
    private static final ResourceLocation GLOW = InfinityStones.id("textures/entity/titan/titan_glow.png");

    public TitanRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new TitanModel(ctx.bakeLayer(LAYER)), 2.2F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, TitanEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                float k = 0.78F + 0.22F * Mth.sin(age * (e.phase() == 1 ? 0.12F : e.phase() == 2 ? 0.2F : 0.32F));
                if (e.attack() == TitanEntity.ATK_LAST) k = 0.6F + 0.4F * Math.abs(Mth.sin(age * 0.6F));
                if (e.isDeadOrDying()) k *= 1 - Mth.clamp((e.deathTime + pt) / (float) TitanEntity.DEATH_TICKS, 0, 1);
                int c = (int) (Mth.clamp(k, 0, 1) * 255);
                getParentModel().renderToBuffer(ps, bs.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c);
            }
        });
        // the Power Stone held in the chest: hidden behind the plates, revealed when they swing open in phase 3;
        // while closed its light leaks through the seam between them
        addLayer(new RenderLayer<>(this) {
            private final ItemStack stone = new ItemStack(com.infinitystones.tensura.registry.ModItems.POWER_STONE.get());
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, TitanEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                if (!e.carriesStone() || e.isDeadOrDying()) return;
                float open = getParentModel().openness(e.getId());
                if (open > 0.15F) {
                    ps.pushPose();
                    getParentModel().toCore(ps);
                    ps.mulPose(Axis.ZP.rotationDegrees(180));
                    ps.mulPose(Axis.YP.rotationDegrees(age * 3));
                    float s = 0.45F * Math.min(1, open * 1.3F);
                    ps.scale(s, s, s);
                    Minecraft.getInstance().getItemRenderer().renderStatic(stone, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY, ps, bs, e.level(), e.getId());
                    ps.popPose();
                }
                if (open < 0.5F && e.tickCount % 3 == 0 && !Minecraft.getInstance().isPaused()) {
                    var fwd = net.minecraft.world.phys.Vec3.directionFromRotation(0, e.yBodyRot);
                    e.level().addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.65F, 0.25F, 1F), 1.1F),
                            e.getX() + fwd.x * 1.15, e.getY() + 2.9 + e.getRandom().nextFloat() * 0.9, e.getZ() + fwd.z * 1.15, 0, 0.02, 0);
                }
            }
        });
    }

    @Override
    protected void scale(TitanEntity e, PoseStack ps, float pt) {
        ps.scale(2.0F, 2.0F, 2.0F);
    }

    /** Cooling on death: no red hurt tint, the magma fades out and the basalt darkens towards a statue. */
    @Override
    public void render(TitanEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource bs, int light) {
        getModel().cooling = e.isDeadOrDying();
        if (e.isDeadOrDying()) {
            float k = Mth.clamp((e.deathTime + pt) / (float) TitanEntity.DEATH_TICKS, 0, 1);
            int sky = LightTexture.sky(light), block = (int) (LightTexture.block(light) * (1 - 0.6F * k));
            light = LightTexture.pack(block, (int) (sky * (1 - 0.5F * k)));
        }
        super.render(e, yaw, pt, ps, bs, light);
    }

    @Override
    protected float getFlipDegrees(TitanEntity e) { return 0; }   // kneels instead of tipping over

    @Override
    public ResourceLocation getTextureLocation(TitanEntity e) { return ALBEDO; }
}
