package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Crafting materials for Create machines and the Infinity Forge. Always registered regardless
 * of whether Create is installed, so client/server registries stay in sync in all modpacks.
 */
public final class CreateItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(InfinityStones.MOD_ID);

    public static final DeferredItem<Item> COSMIC_CRYSTAL = ITEMS.register("cosmic_crystal",
            () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.RARE).fireResistant()));

    public static final DeferredItem<Item> COSMIC_GEAR = ITEMS.register("cosmic_gear",
            () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.RARE).fireResistant()));

    private CreateItems() {}
}