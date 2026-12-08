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
 * Summoning rite of the Space Stone guardian. At the Tesseract's seat in the northern village (where only its
 * hologram hangs now), an Eye of Ender and an Ender Pearl laid down together rise and circle each other faster and
 * faster until they fall into one point; a blue rift tears open in the air, things from other shores look through it
 * and are gone, and the Warden steps out of it. One Warden at a time; works again after every kill (the stone itself
 * only falls once per world).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class RiftWardenRitual {
    private RiftWardenRitual() {}

    public static final String STONE = "space";
    private static final int MERGE = 50, RIFT = 60, SPAWN_AT = 120, TICKS = 150, SPACE = 0x3C8CFF, CYAN = 0x7FE8FF, WHITE = 0xE8F0FF;

    private static final class Rite {
        final ServerLevel level; final BlockPos altar; final ItemEntity eye, pearl; final Vec3 spawn;
        int age; RiftWardenEntity boss;
        Rite(ServerLevel l, BlockPos a, ItemEntity e, ItemEntity p, Vec3 s) { level = l; altar = a; eye = e; pearl = p; spawn = s; }
    }
    private static final List<Rite> RITES = new ArrayList<>();
    private static final Map<UUID, Long> HINTED = new HashMap<>();

    @javax.annotation.Nullable
    private static BlockPos altarNear(ServerLevel l, Vec3 p) {
        var seat = StoneSeats.altarNear(l, StoneSeats.SPACE, p, 6);
        return seat == null ? null : BlockPos.containing(seat.pos());
    }

    /** How far around the altar both halves of the offering may lie. */
    private static final double OFFER_R = 6.0;

    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel l)) return;
        if (item.tickCount % 10 != 0 || !item.getItem().is(Items.ENDER_EYE)) return;
        if (!item.onGround() && item.getDeltaMovement().lengthSqr() > 1.0E-4) return;
        BlockPos top = altarNear(l, item.position());
        if (top == null) return;
        List<ItemEntity> pearls = l.getEntitiesOfClass(ItemEntity.class, new AABB(top).inflate(OFFER_R), i -> i.isAlive() && i.getItem().is(Items.ENDER_PEARL));
        if (pearls.isEmpty()) {
            if (item.tickCount % 100 == 0) for (ServerPlayer p : l.players()) if (p.distanceToSqr(item) < 100)
                p.displayClientMessage(Component.translatable("infinity.rift_warden.pearl").withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC), true);
            return;
        }
        for (Rite r : RITES) if (r.level == l && r.altar.closerThan(top, 8)) return;
        if (!l.getEntitiesOfClass(RiftWardenEntity.class, new AABB(top).inflate(64), c -> c.isAlive()).isEmpty()) return;
        ItemEntity eye = take(l, item), pearl = take(l, pearls.get(0));
        PowerForge.restore(l, item.position());   // the hall is whole again for every fight while the stone is unclaimed
        RITES.add(new Rite(l, item.blockPosition().immutable(), eye, pearl, spawnSpot(l, item.blockPosition())));
    }

    /** Splits one off the stack into a floating, untouchable copy for the scene. */
    private static ItemEntity take(ServerLevel l, ItemEntity from) {
        ItemStack one = from.getItem().split(1);
        if (from.getItem().isEmpty()) from.discard();
        ItemEntity h = new ItemEntity(l, from.getX(), from.getY() + 0.3, from.getZ(), one);
        h.setNoGravity(true); h.setNeverPickUp(); h.setUnlimitedLifetime(); h.setInvulnerable(true); h.setGlowingTag(true);
        l.addFreshEntity(h);
        return h;
    }

    /** The open spot nearest to the pedestal where she fits (3 wide, 5 tall: she floats), 5-10 blocks away. */
    private static Vec3 spawnSpot(ServerLevel l, BlockPos altar) {
        Vec3 best = Vec3.atBottomCenterOf(altar.offset(0, 0, 6));
        double bestD = Double.MAX_VALUE;
        for (int r = 5; r <= 10; r++) for (int a = 0; a < 16; a++) {
            double ang = a * Math.PI / 8;
            BlockPos p = BlockPos.containing(altar.getX() + 0.5 + Math.cos(ang) * r, altar.getY(), altar.getZ() + 0.5 + Math.sin(ang) * r);
            if (l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty()) continue;
            boolean fits = true;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 4, 1)))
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
        Vec3 c = base.add(0, Math.min(1, t / 20.0) * 2.0, 0);
        var blue = new DustParticleOptions(new Vector3f(0.35F, 0.6F, 1F), 1.4F);
        Vec3 rift = r.spawn.add(0, 2.4, 0);
        Vec3 face = new Vec3(r.altar.getX() + 0.5 - r.spawn.x, 0, r.altar.getZ() + 0.5 - r.spawn.z).normalize();
        // ACT 1 (0-50): the eye and the pearl rise and circle each other, faster, closer, until they fall into one point
        if (t <= MERGE) {
            double spin = t * t * 0.012, rad = 0.9 * (1 - t / (double) MERGE) + 0.05;
            Vec3 a = c.add(Math.cos(spin) * rad, Math.sin(t * 0.3) * 0.1, Math.sin(spin) * rad);
            Vec3 b = c.add(-Math.cos(spin) * rad, -Math.sin(t * 0.3) * 0.1, -Math.sin(spin) * rad);
            if (r.eye.isAlive()) { r.eye.setPos(a.x, a.y, a.z); r.eye.setDeltaMovement(Vec3.ZERO); }
            if (r.pearl.isAlive()) { r.pearl.setPos(b.x, b.y, b.z); r.pearl.setDeltaMovement(Vec3.ZERO); }
            if (t % 2 == 0) l.sendParticles(blue, c.x, c.y, c.z, 3, 0.3, 0.3, 0.3, 0);
            if (t % 6 == 0) Fx.sound(l, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.6F + t * 0.02F);
        }
        if (t == 1) { Fx.sound(l, base, SoundEvents.END_PORTAL_FRAME_FILL, 2F, 0.8F); FxNet.runes(l, FxNet.newId(), base.add(0, -0.5, 0), 2.5F, SPACE, MERGE + 20, 3F); }
        if (t == MERGE) {
            r.eye.discard(); r.pearl.discard();
            FxNet.flare(l, c, 2.4F, WHITE, 12);
            FxNet.shockwave(l, base.add(0, -0.5, 0), 6, SPACE, 16);
            Fx.sound(l, c, SoundEvents.ENDER_EYE_DEATH, 2F, 0.6F);
            Fx.sound(l, c, SoundEvents.ENDERMAN_TELEPORT, 2F, 0.5F);
        }
        // ACT 2 (60-120): the rift tears open where she will come through; things from other shores look in and go
        if (t == RIFT) {
            FxNet.beam(l, c, rift, CYAN, 0.12F, 20);
            FxNet.portal(l, FxNet.newId(), rift, face, 3.4F, SPACE, TICKS - RIFT + 30);
            FxNet.runes(l, FxNet.newId(), r.spawn.add(0, 0.06, 0), 6, SPACE, TICKS - RIFT + 30, 1F);
            Fx.sound(l, rift, SoundEvents.END_PORTAL_SPAWN, 2.5F, 0.9F);
        }
        if (t > RIFT && t < SPAWN_AT) {
            if (t % 3 == 0) l.sendParticles(ParticleTypes.REVERSE_PORTAL, rift.x, rift.y, rift.z, 8, 1.2, 1.6, 1.2, 0.05);
            if (t % 14 == 0) {                                                    // a glimpse: something walks past on the far side
                double side = (t / 14 % 2 == 0 ? 1 : -1) * 1.2;
                Vec3 s = rift.add(-face.z * side, -0.6, face.x * side);
                l.sendParticles(ParticleTypes.PORTAL, s.x, s.y, s.z, 30, 0.2, 0.8, 0.2, 0.3);
                Fx.sound(l, s, t / 14 % 3 == 0 ? SoundEvents.ENDERMAN_STARE : SoundEvents.PHANTOM_AMBIENT, 1.2F, 0.7F);
            }
        }
        // ACT 3 (120-150): she steps out of the rift, slowly, onto nothing
        if (t == SPAWN_AT) {
            RiftWardenEntity boss = ModEntities.RIFT_WARDEN.get().create(l);
            if (boss != null) {
                Vec3 at = rift.subtract(face.scale(1.5));
                boss.moveTo(at.x, r.spawn.y + 1.2, at.z, (float) Math.toDegrees(Math.atan2(face.z, face.x)) - 90, 0);
                boss.finalizeSpawn(l, l.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.EVENT, null);
                boss.setCarriesStone(!StoneBossLedger.get(l.getServer()).isClaimed(STONE));
                boss.setArriving(true);
                l.addFreshEntity(boss);
                r.boss = boss;
                FxNet.flare(l, rift, 3F, WHITE, 10);
                Fx.sound(l, rift, SoundEvents.ENDERMAN_TELEPORT, 2.5F, 0.6F);
            }
        }
        if (r.boss != null && t > SPAWN_AT && t <= TICKS) {
            double k = (t - SPAWN_AT) / (double) (TICKS - SPAWN_AT);
            Vec3 at = rift.subtract(face.scale(1.5)).add(face.scale(1.5 + 2.5 * k));
            r.boss.setPos(at.x, r.spawn.y + 1.2, at.z);
            r.boss.setDeltaMovement(Vec3.ZERO);
            l.sendParticles(blue, at.x, r.spawn.y + 2.4, at.z, 6, 0.6, 1.2, 0.6, 0);
        }
        if (t >= TICKS) {
            if (r.boss != null) r.boss.setArriving(false);
            FxNet.shockwave(l, r.spawn.add(0, 0.1, 0), 12, SPACE, 24);
            Fx.sound(l, r.spawn, SoundEvents.AMETHYST_BLOCK_RESONATE, 3F, 0.8F);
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
            var seat = StoneSeats.altarNear(l, StoneSeats.SPACE, p.position(), 8);
            if (seat == null) continue;
            if (!RITES.isEmpty() || !l.getEntitiesOfClass(RiftWardenEntity.class, p.getBoundingBox().inflate(64), c -> c.isAlive()).isEmpty()) continue;
            HINTED.put(p.getUUID(), l.getGameTime());
            p.sendSystemMessage(Component.translatable("infinity.rift_warden.hint").withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
            Fx.sound(l, seat.pos(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 0.6F);
        }
    }
}
