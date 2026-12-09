package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.InfinityStones;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

/** Moving parts of the Space-line machines; created at mod construction so Flywheel bakes them with the other models. */
public final class SpacePartials {
    public static PartialModel EMITTER, ROTOR, DUST, NEEDLE, IRIS, CLAW, RING;

    public static void init() {
        EMITTER = PartialModel.of(InfinityStones.id("block/space/ring_emitter"));
        ROTOR = PartialModel.of(InfinityStones.id("block/space/condenser_rotor"));
        DUST = PartialModel.of(InfinityStones.id("block/space/condenser_dust"));
        NEEDLE = PartialModel.of(InfinityStones.id("block/space/condenser_needle"));
        IRIS = PartialModel.of(InfinityStones.id("block/space/controller_iris"));
        CLAW = PartialModel.of(InfinityStones.id("block/space/socket_claw"));
        RING = PartialModel.of(InfinityStones.id("block/space/socket_ring"));
    }

    private SpacePartials() {}
}
