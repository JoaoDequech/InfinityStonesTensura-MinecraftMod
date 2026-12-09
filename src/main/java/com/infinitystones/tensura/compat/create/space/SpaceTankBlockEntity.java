package com.infinitystones.tensura.compat.create.space;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.UUID;

/** Space Tank: a real Create fluid tank (pipes, pumps, spouts, goggles, boilers all see it as one) whose capacity is unlimited. */
public class SpaceTankBlockEntity extends FluidTankBlockEntity {
    /** shortcut: "infinite" = int max mB (~2.1 million buckets), the most a NeoForge fluid tank can count. */
    public static final int CAPACITY = Integer.MAX_VALUE;

    public SpaceTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // ------------------------------------------------------------------ shared link (the filter slot on the controller)
    public FilteringBehaviour link;
    public UUID owner;
    private String linkKey;                       // server: storage key while linked
    private boolean linked;                       // synced
    private FluidStack sharedView = FluidStack.EMPTY;   // client: what the shared storage holds
    private final Runnable resync = this::sendData;     // strong ref: SpaceLinks holds watchers weakly

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        link = new FilteringBehaviour(this, new SpaceLinkSlot()).withCallback(st -> relink()).onlyActiveWhen(this::isController);
        link.setLabel(Component.translatable("infinity.space_link.label"));
        behaviours.add(link);
    }

    @Override
    public void initialize() {
        super.initialize();
        relink();
    }

    /** Points this tank at the shared storage of its link item (or back to its own tank when the slot is empty). */
    public void relink() {
        if (level == null || level.isClientSide) return;
        SpaceLinks d = SpaceLinks.get(level);
        if (d == null) return;
        if (linkKey != null) d.unwatch(linkKey, resync);
        linkKey = isController() && link != null ? SpaceLinks.key(link.getFilter(), owner == null ? new UUID(0, 0) : owner, level.registryAccess()) : null;
        linked = linkKey != null;
        if (linked) d.watch(linkKey, resync);
        level.invalidateCapabilities(worldPosition);
        sendData();
        setChanged();
    }

    private SmartFluidTank shared() {
        SpaceLinks d = linkKey == null ? null : SpaceLinks.get(level);
        return d == null ? null : d.fluid(linkKey);
    }

    public boolean isLinked() { return linked; }

    /** The fluid to draw: the shared storage's when linked, else this tank's. */
    public FluidStack displayFluid() {
        if (!linked) return tankInventory.getFluid();
        if (level != null && level.isClientSide) return sharedView;
        SmartFluidTank t = shared();
        return t == null ? FluidStack.EMPTY : t.getFluid();
    }

    public float displayFill(float pt) {
        if (!linked) {
            var lerp = getFluidLevel();
            return lerp == null ? getFillState() : lerp.getValue(pt);
        }
        return Math.min(1f, displayFluid().getAmount() / (float) Math.max(1, getTotalTankSize() * getCapacityMultiplier()));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        if (!linked || !(getControllerBE() instanceof SpaceTankBlockEntity c)) return super.addToGoggleTooltip(tooltip, sneaking);
        FluidStack fs = c.displayFluid();
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.space_link.goggles", c.link.getFilter().getHoverName())));
        tooltip.add(Component.literal("    ").append(fs.isEmpty() ? Component.translatable("infinity.space_link.empty")
                : fs.getHoverName().copy().append(" " + String.format("%,d", fs.getAmount()) + " mB")));
        return true;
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
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        linked = tag.getBoolean("Linked");
        if (client) sharedView = tag.contains("SharedView") ? FluidStack.parseOptional(reg, tag.getCompound("SharedView")) : FluidStack.EMPTY;
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Linked", linked);
        if (client && linked) {
            SmartFluidTank t = shared();
            if (t != null && !t.isEmpty()) tag.put("SharedView", t.getFluid().save(reg));
        }
    }

    /** Visual/comparator fill: as full as a Create tank of this size would look, capped at 1 (storage keeps going). */
    @Override
    public float getFillState() {
        return Math.min(1f, tankInventory.getFluidAmount() / (float) Math.max(1, getTotalTankSize() * getCapacityMultiplier()));
    }

    @Override
    public void setWindows(boolean window) {
        super.setWindows(window);
        relink();
        SpaceStorage.markFaces(level, worldPosition, width, height, width, d -> d, false);
    }

    /** The fluid capability: every part hands out the controller's tank, like Create's own tank does. */
    public IFluidHandler handler() {
        FluidTankBlockEntity c = isController() ? this : getControllerBE();
        if (c instanceof SpaceTankBlockEntity sc && sc.linked) {
            SmartFluidTank t = sc.shared();
            if (t != null) return t;
        }
        return c == null ? tankInventory : c.getTankInventory();
    }
}
