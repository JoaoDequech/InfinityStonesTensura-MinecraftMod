package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.StellarCrucibleBlockEntity;
import com.infinitystones.tensura.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * BlockEntityRenderer for the Stellar Crucible. Renders a multi-ring mechanical assembly
 * with RPM-dependent rotation speeds, gem-colored emissive overlays, a pulsing mini-star
 * billboard, and a vertical fusion beam when actively processing.
 *
 * <p>All render types use entity_translucent variants compatible with Iris/Oculus shaders.
 * Emissive intensity scales linearly between MIN_RPM (0.3) and MAX_RPM (1.0).</p>
 */
public final class StellarCrucibleRenderer implements BlockEntityRenderer<StellarCrucibleBlockEntity> {

    private static final ResourceLocation TEX_BASE = InfinityStones.id("block/stellar_crucible/base");
    private static final ResourceLocation TEX_EMISSIVE = InfinityStones.id("block/stellar_crucible/emissive_mask");
    private static final ResourceLocation TEX_STAR_CORE = InfinityStones.id("block/stellar_crucible/star_core");
    private static final ResourceLocation TEX_BEAM = InfinityStones.id("block/stellar_crucible/beam");

    private static final Vector3f COLOR_SPACE = new Vector3f(0.2f, 0.5f, 1.0f);
    private static final Vector3f COLOR_TIME = new Vector3f(0.2f, 1.0f, 0.4f);
    private static final Vector3f COLOR_POWER = new Vector3f(1.0f, 0.2f, 0.3f);
    private static final Vector3f COLOR_REALITY = new Vector3f(0.7f, 0.2f, 1.0f);
    private static final Vector3f COLOR_SOUL = new Vector3f(1.0f, 0.6f, 0.2f);
    private static final Vector3f COLOR_MIND = new Vector3f(1.0f, 0.9f, 0.2f);
    private static final Vector3f COLOR_DEFAULT = new Vector3f(0.8f, 0.8f, 0.8f);

    private final ModelPart base;
    private final ModelPart ringOuter;
    private final ModelPart ringMiddle;
    private final ModelPart ringInner;

    public StellarCrucibleRenderer(BlockEntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(StellarCrucibleModel.LAYER);
        this.base = root.getChild("base");
        this.ringOuter = base.getChild("ring_outer");
        this.ringMiddle = base.getChild("ring_middle");
        this.ringInner = base.getChild("ring_inner");
    }

    @Override
    public void render(StellarCrucibleBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        float rpm = Math.abs(be.getSpeed());
        StellarCrucibleBlockEntity.MachineState state = be.getMachineState();
        long tick = be.getLevel() != null ? be.getLevel().getGameTime() : 0;
        float t = tick + partialTick;

        pose.pushPose();
        pose.translate(0.5, 1.5, 0.5);
        pose.mulPose(Axis.ZP.rotationDegrees(180F));

        // Overloaded shake effect
        if (state == StellarCrucibleBlockEntity.MachineState.OVERLOADED) {
            float shake = 0.05f;
            float sx = ((be.getBlockPos().getX() * 17L + tick) % 100) / 100f * shake * 2 - shake;
            float sy = ((be.getBlockPos().getY() * 31L + tick) % 100) / 100f * shake * 2 - shake;
            float sz = ((be.getBlockPos().getZ() * 13L + tick) % 100) / 100f * shake * 2 - shake;
            pose.translate(sx, sy, sz);
        }

        // Ring rotation: degrees per tick scaled by RPM, converted to radians
        float speedFactor = state == StellarCrucibleBlockEntity.MachineState.OVERLOADED ? 3.0f : 1.0f;
        float outerAngle = t * rpm * 0.5f * speedFactor * 0.017453292f;
        float middleAngle = -t * rpm * 0.75f * speedFactor * 0.017453292f;
        float innerAngle = t * rpm * 1.0f * speedFactor * 0.017453292f;

        ringOuter.yRot = outerAngle;
        ringMiddle.yRot = middleAngle;
        ringInner.yRot = innerAngle;

        // Render base model
        VertexConsumer baseConsumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_BASE));
        base.render(pose, baseConsumer, packedLight, OverlayTexture.NO_OVERLAY);

        // Emissive overlay with gem color tint
        float emissiveIntensity = computeEmissiveIntensity(rpm, state);
        Vector3f gemColor = getGemColor(be);
        if (emissiveIntensity > 0.01f) {
            renderEmissiveOverlay(pose, buffer, emissiveIntensity, gemColor, state, tick);
        }

        // Mini star and beam when working or completed
        boolean showStar = state == StellarCrucibleBlockEntity.MachineState.WORKING
                || state == StellarCrucibleBlockEntity.MachineState.COMPLETED;
        if (showStar) {
            renderMiniStar(pose, buffer, t, gemColor);
            if (state == StellarCrucibleBlockEntity.MachineState.WORKING) {
                renderBeam(pose, buffer, t, gemColor);
            }
        }

        // Spawn state-dependent particles every frame (client-side only, cheap)
        be.spawnParticlesForState();

        pose.popPose();
    }

    private float computeEmissiveIntensity(float rpm, StellarCrucibleBlockEntity.MachineState state) {
        if (state == StellarCrucibleBlockEntity.MachineState.IDLE) return 0.0f;
        if (state == StellarCrucibleBlockEntity.MachineState.STARTING) return 0.2f;
        if (state == StellarCrucibleBlockEntity.MachineState.OVERLOADED) return 1.0f;
        float minRpm = StellarCrucibleBlockEntity.MIN_RPM;
        float maxRpm = StellarCrucibleBlockEntity.MAX_RPM;
        float clamped = Math.max(minRpm, Math.min(maxRpm, rpm));
        return 0.3f + 0.7f * (clamped - minRpm) / (maxRpm - minRpm);
    }

    private Vector3f getGemColor(StellarCrucibleBlockEntity be) {
        Item gemItem = be.getInventory().getStackInSlot(StellarCrucibleBlockEntity.SLOT_GEM).getItem();
        if (gemItem == ModItems.SPACE_STONE.get()) return COLOR_SPACE;
        if (gemItem == ModItems.TIME_STONE.get()) return COLOR_TIME;
        if (gemItem == ModItems.POWER_STONE.get()) return COLOR_POWER;
        if (gemItem == ModItems.REALITY_STONE.get()) return COLOR_REALITY;
        if (gemItem == ModItems.SOUL_STONE.get()) return COLOR_SOUL;
        if (gemItem == ModItems.MIND_STONE.get()) return COLOR_MIND;
        return COLOR_DEFAULT;
    }

    /**
     * Renders emissive overlay using a TintedVertexConsumer that overrides per-vertex colors.
     * This avoids accessing private ModelPart.cubes which is not available in 1.21.1.
     */
    private void renderEmissiveOverlay(PoseStack pose, MultiBufferSource buffer,
                                       float intensity, Vector3f gemColor,
                                       StellarCrucibleBlockEntity.MachineState state, long tick) {
        float r = gemColor.x() * intensity;
        float g = gemColor.y() * intensity;
        float b = gemColor.z() * intensity;

        if (state == StellarCrucibleBlockEntity.MachineState.OVERLOADED && (tick / 5) % 2 == 0) {
            r = 1.0f;
            g = 0.3f;
            b = 0.3f;
        }

        VertexConsumer baseConsumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(TEX_EMISSIVE));
        VertexConsumer tinted = new TintedVertexConsumer(baseConsumer, r, g, b, 1.0f);
        int fullBright = LightTexture.FULL_BRIGHT;

        ringOuter.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
        ringMiddle.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
        ringInner.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
    }

    /**
     * VertexConsumer wrapper that overrides setColor on every vertex to apply a uniform tint.
     * Standard approach for colored overlays in NeoForge 1.21.1 where ModelPart internals are private.
     */
    private record TintedVertexConsumer(VertexConsumer delegate, float r, float g, float b, float a) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return delegate.addVertex(x, y, z); }
        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return delegate.setColor((int)(r * 255), (int)(g * 255), (int)(b * 255), (int)(a * 255));
        }
        @Override public VertexConsumer setUv(float u, float v) { return delegate.setUv(u, v); }
        @Override public VertexConsumer setUv1(int u, int v) { return delegate.setUv1(u, v); }
        @Override public VertexConsumer setUv2(int u, int v) { return delegate.setUv2(u, v); }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return delegate.setNormal(x, y, z); }
    }

    /**
     * Pulsing billboard mini-star above the gem slot. Entity_translucent with full brightness.
     */
    private void renderMiniStar(PoseStack pose, MultiBufferSource buffer, float t, Vector3f gemColor) {
        pose.pushPose();
        pose.translate(0, -0.75, 0);

        float scale = 0.8f + (float) Math.sin(t * 0.1) * 0.2f;
        float rotation = t * 0.017453292f;

        pose.mulPose(Axis.YP.rotation(rotation));
        pose.scale(scale, scale, scale);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_STAR_CORE));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();
        float hs = 0.25f;
        float cr = gemColor.x(), cg = gemColor.y(), cb = gemColor.z();

        // Front face
        consumer.addVertex(mat, -hs, -hs, 0).setColor(cr, cg, cb, 1f).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);
        consumer.addVertex(mat, hs, -hs, 0).setColor(cr, cg, cb, 1f).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);
        consumer.addVertex(mat, hs, hs, 0).setColor(cr, cg, cb, 1f).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);
        consumer.addVertex(mat, -hs, hs, 0).setColor(cr, cg, cb, 1f).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);

        // Back face
        consumer.addVertex(mat, -hs, hs, 0).setColor(cr, cg, cb, 1f).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);
        consumer.addVertex(mat, hs, hs, 0).setColor(cr, cg, cb, 1f).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);
        consumer.addVertex(mat, hs, -hs, 0).setColor(cr, cg, cb, 1f).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);
        consumer.addVertex(mat, -hs, -hs, 0).setColor(cr, cg, cb, 1f).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);

        pose.popPose();
    }

    /**
     * Vertical fusion beam from gem to star. Alpha falloff from base (1.0) to top (0.3).
     * UV scrolls vertically over time for flowing effect.
     */
    private void renderBeam(PoseStack pose, MultiBufferSource buffer, float t, Vector3f gemColor) {
        pose.pushPose();
        float beamBaseY = -0.5f;
        float beamTopY = -1.75f;
        float beamWidth = 0.08f;
        float uvOffset = (t * 0.05f) % 1.0f;

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_BEAM));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();
        float cr = gemColor.x(), cg = gemColor.y(), cb = gemColor.z();

        for (int side = 0; side < 4; side++) {
            float angle = side * 90f * 0.017453292f;
            float dx = (float) Math.cos(angle) * beamWidth;
            float dz = (float) Math.sin(angle) * beamWidth;
            float dxNext = (float) Math.cos(angle + 90f * 0.017453292f) * beamWidth;
            float dzNext = (float) Math.sin(angle + 90f * 0.017453292f) * beamWidth;

            float u0 = side * 0.25f;
            float u1 = u0 + 0.25f;
            float v0 = uvOffset;
            float v1 = uvOffset + 1.0f;

            consumer.addVertex(mat, dx, beamBaseY, dz).setColor(cr, cg, cb, 1.0f).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, dxNext, beamBaseY, dzNext).setColor(cr, cg, cb, 1.0f).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, dxNext, beamTopY, dzNext).setColor(cr, cg, cb, 0.3f).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, dx, beamTopY, dz).setColor(cr, cg, cb, 0.3f).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
        }

        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(StellarCrucibleBlockEntity be) {
        return be.getMachineState() == StellarCrucibleBlockEntity.MachineState.WORKING
                || be.getMachineState() == StellarCrucibleBlockEntity.MachineState.COMPLETED;
    }
}