package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.WhisperingOracleEntity;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Whispering Oracle: indigo, violet, gold and parchment ×1.35 (about 3.6 blocks, floating). An emissive layer for
 * the Mind Stone's yellow (the brow, the spectral hands, the glowing last words on the parchment) breathes slowly, a
 * little faster each phase; the real Mind Stone is set in her brow (her copies have none: the one tell); motes of
 * thought and enchanting glyphs drift around her.
 */
public class WhisperingOracleRenderer extends MobRenderer<WhisperingOracleEntity, WhisperingOracleModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(InfinityStones.id("whispering_oracle"), "main");
    private static final ResourceLocation ALBEDO = InfinityStones.id("textures/entity/whispering_oracle/whispering_oracle.png");
    private static final ResourceLocation GLOW = InfinityStones.id("textures/entity/whispering_oracle/whispering_oracle_glow.png");
    static final float SCALE = 1.35F;

    public WhisperingOracleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WhisperingOracleModel(ctx.bakeLayer(LAYER)), 0.9F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, WhisperingOracleEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                float tempo = e.phase() == 3 ? 0.22F : e.phase() == 2 ? 0.14F : 0.08F;
                float k = 0.8F + 0.2F * Mth.sin(age * tempo);
                if (e.attack() == WhisperingOracleEntity.ATK_LAST) k = 0.55F + 0.45F * Math.abs(Mth.sin(age * 0.7F));
                if (e.isDeadOrDying()) k *= 1 - Mth.clamp((e.deathTime + pt) / (float) WhisperingOracleEntity.DEATH_TICKS, 0, 1) * 0.7F;
                int c = (int) (Mth.clamp(k, 0, 1) * 255);
                getParentModel().renderToBuffer(ps, bs.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c);
            }
        });
        // the Mind Stone itself, set in her brow, always lit
        addLayer(new RenderLayer<>(this) {
            private final ItemStack stone = new ItemStack(com.infinitystones.tensura.registry.ModItems.MIND_STONE.get());
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, WhisperingOracleEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                if (!e.carriesStone() || e.isCopy() || e.isDeadOrDying()) return;
                ps.pushPose();
                getParentModel().toStone(ps);
                ps.mulPose(Axis.ZP.rotationDegrees(180));
                ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(age * 0.05F) * 20));
                float s = 0.24F + 0.02F * Mth.sin(age * 0.15F);
                ps.scale(s, s, s);
                Minecraft.getInstance().getItemRenderer().renderStatic(stone, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, ps, bs, e.level(), e.getId());
                ps.popPose();
            }
        });
    }

    @Override
    protected void scale(WhisperingOracleEntity e, PoseStack ps, float pt) { ps.scale(SCALE, SCALE, SCALE); }

    @Override
    public void render(WhisperingOracleEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource bs, int light) {
        if (e.hidden()) return;
        getModel().dying = e.isDeadOrDying();
        super.render(e, yaw, pt, ps, bs, light);
        if (Minecraft.getInstance().isPaused() || e.isDeadOrDying()) return;
        var rnd = e.getRandom();
        // motes of thought drift off her; glyphs rise around her, more when she carries the stone
        if (e.tickCount % (e.phase() == 3 ? 1 : 2) == 0 && rnd.nextFloat() < (e.carriesStone() ? 0.9F : 0.4F)) {
            double a = rnd.nextDouble() * Math.PI * 2, r = 0.3 + rnd.nextDouble() * 0.7;
            e.level().addParticle(new DustParticleOptions(new Vector3f(1F, 0.82F, 0.25F), 0.6F + rnd.nextFloat() * 0.4F),
                    e.getX() + Math.cos(a) * r, e.getY() + rnd.nextDouble() * 0.8, e.getZ() + Math.sin(a) * r, 0, -0.03, 0);
        }
        if (e.tickCount % 3 == 0) {
            double a = rnd.nextDouble() * Math.PI * 2;
            e.level().addParticle(ParticleTypes.ENCHANT, e.getX() + Math.cos(a) * 1.4, e.getY() + 1 + rnd.nextDouble() * 2.5, e.getZ() + Math.sin(a) * 1.4, 0, 0.02, 0);
        }
        if (e.carriesStone() && e.tickCount % 5 == 0) {
            Vec3 fwd = Vec3.directionFromRotation(0, e.yBodyRot);
            e.level().addParticle(ParticleTypes.END_ROD, e.getX() + fwd.x * 0.45, e.getY() + 3.3, e.getZ() + fwd.z * 0.55, fwd.x * 0.01, 0.01, fwd.z * 0.01);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(WhisperingOracleEntity e) { return ALBEDO; }

    @Override
    protected float getFlipDegrees(WhisperingOracleEntity e) { return 0; }
}
