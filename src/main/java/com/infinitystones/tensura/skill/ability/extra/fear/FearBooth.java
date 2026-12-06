package com.infinitystones.tensura.skill.ability.extra.fear;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The physical control room: a theatre of nightmares built once in the fear realm (far from every arena), with a command
 * throne, a console desk and a wall of monitors. The caster goes there from the panel and returns to his exact origin when leaving; right-clicking a
 * console opens the same control panel. The client draws the monitors (see FearWorld.drawBooth).
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class FearBooth {
    public static final int CX = 448, CZ = 448, Y = FearTerrain.BASE, HX = 15, HZ = 11, H = 11;
    public static final BlockPos CONSOLE = new BlockPos(CX, Y + 1, CZ - 3);

    public static boolean inside(double x, double y, double z) {
        return Math.abs(x - CX) <= HX + 1 && Math.abs(z - CZ) <= HZ + 1 && y >= Y - 1 && y <= Y + H + 2;
    }

    static void go(ServerPlayer c) {
        ServerLevel realm = FearRealm.level(c.server);
        if (realm == null || !FearSessions.canCast(c) || FearSessions.selfLocked(c) || c.level().dimension() == FearRealm.DIM) {
            c.displayClientMessage(net.minecraft.network.chat.Component.translatable("infinity.fear.cannot"), true);
            return;
        }
        ensure(realm);
        FearData d = FearData.get(c.server);
        d.watchers.put(c.getUUID(), FearSessions.origin(c));
        d.setDirty();
        c.teleportTo(realm, CX + 0.5, Y + 1, CZ + 7.5, 180F, 0F);
    }

    /** Floor centre marker of the current design: an older booth without it is torn down and rebuilt. */
    private static final BlockState MARK = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();

    /**
     * The theatre of nightmares: a vaulted deepslate hall. A ritual circle on the floor around the command throne, the
     * console desk in front of it facing the wall of monitors (north), a great eye staring down from the ceiling,
     * blackstone pillars with soul lanterns on chains, case-file shelves with skulls, a red aisle from the entrance.
     */
    static void ensure(ServerLevel l) {
        for (int cx = (CX - 20) >> 4; cx <= (CX + 20) >> 4; cx++) for (int cz = (CZ - 16) >> 4; cz <= (CZ + 16) >> 4; cz++) l.getChunk(cx, cz);
        if (l.getBlockState(new BlockPos(CX, Y, CZ)).is(MARK.getBlock()) && l.getBlockState(CONSOLE).is(Blocks.LECTERN)) return;
        BlockState air = Blocks.AIR.defaultBlockState(), wallS = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        // shell: floor, walls, ceiling (also wipes the old booth, which was lower)
        for (int x = -HX - 1; x <= HX + 1; x++) for (int z = -HZ - 1; z <= HZ + 1; z++) {
            boolean wall = Math.abs(x) == HX + 1 || Math.abs(z) == HZ + 1;
            for (int y = 0; y <= H + 2; y++) {
                BlockState st;
                if (y == 0) st = floor(x, z);
                else if (y >= H + 1) st = Blocks.DEEPSLATE_TILES.defaultBlockState();
                else if (wall) st = y == 1 ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : y == H ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : wallS;
                else st = air;
                set(l, x, y, z, st);
            }
        }
        // the great eye in the ceiling, right above the circle
        for (int x = -5; x <= 5; x++) for (int z = -4; z <= 4; z++) {
            float r = (float) Math.sqrt(x * x / 1.0 + z * z / 0.55);
            if (r > 5.2F) continue;
            BlockState st = r < 1.3F ? Blocks.BLACK_CONCRETE.defaultBlockState() : r < 2.6F ? Blocks.RED_CONCRETE.defaultBlockState()
                    : r < 4.3F ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
            set(l, x, H + 1, z, st);
        }
        set(l, 1, H + 1, -1, Blocks.WHITE_CONCRETE.defaultBlockState()); // glint in the pupil
        // pillars along the side walls, gilded caps, lanterns hanging between them
        for (int z = -HZ + 1; z <= HZ - 1; z += 4) for (int sx = -1; sx <= 1; sx += 2) {
            int x = sx * HX;
            for (int y = 1; y <= H; y++) set(l, x, y, z, y == H ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            if (z + 2 <= HZ - 1) { // shelf of case files between pillars
                for (int y = 1; y <= 3; y++) for (int dz = 1; dz <= 3; dz++) set(l, x, y, z + dz, ((z + dz + y) % 3 == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF).defaultBlockState());
                set(l, x - sx, 1, z + 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, sx > 0 ? 4 : 12));
                set(l, x, 4, z + 1, Blocks.COBWEB.defaultBlockState());
                hang(l, x - sx * 3, z + 2, 3);
            }
        }
        // monitor wall (north): blackstone frames with gilded corners, the screens are drawn by the client
        for (int i = 0; i < 5; i++) {
            int mx = -12 + i * 6;
            for (int x = mx - 3; x <= mx + 3; x++) for (int y = 1; y <= 7; y++) {
                boolean edgeX = x == mx - 3 || x == mx + 3, edgeY = y == 1 || y == 7;
                BlockState st = edgeX && edgeY ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : edgeX || edgeY ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
                set(l, x, y, -HZ - 1, st);
            }
            set(l, mx, 1, -HZ, Blocks.CRYING_OBSIDIAN.defaultBlockState());
            set(l, mx, 8, -HZ - 1, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        }
        // command throne (faces the monitors) with armrests and a skull crown
        set(l, 0, 1, 1, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        for (int y = 1; y <= 3; y++) set(l, 0, y, 2, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        set(l, -1, 1, 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
        set(l, 1, 1, 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
        set(l, -1, 1, 1, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
        set(l, 1, 1, 1, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
        set(l, 0, 4, 2, Blocks.WITHER_SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, 8));
        // console desk: three lecterns (the middle one is CONSOLE) on a blackstone desk with candles
        for (int x = -4; x <= 4; x++) {
            int z = Math.abs(x) <= 1 ? -3 : Math.abs(x) <= 3 ? -2 : -1; // a shallow arc around the throne
            boolean lectern = x == 0 || Math.abs(x) == 3;
            set(l, x, 1, z, lectern ? Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, Direction.SOUTH)
                    : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            if (!lectern) set(l, x, 2, z, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 1 + (x + 5) % 3)
                    .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        }
        // red aisle from the entrance to the circle, soul fires at the door
        for (int x = -1; x <= 1; x++) for (int z = 6; z <= HZ; z++) set(l, x, 1, z, Blocks.RED_CARPET.defaultBlockState());
        for (int sx = -1; sx <= 1; sx += 2) {
            set(l, sx * 3, 0, HZ - 1, Blocks.SOUL_SOIL.defaultBlockState());
            set(l, sx * 3, 1, HZ - 1, Blocks.SOUL_CAMPFIRE.defaultBlockState());
            hang(l, sx * 6, 0, 4);
            hang(l, sx * 6, -7, 4);
        }
        hang(l, 0, 6, 5);
        // dim, cold light: invisible light sources so the room reads, the eye and lanterns carry the mood
        for (int x = -12; x <= 12; x += 8) for (int z = -8; z <= 8; z += 8)
            if (l.getBlockState(new BlockPos(CX + x, Y + H - 1, CZ + z)).isAir()) set(l, x, H - 1, z, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 7));
    }

    /** Ritual floor: deepslate tiles (some cracked, some sculk near the walls), a red double ring and runes around the centre. */
    private static BlockState floor(int x, int z) {
        double r = Math.sqrt(x * x + z * z);
        if (x == 0 && z == 0) return MARK;
        if (r >= 5.5 && r < 6.5) return Blocks.RED_NETHER_BRICKS.defaultBlockState();
        if (r >= 3.5 && r < 4.2) return Blocks.NETHER_WART_BLOCK.defaultBlockState();
        if (r < 3.5) return (Math.abs(x) + Math.abs(z)) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
        if (r >= 4.2 && r < 5.5 && (x == 0 || z == 0 || Math.abs(x) == Math.abs(z))) return Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
        int h = (x * 73856093) ^ (z * 19349663);
        boolean nearWall = Math.abs(x) >= HX - 1 || Math.abs(z) >= HZ - 1;
        if (nearWall && (h & 7) == 0) return Blocks.SCULK.defaultBlockState();
        return (h & 5) == 0 ? Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
    }

    /** A soul lantern hanging on a chain of the given length from the ceiling. */
    private static void hang(ServerLevel l, int x, int z, int chain) {
        for (int i = 0; i < chain; i++) set(l, x, H - i, z, Blocks.CHAIN.defaultBlockState());
        set(l, x, H - chain, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void set(ServerLevel l, int x, int y, int z, BlockState s) {
        l.setBlock(new BlockPos(CX + x, Y + y, CZ + z), s, 2 | 16);
    }

    @SubscribeEvent
    public static void console(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension() != FearRealm.DIM) return;
        if (!inside(e.getPos().getX(), e.getPos().getY(), e.getPos().getZ()) || !p.level().getBlockState(e.getPos()).is(Blocks.LECTERN)) return;
        if (!FearSessions.canCast(p) || FearSessions.selfLocked(p)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        FearNet.send(p, FearNet.OPEN, 0, 0);
        FearSessions.request(p, true);
    }

    private FearBooth() {}
}
