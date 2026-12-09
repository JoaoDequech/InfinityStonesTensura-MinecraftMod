package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.client.port.BeamRenderType;
import com.infinitystones.tensura.compat.create.space.FoldControllerBlockEntity;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.compat.create.space.StoneSocketBlockEntity;
import com.infinitystones.tensura.compat.create.space.VoidCondenserBlockEntity;
import com.infinitystones.tensura.skill.Stone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Looking at a seated socket through Create's goggles briefly shows where its power goes: arcing beams from the stone
 * to every machine of its line in range, a pulse running down each one and a flash where it lands. Client only.
 */
public final class SocketLinkFx {
    private static final int LIFE = 44, GROW = 12;
    private static BlockPos shown;          // socket of the running burst; cleared once the player looks away
    private static int age;
    private static Vec3 from;
    private static int rgb;
    private static final List<Vec3> TARGETS = new ArrayList<>();

    private SocketLinkFx() {}

    /** An additive effect of a block entity, in that block's local space, drawn in the world pass. */
    public interface Fx { void draw(VertexConsumer vc, Matrix4f m); }
    private static final List<java.util.Map.Entry<BlockPos, Fx>> QUEUE = new ArrayList<>(), LATE = new ArrayList<>();

    /** Queued by block entity renderers each frame, drawn (and cleared) after particles. */
    public static void queue(net.minecraft.world.level.Level level, BlockPos at, Fx fx) { add(QUEUE, level, at, fx); }

    /** Like {@link #queue} but drawn last, over portals (whose window writes depth and would hide it). */
    public static void queueLate(net.minecraft.world.level.Level level, BlockPos at, Fx fx) { add(LATE, level, at, fx); }

    private static void add(List<java.util.Map.Entry<BlockPos, Fx>> q, net.minecraft.world.level.Level level, BlockPos at, Fx fx) {
        if (level != Minecraft.getInstance().level || q.size() > 512) return;   // Ponder scenes render their own copies
        q.add(java.util.Map.entry(at.immutable(), fx));
    }

    /** Client hooks of the Space line: this effect and the iris shape of ring gates. */
    public static void install() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SocketLinkFx::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SocketLinkFx::render);
        com.infinitystones.tensura.client.wheel.GateRift.IRIS = p -> {
            var l = Minecraft.getInstance().level;
            return l != null && l.getBlockEntity(p.below()) instanceof FoldControllerBlockEntity;
        };
    }

    public static void tick(ClientTickEvent.Post e) {
        FoldPortalHum.update();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { shown = null; TARGETS.clear(); return; }
        if (shown != null && age < LIFE) age++;
        HitResult hit = mc.hitResult;
        BlockPos at = hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK ? bh.getBlockPos() : null;
        if (at == null || !(mc.level.getBlockEntity(at) instanceof StoneSocketBlockEntity sock) || sock.kind() == null
                || !GogglesItem.isWearingGoggles(mc.player)) {
            if (age >= LIFE) { shown = null; TARGETS.clear(); }   // a new look starts a new burst
            return;
        }
        if (at.equals(shown)) return;
        shown = at.immutable();
        age = 0;
        from = Vec3.atCenterOf(at).add(0, 0.45, 0);
        rgb = sock.kind().color() & 0xFFFFFF;
        TARGETS.clear();
        int cr = SocketIndex.RANGE / 16 + 1;
        ChunkPos c = new ChunkPos(at);
        for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) {
            if (!mc.level.hasChunk(c.x + x, c.z + z)) continue;
            for (BlockEntity be : mc.level.getChunk(c.x + x, c.z + z).getBlockEntities().values())
                if (be.getBlockPos().closerThan(at, SocketIndex.RANGE) && line(be) == sock.kind())
                    TARGETS.add(Vec3.atCenterOf(be.getBlockPos()).add(0, 0.5, 0));
        }
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F), 1F);
        for (int i = 0; i < 14; i++)
            mc.level.addParticle(dust, from.x + (mc.level.random.nextDouble() - 0.5) * 0.6, from.y + (mc.level.random.nextDouble() - 0.5) * 0.6,
                    from.z + (mc.level.random.nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
    }

    /** Which stone powers this block entity's machine (only the Space line exists so far). */
    private static Stone line(BlockEntity be) {
        return be instanceof VoidCondenserBlockEntity || be instanceof FoldControllerBlockEntity ? Stone.SPACE : null;
    }

    public static void render(RenderLevelStageEvent e) {
        // glass and portal windows write depth: effects inside glass go in before translucent blocks, beams after everything
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) { drawQueue(e, QUEUE); return; }
        // AFTER_WEATHER does not fire with every renderer mod; AFTER_LEVEL always does (whichever comes first draws)
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER || e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) { drawQueue(e, LATE); return; }
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (shown == null || age >= LIFE || TARGETS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float t = age + e.getPartialTick().getGameTimeDeltaPartialTick(true);
        float reach = Mth.clamp(t / GROW, 0, 1), fade = 1 - Mth.clamp((t - (LIFE - 14)) / 14F, 0, 1);
        Vec3 cam = e.getCamera().getPosition();
        Vector3f left = e.getCamera().getLeftVector(), up = e.getCamera().getUpVector();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(BeamRenderType.BEAM);
        flare(vc, m, from, left, up, 0.55F * fade, rgb, 0.8F * fade);
        for (Vec3 to : TARGETS) {
            double lift = Math.min(3, from.distanceTo(to) * 0.18);
            int n = 24, shownSegs = Math.max(1, (int) (n * reach));
            Vec3 prev = from;
            for (int i = 1; i <= shownSegs; i++) {
                float k = i / (float) n;
                Vec3 p = arc(from, to, lift, k);
                float shimmer = 0.8F + 0.2F * Mth.sin(t * 0.9F + i * 0.7F);
                ribbon(vc, m, cam, prev, p, 0.16F, rgb, 0.22F * fade * shimmer);   // glow
                ribbon(vc, m, cam, prev, p, 0.045F, 0xE6F2FF, 0.85F * fade);       // core
                prev = p;
            }
            float pulse = (t * 0.05F) % 1F;                                         // energy running down the link
            if (pulse <= reach) flare(vc, m, arc(from, to, lift, pulse), left, up, 0.22F * fade, rgb, 0.9F * fade);
            if (reach >= 1) flare(vc, m, to, left, up, (0.35F + 0.1F * Mth.sin(t * 0.6F)) * fade, rgb, 0.75F * fade);
        }
        buf.endBatch(BeamRenderType.BEAM);
        ps.popPose();
    }

    private static void drawQueue(RenderLevelStageEvent e, List<java.util.Map.Entry<BlockPos, Fx>> queue) {
        if (queue.isEmpty()) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(BeamRenderType.BEAM);
        for (var q : queue) {
            ps.pushPose();
            ps.translate(q.getKey().getX() - cam.x, q.getKey().getY() - cam.y, q.getKey().getZ() - cam.z);
            q.getValue().draw(vc, ps.last().pose());
            ps.popPose();
        }
        queue.clear();
        buf.endBatch(BeamRenderType.BEAM);
    }

    private static Vec3 arc(Vec3 a, Vec3 b, double lift, float k) {
        return a.lerp(b, k).add(0, Math.sin(Math.PI * k) * lift, 0);
    }

    static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 p0, Vec3 p1, float w, int rgb, float a) {
        Vec3 side = p1.subtract(p0).cross(cam.subtract(p0.add(p1).scale(0.5)));
        double l = side.length();
        if (l < 1e-6) return;
        side = side.scale(w / l);
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255, ia = (int) (Mth.clamp(a, 0, 1) * 255);
        v(vc, m, p0.add(side), r, g, b, ia); v(vc, m, p0.subtract(side), r, g, b, ia);
        v(vc, m, p1.subtract(side), r, g, b, ia); v(vc, m, p1.add(side), r, g, b, ia);
    }

    static void flare(VertexConsumer vc, Matrix4f m, Vec3 c, Vector3f left, Vector3f up, float radius, int rgb, float alpha) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255, ac = (int) (Mth.clamp(alpha, 0, 1) * 255);
        for (int k = 0; k < 16; k++) {
            double t0 = Math.PI * 2 * k / 16, t1 = Math.PI * 2 * (k + 1) / 16;
            Vec3 e0 = c.add(dir(left, up, t0).scale(radius)), e1 = c.add(dir(left, up, t1).scale(radius));
            v(vc, m, c, 255, 255, 255, ac); v(vc, m, c, 255, 255, 255, ac);
            v(vc, m, e1, r, g, b, 0); v(vc, m, e0, r, g, b, 0);
        }
    }

    private static Vec3 dir(Vector3f l, Vector3f u, double t) {
        double c = Math.cos(t), s = Math.sin(t);
        return new Vec3(l.x() * c + u.x() * s, l.y() * c + u.y() * s, l.z() * c + u.z() * s);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Vec3 p, int r, int g, int b, int a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }
}
