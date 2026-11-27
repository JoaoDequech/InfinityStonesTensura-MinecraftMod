package com.infinitystones.tensura.client.port;

import com.infinitystones.tensura.skill.ability.ported.SoulGlow;
import com.infinitystones.tensura.skill.ability.ported.VisualSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Soul Glow on the client: whether the local player should see this entity outlined (read by GlowMixin).
 * Shows ALL entities (living, non-living, invisible, hidden) within range — only the user sees the outline.
 */
public final class GlowView {
    private static final double R2 = SoulGlow.RANGE * SoulGlow.RANGE;

    public static boolean outlined(Entity e) {
        if (VisualSync.CLIENT.isEmpty()) return false;
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || e == me) return false;
        if ((VisualSync.CLIENT.getOrDefault(me.getId(), 0) & VisualSync.GLOW) == 0) return false;
        return e.distanceToSqr(me) <= R2;
    }

    private GlowView() {}
}