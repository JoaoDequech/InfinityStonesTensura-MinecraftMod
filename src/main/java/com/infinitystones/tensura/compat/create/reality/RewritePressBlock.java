package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlock;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Rewrite Press block: a Create press; right-click Aether Dust in. */
public class RewritePressBlock extends MechanicalPressBlock {
    public RewritePressBlock(Properties p) { super(p); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!held.is(CreateItems.AETHER_DUST.get()) || !(level.getBlockEntity(pos) instanceof RewritePressBlockEntity be))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            be.addAether(held);
            level.playSound(null, pos, RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.5F, 1.2F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof RewritePressBlockEntity be && be.aether() > 0)
            Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public BlockEntityType<? extends MechanicalPressBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.REWRITE_PRESS.get(); }
}
