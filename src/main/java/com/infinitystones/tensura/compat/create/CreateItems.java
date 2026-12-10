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

    /** Space line: the dust its machines count in. */
    public static final DeferredItem<Item> VOID_DUST = ITEMS.register("void_dust",
            () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON)));

    /** Right-click one Fold Ring controller, then another, to link the two rings. */
    public static final DeferredItem<Item> FOLD_CARD = ITEMS.register("fold_card",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    // --- Reality line: the dust and the parts of its production chain ---
    public static final DeferredItem<Item> AETHER_DUST = ITEMS.register("aether_dust", () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CRIMSON_ALLOY = ITEMS.register("crimson_alloy", () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CRIMSON_SHEET = ITEMS.register("crimson_sheet", () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> AETHER_PANE = ITEMS.register("aether_pane", () -> new Item(new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> REALITY_LENS = ITEMS.register("reality_lens", () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> UNWEAVING_CORE = ITEMS.register("unweaving_core", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> REALITY_MECHANISM = ITEMS.register("reality_mechanism", () -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.RARE)));

    private CreateItems() {}
}