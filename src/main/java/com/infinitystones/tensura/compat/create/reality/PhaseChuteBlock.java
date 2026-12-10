package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Phase Chute block: faces away from the player who places it (into the wall); right-click to feed Aether or drop items in. */
public class PhaseChuteBlock extends DirectionalBlock implements IBE<PhaseChuteBlockEntity> {
    public static final com.mojang.serialization.MapCodec<PhaseChuteBlock> CODEC = simpleCodec(PhaseChuteBlock::new);

    public PhaseChuteBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)); }

    @Override protected com.mojang.serialization.MapCodec<? extends DirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return defaultBlockState().setValue(FACING, ctx.getNearestLookingDirection()); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty() || !(level.getBlockEntity(pos) instanceof PhaseChuteBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            if (held.is(CreateItems.AETHER_DUST.get())) be.addAether(held);
            else { ItemStack rest = be.handler.insertItem(0, held, false); held.setCount(rest.getCount()); }
            level.playSound(null, pos, RealitySounds.DISTILLER_FEED.get(), SoundSource.BLOCKS, 0.4F, 1.3F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) withBlockEntityDo(level, pos, be -> {
            Block.popResource(level, pos, be.buffer().copy());
            if (be.aether() > 0) Block.popResource(level, pos, new ItemStack(CreateItems.AETHER_DUST.get(), be.aether()));
        });
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override public Class<PhaseChuteBlockEntity> getBlockEntityClass() { return PhaseChuteBlockEntity.class; }
    @Override public BlockEntityType<? extends PhaseChuteBlockEntity> getBlockEntityType() { return CreateMachineBlockEntities.PHASE_CHUTE.get(); }
}
