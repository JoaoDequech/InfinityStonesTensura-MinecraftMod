package com.infinitystones.tensura.skill;

import net.neoforged.fml.ModList;

import java.util.Map;

/**
 * Powers built on another mod: when that mod is missing the node is hidden everywhere (tree, buy, wheel, use) through
 * {@link StoneTier#hidden}, so the pack never breaks and the power simply doesn't exist. Children of a gated node stay
 * reachable (a hidden parent is skipped by the unlock check).
 */
public final class ModGate {
    /** "stone/node" -> mod id it needs. Will constructs become Sable bodies (the physics core of Create Aeronautics). */
    private static final Map<String, String> NEEDS = Map.of("reality/will_construct", "sable");

    public static boolean missing(StoneTree.Node node) {
        String mod = NEEDS.get(node.stone().key + "/" + node.id());
        return mod != null && (ModList.get() == null || !ModList.get().isLoaded(mod));
    }

    private ModGate() {}
}
