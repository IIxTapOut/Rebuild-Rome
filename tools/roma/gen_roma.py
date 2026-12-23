"""Generates the Rebuild Rome "Roma" blueprints (Structurize format) – prestige buildings in Roman style.

    python3 tools/roma/gen_roma.py [out_dir]

Default out_dir: src/main/resources/blueprints/rebuildrome/roma (shipped in the mod jar as a Structurize pack, so
MineColonies builders can build them as decorations). Every model keeps a 1-block margin (M) around the walls for
overhangs, cornices, sills and awnings. Entrances face south (+z).
"""
import os, sys, json, math
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, stairs, slab, hollow
import details as d
import walls
import monuments
import military
import industry
import bandits
import castra
import urbs
import civic
import palatium
import ornament as o

M = 1
PLINTH = "minecraft:stone_bricks"
FLOOR = "minecraft:smooth_stone"
WALL = "minecraft:white_concrete"
BAND = "minecraft:smooth_sandstone"
TRIM = d.TRIM
BRICK = "minecraft:bricks"
WOOD = "minecraft:spruce_planks"
GRASS = "minecraft:grass_block[snowy=false]"
WATER = "minecraft:water[level=0]"
MARBLE_A = "minecraft:smooth_quartz"
MARBLE_B = "minecraft:polished_granite"
MARBLE_C = "minecraft:polished_diorite"
PAVING = ["minecraft:smooth_stone", "minecraft:polished_andesite", "minecraft:smooth_stone", "minecraft:stone_bricks"]
LEAVES = "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]"
CYPRESS = "minecraft:spruce_leaves[distance=1,persistent=true,waterlogged=false]"


def door(m, x, y, z, double=False, facing="south", wood="spruce"):
    for i, hinge in enumerate(("left", "right") if double else ("left",)):
        m.set(x + i, y, z, f"minecraft:{wood}_door[facing={facing},half=lower,hinge={hinge},open=false,powered=false]")
        m.set(x + i, y + 1, z, f"minecraft:{wood}_door[facing={facing},half=upper,hinge={hinge},open=false,powered=false]")


def mosaic(m, x0, z0, x1, z1, y=0, a=MARBLE_A, b="minecraft:terracotta", c=MARBLE_B):
    """Floor mosaic: border, diagonal lattice and a centre medallion."""
    cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                st = b
            elif abs(x - cx) + abs(z - cz) <= 1.5:
                st = c
            elif (x + z) % 3 == 0 or (x - z) % 3 == 0:
                st = b
            else:
                st = a
            m.set(x, y, z, st)


def paving(m, x0, z0, x1, z1, y=0):
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            m.set(x, y, z, PAVING[(x * 7 + z * 13) % len(PAVING)] if (x + z) % 5 else "minecraft:stone_bricks")


def walls_dressed(m, x0, z0, x1, z1, y0, h, wall=WALL):
    """Plastered walls with stone plinth, travertine band under the eaves and a stepped base outside."""
    m.walls(x0, y0, z0, x1, y0, z1, PLINTH)
    m.walls(x0, y0 + 1, z0, x1, y0 + h - 2, z1, wall)
    if wall == WALL:
        m.walls(x0, y0 + 1, z0, x1, y0 + 1, z1, "minecraft:red_terracotta")
    m.walls(x0, y0 + h - 1, z0, x1, y0 + h - 1, z1, BAND)
    d.plinth_step(m, x0, z0, x1, z1, y0)


def cypress(m, x, z, y0=1, h=5):
    m.set(x, y0 - 1, z, GRASS)
    for y in range(y0, y0 + h):
        m.set(x, y, z, CYPRESS)
    m.set(x, y0 + h, z, CYPRESS)


def fountain(m, cx, cz, y=1, r=1):
    """Basin with a quartz slab rim and water inside (water cannot flow into slabs, so nothing spills)."""
    for z in range(cz - r - 1, cz + r + 2):
        for x in range(cx - r - 1, cx + r + 2):
            m.set(x, y - 1, z, PLINTH)
            rim = abs(x - cx) == r + 1 or abs(z - cz) == r + 1
            m.set(x, y, z, slab("smooth_quartz") if rim else WATER)
    m.set(cx, y - 1, cz, "minecraft:sea_lantern")


def clear_doors(m):
    """The stepped foot of the walls must not run past a door: one would stand half a block up and hit the lintel."""
    for (x, y, z), st in list(m.blocks.items()):
        if "_door[" in st and "half=lower" in st:
            f = st.split("facing=")[1].split(",")[0]
            for g in (f, d.OPP[f]):
                dx, dz = d.STEP[g]
                step = m.get(x + dx, y, z + dz)
                if "_stairs[" in step and "half=bottom" in step and m.get(x + dx, y - 1, z + dz) != "minecraft:air":
                    m.set(x + dx, y, z + dz, None)


def trim(m):
    clear_doors(m)
    ys = [y for (_, y, _) in m.blocks]
    m.sy = max(ys) + 2 if ys else 1
    return m


def OPP_(f):
    return d.OPP[f]


# ===================================================================== temple (peripteral, landmark)
def temple():
    W, D = 19 + 2 * M, 33 + 2 * M
    m = Model(W, 26, D)
    x0, z0, x1, z1 = M, M, W - 1 - M, D - 1 - M
    P = 3
    m.fill(x0, 0, z0, x1, P, z1, PLINTH)
    m.fill(x0, P, z0, x1, P, z1, "minecraft:smooth_stone")
    m.walls(x0, P, z0, x1, P, z1, TRIM)
    # monumental stairs at the front between the side walls of the podium
    for i in range(P):                                                 # lowest step in front, the top one level with the floor
        z = z1 - i
        m.fill(x0 + 2, 1, z, x1 - 2, P, z, None)
        m.fill(x0 + 2, i + 1, z, x1 - 2, i + 1, z, stairs("quartz", "north"))
        if i:
            m.fill(x0 + 2, 1, z, x1 - 2, i, z, PLINTH)
    for (x, z) in ((x0 + 1, z1), (x1 - 1, z1)):
        m.fill(x, 1, z - 2, x, P, z, PLINTH)
        d.brazier(m, x, P + 1, z)
    # altar in front of the stairs (outside the model? keep inside: on the lowest step area)
    base = P + 1
    CH = 9
    # peristyle: columns all around
    xs = list(range(x0 + 1, x1, 2))
    zs = list(range(z0 + 1, z1 - 3, 2))
    red = "minecraft:polished_granite"
    for i, x in enumerate(xs):
        if x != (x0 + x1) // 2:                                        # the middle stays open: way and view to the door
            d.column(m, x, z1 - 4, base, CH, mat=red if i % 2 else None, trim=o.GOLD)
        d.column(m, x, z0 + 1, base, CH, mat=red if i % 2 else None, trim=o.GOLD)
    for z in zs:
        d.column(m, x0 + 1, z, base, CH, flare=True)
        d.column(m, x1 - 1, z, base, CH, flare=True)
    # second front row (pronaos depth)
    for x in [q for q in xs[1:-1] if q != (x0 + x1) // 2]:
        d.column(m, x, z1 - 7, base, CH, mat=red, trim=o.GOLD)
    # cella
    cx0, cz0, cx1, cz1 = x0 + 4, z0 + 4, x1 - 4, z1 - 10
    m.walls(cx0, base, cz0, cx1, base + CH - 1, cz1, TRIM)
    m.walls(cx0, base, cz0, cx1, base, cz1, PLINTH); m.walls(cx0, base + 1, cz0, cx1, base + 1, cz1, "minecraft:red_terracotta")
    m.walls(cx0, base + CH - 2, cz0, cx1, base + CH - 2, cz1, "minecraft:yellow_terracotta")
    d.pilasters(m, cx0, cz0, cx1, cz1, base + 1, base + CH - 2, every=3, trim=o.GOLD)
    cx = (x0 + x1) // 2
    m.clear(cx - 1, base, cz1, cx + 1, base + 4, cz1)
    m.set(cx - 1, base + 3, cz1, stairs("quartz", "west", "top")); m.set(cx + 1, base + 3, cz1, stairs("quartz", "east", "top"))
    m.fill(cx - 1, base + 4, cz1, cx + 1, base + 4, cz1, d.FRIEZE)
    m.fill(x0 + 2, P + 1 - 1, z1 - 3, x1 - 2, P, z1 - 3, TRIM)
    mosaic(m, cx0 + 1, cz0 + 1, cx1 - 1, cz1 - 1, y=P, c="rebuildrome:gilded_stone")
    # cult statue on a pedestal, braziers, banners
    m.fill(cx - 1, base, cz0 + 1, cx + 1, base, cz0 + 2, "minecraft:chiseled_stone_bricks")
    m.set(cx, base + 1, cz0 + 1, "minecraft:polished_andesite"); m.set(cx, base + 2, cz0 + 1, "minecraft:polished_andesite")
    m.set(cx, base + 3, cz0 + 1, d.GOLD); m.set(cx, base + 4, cz0 + 1, "supplementaries:statue[facing=south]")
    for x in (cx0 + 1, cx1 - 1):
        d.brazier(m, x, base, cz0 + 4)
        m.set(x, base + 4, cz0, "minecraft:red_wall_banner[facing=south]")
    for z in range(cz0 + 3, cz1, 4):
        m.set(cx, base + CH - 1, z, d.lantern()); m.set(cx, base + CH, z, TRIM)
    # entablature + roof + pediments
    eb = base + CH
    d.entablature(m, x0 + 1, z0 + 1, x1 - 1, z1 - 4, eb)
    top = d.gable_roof(m, x0 + 1, z0 + 1, x1 - 1, z1 - 4, eb + 2, axis="z", overhang=1, gable=None)
    d.pediment(m, x0 + 1, x1 - 1, z1 - 4, eb + 2)
    d.pediment(m, x0 + 1, x1 - 1, z0 + 1, eb + 2)
    return m


# ===================================================================== macellum (market hall)
GOODS = [
    ["minecraft:barrel[facing=up,open=false]", "supplementaries:sack[open=false]"],
    ["supplementaries:jar", "minecraft:decorated_pot[cracked=false,facing=north,waterlogged=false]"],
    ["minecraft:hay_block[axis=y]", "minecraft:melon"],
    ["minecraft:pumpkin", "supplementaries:sack[open=false]"],
    ["minecraft:decorated_pot[cracked=false,facing=north,waterlogged=false]", "minecraft:barrel[facing=up,open=false]"],
]
AWNINGS = ["red", "white", "green", "yellow"]


def _shop(m, cells, front, facing, idx, H):
    """Fill a shop room: floor, goods along the back wall, a counter with goods in the 2-wide opening, lantern,
    striped awning outside. cells = list of floor (x, z); front = list of the 2 opening cells in the wall."""
    goods = GOODS[idx % len(GOODS)]
    for (x, z) in cells:
        m.set(x, 0, z, "minecraft:spruce_planks")
    dx, dz = d.STEP[facing]
    back = [(x, z) for (x, z) in cells if (x - dx * 3, z - dz * 3) not in cells and (x - dx, z - dz) in cells
            or (x - dx, z - dz) not in cells]
    for i, (x, z) in enumerate(sorted(back)):
        m.set(x, 1, z, goods[i % 2])
        if i % 3 == 0:
            m.set(x, 2, z, goods[(i + 1) % 2])
    for (x, z) in front:
        for y in (1, 2, 3):
            m.set(x, y, z, "minecraft:air")
        if (x, z) != front[0]:                                         # the other half is the way in
            m.set(x, 1, z, slab("spruce", "top"))
            m.set(x, 2, z, goods[0] if (x + z) % 2 else "supplementaries:jar")
        m.set(x, 4, z, stairs("smooth_quartz", d.OPP[facing], "top"))
        m.set(x + dx, 4, z + dz, f"supplementaries:awning_{AWNINGS[idx % len(AWNINGS)]}[bottom=true,facing={facing},slanted=true]")
    cx = sum(x for x, _ in cells) // len(cells); cz = sum(z for _, z in cells) // len(cells)
    m.set(cx, H - 2, cz, d.lantern(True))


def macellum():
    """Market hall after the macella of Pompeii and Pozzuoli: shops all around a colonnaded court under one shallow
    tiled roof, a round tholos with a fountain in the middle, street shops and a pedimented porch on the front."""
    N = 37
    W = N + 2 * M
    m = Model(W, 22, W)
    x0, z0, x1, z1 = M, M, N, N                          # 1..37
    H = 6
    m.fill(0, 0, 0, W - 1, 0, W - 1, "minecraft:stone_bricks")
    walls_dressed(m, x0, z0, x1, z1, 1, H)
    fx0, fz0, fx1, fz1 = x0 + 5, z0 + 5, x1 - 5, z1 - 5   # shop fronts 6 / 32
    cx0, cz0, cx1, cz1 = x0 + 8, z0 + 8, x1 - 8, z1 - 8   # colonnade 9 / 29
    tc = (x0 + x1) // 2                                  # 19
    for y in range(1, H + 1):
        st = PLINTH if y == 1 else BAND if y == H else WALL
        for x in range(fx0, fx1 + 1):
            for z in (fz0, fz1):
                m.set(x, y, z, st)
        for z in range(fz0, fz1 + 1):
            for x in (fx0, fx1):
                m.set(x, y, z, st)
    wing = [7, 12, 17, 22, 27]                           # room starts along the wings (rooms 4 long)
    parts = [6, 11, 16, 21, 26, 31, 32]
    for k in parts:
        m.fill(x0 + 1, 1, k, fx0 - 1, H, k, WALL); m.fill(fx1 + 1, 1, k, x1 - 1, H, k, WALL)
        m.fill(k, 1, z0 + 1, k, H, fz0 - 1, WALL)
    front_parts = [6, 11, 16, 22, 27, 32]
    for k in front_parts:
        m.fill(k, 1, fz1 + 1, k, H, z1 - 1, WALL)
    idx = 0
    for a0 in wing:
        a1 = a0 + 3
        _shop(m, [(x, z) for x in range(x0 + 1, fx0) for z in range(a0, a1 + 1)], [(fx0, a0 + 1), (fx0, a0 + 2)], "east", idx, H); idx += 1
        _shop(m, [(x, z) for x in range(fx1 + 1, x1) for z in range(a0, a1 + 1)], [(fx1, a0 + 1), (fx1, a0 + 2)], "west", idx, H); idx += 1
        _shop(m, [(x, z) for x in range(a0, a1 + 1) for z in range(z0 + 1, fz0)], [(a0 + 1, fz0), (a0 + 2, fz0)], "south", idx, H); idx += 1
    for (a0, a1) in ((2, 5), (7, 10), (12, 15), (23, 26), (28, 31), (33, 36)):
        mid = (a0 + a1) // 2
        _shop(m, [(x, z) for x in range(a0, a1 + 1) for z in range(fz1 + 1, z1)], [(mid, z1), (mid + 1, z1)], "south", idx, H)
        idx += 1
    for (cx, cz) in ((x0 + 2, z0 + 2), (x1 - 3, z0 + 2)):
        m.fill(cx, 1, cz, cx + 1, 1, cz + 1, "minecraft:barrel[facing=up,open=false]")
        m.fill(cx + (2 if cx < tc else -1), 1, z0 + 5, cx + (2 if cx < tc else -1), 2, z0 + 5, None)    # store room behind the corner shop
    # entrance passage, mosaic, porch with pediment
    e0, e1 = tc - 2, tc + 2
    m.clear(e0, 1, fz1, e1, 4, z1)
    for z in range(fz1, z1 + 1):
        m.fill(e0, 5, z, e1, 5, z, TRIM)
    mosaic(m, e0, fz1, e1, z1)
    for x in (e0 - 1, e1 + 1):
        d.column(m, x, z1 + 1, 0, H + 1, mat="minecraft:polished_granite", trim=o.GOLD)
    m.fill(e0 - 1, H + 1, z1 + 1, e1 + 1, H + 1, z1 + 1, TRIM)
    for x in (e0 - 2, e1 + 2):
        m.set(x, 3, z1 + 1, "supplementaries:sconce_wall[facing=south,lit=true]")
    # portico: paved walk, columns, architrave ring, lanterns
    for x in range(fx0 + 1, fx1):
        for z in range(fz0 + 1, fz1):
            m.set(x, 0, z, "minecraft:smooth_stone")
    red = "minecraft:polished_granite"
    for i, x in enumerate(range(cx0, cx1 + 1, 2)):
        for z in (cz0, cz1):
            d.column(m, x, z, 1, H, mat=red if i % 2 else None, trim=o.MARBLE)
    for i, z in enumerate(range(cz0, cz1 + 1, 2)):
        for x in (cx0, cx1):
            d.column(m, x, z, 1, H, mat=red if i % 2 else None, trim=o.MARBLE)
    for x in range(cx0, cx1 + 1):
        for z in (cz0, cz1):
            if m.get(x, H, z) == "minecraft:air":
                m.set(x, H, z, TRIM)
    for z in range(cz0, cz1 + 1):
        for x in (cx0, cx1):
            if m.get(x, H, z) == "minecraft:air":
                m.set(x, H, z, TRIM)
    for k in range(fz0 + 3, fz1, 5):
        for x in (fx0 + 1, fx1 - 1):
            m.set(x, H - 1, k, d.lantern(True))
        m.set(k, H - 1, fz0 + 1, d.lantern(True))
    d.low_hip_roof(m, x0, z0, x1, z1, H + 1, holes=[(cx0 + 1, cz0 + 1, cx1 - 1, cz1 - 1)])
    # gable of the porch: runs back until the market roof is higher
    cells, ghosts = {}, {}
    for x in range(e0 - 2, e1 + 3):
        dd = min(x - (e0 - 2), e1 + 2 - x)
        for z in range(z1 - 8, z1 + 3):
            hip = H + 1 + (z1 + 1 - z) // 2                            # height of the market roof in this row
            (cells if z <= z1 + 1 and H + 2 + dd // 2 > hip else ghosts)[(x, z)] = dd
    for (x, z) in cells:
        for y in range(H + 1, H + 2 + ghosts.get((x, z), cells[(x, z)]) // 2):
            if "shingle" in m.get(x, y, z):
                m.set(x, y, z, None)
    o.tiles(m, cells, H + 2, rake=lambda x, z: z == z1 + 1, ghosts=ghosts)
    d.pediment(m, e0 - 1, e1 + 1, z1 + 1, H + 2, relief=False)
    m.set(tc, H + 2, z1 + 1, "rebuildrome:gilded_stone")
    # pilasters on the outer walls at the partitions
    for k in [1] + parts[:-1] + [x1]:
        for (px, pz) in ((x0, k), (x1, k), (k, z0)):
            o.shaft(m, px, pz, 2, H - 1, o.MARBLE, o.GOLD, "squarepillar")
    for k in front_parts:
        o.shaft(m, k, z1, 2, H - 1, o.MARBLE, o.GOLD, "squarepillar")
    # court: paving, planted corners, tholos with fountain and conical roof
    paving(m, cx0 + 1, cz0 + 1, cx1 - 1, cz1 - 1)
    for (px, pz) in ((cx0 + 2, cz0 + 2), (cx1 - 2, cz0 + 2), (cx0 + 2, cz1 - 2), (cx1 - 2, cz1 - 2)):
        cypress(m, px, pz)
    for (dx, dz) in ((3, 0), (-3, 0), (0, 3), (0, -3), (2, 2), (2, -2), (-2, 2), (-2, -2)):
        d.column(m, tc + dx, tc + dz, 1, H, mat="minecraft:polished_granite", trim=o.GOLD)
    for x in range(tc - 4, tc + 5):
        for z in range(tc - 4, tc + 5):
            r = math.hypot(x - tc, z - tc)
            if 2.4 <= r <= 3.6 and m.get(x, H, z) == "minecraft:air":
                m.set(x, H, z, TRIM)
            if r <= 3.6:
                m.set(x, H + 1, z, TRIM if r > 2.4 else "minecraft:air")
            if 3.6 < r <= 4.5:
                m.set(x, H + 1, z, slab("smooth_quartz", "bottom"))
    civic.round_dome(m, tc, tc, 3, H + 2)
    fountain(m, tc, tc, 1, r=1)
    for (bx, bz) in ((tc - 5, tc), (tc + 5, tc), (tc, tc - 5), (tc, tc + 5)):
        m.set(bx, 1, bz, stairs("spruce", "south" if bz < tc else "north" if bz > tc else "east" if bx < tc else "west"))
    return m


# ===================================================================== villa rustica (country estate)
def villa_rustica():
    """Roman country estate as found in the Rhine provinces: portico villa with two corner pavilions (pars urbana),
    barn and stable/wine press (pars rustica), courtyard with well, vineyard and orchard, low enclosure wall."""
    W, D = 43, 35
    m = Model(W, 20, D)
    ex0, ez0, ex1, ez1 = 1, 1, W - 2, D - 2
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    # enclosure wall with a gate in the south
    gx = W // 2
    for x in range(ex0, ex1 + 1):
        for z in range(ez0, ez1 + 1):
            if x in (ex0, ex1) or z in (ez0, ez1):
                m.set(x, 0, z, PLINTH)
                m.set(x, 1, z, PLINTH); m.set(x, 2, z, WALL); m.set(x, 3, z, slab("smooth_stone"))
    m.clear(gx - 2, 1, ez1, gx + 2, 3, ez1)
    for x in (gx - 3, gx + 3):
        m.fill(x, 1, ez1, x, 3, ez1, PLINTH); m.set(x, 4, ez1, TRIM); m.set(x, 5, ez1, d.lantern(False))
    # paths: gate -> house door, cross path to barn and stable
    for z in range(16, ez1 + 1):
        for x in (gx - 1, gx, gx + 1):
            m.set(x, 0, z, "minecraft:dirt_path")
    for x in range(11, 32):
        m.set(x, 0, 22, "minecraft:dirt_path"); m.set(x, 0, 23, "minecraft:dirt_path")
    # ---------------- pars urbana: main house, portico between two corner pavilions
    hx0, hz0, hx1, hz1 = 11, 3, 31, 11
    H = 5
    m.fill(hx0, 0, hz0, hx1, 0, hz1, FLOOR)
    walls_dressed(m, hx0, hz0, hx1, hz1, 1, H)
    for k in (16, 26):
        m.fill(k, 1, hz0 + 1, k, H - 1, hz1 - 1, WALL)
        m.clear(k, 1, 7, k, 2, 7)
    mosaic(m, 17, hz0 + 1, 25, hz1 - 1)
    door(m, gx - 1, 1, hz1, double=True)
    for x in (gx - 4, gx + 4, hx0 + 2, hx1 - 2):
        d.window(m, x, 2, hz0, "north", shutters="spruce")
    for (x, z) in ((hx0, 6), (hx0, 9), (hx1, 6), (hx1, 9)):
        d.window(m, x, 2, z, "west" if x == hx0 else "east", shutters="spruce")
    # triclinium (west room): couches around a table; east room: bedroom + desk
    for z in (5, 6, 7):
        m.set(12, 1, z, stairs("spruce", "west"))
    m.set(14, 1, 6, d.fence("spruce")); m.set(14, 2, 6, "minecraft:spruce_pressure_plate[powered=false]")
    m.set(28, 1, 4, "minecraft:red_bed[facing=south,occupied=false,part=head]")
    m.set(28, 1, 5, "minecraft:red_bed[facing=south,occupied=false,part=foot]")
    m.set(30, 1, 4, "minecraft:chest[facing=south,type=single,waterlogged=false]")
    m.set(30, 1, 9, "minecraft:lectern[facing=west,has_book=false,powered=false]")
    m.set(27, 1, 9, "minecraft:bookshelf")
    m.set(12, 1, 10, "minecraft:furnace[facing=east,lit=true]")
    m.set(12, 1, 4, "minecraft:barrel[facing=up,open=false]")
    for x in (13, 21, 29):
        m.set(x, H - 1, 7, d.lantern(True))
    d.statue_plinth(m, 21, 1, 4)
    d.cornice(m, hx0, hz0, hx1, hz1, H)
    d.low_hip_roof(m, hx0, hz0, hx1, hz1, H + 1)
    # corner pavilions (two storeys), portico between them
    for (px0, px1) in ((hx0, hx0 + 4), (hx1 - 4, hx1)):
        pz0, pz1 = hz1, hz1 + 4
        m.fill(px0, 0, pz0, px1, 0, pz1, FLOOR)
        walls_dressed(m, px0, pz0, px1, pz1, 1, H + 3)
        cxp = (px0 + px1) // 2
        d.window(m, cxp, 2, pz1, "south", shutters="spruce")
        d.window(m, cxp, 5, pz1, "south", shutters="spruce")
        d.window(m, px0 if px0 == hx0 else px1, 5, pz0 + 2, "west" if px0 == hx0 else "east")
        m.clear(px1 if px0 == hx0 else px0, 1, pz0 + 2, px1 if px0 == hx0 else px0, 2, pz0 + 2)
        m.fill(px0 + 1, 4, pz0 + 1, px1 - 1, 4, pz1 - 1, "minecraft:spruce_planks")
        m.set(cxp, 3, pz0 + 2, d.lantern(True))
        d.cornice(m, px0, pz0, px1, pz1, H + 3)
        d.low_hip_roof(m, px0, pz0, px1, pz1, H + 4)
        d.planter(m, px0 + 1, 1, pz1 - 1)
    qz = hz1 + 3
    for x in range(hx0 + 5, hx1 - 4):
        m.set(x, 0, hz1 + 1, FLOOR); m.set(x, 0, hz1 + 2, FLOOR); m.set(x, 0, qz, FLOOR)
    for x in range(hx0 + 6, hx1 - 4, 2):
        d.column(m, x, qz, 1, H - 1)
    for x in range(hx0 + 5, hx1 - 4):
        if m.get(x, H - 1, qz) == "minecraft:air":
            m.set(x, H - 1, qz, TRIM)
        pass
    o.shed(m, hx0 + 5, qz - 2, hx1 - 5, qz + 1, H, "north")
    for x in (hx0 + 7, hx1 - 7):
        m.set(x, H - 2, qz - 1, d.lantern(True))
    # ---------------- pars rustica: barn (west) and stable with wine press (east)
    for (bx0, bx1, kind) in ((2, 10, "barn"), (32, 40, "stable")):
        bz0, bz1 = 15, 29
        m.fill(bx0, 0, bz0, bx1, 0, bz1, "minecraft:coarse_dirt" if kind == "stable" else "minecraft:spruce_planks")
        walls_dressed(m, bx0, bz0, bx1, bz1, 1, 6)
        dx = bx1 if kind == "barn" else bx0
        m.clear(dx, 1, 21, dx, 3, 23)
        m.fill(dx, 4, 21, dx, 4, 23, "minecraft:stripped_spruce_log[axis=z]")
        for z in (18, 26):
            d.window(m, bx0 if kind == "barn" else bx1, 3, z, "west" if kind == "barn" else "east")
        d.gable_roof(m, bx0, bz0, bx1, bz1, 7, axis="z", gable=WALL)
        if kind == "barn":
            for z in range(bz0 + 1, bz1):
                for x in (bx0 + 1, bx0 + 2):
                    m.set(x, 1, z, "minecraft:hay_block[axis=y]")
                    if z % 3:
                        m.set(x, 2, z, "minecraft:hay_block[axis=y]")
            for z in range(bz0 + 1, bz1, 2):
                m.set(bx1 - 1, 1, z, "minecraft:barrel[facing=up,open=false]")
                m.set(bx1 - 2, 1, z, "supplementaries:sack[open=false]")
        else:
            for z in range(bz0 + 1, bz1):
                m.set(bx1 - 4, 1, z, d.fence("spruce", north=True, south=True) if z not in (18, 22, 26) else d.fence("spruce", north=True, south=True, east=True))
            for z in (18, 22, 26):
                for x in (bx1 - 3, bx1 - 2, bx1 - 1):
                    m.set(x, 1, z, d.fence("spruce", east=True, west=True))
            for z in (19, 23, 27):
                m.set(bx1 - 1, 1, z, "minecraft:hay_block[axis=y]")
            m.set(bx0 + 2, 1, bz0 + 2, "minecraft:grindstone[face=floor,facing=south]")
            m.set(bx0 + 1, 1, bz0 + 2, "minecraft:cauldron")
            m.set(bx0 + 1, 1, bz0 + 3, "minecraft:composter[level=0]")
            for z in range(bz0 + 5, bz1, 2):
                m.set(bx0 + 1, 1, z, "minecraft:barrel[facing=east,open=false]")
                m.set(bx0 + 1, 2, z, "minecraft:barrel[facing=east,open=false]")
        for z in (bz0 + 4, bz1 - 4):
            m.set((bx0 + bx1) // 2, 5, z, d.lantern(True))
    # ---------------- courtyard: well, vineyard (left), orchard (right)
    wx, wz = gx, 25
    for x in range(wx - 1, wx + 2):
        for z in range(wz - 1, wz + 2):
            m.set(x, 0, z, PLINTH)
            m.set(x, 1, z, WATER if (x, z) == (wx, wz) else PLINTH)
    m.set(wx, 0, wz, WATER)
    for (x, z) in ((wx - 1, wz - 1), (wx + 1, wz + 1)):
        m.set(x, 2, z, d.fence("spruce")); m.set(x, 3, z, d.fence("spruce"))
    o.hipped(m, wx - 1, wz - 1, wx + 1, wz + 1, 4, overhang=0)
    m.set(wx, 3, wz, "minecraft:chain[axis=y,waterlogged=false]")
    for x in range(13, 19):
        for z in range(26, 32):
            if z % 2 == 0:
                m.set(x, 0, z, "minecraft:coarse_dirt")
                m.set(x, 1, z, d.fence("oak", east=x < 18, west=x > 13))
                m.set(x, 2, z, "minecraft:flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]" if (x + z) % 3 else LEAVES)
            else:
                m.set(x, 0, z, "minecraft:dirt_path")
    for (tx, tz) in ((25, 27), (29, 27), (25, 31), (29, 31), (27, 29)):
        m.set(tx, 1, tz, "minecraft:oak_log[axis=y]"); m.set(tx, 2, tz, "minecraft:oak_log[axis=y]")
        for ddx in (-1, 0, 1):
            for ddz in (-1, 0, 1):
                m.set(tx + ddx, 3, tz + ddz, LEAVES)
        m.set(tx, 4, tz, LEAVES)
    for x in (gx - 3, gx + 3):
        cypress(m, x, 17)
    return m


# ===================================================================== Supplementaries detail pass
def supplement(m):
    """Detail pass for the older Roma buildings: wall sconces beside outer doors, glass jars on shop counters."""
    added = 0
    for (x, y, z), st in list(m.blocks.items()):
        if "_door[" in st and "half=lower" in st:
            f = st.split("facing=")[1].split(",")[0].split("]")[0]
            for out in (f, d.OPP[f]):
                dx, dz = d.STEP[out]
                along = (1, 0) if out in ("north", "south") else (0, 1)
                for sgn in (-1, 1):
                    wx, wz = x + sgn * along[0], z + sgn * along[1]
                    if "_door" in m.get(wx, y, wz):
                        wx, wz = x + 2 * sgn * along[0], z + 2 * sgn * along[1]
                    solid = m.get(wx, y + 2, wz) not in ("minecraft:air",) and "door" not in m.get(wx, y + 2, wz)
                    if solid and m.get(wx + dx, y + 2, wz + dz) == "minecraft:air" and m.get(wx + dx, y, wz + dz) == "minecraft:air":
                        m.set(wx + dx, y + 2, wz + dz, f"supplementaries:sconce_wall[facing={out},lit=true]")
                        added += 1
                        break                       # one sconce per door is enough
                else:
                    continue
                break
        elif st.startswith("minecraft:decorated_pot") and "spruce_slab[type=top" in m.get(x, y - 1, z) and (x + z) % 2 == 0:
            m.set(x, y, z, "supplementaries:jar")
            added += 1
    return added


# ===================================================================== output
BUILDINGS = {
    "civil/domus{l}": (urbs.domus, range(1, 6)),
    "civil/insula{l}": (urbs.insula, range(1, 6)),
    "religion/temple": (lambda _: temple(), [0]),
    "civic/forum": (lambda _: urbs.forum(), [0]),
    "civic/basilica": (lambda _: civic.basilica(), [0]),
    "civic/palatium": (lambda _: palatium.palatium(), [0]),
    "civic/thermae": (lambda _: civic.thermae(), [0]),
    "civic/macellum": (lambda _: macellum(), [0]),
    "civic/moneta": (lambda _: civic.moneta(), [0]),
    "civil/villa_rustica": (lambda _: villa_rustica(), [0]),
}


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "..",
                                                            "src/main/resources/blueprints/rebuildrome/roma")
    out = os.path.abspath(out)
    for name, (fn, levels) in BUILDINGS.items():
        for lvl in levels:
            rel = name.format(l=lvl) + ".blueprint"
            m = fn(lvl)
            if name.split("/")[-1].split("{")[0] == "temple":
                supplement(m)
            trim(m)
            hollow(m)
            os.makedirs(os.path.dirname(os.path.join(out, rel)), exist_ok=True)
            m.save(os.path.join(out, rel), rel, (m.sx // 2, 1, m.sz - 1 - M))
            print("wrote", rel, f"{m.sx}x{m.sy}x{m.sz}")
    for rel, fn in {**walls.PIECES, **monuments.PIECES, **military.PIECES, **industry.PIECES}.items():
        m, off = fn()
        trim(m)
        hollow(m)
        path = os.path.join(out, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        m.save(path, rel + ".blueprint", off)
        print("wrote", rel + ".blueprint", f"{m.sx}x{m.sy}x{m.sz}")
    # dev-only composite of the wall set for the client autotest gallery (outside the Roma pack folder)
    m, off = walls.preview()
    trim(m)
    dev = os.path.join(os.path.dirname(out), "dev")
    os.makedirs(dev, exist_ok=True)
    m.save(os.path.join(dev, "walls_preview.blueprint"), "walls_preview.blueprint", off)
    bdir = os.path.join(os.path.dirname(out), "bandits")
    os.makedirs(bdir, exist_ok=True)
    for name, fn in bandits.PIECES.items():
        m, off = fn()
        trim(m)
        m.save(os.path.join(bdir, name + ".blueprint"), name + ".blueprint", off)
        print("wrote bandits/" + name + ".blueprint", f"{m.sx}x{m.sy}x{m.sz}")
    cdir = os.path.join(os.path.dirname(out), "castra")
    os.makedirs(cdir, exist_ok=True)
    for name, fn in castra.PIECES.items():
        m, off = fn()
        trim(m)
        m.save(os.path.join(cdir, name + ".blueprint"), name + ".blueprint", off)
        print("wrote castra/" + name + ".blueprint", f"{m.sx}x{m.sy}x{m.sz}")
    m, off = monuments.bridge_preview()
    trim(m)
    m.save(os.path.join(dev, "bridge_preview.blueprint"), "bridge_preview.blueprint", off)
    m, off = monuments.aqueduct_preview()
    trim(m)
    m.save(os.path.join(dev, "aqueduct_preview.blueprint"), "aqueduct_preview.blueprint", off)
    with open(os.path.join(out, "pack.json"), "w") as f:
        json.dump({"version": "1", "pack-format": 1, "name": "Roma", "authors": ["Rebuild Rome"],
                   "desc": "Römische Prachtbauten: Tempel, Forum, Basilika, Thermen, Domus, Insula, Stadtmauer mit Türmen und Tor.",
                   "mods": ["structurize"], "icon": "icon.png"}, f, indent=2)


if __name__ == "__main__":
    main()
