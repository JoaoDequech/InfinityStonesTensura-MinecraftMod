package com.infinitystones.tensura.client.wheel;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Saved teleport spots of the destination panel, kept per world / server in config/infinity/favorites/. */
final class DestFavorites {
    record Place(String name, String dim, double x, double y, double z) {}

    static final int MAX = 30;
    private static String loadedFor;
    private static final List<Place> LIST = new ArrayList<>();

    private DestFavorites() {}

    static List<Place> list() {
        String key = key();
        if (!key.equals(loadedFor)) { loadedFor = key; load(); }
        return LIST;
    }

    static void add(Place p) {
        list();
        LIST.add(0, p);
        while (LIST.size() > MAX) LIST.remove(LIST.size() - 1);
        save();
    }

    static void remove(int i) {
        list();
        if (i >= 0 && i < LIST.size()) { LIST.remove(i); save(); }
    }

    private static String key() {
        Minecraft mc = Minecraft.getInstance();
        String k = mc.getSingleplayerServer() != null ? "sp_" + mc.getSingleplayerServer().getWorldData().getLevelName()
                : mc.getCurrentServer() != null ? "mp_" + mc.getCurrentServer().ip : "unknown";
        return k.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("infinity/favorites/" + loadedFor + ".tsv"); }

    private static void load() {
        LIST.clear();
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                String[] c = line.split("\t");
                if (c.length != 5) continue;
                try { LIST.add(new Place(c[0], c[1], Double.parseDouble(c[2]), Double.parseDouble(c[3]), Double.parseDouble(c[4]))); }
                catch (NumberFormatException ignored) {}
            }
        } catch (Exception ignored) {} // a broken file just means no favourites
    }

    private static void save() {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            List<String> lines = new ArrayList<>();
            for (Place p : LIST) lines.add(p.name().replace('\t', ' ') + "\t" + p.dim() + "\t" + p.x() + "\t" + p.y() + "\t" + p.z());
            Files.write(f, lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }
}
