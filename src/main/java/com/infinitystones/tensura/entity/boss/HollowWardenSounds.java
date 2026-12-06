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

    // --- Power sounds (designed per effect, notes/1.1.0/sounds/hollow-warden/design.py) ---
    public static final DeferredHolder<SoundEvent, SoundEvent> INTRO_RISE =
            register("entity.hollow_warden.intro_rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROAR_LAYER =
            register("entity.hollow_warden.roar_layer");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARGE_POWER =
            register("entity.hollow_warden.charge_power");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_POWER =
            register("entity.hollow_warden.impact_power");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIND_LAMENT =
            register("entity.hollow_warden.mind_lament");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIND_WAVE =
            register("entity.hollow_warden.mind_wave");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIME_CHARGE =
            register("entity.hollow_warden.time_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIME_FREEZE =
            register("entity.hollow_warden.time_freeze");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_CHARGE =
            register("entity.hollow_warden.space_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_BLINK =
            register("entity.hollow_warden.space_blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_SLAM =
            register("entity.hollow_warden.space_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> REALITY_CHARGE =
            register("entity.hollow_warden.reality_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> REALITY_BEAM =
            register("entity.hollow_warden.reality_beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_DRAIN =
            register("entity.hollow_warden.soul_drain");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_HEAL =
            register("entity.hollow_warden.soul_heal");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEM_SHATTER =
            register("entity.hollow_warden.gem_shatter");

    public static final DeferredHolder<SoundEvent, SoundEvent> SWING_HEAVY =
            register("entity.hollow_warden.swing_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEATH_TOLL =
            register("entity.hollow_warden.death_toll");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_CHOIR =
            register("entity.hollow_warden.phase_choir");
    public static final DeferredHolder<SoundEvent, SoundEvent> RITUAL =
            register("entity.hollow_warden.ritual");

    // --- Domain stingers, one per stone (round 4) ---
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_REALITY =
            register("entity.hollow_warden.domain_reality");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_TIME =
            register("entity.hollow_warden.domain_time");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_SPACE =
            register("entity.hollow_warden.domain_space");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_MIND =
            register("entity.hollow_warden.domain_mind");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_POWER =
            register("entity.hollow_warden.domain_power");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_SOUL =
            register("entity.hollow_warden.domain_soul");
    public static final DeferredHolder<SoundEvent, SoundEvent> DASH_WHOOSH =
            register("entity.hollow_warden.dash_whoosh");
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