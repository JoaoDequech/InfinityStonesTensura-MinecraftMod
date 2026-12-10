package com.infinitystones.tensura.compat.create.reality;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

/** The rules a Law Pylon can write over its area. "strong" laws burn Aether twice as fast. */
public enum Law {
    FLIGHT("flight", true, null, 0),
    SANCTUARY("sanctuary", true, null, 0),
    NO_PVP("no_pvp", false, null, 0),
    NO_FALL("no_fall", false, null, 0),
    LOW_GRAVITY("low_gravity", false, MobEffects.SLOW_FALLING, 0),
    SWIFTNESS("swiftness", false, MobEffects.MOVEMENT_SPEED, 1),
    HASTE("haste", false, MobEffects.DIG_SPEED, 1),
    REGENERATION("regeneration", true, MobEffects.REGENERATION, 0),
    NIGHT_SIGHT("night_sight", false, MobEffects.NIGHT_VISION, 0),
    WATER_BREATHING("water_breathing", false, MobEffects.WATER_BREATHING, 0),
    BLINDNESS("blindness", false, MobEffects.BLINDNESS, 0),
    SLUGGISH("sluggish", false, MobEffects.MOVEMENT_SLOWDOWN, 1),
    REVEAL("reveal", false, MobEffects.GLOWING, 0),
    NO_SPAWNS("no_spawns", false, null, 0),
    PACIFY("pacify", false, null, 0),
    FLOATING_ITEMS("floating_items", false, null, 0),
    NO_TRAMPLING("no_trampling", false, null, 0);

    public final String id;
    public final boolean strong;
    public final Holder<MobEffect> effect;
    public final int amp;

    Law(String id, boolean strong, Holder<MobEffect> effect, int amp) { this.id = id; this.strong = strong; this.effect = effect; this.amp = amp; }

    /** Laws that act on players (the target setting picks which players); the rest act on the world. */
    public boolean onPlayers() { return this != NO_SPAWNS && this != PACIFY && this != FLOATING_ITEMS && this != NO_TRAMPLING; }

    public static Law byIndex(int i) { Law[] v = values(); return v[Math.floorMod(i, v.length)]; }
}
