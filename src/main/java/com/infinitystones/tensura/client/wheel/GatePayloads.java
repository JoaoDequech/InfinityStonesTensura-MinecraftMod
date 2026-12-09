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
    public record OpenRequest(int stone, String node, String dimension, double x, double y, double z, boolean useDefault, boolean autoY, int size) implements CustomPacketPayload {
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
                    buf.writeVarInt(m.size);
                },
                buf -> new OpenRequest(buf.readVarInt(), buf.readUtf(64), buf.readUtf(256),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt()));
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
                           float fnx, float fnz, float tnx, float tnz, long openedAt, float size) implements CustomPacketPayload {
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
                    buf.writeFloat(m.size);
                },
                buf -> new GateSync(buf.readUUID(),
                        new BlockPos(buf.readInt(), buf.readInt(), buf.readInt()),
                        new BlockPos(buf.readInt(), buf.readInt(), buf.readInt()),
                        buf.readUtf(256), buf.readUtf(256), buf.readUUID(),
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readLong(), buf.readFloat()));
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

    /** One player standing near a portal end: offset from that end's block, body/head/pitch, walk speed, crouch. */
    public record Peer(UUID id, String name, float dx, float dy, float dz, float body, float head, float pitch, float walk, boolean crouch) {}

    /**
     * Server → players near the other end: who stands around one end of a gate (aroundFrom = around the "from" end),
     * so they can be drawn inside the portal when the far side can't be rendered live (other dimension, too far).
     */
    public record GatePeers(UUID gate, boolean aroundFrom, List<Peer> peers) implements CustomPacketPayload {
        public static final Type<GatePeers> TYPE = new Type<>(InfinityStones.id("gate_peers"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GatePeers> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeUUID(m.gate);
                    buf.writeBoolean(m.aroundFrom);
                    buf.writeVarInt(m.peers.size());
                    for (Peer p : m.peers) {
                        buf.writeUUID(p.id); buf.writeUtf(p.name, 16);
                        buf.writeFloat(p.dx); buf.writeFloat(p.dy); buf.writeFloat(p.dz);
                        buf.writeFloat(p.body); buf.writeFloat(p.head); buf.writeFloat(p.pitch); buf.writeFloat(p.walk);
                        buf.writeBoolean(p.crouch);
                    }
                },
                buf -> {
                    UUID gate = buf.readUUID();
                    boolean from = buf.readBoolean();
                    int n = buf.readVarInt();
                    if (n > 32) throw new IllegalArgumentException("too many gate peers: " + n);
                    var list = new ArrayList<Peer>(n);
                    for (int i = 0; i < n; i++)
                        list.add(new Peer(buf.readUUID(), buf.readUtf(16), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readBoolean()));
                    return new GatePeers(gate, from, list);
                });
        @Override public Type<GatePeers> type() { return TYPE; }
    }

    /**
     * Server → players near one end of a gate: the blocks around the OTHER end (radius r sideways, down/up vertically),
     * so the far side can be drawn inside the portal when it can't be rendered live. States are global block-state ids,
     * light is packed (sky << 4 | block) per block, sky = background/fog colour of that place right now.
     */
    public record GateBlocks(UUID gate, boolean aroundFrom, int r, int down, int up, int[] states, byte[] light, int sky, String biome)
            implements CustomPacketPayload {
        public static final Type<GateBlocks> TYPE = new Type<>(InfinityStones.id("gate_blocks"));
        public static final int MAX_R = 12, MAX_H = 16;
        public static final StreamCodec<RegistryFriendlyByteBuf, GateBlocks> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeUUID(m.gate); buf.writeBoolean(m.aroundFrom);
                    buf.writeVarInt(m.r); buf.writeVarInt(m.down); buf.writeVarInt(m.up);
                    for (int st : m.states) buf.writeVarInt(st);
                    buf.writeBytes(m.light);
                    buf.writeInt(m.sky); buf.writeUtf(m.biome);
                },
                buf -> {
                    UUID gate = buf.readUUID(); boolean from = buf.readBoolean();
                    int r = buf.readVarInt(), down = buf.readVarInt(), up = buf.readVarInt();
                    if (r > MAX_R || down + up > MAX_H) throw new IllegalArgumentException("gate block view too big");
                    int n = (2 * r + 1) * (2 * r + 1) * (down + up + 1);
                    int[] states = new int[n];
                    for (int i = 0; i < n; i++) states[i] = buf.readVarInt();
                    byte[] light = new byte[n]; buf.readBytes(light);
                    return new GateBlocks(gate, from, r, down, up, states, light, buf.readInt(), buf.readUtf());
                });
        @Override public Type<GateBlocks> type() { return TYPE; }
    }

    /** One entity on the far side: offset from that end, look, walk cycle, worn/held items and (now and then) its synced data. */
    public record Ghost(int id, UUID uuid, int type, String name, float dx, float dy, float dz, float body, float head, float pitch,
                        float walk, byte flags, List<net.minecraft.world.item.ItemStack> gear,
                        @org.jetbrains.annotations.Nullable List<net.minecraft.network.syncher.SynchedEntityData.DataValue<?>> data) {
        public static final int CROUCH = 1, PLAYER = 2;
    }

    /** Server → players near one end: every entity standing around the other end (players, items, mobs...). */
    public record GateScene(UUID gate, boolean aroundFrom, List<Ghost> ghosts) implements CustomPacketPayload {
        public static final Type<GateScene> TYPE = new Type<>(InfinityStones.id("gate_scene"));
        public static final int MAX = 64;
        public static final StreamCodec<RegistryFriendlyByteBuf, GateScene> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeUUID(m.gate); buf.writeBoolean(m.aroundFrom);
                    buf.writeVarInt(m.ghosts.size());
                    for (Ghost g : m.ghosts) {
                        buf.writeVarInt(g.id); buf.writeUUID(g.uuid); buf.writeVarInt(g.type); buf.writeUtf(g.name, 16);
                        buf.writeFloat(g.dx); buf.writeFloat(g.dy); buf.writeFloat(g.dz);
                        buf.writeFloat(g.body); buf.writeFloat(g.head); buf.writeFloat(g.pitch); buf.writeFloat(g.walk);
                        buf.writeByte(g.flags);
                        buf.writeVarInt(g.gear.size());
                        for (var st : g.gear) net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, st);
                        buf.writeBoolean(g.data != null);
                        if (g.data != null) {
                            for (var v : g.data) v.write(buf);
                            buf.writeByte(255);
                        }
                    }
                },
                buf -> {
                    UUID gate = buf.readUUID(); boolean from = buf.readBoolean();
                    int n = buf.readVarInt();
                    if (n > MAX) throw new IllegalArgumentException("too many gate ghosts: " + n);
                    var list = new ArrayList<Ghost>(n);
                    for (int i = 0; i < n; i++) {
                        int id = buf.readVarInt(); UUID uuid = buf.readUUID(); int type = buf.readVarInt(); String name = buf.readUtf(16);
                        float dx = buf.readFloat(), dy = buf.readFloat(), dz = buf.readFloat();
                        float body = buf.readFloat(), head = buf.readFloat(), pitch = buf.readFloat(), walk = buf.readFloat();
                        byte flags = buf.readByte();
                        int k = buf.readVarInt();
                        if (k > 8) throw new IllegalArgumentException("too much gear");
                        var gear = new ArrayList<net.minecraft.world.item.ItemStack>(k);
                        for (int j = 0; j < k; j++) gear.add(net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                        List<net.minecraft.network.syncher.SynchedEntityData.DataValue<?>> data = null;
                        if (buf.readBoolean()) {
                            data = new ArrayList<>();
                            int key;
                            while ((key = buf.readUnsignedByte()) != 255) data.add(net.minecraft.network.syncher.SynchedEntityData.DataValue.read(buf, key));
                        }
                        list.add(new Ghost(id, uuid, type, name, dx, dy, dz, body, head, pitch, walk, flags, gear, data));
                    }
                    return new GateScene(gate, from, list);
                });
        @Override public Type<GateScene> type() { return TYPE; }
    }

    /** Server → the entity that just crossed a portal: screen effect. */
    public record Traversed() implements CustomPacketPayload {
        public static final Type<Traversed> TYPE = new Type<>(InfinityStones.id("gate_traversed"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Traversed> CODEC = StreamCodec.unit(new Traversed());
        @Override public Type<Traversed> type() { return TYPE; }
    }

    /** Client → server: "I just walked through this end" (client-side crossing, the server checks and follows). x/y/z: feet before. */
    public record ClientCross(UUID gate, boolean atFrom, double x, double y, double z) implements CustomPacketPayload {
        public static final Type<ClientCross> TYPE = new Type<>(InfinityStones.id("gate_client_cross"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClientCross> CODEC = StreamCodec.of(
                (buf, m) -> { buf.writeUUID(m.gate); buf.writeBoolean(m.atFrom); buf.writeDouble(m.x); buf.writeDouble(m.y); buf.writeDouble(m.z); },
                buf -> new ClientCross(buf.readUUID(), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble()));
        @Override public Type<ClientCross> type() { return TYPE; }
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
        r.playToServer(ClientCross.TYPE, ClientCross.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) GateService.handleClientCross(sp, m);
        }));
        r.playToClient(GateList.TYPE, GateList.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateClientState.gateList = m.entries()));
        r.playToClient(GateSync.TYPE, GateSync.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateClientState.syncGate(m)));
        r.playToClient(Traversed.TYPE, Traversed.CODEC, (m, ctx) -> ctx.enqueueWork(GateFx::traversed));
        r.playToClient(GatePeers.TYPE, GatePeers.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateGhosts.receive(m)));
        r.playToClient(GateBlocks.TYPE, GateBlocks.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateRemote.blocks(m)));
        r.playToClient(GateScene.TYPE, GateScene.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateRemote.scene(m)));
        r.playToClient(GateRemove.TYPE, GateRemove.CODEC, (m, ctx) -> ctx.enqueueWork(() -> GateClientState.removeGate(m.id())));
    }
}