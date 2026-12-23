"""Carthaginian buildings: white cube houses with roof terraces (Kerkouane, the Byrsa quarter), the citadel of the
suffetes, the temple of Baal Hammon with its two free-standing pillars, dye works, elephant stable, sanctuary of
stelae, watchtower, palm garden and the well with the sign of Tanit.

    python3 tools/roma/peoples_punica.py
"""
from peoples_orient import *

LIME = [NS + "white_chalk", NS + "white_chalk", MC + "calcite", NS + "white_chalk"]
SAND = [MC + "sandstone", MC + "cut_sandstone", MC + "sandstone", MC + "smooth_sandstone"]
RED = NS + "red_kaolin"
PURPLE = NS + "purple_kaolin"
CUT, SMOOTH = MC + "cut_sandstone", MC + "smooth_sandstone"
SIGN = [MC + "terracotta", MC + "terracotta", NS + "red_kaolin_bricks", MC + "granite", MC + "terracotta", MC + "polished_granite"]     # red floor with white chips
PAVE = [SMOOTH, MC + "sandstone", CUT, SMOOTH]
YARD = [MC + "packed_mud", MC + "coarse_dirt", MC + "packed_mud", NS + "sandy_soil"]
P = Style(LIME, SAND, None, [SMOOTH, SMOOTH, MC + "sandstone"], CUT, SMOOTH, SIGN, CEDAR, ["purple", "red", "orange"], d.lantern)
W = 19
SAIL = ["purple", "white", "purple", "white", "yellow"]


def tanit(m, x, y, z, block=PURPLE, wall_=None):
    """The sign of Tanit on a wall: triangle, bar and disc (3 wide, 4 high)."""
    for dx in (-1, 0, 1):
        m.set(x + dx, y, z, block); m.set(x + dx, y + 2, z, block) if dx else m.set(x, y + 2, z, block)
    m.set(x, y + 1, z, block)
    m.set(x, y + 3, z, NS + "yellow_kaolin")


def band(m, x0, z0, x1, z1, y, block=RED):
    """Painted band round the foot or the top of a wall; leaves doors and windows alone."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and m.get(x, y, z) in LIME + SAND:
                m.set(x, y, z, block)


def gateway(m, x, z, y=1, wood="acacia"):
    """Door between two red posts under a projecting cornice (cavetto)."""
    door(m, x, y, z, wood)
    for s in (-1, 1):
        for q in range(3):
            m.set(x + s, y + q, z, RED if q < 2 else CUT)
    m.set(x, y + 2, z, MC + "chiseled_sandstone")
    for s in (-1, 0, 1):
        put(m, x + s, y + 3, z + 1, st(SMOOTH, "north", "top"))


def room(m, x0, z0, x1, z1, y, level):
    """What stands inside: beds, chests, oil jars, oven, low table, loom."""
    beds(m, P, [(x0, z0), (x1, z0)][: 1 + (level > 1)], y)
    put(m, x0 + 1, y, z0, chest()); put(m, x1 - 1, y, z0, MC + "loom[facing=south]") if level > 1 and x1 - x0 > 3 else None
    jars(m, [(x0, z1), (x1, z1), (x1, z1 - 1)][: 1 + level], y)
    if x1 - x0 >= 5:
        cx = (x0 + x1) // 2
        put(m, cx, y, z0, MC + "furnace[facing=south,lit=false]" if level < 3 else MC + "bookshelf")
        if z1 - z0 >= 4:
            table(m, cx, (z0 + z1) // 2 + 1, y, CEDAR)
    if level > 2:
        rug(m, x0 + 1, z0 + 1, x1 - 1, z0 + 2, y, "purple", "white")


def house(level):
    m = Model(W, 26, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    c = W // 2
    path(m, c - 1, {1: 9, 2: 11, 3: 12, 4: 13, 5: 14}[level], c + 1, W - 1, YARD if level < 3 else PAVE)
    [fishers_cube, two_cubes, terrace_house, court_house, tower_house][level - 1](m, c)
    return m, (c, 1, W - 2)


def fishers_cube(m, c):
    """One room, a sleeping roof, a mud oven in the yard."""
    x0, z0, x1, z1 = 5, 2, 13, 8
    top = cube(m, P, x0, z0, x1, z1, 1, 3, ceiling=False)
    gateway(m, c, z1)
    slit(m, x0, 2, 5); slit(m, x1, 2, 5); slit(m, 7, 2, z0); slit(m, 11, 2, z0)
    room(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 1)
    m.set(c, 3, 5, d.lantern())
    outer_stairs(m, P, 14, 8, "north", 4)
    for x in (14, 15):
        for z in (3, 4):
            m.set(x, 4, z, CUT)
            for q in (1, 2, 3):
                m.set(x, q, z, mix(LIME, x, q, z))
    parapet(m, P, x0, z0, x1, z1, top, gap={(x1, 3), (x1, 4)}, horns=False)
    canopy(m, 6, 3, 9, 5, top, ["orange", "white"], CEDAR)
    rug(m, 7, 4, 8, 5, top, "brown", "orange"); jars(m, [(12, 7), (11, 7)], top)
    # yard: oven, nets on a rack, pots, palm
    path(m, 1, 10, 6, 15, YARD); path(m, 12, 10, 17, 14, YARD)
    for x, z in ((2, 12), (3, 12), (2, 13), (3, 13)):
        m.set(x, 1, z, MC + "packed_mud")
    m.set(3, 1, 13, MC + "furnace[facing=south,lit=true]"); m.set(2, 2, 12, sl(MC + "mud_brick")); m.set(3, 2, 12, sl(MC + "mud_brick")); m.set(2, 2, 13, sl(MC + "mud_brick")); m.set(3, 2, 13, sl(MC + "mud_brick"))
    for x in (13, 16):
        m.set(x, 1, 12, fence(CEDAR)); m.set(x, 2, 12, fence(CEDAR))
    for x in (14, 15):
        m.set(x, 2, 12, fence(CEDAR)); m.set(x, 1, 12, MC + "cobweb")
    jars(m, [(4, 9), (5, 9), (14, 10)])
    palm(m, 3, 5, h=6)


def two_cubes(m, c):
    """A higher and a lower cube, awning before the door, a walled yard."""
    top = cube(m, P, 3, 1, 10, 9, 1, 4)
    low = cube(m, P, 11, 3, 16, 9, 1, 3, ceiling=False)
    gateway(m, 7, 9); m.set(11, 1, 6, None); m.set(11, 2, 6, None); m.set(10, 1, 6, None); m.set(10, 2, 6, None); m.set(11, 0, 6, SIGN[0])
    window(m, 5, 2, 9, "south", CEDAR); window(m, 14, 2, 9, "south", CEDAR)
    for z in (4, 7):
        slit(m, 3, 3, z)
    slit(m, 6, 3, 1); slit(m, 16, 2, 6)
    room(m, 4, 2, 9, 8, 1, 2); m.set(6, 3, 5, d.lantern())
    jars(m, [(12, 4), (13, 4), (14, 4), (15, 4), (15, 5)]); m.set(15, 1, 8, MC + "composter[level=5]"); m.set(13, 3, 6, d.lantern())
    m.set(12, 1, 8, None); ladder(m, 12, 8, 1, 4, "north"); hatch(m, 12, 4, 8, CEDAR, "north")
    parapet(m, P, 3, 1, 10, 9, top); parapet(m, P, 11, 3, 16, 9, low, gap={(11, z) for z in range(3, 10)})
    # from the lower to the higher roof
    ladder(m, 11, 6, low, top - 1, "east"); m.set(10, top, 6, None)
    canopy(m, 13, 4, 15, 7, low, ["purple", "white"], CEDAR, h=4); rug(m, 13, 5, 15, 6, low, "red", "orange")
    band(m, 3, 1, 10, 9, 1); band(m, 11, 3, 16, 9, 1)
    for i, x in enumerate(range(5, 10)):
        put(m, x, 4, 10, f"{SU}awning_{['purple', 'white'][i % 2]}[bottom=true,facing=south,slanted=true]")
    path(m, 2, 11, 16, 16, YARD)
    path(m, 7, 10, 8, 14, PAVE)
    yard_wall(m, 1, 11, 17, W - 2, SAND, sl(SMOOTH), gap={(x, W - 2) for x in (c - 1, c, c + 1)} | {(x, 11) for x in range(2, 17)})
    palm(m, 4, 14, h=7); palm(m, 14, 14, h=5, lean=1)
    garden(m, 11, 12, 13, 13, crops=("wheat[age=7]", "carrots[age=6]"))
    jars(m, [(3, 11), (2, 12), (16, 12), (16, 11)]); m.set(5, 1, 11, st(CEDAR, "north")); m.set(4, 1, 11, st(CEDAR, "north"))


def terrace_house(m, c):
    """Two storeys round a corner: shop below, living rooms above, a wide terrace with sails."""
    a = cube(m, P, 2, 1, 16, 10, 1, 4)
    b = cube(m, P, 2, 1, 9, 10, a, 3, ceiling=False)
    gateway(m, 5, 10)
    # shop with a counter to the street
    for x in range(11, 15):
        m.set(x, 1, 10, f"{CEDAR}_planks"); m.set(x, 2, 10, None); m.set(x, 3, 10, None); m.set(x, 4, 10, f"{CEDAR}_log[axis=x]")
        put(m, x, 4, 11, f"{SU}awning_{['purple', 'yellow'][x % 2]}[bottom=true,facing=south,slanted=true]")
    for i, x in enumerate(range(11, 15)):
        m.set(x, 2, 10, [pot(), MC + "white_carpet", SU + "jar[light_level=0,waterlogged=false]" if False else pot(), MC + "purple_carpet"][i])
    for y in range(1, 5):                                                # wall between shop and house, with a door
        for z in range(2, 10):
            m.set(10, y, z, mix(LIME, 10, y, z))
    door(m, 10, 1, 6, "acacia", facing="east")
    room(m, 3, 2, 9, 9, 1, 3); m.set(6, 4, 6, d.lantern()); m.set(13, 4, 6, d.lantern())
    for x in (12, 13, 14, 15):
        put(m, x, 1, 2, [MC + "loom[facing=south]", MC + "purple_wool", MC + "magenta_wool", barrel()][x - 12])
    put(m, 12, 2, 2, None); put(m, 13, 2, 2, MC + "white_wool"); jars(m, [(15, 4), (15, 5)])
    # stairs inside to the upper floor
    for z in range(6, 10):
        m.set(3, 5, z, None)
    for i in range(5):
        for q in range(1, 1 + i):
            m.set(3, q, 9 - i, mix(LIME, 3, q, 9 - i))
        m.set(3, 1 + i, 9 - i, st(SMOOTH, "north"))
    m.set(4, 1, 9, None)
    for z in range(6, 10):
        put(m, 4, a, z, fence(CEDAR))
    beds(m, P, [(8, 2), (6, 2)], a); put(m, 7, a, 2, chest()); put(m, 4, a, 2, MC + "bookshelf"); rug(m, 6, 5, 8, 7, a, "purple", "yellow"); m.set(6, a + 2, 6, d.lantern())
    door(m, 9, a, 6, "acacia", facing="east")
    for z in (4, 8):
        window(m, 2, a + 1, z, "west", CEDAR); window(m, 2, 2, z - 1, "west", CEDAR)
    window(m, 6, a + 1, 10, "south", CEDAR, box=True); window(m, 4, a + 1, 10, "south", CEDAR); window(m, 8, 2, 10, "south", CEDAR)
    slit(m, 16, 3, 4); slit(m, 16, 3, 7); slit(m, 5, a + 1, 1); slit(m, 13, 3, 1)
    parapet(m, P, 2, 1, 16, 10, a, gap={(x, z) for x in range(2, 10) for z in range(0, 11)}); parapet(m, P, 2, 1, 9, 10, b)
    ladder(m, 10, 3, a, b - 1, "east"); m.set(9, b, 3, None)
    canopy(m, 11, 3, 15, 7, a, SAIL, CEDAR, h=4)
    table(m, 13, 5, a, CEDAR); sit(m, 13, a, 3, "south", CEDAR); palm_tub(m, 15, a, 9)
    band(m, 2, 1, 16, 10, 1); band(m, 2, 1, 9, 10, b - 2, PURPLE)
    front_yard(m, c)


def palm_tub(m, x, y, z):
    m.set(x, y, z, MC + "terracotta"); m.set(x, y + 1, z, NS + "flaxen_fern") if False else m.set(x, y + 1, z, MC + "fern")


def front_yard(m, c, z0=12):
    path(m, 1, z0, W - 2, W - 2, PAVE)
    yard_wall(m, 0, z0, W - 1, W - 1, SAND, sl(SMOOTH), gap={(x, W - 1) for x in (c - 1, c, c + 1)} | {(x, z0) for x in range(1, W - 1)})
    for x in (c - 2, c + 2):
        for q in (1, 2, 3):
            m.set(x, q, W - 1, CUT)
        m.set(x, 4, W - 1, d.lantern(False))
    palm(m, 3, 15, h=7); palm(m, 15, 15, h=6, lean=-1)
    pool(m, 11, 13, 13, 15, CUT, SMOOTH) if z0 <= 12 else None
    jars(m, [(1, z0 + 1), (1, z0 + 2), (17, z0 + 1), (17, z0 + 2)])
    sit(m, 5, 1, 13, "south", SMOOTH); sit(m, 6, 1, 13, "south", SMOOTH)


def court_house(m, c):
    """Rooms on three sides of a small court with a cistern; upper storey with a gallery."""
    a = cube(m, P, 1, 1, 17, 12, 1, 4, ceiling=False)
    cx0, cz0, cx1, cz1 = 7, 5, 11, 9                                     # the court, open to the sky
    for x in range(cx0 - 1, cx1 + 2):
        for z in range(cz0 - 1, cz1 + 2):
            e = x in (cx0 - 1, cx1 + 1) or z in (cz0 - 1, cz1 + 1)
            for y in range(1, 5):
                m.set(x, y, z, mix(LIME, x, y, z) if e else None)
            if not e:
                m.set(x, 5, z, None); m.set(x, 0, z, mix(SIGN, x, 0, z))
    b = cube(m, P, 1, 1, 17, 4, a, 3, ceiling=False)
    for x in (1, 17):
        pass
    gateway(m, c, 12)
    for z in (10, 11, 12):                                                # passage from the street into the court
        for s in (-1, 1):
            for y in range(1, 5):
                if z < 12:
                    m.set(c + s, y, z, mix(LIME, c + s, y, z))
        if z < 12:
            for y in (1, 2, 3):
                m.set(c, y, z, None)
            m.set(c, 0, z, SIGN[0])
    m.set(c, 4, 11, RED)
    m.set(6, 1, 7, None); m.set(6, 2, 7, None); m.set(12, 1, 7, None); m.set(12, 2, 7, None); m.set(c, 1, 4, None); m.set(c, 2, 4, None)
    for p in ((6, 7), (12, 7), (c, 4)):
        door(m, p[0], 1, p[1], "acacia", facing="east" if p[0] == 6 else "west" if p[0] == 12 else "south")
    # cistern in the court
    m.set(c, 0, 7, MC + "water[level=0]")
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx or dz:
                m.set(c + dx, 1, 7 + dz, sl(SMOOTH)); m.set(c + dx, 0, 7 + dz, CUT)
    palm_tub(m, cx0, 1, cz0); palm_tub(m, cx1, 1, cz0)
    room(m, 2, 2, 5, 11, 1, 3); room(m, 13, 2, 16, 11, 1, 2)
    for x in range(7, 12):
        put(m, x, 1, 2, [MC + "bookshelf", chest(), MC + "lectern[facing=south,has_book=false,powered=false]", chest(), MC + "bookshelf"][x - 7])
    for x, z in ((3, 7), (15, 7), (c, 3)):
        m.set(x, 4, z, d.lantern())
    # up to the roof terrace
    ladder(m, 16, 11, 1, a - 1, "north"); hatch(m, 16, a - 1, 11, CEDAR, "north"); put(m, 15, 1, 11, None)
    # upper rooms along the back
    for x in (4, 14):
        door(m, x, a, 4, "acacia"); window(m, x + (2 if x < 9 else -2), a + 1, 4, "south", CEDAR)
    beds(m, P, [(2, 2), (16, 2)], a); m.set(3, a, 2, chest()); m.set(15, a, 2, chest()); table(m, 9, 2, a, CEDAR); rug(m, 6, 2, 12, 3, a, "purple", "white"); m.set(9, a + 2, 2, d.lantern())
    for x in (3, 6, 12, 15):
        window(m, x, a + 1, 1, "north", CEDAR); slit(m, x, 3, 1)
    for z in (4, 8):
        window(m, 1, 2, z, "west", CEDAR); window(m, 17, 2, z, "east", CEDAR)
    window(m, 4, 2, 12, "south", CEDAR, box=True); window(m, 14, 2, 12, "south", CEDAR, box=True)
    parapet(m, P, 1, 1, 17, 12, a, gap={(x, z) for x in range(0, 18) for z in range(0, 5)}); parapet(m, P, 1, 1, 17, 4, b)
    for x in range(cx0 - 1, cx1 + 2):                                     # railing round the light well
        for z in range(cz0 - 1, cz1 + 2):
            if (x in (cx0 - 1, cx1 + 1) or z in (cz0 - 1, cz1 + 1)) and z > 4:
                put(m, x, a, z, fence(CEDAR))
    canopy(m, 2, 6, 5, 10, a, SAIL, CEDAR, h=4); rug(m, 2, 7, 4, 9, a, "red", "yellow")
    ladder(m, 5, 5, a, b - 1, "south"); m.set(5, b, 4, None)
    band(m, 1, 1, 17, 12, 1); band(m, 1, 1, 17, 4, b - 2, PURPLE)
    tanit(m, 6, 0, 0) if False else None
    front_yard(m, c, 13)


def tower_house(m, c):
    """House of a merchant prince: three and four storeys, stepped terraces, balcony, purple bands."""
    a = cube(m, P, 1, 1, 17, 12, 1, 4)
    b = cube(m, P, 1, 1, 17, 8, a, 4)
    e = cube(m, P, 5, 1, 13, 8, b, 4)
    t = cube(m, P, 5, 1, 9, 5, e, 3, ceiling=False)
    gateway(m, c, 12)
    for s in (-1, 1):                                                    # porch on two pillars
        for q in range(1, 4):
            m.set(c + 2 * s, q, 14, CUT if q in (1, 3) else SMOOTH)
        for x in range(c - 2, c + 3):
            m.set(x, 4, 14, st(SMOOTH, "north", "top")); m.set(x, 4, 13, CUT); m.set(x, 5, 13, sl(SMOOTH)); m.set(x, 5, 14, sl(SMOOTH))
    # ground floor: hall, two side rooms
    for y in range(1, 5):
        for z in range(2, 12):
            for x in (6, 12):
                m.set(x, y, z, mix(LIME, x, y, z))
    for x, f in ((6, "east"), (12, "west")):
        door(m, x, 1, 9, "acacia", facing=f)
    room(m, 2, 2, 5, 11, 1, 3); room(m, 13, 2, 16, 11, 1, 3)
    for x in range(7, 12):
        for z in range(2, 12):
            m.set(x, 0, z, PURPLE if (x in (7, 11) or z in (2, 11)) else SMOOTH if (x + z) % 2 else NS + "yellow_kaolin")
    m.set(9, 1, 2, st(CEDAR, "north")); m.set(8, 1, 2, MC + "purple_wool"); m.set(10, 1, 2, MC + "purple_wool"); banner(m, 9, 3, 2, "purple", "south")
    for x, z in ((9, 7), (4, 7), (14, 7)):
        m.set(x, 4, z, d.lantern())
    ladder(m, 5, 11, 1, a - 1, "north"); hatch(m, 5, a - 1, 11, CEDAR, "north"); m.set(5, 1, 10, None); m.set(4, 1, 11, None)
    # first floor
    door(m, 12, a, 8, "acacia")
    room(m, 13, 2, 16, 7, a, 3); beds(m, P, [(2, 2), (3, 2)], a); m.set(4, a, 2, chest()); table(m, 9, 4, a, CEDAR); rug(m, 7, 2, 11, 5, a, "purple", "yellow")
    for x in (4, 9, 14):
        m.set(x, a + 3, 5, d.lantern())
    m.set(6, a, 6, None); ladder(m, 6, 7, a, b - 1, "north"); hatch(m, 6, b - 1, 7, CEDAR, "north")
    # second floor
    door(m, 13, b, 4, "acacia", facing="east"); door(m, 5, b, 4, "acacia", facing="west")
    beds(m, P, [(6, 2)], b); m.set(7, b, 2, chest()); m.set(8, b, 2, MC + "bookshelf"); m.set(9, b, 2, MC + "bookshelf"); m.set(11, b, 2, MC + "enchanting_table"); m.set(9, b + 3, 4, d.lantern())
    ladder(m, 12, 2, b, e - 1, "west"); hatch(m, 12, e - 1, 2, CEDAR, "west")
    door(m, 9, e, 3, "acacia", facing="east"); table(m, 7, 3, e, CEDAR); m.set(7, e + 2, 3, d.lantern())
    # windows
    for z in (4, 7):
        for x, f in ((1, "west"), (17, "east")):
            window(m, x, 2, z, f, CEDAR); window(m, x, a + 1, z, f, CEDAR, box=z == 4)
    for x in (3, 15):
        window(m, x, 2, 12, "south", CEDAR, box=True); window(m, x, a + 1, 8, "south", CEDAR); window(m, x, a + 1, 1, "north", CEDAR)
    for x in (7, 11):
        window(m, x, b + 1, 8, "south", CEDAR, box=True); window(m, x, b + 1, 1, "north", CEDAR)
    window(m, 9, b + 1, 8, "south", CEDAR); slit(m, 5, e + 1, 3); slit(m, 7, e + 1, 5)
    parapet(m, P, 1, 1, 17, 12, a, gap={(x, z) for x in range(0, 18) for z in range(0, 9)})
    parapet(m, P, 1, 1, 17, 8, b, gap={(x, z) for x in range(5, 14) for z in range(0, 9)})
    parapet(m, P, 5, 1, 13, 8, e, gap={(x, z) for x in range(5, 10) for z in range(0, 6)}); parapet(m, P, 5, 1, 9, 5, t)
    canopy(m, 9, 9, 15, 11, a, SAIL, CEDAR, h=4); sit(m, 11, a, 11, "north", CEDAR); palm_tub(m, 2, a, 10)
    canopy(m, 14, 3, 16, 6, b, ["purple", "yellow"], CEDAR, h=4); palm_tub(m, 2, b, 6); palm_tub(m, 2, b, 2)
    for y in (4, b - 2, e - 2):
        band(m, 1, 1, 17, 12, y, PURPLE); band(m, 1, 1, 17, 8, y, PURPLE); band(m, 5, 1, 13, 8, y, PURPLE)
    band(m, 1, 1, 17, 12, 1)
    front_yard(m, c, 13)
    for s in (-1, 1):
        for q in range(1, 5):
            m.set(c + 2 * s, q, 14, CUT if q in (1, 3) else SMOOTH if q < 4 else st(SMOOTH, "north", "top"))


def hut(level):
    """Quarters of craftsmen: small cubes sharing walls."""
    n = 13
    m = Model(n, 16, n)
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS)
    c = n // 2
    path(m, c - 1, 8, c + 1, n - 1, YARD)
    x0, x1, z1 = {1: (3, 9, 7), 2: (2, 10, 7), 3: (1, 11, 8)}[level]
    top = cube(m, P, x0, 1, x1, z1, 1, 3 + (level > 1), ceiling=level > 1)
    gateway(m, c, z1)
    room(m, x0 + 1, 2, x1 - 1, z1 - 1, 1, level)
    m.set(c, 3 + (level > 1), 4, d.lantern())
    slit(m, x0, 2, 4); slit(m, x1, 2, 4)
    for x in (c - 2, c + 2):
        window(m, x, 2, z1, "south", CEDAR) if level > 1 else slit(m, x, 2, z1)
    ladder(m, x1 - 1, z1 - 1, 1, top - 1, "north"); hatch(m, x1 - 1, top - 1, z1 - 1, CEDAR, "north")
    if level < 3:
        parapet(m, P, x0, 1, x1, z1, top, horns=level > 1)
        canopy(m, x0 + 1, 2, x0 + 3, 4, top, [["orange", "white"], ["red", "white"]][level - 1], CEDAR); jars(m, [(x0 + 1, z1 - 1)], top)
    else:
        up = cube(m, P, x0, 1, 7, z1, top, 3, ceiling=False)
        parapet(m, P, x0, 1, x1, z1, top, gap={(x, z) for x in range(x0, 8) for z in range(0, 10)}); parapet(m, P, x0, 1, 7, z1, up)
        door(m, 7, top, 4, "acacia", facing="east"); window(m, 4, top + 1, z1, "south", CEDAR, box=True); window(m, x0, top + 1, 4, "west", CEDAR)
        beds(m, P, [(2, 2), (4, 2)], top); m.set(3, top, 2, chest()); rug(m, 3, 5, 5, 6, top, "red", "yellow"); m.set(4, top + 2, 4, d.lantern())
        canopy(m, 8, 2, 10, 5, top, ["purple", "white"], CEDAR, h=3)
        ladder(m, 8, 7, top, up - 1, "east"); m.set(7, up, 7, None)
        band(m, x0, 1, 7, z1, up - 2, PURPLE)
    band(m, x0, 1, x1, z1, 1)
    jars(m, [(1, 9), (2, 9), (11, 9)]); palm(m, 11, 11, h=5) if level > 1 else m.set(10, 1, 10, MC + "dead_bush")
    m.set(2, 1, 11, st(CEDAR, "north"))
    return m, (c, 1, n - 2)


def byrsa(level):
    """The citadel of the suffetes: a stepped fortress palace that grows from a watch house to the Byrsa."""
    WX, WZ = 31, 29
    m = Model(WX, 36, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    path(m, c - 1, 12, c + 1, WZ - 1, PAVE)
    w = [6, 7, 9, 11, 12][level - 1]                                       # half width of the main block
    z1 = [11, 12, 13, 14, 15][level - 1]
    x0, x1 = c - w, c + w
    a = cube(m, P, x0, 2, x1, z1, 1, 5)
    for x in range(x0, x1 + 1):                                            # battered foot of dressed stone
        for z in (2, z1):
            for y in (1, 2):
                m.set(x, y, z, mix(SAND, x, y, z))
    for z in range(2, z1 + 1):
        for x in (x0, x1):
            for y in (1, 2):
                m.set(x, y, z, mix(SAND, x, y, z))
    # great gate
    for x in range(c - 2, c + 3):
        for y in range(1, 6):
            m.set(x, y, z1, RED if abs(x - c) == 2 else CUT if y == 4 else MC + "chiseled_sandstone" if y == 5 else None)
    for s in (-1, 0, 1):
        m.set(c + s, 4, z1, f"{CEDAR}_log[axis=x]")
    for s, hinge in ((-1, "left"), (1, "right")):
        door(m, c + s, 1, z1, "acacia", hinge=hinge); m.set(c + s, 3, z1, CUT)
    m.set(c, 3, z1, CUT); door(m, c, 1, z1, "acacia")
    # hall with two rows of cedar pillars, throne at the back
    for x in range(x0 + 1, x1):
        for z in range(3, z1):
            m.set(x, 0, z, PURPLE if abs(x - c) == 2 else SMOOTH if abs(x - c) < 2 else mix(SIGN, x, 0, z))
    for z in range(4, z1 - 1, 3):
        for s in (-3, 3):
            for y in range(1, 6):
                m.set(c + s, y, z, f"{CEDAR}_log[axis=y]" if 1 < y < 5 else CUT)
    for x in (c - 1, c, c + 1):
        m.set(x, 1, 3, SMOOTH); m.set(x, 1, 4, st(SMOOTH, "north"))
    m.set(c, 2, 3, st(CEDAR, "north")); m.set(c - 1, 2, 3, MC + "purple_wool"); m.set(c + 1, 2, 3, MC + "purple_wool")
    banner(m, c, 4, 3, "purple", "south"); banner(m, c - 2, 4, 3, "yellow", "south"); banner(m, c + 2, 4, 3, "yellow", "south")
    for z in range(5, z1):
        put(m, c, 1, z, MC + "purple_carpet")
    for s in (-1, 1):
        beds(m, P, [(c + s * (w - 1), 3)], 1); put(m, c + s * (w - 1), 1, 6, chest("east" if s < 0 else "west")); put(m, c + s * (w - 1), 1, 7, barrel()); put(m, c + s * (w - 1), 1, 8, pot())
        put(m, c + s * (w - 1), 1, z1 - 1, SU + "urn")
        m.set(c + s * 3, 4, 5, m.get(c + s * 3, 4, 5)); put(m, c + s * (w - 2), 5, 6, d.lantern()); put(m, c + s * (w - 2), 5, z1 - 2, d.lantern())
        for z in range(5, z1 - 1, 3):
            window(m, x0 if s < 0 else x1, 3, z, "west" if s < 0 else "east", CEDAR)
    put(m, c, 5, 7, CHANDELIER) if level > 2 else put(m, c, 5, 7, d.lantern())
    for x in range(x0 + 2, x1 - 1, 3):
        if abs(x - c) > 3:
            window(m, x, 3, z1, "south", CEDAR, box=level > 2)
    # way up
    ladder(m, x1 - 1, z1 - 2, 1, a - 1, "west"); hatch(m, x1 - 1, a - 1, z1 - 2, CEDAR, "west")
    put(m, x1 - 1, 1, z1 - 2, None)
    parapet(m, P, x0, 2, x1, z1, a)
    band(m, x0, 2, x1, z1, 5, PURPLE)
    tanit(m, c, a, z1) if False else None
    if level > 1:                                                          # second storey, set back
        X0, X1, Z1 = x0 + 2, x1 - 2, z1 - 3
        b = cube(m, P, X0, 2, X1, Z1, a, 4)
        door(m, c, a, Z1, "acacia")
        for s in (-1, 1):
            m.set(c + s, a, Z1, RED); m.set(c + s, a + 1, Z1, RED)
        m.set(c, a + 2, Z1, MC + "chiseled_sandstone")
        for x in range(X0 + 2, X1 - 1, 3):
            if abs(x - c) > 1:
                window(m, x, a + 1, Z1, "south", CEDAR)
            window(m, x, a + 1, 2, "north", CEDAR)
        room(m, X0 + 1, 3, X1 - 1, Z1 - 1, a, 3); m.set(c, a + 3, 5, d.lantern())
        for x in range(X0 + 1, X1, 2):
            put(m, x, a, Z1 - 1, None)
        parapet(m, P, x0, 2, x1, z1, a); parapet(m, P, X0, 2, X1, Z1, b); band(m, X0, 2, X1, Z1, b - 2, PURPLE)
        ladder(m, X1 - 1, Z1 - 1, a, b - 1, "north"); hatch(m, X1 - 1, b - 1, Z1 - 1, CEDAR, "north")
        canopy(m, x0 + 3, Z1 + 1, x0 + 6, z1 - 1, a, SAIL, CEDAR, h=4) if level > 2 else None
        if level > 2:                                                      # third storey: the prince's rooms with a loggia
            Y0, Y1, V1 = X0 + 3, X1 - 3, Z1 - 2
            e = cube(m, P, Y0, 2, Y1, V1, b, 4)
            for x in range(Y0 + 1, Y1):
                if (x - Y0) % 2:
                    for y in (b, b + 1, b + 2):
                        m.set(x, y, V1, None)
                    m.set(x, b, V1, RED); m.set(x, b + 1, V1, PANE); m.set(x, b + 2, V1, PANE)
            m.set(c, b + 2, V1, CUT); door(m, c, b, V1, "acacia")
            beds(m, P, [(Y0 + 1, 3)], b); put(m, Y0 + 2, b, 3, chest()); put(m, Y1 - 1, b, 3, MC + "bookshelf"); rug(m, c - 1, 4, c + 1, 6, b, "purple", "yellow"); m.set(c, b + 3, 5, d.lantern())
            parapet(m, P, Y0, 2, Y1, V1, e); band(m, Y0, 2, Y1, V1, e - 2, RED)
            ladder(m, Y1 - 1, V1 - 1, b, e - 1, "north"); hatch(m, Y1 - 1, e - 1, V1 - 1, CEDAR, "north")
            m.set(c, e, 4, CUT); m.set(c, e + 1, 4, CUT); m.set(c, e + 2, 4, campfire())
    # curtain wall and towers round the court
    if level > 1:
        h = 3 + (level > 3)
        for x in range(1, WX - 1):
            for z in range(16 if level < 5 else 17, WZ - 1):
                if m.get(x, 0, z) == GRASS:
                    m.set(x, 0, z, mix(PAVE + YARD, x, 0, z))
        yard_wall(m, 0, 16, WX - 1, WZ - 1, SAND, sl(SMOOTH), gap={(x, WZ - 1) for x in range(c - 1, c + 2)} | {(x, 16) for x in range(1, WX - 1)}, h=h)
        for s in (-1, 1):                                                  # gate pillars with bronze-capped tops
            for y in range(1, h + 4):
                m.set(c + 2 * s, y, WZ - 1, CUT if y in (1, h + 3) else SMOOTH)
            m.set(c + 2 * s, h + 4, WZ - 1, MC + "gold_block" if level > 3 else campfire())
        for x in (c - 1, c, c + 1):
            m.set(x, h + 1, WZ - 1, CUT); m.set(x, h + 2, WZ - 1, sl(SMOOTH))
    if level > 3:
        for s in (-1, 1):
            tx = 2 if s < 0 else WX - 7
            t = cube(m, P, tx, 18, tx + 4, 22, 1, 7, ceiling=False) if level < 5 else cube(m, P, tx, 18, tx + 4, 22, 1, 9, ceiling=False)
            parapet(m, P, tx, 18, tx + 4, 22, t)
            door(m, tx + 2, 1, 22, "acacia"); ladder(m, tx + 1, 19, 1, t - 1, "south"); hatch(m, tx + 1, t - 1, 19, CEDAR)
            band(m, tx, 18, tx + 4, 22, t - 3, PURPLE); jars(m, [(tx + 3, 19), (tx + 3, 20)]); m.set(tx + 2, 5, 20, d.lantern()); m.set(tx + 2, 6, 20, MC + "chain[axis=y,waterlogged=false]"); m.set(tx + 2, 7, 20, MC + "chain[axis=y,waterlogged=false]")
            if level == 5:
                m.set(tx + 2, 8, 20, MC + "chain[axis=y,waterlogged=false]"); m.set(tx + 2, 9, 20, MC + "chain[axis=y,waterlogged=false]")
            for z in (20,):
                slit(m, tx if s < 0 else tx + 4, 4, z); slit(m, tx + 2, 5, 22)
    for s in (-1, 1):
        palm(m, c + 5 * s, 20 if level > 1 else 16, h=7, lean=-s if level > 2 else 0)
        palm(m, c + 5 * s, 25, h=6) if level > 2 else None
    if level > 2:
        for s in (-1, 1):
            x = c + 8 * s
            pool(m, min(x, x + 3 * s), 23, max(x, x + 3 * s), 26, CUT, SMOOTH)
    return m, (c, 1, WZ - 2)


def baal_temple():
    """Temple of Baal Hammon: podium, open court with the altar, three rooms one behind the other, two great pillars before the porch."""
    WX, WZ = 25, 37
    m = Model(WX, 30, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    path(m, 1, 21, WX - 2, WZ - 2, PAVE)
    # podium two blocks high under the house of the god
    x0, x1, z0, z1 = 4, 20, 1, 18
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0, z1 + 2):
            for y in (1, 2):
                m.set(x, y, z, mix(SAND, x, y, z))
            m.set(x, 2, z, SMOOTH)
    for x in range(c - 3, c + 4):
        for i in range(2):
            m.set(x, 1 + i, z1 + 3 - i, st(SMOOTH, "north"))
            m.set(x, 1, z1 + 2, CUT) if i else None
    # walls: porch open to the south, hall, holy of holies
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = x in (x0, x1) or z in (z0, 5) or z == 13 or (z == z1 and abs(x - c) > 3)
            for y in range(3, 13):
                if e:
                    m.set(x, y, z, mix(LIME, x, y, z))
            m.set(x, 2, z, PURPLE if x in (x0 + 1, x1 - 1) else mix(SIGN, x, 2, z))
            m.set(x, 13, z, CUT if x in (x0, x1) or z in (z0, z1) else SMOOTH)
    for y in range(3, 9):                                                  # openings on the axis
        for x in (c - 1, c, c + 1):
            m.set(x, y, 13, None)
            m.set(x, y, 5, None) if y < 7 else None
    for x in (c - 2, c + 2):
        for y in range(3, 10):
            m.set(x, y, 13, RED)
        for y in range(3, 8):
            m.set(x, y, 5, PURPLE)
    for x in range(c - 2, c + 3):
        m.set(x, 9, 13, MC + "chiseled_sandstone"); m.set(x, 7, 5, MC + "gold_block" if x == c else MC + "chiseled_sandstone")
    for x in (c - 3, c + 3):                                               # porch: pillars with proto-Aeolic capitals
        for y in range(3, 12):
            m.set(x, y, z1, CUT if y in (3,) else SMOOTH)
        m.set(x - 1, 11, z1, st(SMOOTH, "east", "top")); m.set(x + 1, 11, z1, st(SMOOTH, "west", "top"))
    for x in range(c - 3, c + 4):
        m.set(x, 12, z1, CUT)
    # stepped crown (merlons), painted bands
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                k = (x - x0 + z - z0) % 4
                m.set(x, 14, z, CUT if k != 2 else sl(SMOOTH)); m.set(x, 15, z, CUT if k == 0 else sl(SMOOTH) if k in (1, 3) else None); m.set(x, 16, z, sl(SMOOTH)) if k == 0 else None
    for y, blk in ((11, PURPLE), (3, RED)):
        band(m, x0, z0, x1, z1, y, blk)
    for s, x in ((-1, x0), (1, x1)):
        for z in (3, 8, 11, 16):
            slit(m, x, 9, z)
    # the god: gilded figure on a throne between incense stands, lamps
    for x in range(c - 3, c + 4):
        m.set(x, 3, 2, CUT); m.set(x, 3, 3, st(SMOOTH, "north"))
    for y, blk in ((4, MC + "gold_block"), (5, MC + "gold_block"), (6, MC + "chiseled_copper" if False else MC + "gold_block")):
        m.set(c, y, 2, blk)
    m.set(c - 1, 4, 2, st(SMOOTH, "north")); m.set(c + 1, 4, 2, st(SMOOTH, "north")); m.set(c, 7, 2, MC + "carved_pumpkin[facing=south]" if False else sl(SMOOTH))
    m.set(c - 1, 5, 2, st(MC + "waxed_cut_copper", "east", "top")); m.set(c + 1, 5, 2, st(MC + "waxed_cut_copper", "west", "top"))
    tanit(m, c, 8, 1)
    for s in (-1, 1):
        m.set(c + 3 * s, 4, 2, campfire()); m.set(c + 5 * s, 3, 2, MC + "quartz_pillar[axis=y]"); m.set(c + 5 * s, 4, 2, pot())
        for z in (7, 9, 11):                                               # benches, chests, jars along the hall
            put(m, c + 7 * s, 3, z, [chest("east" if s < 0 else "west"), barrel(), pot()][(z - 7) // 2])
        for z in (8, 11, 16):
            for y in range(3, 13):
                m.set(c + 4 * s, y, z, f"{CEDAR}_log[axis=y]" if 3 < y < 12 else CUT)
        put(m, c + 5 * s, 12, 9, None); m.set(c + 6 * s, 12, 9, d.lantern()); m.set(c + 6 * s, 12, 16, d.lantern())
    m.set(c, 12, 9, CHANDELIER); m.set(c, 12, 15, d.lantern())
    for z in range(6, 19):
        for x in (c - 1, c, c + 1):
            put(m, x, 3, z, MC + ("purple_carpet" if x == c else "yellow_carpet")) if z < 13 or z > 13 else None
    # two free-standing pillars, bronze and gold
    for s in (-1, 1):
        x, z = c + 6 * s, 22
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m.set(x + dx, 1, z + dz, CUT if dx == 0 or dz == 0 else sl(SMOOTH))
        for y in range(2, 15):
            m.set(x, y, z, MC + "waxed_cut_copper" if y % 4 else MC + "gold_block")
        for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
            m.set(x + dx, 15, z + dz, st(MC + "waxed_cut_copper", f, "top"))
        m.set(x, 15, z, MC + "waxed_cut_copper"); m.set(x, 16, z, MC + "gold_block"); m.set(x, 17, z, campfire())
    # altar with horns in the court, ramp from the south
    for x in range(c - 2, c + 3):
        for z in range(26, 30):
            m.set(x, 1, z, CUT); m.set(x, 2, z, SMOOTH if (x in (c - 2, c + 2) or z in (26, 29)) else CUT)
    for x, z in ((c - 2, 26), (c + 2, 26), (c - 2, 29), (c + 2, 29)):
        m.set(x, 3, z, CUT); m.set(x, 4, z, sl(SMOOTH))
    m.set(c, 3, 27, campfire()); m.set(c, 3, 28, None); m.set(c - 1, 3, 27, campfire()); m.set(c + 1, 3, 27, campfire())
    # precinct wall, gate, palms, basin
    yard_wall(m, 0, 20, WX - 1, WZ - 1, LIME, sl(SMOOTH), gap={(x, WZ - 1) for x in range(c - 1, c + 2)} | {(x, 20) for x in range(1, WX - 1)}, h=3)
    for s in (-1, 1):
        for y in range(1, 7):
            m.set(c + 2 * s, y, WZ - 1, RED if y < 5 else CUT)
        m.set(c + 2 * s, 7, WZ - 1, campfire())
        palm(m, c + 9 * s, 26, h=8, lean=-s); palm(m, c + 9 * s, 32, h=7)
        pool(m, min(c + 5 * s, c + 7 * s), 31, max(c + 5 * s, c + 7 * s), 34, CUT, SMOOTH)
    for x in (c - 1, c, c + 1):
        m.set(x, 5, WZ - 1, CUT); m.set(x, 6, WZ - 1, MC + "chiseled_sandstone")
    return m, (c, 1, WZ - 2)


def dyer():
    """Purple works: open hall with vats, cloth drying on lines, heaps of murex shells."""
    WX, WZ = 19, 17
    m = Model(WX, 14, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    path(m, 0, 8, WX - 1, WZ - 1, YARD)
    a = cube(m, P, 1, 1, 17, 7, 1, 4)
    gateway(m, 4, 7)
    for y in range(1, 5):
        for z in range(2, 7):
            m.set(8, y, z, mix(LIME, 8, y, z))
    door(m, 8, 1, 5, "acacia", facing="east")
    room(m, 2, 2, 7, 6, 1, 2); m.set(4, 4, 4, d.lantern())
    for x in (10, 11, 12, 14, 15, 16):                                      # hall open to the yard
        for y in (1, 2, 3):
            m.set(x, y, 7, None)
        m.set(x, 4, 7, f"{CEDAR}_log[axis=x]")
    for i, x in enumerate((10, 12, 14, 16)):
        m.set(x, 1, 2, MC + ["purple_wool", "magenta_wool", "red_wool", "white_wool"][i]); m.set(x, 2, 2, MC + ["magenta_wool", "purple_wool", "white_wool", "red_wool"][i])
        put(m, x - 1, 1, 2, barrel()) if x > 10 else None
    m.set(13, 4, 4, d.lantern()); m.set(10, 1, 4, MC + "loom[facing=south]"); m.set(16, 1, 4, MC + "cartography_table")
    parapet(m, P, 1, 1, 17, 7, a); band(m, 1, 1, 17, 7, 1); band(m, 1, 1, 17, 7, 4, PURPLE)
    window(m, 2, 2, 7, "south", CEDAR); window(m, 6, 2, 7, "south", CEDAR); slit(m, 1, 3, 4); slit(m, 17, 3, 4)
    ladder(m, 7, 6, 1, a - 1, "north"); hatch(m, 7, a - 1, 6, CEDAR, "north"); put(m, 7, 1, 6, None)
    for i in range(4):                                                      # cloths spread on the roof
        for z in range(3, 6):
            put(m, 10 + 2 * i, a, z, MC + ["purple_carpet", "magenta_carpet", "white_carpet", "purple_carpet"][i])
    # vats in the yard: three rims of stone with coloured brew
    for k, (x, brew) in enumerate(((3, "purple"), (8, "magenta"), (13, "purple"))):
        for dx in range(-1, 3):
            for dz in range(0, 4):
                e = dx in (-1, 2) or dz in (0, 3)
                m.set(x + dx, 0, 10 + dz, CUT if e else MC + f"{brew}_concrete")
                m.set(x + dx, 1, 10 + dz, (SMOOTH if (dx in (-1, 2)) != (dz in (0, 3)) else CUT) if e else MC + f"{brew}_stained_glass")
        m.set(x, 0, 14, CUT)
        m.set(x + 1, 2, 10, fence(CEDAR)) if k == 1 else None
    for x in range(1, 18):                                                  # lines with cloth
        if x in (1, 6, 11, 17):
            for y in (1, 2, 3):
                m.set(x, y, 15, fence(CEDAR))
        else:
            m.set(x, 3, 15, fence(CEDAR))
            if x % 5 not in (1,):
                m.set(x, 2, 15, MC + ["purple_wool", "purple_wool", "magenta_wool", "white_wool", "purple_wool"][x % 5]) if abs(x - c) > 1 else None
    for x in (c - 1, c, c + 1):
        m.set(x, 3, 15, None); m.set(x, 2, 15, None)
    for x in (c - 2, c + 2):
        for y in (1, 2, 3):
            m.set(x, y, 15, fence(CEDAR))
    for x, z, h in ((16, 9, 2), (17, 9, 1), (17, 10, 1), (16, 10, 1)):       # shells
        for y in range(1, h + 1):
            m.set(x, y, z, MC + ("calcite" if (x + y) % 2 else "dead_horn_coral_block"))
    m.set(15, 1, 9, MC + "dead_bubble_coral[waterlogged=false]"); jars(m, [(1, 9), (2, 9), (1, 14)])
    return m, (c, 1, WZ - 2)


def elephant_stable():
    """Stalls for war elephants, as in the walls of Carthage: high open bays, hay, water trough, a tower for mounting."""
    WX, WZ = 27, 21
    m = Model(WX, 18, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    path(m, 1, 1, WX - 2, WZ - 1, YARD)
    H = 7
    for x in range(1, WX - 1):
        for z in range(1, 10):
            e = x in (1, WX - 2) or z == 1
            pier = z == 9 and (x - 1) % 6 == 0
            for y in range(1, H + 1):
                if e or pier:
                    m.set(x, y, z, mix(SAND if y < 3 else LIME, x, y, z))
            m.set(x, H + 1, z, CUT if e or z == 9 else SMOOTH)
            if z == 9 and not pier:
                m.set(x, H, z, CUT)
                k = (x - 1) % 6
                if k in (1, 5):
                    m.set(x, H - 1, z, st(SMOOTH, "west" if k == 1 else "east", "top"))
    for x in (7, 13, 19):                                                  # partitions between the stalls
        for z in range(2, 9):
            for y in (1, 2, 3):
                m.set(x, y, z, mix(SAND, x, y, z))
            m.set(x, 4, z, sl(SMOOTH))
        for y in range(4, H + 1):
            m.set(x, y, 5, f"{CEDAR}_log[axis=y]")
    for i, x in enumerate((4, 10, 16, 22)):
        for dx in (-1, 0, 1):
            m.set(x + dx, 1, 2, MC + ("hay_block[axis=x]" if dx else "water_cauldron[level=3]"))
        m.set(x - 1, 2, 2, SU + "fodder[layers=6]"); m.set(x + 2 if x < 22 else x - 2, 1, 4, SU + "sack[open=false]")
        for z in range(3, 9):
            for dx in (-2, -1, 0, 1, 2):
                put(m, x + dx, 1, z, SU + "fodder[layers=1]") if mix([1, 0, 0, 1, 0], x + dx, 5, z) else None
        m.set(x, H, 5, d.lantern()); banner(m, x, H - 1, 10, "purple" if i % 2 else "yellow", "south")
        slit(m, x, 5, 1)
    parapet(m, P, 1, 1, WX - 2, 9, H + 2); band(m, 1, 1, WX - 2, 9, H, PURPLE); band(m, 1, 1, WX - 2, 9, 3)
    # mounting tower with stairs, gear racks
    for x in range(20, 24):
        for z in range(13, 17):
            for y in range(1, 4):
                m.set(x, y, z, mix(SAND, x, y, z))
            m.set(x, 4, z, SMOOTH)
    for i in range(4):
        for z in (14, 15):
            m.set(16 + i, 1 + i, z, st(SMOOTH, "east"))
            for q in range(1, 1 + i):
                m.set(16 + i, q, z, mix(SAND, 16 + i, q, z))
    for x, z in ((20, 13), (23, 13), (20, 16), (23, 16)):
        m.set(x, 5, z, fence(CEDAR))
    for z in (14, 15):
        m.set(23, 5, z, fence(CEDAR))
    # howdah on trestles, harness, spears
    for x in range(3, 6):
        for z in range(13, 16):
            m.set(x, 1, z, sl(CEDAR, "top"))
            if x in (3, 5) or z in (13, 15):
                m.set(x, 2, z, fence(CEDAR))
    m.set(4, 2, 14, MC + "purple_wool"); m.set(7, 1, 13, MC + "smithing_table"); m.set(8, 1, 13, chest("south")); m.set(8, 1, 15, MC + "anvil[facing=east]")
    pool(m, 10, 13, 14, 16, CUT, SMOOTH, lotus=False)
    yard_wall(m, 0, 10, WX - 1, WZ - 1, SAND, sl(SMOOTH), gap={(x, WZ - 1) for x in range(c - 3, c + 4)} | {(x, 10) for x in range(1, WX - 1)}, h=2)
    for x in (c - 4, c + 4):
        for y in range(1, 5):
            m.set(x, y, WZ - 1, CUT)
        m.set(x, 5, WZ - 1, campfire())
    palm(m, 2, 18, h=7); palm(m, WX - 3, 18, h=6)
    return m, (c, 1, WZ - 2)


def tophet():
    """Sanctuary of Tanit: rows of votive stelae under palms, a chapel with her sign, incense altars."""
    n = 19
    m = Model(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, mix(YARD + [MC + "sand"], x, 0, z) if 0 < x < n - 1 and 0 < z < n - 1 else GRASS)
    path(m, c - 1, 6, c + 1, n - 1, PAVE)
    x0, x1 = c - 3, c + 3
    top = cube(m, P, x0, 1, x1, 5, 1, 4, ceiling=False)
    for x in (c - 1, c, c + 1):
        for y in (1, 2, 3):
            m.set(x, y, 5, None)
    for x in (c - 2, c + 2):
        for y in range(1, 5):
            m.set(x, y, 5, RED)
        m.set(x, 1, 6, CUT); m.set(x, 2, 6, SMOOTH); m.set(x, 3, 6, SMOOTH); m.set(x, 4, 6, CUT)
    for x in range(c - 2, c + 3):
        m.set(x, 5, 6, st(SMOOTH, "north", "top") if False else CUT); m.set(x, 6, 6, sl(SMOOTH))
    for x in (c - 1, c, c + 1):
        m.set(x, 4, 5, MC + "chiseled_sandstone")
    m.set(c, 1, 2, CUT); m.set(c, 2, 2, MC + "gold_block"); m.set(c - 1, 1, 2, pot()); m.set(c + 1, 1, 2, pot()); m.set(c - 2, 1, 3, campfire()); m.set(c + 2, 1, 3, campfire()); m.set(c, 4, 3, d.lantern())
    parapet(m, P, x0, 1, x1, 5, top)
    band(m, x0, 1, x1, 5, 1); band(m, x0, 1, x1, 5, 4, PURPLE)
    for z in range(8, 17, 2):                                             # stelae with gables, some with the sign
        for x in list(range(2, c - 1, 2)) + list(range(c + 3, n - 1, 2)):
            k = mix([0, 1, 2, 3, 1, 2], x, z, z)
            if (x, z) in ((4, 12), (14, 10)):
                continue
            m.set(x, 1, z, [CUT, MC + "chiseled_sandstone", SMOOTH, MC + "sandstone"][k])
            if k:
                m.set(x, 2, z, MC + "sandstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]" if k == 1 else MC + "chiseled_sandstone" if k == 2 else CUT)
                m.set(x, 3, z, st(SMOOTH, "north")) if k == 3 else m.set(x, 3, z, sl(SMOOTH)) if k == 2 else None
    palm(m, 4, 12, h=6); palm(m, 14, 10, h=7, lean=1)
    yard_wall(m, 0, 0, n - 1, n - 1, SAND, sl(SMOOTH), gap={(x, n - 1) for x in (c - 1, c, c + 1)}, h=1)
    for x in (c - 2, c + 2):
        for y in (1, 2, 3):
            m.set(x, y, n - 1, CUT)
        m.set(x, 4, n - 1, campfire())
    return m, (c, 1, n - 2)


def watch():
    """Watchtower on the coast road: tapering, with a beacon."""
    n = 11
    m = Model(n, 22, n)
    c = n // 2
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS); path(m, c - 1, 8, c + 1, n - 1, YARD)
    a = cube(m, P, 1, 1, 9, 8, 1, 4)
    b = cube(m, P, 2, 2, 8, 7, a, 5, ceiling=False)
    gateway(m, c, 8)
    room(m, 2, 2, 8, 7, 1, 1); m.set(5, 4, 5, d.lantern())
    ladder(m, 8, 7, 1, a - 1, "north") if False else None
    ladder(m, 3, 3, 1, a - 1, "south"); m.set(3, 1, 2, None); m.set(3, 1, 3, None); m.set(2, 1, 3, None)
    for y in range(1, b):
        m.set(3, y, 3, f"{MC}ladder[facing=south,waterlogged=false]")
        if y not in (5, b - 1):
            m.set(3, y, 2, mix(LIME, 3, y, 2)) if y < 6 else None
    hatch(m, 3, b - 1, 3, CEDAR)
    m.set(5, a, 3, MC + "fletching_table"); m.set(6, a, 3, barrel()); m.set(7, a, 3, chest()); m.set(5, a + 4, 5, d.lantern()); m.set(5, a, 6, MC + "purple_carpet")
    for x, z in ((c, 7), (2, 5), (8, 5), (c, 2)):
        slit(m, x, a + 2, z)
    door(m, c, a, 7, "acacia")
    parapet(m, P, 1, 1, 9, 8, a, gap={(x, z) for x in range(2, 9) for z in range(2, 8)}); parapet(m, P, 2, 2, 8, 7, b)
    band(m, 1, 1, 9, 8, 1); band(m, 2, 2, 8, 7, b - 2, PURPLE)
    m.set(5, b, 4, CUT); m.set(5, b + 1, 4, CUT); m.set(5, b + 2, 4, campfire())
    return m, (c, 1, n - 2)


def palm_garden():
    """Garden with date palms, pomegranates and a water channel."""
    n = 13
    m = Model(n, 13, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, MC + "water[level=0]" if x == c and 1 < z < n - 2 else CUT if abs(x - c) == 1 and 0 < z < n - 1 or x == c and z in (1, n - 2) else MC + "farmland[moisture=7]" if abs(x - c) in (2, 3) and 1 < z < n - 2 else mix(YARD, x, 0, z))
            if abs(x - c) in (2, 3) and 1 < z < n - 2:
                m.set(x, 1, z, MC + ["wheat[age=7]", "beetroots[age=3]", "carrots[age=7]"][(z // 3) % 3])
    for z in (4, 8):
        m.set(c, 1, z, sl(CEDAR))
    palm(m, 1, 3, h=7, lean=1); palm(m, 11, 6, h=6); palm(m, 1, 9, h=6); palm(m, 11, 10, h=7, lean=-1)
    jars(m, [(1, 6), (11, 2)]); sit(m, 1, 1, 11, "south", SMOOTH)
    for x in (0, n - 1):
        for z in range(0, n, 3):
            m.set(x, 1, z, NS + "olive_leaves[distance=1,persistent=true,waterlogged=false]" if z % 2 else MC + "flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]")
    return m, (c, 1, n - 1)


def tanit_well():
    """Plaza centre: stepped basin with a stele bearing the sign of Tanit."""
    n = 11
    m = Model(n, 11, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            r = max(abs(x - c), abs(z - c))
            if r == 5:
                m.set(x, 0, z, mix(PAVE, x, 0, z))
            elif r == 4:
                m.set(x, 0, z, PURPLE if (x + z) % 2 else SMOOTH)
            elif r == 3:
                m.set(x, 0, z, CUT); m.set(x, 1, z, CUT if abs(x - c) == abs(z - c) else st(SMOOTH, "south" if z < c else "north" if z > c else "east" if x < c else "west") if False else SMOOTH)
            else:
                m.set(x, 0, z, CUT); m.set(x, 1, z, MC + "water[level=0]")
    m.set(c, 1, c, CUT); m.set(c, 2, c, MC + "chiseled_sandstone")
    for y in range(3, 7):
        m.set(c, y, c, SMOOTH)
    m.set(c - 1, 3, c, st(SMOOTH, "east")); m.set(c + 1, 3, c, st(SMOOTH, "west"))
    m.set(c - 1, 5, c, PURPLE); m.set(c + 1, 5, c, PURPLE); m.set(c, 5, c, PURPLE); m.set(c, 6, c, MC + "gold_block"); m.set(c, 7, c, sl(SMOOTH))
    m.set(c - 1, 6, c, sl(SMOOTH)) if False else None
    for x, z in ((c - 3, c - 3), (c + 3, c - 3), (c - 3, c + 3), (c + 3, c + 3)):
        m.set(x, 2, z, d.lantern(False))
    return m, (c, 1, n - 1)


PIECES = {f"house{l}": (lambda l=l: house(l)) for l in range(1, 6)}
PIECES.update({f"hut{l}": (lambda l=l: hut(l)) for l in range(1, 4)})
PIECES.update({f"byrsa{l}": (lambda l=l: byrsa(l)) for l in range(1, 6)})
PIECES.update(baal_temple=baal_temple, dyer=dyer, elephant_stable=elephant_stable, tophet=tophet, watch=watch, palm_garden=palm_garden, tanit_well=tanit_well)

if __name__ == "__main__":
    write(PIECES, "carthage")
