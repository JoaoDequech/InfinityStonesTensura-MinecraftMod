package com.infinitystones.tensura.client.render;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Snapped creatures turning to dust in the wind, like the film: the body freezes (server), greys and darkens, and
 * sheds flakes in its own colours (spawn-egg palette, else ash) that the wind carries off, from the feet up; at the
 * end the body is gone and the last of it blows away. Purely visual; the server removes the entity.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class DustFx {
    private record Fade(long start, int ticks, float wx, float wz, int[] colors) {}
    private static final Map<Integer, Fade> FADING = new HashMap<>();
    private static final RandomSource RNG = RandomSource.create();
    private static final int[] ASH = {0xFF8A8178, 0xFF5E5650, 0xFF3B3632, 0xFFB0A89C};
    private static boolean drawing;

    /** Server: this entity starts to dust away for {@code ticks}, blown toward (wx, wz). */
    public static void start(int entity, int ticks, float wx, float wz) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entity);
        int[] cols = ASH;
        if (e != null) {
            SpawnEggItem egg = SpawnEggItem.byId(e.getType());
            if (egg != null) cols = new int[]{0xFF000000 | egg.getColor(0), 0xFF000000 | egg.getColor(1), ASH[0], ASH[1]};
        }
        if (FADING.size() > 512) FADING.clear();
        FADING.put(entity, new Fade(mc.level.getGameTime(), Math.max(10, ticks), wx, wz, cols));
    }

    private static float progress(Fade f, float pt) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 1 : Mth.clamp((mc.level.getGameTime() - f.start + pt) / f.ticks, 0, 1);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || FADING.isEmpty()) return;
        long now = mc.level.getGameTime();
        for (Iterator<Map.Entry<Integer, Fade>> it = FADING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Fade> en = it.next();
            Fade f = en.getValue();
            if (now - f.start > f.ticks + 60) { it.remove(); continue; }
            Entity ent = mc.level.getEntity(en.getKey());
            if (ent == null || now - f.start > f.ticks + 2) continue;
            float p = progress(f, 0);
            AABB b = ent.getBoundingBox();
            double h = b.getYsize(), w = b.getXsize();
            int n = Mth.clamp((int) (w * h * 5 * (0.4F + p)), 2, 26);
            if (p > 0.85F) n *= 3; // the last of the body blows away
            for (int i = 0; i < n; i++) {
                // flakes peel off a band that climbs from the feet to the head
                double y = b.minY + h * Mth.clamp(p * 1.15 - RNG.nextDouble() * 0.35, 0, 1);
                double x = b.minX + RNG.nextDouble() * w, z = b.minZ + RNG.nextDouble() * b.getZsize();
                int col = f.colors[RNG.nextInt(f.colors.length)];
                RelicParticles.Mote m = new RelicParticles.Mote(mc.level, x, y, z, col, RelicParticles.sprite("stone_mote"), false);
                double gust = 0.05 + RNG.nextDouble() * 0.09;
                m.rise = 0.006F + RNG.nextFloat() * 0.01F;
                mc.particleEngine.add(m.push(f.wx * gust + RNG.nextGaussian() * 0.01, 0.01 + RNG.nextDouble() * 0.02, f.wz * gust + RNG.nextGaussian() * 0.01));
            }
            // a few glowing embers at the crumbling edge, drifting further than the ash
            if (RNG.nextFloat() < 0.5F) {
                double y = b.minY + h * Mth.clamp(p * 1.15, 0, 1);
                RelicParticles.Mote em = new RelicParticles.Mote(mc.level, b.minX + RNG.nextDouble() * w, y, b.minZ + RNG.nextDouble() * b.getZsize(),
                        0xFFC27A, RelicParticles.sprite("stone_spark"), false);
                em.rise = 0.012F;
                mc.particleEngine.add(em.push(f.wx * 0.16, 0.02, f.wz * 0.16));
            }
        }
    }

    /** Grey and darken the body as it goes; hide it once it has blown away. */
    @SubscribeEvent
    public static void render(RenderLivingEvent.Pre<LivingEntity, ?> e) {
        if (drawing || FADING.isEmpty()) return;
        Fade f = FADING.get(e.getEntity().getId());
        if (f == null) return;
        float p = progress(f, e.getPartialTick());
        e.setCanceled(true);
        if (p >= 0.9F) return;
        LivingEntity ent = e.getEntity();
        drawing = true;
        try {
            float yaw = Mth.rotLerp(e.getPartialTick(), ent.yRotO, ent.getYRot());
            @SuppressWarnings("unchecked")
            var r = (net.minecraft.client.renderer.entity.LivingEntityRenderer<LivingEntity, ?>) e.getRenderer();
            r.render(ent, yaw, e.getPartialTick(), e.getPoseStack(), tinted(e.getMultiBufferSource(), Math.min(1F, p * 1.3F)), e.getPackedLight());
        } finally {
            drawing = false;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { FADING.clear(); }

    /** A buffer source whose vertex colours drift toward dark ash grey by k (0..1). */
    private static MultiBufferSource tinted(MultiBufferSource src, float k) {
        return type -> new Tint(src.getBuffer(type), k);
    }

    private record Tint(VertexConsumer d, float k) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { d.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            float grey = (r * 0.3F + g * 0.59F + b * 0.11F) * (1 - 0.6F * k);
            d.setColor((int) Mth.lerp(k, r, grey), (int) Mth.lerp(k, g, grey * 0.95F), (int) Mth.lerp(k, b, grey * 0.9F), a);
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { d.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { d.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { d.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { d.setNormal(x, y, z); return this; }
    }

    private DustFx() {}
}
