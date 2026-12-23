"""Hunting trophies (lion, bear, boar, stag): textures, block and item models, block states and loot tables.
    python3 tools/trophies.py
Models look north (away from the wall at z = 16); everything is drawn here, nothing is taken from other mods."""
import json, os, random
from PIL import Image

R = os.path.join(os.path.dirname(__file__), "..", "src/main/resources")
A, D = R + "/assets/rebuildrome/", R + "/data/rebuildrome/"


def fur(name, base, spread=14, seed=1, streak=True):
    rnd, im = random.Random(name + str(seed)), Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            d = rnd.randint(-spread, spread) + (rnd.choice((-10, 0, 8)) if streak and (x + y // 3) % 3 == 0 else 0)
            im.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base))
    im.save(A + f"textures/block/trophy/{name}.png")


def face(name, base, rows, colours):
    """8 × 8 drawing, two pixels each; '.' = fur."""
    rnd, im = random.Random(name), Image.new("RGB", (16, 16))
    for y in range(16):
        for x in range(16):
            c = rows[y // 2][x // 2]
            b = colours.get(c, base)
            d = rnd.randint(-8, 8) if c == "." else rnd.randint(-3, 3)
            im.putpixel((x, y), tuple(max(0, min(255, v + d)) for v in b))
    im.save(A + f"textures/block/trophy/{name}.png")


def box(a, b, tex, north=None):
    f = {s: {"texture": "#" + tex, "uv": [0, 0, min(16, abs(b[0] - a[0]) if s in ("north", "south") else abs(b[2] - a[2]) if s in ("east", "west") else abs(b[0] - a[0])),
                                         min(16, abs(b[1] - a[1]) if s not in ("up", "down") else abs(b[2] - a[2]))]} for s in ("north", "south", "east", "west", "up", "down")}
    if north:
        f["north"] = {"texture": "#" + north, "uv": [0, 0, 16, 16]}
    return {"from": a, "to": b, "faces": f}


def write(p, d):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(d, f, indent=1); f.write("\n")


BOARD = [box([2, 2, 15], [14, 14, 16], "wood"), box([3, 1, 15], [13, 15, 16], "wood"), box([5, 0.5, 14.5], [11, 2, 15], "gold")]


def rot(el, axis, angle, origin):
    el["rotation"] = {"origin": origin, "axis": axis, "angle": angle}
    return el


K, W, P = (26, 20, 16), (236, 226, 200), (120, 70, 66)
os.makedirs(A + "textures/block/trophy", exist_ok=True)
fur("lion_fur", (196, 150, 84)); fur("lion_mane", (96, 56, 28), 18)
face("lion_face", (196, 150, 84), ["........", "........", ".KA..AK.", ".AA..AA.", "........", "..WWWW..", ".WWWWWW.", ".WWWWWW."], {"K": K, "W": (226, 200, 150), "A": (214, 170, 60)})
face("lion_nose", (226, 200, 150), [".KKKKKK.", ".KKKKKK.", "..KKKK..", "...KK...", "KKKKKKKK", ".W.PP.W.", ".W.PP.W.", "...PP..."], {"K": (70, 40, 34), "P": P, "W": W})
fur("bear_fur", (92, 62, 40)); fur("bear_snout", (142, 108, 74), 8)
face("bear_face", (92, 62, 40), ["........", "........", "..K..K..", "..K..K..", "........", "........", "........", "........"], {"K": K})
face("bear_nose", (142, 108, 74), [".KKKKKK.", ".KKKKKK.", "..KKKK..", "...KK...", ".KKKKKK.", ".WPPPPW.", "..PPPP..", "........"], {"K": K, "P": P, "W": W})
fur("boar_fur", (78, 62, 52), 16); fur("boar_bristle", (44, 34, 30), 12); fur("tusk", (232, 222, 196), 6, streak=False)
face("boar_face", (78, 62, 52), ["........", "........", ".K....K.", ".K....K.", "........", "........", "........", "........"], {"K": K})
face("boar_nose", (128, 92, 82), ["........", "........", ".KK..KK.", ".KK..KK.", "........", "........", "........", "........"], {"K": (50, 30, 28)})
fur("deer_fur", (150, 102, 62)); fur("antler", (182, 154, 112), 10)
face("deer_face", (150, 102, 62), ["........", "........", "K......K", "K......K", "........", "...LL...", "..LLLL..", "..LLLL.."], {"K": K, "L": (190, 150, 108)})
face("deer_nose", (190, 150, 108), ["..KKKK..", "..KKKK..", "...KK...", "........", ".KKKKKK.", "........", "........", "........"], {"K": K})

M = {
    "lion": ({"fur": "lion_fur", "mane": "lion_mane", "face": "lion_face", "nose": "lion_nose"}, [
        box([3, 2, 11], [13, 14, 15], "mane"), box([4, 1, 10], [12, 15, 14], "mane"), box([4, 3, 9], [12, 13, 11], "mane"), box([5, 4, 6], [11, 11, 10], "fur", "face"), box([6, 4, 3.5], [10, 7, 6], "fur", "nose"),
        box([3.5, 11, 8.5], [5.5, 13, 9.5], "fur"), box([10.5, 11, 8.5], [12.5, 13, 9.5], "fur"), box([6.5, 2.5, 6.5], [9.5, 4, 9], "mane")]),
    "bear": ({"fur": "bear_fur", "snout": "bear_snout", "face": "bear_face", "nose": "bear_nose"}, [
        box([4, 3, 10], [12, 13, 15], "fur"), box([4.5, 4, 6], [11.5, 11.5, 10], "fur", "face"), box([6, 4, 2.5], [10, 7.5, 6], "snout", "nose"),
        box([3.5, 11, 8.5], [6, 13.5, 9.5], "fur"), box([10, 11, 8.5], [12.5, 13.5, 9.5], "fur")]),
    "boar": ({"fur": "boar_fur", "bristle": "boar_bristle", "face": "boar_face", "nose": "boar_nose", "tusk": "tusk"}, [
        box([4, 3, 10], [12, 13, 15], "fur"), box([5, 4, 6], [11, 11, 10], "fur", "face"), box([6, 4, 1.5], [10, 7.5, 6], "fur", "nose"), box([7, 11, 7], [9, 14, 15], "bristle"),
        box([5, 4.5, 2.5], [6, 5.5, 4], "tusk"), box([10, 4.5, 2.5], [11, 5.5, 4], "tusk"), box([4.6, 5, 2.3], [5.4, 8, 3.1], "tusk"), box([10.6, 5, 2.3], [11.4, 8, 3.1], "tusk"),
        rot(box([3, 9.5, 8], [5, 12.5, 9], "bristle"), "z", 22.5, [5, 10, 8.5]), rot(box([11, 9.5, 8], [13, 12.5, 9], "bristle"), "z", -22.5, [11, 10, 8.5])]),
    "deer": ({"fur": "deer_fur", "face": "deer_face", "nose": "deer_nose", "antler": "antler"}, [
        box([5, 2, 10], [11, 10, 15], "fur"), box([5.5, 4, 5.5], [10.5, 11, 10], "fur", "face"), box([6.2, 4, 2], [9.8, 7, 5.5], "fur", "nose"),
        rot(box([2.5, 9, 8], [5.5, 10.5, 9], "fur"), "z", -22.5, [5.5, 9.5, 8.5]), rot(box([10.5, 9, 8], [13.5, 10.5, 9], "fur"), "z", 22.5, [10.5, 9.5, 8.5]),
        rot(box([5.6, 10.5, 8], [6.6, 19, 9], "antler"), "z", 22.5, [6, 11, 8.5]), rot(box([9.4, 10.5, 8], [10.4, 19, 9], "antler"), "z", -22.5, [10, 11, 8.5]),
        rot(box([3.6, 13, 5.5], [4.4, 14, 8.5], "antler"), "x", -22.5, [4, 13.5, 8.5]), rot(box([11.6, 13, 5.5], [12.4, 14, 8.5], "antler"), "x", -22.5, [12, 13.5, 8.5]),
        box([0.8, 15.5, 8], [3.6, 16.4, 8.9], "antler"), box([12.4, 15.5, 8], [15.2, 16.4, 8.9], "antler"), box([0.8, 16.4, 8], [1.6, 19, 8.9], "antler"), box([14.4, 16.4, 8], [15.2, 19, 8.9], "antler")]),
}
for n, (tex, parts) in M.items():
    t = {k: "rebuildrome:block/trophy/" + v for k, v in tex.items()}
    t.update({"wood": "minecraft:block/dark_oak_planks", "gold": "minecraft:block/gold_block", "particle": "rebuildrome:block/trophy/" + tex["fur"]})
    write(A + f"models/block/trophy_{n}.json", {"gui_light": "front", "textures": t, "elements": [json.loads(json.dumps(b)) for b in BOARD] + parts,
          "display": {"gui": {"rotation": [20, 205, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]}, "ground": {"scale": [0.5, 0.5, 0.5], "translation": [0, 2, 0]},
                      "fixed": {"rotation": [0, 180, 0], "scale": [0.9, 0.9, 0.9]}, "thirdperson_righthand": {"rotation": [60, 180, 0], "translation": [0, 2, 1], "scale": [0.45, 0.45, 0.45]},
                      "firstperson_righthand": {"rotation": [0, 200, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]}}})
    write(A + f"models/item/trophy_{n}.json", {"parent": f"rebuildrome:block/trophy_{n}"})
    write(A + f"blockstates/trophy_{n}.json", {"variants": {f"facing={f}": {"model": f"rebuildrome:block/trophy_{n}", **({"y": y} if y else {})} for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    write(D + f"loot_table/blocks/trophy_{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"rebuildrome:trophy_{n}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
print("trophies:", ", ".join(M))
