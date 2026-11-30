package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.registry.ModItems;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Stellar Crucible: a Create kinetic machine that uses an Infinity Stone as a fusion catalyst.
 * Consumes rotation to process items via stellar fusion recipes. The block itself only handles
 * placement, shaft connectivity and state properties; all processing logic lives in the BE.
 */
public class StellarCrucibleBlock extends KineticBlock implements ICogWheel, IBE<StellarCrucibleBlockEntity> {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty OVERLOADED = BooleanProperty.create("overloaded");

    public StellarCrucibleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVE, false)
                .setValue(OVERLOADED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, ACTIVE, OVERLOADED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        // Accept shafts on all four horizontal sides (perpendicular to facing axis)
        return face.getAxis() != Direction.Axis.Y;
    }

    @Override
    public Class<StellarCrucibleBlockEntity> getBlockEntityClass() {
        return StellarCrucibleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends StellarCrucibleBlockEntity> getBlockEntityType() {
        return CreateMachineBlockEntities.STELLAR_CRUCIBLE.get();
    }

    /**
     * Right-click with empty hand: extract item from output slot first, then input, then gem.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        StellarCrucibleBlockEntity be = getBlockEntity(level, pos);
        if (be == null) return InteractionResult.PASS;
        var inv = be.getInventory();
        for (int slot : new int[]{StellarCrucibleBlockEntity.SLOT_OUTPUT, StellarCrucibleBlockEntity.SLOT_INPUT, StellarCrucibleBlockEntity.SLOT_GEM}) {
            ItemStack stack = inv.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                ItemStack extracted = inv.extractItem(slot, stack.getCount(), false);
                if (!extracted.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(extracted);
                    be.notifyUpdate();
                    return InteractionResult.CONSUME;
                }
            }
        }
        return InteractionResult.PASS;
    }

    /**
     * Right-click with item: insert into gem slot if it's an Infinity Stone, otherwise into input slot.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide || stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        StellarCrucibleBlockEntity be = getBlockEntity(level, pos);
        if (be == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var inv = be.getInventory();
        Item item = stack.getItem();
        boolean isGem = item == ModItems.POWER_STONE.get()
                || item == ModItems.TIME_STONE.get()
                || item == ModItems.SPACE_STONE.get()
                || item == ModItems.REALITY_STONE.get()
                || item == ModItems.SOUL_STONE.get()
                || item == ModItems.MIND_STONE.get();

        int targetSlot = isGem ? StellarCrucibleBlockEntity.SLOT_GEM : StellarCrucibleBlockEntity.SLOT_INPUT;
        ItemStack existing = inv.getStackInSlot(targetSlot);

        if (existing.isEmpty()) {
            ItemStack toInsert = stack.copy();
            toInsert.setCount(1);
            inv.setStackInSlot(targetSlot, toInsert);
            stack.shrink(1);
            be.notifyUpdate();
            return ItemInteractionResult.CONSUME;
        } else if (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize()) {
            existing.grow(1);
            stack.shrink(1);
            be.notifyUpdate();
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}