package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.HollowWardenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Real cutscenes for the Hollow Warden: the camera leaves the player and flies its own path (letterbox, no HUD)
 * for the entrance, the phase break and the death. Purely client side; each shot is a function of the
 * scene's tick, so every player within range sees the same film. While it runs the whole HUD (every mod's) is
 * hidden and a see-through screen draws the letterbox; Esc skips the film.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class HollowWardenCinematic {

    private HollowWardenCinematic() {}

    enum Scene { INTRO, PHASE, DEATH }

    private static Scene scene;
    private static int bossId = -1, sceneTick, sceneLen;
    private static ArmorStand cam;
    private static float bars;                       // letterbox 0..1
    private static float shake;
    private static float clip = 1F;                   // occlusion pull-in 0..1
    private static boolean hudWasHidden;
    /** Range at which a player is pulled into the film (the arena is large and the boss roams it). */
    private static final float RANGE = 128F;
    private static int lastIntroBoss = -1, lastPhaseBoss = -1, lastDeathBoss = -1;
    /** Game time the last entrance film started (the boss bar skips its own title card after one). */
    static long introAt = -1000;

    static boolean active() {
        return scene != null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { if (scene != null) stop(); return; }
        bars = Mth.approach(bars, scene != null ? 1F : 0F, 0.08F);
        shake *= 0.85F;
        if (scene == null) {
            // look for a scene to start
            for (var en : mc.level.entitiesForRendering()) {
                if (!(en instanceof HollowWardenEntity w) || w.distanceTo(mc.player) > RANGE) continue;
                if (w.corpseState() != 0) {                 // seated: once it is woken, the same body plays its films again
                    if (w.corpseState() == 3 || w.corpseState() == 4) { if (lastDeathBoss == w.getId()) lastDeathBoss = -1; if (lastIntroBoss == w.getId()) lastIntroBoss = -1; if (lastPhaseBoss == w.getId()) lastPhaseBoss = -1; }
                    continue;
                }
                if (w.isDeadOrDying() && lastDeathBoss != w.getId()) { start(w, Scene.DEATH, 2400 - w.deathTime, w.deathTime); break; }
                if (w.isTransitioning() && lastPhaseBoss != w.getId()) { start(w, Scene.PHASE, HollowWardenEntity.TRANSITION_TICKS, 0); break; }
                if (w.introLeft() > 8 && lastIntroBoss != w.getId()) { start(w, Scene.INTRO, w.introLeft(), HollowWardenEntity.INTRO_TICKS - w.introLeft()); break; }
            }
            return;
        }
        var boss = mc.level.getEntity(bossId) instanceof HollowWardenEntity w ? w : null;
        sceneTick++;
        if (boss == null || sceneTick >= sceneLen || !(mc.screen instanceof Film)) { stop(); return; }
        // the death film runs until the body has landed in the throne and the camera has handed back
        if (scene == Scene.DEATH && (boss.corpseState() == 1 || boss.corpseState() == 2) && boss.corpseTicks() > HollowWardenEntity.SIT_TICKS + 46) { stop(); return; }
        if (scene == Scene.INTRO && sceneTick == 66) shake = 1F;
        if (scene == Scene.PHASE && (sceneTick == 6 || sceneTick == 112)) shake = 1F;
        if (scene == Scene.DEATH && sceneTick == 172) shake = 1.4F;
        place(boss, mc.player.position());
    }

    private static void start(HollowWardenEntity w, Scene s, int len, int at) {
        var mc = Minecraft.getInstance();
        scene = s;
        bossId = w.getId();
        sceneLen = at + Math.max(1, len);
        sceneTick = at;
        switch (s) {
            case INTRO -> { lastIntroBoss = w.getId(); introAt = mc.level.getGameTime(); }
            case PHASE -> lastPhaseBoss = w.getId();
            case DEATH -> lastDeathBoss = w.getId();
        }
        clip = 1F;
        cam = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
        cam.setInvisible(true);
        place(w, mc.player.position());
        place(w, mc.player.position());            // twice: no interpolation from the origin
        mc.setCameraEntity(cam);
        hudWasHidden = mc.options.hideGui;
        mc.options.hideGui = true;                  // hides every mod's HUD, not only the vanilla layers
        mc.setScreen(new Film());
        GLFW.glfwSetInputMode(mc.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
    }

    private static void stop() {
        var mc = Minecraft.getInstance();
        if (scene != null && mc.player != null && mc.getCameraEntity() == cam) mc.setCameraEntity(mc.player);
        if (scene != null) {
            mc.options.hideGui = hudWasHidden;
            scene = null;
            if (mc.screen instanceof Film) mc.setScreen(null);
        }
        cam = null;
        bossId = -1;
    }

    /** One shot per scene; t is the scene tick. Positions are around the boss, framed relative to the player side. */
    private static void place(HollowWardenEntity w, Vec3 player) {
        if (cam == null) return;
        Vec3 b = w.position();
        Vec3 side = player.subtract(b).multiply(1, 0, 1);
        if (side.lengthSqr() < 1) side = new Vec3(0, 0, 1);
        side = side.normalize();
        Vec3 right = new Vec3(-side.z, 0, side.x);
        float t = sceneTick;
        Vec3 eye, look;
        switch (scene) {
            case INTRO -> {
                if (t < 40) {                       // wide, low: the void opening, the light column
                    float k = t / 40F;
                    eye = b.add(side.scale(26 - 6 * k)).add(right.scale(8 - 4 * k)).add(0, 2 + 2 * k, 0);
                    look = b.add(0, 2 + 6 * k, 0);
                } else if (t < 64) {                // it climbs out: camera cranes up with it
                    float k = (t - 40) / 24F;
                    eye = b.add(side.scale(18)).add(right.scale(-6 * k)).add(0, 3 + 4 * k, 0);
                    look = b.add(0, 7 + 4 * k, 0);
                } else {                            // the roar: low close-up on the face, then back to the player
                    float k = Mth.clamp((t - 64) / 16F, 0F, 1F);
                    Vec3 close = b.add(side.scale(9)).add(right.scale(-2)).add(0, 5, 0);
                    eye = close.lerp(player.add(0, 1.62, 0), easeInOut(Math.max(0F, (k - 0.6F) / 0.4F)));
                    look = b.add(0, 11.5, 0);
                }
            }
            case PHASE -> {                         // slow orbit, rising, ending on the face
                float k = t / HollowWardenEntity.TRANSITION_TICKS;
                float a = -0.6F + k * 2.4F;
                Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                eye = b.add(dir.scale(20 - 6 * k)).add(0, 4 + 8 * k, 0);
                look = b.add(0, 7 + 3 * k, 0);
                if (k > 0.9F) eye = eye.lerp(player.add(0, 1.62, 0), (k - 0.9F) * 10F);
            }
            default -> {                            // DEATH
                if (t < 80) {                       // a full turn around it while the stones are torn out
                    float a = t / 80F * Mth.TWO_PI;
                    Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                    eye = b.add(dir.scale(22)).add(0, 6 + t * 0.06F, 0);
                    look = b.add(0, 8 + t * 0.05F, 0);
                } else if (t < 140) {               // it sinks: high angle, pushing in
                    float k = (t - 80) / 60F;
                    eye = b.add(side.scale(16 - 6 * k)).add(right.scale(5)).add(0, 16 - 4 * k, 0);
                    look = b.add(0, 6 - 2 * k, 0);
                } else if (t < 176) {               // implosion: tight on the heart, then the blast pushes us back
                    float k = Mth.clamp((t - 140) / 32F, 0F, 1F), blast = Mth.clamp((t - 172) / 4F, 0F, 1F);
                    eye = b.add(side.scale(8 + 14 * blast)).add(0, 6 + 3 * blast, 0);
                    look = b.add(0, 6.5 - k, 0);
                } else if (w.corpseState() == 0) {   // the blast settles; it is still on its knees
                    eye = b.add(side.scale(18)).add(right.scale(4)).add(0, 7, 0);
                    look = b.add(0, 4, 0);
                } else {
                    Vec3 fwd = Vec3.directionFromRotation(0, w.getYRot());
                    Vec3 rgt = new Vec3(-fwd.z, 0, fwd.x);
                    Vec3 want, at;
                    if (w.corpseState() == 5) {      // staggering: tracked from beside and a little ahead
                        want = b.add(rgt.scale(11)).add(fwd.scale(5)).add(0, 5, 0);
                        at = b.add(0, 5, 0).add(fwd.scale(2));
                    } else {                         // the fall into the throne, held, then back to the player
                        float back = Mth.clamp((w.corpseTicks() - HollowWardenEntity.SIT_TICKS - 30) / 16F, 0F, 1F);
                        want = b.add(fwd.scale(13)).add(rgt.scale(4)).add(0, 4.5, 0).lerp(player.add(0, 1.62, 0), easeInOut(back));
                        at = b.add(0, 3.2, 0);
                    }
                    Vec3 was = cam.position().add(0, cam.getEyeHeight(), 0);
                    eye = was.distanceTo(want) > 40 ? want : was.lerp(want, 0.12);
                    look = at;
                }
            }
        }
        // the framing point sits high above the boss; under a low ceiling or against a wall it lands inside stone, and
        // a camera pulled toward it ends up in the block (black frames). Bring it back along the ray from the chest.
        look = CineCam.reach(w.level(), b.add(0, 1.5, 0), look, cam);
        // keep the shot clear of the temple's statues and walls: pull in front of whatever blocks the view (eased),
        // fading out while the camera hands back to the player's own eyes
        var hit = w.level().clip(new net.minecraft.world.level.ClipContext(look, eye, net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, cam));
        double len = Math.max(0.01, eye.distanceTo(look));
        double want = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 1 : Mth.clamp((hit.getLocation().distanceTo(look) - 0.6) / len, 0.15, 1);
        double near = eye.distanceTo(player.add(0, 1.62, 0));
        if (near < 4) want = Mth.lerp(1 - near / 4, want, 1);
        clip += (float) ((want - clip) * (want < clip ? 0.5 : 0.12));
        eye = look.add(eye.subtract(look).scale(clip));
        if (shake > 0.02F) {
            eye = eye.add((Math.random() - 0.5) * shake, (Math.random() - 0.5) * shake, (Math.random() - 0.5) * shake);
        }
        eye = CineCam.air(w.level(), eye, look);
        Vec3 d = look.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        cam.xo = cam.getX();
        cam.yo = cam.getY();
        cam.zo = cam.getZ();
        cam.xOld = cam.getX();
        cam.yOld = cam.getY();
        cam.zOld = cam.getZ();
        cam.yRotO = cam.getYRot();
        cam.xRotO = cam.getXRot();
        cam.setPos(eye.x, eye.y - cam.getEyeHeight(), eye.z);
        float ny = cam.yRotO + Mth.wrapDegrees(yaw - cam.yRotO);
        cam.setYRot(ny);
        cam.setXRot(pitch);
        cam.setYHeadRot(ny);
    }

    private static float easeInOut(float x) {
        x = Mth.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

    // ------------------------------------------------------------------ HUD: hidden, letterbox, captions
    /** See-through screen that owns the film: draws the letterbox over a hidden HUD, blocks input, Esc skips. */
    static final class Film extends Screen {
        Film() { super(Component.empty()); }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}
        @Override public void render(GuiGraphics g, int mx, int my, float pt) { draw(g); }
        @Override public void onClose() { super.onClose(); stop(); }
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (scene == null) return;
        e.setFOV(scene == Scene.DEATH && sceneTick > 140 && sceneTick < 172 ? 50 : 62);
    }

    /** After the film: the bars fade out over the returning HUD. */
    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post e) {
        if (scene == null) draw(e.getGuiGraphics());
    }

    private static void draw(GuiGraphics g) {
        if (bars <= 0.01F) return;
        var mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        int bh = (int) (h * 0.11F * easeInOut(bars));
        g.fill(0, 0, w, bh, 0xFF000000);
        g.fill(0, h - bh, w, h, 0xFF000000);
        if (scene == null) return;
        Font f = mc.font;
        String cap = switch (scene) {
            case INTRO -> sceneTick > 30 ? Component.translatableWithFallback("boss.infinity.hollow_warden.intro", "The scar left by the six stones awakens.").getString() : "";
            case PHASE -> sceneTick > 20 ? Component.translatableWithFallback("boss.infinity.hollow_warden.phase", "The residue of the stones answers its call.").getString() : "";
            case DEATH -> sceneTick > 20 && sceneTick < 170 ? Component.translatableWithFallback("boss.infinity.hollow_warden.death", "What the stones left behind returns to nothing.").getString() : "";
        };
        if (!cap.isEmpty()) {
            int a = (int) (255 * Mth.clamp((sceneTick % 1000) / 20F, 0F, 1F) * bars);
            g.drawString(f, cap, w / 2 - f.width(cap) / 2, h - bh / 2 - 4, (a << 24) | 0xC8B898, false);
        }
        if (scene == Scene.INTRO && sceneTick >= 40) {
            var boss = mc.level.getEntity(bossId);
            if (boss != null) HollowWardenBossBar.titleCard(g, f, boss.getDisplayName().getString(), (sceneTick - 40) * 140F / 40F * 0.6F);
        }
        if (scene == Scene.DEATH && sceneTick >= 172 && sceneTick < 190) {            // white-out of the blast
            float k = 1F - (sceneTick - 172) / 18F;
            g.fill(0, 0, w, h, ((int) (255 * k) << 24) | 0xFFFFFF);
        }
        if (scene == Scene.DEATH && sceneTick > 150 && sceneTick < 172) {             // the world darkens before it
            float k = (sceneTick - 150) / 22F;
            g.fill(0, bh, w, h - bh, ((int) (170 * k) << 24));
        }
    }
}
