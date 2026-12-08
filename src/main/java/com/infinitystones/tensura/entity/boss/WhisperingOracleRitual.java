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
 * Summoning rite of the Mind Stone guardian. At the scepter's seat in the End, a Book and an Amethyst Shard laid down
 * together rise; the book opens and its pages pour into the shard as light. Whispers start from every side, the edges
 * of the world bend, and her shape flickers at three places in the hall, each gone when you look. Then she is simply
 * there, as if she had always been. One Oracle at a time; works again after every kill (the stone itself only falls
 * once per world).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class WhisperingOracleRitual {
    private WhisperingOracleRitual() {}

    public static final String STONE = "mind";
    private static final int POUR = 50, FLICKER = 60, SPAWN_AT = 120, TICKS = 140, MIND = 0xFFD040, BRIGHT = 0xFFF0A0;

    private static final class Rite {
        final ServerLevel level; final BlockPos altar; final ItemEntity book, shard; final Vec3 spawn;
        int age; WhisperingOracleEntity boss;
        Rite(ServerLevel l, BlockPos a, ItemEntity b, ItemEntity s, Vec3 sp) { level = l; altar = a; book = b; shard = s; spawn = sp; }
    }
    private static final List<Rite> RITES = new ArrayList<>();
    private static final Map<UUID, Long> HINTED = new HashMap<>();

    @javax.annotation.Nullable
    private static BlockPos altarNear(ServerLevel l, Vec3 p) {
        var seat = StoneSeats.altarNear(l, StoneSeats.MIND, p, 6);
        return seat == null ? null : BlockPos.containing(seat.pos());
    }

    /** How far around the altar both halves of the offering may lie. */
    private static final double OFFER_R = 6.0;

    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel l)) return;
        if (item.tickCount % 10 != 0 || !item.getItem().is(Items.BOOK)) return;
        if (!item.onGround() && item.getDeltaMovement().lengthSqr() > 1.0E-4) return;
        BlockPos top = altarNear(l, item.position());
        if (top == null) return;
        List<ItemEntity> shards = l.getEntitiesOfClass(ItemEntity.class, new AABB(top).inflate(OFFER_R), i -> i.isAlive() && i.getItem().is(Items.AMETHYST_SHARD));
        if (shards.isEmpty()) {
            if (item.tickCount % 100 == 0) for (ServerPlayer p : l.players()) if (p.distanceToSqr(item) < 100)
                p.displayClientMessage(Component.translatable("infinity.whispering_oracle.shard").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC), true);
            return;
        }
        for (Rite r : RITES) if (r.level == l && r.altar.closerThan(top, 8)) return;
        if (!l.getEntitiesOfClass(WhisperingOracleEntity.class, new AABB(top).inflate(64), c -> c.isAlive() && !c.isCopy()).isEmpty()) return;
        ItemEntity book = take(l, item), shard = take(l, shards.get(0));
        PowerForge.restore(l, item.position());   // the hall is whole again for every fight while the stone is unclaimed
        RITES.add(new Rite(l, item.blockPosition().immutable(), book, shard, spawnSpot(l, item.blockPosition())));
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

    /** The open floor nearest to the pedestal where she fits (3 wide, 5 tall), 6-10 blocks away. */
    private static Vec3 spawnSpot(ServerLevel l, BlockPos altar) {
        Vec3 best = Vec3.atBottomCenterOf(altar.offset(0, 0, 7));
        double bestD = Double.MAX_VALUE;
        for (int r = 6; r <= 10; r++) for (int a = 0; a < 16; a++) {
            double ang = a * Math.PI / 8;
            for (int dy = 0; dy >= -3; dy--) {                                    // the seat stands above the hall floor
                BlockPos p = BlockPos.containing(altar.getX() + 0.5 + Math.cos(ang) * r, altar.getY() + dy, altar.getZ() + 0.5 + Math.sin(ang) * r);
                if (l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty()) continue;
                boolean fits = true;
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 4, 1)))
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
        Vec3 c = base.add(0, Math.min(1, t / 20.0) * 1.8, 0);
        var gold = new DustParticleOptions(new Vector3f(1F, 0.82F, 0.25F), 1.3F);
        // ACT 1 (0-50): the book and the shard rise; the book's pages pour into the shard as light
        if (t <= POUR) {
            Vec3 bk = c.add(0.6, 0, 0), sh = c.add(-0.6, Math.sin(t * 0.2) * 0.1, 0);
            if (r.book.isAlive()) { r.book.setPos(bk.x, bk.y, bk.z); r.book.setDeltaMovement(Vec3.ZERO); }
            if (r.shard.isAlive()) { r.shard.setPos(sh.x, sh.y, sh.z); r.shard.setDeltaMovement(Vec3.ZERO); }
            if (t > 10 && t % 2 == 0) {
                double k = (t % 10) / 10.0;
                Vec3 p = bk.lerp(sh, k).add(0, Math.sin(k * Math.PI) * 0.5, 0);
                l.sendParticles(ParticleTypes.ENCHANT, p.x, p.y + 0.3, p.z, 4, 0.05, 0.05, 0.05, 0);
                l.sendParticles(gold, p.x, p.y + 0.3, p.z, 1, 0, 0, 0, 0);
            }
            if (t % 8 == 0) Fx.sound(l, c, SoundEvents.BOOK_PAGE_TURN, 1.6F, 0.6F + t * 0.02F);
        }
        if (t == 1) { Fx.sound(l, base, SoundEvents.AMETHYST_BLOCK_RESONATE, 2F, 0.6F); FxNet.runes(l, FxNet.newId(), base.add(0, -0.5, 0), 2.5F, MIND, POUR + 20, 1.5F); }
        if (t == POUR) {
            r.book.discard(); r.shard.discard();
            FxNet.flare(l, c, 2.2F, BRIGHT, 12);
            FxNet.shockwave(l, base.add(0, -0.5, 0), 6, MIND, 16);
            Fx.sound(l, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 2F, 0.6F);
            Fx.sound(l, c, SoundEvents.ENCHANTMENT_TABLE_USE, 2F, 0.6F);
        }
        // ACT 2 (60-120): whispers from every side, the edges of the world bend, her shape flickers in three places
        if (t == FLICKER) {
            for (ServerPlayer p : near(l, r)) FxNet.screen(p, FxNet.AVATAR_TINT, SPAWN_AT - FLICKER + 10);
            FxNet.runes(l, FxNet.newId(), r.spawn.add(0, 0.06, 0), 4F, MIND, TICKS - FLICKER + 20, 0.8F);
        }
        if (t > FLICKER && t < SPAWN_AT && t % 7 == 0) {
            for (ServerPlayer p : near(l, r)) {
                double a = l.random.nextDouble() * Math.PI * 2;
                Vec3 from = p.position().add(Math.cos(a) * 4, 1.6, Math.sin(a) * 4);
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.Holder.direct(SoundEvents.SOUL_ESCAPE.value()),
                        net.minecraft.sounds.SoundSource.HOSTILE, from.x, from.y, from.z, 1.2F, 0.5F + l.random.nextFloat() * 0.4F, l.random.nextLong()));
            }
        }
        if (t > FLICKER && t < SPAWN_AT && (t - FLICKER) % 18 == 9) {                // a silhouette of light, gone at once
            double a = (t - FLICKER) / 18.0 * 2.1 + 0.4;
            Vec3 s = r.spawn.add(Math.cos(a) * 5, 0, Math.sin(a) * 5);
            for (int y = 0; y < 8; y++) l.sendParticles(gold, s.x, s.y + y * 0.45, s.z, 3, 0.25, 0.1, 0.25, 0);
            l.sendParticles(ParticleTypes.END_ROD, s.x, s.y + 3.2, s.z, 6, 0.2, 0.2, 0.2, 0.02);
            FxNet.flare(l, s.add(0, 3.2, 0), 1.2F, BRIGHT, 6);
            Fx.sound(l, s, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4F, 1.2F);
        }
        // ACT 3 (120-140): she is there, as if she always had been
        if (t == SPAWN_AT) {
            WhisperingOracleEntity boss = ModEntities.WHISPERING_ORACLE.get().create(l);
            if (boss != null) {
                Vec3 face = new Vec3(r.altar.getX() + 0.5 - r.spawn.x, 0, r.altar.getZ() + 0.5 - r.spawn.z).normalize();
                boss.moveTo(r.spawn.x, r.spawn.y + 0.6, r.spawn.z, (float) Math.toDegrees(Math.atan2(face.z, face.x)) - 90, 0);
                boss.finalizeSpawn(l, l.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.EVENT, null);
                boss.setCarriesStone(!StoneBossLedger.get(l.getServer()).isClaimed(STONE));
                boss.setArriving(true);
                l.addFreshEntity(boss);
                r.boss = boss;
                for (ServerPlayer p : near(l, r)) { FxNet.screen(p, FxNet.AVATAR_TINT, 0); FxNet.flash(p, 0xFFF8E0, 0.6F, 10); }
                Fx.sound(l, r.spawn, SoundEvents.BEACON_ACTIVATE, 2F, 1.2F);
            }
        }
        if (r.boss != null && t > SPAWN_AT && t <= TICKS) r.boss.setDeltaMovement(Vec3.ZERO);
        if (t >= TICKS) {
            if (r.boss != null) r.boss.setArriving(false);
            FxNet.shockwave(l, r.spawn.add(0, 0.1, 0), 12, MIND, 24);
            Fx.sound(l, r.spawn, SoundEvents.AMETHYST_BLOCK_RESONATE, 3F, 0.8F);
            return true;
        }
        return false;
    }

    private static List<ServerPlayer> near(ServerLevel l, Rite r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : l.players()) if (p.distanceToSqr(Vec3.atCenterOf(r.altar)) < 40 * 40) out.add(p);
        return out;
    }

    private static void hint(ServerLevel l) {
        if (l.players().isEmpty()) return;
        for (ServerPlayer p : l.players()) {
            if (p.isSpectator()) continue;
            Long last = HINTED.get(p.getUUID());
            if (last != null && l.getGameTime() - last < 1200) continue;
            var seat = StoneSeats.altarNear(l, StoneSeats.MIND, p.position(), 8);
            if (seat == null) continue;
            if (!RITES.isEmpty() || !l.getEntitiesOfClass(WhisperingOracleEntity.class, p.getBoundingBox().inflate(64), c -> c.isAlive() && !c.isCopy()).isEmpty()) continue;
            HINTED.put(p.getUUID(), l.getGameTime());
            p.sendSystemMessage(Component.translatable("infinity.whispering_oracle.hint").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
            Fx.sound(l, seat.pos(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.2F);
        }
    }
}
