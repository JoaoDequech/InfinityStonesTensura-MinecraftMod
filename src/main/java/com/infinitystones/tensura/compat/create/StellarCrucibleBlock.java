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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Stellar Crucible: a Create kinetic machine that uses an Infinity Stone as a fusion catalyst.
 * Consumes rotation to process items via stellar fusion recipes. The block itself only handles
 * placement, shaft connectivity and state properties; all processing logic lives in the BE.
 */
public class StellarCrucibleBlock extends KineticBlock implements ICogWheel, IBE<StellarCrucibleBlockEntity> {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty OVERLOADED = BooleanProperty.create("overloaded");

    public StellarCrucibleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVE, false)
                .setValue(OVERLOADED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, ACTIVE, OVERLOADED);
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
        // Accept shafts on all four horizontal sides (perpendicular to facing axis)
        return face.getAxis() != Direction.Axis.Y;
    }

    @Override
    public Class<StellarCrucibleBlockEntity> getBlockEntityClass() {
        return StellarCrucibleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends StellarCrucibleBlockEntity> getBlockEntityType() {
        return CreateMachineBlockEntities.STELLAR_CRUCIBLE.get();
    }
}