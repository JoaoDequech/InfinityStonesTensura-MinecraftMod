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
            InfinityStones.id("textures/entity/hollow_warden/hollow_warden.png");
    private static final ResourceLocation EMISSIVE =
            InfinityStones.id("textures/entity/hollow_warden/hollow_warden_glow.png");

    private static final float SCALE = 3.5F;
    // gauntlet item placement on the wrist (model units / 16); tuned in the lab
    // the gauntlet fitted to its bony hand: full length wrist to fingertips, slim across (the dropped item is the normal one)
    private static final float GLOVE_X = 0F, GLOVE_Y = 10F / 16F, GLOVE_Z = 0F, GLOVE_W = 0.36F, GLOVE_L = 0.676F, GLOVE_T = 0.5F;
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
        // the emissive pass is a layer so it gets the body's own pose (flip, yaw, offset); drawn outside it, the
        // glowing parts (stone residue, eyes, core) floated upside down under the boss
        // our gauntlet, the real item, worn on its right hand (empty: the stones tore themselves out)
        addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int packedLight, HollowWardenEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                if (!e.holdsGauntlet()) return;
                ps.pushPose();
                getParentModel().toRightHand(ps);
                // anchored like on a player's arm (GauntletLayer): cuff at the wrist, fingertips at the end of its finger bones
                ps.translate(GLOVE_X, GLOVE_Y, GLOVE_Z);
                // our gauntlet is a left glove (players wear it on the left hand); the Warden wears it on the right, so it is
                // mirrored into a right glove, palm to its thigh and thumb forward like its bony left hand
                ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90F));
                ps.scale(-GLOVE_W, GLOVE_L, GLOVE_T);
                ps.translate(-0.5F, -17.3F / 16F, -8.2F / 16F);
                int light = e.corpseState() == 1 || e.corpseState() == 2 ? Math.min(packedLight, LightTexture.pack(4, 4)) : packedLight;
                // mirroring flips the faces' winding: draw it without back-face culling or it renders inside out
                // and toned down to the body's own darkness (the bare item is bright gold): darker still on the dead body
                float tone = e.corpseState() == 0 ? GLOVE_TONE : (e.corpseState() == 3 || e.corpseState() == 4 ? GLOVE_TONE * 0.85F : GLOVE_TONE_DEAD);
                MultiBufferSource twoSided = rt -> {
                    VertexConsumer vc = bs.getBuffer(rt == net.minecraft.client.renderer.Sheets.translucentItemSheet()
                            ? RenderType.entityTranslucent(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS) : rt);
                    return new Toned(vc, tone);
                };
                com.infinitystones.tensura.client.render.GauntletRenderer.render(ps, twoSided, light, OverlayTexture.NO_OVERLAY, null,
                        net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
                ps.popPose();
            }
        });
        addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource bs, int packedLight, HollowWardenEntity e, float limb, float limbAmt,
                               float pt, float age, float headYaw, float headPitch) {
                getParentModel().renderToBuffer(ps, bs.getBuffer(RenderType.eyes(EMISSIVE)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, glowColor);
            }
        });
    }

    private static final float GLOVE_TONE = 0.62F, GLOVE_TONE_DEAD = 0.42F;

    /** Passes vertices through with their colour scaled (the gauntlet item has no tint of its own). */
    private record Toned(VertexConsumer vc, float k) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { vc.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { vc.setColor((int) (r * k), (int) (g * k), (int) (b * k), a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { vc.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { vc.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { vc.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { vc.setNormal(x, y, z); return this; }
    }

    /** Tint for the emissive layer, worked out in render() just before the body is drawn. */
    private int glowColor = 0xFFFFFFFF;

    @Override
    public ResourceLocation getTextureLocation(HollowWardenEntity entity) {
        // the body on the throne has burnt-out eyes; they kindle again a moment into the rite's wake
        int c = entity.corpseState();
        boolean dead = c == 1 || c == 2 || c == 5 || (c >= 3 && entity.corpseTicks() < 30);
        return dead ? DEAD : ALBEDO;
    }

    private static final ResourceLocation DEAD = InfinityStones.id("textures/entity/hollow_warden/hollow_warden_dead.png");

    // Ambient sound instance (started once on first render)
    private boolean ambientSoundStarted = false;

    /** Its domains, storm and rings fill the arena: keep drawing them while it is behind the camera. */
    @Override
    public boolean shouldRender(HollowWardenEntity e, net.minecraft.client.renderer.culling.Frustum f, double camX, double camY, double camZ) {
        return e.distanceToSqr(camX, camY, camZ) < 96 * 96 || super.shouldRender(e, f, camX, camY, camZ);
    }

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

        float deathProgress = dead ? Mth.clamp((entity.deathTime + partial) / HollowWardenEntity.BLAST_TICKS, 0F, 1F) : 0F;

        pose.pushPose();

        // Death: the body holds, swells for an instant at the detonation and settles back (it stays, for its memory and the throne)
        float scale = SCALE;
        if (dead) {
            float dt = entity.deathTime + partial;
            if (dt >= 168F && dt < 172F) scale = SCALE * (1F + (dt - 168F) / 4F * 0.12F);
            else if (dt >= 172F) scale = SCALE * (1.12F - 0.12F * Math.min(1F, (dt - 172F) / 6F));
            if (dt > 140F && dt < 172F) pose.translate((Math.random() - 0.5) * 0.15, 0, (Math.random() - 0.5) * 0.15);
        }
        if (scale < 0.01F) scale = 0.01F;
        pose.scale(scale, scale, scale);

        // Mirror Legion tell: a false copy skips a frame now and then, and its residue burns colder
        if (entity.isDecoy() && ((entity.tickCount + entity.getId() * 7) % 41) < 2)
            pose.translate((Math.random() - 0.5) * 0.25, 0, (Math.random() - 0.5) * 0.25);

        // === EMISSIVE TINT (drawn by the layer inside super.render) ===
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
            er = 190; eg = 215; eb = 255;   // the glow texture carries its own colours; phase 2 only cools them
        } else {
            er = eg = eb = 255;
        }

        if (entity.isDecoy()) { er = 170; eg = 200; eb = 255; }
        int cs = entity.corpseState();
        if (cs != 0) {                                   // dead: the eyes and the core go out (additive glow, so the colour must go dark)
            float lit = cs == 5 ? 0.25F : (cs >= 3 ? Mth.clamp(entity.corpseTicks() / 60F, 0F, 1F) : 0F);
            er = (int) (er * lit); eg = (int) (eg * lit); eb = (int) (eb * lit);
        }
        glowColor = FastColor.ARGB32.color(a, er, eg, eb);
        super.render(entity, yaw, partial, pose, buffers, light);

        pose.popPose();

        // === WORLD FX: danger zones, shockwaves, beam, pillars, clock, rifts ===
        HollowWardenFx.render(entity, partial, pose, buffers);

        // === VOID EMITTER PARTICLES (client-side, spiral pattern) ===
        if (!dead && entity.corpseState() == 0 && entity.level().isClientSide) {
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

    }

    /**
     * Computes an irregular heartbeat-style pulse instead of simple sinusoidal.
     * Uses a double-bump cardiac waveform that accelerates as HP decreases.
     */
    private float computeHeartbeatPulse(HollowWardenEntity entity, float partial,
                                         boolean dead, float deathProgress,
                                         boolean stunned, boolean transitioning,
                                         boolean enraged, int phase) {
        if (entity.corpseState() != 0) {                 // the seated body: barely an ember, rekindling as it stands
            int c = entity.corpseState();
            return c >= 3 ? 0.05F + 0.6F * Mth.clamp(entity.corpseTicks() / 60F, 0F, 1F) : 0.05F;
        }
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