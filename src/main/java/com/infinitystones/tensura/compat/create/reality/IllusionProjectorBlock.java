package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Illusion Projector block: faces away from the placer; the owner right-clicks a block to set the look, Aether to fuel it. */
public class IllusionProjectorBlock extends HorizontalDirectionalBlock implements IBE<IllusionProjectorBlockEntity> {
    public static final MapCodec<IllusionProjectorBlock> CODEC = simpleCodec(IllusionProjectorBlock::new);

    public IllusionProjectorBlock(Properties p) { super(p); }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player p) withBlockEntityDo(level, pos, be -> { be.owner = p.getUUID(); be.setChanged(); });
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof IllusionProjectorBlockEntity be) || held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (held.is(CreateItems.AETHER_DUST.get())) {
            if (!level.isClientSide) { be.addAether(held); level.playSound(null, pos, RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.5F, 1.2F); }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(held.getItem() instanceof BlockItem bi) || bi.getBlock().defaultBlockState().getRenderShape() != RenderShape.MODEL) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            if (be.owner != null && !be.owner.equals(player.getUUID()) && !player.hasPermissions(2)) {
                player.displayClientMessage(Component.translatable("infinity.machine.not_owner"), true);
                return ItemInteractionResult.FAIL;
            }
            be.look.setFilter(held.copyWithCount(1));   // shows in the Create filter slot and sets the look
            level.playSound(null, pos, RealitySounds.ILLUSION_SHIFT.get(), SoundSource.BLOCKS, 0.6F, 1F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<IllusionProjectorBlockEntity> getBlockEntityClass() { return IllusionProjectorBlockEntity.class; }
    @Override public BlockEntityType<? extends IllusionProjectorBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.ILLUSION_PROJECTOR.get(); }
}
