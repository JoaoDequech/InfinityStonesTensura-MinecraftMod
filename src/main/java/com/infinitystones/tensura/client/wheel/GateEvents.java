package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Hooks the gate tick into the server loop and cleans up on player logout.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class GateEvents {

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post e) {
        GateService.tick();
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        GateService.cleanupPlayer(e.getEntity().getUUID());
    }

    private GateEvents() {}
}