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

    /** Gates just closed, kept for the implosion animation: sync + client game time it started closing. */
    public record Closing(GatePayloads.GateSync gate, long since) {}
    private static final List<Closing> closing = new CopyOnWriteArrayList<>();

    public static void removeGate(UUID id) {
        long now = System.currentTimeMillis();
        for (GatePayloads.GateSync g : activeGates) if (g.id().equals(id)) closing.add(new Closing(g, now));
        org.slf4j.LoggerFactory.getLogger("infinity/gate").info("gate {} closing on client, {} active, {} closing", id, activeGates.size(), closing.size());
        activeGates.removeIf(g -> g.id().equals(id));
    }

    /** since/now in wall-clock ms (the animation must play even if game time stalls). */
    static List<Closing> closing(long now) {
        closing.removeIf(c -> now - c.since() > GateRift.CLOSE_TICKS * 50 || now < c.since());
        return closing;
    }

    public static List<GatePayloads.GateSync> gates() {
        return new ArrayList<>(activeGates);
    }

    private GateClientState() {}
}