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

        // same rules as the normal destination teleport: default point, automatic floor or exact Y
        if (!req.useDefault() && (!Double.isFinite(req.x()) || !Double.isFinite(req.z()) || (!req.autoY() && !Double.isFinite(req.y())))) return;
        Vec3 landing = req.useDefault() ? Relocation.defaultPoint(toLevel, p)
                : Relocation.at(toLevel, p, req.x(), req.autoY() ? Double.NaN : req.y(), req.z());
        if (landing == null) { deny(p, "infinity.dest.no_safe_spot"); return; }
        BlockPos toPos = BlockPos.containing(landing);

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

        SEEN.clear();
        for (OpenGate gate : OPEN_GATES.values()) {
            // the look is drawn client-side (rift renderer); re-sync now and then for players who arrive later
            if ((gameTime - gate.openedAt()) % 100 == 0) broadcastSync(gate);

            // Directional traversal detection with cooldown
            checkTraversal(gate, gate.fromLevel(), gate.fromPos(), gate.toLevel(), gate.toPos(), gate.fromNormal(), gameTime);
            checkTraversal(gate, gate.toLevel(), gate.toPos(), gate.fromLevel(), gate.fromPos(), gate.toNormal(), gameTime);
        }
        // forget the previous position of anything no longer inside a portal box (a stale one fakes a crossing)
        PREV_POSITIONS.keySet().retainAll(SEEN);
    }

    private static final Set<UUID> SEEN = new java.util.HashSet<>();

    private static void checkTraversal(OpenGate gate, ServerLevel fromLevel, BlockPos fromPos,
                                        ServerLevel toLevel, BlockPos toPos, Vec3 normal, long currentTick) {
        AABB box = new AABB(fromPos).inflate(GATE_WIDTH / 2.0, GATE_HEIGHT / 2.0, GATE_WIDTH / 2.0);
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

            if (fromLevel.dimension().equals(toLevel.dimension())) {
                e.teleportTo(dest.x, dest.y, dest.z);
                TRAVERSAL_COOLDOWNS.put(e.getUUID(), currentTick);
                PREV_POSITIONS.put(e.getUUID(), dest);
            }
        }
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
                gate.owner(),
                (float) gate.fromNormal().x, (float) gate.fromNormal().z, (float) gate.toNormal().x, (float) gate.toNormal().z,
                gate.openedAt());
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