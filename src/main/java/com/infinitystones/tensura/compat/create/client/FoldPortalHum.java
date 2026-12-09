package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.client.wheel.GateClientState;
import com.infinitystones.tensura.compat.create.space.FoldControllerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A soft looping hum at every open Fold Ring portal; linear falloff, gone past ~16 blocks. */
public final class FoldPortalHum extends AbstractTickableSoundInstance {
    private static final SoundEvent HUM = SoundEvent.createVariableRangeEvent(InfinityStones.id("fx.fold_portal_hum"));
    private static final float VOLUME = 0.45F;
    private static final Map<BlockPos, FoldPortalHum> PLAYING = new HashMap<>();

    private final BlockPos gate;
    private boolean open = true;

    private FoldPortalHum(BlockPos gate) {
        super(HUM, SoundSource.BLOCKS, RandomSource.create());
        this.gate = gate;
        looping = true; delay = 0; volume = 0.01F; pitch = 1F;
        attenuation = SoundInstance.Attenuation.LINEAR;
        x = gate.getX() + 0.5; y = gate.getY() + 1.5; z = gate.getZ() + 0.5;   // the iris centre
    }

    @Override
    public void tick() {
        volume += ((open ? VOLUME : 0F) - volume) * 0.12F;                     // swell in, die out
        if (!open && volume < 0.01F) stop();
    }

    /** Client tick: start a hum at each ring gate opened in this dimension, fade out the ones that closed. */
    public static void update() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { PLAYING.clear(); return; }
        String dim = mc.level.dimension().location().toString();
        Set<BlockPos> now = new HashSet<>();
        for (var g : GateClientState.gates()) {
            if (dim.equals(g.dimFrom())) now.add(g.from());
            if (dim.equals(g.dimTo())) now.add(g.to());
        }
        now.removeIf(p -> !(mc.level.getBlockEntity(p.below()) instanceof FoldControllerBlockEntity));
        PLAYING.entrySet().removeIf(e -> {
            if (now.contains(e.getKey()) && !e.getValue().isStopped()) return false;
            e.getValue().open = false;
            return true;
        });
        for (BlockPos p : now)
            PLAYING.computeIfAbsent(p, k -> { FoldPortalHum h = new FoldPortalHum(k); mc.getSoundManager().play(h); return h; });
    }
}
