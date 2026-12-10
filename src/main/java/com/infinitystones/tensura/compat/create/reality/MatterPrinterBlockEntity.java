package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.config.ServerRules;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * Matter Printer: scans one plain block (no stored data, no block entity, not in {@code infinity:printer_blacklist},
 * not epic) and prints copies of it out of neutral matter ({@code infinity:neutral_matter}: cobblestone, dirt,
 * netherrack...) and Aether. 1 matter per print; Aether by rarity: common 1 per 8 prints, uncommon 1, rare 4.
 * 64 RPM from below; a seated Reality Stone nearby pays the Aether.
 */
public class MatterPrinterBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final TagKey<Item> NEUTRAL = TagKey.create(Registries.ITEM, InfinityStones.id("neutral_matter"));
    public static final TagKey<Item> BLACKLIST = TagKey.create(Registries.ITEM, InfinityStones.id("printer_blacklist"));
    public static final int MIN_RPM = 64, AETHER_MAX = 64, TIME = 60;
    private ItemStack template = ItemStack.EMPTY, matter = ItemStack.EMPTY, output = ItemStack.EMPTY;
    private int aether, progress, credit;        // credit: prints already paid for (common blocks pay 1 Aether per 8)
    private boolean socket;

    public MatterPrinterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** Can this stack be scanned at all? */
    public static boolean printable(ItemStack st) {
        return st.getItem() instanceof BlockItem bi && !(bi.getBlock() instanceof EntityBlock) && st.getComponentsPatch().isEmpty()
                && !st.is(BLACKLIST) && st.getRarity() != Rarity.EPIC;
    }

    private int aetherCost() { Rarity r = template.getRarity(); return r == Rarity.RARE ? 4 : r == Rarity.UNCOMMON ? 1 : 0; }

    public ItemStack template() { return template; }
    public ItemStack output() { return output; }
    public int aether() { return aether; }
    private float rpm() { return socket ? 128 : Math.abs(getSpeed()); }
    private boolean paid() { return socket || credit > 0 || (aetherCost() == 0 ? aether > 0 : aether >= aetherCost()); }
    public boolean running() {
        return !template.isEmpty() && !matter.isEmpty() && rpm() >= MIN_RPM && paid()
                && (output.isEmpty() || (ItemStack.isSameItemSameComponents(output, template) && output.getCount() < output.getMaxStackSize()));
    }
    /** 0..1 how far the current print is, -1 idle (client predicts between syncs). */
    public float phase(float pt) { return running() ? Math.min(1F, (progress + step() * pt) / TIME) : -1; }
    private int step() { return Math.max(1, (int) (rpm() / MIN_RPM)); }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 24;
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        boolean run = running() && (level.isClientSide || ServerRules.matterPrinter());
        if (level.isClientSide) { progress = run ? Math.min(TIME, progress + step()) : 0; return; }
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        if (!run) { if (progress != 0) { progress = 0; sendData(); } return; }
        if (progress == 0) sendData();
        progress += step();
        if (progress < TIME) return;
        progress = 0;
        if (!socket && credit <= 0) {
            int c = aetherCost();
            if (c == 0) { aether--; credit = 8; } else aether -= c;
        }
        if (credit > 0) credit--;
        matter.shrink(1);
        if (output.isEmpty()) output = template.copyWithCount(1); else output.grow(1);
        var sl = (ServerLevel) level;
        sl.playSound(null, worldPosition, RealitySounds.PRINTER_DONE.get(), SoundSource.BLOCKS, 0.6F, 0.95F + sl.random.nextFloat() * 0.1F);
        sl.sendParticles(UncrafterBlockEntity.CRIMSON, worldPosition.getX() + 0.5, worldPosition.getY() + 0.75, worldPosition.getZ() + 0.5, 12, 0.2, 0.15, 0.2, 0.03);
        setChanged(); sendData();
    }

    /** Hand interactions (block): returns the leftover of what the player held. */
    ItemStack insert(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) return handler.insertItem(3, st, false);
        if (st.is(NEUTRAL)) return handler.insertItem(1, st, false);
        if (template.isEmpty() && printable(st)) { template = st.copyWithCount(1); setChanged(); sendData(); return st.copyWithCount(st.getCount() - 1); }
        return st;
    }

    ItemStack takeTemplate() { ItemStack t = template; template = ItemStack.EMPTY; progress = 0; setChanged(); sendData(); return t; }
    ItemStack takeOutput() { ItemStack o = output; output = ItemStack.EMPTY; setChanged(); sendData(); return o; }
    List<ItemStack> contents() {
        List<ItemStack> l = new java.util.ArrayList<>(List.of(template, matter, output));
        if (aether > 0) l.add(new ItemStack(CreateItems.AETHER_DUST.get(), aether));
        return l;
    }

    /** Slots: 0 template (insert one printable block when empty), 1 neutral matter, 2 output (extract only), 3 Aether Dust. */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 4; }
        @Override public ItemStack getStackInSlot(int s) {
            return switch (s) { case 0 -> template; case 1 -> matter; case 2 -> output;
                default -> aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether); };
        }
        @Override public int getSlotLimit(int s) { return s == 0 ? 1 : 64; }
        @Override public boolean isItemValid(int s, ItemStack st) {
            return switch (s) { case 0 -> template.isEmpty() && printable(st); case 1 -> st.is(NEUTRAL); case 3 -> st.is(CreateItems.AETHER_DUST.get()); default -> false; };
        }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) {
            if (st.isEmpty() || !isItemValid(s, st)) return st;
            if (s == 0) { if (!sim) { template = st.copyWithCount(1); setChanged(); sendData(); } return st.copyWithCount(st.getCount() - 1); }
            if (s == 3) {
                int n = Math.min(st.getCount(), AETHER_MAX - aether);
                if (n <= 0) return st;
                if (!sim) { aether += n; setChanged(); sendData(); }
                return st.copyWithCount(st.getCount() - n);
            }
            if (!matter.isEmpty() && !ItemStack.isSameItemSameComponents(matter, st)) return st;
            int n = Math.min(st.getCount(), 64 - matter.getCount());
            if (n <= 0) return st;
            if (!sim) { if (matter.isEmpty()) matter = st.copyWithCount(n); else matter.grow(n); setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int s, int n, boolean sim) {
            if (s != 2 || output.isEmpty()) return ItemStack.EMPTY;
            ItemStack out = output.copyWithCount(Math.min(n, output.getCount()));
            if (!sim) { output.shrink(out.getCount()); setChanged(); sendData(); }
            return out;
        }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.matter_printer")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(template.isEmpty() ? Component.translatable("infinity.matter_printer.empty") : template.getHoverName()).withStyle(ChatFormatting.GOLD));
        if (template.isEmpty()) {
            tooltip.add(Component.literal("    ").append(Component.translatable("infinity.matter_printer.hint_scan")).withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.literal("    ").append(Component.translatable("infinity.matter_printer.hint_take")).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (!matter.isEmpty()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.matter_printer.matter", matter.getCount())).withStyle(ChatFormatting.GRAY));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (!template.isEmpty()) tag.put("Template", template.save(reg));
        if (!matter.isEmpty()) tag.put("Matter", matter.save(reg));
        if (!output.isEmpty()) tag.put("Output", output.save(reg));
        tag.putInt("Aether", aether); tag.putInt("Progress", progress); tag.putInt("Credit", credit); tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        template = ItemStack.parseOptional(reg, tag.getCompound("Template"));
        matter = ItemStack.parseOptional(reg, tag.getCompound("Matter"));
        output = ItemStack.parseOptional(reg, tag.getCompound("Output"));
        aether = tag.getInt("Aether"); progress = tag.getInt("Progress"); credit = tag.getInt("Credit"); socket = tag.getBoolean("Socket");
    }
}
