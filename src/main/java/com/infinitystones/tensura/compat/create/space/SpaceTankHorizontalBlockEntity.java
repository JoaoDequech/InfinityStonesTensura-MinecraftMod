package com.infinitystones.tensura.compat.create.space;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Horizontal Space Tank: same unlimited Create tank, long axis along X or Z (height field = length, width = cross-section). */
public class SpaceTankHorizontalBlockEntity extends SpaceTankBlockEntity {
    public SpaceTankHorizontalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Direction.Axis axis() {
        BlockState s = getBlockState();
        return s.hasProperty(SpaceTankHorizontalBlock.AXIS) ? s.getValue(SpaceTankHorizontalBlock.AXIS) : Direction.Axis.Z;
    }

    @Override
    public Direction.Axis getMainConnectionAxis() { return axis(); }

    @Override
    public int getMaxLength(Direction.Axis longAxis, int width) {
        return longAxis == Direction.Axis.Y ? getMaxWidth() : getMaxHeight();
    }

    /** Structure size in blocks along x, y, z. */
    public int[] size() {
        int w = Math.max(1, width), l = Math.max(1, height);
        return axis() == Direction.Axis.X ? new int[]{l, w, w} : new int[]{w, w, l};
    }

    @Override
    public void setWindows(boolean window) {
        // never call super: Create's loop walks width x height x width straight up and would touch blocks outside a lying tank
        this.window = window;
        relink();
        int[] s = size();
        Direction.Axis ax = axis();
        SpaceStorage.markFaces(level, worldPosition, s[0], s[1], s[2], d -> SpaceStorage.lying(d, ax), true);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        int[] s = size();
        return new AABB(worldPosition).expandTowards(s[0], s[1], s[2]).inflate(0.5);
    }
}
