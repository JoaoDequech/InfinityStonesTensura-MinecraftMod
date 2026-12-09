package com.infinitystones.tensura.compat.create.space;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.api.packager.InventoryIdentifier;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper;
import com.simibubi.create.foundation.utility.SameSizeCombinedInvWrapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.network.chat.Component;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** Space Vault: a real Create item vault (funnels, chutes, arms, filters, packagers and stock links use it as one)
 *  whose slots have no stack limit, so each slot holds an endless amount of one item. */
public class SpaceVaultBlockEntity extends ItemVaultBlockEntity {
    public static final int SLOTS = 20;
    /** shortcut: "endless" = int max per slot, the most an ItemStack count can hold. */
    public static final int SLOT_LIMIT = Integer.MAX_VALUE;
    private IItemHandler cap;

    public SpaceVaultBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        inventory = new Endless(SLOTS) {
            @Override
            protected void onContentsChanged(int slot) {
                SpaceVaultBlockEntity.this.updateComparators();
                SpaceVaultBlockEntity.this.setChanged();
            }
        };
    }

    // ------------------------------------------------------------------ shared link (the filter slot on the controller)
    public FilteringBehaviour link;
    public UUID owner;
    private String linkKey;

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

    public void relink() {
        if (level == null || level.isClientSide) return;
        linkKey = isController() && link != null ? SpaceLinks.key(link.getFilter(), owner == null ? new UUID(0, 0) : owner, level.registryAccess()) : null;
        cap = null;
        level.invalidateCapabilities(worldPosition);
        setChanged();
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    /** Linked vaults count as one inventory for Create's packagers / stock (so it isn't counted twice). */
    public record Shared(String key, net.minecraft.world.level.Level level) implements InventoryIdentifier {
        @Override
        public boolean contains(net.createmod.catnip.math.BlockFace face) {
            return level.getBlockEntity(face.getPos()) instanceof SpaceVaultBlockEntity v
                    && v.getControllerBE() instanceof SpaceVaultBlockEntity c && key.equals(c.linkKey);
        }
    }

    public int radius() { return Math.max(1, radius); }
    public int length() { return Math.max(1, length); }

    /** The vertical variant stands on Y; the normal vault lies along its placement axis like Create's. */
    public Direction.Axis longAxis() {
        return getBlockState().getBlock() instanceof SpaceVaultVerticalBlock ? Direction.Axis.Y : getBlockState().getValue(ItemVaultBlock.HORIZONTAL_AXIS);
    }

    @Override
    public Direction.Axis getMainConnectionAxis() { return longAxis(); }

    @Override
    public int getMaxLength(Direction.Axis axis, int width) {
        if (longAxis() != Direction.Axis.Y) return super.getMaxLength(axis, width);
        return axis == Direction.Axis.Y ? ItemVaultBlockEntity.getMaxLength(width) : getMaxWidth();
    }

    @Override
    protected net.minecraft.world.phys.AABB createRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(radius() + Math.max(1, length));
    }

    public boolean isEmptyBlock() {
        for (int i = 0; i < inventory.getSlots(); i++) if (!inventory.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    @Override
    public void notifyMultiUpdated() {
        super.notifyMultiUpdated();
        cap = null;
        relink();
        if (!(getControllerBE() instanceof SpaceVaultBlockEntity c)) return;
        c.cap = null;
        int r = Math.max(1, c.radius), l = Math.max(1, c.length);
        switch (c.longAxis()) {
            case X -> SpaceStorage.markFaces(level, c.getBlockPos(), l, r, r, Rotation.COUNTERCLOCKWISE_90::rotate, true);
            case Y -> SpaceStorage.markFaces(level, c.getBlockPos(), r, l, r, SpaceStorage::standing, true);
            default -> SpaceStorage.markFaces(level, c.getBlockPos(), r, r, l, d -> d, true);
        }
    }

    /** The item capability: one combined inventory over every part, built from the controller like Create's vault. */
    public IItemHandler handler() {
        if (!isController()) {
            return getControllerBE() instanceof SpaceVaultBlockEntity c && c != this ? c.handler() : inventory;
        }
        if (cap != null) return cap;
        if (linkKey != null && SpaceLinks.get(level) instanceof SpaceLinks d) {
            cap = d.items(linkKey);
            invId = new Shared(linkKey, level);
            return cap;
        }
        Direction.Axis ax = longAxis();
        int r = Math.max(1, radius), l = Math.max(1, length);
        List<IItemHandlerModifiable> parts = new ArrayList<>();
        for (int yy = 0; yy < r; yy++) for (int ll = 0; ll < l; ll++) for (int ww = 0; ww < r; ww++) {
            BlockPos p = switch (ax) { case X -> worldPosition.offset(ll, yy, ww); case Y -> worldPosition.offset(ww, ll, yy); default -> worldPosition.offset(ww, yy, ll); };
            SpaceVaultBlockEntity part = level == null ? null : ConnectivityHandler.partAt(getType(), level, p);
            parts.add(part == null ? new ItemStackHandler() : part.getInventoryOfBlock());
        }
        cap = new VersionedInventoryWrapper(SameSizeCombinedInvWrapper.create(parts.toArray(IItemHandlerModifiable[]::new)));
        BlockPos far = switch (ax) { case X -> worldPosition.offset(l - 1, r - 1, r - 1); case Y -> worldPosition.offset(r - 1, l - 1, r - 1); default -> worldPosition.offset(r - 1, r - 1, l - 1); };
        invId = new InventoryIdentifier.Bounds(BoundingBox.fromCorners(worldPosition, far));
        return cap;
    }

    @Override
    public InventoryIdentifier getInvId() {
        if (getControllerBE() instanceof SpaceVaultBlockEntity c) { c.handler(); return c.invId; }
        return super.getInvId();
    }

    /** ItemStackHandler without the stack-size cap; saved with a separate int count (ItemStack's codec stops at 99). */
    public static class Endless extends ItemStackHandler {
        public Endless(int slots) { super(slots); }

        @Override public int getSlotLimit(int slot) { return SLOT_LIMIT; }
        @Override protected int getStackLimit(int slot, ItemStack stack) { return SLOT_LIMIT; }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider reg) {
            ListTag list = new ListTag();
            for (int i = 0; i < stacks.size(); i++) {
                ItemStack s = stacks.get(i);
                if (s.isEmpty()) continue;
                CompoundTag t = new CompoundTag();
                t.putInt("Slot", i);
                t.putInt("Count", s.getCount());
                t.put("Item", s.copyWithCount(1).save(reg));
                list.add(t);
            }
            CompoundTag out = new CompoundTag();
            out.put("Items", list);
            out.putInt("Size", stacks.size());
            return out;
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider reg, CompoundTag nbt) {
            setSize(nbt.contains("Size", Tag.TAG_INT) ? nbt.getInt("Size") : stacks.size());
            ListTag list = nbt.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag t = list.getCompound(i);
                int slot = t.getInt("Slot");
                if (slot < 0 || slot >= stacks.size()) continue;
                ItemStack s = t.contains("Item") ? ItemStack.parseOptional(reg, t.getCompound("Item")) : ItemStack.EMPTY;
                if (!s.isEmpty()) s.setCount(Math.max(1, t.getInt("Count")));
                stacks.set(slot, s);
            }
            onLoad();
        }
    }
}
