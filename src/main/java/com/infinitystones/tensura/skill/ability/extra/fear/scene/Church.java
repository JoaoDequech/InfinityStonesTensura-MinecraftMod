package com.infinitystones.tensura.skill.ability.extra.fear.scene;

import com.infinitystones.tensura.skill.ability.extra.fear.mob.FearSounds;
import com.infinitystones.tensura.skill.ability.extra.fear.mob.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

import static com.infinitystones.tensura.skill.ability.extra.fear.scene.St.*;

/**
 * Desecrated cathedral — AAA horror atmosphere.
 * <p>
 * Design pillars (TASTE-GUIDE §3 Fear Dimension):
 * <ul>
 * <li>Palette: cold stone greys, aged wood browns, amber candlelight; ZERO purple/neon</li>
 * <li>Lighting: broken stained glass filtering coloured light, flickering candles, soul lanterns</li>
 * <li>Atmosphere: floating ash, incense haze, distant organ drones, grave bell tolls</li>
 * <li>Geometry: soaring nave, ribbed vaults, collapsed apse, spiral bell tower, underground crypt</li>
 * <li>Liminal horror: sacred space violated — overturned pews, cracked altar, open graves below</li>
 * </ul>
 */
public final class Church extends Scene {
    private static final int NAVE_W = 9, NAVE_L = 28;

    // Cold stone palette — no purple, no neon
    private static final Pal STONE = Pal.of(
            Blocks.STONE_BRICKS, 5,
            Blocks.CRACKED_STONE_BRICKS, 4,
            Blocks.MOSSY_STONE_BRICKS, 3,
            Blocks.COBBLESTONE, 2);
    private static final Pal INNER = Pal.of(
            Blocks.STONE_BRICKS, 4,
            Blocks.POLISHED_ANDESITE, 3,
            Blocks.LIGHT_GRAY_TERRACOTTA, 2,
            Blocks.CALCITE, 1);
    private static final Pal WOOD = Pal.of(
            Blocks.DARK_OAK_PLANKS, 5,
            Blocks.SPRUCE_PLANKS, 3,
            Blocks.STRIPPED_DARK_OAK_LOG, 1);
    private static final Pal CRYPT = Pal.of(
            Blocks.DEEPSLATE_BRICKS, 4,
            Blocks.CRACKED_DEEPSLATE_BRICKS, 3,
            Blocks.MOSSY_COBBLESTONE, 2,
            Blocks.COBBLED_DEEPSLATE, 1);

    @Override public String id() { return "church"; }
    @Override public int minY() { return -10; }
    @Override public int maxY() { return 32; }

    @Override
    public void plan(Arena a, Ctx c, List<Runnable> s) {
        a.spawn(0, 1, 24);
        s.add(() -> grounds(a));
        s.add(() -> shell(a));
        s.add(() -> nave(a));
        s.add(() -> apse(a));
        s.add(() -> tower(a));
        s.add(() -> crypt(a));
        s.add(() -> cemetery(a));
        s.add(() -> ruin(a));
        s.add(() -> ambientBehavior(a));
    }

    // ------------------------------------------------------------------ grounds

    private static void grounds(Arena a) {
        Random r = a.rnd;
        Kit.groundFlat(a,
                Pal.of(Blocks.PODZOL, 4, Blocks.COARSE_DIRT, 3, Blocks.GRAVEL, 2, Blocks.MOSS_BLOCK, 1),
                Pal.of(Blocks.DIRT, 3, Blocks.STONE, 1), 6);

        // Stone path to entrance — worn and irregular
        for (int z = 16; z <= 40; z++) {
            int wobble = (int) (Math.sin(z * 0.25) * 1.2);
            for (int x = -1 + wobble; x <= 1 + wobble; x++)
                if (r.nextInt(6) != 0)
                    a.set(x, 0, z, Pal.of(Blocks.STONE_BRICKS, 3, Blocks.CRACKED_STONE_BRICKS, 3,
                            Blocks.COBBLESTONE, 2).pick(r));
        }

        // Low stone wall around churchyard
        Kit.fenceLine(a, -30, -28, 30, -28, 1, 2, Blocks.COBBLESTONE_WALL, Blocks.STONE_BRICKS, 7, 0.06f);
        Kit.fenceLine(a, -30, -28, -30, 28, 1, 2, Blocks.COBBLESTONE_WALL, Blocks.STONE_BRICKS, 7, 0.06f);
        Kit.fenceLine(a, 30, -28, 30, 28, 1, 2, Blocks.COBBLESTONE_WALL, Blocks.STONE_BRICKS, 7, 0.06f);
        Kit.fenceLine(a, -30, 28, -4, 28, 1, 2, Blocks.COBBLESTONE_WALL, Blocks.STONE_BRICKS, 7, 0.06f);
        Kit.fenceLine(a, 4, 28, 30, 28, 1, 2, Blocks.COBBLESTONE_WALL, Blocks.STONE_BRICKS, 7, 0.06f);

        // Gate pillars with iron fence gate
        for (int sx : new int[]{-3, 3}) {
            for (int y = 1; y <= 4; y++) a.set(sx, y, 28, Blocks.STONE_BRICKS);
            a.set(sx, 5, 28, Blocks.CHISELED_STONE_BRICKS);
        }
        a.line(-2, 1, 28, -2, 3, 28, Blocks.IRON_BARS);
        a.line(2, 1, 28, 2, 3, 28, Blocks.IRON_BARS);

        // Dead trees scattered
        for (int i = 0; i < 14; i++) {
            int x = r.nextInt(56) - 28, z = r.nextInt(52) - 26;
            if (Math.abs(x) < 12 && z > -20 && z < 20) continue;
            Kit.deadTree(a, x, 1, z, 5 + r.nextInt(6), Blocks.DARK_OAK_LOG);
        }

        // Lamp posts along path
        Kit.lampPost(a, -3, 1, 22, 3, Blocks.COBBLESTONE_WALL);
        Kit.lampPost(a, 3, 1, 30, 3, Blocks.COBBLESTONE_WALL);
        a.dyingLamp(-3, 5, 22);
        a.badLamp(3, 5, 30);
    }

    // ------------------------------------------------------------------ shell

    private static void shell(Arena a) {
        // Main walls — tall nave
        a.walls(-NAVE_W, 1, -NAVE_L, NAVE_W, 14, NAVE_L, STONE);

        // Corner buttresses
        for (int cx : new int[]{-NAVE_W, NAVE_W})
            for (int cz : new int[]{-NAVE_L, NAVE_L})
                for (int y = 1; y <= 16; y++) a.set(cx + (cx < 0 ? -1 : 1), y, cz, Blocks.STONE_BRICKS);

        // Side buttresses every 7 blocks
        for (int z = -NAVE_L + 7; z < NAVE_L; z += 7) {
            for (int y = 1; y <= 12; y++) {
                a.set(-NAVE_W - 1, y, z, Blocks.STONE_BRICKS);
                a.set(NAVE_W + 1, y, z, Blocks.STONE_BRICKS);
            }
            // Buttress cap
            a.set(-NAVE_W - 1, 13, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, false));
            a.set(NAVE_W + 1, 13, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, false));
        }

        // Floor
        a.fill(-NAVE_W + 1, 0, -NAVE_L + 1, NAVE_W - 1, 0, NAVE_L - 1,
                Pal.of(Blocks.POLISHED_ANDESITE, 4, Blocks.STONE_BRICKS, 3, Blocks.CRACKED_STONE_BRICKS, 2));

        // Ceiling / vault ribs
        for (int z = -NAVE_L + 1; z < NAVE_L; z += 4) {
            for (int x = -NAVE_W + 1; x < NAVE_W; x++) {
                a.set(x, 14, z, WOOD.pick(a.rnd));
            }
            // Rib arch hint — raised centre
            for (int x = -2; x <= 2; x++) a.set(x, 15, z, Blocks.DARK_OAK_SLAB);
        }
        a.fill(-NAVE_W + 1, 14, -NAVE_L + 1, NAVE_W - 1, 14, NAVE_L - 1, WOOD);

        // Front doors
        a.clearBox(-2, 1, NAVE_L, 1, 4, NAVE_L);
        for (int x = -2; x <= 1; x++) {
            a.set(x, 1, NAVE_L, doorLower(Blocks.DARK_OAK_DOOR, Direction.SOUTH, x < 0, x >= 0));
            a.set(x, 2, NAVE_L, doorUpper(Blocks.DARK_OAK_DOOR, Direction.SOUTH, x < 0, x >= 0));
        }
        // Arch above door
        for (int x = -2; x <= 1; x++) a.set(x, 5, NAVE_L, Blocks.STONE_BRICK_SLAB);
        for (int x = -3; x <= 2; x++) a.set(x, 6, NAVE_L, Blocks.STONE_BRICKS);

        // Rose window above entrance — circular stained glass
        a.set(0, 10, NAVE_L, Blocks.RED_STAINED_GLASS);
        a.set(-1, 10, NAVE_L, Blocks.YELLOW_STAINED_GLASS);
        a.set(1, 10, NAVE_L, Blocks.ORANGE_STAINED_GLASS);
        a.set(0, 11, NAVE_L, Blocks.ORANGE_STAINED_GLASS_PANE);
        a.set(0, 9, NAVE_L, Blocks.ORANGE_STAINED_GLASS_PANE);
        a.pulseLight(0, 10, NAVE_L + 1, 3, 6);

        // Side windows — stained glass, some broken
        Random r = a.rnd;
        for (int z = -NAVE_L + 4; z < NAVE_L; z += 6) {
            for (int side : new int[]{-NAVE_W, NAVE_W}) {
                Direction face = side < 0 ? Direction.WEST : Direction.EAST;
                boolean broken = r.nextInt(3) == 0;
                BlockState glass = broken ? Blocks.AIR.defaultBlockState() :
                        switch (r.nextInt(4)) {
                            case 0 -> Blocks.RED_STAINED_GLASS_PANE.defaultBlockState();
                            case 1 -> Blocks.YELLOW_STAINED_GLASS_PANE.defaultBlockState();
                            case 2 -> Blocks.BLUE_STAINED_GLASS_PANE.defaultBlockState();
                            default -> Blocks.ORANGE_STAINED_GLASS_PANE.defaultBlockState();
                        };
                // Note: glass is already a BlockState, no .defaultBlockState() needed
                for (int y = 4; y <= 9; y++) a.set(side, y, z, glass);
                // Light shaft from intact windows
                if (!broken) {
                    int lx = side < 0 ? side + 3 : side - 3;
                    a.pulseLight(lx, 5, z, 2, 4);
                }
            }
        }
    }

    // ------------------------------------------------------------------ nave

    private static void nave(Arena a) {
        Random r = a.rnd;

        // Central aisle carpet — faded red runner
        for (int z = -NAVE_L + 2; z < NAVE_L - 1; z++) {
            a.set(0, 0, z, r.nextInt(8) == 0 ? Blocks.AIR.defaultBlockState() : Blocks.RED_CARPET.defaultBlockState());
            if (r.nextInt(12) == 0) a.set(0, 0, z, Blocks.BROWN_CARPET); // stained section
        }

        // Pews in rows — some overturned, some broken
        for (int z = -NAVE_L + 4; z < NAVE_L - 6; z += 3) {
            for (int side : new int[]{-1, 1}) {
                int px = side * 3;
                boolean overturned = r.nextInt(6) == 0;
                boolean broken = r.nextInt(5) == 0;
                if (overturned) {
                    // Overturned pew — stairs on side
                    a.set(px, 1, z, stair(Blocks.DARK_OAK_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, true));
                    a.set(px + side, 1, z, Blocks.DARK_OAK_SLAB);
                } else if (!broken) {
                    Kit.pew(a, px - 1, 1, z, 3, Direction.Axis.X,
                            side < 0 ? Direction.EAST : Direction.WEST, Blocks.DARK_OAK_STAIRS, 0.15f);
                }
                // Missing pew
            }
        }

        // Pillar columns along nave
        for (int z = -NAVE_L + 5; z < NAVE_L - 4; z += 7) {
            for (int side : new int[]{-NAVE_W + 2, NAVE_W - 2}) {
                for (int y = 1; y <= 13; y++) a.set(side, y, z, Blocks.POLISHED_ANDESITE);
                a.set(side, 14, z, Blocks.CHISELED_STONE_BRICKS);
                // Candle sconce on alternating pillars
                if ((z / 7) % 2 == 0) {
                    int cx = side < 0 ? side + 1 : side - 1;
                    a.candle(cx, 6, z, 2, Blocks.CANDLE);
                    a.flick(cx, 6, z, Arena.FLICK_GUST, 2, 0);
                }
            }
        }

        // Fallen chandelier in the nave centre
        Kit.chandelier(a, 0, 14, -5, 6, 2);
        a.set(0, 1, -5, Blocks.IRON_BARS);
        a.set(1, 1, -5, candle(Blocks.CANDLE, 1, false));
        Kit.blood(a, 0, 1, -4, 2f);

        // Scattered debris — hymn books, candle stubs
        for (int i = 0; i < 12; i++) {
            int dx = -6 + r.nextInt(12), dz = -NAVE_L + 3 + r.nextInt(NAVE_L * 2 - 6);
            if (a.air(dx, 1, dz))
                a.set(dx, 1, dz, r.nextBoolean() ? Blocks.BOOKSHELF.defaultBlockState() : Blocks.WHITE_CARPET.defaultBlockState());
        }

        Kit.webs(a, -NAVE_W + 1, 8, -NAVE_L + 1, NAVE_W - 1, 14, NAVE_L - 1, 0.15f);
    }

    // ------------------------------------------------------------------ apse / altar

    private static void apse(Arena a) {
        Random r = a.rnd;

        // Raised platform
        a.fill(-NAVE_W + 1, 1, -NAVE_L + 1, NAVE_W - 1, 1, -NAVE_L + 5, Pal.one(Blocks.POLISHED_ANDESITE));
        a.fill(-NAVE_W + 1, 0, -NAVE_L + 1, NAVE_W - 1, 0, -NAVE_L + 5, STONE);

        // Steps up
        for (int x = -3; x <= 2; x++) a.set(x, 0, -NAVE_L + 6, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, false));

        // Altar — cracked and desecrated
        a.fill(-2, 2, -NAVE_L + 2, 1, 2, -NAVE_L + 3, Blocks.POLISHED_BLACKSTONE);
        a.fill(-2, 3, -NAVE_L + 2, 1, 3, -NAVE_L + 3, slab(Blocks.POLISHED_BLACKSTONE_SLAB, false));
        // Crack — air gap in altar
        a.set(0, 2, -NAVE_L + 2, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
        // Blood on altar
        Kit.blood(a, 0, 3, -NAVE_L + 2, 2f);

        // Candelabra around altar
        for (int x : new int[]{-4, 3}) {
            for (int y = 2; y <= 4; y++) a.set(x, y, -NAVE_L + 3, Blocks.IRON_BARS);
            a.candle(x, 5, -NAVE_L + 3, 3, Blocks.CANDLE);
            a.flick(x, 5, -NAVE_L + 3, Arena.FLICK_GUST, 3, 0);
        }

        // Cross above altar — inverted (horror detail)
        for (int y = 6; y <= 11; y++) a.set(0, y, -NAVE_L + 1, Blocks.DARK_OAK_FENCE);
        for (int x = -2; x <= 2; x++) a.set(x, 8, -NAVE_L + 1, Blocks.DARK_OAK_FENCE);

        // Skulls flanking altar
        Kit.skull(a, -3, 2, -NAVE_L + 2, Blocks.SKELETON_SKULL);
        Kit.skull(a, 2, 2, -NAVE_L + 2, Blocks.WITHER_SKELETON_SKULL);
        Kit.bones(a, 3, 2, -NAVE_L + 3);

        // Apse glow — warm amber from candles
        a.pulseLight(0, 5, -NAVE_L + 3, 3, 6);
        a.pulseLight(-3, 4, -NAVE_L + 3, 2, 4);
        a.pulseLight(3, 4, -NAVE_L + 3, 2, 4);
    }

    // ------------------------------------------------------------------ bell tower

    private static void tower(Arena a) {
        Random r = a.rnd;
        int TX = NAVE_W + 2, TZ = NAVE_L - 6;

        // Tower base
        a.walls(TX, 1, TZ, TX + 5, 22, TZ + 5, STONE);
        a.clearBox(TX + 1, 1, TZ + 1, TX + 4, 22, TZ + 4);

        // Spiral staircase inside
        for (int y = 1; y <= 20; y++) {
            int angle = (y * 3) % 4;
            int sx = TX + 1 + (angle == 0 || angle == 3 ? 0 : 3);
            int sz = TZ + 1 + (angle == 0 || angle == 1 ? 0 : 3);
            a.set(sx, y, sz, stair(Blocks.STONE_BRICK_STAIRS,
                    switch (angle) { case 0 -> Direction.EAST; case 1 -> Direction.SOUTH;
                        case 2 -> Direction.WEST; default -> Direction.NORTH; }, false));
            // Centre column
            a.set(TX + 2, y, TZ + 2, Blocks.STONE_BRICKS);
        }

        // Bell chamber at top
        a.clearBox(TX + 1, 18, TZ + 1, TX + 4, 21, TZ + 4);
        // Openings for sound
        for (int side : new int[]{TX, TX + 5})
            for (int y = 19; y <= 21; y++) {
                a.set(side, y, TZ + 2, Blocks.AIR);
                a.set(side, y, TZ + 3, Blocks.AIR);
            }
        for (int fz : new int[]{TZ, TZ + 5})
            for (int y = 19; y <= 21; y++) {
                a.set(TX + 2, y, fz, Blocks.AIR);
                a.set(TX + 3, y, fz, Blocks.AIR);
            }

        // Cracked bell — anvil as abstract bell shape
        a.set(TX + 2, 20, TZ + 2, Blocks.ANVIL);
        a.set(TX + 3, 20, TZ + 3, Blocks.CHAIN);
        a.set(TX + 2, 21, TZ + 2, Blocks.CHAIN);

        // Tower cap
        for (int y = 22; y <= 26; y++) {
            int inset = y - 22;
            a.fill(TX + inset, y, TZ + inset, TX + 5 - inset, y, TZ + 5 - inset, STONE);
        }
        a.set(TX + 2, 27, TZ + 2, Blocks.IRON_BARS); // cross finial
        a.set(TX + 2, 28, TZ + 2, Blocks.IRON_BARS);

        // Lighting inside tower
        a.dyingLamp(TX + 2, 10, TZ + 2);
        a.pulseLight(TX + 2, 20, TZ + 2, 2, 4);

        Kit.webs(a, TX + 1, 1, TZ + 1, TX + 4, 22, TZ + 4, 0.2f);
    }

    // ------------------------------------------------------------------ crypt

    private static void crypt(Arena a) {
        Random r = a.rnd;
        int CY = -8;

        // Shell
        a.fill(-8, CY, -NAVE_L + 2, 8, CY + 6, -NAVE_L + 18, CRYPT);
        a.clearBox(-7, CY + 1, -NAVE_L + 3, 7, CY + 5, -NAVE_L + 17);
        a.fill(-7, CY, -NAVE_L + 3, 7, CY, -NAVE_L + 17,
                Pal.of(Blocks.DEEPSLATE_TILES, 3, Blocks.COBBLED_DEEPSLATE, 2, Blocks.POLISHED_DEEPSLATE, 2));

        // Stairs down from nave
        for (int i = 0; i < 7; i++) {
            int z = -NAVE_L + 17 - i;
            for (int x = 5; x <= 6; x++) {
                a.set(x, CY + 7 - i, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, false));
                for (int y = CY + 1; y < CY + 7 - i; y++) a.set(x, y, z, Blocks.DEEPSLATE_BRICKS);
            }
        }

        // Sarcophagi along both sides — lids askew
        for (int row = 0; row < 4; row++) {
            for (int sx : new int[]{-1, 1}) {
                int z = -NAVE_L + 5 + row * 3;
                int x0 = sx < 0 ? -6 : 3;
                for (int k = 0; k < 3; k++) {
                    a.set(x0 + k, CY + 1, z, Blocks.STONE_BRICKS);
                    a.set(x0 + k, CY + 2, z, k == 1 && r.nextInt(2) == 0 ? Blocks.AIR.defaultBlockState() : slab(Blocks.STONE_BRICK_SLAB, false));
                }
                a.set(x0 + (sx < 0 ? 3 : -1), CY + 1, z, stair(Blocks.STONE_BRICK_STAIRS,
                        sx < 0 ? Direction.WEST : Direction.EAST, false));
                if (r.nextInt(2) == 0) Kit.bones(a, x0 + 1, CY + 3, z);
                a.candle(x0 + (sx < 0 ? 0 : 2), CY + 3, z, 2, Blocks.CANDLE);
            }
        }

        // Iron-barred cell with prisoner remains
        a.walls(-5, CY + 1, -NAVE_L + 14, 5, CY + 4, -NAVE_L + 17, Pal.one(Blocks.IRON_BARS));
        a.clearBox(-4, CY + 1, -NAVE_L + 15, 4, CY + 4, -NAVE_L + 16);
        a.carve(0, CY + 1, -NAVE_L + 14);
        a.carve(0, CY + 2, -NAVE_L + 14);
        a.set(0, CY + 1, -NAVE_L + 14, doorLower(Blocks.IRON_DOOR, Direction.NORTH, true, true));
        a.set(0, CY + 2, -NAVE_L + 14, doorUpper(Blocks.IRON_DOOR, Direction.NORTH, true, true));
        a.set(-4, CY + 1, -NAVE_L + 16, Blocks.BONE_BLOCK);
        a.set(-4, CY + 2, -NAVE_L + 16, Blocks.SKELETON_SKULL);
        a.set(-4, CY + 3, -NAVE_L + 17, Blocks.CHAIN);
        a.set(-4, CY + 4, -NAVE_L + 17, Blocks.CHAIN);
        Kit.bones(a, 2, CY + 1, -NAVE_L + 15);
        Kit.bloodTrail(a, 5, -NAVE_L + 12, 0, -NAVE_L + 15, CY + 1);

        // Crypt lighting — soul lanterns, ghost glow
        for (int z : new int[]{-NAVE_L + 6, -NAVE_L + 10, -NAVE_L + 14})
            Kit.hangLantern(a, 0, CY + 5, z, 0, Blocks.SOUL_LANTERN);
        a.pulseLight(0, CY + 3, -NAVE_L + 8, 1, 4);
        a.pulseLight(-3, CY + 3, -NAVE_L + 14, 1, 3);

        Kit.webs(a, -7, CY + 1, -NAVE_L + 3, 7, CY + 5, -NAVE_L + 17, 0.2f);
    }

    // ------------------------------------------------------------------ cemetery

    private static void cemetery(Arena a) {
        Random r = a.rnd;

        // Graves east of the church
        for (int i = 0; i < 32; i++) {
            int x = 12 + r.nextInt(26), z = -24 + r.nextInt(44);
            Direction f = r.nextInt(4) == 0 ? Direction.EAST : Direction.WEST;
            Kit.tomb(a, x, 1, z, f, r.nextInt(4));
            if (r.nextInt(5) == 0) Kit.bones(a, x + 1, 1, z + 1);
            // Some graves dug open
            if (r.nextInt(7) == 0) {
                a.set(x + 1, 0, z, Blocks.AIR);
                a.set(x + 1, -1, z, Blocks.AIR);
                a.set(x + 2, 0, z, Blocks.AIR);
                a.set(x + 2, -1, z, Blocks.AIR);
            }
        }

        // Graves west side
        for (int i = 0; i < 16; i++) {
            int x = -38 + r.nextInt(24), z = -24 + r.nextInt(44);
            if (x > -12) continue;
            Kit.tomb(a, x, 1, z, Direction.EAST, r.nextInt(4));
        }

        Kit.lampPost(a, 11, 1, -8, 3, Blocks.COBBLESTONE_WALL);
        Kit.blood(a, 20, 1, -4, 2f);
    }

    private static void ruin(Arena a) {
        Kit.decay(a, -NAVE_W, 1, -NAVE_L, NAVE_W, 16, NAVE_L, 0.18f, 5);
        Kit.age(a, -NAVE_W, 1, -NAVE_L, NAVE_W, 16, NAVE_L, Blocks.STONE_BRICKS,
                Pal.of(Blocks.CRACKED_STONE_BRICKS, 1, Blocks.MOSSY_STONE_BRICKS, 1), 0.22f);
    }

    // ------------------------------------------------------------------ ambient behavior

    private static void ambientBehavior(Arena a) {
        a.behaviors.add(new ChurchAmbience());
    }

    private static final class ChurchAmbience implements Arena.Behavior {
        private int tickCounter = 0;

        @Override
        public void tick(ServerLevel level, ServerPlayer victim, BlockPos origin, int age) {
            tickCounter++;
            double dx = victim.getX() - origin.getX();
            double dy = victim.getY() - origin.getY();
            double dz = victim.getZ() - origin.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);

            // Ambient drone — low organ hum
            if (tickCounter % 200 == 0 && dist < 40) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 16,
                        5 + level.random.nextFloat() * 4,
                        (level.random.nextFloat() - 0.5) * 16);
                Fx.play(level, pos, FearSounds.AMBIENT_DRONE, 0.2F, 0.4F + level.random.nextFloat() * 0.2F);
            }

            // Chant — distant choir fragment
            if (tickCounter % 320 == 0 && dist < 30) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 10,
                        8 + level.random.nextFloat() * 4,
                        (level.random.nextFloat() - 0.5) * 10);
                Fx.play(level, pos, FearSounds.CHANT, 0.25F, 0.5F + level.random.nextFloat() * 0.3F);
            }

            // Wind hollow through broken windows
            if (tickCounter % 140 == 0 && dist < 25) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 12,
                        3 + level.random.nextFloat() * 5,
                        (level.random.nextFloat() - 0.5) * 12);
                Fx.play(level, pos, FearSounds.WIND_HOLLOW, 0.2F, 0.7F + level.random.nextFloat() * 0.3F);
            }

            // Heartbeat in crypt
            if (dy < -2 && tickCounter % 45 == 0) {
                Fx.play(level, victim.position(), FearSounds.HEARTBEAT_SLOW, 0.35F, 0.8F + level.random.nextFloat() * 0.2F);
            }

            // Whisper near altar area
            if (dz < -NAVE_L + 8 && tickCounter % 280 == 0) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 4,
                        2 + level.random.nextFloat(),
                        (level.random.nextFloat() - 0.5) * 4);
                Fx.play(level, pos, FearSounds.WHISPER_LAYER, 0.3F, 0.5F + level.random.nextFloat() * 0.3F);
            }

            // Ash particles — floating embers
            if (tickCounter % 6 == 0 && dist < 28) {
                Vec3 pos = victim.position().add(
                        (level.random.nextFloat() - 0.5) * 10,
                        level.random.nextFloat() * 8,
                        (level.random.nextFloat() - 0.5) * 10);
                Fx.fog(level, pos, 0.2, 0.08, 2);
            }
        }
    }
}