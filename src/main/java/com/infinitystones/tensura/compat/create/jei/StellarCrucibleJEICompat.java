package com.infinitystones.tensura.compat.create.jei;

import com.infinitystones.tensura.InfinityStones;
import net.neoforged.fml.ModList;

/**
 * Conditional entry point for JEI integration. This class contains NO direct references
 * to any {@code mezz.jei} types so it compiles and loads safely when JEI is absent.
 * When JEI is present, the actual plugin ({@code StellarCrucibleJEIPlugin}) is discovered
 * automatically by JEI's own ServiceLoader via its {@code @JeiPlugin} annotation — no
 * manual loading is needed here.
 *
 * <p>This class exists solely to log whether JEI integration is active, and to serve as
 * a safe reference point for other parts of the mod that need to check JEI availability
 * without importing JEI classes directly.</p>
 */
public final class StellarCrucibleJEICompat {

    private static final String JEI_MOD_ID = "jei";
    private static Boolean loaded;

    /** True when JEI is present on both sides. Cached after first call. */
    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded(JEI_MOD_ID);
        }
        return loaded;
    }

    /**
     * Log JEI integration status. Called from {@link com.infinitystones.tensura.compat.create.CreateRegistrar}
     * during mod init so the player sees in the log whether stellar fusion recipes will appear in JEI.
     */
    public static void logStatus() {
        if (isLoaded()) {
            InfinityStones.LOGGER.info("JEI detected: Stellar Crucible fusion recipes will appear in recipe browser");
        } else {
            InfinityStones.LOGGER.info("JEI not found: Stellar Crucible fusion recipes available only via Ponder and goggle tooltip");
        }
    }

    private StellarCrucibleJEICompat() {}
}