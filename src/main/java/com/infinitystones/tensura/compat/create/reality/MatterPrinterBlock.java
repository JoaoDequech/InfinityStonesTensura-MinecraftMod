package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Matter Printer block: driven from below; right-click a block to scan it, matter/Aether to load; empty hand takes the prints (sneak: the scan). */
public class MatterPrinterBlock extends KineticBlock implements IBE<MatterPrinterBlockEntity> {
    public MatterPrinterBlock(Properties p) { super(p); }

    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) { return face == Direction.DOWN; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MatterPrinterBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        boolean wasEmpty = be.template().isEmpty();
        ItemStack left = be.insert(held.copy());
        if (left.getCount() == held.getCount()) {
            if (wasEmpty && held.getItem() instanceof net.minecraft.world.item.BlockItem)
                player.displayClientMessage(Component.translatable("infinity.matter_printer.refused"), true);
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!player.isCreative()) player.setItemInHand(hand, left);
        level.playSound(null, pos, wasEmpty && !be.template().isEmpty() ? RealitySounds.PRINTER_SCAN.get() : RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.6F, 1.1F);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MatterPrinterBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack got = player.isShiftKeyDown() ? be.takeTemplate() : be.takeOutput();
        if (!got.isEmpty()) player.getInventory().placeItemBackInInventory(got);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> be.contents().forEach(s -> { if (!s.isEmpty()) Block.popResource(level, pos, s); }));
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<MatterPrinterBlockEntity> getBlockEntityClass() { return MatterPrinterBlockEntity.class; }
    @Override public BlockEntityType<? extends MatterPrinterBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.MATTER_PRINTER.get(); }
}
