package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Biome Painter block: driven from below; the placer owns it; right-click a palette block to pick the biome, Aether to fuel. */
public class BiomePainterBlock extends KineticBlock implements IBE<BiomePainterBlockEntity> {
    public BiomePainterBlock(Properties p) { super(p); }

    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) { return face == Direction.DOWN; }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player p) withBlockEntityDo(level, pos, be -> be.setOwner(p.getUUID(), p.getGameProfile().getName()));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BiomePainterBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        String pick = BiomePainterBlockEntity.PALETTE.get(held.getItem());
        if (pick != null) {
            if (!level.isClientSide) {
                if (!be.isOwner(player)) { player.displayClientMessage(net.minecraft.network.chat.Component.translatable("infinity.machine.not_owner"), true); return ItemInteractionResult.FAIL; }
                be.palette.setFilter(held.copyWithCount(1));                 // same as clicking the filter slot
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("biome.minecraft." + pick).withStyle(net.minecraft.ChatFormatting.GOLD), true);
                level.playSound(null, pos, RealitySounds.PAINTER_STROKE.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!held.is(CreateItems.AETHER_DUST.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) { be.addAether(held); level.playSound(null, pos, RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.5F, 1.2F); }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<BiomePainterBlockEntity> getBlockEntityClass() { return BiomePainterBlockEntity.class; }
    @Override public BlockEntityType<? extends BiomePainterBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.BIOME_PAINTER.get(); }
}
