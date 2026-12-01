package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Sound events for the Stellar Crucible. Registered only when Create is present,
 * but the SoundEvents themselves are vanilla objects and do not depend on Create classes.
 */
public final class StellarCrucibleSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, InfinityStones.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_ACTIVATE = register("crucible_activate");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_BEAM = register("crucible_beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_COMPLETE = register("crucible_complete");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_HUM_LOW = register("crucible_hum_low");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_HUM_MED = register("crucible_hum_med");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_HUM_HIGH = register("crucible_hum_high");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_OVERLOAD = register("crucible_overload");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_SHUTDOWN = register("crucible_shutdown");

    public static final DeferredHolder<SoundEvent, SoundEvent> COSMIC_REACTOR_HUM = register("cosmic_reactor_hum");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(InfinityStones.MOD_ID, name)));
    }

    private StellarCrucibleSounds() {}
}