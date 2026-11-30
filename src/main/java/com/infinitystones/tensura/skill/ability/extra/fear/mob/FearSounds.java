package com.infinitystones.tensura.skill.ability.extra.fear.mob;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Synthesised sound events of the creatures (assets/infinity/sounds/fear_*.ogg). */
public final class FearSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, InfinityStones.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SCREAM_A = reg("fear_scream_a");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCREAM_B = reg("fear_scream_b");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCREAM_LOW = reg("fear_scream_low");
    public static final DeferredHolder<SoundEvent, SoundEvent> BREATH = reg("fear_breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHISPER = reg("fear_whisper");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLICK = reg("fear_click");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVO = reg("fear_servo");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUELCH = reg("fear_squelch");
    public static final DeferredHolder<SoundEvent, SoundEvent> STINGER = reg("fear_stinger");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE = reg("fear_drone");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHANT = reg("fear_chant");
    public static final DeferredHolder<SoundEvent, SoundEvent> RATTLE = reg("fear_rattle");

    // --- ambient / scene sounds (assets/infinity/sounds/fear_*.ogg, commit e6ad455) ---
    public static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_DRONE = reg("fear_ambient_drone");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT_SLOW = reg("fear_heartbeat_slow");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHISPER_LAYER = reg("fear_whisper_layer");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_HOLLOW = reg("fear_wind_hollow");
    public static final DeferredHolder<SoundEvent, SoundEvent> METAL_CREAK = reg("fear_metal_creak");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLASS_TINKLE = reg("fear_glass_tinkle");
    public static final DeferredHolder<SoundEvent, SoundEvent> APPARITION_APPEAR = reg("fear_apparition_appear");
    public static final DeferredHolder<SoundEvent, SoundEvent> APPARITION_VANISH = reg("fear_apparition_vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> MONSTER_IDLE = reg("fear_monster_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> MONSTER_ALERT = reg("fear_monster_alert");
    public static final DeferredHolder<SoundEvent, SoundEvent> MONSTER_CHASE = reg("fear_monster_chase");
    public static final DeferredHolder<SoundEvent, SoundEvent> MONSTER_ATTACK = reg("fear_monster_attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> MONSTER_DEATH = reg("fear_monster_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_ENTER = reg("fear_portal_enter");
    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_EXIT = reg("fear_portal_exit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCENE_TRANSITION = reg("fear_scene_transition");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPSCARE_STINGER = reg("fear_jumpscare_stinger");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAFE_ZONE = reg("fear_safe_zone");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEMON_ROAR = reg("fear_demon_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEMON_LAUGH = reg("fear_demon_laugh");

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(InfinityStones.id(name)));
    }

    private FearSounds() {}
}
