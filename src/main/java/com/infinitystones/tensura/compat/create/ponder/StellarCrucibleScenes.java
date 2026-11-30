package com.infinitystones.tensura.compat.create.ponder;

import com.infinitystones.tensura.compat.create.CreateBlocks;
import com.infinitystones.tensura.compat.create.StellarCrucibleBlock;
import com.infinitystones.tensura.registry.ModItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Ponder storyboards for the Stellar Crucible. Each static method is a scene
 * registered by {@link StellarCruciblePonderPlugin}. Scenes use only blocks and
 * items that exist in the modpack; Create kinetic blocks are referenced by
 * registry name so the scenes degrade gracefully if Create is absent (the plugin
 * itself is only loaded when Create is present).
 */
public final class StellarCrucibleScenes {

    private static final BlockPos CRUCIBLE_POS = new BlockPos(2, 1, 2);
    private static final BlockPos SHAFT_POS = new BlockPos(3, 1, 2);

    private StellarCrucibleScenes() {}

    /**
     * Scene 1 — Introduction to Stellar Fusion (~15s).
     * Places the machine, connects a shaft, inserts a gem and shows activation.
     */
    public static void introduction(SceneBuilder builder, SceneBuildingUtil util) {
        builder.title("stellar_crucible/introduction", "Introduction to Stellar Fusion");
        builder.configureBasePlate(0, 0, 5);
        builder.showBasePlate();
        builder.scaleSceneView(0.9f);
        builder.setSceneOffsetY(-0.5f);

        // Place the crucible
        BlockState crucibleState = CreateBlocks.STELLAR_CRUCIBLE_BLOCK.get()
                .defaultBlockState()
                .setValue(StellarCrucibleBlock.FACING, Direction.WEST);
        builder.world().setBlock(CRUCIBLE_POS, crucibleState, false);
        builder.idle(10);

        builder.overlay().showText(40)
                .text("The Stellar Crucible harnesses rotational energy to fuse materials at stellar temperatures")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.WHITE)
                .attachKeyFrame();
        builder.idle(45);

        // Connect a shaft on the east face
        builder.world().setBlock(SHAFT_POS, Blocks.AIR.defaultBlockState(), false);
        builder.overlay().showOutlineWithText(util.select().position(SHAFT_POS), 30)
                .text("Connect a rotating shaft to any horizontal face")
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        builder.idle(35);

        // Insert a gem
        builder.overlay().showControls(new Vec3(2.5, 1.8, 2.5), Pointing.UP, 40)
                .rightClick()
                .withItem(new ItemStack(ModItems.POWER_STONE.get()));
        builder.overlay().showText(35)
                .text("Place an Infinity Stone in the central slot to activate the crucible")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.GREEN)
                .attachKeyFrame();
        builder.idle(40);

        // Machine activates
        builder.world().modifyBlock(CRUCIBLE_POS, s -> s.setValue(StellarCrucibleBlock.ACTIVE, true), false);
        builder.overlay().showText(30)
                .text("With rotation and a gem installed, the crucible begins stellar fusion")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.BLUE)
                .attachKeyFrame();
        builder.idle(35);

        builder.markAsFinished();
    }

    /**
     * Scene 2 — Crafting Cosmic Ingots (~20s).
     * Shows input items being processed into cosmic ingots with RPM requirements.
     */
    public static void craftingCosmicIngots(SceneBuilder builder, SceneBuildingUtil util) {
        builder.title("stellar_crucible/crafting_cosmic_ingots", "Crafting Cosmic Ingots");
        builder.configureBasePlate(0, 0, 5);
        builder.showBasePlate();
        builder.scaleSceneView(0.85f);

        // Pre-built active crucible
        BlockState crucibleState = CreateBlocks.STELLAR_CRUCIBLE_BLOCK.get()
                .defaultBlockState()
                .setValue(StellarCrucibleBlock.FACING, Direction.WEST)
                .setValue(StellarCrucibleBlock.ACTIVE, true);
        builder.world().setBlock(CRUCIBLE_POS, crucibleState, false);
        builder.idle(5);

        // Show input item entering
        builder.overlay().showControls(new Vec3(2.5, 1.8, 2.5), Pointing.RIGHT, 40)
                .rightClick()
                .withItem(new ItemStack(Items.IRON_INGOT));
        builder.overlay().showText(40)
                .text("Insert valid input items through any horizontal face")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.INPUT)
                .attachKeyFrame();
        builder.idle(45);

        // Processing progress
        builder.overlay().showOutlineWithText(util.select().position(CRUCIBLE_POS), 50)
                .text("Valid recipes are processed when RPM is within the optimal band (96-192)")
                .colored(PonderPalette.MEDIUM)
                .placeNearTarget()
                .attachKeyFrame();
        builder.idle(55);

        // Output appears
        builder.overlay().showText(40)
                .text("The output item appears in the opposite slot, ready for extraction")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.OUTPUT)
                .attachKeyFrame();
        builder.idle(45);

        builder.markAsFinished();
    }

    /**
     * Scene 3 — Stone Synergies (~15s).
     * Demonstrates how different Infinity Stones change outputs and visual effects.
     */
    public static void stoneSynergies(SceneBuilder builder, SceneBuildingUtil util) {
        builder.title("stellar_crucible/stone_synergies", "Stone Synergies");
        builder.configureBasePlate(0, 0, 5);
        builder.showBasePlate();
        builder.scaleSceneView(0.9f);

        BlockState crucibleState = CreateBlocks.STELLAR_CRUCIBLE_BLOCK.get()
                .defaultBlockState()
                .setValue(StellarCrucibleBlock.FACING, Direction.WEST)
                .setValue(StellarCrucibleBlock.ACTIVE, true);
        builder.world().setBlock(CRUCIBLE_POS, crucibleState, false);
        builder.idle(5);

        // Power Stone
        builder.overlay().showControls(new Vec3(2.5, 1.8, 2.5), Pointing.UP, 30)
                .rightClick()
                .withItem(new ItemStack(ModItems.POWER_STONE.get()));
        builder.overlay().showText(35)
                .text("Power Stone: fuses metals into molten forms for advanced forging")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.RED)
                .attachKeyFrame();
        builder.idle(40);

        // Space Stone
        builder.overlay().showControls(new Vec3(2.5, 1.8, 2.5), Pointing.UP, 30)
                .rightClick()
                .withItem(new ItemStack(ModItems.SPACE_STONE.get()));
        builder.overlay().showText(35)
                .text("Space Stone: transmutes ender pearls into spatial essence")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.BLUE)
                .attachKeyFrame();
        builder.idle(40);

        // Time Stone
        builder.overlay().showControls(new Vec3(2.5, 1.8, 2.5), Pointing.UP, 30)
                .rightClick()
                .withItem(new ItemStack(ModItems.TIME_STONE.get()));
        builder.overlay().showText(35)
                .text("Each Infinity Stone unlocks unique recipes and visual effects")
                .pointAt(new Vec3(2.5, 1.5, 2.5))
                .placeNearTarget()
                .colored(PonderPalette.GREEN)
                .attachKeyFrame();
        builder.idle(40);

        builder.markAsFinished();
    }
}