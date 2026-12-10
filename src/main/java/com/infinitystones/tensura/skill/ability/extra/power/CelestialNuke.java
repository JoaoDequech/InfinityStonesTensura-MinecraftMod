package com.infinitystones.tensura.skill.ability.extra.power;

import com.infinitystones.tensura.skill.Stone;
import com.infinitystones.tensura.skill.ability.extra.Ability;
import com.infinitystones.tensura.skill.ability.extra.Aim;
import com.infinitystones.tensura.skill.ability.extra.ExtraSettings;
import com.infinitystones.tensura.skill.ability.extra.Executions;
import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.Ground;
import com.infinitystones.tensura.skill.ability.extra.Rules;
import com.infinitystones.tensura.skill.ability.extra.Tasks;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import com.infinitystones.tensura.skill.ability.extra.Terrain;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Celestial Annihilation (NUKE). Replaces the base node celestial_annihilation_aim. Aim a point (≤160), the sky above it
 * fills with layered magic circles that grow and spin faster while charging, then a colossal beam falls: white/purple
 * flash, heavy shake, double shockwave, flying debris, true damage (10000 at the centre down to 100 at the edge, nothing
 * resists it, hits players) and a flattened spherical crater carved over several ticks (no drops, unbreakables and block
 * entities kept, scorched rim). Scroll: scale 1–4 (crater radius 8/14/24/40); 3 and 4 are hidden (cap1 = 2 in the tree)
 * and only 4 plays the full nuclear animation (mushroom cloud, condensation ring, dust wall, ash, white-out).
 * One nuke per caster (re-use replaces).
 */
public final class CelestialNuke implements Ability {
    public static final CelestialNuke INSTANCE = new CelestialNuke();
    static final String MODE = "power.celestial_annihilation_aim";
    static final int FIRE = 100, CLOUD = 660; // the client keeps the mushroom cloud (about 30 s) after the impact
    private static final Map<UUID, Tasks.Handle> ACTIVE = new HashMap<>();
    /**
     * Crater radius per scale 1..6: 4 = Devastation (the classic nuclear animation), 5 = Nuke (the cinematic celestial
     * strike), 6 = the hidden one beyond it (complete gauntlet only: six-stone strike, widest blast, the land turns to hell).
     * 3 and up are hidden from the base tree.
     */
    private static final float[] RADIUS = {0, 8, 14, 24, 40, 52, 80};
    private static final int FULL_SCALE = 4, CELESTIAL_SCALE = 5, HELL_SCALE = 6, MAX_SCALE = 6, HIDDEN_FROM = 3;
    private static int fireTick(int scale) { return scale >= HELL_SCALE ? 220 : scale >= CELESTIAL_SCALE ? 160 : FIRE; }
    private static final float DAMAGE_CENTRE = 10000F, DAMAGE_EDGE = 100F;
    /** The Power Stone's own palette for the Nuke (scale 5): violets, white and a touch of gold. */
    static final int[] CELESTIAL_PALETTE = {0xA43CE6, 0xD9A6FF, 0xFFFFFF, 0x6E1FC4, 0xF2D02B, 0xC266FF};

    /** Highest scale this player may pick (the wheel caps it at 2 without the secret tier). */
    private static int maxScale(ServerPlayer p) {
        var node = com.infinitystones.tensura.skill.StoneTree.of(Stone.POWER).nodes.get("celestial_annihilation_aim");
        var spec = node == null ? null : com.infinitystones.tensura.wheel.AbilityMeta.setting(node, p);
        return spec == null ? HIDDEN_FROM - 1 : Math.max(1, Math.min(MAX_SCALE, spec.max()));
    }

    @Override public Stone stone() { return Stone.POWER; }

    @Override
    public boolean press(ServerPlayer p, boolean alt) {
        ServerLevel l = p.serverLevel();
        int scale = ExtraSettings.get(p, MODE, 1, 1, maxScale(p), 1);
        if (scale >= HELL_SCALE && !com.infinitystones.tensura.skill.GauntletStones.wearsComplete(p)) {
            Fx.fail(p, "infinity.extra.power.nuke.need_complete");
            scale = CELESTIAL_SCALE;
        }
        boolean full = scale >= FULL_SCALE;
        float radius = RADIUS[scale];
        int fire = fireTick(scale);
        Vec3 aim = Aim.point(p, scale >= HELL_SCALE ? 256 : 160);
        Vec3 ground = Ground.below(l, aim.add(0, 0.2, 0), 64);
        if (!l.hasChunkAt(BlockPos.containing(ground))) return Fx.fail(p, "infinity.extra.power.nuke.far");
        double skyY = Math.min(l.getMaxBuildHeight() + 40, ground.y + 40 + radius * (scale >= CELESTIAL_SCALE ? 1.2 : 1));
        Vec3 sky = new Vec3(ground.x, skyY, ground.z);

        Tasks.Handle old = ACTIVE.remove(p.getUUID());
        if (old != null) old.cancel();

        int id = PowerNet.newId();
        int style = (full ? PowerNet.FULL_NUKE : 0) | (scale >= CELESTIAL_SCALE ? PowerNet.CELESTIAL : 0) | (scale >= HELL_SCALE ? PowerNet.SIX : 0);
        PowerNet.nuke(l, id, sky, ground, p.position(), radius, fire, full ? fire + CLOUD : fire + 60, PowerUtil.COLOR, PowerUtil.ACCENT, style, scale >= CELESTIAL_SCALE ? 420 : 224);
        if (scale >= CELESTIAL_SCALE) {
            PowerUtil.farSound(l, sky, com.infinitystones.tensura.registry.ModSounds.NUKE_CHARGE.get(), 1F, scale >= HELL_SCALE ? 0.85F : 1F, 400);
        } else {
            Fx.sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 0.7F, 0.5F);
            Fx.sound(l, p.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.6F, 0.6F);
        }
        Fx.bar(p, Stone.POWER, "infinity.extra.power.nuke.charging", scale);
        Nuke n = new Nuke(p, l, id, sky, ground, radius, scale, fire);
        ACTIVE.put(p.getUUID(), n.handle = Tasks.add(n));
        return true;
    }

    private static final class Nuke implements Tasks.Task {
        final ServerPlayer p; final ServerLevel l; final int id; final Vec3 sky, ground; final float R; final int scale, FIRE;
        Tasks.Handle handle;
        boolean fired;
        Scar scar;

        Nuke(ServerPlayer p, ServerLevel l, int id, Vec3 sky, Vec3 ground, float r, int scale, int fire) {
            this.p = p; this.l = l; this.id = id; this.sky = sky; this.ground = ground; this.R = r; this.scale = scale; this.FIRE = fire;
        }

        boolean celestial() { return scale >= CELESTIAL_SCALE; }
        boolean hell() { return scale >= HELL_SCALE; }
        int col(int k) { return hell() ? PowerNet.STONE_COLORS[k % 6] : CELESTIAL_PALETTE[k % 6]; }

        /** Celestial charge: lightning walks the ground, the air trembles harder, everything is drawn up toward the sky. */
        private void celestialCharge(int age, float charge, RandomSource rnd) {
            if (age > FIRE * 0.35 && age % (hell() ? 3 : 6) == 0) {
                double a = rnd.nextDouble() * Math.PI * 2, rr = R * (0.3 + rnd.nextDouble() * 1.2);
                Vec3 g = Ground.below(l, ground.add(Math.cos(a) * rr, 30, Math.sin(a) * rr), 80);
                FxNet.bolt(l, sky.add(Math.cos(a) * R * 0.3, -4, Math.sin(a) * R * 0.3), g, col(rnd.nextInt(6)), 0.25F + 0.004F * R, 6);
                Fx.far(l, ParticleTypes.EXPLOSION, g.add(0, 0.5, 0), 1, 0.4, 0, 200);
                if (rnd.nextInt(3) == 0) PowerUtil.farSound(l, g, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5F, 0.6F + rnd.nextFloat() * 0.4F, 260);
            }
            if (age % 4 == 0) { // rubble and loose blocks torn off the ground and drawn up into the sky
                for (int k = 0; k < (hell() ? 4 : 2); k++) {
                    double a = rnd.nextDouble() * Math.PI * 2, rr = R * (0.3 + rnd.nextDouble());
                    Vec3 at = ground.add(Math.cos(a) * rr, 0.5, Math.sin(a) * rr);
                    BlockState st = PowerUtil.surface(l, at);
                    Vec3 v = sky.subtract(at).normalize().scale(0.35 + charge * 0.6);
                    PowerUtil.debris(l, at.add(0, 1, 0), st, v, 0.4F + rnd.nextFloat() * 0.7F, 70, 0);
                }
            }
            if (age > FIRE * 0.5 && age % 8 == 0) FxNet.shake(l, ground, R * 3, 0.6F + charge * (hell() ? 3.5F : 2F), 10);
            if (age == FIRE - 28) PowerUtil.farSound(l, sky, com.infinitystones.tensura.registry.ModSounds.NUKE_IMPLODE.get(), 1F, hell() ? 0.8F : 1F, 400);
            if (age == FIRE - 6) FxNet.flashAround(l, ground, R * 4, 0x000000, 0.55F, 6); // the world holds its breath
        }

        /** Celestial impact: shock rings in the stone colours, pillars erupting round the rim, aftershocks. */
        private void celestialAfter(int age, RandomSource rnd) {
            int t = age - FIRE;
            if (t >= 0 && t <= 15 && t % 3 == 0) FxNet.shockwave(l, ground.add(0, 0.5 + t * 0.3, 0), R * (3.2F + t * 0.12F), col(t / 3), 40);
            if (t == 10) {
                int n = hell() ? 12 : 8;
                for (int k = 0; k < n; k++) {
                    double a = Math.PI * 2 * k / n;
                    Vec3 rim = Ground.below(l, ground.add(Math.cos(a) * R * 1.05, 30, Math.sin(a) * R * 1.05), 80);
                    FxNet.pillar(l, 0, rim, 1.5F + R * 0.04F, hell() ? 160F : 110F, col(k), 50);
                }
            }
            if (t == 40 || t == 85 || (hell() && t == 130)) { // aftershocks
                FxNet.shockwave(l, ground.add(0, 0.3, 0), R * 2F, col(t), 30);
                FxNet.shake(l, ground, R * 4, hell() ? 3.5F : 2F, 20);
                PowerUtil.farSound(l, ground, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.4F, 400);
                Fx.far(l, ParticleTypes.EXPLOSION_EMITTER, ground.add(0, 2, 0), 4, R * 0.5, 0, 300);
            }
            if (t > 0 && t < 80 && t % 4 == 0) { // lightning still dancing on the rim
                double a = rnd.nextDouble() * Math.PI * 2, rr = R * (0.9 + rnd.nextDouble() * 0.6);
                Vec3 g = Ground.below(l, ground.add(Math.cos(a) * rr, 40, Math.sin(a) * rr), 100);
                FxNet.bolt(l, g.add(0, 28 + rnd.nextInt(20), 0), g, col(rnd.nextInt(6)), 0.3F, 5);
            }
            if (hell() && t == 30) PowerUtil.farSound(l, ground, com.infinitystones.tensura.registry.ModSounds.HELL_ROAR.get(), 1F, 0.9F, 400);
        }

        @Override
        public boolean tick(int age) {
            RandomSource rnd = l.random;
            if (age < FIRE) {
                float charge = age / (float) FIRE;
                // ascending pillar sparks from the caster for the first second
                if (age < 20 && age % 2 == 0) Fx.far(l, Fx.dust(Stone.POWER, 2F), p.position().add(0, 1 + age * 2.5, 0), 8, 0.4, 0.02, 160);
                // the sky circle breathes particles, the ground answers
                if (age % 3 == 0) {
                    Fx.far(l, ParticleTypes.REVERSE_PORTAL, sky, (int) (10 + 30 * charge), R * 0.7, 0.04, 220);
                    Fx.far(l, Fx.light(Stone.POWER, 2.5F), sky.add(0, -2, 0), 6 + (int) (14 * charge), R * 0.5, 0.0, 220);
                }
                if (age > 30 && age % 2 == 0) {
                    // dust and debris particles sucked up from the ground
                    for (int k = 0; k < 3; k++) {
                        double a = rnd.nextDouble() * Math.PI * 2, rr = R * (0.4 + rnd.nextDouble() * 0.8);
                        Vec3 s = ground.add(Math.cos(a) * rr, 0.3, Math.sin(a) * rr);
                        Vec3 v = sky.subtract(s).normalize();
                        l.sendParticles(Fx.dust(Stone.POWER, 2F), s.x, s.y, s.z, 0, v.x, v.y, v.z, 0.6 + charge);
                        l.sendParticles(ParticleTypes.END_ROD, s.x, s.y, s.z, 0, v.x, v.y, v.z, 0.5 + charge);
                    }
                }
                if (!celestial()) {
                    if (age % 20 == 0) PowerUtil.farSound(l, sky, SoundEvents.BEACON_POWER_SELECT, 0.6F, 0.5F + charge, 200);
                    if (age == 40) PowerUtil.farSound(l, sky, SoundEvents.WARDEN_SONIC_CHARGE, 0.7F, 0.5F, 200);
                    if (age == 70) PowerUtil.farSound(l, sky, SoundEvents.WARDEN_SONIC_CHARGE, 0.7F, 0.8F, 200);
                    if (age == 88) PowerUtil.farSound(l, sky, SoundEvents.END_PORTAL_SPAWN, 0.6F, 1.4F, 200);
                }
                if (age > 60 && age % 10 == 0) FxNet.shake(l, ground, 60, 0.4F + charge, 12);
                if (celestial()) celestialCharge(age, charge, rnd);
                return true;
            }
            if (age == FIRE) impact();
            if (celestial()) celestialAfter(age, rnd);
            if (age == FIRE + 8) {
                FxNet.shockwave(l, ground.add(0, 0.3, 0), R * 3.4F, 0xFFFFFF, 36);
                Fx.far(l, ParticleTypes.EXPLOSION_EMITTER, ground.add(0, 2, 0), 2 + scale, R * 0.6, 0, 220);
            }
            if (scale >= FULL_SCALE && age > FIRE && age < FIRE + 30 && age % 3 == 0) {
                // dust ring rolling out
                double rr = R * (0.5 + (age - FIRE) / 30.0 * 2.2);
                for (int k = 0; k < (celestial() ? 24 : 10); k++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    Fx.far(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, ground.add(Math.cos(a) * rr, 0.5, Math.sin(a) * rr), 1, 0.5, 0.02, 200);
                }
            }
            // smoke rising from the crater for 10 s
            if (age > FIRE && age % 4 == 0) {
                for (int k = 0; k < 2 + scale; k++) {
                    double a = rnd.nextDouble() * Math.PI * 2, rr = rnd.nextDouble() * R * 0.8;
                    Vec3 s = ground.add(Math.cos(a) * rr, 0.2, Math.sin(a) * rr);
                    PowerUtil.farMotion(l, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, s, new Vec3(0, 1, 0), 0.06, 200);
                }
            }
            if (scar != null && !scar.step()) scar = null;
            return age < FIRE + 200 || scar != null;
        }

        private void impact() {
            fired = true;
            FxNet.flashAround(l, ground, celestial() ? R * 5 : 120, 0xF4E4FF, celestial() ? 0.97F : 0.92F, celestial() ? 30 : 18);
            FxNet.shake(l, ground, celestial() ? R * 5 : 110, hell() ? 10F : celestial() ? 8.5F : scale >= FULL_SCALE ? 7F : 2.5F + scale, celestial() ? 80 : 50);
            FxNet.shockwave(l, ground.add(0, 0.2, 0), R * 2.4F, PowerUtil.COLOR, 30);
            if (hell()) PowerNet.braid(l, PowerNet.newId(), sky, ground, R * 0.32F, 63, 40);
            else FxNet.beam(l, sky, ground, PowerUtil.COLOR, celestial() ? 1.5F + R * 0.05F : 1.5F, celestial() ? 30 : 18);
            // the blast, thunder and rumble are played by each client after a delay that grows with the distance (NukeCloud)
            Fx.far(l, ParticleTypes.EXPLOSION_EMITTER, ground.add(0, 1, 0), 3 + scale * 2, R * 0.4, 0, 240);
            Fx.far(l, ParticleTypes.FLASH, ground.add(0, 2, 0), 4, R * 0.3, 0, 240);
            Fx.far(l, Fx.dust(Stone.POWER, 4F), ground.add(0, 2, 0), 120, R * 0.6, 0.2, 240);
            Fx.far(l, ParticleTypes.END_ROD, ground.add(0, 1, 0), 80, 1, 0.9, 240);

            // damage: true damage (nothing resists it, armour ignored), 10000 at the centre falling linearly to 100 at the edge
            // of the blast radius; everyone non-allied in it takes at least 100, players included (claims still protect)
            double reach = R * 1.6;
            Runnable blast = () -> {
                for (LivingEntity e : PowerUtil.victims(p, l, ground, reach)) {
                    double d = e.position().distanceTo(ground);
                    float k = (float) Math.max(0, 1 - d / reach);
                    Rules.trueHit(p, e, DAMAGE_EDGE + (DAMAGE_CENTRE - DAMAGE_EDGE) * k);
                    if (!e.isAlive()) continue;
                    PowerUtil.push(e, ground, 1.6 * (1 - d / reach) + 0.3, 0.9 * (1 - d / reach) + 0.3);
                    e.igniteForSeconds(hell() ? 30 : 4);
                }
            };
            if (scale >= HIDDEN_FROM) Executions.silently(p.server, blast); else blast.run();

            // flying debris
            RandomSource rnd = l.random;
            int count = celestial() ? (hell() ? 220 : 150) : 24 + 16 * scale;
            for (int k = 0; k < count; k++) {
                double a = rnd.nextDouble() * Math.PI * 2, rr = rnd.nextDouble() * R * 0.9;
                Vec3 at = ground.add(Math.cos(a) * rr, 0.5, Math.sin(a) * rr);
                BlockState st = PowerUtil.surface(l, at);
                double sp = (0.5 + rnd.nextDouble() * 0.9) * (celestial() ? 1.8 : 1);
                Vec3 vel = new Vec3(Math.cos(a) * sp, (0.9 + rnd.nextDouble() * 1.1) * (celestial() ? 1.6 : 1), Math.sin(a) * sp);
                PowerUtil.debris(l, at.add(0, 1, 0), st, vel, 0.5F + rnd.nextFloat() * 0.9F, 50, k % 4 == 0 ? PowerUtil.COLOR : 0);
            }

            scar = new Scar(p, l, BlockPos.containing(ground.add(0, -0.5, 0)), R, hell());
        }

        @Override
        public void end() {
            ACTIVE.remove(p.getUUID(), handle);
            if (!fired) PowerNet.kill(l, ground, id);
        }
    }

    /**
     * The scar of a nuke: a deep crater (depth about half the radius, dome above ground cleared), a scorched rim, burning
     * edge, and an outer ring (up to 1.5 R) where trees are stripped and the ground is burnt. Carved outward from the
     * centre over many ticks (per-tick caps in {@link Terrain}), no drops, claims and unbreakables respected.
     */
    private static final class Scar {
        final ServerPlayer p; final ServerLevel l; final BlockPos c; final double R; final boolean hell;
        /** The crater and rim lists are pure maths, built off the server thread (millions of blocks at the top scales). */
        final java.util.concurrent.CompletableFuture<long[][]> plan;
        Terrain.Job crater, rim, ring, inferno, lava;
        boolean fired, hellDone;

        Scar(ServerPlayer p, ServerLevel l, BlockPos c, double R, boolean hell) {
            this.p = p; this.l = l; this.c = c; this.R = R; this.hell = hell;
            plan = java.util.concurrent.CompletableFuture.supplyAsync(this::computeCrater);
            ring = Terrain.queue(l, p, ringColumns(), 700, this::burn);
        }

        private int perTick() { return (int) Math.max(1000, R * 30); }

        private long[][] computeCrater() {
            double depth = R * 0.5, up = R * 0.9;
            int ir = (int) Math.ceil(R * 1.35), idp = (int) Math.ceil(depth * 1.3), iu = (int) Math.ceil(up);
            int buckets = (int) Math.ceil(R * 1.8) + 2;
            LongList[] carve = new LongList[buckets], edge = new LongList[buckets];
            for (int i = 0; i < buckets; i++) { carve[i] = new LongArrayList(); edge[i] = new LongArrayList(); }
            for (int dx = -ir; dx <= ir; dx++) for (int dz = -ir; dz <= ir; dz++) {
                double hz = (dx * dx + dz * dz) / (R * R);
                if (hz > 1.7) continue;
                double jag = 1 + 0.08 * Math.sin(dx * 0.37 + dz * 0.21) * Math.cos(dz * 0.29 - dx * 0.13) + 0.04 * Math.sin(dx * 1.7 + dz * 0.9);
                for (int dy = -idp; dy <= iu; dy++) {
                    double v = hz + (dy <= 0 ? (dy * dy) / (depth * depth) : (dy * dy) / (up * up));
                    int b = Math.min(buckets - 1, (int) Math.sqrt(dx * dx + dy * dy * 1.5 + dz * dz));
                    if (v <= jag) carve[b].add(c.offset(dx, dy, dz).asLong());
                    else if (dy <= 0 && v <= jag * 1.3) edge[b].add(c.offset(dx, dy, dz).asLong());
                }
            }
            return new long[][]{concat(carve), concat(edge)};
        }

        private void queueCrater(long[][] lists) {
            crater = Terrain.queue(l, p, lists[0], perTick(), Terrain.AIR);
            rim = Terrain.queue(l, p, lists[1], perTick() / 2, (lv, pos, old, r) -> {
                if (!old.isSolidRender(lv, pos) || !old.getFluidState().isEmpty()) return null;
                int k = r.nextInt(20);
                if (k < 3) return Blocks.MAGMA_BLOCK.defaultBlockState();
                if (k < 9) return Blocks.BLACKSTONE.defaultBlockState();
                if (k < 13) return Blocks.BASALT.defaultBlockState();
                if (k < 16) return Blocks.COAL_BLOCK.defaultBlockState();
                return null;
            });
        }

        private static long[] concat(LongList[] parts) {
            int n = 0;
            for (LongList x : parts) n += x.size();
            long[] out = new long[n];
            int i = 0;
            for (LongList x : parts) for (int k = 0; k < x.size(); k++) out[i++] = x.getLong(k);
            return out;
        }

        /** Surface slice of every column between the crater edge and 1.5 R (trees included), nearest first. */
        private long[] ringColumns() {
            int ir = (int) Math.ceil(R * 1.5);
            int buckets = ir + 2;
            LongList[] parts = new LongList[buckets];
            for (int i = 0; i < buckets; i++) parts[i] = new LongArrayList();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int dx = -ir; dx <= ir; dx++) for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < R * 0.95 || d > R * 1.5) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                if (!l.hasChunk(x >> 4, z >> 4)) continue;
                int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                for (int y = top - 1; y >= Math.max(l.getMinBuildHeight(), top - 28); y--) parts[Math.min(buckets - 1, (int) d)].add(m.set(x, y, z).asLong());
            }
            return concat(parts);
        }

        private BlockState burn(ServerLevel lv, BlockPos pos, BlockState old, RandomSource r) {
            double d = Math.sqrt(pos.distSqr(new BlockPos(c.getX(), pos.getY(), c.getZ()))) / R;
            if (!old.getFluidState().isEmpty()) return null;
            if (old.is(BlockTags.LEAVES)) return Blocks.AIR.defaultBlockState();
            if (old.is(BlockTags.LOGS)) {
                if (r.nextFloat() > (d < 1.25 ? 0.9F : 0.5F)) return null;
                BlockState charred = r.nextInt(4) == 0 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
                return old.hasProperty(BlockStateProperties.AXIS) && charred.hasProperty(BlockStateProperties.AXIS)
                        ? charred.setValue(BlockStateProperties.AXIS, old.getValue(BlockStateProperties.AXIS)) : charred;
            }
            if (old.canBeReplaced() && !old.isSolidRender(lv, pos)) return Blocks.AIR.defaultBlockState();
            if (old.is(Blocks.GRASS_BLOCK) || old.is(Blocks.PODZOL) || old.is(Blocks.MYCELIUM)) {
                if (r.nextFloat() > (d < 1.25 ? 1F : 0.6F)) return null;
                return r.nextBoolean() ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState();
            }
            return null;
        }

        /** @return false when the scar is finished. */
        boolean step() {
            if (crater == null) {
                if (!plan.isDone()) return true;
                queueCrater(plan.join());
            }
            if (!crater.done() || !rim.done() || !ring.done()) return true;
            if (!fired) { fired = true; ignite(); if (hell) startHell(); }
            if (hell && !hellDone) {
                if (!inferno.done() || !lava.done()) return true;
                hellDone = true;
                hellFires();
                hellBiome();
            }
            return false;
        }

        // ---------------------------------------------------------------- the land turns to hell (top scale)

        /** Hell reaches this far from the centre. */
        private double hellR() { return R * 2.2; }

        private void startHell() {
            int ir = (int) Math.ceil(hellR());
            int buckets = ir + 2;
            LongList[] parts = new LongList[buckets];
            for (int i = 0; i < buckets; i++) parts[i] = new LongArrayList();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int dx = -ir; dx <= ir; dx++) for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < R * 0.85 || d > hellR()) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                if (!l.hasChunk(x >> 4, z >> 4)) continue;
                int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                for (int y = top - 1; y >= Math.max(l.getMinBuildHeight(), top - 7); y--) parts[Math.min(buckets - 1, (int) d)].add(m.set(x, y, z).asLong());
            }
            inferno = Terrain.queue(l, p, concat(parts), perTick(), this::hellify);
            // a lake of lava on the crater floor
            LongList pool = new LongArrayList();
            double depth = R * 0.5;
            int lr = (int) (R * 0.9);
            for (int dx = -lr; dx <= lr; dx++) for (int dz = -lr; dz <= lr; dz++) {
                double hz = (dx * dx + dz * dz) / (R * R);
                if (hz > 0.8) continue;
                int floor = c.getY() - (int) Math.floor(depth * Math.sqrt(1 - hz) * 0.92);
                int deep = 2 + (int) ((0.8 - hz) * 6);
                for (int y = floor; y <= floor + deep; y++) pool.add(BlockPos.asLong(c.getX() + dx, y, c.getZ() + dz));
            }
            lava = Terrain.queue(l, p, pool.toLongArray(), perTick(), (lv, pos, old, r) ->
                    old.isAir() || old.canBeReplaced() ? Blocks.LAVA.defaultBlockState() : null);
        }

        /** Surface turned to the stuff of hell; the further out, the more of the old land survives. */
        private BlockState hellify(ServerLevel lv, BlockPos pos, BlockState old, RandomSource r) {
            double d = Math.sqrt(pos.distSqr(new BlockPos(c.getX(), pos.getY(), c.getZ()))) / R;
            float keep = (float) Math.max(0, (d - 1.5) / 0.7) * 0.7F; // ragged outer edge
            if (r.nextFloat() < keep) return null;
            if (!old.getFluidState().isEmpty()) return old.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) ? null
                    : r.nextInt(5) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(); // the water boils away
            if (old.is(BlockTags.LEAVES) || old.is(Blocks.SNOW) || old.is(BlockTags.ICE)) return Blocks.AIR.defaultBlockState();
            if (old.is(BlockTags.LOGS)) return r.nextInt(3) == 0 ? Blocks.AIR.defaultBlockState() : Blocks.BASALT.defaultBlockState();
            if (old.canBeReplaced() || !old.isSolidRender(lv, pos)) return old.isAir() ? null : Blocks.AIR.defaultBlockState();
            boolean top = lv.getBlockState(pos.above()).isAir();
            int k = r.nextInt(100);
            if (top) {
                if (k < 42) return Blocks.NETHERRACK.defaultBlockState();
                if (k < 56) return Blocks.CRIMSON_NYLIUM.defaultBlockState();
                if (k < 68) return Blocks.SOUL_SOIL.defaultBlockState();
                if (k < 80) return Blocks.MAGMA_BLOCK.defaultBlockState();
                if (k < 90) return Blocks.BLACKSTONE.defaultBlockState();
                return Blocks.BASALT.defaultBlockState();
            }
            if (k < 70) return Blocks.NETHERRACK.defaultBlockState();
            if (k < 85) return Blocks.BLACKSTONE.defaultBlockState();
            if (k < 92) return Blocks.MAGMA_BLOCK.defaultBlockState();
            return null;
        }

        /** Eternal fire on the netherrack and pools of lava scattered over the burnt land. */
        private void hellFires() {
            RandomSource r = l.random;
            Terrain.Session t = new Terrain.Session(p);
            for (int k = 0; k < (int) (R * 14); k++) {
                double a = r.nextDouble() * Math.PI * 2, rr = R * (0.9 + r.nextDouble() * 1.3);
                int x = c.getX() + (int) Math.round(Math.cos(a) * rr), z = c.getZ() + (int) Math.round(Math.sin(a) * rr);
                if (!l.hasChunk(x >> 4, z >> 4)) continue;
                BlockPos fp = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
                if (!t.may(fp)) continue;
                BlockState below = l.getBlockState(fp.below());
                if (k % 9 == 0 && below.is(Blocks.NETHERRACK)) {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        BlockPos lp = fp.offset(dx, -1, dz);
                        if (t.may(lp) && l.getBlockState(lp).isSolidRender(l, lp)) l.setBlockAndUpdate(lp, Blocks.LAVA.defaultBlockState());
                    }
                } else if (l.isEmptyBlock(fp) && BaseFireBlock.canBePlacedAt(l, fp, Direction.UP)) l.setBlockAndUpdate(fp, BaseFireBlock.getState(l, fp));
            }
        }

        /** The biome becomes a crimson forest of the Nether: red fog, falling embers, its own music. */
        private void hellBiome() {
            var reg = l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
            var hellBiome = reg.getHolder(net.minecraft.world.level.biome.Biomes.CRIMSON_FOREST).orElse(null);
            if (hellBiome == null) return;
            double hr = hellR();
            Terrain.Session t = new Terrain.Session(p);
            List<net.minecraft.world.level.chunk.ChunkAccess> touched = new ArrayList<>();
            int c0x = (int) Math.floor((c.getX() - hr) / 16), c1x = (int) Math.floor((c.getX() + hr) / 16);
            int c0z = (int) Math.floor((c.getZ() - hr) / 16), c1z = (int) Math.floor((c.getZ() + hr) / 16);
            for (int cx = c0x; cx <= c1x; cx++) for (int cz = c0z; cz <= c1z; cz++) {
                if (!l.hasChunk(cx, cz)) continue;
                if (!t.may(new BlockPos(cx * 16 + 8, c.getY(), cz * 16 + 8))) continue; // claims keep their biome
                var ch = l.getChunk(cx, cz);
                ch.fillBiomesFromNoise((qx, qy, qz, sampler) -> {
                    double dx = (qx << 2) + 2 - c.getX(), dz = (qz << 2) + 2 - c.getZ();
                    return dx * dx + dz * dz <= hr * hr ? hellBiome : ch.getNoiseBiome(qx, qy, qz);
                }, l.getChunkSource().randomState().sampler());
                ch.setUnsaved(true);
                touched.add(ch);
            }
            if (!touched.isEmpty()) l.getChunkSource().chunkMap.resendBiomesForChunks(touched);
        }

        /** Fires along the rim. */
        private void ignite() {
            RandomSource r = l.random;
            Terrain.Session t = new Terrain.Session(p);
            int tries = (int) (R * 4);
            for (int k = 0; k < tries; k++) {
                double a = r.nextDouble() * Math.PI * 2, rr = R * (0.95 + r.nextDouble() * 0.35);
                int x = c.getX() + (int) Math.round(Math.cos(a) * rr), z = c.getZ() + (int) Math.round(Math.sin(a) * rr);
                if (!l.hasChunk(x >> 4, z >> 4)) continue;
                BlockPos fp = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
                if (l.isEmptyBlock(fp) && BaseFireBlock.canBePlacedAt(l, fp, Direction.UP) && t.may(fp)) l.setBlockAndUpdate(fp, BaseFireBlock.getState(l, fp));
            }
        }
    }
}
