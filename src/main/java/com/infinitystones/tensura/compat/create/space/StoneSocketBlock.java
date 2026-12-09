package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.skill.Stone;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * Stone Socket: seat a real stone here (taken out of the gauntlet) and every machine of that stone's line within
 * {@link SocketIndex#RANGE} blocks runs with no rotation and no dust. The trade: while it sits here nobody carries it.
 */
public class StoneSocketBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 4, 15), Block.box(4, 4, 4, 12, 12, 12), Block.box(2, 12, 2, 14, 14, 14));

    public StoneSocketBlock(Properties p) { super(p); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StoneSocketBlockEntity(pos, state); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof StoneSocketBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Stone kind = Stone.carrierOf(held);
        if (kind == null || !be.stone().isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            be.seat(held.split(1), player.getUUID());
            level.playSound(null, pos, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.0F, 0.7F);
            level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.3F);
            player.displayClientMessage(Component.translatable("infinity.socket.seated", Component.translatable("infinity.stone." + kind.key)).withStyle(ChatFormatting.AQUA), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof StoneSocketBlockEntity be) || be.stone().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (!mayTake(be, player)) {
                player.displayClientMessage(Component.translatable("infinity.socket.not_owner").withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            ItemStack s = be.take();
            if (!player.getInventory().add(s)) player.drop(s, false);
            level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8F, 1.2F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static boolean mayTake(StoneSocketBlockEntity be, Player p) {
        return be.owner() == null || be.owner().equals(p.getUUID()) || p.hasPermissions(2);
    }

    /** Only the owner (or an operator) can break a socket that holds a stone. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof StoneSocketBlockEntity be && !be.stone().isEmpty() && !mayTake(be, player)) return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StoneSocketBlockEntity be && !be.stone().isEmpty())
            Block.popResource(level, pos, be.take()); // the one real stone is never destroyed with the block
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (!(level.getBlockEntity(pos) instanceof StoneSocketBlockEntity be) || be.kind() == null) return;
        int c = be.kind().color();
        var dust = new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F), 1.0F);
        double a = r.nextDouble() * Math.PI * 2;
        level.addParticle(dust, pos.getX() + 0.5 + Math.cos(a) * 0.6, pos.getY() + 1.1 + r.nextDouble() * 0.6, pos.getZ() + 0.5 + Math.sin(a) * 0.6, 0, 0.02, 0);
    }
}
