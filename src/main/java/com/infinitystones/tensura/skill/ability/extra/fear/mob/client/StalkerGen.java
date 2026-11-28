package com.infinitystones.tensura.skill.ability.extra.fear.mob.client;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

final class StalkerGen {
 static final ModelLayerLocation LAYER = new ModelLayerLocation(InfinityStones.id("fear_stalker"), "main");
 static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition trunk = root.addOrReplaceChild("trunk", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -14.0F, -3.0F, 6F, 16F, 6F).texOffs(118, 22).addBox(-3.5F, -12F, -3.4F, 2F, 5F, 1F).texOffs(4, 31).addBox(1F, -6F, -3.3F, 2F, 3F, 1F).texOffs(26, 31).addBox(3.2F, -14F, -1F, 2F, 1F, 1F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.2F, 0F, 0F));
        PartDefinition bark1 = trunk.addOrReplaceChild("bark1", CubeListBuilder.create().texOffs(92, 0).addBox(-3.5F, -12.0F, -3.5F, 7F, 2F, 7F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bark2 = trunk.addOrReplaceChild("bark2", CubeListBuilder.create().texOffs(0, 22).addBox(-3.5F, -8.0F, -3.5F, 7F, 2F, 7F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition head = trunk.addOrReplaceChild("head", CubeListBuilder.create().texOffs(56, 0).addBox(-2.5F, -5.0F, -2.5F, 5F, 5F, 5F).texOffs(44, 22).addBox(-3F, -5.5F, -2F, 6F, 2F, 5F).texOffs(102, 22).addBox(-3.2F, -3F, 0F, 1F, 3F, 3F).texOffs(110, 22).addBox(2.2F, -3F, 0F, 1F, 3F, 3F), PartPose.offsetAndRotation(0.0F, -14.0F, 0.0F, -0.1F, 0F, 0.3F));
        PartDefinition branchL1 = trunk.addOrReplaceChild("branchL1", CubeListBuilder.create().texOffs(76, 0).addBox(-1.0F, 0.0F, -1.0F, 2F, 8F, 2F), PartPose.offsetAndRotation(4.0F, -10.0F, 0.0F, -0.6F, 0F, 1.0F));
        PartDefinition branchL2 = branchL1.addOrReplaceChild("branchL2", CubeListBuilder.create().texOffs(28, 22).addBox(-1.0F, 0.0F, -1.0F, 2F, 7F, 2F).texOffs(10, 31).addBox(-1F, 6F, -1F, 1F, 3F, 1F).texOffs(124, 22).addBox(0.5F, 6F, 0F, 1F, 4F, 1F).texOffs(14, 31).addBox(-0.5F, 5F, -1.5F, 1F, 3F, 1F), PartPose.offsetAndRotation(0.0F, 8.0F, 0.0F, -0.6F, 0F, 0.4F));
        PartDefinition branchR1 = trunk.addOrReplaceChild("branchR1", CubeListBuilder.create().texOffs(84, 0).addBox(-1.0F, 0.0F, -1.0F, 2F, 8F, 2F), PartPose.offsetAndRotation(-4.0F, -10.0F, 0.0F, -0.6F, 0F, -1.0F));
        PartDefinition branchR2 = branchR1.addOrReplaceChild("branchR2", CubeListBuilder.create().texOffs(36, 22).addBox(-1.0F, 0.0F, -1.0F, 2F, 7F, 2F).texOffs(18, 31).addBox(-1F, 6F, -1F, 1F, 3F, 1F).texOffs(0, 31).addBox(0.5F, 6F, 0F, 1F, 4F, 1F).texOffs(22, 31).addBox(-0.5F, 5F, -1.5F, 1F, 3F, 1F), PartPose.offsetAndRotation(0.0F, 8.0F, 0.0F, -0.6F, 0F, -0.4F));
        PartDefinition legL = root.addOrReplaceChild("legL", CubeListBuilder.create().texOffs(24, 0).addBox(-2.0F, 0.0F, -2.0F, 4F, 10F, 4F), PartPose.offsetAndRotation(2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition footL = legL.addOrReplaceChild("footL", CubeListBuilder.create().texOffs(66, 22).addBox(-2.0F, 0.0F, -3.0F, 4F, 2F, 5F), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legR = root.addOrReplaceChild("legR", CubeListBuilder.create().texOffs(40, 0).addBox(-2.0F, 0.0F, -2.0F, 4F, 10F, 4F), PartPose.offsetAndRotation(-2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition footR = legR.addOrReplaceChild("footR", CubeListBuilder.create().texOffs(84, 22).addBox(-2.0F, 0.0F, -3.0F, 4F, 2F, 5F), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 64);
 }
 static final String[] BONES = {"trunk", "trunk/bark1", "trunk/bark2", "trunk/head", "trunk/branchL1", "trunk/branchL1/branchL2", "trunk/branchR1", "trunk/branchR1/branchR2", "legL", "legL/footL", "legR", "legR/footR"};
 static final String[] CLIPS = {
 "idle;60;1;0;4\ntrunk;0,2,0,0,0,0,0,0;30,2,0,0,0,0,0,3;60,2,0,0,0,0,0,0\nhead;0,-4,0,0,0,0,0,0;60,-4,0,0,0,0,0,0\nbranchL1;0,3,0,5,0,0,0,0;60,3,0,5,0,0,0,0\nbranchR1;0,3,0,-5,0,0,0,0;60,3,0,-5,0,0,0,0",
 "walk;20;1;7;3\ntrunk;0,0,-3,0,0,0,0,0;10,0,3,0,0,0,0,7;20,0,-3,0,0,0,0,0\nhead;0,-5,-5,2,0,0,0,0;10,-5,5,-2,0,0,0,7;20,-5,-5,2,0,0,0,0\nbranchL1;0,-14,0,4,0,0,0,0;10,14,0,-4,0,0,0,7;20,-14,0,4,0,0,0,0\nbranchR1;0,14,0,-4,0,0,0,0;10,-14,0,4,0,0,0,7;20,14,0,-4,0,0,0,0\nlegL;0,-18,0,0,0,0,0,0;10,18,0,0,0,0,0,7;20,-18,0,0,0,0,0,0\nlegR;0,18,0,0,0,0,0,0;10,-18,0,0,0,0,0,7;20,18,0,0,0,0,0,0",
 "scream;40;0;0;2\ntrunk;0,2,0,0,0,0,0,0;10,-10,0,0,0,0,0,7;30,-10,0,0,0,0,0,0;40,2,0,0,0,0,0,0\nhead;0,-4,0,0,0,0,0,0;10,-16,0,0,0,0,0,7;30,-16,0,0,0,0,0,0;40,-4,0,0,0,0,0,0\nbranchL1;0,3,0,5,0,0,0,0;10,-35,0,18,0,0,0,7;30,-35,0,18,0,0,0,0;40,3,0,5,0,0,0,0\nbranchR1;0,3,0,-5,0,0,0,0;10,-35,0,-18,0,0,0,7;30,-35,0,-18,0,0,0,0;40,3,0,-5,0,0,0,0",
 "attack;28;0;0;2\ntrunk;0,2,0,0,0,0,0,0;8,8,0,0,0,0,0,7;20,8,0,0,0,0,0,0;28,2,0,0,0,0,0,0\nhead;0,-4,0,0,0,0,0,0;8,10,0,0,0,0,0,7;20,10,0,0,0,0,0,0;28,-4,0,0,0,0,0,0\nbranchL1;0,3,0,5,0,0,0,0;8,-50,0,-8,0,0,0,7;20,-50,0,-8,0,0,0,0;28,3,0,5,0,0,0,0\nbranchR1;0,3,0,-5,0,0,0,0;8,-50,0,8,0,0,0,7;20,-50,0,8,0,0,0,0;28,3,0,-5,0,0,0,0",
 "vanish;24;0;0;2\ntrunk;0,0,0,0,0,0,0,0;12,18,0,0,0,-5,0,5;24,28,0,0,0,-7,0,0\nhead;0,-4,0,0,0,0,0,0;12,-18,0,0,0,0,0,5;24,-23,0,0,0,0,0,0\nbranchL1;0,3,0,5,0,0,0,0;12,-45,0,12,0,0,0,5;24,-55,0,18,0,0,0,0\nbranchR1;0,3,0,-5,0,0,0,0;12,-45,0,-12,0,0,0,5;24,-55,0,-18,0,0,0,0",
 "appear;16;0;0;1\ntrunk;0,18,0,0,0,-5,0,0;8,-3,0,0,0,1,0,7;16,0,0,0,0,0,0,0\nhead;0,-18,0,0,0,0,0,0;8,5,0,0,0,0,0,7;16,-4,0,0,0,0,0,0\nbranchL1;0,-45,0,12,0,0,0,0;8,7,0,7,0,0,0,7;16,3,0,5,0,0,0,0\nbranchR1;0,-45,0,-12,0,0,0,0;8,7,0,-7,0,0,0,7;16,3,0,-5,0,0,0,0"
 };
 static final String[] HALOS = {"2,0,-4,-3,5,100,200,100,0.7,0.08"};
 static final int HEAD = 3;
 static final float LOOK_YAW = 45F, LOOK_PITCH = 30F, SCALE = 1.1F, SHADOW = 0.9F;
}