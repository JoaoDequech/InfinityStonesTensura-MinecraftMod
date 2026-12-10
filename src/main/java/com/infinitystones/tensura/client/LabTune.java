package com.infinitystones.tensura.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Dev only: live numbers from labtune.properties in the game folder (reread each second). Defaults when absent. */
public final class LabTune {
    private static final Properties P = new Properties();
    private static long readAt;

    public static float f(String key, float def) {
        if (!Boolean.getBoolean("infinity.dev")) return def;
        long now = System.currentTimeMillis();
        if (now - readAt > 1000) {
            readAt = now;
            P.clear();
            try { Path p = Path.of("labtune.properties"); if (Files.exists(p)) try (var r = Files.newBufferedReader(p)) { P.load(r); } } catch (Exception ignored) {}
        }
        String v = P.getProperty(key);
        try { return v == null ? def : Float.parseFloat(v.trim()); } catch (NumberFormatException e) { return def; }
    }

    private LabTune() {}
}
