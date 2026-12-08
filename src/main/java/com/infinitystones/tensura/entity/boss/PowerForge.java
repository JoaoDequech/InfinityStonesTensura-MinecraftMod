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

    /**
     * One guardian temple attached to its stone's original structure: template, where its origin sits in the
     * original's frame, the stand block for the stone inside it, the doorway cut through the original (x0,x1,y0,y1,
     * z0,z1, original frame), the foundation block, and its lang keys (prefix: .locked / .yields).
     */
    record Temple(StoneSeats.Stone stone, String template, BlockPos attach, BlockPos stand, int[] door, BlockState foundation, String lang) {}

    /** Titan Forge (notes/1.2.0/arena-power/gen_forge.py) behind the Morag temple; Horologium (notes/1.2.0/arena-time/gen_tower.py) behind the Sanctum;
     *  Hall of the Far Shore (notes/1.2.0/arena-space/gen_shore.py) behind the northern village church; the Weaver's Loom
     *  (notes/1.2.0/arena-reality/gen_loom.py) dug behind the north wall of the buried Aether shrine. */
    static final Temple[] TEMPLES = {
            new Temple(StoneSeats.POWER, "titan_forge", new BlockPos(10, 1, 34), new BlockPos(26, 4, 34), new int[]{33, 39, 3, 8, 32, 33},
                    Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), "infinity.titan_forge"),
            new Temple(StoneSeats.TIME, "horologium", new BlockPos(-1, 0, 24), new BlockPos(19, 3, 28), new int[]{16, 19, 1, 4, 22, 23},
                    Blocks.STONE_BRICKS.defaultBlockState(), "infinity.horologium"),
            new Temple(StoneSeats.SPACE, "far_shore", new BlockPos(-15, 1, 22), new BlockPos(18, 3, 25), new int[]{2, 4, 2, 4, 20, 21},
                    Blocks.STONE_BRICKS.defaultBlockState(), "infinity.far_shore"),
            new Temple(StoneSeats.REALITY, "weavers_loom", new BlockPos(10, 84, -44), new BlockPos(18, 3, 18), new int[]{27, 29, 85, 87, 0, 1},
                    Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), "infinity.weavers_loom"),
            new Temple(StoneSeats.MIND, "whispering_gallery", new BlockPos(5, 8, -39), new BlockPos(18, 13, 18), new int[]{21, 21, 19, 20, 4, 4},
                    Blocks.AIR.defaultBlockState(), "infinity.whispering_gallery")
    };

    @javax.annotation.Nullable
    static Temple templeOf(String stone) {
        for (Temple t : TEMPLES) if (t.stone.key().equals(stone)) return t;
        return null;
    }

    private static final Set<String> TRIED = new HashSet<>();
    private static final java.util.Set<String> DRAINED = new java.util.HashSet<>();

    public static void devReset() { TRIED.clear(); DRAINED.clear(); }

    // ------------------------------------------------------------------ attaching

    /** Seats of the Power Stone still in the old temple get their forge when someone comes near (once per seat). */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        tickScenes(l);
        if (l.getGameTime() % 40 != 0 || l.players().isEmpty()) return;
        StoneBossLedger led = StoneBossLedger.get(l.getServer());
        String dim = l.dimension().location().toString();
        for (Temple t : TEMPLES) for (StoneBossLedger.Seat s : List.copyOf(led.seats(t.stone.key()))) {
            if (!s.dim().equals(dim)) continue;
            BlockPos p = BlockPos.containing(s.pos());
            if (inAnyForge(led, dim, p) || !TRIED.add(s.holder().toString())) continue;
            if (l.getNearestPlayer(s.pos().x, s.pos().y, s.pos().z, 64, false) == null) { TRIED.remove(s.holder().toString()); continue; }
            try { attach(l, led, s, t); } catch (Exception ex) { InfinityStones.LOGGER.warn("{}: attach failed at {}: {}", t.template, p, ex.toString()); }
        }
        // halls attached before the drain existed (or flooded since): dried once per session when a player comes near
        for (StoneBossLedger.Forge f : led.forges()) {
            if (!f.dim().equals(dim) || led.isClaimed(f.stone())) continue;
            String key = f.stone() + "@" + f.ox() + "," + f.oy() + "," + f.oz();
            if (DRAINED.contains(key) || l.getNearestPlayer(f.ox(), f.oy(), f.oz(), 64, false) == null) continue;
            DRAINED.add(key);
            drain(l, new BoundingBox(f.x0(), f.y0(), f.z0(), f.x1(), f.y1(), f.z1()));
        }
    }

    private static boolean inAnyForge(StoneBossLedger led, String dim, BlockPos p) {
        for (StoneBossLedger.Forge f : led.forges()) if (f.contains(dim, p)) return true;
        return false;
    }

    private static void attach(ServerLevel l, StoneBossLedger led, StoneBossLedger.Seat seat, Temple t) {
        BlockPos at = BlockPos.containing(seat.pos());
        Structure temple = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, t.stone.structure()));
        if (temple == null) { InfinityStones.LOGGER.warn("{}: structure {} missing", t.template, t.stone.structure()); return; }
        StructureStart start = l.structureManager().getStructureWithPieceAt(at, temple);
        if (!start.isValid()) { InfinityStones.LOGGER.warn("{}: no structure start at seat {}", t.template, at); return; }
        PoolElementStructurePiece piece = null;
        for (StructurePiece sp : start.getPieces())
            if (sp instanceof PoolElementStructurePiece pe && pe.getBoundingBox().isInside(at)) { piece = pe; break; }
        if (piece == null) { InfinityStones.LOGGER.warn("{}: no piece holds seat {}", t.template, at); return; }
        Rotation rot = piece.getRotation();
        BlockPos base = piece.getPosition();
        BlockPos origin = base.offset(StructureTemplate.transform(t.attach, Mirror.NONE, rot, BlockPos.ZERO));
        StructureTemplate tpl = l.getStructureManager().get(InfinityStones.id(t.template)).orElse(null);
        if (tpl == null) { InfinityStones.LOGGER.warn("{}: template missing", t.template); return; }
        StructurePlaceSettings set = new StructurePlaceSettings().setRotation(rot).setIgnoreEntities(true);
        BoundingBox box = tpl.getBoundingBox(set, origin);
        tpl.placeInWorld(l, origin, origin, set, l.random, Block.UPDATE_CLIENTS);
        foundation(l, box, t.foundation);
        drain(l, box);
        // the doorway from the original structure into the guardian's hall
        int[] d = t.door;
        for (int x = d[0]; x <= d[1]; x++) for (int y = d[2]; y <= d[3]; y++) for (int z = d[4]; z <= d[5]; z++)
            l.setBlock(base.offset(StructureTemplate.transform(new BlockPos(x, y, z), Mirror.NONE, rot, BlockPos.ZERO)), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        // the stone's new holder: an invisible stand inside the pillar's glass case
        BlockPos sb = origin.offset(StructureTemplate.transform(t.stand, Mirror.NONE, rot, BlockPos.ZERO));
        ArmorStand stand = EntityType.ARMOR_STAND.create(l);
        if (stand == null) return;
        stand.moveTo(sb.getX() + 0.5, sb.getY(), sb.getZ() + 0.5, rot.rotate(net.minecraft.core.Direction.SOUTH).toYRot(), 0);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setInvulnerable(true);
        stand.addTag("infinity_seat");
        l.addFreshEntity(stand);
        Vec3 holo = stand.position().add(0, 1.85, 0);
        led.moveSeat(seat, stand.getUUID(), "head", holo);   // first: a hologram only stays where the ledger has an open seat
        // the old pedestal's hologram, wherever it floats around the temple, has no open seat under it now
        for (var old : l.getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class, AABB.of(box).inflate(48),
                e -> e.getTags().contains("infinity_holo_" + t.stone.key()) && StoneSeats.staleHologram(l, e))) old.discard();
        StoneSeats.spawnHologram(l, t.stone, holo);
        led.addForge(new StoneBossLedger.Forge(t.stone.key(), l.dimension().location().toString(),
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(), origin.getX(), origin.getY(), origin.getZ(), rot.ordinal()));
        InfinityStones.LOGGER.info("{} attached at {} (rotation {})", t.template, origin, rot);
    }

    /** Pillars of blackstone under the floor down to the ground, so the forge never floats over a slope. */
    private static void foundation(ServerLevel l, BoundingBox box, BlockState fill) {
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

    /**
     * Takes the sea out of a guardian's hall (a temple that generated by the shore or under it). Only water goes:
     * water blocks and water plants become air, waterlogged blocks dry. While the stone is unclaimed the fluid guard
     * below keeps the water from flowing back in.
     */
    private static void drain(ServerLevel l, BoundingBox box) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState s = l.getBlockState(p);
            if (!s.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) continue;
            if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED))
                l.setBlock(p, s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, false), Block.UPDATE_CLIENTS);
            else l.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            n++;
        }
        if (n > 0) InfinityStones.LOGGER.info("drained {} water blocks from a guardian hall at {}", n, box.getCenter());
    }

    /** Rebuilds the forge as it was (called by the rite while the stone is still unclaimed). */
    public static void restore(ServerLevel l, Vec3 near) {
        StoneBossLedger led = StoneBossLedger.get(l.getServer());
        String dim = l.dimension().location().toString();
        for (StoneBossLedger.Forge f : led.forges()) {
            Temple t = templeOf(f.stone());
            if (t == null || led.isClaimed(f.stone()) || !f.contains(dim, BlockPos.containing(near))) continue;
            StructureTemplate tpl = l.getStructureManager().get(InfinityStones.id(t.template)).orElse(null);
            if (tpl == null) return;
            BlockPos origin = new BlockPos(f.ox(), f.oy(), f.oz());
            tpl.placeInWorld(l, origin, origin, new StructurePlaceSettings().setRotation(Rotation.values()[f.rot()]).setIgnoreEntities(true), l.random, Block.UPDATE_CLIENTS);
            drain(l, new BoundingBox(f.x0(), f.y0(), f.z0(), f.x1(), f.y1(), f.z1()));
        }
    }

    // ------------------------------------------------------------------ protection while the stone is unclaimed

    private static boolean locked(net.minecraft.world.level.LevelAccessor la, BlockPos p) {
        if (!(la instanceof ServerLevel l)) return false;
        return StoneBossLedger.get(l.getServer()).locked(l.dimension().location().toString(), p);
    }

    private static String lockedKey(net.minecraft.world.level.LevelAccessor la, BlockPos p) {
        if (la instanceof ServerLevel l) {
            String dim = l.dimension().location().toString();
            for (StoneBossLedger.Forge f : StoneBossLedger.get(l.getServer()).forges())
                if (f.contains(dim, p)) { Temple t = templeOf(f.stone()); if (t != null) return t.lang + ".locked"; }
        }
        return "infinity.titan_forge.locked";
    }

    private static boolean admin(Player p) { return p != null && p.isCreative() && p.hasPermissions(2); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (admin(e.getPlayer()) || !locked(e.getLevel(), e.getPos())) return;
        e.setCanceled(true);
        if (e.getPlayer() instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.translatable(lockedKey(e.getLevel(), e.getPos())).withStyle(ChatFormatting.DARK_PURPLE), true);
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

    private record Scene(ServerLevel level, Vec3 at, int[] t, Temple temple) {}
    private static final List<Scene> SCENES = new ArrayList<>();

    public static void unlock(ServerLevel l, Vec3 at, StoneSeats.Stone stone) {
        Temple t = templeOf(stone.key());
        if (t != null) SCENES.add(new Scene(l, at, new int[]{0}, t));
    }

    private static void tickScenes(ServerLevel l) {
        SCENES.removeIf(s -> {
            if (s.level != l) return false;
            int t = ++s.t[0];
            Vec3 at = s.at;
            boolean time = s.temple.stone() != StoneSeats.POWER;   // every hall but the forge hangs its case on four diagonal chains
            int light = s.temple.stone() == StoneSeats.TIME ? 0xC8FFD6 : s.temple.stone() == StoneSeats.SPACE ? 0xBFE0FF : s.temple.stone() == StoneSeats.REALITY ? 0xFFB8C0 : s.temple.stone() == StoneSeats.MIND ? 0xFFF0B0 : 0xF0D8FF;
            if (time && t == 56) {                                 // the four chains over the case fall away for real
                BlockPos c = BlockPos.containing(at);
                for (int dx = -2; dx <= 2; dx += 4) for (int dz = -2; dz <= 2; dz += 4) for (int dy = -4; dy <= 20; dy++) {
                    BlockPos q = c.offset(dx, dy, dz);
                    if (l.getBlockState(q).is(Blocks.CHAIN)) { l.destroyBlock(q, false); }
                }
            }
            if (t == 20) {
                // the four chains above the pillar snap one by one
                for (int k = 0; k < 4; k++) {
                    double a = Math.PI / 2 * k;
                    double ra = time ? 2.83 : 2, aa = a + (time ? Math.PI / 4 : 0);
                    FxNet.beam(l, at.add(Math.cos(aa) * ra, 1, Math.sin(aa) * ra), at.add(Math.cos(aa) * ra, 16, Math.sin(aa) * ra), light, 0.18F, 30);
                }
                l.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 3F, 0.5F);
            }
            if (t == 30 || t == 38 || t == 46 || t == 54) l.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2.5F, 0.6F + t / 100F);
            if (t == 60) {
                // the veins of the dome flare and go dark: the forge is just stone now
                FxNet.shockwave(l, at.add(0, -2.5, 0), 22, s.temple.stone().color(), 40);
                FxNet.shockwave(l, at.add(0, 6, 0), 18, light, 30);
                FxNet.shake(l, at, 40, 0.8F, 24);
                l.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 3F, 0.6F);
                l.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3F, 0.5F);
            }
            if (t == 70) {
                Component msg = Component.translatable(s.temple.lang() + ".yields").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC);
                for (ServerPlayer p : l.players()) if (p.position().distanceTo(at) < 64) p.displayClientMessage(msg, false);
            }
            return t >= 80;
        });
    }
}
