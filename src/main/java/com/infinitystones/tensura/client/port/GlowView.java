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
@net.neoforged.fml.common.EventBusSubscriber(modid = com.infinitystones.tensura.InfinityStones.MOD_ID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class GlowView {
    private static final double R2 = SoulGlow.RANGE * SoulGlow.RANGE;

    /** The local player is channelling Soul Glow. */
    public static boolean active() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me != null && (VisualSync.CLIENT.getOrDefault(me.getId(), 0) & VisualSync.GLOW) != 0;
    }

    public static double range() { return SoulGlow.RANGE; }

    public static boolean outlined(Entity e) {
        if (!active()) return false;
        LocalPlayer me = Minecraft.getInstance().player;
        if (e == me || e.isSpectator()) return false;
        if (e instanceof Marker || e instanceof Display || e instanceof Interaction || e instanceof AreaEffectCloud) return false;
        return e.distanceToSqr(me) <= R2;
    }

    /** Outlines only show for entities that get drawn: keep revealed ones out of Entity Culling's "behind a wall" skip. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        for (Entity en : mc.level.entitiesForRendering()) {
            var team = en.getTeam();
            if (outlined(en) || team != null && "inf_soul_sight".equals(team.getName())) CullBypass.keep(en);
        }
    }

    private GlowView() {}
}