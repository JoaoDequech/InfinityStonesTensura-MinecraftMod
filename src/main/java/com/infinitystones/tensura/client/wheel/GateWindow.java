package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.io.IOException;

/**
 * The live window: before each frame, the world is rendered from a second camera placed at the other end of the
 * nearest portal (same offset and rotation as the player's camera, near plane cut at the portal), into an off-screen
 * target; {@link GateRift} then draws that image inside the tear, so you see the destination through it.
 * Vanilla + NeoForge only. Turns itself off for the session on any error, and while a shader pack is active.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GateWindow {
    private static final Logger LOG = LoggerFactory.getLogger("infinity/gate-window");
    private static final double RANGE = 40;

    static ShaderInstance shader;
    private static TextureTarget target;
    private static boolean broken, rendering;
    /** Which gate end was rendered this frame ("<uuid>:from" / ":to"), or null (the nearest one). */
    static String shown;
    /** Every end that got a window this frame (the nearest {@link #MAX_WINDOWS}), each with its own image. */
    static final java.util.Map<String, TextureTarget> SHOWN = new java.util.HashMap<>();
    private static final java.util.Map<String, TextureTarget> TARGETS = new java.util.HashMap<>();
    /** User choice 09/12: the three nearest portals show the far side; the rest keep the tunnel. */
    static final int MAX_WINDOWS = 3;
    /** Which gate end got the far-side players image this frame (see {@link GateGhosts}), or null. */
    static String ghost;
    private static Field mainTarget;
    private static Method getFov;

    static boolean rendering() { return rendering; }

    /**
     * Sodium/Embeddium keep one chunk visibility set per frame: a second world render from the portal camera leaves the
     * player's own view culled for that camera (black screen) and breaks particles. With them, portals show the
     * far-side players instead of the full live view.
     */
    private static final boolean SODIUM = net.neoforged.fml.ModList.get().isLoaded("sodium") || net.neoforged.fml.ModList.get().isLoaded("embeddium");

    static RenderTarget target() { return target; }
    /** The window image of one portal end, or null if it got none this frame. */
    static RenderTarget target(String end) { return SHOWN.get(end); }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), InfinityStones.id("gate_window"), DefaultVertexFormat.POSITION_COLOR), s -> shader = s);
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Pre e) {
        shown = null;
        ghost = null;
        SHOWN.clear();
        Minecraft mc = Minecraft.getInstance();
        if (broken || shader == null || mc.level == null || mc.player == null || mc.isPaused() && !mc.isSingleplayer() || shaderPack()) return;
        var gates = GateClientState.gates();
        if (gates.isEmpty()) return;
        Entity eye = mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 camPos = eye.getEyePosition(pt);
        String dim = mc.level.dimension().location().toString();
        // the nearest ends in this dimension (their other ends may be anywhere), closest first
        record End(GatePayloads.GateSync g, boolean from, double d) {}
        java.util.List<End> ends = new java.util.ArrayList<>();
        for (GatePayloads.GateSync g : gates) {
            if (g.dimFrom().equals(dim)) { double df = camPos.distanceToSqr(Vec3.atBottomCenterOf(g.from()).add(0, 1.7, 0)); if (df < RANGE * RANGE) ends.add(new End(g, true, df)); }
            if (g.dimTo().equals(dim)) { double dt = camPos.distanceToSqr(Vec3.atBottomCenterOf(g.to()).add(0, 1.7, 0)); if (dt < RANGE * RANGE) ends.add(new End(g, false, dt)); }
        }
        if (ends.isEmpty()) return;
        ends.sort(java.util.Comparator.comparingDouble(End::d));
        for (int i = 0; i < Math.min(MAX_WINDOWS, ends.size()); i++) {
            End en = ends.get(i);
            target = TARGETS.computeIfAbsent(en.g().id() + (en.from() ? ":from" : ":to"), k -> null);
            String done = one(mc, eye, pt, camPos, en.g(), en.from(), i == 0);
            if (done != null) { SHOWN.put(done, target); if (i == 0) shown = done; }
            if (target != null) TARGETS.put(en.g().id() + (en.from() ? ":from" : ":to"), target);
        }
        TARGETS.keySet().removeIf(k -> { boolean gone = ends.stream().noneMatch(en -> (en.g().id() + (en.from() ? ":from" : ":to")).equals(k));
            if (gone && TARGETS.get(k) != null) TARGETS.get(k).destroyBuffers(); return gone; });
    }

    /** Renders the far side of one portal end into {@link #target}; returns its key when a window image was made. */
    private static String one(Minecraft mc, Entity eye, float pt, Vec3 camPos, GatePayloads.GateSync best, boolean bestFrom, boolean nearest) {
        BlockPos here = bestFrom ? best.from() : best.to(), there = bestFrom ? best.to() : best.from();
        String key = best.id() + (bestFrom ? ":from" : ":to");
        if (com.infinitystones.tensura.compat.ImmersivePortalsCompat.portalAt(mc.level, here)) return null; // it renders the far side itself
        // live view only when the far side is in this world and within the chunks the client has
        double reach = (mc.options.getEffectiveRenderDistance() - 1) * 16.0;
        // turned rings (machine gates whose ends face different ways) can't be shown by moving the camera alone
        boolean straight = Math.abs(best.fnx() - best.tnx()) < 1e-3F && Math.abs(best.fnz() - best.tnz()) < 1e-3F;
        boolean live = nearest && !SODIUM && straight && best.dimFrom().equals(best.dimTo()) && Vec3.atLowerCornerOf(here).distanceToSqr(Vec3.atLowerCornerOf(there)) <= reach * reach;
        try {
            if (live) {
                float fnx = bestFrom ? best.tnx() : best.fnx(), fnz = bestFrom ? best.tnz() : best.fnz();
                render(mc, eye, pt, here, there, fnx, fnz);
                return key;
            } else if (GateRemote.has(best.id() + (bestFrom ? ":to" : ":from"))) {
                // other dimension / too far: the far side rebuilt from what the server sent, seen like the live view
                Camera main = mc.gameRenderer.getMainCamera();
                if (getFov == null) getFov = ObfuscationReflectionHelper.findMethod(net.minecraft.client.renderer.GameRenderer.class, "getFov", Camera.class, float.class, boolean.class);
                double fov = (double) getFov.invoke(mc.gameRenderer, main, pt, true);
                Matrix4f proj = mc.gameRenderer.getProjectionMatrix(fov);
                Matrix4f view = new Matrix4f().rotation(main.rotation().conjugate(new Quaternionf()));
                float hnx = bestFrom ? best.fnx() : best.tnx(), hnz = bestFrom ? best.fnz() : best.tnz();
                float tnx = bestFrom ? best.tnx() : best.fnx(), tnz = bestFrom ? best.tnz() : best.fnz();
                oblique(proj, view, main.getPosition(), here, hnx, hnz);
                var window = mc.getWindow();
                if (target == null || target.width != window.getWidth() || target.height != window.getHeight()) {
                    if (target != null) target.destroyBuffers();
                    target = new TextureTarget(window.getWidth(), window.getHeight(), true, Minecraft.ON_OSX);
                }
                GateRemote.render(mc, best.id() + (bestFrom ? ":to" : ":from"), here, hnx, hnz, tnx, tnz, main.getPosition(), view, proj, pt, target);
                return key;
            } else {
                // nothing received yet: draw the players standing over there, inside the tunnel
                var peers = nearest ? GateGhosts.around(best.id() + (bestFrom ? ":to" : ":from")) : null;
                if (peers == null || GateGhosts.shader == null) return null;
                Camera main = mc.gameRenderer.getMainCamera();
                if (getFov == null) getFov = ObfuscationReflectionHelper.findMethod(net.minecraft.client.renderer.GameRenderer.class, "getFov", Camera.class, float.class, boolean.class);
                double fov = (double) getFov.invoke(mc.gameRenderer, main, pt, true);
                Matrix4f proj = mc.gameRenderer.getProjectionMatrix(fov);
                Matrix4f view = new Matrix4f().rotation(main.rotation().conjugate(new Quaternionf()));
                float hnx = bestFrom ? best.fnx() : best.tnx(), hnz = bestFrom ? best.fnz() : best.tnz();
                oblique(proj, view, main.getPosition(), here, hnx, hnz);
                GateGhosts.render(mc, peers, here, main.getPosition(), view, proj, pt);
                ghost = key;
            }
        } catch (Throwable t) {
            broken = true;
            LOG.warn("Portal live view disabled for this session (falls back to the rift look)", t);
        }
        return null;
    }

    private static void render(Minecraft mc, Entity eye, float pt, BlockPos here, BlockPos there, float nx, float nz) throws Exception {
        var window = mc.getWindow();
        int w = window.getWidth(), h = window.getHeight();
        if (target == null || target.width != w || target.height != h) {
            if (target != null) target.destroyBuffers();
            target = new TextureTarget(w, h, true, Minecraft.ON_OSX);
        }
        if (mainTarget == null) mainTarget = ObfuscationReflectionHelper.findField(Minecraft.class, "mainRenderTarget");
        if (getFov == null) getFov = ObfuscationReflectionHelper.findMethod(net.minecraft.client.renderer.GameRenderer.class, "getFov", Camera.class, float.class, boolean.class);

        View cam = new View();
        cam.setup(mc.level, eye, !mc.options.getCameraType().isFirstPerson(), mc.options.getCameraType().isMirrored(), pt);
        Vec3 offset = Vec3.atLowerCornerOf(there.subtract(here));
        // a fresh Camera never ticked has eye height 0: take the real eye (or the main camera when in third person)
        Vec3 base = cam.isDetached() ? mc.gameRenderer.getMainCamera().getPosition() : eye.getEyePosition(pt);
        Vec3 pos = base.add(offset);
        cam.place(pos, cam.getYRot(), cam.getXRot());

        double fov = (double) getFov.invoke(mc.gameRenderer, cam, pt, true);
        Matrix4f proj = mc.gameRenderer.getProjectionMatrix(fov);
        Matrix4f view = new Matrix4f().rotation(cam.rotation().conjugate(new Quaternionf()));
        oblique(proj, view, pos, there, nx, nz);

        RenderTarget main = mc.getMainRenderTarget();
        Matrix4f oldProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSort = RenderSystem.getVertexSorting();
        rendering = true;
        try {
            mainTarget.set(mc, target);
            target.setClearColor(0, 0, 0, 1);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
            uncull(mc, there);
            mc.levelRenderer.prepareCullFrustum(pos, view, mc.gameRenderer.getProjectionMatrix(Math.max(fov, mc.options.fov().get())));
            mc.levelRenderer.renderLevel(mc.getTimer(), false, cam, mc.gameRenderer, mc.gameRenderer.lightTexture(), view, proj);
        } finally {
            rendering = false;
            mainTarget.set(mc, main);
            main.bindWrite(true);
            RenderSystem.setProjectionMatrix(oldProj, oldSort);
        }
    }

    /**
     * Replaces the near plane with the destination portal plane (Lengyel's oblique frustum), so whatever stands between
     * the virtual camera and the exit portal is not drawn: the window shows only what is beyond it.
     */
    private static void oblique(Matrix4f proj, Matrix4f view, Vec3 cam, BlockPos there, float nx, float nz) {
        Vec3 p0 = Vec3.atBottomCenterOf(there).add(0, 1.7, 0);
        // normal pointing away from the camera (towards the visible side)
        double s = (p0.x - cam.x) * nx + (p0.z - cam.z) * nz >= 0 ? 1 : -1;
        Vector3f n = view.transformDirection(new Vector3f((float) (nx * s), 0, (float) (nz * s)));
        Vector3f p = view.transformPosition(new Vector3f((float) (p0.x - cam.x), (float) (p0.y - cam.y), (float) (p0.z - cam.z)));
        Vector4f c = new Vector4f(n.x, n.y, n.z, -n.dot(p) + 0.05F); // a hair behind the plane
        Vector4f q = new Vector4f(
                (Math.signum(c.x) + proj.m20()) / proj.m00(),
                (Math.signum(c.y) + proj.m21()) / proj.m11(),
                -1F,
                (1F + proj.m22()) / proj.m32());
        c.mul(2F / c.dot(q));
        proj.m02(c.x).m12(c.y).m22(c.z + 1F).m32(c.w);
    }

    /**
     * The Entity Culling mod hides entities that the player's own camera can't see (behind walls): seen through the
     * portal they would be missing. Mark everything around the exit as "forced visible" for a moment.
     */
    private static void uncull(Minecraft mc, BlockPos there) {
        for (Entity en : mc.level.getEntities((Entity) null, new net.minecraft.world.phys.AABB(there).inflate(RANGE), x -> true))
            com.infinitystones.tensura.client.port.CullBypass.keep(en);
    }

    /** Iris shader pack in use (looked up by reflection; Iris is not a dependency). */
    private static boolean shaderPack() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            return (boolean) api.getMethod("isShaderPackInUse").invoke(inst);
        } catch (Throwable t) {
            return false;
        }
    }

    /** A camera we can place freely (Camera's setters are protected). */
    private static final class View extends Camera {
        void place(Vec3 pos, float yRot, float xRot) {
            setRotation(yRot, xRot);
            setPosition(pos);
        }
    }

    private GateWindow() {}
}
