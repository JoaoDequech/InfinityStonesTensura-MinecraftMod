package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlock;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Reality Fan block: a Create fan; right-click a catalyst or Aether Dust in, sneak with an empty hand takes the catalyst out. */
public class RealityFanBlock extends EncasedFanBlock {
    public RealityFanBlock(Properties p) { super(p); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof RealityFanBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!held.is(CreateItems.AETHER_DUST.get()) && !RealityFanBlockEntity.isCatalyst(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            boolean dust = held.is(CreateItems.AETHER_DUST.get());
            ItemStack back = be.insert(held);
            if (!back.isEmpty() && !player.getInventory().add(back)) player.drop(back, false);
            level.playSound(null, pos, dust ? RealitySounds.DISTILLER_FEED.get() : RealitySounds.FAN_CATALYST.get(), SoundSource.BLOCKS, 0.6F, 1.0F + level.random.nextFloat() * 0.15F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof RealityFanBlockEntity be) || be.catalyst().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            ItemStack out = be.takeCatalyst();
            if (!player.getInventory().add(out)) player.drop(out, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof RealityFanBlockEntity be) {
            Block.popResource(level, pos, be.takeCatalyst());
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public BlockEntityType<? extends EncasedFanBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.REALITY_FAN.get(); }
}
