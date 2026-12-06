package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * A guardian giving up its Infinity Stone: the stone tears out of the body, rises spinning inside a pillar of its own
 * colour, hangs while the light gathers, then sinks slowly to the ground. The item never despawns, burns or falls into
 * the void, and can only be picked up once it has landed.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class StoneDrop {
    private StoneDrop() {}

    private static final int RISE = 40, HOLD = 40, SINK = 50;
    private record Show(ServerLevel level, ItemEntity item, Vec3 from, int color, int[] age) {}
    private static final List<Show> SHOWS = new ArrayList<>();

    public static void ceremony(ServerLevel l, Vec3 from, ItemStack stone, int color) {
        ItemEntity it = new ItemEntity(l, from.x, from.y, from.z, stone);
        it.setNoGravity(true);
        it.setUnlimitedLifetime();
        it.setInvulnerable(true);
        it.setGlowingTag(true);
        it.setNeverPickUp();
        it.setDeltaMovement(Vec3.ZERO);
        l.addFreshEntity(it);
        SHOWS.add(new Show(l, it, from, color, new int[]{0}));
        FxNet.flare(l, from, 4F, color, 20);
        FxNet.shockwave(l, from, 10, color, 26);
        Fx.sound(l, from, SoundEvents.BEACON_ACTIVATE, 3F, 0.6F);
        Fx.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 3F, 0.5F);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || SHOWS.isEmpty()) return;
        SHOWS.removeIf(s -> {
            if (s.level != l) return false;
            if (!s.item.isAlive()) return true;
            int t = ++s.age[0];
            var dust = new DustParticleOptions(new Vector3f((s.color >> 16 & 255) / 255F, (s.color >> 8 & 255) / 255F, (s.color & 255) / 255F), 2F);
            Vec3 top = s.from.add(0, 3.5, 0);
            Vec3 at;
            if (t <= RISE) at = s.from.lerp(top, ease(t / (float) RISE));
            else if (t <= RISE + HOLD) at = top.add(0, Math.sin(t * 0.2) * 0.08, 0);
            else {
                // sink to the ground below the hover point
                double ground = s.from.y - 2.5;
                for (int dy = 0; dy < 12; dy++) {
                    var p = net.minecraft.core.BlockPos.containing(top.x, s.from.y - dy, top.z);
                    if (!l.getBlockState(p).getCollisionShape(l, p).isEmpty()) { ground = p.getY() + 1.1; break; }
                }
                float k = ease((t - RISE - HOLD) / (float) SINK);
                at = new Vec3(top.x, top.y + (ground - top.y) * k, top.z);
            }
            s.item.setPos(at.x, at.y, at.z);
            s.item.setDeltaMovement(Vec3.ZERO);
            if (t % 2 == 0) for (int y = 0; y < 24; y += 2) l.sendParticles(dust, at.x, at.y + y, at.z, 1, 0.12, 0.4, 0.12, 0);
            if (t % 3 == 0) l.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.25, 0.25, 0.25, 0.03);
            if (t == RISE) {
                FxNet.pillar(l, FxNet.newId(), new Vec3(at.x, s.from.y - 2, at.z), 1.4F, 30F, s.color, HOLD + SINK);
                Fx.sound(l, at, SoundEvents.BEACON_POWER_SELECT, 3F, 0.5F);
            }
            if (t == RISE + HOLD) Fx.sound(l, at, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 2.5F, 0.6F);
            if (t >= RISE + HOLD + SINK) {
                s.item.setNoGravity(false);
                s.item.setPickUpDelay(10);
                FxNet.shockwave(l, at, 6, s.color, 20);
                Fx.sound(l, at, SoundEvents.AMETHYST_CLUSTER_PLACE, 2F, 0.6F);
                return true;
            }
            return false;
        });
    }

    private static float ease(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
}
