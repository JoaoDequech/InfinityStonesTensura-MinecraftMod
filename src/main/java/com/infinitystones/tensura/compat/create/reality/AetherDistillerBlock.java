package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.infinitystones.tensura.compat.create.space.DustMakerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Aether Distiller block: shaft from below, redstone in by hand, funnel or chute; empty hand takes the Aether Dust. */
public class AetherDistillerBlock extends DustMakerBlock {
    public AetherDistillerBlock(Properties p) { super(p); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemInteractionResult r = super.useItemOn(held, state, level, pos, player, hand, hit);
        if (r.consumesAction() && !level.isClientSide)
            level.playSound(null, pos, RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.2F);
        return r;
    }

    @Override public BlockEntityType<? extends AetherDistillerBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.AETHER_DISTILLER.get(); }
}
