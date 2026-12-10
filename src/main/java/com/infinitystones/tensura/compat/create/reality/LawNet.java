package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.config.ServerRules;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client to server: the Law Pylon panel's choices. The server checks owner, distance and the admin's limits. */
public final class LawNet {
    public record Set(BlockPos pos, int law, int radius, int target, boolean show) implements CustomPacketPayload {
        public static final Type<Set> TYPE = new Type<>(InfinityStones.id("law_pylon_set"));
        public static final StreamCodec<ByteBuf, Set> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Set::pos, ByteBufCodecs.VAR_INT, Set::law, ByteBufCodecs.VAR_INT, Set::radius,
                ByteBufCodecs.VAR_INT, Set::target, ByteBufCodecs.BOOL, Set::show, Set::new);
        @Override public Type<Set> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("infinity_law").playToServer(Set.TYPE, Set.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p) || p.distanceToSqr(msg.pos().getCenter()) > 64) return;
            if (!(p.level().getBlockEntity(msg.pos()) instanceof LawPylonBlockEntity be)) return;
            if (!be.canEdit(p)) { p.displayClientMessage(Component.translatable("infinity.machine.not_owner"), true); return; }
            Law law = Law.byIndex(msg.law());
            if (!ServerRules.lawAllowed(law.id)) { p.displayClientMessage(Component.translatable("infinity.law_pylon.forbidden"), true); return; }
            be.apply(law, msg.radius(), msg.target(), msg.show());
        }));
    }

    private LawNet() {}
}
