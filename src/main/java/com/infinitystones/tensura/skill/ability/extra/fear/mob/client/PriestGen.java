package com.infinitystones.tensura.skill.ability.extra.fear.mob.client;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

final class PriestGen {
 static final ModelLayerLocation LAYER = new ModelLayerLocation(InfinityStones.id("fear_priest"), "main");
 static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hips = root.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(0, 21).addBox(-3.5F, -2.0F, -2.5F, 7F, 5F, 5F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition robe = hips.addOrReplaceChild("robe", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, 0.0F, -3.5F, 9F, 14F, 7F).texOffs(56, 31).addBox(-5F, 12F, -4F, 2F, 2F, 1F).texOffs(6, 31).addBox(-1F, 12F, -4.2F, 1F, 3F, 1F).texOffs(62, 31).addBox(3F, 12F, -4F, 2F, 2F, 1F).texOffs(10, 31).addBox(-5F, 12F, 3F, 1F, 3F, 1F).texOffs(68, 31).addBox(2F, 12F, 3.2F, 2F, 2F, 1F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition torso = hips.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -10.0F, -2.5F, 8F, 10F, 5F).texOffs(22, 31).addBox(-4.5F, -8.0F, -3.0F, 9F, 2F, 1F).texOffs(74, 31).addBox(-2F, -10.5F, -2.8F, 4F, 1F, 1F).texOffs(90, 21).addBox(-0.5F, -9F, -3F, 1F, 4F, 1F).texOffs(84, 31).addBox(-1.5F, -8F, -3F, 3F, 1F, 1F), PartPose.offsetAndRotation(0.0F, -2.0F, 0.0F, 0.25F, 0F, 0F));
        PartDefinition hood = torso.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(58, 0).addBox(-3.5F, -6.0F, -3.5F, 7F, 6F, 7F).texOffs(42, 31).addBox(-3.0F, -4.0F, -4.5F, 6F, 2F, 1F).texOffs(62, 21).addBox(-4F, -6.5F, -2F, 8F, 2F, 6F), PartPose.offsetAndRotation(0.0F, -10.0F, 0.0F, 0.15F, 0F, 0.12F));
        PartDefinition face = hood.addOrReplaceChild("face", CubeListBuilder.create().texOffs(24, 21).addBox(-2.5F, -4.0F, -3.0F, 5F, 4F, 6F).texOffs(0, 31).addBox(0.5F, -4F, -3.4F, 2F, 3F, 1F), PartPose.offsetAndRotation(0F, -2F, -1.2F, 0.0F, 0.0F, 0.0F));
        PartDefinition armL = torso.addOrReplaceChild("armL", CubeListBuilder.create().texOffs(86, 0).addBox(-1.5F, 0.0F, -1.5F, 3F, 9F, 3F), PartPose.offsetAndRotation(5.0F, -9.0F, 0.0F, -1.0F, 0F, 0.2F));
        PartDefinition foreL = armL.addOrReplaceChild("foreL", CubeListBuilder.create().texOffs(46, 21).addBox(-1.0F, 0.0F, -1.0F, 2F, 8F, 2F), PartPose.offsetAndRotation(0.0F, 9.0F, 0.0F, -0.5F, 0F, 0F));
        PartDefinition handL = foreL.addOrReplaceChild("handL", CubeListBuilder.create().texOffs(102, 21).addBox(-1.0F, 0.0F, -1.0F, 2F, 2F, 2F).texOffs(14, 31).addBox(-1F, 2F, -1F, 1F, 3F, 1F).texOffs(94, 21).addBox(0F, 2F, 0F, 1F, 4F, 1F).texOffs(110, 21).addBox(-0.5F, 0.5F, -1.6F, 1F, 1F, 3F), PartPose.offsetAndRotation(0.0F, 8.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition armR = torso.addOrReplaceChild("armR", CubeListBuilder.create().texOffs(98, 0).addBox(-1.5F, 0.0F, -1.5F, 3F, 9F, 3F), PartPose.offsetAndRotation(-5.0F, -9.0F, 0.0F, -1.2F, 0F, -0.2F));
        PartDefinition foreR = armR.addOrReplaceChild("foreR", CubeListBuilder.create().texOffs(54, 21).addBox(-1.0F, 0.0F, -1.0F, 2F, 8F, 2F), PartPose.offsetAndRotation(0.0F, 9.0F, 0.0F, -0.3F, 0F, 0F));
        PartDefinition handR = foreR.addOrReplaceChild("handR", CubeListBuilder.create().texOffs(118, 21).addBox(-1.0F, 0.0F, -1.0F, 2F, 2F, 2F).texOffs(18, 31).addBox(-1F, 2F, -1F, 1F, 3F, 1F).texOffs(98, 21).addBox(0F, 2F, 0F, 1F, 4F, 1F), PartPose.offsetAndRotation(0.0F, 8.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 64);
 }
 static final String[] BONES = {"hips", "hips/robe", "hips/torso", "hips/torso/hood", "hips/torso/hood/face", "hips/torso/armL", "hips/torso/armL/foreL", "hips/torso/armL/foreL/handL", "hips/torso/armR", "hips/torso/armR/foreR", "hips/torso/armR/foreR/handR"};
 static final String[] CLIPS = {
 "idle;60;1;0;4\ntorso;0,2,0,0,0,0,0,0;30,2,0,0,0,0,0,3;60,2,0,0,0,0,0,0\nface;0,-4,0,0,0,0,0,0;60,-4,0,0,0,0,0,0\narmL;0,3,0,5,0,0,0,0;60,3,0,5,0,0,0,0\narmR;0,3,0,-5,0,0,0,0;60,3,0,-5,0,0,0,0",
 "walk;20;1;7;3\nhips;0,0,-3,0,0,0,0,0;10,0,3,0,0,0,0,7;20,0,-3,0,0,0,0,0\ntorso;0,3,3,0,0,0,0,0;10,3,-3,0,0,0,0,7;20,3,3,0,0,0,0,0\nface;0,-5,-5,2,0,0,0,0;10,-5,5,-2,0,0,0,7;20,-5,-5,2,0,0,0,0\narmL;0,-16,0,4,0,0,0,0;10,16,0,-4,0,0,0,7;20,-16,0,4,0,0,0,0\narmR;0,16,0,-4,0,0,0,0;10,-16,0,4,0,0,0,7;20,16,0,-4,0,0,0,0",
 "scream;40;0;0;2\ntorso;0,2,0,0,0,0,0,0;10,-10,0,0,0,0,0,7;30,-10,0,0,0,0,0,0;40,2,0,0,0,0,0,0\nface;0,-4,0,0,0,0,0,0;10,-16,0,0,0,0,0,7;30,-16,0,0,0,0,0,0;40,-4,0,0,0,0,0,0\narmL;0,3,0,5,0,0,0,0;10,-35,0,18,0,0,0,7;30,-35,0,18,0,0,0,0;40,3,0,5,0,0,0,0\narmR;0,3,0,-5,0,0,0,0;10,-35,0,-18,0,0,0,7;30,-35,0,-18,0,0,0,0;40,3,0,-5,0,0,0,0",
 "attack;28;0;0;2\ntorso;0,2,0,0,0,0,0,0;8,8,0,0,0,0,0,7;20,8,0,0,0,0,0,0;28,2,0,0,0,0,0,0\nface;0,-4,0,0,0,0,0,0;8,10,0,0,0,0,0,7;20,10,0,0,0,0,0,0;28,-4,0,0,0,0,0,0\narmL;0,3,0,5,0,0,0,0;8,-50,0,-8,0,0,0,7;20,-50,0,-8,0,0,0,0;28,3,0,5,0,0,0,0\narmR;0,3,0,-5,0,0,0,0;8,-50,0,8,0,0,0,7;20,-50,0,8,0,0,0,0;28,3,0,-5,0,0,0,0",
 "vanish;24;0;0;2\nhips;0,0,0,0,0,0,0,0;12,18,0,0,0,-5,0,5;24,28,0,0,0,-7,0,0\ntorso;0,2,0,0,0,0,0,0;12,28,0,0,0,0,0,5;24,33,0,0,0,0,0,0\nface;0,-4,0,0,0,0,0,0;12,-18,0,0,0,0,0,5;24,-23,0,0,0,0,0,0\narmL;0,3,0,5,0,0,0,0;12,-45,0,12,0,0,0,5;24,-55,0,18,0,0,0,0\narmR;0,3,0,-5,0,0,0,0;12,-45,0,-12,0,0,0,5;24,-55,0,-18,0,0,0,0",
 "appear;16;0;0;1\nhips;0,18,0,0,0,-5,0,0;8,-3,0,0,0,1,0,7;16,0,0,0,0,0,0,0\ntorso;0,28,0,0,0,0,0,0;8,-5,0,0,0,0,0,7;16,2,0,0,0,0,0,0\nface;0,-18,0,0,0,0,0,0;8,5,0,0,0,0,0,7;16,-4,0,0,0,0,0,0\narmL;0,-45,0,12,0,0,0,0;8,7,0,7,0,0,0,7;16,3,0,5,0,0,0,0\narmR;0,-45,0,-12,0,0,0,0;8,7,0,-7,0,0,0,7;16,3,0,-5,0,0,0,0"
 };
 static final String[] HALOS = {"3,0,-4,-3,5,220,200,180,0.75,0.08"};
 static final int HEAD = 4;
 static final float LOOK_YAW = 45F, LOOK_PITCH = 30F, SCALE = 1F, SHADOW = 0.8F;
}