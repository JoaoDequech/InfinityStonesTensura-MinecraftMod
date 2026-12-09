package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Create fluid tank with no capacity limit and the Space skin; joins only with other Space Tanks. */
public class SpaceTankBlock extends FluidTankBlock {
    public SpaceTankBlock(Properties p) {
        super(p, false);
        registerDefaultState(defaultBlockState().setValue(SpaceStorage.NORTH, true).setValue(SpaceStorage.SOUTH, true)
                .setValue(SpaceStorage.EAST, true).setValue(SpaceStorage.WEST, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(SpaceStorage.NORTH, SpaceStorage.SOUTH, SpaceStorage.EAST, SpaceStorage.WEST);
    }

    @Override
    public BlockEntityType<? extends FluidTankBlockEntity> getBlockEntityType() {
        return CreateMachineBlockEntities.SPACE_TANK.get();
    }
}
