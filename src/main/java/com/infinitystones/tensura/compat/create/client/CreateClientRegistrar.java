package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CreateCompat;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.infinitystones.tensura.compat.create.StellarCrucibleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.HashMap;
import java.util.Map;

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
        event.registerBlockEntityRenderer(
                CreateMachineBlockEntities.COSMIC_REACTOR.get(),
                CosmicReactorRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        if (!CreateCompat.isLoaded()) return;
        event.registerLayerDefinition(StellarCrucibleModel.LAYER, StellarCrucibleModel::layer);
        event.registerLayerDefinition(CosmicReactorModel.LAYER, CosmicReactorModel::layer);
    }

    /** Active hum sound instances keyed by block position. */
    private static final Map<BlockPos, StellarCrucibleSoundInstance> ACTIVE_HUMS = new HashMap<>();

    /**
     * Client tick handler that manages StellarCrucibleSoundInstance lifecycle.
     * Starts a looping hum when a crucible enters WORKING/STARTING state and stops it
     * when the BE is removed or returns to IDLE/OVERLOADED. Runs every client tick.
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!CreateCompat.isLoaded()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ACTIVE_HUMS.values().forEach(StellarCrucibleSoundInstance::stopSound);
            ACTIVE_HUMS.clear();
            return;
        }

        // Stop sounds for removed or non-working BEs
        ACTIVE_HUMS.entrySet().removeIf(entry -> {
            BlockEntity be = mc.level.getBlockEntity(entry.getKey());
            if (!(be instanceof StellarCrucibleBlockEntity crucible)) {
                entry.getValue().stopSound();
                return true;
            }
            var state = crucible.getMachineState();
            boolean shouldHum = state == StellarCrucibleBlockEntity.MachineState.WORKING
                    || state == StellarCrucibleBlockEntity.MachineState.STARTING;
            if (!shouldHum) {
                entry.getValue().stopSound();
                return true;
            }
            return false;
        });

        // Start sounds for newly active BEs within render distance
        int range = 32;
        BlockPos playerPos = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
        for (int x = -range; x <= range; x += 4) {
            for (int y = -range; y <= range; y += 4) {
                for (int z = -range; z <= range; z += 4) {
                    BlockPos checkPos = playerPos.offset(x, y, z);
                    if (ACTIVE_HUMS.containsKey(checkPos)) continue;
                    BlockEntity be = mc.level.getBlockEntity(checkPos);
                    if (!(be instanceof StellarCrucibleBlockEntity crucible)) continue;
                    var state = crucible.getMachineState();
                    boolean shouldHum = state == StellarCrucibleBlockEntity.MachineState.WORKING
                            || state == StellarCrucibleBlockEntity.MachineState.STARTING;
                    if (shouldHum) {
                        StellarCrucibleSoundInstance sound = new StellarCrucibleSoundInstance(checkPos);
                        mc.getSoundManager().play(sound);
                        ACTIVE_HUMS.put(checkPos, sound);
                    }
                }
            }
        }
    }

    private CreateClientRegistrar() {}
}