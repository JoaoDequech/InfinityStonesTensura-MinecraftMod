package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Space Tank lying on its side: the long axis runs along X or Z (taken from the tank you click, or your facing when
 *  sneaking), the cross-section grows up to 3x3. Joins only with other horizontal ones. */
public class SpaceTankHorizontalBlock extends SpaceTankBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public SpaceTankHorizontalBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Z).setValue(SpaceStorage.UP, true).setValue(SpaceStorage.DOWN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(AXIS, SpaceStorage.UP, SpaceStorage.DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState on = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(ctx.getClickedFace().getOpposite()));
        Direction.Axis axis = ctx.getHorizontalDirection().getAxis();
        if (!ctx.isSecondaryUseActive() && on.getBlock() instanceof SpaceTankHorizontalBlock) axis = on.getValue(AXIS);
        BlockState s = super.getStateForPlacement(ctx);
        return (s == null ? defaultBlockState() : s).setValue(AXIS, axis);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        BlockState s = super.rotate(state, rot);
        return rot == Rotation.CLOCKWISE_90 || rot == Rotation.COUNTERCLOCKWISE_90
                ? s.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : s;
    }

    @Override
    public BlockEntityType<? extends FluidTankBlockEntity> getBlockEntityType() {
        return CreateMachineBlockEntities.SPACE_TANK_HORIZONTAL.get();
    }
}
