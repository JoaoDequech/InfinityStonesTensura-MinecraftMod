package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Designed machine sounds of the Reality line (notes/create/sfx/realityfx.py). */
public final class RealitySounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, InfinityStones.MOD_ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTILLER_LOOP = reg("machine.aether_distiller_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTILLER_BATCH = reg("machine.aether_distiller_batch");
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTILLER_FEED = reg("machine.aether_distiller_feed");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN_LOOP = reg("machine.reality_fan_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN_CATALYST = reg("machine.reality_fan_catalyst");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNCRAFTER_LOOP = reg("machine.uncrafter_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNCRAFTER_START = reg("machine.uncrafter_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNCRAFTER_SHATTER = reg("machine.uncrafter_shatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNCRAFTER_DONE = reg("machine.uncrafter_done");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRESS_STAMP = reg("machine.rewrite_press_stamp");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHROMA_LOOP = reg("machine.chroma_mixer_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHROMA_DONE = reg("machine.chroma_mixer_done");
    public static final DeferredHolder<SoundEvent, SoundEvent> LATHE_LOOP = reg("machine.form_lathe_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> LATHE_CUT = reg("machine.form_lathe_cut");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_PASS = reg("machine.phase_chute_pass");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_ARRIVE = reg("machine.phase_chute_arrive");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHROMA_POUR = reg("machine.chroma_mixer_pour");
    public static final DeferredHolder<SoundEvent, SoundEvent> LATHE_CLAMP = reg("machine.form_lathe_clamp");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRANSMUTER_LOOP = reg("machine.transmuter_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRANSMUTER_DONE = reg("machine.transmuter_done");
    public static final DeferredHolder<SoundEvent, SoundEvent> GROVE_LOOP = reg("machine.genesis_grove_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> GROVE_PULSE = reg("machine.genesis_grove_pulse");
    public static final DeferredHolder<SoundEvent, SoundEvent> ILLUSION_SHIFT = reg("machine.illusion_projector_shift");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAW_LOOP = reg("machine.law_pylon_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAW_DECREE = reg("machine.law_pylon_decree");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAW_FADE = reg("machine.law_pylon_fade");
    public static final DeferredHolder<SoundEvent, SoundEvent> PAINTER_LOOP = reg("machine.biome_painter_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> PAINTER_STROKE = reg("machine.biome_painter_stroke");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRINTER_LOOP = reg("machine.matter_printer_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRINTER_DONE = reg("machine.matter_printer_done");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRINTER_SCAN = reg("machine.matter_printer_scan");

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(InfinityStones.id(id)));
    }

    private RealitySounds() {}
}
