"""
Hollow Sanctum generator: writes data/infinity/structure/hollow_sanctum/hollow_sanctum.nbt (vanilla structure template).

The Scar of Six, a ruined round cathedral sunk into the Nether:
  - centre: the altar (polished blackstone on two polished basalt, what HollowWardenRitual looks for) on a stepped dais,
    candle posts at its corners;
  - six broken shrines on a hexagon of radius 10, one per stone, each with its coloured glass "socket" (the ritual lights
    its pillar there) and an obelisk in the stone's own materials;
  - the scar: sealed lava veins under glass running from the dais through every shrine to the wall;
  - behind the altar, a colossal stone gauntlet raised from the floor, its six sockets empty and weeping;
  - basalt colonnade, a broken dome with an oculus, entrance arch to the south.
Everything inside the wall is written explicitly (air included), so the terrain never pokes into the arena.

Run:  python -I tools/visual/sanctum_gen.py [preview.png]
"""
import gzip
import math
import struct
import sys
import os

R_WALL = 28          # outer wall radius
F = 2                # floor level inside the template
DOME = 22            # wall height above the floor where the dome starts
SIZE = 2 * (R_WALL + 2) + 1
C = SIZE // 2        # centre x/z
HEIGHT = F + DOME + 11

# ------------------------------------------------------------------ blocks

blocks = {}          # (x, y, z) -> (name, props)


def put(x, y, z, name, **props):
    if 0 <= x < SIZE and 0 <= y < HEIGHT and 0 <= z < SIZE:
        blocks[(x, y, z)] = ("minecraft:" + name, {k: str(v).lower() for k, v in props.items()})


def get(x, y, z):
    b = blocks.get((x, y, z))
    return b[0][10:] if b else None


def h(*a):
    """Deterministic hash in [0, 1)."""
    v = 2166136261
    for n in a:
        v = ((v ^ (n & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    v ^= v >> 13
    v = (v * 0x5bd1e995) & 0xFFFFFFFF
    v ^= v >> 15
    return v / 2**32


def polar(dx, dz):
    return math.hypot(dx, dz), math.atan2(dz, dx)


# stone order = HollowWardenRitual.PEDESTAL_GLASS order
STONES = [
    # glass, obelisk, accent, light
    ("purple_stained_glass", "crying_obsidian", "amethyst_block", "amethyst_cluster"),       # power
    ("yellow_stained_glass", "gilded_blackstone", "glowstone", "glowstone"),                 # mind
    ("blue_stained_glass", "blue_ice", "packed_ice", "soul_lantern"),                        # space
    ("red_stained_glass", "red_nether_bricks", "nether_wart_block", "redstone_lamp"),        # reality
    ("orange_stained_glass", "magma_block", "shroomlight", "shroomlight"),                   # soul
    ("lime_stained_glass", "warped_wart_block", "verdant_froglight", "verdant_froglight"),   # time
]
SHRINE_R = 10
SHRINE_ANG = [math.radians(60 * g) for g in range(6)]  # none on the z axis (entrance south, gauntlet north)

# ------------------------------------------------------------------ shell: foundation, floor, air, wall, dome


def dome_y(r):
    return F + DOME + round(8 * math.sqrt(max(0.0, 1 - (r / (R_WALL + 0.5)) ** 2)))


for x in range(SIZE):
    for z in range(SIZE):
        r, a = polar(x - C, z - C)
        if r > R_WALL + 1.5:
            continue
        for y in range(0, F):
            put(x, y, z, "polished_blackstone" if y == 0 else "blackstone")
        inside = r <= R_WALL - 0.5
        top = dome_y(r)
        if inside:
            # floor
            if r < 0.5:
                floor = "chiseled_polished_blackstone"
            elif abs(r - 8) < 0.5 or abs(r - 16) < 0.5:
                floor = "chiseled_polished_blackstone"
            elif r > 23.5:
                floor = "polished_basalt"
            else:
                k = h(x, z, 1)
                floor = "cracked_polished_blackstone_bricks" if k < 0.22 else "gilded_blackstone" if k > 0.985 else "polished_blackstone_bricks"
            put(x, F, z, floor, **({"axis": "y"} if floor == "polished_basalt" else {}))
            for y in range(F + 1, top):
                put(x, y, z, "air")
            # dome shell (broken in places), oculus open
            if r >= 7:
                broken = h(x // 3, z // 3, 7) < 0.06 and r < R_WALL - 3
                if not broken:
                    put(x, top, z, "polished_blackstone_bricks")
                    put(x, top + 1, z, "blackstone")
            else:
                for y in range(top, top + 2):
                    put(x, y, z, "air")
        else:
            for y in range(F, top + 2):
                put(x, y, z, "polished_blackstone_bricks" if h(x, y, z, 2) > 0.2 else "cracked_polished_blackstone_bricks")

# oculus rim
for x in range(SIZE):
    for z in range(SIZE):
        r, _ = polar(x - C, z - C)
        if 6.5 <= r < 7.5:
            put(x, dome_y(r), z, "gilded_blackstone")

# ------------------------------------------------------------------ colonnade and ribs
for i in range(16):
    a = i * math.pi / 8 + math.pi / 16
    cx, cz = C + round(math.cos(a) * (R_WALL - 2)), C + round(math.sin(a) * (R_WALL - 2))
    for dx in range(-1, 1):
        for dz in range(-1, 1):
            for y in range(F + 1, F + DOME + 1):
                cap = y >= F + DOME - 1
                put(cx + dx, y, cz + dz, "gilded_blackstone" if cap else "polished_basalt", **({} if cap else {"axis": "y"}))
    put(cx, F + 1, cz + 1, "wither_skeleton_skull", rotation=(int(round((math.degrees(a) + 90) / 22.5)) % 16))
    # hanging soul lantern on the inner face
    ix, iz = C + round(math.cos(a) * (R_WALL - 4)), C + round(math.sin(a) * (R_WALL - 4))
    for y in range(F + 12, dome_y(R_WALL - 4)):
        put(ix, y, iz, "chain", axis="y")
    put(ix, F + 11, iz, "soul_lantern", hanging="true")
    # rib along the dome with shroomlight studs underneath
    for rr in range(8, R_WALL - 1):
        rx, rz = C + round(math.cos(a) * rr), C + round(math.sin(a) * rr)
        y = dome_y(rr)
        if get(rx, y, rz):
            put(rx, y, rz, "polished_basalt", axis="y")
            if rr % 5 == 0:
                put(rx, y - 1, rz, "shroomlight")

# ------------------------------------------------------------------ the scar: sealed lava veins under glass


def vein(a, r0, r1):
    last = None
    steps = int((r1 - r0) * 3)
    for s in range(steps + 1):
        rr = r0 + (r1 - r0) * s / steps
        p = (C + round(math.cos(a) * rr), C + round(math.sin(a) * rr))
        if last and abs(p[0] - last[0]) == 1 and abs(p[1] - last[1]) == 1:
            mid = (p[0], last[1])        # no diagonal gaps: lava only flows orthogonally, keep the line connected
            put(mid[0], F - 1, mid[1], "lava")
            put(mid[0], F, mid[1], "orange_stained_glass" if h(*mid) < 0.15 else "glass")
        put(p[0], F - 1, p[1], "lava")
        put(p[0], F, p[1], "glass")
        if h(p[0], p[1], 3) < 0.25:  # magma cracks beside the vein
            q = (p[0] + (1 if h(p[0], 9) < 0.5 else -1), p[1])
            if get(q[0], F, q[1]) not in ("glass", "lava", "orange_stained_glass"):
                put(q[0], F, q[1], "magma_block")
        last = p


for g, a in enumerate(SHRINE_ANG):
    vein(a, 6.6, SHRINE_R - 2.2)
    vein(a, SHRINE_R + 3.0, R_WALL - 5)

# ------------------------------------------------------------------ altar on a stepped dais

for x in range(SIZE):
    for z in range(SIZE):
        dx, dz = x - C, z - C
        r, _ = polar(dx, dz)
        if r <= 4.5:
            put(x, F + 1, z, "polished_blackstone_bricks")
        elif r <= 5.6:
            # outer step: stairs whose tall side faces the centre
            facing = ("west" if dx > 0 else "east") if abs(dx) >= abs(dz) else ("north" if dz > 0 else "south")
            put(x, F + 1, z, "polished_blackstone_stairs", facing=facing, half="bottom", shape="straight", waterlogged="false")
put(C, F + 2, C, "polished_basalt", axis="y")
put(C, F + 3, C, "polished_basalt", axis="y")
put(C, F + 4, C, "polished_blackstone")                          # the altar top (ritual target)
for sx in (-1, 1):
    for sz in (-1, 1):
        put(C + 2 * sx, F + 2, C + 2 * sz, "polished_blackstone_wall")
        put(C + 2 * sx, F + 3, C + 2 * sz, "polished_blackstone_wall")
        put(C + 2 * sx, F + 4, C + 2 * sz, "black_candle", candles=4, lit="true", waterlogged="false")
for d in ((3, 0), (-3, 0), (0, 3), (0, -3)):
    put(C + d[0], F + 2, C + d[1], "soul_campfire", lit="true", signal_fire="false", waterlogged="false",
        facing="north")

# ------------------------------------------------------------------ six shrines

for g, a in enumerate(SHRINE_ANG):
    glass, obel, accent, light = STONES[g]
    sx, sz = C + round(math.cos(a) * SHRINE_R), C + round(math.sin(a) * SHRINE_R)
    ox, oz = C + round(math.cos(a) * (SHRINE_R + 2)), C + round(math.sin(a) * (SHRINE_R + 2))
    for dx in range(-3, 4):  # the stone's own ground around its shrine
        for dz in range(-3, 4):
            if dx * dx + dz * dz <= 10 and h(sx + dx, sz + dz, g) < 0.55 and get(sx + dx, F, sz + dz) != "glass":
                put(sx + dx, F, sz + dz, accent if h(dx, dz, g, 4) < 0.25 else obel)
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            put(sx + dx, F + 1, sz + dz, "polished_blackstone_bricks")
    put(sx, F + 2, sz, "chiseled_polished_blackstone")
    put(sx, F + 3, sz, glass)                                     # the empty socket (pillar of light rises here)
    # broken obelisk behind it, in the stone's materials, chained
    top = F + 9 - int(h(g, 11) * 3)
    for dx in range(0, 2):
        for dz in range(0, 2):
            for y in range(F + 1, top + (1 if (dx + dz) % 2 else 0)):
                put(ox + dx - (1 if math.cos(a) < 0 else 0), y, oz + dz - (1 if math.sin(a) < 0 else 0),
                    accent if y in (F + 3, top - 1) else obel)
    put(ox, top + 1, oz, light, **({"hanging": "false"} if light == "soul_lantern" else {}))
    for y in range(F + 2, top - 1):
        if (y - F) % 2 == 0:
            put(ox + (1 if math.cos(a) >= 0 else -2), y, oz, "chain", axis="y")
    put(sx + round(math.cos(a + 1.6) * 2), F + 1, sz + round(math.sin(a + 1.6) * 2), "skeleton_skull",
        rotation=int(h(g, 5) * 16))

# ------------------------------------------------------------------ the colossal empty gauntlet (north, back to the altar)

HZ = C - 17   # plane of the hand
HB = "polished_blackstone_bricks"


def hand(x, y, z, name=HB, **p):
    put(C + x, F + y, HZ + z, name, **p)


# forearm rising out of a rubble mound
for y in range(0, 10):
    for x in range(-3, 4):
        for z in range(-3, 4):
            if x * x + z * z <= 6.5:
                hand(x, y, z, "polished_blackstone" if (x + y) % 4 == 0 else HB)
for x in range(-5, 6):
    for z in range(-5, 6):
        d = x * x + z * z
        if 7 < d <= 26 and h(x, z, 21) < 0.6:
            hand(x, 1, z, "blackstone")
            if d < 16 and h(x, z, 22) < 0.4:
                hand(x, 2, z, "blackstone")
# cuff (gold ring)
for y in (9, 10):
    for x in range(-4, 5):
        for z in range(-3, 4):
            if x * x + z * z <= 13:
                hand(x, y, z, "gilded_blackstone" if y == 10 else "chiseled_polished_blackstone")
# back of the hand
for y in range(11, 19):
    for x in range(-5, 6):
        for z in range(-1, 2):
            if (abs(x) == 5 and y in (11, 18)):
                continue
            hand(x, y, z, "polished_blackstone" if z == 1 and (x + y) % 3 == 0 else HB)
# fingers: pinky, ring, middle, index (x ranges), segment joints in gold, last segment curls toward the palm
for (x0, x1, length) in ((-5, -4, 5), (-2, -1, 7), (1, 2, 8), (4, 5, 7)):
    for i in range(length):
        y = 19 + i
        z0 = -1 if i >= length - 2 else 0
        for x in (x0, x1):
            for z in (z0, z0 + 1):
                hand(x, y, z, "gilded_blackstone" if i in (2, 5) else HB)
# thumb, out to the side and up
for (x, y) in ((6, 12), (6, 13), (7, 13), (7, 14), (8, 15), (8, 16), (8, 17)):
    for z in (0, 1):
        hand(x, y, z, "gilded_blackstone" if y == 15 else HB)
# the six empty sockets on the back (facing the altar): crying obsidian set in gold rims
SOCKETS = [(-4, 18), (-1, 18), (2, 18), (5, 18), (0, 14), (7, 14)]
for (x, y) in SOCKETS:
    hand(x, y, 1, "crying_obsidian")
    ring = ((1, 0), (-1, 0), (0, 1), (0, -1)) + (((1, 1), (-1, -1), (1, -1), (-1, 1)) if (x, y) == (0, 14) else ())
    for (ax, ay) in ring:  # gold rim standing out of the back, the socket itself sunk
        hand(x + ax, y + ay, 2, "gilded_blackstone")

# ------------------------------------------------------------------ entrance arch (south) and corridor
for z in range(C + R_WALL - 2, SIZE):
    for x in range(C - 3, C + 4):
        put(x, F, z, "polished_blackstone_bricks")
        for y in range(F + 1, F + 8):
            arch = abs(x - C) == 3 or (y == F + 7) or (abs(x - C) == 2 and y == F + 6)
            put(x, y, z, "polished_basalt" if arch and abs(x - C) == 3 else ("chiseled_polished_blackstone" if arch else "air"),
                **({"axis": "y"} if arch and abs(x - C) == 3 else {}))
    for y in range(0, F):
        for x in range(C - 3, C + 4):
            put(x, y, z, "blackstone")
put(C - 3, F + 8, C + R_WALL, "wither_skeleton_skull", rotation=0)
put(C + 3, F + 8, C + R_WALL, "wither_skeleton_skull", rotation=0)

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


palette, index = [], {}
entries = []
for (x, y, z), (name, props) in sorted(blocks.items()):
    key = (name, tuple(sorted(props.items())))
    if key not in index:
        index[key] = len(palette)
        palette.append(key)
    entries.append(((x, y, z), index[key]))

pal_payloads = []
for name, props in palette:
    items = [tag(8, "Name", nbt_string(name))]
    if props:
        items.append(tag(10, "Properties", compound([tag(8, k, nbt_string(v)) for k, v in props])))
    pal_payloads.append(compound(items))
blk_payloads = [compound([tag(9, "pos", int_list(list(p))), tag(3, "state", struct.pack(">i", s))]) for p, s in entries]
root = tag(10, "", compound([
    tag(3, "DataVersion", struct.pack(">i", 3955)),
    tag(9, "size", int_list([SIZE, HEIGHT, SIZE])),
    tag(9, "palette", comp_list(pal_payloads)),
    tag(9, "blocks", comp_list(blk_payloads)),
    tag(9, "entities", bytes([0]) + struct.pack(">i", 0)),
]))
out = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "data", "infinity", "structure",
                   "hollow_sanctum", "hollow_sanctum.nbt")
with gzip.open(out, "wb") as f:
    f.write(root)

# self-checks: the ritual's altar and the six sockets within its search box
assert get(C, F + 4, C) == "polished_blackstone" and get(C, F + 3, C) == "polished_basalt" and get(C, F + 2, C) == "polished_basalt"
for g in range(6):
    found = [(x, y, z) for (x, y, z), (n, _) in blocks.items() if n == "minecraft:" + STONES[g][0]
             and abs(x - C) <= 12 and abs(z - C) <= 12 and -5 <= y - (F + 4) <= 1]
    assert found, "socket glass missing for stone %d" % g
lava = [(x, z) for (x, y, z), (n, _) in blocks.items() if n == "minecraft:lava"]
for (x, z) in lava:  # sealed: every orthogonal neighbour and the block below are lava or solid, glass above
    for (ax, az) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nb = get(x + ax, F - 1, z + az)
        assert nb is not None and nb != "air", "lava could leak at %s" % ((x, z),)
    assert get(x, F, z) in ("glass", "orange_stained_glass")
print("size", SIZE, HEIGHT, SIZE, "blocks", len(blocks), "palette", len(palette), "altar at", (C, F + 4, C))

if len(sys.argv) > 1:  # top-down preview (highest non-air block below the dome) for review
    from PIL import Image
    COL = {"polished_blackstone_bricks": (48, 44, 52), "cracked_polished_blackstone_bricks": (40, 36, 42),
           "gilded_blackstone": (150, 110, 40), "chiseled_polished_blackstone": (70, 64, 74), "polished_basalt": (90, 88, 96),
           "glass": (255, 140, 30), "orange_stained_glass": (255, 170, 60), "magma_block": (160, 60, 20),
           "polished_blackstone": (58, 54, 62), "blackstone": (34, 30, 36), "polished_blackstone_stairs": (62, 58, 66)}
    img = Image.new("RGB", (SIZE, SIZE), (10, 6, 6))
    for x in range(SIZE):
        for z in range(SIZE):
            r, _ = polar(x - C, z - C)
            ytop = dome_y(r) - 1 if r <= R_WALL - 0.5 else HEIGHT - 1
            for y in range(ytop, -1, -1):
                n = get(x, y, z)
                if n and n != "air":
                    c = COL.get(n)
                    if c is None:
                        c = (abs(hash(n)) % 200 + 40, abs(hash(n) // 7) % 200 + 40, abs(hash(n) // 49) % 200 + 40)
                    k = 0.55 + 0.45 * y / HEIGHT
                    img.putpixel((x, z), tuple(int(v * k) for v in c))
                    break
    img.resize((SIZE * 8, SIZE * 8), Image.NEAREST).save(sys.argv[1])
