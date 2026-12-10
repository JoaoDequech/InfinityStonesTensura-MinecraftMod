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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.Optional;

/**
 * Transmuter: an Aether vat that rewrites worthless matter into useful matter by {@link TransmutingRecipe}s. A heavy
 * machine: 64 RPM from below and 16 stress units, or a seated Reality Stone nearby (which also pays the Aether).
 * The client mirrors the job (input, result, progress) to draw the item dissolving into ribbons and re-forming.
 */
public class TransmuterBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 64, AETHER_MAX = 64;
    private ItemStack input = ItemStack.EMPTY, output = ItemStack.EMPTY, shownResult = ItemStack.EMPTY;
    private int progress, time = 200, aether;
    private boolean socket;

    public TransmuterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    public ItemStack input() { return input; }
    public ItemStack output() { return output; }
    public ItemStack shownResult() { return shownResult; }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }
    private float rpm() { return socket ? 128 : Math.abs(getSpeed()); }
    private int step() { return Math.max(1, (int) (rpm() / 32)); }

    private Optional<RecipeHolder<TransmutingRecipe>> recipe() {
        if (level == null || input.isEmpty()) return Optional.empty();
        return level.getRecipeManager().getRecipeFor(TransmutingRecipe.TYPE.get(), new SingleRecipeInput(input), level);
    }

    public boolean running() { return !shownResult.isEmpty() && rpm() >= MIN_RPM && (level == null || level.isClientSide || com.infinitystones.tensura.config.ServerRules.transmuter()); }
    public float phase(float pt) { return running() ? Math.min(1F, (progress + step() * pt) / time) : -1; }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 16;
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (level.isClientSide) { if (running()) progress = Math.min(time, progress + step()); else progress = 0; return; }
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        var r = recipe().map(RecipeHolder::value).orElse(null);
        boolean ok = r != null && rpm() >= MIN_RPM && (socket || aether >= r.aether())
                && (output.isEmpty() || ItemStack.isSameItemSameComponents(output, r.result()) && output.getCount() + r.result().getCount() <= output.getMaxStackSize());
        if (!ok) {
            if (!shownResult.isEmpty() || progress != 0) { shownResult = ItemStack.EMPTY; progress = 0; sendData(); }
            return;
        }
        if (shownResult.isEmpty()) { shownResult = r.result().copy(); time = r.time(); progress = 0; sendData(); }
        progress += step();
        if (progress < time) return;
        input.shrink(r.count());
        if (output.isEmpty()) output = r.result().copy(); else output.grow(r.result().getCount());
        if (!socket) aether -= r.aether();
        progress = 0;
        shownResult = ItemStack.EMPTY;
        if (level instanceof ServerLevel sl) {
            double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.1, z = worldPosition.getZ() + 0.5;
            sl.playSound(null, worldPosition, RealitySounds.TRANSMUTER_DONE.get(), SoundSource.BLOCKS, 0.8F, 0.95F + sl.random.nextFloat() * 0.1F);
            sl.sendParticles(UncrafterBlockEntity.CRIMSON, x, y, z, 30, 0.35, 0.3, 0.35, 0.05);
            sl.sendParticles(ParticleTypes.END_ROD, x, y, z, 10, 0.1, 0.1, 0.1, 0.08);
            sl.sendParticles(ParticleTypes.FLASH, x, y, z, 1, 0, 0, 0, 0);
        }
        setChanged(); sendData();
    }

    boolean accepts(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) return true;
        return level != null && level.getRecipeManager().getAllRecipesFor(TransmutingRecipe.TYPE.get()).stream().anyMatch(h -> h.value().ingredient().test(st));
    }

    void insert(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) { int n = Math.min(st.getCount(), AETHER_MAX - aether); aether += n; st.shrink(n); }
        else if (input.isEmpty()) input = st.split(st.getCount());
        else if (ItemStack.isSameItemSameComponents(input, st)) { int n = Math.min(st.getCount(), input.getMaxStackSize() - input.getCount()); input.grow(n); st.shrink(n); }
        setChanged(); sendData();
    }

    ItemStack take() {
        ItemStack s;
        if (!output.isEmpty()) { s = output; output = ItemStack.EMPTY; } else { s = input; input = ItemStack.EMPTY; shownResult = ItemStack.EMPTY; progress = 0; }
        setChanged(); sendData();
        return s;
    }

    List<ItemStack> contents() { return List.of(input, output); }

    public final DustTank tank = new DustTank(() -> aether, v -> { aether = Math.max(0, Math.min(AETHER_MAX, v)); setChanged(); sendData(); },
            AETHER_MAX, true, false, () -> DustFluid.AETHER_SOURCE.get());

    /** Slot 0 input, 1 output (extract only), 2 Aether (insert only). */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 3; }
        @Override public ItemStack getStackInSlot(int s) { return s == 0 ? input : s == 1 ? output : aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether); }
        @Override public int getSlotLimit(int s) { return 64; }
        @Override public boolean isItemValid(int s, ItemStack st) { return s == 0 ? !st.is(CreateItems.AETHER_DUST.get()) && accepts(st) : s == 2 && st.is(CreateItems.AETHER_DUST.get()); }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) {
            if (st.is(CreateItems.AETHER_DUST.get())) {
                int n = Math.min(st.getCount(), AETHER_MAX - aether);
                if (n <= 0) return st;
                if (!sim) { aether += n; setChanged(); sendData(); }
                return st.copyWithCount(st.getCount() - n);
            }
            if (s != 0 || !accepts(st) || !input.isEmpty() && !ItemStack.isSameItemSameComponents(input, st)) return st;
            int n = Math.min(st.getCount(), st.getMaxStackSize() - input.getCount());
            if (n <= 0) return st;
            if (!sim) { if (input.isEmpty()) input = st.copyWithCount(n); else input.grow(n); setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int s, int n, boolean sim) {
            if (s != 1 || output.isEmpty() || n <= 0) return ItemStack.EMPTY;
            int k = Math.min(n, output.getCount());
            ItemStack r = output.copyWithCount(k);
            if (!sim) { output.shrink(k); setChanged(); sendData(); }
            return r;
        }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.transmuter")).withStyle(ChatFormatting.RED));
        if (!input.isEmpty() && recipe().isEmpty())
            tooltip.add(Component.literal("    ").append(Component.translatable("infinity.transmuter.goggles.short")).withStyle(ChatFormatting.DARK_RED));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (!input.isEmpty()) tag.put("Input", input.save(reg));
        if (!output.isEmpty()) tag.put("Output", output.save(reg));
        if (!shownResult.isEmpty()) tag.put("Result", shownResult.save(reg));
        tag.putInt("Progress", progress); tag.putInt("Time", time); tag.putInt("Aether", aether); tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        input = tag.contains("Input") ? ItemStack.parseOptional(reg, tag.getCompound("Input")) : ItemStack.EMPTY;
        output = tag.contains("Output") ? ItemStack.parseOptional(reg, tag.getCompound("Output")) : ItemStack.EMPTY;
        shownResult = tag.contains("Result") ? ItemStack.parseOptional(reg, tag.getCompound("Result")) : ItemStack.EMPTY;
        progress = tag.getInt("Progress"); time = Math.max(20, tag.getInt("Time")); aether = tag.getInt("Aether"); socket = tag.getBoolean("Socket");
    }
}
