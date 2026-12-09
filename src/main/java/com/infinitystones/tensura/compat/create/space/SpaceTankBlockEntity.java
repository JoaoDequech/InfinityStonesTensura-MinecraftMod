package com.infinitystones.tensura.compat.create.space;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Space Tank: a real Create fluid tank (pipes, pumps, spouts, goggles, boilers all see it as one) whose capacity is unlimited. */
public class SpaceTankBlockEntity extends FluidTankBlockEntity {
    /** shortcut: "infinite" = int max mB (~2.1 million buckets), the most a NeoForge fluid tank can count. */
    public static final int CAPACITY = Integer.MAX_VALUE;

    public SpaceTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected SmartFluidTank createInventory() {
        return new SmartFluidTank(CAPACITY, this::onFluidStackChanged);
    }

    @Override
    public void applyFluidTankSize(int blocks) {
        // never call super: it shrinks the capacity to blocks*8 buckets and drains the overflow
        tankInventory.setCapacity(CAPACITY);
        forceFluidLevelUpdate = true;
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        tankInventory.setCapacity(CAPACITY);
    }

    /** Visual/comparator fill: as full as a Create tank of this size would look, capped at 1 (storage keeps going). */
    @Override
    public float getFillState() {
        return Math.min(1f, tankInventory.getFluidAmount() / (float) Math.max(1, getTotalTankSize() * getCapacityMultiplier()));
    }

    @Override
    public void setWindows(boolean window) {
        super.setWindows(window);
        SpaceStorage.markFaces(level, worldPosition, width, height, width, Rotation.NONE, false);
    }

    /** The fluid capability: every part hands out the controller's tank, like Create's own tank does. */
    public IFluidHandler handler() {
        FluidTankBlockEntity c = isController() ? this : getControllerBE();
        return c == null ? tankInventory : c.getTankInventory();
    }
}
