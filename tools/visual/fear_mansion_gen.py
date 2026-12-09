"""
Fear v2 - Mansion generator: writes data/infinity/structure/fear/mansion.nbt, loaded by scene/Mansion2.java into the
96 x 96 scene arena (arena x/z -48..47, y -12..36; the ground surface is arena y = 0).

The Ashgrove manor, a rotting Victorian house on a dead estate:
  - yard: wrought-iron fence with a broken gate (south), crooked path, dry fountain, family graveyard (east),
    dead hedge maze stubs and a greenhouse skeleton (west), dead trees, the woods pressing in beyond the fence;
  - ground floor: double-height foyer with a grand staircase, parlour with fireplace, dining room with a laid table,
    library with tall shelves, kitchen, back hall with the cellar stairs;
  - first floor: balcony over the foyer, master bedroom, nursery, guest room, study;
  - cellar: wine racks, a boiler and the old ritual circle;
  - FIVE SEALS (unlit candles on chiseled blackstone pedestals: library, kitchen, nursery, master bedroom, cellar).
    Every decorative candle is lit, so the scene finds the seals by "candle, lit=false".
Lighting is cinematic: lit candles and lanterns inside, soul light in the cellar, moonlight through the windows.

Run:  python -I tools/visual/fear_mansion_gen.py [preview.png]
"""
import gzip
import os
import struct
import sys

N, HALF, MINY, MAXY = 96, 48, -12, 36
H = MAXY - MINY + 1
blocks = {}


def put(x, y, z, name, **props):
    """Arena coordinates."""
    if -HALF <= x < HALF and -HALF <= z < HALF and MINY <= y <= MAXY:
        blocks[(x + HALF, y - MINY, z + HALF)] = ("minecraft:" + name, {k: str(v).lower() for k, v in props.items()})


def get(x, y, z):
    b = blocks.get((x + HALF, y - MINY, z + HALF))
    return b[0][10:] if b else None


def box(x1, y1, z1, x2, y2, z2, name, **p):
    for x in range(min(x1, x2), max(x1, x2) + 1):
        for y in range(min(y1, y2), max(y1, y2) + 1):
            for z in range(min(z1, z2), max(z1, z2) + 1):
                put(x, y, z, name, **p)


def h(*a):
    v = 2166136261
    for n in a:
        v = ((v ^ (n & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    v ^= v >> 13
    v = (v * 0x5bd1e995) & 0xFFFFFFFF
    v ^= v >> 15
    return v / 2**32


def pick(seed, *opts):
    """opts: name, weight, name, weight..."""
    tot = sum(opts[1::2]); r = seed * tot
    for i in range(0, len(opts), 2):
        r -= opts[i + 1]
        if r <= 0:
            return opts[i]
    return opts[-2]


# ------------------------------------------------------------------ house frame
X1, X2, Z1, Z2 = -20, 20, -14, 12          # outer walls
G, U, C2, ROOF = 0, 7, 13, 13                # ground floor, upper floor, upper ceiling, roof base
B = -6                                       # cellar floor
SPAWN = (0, 1, 38)
SEALS = []

# ground: yard
for x in range(-HALF, HALF):
    for z in range(-HALF, HALF):
        s = h(x, z, 1)
        top = pick(s, "podzol", 5, "coarse_dirt", 4, "moss_block", 2, "mud", 1, "rooted_dirt", 1)
        put(x, 0, z, top)
        for y in range(-3, 0):
            put(x, y, z, "dirt")
        for y in range(MINY, -3):
            put(x, y, z, "deepslate" if y < -8 else "tuff")
        for y in range(1, 4):
            put(x, y, z, "air")
        if s > 0.93 and not (X1 - 3 <= x <= X2 + 3 and Z1 - 3 <= z <= Z2 + 8):
            put(x, 1, z, pick(h(x, z, 2), "dead_bush", 3, "short_grass", 1, "brown_mushroom", 1))

# fence ring with a broken gate in the south
for i in range(-44, 45):
    for (x, z) in ((i, -44), (i, 44), (-44, i), (44, i)):
        if z == 44 and -2 <= x <= 2:
            continue
        if h(x, z, 3) < 0.07:
            continue  # gaps where the fence rotted away
        put(x, 1, z, "iron_bars"); put(x, 2, z, "iron_bars")
        if (x + z) % 6 == 0:
            put(x, 1, z, "deepslate_brick_wall"); put(x, 2, z, "deepslate_brick_wall"); put(x, 3, z, "deepslate_brick_wall")
            if h(x, z, 4) > 0.6:
                put(x, 4, z, "soul_lantern")
for x in (-3, 3):  # gate pillars
    box(x, 1, 44, x, 4, 44, "deepslate_bricks"); put(x, 5, 44, "skeleton_skull", rotation=0)
put(-2, 1, 45, "iron_bars"); put(2, 1, 43, "iron_bars")  # the fallen gate leaves

# dead woods beyond the fence
for x in range(-HALF, HALF):
    for z in range(-HALF, HALF):
        if max(abs(x), abs(z)) >= 45 and h(x, z, 5) > 0.82:
            ht = 4 + int(h(x, z, 6) * 7)
            box(x, 1, z, x, ht, z, "dark_oak_log", axis="y")
            if h(x, z, 7) > 0.5:
                put(x + 1, ht - 1, z, "dark_oak_log", axis="x")
for (tx, tz) in ((-30, 30), (28, 26), (-34, -10), (33, -24), (-14, 34), (16, 36), (-36, 18), (37, 8)):  # yard trees
    ht = 7 + int(h(tx, tz, 8) * 4)
    box(tx, 1, tz, tx, ht, tz, "dark_oak_log", axis="y")
    for k, (dx, dz) in enumerate(((1, 0), (-1, 0), (0, 1), (0, -1))):
        if h(tx, tz, k) > 0.4:
            L = 2 + int(h(tx, tz, k + 9) * 3)
            for j in range(1, L + 1):
                put(tx + dx * j, ht - 2 + j // 2, tz + dz * j, "dark_oak_log", axis="x" if dx else "z")

# crooked path from the gate to the porch
for z in range(Z2 + 4, 44):
    w = int(round(1.4 * __import__("math").sin(z * 0.25)))
    for x in range(-1 + w, 2 + w):
        if h(x, z, 10) > 0.15:
            put(x, 0, z, pick(h(x, z, 11), "cobblestone", 2, "mossy_cobblestone", 3, "gravel", 1))

# dry fountain
for x in range(-4, 5):
    for z in range(22, 31):
        d = ((x) ** 2 + (z - 26) ** 2) ** 0.5
        if 3.2 <= d <= 4.3:
            put(x, 1, z, "mossy_stone_bricks"); put(x, 0, z, "stone_bricks")
        elif d < 3.2:
            put(x, 0, z, "mud")
box(0, 1, 26, 0, 3, 26, "mossy_stone_brick_wall"); put(0, 4, 26, "skeleton_skull", rotation=8)
for x in range(-1, 2):  # the path splits around it
    for z in range(21, 32):
        if get(x, 0, z) == "mud":
            continue

# family graveyard (east)
box(26, 1, 14, 40, 1, 14, "iron_bars"); box(26, 1, 34, 40, 1, 34, "iron_bars"); box(26, 1, 14, 26, 1, 34, "iron_bars")
put(26, 1, 24, "air")
for gx in range(29, 39, 3):
    for gz in range(17, 33, 4):
        if h(gx, gz, 12) < 0.15:
            continue
        put(gx, 1, gz, pick(h(gx, gz, 13), "cobblestone_wall", 2, "mossy_cobblestone_wall", 2, "stone_brick_wall", 1))
        if h(gx, gz, 14) > 0.5:
            put(gx, 2, gz, "stone_button", face="floor", facing="north")
        put(gx, 0, gz + 1, "coarse_dirt"); put(gx, 0, gz + 2, "podzol")
box(35, 1, 30, 39, 1, 33, "deepslate_bricks")  # mausoleum
box(35, 2, 30, 39, 4, 33, "deepslate_bricks"); box(36, 2, 31, 38, 3, 32, "air"); put(37, 2, 30, "air"); put(37, 3, 30, "air")
box(35, 5, 30, 39, 5, 33, "deepslate_tile_slab"); put(37, 2, 32, "candle", lit="true", candles=3)

# withered greenhouse (west)
for x in range(-40, -27):
    for z in range(16, 31):
        edge = x in (-40, -28) or z in (16, 30)
        if edge:
            for y in range(1, 5):
                if h(x, y, z) > 0.25:
                    put(x, y, z, "glass_pane" if (x + y + z) % 3 else "iron_bars")
        if x in (-40, -34, -28) and z in (16, 23, 30):
            box(x, 1, z, x, 5, z, "spruce_fence")
        if h(x, z, 15) > 0.7:
            put(x, 1, z, "dead_bush")
for z in range(16, 31):
    if h(z, 16) > 0.3:
        put(-34, 5, z, "spruce_slab")

# ------------------------------------------------------------------ house
WALL, POST, TRIM, FOUND = "dark_oak_planks", "stripped_dark_oak_log", "spruce_planks", "deepslate_bricks"

box(X1 - 1, -1, Z1 - 1, X2 + 1, -1, Z2 + 1, FOUND)
box(X1, 0, Z1, X2, 0, Z2, "dark_oak_planks")                 # ground floor
box(X1 + 1, 1, Z1 + 1, X2 - 1, C2 - 1, Z2 - 1, "air")         # hollow
for x in range(X1, X2 + 1):
    for z in range(Z1, Z2 + 1):
        if x in (X1, X2) or z in (Z1, Z2):
            for y in range(1, C2):
                corner = x in (X1, X2) and z in (Z1, Z2)
                post = corner or (x - X1) % 8 == 0 and z in (Z1, Z2) or (z - Z1) % 7 == 0 and x in (X1, X2)
                post = post or (y > U and ((x - X1) % 4 == 0 and z in (Z1, Z2) or (z - Z1) % 4 == 0 and x in (X1, X2)))
                if y < U:  # ground floor: dark stone with a plinth and quoins
                    quoin = corner or (x - X1) % 8 == 0 and z in (Z1, Z2) or (z - Z1) % 7 == 0 and x in (X1, X2)
                    put(x, y, z, "polished_deepslate" if quoin else "deepslate_bricks" if y == 1 else
                        ("cracked_deepslate_bricks" if h(x, y, z) > 0.88 else "deepslate_bricks"))
                elif y == U:
                    put(x, y, z, "spruce_planks")
                elif post:
                    put(x, y, z, POST, axis="y")
                else:  # upper floor: timber frame with plaster infill
                    put(x, y, z, "dark_oak_planks" if y == U + 3 else ("smooth_sandstone" if h(x, y, z) > 0.12 else "cut_sandstone"))
        put(x, U, z, "dark_oak_planks") if X1 < x < X2 and Z1 < z < Z2 else None
box(X1 + 1, U, Z1 + 1, X2 - 1, U, Z2 - 1, "dark_oak_planks")  # upper floor
for x in range(X1 - 1, X2 + 2):  # cornice belt between floors
    put(x, U, Z2 + 1, "dark_oak_stairs", facing="north", half="top"); put(x, U, Z1 - 1, "dark_oak_stairs", facing="south", half="top")
for z in range(Z1, Z2 + 1):
    put(X1 - 1, U, z, "dark_oak_stairs", facing="east", half="top"); put(X2 + 1, U, z, "dark_oak_stairs", facing="west", half="top")
box(X1 + 1, C2, Z1 + 1, X2 - 1, C2, Z2 - 1, "spruce_planks")  # attic floor / ceiling

# foyer: double height, open up to the ceiling, with a balcony around the back
box(-5, U, 1, 5, U, Z2 - 1, "air")
for x in range(-5, 6):
    put(x, U, 0, "dark_oak_planks"); put(x, U + 1, 1, "dark_oak_fence")
for z in range(1, Z2):
    for x in (-6, 6):
        put(x, U + 1, z, "dark_oak_fence")
# grand staircase: up the middle to a landing, then splitting left and right to the balcony
for i in range(4):
    for x in range(-2, 3):
        put(x, 1 + i, 9 - i, "dark_oak_stairs", facing="south")
        for y in range(1, 1 + i):
            put(x, y, 9 - i, "dark_oak_planks")
box(-2, 4, 2, 2, 4, 5, "dark_oak_planks")  # landing
box(-2, 1, 2, 2, 3, 5, "dark_oak_planks")
for i in range(3):
    for s, x0 in ((-1, -3), (1, 3)):
        for dz in range(2, 5):
            put(x0 + s * i, 5 + i, dz, "dark_oak_stairs", facing="east" if s > 0 else "west")
            for y in range(4, 5 + i):
                put(x0 + s * i, y, dz, "dark_oak_planks")
for x in range(-5, 6):  # balcony across the back of the foyer
    for z in (1, 2, 3, 4):
        put(x, U, z, "dark_oak_planks")
    put(x, U + 1, 5, "dark_oak_fence") if abs(x) > 2 else None
box(-2, U + 1, 5, 2, U + 1, 5, "air")
for x in (-3, 3):
    box(x, 1, 9, x, 2, 9, "dark_oak_fence")
put(-3, 3, 9, "lantern"); put(3, 3, 9, "lantern")
put(0, C2 - 1, 7, "chain"); put(0, C2 - 2, 7, "chain"); put(0, C2 - 3, 7, "lantern", hanging="true")  # chandelier
for (dx, dz) in ((-2, 0), (2, 0), (0, -2), (0, 2)):
    put(dx, C2 - 3, 7 + dz, "iron_bars"); put(dx, C2 - 4, 7 + dz, "candle", lit="true", candles=2)
for x in range(-1, 2):
    for z in range(6, 12):
        put(x, 0, z, "red_wool")  # runner carpet floor tone
        if z > 9:
            put(x, 1, z, "red_carpet")

# interior walls (ground)
def wall_x(x, z1, z2, y1, y2, doors=()):
    for z in range(z1, z2 + 1):
        for y in range(y1, y2 + 1):
            put(x, y, z, "air" if any(abs(z - d) <= 0 and y <= y1 + 1 for d in doors) or any(z == d + 1 and y <= y1 + 1 for d in doors) else "spruce_planks")


def wall_z(z, x1, x2, y1, y2, doors=()):
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            put(x, y, z, "air" if any(x in (d, d + 1) and y <= y1 + 1 for d in doors) else "spruce_planks")


wall_x(-6, Z1 + 1, Z2 - 1, 1, U - 1, doors=(6, -8))
wall_x(6, Z1 + 1, Z2 - 1, 1, U - 1, doors=(6, -8))
wall_z(0, X1 + 1, -7, 1, U - 1, doors=(-13,))
wall_z(0, 7, X2 - 1, 1, U - 1, doors=(13,))
wall_z(0, -5, 5, 1, 3, doors=())
box(-1, 1, 0, 0, 2, 0, "air")  # foyer to back hall (under the landing)
# upper walls
wall_x(-6, Z1 + 1, 0, U + 1, C2 - 1, doors=(-3,))
wall_x(6, Z1 + 1, 0, U + 1, C2 - 1, doors=(-3,))
wall_z(0, X1 + 1, -7, U + 1, C2 - 1, doors=(-9,))
wall_z(0, 7, X2 - 1, U + 1, C2 - 1, doors=(9,))
wall_z(0, -5, 5, U + 1, C2 - 1, doors=(-1,))
wall_x(-6, 1, Z2 - 1, U + 1, C2 - 1, doors=(3,))
wall_x(6, 1, Z2 - 1, U + 1, C2 - 1, doors=(3,))

# central bay: x -6..6 pushed forward two blocks, its own gable facing the yard
for x in range(-6, 7):
    for z in (Z2 + 1, Z2 + 2):
        for y in range(1, C2):
            edge = x in (-6, 6)
            put(x, y, z, ("polished_deepslate" if edge else "deepslate_bricks") if y < U else
                ("spruce_planks" if y == U else (POST if edge else "smooth_sandstone")), **({"axis": "y"} if edge and y > U else {}))
    for z in (Z2, Z2 + 1):
        for y in range(1, C2):
            if -5 <= x <= 5 and z == Z2:
                put(x, y, z, "air" if y != U or abs(x) > 5 else "dark_oak_planks")
            elif -5 <= x <= 5:
                put(x, y, z, "air")
    put(x, 0, Z2 + 1, "dark_oak_planks")
for x in range(-5, 6):
    put(x, U, Z2 + 1, "dark_oak_planks")
for y in range(U + 2, U + 5):  # big arched window over the door
    for x in range(-2, 3):
        put(x, y, Z2 + 2, "gray_stained_glass_pane")
put(0, U + 5, Z2 + 2, "gray_stained_glass_pane")
for k in range(8):  # bay gable roof
    for z in range(Z2 - 2, Z2 + 4):
        if -7 + k > 7 - k:
            break
        put(-7 + k, C2 + k, z, "deepslate_tile_stairs", facing="east"); put(7 - k, C2 + k, z, "deepslate_tile_stairs", facing="west")
        for x in range(-6 + k, 7 - k):
            if z == Z2 + 2:
                put(x, C2 + k, z, "dark_oak_planks" if (x + k) % 3 else "smooth_sandstone")
            elif z < Z2 + 2:
                put(x, C2 + k, z, "air") if k > 0 else None
put(0, C2 + 3, Z2 + 2, "lantern")

# front door and porch
box(-1, 1, Z2, 1, 3, Z2, "air")
put(-1, 1, Z2, "dark_oak_door", facing="south", half="lower", hinge="left", open="true")
put(-1, 2, Z2, "dark_oak_door", facing="south", half="upper", hinge="left", open="true")
box(-5, 0, Z2 + 3, 5, 0, Z2 + 6, "spruce_planks")
for x in (-5, -2, 2, 5):
    box(x, 1, Z2 + 6, x, 4, Z2 + 6, "stone_brick_wall"); put(x, 5, Z2 + 6, "chiseled_stone_bricks")
box(-6, 6, Z2 + 3, 6, 6, Z2 + 7, "deepslate_tile_slab")
for x in range(-5, 6):
    put(x, 5, Z2 + 6, "dark_oak_stairs", facing="south", half="top") if x not in (-5, -2, 2, 5) else None
box(-1, 1, Z2 + 2, 1, 3, Z2 + 2, "air")
put(-1, 1, Z2 + 2, "dark_oak_door", facing="south", half="lower", hinge="left", open="true")
put(-1, 2, Z2 + 2, "dark_oak_door", facing="south", half="upper", hinge="left", open="true")
put(1, 1, Z2 + 2, "dark_oak_door", facing="south", half="lower", hinge="right")
put(1, 2, Z2 + 2, "dark_oak_door", facing="south", half="upper", hinge="right")
put(-4, 1, Z2 + 2, "spruce_stairs", facing="east"); put(3, 1, Z2 + 1, "flower_pot")
put(-2, 4, Z2 + 1, "lantern", hanging="false") if False else put(2, 5, Z2 + 2, "lantern", hanging="true")
for i in range(2):
    for x in range(-2, 3):
        put(x, 0 - i, Z2 + 4 + i, "spruce_stairs", facing="north") if i == 0 else None

# windows: tall, some broken (ground floor y 2-4, upper y 9-11)
for x in range(X1 + 3, X2 - 2, 4):
    for z in (Z1, Z2):
        if z == Z2 and abs(x) <= 7:
            continue
        for (y1, y2) in ((2, 4), (U + 2, U + 4)):
            o = 1 if z == Z2 else -1
            for y in range(y1, y2 + 1):
                for dx in (0, 1):
                    put(x + dx, y, z, "air" if h(x + dx, y, z) > 0.8 else "gray_stained_glass_pane")
                put(x - 1, y, z + o, "spruce_trapdoor", facing="south" if o > 0 else "north", open="true") if h(x, y1, 61) > 0.3 else None
                put(x + 2, y, z + o, "spruce_trapdoor", facing="south" if o > 0 else "north", open="true") if h(x, y1, 62) > 0.45 else None
            for dx in (0, 1):
                put(x + dx, y1 - 1, z + o, "spruce_stairs", facing="north" if o > 0 else "south", half="top")
                put(x + dx, y2 + 1, z, "dark_oak_planks")
for z in range(Z1 + 3, Z2 - 1, 4):
    for x in (X1, X2):
        for (y1, y2) in ((2, 4), (U + 2, U + 4)):
            for y in range(y1, y2 + 1):
                put(x, y, z, "air" if h(x, y, z) > 0.78 else "glass_pane")

# interior lining: dark wainscot below, faded wallpaper above, on the inner face of the outer walls and on partitions
for x in range(X1 + 1, X2):
    for z in range(Z1 + 1, Z2):
        for y in list(range(1, U)) + list(range(U + 1, C2)):
            if get(x, y, z) == "spruce_planks" or (x in (X1 + 1, X2 - 1) or z in (Z1 + 1, Z2 - 1)) and get(x, y, z) in (None, "air"):
                low = y in (1, 2, U + 1, U + 2)
                if get(x, y, z) in (None, "air") and not (x in (X1 + 1, X2 - 1) or z in (Z1 + 1, Z2 - 1)):
                    continue
                if get(x, y, z) in (None, "air") and (abs(x) <= 5 and z >= 1):
                    continue  # the foyer stays open
                if get(x, y, z) in (None, "air"):
                    continue  # leave room space; only recolour partitions and walls
                put(x, y, z, "dark_oak_planks" if low else ("stripped_mangrove_wood" if h(x, z, 71) > 0.08 else "mangrove_planks"),
                    **({} if low else ({"axis": "y"} if True else {})))

# ------------------------------------------------------------------ rooms (ground floor)
def seal(x, y, z):
    put(x, y, z, "chiseled_polished_blackstone")
    put(x, y + 1, z, "candle", lit="false", candles=1)
    for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        put(x + dx, y - 1 + 1, z + dz, "polished_blackstone_slab") if get(x + dx, y, z + dz) in (None, "air") else None
    SEALS.append((x, y + 1, z))


def shelf_wall(x1, x2, z, y1, y2):
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            put(x, y, z, "bookshelf" if h(x, y, z) > 0.12 else "chiseled_bookshelf")


# parlour (front west): fireplace, armchairs, piano
box(X1 + 1, 1, 6, X1 + 1, 4, 10, "deepslate_bricks")
box(X1 + 1, 1, 7, X1 + 1, 2, 9, "air"); put(X1 + 1, 1, 8, "campfire", lit="true", facing="east")
box(X1 + 1, 5, 7, X1 + 1, C2 - 1, 9, "deepslate_bricks")
put(X1 + 2, 4, 8, "candle", lit="true", candles=3); put(X1 + 2, 3, 6, "skeleton_skull", rotation=4) if False else None
for (x, z, f) in ((-14, 7, "west"), (-14, 9, "west"), (-11, 8, "east")):
    put(x, 1, z, "spruce_stairs", facing=f)
put(-12, 1, 8, "dark_oak_trapdoor", half="top")  # tea table
put(-12, 2, 8, "candle", lit="true", candles=1)
box(-9, 1, 2, -8, 1, 3, "black_concrete"); put(-9, 2, 2, "black_carpet"); put(-8, 2, 2, "white_carpet")  # piano
for x in range(-19, -7):
    for z in range(1, 12):
        if h(x, z, 21) > 0.35:
            put(x, 0, z, "spruce_planks")
put(-13, 1, 3, "red_carpet"); put(-13, 1, 4, "red_carpet"); put(-14, 1, 3, "red_carpet")

# dining room (front east): long table, chairs, candelabras
for x in range(9, 18):
    put(x, 1, 6, "dark_oak_fence"); put(x, 2, 6, "dark_oak_pressure_plate")
    if x % 2:
        put(x, 1, 4, "spruce_stairs", facing="south"); put(x, 1, 8, "spruce_stairs", facing="north")
for x in (10, 13, 16):
    put(x, 3, 6, "candle", lit="true", candles=3 if x == 13 else 2)
put(9, 1, 6, "spruce_stairs", facing="east") if False else None
put(13, C2 - 1, 6, "chain"); put(13, C2 - 2, 6, "lantern", hanging="true")
box(19, 1, 2, 19, 3, 3, "dark_oak_planks"); put(19, 4, 2, "flower_pot"); put(19, 2, 10, "skeleton_skull", rotation=4)

# library (back west): tall shelves, reading desk, the first seal
for z in (Z1 + 1,):
    shelf_wall(X1 + 1, -7, z, 1, U - 1)
for x in (-17, -13, -9):
    for z in range(-11, -4):
        if z != -8:
            box(x, 1, z, x, 4, z, "bookshelf")
put(-11, 1, -3, "lectern", facing="south"); put(-15, 1, -2, "cobweb"); put(-8, 4, -12, "cobweb")
seal(-11, 1, -8)
put(-19, 1, -2, "lantern")

# kitchen (back east): hearth, counters, butcher block, the second seal
box(X2 - 1, 1, -12, X2 - 1, 1, -3, "smoker", facing="west") if False else None
for z in range(-13, -1):
    put(X2 - 1, 1, z, pick(h(z, 31), "barrel", 2, "smoker", 1, "spruce_planks", 2), **({"facing": "west"} if True else {}))
put(X2 - 1, 2, -9, "brewing_stand"); put(X2 - 1, 2, -6, "cauldron")
for x in range(8, 18):
    put(x, 1, Z1 + 1, "dark_oak_slab", type="top") if x % 3 else put(x, 1, Z1 + 1, "barrel", facing="north")
put(12, 1, -7, "spruce_planks"); put(12, 2, -7, "iron_trapdoor", half="bottom")  # butcher block
put(13, 1, -7, "spruce_planks")
put(8, 1, -2, "cobweb")
seal(15, 1, -4)
put(10, C2 - 1, -7, "chain"); put(10, C2 - 2, -7, "lantern", hanging="true")

# back hall: cellar stairs going down to the west
for i in range(6):
    for x in (-3, -2):
        put(x, -i, -6 - i, "stone_brick_stairs", facing="south")
        for y in range(1 - i, 4):
            if y > -i:
                put(x, y, -6 - i, "air")
box(-4, -6, -13, -1, -1, -13, "air")
put(3, 1, -12, "grandfather_clock") if False else box(3, 1, -12, 3, 3, -12, "dark_oak_planks")
put(3, 2, -11, "dark_oak_button", face="wall", facing="south")
put(0, 3, -2, "lantern", hanging="false") if False else put(0, U - 1, -6, "lantern", hanging="true")

# ------------------------------------------------------------------ rooms (upper floor)
# master bedroom (front west): four-poster bed, wardrobe, mirror, seal
put(-13, U + 1, 9, "red_bed", facing="south", part="head"); put(-13, U + 1, 10, "red_bed", facing="south", part="foot")
put(-14, U + 1, 9, "red_bed", facing="south", part="head"); put(-14, U + 1, 10, "red_bed", facing="south", part="foot")
for (x, z) in ((-15, 8), (-12, 8), (-15, 11), (-12, 11)):
    box(x, U + 1, z, x, U + 3, z, "dark_oak_fence")
box(-15, U + 4, 8, -12, U + 4, 11, "red_carpet") if False else box(-15, U + 4, 8, -12, U + 4, 11, "dark_oak_slab")
box(-19, U + 1, 2, -18, U + 3, 3, "dark_oak_planks")  # wardrobe
put(-18, U + 1, 4, "spruce_door", facing="east", half="lower", hinge="left") if False else None
put(-8, U + 2, 11, "glass_pane"); seal(-17, U + 1, 6)
put(-11, U + 1, 2, "candle", lit="true", candles=2)

# nursery (back west): crib, toys, rocking chair, seal
put(-16, U + 1, -10, "white_bed", facing="north", part="head"); put(-16, U + 1, -9, "white_bed", facing="north", part="foot")
for (x, z) in ((-17, -11), (-15, -11), (-17, -8), (-15, -8)):
    put(x, U + 1, z, "birch_fence")
put(-11, U + 1, -6, "spruce_stairs", facing="south"); put(-9, U + 1, -12, "carved_pumpkin", facing="south")
put(-12, U + 1, -11, "player_head") if False else put(-12, U + 1, -11, "skeleton_skull", rotation=0)
put(-19, U + 3, -4, "painting") if False else None
seal(-10, U + 1, -10)
put(-14, U + 1, -3, "cobweb"); put(-18, U + 5, -12, "cobweb")

# guest room (front east) and study (back east)
put(14, U + 1, 9, "black_bed", facing="south", part="head"); put(14, U + 1, 10, "black_bed", facing="south", part="foot")
put(17, U + 1, 3, "chest", facing="west"); put(10, U + 1, 2, "candle", lit="true", candles=1)
box(9, U + 1, -11, 13, U + 1, -11, "dark_oak_slab", type="top"); put(11, U + 2, -11, "lectern", facing="south")
shelf_wall(8, X2 - 1, Z1 + 1, U + 1, C2 - 1)
put(15, U + 1, -5, "spruce_stairs", facing="north"); put(16, U + 2, -12, "candle", lit="true", candles=4)

# upper corridor light
put(0, C2 - 1, -6, "lantern", hanging="true")

# ------------------------------------------------------------------ cellar
box(X1 + 4, B - 1, Z1 + 1, -1, B - 1, -1, "deepslate_tiles")
box(X1 + 4, B, Z1 + 1, -1, -2, -1, "air")
box(X1 + 3, B - 1, Z1, 0, -1, Z1, "deepslate_bricks"); box(X1 + 3, B - 1, 0, 0, -1, 0, "deepslate_bricks")
box(X1 + 3, B - 1, Z1, X1 + 3, -1, 0, "deepslate_bricks"); box(0, B - 1, Z1, 0, -1, 0, "deepslate_bricks")
box(-4, B, -13, -1, -1, -13, "air"); box(-3, B, -12, -2, -1, -12, "air")
for x in range(X1 + 5, -2, 2):
    box(x, B, Z1 + 1, x, B + 3, Z1 + 1, "barrel", facing="south") if x % 4 == 1 else box(x, B, Z1 + 1, x, B + 3, Z1 + 1, "spruce_trapdoor", half="top")
box(-6, B, -2, -4, B + 2, -2, "blast_furnace", facing="north")  # boiler
put(-5, B + 3, -2, "chain")
for dx in range(-3, 4):  # ritual circle
    for dz in range(-3, 4):
        d = (dx * dx + dz * dz) ** 0.5
        if 2.5 <= d <= 3.4:
            put(-11 + dx, B - 1, -7 + dz, "crimson_nylium" if h(dx, dz, 41) > 0.5 else "netherrack")
for (dx, dz) in ((3, 0), (-3, 0), (0, 3), (0, -3)):
    put(-11 + dx, B, -7 + dz, "soul_lantern")
seal(-11, B, -7)
put(-15, B + 3, -3, "cobweb"); put(-7, B + 3, -12, "cobweb")

# ------------------------------------------------------------------ roof: hip gable along x, a tower over the foyer
for k in range(0, 8):
    y = ROOF + k
    z1, z2 = Z1 - 1 + k, Z2 + 1 - k
    if z1 > z2:
        break
    for x in range(X1 - 1 + k // 2, X2 + 2 - k // 2):
        put(x, y, z1, "deepslate_tile_stairs", facing="south")
        put(x, y, z2, "deepslate_tile_stairs", facing="north")
        if z2 - z1 <= 1:
            put(x, y, z1, "deepslate_tile_slab"); put(x, y, z2, "deepslate_tile_slab")
    for z in range(z1 + 1, z2):
        put(X1 - 1 + k // 2, y, z, "deepslate_tiles"); put(X2 + 1 - k // 2, y, z, "deepslate_tiles")
for y in range(ROOF, ROOF + 13):  # tower
    for x in range(-3, 4):
        for z in range(4, 11):
            edge = x in (-3, 3) or z in (4, 10)
            if edge:
                put(x, y, z, POST if x in (-3, 3) and z in (4, 10) else ("glass_pane" if y in (ROOF + 8, ROOF + 9) and (x == 0 or z == 7) else WALL),
                    **({"axis": "y"} if x in (-3, 3) and z in (4, 10) else {}))
            elif y < ROOF + 12:
                put(x, y, z, "air")
for k in range(4):
    for x in range(-3 + k, 4 - k):
        for z in range(4 + k, 11 - k):
            put(x, ROOF + 12 + k, z, "deepslate_tiles")
put(0, ROOF + 16, 7, "lightning_rod")
put(0, ROOF + 9, 7, "lantern")
for (x, z) in ((X1 + 5, -4), (X2 - 5, -4)):  # chimneys
    box(x, ROOF, z, x + 1, ROOF + 10, z + 1, "deepslate_bricks")
    put(x, ROOF + 11, z, "campfire", lit="false"); put(x + 1, ROOF + 11, z + 1, "campfire", lit="false")

# decay: holes in the roof, ivy
for (x, y, z), b in list(blocks.items()):
    ax, ay, az = x - HALF, y + MINY, z - HALF
    n = b[0][10:]
    if n.startswith("deepslate_tile") and ay >= ROOF and h(ax, ay, az, 51) > 0.96:
        put(ax, ay, az, "air")
    if n in (WALL, POST) and (az in (Z1, Z2) or ax in (X1, X2)) and h(ax, ay, az, 52) > 0.9:
        f = "south" if az == Z2 else "north" if az == Z1 else "east" if ax == X2 else "west"
        o = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[f]
        if get(ax + o[0], ay, az + o[1]) in (None, "air"):
            put(ax + o[0], ay, az + o[1], "vine", **{{"south": "north", "north": "south", "east": "west", "west": "east"}[f]: "true"})

# ------------------------------------------------------------------ write NBT
def nbt_string(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def tag(t, name, payload):
    return bytes([t]) + nbt_string(name) + payload


def compound(items):
    return b"".join(items) + b"\x00"


def int_list(vals):
    return bytes([3]) + struct.pack(">i", len(vals)) + b"".join(struct.pack(">i", v) for v in vals)


def comp_list(payloads):
    return bytes([10]) + struct.pack(">i", len(payloads)) + b"".join(payloads)


palette, index, entries = [], {}, []
for p, (name, props) in sorted(blocks.items()):
    key = (name, tuple(sorted(props.items())))
    if key not in index:
        index[key] = len(palette); palette.append(key)
    entries.append((p, index[key]))
pal = [compound([tag(8, "Name", nbt_string(n))] + ([tag(10, "Properties", compound([tag(8, k, nbt_string(v)) for k, v in pr]))] if pr else []))
       for n, pr in palette]
blk = [compound([tag(9, "pos", int_list(list(p))), tag(3, "state", struct.pack(">i", s))]) for p, s in entries]
root = tag(10, "", compound([
    tag(3, "DataVersion", struct.pack(">i", 3955)),
    tag(9, "size", int_list([N, H, N])),
    tag(9, "palette", comp_list(pal)),
    tag(9, "blocks", comp_list(blk)),
    tag(9, "entities", bytes([0]) + struct.pack(">i", 0)),
]))
out = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "data", "infinity", "structure", "fear", "mansion.nbt")
os.makedirs(os.path.dirname(out), exist_ok=True)
with gzip.open(out, "wb") as f:
    f.write(root)

# self-checks
seals = [(x - HALF, y + MINY, z - HALF) for (x, y, z), (n, pr) in blocks.items() if n == "minecraft:candle" and dict(pr).get("lit") == "false"]
assert len(seals) == 5, seals
for s in SEALS:
    assert get(*s) == "candle", s
assert get(SPAWN[0], SPAWN[1], SPAWN[2]) in (None, "air") and get(SPAWN[0], SPAWN[1] + 1, SPAWN[2]) in (None, "air"), "spawn blocked"
print("blocks", len(blocks), "palette", len(palette), "seals", seals)

if len(sys.argv) > 1:
    from PIL import Image
    img = Image.new("RGB", (N, N))
    for x in range(N):
        for z in range(N):
            for y in range(H - 1, -1, -1):
                b = blocks.get((x, y, z))
                if b and b[0] != "minecraft:air":
                    n = b[0][10:]
                    c = (abs(hash(n)) % 160 + 50, abs(hash(n) // 7) % 160 + 50, abs(hash(n) // 49) % 160 + 50)
                    k = 0.4 + 0.6 * y / H
                    img.putpixel((x, z), tuple(int(v * k) for v in c)); break
    for s in seals:
        img.putpixel((s[0] + HALF, s[2] + HALF), (255, 255, 0))
    img.resize((N * 8, N * 8), Image.NEAREST).save(sys.argv[1])
