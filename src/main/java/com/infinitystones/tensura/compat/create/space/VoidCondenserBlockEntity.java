package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.residue.Residues;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * Void Condenser (Space line, tier 1): grinds Eyes of Ender into Void Dust with rotation; a Space Residue gives a big
 * batch. Free (no rotation needed, no stress) next to a seated Space stone.
 */
public class VoidCondenserBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 16, WORK = 200, EYE_YIELD = 4, RESIDUE_YIELD = 32, OUT_MAX = 64;
    /** The Space line's blue (same as Void Dust and the stone). */
    private static final net.minecraft.core.particles.DustParticleOptions BLUE_DUST = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.30F, 0.62F, 1.0F), 0.8F);
    private ItemStack input = ItemStack.EMPTY;
    private int output, progress;
    private boolean socket;

    public VoidCondenserBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    public boolean socketPowered() { return socket; }
    /** Void Dust waiting inside, 0..1 (the glowing level in the glass). */
    public float fill() { return Math.min(1F, output / (float) OUT_MAX); }

    static boolean accepts(ItemStack st) { return st.is(Items.ENDER_EYE) || st.is(Residues.ITEM.get(Stone.SPACE).get()); }
    private static int dustYield(ItemStack st) { return st.is(Items.ENDER_EYE) ? EYE_YIELD : RESIDUE_YIELD; }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 4;
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.SPACE);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        float rpm = socket ? 128 : Math.abs(getSpeed());
        if (input.isEmpty() || rpm < MIN_RPM || output + dustYield(input) > OUT_MAX) { progress = 0; return; }
        progress += Math.max(1, (int) (rpm / 8));
        if (level instanceof ServerLevel sl && level.getGameTime() % 4 == 0)
            sl.sendParticles(BLUE_DUST, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5, 3, 0.25, 0.05, 0.25, 0.02);
        if (progress < WORK) return;
        progress = 0;
        output += dustYield(input);
        input.shrink(1);
        level.playSound(null, worldPosition, SoundEvents.ENDER_EYE_DEATH, SoundSource.BLOCKS, 0.6F, 0.8F + level.random.nextFloat() * 0.3F);
        if (level instanceof ServerLevel sl)
            sl.sendParticles(BLUE_DUST, worldPosition.getX() + 0.5, worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5, 18, 0.3, 0.3, 0.3, 0.02);
        setChanged(); sendData();
    }

    /** Hand use: an accepted item goes in; empty hand takes the dust out. */
    ItemStack insert(ItemStack st) {
        if (!accepts(st)) return st;
        if (input.isEmpty()) { input = st.split(Math.min(st.getCount(), 64)); }
        else if (ItemStack.isSameItemSameComponents(input, st)) { int n = Math.min(st.getCount(), 64 - input.getCount()); input.grow(n); st.shrink(n); }
        setChanged(); sendData();
        return st;
    }

    ItemStack takeOutput() {
        if (output == 0) return ItemStack.EMPTY;
        ItemStack out = new ItemStack(CreateItems.VOID_DUST.get(), output);
        output = 0; setChanged(); sendData();
        return out;
    }

    ItemStack takeInput() {
        ItemStack s = input; input = ItemStack.EMPTY; setChanged(); sendData();
        return s;
    }

    /** The same Void Dust, drawn off as a stream by a pump (1 dust = 100 mB). */
    public final DustTank tank = new DustTank(() -> output, v -> { output = Math.max(0, v); setChanged(); sendData(); }, OUT_MAX, false, true);

    /** Slot 0 = input (insert only), slot 1 = Void Dust (extract only), for funnels, chutes and arms. */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 2; }
        @Override public ItemStack getStackInSlot(int slot) { return slot == 0 ? input : output == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.VOID_DUST.get(), output); }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, ItemStack st) { return slot == 0 && accepts(st); }
        @Override public ItemStack insertItem(int slot, ItemStack st, boolean sim) {
            if (slot != 0 || !accepts(st) || !input.isEmpty() && !ItemStack.isSameItemSameComponents(input, st)) return st;
            int n = Math.min(st.getCount(), 64 - input.getCount());
            if (n <= 0) return st;
            if (!sim) { if (input.isEmpty()) input = st.copyWithCount(n); else input.grow(n); setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int slot, int n, boolean sim) {
            if (slot != 1 || output == 0) return ItemStack.EMPTY;
            int k = Math.min(n, output);
            if (!sim) { output -= k; setChanged(); sendData(); }
            return new ItemStack(CreateItems.VOID_DUST.get(), k);
        }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.void_condenser")).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.input", input.isEmpty() ? Component.literal("-") : input.getHoverName(), input.getCount())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.dust", output, OUT_MAX)).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.yield", EYE_YIELD, RESIDUE_YIELD)).withStyle(ChatFormatting.DARK_GRAY));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else {
            float rpm = Math.abs(getSpeed());
            tooltip.add(Component.literal("    ").append(Component.translatable(rpm >= MIN_RPM ? "infinity.machine.running" : "infinity.machine.min_rpm", MIN_RPM, (int) rpm))
                    .withStyle(rpm >= MIN_RPM ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (!input.isEmpty()) tag.put("Input", input.save(reg));
        tag.putInt("Output", output);
        tag.putInt("Progress", progress);
        tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        input = tag.contains("Input") ? ItemStack.parseOptional(reg, tag.getCompound("Input")) : ItemStack.EMPTY;
        output = tag.getInt("Output");
        progress = tag.getInt("Progress");
        socket = tag.getBoolean("Socket");
    }
}
