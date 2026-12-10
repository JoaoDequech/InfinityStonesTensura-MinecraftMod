package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.DustFluid;
import com.infinitystones.tensura.compat.create.space.DustTank;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * Form Lathe: cuts a full block into one of its shapes (slab, stairs, wall, fence, button, pressure plate) found by
 * name in the registry, for vanilla and every mod that names its shapes the usual way, even without a stonecutter recipe.
 * Stonecutter ratios (a block gives 2 slabs, 1 of the rest), so it never makes more than the block is worth. The shape
 * is picked with a wrench; needs 32 RPM from below, 1 Aether Dust per 16 cuts, free next to a seated Reality Stone.
 */
public class FormLatheBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 32, WORK = 40, AETHER_MAX = 64, CUTS_PER_DUST = 16;
    public static final String[] SHAPES = {"slab", "stairs", "wall", "fence", "button", "pressure_plate"};
    private static final int[] YIELD = {2, 1, 1, 1, 1, 1};

    private ItemStack input = ItemStack.EMPTY, output = ItemStack.EMPTY;
    private int progress, aether, cuts;
    private boolean socket;
    public ScrollValueBehaviour shape;

    public FormLatheBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        shape = new ScrollValueBehaviour(Component.translatable("infinity.form_lathe.shape"), this, new CenteredSideValueBoxTransform((s, d) -> d.getAxis().isHorizontal()))
                .between(0, SHAPES.length - 1)
                .withFormatter(v -> Component.translatable("infinity.form_lathe.shape." + SHAPES[v]).getString())
                .withCallback(v -> { progress = 0; setChanged(); });
        behaviours.add(shape);
    }

    /** Candidate base names of a block id: "stone_bricks" -> stone_brick, "oak_planks" -> oak, "quartz_block" -> quartz. */
    private static List<String> bases(String path) {
        List<String> l = new ArrayList<>();
        l.add(path);
        if (path.endsWith("_planks")) l.add(path.substring(0, path.length() - 7));
        if (path.endsWith("_block")) l.add(path.substring(0, path.length() - 6));
        if (path.endsWith("bricks")) l.add(path.substring(0, path.length() - 1));
        if (path.endsWith("tiles")) l.add(path.substring(0, path.length() - 1));
        if (path.endsWith("_log") || path.endsWith("_wood")) l.add(path.substring(0, path.length() - 4));
        return l;
    }

    /** The cut piece for this block in that shape, or empty. */
    public static ItemStack cut(ItemStack in, int shapeIndex) {
        if (in.isEmpty() || !(in.getItem() instanceof BlockItem bi) || !in.getComponentsPatch().isEmpty()) return ItemStack.EMPTY;
        if (!bi.getBlock().defaultBlockState().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) return ItemStack.EMPTY;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(in.getItem());
        String s = SHAPES[shapeIndex];
        for (String b : bases(id.getPath())) {
            ResourceLocation to = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), b + "_" + s);
            if (BuiltInRegistries.ITEM.containsKey(to)) {
                Item out = BuiltInRegistries.ITEM.get(to);
                if (out != in.getItem()) return new ItemStack(out, YIELD[shapeIndex]);
            }
        }
        return ItemStack.EMPTY;
    }

    public int shapeIndex() { return shape == null ? 0 : shape.getValue(); }
    public ItemStack input() { return input; }
    public ItemStack output() { return output; }
    public ItemStack preview() { return cut(input, shapeIndex()); }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }
    private float rpm() { return socket ? 128 : Math.abs(getSpeed()); }
    private int step() { return Math.max(1, (int) (rpm() / 16)); }
    public boolean running() {
        if (input.isEmpty() || rpm() < MIN_RPM || !(socket || aether > 0)) return false;
        ItemStack c = preview();
        return !c.isEmpty() && (output.isEmpty() || ItemStack.isSameItemSameComponents(output, c) && output.getCount() + c.getCount() <= output.getMaxStackSize());
    }
    public float phase(float pt) { return running() ? Math.min(1F, (progress + step() * pt) / WORK) : -1; }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 4;
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (level.isClientSide) { if (running()) { progress += step(); if (progress >= WORK) progress = 0; } else progress = 0; return; }
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        if (!running()) { progress = 0; return; }
        progress += step();
        if (progress < WORK) return;
        progress = 0;
        ItemStack c = preview();
        if (output.isEmpty()) output = c; else output.grow(c.getCount());
        input.shrink(1);
        if (!socket && ++cuts >= CUTS_PER_DUST) { cuts = 0; aether--; }
        if (level instanceof ServerLevel sl) {
            sl.playSound(null, worldPosition, RealitySounds.LATHE_CUT.get(), SoundSource.BLOCKS, 0.5F, 0.9F + sl.random.nextFloat() * 0.2F);
            sl.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, c),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.85, worldPosition.getZ() + 0.5, 8, 0.15, 0.05, 0.15, 0.08);
        }
        setChanged(); sendData();
    }

    boolean accepts(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) return true;
        for (int i = 0; i < SHAPES.length; i++) if (!cut(st, i).isEmpty()) return true;
        return false;
    }

    void insert(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) { int n = Math.min(st.getCount(), AETHER_MAX - aether); aether += n; st.shrink(n); }
        else if (input.isEmpty()) input = st.split(st.getCount());
        else if (ItemStack.isSameItemSameComponents(input, st)) { int n = Math.min(st.getCount(), input.getMaxStackSize() - input.getCount()); input.grow(n); st.shrink(n); }
        setChanged(); sendData();
    }

    ItemStack take() {
        ItemStack s;
        if (!output.isEmpty()) { s = output; output = ItemStack.EMPTY; } else { s = input; input = ItemStack.EMPTY; }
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
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.form_lathe")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.form_lathe.shape." + SHAPES[shapeIndex()])).withStyle(ChatFormatting.GOLD));
        if (!input.isEmpty() && preview().isEmpty())
            tooltip.add(Component.literal("    ").append(Component.translatable("infinity.form_lathe.goggles.no_shape")).withStyle(ChatFormatting.DARK_RED));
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
        tag.putInt("Progress", progress); tag.putInt("Aether", aether); tag.putInt("Cuts", cuts); tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        input = tag.contains("Input") ? ItemStack.parseOptional(reg, tag.getCompound("Input")) : ItemStack.EMPTY;
        output = tag.contains("Output") ? ItemStack.parseOptional(reg, tag.getCompound("Output")) : ItemStack.EMPTY;
        progress = tag.getInt("Progress"); aether = tag.getInt("Aether"); cuts = tag.getInt("Cuts"); socket = tag.getBoolean("Socket");
    }
}
