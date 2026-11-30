package com.infinitystones.tensura.compat.create;

import net.neoforged.fml.ModList;

/**
 * Gate for all Create integration. Every reference to a Create class lives inside this package
 * and is only touched after {@link #isLoaded()} returns true. Code outside this package must
 * never import anything from {@code com.simibubi}.
 */
public final class CreateCompat {
    private static final String CREATE_MOD_ID = "create";
    private static Boolean loaded;

    /** True when Create is present on both sides. Cached after first call. */
    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded(CREATE_MOD_ID);
        }
        return loaded;
    }

    /** True when Create Aeronautics is also present. Only meaningful when {@link #isLoaded()} is true. */
    public static boolean isAeronauticsLoaded() {
        return isLoaded() && ModList.get().isLoaded("create_aeronautics");
    }

    private CreateCompat() {}
}