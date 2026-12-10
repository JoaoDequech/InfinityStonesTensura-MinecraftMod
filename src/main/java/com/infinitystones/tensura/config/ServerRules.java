package com.infinitystones.tensura.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Server-side switches for the machines an admin may want to limit (infinity-server.toml in each world's serverconfig). */
public final class ServerRules {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue LAW_PYLON;
    public static final ModConfigSpec.IntValue LAW_MAX_RADIUS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> LAW_DISABLED;
    public static final ModConfigSpec.BooleanValue TRANSMUTER;

    static {
        var b = new ModConfigSpec.Builder();
        b.push("law_pylon");
        LAW_PYLON = b.comment("Law Pylons work at all").define("enabled", true);
        LAW_MAX_RADIUS = b.comment("Largest radius a Law Pylon may cover").defineInRange("max_radius", 64, 4, 128);
        LAW_DISABLED = b.comment("Laws nobody may pick, by id (flight, sanctuary, no_pvp, blindness...)")
                .defineListAllowEmpty("disabled_laws", List.of(), () -> "", o -> o instanceof String);
        b.pop();
        b.push("transmuter");
        TRANSMUTER = b.comment("Transmuters run their recipes").define("enabled", true);
        b.pop();
        SPEC = b.build();
    }

    /** Safe before the config is loaded (client screens, early ticks). */
    public static boolean lawAllowed(String id) {
        try { return LAW_PYLON.get() && !LAW_DISABLED.get().contains(id); } catch (IllegalStateException e) { return true; }
    }
    public static int maxRadius() {
        try { return LAW_MAX_RADIUS.get(); } catch (IllegalStateException e) { return 64; }
    }
    public static boolean transmuter() {
        try { return TRANSMUTER.get(); } catch (IllegalStateException e) { return true; }
    }

    private ServerRules() {}
}
