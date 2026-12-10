package com.infinitystones.tensura.wheel;

import com.google.gson.JsonObject;
import com.infinitystones.tensura.skill.StoneTree;

import java.util.Locale;

/**
 * What the caster's body does while a power runs, so arms follow the effect (a beam leaves a raised arm, a sky strike
 * raises both hands, a quake slams down...). A node may set "pose" (aim, sky, slam, self, push, conjure) and
 * "pose_ticks" in its tree JSON; otherwise the pose is guessed from the node (aim flag, channel, words in its id).
 */
public final class BodyPoses {
    public static final int NONE = 0, AIM = 1, SKY = 2, SLAM = 3, SELF = 4, PUSH = 5, CONJURE = 6;
    /** ticks = -1: held until the channel stops. */
    public record Pose(int kind, int ticks) {}

    private static final String[] SKY_W = {"nuke", "annihilation", "meteor", "orbital", "storm", "sky", "judgement", "judgment", "rain",
            "heaven", "celestial", "eclipse", "star", "comet", "thunder", "lightning", "zeus", "army", "legion", "summon", "gate", "portal"};
    private static final String[] SLAM_W = {"slam", "quake", "tectonic", "seismic", "crater", "fist", "ground", "rend", "stomp", "smash",
            "earth", "fissure", "titanic", "impact", "crush"};
    private static final String[] PUSH_W = {"push", "wave", "repulse", "shock", "nova", "burst", "gust", "repel", "kinetic", "reflection"};
    private static final String[] CONJURE_W = {"create", "craft", "transmut", "forge", "sculpt", "genesis", "arsenal", "aether", "conjure",
            "construct", "shape", "mold", "build", "lattice", "matter"};

    public static Pose of(StoneTree.Node n) {
        JsonObject o = StoneTree.of(n.stone()).json(n.id());
        int ticks = o.has("pose_ticks") ? o.get("pose_ticks").getAsInt() : 0;
        int kind = o.has("pose") ? parse(o.get("pose").getAsString()) : guess(n);
        boolean channel = AbilityMeta.isChannel(n);
        if (ticks == 0) ticks = channel ? -1 : switch (kind) {
            case SKY -> 50;
            case SLAM -> 22;
            case SELF -> 24;
            case CONJURE -> 36;
            default -> 18;
        };
        return new Pose(kind, ticks);
    }

    private static int parse(String s) {
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "aim" -> AIM; case "sky" -> SKY; case "slam" -> SLAM; case "self" -> SELF; case "push" -> PUSH; case "conjure" -> CONJURE;
            default -> NONE;
        };
    }

    /** Hand-picked where the words in the id mislead (the Snap has its own pose, see the client SnapCharge). */
    private static final java.util.Map<String, Integer> BY_ID = java.util.Map.of(
            "gauntlet_snap", NONE, "portal_gun", AIM, "prism_barrage", AIM, "power_blast", AIM, "gravity_hammer", SLAM,
            "reality_shatter", PUSH, "projectile_stop", PUSH, "creator_hand", SKY);

    private static int guess(StoneTree.Node n) {
        Integer fixed = BY_ID.get(n.id());
        if (fixed != null) return fixed;
        String id = (n.id() + " " + n.originalType()).toLowerCase(Locale.ROOT);
        if (has(id, SKY_W)) return SKY;
        if (has(id, SLAM_W)) return SLAM;
        if (has(id, CONJURE_W)) return CONJURE;
        if (has(id, PUSH_W)) return PUSH;
        if (AbilityMeta.needsAim(n) || AbilityMeta.isChannel(n)) return AIM;
        return SELF;
    }

    private static boolean has(String s, String[] words) {
        for (String w : words) if (s.contains(w)) return true;
        return false;
    }

    private BodyPoses() {}
}
