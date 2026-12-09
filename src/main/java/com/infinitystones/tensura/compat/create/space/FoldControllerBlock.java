package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Fold Ring controller block. Faces where the portal looks; takes its shaft through the front/back. */
public class FoldControllerBlock extends HorizontalKineticBlock implements IBE<FoldControllerBlockEntity> {
    public FoldControllerBlock(Properties p) { super(p); }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(HORIZONTAL_FACING).getAxis(); }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player p) withBlockEntityDo(level, pos, be -> be.owner(p.getUUID()));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.is(CreateItems.VOID_DUST.get())) {
            if (!level.isClientSide) withBlockEntityDo(level, pos, be -> be.dust.fill(held));
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!held.is(CreateItems.FOLD_CARD.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        CompoundTag card = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String here = level.dimension().location().toString();
        if (!card.contains("Dim")) {
            card.putString("Dim", here); card.putLong("Pos", pos.asLong());
            held.set(DataComponents.CUSTOM_DATA, CustomData.of(card));
            player.displayClientMessage(Component.translatable("infinity.fold.card.saved", pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA), true);
            level.playSound(null, pos, SoundEvents.ENDER_EYE_LAUNCH, SoundSource.BLOCKS, 0.7F, 1.4F);
            return ItemInteractionResult.SUCCESS;
        }
        BlockPos other = BlockPos.of(card.getLong("Pos"));
        ResourceLocation od = ResourceLocation.tryParse(card.getString("Dim"));
        held.remove(DataComponents.CUSTOM_DATA);
        if (od == null || other.equals(pos) && od.toString().equals(here)) return ItemInteractionResult.SUCCESS;
        ResourceKey<Level> otherDim = ResourceKey.create(Registries.DIMENSION, od);
        ServerLevel ol = ((ServerLevel) level).getServer().getLevel(otherDim);
        if (ol == null || !(ol.getBlockEntity(other) instanceof FoldControllerBlockEntity far)) {
            player.displayClientMessage(Component.translatable("infinity.fold.card.lost").withStyle(ChatFormatting.RED), true);
            return ItemInteractionResult.SUCCESS;
        }
        withBlockEntityDo(level, pos, be -> be.link(otherDim, other));
        far.link(level.dimension(), pos);
        player.displayClientMessage(Component.translatable("infinity.fold.card.linked", other.getX(), other.getY(), other.getZ()).withStyle(ChatFormatting.AQUA), true);
        level.playSound(null, pos, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.0F, 1.2F);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) withBlockEntityDo(level, pos, be -> player.displayClientMessage(be.status().copy().withStyle(ChatFormatting.AQUA), true));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            int n = be.dust.amount();
            while (n > 0) { int k = Math.min(64, n); Block.popResource(level, pos, new ItemStack(CreateItems.VOID_DUST.get(), k)); n -= k; }
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<FoldControllerBlockEntity> getBlockEntityClass() { return FoldControllerBlockEntity.class; }
    @Override public BlockEntityType<? extends FoldControllerBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.FOLD_CONTROLLER.get(); }
}
