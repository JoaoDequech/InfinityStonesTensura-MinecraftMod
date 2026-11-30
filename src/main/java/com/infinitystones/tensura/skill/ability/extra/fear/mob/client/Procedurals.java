package com.infinitystones.tensura.skill.ability.extra.fear.mob.client;

import com.infinitystones.tensura.skill.ability.extra.fear.mob.FearEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Hand-written touches layered over the generated clips: breathing, tremors, erratic head, stagger. */
final class Procedurals {

    /** Servo-like creatures update their pose in steps of this many ticks. */
    static float quantum(String id) {
        return switch (id) {
            case "mascot" -> 3F;
            default -> 0F;
        };
    }

    static void apply(Spec spec, FearModel model, FearEntity e, float age, float[] pose) {
        switch (spec.id) {
            case "ap_hanging" -> {
                ModelPart rope = model.part("rope");
                if (rope != null) rope.yScale = Math.max(1, e.variant()) / 16F;
            }
        }

        int act = e.action();
        boolean idle = act == FearEntity.A_IDLE || act == FearEntity.A_STARE || act == FearEntity.A_FROZEN || act == FearEntity.A_TOY;
        boolean attacking = act == FearEntity.A_ATTACK || act == FearEntity.A_KILL || act == FearEntity.A_SCREAM;
        boolean moving = e.fast() || (act == FearEntity.A_IDLE && !idle);

        // --- Breathing: subtle chest/torso expansion on idle ---
        if (idle) {
            float breath = Mth.sin(age * 0.08F) * 0.6F + Mth.sin(age * 0.13F) * 0.3F;
            int bi = boneIndex(spec, "body");
            if (bi >= 0) {
                pose[bi * 6 + 4] += breath;       // y position (chest rise)
                pose[bi * 6]     += breath * 0.15F; // slight xRot tilt
            }
            for (String side : new String[]{"arm_R", "arm_L"}) {
                int ai = boneIndex(spec, side);
                if (ai >= 0) pose[ai * 6 + 2] += breath * 0.2F; // zRot sway
            }
        }

        // --- Tremors: high-frequency jitter on idle/stare, stronger when frozen ---
        if (idle || act == FearEntity.A_FROZEN) {
            float intensity = act == FearEntity.A_FROZEN ? 1.8F : 0.5F;
            float tremor  = (Mth.sin(age * 1.7F) * Mth.cos(age * 2.3F)) * intensity;
            float tremor2 = (Mth.cos(age * 1.9F) * Mth.sin(age * 2.7F)) * intensity * 0.7F;
            if (spec.head >= 0) {
                pose[spec.head * 6]     += tremor * 0.4F;  // xRot nod
                pose[spec.head * 6 + 1] += tremor2 * 0.3F; // yRot shake
            }
            for (String name : new String[]{"fore_R", "fore_L", "shin_R", "shin_L"}) {
                int fi = boneIndex(spec, name);
                if (fi >= 0) pose[fi * 6] += tremor * 0.25F;
            }
        }

        // --- Erratic head: sudden twitches during stalk/idle, not during scream/attack ---
        if (!attacking && spec.head >= 0) {
            float tickMod = age % 80F;
            if (tickMod < 3F) {
                float twitch = Mth.sin(tickMod * 4F) * 8F;
                pose[spec.head * 6 + 1] += twitch;        // sharp yRot snap
                pose[spec.head * 6 + 2] += twitch * 0.3F; // slight zRot tilt
            }
            float drift = Mth.sin(age * 0.03F) * 3F + Mth.cos(age * 0.017F) * 2F;
            pose[spec.head * 6 + 1] += drift;
        }

        // --- Attack weight: wind-up anticipation and impact follow-through ---
        if (attacking) {
            float atkPhase = (age % 20F) / 20F;
            float windup = atkPhase < 0.4F ? Mth.sin(atkPhase * Mth.PI * 2.5F) * 2F : 0F;
            float impact = (atkPhase > 0.4F && atkPhase < 0.7F)
                    ? Mth.sin((atkPhase - 0.4F) * Mth.PI * 3.3F) * 3F : 0F;
            int bi = boneIndex(spec, "body");
            if (bi >= 0) {
                pose[bi * 6]     -= windup * 0.5F;
                pose[bi * 6]     += impact * 0.8F;
                pose[bi * 6 + 5] += impact * 1.5F;
            }
            for (String arm : new String[]{"arm_R", "arm_L"}) {
                int ai = boneIndex(spec, arm);
                if (ai >= 0) {
                    pose[ai * 6] -= windup;
                    pose[ai * 6] += impact * 1.2F;
                }
            }
        }

        // --- Walk stumble: irregular gait for horror feel ---
        if (moving && !attacking) {
            float stumble = Mth.sin(age * 0.25F) * Mth.cos(age * 0.11F);
            int bi = boneIndex(spec, "body");
            if (bi >= 0) {
                pose[bi * 6 + 2] += stumble * 1.5F; // zRot body sway
                pose[bi * 6 + 3] += stumble * 0.5F; // x offset wobble
            }
            int sr = boneIndex(spec, "shin_R");
            int sl = boneIndex(spec, "shin_L");
            if (sr >= 0) pose[sr * 6] += stumble * 0.8F;
            if (sl >= 0) pose[sl * 6] -= stumble * 0.6F;
        }
    }

    private static int boneIndex(Spec spec, String name) {
        for (int i = 0; i < spec.bones.length; i++) {
            if (spec.bones[i].equals(name) || spec.bones[i].endsWith("/" + name)) return i;
        }
        return -1;
    }

    private Procedurals() {}
}