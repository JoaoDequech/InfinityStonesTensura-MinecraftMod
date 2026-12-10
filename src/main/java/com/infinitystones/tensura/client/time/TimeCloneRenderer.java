package com.infinitystones.tensura.client.time;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Time Clones are real mobs on the server (husk / skeleton brains); on the client they are drawn as a copy of their owner:
 * a never-added RemotePlayer proxy with the owner's profile (skin, cape, slim arms), the mob's gear, pose, walk and swing.
 * The clone is recognised by its synced custom name (translation key infinity.extra.clones.name, arg = owner name), so no
 * extra packet. Resource packs that reskin husks no longer leak into the clones.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class TimeCloneRenderer {
    private static final String KEY = "infinity.extra.clones.name";
    private static final Map<Mob, RemotePlayer> PROXIES = new WeakHashMap<>();
    private static final Map<Mob, Integer> LAST_TICK = new WeakHashMap<>();
    private static boolean rendering;

    private static String owner(LivingEntity e) {
        Component n = e.getCustomName();
        if (n == null || !(n.getContents() instanceof TranslatableContents tc) || !KEY.equals(tc.getKey()) || tc.getArgs().length == 0) return null;
        Object a = tc.getArgs()[0];
        return a instanceof Component c ? c.getString() : String.valueOf(a);
    }

    @SubscribeEvent
    public static void preRender(RenderLivingEvent.Pre<?, ?> e) {
        if (rendering || !(e.getEntity() instanceof Mob mob)) return;
        String name = owner(mob);
        if (name == null) return;
        var conn = Minecraft.getInstance().getConnection();
        if (conn == null || !(mob.level() instanceof ClientLevel level)) return;
        PlayerInfo info = conn.getPlayerInfo(name);
        if (info == null) return;                                   // owner unknown here: keep the mob's own model
        RemotePlayer proxy = PROXIES.get(mob);
        if (proxy == null || !proxy.getGameProfile().getId().equals(info.getProfile().getId())) {
            proxy = new RemotePlayer(level, info.getProfile());
            PROXIES.put(mob, proxy);
        }
        copy(mob, proxy);
        float pt = e.getPartialTick();
        float yaw = Mth.lerp(pt, mob.yRotO, mob.getYRot());
        rendering = true;
        try {
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(proxy)
                    .render(proxy, yaw, pt, e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight());
        } finally {
            rendering = false;
        }
        e.setCanceled(true);
    }

    private static void copy(Mob m, RemotePlayer p) {
        p.setPos(m.getX(), m.getY(), m.getZ());
        p.xo = m.xo; p.yo = m.yo; p.zo = m.zo;
        p.xOld = m.xOld; p.yOld = m.yOld; p.zOld = m.zOld;
        p.tickCount = m.tickCount;
        p.yBodyRot = m.yBodyRot; p.yBodyRotO = m.yBodyRotO;
        p.yHeadRot = m.yHeadRot; p.yHeadRotO = m.yHeadRotO;
        p.setYRot(m.getYRot()); p.yRotO = m.yRotO;
        p.setXRot(m.getXRot()); p.xRotO = m.xRotO;
        p.hurtTime = m.hurtTime; p.deathTime = m.deathTime;
        p.attackAnim = m.attackAnim; p.oAttackAnim = m.oAttackAnim;
        p.swinging = m.swinging; p.swingTime = m.swingTime; p.swingingArm = m.swingingArm;
        p.setPose(m.getPose());
        p.setShiftKeyDown(m.isShiftKeyDown());
        for (EquipmentSlot s : EquipmentSlot.values()) if (s.getType() != EquipmentSlot.Type.ANIMAL_ARMOR) p.setItemSlot(s, m.getItemBySlot(s));
        Integer last = LAST_TICK.get(m);
        if (last == null || last != m.tickCount) {                  // walk cycle advances once per mob tick, at the mob's speed
            p.walkAnimation.update(m.walkAnimation.speed(), 1F);
            LAST_TICK.put(m, m.tickCount);
        }
    }

    private TimeCloneRenderer() {}
}
