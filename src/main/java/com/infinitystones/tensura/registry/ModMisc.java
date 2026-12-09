package com.infinitystones.tensura.registry;

import com.google.common.collect.ImmutableSet;
import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Particle type, Soul Guardian villager and the two original creative tabs. */
public final class ModMisc {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, InfinityStones.MOD_ID);
    public static final DeferredRegister<PoiType> POI = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, InfinityStones.MOD_ID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, InfinityStones.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, InfinityStones.MOD_ID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHOCKWAVE =
            PARTICLES.register("shockwave", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPARK_COLORED =
            PARTICLES.register("spark_colored", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PLASMA_ORBIT =
            PARTICLES.register("plasma_orbit", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STARDUST_SUCK =
            PARTICLES.register("stardust_suck", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EMBER_DROP =
            PARTICLES.register("ember_drop", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHOCKWAVE_RING =
            PARTICLES.register("shockwave_ring", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FEAR_WHISPER =
            PARTICLES.register("fear_whisper", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VOID_WISP =
            PARTICLES.register("void_wisp", () -> new SimpleParticleType(true));

    // Original addon: soul_guardian POI on the command block, librarian work sound.
    public static final DeferredHolder<PoiType, PoiType> SOUL_GUARDIAN_POI = POI.register("soul_guardian",
            () -> new PoiType(ImmutableSet.copyOf(Blocks.COMMAND_BLOCK.getStateDefinition().getPossibleStates()), 1, 1));
    public static final DeferredHolder<VillagerProfession, VillagerProfession> SOUL_GUARDIAN = PROFESSIONS.register("soul_guardian",
            () -> new VillagerProfession("soul_guardian",
                    holder -> holder.is(SOUL_GUARDIAN_POI.getKey()), holder -> holder.is(SOUL_GUARDIAN_POI.getKey()),
                    com.google.common.collect.ImmutableSet.of(), com.google.common.collect.ImmutableSet.of(),
                    SoundEvents.VILLAGER_WORK_LIBRARIAN));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB_MAIN = TABS.register("infinity", () -> tab(
            "Infinity Stone Core", "infinity:infinity_gauntlet", TabSections.MAIN));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB_RESOURCES = TABS.register("infinity_resources", () -> tab(
            "Infinity Stone Core Resources", "infinity:hammer", TabSections.RESOURCES));

    private static CreativeModeTab tab(String title, String icon, List<TabSections.Section> sections) {
        return CreativeModeTab.builder()
                .title(Component.literal(title))
                .icon(() -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(icon))))
                .displayItems((params, out) -> TabSections.fill(out, sections))
                .build();
    }

    private ModMisc() {}
}
