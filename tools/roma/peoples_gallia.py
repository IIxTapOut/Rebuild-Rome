"""Gallic buildings: timber-framed houses under deep, half-hipped reed roofs with a smoke gablet, from the farm cottage to
the gallery house of the nobles of Corent and Bibracte; murus Gallicus (rubble laced with oak beams, their ends showing in
the face); raised granaries; coopers, smiths and dyers; the grove (nemeton) and a sanctuary after Gournay-sur-Aronde.

    python3 tools/roma/peoples_gallia.py
"""
from peoples_parts import *

OA, SP, DO = MC + "oak", MC + "spruce", MC + "dark_oak"
POST, SPOST, BEAM = log("oak"), log("oak", stripped=True), MC + "stripped_oak_log"
REED, REED2 = NS + "coconut_thatch", NS + "evergreen_thatch"
DAUB, BRACE, FRAME, CROSS = SU + "daub", SU + "daub_brace", SU + "daub_frame", SU + "daub_cross_brace"
RED, OCHRE, YELLOW, WHITE = NS + "red_kaolin", NS + "orange_kaolin", NS + "yellow_kaolin", NS + "white_chalk"
RUBBLE = [MC + "cobblestone", MC + "stone", MC + "cobblestone", MC + "andesite", MC + "mossy_cobblestone"]
YARD = [MC + "coarse_dirt", MC + "dirt_path", MC + "dirt_path", MC + "packed_mud", MC + "coarse_dirt"]
PAVED = [MC + "cobblestone", MC + "gravel", MC + "andesite", MC + "stone", MC + "gravel"]
LEAVES = "oak_leaves[distance=1,persistent=true,waterlogged=false]"
W = 19


# ------------------------------------------------------------------------------------------------------------- parts

def reed(m, x0, z0, x1, z1, y, over=2, hips=2, main=REED, edge=REED2, axis="x", gable=None, fill=OA + "_planks"):
    """Half-hipped reed roof over the walls x0..x1, z0..z1: `hips` courses run round all four sides, above them the short
    sides end in a small gable (`gable`, else boards with a smoke shutter). `y` = eaves, `over` blocks outside the walls. Returns the ridge y."""
    X0, Z0, X1, Z1 = x0 - over, z0 - over, x1 + over, z1 + over

    def gable_at(q, lo, hi, facing):                                   # boards with a shutter for the smoke in the middle
        return gable or (tr(DO, facing, "top", True) if q in ((lo + hi) // 2, (lo + hi + 1) // 2) else DO + "_planks")
    span = (Z1 - Z0 if axis == "x" else X1 - X0) + 1
    n = span // 2
    for i in range(n):
        k = min(i, hips)
        a0, a1 = (X0 + k, X1 - k) if axis == "x" else (X0 + i, X1 - i)
        c0, c1 = (Z0 + i, Z1 - i) if axis == "x" else (Z0 + k, Z1 - k)
        blk = edge if i == 0 else main
        if i < hips:
            for x in range(a0 + 1, a1):
                m.set(x, y + i, c0, st(blk, "south")); m.set(x, y + i, c1, st(blk, "north"))
            for z in range(c0 + 1, c1):
                m.set(a0, y + i, z, st(blk, "east")); m.set(a1, y + i, z, st(blk, "west"))
            m.set(a0, y + i, c0, st(edge, "south", shape="outer_left")); m.set(a1, y + i, c0, st(edge, "south", shape="outer_right"))
            m.set(a0, y + i, c1, st(edge, "north", shape="outer_right")); m.set(a1, y + i, c1, st(edge, "north", shape="outer_left"))
        elif axis == "x":
            for x in range(a0, a1 + 1):
                b = edge if x in (a0, a1) else blk
                m.set(x, y + i, c0, st(b, "south")); m.set(x, y + i, c1, st(b, "north"))
            for z in range(c0 + 1, c1):
                for x, f in ((a0 + 1, "west"), (a1 - 1, "east")):
                    m.set(x, y + i, z, gable_at(z, c0, c1, f))
            if i == hips and hips > 0:                                 # shelf that closes the gap below the gable
                for z in range(c0, c1 + 1):
                    for x in (a0, a0 + 1, a1 - 1, a1):
                        put(m, x, y + i - 1, z, sl(edge, "top"))
        else:
            for z in range(c0, c1 + 1):
                b = edge if z in (c0, c1) else blk
                m.set(a0, y + i, z, st(b, "east")); m.set(a1, y + i, z, st(b, "west"))
            for x in range(a0 + 1, a1):
                for z, f in ((c0 + 1, "north"), (c1 - 1, "south")):
                    m.set(x, y + i, z, gable_at(x, a0, a1, f))
            if i == hips and hips > 0:
                for x in range(a0, a1 + 1):
                    for z in (c0, c0 + 1, c1 - 1, c1):
                        put(m, x, y + i - 1, z, sl(edge, "top"))
    for x in range(x0, x1 + 1):                                        # the walls go up to the underside of the roof
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                close_up(m, x, y, z, fill)
    top = y + n
    if span % 2:
        mid = (Z0 + Z1) // 2 if axis == "x" else (X0 + X1) // 2
        lo, hi = (X0 + min(n, hips), X1 - min(n, hips)) if axis == "x" else (Z0 + min(n, hips), Z1 - min(n, hips))
        for q in range(lo, hi + 1):
            m.set(*((q, top, mid) if axis == "x" else (mid, top, q)), sl(edge))
        for q in (lo, hi):                                             # crossed ridge poles
            p = (q, mid) if axis == "x" else (mid, q)
            m.set(p[0], top, p[1], sl(edge, "double")); m.set(p[0], top + 1, p[1], fence(SP))
    return top


def close_up(m, x, y, z, fill=OA + "_planks"):
    """Fills the wall line from y up to the roof above it (nothing if there is no roof)."""
    if not any(not free(m, x, q, z) for q in range(y + 1, m.sy)):
        return
    while free(m, x, y, z) or m.get(x, y, z).startswith((BEAM, MC + "stripped_spruce_log[axis=x", MC + "stripped_spruce_log[axis=z")):
        put(m, x, y, z, fill)
        y += 1


def dormer(m, c, z1, y, half=2, depth=3, eaves=None, over=2, face=DAUB, main=REED, edge=REED2, lamp=True, post=SPOST, beam=BEAM):
    """Gabled porch in front of a south door, growing out of the reed roof; y = its eaves."""
    ey = eaves if eaves is not None else y - 1
    front = z1 + depth

    def surface(z):                                                    # height of the main roof at z
        return ey + (z1 + over - z)
    for z in range(front, z1 - half - 2, -1):
        for i in range(half + 2):
            x0, x1, h = c - half - 1 + i, c + half + 1 - i, y + i
            for x in ({x0, x1} if x0 < x1 else {c}):
                if z > z1 + over or h >= surface(z):
                    s = sl(edge) if x0 >= x1 else st(edge if z == front else main, "east" if x < c else "west")
                    m.set(x, h, z, s)
            if z1 < z <= z1 + over or z > z1 + over:                   # room below the porch roof
                for x in range(x0 + 1, x1):
                    m.set(x, h, z, None)
    for x in range(c - half, c + half + 1):
        for q in range(1, y):
            for z in range(z1 + 1, front):
                m.set(x, q, z, None)
        for i in range(half + 1):
            if abs(x - c) <= half - i and y + i > y:
                m.set(x, y + i, front - 1, face)
    for x in (c - half, c + half):
        for q in range(1, y):
            m.set(x, q, front - 1, post)
        m.set(x, 0, front - 1, MC + "cobblestone")
    for x in range(c - half, c + half + 1):
        m.set(x, y, front - 1, beam + "[axis=x]")
    if lamp:
        m.set(c, y - 1, front - 1, d.lantern())
    return front


def murus(m, x0, z0, x1, z1, y0, y1, gap=()):
    """Murus Gallicus: courses of rubble with the heads of the cross beams showing in every other course."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            for z in ((z0, z1) if x not in (x0, x1) else range(z0, z1 + 1)):
                if (x, z) in gap:
                    continue
                along = x - x0 if z in (z0, z1) else z - z0
                corner = x in (x0, x1) and z in (z0, z1)
                if corner:
                    s = MC + "stone_bricks"
                elif (y - y0) % 2 == 1 and along % 2 == 0:
                    s = log("oak", "z" if z in (z0, z1) else "x")
                else:
                    s = mix(RUBBLE, x, y, z)
                m.set(x, y, z, s)


def frame(m, x0, z0, x1, z1, y0, y1, paint=None, every=3, fill=DAUB, post=POST):
    """Oak frame with daub; `paint` = coloured lowest band."""
    timber(m, x0, z0, x1, z1, y0, y1, post, fill, BRACE if fill == DAUB else None, every=every)
    if paint:
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if (x in (x0, x1) or z in (z0, z1)) and m.get(x, y0, z) != post:
                    m.set(x, y0, z, paint)
    ring_beam(m, x0, z0, x1, z1, y1 + 1, BEAM)


def doorway(m, x, y, z, wood="oak", h=3):
    door(m, x, y, z, wood)
    for s in (-1, 1):
        for q in range(h):
            m.set(x + s, y + q, z, SPOST)
    m.set(x, y + 2, z, BEAM + "[axis=x]")


def boar(m, x, z, h=5, colour="green"):
    """Boar standard on a tall pole."""
    for y in range(1, h + 1):
        m.set(x, y, z, fence(SP))
    m.set(x, h + 1, z, MC + "piglin_head[powered=false,rotation=8]")
    banner(m, x, h - 1, z + 1, colour, "south")


def oak(m, x, z, h=5, r=3, trunk="oak"):
    """Broad oak."""
    for y in range(1, h + 2):
        m.set(x, y, z, log(trunk))
    for dy in range(-1, r + 1):
        rr = r + 0.4 - max(0, dy) * 0.75 - (0.6 if dy < 0 else 0)
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if dx * dx + dz * dz <= rr * rr and mix([1, 1, 1, 1, 1, 0], x + dx, h + dy, z + dz) + (abs(dx) + abs(dz) < r) > 0:
                    put(m, x + dx, h + 1 + dy, z + dz, MC + LEAVES)
    for dx, dz, a in ((1, 0, "x"), (-1, 0, "x"), (0, 1, "z"), (0, -1, "z")):
        m.set(x + dx, h, z + dz, f"{MC}{trunk}_wood[axis={a}]")


def store(m, x0, z0, x1, z1, y, n=99):
    """Barrels, sacks and jars along the back wall."""
    k = 0
    for x in range(x0, x1 + 1):
        if free(m, x, y, z0) and k < n:
            m.set(x, y, z0, [barrel(), SU + "sack[open=false]", barrel("south"), pot(), barrel()][k % 5])
            if k % 5 == 0:
                put(m, x, y + 1, z0, barrel("south"))
            k += 1


def furnish(m, x0, z0, x1, z1, y, level, c=None):
    """Room of a farming family: hearth with a kettle, beds on the short sides, loom, table, checked rugs from level 3."""
    c = c if c is not None else (x0 + x1) // 2
    zm = (z0 + z1) // 2
    hearth(m, c, zm, MC + "cobblestone", y)
    m.set(c - 1, y, zm, sl(MC + "cobblestone")); m.set(c + 1, y, zm, sl(MC + "cobblestone"))
    bed(m, x0, y, z0, "green"); m.set(x0 + 1, y, z0, chest())
    bed(m, x1, y, z0, "yellow" if level > 2 else "brown"); m.set(x1 - 1, y, z0, MC + "loom[facing=south]")
    m.set(x0, y, z1, barrel()); put(m, x0, y + 1, z1, barrel("south") if level > 1 else AIR)
    m.set(x1, y, z1, SU + "sack[open=false]")
    shelf(m, x0, y + 1, z1 - 1, "east"); shelf(m, x1, y + 1, z1 - 1, "west")
    if x1 - x0 >= 8:
        table(m, c + 3, zm + 1, y, OA)
        m.set(c - 3, y, z0, barrel()); m.set(c - 2, y, z0, pot())
    if level >= 3:
        for x in range(c - 2, c + 3):
            for z in (z0 + 1, z0 + 2):
                if z < zm:
                    put(m, x, y, z, MC + ("green_carpet" if (x + z) % 2 else "yellow_carpet"))
        sconce(m, x0, y + 1, zm, "east"); sconce(m, x1, y + 1, zm, "west")


def wicker(m, cells, y=1):
    for x, z in cells:
        put(m, x, y, z, fence(SP))


def pigs(m, x0, z0, x1, z1, gate=None):
    """Pig sty: churned mud, trough, low shelter."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, 0, z, mix([MC + "mud", MC + "coarse_dirt", MC + "podzol[snowy=false]", MC + "mud"], x, 0, z))
    wicker(m, [(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1) if (x in (x0, x1) or z in (z0, z1)) and (x, z) != gate])
    if gate:
        m.set(gate[0], 1, gate[1], f"{SP}_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
    m.set(x0 + 1, 1, z1 - 1, MC + "water_cauldron[level=2]"); m.set(x0 + 1, 1, z0 + 1, SU + "fodder[layers=4]")


def granary_box(m, x0, z0, x1, z1, deck=3, h=2):
    """Raised granary on posts with mushroom stones, reed roof."""
    for x in (x0, x1):
        for z in (z0, z1):
            m.set(x, 0, z, MC + "cobblestone")
            for y in range(1, deck):
                m.set(x, y, z, POST)
    if x1 - x0 > 4:
        for z in (z0, z1):
            for y in range(1, deck):
                m.set((x0 + x1) // 2, y, z, POST)
    m.fill(x0, deck, z0, x1, deck, z1, OA + "_planks")
    for x in range(x0, x1 + 1):
        m.set(x, deck, z0, BEAM + "[axis=x]"); m.set(x, deck, z1, BEAM + "[axis=x]")
    timber(m, x0, z0, x1, z1, deck + 1, deck + h, POST, OA + "_planks", every=2)
    ring_beam(m, x0, z0, x1, z1, deck + h + 1, BEAM)
    return reed(m, x0, z0, x1, z1, deck + h + 1, over=1, hips=1)


# ------------------------------------------------------------------------------------------------------------ houses

def house(level):
    m = Model(W, 26, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    c = W // 2
    [cottage, farmhouse, longhouse, farmstead, gallery_house][level - 1](m, c)
    return m, (c, 1, W - 2)


def track(m, c, z0, z1, mat=YARD, half=1):
    ground(m, c - half, z0, c + half, z1, mat)


def cottage(m, c):
    x0, z0, x1, z1 = 5, 4, 13, 10
    track(m, c, z1 + 1, W - 1)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "packed_mud")
    frame(m, x0, z0, x1, z1, 1, 3, every=4)
    doorway(m, c, 1, z1)
    for x in (x0 + 2, x1 - 2):
        m.set(x, 2, z1, PANE)
    m.set(x0, 2, 7, PANE); m.set(x1, 2, 7, PANE)
    reed(m, x0, z0, x1, z1, 3, hips=3, main=REED2, edge=SP)
    for x in (c - 1, c, c + 1):                                        # the reed is cut back over the door
        m.set(x, 3, z1 + 2, None)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 1)
    m.set(c, 4, 7, CHANDELIER); m.set(c, 5, 7, BEAM + "[axis=x]")
    for x in range(x0 + 1, x1):
        put(m, x, 5, 7, BEAM + "[axis=x]")
    garden(m, 1, 13, 5, 17)
    pigs(m, 13, 13, 17, 17, gate=(13, 15))
    m.set(3, 1, 11, MC + "hay_block[axis=y]"); m.set(2, 1, 11, MC + "hay_block[axis=x]"); m.set(2, 2, 11, MC + "hay_block[axis=z]")
    for x in (15, 16, 17):
        m.set(x, 1, 2, log("oak", "z")); m.set(x, 2, 2, log("oak", "z") if x != 17 else sl(OA))


def farmhouse(m, c):
    x0, z0, x1, z1 = 4, 3, 14, 10
    track(m, c, z1 + 1, W - 1)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "packed_mud")
    masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE)
    frame(m, x0, z0, x1, z1, 2, 3, every=5)
    m.set(c, 1, z1, None); doorway(m, c, 1, z1)
    for x in (x0 + 2, x1 - 2):
        window(m, x, 2, z1, "south", SP); window(m, x, 2, z0, "north", SP)
    window(m, x0, 2, 6, "west", SP); window(m, x1, 2, 6, "east", SP)
    reed(m, x0, z0, x1, z1, 3, hips=3)
    dormer(m, c, z1, 4, half=2, depth=3, eaves=3)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 2)
    for x in range(x0 + 1, x1):
        put(m, x, 5, 6, BEAM + "[axis=x]")
    m.set(c, 4, 6, CHANDELIER)
    garden(m, 1, 14, 5, 17)
    granary_box(m, 14, 13, 16, 15, deck=2, h=1)
    m.set(15, 1, 14, barrel()); m.set(15, 2, 13, None) if False else None
    wicker(m, [(x, W - 1) for x in range(W) if abs(x - c) > 1] + [(0, z) for z in range(12, W)] + [(W - 1, z) for z in range(12, W)])
    m.set(1, 1, 2, MC + "beehive[facing=south,honey_level=3]"); m.set(1, 1, 4, MC + "beehive[facing=south,honey_level=1]")
    for x in range(6, 12):
        m.set(x, 1, 1, log("oak", "z")); m.set(x, 2, 1, sl(OA) if x in (6, 11) else log("oak", "z"))


def longhouse(m, c):
    x0, z0, x1, z1 = 3, 3, 15, 11
    track(m, c, z1 + 1, W - 1)
    m.fill(x0, 0, z0, x1, 0, z1, OA + "_planks")
    masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE)
    frame(m, x0, z0, x1, z1, 2, 4, paint=RED, every=3)
    m.set(c, 1, z1, None); doorway(m, c, 1, z1)
    for x in (x0 + 2, x1 - 2):
        window(m, x, 3, z1, "south", SP, box=True); window(m, x, 3, z0, "north", SP)
    for z in (5, 9):
        window(m, x0, 3, z, "west", SP); window(m, x1, 3, z, "east", SP)
    reed(m, x0, z0, x1, z1, 4, hips=3)
    dormer(m, c, z1, 5, half=2, depth=3, eaves=4, face=FRAME)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 3)
    for x in range(x0 + 1, x1):
        for z in (5, 9):
            put(m, x, 5, z, BEAM + "[axis=x]")
    for x in (6, 12):
        for q in (1, 2, 3, 4):
            put(m, x, q, 5, SPOST); put(m, x, q, 9, SPOST)
    m.set(c, 5, 7, BEAM + "[axis=z]"); m.set(c, 5, 6, BEAM + "[axis=z]"); m.set(c, 5, 8, BEAM + "[axis=z]"); m.set(c, 4, 7, CHANDELIER)
    garden(m, 1, 14, 5, 17)
    well(m, 15, 15, MC + "cobblestone", OA, SP)
    wicker(m, [(x, W - 1) for x in range(W) if abs(x - c) > 1] + [(0, z) for z in range(13, W)] + [(W - 1, z) for z in range(13, W)])
    for x in (c - 2, c + 2):
        m.set(x, 1, W - 1, POST); m.set(x, 2, W - 1, d.lantern(False))
    m.set(17, 1, 2, MC + "beehive[facing=east,honey_level=3]"); m.set(1, 1, 3, MC + "composter[level=5]")


def farmstead(m, c):
    """Main house and a barn wing round a fenced yard."""
    ground(m, 3, 10, 12, 17, YARD); track(m, c, 10, W - 1)
    x0, z0, x1, z1 = 2, 2, 12, 9
    m.fill(x0, 0, z0, x1, 0, z1, OA + "_planks")
    masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE)
    frame(m, x0, z0, x1, z1, 2, 4, paint=OCHRE, every=5)
    dx = 7
    m.set(dx, 1, z1, None); doorway(m, dx, 1, z1)
    for x in (4, 10):
        window(m, x, 3, z1, "south", SP, box=True); window(m, x, 3, z0, "north", SP)
    window(m, x0, 3, 5, "west", SP)
    reed(m, x0, z0, x1, z1, 4, over=1, hips=2)
    dormer(m, dx, z1, 5, half=2, depth=3, eaves=4, over=1, face=FRAME)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 4, c=dx)
    for x in range(x0 + 1, x1):
        put(m, x, 5, 5, BEAM + "[axis=x]")
    m.set(dx, 4, 5, CHANDELIER)
    # barn: open to the yard, hay loft
    bx0, bz0, bx1, bz1 = 13, 4, 17, 15
    m.fill(bx0, 0, bz0, bx1, 0, bz1, MC + "coarse_dirt")
    for z in range(bz0, bz1 + 1):
        post = (z - bz0) % 3 == 0 or z == bz1
        for y in range(1, 5):
            m.set(bx1, y, z, POST if post else (MC + "cobblestone" if y == 1 else OA + "_planks" if y < 4 else DAUB))
            if post and z > z1:
                m.set(bx0, y, z, POST)
    for x in range(bx0, bx1 + 1):
        for z in (bz0, bz1):
            for y in range(1, 5):
                m.set(x, y, z, POST if x in (bx0, bx1) else (MC + "cobblestone" if y == 1 else OA + "_planks" if y < 4 else DAUB))
    ring_beam(m, bx0, bz0, bx1, bz1, 5, BEAM)
    reed(m, bx0, bz0, bx1, bz1, 5, over=1, hips=2, axis="z")
    for z in range(bz0 + 1, 10):
        for x in range(bx0 + 1, bx1):
            m.set(x, 4, z, sl(OA, "top"))
            if (x + z) % 3:
                m.set(x, 5, z, MC + "hay_block[axis=y]")
    m.set(15, 4, 9, None); m.set(15, 5, 9, None)
    for y in (1, 2, 3, 4):
        m.set(16, y, 9, MC + "ladder[facing=west,waterlogged=false]")
    m.set(bx1, 1, 9, MC + "cobblestone"); m.set(bx1, 2, 9, OA + "_planks"); m.set(16, 5, 9, None)
    for z in (11, 13):
        m.set(14, 1, z, fence(SP)); m.set(15, 1, z, fence(SP))
    m.set(16, 1, 14, SU + "fodder[layers=6]"); m.set(16, 1, 12, SU + "fodder[layers=3]"); m.set(16, 1, 10, MC + "water_cauldron[level=3]")
    m.set(14, 1, 6, barrel()); m.set(15, 1, 6, barrel()); m.set(16, 1, 6, SU + "sack[open=false]"); m.set(14, 2, 6, barrel("south"))
    m.set(15, 4, 12, d.lantern()); m.set(15, 5, 12, BEAM + "[axis=x]"); m.set(14, 5, 12, BEAM + "[axis=x]"); m.set(16, 5, 12, BEAM + "[axis=x]")
    garden(m, 1, 12, 4, 16)
    gap = {(c - 1, W - 1), (c, W - 1), (c + 1, W - 1)}
    yard_wall(m, 0, 11, W - 1, W - 1, RUBBLE, sl(MC + "cobblestone"), gap=gap | {(x, 11) for x in range(W)})
    for x in (c - 2, c + 2):
        for q in (1, 2, 3):
            m.set(x, q, W - 1, POST)
        m.set(x, 4, W - 1, d.lantern(False))
    m.set(5, 1, 11, st(OA, "north")); m.set(10, 1, 11, st(OA, "north"))


def gallery_house(m, c):
    """Noble of the oppidum: murus Gallicus below, a painted storey with an open gallery above."""
    x0, z0, x1, z1 = 3, 2, 15, 10
    ground(m, c - 6, 12, c + 6, 17, PAVED); track(m, c, 12, W - 1, PAVED)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "stone_bricks")
    murus(m, x0, z0, x1, z1, 1, 4)
    doorway(m, c, 1, z1, "dark_oak")
    for x in (x0 + 3, x1 - 3):
        m.set(x, 2, z1, wall(MC + "cobblestone")); m.set(x, 2, z0, wall(MC + "cobblestone"))
    # upper storey
    m.fill(x0, 5, z0, x1, 5, z1, OA + "_planks"); ring_beam(m, x0, z0, x1, z1, 5, BEAM)
    frame(m, x0, z0, x1, z1, 6, 8, paint=RED, every=4, fill=WHITE, post=SPOST)
    for x in range(x0 + 1, x1):                                        # painted frieze
        for z in (z0, z1):
            if m.get(x, 8, z) == WHITE:
                m.set(x, 8, z, YELLOW if x % 2 else OCHRE)
    for z in range(z0 + 1, z1):
        for x in (x0, x1):
            if m.get(x, 8, z) == WHITE:
                m.set(x, 8, z, YELLOW if z % 2 else OCHRE)
    door(m, c, 6, z1, "dark_oak")
    for x in (5, 13):
        window(m, x, 7, z1, "south", DO); window(m, x, 7, z0, "north", DO, box=True)
    window(m, x0, 7, 6, "west", DO, box=True); window(m, x1, 7, 6, "east", DO, box=True)
    # gallery on posts under the deep eaves
    for x in range(x0, x1 + 1):
        for z in (z1 + 1, z1 + 2):
            m.set(x, 5, z, sl(OA, "top"))
        m.set(x, 6, z1 + 2, fence(DO)); m.set(x, 0, z1 + 1, MC + "stone_bricks"); m.set(x, 0, z1 + 2, MC + "stone_bricks")
    for z in (z1 + 1,):
        m.set(x0, 6, z, fence(DO)); m.set(x1, 6, z, fence(DO))
    for x in range(x0, x1 + 1, 4):
        for y in range(1, 9):
            m.set(x, y, z1 + 2, SPOST if y != 5 else BEAM + "[axis=x]")
    for x in range(x0, x1 + 1):
        put(m, x, 9, z1 + 2, BEAM + "[axis=x]")
        for s in (1, 3):
            if (x - x0) % 4 == s:
                put(m, x, 8, z1 + 2, st(OA, "west" if s == 1 else "east", "top"))
    reed(m, x0, z0, x1, z1 + 2, 9, over=1, hips=3)
    for x in range(x0 + 1, x1):
        close_up(m, x, 9, z1, WHITE if x % 4 != 3 else SPOST)
    for x in (x0, x1):                                                 # stairs to the gallery along the west side
        pass
    for i in range(5):
        z = z1 - 3 + i
        m.set(x0 - 1, 1 + i, z, st(OA, "south"))
        for q in range(1, 1 + i):
            m.set(x0 - 1, q, z, mix(RUBBLE, x0, q, z))
        if i < 4:
            m.set(x0 - 2, 1 + i, z, fence(DO)) if i else None
    m.set(x0, 6, z1 + 1, None); m.set(x0 - 1, 5, z1 + 2, sl(OA, "top")); m.set(x0 - 1, 6, z1 + 2, fence(DO))
    # below: store with the wine amphorae and barrels, kitchen
    store(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1)
    hearth(m, 6, 7, MC + "bricks"); m.set(5, 1, 7, MC + "smoker[facing=east,lit=true]"); table(m, 11, 7, 1, OA)
    for z in (5, 8):
        put(m, x1 - 1, 1, z, pot()); put(m, x1 - 1, 1, z + 1, SU + "urn")
    for x in (6, 12):
        m.set(x, 4, 6, d.lantern())
    # above: hall
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 6, 5)
    for x in range(x0 + 1, x1):
        put(m, x, 9, 6, BEAM + "[axis=x]")
    m.set(c, 8, 6, CHANDELIER)
    for x in (7, 11):
        banner(m, x, 8, z1 + 1, "green", "south") if False else None
        m.set(x, 8, z1 + 1, d.lantern())
    # court
    gap = {(c - 1, W - 1), (c, W - 1), (c + 1, W - 1)}
    yard_wall(m, 0, 0, W - 1, W - 1, RUBBLE, sl(MC + "cobblestone"), gap=gap, h=2)
    for x in (c - 2, c + 2):
        for q in range(1, 5):
            m.set(x, q, W - 1, POST)
    for x in range(c - 3, c + 4):
        m.set(x, 5, W - 1, sl(REED2, "double") if abs(x - c) < 3 else st(REED2, "east" if x < c else "west")); m.set(x, 6, W - 1, sl(REED) if abs(x - c) < 3 else None)
    m.set(c, 4, W - 1, MC + "piglin_wall_head[facing=south,powered=false]") if False else m.set(c, 4, W - 1, d.lantern())
    boar(m, 3, 15, 5); boar(m, 15, 15, 5, "yellow")
    for x, z in ((1, 13), (17, 13), (1, 17), (17, 17)):
        m.set(x, 0, z, GRASS); m.set(x, 1, z, MC + "rose_bush[half=lower]"); m.set(x, 2, z, MC + "rose_bush[half=upper]")


def hut(level):
    """Small home (13 × 13): craftsman's hut, weaver's house, house with a loft in the south gable."""
    n, c = 13, 6
    m = Model(n, 20, n)
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS)
    x0, z0, x1, z1 = (3, 2, 9, 7) if level == 1 else (2, 2, 10, 8)
    track(m, c, z1 + 1, n - 1)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "packed_mud" if level < 3 else OA + "_planks")
    if level > 1:
        masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE)
    h = 3 if level < 3 else 4
    frame(m, x0, z0, x1, z1, 1 if level == 1 else 2, h, paint=[None, YELLOW, OCHRE][level - 1], every=4)
    m.set(c, 1, z1, None); doorway(m, c, 1, z1)
    if level > 1:
        for x in (x0 + 2, x1 - 2):
            window(m, x, 3 if level == 3 else 2, z1, "south", SP, box=level == 3)
    window(m, x0, h - 1, 5, "west", SP); window(m, x1, h - 1, 5, "east", SP)
    if level < 3:
        reed(m, x0, z0, x1, z1, 4, over=1, hips=2, main=REED if level == 2 else REED2, edge=REED2 if level == 2 else SP)
    else:
        top = reed(m, x0, z0, x1, z1, 5, over=1, hips=0, axis="z", gable=FRAME)
        m.set(c, 8, z1 - 0, PANE) if m.get(c, 8, z1) != AIR else None
    hearth(m, c, 4, MC + "cobblestone"); bed(m, x0 + 1, 1, z0 + 1, "green"); m.set(x1 - 1, 1, z0 + 1, chest()); m.set(x1 - 2, 1, z0 + 1, barrel())
    m.set(x1 - 1, 1, z1 - 1, pot()); m.set(x0 + 1, 1, z1 - 1, SU + "sack[open=false]")
    if level > 1:
        m.set(x1 - 1, 1, 5, MC + "loom[facing=west]"); shelf(m, x0 + 1, 2, 5, "east"); m.set(x0 + 1, 1, 6, barrel())
        for x in range(x0 + 1, x1):
            put(m, x, h + 1, 5, BEAM + "[axis=x]")
        m.set(c, h, 5, d.lantern())
    if level == 3:                                                     # sleeping loft
        for x in range(x0 + 1, x1):
            for z in range(z0 + 1, 5):
                put(m, x, 5, z, sl(OA, "top"))
        m.set(c, 5, 4, None); bed(m, c + 1, 6, z0 + 1, "yellow"); m.set(x1 - 1, 6, z0 + 1, chest())
        for y in range(1, 6):
            m.set(x1 - 1, y, 4, f"{MC}ladder[facing=west,waterlogged=false]")
        m.set(x1 - 1, 5, 4, f"{MC}ladder[facing=west,waterlogged=false]"); m.set(x1 - 1, 6, 4, None)
        dormer(m, c, z1, 5, half=1, depth=2, eaves=5, over=1, face=FRAME)
    if level == 1:
        garden(m, 1, 9, 4, 11); m.set(9, 1, 10, MC + "hay_block[axis=y]"); m.set(10, 1, 10, MC + "hay_block[axis=x]")
        for z in (3, 4, 5):
            m.set(11, 1, z, log("oak", "x")); m.set(11, 2, z, log("oak", "x") if z < 5 else sl(OA))
    elif level == 2:                                                   # dyed cloth on a rack
        rack(m, 9, 11, 3, "x", ("green", "yellow", "red")); garden(m, 1, 10, 4, 11)
    else:
        garden(m, 0, 10, 3, 12); m.set(10, 1, 10, barrel()); m.set(11, 1, 10, barrel()); m.set(10, 2, 10, barrel("south")); m.set(12, 1, 3, MC + "beehive[facing=south,honey_level=2]")
    return m, (c, 1, n - 2)


def rack(m, x, z, n, axis, colours, h=3):
    """Drying rack: checked cloth hanging from a beam."""
    for q in range(n + 2):
        px, pz = (x - 1 + q, z) if axis == "x" else (x, z - 1 + q)
        end = q in (0, n + 1)
        if end:
            for y in range(1, h):
                m.set(px, y, pz, fence(SP))
        m.set(px, h, pz, f"{MC}stripped_spruce_log[axis={axis}]")
        if not end:
            for y in range(h - 1, 0 if h > 3 else 1 - 1, -1):
                if y >= 1 and not (y == 1 and q % 2):
                    m.set(px, y, pz, f"{MC}{colours[(q + y) % len(colours)]}_wool")


# ------------------------------------------------------------------------------------------------------ chief's seat

def hall(level):
    """Assembly hall of the vergobret: great aisled hall; higher levels add stone, a porch and gate towers."""
    WX, WZ = 29, 25
    m = Model(WX, 32, WZ)
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    c = WX // 2
    x0, z0, x1, z1 = 4, 2, 24, 13
    ground(m, c - 2, z1 + 1, c + 2, WZ - 1, YARD if level < 3 else PAVED)
    if level >= 3:
        ground(m, 3, 17, WX - 4, WZ - 2, PAVED)
    m.fill(x0, 0, z0, x1, 0, z1, OA + "_planks")
    if level < 3:
        masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE); y0 = 2
    else:
        murus(m, x0, z0, x1, z1, 1, 4); y0 = 5
    paint = [None, OCHRE, RED, RED, RED][level - 1]
    y1 = y0 + (3 if level < 3 else 2)
    frame(m, x0, z0, x1, z1, y0, y1, paint=paint, every=4, fill=DAUB if level < 5 else WHITE)
    if level == 5:
        for x in range(x0 + 1, x1):
            for z in (z0, z1):
                if m.get(x, y1, z) == WHITE:
                    m.set(x, y1, z, YELLOW if x % 2 else OCHRE)
    for s in (-1, 0):                                                  # double door
        door(m, c + s, 1, z1, "dark_oak", hinge="left" if s else "right")
    for x in (c - 2, c + 1):
        for q in range(1, 4):
            m.set(x, q, z1, SPOST)
    for x in (c - 1, c):
        m.set(x, 3, z1, BEAM + "[axis=x]")
    wy = y0 + 1 if level < 3 else y0 + 1
    for x in (x0 + 2, x0 + 6, x1 - 6, x1 - 2):
        window(m, x, wy, z1, "south", DO, box=level in (2, 5)); window(m, x, wy, z0, "north", DO)
    for z in (5, 10):
        window(m, x0, wy, z, "west", DO); window(m, x1, wy, z, "east", DO)
    ry = y1 + 1
    top = reed(m, x0, z0, x1, z1, ry, over=2, hips=3, main=REED2 if level == 1 else REED, edge=SP if level == 1 else REED2)
    zm = (z0 + z1) // 2
    if level > 1:                                                      # ridge posts; boar heads on the outer ones of the great halls
        for x in (x0 + 2, c, x1 - 2):
            y = finial(m, x, zm, SP)
            if level > 3 and x != c:
                m.set(x, y + 1, zm, MC + "piglin_head[powered=false,rotation=%d]" % (4 if x < c else 12))
    # inside: aisle posts, long hearth, benches, high seat
    for x in range(x0 + 4, x1 - 2, 4):
        for z in (z0 + 3, z1 - 3):
            for q in range(1, ry + 2):
                m.set(x, q, z, SPOST)
    for x in range(x0 + 1, x1):
        for z in (z0 + 3, z1 - 3):
            m.set(x, ry, z, BEAM + "[axis=x]") if free(m, x, ry, z) or True else None
    for x in (c - 6, c + 5):
        hearth(m, x, zm, MC + "cobblestone"); m.set(x + 1, 0, zm, MC + "cobblestone"); m.set(x + 1, 1, zm, campfire())
        for z in range(z0 + 4, z1 - 3):
            m.set(x, ry, z, BEAM + "[axis=z]")
        m.set(x, ry - 1, zm + 1, CHANDELIER)
        for q in range(-2, 4):
            put(m, x + q, 1, zm - 2, st(OA, "south")) if abs(q) < 4 else None
            put(m, x + q, 1, zm + 2, st(OA, "north"))
    for x in range(c - 2, c + 2):
        for z in range(z0 + 2, z1):
            put(m, x, 1, z, MC + ("green_carpet" if (x + z) % 2 else "yellow_carpet"))
    for x in range(c - 3, c + 3):
        m.set(x, 1, z0 + 1, OA + "_planks"); m.set(x, 1, z0 + 2, st(OA, "north"))
    for s in (-1, 0):
        m.set(c + s, 2, z0 + 1, st(DO, "north"))
    for x, col in ((c - 3, "green"), (c + 2, "yellow")):
        banner(m, x, 4 if level < 3 else 4, z0 + 1, col, "south"); m.set(x, 2, z0 + 1, d.lantern(False))
    for s in (-1, 1):
        sx = x0 + 1 if s < 0 else x1 - 1
        for k, z in enumerate(range(z0 + 1, z1, 2)):
            put(m, sx, 1, z, [barrel(), barrel("east" if s < 0 else "west"), chest("east" if s < 0 else "west"), SU + "sack[open=false]", pot(), barrel()][k % 6])
            if k % 6 == 0:
                put(m, sx, 2, z, barrel("east" if s < 0 else "west"))
        for x in (sx - s * 1 + 0, sx - s * 3):
            bed(m, x, 1, z0 + 1, "green" if s < 0 else "yellow") if free(m, x, 1, z0 + 1) else None
    if level >= 3:                                                     # shields on the wall between the windows
        for x in range(x0 + 4, x1, 4):
            if abs(x - c) > 2:
                banner(m, x, y0, z1 + 1, ("green", "yellow", "red")[(x // 4) % 3], "south")
    if level >= 2:
        dormer(m, c, z1, ry + 0 if level < 3 else 5, half=3, depth=4, eaves=ry, over=2, face=FRAME, lamp=False)
        for x in (c - 1, c + 1):
            m.set(x, (ry if level < 3 else 5) - 1, z1 + 3, d.lantern())
    if level >= 4:
        for tx in (1, WX - 8):
            tower_body(m, tx, 15, 7, 12 if level == 4 else 15)
        for x in list(range(8, c - 3)) + list(range(c + 4, WX - 8)):
            for q in (1, 2):
                m.set(x, q, 21, mix(RUBBLE, x, q, 21) if q == 1 or x % 2 else log("oak", "z"))
            m.set(x, 3, 21, fence(OA))
    if level >= 3:
        boar(m, c - 5, 16 if level < 4 else 23, 6); boar(m, c + 5, 16 if level < 4 else 23, 6, "yellow")
        for s in (-1, 1):
            m.set(c + 4 * s, 1, 19, MC + "cobblestone"); m.set(c + 4 * s, 2, 19, campfire())
    else:
        garden(m, 2, 18, 7, 22); pigs(m, 20, 18, 26, 23, gate=(20, 20))
        m.set(10, 1, 20, barrel()); m.set(10, 1, 21, barrel()); m.set(10, 2, 20, barrel("south"))
    return m, (c, 1, WZ - 2)


def tower_body(m, x, z, n, h):
    """Gate and watch tower: murus Gallicus below, open fighting deck, reed cap."""
    x1, z1, cx, cz = x + n - 1, z + n - 1, x + n // 2, z + n // 2
    a0, a1, b0, b1 = x + 1, x1 - 1, z + 1, z1 - 1
    m.fill(a0, 0, b0, a1, 0, b1, MC + "cobblestone")
    murus(m, a0, b0, a1, b1, 1, 5)
    doorway(m, cx, 1, b1)
    frame(m, a0, b0, a1, b1, 6, h - 5, paint=RED, every=2)
    m.fill(a0, 5, b0, a1, 5, b1, OA + "_planks"); ring_beam(m, a0, b0, a1, b1, 5, BEAM)
    deck = h - 4
    m.fill(x, deck, z, x1, deck, z1, OA + "_planks")
    for q in range(n):
        for p in ((x + q, z), (x + q, z1), (x, z + q), (x1, z + q)):
            m.set(p[0], deck + 1, p[1], OA + "_planks" if q % 2 else fence(OA))
    for q in range(1, n - 1):
        m.set(x + q, deck - 1, z, st(OA, "south", "top")); m.set(x + q, deck - 1, z1, st(OA, "north", "top"))
        m.set(x, deck - 1, z + q, st(OA, "east", "top")); m.set(x1, deck - 1, z + q, st(OA, "west", "top"))
    for px in (x, x1):
        for pz in (z, z1):
            for y in range(deck, deck + 4):
                m.set(px, y, pz, POST)
    ring_beam(m, x, z, x1, z1, deck + 4, BEAM)
    X0, Z0 = x, z
    top = hip(m, x, z, x1, z1, deck + 5, REED, REED2, over=1)
    finial(m, cx, cz, SP)
    for y in range(1, deck + 1):
        m.set(cx, y, b0 + 1, MC + "ladder[facing=south,waterlogged=false]")
        if m.get(cx, y, b0) in (AIR, PANE):
            m.set(cx, y, b0, OA + "_planks")
    m.set(cx, deck + 1, b0 + 1, tr(OA, "south", "bottom")) if False else None
    m.set(a0 + 1, 1, b0 + 1, barrel()); m.set(a1 - 1, 1, b0 + 1, MC + "hay_block[axis=y]"); m.set(a1 - 1, 6, b0 + 1, chest("west")) if n > 6 else None
    m.set(cx, deck + 4, cz, BEAM + "[axis=x]"); m.set(cx, deck + 3, cz, d.lantern())
    for q in range(x + 1, x1):
        put(m, q, deck + 4, cz, BEAM + "[axis=x]")
    m.set(cx, 4, b1 - 1, d.lantern()) if m.get(cx, 5, b1 - 1) != AIR else None
    return top


# --------------------------------------------------------------------------------------------------------- workshops

def plot(w, dz, h=20):
    m = Model(w, h, dz)
    m.fill(0, 0, 0, w - 1, 0, dz - 1, GRASS)
    return m


def open_hall(m, x0, z0, x1, z1, h=4, back=RUBBLE, hips=2, over=1):
    """Workshop roof on posts: closed at the back, open to the yard."""
    for x in range(x0, x1 + 1):
        for y in range(1, h + 1):
            m.set(x, y, z0, POST if (x - x0) % 4 == 0 or x == x1 else mix(back, x, y, z0) if y < 3 else DAUB)
    for z in range(z0 + 1, z1):
        for x in (x0, x1):
            for y in range(1, h + 1):
                if z < (z0 + z1) // 2 + 1:
                    m.set(x, y, z, mix(back, x, y, z) if y < 3 else DAUB)
    for x in range(x0, x1 + 1, 4):
        for y in range(1, h + 1):
            m.set(x, y, z1, POST)
    for y in range(1, h + 1):
        m.set(x1, y, z1, POST)
    ring_beam(m, x0, z0, x1, z1, h + 1, BEAM)
    for x in range(x0 + 1, x1):
        if (x - x0) % 4 in (1, 3):
            put(m, x, h, z1, st(OA, "west" if (x - x0) % 4 == 1 else "east", "top"))
    return reed(m, x0, z0, x1, z1, h + 1, over=over, hips=hips)


def smithy():
    """Smiths of Bibracte: open forge hall, bloomery and charcoal clamp in the yard."""
    m = plot(17, 16)
    ground(m, 2, 2, 14, 12, [MC + "coarse_dirt", MC + "gravel", MC + "cobblestone", MC + "coarse_dirt"])
    top = open_hall(m, 2, 2, 14, 9)
    for x in (6, 7, 8):
        m.set(x, 1, 3, MC + "bricks"); m.set(x, 2, 3, MC + "bricks" if x != 7 else MC + "magma_block"); m.set(x, 3, 3, None if x == 7 else wall(MC + "brick")); m.set(x, 4, 3, MC + "bricks")
    m.set(7, 1, 3, MC + "blast_furnace[facing=south,lit=true]")
    for y in range(4, top + 3):
        m.set(8, y, 3, MC + "bricks")
    m.set(8, top + 3, 3, campfire())
    m.set(7, 1, 5, MC + "anvil[facing=south]"); m.set(10, 1, 6, MC + "anvil[facing=east]"); m.set(5, 1, 3, MC + "water_cauldron[level=3]")
    m.set(12, 1, 4, MC + "grindstone[face=floor,facing=south]"); m.set(13, 1, 3, MC + "smithing_table"); m.set(12, 1, 3, chest()); m.set(3, 1, 3, barrel()); m.set(3, 1, 4, barrel()); m.set(3, 2, 3, barrel("south"))
    m.set(10, 1, 3, MC + "iron_block"); m.set(11, 1, 3, MC + "raw_iron_block"); shelf(m, 10, 3, 3, "south"); shelf(m, 12, 3, 3, "south"); shelf(m, 4, 3, 3, "south")
    for x in range(3, 14):
        put(m, x, 5, 6, BEAM + "[axis=x]")
    for x in (5, 11):
        m.set(x, 4, 6, d.lantern())
    for x, z, h in ((3, 13, 3), (2, 13, 1), (4, 13, 1), (3, 12, 1)):  # bloomery
        for y in range(1, h + 1):
            m.set(x, y, z, MC + "mud_bricks")
    m.set(3, 1, 14, MC + "furnace[facing=south,lit=true]"); m.set(3, 4, 13, campfire())
    for dx in range(-2, 3):                                            # charcoal clamp
        for dz in range(-2, 3):
            r = dx * dx + dz * dz
            if r <= 5:
                m.set(12 + dx, 1, 12 + dz, MC + ("podzol[snowy=false]" if r > 1 else "coal_block"))
            if r <= 2:
                m.set(12 + dx, 2, 12 + dz, MC + "coarse_dirt")
    m.set(12, 3, 12, campfire()); track(m, 8, 10, 15)
    for z in (13, 14):
        m.set(6, 1, z, log("oak", "x")); m.set(5, 1, z, log("oak", "x"))
    m.set(5, 2, 14, log("oak", "x"))
    return m, (8, 1, 14)


def cooper():
    """The barrel is a Gallic invention: staves, fire and finished casks."""
    m = plot(17, 15)
    ground(m, 2, 2, 14, 12, YARD)
    open_hall(m, 2, 2, 12, 8, back=[OA + "_planks"])
    for x, h in ((3, 3), (4, 2), (5, 3)):
        for y in range(1, h + 1):
            m.set(x, y, 3, barrel("south" if y % 2 else "up"))
    m.set(7, 1, 3, MC + "crafting_table"); m.set(8, 1, 3, MC + "stonecutter[facing=south]"); m.set(9, 1, 3, chest()); m.set(10, 1, 3, OA + "_planks"); m.set(11, 1, 3, OA + "_planks"); m.set(11, 2, 3, sl(OA)); m.set(10, 2, 3, sl(OA))
    shelf(m, 8, 3, 3, "south"); shelf(m, 10, 3, 3, "south")
    m.set(7, 1, 6, campfire()); m.set(7, 0, 6, MC + "cobblestone"); m.set(8, 1, 6, barrel()); m.set(5, 1, 6, SPOST); m.set(5, 2, 6, sl(OA)); m.set(9, 1, 6, MC + "water_cauldron[level=3]")
    for x in range(3, 12):
        put(m, x, 5, 5, BEAM + "[axis=x]")
    m.set(5, 4, 5, d.lantern()); m.set(9, 4, 5, d.lantern())
    for i in range(4):                                                 # pyramid of casks lying on their sides
        for y in range(4 - i):
            pass
    for y, xs in ((1, (12, 13, 14, 15)), (2, (12, 13, 14)), (3, (13,))):
        for x in xs:
            m.set(x, y, 11, barrel("south"))
            if y == 1:
                m.set(x, y, 12, barrel("south"))
    for x in (1, 2, 3, 4):                                             # oak logs seasoning
        m.set(x, 1, 11, log("oak", "z")); m.set(x, 1, 12, log("oak", "z")); m.set(x, 2, 11, log("oak", "z", True) if x < 4 else AIR)
    for q, x in enumerate((13, 14)):
        for z in range(3, 8):
            m.set(x, 1, z, OA + "_planks"); m.set(x, 2, z, OA + "_planks" if z % 2 else sl(OA))
    track(m, 8, 9, 14)
    return m, (8, 1, 13)


def dyer():
    """Weavers and dyers of the checked cloaks the Romans wondered at."""
    m = plot(17, 15)
    x0, z0, x1, z1 = 2, 2, 10, 7
    ground(m, 1, 8, 15, 13, YARD); m.fill(x0, 0, z0, x1, 0, z1, OA + "_planks")
    masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE); frame(m, x0, z0, x1, z1, 2, 3, every=4)
    m.set(6, 1, z1, None); doorway(m, 6, 1, z1)
    for x in (4, 8):
        window(m, x, 2, z1, "south", SP); window(m, x, 2, z0, "north", SP)
    reed(m, x0, z0, x1, z1, 4, over=1, hips=2)
    for x, f in ((3, "south"), (5, "south"), (7, "south")):
        m.set(x, 1, 3, MC + f"loom[facing={f}]")
    m.set(9, 1, 3, chest()); m.set(8, 1, 3, MC + "yellow_wool"); m.set(4, 1, 3, MC + "green_wool"); m.set(6, 1, 3, MC + "white_wool"); m.set(6, 2, 3, MC + "red_wool")
    bed(m, 3, 1, 5, "green"); m.set(9, 1, 6, barrel()); m.set(9, 1, 5, SU + "sack[open=false]"); m.set(6, 4, 5, d.lantern()); m.set(6, 5, 5, BEAM + "[axis=x]")
    for x in range(3, 10):
        put(m, x, 5, 5, BEAM + "[axis=x]")
    for i, col in enumerate(("red", "green", "yellow")):               # vats, the dye beside each
        m.set(12, 1, 3 + 2 * i, MC + "water_cauldron[level=3]"); m.set(13, 1, 3 + 2 * i, NS + ("red_kaolin" if col == "red" else "green_kaolin" if col == "green" else "yellow_kaolin")); m.set(12, 0, 3 + 2 * i, MC + "cobblestone")
    rack(m, 2, 11, 4, "x", ("green", "yellow"), 4); rack(m, 11, 11, 4, "x", ("red", "green", "red", "yellow"), 4)
    m.set(14, 1, 7, MC + "smoker[facing=west,lit=true]"); m.set(14, 1, 5, barrel()); track(m, 8, 8, 14)
    return m, (8, 1, 13)


def granary():
    m = plot(13, 13)
    ground(m, 2, 2, 10, 11, YARD)
    granary_box(m, 3, 3, 9, 8, deck=3, h=3)
    door(m, 6, 4, 8); m.set(6, 6, 8, BEAM + "[axis=x]")
    for i in range(3):
        m.set(6, 3 - i, 9 + i, st(OA, "north"))
        for q in range(1, 3 - i):
            m.set(6, q, 9 + i, POST)
    m.set(6, 3, 9, sl(OA, "top")); m.set(5, 3, 9, sl(OA, "top")); m.set(7, 3, 9, sl(OA, "top")); m.set(6, 2, 10, st(OA, "north")); m.set(6, 1, 10, None); m.set(6, 1, 11, st(OA, "north")); m.set(6, 1, 10, POST); m.set(6, 3, 10, None)
    for x in (4, 5, 7, 8):
        for z in (4, 5, 7):
            m.set(x, 4, z, [SU + "sack[open=false]", MC + "hay_block[axis=y]", barrel()][(x + z) % 3])
    m.set(4, 5, 4, barrel()); m.set(8, 5, 4, MC + "hay_block[axis=x]"); m.set(6, 6, 5, d.lantern()); m.set(6, 7, 5, BEAM + "[axis=x]")
    for x in range(4, 9):
        put(m, x, 7, 5, BEAM + "[axis=x]")
    m.set(4, 1, 5, SU + "fodder[layers=5]"); m.set(7, 1, 5, barrel()); m.set(8, 1, 6, barrel()); m.set(4, 1, 7, MC + "hay_block[axis=x]")
    m.set(2, 1, 9, MC + "hay_block[axis=y]"); m.set(2, 1, 10, MC + "hay_block[axis=z]")
    return m, (6, 1, 12)


def tower():
    m = plot(13, 13, 28)
    tower_body(m, 3, 3, 7, 15)
    ground(m, 5, 9, 7, 12, YARD)
    m.set(3, 1, 10, log("oak", "x")); m.set(4, 1, 10, log("oak", "x")); m.set(3, 2, 10, log("oak", "x"))
    m.set(9, 1, 10, MC + "target"); m.set(10, 1, 4, barrel()); m.set(10, 1, 5, barrel())
    boar(m, 9, 11, 4) if False else None
    return m, (6, 1, 12)


# --------------------------------------------------------------------------------------------------------- sanctuaries

def trophy(m, x, z, y=1):
    """Post with captured arms: skull, shields."""
    for q in range(3):
        m.set(x, y + q, z, POST if q < 2 else fence(OA))
    m.set(x, y + 3, z, MC + "skeleton_skull[powered=false,rotation=8]")


def nemeton():
    """Sacred grove: ring of posts round an old oak, cauldron and offerings."""
    import math
    S, c = 17, 8
    m = plot(S, S, 16)
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r <= 7.4:
                m.set(x, 0, z, mix([MC + "podzol[snowy=false]", MC + "moss_block", MC + "podzol[snowy=false]", GRASS, MC + "rooted_dirt"], x, 0, z))
            if 6.6 < r <= 7.5 and not (z > c and abs(x - c) < 2):
                m.set(x, 0, z, MC + "coarse_dirt")
                k = (x * 3 + z * 5) % 4
                for y in range(1, 3 + (k == 0)):
                    m.set(x, y, z, POST if k else SPOST)
                if k == 0:
                    m.set(x, 4, z, MC + "skeleton_skull[powered=false,rotation=8]" if (x + z) % 3 == 0 else MC + "torch")
    oak(m, c, c - 2, 6, 5)
    for dx, dz in ((-1, -2), (1, -2), (0, -3), (0, -1)):
        put(m, c + dx, 1, c + dz, MC + "oak_wood[axis=y]") if (dx + dz) % 2 else put(m, c + dx, 1, c + dz, MC + "moss_carpet")
    m.set(c, 1, c + 2, MC + "water_cauldron[level=3]"); m.set(c, 0, c + 2, MC + "mossy_cobblestone")
    for s in (-2, 2):
        m.set(c + s, 1, c + 2, MC + "mossy_cobblestone"); m.set(c + s, 2, c + 2, MC + "candle[candles=3,lit=true,waterlogged=false]")
        m.set(c + 2 * s, 1, c, MC + "mossy_stone_bricks"); m.set(c + 2 * s, 2, c, MC + "stone"); m.set(c + 2 * s, 3, c, sl(MC + "stone"))
    for x, z in ((4, 11), (12, 11), (11, 4), (5, 4), (13, 7)):
        put(m, x, 1, z, MC + ("fern" if x % 2 else "large_fern[half=lower]")); (put(m, x, 2, z, MC + "large_fern[half=upper]") if x % 2 == 0 else None)
    for z in range(c + 3, S):
        for x in (c - 1, c, c + 1):
            m.set(x, 0, z, mix([MC + "mossy_cobblestone", MC + "dirt_path", MC + "gravel"], x, 0, z))
    for x in (c - 2, c + 2):                                           # gate of two posts and a lintel with skulls
        for y in range(1, 5):
            m.set(x, y, c + 7, SPOST)
    for x in range(c - 3, c + 4):
        m.set(x, 5, c + 7, BEAM + "[axis=x]")
    for x in (c - 2, c, c + 2):
        m.set(x, 6, c + 7, MC + "skeleton_skull[powered=false,rotation=8]")
    m.set(c - 1, 4, c + 7, d.lantern()); m.set(c + 1, 4, c + 7, d.lantern())
    return m, (c, 1, S - 1)


def great_sanctuary():
    """Prachtbau: walled precinct after Gournay – trophy gate, avenue of posts, square temple with a gallery (fanum),
    hollow altar and the sacred oak."""
    S, c = 33, 16
    m = plot(S, S, 24)
    for x in range(S):
        for z in range(S):
            e = min(x, z, S - 1 - x, S - 1 - z)
            if e == 1:
                m.set(x, 0, z, MC + "coarse_dirt")
            elif 3 <= e:
                m.set(x, 0, z, mix([GRASS, GRASS, MC + "podzol[snowy=false]", GRASS, MC + "moss_block"], x, 0, z))
    murus(m, 2, 2, S - 3, S - 3, 1, 3, gap={(x, S - 3) for x in range(c - 3, c + 4)})
    for x in range(2, S - 2):
        for z in range(2, S - 2):
            if (x in (2, S - 3) or z in (2, S - 3)) and not (z == S - 3 and abs(x - c) < 4):
                along = x + z
                m.set(x, 4, z, POST if along % 2 else fence(OA))
                if along % 6 == 1:
                    m.set(x, 5, z, MC + "skeleton_skull[powered=false,rotation=8]")
    for z in range(9, S):
        for x in range(c - 1, c + 2):
            m.set(x, 0, z, mix(PAVED, x, 0, z))
    # trophy gate
    gz0, gz1 = S - 6, S - 2
    for x in (c - 3, c + 3):
        for z in (gz0, gz1):
            for y in range(1, 7):
                m.set(x, y, z, POST)
        for z in range(gz0 + 1, gz1):
            for y in (1, 2, 3):
                m.set(x, y, z, mix(RUBBLE, x, y, z))
            m.set(x, 4, z, RED); m.set(x, 5, z, WHITE); m.set(x, 6, z, WHITE if z % 2 else OCHRE)
    m.fill(c - 3, 7, gz0, c + 3, 7, gz1, OA + "_planks"); ring_beam(m, c - 3, gz0, c + 3, gz1, 7, BEAM)
    for x in range(c - 2, c + 3):
        for z in (gz0, gz1):
            m.set(x, 6, z, st(OA, "west" if x < c else "east", "top") if abs(x - c) == 2 else None)
    reed(m, c - 3, gz0, c + 3, gz1, 8, over=1, hips=1, axis="z", gable=FRAME)
    for x in (c - 2, c, c + 2):
        m.set(x, 6, gz1 + 1, MC + "skeleton_wall_skull[facing=south,powered=false]")
    for x, col in ((c - 3, "red"), (c + 3, "red")):
        banner(m, x, 5, gz1 + 1, col, "south")
    for x in (c - 1, c + 1):
        m.set(x, 6, gz0 + 2, d.lantern())
    # temple: cella in a ring of columns
    x0, z0, x1, z1 = c - 6, 4, c + 6, 14
    m.fill(x0 - 1, 1, z0 - 1, x1 + 1, 1, z1 + 1, MC + "stone_bricks")
    for x in range(x0 - 1, x1 + 2):
        m.set(x, 1, z1 + 2, st(MC + "stone_brick", "north") if abs(x - c) < 3 else None)
    m.fill(x0, 1, z0, x1, 1, z1, MC + "polished_andesite")
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                along = x - x0 if z in (z0, z1) else z - z0
                if along % 3 == 0 or (x in (x0, x1) and z in (z0, z1)):
                    if z == z1 and abs(x - c) < 1:
                        continue
                    m.set(x, 2, z, RED); m.set(x, 3, z, WHITE); m.set(x, 4, z, WHITE); m.set(x, 5, z, OCHRE)
                m.set(x, 6, z, BEAM + ("[axis=x]" if z in (z0, z1) else "[axis=z]"))
    a0, b0, a1, b1 = c - 3, 6, c + 3, 11
    for y in range(2, 12):
        for x in range(a0, a1 + 1):
            for z in range(b0, b1 + 1):
                if x in (a0, a1) or z in (b0, b1):
                    corner = x in (a0, a1) and z in (b0, b1)
                    m.set(x, y, z, SPOST if corner else RED if y in (2, 3) else (YELLOW if (x + z) % 2 else OCHRE) if y == 11 else WHITE)
    door(m, c, 2, b1, "dark_oak"); m.set(c - 1, 2, b1, SPOST); m.set(c + 1, 2, b1, SPOST); m.set(c - 1, 3, b1, SPOST); m.set(c + 1, 3, b1, SPOST)
    for x in range(c - 1, c + 2):
        m.set(x, 4, b1, BEAM + "[axis=x]")
    for x in (c - 1, c + 1):
        m.set(x, 10, b1, PANE); m.set(x, 10, b0, PANE)
    for z in (8, 9):
        m.set(a0, 10, z, PANE); m.set(a1, 10, z, PANE)
    # lean-to roof of the gallery
    for i in range(4):
        X0, Z0, X1, Z1 = x0 - 1 + i, z0 - 1 + i, x1 + 1 - i, z1 + 1 - i
        blk = REED2 if i == 0 else REED
        for x in range(X0, X1 + 1):
            for z in (Z0, Z1):
                if m.get(x, 6 + i, z) == AIR or i == 0 or m.get(x, 6 + i, z).startswith(BEAM):
                    if not (a0 <= x <= a1 and b0 <= z <= b1):
                        m.set(x, 6 + i, z, st(blk, "south" if z == Z0 else "north", shape="straight" if x not in (X0, X1) else
                              ("outer_left" if (x == X0) == (z == Z0) else "outer_right")))
        for z in range(Z0 + 1, Z1):
            for x in (X0, X1):
                if not (a0 <= x <= a1 and b0 <= z <= b1):
                    m.set(x, 6 + i, z, st(blk, "east" if x == X0 else "west"))
    ring_beam(m, a0, b0, a1, b1, 12, BEAM)
    top = hip(m, a0, b0, a1, b1, 13, REED, REED2, over=1)
    for x in (c - 1, c + 1):
        pass
    finial(m, c, 8, SP) if any(b[0] == c and b[2] == 8 for b in m.blocks) else None
    # inside: image of the god, offerings
    m.set(c, 2, 7, MC + "chiseled_stone_bricks"); m.set(c, 3, 7, MC + "piglin_head[powered=false,rotation=8]")
    for s in (-1, 1):
        m.set(c + s, 2, 7, MC + "candle[candles=4,lit=true,waterlogged=false]"); m.set(c + 2 * s, 2, 7, pot()); m.set(c + 2 * s, 2, 8, SU + "urn"); m.set(c + 2 * s, 2, 10, MC + "gold_block" if s > 0 else chest("east"))
    m.set(c, 11, 8, BEAM + "[axis=x]"); m.set(c - 1, 11, 8, BEAM + "[axis=x]"); m.set(c + 1, 11, 8, BEAM + "[axis=x]"); m.set(c - 2, 11, 8, BEAM + "[axis=x]"); m.set(c + 2, 11, 8, BEAM + "[axis=x]"); m.set(c, 10, 8, CHANDELIER)
    for x in (x0 + 2, x1 - 2):
        for z in (6, 11):
            m.set(x, 5, z, d.lantern()) if m.get(x, 6, z) != AIR else None
    # hollow altar with the fire, posts with trophies along the avenue
    for x in range(c - 2, c + 3):
        for z in range(18, 23):
            r = max(abs(x - c), abs(z - 20))
            if r == 2:
                m.set(x, 0, z, MC + "stone_bricks"); m.set(x, 1, z, sl(MC + "stone_brick")) if (x, z) not in () else None
            elif r == 1:
                m.set(x, 0, z, MC + "gravel")
    m.set(c, 0, 20, MC + "magma_block"); m.set(c, 1, 20, campfire())
    for s in (-1, 1):
        for z in (17, 23):
            trophy(m, c + 5 * s, z)
        for z in range(18, 23):
            m.set(c + 3 * s, 0, z, mix(PAVED, c, 0, z))
        boar(m, c + 5 * s, 20, 6, "green" if s < 0 else "yellow")
    oak(m, 7, 22, 6, 4); oak(m, S - 8, 22, 5, 4)
    for x, z in ((5, 17), (27, 17), (5, 27), (27, 27), (10, 27), (22, 27), (5, 8), (27, 8), (27, 13), (5, 13)):
        put(m, x, 1, z, MC + "fern")
    for z in (6, 10, 14):                                              # heaps of arms in the ditch side
        m.set(4, 1, z, MC + "cobblestone"); m.set(4, 2, z, sl(MC + "cobblestone")); m.set(S - 5, 1, z, MC + "cobblestone"); m.set(S - 5, 2, z, MC + "candle[candles=2,lit=true,waterlogged=false]")
    m.set(c, 0, S - 1, MC + "cobblestone")
    return m, (c, 1, S - 1)


def assembly_oak():
    """Plaza centre: the oak under which the free men meet, ringed by a stone bench."""
    import math
    S, c = 11, 5
    m = plot(S, S, 14)
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r > 5.3:
                m.set(x, 0, z, None); m.blocks.pop((x, 0, z), None); m.carved.discard((x, 0, z))
                continue
            m.set(x, 0, z, mix(PAVED, x, 0, z) if r > 3.2 else MC + "podzol[snowy=false]")
            if 2.4 < r <= 3.3:
                ang = (dx := x - c, dz := z - c)
                if abs(dx) >= abs(dz):
                    s = st(MC + "cobblestone", "west" if dx > 0 else "east")
                else:
                    s = st(MC + "cobblestone", "north" if dz > 0 else "south")
                m.set(x, 1, z, s)
    oak(m, c, c, 5, 4)
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        put(m, c + dx, 1, c + dz, MC + "oak_wood[axis=y]")
    m.set(c, 1, c + 3, MC + "cobblestone"); m.set(c, 2, c + 3, MC + "piglin_head[powered=false,rotation=0]")
    for x, z in ((c - 4, c), (c + 4, c)):
        m.set(x, 1, z, fence(OA)); m.set(x, 2, z, d.lantern(False))
    return m, (c, 1, S - 1)


def pig_yard():
    m = plot(11, 11, 9)
    pigs(m, 0, 0, 10, 9, gate=(5, 9))
    for z in (1, 3):
        for x in (6, 9):
            m.set(x, 1, z, POST); m.set(x, 2, z, POST) if z == 1 else None
    for x in range(5, 11):
        m.set(x, 3, 0, sl(REED2)); m.set(x, 3, 1, st(REED, "north")); m.set(x, 2, 2, sl(REED, "top")); m.set(x, 2, 3, st(REED, "north")); m.set(x, 2, 4, sl(REED2)) if False else None
    for x in (7, 8):
        m.set(x, 1, 1, MC + "hay_block[axis=x]")
    oak(m, 3, 4, 4, 2)
    track(m, 5, 10, 10)
    return m, (5, 1, 10)


def apple_orchard():
    m = plot(11, 11, 9)
    wicker(m, [(x, z) for x in range(11) for z in range(11) if (x in (0, 10) or z in (0, 10)) and (x, z) != (5, 10)])
    m.set(5, 1, 10, f"{SP}_fence_gate[facing=south,in_wall=false,open=true,powered=false]")
    for x, z in ((2, 2), (8, 2), (2, 7), (8, 7), (5, 4)):
        for y in (1, 2, 3):
            m.set(x, y, z, log("oak"))
        for dx in range(-1, 2):
            for dz in range(-1, 2):
                for y in (3, 4):
                    put(m, x + dx, y, z + dz, MC + (LEAVES if (x + dx + z + dz + y) % 4 else "flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]"))
        m.set(x, 5, z, MC + LEAVES)
    m.set(5, 1, 7, barrel()); m.set(6, 1, 7, SU + "sack[open=false]"); m.set(4, 1, 8, MC + "beehive[facing=south,honey_level=4]"); m.set(1, 1, 5, MC + "composter[level=3]")
    for x, z in ((3, 5), (7, 5), (4, 2), (6, 8)):
        put(m, x, 1, z, MC + ("dandelion" if x % 2 else "poppy"))
    return m, (5, 1, 10)


PIECES = {f"house{i}": (lambda i=i: house(i)) for i in range(1, 6)}
PIECES.update({f"hut{i}": (lambda i=i: hut(i)) for i in range(1, 4)})
PIECES.update({f"chief_hall{i}": (lambda i=i: hall(i)) for i in range(1, 6)})
PIECES.update({"smithy": smithy, "cooper": cooper, "dyer": dyer, "granary": granary, "tower": tower, "nemeton": nemeton,
               "great_sanctuary": great_sanctuary, "assembly_oak": assembly_oak, "pig_yard": pig_yard, "apple_orchard": apple_orchard})

if __name__ == "__main__":
    write(PIECES, "gallia")
