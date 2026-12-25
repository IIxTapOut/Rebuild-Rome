"""Can one walk into the building? Follows every way from the ground outside: over steps, through doors, up ladders. Reports
furnished places nobody can reach, and those that can only be reached by jumping up a full block.

    python3 tools/roma/check_ways.py [-v] [-m: draw maps] [folder or name part ...]
"""
import glob, os, sys
from collections import defaultdict, deque
from check_holes import BASE, read

SOFT = ("air", ":light", "carpet", "torch", "lantern", "banner", "button", "pressure_plate", "sconce", "rope", "flower", "fern", "tulip", "poppy", "dandelion",
        "allium", "bluet", "bush", "rose", "wheat", "carrots", "potatoes", "beetroots", "vine", "sign", "awning", "_door", "fence_gate", "rail",
        "tripwire", "lever", "shelf", "sapling", "short_grass", "tall_grass", "string", "chain", "candle", "blocksubstitution", "azure", "lily", "peony", "orchid", "daisy", "sheaf",
        "_grass", "marigold", "hibiscus", "heather", "_iris", "lilac", "anemone", "bluebell", "lavender", ":stick", "cobweb")
THING = ("bed", "chest", "barrel", "lectern", "furnace", "loom", "anvil", "cauldron", "smithing", "grindstone", "crafting", "bookshelf", "sack", "jar", "brewing", "cartography")
WALK, JUMP, BODY = 0.61, 1.25, 1.8


def shape(name, p):
    """(solid intervals within the block, heights one can stand on)"""
    n = name.split(":")[1]
    if n == "water":
        return [], [0.0]
    if "trapdoor" in n:
        if p.get("open") == "true":
            return [], []
        return ([(0.8, 1.0)], [1.0]) if p.get("half") == "top" else ([(0.0, 0.2)], [0.2])
    if n == "panel":
        if p.get("open") == "true":
            return [], []
        return ([(0.8, 1.0)], [1.0]) if p.get("half") == "top" else ([(0.0, 0.2)], [0.2])
    if n.endswith("_stairs") or n in ("shingle", "shingle_flat", "shingle_flat_lower"):
        return ([(0.0, 0.5)], [0.5, 1.0]) if p.get("half", "bottom") == "bottom" else ([(0.0, 1.0)], [1.0])
    if n.endswith("_slab") and p.get("type") in ("top", "bottom"):
        return ([(0.5, 1.0)], [1.0]) if p["type"] == "top" else ([(0.0, 0.5)], [0.5])
    if n.endswith("bed"):
        return [(0.0, 0.56)], [0.56]
    if n in ("ladder",):
        return [], []
    if n.endswith(("_block", "_planks", "_log", "_wood", "_bricks")):
        return [(0.0, 1.0)], [1.0]
    if any(s in name for s in SOFT) and n != "grass_block":
        return [], []
    if "fence" in n or n.endswith("_wall") or "pane" in n or n == "iron_bars" or n == "post":
        return [(0.0, 1.5 if "pane" not in n and n != "iron_bars" else 1.0)], []
    return [(0.0, 1.0)], [1.0]


def check(path, show=False):
    t = read(path)
    sx, sy, sz = t["size_x"], t["size_y"], t["size_z"]
    pal = [(q["Name"], q.get("Properties", {})) for q in t["palette"]]
    words, ground = t["blocks"], 1
    try:
        ground = max(1, t["optional_data"]["structurize"]["primary_offset"]["y"])
    except KeyError:
        pass
    solid, stand, ladder, things, hatches = defaultdict(list), defaultdict(set), set(), [], []
    grid = {}
    i = 0
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                w = words[i // 2]
                name, props = pal[(w >> 16) & 0xFFFF if i % 2 == 0 else w & 0xFFFF]
                i += 1
                if name == "minecraft:air":
                    continue
                grid[x, y, z] = name
                iv, tops = ([(0.0, 1.0)], [1.0]) if "substitution" in name and y < ground else shape(name, props)
                if "trapdoor" in name:
                    hatches.append((x, y, z))
                solid[x, z] += [(y + a, y + b) for a, b in iv]
                stand[x, z] |= {y + h for h in tops}
                if name.endswith(":ladder"):
                    ladder.add((x, y, z)); stand[x, z].add(float(y)); stand[x, z].add(y + 1.0)
                if any(k in name for k in THING):
                    things.append((x, y, z))
    for x, y, z in hatches:                                            # a hatch on top of a ladder can be opened
        if (x, y - 1, z) in ladder:
            solid[x, z] = [q for q in solid[x, z] if not y <= q[0] < y + 1]
            ladder.add((x, y, z)); stand[x, z] |= {float(y), y + 1.0}
    for x in range(-1, sx + 1):                                        # the ground around the building and where it leaves the ground alone
        for z in range(-1, sz + 1):
            if not (0 <= x < sx and 0 <= z < sz) or all((x, y, z) not in grid for y in range(ground)):
                stand[x, z].add(float(ground)); solid[x, z].append((0, ground))

    def free(c, a, b):
        return all(q <= a + 1e-6 or p >= b - 1e-6 for p, q in solid[c])

    nodes = {c: sorted(h for h in hs if free(c, h if h % 1 != 0.5 or h + 0.5 not in hs else h + 0.5, h + BODY)) for c, hs in stand.items()}

    def walk(up):
        seen = {((x, z), float(ground)) for x in range(-1, sx + 1) for z in range(-1, sz + 1) if not (0 <= x < sx and 0 <= z < sz)}
        todo = deque(seen)
        while todo:
            c, h = todo.popleft()
            nxt = [(c, g) for g in nodes.get(c, ()) if 0 < abs(g - h) <= 0.5 or ((c[0], int(h), c[1]) in ladder or (c[0], int(h) - 1, c[1]) in ladder) and abs(g - h) <= 1.01]
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                e = (c[0] + dx, c[1] + dz)
                for g in nodes.get(e, ()):
                    if g - h > up or h - g > 3.1:
                        continue
                    hi = max(g, h)
                    if free(c, hi, hi + BODY) and free(e, hi, hi + BODY):
                        nxt.append((e, g))
            for q in nxt:
                if q not in seen:
                    seen.add(q); todo.append(q)
        return seen

    easy, all_ = walk(WALK), walk(JUMP)

    def near(seen, t):
        x, y, z = t
        return any(((x + dx, z + dz), h) in seen for dx in (-2, -1, 0, 1, 2) for dz in (-2, -1, 0, 1, 2) for h in nodes.get((x + dx, z + dz), ()) if y - 2.1 <= h <= y + 1.6)

    if show:                                                           # map of the ground floor: . walked, , jumped, # solid, X thing out of reach
        for y in (ground, ground + 1):
            print(f"  y={y}")
            for z in range(sz):
                row = ""
                for x in range(sx):
                    n = grid.get((x, y, z), "")
                    hs = [h for h in nodes.get((x, z), ()) if y - 0.01 <= h < y + 1]
                    row += "." if any(((x, z), h) in easy for h in hs) else "," if any(((x, z), h) in all_ for h in hs) else "?" if hs else (n.split(":")[1][0] if n else " ")
                print("  ", row)
    never = [q for q in things if not near(all_, q)]
    hop = [q for q in things if q not in never and not near(easy, q)]
    return len(things), never, hop


if __name__ == "__main__":
    long = "-v" in sys.argv
    parts = [a for a in sys.argv[1:] if not a.startswith("-")]
    bad = 0
    for f in sorted(glob.glob(os.path.join(BASE, "**", "*.blueprint"), recursive=True)):
        rel = os.path.relpath(f, BASE)[:-10]
        if parts and not any(p in rel for p in parts):
            continue
        n, never, hop = check(f, "-m" in sys.argv)
        if never or hop:
            bad += 1
            k = 30 if long else 4
            print(f"{rel:36} {n:4} things" + (f", {len(never)} out of reach {never[:k]}" if never else "") + (f", {len(hop)} only by jumping {hop[:k]}" if hop else ""))
    print("buildings to look at:", bad)
