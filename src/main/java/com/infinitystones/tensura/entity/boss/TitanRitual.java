package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.registry.ModEntities;
import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Summoning rite of the Power Stone guardian. At the Power Stone's seat in the Morag temple (where only its hologram
 * hangs now) a Block of Iron and Blaze Powder are thrown together: both rise, violet lightning strikes
 * them, the floor cracks open in a cross, chains whip out of the fissures and drag the Titan up from below.
 * One Titan at a time per temple; works again after every kill (the stone itself only falls once per world).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class TitanRitual {
    private TitanRitual() {}

    public static final String STONE = "power";
    private static final int TICKS = 140, POWER = 0xA040FF, MAGMA = 0xC060FF, WHITE = 0xF4E0FF;
    private static final Item[] OFFERING = {Items.IRON_BLOCK, Items.BLAZE_POWDER};

    private record Rite(ServerLevel level, BlockPos altar, int[] age, List<ItemEntity> held, Vec3 spawn) {}
    private static final List<Rite> RITES = new ArrayList<>();
    private static final Map<UUID, Long> HINTED = new HashMap<>();

    /** The rite is held at the Power Stone's seat (its hologram): the offering must land within 4 blocks of it. */
    @javax.annotation.Nullable
    private static BlockPos altarNear(ServerLevel l, Vec3 p) {
        var seat = StoneSeats.altarNear(l, StoneSeats.POWER, p, 6);
        return seat == null ? null : BlockPos.containing(seat.pos());
    }

    /** How far around the altar both halves of the offering may lie. */
    private static final double OFFER_R = 6.0;

    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel l)) return;
        if (item.tickCount % 10 != 0 || !item.getItem().is(OFFERING[0])) return;
        if (!item.onGround() && item.getDeltaMovement().lengthSqr() > 1.0E-4) return;   // resting on a case top may not flag onGround
        BlockPos top = altarNear(l, item.position());
        if (top == null) return;
        // the second half may lie anywhere around the same altar (items bounce off pedestals)
        ItemEntity fire = null;
        for (ItemEntity o : l.getEntitiesOfClass(ItemEntity.class, new AABB(top).inflate(OFFER_R)))
            if (o != item && o.getItem().is(OFFERING[1])) { fire = o; break; }
        if (fire == null) return;
        for (Rite r : RITES) if (r.level == l && r.altar.closerThan(top, 8)) return;
        if (!l.getEntitiesOfClass(TitanEntity.class, new AABB(top).inflate(64), t -> t.isAlive()).isEmpty()) return;
        List<ItemEntity> held = new ArrayList<>();
        for (ItemEntity src : new ItemEntity[]{item, fire}) {
            ItemStack one = src.getItem().split(1);
            if (src.getItem().isEmpty()) src.discard();
            ItemEntity h = new ItemEntity(l, src.getX(), src.getY() + 0.3, src.getZ(), one);
            h.setNoGravity(true); h.setNeverPickUp(); h.setUnlimitedLifetime(); h.setInvulnerable(true); h.setGlowingTag(true);
            l.addFreshEntity(h);
            held.add(h);
        }
        PowerForge.restore(l, item.position());   // the forge is whole again for every fight while the stone is unclaimed
        RITES.add(new Rite(l, item.blockPosition().immutable(), new int[]{0}, held, spawnSpot(l, item.blockPosition())));
    }

    /** The open floor spot nearest to the pedestal where a Titan fits (3 wide, 5 tall), 4-9 blocks away. */
    private static Vec3 spawnSpot(ServerLevel l, BlockPos altar) {
        int floorY = altar.getY();
        Vec3 best = Vec3.atBottomCenterOf(altar.offset(0, 0, 5));
        double bestD = Double.MAX_VALUE;
        for (int r = 4; r <= 9; r++) for (int a = 0; a < 16; a++) {
            double ang = a * Math.PI / 8;
            BlockPos p = BlockPos.containing(altar.getX() + 0.5 + Math.cos(ang) * r, floorY, altar.getZ() + 0.5 + Math.sin(ang) * r);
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

    /** Returns true when the rite is over. */
    private static boolean tick(ServerLevel l, Rite r) {
        int t = ++r.age[0];
        Vec3 base = Vec3.atCenterOf(r.altar).add(0, 0.6, 0);
        float k = t / (float) TICKS;
        // ACT 1 (0-40): iron and fire rise and start to orbit each other, faster and faster
        double lift = Math.min(1, t / 35.0) * 2.6;
        for (int i = 0; i < r.held.size(); i++) {
            ItemEntity h = r.held.get(i);
            if (!h.isAlive()) continue;
            double ang = t * (0.08 + k * 0.4) + i * Math.PI;
            double rad = 0.9 * (1 - Math.max(0, (t - 90) / 40.0));
            h.setPos(base.x + Math.cos(ang) * rad, base.y + lift, base.z + Math.sin(ang) * rad);
            h.setDeltaMovement(Vec3.ZERO);
        }
        Vec3 c = base.add(0, lift + 0.2, 0);
        var violet = new DustParticleOptions(new Vector3f(0.63F, 0.25F, 1F), 1.6F);
        if (t % 2 == 0) l.sendParticles(violet, c.x, c.y, c.z, 6, 0.4, 0.4, 0.4, 0);
        if (t == 1) { Fx.sound(l, base, SoundEvents.RESPAWN_ANCHOR_CHARGE, 3F, 0.5F); Fx.sound(l, base, SoundEvents.ANVIL_USE, 2F, 0.4F); }
        // ACT 2 (40-100): violet lightning, the floor cracks in a cross, chains lash out of the fissures
        if (t >= 40 && t <= 100 && t % 15 == 10) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(l);
            if (bolt != null) { bolt.moveTo(c.x, c.y - 1, c.z); bolt.setVisualOnly(true); l.addFreshEntity(bolt); }
            FxNet.flare(l, c, 2.5F, POWER, 10);
        }
        if (t == 50 || t == 62 || t == 74 || t == 86) {
            int arm = (t - 50) / 12;
            double ang = arm * Math.PI / 2;
            Vec3 floor = r.spawn.add(0, 0.06, 0);
            Vec3 end = floor.add(Math.cos(ang) * 10, 0, Math.sin(ang) * 10);
            FxNet.beam(l, floor, end, MAGMA, 0.3F, TICKS - t + 40);
            FxNet.beam(l, floor.add(0, 0.02, 0), end, POWER, 0.12F, TICKS - t + 40);
            Fx.sound(l, end, SoundEvents.DEEPSLATE_BREAK, 2.5F, 0.5F);
            Fx.sound(l, end, SoundEvents.CHAIN_BREAK, 2F, 0.6F);
            FxNet.shake(l, floor, 32, 0.4F + arm * 0.15F, 12);
            Fx.at(l, ParticleTypes.WITCH, end, 10, 0.6, 0.2);
        }
        if (t > 60 && t < TICKS && t % 4 == 0) {                         // chains whipping up out of the cracks
            double ang = l.random.nextInt(4) * Math.PI / 2;
            double d = 2 + l.random.nextDouble() * 7;
            Vec3 from = r.spawn.add(Math.cos(ang) * d, 0, Math.sin(ang) * d);
            FxNet.beam(l, from, from.add(l.random.nextGaussian() * 0.8, 2.5 + l.random.nextDouble() * 2, l.random.nextGaussian() * 0.8), 0x8A8080, 0.08F, 6);
            Fx.sound(l, from, SoundEvents.CHAIN_PLACE, 1.4F, 0.4F + l.random.nextFloat() * 0.3F);
        }
        int beat = t < 70 ? 20 : t < 110 ? 10 : 5;
        if (t > 20 && t % beat == 0) Fx.sound(l, base, SoundEvents.WARDEN_HEARTBEAT, 4F, 0.35F + k * 0.3F);
        // ACT 3 (100-140): the offering collapses into a violet star, everything goes quiet, then the Titan
        if (t > 100 && t < TICKS) {
            for (int i = 0; i < 12; i++) {
                double a = l.random.nextDouble() * Math.PI * 2, rr = 4 + l.random.nextDouble() * 5;
                Vec3 p = c.add(Math.cos(a) * rr, (l.random.nextDouble() - 0.5) * 4, Math.sin(a) * rr);
                Vec3 v = c.subtract(p).scale(0.12);
                l.sendParticles(violet, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
            }
        }
        if (t == 110) Fx.sound(l, base, SoundEvents.BEACON_DEACTIVATE, 3F, 0.4F);
        if (t >= TICKS) {
            for (ItemEntity h : r.held) h.discard();
            FxNet.flare(l, c, 6F, WHITE, 16);
            FxNet.shockwave(l, c, 14, POWER, 26);
            Fx.sound(l, base, SoundEvents.GENERIC_EXPLODE.value(), 2.5F, 0.5F);
            TitanEntity titan = ModEntities.TITAN.get().create(l);
            if (titan != null) {
                titan.moveTo(r.spawn.x, r.spawn.y, r.spawn.z, (float) Math.toDegrees(Math.atan2(r.altar.getZ() + 0.5 - r.spawn.z, r.altar.getX() + 0.5 - r.spawn.x)) + 90, 0);
                titan.finalizeSpawn(l, l.getCurrentDifficultyAt(titan.blockPosition()), MobSpawnType.EVENT, null);
                titan.setCarriesStone(!StoneBossLedger.get(l.getServer()).isClaimed(STONE));
                l.addFreshEntity(titan);
            }
            return true;
        }
        return false;
    }

    /** The emptied pedestal tells what it wants, once a minute, to players standing close to it. */
    private static void hint(ServerLevel l) {
        if (l.players().isEmpty()) return;
        for (ServerPlayer p : l.players()) {
            if (p.isSpectator()) continue;
            Long last = HINTED.get(p.getUUID());
            if (last != null && l.getGameTime() - last < 1200) continue;
            BlockPos altar = altarNear(l, p.position().add(0, 1, 0));
            if (altar == null) { var s8 = StoneSeats.altarNear(l, StoneSeats.POWER, p.position(), 8); if (s8 == null) continue; altar = BlockPos.containing(s8.pos()); }
            if (!RITES.isEmpty() || !l.getEntitiesOfClass(TitanEntity.class, p.getBoundingBox().inflate(64), t -> t.isAlive()).isEmpty()) continue;
            HINTED.put(p.getUUID(), l.getGameTime());
            p.sendSystemMessage(Component.translatable("infinity.titan.hint").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            Fx.sound(l, Vec3.atCenterOf(altar), SoundEvents.ANVIL_LAND, 0.6F, 0.4F);
        }
    }
}
