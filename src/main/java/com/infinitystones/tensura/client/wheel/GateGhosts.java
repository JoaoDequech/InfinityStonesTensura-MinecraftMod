package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Players on the far side of a portal that can't be rendered live (another dimension, or beyond the client's chunks):
 * the server sends who stands there ({@link GatePayloads.GatePeers}); they are drawn as real player models with their
 * skins into an off-screen image with a clear background, which {@link GateRift} lays over the tunnel inside the tear.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GateGhosts {
    private static final long STALE_MS = 1000;

    private record Seen(List<GatePayloads.Peer> peers, long at) {}
    private static final Map<String, Seen> SEEN = new HashMap<>();
    private static final Map<UUID, RemotePlayer> BODIES = new HashMap<>();
    static ShaderInstance shader;
    private static TextureTarget target;

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), InfinityStones.id("gate_ghost"), DefaultVertexFormat.POSITION_COLOR), s -> shader = s);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { SEEN.clear(); BODIES.clear(); }

    static void receive(GatePayloads.GatePeers m) {
        SEEN.put(m.gate() + (m.aroundFrom() ? ":from" : ":to"), new Seen(m.peers(), System.currentTimeMillis()));
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (GatePayloads.Peer p : m.peers()) { // advance each body's walk cycle as updates arrive (every 3 ticks)
            RemotePlayer b = body(mc, p);
            for (int i = 0; i < 3; i++) { b.walkAnimation.update(p.walk(), 0.4F); b.tickCount++; }
        }
    }

    /** Fresh peers around the given end ("<uuid>:from" / ":to"), or null. */
    static List<GatePayloads.Peer> around(String end) {
        Seen s = SEEN.get(end);
        if (s == null || System.currentTimeMillis() - s.at() > STALE_MS) return null;
        return s.peers().isEmpty() ? null : s.peers();
    }

    static RenderTarget target() { return target; }

    private static RemotePlayer body(Minecraft mc, GatePayloads.Peer p) {
        RemotePlayer b = BODIES.get(p.id());
        if (b == null || b.level() != mc.level) {
            b = new RemotePlayer(mc.level, new GameProfile(p.id(), p.name())); // skin comes from the tab list entry
            BODIES.put(p.id(), b);
        }
        return b;
    }

    /**
     * Draws the peers standing around "there" as if seen through the portal at "here": each one is placed at
     * here + (its offset from there), viewed by the real camera with the near plane cut at the portal (proj is oblique).
     */
    static void render(Minecraft mc, List<GatePayloads.Peer> peers, BlockPos here, Vec3 cam, Matrix4f view, Matrix4f proj, float pt) {
        var window = mc.getWindow();
        int w = window.getWidth(), h = window.getHeight();
        if (target == null || target.width != w || target.height != h) {
            if (target != null) target.destroyBuffers();
            target = new TextureTarget(w, h, true, Minecraft.ON_OSX);
        }
        Matrix4f oldProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSort = RenderSystem.getVertexSorting();
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        var dispatcher = mc.getEntityRenderDispatcher();
        boolean shadows = mc.options.entityShadows().get();
        target.setClearColor(0, 0, 0, 0);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        mv.pushMatrix();
        try {
            mv.identity().mul(view);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
            Lighting.setupLevel();
            dispatcher.setRenderShadow(false); // a shadow would land on this side's blocks
            var buf = mc.renderBuffers().bufferSource();
            PoseStack ps = new PoseStack();
            for (GatePayloads.Peer p : peers) {
                if (mc.player != null && p.id().equals(mc.player.getUUID())) continue;
                RemotePlayer b = body(mc, p);
                double x = here.getX() + p.dx(), y = here.getY() + p.dy(), z = here.getZ() + p.dz();
                b.setPos(x, y, z);
                b.xo = x; b.yo = y; b.zo = z;
                b.setYRot(p.body()); b.yRotO = p.body();
                b.yBodyRot = p.body(); b.yBodyRotO = p.body();
                b.yHeadRot = p.head(); b.yHeadRotO = p.head();
                b.setXRot(p.pitch()); b.xRotO = p.pitch();
                b.setPose(p.crouch() ? Pose.CROUCHING : Pose.STANDING);
                dispatcher.render(b, x - cam.x, y - cam.y, z - cam.z, p.body(), pt, ps, buf, LightTexture.FULL_BRIGHT);
            }
            buf.endBatch();
        } finally {
            dispatcher.setRenderShadow(shadows);
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(oldProj, oldSort);
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private GateGhosts() {}
}
