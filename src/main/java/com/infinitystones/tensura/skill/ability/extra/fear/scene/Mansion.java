package com.infinitystones.tensura.skill.ability.extra.fear.scene;

import com.infinitystones.tensura.skill.ability.extra.fear.mob.FearSounds;
import com.infinitystones.tensura.skill.ability.extra.fear.mob.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

import static com.infinitystones.tensura.skill.ability.extra.fear.scene.St.*;

/**
 * Abandoned Victorian manor — AAA horror atmosphere.
 * <p>
 * Design pillars (TASTE-GUIDE §3 Fear Dimension):
 * <ul>
 *   <li>Palette: desaturated cold greys, sickly beige, dried blood rust; ZERO purple/neon</li>
 *   <li>Lighting: practical sources only (candles, dying lamps), chiaroscuro, long shadows via flicker</li>
 *   <li>Atmosphere: suspended dust, cobweb billboards, positional whispers and wood creaks</li>
 *   <li>Geometry: oppressive corridors, double staircase, warped symmetry, doors to wrong rooms</li>
 *   <li>Liminal horror: familiar but wrong — covered furniture, floating books, wet basement walls</li>
 * </ul>
 */
public final class Mansion extends Scene {
    private static final int X1 = -20, X2 = 19, Z1 = -14, Z2 = 13;

    // Desaturated cold palette — no purple, no neon, per TASTE-GUIDE §3
    private static final Pal LOWER = Pal.of(
            Blocks.STONE_BRICKS, 5,
            Blocks.CRACKED_STONE_BRICKS, 4,
            Blocks.MOSSY_STONE_BRICKS, 3,
            Blocks.COBBLESTONE, 2,
            Blocks.DEEPSLATE_BRICKS, 1);
    private static final Pal UPPER = Pal.of(
            Blocks.DARK_OAK_PLANKS, 5,
            Blocks.SPRUCE_PLANKS, 3,
            Blocks.STRIPPED_DARK_OAK_LOG, 2);
    private static final Pal INNER = Pal.of(
            Blocks.DARK_OAK_PLANKS, 6,
            Blocks.SPRUCE_PLANKS, 3,
            Blocks.STRIPPED_SPRUCE_LOG, 1);
    private static final Pal FLOOR = Pal.of(
            Blocks.DARK_OAK_PLANKS, 5,
            Blocks.SPRUCE_PLANKS, 4,
            Blocks.COARSE_DIRT, 2);
    private static final Pal BASEMENT = Pal.of(
            Blocks.DEEPSLATE_BRICKS, 4,
            Blocks.CRACKED_DEEPSLATE_BRICKS, 3,
            Blocks.MOSSY_COBBLESTONE, 2,
            Blocks.COBBLED_DEEPSLATE, 1);

    @Override
    public String id() { return "mansion"; }

    @Override
    public int minY() { return -12; }

    @Override
    public int maxY() { return 36; }

    @Override
    public void plan(Arena a, Ctx c, List<Runnable> s) {
        a.spawn(0, 1, 34);
        s.add(() -> yard(a));
        s.add(() -> shell(a));
        s.add(() -> hall(a));
        s.add(() -> partitions(a));
        s.add(() -> groundRooms(a));
        s.add(() -> upperRooms(a));
        s.add(() -> corridor(a));
        s.add(() -> basement(a));
        s.add(() -> roof(a));
        s.add(() -> ruin(a));
        s.add(() -> wrongDoors(a));
        s.add(() -> ambientBehavior(a));
    }

    // ------------------------------------------------------------------ yard

    private static void yard(Arena a) {
        Random r = a.rnd;
        Kit.groundFlat(a,
                Pal.of(Blocks.PODZOL, 5, Blocks.COARSE_DIRT, 4, Blocks.MOSS_BLOCK, 2, Blocks.MUD, 1, Blocks.DIRT, 1),
                Pal.of(Blocks.DIRT, 3, Blocks.COARSE_DIRT, 1), 5);
        a.fill(X1, 0, Z1, X2, 0, Z2, FLOOR);

        // Crumbling path to the front door — irregular, not algorithmic
        for (int z = 14; z <= 44; z++) {
            int wobble = (int) (Math.sin(z * 0.3) * 1.5);
            for (int x = -1 + wobble; x <= 1 + wobble; x++) {
                if (r.nextInt(7) != 0)
                    a.set(x, 0, z, Pal.of(Blocks.STONE_BRICKS, 3, Blocks.CRACKED_STONE_BRICKS, 3,
                            Blocks.COBBLESTONE, 2, Blocks.MOSSY_COBBLESTONE, 2).pick(r));
            }
        }

        // Perimeter fence with broken sections
        Kit.fenceLine(a, -42, -42, 42, -42, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 5, 0.08f);
        Kit.fenceLine(a, -42, -42, -42, 42, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 5, 0.08f);
        Kit.fenceLine(a, 42, -42, 42, 42, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 5, 0.08f);
        Kit.fenceLine(a, -42, 42, -5, 42, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 5, 0.08f);
        Kit.fenceLine(a, 5, 42, 42, 42, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 5, 0.08f);

        // Gate pillars with skull caps
        for (int sx : new int[]{-4, 4}) {
            for (int y = 1; y <= 6; y++)
                a.set(sx, y, 42, y == 6 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
            a.set(sx, 7, 42, Blocks.SKELETON_SKULL.defaultBlockState());
        }
        a.line(-3, 1, 42, -3, 4, 42, Blocks.IRON_BARS);
        a.line(-2, 1, 42, -2, 5, 42, Blocks.IRON_BARS);
        a.line(3, 1, 42, 3, 5, 42, Blocks.IRON_BARS);
        a.line(-3, 5, 42, 3, 5, 42, Blocks.IRON_BARS);
        a.line(1, 1, 42, 3, 1, 42, Blocks.IRON_BARS);

        // Dead trees — varied heights, clustered away from path
        for (int i = 0; i < 26; i++) {
            int x = r.nextInt(78) - 39, z = r.nextInt(78) - 39;
            if ((Math.abs(x) < 26 && z > -20 && z < 20) || Math.abs(x) < 4 && z > 0) continue;
            Kit.deadTree(a, x, 1, z, 6 + r.nextInt(7), Blocks.DARK_OAK_LOG);
        }

        // Rotting hedges — irregular gaps
        for (int k = 0; k < 6; k++) {
            int hx = -36 + k * 6, hz = 24 + (k % 2) * 8;
            if (Math.abs(hx) < 6) continue;
            for (int i = 0; i < 6; i++) {
                if (r.nextInt(4) == 0) continue;
                int hh = 1 + r.nextInt(2);
                for (int y = 1; y <= hh + 1; y++) a.setIfAir(hx + i, y, hz, leaf(Blocks.DARK_OAK_LEAVES));
            }
        }

        // Lamp posts — one broken
        for (int z : new int[]{20, 32}) {
            Kit.lampPost(a, -3, 1, z, 3, Blocks.DARK_OAK_FENCE);
            if (z == 20) Kit.lampPost(a, 3, 1, z, 3, Blocks.DARK_OAK_FENCE);
            else {
                a.set(3, 1, z, Blocks.DARK_OAK_FENCE);
                a.set(3, 2, z, Blocks.DARK_OAK_FENCE);
                // Broken top — no lantern, just jagged fence
                a.set(3, 3, z, Blocks.IRON_BARS);
            }
        }

        // Dry fountain with bones and webs
        int fx = -16, fz = 24;
        a.ring(fx, 1, fz, 4f, 0.8f, Pal.of(Blocks.STONE_BRICKS, 3, Blocks.MOSSY_STONE_BRICKS, 3, Blocks.CRACKED_STONE_BRICKS, 2));
        a.ring(fx, 2, fz, 4f, 0.6f, Pal.of(Blocks.STONE_BRICK_SLAB, 2, Blocks.AIR, 1));
        a.disc(fx, 0, fz, 3f, Pal.of(Blocks.MUD, 3, Blocks.PACKED_MUD, 2));
        for (int y = 1; y <= 3; y++)
            a.set(fx, y, fz, y == 3 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        Kit.bones(a, fx + 1, 1, fz + 1);
        Kit.webs(a, fx - 4, 1, fz - 4, fx + 4, 4, fz + 4, 0.35f);
    }

    private static void ruin(Arena a) {
        int[][] zones = {{X1, 1, Z1, -6, 12, Z2}, {5, 1, Z1, X2, 12, Z2}, {-4, 1, Z1, 3, 5, Z2}, {-4, 7, 5, 3, 12, Z2}};
        int i = 0;
        for (int[] z : zones) {
            Kit.decay(a, z[0], z[1], z[2], z[3], z[4], z[5], 0.2f, 11 + i);
            Kit.age(a, z[0], z[1], z[2], z[3], z[4], z[5], Blocks.STONE_BRICKS,
                    Pal.of(Blocks.CRACKED_STONE_BRICKS, 1, Blocks.MOSSY_STONE_BRICKS, 1), 0.3f);
            Kit.webs(a, z[0], z[1], z[2], z[3], z[4], z[5], 0.18f);
            Kit.decay(a, z[0], 6, z[2], z[3], 6, z[5], 0.28f, 23 + i++);
        }
    }

    // ------------------------------------------------------------------ shell

    private static void shell(Arena a) {
        a.walls(X1, 1, Z1, X2, 5, Z2, LOWER);
        a.walls(X1, 7, Z1, X2, 11, Z2, UPPER);
        a.fill(X1, 6, Z1, X2, 6, Z2, FLOOR);
        a.walls(X1, 6, Z1, X2, 6, Z2, Pal.one(Blocks.STRIPPED_DARK_OAK_LOG));
        a.fill(X1, 12, Z1, X2, 12, Z2, Pal.of(Blocks.DARK_OAK_PLANKS, 3, Blocks.SPRUCE_PLANKS, 1));
        a.walls(X1, 12, Z1, X2, 12, Z2, Pal.one(Blocks.STRIPPED_DARK_OAK_LOG));

        // Corner pillars
        for (int cx : new int[]{X1, X2})
            for (int cz : new int[]{Z1, Z2})
                for (int y = 1; y <= 12; y++) a.set(cx, y, cz, axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y));

        // Intermediate structural pillars
        for (int x = X1 + 8; x < X2; x += 8)
            for (int y = 1; y <= 12; y++) {
                a.set(x, y, Z2, axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
                a.set(x, y, Z1, axis(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
            }

        Kit.windows(a, X1, Z1, X2, Z2, 2, 3, 5, 0, 0.3f);
        Kit.windows(a, X1, Z1, X2, Z2, 8, 3, 5, 0, 0.35f);

        // Porch with stone steps
        for (int x : new int[]{-5, 4})
            for (int y = 1; y <= 6; y++) a.set(x, y, 17, axis(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y));
        a.fill(-6, 7, 14, 5, 7, 18, Pal.of(Blocks.DARK_OAK_SLAB, 1));
        a.fill(-5, 6, 14, 4, 6, 17, Pal.one(Blocks.DARK_OAK_PLANKS));
        for (int x = -3; x <= 2; x++) a.set(x, 0, 18, stair(Blocks.COBBLESTONE_STAIRS, Direction.SOUTH, false));
        for (int x = -3; x <= 2; x++) a.set(x, 0, 19, stair(Blocks.COBBLESTONE_STAIRS, Direction.SOUTH, false));
        a.fill(-4, 0, 14, 3, 0, 17, Pal.of(Blocks.STONE_BRICKS, 2, Blocks.MOSSY_STONE_BRICKS, 1));

        // Front doors
        Kit.door(a, -1, 1, Z2, Direction.SOUTH, Blocks.DARK_OAK_DOOR, true, true);
        Kit.door(a, 0, 1, Z2, Direction.SOUTH, Blocks.DARK_OAK_DOOR, false, true);
        a.carve(-1, 3, Z2);
        a.carve(0, 3, Z2);
        a.set(-1, 3, Z2, Blocks.IRON_BARS);
        a.set(0, 3, Z2, Blocks.IRON_BARS);

        // Single candle at entrance — warm accent in cold palette
        a.set(0, 1, 15, candle(Blocks.CANDLE, 3, true));
        a.flick(0, 1, 15, Arena.FLICK_GUST, 3, 0);
    }

    // ------------------------------------------------------------------ grand hall

    private static void hall(Arena a) {
        Random r = a.rnd;

        // Checkerboard floor — cracked and stained
        for (int z = -13; z <= 12; z++)
            for (int x = -4; x <= 3; x++) {
                boolean dark = ((x + z) & 1) == 0;
                BlockState tile = dark ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.QUARTZ_BLOCK.defaultBlockState();
                if (r.nextInt(14) == 0) tile = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                if (r.nextInt(20) == 0) tile = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                a.set(x, 0, z, tile);
            }

        // Atrium void — open to upper floor
        a.clearBox(-4, 6, 5, 3, 6, 12);
        a.clearBox(-4, 12, 5, 3, 12, 12);

        // Grand staircase — west side, broken railing
        for (int i = 0; i < 6; i++) {
            int z = 10 - i;
            for (int x = -4; x <= -3; x++) {
                a.set(x, 1 + i, z, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
                for (int y = 1; y < 1 + i; y++) a.set(x, y, z, Blocks.DARK_OAK_PLANKS);
            }
        }
        // Railing — some missing
        for (int z = 5; z <= 11; z++)
            if (r.nextInt(5) != 0) a.set(-2, 2 + (10 - z) + (z > 10 ? 1 : 0), z, Blocks.DARK_OAK_FENCE);
        for (int x = -2; x <= 3; x++)
            if (x != 0 && r.nextInt(6) != 0) a.set(x, 7, 4, Blocks.DARK_OAK_FENCE);
        a.set(-2, 7, 12, Blocks.AIR);

        // Chandelier — half fallen, chains hanging
        Kit.chandelier(a, 0, 11, 8, 3, 2);
        a.fill(-1, 1, 7, 2, 1, 9, Pal.of(Blocks.AIR, 3, Blocks.IRON_BARS, 1));
        a.set(-1, 1, 8, Blocks.IRON_BARS);
        a.set(1, 1, 8, candle(Blocks.CANDLE, 2, false));
        Kit.blood(a, 0, 1, 6, 3f);
        Kit.bones(a, 2, 1, 6);

        // Portrait wall — trapdoor frames, some empty (paintings stolen/fallen)
        for (int z : new int[]{-8, -2, 2}) {
            a.set(-4, 3, z, trap(Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, false, true));
            a.set(-4, 4, z, trap(Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, false, true));
            if (r.nextInt(3) != 0) {
                a.set(3, 3, z + 2, trap(Blocks.SPRUCE_TRAPDOOR, Direction.WEST, false, true));
            }
        }

        // Hanging skulls on chains
        for (int z : new int[]{-10, -3}) {
            a.set(3, 1, z, Blocks.IRON_BLOCK);
            a.set(3, 2, z, Blocks.CHAIN);
            a.set(3, 3, z, Blocks.SKELETON_SKULL.defaultBlockState());
        }

        // Lighting — warm amber accents, cold overall
        a.pulseLight(0, 4, -6, 3, 6);
        a.pulseLight(-1, 3, 6, 3, 5);
        Kit.soulLantern(a, 3, 4, -10, false);
        a.set(3, 3, -10, Blocks.DARK_OAK_PLANKS);

        // Cobwebs in corners
        for (int x = -3; x <= 3; x += 2)
            for (int z : new int[]{-12, -6, 0})
                if (r.nextInt(3) == 0) a.set(x, 1, z, Blocks.COBWEB);
    }

    // ------------------------------------------------------------------ partitions and rooms

    private static void partitions(Arena a) {
        for (int x : new int[]{-5, 4}) {
            a.fill(x, 1, Z1, x, 5, Z2, INNER);
            a.fill(x, 7, Z1, x, 11, Z2, INNER);
        }
        a.fill(X1, 1, 0, -5, 5, 0, INNER);
        a.fill(4, 1, 0, X2, 5, 0, INNER);
        a.fill(X1, 7, -5, -5, 11, -5, INNER);
        a.fill(4, 7, -5, X2, 11, -5, INNER);
        a.fill(X1, 7, 4, -5, 11, 4, INNER);
        a.fill(4, 7, 4, X2, 11, 4, INNER);

        for (int x : new int[]{-5, 4}) {
            for (int z : new int[]{8, -4}) doorway(a, x, 1, z, x < 0 ? Direction.WEST : Direction.EAST, Direction.Axis.Z);
            for (int z : new int[]{-9, 0, 8}) doorway(a, x, 7, z, x < 0 ? Direction.WEST : Direction.EAST, Direction.Axis.Z);
        }
        doorway(a, -12, 1, 0, Direction.NORTH, Direction.Axis.X);
        doorway(a, 11, 1, 0, Direction.NORTH, Direction.Axis.X);
    }

    private static void doorway(Arena a, int x, int y, int z, Direction facing, Direction.Axis along) {
        for (int w = 0; w < 2; w++) {
            int dx = along == Direction.Axis.X ? w : 0, dz = along == Direction.Axis.Z ? w : 0;
            a.carve(x + dx, y, z + dz);
            a.carve(x + dx, y + 1, z + dz);
            a.carve(x + dx, y + 2, z + dz);
            a.set(x + dx, y + 3, z + dz, Blocks.DARK_OAK_PLANKS);
        }
        int r = a.rnd.nextInt(4);
        if (r == 0) return;
        a.set(x, y, z, doorLower(Blocks.DARK_OAK_DOOR, facing, r != 1, true));
        a.set(x, y + 1, z, doorUpper(Blocks.DARK_OAK_DOOR, facing, r != 1, true));
    }

    private static void groundRooms(Arena a) {
        Random r = a.rnd;

        // === Dining room (x -19..-6, z 1..12) ===
        Kit.table(a, -16, 1, 6, 6, Direction.Axis.Z, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_FENCE);
        for (int z = 6; z <= 11; z++) {
            if (r.nextInt(4) != 0) Kit.chair(a, -17, 1, z, Direction.EAST, Blocks.SPRUCE_STAIRS);
            if (r.nextInt(3) != 0) Kit.chair(a, -14, 1, z, Direction.WEST, Blocks.SPRUCE_STAIRS);
        }
        // Covered furniture — white carpet draped over chairs
        for (int z = 7; z <= 10; z += 2)
            if (r.nextInt(3) == 0) a.setIfAir(-17, 2, z, Blocks.WHITE_CARPET);

        a.set(-16, 2, 7, candle(Blocks.CANDLE, 4, true));
        a.flick(-16, 2, 7, Arena.FLICK_GUST, 4, 0);
        a.set(-16, 2, 10, candle(Blocks.RED_CANDLE, 3, true));
        a.flick(-16, 2, 10, Arena.FLICK_GUST, 3, 0);
        Kit.blood(a, -15, 1, 8, 2.6f);
        Kit.bones(a, -16, 1, 9);
        Kit.shelf(a, -19, 1, 3, 3);
        Kit.shelf(a, -19, 1, 4, 3);
        a.set(-18, 1, 11, Blocks.CAULDRON);
        a.pulseLight(-15, 4, 8, 3, 5);

        // === Kitchen (x -19..-6, z -13..-1) ===
        for (int x = -19; x <= -10; x++) {
            a.set(x, 1, -13, r.nextInt(8) == 0 ? Blocks.AIR.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState());
            if (r.nextInt(3) == 0) a.set(x, 2, -13, Blocks.CAULDRON);
        }
        a.set(-19, 1, -12, Blocks.COMPOSTER);
        Kit.table(a, -15, 1, -7, 5, Direction.Axis.X, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE);
        a.set(-14, 2, -7, Blocks.CAKE);
        Kit.bones(a, -13, 1, -6);
        Kit.blood(a, -12, 1, -8, 3.4f);
        Kit.bloodTrail(a, -12, -8, -6, -4, 1);
        // Chains hanging from ceiling — basement entrance hint
        a.set(-18, 1, -3, Blocks.IRON_BARS);
        a.set(-18, 2, -3, Blocks.CHAIN);
        a.set(-18, 3, -3, Blocks.CHAIN);
        a.deadLamp(-17, 5, -7);
        a.badLamp(-12, 5, -6);

        // === Library (x 5..18, z 1..12) — crooked shelves, floating books ===
        for (int x = 6; x <= 17; x += 3) {
            Kit.shelf(a, x, 1, 12, 4);
            Kit.shelf(a, x + 1, 1, 12, 4);
        }
        for (int z = 2; z <= 11; z++)
            if (r.nextInt(3) != 0) Kit.shelf(a, 18, 1, z, 3 + r.nextInt(2));
        a.set(12, 1, 7, Blocks.LECTERN.defaultBlockState());
        Kit.chair(a, 12, 1, 5, Direction.NORTH, Blocks.DARK_OAK_STAIRS);
        a.set(12, 2, 7, candle(Blocks.WHITE_CANDLE, 2, true));
        a.flick(12, 2, 7, Arena.FLICK_GUST, 2, 0);
        a.set(14, 1, 5, Blocks.BOOKSHELF);
        // Crooked shelf — air gap suggesting collapse
        a.set(8, 1, 4, Blocks.AIR);
        a.set(9, 1, 5, Blocks.BOOKSHELF);
        // Floating books — carpets at odd heights simulating levitating pages
        for (int i = 0; i < 4; i++) {
            int bx = 7 + r.nextInt(10), bz = 2 + r.nextInt(9), by = 2 + r.nextInt(3);
            if (a.air(bx, by, bz)) a.set(bx, by, bz, r.nextBoolean() ? Blocks.BROWN_CARPET : Blocks.WHITE_CARPET);
        }
        Kit.bones(a, 8, 1, 8);
        a.pulseLight(10, 3, 6, 2, 4);

        // === Parlor (x 5..18, z -13..-1) — piano, mirror wall ===
        a.fill(8, 1, -12, 12, 1, -12, Blocks.BLACK_CONCRETE);
        a.fill(8, 2, -12, 12, 2, -12, Pal.of(Blocks.BLACK_CONCRETE, 3, Blocks.AIR, 1));
        a.set(10, 1, -10, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
        for (int x = 8; x <= 12; x++) a.set(x, 3, -12, slab(Blocks.SMOOTH_QUARTZ_SLAB, true));
        // Mirror wall — glass panes, some broken
        for (int z = -12; z <= -3; z++)
            a.setIfAir(18, 2, z, r.nextInt(3) == 0 ? Blocks.AIR.defaultBlockState() : Blocks.GLASS_PANE.defaultBlockState());
        Kit.chair(a, 14, 1, -6, Direction.WEST, Blocks.DARK_OAK_STAIRS);
        Kit.chair(a, 14, 1, -4, Direction.WEST, Blocks.DARK_OAK_STAIRS);
        a.set(16, 1, -5, Blocks.DARK_OAK_PLANKS);
        a.set(16, 2, -5, candle(Blocks.BLACK_CANDLE, 3, true));
        a.flick(16, 2, -5, Arena.FLICK_GUST, 3, 0);
        Kit.blood(a, 14, 1, -8, 2.2f);
        a.dyingLamp(9, 5, -7);
    }

    private static void upperRooms(Arena a) {
        Random r = a.rnd;

        // West bedroom A
        Kit.bed(a, -18, 7, -12, Direction.EAST, Blocks.RED_BED);
        a.set(-18, 7, -11, Blocks.DARK_OAK_PLANKS);
        a.set(-18, 8, -11, candle(Blocks.CANDLE, 2, true));
        a.flick(-18, 8, -11, Arena.FLICK_GUST, 2, 0);
        a.fill(-14, 7, -13, -11, 7, -13, Pal.of(Blocks.DARK_OAK_PLANKS, 2, Blocks.BOOKSHELF, 1));
        Kit.blood(a, -16, 7, -10, 3f);

        // Nursery — cradle, toys, crayon marks
        a.set(-17, 7, 0, trap(Blocks.OAK_TRAPDOOR, Direction.EAST, false, false));
        a.set(-17, 7, 1, trap(Blocks.OAK_TRAPDOOR, Direction.EAST, false, false));
        a.set(-16, 7, 0, slab(Blocks.SPRUCE_SLAB, false));
        Kit.skull(a, -17, 8, 0, Blocks.SKELETON_SKULL);
        a.set(-10, 7, 1, stair(Blocks.OAK_STAIRS, Direction.WEST, false));
        a.set(-10, 7, 0, Blocks.WHITE_CARPET);
        for (int i = 0; i < 5; i++)
            a.setIfAir(-18 + r.nextInt(11), 7, -3 + r.nextInt(6),
                    r.nextBoolean() ? Blocks.PINK_CARPET.defaultBlockState() : Blocks.WHITE_CARPET.defaultBlockState());
        a.set(-8, 7, -3, Blocks.JACK_O_LANTERN.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        a.set(-8, 7, 2, Blocks.CARVED_PUMPKIN.defaultBlockState());
        a.badLamp(-13, 11, 0);

        // West bedroom B
        Kit.bed(a, -18, 7, 11, Direction.EAST, Blocks.BLACK_BED);
        Kit.bed(a, -18, 7, 8, Direction.EAST, Blocks.GRAY_BED);
        a.fill(-17, 7, 9, -17, 7, 10, Pal.of(Blocks.AIR, 1, Blocks.DARK_OAK_PLANKS, 1));
        Kit.bloodTrail(a, -18, 7, -8, 9, 7);

        // East master bedroom
        Kit.bed(a, 16, 7, -12, Direction.WEST, Blocks.PURPLE_BED);
        Kit.bed(a, 16, 7, -10, Direction.WEST, Blocks.PURPLE_BED);
        a.set(17, 7, -11, Blocks.DARK_OAK_PLANKS);
        a.set(17, 8, -11, candle(Blocks.PURPLE_CANDLE, 3, true));
        a.flick(17, 8, -11, Arena.FLICK_GUST, 3, 0);
        a.fill(6, 7, -13, 9, 9, -13, Pal.of(Blocks.DARK_OAK_PLANKS, 3, Blocks.DARK_OAK_TRAPDOOR, 1));
        a.fill(10, 7, -8, 12, 7, -7, Blocks.RED_CARPET);

        // Bathroom
        for (int x = 6; x <= 9; x++) a.set(x, 7, 2, Blocks.CAULDRON);
        a.set(16, 7, 0, Blocks.CAULDRON);
        a.fill(12, 7, -3, 17, 7, -1, Pal.of(Blocks.WHITE_CONCRETE_POWDER, 1, Blocks.CALCITE, 2, Blocks.LIGHT_GRAY_CARPET, 1));
        a.fill(14, 7, -2, 16, 7, -2, Blocks.RED_CONCRETE);
        a.fill(14, 8, -2, 16, 8, -2, Pal.of(Blocks.RED_CARPET, 1));
        Kit.blood(a, 10, 7, 0, 3f);
        Kit.bones(a, 15, 7, -3);
        a.dyingLamp(11, 11, -1);

        // Study
        a.fill(6, 7, 11, 17, 7, 11, Pal.of(Blocks.DARK_OAK_SLAB, 1));
        Kit.chair(a, 12, 7, 10, Direction.SOUTH, Blocks.DARK_OAK_STAIRS);
        a.set(12, 8, 11, candle(Blocks.CANDLE, 4, true));
        a.flick(12, 8, 11, Arena.FLICK_GUST, 4, 0);
        for (int x = 6; x <= 17; x += 2) Kit.shelf(a, x, 7, 5, 4);
        a.pulseLight(12, 9, 9, 2, 4);
    }

    // ------------------------------------------------------------------ endless corridor

    private static void corridor(Arena a) {
        for (int z = -13; z <= 3; z++) {
            int m = Math.floorMod(z, 5);
            for (int x = -4; x <= 3; x++) {
                if (x >= -1 && x <= 0) a.set(x, 6, z, Blocks.RED_WOOL);
                if (x >= -1 && x <= 0 && m == 2) a.set(x, 6, z, Blocks.BLACK_WOOL);
                if (m == 0 && (x == -4 || x == 3)) {
                    for (int y = 7; y <= 11; y++)
                        a.set(x, y, z, y == 11 || y == 7 ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState() : Blocks.DARK_OAK_LOG.defaultBlockState());
                }
                if (m == 2 && (x == -4 || x == 3)) {
                    a.set(x, 8, z, trap(Blocks.DARK_OAK_TRAPDOOR, x < 0 ? Direction.EAST : Direction.WEST, false, true));
                    a.set(x, 9, z, trap(Blocks.DARK_OAK_TRAPDOOR, x < 0 ? Direction.EAST : Direction.WEST, false, true));
                }
                if (m == 4 && (x == -3 || x == 2)) {
                    a.set(x, 7, z, Blocks.CANDLE.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.CANDLES, 3)
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false));
                    if (a.get(x, 6, z) != null) a.set(x, 6, z, Blocks.DARK_OAK_PLANKS);
                }
            }
            if (m == 2) {
                a.set(-2, 7, z, Blocks.BLACK_CARPET);
                a.set(1, 7, z, Blocks.RED_CARPET);
                a.set(-1, 11, z, Blocks.CHAIN);
                a.set(-1, 10, z, lantern(Blocks.SOUL_LANTERN, true));
            }
        }
        a.trigger(-4, 7, -13, 3, 7, -11, 0, 0, 10);
        a.pulseLight(0, 9, -5, 3, 5);
        a.pulseLight(0, 9, 0, 3, 5);
        Kit.soulLantern(a, 2, 7, -10, false);
    }

    // ------------------------------------------------------------------ basement (NEW — wet walls, chains, symbols)

    private static void basement(Arena a) {
        Random r = a.rnd;
        int BY = -10;

        // Shell
        a.fill(-18, BY, -12, 18, BY, 12, BASEMENT);
        a.walls(-18, BY + 1, -12, 18, BY + 6, 12, BASEMENT);
        a.clearBox(-17, BY + 1, -11, 17, BY + 5, 11);
        a.fill(-18, BY + 7, -12, 18, BY + 7, 12, Pal.of(Blocks.DEEPSLATE_TILES, 3, Blocks.CRACKED_DEEPSLATE_TILES, 1));

        // Stairs down from kitchen area
        for (int i = 0; i < 7; i++) {
            int z = -4 + i;
            for (int x = -17; x <= -16; x++) {
                a.set(x, BY + 7 - i, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, false));
                for (int y = BY + 1; y < BY + 7 - i; y++) a.set(x, y, z, Blocks.DEEPSLATE_BRICKS);
            }
        }

        // Wet floor — mud and water cauldrons
        for (int x = -16; x <= 16; x++)
            for (int z = -10; z <= 10; z++) {
                if (r.nextInt(12) == 0) a.set(x, BY + 1, z, Blocks.WATER_CAULDRON.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LEVEL_CAULDRON, 1 + r.nextInt(3)));
                else if (r.nextInt(8) == 0) a.set(x, BY + 1, z, Blocks.MUD.defaultBlockState());
            }

        // Chains from ceiling — varied lengths
        for (int i = 0; i < 14; i++) {
            int cx = -14 + r.nextInt(28), cz = -9 + r.nextInt(18);
            int len = 2 + r.nextInt(3);
            for (int y = 0; y < len; y++) a.set(cx, BY + 6 - y, cz, Blocks.CHAIN);
            if (r.nextInt(3) == 0) a.set(cx, BY + 6 - len, cz, Blocks.SKELETON_SKULL.defaultBlockState());
        }

        // Symbols on walls — gilded blackstone and chiseled deepslate in patterns
        for (int z = -10; z <= 10; z += 4) {
            a.set(-17, BY + 3, z, Blocks.GILDED_BLACKSTONE);
            a.set(-17, BY + 4, z, Blocks.CHISELED_DEEPSLATE);
            a.set(17, BY + 3, z, Blocks.GILDED_BLACKSTONE);
            a.set(17, BY + 4, z, Blocks.CHISELED_DEEPSLATE);
        }

        // Ritual circle on floor — polished basalt ring
        a.ring(0, BY + 1, 0, 4f, 0.5f, Pal.of(Blocks.POLISHED_BASALT, 3, Blocks.BASALT, 1));
        a.disc(0, BY + 1, 0, 3f, Pal.of(Blocks.CRIMSON_NYLIUM, 1, Blocks.NETHERRACK, 2));
        Kit.blood(a, 0, BY + 1, 0, 3.5f);
        Kit.bones(a, 2, BY + 1, 1);
        Kit.bones(a, -1, BY + 1, -2);

        // Lighting — very dim, pulsing
        a.pulseLight(0, BY + 4, 0, 1, 4);
        a.pulseLight(-10, BY + 4, -6, 1, 3);
        a.pulseLight(10, BY + 4, 6, 1, 3);
        a.dyingLamp(-12, BY + 6, 0);
        a.deadLamp(12, BY + 6, 0);

        Kit.webs(a, -17, BY + 1, -11, 17, BY + 6, 11, 0.2f);
        Kit.decay(a, -17, BY + 1, -11, 17, BY + 6, 11, 0.3f, 77);
    }

    // ------------------------------------------------------------------ roof, attic

    private static void roof(Arena a) {
        Kit.roof(a, X1, Z1, X2, Z2, 13, true, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
                Pal.of(Blocks.DARK_OAK_PLANKS, 4, Blocks.SPRUCE_PLANKS, 1));
        for (int cx : new int[]{-12, 11}) {
            for (int y = 7; y <= 26; y++) {
                a.set(cx, y, -8, Blocks.BRICKS);
                a.set(cx + 1, y, -8, Blocks.BRICKS);
                a.set(cx, y, -7, Blocks.BRICKS);
                a.set(cx + 1, y, -7, Blocks.BRICKS);
            }
            a.clearBox(cx, 27, -8, cx, 27, -8);
            a.set(cx, 25, -8, Blocks.BRICKS);
        }
        Random r = a.rnd;
        for (int i = 0; i < 20; i++) {
            int x = -17 + r.nextInt(34), z = -4 + r.nextInt(9);
            if (r.nextInt(3) == 0) {
                a.setIfAir(x, 13, z, Blocks.DARK_OAK_PLANKS);
                a.setIfAir(x, 14, z, Blocks.DARK_OAK_TRAPDOOR);
            } else if (r.nextInt(2) == 0) Kit.bones(a, x, 13, z);
            else a.setIfAir(x, 13, z, Blocks.WHITE_CARPET);
        }
        for (int x = -16; x <= 16; x += 8) {
            a.set(x, 13, -1, Blocks.OAK_FENCE);
            a.set(x, 14, -1, Blocks.CARVED_PUMPKIN);
        }
        Kit.hangLantern(a, 0, 19, 0, 2, Blocks.SOUL_LANTERN);
        Kit.webs(a, X1, 13, Z1, X2, 24, Z2, 0.22f);
        Kit.decay(a, X1 - 1, 13, Z1 - 1, X2 + 1, 27, Z2 + 1, 0.23f, 31);
    }

    // ------------------------------------------------------------------ doors to the wrong room

    private static void wrongDoors(Arena a) {
        a.trigger(-7, 1, 8, -6, 3, 9, -8.5, 1, -3.5, 90f);
        a.trigger(6, 1, 8, 7, 3, 9, 9.5, 1, -3.5, 270f);
        a.trigger(-7, 7, 0, -6, 9, 1, -8.5, 7, 9.5, 90f);
    }

    // ------------------------------------------------------------------ ambient behavior (sounds + particles)

    private static void ambientBehavior(Arena a) {
        a.behaviors.add(new MansionAmbience());
    }

    /**
     * Tick-driven ambience: positional whispers, wood creaks, dust particles.
     * Uses registered FearSounds for scene-specific audio.
     */
    private static final class MansionAmbience implements Arena.Behavior {
        private int tickCounter = 0;

        @Override
        public void tick(ServerLevel level, ServerPlayer victim, BlockPos origin, int age) {
            tickCounter++;
            double dx = victim.getX() - origin.getX();
            double dy = victim.getY() - origin.getY();
            double dz = victim.getZ() - origin.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);

            // Ambient drone every ~8 seconds, positional around the player
            if (tickCounter % 160 == 0 && dist < 40) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 12,
                        2 + level.random.nextFloat() * 3,
                        (level.random.nextFloat() - 0.5) * 12);
                Fx.play(level, pos, FearSounds.AMBIENT_DRONE, 0.25F, 0.6F + level.random.nextFloat() * 0.3F);
            }

            // Whisper layer every ~12 seconds, closer
            if (tickCounter % 240 == 0 && dist < 25) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 6,
                        1 + level.random.nextFloat() * 2,
                        (level.random.nextFloat() - 0.5) * 6);
                Fx.play(level, pos, FearSounds.WHISPER_LAYER, 0.35F, 0.7F + level.random.nextFloat() * 0.4F);
            }

            // Wood creak / metal creak every ~5 seconds when inside the building
            if (tickCounter % 100 == 0 && dist < 20 && Math.abs(dy) < 15) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 8,
                        level.random.nextFloat() * 4,
                        (level.random.nextFloat() - 0.5) * 8);
                if (level.random.nextBoolean())
                    Fx.play(level, pos, FearSounds.METAL_CREAK, 0.3F, 0.5F + level.random.nextFloat() * 0.3F);
                else
                    Fx.play(level, pos, FearSounds.WIND_HOLLOW, 0.2F, 0.8F + level.random.nextFloat() * 0.3F);
            }

            // Heartbeat when in basement (y < -2 relative to origin)
            if (dy < -2 && tickCounter % 40 == 0) {
                Fx.play(level, victim.position(), FearSounds.HEARTBEAT_SLOW, 0.4F, 0.9F + level.random.nextFloat() * 0.2F);
            }

            // Dust particles — server-side spawn via fog helper (lightweight)
            if (tickCounter % 8 == 0 && dist < 30) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 10,
                        level.random.nextFloat() * 5,
                        (level.random.nextFloat() - 0.5) * 10);
                Fx.fog(level, pos, 0.3, 0.1, 2);
            }
        }
    }
}