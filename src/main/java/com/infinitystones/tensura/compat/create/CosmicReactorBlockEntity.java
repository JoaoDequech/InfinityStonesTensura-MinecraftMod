package com.infinitystones.tensura.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity for the Cosmic Reactor. Consumes Create rotation (stress) and
 * converts it into an internal Cosmic Energy counter. Operates within a safe
 * RPM band (32-256); outside it, energy production stops and overload/decay
 * flags are set for visual feedback.
 */
public class CosmicReactorBlockEntity extends KineticBlockEntity {

    public static final int MIN_RPM = 32;
    public static final int MAX_RPM = 256;
    public static final float BASE_STRESS = 4.0f;
    public static final float ENERGY_PER_TICK_AT_MIN = 1.0f;
    public static final float ENERGY_PER_TICK_AT_MAX = 8.0f;

    private long cosmicEnergyStored;
    private boolean overloaded;
    private boolean decaying;

    public CosmicReactorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.cosmicEnergyStored = 0;
        this.overloaded = false;
        this.decaying = false;
    }

    @Override
    public float calculateStressApplied() {
        float rpm = Math.abs(getSpeed());
        if (rpm < 0.1f) {
            lastStressApplied = 0;
            return 0;
        }
        // Stress scales linearly with RPM within the operating band; clamped to
        // BASE_STRESS at MIN_RPM and 4x that at MAX_RPM so the network feels
        // the load proportionally. Outside the band we still draw stress so the
        // machine doesn't become "free" when misconfigured.
        float ratio = Math.min(1.0f, Math.max(0.0f, (rpm - MIN_RPM) / (float) (MAX_RPM - MIN_RPM)));
        float stress = BASE_STRESS * (1.0f + 3.0f * ratio);
        lastStressApplied = stress;
        return stress;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;

        float rpm = Math.abs(getSpeed());
        if (rpm < MIN_RPM) {
            decaying = true;
            overloaded = false;
            return;
        }
        if (rpm > MAX_RPM) {
            overloaded = true;
            decaying = false;
            return;
        }
        overloaded = false;
        decaying = false;

        float ratio = (rpm - MIN_RPM) / (float) (MAX_RPM - MIN_RPM);
        float gain = ENERGY_PER_TICK_AT_MIN + (ENERGY_PER_TICK_AT_MAX - ENERGY_PER_TICK_AT_MIN) * ratio;
        cosmicEnergyStored += (long) Math.max(1, gain);
    }

    public long getCosmicEnergyStored() {
        return cosmicEnergyStored;
    }

    public boolean isOverloaded() {
        return overloaded;
    }

    public boolean isDecaying() {
        return decaying;
    }

    public boolean isRunning() {
        return Math.abs(getSpeed()) > 0.1f;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putLong("CosmicEnergy", cosmicEnergyStored);
        tag.putBoolean("Overloaded", overloaded);
        tag.putBoolean("Decaying", decaying);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        cosmicEnergyStored = tag.getLong("CosmicEnergy");
        overloaded = tag.getBoolean("Overloaded");
        decaying = tag.getBoolean("Decaying");
    }
}