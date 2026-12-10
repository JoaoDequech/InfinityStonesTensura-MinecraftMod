package com.infinitystones.tensura.compat.create.reality;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.ArrayList;
import java.util.List;

/**
 * Genesis Grove item: like Create's mechanical arm, right-click inventories (chest, barrel, vaults...) before placing it
 * to pick where the harvest goes (red outline while held, up to {@link #MAX}); right-click again to unpick.
 * Clicking anything else places the grove, which keeps the picks within {@link #RANGE} blocks.
 */
public class GenesisGroveItem extends BlockItem {
    public static final int MAX = 4, RANGE = 16;
    static final String KEY = "GroveTargets";

    public GenesisGroveItem(Block block, Properties props) { super(block, props); }

    public static List<BlockPos> targets(ItemStack st) {
        List<BlockPos> out = new ArrayList<>();
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        if (cd != null) for (long l : cd.copyTag().getLongArray(KEY)) out.add(BlockPos.of(l));
        return out;
    }

    private static void save(ItemStack st, List<BlockPos> list) {
        CompoundTag t = st.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (list.isEmpty()) t.remove(KEY); else t.putLongArray(KEY, list.stream().mapToLong(BlockPos::asLong).toArray());
        if (t.isEmpty()) st.remove(DataComponents.CUSTOM_DATA); else st.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    @Override
    public void appendHoverText(ItemStack st, TooltipContext ctx, List<Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        tip.add(Component.translatable("infinity.genesis_grove.hint_pick").withStyle(ChatFormatting.DARK_GRAY));
        int n = targets(st).size();
        if (n > 0) tip.add(Component.translatable("infinity.genesis_grove.picked", n, MAX).withStyle(ChatFormatting.RED));
    }

    /** Runs before the clicked block's own use (a chest would open first), like Create's mechanical arm. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        var level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (ctx.getPlayer() != null && !ctx.getPlayer().isShiftKeyDown() && level.getBlockEntity(pos) != null
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, ctx.getClickedFace()) != null) {
            if (!level.isClientSide) {
                ItemStack st = ctx.getItemInHand();
                List<BlockPos> list = targets(st);
                boolean removed = list.remove(pos);
                if (!removed) {
                    if (list.size() >= MAX) { ctx.getPlayer().displayClientMessage(Component.translatable("infinity.genesis_grove.targets_full", MAX).withStyle(ChatFormatting.RED), true); return InteractionResult.FAIL; }
                    list.add(pos.immutable());
                }
                save(st, list);
                ctx.getPlayer().displayClientMessage(Component.translatable(removed ? "infinity.genesis_grove.target_removed" : "infinity.genesis_grove.target_added",
                        level.getBlockState(pos).getBlock().getName()).withStyle(removed ? ChatFormatting.GRAY : ChatFormatting.RED), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;    // anything else: normal use, which places the grove (sneak places it against an inventory)
    }
}
