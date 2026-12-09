package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of a crossing, after the way Immersive Portals does it: the client notices it walked through, moves
 * itself at once (same dimension) with its last-tick position carried too, so the camera never jumps, keeps its speed
 * turned with the portal, and tells the server, which only checks and agrees. Into another dimension the server still
 * moves the player; the speed is put back once the new world is in.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GateCross {
    private static final int COOLDOWN = 10, GATE_W = 3, GATE_H = 4;
    private static long lastCross = -100;
    // speed to hand back after a dimension change (the respawn and the position packet both zero it)
    private static Vec3 keepSpeed;
    private static String keepDim;
    private static long keepUntil;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        String dim = mc.level.dimension().location().toString();
        long now = mc.level.getGameTime();

        if (keepSpeed != null) {
            if (System.currentTimeMillis() > keepUntil) keepSpeed = null;
            else if (dim.equals(keepDim)) { p.setDeltaMovement(keepSpeed); keepSpeed = null; }
        }
        if (p.isPassenger() || p.isSpectator() || now - lastCross < COOLDOWN) return;

        Vec3 old = new Vec3(p.xo, p.yo, p.zo), cur = p.position();
        for (GatePayloads.GateSync g : GateClientState.gates()) {
            for (int end = 0; end < 2; end++) {
                boolean atFrom = end == 0;
                if (!dim.equals(atFrom ? g.dimFrom() : g.dimTo())) continue;
                BlockPos at = atFrom ? g.from() : g.to();
                Vec3 n = norm(atFrom ? g.fnx() : g.tnx(), atFrom ? g.fnz() : g.tnz());
                if (!through(at, n, g.size(), old, cur)) continue;
                if (com.infinitystones.tensura.compat.ImmersivePortalsCompat.portalAt(mc.level, at)) continue; // it crosses for us

                BlockPos far = atFrom ? g.to() : g.from();
                Vec3 fn = n, tn = norm(atFrom ? g.tnx() : g.fnx(), atFrom ? g.tnz() : g.fnz());
                lastCross = now;
                PacketDistributor.sendToServer(new GatePayloads.ClientCross(g.id(), atFrom, cur.x, cur.y, cur.z));
                double turn = GateService.turn(fn, tn);
                Vec3 v = p.getDeltaMovement();
                double c = Math.cos(turn), s = Math.sin(turn);
                Vec3 nv = new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
                if (dim.equals(atFrom ? g.dimTo() : g.dimFrom())) {
                    moveThrough(p, at, fn, far, tn, old, cur, (float) Math.toDegrees(turn), nv);
                } else {
                    keepSpeed = nv; keepDim = atFrom ? g.dimTo() : g.dimFrom(); keepUntil = System.currentTimeMillis() + 4000;
                }
                return;
            }
        }
    }

    /** Did the feet go through the opening of this end between last tick and now (either face)? */
    private static boolean through(BlockPos at, Vec3 n, float size, Vec3 old, Vec3 cur) {
        double cx = at.getX() + 0.5, cz = at.getZ() + 0.5;
        double a = (old.x - cx) * n.x + (old.z - cz) * n.z, b = (cur.x - cx) * n.x + (cur.z - cz) * n.z;
        if (!((a <= 0 && b > 0) || (a >= 0 && b < 0))) return false;
        double side = Math.abs((cur.x - cx) * -n.z + (cur.z - cz) * n.x);
        return side <= GATE_W * size / 2.0 && cur.y >= at.getY() - 0.5 && cur.y <= at.getY() + GATE_H * size;
    }

    private static void moveThrough(LocalPlayer p, BlockPos at, Vec3 fn, BlockPos far, Vec3 tn, Vec3 old, Vec3 cur, float turnDeg, Vec3 speed) {
        Vec3 np = GateService.carry(cur, at, fn, far, tn), no = GateService.carry(old, at, fn, far, tn);
        p.setPos(np.x, np.y, np.z);
        p.xo = no.x; p.yo = no.y; p.zo = no.z;
        p.xOld = no.x; p.yOld = no.y; p.zOld = no.z;
        p.setYRot(p.getYRot() + turnDeg); p.yRotO += turnDeg;
        p.yHeadRot += turnDeg; p.yHeadRotO += turnDeg;
        p.yBodyRot += turnDeg; p.yBodyRotO += turnDeg;
        p.setDeltaMovement(speed);
        GateFx.crossedHere();
    }

    private static Vec3 norm(float x, float z) {
        float l = Mth.sqrt(x * x + z * z);
        return l < 1e-4F ? new Vec3(0, 0, 1) : new Vec3(x / l, 0, z / l);
    }

    private GateCross() {}
}
