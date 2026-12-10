package com.infinitystones.tensura.skill.ability.extra.power;

import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.Ground;
import com.infinitystones.tensura.skill.ability.extra.Tasks;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A film-style ground impact, shared by the slams and falls of the Power stone (no cutscene, nothing changes in the world):
 * frame 0 a white-hot flash and a short light wash; a fast thin ring then a slow wide one; a crown of real ground blocks
 * thrown out and up; glowing cracks running out; a column of heat that fades into a rising smoke pillar; a quake, and a
 * deep boom a few ticks late (the sound arriving after the light).
 */
public final class Impact {
    private Impact() {}

    /** @param scale 1 = a big hit (about 5 blocks), 2 = a huge one */
    public static void ground(ServerLevel l, Vec3 c, float scale, int hot, int main) {
        Vec3 g = Ground.below(l, c.add(0, 1.5, 0), 4);
        float r = 5F * scale;
        FxNet.flare(l, g.add(0, 0.8, 0), 3.5F * scale, 0xFFFFFF, 5);
        FxNet.flare(l, g.add(0, 0.8, 0), 5F * scale, hot, 12);
        FxNet.flashAround(l, g, 10 * scale, hot, 0.25F, 6);
        FxNet.shockwave(l, g.add(0, 0.12, 0), r * 0.7F, 0xFFFFFF, 8);
        FxNet.shockwave(l, g.add(0, 0.2, 0), r * 1.4F, main, 22);
        FxNet.shake(l, g, 18 + 10 * scale, 1.6F * scale, 14);
        FxNet.pillar(l, 0, g, 0.9F * scale, 7F * scale, hot, 12);
        BlockState floor = PowerUtil.surface(l, g);
        int crown = (int) (10 * scale);
        for (int k = 0; k < crown; k++) {
            double an = Math.PI * 2 * k / crown + l.random.nextDouble() * 0.3;
            double out = 0.25 + l.random.nextDouble() * 0.2;
            Vec3 at = g.add(Math.cos(an) * 0.8 * scale, 0.3, Math.sin(an) * 0.8 * scale);
            PowerUtil.debris(l, at, floor, new Vec3(Math.cos(an) * out, 0.55 + l.random.nextDouble() * 0.45, Math.sin(an) * out),
                    0.45F + l.random.nextFloat() * 0.35F, 26, 0);
        }
        int cracks = 5 + (int) (3 * scale);
        for (int k = 0; k < cracks; k++) {
            double an = Math.PI * 2 * k / cracks + l.random.nextDouble() * 0.5;
            double len = r * (0.5 + l.random.nextDouble() * 0.4);
            Vec3 mid = Ground.below(l, g.add(Math.cos(an + 0.15) * len * 0.5, 2, Math.sin(an + 0.15) * len * 0.5), 5);
            Vec3 tip = Ground.below(l, g.add(Math.cos(an) * len, 2, Math.sin(an) * len), 5);
            FxNet.beam(l, g.add(0, 0.07, 0), mid.add(0, 0.07, 0), hot, 0.2F, 50);
            FxNet.beam(l, mid.add(0, 0.07, 0), tip.add(0, 0.07, 0), hot, 0.12F, 44);
        }
        Fx.far(l, ParticleTypes.EXPLOSION_EMITTER, g.add(0, 0.5, 0), 1, 0, 0, 96);
        Fx.far(l, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, g.add(0, 0.5, 0), (int) (12 * scale), 0.8 * scale, 0.02, 96);
        Fx.sound(l, g, SoundEvents.WARDEN_SONIC_BOOM, 0.3F, 1.6F);
        Tasks.add(a -> {
            if (a == 3) PowerUtil.farSound(l, g, SoundEvents.GENERIC_EXPLODE, 0.8F, 0.55F, 90);
            if (a == 6) Fx.sound(l, g, SoundEvents.DRIPSTONE_BLOCK_BREAK, 0.6F, 0.5F);
            if (a > 2 && a % 2 == 0) Fx.at(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, g.add(0, 0.6 + a * 0.15, 0), 3, 0.6 * scale, 0.01);
            return a < 24;
        });
    }
}
