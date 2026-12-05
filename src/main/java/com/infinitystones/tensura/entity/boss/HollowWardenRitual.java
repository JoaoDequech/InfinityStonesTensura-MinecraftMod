package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Summoning ritual of the Hollow Warden: a block of netherite thrown onto the altar at the heart of the
 * Hollow Sanctum (polished blackstone on two polished basalt) is lifted, burns away, and the Warden rises.
 * Works again after every kill, so more than one gauntlet can exist in a world. One Warden at a time per temple.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class HollowWardenRitual {

    private HollowWardenRitual() {}

    private static final ResourceKey<Structure> SANCTUM = ResourceKey.create(Registries.STRUCTURE, InfinityStones.id("hollow_sanctum"));
    private static final int RITUAL_TICKS = 70;

    private record Rite(ServerLevel level, BlockPos altar, int[] age) {}
    private static final List<Rite> RITES = new ArrayList<>();

    /** The altar: polished blackstone on top of two polished basalt. */
    static boolean isAltar(ServerLevel l, BlockPos top) {
        return l.getBlockState(top).is(Blocks.POLISHED_BLACKSTONE)
                && l.getBlockState(top.below()).is(Blocks.POLISHED_BASALT)
                && l.getBlockState(top.below(2)).is(Blocks.POLISHED_BASALT);
    }

    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel l)) return;
        if (item.tickCount % 10 != 0 || !item.onGround() || !item.getItem().is(Items.NETHERITE_BLOCK)) return;
        BlockPos top = item.blockPosition().below();
        if (!isAltar(l, top)) return;
        Structure sanctum = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SANCTUM);
        if (sanctum == null || !l.structureManager().getStructureWithPieceAt(top, sanctum).isValid()) return;
        for (Rite r : RITES) if (r.level == l && r.altar.closerThan(top, 2)) return;
        if (!l.getEntitiesOfClass(HollowWardenEntity.class, new AABB(top).inflate(64), w -> w.isAlive()).isEmpty()) return;
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) item.discard();
        RITES.add(new Rite(l, top.immutable(), new int[]{0}));
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || RITES.isEmpty()) return;
        RITES.removeIf(r -> {
            if (r.level != l) return false;
            int t = ++r.age[0];
            Vec3 c = Vec3.atCenterOf(r.altar).add(0, 0.6, 0);
            float k = t / (float) RITUAL_TICKS;
            // the netherite floats, spins, and burns into the altar; six coloured threads coil around it
            int[] gems = {0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};
            for (int g = 0; g < 6; g++) {
                double a = t * 0.25 + g * Math.PI / 3;
                double rr = 3.5 * (1 - k) + 0.4;
                Vec3 p = c.add(Math.cos(a) * rr, 0.5 + k * 2.5, Math.sin(a) * rr);
                l.sendParticles(new DustParticleOptions(rgb(gems[g]), 1.6F), p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0);
            }
            l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + k * 2, c.z, 4, 0.25, 0.25, 0.25, 0.02);
            if (t % 8 == 0) l.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 10, 1.5, 0.2, 1.5, 0.02);
            if (t == 1) {
                l.playSound(null, r.altar, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 3F, 0.5F);
                l.playSound(null, r.altar, HollowWardenSounds.RITUAL.get(), SoundSource.HOSTILE, 5F, 1.0F);
            }
            if (t == 30) l.playSound(null, r.altar, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 4F, 0.5F);
            if (t == 50) l.playSound(null, r.altar, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 4F, 0.45F);
            if (t >= RITUAL_TICKS) {
                l.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 2, c.z, 1, 0, 0, 0, 0);
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
                l.playSound(null, r.altar, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.HOSTILE, 4F, 0.5F);
                summon(l, r.altar);
                return true;
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ the drop: relics float out of the heart
    private record Relic(ItemEntity item, Vec3 heart, int[] age) {}
    private static final List<Relic> RELICS = new ArrayList<>();

    /** Loot that just fell out of the dying Warden: hovers in its heart, then sinks to the ground under a beam. */
    static void markRelics(ServerLevel l, Vec3 heart, double r) {
        for (ItemEntity it : l.getEntitiesOfClass(ItemEntity.class, new AABB(heart, heart).inflate(r))) {
            it.setUnlimitedLifetime();
            it.setInvulnerable(true);
            it.setGlowingTag(true);
            it.setNoGravity(true);
            it.setPickUpDelay(60);
            it.setPos(heart.x, heart.y, heart.z);
            it.setDeltaMovement(Vec3.ZERO);
            RELICS.add(new Relic(it, heart, new int[]{0}));
        }
    }

    @SubscribeEvent
    public static void onRelicTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || RELICS.isEmpty()) return;
        RELICS.removeIf(r -> {
            ItemEntity it = r.item;
            if (it.level() != l) return false;
            if (it.isRemoved()) return true;
            int t = ++r.age[0];
            Vec3 p = it.position();
            if (t < 60) {                                    // hangs in the air where the heart was, turning
                it.setDeltaMovement(0, Math.sin(t * 0.2) * 0.01, 0);
                l.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 0.3, p.z, 3, 0.3, 0.3, 0.3, 0.02);
            } else if (t == 60) {
                it.setNoGravity(false);
                l.playSound(null, it.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3F, 0.6F);
            } else if (!it.onGround()) {
                it.setDeltaMovement(it.getDeltaMovement().multiply(0.6, 0.35, 0.6));   // sinks slowly
            }
            if (t % 3 == 0) {                                // a pillar of light marks it
                for (int y = 0; y < 24; y += 2)
                    l.sendParticles(new DustParticleOptions(new Vector3f(1F, 0.85F, 0.55F), 1.2F), p.x, p.y + y, p.z, 1, 0.05, 0.4, 0.05, 0);
            }
            return t > 1200;
        });
    }

    /** The Warden rises in front of the altar, facing the nearest player. */
    private static void summon(ServerLevel l, BlockPos altar) {
        HollowWardenEntity w = ModEntities.HOLLOW_WARDEN.get().create(l);
        if (w == null) return;
        BlockPos floor = altar.below(2);
        var near = l.getNearestPlayer(altar.getX(), altar.getY(), altar.getZ(), 48, false);
        Vec3 dir = near == null ? new Vec3(0, 0, 1) : near.position().subtract(Vec3.atCenterOf(altar)).multiply(1, 0, 1).normalize();
        Vec3 want = Vec3.atBottomCenterOf(floor).subtract(dir.scale(9));
        w.moveTo(want.x, floor.getY(), want.z, (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90F, 0F);
        w.setArenaCenter(floor);
        w.finalizeSpawn(l, l.getCurrentDifficultyAt(floor), MobSpawnType.EVENT, null);
        Vec3 safe = w.safeSpot(want, Vec3.atBottomCenterOf(floor).add(dir.scale(3)));
        w.moveTo(safe.x, safe.y, safe.z, w.getYRot(), 0F);
        l.addFreshEntity(w);
    }

    private static Vector3f rgb(int c) {
        return new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F);
    }
}
