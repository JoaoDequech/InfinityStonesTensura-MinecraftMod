package com.infinitystones.tensura.entity.boss.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Keeps film cameras out of solid blocks (a camera inside a block renders black). */
final class CineCam {
    private CineCam() {}

    /** The farthest point toward want that is reachable from a clear origin, kept half a block off whatever stops it. */
    static Vec3 reach(Level l, Vec3 from, Vec3 want, Entity cam) {
        if (blocked(l, from)) return want;           // origin buried too: nothing better to measure from
        var hit = l.clip(new ClipContext(from, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, cam));
        if (hit.getType() == HitResult.Type.MISS) return want;
        Vec3 dir = want.subtract(from);
        double len = dir.length();
        if (len < 1e-4) return from;
        return hit.getLocation().subtract(dir.scale(Math.min(0.5, hit.getLocation().distanceTo(from) * 0.5) / len));
    }

    /** If eye is inside a block, walk it toward look until it is in air. */
    static Vec3 air(Level l, Vec3 eye, Vec3 look) {
        if (!blocked(l, eye)) return eye;
        Vec3 step = look.subtract(eye);
        double len = step.length();
        if (len < 1e-4) return eye;
        step = step.scale(0.25 / len);
        Vec3 p = eye;
        for (int i = 0; i < len / 0.25 && blocked(l, p); i++) p = p.add(step);
        return p;
    }

    // a face closer than the near plane fills the screen (a flat grey/white sheet), glass included: keep a margin round the eye
    private static final double MARGIN = 0.22;
    private static final double[][] AROUND = {{0, 0, 0}, {MARGIN, 0, 0}, {-MARGIN, 0, 0}, {0, MARGIN, 0}, {0, -MARGIN, 0}, {0, 0, MARGIN}, {0, 0, -MARGIN}};

    private static boolean blocked(Level l, Vec3 p) {
        for (double[] o : AROUND) {
            BlockPos bp = BlockPos.containing(p.x + o[0], p.y + o[1], p.z + o[2]);
            if (!l.getBlockState(bp).getCollisionShape(l, bp).isEmpty()) return true;
        }
        return false;
    }
}
