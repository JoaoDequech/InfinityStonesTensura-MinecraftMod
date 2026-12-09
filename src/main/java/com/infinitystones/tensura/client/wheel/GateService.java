package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.skill.Stone;
import com.infinitystones.tensura.skill.StoneProgress;
import com.infinitystones.tensura.skill.StoneTier;
import com.infinitystones.tensura.skill.StoneTree;
import com.infinitystones.tensura.skill.DualModes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import com.infinitystones.tensura.skill.ability.Relocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side logic for destination gates. Validates ownership, distance and limits,
 * creates paired portals with chunk loading tickets, and handles seamless traversal
 * within the same dimension. Cross-dimension traversal is deferred to Etapa 2.
 */
public final class GateService {

    private static final int MAX_GATES_PER_PLAYER = 3;
    private static final int CHUNK_LOAD_RADIUS = 3;
    private static final int GATE_WIDTH = 3;
    private static final int GATE_HEIGHT = 4;
    private static final long TRAVERSAL_COOLDOWN_TICKS = 40L;
    private static final int PORTAL_OFFSET_BLOCKS = 2;

    public record OpenGate(UUID id, UUID owner, ServerLevel fromLevel, BlockPos fromPos,
                           ServerLevel toLevel, BlockPos toPos, long openedAt,
                           Vec3 fromNormal, Vec3 toNormal, @org.jetbrains.annotations.Nullable Toll toll, float size) {}

    /** Portal sizes the player can pick in the destination panel: normal, large, huge (scale of the 3x4 opening). */
    public static final float[] SIZES = {1F, 1.75F, 2.5F};

    /** What a crossing costs (machine gates): false = can't pay, the entity is not sent. enteredAtFrom = came in through the from end. */
    @FunctionalInterface
    public interface Toll { boolean pay(Entity e, boolean enteredAtFrom); }

    /**
     * A gate kept open by a machine (Create Fold Ring) instead of a player power: no owner limit, not in anyone's gate
     * list, closed by the machine with {@link #removeGate}. Same look, live window and crossing rules as a player gate.
     */
    public static UUID openMachine(ServerLevel fromLevel, BlockPos fromPos, Vec3 fromNormal,
                                   ServerLevel toLevel, BlockPos toPos, Vec3 toNormal, UUID owner, Toll toll) {
        UUID id = UUID.randomUUID();
        OpenGate gate = new OpenGate(id, owner, fromLevel, fromPos, toLevel, toPos, fromLevel.getGameTime(), fromNormal, toNormal, toll, 1F);
        OPEN_GATES.put(id, gate);
        addChunkTickets(toLevel, toPos);
        addChunkTickets(fromLevel, fromPos);
        broadcastSync(gate);
        openFx(fromLevel, fromPos);
        openFx(toLevel, toPos);
        return id;
    }

    public static boolean isOpen(UUID id) { return id != null && OPEN_GATES.containsKey(id); }

    private static final Map<UUID, OpenGate> OPEN_GATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Set<UUID>> PLAYER_GATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> TRAVERSAL_COOLDOWNS = new ConcurrentHashMap<>();
    // Previous-tick positions for plane-crossing detection (fix #2)
    private static final Map<UUID, Vec3> PREV_POSITIONS = new ConcurrentHashMap<>();

    // Ticket with lifespan 0 = infinite; removed explicitly in removeGate()
    public static final TicketType<ChunkPos> GATE_TICKET = TicketType.create("gate_portal",
            Comparator.comparingLong(ChunkPos::toLong));

    public static void handleOpen(ServerPlayer p, GatePayloads.OpenRequest req) {
        if (req.stone() < 0 || req.stone() >= Stone.values().length) return;
        Stone stone = Stone.values()[req.stone()];
        StoneTree.Node node = StoneTree.of(stone).nodes.get(req.node());
        if (node == null || !DualModes.hasDestination(node.modeId())) {
            deny(p, "infinity.gate.invalid_node"); return;
        }
        if (!stone.isHeldBy(p) || !StoneProgress.isUnlocked(p, stone, node.id())) {
            deny(p, "infinity.wheel.locked"); return;
        }
        // Fix #4: server-side tier check prevents modified clients from bypassing
        if (!StoneTier.has(p, Stone.SPACE)) {
            deny(p, "infinity.wheel.locked"); return;
        }

        ResourceLocation dimId = ResourceLocation.tryParse(req.dimension());
        ServerLevel toLevel = dimId == null ? null :
                p.server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimId));
        if (toLevel == null) { deny(p, "infinity.dest.unknown_dimension"); return; }

        // same rules as the normal destination teleport: default point, automatic floor or exact Y
        if (!req.useDefault() && (!Double.isFinite(req.x()) || !Double.isFinite(req.z()) || (!req.autoY() && !Double.isFinite(req.y())))) return;
        Vec3 landing = req.useDefault() ? Relocation.defaultPoint(toLevel, p)
                : Relocation.at(toLevel, p, req.x(), req.autoY() ? Double.NaN : req.y(), req.z());
        if (landing == null) { deny(p, "infinity.dest.no_safe_spot"); return; }
        BlockPos toPos = BlockPos.containing(landing);

        // Fix #3: claims/protection check on BOTH ends (from and to)
        if (!toLevel.mayInteract(p, toPos)) {
            deny(p, "infinity.gate.protected_area"); return;
        }
        if (p.serverLevel().getServer().isUnderSpawnProtection(p.serverLevel(), toPos, p)
                || toLevel.getServer().isUnderSpawnProtection(toLevel, toPos, p)) {
            deny(p, "infinity.gate.spawn_protected"); return;
        }

        // Open portal 2 blocks in front of player, facing look direction
        Vec3 look = p.getLookAngle().normalize();
        BlockPos rawFromPos = p.blockPosition().offset(
                (int) Math.round(look.x * PORTAL_OFFSET_BLOCKS),
                0,
                (int) Math.round(look.z * PORTAL_OFFSET_BLOCKS)
        );

        // Fix #7: validate fromPos has 2 air blocks with ground, like findSafeLanding
        BlockPos fromPos = findSafeLanding(p.serverLevel(), rawFromPos.getX(), rawFromPos.getY(), rawFromPos.getZ());
        if (fromPos == null) {
            deny(p, "infinity.gate.no_safe_spot"); return;
        }

        // Fix #3: also check claims/protection at fromPos
        if (!p.serverLevel().mayInteract(p, fromPos)) {
            deny(p, "infinity.gate.protected_area"); return;
        }
        if (p.serverLevel().getServer().isUnderSpawnProtection(p.serverLevel(), fromPos, p)) {
            deny(p, "infinity.gate.spawn_protected"); return;
        }

        if (!p.serverLevel().isLoaded(fromPos)) {
            deny(p, "infinity.gate.no_safe_spot"); return;
        }

        // an exit on top of its own entrance would loop whoever steps in
        if (toLevel == p.serverLevel() && fromPos.distSqr(toPos) < 6 * 6) {
            deny(p, "infinity.gate.too_close"); return;
        }

        Set<UUID> playerGates = PLAYER_GATES.computeIfAbsent(p.getUUID(), k -> ConcurrentHashMap.newKeySet());
        if (playerGates.size() >= MAX_GATES_PER_PLAYER) {
            deny(p, "infinity.gate.limit_reached"); return;
        }

        // Fix #1: fromNormal = +look (direction player walks INTO the portal)
        // toNormal = same direction (player exits facing the same way)
        Vec3 fromNormal = new Vec3(look.x, 0, look.z).normalize();
        Vec3 toNormal = new Vec3(look.x, 0, look.z).normalize();

        UUID gateId = UUID.randomUUID();
        OpenGate gate = new OpenGate(gateId, p.getUUID(), p.serverLevel(), fromPos,
                toLevel, toPos, p.serverLevel().getGameTime(), fromNormal, toNormal, null, SIZES[Math.floorMod(req.size(), SIZES.length)]);
        OPEN_GATES.put(gateId, gate);
        playerGates.add(gateId);

        addChunkTickets(toLevel, toPos);
        addChunkTickets(p.serverLevel(), fromPos);

        PacketDistributor.sendToPlayer(p, new GatePayloads.GateList(listForPlayer(p)));
        broadcastSync(gate);
        openFx(p.serverLevel(), fromPos);
        openFx(toLevel, toPos);
        p.displayClientMessage(Component.translatable("infinity.gate.opened").withStyle(ChatFormatting.AQUA), true);
    }

    public static void handleClose(ServerPlayer p, UUID gateId) {
        OpenGate gate = OPEN_GATES.get(gateId);
        if (gate == null) return;
        if (!gate.owner().equals(p.getUUID())) { deny(p, "infinity.gate.not_owner"); return; }
        removeGate(gateId);
        PacketDistributor.sendToPlayer(p, new GatePayloads.GateList(listForPlayer(p)));
        p.displayClientMessage(Component.translatable("infinity.gate.closed").withStyle(ChatFormatting.GRAY), true);
    }

    /** Called every server tick to detect entities walking through open gates and spawn particles. */
    public static void tick(ServerLevel anyLevel) {
        // Fix #6: use game time instead of System.nanoTime()
        long gameTime = anyLevel.getGameTime();

        // Clean expired cooldowns periodically (every 100 ticks)
        if (gameTime % 100 == 0) {
            TRAVERSAL_COOLDOWNS.entrySet().removeIf(e -> gameTime - e.getValue() > TRAVERSAL_COOLDOWN_TICKS);
            PREV_POSITIONS.entrySet().removeIf(e -> !OPEN_GATES.values().stream()
                    .anyMatch(g -> g.fromLevel().getEntity(e.getKey()) != null || g.toLevel().getEntity(e.getKey()) != null));
        }

        SEEN.clear();
        for (OpenGate gate : OPEN_GATES.values()) {
            // the look is drawn client-side (rift renderer); re-sync now and then for players who arrive later
            long age = gameTime - gate.openedAt();
            if (age % 100 == 0) broadcastSync(gate);
            if (age % 80 == 40) { hum(gate.fromLevel(), gate.fromPos()); hum(gate.toLevel(), gate.toPos()); }
            // players around each end, for viewers at the other end who can't render that side live
            if (gate.fromLevel() != gate.toLevel() || !gate.fromPos().closerThan(gate.toPos(), 64)) {
                // the far side as a scene (blocks now and then, every entity often), for viewers who can't render it live
                if (age % 3 == 0) { GateScenes.entities(gate, true, age); GateScenes.entities(gate, false, age); }
                if (age % 40 == 5) { GateScenes.blocks(gate, true); GateScenes.blocks(gate, false); }
            }

            // Directional traversal detection with cooldown
            checkTraversal(gate, gate.fromLevel(), gate.fromPos(), gate.toLevel(), gate.toPos(), gate.fromNormal(), gameTime);
            checkTraversal(gate, gate.toLevel(), gate.toPos(), gate.fromLevel(), gate.fromPos(), gate.toNormal(), gameTime);
        }
        // forget the previous position of anything no longer inside a portal box (a stale one fakes a crossing)
        PREV_POSITIONS.keySet().retainAll(SEEN);
    }

    private static final Set<UUID> SEEN = new java.util.HashSet<>();
    private static final double PEER_RANGE = 24, VIEWER_RANGE = 64;

    /** Who stands near one end (aroundFrom), sent to the players near the other end. */
    private static void sendPeers(OpenGate gate, boolean aroundFrom) {
        ServerLevel src = aroundFrom ? gate.fromLevel() : gate.toLevel(), dst = aroundFrom ? gate.toLevel() : gate.fromLevel();
        BlockPos at = aroundFrom ? gate.fromPos() : gate.toPos(), far = aroundFrom ? gate.toPos() : gate.fromPos();
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer v : dst.players()) if (v.blockPosition().closerThan(far, VIEWER_RANGE)) viewers.add(v);
        if (viewers.isEmpty()) return;
        List<GatePayloads.Peer> peers = new ArrayList<>();
        for (ServerPlayer p : src.players()) {
            if (p.isSpectator() || p.isInvisible() || !p.blockPosition().closerThan(at, PEER_RANGE) || peers.size() >= 32) continue;
            peers.add(new GatePayloads.Peer(p.getUUID(), p.getGameProfile().getName(),
                    (float) (p.getX() - at.getX()), (float) (p.getY() - at.getY()), (float) (p.getZ() - at.getZ()),
                    p.yBodyRot, p.yHeadRot, p.getXRot(), p.walkAnimation.speed(), p.isCrouching()));
        }
        if (peers.isEmpty()) return; // the client drops ghosts it hasn't heard about for a second
        var msg = new GatePayloads.GatePeers(gate.id(), aroundFrom, peers);
        for (ServerPlayer v : viewers) PacketDistributor.sendToPlayer(v, msg);
    }

    private static void checkTraversal(OpenGate gate, ServerLevel fromLevel, BlockPos fromPos,
                                        ServerLevel toLevel, BlockPos toPos, Vec3 normal, long currentTick) {
        double hw = GATE_WIDTH * gate.size() / 2.0, cx = fromPos.getX() + 0.5, cz = fromPos.getZ() + 0.5;
        AABB box = new AABB(cx - hw, fromPos.getY() - 0.5, cz - hw, cx + hw, fromPos.getY() + GATE_HEIGHT * gate.size(), cz + hw);
        List<Entity> entities = fromLevel.getEntitiesOfClass(Entity.class, box, e -> !e.isPassenger() && !e.isVehicle());

        for (Entity e : entities) {
            SEEN.add(e.getUUID());
            Long lastTraverse = TRAVERSAL_COOLDOWNS.get(e.getUUID());
            if (lastTraverse != null && currentTick - lastTraverse < TRAVERSAL_COOLDOWN_TICKS) continue;

            Vec3 prev = PREV_POSITIONS.get(e.getUUID());
            Vec3 curr = e.position();
            if (prev == null) {
                PREV_POSITIONS.put(e.getUUID(), curr);
                continue;
            }

            double planeX = fromPos.getX() + 0.5;
            double planeZ = fromPos.getZ() + 0.5;
            double prevDot = (prev.x - planeX) * normal.x + (prev.z - planeZ) * normal.z;
            double currDot = (curr.x - planeX) * normal.x + (curr.z - planeZ) * normal.z;

            // v6: accept crossing in BOTH directions (sign change), not just one way
            boolean crossed = (prevDot <= 0 && currDot > 0) || (prevDot >= 0 && currDot < 0);
            if (!crossed) {
                PREV_POSITIONS.put(e.getUUID(), curr);
                continue;
            }

            // v6: determine which side of the destination portal to land on.
            // Compute the OTHER portal's normal so we land on the correct face.
            Vec3 otherNormal;
            if (fromPos.equals(gate.fromPos()) && toPos.equals(gate.toPos())) {
                otherNormal = gate.toNormal();
            } else {
                otherNormal = gate.fromNormal();
            }
            double sign = currDot > 0 ? 1.0 : -1.0;
            Vec3 dest = new Vec3(
                    toPos.getX() + 0.5 + otherNormal.x * sign * PORTAL_OFFSET_BLOCKS,
                    toPos.getY(),
                    toPos.getZ() + 0.5 + otherNormal.z * sign * PORTAL_OFFSET_BLOCKS
            );

            if (gate.toll() != null && !gate.toll().pay(e, fromPos.equals(gate.fromPos()) && fromLevel == gate.fromLevel())) {
                PREV_POSITIONS.put(e.getUUID(), curr);
                continue;
            }
            {
                // any distance, any dimension (the destination chunks are kept loaded by the gate tickets)
                crossFx(fromLevel, e.position());
                // ends facing different ways (machine rings): turn the traveller and its motion with the portal
                double turn = Math.atan2(otherNormal.z, otherNormal.x) - Math.atan2(normal.z, normal.x);
                float yaw = e.getYRot() + (float) Math.toDegrees(turn);
                Vec3 v = e.getDeltaMovement();
                double c = Math.cos(turn), sn = Math.sin(turn);
                // told first, so the client can skip the loading screen of the dimension change (seamless crossing)
                if (e instanceof ServerPlayer sp) PacketDistributor.sendToPlayer(sp, new GatePayloads.Traversed());
                if (!e.teleportTo(toLevel, dest.x, dest.y, dest.z, java.util.Set.of(), yaw, e.getXRot())) continue;
                if (Math.abs(turn) > 1e-3) { e.setYHeadRot(yaw); e.setDeltaMovement(v.x * c - v.z * sn, v.y, v.x * sn + v.z * c); e.hurtMarked = true; }
                crossFx(toLevel, dest);
                TRAVERSAL_COOLDOWNS.put(e.getUUID(), currentTick);
                PREV_POSITIONS.put(e.getUUID(), dest);
            }
        }
    }

    // ---- sound and burst effects (the look itself is the client rift renderer) ----

    private static void sound(ServerLevel l, double x, double y, double z, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        l.playSound(null, x, y, z, s, net.minecraft.sounds.SoundSource.PLAYERS, vol, pitch);
    }

    /** Tearing open: deep charge, crystalline ring, a burst of reversed-portal sparks along the rim. */
    private static void openFx(ServerLevel l, BlockPos at) {
        double x = at.getX() + 0.5, y = at.getY() + 1.7, z = at.getZ() + 0.5;
        sound(l, x, y, z, net.minecraft.sounds.SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 0.55F);
        sound(l, x, y, z, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, 1.0F, 1.5F);
        sound(l, x, y, z, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 0.6F);
        sound(l, x, y, z, net.minecraft.sounds.SoundEvents.ILLUSIONER_CAST_SPELL, 0.7F, 0.5F);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, x, y, z, 90, 0.35, 1.3, 0.35, 0.25);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH, x, y, z, 1, 0, 0, 0, 0);
    }

    /** Low hum while it stays open. */
    private static void hum(ServerLevel l, BlockPos at) {
        sound(l, at.getX() + 0.5, at.getY() + 1.7, at.getZ() + 0.5, net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, 0.6F, 0.7F);
    }

    /** Whoosh on both sides when something goes through. */
    private static void crossFx(ServerLevel l, Vec3 p) {
        sound(l, p.x, p.y + 1, p.z, net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, 0.9F, 0.7F);
        sound(l, p.x, p.y + 1, p.z, net.minecraft.sounds.SoundEvents.CHORUS_FRUIT_TELEPORT, 0.7F, 1.4F);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, p.x, p.y + 1, p.z, 40, 0.3, 0.8, 0.3, 0.15);
    }

    private static void closeFx(ServerLevel l, BlockPos at) {
        double x = at.getX() + 0.5, y = at.getY() + 1.7, z = at.getZ() + 0.5;
        sound(l, x, y, z, net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.3F);
        sound(l, x, y, z, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 0.6F);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL, x, y, z, 60, 0.3, 1.0, 0.3, 0.6);
    }

    private static BlockPos findSafeLanding(ServerLevel level, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(y)) return null;
        int bx = (int) Math.round(x);
        int by = (int) Math.round(y);
        int bz = (int) Math.round(z);
        BlockPos pos = new BlockPos(bx, by, bz);
        if (!level.isLoaded(pos)) return null;

        // Nearest floor first (0, -1, +1, -2, ...): searching upward first found air pockets above a room's ceiling
        for (int i = 0; i < 15; i++) {
            BlockPos candidate = pos.above((i & 1) == 0 ? i / 2 : -(i + 1) / 2);
            if (level.getBlockState(candidate).isAir()
                    && level.getBlockState(candidate.above()).isAir()
                    && !level.getBlockState(candidate.below()).isAir()) {
                return candidate;
            }
        }
        return null;
    }

    private static void addChunkTickets(ServerLevel level, BlockPos pos) {
        ChunkPos center = new ChunkPos(pos);
        for (int dx = -CHUNK_LOAD_RADIUS; dx <= CHUNK_LOAD_RADIUS; dx++) {
            for (int dz = -CHUNK_LOAD_RADIUS; dz <= CHUNK_LOAD_RADIUS; dz++) {
                ChunkPos cp = new ChunkPos(center.x + dx, center.z + dz);
                level.getChunkSource().addRegionTicket(GATE_TICKET, cp, CHUNK_LOAD_RADIUS + 1, cp);
            }
        }
    }

    private static void removeChunkTickets(ServerLevel level, BlockPos pos) {
        ChunkPos center = new ChunkPos(pos);
        for (int dx = -CHUNK_LOAD_RADIUS; dx <= CHUNK_LOAD_RADIUS; dx++) {
            for (int dz = -CHUNK_LOAD_RADIUS; dz <= CHUNK_LOAD_RADIUS; dz++) {
                ChunkPos cp = new ChunkPos(center.x + dx, center.z + dz);
                level.getChunkSource().removeRegionTicket(GATE_TICKET, cp, CHUNK_LOAD_RADIUS + 1, cp);
            }
        }
    }

    public static void removeGate(UUID gateId) {
        OpenGate gate = OPEN_GATES.remove(gateId);
        if (gate == null) return;
        closeFx(gate.fromLevel(), gate.fromPos());
        closeFx(gate.toLevel(), gate.toPos());
        Set<UUID> pg = PLAYER_GATES.get(gate.owner());
        if (pg != null) pg.remove(gateId);
        removeChunkTickets(gate.fromLevel(), gate.fromPos());
        removeChunkTickets(gate.toLevel(), gate.toPos());
        broadcastRemove(gateId);
        GateScenes.forget(gateId);
    }

    /** Clean up all gates owned by a player (called on logout/disconnect). */
    public static void cleanupPlayer(UUID playerId) {
        Set<UUID> gates = PLAYER_GATES.remove(playerId);
        if (gates != null) {
            for (UUID id : new ArrayList<>(gates)) removeGate(id);
        }
    }

    /** Fix #5: clean all static state on server stop to avoid leaking ServerLevel references. */
    public static void cleanupAll() {
        for (UUID id : new ArrayList<>(OPEN_GATES.keySet())) removeGate(id);
        OPEN_GATES.clear();
        PLAYER_GATES.clear();
        TRAVERSAL_COOLDOWNS.clear();
        PREV_POSITIONS.clear();
    }

    private static List<GatePayloads.GateEntry> listForPlayer(ServerPlayer p) {
        Set<UUID> ids = PLAYER_GATES.getOrDefault(p.getUUID(), Set.of());
        List<GatePayloads.GateEntry> list = new ArrayList<>();
        for (UUID id : ids) {
            OpenGate g = OPEN_GATES.get(id);
            if (g != null) {
                list.add(new GatePayloads.GateEntry(id, g.toLevel().dimension().location().toString(),
                        g.toPos().getX(), g.toPos().getY(), g.toPos().getZ(), g.openedAt()));
            }
        }
        return list;
    }

    private static void broadcastSync(OpenGate gate) {
        GatePayloads.GateSync sync = new GatePayloads.GateSync(
                gate.id(), gate.fromPos(), gate.toPos(),
                gate.fromLevel().dimension().location().toString(),
                gate.toLevel().dimension().location().toString(),
                gate.owner(),
                (float) gate.fromNormal().x, (float) gate.fromNormal().z, (float) gate.toNormal().x, (float) gate.toNormal().z,
                gate.openedAt(), gate.size());
        PacketDistributor.sendToPlayersInDimension(gate.fromLevel(), sync);
        if (gate.toLevel() != gate.fromLevel()) PacketDistributor.sendToPlayersInDimension(gate.toLevel(), sync);
    }

    private static void broadcastRemove(UUID gateId) {
        PacketDistributor.sendToAllPlayers(new GatePayloads.GateRemove(gateId));
    }

    private static void deny(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }

    private GateService() {}
}