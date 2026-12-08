package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.registry.ModEntities;
import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
 * Summoning rite of the Reality Stone guardian. At the Aether's seat in the buried shrine of Svartalheim, a block of
 * Redstone and a Crying Obsidian laid down together melt into one red drop; the drop falls into the floor and the floor
 * forgets what it is made of: rings of it flicker through other materials, wave after wave, out to the walls. A pool
 * of liquid Aether opens and the Weaver rises out of it, head first. One Weaver at a time; works again after every
 * kill (the stone itself only falls once per world).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class CrimsonWeaverRitual {
    private CrimsonWeaverRitual() {}

    public static final String STONE = "reality";
    private static final int MERGE = 40, WAVES = 50, SPAWN_AT = 110, TICKS = 150, RED = 0xE0203A, BRIGHT = 0xFF8A9A;
    /** What the floor flickers through while it forgets itself (particles only: the hall is never changed). */
    private static final BlockState[] REALITIES = {Blocks.CRIMSON_PLANKS.defaultBlockState(), Blocks.RED_SAND.defaultBlockState(),
            Blocks.QUARTZ_BLOCK.defaultBlockState(), Blocks.RED_NETHER_BRICKS.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(),
            Blocks.NETHER_WART_BLOCK.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState()};

    private static final class Rite {
        final ServerLevel level; final BlockPos altar; final ItemEntity red, cry; final Vec3 spawn;
        int age; CrimsonWeaverEntity boss;
        Rite(ServerLevel l, BlockPos a, ItemEntity r, ItemEntity c, Vec3 s) { level = l; altar = a; red = r; cry = c; spawn = s; }
    }
    private static final List<Rite> RITES = new ArrayList<>();
    private static final Map<UUID, Long> HINTED = new HashMap<>();

    @javax.annotation.Nullable
    private static BlockPos altarNear(ServerLevel l, Vec3 p) {
        var seat = StoneSeats.altarNear(l, StoneSeats.REALITY, p, 6);
        return seat == null ? null : BlockPos.containing(seat.pos());
    }

    /** How far around the altar both halves of the offering may lie. */
    private static final double OFFER_R = 6.0;

    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel l)) return;
        if (item.tickCount % 10 != 0 || !item.getItem().is(Items.REDSTONE_BLOCK)) return;
        if (!item.onGround() && item.getDeltaMovement().lengthSqr() > 1.0E-4) return;
        BlockPos top = altarNear(l, item.position());
        if (top == null) return;
        List<ItemEntity> cries = l.getEntitiesOfClass(ItemEntity.class, new AABB(top).inflate(OFFER_R), i -> i.isAlive() && i.getItem().is(Items.CRYING_OBSIDIAN));
        if (cries.isEmpty()) {
            if (item.tickCount % 100 == 0) for (ServerPlayer p : l.players()) if (p.distanceToSqr(item) < 100)
                p.displayClientMessage(Component.translatable("infinity.crimson_weaver.tears").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
            return;
        }
        for (Rite r : RITES) if (r.level == l && r.altar.closerThan(top, 8)) return;
        if (!l.getEntitiesOfClass(CrimsonWeaverEntity.class, new AABB(top).inflate(64), c -> c.isAlive()).isEmpty()) return;
        ItemEntity red = take(l, item), cry = take(l, cries.get(0));
        PowerForge.restore(l, item.position());   // the hall is whole again for every fight while the stone is unclaimed
        RITES.add(new Rite(l, item.blockPosition().immutable(), red, cry, spawnSpot(l, item.blockPosition())));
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

    /** The open floor nearest to the pedestal where he fits (3 wide, 4 tall), 5-10 blocks away. */
    private static Vec3 spawnSpot(ServerLevel l, BlockPos altar) {
        Vec3 best = Vec3.atBottomCenterOf(altar.offset(0, 0, 6));
        double bestD = Double.MAX_VALUE;
        for (int r = 5; r <= 10; r++) for (int a = 0; a < 16; a++) {
            double ang = a * Math.PI / 8;
            for (int dy = 0; dy >= -3; dy--) {                                    // the seat stands above the hall floor
                BlockPos p = BlockPos.containing(altar.getX() + 0.5 + Math.cos(ang) * r, altar.getY() + dy, altar.getZ() + 0.5 + Math.sin(ang) * r);
                if (l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty()) continue;
                boolean fits = true;
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 3, 1)))
                    if (!l.getBlockState(q).getCollisionShape(l, q).isEmpty()) { fits = false; break; }
                if (fits && r < bestD) { bestD = r; best = Vec3.atBottomCenterOf(p); }
                break;
            }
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
        Vec3 c = base.add(0, Math.min(1, t / 20.0) * 1.6, 0);
        var red = new DustParticleOptions(new Vector3f(0.88F, 0.12F, 0.22F), 1.5F);
        // ACT 1 (0-40): the two rise, soften and run into each other like wax, into one red drop
        if (t <= MERGE) {
            double rad = 0.7 * (1 - t / (double) MERGE) + 0.02;
            Vec3 a = c.add(rad, Math.sin(t * 0.2) * 0.08, 0), b = c.add(-rad, -Math.sin(t * 0.2) * 0.08, 0);
            if (r.red.isAlive()) { r.red.setPos(a.x, a.y, a.z); r.red.setDeltaMovement(Vec3.ZERO); }
            if (r.cry.isAlive()) { r.cry.setPos(b.x, b.y, b.z); r.cry.setDeltaMovement(Vec3.ZERO); }
            if (t % 2 == 0) l.sendParticles(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, c.x, c.y - 0.2, c.z, 2, 0.3, 0.1, 0.3, 0);
            if (t % 3 == 0) l.sendParticles(red, c.x, c.y, c.z, 3, 0.25, 0.25, 0.25, 0);
            if (t % 8 == 0) Fx.sound(l, c, SoundEvents.HONEY_BLOCK_SLIDE, 1.4F, 0.5F + t * 0.02F);
        }
        if (t == 1) { Fx.sound(l, base, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2F, 0.6F); FxNet.runes(l, FxNet.newId(), base.add(0, -0.5, 0), 2.5F, RED, MERGE + 20, 2F); }
        if (t == MERGE) {
            r.red.discard(); r.cry.discard();
            FxNet.flare(l, c, 2.2F, BRIGHT, 12);
            FxNet.beam(l, c, r.spawn.add(0, 0.2, 0), RED, 0.15F, 14);           // the drop falls to where he will rise
            Fx.sound(l, c, SoundEvents.POINTED_DRIPSTONE_DRIP_LAVA, 2.5F, 0.5F);
            Fx.sound(l, c, SoundEvents.BUCKET_EMPTY_LAVA, 2F, 0.6F);
        }
        // ACT 2 (50-110): the floor forgets what it is: rings flicker through other materials, out to the walls
        if (t >= WAVES && t < SPAWN_AT && (t - WAVES) % 4 == 0) {
            double ring = 1 + (t - WAVES) / 4 % 5 * 3.2;
            BlockState mat = REALITIES[(t / 4) % REALITIES.length];
            for (int k = 0; k < 28; k++) {
                double a = k * Math.PI * 2 / 28;
                Vec3 p = r.spawn.add(Math.cos(a) * ring, 0.15, Math.sin(a) * ring);
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, mat), p.x, p.y, p.z, 3, 0.25, 0.05, 0.25, 0.05);
            }
            if ((t - WAVES) % 20 == 0) {
                FxNet.shockwave(l, r.spawn.add(0, 0.1, 0), 16, RED, 18);
                Fx.sound(l, r.spawn, SoundEvents.WITCH_CELEBRATE, 1.4F, 0.5F + (t - WAVES) * 0.006F);
            }
        }
        if (t == WAVES) {
            FxNet.runes(l, FxNet.newId(), r.spawn.add(0, 0.06, 0), 3.5F, RED, TICKS - WAVES + 30, 2F);
            Fx.sound(l, r.spawn, SoundEvents.BREWING_STAND_BREW, 2.5F, 0.5F);
        }
        if (t > WAVES && t < TICKS && t % 3 == 0) {                           // the pool boils; drops fall upward out of it
            l.sendParticles(red, r.spawn.x, r.spawn.y + 0.15, r.spawn.z, 8, 1.1, 0.05, 1.1, 0);
            l.sendParticles(ParticleTypes.FALLING_LAVA, r.spawn.x, r.spawn.y + 0.2 + (t % 9) * 0.3, r.spawn.z, 2, 0.8, 0.4, 0.8, 0);
        }
        // ACT 3 (110-150): he rises out of the pool, head first, slowly
        Vec3 face = new Vec3(r.altar.getX() + 0.5 - r.spawn.x, 0, r.altar.getZ() + 0.5 - r.spawn.z).normalize();
        if (t == SPAWN_AT) {
            CrimsonWeaverEntity boss = ModEntities.CRIMSON_WEAVER.get().create(l);
            if (boss != null) {
                boss.moveTo(r.spawn.x, r.spawn.y - 3, r.spawn.z, (float) Math.toDegrees(Math.atan2(face.z, face.x)) - 90, 0);
                boss.finalizeSpawn(l, l.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.EVENT, null);
                boss.setCarriesStone(!StoneBossLedger.get(l.getServer()).isClaimed(STONE));
                boss.setArriving(true);
                l.addFreshEntity(boss);
                r.boss = boss;
                Fx.sound(l, r.spawn, SoundEvents.LAVA_POP, 2.5F, 0.5F);
            }
        }
        if (r.boss != null && t > SPAWN_AT && t <= TICKS) {
            double k = (t - SPAWN_AT) / (double) (TICKS - SPAWN_AT);
            r.boss.setPos(r.spawn.x, r.spawn.y - 3 + 3.15 * (k * k * (3 - 2 * k)), r.spawn.z);
            r.boss.setDeltaMovement(Vec3.ZERO);
        }
        if (t >= TICKS) {
            if (r.boss != null) r.boss.setArriving(false);
            FxNet.shockwave(l, r.spawn.add(0, 0.1, 0), 12, RED, 24);
            FxNet.flare(l, r.spawn.add(0, 2, 0), 3F, BRIGHT, 10);
            Fx.sound(l, r.spawn, SoundEvents.WITCH_CELEBRATE, 2F, 0.7F);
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
            var seat = StoneSeats.altarNear(l, StoneSeats.REALITY, p.position(), 8);
            if (seat == null) continue;
            if (!RITES.isEmpty() || !l.getEntitiesOfClass(CrimsonWeaverEntity.class, p.getBoundingBox().inflate(64), c -> c.isAlive()).isEmpty()) continue;
            HINTED.put(p.getUUID(), l.getGameTime());
            p.sendSystemMessage(Component.translatable("infinity.crimson_weaver.hint").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
            Fx.sound(l, seat.pos(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 0.5F);
        }
    }
}
