package com.infinitystones.tensura.compat;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Optional Immersive Portals support (never required). When it is installed, every open gate (Space power or a Fold
 * Ring) also gets Immersive Portals portal entities on both ends, so the far side is rendered for real and walking
 * through is fully seamless, even into another dimension. Our rift is still drawn as the frame. Without the mod nothing
 * here runs and our own crossing / window is used.
 * <p>
 * No compile dependency: the portals are made through the entity registry and their saved data (keys from the
 * Immersive Portals source, Apache-2.0). Each Immersive Portals portal is one-way and one-faced, so one gate = 4.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class ImmersivePortalsCompat {
    private static final String TAG = "infinity_gate";
    private static Boolean loaded;
    private static final Map<UUID, List<Spawned>> PORTALS = new ConcurrentHashMap<>();
    private static Predicate<UUID> stillOpen = id -> false;

    private record Spawned(ServerLevel level, UUID id) {}

    public static boolean isLoaded() {
        if (loaded == null) {
            ModList m = ModList.get();
            loaded = m != null && (m.isLoaded("immersive_portals_core") || m.isLoaded("imm_ptl") || m.isLoaded("immersive_portals"));
        }
        return loaded;
    }

    /** Lets the cleanup below tell our live gates from leftovers saved in the world (gates don't survive a restart). */
    public static void setGateCheck(Predicate<UUID> open) { stillOpen = open; }

    private static EntityType<?> portalType() {
        for (String id : new String[]{"immersive_portals:portal", "imm_ptl:portal"}) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) return BuiltInRegistries.ENTITY_TYPE.get(rl);
        }
        return null;
    }

    /**
     * Opens the Immersive Portals side of a gate. fn/tn: the direction you walk INTO each end (our convention);
     * centre of each opening = block centre, halfH above the floor. teleport=false: only the view (a toll gate keeps
     * our own crossing so it can charge). Returns false if anything is missing, then our own system is used as usual.
     */
    public static boolean open(UUID gate, ServerLevel a, BlockPos aPos, Vec3 fn, ServerLevel b, BlockPos bPos, Vec3 tn,
                               double width, double height, boolean teleport) {
        if (!isLoaded()) return false;
        try {
            EntityType<?> type = portalType();
            if (type == null) return false;
            Vec3 ca = new Vec3(aPos.getX() + 0.5, aPos.getY() + height / 2 + 0.05, aPos.getZ() + 0.5);
            Vec3 cb = new Vec3(bPos.getX() + 0.5, bPos.getY() + height / 2 + 0.05, bPos.getZ() + 0.5);
            double turn = Math.atan2(tn.z, tn.x) - Math.atan2(fn.z, fn.x);
            List<Spawned> made = new ArrayList<>();
            // A -> B: front face (walking +fn) and back face (walking -fn); B -> A the same with the turn undone
            spawn(made, type, gate, a, ca, fn, false, b, cb, turn, width, height, teleport);
            spawn(made, type, gate, a, ca, fn, true, b, cb, turn, width, height, teleport);
            spawn(made, type, gate, b, cb, tn, false, a, ca, -turn, width, height, teleport);
            spawn(made, type, gate, b, cb, tn, true, a, ca, -turn, width, height, teleport);
            if (made.size() < 4) { for (Spawned s : made) discard(s); return false; }
            PORTALS.put(gate, made);
            return true;
        } catch (Throwable t) {
            InfinityStones.LOGGER.warn("[infinity] Immersive Portals gate failed, using our own portal", t);
            return false;
        }
    }

    private static void spawn(List<Spawned> out, EntityType<?> type, UUID gate, ServerLevel at, Vec3 origin, Vec3 walk, boolean back,
                              ServerLevel to, Vec3 dest, double turn, double width, double height, boolean teleport) {
        Entity e = type.create(at);
        if (e == null) return;
        // the face looks back at whoever walks in: normal = axisW x axisH = -walk (front) or +walk (back)
        double s = back ? -1 : 1;
        double wx = -walk.z * s, wz = walk.x * s;
        // built from scratch: a fresh portal can't be saved before it has its data
        CompoundTag tag = new CompoundTag();
        net.minecraft.nbt.ListTag pos = new net.minecraft.nbt.ListTag(), motion = new net.minecraft.nbt.ListTag(), rot = new net.minecraft.nbt.ListTag();
        for (double d : new double[]{origin.x, origin.y, origin.z}) pos.add(net.minecraft.nbt.DoubleTag.valueOf(d));
        for (int i = 0; i < 3; i++) motion.add(net.minecraft.nbt.DoubleTag.valueOf(0));
        for (int i = 0; i < 2; i++) rot.add(net.minecraft.nbt.FloatTag.valueOf(0));
        tag.put("Pos", pos); tag.put("Motion", motion); tag.put("Rotation", rot);
        tag.putDouble("thickness", 0);
        tag.putDouble("width", width);
        tag.putDouble("height", height);
        tag.putDouble("axisWX", wx); tag.putDouble("axisWY", 0); tag.putDouble("axisWZ", wz);
        tag.putDouble("axisHX", 0); tag.putDouble("axisHY", 1); tag.putDouble("axisHZ", 0);
        tag.putString("dimensionTo", to.dimension().location().toString());
        tag.putDouble("destinationX", dest.x); tag.putDouble("destinationY", dest.y); tag.putDouble("destinationZ", dest.z);
        // turn about +Y; our turn maps (x, z) -> (x c - z s, x s + z c), i.e. a rotation of -turn by the usual right hand rule
        double th = -turn / 2;
        tag.putFloat("rotationA", (float) Math.cos(th)); // w
        tag.putFloat("rotationB", 0F);                   // x
        tag.putFloat("rotationC", (float) Math.sin(th)); // y
        tag.putFloat("rotationD", 0F);                   // z
        // same lens shape as our rift (x = +-(1 - k^2)^0.55, k = -1..1), as a triangle fan in -1..1 coordinates
        tag.put("specialShape", lensShape());
        tag.putBoolean("shapeNormalized", true);
        tag.putBoolean("teleportable", teleport);
        tag.putBoolean("interactable", true);
        tag.putString("portalTag", TAG);
        e.load(tag);
        e.setPos(origin.x, origin.y, origin.z);
        e.getPersistentData().putUUID(TAG, gate);
        if (at.addFreshEntity(e)) out.add(new Spawned(at, e.getUUID()));
    }

    private static net.minecraft.nbt.ListTag lensShape() {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        int n = 24;
        double[] xs = new double[2 * n], ys = new double[2 * n];
        for (int i = 0; i < n; i++) { // right side bottom -> top, then left side top -> bottom
            double k = -1 + 2.0 * i / (n - 1), w = Math.pow(Math.max(0, 1 - k * k), 0.55);
            xs[i] = w; ys[i] = k;
            xs[2 * n - 1 - i] = -w; ys[2 * n - 1 - i] = k;
        }
        for (int i = 0; i < 2 * n; i++) {
            int j = (i + 1) % (2 * n);
            for (double v : new double[]{0, 0, xs[i], ys[i], xs[j], ys[j]}) l.add(net.minecraft.nbt.DoubleTag.valueOf(v));
        }
        return l;
    }

    /** Is there an Immersive Portals portal at this gate end (client or server)? Our own look/crossing step aside only then. */
    public static boolean portalAt(net.minecraft.world.level.Level level, BlockPos end) {
        if (!isLoaded() || level == null) return false;
        EntityType<?> type = portalType();
        if (type == null) return false;
        var box = new net.minecraft.world.phys.AABB(end).inflate(1.5, 4, 1.5);
        return !level.getEntities(type, box, e -> true).isEmpty();
    }

    public static boolean has(UUID gate) { return PORTALS.containsKey(gate); }

    public static void close(UUID gate) {
        List<Spawned> l = PORTALS.remove(gate);
        if (l != null) for (Spawned s : l) discard(s);
    }

    private static void discard(Spawned s) {
        Entity e = s.level().getEntity(s.id());
        if (e != null) e.discard();
    }

    /** Portals of ours left in the world by a restart or crash (the gate itself is gone): never let them back in. */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (!isLoaded() || e.getLevel().isClientSide()) return;
        CompoundTag d = e.getEntity().getPersistentData();
        if (d.hasUUID(TAG) && !stillOpen.test(d.getUUID(TAG))) e.setCanceled(true);
    }

    private ImmersivePortalsCompat() {}
}
