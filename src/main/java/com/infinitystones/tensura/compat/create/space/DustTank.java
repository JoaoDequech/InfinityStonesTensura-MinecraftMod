package com.infinitystones.tensura.compat.create.space;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.world.level.material.Fluid;

/**
 * Shows a machine's dust count (in whole dust) to pipes as a Void Dust tank in mB. Pipes may move less than one dust
 * per tick, so the part of a dust in transit is kept here until it adds up to a whole one.
 */
public final class DustTank implements IFluidHandler {
    private final IntSupplier amount;
    private final IntConsumer set;
    private final int capacity;
    private final boolean fills, drains;
    private final Supplier<Fluid> fluid;
    private int partial;   // fill tank: mB received toward the next dust; drain tank: mB left of a dust already taken from the count

    public DustTank(IntSupplier amount, IntConsumer set, int capacity, boolean fills, boolean drains) {
        this(amount, set, capacity, fills, drains, () -> DustFluid.SOURCE.get());
    }

    /** Same, for another line's dust stream (the Reality line's Aether, ...). */
    public DustTank(IntSupplier amount, IntConsumer set, int capacity, boolean fills, boolean drains, Supplier<Fluid> fluid) {
        this.amount = amount; this.set = set; this.capacity = capacity; this.fills = fills; this.drains = drains; this.fluid = fluid;
    }

    private int mb() { return amount.getAsInt() * DustFluid.UNIT + partial; }

    @Override public int getTanks() { return 1; }
    @Override public FluidStack getFluidInTank(int tank) { int m = mb(); return m == 0 ? FluidStack.EMPTY : new FluidStack(fluid.get(), m); }
    @Override public int getTankCapacity(int tank) { return capacity * DustFluid.UNIT; }
    @Override public boolean isFluidValid(int tank, FluidStack st) { return st.is(fluid.get()); }

    @Override
    public int fill(FluidStack st, FluidAction action) {
        if (!fills || st.isEmpty() || !st.is(fluid.get())) return 0;
        int room = capacity * DustFluid.UNIT - mb();
        int n = Math.min(st.getAmount(), room);
        if (n <= 0 || action.simulate()) return Math.max(0, n);
        int total = partial + n;
        partial = total % DustFluid.UNIT;
        if (total >= DustFluid.UNIT) set.accept(amount.getAsInt() + total / DustFluid.UNIT);
        return n;
    }

    @Override
    public FluidStack drain(FluidStack st, FluidAction action) {
        return st.is(fluid.get()) ? drain(st.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int max, FluidAction action) {
        if (!drains) return FluidStack.EMPTY;
        int n = Math.min(max, mb());
        if (n <= 0) return FluidStack.EMPTY;
        if (action.execute()) {
            // a dust leaves the count as soon as its first mB goes out, so items and pipes can never both take it
            if (n <= partial) partial -= n;
            else {
                int rest = n - partial, whole = (rest + DustFluid.UNIT - 1) / DustFluid.UNIT;
                set.accept(amount.getAsInt() - whole);
                partial = whole * DustFluid.UNIT - rest;
            }
        }
        return new FluidStack(fluid.get(), n);
    }
}
