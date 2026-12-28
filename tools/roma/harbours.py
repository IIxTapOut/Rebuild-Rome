"""The great harbours of the drawn world (docs/systeme/schiffe.md): the six-sided basin of Ostia with its lighthouse, and Alexandria with the Pharos.
Syracuse has the Greek harbour (capital_graecia.harbour) with the claw of Archimedes.

    python3 tools/roma/harbours.py [name ...]

Front = south (+z) = the sea. The water lies level with the ground around (y = G - 1), the quays one block higher. Every harbour has a pier in its middle with a berth
on either side (BERTHS, read by tools/world/seaways.py): there the ships that sail between the harbours lie, so nothing stands in that water. A bell on the pier
tells when they come.
"""
import math
import os
import sys

from aeterna import *
from aeterna import mix as mottled
from capital_graecia import harbour as greek_harbour
from capital_aegyptus import big_pillar, colossus as king_of_stone, lion, picture, KING, GOD, FALCON
from peoples_orient import palm

G = 5                                                                      # first block above the water; the quay itself
SPRUCE, STRIPPED, DARK = MC + "spruce_planks", MC + "stripped_spruce_log[axis={}]", MC + "dark_oak_planks"
FIRE = MC + "campfire[facing=north,lit=true,signal_fire={},waterlogged=false]"
ROPE, CHAIN = SU + "rope", MC + "chain[axis=y,waterlogged=false]"
BELL = MC + "bell[attachment=ceiling,facing=north,powered=false]"
HAY, WOOL = MC + "hay_block[axis=y]", MC + "white_wool"
QUAY = mottled(MC + "smooth_sandstone", MC + "smooth_sandstone", MC + "cut_sandstone", MC + "smooth_sandstone", MC + "sandstone")
FACE = mottled(MC + "tuff_bricks", MC + "tuff_bricks", MC + "polished_tuff", MC + "stone_bricks", MC + "mossy_stone_bricks")
BASALT = mottled(MC + "polished_andesite", MC + "andesite", MC + "polished_andesite", MC + "stone_bricks", MC + "polished_andesite")


def ground(m, wet, face=FACE, pave=QUAY, inner=None, edge=QUARTZ):
    """Water where `wet(x, z)`, quay walls round it, paving one block above the level of the water, half a step down to the land outside."""
    W, D = m.sx, m.sz
    lake = {(x, z) for x in range(W) for z in range(D) if wet(x, z)}
    for x in range(W):
        for z in range(D):
            if (x, z) in lake:
                m.set(x, 0, z, MC + ("gravel" if (x * 7 + z * 3) % 5 else "sand"))
                for y in range(1, G):
                    m.set(x, y, z, WATER)
                for y in range(G, m.sy if m.sy < 12 else 12):
                    m.set(x, y, z, None)
                continue
            rim = any((x + a, z + b) in lake for a in (-1, 0, 1) for b in (-1, 0, 1))
            two = rim or any((x + a, z + b) in lake for a in (-2, 0, 2) for b in (-2, 0, 2))
            for y in range(0 if rim or x in (0, W - 1) or z in (0, D - 1) else G - 1, G):
                m.set(x, y, z, face(x, y, z))
            m.set(x, G, z, edge if rim else GRANITE if two else (inner or pave)(x, G, z))
    for x in range(W):                                                     # steps to the land
        put_edge(m, x, 0, "south", lake); put_edge(m, x, D - 1, "north", lake)
    for z in range(D):
        put_edge(m, 0, z, "east", lake); put_edge(m, W - 1, z, "west", lake)
    return lake


def box(m, x0, y0, z0, x1, y1, z1, of):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                m.set(x, y, z, of(x, y, z))


def put_edge(m, x, z, up, lake):
    if (x, z) not in lake:
        m.set(x, G, z, stairs("smooth_sandstone", up))


def pier(m, c, z0, z1, planks=SPRUCE, post=STRIPPED.format("y"), rail="spruce", half=2, lamp=LAMP):
    """The pier in the middle: planks on piles, mooring posts, lamps, and the bell of the harbour master under a small roof at its landward end."""
    for z in range(z0, z1 + 1):
        for x in range(c - half, c + half + 1):
            m.set(x, G, z, planks if (z % 4) else post.replace("axis=y", "axis=x"))
            if abs(x - c) == half and (z - z0) % 5 == 2:
                for y in range(0, G):
                    m.set(x, y, z, post)
                m.set(x, G + 1, z, d.fence(rail))
                if (z - z0) % 10 == 2:
                    m.set(x, G + 2, z, lamp)
    for x in range(c - half, c + half + 1, half):                          # the head of the pier
        for y in range(0, G + 2 if x != c else G):
            m.set(x, y, z1, post)
    m.set(c - half, G + 2, z1, lamp); m.set(c + half, G + 2, z1, lamp)
    for a, b in ((-1, 0), (1, 0), (-1, 2), (1, 2)):
        for y in range(G + 1, G + 4):
            m.set(c + a * 1, y, z0 + 3 + b, d.fence(rail))
    for x in range(c - 1, c + 2):
        for z in range(z0 + 3, z0 + 6):
            m.set(x, G + 4, z, planks)
            m.set(x, G + 5, z, slab("spruce" if "spruce" in planks else "smooth_sandstone")) if (x, z) != (c, z0 + 4) else m.set(x, G + 5, z, planks)
    m.set(c, G + 3, z0 + 4, BELL)
    m.set(c, G + 1, z0 + 6, None)


def goods(m, cells, seed=0, kinds=None):
    """Amphorae, barrels, sacks and bales in heaps."""
    kinds = kinds or [JAR, BARREL, SACK, POT, URN, HAY, BARREL, SACK, WOOL]
    for i, (x, z) in enumerate(cells):
        g = kinds[(i * 5 + seed) % len(kinds)]
        put(m, x, G + 1, z, g)
        if g in (BARREL, HAY, WOOL, SACK) and (i + seed) % 3 == 0:
            put(m, x, G + 2, z, [BARREL, SACK, POT][(i + seed) % 3] if g != SACK else SACK)


def treadwheel(m, x, z, to, h=11):
    """Crane with a treadwheel; `to` = the way its jib points."""
    dx, dz = d.STEP[to]
    ax = "x" if dx else "z"
    m.fill(x - 1, G + 1, z - 1, x + 1, G + 1, z + 1, MC + "stone_bricks")
    for y in range(G + 2, G + h):
        m.set(x, y, z, MC + "spruce_log[axis=y]")
    for a, b in ((-1, -1), (1, 1), (-1, 1), (1, -1)):
        for y in (G + 2, G + 3):
            m.set(x + a, y, z + b, d.fence("spruce"))
    for i in range(-1, 7):
        m.set(x + dx * i, G + h + max(0, i) // 2, z + dz * i, STRIPPED.format(ax))
    tx, tz, ty = x + dx * 6, z + dz * 6, G + h + 2
    m.set(tx, ty, tz, SU + "pulley_block")
    for y in range(G + 4, ty):
        m.set(tx, y, tz, ROPE)
    m.set(tx, G + 3, tz, BARREL); m.set(x - dx * 2, G + h - 1, z - dz * 2, MC + "stone_bricks"); m.set(x - dx, G + h - 1, z - dz, MC + "stone_bricks")
    sx, sz = -dz, dx                                                       # the wheel stands beside the mast
    for a in range(-3, 4):
        for y in range(-3, 4):
            if 2.5 <= math.hypot(a, y) <= 3.6:
                m.set(x + sx * 2 + dx * a, G + 5 + y, z + sz * 2 + dz * a, SPRUCE if (a + y) % 2 else STRIPPED.format("y"))
    m.set(x + sx, G + 5, z + sz, STRIPPED.format("z" if dx else "x")); m.set(x + sx * 2, G + 5, z + sz * 2, STRIPPED.format("z" if dx else "x"))


def bollards(m, lake, every=9):
    """Mooring stones round the basin."""
    rim = [(x, z) for x in range(m.sx) for z in range(m.sz) if (x, z) not in lake and any((x + a, z + b) in lake for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    taken = []
    for x, z in rim:
        if all(math.hypot(x - a, z - b) >= every for a, b in taken) and m.get(x, G + 1, z) == AIR:
            taken.append((x, z)); m.set(x, G + 1, z, MC + "polished_andesite"); m.set(x, G + 2, z, slab("polished_andesite"))


CHEST = MC + "chest[facing={},type=single,waterlogged=false]"


def horrea(m, x0, z0, x1, z1, front, h=8):
    """Warehouse of brick with an arcade towards the water: stores behind, a loft with shuttered windows, a tiled roof."""
    long_x = front in ("north", "south")
    m.fill(x0, G, z0, x1, G, z1, MC + "polished_andesite")
    wall_ = mottled(MC + "bricks", MC + "bricks", MC + "granite", MC + "bricks", MC + "bricks", MC + "mud_bricks")
    y1 = G + h
    for y in range(G + 1, y1 + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, MC + "stone_bricks" if y == G + 1 else TRAVERTINE if y in (G + 5, y1) else wall_(x, y, z))
    m.fill(x0 + 1, G + 5, z0 + 1, x1 - 1, G + 5, z1 - 1, SPRUCE)
    fixed = {"south": z1, "north": z0, "east": x1, "west": x0}[front]
    a0, a1 = (x0, x1) if long_x else (z0, z1)
    at = (lambda a: (a, fixed)) if long_x else (lambda a: (fixed, a))
    dx, dz = d.STEP[front]
    n = max(1, round((a1 - a0) / 5))
    step = (a1 - a0) / n
    for i in range(n + 1):                                                 # pilasters
        x, z = at(int(round(a0 + i * step)))
        for y in range(G + 1, y1 + 1):
            m.set(x, y, z, TRAVERTINE if y != G + 1 else MC + "stone_bricks")
    for i in range(n):
        mid = int(round(a0 + (i + 0.5) * step))
        w = 1
        for a in range(mid - w, mid + w + 1):
            for y in range(G + 1, G + 5):
                x, z = at(a)
                if a == mid or y < G + 4:
                    m.set(x, y, z, None)
        for s in (-1, 1):
            x, z = at(mid + s)
            f = ("east" if s < 0 else "west") if long_x else ("south" if s < 0 else "north")
            m.set(x, G + 4, z, stairs("brick", d.OPP[f], "top"))
        x, z = at(mid)
        m.set(x, G + 5, z, TRAVERTINE)
        m.set(x, G + 7, z, PANE)
        for s in (-1, 1):
            xs, zs = at(mid + s)
            put(m, xs + dx, G + 7, zs + dz, MC + f"spruce_trapdoor[facing={front},half=bottom,open=true,powered=false,waterlogged=false]")
        bx, bz = (mid, z0 if front == "south" else z1) if long_x else (x0 if front == "east" else x1, mid)       # the back: slits high up
        m.set(bx, G + 7, bz, PANE)
        put(m, x - dx * 2, G + 4, z - dz * 2, d.lantern())
        for q in range(1, 3):                                              # stores
            for e in (-1, 0, 1):
                px, pz = (mid + e, (z0 + q) if front == "south" else (z1 - q)) if long_x else ((x0 + q) if front == "east" else (x1 - q), mid + e)
                k = (mid * 3 + e + q * 5) % 7
                put(m, px, G + 1, pz, [BARREL, SACK, POT, JAR, HAY, BARREL, SACK][k])
                if k in (0, 4, 5):
                    put(m, px, G + 2, pz, [SACK, BARREL, POT][(k + e) % 3])
                put(m, px, G + 6, pz, [BARREL, HAY, SACK][(k + q) % 3])
        if i == n // 2:                                                    # what the harbour master keeps under lock
            px, pz = (mid, z0 + 1 if front == "south" else z1 - 1) if long_x else (x0 + 1 if front == "east" else x1 - 1, mid)
            m.set(px, G + 1, pz, CHEST.format(front)); m.set(px, G + 2, pz, None)
    d.cornice(m, x0, z0, x1, z1, y1, block="sandstone")
    o.hipped(m, x0, z0, x1, z1, y1 + 1, overhang=1)
    m.fill(x0 + 1, y1, z0 + 1, x1 - 1, y1, z1 - 1, SPRUCE)


def round_temple(m, cx, cz, r=6, h=9):
    """Temple of Portunus, god of harbours: a ring of columns round a drum, a low cone of tiles with a gilded ball."""
    y = G + 1
    for k in range(3):
        disc(m, cx, cz, r + 3 - k, y + k, MARBLE if k < 2 else QUARTZ)
    f = y + 3
    for i in range(12):
        a = math.radians(i * 30 + 15)
        x, z = cx + int(round(r * math.cos(a))), cz + int(round(r * math.sin(a)))
        o.shaft(m, x, z, f, f + h - 1, QUARTZ, GOLD, "blockpillar")
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            q = math.hypot(x - cx, z - cz)
            if r - 3 < q <= r - 2 + 0.3:
                for yy in range(f, f + h):
                    m.set(x, yy, z, RED if yy == f + h - 2 else pick_(MARBLE_, x, yy, z))
    for z in range(cz + 2, cz + r - 1):                                    # door in the south
        for yy in range(f, f + 4):
            m.set(cx, yy, z, None)
    disc(m, cx, cz, r + 1, f + h, MARBLE); disc(m, cx, cz, r + 1, f + h + 1, lambda x, yy, z: GOLD if (x + z) % 3 == 0 and math.hypot(x - cx, z - cz) > r else QUARTZ)
    for k, q in enumerate((r + 1.4, r - 0.2, r - 1.8, r - 3.4, 1.2)):
        disc(m, cx, cz, q, f + h + 2 + k, MC + "terracotta" if k % 2 == 0 else MC + "bricks")
        for x in range(cx - 9, cx + 10):
            for z in range(cz - 9, cz + 10):
                if q + 0.4 < math.hypot(x - cx, z - cz) <= q + 1.4:
                    put(m, x, f + h + 2 + k, z, slab("brick"))
    m.set(cx, f + h + 7, cz, GOLD); m.set(cx, f + h + 8, cz, STATUE.format("south"))
    m.set(cx, f, cz, PORPHYRY); m.set(cx, f + 1, cz, STATUE.format("south")); m.set(cx, f + h - 1, cz, d.lantern())
    for k in range(3):                                                     # steps in the south
        for x in range(cx - 2, cx + 3):
            m.set(x, y + k, cz + r + 4 - k + (1 if False else 0), stairs("smooth_quartz", "north"))
    for s in (-1, 1):
        d.brazier(m, cx + 4 * s, y, cz + r + 4)


MARBLE_ = [MARBLE, MARBLE, MC + "calcite", MC + "smooth_quartz", MARBLE]


def pick_(of, x, y, z):
    return of[((x * 7349) ^ (y * 9127) ^ (z * 3571)) % 97 % len(of)]


def roman_light(m, cx, cz, y=G + 1):
    """The lighthouse of Ostia as the mosaics show it: four square storeys, each narrower, and a round one with the fire."""
    lime = mottled(TRAVERTINE, TRAVERTINE, VELLUM, TRAVERTINE)
    q = y
    for r, h in ((6, 10), (5, 8), (4, 7), (3, 5)):
        for yy in range(q, q + h):
            for x in range(cx - r, cx + r + 1):
                for z in range(cz - r, cz + r + 1):
                    e = max(abs(x - cx), abs(z - cz)) == r
                    corner = abs(x - cx) == r and abs(z - cz) == r
                    m.set(x, yy, z, None if not e else MC + "stone_bricks" if yy < y + 2 else MARBLE if yy == q + h - 1 or corner else MC + "bricks" if r in (5, 3) else lime(x, yy, z))
        m.fill(cx - r, q + h - 1, cz - r, cx + r, q + h - 1, cz + r, MARBLE)
        for x in range(cx - r - 1, cx + r + 2):                            # a cornice, and on it a rail
            for z in range(cz - r - 1, cz + r + 2):
                if max(abs(x - cx), abs(z - cz)) == r + 1:
                    m.set(x, q + h - 1, z, slab("smooth_quartz", "top"))
        if r > 3:
            for k in range(-r, r + 1):
                for x, z in ((cx + k, cz - r), (cx + k, cz + r), (cx - r, cz + k), (cx + r, cz + k)):
                    m.set(x, q + h, z, o.post("up", "turned") if (k + r) % 2 else QUARTZ)
        for f, (dx, dz) in d.STEP.items():                                 # windows, and by the ground a door in the north
            for yy in (q + h // 2 - 1, q + h // 2):
                m.set(cx + dx * r, yy, cz + dz * r, PANE)
        q += h
    for x in range(cx - 1, cx + 2):
        for yy in range(y, y + 3):
            m.set(x, yy, cz - 6, None)
    m.set(cx, y + 3, cz - 6, GOLD); m.set(cx - 1, y + 3, cz - 6, stairs("smooth_quartz", "west", "top")); m.set(cx + 1, y + 3, cz - 6, stairs("smooth_quartz", "east", "top"))
    disc(m, cx, cz, 2.0, q, MARBLE)
    for a, b in ((-2, -1), (-2, 1), (2, -1), (2, 1), (-1, -2), (1, -2), (-1, 2), (1, 2)):
        for yy in range(q + 1, q + 4):
            m.set(cx + a, yy, cz + b, o.pillar("pillar_column", MARBLE))
    m.set(cx, q + 1, cz, FIRE.format("true"))
    for a, b in ((-1, 0), (1, 0), (0, 1), (0, -1)):
        m.set(cx + a, q + 1, cz + b, FIRE.format("false"))
    disc(m, cx, cz, 2.3, q + 4, slab("smooth_quartz"))
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            m.set(cx + a, q + 4, cz + b, None)                             # the smoke goes out here
    for yy in range(y, q + 1):                                             # ladder all the way up
        m.set(cx + 1, yy, cz + 1, MC + "ladder[facing=west,waterlogged=false]")
        m.set(cx + 2, yy, cz + 1, MC + "stone_bricks") if yy < q else None
    m.set(cx + 1, q, cz + 1, MC + "spruce_trapdoor[facing=west,half=top,open=true,powered=false,waterlogged=false]")
    return q


def neptune(m, cx, cz):
    """The god of the sea in bronze on a base with ships' beaks, his trident in his hand."""
    y = G + 1
    m.fill(cx - 4, y, cz - 4, cx + 4, y, cz + 4, MARBLE)
    m.fill(cx - 3, y + 1, cz - 3, cx + 3, y + 5, cz + 3, QUARTZ); m.fill(cx - 3, y + 3, cz - 3, cx + 3, y + 3, cz + 3, PORPHYRY); m.fill(cx - 4, y + 6, cz - 4, cx + 4, y + 6, cz + 4, slab("smooth_quartz", "top"))
    m.fill(cx - 3, y + 6, cz - 3, cx + 3, y + 6, cz + 3, MARBLE)
    for f in ("north", "south", "east", "west"):
        dx, dz = d.STEP[f]
        for k in (-2, 0, 2):
            prow(m, cx + dx * 3 + (k if dz else 0), y + 3, cz + dz * 3 + (k if dx else 0), f)
    standing(m, cx, y + 7, cz, 2.0, PATINA, OLD2, 1, 1)
    for h in range(0, 19):                                                 # trident
        m.set(cx - 5, y + 7 + h, cz + 1, GOLD) if h in (0, 17, 18) else m.set(cx - 5, y + 7 + h, cz + 1, o.post("up", "plain", GOLD))
    m.set(cx - 5, y + 7, cz + 1, o.post("up", "plain", GOLD)); m.set(cx - 5, y + 6, cz + 1, MARBLE)
    for a in (-1, 1):
        m.set(cx - 5 + a, y + 23, cz + 1, GOLD); m.set(cx - 5 + a, y + 24, cz + 1, o.post("up", "plain", GOLD)); m.set(cx - 5 + a, y + 25, cz + 1, o.post("up", "plain", GOLD))
    m.set(cx - 5, y + 23, cz + 1, GOLD)


def portus():
    """The harbour of Ostia: a six-sided basin like that of Trajan, warehouses round it, the temple of Portunus, two moles with the lighthouse and Neptune."""
    W, D = 121, 115
    m = Model(W, 48, D)
    c, cz, R = W // 2, 56, 45
    ap = R * math.sqrt(3) / 2                                              # its sides lie north and south, its corners east and west

    def wet(x, z):
        u, v = abs(x - c), abs(z - cz)
        return v <= ap and u * math.sqrt(3) / 2 + v / 2 <= ap or z > cz and u <= 9 or z >= 107 and u <= 44
    lake = ground(m, wet)
    for x in range(W):                                                     # a dark band with white dots accompanies the quay
        for z in range(D):
            if (x, z) not in lake:
                q = max(abs(z - cz) - ap, abs(x - c) * math.sqrt(3) / 2 + abs(z - cz) / 2 - ap)
                if 5 <= q < 6 and z < 104:
                    m.set(x, G, z, MARBLE if (x + z) % 4 == 0 else BASALT(x, G, z))
    pier(m, c, 18, 45)
    # the sides: warehouses, in the north the temple between two halls
    horrea(m, 3, 3, 40, 12, "south"); horrea(m, 80, 3, 117, 12, "south")
    for s in (-1, 1):
        X = lambda v: v if s < 0 else W - 1 - v
        f = "east" if s < 0 else "west"
        a, b = sorted((X(2), X(11)))
        horrea(m, a, 17, b, 34, f); horrea(m, a, 78, b, 98, f)
        a, b = sorted((X(18), X(39)))
        horrea(m, a, 92, b, 101, "north", 7)
        treadwheel(m, X(26), 22, f); treadwheel(m, X(24), 85, f, 10)
        for z in (40, 48, 64, 72):                                         # numbered columns
            honorary(m, X(5), z, 8, [PORPHYRY, SERPENTINE, GIALLO, BRONZE][(z // 8) % 4], y=G + 1, facing=f)
        for x, z in ((X(4), 44), (X(4), 56), (X(4), 68)):
            m.set(x, G, z, GRASS); squares_pine(m, x, z)
        goods(m, [(X(x), z) for x, z in ((20, 26), (21, 26), (20, 27), (22, 25), (14, 38), (14, 39), (15, 38), (13, 74), (14, 75), (14, 74), (21, 88), (22, 88), (22, 89), (30, 15), (31, 15), (31, 16), (36, 15))], seed=3 if s < 0 else 6)
        for x, z in ((X(12), 60), (X(12), 52)):
            lamp(m, x, G + 1, z)
        for z in range(104, 107):                                          # the moles
            pass
        for x in range(19, 50, 10):
            lamp(m, X(x), G + 1, 105)
    round_temple(m, c, 9, 5, 8)
    q = roman_light(m, c + 19, 100)
    neptune(m, c - 18, 100)
    bollards(m, lake)
    for x in (c - 9, c + 9):                                               # rings of light at the head of either mole
        put(m, x + (1 if x > c else -1), G + 1, 106, QUARTZ); put(m, x + (1 if x > c else -1), G + 2, 106, LAMP)
    return m, (c, G, D - 1)


def squares_pine(m, x, z, h=8):
    """Umbrella pine."""
    for y in range(G + 1, G + 1 + h):
        m.set(x, y, z, MC + "spruce_log[axis=y]")
    leaf = MC + "spruce_leaves[distance=1,persistent=true,waterlogged=false]"
    for y, r in ((G + h, 2.4), (G + h + 1, 3.2), (G + h + 2, 2.0)):
        for a in range(-3, 4):
            for b in range(-3, 4):
                if math.hypot(a, b) <= r:
                    put(m, x + a, y, z + b, leaf)


# ------------------------------------------------------------------ Alexandria

LIME_ = mottled("natures_spirit:white_chalk", MC + "smooth_sandstone", "natures_spirit:white_chalk", MC + "calcite", "natures_spirit:white_chalk")
PALE = mottled(MC + "smooth_sandstone", MC + "cut_sandstone", MC + "smooth_sandstone", MC + "sandstone", MC + "smooth_sandstone")
REDS = mottled(MC + "polished_granite", MC + "polished_granite", MC + "granite")


def pharos(m, cx, cz, y0):
    """The Pharos: a square tower thirty high with a stair along its walls, an eight-sided one on it, a round one with the fire, Zeus on top. 62 blocks."""
    y = y0
    R, H = 8, 30
    for yy in range(y, y + H):
        k = yy - y
        r = R if k < 12 else R - (1 if k < 24 else 1)
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                e = max(abs(x - cx), abs(z - cz))
                if e >= r - 1:
                    corner = abs(x - cx) >= r - 1 and abs(z - cz) >= r - 1
                    m.set(x, yy, z, REDS(x, yy, z) if k < 3 else MARBLE if k in (3, 11, 12, 28) else LIME_(x, yy, z) if not corner else MC + "smooth_quartz")
                else:
                    m.set(x, yy, z, None)
        if k in (11,):
            for x in range(cx - R, cx + R + 1):
                for z in range(cz - R, cz + R + 1):
                    if max(abs(x - cx), abs(z - cz)) == R:
                        m.set(x, yy + 1, z, slab("smooth_quartz"))
    for k in range(5, H - 3, 6):                                           # rows of windows
        r = R if k < 12 else R - 1
        for a in (-4, 0, 4):
            for x, z, ox, oz in ((cx + a, cz - r, 0, 1), (cx + a, cz + r, 0, -1), (cx - r, cz + a, 1, 0), (cx + r, cz + a, -1, 0)):
                for q in (0, 1):
                    m.set(x, y + k + q, z, PANE); m.set(x + ox, y + k + q, z + oz, None)
    # stair: along the four walls, a landing in every corner; the shaft in the middle stays open
    a = 5
    path = [(cx - a + i, cz - a) for i in range(2 * a)] + [(cx + a, cz - a + i) for i in range(2 * a)] + [(cx + a - i, cz + a) for i in range(2 * a)] + [(cx - a, cz + a - i) for i in range(2 * a)]
    look = ["east"] * (2 * a) + ["south"] * (2 * a) + ["west"] * (2 * a) + ["north"] * (2 * a)
    inward = {"east": (0, 1), "south": (-1, 0), "west": (0, -1), "north": (1, 0)}
    yy, i = y, 1
    while yy < y + H - 1:
        x, z = path[i % len(path)]
        f = look[i % len(path)]
        ix, iz = inward[f]
        if i % (2 * a) in (0, 1):                                          # landing
            for p, q in ((0, 0), (ix, iz)):
                m.set(x + p, yy - 1, z + q, MC + "smooth_sandstone") if yy > y else None
        else:
            for p, q in ((0, 0), (ix, iz)):
                m.set(x + p, yy, z + q, stairs("smooth_sandstone", f))
                put(m, x + p, yy - 1, z + q, stairs("smooth_sandstone", d.OPP[f], "top")) if yy > y else None
            yy += 1
        if i % 10 == 5:
            wx, wz = x - ix, z - iz
            put(m, x + 0 * wx, yy + 3, z, None)
        i += 1
    for q in range(6, H - 2, 6):
        for sx, sz, f in ((cx - 6, cz, "east"), (cx + 6, cz, "west"), (cx, cz - 6, "south"), (cx, cz + 6, "north")):
            pass
    for q in range(8, H, 8):                                               # lamps on a chain down the shaft
        m.set(cx, y + q, cz, d.lantern(False)); m.set(cx, y + q - 1, cz, GOLD)
    top = y + H - 1
    r = R - 1                                                              # terrace: floor, parapet, tritons blowing on the corners
    for x in range(cx - R, cx + R + 1):
        for z in range(cz - R, cz + R + 1):
            e = max(abs(x - cx), abs(z - cz))
            m.set(x, top, z, MARBLE if e >= r else MC + "smooth_sandstone")
            if e == R:
                m.set(x, top + 1, z, QUARTZ if (x + z) % 2 else o.post("up", "turned"))
                m.set(x, top - 1, z, stairs("smooth_quartz", "south" if z == cz - R else "north" if z == cz + R else "east" if x == cx - R else "west", "top"))
    for sx in (-1, 1):
        for sz in (-1, 1):
            m.set(cx + sx * R, top + 1, cz + sz * R, MARBLE); m.set(cx + sx * R, top + 2, cz + sz * R, BRONZE); m.set(cx + sx * R, top + 3, cz + sz * R, STATUE.format("south" if sz > 0 else "north"))
    lx, lz = path[(i - 1) % len(path)]                                     # where the stair comes out
    for p in range(-1, 2):
        for q in range(-1, 2):
            if (lx + p, lz + q) in path and max(abs(lx + p - cx), abs(lz + q - cz)) == a:
                m.set(lx + p, top, lz + q, None)
    # the eight-sided storey
    H2 = 16
    for yy in range(top + 1, top + 1 + H2):
        k = yy - top - 1
        for x in range(cx - 5, cx + 6):
            for z in range(cz - 5, cz + 6):
                q = max(abs(x - cx), abs(z - cz), (abs(x - cx) + abs(z - cz)) * 0.7071)
                if q <= 4.4:
                    m.set(x, yy, z, (REDS(x, yy, z) if k == 0 else MARBLE if k in (1, H2 - 1) else GOLD if k == H2 - 2 and (x + z) % 2 else LIME_(x, yy, z)) if q > 3.3 else None)
    t2 = top + 1 + H2
    for f, (dx, dz) in d.STEP.items():
        for k in (5, 6, 10, 11):
            m.set(cx + 4 * dx, top + 1 + k, cz + 4 * dz, PANE)
    for k in range(3):                                                     # door to the terrace
        m.set(cx, top + 1 + k, cz + 4, None)
    m.set(cx, top + 4, cz + 4, GOLD)
    for yy in range(top + 1, t2 + 1):
        m.set(cx + 2, yy, cz + 1, MC + "ladder[facing=west,waterlogged=false]"); put(m, cx + 3, yy, cz + 1, MC + "smooth_sandstone")
    m.set(cx, top + 9, cz, d.lantern()); m.set(cx, top + 10, cz, CHAIN)
    for k in range(11, H2 + 1):
        m.set(cx, top + k, cz, CHAIN)
    for x in range(cx - 5, cx + 6):
        for z in range(cz - 5, cz + 6):
            q = max(abs(x - cx), abs(z - cz), (abs(x - cx) + abs(z - cz)) * 0.7071)
            if q <= 5.1:
                m.set(x, t2, z, MARBLE)
                if q > 4.4:
                    m.set(x, t2 + 1, z, o.post("up", "turned")); m.set(x, t2 - 1, z, slab("smooth_quartz", "top"))
    m.set(cx + 2, t2, cz + 1, MC + "spruce_trapdoor[facing=west,half=top,open=true,powered=false,waterlogged=false]")
    # the lantern: eight columns, the great fire between them, a cone, the god
    for i in range(8):
        a_ = math.radians(i * 45 + 22.5)
        x, z = cx + int(round(3.0 * math.cos(a_))), cz + int(round(3.0 * math.sin(a_)))
        if (x, z) == (cx + 2, cz + 1):
            x += 1
        for yy in range(t2 + 1, t2 + 7):
            m.set(x, yy, z, o.pillar("pillar_base" if yy == t2 + 1 else "pillar_capital" if yy == t2 + 6 else "pillar_column", GOLD if yy in (t2 + 1, t2 + 6) else MARBLE))
    for a_ in (-1, 0, 1):
        for b in (-1, 0, 1):
            if (a_, b) != (1, 1):
                m.set(cx + a_, t2 + 1, cz + b, MC + "shroomlight" if a_ or b else BRONZE)
                m.set(cx + a_, t2 + 2, cz + b, FIRE.format("true" if a_ == b == 0 else "false"))
    disc(m, cx, cz, 3.6, t2 + 7, MARBLE); disc(m, cx, cz, 2.6, t2 + 8, MC + "smooth_quartz"); disc(m, cx, cz, 1.3, t2 + 9, GOLD)
    m.set(cx, t2 + 10, cz, GOLD); m.set(cx, t2 + 11, cz, BRONZE); m.set(cx, t2 + 12, cz, STATUE.format("south"))
    # door in the south, up a flight
    for x in range(cx - 1, cx + 2):
        for z in range(cz + R - 1, cz + R + 1):
            for k in range(4):
                m.set(x, y + k, z, None)
    for x in (cx - 2, cx + 2):
        for k in range(5):
            m.set(x, y + k, cz + R + 1, PORPHYRY if k < 4 else GOLD)
        m.set(x, y + 5, cz + R + 1, MARBLE)
    for x in range(cx - 1, cx + 2):
        m.set(x, y + 4, cz + R + 1, MARBLE); m.set(x, y + 5, cz + R + 1, slab("smooth_quartz"))
    return t2 + 12


def obelisk(m, x, z, h, y=G + 1):
    """Needle of red granite with a gilded point."""
    m.fill(x - 2, y, z - 2, x + 2, y, z + 2, MC + "smooth_sandstone"); box(m, x - 1, y + 1, z - 1, x + 1, y + 2, z + 1, REDS)
    for a, b in ((-1, -1), (1, 1), (-1, 1), (1, -1)):
        m.set(x + a, y + 3, z + b, GOLD)
    for k in range(3, h):
        for a in ((0, 1) if k < h - 4 else (0,)):
            for b in ((0, 1) if k < h - 4 else (0,)):
                m.set(x + a, y + k, z + b, GOLD if k >= h - 3 else REDS(x + a, k, z + b) if k % 5 else MC + "chiseled_red_sandstone")


def isis(m, x0, z0, x1, z1):
    """Small temple by the water: a front of papyrus columns, slanting walls, the winged sun over the door, a goddess within."""
    y = G + 1
    m.fill(x0, G, z0, x1, G, z1, MC + "smooth_sandstone")
    H = 8
    for yy in range(y, y + H):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z == z0 or z == z1 - 4 and abs(x - (x0 + x1) // 2) > 1:
                    m.set(x, yy, z, REDS(x, yy, z) if yy == y else LIME_(x, yy, z))
    c = (x0 + x1) // 2
    for x in range(x0 + 2, x1 - 1, 4):
        if abs(x - c) > 1:
            big_pillar(m, x, z1 - 1, y, y + H - 1)
    m.fill(x0, y + H, z0, x1, y + H, z1, MC + "smooth_sandstone")
    for x in range(x0 - 1, x1 + 2):                                        # hollow cornice
        for z, f in ((z0 - 1, "south"), (z1 + 1, "north")):
            m.set(x, y + H, z, stairs("smooth_sandstone", f, "top"))
    for z in range(z0, z1 + 1):
        m.set(x0 - 1, y + H, z, stairs("smooth_sandstone", "east", "top")); m.set(x1 + 1, y + H, z, stairs("smooth_sandstone", "west", "top"))
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                m.set(x, y + H + 1, z, [MC + "blue_terracotta", MC + "red_terracotta", MC + "yellow_terracotta"][(x + z) % 3])
    for x in range(c - 1, c + 2):
        for yy in range(y, y + 4):
            m.set(x, yy, z1 - 4, None)
        m.set(x, y + 4, z1 - 4, GOLD)
    box(m, c - 1, y, z0 + 2, c + 1, y, z0 + 2, REDS); m.set(c, y + 1, z0 + 2, GOLD); m.set(c, y + 2, z0 + 2, STATUE.format("south")); m.set(c, y + H - 1, z0 + 4, d.lantern()); m.set(c, y + H - 1, z1 - 2, d.lantern())
    for x in (c - 2, c + 2):
        d.brazier(m, x, y, z0 + 2)
    picture(m, x0 + 1, y + 1 if False else y, [z1 - 4], [r_[:max(1, c - 2 - x0)] for r_ in GOD[-7:]]) if False else None


def store(m, x0, z0, x1, z1, front):
    """Granary and store of the king: whitewashed, slit windows, a flat roof with palms' trunks showing, awnings before the gates."""
    y, H = G + 1, 6
    m.fill(x0, G, z0, x1, G, z1, MC + "packed_mud")
    for yy in range(y, y + H + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, yy, z, PALE(x, yy, z) if yy < y + 2 else MC + "red_terracotta" if yy == y + H - 1 else LIME_(x, yy, z))
    m.fill(x0 + 1, y + H - 1, z0 + 1, x1 - 1, y + H - 1, z1 - 1, MC + "packed_mud")
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and (x + z) % 2:
                m.set(x, y + H + 1, z, slab("smooth_sandstone"))
    dx, dz = d.STEP[front]
    long_x = front in ("north", "south")
    fixed = {"south": z1, "north": z0, "east": x1, "west": x0}[front]
    a0, a1 = (x0, x1) if long_x else (z0, z1)
    col = ["red", "white", "blue", "white"]
    for i, mid in enumerate(range(a0 + 3, a1 - 1, 6)):
        for a in (mid, mid + 1):
            x, z = (a, fixed) if long_x else (fixed, a)
            for yy in range(y, y + 3):
                m.set(x, yy, z, None)
        for a in range(mid - 1, mid + 3):
            x, z = (a, fixed) if long_x else (fixed, a)
            for k in (1, 2):
                put(m, x + dx * k, y + 3, z + dz * k, MC + f"{col[(a + i) % 4]}_wool" if k == 1 else MC + f"{col[(a + i) % 4]}_carpet") if k == 1 else None
        x, z = (mid + 3, fixed) if long_x else (fixed, mid + 3)
        m.set(x, y + 3, z, MC + "iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]") if (mid + 3) < a1 else None
        for q in (1, 2):
            for e in range(0, 4):
                px, pz = (mid - 1 + e, fixed - dz * (2 + q)) if long_x else (fixed - dx * (2 + q), mid - 1 + e)
                if x0 < px < x1 and z0 < pz < z1:
                    put(m, px, y, pz, [HAY, JAR, SACK, POT, HAY, BARREL][(i * 5 + q * 3 + e) % 6])
        if i == 1:
            px, pz = (mid, fixed - dz * 4) if long_x else (fixed - dx * 4, mid)
            m.set(px, y, pz, CHEST.format(front)); m.set(px, y + 1, pz, None)
        lx, lz = (mid, fixed - dz * 2) if long_x else (fixed - dx * 2, mid)
        m.set(lx, y + H - 2, lz, d.lantern())


def alexandria():
    """The great harbour of Alexandria: behind the moles of Lochias and the island the Pharos, two needles before the pier, Isis by the water, the king's stores."""
    W, D = 121, 115
    m = Model(W, 74, D)
    c = W // 2

    def wet(x, z):
        u, v = x - c, z
        wob = 1.6 * math.sin(x / 9.0) + 1.1 * math.sin(z / 7.0 + 1)
        bay = 17 <= z <= 92 and 13 + wob <= x <= W - 14 - wob and math.hypot(max(0, 27 - x, x - (W - 28)), max(0, 31 - z)) <= 15 + wob * 0.3
        if z <= 17:
            return False
        island = x <= 38 and z >= 72                                        # the island of the Pharos and the causeway to it
        if island or x <= 20 and z > 60:
            return False
        lochias = x >= 86 and z >= 78 or x >= 100 and z > 60
        if lochias:
            return False
        return bay or z > 92 and abs(u) <= 24 or z > 86 and abs(u) <= 22
    lake = ground(m, wet, face=mottled(MC + "sandstone", MC + "smooth_sandstone", MC + "cut_sandstone", MC + "stone_bricks"), pave=PALE, edge=MC + "smooth_sandstone")
    pier(m, c, 18, 45, planks=MC + "jungle_planks", post=MC + "stripped_jungle_log[axis=y]", rail="jungle")
    top = pharos(m, 19, 94, G + 3)
    # its platform: two steps of granite
    for k, r in ((0, 13), (1, 11)):
        for x in range(19 - r, 19 + r + 1):
            for z in range(94 - r, 94 + r + 1):
                e = max(abs(x - 19), abs(z - 94))
                if e > 8 or k == 0 and False:
                    m.set(x, G + 1 + k, z, REDS(x, k, z) if e == r else PALE(x, k, z)) if 0 < x < W - 1 and z < D - 1 else None
                elif m.get(x, G + 1 + k, z) == AIR or True:
                    m.set(x, G + 1 + k, z, MC + "smooth_sandstone")
    for k in range(2):                                                     # steps: towards the harbour in the north, and before the door in the south
        for x in range(17, 22):
            m.set(x, G + 1 + k, 94 - (13 if k == 0 else 11) - 0, stairs("polished_granite", "south"))
            m.set(x, G + 1 + k, 94 + (13 if k == 0 else 11), stairs("polished_granite", "north"))
    for x, z in ((8, 83), (30, 83), (8, 105), (30, 105)):
        king_of_stone(m, x, z, "north" if z < 90 else "south", y=G + 2)
    # north side: the needles, Isis, stores, palms
    obelisk(m, c - 12, 12, 21); obelisk(m, c + 11, 12, 21)
    for s in (-1, 1):
        for z in (6, 12):
            lion(m, c + 6 * s, z, "south", y=G + 1)
    isis(m, 78, 2, 96, 14)
    store(m, 3, 3, 40, 11, "south"); store(m, 2, 18, 9, 52, "east"); store(m, W - 10, 18, W - 3, 52, "west")
    # Lochias: the king's pavilion on the mole
    for x in (92, 98, 104, 110):
        for z in (88, 100):
            big_pillar(m, x, z, G + 1, G + 13)
    m.fill(90, G + 14, 86, 112, G + 14, 102, MC + "smooth_sandstone")
    for x in range(89, 114):
        for z in range(85, 104):
            if x in (89, 113) or z in (85, 103):
                m.set(x, G + 14, z, [MC + "blue_terracotta", MC + "smooth_sandstone", MC + "red_terracotta", MC + "smooth_sandstone"][(x + z) % 4]); m.set(x, G + 15, z, slab("smooth_sandstone"))
    for x in range(91, 112):
        for z in range(87, 102):
            m.set(x, G, z, MC + "polished_granite" if x in (91, 111) or z in (87, 101) else [MARBLE, MC + "smooth_sandstone"][(x // 2 + z // 2) % 2])
    box(m, 99, G + 1, 91, 103, G + 1, 94, REDS); king_of_stone(m, 101, 92, "south", y=G + 2)
    for x, z in ((95, 94), (107, 94)):
        d.brazier(m, x, G + 1, z)
    for x in (95, 101, 107):
        m.set(x, G + 13, 97, d.lantern())
    for x, z, h, l in ((45, 6, 8, 1), (49, 4, 7, 0), (71, 5, 8, -1), (74, 10, 7, 0), (100, 9, 8, 0), (105, 5, 7, 1), (112, 10, 8, 0), (5, 58, 8, 1), (4, 66, 7, 0), (9, 74, 8, 0), (115, 58, 8, -1), (113, 66, 7, 0), (108, 74, 8, 0), (116, 80, 7, 0), (35, 76, 7, 0), (88, 110, 7, 0), (112, 108, 8, 0)):
        if (x, z) not in lake:
            palm(m, x, z, y=G + 1, h=h, lean=l)
    treadwheel(m, 24, 14, "south", 10) if False else None
    goods(m, [(12, 20), (13, 20), (12, 21), (11, 27), (11, 28), (11, 36), (11, 37), (12, 44), (30, 14), (31, 14), (31, 15), (22, 14), (W - 13, 21), (W - 13, 22), (W - 12, 30), (W - 12, 31), (W - 12, 40), (50, 14), (51, 14)], seed=2)
    for x, z in ((20, 74), (28, 78), (12, 70), (94, 80), (104, 70), (44, 15), (76, 16), (54, 14), (66, 14), (36, 90), (36, 104), (86, 92)):
        if (x, z) not in lake:
            lamp(m, x, G + 1, z)
    bollards(m, lake)
    return m, (c, G, D - 1)


def claw(m, c, bx1, bz0, y0):
    """The iron hand of Archimedes: a mighty crane on the eastern quay has a Roman warship by the bow and is about to let it fall. On the mole his mirror."""
    kx, tilt = c + 18, math.radians(34)
    z1, sn, cs = bz0 + 30, math.sin(tilt), math.cos(tilt)                   # the stern lies in the water at z1, the bow points north and up
    L = 27
    for x in range(kx - 4, kx + 5):
        for y in range(1, y0 + 26):
            for z in range(bz0, z1 + 8):
                u, v = z1 - z, y - (y0 - 1)
                l, h = u * cs + v * sn, -u * sn + v * cs                      # along the keel from the stern, height over the keel
                if not 0 <= l <= L or not -0.5 <= h <= 4.6:
                    continue
                w = 2.6 * min(1, (l + 2) / 6) * min(1, max(0.0, (L - l) / 9)) ** 0.7
                w *= 0.62 + 0.38 * min(1, (h + 0.6) / 2.2)
                a = abs(x - kx)
                if a > w + 0.5:
                    continue
                shell = a > w - 0.6 or h < 0.6
                deck = 2.4 <= h < 3.4
                if shell and h < 3.9:
                    m.set(x, y, z, DARK if h < 1.4 else MC + "red_terracotta" if 1.4 <= h < 2.4 and shell else SPRUCE)
                elif deck:
                    m.set(x, y, z, MC + "oak_planks")
    at = lambda l, h: (int(round(y0 - 1 + l * sn + h * cs)), int(round(z1 - l * cs + h * sn)))
    for k in range(0, 9):                                                  # broken mast, a rag of the red sail
        y, z = at(12, 3.4 + k); m.set(kx, y, z, STRIPPED.format("y"))
    for k in range(4, 8):
        for a in range(-2, 3):
            y, z = at(12.8, 3.4 + k)
            if (a * 3 + k) % 5 != 2:
                put(m, kx + a, y, z, MC + "red_wool" if abs(a) != 1 else MC + "yellow_wool")
    y, z = at(L + 0.4, 1.2); m.set(kx, y, z, BRONZE); m.set(kx, y, z - 1, GOLD)       # the ram
    for l in (6, 10, 16, 20):                                              # oars hanging down
        for s_ in (1,):
            for k in range(1, 5):
                y, z = at(l, 1.6); put(m, kx + s_ * (2 + k), y - k // 1 + 1, z, d.fence("spruce"))
    # the crane
    by, bz = at(L - 2, 4.0)
    tx, top = bx1 + 4, by + 6
    for y in range(y0, top + 1):
        for a in (-1, 1):
            for b in (-1, 1):
                off = 1 if y > y0 + 8 else 2
                m.set(tx + a * off, y, bz + b * off, STRIPPED.format("y"))
        if (y - y0) % 4 == 3:
            off = 1 if y > y0 + 8 else 2
            for k in range(-off, off + 1):
                for q, w in ((k, -off), (k, off), (-off, k), (off, k)):
                    m.set(tx + q, y, bz + w, SPRUCE)
    for i in range(-7, tx - kx + 2):
        yy = top + 1 + (1 if i > 6 else 0)
        for b in (-1, 0, 1) if i < 4 else (0,):
            m.set(tx - i, yy, bz + b, STRIPPED.format("x"))
    for q in range(3):                                                     # counterweight
        for b in (-1, 0, 1):
            m.set(tx + 6, top - q, bz + b, MC + "iron_block" if q == 1 else STONE); m.set(tx + 7, top - q, bz + b, STONE)
    yy = top + 1
    for q in range(by + 2, yy + 1):
        m.set(kx, q, bz, CHAIN)
    m.set(kx, by + 1, bz, MC + "iron_block")                                # the hand: three hooks
    for a, b in ((-1, 0), (1, 0), (0, 1), (0, -1)):
        m.set(kx + 2 * a, by + 1, bz + 2 * b, MC + "iron_block"); m.set(kx + a, by + 1, bz + b, MC + "iron_block"); m.set(kx + 2 * a, by, bz + 2 * b, MC + "iron_block"); put(m, kx + 2 * a, by - 1, bz + 2 * b, MC + "iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
    for q in range(y0 + 1, y0 + 10):                                       # a wheel in which men walk
        pass
    for a in range(-4, 5):
        for q in range(-4, 5):
            if 3.4 <= math.hypot(a, q) <= 4.5:
                m.set(tx + a, y0 + 4 + q, bz + 4, SPRUCE if (a + q) % 2 else STRIPPED.format("y"))
    m.set(tx, y0 + 4, bz + 3, STRIPPED.format("z")); m.set(tx, y0 + 4, bz + 4, STRIPPED.format("z"))


def mirror(m, cx, cz, y):
    """Burning glass of Archimedes: a bowl of polished bronze on a frame, turned to the sea."""
    for a in range(-5, 6):
        for q in range(-5, 6):
            e = math.hypot(a, q)
            if e <= 5.2:
                z = cz + (0 if e > 3.6 else -1 if e > 1.6 else -2) - (q // 3)
                m.set(cx + a, y + 7 + q, z, GOLD if e > 4.4 else BRONZE if e > 1.6 else GOLD)
    for s_ in (-1, 1):
        for q in range(0, 8):
            m.set(cx + 6 * s_, y + q, cz, STRIPPED.format("y"))
        m.set(cx + 6 * s_, y, cz + 1, stairs("spruce", "north")); m.set(cx + 6 * s_, y, cz - 1, stairs("spruce", "south"))


def syracuse():
    """The great harbour of Syracuse: the Greek harbour, and in it the engines of Archimedes at work."""
    return greek_harbour(engines=(claw, mirror))


PIECES = {"greece/wonder/syracuse": syracuse, "roma/wonder/portus": portus, "egypt/wonder/alexandria": alexandria}

if __name__ == "__main__":
    base = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome"))
    for k, f in PIECES.items():
        if sys.argv[1:] and not any(a in k for a in sys.argv[1:]):
            continue
        m, off = f()
        seal(m) if False else None
        os.makedirs(os.path.dirname(os.path.join(base, k)), exist_ok=True)
        m.save(os.path.join(base, k + ".blueprint"), k + ".blueprint", off)
        print("wrote", k, f"{m.sx}x{m.sy}x{m.sz}", len(m.blocks))
