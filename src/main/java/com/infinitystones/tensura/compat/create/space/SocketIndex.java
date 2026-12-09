package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.skill.Stone;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Loaded stone sockets per dimension, so machines can ask "is a real stone of my kind seated near me?". */
public final class SocketIndex {
    /** Machines of a stone's line within this many blocks of its seated stone run free. */
    public static final int RANGE = 48;
    private static final Map<ResourceKey<Level>, Map<BlockPos, Stone>> SEATED = new ConcurrentHashMap<>();

    static void put(Level l, BlockPos pos, Stone s) {
        Map<BlockPos, Stone> m = SEATED.computeIfAbsent(l.dimension(), k -> new ConcurrentHashMap<>());
        if (s == null) m.remove(pos); else m.put(pos.immutable(), s);
    }

    public static boolean powered(Level l, BlockPos at, Stone s) {
        if (l == null) return false;
        Map<BlockPos, Stone> m = SEATED.get(l.dimension());
        if (m == null) return false;
        for (Map.Entry<BlockPos, Stone> e : m.entrySet())
            if (e.getValue() == s && e.getKey().closerThan(at, RANGE)) return true;
        return false;
    }

    public static void clear() { SEATED.clear(); }

    private SocketIndex() {}
}
