package com.infinitystones.tensura.skill.ability.extra.v2a.client;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.ability.extra.v2a.V2aNet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import java.util.List;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Client of Reality Hold: the thin red bubble and the energy threads from the gauntlet to it, the captive's body crushed
 * smaller or stretched apart with the grip (and imploding or bursting at the end), the gauntlet's fingers following
 * the grip, and the caster's panel and controls (scroll = press / pull, right click = let go).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class HoldClient {
    private static final class St {
        int caster, target, phase, age, life;
        float grip, shown, prevShown;
        long phaseAt, bornAt;
        Vec3 from; // where the captive was torn from (the yank streak)
    }

    private static final Map<Integer, St> BY_CASTER = new HashMap<>(), BY_TARGET = new HashMap<>();
    private static final int RED = 0xE0182A;

    public static void accept(V2aNet.Hold h) {
        St s = BY_CASTER.get(h.caster());
        if (h.phase() == 0) {
            if (s != null && s.phase == 1) { BY_CASTER.remove(h.caster()); BY_TARGET.remove(s.target); }
            else if (s != null) s.life = 6; // let the finish play out
            return;
        }
        if (s != null && s.target != h.target()) { BY_TARGET.remove(s.target); s = null; } // a new captive right after the last one
        if (s == null) {
            s = new St();
            s.caster = h.caster(); s.target = h.target();
            s.bornAt = net.minecraft.Util.getMillis();
            var lv = Minecraft.getInstance().level;
            Entity te = lv == null ? null : lv.getEntity(h.target());
            s.from = te == null ? null : te.position().add(0, te.getBbHeight() * 0.5, 0);
            BY_CASTER.put(h.caster(), s); BY_TARGET.put(h.target(), s);
        }
        if (s.phase != h.phase()) s.phaseAt = net.minecraft.Util.getMillis();
        s.grip = h.grip(); s.phase = h.phase(); s.age = h.age(); s.life = 0;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { BY_CASTER.clear(); BY_TARGET.clear(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        if (Minecraft.getInstance().isPaused()) return;
        BY_CASTER.values().removeIf(s -> {
            s.prevShown = s.shown;
            s.shown += (s.grip - s.shown) * 0.35F; // eased so each notch squeezes instead of snapping
            if (s.phase != 1 && ++s.life > 30) { BY_TARGET.remove(s.target); return true; }
            return false;
        });
    }

    private static float grip(St s, float pt) { return Mth.lerp(pt, s.prevShown, s.shown); }

    /** 0..1 since the finish started (14 ticks long), -1 while holding. */
    private static float finish(St s) {
        if (s.phase == 1) return -1;
        return Mth.clamp((net.minecraft.Util.getMillis() - s.phaseAt) / 700F, 0, 1);
    }

    /** Finger closure of a caster's gauntlet, or -1 when not holding. */
    public static float curl(Player p) {
        St s = BY_CASTER.get(p.getId());
        if (s == null) return -1;
        if (s.phase == 3) return 1;
        if (s.phase == 2) return 0;
        float g = s.shown;
        return g >= 0 ? 0.3F + 0.7F * g : 0.3F * (1 + g);
    }

    /** -1..1 grip of a caster (for the arm tremble), 0 if none. */
    public static float gripOf(int caster) { St s = BY_CASTER.get(caster); return s == null ? 0 : s.shown; }

    // ================================================================== the captive's body

    @SubscribeEvent
    public static void bodyPre(RenderLivingEvent.Pre<?, ?> e) {
        St s = BY_TARGET.get(e.getEntity().getId());
        if (s == null) return;
        float pt = e.getPartialTick(), g = grip(s, pt), t = (e.getEntity().tickCount + pt);
        float h = e.getEntity().getBbHeight(), f = finish(s);
        float sx, sy, sz;
        if (s.phase == 3) { // implode: crushed to a speck, shaking violently
            float k = f * f;
            float base = 0.45F * (1 - k) + 0.02F;
            sx = sy = sz = base;
        } else if (s.phase == 2) { // burst: swells out on every side
            float k = 1 - (1 - f) * (1 - f);
            sx = sz = 1.08F + 0.15F * k + 0.04F * Mth.sin(t * 9F);
            sy = 1.05F + 0.1F * k;
        } else if (g >= 0) { // pressed in from every side, a little more from the top
            sx = sz = 1 - 0.35F * g;
            sy = (1 - 0.35F * g) * (1 - 0.1F * g);
        } else { // pulled apart: the limbs do the stretching (see limbs), the body only strains a little
            float k = -g;
            sx = sz = 1 + 0.06F * k + 0.03F * k * Mth.sin(t * 2.6F);
            sy = 1 + 0.04F * k;
        }
        float shake = s.phase == 3 ? 0.06F : s.phase == 2 ? 0.05F : 0.03F * Math.abs(g) * Math.abs(g);
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(Mth.sin(t * 31F) * shake, h * 0.5F + Mth.sin(t * 27F + 2) * shake, Mth.sin(t * 23F + 4) * shake);
        ps.scale(sx, sy, sz);
        ps.translate(0, -h * 0.5F, 0);
    }

    @SubscribeEvent
    public static void bodyPost(RenderLivingEvent.Post<?, ?> e) {
        if (!BY_TARGET.containsKey(e.getEntity().getId())) return;
        e.getPoseStack().popPose();
        SAVED.forEach((part, v) -> { part.x = v[0]; part.y = v[1]; part.z = v[2]; part.xRot = v[3]; part.yRot = v[4]; part.zRot = v[5]; part.xScale = v[6]; part.yScale = v[7]; part.zScale = v[8]; });
        SAVED.clear();
    }

    // ================================================================== limbs pulled apart / crushed together

    private static final Map<ModelPart, float[]> SAVED = new java.util.IdentityHashMap<>();
    private static final Map<EntityModel<?>, List<ModelPart>> LIMBS = new java.util.WeakHashMap<>();

    /**
     * Called right after the model is posed (LimbPullMixin): each top-level part is moved along the line from the body's
     * centre through its pivot, as if horses were tearing it four ways (tear) or a fist were folding it in (crush).
     */
    public static void limbs(net.minecraft.world.entity.LivingEntity ent, EntityModel<?> model, float pt) {
        St s = BY_TARGET.get(ent.getId());
        if (s == null) return;
        List<ModelPart> parts = LIMBS.computeIfAbsent(model, HoldClient::topParts);
        if (parts.size() < 2) return;
        float g = grip(s, pt), f = finish(s), t = ent.tickCount + pt;
        float cx = 0, cy = 0, cz = 0;
        for (ModelPart p : parts) { cx += p.x; cy += p.y; cz += p.z; }
        cx /= parts.size(); cy /= parts.size(); cz /= parts.size();
        ModelPart torso = null; float best = Float.MAX_VALUE;
        for (ModelPart p : parts) {
            float d = (p.x - cx) * (p.x - cx) + (p.y - cy) * (p.y - cy) + (p.z - cz) * (p.z - cz);
            if (d < best) { best = d; torso = p; }
        }
        float tear = s.phase == 2 ? 1 + 3.5F * f * f : s.phase == 3 ? 0 : Math.max(0, -g);
        float crush = s.phase == 3 ? 1 : s.phase == 2 ? 0 : Math.max(0, g);
        float suck = s.phase == 3 ? f : 0;
        int i = 0;
        for (ModelPart p : parts) {
            SAVED.put(p, new float[]{p.x, p.y, p.z, p.xRot, p.yRot, p.zRot, p.xScale, p.yScale, p.zScale});
            float dx = p.x - cx, dy = p.y - cy, dz = p.z - cz;
            float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            i++;
            if (p == torso) { // the trunk is stretched between the limbs, and wrung when crushed
                p.xScale *= 1 + 0.25F * tear - 0.2F * crush; p.zScale *= 1 + 0.25F * tear - 0.2F * crush; p.yScale *= 1 + 0.3F * tear - 0.15F * crush;
                p.zRot += 0.25F * crush * Mth.sin(t * 2F);
                continue;
            }
            if (len < 0.01F) continue;
            float nx = dx / len, ny = dy / len, nz = dz / len;
            float jerk = 0.5F * tear * Mth.sin(t * 23F + i * 1.9F); // the rope snapping taut and slack
            float out = 13F * (float) Math.pow(Math.min(tear, 1), 1.3) + 12F * Math.max(0, tear - 1) + jerk
                    - len * (0.45F * crush + 0.55F * suck);
            p.x += nx * out; p.y += ny * out; p.z += nz * out;
            // limbs lengthen along their own bone and thin out when pulled; fold and crumple when crushed
            // each limb swings round to point along its rope (sideways and fore/aft), like a horse dragging it off
            float swing = 1.25F * Math.min(tear, 1);
            float hx = Mth.sqrt(nx * nx + nz * nz) < 0.01F ? 0 : nx / Mth.sqrt(nx * nx + nz * nz), hz = Mth.sqrt(nx * nx + nz * nz) < 0.01F ? 0 : nz / Mth.sqrt(nx * nx + nz * nz);
            if (ny > -0.5F) { p.zRot += -hx * swing; p.xRot += hz * swing; } // limbs hanging down; the head is just dragged ahead
            p.yScale *= 1 + 0.55F * Math.min(tear, 1.5F) - 0.25F * crush;
            p.xScale *= 1 - 0.3F * Math.min(tear, 1) - 0.2F * crush;
            p.zScale *= 1 - 0.3F * Math.min(tear, 1) - 0.2F * crush;
            p.xRot += crush * 0.9F * Mth.sin(i * 2.3F) + 0.15F * crush * Mth.sin(t * 3F + i);
            p.zRot += crush * 0.7F * Mth.cos(i * 1.7F);
        }
    }

    /** The model's top-level parts (fields that are not inside another field); a lone root is opened up one level. */
    private static List<ModelPart> topParts(EntityModel<?> m) {
        List<ModelPart> all = new java.util.ArrayList<>();
        for (Class<?> c = m.getClass(); c != null && c != Object.class; c = c.getSuperclass())
            for (java.lang.reflect.Field fd : c.getDeclaredFields()) {
                if (fd.getType() != ModelPart.class || java.lang.reflect.Modifier.isStatic(fd.getModifiers())) continue;
                try { fd.setAccessible(true); Object o = fd.get(m); if (o instanceof ModelPart mp && !all.contains(mp)) all.add(mp); }
                catch (Throwable ignored) {}
            }
        List<ModelPart> top = direct(all);
        while (top.size() == 1) {
            List<ModelPart> kids = top.get(0).getAllParts().skip(1).toList();
            if (kids.isEmpty()) break;
            top = direct(new java.util.ArrayList<>(kids));
        }
        return top;
    }

    private static List<ModelPart> direct(List<ModelPart> parts) {
        java.util.Set<ModelPart> inner = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (ModelPart p : parts) p.getAllParts().skip(1).forEach(inner::add);
        List<ModelPart> out = new java.util.ArrayList<>();
        for (ModelPart p : parts) if (!inner.contains(p)) out.add(p);
        return out;
    }

    // ================================================================== bubble + threads

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || BY_CASTER.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cp = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cp.x, -cp.y, -cp.z);
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(com.infinitystones.tensura.skill.ability.extra.fx.FxRT.GLOW);
        Matrix4f m = ps.last().pose();
        float time = (mc.level.getGameTime() + pt);
        for (St s : BY_CASTER.values()) {
            Entity tgt = mc.level.getEntity(s.target), cas = mc.level.getEntity(s.caster);
            if (tgt == null) continue;
            Vec3 c = tgt.getPosition(pt).add(0, tgt.getBbHeight() * 0.5, 0);
            float g = grip(s, pt), f = finish(s);
            float size = Math.max(tgt.getBbWidth(), tgt.getBbHeight());
            float r = size * 0.72F + 0.3F;
            float fade = 1;
            if (s.phase == 3) { r *= 0.55F * (1 - f) + 0.05F; fade = 1 - f * 0.5F; }
            else if (s.phase == 2) { r *= 1.3F + 1.4F * f; fade = 1 - f; }
            else if (g >= 0) r *= 1 - 0.35F * g; else r *= 1 - 0.3F * g;
            float press = Math.abs(g);
            sphere(vc, m, c, r, time, 0.012F + 0.02F * press, 0.1F + 0.16F * press, fade, press);
            float born = (net.minecraft.Util.getMillis() - s.bornAt) / 1000F;
            if (s.from != null && born < 0.6F) { // yank: a torn streak from where it stood, and a snap ring where it lands
                float k = born / 0.6F;
                for (int i = 0; i < 4; i++) {
                    Vec3 o = new Vec3(Mth.sin(i * 1.7F) * 0.25, Mth.cos(i * 2.3F) * 0.25, Mth.sin(i * 3.1F) * 0.25);
                    ribbon(vc, m, s.from.add(o), c.add(o), 0.05F * (1 - k) + 0.01F, 1F, 0.2F, 0.25F, 0.8F * (1 - k), c);
                }
                ring(vc, m, c, r * (1 + 2.5F * k), 0.06F * (1 - k), 1F, 0.3F, 0.35F, 0.9F * (1 - k), time);
            }
            if (s.phase == 3) { // implode: everything rushes IN — rings collapse, streaks converge, a speck burns hotter
                float big = size * 3F;
                for (int k = 0; k < 3; k++) {
                    float kk = ((f * 1.6F + k / 3F) % 1F);
                    ring(vc, m, c, big * (1 - kk) + 0.05F, 0.05F * (1 - kk) + 0.01F, 1F, 0.2F, 0.25F, 0.8F * kk, time + k * 30);
                }
                for (int i = 0; i < 16; i++) {
                    float a = i * 2.39996F, el = Mth.sin(i * 1.3F) * 0.9F;
                    Vec3 dir = new Vec3(Mth.cos(a) * Mth.cos(el), Mth.sin(el), Mth.sin(a) * Mth.cos(el));
                    float head = big * (1 - ((f * 2F + i * 0.13F) % 1F));
                    ribbon(vc, m, c.add(dir.scale(head + 0.6F)), c.add(dir.scale(head)), 0.025F, 1F, 0.35F, 0.4F, 0.7F, c);
                }
                sphere(vc, m, c, 0.06F + 0.1F * f, time, 0.9F, 0, 1, 0);
                if (f > 0.92F) sphere(vc, m, c, size * 1.4F * (f - 0.92F) / 0.08F, time, 0.6F, 0, 1, 0); // the pop
            } else if (s.phase == 2) { // burst: everything blows OUT — a wide shock ring, a second one, a white-hot flash
                ring(vc, m, c, r * (1 + 9F * f), 0.12F * (1 - f) + 0.02F, 1F, 0.15F, 0.2F, 1F - f, time);
                ring(vc, m, c, r * (0.6F + 5F * f), 0.05F * (1 - f), 1F, 0.8F, 0.8F, 0.8F * (1 - f), time + 40);
                sphere(vc, m, c, size * (0.3F + 1.2F * f), time, 0.5F * (1 - f) * (1 - f), 0, 1, 0);
            }
            if (cas instanceof Player pl && s.phase == 1) threads(vc, m, hand(pl, pt, cas == mc.player && mc.options.getCameraType().isFirstPerson()), c, r, time, press);
        }
        buf.endBatch(com.infinitystones.tensura.skill.ability.extra.fx.FxRT.GLOW);
        ps.popPose();
    }

    /** Rough world position of the gauntlet hand (front-left/right of the chest, reaching forward). */
    private static Vec3 hand(Player p, float pt, boolean firstPerson) {
        Vec3 eye = p.getEyePosition(pt);
        float yaw = p.getViewYRot(pt) * Mth.DEG_TO_RAD;
        Vec3 fwd = p.getViewVector(pt);
        var g = com.infinitystones.tensura.registry.ModItems.INFINITY_GAUNTLET.get();
        boolean off = !p.getMainHandItem().is(g);
        boolean right = (off ? p.getMainArm().getOpposite() : p.getMainArm()) == net.minecraft.world.entity.HumanoidArm.RIGHT;
        Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(right ? 1 : -1);
        return firstPerson ? eye.add(fwd.scale(0.9)).add(side.scale(0.35)).add(0, -0.25, 0)
                : eye.add(fwd.scale(0.75)).add(side.scale(0.35)).add(0, -0.15, 0);
    }

    /** Flat ring around c, tilted a little so it reads from the side too. */
    private static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, float r, float half, float rr, float gg, float bb, float al, float time) {
        int n = 48;
        float tilt = 0.25F * Mth.sin(time * 0.05F);
        for (int i = 0; i < n; i++) {
            float a0 = Mth.TWO_PI * i / n, a1 = Mth.TWO_PI * (i + 1) / n;
            Vec3 p0 = c.add(Mth.cos(a0) * r, Mth.sin(a0) * r * tilt, Mth.sin(a0) * r), p1 = c.add(Mth.cos(a1) * r, Mth.sin(a1) * r * tilt, Mth.sin(a1) * r);
            Vec3 q0 = c.add(Mth.cos(a0) * (r + half), Mth.sin(a0) * (r + half) * tilt, Mth.sin(a0) * (r + half));
            Vec3 q1 = c.add(Mth.cos(a1) * (r + half), Mth.sin(a1) * (r + half) * tilt, Mth.sin(a1) * (r + half));
            quad(vc, m, p0, p1, q1, q0, rr, gg, bb, al);
        }
    }

    private static void sphere(VertexConsumer vc, Matrix4f m, Vec3 c, float r, float time, float skin, float rim, float fade, float press) {
        float rr = ((RED >> 16) & 255) / 255F, gg = ((RED >> 8) & 255) / 255F, bb = (RED & 255) / 255F;
        int LAT = 14, LON = 24;
        for (int i = 0; i < LAT; i++) {
            float a0 = Mth.PI * i / LAT - Mth.HALF_PI, a1 = Mth.PI * (i + 1) / LAT - Mth.HALF_PI;
            for (int j = 0; j < LON; j++) {
                float b0 = Mth.TWO_PI * j / LON, b1 = Mth.TWO_PI * (j + 1) / LON;
                float wob0 = 1 + (0.025F + 0.07F * press * press) * Mth.sin(time * (0.3F + 0.9F * press) + i * 1.3F + j * 0.7F);
                Vec3 p00 = pt(c, r * wob0, a0, b0), p01 = pt(c, r * wob0, a0, b1), p11 = pt(c, r * wob0, a1, b1), p10 = pt(c, r * wob0, a1, b0);
                quad(vc, m, p00, p01, p11, p10, rr, gg, bb, skin * fade);
            }
        }
        // bright latitude lines drifting down the film: reads as a thin taut membrane
        for (int k = 0; k < 3; k++) {
            float a = ((time * 0.02F + k / 3F) % 1F) * Mth.PI - Mth.HALF_PI;
            float al = rim * fade * Mth.cos(a);
            for (int j = 0; j < LON; j++) {
                float b0 = Mth.TWO_PI * j / LON, b1 = Mth.TWO_PI * (j + 1) / LON;
                quad(vc, m, pt(c, r * 1.002F, a - 0.02F, b0), pt(c, r * 1.002F, a - 0.02F, b1), pt(c, r * 1.002F, a + 0.02F, b1), pt(c, r * 1.002F, a + 0.02F, b0), 1F, 0.35F, 0.4F, al);
            }
        }
    }

    private static Vec3 pt(Vec3 c, float r, float lat, float lon) {
        float cl = Mth.cos(lat);
        return c.add(r * cl * Mth.cos(lon), r * Mth.sin(lat), r * cl * Mth.sin(lon));
    }

    /** Three wavering red threads from the gauntlet to the bubble, tighter and brighter as the grip rises. */
    private static void threads(VertexConsumer vc, Matrix4f m, Vec3 from, Vec3 c, float r, float time, float press) {
        Vec3 d = c.subtract(from);
        double len = d.length();
        if (len < 0.5) return;
        Vec3 dir = d.scale(1 / len);
        Vec3 up = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 a = dir.cross(up).normalize(), b = dir.cross(a).normalize();
        Vec3 to = c.subtract(dir.scale(r));
        int N = 14;
        for (int k = 0; k < 3; k++) {
            float ph = k * 2.094F;
            Vec3 prev = from;
            for (int i = 1; i <= N; i++) {
                float u = i / (float) N;
                float amp = 0.18F * Mth.sin(u * Mth.PI) * (1 - 0.6F * press);
                float w = time * 0.35F + u * 9F + ph;
                Vec3 p = from.add(to.subtract(from).scale(u)).add(a.scale(Mth.cos(w) * amp)).add(b.scale(Mth.sin(w) * amp));
                ribbon(vc, m, prev, p, 0.018F + 0.02F * press, 1F, 0.12F + 0.25F * press, 0.18F, 0.35F + 0.4F * press, c);
                prev = p;
            }
        }
    }

    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 p0, Vec3 p1, float half, float r, float g, float b, float al, Vec3 ref) {
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 seg = p1.subtract(p0), toCam = cam.subtract(p0);
        Vec3 n = seg.cross(toCam);
        if (n.lengthSqr() < 1e-10) return;
        n = n.normalize().scale(half);
        quad(vc, m, p0.add(n), p1.add(n), p1.subtract(n), p0.subtract(n), r, g, b, al);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float r, float g, float bl, float al) {
        if (al <= 0.004F) return;
        al = Mth.clamp(al, 0, 1);
        v(vc, m, a, r, g, bl, al); v(vc, m, b, r, g, bl, al); v(vc, m, c, r, g, bl, al); v(vc, m, d, r, g, bl, al);
        v(vc, m, d, r, g, bl, al); v(vc, m, c, r, g, bl, al); v(vc, m, b, r, g, bl, al); v(vc, m, a, r, g, bl, al);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }

    // ================================================================== camera: shake, squeeze of the view, red vignette

    /** Strength of the camera's reaction for the local player (caster or captive), 0..1. */
    private static float feel() {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        St s = BY_CASTER.get(p.getId());
        if (s == null) s = BY_TARGET.get(p.getId());
        if (s == null) return 0;
        if (s.phase != 1) return 1 - finish(s);
        float born = (net.minecraft.Util.getMillis() - s.bornAt) / 1000F;
        return Math.max(Math.abs(s.shown) * Math.abs(s.shown) * 0.6F, born < 0.35F ? 0.8F * (1 - born / 0.35F) : 0);
    }

    @SubscribeEvent
    public static void shake(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles e) {
        float k = feel();
        if (k <= 0.01F) return;
        float t = (float) (net.minecraft.Util.getMillis() / 1000.0);
        e.setPitch(e.getPitch() + Mth.sin(t * 61F) * 1.1F * k);
        e.setYaw(e.getYaw() + Mth.sin(t * 53F + 1) * 0.9F * k);
        e.setRoll(e.getRoll() + Mth.sin(t * 37F + 2) * 1.6F * k);
    }

    @SubscribeEvent
    public static void fov(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov e) {
        St s = mine();
        if (s == null) return;
        float g = s.phase == 1 ? s.shown : s.phase == 3 ? 1 - finish(s) * 2 : -1 + finish(s);
        e.setFOV(e.getFOV() * (1 - 0.08F * g)); // crushing narrows the view, tearing widens it
    }

    @SubscribeEvent
    public static void vignette(RenderGuiEvent.Pre e) {
        float k = feel();
        var p = Minecraft.getInstance().player;
        boolean captive = p != null && BY_TARGET.containsKey(p.getId());
        if (captive) k = Math.max(k, 0.55F);
        if (k <= 0.02F) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), a = (int) (Mth.clamp(k, 0, 1) * 150);
        int edge = (a << 24) | 0x5A0006, clear = 0x005A0006;
        int d = h / 3;
        g.fillGradient(0, 0, w, d, edge, clear);
        g.fillGradient(0, h - d, w, h, clear, edge);
        for (int x = 0; x < d; x += 2) { // side bands, fading inward
            int ai = (int) (a * (1 - x / (float) d));
            g.fill(x, 0, x + 2, h, (ai << 24) | 0x5A0006);
            g.fill(w - x - 2, 0, w - x, h, (ai << 24) | 0x5A0006);
        }
    }

    // ================================================================== controls + panel

    private static St mine() {
        var p = Minecraft.getInstance().player;
        return p == null ? null : BY_CASTER.get(p.getId());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void scroll(InputEvent.MouseScrollingEvent e) {
        St s = mine();
        if (s == null || s.phase != 1 || Minecraft.getInstance().screen != null) return;
        e.setCanceled(true);
        PacketDistributor.sendToServer(new V2aNet.Input(e.getScrollDeltaY() > 0 ? 10 : 11));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interaction(InputEvent.InteractionKeyMappingTriggered e) {
        St s = mine();
        if (s == null) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (e.isUseItem() && s.phase == 1) PacketDistributor.sendToServer(new V2aNet.Input(2));
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        St s = mine();
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        var font = mc.font;
        long now = net.minecraft.Util.getMillis();
        int w = g.guiWidth(), h = g.guiHeight();
        int pw = 236, ph = 54, x0 = w / 2 - pw / 2, y0 = h - 62 - ph;
        int red = 0xFFE0303A, redDim = 0xFF7A1A20;
        g.fillGradient(x0, y0, x0 + pw, y0 + ph, 0xD8140606, 0xE8080303);
        g.fill(x0 + 1, y0 + 1, x0 + pw - 1, y0 + 2, 0x40FF9090);
        g.renderOutline(x0, y0, pw, ph, redDim);
        for (int[] c : new int[][]{{x0, y0}, {x0 + pw - 3, y0}, {x0, y0 + ph - 3}, {x0 + pw - 3, y0 + ph - 3}}) g.fill(c[0], c[1], c[0] + 3, c[1] + 3, red);
        g.drawCenteredString(font, Component.translatable("infinity.v2a.hold.title").withStyle(net.minecraft.ChatFormatting.BOLD), w / 2, y0 + 5, red);
        // grip gauge: centre = neutral, left = tear, right = crush
        int gx = w / 2 - 80, gy = y0 + 20, gw = 160;
        g.fill(gx, gy, gx + gw, gy + 7, 0x55301010);
        g.fill(w / 2, gy - 2, w / 2 + 1, gy + 9, 0xFFB0A0A0);
        float gr = s.shown;
        int fillTo = w / 2 + Math.round(gr * gw / 2F);
        boolean max = Math.abs(s.grip) >= 0.999F;
        int col = max ? ((int) (160 + 95 * (0.5F + 0.5F * Mth.sin(now / 80F))) << 24) | 0xFF2020 : 0xFFD83040;
        if (fillTo > w / 2) g.fill(w / 2 + 1, gy, fillTo, gy + 7, col); else if (fillTo < w / 2) g.fill(fillTo, gy, w / 2, gy + 7, col);
        g.fill(Math.min(fillTo, w / 2), gy, Math.max(fillTo, w / 2 + 1), gy + 1, 0x60FFFFFF);
        g.drawString(font, Component.translatable("infinity.v2a.hold.tear"), gx - 4 - font.width(Component.translatable("infinity.v2a.hold.tear")), gy, 0xFFC8A0A0, false);
        g.drawString(font, Component.translatable("infinity.v2a.hold.crush"), gx + gw + 4, gy, 0xFFC8A0A0, false);
        if (max) g.drawCenteredString(font, Component.translatable(s.grip > 0 ? "infinity.v2a.hold.finish.crush" : "infinity.v2a.hold.finish.tear"), w / 2, gy + 10, col);
        // key chips
        int cy = y0 + 38;
        String[][] chips = {{"↕", "infinity.v2a.hold.key.press"}, {"RMB", "infinity.v2a.hold.key.release"}};
        int total = 0;
        int[] cw = new int[chips.length];
        for (int i = 0; i < chips.length; i++) { cw[i] = font.width(chips[i][0]) + 9 + font.width(Component.translatable(chips[i][1])); total += cw[i] + (i > 0 ? 14 : 0); }
        int cx = w / 2 - total / 2;
        for (int i = 0; i < chips.length; i++) {
            int kw = font.width(chips[i][0]) + 6;
            g.fill(cx, cy - 2, cx + kw, cy + 10, 0xFF2A1010);
            g.renderOutline(cx, cy - 2, kw, 12, redDim);
            g.drawString(font, chips[i][0], cx + 3, cy, red, false);
            g.drawString(font, Component.translatable(chips[i][1]), cx + kw + 3, cy, 0xFFD8C8C8, false);
            cx += cw[i] + 14;
        }
    }

    private HoldClient() {}
}
