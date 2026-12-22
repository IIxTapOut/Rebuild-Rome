"""Germanic buildings after the excavated villages of the North Sea coast and Jutland (Feddersen Wierde, Hodde, Vorbasse):
long hall houses with low walls under a deep dark reed roof, people at the hearth in the west, cattle in the stalls in the
east; pit houses as workshops; granaries on posts and hay barracks; the mead hall of the chief; an offering bog with
wooden idols and the sacred grove Tacitus tells of, with the covered wagon of Nerthus.

    python3 tools/roma/peoples_germania.py
"""
import math
from peoples_parts import *
from peoples_gallia import reed, dormer, oak, plot, track, ground, close_up, LEAVES, REED, REED2

SP, DO = MC + "spruce", MC + "dark_oak"
LOG, BARE, DARK = log("spruce"), log("spruce", stripped=True), log("dark_oak")
BEAM = MC + "stripped_spruce_log"
STAVES = SP + "_planks"
CLAY = [MC + "packed_mud", NS + "brown_kaolin", MC + "packed_mud", MC + "packed_mud"]
LIME, OCHRE, RED = NS + "white_kaolin", NS + "orange_kaolin", NS + "red_kaolin"
BOULDER = [MC + "mossy_cobblestone", MC + "cobblestone", MC + "andesite", MC + "cobblestone"]
YARD = [MC + "coarse_dirt", MC + "dirt_path", MC + "packed_mud", MC + "dirt_path", MC + "coarse_dirt"]
MUCK = [MC + "podzol[snowy=false]", MC + "rooted_dirt", MC + "coarse_dirt", MC + "podzol[snowy=false]"]
MOOR = [MC + "podzol[snowy=false]", MC + "moss_block", MC + "podzol[snowy=false]", GRASS, MC + "moss_block"]
WICKER = SU + "wicker_fence[east=none,north=none,south=none,waterlogged=false,west=none]"
HAY = MC + "hay_block[axis=%s]"
WX, WZ = 25, 21


# ------------------------------------------------------------------------------------------------------------- parts

def hull(m, x0, z0, x1, z1, y0, y1, kind, every=4, post=LOG):
    """Post walls: clay on wattle, limed clay with an ochre band, or upright staves."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x not in (x0, x1) and z not in (z0, z1):
                continue
            k, last = (x - x0, x1 - x) if z in (z0, z1) else (z - z0, z1 - z)
            stands = k == 0 or last == 0 or (k % every == 0 and last > 1)
            for y in range(y0, y1 + 1):
                if stands:
                    s = post
                elif kind == "clay" or (kind in ("lime", "painted") and y == y0):
                    s = mix(CLAY, x, y, z) if kind != "painted" else RED
                elif kind == "staves":
                    s = BARE if k % 2 else LOG
                else:
                    s = OCHRE if kind == "painted" and y == y1 else LIME
                m.set(x, y, z, s)


def thatch(m, x0, z0, x1, z1, y, over=2, hips=2, axis="x", gable=None, fill=STAVES, horses=False, moss=True, main=REED2, edge=None):
    """Dark reed roof with a sod ridge; `horses` = crossed horse heads on the gable tips. Returns the ridge y."""
    edge = edge or (REED if horses else REED2)                         # those who can afford it bind verge and eaves with fresh reed
    top = reed(m, x0, z0, x1, z1, y, over=over, hips=hips, main=main, edge=edge, axis=axis, gable=gable or STAVES, fill=fill)
    X0, Z0, X1, Z1 = x0 - over, z0 - over, x1 + over, z1 + over
    n = min(((Z1 - Z0 if axis == "x" else X1 - X0) + 1) // 2, hips)
    mid = (Z0 + Z1) // 2 if axis == "x" else (X0 + X1) // 2
    lo, hi = (X0 + n, X1 - n) if axis == "x" else (Z0 + n, Z1 - n)
    for q in range(lo, hi + 1):
        x, z = (q, mid) if axis == "x" else (mid, q)
        end = q in (lo, hi)
        if end and horses:
            f = ("east" if q == lo else "west") if axis == "x" else ("south" if q == lo else "north")
            m.set(x, top, z, sl(edge, "double")); m.set(x, top + 1, z, st(DO, f, "top"))
        elif end:
            m.set(x, top, z, sl(edge, "double")); m.set(x, top + 1, z, fence(SP))
        elif moss and mix([1, 1, 0, 1], x, top, z):
            m.set(x, top, z, sl(edge, "double")); m.set(x, top + 1, z, MC + "moss_carpet")
    return top


def eaves_cut(m, cells):
    """The reed is trimmed back over a door."""
    for c in cells:
        m.set(*c, None)


def way_in(m, x, y, z, facing="south", wood="spruce", post=BARE, h=2):
    door(m, x, y, z, wood, facing)
    dx, dz = (1, 0) if facing in ("north", "south") else (0, 1)
    for s in (-1, 1):
        for q in range(h):
            m.set(x + s * dx, y + q, z + s * dz, post)
    for s in (-1, 0, 1):
        m.set(x + s * dx, y + 2, z + s * dz, BEAM + ("[axis=x]" if dx else "[axis=z]"))


def wattle(m, cells, y=1):
    for x, z in cells:
        put(m, x, y, z, WICKER)


def pen(m, x0, z0, x1, z1, gate=None, floor=MUCK):
    ground(m, x0, z0, x1, z1, floor)
    wattle(m, [(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1) if (x in (x0, x1) or z in (z0, z1)) and (x, z) != gate])
    if gate:
        f = "south" if gate[1] in (z0, z1) else "east"
        m.set(gate[0], 1, gate[1], f"{SP}_fence_gate[facing={f},in_wall=false,open=false,powered=false]")


def palisade(m, x, z):
    """Split logs, every other one ending in a point."""
    m.set(x, 1, z, LOG); m.set(x, 2, z, LOG); m.set(x, 3, z, fence(SP) if (x + z) % 2 else None)


def woodpile(m, x0, x1, z, h=2):
    for x in range(x0, x1 + 1):
        for y in range(1, h + 1):
            put(m, x, y, z, log("spruce" if (x + y) % 3 else "birch", "z"))


def hay_barrack(m, x, z, h=4):
    """Hay under a small roof that slides on four poles."""
    for dx in (-1, 1):
        for dz in (-1, 1):
            for y in range(1, h + 1):
                m.set(x + dx, y, z + dz, BARE)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            for y in range(1, h - 1 + (dx == dz == 0)):
                put(m, x + dx, y, z + dz, HAY % "xyz"[(dx + dz + y) % 3])
    return hip(m, x - 1, z - 1, x + 1, z + 1, h + 1, REED2, REED2, over=1)


def stilts(m, x0, z0, x1, z1, deck=3, h=2, horses=False):
    """Granary on posts with stone rat guards."""
    for x in (x0, x1):
        for z in (z0, z1):
            m.set(x, 0, z, MC + "cobblestone")
            for y in range(1, deck):
                m.set(x, y, z, LOG)
            put(m, x, deck - 1, z, sl(MC + "stone", "top"))
    m.fill(x0, deck, z0, x1, deck, z1, STAVES)
    ring_beam(m, x0, z0, x1, z1, deck, BEAM)
    hull(m, x0, z0, x1, z1, deck + 1, deck + h, "staves", every=99)
    return thatch(m, x0, z0, x1, z1, deck + h + 1, over=1, hips=1, moss=False, horses=horses)


def tie_beams(m, x0, x1, zs, y, step=4, lamps=()):
    """Inner posts of the three aisles with their tie beams."""
    a, b = zs
    for x in range(x0, x1 + 1, step):
        for z in zs:
            for q in range(1, y):
                m.set(x, q, z, BARE)
        for z in range(a, b + 1):
            m.set(x, y, z, BEAM + "[axis=z]")
        if x in lamps:
            m.set(x, y - 1, (a + b) // 2, d.lantern())


def living(m, x0, z0, x1, z1, level):
    """West end: hearth with kettle, sleeping benches along the walls, loom, stores."""
    zm, c = (z0 + z1) // 2, (x0 + x1) // 2
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(c + dx, 0, zm + dz, mix(BOULDER, c + dx, 0, zm + dz))
    m.set(c, 1, zm, campfire()); m.set(c + 1, 1, zm, MC + "cauldron")
    for x, col in ((x0, "brown"), (x0 + 2, "white")) if level < 4 else ((x0, "green"), (x0 + 2, "yellow")):
        bed(m, x, 1, z0, col)
    if level > 1:
        bed(m, x0, 1, z1, "brown", "south"); m.set(x0 + 1, 1, z1, chest("north"))
    m.set(x0 + 1, 1, z0, chest()); m.set(x0 + 4, 1, z0, MC + "loom[facing=south]"); m.set(x0 + 5, 1, z0, MC + "white_wool")
    for x, s in ((x1, barrel()), (x1 - 1, SU + "sack[open=false]"), (x1 - 2, pot())):
        put(m, x, 1, z1, s)
    put(m, x1, 2, z1, barrel("south"))
    for x in (c - 1, c):                                               # bench beside the fire
        put(m, x, 1, zm + 2, st(SP, "south"))
    put(m, x0, 1, zm, MC + "crafting_table")
    for x, z in ((c - 2, zm - 1), (c - 2, zm), (c - 1, zm - 1), (c, zm - 1)):
        put(m, x, 1, z, MC + ("brown_carpet" if (x + z) % 2 or level < 3 else "white_carpet"))
    shelf(m, x0 + 5, 2, z0, "south"); sconce(m, x0, 2, zm + 1, "east")


def byre(m, x0, z0, x1, z1, level):
    """East end: stalls on both sides of a drained lane."""
    zm = (z0 + z1) // 2
    ground(m, x0, z0, x1, z1, MUCK); ground(m, x0, zm - 1, x1, zm + 1, [MC + "dirt_path", MC + "gravel", MC + "dirt_path"])
    for i, x in enumerate(range(x0, x1 + 1)):
        for z, wall in ((z0, z0), (z1, z1)):
            if i % 3 == 2:
                m.set(x, 1, z, WICKER); put(m, x, 1, z + (1 if z == z0 else -1), WICKER)
            elif i % 3 == 0:
                m.set(x, 1, z, SU + "fodder[layers=%d]" % (3 + (x + z) % 4))
    m.set(x1, 1, z0, MC + "water_cauldron[level=3]"); m.set(x1, 1, z1, HAY % "y"); m.set(x1, 2, z1, HAY % "x")
    sconce(m, x1, 2, zm + 2 if level < 2 else zm - 2, "west")


# --------------------------------------------------------------------------------------------------------- hall house

def house(level):
    """Hall house of a free farmer; people and cattle under one roof. Grows from a croft to a lord's farm behind a palisade."""
    m = plot(WX, WZ, 24)
    c = WX // 2
    x0, z0, x1, z1 = [(5, 3, 19, 9), (4, 2, 20, 10), (2, 2, 22, 10), (2, 2, 22, 10), (2, 2, 22, 10)][level - 1]
    zm, eave = (z0 + z1) // 2, 2 if level < 5 else 3
    track(m, c, z1 + 1, WZ - 1, YARD)
    ground(m, x0 - 1, z0 - 1, x1 + 1, z1 + 1, YARD) if level > 1 else None
    track(m, c, z1 + 1, WZ - 1, YARD)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "packed_mud" if level < 4 else STAVES)
    m.fill(x0, 0, z0, x1, 0, z0, MC + "cobblestone"); m.fill(x0, 0, z1, x1, 0, z1, MC + "cobblestone")
    hull(m, x0, z0, x1, z1, 1, eave + 1, ["clay", "clay", "lime", "painted", "staves"][level - 1], post=LOG if level < 5 else DARK)
    thatch(m, x0, z0, x1, z1, eave, over=2, hips=3 if level < 3 else 2, horses=level > 3, fill=STAVES if level > 2 else MC + "packed_mud")
    # doors: people in the middle of the long side, cattle in the east gable
    way_in(m, c, 1, z1); way_in(m, x1, 1, zm, "east")
    if level < 3:
        eaves_cut(m, [(x, eave, z1 + 2) for x in (c - 1, c, c + 1)])
    else:
        dormer(m, c, z1, eave + 2, half=2, depth=3, eaves=eave, over=2, face=LIME if level < 5 else STAVES, main=REED2, edge=REED if level > 3 else REED2, post=BARE, beam=BEAM)
    eaves_cut(m, [(x1 + 2, eave, z) for z in (zm - 1, zm, zm + 1)])
    for x in (x0 + 3, x0 + 5, x1 - 3) if level < 4 else (x0 + 3, x0 + 5, x1 - 5, x1 - 3):
        if m.get(x, 2, z1) not in (LOG, DARK):
            m.set(x, 2, z1, PANE); m.set(x, 2, z0, PANE)
    # inside
    tie_beams(m, x0 + 4 if level > 2 else x0 + 3, x1 - 2, (zm - 2, zm + 2), 4 if level == 1 else eave + 3, 4, lamps=range(x0, x1 + 1))
    byre(m, c + 2, z0 + 1, x1 - 1, z1 - 1, level)
    for z in range(z0 + 1, z1):                                        # wattle screen between people and beasts
        if abs(z - zm) > 0:
            m.set(c + 2, 1, z, WICKER); put(m, c + 2, 2, z, WICKER) if abs(z - zm) > 1 else None
    living(m, x0 + 1, z0 + 1, c - 2, z1 - 1, level)
    for x in (c, c + 1):
        m.set(x, 1, z0 + 1, barrel()); m.set(x, 2, z0 + 1, barrel("south"))
    # yard
    fz = WZ - 1
    garden(m, 1, 14, 7, fz - 2) if level < 5 else None
    dung = (20, 13)
    for dx in range(3):
        for dz in range(2):
            m.set(dung[0] + dx, 0, dung[1] + dz, MC + "podzol[snowy=false]")
            m.set(dung[0] + dx, 1, dung[1] + dz, MC + ("rooted_dirt" if (dx + dz) % 2 else "podzol[snowy=false]"))
    m.set(dung[0] + 1, 2, dung[1], SU + "fodder[layers=3]")
    woodpile(m, 6, 9, 1 if level == 1 else 12, 2) if level < 5 else None
    if level == 1:
        m.set(21, 1, 6, HAY % "y"); m.set(22, 1, 6, HAY % "x"); m.set(22, 1, 7, HAY % "z"); m.set(22, 2, 6, HAY % "y")
        wattle(m, [(x, fz) for x in range(0, c - 1)] + [(0, z) for z in range(12, fz)] + [(8, z) for z in range(13, fz)])
        m.set(15, 1, 14, MC + "beehive[facing=south,honey_level=3]"); m.set(16, 1, 16, SU + "wild_flax"); m.set(17, 1, 15, MC + "composter[level=4]")
    if level in (2, 3, 4):
        wattle(m, [(x, fz) for x in range(WX) if abs(x - c) > 1] + [(0, z) for z in range(10, fz)] + [(WX - 1, z) for z in range(10, fz)] + [(8, z) for z in range(13, fz)])
        for x in (c - 2, c + 2):
            m.set(x, 1, fz, LOG); m.set(x, 2, fz, d.lantern(False))
    if level == 2:
        hay_barrack(m, 18, 17)
        m.set(15, 1, 14, MC + "beehive[facing=south,honey_level=3]"); m.set(15, 1, 18, MC + "beehive[facing=south,honey_level=1]")
    if level in (3, 4):
        stilts(m, 16, 15, 20, 18, deck=3, h=2)
        m.set(17, 1, 16, barrel()); m.set(18, 1, 16, HAY % "x"); m.set(19, 1, 16, SU + "sack[open=false]"); m.set(18, 1, 17, SU + "fodder[layers=5]")
    if level == 4:
        for x, col in ((c - 2, "green"), (c + 2, "yellow")):
            banner(m, x, 3, z1 + 3, col, "south")
        m.set(9, 1, 18, MC + "beehive[facing=south,honey_level=3]"); m.set(9, 1, 16, MC + "beehive[facing=south,honey_level=2]")
    if level == 5:
        lords_yard(m, c, fz, z1)
    return m, (c, 1, WZ - 2)


def lords_yard(m, c, fz, z1):
    """Palisade with a gate lintel, granary, stack of hay, pit-roofed weaving shed."""
    ground(m, 1, z1 + 2, WX - 2, fz - 1, YARD); track(m, c, z1 + 1, fz, [MC + "gravel", MC + "dirt_path", MC + "cobblestone"])
    for x in range(WX):
        for z in range(z1 + 1, fz + 1):
            if (x in (0, WX - 1) or z == fz) and not (z == fz and abs(x - c) < 2):
                palisade(m, x, z)
    for x in (c - 2, c + 2):
        for y in range(1, 5):
            m.set(x, y, fz, DARK)
        m.set(x, 6, fz, st(DO, "east" if x < c else "west", "top"))
    for x in range(c - 3, c + 4):
        m.set(x, 5, fz, MC + "stripped_dark_oak_log[axis=x]")
    m.set(c, 6, fz, MC + "skeleton_skull[powered=false,rotation=0]")
    for x in (c - 1, c + 1):
        m.set(x, 4, fz, d.lantern())
    stilts(m, 16, 14, 21, 18, deck=3, h=2)
    for x, s in ((17, barrel()), (18, barrel()), (19, SU + "sack[open=false]"), (20, HAY % "x")):
        m.set(x, 1, 15, s)
    hay_barrack(m, 4, 16)
    m.set(8, 1, 14, MC + "grindstone[face=floor,facing=south]"); woodpile(m, 7, 9, 18, 2)
    m.set(8, 1, 16, MC + "target"); m.set(14, 1, 18, campfire())
    for x, col in ((c - 2, "green"), (c + 2, "yellow")):
        banner(m, x, 4, z1 + 3, col, "south")


# ----------------------------------------------------------------------------------------------------- small dwellings

def lowered(m, off, deep):
    """Moves the model up one layer so that `deep` {(x, z): block} can lie below the ground layer (pit floors, ponds)."""
    n = Model(m.sx, m.sy + 1, m.sz)
    for (x, y, z), s in m.blocks.items():
        n.set(x, y + 1, z, s)
    for x, y, z in m.carved:
        n.set(x, y + 1, z, None)
    for (x, z), s in deep.items():
        n.set(x, 0, z, s)
    return n, (off[0], off[1] + 1, off[2])


def pit(m, deep, x0, z0, x1, z1, gable=None, horses=False, wood="spruce", floor=None):
    """Pit house: floor one step below the yard, roof down to the ground, door in the south gable. Returns the ridge y."""
    c = (x0 + x1) // 2
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            deep[x, z] = mix(floor or [MC + "packed_mud", MC + "coarse_dirt", MC + "packed_mud"], x, 0, z)
            if x in (x0, x1) or z in (z0, z1):
                m.set(x, 0, z, LOG if (x + z) % 2 else mix(CLAY, x, 0, z))
            else:
                m.set(x, 0, z, None)
    top = thatch(m, x0, z0, x1, z1, 1, over=1, hips=0, axis="z", gable=gable or STAVES, horses=horses, fill=mix(CLAY, x0, 1, z0))
    door(m, c, 0, z1, wood)
    for s in (-1, 1):
        m.set(c + s, 0, z1, BARE); m.set(c + s, 1, z1, BARE)
    m.set(c, 2, z1, BEAM + "[axis=x]"); m.set(c, top - 1, z1, PANE) if top > 4 else None
    m.set(c, 0, z1 + 1, st(MC + "cobblestone", "south")); deep[c, z1 + 1] = MC + "cobblestone"
    for y in (1, 2):                                                   # nothing of the verge hangs over the step
        m.set(c, y, z1 + 1, None)
    for x in (c - 1, c + 1):
        m.set(x, 0, z1 + 1, MC + "cobblestone")
    return top


def hut(level):
    """Home of the poor: pit dwelling, small post house, post house with a stall."""
    m, deep = plot(13, 13, 16), {}
    c = 6
    if level == 1:
        track(m, c, 9, 12, YARD, half=1)
        pit(m, deep, 3, 2, 9, 8)
        m.set(c, 0, 5, campfire()); m.set(c + 1, 0, 5, MC + "cauldron")
        bed(m, 4, 0, 3, "brown"); m.set(5, 0, 3, chest()); m.set(8, 0, 3, barrel()); m.set(8, 1, 3, SU + "sack[open=false]"); m.set(8, 0, 4, pot()); m.set(4, 0, 6, MC + "crafting_table"); m.set(8, 0, 6, SU + "sack[open=false]")
        sconce(m, 4, 1, 7, "east")
        garden(m, 0, 10, 3, 12); woodpile(m, 9, 11, 11, 2); m.set(12, 1, 9, HAY % "y"); m.set(1, 1, 8, MC + "composter[level=3]")
        return lowered(m, (c, 1, 11), deep)
    x0, z0, x1, z1 = (2, 2, 10, 8)
    track(m, c, z1 + 1, 12, YARD)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "packed_mud")
    hull(m, x0, z0, x1, z1, 1, 3, "clay" if level == 2 else "lime")
    thatch(m, x0, z0, x1, z1, 2, over=2, hips=2 if level == 2 else 1, fill=MC + "packed_mud" if level == 2 else STAVES, horses=level == 3)
    way_in(m, c, 1, z1)
    eaves_cut(m, [(x, 2, z1 + 2) for x in (c - 1, c, c + 1)])
    for x in (x0 + 2, x1 - 2):
        m.set(x, 2, z1, PANE)
    m.set(x0, 2, 5, PANE); m.set(x1, 2, 5, PANE)
    for x in range(x0 + 1, x1):
        m.set(x, 5, 5, BEAM + "[axis=x]")
    m.set(c, 4, 5, CHANDELIER)
    m.set(c, 0, 5, MC + "cobblestone"); m.set(c, 1, 5, campfire()); m.set(c + 1, 1, 5, MC + "cauldron")
    bed(m, 3, 1, 3, "brown"); m.set(4, 1, 3, chest()); m.set(5, 1, 3, MC + "loom[facing=south]"); m.set(3, 1, 7, barrel()); m.set(3, 2, 7, barrel("south"))
    m.set(4, 1, 5, MC + "crafting_table"); shelf(m, 5, 2, 3, "south"); sconce(m, 3, 2, 6, "east")
    if level == 2:
        m.set(9, 1, 3, SU + "sack[open=false]"); m.set(8, 1, 3, pot()); m.set(9, 1, 7, barrel()); bed(m, 9, 1, 4, "white")
        garden(m, 0, 11, 4, 12); woodpile(m, 9, 11, 12, 2)
    else:
        for z in (3, 4, 6, 7):
            m.set(8, 1, z, WICKER)
        ground(m, 9, 3, 9, 7, MUCK); m.set(9, 1, 3, SU + "fodder[layers=5]"); m.set(9, 1, 7, MC + "water_cauldron[level=2]")
        bed(m, 7, 1, 3, "green"); m.set(4, 1, 7, SU + "sack[open=false]")
        garden(m, 0, 11, 4, 12); m.set(11, 1, 11, MC + "beehive[facing=south,honey_level=3]"); m.set(9, 1, 11, HAY % "y"); m.set(9, 1, 12, HAY % "x")
        wattle(m, [(8, 12), (12, 12), (12, 11)])
    return m, (c, 1, 11)


# --------------------------------------------------------------------------------------------------------- mead hall

def hall(level):
    """Mead hall of the chief: one long room with a fire down the middle; later staves, raking posts, a gabled front."""
    X, Z = 29, 25
    m = Model(X, 32, Z)
    m.fill(0, 0, 0, X - 1, 0, Z - 1, GRASS)
    c = X // 2
    x0, z0, x1, z1 = (4, 2, 24, 12) if level < 3 else (3, 2, 25, 12)
    zm, eave = 7, [2, 2, 3, 3, 4][level - 1]
    ground(m, x0 - 1, z0 - 1, x1 + 1, z1 + 2, YARD)
    ground(m, c - 1 - (level > 2), z1 + 1, c + 1 + (level > 2), Z - 1, YARD if level < 3 else [MC + "gravel", MC + "dirt_path", MC + "cobblestone"])
    m.fill(x0, 0, z0, x1, 0, z1, STAVES if level > 1 else MC + "packed_mud")
    masonry(m, x0, z0, x1, z1, 0, 0, BOULDER)
    m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, STAVES if level > 1 else MC + "packed_mud")
    hull(m, x0, z0, x1, z1, 1, eave + 1, ["clay", "lime", "staves", "staves", "staves"][level - 1], post=LOG if level < 3 else DARK)
    top = thatch(m, x0, z0, x1, z1, eave, over=2, hips=3 if level < 3 else 2, horses=level > 1)
    if level >= 4:
        louver(m, c - 6, c + 6, zm, top)
    # raking posts outside carry the thrust of the roof
    if level >= 3:
        for x in range(x0 + 2, x1 - 1, 4):
            for z, f in ((z0 - 1, "south"), (z1 + 1, "north")):
                if abs(x - c) > 3 or f == "south":
                    m.set(x, 1, z, DARK); m.set(x, 2, z, DARK if level == 5 else st(DO, f)); put(m, x, 3, z, st(DO, f)) if level == 5 else None
    # doors
    if level < 3:
        way_in(m, c, 1, z1); eaves_cut(m, [(x, eave, z1 + 2) for x in (c - 1, c, c + 1)])
    if level == 2:
        dormer(m, c, z1, 4, half=2, depth=3, eaves=2, over=2, face=LIME, main=REED2, edge=REED, post=BARE, beam=BEAM)
    if level >= 3:
        half = 3 if level < 5 else 4
        ey = eave + 2
        front = dormer(m, c, z1, ey, half=half, depth=4, eaves=eave, over=2, face=STAVES if level < 5 else OCHRE, main=REED2, edge=REED, lamp=False, post=DARK, beam=MC + "stripped_dark_oak_log")
        for s in (-1, 1):
            m.set(c + s * (half - 1), ey - 1, front - 1, st(DO, "east" if s > 0 else "west", "top"))
            m.set(c + s, ey - 1, front - 1, d.lantern()); m.set(c + s * half, 0, front - 1, MC + "cobblestone")
        g = ey + half + 1                                              # horse heads on the gable of the porch
        m.set(c, g, front, sl(REED, "double")); m.set(c, g + 1, front, st(DO, "north", "top"))
        for i in range(half - 1):                                      # painted gable
            for x in range(c - half + 1 + i, c + half - i):
                if m.get(x, ey + 1 + i, front - 1) != AIR:
                    m.set(x, ey + 1 + i, front - 1, (RED if i % 2 == 0 else LIME) if level > 3 else (OCHRE if i % 2 == 0 else STAVES))
        if level == 5:
            m.set(c, ey + 1, front - 1, GILT)
        door(m, c, 1, z1, "dark_oak")
        for s in (-1, 1):
            for q in (1, 2, 3):
                m.set(c + s, q, z1, DARK)
            banner(m, c + 2 * s, 2 if level < 5 else 3, z1 + 1, "green" if s < 0 else "yellow", "south")
        m.set(c, 3, z1, MC + "stripped_dark_oak_log[axis=x]"); put(m, c, 3, z1 + 1, MC + "skeleton_wall_skull[facing=south,powered=false]")
        if level == 5:
            m.set(c, 4, z1, RED)
    for x in (x0 + 3, x0 + 7, x1 - 7, x1 - 3) if level < 3 else (x0 + 2, x0 + 6, x1 - 6, x1 - 2):
        for z in (z0, z1):
            if abs(x - c) > 3:
                m.set(x, eave, z, PANE) if m.get(x, eave, z) not in (LOG, DARK) else m.set(x + 1, eave, z, PANE)
    # inside: posts of the three aisles, fires, benches and tables, the high seat in the west gable
    ty = eave + 4
    tie_beams(m, x0 + 3, x1 - 3, (z0 + 3, z1 - 3), ty, 4, lamps=(x0 + 3, x0 + 7, x0 + 15, x0 + 19) if level > 3 else (x0 + 7, x0 + 11, x0 + 15))
    fires = (c - 4, c, c + 4) if level > 1 else (c - 3, c + 3)
    for x in range(fires[0] - 1, fires[-1] + 2):
        m.set(x, 0, zm, mix(BOULDER, x, 0, zm))
    for x in fires:
        m.set(x, 1, zm, campfire())
        if level > 3:
            m.set(x, ty - 1, zm, CHANDELIER); m.set(x, ty, zm, BEAM + "[axis=z]")
            for z in range(z0 + 3, z1 - 2):
                put(m, x, ty, z, BEAM + "[axis=z]")
    m.set(fires[0] + 1, 1, zm, MC + "cauldron")
    for s, z in ((-1, z0 + 2), (1, z1 - 2)):                           # benches face the fire, tables before them
        for x in range(x0 + 5, x1 - 4):
            if s > 0 and abs(x - c) < 2:
                continue
            put(m, x, 1, z, st(SP, "north" if s < 0 else "south"))
            if (x - x0) % 4 in (1, 2) and level > 1:
                put(m, x, 1, z - s, fence(SP)); put(m, x, 2, z - s, SP + "_pressure_plate[powered=false]")
    for x in range(x0 + 5, x1 - 4, 2):                                 # casks of mead along the north wall
        put(m, x, 1, z0 + 1, barrel("south") if x % 4 else barrel()); put(m, x, 2, z0 + 1, barrel("south")) if x % 4 == 1 else None
    dais = x0 + 1
    for z in range(zm - 2, zm + 3):
        m.set(dais, 1, z, DO + "_planks"); m.set(dais + 1, 1, z, st(DO, "west"))
    m.set(dais, 2, zm, st(DO, "west")); put(m, dais, 2, zm - 1, MC + "gold_block" if level == 5 else barrel()); put(m, dais, 2, zm + 1, d.lantern(False))
    banner(m, dais, 3, zm - 2, "green", "east"); banner(m, dais, 3, zm + 2, "yellow", "east")
    for x in range(dais + 2, fires[0] - 1):
        for z in (zm - 1, zm, zm + 1):
            put(m, x, 1, z, MC + ("brown_carpet" if (x + z) % 2 else "white_carpet"))
    for z in (z0 + 1, z1 - 1):
        f = "north" if z == z0 + 1 else "south"
        bed(m, x1 - 1, 1, z, "green" if f == "north" else "yellow", f); bed(m, x1 - 3, 1, z, "brown", f)
        m.set(x1 - 2, 1, z, chest(d.OPP[f]))
        put(m, x0 + 1, 1, z, barrel()); put(m, x0 + 2, 1, z, SU + "sack[open=false]")
    m.set(x1 - 1, 1, zm, MC + "smithing_table"); shelf(m, x1 - 1, 2, zm - 1, "west"); shelf(m, x1 - 1, 2, zm + 1, "west"); shelf(m, x1 - 1, 2, zm, "west")
    hall_yard(m, level, c, X, Z, z1)
    return m, (c, 1, Z - 2)


def louver(m, x0, x1, z, top):
    """Raised ridge that lets the smoke of the long fire out."""
    for x in range(x0, x1 + 1):
        m.set(x, top + 1, z, None)
        for s in (-1, 1):
            m.set(x, top, z + s, DARK if (x - x0) % 3 == 0 else tr(DO, "south" if s > 0 else "north", "bottom", True))
            m.set(x, top + 1, z + 2 * s, st(REED, "north" if s > 0 else "south")); m.set(x, top + 2, z + s, st(REED2, "north" if s > 0 else "south"))
            put(m, x, top + 1, z + s, MC + "stripped_dark_oak_log[axis=x]")
        m.set(x, top + 3, z, sl(REED2))
        m.set(x, top, z, None)
    for x, f in ((x0, "east"), (x1, "west")):
        for y in (top, top + 1, top + 2):
            m.set(x, y, z, STAVES)
        for s in (-1, 1):
            m.set(x, top + 2, z + s, st(REED, "north" if s > 0 else "south"))
        m.set(x, top + 3, z, sl(REED, "double")); m.set(x, top + 4, z, st(DO, f, "top"))


def hall_yard(m, level, c, X, Z, z1):
    if level == 1:
        garden(m, 2, 18, 7, 22); pen(m, 19, 17, 26, 23, gate=(19, 20)); m.set(20, 1, 18, SU + "fodder[layers=4]"); m.set(25, 1, 22, MC + "water_cauldron[level=3]")
        woodpile(m, 4, 8, 15, 2); m.set(11, 1, 19, MC + "target")
        return
    if level == 2:
        garden(m, 1, 18, 6, 22); hay_barrack(m, 21, 19); stilts(m, 8, 17, 11, 20, deck=3, h=2); m.set(9, 1, 18, barrel()); m.set(10, 1, 18, HAY % "x")
        pen(m, 24, 16, 28, 23, gate=(24, 20)); m.set(27, 1, 17, SU + "fodder[layers=4]")
        return
    ground(m, 2, 16, X - 3, Z - 2, YARD); ground(m, c - 2, z1 + 1, c + 2, Z - 1, [MC + "gravel", MC + "dirt_path", MC + "cobblestone"])
    if level >= 4:                                                     # palisade and gate of the lord's yard
        for x in range(X):
            for z in range(15, Z):
                if (x in (0, X - 1) or z == Z - 1) and not (z == Z - 1 and abs(x - c) < 3):
                    palisade(m, x, z)
        for x in (c - 3, c + 3):
            for y in range(1, 6):
                m.set(x, y, Z - 1, DARK)
            m.set(x, 7, Z - 1, st(DO, "east" if x < c else "west", "top"))
            banner(m, x, 4, Z - 2, "green" if x < c else "yellow", "north")
        for x in range(c - 4, c + 5):
            m.set(x, 6, Z - 1, MC + "stripped_dark_oak_log[axis=x]")
        for x in (c - 1, c + 1):
            m.set(x, 5, Z - 1, d.lantern())
        m.set(c, 7, Z - 1, MC + "skeleton_skull[powered=false,rotation=0]")
    stilts(m, 21, 17, 25, 21, deck=3, h=2)
    for x, s in ((22, barrel()), (23, barrel()), (24, HAY % "x")):
        m.set(x, 1, 18, s)
    hay_barrack(m, 18, 20) if level < 5 else god_post(m, 18, 20, 5)
    for x in (4, 6, 8):                                                # horses are tied up here
        m.set(x, 1, 18, fence(SP))
    for x in range(3, 10):
        m.set(x, 1, 18, fence(SP))
    m.set(3, 1, 18, LOG); m.set(9, 1, 18, LOG); m.set(5, 1, 17, SU + "fodder[layers=5]"); m.set(7, 1, 17, MC + "water_cauldron[level=3]"); m.set(8, 1, 17, HAY % "x")
    m.set(4, 1, 22, MC + "target"); m.set(6, 1, 22, MC + "target"); m.set(9, 1, 21, MC + "grindstone[face=floor,facing=south]")
    if level == 5:
        god_post(m, 10, 20, 5)
        for s in (-1, 1):
            m.set(c + 4 * s, 1, 21, MC + "cobblestone"); m.set(c + 4 * s, 2, 21, campfire())


def god_post(m, x, z, h=4):
    """Carved post with a head: how the idols of the bogs look."""
    m.set(x, 0, z, MC + "cobblestone")
    for y in range(1, h):
        m.set(x, y, z, DARK if y % 2 else MC + "stripped_dark_oak_log[axis=y]")
    m.set(x, h, z, BARE)
    m.set(x, h + 1, z, sl(DO)); put(m, x - 1, h - 1, z, fence(DO)); put(m, x + 1, h - 1, z, fence(DO))


# --------------------------------------------------------------------------------------------------------- workshops

def shed(m, x0, z0, x1, z1, h=3, back="clay", over=1, hips=1, horses=False):
    """Workshop roof on posts, closed at the back."""
    for x in range(x0, x1 + 1):
        stands = (x - x0) % 4 == 0 or x == x1
        for y in range(1, h + 1):
            m.set(x, y, z0, LOG if stands else mix(CLAY, x, y, z0) if back == "clay" else (BARE if x % 2 else LOG))
            if stands:
                m.set(x, y, z1, LOG)
    for x in (x0, x1):
        for z in range(z0 + 1, (z0 + z1) // 2 + 1):
            for y in range(1, h + 1):
                m.set(x, y, z, mix(CLAY, x, y, z) if back == "clay" else (BARE if z % 2 else LOG))
    ring_beam(m, x0, z0, x1, z1, h + 1, BEAM)
    return thatch(m, x0, z0, x1, z1, h + 1, over=over, hips=hips, horses=horses)


def smithy():
    """Bog iron: slag-pit furnaces and a forge under an open roof."""
    m = plot(17, 16)
    ground(m, 2, 2, 14, 13, [MC + "coarse_dirt", MC + "gravel", MC + "coarse_dirt", MC + "packed_mud"])
    shed(m, 2, 2, 14, 8, h=3)
    for x in (5, 6, 7):
        m.set(x, 1, 3, MC + "mud_bricks"); m.set(x, 2, 3, MC + "mud_bricks" if x != 6 else MC + "magma_block")
    m.set(6, 1, 3, MC + "blast_furnace[facing=south,lit=true]"); m.set(8, 1, 3, barrel())
    m.set(6, 1, 5, MC + "anvil[facing=south]"); m.set(9, 1, 5, MC + "anvil[facing=east]"); m.set(4, 1, 3, MC + "water_cauldron[level=3]"); m.set(3, 1, 3, barrel()); m.set(3, 1, 4, MC + "raw_iron_block")
    m.set(10, 1, 3, MC + "smithing_table"); m.set(11, 1, 3, chest()); m.set(13, 1, 3, MC + "coal_block"); m.set(13, 1, 4, MC + "coal_block"); m.set(13, 2, 3, sl(MC + "cobblestone")); m.set(12, 1, 5, MC + "grindstone[face=floor,facing=south]")
    for x in (10, 11, 12):
        shelf(m, x, 2, 3, "south")
    for x in (5, 11):
        m.set(x, 4, 5, BEAM + "[axis=z]"); m.set(x, 3, 5, d.lantern())
        for z in (3, 4, 6, 7):
            put(m, x, 4, z, BEAM + "[axis=z]")
    for bx, bz in ((3, 11), (6, 12)):                                  # slag-pit furnaces
        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            m.set(bx + dx, 1, bz + dz, MC + "mud_bricks" if dx == 0 == dz else MC + ("packed_mud" if dz <= 0 else "mud_brick_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]"))
        m.set(bx, 2, bz, MC + "mud_bricks"); m.set(bx, 3, bz, campfire())
    for dx in range(-2, 3):                                            # charcoal clamp
        for dz in range(-2, 3):
            r = dx * dx + dz * dz
            if r <= 5:
                m.set(12 + dx, 1, 12 + dz, MC + ("podzol[snowy=false]" if r > 1 else "coal_block"))
            if r <= 2:
                m.set(12 + dx, 2, 12 + dz, MC + "rooted_dirt")
    m.set(12, 3, 12, campfire()); track(m, 8, 9, 15, YARD)
    return m, (8, 1, 14)


def weavers():
    """Two pit houses – the damp air keeps the yarn supple – and flax drying in the yard."""
    m, deep = plot(17, 15, 14), {}
    ground(m, 1, 9, 15, 13, YARD)
    for x0, wool in ((1, "white"), (9, "brown")):
        pit(m, deep, x0, 1, x0 + 6, 7)
        a = x0 + 1
        for x in (a, a + 2):
            m.set(x, 0, 2, MC + "loom[facing=south]")
        m.set(a + 1, 0, 2, MC + f"{wool}_wool"); m.set(a + 3, 0, 2, MC + "light_gray_wool"); m.set(a + 3, 1, 2, MC + f"{wool}_wool"); m.set(a + 4, 0, 2, chest())
        m.set(a + 4, 0, 4, barrel()); m.set(a + 4, 0, 5, SU + "sack[open=false]"); m.set(a, 0, 5, st(SP, "west")); m.set(a, 0, 4, MC + "brown_carpet"); m.set(a + 2, 2, 4, d.lantern()); m.set(a + 2, 3, 4, BEAM + "[axis=z]")
        shelf(m, a + 2, 1, 2, "south")
        for z in (3, 5):
            put(m, a + 2, 3, z, BEAM + "[axis=z]")
    for x in range(1, 16):
        m.set(x, 0, 0, GRASS)
    for x in (5, 6, 7, 8, 9, 10):                                      # flax on the drying rack
        m.set(x, 2, 11, fence(SP)); m.set(x, 1, 11, SU + "fodder[layers=6]" if x % 2 else AIR)
    for x in (4, 11):
        m.set(x, 1, 11, LOG); m.set(x, 2, 11, LOG)
    for x, col in ((12, "white"), (13, "brown"), (14, "white")):
        m.set(x, 1, 13, fence(SP)); m.set(x, 2, 13, fence(SP)); banner(m, x, 2, 14, col, "south")
    m.set(2, 1, 12, MC + "water_cauldron[level=3]"); m.set(3, 1, 13, MC + "water_cauldron[level=2]"); m.set(1, 1, 13, SU + "flax_block[facing=up]"); m.set(1, 1, 12, SU + "flax_block[facing=north]")
    return lowered(m, (8, 1, 13), deep)


def boatwright():
    """Dugouts hollowed from one trunk with fire and adze."""
    m = plot(17, 15)
    ground(m, 1, 2, 15, 13, [MC + "coarse_dirt", MC + "podzol[snowy=false]", MC + "dirt_path", MC + "coarse_dirt"])
    shed(m, 2, 2, 10, 8, h=3, back="staves", horses=True)
    m.set(3, 1, 3, MC + "crafting_table"); m.set(4, 1, 3, MC + "stonecutter[facing=south]"); m.set(5, 1, 3, chest()); m.set(7, 1, 3, STAVES); m.set(8, 1, 3, STAVES); m.set(7, 2, 3, sl(SP)); m.set(8, 2, 3, STAVES); m.set(9, 1, 3, barrel()); m.set(9, 1, 4, barrel())
    shelf(m, 4, 2, 3, "south"); shelf(m, 5, 2, 3, "south"); m.set(6, 3, 5, d.lantern())
    for z in range(3, 8):
        put(m, 6, 4, z, BEAM + "[axis=z]")
    for x in (4, 8):                                                   # paddles and a half-finished trough on trestles
        m.set(x, 1, 6, fence(SP))
    for x in range(3, 10):
        m.set(x, 2, 6, sl(SP) if 4 <= x <= 8 else BEAM + "[axis=x]")
    for x in (5, 9, 13):                                               # rollers
        for z in (10, 11, 12):
            m.set(x, 0, z, log("spruce", "z"))
    for x in range(4, 15):                                             # the boat: bottom slab, sides leaning out, pointed ends
        m.set(x, 1, 11, sl(SP) if x not in (4, 14) else None)
        for z, f in ((10, "south"), (12, "north")):
            if 5 <= x <= 13:
                m.set(x, 1, z, st(SP, f, "top"))
    m.set(4, 1, 11, st(SP, "east", "top")); m.set(14, 1, 11, st(SP, "west", "top")); m.set(3, 1, 11, None)
    m.set(7, 1, 11, sl(DO, "top")); m.set(11, 1, 11, sl(DO, "top"))
    for i, (x, y) in enumerate(((13, 1), (14, 1), (15, 1), (13, 2), (14, 2), (14, 3))):       # trunks waiting
        for z in range(3, 9):
            m.set(x, y, z, log("spruce", "z"))
    for z in range(9, 15):
        m.set(2, 0, z, MC + "dirt_path")
    track(m, 8, 13, 14, YARD)
    return m, (8, 1, 13)


def brewer():
    """Mead and bread: small post house, clay dome oven, mash tubs, hives."""
    m = plot(17, 15)
    x0, z0, x1, z1 = 2, 2, 10, 8
    ground(m, 1, 9, 15, 13, YARD); m.fill(x0, 0, z0, x1, 0, z1, MC + "packed_mud")
    hull(m, x0, z0, x1, z1, 1, 3, "lime")
    thatch(m, x0, z0, x1, z1, 2, over=2, hips=1)
    way_in(m, 6, 1, z1); eaves_cut(m, [(x, 2, z1 + 2) for x in (5, 6, 7)])
    m.set(4, 2, z1, PANE); m.set(8, 2, z1, PANE); m.set(x1, 2, 5, PANE)
    for i, x in enumerate(range(3, 8)):
        m.set(x, 1, 3, barrel("south")); m.set(x, 2, 3, barrel("south")) if i % 2 == 0 else None
    m.set(3, 1, 5, MC + "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=false]"); m.set(3, 1, 4, MC + "water_cauldron[level=3]"); m.set(3, 1, 7, SU + "sack[open=false]"); m.set(4, 1, 7, SU + "sack[open=false]")
    m.set(6, 0, 5, MC + "cobblestone"); m.set(6, 1, 5, campfire()); m.set(7, 1, 5, MC + "cauldron"); bed(m, 9, 1, 3, "yellow"); m.set(9, 1, 6, chest("west")); m.set(9, 1, 7, barrel())
    for x in range(3, 10):
        m.set(x, 5, 5, BEAM + "[axis=x]")
    m.set(5, 4, 5, d.lantern())
    for dx in range(-1, 2):                                            # dome oven
        for dz in range(-1, 2):
            m.set(13 + dx, 1, 5 + dz, MC + "packed_mud"); m.set(13 + dx, 0, 5 + dz, MC + "cobblestone")
    m.set(13, 1, 6, MC + "furnace[facing=south,lit=true]"); m.set(12, 1, 6, MC + "mud_bricks"); m.set(14, 1, 6, MC + "mud_bricks")
    for dx, dz, f in ((0, 1, "north"), (0, -1, "south"), (1, 0, "west"), (-1, 0, "east")):
        m.set(13 + dx, 2, 5 + dz, st(MC + "mud_brick", f))
    m.set(13, 2, 5, MC + "packed_mud"); m.set(13, 3, 5, campfire())
    woodpile(m, 12, 15, 2, 2); m.set(12, 1, 10, MC + "composter[level=7]"); m.set(14, 1, 10, MC + "water_cauldron[level=3]"); m.set(13, 1, 12, HAY % "x"); m.set(14, 1, 12, HAY % "y")
    for x, h in ((1, 3), (3, 2)):
        m.set(x, 1, 12, SP + "_planks"); m.set(x, 2, 12, MC + f"beehive[facing=south,honey_level={h}]")
    track(m, 6, 9, 13, YARD); track(m, 8, 13, 14, YARD)
    return m, (8, 1, 13)


def granary():
    """Store on posts with a stepped log up to the door."""
    m = plot(13, 13)
    ground(m, 2, 2, 10, 11, YARD)
    x0, z0, x1, z1 = 3, 2, 9, 8
    stilts(m, x0, z0, x1, z1, deck=3, h=3, horses=True)
    for y in (1, 2):
        m.set(6, y, z0, LOG)
    door(m, 6, 4, z1); m.set(6, 6, z1, BEAM + "[axis=x]")
    for x in (5, 6, 7):
        m.set(x, 3, z1 + 1, sl(SP, "top"))
    # stair of split logs
    m.set(6, 3, z1 + 2, st(SP, "north")); m.set(6, 2, z1 + 3, st(SP, "north")); m.set(6, 2, z1 + 2, LOG); m.set(6, 1, z1 + 2, LOG); m.set(6, 1, z1 + 3, LOG); m.set(6, 1, z1 + 4, st(SP, "north"))
    for x in (4, 5, 7, 8):
        for z in (3, 4, 6):
            m.set(x, 4, z, [SU + "sack[open=false]", HAY % "y", barrel()][(x + z) % 3])
    m.set(4, 5, 3, HAY % "x"); m.set(8, 5, 3, barrel()); m.set(6, 7, 5, BEAM + "[axis=x]"); m.set(6, 6, 5, d.lantern())
    for x in (4, 5, 7, 8):
        put(m, x, 7, 5, BEAM + "[axis=x]")
    m.set(4, 1, 4, HAY % "y"); m.set(5, 1, 4, HAY % "x"); m.set(4, 2, 4, HAY % "z"); m.set(8, 1, 4, barrel()); m.set(8, 1, 5, barrel()); m.set(5, 1, 6, SU + "fodder[layers=5]")
    m.set(2, 1, 10, MC + "composter[level=5]"); m.set(9, 1, 10, SU + "sack[open=false]"); m.set(10, 1, 10, SU + "sack[open=false]")
    return m, (6, 1, 12)


def lookout():
    """Watch post: four trunks, a fighting deck with wattle breastwork, a horn to call the village."""
    m = plot(13, 13, 22)
    x0, z0, x1, z1 = 4, 3, 8, 7
    ground(m, 3, 2, 9, 12, YARD)
    H = 9
    for x in (x0, x1):
        for z in (z0, z1):
            m.set(x, 0, z, MC + "cobblestone")
            for y in range(1, H + 4):
                m.set(x, y, z, LOG)
    for y in (3, 6):                                                   # braces
        ring_beam(m, x0, z0, x1, z1, y, BEAM)
        for x in (x0, x1):
            for z in (z0, z1):
                m.set(x, y, z, LOG)
        for x, f in ((x0 + 1, "west"), (x1 - 1, "east")):
            for z in (z0, z1):
                put(m, x, y - 1, z, st(SP, f, "top"))
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            m.set(x, H, z, STAVES if x0 <= x <= x1 and z0 <= z <= z1 else sl(SP, "top"))
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                m.set(x, H + 1, z, WICKER)
    for x in (x0, x1):
        for z in (z0, z1):
            m.set(x, H, z, LOG)
    cx, cz = 6, 5
    for y in range(1, H + 1):
        m.set(cx, y, cz - 1, BARE); m.set(cx, y, cz, MC + "ladder[facing=south,waterlogged=false]")
    ring_beam(m, x0, z0, x1, z1, H + 4, BEAM)
    thatch(m, x0, z0, x1, z1, H + 5, over=1, hips=1, moss=False, horses=True)
    m.set(cx, H + 4, cz, BEAM + "[axis=x]"); m.set(cx - 1, H + 4, cz, BEAM + "[axis=x]"); m.set(cx + 1, H + 4, cz, BEAM + "[axis=x]"); m.set(cx, H + 3, cz, MC + "bell[attachment=ceiling,facing=north,powered=false]")
    m.set(x0, H + 1, z1 - 1, barrel()); m.set(x1, H + 1, z0 + 1, MC + "target")
    banner(m, cx, H, z1 + 2, "green", "south")
    m.set(10, 1, 4, barrel()); m.set(10, 1, 5, barrel()); m.set(9, 1, 9, MC + "target"); m.set(3, 1, 10, campfire()); m.set(3, 0, 10, MC + "cobblestone"); m.set(2, 1, 11, log("spruce", "x")); m.set(3, 1, 12, log("spruce", "x"))
    track(m, cx, z1 + 1, 12, YARD, half=1)
    return m, (6, 1, 12)


# --------------------------------------------------------------------------------------------------------- sanctuaries

def pool(m, deep, inside, bed_=None):
    """Still water one block deep; `inside(x, z)` tells the shape."""
    for x in range(m.sx):
        for z in range(m.sz):
            if inside(x, z):
                m.set(x, 0, z, MC + "water[level=0]"); deep[x, z] = mix(bed_ or [MC + "mud", MC + "clay", MC + "mud", MC + "gravel"], x, 0, z)


def reeds(m, x, z):
    if free(m, x, 1, z):
        kind = MC + ("large_fern" if (x + z) % 3 else "tall_grass")
        m.set(x, 1, z, kind + "[half=lower]"); m.set(x, 2, z, kind + "[half=upper]")


def bog():
    """Offering bog: plank walk into a black pool, a pair of idols, sunken gifts and skulls on poles."""
    S, c = 17, 8
    m, deep = plot(S, S, 12), {}
    for x in range(S):
        for z in range(S):
            if math.hypot(x - c, z - c) < 8.3:
                m.set(x, 0, z, mix(MOOR, x, 0, z))
    pool(m, deep, lambda x, z: ((x - c) / 5.6) ** 2 + ((z - 6) / 4.4) ** 2 < 1 + 0.18 * math.sin(3 * math.atan2(z - 6, x - c)))
    for z in range(6, S):                                              # plank walk
        for x in (c - 1, c, c + 1):
            if z > 11 and x != c:
                m.set(x, 0, z, mix(MOOR[:2] + [MC + "dirt_path"], x, 0, z))
            else:
                m.set(x, 0, z, log("spruce", "x", True) if z % 3 else STAVES)
    for z in (6, 9, 12):
        for x in (c - 2, c + 2):
            m.set(x, 0, z, LOG); m.set(x, 1, z, LOG); m.set(x, 2, z, d.lantern(False) if z != 9 else fence(SP))
    for x, h in ((c - 3, 5), (c + 3, 4)):                              # forked idols, he and she
        m.set(x, 0, 3, MC + "moss_block"); god_post(m, x, 3, h)
        m.set(x, 0, 3, MC + "moss_block")
    m.set(c, 0, 5, STAVES); m.set(c, 1, 5, MC + "bone_block[axis=y]"); m.set(c, 2, 5, MC + "candle[candles=4,lit=true,waterlogged=false]"); m.set(c - 1, 0, 5, STAVES); m.set(c + 1, 0, 5, STAVES); m.set(c - 1, 1, 5, pot()); m.set(c + 1, 1, 5, SU + "urn")
    deep[c - 3, 7] = MC + "raw_gold_block"; deep[c + 3, 6] = MC + "iron_block"; deep[c + 4, 5] = MC + "raw_iron_block"; deep[c - 4, 5] = MC + "bone_block[axis=x]"
    for x, z, h in ((2, 9, 3), (14, 9, 3), (3, 12, 2), (13, 12, 2)):
        m.set(x, 0, z, MC + "coarse_dirt")
        for y in range(1, h + 1):
            m.set(x, y, z, fence(SP))
        m.set(x, h + 1, z, MC + "skeleton_skull[powered=false,rotation=8]")
    for x, z in ((1, 6), (2, 4), (3, 3), (5, 1), (11, 1), (14, 4), (15, 6), (4, 11), (12, 11), (2, 11), (13, 2)):
        if m.get(x, 0, z) != MC + "water[level=0]":
            reeds(m, x, z)
    for x, z in ((4, 13), (12, 14), (10, 13), (6, 14)):
        put(m, x, 1, z, NS + "purple_heather")
    return lowered(m, (c, 1, S - 1), deep)


def giant_oak(m, x, z, h=13, r=9):
    """The tree of the god: trunk of 3 × 3 with buttress roots, spreading limbs, crown r wide."""
    W = MC + "oak_wood[axis=%s]"
    for y in range(0, h + 4):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if y < h or abs(dx) + abs(dz) < 2:
                    m.set(x + dx, y, z + dz, log("oak"))
    for dx, dz, n in ((2, 0, 3), (-2, 0, 3), (0, -2, 3), (2, 2, 2), (-2, 2, 2), (2, -1, 2), (-2, -1, 1), (1, -2, 2), (-1, -2, 1)):
        for y in range(1, n + 1):
            m.set(x + dx, y, z + dz, W % "y")
    for dx, dz in ((3, 0), (-3, 0), (3, 3), (-3, 3), (0, -3), (3, -1), (2, -2)):
        m.set(x + dx, 1, z + dz, W % ("x" if abs(dx) > abs(dz) else "z"))
    clumps = [(0, h + 5, 0, 5.2)]
    for k in range(8):                                                 # limbs, each with its own cloud of leaves
        a = k * math.pi / 4 + 0.3
        ln, y0 = r - 3 + (k % 2), h - 3 + (k % 3)
        for i in range(2, ln + 1):
            px, pz = x + round(math.cos(a) * i), z + round(math.sin(a) * i)
            m.set(px, y0 + i // 2, pz, W % ("x" if abs(math.cos(a)) > 0.7 else "z"))
        clumps.append((math.cos(a) * ln, y0 + ln // 2 + 1, math.sin(a) * ln, 3.6 + (k % 2) * 0.5))
    for cx, cy, cz, cr in clumps:
        R = int(cr) + 1
        for dx in range(-R, R + 1):
            for dy in range(-R, R + 1):
                for dz in range(-R, R + 1):
                    q = dx * dx + (dy * 1.45) ** 2 + dz * dz
                    px, py, pz = round(x + cx) + dx, cy + dy, round(z + cz) + dz
                    if q <= cr * cr and (q < (cr - 1) ** 2 or mix([1, 1, 1, 0], px, py, pz)):
                        put(m, px, py, pz, MC + LEAVES)


def great_grove():
    """Prachtbau: the sacred grove. Hedge bank and gate, avenue of stones to the giant oak, the lake and the covered wagon
    of Nerthus, a megalith of the forefathers, posts of the gods."""
    S, c = 33, 16
    m, deep = plot(S, S, 32), {}
    ox, oz = c, 11
    for x in range(S):
        for z in range(S):
            e = min(x, z, S - 1 - x, S - 1 - z)
            if e >= 2:
                m.set(x, 0, z, mix([GRASS, MC + "podzol[snowy=false]", MC + "moss_block", GRASS, MC + "podzol[snowy=false]", MC + "rooted_dirt"], x, 0, z))
    gap = {(x, z) for x in range(c - 3, c + 4) for z in range(S - 4, S)}
    for x in range(S):                                                 # bank with a wattle fence on top
        for z in range(S):
            e = min(x, z, S - 1 - x, S - 1 - z)
            if (x, z) in gap:
                continue
            if e in (1, 2):
                m.set(x, 1, z, GRASS if e == 1 or mix([1, 1, 0], x, 1, z) else MC + "moss_block")
                m.set(x, 0, z, MC + "dirt")
            if e == 1:
                corner = (x + z) % 5 == 0
                m.set(x, 2, z, LOG if corner else WICKER)
                if corner and (x + z) % 10 == 0:
                    m.set(x, 3, z, MC + "skeleton_skull[powered=false,rotation=8]")
            if e == 0:
                m.set(x, 0, z, MC + "coarse_dirt")
    # avenue
    for z in range(15, S):
        for x in range(c - 1, c + 2):
            m.set(x, 0, z, mix([MC + "mossy_cobblestone", MC + "gravel", MC + "dirt_path", MC + "cobblestone"], x, 0, z))
    for z, h in ((18, 3), (21, 2), (24, 3), (27, 2)):
        for s in (-1, 1):
            x = c + 3 * s
            for y in range(1, h + 1):
                m.set(x, y, z, mix(BOULDER, x, y, z))
            m.set(x, h + 1, z, sl(MC + ("mossy_cobblestone" if s > 0 else "andesite")) if h == 3 else MC + "candle[candles=3,lit=true,waterlogged=false]")
    # gate: two pairs of carved posts, lintels with horse heads
    for z in (S - 4, S - 2):
        for x in (c - 3, c + 3):
            m.set(x, 0, z, MC + "cobblestone")
            for y in range(1, 7):
                m.set(x, y, z, DARK if y not in (3,) else GILT)
        for x in range(c - 5, c + 6):
            m.set(x, 7, z, MC + "stripped_dark_oak_log[axis=x]")
        for x, f in ((c - 5, "east"), (c + 5, "west")):
            m.set(x, 8, z, st(DO, f, "top"))
        for x in (c - 1, c + 1):
            m.set(x, 6, z, d.lantern())
    for x in (c - 3, c + 3):
        m.set(x, 7, S - 3, MC + "stripped_dark_oak_log[axis=z]"); m.set(x, 5, S - 3, fence(DO))
        banner(m, x, 5, S - 1, "green" if x < c else "yellow", "south")
    for x in range(c - 3, c + 4):
        m.set(x, 8, S - 3, sl(REED2, "double")); m.set(x, 8, S - 4, st(REED2, "south")); m.set(x, 8, S - 2, st(REED2, "north"))
    m.set(c, 8, S - 2, MC + "skeleton_skull[powered=false,rotation=0]"); m.set(c, 7, S - 2, MC + "stripped_dark_oak_log[axis=x]")
    # the oak with its shrine
    giant_oak(m, ox, oz)
    for y in (1, 2, 3):
        m.set(ox, y, oz + 1, None)
    m.set(ox, 0, oz + 1, MC + "moss_block"); m.set(ox, 1, oz, GILT); m.set(ox, 2, oz, GILT); m.set(ox, 3, oz, log("oak")); m.set(ox, 1, oz + 1, MC + "candle[candles=4,lit=true,waterlogged=false]")
    for s in (-1, 1):
        m.set(ox + s, 4, oz + 2, fence(DO)); m.set(ox + s, 3, oz + 2, d.lantern())
    m.set(ox, 4, oz + 2, MC + "skeleton_wall_skull[facing=south,powered=false]")
    # altar before the tree
    for x in range(c - 2, c + 3):
        for z in (15, 16):
            m.set(x, 0, z, mix(BOULDER, x, 0, z))
    for x in (c - 1, c, c + 1):
        m.set(x, 1, 16, mix(BOULDER, x, 1, 16)); m.set(x, 2, 16, sl(MC + "polished_andesite") if x != c else MC + "stone")
    m.set(c, 3, 16, campfire())
    for z in (17, 18):
        for x in (c - 1, c, c + 1):
            m.set(x, 0, z, mix(BOULDER, x, 0, z))
    # posts of the gods round the tree
    for k in range(9):
        a = math.pi * (0.62 + k * 1.76 / 8)
        px, pz = ox + round(math.sin(a) * 8.6), oz + round(math.cos(a) * 8.6)
        if 4 <= px <= S - 5 and 4 <= pz <= S - 5 and abs(px - c) > 2:
            god_post(m, px, pz, 4 + k % 2)
    # lake of Nerthus on the east side
    lake = lambda x, z: ((x - 25) / 4.6) ** 2 + ((z - 23) / 5.4) ** 2 < 1 + 0.16 * math.sin(3 * math.atan2(z - 23, x - 25) + 1)
    pool(m, deep, lake)
    for x in range(S):
        for z in range(S):
            if 4 <= x <= S - 4 and not lake(x, z) and any(lake(x + a, z + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) and free(m, x, 1, z):
                m.set(x, 0, z, mix([MC + "moss_block", MC + "podzol[snowy=false]", MC + "gravel", MC + "moss_block"], x, 0, z))
                if mix([1, 0, 0, 1, 0], x, 1, z):
                    reeds(m, x, z)
    for x in range(20, 25):                                            # landing stage
        m.set(x, 0, 23, STAVES) if lake(x, 23) else m.set(x, 0, 23, MC + "dirt_path")
        for y in (1, 2):
            m.set(x, y, 23, None)
    m.set(24, 0, 22, LOG); m.set(24, 1, 22, LOG); m.set(24, 2, 22, d.lantern(False)); deep[26, 22] = MC + "raw_gold_block"; deep[26, 25] = MC + "sea_lantern"
    for x, z in ((27, 21), (23, 26), (27, 24)):
        if lake(x, z):
            m.set(x, 1, z, MC + "lily_pad")
    # the covered wagon under its roof, west side
    wx0, wz0, wx1, wz1 = 4, 19, 10, 25
    ground(m, wx0, wz0, wx1, wz1, [MC + "gravel", MC + "packed_mud", MC + "dirt_path"])
    for x in (wx0, wx1):
        for z in (wz0, 22, wz1):
            for y in range(1, 5):
                m.set(x, y, z, DARK)
    ring_beam(m, wx0, wz0, wx1, wz1, 5, MC + "stripped_dark_oak_log")
    thatch(m, wx0, wz0, wx1, wz1, 6, over=1, hips=1, axis="z", horses=True)
    for x in (6, 8):
        for z in (21, 24):
            m.set(x, 1, z, tr(DO, "west" if x == 6 else "east", "bottom", True))
    for z in range(21, 25):
        m.set(7, 1, z, MC + "stripped_dark_oak_log[axis=z]")
        for x in (6, 7, 8):
            m.set(x, 2, z, DO + "_planks" if x == 7 else st(DO, "east" if x == 6 else "west", "top"))
    for z in (22, 23):
        m.set(7, 3, z, MC + "white_wool"); m.set(6, 3, z, MC + "white_carpet"); m.set(8, 3, z, MC + "white_carpet")
    m.set(7, 3, 21, MC + "white_carpet"); m.set(7, 3, 24, MC + "white_carpet")
    m.set(7, 1, 20, fence(DO)); m.set(7, 1, 25, None)
    for z in (20, 24):
        m.set(5, 4, z, d.lantern()) if m.get(5, 5, z) != AIR else None
    m.set(7, 5, 22, MC + "stripped_dark_oak_log[axis=x]"); m.set(7, 4, 22, CHANDELIER)
    for x in range(5, 10):
        put(m, x, 5, 22, MC + "stripped_dark_oak_log[axis=x]")
    # megalith of the forefathers, north-west corner
    for x, z, h in ((4, 5, 3), (4, 8, 3), (8, 5, 3), (8, 8, 3), (6, 4, 3)):
        for y in range(1, h):
            m.set(x, y, z, mix(BOULDER, x, y, z))
    for x in range(4, 9):
        for z in range(4, 9):
            if (x, z) not in ((4, 4), (8, 4)):
                m.set(x, 3, z, mix([MC + "stone", MC + "andesite", MC + "mossy_cobblestone"], x, 3, z))
            if 5 <= x <= 7 and 5 <= z <= 7:
                m.set(x, 4, z, sl(MC + ("mossy_cobblestone" if (x + z) % 3 else "stone")))
    m.set(6, 1, 6, SU + "urn"); m.set(5, 1, 6, pot()); m.set(7, 1, 6, MC + "candle[candles=2,lit=true,waterlogged=false]"); m.set(6, 0, 6, MC + "bone_block[axis=x]")
    # younger trees and undergrowth
    oak(m, 27, 6, 5, 3)
    birch(m, 26, 12, 6); birch(m, 5, 14, 5); birch(m, 28, 16, 5); birch(m, 12, 28, 5); birch(m, 21, 28, 5)
    for x, z in ((10, 17), (12, 20), (20, 18), (11, 24), (21, 26), (9, 28), (24, 29), (7, 11), (24, 9), (10, 6), (22, 5), (28, 10), (5, 17), (19, 15), (13, 15)):
        put(m, x, 1, z, MC + "fern" if (x + z) % 2 else NS + "purple_heather")
    m.set(c, 0, S - 1, MC + "cobblestone")
    return lowered(m, (c, 1, S - 1), deep)


GILT = "rebuildrome:gilded_stone"


def birch(m, x, z, h=6):
    for y in range(1, h + 1):
        m.set(x, y, z, log("birch"))
    for dy, r in ((-2, 2), (-1, 2), (0, 1), (1, 1)):
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if abs(dx) + abs(dz) < r + (r > 1) + (dy < 1 and r == 1):
                    put(m, x + dx, h + dy, z + dz, MC + "birch_leaves[distance=1,persistent=true,waterlogged=false]")


def thing_place():
    """Plaza centre: ring of seat stones where the free men meet, judge's stone, fire and the post of the god."""
    S, c = 11, 5
    m = plot(S, S, 12)
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r > 5.4:
                m.blocks.pop((x, 0, z), None); m.carved.discard((x, 0, z))
                continue
            m.set(x, 0, z, mix([MC + "dirt_path", MC + "gravel", MC + "coarse_dirt"], x, 0, z) if r > 1.6 else mix(BOULDER, x, 0, z))
    for k in range(12):
        a = k * math.pi / 6
        x, z = c + round(math.sin(a) * 4.6), c + round(math.cos(a) * 4.6)
        if x == c and z > c:
            continue
        tall = k % 3 == 0
        m.set(x, 1, z, mix(BOULDER, x, 1, z))
        if tall:
            m.set(x, 2, z, mix(BOULDER, x, 2, z)); m.set(x, 3, z, sl(MC + "mossy_cobblestone"))
        else:
            m.set(x, 1, z, mix([sl(MC + "mossy_cobblestone"), sl(MC + "cobblestone"), sl(MC + "andesite"), MC + "mossy_cobblestone"], x, 1, z))
    god_post(m, c, c - 2, 6); m.set(c, 7, c - 2, MC + "skeleton_skull[powered=false,rotation=0]"); m.set(c, 5, c - 2, GILT)
    m.set(c, 1, c + 1, campfire()); m.set(c, 0, c + 1, MC + "cobblestone")
    m.set(c - 2, 1, c - 2, MC + "stone"); m.set(c + 2, 1, c - 2, st(MC + "cobblestone", "north"))
    for x in (c - 1, c + 1):
        m.set(x, 1, c - 2, d.lantern(False))
    return m, (c, 1, S - 1)


# ------------------------------------------------------------------------------------------------------------- fillers

def cattle_pen():
    m = plot(11, 11, 9)
    pen(m, 0, 0, 10, 9, gate=(5, 9))
    shed_roof = ((1, 1), (1, 4), (5, 1), (5, 4))
    for x, z in shed_roof:
        for y in (1, 2):
            m.set(x, y, z, LOG)
    m.fill(1, 3, 1, 5, 3, 4, STAVES)
    hip(m, 1, 1, 5, 4, 3, REED2, REED2, over=1)
    for x in (2, 3, 4):
        m.set(x, 1, 1, SU + "fodder[layers=5]" if x != 3 else HAY % "x")
    m.set(8, 1, 2, MC + "water_cauldron[level=3]"); m.set(8, 1, 3, MC + "water_cauldron[level=3]"); m.set(8, 1, 6, SU + "fodder[layers=4]"); m.set(2, 1, 7, MC + "short_grass")
    track(m, 5, 10, 10, YARD)
    return m, (5, 1, 10)


def flax_field():
    m = plot(11, 11, 8)
    for x in range(1, 10):
        for z in range(1, 9):
            m.set(x, 0, z, MC + "farmland[moisture=7]" if z % 4 else MC + "dirt_path")
            if z % 4 == 0:
                continue
            if z < 4:
                m.set(x, 1, z, SU + "flax[age=7,half=lower]"); m.set(x, 2, z, SU + "flax[age=7,half=upper]")
            else:
                m.set(x, 1, z, MC + "wheat[age=7]")
    m.set(5, 0, 4, MC + "water[level=0]"); m.set(5, 1, 4, tr(SP, "north", "bottom"))
    wattle(m, [(x, z) for x in range(11) for z in range(10) if (x in (0, 10) or z in (0, 9)) and (x, z) != (5, 9)])
    m.set(5, 1, 9, f"{SP}_fence_gate[facing=south,in_wall=false,open=true,powered=false]")
    m.set(9, 1, 8, MC + "composter[level=3]")
    m.set(1, 1, 8, fence(SP)); m.set(1, 2, 8, HAY % "y")
    track(m, 5, 10, 10, YARD)
    return m, (5, 1, 10)


PIECES = {f"house{i}": (lambda i=i: house(i)) for i in range(1, 6)}
PIECES.update({f"hut{i}": (lambda i=i: hut(i)) for i in range(1, 4)})
PIECES.update({f"mead_hall{i}": (lambda i=i: hall(i)) for i in range(1, 6)})
PIECES.update({"smithy": smithy, "weavers": weavers, "boatwright": boatwright, "brewer": brewer, "granary": granary, "lookout": lookout,
               "bog": bog, "great_grove": great_grove, "thing_place": thing_place, "cattle_pen": cattle_pen, "flax_field": flax_field})

if __name__ == "__main__":
    write(PIECES, "germania")
