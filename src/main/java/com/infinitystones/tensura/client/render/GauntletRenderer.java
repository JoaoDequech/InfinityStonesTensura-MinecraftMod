package com.infinitystones.tensura.client.render;

import com.infinitystones.tensura.skill.Stone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.minecraft.util.Mth;
import javax.annotation.Nullable;
import java.util.UUID;

/**
 * The Infinity Gauntlet: gold articulated model (item/gauntlet/base) with six sockets. A socket lights up (full-bright
 * gem + glow) when the wearer carries that stone; otherwise it shows dark, unlit glass. With all six, a golden aura
 * breathes around the hand. Third person is drawn on the arm by {@link GauntletLayer}.
 */
public final class GauntletRenderer extends BlockEntityWithoutLevelRenderer {
    public GauntletRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return; // on the arm (GauntletLayer)
        boolean dormant = ctx == ItemDisplayContext.GROUND || ctx == ItemDisplayContext.FIXED || ctx == ItemDisplayContext.HEAD;
        pose.pushPose();
        if (ctx.firstPerson()) { // a small "kick" when a power fires (GauntletFx.pulse)
            float t = GauntletFx.elapsed();
            if (t >= 0) { // anticipation (pull back), thrust with overshoot, then settle
                float f = t < 0.1F ? -0.35F * (t / 0.1F)
                        : t < 0.28F ? Mth.lerp(easeOutBack((t - 0.1F) / 0.18F), -0.35F, 1F)
                        : (1F - (t - 0.28F) / 0.72F) * (1F - (t - 0.28F) / 0.72F);
                float k = GauntletFx.strongest();
                pose.translate(0.5F, 0.4F, 0.5F);
                pose.translate(0F, 0.04F * f, 0.16F * f);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-12F * f));
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(3F * Mth.sin(t * 50F) * k));
                pose.scale(1 + 0.08F * k, 1 + 0.08F * k, 1 + 0.08F * k);
                pose.translate(-0.5F, -0.4F, -0.5F);
            }
        }
        render(pose, buf, light, overlay, dormant ? null : Minecraft.getInstance().player, ctx);
        pose.popPose();
    }

    private static float easeOutBack(float x) { float c1 = 1.70158F, c3 = c1 + 1; return 1 + c3 * (float) Math.pow(x - 1, 3) + c1 * (float) Math.pow(x - 1, 2); }

    /** Draws the gauntlet in model space (0..1 block, fingers +Y, back of the hand +Z). */
    public static void render(PoseStack pose, MultiBufferSource buf, int light, int overlay, @Nullable Player holder, ItemDisplayContext ctx) {
        if (holder != null && ctx != ItemDisplayContext.GUI && BodyPoseClient.veiled(holder.getId())) return;
        VertexConsumer vc = buf.getBuffer(Sheets.translucentItemSheet());
        float curl = holder == null ? 0F : GauntletPose.curl(holder);
        float[] snap = holder == null ? null : GauntletPose.snapFingers(holder);
        if (snap != null) fist(pose, vc, light, overlay, snap[0], snap[1], snap[2], snap[3], snap[4]);
        else if (curl < 0.01F) GlowFx.renderModel(GlowFx.baked("item/gauntlet/base"), pose, vc, light, overlay, 1F, 1F, 1F, 1F);
        else fist(pose, vc, light, overlay, curl);
        int mask = holder == null ? 0 : mask(holder);
        boolean world = GlowFx.inWorld(ctx);
        float time = GlowFx.seconds();
        float gui = ctx == ItemDisplayContext.GUI ? 0.7F : 1F;
        for (Stone s : Stone.values()) {
            float boost = holder == null ? 0F : Math.max(GauntletFx.strength(holder, s.ordinal()), 0.75F * BodyPoseClient.glow(holder.getId(), s.ordinal()));
            boolean lit = (mask & (1 << s.ordinal())) != 0 || boost > 0;
            float[] c = VisualLayout.GAUNTLET_SOCKETS.get(s.key);
            if (c != null) { // faceted stone set in its socket, crown facing out of the hand
                pose.pushPose();
                pose.translate(c[0], c[1], c[2] - 0.012F);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90F));
                if (s == Stone.MIND) pose.scale(1.25F, 0.8F, 1.25F); else pose.scale(1F, 0.75F, 1F);
                GemMesh.draw(pose, buf, s, s == Stone.MIND ? 0.07F : 0.05F, lit ? 1F : 0F, boost);
                pose.popPose();
            }
            if (lit && c != null) {
                float p = GlowFx.pulse(2.6F, s.ordinal() * 1.1F);
                float size = s == Stone.MIND ? 0.13F : 0.085F;
                GlowFx.billboard(pose, buf, GlowFx.HALO, world, c[0], c[1], c[2] + 0.03F, size * (1.6F + 0.4F * p + 3.2F * boost), s.color(), (0.55F + 0.35F * p + 0.9F * boost) * gui, 0);
                float flare = Math.max(p > 0.6F ? (p - 0.6F) * 1.2F : 0F, boost * 1.3F);
                if (flare > 0) GlowFx.billboard(pose, buf, GlowFx.FLARE, world, c[0], c[1], c[2] + 0.04F, size * (1.8F + 4F * boost), s.color(), flare * gui, time * 0.5F + s.ordinal() + boost * 2F);
                if (boost > 0.05F) // expanding shock ring
                    GlowFx.billboard(pose, buf, GlowFx.SHOCK_RING, world, c[0], c[1], c[2] + 0.05F, size * (2F + 7F * (1 - boost)), s.color(), boost * 0.8F * gui, time);
            }
        }
        if (holder != null && ctx != ItemDisplayContext.GUI) GauntletAura.draw(pose, buf, holder, world);
        if (holder != null && ctx != ItemDisplayContext.GUI) snapBurst(pose, buf, holder, world, time);
        if (mask == 0b111111) {
            float p = GlowFx.pulse(1.4F, 0);
            GlowFx.billboard(pose, buf, GlowFx.HALO, world, 0.5F, 0.55F, 0.6F, 0.7F + 0.08F * p, GlowFx.GOLD, (0.16F + 0.14F * p) * gui, 0);
        }
    }

    /**
     * The snap leaving the fingertips (where thumb and middle finger met): a white-hot core, a six-colour starburst,
     * staggered shock rings in the stones' colours. Drawn in the gauntlet's own space, so first and third person match.
     */
    /** Set by the first-person arm while it draws: the burst is scaled for a fist right in front of the eye. */
    public static boolean onScreen;

    private static void snapBurst(PoseStack pose, MultiBufferSource buf, Player holder, boolean world, float time) {
        float s = GauntletPose.sinceSnap(holder);
        if (s < 0 || s > 1.1F) return;
        float x = 0.56F, y = 0.98F, z = 0.62F;
        // on screen the fist sits half a block from the eye: full-size flares would white the whole view and hide the snap
        float k = onScreen ? com.infinitystones.tensura.client.LabTune.f("b.k", 0.32F) : 1F, ki = onScreen ? com.infinitystones.tensura.client.LabTune.f("b.ki", 0.7F) : 1F;
        float grow = 1 - (float) Math.pow(1 - Mth.clamp(s / 0.18F, 0, 1), 3);
        float fade = 1 - Mth.clamp(s / 1.1F, 0, 1);
        float core = Mth.clamp(1 - s / 0.3F, 0, 1);
        if (core > 0) {
            GlowFx.billboard(pose, buf, GlowFx.HALO, world, x, y, z, (0.3F + 1.1F * grow) * k, 0xFFFFFFFF, 1.3F * ki * core * core, 0);
            GlowFx.billboard(pose, buf, GlowFx.FLARE, world, x, y, z, (0.5F + 3F * grow) * k, 0xFFFFF4E0, 1.2F * ki * core, time * 2F);
        }
        Stone[] st = Stone.values();
        for (int i = 0; i < st.length; i++) {
            float spin = i * 1.047F + s * (i % 2 == 0 ? 2.2F : -2.2F);
            GlowFx.billboard(pose, buf, GlowFx.FLARE, world, x, y, z, (0.5F + 3.6F * grow) * (0.8F + 0.08F * i) * k, st[i].color(), 1.2F * ki * fade * fade, spin);
        }
        for (int j = 0; j < 3; j++) {
            float sj = s - j * 0.09F;
            if (sj <= 0) continue;
            float a = 1 - Mth.clamp(sj / 0.75F, 0, 1);
            if (a <= 0) continue;
            GlowFx.billboard(pose, buf, GlowFx.SHOCK_RING, world, x, y, z, (0.3F + 6.5F * (float) Math.pow(sj, 0.6)) * (onScreen ? 0.6F : 1F), j == 0 ? 0xFFFFFFFF : st[(j * 2 + 1) % 6].color(), 1.1F * a, time);
        }
    }

    private static final String[] FINGERS = {"soul", "reality", "space", "power"}; // little finger .. index (x 5, 7, 9, 11 px)

    /**
     * The gauntlet split into palm + finger segments (notes/tools/gauntlet_split.py), each segment turned about its
     * joint: fingers curl toward the palm (-Z) little finger first, the thumb folds across them. curl 0..1.
     */
    private static void fist(PoseStack pose, VertexConsumer vc, int light, int overlay, float curl) {
        float[] f = new float[4];
        for (int i = 0; i < 4; i++) f[i] = Mth.clamp((curl - 0.05F * i) / 0.85F, 0F, 1F);
        fist(pose, vc, light, overlay, f[0], f[1], f[2], f[3], Mth.clamp((curl - 0.25F) / 0.75F, 0F, 1F));
    }

    /** Each finger on its own (little, ring, middle, index) plus the thumb, all 0 open .. 1 closed. */
    private static void fist(PoseStack pose, VertexConsumer vc, int light, int overlay, float little, float ring, float middle, float index, float thumb) {
        float[] fc = {little, ring, middle, index};
        GlowFx.renderModel(GlowFx.baked("item/gauntlet/palm"), pose, vc, light, overlay, 1F, 1F, 1F, 1F);
        for (int i = 0; i < FINGERS.length; i++) {
            float c = fc[i];
            float x = (5 + 2 * i) / 16F;
            pose.pushPose();
            joint(pose, x, 11F / 16F, 8.25F / 16F, com.mojang.math.Axis.XP.rotationDegrees(-80F * c));
            segment(pose, vc, light, overlay, FINGERS[i] + "_1");
            joint(pose, x, 14F / 16F, 8.25F / 16F, com.mojang.math.Axis.XP.rotationDegrees(-95F * c));
            segment(pose, vc, light, overlay, FINGERS[i] + "_2");
            joint(pose, x, 15.85F / 16F, 7.48F / 16F, com.mojang.math.Axis.XP.rotationDegrees(-70F * c));
            segment(pose, vc, light, overlay, FINGERS[i] + "_3");
            pose.popPose();
        }
        float t = thumb; // the thumb closes last, over the fingers
        pose.pushPose();
        joint(pose, 12F / 16F, 4.5F / 16F, 8.25F / 16F, com.mojang.math.Axis.YP.rotationDegrees(75F * t));
        joint(pose, 12F / 16F, 4.5F / 16F, 8.25F / 16F, com.mojang.math.Axis.ZP.rotationDegrees(40F * t));
        segment(pose, vc, light, overlay, "thumb_1");
        joint(pose, 14.45F / 16F, 7.81F / 16F, 8.25F / 16F, com.mojang.math.Axis.ZP.rotationDegrees(40F * t));
        segment(pose, vc, light, overlay, "thumb_2");
        pose.popPose();
    }

    private static void joint(PoseStack pose, float x, float y, float z, org.joml.Quaternionf q) {
        pose.translate(x, y, z);
        pose.mulPose(q);
        pose.translate(-x, -y, -z);
    }

    private static void segment(PoseStack pose, VertexConsumer vc, int light, int overlay, String name) {
        GlowFx.renderModel(GlowFx.baked("item/gauntlet/seg_" + name), pose, vc, light, overlay, 1F, 1F, 1F, 1F);
    }

    // --------------------------------------------------------------- which stones the wearer carries (cached per tick)

    private static UUID cachedFor;
    private static long cachedTick = Long.MIN_VALUE;
    private static int cachedMask;

    public static int mask(Player p) {
        long tick = p.level().getGameTime();
        if (p.getUUID().equals(cachedFor) && tick == cachedTick) return cachedMask;
        int m = 0;
        for (Stone s : Stone.values()) if (s.isHeldBy(p)) m |= 1 << s.ordinal();
        cachedFor = p.getUUID(); cachedTick = tick; cachedMask = m;
        return m;
    }
}
