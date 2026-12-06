"""Infinity Gauntlet item model v2: writes models/item/gauntlet/base.json + textures/item/gauntlet/base.png (4 texels per
model pixel, painted per face: bevels, brushed metal, engraved panels, rivets) and prints the socket centres for
VisualLayout.GAUNTLET_SOCKETS. Model space: 16 px block, fingers +Y, back of the hand +Z, thumb on +X.
python -I tools/visual/gauntlet_gen.py [preview.png]"""
import json, math, os, random, sys
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "infinity")
TEX = 512          # texture size
K = 4              # texels per model pixel
MAT = {            # base, light, dark
    "gold":   ((214, 160, 52), (255, 222, 120), (120, 78, 22)),
    "light":  ((240, 196, 84), (255, 240, 170), (150, 104, 30)),
    "dark":   ((150, 102, 32), (205, 150, 60), (78, 48, 14)),
    "leather": ((70, 44, 30), (110, 74, 50), (36, 22, 14)),
    "socket": ((44, 30, 18), (120, 84, 40), (16, 10, 6)),
}

els = []
sockets = {}


def box(name, f, t, mat, rot=None, panel=False, rivets=False):
    e = {"name": name, "from": list(f), "to": list(t), "mat": mat, "panel": panel, "rivets": rivets}
    assert not rot or rot[1] in (-45, -22.5, 0, 22.5, 45), "Minecraft only allows 22.5 degree steps: " + name
    if rot: e["rotation"] = {"angle": rot[1], "axis": rot[0], "origin": list(rot[2])}
    els.append(e)
    return e


def rot_pt(p, axis, ang, o):
    a = math.radians(ang)
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(a), math.sin(a)
    if axis == "x": y, z = y * c - z * s, y * s + z * c
    elif axis == "y": x, z = x * c + z * s, -x * s + z * c
    else: x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


# ------------------------------------------------------------------ cuff (forearm guard)
box("cuff_rim", (3.0, 0, 4.0), (13.0, 0.75, 12.0), "dark")
box("cuff_body", (3.5, 0.75, 4.5), (12.5, 4.0, 11.5), "gold", panel=True)
box("cuff_ring_low", (3.25, 1.0, 4.25), (12.75, 1.5, 11.75), "light")
box("cuff_ring_top", (3.25, 3.5, 4.25), (12.75, 4.25, 11.75), "light")
box("cuff_spine", (7.25, 0.25, 11.5), (8.75, 4.5, 12.0), "light")
box("cuff_spine_gem", (7.6, 2.0, 11.9), (8.4, 2.8, 12.2), "socket")
for side, x0, x1, tx0, tx1 in (("l", 2.5, 3.5, 2.0, 2.5), ("r", 12.5, 13.5, 13.5, 14.0)):
    box("cuff_fin_" + side, (x0, 1.25, 6.75), (x1, 4.0, 9.25), "gold")
    box("cuff_fin_tip_" + side, (tx0, 2.0, 7.25), (tx1, 3.5, 8.75), "light")
box("cuff_palm_plate", (5.0, 1.0, 4.0), (11.0, 3.75, 4.5), "dark", panel=True)

# ------------------------------------------------------------------ hand
box("hand", (4.0, 4.0, 6.0), (12.0, 10.0, 10.25), "dark")
box("palm", (4.5, 4.5, 5.5), (11.5, 9.75, 6.0), "leather")
box("back_plate", (4.25, 4.25, 10.25), (11.75, 9.75, 10.75), "gold", panel=True, rivets=True)
box("back_inlay", (5.25, 5.0, 10.75), (10.75, 9.25, 11.0), "light")
box("mind_bezel", (6.5, 5.75, 11.0), (9.5, 8.75, 11.5), "socket")
for i, (px, py) in enumerate(((6.25, 5.5), (9.25, 5.5), (6.25, 8.5), (9.25, 8.5))):
    box("mind_prong_%d" % i, (px, py, 11.0), (px + 0.5, py + 0.5, 11.75), "light")
sockets["mind"] = (8.0, 7.25, 11.6)
# swept side plates (wrist to knuckles)
box("side_plate_l", (3.5, 4.5, 6.75), (4.0, 9.5, 9.75), "gold")
box("side_plate_r", (12.0, 4.5, 6.75), (12.5, 9.0, 9.75), "gold")
box("knuckle_bar", (4.0, 9.75, 6.0), (12.0, 10.75, 10.75), "gold")

# ------------------------------------------------------------------ fingers (pinky -> index) with knuckle sockets
def finger(stone, cx, lens, curl=(-22.5, -45.0)):
    hw, y, z = 0.9, 11.0, 8.25
    box(stone + "_cap", (cx - 0.95, 9.9, 10.5), (cx + 0.95, 11.6, 11.25), "light")
    box(stone + "_bezel", (cx - 0.7, 10.1, 11.25), (cx + 0.7, 11.4, 11.5), "socket")
    sockets[stone] = (cx, 10.75, 11.55)
    box(stone + "_f1", (cx - hw, y, z - 1.5), (cx + hw, y + lens[0], z + 1.5), "dark")
    box(stone + "_f1_plate", (cx - hw + 0.15, y + 0.2, z + 1.5), (cx + hw - 0.15, y + lens[0] - 0.1, z + 2.0), "gold", panel=True)
    j1 = y + lens[0]
    box(stone + "_j1", (cx - hw - 0.1, j1 - 0.25, z - 1.2), (cx + hw + 0.1, j1 + 0.35, z + 1.9), "light")
    box(stone + "_f2", (cx - hw + 0.05, j1, z - 1.35), (cx + hw - 0.05, j1 + lens[1], z + 1.35), "dark", rot=("x", curl[0], (cx, j1, z)))
    box(stone + "_f2_plate", (cx - hw + 0.2, j1 + 0.2, z + 1.35), (cx + hw - 0.2, j1 + lens[1] - 0.1, z + 1.85), "gold", rot=("x", curl[0], (cx, j1, z)))
    c, s = math.cos(math.radians(curl[0])), math.sin(math.radians(curl[0]))
    j2y, j2z = j1 + lens[1] * c, z + lens[1] * s
    box(stone + "_f3", (cx - hw + 0.15, j2y, j2z - 1.2), (cx + hw - 0.15, j2y + lens[2], j2z + 1.2), "dark", rot=("x", curl[1], (cx, j2y, j2z)))
    box(stone + "_f3_plate", (cx - hw + 0.3, j2y + 0.1, j2z + 1.2), (cx + hw - 0.3, j2y + lens[2] + 0.15, j2z + 1.7), "light", rot=("x", curl[1], (cx, j2y, j2z)))


finger("soul", 5.0, (2.5, 1.6, 1.3))
finger("reality", 7.0, (3.0, 2.0, 1.5))
finger("space", 9.0, (3.25, 2.25, 1.6))
finger("power", 11.0, (3.0, 2.0, 1.5))

# ------------------------------------------------------------------ thumb (Time)
ox, oy, oz, th = 12.0, 4.5, 8.25, -22.5
box("thumb_base", (ox - 0.5, oy - 0.5, oz - 1.75), (ox + 1.0, oy + 2.0, oz + 1.75), "gold")
box("thumb_1", (ox, oy, oz - 1.5), (ox + 2.0, oy + 4.0, oz + 1.5), "dark", rot=("z", th, (ox, oy, oz)))
box("thumb_1_plate", (ox + 0.2, oy + 0.4, oz + 1.5), (ox + 1.8, oy + 3.8, oz + 2.0), "gold", rot=("z", th, (ox, oy, oz)), panel=True)
tx, ty, _ = rot_pt((ox + 1.0, oy + 4.0, oz), "z", th, (ox, oy, oz))
box("thumb_j", (tx - 1.05, ty - 0.3, oz - 1.3), (tx + 1.05, ty + 0.3, oz + 1.9), "light")
box("thumb_2", (tx - 0.9, ty - 0.1, oz - 1.25), (tx + 0.9, ty + 2.1, oz + 1.25), "dark", rot=("z", -22.5, (tx, ty, oz)))
box("thumb_2_plate", (tx - 0.65, ty + 0.1, oz + 1.25), (tx + 0.65, ty + 2.0, oz + 1.75), "light", rot=("z", -22.5, (tx, ty, oz)))
gx, gy, _ = rot_pt((ox + 1.0, oy + 2.0, oz), "z", th, (ox, oy, oz))
box("time_bezel", (gx - 0.85, gy - 0.85, 10.0), (gx + 0.85, gy + 0.85, 10.3), "socket", rot=("z", th, (gx, gy, 10.0)))
sockets["time"] = (gx, gy, 10.45)

# ------------------------------------------------------------------ texture painting + UV packing
FACES = ("north", "east", "south", "west", "up", "down")


def face_size(e, face):
    dx, dy, dz = (e["to"][i] - e["from"][i] for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}[face]


def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def paint(img, x0, y0, w, h, e, face, rnd):
    base, li, dk = MAT[e["mat"]]
    shade = {"up": 1.12, "down": 0.62}.get(face, 1.0)
    px = img.load()
    for j in range(h):
        for i in range(w):
            t = j / max(1, h - 1)
            c = lerp(li, base, min(1, 0.25 + t * 0.9)) if face not in ("up", "down") else base
            n = rnd.uniform(-1, 1) * 10 + math.sin((j + rnd.random()) * 1.7) * 4  # brushed streaks
            c = tuple(max(0, min(255, int((v + n) * shade))) for v in c)
            # bevel: light top/left edge, dark bottom/right edge
            if j == 0 or i == 0: c = lerp(c, li, 0.6)
            if j == h - 1 or i == w - 1: c = lerp(c, dk, 0.65)
            if e["mat"] == "socket":
                d = min(i, j, w - 1 - i, h - 1 - j)
                c = lerp(li, dk, 0.2) if d == 0 else (lerp(base, dk, 0.5) if d == 1 else base)
            px[x0 + i, y0 + j] = c + (255,)
    if e["panel"] and w >= 10 and h >= 10 and face in ("south", "north", "up"):  # engraved inset panel
        for i in range(2, w - 2):
            px[x0 + i, y0 + 2] = lerp(px[x0 + i, y0 + 2][:3], dk, 0.7) + (255,)
            px[x0 + i, y0 + h - 3] = lerp(px[x0 + i, y0 + h - 3][:3], li, 0.5) + (255,)
        for j in range(2, h - 2):
            px[x0 + 2, y0 + j] = lerp(px[x0 + 2, y0 + j][:3], dk, 0.7) + (255,)
            px[x0 + w - 3, y0 + j] = lerp(px[x0 + w - 3, y0 + j][:3], li, 0.5) + (255,)
        if w >= 16 and h >= 16:  # chevron engraving
            for k in range(4, min(w, h) // 2 - 1):
                for q in (k, w - 1 - k):
                    yy = y0 + h // 2 + (k - 4) // 2
                    if 0 <= q < w: px[x0 + q, yy] = lerp(px[x0 + q, yy][:3], dk, 0.45) + (255,)
    if e["rivets"] and w >= 12 and h >= 12 and face == "south":
        for (i, j) in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
            px[x0 + i, y0 + j] = li + (255,)
            px[x0 + i + 1, y0 + j + 1] = dk + (255,)


def build():
    rnd = random.Random(11)
    img = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    x = y = row = 0
    out = []
    for e in els:
        faces = {}
        for f in FACES:
            fw, fh = face_size(e, f)
            w, h = max(1, round(fw * K)), max(1, round(fh * K))
            if x + w > TEX: x, y, row = 0, y + row, 0
            if y + h > TEX: raise SystemExit("texture full")
            paint(img, x, y, w, h, e, f, rnd)
            u = (x * 16 / TEX, y * 16 / TEX, (x + w) * 16 / TEX, (y + h) * 16 / TEX)
            faces[f] = {"uv": [round(v, 4) for v in u], "texture": "#all"}
            x += w
            row = max(row, h)
        o = {"name": e["name"], "from": [round(v, 4) for v in e["from"]], "to": [round(v, 4) for v in e["to"]], "faces": faces}
        if "rotation" in e: o["rotation"] = e["rotation"]
        out.append(o)
    model = {"credit": "tools/visual/gauntlet_gen.py", "texture_size": [TEX, TEX],
             "textures": {"particle": "infinity:item/gauntlet/base", "all": "infinity:item/gauntlet/base"}, "elements": out}
    return model, img


def preview(model, img, path):
    """Painter's-algorithm preview: 3/4 view of the back and a side view, faces textured by averaging their region."""
    views = [(-28, 18), (-90, 8), (150, 15)]
    S = 360
    sheet = Image.new("RGBA", (S * len(views), S), (20, 20, 28, 255))
    for vi, (yaw, pitch) in enumerate(views):
        cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
        cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
        def tf(p):
            x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
            x, z = x * cy + z * sy, -x * sy + z * cy
            y, z = y * cp - z * sp, y * sp + z * cp
            return (S / 2 + x * 17, S / 2 - y * 17, z)
        polys = []
        for e in model["elements"]:
            f, t = e["from"], e["to"]
            corners = {
                "north": [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
                "south": [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
                "east": [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
                "west": [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
                "up": [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
                "down": [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
            }
            for fn, pts in corners.items():
                if "rotation" in e:
                    r = e["rotation"]; pts = [rot_pt(p, r["axis"], r["angle"], r["origin"]) for p in pts]
                q = [tf(p) for p in pts]
                area = sum(q[i][0] * q[(i + 1) % 4][1] - q[(i + 1) % 4][0] * q[i][1] for i in range(4))
                if area >= 0: continue
                u = e["faces"][fn]["uv"]
                box_ = [int(v * TEX / 16) for v in u]
                reg = img.crop((box_[0], box_[1], max(box_[0] + 1, box_[2]), max(box_[1] + 1, box_[3])))
                polys.append((sum(p[2] for p in q) / 4, q, reg))
        d = ImageDraw.Draw(sheet)
        for _, q, reg in sorted(polys, key=lambda p: -p[0]):
            col = reg.resize((1, 1), Image.BOX).getpixel((0, 0))
            d.polygon([(p[0] + vi * S, p[1]) for p in q], fill=col, outline=tuple(int(c * 0.7) for c in col[:3]))
    sheet.save(path)


if __name__ == "__main__":
    model, img = build()
    with open(os.path.join(ROOT, "models", "item", "gauntlet", "base.json"), "w") as fh:
        json.dump(model, fh, indent=1)
    img.save(os.path.join(ROOT, "textures", "item", "gauntlet", "base.png"))
    for k, (x, y, z) in sockets.items():
        print('GAUNTLET_SOCKETS.put("%s", new float[]{%.4fF, %.4fF, %.4fF});' % (k, x / 16, y / 16, z / 16))
    if len(sys.argv) > 1: preview(model, img, sys.argv[1])
