package com.infinitystones.tensura.entity.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/**
 * The empty throne behind the Sanctum altar, where the Hollow Warden's body sits after each death.
 * It rises from the floor, layer by layer, the first time it is needed, opposite the entrance (the temple can be
 * placed rotated). Whoever stands on its footprint is pushed out toward the altar, and containers it replaces spill
 * their contents, so nothing is lost.
 */
final class HollowThrone {

    /** Where the body lands (top of the seat), which way it faces (toward the altar), and the floor spot in front it throws itself from. */
    record Seat(Vec3 pos, float yaw, Vec3 front, BlockPos base, Direction back, boolean ready) {}

    /** Layers 0..TOP: raise(l, seat, y) puts up one of them. */
    static final int TOP = 14;

    /**
     * Finds (or raises) the throne for an altar; null when there is no room anywhere around it.
     * It stands opposite the entrance (the side whose corridor runs out of the room), its back against the first
     * tall thing on that side (the temple's monument), so whoever walks in sees it behind the altar.
     */
    static Seat place(ServerLevel l, BlockPos altarTop) {
        int floorY = roomFloor(l, altarTop);
        for (Direction d : Direction.Plane.HORIZONTAL) {        // an earlier death already raised it
            for (int dist = MIN_DIST; dist <= MAX_DIST; dist++) for (int dy = -1; dy <= 2; dy++) {
                BlockPos c = new BlockPos(altarTop.getX(), floorY + dy, altarTop.getZ()).relative(d, dist);
                if (built(l, c, d)) return seat(c, d, true);
            }
        }
        Direction entrance = null;
        int far = -1;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int r = reach(l, altarTop, floorY, d);
            if (r > far) { far = r; entrance = d; }
        }
        // opposite the entrance first, then the two sides; never in front of the door
        Direction[] order = {entrance.getOpposite(), entrance.getClockWise(), entrance.getCounterClockWise()};
        for (Direction d : order) {
            int r = reach(l, altarTop, floorY, d);
            int dist = Math.min(r, MAX_DIST + 3) - 3;             // the back takes the place of the obstacle's face
            com.infinitystones.tensura.InfinityStones.LOGGER.debug("[throne] side {} reach {} -> dist {}", d, r, dist);
            if (dist < MIN_DIST) continue;
            BlockPos ground = floorAt(l, altarTop.relative(d, dist - 3), floorY);   // the floor right in front of the dais
            BlockPos c = new BlockPos(altarTop.getX(), ground != null ? ground.getY() : floorY, altarTop.getZ()).relative(d, dist);
            return seat(c, d, false);              // raised by the walking body, raise(..) one layer at a time
        }
        return null;
    }

    static final int MIN_DIST = 9, MAX_DIST = 22;

    private static Seat seat(BlockPos c, Direction back, boolean ready) {
        Direction fwd = back.getOpposite();                     // the seat faces the altar
        Vec3 base = Vec3.atBottomCenterOf(c);
        Vec3 seat = base.add(fwd.getStepX() * SEAT_F, SEAT_TOP, fwd.getStepZ() * SEAT_F);
        Vec3 front = base.add(fwd.getStepX() * 5.5, 0, fwd.getStepZ() * 5.5);
        return new Seat(seat, (float) (Mth.atan2(fwd.getStepZ(), fwd.getStepX()) * Mth.RAD_TO_DEG) - 90F, front, c, back, ready);
    }

    /** Where the hips rest: along the seat (toward the altar) and above the dais floor. */
    static final double SEAT_F = -1.0, SEAT_TOP = 3.5;

    /** Standing level of the room (the altar stands on a raised platform, so look past it and take the lowest). */
    private static int roomFloor(ServerLevel l, BlockPos altarTop) {
        int y = Integer.MAX_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos f = floorAt(l, altarTop.relative(d, 8), altarTop.getY());
            if (f != null) y = Math.min(y, f.getY());
        }
        return y == Integer.MAX_VALUE ? altarTop.getY() - 2 : y;
    }

    /** How far the room runs from the altar along d at head height before something tall stops it (48 = open). */
    private static int reach(ServerLevel l, BlockPos altarTop, int floorY, Direction d) {
        for (int i = 5; i <= 48; i++) {                          // skip the ring of posts around the altar
            BlockPos p = new BlockPos(altarTop.getX(), floorY, altarTop.getZ()).relative(d, i);
            if (!l.getBlockState(p.above(2)).isAir() && !l.getBlockState(p.above(4)).isAir()) return i;
        }
        return 48;
    }

    /** The standing level (first air above solid ground) near y, or null. */
    private static BlockPos floorAt(ServerLevel l, BlockPos xz, int y) {
        for (int dy = 3; dy >= -8; dy--) {
            BlockPos p = new BlockPos(xz.getX(), y + dy, xz.getZ());
            if (!l.getBlockState(p).isAir() && l.getBlockState(p.above()).isAir() && l.getBlockState(p.above(2)).isAir()) return p.above();
        }
        return null;
    }

    /** World position of local (r right, f toward the altar, y up) for a throne at c whose back points along back. */
    private static BlockPos at(BlockPos c, Direction back, int r, int f, int y) {
        Direction right = back.getCounterClockWise();
        return c.relative(right, r).relative(back, -f).above(y);
    }

    private static boolean built(ServerLevel l, BlockPos c, Direction back) {
        return l.getBlockState(at(c, back, 0, -3, 9)).is(Blocks.CHISELED_POLISHED_BLACKSTONE)
                && l.getBlockState(at(c, back, 0, -3, 11)).is(Blocks.CRYING_OBSIDIAN);
    }

    /**
     * Puts up layer y of the seat's throne. Anyone standing on the footprint is shoved toward the altar first
     * (and, at the last layer, moved out if still there).
     */
    static void raise(ServerLevel l, Seat seat, int y) {
        BlockPos c = seat.base();
        Direction back = seat.back(), fwd = back.getOpposite();
        net.minecraft.world.phys.AABB foot = net.minecraft.world.phys.AABB.encapsulatingFullBlocks(at(c, back, -4, -3, 0), at(c, back, 4, 4, TOP));
        for (net.minecraft.world.entity.Entity e : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, foot,
                e -> !(e instanceof HollowWardenEntity) && !e.isSpectator() && (e instanceof net.minecraft.world.entity.LivingEntity || e instanceof net.minecraft.world.entity.item.ItemEntity))) {
            if (y >= TOP) {
                Vec3 out = seat.front().add(fwd.getStepX() * 1.5, 0.1, fwd.getStepZ() * 1.5);
                e.teleportTo(out.x, out.y, out.z);
            } else {
                e.setDeltaMovement(fwd.getStepX() * 0.7, 0.35, fwd.getStepZ() * 0.7);
                e.hurtMarked = true;                              // players apply the push on their own client
            }
        }
        build(l, c, back, y);
    }

    private static void set(ServerLevel l, BlockPos c, Direction back, int r, int f, int y, BlockState s) {
        BlockPos p = at(c, back, r, f, y);
        if (l.getBlockState(p).equals(s)) return;
        if (l.getBlockEntity(p) instanceof net.minecraft.world.Container box) net.minecraft.world.Containers.dropContents(l, p, box);
        l.setBlock(p, s, 3);
    }

    @FunctionalInterface private interface Put { void p(int r, int f, int y, BlockState s); }

    private static void build(ServerLevel l, BlockPos c, Direction back, int layer) {
        Put put = (r, f, y, s) -> { if (y == layer) set(l, c, back, r, f, y, s); };
        BlockState bricks = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState wall = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        Direction fwd = back.getOpposite();
        // room for the body: nothing where it sits, nor in front where its legs and the landing go
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int r = -1; r <= 1; r++) for (int f = -2; f <= 2; f++) for (int y = 4; y <= 11; y++) put.p(r, f, y, air);
        for (int r = -3; r <= 3; r++) for (int f = 2; f <= 7; f++) for (int y = 1; y <= 9; y++) if (f > 4 || y > 0) put.p(r, f, y, air);
        // dais, with a step all along its front
        for (int r = -4; r <= 4; r++) {
            for (int f = -3; f <= 3; f++) put.p(r, f, 0, bricks);
            put.p(r, 4, 0, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back));
        }
        // seat: two full layers and a slab, top 3.5 above the floor (the body is huge)
        for (int r = -1; r <= 1; r++) for (int f = -2; f <= 1; f++) {
            put.p(r, f, 1, bricks);
            put.p(r, f, 2, bricks);
            put.p(r, f, 3, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
        // armrests at the height of its elbows, short enough that the gauntlet hand hangs over the end
        for (int side = -2; side <= 2; side += 4) for (int f = -2; f <= 0; f++) {
            for (int y = 1; y <= 4; y++) put.p(side, f, y, bricks);
            put.p(side, f, 5, f == 0 ? wall : Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        }
        // tall back, crowned; six sockets in a ring, all of them empty
        for (int r = -2; r <= 2; r++) for (int y = 1; y <= 12; y++) put.p(r, -3, y, Math.abs(r) == 2 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : bricks);
        for (int r = -1; r <= 1; r++) put.p(r, -3, 13, bricks);
        put.p(0, -3, 14, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        put.p(-2, -3, 13, wall);
        put.p(2, -3, 13, wall);
        int[][] ring = {{0, 11}, {1, 10}, {1, 8}, {0, 7}, {-1, 8}, {-1, 10}};
        for (int[] s : ring) put.p(s[0], -3, s[1], Blocks.CRYING_OBSIDIAN.defaultBlockState());
        put.p(0, -3, 9, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        // soul lanterns at the foot of the dais
        put.p(-4, 3, 1, Blocks.SOUL_LANTERN.defaultBlockState());
        put.p(4, 3, 1, Blocks.SOUL_LANTERN.defaultBlockState());
        assert at(c, back, 0, 1, 0).equals(c.relative(fwd, 1)) : "local f must point toward the altar";
    }

    private HollowThrone() {}
}
