package com.infinitystones.tensura.skill.ability.extra.soul;

import com.infinitystones.tensura.skill.Stone;
import com.infinitystones.tensura.skill.ability.extra.Ability;
import com.infinitystones.tensura.wheel.WheelPayloads;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Gauntlet Veil, toggle: the worn gauntlet stops being drawn on your arm (first and third person, for everyone), its
 * powers still work. Everyone tracking you is told again every 2 s, so players who walk in later see it too.
 */
public final class GauntletVeil implements Ability {
    public static final GauntletVeil INSTANCE = new GauntletVeil();

    @Override public Stone stone() { return Stone.SOUL; }

    @Override public void start(ServerPlayer p) { send(p, true); }

    @Override public void tick(ServerPlayer p) { if (p.tickCount % 40 == 0) send(p, true); }

    @Override public void stop(ServerPlayer p) { send(p, false); }

    private static void send(ServerPlayer p, boolean hidden) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new WheelPayloads.Veil(p.getId(), hidden));
    }

    private GauntletVeil() {}
}
