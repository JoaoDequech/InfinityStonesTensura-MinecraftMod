package com.infinitystones.tensura.compat.create.client;

import com.simibubi.create.content.contraptions.actors.trainControls.ControlsHandler;
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsInputPacket;

/** Lab only: presses train keys for the controls the player is using (Create reads the physical keyboard itself). */
public final class LabTrain {
    private LabTrain() {}

    /** keys: indexes of Create's control keys (0 forward, 1 back, 2 left, 3 right). False when not controlling a train. */
    public static boolean press(java.util.List<Integer> keys) {
        var e = ControlsHandler.getContraption();
        var pos = ControlsHandler.getControlsPos();
        if (e == null || pos == null) return false;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new ControlsInputPacket(keys, true, e.getId(), pos, false));
        return true;
    }
}
