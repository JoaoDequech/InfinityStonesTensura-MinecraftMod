package com.infinitystones.tensura.skill.ability.extra.fear.scene;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.io.InputStream;
import java.util.List;

/**
 * Fear v2 Mansion: a hand-designed estate (tools/visual/fear_mansion_gen.py -> structure/fear/mansion.nbt) copied into the
 * arena in slices. The five seals are the unlit candles of the template (every decorative candle is lit).
 */
public final class Mansion2 extends Scene {
    private static final String FILE = "structure/fear/mansion.nbt";
    private static final int SLICE = 24_000;
    /** Parsed once per game: positions packed as x | y << 8 | z << 16 (template coords) and their states. */
    private static int[] pos;
    private static BlockState[] state;

    @Override public String id() { return "mansion"; }
    @Override public int minY() { return -12; }
    @Override public int maxY() { return 36; }

    @Override
    public void plan(Arena a, Ctx c, List<Runnable> steps) {
        a.spawn(0, 1, 38);
        if (pos == null && !load(c.server())) return; // missing template: an empty arena is better than a crash
        for (int from = 0; from < pos.length; from += SLICE) {
            int f = from, t = Math.min(pos.length, from + SLICE);
            steps.add(() -> copy(a, f, t));
        }
    }

    private static void copy(Arena a, int from, int to) {
        for (int i = from; i < to; i++) {
            int p = pos[i], x = (p & 0xFF) - Arena.HALF, y = ((p >> 8) & 0xFF) + a.minY, z = ((p >> 16) & 0xFF) - Arena.HALF;
            BlockState s = state[i];
            a.set(x, y, z, s);
            if (s.is(Blocks.CANDLE) && !s.getValue(CandleBlock.LIT)) a.seals.add(new int[]{x, y, z});
        }
    }

    private static synchronized boolean load(MinecraftServer server) {
        if (pos != null) return true;
        try {
            var res = server.getResourceManager().getResource(InfinityStones.id(FILE));
            if (res.isEmpty()) { InfinityStones.LOGGER.error("[Fear] missing {}", FILE); return false; }
            CompoundTag root;
            try (InputStream in = res.get().open()) { root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()); }
            var blocks = server.registryAccess().lookupOrThrow(Registries.BLOCK);
            ListTag pal = root.getList("palette", Tag.TAG_COMPOUND), list = root.getList("blocks", Tag.TAG_COMPOUND);
            BlockState[] palette = new BlockState[pal.size()];
            for (int i = 0; i < pal.size(); i++) palette[i] = NbtUtils.readBlockState(blocks, pal.getCompound(i));
            int[] p = new int[list.size()];
            BlockState[] s = new BlockState[list.size()];
            for (int i = 0; i < list.size(); i++) {
                CompoundTag b = list.getCompound(i);
                ListTag xyz = b.getList("pos", Tag.TAG_INT);
                p[i] = xyz.getInt(0) | xyz.getInt(1) << 8 | xyz.getInt(2) << 16;
                s[i] = palette[b.getInt("state")];
            }
            state = s; pos = p;
            return true;
        } catch (Exception e) {
            InfinityStones.LOGGER.error("[Fear] could not read {}", FILE, e);
            return false;
        }
    }
}
