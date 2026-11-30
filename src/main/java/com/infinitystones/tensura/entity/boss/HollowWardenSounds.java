package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sound events for The Hollow Warden boss and the Hollow Sanctum arena.
 * Audio files live under assets/infinity/sounds/entity/hollow_warden/ and
 * assets/infinity/sounds/ambient/hollow_sanctum/.
 */
public final class HollowWardenSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, InfinityStones.MOD_ID);

    // --- Boss entity sounds ---
    public static final DeferredHolder<SoundEvent, SoundEvent> ROAR =
            register("entity.hollow_warden.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATTACK_SLAM =
            register("entity.hollow_warden.attack_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATTACK_TELEPORT =
            register("entity.hollow_warden.attack_teleport");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATTACK_WHISPER =
            register("entity.hollow_warden.attack_whisper");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATTACK_VOID_BLAST =
            register("entity.hollow_warden.attack_void_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_TRANSITION =
            register("entity.hollow_warden.phase_transition");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEATH =
            register("entity.hollow_warden.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> HURT =
            register("entity.hollow_warden.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT =
            register("entity.hollow_warden.ambient");

    // --- Arena ambience ---
    public static final DeferredHolder<SoundEvent, SoundEvent> ARENA_DRONE =
            register("ambient.hollow_sanctum.drone");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARENA_WHISPERS =
            register("ambient.hollow_sanctum.whispers");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARENA_METAL_CREAK =
            register("ambient.hollow_sanctum.metal_creak");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () ->
                SoundEvent.createVariableRangeEvent(InfinityStones.id(name)));
    }

    private HollowWardenSounds() {}
}