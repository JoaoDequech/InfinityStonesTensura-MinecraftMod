package com.infinitystones.tensura.compat.create.ponder;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CreateBlocks;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * Ponder plugin for the Stellar Crucible. Discovered automatically by Ponder's
 * ServiceLoader via META-INF/services/net.createmod.ponder.api.registration.PonderPlugin.
 * Registers three tutorial scenes that teach players how to use the machine.
 */
public class StellarCruciblePonderPlugin implements PonderPlugin {

    @Override
    public String getModId() {
        return InfinityStones.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        ResourceLocation crucible = CreateBlocks.STELLAR_CRUCIBLE_BLOCK.getId();

        helper.addStoryBoard(
                crucible,
                "stellar_crucible/introduction",
                StellarCrucibleScenes::introduction
        );

        helper.addStoryBoard(
                crucible,
                "stellar_crucible/crafting_cosmic_ingots",
                StellarCrucibleScenes::craftingCosmicIngots
        );

        helper.addStoryBoard(
                crucible,
                "stellar_crucible/stone_synergies",
                StellarCrucibleScenes::stoneSynergies
        );
    }
}