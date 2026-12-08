package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Each stone guardian's own sound design (synthesised by notes/1.2.0/sfx/bossfx.py, sounds {@code infinity:boss.<theme>.<cat>}).
 * The guardians' code still names the vanilla event that describes the kind of sound it wants
 * ({@code SoundEvents.GENERIC_EXPLODE}, {@code CHAIN_BREAK}, ...); {@link #t} swaps it for that guardian's version of the
 * same kind. A vanilla event with no category is played as is.
 */
public final class BossSounds {
    private BossSounds() {}

    public enum Theme {
        TITAN("titan"), CLOCK("clockmaker"), RIFT("rift_warden"), WEAVER("crimson_weaver"), ORACLE("whispering_oracle"), HOLLOW("hollow_warden");
        final String key;
        Theme(String key) { this.key = key; }
    }

    private static final String[] CATS = {"boom", "blast", "swing", "warp", "tick", "shatter", "chime", "charge", "fade", "hum",
            "impact", "chain", "roar", "cast", "liquid", "distort"};

    /** vanilla sound id path → category */
    private static final Map<String, String> KIND = new HashMap<>();
    private static final Map<Theme, Map<String, SoundEvent>> EVENTS = new EnumMap<>(Theme.class);

    private static void kind(String cat, String... paths) { for (String p : paths) KIND.put(p, cat); }

    static {
        kind("boom", "entity.generic.explode", "entity.lightning_bolt.thunder", "entity.wither.spawn", "block.respawn_anchor.deplete");
        kind("blast", "entity.warden.sonic_boom", "entity.blaze.shoot", "entity.shulker.shoot", "item.firecharge.use");
        kind("swing", "entity.player.attack.sweep", "entity.player.attack.strong", "entity.player.attack.knockback", "item.trident.throw",
                "entity.iron_golem.attack");
        kind("warp", "entity.enderman.teleport", "block.portal.trigger", "block.portal.ambient", "entity.illusioner.mirror_move",
                "block.end_portal.spawn", "entity.enderman.ambient");
        kind("tick", "block.note_block.hat");
        kind("shatter", "block.glass.break", "block.amethyst_block.break", "block.amethyst_cluster.break", "block.amethyst_block.hit",
                "block.basalt.break", "block.pointed_dripstone.land", "block.pointed_dripstone.fall");
        kind("chime", "block.bell.use", "block.amethyst_block.chime", "block.amethyst_block.resonate", "block.amethyst_cluster.place");
        kind("charge", "block.beacon.activate", "block.beacon.power_select", "block.respawn_anchor.charge", "entity.evoker.prepare_attack",
                "entity.evoker.prepare_summon", "entity.illusioner.prepare_mirror", "entity.warden.sonic_charge", "block.end_portal_frame.fill",
                "block.respawn_anchor.set_spawn");
        kind("fade", "block.beacon.deactivate", "block.fire.extinguish", "block.lava.extinguish");
        kind("hum", "block.beacon.ambient", "block.conduit.ambient.short", "ambient.soul_sand_valley.mood", "entity.warden.heartbeat");
        kind("impact", "block.anvil.land", "block.anvil.place", "entity.ravager.step", "block.stone.place", "block.iron_door.close",
                "block.sand.break", "block.sand.fall", "block.sand.step");
        kind("chain", "block.chain.place", "block.chain.break", "block.chain.hit", "entity.fishing_bobber.retrieve");
        kind("roar", "entity.ravager.roar", "entity.hoglin.angry", "entity.ravager.stunned", "entity.ravager.death", "block.sculk_shrieker.shriek",
                "entity.elder_guardian.curse");
        kind("cast", "entity.illusioner.cast_spell", "entity.evoker.cast_spell", "entity.evoker_fangs.attack", "entity.witch.celebrate",
                "particle.soul_escape", "entity.allay.ambient_without_item", "block.brewing_stand.brew", "item.book.page_turn", "block.sculk_vein.place");
        kind("liquid", "block.lava.ambient", "block.lava.pop", "item.bucket.fill_lava", "item.bucket.empty_lava", "weather.rain.above");
        // used only by the Hollow Warden
        kind("roar", "entity.warden.roar", "entity.ghast.scream", "entity.ender_dragon.growl");
        kind("boom", "entity.wither.death", "item.trident.thunder");
        kind("tick", "entity.warden.tendril_clicks");
        kind("warp", "entity.warden.emerge");
        kind("impact", "item.mace.smash_ground_heavy", "entity.warden.step");
        kind("swing", "item.mace.smash_air", "entity.breeze.jump");
        kind("cast", "item.totem.use");
        kind("fade", "block.conduit.deactivate");
        kind("chime", "block.bell.resonate");
        for (Theme th : Theme.values()) {
            Map<String, SoundEvent> m = new HashMap<>();
            for (String c : CATS) m.put(c, SoundEvent.createVariableRangeEvent(InfinityStones.id("boss." + th.key + "." + c)));
            EVENTS.put(th, m);
        }
    }

    /** That guardian's version of the kind of sound {@code vanilla} stands for (or {@code vanilla} itself). */
    public static SoundEvent t(Theme th, SoundEvent vanilla) {
        ResourceLocation id = BuiltInRegistries.SOUND_EVENT.getKey(vanilla);
        String cat = id == null ? null : KIND.get(id.getPath());
        return cat == null ? vanilla : EVENTS.get(th).get(cat);
    }

    public static SoundEvent t(Theme th, Holder<SoundEvent> vanilla) { return t(th, vanilla.value()); }

    /** A category directly, for new code. */
    public static SoundEvent of(Theme th, String cat) { return EVENTS.get(th).get(cat); }
}
