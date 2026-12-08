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
    private static final int RITUAL_TICKS = 120;

    private record Rite(ServerLevel level, BlockPos altar, int[] age, ItemEntity offering, Vec3[] pillars) {}

    /** Glass on the six pedestals, in GEMS order (power, mind, space, reality, soul, time). */
    private static final net.minecraft.world.level.block.Block[] PEDESTAL_GLASS = {Blocks.PURPLE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS,
            Blocks.BLUE_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.LIME_STAINED_GLASS};

    /** Where each gem pillar rises: on its pedestal's glass if the temple still has it, else on a hexagon around the altar. */
    private static Vec3[] pillars(ServerLevel l, BlockPos altar) {
        Vec3[] out = new Vec3[6];
        double[] best = new double[6];
        for (BlockPos p : BlockPos.betweenClosed(altar.offset(-12, -5, -12), altar.offset(12, 11, 12))) {
            var st = l.getBlockState(p);
            for (int g = 0; g < 6; g++) {
                if (!st.is(PEDESTAL_GLASS[g])) continue;
                double d = p.distSqr(altar);
                if (out[g] == null || d < best[g]) { out[g] = Vec3.atBottomCenterOf(p).add(0, 1, 0); best[g] = d; }
            }
        }
        Vec3 base = Vec3.atCenterOf(altar);
        for (int g = 0; g < 6; g++)
            if (out[g] == null) out[g] = base.add(Math.cos(g * Math.PI / 3) * 9, 0.1, Math.sin(g * Math.PI / 3) * 9);
        return out;
    }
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
        if (!canBegin(l, top)) return;
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) item.discard();
        begin(l, top);
    }

    /** The usual way: right-click any block of the altar with a block of netherite in hand. */
    @SubscribeEvent
    public static void onAltarClick(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !e.getItemStack().is(Items.NETHERITE_BLOCK)) return;
        BlockPos top = null;
        for (int up = 0; up <= 2 && top == null; up++) if (isAltar(l, e.getPos().above(up))) top = e.getPos().above(up);
        if (top == null || !canBegin(l, top)) return;
        if (!e.getEntity().getAbilities().instabuild) e.getItemStack().shrink(1);
        e.getEntity().swing(e.getHand(), true);
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        begin(l, top);
    }

    /** A Sanctum altar with no rite running and no Warden awake nearby (a body on its throne is fine: the rite raises it). */
    private static boolean canBegin(ServerLevel l, BlockPos top) {
        if (!isAltar(l, top)) return false;
        Structure sanctum = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SANCTUM);
        if (sanctum == null || !l.structureManager().getStructureWithPieceAt(top, sanctum).isValid()) return false;
        for (Rite r : RITES) if (r.level == l && r.altar.closerThan(top, 2)) return false;
        return l.getEntitiesOfClass(HollowWardenEntity.class, new AABB(top).inflate(64), w -> w.isAlive() && w.corpseState() != 1 && w.corpseState() != 2).isEmpty();
    }

    private static void begin(ServerLevel l, BlockPos top) {
        // the offering: one block lifted onto the altar, held in the air for the whole rite, then consumed
        ItemEntity off = new ItemEntity(l, top.getX() + 0.5, top.getY() + 1.2, top.getZ() + 0.5, new net.minecraft.world.item.ItemStack(Items.NETHERITE_BLOCK));
        off.setNoGravity(true);
        off.setNeverPickUp();
        off.setUnlimitedLifetime();
        off.setInvulnerable(true);
        off.setGlowingTag(true);
        off.setDeltaMovement(Vec3.ZERO);
        l.addFreshEntity(off);
        RITES.add(new Rite(l, top.immutable(), new int[]{0}, off, pillars(l, top)));
    }

    private static final int[] GEMS = {0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};

    /** Last hint per player (game time): the empty sanctum whispers what it wants, at most once a minute. */
    private static final java.util.Map<java.util.UUID, Long> HINTED = new java.util.HashMap<>();

    @SubscribeEvent
    public static void onHintTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.getGameTime() % 40 != 0 || l.players().isEmpty()) return;
        Structure sanctum = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SANCTUM);
        if (sanctum == null) return;
        for (var p : l.players()) {
            if (p.isSpectator()) continue;
            Long last = HINTED.get(p.getUUID());
            if (last != null && l.getGameTime() - last < 1200) continue;
            if (!l.structureManager().getStructureWithPieceAt(p.blockPosition(), sanctum).isValid()) continue;
            if (!RITES.isEmpty() || !l.getEntitiesOfClass(HollowWardenEntity.class, p.getBoundingBox().inflate(64), w -> w.isAlive() && w.corpseState() != 1 && w.corpseState() != 2).isEmpty()) continue;
            HINTED.put(p.getUUID(), l.getGameTime());
            // a subtitle, not the action bar: some packs clear the action bar every tick
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(15, 70, 25));
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(net.minecraft.network.chat.Component.translatable("infinity.hollow_sanctum.hint").withStyle(net.minecraft.ChatFormatting.DARK_PURPLE, net.minecraft.ChatFormatting.ITALIC)));
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(net.minecraft.network.chat.Component.empty()));
                sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("infinity.hollow_sanctum.hint.detail").withStyle(net.minecraft.ChatFormatting.DARK_PURPLE, net.minecraft.ChatFormatting.ITALIC));
            }
            l.playSound(null, p.blockPosition(), BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.SOUL_ESCAPE), SoundSource.AMBIENT, 1F, 0.5F);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || RITES.isEmpty()) return;
        RITES.removeIf(r -> {
            if (r.level != l) return false;
            int t = ++r.age[0];
            Vec3 base = Vec3.atCenterOf(r.altar).add(0, 0.6, 0);
            float k = t / (float) RITUAL_TICKS;
            // the offering rises to 4 blocks over the altar and hangs there, shaking harder and harder
            double lift = Math.min(1.0, t / 30.0);
            double shake = t > 60 ? (t - 60) / 60.0 * 0.12 : 0;
            Vec3 c = base.add((l.random.nextDouble() - 0.5) * shake, 0.6 + lift * 3.4, (l.random.nextDouble() - 0.5) * shake);
            if (r.offering != null && r.offering.isAlive()) {
                r.offering.setPos(c.x, c.y - 0.25, c.z);
                r.offering.setDeltaMovement(Vec3.ZERO);
            }
            // ACT 1 (0-40): six pillars of gem light ignite one by one around the altar and lance into the offering
            for (int g = 0; g < 6; g++) {
                int lit = 6 + g * 6;
                if (t < lit) continue;
                Vec3 pil = r.pillars[g];
                if (t == lit) {
                    l.playSound(null, BlockPos.containing(pil), BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BEACON_ACTIVATE), SoundSource.HOSTILE, 2.5F, 0.6F + g * 0.08F);
                    l.playSound(null, BlockPos.containing(pil), BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.AMETHYST_BLOCK_RESONATE), SoundSource.HOSTILE, 3F, 0.5F + g * 0.1F);
                    l.sendParticles(ParticleTypes.FLASH, pil.x, pil.y + 1, pil.z, 1, 0, 0, 0, 0);
                }
                var dust = new DustParticleOptions(rgb(GEMS[g]), 2.2F);
                for (int y = 0; y < 14; y += 2)                                      // the pillar
                    l.sendParticles(dust, pil.x, pil.y + y + l.random.nextDouble() * 2, pil.z, 1, 0.15, 0.3, 0.15, 0);
                l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pil.x, pil.y + 0.5, pil.z, 2, 0.3, 0.1, 0.3, 0.01);
                if (t % 2 == 0) {                                                     // the lance into the offering
                    Vec3 top = pil.add(0, 12, 0);
                    for (int i = 0; i < 12; i++) {
                        Vec3 p = top.lerp(c, i / 12.0);
                        l.sendParticles(new DustParticleOptions(rgb(GEMS[g]), 1.3F), p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0);
                    }
                }
            }
            // ACT 2 (40-90): a vortex of soul fire and ash, the offering cracking, the heart of the temple beating faster
            if (t > 40) {
                double sp = 0.25 + k * 0.6;
                for (int i = 0; i < 6; i++) {
                    double a = t * sp + i * Math.PI / 3;
                    double rr = 7 * (1 - k) + 1;
                    double y = (t * 0.15 + i) % 6;
                    l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, base.x + Math.cos(a) * rr, base.y + y, base.z + Math.sin(a) * rr, 1, 0, 0, 0, 0);
                    l.sendParticles(ParticleTypes.ASH, base.x + Math.cos(a) * rr * 1.4, base.y + y + 1, base.z + Math.sin(a) * rr * 1.4, 3, 0.2, 0.2, 0.2, 0);
                }
                if (t % 3 == 0) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.35, 0.35, 0.35, 0.3);
                if (t % 6 == 0) l.sendParticles(ParticleTypes.LARGE_SMOKE, base.x, base.y, base.z, 20, 4, 0.3, 4, 0.02);
            }
            int beatEvery = t < 60 ? 20 : (t < 90 ? 12 : 6);
            if (t > 20 && t % beatEvery == 0) l.playSound(null, r.altar, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_HEARTBEAT), SoundSource.HOSTILE, 5F, 0.4F + k * 0.3F);
            if (t == 1) {
                l.playSound(null, r.altar, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.RESPAWN_ANCHOR_CHARGE), SoundSource.HOSTILE, 3F, 0.5F);
                l.playSound(null, r.altar, HollowWardenSounds.RITUAL.get(), SoundSource.HOSTILE, 6F, 0.9F);
            }
            if (t == 45) l.playSound(null, r.altar, HollowWardenSounds.PHASE_CHOIR.get(), SoundSource.HOSTILE, 5F, 0.7F);
            if (t == 95) l.playSound(null, r.altar, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_SONIC_CHARGE), SoundSource.HOSTILE, 5F, 0.5F);
            // ACT 3 (95-120): everything is sucked into the offering, then a column of light tears up into the sky
            if (t > 95 && t < RITUAL_TICKS) {
                for (int i = 0; i < 24; i++) {
                    double a = l.random.nextDouble() * Math.PI * 2, rr = 6 + l.random.nextDouble() * 6;
                    Vec3 p = c.add(Math.cos(a) * rr, (l.random.nextDouble() - 0.5) * 6, Math.sin(a) * rr);
                    Vec3 v = c.subtract(p).scale(0.12);
                    l.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
                }
            }
            if (t >= RITUAL_TICKS) {
                if (r.offering != null) r.offering.discard();
                for (int y = 0; y < 40; y++)
                    l.sendParticles(ParticleTypes.END_ROD, c.x, c.y + y, c.z, 6, 0.5, 0.4, 0.5, 0.05);
                for (int g = 0; g < 6; g++)
                    for (int y = 0; y < 40; y += 2)
                        l.sendParticles(new DustParticleOptions(rgb(GEMS[g]), 3F), c.x, c.y + y, c.z, 2, 1.2, 0.5, 1.2, 0);
                for (int i = 0; i < 64; i++) {
                    double a = i * Math.PI * 2 / 64;
                    l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, base.x + Math.cos(a) * 3, base.y, base.z + Math.sin(a) * 3, 0, Math.cos(a), 0.05, Math.sin(a), 0.9);
                }
                l.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 2, 1, 1, 1, 0);
                l.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 3, 1, 1, 1, 0);
                l.playSound(null, r.altar, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN), SoundSource.HOSTILE, 5F, 0.5F);
                l.playSound(null, r.altar, HollowWardenSounds.GEM_SHATTER.get(), SoundSource.HOSTILE, 6F, 0.8F);
                l.playSound(null, r.altar, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.GENERIC_EXPLODE), SoundSource.HOSTILE, 4F, 0.5F);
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
        // loot spawns at the feet, ~6.5 blocks under the heart: reach down that far too
        for (ItemEntity it : l.getEntitiesOfClass(ItemEntity.class, new AABB(heart, heart).inflate(r, r + 8, r))) {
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
                l.playSound(null, it.blockPosition(), BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BEACON_ACTIVATE), SoundSource.HOSTILE, 3F, 0.6F);
            } else if (!it.onGround()) {
                it.setDeltaMovement(it.getDeltaMovement().multiply(0.6, 0.35, 0.6));   // sinks slowly
            }
            if (t % 2 == 0) {                                // a pillar of light marks it (not the glow outline: some packs don't draw it)
                float fade = t < 600 ? 1F : 1F - (t - 600) / 600F;
                for (int y = 0; y < 32; y += 2)
                    l.sendParticles(new DustParticleOptions(new Vector3f(1F, 0.85F, 0.55F), 2.4F * fade + 0.4F), p.x, p.y + 0.3 + y, p.z, 1, 0.08, 0.5, 0.08, 0);
                l.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 0.4, p.z, 2, 0.15, 0.1, 0.15, 0.06);
            }
            if (t % 20 == 0 && it.onGround()) {              // a slow pulse on the ground around it
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12;
                    l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x + Math.cos(a) * 1.2, p.y + 0.1, p.z + Math.sin(a) * 1.2, 0, Math.cos(a) * 0.05, 0.02, Math.sin(a) * 0.05, 1);
                }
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
        w.setAltar(altar);
        w.finalizeSpawn(l, l.getCurrentDifficultyAt(floor), MobSpawnType.EVENT, null);
        Vec3 safe = w.safeSpot(want, Vec3.atBottomCenterOf(floor).add(dir.scale(3)));
        // its body still sits on the throne: the rite wakes it, and it walks back to the altar
        for (HollowWardenEntity seated : l.getEntitiesOfClass(HollowWardenEntity.class, new AABB(altar).inflate(64), e -> e.corpseState() == 1 || e.corpseState() == 2)) {
            seated.setAltar(altar);
            seated.rise(safe, floor);
            return;
        }
        w.moveTo(safe.x, safe.y, safe.z, w.getYRot(), 0F);
        l.addFreshEntity(w);
    }

    private static Vector3f rgb(int c) {
        return new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F);
    }
}
