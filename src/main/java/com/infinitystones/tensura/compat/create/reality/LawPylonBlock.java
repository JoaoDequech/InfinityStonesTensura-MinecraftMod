package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Law Pylon block: the placer owns it; empty hand opens the panel (owner or operator only); Aether Dust feeds it. */
public class LawPylonBlock extends Block implements IBE<LawPylonBlockEntity> {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public LawPylonBlock(Properties p) { super(p); }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player p) withBlockEntityDo(level, pos, be -> be.setOwner(p.getUUID(), p.getGameProfile().getName()));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!held.is(CreateItems.AETHER_DUST.get()) || !(level.getBlockEntity(pos) instanceof LawPylonBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) { be.addAether(held); level.playSound(null, pos, RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.5F, 1.2F); }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof LawPylonBlockEntity be)) return InteractionResult.PASS;
        if (!be.canEdit(player)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("infinity.machine.not_owner"), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) com.infinitystones.tensura.compat.create.client.LawPylonScreen.open(be);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<LawPylonBlockEntity> getBlockEntityClass() { return LawPylonBlockEntity.class; }
    @Override public BlockEntityType<? extends LawPylonBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.LAW_PYLON.get(); }
}
