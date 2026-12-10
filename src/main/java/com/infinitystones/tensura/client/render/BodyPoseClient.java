package com.infinitystones.tensura.client.render;

import com.infinitystones.tensura.wheel.BodyPoses;
import net.minecraft.Util;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Client side of {@link BodyPoses}: which pose each player holds and how far into it they are (eased in and out). */
public final class BodyPoseClient {
    private record Active(int kind, long start, int ticks, long end, int stone, String node) {}
    private static final Map<Integer, Active> POSES = new HashMap<>();
    static final float IN_S = 0.18F, OUT_S = 0.3F;

    public static void set(int entity, int kind, int ticks, int stone, String node) {
        long now = Util.getMillis();
        if (kind == BodyPoses.NONE) { // channel stopped: ease out from here
            Active a = POSES.get(entity);
            if (a != null && a.end < 0) POSES.put(entity, new Active(a.kind, a.start, a.ticks, now, a.stone, a.node));
            return;
        }
        if (POSES.size() > 128) POSES.clear();
        POSES.put(entity, new Active(kind, now, ticks, ticks < 0 ? -1 : now + ticks * 50L, stone, node));
    }

    /** The pose kind, or NONE. */
    public static int kind(int entity) {
        Active a = POSES.get(entity);
        if (a == null) return BodyPoses.NONE;
        if (a.end >= 0 && Util.getMillis() > a.end + (long) (OUT_S * 1000)) { POSES.remove(entity); return BodyPoses.NONE; }
        return a.kind;
    }

    /** 0..1 weight of the pose (ease in, hold, ease out). */
    public static float weight(int entity) {
        Active a = POSES.get(entity);
        if (a == null) return 0;
        long now = Util.getMillis();
        float in = Mth.clamp((now - a.start) / (IN_S * 1000F), 0, 1);
        float out = a.end < 0 ? 1 : 1 - Mth.clamp((now - a.end) / (OUT_S * 1000F), 0, 1);
        float w = Math.min(in, out);
        return w * w * (3 - 2 * w);
    }

    /** Seconds since the pose started. */
    public static float age(int entity) {
        Active a = POSES.get(entity);
        return a == null ? 0 : (Util.getMillis() - a.start) / 1000F;
    }

    /** Seconds the pose lasts (-1 = channel). */
    public static float length(int entity) {
        Active a = POSES.get(entity);
        return a == null || a.ticks < 0 ? -1 : a.ticks / 20F;
    }

    /** Stone ordinal of the power being cast, or -1. */
    public static int stone(int entity) { Active a = POSES.get(entity); return a == null || kind(entity) == BodyPoses.NONE ? -1 : a.stone; }

    /** Node id of the power being cast, or "". */
    public static String node(int entity) { Active a = POSES.get(entity); return a == null ? "" : a.node; }

    /** 0..1: how strongly that stone's gem burns while its power is in use (follows the pose weight). */
    public static float glow(int entity, int stone) { return stone(entity) == stone ? weight(entity) : 0; }

    private static final Map<Integer, Long> VEILED = new HashMap<>();
    public static void veil(int entity, boolean hidden) { if (hidden) VEILED.put(entity, Util.getMillis()); else VEILED.remove(entity); }
    /** The player switched their worn gauntlet off (Gauntlet Veil); the hint expires 5 s after the last refresh. */
    public static boolean veiled(int entity) { Long t = VEILED.get(entity); return t != null && Util.getMillis() - t < 5000; }

    private BodyPoseClient() {}
}
