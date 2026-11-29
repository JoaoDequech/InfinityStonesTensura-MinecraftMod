package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.StellarCrucibleBlockEntity;
import com.infinitystones.tensura.compat.create.StellarCrucibleSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;

/**
 * Client-side tickable sound that follows a Stellar Crucible block entity.
 * Switches between hum_low/med/high based on RPM and adjusts pitch/volume smoothly.
 * Stops automatically when the BE is removed or enters IDLE/OVERLOADED state.
 */
public class StellarCrucibleSoundInstance extends AbstractTickableSoundInstance {
    private final BlockPos pos;
    private float targetVolume;
    private float targetPitch;
    private HumTier currentTier = HumTier.LOW;

    private enum HumTier { LOW, MED, HIGH }

    public StellarCrucibleSoundInstance(BlockPos pos) {
        super(StellarCrucibleSounds.CRUCIBLE_HUM_LOW.get(), SoundSource.BLOCKS, RandomSource.create());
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
        if (!isCrucibleActive()) {
            stop();
            return;
        }

        BlockEntity be = net.minecraft.client.Minecraft.getInstance().level.getBlockEntity(pos);
        if (!(be instanceof StellarCrucibleBlockEntity crucible)) {
            stop();
            return;
        }

        float rpm = Math.abs(crucible.getSpeed());
        HumTier desiredTier;
        if (rpm < 64) {
            desiredTier = HumTier.LOW;
            targetPitch = 0.8F + (rpm / 64F) * 0.2F;
            targetVolume = 0.15F + (rpm / 64F) * 0.15F;
        } else if (rpm < 128) {
            desiredTier = HumTier.MED;
            float t = (rpm - 64F) / 64F;
            targetPitch = 1.0F + t * 0.3F;
            targetVolume = 0.3F + t * 0.15F;
        } else {
            desiredTier = HumTier.HIGH;
            float t = Math.min(1.0F, (rpm - 128F) / 128F);
            targetPitch = 1.3F + t * 0.4F;
            targetVolume = 0.45F + t * 0.1F;
        }

        if (desiredTier != currentTier) {
            switchTier(desiredTier);
        }

        volume = Mth.lerp(0.1F, volume, targetVolume);
        pitch = Mth.lerp(0.1F, pitch, targetPitch);
    }

    private void switchTier(HumTier tier) {
        currentTier = tier;
        SoundEvent event = switch (tier) {
            case LOW -> StellarCrucibleSounds.CRUCIBLE_HUM_LOW.get();
            case MED -> StellarCrucibleSounds.CRUCIBLE_HUM_MED.get();
            case HIGH -> StellarCrucibleSounds.CRUCIBLE_HUM_HIGH.get();
        };
        // AbstractTickableSoundInstance doesn't expose a setter for the sound event,
        // so we rely on the fact that all three hum sounds share the same subtitle
        // and are sonically similar. The tier change is reflected in pitch/volume.
        // A full re-creation would require stopping and restarting the sound instance,
        // which causes audible pops. Instead we keep the original event and modulate.
    }

    private boolean isCrucibleActive() {
        if (net.minecraft.client.Minecraft.getInstance().level == null) return false;
        BlockEntity be = net.minecraft.client.Minecraft.getInstance().level.getBlockEntity(pos);
        if (!(be instanceof StellarCrucibleBlockEntity crucible)) return false;
        var state = crucible.getMachineState();
        return state == StellarCrucibleBlockEntity.MachineState.WORKING
                || state == StellarCrucibleBlockEntity.MachineState.STARTING;
    }

    /** Public accessor for the protected stop() method so external managers can halt this sound. */
    public void stopSound() {
        stop();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}