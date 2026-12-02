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
import com.infinitystones.tensura.registry.ModMisc;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import com.infinitystones.tensura.entity.boss.client.HollowSanctumSoundInstance;

public class HollowWardenRenderer extends MobRenderer<HollowWardenEntity, HollowWardenModel> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            InfinityStones.id("hollow_warden"), "main");

    private static final ResourceLocation ALBEDO =
            InfinityStones.id("textures/entity/hollow_warden/hollow_warden_albedo.png");
    private static final ResourceLocation EMISSIVE =
            InfinityStones.id("textures/entity/hollow_warden/hollow_warden_mer.png");

    private static final float SCALE = 3.5F;
    private static final float SHADOW_SIZE = 2.0F;

    // Palette colors (ARGB packed for emissive tinting)
    private static final int AMBER_R = 0xC4, AMBER_G = 0x95, AMBER_B = 0x6A;   // #c4956a mouth slit
    private static final int RUST_R = 0xB8, RUST_G = 0x4A, RUST_B = 0x3A;     // #b84a3a chest core
    private static final int STEEL_R = 0x6A, STEEL_G = 0x8A, STEEL_B = 0x9A;  // #6a8a9a phase2 cracks

    // Heartbeat timing constants
    private static final float HEARTBEAT_BASE_PERIOD = 28F; // ticks per beat at full HP
    private static final float HEARTBEAT_MIN_PERIOD = 10F;  // ticks per beat at low HP

    public HollowWardenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HollowWardenModel(ctx.bakeLayer(LAYER)), SHADOW_SIZE);
    }

    @Override
    public ResourceLocation getTextureLocation(HollowWardenEntity entity) {
        return ALBEDO;
    }

    // Ambient sound instance (started once on first render)
    private boolean ambientSoundStarted = false;

    @Override
    public void render(HollowWardenEntity entity, float yaw, float partial, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        boolean dead = entity.isDeadOrDying();

        // Start ambient sound on first client-side render
        if (!ambientSoundStarted && !entity.isRemoved()) {
            ambientSoundStarted = true;
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc != null && mc.getSoundManager() != null) {
                mc.getSoundManager().play(new HollowSanctumSoundInstance(entity));
            }
        }

        float deathProgress = dead ? Mth.clamp(entity.deathTime / 100F, 0F, 1F) : 0F;

        pose.pushPose();

        // Death animation: scale shrink + slight rotation collapse
        float scale = SCALE;
        if (dead) {
            // Core shatter phase (0-0.3): hold scale, then collapse inward (0.3-0.8), then vanish (0.8-1.0)
            if (deathProgress < 0.3F) {
                scale = SCALE * (1.0F - deathProgress * 0.1F); // subtle tremor
            } else if (deathProgress < 0.8F) {
                float collapseT = (deathProgress - 0.3F) / 0.5F;
                scale = SCALE * (0.97F - collapseT * 0.9F);
                // Slight inward rotation during collapse
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(collapseT * 15F));
            } else {
                float vanishT = (deathProgress - 0.8F) / 0.2F;
                scale = SCALE * Math.max(0.01F, 0.07F * (1.0F - vanishT));
            }
        }
        if (scale < 0.01F) scale = 0.01F;
        pose.scale(scale, scale, scale);

        // Base albedo pass
        super.render(entity, yaw, partial, pose, buffers, light);

        // === EMISSIVE PASS ===
        float cap = Shaders.glowCap();
        int phase = entity.getPhase();
        boolean transitioning = entity.isTransitioning();
        boolean enraged = !dead && entity.getHealth() < entity.getMaxHealth() * 0.2F;
        boolean stunned = entity.isStunned();

        // Sophisticated heartbeat pulse (irregular cardiac rhythm)
        float pulse = computeHeartbeatPulse(entity, partial, dead, deathProgress, stunned, transitioning, enraged, phase);

        float alpha = Mth.clamp(pulse * cap, 0F, 1F);
        int a = (int) (255 * alpha);

        // Choose emissive tint based on state
        int er, eg, eb;
        if (stunned) {
            er = eg = eb = 255;
        } else if (phase == HollowWardenEntity.PHASE_2 || transitioning) {
            er = STEEL_R; eg = STEEL_G; eb = STEEL_B;
        } else {
            er = AMBER_R; eg = AMBER_G; eb = AMBER_B;
        }

        VertexConsumer emissiveVc = buffers.getBuffer(RenderType.eyes(EMISSIVE));
        this.model.renderToBuffer(pose, emissiveVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(a, er, eg, eb));

        // === RIM LIGHTING PASS (subtle amber outline in combat) ===
        if (!dead && !stunned) {
            float rimIntensity = 0.15F;
            if (entity.getTarget() != null) {
                rimIntensity = 0.35F; // brighter when aggroed
            }
            if (phase == HollowWardenEntity.PHASE_2) {
                rimIntensity *= 1.3F;
            }
            int rimAlpha = (int) (255 * rimIntensity * cap);
            if (rimAlpha > 5) {
                // Use additive-ish blend via eyes render type with dim amber
                VertexConsumer rimVc = buffers.getBuffer(RenderType.eyes(EMISSIVE));
                this.model.renderToBuffer(pose, rimVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        FastColor.ARGB32.color(rimAlpha, AMBER_R, AMBER_G, AMBER_B));
            }
        }

        pose.popPose();

        // === VOID EMITTER PARTICLES (client-side, spiral pattern) ===
        if (!dead && entity.level().isClientSide) {
            spawnVoidParticles(entity, partial, phase, transitioning);
        }

        // === DEATH VOID RUSH (upward burst in final moments) ===
        if (dead && deathProgress > 0.3F && deathProgress < 0.9F && entity.level().isClientSide) {
            spawnDeathVoidRush(entity, deathProgress);
        }

        // === TELEPORT VISUAL (Echo Step / Collapse Step) ===
        int attackState = entity.getAttackState();
        if (!dead && (attackState == HollowWardenEntity.ATK_ECHO_STEP
                || attackState == HollowWardenEntity.ATK_COLLAPSE_STEP)) {
            spawnTeleportParticles(entity, partial);
        }

        // === FACE SLIT DYNAMICS ===
        updateFaceSlit(entity, partial);
    }

    /**
     * Computes an irregular heartbeat-style pulse instead of simple sinusoidal.
     * Uses a double-bump cardiac waveform that accelerates as HP decreases.
     */
    private float computeHeartbeatPulse(HollowWardenEntity entity, float partial,
                                         boolean dead, float deathProgress,
                                         boolean stunned, boolean transitioning,
                                         boolean enraged, int phase) {
        if (dead) {
            // Core fades out during death, with a final flicker
            if (deathProgress < 0.3F) {
                // Erratic final beats
                float t = (entity.tickCount + partial) * 0.3F;
                return (1.0F - deathProgress * 2F) * (0.3F + Mth.sin(t) * 0.3F + Mth.sin(t * 2.7F) * 0.2F);
            }
            return Math.max(0, (1.0F - deathProgress) * 0.15F);
        }

        if (stunned) {
            float flash = ((entity.tickCount + partial) % 6F) < 2F ? 1.0F : 0.3F;
            return flash;
        }

        // Cardiac waveform: period shortens as HP drops
        float hpRatio = entity.getHealth() / entity.getMaxHealth();
        float period = Mth.lerp(1.0F - hpRatio, HEARTBEAT_BASE_PERIOD, HEARTBEAT_MIN_PERIOD);

        float t = ((entity.tickCount + partial) % period) / period; // 0..1 within beat cycle

        // Double-bump cardiac shape: systole (sharp peak at ~0.15) + diastole (smaller bump at ~0.45)
        float sysPeak = (float) Math.exp(-Math.pow((t - 0.15F) * 12F, 2)); // sharp systolic peak
        float diaPeak = (float) (Math.exp(-Math.pow((t - 0.45F) * 8F, 2)) * 0.4); // smaller diastolic bump
        float baseline = 0.25F; // resting glow level

        float cardiac = baseline + sysPeak * 0.6F + diaPeak;

        // Phase/state modifiers
        if (transitioning) {
            // Pulsing surge during transition
            cardiac += Mth.sin((entity.tickCount + partial) * 0.4F) * 0.3F;
        } else if (enraged) {
            // Enrage: amplified and faster
            cardiac *= 1.4F;
        } else if (phase == HollowWardenEntity.PHASE_2) {
            cardiac *= 1.2F;
        }

        return Mth.clamp(cardiac, 0F, 1F);
    }

    /**
     * Updates face slit bone scale based on entity state.
     * idle=closed, aggro=30% open, attack=fully open and glowing.
     */
    private void updateFaceSlit(HollowWardenEntity entity, float partial) {
        HollowWardenModel model = this.getModel();
        float targetOpen;
        int attackState = entity.getAttackState();

        if (entity.isDeadOrDying()) {
            targetOpen = 0F; // closes in death
        } else if (attackState != 0) {
            targetOpen = 1.0F; // fully open during attacks
        } else if (entity.getTarget() != null) {
            targetOpen = 0.3F; // partially open when aggroed
        } else {
            targetOpen = 0.0F; // closed when idle
        }

        // Smooth interpolation using tick-based lerp
        float time = entity.tickCount + partial;
        float smoothOpen = targetOpen * (0.5F + Mth.sin(time * 0.1F) * 0.05F); // subtle breathing

        // Apply to face slit bones via Y scale
        // The faceSlitL and faceSlitR bones control the slit opening
        try {
            var slitL = model.getClass().getDeclaredField("faceSlitL");
            slitL.setAccessible(true);
            var slitR = model.getClass().getDeclaredField("faceSlitR");
            slitR.setAccessible(true);
            net.minecraft.client.model.geom.ModelPart partL = (net.minecraft.client.model.geom.ModelPart) slitL.get(model);
            net.minecraft.client.model.geom.ModelPart partR = (net.minecraft.client.model.geom.ModelPart) slitR.get(model);
            if (partL != null) {
                partL.yScale = 1.0F + smoothOpen * 0.5F;
                partL.xScale = 1.0F + smoothOpen * 0.3F;
            }
            if (partR != null) {
                partR.yScale = 1.0F + smoothOpen * 0.5F;
                partR.xScale = 1.0F + smoothOpen * 0.3F;
            }
        } catch (Exception ignored) {
            // Reflection fallback — face slit stays static if fields inaccessible
        }
    }

    /**
     * Spawns void wisp particles in a descending spiral pattern with lateral sway.
     */
    private void spawnVoidParticles(HollowWardenEntity entity, float partial, int phase, boolean transitioning) {
        float rate;
        if (transitioning) {
            rate = 0.6F;
        } else if (phase == HollowWardenEntity.PHASE_2) {
            rate = 0.15F;
        } else {
            rate = 0.025F;
        }

        Vec3 pos = entity.position();
        float time = entity.tickCount + partial;

        // Three emitter positions (shoulders + spine base)
        double[][] emitterOffsets = {
                {8.0 * SCALE, 28.0 * SCALE / 3.5F, 0},
                {-8.0 * SCALE, 28.0 * SCALE / 3.5F, 0},
                {0, 40.0 * SCALE / 3.5F, 3.0 * SCALE / 3.5F}
        };

        for (int ei = 0; ei < emitterOffsets.length; ei++) {
            if (entity.getRandom().nextFloat() > rate) continue;

            double[] offset = emitterOffsets[ei];

            // Spiral pattern: angle advances with time, radius varies per emitter
            float spiralSpeed = 0.08F + ei * 0.03F;
            float spiralAngle = time * spiralSpeed + ei * 2.094F; // 120° offset between emitters
            float spiralRadius = 0.3F + Mth.sin(time * 0.05F + ei) * 0.15F;

            double px = pos.x + offset[0] + Math.cos(spiralAngle) * spiralRadius;
            double py = pos.y + offset[1] + (entity.getRandom().nextDouble() - 0.5) * 0.2;
            double pz = pos.z + offset[2] + Math.sin(spiralAngle) * spiralRadius;

            // Descending drift with lateral sway
            double vx = Math.cos(spiralAngle + 1.57F) * 0.015; // perpendicular sway
            double vy = -0.025 - entity.getRandom().nextDouble() * 0.015; // downward
            double vz = Math.sin(spiralAngle + 1.57F) * 0.015;

            entity.level().addParticle(ModMisc.VOID_WISP.get(), px, py, pz, vx, vy, vz);

            // Ground pool: extra particles near feet when close to ground
            if (entity.onGround() && entity.getRandom().nextFloat() < rate * 0.5F) {
                double groundY = pos.y + 0.1;
                double poolX = pos.x + (entity.getRandom().nextDouble() - 0.5) * 2.0;
                double poolZ = pos.z + (entity.getRandom().nextDouble() - 0.5) * 2.0;
                entity.level().addParticle(ModMisc.VOID_WISP.get(), poolX, groundY, poolZ, 0, -0.005, 0);
            }
        }
    }

    /**
     * Upward void rush during death collapse phase.
     */
    private void spawnDeathVoidRush(HollowWardenEntity entity, float deathProgress) {
        Vec3 pos = entity.position();
        float intensity = (deathProgress - 0.3F) / 0.6F; // 0..1 over the rush phase
        int count = (int) (intensity * 4);

        for (int i = 0; i < count; i++) {
            double px = pos.x + (entity.getRandom().nextDouble() - 0.5) * 1.5;
            double py = pos.y + entity.getBbHeight() * 0.3 + entity.getRandom().nextDouble() * entity.getBbHeight() * 0.5;
            double pz = pos.z + (entity.getRandom().nextDouble() - 0.5) * 1.5;
            // Rush upward with convergence toward center
            double vx = (pos.x - px) * 0.02;
            double vy = 0.08 + entity.getRandom().nextDouble() * 0.06;
            double vz = (pos.z - pz) * 0.02;
            entity.level().addParticle(ModMisc.VOID_WISP.get(), px, py, pz, vx, vy, vz);
        }
    }

    private void spawnTeleportParticles(HollowWardenEntity entity, float partial) {
        Vec3 pos = entity.position();
        for (int i = 0; i < 3; i++) {
            double px = pos.x + (entity.getRandom().nextDouble() - 0.5) * 3.0;
            double py = pos.y + entity.getRandom().nextDouble() * entity.getBbHeight();
            double pz = pos.z + (entity.getRandom().nextDouble() - 0.5) * 3.0;
            entity.level().addParticle(ModMisc.VOID_WISP.get(), px, py, pz, 0, 0.05, 0);
        }
    }

    @Override
    protected boolean shouldShowName(HollowWardenEntity entity) {
        return false;
    }
}