package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Titan Forge: the Power Stone guardian's own temple (structure {@code infinity:titan_forge}), attached behind the
 * pedestal room of the original Morag temple. The stone's seat moves to the pillar in the middle of its arena, and
 * every block of the forge is untouchable (players, mobs, explosions, pistons, fluids) until the stone is released;
 * each rite also rebuilds it, undoing anything another mod changed directly. When the stone comes home the forge
 * "yields": the protection lifts with its own little scene.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class PowerForge {
    private PowerForge() {}

    private static final String STONE = "power";
    /** Template frame (see notes/1.2.0/arena-power/gen_forge.py): corridor centre x, the pillar's stand block. */
    private static final BlockPos STAND = new BlockPos(26, 4, 34);
    /** Where the forge's origin sits in the original temple's frame, and the doorway cut through its south wall. */
    private static final BlockPos ATTACH = new BlockPos(10, 1, 34);
    private static final int DOOR_X0 = 33, DOOR_X1 = 39, DOOR_Y0 = 3, DOOR_Y1 = 8, DOOR_Z0 = 32, DOOR_Z1 = 33;

    private static final Set<String> TRIED = new HashSet<>();

    // ------------------------------------------------------------------ attaching

    /** Seats of the Power Stone still in the old temple get their forge when someone comes near (once per seat). */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        tickScenes(l);
        if (l.getGameTime() % 40 != 0 || l.players().isEmpty()) return;
        StoneBossLedger led = StoneBossLedger.get(l.getServer());
        String dim = l.dimension().location().toString();
        for (StoneBossLedger.Seat s : List.copyOf(led.seats(STONE))) {
            if (!s.dim().equals(dim)) continue;
            BlockPos p = BlockPos.containing(s.pos());
            if (inAnyForge(led, dim, p) || !TRIED.add(s.holder().toString())) continue;
            if (l.getNearestPlayer(s.pos().x, s.pos().y, s.pos().z, 64, false) == null) { TRIED.remove(s.holder().toString()); continue; }
            try { attach(l, led, s); } catch (Exception ex) { InfinityStones.LOGGER.warn("titan forge: attach failed at {}: {}", p, ex.toString()); }
        }
    }

    private static boolean inAnyForge(StoneBossLedger led, String dim, BlockPos p) {
        for (StoneBossLedger.Forge f : led.forges()) if (f.contains(dim, p)) return true;
        return false;
    }

    private static void attach(ServerLevel l, StoneBossLedger led, StoneBossLedger.Seat seat) {
        BlockPos at = BlockPos.containing(seat.pos());
        Structure temple = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, StoneSeats.POWER.structure()));
        if (temple == null) return;
        StructureStart start = l.structureManager().getStructureWithPieceAt(at, temple);
        if (!start.isValid()) return;
        PoolElementStructurePiece piece = null;
        for (StructurePiece sp : start.getPieces())
            if (sp instanceof PoolElementStructurePiece pe && pe.getBoundingBox().isInside(at)) { piece = pe; break; }
        if (piece == null) return;
        Rotation rot = piece.getRotation();
        BlockPos base = piece.getPosition();
        BlockPos origin = base.offset(StructureTemplate.transform(ATTACH, Mirror.NONE, rot, BlockPos.ZERO));
        StructureTemplate tpl = l.getStructureManager().get(InfinityStones.id("titan_forge")).orElse(null);
        if (tpl == null) return;
        StructurePlaceSettings set = new StructurePlaceSettings().setRotation(rot).setIgnoreEntities(true);
        BoundingBox box = tpl.getBoundingBox(set, origin);
        tpl.placeInWorld(l, origin, origin, set, l.random, Block.UPDATE_CLIENTS);
        foundation(l, box);
        // the doorway from the old pedestal room into the Hall of Chains
        for (int x = DOOR_X0; x <= DOOR_X1; x++) for (int y = DOOR_Y0; y <= DOOR_Y1; y++) for (int z = DOOR_Z0; z <= DOOR_Z1; z++)
            l.setBlock(base.offset(StructureTemplate.transform(new BlockPos(x, y, z), Mirror.NONE, rot, BlockPos.ZERO)), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        // the stone's new holder: an invisible stand inside the pillar's glass case
        BlockPos sb = origin.offset(StructureTemplate.transform(STAND, Mirror.NONE, rot, BlockPos.ZERO));
        ArmorStand stand = EntityType.ARMOR_STAND.create(l);
        if (stand == null) return;
        stand.moveTo(sb.getX() + 0.5, sb.getY(), sb.getZ() + 0.5, rot.rotate(net.minecraft.core.Direction.SOUTH).toYRot(), 0);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setInvulnerable(true);
        stand.addTag("infinity_seat");
        l.addFreshEntity(stand);
        for (var holo : l.getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class, new AABB(BlockPos.containing(seat.pos())).inflate(2),
                d -> d.getTags().contains("infinity_holo_" + STONE))) holo.discard();
        Vec3 holo = stand.position().add(0, 1.85, 0);
        StoneSeats.spawnHologram(l, StoneSeats.POWER, holo);
        led.moveSeat(seat, stand.getUUID(), "head", holo);
        led.addForge(new StoneBossLedger.Forge(STONE, l.dimension().location().toString(),
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(), origin.getX(), origin.getY(), origin.getZ(), rot.ordinal()));
        InfinityStones.LOGGER.info("titan forge attached at {} (rotation {})", origin, rot);
    }

    /** Pillars of blackstone under the floor down to the ground, so the forge never floats over a slope. */
    private static void foundation(ServerLevel l, BoundingBox box) {
        BlockState fill = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        for (int x = box.minX(); x <= box.maxX(); x++) for (int z = box.minZ(); z <= box.maxZ(); z++) {
            if (l.getBlockState(new BlockPos(x, box.minY() + 1, z)).isAir()) continue;   // not under the floor
            for (int y = box.minY(); y > box.minY() - 40; y--) {
                BlockPos p = new BlockPos(x, y, z);
                BlockState s = l.getBlockState(p);
                if (!s.isAir() && !s.canBeReplaced() && s.getFluidState().isEmpty()) break;
                l.setBlock(p, fill, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Rebuilds the forge as it was (called by the rite while the stone is still unclaimed). */
    public static void restore(ServerLevel l, Vec3 near) {
        StoneBossLedger led = StoneBossLedger.get(l.getServer());
        if (led.isClaimed(STONE)) return;
        String dim = l.dimension().location().toString();
        for (StoneBossLedger.Forge f : led.forges()) {
            if (!f.stone().equals(STONE) || !f.contains(dim, BlockPos.containing(near))) continue;
            StructureTemplate tpl = l.getStructureManager().get(InfinityStones.id("titan_forge")).orElse(null);
            if (tpl == null) return;
            BlockPos origin = new BlockPos(f.ox(), f.oy(), f.oz());
            tpl.placeInWorld(l, origin, origin, new StructurePlaceSettings().setRotation(Rotation.values()[f.rot()]).setIgnoreEntities(true), l.random, Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------------ protection while the stone is unclaimed

    private static boolean locked(net.minecraft.world.level.LevelAccessor la, BlockPos p) {
        if (!(la instanceof ServerLevel l)) return false;
        return StoneBossLedger.get(l.getServer()).locked(l.dimension().location().toString(), p);
    }

    private static boolean admin(Player p) { return p != null && p.isCreative() && p.hasPermissions(2); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (admin(e.getPlayer()) || !locked(e.getLevel(), e.getPos())) return;
        e.setCanceled(true);
        if (e.getPlayer() instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.translatable("infinity.titan_forge.locked").withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof Player p && admin(p)) return;
        if (locked(e.getLevel(), e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFluid(BlockEvent.FluidPlaceBlockEvent e) {
        if (locked(e.getLevel(), e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onExplode(ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        StoneBossLedger led = StoneBossLedger.get(l.getServer());
        String dim = l.dimension().location().toString();
        e.getAffectedBlocks().removeIf(p -> led.locked(dim, p));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMobBreak(LivingDestroyBlockEvent e) {
        if (locked(e.getEntity().level(), e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPiston(PistonEvent.Pre e) {
        BlockPos p = e.getFaceOffsetPos();
        if (locked(e.getLevel(), e.getPos()) || locked(e.getLevel(), p) || locked(e.getLevel(), p.relative(e.getDirection()))) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ the forge yields (called when the stone comes home)

    private record Scene(ServerLevel level, Vec3 at, int[] t) {}
    private static final List<Scene> SCENES = new ArrayList<>();

    public static void unlock(ServerLevel l, Vec3 at) {
        SCENES.add(new Scene(l, at, new int[]{0}));
    }

    private static void tickScenes(ServerLevel l) {
        SCENES.removeIf(s -> {
            if (s.level != l) return false;
            int t = ++s.t[0];
            Vec3 at = s.at;
            if (t == 20) {
                // the four chains above the pillar snap one by one
                for (int k = 0; k < 4; k++) {
                    double a = Math.PI / 2 * k;
                    FxNet.beam(l, at.add(Math.cos(a) * 2, 1, Math.sin(a) * 2), at.add(Math.cos(a) * 2, 16, Math.sin(a) * 2), 0xC890FF, 0.18F, 30);
                }
                l.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 3F, 0.5F);
            }
            if (t == 30 || t == 38 || t == 46 || t == 54) l.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2.5F, 0.6F + t / 100F);
            if (t == 60) {
                // the veins of the dome flare and go dark: the forge is just stone now
                FxNet.shockwave(l, at.add(0, -2.5, 0), 22, 0xA040FF, 40);
                FxNet.shockwave(l, at.add(0, 6, 0), 18, 0xF0D8FF, 30);
                FxNet.shake(l, at, 40, 0.8F, 24);
                l.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 3F, 0.6F);
                l.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3F, 0.5F);
            }
            if (t == 70) {
                Component msg = Component.translatable("infinity.titan_forge.yields").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC);
                for (ServerPlayer p : l.players()) if (p.position().distanceTo(at) < 64) p.displayClientMessage(msg, false);
            }
            return t >= 80;
        });
    }
}
