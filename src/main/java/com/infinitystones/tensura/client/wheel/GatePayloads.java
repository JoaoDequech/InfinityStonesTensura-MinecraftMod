package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Network layer for the destination gate feature. All payload names are neutral.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class GatePayloads {

    /** Client → server: request to open a gate targeting saved coordinates. */
    /** useDefault: the dimension's default point (x/y/z ignored); autoY: y ignored, the server finds the floor. */
    public record OpenRequest(int stone, String node, String dimension, double x, double y, double z, boolean useDefault, boolean autoY) implements CustomPacketPayload {
        public static final Type<OpenRequest> TYPE = new Type<>(InfinityStones.id("gate_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenRequest> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeVarInt(m.stone);
                    buf.writeUtf(m.node, 64);
                    buf.writeUtf(m.dimension, 256);
                    buf.writeDouble(m.x);
                    buf.writeDouble(m.y);
                    buf.writeDouble(m.z);
                    buf.writeBoolean(m.useDefault);
                    buf.writeBoolean(m.autoY);
                },
                buf -> new OpenRequest(buf.readVarInt(), buf.readUtf(64), buf.readUtf(256),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean(), buf.readBoolean()));
        @Override public Type<OpenRequest> type() { return TYPE; }
    }

    /** Client → server: close an open gate by its id. */
    public record CloseRequest(UUID gateId) implements CustomPacketPayload {
        public static final Type<CloseRequest> TYPE = new Type<>(InfinityStones.id("gate_close"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CloseRequest> CODEC = StreamCodec.of(
                (buf, m) -> buf.writeUUID(m.gateId),
                buf -> new CloseRequest(buf.readUUID()));
        @Override public Type<CloseRequest> type() { return TYPE; }
    }

    /** One entry in the player's open-gate list. */
    public record GateEntry(UUID id, String dimension, int x, int y, int z, long openedAt) {}

    /** Server → client: list of currently open gates owned by this player. */
    public record GateList(List<GateEntry> entries) implements CustomPacketPayload {
        public static final Type<GateList> TYPE = new Type<>(InfinityStones.id("gate_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GateList> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeVarInt(m.entries.size());
                    for (GateEntry e : m.entries) {
                        buf.writeUUID(e.id);
                        buf.writeUtf(e.dimension, 256);
                        buf.writeInt(e.x);
                        buf.writeInt(e.y);
                        buf.writeInt(e.z);
                        buf.writeLong(e.openedAt);
                    }
                },
                buf -> {
                    int n = buf.readVarInt();
                    var list = new ArrayList<GateEntry>(n);
                    for (int i = 0; i < n; i++)
                        list.add(new GateEntry(buf.readUUID(), buf.readUtf(256),
                                buf.readInt(), buf.readInt(), buf.readInt(), buf.readLong()));
                    return new GateList(list);
                });
        @Override public Type<GateList> type() { return TYPE; }
    }

    /** Server → nearby clients: spawn/update a gate pair visual at both ends. */
    /** fnx/fnz, tnx/tnz: horizontal facing (normal) of each portal, for the client rift renderer; openedAt in game ticks. */
    public record GateSync(UUID id, BlockPos from, BlockPos to, String dimFrom, String dimTo, UUID owner,
                           float fnx, float fnz, float tnx, float tnz, long openedAt) implements CustomPacketPayload {
        public static final Type<GateSync> TYPE = new Type<>(InfinityStones.id("gate_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GateSync> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeUUID(m.id);
                    buf.writeInt(m.from.getX()); buf.writeInt(m.from.getY()); buf.writeInt(m.from.getZ());
                    buf.writeInt(m.to.getX()); buf.writeInt(m.to.getY()); buf.writeInt(m.to.getZ());
                    buf.writeUtf(m.dimFrom, 256);
                    buf.writeUtf(m.dimTo, 256);
                    buf.writeUUID(m.owner);
                    buf.writeFloat(m.fnx); buf.writeFloat(m.fnz); buf.writeFloat(m.tnx); buf.writeFloat(m.tnz);
                    buf.writeLong(m.openedAt);
                },
                buf -> new GateSync(buf.readUUID(),
                        new BlockPos(buf.readInt(), buf.readInt(), buf.readInt()),
                        new BlockPos(buf.readInt(), buf.readInt(), buf.readInt()),
                        buf.readUtf(256), buf.readUtf(256), buf.readUUID(),
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readLong()));
        @Override public Type<GateSync> type() { return TYPE; }
    }

    /** Server → nearby clients: remove a gate pair visual. */
    public record GateRemove(UUID id) implements CustomPacketPayload {
        public static final Type<GateRemove> TYPE = new Type<>(InfinityStones.id("gate_remove"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GateRemove> CODEC = StreamCodec.of(
                (buf, m) -> buf.writeUUID(m.id),
                buf -> new GateRemove(buf.readUUID()));
        @Override public Type<GateRemove> type() { return TYPE; }
    }

    /** Server → the entity that just crossed a portal: screen effect. */
    public record Traversed() implements CustomPacketPayload {
        public static final Type<Traversed> TYPE = new Type<>(InfinityStones.id("gate_traversed"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Traversed> CODEC = StreamCodec.unit(new Traversed());
        @Override public Type<Traversed> type() { return TYPE; }
    }

    private GatePayloads() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1").optional();
        r.playToServer(OpenRequest.TYPE, OpenRequest.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) GateService.handleOpen(sp, m);
        }));
        r.playToServer(CloseRequest.TYPE, CloseRequest.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) GateService.handleClose(sp, m.gateId());
        }));
        r.playToClient(GateList.TYPE, GateList.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateClientState.gateList = m.entries()));
        r.playToClient(GateSync.TYPE, GateSync.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateClientState.syncGate(m)));
        r.playToClient(Traversed.TYPE, Traversed.CODEC, (m, ctx) -> ctx.enqueueWork(GateFx::traversed));
        r.playToClient(GateRemove.TYPE, GateRemove.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateClientState.removeGate(m.id())));
    }
}