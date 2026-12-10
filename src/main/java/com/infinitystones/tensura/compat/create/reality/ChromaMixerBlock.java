package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Chroma Mixer block: driven from above (the whisk); right-click dyes, dyeables or Aether in; empty hand takes things out. */
public class ChromaMixerBlock extends KineticBlock implements IBE<ChromaMixerBlockEntity> {
    public ChromaMixerBlock(Properties p) { super(p); }

    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) { return face == Direction.UP; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ChromaMixerBlockEntity be) || !be.accepts(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) { be.insert(held); level.playSound(null, pos, RealitySounds.CHROMA_POUR.get(), SoundSource.BLOCKS, 0.6F, 1F); }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) withBlockEntityDo(level, pos, be -> {
            ItemStack out = be.take();
            if (!out.isEmpty() && !player.getInventory().add(out)) player.drop(out, false);
        });
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            for (ItemStack s : be.contents()) Block.popResource(level, pos, s.copy());
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<ChromaMixerBlockEntity> getBlockEntityClass() { return ChromaMixerBlockEntity.class; }
    @Override public BlockEntityType<? extends ChromaMixerBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.CHROMA_MIXER.get(); }
}
