#!/usr/bin/env python3
"""Generates textures, models, blockstates, lang, recipes and loot tables for Create RF.
Run from the project root:  python tools/gen_assets.py
"""
import json, os, struct, zlib, random

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main")
A = os.path.join(ROOT, "resources", "assets", "createrf")
D = os.path.join(ROOT, "resources", "data", "createrf")
MOD = "createrf"


def w(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if isinstance(data, bytes):
        with open(path, "wb") as f:
            f.write(data)
    else:
        with open(path, "w", encoding="utf-8") as f:
            f.write(data)


def js(path, obj):
    w(path, json.dumps(obj, indent=2))


# ---------------------------------------------------------------- textures
def png(path, px, W=16, H=16):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y * W + x]) for x in range(W)) for y in range(H))

    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)

    data = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    w(path, data)


def canvas(c):
    return [list(c) for _ in range(256)]


def put(px, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        px[y * 16 + x] = list(c)


def rect(px, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(px, x, y, c)


def noisy(px, seed, amt):
    r = random.Random(seed)
    for i in range(256):
        if px[i][3] == 0:
            continue
        n = r.randint(-amt, amt)
        px[i] = [max(0, min(255, px[i][0] + n)), max(0, min(255, px[i][1] + n)), max(0, min(255, px[i][2] + n)), px[i][3]]


def border(px, c):
    for i in range(16):
        put(px, i, 0, c)
        put(px, i, 15, c)
        put(px, 0, i, c)
        put(px, 15, i, c)


STEEL = (122, 132, 142, 255)
DARK = (52, 58, 66, 255)
LIGHT = (176, 186, 196, 255)
BRASS = (200, 160, 70, 255)
COPPER = (190, 110, 70, 255)
CYAN = (58, 200, 255, 255)
GREEN = (80, 230, 120, 255)
BLACK = (18, 22, 28, 255)
RED = (230, 70, 60, 255)
WHITE = (235, 240, 245, 255)


def tex_radio_side():
    p = canvas(STEEL)
    noisy(p, 1, 6)
    border(p, DARK)
    rect(p, 2, 2, 13, 3, DARK)
    rect(p, 2, 12, 13, 13, DARK)
    return p


def tex_radio_top():
    p = canvas(STEEL)
    noisy(p, 2, 6)
    border(p, DARK)
    rect(p, 6, 6, 9, 9, BRASS)
    rect(p, 7, 7, 8, 8, DARK)
    return p


def tex_radio_front():
    p = canvas(STEEL)
    noisy(p, 3, 5)
    border(p, DARK)
    rect(p, 2, 2, 8, 13, BLACK)
    for y in range(3, 13, 2):
        rect(p, 3, y, 7, y, (70, 78, 90, 255))
    rect(p, 10, 2, 13, 5, (20, 50, 40, 255))
    rect(p, 10, 3, 12, 4, GREEN)
    rect(p, 10, 8, 11, 9, BRASS)
    rect(p, 12, 8, 13, 9, BRASS)
    put(p, 11, 12, RED)
    put(p, 12, 12, CYAN)
    return p


def tex_radar_base():
    p = canvas((90, 100, 112, 255))
    noisy(p, 4, 5)
    border(p, DARK)
    for i in range(2, 14, 4):
        rect(p, i, 7, i + 1, 8, BRASS)
    return p


def tex_radar_dish():
    p = canvas((205, 210, 216, 255))
    noisy(p, 5, 7)
    border(p, (150, 156, 164, 255))
    rect(p, 7, 7, 8, 8, RED)
    return p


def tex_tuner():
    p = canvas(DARK)
    noisy(p, 6, 6)
    border(p, STEEL)
    rect(p, 3, 3, 12, 12, (30, 36, 44, 255))
    rect(p, 4, 7, 11, 8, CYAN)
    rect(p, 7, 4, 8, 11, BRASS)
    return p


def tex_coax():
    p = canvas((40, 42, 48, 255))
    noisy(p, 7, 5)
    for y in range(0, 16, 4):
        rect(p, 0, y, 15, y, (70, 74, 84, 255))
    rect(p, 6, 0, 9, 15, (60, 64, 72, 255))
    rect(p, 7, 0, 8, 15, COPPER)
    return p


def tex_mast():
    p = canvas(LIGHT)
    noisy(p, 8, 8)
    for y in range(0, 16, 5):
        rect(p, 0, y, 15, y, STEEL)
    rect(p, 0, 0, 0, 15, STEEL)
    rect(p, 15, 0, 15, 15, DARK)
    return p


def tex_coil():
    p = canvas((60, 40, 30, 255))
    for y in range(0, 16, 2):
        rect(p, 0, y, 15, y, COPPER)
        rect(p, 0, y + 1, 15, y + 1, (150, 80, 50, 255))
    noisy(p, 9, 6)
    return p


def tex_radial():
    p = canvas(LIGHT)
    noisy(p, 10, 8)
    for i in range(16):
        put(p, i, i, STEEL)
        put(p, 15 - i, i, STEEL)
    return p


def tex_element():
    p = canvas(LIGHT)
    noisy(p, 11, 8)
    rect(p, 0, 7, 15, 8, STEEL)
    rect(p, 0, 7, 15, 7, WHITE)
    return p


def tex_dish():
    p = canvas((214, 218, 224, 255))
    noisy(p, 12, 6)
    for r in (2, 5):
        for y in range(16):
            for x in range(16):
                if abs(((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 - r * 1.4) < 0.6:
                    put(p, x, y, (160, 168, 178, 255))
    rect(p, 7, 7, 8, 8, BRASS)
    return p


def item_canvas():
    return canvas((0, 0, 0, 0))


def tex_walkie():
    p = item_canvas()
    rect(p, 7, 0, 8, 5, DARK)
    rect(p, 7, 0, 7, 3, LIGHT)
    rect(p, 4, 5, 11, 15, (46, 54, 66, 255))
    rect(p, 4, 5, 11, 5, LIGHT)
    rect(p, 5, 6, 10, 8, (20, 50, 40, 255))
    rect(p, 6, 7, 9, 7, GREEN)
    for y in range(10, 14, 2):
        rect(p, 5, y, 10, y, (80, 90, 104, 255))
    rect(p, 12, 7, 12, 10, RED)
    rect(p, 4, 15, 11, 15, DARK)
    return p


def tex_programmer():
    p = item_canvas()
    rect(p, 1, 2, 14, 14, (40, 48, 60, 255))
    rect(p, 1, 2, 14, 2, LIGHT)
    rect(p, 2, 3, 13, 13, BLACK)
    rect(p, 3, 4, 5, 6, CYAN)
    rect(p, 9, 4, 11, 6, GREEN)
    rect(p, 6, 9, 8, 11, BRASS)
    rect(p, 5, 5, 8, 5, WHITE)
    rect(p, 8, 5, 8, 10, WHITE)
    rect(p, 11, 7, 12, 7, WHITE)
    rect(p, 11, 7, 11, 11, WHITE)
    return p


def tex_analyzer():
    p = item_canvas()
    rect(p, 2, 3, 13, 14, (50, 58, 70, 255))
    rect(p, 2, 3, 13, 3, LIGHT)
    rect(p, 3, 4, 12, 9, BLACK)
    for i, h in enumerate([2, 3, 5, 2, 1, 4, 2, 1, 3, 2]):
        rect(p, 3 + i, 9 - h, 3 + i, 9, GREEN if h < 5 else CYAN)
    rect(p, 4, 11, 5, 12, BRASS)
    rect(p, 7, 11, 8, 12, BRASS)
    put(p, 11, 12, RED)
    rect(p, 12, 0, 12, 3, DARK)
    return p


def tex_brass():
    p = canvas(BRASS)
    noisy(p, 21, 10)
    border(p, (150, 115, 45, 255))
    return p


def tex_dark():
    p = canvas((34, 38, 46, 255))
    noisy(p, 22, 6)
    border(p, (60, 66, 78, 255))
    return p


def tex_led():
    p = canvas((30, 34, 40, 255))
    rect(p, 2, 2, 5, 13, GREEN)
    rect(p, 7, 2, 9, 13, CYAN)
    rect(p, 11, 2, 13, 13, RED)
    return p


textures = {
    "block/detail_brass": tex_brass, "block/detail_dark": tex_dark, "block/detail_led": tex_led,
    "block/radio_side": tex_radio_side, "block/radio_top": tex_radio_top, "block/radio_front": tex_radio_front,
    "block/antenna_tuner": tex_tuner,
    "block/antenna_coax": tex_coax, "block/antenna_mast": tex_mast, "block/antenna_coil": tex_coil,
    "block/antenna_radial": tex_radial, "block/antenna_element": tex_element, "block/antenna_dish": tex_dish,
    "item/walkie_talkie": tex_walkie, "item/node_programmer": tex_programmer, "item/spectrum_analyzer": tex_analyzer,
}
for name, fn in textures.items():
    png(os.path.join(A, "textures", name + ".png"), fn())


# ---------------------------------------------------------------- models
def tx(n):
    return f"{MOD}:block/{n}"


def uv(frm, to, f):
    x0, y0, z0 = frm
    x1, y1, z1 = to
    if f in ("north", "south"):
        return [x0, 16 - y1, x1, 16 - y0]
    if f in ("east", "west"):
        return [z0, 16 - y1, z1, 16 - y0]
    return [x0, z0, x1, z1]


def box(frm, to, tex_all=None, faces=None, rot=None, uvs=None):
    e = {"from": list(frm), "to": list(to), "faces": {}}
    for f in ("north", "south", "east", "west", "up", "down"):
        t = (faces or {}).get(f, tex_all)
        if t is None:
            continue
        face = {"texture": "#" + t, "uv": (uvs or {}).get(f) or uv(frm, to, f)}
        e["faces"][f] = face
    if rot:
        e["rotation"] = rot
    return e


def model(name, textures_, elements):
    js(os.path.join(A, "models", "block", name + ".json"),
       {"textures": {"particle": next(iter(textures_.values())), **textures_}, "elements": elements})


T_ALL = {"brass": tx("detail_brass"), "dark": tx("detail_dark"), "led": tx("detail_led"), "mast": tx("antenna_mast"),
         "coil": tx("antenna_coil"), "steel": tx("radio_side"), "top": tx("radio_top"), "front": tx("radio_front")}

# --- portable radio: feet, raised front panel, recessed top deck, handle, knobs, whip on a ferrule
model("radio", T_ALL, [
    box([2, 1, 3], [14, 8, 13], faces={"north": "steel", "south": "steel", "east": "steel", "west": "steel", "down": "dark", "up": "steel"}),
    box([2.5, 1.5, 2.5], [13.5, 7.5, 3], faces={"north": "front", "east": "dark", "west": "dark", "up": "dark", "down": "dark", "south": "dark"},
        uvs={"north": [0, 0, 16, 16]}),
    box([2, 8, 3], [14, 9, 13], faces={"up": "top", "north": "dark", "south": "dark", "east": "dark", "west": "dark"}),
    box([2, 0, 3], [4.5, 1, 5.5], "dark"), box([11.5, 0, 3], [14, 1, 5.5], "dark"),
    box([2, 0, 10.5], [4.5, 1, 13], "dark"), box([11.5, 0, 10.5], [14, 1, 13], "dark"),
    box([4, 9, 7], [5.5, 12, 9], "brass"), box([10.5, 9, 7], [12, 12, 9], "brass"), box([4, 12, 7], [12, 13.5, 9], "brass"),
    box([6.5, 9, 4.5], [8.5, 11, 6.5], "dark"), box([9.5, 9, 4.5], [11.5, 11, 6.5], "brass"),
    box([3.5, 9, 4.5], [5.5, 9.6, 6.5], faces={"up": "led", "north": "dark", "south": "dark", "east": "dark", "west": "dark"}),
    box([6.5, 9, 10], [9, 10.5, 12.5], "dark"), box([7.25, 10.5, 10.75], [8.25, 16, 11.75], "mast"),
])

# --- tuner: weighted base, body, input terminals, trimmer knobs, status LEDs
model("antenna_tuner", T_ALL, [
    box([3, 0, 3], [13, 2, 13], "dark"),
    box([4, 2, 4], [12, 9, 12], "steel"),
    box([4.5, 4, 3.4], [11.5, 7, 4], faces={"north": "led", "south": "dark", "east": "dark", "west": "dark", "up": "dark", "down": "dark"},
        uvs={"north": [0, 4, 16, 12]}),
    box([2, 4, 7], [4, 6, 9], "brass"), box([12, 4, 7], [14, 6, 9], "brass"),
    box([5.5, 9, 5.5], [7.5, 11, 7.5], "dark"), box([8.5, 9, 8.5], [10.5, 11, 10.5], "brass"),
    box([5, 9, 9], [7, 9.8, 11], "brass"), box([7, 11, 6], [7.6, 12.5, 7], "led"),
])

# --- coax: a slim cable. Core always drawn, one arm per connected side (multipart blockstate)
model("antenna_coax_core", T_ALL, [box([6, 6, 6], [10, 10, 10], "dark"), box([5.5, 5.5, 7.25], [10.5, 10.5, 8.75], "brass"),
                                   box([7.25, 5.5, 5.5], [8.75, 10.5, 10.5], "brass")])
model("antenna_coax_arm", T_ALL, [box([6.5, 6.5, 0], [9.5, 9.5, 6], "dark"), box([5.75, 5.75, 0], [10.25, 10.25, 1.5], "brass")])
model("antenna_coax_item", T_ALL, [box([6, 6, 6], [10, 10, 10], "dark"), box([5.5, 5.5, 7.25], [10.5, 10.5, 8.75], "brass"),
                                   box([6.5, 6.5, 0], [9.5, 9.5, 6], "dark"), box([5.75, 5.75, 0], [10.25, 10.25, 1.5], "brass"),
                                   box([6.5, 6.5, 10], [9.5, 9.5, 16], "dark"), box([5.75, 5.75, 14.5], [10.25, 10.25, 16], "brass")])

# --- lattice mast: four legs, ring braces, diagonal cross braces
mast = [box([5.5, 0, 5.5], [7, 16, 7], "mast"), box([9, 0, 5.5], [10.5, 16, 7], "mast"),
        box([5.5, 0, 9], [7, 16, 10.5], "mast"), box([9, 0, 9], [10.5, 16, 10.5], "mast")]
for y in (0, 5.5, 11, 14.5):
    mast += [box([5.5, y, 5.5], [10.5, y + 1.5, 7], "mast"), box([5.5, y, 9], [10.5, y + 1.5, 10.5], "mast"),
             box([5.5, y, 7], [7, y + 1.5, 9], "mast"), box([9, y, 7], [10.5, y + 1.5, 9], "mast")]
for y in (1.5, 7, 12.5):
    mast += [box([6.2, y, 4.9], [9.8, y + 4, 5.5], "mast", rot={"origin": [8, y + 2, 5.2], "axis": "x", "angle": 22.5}),
             box([6.2, y, 10.5], [9.8, y + 4, 11.1], "mast", rot={"origin": [8, y + 2, 10.8], "axis": "x", "angle": -22.5})]
model("antenna_mast", T_ALL, mast)

# --- loading coil: ceramic former, copper turns, brass end caps
coil = [box([7, 0, 7], [9, 16, 9], "mast"), box([4.5, 0, 4.5], [11.5, 1.2, 11.5], "brass"), box([4.5, 14.8, 4.5], [11.5, 16, 11.5], "brass")]
y = 1.4
while y < 14.5:
    coil.append(box([4, y, 4], [12, y + 1.2, 12], "coil"))
    y += 1.9
model("antenna_coil", T_ALL, coil)

# --- ground radial: brass hub with eight wires (four rotated 45 degrees)
rad = [box([6, 0, 6], [10, 2.5, 10], "brass"), box([7, 2.5, 7], [9, 3.5, 9], "dark"),
       box([0, 0, 7.5], [16, 0.8, 8.5], "mast"), box([7.5, 0, 0], [8.5, 0.8, 16], "mast"),
       box([-3, 0, 7.6], [19, 0.8, 8.4], "mast", rot={"origin": [8, 0, 8], "axis": "y", "angle": 45}),
       box([7.6, 0, -3], [8.4, 0.8, 19], "mast", rot={"origin": [8, 0, 8], "axis": "y", "angle": 45}),
       box([0, 0, 0], [1.5, 1.5, 1.5], "dark"), box([14.5, 0, 0], [16, 1.5, 1.5], "dark"),
       box([0, 0, 14.5], [1.5, 1.5, 16], "dark"), box([14.5, 0, 14.5], [16, 1.5, 16], "dark")]
model("antenna_radial", T_ALL, rad)

# --- yagi element: boom, clamp, rod with insulated tips (4 lengths)
for i, (a_, b_) in enumerate([(4, 12), (2, 14), (1, 15), (0, 16)]):
    model(f"antenna_element_{i}", T_ALL, [
        box([6.5, 6.5, 0], [9.5, 9.5, 16], "mast"),
        box([5.5, 5.5, 6.5], [10.5, 10.5, 9.5], "brass"),
        box([a_, 7.25, 7.25], [b_, 8.75, 8.75], "steel"),
        box([a_, 7, 7], [a_ + 1, 9, 9], "dark"), box([b_ - 1, 7, 7], [b_, 9, 9], "dark"),
        box([7.4, 9.5, 7.4], [8.6, 10.5, 8.6], "dark"),
    ])

# --- dish panel: backing plate, raised rim, concave inner stages, feed horn on struts
model("antenna_dish", T_ALL, [
    box([0, 0, 14], [16, 16, 16], "steel"),
    box([0, 15, 11], [16, 16, 14], "mast"), box([0, 0, 11], [16, 1, 14], "mast"),
    box([0, 1, 11], [1, 15, 14], "mast"), box([15, 1, 11], [16, 15, 14], "mast"),
    box([1, 1, 13], [15, 15, 14], "dark"),
    box([3, 3, 12.4], [13, 13, 13], "steel"),
    box([5, 5, 11.8], [11, 11, 12.4], "mast"),
    box([7.5, 7.5, 5], [8.5, 8.5, 12], "mast"),
    box([6.5, 6.5, 3], [9.5, 9.5, 5.5], "brass"), box([7, 7, 2], [9, 9, 3], "dark"),
    box([1, 7.6, 11], [7.6, 8.4, 11.8], "mast"), box([8.4, 7.6, 11], [15, 8.4, 11.8], "mast"),
])


# --- alternator (Create): steel can with copper windings and a brass shaft through the axis
model("alternator", T_ALL, [
    box([3, 2, 3], [13, 14, 13], "steel"),
    box([2.5, 4, 2.5], [13.5, 6, 13.5], "coil"), box([2.5, 7, 2.5], [13.5, 9, 13.5], "coil"), box([2.5, 10, 2.5], [13.5, 12, 13.5], "coil"),
    box([4, 14, 4], [12, 15, 12], "dark"), box([4, 1, 4], [12, 2, 12], "dark"),
    box([6, 0, 6], [10, 16, 10], "brass"),
    box([7, 15, 7], [9, 16, 9], "dark"),
])


# --- helix: copper turns around a spine, ground plane at the back (model along Z, pointing north)
hel = [box([7.25, 7.25, 0], [8.75, 8.75, 14], "dark"), box([2, 2, 14], [14, 14, 16], "brass"), box([6, 6, 13, ], [10, 10, 14], "dark")]
for i in range(13):
    side = i % 4
    z = 0.5 + i
    if side == 0:
        hel.append(box([4, 10.5, z], [12, 12, z + 1.1], "coil"))
    elif side == 1:
        hel.append(box([10.5, 4, z], [12, 12, z + 1.1], "coil"))
    elif side == 2:
        hel.append(box([4, 4, z], [12, 5.5, z + 1.1], "coil"))
    else:
        hel.append(box([4, 4, z], [5.5, 12, z + 1.1], "coil"))
model("antenna_helix", T_ALL, hel)

# --- discone: feed, cone of stacked discs, rim, top disc with spokes
dc = [box([6.5, 0, 6.5], [9.5, 1.5, 9.5], "brass"), box([7.25, 1.5, 7.25], [8.75, 4, 8.75], "dark")]
for i in range(8):
    w_ = 2.5 + i * 1.3
    dc.append(box([8 - w_ / 2, 2 + i * 1.3, 8 - w_ / 2], [8 + w_ / 2, 3.2 + i * 1.3, 8 + w_ / 2], "mast"))
dc += [box([4.5, 12.5, 4.5], [11.5, 13.5, 11.5], "steel"), box([7.4, 13.5, 7.4], [8.6, 16, 8.6], "mast"),
       box([1.5, 14, 7.5], [14.5, 14.7, 8.5], "mast"), box([7.5, 14, 1.5], [8.5, 14.7, 14.5], "mast")]
model("antenna_discone", T_ALL, dc)

# --- magnetic loop: octagonal copper ring in the XY plane, capacitor box underneath
lp = [box([4.5, 13.5, 7.25], [11.5, 15, 8.75], "coil"), box([4.5, 1, 7.25], [11.5, 2.5, 8.75], "coil"),
      box([1, 4.5, 7.25], [2.5, 11.5, 8.75], "coil"), box([13.5, 4.5, 7.25], [15, 11.5, 8.75], "coil")]
for cx, cy, ang in ((3.2, 12.8, -45), (12.8, 12.8, 45), (3.2, 3.2, 45), (12.8, 3.2, -45)):
    lp.append(box([cx - 2.2, cy - 0.75, 7.25], [cx + 2.2, cy + 0.75, 8.75], "coil", rot={"origin": [cx, cy, 8], "axis": "z", "angle": ang}))
lp += [box([6, 0, 6.5], [10, 2, 9.5], "brass"), box([7.25, 2, 7.25], [8.75, 4, 8.75], "dark"),
       box([7.25, 4, 7.4], [8.75, 5, 8.6], "brass")]
model("antenna_loop", T_ALL, lp)

# --- patch panel: backplate, dielectric, copper patch, feed pin, corner screws
ph = [box([1, 1, 13.5], [15, 15, 16], "steel"), box([1.5, 1.5, 12.5], [14.5, 14.5, 13.5], "dark"),
      box([3.5, 3.5, 12, ], [12.5, 12.5, 12.6], "brass"), box([7.4, 7.4, 10.5], [8.6, 8.6, 12], "brass")]
for x in (1.5, 13):
    for y in (1.5, 13):
        ph.append(box([x, y, 12.2], [x + 1.5, y + 1.5, 13.5], "mast"))
model("antenna_patch", T_ALL, ph)

# --- phased array: backplate, 4x4 grid of radiating elements, T/R electronics, corner posts
ar = [box([0.5, 0.5, 13], [15.5, 15.5, 16], "steel"), box([1, 1, 12, ], [15, 15, 13], "dark")]
for ix in range(4):
    for iy in range(4):
        x0 = 1.8 + ix * 3.4
        y0 = 1.8 + iy * 3.4
        ar.append(box([x0, y0, 11.4], [x0 + 2.4, y0 + 2.4, 12], "brass"))
        ar.append(box([x0 + 0.8, y0 + 0.8, 10.6], [x0 + 1.6, y0 + 1.6, 11.4], "coil"))
ar += [box([0, 0, 10.5], [1, 1, 16], "mast"), box([15, 0, 10.5], [16, 1, 16], "mast"),
       box([0, 15, 10.5], [1, 16, 16], "mast"), box([15, 15, 10.5], [16, 16, 16], "mast")]
model("antenna_array", T_ALL, ar)

# --- surveillance horn: waveguide throat, flange, four flaring wall rings, lip
hn = [box([5.5, 5.5, 13], [10.5, 10.5, 16], "dark"), box([4.5, 4.5, 12.5], [11.5, 11.5, 13.5], "brass")]
for k in range(4):
    half = 3.2 + k * 1.5
    z0 = 12.5 - 3 * k - 3
    z1 = z0 + 3
    lo, hi = 8 - half, 8 + half
    hn += [box([lo, lo, z0], [hi, lo + 1, z1], "steel"), box([lo, hi - 1, z0], [hi, hi, z1], "steel"),
           box([lo, lo + 1, z0], [lo + 1, hi - 1, z1], "mast"), box([hi - 1, lo + 1, z0], [hi, hi - 1, z1], "mast")]
hn += [box([0.5, 0.5, 0], [15.5, 1.5, 1], "brass"), box([0.5, 14.5, 0], [15.5, 15.5, 1], "brass"),
       box([0.5, 1.5, 0], [1.5, 14.5, 1], "brass"), box([14.5, 1.5, 0], [15.5, 14.5, 1], "brass")]
model("antenna_horn", T_ALL, hn)

def bs(name, obj):
    js(os.path.join(A, "blockstates", name + ".json"), obj)


rot = {"north": 0, "east": 90, "south": 180, "west": 270}
bs("radio", {"variants": {f"facing={f}": {"model": f"{MOD}:block/radio", "y": y} for f, y in rot.items()}})
for n in ("antenna_tuner", "antenna_mast", "antenna_coil", "antenna_radial"):
    bs(n, {"variants": {"": {"model": f"{MOD}:block/{n}"}}})
arm_rot = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
bs("antenna_coax", {"multipart": [{"apply": {"model": f"{MOD}:block/antenna_coax_core"}}] + [
    {"when": {d: "true"}, "apply": {"model": f"{MOD}:block/antenna_coax_arm", **r}} for d, r in arm_rot.items()]})
el = {}
for f in ("north", "east", "south", "west", "up", "down"):
    y = rot.get(f, 0)
    for s in range(32):
        v = {"model": f"{MOD}:block/antenna_element_{min(3, s // 8)}"}
        if y:
            v["y"] = y
        el[f"facing={f},size={s}"] = v
bs("antenna_element", {"variants": el})
_fr = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
for _n in ("antenna_helix", "antenna_patch", "antenna_loop", "antenna_array", "antenna_horn"):
    bs(_n, {"variants": {f"facing={f}": {"model": f"{MOD}:block/{_n}", **r} for f, r in _fr.items()}})
bs("antenna_discone", {"variants": {"": {"model": f"{MOD}:block/antenna_discone"}}})
bs("alternator", {"variants": {"axis=y": {"model": f"{MOD}:block/alternator"}, "axis=x": {"model": f"{MOD}:block/alternator", "x": 90, "y": 90}, "axis=z": {"model": f"{MOD}:block/alternator", "x": 90}}})
dish = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
bs("antenna_dish", {"variants": {f"facing={f}": {"model": f"{MOD}:block/antenna_dish", **r} for f, r in dish.items()}})

for n in ("radio", "antenna_tuner", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_dish"):
    js(os.path.join(A, "models", "item", n + ".json"), {"parent": f"{MOD}:block/{n}"})
for _n in ("antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch", "antenna_array", "antenna_horn"):
    js(os.path.join(A, "models", "item", _n + ".json"), {"parent": f"{MOD}:block/{_n}"})
js(os.path.join(A, "models", "item", "alternator.json"), {"parent": f"{MOD}:block/alternator"})
js(os.path.join(A, "models", "item", "antenna_coax.json"), {"parent": f"{MOD}:block/antenna_coax_item"})
js(os.path.join(A, "models", "item", "antenna_element.json"), {"parent": f"{MOD}:block/antenna_element_1"})
for n in ("walkie_talkie", "spectrum_analyzer", "node_programmer"):
    js(os.path.join(A, "models", "item", n + ".json"),
       {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{n}"}})

# ---------------------------------------------------------------- lang
lang = {
    "block.createrf.radio": "Portable Radio",
    "block.createrf.antenna_tuner": "Antenna Tuner", "block.createrf.antenna_coax": "Coax Feedline",
    "block.createrf.antenna_mast": "Antenna Mast", "block.createrf.antenna_coil": "Loading Coil",
    "block.createrf.antenna_radial": "Ground Radial", "block.createrf.antenna_element": "Yagi Element",
    "block.createrf.antenna_dish": "Dish Panel", "block.createrf.alternator": "Alternator", "block.createrf.antenna_helix": "Helix Antenna", "block.createrf.antenna_discone": "Discone Antenna", "block.createrf.antenna_loop": "Magnetic Loop", "block.createrf.antenna_patch": "Patch Panel", "block.createrf.antenna_array": "Phased Array Panel", "block.createrf.antenna_horn": "Surveillance Horn",
    "item.createrf.walkie_talkie": "Walkie-Talkie", "item.createrf.node_programmer": "Node Programmer", "screen.createrf.nodes": "Node Programmer", "key.createrf.nodes": "Open node programmer", "tooltip.createrf.programmer": "Use or press N: visual editor that writes Lua for CC: Tweaked computers.", "item.createrf.spectrum_analyzer": "Spectrum Analyzer",
    "itemGroup.createrf": "Create RF",
    "message.createrf.element_length": "Element length: %s m",
    "message.createrf.no_power": "No power: charge the radio (FE)",
    "message.createrf.sent": "Transmitted, heard by %s receiver(s)",
    "message.createrf.rx_on": "Receiver ON", "message.createrf.rx_off": "Receiver muted",
    "tooltip.createrf.walkie": "Use: tune. Sneak+Use: mute/unmute. V: push-to-talk.",
    "tooltip.createrf.analyzer": "Use: trace around the walkie frequency. Sneak+Use: full 3 Hz-300 GHz survey.",
    "tooltip.createrf.analyzer_beam": "Use on an antenna or radio: show its beam in the world.",
    "screen.createrf.radio": "Radio", "screen.createrf.tuner": "Antenna Tuner", "screen.createrf.ptt": "Push to talk",
    "screen.createrf.ptt_hint": "type a transmission and press Enter",
    "key.createrf.ptt": "Push to talk (walkie-talkie)", "key.categories.createrf": "Create RF",
}

# ---- ponder text, parsed from RfScenes.java so the Java file stays the single source of truth
import re
scenes_src = open(os.path.join(ROOT, "java", "com", "createrf", "compat", "ponder", "RfScenes.java"), encoding="utf-8").read()
lit = r'"((?:[^"\\]|\\.)*)"'
for m in re.finditer(r"public static void \w+\(SceneBuilder scene, SceneBuildingUtil util\) \{(.*?)\n    \}\n", scenes_src, re.S):
    body = m.group(1)
    t = re.search(r'scene\.title\("([^"]+)",\s*' + lit + r"\)", body)
    sid, title = t.group(1), t.group(2)
    lang[f"createrf.ponder.{sid}.header"] = title
    for i, tx_ in enumerate(re.findall(r"\.text\(" + lit + r"\)", body), start=1):
        lang[f"createrf.ponder.{sid}.text_{i}"] = tx_
lang["createrf.ponder.tag.radio_frequency"] = "Radio Frequency"
lang["createrf.ponder.tag.radio_frequency.description"] = "Radios, antennas and instruments that simulate real radio propagation"
js(os.path.join(A, "lang", "en_us.json"), lang)


# ---------------------------------------------------------------- loot
def drop(name):
    js(os.path.join(D, "loot_table", "blocks", name + ".json"),
       {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
                                              "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


for n in ("antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish", "antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch", "antenna_array", "antenna_horn"):
    drop(n)
js(os.path.join(D, "loot_table", "blocks", "radio.json"),
   {"type": "minecraft:block", "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [
       {"type": "minecraft:item", "name": f"{MOD}:radio", "functions": [
           {"function": "minecraft:copy_components", "source": "block_entity",
            "include": [f"{MOD}:radio_settings", f"{MOD}:energy"]}]}]}]})


COND = [{"type": "neoforge:mod_loaded", "modid": "create"}]
js(os.path.join(D, "loot_table", "blocks", "alternator.json"),
   {"neoforge:conditions": COND, "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:alternator"}],
                                                                        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
js(os.path.join(D, "recipe", "alternator.json"),
   {"neoforge:conditions": COND, "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["ICI", "CSC", "ICI"],
    "key": {"I": {"item": "minecraft:iron_ingot"}, "C": {"item": "minecraft:copper_ingot"}, "S": {"item": "create:shaft"}},
    "result": {"id": f"{MOD}:alternator", "count": 1}})

# ---------------------------------------------------------------- recipes
def shaped(name, pattern, key, out, count=1):
    js(os.path.join(D, "recipe", name + ".json"),
       {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
        "key": {k: {"item": v} for k, v in key.items()}, "result": {"id": out, "count": count}})


I, C, R, Q, L = "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:redstone", "minecraft:quartz", "minecraft:lightning_rod"
shaped("radio", ["ILI", "CRC", "III"], {"I": I, "L": L, "C": C, "R": R}, f"{MOD}:radio")
shaped("walkie_talkie", [" L ", "IRI", "ICI"], {"I": I, "L": L, "C": C, "R": R}, f"{MOD}:walkie_talkie")
shaped("spectrum_analyzer", ["QGQ", "IRI", "III"], {"Q": Q, "G": "minecraft:glass_pane", "I": I, "R": R}, f"{MOD}:spectrum_analyzer")
shaped("antenna_tuner", ["CCC", "IRI", "III"], {"C": C, "I": I, "R": R}, f"{MOD}:antenna_tuner")
shaped("antenna_coax", ["WWW", "CCC", "WWW"], {"W": "minecraft:white_wool", "C": C}, f"{MOD}:antenna_coax", 6)
shaped("antenna_mast", ["I", "I", "I"], {"I": I}, f"{MOD}:antenna_mast", 4)
shaped("antenna_coil", ["CCC", "CIC", "CCC"], {"C": C, "I": I}, f"{MOD}:antenna_coil", 2)
shaped("antenna_radial", ["CC"], {"C": C}, f"{MOD}:antenna_radial", 2)
shaped("antenna_element", ["ICI"], {"I": I, "C": C}, f"{MOD}:antenna_element", 2)
shaped("antenna_helix", ["C C", " I ", "C C"], {"I": I, "C": C}, f"{MOD}:antenna_helix", 2)
shaped("antenna_discone", [" I ", "ICI", "III"], {"I": I, "C": C}, f"{MOD}:antenna_discone")
shaped("antenna_loop", ["CCC", "C C", "CCC"], {"C": C}, f"{MOD}:antenna_loop")
shaped("antenna_patch", ["ICI", "CCC"], {"I": I, "C": C}, f"{MOD}:antenna_patch", 2)
shaped("antenna_array", ["CRC", "ICI", "III"], {"I": I, "C": C, "R": R}, f"{MOD}:antenna_array", 2)
shaped("antenna_horn", [" I ", "ICI", "III"], {"I": I, "C": C}, f"{MOD}:antenna_horn")
shaped("node_programmer", ["PGP", "CRC", "III"], {"P": "minecraft:paper", "G": "minecraft:glass_pane", "C": C, "R": R, "I": I}, f"{MOD}:node_programmer")
shaped("antenna_dish", ["III", "ICI", " I "], {"I": I, "C": C}, f"{MOD}:antenna_dish", 2)

# ---------------------------------------------------------------- tags
parts = ["antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish", "antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch", "antenna_array", "antenna_horn"]
js(os.path.join(D, "tags", "block", "antenna_parts.json"), {"values": [f"{MOD}:{p}" for p in parts]})
js(os.path.join(ROOT, "resources", "data", "minecraft", "tags", "block", "mineable", "pickaxe.json"),
   {"values": [f"{MOD}:radio"] + [f"{MOD}:{p}" for p in parts] + [{"id": f"{MOD}:alternator", "required": False}]})

# ---------------------------------------------------------------- example RF material override (data-pack format)
js(os.path.join(D, "rf_materials", "reinforced_examples.json"), {
    "blocks": ["minecraft:obsidian", "minecraft:crying_obsidian"],
    "epsR": 7.5, "sigma": 0.02, "roughness": 0.05, "scatter": 1.5})

w(os.path.join(ROOT, "resources", "pack.mcmeta"), json.dumps({"pack": {"description": "Create RF resources", "pack_format": 34}}))
print("assets generated")
