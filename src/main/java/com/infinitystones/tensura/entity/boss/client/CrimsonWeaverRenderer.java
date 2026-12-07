package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.CrimsonWeaverEntity;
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
 * The Crimson Weaver: wine, black and gold ×1.35 (about 3.4 blocks, gliding on his pool). An emissive layer for the
 * Aether's red (the robe, the drops, the seam of the mask, the cage of his ribs) beats like a heart, faster in the last
 * phase; the real Aether beats in the cage of his ribs; red drops fall off him and hiss, sparks rise when he carries it.
 */
public class CrimsonWeaverRenderer extends MobRenderer<CrimsonWeaverEntity, CrimsonWeaverModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(InfinityStones.id("crimson_weaver"), "main");
    private static final ResourceLocation ALBEDO = InfinityStones.id("textures/entity/crimson_weaver/crimson_weaver.png");
    private static final ResourceLocation GLOW = InfinityStones.id("textures/entity/crimson_weaver/crimson_weaver_glow.png");
    static final float SCALE = 1.35F;

    public CrimsonWeaverRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CrimsonWeaverModel(ctx.bakeLayer(LAYER)), 0.9F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, CrimsonWeaverEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                float tempo = e.phase() == 3 ? 0.22F : e.phase() == 2 ? 0.14F : 0.08F;
                float k = 0.8F + 0.2F * Mth.sin(age * tempo);
                if (e.attack() == CrimsonWeaverEntity.ATK_LAST) k = 0.55F + 0.45F * Math.abs(Mth.sin(age * 0.7F));
                if (e.isDeadOrDying()) k *= 1 - Mth.clamp((e.deathTime + pt) / (float) CrimsonWeaverEntity.DEATH_TICKS, 0, 1) * 0.7F;
                int c = (int) (Mth.clamp(k, 0, 1) * 255);
                getParentModel().renderToBuffer(ps, bs.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c);
            }
        });
        // the Aether itself, beating in the cage of his ribs, always lit
        addLayer(new RenderLayer<>(this) {
            private final ItemStack stone = new ItemStack(com.infinitystones.tensura.registry.ModItems.AETHER.get());
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int light, CrimsonWeaverEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                if (!e.carriesStone() || e.isDeadOrDying()) return;
                ps.pushPose();
                getParentModel().toStone(ps);
                ps.mulPose(Axis.ZP.rotationDegrees(180));
                ps.mulPose(Axis.YP.rotationDegrees(age * 3));
                float s = 0.3F + 0.03F * Mth.sin(age * 0.15F);
                ps.scale(s, s, s);
                Minecraft.getInstance().getItemRenderer().renderStatic(stone, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, ps, bs, e.level(), e.getId());
                ps.popPose();
            }
        });
    }

    @Override
    protected void scale(CrimsonWeaverEntity e, PoseStack ps, float pt) { ps.scale(SCALE, SCALE, SCALE); }

    @Override
    public void render(CrimsonWeaverEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource bs, int light) {
        if (e.hidden()) return;
        getModel().dying = e.isDeadOrDying();
        super.render(e, yaw, pt, ps, bs, light);
        if (Minecraft.getInstance().isPaused() || e.isDeadOrDying()) return;
        var rnd = e.getRandom();
        // red drops fall off his robe; embers of Aether rise around him, more when she carries the stone
        if (e.tickCount % (e.phase() == 3 ? 1 : 2) == 0 && rnd.nextFloat() < (e.carriesStone() ? 0.9F : 0.4F)) {
            double a = rnd.nextDouble() * Math.PI * 2, r = 0.3 + rnd.nextDouble() * 0.7;
            e.level().addParticle(new DustParticleOptions(new Vector3f(0.9F, 0.1F, 0.18F), 0.6F + rnd.nextFloat() * 0.4F),
                    e.getX() + Math.cos(a) * r, e.getY() + rnd.nextDouble() * 0.8, e.getZ() + Math.sin(a) * r, 0, -0.03, 0);
        }
        if (e.tickCount % 3 == 0) {
            double a = rnd.nextDouble() * Math.PI * 2;
            e.level().addParticle(ParticleTypes.CRIMSON_SPORE, e.getX() + Math.cos(a) * 1.4, e.getY() + 1 + rnd.nextDouble() * 2.5, e.getZ() + Math.sin(a) * 1.4, 0, 0.02, 0);
        }
        if (e.carriesStone() && e.tickCount % 5 == 0) {
            Vec3 fwd = Vec3.directionFromRotation(0, e.yBodyRot);
            e.level().addParticle(ParticleTypes.FALLING_LAVA, e.getX() + fwd.x * 0.55, e.getY() + 2.4, e.getZ() + fwd.z * 0.55, fwd.x * 0.01, 0.01, fwd.z * 0.01);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CrimsonWeaverEntity e) { return ALBEDO; }

    @Override
    protected float getFlipDegrees(CrimsonWeaverEntity e) { return 0; }
}
