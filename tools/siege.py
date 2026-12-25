"""Siege: textures, models, block states and recipes of the shut town gate, the scaling ladder and the battering ram.
    python3 tools/siege.py
Everything is drawn here, nothing is taken from other mods. The ram's texture follows the boxes in client/siege/RamModel.java."""
import json, os, random
from PIL import Image

R = os.path.join(os.path.dirname(__file__), "..", "src/main/resources")
A, D = R + "/assets/rebuildrome/", R + "/data/rebuildrome/"


def put(im, x, y, c, d=0):
    if 0 <= x < im.width and 0 <= y < im.height:
        im.putpixel((x, y), tuple(max(0, min(255, v + d)) for v in c[:3]) + ((255,) if im.mode == "RGBA" else ()))


def save(im, path):
    os.makedirs(os.path.dirname(A + path), exist_ok=True)
    im.save(A + path)


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=1)
        f.write("\n")


OAK, DARK, IRON, RUST = (112, 80, 46), (70, 48, 28), (92, 94, 98), (120, 84, 60)


def gate(band, wear):
    """Four upright planks; band = iron strap with nail heads; wear = cracks and splinters."""
    rnd, im = random.Random(f"gate{band}"), Image.new("RGB", (16, 16))
    tone = [rnd.randint(-10, 10) for _ in range(4)]
    for x in range(16):
        grain = rnd.randint(-7, 7)
        for y in range(16):
            c = OAK
            d = tone[x // 4] + grain + rnd.randint(-5, 5)
            if x % 4 == 3:
                c, d = DARK, rnd.randint(-6, 4)
            put(im, x, y, c, d)
    if band:
        for x in range(16):
            for y in range(5, 11):
                d = 22 if y == 5 else -24 if y == 10 else rnd.randint(-6, 6)
                put(im, x, y, IRON if rnd.random() > 0.08 else RUST, d)
        for x in (1, 5, 9, 13):
            for dx, dy, d in ((0, 0, 50), (1, 0, 25), (0, 1, 15), (1, 1, -30)):
                put(im, x + dx, 7 + dy, IRON, d)
    cr = random.Random(f"wear{band}")
    paths = []
    for k in range(7):                                       # the same cracks grow longer and more
        x, y = cr.randint(1, 14), cr.randint(0, 15)
        p = []
        for _ in range(9):
            p.append((x, y))
            y += 1
            x += cr.choice((-1, 0, 0, 1))
        paths.append(p)
    n, long = [(0, 0), (2, 5), (4, 7), (7, 9)][wear]
    for p in paths[:n]:
        for x, y in p[:long]:
            put(im, x % 16, y % 16, (34, 24, 15), cr.randint(-6, 6))
            if wear > 1:
                put(im, (x + 1) % 16, y % 16, (176, 138, 88), cr.randint(-12, 8))
    if wear == 3:                                            # holes one can look through
        for x, y in ((4, 3), (5, 3), (5, 4), (10, 12), (11, 12), (11, 13)):
            put(im, x, y, (14, 10, 8))
    save(im, f"textures/block/town_gate_{'band' if band else 'plank'}{wear}.png")


def gates():
    var = {}
    for band in (0, 1):
        for wear in range(4):
            gate(band, wear)
            n = f"town_gate_{'band' if band else 'plank'}{wear}"
            face = lambda u: {"texture": "#t", "uv": u}
            write(A + f"models/block/{n}.json", {"parent": "minecraft:block/block", "textures": {"t": "rebuildrome:block/" + n, "particle": "rebuildrome:block/" + n},
                  "elements": [{"from": [0, 0, 5], "to": [16, 16, 11], "faces": {
                      "north": face([0, 0, 16, 16]), "south": face([0, 0, 16, 16]), "east": face([5, 0, 11, 16]), "west": face([5, 0, 11, 16]), "up": face([0, 5, 16, 11]), "down": face([0, 5, 16, 11])}}]})
            for axis, turn in (("x", 0), ("z", 90)):
                var[f"axis={axis},band={'true' if band else 'false'},wear={wear}"] = {"model": f"rebuildrome:block/{n}", **({"y": turn} if turn else {})}
    write(A + "blockstates/town_gate.json", {"variants": var})


def ladder():
    rnd, im = random.Random("ladder"), Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in (1, 2, 13, 14):
            put(im, x, y, (128, 94, 56), (14 if x in (1, 13) else -14) + rnd.randint(-6, 6))
    for y in (2, 6, 10, 14):
        for x in range(0, 16):
            put(im, x, y, (150, 112, 68), rnd.randint(-8, 8))
            put(im, x, y + 1, (92, 66, 38), rnd.randint(-6, 6))
        for x in (0, 3, 12, 15):                             # lashed with rope
            put(im, x, y, (196, 176, 130), rnd.randint(-10, 6)); put(im, x, y + 1, (160, 140, 100), 0)
    save(im, "textures/block/scaling_ladder.png")
    write(A + "models/block/scaling_ladder.json", {"parent": "minecraft:block/ladder", "render_type": "minecraft:cutout",
          "textures": {"texture": "rebuildrome:block/scaling_ladder", "particle": "rebuildrome:block/scaling_ladder"}})
    write(A + "blockstates/scaling_ladder.json", {"variants": {f"facing={f}": {"model": "rebuildrome:block/scaling_ladder", **({"y": y} if y else {})} for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for i in range(16):                                      # leaning, in the bag
        y = 15 - i
        for x0, d in ((2, 12), (9, -4)):
            put(icon, x0 + i // 3, y, (132, 96, 56), d + rnd.randint(-5, 5)); put(icon, x0 + 1 + i // 3, y, (96, 68, 40), rnd.randint(-5, 5))
        if i % 3 == 1:
            for x in range(4 + i // 3, 9 + i // 3):
                put(icon, x, y, (158, 120, 74), rnd.randint(-8, 8))
    save(icon, "textures/item/scaling_ladder.png")
    write(A + "models/item/scaling_ladder.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "rebuildrome:item/scaling_ladder"}})


def ram():
    rnd, im = random.Random("ram"), Image.new("RGBA", (256, 256), (0, 0, 0, 0))

    def wood(x0, y0, w, h, base, along_x=True, end=None):
        lines = [rnd.randint(-9, 9) for _ in range(max(w, h))]
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                put(im, x, y, base, lines[(y - y0) if along_x else (x - x0)] + rnd.randint(-6, 6))

    BEAM, FRAME, WHEEL = (104, 72, 42), (128, 92, 54), (110, 78, 46)
    wood(0, 0, 138, 69, BEAM)
    for y in (64, 65, 66, 67, 68):                          # rings of the cut end
        for x in range(64, 74):
            put(im, x, y, (170, 130, 84), -18 * (max(abs(x % 5 - 2), abs(y - 66)) % 2))
    wood(0, 70, 118, 59, FRAME)
    # hides: patches of brown and dun, stitched
    patch = {}
    for y in range(130, 191):
        for x in range(0, 164):
            k = ((x + 5 * ((y - 130) // 15)) // 19, (y - 130) // 15)
            c = patch.setdefault(k, rnd.choice(((122, 84, 54), (142, 104, 68), (104, 70, 46), (156, 122, 84), (92, 66, 50))))
            edge = (x + 5 * ((y - 130) // 15)) % 19 == 0 or (y - 130) % 15 == 0
            put(im, x, y, c, (-34 if edge else 0) + rnd.randint(-9, 9))
    # wheels: planks with an iron tyre
    for y in range(0, 20):
        for x in range(140, 164):
            put(im, x, y, WHEEL, rnd.randint(-8, 8))
    for x0 in (140, 152):                                    # the two round sides of a wheel (10 x 10 each)
        for y in range(10):
            for x in range(10):
                r = max(abs(x - 4.5), abs(y - 4.5))
                c = IRON if r > 4 else (60, 42, 26) if x in (3, 6) else WHEEL
                if r < 1.6: c = IRON
                put(im, x0 + x, 10 + y, c, rnd.randint(-7, 7))
    wood(170, 0, 8, 19, FRAME, False)
    wood(140, 24, 46, 5, FRAME)
    for y in range(40, 55):                                  # iron head
        for x in range(140, 170):
            put(im, x, y, (104, 106, 112), rnd.randint(-10, 10) + (16 if (y - 40) % 7 == 0 else 0))
    for x, y in ((149, 50), (153, 50)):                      # the ram's eyes
        put(im, x, y, (28, 26, 26)); put(im, x, y + 1, (30, 28, 28))
    for y in range(40, 48):
        for x in range(180, 192):
            put(im, x, y, (150, 142, 124), (-22 if (x + y) % 3 == 0 else 6) + rnd.randint(-5, 5))
    for y in range(60, 69):
        for x in range(140, 158):
            put(im, x, y, (84, 84, 90), rnd.randint(-9, 9) + (24 if x % 6 == 0 else 0))
    wood(0, 192, 128, 64, (118, 84, 50))
    for y in range(0, 11):
        for x in range(200, 204):
            put(im, x, y, (190, 168, 122), -26 if (x + y) % 2 else 6)
    save(im, "textures/entity/battering_ram.png")
    icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for i in range(13):
        for k in range(3):
            put(icon, i, 12 - i // 2 + k - 1, (112, 78, 46), (12, 0, -18)[k] + rnd.randint(-5, 5))
    for x in range(12, 16):
        for y in range(3, 9):
            if (x, y) not in ((15, 3), (15, 8), (12, 3)):
                put(icon, x, y, (120, 122, 128), 22 if y == 4 else -20 if y > 6 else 0)
    for cx in (3, 10):
        for y in range(5):
            for x in range(5):
                if (x - 2) ** 2 + (y - 2) ** 2 <= 5:
                    put(icon, cx - 2 + x, 11 + y, WHEEL if (x - 2) ** 2 + (y - 2) ** 2 <= 2 else (66, 60, 56), rnd.randint(-6, 6))
    save(icon, "textures/item/ram_kit.png")
    write(A + "models/item/ram_kit.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "rebuildrome:item/ram_kit"}})


def recipes():
    write(D + "recipe/ram_kit.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": ["LHL", "IBB", "SLS"],
          "key": {"L": {"tag": "minecraft:logs"}, "H": {"item": "minecraft:leather"}, "I": {"item": "minecraft:iron_block"}, "B": {"tag": "minecraft:logs"}, "S": {"tag": "minecraft:wooden_slabs"}},
          "result": {"id": "rebuildrome:ram_kit", "count": 1}})
    write(D + "recipe/scaling_ladder.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": ["L L", "LSL", "L L"],
          "key": {"L": {"item": "minecraft:ladder"}, "S": {"item": "minecraft:string"}}, "result": {"id": "rebuildrome:scaling_ladder", "count": 2}})


if __name__ == "__main__":
    gates(); ladder(); ram(); recipes()
    p = R + "/data/minecraft/tags/block/climbable.json"
    write(p, {"values": ["rebuildrome:scaling_ladder"]})
