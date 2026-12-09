package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fold Port: placed against a Fold Ring's casing, facing away from it (see {@link FoldPortBlockEntity}). */
public class FoldPortBlock extends DirectionalBlock implements IBE<FoldPortBlockEntity> {
    public static final com.mojang.serialization.MapCodec<FoldPortBlock> CODEC = simpleCodec(FoldPortBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 1, 1, 15, 15, 15);

    public FoldPortBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP)); }

    @Override protected com.mojang.serialization.MapCodec<? extends DirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getClickedFace()); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override public Class<FoldPortBlockEntity> getBlockEntityClass() { return FoldPortBlockEntity.class; }
    @Override public BlockEntityType<? extends FoldPortBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.FOLD_PORT.get(); }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof FoldPortBlockEntity be) be.dropContents();
        super.onRemove(state, level, pos, newState, moved);
    }
}
