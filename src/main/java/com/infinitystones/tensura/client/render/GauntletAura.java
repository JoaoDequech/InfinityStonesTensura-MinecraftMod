package com.infinitystones.tensura.client.render;

import com.infinitystones.tensura.skill.Stone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

/**
 * The stone's own sign around the gauntlet while one of its powers is being cast (drawn in the gauntlet's model space, so
 * it shows the same in first and third person, for the caster and everyone watching):
 * Time = a clock ring around the wrist that spins forward, backward (rewinds) or stands still (stops); Power = shock rings
 * pumping out of the knuckles; Space = shards orbiting the hand; Reality = a jagged ring that glitches; Soul = embers
 * rising off the fist; Mind = sparks circling the back of the hand.
 */
public final class GauntletAura {
    // model space of the gauntlet item (0..1): the arm runs along +Y, the back of the hand faces +Z
    private static final float CX = 0.5F, CY = 0.42F, CZ = 0.5F;

    public static void draw(PoseStack pose, MultiBufferSource buf, Player p, boolean world) {
        int id = p.getId();
        int st = BodyPoseClient.stone(id);
        if (st < 0 || st >= Stone.values().length) return;
        float w = BodyPoseClient.weight(id);
        if (w <= 0.01F) return;
        Stone s = Stone.values()[st];
        float t = BodyPoseClient.age(id);
        String node = BodyPoseClient.node(id);
        int c = s.color();
        float r = ((c >> 16) & 255) / 255F, g = ((c >> 8) & 255) / 255F, b = (c & 255) / 255F;
        VertexConsumer vc = buf.getBuffer(com.infinitystones.tensura.skill.ability.extra.fx.FxRT.GLOW);
        Matrix4f m = pose.last().pose();
        switch (s) {
            case TIME -> {
                // direction from the power: rewinds run backward, stops stand still with a slow tremor, the rest run forward
                float dir = node.contains("rewind") || node.contains("past") || node.contains("restor") || node.contains("undo") || node.contains("return") ? -1
                        : node.contains("stop") || node.contains("freeze") || node.contains("stasis") || node.contains("slow") ? 0 : 1;
                float speed = node.contains("fast") || node.contains("cataclysm") || node.contains("lapse") ? 3.2F : 1.4F;
                float spin = dir == 0 ? Mth.sin(t * 9F) * 0.04F : dir * t * speed * (1 + t * 0.4F);
                ring(vc, m, 0.36F, 0.012F, r, g, b, 0.55F * w, 48);
                ring(vc, m, 0.30F, 0.006F, r, g, b, 0.35F * w, 48);
                for (int i = 0; i < 12; i++) { // hour ticks, the 12 o'clock one bigger and whiter
                    float a = spin + i * Mth.TWO_PI / 12F, len = i == 0 ? 0.07F : 0.04F;
                    tick(vc, m, a, 0.36F, 0.36F + len, i == 0 ? 0.02F : 0.011F, i == 0 ? 1F : r, i == 0 ? 1F : g, i == 0 ? 1F : b, 0.85F * w);
                }
                tick(vc, m, spin * 12F, 0.0F, 0.27F, 0.01F, 1F, 1F, 1F, 0.6F * w); // minute hand
                tick(vc, m, spin, 0.0F, 0.18F, 0.016F, r, g, b, 0.8F * w);         // hour hand
            }
            case POWER -> {
                for (int i = 0; i < 3; i++) { // shock rings pumping outward
                    float k = (t * 1.6F + i / 3F) % 1F;
                    ring(vc, m, 0.25F + 0.45F * k, 0.02F * (1 - k) + 0.004F, r, g, b, 0.7F * w * (1 - k), 40);
                }
            }
            case SPACE -> {
                for (int i = 0; i < 8; i++) {
                    float a = t * (1.6F + (i % 3) * 0.5F) + i * 0.785F, rad = 0.34F + 0.06F * Mth.sin(t * 2F + i);
                    float y = CY + 0.12F * Mth.sin(a * 1.3F + i);
                    spark(vc, m, CX + Mth.cos(a) * rad, y, CZ + Mth.sin(a) * rad, 0.03F, r, g, b, 0.85F * w);
                }
            }
            case REALITY -> {
                int seed = (int) (t * 14F);
                for (int i = 0; i < 36; i++) { // jagged ring, a new glitch shape 14 times a second
                    float a0 = i * Mth.TWO_PI / 36F, a1 = (i + 1) * Mth.TWO_PI / 36F;
                    float j0 = 0.33F + 0.05F * hash(seed, i), j1 = 0.33F + 0.05F * hash(seed, i + 1);
                    seg(vc, m, a0, j0, a1, j1, CY + 0.02F * hash(seed + 7, i), 0.014F, r, g, b, (hash(seed + 3, i) > 0.85F ? 0.15F : 0.75F) * w);
                }
            }
            case SOUL -> {
                for (int i = 0; i < 10; i++) {
                    float k = (t * 0.7F + i * 0.1F) % 1F, a = i * 2.4F + t * 0.6F;
                    spark(vc, m, CX + Mth.cos(a) * 0.3F * (1 - k * 0.5F), CY + 0.1F + k * 0.6F, CZ + Mth.sin(a) * 0.3F * (1 - k * 0.5F),
                            0.035F * (1 - k), r, g, b, 0.8F * w * (1 - k));
                }
            }
            case MIND -> {
                for (int i = 0; i < 6; i++) {
                    float a = t * 3F + i * 1.047F, tw = 0.5F + 0.5F * Mth.sin(t * 20F + i * 2F);
                    spark(vc, m, CX + Mth.cos(a) * 0.32F, CY + 0.18F + 0.05F * Mth.sin(a * 2F), CZ + Mth.sin(a) * 0.32F, 0.025F + 0.02F * tw, r, g, b, 0.85F * w * tw);
                }
            }
        }
    }

    private static float hash(int a, int b) {
        int h = a * 73856093 ^ b * 19349663;
        h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
        return (h & 0xFFFF) / 65535F;
    }

    /** Flat ring around the wrist (in the XZ plane), drawn as quads both sides. */
    private static void ring(VertexConsumer vc, Matrix4f m, float rad, float half, float r, float g, float b, float al, int n) {
        for (int i = 0; i < n; i++) seg(vc, m, i * Mth.TWO_PI / n, rad, (i + 1) * Mth.TWO_PI / n, rad, CY, half, r, g, b, al);
    }

    private static void seg(VertexConsumer vc, Matrix4f m, float a0, float r0, float a1, float r1, float y, float half, float r, float g, float b, float al) {
        float x0 = CX + Mth.cos(a0) * r0, z0 = CZ + Mth.sin(a0) * r0, x1 = CX + Mth.cos(a1) * r1, z1 = CZ + Mth.sin(a1) * r1;
        quad(vc, m, x0, y - half, z0, x1, y - half, z1, x1, y + half, z1, x0, y + half, z0, r, g, b, al);
        float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1); // flat band too, so it reads from above
        quad(vc, m, x0 - c0 * half, y, z0 - s0 * half, x1 - c1 * half, y, z1 - s1 * half, x1 + c1 * half, y, z1 + s1 * half, x0 + c0 * half, y, z0 + s0 * half, r, g, b, al);
    }

    private static void tick(VertexConsumer vc, Matrix4f m, float a, float r0, float r1, float half, float r, float g, float b, float al) {
        float c = Mth.cos(a), s = Mth.sin(a), px = -s * half, pz = c * half;
        quad(vc, m, CX + c * r0 + px, CY, CZ + s * r0 + pz, CX + c * r1 + px, CY, CZ + s * r1 + pz,
                CX + c * r1 - px, CY, CZ + s * r1 - pz, CX + c * r0 - px, CY, CZ + s * r0 - pz, r, g, b, al);
    }

    /** Small glowing diamond, three planes so it reads from any side. */
    private static void spark(VertexConsumer vc, Matrix4f m, float x, float y, float z, float h, float r, float g, float b, float al) {
        quad(vc, m, x - h, y, z, x, y + h, z, x + h, y, z, x, y - h, z, r, g, b, al);
        quad(vc, m, x, y, z - h, x, y + h, z, x, y, z + h, x, y - h, z, r, g, b, al);
        quad(vc, m, x - h, y, z, x, y, z + h, x + h, y, z, x, y, z - h, r, g, b, al);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, float r, float g, float b, float al) {
        if (al <= 0.004F) return;
        al = Mth.clamp(al, 0, 1);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, al); vc.addVertex(m, x1, y1, z1).setColor(r, g, b, al);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, al); vc.addVertex(m, x3, y3, z3).setColor(r, g, b, al);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, al); vc.addVertex(m, x2, y2, z2).setColor(r, g, b, al);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, al); vc.addVertex(m, x0, y0, z0).setColor(r, g, b, al);
    }

    private GauntletAura() {}
}
