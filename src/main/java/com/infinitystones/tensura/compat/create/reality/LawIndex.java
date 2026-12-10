package com.infinitystones.tensura.compat.create.reality;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Active Law Pylons per dimension (server side), so the event hooks find the laws over a point cheaply. */
final class LawIndex {
    private static final Map<ResourceKey<Level>, Map<BlockPos, LawPylonBlockEntity>> ACTIVE = new ConcurrentHashMap<>();

    static void put(Level l, BlockPos p, LawPylonBlockEntity be) { ACTIVE.computeIfAbsent(l.dimension(), k -> new ConcurrentHashMap<>()).put(p.immutable(), be); }
    static void remove(Level l, BlockPos p) { var m = ACTIVE.get(l.dimension()); if (m != null) m.remove(p); }
    static void clear() { ACTIVE.clear(); }
    static java.util.Collection<LawPylonBlockEntity> all(Level l) { var m = ACTIVE.get(l.dimension()); return m == null ? List.of() : m.values(); }

    /** Pylons of this law whose area holds the point. */
    static List<LawPylonBlockEntity> at(Level l, Vec3 v, Law law) {
        var m = ACTIVE.get(l.dimension());
        if (m == null || m.isEmpty()) return List.of();
        List<LawPylonBlockEntity> out = new ArrayList<>(1);
        for (var be : m.values()) if (be.law == law && !be.isRemoved() && be.contains(v)) out.add(be);
        return out;
    }

    static boolean any(Level l, Vec3 v, Law law) {
        var m = ACTIVE.get(l.dimension());
        if (m == null) return false;
        for (var be : m.values()) if (be.law == law && !be.isRemoved() && be.contains(v)) return true;
        return false;
    }

    private LawIndex() {}
}
