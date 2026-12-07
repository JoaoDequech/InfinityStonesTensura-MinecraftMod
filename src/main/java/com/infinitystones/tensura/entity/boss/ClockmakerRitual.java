package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.registry.ModEntities;
import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Summoning rite of the Time Stone guardian. At the Time Stone's seat in the sanctum (where only its hologram hangs
 * now), a Clock laid at its feet under the night sky stops in mid-air; the sky runs through a whole day and night in
 * a few seconds (it ends at the same hour it started), a golden dial opens overhead and the Clockmaker descends from
 * it. One Clockmaker at a time; works again after every kill (the stone itself only falls once per world).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class ClockmakerRitual {
    private ClockmakerRitual() {}

    public static final String STONE = "time";
    private static final int SKY = 80, SPAWN_AT = 120, TICKS = 150, TIME = 0x40FF70, GOLD = 0xE8C060, WHITE = 0xE8FFF0;

    private static final class Rite {
        final ServerLevel level; final BlockPos altar; final ItemEntity clock; final Vec3 spawn;
        int age; ClockmakerEntity boss;
        Rite(ServerLevel l, BlockPos a, ItemEntity c, Vec3 s) { level = l; altar = a; clock = c; spawn = s; }
    }
    private static final List<Rite> RITES = new ArrayList<>();
    private static final Map<UUID, Long> HINTED = new HashMap<>();

    @javax.annotation.Nullable
    private static BlockPos altarNear(ServerLevel l, Vec3 p) {
        var seat = StoneSeats.altarNear(l, StoneSeats.TIME, p, 6);
        return seat == null ? null : BlockPos.containing(seat.pos());
    }

    private static boolean night(ServerLevel l) {
        long t = l.getDayTime() % 24000;
        return t >= 13000 && t <= 23000;
    }

    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel l)) return;
        if (item.tickCount % 10 != 0 || !item.getItem().is(Items.CLOCK)) return;
        if (!item.onGround() && item.getDeltaMovement().lengthSqr() > 1.0E-4) return;
        BlockPos top = altarNear(l, item.position());
        if (top == null) return;
        if (!night(l)) {
            if (item.tickCount % 100 == 0) for (ServerPlayer p : l.players()) if (p.distanceToSqr(item) < 100)
                p.displayClientMessage(Component.translatable("infinity.clockmaker.day").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC), true);
            return;
        }
        for (Rite r : RITES) if (r.level == l && r.altar.closerThan(top, 8)) return;
        if (!l.getEntitiesOfClass(ClockmakerEntity.class, new AABB(top).inflate(64), c -> c.isAlive()).isEmpty()) return;
        ItemStack one = item.getItem().split(1);
        if (item.getItem().isEmpty()) item.discard();
        ItemEntity h = new ItemEntity(l, item.getX(), item.getY() + 0.3, item.getZ(), one);
        h.setNoGravity(true); h.setNeverPickUp(); h.setUnlimitedLifetime(); h.setInvulnerable(true); h.setGlowingTag(true);
        l.addFreshEntity(h);
        PowerForge.restore(l, item.position());   // the hall is whole again for every fight while the stone is unclaimed
        RITES.add(new Rite(l, item.blockPosition().immutable(), h, spawnSpot(l, item.blockPosition())));
    }

    /** The open floor spot nearest to the pedestal where he fits (2 wide, 4 tall), 4-9 blocks away. */
    private static Vec3 spawnSpot(ServerLevel l, BlockPos altar) {
        Vec3 best = Vec3.atBottomCenterOf(altar.offset(0, 0, 5));
        double bestD = Double.MAX_VALUE;
        for (int r = 4; r <= 9; r++) for (int a = 0; a < 16; a++) {
            double ang = a * Math.PI / 8;
            BlockPos p = BlockPos.containing(altar.getX() + 0.5 + Math.cos(ang) * r, altar.getY(), altar.getZ() + 0.5 + Math.sin(ang) * r);
            if (l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty()) continue;
            boolean fits = true;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 3, 1)))
                if (!l.getBlockState(q).getCollisionShape(l, q).isEmpty()) { fits = false; break; }
            if (fits && r < bestD) { bestD = r; best = Vec3.atBottomCenterOf(p); }
        }
        return best;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        if (l.getGameTime() % 40 == 0) hint(l);
        if (RITES.isEmpty()) return;
        RITES.removeIf(r -> r.level == l && tick(l, r));
    }

    private static boolean tick(ServerLevel l, Rite r) {
        int t = ++r.age;
        Vec3 base = Vec3.atCenterOf(r.altar).add(0, 0.6, 0);
        Vec3 c = base.add(0, Math.min(1, t / 25.0) * 2.2, 0);
        var green = new DustParticleOptions(new Vector3f(0.3F, 1F, 0.45F), 1.4F);
        // ACT 1 (0-30): the clock rises and stops dead in the air; every sound in the room stops with it
        if (r.clock.isAlive() && t < SPAWN_AT) { r.clock.setPos(c.x, c.y, c.z); r.clock.setDeltaMovement(Vec3.ZERO); }
        if (t == 1) { Fx.sound(l, base, SoundEvents.NOTE_BLOCK_HAT.value(), 2F, 0.6F); FxNet.clock(l, FxNet.newId(), c, 1.4F, GOLD, SPAWN_AT, 2F); }
        if (t < 30 && t % 5 == 0) Fx.sound(l, base, SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F, 0.6F + t * 0.01F);
        if (t == 30) { Fx.sound(l, base, SoundEvents.BELL_BLOCK, 3F, 0.5F); FxNet.flare(l, c, 2F, TIME, 10); }
        if (t % 2 == 0) l.sendParticles(green, c.x, c.y, c.z, 4, 0.3, 0.3, 0.3, 0);
        // ACT 2 (30-110): the sky runs a whole day forward in seconds (and lands on the same hour), the floor dial turns
        if (t > 30 && t <= 30 + SKY) {
            l.setDayTime(l.getDayTime() + 24000 / SKY);
            if (t % 10 == 0) Fx.sound(l, base, SoundEvents.BELL_BLOCK, 2F, 0.5F + (t - 30) / (float) SKY * 0.8F);
        }
        if (t == 40) FxNet.clock(l, FxNet.newId(), r.spawn.add(0, 0.07, 0), 7, TIME, TICKS - 40, 3F);
        if (t > 40 && t < SPAWN_AT && t % 3 == 0) {                         // the hours spiral in toward the spot
            double a = t * 0.4, rr = 7 - (t - 40) * 0.07;
            Vec3 p = r.spawn.add(Math.cos(a) * rr, 0.3, Math.sin(a) * rr);
            l.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0.05, 0, 0.01);
        }
        // ACT 3 (100-150): a golden dial opens in the sky over the spot; he descends from it, upright, calm
        if (t == 100) {
            FxNet.portal(l, FxNet.newId(), r.spawn.add(0, 11, 0), new Vec3(0, -1, 0), 3.5F, GOLD, TICKS - 100 + 20);
            FxNet.clock(l, FxNet.newId(), r.spawn.add(0, 11, 0), 4, GOLD, TICKS - 100 + 20, 6F);
            Fx.sound(l, r.spawn, SoundEvents.BEACON_ACTIVATE, 3F, 0.7F);
        }
        if (t == SPAWN_AT) {
            r.clock.discard();
            FxNet.flare(l, c, 3F, WHITE, 10);
            ClockmakerEntity boss = ModEntities.CLOCKMAKER.get().create(l);
            if (boss != null) {
                boss.moveTo(r.spawn.x, r.spawn.y + 10, r.spawn.z, (float) Math.toDegrees(Math.atan2(r.altar.getZ() + 0.5 - r.spawn.z, r.altar.getX() + 0.5 - r.spawn.x)) + 90, 0);
                boss.finalizeSpawn(l, l.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.EVENT, null);
                boss.setCarriesStone(!StoneBossLedger.get(l.getServer()).isClaimed(STONE));
                boss.setNoGravity(true);
                l.addFreshEntity(boss);
                r.boss = boss;
            }
        }
        if (r.boss != null && t > SPAWN_AT && t <= TICKS) {
            double y = r.spawn.y + 10 * (1 - (t - SPAWN_AT) / (double) (TICKS - SPAWN_AT));
            r.boss.setPos(r.spawn.x, y, r.spawn.z);
            r.boss.setDeltaMovement(Vec3.ZERO);
            l.sendParticles(green, r.spawn.x, y + 2, r.spawn.z, 6, 0.6, 1.2, 0.6, 0);
        }
        if (t >= TICKS) {
            if (r.boss != null) { r.boss.setNoGravity(false); r.boss.setPos(r.spawn.x, r.spawn.y, r.spawn.z); }
            FxNet.shockwave(l, r.spawn.add(0, 0.1, 0), 12, TIME, 24);
            Fx.sound(l, r.spawn, SoundEvents.AMETHYST_BLOCK_RESONATE, 3F, 0.5F);
            return true;
        }
        return false;
    }

    private static void hint(ServerLevel l) {
        if (l.players().isEmpty()) return;
        for (ServerPlayer p : l.players()) {
            if (p.isSpectator()) continue;
            Long last = HINTED.get(p.getUUID());
            if (last != null && l.getGameTime() - last < 1200) continue;
            var seat = StoneSeats.altarNear(l, StoneSeats.TIME, p.position(), 8);
            if (seat == null) continue;
            if (!RITES.isEmpty() || !l.getEntitiesOfClass(ClockmakerEntity.class, p.getBoundingBox().inflate(64), c -> c.isAlive()).isEmpty()) continue;
            HINTED.put(p.getUUID(), l.getGameTime());
            p.sendSystemMessage(Component.translatable("infinity.clockmaker.hint").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
            Fx.sound(l, seat.pos(), SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 0.6F);
        }
    }
}
