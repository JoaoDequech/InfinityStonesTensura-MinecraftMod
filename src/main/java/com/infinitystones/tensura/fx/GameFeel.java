package com.infinitystones.tensura.fx;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Game-feel toolkit: hit-stop, screen flash, camera shake and varied sound playback.
 * All visual effects are client-side only and degrade gracefully with shaders.
 */
public final class GameFeel {

    private static int hitStopTicks = 0;
    private static int flashTicks = 0;
    private static int flashColor = 0;
    private static float shakeIntensity = 0F;
    private static int shakeTicks = 0;

    public static void impact(Level level, Vec3 pos, GemFamily family, float intensity) {
        if (level == null || pos == null || family == null) return;
        float clamped = Mth.clamp(intensity, 0.1F, 2.0F);
        if (!level.isClientSide()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        InfinityParticles.spawnSparkColored(mc.level, pos, family, (int) (8 * clamped));
        InfinityParticles.spawnShockwaveRing(mc.level, pos, (int) (2 * clamped));
        InfinityParticles.spawnEmberDrop(mc.level, pos, (int) (6 * clamped));
        triggerFlash(family.primaryColor(), (int) (4 * clamped));
        triggerShake(0.08F * clamped, (int) (6 * clamped));
        playVariedSound(level, pos, clamped);
    }

    public static void activateEffect(Player player, GemFamily family) {
        if (player == null || family == null) return;
        Level level = player.level();
        if (!level.isClientSide()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 pos = player.position().add(0, player.getEyeHeight() * 0.5, 0);
        InfinityParticles.spawnPlasmaOrbit(mc.level, pos, family, 12);
        InfinityParticles.spawnStardustSuck(mc.level, pos, family, 8);
        triggerFlash(family.secondaryColor(), 3);
        playVariedSound(level, pos, 0.6F);
    }

    public static void overloadWarning(Player player) {
        if (player == null) return;
        Level level = player.level();
        if (!level.isClientSide()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 pos = player.position().add(0, 1.0, 0);
        InfinityParticles.spawnFearWhisper(mc.level, pos, 20);
        InfinityParticles.spawnSparkColored(mc.level, pos, GemFamily.POWER, 16);
        triggerFlash(0xFFFF2200, 6);
        triggerShake(0.15F, 10);
    }

    public static void triggerFlash(int color, int ticks) {
        flashColor = color;
        flashTicks = Math.max(flashTicks, ticks);
    }

    public static void triggerShake(float intensity, int ticks) {
        shakeIntensity = Math.max(shakeIntensity, intensity);
        shakeTicks = Math.max(shakeTicks, ticks);
    }

    public static void requestHitStop(int ticks) {
        hitStopTicks = Math.max(hitStopTicks, Mth.clamp(ticks, 1, 6));
    }

    public static boolean consumeHitStop() {
        if (hitStopTicks > 0) {
            hitStopTicks--;
            return true;
        }
        return false;
    }

    private static void playVariedSound(Level level, Vec3 pos, float volume) {
        float pitch = 0.8F + level.random.nextFloat() * 0.4F;
        float vol = Mth.clamp(volume * 0.45F, 0.1F, 1.0F);
        level.playLocalSound(pos.x, pos.y, pos.z,
                SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.MASTER, vol, pitch, false);
    }

    @EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
    public static final class ClientHandlers {

        @SubscribeEvent
        public static void onRenderGui(RenderGuiEvent.Post event) {
            if (flashTicks <= 0) return;
            flashTicks--;
            float alpha = Math.min(1F, flashTicks / 4F) * 0.35F;
            if (alpha <= 0F) return;
            int r = (flashColor >> 16) & 0xFF;
            int g = (flashColor >> 8) & 0xFF;
            int b = flashColor & 0xFF;
            int argb = ((int) (alpha * 255) << 24) | (r << 16) | (g << 8) | b;
            GuiGraphics guiGraphics = event.getGuiGraphics();
            int w = guiGraphics.guiWidth();
            int h = guiGraphics.guiHeight();
            guiGraphics.fill(0, 0, w, h, argb);
        }

        @SubscribeEvent
        public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
            if (shakeTicks <= 0) return;
            shakeTicks--;
            float decay = shakeTicks / 10F;
            float mag = shakeIntensity * decay;
            if (mag <= 0.001F) {
                shakeIntensity = 0F;
                return;
            }
            var mc = Minecraft.getInstance();
            if (mc.level == null) return;
            double t = mc.level.getGameTime() + event.getPartialTick();
            float yaw = (float) (Math.sin(t * 2.7) * mag * 10F);
            float pitch = (float) (Math.cos(t * 3.3) * mag * 6F);
            float roll = (float) (Math.sin(t * 1.9) * mag * 4F);
            event.setYaw(event.getYaw() + yaw);
            event.setPitch(event.getPitch() + pitch);
            event.setRoll(event.getRoll() + roll);
        }
    }

    private GameFeel() {}
}