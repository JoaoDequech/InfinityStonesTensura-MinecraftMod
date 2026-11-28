package com.infinitystones.tensura.client.wheel;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Client-side volatile state for open gates. Read by the renderer and the gate list screen.
 */
public final class GateClientState {

    public static volatile List<GatePayloads.GateEntry> gateList = List.of();
    private static final List<GatePayloads.GateSync> activeGates = new CopyOnWriteArrayList<>();

    public static void syncGate(GatePayloads.GateSync sync) {
        activeGates.removeIf(g -> g.id().equals(sync.id()));
        activeGates.add(sync);
    }

    public static void removeGate(UUID id) {
        activeGates.removeIf(g -> g.id().equals(id));
    }

    public static List<GatePayloads.GateSync> gates() {
        return new ArrayList<>(activeGates);
    }

    private GateClientState() {}
}