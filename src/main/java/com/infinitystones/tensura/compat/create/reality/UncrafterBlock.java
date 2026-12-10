package com.infinitystones.tensura.compat.create.reality;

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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Uncrafter block: driven from below; right-click puts an item (or Aether Dust) in, empty hand takes the parts, sneak takes the item back. */
public class UncrafterBlock extends KineticBlock implements IBE<UncrafterBlockEntity> {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    public UncrafterBlock(Properties p) { super(p); }

    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) { return face == Direction.DOWN; }
    @Override public VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof UncrafterBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!be.accepts(held)) {
            if (!level.isClientSide && !held.isEmpty()) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("infinity.uncrafter.refused"), true);
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            be.insert(held);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6F, 0.8F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) withBlockEntityDo(level, pos, be -> {
            var outs = be.takeOutputs();
            if (outs.isEmpty() && player.isShiftKeyDown()) outs = java.util.List.of(be.takeInput());
            for (ItemStack o : outs) if (!o.isEmpty() && !player.getInventory().add(o)) player.drop(o, false);
        });
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            for (ItemStack o : be.takeOutputs()) Block.popResource(level, pos, o);
            Block.popResource(level, pos, be.takeInput());
            Block.popResource(level, pos, be.takeJob());
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(com.infinitystones.tensura.compat.create.CreateItems.AETHER_DUST.get(), be.aether()));
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<UncrafterBlockEntity> getBlockEntityClass() { return UncrafterBlockEntity.class; }
    @Override public BlockEntityType<? extends UncrafterBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.UNCRAFTER.get(); }
}
