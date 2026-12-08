package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Right-clicking near a stone altar with an offering item lays one of it on the clicked block, as if it had been
 * thrown there; each guardian's rite then picks it up like any dropped offering.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
final class StoneOfferings {

    private record Offer(StoneSeats.Stone stone, Item item) {}

    private static final Offer[] OFFERS = {
            new Offer(StoneSeats.POWER, Items.IRON_BLOCK), new Offer(StoneSeats.POWER, Items.BLAZE_POWDER),
            new Offer(StoneSeats.TIME, Items.CLOCK),
            new Offer(StoneSeats.SPACE, Items.ENDER_EYE), new Offer(StoneSeats.SPACE, Items.ENDER_PEARL),
            new Offer(StoneSeats.REALITY, Items.REDSTONE_BLOCK), new Offer(StoneSeats.REALITY, Items.CRYING_OBSIDIAN),
            new Offer(StoneSeats.MIND, Items.BOOK), new Offer(StoneSeats.MIND, Items.AMETHYST_SHARD),
    };

    /** The clicked block must be this close to the altar's seat (the rites accept offerings within 6). */
    private static final double REACH = 4.0;

    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        ItemStack held = e.getItemStack();
        BlockPos on = e.getPos().above();
        Vec3 at = Vec3.atBottomCenterOf(on);
        for (Offer o : OFFERS) {
            if (!held.is(o.item()) || StoneSeats.altarNear(l, o.stone(), at, REACH) == null) continue;
            if (!l.getBlockState(on).getCollisionShape(l, on).isEmpty()) return;   // no room on top of what was clicked
            ItemStack one = e.getEntity().getAbilities().instabuild ? held.copyWithCount(1) : held.split(1);
            ItemEntity laid = new ItemEntity(l, at.x, at.y + 0.05, at.z, one);
            laid.setDeltaMovement(Vec3.ZERO);
            laid.setPickUpDelay(40);
            l.addFreshEntity(laid);
            l.playSound(null, on, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.PLAYERS, 0.8F, 0.7F);
            e.getEntity().swing(e.getHand(), true);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
    }

    private StoneOfferings() {}
}
