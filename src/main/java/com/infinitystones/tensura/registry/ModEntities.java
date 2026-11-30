package com.infinitystones.tensura.registry;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.HollowWardenEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, InfinityStones.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<HollowWardenEntity>> HOLLOW_WARDEN =
            ENTITIES.register("hollow_warden", () ->
                    EntityType.Builder.of(HollowWardenEntity::new, MobCategory.MONSTER)
                            .sized(2.0f, 14.0f)
                            .clientTrackingRange(128)
                            .updateInterval(3)
                            .fireImmune()
                            .build(InfinityStones.MOD_ID + ":hollow_warden"));

    /** Called once from the mod constructor. */
    public static void init(IEventBus bus) {
        ENTITIES.register(bus);
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(HOLLOW_WARDEN.get(), HollowWardenEntity.createAttributes().build());
    }
}