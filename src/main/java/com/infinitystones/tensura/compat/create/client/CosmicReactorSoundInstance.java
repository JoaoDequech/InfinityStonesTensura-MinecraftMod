package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.CosmicReactorBlockEntity;
import com.infinitystones.tensura.compat.create.StellarCrucibleSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;

public class CosmicReactorSoundInstance extends AbstractTickableSoundInstance {
    private final BlockPos pos;
    private float targetVolume;
    private float targetPitch;

    public CosmicReactorSoundInstance(BlockPos pos) {
        super(StellarCrucibleSounds.COSMIC_REACTOR_HUM.get(), SoundSource.BLOCKS, RandomSource.create());
        this.pos = pos;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.pitch = 1.0F;
        this.x = pos.getX() + 0.5;
        this.y = pos.getY() + 0.5;
        this.z = pos.getZ() + 0.5;
        this.targetVolume = 0.3F;
        this.targetPitch = 1.0F;
    }

    @Override
    public void tick() {
        if (!isReactorActive()) {
            stop();
            return;
        }

        BlockEntity be = Minecraft.getInstance().level.getBlockEntity(pos);
        if (!(be instanceof CosmicReactorBlockEntity reactor)) {
            stop();
            return;
        }

        float rpm = Math.abs(reactor.getSpeed());
        float ratio = Math.min(1.0F, Math.max(0.0F, (rpm - CosmicReactorBlockEntity.MIN_RPM)
                / (float) (CosmicReactorBlockEntity.MAX_RPM - CosmicReactorBlockEntity.MIN_RPM)));

        targetPitch = 0.8F + ratio * 0.6F;
        targetVolume = 0.2F + ratio * 0.25F;

        if (reactor.getMachineState() == CosmicReactorBlockEntity.MachineState.COMPLETED) {
            targetVolume = 0.5F;
            targetPitch = 1.5F;
        }

        volume = Mth.lerp(0.1F, volume, targetVolume);
        pitch = Mth.lerp(0.1F, pitch, targetPitch);
    }

    private boolean isReactorActive() {
        if (Minecraft.getInstance().level == null) return false;
        BlockEntity be = Minecraft.getInstance().level.getBlockEntity(pos);
        if (!(be instanceof CosmicReactorBlockEntity reactor)) return false;
        var state = reactor.getMachineState();
        return state == CosmicReactorBlockEntity.MachineState.WORKING
                || state == CosmicReactorBlockEntity.MachineState.STARTING
                || state == CosmicReactorBlockEntity.MachineState.COMPLETED;
    }

    public void stopSound() {
        stop();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}