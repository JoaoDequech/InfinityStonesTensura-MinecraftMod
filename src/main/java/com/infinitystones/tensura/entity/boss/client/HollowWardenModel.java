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
    private final ModelPart neckColumn;
    private final ModelPart skullMain;
    private final ModelPart faceSlitL;
    private final ModelPart faceSlitR;
    private final ModelPart jaw;
    private final ModelPart gauntletBase;
    private final ModelPart gauntletFingers;
    private final ModelPart gauntletGemSocket;
    private final ModelPart ribL0, ribL1, ribL2, ribL3, ribL4, ribL5;
    private final ModelPart ribR0, ribR1, ribR2, ribR3, ribR4, ribR5;
    private final ModelPart upperArmL, shoulderCapL, lowerArmL, elbowCapL, handLPalm, handLFingers;
    private final ModelPart upperArmR, shoulderCapR, lowerArmR, elbowCapR, handRPalm, handRFingers;
    private final ModelPart lowerArmL2, elbowCapL2, handL2Palm, handL2Fingers;
    private final ModelPart lowerArmR2, elbowCapR2, handR2Palm, handR2Fingers;
    private final ModelPart upperLegL, kneeCapL, lowerLegL, footL, toeL;
    private final ModelPart upperLegR, kneeCapR, lowerLegR, footR, toeR;

    public HollowWardenModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.torsoLower = root.getChild("torso_lower");
        this.torsoUpper = root.getChild("torso_upper");
        this.neckColumn = root.getChild("neck_column");
        this.skullMain = root.getChild("skull_main");
        this.faceSlitL = skullMain.getChild("face_slit_L");
        this.faceSlitR = skullMain.getChild("face_slit_R");
        this.jaw = skullMain.getChild("jaw");
        this.gauntletBase = torsoUpper.getChild("gauntlet_base");
        this.gauntletFingers = gauntletBase.getChild("gauntlet_fingers");
        this.gauntletGemSocket = gauntletBase.getChild("gauntlet_gem_socket");
        this.ribL0 = torsoUpper.getChild("rib_L_0");
        this.ribL1 = torsoUpper.getChild("rib_L_1");
        this.ribL2 = torsoUpper.getChild("rib_L_2");
        this.ribL3 = torsoUpper.getChild("rib_L_3");
        this.ribL4 = torsoUpper.getChild("rib_L_4");
        this.ribL5 = torsoUpper.getChild("rib_L_5");
        this.ribR0 = torsoUpper.getChild("rib_R_0");
        this.ribR1 = torsoUpper.getChild("rib_R_1");
        this.ribR2 = torsoUpper.getChild("rib_R_2");
        this.ribR3 = torsoUpper.getChild("rib_R_3");
        this.ribR4 = torsoUpper.getChild("rib_R_4");
        this.ribR5 = torsoUpper.getChild("rib_R_5");
        this.upperArmL = torsoUpper.getChild("upper_arm_L");
        this.shoulderCapL = upperArmL.getChild("shoulder_cap_L");
        this.lowerArmL = upperArmL.getChild("lower_arm_L");
        this.elbowCapL = lowerArmL.getChild("elbow_cap_L");
        this.handLPalm = lowerArmL.getChild("hand_L_palm");
        this.handLFingers = handLPalm.getChild("hand_L_fingers");
        this.upperArmR = torsoUpper.getChild("upper_arm_R");
        this.shoulderCapR = upperArmR.getChild("shoulder_cap_R");
        this.lowerArmR = upperArmR.getChild("lower_arm_R");
        this.elbowCapR = lowerArmR.getChild("elbow_cap_R");
        this.handRPalm = lowerArmR.getChild("hand_R_palm");
        this.handRFingers = handRPalm.getChild("hand_R_fingers");
        this.lowerArmL2 = torsoUpper.getChild("lower_arm_L2");
        this.elbowCapL2 = lowerArmL2.getChild("elbow_cap_L2");
        this.handL2Palm = lowerArmL2.getChild("hand_L2_palm");
        this.handL2Fingers = handL2Palm.getChild("hand_L2_fingers");
        this.lowerArmR2 = torsoUpper.getChild("lower_arm_R2");
        this.elbowCapR2 = lowerArmR2.getChild("elbow_cap_R2");
        this.handR2Palm = lowerArmR2.getChild("hand_R2_palm");
        this.handR2Fingers = handR2Palm.getChild("hand_R2_fingers");
        this.upperLegL = torsoLower.getChild("upper_leg_L");
        this.kneeCapL = upperLegL.getChild("knee_cap_L");
        this.lowerLegL = upperLegL.getChild("lower_leg_L");
        this.footL = lowerLegL.getChild("foot_L");
        this.toeL = footL.getChild("toe_L");
        this.upperLegR = torsoLower.getChild("upper_leg_R");
        this.kneeCapR = upperLegR.getChild("knee_cap_R");
        this.lowerLegR = upperLegR.getChild("lower_leg_R");
        this.footR = lowerLegR.getChild("foot_R");
        this.toeR = footR.getChild("toe_R");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Torso lower (hips area) - pivot at center bottom
        PartDefinition torsoLower = root.addOrReplaceChild("torso_lower",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -16F, -3F, 8F, 16F, 6F),
                PartPose.offset(0F, 48F, 0F));

        // Legs attached to torso_lower
        PartDefinition upperLegL = torsoLower.addOrReplaceChild("upper_leg_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, 0F, -3F, 6F, 32F, 6F),
                PartPose.offsetAndRotation(4F, 0F, 0F, 0F, 0F, 0F));
        upperLegL.addOrReplaceChild("knee_cap_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -1F, -3.5F, 7F, 2F, 7F),
                PartPose.offset(0F, 16F, 0F));
        PartDefinition lowerLegL = upperLegL.addOrReplaceChild("lower_leg_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, -2.5F, 5F, 16F, 5F),
                PartPose.offset(0F, 32F, 0F));
        PartDefinition footL = lowerLegL.addOrReplaceChild("foot_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, 0F, -4F, 6F, 4F, 8F),
                PartPose.offset(0F, 16F, 0F));
        footL.addOrReplaceChild("toe_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, 0F, 5F, 2F, 2F),
                PartPose.offset(0F, 2F, 4F));

        PartDefinition upperLegR = torsoLower.addOrReplaceChild("upper_leg_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, 0F, -3F, 6F, 32F, 6F),
                PartPose.offsetAndRotation(-4F, 0F, 0F, 0F, 0F, 0F));
        upperLegR.addOrReplaceChild("knee_cap_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -1F, -3.5F, 7F, 2F, 7F),
                PartPose.offset(0F, 16F, 0F));
        PartDefinition lowerLegR = upperLegR.addOrReplaceChild("lower_leg_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, -2.5F, 5F, 16F, 5F),
                PartPose.offset(0F, 32F, 0F));
        PartDefinition footR = lowerLegR.addOrReplaceChild("foot_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, 0F, -4F, 6F, 4F, 8F),
                PartPose.offset(0F, 16F, 0F));
        footR.addOrReplaceChild("toe_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, 0F, 5F, 2F, 2F),
                PartPose.offset(0F, 2F, 4F));

        // Torso upper (chest) - sits on top of torso_lower
        PartDefinition torsoUpper = root.addOrReplaceChild("torso_upper",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -24F, -3.5F, 10F, 24F, 7F),
                PartPose.offset(0F, 48F, 0F));

        // Ribs (attached to torso_upper)
        torsoUpper.addOrReplaceChild("rib_L_0",
                CubeListBuilder.create().texOffs(0, 0).addBox(-7F, -2F, -4F, 6F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_1",
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.7F, -5.5F, -4F, 5.7F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_2",
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.4F, -9F, -4F, 5.4F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_3",
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.1F, -12.5F, -4F, 5.1F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_4",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.8F, -16F, -4F, 4.8F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_5",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.5F, -19.5F, -4F, 4.5F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_0",
                CubeListBuilder.create().texOffs(0, 0).addBox(1F, -2F, -3.5F, 4.5F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_1",
                CubeListBuilder.create().texOffs(0, 0).addBox(1F, -5.5F, -3.5F, 4.2F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_2",
                CubeListBuilder.create().texOffs(0, 0).addBox(1F, -9F, -3.5F, 3.9F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_3",
                CubeListBuilder.create().texOffs(0, 0).addBox(1F, -12.5F, -3.5F, 3.6F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_4",
                CubeListBuilder.create().texOffs(0, 0).addBox(1F, -16F, -3.5F, 3.3F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_5",
                CubeListBuilder.create().texOffs(0, 0).addBox(1F, -19.5F, -3.5F, 3F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));

        // Gauntlet (on chest front)
        PartDefinition gauntletBase = torsoUpper.addOrReplaceChild("gauntlet_base",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -3F, 0F, 6F, 6F, 2F),
                PartPose.offset(0F, -12F, 3.5F));
        gauntletBase.addOrReplaceChild("gauntlet_fingers",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -3F, 0F, 5F, 3F, 1F),
                PartPose.offset(0F, -3F, 0.5F));
        gauntletBase.addOrReplaceChild("gauntlet_gem_socket",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, 0F, 3F, 3F, 1F),
                PartPose.offset(0F, 0F, 2F));

        // Neck column
        root.addOrReplaceChild("neck_column",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2F, -16F, -2F, 4F, 16F, 4F),
                PartPose.offset(0F, 48F, 0F));

        // Head (skull)
        PartDefinition skullMain = root.addOrReplaceChild("skull_main",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -14F, -3.5F, 7F, 14F, 7F),
                PartPose.offset(0F, 32F, 0F));
        skullMain.addOrReplaceChild("face_slit_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.6F, -12F, 3F, 3.3F, 10F, 0.8F),
                PartPose.offset(0F, 0F, 0F));
        skullMain.addOrReplaceChild("face_slit_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(0.3F, -12F, 3F, 3.3F, 10F, 0.8F),
                PartPose.offset(0F, 0F, 0F));
        skullMain.addOrReplaceChild("jaw",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, -2F, 5F, 2F, 5F),
                PartPose.offset(0F, 0F, 0F));

        // Primary arms (attached to torso_upper)
        PartDefinition upperArmL = torsoUpper.addOrReplaceChild("upper_arm_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, 0F, -3F, 6F, 20F, 6F),
                PartPose.offsetAndRotation(8F, -20F, 0F, 0F, 0F, 0F));
        upperArmL.addOrReplaceChild("shoulder_cap_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -2F, -3.5F, 7F, 4F, 7F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition lowerArmL = upperArmL.addOrReplaceChild("lower_arm_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, -2.5F, 5F, 20F, 5F),
                PartPose.offset(0F, 20F, 0F));
        lowerArmL.addOrReplaceChild("elbow_cap_L",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -1F, -3F, 6F, 3F, 6F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handLPalm = lowerArmL.addOrReplaceChild("hand_L_palm",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, -1.5F, 5F, 6F, 3.5F),
                PartPose.offset(0F, 20F, 0F));
        handLPalm.addOrReplaceChild("hand_L_fingers",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2F, 0F, -1F, 4F, 4F, 2.5F),
                PartPose.offset(0F, 6F, 0F));

        PartDefinition upperArmR = torsoUpper.addOrReplaceChild("upper_arm_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, 0F, -3F, 6F, 20F, 6F),
                PartPose.offsetAndRotation(-8F, -20F, 0F, 0F, 0F, 0F));
        upperArmR.addOrReplaceChild("shoulder_cap_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -2F, -3.5F, 7F, 4F, 7F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition lowerArmR = upperArmR.addOrReplaceChild("lower_arm_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, -2.5F, 5F, 20F, 5F),
                PartPose.offset(0F, 20F, 0F));
        lowerArmR.addOrReplaceChild("elbow_cap_R",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -1F, -3F, 6F, 3F, 6F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handRPalm = lowerArmR.addOrReplaceChild("hand_R_palm",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, 0F, -1.5F, 5F, 6F, 3.5F),
                PartPose.offset(0F, 20F, 0F));
        handRPalm.addOrReplaceChild("hand_R_fingers",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2F, 0F, -1F, 4F, 4F, 2.5F),
                PartPose.offset(0F, 6F, 0F));

        // Secondary arms (smaller, attached to torso_upper sides)
        PartDefinition lowerArmL2 = torsoUpper.addOrReplaceChild("lower_arm_L2",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2F, 0F, -2F, 4F, 16F, 4F),
                PartPose.offsetAndRotation(6F, -8F, 0F, 0F, 0F, 0F));
        lowerArmL2.addOrReplaceChild("elbow_cap_L2",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -1F, -2.5F, 5F, 2F, 5F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handL2Palm = lowerArmL2.addOrReplaceChild("hand_L2_palm",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2F, 0F, -1.5F, 4F, 5F, 3F),
                PartPose.offset(0F, 16F, 0F));
        handL2Palm.addOrReplaceChild("hand_L2_fingers",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, 0F, -1F, 3F, 3F, 2F),
                PartPose.offset(0F, 5F, 0F));

        PartDefinition lowerArmR2 = torsoUpper.addOrReplaceChild("lower_arm_R2",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2F, 0F, -2F, 4F, 16F, 4F),
                PartPose.offsetAndRotation(-6F, -8F, 0F, 0F, 0F, 0F));
        lowerArmR2.addOrReplaceChild("elbow_cap_R2",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -1F, -2.5F, 5F, 2F, 5F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handR2Palm = lowerArmR2.addOrReplaceChild("hand_R2_palm",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2F, 0F, -1.5F, 4F, 5F, 3F),
                PartPose.offset(0F, 16F, 0F));
        handR2Palm.addOrReplaceChild("hand_R2_fingers",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, 0F, -1F, 3F, 3F, 2F),
                PartPose.offset(0F, 5F, 0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(HollowWardenEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);

        int phase = entity.getPhase();
        boolean transitioning = entity.isTransitioning();
        int attackState = entity.getAttackState();
        float deg = (float) (Math.PI / 180.0);

        // === IDLE BREATHING ===
        float breath = Mth.sin(ageInTicks * 0.05F) * 0.02F;
        torsoUpper.yScale = 1.0F + breath;
        torsoLower.yScale = 1.0F + breath * 0.5F;

        // Rib oscillation
        float ribWave = Mth.sin(ageInTicks * 0.06F) * 2F * deg;
        ribL0.zRot = ribWave;
        ribL1.zRot = ribWave * 0.9F;
        ribL2.zRot = ribWave * 0.8F;
        ribL3.zRot = ribWave * 0.7F;
        ribL4.zRot = ribWave * 0.6F;
        ribL5.zRot = ribWave * 0.5F;
        ribR0.zRot = -ribWave;
        ribR1.zRot = -ribWave * 0.9F;
        ribR2.zRot = -ribWave * 0.8F;
        ribR3.zRot = -ribWave * 0.7F;
        ribR4.zRot = -ribWave * 0.6F;
        ribR5.zRot = -ribWave * 0.5F;

        // Subtle arm sway
        float armSway = Mth.sin(ageInTicks * 0.04F) * 3F * deg;
        upperArmL.zRot = armSway;
        upperArmR.zRot = -armSway;
        lowerArmL2.zRot = armSway * 0.7F;
        lowerArmR2.zRot = -armSway * 0.7F;

        // Head look
        skullMain.yRot = Mth.clamp(netHeadYaw, -45F, 45F) * deg;
        skullMain.xRot = Mth.clamp(headPitch, -30F, 30F) * deg;

        // Jaw slightly open in idle
        jaw.xRot = 5F * deg;

        // === WALK ANIMATION ===
        if (limbSwingAmount > 0.04F) {
            float walkSpeed = limbSwing * 0.15F;
            float legAngle = Mth.sin(walkSpeed) * 25F * deg * limbSwingAmount;

            upperLegL.xRot = legAngle;
            lowerLegL.xRot = -legAngle * 0.5F;
            footL.xRot = legAngle * 0.3F;

            upperLegR.xRot = -legAngle;
            lowerLegR.xRot = legAngle * 0.5F;
            footR.xRot = -legAngle * 0.3F;

            // Opposite arm swing
            upperArmL.xRot = -legAngle * 0.6F;
            upperArmR.xRot = legAngle * 0.6F;
            lowerArmL.xRot = -legAngle * 0.3F;
            lowerArmR.xRot = legAngle * 0.3F;

            // Torso lean
            torsoUpper.xRot = Mth.sin(walkSpeed) * 3F * deg * limbSwingAmount;
            torsoUpper.zRot = Mth.cos(walkSpeed) * 2F * deg * limbSwingAmount;
        }

        // === ATTACK WIND-UP ===
        if (attackState != HollowWardenEntity.ATK_NONE) {
            float windup = Mth.sin(ageInTicks * 0.3F) * 15F * deg;
            switch (attackState) {
                case HollowWardenEntity.ATK_GRASP, HollowWardenEntity.ATK_RENDING_GRASP -> {
                    upperArmL.xRot = -40F * deg;
                    upperArmR.xRot = -40F * deg;
                    lowerArmL.xRot = -30F * deg;
                    lowerArmR.xRot = -30F * deg;
                    torsoUpper.yRot = windup;
                }
                case HollowWardenEntity.ATK_LAMENT, HollowWardenEntity.ATK_SHATTER_LAMENT -> {
                    torsoUpper.xRot = -15F * deg;
                    jaw.xRot = 25F * deg;
                    upperArmL.zRot = 30F * deg;
                    upperArmR.zRot = -30F * deg;
                }
                case HollowWardenEntity.ATK_GAZE, HollowWardenEntity.ATK_UNMAKING_GAZE -> {
                    skullMain.xRot = -10F * deg;
                    jaw.xRot = 15F * deg;
                    faceSlitL.zRot = 5F * deg;
                    faceSlitR.zRot = -5F * deg;
                }
                case HollowWardenEntity.ATK_PILLAR_SMASH -> {
                    upperArmL.xRot = -60F * deg;
                    upperArmR.xRot = -60F * deg;
                    torsoUpper.xRot = -20F * deg;
                }
                default -> {}
            }
        }

        // === PHASE TRANSITION ===
        if (transitioning) {
            float tremor = Mth.sin(ageInTicks * 1.5F) * 4F * deg;
            float expand = Mth.sin(ageInTicks * 0.2F) * 0.08F;

            // All bones tremble
            torsoUpper.xRot += tremor;
            torsoUpper.zRot += tremor * 0.7F;
            skullMain.xRot += tremor * 0.5F;
            skullMain.zRot += tremor * 0.3F;

            // Ribs expand outward
            float ribExpand = 10F * deg + expand * 20F * deg;
            ribL0.zRot = ribExpand;
            ribL1.zRot = ribExpand;
            ribL2.zRot = ribExpand;
            ribL3.zRot = ribExpand;
            ribL4.zRot = ribExpand;
            ribL5.zRot = ribExpand;
            ribR0.zRot = -ribExpand;
            ribR1.zRot = -ribExpand;
            ribR2.zRot = -ribExpand;
            ribR3.zRot = -ribExpand;
            ribR4.zRot = -ribExpand;
            ribR5.zRot = -ribExpand;

            // Jaw opens wide
            jaw.xRot = 35F * deg;

            // Arms spread
            upperArmL.zRot = 20F * deg + tremor;
            upperArmR.zRot = -20F * deg - tremor;
            lowerArmL2.zRot = 15F * deg;
            lowerArmR2.zRot = -15F * deg;
        }

        // === PHASE 2 POSTURE ===
        if (phase == HollowWardenEntity.PHASE_2 && !transitioning) {
            // More aggressive stance
            torsoUpper.xRot = -5F * deg;
            upperArmL.zRot = 15F * deg;
            upperArmR.zRot = -15F * deg;
            upperArmL.xRot = -10F * deg;
            upperArmR.xRot = -10F * deg;
            lowerArmL2.zRot = 10F * deg;
            lowerArmR2.zRot = -10F * deg;

            // Void emitters rotate (simulated via secondary arm rotation)
            float voidSpin = ageInTicks * 0.08F;
            lowerArmL2.yRot = voidSpin;
            lowerArmR2.yRot = -voidSpin;

            // Jaw more open in phase 2
            jaw.xRot = 12F * deg;
        }
    }

    @Override
    public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, int light, int overlay, int color) {
        root.render(pose, vc, light, overlay, color);
    }
}