package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Void Condenser block: shaft through its back/front axis; right-click feeds eyes, empty hand takes the dust. */
public class VoidCondenserBlock extends HorizontalKineticBlock implements IBE<VoidCondenserBlockEntity> {
    public VoidCondenserBlock(Properties p) { super(p); }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(HORIZONTAL_FACING).getAxis(); }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!VoidCondenserBlockEntity.accepts(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) withBlockEntityDo(level, pos, be -> be.insert(held));
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) withBlockEntityDo(level, pos, be -> {
            ItemStack out = be.takeOutput();
            if (out.isEmpty() && player.isShiftKeyDown()) out = be.takeInput();
            if (!out.isEmpty() && !player.getInventory().add(out)) player.drop(out, false);
        });
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            Block.popResource(level, pos, be.takeOutput());
            Block.popResource(level, pos, be.takeInput());
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<VoidCondenserBlockEntity> getBlockEntityClass() { return VoidCondenserBlockEntity.class; }
    @Override public BlockEntityType<? extends VoidCondenserBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.VOID_CONDENSER.get(); }
}
