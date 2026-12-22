"""Levelled Illyrian houses: from the corbelled dry-stone hut of the Dalmatian coast (bunja) to the walled tower
estate; the chieftain's stronghold and, as the great monument, the rock-cut royal tombs (after Selca e Poshtme).

    python3 tools/roma/peoples_illyria.py
"""
import math
from peoples_parts import *

CY, OL = NS + "cypress", NS + "olive"
RUBBLE = [NS + "travertine", NS + "cobbled_travertine", NS + "light_gray_chalk", NS + "cobbled_travertine", NS + "travertine"]
DRY = [NS + "cobbled_travertine", NS + "travertine", MC + "cobblestone", NS + "cobbled_travertine", NS + "mossy_cobbled_travertine"]
DRESSED = [NS + "travertine_bricks", NS + "travertine_bricks", NS + "polished_travertine", NS + "travertine_bricks"]
QUOIN, PLASTER = NS + "travertine_bricks", NS + "white_chalk"
BRICK = NS + "travertine_brick"                                        # stem of the stair/slab/wall variants
PAVE = [NS + "travertine_tiles", NS + "polished_travertine", NS + "travertine", NS + "travertine_tiles"]
YARD = [MC + "gravel", MC + "dirt_path", MC + "coarse_dirt", MC + "dirt_path"]
SLAB, SLAB2 = MC + "stone", MC + "cobblestone"                         # stone-slab roofs
POST, BEAM = f"{NS}stripped_cypress_log[axis=y]", NS + "stripped_cypress_log"
WALLCAP = wall(NS + "cobbled_travertine")
W = 19


def olive(m, x, z, y=1):
    """Gnarled olive tree with a wide crown."""
    m.set(x, y - 1, z, MC + "coarse_dirt")
    for q in range(2):
        m.set(x, y + q, z, f"{NS}olive_log[axis=y]")
    m.set(x + 1, y + 2, z, f"{NS}olive_log[axis=x]"); m.set(x, y + 2, z, f"{NS}olive_wood[axis=y]")
    for dx in range(-2, 4):
        for dz in range(-2, 3):
            for q, r in ((2, 2.3), (3, 2.0), (4, 1.0)):
                if math.hypot(dx - 0.5, dz) <= r and 0 <= x + dx < m.sx and 0 <= z + dz < m.sz:
                    put(m, x + dx, y + q, z + dz, f"{NS}olive_leaves[distance=1,persistent=true,waterlogged=false]")


def drystone(m, x0, z0, x1, z1, gap=(), h=1):
    yard_wall(m, x0, z0, x1, z1, DRY, sl(NS + "cobbled_travertine"), gap=gap, h=h)


def arch(m, x, y, z, half, block=BRICK, axis="x"):
    """Round arch over an opening 2*half+1 wide: springers as upside-down stairs, keystone in the middle."""
    for s in (-1, 1):
        p = (x + s * half, y, z) if axis == "x" else (x, y, z + s * half)
        f = ("west" if s < 0 else "east") if axis == "x" else ("north" if s < 0 else "south")
        m.set(*p, st(block, f, "top"))


def jars(m, cells, y=1):
    for i, (x, z) in enumerate(cells):
        put(m, x, y, z, [pot(), SU + "urn", barrel()][i % 3])


def furnish(m, x0, z0, x1, z1, y, level):
    """Living room with a hearth at the back wall, beds along the gable, table, loom, fishing gear."""
    cx = (x0 + x1) // 2
    m.set(cx, y, z0, campfire()); m.set(cx, y - 1, z0, QUOIN)
    for s in (-1, 1):
        put(m, cx + s, y, z0, wall(BRICK))
    bed(m, x0, y, z0, "blue"); put(m, x0 + 1, y, z0, chest())
    bed(m, x1, y, z0, "cyan"); put(m, x1 - 1, y, z0, MC + "loom[facing=south]")
    put(m, x0, y, z1, barrel()); put(m, x1, y, z1, pot())
    shelf(m, x0, y + 1, z1 - 1, "east"); shelf(m, x1, y + 1, z1 - 1, "west")
    if x1 - x0 >= 7:
        table(m, cx + 2, z1 - 1, y, CY)
    if level > 2:
        for x in range(x0 + 2, x1 - 1):
            put(m, x, y, z0 + 2, MC + ("cyan_carpet" if x % 2 else "white_carpet"))
        sconce(m, x0, y + 1, z0 + 2, "east"); sconce(m, x1, y + 1, z0 + 2, "west")
    if level > 3:                                                      # scribe's and weaver's corner along the front wall
        for i, x in enumerate(range(x0 + 1, x1)):
            if m.get(x, y, z1 + 1).find("door") < 0:
                put(m, x, y, z1, [MC + "bookshelf", AIR, chest("north"), st(CY, "south"), AIR, SU + "urn", AIR][i % 7])
        for x in (x0 + 3, x1 - 3):
            banner(m, x, y + 2, z0, "light_blue", "south")
        table(m, cx - 3, z1 - 2, y, CY)


def house(level):
    m = Model(W, 26, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    c = W // 2
    front = {1: 9, 2: 9, 3: 10, 4: 13, 5: 12}[level]
    ground(m, c - 1, front, c + 1, W - 1, YARD if level < 4 else PAVE)
    [bunja, stone_cot, loft_house, terrace_house, estate][level - 1](m, c)
    return m, (c, 1, W - 2)


def bunja(m, c):
    """Round corbelled hut without any timber, a goat pen and the family's olive tree."""
    ox, oz = c, 5
    for x in range(W):
        for z in range(12):
            r = math.hypot(x - ox, z - oz)
            if r <= 4.5:
                m.set(x, 0, z, mix([MC + "packed_mud", MC + "coarse_dirt", MC + "packed_mud"], x, 0, z))
            for y, r0, r1 in ((1, 3.4, 4.6), (2, 3.4, 4.6), (3, 2.7, 3.9), (4, 1.9, 3.1), (5, 0.8, 2.2), (6, -1, 1.1)):
                if r0 < r <= r1:
                    m.set(x, y, z, mix(DRY, x, y, z))
            if 3.9 < r <= 4.6:
                put(m, x, 3, z, sl(NS + "cobbled_travertine"))
    m.set(ox, 7, oz, WALLCAP); m.set(ox, 6, oz, mix(DRY, ox, 6, oz))
    m.set(ox, 5, oz, d.lantern())
    # low entrance passage
    for z in (oz + 4, oz + 5):
        for s in (-1, 1):
            m.set(ox + s, 1, z, mix(DRY, ox + s, 1, z)); m.set(ox + s, 2, z, mix(DRY, ox + s, 2, z))
        m.set(ox, 1, z, AIR); m.set(ox, 2, z, AIR)
        for s in (-1, 0, 1):
            m.set(ox + s, 3, z, sl(NS + "cobbled_travertine"))
    m.set(ox, 1, oz + 3, AIR); m.set(ox, 2, oz + 3, AIR)
    m.set(ox, 3, oz + 4, NS + "travertine"); door(m, ox, 1, oz + 4, "spruce")
    # inside: hearth, sleeping mats, jars
    m.set(ox, 1, oz, campfire()); m.set(ox, 0, oz, MC + "cobblestone")
    m.set(ox, 5, oz, AIR); m.set(ox, 6, oz, tr(MC + "spruce", "north", "bottom")); m.set(ox, 7, oz, AIR)
    bed(m, ox - 2, 1, oz - 1, "blue"); bed(m, ox + 2, 1, oz - 1, "light_blue")
    put(m, ox, 1, oz - 3, chest()); jars(m, [(ox - 1, oz - 3), (ox + 1, oz - 3), (ox - 3, oz + 1), (ox + 3, oz + 1)])
    # goat pen
    for x in range(12, 18):
        for z in range(9, 15):
            m.set(x, 0, z, mix(YARD, x, 0, z))
    drystone(m, 12, 9, 17, 14, gap={(12, 12)})
    m.set(12, 1, 12, f"{CY}_fence_gate[facing=west,in_wall=true,open=false,powered=false]")
    m.set(16, 1, 13, MC + "hay_block[axis=y]"); m.set(13, 1, 10, MC + "water_cauldron[level=3]"); m.set(15, 1, 10, SU + "fodder[layers=4]")
    olive(m, 3, 13); drystone(m, 0, 16, 6, 16)
    m.set(6, 1, 11, campfire()); m.set(5, 1, 11, MC + "spruce_log[axis=z]"); m.set(7, 1, 12, MC + "spruce_log[axis=x]")


def walls_box(m, x0, z0, x1, z1, y0, y1, fill=RUBBLE):
    masonry(m, x0, z0, x1, z1, y0, y1, fill, QUOIN)


def slab_roof(m, x0, z0, x1, z1, y, axis="x", fill=RUBBLE):
    top = roof(m, x0, z0, x1, z1, y, SLAB, SLAB2, axis=axis, over=1, gable=lambda x, q, z: mix(fill, x, q, z), ridge=sl(SLAB2))
    return top


def portal(m, x, z, y=1, wood="spruce"):
    door(m, x, y, z, wood)
    for s in (-1, 1):
        for q in range(3):
            m.set(x + s, y + q, z, QUOIN)
    m.set(x, y + 2, z, NS + "chiseled_travertine")


def chimney(m, x, z, y0, y1):
    for y in range(y0, y1 + 1):
        m.set(x, y, z, QUOIN)
    m.set(x, y1 + 1, z, wall(BRICK)); m.set(x, y1 + 2, z, sl(SLAB2))


def stone_cot(m, c):
    x0, z0, x1, z1 = 4, 2, 14, 8
    ground(m, x0, z0, x1, z1, [NS + "travertine_tiles", NS + "cobbled_travertine"])
    walls_box(m, x0, z0, x1, z1, 1, 4)
    portal(m, c, z1)
    for x in (x0 + 2, x1 - 2):
        window(m, x, 2, z1, "south", CY)
    window(m, x0, 2, 5, "west", CY); window(m, x1, 2, 5, "east", CY)
    top = slab_roof(m, x0, z0, x1, z1, 5)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 2)
    m.set(c, 4, 5, BEAM + "[axis=x]"); m.set(c, 3, 5, d.lantern())
    for x in range(x0 + 1, x1):
        put(m, x, 4, 5, BEAM + "[axis=x]")
    chimney(m, c - 1, z0, top - 3, top)
    # vine arbour with bench, goats' corner, wall round the yard
    pergola(m, 13, 10, 16, 13, CY)
    table(m, 14, 12, 1, CY); jars(m, [(4, 9), (5, 9), (13, 9), (x1 + 1, 4), (x1 + 1, 6)])
    olive(m, 3, 14)
    drystone(m, 0, 17, W - 1, 17, gap={(c - 1, 17), (c, 17), (c + 1, 17)})
    drystone(m, 0, 10, 0, 17); drystone(m, W - 1, 10, W - 1, 17)
    ground(m, 11, 10, 17, 15, YARD)


def loft_house(m, c):
    x0, z0, x1, z1 = 3, 2, 15, 9
    ground(m, x0, z0, x1, z1, PAVE)
    walls_box(m, x0, z0, x1, z1, 1, 5)
    portal(m, c, z1)
    for x in (x0 + 2, x1 - 2):
        window(m, x, 2, z1, "south", CY, box=True, h=2)
    for z in (4, 7):
        window(m, x1, 3, z, "east", CY)
    window(m, x0, 3, 5, "west", CY); window(m, x0 + 3, 3, z0, "north", CY); window(m, x1 - 3, 3, z0, "north", CY)
    top = slab_roof(m, x0, z0, x1, z1, 6)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 3)
    # sleeping loft over the east half, ladder, window in the gable
    for x in range(11, x1):
        for z in range(z0 + 1, z1):
            m.set(x, 5, z, f"{CY}_planks")
    for z in range(z0 + 1, z1):
        m.set(10, 5, z, BEAM + "[axis=z]"); m.set(7, 5, z, BEAM + "[axis=z]")
        if z != 6:
            m.set(10, 6, z, fence(CY))
    for y in range(1, 6):
        m.set(14, y, 8, f"{MC}ladder[facing=north,waterlogged=false]")
    bed(m, 12, 6, 4, "white"); m.set(13, 6, 5, barrel()); m.set(13, 6, 6, chest("west"))
    m.set(x1, 7, 5, PANE); m.set(x0, 7, 5, PANE); m.set(x1, 7, 6, PANE); m.set(x0, 7, 6, PANE)
    m.set(7, 4, 5, d.lantern()); m.set(12, 4, 5, d.lantern())
    chimney(m, c - 1, z0, top - 3, top + 1)
    # porch: vine arbour before the front, bread oven and work corner
    pergola(m, 11, 11, 16, 14, CY)
    table(m, 13, 13, 1, CY); jars(m, [(11, 10), (12, 10), (15, 10), (16, 10), (17, 5)])
    for x in (2, 3, 4):
        for z in (11, 12, 13):
            m.set(x, 1, z, mix(RUBBLE, x, 1, z)); m.set(x, 0, z, NS + "cobbled_travertine")
    m.set(3, 1, 13, MC + "furnace[facing=south,lit=true]"); m.set(3, 2, 12, QUOIN); m.set(3, 3, 12, wall(BRICK))
    for x, z, f in ((2, 12, "east"), (4, 12, "west"), (3, 11, "south"), (3, 13, "north")):
        m.set(x, 2, z, st(NS + "cobbled_travertine", f))
    for x, z in ((2, 11), (4, 11), (2, 13), (4, 13)):
        m.set(x, 2, z, sl(NS + "cobbled_travertine"))
    m.set(5, 1, 11, SU + "sack[open=false]")
    ground(m, 1, 10, 6, 15, YARD); ground(m, 11, 10, 17, 15, YARD)
    for x in (2, 3, 4):
        for z in (11, 12, 13):
            m.set(x, 0, z, NS + "cobbled_travertine")
    gap = {(c - 1, W - 1), (c, W - 1), (c + 1, W - 1)}
    drystone(m, 0, 10, W - 1, W - 1, gap=gap | {(x, 10) for x in range(1, W - 1)})
    for x in (c - 2, c + 2):
        m.set(x, 2, W - 1, QUOIN); m.set(x, 3, W - 1, d.lantern(False)); m.set(x, 1, W - 1, QUOIN)


def terrace_house(m, c):
    """White-washed living floor over a stone store; arcade with a terrace and vines in front (konoba and taraca)."""
    x0, z0, x1, z1 = 3, 1, 15, 8
    ground(m, x0, z0, x1, z1 + 4, PAVE)
    walls_box(m, x0, z0, x1, z1, 1, 3)
    m.fill(x0, 4, z0, x1, 4, z1, f"{CY}_planks")
    masonry(m, x0, z0, x1, z1, 4, 4, [QUOIN])
    masonry(m, x0, z0, x1, z1, 5, 7, [PLASTER], QUOIN)
    masonry(m, x0, z0, x1, z1, 8, 8, [NS + "polished_travertine"])
    top = slab_roof(m, x0, z0, x1, z1, 9, fill=[PLASTER])
    # arcade
    zt = z1 + 4
    for x in range(x0, x1 + 1):
        for z in range(z1 + 1, zt + 1):
            m.set(x, 4, z, NS + "polished_travertine" if z == zt else NS + "travertine_tiles")
        pier = (x - x0) % 4 == 0
        for y in (1, 2, 3):
            if pier:
                m.set(x, y, zt, QUOIN)
        m.set(x, 5, zt, QUOIN if pier else wall(BRICK))
    for x in (x0 + 2, c, x1 - 2):
        arch(m, x, 3, zt, 1); m.set(x, 3, zt, sl(BRICK, "top"))
    for z in range(z1 + 1, zt):
        for x in (x0, x1):
            m.set(x, 3, z, st(BRICK, "north" if z > z1 + 1 else "south", "top")) if z != z1 + 2 else m.set(x, 3, z, sl(BRICK, "top"))
            m.set(x, 5, z, wall(BRICK))
    portal(m, c, z1); door(m, x1 - 2, 5, z1, "spruce"); door(m, x0 + 2, 5, z1, "spruce")
    for x in (x0 + 2, x1 - 2):
        m.set(x, 7, z1, NS + "chiseled_travertine"); window(m, x, 2, z1, "south", CY)
    window(m, c, 6, z1, "south", CY, box=True); window(m, c - 2, 6, z1, "south", CY); window(m, c + 2, 6, z1, "south", CY)
    for z in (3, 6):
        window(m, x0, 6, z, "west", CY, box=True); window(m, x1, 6, z, "east", CY, box=True)
        m.set(x0, 2, z, wall(BRICK)); m.set(x1, 2, z, wall(BRICK))
    for x in (6, 12):
        window(m, x, 6, z0, "north", CY)
    # stairs up the east side of the terrace
    for i in range(4):
        z = zt + 3 - i
        for w in (16, 17):
            m.set(w, 1 + i, z, st(BRICK, "north"))
            for q in range(1, 1 + i):
                m.set(w, q, z, mix(RUBBLE, w, q, z))
    for z in range(z1 + 1, zt):
        for w in (16, 17):
            m.set(w, 4, z, NS + "travertine_tiles")
            for q in (1, 2, 3):
                m.set(w, q, z, mix(RUBBLE, w, q, z))
        m.set(17, 5, z, wall(BRICK))
    m.set(16, 5, z1 + 1, wall(BRICK)); m.set(17, 5, zt, None)
    for z in (z1 + 2, z1 + 3):
        m.set(x1, 5, z, None)
    # vines over the terrace
    for x in (x0, x0 + 4, x1 - 4, x1):
        m.set(x, 6, zt, fence(CY)); m.set(x, 7, zt, fence(CY)); m.set(x, 8, zt, f"{NS}cypress_log[axis=x]")
    for x in range(x0, x1 + 1):
        put(m, x, 8, zt, tr(CY, "north", "bottom"))
        for z in range(z1 + 1, zt + 1):
            if mix([0, 1, 1, 0, 1], x, 8, z) and abs(x - c) > 1:
                put(m, x, 8, z, MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]")
            elif x % 2:
                put(m, x, 8, z, tr(CY, "north", "bottom"))
    m.set(x0 + 2, 5, zt - 1, st(CY, "south")); m.set(x0 + 3, 5, zt - 1, st(CY, "south")); m.set(x1 - 2, 5, zt - 1, SU + "urn"); m.set(x1 - 3, 5, zt - 1, pot())
    for x in (x0 + 2, x1 - 2):
        m.set(x, 3, z1 + 2, d.lantern())
    # store: oil jars, wine, nets; living floor
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 5, 4)
    for x in range(x0 + 1, x1):
        m.set(x, 1, z0 + 1, [barrel(), pot(), SU + "urn", barrel("south"), SU + "sack[open=false]"][x % 5])
        if x % 3 == 0:
            m.set(x, 2, z0 + 1, barrel("south")) if x % 5 in (0, 3) else None
    m.set(x0 + 1, 1, z0 + 3, MC + "composter[level=4]")
    for y in range(1, 5):
        m.set(x1 - 1, y, 5, f"{MC}ladder[facing=west,waterlogged=false]")
    m.set(x1, 2, 5, QUOIN); m.set(x1 - 1, 4, 5, f"{MC}ladder[facing=west,waterlogged=false]")
    m.set(c, 3, 5, d.lantern()); m.set(6, 7, 4, d.lantern()); m.set(12, 7, 4, d.lantern())
    m.fill(x0 + 1, 8, z0 + 1, x1 - 1, 8, z1 - 1, sl(CY, "top"))
    chimney(m, c - 1, z0, 9, top + 1)
    # yard
    olive(m, 3, 15)
    gap = {(c - 1, W - 1), (c, W - 1), (c + 1, W - 1)}
    drystone(m, 0, 0, W - 1, W - 1, gap=gap, h=1)
    for x in (c - 2, c + 2):
        for q in (1, 2, 3):
            m.set(x, q, W - 1, QUOIN)
        m.set(x, 4, W - 1, d.lantern(False))
    jars(m, [(13, 13), (14, 13), (13, 16), (1, 9), (1, 10)])


def tower(m, x0, z0, x1, z1, h, floors, plaster_from=99):
    """Defensive tower: battered foot, quoins, slits, machicolated crown with merlons."""
    for y in range(1, h + 1):
        masonry(m, x0, z0, x1, z1, y, y, [PLASTER] if y >= plaster_from else RUBBLE, QUOIN)
    m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, NS + "travertine_tiles")
    cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
    for f in floors:
        m.fill(x0 + 1, f, z0 + 1, x1 - 1, f, z1 - 1, f"{CY}_planks")
        masonry(m, x0, z0, x1, z1, f, f, [QUOIN])
        for x, z in ((cx, z1), (cx, z0), (x0, cz), (x1, cz)):
            m.set(x, f + 2, z, wall(BRICK)); m.set(x, f + 3, z, wall(BRICK) if f != floors[-1] else PANE)
    # crown, one block out on corbels
    X0, Z0, X1, Z1 = x0 - 1, z0 - 1, x1 + 1, z1 + 1
    m.fill(X0, h + 1, Z0, X1, h + 1, Z1, NS + "travertine_tiles")
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            edge = x in (X0, X1) or z in (Z0, Z1)
            if edge:
                f = "south" if z == Z0 else "north" if z == Z1 else "east" if x == X0 else "west"
                m.set(x, h, z, st(BRICK, f, "top"))
                m.set(x, h + 2, z, QUOIN if (x + z - X0 - Z0) % 2 == 0 else sl(BRICK))
                if (x + z - X0 - Z0) % 2 == 0:
                    m.set(x, h + 3, z, sl(BRICK))
    for y in range(1, h + 1):
        m.set(x0 + 1, y, z0 + 1, f"{MC}ladder[facing=south,waterlogged=false]")
    m.set(x0 + 1, h + 1, z0 + 1, tr(MC + "spruce", "south", "top"))    # hatch to the platform, keeps the rain out
    return cx, cz


def beacon(m, x, z, y):
    m.set(x, y, z, QUOIN); m.set(x, y + 1, z, campfire())


def estate(m, c):
    """Walled estate with a defence tower, an L-shaped living wing and a paved court with a cistern."""
    x0, z0, x1, z1 = 7, 2, 16, 8
    ground(m, 1, 9, W - 2, W - 2, PAVE)
    ground(m, x0, z0, x1, z1, PAVE)
    walls_box(m, x0, z0, x1, z1, 1, 3)
    m.fill(x0, 4, z0, x1, 4, z1, f"{CY}_planks"); masonry(m, x0, z0, x1, z1, 4, 4, [QUOIN])
    masonry(m, x0, z0, x1, z1, 5, 7, [PLASTER], QUOIN); masonry(m, x0, z0, x1, z1, 8, 8, [NS + "polished_travertine"])
    top = slab_roof(m, x0, z0, x1, z1, 9, fill=[PLASTER])
    # loggia on the upper floor: gallery on arches along the court side
    zt = z1 + 3
    for x in range(x0, x1 + 1):
        for z in range(z1 + 1, zt + 1):
            m.set(x, 4, z, NS + "polished_travertine" if z == zt else NS + "travertine_tiles")
        k = (x - x0) % 3
        if k == 0:
            for y in (1, 2, 3):
                m.set(x, y, zt, QUOIN)
            for y in (5, 6, 7):
                m.set(x, y, zt, wall(NS + "polished_travertine"))
        else:
            m.set(x, 3, zt, st(BRICK, "west" if k == 1 else "east", "top"))
            m.set(x, 5, zt, fence(CY)); m.set(x, 7, zt, st(BRICK, "west" if k == 1 else "east", "top"))
        m.set(x, 8, zt, st(SLAB, "north")); m.set(x, 9, zt - 1, st(SLAB, "north"))
        put(m, x, 8, zt - 1, sl(CY, "top")); put(m, x, 8, zt - 2, sl(CY, "top")); m.set(x, 9, zt - 2, SLAB2)
    m.set(x1 + 1, 9, z1 + 1, None)
    for z in (z1 + 1, z1 + 2):
        m.set(x1, 5, z, fence(CY)); m.set(x1, 4, z, NS + "polished_travertine")
        for y in (5, 6, 7):
            put(m, x0, y, z, PLASTER)
        m.set(x1, 9, z, mix([PLASTER], x1, 9, z)) if z == z1 + 1 else None
    portal(m, 11, z1); door(m, 11, 5, z1, "spruce"); m.set(11, 7, z1, NS + "chiseled_travertine")
    for x in (9, 14):
        window(m, x, 2, z1, "south", CY); window(m, x, 6, z1, "south", CY); window(m, x, 6, z0, "north", CY, box=True)
    window(m, x1, 6, 4, "east", CY, box=True); window(m, x1, 2, 5, "east", CY); window(m, x1, 6, 6, "east", CY)
    # tower at the west corner
    cx, cz = tower(m, 1, 1, 7, 7, 14, (4, 9), 10)
    door(m, 7, 1, 5, "spruce", facing="east"); door(m, 7, 5, 5, "spruce", facing="east")
    m.set(2, 0, 2, NS + "travertine_tiles")
    beacon(m, 5, 3, 16)
    for q in range(16, 21):
        m.set(6, q, 6, fence(CY))
    banner(m, 6, 20, 7, "blue", "south")
    banner(m, cx, 12, 8, "blue", "south"); banner(m, 0, 12, cz, "blue", "west")
    jars(m, [(3, 2), (4, 2), (5, 2), (6, 2), (6, 3), (2, 6)])
    bed(m, 5, 10, 3, "blue"); m.set(6, 10, 2, chest()); m.set(3, 10, 2, MC + "bookshelf"); table(m, 4, 5, 10, CY)
    m.set(3, 5, 6, MC + "fletching_table"); m.set(2, 5, 6, barrel()); m.set(5, 5, 2, MC + "smithing_table"); m.set(6, 5, 2, MC + "grindstone[face=floor,facing=south]")
    for y in (3, 8, 13):
        m.set(cx, y, cz, d.lantern())
    # living wing
    for x in range(9, x1):
        m.set(x, 1, z0 + 1, [barrel(), pot(), SU + "urn", barrel("south")][x % 4])
    m.set(15, 1, 6, MC + "hay_block[axis=y]"); m.set(11, 3, 5, d.lantern())
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 5, 5)
    m.set(8, 5, 5, None); m.set(8, 5, 7, None); m.set(8, 5, 3, None); m.set(8, 5, 4, None); m.set(9, 5, 3, chest())
    m.fill(x0 + 1, 8, z0 + 1, x1 - 1, 8, z1 - 1, sl(CY, "top")); m.set(11, 7, 5, SU + "rope_chandelier")
    for i in range(4):                                                 # stairs from the court to the loggia
        x = 3 + i
        for z in (zt - 1, zt):
            m.set(x, 1 + i, z, st(BRICK, "east"))
            for q in range(1, 1 + i):
                m.set(x, q, z, mix(RUBBLE, x, q, z))
    for z in (zt - 1, zt):
        for y in (5, 6, 7):
            m.set(x0, y, z, None) if z == zt - 1 else None
    m.set(x0, 4, zt - 1, NS + "travertine_tiles")
    chimney(m, 11, z0, 9, top + 1)
    # court: cistern with well head, olive, arbour, gate
    for x in range(3, 6):
        for z in range(13, 16):
            m.set(x, 0, z, MC + "water[level=0]" if (x, z) == (4, 14) else QUOIN)
            m.set(x, 1, z, QUOIN if (x == 4) != (z == 14) else wall(BRICK) if (x, z) != (4, 14) else None)
    for s in (3, 5):
        m.set(s, 1, 14, wall(BRICK)); m.set(s, 2, 14, fence(CY)); m.set(s, 3, 14, fence(CY)); m.set(s, 4, 14, sl(CY))
    m.set(4, 4, 14, f"{CY}_planks"); m.set(4, 3, 14, MC + "chain[axis=y,waterlogged=false]"); m.set(4, 1, 14, None)
    olive(m, 14, 15)
    m.set(12, 1, 13, st(CY, "north")); jars(m, [(17, 10), (17, 12), (1, 9), (1, 12), (8, 12), (13, 12)])
    gap = {(c - 1, W - 1), (c, W - 1), (c + 1, W - 1)}
    yard_wall(m, 0, 8, W - 1, W - 1, RUBBLE, sl(BRICK), gap=gap | {(x, 8) for x in range(1, W - 1)}, h=2)
    for x in range(c - 2, c + 3):
        for y in range(1, 5):
            if abs(x - c) == 2:
                m.set(x, y, W - 1, QUOIN)
        m.set(x, 5, W - 1, QUOIN); m.set(x, 6, W - 1, sl(SLAB2))
    arch(m, c, 4, W - 1, 1); m.set(c, 4, W - 1, sl(BRICK, "top")); m.set(c, 5, W - 1, NS + "chiseled_travertine")
    m.set(c, 7, W - 1, None)


def hut(level):
    """Small home (13 × 13): dry-stone cabin, cabin with vine arbour, narrow two-storey town house with a balcony."""
    n, c = 13, 6
    m = Model(n, 20, n)
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS)
    x0, z0, x1, z1 = {1: (3, 2, 9, 7), 2: (2, 2, 10, 7), 3: (2, 1, 10, 7)}[level]
    ground(m, x0, z0, x1, z1, PAVE); ground(m, c - 1, z1 + 1, c + 1, n - 1, YARD if level < 3 else PAVE)
    walls_box(m, x0, z0, x1, z1, 1, 3, DRY if level == 1 else RUBBLE)
    portal(m, c, z1)
    window(m, x0, 2, 5, "west", CY); window(m, x1, 2, 5, "east", CY)
    if level > 1:
        window(m, x0 + 2, 2, z1, "south", CY); window(m, x1 - 2, 2, z1, "south", CY)
    y = 4
    if level == 3:
        masonry(m, x0, z0, x1, z1, 4, 4, [QUOIN]); m.fill(x0 + 1, 4, z0 + 1, x1 - 1, 4, z1 - 1, f"{CY}_planks")
        masonry(m, x0, z0, x1, z1, 5, 7, [PLASTER], QUOIN); y = 8
        door(m, c, 5, z1, "spruce"); m.set(c, 7, z1, NS + "chiseled_travertine")
        for x in (x0 + 2, x1 - 2):
            window(m, x, 6, z1, "south", CY, box=True); window(m, x, 6, z0, "north", CY)
        window(m, x0, 6, 4, "west", CY); window(m, x1, 6, 4, "east", CY)
        for x in range(c - 2, c + 3):                                  # balcony on stone brackets
            m.set(x, 4, z1 + 1, NS + "polished_travertine"); m.set(x, 4, z1 + 2, NS + "polished_travertine"); m.set(x, 5, z1 + 2, wall(BRICK))
        for x in (c - 2, c + 2):
            m.set(x, 5, z1 + 1, wall(BRICK)); m.set(x, 3, z1 + 1, st(BRICK, "north", "top"))
            for q in (1, 2, 3):
                m.set(x, q, z1 + 2, wall(BRICK) if q < 3 else QUOIN)
        for q in range(1, 5):
            m.set(x1 - 1, q, 3, f"{MC}ladder[facing=west,waterlogged=false]")
        m.set(c, 3, 4, d.lantern()); m.set(c, 3, z1 + 1, d.lantern())
        for i, x in enumerate(range(x0 + 1, x1 - 1)):
            m.set(x, 1, z0 + 1, [barrel(), pot(), SU + "urn", SU + "sack[open=false]"][i % 4])
    top = slab_roof(m, x0, z0, x1, z1, y, fill=DRY if level == 1 else RUBBLE if level == 2 else [PLASTER])
    chimney(m, c - 1, z0, y, top) if level > 1 else None
    fy = 5 if level == 3 else 1
    m.set(c, fy, z0 + 1, campfire()); bed(m, x0 + 1, fy, z0 + 1, "blue"); put(m, x1 - 1, fy, z0 + 1, chest()); put(m, x1 - 2, fy, z0 + 1, barrel())
    put(m, x0 + 1, fy, z1 - 1, pot()); put(m, x1 - 1, fy, z1 - 1, MC + "loom[facing=west]"); shelf(m, x0 + 1, fy + 2, z1 - 2, "east")
    if level == 3:
        m.fill(x0 + 1, 8, z0 + 1, x1 - 1, 8, z1 - 1, sl(CY, "top")); m.set(c, 7, 4, d.lantern()); table(m, c + 1, 5, 5, CY, chairs=("west",))
    gap = {(x, n - 1) for x in (c - 1, c, c + 1)}
    if level == 1:
        olive(m, 2, 10); jars(m, [(9, 8), (10, 8), (9, 10)])
    elif level == 2:
        pergola(m, 8, 9, 11, 11, CY); table(m, 9, 10, 1, CY, chairs=("west",)); drystone(m, 0, 9, n - 1, n - 1, gap=gap | {(x, 9) for x in range(1, n - 1)}); jars(m, [(2, 9), (3, 9)])
    else:
        drystone(m, 0, 8, n - 1, n - 1, gap=gap | {(x, 8) for x in range(1, n - 1)}); jars(m, [(1, 8), (2, 8), (10, 9), (11, 9)]); m.set(2, 1, 11, NS + "lavender"); m.set(10, 1, 11, NS + "lavender"); m.set(1, 1, 11, NS + "lavender"); m.set(11, 1, 11, NS + "lavender")
    return m, (c, 1, n - 2)


# ------------------------------------------------------------------------------------------------------- chieftain

def stronghold(level):
    """Seat of the chieftain: a hall beside a tower; later walls, loggia, a second tower and a paved court."""
    WX, WZ = 29, 25
    m = Model(WX, 34, WZ)
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    c = WX // 2
    x0, z0, x1, z1 = 8, 3, 21, 12
    two = level >= 3
    ground(m, c - 2, z1 + 1, c + 2, WZ - 1, YARD if level < 3 else PAVE)
    if level >= 4:
        ground(m, 2, z1 + 1, WX - 3, WZ - 2, PAVE)
    ground(m, x0, z0, x1, z1, PAVE)
    h = 9 if two else 5
    walls_box(m, x0, z0, x1, z1, 1, h if not two else 5)
    if two:
        masonry(m, x0, z0, x1, z1, 5, 5, [QUOIN]); m.fill(x0 + 1, 5, z0 + 1, x1 - 1, 5, z1 - 1, f"{CY}_planks")
        masonry(m, x0, z0, x1, z1, 6, h, [PLASTER] if level > 3 else RUBBLE, QUOIN)
    masonry(m, x0, z0, x1, z1, h + 1, h + 1, [NS + "polished_travertine"])
    top = slab_roof(m, x0, z0, x1, z1, h + 2, fill=[PLASTER] if level > 3 else RUBBLE)
    door(m, c, 1, z1, "dark_oak", hinge="left"); door(m, c + 1, 1, z1, "dark_oak", hinge="right")
    for s in (-1, 2):
        for q in (1, 2, 3):
            m.set(c + s, q, z1, QUOIN)
    m.set(c, 3, z1, st(BRICK, "west", "top")); m.set(c + 1, 3, z1, st(BRICK, "east", "top"))
    for x in (x0 + 2, x1 - 2):
        window(m, x, 2, z1, "south", CY, h=2, box=level > 1)
    for x in (x0 + 3, x1 - 3):
        window(m, x, 3, z0, "north", CY)
        if two:
            window(m, x, 7, z0, "north", CY, h=2); window(m, x, 7, z1, "south", CY, h=2, box=True)
    # ground floor: the feasting hall
    for x in range(x0 + 3, x1 - 2):
        if x not in (c, c + 1):
            m.set(x, 1, 7, sl(CY, "top")); m.set(x, 1, 6, st(CY, "south")); m.set(x, 1, 8, st(CY, "north"))
    for x in (x0 + 5, x1 - 5):
        put(m, x, 2, 7, MC + "candle[candles=3,lit=true,waterlogged=false]")
    m.set(c, 1, z0 + 1, st(MC + "dark_oak", "north")); m.set(c + 1, 1, z0 + 1, st(MC + "dark_oak", "north"))
    for x in range(c - 1, c + 3):
        put(m, x, 1, z0 + 2, MC + "blue_carpet")
    for z in range(6, z1):
        m.set(c, 1, z, MC + "blue_carpet"); m.set(c + 1, 1, z, MC + "cyan_carpet")
    for x, col in ((c - 2, "blue"), (c + 3, "blue"), (c, "white"), (c + 1, "white")):
        banner(m, x, 4, z0 + 1, col, "south")
    for z in (z0 + 1, z1 - 1):
        m.set(x0 + 1, 1, z, barrel()); m.set(x1 - 1, 1, z, pot())
    m.set(x0 + 2, 1, z0 + 1, chest()); m.set(x1 - 2, 1, z0 + 1, chest())
    hearth(m, x0 + 1, 9, QUOIN); hearth(m, x1 - 1, 9, QUOIN)
    for x in (x0 + 4, x1 - 4):
        m.set(x, 4, 7, SU + "rope_chandelier"); put(m, x, 5, 7, BEAM + "[axis=z]")
        for z in range(z0 + 1, z1):
            put(m, x, 5, z, BEAM + "[axis=z]")
    if two:
        furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 6, level)
        m.fill(x0 + 1, h + 1, z0 + 1, x1 - 1, h + 1, z1 - 1, sl(CY, "top"))
        for x in (x0 + 4, x1 - 4):
            m.set(x, h, 7, d.lantern())
    chimney(m, x1 - 1, z0, h + 2, top + 1)
    # tower(s)
    th = {1: 9, 2: 12, 3: 15, 4: 17, 5: 20}[level]
    floors = tuple(f for f in (5, 10, 15) if f < th - 2)
    cx, cz = tower(m, 1, 1, 7, 7, th, floors, 99 if level < 5 else 16)
    door(m, cx, 1, 7, "dark_oak"); m.set(cx, 3, 7, NS + "chiseled_travertine")
    for i, f in enumerate((0,) + floors):
        m.set(cx, f + 4 if f + 4 < th else th, cz, d.lantern()) if free(m, cx, f + 4, cz) else None
        jars(m, [(6, 2), (6, 6), (2, 6)], f + 1); put(m, 5, f + 1, 2, [chest(), MC + "fletching_table", MC + "bookshelf", MC + "smithing_table"][i])
    bed(m, 5, floors[-1] + 1, 4, "blue")
    beacon(m, 5, 3, th + 2)
    for q in range(th + 2, th + 8):
        m.set(6, q, 6, fence(CY))
    banner(m, 6, th + 7, 7, "blue", "south"); banner(m, cx, th - 1, 8, "blue", "south")
    if level >= 4:
        th2 = {4: 11, 5: 14}[level]
        bx, bz = tower(m, 22, 1, 27, 6, th2, (5,) if level == 4 else (5, 10), 99)
        door(m, bx, 1, 6, "dark_oak"); m.set(bx, 4, bz, d.lantern()); m.set(bx, 9, bz, d.lantern())
        jars(m, [(26, 2), (26, 5), (25, 2)]); beacon(m, bx, bz, th2 + 2); banner(m, bx, th2 - 1, 7, "blue", "south")
    if level >= 3:                                                     # loggia before the hall
        zt = z1 + 3
        for x in range(x0, x1 + 2):
            xx = min(x, x1)
            for z in range(z1 + 1, zt + 1):
                m.set(xx, 5, z, NS + "polished_travertine" if z == zt else NS + "travertine_tiles")
        for x in (x0, x0 + 4, x1 - 4, x1):
            for y in range(1, 5):
                m.set(x, y, zt, QUOIN)
            for y in (6, 7, 8):
                m.set(x, y, zt, wall(NS + "polished_travertine"))
        for a, b in ((x0, x0 + 4), (x0 + 4, x1 - 4), (x1 - 4, x1)):
            m.set(a + 1, 4, zt, st(BRICK, "west", "top")); m.set(b - 1, 4, zt, st(BRICK, "east", "top"))
            for x in range(a + 2, b - 1):
                m.set(x, 4, zt, sl(BRICK, "top"))
            for x in range(a + 1, b):
                m.set(x, 6, zt, wall(BRICK)); m.set(x, 9, zt, BEAM + "[axis=x]")
        for x in range(x0, x1 + 1):
            put(m, x, 9, zt, QUOIN)
            m.set(x, 10, zt, st(SLAB, "north")); m.set(x, 11, zt - 1, st(SLAB, "north")); m.set(x, 11, zt - 2, SLAB2)
            put(m, x, 10, zt - 1, sl(CY, "top")); put(m, x, 10, zt - 2, sl(CY, "top"))
        for z in (z1 + 1, z1 + 2):
            for x in (x0, x1):
                m.set(x, 6, z, wall(BRICK))
        door(m, c, 6, z1, "dark_oak"); m.set(c, 8, z1, NS + "chiseled_travertine")
        m.set(c, 4, zt - 1, d.lantern()); m.set(x0 + 2, 4, zt - 1, d.lantern()); m.set(x1 - 2, 4, zt - 1, d.lantern())
        for x in (x0 + 1, x1 - 1):
            m.set(x, 6, zt - 1, SU + "urn"); m.set(x, 1, z1 + 1, pot())
        for i in range(5):                                             # ladder stairs inside the hall to the upper floor
            m.set(x1 - 1, 1 + i, z0 + 3, f"{MC}ladder[facing=west,waterlogged=false]")
    # enclosure
    gap = {(x, WZ - 1) for x in range(c - 1, c + 3)} | {(x, 8) for x in range(1, WX - 1)}
    if level == 1:
        drystone(m, 0, 8, WX - 1, WZ - 1, gap=gap)
        olive(m, 5, 18); olive(m, 23, 18)
        jars(m, [(20, 13), (21, 13), (9, 13)])
    else:
        yard_wall(m, 0, 8, WX - 1, WZ - 1, DRY if level < 4 else RUBBLE, sl(BRICK) if level > 3 else sl(NS + "cobbled_travertine"),
                  gap=gap, h=2 if level < 4 else 3)
        for x in (c - 2, c + 3):
            for q in range(1, 6 if level > 2 else 4):
                m.set(x, q, WZ - 1, QUOIN); m.set(x + (-1 if x < c else 1), q, WZ - 1, QUOIN)
        if level > 2:
            for x in range(c - 3, c + 5):
                m.set(x, 6, WZ - 1, QUOIN); m.set(x, 7, WZ - 1, sl(SLAB2) if level == 3 else QUOIN if x % 2 else sl(BRICK))
            for x in range(c - 1, c + 3):
                m.set(x, 5, WZ - 1, st(BRICK, "west" if x == c - 1 else "east", "top") if x in (c - 1, c + 2) else sl(BRICK, "top"))
            banner(m, c - 2, 5, WZ - 1, "blue", "south")
        olive(m, 4, 19)
        if level < 4:
            olive(m, 23, 19)
        else:                                                          # cistern court with a warrior's trophy
            for x in range(21, 26):
                for z in range(16, 21):
                    e = x in (21, 25) or z in (16, 20)
                    m.set(x, 0, z, QUOIN if e else MC + "water[level=0]"); m.set(x, 1, z, sl(BRICK) if e else None)
            for x, z in ((21, 16), (25, 16), (21, 20), (25, 20)):
                m.set(x, 1, z, QUOIN); m.set(x, 2, z, d.lantern(False))
        if level == 5:
            m.set(23, 0, 18, QUOIN); m.set(23, 1, 18, NS + "chiseled_travertine"); m.set(23, 2, 18, wall(NS + "polished_travertine")); m.set(23, 3, 18, MC + "gold_block")
        for x in (c - 4, c + 5):
            m.set(x, 1, 21, QUOIN); m.set(x, 2, 21, campfire())
        jars(m, [(2, 10), (2, 11), (3, 10), (26, 10), (26, 11), (25, 10)])
    return m, (c, 1, WZ - 2)


# --------------------------------------------------------------------------------------------------- royal tombs

def royal_tombs():
    """Rock-cut royal tombs: three carved façades in a cliff, burial chambers behind, a fore-court with the votive ship."""
    WX, WZ = 33, 33
    m = Model(WX, 24, WZ)
    c = WX // 2
    ROCK = [NS + "travertine", MC + "stone", NS + "cobbled_travertine", NS + "travertine", MC + "andesite", NS + "light_gray_chalk"]
    FACE = [NS + "white_chalk"]
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)

    def height(x, z):
        n = math.sin(x * 0.9) * 0.9 + math.sin(z * 1.3 + x * 0.4) * 0.8 + math.cos(x * 0.37 + 2) * 1.3
        slope = min(1.0, (15 - z) / 4.0) if z < 15 else 0
        side = min(1.0, (min(x, WX - 1 - x) + 1) / 4.0)
        back = min(1.0, (z + 2) / 4.0)
        return int(round((12.5 + n) * slope * (0.35 + 0.65 * side) * back))

    for x in range(WX):
        for z in range(16):
            h = height(x, z)
            for y in range(0, h + 1):
                m.set(x, y, z, mix(ROCK, x, y, z))
            if h > 0:
                grass = mix([1, 0, 1], x, 99, z) and height(x, min(z + 1, 32)) >= h - 1
                if grass:
                    m.set(x, h, z, MC + "grass_block[snowy=false]")
                    put(m, x, h + 1, z, [AIR, MC + "short_grass", NS + "lavender", AIR][mix([0, 1, 2, 3], x, 7, z)]) if mix([0, 0, 1], x, 3, z) else None
    # cut the cliff back to a clean face
    zf = 11
    for x in range(3, WX - 3):
        for z in range(zf + 1, 17):
            for y in range(1, 20):
                m.set(x, y, z, AIR)
        for y in range(1, 13):
            if x in range(c - 6, c + 7) or y < 10:
                put(m, x, y, zf, mix(ROCK, x, y, zf)); put(m, x, y, zf - 1, mix(ROCK, x, y, zf - 1))
    # central façade: four engaged Ionic columns, architrave with shields, pediment
    a, b = c - 6, c + 6
    for x in range(a, b + 1):
        for y in range(1, 10):
            m.set(x, y, zf, mix(FACE, x, y, zf))
        m.set(x, 1, zf + 1, NS + "polished_travertine"); m.set(x, 1, zf + 2, st(NS + "polished_travertine", "north"))
        m.set(x, 8, zf + 1, NS + "polished_travertine"); m.set(x, 9, zf + 1, NS + "chiseled_travertine" if (x - a) % 2 == 0 else MC + "smooth_quartz")
        m.set(x, 10, zf + 1, sl(NS + "polished_travertine")); m.set(x, 10, zf, NS + "polished_travertine")
    for x in (a, a + 4, b - 4, b):
        m.set(x, 2, zf + 1, MC + "chiseled_quartz_block")
        for y in range(3, 7):
            m.set(x, y, zf + 1, MC + "quartz_pillar[axis=y]")
        m.set(x, 7, zf + 1, MC + "chiseled_quartz_block")
    for i in range(4):                                                 # pediment
        l, r = a + 2 * i, b - 2 * i
        for x in range(l, r + 1):
            m.set(x, 11 + i, zf, NS + "polished_travertine" if x in (l, l + 1, r, r - 1) else MC + "smooth_quartz")
            if x in (l, l + 1, r - 1, r):
                m.set(x, 11 + i, zf + 1, st(NS + "polished_travertine", "east" if x == l else "west") if x in (l, r) else NS + "polished_travertine")
    m.set(c, 12, zf, MC + "gold_block"); m.set(c, 14, zf + 1, NS + "polished_travertine"); m.set(c, 15, zf + 1, MC + "gold_block")
    m.set(c - 1, 11, zf, MC + "gold_block"); m.set(c + 1, 11, zf, MC + "gold_block")
    # blue bands behind the columns, door with steps
    for x in range(a + 1, b):
        if x not in (a + 4, b - 4) and abs(x - c) > 1:
            m.set(x, 7, zf, NS + "cyan_kaolin"); m.set(x, 2, zf, NS + "cyan_kaolin")
    for x in (a + 2, b - 2):
        banner(m, x, 5, zf + 1, "blue", "south")
    m.set(c, 2, zf, AIR); m.set(c, 3, zf, AIR)
    for s in (-1, 1):
        for y in (2, 3, 4):
            m.set(c + s, y, zf, NS + "travertine_bricks")
        m.set(c + s, 1, zf + 1, NS + "polished_travertine")
    m.set(c, 4, zf, NS + "chiseled_travertine")
    # burial chamber in the rock
    m.fill(c - 5, 2, 4, c + 5, 6, zf - 2, AIR)
    masonry(m, c - 6, 3, c + 6, zf - 1, 2, 6, DRESSED)
    m.fill(c - 5, 1, 4, c + 5, 1, zf - 2, NS + "travertine_tiles"); m.fill(c - 6, 7, 3, c + 6, 7, zf - 1, NS + "polished_travertine")
    door(m, c, 2, zf, "dark_oak"); m.set(c, 2, zf - 1, AIR); m.set(c, 3, zf - 1, AIR); m.set(c, 1, zf - 1, NS + "polished_travertine"); m.set(c, 1, zf, NS + "polished_travertine")
    for x in (c - 4, c, c + 4):                                         # three sarcophagi, the king's gilded
        z = 5
        mat = NS + "polished_travertine"
        m.set(x, 2, z, MC + "gold_block" if x == c else mat); m.set(x, 2, z + 1, mat)
        m.set(x, 3, z, st(mat, "south")); m.set(x, 3, z + 1, sl(mat))
        m.set(x, 2, z - 1, chest()); banner(m, x, 5, 4, "blue" if x != c else "white", "south")
    for x in (c - 2, c + 2):
        for y in range(2, 7):
            m.set(x, y, 7, MC + "quartz_pillar[axis=y]")
        m.set(x, 2, 4, MC + "decorated_pot[cracked=false,facing=south,waterlogged=false]"); m.set(x, 6, 5, d.lantern())
    for z in (6, 8):
        sconce(m, c - 5, 4, z, "east"); sconce(m, c + 5, 4, z, "west")
    for z in range(6, zf - 1):
        put(m, c, 2, z, MC + "blue_carpet")
    # side tombs: arched façade with two pilasters each, small chamber with an urn shelf
    for s in (-1, 1):
        o = c + s * 10
        for x in range(o - 2, o + 3):
            for y in range(1, 9):
                m.set(x, y, zf, DRESSED[0] if abs(x - o) == 2 else PLASTER)
                m.set(x, y, zf - 1, mix(ROCK, x, y, zf - 1))
            m.set(x, 7, zf + 1, st(BRICK, "north", "top")); m.set(x, 8, zf + 1, sl(BRICK)); m.set(x, 1, zf + 1, st(BRICK, "north"))
        for x in (o - 2, o + 2):
            m.set(x, 1, zf + 1, QUOIN)
            for y in range(2, 7):
                m.set(x, y, zf + 1, wall(NS + "polished_travertine"))
        m.fill(o - 1, 2, 6, o + 1, 4, zf - 1, AIR); m.fill(o - 1, 1, 6, o + 1, 1, zf - 1, NS + "travertine_tiles")
        for x in (o - 2, o + 2):
            for z in range(5, zf):
                for y in range(1, 6):
                    m.set(x, y, z, mix(ROCK, x, y, z))
        for x in range(o - 1, o + 2):
            for z in range(5, zf):
                m.set(x, 5, z, mix(ROCK, x, 5, z))
            for y in range(1, 6):
                m.set(x, y, 5, mix(ROCK, x, y, 5))
            m.set(x, 2, 6, SU + "urn"); m.set(x, 3, 6, None)
        door(m, o, 2, zf, "dark_oak"); m.set(o, 4, zf, NS + "chiseled_travertine")
        m.set(o - 1, 4, zf, st(BRICK, "west", "top")); m.set(o + 1, 4, zf, st(BRICK, "east", "top")); m.set(o, 6, zf, NS + "cyan_kaolin"); m.set(o, 5, zf, NS + "cyan_kaolin")
        m.set(o, 1, zf - 1, NS + "travertine_tiles"); m.set(o, 4, 8, d.lantern())
        m.set(o - 1, 2, 8, NS + "polished_travertine"); m.set(o - 1, 2, 9, NS + "polished_travertine"); m.set(o - 1, 3, 8, sl(NS + "polished_travertine")); m.set(o - 1, 3, 9, sl(NS + "polished_travertine"))
    # fire bowls on the cliff, trees
    for x in (5, WX - 6):
        h = height(x, 7)
        for y in range(h, h + 2):
            m.set(x, y, 7, QUOIN)
        m.set(x, h + 2, 7, campfire())
    olive(m, c + 3, 4, height(c + 3, 4) + 1)
    # fore-court, two terraces
    for x in range(2, WX - 2):
        for z in range(zf + 1, WZ - 1):
            if m.get(x, 0, z) != AIR:
                m.set(x, 0, z, mix(PAVE, x, 0, z) if abs(x - c) < 4 or z < 18 or z == WZ - 2 or x in (2, WX - 3) else GRASS)
    yard_wall(m, 1, 16, WX - 2, WZ - 1, DRESSED, sl(BRICK), gap={(x, WZ - 1) for x in range(c - 3, c + 4)} | {(x, 16) for x in range(2, WX - 2)}, h=1)
    for x in (c - 4, c + 4, 1, WX - 2):
        for y in (1, 2, 3):
            m.set(x, y, WZ - 1, QUOIN)
        m.set(x, 4, WZ - 1, sl(BRICK)) if x in (1, WX - 2) else m.set(x, 4, WZ - 1, campfire())
    for z in (19, 23, 27):                                              # avenue of stelae
        for s in (-1, 1):
            x = c + 4 * s
            m.set(x, 1, z, QUOIN); m.set(x, 2, z, NS + "chiseled_travertine"); m.set(x, 3, z, NS + "polished_travertine"); m.set(x, 4, z, sl(NS + "polished_travertine"))
    # votive ship (lembus) on a plinth in the west garden
    sx, sz = 7, 24
    for z in range(sz - 5, sz + 6):
        for x in range(sx - 1, sx + 2):
            m.set(x, 1, z, NS + "polished_travertine" if abs(z - sz) < 5 else st(BRICK, "south" if z < sz else "north"))
    P = CY
    for z in range(sz - 4, sz + 5):
        end = abs(z - sz) == 4
        m.set(sx, 2, z, f"{P}_planks")
        for s in (-1, 1):
            if not end:
                m.set(sx + s, 2, z, st(P, "east" if s < 0 else "west", "top")); m.set(sx + 2 * s, 3, z, st(P, "east" if s < 0 else "west", "top")) if abs(z - sz) < 3 else None
                m.set(sx + s, 3, z, sl(P)) if abs(z - sz) < 3 else m.set(sx + s, 3, z, f"{P}_planks")
        if not end:
            m.set(sx, 3, z, sl(P))
    for y, z, blk in ((3, sz + 4, f"{P}_planks"), (4, sz + 4, st(P, "north")), (3, sz + 5, st(P, "north", "top")), (4, sz + 5, fence(P)),
                      (3, sz - 4, f"{P}_planks"), (4, sz - 4, f"{P}_planks"), (5, sz - 4, st(P, "south")), (4, sz - 5, st(P, "south", "top")), (5, sz - 5, fence(P))):
        m.set(sx, y, z, blk)
    for y in range(3, 11):
        m.set(sx, y, sz, f"{NS}stripped_cypress_log[axis=y]" if y < 10 else fence(P))
    for x in range(sx - 3, sx + 4):
        m.set(x, 9, sz + 1, f"{NS}stripped_cypress_log[axis=x]")
        for y in range(5, 9):
            if abs(x - sx) < (4 if y > 5 else 3):
                m.set(x, y, sz + 1, MC + ("white_wool" if (x - sx) % 2 else "light_blue_wool"))
    for z in range(sz - 2, sz + 3, 2):
        for s in (-1, 1):
            m.set(sx + 3 * s, 4, z, None); put(m, sx + 2 * s, 4, z, fence(P))
    # reflecting basin and olives in the east garden
    for x in range(23, 30):
        for z in range(20, 27):
            e = x in (23, 29) or z in (20, 26)
            m.set(x, 0, z, QUOIN if e else MC + "water[level=0]")
            if e:
                m.set(x, 1, z, sl(BRICK))
    m.set(26, 0, 23, QUOIN); m.set(26, 1, 23, NS + "chiseled_travertine"); m.set(26, 2, 23, MC + "quartz_pillar[axis=y]"); m.set(26, 3, 23, MC + "gold_block")
    olive(m, 25, 29); olive(m, 5, 30)
    for z in range(18, 30, 3):
        put(m, 21, 1, z, NS + "lavender"); put(m, 11, 1, z, NS + "lavender")
    return m, (c, 1, WZ - 2)


PIECES = {f"house{l}": (lambda l=l: house(l)) for l in range(1, 6)}
PIECES.update({f"chief_tower{l}": (lambda l=l: stronghold(l)) for l in range(1, 6)})
PIECES.update({f"hut{l}": (lambda l=l: hut(l)) for l in range(1, 4)})
PIECES["royal_tombs"] = royal_tombs

if __name__ == "__main__":
    write(PIECES, "illyria")
