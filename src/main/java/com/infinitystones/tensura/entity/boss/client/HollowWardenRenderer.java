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

        // Death scale shrink: 3.5 → 0.0 over ~100 ticks
        float scale = dead ? SCALE * (1.0F - deathProgress) : SCALE;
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

        // Pulsing emissive intensity
        float pulse;
        if (dead) {
            // Chest core fades out during death
            pulse = (1.0F - deathProgress) * 0.5F;
        } else if (stunned) {
            // Stun flash: full white burst every few frames
            float flash = ((entity.tickCount + partial) % 6F) < 2F ? 1.0F : 0.3F;
            pulse = flash;
        } else if (transitioning) {
            pulse = 0.6F + Mth.sin((entity.tickCount + partial) * 0.4F) * 0.4F;
        } else if (enraged) {
            // Enrage: 2× faster pulsing
            pulse = 0.7F + Mth.sin((entity.tickCount + partial) * 0.2F) * 0.3F;
        } else if (phase == HollowWardenEntity.PHASE_2) {
            pulse = 0.8F + Mth.sin((entity.tickCount + partial) * 0.1F) * 0.2F;
        } else {
            pulse = 0.5F + Mth.sin((entity.tickCount + partial) * 0.06F) * 0.15F;
        }

        float alpha = Mth.clamp(pulse * cap, 0F, 1F);
        int a = (int) (255 * alpha);

        // Choose emissive tint based on state
        int er, eg, eb;
        if (stunned) {
            // White flash on stun
            er = eg = eb = 255;
        } else if (phase == HollowWardenEntity.PHASE_2 || transitioning) {
            // Steel-blue tint in phase 2 / transition
            er = STEEL_R; eg = STEEL_G; eb = STEEL_B;
        } else {
            // Warm amber in phase 1
            er = AMBER_R; eg = AMBER_G; eb = AMBER_B;
        }

        VertexConsumer emissiveVc = buffers.getBuffer(RenderType.eyes(EMISSIVE));
        this.model.renderToBuffer(pose, emissiveVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(a, er, eg, eb));

        pose.popPose();

        // === VOID EMITTER PARTICLES (client-side) ===
        if (!dead && entity.level().isClientSide) {
            spawnVoidParticles(entity, partial, phase, transitioning);
        }

        // === TELEPORT VISUAL (Echo Step / Collapse Step) ===
        int attackState = entity.getAttackState();
        if (!dead && (attackState == HollowWardenEntity.ATK_ECHO_STEP
                || attackState == HollowWardenEntity.ATK_COLLAPSE_STEP)) {
            spawnTeleportParticles(entity, partial);
        }
    }

    private void spawnVoidParticles(HollowWardenEntity entity, float partial, int phase, boolean transitioning) {
        // Particle rate: Phase 2 = 2-3/tick, Phase 1 = ~0.5/tick, transition = burst
        float rate;
        if (transitioning) {
            rate = 0.6F; // ~12 particles per tick across all emitters during burst
        } else if (phase == HollowWardenEntity.PHASE_2) {
            rate = 0.15F; // ~2-3 per tick per emitter
        } else {
            rate = 0.025F; // ~0.5 per tick per emitter
        }

        Vec3 pos = entity.position();
        double yBase = pos.y + entity.getBbHeight() * 0.5;

        // Three emitter positions relative to entity (approximate from model bone offsets)
        // Shoulder L: offset (8, -20+48=28, 0) scaled by SCALE
        // Shoulder R: offset (-8, 28, 0)
        // Spine base: offset (0, -8+48=40, 3)
        double[][] emitterOffsets = {
                {8.0 * SCALE, 28.0 * SCALE / 3.5F, 0},
                {-8.0 * SCALE, 28.0 * SCALE / 3.5F, 0},
                {0, 40.0 * SCALE / 3.5F, 3.0 * SCALE / 3.5F}
        };

        for (double[] offset : emitterOffsets) {
            if (entity.getRandom().nextFloat() > rate) continue;

            double px = pos.x + offset[0] + (entity.getRandom().nextDouble() - 0.5) * 0.5;
            double py = pos.y + offset[1] + (entity.getRandom().nextDouble() - 0.5) * 0.3;
            double pz = pos.z + offset[2] + (entity.getRandom().nextDouble() - 0.5) * 0.5;

            // Soul fire flame with slight downward drift
            double vx = (entity.getRandom().nextDouble() - 0.5) * 0.02;
            double vy = -0.02 - entity.getRandom().nextDouble() * 0.02;
            double vz = (entity.getRandom().nextDouble() - 0.5) * 0.02;

            entity.level().addParticle(ModMisc.VOID_WISP.get(), px, py, pz, vx, vy, vz);
        }
    }

    private void spawnTeleportParticles(HollowWardenEntity entity, float partial) {
        Vec3 pos = entity.position();
        // Burst of soul particles around entity position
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