package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.DustFluid;
import com.infinitystones.tensura.compat.create.space.DustTank;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Rewrite Press: a Create Mechanical Press whose stamp re-styles matter instead of pressing it. On a depot, a belt or an
 * item on the floor, the whole stack is stamped one step along its cycle ({@link RewriteTable}); the wrench panel picks
 * forwards or backwards. It never does normal pressing or basin compacting. One Aether Dust pays for 8 stamps; a seated
 * Reality Stone nearby pays for all.
 */
public class RewritePressBlockEntity extends MechanicalPressBlockEntity {
    public static final int AETHER_MAX = 64, STAMPS_PER_DUST = 8;
    private int aether, stamps;
    private boolean socket;
    public ScrollValueBehaviour direction;

    public RewritePressBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        direction = new ScrollValueBehaviour(Component.translatable("infinity.rewrite_press.direction"), this, new CenteredSideValueBoxTransform(
                (s, d) -> d.getAxis().isHorizontal() && d.getAxis() != s.getValue(com.simibubi.create.content.kinetics.base.HorizontalKineticBlock.HORIZONTAL_FACING).getAxis()))
                .between(0, 1)
                .withFormatter(v -> Component.translatable(v == 0 ? "infinity.rewrite_press.forward" : "infinity.rewrite_press.backward").getString());
        behaviours.add(direction);
    }

    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }
    private boolean backwards() { return direction != null && direction.getValue() == 1; }
    private boolean paid() { return socket || aether > 0; }

    private ItemStack stamped(ItemStack in) {
        if (in.isEmpty() || !in.getComponentsPatch().isEmpty()) return ItemStack.EMPTY;
        Item to = RewriteTable.next(in.getItem(), backwards());
        return to == null ? ItemStack.EMPTY : new ItemStack(to, in.getCount());
    }

    private void pay(Vec3 at) {
        if (!socket && ++stamps >= STAMPS_PER_DUST) { stamps = 0; aether--; }
        if (level instanceof ServerLevel sl) {
            sl.playSound(null, worldPosition, RealitySounds.PRESS_STAMP.get(), SoundSource.BLOCKS, 0.6F, 0.9F + sl.random.nextFloat() * 0.2F);
            sl.sendParticles(UncrafterBlockEntity.CRIMSON, at.x, at.y + 0.1, at.z, 14, 0.25, 0.05, 0.25, 0.04);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.1, at.z, 6, 0.2, 0.02, 0.2, 0.1);
        }
        setChanged(); sendData();
    }

    @Override public boolean tryProcessInBasin(boolean simulate) { return false; }
    @Override protected boolean matchStaticFilters(RecipeHolder<? extends Recipe<?>> r) { return false; }
    @Override public boolean canProcessInBulk() { return true; }

    @Override
    public boolean tryProcessOnBelt(TransportedItemStack input, List<ItemStack> outputList, boolean simulate) {
        ItemStack out = stamped(input.stack);
        if (out.isEmpty() || !paid()) return false;
        if (simulate) return true;
        outputList.add(out);
        pay(Vec3.atCenterOf(worldPosition.below(2)).add(0, 0.4, 0));
        return true;
    }

    @Override
    public boolean tryProcessInWorld(ItemEntity e, boolean simulate) {
        ItemStack out = stamped(e.getItem());
        if (out.isEmpty() || !paid()) return false;
        if (simulate) return true;
        e.setItem(out);
        pay(e.position());
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || level.getGameTime() % 20 != 0) return;
        boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
        if (s != socket) { socket = s; sendData(); }
    }

    void addAether(ItemStack st) {
        int n = Math.min(st.getCount(), AETHER_MAX - aether);
        if (n <= 0) return;
        aether += n; st.shrink(n); setChanged(); sendData();
    }

    public final DustTank tank = new DustTank(() -> aether, v -> { aether = Math.max(0, Math.min(AETHER_MAX, v)); setChanged(); sendData(); },
            AETHER_MAX, true, false, () -> DustFluid.AETHER_SOURCE.get());

    public final net.neoforged.neoforge.items.IItemHandler handler = new net.neoforged.neoforge.items.IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether); }
        @Override public int getSlotLimit(int slot) { return AETHER_MAX; }
        @Override public boolean isItemValid(int slot, ItemStack st) { return st.is(CreateItems.AETHER_DUST.get()); }
        @Override public ItemStack insertItem(int slot, ItemStack st, boolean sim) {
            if (!st.is(CreateItems.AETHER_DUST.get())) return st;
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            if (n <= 0) return st;
            if (!sim) { aether += n; setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int slot, int n, boolean sim) { return ItemStack.EMPTY; }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.rewrite_press")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(Component.translatable(backwards() ? "infinity.rewrite_press.backward" : "infinity.rewrite_press.forward")).withStyle(ChatFormatting.GOLD));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        tag.putInt("Aether", aether); tag.putInt("Stamps", stamps); tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        aether = tag.getInt("Aether"); stamps = tag.getInt("Stamps"); socket = tag.getBoolean("Socket");
    }
}
