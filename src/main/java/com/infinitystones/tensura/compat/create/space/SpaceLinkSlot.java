package com.infinitystones.tensura.compat.create.space;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Where the link slot sits: on an outer side of the controller block (north, or west on a vault whose front faces north). */
public final class SpaceLinkSlot extends ValueBoxTransform {
    static Direction side(BlockState s) {
        boolean frontNorth = s.getBlock() instanceof SpaceVaultBlock && !(s.getBlock() instanceof SpaceVaultVerticalBlock)
                && s.getValue(ItemVaultBlock.HORIZONTAL_AXIS) == Direction.Axis.Z;
        return frontNorth ? Direction.WEST : Direction.NORTH;
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        Direction d = side(state);
        return new Vec3(0.5, 0.5, 0.5).add(Vec3.atLowerCornerOf(d.getNormal()).scale(0.54));
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
        ms.mulPose(Axis.YP.rotationDegrees(AngleHelper.horizontalAngle(side(state)) + 180));
    }

    @Override
    public boolean shouldRender(LevelAccessor level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof IMultiBlockEntityContainer m && m.isController();
    }

    @Override
    public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 local) {
        return shouldRender(level, pos, state) && super.testHit(level, pos, state, local);
    }
}
