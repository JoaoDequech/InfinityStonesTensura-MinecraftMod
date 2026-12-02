package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.entity.boss.HollowWardenEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

public class HollowWardenModel extends EntityModel<HollowWardenEntity> {

    private final ModelPart root;
    private final ModelPart torsoLower;
    private final ModelPart torsoUpper;
    private final ModelPart skullMain;
    private final ModelPart gauntletBase;
    private final ModelPart upperArmL;
    private final ModelPart lowerArmL;
    private final ModelPart handLPalm;
    private final ModelPart upperArmR;
    private final ModelPart lowerArmR;
    private final ModelPart handRPalm;
    private final ModelPart lowerArmL2;
    private final ModelPart handL2Palm;
    private final ModelPart lowerArmR2;
    private final ModelPart handR2Palm;
    private final ModelPart upperLegL;
    private final ModelPart lowerLegL;
    private final ModelPart footL;
    private final ModelPart upperLegR;
    private final ModelPart lowerLegR;
    private final ModelPart footR;

    public HollowWardenModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.torsoLower = root.getChild("torso_lower");
        this.torsoUpper = root.getChild("torso_upper");
        this.skullMain = root.getChild("skull_main");
        this.gauntletBase = torsoUpper.getChild("gauntlet_base");
        this.upperArmL = torsoUpper.getChild("upper_arm_L");
        this.lowerArmL = upperArmL.getChild("lower_arm_L");
        this.handLPalm = lowerArmL.getChild("hand_L_palm");
        this.upperArmR = torsoUpper.getChild("upper_arm_R");
        this.lowerArmR = upperArmR.getChild("lower_arm_R");
        this.handRPalm = lowerArmR.getChild("hand_R_palm");
        this.lowerArmL2 = torsoUpper.getChild("lower_arm_L2");
        this.handL2Palm = lowerArmL2.getChild("hand_L2_palm");
        this.lowerArmR2 = torsoUpper.getChild("lower_arm_R2");
        this.handR2Palm = lowerArmR2.getChild("hand_R2_palm");
        this.upperLegL = torsoLower.getChild("upper_leg_L");
        this.lowerLegL = upperLegL.getChild("lower_leg_L");
        this.footL = lowerLegL.getChild("foot_L");
        this.upperLegR = torsoLower.getChild("upper_leg_R");
        this.lowerLegR = upperLegR.getChild("lower_leg_R");
        this.footR = lowerLegR.getChild("foot_R");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition torso_lower = root.addOrReplaceChild("torso_lower", CubeListBuilder.create().texOffs(64, 38).addBox(-4.0F, -16.0F, -3.0F, 8F, 16F, 6F).texOffs(64, 97).addBox(-3F, -18F, -2F, 6F, 3F, 4F), PartPose.offsetAndRotation(0.0F, 48.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition upper_leg_L = torso_lower.addOrReplaceChild("upper_leg_L", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, 0.0F, -3.0F, 6F, 32F, 6F).texOffs(24, 107).addBox(-1.5F, 30F, -1.5F, 3F, 2F, 3F), PartPose.offsetAndRotation(4.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition lower_leg_L = upper_leg_L.addOrReplaceChild("lower_leg_L", CubeListBuilder.create().texOffs(0, 64).addBox(-2.5F, 0.0F, -2.5F, 5F, 16F, 5F), PartPose.offsetAndRotation(0.0F, 32.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition foot_L = lower_leg_L.addOrReplaceChild("foot_L", CubeListBuilder.create().texOffs(0, 85).addBox(-3.0F, 0.0F, -4.0F, 6F, 4F, 8F).texOffs(80, 85).addBox(-2F, -4F, -3F, 4F, 4F, 6F).texOffs(98, 97).addBox(-1F, -7F, -2F, 2F, 3F, 4F), PartPose.offsetAndRotation(0.0F, 16.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition upper_leg_R = torso_lower.addOrReplaceChild("upper_leg_R", CubeListBuilder.create().texOffs(24, 0).addBox(-3.0F, 0.0F, -3.0F, 6F, 32F, 6F).texOffs(36, 107).addBox(-1.5F, 30F, -1.5F, 3F, 2F, 3F), PartPose.offsetAndRotation(-4.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition lower_leg_R = upper_leg_R.addOrReplaceChild("lower_leg_R", CubeListBuilder.create().texOffs(20, 64).addBox(-2.5F, 0.0F, -2.5F, 5F, 16F, 5F), PartPose.offsetAndRotation(0.0F, 32.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition foot_R = lower_leg_R.addOrReplaceChild("foot_R", CubeListBuilder.create().texOffs(28, 85).addBox(-3.0F, 0.0F, -4.0F, 6F, 4F, 8F).texOffs(100, 85).addBox(-2F, -4F, -3F, 4F, 4F, 6F).texOffs(110, 97).addBox(-1F, -7F, -2F, 2F, 3F, 4F), PartPose.offsetAndRotation(0.0F, 16.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition torso_upper = root.addOrReplaceChild("torso_upper", CubeListBuilder.create().texOffs(48, 0).addBox(-5.0F, -24.0F, -3.5F, 10F, 24F, 7F).texOffs(72, 107).addBox(-2F, -18F, -4.0F, 4F, 4F, 1F).texOffs(84, 97).addBox(-3F, -19F, -3.8F, 6F, 6F, 1F).texOffs(82, 107).addBox(-5.8F, -22F, -2.5F, 1F, 1F, 4.0F).texOffs(92, 107).addBox(4.8F, -22F, -2.5F, 1F, 1F, 4.0F).texOffs(0, 123).addBox(-4.5F, -21.5F, -3.8F, 9F, 1F, 1F).texOffs(102, 107).addBox(-5.8F, -20F, -2.35F, 1F, 1F, 3.9F).texOffs(112, 107).addBox(4.8F, -20F, -2.35F, 1F, 1F, 3.9F).texOffs(0, 113).addBox(-5.8F, -18F, -2.2F, 1F, 1F, 3.8F).texOffs(10, 113).addBox(4.8F, -18F, -2.2F, 1F, 1F, 3.8F).texOffs(20, 123).addBox(-4.5F, -17.5F, -3.8F, 9F, 1F, 1F).texOffs(20, 113).addBox(-5.8F, -16F, -2.05F, 1F, 1F, 3.7F).texOffs(30, 113).addBox(4.8F, -16F, -2.05F, 1F, 1F, 3.7F).texOffs(40, 113).addBox(-5.8F, -14F, -1.9F, 1F, 1F, 3.6F).texOffs(50, 113).addBox(4.8F, -14F, -1.9F, 1F, 1F, 3.6F).texOffs(40, 123).addBox(-4.5F, -13.5F, -3.8F, 9F, 1F, 1F).texOffs(60, 113).addBox(-5.8F, -12F, -1.75F, 1F, 1F, 3.5F).texOffs(70, 113).addBox(4.8F, -12F, -1.75F, 1F, 1F, 3.5F).texOffs(80, 113).addBox(-5.8F, -10F, -1.6F, 1F, 1F, 3.4F).texOffs(90, 113).addBox(4.8F, -10F, -1.6F, 1F, 1F, 3.4F).texOffs(60, 123).addBox(-4.5F, -9.5F, -3.8F, 9F, 1F, 1F).texOffs(100, 113).addBox(-5.8F, -8F, -1.45F, 1F, 1F, 3.3F).texOffs(110, 113).addBox(4.8F, -8F, -1.45F, 1F, 1F, 3.3F).texOffs(0, 118).addBox(-5.8F, -6F, -1.3F, 1F, 1F, 3.2F).texOffs(10, 118).addBox(4.8F, -6F, -1.3F, 1F, 1F, 3.2F).texOffs(80, 123).addBox(-4.5F, -5.5F, -3.8F, 9F, 1F, 1F).texOffs(72, 64).addBox(-0.5F, -22F, -3.9F, 1F, 16F, 1F).texOffs(48, 118).addBox(-0.5F, -22F, 3.2F, 1F, 2F, 2F).texOffs(54, 118).addBox(-0.5F, -19F, 3.2F, 1F, 2F, 2F).texOffs(60, 118).addBox(-0.5F, -16F, 3.2F, 1F, 2F, 2F).texOffs(66, 118).addBox(-0.5F, -13F, 3.2F, 1F, 2F, 2F).texOffs(72, 118).addBox(-0.5F, -10F, 3.2F, 1F, 2F, 2F).texOffs(78, 118).addBox(-0.5F, -7F, 3.2F, 1F, 2F, 2F).texOffs(84, 118).addBox(-0.5F, -4F, 3.2F, 1F, 2F, 2F), PartPose.offsetAndRotation(0.0F, 32.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition gauntlet_base = torso_upper.addOrReplaceChild("gauntlet_base", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -12.0F, 3.5F, 0F, 0F, 0F));
        PartDefinition skull_main = root.addOrReplaceChild("skull_main", CubeListBuilder.create().texOffs(92, 38).addBox(-3.5F, -14.0F, -3.5F, 7F, 14F, 7F), PartPose.offsetAndRotation(0.0F, 32.0F, 0.0F, -0.1F, 0F, 0F));
        PartDefinition upper_arm_L = torso_upper.addOrReplaceChild("upper_arm_L", CubeListBuilder.create().texOffs(82, 0).addBox(-3.0F, 0.0F, -3.0F, 6F, 20F, 6F).texOffs(48, 107).addBox(-1.5F, 18F, -1.5F, 3F, 2F, 3F), PartPose.offsetAndRotation(8.0F, -20.0F, 0.0F, 0.2F, 0F, -0.3F));
        PartDefinition lower_arm_L = upper_arm_L.addOrReplaceChild("lower_arm_L", CubeListBuilder.create().texOffs(24, 38).addBox(-2.5F, 0.0F, -2.5F, 5F, 20F, 5F), PartPose.offsetAndRotation(0.0F, 20.0F, 0.0F, -0.15F, 0F, 0F));
        PartDefinition hand_L_palm = lower_arm_L.addOrReplaceChild("hand_L_palm", CubeListBuilder.create().texOffs(0, 97).addBox(-2.5F, 0.0F, -1.5F, 5F, 6F, 4F), PartPose.offsetAndRotation(0.0F, 20.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition upper_arm_R = torso_upper.addOrReplaceChild("upper_arm_R", CubeListBuilder.create().texOffs(0, 38).addBox(-3.0F, 0.0F, -3.0F, 6F, 20F, 6F).texOffs(76, 64).addBox(-3.5F, 6F, -3.5F, 7F, 8F, 7F).texOffs(114, 118).addBox(-1F, 8F, 3.2F, 2F, 2F, 1F).texOffs(60, 107).addBox(-1.5F, 18F, -1.5F, 3F, 2F, 3F), PartPose.offsetAndRotation(-8.0F, -20.0F, 0.0F, 0.2F, 0F, 0.3F));
        PartDefinition lower_arm_R = upper_arm_R.addOrReplaceChild("lower_arm_R", CubeListBuilder.create().texOffs(44, 38).addBox(-2.5F, 0.0F, -2.5F, 5F, 20F, 5F).texOffs(56, 85).addBox(-3F, 14F, -3F, 6F, 4F, 6F), PartPose.offsetAndRotation(0.0F, 20.0F, 0.0F, -0.15F, 0F, 0F));
        PartDefinition hand_R_palm = lower_arm_R.addOrReplaceChild("hand_R_palm", CubeListBuilder.create().texOffs(18, 97).addBox(-2.5F, 0.0F, -1.5F, 5F, 6F, 4F).texOffs(20, 118).addBox(-2F, 4F, -2F, 1F, 4F, 1F).texOffs(24, 118).addBox(0F, 4F, -2.5F, 1F, 4F, 1F).texOffs(28, 118).addBox(2F, 4F, -2F, 1F, 4F, 1F), PartPose.offsetAndRotation(0.0F, 20.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition lower_arm_L2 = torso_upper.addOrReplaceChild("lower_arm_L2", CubeListBuilder.create().texOffs(40, 64).addBox(-2.0F, 0.0F, -2.0F, 4F, 16F, 4F), PartPose.offsetAndRotation(6.0F, -8.0F, 0.0F, 0.4F, 0F, 0.2F));
        PartDefinition hand_L2_palm = lower_arm_L2.addOrReplaceChild("hand_L2_palm", CubeListBuilder.create().texOffs(36, 97).addBox(-2.0F, 0.0F, -1.5F, 4F, 5F, 3F).texOffs(90, 118).addBox(-1.5F, 3F, -2F, 1F, 3F, 1F).texOffs(94, 118).addBox(0F, 3F, -2F, 1F, 3F, 1F).texOffs(98, 118).addBox(1.5F, 3F, -2F, 1F, 3F, 1F), PartPose.offsetAndRotation(0.0F, 16.0F, 0.0F, 0F, 0F, 0F));
        PartDefinition lower_arm_R2 = torso_upper.addOrReplaceChild("lower_arm_R2", CubeListBuilder.create().texOffs(56, 64).addBox(-2.0F, 0.0F, -2.0F, 4F, 16F, 4F), PartPose.offsetAndRotation(-6.0F, -8.0F, 0.0F, 0.4F, 0F, -0.2F));
        PartDefinition hand_R2_palm = lower_arm_R2.addOrReplaceChild("hand_R2_palm", CubeListBuilder.create().texOffs(50, 97).addBox(-2.0F, 0.0F, -1.5F, 4F, 5F, 3F).texOffs(102, 118).addBox(-1.5F, 3F, -2F, 1F, 3F, 1F).texOffs(106, 118).addBox(0F, 3F, -2F, 1F, 3F, 1F).texOffs(110, 118).addBox(1.5F, 3F, -2F, 1F, 3F, 1F), PartPose.offsetAndRotation(0.0F, 16.0F, 0.0F, 0F, 0F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static float easeOutCubic(float t) {
        float f = 1F - t;
        return 1F - f * f * f;
    }

    private static float easeInOutQuad(float t) {
        return t < 0.5F ? 2F * t * t : 1F - (-2F * t + 2F) * (-2F * t + 2F) / 2F;
    }

    private static float easeOutElastic(float t) {
        if (t <= 0F || t >= 1F) return t;
        float c4 = (2F * (float) Math.PI) / 3F;
        return (float) Math.pow(2, -10 * t) * Mth.sin((t * 10F - 0.75F) * c4) + 1F;
    }

    @Override
    public void setupAnim(HollowWardenEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);

        int phase = entity.getPhase();
        boolean transitioning = entity.isTransitioning();
        int attackState = entity.getAttackState();
        boolean stunned = entity.isStunned();
        boolean dead = entity.isDeadOrDying();
        boolean enraged = entity.getHealth() < entity.getMaxHealth() * 0.2F;
        boolean leftArmDisabled = entity.isLeftArmDisabled();
        boolean rightArmDisabled = entity.isRightArmDisabled();
        float deg = (float) (Math.PI / 180.0);
        float age = ageInTicks;

        // ================================================================
        // DEATH — organic collapse cascade over 100 ticks
        // ================================================================
        if (dead) {
            float raw = Mth.clamp(entity.deathTime / 100F, 0F, 1F);
            float d = easeOutCubic(raw);

            float kneeBuckle = easeOutCubic(Mth.clamp(raw * 2F, 0F, 1F));
            float torsoFall = easeOutCubic(Mth.clamp((raw - 0.15F) / 0.6F, 0F, 1F));
            float headDroop = easeOutCubic(Mth.clamp((raw - 0.3F) / 0.5F, 0F, 1F));

            upperLegL.xRot = -45F * deg * kneeBuckle;
            upperLegR.xRot = -45F * deg * kneeBuckle;
            lowerLegL.xRot = 55F * deg * kneeBuckle;
            lowerLegR.xRot = 55F * deg * kneeBuckle;
            footL.xRot = -20F * deg * kneeBuckle;
            footR.xRot = -20F * deg * kneeBuckle;

            torsoLower.xRot = 25F * deg * torsoFall;
            torsoUpper.xRot = 35F * deg * torsoFall;

            upperArmL.xRot = 40F * deg * d;
            upperArmL.zRot = 15F * deg * d;
            upperArmR.xRot = 40F * deg * d;
            upperArmR.zRot = -15F * deg * d;
            lowerArmL.xRot = 25F * deg * d;
            lowerArmR.xRot = 25F * deg * d;
            handLPalm.xRot = 20F * deg * d;
            handRPalm.xRot = 20F * deg * d;

            lowerArmL2.xRot = 30F * deg * d;
            lowerArmL2.zRot = 10F * deg * d;
            lowerArmR2.xRot = 30F * deg * d;
            lowerArmR2.zRot = -10F * deg * d;

            skullMain.xRot = 30F * deg * headDroop;
            skullMain.zRot = 8F * deg * headDroop;

            return;
        }

        // ================================================================
        // STUN — visible disorientation, NOT a freeze frame
        // ================================================================
        if (stunned) {
            float stunTremor = (Mth.sin(age * 2.3F) * Mth.cos(age * 3.1F)) * 8F * deg;
            float stunTremor2 = (Mth.cos(age * 1.9F) * Mth.sin(age * 2.7F)) * 5F * deg;
            skullMain.xRot = stunTremor;
            skullMain.zRot = stunTremor2;
            skullMain.yRot = Mth.sin(age * 1.1F) * 6F * deg;

            float legShake = Mth.sin(age * 4.0F) * 3F * deg * Mth.cos(age * 1.3F);
            upperLegL.xRot = legShake;
            upperLegR.xRot = -legShake * 0.8F;
            lowerLegL.xRot = -legShake * 0.5F;
            lowerLegR.xRot = legShake * 0.4F;

            float bodySway = Mth.sin(age * 0.7F) * 5F * deg;
            torsoUpper.zRot = bodySway;
            torsoLower.zRot = bodySway * 0.6F;

            upperArmL.xRot = 25F * deg;
            upperArmL.zRot = bodySway * 0.8F;
            upperArmR.xRot = 25F * deg;
            upperArmR.zRot = bodySway * 0.8F;
            lowerArmL.xRot = 15F * deg;
            lowerArmR.xRot = 15F * deg;
            lowerArmL2.xRot = 20F * deg;
            lowerArmL2.zRot = bodySway * 0.5F;
            lowerArmR2.xRot = 20F * deg;
            lowerArmR2.zRot = bodySway * 0.5F;

            return;
        }

        // ================================================================
        // SHARED PROCEDURAL PRIMITIVES
        // ================================================================

        float breathFreq1 = enraged ? 0.14F : 0.08F;
        float breathFreq2 = enraged ? 0.21F : 0.13F;
        float breathAmp = enraged ? 0.06F : 0.035F;
        float breath = (Mth.sin(age * breathFreq1) * 0.6F + Mth.sin(age * breathFreq2) * 0.3F) * breathAmp;

        float tremorBase = enraged ? 2.5F : 0.8F;
        float tremor = (Mth.sin(age * 1.7F) * Mth.cos(age * 2.3F)) * tremorBase * deg;
        float tremor2 = (Mth.cos(age * 1.9F) * Mth.sin(age * 2.7F)) * tremorBase * 0.7F * deg;

        float tickMod = age % 80F;
        float headTwitch = 0F;
        if (tickMod < 3F) {
            headTwitch = Mth.sin(tickMod * 4F) * 6F * deg;
        }
        float headDrift = Mth.sin(age * 0.03F) * 3F * deg + Mth.cos(age * 0.017F) * 2F * deg;

        // ================================================================
        // IDLE BREATHING — heavy, visible, alive
        // ================================================================
        torsoUpper.yScale = 1.0F + breath;
        torsoUpper.y = -breath * 2F;
        torsoLower.yScale = 1.0F + breath * 0.4F;

        float armIdleSway = (Mth.sin(age * 0.04F) * 0.6F + Mth.sin(age * 0.067F) * 0.3F) * 4F * deg;
        if (!leftArmDisabled) {
            upperArmL.zRot = armIdleSway;
            upperArmL.xRot = Mth.sin(age * 0.03F) * 2F * deg;
            lowerArmL.xRot = Mth.sin(age * 0.025F + 1F) * 3F * deg;
            handLPalm.xRot = Mth.sin(age * 0.035F) * 2F * deg;
        }
        if (!rightArmDisabled) {
            upperArmR.zRot = -armIdleSway;
            upperArmR.xRot = Mth.sin(age * 0.03F + 0.5F) * 2F * deg;
            lowerArmR.xRot = Mth.sin(age * 0.025F + 1.5F) * 3F * deg;
            handRPalm.xRot = Mth.sin(age * 0.035F + 0.5F) * 2F * deg;
        }

        lowerArmL2.zRot = (Mth.sin(age * 0.05F + 2F) * 0.6F + Mth.sin(age * 0.08F) * 0.3F) * 3F * deg;
        lowerArmR2.zRot = -(Mth.sin(age * 0.05F + 3F) * 0.6F + Mth.sin(age * 0.08F + 1F) * 0.3F) * 3F * deg;
        lowerArmL2.xRot = Mth.sin(age * 0.03F + 1F) * 2F * deg;
        lowerArmR2.xRot = Mth.sin(age * 0.03F + 2F) * 2F * deg;

        skullMain.yRot = Mth.clamp(netHeadYaw, -45F, 45F) * deg + headTwitch + headDrift;
        skullMain.xRot = Mth.clamp(headPitch, -30F, 30F) * deg + tremor * 0.3F;
        skullMain.zRot = tremor2 * 0.2F;

        // ================================================================
        // WALK — heavy momentum, weight transfer, ground contact
        // ================================================================
        if (limbSwingAmount > 0.04F) {
            float amt = Mth.clamp(limbSwingAmount, 0F, 1F);
            float ws = limbSwing;

            float legL = Mth.sin(ws) * 30F * deg * amt;
            float legR = Mth.sin(ws + Mth.PI) * 30F * deg * amt;

            upperLegL.xRot = legL;
            upperLegR.xRot = legR;

            float kneeL = Mth.clamp(-Mth.sin(ws), 0F, 1F) * 35F * deg * amt;
            float kneeR = Mth.clamp(-Mth.sin(ws + Mth.PI), 0F, 1F) * 35F * deg * amt;
            lowerLegL.xRot = -kneeL;
            lowerLegR.xRot = -kneeR;

            footL.xRot = Mth.sin(ws + 0.5F) * 15F * deg * amt;
            footR.xRot = Mth.sin(ws + Mth.PI + 0.5F) * 15F * deg * amt;

            float torsoLean = Mth.sin(ws) * 4F * deg * amt;
            float torsoSway = Mth.cos(ws) * 3F * deg * amt;
            torsoUpper.xRot += torsoLean;
            torsoUpper.zRot += torsoSway;
            torsoLower.xRot += torsoLean * 0.5F;
            torsoLower.zRot += torsoSway * 0.6F;

            torsoLower.yRot = Mth.sin(ws) * 2F * deg * amt;

            if (!leftArmDisabled) {
                float armSwingL = Mth.sin(ws + Mth.PI) * 20F * deg * amt;
                upperArmL.xRot += armSwingL;
                lowerArmL.xRot += Mth.clamp(-armSwingL * 0.8F, 0F, 25F * deg);
                handLPalm.xRot += armSwingL * 0.3F;
            }
            if (!rightArmDisabled) {
                float armSwingR = Mth.sin(ws) * 20F * deg * amt;
                upperArmR.xRot += armSwingR;
                lowerArmR.xRot += Mth.clamp(-armSwingR * 0.8F, 0F, 25F * deg);
                handRPalm.xRot += armSwingR * 0.3F;
            }

            lowerArmL2.xRot += Mth.sin(ws + Mth.PI + 0.5F) * 12F * deg * amt;
            lowerArmR2.xRot += Mth.sin(ws + 0.5F) * 12F * deg * amt;

            skullMain.xRot += Mth.sin(ws * 2F) * 1.5F * deg * amt;
        }

        // ================================================================
        // ATTACKS — 3-phase: anticipation → strike → recovery
        // ================================================================
        if (attackState != HollowWardenEntity.ATK_NONE) {
            switch (attackState) {
                case HollowWardenEntity.ATK_GRASP, HollowWardenEntity.ATK_RENDING_GRASP -> {
                    float dur = 30F;
                    float p = (age % dur) / dur;
                    float windup, strike, recover;
                    if (p < 0.35F) {
                        float t = easeInOutQuad(p / 0.35F);
                        windup = t;
                        strike = 0F;
                        recover = 0F;
                    } else if (p < 0.55F) {
                        float t = easeOutCubic((p - 0.35F) / 0.2F);
                        windup = 1F - t;
                        strike = t;
                        recover = 0F;
                    } else {
                        float t = easeInOutQuad((p - 0.55F) / 0.45F);
                        windup = 0F;
                        strike = 1F - t;
                        recover = t;
                    }

                    float armReach = -55F * deg * strike + 20F * deg * windup;
                    float armSpread = 15F * deg * windup - 10F * deg * strike;
                    float bodyLunge = -12F * deg * strike + 8F * deg * windup;

                    if (!leftArmDisabled) {
                        upperArmL.xRot = armReach;
                        upperArmL.zRot = armSpread;
                        lowerArmL.xRot = armReach * 0.6F;
                        handLPalm.xRot = armReach * 0.3F;
                    }
                    if (!rightArmDisabled) {
                        upperArmR.xRot = armReach;
                        upperArmR.zRot = -armSpread;
                        lowerArmR.xRot = armReach * 0.6F;
                        handRPalm.xRot = armReach * 0.3F;
                    }
                    torsoUpper.xRot += bodyLunge;
                    torsoUpper.yRot = Mth.sin(p * Mth.PI * 2F) * 5F * deg;

                    if (attackState == HollowWardenEntity.ATK_RENDING_GRASP) {
                        if (!leftArmDisabled) upperArmL.zRot += 10F * deg * strike;
                        if (!rightArmDisabled) upperArmR.zRot -= 10F * deg * strike;
                    }
                }

                case HollowWardenEntity.ATK_LAMENT, HollowWardenEntity.ATK_SHATTER_LAMENT -> {
                    float dur = 40F;
                    float p = (age % dur) / dur;
                    float raise, peak, settle;
                    if (p < 0.3F) {
                        float t = easeInOutQuad(p / 0.3F);
                        raise = t; peak = 0F; settle = 0F;
                    } else if (p < 0.5F) {
                        float t = easeOutElastic((p - 0.3F) / 0.2F);
                        raise = 1F; peak = t; settle = 0F;
                    } else {
                        float t = easeInOutQuad((p - 0.5F) / 0.5F);
                        raise = 1F - t; peak = 1F - t; settle = t;
                    }

                    torsoUpper.xRot = -20F * deg * raise + 10F * deg * peak;

                    float lamentSpread = 35F * deg * raise;
                    if (!leftArmDisabled) {
                        upperArmL.zRot = lamentSpread;
                        upperArmL.xRot = -15F * deg * raise;
                        lowerArmL.xRot = -10F * deg * raise;
                    }
                    if (!rightArmDisabled) {
                        upperArmR.zRot = -lamentSpread;
                        upperArmR.xRot = -15F * deg * raise;
                        lowerArmR.xRot = -10F * deg * raise;
                    }

                    if (attackState == HollowWardenEntity.ATK_SHATTER_LAMENT) {
                        float shatterTremor = (Mth.sin(age * 3.0F) * Mth.cos(age * 4.1F)) * 5F * deg * peak;
                        torsoUpper.zRot += shatterTremor;
                        skullMain.zRot += shatterTremor * 0.5F;
                    }
                }

                case HollowWardenEntity.ATK_GAZE, HollowWardenEntity.ATK_UNMAKING_GAZE -> {
                    float dur = 25F;
                    float p = (age % dur) / dur;
                    float focus, beam, fade;
                    if (p < 0.4F) {
                        float t = easeInOutQuad(p / 0.4F);
                        focus = t; beam = 0F; fade = 0F;
                    } else if (p < 0.65F) {
                        float t = easeOutCubic((p - 0.4F) / 0.25F);
                        focus = 1F; beam = t; fade = 0F;
                    } else {
                        float t = easeInOutQuad((p - 0.65F) / 0.35F);
                        focus = 1F - t; beam = 1F - t; fade = t;
                    }

                    skullMain.xRot += -15F * deg * focus + 5F * deg * beam;

                    torsoUpper.xRot += 5F * deg * focus;
                    upperLegL.xRot += -5F * deg * focus;
                    upperLegR.xRot += -5F * deg * focus;

                    if (attackState == HollowWardenEntity.ATK_UNMAKING_GAZE) {
                        float gazeTremor = (Mth.sin(age * 4.0F) * Mth.cos(age * 3.3F)) * 4F * deg * beam;
                        skullMain.zRot += gazeTremor;
                        torsoUpper.zRot += gazeTremor * 0.4F;
                    }
                }

                case HollowWardenEntity.ATK_PILLAR_SMASH -> {
                    float dur = 35F;
                    float p = (age % dur) / dur;
                    float raiseUp, slamDown, recoil;
                    if (p < 0.4F) {
                        float t = easeInOutQuad(p / 0.4F);
                        raiseUp = t; slamDown = 0F; recoil = 0F;
                    } else if (p < 0.55F) {
                        float t = easeOutCubic((p - 0.4F) / 0.15F);
                        raiseUp = 1F - t; slamDown = t; recoil = 0F;
                    } else {
                        float t = easeInOutQuad((p - 0.55F) / 0.45F);
                        raiseUp = 0F; slamDown = 1F - t; recoil = t;
                    }

                    float armAngle = -80F * deg * raiseUp + 40F * deg * slamDown - 10F * deg * recoil;
                    if (!leftArmDisabled) {
                        upperArmL.xRot = armAngle;
                        lowerArmL.xRot = armAngle * 0.5F;
                        handLPalm.xRot = armAngle * 0.3F;
                    }
                    if (!rightArmDisabled) {
                        upperArmR.xRot = armAngle;
                        lowerArmR.xRot = armAngle * 0.5F;
                        handRPalm.xRot = armAngle * 0.3F;
                    }

                    torsoUpper.xRot = -15F * deg * raiseUp + 20F * deg * slamDown - 8F * deg * recoil;
                    torsoLower.xRot = 5F * deg * slamDown - 3F * deg * recoil;

                    upperLegL.xRot = -10F * deg * slamDown;
                    upperLegR.xRot = -10F * deg * slamDown;
                    lowerLegL.xRot = 8F * deg * slamDown;
                    lowerLegR.xRot = 8F * deg * slamDown;

                    if (slamDown > 0.8F) {
                        float impactShake = (Mth.sin(age * 5F) * Mth.cos(age * 7F)) * 3F * deg;
                        torsoUpper.zRot += impactShake;
                        torsoLower.zRot += impactShake * 0.5F;
                    }
                }

                case HollowWardenEntity.ATK_ECHO_STEP, HollowWardenEntity.ATK_COLLAPSE_STEP -> {
                    float dur = 20F;
                    float p = (age % dur) / dur;
                    float crouch, vanish, appear;
                    if (p < 0.3F) {
                        float t = easeInOutQuad(p / 0.3F);
                        crouch = t; vanish = 0F; appear = 0F;
                    } else if (p < 0.6F) {
                        float t = (p - 0.3F) / 0.3F;
                        crouch = 1F; vanish = t; appear = 0F;
                    } else {
                        float t = easeOutCubic((p - 0.6F) / 0.4F);
                        crouch = 1F - t; vanish = 1F - t; appear = t;
                    }

                    torsoUpper.xRot = 15F * deg * crouch;
                    torsoLower.yScale = 1F - 0.15F * crouch;
                    upperLegL.xRot = -25F * deg * crouch;
                    upperLegR.xRot = -25F * deg * crouch;
                    lowerLegL.xRot = 30F * deg * crouch;
                    lowerLegR.xRot = 30F * deg * crouch;

                    if (!leftArmDisabled) {
                        upperArmL.xRot = 20F * deg * crouch;
                        lowerArmL.xRot = 25F * deg * crouch;
                    }
                    if (!rightArmDisabled) {
                        upperArmR.xRot = 20F * deg * crouch;
                        lowerArmR.xRot = 25F * deg * crouch;
                    }

                    if (attackState == HollowWardenEntity.ATK_COLLAPSE_STEP) {
                        torsoLower.yScale -= 0.05F * crouch;
                        float collapseTremor = (Mth.sin(age * 3.5F) * Mth.cos(age * 2.8F)) * 2F * deg * crouch;
                        torsoUpper.zRot += collapseTremor;
                    }
                }

                default -> {}
            }
        }

        // ================================================================
        // PHASE TRANSITION — dramatic transformation (~100 ticks)
        // ================================================================
        if (transitioning) {
            float transP = (age % 100F) / 100F;
            float intensity = easeInOutQuad(transP);

            float transTremor = (Mth.sin(age * 2.5F) * Mth.cos(age * 3.7F)) * 8F * deg * intensity;
            float transTremor2 = (Mth.cos(age * 2.1F) * Mth.sin(age * 4.3F)) * 5F * deg * intensity;
            torsoUpper.xRot += transTremor;
            torsoUpper.zRot += transTremor2;
            torsoLower.zRot += transTremor * 0.5F;
            skullMain.xRot += transTremor * 0.6F;
            skullMain.zRot += transTremor2 * 0.4F;

            if (!leftArmDisabled) {
                upperArmL.zRot = 30F * deg * intensity + transTremor;
                upperArmL.xRot = -15F * deg * intensity;
                lowerArmL2.zRot = 20F * deg * intensity;
            }
            if (!rightArmDisabled) {
                upperArmR.zRot = -30F * deg * intensity - transTremor;
                upperArmR.xRot = -15F * deg * intensity;
                lowerArmR2.zRot = -20F * deg * intensity;
            }
        }

        // ================================================================
        // PHASE 2 POSTURE — aggressive, open, menacing
        // ================================================================
        if (phase == HollowWardenEntity.PHASE_2 && !transitioning) {
            torsoUpper.xRot += -7F * deg;

            float armSpread = enraged ? 28F : 18F;
            if (!leftArmDisabled) {
                upperArmL.zRot += armSpread * deg;
                upperArmL.xRot += -12F * deg;
                lowerArmL.xRot += -5F * deg;
                lowerArmL2.zRot += 12F * deg;
            }
            if (!rightArmDisabled) {
                upperArmR.zRot += -armSpread * deg;
                upperArmR.xRot += -12F * deg;
                lowerArmR.xRot += -5F * deg;
                lowerArmR2.zRot += -12F * deg;
            }

            float voidSpinSpeed = enraged ? 0.28F : 0.1F;
            float voidSpin = age * voidSpinSpeed;
            if (!leftArmDisabled) lowerArmL2.yRot = voidSpin;
            if (!rightArmDisabled) lowerArmR2.yRot = -voidSpin;
        }

        // ================================================================
        // ENRAGE — contained fury, irregular tremors, panting
        // ================================================================
        if (enraged && !transitioning && !stunned) {
            float pant = Mth.sin(age * 0.25F) * 0.03F;
            torsoUpper.yScale += pant;

            float enrageT1 = (Mth.sin(age * 1.3F) * Mth.cos(age * 2.1F)) * 3F * deg;
            float enrageT2 = (Mth.cos(age * 1.7F) * Mth.sin(age * 2.9F)) * 2F * deg;
            torsoUpper.xRot += enrageT1;
            torsoUpper.zRot += enrageT2;
            skullMain.xRot += enrageT1 * 0.4F;
            skullMain.zRot += enrageT2 * 0.3F;

            if (!leftArmDisabled) {
                upperArmL.zRot += enrageT1;
                upperArmL.xRot += enrageT2 * 0.5F;
            }
            if (!rightArmDisabled) {
                upperArmR.zRot -= enrageT1;
                upperArmR.xRot += enrageT2 * 0.5F;
            }

            torsoUpper.xRot += 3F * deg;
            upperLegL.xRot += -3F * deg;
            upperLegR.xRot += -3F * deg;
        }

        // ================================================================
        // DISABLED ARM LIMP POSE — dead weight with passive physics
        // Applied LAST to override all other animation layers
        // ================================================================
        if (leftArmDisabled) {
            float limpSway = (Mth.sin(age * 0.06F) * 0.6F + Mth.sin(age * 0.09F) * 0.3F) * 5F * deg;
            float limpBob = Mth.sin(age * 0.04F) * 2F * deg;

            upperArmL.xRot = 35F * deg + limpBob;
            upperArmL.zRot = limpSway;
            upperArmL.yRot = 0F;
            lowerArmL.xRot = 15F * deg + limpBob * 0.7F;
            lowerArmL.zRot = limpSway * 0.6F;
            handLPalm.xRot = 10F * deg + limpBob * 0.5F;

            lowerArmL2.xRot = 25F * deg + limpBob * 0.8F;
            lowerArmL2.zRot = limpSway * 0.7F;
            lowerArmL2.yRot = 0F;
            handL2Palm.xRot = 8F * deg + limpBob * 0.4F;
        }
        if (rightArmDisabled) {
            float limpSway = (Mth.sin(age * 0.06F + 1F) * 0.6F + Mth.sin(age * 0.09F + 1.5F) * 0.3F) * 5F * deg;
            float limpBob = Mth.sin(age * 0.04F + 0.5F) * 2F * deg;

            upperArmR.xRot = 35F * deg + limpBob;
            upperArmR.zRot = limpSway;
            upperArmR.yRot = 0F;
            lowerArmR.xRot = 15F * deg + limpBob * 0.7F;
            lowerArmR.zRot = limpSway * 0.6F;
            handRPalm.xRot = 10F * deg + limpBob * 0.5F;

            lowerArmR2.xRot = 25F * deg + limpBob * 0.8F;
            lowerArmR2.zRot = limpSway * 0.7F;
            lowerArmR2.yRot = 0F;
            handR2Palm.xRot = 8F * deg + limpBob * 0.4F;
        }
    }

    @Override
    public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, int light, int overlay, int color) {
        root.render(pose, vc, light, overlay, color);
    }
}