package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * The open portal drawn as a tear in space: a jagged vertical rift that snaps open, a dark violet core with
 * turning inner contours (depth), a white-hot rim with a blue halo, crackling arcs and orbiting shards.
 * Pure geometry, no particles; double-sided, full bright.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GateRift {
    static final float CLOSE_TICKS = 32F;
    private static final float HALF_H = 1.65F, HALF_W = 0.85F, ROWS = 44, TUNNEL = 1.6F;

    /** Additive glow (rim, halo, arcs, shards). */
    private static final RenderType GLOW = Types.GLOW;
    /** Normal blending (the dark core that hides the world behind). */
    private static final RenderType CORE = Types.CORE;

    /** Is the gate end at this block a machine ring? Those open as an iris from the centre instead of a tear (set by Create compat). */
    public static java.util.function.Predicate<BlockPos> IRIS = p -> false;

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || GateWindow.rendering()) return; // not inside the view seen through a portal
        var gates = GateClientState.gates();
        long wall = System.currentTimeMillis();
        var closing = GateClientState.closing(wall);
        if (gates.isEmpty() && closing.isEmpty()) return;
        String dim = mc.level.dimension().location().toString();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        float now = mc.level.getGameTime() + pt;
        Vec3 cp = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cp.x, -cp.y, -cp.z);
        Matrix4f m = ps.last().pose();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        for (GatePayloads.GateSync g : gates) {
            float age = Math.max(0F, now - g.openedAt());
            int seed = g.id().hashCode();
            String key = g.id().toString();
            boolean winFrom = GateWindow.SHOWN.containsKey(key + ":from"), winTo = GateWindow.SHOWN.containsKey(key + ":to");
            ghostEnd = (key + ":from").equals(GateWindow.ghost) ? 1 : (key + ":to").equals(GateWindow.ghost) ? 2 : 0;
            // the far end seen straight through the live window is already in the picture: don't paint it on top
            boolean hideTo = winFrom && behind(cp, g.from(), g.to()), hideFrom = winTo && behind(cp, g.to(), g.from());
            ghostHere = ghostEnd == 1;
            win = GateWindow.target(key + ":from");
            if (dim.equals(g.dimFrom()) && !hideFrom) draw(buf, m, g.from(), g.fnx(), g.fnz(), age, now, seed, cp, winFrom, -1, g.size());
            ghostHere = ghostEnd == 2;
            win = GateWindow.target(key + ":to");
            if (dim.equals(g.dimTo()) && !hideTo) draw(buf, m, g.to(), g.tnx(), g.tnz(), age, now, seed * 31 + 7, cp, winTo, -1, g.size());
            ghostHere = false;
        }
        for (GateClientState.Closing c : closing) {
            GatePayloads.GateSync g = c.gate();
            float k = Mth.clamp((wall - c.since()) / (CLOSE_TICKS * 50F), 0F, 1F);
            int seed = g.id().hashCode();
            if (dim.equals(g.dimFrom())) draw(buf, m, g.from(), g.fnx(), g.fnz(), 999, now, seed, cp, false, k, g.size());
            if (dim.equals(g.dimTo())) draw(buf, m, g.to(), g.tnx(), g.tnz(), 999, now, seed * 31 + 7, cp, false, k, g.size());
        }
        buf.endBatch(CORE);
        for (Runnable r : OVERLAYS) r.run(); // far-side players, over the tunnel and under the rim glow
        OVERLAYS.clear();
        buf.endBatch(GLOW);
        ps.popPose();
    }

    /** Is "far" roughly straight behind "near" as seen from the camera? */
    private static boolean behind(Vec3 cam, BlockPos near, BlockPos far) {
        Vec3 a = Vec3.atBottomCenterOf(near).add(0, HALF_H, 0).subtract(cam), b = Vec3.atBottomCenterOf(far).add(0, HALF_H, 0).subtract(cam);
        return b.lengthSqr() > a.lengthSqr() && a.normalize().dot(b.normalize()) > 0.93;
    }

    private static void draw(MultiBufferSource buf, Matrix4f m, BlockPos at, float nx, float nz, float age, float now, int seed, Vec3 cp, boolean window, float closeK, float size) {
        boolean iris = IRIS.test(at);
        float hh = iris ? 1.4F : HALF_H;
        double cx = at.getX() + 0.5, cy = iris ? at.getY() + 1.5 : at.getY() + HALF_H * size + 0.05, cz = at.getZ() + 0.5;
        // bigger portals (picked in the destination panel): the same rift, scaled about its centre
        if (size != 1F) m = new Matrix4f(m).translate((float) cx, (float) cy, (float) cz).scale(size).translate((float) -cx, (float) -cy, (float) -cz);
        if (cp.distanceToSqr(cx, cy, cz) > 160 * 160) return;
        float len = Mth.sqrt(nx * nx + nz * nz);
        if (len < 1.0E-4F) { nx = 0; nz = 1; len = 1; }
        nx /= len; nz /= len;
        // plane basis: R (right, horizontal) and up
        float rx = -nz, rz = nx;
        float t = now / 20F;
        float open = iris ? irisCurve(age) : openCurve(age);
        float flash = Mth.clamp(1F - age / 12F, 0F, 1F);
        if (closeK >= 0) {
            // implosion: a short swell, then it is sucked shut into a white slit, and a ring snaps outwards
            open = closeK < 0.15F ? 1F + closeK : (float) Math.pow(Math.max(0F, 1F - (closeK - 0.15F) / 0.75F), 2.2F) * 1.15F;
            flash = closeK > 0.6F ? Mth.clamp((closeK - 0.6F) / 0.25F, 0F, 1F) * (1F - Mth.clamp((closeK - 0.9F) / 0.1F, 0F, 1F)) : 0F;
            t += closeK * closeK * 3F; // everything spins faster while it collapses
        }
        // the tunnel always sinks away from the viewer, so it reads as a hole from both sides
        float side = (float) ((cp.x - cx) * nx + (cp.z - cz) * nz) >= 0 ? -1F : 1F;
        Plane p = new Plane(m, cx, cy, cz, rx, rz, nx * side, nz * side);
        // seen from the side, a deep tunnel pokes out past the rim: keep its far end inside the opening (shift = depth * tan)
        double vx = cx - cp.x, vy = cy - cp.y, vz = cz - cp.z, vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
        float cos = vl < 1e-4 ? 1F : (float) Math.abs((vx * nx + vz * nz) / vl), sin = Mth.sqrt(Math.max(0F, 1F - cos * cos));
        tunnel = Math.min(TUNNEL, 0.5F * cos / Math.max(sin, 1e-3F));
        suck(cx, cy, cz, rx, rz, open, seed, now);

        VertexConsumer core = buf.getBuffer(CORE);
        VertexConsumer glow = buf.getBuffer(GLOW);
        // first ticks: the bubble flickers and glitches before it tears open
        glitch = closeK >= 0 || iris ? 0F : Mth.clamp(1F - age / 14F, 0F, 1F);
        int n = (int) ROWS;
        float[] vs = new float[n + 1], wl = new float[n + 1], wr = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float v = -hh + 2 * hh * i / n;
            vs[i] = v;
            wl[i] = iris ? irisEdge(v, -1, t, open) : edge(v, -1, t, seed) * open;
            wr[i] = iris ? irisEdge(v, 1, t, open) : edge(v, 1, t, seed) * open;
        }
        window &= open > 0.3F && win != null;
        if (ghostHere && open > 0.3F && GateGhosts.target() != null) OVERLAYS.add(() -> ghosts(p, wl, wr, vs));
        // Immersive Portals installed: its own portal shows the far side inside our rim, so nothing is drawn in there
        boolean hollow = closeK < 0 && com.infinitystones.tensura.compat.ImmersivePortalsCompat.portalAt(net.minecraft.client.Minecraft.getInstance().level, at);
        if (window && !hollow) window(p, wl, wr, vs, open);
        if (hollow) window = true;
        for (int i = 0; i < n; i++) {
            float v0 = vs[i], v1 = vs[i + 1];
            if (!window) {
            // dark core: rim colour -> black centre -> rim colour
            int mid = argb(0.99F, 0x030008);
            float D = tunnel * open;
            p.quadDepth(core, -wl[i] * 0.35F, v0 * 0.45F, D, mid, 0, v0 * 0.45F, D, mid, 0, v1 * 0.45F, D, mid, -wl[i + 1] * 0.35F, v1 * 0.45F, D, mid);
            p.quadDepth(core, 0, v0 * 0.45F, D, mid, wr[i] * 0.35F, v0 * 0.45F, D, mid, wr[i + 1] * 0.35F, v1 * 0.45F, D, mid, 0, v1 * 0.45F, D, mid);
            }
            // white-hot rim and blue halo on both sides
            for (int s = -1; s <= 1; s += 2) {
                float a0 = s < 0 ? -wl[i] : wr[i], a1 = s < 0 ? -wl[i + 1] : wr[i + 1];
                float flick = 0.75F + 0.25F * Mth.sin(t * 9F + v0 * 7F + s);
                float rimW = 0.035F + 0.02F * flash, haloW = 0.42F * open + 0.6F * flash;
                p.quad(glow, a0, v0, argb(flick, 0xE6FBFF), a0 + s * rimW, v0, argb(flick * 0.9F, 0x9FE4FF),
                        a1 + s * rimW, v1, argb(flick * 0.9F, 0x9FE4FF), a1, v1, argb(flick, 0xE6FBFF));
                p.quad(glow, a0 + s * rimW, v0, argb(0.55F + 0.4F * flash, 0x3A8CFF), a0 + s * (rimW + haloW), v0, 0,
                        a1 + s * (rimW + haloW), v1, 0, a1 + s * rimW, v1, argb(0.55F + 0.4F * flash, 0x3A8CFF));
            }
            if (window) continue;
            // tunnel wall: from the rim it narrows and sinks to the far end
            for (int s = -1; s <= 1; s += 2) {
                float a0 = s < 0 ? -wl[i] : wr[i], a1 = s < 0 ? -wl[i + 1] : wr[i + 1];
                p.depth = 0; float x00 = a0, x01 = a1;
                p.quadDepth(core, x00, v0, 0F, argb(0.95F, 0x3A1470), x01, v1, 0F, argb(0.95F, 0x3A1470),
                        x01 * 0.35F, v1 * 0.45F, tunnel * open, argb(0.99F, 0x020006), x00 * 0.35F, v0 * 0.45F, tunnel * open, argb(0.99F, 0x020006));
            }
            // contours sliding down the tunnel: the feeling of depth
            for (int k = 0; k < 5; k++) {
                float ph = (t * 0.35F + k / 5F) % 1F;
                float sc = 1F - ph * 0.65F, d = ph * tunnel * open;
                float al = 0.55F * Mth.sin(ph * Mth.PI) * open;
                int col = k % 2 == 0 ? 0x7A3BFF : 0x2F7BFF;
                for (int s = -1; s <= 1; s += 2) {
                    float a0 = (s < 0 ? -wl[i] : wr[i]) * sc, a1 = (s < 0 ? -wl[i + 1] : wr[i + 1]) * sc;
                    float ys = 1F - ph * 0.55F;
                    p.quadDepth(glow, a0, v0 * ys, d, argb(al, col), a0 - s * 0.035F, v0 * ys, d, 0, a1 - s * 0.035F, v1 * ys, d, 0, a1, v1 * ys, d, argb(al, col));
                }
            }
        }
        // the slit itself while it snaps open
        if (flash > 0 && !iris) p.quad(glow, -0.02F, -HALF_H * 1.1F, argb(flash, 0xFFFFFF), 0.02F, -HALF_H * 1.1F, argb(flash, 0xFFFFFF),
                0.02F, HALF_H * 1.1F, argb(flash, 0xFFFFFF), -0.02F, HALF_H * 1.1F, argb(flash, 0xFFFFFF));
        if (closeK > 0.85F) shock(p, glow, (closeK - 0.85F) / 0.15F);
        if (closeK < 0 && age > 3 && age < 17) { shock(p, glow, (age - 3) / 14F); if (age > 7) shock(p, glow, (age - 7) / 10F); } // the tear snapping open throws two rings
        arcs(p, glow, t, seed, open, wl, wr, vs);
        shards(p, glow, t, seed, open);
    }

    /** The live view inside the tear: the off-screen image sampled at screen position, with a violet fade at the rim. */
    private static void window(Plane p, float[] wl, float[] wr, float[] vs, float open) {
        var tes = com.mojang.blaze3d.vertex.Tesselator.getInstance();
        var bb = tes.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int edge = argb(0.25F, 0x5A2BC8), clear = argb(1F, 0xFFFFFF);
        for (int i = 0; i < vs.length - 1; i++) {
            float v0 = vs[i], v1 = vs[i + 1];
            // edge band fades from violet to the clear view, then the clear middle
            for (int s = -1; s <= 1; s += 2) {
                float a0 = s < 0 ? -wl[i] : wr[i], a1 = s < 0 ? -wl[i + 1] : wr[i + 1];
                p.quad(bb, a0, v0, edge, a0 * 0.8F, v0, clear, a1 * 0.8F, v1, clear, a1, v1, edge);
                p.quad(bb, a0 * 0.8F, v0, clear, 0, v0, clear, 0, v1, clear, a1 * 0.8F, v1, clear);
            }
        }
        var mesh = bb.build();
        if (mesh == null) return;
        com.mojang.blaze3d.systems.RenderSystem.setShader(() -> GateWindow.shader);
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, win.getColorTextureId());
        com.mojang.blaze3d.systems.RenderSystem.disableCull();
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true); // the window hides whatever is behind it (e.g. the exit end)
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh);
        com.mojang.blaze3d.systems.RenderSystem.enableCull();
    }

    private static float tunnel = TUNNEL;
    /** The window image of the end being drawn (one per portal, see GateWindow.SHOWN). */
    private static com.mojang.blaze3d.pipeline.RenderTarget win;
    private static int ghostEnd;
    private static boolean ghostHere;
    private static final java.util.List<Runnable> OVERLAYS = new java.util.ArrayList<>();

    /** The players standing on the far side (GateGhosts image, clear background) laid over the tunnel, slightly spectral. */
    private static void ghosts(Plane p, float[] wl, float[] wr, float[] vs) {
        var tes = com.mojang.blaze3d.vertex.Tesselator.getInstance();
        var bb = tes.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int edge = argb(0.2F, 0x7A5BFF), clear = argb(1F, 0xFFFFFF);
        for (int i = 0; i < vs.length - 1; i++) {
            float v0 = vs[i], v1 = vs[i + 1];
            for (int s = -1; s <= 1; s += 2) {
                float a0 = s < 0 ? -wl[i] : wr[i], a1 = s < 0 ? -wl[i + 1] : wr[i + 1];
                p.quad(bb, a0, v0, edge, a0 * 0.75F, v0, clear, a1 * 0.75F, v1, clear, a1, v1, edge);
                p.quad(bb, a0 * 0.75F, v0, clear, 0, v0, clear, 0, v1, clear, a1 * 0.75F, v1, clear);
            }
        }
        var mesh = bb.build();
        if (mesh == null) return;
        com.mojang.blaze3d.systems.RenderSystem.setShader(() -> GateGhosts.shader);
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, GateGhosts.target().getColorTextureId());
        com.mojang.blaze3d.systems.RenderSystem.disableCull();
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh);
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        com.mojang.blaze3d.systems.RenderSystem.enableCull();
    }

    /** Expanding ring when the tear snaps shut. */
    private static void shock(Plane p, VertexConsumer vc, float k) {
        float r = 0.3F + k * 2.6F, w = 0.08F + 0.2F * (1F - k);
        int c = argb(0.9F * (1F - k), 0xCFE6FF);
        int segs = 36;
        for (int i = 0; i < segs; i++) {
            float a0 = Mth.TWO_PI * i / segs, a1 = Mth.TWO_PI * (i + 1) / segs;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            p.quad(vc, c0 * r * 0.75F, s0 * r, c, c0 * (r + w) * 0.75F, s0 * (r + w), 0, c1 * (r + w) * 0.75F, s1 * (r + w), 0, c1 * r * 0.75F, s1 * r, c);
        }
    }

    /** A few portal motes pulled in from around the tear (vanilla portal particles fly back to where they spawn). */
    private static void suck(double cx, double cy, double cz, float rx, float rz, float open, int seed, float now) {
        Minecraft mc = Minecraft.getInstance();
        if (open < 0.5F || mc.isPaused() || (int) now % 2 != 0 || mc.level == null) return;
        var r = mc.level.random;
        for (int i = 0; i < 2; i++) {
            float ang = r.nextFloat() * Mth.TWO_PI, rad = 1.4F + r.nextFloat() * 0.8F;
            float ox = Mth.cos(ang) * rad * 0.7F, oy = Mth.sin(ang) * rad * 1.1F;
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.PORTAL, cx, cy, cz, rx * ox, oy, rz * ox);
        }
    }

    /** Short lightning arcs leaping out of the rim; a new shape every few ticks. */
    private static void arcs(Plane p, VertexConsumer vc, float t, int seed, float open, float[] wl, float[] wr, float[] vs) {
        int bucket = (int) (t * 6F);
        for (int a = 0; a < 5; a++) {
            float life = hash(bucket, seed + a * 13);
            if (life < 0.45F) continue;
            int row = (int) (hash(bucket, seed + a * 7) * (vs.length - 1));
            int side = hash(bucket, seed + a * 3) < 0.5F ? -1 : 1;
            float x = side < 0 ? -wl[row] : wr[row], y = vs[row];
            float al = (life - 0.45F) * 1.6F * open;
            for (int sgm = 0; sgm < 4; sgm++) {
                float dx = side * (0.08F + 0.12F * hash(bucket * 5 + sgm, seed + a));
                float dy = (hash(bucket * 3 + sgm, seed - a) - 0.5F) * 0.35F;
                p.line(vc, x, y, x + dx, y + dy, 0.018F, argb(al, 0xBDEBFF));
                x += dx; y += dy;
                al *= 0.75F;
            }
        }
    }

    /** Slivers of broken space drifting around the tear. */
    private static void shards(Plane p, VertexConsumer vc, float t, int seed, float open) {
        for (int i = 0; i < 16; i++) {
            float r = (1.05F + 0.8F * hash(i, seed)) * open;
            float ang = hash(i, seed + 1) * Mth.TWO_PI + t * (0.15F + 0.25F * hash(i, seed + 2)) * (i % 2 == 0 ? 1 : -1);
            float x = Mth.cos(ang) * r * 0.75F, y = Mth.sin(ang) * r * 1.15F;
            float sz = 0.035F + 0.05F * hash(i, seed + 3);
            float spin = t * 2F + i;
            float al = (0.45F + 0.4F * Mth.sin(t * 3F + i)) * open;
            float cs = Mth.cos(spin) * sz, sn = Mth.sin(spin) * sz;
            int col = i % 3 == 0 ? 0xFFFFFF : 0x7FC8FF;
            p.quad(vc, x + cs, y + sn * 1.8F, argb(al, col), x - sn, y + cs * 1.8F, argb(al * 0.6F, col),
                    x - cs, y - sn * 1.8F, argb(al, col), x + sn, y - cs * 1.8F, argb(al * 0.6F, col));
        }
    }

    /** Half width of the tear at height v on one side: lens shape plus layered jagged noise (asymmetric). */
    private static float glitch;

    private static float edge(float v, int side, float t, int seed) {
        float k = v / HALF_H;
        if (glitch > 0 && hash((int) (t * 20F), (int) (v * 6F) + seed) < glitch * 0.6F) return HALF_W * (0.2F + 0.9F * hash((int) (t * 31F), (int) (v * 9F)));
        float base = HALF_W * (float) Math.pow(Math.max(0F, 1F - k * k), 0.55F);
        float jag = 0.11F * Mth.sin(v * 9F + t * 1.7F + side * 2F + seed)
                + 0.07F * Mth.sin(v * 23F - t * 2.3F + side)
                + 0.10F * (hash((int) Math.floor(v * 7F), seed + side * 101) - 0.5F);
        return Math.max(0F, base * (1F + jag));
    }

    /** Half width of the iris at height v: a circle growing from the centre, its rim rippling gently. */
    private static float irisEdge(float v, int side, float t, float open) {
        float r = 1.3F * Math.min(open, 1.05F), d = r * r - v * v;
        return d <= 0 ? 0F : Mth.sqrt(d) * (1F + 0.03F * Mth.sin(v * 11F + t * 3F + side * 1.3F));
    }

    /** The iris swells slowly (fed by the emitters' beams), with a small overshoot at the end. */
    private static float irisCurve(float age) {
        float x = Mth.clamp(age / 30F, 0F, 1F);
        return x * x * (3F - 2F * x) * (1F + 0.06F * Mth.sin(x * Mth.PI));
    }

    private static float openCurve(float age) {
        float x = Mth.clamp(age / 16F, 0F, 1F);
        float c1 = 1.70158F, c3 = c1 + 1F, u = x - 1F;
        return Mth.clamp(1F + c3 * u * u * u + c1 * u * u, 0F, 1.15F);
    }

    private static float hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static int argb(float a, int rgb) { return (Mth.clamp((int) (a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF); }

    /** A vertical plane in the world: local (x along R, y up, depth along the far-side normal) to world vertices. */
    private static final class Plane {
        final Matrix4f m; final double cx, cy, cz; final float rx, rz, fx, fz; float depth;
        Plane(Matrix4f m, double cx, double cy, double cz, float rx, float rz, float fx, float fz) {
            this.m = m; this.cx = cx; this.cy = cy; this.cz = cz; this.rx = rx; this.rz = rz; this.fx = fx; this.fz = fz;
        }

        void quadDepth(VertexConsumer vc, float x0, float y0, float d0, int c0, float x1, float y1, float d1, int c1,
                       float x2, float y2, float d2, int c2, float x3, float y3, float d3, int c3) {
            vd(vc, x0, y0, d0, c0); vd(vc, x1, y1, d1, c1); vd(vc, x2, y2, d2, c2); vd(vc, x3, y3, d3, c3);
        }

        void quad(VertexConsumer vc, float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3) {
            v(vc, x0, y0, c0); v(vc, x1, y1, c1); v(vc, x2, y2, c2); v(vc, x3, y3, c3);
        }

        void line(VertexConsumer vc, float x0, float y0, float x1, float y1, float w, int c) {
            float dx = x1 - x0, dy = y1 - y0, l = Mth.sqrt(dx * dx + dy * dy);
            if (l < 1.0E-4F) return;
            float ox = -dy / l * w, oy = dx / l * w;
            quad(vc, x0 + ox, y0 + oy, c, x0 - ox, y0 - oy, c, x1 - ox, y1 - oy, c, x1 + ox, y1 + oy, c);
        }

        private void v(VertexConsumer vc, float x, float y, int c) { vd(vc, x, y, depth, c); }

        private void vd(VertexConsumer vc, float x, float y, float d, int c) {
            vc.addVertex(m, (float) (cx + rx * x + fx * d), (float) (cy + y), (float) (cz + rz * x + fz * d)).setColor(c);
        }
    }

    private static final class Types extends RenderType {
        static final RenderType GLOW = create("infinity_gate_glow", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536,
                false, true, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .createCompositeState(false));
        static final RenderType CORE = create("infinity_gate_core", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536,
                false, true, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .createCompositeState(false));

        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }

    private GateRift() {}
}
