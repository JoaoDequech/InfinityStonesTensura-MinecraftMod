package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.entity.boss.HollowWardenEntity;
import com.infinitystones.tensura.entity.boss.HollowWardenSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Ambient sound loop for the Hollow Sanctum arena.
 * Plays drone + whispers + metal creak when player is within 48 blocks of the Warden.
 * Volume scales with proximity; stops when Warden is dead or player leaves range.
 */
public class HollowSanctumSoundInstance extends AbstractTickableSoundInstance {
    private final HollowWardenEntity warden;
    private int tickCounter = 0;
    private static final float MAX_RANGE = 48.0F;
    private static final float MIN_VOLUME_DIST = 16.0F;

    public HollowSanctumSoundInstance(HollowWardenEntity warden) {
        super(HollowWardenSounds.ARENA_DRONE.get(), SoundSource.HOSTILE, warden.level().random);
        this.warden = warden;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.x = warden.getX();
        this.y = warden.getY();
        this.z = warden.getZ();
    }

    @Override
    public boolean canPlaySound() {
        return !this.warden.isRemoved() && !this.warden.isSilent();
    }

    @Override
    public void tick() {
        if (this.warden.isRemoved() || this.warden.isDeadOrDying()) {
            this.stop();
            return;
        }

        // Update position to follow warden
        this.x = this.warden.getX();
        this.y = this.warden.getY() + 4.0; // Center of arena height
        this.z = this.warden.getZ();

        // Calculate distance to local player
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) {
            this.volume = 0.0F;
            return;
        }

        float dist = (float) player.position().distanceTo(new Vec3(this.x, this.y, this.z));
        if (dist > MAX_RANGE) {
            this.volume = 0.0F;
            return;
        }

        // Volume: full at MIN_VOLUME_DIST, fade to 0 at MAX_RANGE
        float vol = Mth.clamp(1.0F - (dist - MIN_VOLUME_DIST) / (MAX_RANGE - MIN_VOLUME_DIST), 0.0F, 1.0F);
        
        // Phase 2 = louder ambient
        if (this.warden.getPhase() == HollowWardenEntity.PHASE_2) {
            vol *= 1.3F;
        }
        
        this.volume = Mth.clamp(vol, 0.0F, 1.0F);

        // Periodically play secondary ambient sounds
        this.tickCounter++;
        if (this.tickCounter % 200 == 0 && vol > 0.1F) {
            // Whispers every ~10 seconds
            this.warden.level().playLocalSound(
                this.warden.getX(), this.warden.getY() + 2, this.warden.getZ(),
                HollowWardenSounds.ARENA_WHISPERS.get(),
                SoundSource.HOSTILE, vol * 0.6F, 0.9F + this.warden.level().random.nextFloat() * 0.2F, false
            );
        }
        if (this.tickCounter % 340 == 0 && vol > 0.15F) {
            // Metal creak every ~17 seconds
            this.warden.level().playLocalSound(
                this.warden.getX(), this.warden.getY() + 6, this.warden.getZ(),
                HollowWardenSounds.ARENA_METAL_CREAK.get(),
                SoundSource.HOSTILE, vol * 0.5F, 0.8F + this.warden.level().random.nextFloat() * 0.3F, false
            );
        }
    }
}