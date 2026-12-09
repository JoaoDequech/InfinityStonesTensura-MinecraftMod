package com.infinitystones.tensura.compat.create.space;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * A machine's own dust reservoir: not a fluid tank, it only takes its stone's dust (by belt, funnel, chute or hand)
 * and counts it in units. Exposed as a one-slot insert-only item handler.
 */
public final class DustBuffer implements IItemHandler {
    private final Supplier<Item> dust;
    private final int capacity;
    private int amount;
    private final Runnable changed;

    public DustBuffer(Supplier<Item> dust, int capacity, Runnable changed) {
        this.dust = dust; this.capacity = capacity; this.changed = changed;
    }

    public int amount() { return amount; }
    public int capacity() { return capacity; }
    public void set(int v) { amount = Math.max(0, Math.min(capacity, v)); }

    public boolean spend(int n) {
        if (amount < n) return false;
        amount -= n; changed.run();
        return true;
    }

    /** Hand insertion: takes as much of the stack as fits; returns how many were taken. */
    public int fill(ItemStack st) {
        if (!st.is(dust.get())) return 0;
        int n = Math.min(st.getCount(), capacity - amount);
        if (n > 0) { amount += n; st.shrink(n); changed.run(); }
        return n;
    }

    @Override public int getSlots() { return 1; }
    @Override public ItemStack getStackInSlot(int slot) { return amount == 0 ? ItemStack.EMPTY : new ItemStack(dust.get(), Math.min(amount, 64)); }
    @Override public int getSlotLimit(int slot) { return capacity; }
    @Override public boolean isItemValid(int slot, ItemStack st) { return st.is(dust.get()); }
    @Override public ItemStack extractItem(int slot, int n, boolean sim) { return ItemStack.EMPTY; }

    @Override
    public ItemStack insertItem(int slot, ItemStack st, boolean sim) {
        if (st.isEmpty() || !st.is(dust.get())) return st;
        int n = Math.min(st.getCount(), capacity - amount);
        if (n <= 0) return st;
        if (!sim) { amount += n; changed.run(); }
        return st.copyWithCount(st.getCount() - n);
    }
}
