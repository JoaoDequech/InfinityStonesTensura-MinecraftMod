package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.skill.Stone;
import com.infinitystones.tensura.skill.StoneProgress;
import com.infinitystones.tensura.skill.StoneTier;
import com.infinitystones.tensura.skill.StoneTree;
import com.infinitystones.tensura.skill.DualModes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
    private static final int MAX_DISTANCE_BLOCKS = 10000;
    private static final int CHUNK_LOAD_RADIUS = 3;
    private static final int GATE_WIDTH = 3;
    private static final int GATE_HEIGHT = 4;
    private static final long TRAVERSAL_COOLDOWN_TICKS = 40L;
    private static final int PORTAL_OFFSET_BLOCKS = 2;

    public record OpenGate(UUID id, UUID owner, ServerLevel fromLevel, BlockPos fromPos,
                           ServerLevel toLevel, BlockPos toPos, long openedAt,
                           Vec3 fromNormal, Vec3 toNormal) {}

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

        // Etapa 1: same dimension only
        if (!p.level().dimension().equals(toLevel.dimension())) {
            deny(p, "infinity.gate.cross_dim_not_yet"); return;
        }

        BlockPos toPos = findSafeLanding(toLevel, req.x(), req.y(), req.z());
        if (toPos == null) { deny(p, "infinity.dest.no_safe_spot"); return; }

        // Fix #3: claims/protection check on BOTH ends (from and to)
        if (!p.serverLevel().mayInteract(p, toPos) || !toLevel.mayInteract(p, toPos)) {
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
        ).above();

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

        double dist = Math.sqrt(fromPos.distSqr(toPos));
        if (dist > MAX_DISTANCE_BLOCKS) {
            deny(p, "infinity.gate.too_far"); return;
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
                toLevel, toPos, p.serverLevel().getGameTime(), fromNormal, toNormal);
        OPEN_GATES.put(gateId, gate);
        playerGates.add(gateId);

        addChunkTickets(toLevel, toPos);
        addChunkTickets(p.serverLevel(), fromPos);

        PacketDistributor.sendToPlayer(p, new GatePayloads.GateList(listForPlayer(p)));
        broadcastSync(gate);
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

        for (OpenGate gate : OPEN_GATES.values()) {
            // Spawn visible portal particles at both ends
            spawnPortalParticles(gate.fromLevel(), gate.fromPos());
            spawnPortalParticles(gate.toLevel(), gate.toPos());

            // Directional traversal detection with cooldown
            checkTraversal(gate, gate.fromLevel(), gate.fromPos(), gate.toLevel(), gate.toPos(), gate.fromNormal(), gameTime);
            checkTraversal(gate, gate.toLevel(), gate.toPos(), gate.fromLevel(), gate.fromPos(), gate.toNormal(), gameTime);
        }
    }

    private static void checkTraversal(OpenGate gate, ServerLevel fromLevel, BlockPos fromPos,
                                        ServerLevel toLevel, BlockPos toPos, Vec3 normal, long currentTick) {
        AABB box = new AABB(fromPos).inflate(GATE_WIDTH / 2.0, GATE_HEIGHT / 2.0, GATE_WIDTH / 2.0);
        List<Entity> entities = fromLevel.getEntitiesOfClass(Entity.class, box, e -> !e.isPassenger() && !e.isVehicle());

        for (Entity e : entities) {
            // Cooldown check per entity
            Long lastTraverse = TRAVERSAL_COOLDOWNS.get(e.getUUID());
            if (lastTraverse != null && currentTick - lastTraverse < TRAVERSAL_COOLDOWN_TICKS) continue;

            // Fix #2: use previous position to detect plane crossing instead of getDeltaMovement()
            Vec3 prev = PREV_POSITIONS.get(e.getUUID());
            Vec3 curr = e.position();
            if (prev == null) {
                PREV_POSITIONS.put(e.getUUID(), curr);
                continue;
            }

            // Check if entity crossed the portal plane between ticks
            // Portal plane is at fromPos center, perpendicular to normal
            double planeX = fromPos.getX() + 0.5;
            double planeZ = fromPos.getZ() + 0.5;
            double prevDot = (prev.x - planeX) * normal.x + (prev.z - planeZ) * normal.z;
            double currDot = (curr.x - planeX) * normal.x + (curr.z - planeZ) * normal.z;

            // Entity must cross from behind the plane to in front (or through it)
            boolean crossed = prevDot <= 0 && currDot > 0;
            if (!crossed) {
                PREV_POSITIONS.put(e.getUUID(), curr);
                continue;
            }

            // Fix #1: land 2 blocks past the exit, in the direction of the EXIT normal (toNormal)
            // The toNormal here is the normal passed to this call, which is the exit direction
            Vec3 dest = new Vec3(
                    toPos.getX() + 0.5 + normal.x * PORTAL_OFFSET_BLOCKS,
                    toPos.getY(),
                    toPos.getZ() + 0.5 + normal.z * PORTAL_OFFSET_BLOCKS
            );

            if (fromLevel.dimension().equals(toLevel.dimension())) {
                e.teleportTo(dest.x, dest.y, dest.z);
                TRAVERSAL_COOLDOWNS.put(e.getUUID(), currentTick);
                // Update prev position to destination to prevent immediate re-trigger
                PREV_POSITIONS.put(e.getUUID(), dest);
            }
            // Etapa 2: cross-dimension teleport via ServerPlayer.changeDimension
        }
    }

    private static void spawnPortalParticles(ServerLevel level, BlockPos pos) {
        if (level.getGameTime() % 3 != 0) return; // every 3 ticks
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;

        // Swirling portal effect
        for (int i = 0; i < 4; i++) {
            double angle = level.getGameTime() * 0.1 + i * Math.PI / 2;
            double ox = Math.cos(angle) * 0.8;
            double oz = Math.sin(angle) * 0.8;
            level.sendParticles(ParticleTypes.PORTAL, cx + ox, cy + 0.5, cz + oz,
                    1, 0, 0.3, 0, 0.02);
        }
        // Emissive end rod particles for visibility
        level.sendParticles(ParticleTypes.END_ROD, cx, cy + 1.5, cz,
                1, 0.3, 0.1, 0.3, 0.01);
    }

    private static BlockPos findSafeLanding(ServerLevel level, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(y)) return null;
        int bx = (int) Math.round(x);
        int by = (int) Math.round(y);
        int bz = (int) Math.round(z);
        BlockPos pos = new BlockPos(bx, by, bz);
        if (!level.isLoaded(pos)) return null;

        // Search up then down for 2 air blocks with solid ground below
        for (int dy = 0; dy < 8; dy++) {
            BlockPos candidate = pos.above(dy);
            if (level.getBlockState(candidate).isAir()
                    && level.getBlockState(candidate.above()).isAir()
                    && !level.getBlockState(candidate.below()).isAir()) {
                return candidate;
            }
        }
        for (int dy = 1; dy < 8; dy++) {
            BlockPos candidate = pos.below(dy);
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
        Set<UUID> pg = PLAYER_GATES.get(gate.owner());
        if (pg != null) pg.remove(gateId);
        removeChunkTickets(gate.fromLevel(), gate.fromPos());
        removeChunkTickets(gate.toLevel(), gate.toPos());
        broadcastRemove(gateId);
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
                gate.owner());
        PacketDistributor.sendToPlayersTrackingChunk(gate.fromLevel(), new ChunkPos(gate.fromPos()), sync);
        PacketDistributor.sendToPlayersTrackingChunk(gate.toLevel(), new ChunkPos(gate.toPos()), sync);
    }

    private static void broadcastRemove(UUID gateId) {
        PacketDistributor.sendToAllPlayers(new GatePayloads.GateRemove(gateId));
    }

    private static void deny(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }

    private GateService() {}
}