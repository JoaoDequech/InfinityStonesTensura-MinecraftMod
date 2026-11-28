package com.infinitystones.tensura.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Cosmic Reactor: converts Create rotation into Cosmic Energy (internal SU counter).
 * Operates within an RPM band; outside it the reactor overloads or decays visually.
 * Idea inspired by CelesTech star-powered machines; implementation is original.
 */
public class CosmicReactorBlock extends KineticBlock implements ICogWheel, IBE<CosmicReactorBlockEntity> {
 public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

 public CosmicReactorBlock(Properties properties) {
 super(properties);
 registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
 }

 @Override
 protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
 super.createBlockStateDefinition(builder);
 builder.add(FACING);
 }

 @Override
 public BlockState getStateForPlacement(BlockPlaceContext context) {
 return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
 }

 @Override
 public Direction.Axis getRotationAxis(BlockState state) {
 return state.getValue(FACING).getAxis();
 }

 @Override
 public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
 return face.getAxis() == state.getValue(FACING).getAxis();
 }

 @Override
 public Class<CosmicReactorBlockEntity> getBlockEntityClass() {
 return CosmicReactorBlockEntity.class;
 }

 @Override
 public BlockEntityType<? extends CosmicReactorBlockEntity> getBlockEntityType() {
 return CreateMachineBlockEntities.COSMIC_REACTOR.get();
 }
}