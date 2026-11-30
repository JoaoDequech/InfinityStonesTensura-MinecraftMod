package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.StellarCrucibleBlockEntity;
import com.infinitystones.tensura.fx.GameFeel;
import com.infinitystones.tensura.fx.GemFamily;
import com.infinitystones.tensura.fx.InfinityParticles;
import com.infinitystones.tensura.registry.ModItems;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * CelesTech-quality BlockEntityRenderer for the Stellar Crucible.
 *
 * <p>Five distinct visual states (IDLE, STARTING, WORKING, COMPLETED, OVERLOADED) with
 * RPM-driven ring rotation, gem-colored emissive overlays via {@code eyes} render type,
 * a pulsing mini-star billboard, a vertical fusion beam, dynamic light levels, and
 * Iris/Oculus shader compatibility through {@link ShardShaders}.</p>
 *
 * <p>Ring hierarchy from {@link StellarCrucibleModel}: base (static) → ring_outer (0.5× RPM CW)
 * → ring_middle (0.75× RPM CCW) → ring_inner (1.0× RPM CW) → gem (child of inner).</p>
 */
public final class StellarCrucibleRenderer implements BlockEntityRenderer<StellarCrucibleBlockEntity> {

    private static final ResourceLocation TEX_BASE = InfinityStones.id("block/stellar_crucible/base");
    private static final ResourceLocation TEX_EMISSIVE = InfinityStones.id("block/stellar_crucible/emissive_mask");
    private static final ResourceLocation TEX_STAR_CORE = InfinityStones.id("block/stellar_crucible/star_core");
    private static final ResourceLocation TEX_BEAM = InfinityStones.id("block/stellar_crucible/beam");

    // Rotation smoothing: tracks per-BE angles to avoid jumps on state transitions.
    // Stored as instance fields since each BE gets its own renderer instance via the provider.
    private float smoothOuterAngle;
    private float smoothMiddleAngle;
    private float smoothInnerAngle;
    private float smoothStarScale;
    private int completedFlashTicks;
    private boolean wasCompleted;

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
        StellarCrucibleBlockEntity.MachineState state = be.getMachineState();
        float rpm = Math.abs(be.getSpeed());
        long tick = be.getLevel() != null ? be.getLevel().getGameTime() : 0;
        float t = tick + partialTick;
        GemFamily family = resolveGemFamily(be);

        // Dynamic light level based on state
        int dynamicLight = computeDynamicLight(state, tick);
        int effectiveLight = LightTexture.pack(
                Math.max(LightTexture.block(packedLight), dynamicLight),
                LightTexture.sky(packedLight));

        pose.pushPose();
        pose.translate(0.5, 1.5, 0.5);
        pose.mulPose(Axis.ZP.rotationDegrees(180F));

        // ── Overloaded shake ──────────────────────────────────────────────
        if (state == StellarCrucibleBlockEntity.MachineState.OVERLOADED) {
            float shake = 0.06f;
            float sx = ((be.getBlockPos().getX() * 17L + tick) % 100) / 100f * shake * 2 - shake;
            float sy = ((be.getBlockPos().getY() * 31L + tick) % 100) / 100f * shake * 2 - shake;
            float sz = ((be.getBlockPos().getZ() * 13L + tick) % 100) / 100f * shake * 2 - shake;
            pose.translate(sx, sy, sz);
            // Trigger camera shake via GameFeel every 10 ticks while overloaded
            if (tick % 10 == 0 && be.getLevel() != null && be.getLevel().isClientSide()) {
                Vec3 pos = Vec3.atCenterOf(be.getBlockPos());
                GameFeel.triggerShake(0.04f, 8);
            }
        }

        // ── Ring rotation with smooth acceleration/deceleration ───────────
        float speedMultiplier = state == StellarCrucibleBlockEntity.MachineState.OVERLOADED ? 3.0f : 1.0f;
        float targetOuterRate = rpm * 0.5f * speedMultiplier * 0.017453292f;
        float targetMiddleRate = -rpm * 0.75f * speedMultiplier * 0.017453292f;
        float targetInnerRate = rpm * 1.0f * speedMultiplier * 0.017453292f;

        // Lerp factor: fast ramp-up when starting, slower coast-down when stopping
        boolean spinning = state != StellarCrucibleBlockEntity.MachineState.IDLE;
        float lerpFactor = spinning ? 0.08f : 0.03f;

        smoothOuterAngle = Mth.lerp(lerpFactor, smoothOuterAngle, smoothOuterAngle + targetOuterRate);
        smoothMiddleAngle = Mth.lerp(lerpFactor, smoothMiddleAngle, smoothMiddleAngle + targetMiddleRate);
        smoothInnerAngle = Mth.lerp(lerpFactor, smoothInnerAngle, smoothInnerAngle + targetInnerRate);

        ringOuter.yRot = smoothOuterAngle;
        ringMiddle.yRot = smoothMiddleAngle;
        ringInner.yRot = smoothInnerAngle;

        // ── Base model (opaque pass) ──────────────────────────────────────
        VertexConsumer baseConsumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_BASE));
        base.render(pose, baseConsumer, effectiveLight, OverlayTexture.NO_OVERLAY);

        // ── Emissive overlay on rings (eyes render type, Iris-safe) ───────
        float emissiveIntensity = computeEmissiveIntensity(rpm, state, t);
        if (emissiveIntensity > 0.01f) {
            renderEmissiveOverlay(pose, buffer, emissiveIntensity, family, state, tick);
        }

        // ── Mini star (WORKING / COMPLETED only) ──────────────────────────
        boolean showStar = state == StellarCrucibleBlockEntity.MachineState.WORKING
                || state == StellarCrucibleBlockEntity.MachineState.COMPLETED;

        // Smooth star scale: grow during WORKING, shrink otherwise
        float targetStarScale = showStar ? 1.0f : 0.0f;
        smoothStarScale = Mth.lerp(0.06f, smoothStarScale, targetStarScale);

        if (smoothStarScale > 0.01f) {
            renderMiniStar(pose, buffer, t, family, smoothStarScale);
        }

        // ── Beam (WORKING only) ───────────────────────────────────────────
        if (state == StellarCrucibleBlockEntity.MachineState.WORKING && smoothStarScale > 0.3f) {
            renderBeam(pose, buffer, t, family);
        }

        // ── Completed flash (one-shot white overlay) ──────────────────────
        if (state == StellarCrucibleBlockEntity.MachineState.COMPLETED && !wasCompleted) {
            completedFlashTicks = 8;
            if (be.getLevel() != null && be.getLevel().isClientSide()) {
                GameFeel.triggerFlash(0xFFFFFFFF, 6);
            }
        }
        wasCompleted = state == StellarCrucibleBlockEntity.MachineState.COMPLETED;

        if (completedFlashTicks > 0) {
            completedFlashTicks--;
            float flashAlpha = completedFlashTicks / 8f * 0.4f;
            renderFlashOverlay(pose, buffer, flashAlpha);
        }

        // ── State-dependent particles (client-side, throttled) ────────────
        spawnStateParticles(be, state, family, tick);

        pose.popPose();
    }

    // ════════════════════════════════════════════════════════════════════════
    // GEM FAMILY RESOLUTION
    // ════════════════════════════════════════════════════════════════════════

    private GemFamily resolveGemFamily(StellarCrucibleBlockEntity be) {
        Item gemItem = be.getInventory().getStackInSlot(StellarCrucibleBlockEntity.SLOT_GEM).getItem();
        if (gemItem == ModItems.POWER_STONE.get()) return GemFamily.POWER;
        if (gemItem == ModItems.TIME_STONE.get()) return GemFamily.TIME;
        if (gemItem == ModItems.SPACE_STONE.get()) return GemFamily.SPACE;
        if (gemItem == ModItems.REALITY_STONE.get()) return GemFamily.REALITY;
        if (gemItem == ModItems.SOUL_STONE.get()) return GemFamily.SOUL;
        if (gemItem == ModItems.MIND_STONE.get()) return GemFamily.MIND;
        return null; // no gem inserted
    }

    // ════════════════════════════════════════════════════════════════════════
    // DYNAMIC LIGHT LEVEL
    // ════════════════════════════════════════════════════════════════════════

    private int computeDynamicLight(StellarCrucibleBlockEntity.MachineState state, long tick) {
        return switch (state) {
            case IDLE -> 0;
            case STARTING -> 4;
            case WORKING -> 10;
            case COMPLETED -> 15;
            case OVERLOADED -> 8 + ((tick / 4) % 2 == 0 ? 3 : 0); // flicker
        };
    }

    // ════════════════════════════════════════════════════════════════════════
    // EMISSIVE INTENSITY
    // ════════════════════════════════════════════════════════════════════════

    private float computeEmissiveIntensity(float rpm, StellarCrucibleBlockEntity.MachineState state, float t) {
        if (state == StellarCrucibleBlockEntity.MachineState.IDLE) return 0.0f;

        float base;
        if (state == StellarCrucibleBlockEntity.MachineState.STARTING) {
            base = 0.25f;
        } else if (state == StellarCrucibleBlockEntity.MachineState.OVERLOADED) {
            // Fast pulsing red when overloaded
            base = 0.7f + 0.3f * (float) Math.sin(t * 0.5);
        } else {
            // WORKING / COMPLETED: scale with RPM
            float minRpm = StellarCrucibleBlockEntity.MIN_RPM;
            float maxRpm = StellarCrucibleBlockEntity.MAX_RPM;
            float clamped = Mth.clamp(rpm, minRpm, maxRpm);
            base = 0.3f + 0.7f * (clamped - minRpm) / (maxRpm - minRpm);
        }

        // Gentle sin-wave pulse for organic feel
        float pulse = 0.9f + 0.1f * (float) Math.sin(t * 0.08);
        float intensity = base * pulse;

        // Cap additive brightness when shaders are active
        return intensity * ShardShaders.glow();
    }

    // ════════════════════════════════════════════════════════════════════════
    // EMISSIVE OVERLAY (eyes render type for Iris compatibility)
    // ════════════════════════════════════════════════════════════════════════

    private void renderEmissiveOverlay(PoseStack pose, MultiBufferSource buffer,
                                       float intensity, GemFamily family,
                                       StellarCrucibleBlockEntity.MachineState state, long tick) {
        float r, g, b;

        if (state == StellarCrucibleBlockEntity.MachineState.OVERLOADED) {
            // Red pulsing override
            float redPulse = 0.7f + 0.3f * (float) Math.sin(tick * 0.5);
            r = redPulse;
            g = 0.1f;
            b = 0.1f;
        } else if (family != null) {
            int color = family.primaryColor();
            r = family.red(color);
            g = family.green(color);
            b = family.blue(color);
        } else {
            r = 0.8f;
            g = 0.8f;
            b = 0.8f;
        }

        r *= intensity;
        g *= intensity;
        b *= intensity;

        // Use eyes render type for emissive — Iris understands this as fullbright glow
        VertexConsumer emissiveConsumer = buffer.getBuffer(RenderType.eyes(TEX_EMISSIVE));
        VertexConsumer tinted = new TintedVertexConsumer(emissiveConsumer, r, g, b, 1.0f);
        int fullBright = LightTexture.FULL_BRIGHT;

        ringOuter.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
        ringMiddle.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
        ringInner.render(pose, tinted, fullBright, OverlayTexture.NO_OVERLAY);
    }

    // ════════════════════════════════════════════════════════════════════════
    // MINI STAR BILLBOARD
    // ════════════════════════════════════════════════════════════════════════

    private void renderMiniStar(PoseStack pose, MultiBufferSource buffer, float t,
                                GemFamily family, float scaleFactor) {
        pose.pushPose();
        pose.translate(0, -0.75, 0);

        // Pulse ±10% around the smoothed scale
        float pulse = 1.0f + 0.1f * (float) Math.sin(t * 0.12);
        float scale = scaleFactor * pulse * ShardShaders.radius();

        float rotation = t * 0.02f;
        pose.mulPose(Axis.YP.rotation(rotation));
        pose.scale(scale, scale, scale);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentCull(TEX_STAR_CORE));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();
        float hs = 0.25f;

        float cr, cg, cb;
        if (family != null) {
            int color = family.lerpColor((float) Math.sin(t * 0.05) * 0.5f + 0.5f);
            cr = family.red(color);
            cg = family.green(color);
            cb = family.blue(color);
        } else {
            cr = cg = cb = 0.9f;
        }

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

    // ════════════════════════════════════════════════════════════════════════
    // VERTICAL FUSION BEAM
    // ════════════════════════════════════════════════════════════════════════

    private void renderBeam(PoseStack pose, MultiBufferSource buffer, float t, GemFamily family) {
        pose.pushPose();
        float beamBaseY = -0.5f;
        float beamTopY = -1.75f;
        float beamWidth = 0.08f * ShardShaders.radius();
        float uvOffset = (t * 0.05f) % 1.0f;

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_BEAM));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();

        float cr, cg, cb;
        if (family != null) {
            int color = family.primaryColor();
            cr = family.red(color);
            cg = family.green(color);
            cb = family.blue(color);
        } else {
            cr = cg = cb = 0.8f;
        }

        // Alpha capped when shaders active to prevent bloom explosion
        float alphaBase = 1.0f * ShardShaders.glow();
        float alphaTop = 0.3f * ShardShaders.glow();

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

            consumer.addVertex(mat, dx, beamBaseY, dz).setColor(cr, cg, cb, alphaBase).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, dxNext, beamBaseY, dzNext).setColor(cr, cg, cb, alphaBase).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, dxNext, beamTopY, dzNext).setColor(cr, cg, cb, alphaTop).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
            consumer.addVertex(mat, dx, beamTopY, dz).setColor(cr, cg, cb, alphaTop).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0, 1, 0);
        }

        pose.popPose();
    }

    // ════════════════════════════════════════════════════════════════════════
    // COMPLETED FLASH OVERLAY (local white quad, not full-screen)
    // ════════════════════════════════════════════════════════════════════════

    private void renderFlashOverlay(PoseStack pose, MultiBufferSource buffer, float alpha) {
        pose.pushPose();
        pose.translate(0, -0.75, 0);
        pose.scale(1.5f, 1.5f, 1.5f);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEX_STAR_CORE));
        int fullBright = LightTexture.FULL_BRIGHT;
        Matrix4f mat = pose.last().pose();
        float hs = 0.4f;

        // White flash quad (both faces)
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
    // STATE-DEPENDENT PARTICLE SPAWNING (throttled, client-side only)
    // ════════════════════════════════════════════════════════════════════════

    private void spawnStateParticles(StellarCrucibleBlockEntity be,
                                     StellarCrucibleBlockEntity.MachineState state,
                                     GemFamily family, long tick) {
        if (be.getLevel() == null || !be.getLevel().isClientSide()) return;
        if (family == null) return;

        // Throttle: spawn every N ticks depending on state
        Vec3 center = Vec3.atCenterOf(be.getBlockPos()).add(0, 0.5, 0);

        switch (state) {
            case STARTING -> {
                if (tick % 8 == 0) {
                    InfinityParticles.spawnSparkColored(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, family, 3);
                }
            }
            case WORKING -> {
                if (tick % 6 == 0) {
                    InfinityParticles.spawnPlasmaOrbit(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, family, 2);
                }
                if (tick % 12 == 0) {
                    InfinityParticles.spawnStardustSuck(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, family, 1);
                }
            }
            case COMPLETED -> {
                if (tick % 4 == 0) {
                    InfinityParticles.spawnSparkColored(
                            (net.minecraft.client.multiplayer.ClientLevel) be.getLevel(),
                            center, family, 4);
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
    // TINTED VERTEX CONSUMER (uniform color override for emissive overlay)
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
    public boolean shouldRenderOffScreen(StellarCrucibleBlockEntity be) {
        return be.getMachineState() == StellarCrucibleBlockEntity.MachineState.WORKING
                || be.getMachineState() == StellarCrucibleBlockEntity.MachineState.COMPLETED
                || be.getMachineState() == StellarCrucibleBlockEntity.MachineState.OVERLOADED;
    }
}