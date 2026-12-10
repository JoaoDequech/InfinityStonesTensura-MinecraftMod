package com.infinitystones.tensura.skill.ability.extra.fear;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Hiding in a Fear scene: a victim crouching still against a hiding spot (wardrobes, beds, barrels, chests, see the tag)
 * holds their breath. The breath is the vanilla air bar, so it shows without any HUD of ours; while it lasts the hunting
 * creature loses them. When it runs out they gasp and are found again.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class FearHide {
    public static final TagKey<Block> SPOTS = TagKey.create(Registries.BLOCK, InfinityStones.id("fear_hiding_spots"));
    private static final int DRAIN = 6;                     // vanilla gives +4 a tick out of water: net -2, ~7 s of breath
    private static final Set<UUID> HIDDEN = new HashSet<>(), GASPED = new HashSet<>();

    private FearHide() {}

    public static boolean hidden(ServerPlayer p) { return HIDDEN.contains(p.getUUID()); }

    private static boolean nearSpot(ServerPlayer p) {
        BlockPos b = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-1, 0, -1), b.offset(1, 1, 1)))
            if (p.level().getBlockState(q).is(SPOTS)) return true;
        return false;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension() != FearRealm.DIM || !FearSessions.isVictim(p)) {
            if (e.getEntity() instanceof ServerPlayer sp) { HIDDEN.remove(sp.getUUID()); GASPED.remove(sp.getUUID()); }
            return;
        }
        UUID id = p.getUUID();
        boolean still = p.getDeltaMovement().horizontalDistanceSqr() < 0.0004;
        if (GASPED.contains(id)) {                           // can't hide again until the lungs are full
            if (p.getAirSupply() >= p.getMaxAirSupply()) GASPED.remove(id);
            HIDDEN.remove(id);
            return;
        }
        if (p.isCrouching() && still && nearSpot(p)) {
            if (HIDDEN.add(id)) p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.35F, 0.7F);
            p.setAirSupply(p.getAirSupply() - DRAIN);
            if (p.getAirSupply() <= 0) {
                p.setAirSupply(0);
                HIDDEN.remove(id);
                GASPED.add(id);
                p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_HURT_DROWN, SoundSource.PLAYERS, 1.0F, 0.8F);
            }
        } else HIDDEN.remove(id);
    }
}
