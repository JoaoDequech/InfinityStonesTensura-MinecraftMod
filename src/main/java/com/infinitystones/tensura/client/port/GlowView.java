package com.infinitystones.tensura.client.port;

import com.infinitystones.tensura.skill.ability.ported.SoulGlow;
import com.infinitystones.tensura.skill.ability.ported.VisualSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Marker;

/**
 * Soul Glow on the client: whether the local player should see this entity outlined (read by GlowMixin).
 * Shows every entity within range (living or not, invisible or hidden by any power), only to the user. Spectators stay
 * hidden (an admin watching must not be revealed) and so do technical entities that are invisible by design.
 */
public final class GlowView {
    private static final double R2 = SoulGlow.RANGE * SoulGlow.RANGE;

    public static boolean outlined(Entity e) {
        if (VisualSync.CLIENT.isEmpty()) return false;
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || e == me || e.isSpectator()) return false;
        if (e instanceof Marker || e instanceof Display || e instanceof Interaction || e instanceof AreaEffectCloud) return false;
        if ((VisualSync.CLIENT.getOrDefault(me.getId(), 0) & VisualSync.GLOW) == 0) return false;
        return e.distanceToSqr(me) <= R2;
    }

    private GlowView() {}
}