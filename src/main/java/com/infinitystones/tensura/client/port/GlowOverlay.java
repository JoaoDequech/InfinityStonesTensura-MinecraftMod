package com.infinitystones.tensura.client.port;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Soul Glow, drawn by us: every revealed entity gets a soul-light shell (soft fill + bright edges) that shows through
 * walls. It does not depend on the vanilla outline pass (which some packs break), on the entity's own renderer (which
 * invisibility or other mods may skip) or on Entity Culling. Colour tells what it is: players gold, hostiles red,
 * neutrals orange, animals green, anything else (items, vehicles, projectiles) pale blue. Only the user sees it.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GlowOverlay {
    /** Additive soul light with no depth test: visible behind blocks. */
    private static final RenderType XRAY = Types.xray();

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean glow = GlowView.active();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(XRAY);
        float t = (mc.level.getGameTime() + pt) / 20F;
        int drawn = 0;
        for (Entity en : mc.level.entitiesForRendering()) {
            boolean sight = sight(en);
            if (!sight && !(glow && GlowView.outlined(en))) continue;
            if (++drawn > 400) break; // a mob farm must not cost the frame
            Vec3 lerp = en.getPosition(pt).subtract(en.position());
            AABB b = en.getBoundingBox().move(lerp).inflate(0.04);
            double d = Math.sqrt(b.getCenter().distanceToSqr(cam));
            float fade = Mth.clamp(1.15F - (float) (d / (glow ? GlowView.range() : 64)), 0.35F, 1F);
            float pulse = 0.5F + 0.5F * Mth.sin(t * 4F + en.getId() * 0.37F);
            int c = sight && !glow ? 0xFF8A1E : color(en);
            float r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, bl = (c & 255) / 255F;
            box(vc, m, b, r, g, bl, (0.07F + 0.06F * pulse) * fade);
            edges(vc, m, b, cam, r, g, bl, (0.55F + 0.35F * pulse) * fade, 0.025 + d * 0.0015);
        }
        buf.endBatch(XRAY);
        ps.popPose();
    }

    /** Soul Sight marks the souls it reveals with a private client team. */
    static boolean sight(Entity e) {
        var team = e.getTeam();
        return team != null && "inf_soul_sight".equals(team.getName());
    }

    private static int color(Entity e) {
        if (e instanceof Player) return 0xFFD34A;
        if (e instanceof Enemy) return 0xFF3B3B;
        if (e instanceof NeutralMob) return 0xFF9A2E;
        if (e instanceof Animal || e instanceof WaterAnimal) return 0x5CFF8A;
        if (e instanceof LivingEntity) return 0xFFB060;
        return 0x8CCBFF;
    }

    private static void box(VertexConsumer vc, Matrix4f m, AABB b, float r, float g, float bl, float a) {
        float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ, x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
        quad(vc, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, bl, a);
        quad(vc, m, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, bl, a);
        quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, bl, a);
        quad(vc, m, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, r, g, bl, a);
        quad(vc, m, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, bl, a);
        quad(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, bl, a);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, float r, float g, float b, float a) {
        vc.addVertex(m, ax, ay, az).setColor(r, g, b, a);
        vc.addVertex(m, bx, by, bz).setColor(r, g, b, a);
        vc.addVertex(m, cx, cy, cz).setColor(r, g, b, a);
        vc.addVertex(m, dx, dy, dz).setColor(r, g, b, a);
        vc.addVertex(m, dx, dy, dz).setColor(r, g, b, a);
        vc.addVertex(m, cx, cy, cz).setColor(r, g, b, a);
        vc.addVertex(m, bx, by, bz).setColor(r, g, b, a);
        vc.addVertex(m, ax, ay, az).setColor(r, g, b, a);
    }

    private static void edges(VertexConsumer vc, Matrix4f m, AABB b, Vec3 cam, float r, float g, float bl, float a, double w) {
        double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
        for (double y : ys) for (double z : zs) bar(vc, m, new Vec3(b.minX, y, z), new Vec3(b.maxX, y, z), cam, r, g, bl, a, w);
        for (double x : xs) for (double z : zs) bar(vc, m, new Vec3(x, b.minY, z), new Vec3(x, b.maxY, z), cam, r, g, bl, a, w);
        for (double x : xs) for (double y : ys) bar(vc, m, new Vec3(x, y, b.minZ), new Vec3(x, y, b.maxZ), cam, r, g, bl, a, w);
    }

    /** A line as a thin quad facing the camera (core profile has no wide lines). */
    private static void bar(VertexConsumer vc, Matrix4f m, Vec3 p0, Vec3 p1, Vec3 cam, float r, float g, float b, float a, double w) {
        Vec3 seg = p1.subtract(p0), n = seg.cross(cam.subtract(p0.add(seg.scale(0.5))));
        if (n.lengthSqr() < 1e-8) return;
        n = n.normalize().scale(w);
        quad(vc, m, (float) (p0.x + n.x), (float) (p0.y + n.y), (float) (p0.z + n.z), (float) (p1.x + n.x), (float) (p1.y + n.y), (float) (p1.z + n.z),
                (float) (p1.x - n.x), (float) (p1.y - n.y), (float) (p1.z - n.z), (float) (p0.x - n.x), (float) (p0.y - n.y), (float) (p0.z - n.z), r, g, b, a);
    }

    /** RenderType's state shards are protected: build ours from a subclass. */
    private abstract static class Types extends RenderType {
        private Types() { super("", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {}); }

        static RenderType xray() {
            return create("infinity_soul_xray", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, true,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                            .setTransparencyState(LIGHTNING_TRANSPARENCY)
                            .setDepthTestState(NO_DEPTH_TEST)
                            .setWriteMaskState(COLOR_WRITE)
                            .setCullState(NO_CULL)
                            .createCompositeState(false));
        }
    }

    private GlowOverlay() {}
}
