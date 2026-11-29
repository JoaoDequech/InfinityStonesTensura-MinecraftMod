package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CreateCompat;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Client-side registration for Create-conditional renderers and model layers.
 * Only active when Create is loaded; gated by {@link CreateCompat#isLoaded()}.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class CreateClientRegistrar {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (!CreateCompat.isLoaded()) return;
        event.registerBlockEntityRenderer(
                CreateMachineBlockEntities.STELLAR_CRUCIBLE.get(),
                StellarCrucibleRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        if (!CreateCompat.isLoaded()) return;
        event.registerLayerDefinition(StellarCrucibleModel.LAYER, StellarCrucibleModel::layer);
    }

    private CreateClientRegistrar() {}
}