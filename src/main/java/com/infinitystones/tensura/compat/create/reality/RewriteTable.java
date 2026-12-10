package com.infinitystones.tensura.compat.create.reality;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the Rewrite Press stamps a block into: closed cycles of look-alike materials, walked forwards or backwards
 * (stone -> deepslate -> blackstone -> stone, the copper ages, the woods...). Every step is reversible, so the press
 * never creates value: it only re-styles building blocks. Ids from other mods are skipped when absent.
 */
public final class RewriteTable {
    private static final Map<Item, Item> FWD = new HashMap<>(), BACK = new HashMap<>();
    private static boolean built;

    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"};
    private static final String[][] CYCLES = {
            {"stone", "deepslate", "blackstone"},
            {"cobblestone", "cobbled_deepslate"},
            {"stone_bricks", "deepslate_bricks", "polished_blackstone_bricks"},
            {"granite", "diorite", "andesite"},
            {"polished_granite", "polished_diorite", "polished_andesite"},
            {"sand", "red_sand"},
            {"sandstone", "red_sandstone"},
            {"smooth_sandstone", "smooth_red_sandstone"},
            {"copper_block", "exposed_copper", "weathered_copper", "oxidized_copper"},
            {"cut_copper", "exposed_cut_copper", "weathered_cut_copper", "oxidized_cut_copper"},
            {"waxed_copper_block", "waxed_exposed_copper", "waxed_weathered_copper", "waxed_oxidized_copper"},
            {"crimson_planks", "warped_planks"},
            {"crimson_stem", "warped_stem"},
            {"nether_bricks", "red_nether_bricks"},
            {"prismarine", "prismarine_bricks", "dark_prismarine"},
            {"tuff", "calcite", "dripstone_block"},
            {"mud_bricks", "packed_mud"},
            {"terracotta", "white_terracotta"},
            {"quartz_block", "smooth_quartz", "quartz_bricks"},
            {"purpur_block", "end_stone_bricks"},
    };

    private RewriteTable() {}

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.withDefaultNamespace(id);
        return BuiltInRegistries.ITEM.containsKey(rl) ? BuiltInRegistries.ITEM.get(rl) : Items.AIR;
    }

    private static void cycle(List<Item> items) {
        items = items.stream().filter(i -> i != Items.AIR).toList();
        if (items.size() < 2) return;
        for (int i = 0; i < items.size(); i++) {
            Item a = items.get(i), b = items.get((i + 1) % items.size());
            FWD.put(a, b);
            BACK.put(b, a);
        }
    }

    private static void build() {
        if (built) return;
        built = true;
        for (String[] c : CYCLES) cycle(java.util.Arrays.stream(c).map(RewriteTable::item).toList());
        for (String kind : new String[]{"log", "planks", "wood", "stripped_%s_log", "slab", "stairs", "fence", "leaves"}) {
            List<Item> l = new java.util.ArrayList<>();
            for (String w : WOODS) {
                String id = kind.contains("%s") ? kind.formatted(w) : w + "_" + kind;
                if (w.equals("mangrove") && kind.equals("log")) id = "mangrove_log";
                l.add(item(id));
            }
            cycle(l);
        }
    }

    /** The stamped form, or null when the item has no cycle. */
    public static Item next(Item in, boolean backwards) {
        build();
        return (backwards ? BACK : FWD).get(in);
    }
}
