package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * Phase Chute: items put into it slip through up to {@link #RANGE} solid blocks in the direction it faces and come out
 * into the first inventory behind them, or drop into the first open space past the wall. Only passes through blocks,
 * never into protected inventories it could not reach by hand: it inserts through the normal item capability.
 * 1 Aether Dust carries 64 items; a seated Reality Stone nearby carries all.
 */
public class PhaseChuteBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public static final int RANGE = 8, AETHER_MAX = 64, ITEMS_PER_DUST = 64, INTERVAL = 8;
    private ItemStack buffer = ItemStack.EMPTY, last = ItemStack.EMPTY;
    private int aether, carried, distance, flight;
    private boolean socket;

    public PhaseChuteBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public Direction facing() { return getBlockState().getValue(BlockStateProperties.FACING); }
    public ItemStack lastSent() { return last; }
    public int distance() { return distance; }
    /** 0..1 while the last stack is in flight, -1 otherwise. */
    public float flight(float pt) { return flight <= 0 ? -1 : 1 - (flight - pt) / 16F; }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }

    /** Where items come out: an inventory, or the first open block after at least one solid one. Null if none in range. */
    private BlockPos target() {
        Direction d = facing();
        boolean crossed = false;
        for (int i = 1; i <= RANGE + 1; i++) {
            BlockPos p = worldPosition.relative(d, i);
            if (!level.isLoaded(p)) return null;
            if (level.getCapability(Capabilities.ItemHandler.BLOCK, p, d.getOpposite()) != null) return p;
            boolean solid = !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
            if (solid) crossed = true;
            else if (crossed) return p;
        }
        return null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (flight > 0) flight--;
        if (level.isClientSide) return;
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; sendData(); }
        }
        if (buffer.isEmpty() || level.getGameTime() % INTERVAL != 0 || !(socket || aether > 0)) return;
        BlockPos to = target();
        if (to == null) return;
        ItemStack moving = buffer.copy();
        IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, to, facing().getOpposite());
        if (inv != null) {
            ItemStack rest = moving;
            for (int i = 0; i < inv.getSlots() && !rest.isEmpty(); i++) rest = inv.insertItem(i, rest, false);
            if (rest.getCount() == moving.getCount()) return;
            moving.shrink(rest.getCount());
            buffer = rest;
        } else {
            ItemEntity e = new ItemEntity(level, to.getX() + 0.5, to.getY() + 0.3, to.getZ() + 0.5, moving);
            e.setDeltaMovement(0, 0, 0);
            level.addFreshEntity(e);
            buffer = ItemStack.EMPTY;
        }
        if (!socket) { carried += moving.getCount(); while (carried >= ITEMS_PER_DUST && aether > 0) { carried -= ITEMS_PER_DUST; aether--; } }
        last = moving.copyWithCount(1);
        distance = worldPosition.distManhattan(to);
        flight = 16;
        if (level instanceof ServerLevel sl) {
            sl.playSound(null, worldPosition, RealitySounds.PHASE_PASS.get(), SoundSource.BLOCKS, 0.4F, 0.9F + sl.random.nextFloat() * 0.25F);
            sl.sendParticles(UncrafterBlockEntity.CRIMSON, to.getX() + 0.5, to.getY() + 0.5, to.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
            BlockPos far = to;   // the far side hears it land a beat later, as the ghost arrives
            com.infinitystones.tensura.skill.ability.extra.Tasks.add(age -> {
                if (age < 12) return true;
                sl.playSound(null, far, RealitySounds.PHASE_ARRIVE.get(), SoundSource.BLOCKS, 0.45F, 0.9F + sl.random.nextFloat() * 0.2F);
                return false;
            });
        }
        setChanged(); sendData();
    }

    void addAether(ItemStack st) {
        int n = Math.min(st.getCount(), AETHER_MAX - aether);
        if (n <= 0) return;
        aether += n; st.shrink(n); setChanged(); sendData();
    }

    ItemStack buffer() { return buffer; }

    /** Slot 0 takes anything to send (Aether Dust tops the fuel up instead). Nothing is pulled back out. */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int s) { return buffer; }
        @Override public int getSlotLimit(int s) { return 64; }
        @Override public boolean isItemValid(int s, ItemStack st) { return true; }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) {
            if (st.is(CreateItems.AETHER_DUST.get()) && aether < AETHER_MAX) {
                int n = Math.min(st.getCount(), AETHER_MAX - aether);
                if (!sim) { aether += n; setChanged(); sendData(); }
                return st.copyWithCount(st.getCount() - n);
            }
            if (!buffer.isEmpty() && !ItemStack.isSameItemSameComponents(buffer, st)) return st;
            int n = Math.min(st.getCount(), st.getMaxStackSize() - buffer.getCount());
            if (n <= 0) return st;
            if (!sim) { if (buffer.isEmpty()) buffer = st.copyWithCount(n); else buffer.grow(n); setChanged(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int s, int n, boolean sim) { return ItemStack.EMPTY; }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.phase_chute")).withStyle(ChatFormatting.RED));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (!buffer.isEmpty()) tag.put("Buffer", buffer.save(reg));
        if (!last.isEmpty()) tag.put("Last", last.save(reg));
        tag.putInt("Aether", aether); tag.putInt("Carried", carried); tag.putInt("Distance", distance); tag.putBoolean("Socket", socket);
        if (client) tag.putInt("Flight", flight);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        buffer = tag.contains("Buffer") ? ItemStack.parseOptional(reg, tag.getCompound("Buffer")) : ItemStack.EMPTY;
        last = tag.contains("Last") ? ItemStack.parseOptional(reg, tag.getCompound("Last")) : ItemStack.EMPTY;
        aether = tag.getInt("Aether"); carried = tag.getInt("Carried"); distance = tag.getInt("Distance"); socket = tag.getBoolean("Socket");
        if (tag.contains("Flight")) flight = tag.getInt("Flight");
    }
}
