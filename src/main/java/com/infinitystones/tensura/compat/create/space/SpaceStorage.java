package com.infinitystones.tensura.compat.create.space;

import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import java.util.function.UnaryOperator;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Shared bits of the Space Tank / Space Vault: which sides of each block face the outside of the multiblock (drives the skin). */
public final class SpaceStorage {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH, SOUTH = BlockStateProperties.SOUTH,
            EAST = BlockStateProperties.EAST, WEST = BlockStateProperties.WEST, UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;

    /** Marks the outer sides of every part of the multiblock whose controller is at {@code ctrl} spanning dx*dy*dz.
     *  {@code toWorld} maps the model's local side to the world side (the blockstate turns the model the same way). */
    public static void markFaces(Level level, BlockPos ctrl, int dx, int dy, int dz, UnaryOperator<Direction> toWorld, boolean vertical) {
        if (level == null || level.isClientSide) return;
        for (int x = 0; x < dx; x++) for (int y = 0; y < dy; y++) for (int z = 0; z < dz; z++) {
            BlockPos p = ctrl.offset(x, y, z);
            BlockState st = level.getBlockState(p);
            if (!st.hasProperty(NORTH)) continue;
            BlockState ns = st;
            for (Direction local : Direction.values())
                if (vertical || local.getAxis().isHorizontal()) ns = ns.setValue(prop(local), outer(level, p, ctrl, toWorld.apply(local)));
            if (ns != st) level.setBlock(p, ns, 3);
            level.invalidateCapabilities(p);
        }
    }

    private static boolean outer(Level level, BlockPos p, BlockPos ctrl, Direction d) {
        BlockEntity be = level.getBlockEntity(p.relative(d));
        BlockEntity self = level.getBlockEntity(p);
        return !(be instanceof IMultiBlockEntityContainer m && self != null && be.getType() == self.getType() && ctrl.equals(m.getController()));
    }

    /** Model turned by blockstate x=90 (and y=90 for axis X): local up/down become the two ends of the long axis. */
    public static Direction lying(Direction local, Direction.Axis axis) {
        Direction d = switch (local) { case UP -> Direction.NORTH; case DOWN -> Direction.SOUTH; case NORTH -> Direction.DOWN; case SOUTH -> Direction.UP; default -> local; };
        return axis == Direction.Axis.X ? d.getAxis() == Direction.Axis.Y ? d : d.getClockWise() : d;
    }

    /** Model turned by blockstate x=270: local north (the vault front) points up. */
    public static Direction standing(Direction local) {
        return switch (local) { case NORTH -> Direction.UP; case SOUTH -> Direction.DOWN; case UP -> Direction.SOUTH; case DOWN -> Direction.NORTH; default -> local; };
    }

    static BooleanProperty prop(Direction d) {
        return switch (d) { case NORTH -> NORTH; case SOUTH -> SOUTH; case EAST -> EAST; case WEST -> WEST; case UP -> UP; default -> DOWN; };
    }

    private SpaceStorage() {}
}
