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
    private final ModelPart voidEmitterShoulderL;
    private final ModelPart voidEmitterShoulderR;
    private final ModelPart voidEmitterSpineBase;
    private final ModelPart chestCoreGlow;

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
        this.voidEmitterShoulderL = torsoUpper.getChild("void_emitter_shoulder_L");
        this.voidEmitterShoulderR = torsoUpper.getChild("void_emitter_shoulder_R");
        this.voidEmitterSpineBase = torsoLower.getChild("void_emitter_spine_base");
        this.chestCoreGlow = torsoUpper.getChild("chest_core_glow");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // === TORSO LOWER (hips) — UV region: (0,32) 32×32 ===
        PartDefinition torsoLower = root.addOrReplaceChild("torso_lower",
                CubeListBuilder.create().texOffs(0, 32).addBox(-4F, -16F, -3F, 8F, 16F, 6F),
                PartPose.offset(0F, 48F, 0F));

        // Void emitter spine base (marker, no geometry but needed for particle anchor)
        torsoLower.addOrReplaceChild("void_emitter_spine_base",
                CubeListBuilder.create().texOffs(96, 96).addBox(-1F, -1F, -1F, 2F, 2F, 2F),
                PartPose.offset(0F, -8F, 3F));

        // === LEGS — UV region L: (0,64) 32×32, R: (32,64) 32×32 ===
        PartDefinition upperLegL = torsoLower.addOrReplaceChild("upper_leg_L",
                CubeListBuilder.create().texOffs(0, 64).addBox(-3F, 0F, -3F, 6F, 32F, 6F),
                PartPose.offsetAndRotation(4F, 0F, 0F, 0F, 0F, 0F));
        upperLegL.addOrReplaceChild("knee_cap_L",
                CubeListBuilder.create().texOffs(0, 64).addBox(-3.5F, -1F, -3.5F, 7F, 2F, 7F),
                PartPose.offset(0F, 16F, 0F));
        PartDefinition lowerLegL = upperLegL.addOrReplaceChild("lower_leg_L",
                CubeListBuilder.create().texOffs(0, 64).addBox(-2.5F, 0F, -2.5F, 5F, 16F, 5F),
                PartPose.offset(0F, 32F, 0F));
        PartDefinition footL = lowerLegL.addOrReplaceChild("foot_L",
                CubeListBuilder.create().texOffs(0, 64).addBox(-3F, 0F, -4F, 6F, 4F, 8F),
                PartPose.offset(0F, 16F, 0F));
        footL.addOrReplaceChild("toe_L",
                CubeListBuilder.create().texOffs(0, 64).addBox(-2.5F, 0F, 0F, 5F, 2F, 2F),
                PartPose.offset(0F, 2F, 4F));

        PartDefinition upperLegR = torsoLower.addOrReplaceChild("upper_leg_R",
                CubeListBuilder.create().texOffs(32, 64).addBox(-3F, 0F, -3F, 6F, 32F, 6F),
                PartPose.offsetAndRotation(-4F, 0F, 0F, 0F, 0F, 0F));
        upperLegR.addOrReplaceChild("knee_cap_R",
                CubeListBuilder.create().texOffs(32, 64).addBox(-3.5F, -1F, -3.5F, 7F, 2F, 7F),
                PartPose.offset(0F, 16F, 0F));
        PartDefinition lowerLegR = upperLegR.addOrReplaceChild("lower_leg_R",
                CubeListBuilder.create().texOffs(32, 64).addBox(-2.5F, 0F, -2.5F, 5F, 16F, 5F),
                PartPose.offset(0F, 32F, 0F));
        PartDefinition footR = lowerLegR.addOrReplaceChild("foot_R",
                CubeListBuilder.create().texOffs(32, 64).addBox(-3F, 0F, -4F, 6F, 4F, 8F),
                PartPose.offset(0F, 16F, 0F));
        footR.addOrReplaceChild("toe_R",
                CubeListBuilder.create().texOffs(32, 64).addBox(-2.5F, 0F, 0F, 5F, 2F, 2F),
                PartPose.offset(0F, 2F, 4F));

        // === TORSO UPPER (chest) — UV region: (32,0) 32×48 ===
        PartDefinition torsoUpper = root.addOrReplaceChild("torso_upper",
                CubeListBuilder.create().texOffs(32, 0).addBox(-5F, -24F, -3.5F, 10F, 24F, 7F),
                PartPose.offset(0F, 48F, 0F));

        // Chest core glow (emissive marker inside chest)
        torsoUpper.addOrReplaceChild("chest_core_glow",
                CubeListBuilder.create().texOffs(96, 96).addBox(-2F, -2F, -0.5F, 4F, 4F, 1F),
                PartPose.offset(0F, -12F, 3.5F));

        // === RIBS — UV region: (64,64) 32×32 ===
        torsoUpper.addOrReplaceChild("rib_L_0",
                CubeListBuilder.create().texOffs(64, 64).addBox(-7F, -2F, -4F, 6F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_1",
                CubeListBuilder.create().texOffs(64, 64).addBox(-6.7F, -5.5F, -4F, 5.7F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_2",
                CubeListBuilder.create().texOffs(64, 64).addBox(-6.4F, -9F, -4F, 5.4F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_3",
                CubeListBuilder.create().texOffs(64, 64).addBox(-6.1F, -12.5F, -4F, 5.1F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_4",
                CubeListBuilder.create().texOffs(64, 64).addBox(-5.8F, -16F, -4F, 4.8F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_L_5",
                CubeListBuilder.create().texOffs(64, 64).addBox(-5.5F, -19.5F, -4F, 4.5F, 1.2F, 8F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_0",
                CubeListBuilder.create().texOffs(64, 64).addBox(1F, -2F, -3.5F, 4.5F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_1",
                CubeListBuilder.create().texOffs(64, 64).addBox(1F, -5.5F, -3.5F, 4.2F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_2",
                CubeListBuilder.create().texOffs(64, 64).addBox(1F, -9F, -3.5F, 3.9F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_3",
                CubeListBuilder.create().texOffs(64, 64).addBox(1F, -12.5F, -3.5F, 3.6F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_4",
                CubeListBuilder.create().texOffs(64, 64).addBox(1F, -16F, -3.5F, 3.3F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));
        torsoUpper.addOrReplaceChild("rib_R_5",
                CubeListBuilder.create().texOffs(64, 64).addBox(1F, -19.5F, -3.5F, 3F, 1.2F, 7F),
                PartPose.offset(0F, 0F, 0F));

        // === GAUNTLET — UV region: (96,64) 32×32 ===
        PartDefinition gauntletBase = torsoUpper.addOrReplaceChild("gauntlet_base",
                CubeListBuilder.create().texOffs(96, 64).addBox(-3F, -3F, 0F, 6F, 6F, 2F),
                PartPose.offset(0F, -12F, 3.5F));
        gauntletBase.addOrReplaceChild("gauntlet_fingers",
                CubeListBuilder.create().texOffs(96, 64).addBox(-2.5F, -3F, 0F, 5F, 3F, 1F),
                PartPose.offset(0F, -3F, 0.5F));
        gauntletBase.addOrReplaceChild("gauntlet_gem_socket",
                CubeListBuilder.create().texOffs(96, 64).addBox(-1.5F, -1.5F, 0F, 3F, 3F, 1F),
                PartPose.offset(0F, 0F, 2F));

        // === VOID EMITTERS (shoulder markers) — UV region: (96,96) ===
        torsoUpper.addOrReplaceChild("void_emitter_shoulder_L",
                CubeListBuilder.create().texOffs(96, 96).addBox(-1F, -1F, -1F, 2F, 2F, 2F),
                PartPose.offset(8F, -20F, 0F));
        torsoUpper.addOrReplaceChild("void_emitter_shoulder_R",
                CubeListBuilder.create().texOffs(96, 96).addBox(-1F, -1F, -1F, 2F, 2F, 2F),
                PartPose.offset(-8F, -20F, 0F));

        // === NECK — UV region: (0,96) 16×32 ===
        root.addOrReplaceChild("neck_column",
                CubeListBuilder.create().texOffs(0, 96).addBox(-2F, -16F, -2F, 4F, 16F, 4F),
                PartPose.offset(0F, 48F, 0F));

        // === HEAD (skull) — UV region: (0,0) 32×32 ===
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

        // === PRIMARY ARMS L — UV region: (64,0) 32×64 ===
        PartDefinition upperArmL = torsoUpper.addOrReplaceChild("upper_arm_L",
                CubeListBuilder.create().texOffs(64, 0).addBox(-3F, 0F, -3F, 6F, 20F, 6F),
                PartPose.offsetAndRotation(8F, -20F, 0F, 0F, 0F, 0F));
        upperArmL.addOrReplaceChild("shoulder_cap_L",
                CubeListBuilder.create().texOffs(64, 0).addBox(-3.5F, -2F, -3.5F, 7F, 4F, 7F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition lowerArmL = upperArmL.addOrReplaceChild("lower_arm_L",
                CubeListBuilder.create().texOffs(64, 0).addBox(-2.5F, 0F, -2.5F, 5F, 20F, 5F),
                PartPose.offset(0F, 20F, 0F));
        lowerArmL.addOrReplaceChild("elbow_cap_L",
                CubeListBuilder.create().texOffs(64, 0).addBox(-3F, -1F, -3F, 6F, 3F, 6F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handLPalm = lowerArmL.addOrReplaceChild("hand_L_palm",
                CubeListBuilder.create().texOffs(64, 0).addBox(-2.5F, 0F, -1.5F, 5F, 6F, 3.5F),
                PartPose.offset(0F, 20F, 0F));
        handLPalm.addOrReplaceChild("hand_L_fingers",
                CubeListBuilder.create().texOffs(64, 0).addBox(-2F, 0F, -1F, 4F, 4F, 2.5F),
                PartPose.offset(0F, 6F, 0F));

        // === PRIMARY ARMS R — UV region: (96,0) 32×64 ===
        PartDefinition upperArmR = torsoUpper.addOrReplaceChild("upper_arm_R",
                CubeListBuilder.create().texOffs(96, 0).addBox(-3F, 0F, -3F, 6F, 20F, 6F),
                PartPose.offsetAndRotation(-8F, -20F, 0F, 0F, 0F, 0F));
        upperArmR.addOrReplaceChild("shoulder_cap_R",
                CubeListBuilder.create().texOffs(96, 0).addBox(-3.5F, -2F, -3.5F, 7F, 4F, 7F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition lowerArmR = upperArmR.addOrReplaceChild("lower_arm_R",
                CubeListBuilder.create().texOffs(96, 0).addBox(-2.5F, 0F, -2.5F, 5F, 20F, 5F),
                PartPose.offset(0F, 20F, 0F));
        lowerArmR.addOrReplaceChild("elbow_cap_R",
                CubeListBuilder.create().texOffs(96, 0).addBox(-3F, -1F, -3F, 6F, 3F, 6F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handRPalm = lowerArmR.addOrReplaceChild("hand_R_palm",
                CubeListBuilder.create().texOffs(96, 0).addBox(-2.5F, 0F, -1.5F, 5F, 6F, 3.5F),
                PartPose.offset(0F, 20F, 0F));
        handRPalm.addOrReplaceChild("hand_R_fingers",
                CubeListBuilder.create().texOffs(96, 0).addBox(-2F, 0F, -1F, 4F, 4F, 2.5F),
                PartPose.offset(0F, 6F, 0F));

        // === SECONDARY ARMS L — UV region: (64,0) shared with primary L ===
        PartDefinition lowerArmL2 = torsoUpper.addOrReplaceChild("lower_arm_L2",
                CubeListBuilder.create().texOffs(64, 26).addBox(-2F, 0F, -2F, 4F, 16F, 4F),
                PartPose.offsetAndRotation(6F, -8F, 0F, 0F, 0F, 0F));
        lowerArmL2.addOrReplaceChild("elbow_cap_L2",
                CubeListBuilder.create().texOffs(64, 26).addBox(-2.5F, -1F, -2.5F, 5F, 2F, 5F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handL2Palm = lowerArmL2.addOrReplaceChild("hand_L2_palm",
                CubeListBuilder.create().texOffs(64, 26).addBox(-2F, 0F, -1.5F, 4F, 5F, 3F),
                PartPose.offset(0F, 16F, 0F));
        handL2Palm.addOrReplaceChild("hand_L2_fingers",
                CubeListBuilder.create().texOffs(64, 26).addBox(-1.5F, 0F, -1F, 3F, 3F, 2F),
                PartPose.offset(0F, 5F, 0F));

        // === SECONDARY ARMS R — UV region: (96,0) shared with primary R ===
        PartDefinition lowerArmR2 = torsoUpper.addOrReplaceChild("lower_arm_R2",
                CubeListBuilder.create().texOffs(96, 26).addBox(-2F, 0F, -2F, 4F, 16F, 4F),
                PartPose.offsetAndRotation(-6F, -8F, 0F, 0F, 0F, 0F));
        lowerArmR2.addOrReplaceChild("elbow_cap_R2",
                CubeListBuilder.create().texOffs(96, 26).addBox(-2.5F, -1F, -2.5F, 5F, 2F, 5F),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition handR2Palm = lowerArmR2.addOrReplaceChild("hand_R2_palm",
                CubeListBuilder.create().texOffs(96, 26).addBox(-2F, 0F, -1.5F, 4F, 5F, 3F),
                PartPose.offset(0F, 16F, 0F));
        handR2Palm.addOrReplaceChild("hand_R2_fingers",
                CubeListBuilder.create().texOffs(96, 26).addBox(-1.5F, 0F, -1F, 3F, 3F, 2F),
                PartPose.offset(0F, 5F, 0F));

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

            // Knees buckle first (fast), then torso topples forward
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
            neckColumn.xRot = 15F * deg * torsoFall;

            // Arms go completely limp with gravity
            upperArmL.xRot = 40F * deg * d;
            upperArmL.zRot = 15F * deg * d;
            upperArmR.xRot = 40F * deg * d;
            upperArmR.zRot = -15F * deg * d;
            lowerArmL.xRot = 25F * deg * d;
            lowerArmR.xRot = 25F * deg * d;
            handLPalm.xRot = 20F * deg * d;
            handRPalm.xRot = 20F * deg * d;

            // Secondary arms also collapse
            lowerArmL2.xRot = 30F * deg * d;
            lowerArmL2.zRot = 10F * deg * d;
            lowerArmR2.xRot = 30F * deg * d;
            lowerArmR2.zRot = -10F * deg * d;

            // Ribs collapse in a cascading wave from top to bottom
            for (int i = 0; i < 6; i++) {
                float ribDelay = i * 0.08F;
                float ribP = easeOutCubic(Mth.clamp((raw - 0.2F - ribDelay) / 0.4F, 0F, 1F));
                float collapse = -20F * deg * ribP;
                switch (i) {
                    case 0 -> { ribL0.zRot = collapse; ribR0.zRot = -collapse; }
                    case 1 -> { ribL1.zRot = collapse * 0.9F; ribR1.zRot = -collapse * 0.9F; }
                    case 2 -> { ribL2.zRot = collapse * 0.8F; ribR2.zRot = -collapse * 0.8F; }
                    case 3 -> { ribL3.zRot = collapse * 0.7F; ribR3.zRot = -collapse * 0.7F; }
                    case 4 -> { ribL4.zRot = collapse * 0.6F; ribR4.zRot = -collapse * 0.6F; }
                    case 5 -> { ribL5.zRot = collapse * 0.5F; ribR5.zRot = -collapse * 0.5F; }
                }
            }

            // Jaw drops open in final gasp
            jaw.xRot = 50F * deg * headDroop;
            skullMain.xRot = 30F * deg * headDroop;
            skullMain.zRot = 8F * deg * headDroop;

            // Void emitters dim (scale down)
            float voidDim = 1F - d;
            voidEmitterShoulderL.xScale = voidDim;
            voidEmitterShoulderR.xScale = voidDim;
            voidEmitterSpineBase.xScale = voidDim;
            chestCoreGlow.xScale = voidDim;

            return;
        }

        // ================================================================
        // STUN — visible disorientation, NOT a freeze frame
        // ================================================================
        if (stunned) {
            // Erratic head wobble: multifrequency sin×cos (Procedurals tremor pattern)
            float stunTremor = (Mth.sin(age * 2.3F) * Mth.cos(age * 3.1F)) * 8F * deg;
            float stunTremor2 = (Mth.cos(age * 1.9F) * Mth.sin(age * 2.7F)) * 5F * deg;
            skullMain.xRot = stunTremor;
            skullMain.zRot = stunTremor2;
            skullMain.yRot = Mth.sin(age * 1.1F) * 6F * deg;

            // Legs tremble trying to stay upright
            float legShake = Mth.sin(age * 4.0F) * 3F * deg * Mth.cos(age * 1.3F);
            upperLegL.xRot = legShake;
            upperLegR.xRot = -legShake * 0.8F;
            lowerLegL.xRot = -legShake * 0.5F;
            lowerLegR.xRot = legShake * 0.4F;

            // Body sways side to side, losing balance
            float bodySway = Mth.sin(age * 0.7F) * 5F * deg;
            torsoUpper.zRot = bodySway;
            torsoLower.zRot = bodySway * 0.6F;

            // Arms hang limp and swing passively with the sway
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

            // Jaw hangs open slackly
            jaw.xRot = 12F * deg + Mth.sin(age * 1.5F) * 3F * deg;

            // Face slits flicker
            faceSlitL.zRot = Mth.sin(age * 5F) * 4F * deg;
            faceSlitR.zRot = -Mth.sin(age * 5F) * 4F * deg;

            return;
        }

        // ================================================================
        // SHARED PROCEDURAL PRIMITIVES
        // ================================================================

        // --- Dual-frequency breathing (Procedurals pattern: sin*0.6 + sin*0.3) ---
        float breathFreq1 = enraged ? 0.14F : 0.08F;
        float breathFreq2 = enraged ? 0.21F : 0.13F;
        float breathAmp = enraged ? 0.06F : 0.035F;
        float breath = (Mth.sin(age * breathFreq1) * 0.6F + Mth.sin(age * breathFreq2) * 0.3F) * breathAmp;

        // --- Multifrequency tremor (Procedurals pattern: sin×cos irregular) ---
        float tremorBase = enraged ? 2.5F : 0.8F;
        float tremor = (Mth.sin(age * 1.7F) * Mth.cos(age * 2.3F)) * tremorBase * deg;
        float tremor2 = (Mth.cos(age * 1.9F) * Mth.sin(age * 2.7F)) * tremorBase * 0.7F * deg;

        // --- Erratic head twitch + drift (Procedurals pattern) ---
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
        torsoUpper.y = -breath * 2F; // chest rises physically
        torsoLower.yScale = 1.0F + breath * 0.4F;

        // Rib wave: each rib pair oscillates with a phase offset (wave propagation)
        float ribBaseSpeed = enraged ? 0.14F : 0.07F;
        for (int i = 0; i < 6; i++) {
            float phaseOff = i * 0.35F;
            float ribOsc = (Mth.sin(age * ribBaseSpeed + phaseOff) * 0.6F
                          + Mth.sin(age * ribBaseSpeed * 1.7F + phaseOff) * 0.3F) * 3F * deg;
            float amp = 1F - i * 0.1F; // upper ribs move more
            switch (i) {
                case 0 -> { ribL0.zRot = ribOsc * amp; ribR0.zRot = -ribOsc * amp; }
                case 1 -> { ribL1.zRot = ribOsc * amp; ribR1.zRot = -ribOsc * amp; }
                case 2 -> { ribL2.zRot = ribOsc * amp; ribR2.zRot = -ribOsc * amp; }
                case 3 -> { ribL3.zRot = ribOsc * amp; ribR3.zRot = -ribOsc * amp; }
                case 4 -> { ribL4.zRot = ribOsc * amp; ribR4.zRot = -ribOsc * amp; }
                case 5 -> { ribL5.zRot = ribOsc * amp; ribR5.zRot = -ribOsc * amp; }
            }
        }

        // Idle arm sway with gravity feel (dual-freq for organic motion)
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

        // Secondary arms: gentle independent sway
        lowerArmL2.zRot = (Mth.sin(age * 0.05F + 2F) * 0.6F + Mth.sin(age * 0.08F) * 0.3F) * 3F * deg;
        lowerArmR2.zRot = -(Mth.sin(age * 0.05F + 3F) * 0.6F + Mth.sin(age * 0.08F + 1F) * 0.3F) * 3F * deg;
        lowerArmL2.xRot = Mth.sin(age * 0.03F + 1F) * 2F * deg;
        lowerArmR2.xRot = Mth.sin(age * 0.03F + 2F) * 2F * deg;

        // Head: player look + erratic procedural overlay
        skullMain.yRot = Mth.clamp(netHeadYaw, -45F, 45F) * deg + headTwitch + headDrift;
        skullMain.xRot = Mth.clamp(headPitch, -30F, 30F) * deg + tremor * 0.3F;
        skullMain.zRot = tremor2 * 0.2F;

        // Neck column follows head subtly
        neckColumn.xRot = tremor * 0.15F;
        neckColumn.yRot = headDrift * 0.3F;

        // Jaw: slight idle breathing movement
        jaw.xRot = (5F + Mth.sin(age * 0.06F) * 2F) * deg;

        // Face slits: subtle pulse
        faceSlitL.zRot = Mth.sin(age * 0.09F) * 2F * deg;
        faceSlitR.zRot = -Mth.sin(age * 0.09F) * 2F * deg;

        // Void emitters: slow pulsing rotation
        float voidPulse = Mth.sin(age * 0.06F) * 0.1F;
        voidEmitterShoulderL.yRot = age * 0.02F;
        voidEmitterShoulderR.yRot = -age * 0.02F;
        voidEmitterShoulderL.xScale = 1F + voidPulse;
        voidEmitterShoulderR.xScale = 1F + voidPulse;
        voidEmitterSpineBase.yRot = age * 0.015F;
        voidEmitterSpineBase.xScale = 1F + voidPulse * 0.7F;
        chestCoreGlow.xScale = 1F + breath * 2F;

        // ================================================================
        // WALK — heavy momentum, weight transfer, ground contact
        // ================================================================
        if (limbSwingAmount > 0.04F) {
            float amt = Mth.clamp(limbSwingAmount, 0F, 1F);
            float ws = limbSwing;

            // Legs: distinct stance/swing phases with knee bend
            float legL = Mth.sin(ws) * 30F * deg * amt;
            float legR = Mth.sin(ws + Mth.PI) * 30F * deg * amt;

            upperLegL.xRot = legL;
            upperLegR.xRot = legR;

            // Knee bends more during swing phase (when leg goes back)
            float kneeL = Mth.clamp(-Mth.sin(ws), 0F, 1F) * 35F * deg * amt;
            float kneeR = Mth.clamp(-Mth.sin(ws + Mth.PI), 0F, 1F) * 35F * deg * amt;
            lowerLegL.xRot = -kneeL;
            lowerLegR.xRot = -kneeR;

            // Feet: dorsiflexion during swing, plantarflexion at push-off
            footL.xRot = Mth.sin(ws + 0.5F) * 15F * deg * amt;
            footR.xRot = Mth.sin(ws + Mth.PI + 0.5F) * 15F * deg * amt;
            toeL.xRot = Mth.clamp(Mth.sin(ws) * 10F, 0F, 10F) * deg * amt;
            toeR.xRot = Mth.clamp(Mth.sin(ws + Mth.PI) * 10F, 0F, 10F) * deg * amt;

            // Torso leans into movement direction with delay (momentum)
            float torsoLean = Mth.sin(ws) * 4F * deg * amt;
            float torsoSway = Mth.cos(ws) * 3F * deg * amt;
            torsoUpper.xRot += torsoLean;
            torsoUpper.zRot += torsoSway;
            torsoLower.xRot += torsoLean * 0.5F;
            torsoLower.zRot += torsoSway * 0.6F;

            // Hip drop: weight shifts side to side
            torsoLower.yRot = Mth.sin(ws) * 2F * deg * amt;

            // Opposite arm swing with elbow bend (disabled arms excluded)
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

            // Secondary arms swing with less amplitude, offset phase
            lowerArmL2.xRot += Mth.sin(ws + Mth.PI + 0.5F) * 12F * deg * amt;
            lowerArmR2.xRot += Mth.sin(ws + 0.5F) * 12F * deg * amt;

            // Head bobs slightly with gait
            skullMain.xRot += Mth.sin(ws * 2F) * 1.5F * deg * amt;
        }

        // ================================================================
        // ATTACKS — 3-phase: anticipation → strike → recovery
        // ================================================================
        if (attackState != HollowWardenEntity.ATK_NONE) {
            switch (attackState) {
                case HollowWardenEntity.ATK_GRASP, HollowWardenEntity.ATK_RENDING_GRASP -> {
                    // Duration ~30 ticks. Windup pulls arms back, strike lunges forward
                    float dur = 30F;
                    float p = (age % dur) / dur;
                    float windup, strike, recover;
                    if (p < 0.35F) {
                        // ANTICIPATION: pull back, tense
                        float t = easeInOutQuad(p / 0.35F);
                        windup = t;
                        strike = 0F;
                        recover = 0F;
                    } else if (p < 0.55F) {
                        // STRIKE: fast forward lunge
                        float t = easeOutCubic((p - 0.35F) / 0.2F);
                        windup = 1F - t;
                        strike = t;
                        recover = 0F;
                    } else {
                        // RECOVERY: settle back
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
                        handLFingers.xRot = -20F * deg * strike; // fingers curl on grab
                    }
                    if (!rightArmDisabled) {
                        upperArmR.xRot = armReach;
                        upperArmR.zRot = -armSpread;
                        lowerArmR.xRot = armReach * 0.6F;
                        handRPalm.xRot = armReach * 0.3F;
                        handRFingers.xRot = -20F * deg * strike;
                    }
                    torsoUpper.xRot += bodyLunge;
                    torsoUpper.yRot = Mth.sin(p * Mth.PI * 2F) * 5F * deg;

                    // Rending variant: wider spread, deeper reach
                    if (attackState == HollowWardenEntity.ATK_RENDING_GRASP) {
                        if (!leftArmDisabled) upperArmL.zRot += 10F * deg * strike;
                        if (!rightArmDisabled) upperArmR.zRot -= 10F * deg * strike;
                    }
                }

                case HollowWardenEntity.ATK_LAMENT, HollowWardenEntity.ATK_SHATTER_LAMENT -> {
                    // Duration ~40 ticks. Raises up, screams, shockwave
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

                    // Body arches back during raise, snaps forward at peak
                    torsoUpper.xRot = -20F * deg * raise + 10F * deg * peak;
                    neckColumn.xRot = -10F * deg * raise + 5F * deg * peak;

                    // Jaw opens wide at peak scream
                    jaw.xRot = (10F + 35F * peak) * deg;

                    // Arms spread outward dramatically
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

                    // Ribs expand at peak
                    float ribFlare = 8F * deg * peak;
                    ribL0.zRot += ribFlare; ribR0.zRot -= ribFlare;
                    ribL1.zRot += ribFlare; ribR1.zRot -= ribFlare;
                    ribL2.zRot += ribFlare * 0.8F; ribR2.zRot -= ribFlare * 0.8F;

                    // Face slits widen at peak
                    faceSlitL.zRot = 8F * deg * peak;
                    faceSlitR.zRot = -8F * deg * peak;

                    // Shatter variant: more violent, extra tremor at peak
                    if (attackState == HollowWardenEntity.ATK_SHATTER_LAMENT) {
                        float shatterTremor = (Mth.sin(age * 3.0F) * Mth.cos(age * 4.1F)) * 5F * deg * peak;
                        torsoUpper.zRot += shatterTremor;
                        skullMain.zRot += shatterTremor * 0.5F;
                    }
                }

                case HollowWardenEntity.ATK_GAZE, HollowWardenEntity.ATK_UNMAKING_GAZE -> {
                    // Duration ~25 ticks. Head focuses, beam charges, release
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

                    // Head tilts down to aim, locks steady during beam
                    skullMain.xRot += -15F * deg * focus + 5F * deg * beam;
                    neckColumn.xRot = -8F * deg * focus;

                    // Face slits narrow during focus, flare during beam
                    faceSlitL.zRot = -3F * deg * focus + 10F * deg * beam;
                    faceSlitR.zRot = 3F * deg * focus - 10F * deg * beam;

                    // Jaw tightens then opens at beam release
                    jaw.xRot = (3F * focus + 12F * beam) * deg;

                    // Body braces: slight crouch
                    torsoUpper.xRot += 5F * deg * focus;
                    upperLegL.xRot += -5F * deg * focus;
                    upperLegR.xRot += -5F * deg * focus;

                    // Unmaking variant: violent tremor during beam
                    if (attackState == HollowWardenEntity.ATK_UNMAKING_GAZE) {
                        float gazeTremor = (Mth.sin(age * 4.0F) * Mth.cos(age * 3.3F)) * 4F * deg * beam;
                        skullMain.zRot += gazeTremor;
                        torsoUpper.zRot += gazeTremor * 0.4F;
                    }
                }

                case HollowWardenEntity.ATK_PILLAR_SMASH -> {
                    // Duration ~35 ticks. Massive overhead slam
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

                    // Arms raise high then crash down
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

                    // Body follows: arch back on raise, lunge forward on slam, recoil back
                    torsoUpper.xRot = -15F * deg * raiseUp + 20F * deg * slamDown - 8F * deg * recoil;
                    torsoLower.xRot = 5F * deg * slamDown - 3F * deg * recoil;

                    // Legs brace on impact
                    upperLegL.xRot = -10F * deg * slamDown;
                    upperLegR.xRot = -10F * deg * slamDown;
                    lowerLegL.xRot = 8F * deg * slamDown;
                    lowerLegR.xRot = 8F * deg * slamDown;

                    // Impact tremor at moment of slam
                    if (slamDown > 0.8F) {
                        float impactShake = (Mth.sin(age * 5F) * Mth.cos(age * 7F)) * 3F * deg;
                        torsoUpper.zRot += impactShake;
                        torsoLower.zRot += impactShake * 0.5F;
                    }
                }

                case HollowWardenEntity.ATK_ECHO_STEP, HollowWardenEntity.ATK_COLLAPSE_STEP -> {
                    // Duration ~20 ticks. Crouch, vanish, reappear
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

                    // Deep crouch
                    torsoUpper.xRot = 15F * deg * crouch;
                    torsoLower.yScale = 1F - 0.15F * crouch;
                    upperLegL.xRot = -25F * deg * crouch;
                    upperLegR.xRot = -25F * deg * crouch;
                    lowerLegL.xRot = 30F * deg * crouch;
                    lowerLegR.xRot = 30F * deg * crouch;

                    // Arms tuck in during crouch
                    if (!leftArmDisabled) {
                        upperArmL.xRot = 20F * deg * crouch;
                        lowerArmL.xRot = 25F * deg * crouch;
                    }
                    if (!rightArmDisabled) {
                        upperArmR.xRot = 20F * deg * crouch;
                        lowerArmR.xRot = 25F * deg * crouch;
                    }

                    // Collapse step variant: heavier crouch, ground crack tremor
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

            // Violent multifrequency tremor across entire body
            float transTremor = (Mth.sin(age * 2.5F) * Mth.cos(age * 3.7F)) * 8F * deg * intensity;
            float transTremor2 = (Mth.cos(age * 2.1F) * Mth.sin(age * 4.3F)) * 5F * deg * intensity;
            torsoUpper.xRot += transTremor;
            torsoUpper.zRot += transTremor2;
            torsoLower.zRot += transTremor * 0.5F;
            skullMain.xRot += transTremor * 0.6F;
            skullMain.zRot += transTremor2 * 0.4F;

            // Ribs expand to maximum in a wave
            float ribExpand = 15F * deg * intensity;
            for (int i = 0; i < 6; i++) {
                float wave = Mth.sin(age * 0.3F + i * 0.5F) * 3F * deg * intensity;
                float expand = ribExpand + wave;
                switch (i) {
                    case 0 -> { ribL0.zRot = expand; ribR0.zRot = -expand; }
                    case 1 -> { ribL1.zRot = expand * 0.95F; ribR1.zRot = -expand * 0.95F; }
                    case 2 -> { ribL2.zRot = expand * 0.9F; ribR2.zRot = -expand * 0.9F; }
                    case 3 -> { ribL3.zRot = expand * 0.85F; ribR3.zRot = -expand * 0.85F; }
                    case 4 -> { ribL4.zRot = expand * 0.8F; ribR4.zRot = -expand * 0.8F; }
                    case 5 -> { ribL5.zRot = expand * 0.75F; ribR5.zRot = -expand * 0.75F; }
                }
            }

            // Jaw opens in a scream
            jaw.xRot = (15F + 30F * intensity) * deg;

            // Arms extend outward violently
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

            // Void emitters spin faster and pulse
            float voidSpin = age * 0.3F * intensity;
            voidEmitterShoulderL.yRot = voidSpin;
            voidEmitterShoulderR.yRot = -voidSpin;
            voidEmitterSpineBase.yRot = voidSpin * 0.7F;
            float voidScale = 1F + 0.4F * intensity + Mth.sin(age * 0.5F) * 0.15F * intensity;
            voidEmitterShoulderL.xScale = voidScale;
            voidEmitterShoulderR.xScale = voidScale;
            voidEmitterSpineBase.xScale = voidScale * 0.9F;

            // Face slits flare
            faceSlitL.zRot = 12F * deg * intensity;
            faceSlitR.zRot = -12F * deg * intensity;

            // Chest core pulses intensely
            chestCoreGlow.xScale = 1F + 0.3F * intensity + Mth.sin(age * 0.8F) * 0.15F * intensity;
        }

        // ================================================================
        // PHASE 2 POSTURE — aggressive, open, menacing
        // ================================================================
        if (phase == HollowWardenEntity.PHASE_2 && !transitioning) {
            // More forward-leaning aggressive posture
            torsoUpper.xRot += -7F * deg;
            neckColumn.xRot += -3F * deg;

            // Arms spread wider, ready to grab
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

            // Void emitters spin faster in phase 2
            float voidSpinSpeed = enraged ? 0.28F : 0.1F;
            float voidSpin = age * voidSpinSpeed;
            if (!leftArmDisabled) lowerArmL2.yRot = voidSpin;
            if (!rightArmDisabled) lowerArmR2.yRot = -voidSpin;

            // Jaw more open in phase 2
            float jawOpen = enraged ? 22F : 14F;
            jaw.xRot = (jawOpen + Mth.sin(age * 0.08F) * 3F) * deg;

            // Face slits wider
            faceSlitL.zRot += 4F * deg;
            faceSlitR.zRot += -4F * deg;
        }

        // ================================================================
        // ENRAGE — contained fury, irregular tremors, panting
        // ================================================================
        if (enraged && !transitioning && !stunned) {
            // Fast panting breath overlay
            float pant = Mth.sin(age * 0.25F) * 0.03F;
            torsoUpper.yScale += pant;

            // Irregular multifrequency tremor (NOT a simple sin)
            float enrageT1 = (Mth.sin(age * 1.3F) * Mth.cos(age * 2.1F)) * 3F * deg;
            float enrageT2 = (Mth.cos(age * 1.7F) * Mth.sin(age * 2.9F)) * 2F * deg;
            torsoUpper.xRot += enrageT1;
            torsoUpper.zRot += enrageT2;
            skullMain.xRot += enrageT1 * 0.4F;
            skullMain.zRot += enrageT2 * 0.3F;

            // Arms tense and tremble
            if (!leftArmDisabled) {
                upperArmL.zRot += enrageT1;
                upperArmL.xRot += enrageT2 * 0.5F;
            }
            if (!rightArmDisabled) {
                upperArmR.zRot -= enrageT1;
                upperArmR.xRot += enrageT2 * 0.5F;
            }

            // Jaw trembles
            jaw.xRot += (Mth.sin(age * 3.5F) * Mth.cos(age * 2.3F)) * 3F * deg;

            // Face slits pulse rapidly
            faceSlitL.zRot += Mth.sin(age * 2.0F) * 4F * deg;
            faceSlitR.zRot -= Mth.sin(age * 2.0F) * 4F * deg;

            // Lower aggressive crouch
            torsoUpper.xRot += 3F * deg;
            upperLegL.xRot += -3F * deg;
            upperLegR.xRot += -3F * deg;
        }

        // ================================================================
        // DISABLED ARM LIMP POSE — dead weight with passive physics
        // Applied LAST to override all other animation layers
        // ================================================================
        if (leftArmDisabled) {
            // Gravity-based limp: arms hang down with passive sway from body movement
            float limpSway = (Mth.sin(age * 0.06F) * 0.6F + Mth.sin(age * 0.09F) * 0.3F) * 5F * deg;
            float limpBob = Mth.sin(age * 0.04F) * 2F * deg;

            upperArmL.xRot = 35F * deg + limpBob;
            upperArmL.zRot = limpSway;
            upperArmL.yRot = 0F;
            lowerArmL.xRot = 15F * deg + limpBob * 0.7F;
            lowerArmL.zRot = limpSway * 0.6F;
            handLPalm.xRot = 10F * deg + limpBob * 0.5F;
            handLFingers.xRot = 5F * deg;

            // Secondary arm also hangs limp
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
            handRFingers.xRot = 5F * deg;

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