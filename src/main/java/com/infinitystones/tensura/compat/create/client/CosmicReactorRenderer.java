package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CosmicReactorBlockEntity;
import com.infinitystones.tensura.fx.GameFeel;
import com.infinitystones.tensura.fx.GemFamily;
import com.infinitystones.tensura.fx.InfinityParticles;
import com.infinitystones.tensura.shard.client.ShardShaders;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * CelesTech-quality BlockEntityRenderer for the Cosmic Reactor.
 *
 * <p>Five distinct visual states (IDLE, STARTING, WORKING, COMPLETED, OVERLOADED) with
 * RPM-driven orthogonal containment ring rotation, pulsing field coils, a procedural
 * plasma core, electric arcs between coils and core, dynamic light levels, and
 * Iris/Oculus shader compatibility through {@link ShardShaders}.</p>
 *
 * <p>Hierarchy from {@link CosmicReactorModel}: base (static) → containment_ring_x (X-axis)
 * → containment_ring_z (Z-axis) → chamber (glass) → core (plasma). Coils are children of base.</p>
 */
public final class CosmicReactorRenderer implements BlockEntityRenderer<CosmicReactorBlockEntity> {

    private static final ResourceLocation TEX_BASE = InfinityStones.id("block/cosmic_reactor/base");
    private static final ResourceLocation TEX_EMISSIVE = InfinityStones.id("block/cosmic_reactor/emissive_mask");
    private static final ResourceLocation TEX_CORE = InfinityStones.id("block/cosmic_reactor/core");
    private static final ResourceLocation TEX_ARC = InfinityStones.id("block/cosmic_reactor/arc");

    // Rotation smoothing for orthogonal rings
    private float smoothRingXAngle;
    private float smoothRingZAngle;
    private float smoothCoreScale;
    private int completedFlashTicks;
    private boolean wasCompleted;

    private final ModelPart base;
    private final ModelPart ringX;
    private final ModelPart ringZ;
    private final ModelPart coilNorth;
    private final ModelPart coilSouth;
    private final ModelPart coilEast;
    private final ModelPart coilWest;
    private final ModelPart chamber;
    private final ModelPart core;

    public CosmicReactorRenderer(BlockEntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(CosmicReactorModel.LAYER);
        this.base = root.getChild("base");
        this.ringX = base.getChild("containment_ring_x");
        this.ringZ = base.getChild("containment_ring_z");
        this.coilNorth = base.getChild("coil_north");
        this.coilSouth = base.getChild("coil_south");
        this.coilEast = base.getChild("coil_east");
        this.coilWest = base.getChild("coil_west");
        this.chamber = base.getChild("chamber");
        this.core = base.getChild("core");
    }

    @Override
    public void render(CosmicReactorBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        CosmicReactorBlockEntity.MachineState state = be.getMachineState();
        float rpm = Math.abs(be.getSpeed());
        long tick = be.getLevel() != null ? be.getLevel().getGameTime() : 0;
        float t = tick + partialTick;

        // Dynamic light level based on state
        int dynamicLight = computeDynamicLight(state, tick);
        int effectiveLight = LightTexture.pack(
                Math.max(LightTexture.block(packedLight), dynamicLight),
                LightTexture.sky(packedLight));

        pose.pushPose();
        pose.translate(0.5, 1.5, 0.5);
        pose.mulPose(Axis.ZP.rotationDegrees(180F));

        // ── Overloaded shake ──────────────────────────────────────────────
        if (state == CosmicReactorBlockEntity.MachineState.OVERLOADED) {
            float shake = 0.08f;
            float sx = ((be.getBlockPos().getX() * 17L + tick) % 100) / 100f * shake * 2 - shake;
            float sy = ((be.getBlockPos().getY() * 31L + tick) % 100) / 100f * shake * 2 - shake;
            float sz = ((be.getBlockPos().getZ() * 13L + tick) % 100) / 100f * shake * 2 - shake;
            pose.translate(sx, sy, sz);
            if (tick % 10 == 0 && be.getLevel() != null && be.getLevel().isClientSide()) {
                GameFeel.triggerShake(0.05f, 8);
            }
        }

        // ── Orthogonal ring rotation with smooth acceleration ────────────
        float speedMultiplier = state == CosmicReactorBlockEntity.MachineState.OVERLOADED ? 3.0f : 1.0f;
        float targetXRate = rpm * 0.6f * speedMultiplier * 0.017453292f;
        float targetZRate = -rpm * 0.8f * speedMultiplier * 0.017453292f;

        boolean spinning = state != CosmicReactorBlockEntity.MachineState.IDLE;
        float lerpFactor = spinning ? 0.08f : 0.03f;

        smoothRingXAngle = Mth.lerp(lerpFactor, smoothRingXAngle, smoothRingXAngle + targetXRate);
        smoothRingZAngle = Mth.lerp(lerpFactor, smoothRingZAngle, smoothRingZAngle + targetZRate);

        ringX.xRot = smoothRingXAngle;
        ringZ.zRot = smoothRingZAngle;

        // ── Base model (opaque pass) ──────────────────────────────────────
        VertexConsumer baseConsumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_BASE));
        base.render(pose, baseConsumer, effectiveLight, OverlayTexture.NO_OVERLAY);

        // ── Coil emissive pulsing (blue/purple, phase-offset per coil) ────
        float coilIntensity = computeCoilIntensity(state, t);
        if (coilIntensity > 0.01f) {
            renderCoilEmissive(pose, buffer, coilIntensity, t, state);
        }

        // ── Ring emissive overlay (golden runes) ─────────────────────────
        float ringEmissive = computeRingEmissive(state, t);
        if (ringEmissive > 0.01f) {
            renderRingEmissive(pose, buffer, ringEmissive, state, tick);
        }

        // ── Plasma core (procedural billboard sphere) ────────────────────
        boolean showCore = state != CosmicReactorBlockEntity.MachineState.IDLE;
        float targetCoreScale = showCore ? 1.0f : 0.0f;
        smoothCoreScale = Mth.lerp(0.06f, smoothCoreScale, targetCoreScale);

        if (smoothCoreScale > 0.01f) {
            renderPlasmaCore(pose, buffer, t, state, smoothCoreScale);
        }

        // ── Electric arcs (WORKING only, between coils and core) ─────────
        if (state == CosmicReactorBlockEntity.MachineState.WORKING && smoothCoreScale > 0.3f) {
            renderElectricArcs(pose, buffer, t);
        }

        // ── Completed flash (one-shot white overlay) ──────────────────────
        if (state == CosmicReactorBlockEntity.MachineState.COMPLETED && !wasCompleted) {
            completedFlashTicks = 8;
            if (be.getLevel() != null && be.getLevel().isClientSide()) {
                GameFeel.triggerFlash(0xFFFFFFFF, 6);
            }
        }
        wasCompleted = state == CosmicReactorBlockEntity.MachineState.COMPLETED;

        if (completedFlashTicks > 0) {
            completedFlashTicks--;
            float flashAlpha = completedFlashTicks / 8f * 0.4f;
            renderFlashOverlay(pose, buffer, flashAlpha);
        }

        // ── State-dependent particles (client-side, throttled) ────────────
        spawnStateParticles(be, state, tick);

        pose.popPose();
    }

    // ════════════════════════════════════════════════════════════════════════
    // DYNAMIC LIGHT LEVEL
    // ════════════════════════════════════════════════════════════════════════

    private int computeDynamicLight(CosmicReactorBlockEntity.MachineState state, long tick) {
        return switch (state) {
            case IDLE -> 0;
            case STARTING -> 4;
            case WORKING -> 10;
            case COMPLETED -> 15;
            case OVERLOADED -> 8 + ((tick / 4) % 2 == 0 ? 3 : 0);
        };
    }

    // ════════════════════════════════════════════════════════════════════════
    // COIL EMISSIVE INTENSITY (blue/purple pulse, phase-offset per coil)
    // ════════════════════════════════════════════════════════════════════════

    private float computeCoilIntensity(CosmicReactorBlockEntity.MachineState state, float t) {
        if (state == CosmicReactorBlockEntity.MachineState.IDLE) return 0.0f;
        if (state == CosmicReactorBlockEntity.MachineState.STARTING) return 0.3f;
        if (state == CosmicReactorBlockEntity.MachineState.OVERLOADED) {
            return 0.7f + 0.3f * (float) Math.sin(t * 0.5);
        }
        // WORKING / COMPLETED: strong pulse
        float pulse = 0.6f + 0.4f * (float) Math.sin(t * 0.1);
        return pulse * ShardShaders.glow();
    }

    // ════════════════════════════════════════════════════════════════════════
    // COIL EMISSIVE RENDERING (blue/purple with phase offset per coil)
    // ════════════════════════════════════════════════════════════════════════

    private void renderCoilEmissive(PoseStack pose, MultiBufferSource buffer,
                                    float intensity, float t,
                                    CosmicReactorBlockEntity.MachineState state) {
        VertexConsumer emissiveConsumer = buffer.getBuffer(RenderType.eyes(TEX_EMISSIVE));
        int fullBright = LightTexture.FULL_BRIGHT;

        // Phase offsets for each coil (creates traveling wave effect)
        float[] phases = {0f, 1.57f, 3.14f, 4.71f}; // 0, π/2, π, 3π/2
        ModelPart[] coils = {coilNorth, coilEast, coilSouth, coilWest};

        for (int i = 0; i < 4; i++) {
            float coilPulse = intensity * (0.7f + 0.3f * (float) Math.sin(t * 0.12 + phases[i]));

            float r, g, b;
            if (state == CosmicReactorBlockEntity.MachineState.OVERLOADED) {
                float redPulse = 0.7f + 0.3f * (float) Math.sin(t * 0.5);
                r = redPulse; g = 0.1f; b = 0.1f;
            } else {
                // Blue/purple gradient based on phase
                float blend = (float) Math.sin(t * 0.05 + phases[i]) * 0.5f + 0.5f;
                r = Mth.lerp(blend, 0.3f, 0.6f);
                g = Mth.lerp(blend, 0.2f, 0.1f);
                b = Mth.lerp(blend, 0.9f, 0.7f);
            }

            r *= coilPulse; g *= coilPulse; b *= coilPulse;

            TintedVertexConsumer tinted = new TintedVertexConsumer(emissiveConsumer, r, g, b, 1.0f);
            coils[i].render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // RING EMISSIVE (golden runes on containment rings)
    // ════════════════════════════════════════════════════════════════════════

    private float computeRingEmissive(CosmicReactorBlockEntity.MachineState state, float t) {
        if (state == CosmicReactorBlockEntity.MachineState.IDLE) return 0.0f;
        float base = state == CosmicReactorBlockEntity.MachineState.OVERLOADED ? 0.8f : 0.5f;
        float pulse = 0.9f + 0.1f * (float) Math.sin(t * 0.08);
        return base * pulse * ShardShaders.glow();
    }

    private void renderRingEmissive(PoseStack pose, MultiBufferSource buffer,
                                    float intensity, CosmicReactorBlockEntity.MachineState state, long tick) {
        VertexConsumer emissiveConsumer = buffer.getBuffer(RenderType.eyes(TEX_EMISSIVE));
        int fullBright = LightTexture.FULL_BRIGHT;

        float r, g, b;
        if (state == CosmicReactorBlockEntity.MachineState.OVERLOADED) {
            float redPulse = 0.7f + 0.3f * (float) Math.sin(tick * 0.5);
            r = redPulse; g = 0.15f; b = 0.05f;
        } else {
            // Golden rune glow
            r = 0.9f * intensity;
            g = 0.7f * intensity;
            b = 0.2f * intensity;
        }

        TintedVertexConsumer tinted = new TintedVertexConsumer(emissiveConsumer, r, g, b, 1.0f);
        ringX.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
        ringZ.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
    }

    // ════════════════════════════════════════════════════════════════════════
    // PLASMA CORE (procedural billboard sphere, color by state)
    // ════════════════════════════════════════════════════════════════════════

    private void renderPlasmaCore(PoseStack pose, MultiBufferSource buffer, float t,
                                  CosmicReactorBlockEntity.MachineState state, float scaleFactor) {
        pose.pushPose();
        pose.translate(0, -10.0 / 16.0, 0); // offset to core position in model

        float pulse = 1.0f + 0.15f * (float) Math.sin(t * 0.15);
        float scale = scaleFactor * pulse * ShardShaders.radius() * 0.18f;

        // Slow rotation for visual interest
        float rotation = t * 0.03f;
        pose.mulPose(Axis.YP.rotation(rotation));
        pose.mulPose(Axis.XP.rotation(rotation * 0.7f));
        pose.scale(scale, scale, scale);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentCull(TEX_CORE));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();
        float hs = 1.5f;

        // Core color by state
        float cr, cg, cb;
        switch (state) {
            case STARTING -> { cr = 0.3f; cg = 0.4f; cb = 0.9f; } // blue
            case WORKING -> { // purple/blue gradient
                float blend = (float) Math.sin(t * 0.08) * 0.5f + 0.5f;
                cr = Mth.lerp(blend, 0.4f, 0.7f);
                cg = Mth.lerp(blend, 0.2f, 0.1f);
                cb = Mth.lerp(blend, 0.9f, 0.8f);
            }
            case COMPLETED -> { cr = 1.0f; cg = 1.0f; cb = 1.0f; } // white flash
            case OVERLOADED -> { // red pulsing
                float rp = 0.7f + 0.3f * (float) Math.sin(t * 0.5);
                cr = rp; cg = 0.1f; cb = 0.05f;
            }
            default -> { cr = 0.2f; cg = 0.3f; cb = 0.6f; } // dim blue idle
        }

        // Render crossed billboards (3 planes at 60° intervals for volume)
        for (int plane = 0; plane < 3; plane++) {
            float angle = plane * 60f * 0.017453292f;
            float dx = (float) Math.cos(angle) * hs;
            float dz = (float) Math.sin(angle) * hs;

            // Front face
            consumer.addVertex(mat, -dx, -hs, -dz).setColor(cr, cg, cb, 1f).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);
            consumer.addVertex(mat, dx, -hs, dz).setColor(cr, cg, cb, 1f).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);
            consumer.addVertex(mat, dx, hs, dz).setColor(cr, cg, cb, 1f).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);
            consumer.addVertex(mat, -dx, hs, -dz).setColor(cr, cg, cb, 1f).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, 1);

            // Back face
            consumer.addVertex(mat, -dx, hs, -dz).setColor(cr, cg, cb, 1f).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);
            consumer.addVertex(mat, dx, hs, dz).setColor(cr, cg, cb, 1f).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);
            consumer.addVertex(mat, dx, -hs, dz).setColor(cr, cg, cb, 1f).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);
            consumer.addVertex(mat, -dx, -hs, -dz).setColor(cr, cg, cb, 1f).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, -1);
        }

        pose.popPose();
    }

    // ════════════════════════════════════════════════════════════════════════
    // ELECTRIC ARCS (between coils and core, WORKING only)
    // ════════════════════════════════════════════════════════════════════════

    private void renderElectricArcs(PoseStack pose, MultiBufferSource buffer, float t) {
        pose.pushPose();
        pose.translate(0, -10.0 / 16.0, 0);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_ARC));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();

        // Arc endpoints: coil positions relative to core center
        float[][] coilPositions = {
            {0, 0, 8.0f / 16.0f},   // north
            {0, 0, -8.0f / 16.0f},  // south
            {8.0f / 16.0f, 0, 0},   // east
            {-8.0f / 16.0f, 0, 0}   // west
        };

        float arcAlpha = 0.7f * ShardShaders.glow();
        float jitter = (float) Math.sin(t * 0.3) * 0.02f;

        for (float[] coilPos : coilPositions) {
            float cx = coilPos[0];
            float cy = coilPos[1] + jitter;
            float cz = coilPos[2];

            // Simple line quad from coil to core center
            float width = 0.02f * ShardShaders.radius();
            float nx = -cz; // perpendicular for quad width
            float nz = cx;
            float len = (float) Math.sqrt(nx * nx + nz * nz);
            if (len > 0.001f) {
                nx /= len; nz /= len;
            }
            nx *= width; nz *= width;

            // Blue-white arc color with flicker
            float flicker = 0.8f + 0.2f * (float) Math.sin(t * 0.5 + cx * 10);
            float ar = 0.4f * flicker;
            float ag = 0.6f * flicker;
            float ab = 1.0f * flicker;

            consumer.addVertex(mat, cx + nx, cy, cz + nz).setColor(ar, ag, ab, arcAlpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, cx - nx, cy, cz - nz).setColor(ar, ag, ab, arcAlpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, 0, 0, 0).setColor(ar, ag, ab, arcAlpha * 0.5f).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, 0, 0, 0).setColor(ar, ag, ab, arcAlpha * 0.5f).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
        }

        pose.popPose();
    }

    // ════════════════════════════════════════════════════════════════════════
    // COMPLETED FLASH OVERLAY
    // ════════════════════════════════════════════════════════════════════════

    private void renderFlashOverlay(PoseStack pose, MultiBufferSource buffer, float alpha) {
        pose.pushPose();
        pose.translate(0, -10.0 / 16.0, 0);
        pose.scale(1.5f, 1.5f, 1.5f);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_CORE));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();
        float hs = 0.4f;

        for (int face = 0; face < 2; face++) {
            float nz = face == 0 ? 1 : -1;
            consumer.addVertex(mat, -hs, -hs, 0).setColor(1f, 1f, 1f, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, nz);
            consumer.addVertex(mat, hs, -hs, 0).setColor(1f, 1f, 1f, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, nz);
            consumer.addVertex(mat, hs, hs, 0).setColor(1f, 1f, 1f, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, nz);
            consumer.addVertex(mat, -hs, hs, 0).setColor(1f, 1f, 1f, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 0, nz);
        }

        pose.popPose();
    }

    // ════════════════════════════════════════════════════════════════════════
    // STATE-DEPENDENT PARTICLE SPAWNING
    // ════════════════════════════════════════════════════════════════════════

    private void spawnStateParticles(CosmicReactorBlockEntity be,
                                     CosmicReactorBlockEntity.MachineState state, long tick) {
        if (be.getLevel() == null || !be.getLevel().isClientSide()) return;

        Vec3 center = Vec3.atCenterOf(be.getBlockPos()).add(0, 0.5, 0);

        switch (state) {
            case STARTING -> {
                if (tick % 8 == 0) {
                    InfinityParticles.spawnSparkColored(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, GemFamily.SPACE, 3);
                }
            }
            case WORKING -> {
                if (tick % 6 == 0) {
                    InfinityParticles.spawnPlasmaOrbit(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, GemFamily.SPACE, 2);
                }
                if (tick % 12 == 0) {
                    InfinityParticles.spawnStardustSuck(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, GemFamily.SPACE, 1);
                }
            }
            case COMPLETED -> {
                if (tick % 4 == 0) {
                    InfinityParticles.spawnSparkColored(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, GemFamily.SPACE, 4);
                }
            }
            case OVERLOADED -> {
                if (tick % 3 == 0) {
                    InfinityParticles.spawnEmberDrop(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, 3);
                }
                if (tick % 10 == 0) {
                    InfinityParticles.spawnFearWhisper(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, 2);
                }
            }
            default -> {} // IDLE: no particles
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // TINTED VERTEX CONSUMER
    // ════════════════════════════════════════════════════════════════════════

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

    @Override
    public boolean shouldRenderOffScreen(CosmicReactorBlockEntity be) {
        return be.getMachineState() == CosmicReactorBlockEntity.MachineState.WORKING
                || be.getMachineState() == CosmicReactorBlockEntity.MachineState.COMPLETED
                || be.getMachineState() == CosmicReactorBlockEntity.MachineState.OVERLOADED;
    }
}