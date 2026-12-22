"""Everything about the mod's own marble: textures (drawn here), block states, models, loot, recipes, tags, world generation.

Run from the repository root: python3 tools/marble.py
Marble is calcite or diorite that went through fire (as in nature); it also lies in the mountains as large bodies like granite.
"""
import json, math, os, random
from PIL import Image

R = "src/main/resources/"
A, D = R + "assets/rebuildrome/", R + "data/"
ID = "rebuildrome:"


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


# ---------------------------------------------------------------- textures

def clamp(v): return max(0, min(255, int(round(v))))


def stone(seed, base, rough, veins):
    """Tileable field with soft clouds and a few veins that run across it diagonally."""
    rnd = random.Random(seed)
    k = [[rnd.uniform(-1, 1) for _ in range(4)] for _ in range(4)]
    px = [[None] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            gx, gy = x / 4, y / 4
            x0, y0 = int(gx), int(gy)
            fx, fy = gx - x0, gy - y0
            c = lambda i, j: k[j % 4][i % 4]
            v = (c(x0, y0) * (1 - fx) + c(x0 + 1, y0) * fx) * (1 - fy) + (c(x0, y0 + 1) * (1 - fx) + c(x0 + 1, y0 + 1) * fx) * fy
            n = v * rough + rnd.uniform(-1, 1) * rough * 0.25
            px[y][x] = [b + n for b in base]
    for (x0, y0), dark, bend in veins:                       # closed on the torus: leaves on one side, comes in on the other
        wave = [(rnd.uniform(0.6, 1.6) * bend * 2, n, rnd.uniform(0, 6.3)) for n in (1, 2)]
        for i in range(64):
            t = i / 4
            x = (x0 + t) % 16
            y = (y0 + t + sum(a * math.sin(2 * math.pi * n * t / 16 + f) for a, n, f in wave)) % 16
            fx, fy = x - int(x), y - int(y)
            weight = dark * 0.45 * (0.65 + 0.35 * math.sin(2 * math.pi * t / 16 + wave[0][2]))
            for dx, dy, w in ((0, 0, (1 - fx) * (1 - fy)), (1, 0, fx * (1 - fy)), (0, 1, (1 - fx) * fy), (1, 1, fx * fy)):
                q = px[(int(y) + dy) % 16][(int(x) + dx) % 16]
                for c in range(3): q[c] -= weight * w
    return px


def save(name, px):
    im = Image.new("RGB", (16, 16))
    for y in range(16):
        for x in range(16): im.putpixel((x, y), tuple(clamp(c) for c in px[y][x]))
    os.makedirs(A + "textures/block", exist_ok=True)
    im.save(A + f"textures/block/{name}.png")


def shade(px, x, y, d):
    for c in range(3): px[y][x][c] += d


def textures():
    base = (235, 232, 226)
    plain = stone(11, base, 3.0, [((2, 0), 22, 0.9), ((11, 1), 11, 1.3)])
    save("marble", plain)
    smooth = stone(5, (242, 240, 235), 1.6, [((0, 9), 9, 0.7), ((9, 1), 6, 0.5)])
    save("smooth_marble", smooth)
    # ashlar: two courses, the joints offset by half a block
    b = stone(23, base, 2.4, [((5, 1), 10, 0.6), ((13, 9), 9, 0.5)])
    for y in range(16):
        for x in range(16):
            course = y // 8
            jx = (x + (8 if course else 0)) % 16
            shade(b, x, y, (3, -2)[course] + (2 if jx < 8 else -1))
            if y % 8 == 7 or jx == 15: shade(b, x, y, -36)
            elif y % 8 == 0 or jx == 0: shade(b, x, y, 9)
    save("marble_bricks", b)
    # fluted shaft
    s = stone(31, base, 1.8, [((3, 0), 8, 0.35)])
    flute = (-30, 8, 12, 2)
    for y in range(16):
        for x in range(16): shade(s, x, y, flute[x % 4])
    save("marble_pillar", s)
    t = stone(37, base, 2.0, [((1, 6), 10, 0.6)])
    for y in range(16):
        for x in range(16):
            r = min(x, y, 15 - x, 15 - y)
            shade(t, x, y, {0: -26, 1: 8, 3: -20, 4: 7}.get(r, 0))
    save("marble_pillar_top", t)
    # rosette in a frame
    c = stone(41, base, 1.6, [])
    rose = ["................", ".oooooooooooooo.", ".o............o.", ".o.....oo.....o.", ".o....o++o....o.", ".o..oo.++.oo..o.", ".o..o+o++o+o..o.",
            ".o.o+++oo+++o.o.", ".o.o+++oo+++o.o.", ".o..o+o++o+o..o.", ".o..oo.++.oo..o.", ".o....o++o....o.", ".o.....oo.....o.", ".o............o.", ".oooooooooooooo.", "................"]
    for y, row in enumerate(rose):
        for x, ch in enumerate(row): shade(c, x, y, {"o": -38, "+": 10, ".": 0}[ch])
    for i in range(16): shade(c, i, 15, -14); shade(c, 15, i, -10); shade(c, i, 0, 8); shade(c, 0, i, 6)
    save("chiseled_marble", c)


# ---------------------------------------------------------------- blocks

FULL = ["marble", "smooth_marble", "marble_bricks", "chiseled_marble"]
SHAPES = {"marble": "marble", "smooth_marble": "smooth_marble", "marble_brick": "marble_bricks"}     # stairs and slabs of …
ALL = FULL + ["marble_pillar"] + [f"{b}_{s}" for b in SHAPES for s in ("stairs", "slab")] + ["marble_brick_wall"]


def models():
    m, bs, it = A + "models/block/", A + "blockstates/", A + "models/item/"
    for b in FULL:
        if b == "chiseled_marble":
            write(m + b + ".json", {"parent": "minecraft:block/cube_column", "textures": {"end": ID + "block/marble_pillar_top", "side": ID + "block/" + b}})
        else: write(m + b + ".json", {"parent": "minecraft:block/cube_all", "textures": {"all": ID + "block/" + b}})
        variants = [{"model": ID + "block/" + b}]
        if b in ("marble", "smooth_marble"): variants += [{"model": ID + "block/" + b, "y": a} for a in (90, 180, 270)]        # so that veins do not repeat
        write(bs + b + ".json", {"variants": {"": variants if len(variants) > 1 else variants[0]}})
        write(it + b + ".json", {"parent": ID + "block/" + b})
    tex = {"end": ID + "block/marble_pillar_top", "side": ID + "block/marble_pillar"}
    write(m + "marble_pillar.json", {"parent": "minecraft:block/cube_column", "textures": tex})
    write(m + "marble_pillar_horizontal.json", {"parent": "minecraft:block/cube_column_horizontal", "textures": tex})
    write(bs + "marble_pillar.json", {"variants": {"axis=y": {"model": ID + "block/marble_pillar"}, "axis=x": {"model": ID + "block/marble_pillar_horizontal", "x": 90, "y": 90},
                                                   "axis=z": {"model": ID + "block/marble_pillar_horizontal", "x": 90}}})
    write(it + "marble_pillar.json", {"parent": ID + "block/marble_pillar"})
    turn = {"east": 0, "south": 90, "west": 180, "north": 270}
    for b, full in SHAPES.items():
        t = {k: ID + "block/" + full for k in ("bottom", "top", "side")}
        for suffix, parent in (("_stairs", "stairs"), ("_stairs_inner", "inner_stairs"), ("_stairs_outer", "outer_stairs"), ("_slab", "slab"), ("_slab_top", "slab_top")):
            write(m + b + suffix + ".json", {"parent": "minecraft:block/" + parent, "textures": t})
        v = {}
        for facing, y in turn.items():
            for half in ("bottom", "top"):
                for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                    name = b + "_stairs" + ("" if shape == "straight" else "_" + shape.split("_")[0])
                    yy = y
                    if half == "bottom" and shape.endswith("left"): yy -= 90
                    if half == "top" and shape.endswith("right"): yy += 90
                    e = {"model": ID + "block/" + name}
                    if half == "top": e["x"] = 180
                    if yy % 360: e["y"] = yy % 360
                    if len(e) > 1: e["uvlock"] = True
                    v[f"facing={facing},half={half},shape={shape}"] = e
        write(bs + b + "_stairs.json", {"variants": v})
        write(bs + b + "_slab.json", {"variants": {"type=bottom": {"model": ID + f"block/{b}_slab"}, "type=top": {"model": ID + f"block/{b}_slab_top"}, "type=double": {"model": ID + "block/" + full}}})
        write(it + b + "_stairs.json", {"parent": ID + f"block/{b}_stairs"})
        write(it + b + "_slab.json", {"parent": ID + f"block/{b}_slab"})
    w = {"wall": ID + "block/marble_bricks"}
    for suffix, parent in (("_post", "template_wall_post"), ("_side", "template_wall_side"), ("_side_tall", "template_wall_side_tall"), ("_inventory", "wall_inventory")):
        write(m + "marble_brick_wall" + suffix + ".json", {"parent": "minecraft:block/" + parent, "textures": w})
    parts = [{"when": {"up": "true"}, "apply": {"model": ID + "block/marble_brick_wall_post"}}]
    for i, side in enumerate(("north", "east", "south", "west")):
        for h, s in (("low", "_side"), ("tall", "_side_tall")):
            e = {"model": ID + "block/marble_brick_wall" + s, "uvlock": True}
            if i: e["y"] = 90 * i
            parts.append({"when": {side: h}, "apply": e})
    write(bs + "marble_brick_wall.json", {"multipart": parts})
    write(it + "marble_brick_wall.json", {"parent": ID + "block/marble_brick_wall_inventory"})


def loot():
    for b in ALL:
        entry = {"type": "minecraft:item", "name": ID + b}
        if b.endswith("_slab"):
            entry["functions"] = [{"function": "minecraft:set_count", "count": 2, "add": False, "conditions": [
                {"condition": "minecraft:block_state_property", "block": ID + b, "properties": {"type": "double"}}]}, {"function": "minecraft:explosion_decay"}]
            pool = {"rolls": 1, "entries": [entry]}
        else: pool = {"rolls": 1, "entries": [entry], "conditions": [{"condition": "minecraft:survives_explosion"}]}
        write(D + f"rebuildrome/loot_table/blocks/{b}.json", {"type": "minecraft:block", "pools": [pool]})


def recipes():
    def shaped(name, pattern, key, result, count=1):
        write(D + f"rebuildrome/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pattern, "key": {k: {"item": v} for k, v in key.items()},
                                                     "result": {"id": ID + result, "count": count}})

    def furnace(name, item, result):
        write(D + f"rebuildrome/recipe/{name}.json", {"type": "minecraft:smelting", "category": "blocks", "ingredient": {"item": item}, "result": {"id": result}, "experience": 0.1, "cookingtime": 200})

    furnace("marble_from_calcite", "minecraft:calcite", ID + "marble")
    furnace("marble_from_diorite", "minecraft:diorite", ID + "marble")
    furnace("smooth_marble", ID + "marble", ID + "smooth_marble")
    m = ID + "marble"
    shaped("marble_bricks", ["##", "##"], {"#": m}, "marble_bricks", 4)
    shaped("marble_pillar", ["#", "#"], {"#": m}, "marble_pillar", 2)
    shaped("chiseled_marble", ["#", "#"], {"#": ID + "marble_slab"}, "chiseled_marble", 1)
    for b, full in SHAPES.items():
        shaped(b + "_stairs", ["#  ", "## ", "###"], {"#": ID + full}, b + "_stairs", 4)
        shaped(b + "_slab", ["###"], {"#": ID + full}, b + "_slab", 6)
    shaped("marble_brick_wall", ["###", "###"], {"#": ID + "marble_bricks"}, "marble_brick_wall", 6)
    cut = {"marble": ["marble_bricks", "marble_pillar", "chiseled_marble", "marble_stairs", "marble_slab", "marble_brick_stairs", "marble_brick_slab", "marble_brick_wall", "smooth_marble"],
           "smooth_marble": ["smooth_marble_stairs", "smooth_marble_slab"], "marble_bricks": ["marble_brick_stairs", "marble_brick_slab", "marble_brick_wall"]}
    for frm, tos in cut.items():
        for to in tos:
            write(D + f"rebuildrome/recipe/cut/{to}_from_{frm}.json", {"type": "minecraft:stonecutting", "ingredient": {"item": ID + frm}, "result": {"id": ID + to, "count": 2 if to.endswith("_slab") else 1}})


def tag(path, values):
    """Adds to a tag file without losing what others put there."""
    p = D + path
    old = json.load(open(p))["values"] if os.path.exists(p) else []
    write(p, {"values": old + [v for v in values if v not in old]})


def tags():
    ids = [ID + b for b in ALL]
    tag("minecraft/tags/block/mineable/pickaxe.json", ids)
    for kind in ("block", "item"):
        tag(f"minecraft/tags/{kind}/stairs.json", [i for i in ids if i.endswith("_stairs")])
        tag(f"minecraft/tags/{kind}/slabs.json", [i for i in ids if i.endswith("_slab")])
        tag(f"minecraft/tags/{kind}/walls.json", [i for i in ids if i.endswith("_wall")])
    tag("domum_ornamentum/tags/block/default.json", [ID + b for b in FULL + ["marble_pillar"]])
    # the colony's stonemason cuts it, the stone smeltery burns it
    tag("minecolonies/tags/item/stonemason_product.json", [i for i in ids if i not in (ID + "marble", ID + "smooth_marble")])
    tag("minecolonies/tags/item/stonemason_ingredient.json", [ID + "marble", ID + "smooth_marble", ID + "marble_bricks"])
    tag("minecolonies/tags/item/stonesmeltery_product.json", [ID + "marble", ID + "smooth_marble"])
    tag("minecolonies/tags/item/stonesmeltery_ingredient.json", ["minecraft:diorite", "minecraft:calcite", ID + "marble"])


def worldgen():
    write(D + "rebuildrome/worldgen/configured_feature/marble.json", {"type": "minecraft:ore", "config": {"size": 64, "discard_chance_on_air_exposure": 0.0,
          "targets": [{"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": {"Name": ID + "marble"}}]}})
    write(D + "rebuildrome/worldgen/placed_feature/marble.json", {"feature": ID + "marble", "placement": [{"type": "minecraft:rarity_filter", "chance": 2}, {"type": "minecraft:in_square"},
          {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": 0}, "max_inclusive": {"absolute": 160}}}, {"type": "minecraft:biome"}]})
    write(D + "rebuildrome/neoforge/biome_modifier/marble.json", {"type": "neoforge:add_features", "biomes": "#minecraft:is_overworld", "features": ID + "marble", "step": "underground_ores"})


if __name__ == "__main__":
    textures(); models(); loot(); recipes(); tags(); worldgen()
    print(len(ALL), "blocks:", ", ".join(ALL))
