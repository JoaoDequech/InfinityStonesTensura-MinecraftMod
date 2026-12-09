package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Create item vault with no stack limit per slot and the Space skin. A block that still holds items cannot be broken
 *  (an endless vault spilling a million items would freeze the server). */
public class SpaceVaultBlock extends ItemVaultBlock {
    public SpaceVaultBlock(Properties p) {
        super(p);
        BlockState d = defaultBlockState();
        for (var prop : new net.minecraft.world.level.block.state.properties.BooleanProperty[]{SpaceStorage.NORTH, SpaceStorage.SOUTH,
                SpaceStorage.EAST, SpaceStorage.WEST, SpaceStorage.UP, SpaceStorage.DOWN}) d = d.setValue(prop, true);
        registerDefaultState(d);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(SpaceStorage.NORTH, SpaceStorage.SOUTH, SpaceStorage.EAST, SpaceStorage.WEST, SpaceStorage.UP, SpaceStorage.DOWN);
    }

    @Override
    public BlockEntityType<? extends ItemVaultBlockEntity> getBlockEntityType() {
        return CreateMachineBlockEntities.SPACE_VAULT.get();
    }

    @Override
    public void onRemove(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState next, boolean moving) {
        // shortcut: removal that skips the lock (creative, commands) drops at most 64 stacks per slot and voids the rest, so it can't flood the world
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof SpaceVaultBlockEntity be) {
            var inv = be.getInventoryOfBlock();
            for (int i = 0; i < inv.getSlots(); i++) {
                var s = inv.getStackInSlot(i);
                int cap = s.getMaxStackSize() * 64;
                if (s.getCount() > cap) inv.setStackInSlot(i, s.copyWithCount(cap));
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SpaceVaultBlockEntity be && !be.isEmptyBlock()) {
            if (player.level().isClientSide && player.tickCount % 20 == 0)
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("infinity.space_vault.locked"), true);
            return 0f;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public void setPlacedBy(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, BlockState state,
                            net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof net.minecraft.world.entity.player.Player pl && level.getBlockEntity(pos) instanceof SpaceVaultBlockEntity be) be.owner = pl.getUUID();
    }
}
