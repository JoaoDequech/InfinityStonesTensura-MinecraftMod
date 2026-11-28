package com.infinitystones.tensura.compat.create;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity for the Cosmic Reactor. Converts Create rotation into an internal
 * Cosmic Energy counter. Operates within a safe RPM band (32-256); outside it,
 * generation stops and overload/decay flags are set for visual feedback.
 */
public class CosmicReactorBlockEntity extends GeneratingKineticBlockEntity {

    public static final int MIN_RPM = 32;
    public static final int MAX_RPM = 256;
    public static final float BASE_OUTPUT = 16.0f;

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
    public float getGeneratedSpeed() {
        if (!isRunning()) return 0;
        float rpm = Math.abs(getSpeed());
        if (rpm < MIN_RPM) {
            decaying = true;
            overloaded = false;
            return 0;
        }
        if (rpm > MAX_RPM) {
            overloaded = true;
            decaying = false;
            return 0;
        }
        overloaded = false;
        decaying = false;
        float ratio = (rpm - MIN_RPM) / (float)(MAX_RPM - MIN_RPM);
        return BASE_OUTPUT * (0.5f + 0.5f * ratio);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        float gen = getGeneratedSpeed();
        if (gen > 0) {
            cosmicEnergyStored += (long) gen;
        }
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