package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Spoken boss lines: a voiced sound ({@code infinity:<boss>.voice.<line>}) plus a subtitle drawn under the boss bar
 * by {@code BossVoiceOverlay} in the boss's own colour and style (key {@code voice.infinity.<boss>.<line>}).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class BossVoice {
    private BossVoice() {}

    /** Subtitle styles: how the letters behave. */
    public static final int STYLE_MAD = 1, STYLE_CALM = 2;

    public record Line(String key, int color, int style, int life) implements CustomPacketPayload {
        public static final Type<Line> TYPE = new Type<>(InfinityStones.id("boss_line"));
        public static final StreamCodec<ByteBuf, Line> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Line::key, ByteBufCodecs.INT, Line::color,
                ByteBufCodecs.VAR_INT, Line::style, ByteBufCodecs.VAR_INT, Line::life, Line::new);
        @Override public Type<Line> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").optional().playToClient(Line.TYPE, Line.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> CLIENT.accept(msg)));
    }

    /** Set by the client overlay; servers never touch client classes. */
    public static java.util.function.Consumer<Line> CLIENT = m -> { };

    
    /** Speaks a line: everyone within 48 blocks hears it and reads it. {@code life} is the subtitle time in ticks. */
    public static void say(Entity boss, String bossKey, String line, int color, int style, int life) {
        if (!(boss.level() instanceof ServerLevel l)) return;
        Holder<SoundEvent> snd = Holder.direct(SoundEvent.createFixedRangeEvent(InfinityStones.id(bossKey + ".voice." + line), 48F));
        l.playSeededSound(null, boss.getX(), boss.getEyeY(), boss.getZ(), snd, SoundSource.HOSTILE, 1.0F, 1.0F, l.random.nextLong());
        Line msg = new Line("voice.infinity." + bossKey + "." + line, color & 0xFFFFFF, style, life);
        for (ServerPlayer p : l.players()) if (p.distanceToSqr(boss) < 48 * 48) PacketDistributor.sendToPlayer(p, msg);
    }
}
