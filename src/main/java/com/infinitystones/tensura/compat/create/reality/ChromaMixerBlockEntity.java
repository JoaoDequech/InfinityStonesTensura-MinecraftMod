package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.DustFluid;
import com.infinitystones.tensura.compat.create.space.DustTank;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Chroma Mixer: recolours a whole stack of anything dyeable for one dye and one Aether Dust. The colour is swapped in
 * the item's id (white_wool -> red_wool, also for mods that name their colours the vanilla way); plain glass, panes,
 * terracotta, candles and shulker boxes take the colour too. Data on the item (shulker contents, names) is kept.
 * Needs 32 RPM from above (a whisk), or a seated Reality Stone nearby.
 */
public class ChromaMixerBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 32, WORK = 100, AETHER_MAX = 64;
    /** Colour names, longest first so light_blue wins over blue. */
    private static final String[] NAMES = Arrays.stream(DyeColor.values()).map(DyeColor::getName)
            .sorted(Comparator.comparingInt(String::length).reversed()).toArray(String[]::new);
    private static final String[][] PLAIN = {{"glass", "%s_stained_glass"}, {"glass_pane", "%s_stained_glass_pane"},
            {"terracotta", "%s_terracotta"}, {"candle", "%s_candle"}, {"shulker_box", "%s_shulker_box"}};

    private ItemStack input = ItemStack.EMPTY, dye = ItemStack.EMPTY, output = ItemStack.EMPTY;
    private int progress, aether;
    private boolean socket;

    public ChromaMixerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** The same stack in the dye's colour, or empty when it has no coloured version (or already is that colour). */
    public static ItemStack recolour(ItemStack st, DyeColor colour) {
        if (st.isEmpty() || colour == null) return ItemStack.EMPTY;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
        String path = id.getPath(), target = null;
        for (String n : NAMES) {
            if (path.startsWith(n + "_")) { target = colour.getName() + path.substring(n.length()); break; }
            if (path.endsWith("_" + n)) { target = path.substring(0, path.length() - n.length()) + colour.getName(); break; }
            int i = path.indexOf("_" + n + "_");
            if (i >= 0) { target = path.substring(0, i + 1) + colour.getName() + path.substring(i + 1 + n.length()); break; }
        }
        if (target == null && id.getNamespace().equals("minecraft"))
            for (String[] p : PLAIN) if (path.equals(p[0])) target = p[1].formatted(colour.getName());
        if (target == null || target.equals(path)) return ItemStack.EMPTY;
        ResourceLocation to = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), target);
        if (!BuiltInRegistries.ITEM.containsKey(to)) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.get(to);
        return new ItemStack(item.builtInRegistryHolder(), st.getCount(), st.getComponentsPatch());
    }

    public static DyeColor colourOf(ItemStack d) { return d.getItem() instanceof DyeItem di ? di.getDyeColor() : null; }

    public ItemStack input() { return input; }
    public ItemStack output() { return output; }
    public ItemStack dye() { return dye; }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }
    public boolean running() { return !input.isEmpty() && output.isEmpty() && rpm() >= MIN_RPM && !recolour(input, colourOf(dye)).isEmpty() && (socket || aether > 0); }
    public float phase(float pt) { return running() ? Math.min(1F, (progress + step() * pt) / WORK) : -1; }
    private float rpm() { return socket ? 128 : Math.abs(getSpeed()); }
    private int step() { return Math.max(1, (int) (rpm() / 16)); }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 6;
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (level.isClientSide) { if (running()) progress += step(); else progress = 0; return; }
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        if (!running()) { if (progress != 0) { progress = 0; sendData(); } return; }
        if (progress == 0) sendData();
        progress += step();
        if (progress < WORK) return;
        output = recolour(input, colourOf(dye));
        input = ItemStack.EMPTY;
        dye.shrink(1);
        if (!socket) aether--;
        progress = 0;
        if (level instanceof ServerLevel sl) {
            sl.playSound(null, worldPosition, RealitySounds.CHROMA_DONE.get(), SoundSource.BLOCKS, 0.7F, 0.95F + sl.random.nextFloat() * 0.1F);
            sl.sendParticles(UncrafterBlockEntity.CRIMSON, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, 16, 0.3, 0.1, 0.3, 0.02);
        }
        setChanged(); sendData();
    }

    boolean accepts(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get()) || colourOf(st) != null) return true;
        for (DyeColor c : DyeColor.values()) if (!recolour(st, c).isEmpty()) return true;
        return false;
    }

    /** Hand use: Aether to the tank, dyes to the dye slot, dyeable things to the vat. */
    void insert(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) { int n = Math.min(st.getCount(), AETHER_MAX - aether); aether += n; st.shrink(n); }
        else if (colourOf(st) != null) dye = merge(dye, st);
        else if (output.isEmpty()) input = merge(input, st);
        setChanged(); sendData();
    }

    private static ItemStack merge(ItemStack into, ItemStack st) {
        if (into.isEmpty()) return st.split(st.getCount());
        if (ItemStack.isSameItemSameComponents(into, st)) { int n = Math.min(st.getCount(), into.getMaxStackSize() - into.getCount()); into.grow(n); st.shrink(n); }
        return into;
    }

    /** Empty hand: the recoloured stack first, then the input, then the dye. */
    ItemStack take() {
        ItemStack s;
        if (!output.isEmpty()) { s = output; output = ItemStack.EMPTY; }
        else if (!input.isEmpty()) { s = input; input = ItemStack.EMPTY; }
        else { s = dye; dye = ItemStack.EMPTY; }
        progress = 0; setChanged(); sendData();
        return s;
    }

    List<ItemStack> contents() { return List.of(input, dye, output); }

    public final DustTank tank = new DustTank(() -> aether, v -> { aether = Math.max(0, Math.min(AETHER_MAX, v)); setChanged(); sendData(); },
            AETHER_MAX, true, false, () -> DustFluid.AETHER_SOURCE.get());

    /** Slot 0 input, 1 dye, 2 output (extract only), 3 Aether (insert only). */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 4; }
        @Override public ItemStack getStackInSlot(int s) { return switch (s) { case 0 -> input; case 1 -> dye; case 2 -> output; default -> aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether); }; }
        @Override public int getSlotLimit(int s) { return 64; }
        @Override public boolean isItemValid(int s, ItemStack st) {
            return s == 0 ? colourOf(st) == null && !st.is(CreateItems.AETHER_DUST.get()) && accepts(st) : s == 1 ? colourOf(st) != null : s == 3 && st.is(CreateItems.AETHER_DUST.get());
        }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) {
            if (st.is(CreateItems.AETHER_DUST.get())) {
                int n = Math.min(st.getCount(), AETHER_MAX - aether);
                if (n <= 0) return st;
                if (!sim) { aether += n; setChanged(); sendData(); }
                return st.copyWithCount(st.getCount() - n);
            }
            boolean isDye = colourOf(st) != null;
            ItemStack slot = isDye ? dye : input;
            if (!isDye && (!output.isEmpty() || !accepts(st))) return st;
            if (!slot.isEmpty() && !ItemStack.isSameItemSameComponents(slot, st)) return st;
            int n = Math.min(st.getCount(), st.getMaxStackSize() - slot.getCount());
            if (n <= 0) return st;
            if (!sim) {
                if (slot.isEmpty()) { if (isDye) dye = st.copyWithCount(n); else input = st.copyWithCount(n); } else slot.grow(n);
                setChanged(); sendData();
            }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int s, int n, boolean sim) {
            if (s != 2 || output.isEmpty() || n <= 0) return ItemStack.EMPTY;
            int k = Math.min(n, output.getCount());
            ItemStack r = output.copyWithCount(k);
            if (!sim) { output.shrink(k); setChanged(); sendData(); }
            return r;
        }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.chroma_mixer")).withStyle(ChatFormatting.RED));
        DyeColor c = colourOf(dye);
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.chroma_mixer.goggles.dye", c == null ? Component.literal("-") : dye.getHoverName(), dye.getCount())).withStyle(ChatFormatting.GRAY));
        if (!input.isEmpty() && c != null && recolour(input, c).isEmpty())
            tooltip.add(Component.literal("    ").append(Component.translatable("infinity.chroma_mixer.goggles.cannot")).withStyle(ChatFormatting.DARK_RED));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (!input.isEmpty()) tag.put("Input", input.save(reg));
        if (!dye.isEmpty()) tag.put("Dye", dye.save(reg));
        if (!output.isEmpty()) tag.put("Output", output.save(reg));
        tag.putInt("Progress", progress); tag.putInt("Aether", aether); tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        input = tag.contains("Input") ? ItemStack.parseOptional(reg, tag.getCompound("Input")) : ItemStack.EMPTY;
        dye = tag.contains("Dye") ? ItemStack.parseOptional(reg, tag.getCompound("Dye")) : ItemStack.EMPTY;
        output = tag.contains("Output") ? ItemStack.parseOptional(reg, tag.getCompound("Output")) : ItemStack.EMPTY;
        progress = tag.getInt("Progress"); aether = tag.getInt("Aether"); socket = tag.getBoolean("Socket");
    }
}
