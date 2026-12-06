package com.infinitystones.tensura.client.port;

import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;

/**
 * The Entity Culling mod skips drawing entities the camera can't see (behind walls). Powers that reveal entities through
 * walls (glow outlines, soul sight, the portal's window) mark them "forced visible" through that mod's own API, which
 * lasts about a second, so callers refresh it every tick. Reflection: does nothing when the mod is absent.
 */
public final class CullBypass {
    private static Method setTimeout;
    private static boolean absent;

    public static void keep(Entity e) {
        if (absent) return;
        try {
            if (setTimeout == null) setTimeout = Class.forName("dev.tr7zw.entityculling.access.Cullable").getMethod("setTimeout");
            if (setTimeout.getDeclaringClass().isInstance(e)) setTimeout.invoke(e);
        } catch (Throwable t) {
            absent = true; // mod not installed (or its API changed)
        }
    }

    private CullBypass() {}
}
