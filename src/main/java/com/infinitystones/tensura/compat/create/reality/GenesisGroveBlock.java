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

/** Genesis Grove block: driven from below; remembers who placed it; right-click Aether Dust in. */
public class GenesisGroveBlock extends KineticBlock implements IBE<GenesisGroveBlockEntity> {
    public GenesisGroveBlock(Properties p) { super(p); }

    @Override public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    @Override public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) { return face == Direction.DOWN; }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player p) withBlockEntityDo(level, pos, be -> be.setOwner(p.getUUID(), p.getGameProfile().getName()));
        var picks = GenesisGroveItem.targets(stack).stream().filter(t -> t.closerThan(pos, GenesisGroveItem.RANGE)).toList();
        if (!picks.isEmpty()) withBlockEntityDo(level, pos, be -> be.setTargets(picks));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!held.is(CreateItems.AETHER_DUST.get()) || !(level.getBlockEntity(pos) instanceof GenesisGroveBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) { be.addAether(held); level.playSound(null, pos, RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.5F, 1.2F); }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
            be.harvest().forEach(h -> Block.popResource(level, pos, h.copy()));
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<GenesisGroveBlockEntity> getBlockEntityClass() { return GenesisGroveBlockEntity.class; }
    @Override public BlockEntityType<? extends GenesisGroveBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.GENESIS_GROVE.get(); }
}
