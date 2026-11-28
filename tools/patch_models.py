import os, re
p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "gen_assets.py")
s = open(p, encoding="utf-8").read()

# ---- extra detail textures
s = s.replace('''textures = {''', '''def tex_brass():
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
    "block/detail_brass": tex_brass, "block/detail_dark": tex_dark, "block/detail_led": tex_led,''', 1)
s = s.replace('    "block/radar_base": tex_radar_base, "block/radar_dish": tex_radar_dish, ', '    ')

# ---- model section
a = s.index("def box(frm, to, tex_all=None, faces=None):")
b = s.index("def bs(name, obj):")
new_models = '''def box(frm, to, tex_all=None, faces=None, rot=None, uvs=None):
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

# --- coax junction: dark core with brass collars on all six faces
model("antenna_coax", T_ALL, [
    box([6, 6, 6], [10, 10, 10], "dark"),
    box([5, 5, 0], [11, 11, 3], "brass"), box([5, 5, 13], [11, 11, 16], "brass"),
    box([0, 5, 5], [3, 11, 11], "brass"), box([13, 5, 5], [16, 11, 11], "brass"),
    box([5, 0, 5], [11, 3, 11], "brass"), box([5, 13, 5], [11, 16, 11], "brass"),
    box([6.5, 6.5, 3], [9.5, 9.5, 6], "dark"), box([6.5, 6.5, 10], [9.5, 9.5, 13], "dark"),
])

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

'''
s = s[:a] + new_models + s[b:]

# ---- remove radar leftovers
s = s.replace('for n in ("radar", "antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial"):\n    bs(n,',
              'for n in ("antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial"):\n    bs(n,')
s = s.replace('for n in ("radio", "radar", "antenna_tuner",', 'for n in ("radio", "antenna_tuner",')
s = s.replace('for n in ("radar", "antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish"):\n    drop(n)',
              'for n in ("antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish"):\n    drop(n)')
s = re.sub(r'shaped\("radar".*\n', '', s)
s = s.replace('{"values": [f"{MOD}:radio", f"{MOD}:radar"] +', '{"values": [f"{MOD}:radio"] +')
open(p, "w", encoding="utf-8").write(s)
print("models patched")
