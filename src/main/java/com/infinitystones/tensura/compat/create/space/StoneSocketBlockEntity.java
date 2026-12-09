package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.infinitystones.tensura.skill.Stone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Holds one real stone (or an artifact carrying one). Only the player who seated it (or an operator) takes it back. */
public class StoneSocketBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation {
    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        tooltip.add(net.minecraft.network.chat.Component.literal("    ").append(net.minecraft.network.chat.Component.translatable("block.infinity.stone_socket")).withStyle(net.minecraft.ChatFormatting.AQUA));
        if (stone.isEmpty()) {
            tooltip.add(net.minecraft.network.chat.Component.literal("    ").append(net.minecraft.network.chat.Component.translatable("infinity.socket.empty")).withStyle(net.minecraft.ChatFormatting.GRAY));
        } else {
            tooltip.add(net.minecraft.network.chat.Component.literal("    ").append(stone.getHoverName()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
            tooltip.add(net.minecraft.network.chat.Component.literal("    ").append(net.minecraft.network.chat.Component.translatable("infinity.socket.range", (int) SocketIndex.RANGE)).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        return true;
    }

    private ItemStack stone = ItemStack.EMPTY;
    @Nullable private UUID owner;

    public StoneSocketBlockEntity(BlockPos pos, BlockState state) {
        super(CreateMachineBlockEntities.STONE_SOCKET.get(), pos, state);
    }

    public ItemStack stone() { return stone; }
    @Nullable public UUID owner() { return owner; }
    @Nullable public Stone kind() { return stone.isEmpty() ? null : Stone.carrierOf(stone); }

    void seat(ItemStack s, UUID who) {
        stone = s; owner = who;
        changed();
    }

    ItemStack take() {
        ItemStack s = stone;
        stone = ItemStack.EMPTY; owner = null;
        changed();
        return s;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            SocketIndex.put(level, worldPosition, kind());
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) SocketIndex.put(level, worldPosition, kind());
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) SocketIndex.put(level, worldPosition, null);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide) SocketIndex.put(level, worldPosition, null);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (!stone.isEmpty()) tag.put("Stone", stone.save(reg));
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        stone = tag.contains("Stone") ? ItemStack.parseOptional(reg, tag.getCompound("Stone")) : ItemStack.EMPTY;
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) { return saveWithoutMetadata(reg); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
