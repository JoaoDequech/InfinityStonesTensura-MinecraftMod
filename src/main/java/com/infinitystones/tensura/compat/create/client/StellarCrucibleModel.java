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
 * Hierarchy: base (static) -> ring_outer (Y slow), ring_middle (Y medium inverse),
 * ring_inner (Y fast) -> gem (pulse) -> star_core (billboard, ACTIVE only).
 * Texture atlas: 128x128 pixel art in assets/infinity/textures/block/create/.
 * Animation is driven by the renderer via RPM, not setupAnim().
 */
public final class StellarCrucibleModel {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            InfinityStones.id("stellar_crucible"), "main");

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // === BASE (static octagonal platform with shaft inputs) ===
        PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create()
                // Main platform slab 32x4x32
                .texOffs(0, 0).addBox(-16F, -2F, -16F, 32F, 4F, 32F)
                // Inner raised ring 28x5x28
                .texOffs(0, 36).addBox(-14F, -2.5F, -14F, 28F, 5F, 28F)
                // Core platform 22x2x22
                .texOffs(64, 0).addBox(-11F, -1F, -11F, 22F, 2F, 22F)
                // Decorative trim ring 24x1x24
                .texOffs(64, 24).addBox(-12F, -1.5F, -12F, 24F, 1F, 24F)
                // Corner bolts (4 corners)
                .texOffs(0, 48).addBox(-15F, -1F, -15F, 4F, 1F, 4F)
                .texOffs(0, 48).addBox(11F, -1F, -15F, 4F, 1F, 4F)
                .texOffs(0, 48).addBox(-15F, -1F, 11F, 4F, 1F, 4F)
                .texOffs(0, 48).addBox(11F, -1F, 11F, 4F, 1F, 4F)
                // Shaft input housings (4 cardinal, flush with edge)
                .texOffs(0, 56).addBox(-3F, -1.5F, -16F, 6F, 3F, 2F)
                .texOffs(0, 56).addBox(-3F, -1.5F, 14F, 6F, 3F, 2F)
                .texOffs(0, 56).addBox(14F, -1.5F, -3F, 2F, 3F, 6F)
                .texOffs(0, 56).addBox(-16F, -1.5F, -3F, 2F, 3F, 6F)
                // Shaft caps
                .texOffs(0, 65).addBox(-2F, -1F, -14F, 4F, 2F, 1F)
                .texOffs(0, 65).addBox(-2F, -1F, 13F, 4F, 2F, 1F)
                .texOffs(0, 65).addBox(13F, -1F, -2F, 1F, 2F, 4F)
                .texOffs(0, 65).addBox(-14F, -1F, -2F, 1F, 2F, 4F)
                // Corner accent plates
                .texOffs(0, 48).addBox(10F, -0.5F, -11F, 1F, 0.5F, 1F)
                .texOffs(0, 48).addBox(-11F, -0.5F, -11F, 1F, 0.5F, 1F)
                .texOffs(0, 48).addBox(10F, -0.5F, 10F, 1F, 0.5F, 1F)
                .texOffs(0, 48).addBox(-11F, -0.5F, 10F, 1F, 0.5F, 1F)
                // Edge rivets (8 positions along perimeter)
                .texOffs(0, 53).addBox(-8F, -0.5F, -15.5F, 1F, 0.5F, 1F)
                .texOffs(0, 53).addBox(7F, -0.5F, -15.5F, 1F, 0.5F, 1F)
                .texOffs(0, 53).addBox(-8F, -0.5F, 14.5F, 1F, 0.5F, 1F)
                .texOffs(0, 53).addBox(7F, -0.5F, 14.5F, 1F, 0.5F, 1F)
                .texOffs(0, 53).addBox(14.5F, -0.5F, -8F, 1F, 0.5F, 1F)
                .texOffs(0, 53).addBox(14.5F, -0.5F, 7F, 1F, 0.5F, 1F)
                .texOffs(0, 53).addBox(-15.5F, -0.5F, -8F, 1F, 0.5F, 1F)
                .texOffs(0, 53).addBox(-15.5F, -0.5F, 7F, 1F, 0.5F, 1F),
                PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));

        // === RING OUTER (8 segments + 8 arcs, Y slow rotation) ===
        CubeListBuilder outerBuilder = CubeListBuilder.create();
        // 8 main segments at radius ~12
        for (int i = 0; i < 8; i++) {
            float angle = (float) Math.toRadians(i * 45);
            float cx = (float) Math.cos(angle) * 12F;
            float cz = (float) Math.sin(angle) * 12F;
            outerBuilder.texOffs(0, 72).addBox(cx - 3F, 6F, cz - 1.5F, 6F, 3F, 3F);
            outerBuilder.texOffs(0, 78).addBox(cx - 0.75F, 5.5F, cz - 0.75F, 1.5F, 4F, 1.5F);
        }
        // 8 connector arcs between segments
        for (int i = 0; i < 8; i++) {
            float angle = (float) Math.toRadians(i * 45 + 22.5);
            float cx = (float) Math.cos(angle) * 12F;
            float cz = (float) Math.sin(angle) * 12F;
            outerBuilder.texOffs(0, 72).addBox(cx - 1.5F, 6.5F, cz - 1F, 3F, 2F, 2F);
        }
        base.addOrReplaceChild("ring_outer", outerBuilder,
                PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));

        // === RING MIDDLE (4 arms with rune details, Y medium inverse rotation) ===
        CubeListBuilder midBuilder = CubeListBuilder.create();
        for (int i = 0; i < 4; i++) {
            float angle = (float) Math.toRadians(i * 90 + 45);
            float cx = (float) Math.cos(angle) * 8F;
            float cz = (float) Math.sin(angle) * 8F;
            // Main arm vertical
            midBuilder.texOffs(24, 72).addBox(cx - 1F, 5F, cz - 1F, 2F, 6F, 2F);
            // Rune cap top
            midBuilder.texOffs(24, 88).addBox(cx - 1.5F, 10F, cz - 1.5F, 3F, 1.5F, 3F);
            // Rune cap bottom
            midBuilder.texOffs(24, 88).addBox(cx - 1.5F, 5F, cz - 1.5F, 3F, 1.5F, 3F);
        }
        base.addOrReplaceChild("ring_middle", midBuilder,
                PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));

        // === RING INNER (4 claws holding gem, Y fast rotation) ===
        CubeListBuilder innerBuilder = CubeListBuilder.create();
        for (int i = 0; i < 4; i++) {
            float angle = (float) Math.toRadians(i * 90);
            float cx = (float) Math.cos(angle) * 4F;
            float cz = (float) Math.sin(angle) * 4F;
            // Claw vertical bar
            innerBuilder.texOffs(48, 72).addBox(cx - 0.75F, 6F, cz - 0.75F, 1.5F, 4F, 1.5F);
            // Claw tip (angled inward toward gem)
            float tipCx = cx * 0.7F;
            float tipCz = cz * 0.7F;
            innerBuilder.texOffs(48, 82).addBox(tipCx - 1F, 9F, tipCz - 1F, 2F, 1.5F, 2F);
            // Rune detail on claw
            innerBuilder.texOffs(48, 86).addBox(cx - 0.5F, 7.5F, cz - 0.5F, 1F, 1F, 1F);
        }
        PartDefinition ringInner = base.addOrReplaceChild("ring_inner", innerBuilder,
                PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));

        // === GEM (floating crystal, child of ring_inner, pulses) ===
        ringInner.addOrReplaceChild("gem", CubeListBuilder.create()
                // Outer crystal shell 4x4x4
                .texOffs(64, 72).addBox(-2F, 6F, -2F, 4F, 4F, 4F)
                // Inner crystal core 3x3x3
                .texOffs(64, 80).addBox(-1.5F, 6.5F, -1.5F, 3F, 3F, 3F)
                // Top facet
                .texOffs(64, 86).addBox(-1F, 9.5F, -1F, 2F, 1F, 2F)
                // Bottom facet
                .texOffs(64, 86).addBox(-1F, 5.5F, -1F, 2F, 1F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));

        // === STAR CORE (mini-sol billboard, child of gem, visible only when ACTIVE) ===
        // Using crossed thin planes for billboard effect
        CubeListBuilder starBuilder = CubeListBuilder.create();
        // Horizontal disc
        starBuilder.texOffs(96, 72).addBox(-3F, 7.8F, -3F, 6F, 0.4F, 6F);
        // Vertical plane N-S
        starBuilder.texOffs(96, 78).addBox(-3F, 5F, -0.2F, 6F, 6F, 0.4F);
        // Vertical plane E-W
        starBuilder.texOffs(96, 78).addBox(-0.2F, 5F, -3F, 0.4F, 6F, 6F);
        ringInner.getChild("gem").addOrReplaceChild("star_core", starBuilder,
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    private StellarCrucibleModel() {}
}