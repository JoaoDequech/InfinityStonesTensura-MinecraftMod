package com.infinitystones.tensura.client.render;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.Stone;
import com.infinitystones.tensura.wheel.WheelPayloads;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The Snap in three beats. After picking it on the wheel the gauntlet is "armed":
 * <ol>
 *   <li>hold ATTACK: the fist closes over {@link GauntletPose#CHARGE_MS} with small six-colour motes around it;</li>
 *   <li>RIGHT click (or Esc) cancels: the hand opens and drops;</li>
 *   <li>release ATTACK with the fist closed: the Snap. Released early, the hand just opens again (still armed).</li>
 * </ol>
 * Others see the closing fist and motes through the server relay ({@code WheelPayloads.Charge}).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class SnapCharge {
    private record Armed(int stone, String node) {}

    private static @Nullable Armed armed;
    private static long armedAt, chargeAt;
    private static boolean charging;

    public static boolean active() { return armed != null; }

    /** 0..1 how far the local charge is (0 when not charging). */
    public static float progress() {
        return charging ? Mth.clamp((Util.getMillis() - chargeAt) / (float) GauntletPose.CHARGE_MS, 0, 1) : 0;
    }

    public static void arm(int stone, String node) {
        armed = new Armed(stone, node);
        armedAt = Util.getMillis();
        charging = false;
        ui(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.3F);
    }

    public static void cancel() {
        if (armed == null) return;
        stopCharge();
        armed = null;
        ui(SoundEvents.AMETHYST_BLOCK_STEP, 0.6F, 0.35F);
    }

    /** A charge relayed by the server; my own id coming back "off" means the server refused the Snap (burned arm). */
    public static void relay(int entity, boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && entity == mc.player.getId()) { if (!on) { charging = false; cancel(); } return; }
        GauntletPose.remoteCharge(entity, on);
    }

    private static void stopCharge() {
        if (charging) PacketDistributor.sendToServer(new WheelPayloads.Charge(false));
        charging = false;
    }

    private static void fire() {
        Armed a = armed;
        armed = null;
        stopCharge();
        if (a == null) return;
        PacketDistributor.sendToServer(new WheelPayloads.Use(a.stone(), a.node(), 0));
        GauntletFx.pulse(Stone.SOUL.ordinal());
        GauntletFx.flareAll(); // every stone blazes at once
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) GauntletPose.snapped(mc.player.getId());
        if (mc.player != null) GauntletPose.burst(mc.player, mc.options.getCameraType().isFirstPerson());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interaction(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (armed == null || mc.screen != null || mc.player == null) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (Util.getMillis() - armedAt < 150) return; // the click that closed the wheel
        if (e.isUseItem()) { cancel(); return; }
        if (e.isAttack() && !charging) {
            charging = true;
            chargeAt = Util.getMillis();
            PacketDistributor.sendToServer(new WheelPayloads.Charge(true));
        }
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening e) {
        if (armed == null) return;
        if (e.getNewScreen() instanceof PauseScreen) e.setCanceled(true);
        cancel();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        GauntletPose.tickMotes();
        Minecraft mc = Minecraft.getInstance();
        if (armed == null) return;
        if (mc.player == null || !mc.player.isAlive()) { armed = null; charging = false; return; }
        if (charging && !mc.options.keyAttack.isDown()) {
            if (progress() >= 1F) fire();
            else { stopCharge(); ui(SoundEvents.AMETHYST_BLOCK_STEP, 0.9F, 0.25F); }
        }
    }

    /** Small six-colour ring at the crosshair that fills as the fist closes. */
    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (armed == null || mc.options.hideGui || mc.screen != null) return;
        GuiGraphics g = e.getGuiGraphics();
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        float p = progress();
        int dots = 24;
        for (int i = 0; i < dots; i++) {
            float a = i / (float) dots * Mth.TWO_PI - Mth.HALF_PI;
            boolean lit = i < p * dots;
            int col = Stone.values()[i * Stone.values().length / dots].color();
            int alpha = lit ? 0xE0 : 0x40;
            int x = cx + Math.round(Mth.cos(a) * 11), y = cy + Math.round(Mth.sin(a) * 11);
            g.fill(x, y, x + 1, y + 1, (alpha << 24) | (col & 0xFFFFFF));
        }
        if (p >= 1F) g.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFFFFF);
    }

    /** First person, the moment of the snap: a white flash that burns off the screen. */
    @SubscribeEvent
    public static void flash(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        float s = GauntletPose.sinceSnap(mc.player);
        if (s < 0 || s > 0.22F) return;
        float a = (1 - s / 0.22F) * (1 - s / 0.22F) * 0.25F;
        GuiGraphics g = e.getGuiGraphics();
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (a * 255) << 24) | 0xFFF6E8);
    }

    /** The snap shakes the view of whoever snapped (short, decaying). */
    @SubscribeEvent
    public static void shake(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float s = GauntletPose.sinceSnap(mc.player);
        if (s < 0 || s > 0.6F) return;
        float amp = 2.4F * (1 - s / 0.6F) * (1 - s / 0.6F);
        e.setRoll(e.getRoll() + amp * Mth.sin(s * 95F));
        e.setPitch(e.getPitch() + amp * 0.6F * Mth.sin(s * 71F + 1F));
    }

    private static void ui(SoundEvent s, float pitch, float vol) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol));
    }

    private SnapCharge() {}
}
