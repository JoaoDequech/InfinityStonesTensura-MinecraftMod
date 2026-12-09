package com.infinitystones.tensura.entity.boss.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.entity.boss.ClockmakerEntity;
import com.infinitystones.tensura.entity.boss.RiftWardenEntity;
import com.infinitystones.tensura.entity.boss.CrimsonWeaverEntity;
import com.infinitystones.tensura.entity.boss.WhisperingOracleEntity;
import com.infinitystones.tensura.entity.boss.TitanEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
 * Camera films for the stone guardians (Titan, Clockmaker): entrance, phase break and death, same rules as the
 * Hollow Warden's (client only, letterbox, every HUD hidden, Esc skips, each shot a function of the scene tick so
 * everyone in range sees the same film). The Titan is filmed low and heavy; the Clockmaker from above, around his
 * dial, and his phase orbit runs backwards.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class StoneBossCinematic {
    private StoneBossCinematic() {}

    enum Scene { INTRO, PHASE, DEATH, RELEASE }

    private static Scene scene;
    private static int bossId = -1, sceneTick, sceneLen;
    private static boolean clock, rift, weaver, oracle;              // which boss: Clockmaker, Rift Warden or (neither) Titan
    private static ArmorStand cam;
    private static float bars, shake, clip = 1F, yawOff, lift;
    private static boolean hudWasHidden;
    private static final float RANGE = 96F;
    private static int lastIntro = -1, lastPhase = -1, lastDeath = -1;
    /** Game time the last entrance film started (the boss bars skip their own title card after one). */
    static long introAt = -1000;

    /** The stone's flight: from, altar, hang / flight ticks, its colour. */
    private static Vec3 relFrom, relTo;
    private static int relHold, relDur, relColor;

    static boolean active() { return scene != null; }

    /**
     * Server says a stone just broke out of its guardian: the film carries straight on from the death shot (or starts
     * now) and follows it to its altar, staying there while the lock gives way.
     */
    public static void release(com.infinitystones.tensura.skill.ability.extra.fx.FxNet.Fx m) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.player.position().distanceTo(m.a()) > RANGE) return;
        relFrom = m.a(); relTo = m.b(); relHold = (int) m.size(); relDur = (int) m.extra(); relColor = m.color();
        if (scene == null) {
            if (HollowWardenCinematic.active()) return;
            clip = 1F; yawOff = 0; lift = 0;
            cam = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            cam.setInvisible(true);
            hudWasHidden = mc.options.hideGui;
            scene = Scene.RELEASE; sceneTick = 0; sceneLen = m.life();
            placeRelease(mc.player.position());
            placeRelease(mc.player.position());
            mc.setCameraEntity(cam);
            mc.options.hideGui = true;
            mc.setScreen(new Film());
            GLFW.glfwSetInputMode(mc.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
        } else {                                     // cut from the death film without letting go of the camera
            scene = Scene.RELEASE; sceneTick = 0; sceneLen = m.life(); yawOff = 0; lift = 0;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { if (scene != null) stop(); return; }
        bars = Mth.approach(bars, scene != null ? 1F : 0F, 0.08F);
        shake *= 0.85F;
        if (scene == null) {
            if (HollowWardenCinematic.active()) return;
            for (var en : mc.level.entitiesForRendering()) {
                if (en.distanceTo(mc.player) > RANGE) continue;
                if (en instanceof TitanEntity t) {
                    if (t.isDeadOrDying() && lastDeath != t.getId()) { start(t, false, Scene.DEATH, TitanEntity.DEATH_TICKS, t.deathTime); break; }
                    if (t.attack() == TitanEntity.ATK_BREAK && t.frozen() > 40 && lastPhase != t.getId()) { start(t, false, Scene.PHASE, TitanEntity.BREAK_TICKS, TitanEntity.BREAK_TICKS - t.frozen()); break; }
                    if (t.attack() == TitanEntity.ATK_INTRO && t.frozen() > 8 && lastIntro != t.getId()) { start(t, false, Scene.INTRO, TitanEntity.INTRO_TICKS, TitanEntity.INTRO_TICKS - t.frozen()); break; }
                } else if (en instanceof ClockmakerEntity c) {
                    if (c.isDeadOrDying() && lastDeath != c.getId()) { start(c, true, Scene.DEATH, ClockmakerEntity.DEATH_TICKS, c.deathTime); break; }
                    if (c.attack() == ClockmakerEntity.ATK_BREAK && c.frozen() > 35 && lastPhase != c.getId()) { start(c, true, Scene.PHASE, ClockmakerEntity.BREAK_TICKS, ClockmakerEntity.BREAK_TICKS - c.frozen()); break; }
                    if (c.attack() == ClockmakerEntity.ATK_INTRO && c.frozen() > 8 && lastIntro != c.getId()) { start(c, true, Scene.INTRO, ClockmakerEntity.INTRO_TICKS, ClockmakerEntity.INTRO_TICKS - c.frozen()); break; }
                } else if (en instanceof WhisperingOracleEntity r && !r.isCopy()) {
                    if (r.isDeadOrDying() && lastDeath != r.getId()) { start(r, 4, Scene.DEATH, WhisperingOracleEntity.DEATH_TICKS, r.deathTime); break; }
                    if (r.attack() == WhisperingOracleEntity.ATK_BREAK && r.frozen() > 35 && lastPhase != r.getId()) { start(r, 4, Scene.PHASE, WhisperingOracleEntity.BREAK_TICKS, WhisperingOracleEntity.BREAK_TICKS - r.frozen()); break; }
                    if (r.attack() == WhisperingOracleEntity.ATK_INTRO && r.frozen() > 8 && lastIntro != r.getId()) { start(r, 4, Scene.INTRO, WhisperingOracleEntity.INTRO_TICKS, WhisperingOracleEntity.INTRO_TICKS - r.frozen()); break; }
                } else if (en instanceof CrimsonWeaverEntity r) {
                    if (r.isDeadOrDying() && lastDeath != r.getId()) { start(r, 3, Scene.DEATH, CrimsonWeaverEntity.DEATH_TICKS, r.deathTime); break; }
                    if (r.attack() == CrimsonWeaverEntity.ATK_BREAK && r.frozen() > 35 && lastPhase != r.getId()) { start(r, 3, Scene.PHASE, CrimsonWeaverEntity.BREAK_TICKS, CrimsonWeaverEntity.BREAK_TICKS - r.frozen()); break; }
                    if (r.attack() == CrimsonWeaverEntity.ATK_INTRO && r.frozen() > 8 && lastIntro != r.getId()) { start(r, 3, Scene.INTRO, CrimsonWeaverEntity.INTRO_TICKS, CrimsonWeaverEntity.INTRO_TICKS - r.frozen()); break; }
                } else if (en instanceof RiftWardenEntity r) {
                    if (r.isDeadOrDying() && lastDeath != r.getId()) { start(r, 2, Scene.DEATH, RiftWardenEntity.DEATH_TICKS, r.deathTime); break; }
                    if (r.attack() == RiftWardenEntity.ATK_BREAK && r.frozen() > 35 && lastPhase != r.getId()) { start(r, 2, Scene.PHASE, RiftWardenEntity.BREAK_TICKS, RiftWardenEntity.BREAK_TICKS - r.frozen()); break; }
                    if (r.attack() == RiftWardenEntity.ATK_INTRO && r.frozen() > 8 && lastIntro != r.getId()) { start(r, 2, Scene.INTRO, RiftWardenEntity.INTRO_TICKS, RiftWardenEntity.INTRO_TICKS - r.frozen()); break; }
                }
            }
            return;
        }
        if (scene == Scene.RELEASE) {
            sceneTick++;
            if (sceneTick >= sceneLen || !(mc.screen instanceof Film)) { stop(); return; }
            if (sceneTick == relHold) shake = 0.7F;
            placeRelease(mc.player.position());
            return;
        }
        var boss = mc.level.getEntity(bossId) instanceof LivingEntity l ? l : null;
        sceneTick++;
        if (boss == null && scene == Scene.DEATH && sceneTick > sceneLen - 15 && sceneTick < sceneLen + 10 && mc.screen instanceof Film) return;   // body gone: wait for the release film
        if (boss == null || sceneTick >= sceneLen + 10 || !(mc.screen instanceof Film)) { stop(); return; }
        if (sceneTick >= sceneLen) return;
        if (rift && scene == Scene.PHASE && sceneTick == 40) shake = 0.9F;
        if (rift && scene == Scene.DEATH && sceneTick == RiftWardenEntity.DEATH_TICKS - 10) shake = 0.8F;
        if (!clock && !rift && scene == Scene.INTRO && sceneTick == 50) shake = 1.2F;          // the chains snap
        if (!clock && !rift && scene == Scene.PHASE && sceneTick == 30) shake = 1F;
        if (!clock && !rift && scene == Scene.DEATH && sceneTick == TitanEntity.DEATH_TICKS - 10) shake = 1.4F;
        if (clock && scene == Scene.DEATH && sceneTick == ClockmakerEntity.DEATH_TICKS - 10) shake = 0.8F;
        place(boss, mc.player.position());
    }

    private static void start(LivingEntity b, boolean isClock, Scene s, int total, int at) { start(b, isClock ? 1 : 0, s, total, at); }

    /** kind: 0 Titan, 1 Clockmaker, 2 Rift Warden, 3 Crimson Weaver, 4 Whispering Oracle (both float: they share the Rift Warden's camera). */
    private static void start(LivingEntity b, int kind, Scene s, int total, int at) {
        var mc = Minecraft.getInstance();
        scene = s; clock = kind == 1; weaver = kind == 3; oracle = kind == 4; rift = kind == 2 || weaver || oracle; bossId = b.getId();
        sceneLen = total; sceneTick = Math.max(0, at);
        switch (s) {
            case INTRO -> { lastIntro = b.getId(); introAt = mc.level.getGameTime(); }
            case PHASE -> lastPhase = b.getId();
            case DEATH -> lastDeath = b.getId();
        }
        clip = 1F; yawOff = 0; lift = 0;
        cam = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
        cam.setInvisible(true);
        place(b, mc.player.position());
        place(b, mc.player.position());             // twice: no interpolation from the origin
        mc.setCameraEntity(cam);
        hudWasHidden = mc.options.hideGui;
        mc.options.hideGui = true;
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

    private static void place(LivingEntity w, Vec3 player) {
        if (cam == null) return;
        Vec3 b = w.position();
        Vec3 side = player.subtract(b).multiply(1, 0, 1);
        if (side.lengthSqr() < 1) side = new Vec3(0, 0, 1);
        side = side.normalize();
        Vec3 right = new Vec3(-side.z, 0, side.x);
        Vec3 me = player.add(0, 1.62, 0);
        float t = sceneTick, k = t / sceneLen;
        Vec3 eye, look;
        if (rift) {                                  // the Rift Warden: level with her, floating; space turns around her
            switch (scene) {
                case INTRO -> {
                    if (t < 50) {                    // face-on as she comes out of the rift, pushing in slowly
                        float q = t / 50F;
                        eye = b.add(side.scale(14 - 6 * q)).add(right.scale(1.5)).add(0, 2.6, 0);
                        look = b.add(0, 2.8, 0);
                    } else if (t < 80) {             // a quarter arc round to her back: the tesseract unfolding
                        float q = ease((t - 50) / 30F), a = q * Mth.PI * 0.7F;
                        Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                        eye = b.add(dir.scale(8)).add(0, 2.6 + 2.4 * q, 0);
                        look = b.add(0, 3.2, 0);
                    } else {
                        float q = (t - 80) / 20F;
                        Vec3 dir = side.scale(Mth.cos(Mth.PI * 0.7F)).add(right.scale(Mth.sin(Mth.PI * 0.7F)));
                        eye = b.add(dir.scale(8)).add(0, 5, 0).lerp(me, ease(q));
                        look = b.add(0, 3, 0);
                    }
                }
                case PHASE -> {                      // a full turn around her, close, the camera rising and falling
                    float a = k * Mth.TWO_PI;
                    Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                    eye = b.add(dir.scale(7 + 2 * Mth.sin(k * Mth.PI))).add(0, 2.5 + 2.5 * Mth.sin(a), 0);
                    look = b.add(0, 2.8, 0);
                    if (k > 0.86F) eye = eye.lerp(me, (k - 0.86F) / 0.14F);
                }
                default -> {                         // DEATH: she drifts up and comes apart; the camera falls away below
                    float q = ease(k);
                    eye = b.add(side.scale(7 + 5 * q)).add(right.scale(-2 - 2 * q)).add(0, 1.5 - q, 0);
                    look = b.add(0, 3 + q * 2, 0);
                    if (k > 0.9F) eye = eye.lerp(me, (k - 0.9F) / 0.1F);
                }
            }
        } else if (!clock) {                         // the Titan: low angles, weight, the open chest
            switch (scene) {
                case INTRO -> {
                    if (t < 50) {                    // worm's-eye, pushing in as the chains strain
                        float q = t / 50F;
                        eye = b.add(side.scale(16 - 5 * q)).add(right.scale(5 - 3 * q)).add(0, 0.6, 0);
                        look = b.add(0, 3.5 + q, 0);
                    } else {                         // the snap: crane up to the face, then back to the player
                        float q = Mth.clamp((t - 50) / 40F, 0, 1);
                        Vec3 face = b.add(side.scale(7)).add(right.scale(-2)).add(0, 4.5 + q, 0);
                        eye = face.lerp(me, ease(Math.max(0, (q - 0.65F) / 0.35F)));
                        look = b.add(0, 4.5, 0);
                    }
                }
                case PHASE -> {                      // tight on the chest plates swinging open, then a half orbit out
                    float a = -0.4F + k * 1.6F;
                    Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                    eye = b.add(dir.scale(5 + 9 * k)).add(0, 3.3 + 2 * k, 0);
                    look = b.add(0, 3.4, 0);
                    if (k > 0.88F) eye = eye.lerp(me, (k - 0.88F) / 0.12F);
                }
                default -> {                         // DEATH: he kneels, the magma cools, the stone breaks free
                    if (k < 0.6F) {
                        float a = k / 0.6F * Mth.PI;
                        Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                        eye = b.add(dir.scale(13)).add(0, 2 + k * 4, 0);
                        look = b.add(0, 2.5, 0);
                    } else {
                        float q = (k - 0.6F) / 0.4F;
                        eye = b.add(side.scale(-11 + 2 * q)).add(right.scale(-4)).add(0, 4 + 3 * q, 0).lerp(me, ease(Math.max(0, (q - 0.75F) * 4)));
                        look = b.add(0, 3.2 + 2 * q, 0);
                    }
                }
            }
        } else {                                     // the Clockmaker: from above, around the dial; time runs back
            switch (scene) {
                case INTRO -> {
                    if (t < 45) {                    // straight down on the floor clock, slowly turning with it
                        float a = t * 0.02F;
                        eye = b.add(side.scale(1.5).yRot(a)).add(0, 16 - t * 0.12F, 0);
                        look = b.add(0, 0, 0);
                    } else if (t < 80) {             // swing down to the face, the halo behind it
                        float q = (t - 45) / 35F;
                        eye = b.add(0, 10.6, 0).add(side.scale(1.5)).lerp(b.add(side.scale(6)).add(right.scale(1.5)).add(0, 4.4, 0), ease(q));
                        look = b.add(0, 4 * ease(q), 0);
                    } else {
                        float q = (t - 80) / 20F;
                        eye = b.add(side.scale(6)).add(right.scale(1.5)).add(0, 4.4, 0).lerp(me, ease(q));
                        look = b.add(0, 4.2, 0);
                    }
                }
                case PHASE -> {                      // an orbit that runs counter-clockwise, rising
                    float a = 1.2F - k * 2.6F;
                    Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                    eye = b.add(dir.scale(11 - 3 * k)).add(0, 3 + 5 * k, 0);
                    look = b.add(0, 3.8, 0);
                    if (k > 0.85F) eye = eye.lerp(me, (k - 0.85F) / 0.15F);
                }
                default -> {                         // DEATH: the gears fall apart under a camera that stops dead
                    if (k < 0.5F) {
                        float a = -k * 2 * Mth.PI * 0.75F;
                        Vec3 dir = side.scale(Mth.cos(a)).add(right.scale(Mth.sin(a)));
                        eye = b.add(dir.scale(10)).add(0, 3.5, 0);
                        look = b.add(0, 3.6, 0);
                    } else {
                        float q = (k - 0.5F) / 0.5F;
                        eye = b.add(side.scale(4 + 6 * q)).add(0, 7 + 6 * q, 0).lerp(me, ease(Math.max(0, (q - 0.8F) * 5)));
                        look = b.add(0, 2 - q, 0);
                    }
                }
            }
        }
        frame(w.level(), b, eye, look, me);
    }

    /** Where the stone is at film tick t: the same path the server flies it (StoneSeats.tickFlights). */
    private static Vec3 stoneAt(float t) {
        Vec3 lift = relFrom.add(0, 3, 0);
        if (t <= relHold) return relFrom.lerp(lift, ease(t / relHold));
        float k = ease((t - relHold) / relDur);
        double arc = Math.min(12, lift.distanceTo(relTo) * 0.25) * Math.sin(Math.PI * k);
        return lift.lerp(relTo, k).add(0, arc, 0);
    }

    private static void placeRelease(Vec3 player) {
        if (cam == null) return;
        Vec3 me = player.add(0, 1.62, 0);
        float t = sceneTick;
        Vec3 side = player.subtract(relFrom).multiply(1, 0, 1);
        if (side.lengthSqr() < 1) side = new Vec3(0, 0, 1);
        side = side.normalize();
        Vec3 eye, look, pivot;
        if (t <= relHold) {                          // close on the stone hanging over the body, gathering light
            Vec3 st = stoneAt(t);
            eye = st.add(side.scale(6 - 1.5 * t / relHold)).add(0, 0.5, 0);
            look = st; pivot = st;
        } else if (t <= relHold + relDur) {          // chase it: behind and above, looking down its path
            Vec3 st = stoneAt(t), ahead = stoneAt(Math.min(t + 6, relHold + relDur));
            Vec3 dir = ahead.subtract(st);
            dir = dir.lengthSqr() < 1e-4 ? side.scale(-1) : dir.normalize();
            eye = st.subtract(dir.scale(5.5)).add(0, 2.2, 0);
            look = st.lerp(ahead, 0.5); pivot = st;
        } else {                                     // the altar: a slow turn round it while the lock gives way
            float q = (t - relHold - relDur) / Math.max(1F, sceneLen - relHold - relDur);
            float a = q * 1.6F;
            Vec3 r = side.yRot(a);
            eye = relTo.add(r.scale(8 - 2 * q)).add(0, 3.5 - q, 0);
            look = relTo.add(0, 1.5, 0); pivot = relTo;
            if (q > 0.82F) eye = eye.lerp(me, ease((q - 0.82F) / 0.18F));
        }
        frame(Minecraft.getInstance().level, pivot, eye, look, me);
    }

    private static void frame(net.minecraft.world.level.Level level, Vec3 b, Vec3 eye, Vec3 look, Vec3 me) {
        // a wall or pillar in the way: swing round the boss (and up) to the nearest clear angle, kept for the rest of
        // the scene, so the shot never collapses into the model; the eased pull-in below only handles what is left
        if (eye.distanceTo(me) > 4) {
            Vec3 raw = eye;
            eye = orbit(b, raw, yawOff, lift);
            if (blocked(level, look, eye)) {
                search:
                for (float up : new float[]{0, 3, 6})
                    for (int i = 0; i <= 6; i++)
                        for (int sg = 1; sg >= -1; sg -= 2) {
                            float off = yawOff + sg * i * 0.5236F;
                            Vec3 c = orbit(b, raw, off, up);
                            if (!blocked(level, look, c)) { yawOff = off; lift = up; eye = c; break search; }
                        }
            }
        }
        // pull in front of walls and pillars that block the shot (eased), fading out on the hand-back
        var hit = level.clip(new net.minecraft.world.level.ClipContext(look, eye, net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, cam));
        double len = Math.max(0.01, eye.distanceTo(look));
        double want = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 1 : Mth.clamp((hit.getLocation().distanceTo(look) - 0.6) / len, 0.15, 1);
        double near = eye.distanceTo(me);
        if (near < 4) want = Mth.lerp(1 - near / 4, want, 1);
        clip += (float) ((want - clip) * (want < clip ? 0.5 : 0.12));
        eye = look.add(eye.subtract(look).scale(clip));
        if (shake > 0.02F) eye = eye.add((Math.random() - 0.5) * shake, (Math.random() - 0.5) * shake, (Math.random() - 0.5) * shake);
        eye = CineCam.air(level, eye, look);             // never end a frame inside a block (renders black)
        Vec3 d = look.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        cam.xo = cam.xOld = cam.getX();
        cam.yo = cam.yOld = cam.getY();
        cam.zo = cam.zOld = cam.getZ();
        cam.yRotO = cam.getYRot();
        cam.xRotO = cam.getXRot();
        cam.setPos(eye.x, eye.y - cam.getEyeHeight(), eye.z);
        float ny = cam.yRotO + Mth.wrapDegrees(yaw - cam.yRotO);
        cam.setYRot(ny);
        cam.setXRot(pitch);
        cam.setYHeadRot(ny);
    }

    private static Vec3 orbit(Vec3 b, Vec3 eye, float off, float up) {
        return b.add(eye.subtract(b).yRot(off)).add(0, up, 0);
    }

    private static boolean blocked(net.minecraft.world.level.Level level, Vec3 look, Vec3 eye) {
        return level.clip(new net.minecraft.world.level.ClipContext(look, eye, net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, cam)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private static int lighten(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return (r + (255 - r) * 3 / 5) << 16 | (g + (255 - g) * 3 / 5) << 8 | (b + (255 - b) * 3 / 5);
    }

    private static float ease(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }

    static final class Film extends Screen {
        Film() { super(Component.empty()); }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}
        @Override public void render(GuiGraphics g, int mx, int my, float pt) { draw(g, pt); }
        @Override public void onClose() { super.onClose(); stop(); }
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (scene != null) e.setFOV(clock && scene == Scene.INTRO && sceneTick < 45 ? 55 : 62);
    }

    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post e) {
        if (scene == null) draw(e.getGuiGraphics(), 0);
    }

    private static void draw(GuiGraphics g, float pt) {
        if (bars <= 0.01F) return;
        var mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        int bh = (int) (h * 0.11F * ease(bars));
        g.fill(0, 0, w, bh, 0xFF000000);
        g.fill(0, h - bh, w, h, 0xFF000000);
        if (scene == null) return;
        String id = oracle ? "whispering_oracle" : weaver ? "crimson_weaver" : rift ? "rift_warden" : clock ? "clockmaker" : "titan";
        String key = scene == Scene.RELEASE ? (sceneTick > relHold + relDur ? "boss.infinity.release.free" : "boss.infinity.release.flight")
                : "boss.infinity." + id + "." + scene.name().toLowerCase();
        String cap = sceneTick > 16 && sceneTick < sceneLen - 6 ? Component.translatableWithFallback(key, "").getString() : "";
        if (!cap.isEmpty()) {
            int a = (int) (255 * Mth.clamp((sceneTick - 16) / 20F, 0F, 1F) * bars);
            g.drawString(mc.font, cap, w / 2 - mc.font.width(cap) / 2, h - bh / 2 - 4, (a << 24) | (scene == Scene.RELEASE ? lighten(relColor) : oracle ? 0xFFF0B0 : weaver ? 0xFFB8C0 : rift ? 0xBFE0FF : clock ? 0xC8FFD6 : 0xE0B8FF), false);
        }
        if (scene == Scene.INTRO && sceneTick >= 20) {
            Font f = mc.font;
            float age = (sceneTick - 20 + pt) * 1.4F;
            if (oracle) WhisperingOracleBossBar.titleCard(g, f, w, h, age);
            else if (weaver) CrimsonWeaverBossBar.titleCard(g, f, w, h, age);
            else if (rift) RiftWardenBossBar.titleCard(g, f, w, h, age);
            else if (clock) ClockmakerBossBar.titleCard(g, f, w, h, age);
            else TitanBossBar.titleCard(g, f, w, h, age);
        }
        if (scene == Scene.RELEASE && sceneTick > relHold - 6 && sceneTick < relHold + 8) {   // the burst as it leaves
            float q = (sceneTick - (relHold - 6)) / 14F;
            g.fill(0, 0, w, h, ((int) (170 * Mth.sin(q * Mth.PI)) << 24) | 0xFFFFFF);
        }
        if (scene == Scene.DEATH && sceneTick > sceneLen - 12) {                     // white-out of the release
            float q = (sceneTick - (sceneLen - 12)) / 12F;
            g.fill(0, 0, w, h, ((int) (200 * Mth.sin(q * Mth.PI)) << 24) | (oracle ? 0xFFF8E0 : weaver ? 0xFFE4E4 : rift ? 0xE0ECFF : clock ? 0xE8FFF0 : 0xF0E0FF));
        }
    }
}
