package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * Registers Create-conditional block entities. Only populated when Create is loaded;
 * the deferred register is attached to the mod bus by {@link CreateRegistrar}.
 */
public final class CreateMachineBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, InfinityStones.MOD_ID);

    @SuppressWarnings("ConstantConditions")
    public static final Supplier<BlockEntityType<CosmicReactorBlockEntity>> COSMIC_REACTOR =
            BLOCK_ENTITY_TYPES.register("cosmic_reactor", () ->
                    BlockEntityType.Builder.<CosmicReactorBlockEntity>of(
                                    (pos, state) -> new CosmicReactorBlockEntity(CreateMachineBlockEntities.COSMIC_REACTOR.get(), pos, state),
                                    CreateBlocks.COSMIC_REACTOR_BLOCK.get())
                            .build(null));

    @SuppressWarnings("ConstantConditions")
    public static final Supplier<BlockEntityType<StellarCrucibleBlockEntity>> STELLAR_CRUCIBLE =
            BLOCK_ENTITY_TYPES.register("stellar_crucible", () ->
                    BlockEntityType.Builder.<StellarCrucibleBlockEntity>of(
                                    (pos, state) -> new StellarCrucibleBlockEntity(CreateMachineBlockEntities.STELLAR_CRUCIBLE.get(), pos, state),
                                    CreateBlocks.STELLAR_CRUCIBLE_BLOCK.get())
                            .build(null));

    private CreateMachineBlockEntities() {}
}