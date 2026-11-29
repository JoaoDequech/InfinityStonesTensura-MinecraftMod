package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Blockbench-generated model for the Stellar Crucible machine.
 * Hierarchy: base (static) -> ringOuter (Y spin), ringMiddle (Y inverse), ringInner (Y fast) -> gem (placeholder).
 * Texture atlas: 128x128 pixel art in assets/infinity/textures/block/stellar_crucible/.
 */
public final class StellarCrucibleModel {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(InfinityStones.id("stellar_crucible"), "main");

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // BASE OCTAGONAL (static platform with shaft inputs)
        PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-16F, -2F, -16F, 32F, 4F, 32F)
                .texOffs(0, 36).addBox(-14F, -2.5F, -14F, 28F, 5F, 28F)
                .texOffs(64, 0).addBox(-11F, -1F, -11F, 22F, 2F, 22F)
                .texOffs(64, 24).addBox(-12F, -1.5F, -12F, 24F, 1F, 24F)
                .texOffs(0, 48).addBox(-15F, -1F, -15F, 4F, 1F, 4F)
                .texOffs(0, 48).addBox(11F, -1F, -15F, 4F, 1F, 4F)
                .texOffs(0, 48).addBox(-15F, -1F, 11F, 4F, 1F, 4F)
                .texOffs(0, 48).addBox(11F, -1F, 11F, 4F, 1F, 4F)
                .texOffs(0, 53).addBox(-15.5F, -0.5F, -1F, 1F, 1F, 2F)
                .texOffs(0, 53).addBox(14.5F, -0.5F, -1F, 1F, 1F, 2F)
                .texOffs(0, 53).addBox(-1F, -0.5F, -15.5F, 2F, 1F, 1F)
                .texOffs(0, 53).addBox(-1F, -0.5F, 14.5F, 2F, 1F, 1F)
                .texOffs(0, 53).addBox(-11F, -0.5F, -11F, 1F, 1F, 1F)
                .texOffs(0, 53).addBox(10F, -0.5F, -11F, 1F, 1F, 1F)
                .texOffs(0, 53).addBox(-11F, -0.5F, 10F, 1F, 1F, 1F)
                .texOffs(0, 53).addBox(10F, -0.5F, 10F, 1F, 1F, 1F)
                .texOffs(0, 56).addBox(-18F, -1.5F, -3F, 3F, 3F, 6F)
                .texOffs(0, 56).addBox(15F, -1.5F, -3F, 3F, 3F, 6F)
                .texOffs(0, 56).addBox(-3F, -1.5F, -18F, 6F, 3F, 3F)
                .texOffs(0, 56).addBox(-3F, -1.5F, 15F, 6F, 3F, 3F)
                .texOffs(0, 65).addBox(-17F, -1F, -2F, 1F, 2F, 4F)
                .texOffs(0, 65).addBox(16F, -1F, -2F, 1F, 2F, 4F)
                .texOffs(0, 65).addBox(-2F, -1F, -17F, 4F, 2F, 1F)
                .texOffs(0, 65).addBox(-2F, -1F, 16F, 4F, 2F, 1F),
                PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));

        // OUTER RING (8 segments, Y rotation)
        CubeListBuilder outerBuilder = CubeListBuilder.create();
        outerBuilder.texOffs(0, 72).addBox(-3.0F, -1.5F, -12.0F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(-0.8F, -2.0F, -13.5F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(-0.8F, -2.0F, -10.5F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 72).addBox(6.4F, -1.5F, -10.6F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(9.0F, -2.0F, -10.1F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(6.9F, -2.0F, -8.0F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 72).addBox(12.0F, -1.5F, -3.0F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(13.5F, -2.0F, -0.8F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(10.5F, -2.0F, -0.8F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 72).addBox(10.6F, -1.5F, 6.4F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(10.1F, -2.0F, 9.0F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(8.0F, -2.0F, 6.9F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 72).addBox(3.0F, -1.5F, 12.0F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(0.8F, -2.0F, 13.5F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(0.8F, -2.0F, 10.5F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 72).addBox(-6.4F, -1.5F, 10.6F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(-9.0F, -2.0F, 10.1F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(-6.9F, -2.0F, 8.0F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 72).addBox(-12.0F, -1.5F, 3.0F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(-13.5F, -2.0F, 0.8F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(-10.5F, -2.0F, 0.8F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 72).addBox(-10.6F, -1.5F, -6.4F, 6.0F, 3.0F, 3.0F);
        outerBuilder.texOffs(0, 78).addBox(-10.1F, -2.0F, -9.0F, 1.5F, 4.0F, 1.5F);
        outerBuilder.texOffs(0, 78).addBox(-8.0F, -2.0F, -6.9F, 1.5F, 4.0F, 1.5F);
        base.addOrReplaceChild("ringOuter", outerBuilder,
                PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));

        // MIDDLE RING (6 arms forming cage, Y inverse rotation)
        CubeListBuilder midBuilder = CubeListBuilder.create();
        midBuilder.texOffs(24, 72).addBox(-1.0F, -7.0F, -9.0F, 2.0F, 14.0F, 2.0F);
        midBuilder.texOffs(24, 88).addBox(-1.5F, -7.5F, -9.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 88).addBox(-1.5F, 6.0F, -9.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 93).addBox(-0.5F, -7.2F, -10.0F, 1.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 95).addBox(1.5F, -0.5F, -6.5F, 4.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 72).addBox(5.9F, -7.0F, -5.0F, 2.0F, 14.0F, 2.0F);
        midBuilder.texOffs(24, 88).addBox(5.4F, -7.5F, -5.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 88).addBox(5.4F, 6.0F, -5.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 93).addBox(6.4F, -7.2F, -6.0F, 1.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 95).addBox(4.9F, -0.5F, -0.5F, 4.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 72).addBox(5.9F, -7.0F, 3.0F, 2.0F, 14.0F, 2.0F);
        midBuilder.texOffs(24, 88).addBox(5.4F, -7.5F, 2.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 88).addBox(5.4F, 6.0F, 2.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 93).addBox(6.4F, -7.2F, 2.0F, 1.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 95).addBox(1.5F, -0.5F, 5.5F, 4.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 72).addBox(-1.0F, -7.0F, 7.0F, 2.0F, 14.0F, 2.0F);
        midBuilder.texOffs(24, 88).addBox(-1.5F, -7.5F, 6.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 88).addBox(-1.5F, 6.0F, 6.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 93).addBox(-0.5F, -7.2F, 6.0F, 1.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 95).addBox(-5.5F, -0.5F, 5.5F, 4.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 72).addBox(-7.9F, -7.0F, 3.0F, 2.0F, 14.0F, 2.0F);
        midBuilder.texOffs(24, 88).addBox(-8.4F, -7.5F, 2.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 88).addBox(-8.4F, 6.0F, 2.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 93).addBox(-7.4F, -7.2F, 2.0F, 1.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 95).addBox(-8.9F, -0.5F, -0.5F, 4.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 72).addBox(-7.9F, -7.0F, -5.0F, 2.0F, 14.0F, 2.0F);
        midBuilder.texOffs(24, 88).addBox(-8.4F, -7.5F, -5.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 88).addBox(-8.4F, 6.0F, -5.5F, 3.0F, 1.5F, 3.0F);
        midBuilder.texOffs(24, 93).addBox(-7.4F, -7.2F, -6.0F, 1.0F, 1.0F, 1.0F);
        midBuilder.texOffs(24, 95).addBox(-5.5F, -0.5F, -6.5F, 4.0F, 1.0F, 1.0F);
        base.addOrReplaceChild("ringMiddle", midBuilder,
                PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));

        // INNER RING (4 claws holding gem, Y fast rotation)
        CubeListBuilder innerBuilder = CubeListBuilder.create();
        innerBuilder.texOffs(48, 72).addBox(2.1F, -4.0F, -3.6F, 1.5F, 8.0F, 1.5F);
        innerBuilder.texOffs(48, 82).addBox(0.4F, -5.0F, -2.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 82).addBox(0.4F, 3.5F, -2.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 86).addBox(2.6F, -2.5F, -3.9F, 0.5F, 5.0F, 0.5F);
        innerBuilder.texOffs(48, 72).addBox(2.1F, -4.0F, 2.1F, 1.5F, 8.0F, 1.5F);
        innerBuilder.texOffs(48, 82).addBox(0.4F, -5.0F, 0.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 82).addBox(0.4F, 3.5F, 0.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 86).addBox(2.6F, -2.5F, 1.8F, 0.5F, 5.0F, 0.5F);
        innerBuilder.texOffs(48, 72).addBox(-3.6F, -4.0F, 2.1F, 1.5F, 8.0F, 1.5F);
        innerBuilder.texOffs(48, 82).addBox(-2.4F, -5.0F, 0.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 82).addBox(-2.4F, 3.5F, 0.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 86).addBox(-3.1F, -2.5F, 1.8F, 0.5F, 5.0F, 0.5F);
        innerBuilder.texOffs(48, 72).addBox(-3.6F, -4.0F, -3.6F, 1.5F, 8.0F, 1.5F);
        innerBuilder.texOffs(48, 82).addBox(-2.4F, -5.0F, -2.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 82).addBox(-2.4F, 3.5F, -2.4F, 2.0F, 1.5F, 2.0F);
        innerBuilder.texOffs(48, 86).addBox(-3.1F, -2.5F, -3.9F, 0.5F, 5.0F, 0.5F);
        PartDefinition ringInner = base.addOrReplaceChild("ringInner", innerBuilder,
                PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));

        // GEM placeholder (4x4x4 crystal in center of inner ring)
        ringInner.addOrReplaceChild("gem", CubeListBuilder.create()
                .texOffs(64, 72).addBox(-2F, -2F, -2F, 4F, 4F, 4F)
                .texOffs(64, 80).addBox(-1.5F, -1.5F, -1.5F, 3F, 3F, 3F)
                .texOffs(64, 86).addBox(-1F, -1F, -1F, 2F, 2F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    private StellarCrucibleModel() {}
}