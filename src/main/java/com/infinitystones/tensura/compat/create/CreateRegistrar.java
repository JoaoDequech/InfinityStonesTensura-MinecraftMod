package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.advancement.StellarCrucibleCraftedTrigger;
import com.infinitystones.tensura.compat.create.advancement.StellarFusionCompletedTrigger;
import com.infinitystones.tensura.compat.create.jei.StellarCrucibleJEICompat;
import net.minecraft.advancements.CriteriaTriggers;
import net.neoforged.bus.api.IEventBus;

/**
 * Wires Create-conditional registries into the mod bus. Called unconditionally from the main
 * mod constructor; internally gates on {@link CreateCompat#isLoaded()} so nothing touches
 * Create classes when the mod is absent.
 */
public final class CreateRegistrar {
    /**
     * Attach Create integration registries to the mod bus. Safe to call always: when Create
     * is not installed, only the always-present material items are registered.
     */
    public static void init(IEventBus modBus) {
        // Material items always registered (used by Infinity Forge even without Create)
        CreateItems.ITEMS.register(modBus);

        // Decorative blocks, machines and their block entities only when Create is present
        if (CreateCompat.isLoaded()) {
            CreateBlocks.BLOCKS.register(modBus);
            CreateBlocks.BLOCK_ITEMS.register(modBus);
            CreateMachineBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
            StellarCrucibleSounds.SOUNDS.register(modBus);
            InfinityRecipeTypes.register(modBus);
            // Register custom advancement triggers for Stellar Crucible
            CriteriaTriggers.register(StellarCrucibleCraftedTrigger.ID.toString(), StellarCrucibleCraftedTrigger.INSTANCE);
            CriteriaTriggers.register(StellarFusionCompletedTrigger.ID.toString(), StellarFusionCompletedTrigger.INSTANCE);
            StellarCrucibleJEICompat.logStatus();
            InfinityStones.LOGGER.info("Create detected: cosmic machines, Stellar Crucible and recipes registered");
        } else {
            InfinityStones.LOGGER.info("Create not found: cosmic machines and decorative blocks skipped");
        }
    }

    private CreateRegistrar() {}
}