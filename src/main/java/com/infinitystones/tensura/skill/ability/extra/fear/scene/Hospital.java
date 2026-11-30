package com.infinitystones.tensura.skill.ability.extra.fear.scene;

import com.infinitystones.tensura.skill.ability.extra.fear.mob.FearSounds;
import com.infinitystones.tensura.skill.ability.extra.fear.mob.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

import static com.infinitystones.tensura.skill.ability.extra.fear.scene.St.*;

/**
 * Derelict asylum — AAA horror atmosphere.
 * <p>
 * Design pillars (TASTE-GUIDE §3 Fear Dimension):
 * <ul>
 * <li>Palette: institutional grey-green, sickly white terracotta, rust accents; ZERO purple/neon</li>
 * <li>Lighting: failing fluorescents (dying/bad lamps), flicker patterns, cold blue-green tones</li>
 * <li>Atmosphere: low fog on floors, sparks from broken lights, distant monitor beeps, dripping</li>
 * <li>Geometry: long corridors, barred wards, padded cells, operating theatre, basement morgue</li>
 * <li>Liminal horror: familiar medical spaces made wrong — rusted beds, blood trails, empty gurneys</li>
 * </ul>
 */
public final class Hospital extends Scene {
    private static final int X1 = -36, X2 = 35, Z1 = -11, Z2 = 12;

    private static final Pal OUTER = Pal.of(
            Blocks.LIGHT_GRAY_CONCRETE, 5,
            Blocks.GRAY_CONCRETE, 3,
            Blocks.STONE_BRICKS, 2,
            Blocks.CRACKED_STONE_BRICKS, 1);
    private static final Pal WAIN = Pal.of(
            Blocks.GREEN_TERRACOTTA, 5,
            Blocks.CYAN_TERRACOTTA, 2,
            Blocks.GRAY_TERRACOTTA, 1);
    private static final Pal PLASTER = Pal.of(
            Blocks.WHITE_TERRACOTTA, 5,
            Blocks.LIGHT_GRAY_TERRACOTTA, 3,
            Blocks.CALCITE, 1);
    private static final Pal TILE = Pal.of(
            Blocks.LIGHT_GRAY_CONCRETE, 4,
            Blocks.POLISHED_ANDESITE, 3,
            Blocks.GRAY_CONCRETE, 2,
            Blocks.WHITE_CONCRETE, 1);
    private static final Pal MORGUE_FLOOR = Pal.of(
            Blocks.LIGHT_GRAY_CONCRETE, 3,
            Blocks.WHITE_CONCRETE, 3,
            Blocks.GRAY_CONCRETE, 1);

    private static final String[] NORTH = {"padded", "padded", "ward", "operating", "office", "ward", "padded", "store"};
    private static final String[] SOUTH = {"ward", "padded", "store", "lobby", "lobby", "ward", "office", "padded"};

    @Override public String id() { return "hospital"; }
    @Override public int minY() { return -10; }
    @Override public int maxY() { return 20; }

    @Override
    public void plan(Arena a, Ctx c, List<Runnable> s) {
        a.spawn(0, 1, 38);
        s.add(() -> grounds(a));
        s.add(() -> shell(a));
        s.add(() -> walls(a));
        s.add(() -> rooms(a, 1));
        s.add(() -> rooms(a, 7));
        s.add(() -> corridorProps(a, 1));
        s.add(() -> corridorProps(a, 7));
        s.add(() -> lobby(a));
        s.add(() -> stairs(a));
        s.add(() -> morgue(a));
        s.add(() -> roof(a));
        s.add(() -> ruin(a));
        s.add(() -> ambientBehavior(a));
    }

    // ------------------------------------------------------------------ site

    private static void grounds(Arena a) {
        Random r = a.rnd;
        Kit.groundFlat(a,
                Pal.of(Blocks.COARSE_DIRT, 4, Blocks.PODZOL, 3, Blocks.GRAVEL, 1, Blocks.MUD, 1),
                Pal.of(Blocks.DIRT, 3, Blocks.STONE, 1), 8);

        // Asphalt drive — cracked
        for (int z = 26; z <= 47; z++)
            for (int x = -4; x <= 4; x++)
                a.set(x, 0, z, r.nextInt(9) == 0 ? Blocks.GRAVEL.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState());

        // Car park
        for (int z = 30; z <= 42; z++)
            for (int x = 5; x <= 20; x++)
                if (r.nextInt(5) != 0)
                    a.set(x, 0, z, r.nextInt(6) == 0 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState());
        for (int z = 31; z <= 41; z += 5) a.line(6, 0, z, 6, 0, z + 3, Blocks.LIGHT_GRAY_CONCRETE);

        // Perimeter fence
        Kit.fenceLine(a, -44, -44, 44, -44, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 6, 0.04f);
        Kit.fenceLine(a, -44, -44, -44, 44, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 6, 0.04f);
        Kit.fenceLine(a, 44, -44, 44, 44, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 6, 0.04f);
        Kit.fenceLine(a, -44, 44, -5, 44, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 6, 0.04f);
        Kit.fenceLine(a, 5, 44, 44, 44, 1, 3, Blocks.IRON_BARS, Blocks.STONE_BRICKS, 6, 0.04f);

        // Gate posts
        for (int sx : new int[]{-4, 4}) {
            for (int y = 1; y <= 5; y++) a.set(sx, y, 44, Blocks.STONE_BRICKS);
            a.set(sx, 6, 44, Blocks.CHISELED_STONE_BRICKS);
        }

        // Lamp posts along the drive
        Kit.lampPost(a, -3, 1, 30, 3, Blocks.IRON_BARS);
        Kit.lampPost(a, 3, 1, 36, 3, Blocks.IRON_BARS);
        a.dyingLamp(-3, 5, 30);
        a.badLamp(3, 5, 36);

        // Overgrown hedges
        for (int i = 0; i < 12; i++) {
            int hx = -40 + r.nextInt(80), hz = 20 + r.nextInt(20);
            if (Math.abs(hx) < 6) continue;
            for (int dy = 0; dy < 2 + r.nextInt(2); dy++)
                a.setIfAir(hx, 1 + dy, hz, leaf(Blocks.OAK_LEAVES));
        }

        // Ambulance wreck (abstract)
        a.fill(12, 1, 34, 16, 2, 38, Pal.of(Blocks.WHITE_CONCRETE, 3, Blocks.LIGHT_GRAY_CONCRETE, 1));
        a.set(12, 2, 38, Blocks.RED_STAINED_GLASS);
        a.set(16, 2, 38, Blocks.RED_STAINED_GLASS);
        a.set(14, 3, 36, Blocks.IRON_TRAPDOOR);
        Kit.blood(a, 13, 1, 39, 2f);
    }

    // ------------------------------------------------------------------ shell

    private static void shell(Arena a) {
        a.walls(X1, 1, Z1, X2, 5, Z2, OUTER);
        a.walls(X1, 7, Z1, X2, 11, Z2, OUTER);
        a.fill(X1, 6, Z1, X2, 6, Z2, TILE);
        a.fill(X1, 12, Z1, X2, 12, Z2, TILE);

        // Wainscoting band at waist height
        for (int x = X1; x <= X2; x++) {
            for (int z : new int[]{Z1, Z2}) {
                a.set(x, 1, z, WAIN.pick(a.rnd));
                a.set(x, 2, z, WAIN.pick(a.rnd));
            }
        }

        // Corner pillars
        for (int cx : new int[]{X1, X2})
            for (int cz : new int[]{Z1, Z2})
                for (int y = 1; y <= 12; y++) a.set(cx, y, cz, Blocks.GRAY_CONCRETE);

        Kit.windows(a, X1, Z1, X2, Z2, 2, 3, 6, 0, 0.25f);
        Kit.windows(a, X1, Z1, X2, Z2, 8, 3, 6, 0, 0.3f);

        // Front entrance — double doors with overhang
        a.clearBox(-2, 1, Z2, 1, 3, Z2);
        for (int x = -2; x <= 1; x++) {
            a.set(x, 1, Z2, doorLower(Blocks.IRON_DOOR, Direction.SOUTH, x < 0, x >= 0));
            a.set(x, 2, Z2, doorUpper(Blocks.IRON_DOOR, Direction.SOUTH, x < 0, x >= 0));
        }
        a.fill(-3, 4, Z2, 2, 4, Z2 + 2, Pal.one(Blocks.LIGHT_GRAY_CONCRETE));
        // Red cross above entrance
        a.set(0, 5, Z2 + 1, Blocks.RED_CONCRETE);
        a.set(-1, 4, Z2 + 1, Blocks.RED_CONCRETE);
        a.set(1, 4, Z2 + 1, Blocks.RED_CONCRETE);
        a.set(0, 3, Z2 + 1, Blocks.RED_CONCRETE);
        a.pulseLight(0, 5, Z2 + 2, 3, 6);
    }

    // ------------------------------------------------------------------ interior walls

    private static void walls(Arena a) {
        // Central corridor walls
        a.fill(X1, 1, -1, X2, 5, -1, PLASTER);
        a.fill(X1, 1, 2, X2, 5, 2, PLASTER);
        a.fill(X1, 7, -1, X2, 11, -1, PLASTER);
        a.fill(X1, 7, 2, X2, 11, 2, PLASTER);

        // Room dividers — north side
        for (int i = 0; i < NORTH.length; i++) {
            int x = X1 + 2 + i * 9;
            a.fill(x, 1, Z1, x, 5, -2, PLASTER);
            a.fill(x, 7, Z1, x, 11, -2, PLASTER);
            doorway(a, x, 1, -1, Direction.NORTH, Direction.Axis.X);
        }
        // Room dividers — south side
        for (int i = 0; i < SOUTH.length; i++) {
            int x = X1 + 2 + i * 9;
            a.fill(x, 1, 3, x, 5, Z2, PLASTER);
            a.fill(x, 7, 3, x, 11, Z2, PLASTER);
            if (i != 3 && i != 4) // skip lobby opening
                doorway(a, x, 1, 2, Direction.SOUTH, Direction.Axis.X);
        }
    }

    private static void doorway(Arena a, int x, int y, int z, Direction facing, Direction.Axis along) {
        for (int w = 0; w < 2; w++) {
            int dx = along == Direction.Axis.X ? w : 0, dz = along == Direction.Axis.Z ? w : 0;
            a.carve(x + dx, y, z + dz);
            a.carve(x + dx, y + 1, z + dz);
            a.carve(x + dx, y + 2, z + dz);
        }
        if (a.rnd.nextInt(3) == 0) return; // some doors missing entirely
        boolean open = a.rnd.nextBoolean();
        a.set(x, y, z, doorLower(Blocks.IRON_DOOR, facing, open, true));
        a.set(x, y + 1, z, doorUpper(Blocks.IRON_DOOR, facing, open, true));
    }

    // ------------------------------------------------------------------ rooms

    private static void rooms(Arena a, int floorY) {
        Random r = a.rnd;
        String[] layout = floorY == 1 ? NORTH : SOUTH;
        int baseZ = floorY == 1 ? Z1 : 3;
        int endZ = floorY == 1 ? -2 : Z2;
        int depth = Math.abs(endZ - baseZ);

        for (int i = 0; i < layout.length; i++) {
            int x1 = X1 + 2 + i * 9 + 1;
            int x2 = x1 + 7;
            String type = layout[i];

            switch (type) {
                case "padded" -> paddedCell(a, x1, floorY, baseZ, x2, endZ, r);
                case "ward" -> ward(a, x1, floorY, baseZ, x2, endZ, r);
                case "operating" -> operatingTheatre(a, x1, floorY, baseZ, x2, endZ, r);
                case "office" -> office(a, x1, floorY, baseZ, x2, endZ, r);
                case "store" -> storeRoom(a, x1, floorY, baseZ, x2, endZ, r);
                default -> {} // lobby handled separately
            }
        }
    }

    private static void paddedCell(Arena a, int x1, int y, int z1, int x2, int z2, Random r) {
        // Padded walls — white wool/quartz, stained
        Pal pad = Pal.of(Blocks.WHITE_WOOL, 4, Blocks.LIGHT_GRAY_WOOL, 2, Blocks.QUARTZ_BLOCK, 1);
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++) {
                if (x == x1 || x == x2 || z == z1 || z == z2) {
                    for (int dy = 0; dy < 4; dy++) a.set(x, y + dy, z, pad.pick(r));
                }
            }
        // Floor drain
        a.set((x1 + x2) / 2, y, (z1 + z2) / 2, Blocks.CAULDRON);
        // Restraint chains on wall
        int cx = x1 + 1 + r.nextInt(Math.max(1, x2 - x1 - 2));
        a.set(cx, y + 1, z1, Blocks.CHAIN);
        a.set(cx, y + 2, z1, Blocks.CHAIN);
        a.set(cx, y + 1, z1 + 1, Blocks.IRON_BARS);
        // Blood stain
        if (r.nextInt(3) == 0) Kit.blood(a, (x1 + x2) / 2, y, (z1 + z2) / 2 + 1, 1.5f);
        // Single dying light
        a.dyingLamp((x1 + x2) / 2, y + 4, (z1 + z2) / 2);
    }

    private static void ward(Arena a, int x1, int y, int z1, int x2, int z2, Random r) {
        // Hospital beds in rows
        for (int bx = x1 + 1; bx < x2 - 1; bx += 3) {
            for (int bz = z1 + 1; bz < z2 - 1; bz += 4) {
                // Bed frame — iron bars + carpet
                a.set(bx, y, bz, Blocks.IRON_BARS);
                a.set(bx + 1, y, bz, Blocks.IRON_BARS);
                a.set(bx, y + 1, bz, r.nextBoolean() ? Blocks.WHITE_CARPET : Blocks.LIGHT_GRAY_CARPET);
                a.set(bx + 1, y + 1, bz, Blocks.WHITE_CARPET);
                // Pillow
                a.set(bx, y + 1, bz, Blocks.WHITE_CARPET);
                // Some beds have bodies
                if (r.nextInt(4) == 0) {
                    a.set(bx + 1, y + 2, bz, Blocks.SKELETON_SKULL);
                    Kit.blood(a, bx, y, bz + 1, 1f);
                }
                // IV drip stand
                if (r.nextInt(3) == 0) {
                    a.set(bx + 2, y, bz, Blocks.IRON_BARS);
                    a.set(bx + 2, y + 1, bz, Blocks.IRON_BARS);
                    a.set(bx + 2, y + 2, bz, Blocks.GLASS_PANE);
                }
            }
        }
        // Privacy curtains — glass panes
        for (int bz = z1 + 3; bz < z2 - 1; bz += 4)
            for (int bx = x1; bx <= x2; bx++)
                if (r.nextInt(4) != 0) a.setIfAir(bx, y + 2, bz, Blocks.WHITE_STAINED_GLASS_PANE);
        a.badLamp((x1 + x2) / 2, y + 4, (z1 + z2) / 2);
    }

    private static void operatingTheatre(Arena a, int x1, int y, int z1, int x2, int z2, Random r) {
        // Tiled floor
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++)
                a.set(x, y, z, TILE.pick(r));

        // Central operating table
        int cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
        for (int dx = -1; dx <= 1; dx++) {
            a.set(cx + dx, y, cz, Blocks.IRON_BARS);
            a.set(cx + dx, y + 1, cz, Blocks.SMOOTH_QUARTZ_SLAB);
        }
        // Overhead surgical lamp — chain + end rod emissive
        a.set(cx, y + 4, cz, Blocks.CHAIN);
        a.set(cx, y + 3, cz, Blocks.END_ROD);
        a.pulseLight(cx, y + 3, cz, 4, 7);

        // Instrument trays
        a.set(cx - 2, y + 1, cz - 1, Blocks.IRON_TRAPDOOR);
        a.set(cx + 2, y + 1, cz + 1, Blocks.IRON_TRAPDOOR);
        // Scattered instruments — iron nuggets as carpet
        for (int i = 0; i < 5; i++)
            a.setIfAir(cx - 2 + r.nextInt(5), y + 1, cz - 1 + r.nextInt(3), Blocks.LIGHT_GRAY_CARPET);

        // Blood pool under table
        Kit.blood(a, cx, y, cz, 2.5f);
        Kit.bloodTrail(a, cx, cz, cx + 3, cz + 4, y);

        // Observation gallery window
        for (int x = x1 + 1; x < x2; x++)
            a.set(x, y + 3, z1, Blocks.GLASS_PANE);

        a.dyingLamp(cx, y + 4, cz - 2);
        a.badLamp(cx, y + 4, cz + 2);
    }

    private static void office(Arena a, int x1, int y, int z1, int x2, int z2, Random r) {
        Kit.table(a, x1 + 1, y, (z1 + z2) / 2, 3, Direction.Axis.X, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE);
        Kit.chair(a, x1 + 2, y, (z1 + z2) / 2 + 1, Direction.NORTH, Blocks.SPRUCE_STAIRS);
        // Filing cabinets
        for (int z = z1 + 1; z < z2; z += 2)
            if (r.nextInt(3) != 0) a.set(x2 - 1, y, z, Blocks.IRON_BLOCK);
        // Papers scattered
        for (int i = 0; i < 6; i++)
            a.setIfAir(x1 + 1 + r.nextInt(x2 - x1 - 2), y + 1, z1 + 1 + r.nextInt(z2 - z1 - 2),
                    Blocks.WHITE_CARPET);
        a.set(x1 + 2, y + 1, (z1 + z2) / 2, candle(Blocks.CANDLE, 2, true));
        a.flick(x1 + 2, y + 1, (z1 + z2) / 2, Arena.FLICK_GUST, 2, 0);
        Kit.bones(a, x2 - 2, y, z1 + 1);
        a.deadLamp((x1 + x2) / 2, y + 4, (z1 + z2) / 2);
    }

    private static void storeRoom(Arena a, int x1, int y, int z1, int x2, int z2, Random r) {
        // Shelving with supplies
        for (int x = x1; x <= x2; x += 2)
            Kit.shelf(a, x, y, z1 + 1, 3);
        // Crates and barrels
        for (int i = 0; i < 5; i++)
            a.setIfAir(x1 + 1 + r.nextInt(x2 - x1 - 2), y, z1 + 2 + r.nextInt(z2 - z1 - 3),
                    r.nextBoolean() ? Blocks.BARREL : Blocks.SMOKER);
        // Spilled chemicals — green carpet
        for (int i = 0; i < 4; i++)
            a.setIfAir(x1 + r.nextInt(x2 - x1), y, z1 + r.nextInt(z2 - z1), Blocks.LIME_CARPET);
        a.deadLamp((x1 + x2) / 2, y + 4, (z1 + z2) / 2);
    }

    // ------------------------------------------------------------------ corridor props

    private static void corridorProps(Arena a, int y) {
        Random r = a.rnd;
        // Fluorescent lights — mix of states
        for (int x = X1 + 3; x < X2 - 2; x += 5) {
            int m = r.nextInt(10);
            if (m < 4) a.deadLamp(x, y + 4, 0);
            else if (m < 7) a.badLamp(x, y + 4, 0);
            else a.dyingLamp(x, y + 4, 0);
        }

        // Gurneys along corridor
        for (int i = 0; i < 8; i++) {
            int x = X1 + 5 + r.nextInt(X2 - X1 - 10);
            int z = r.nextBoolean() ? -1 : 2;
            if (a.solid(x, y, z) || a.solid(x + 1, y, z)) continue;
            a.set(x, y, z, Blocks.IRON_BARS);
            a.set(x + 1, y, z, Blocks.IRON_BARS);
            a.set(x, y + 1, z, Blocks.WHITE_CARPET);
            a.set(x + 1, y + 1, z, r.nextInt(3) == 0 ? Blocks.RED_CARPET : Blocks.WHITE_CARPET);
            if (r.nextInt(4) == 0) a.set(x + 1, y + 2, z, Blocks.SKELETON_SKULL);
        }

        // Wheelchair
        int wx = X1 + 28;
        if (a.air(wx, y, 1)) {
            a.set(wx, y, 1, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, false));
            a.set(wx + 1, y, 1, Blocks.IRON_TRAPDOOR);
        }

        // Blood trails
        for (int i = 0; i < 6; i++)
            Kit.blood(a, X1 + 4 + r.nextInt(X2 - X1 - 8), y, r.nextInt(4) - 1, 1f + r.nextFloat());
        Kit.bloodTrail(a, X1 + 8, 1, X1 + 24, 0, y);

        // Exit sign — faint green glow at far end
        a.set(X2 - 1, y + 3, 0, Blocks.LIME_STAINED_GLASS);
        a.pulseLight(X2 - 2, y + 3, 0, 2, 5);

        Kit.webs(a, X1, y, Z1, X2, y + 4, Z2, 0.08f);
    }

    // ------------------------------------------------------------------ lobby

    private static void lobby(Arena a) {
        Random r = a.rnd;
        // Reception hall
        a.walls(-9, 1, 12, 9, 11, 26, OUTER);
        a.clearBox(-8, 1, 13, 8, 11, 25);
        a.fill(-9, 12, 12, 9, 12, 26, Pal.of(Blocks.GRAY_CONCRETE, 3, Blocks.STONE, 1));
        a.clearBox(-3, 1, 12, 3, 4, 12);
        a.fill(-8, 0, 13, 8, 0, 25, TILE);

        // Checkerboard floor detail
        for (int x = -8; x <= 8; x++)
            for (int z = 13; z <= 25; z++)
                if (((x + z) & 1) == 0 && r.nextInt(3) != 0) a.set(x, 0, z, Blocks.POLISHED_DIORITE);

        // Entrance doors
        a.clearBox(-1, 1, 26, 0, 3, 26);
        for (int x = -1; x <= 0; x++) {
            a.set(x, 1, 26, doorLower(Blocks.IRON_DOOR, Direction.SOUTH, x == -1, x == 0));
            a.set(x, 2, 26, doorUpper(Blocks.IRON_DOOR, Direction.SOUTH, x == -1, x == 0));
        }

        // Red cross on facade
        for (int dy = 0; dy < 5; dy++) a.set(0, 6 + dy, 27, Blocks.RED_STAINED_GLASS);
        for (int dx = -2; dx <= 2; dx++) a.set(dx, 8, 27, Blocks.RED_STAINED_GLASS);
        a.pulseLight(0, 8, 28, 3, 6);

        // Reception desk
        for (int x = -5; x <= 3; x++) {
            a.set(x, 1, 17, Blocks.SMOOTH_QUARTZ);
            a.set(x, 2, 17, slab(Blocks.QUARTZ_SLAB, false));
        }
        for (int z = 14; z <= 17; z++) a.set(4, 1, z, Blocks.SMOOTH_QUARTZ);

        a.set(-2, 3, 17, candle(Blocks.WHITE_CANDLE, 3, true));
        a.flick(-2, 3, 17, Arena.FLICK_GUST, 3, 0);

        // Waiting benches
        for (int row = 0; row < 3; row++) {
            Kit.pew(a, -7, 1, 20 + row * 2, 5, Direction.Axis.X, Direction.NORTH, Blocks.SPRUCE_STAIRS, 0.3f);
            Kit.pew(a, 2, 1, 20 + row * 2, 6, Direction.Axis.X, Direction.NORTH, Blocks.SPRUCE_STAIRS, 0.3f);
        }

        // Debris
        for (int i = 0; i < 10; i++)
            a.setIfAir(-7 + r.nextInt(15), 1, 14 + r.nextInt(11),
                    r.nextBoolean() ? Blocks.LIGHT_GRAY_CARPET : Blocks.COBBLED_DEEPSLATE);

        Kit.blood(a, 0, 1, 20, 3f);
        Kit.bloodTrail(a, 0, 20, 0, 4, 1);
        Kit.bones(a, 1, 1, 19);
        Kit.hangLantern(a, -5, 11, 20, 4, Blocks.SOUL_LANTERN);
        a.badLamp(4, 11, 21);
        a.dyingLamp(-4, 11, 14);
        a.pulseLight(0, 4, 17, 2, 5);
        Kit.webs(a, -8, 1, 13, 8, 5, 25, 0.15f);
        Kit.decay(a, -9, 7, 26, 9, 11, 26, 0.25f, 3);
    }

    // ------------------------------------------------------------------ stairs

    private static void stairs(Arena a) {
        a.clearBox(27, 6, -1, 32, 6, 2);
        for (int i = 0; i < 6; i++) {
            for (int z = -1; z <= 2; z++) {
                a.set(26 + i, 1 + i, z, stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.WEST, false));
                for (int y = 1; y < 1 + i; y++) a.set(26 + i, y, z, Blocks.POLISHED_ANDESITE);
            }
        }
        a.set(-9, 1, -1, Blocks.IRON_BARS);
        a.set(-9, 1, 2, Blocks.IRON_BARS);
    }

    // ------------------------------------------------------------------ morgue

    private static void morgue(Arena a) {
        Random r = a.rnd;
        int MY = -8;

        // Shell
        a.fill(-35, MY, -13, -8, MY + 6, 13, MORGUE_FLOOR);
        a.clearBox(-34, MY + 1, -12, -9, MY + 5, 12);
        a.fill(-34, MY, -12, -10, MY, 12, MORGUE_FLOOR);

        // Stairs down
        for (int i = 0; i < 7; i++)
            for (int z = 0; z <= 1; z++) {
                a.set(-9 - i, MY + 7 - i, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, false));
                for (int y = MY + 1; y < MY + 7 - i; y++) a.set(-9 - i, y, z, Blocks.STONE_BRICKS);
            }

        // Drawer wall — metal slabs stacked
        for (int z = -11; z <= 11; z += 2)
            for (int row = 0; row < 3; row++) {
                int dy = MY + 1 + row * 2;
                a.set(-34, dy, z, trap(Blocks.IRON_TRAPDOOR, Direction.EAST, false, true));
                a.set(-34, dy + 1, z, trap(Blocks.IRON_TRAPDOOR, Direction.EAST, false, true));
            }

        // Steel autopsy tables with covered bodies
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 2; j++) {
                int tx = -28 + j * 8, tz = -8 + i * 8;
                for (int k = 0; k < 3; k++) {
                    a.set(tx + k, MY + 1, tz, Blocks.IRON_BARS);
                    a.set(tx + k, MY + 2, tz, slab(Blocks.SMOOTH_QUARTZ_SLAB, true));
                }
                if (r.nextInt(3) != 0) {
                    a.set(tx + 1, MY + 3, tz, Blocks.WHITE_CARPET);
                    a.set(tx + 2, MY + 3, tz, r.nextBoolean() ? Blocks.RED_CARPET : Blocks.WHITE_CARPET);
                    a.set(tx, MY + 3, tz, Blocks.SKELETON_SKULL);
                }
                Kit.blood(a, tx + 1, MY + 1, tz + 1, 1.5f);
                a.set(tx + 1, MY + 5, tz, Blocks.CHAIN);
            }

        // Lighting — very cold, sparse
        for (int z = -9; z <= 9; z += 6) {
            a.badLamp(-31, MY + 5, z);
            a.dyingLamp(-25, MY + 5, z);
            a.deadLamp(-19, MY + 5, z);
        }
        a.pulseLight(-22, MY + 3, 0, 1, 4);

        Kit.bloodTrail(a, -30, 11, -16, 0, MY + 1);
        Kit.bones(a, -18, MY + 1, 8);
        Kit.webs(a, -34, MY + 1, -12, -10, MY + 5, 12, 0.1f);
    }

    // ------------------------------------------------------------------ roof

    private static void roof(Arena a) {
        Random r = a.rnd;
        // Water tank
        a.fill(-22, 14, -8, -18, 14, -4, Blocks.STONE_BRICKS);
        for (int x : new int[]{-22, -18})
            for (int z : new int[]{-8, -4})
                for (int y = 14; y <= 16; y++) a.set(x, y, z, Blocks.OAK_FENCE);
        a.fill(-23, 17, -9, -17, 17, -3, Pal.of(Blocks.SPRUCE_PLANKS, 3, Blocks.DARK_OAK_PLANKS, 1));
        a.fill(-22, 18, -8, -18, 19, -4, Blocks.SPRUCE_PLANKS);
        a.clearBox(-21, 18, -7, -19, 19, -5);

        // Chimney
        for (int y = 14; y <= 24; y++) {
            a.set(20, y, -6, Blocks.BRICKS);
            a.set(21, y, -6, Blocks.BRICKS);
        }

        Kit.decay(a, X1, 14, Z1, X2, 24, Z2, 0.2f, 7);
        for (int i = 0; i < 15; i++) Kit.bones(a, X1 + r.nextInt(70), 13, Z1 + 1 + r.nextInt(21));
    }

    private static void ruin(Arena a) {
        Kit.decay(a, X1, 1, Z1, X2, 12, Z2, 0.18f, 41);
        Kit.age(a, X1, 1, Z1, X2, 13, Z2, Blocks.STONE_BRICKS,
                Pal.of(Blocks.CRACKED_STONE_BRICKS, 1, Blocks.MOSSY_STONE_BRICKS, 1), 0.25f);
        Kit.webs(a, X1, 1, Z1, X2, 12, Z2, 0.08f);
    }

    // ------------------------------------------------------------------ ambient behavior

    private static void ambientBehavior(Arena a) {
        a.behaviors.add(new HospitalAmbience());
    }

    private static final class HospitalAmbience implements Arena.Behavior {
        private int tickCounter = 0;

        @Override
        public void tick(ServerLevel level, ServerPlayer victim, BlockPos origin, int age) {
            tickCounter++;
            double dx = victim.getX() - origin.getX();
            double dy = victim.getY() - origin.getY();
            double dz = victim.getZ() - origin.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);

            // Ambient drone — constant low hum of the building
            if (tickCounter % 180 == 0 && dist < 40) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 14,
                        3 + level.random.nextFloat() * 2,
                        (level.random.nextFloat() - 0.5) * 14);
                Fx.play(level, pos, FearSounds.AMBIENT_DRONE, 0.2F, 0.5F + level.random.nextFloat() * 0.2F);
            }

            // Metal creak — pipes and gurneys
            if (tickCounter % 120 == 0 && dist < 25) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 10,
                        level.random.nextFloat() * 4,
                        (level.random.nextFloat() - 0.5) * 10);
                Fx.play(level, pos, FearSounds.METAL_CREAK, 0.3F, 0.6F + level.random.nextFloat() * 0.3F);
            }

            // Glass tinkle — broken fluorescent tubes
            if (tickCounter % 200 == 0 && dist < 20) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 8,
                        4 + level.random.nextFloat(),
                        (level.random.nextFloat() - 0.5) * 8);
                Fx.play(level, pos, FearSounds.GLASS_TINKLE, 0.25F, 0.8F + level.random.nextFloat() * 0.4F);
            }

            // Heartbeat in morgue (below ground level)
            if (dy < -2 && tickCounter % 50 == 0) {
                Fx.play(level, victim.position(), FearSounds.HEARTBEAT_SLOW, 0.35F, 0.85F + level.random.nextFloat() * 0.2F);
            }

            // Whisper layer in padded cells area
            if (tickCounter % 260 == 0 && dist < 18) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 5,
                        1 + level.random.nextFloat(),
                        (level.random.nextFloat() - 0.5) * 5);
                Fx.play(level, pos, FearSounds.WHISPER_LAYER, 0.3F, 0.6F + level.random.nextFloat() * 0.3F);
            }

            // Low fog particles on floor
            if (tickCounter % 10 == 0 && dist < 25) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 8,
                        0.2,
                        (level.random.nextFloat() - 0.5) * 8);
                Fx.fog(level, pos, 0.4, 0.15, 3);
            }
        }
    }
}