#!/usr/bin/env python3
"""Writes the Ponder schematics (vanilla structure .nbt) used by RfScenes.java.
Run from the project root:  python tools/gen_ponder.py
"""
import gzip, os, struct

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "createrf", "ponder")


# ---------------------------------------------------------------- minimal NBT writer
def _s(v):
    b = v.encode("utf-8")
    return struct.pack(">H", len(b)) + b


class Tag:
    def __init__(self, tid, payload):
        self.tid, self.payload = tid, payload


def Int(v): return Tag(3, struct.pack(">i", v))
def Str(v): return Tag(8, _s(v))
def Compound(d): return Tag(10, b"".join(bytes([t.tid]) + _s(k) + t.payload for k, t in d.items()) + b"\x00")


def List(items, tid=None):
    if not items:
        return Tag(9, b"\x00" + struct.pack(">i", 0))
    tid = items[0].tid
    return Tag(9, bytes([tid]) + struct.pack(">i", len(items)) + b"".join(i.payload for i in items))


def write(name, size, blocks):
    """blocks: {(x,y,z): (block_name, {prop: value})}"""
    palette, index, out = [], {}, []
    for pos, (n, props) in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][0], kv[0][2])):
        key = (n, tuple(sorted((props or {}).items())))
        if key not in index:
            index[key] = len(palette)
            d = {"Name": Str(n)}
            if props:
                d["Properties"] = Compound({k: Str(v) for k, v in props.items()})
            palette.append(Compound(d))
        out.append(Compound({"pos": List([Int(pos[0]), Int(pos[1]), Int(pos[2])]), "state": Int(index[key])}))
    root = Compound({"size": List([Int(size[0]), Int(size[1]), Int(size[2])]), "palette": List(palette),
                     "blocks": List(out), "entities": List([]), "DataVersion": Int(3955)})
    os.makedirs(OUT, exist_ok=True)
    with gzip.open(os.path.join(OUT, name + ".nbt"), "wb") as f:
        f.write(b"\x0a" + _s("") + root.payload)


# ---------------------------------------------------------------- helpers
def plate(n, blocks, block="minecraft:smooth_stone"):
    for x in range(n):
        for z in range(n):
            blocks[(x, 0, z)] = (block, None)


def rf(name, **props):
    return (f"createrf:{name}", {k: str(v) for k, v in props.items()} or None)


def radio(facing="south"): return rf("radio", facing=facing)
def mast(): return rf("antenna_mast", facing="north", size=0)
def coil(): return rf("antenna_coil", facing="north", size=0)
def radial(): return rf("antenna_radial", facing="north", size=0)
def coax(): return rf("antenna_coax", facing="north", size=0, east="true", west="true", north="false", south="false", up="false", down="false")
def tuner(): return rf("antenna_tuner", facing="north", size=0)
def element(facing, size): return rf("antenna_element", facing=facing, size=size)
def dish(facing): return rf("antenna_dish", facing=facing, size=0)


# ---------------------------------------------------------------- 1. radio
b = {}
plate(7, b)
b[(3, 1, 3)] = radio("south")
b[(4, 1, 3)] = ("minecraft:comparator", {"facing": "east", "mode": "compare", "powered": "false"})
b[(5, 1, 3)] = ("minecraft:redstone_wire", {"east": "side", "west": "side", "north": "none", "south": "none", "power": "0"})
b[(6, 1, 3)] = ("minecraft:redstone_lamp", {"lit": "false"})
write("radio", (7, 3, 7), b)

# ---------------------------------------------------------------- 2. antenna_basics
b = {}
plate(9, b)
b[(1, 1, 4)] = radio("south")
b[(2, 1, 4)] = coax()
b[(3, 1, 4)] = coax()
b[(4, 1, 4)] = tuner()
for y in range(2, 6):
    b[(4, y, 4)] = mast()
b[(4, 6, 4)] = coil()
b[(4, 7, 4)] = mast()
b[(4, 1, 3)] = radial()
b[(4, 1, 5)] = radial()
b[(5, 1, 4)] = radial()
write("antenna_basics", (9, 9, 9), b)

# ---------------------------------------------------------------- 3. yagi
b = {}
plate(9, b)
b[(4, 1, 2)] = radio("north")
sizes = [8, 7, 6, 5, 4]
for i, z in enumerate(range(2, 7)):
    b[(4, 2, z)] = element("south", sizes[i])
write("yagi", (9, 4, 9), b)

# ---------------------------------------------------------------- 4. dish
b = {}
plate(9, b)
b[(4, 1, 4)] = radio("north")
for x in range(3, 6):
    for y in range(2, 5):
        b[(x, y, 4)] = dish("south")
write("dish", (9, 6, 9), b)

# ---------------------------------------------------------------- 5. tuner
b = {}
plate(7, b)
b[(2, 1, 3)] = radio("south")
b[(3, 1, 3)] = tuner()
for y in range(2, 6):
    b[(3, y, 3)] = mast()
write("tuner", (7, 7, 7), b)

# ---------------------------------------------------------------- 6. station (walkie / analyzer scenes)
b = {}
plate(7, b)
b[(3, 1, 3)] = radio("south")
b[(3, 2, 3)] = mast()
b[(3, 3, 3)] = mast()
b[(3, 4, 3)] = mast()
write("station", (7, 6, 7), b)

# ---------------------------------------------------------------- 6b. more_antennas
b = {}
plate(11, b)
b[(5, 1, 5)] = radio("south")
b[(5, 1, 6)] = rf("antenna_helix", facing="south", size=14)
b[(6, 1, 5)] = rf("antenna_discone", facing="north", size=0)
b[(4, 1, 5)] = rf("antenna_loop", facing="north", size=10)
b[(5, 1, 4)] = rf("antenna_patch", facing="north", size=12)
write("more_antennas", (11, 4, 11), b)

# ---------------------------------------------------------------- 6c. ground_dipole (a row of electrodes beside a radio)
b = {}
plate(13, b, "minecraft:grass_block")
b[(3, 1, 6)] = radio("south")
b[(4, 1, 6)] = rf("antenna_coax", facing="north", size=0, east="true", west="true", north="false", south="false", up="false", down="false")
b[(2, 1, 6)] = rf("antenna_ground_dipole", facing="north", size=8)
b[(11, 1, 6)] = rf("antenna_ground_dipole", facing="north", size=8)
write("ground_dipole", (13, 3, 13), b)

# ---------------------------------------------------------------- 7. link (two stations, wall with window, metal reflector)
b = {}
plate(13, b)
for x0, face in ((1, "east"), (11, "west")):
    b[(x0, 1, 6)] = radio(face)
    b[(x0, 2, 6)] = mast()
    b[(x0, 3, 6)] = mast()
    b[(x0, 4, 6)] = mast()
for y in range(1, 5):
    for z in range(2, 11):
        glass = 2 <= y <= 3 and 5 <= z <= 7
        b[(6, y, z)] = ("minecraft:glass", None) if glass else ("minecraft:white_concrete", None)
for x in range(3, 10):
    b[(x, 1, 11)] = ("minecraft:iron_block", None)
    b[(x, 2, 11)] = ("minecraft:iron_block", None)
write("link", (13, 6, 13), b)

# ---------------------------------------------------------------- 8. diy_radar (rotating dish on a radio, computer beside it)
b = {}
plate(9, b)
b[(4, 1, 4)] = radio("north")
for x in range(3, 6):
    for y in range(2, 5):
        b[(x, y, 4)] = dish("south")
b[(7, 1, 6)] = ("minecraft:crafter", {"crafting": "false", "orientation": "north_up", "triggered": "false"})
b[(7, 1, 4)] = ("minecraft:iron_block", None)
write("diy_radar", (9, 7, 9), b)

print("ponder schematics written to", os.path.normpath(OUT))
