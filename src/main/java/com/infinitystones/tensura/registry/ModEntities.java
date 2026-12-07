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

    public static final DeferredHolder<EntityType<?>, EntityType<com.infinitystones.tensura.entity.boss.TitanEntity>> TITAN =
            ENTITIES.register("titan", () ->
                    EntityType.Builder.of(com.infinitystones.tensura.entity.boss.TitanEntity::new, MobCategory.MONSTER)
                            .sized(2.6f, 4.3f)
                            .clientTrackingRange(128)
                            .updateInterval(2)
                            .fireImmune()
                            .build(InfinityStones.MOD_ID + ":titan"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.infinitystones.tensura.entity.boss.ClockmakerEntity>> CLOCKMAKER =
            ENTITIES.register("clockmaker", () ->
                    EntityType.Builder.of(com.infinitystones.tensura.entity.boss.ClockmakerEntity::new, MobCategory.MONSTER)
                            .sized(1.1f, 3.7f)
                            .clientTrackingRange(128)
                            .updateInterval(2)
                            .fireImmune()
                            .build(InfinityStones.MOD_ID + ":clockmaker"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.infinitystones.tensura.entity.boss.RiftWardenEntity>> RIFT_WARDEN =
            ENTITIES.register("rift_warden", () ->
                    EntityType.Builder.of(com.infinitystones.tensura.entity.boss.RiftWardenEntity::new, MobCategory.MONSTER)
                            .sized(1.2f, 3.6f)
                            .clientTrackingRange(128)
                            .updateInterval(2)
                            .fireImmune()
                            .build(InfinityStones.MOD_ID + ":rift_warden"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.infinitystones.tensura.entity.boss.CrimsonWeaverEntity>> CRIMSON_WEAVER =
            ENTITIES.register("crimson_weaver", () ->
                    EntityType.Builder.of(com.infinitystones.tensura.entity.boss.CrimsonWeaverEntity::new, MobCategory.MONSTER)
                            .sized(1.2f, 3.4f)
                            .clientTrackingRange(128)
                            .updateInterval(2)
                            .fireImmune()
                            .build(InfinityStones.MOD_ID + ":crimson_weaver"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.infinitystones.tensura.entity.boss.WhisperingOracleEntity>> WHISPERING_ORACLE =
            ENTITIES.register("whispering_oracle", () ->
                    EntityType.Builder.of(com.infinitystones.tensura.entity.boss.WhisperingOracleEntity::new, MobCategory.MONSTER)
                            .sized(1.1f, 3.6f)
                            .clientTrackingRange(128)
                            .updateInterval(2)
                            .fireImmune()
                            .build(InfinityStones.MOD_ID + ":whispering_oracle"));

    /** Boss loot and eggs (hand-written; ModItems is generated). */
    public static final net.neoforged.neoforge.registries.DeferredRegister.Items BOSS_ITEMS =
            net.neoforged.neoforge.registries.DeferredRegister.createItems(InfinityStones.MOD_ID);
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> TITAN_CORE = BOSS_ITEMS.register("titan_core",
            () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> MOLTEN_CHAIN_LINK = BOSS_ITEMS.register("molten_chain_link",
            () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> TITAN_SPAWN_EGG = BOSS_ITEMS.register("titan_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(TITAN, 0x2A2430, 0xA040FF, new net.minecraft.world.item.Item.Properties()));

    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> CLOCKWORK_HEART = BOSS_ITEMS.register("clockwork_heart",
            () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> CLOCKMAKER_SPAWN_EGG = BOSS_ITEMS.register("clockmaker_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(CLOCKMAKER, 0x1A3430, 0x40FF70, new net.minecraft.world.item.Item.Properties()));

    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> RIFT_HEART = BOSS_ITEMS.register("rift_heart",
            () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> RIFT_WARDEN_SPAWN_EGG = BOSS_ITEMS.register("rift_warden_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(RIFT_WARDEN, 0x161A3A, 0x3C8CFF, new net.minecraft.world.item.Item.Properties()));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> WEAVER_SPOOL = BOSS_ITEMS.register("weaver_spool",
            () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> CRIMSON_WEAVER_SPAWN_EGG = BOSS_ITEMS.register("crimson_weaver_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(CRIMSON_WEAVER, 0x2A0810, 0xE0203A, new net.minecraft.world.item.Item.Properties()));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> ORACLE_LENS = BOSS_ITEMS.register("oracle_lens",
            () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> WHISPERING_ORACLE_SPAWN_EGG = BOSS_ITEMS.register("whispering_oracle_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(WHISPERING_ORACLE, 0x221C40, 0xFFD040, new net.minecraft.world.item.Item.Properties()));

    /** Called once from the mod constructor. */
    public static void init(IEventBus bus) {
        ENTITIES.register(bus);
        BOSS_ITEMS.register(bus);
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(HOLLOW_WARDEN.get(), HollowWardenEntity.createAttributes().build());
        event.put(TITAN.get(), com.infinitystones.tensura.entity.boss.TitanEntity.createAttributes().build());
        event.put(CLOCKMAKER.get(), com.infinitystones.tensura.entity.boss.ClockmakerEntity.createAttributes().build());
        event.put(RIFT_WARDEN.get(), com.infinitystones.tensura.entity.boss.RiftWardenEntity.createAttributes().build());
        event.put(CRIMSON_WEAVER.get(), com.infinitystones.tensura.entity.boss.CrimsonWeaverEntity.createAttributes().build());
        event.put(WHISPERING_ORACLE.get(), com.infinitystones.tensura.entity.boss.WhisperingOracleEntity.createAttributes().build());
    }
}