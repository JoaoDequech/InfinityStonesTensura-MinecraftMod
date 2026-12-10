package com.infinitystones.tensura.skill.ability.extra.fear;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Network of the fear realm. The server decides what happens and only sends "what to show" ({@link Event}, {@link Env});
 * the control room talks back with one generic {@link Cmd}. Nothing here names the caster to the victim.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class FearNet {
    // event kinds (server -> victim client; also the "Effects" tab of the control room)
    public static final int ENTER = 1, EXIT = 2, LAND = 3, SWAP = 4,
            JUMPSCARE = 13, LOUD = 14, FAKE_DEATH = 15, FAKE_LAVA = 16, VOID_FALL = 17, LIGHTS_OUT = 18, FOOTSTEPS = 19, WHISPER = 20,
            FAKE_CHAT = 21, INV_EMPTY = 22, DOPPEL = 23, CREEPER = 24, FLIP = 25, PULSE = 26, LOST = 27, WAKE_FLASH = 29,
            FLASH_OFF = 30, FLASH_FLICKER = 31, BLACKOUT = 32, LIGHTNING = 33, EYES = 34, SCREEN_TEAR = 35, HEARTBEAT = 36, SHOCK = 37, SPEAK = 38, OPEN = 40;
    /** Effects tab order. */
    public static final int[] EFFECTS = {FLASH_OFF, FLASH_FLICKER, BLACKOUT, LIGHTNING, WHISPER, FOOTSTEPS, FAKE_CHAT, FAKE_DEATH, FAKE_LAVA, VOID_FALL,
            INV_EMPTY, FLIP, LOST, DOPPEL, HEARTBEAT, SCREEN_TEAR, JUMPSCARE, LOUD, EYES, CREEPER, PULSE, LIGHTS_OUT};

    // control room commands (client -> server)
    public static final int SEND = 0, SCENE = 1, SPAWN = 2, DESPAWN = 3, MODE = 4, APPARITION = 5, FX = 6, ENV = 7, AUTO = 8, POV = 9, ORBIT = 10,
            STOP_WATCH = 11, KILL = 12, STEAL = 13, HEAL = 14, FREEZE = 15, PULL = 16, RELEASE_ALL = 17,
            VOICE = 18, BATTERY = 19, HUD = 20, INVITE = 21, ACCEPT = 22, DECLINE = 23, JOIN = 24, SPLIT = 25, REPLAY = 26, KICK_AUDIENCE = 27,
            PRESET_DELETE = 29, SELF_ENTER = 30, BOOTH = 31;
    /** Victim HUD options (Env flags). */
    public static final int F_FROZEN = 1, F_METER = 2, F_FAKE = 4, F_REAL = 8, F_BLACKOUT = 16, F_UNLIMITED = 32;

    public record Event(int kind, int seed, int a, int b, double x, double y, double z, String s) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(InfinityStones.id("fear_event"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Event> CODEC = StreamCodec.of((buf, m) -> {
            buf.writeVarInt(m.kind); buf.writeInt(m.seed); buf.writeVarInt(m.a); buf.writeVarInt(m.b);
            buf.writeDouble(m.x); buf.writeDouble(m.y); buf.writeDouble(m.z); buf.writeUtf(m.s, 64);
        }, buf -> new Event(buf.readVarInt(), buf.readInt(), buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readUtf(64)));
        @Override public Type<Event> type() { return TYPE; }
    }

    /** Atmosphere of the victim's nightmare. sky: 0 blood moon, 1 black void, 2 eclipse, 3 red storm. weather: 0 clear, 1 blood rain, 2 ash storm, 3 thunderstorm. flags: F_*. */
    public record Env(int fog, int dark, int sky, int weather, int fear, int flags, int battery, int candles, int candlesTotal) implements CustomPacketPayload {
        public static final Type<Env> TYPE = new Type<>(InfinityStones.id("fear_env"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Env> CODEC = StreamCodec.of((buf, m) -> {
            buf.writeVarInt(m.fog); buf.writeVarInt(m.dark); buf.writeVarInt(m.sky); buf.writeVarInt(m.weather); buf.writeVarInt(m.fear);
            buf.writeVarInt(m.flags); buf.writeVarInt(m.battery); buf.writeVarInt(m.candles); buf.writeVarInt(m.candlesTotal);
        }, buf -> new Env(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        @Override public Type<Env> type() { return TYPE; }
    }

    /** flags: 1 flashlight on, 2 frozen, 4 killer creature, 8 watched by me. hud: Env flags. */
    public record VInfo(UUID id, String name, float health, int fear, String scene, int secs, int flags, int battery, int hud, int slot) {}

    public record Cand(UUID id, String name) {}

    /** A marked moment of a victim's nightmare. */
    public record Hl(UUID victim, int index, String label, int ago) {}

    public record Panel(List<VInfo> victims, List<Cand> candidates, boolean auto, List<String> scenes, List<String> creatures, List<String> apparitions,
                        int fog, int dark, int sky, int weather, List<Hl> highlights, List<Cand> audience) implements CustomPacketPayload {
        public static final Type<Panel> TYPE = new Type<>(InfinityStones.id("fear_panel"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Panel> CODEC = StreamCodec.of((buf, m) -> {
            buf.writeVarInt(m.victims.size());
            for (VInfo v : m.victims) {
                buf.writeUUID(v.id); buf.writeUtf(v.name, 40); buf.writeFloat(v.health); buf.writeVarInt(v.fear); buf.writeUtf(v.scene, 40);
                buf.writeVarInt(v.secs); buf.writeVarInt(v.flags); buf.writeVarInt(v.battery); buf.writeVarInt(v.hud); buf.writeVarInt(v.slot);
            }
            buf.writeVarInt(m.candidates.size());
            for (Cand c : m.candidates) { buf.writeUUID(c.id); buf.writeUtf(c.name, 40); }
            buf.writeBoolean(m.auto);
            for (List<String> l : List.of(m.scenes, m.creatures, m.apparitions)) { buf.writeVarInt(l.size()); for (String s : l) buf.writeUtf(s, 40); }
            buf.writeVarInt(m.fog); buf.writeVarInt(m.dark); buf.writeVarInt(m.sky); buf.writeVarInt(m.weather);
            buf.writeVarInt(m.highlights.size());
            for (Hl h : m.highlights) { buf.writeUUID(h.victim); buf.writeVarInt(h.index); buf.writeUtf(h.label, 40); buf.writeVarInt(h.ago); }
            buf.writeVarInt(m.audience.size());
            for (Cand c : m.audience) { buf.writeUUID(c.id); buf.writeUtf(c.name, 40); }
        }, buf -> {
            List<VInfo> vs = new ArrayList<>();
            for (int i = 0, n = Math.min(buf.readVarInt(), 64); i < n; i++)
                vs.add(new VInfo(buf.readUUID(), buf.readUtf(40), buf.readFloat(), buf.readVarInt(), buf.readUtf(40), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
            List<Cand> cs = new ArrayList<>();
            for (int i = 0, n = Math.min(buf.readVarInt(), 256); i < n; i++) cs.add(new Cand(buf.readUUID(), buf.readUtf(40)));
            boolean auto = buf.readBoolean();
            List<List<String>> ls = new ArrayList<>();
            for (int k = 0; k < 3; k++) { List<String> l = new ArrayList<>(); for (int i = 0, n = Math.min(buf.readVarInt(), 64); i < n; i++) l.add(buf.readUtf(40)); ls.add(l); }
            int fog = buf.readVarInt(), dark = buf.readVarInt(), sky = buf.readVarInt(), weather = buf.readVarInt();
            List<Hl> hl = new ArrayList<>();
            for (int i = 0, n = Math.min(buf.readVarInt(), 64); i < n; i++) hl.add(new Hl(buf.readUUID(), buf.readVarInt(), buf.readUtf(40), buf.readVarInt()));
            List<Cand> au = new ArrayList<>();
            for (int i = 0, n = Math.min(buf.readVarInt(), 64); i < n; i++) au.add(new Cand(buf.readUUID(), buf.readUtf(40)));
            return new Panel(vs, cs, auto, ls.get(0), ls.get(1), ls.get(2), fog, dark, sky, weather, hl, au);
        });
        @Override public Type<Panel> type() { return TYPE; }
    }

    /** The camera path of a highlight: x, y, z, yaw, pitch per sample, one sample every 2 ticks. */
    public record Replay(float[] data) implements CustomPacketPayload {
        public static final Type<Replay> TYPE = new Type<>(InfinityStones.id("fear_replay"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Replay> CODEC = StreamCodec.of((buf, m) -> {
            buf.writeVarInt(m.data.length);
            for (float f : m.data) buf.writeFloat(f);
        }, buf -> {
            int n = Math.min(buf.readVarInt(), 5 * 700);
            float[] d = new float[n];
            for (int i = 0; i < n; i++) d[i] = buf.readFloat();
            return new Replay(d);
        });
        @Override public Type<Replay> type() { return TYPE; }
    }

    /** An invitation to watch a nightmare as audience. */
    public record Invite(UUID caster, String casterName, String victimName) implements CustomPacketPayload {
        public static final Type<Invite> TYPE = new Type<>(InfinityStones.id("fear_invite"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Invite> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Invite::caster, ByteBufCodecs.STRING_UTF8, Invite::casterName, ByteBufCodecs.STRING_UTF8, Invite::victimName, Invite::new);
        @Override public Type<Invite> type() { return TYPE; }
    }

    /** mode 0 = stopped, 1 = through their eyes, 2 = free orbit, 3 = audience (view only). */
    public record Watch(int mode, int entityId, String name) implements CustomPacketPayload {
        public static final Type<Watch> TYPE = new Type<>(InfinityStones.id("fear_watch"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Watch> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Watch::mode, ByteBufCodecs.VAR_INT, Watch::entityId, ByteBufCodecs.STRING_UTF8, Watch::name, Watch::new);
        @Override public Type<Watch> type() { return TYPE; }
    }

    /** The control room opens (true) or closes (false); while open the server streams {@link Panel} updates. */
    public record Request(boolean open) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(InfinityStones.id("fear_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Request::open, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Cmd(int action, UUID target, String arg, int num) implements CustomPacketPayload {
        public static final Type<Cmd> TYPE = new Type<>(InfinityStones.id("fear_cmd"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cmd> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cmd::action, UUIDUtil.STREAM_CODEC, Cmd::target, ByteBufCodecs.STRING_UTF8, Cmd::arg, ByteBufCodecs.VAR_INT, Cmd::num, Cmd::new);
        @Override public Type<Cmd> type() { return TYPE; }
    }

    /** Victim -> server: the flashlight was switched. */
    public record Flash(boolean on) implements CustomPacketPayload {
        public static final Type<Flash> TYPE = new Type<>(InfinityStones.id("fear_flash"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Flash> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Flash::on, Flash::new);
        @Override public Type<Flash> type() { return TYPE; }
    }

    /** One preset of the self-experience mode (see {@link FearPresets}), caster -> server. */
    public record PresetSave(net.minecraft.nbt.CompoundTag tag) implements CustomPacketPayload {
        public static final Type<PresetSave> TYPE = new Type<>(InfinityStones.id("fear_preset_save"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PresetSave> CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, PresetSave::tag, PresetSave::new);
        @Override public Type<PresetSave> type() { return TYPE; }
    }

    /** The caster's saved presets, server -> caster. */
    public record Presets(List<net.minecraft.nbt.CompoundTag> list) implements CustomPacketPayload {
        public static final Type<Presets> TYPE = new Type<>(InfinityStones.id("fear_presets"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Presets> CODEC = StreamCodec.composite(
                ByteBufCodecs.COMPOUND_TAG.apply(ByteBufCodecs.list(32)), Presets::list, Presets::new);
        @Override public Type<Presets> type() { return TYPE; }
    }

    /** The victim pressed "Respawn" on the fake death screen. */
    public record Respawn() implements CustomPacketPayload {
        public static final Type<Respawn> TYPE = new Type<>(InfinityStones.id("fear_respawn"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Respawn> CODEC = StreamCodec.unit(new Respawn());
        @Override public Type<Respawn> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1").optional();
        r.playToClient(Event.TYPE, Event.CODEC, (m, ctx) -> ctx.enqueueWork(() -> com.infinitystones.tensura.skill.ability.extra.fear.client.FearClient.event(m)));
        r.playToClient(Env.TYPE, Env.CODEC, (m, ctx) -> ctx.enqueueWork(() -> com.infinitystones.tensura.skill.ability.extra.fear.client.FearClient.env(m)));
        r.playToClient(Panel.TYPE, Panel.CODEC, (m, ctx) -> ctx.enqueueWork(() -> com.infinitystones.tensura.skill.ability.extra.fear.client.FearClient.panel(m)));
        r.playToClient(Replay.TYPE, Replay.CODEC, (m, ctx) -> ctx.enqueueWork(() -> com.infinitystones.tensura.skill.ability.extra.fear.client.FearClient.replay(m)));
        r.playToClient(Invite.TYPE, Invite.CODEC, (m, ctx) -> ctx.enqueueWork(() -> com.infinitystones.tensura.skill.ability.extra.fear.client.FearClient.invite(m)));
        r.playToClient(Watch.TYPE, Watch.CODEC, (m, ctx) -> ctx.enqueueWork(() -> com.infinitystones.tensura.skill.ability.extra.fear.client.FearClient.watch(m)));
        r.playToServer(Request.TYPE, Request.CODEC, (m, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer p) FearPanel.request(p, m.open()); }));
        r.playToServer(Cmd.TYPE, Cmd.CODEC, (m, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer p) FearPanel.cmd(p, m); }));
        r.playToClient(Presets.TYPE, Presets.CODEC, (m, ctx) -> ctx.enqueueWork(() -> com.infinitystones.tensura.skill.ability.extra.fear.client.FearClient.presets(m)));
        r.playToServer(PresetSave.TYPE, PresetSave.CODEC, (m, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer p) FearPresets.save(p, m.tag()); }));
        r.playToServer(Flash.TYPE, Flash.CODEC, (m, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer p) FearSessions.flash(p, m.on()); }));
        r.playToServer(Respawn.TYPE, Respawn.CODEC, (m, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer p) FearSessions.respawn(p); }));
    }

    public static void send(ServerPlayer to, Event e) { PacketDistributor.sendToPlayer(to, e); }

    public static void send(ServerPlayer to, int kind, int a, int b) { send(to, new Event(kind, to.getRandom().nextInt(), a, b, 0, 0, 0, "")); }

    public static void send(ServerPlayer to, int kind, int a, int b, double x, double y, double z) { send(to, new Event(kind, to.getRandom().nextInt(), a, b, x, y, z, "")); }

    private FearNet() {}
}
