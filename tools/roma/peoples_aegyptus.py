"""Egyptian buildings: mud-brick houses with reed mats and roof terraces (Amarna, Deir el-Medina), the residence of the
nomarch, the pylon temple, a pyramid with its chapel, granary silos, brewery, watch post, chapel of a household god,
a garden with shaduf and the obelisk of the square.

    python3 tools/roma/peoples_aegyptus.py
"""
from peoples_orient import *

MUD = [MC + "mud_bricks", MC + "mud_bricks", MC + "packed_mud", MC + "mud_bricks", NS + "brown_chalk"]
BASE = [MC + "packed_mud", MC + "mud_bricks", MC + "packed_mud"]
WASH = [NS + "yellow_chalk", NS + "yellow_chalk", MC + "smooth_sandstone", NS + "yellow_chalk"]
WHITE = [NS + "white_chalk", NS + "white_chalk", MC + "smooth_sandstone"]
STONE = [MC + "sandstone", MC + "smooth_sandstone", MC + "cut_sandstone", MC + "sandstone", MC + "smooth_sandstone"]
CUT, SMOOTH, CARVED = MC + "cut_sandstone", MC + "smooth_sandstone", MC + "chiseled_sandstone"
BLUE, RED, GREEN, GOLD = NS + "blue_kaolin", NS + "red_kaolin", NS + "green_kaolin", MC + "gold_block"
YARD = [MC + "packed_mud", NS + "sandy_soil", MC + "packed_mud", MC + "sand"]
PAVE = [SMOOTH, MC + "sandstone", SMOOTH, CUT]
E1 = Style(MUD, BASE, None, [MC + "packed_mud"], MC + "mud_bricks", MC + "mud_brick", [MC + "packed_mud"], PALM, ["brown", "white", "orange"], None)
E2 = Style(WASH, BASE, None, [SMOOTH, MC + "packed_mud"], CUT, SMOOTH, [SMOOTH, CUT], PALM, ["white", "light_blue", "yellow"], None)
E3 = Style(WHITE, STONE, None, [SMOOTH], CUT, SMOOTH, [SMOOTH, CUT, SMOOTH], PALM, ["white", "light_blue", "yellow"], None)
WOOD = "acacia"
SAIL = ["white", "light_blue", "white", "yellow"]
W = 19


def lotus_pillar(m, x, z, y0, y1):
    """Papyrus column: painted shaft with coloured rings and an open flower as capital."""
    for y in range(y0, y1 + 1):
        m.set(x, y, z, CUT if y == y0 else BLUE if y == y1 - 1 else RED if y == y1 - 2 else SMOOTH)
    m.set(x, y1, z, GREEN)
    for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        put(m, x + dx, y1, z + dz, st(NS + "green_kaolin", f, "top"))


def cornice(m, x0, z0, x1, z1, y, block=SMOOTH, colours=None):
    """Cavetto cornice: a hollow moulding all round, one block out, painted in stripes above."""
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                f = "south" if z == z0 - 1 else "north" if z == z1 + 1 else "east" if x == x0 - 1 else "west"
                put(m, x, y, z, st(block, f, "top"))
                put(m, x, y + 1, z, sl(block))
    if colours:
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, colours[(x + z) % len(colours)])


def frieze(m, x0, z0, x1, z1, y, colours):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and m.get(x, y, z) in MUD + BASE + WASH + WHITE + STONE:
                m.set(x, y, z, colours[(x + z) % len(colours)])


def gateway(m, S, x, z, y=1, painted=True):
    door(m, x, y, z, WOOD)
    for s in (-1, 1):
        for q in range(3):
            m.set(x + s, y + q, z, SMOOTH if not painted else (RED if q == 0 else SMOOTH if q == 1 else BLUE))
    m.set(x, y + 2, z, CARVED if painted else CUT)
    for s in (-1, 0, 1):
        put(m, x + s, y + 3, z + 1, st(SMOOTH, "north", "top"))


def room(m, S, x0, z0, x1, z1, y, level):
    beds(m, S, [(x0, z0), (x1, z0)][: 1 + (level > 1)], y)
    put(m, x0 + 1, y, z0, chest())
    jars(m, [(x0, z1), (x1, z1), (x1, z1 - 1), (x0, z1 - 1)][: 1 + level], y)
    cx = (x0 + x1) // 2
    if x1 - x0 >= 4:
        put(m, cx, y, z0, [MC + "furnace[facing=south,lit=false]", MC + "loom[facing=south]", MC + "bookshelf", MC + "bookshelf", MC + "lectern[facing=south,has_book=false,powered=false]"][min(level, 5) - 1])
    if x1 - x0 >= 5 and z1 - z0 >= 4:
        table(m, cx, (z0 + z1) // 2 + 1, y, PALM)
    if level > 2:
        rug(m, x0 + 1, z0 + 1, x1 - 1, z0 + 2, y, "light_blue", "white")


def reed_mat(m, x0, z0, x1, z1, y, S, h=3):
    """Shelter of palm posts and reed matting on the roof."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            put(m, x, y + h - 1, z, sl(NS + "xeric_thatch") if (x + z) % 5 else sl(NS + "coconut_thatch"))
    for x in (x0, x1):
        for z in (z0, z1):
            for q in range(y, y + h - 1):
                put(m, x, q, z, fence(PALM))


def house(level):
    m = Model(W, 24, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    c = W // 2
    path(m, c - 1, {1: 9, 2: 10, 3: 12, 4: 13, 5: 14}[level], c + 1, W - 1, YARD if level < 4 else PAVE)
    [field_hut, mud_house, craftsman_house, villa, great_villa][level - 1](m, c)
    return m, (c, 1, W - 2)


def field_hut(m, c):
    """One room of mud brick with a palm-thatched lean-to and a kitchen garden."""
    x0, z0, x1, z1 = 5, 2, 13, 8
    top = cube(m, E1, x0, z0, x1, z1, 1, 3, ceiling=False)
    gateway(m, E1, c, z1, painted=False)
    for x, z in ((x0, 5), (x1, 5), (7, z0), (11, z0), (7, z1), (11, z1)):
        slit(m, x, 2, z)
    room(m, E1, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 1); m.set(c, 3, 5, d.lantern())
    parapet(m, E1, x0, z0, x1, z1, top, gap={(x1, 3), (x1, 4)}, horns=False)
    outer_stairs(m, E1, 14, 8, "north", 4)
    for x in (14, 15):
        for z in (3, 4):
            m.set(x, 4, z, MC + "mud_bricks")
            for q in (1, 2, 3):
                m.set(x, q, z, mix(MUD, x, q, z))
    reed_mat(m, 6, 3, 9, 6, top, E1); rug(m, 7, 4, 8, 5, top, "brown", "yellow"); jars(m, [(12, 7), (11, 7), (12, 6)], top)
    path(m, 1, 9, 17, 16, YARD)
    # donkey under the lean-to, oven, garden with a channel
    for z in (3, 6):
        for q in (1, 2):
            m.set(1, q, z, fence(PALM))
    for x in range(1, 5):
        for z in range(3, 7):
            put(m, x, 3, z, sl(NS + "xeric_thatch"))
    m.set(3, 1, 4, MC + "hay_block[axis=y]"); m.set(2, 1, 4, SU + "fodder[layers=4]"); m.set(4, 1, 6, MC + "water_cauldron[level=2]")
    m.set(4, 1, 12, MC + "furnace[facing=south,lit=true]"); m.set(4, 2, 12, sl(MC + "mud_brick")); m.set(3, 1, 12, MC + "packed_mud"); m.set(3, 2, 12, sl(MC + "mud_brick"))
    garden(m, 11, 11, 15, 15, crops=("wheat[age=7]", "beetroots[age=3]", "carrots[age=7]"))
    palm(m, 2, 15, h=7, lean=1)
    jars(m, [(6, 9), (12, 9)])


def mud_house(m, c):
    x0, z0, x1, z1 = 3, 1, 15, 9
    top = cube(m, E1, x0, z0, x1, z1, 1, 4)
    gateway(m, E1, c, z1)
    for y in range(1, 5):
        for z in range(2, 9):
            m.set(11, y, z, mix(MUD, 11, y, z))
    door(m, 11, 1, 6, WOOD, facing="east")
    room(m, E1, 4, 2, 10, 8, 1, 2); m.set(7, 4, 5, d.lantern())
    for i, z in enumerate(range(2, 8)):
        put(m, 14, 1, z, [barrel(), pot(), SU + "sack[open=false]", pot(), barrel(), MC + "hay_block[axis=y]"][i])
    m.set(12, 1, 2, MC + "loom[facing=south]"); m.set(13, 4, 5, d.lantern())
    for x in (5, 13):
        window(m, x, 2, z1, "south", PALM)
    for x, z in ((x0, 3), (x0, 6), (x1, 4), (6, z0), (9, z0), (13, z0)):
        slit(m, x, 3, z)
    ladder(m, 12, 8, 1, top - 1, "north"); hatch(m, 12, top - 1, 8, PALM, "north"); put(m, 12, 1, 7, None)
    parapet(m, E1, x0, z0, x1, z1, top, horns=True)
    reed_mat(m, 5, 2, 9, 6, top, E1); rug(m, 6, 3, 8, 5, top, "yellow", "white"); jars(m, [(14, 2), (14, 3), (13, 2)], top)
    frieze(m, x0, z0, x1, z1, 1, [MC + "packed_mud"]); frieze(m, x0, z0, x1, z1, 4, [WASH[0], RED, WASH[0], BLUE])
    path(m, 1, 10, 17, 17, YARD)
    yard_wall(m, 0, 10, W - 1, W - 1, MUD, sl(MC + "mud_brick"), gap={(x, W - 1) for x in (c - 1, c, c + 1)} | {(x, 10) for x in range(1, W - 1)})
    palm(m, 4, 13, h=6); garden(m, 12, 12, 16, 16)
    canopy(m, 5, 10, 7, 11, 1, ["white", "yellow"], PALM, h=4); m.set(6, 1, 10, st(PALM, "north")); m.set(5, 1, 10, None)
    jars(m, [(2, 11), (3, 11), (2, 12)]); m.set(3, 1, 16, MC + "composter[level=3]")


def craftsman_house(m, c):
    """Whitewashed house on two floors with a painted door, roof loggia and a yard with an oven."""
    x0, z0, x1, z1 = 2, 1, 16, 10
    a = cube(m, E2, x0, z0, x1, z1, 1, 4)
    b = cube(m, E2, 2, 1, 10, 6, a, 3, ceiling=False)
    gateway(m, E2, c, z1)
    for y in range(1, 5):
        for z in range(2, 10):
            m.set(12, y, z, mix(WASH, 12, y, z))
        for x in range(3, 12):
            m.set(x, y, 6, mix(WASH, x, y, 6)) if y < 5 else None
    door(m, 12, 1, 4, WOOD, facing="east"); door(m, c, 1, 6, WOOD); door(m, 12, 1, 8, WOOD, facing="east")
    room(m, E2, 3, 2, 11, 5, 1, 3)
    for x in (4, 7):                                                      # front hall with a pillar and a bench
        lotus = None
    m.set(6, 1, 8, CUT); m.set(6, 2, 8, RED); m.set(6, 3, 8, SMOOTH); m.set(6, 4, 8, BLUE)
    sit(m, 3, 1, 7, "south", SMOOTH); sit(m, 4, 1, 7, "south", SMOOTH); m.set(3, 1, 9, pot()); m.set(5, 4, 8, d.lantern()); m.set(10, 4, 8, d.lantern()); m.set(6, 4, 4, d.lantern())
    m.set(13, 1, 2, MC + "loom[facing=south]"); m.set(14, 1, 2, MC + "crafting_table"); m.set(15, 1, 2, MC + "white_wool"); jars(m, [(15, 4), (15, 5), (15, 6)]); m.set(14, 4, 5, d.lantern())
    ladder(m, 15, 9, 1, a - 1, "north"); hatch(m, 15, a - 1, 9, PALM, "north"); put(m, 15, 1, 8, None); put(m, 14, 1, 9, None)
    door(m, 10, a, 4, WOOD, facing="east"); beds(m, E2, [(3, 2), (5, 2)], a); m.set(4, a, 2, chest()); m.set(7, a, 2, MC + "bookshelf"); rug(m, 4, 4, 7, 5, a, "yellow", "white"); m.set(6, a + 2, 4, d.lantern())
    window(m, 4, a + 1, 6, "south", PALM); window(m, 8, a + 1, 6, "south", PALM); window(m, 2, a + 1, 4, "west", PALM)
    for x in (5, 14):
        window(m, x, 2, z1, "south", PALM)
    for x, z in ((2, 4), (2, 8), (16, 4), (16, 7), (6, 1), (9, 1), (14, 1)):
        slit(m, x, 3, z)
    parapet(m, E2, x0, z0, x1, z1, a, gap={(x, z) for x in range(2, 11) for z in range(0, 7)}); cornice(m, 2, 1, 10, 6, b - 1)
    parapet(m, E2, 2, 1, 10, 6, b, horns=False); ladder(m, 11, 2, a, b - 1, "east"); m.set(10, b, 2, None)
    m.set(11, b - 1, 2, None); m.set(11, b, 2, None); ladder(m, 11, 2, a, b - 1, "east")
    reed_mat(m, 12, 2, 15, 6, a, E2, h=4); table(m, 14, 4, a, PALM); palm_pot(m, 3, a, 8)
    frieze(m, x0, z0, x1, z1, 4, [RED, WASH[0], BLUE, WASH[0]])
    yard(m, c, 12)


def palm_pot(m, x, y, z):
    m.set(x, y, z, MC + "terracotta"); m.set(x, y + 1, z, MC + "fern")


def yard(m, c, z0, S=E2):
    path(m, 1, z0, W - 2, W - 2, YARD)
    yard_wall(m, 0, z0, W - 1, W - 1, WASH, sl(SMOOTH), gap={(x, W - 1) for x in (c - 1, c, c + 1)} | {(x, z0) for x in range(1, W - 1)})
    for x in (c - 2, c + 2):
        for q in (1, 2, 3):
            m.set(x, q, W - 1, SMOOTH if q < 3 else BLUE)
        m.set(x, 4, W - 1, d.lantern(False))
    palm(m, 3, 15, h=7); palm(m, 16, 16, h=6, lean=-1)
    pool(m, 11, z0 + 1, 14, z0 + 3, CUT, SMOOTH)
    m.set(5, 1, z0 + 1, MC + "furnace[facing=south,lit=true]"); m.set(4, 1, z0 + 1, MC + "packed_mud"); m.set(5, 2, z0 + 1, sl(MC + "mud_brick")); m.set(4, 2, z0 + 1, sl(MC + "mud_brick"))
    jars(m, [(1, z0 + 1), (2, z0 + 1), (1, z0 + 2), (17, z0 + 1)])


def villa(m, c):
    """Villa after Amarna: raised middle hall on painted columns, light from high windows, garden with a pool."""
    a = cube(m, E3, 1, 1, 17, 12, 1, 4, ceiling=False)
    h = cube(m, E3, 5, 3, 13, 9, 1, 7, ceiling=False)
    for x in range(5, 14):                                                # the hall stands open to the rooms round it
        for z in range(3, 10):
            if x in (5, 13) or z in (3, 9):
                for y in range(1, 5):
                    m.set(x, y, z, mix(WHITE, x, y, z))
    gateway(m, E3, c, 12)
    door(m, c, 1, 9, WOOD); door(m, 5, 1, 6, WOOD, facing="west"); door(m, 13, 1, 6, WOOD, facing="east"); door(m, 7, 1, 3, WOOD)
    for x, z in ((7, 5), (11, 5), (7, 8), (11, 8)):
        lotus_pillar(m, x, z, 1, 7) if z == 5 else None
    for x in range(6, 13):
        for z in range(4, 9):
            m.set(x, 0, z, BLUE if (x in (6, 12) or z in (4, 8)) else SMOOTH if (x + z) % 2 else NS + "yellow_kaolin")
    for x in (7, 9, 11):                                                  # clerestory
        slit(m, x, 6, 3); slit(m, x, 6, 9)
    for z in (5, 7):
        slit(m, 5, 6, z); slit(m, 13, 6, z)
    m.set(9, 1, 4, st(PALM, "north")); m.set(8, 1, 4, MC + "light_blue_wool"); m.set(10, 1, 4, MC + "light_blue_wool"); m.set(9, 7, 6, d.lantern()); m.set(9, 1, 6, MC + "white_carpet")
    # rooms round the hall
    room(m, E3, 2, 2, 4, 6, 1, 3); room(m, E3, 14, 2, 16, 11, 1, 2)
    for z in range(1, 1):
        pass
    for y in range(1, 5):
        for x in (2, 3, 4):
            m.set(x, y, 8, mix(WHITE, x, y, 8))
        for x in (14, 15, 16):
            pass
    door(m, 3, 1, 8, WOOD); room(m, E3, 2, 9, 4, 11, 1, 1)
    for x in range(7, 12):
        put(m, x + (x > 7) * 0, 1, 2, [None, chest(), barrel(), pot(), MC + "bookshelf"][x - 7] or AIR) if x > 7 else None
    for x, z in ((3, 5), (15, 6), (9, 11), (3, 10), (9, 2), (15, 10)):
        put(m, x, 4, z, d.lantern())
    m.set(7, 1, 11, pot()); m.set(11, 1, 11, pot())
    ladder(m, 16, 11, 1, a - 1, "north"); hatch(m, 16, a - 1, 11, PALM, "north"); m.set(16, 1, 10, None); m.set(15, 1, 11, None)
    parapet(m, E3, 1, 1, 17, 12, a, gap={(x, z) for x in range(5, 14) for z in range(3, 10)}, horns=False)
    parapet(m, E3, 5, 3, 13, 9, h, horns=False); cornice(m, 5, 3, 13, 9, h - 1, colours=[BLUE, SMOOTH, RED, SMOOTH])
    reed_mat(m, 2, 9, 4, 11, a, E3, h=4); reed_mat(m, 14, 3, 16, 7, a, E3, h=4); rug(m, 14, 4, 16, 6, a, "light_blue", "white"); ladder(m, 14, 9, a, h - 1, "east"); m.set(13, h, 9, None)
    for x in (3, 6, 12, 15):
        window(m, x, 2, 12, "south", PALM, box=x in (3, 15)); slit(m, x, 3, 1)
    for z in (4, 9):
        window(m, 1, 2, z, "west", PALM); window(m, 17, 2, z, "east", PALM)
    frieze(m, 1, 1, 17, 12, 4, [BLUE, WHITE[0], RED, WHITE[0]])
    yard(m, c, 13)


def great_villa(m, c):
    """The villa with an upper floor, a portico of papyrus columns and a roof garden."""
    villa(m, c)
    # upper floor over the back rooms
    b = cube(m, E3, 1, 1, 17, 5, 6, 4, ceiling=False) if False else None
    a = 6
    for (x0, x1) in ((1, 4), (14, 17)):
        t = cube(m, E3, x0, 1, x1, 8, a, 4, ceiling=False)
        parapet(m, E3, x0, 1, x1, 8, t, horns=False); cornice(m, x0, 1, x1, 8, t - 1, colours=[BLUE, SMOOTH, RED, SMOOTH])
        mx = x0 + 1 if x0 == 1 else x0 + 2
        door(m, mx, a, 8, WOOD); beds(m, E3, [(mx, 2)], a); put(m, mx + (1 if x0 == 1 else -1), a, 2, chest()); put(m, mx + (1 if x0 == 1 else -1), a, 3, MC + "bookshelf"); m.set(mx, a + 3, 5, d.lantern())
        slit(m, x0 if x0 == 1 else x1, a + 2, 3); slit(m, x0 if x0 == 1 else x1, a + 2, 6); slit(m, mx, a + 2, 1)
        put(m, mx, a, 5, MC + "light_blue_carpet"); put(m, mx, a, 6, MC + "light_blue_carpet")
    for z in range(9, 12):                                                # clear the old mats, plant the terrace
        for x in (2, 3, 4):
            for y in range(a, a + 5):
                m.set(x, y, z, None)
    m.set(14, a, 9, None); ladder(m, 14, 9, a, 8, "east") if m.get(13, a, 9) != AIR else None
    reed_mat(m, 2, 10, 5, 11, a, E3, h=4)
    for x in (7, 11):
        palm_pot(m, x, a, 11)
    palm_pot(m, 3, a, 11) if free(m, 3, a, 11) else None
    # portico
    for s in (-1, 1):
        for k in (2, 5):
            lotus_pillar(m, c + k * s, 14, 1, 4)
    for x in range(c - 6, c + 7):
        for z in (13, 14):
            m.set(x, 5, z, CUT if z == 14 else SMOOTH)
        put(m, x, 5, 15, st(SMOOTH, "north", "top")); m.set(x, 6, 14, sl(SMOOTH))
        m.set(x, 0, 13, mix(PAVE, x, 0, 13)); m.set(x, 0, 14, mix(PAVE, x, 0, 14))
    for x in range(c - 5, c + 6):
        for y in (1, 2, 3, 4):
            if m.get(x, y, 13) != AIR and "lantern" not in m.get(x, y, 13):
                m.set(x, y, 13, None) if "stairs" in m.get(x, y, 13) and "sandstone" in m.get(x, y, 13) else None


def hut(level):
    n = 13
    m = Model(n, 16, n)
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS)
    c = n // 2
    path(m, 1, 8, n - 2, n - 1, YARD)
    S = E1 if level < 3 else E2
    x0, x1, z1 = {1: (3, 9, 7), 2: (2, 10, 7), 3: (1, 11, 8)}[level]
    top = cube(m, S, x0, 1, x1, z1, 1, 3 + (level > 1), ceiling=level > 1)
    gateway(m, S, c, z1, painted=level > 1)
    room(m, S, x0 + 1, 2, x1 - 1, z1 - 1, 1, level); m.set(c, 3 + (level > 1), 4, d.lantern())
    for x, z in ((x0, 4), (x1, 4), (c - 2, z1), (c + 2, z1), (c, 1)):
        slit(m, x, 2 + (level > 1), z)
    ladder(m, x1 - 1, z1 - 1, 1, top - 1, "north"); hatch(m, x1 - 1, top - 1, z1 - 1, PALM, "north"); put(m, x1 - 1, 1, z1 - 2, None)
    if level < 3:
        parapet(m, S, x0, 1, x1, z1, top, horns=False)
        reed_mat(m, x0 + 1, 2, x0 + 4, 4, top, S); rug(m, x0 + 2, 3, x0 + 3, 4, top, "yellow", "yellow"); jars(m, [(x0 + 1, z1 - 1)], top)
    else:
        up = cube(m, S, 5, 1, x1, 5, top, 3, ceiling=False)
        parapet(m, S, x0, 1, x1, z1, top, gap={(x, z) for x in range(5, 12) for z in range(0, 6)}, horns=False); parapet(m, S, 5, 1, x1, 5, up, horns=False); cornice(m, 5, 1, x1, 5, up - 1)
        door(m, 5, top, 4, WOOD, facing="west"); beds(m, S, [(9, 2), (7, 2)], top); m.set(8, top, 2, chest()); m.set(8, top + 2, 3, d.lantern()); slit(m, 8, top + 1, 5); slit(m, x1, top + 1, 3)
        reed_mat(m, 2, 2, 4, 6, top, S); table(m, 3, 4, top, PALM, chairs=())
    frieze(m, x0, 1, x1, z1, 3 + (level > 1), [RED, S.wall[0], BLUE, S.wall[0]]) if level > 1 else None
    jars(m, [(1, 9), (2, 9), (11, 9)]); palm(m, 11, 11, h=5 + level // 2)
    m.set(2, 1, 11, SU + "sack[open=false]")
    return m, (c, 1, n - 2)


def pylon(m, x0, x1, z0, z1, h, y0=1, masts=True, relief=True):
    """One tower of a gate: sloping faces, cavetto cornice, painted relief bands and a flag mast before it."""
    for y in range(y0, y0 + h):
        k = (y - y0) // 6
        for x in range(x0 + min(k, (x1 - x0) // 4), x1 + 1 - min(k, (x1 - x0) // 4)):
            for z in range(z0 + (k if z1 - z0 > 4 else min(k, 1)), z1 + 1 - (k if z1 - z0 > 4 else min(k, 1))):
                m.set(x, y, z, mix(STONE, x, y, z))
    k = min((h - 1) // 6, (x1 - x0) // 4); kz = (h - 1) // 6 if z1 - z0 > 4 else min((h - 1) // 6, 1)
    a0, a1, b0, b1 = x0 + k, x1 - k, z0 + kz, z1 - kz
    cornice(m, a0, b0, a1, b1, y0 + h - 1, colours=[BLUE, SMOOTH, RED, SMOOTH])
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            m.set(x, y0 + h, z, SMOOTH)
    return a0, a1, b0, b1


def nomarch(level):
    """Seat of the governor: from a walled hall to a palace with its own pylon, columned hall and audience balcony."""
    WX, WZ = 31, 29
    m = Model(WX, 30, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    S = [E1, E2, E3, E3, E3][level - 1]
    w = [6, 7, 9, 11, 12][level - 1]
    z1 = [11, 12, 13, 14, 15][level - 1]
    x0, x1 = c - w, c + w
    path(m, c - 1, z1 + 1, c + 1, WZ - 1, YARD if level < 3 else PAVE)
    H = [4, 5, 6, 6, 7][level - 1]
    a = cube(m, S, x0, 2, x1, z1, 1, H, ceiling=False)
    for x in range(x0 + 1, x1):
        for z in range(3, z1):
            m.set(x, 0, z, BLUE if abs(x - c) == 2 and level > 1 else SMOOTH if (x + z) % 2 else CUT)
    # gate
    for x in range(c - 2, c + 3):
        for y in range(1, 5):
            m.set(x, y, z1, SMOOTH if abs(x - c) == 2 and y % 2 else RED if abs(x - c) == 2 else CUT if y > 2 else None)
    door(m, c - 1, 1, z1, WOOD); door(m, c, 1, z1, WOOD); door(m, c + 1, 1, z1, WOOD, hinge="right")
    m.set(c, 4, z1, GOLD); m.set(c - 1, 4, z1, BLUE); m.set(c + 1, 4, z1, BLUE); m.set(c, 3, z1, CARVED)
    for z in range(5, z1 - 1, 3):
        for s in (-1, 1):
            lotus_pillar(m, c + 3 * s, z, 1, H)
            if w > 9 and level > 3:
                lotus_pillar(m, c + 7 * s, z, 1, H)
    for x in (c - 1, c, c + 1):
        m.set(x, 1, 3, SMOOTH); m.set(x, 1, 4, st(SMOOTH, "north"))
    m.set(c, 2, 3, st(PALM, "north")); m.set(c - 1, 2, 3, GOLD if level > 2 else pot()); m.set(c + 1, 2, 3, GOLD if level > 2 else pot())
    banner(m, c, 4, 3, "light_blue", "south"); banner(m, c - 2, 4, 3, "yellow", "south"); banner(m, c + 2, 4, 3, "yellow", "south")
    for z in range(5, z1):
        put(m, c, 1, z, MC + "light_blue_carpet")
    for s in (-1, 1):
        q = c + s * (w - 1)
        beds(m, S, [(q, 3)], 1); put(m, q, 1, 6, chest("east" if s < 0 else "west")); put(m, q, 1, 7, MC + "bookshelf" if level > 2 else barrel()); put(m, q, 1, 8, pot()); put(m, q, 1, z1 - 1, SU + "urn")
        put(m, c + s * (w - 2), H, 6, d.lantern()); put(m, c + s * (w - 2), H, z1 - 2, d.lantern())
        for z in range(5, z1 - 1, 3):
            slit(m, x0 if s < 0 else x1, H - 1, z)
        for x in range(c + 4 * s, c + (w - 1) * s, 3 * s):
            slit(m, x, H - 1, z1); slit(m, x, H - 1, 2)
    put(m, c, H, 7, d.lantern())
    ladder(m, x1 - 1, z1 - 2, 1, a - 1, "west"); hatch(m, x1 - 1, a - 1, z1 - 2, PALM, "west"); m.set(x1 - 2, 1, z1 - 2, None); put(m, x1 - 1, 1, z1 - 1, None)
    parapet(m, S, x0, 2, x1, z1, a, horns=False)
    cornice(m, x0, 2, x1, z1, a - 1, colours=[BLUE, SMOOTH, RED, SMOOTH] if level > 1 else None)
    frieze(m, x0, 2, x1, z1, 1, [RED]) if level > 1 else None
    reed_mat(m, x0 + 2, 4, x0 + 5, 8, a, S, h=4)
    if level > 1:                                                          # upper rooms with the window of appearance
        X0, X1, Z1 = c - w + 4 + (level > 3), c + w - 4 - (level > 3), z1 - 1
        b = cube(m, S, X0, 2, X1, Z1, a, 4, ceiling=False)
        for x in range(x0 + 2, x0 + 6):
            for z in range(4, 9):
                for y in range(a, a + 4):
                    if x < X0 and free(m, x, y, z) is False and ("thatch" in m.get(x, y, z) or "fence" in m.get(x, y, z)):
                        m.set(x, y, z, None)
        for dx in (-1, 0, 1):
            m.set(c + dx, a, Z1, RED if dx else BLUE); m.set(c + dx, a + 1, Z1, PANE); m.set(c + dx, a + 2, Z1, PANE); m.set(c + dx, a + 3, Z1, GOLD if dx == 0 else CARVED)
        door(m, X0, a, 5, WOOD, facing="west"); door(m, X1, a, 5, WOOD, facing="east")
        room(m, S, X0 + 1, 3, X1 - 1, Z1 - 1, a, 4); m.set(c, a + 3, 6, d.lantern())
        for z in range(4, 7):
            for x in (X0 + 1, X1 - 1):
                if "carpet" not in m.get(x, a, z):
                    m.set(x, a, z, None)
        for x in (c - 4, c + 4):
            if X0 < x < X1:
                slit(m, x, a + 2, Z1); slit(m, x, a + 2, 2)
        parapet(m, S, X0, 2, X1, Z1, b, horns=False); cornice(m, X0, 2, X1, Z1, b - 1, colours=[BLUE, SMOOTH, RED, SMOOTH])
        ladder(m, X1 - 1, Z1 - 1, a, b - 1, "north"); hatch(m, X1 - 1, b - 1, Z1 - 1, PALM, "north"); m.set(X1 - 1, a, Z1 - 2, None)
        reed_mat(m, c - 3, 3, c + 3, 7, b, S, h=4) if level > 2 else None
    # court wall and gate; from the fourth stage on a pylon
    for x in range(1, WX - 1):
        for z in range(z1 + 2, WZ - 1):
            if m.get(x, 0, z) == GRASS and level > 1:
                m.set(x, 0, z, mix(YARD, x, 0, z))
    if level > 1:
        h = 3
        yard_wall(m, 0, 17, WX - 1, WZ - 2, S.wall, sl(S.stair), gap={(x, WZ - 2) for x in range(c - 1, c + 2)} | {(x, 17) for x in range(1, WX - 1)}, h=h)
        if level < 4:
            for s in (-1, 1):
                for y in range(1, h + 3):
                    m.set(c + 2 * s, y, WZ - 2, SMOOTH if y < h + 2 else BLUE); m.set(c + 3 * s, y, WZ - 2, SMOOTH if y < h + 2 else RED)
            for x in range(c - 3, c + 4):
                m.set(x, h + 2, WZ - 2, [BLUE, SMOOTH, RED][x % 3]); m.set(x, h + 3, WZ - 2, sl(SMOOTH))
        else:
            ph = 9 if level == 4 else 12
            for s in (-1, 1):
                lo, hi = (c - 9, c - 2) if s < 0 else (c + 2, c + 9)
                pylon(m, lo, hi, WZ - 4, WZ - 1, ph)
                for y in range(1, ph + 4):
                    m.set(c + 4 * s, y, WZ - 1, f"{NS}stripped_cedar_log[axis=y]") if y < 7 else None
                for y, blk in ((3, BLUE), (6, RED)):
                    for x in range(lo + 1, hi):
                        if m.get(x, y, WZ - 1) in STONE:
                            m.set(x, y, WZ - 1, blk if (x + y) % 2 else SMOOTH)
            for x in range(c - 1, c + 2):
                for z in range(WZ - 4, WZ):
                    for y in range(1, 6):
                        m.set(x, y, z, None)
                    m.set(x, 6, z, CUT); m.set(x, 7, z, GOLD if x == c and z == WZ - 1 else SMOOTH); m.set(x, 8, z, sl(SMOOTH)); m.set(x, 0, z, mix(PAVE, x, 0, z))
        for s in (-1, 1):
            palm(m, c + 5 * s, 21, h=7, lean=-s if level > 2 else 0); palm(m, c + 11 * s, 19, h=6)
    else:
        palm(m, 4, 15, h=6); palm(m, 26, 14, h=7); jars(m, [(11, 13), (12, 13), (18, 13)])
    if level > 2:
        for s in (-1, 1):
            p, q = sorted((c + 8 * s, c + 12 * s)); pool(m, p, 21, q, 23, CUT, SMOOTH)
            for z in (20, 23):                                             # sphinx-like rams on plinths along the way
                x = c + 3 * s
                m.set(x, 1, z, CUT); m.set(x, 2, z, st(SMOOTH, "south")); m.set(x, 2, z + 1, None); m.set(x, 1, z - 1, CUT); m.set(x, 2, z - 1, sl(SMOOTH)); m.set(x, 3, z, sl(SMOOTH)) if False else None
    return m, (c, 1, WZ - 1)


def pylon_temple():
    """Temple of Amun: avenue of rams, two obelisks, pylon with flag masts, open court with a colonnade, columned hall, shrine."""
    WX, WZ = 29, 45
    m = Model(WX, 32, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    # enclosure walls of the temple house
    x0, x1 = 4, 24
    for z in range(1, 32):
        for x in range(x0, x1 + 1):
            m.set(x, 0, z, SMOOTH if (x + z) % 2 else CUT)
    def box(z0, z1, h):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                for y in range(1, h + 1):
                    if x in (x0, x1) or z in (z0, z1):
                        m.set(x, y, z, mix(STONE, x, y, z))
    box(1, 9, 8); box(9, 18, 10); box(18, 30, 7)
    # shrine: dark room with the gilded god in his boat
    for x in range(x0 + 1, x1):
        for z in range(2, 9):
            m.set(x, 9, z, SMOOTH)
        for z in range(10, 18):
            m.set(x, 11, z, SMOOTH)
    for x in range(x0, x1 + 1):
        for z in range(1, 10):
            put(m, x, 9, z, CUT)
        for z in range(9, 19):
            put(m, x, 11, z, CUT)
    for z, h in ((9, 5), (18, 7)):
        for x in range(c - 1, c + 2):
            for y in range(1, h + 1):
                m.set(x, y, z, None)
        for s in (-1, 1):
            for y in range(1, h + 2):
                m.set(c + 2 * s, y, z, RED if y % 3 == 0 else SMOOTH if y % 3 == 1 else BLUE)
        for x in range(c - 1, c + 2):
            m.set(x, h + 1, z, GOLD if x == c else BLUE)
    for y in range(1, 9):                                                 # side chapels
        for z in range(2, 9):
            for x in (c - 5, c + 5):
                m.set(x, y, z, mix(STONE, x, y, z))
    for s in (-1, 1):
        door(m, c + 5 * s, 1, 6, WOOD, facing="west" if s < 0 else "east")
        for z in (3, 5, 7):
            put(m, c + 9 * s, 1, z, [chest("east" if s < 0 else "west"), pot(), barrel()][(z - 3) // 2])
        put(m, c + 8 * s, 1, 2, MC + "bookshelf"); put(m, c + 7 * s, 1, 2, MC + "lectern[facing=south,has_book=false,powered=false]"); put(m, c + 7 * s, 8, 5, d.lantern())
        m.set(c + 3 * s, 1, 3, campfire()); m.set(c + 3 * s, 1, 7, pot())
    for x in range(c - 2, c + 3):
        m.set(x, 1, 3, SMOOTH); m.set(x, 1, 4, st(SMOOTH, "north"))
        m.set(x, 2, 3, st(PALM, "west" if x == c - 2 else "east", "top") if abs(x - c) == 2 else f"{PALM}_planks")
    m.set(c, 3, 3, GOLD); m.set(c, 4, 3, GOLD); m.set(c, 5, 3, SU + "gold_trapdoor[facing=south,half=bottom,open=false,powered=false,waterlogged=false]" if False else sl(MC + "smooth_sandstone")); m.set(c - 1, 3, 3, fence(PALM)); m.set(c + 1, 3, 3, fence(PALM))
    m.set(c, 8, 5, d.lantern())
    # columned hall
    for x in (c - 7, c - 4, c + 4, c + 7):
        for z in (12, 15):
            lotus_pillar(m, x, z, 1, 10)
    for z in range(10, 32):
        for x in (c - 1, c, c + 1):
            m.set(x, 0, z, BLUE if x != c else NS + "yellow_kaolin")
    for x, z in ((c, 12), (c, 16), (c - 6, 14), (c + 6, 14)):
        m.set(x, 10, z, d.lantern())
    for z in (11, 14, 16):
        slit(m, x0, 9, z); slit(m, x1, 9, z)
    # court: colonnade along both sides, altar in the open
    for z in (20, 23, 26, 29):
        for s in (-1, 1):
            lotus_pillar(m, c + 7 * s, z, 1, 6)
    for z in range(19, 30):
        for s in (-1, 1):
            for k in (7, 8, 9):
                m.set(c + k * s, 7, z, CUT if k == 7 else SMOOTH)
            put(m, c + 9 * s, 1, z, st(SMOOTH, "west" if s < 0 else "east")) if z % 3 else None
            put(m, c + 9 * s, 6, z, d.lantern()) if z % 5 == 1 else None
    for x in range(c - 1, c + 2):
        for z in (23, 24):
            m.set(x, 1, z, CUT)
    m.set(c, 2, 23, campfire()); m.set(c - 1, 2, 23, sl(SMOOTH)); m.set(c + 1, 2, 23, sl(SMOOTH)); m.set(c - 1, 1, 24, st(SMOOTH, "north")); m.set(c, 1, 24, st(SMOOTH, "north")); m.set(c + 1, 1, 24, st(SMOOTH, "north"))
    # painted bands
    for z0, z1, h in ((1, 9, 8), (9, 18, 10), (18, 30, 7)):
        frieze(m, x0, z0, x1, z1, 1, [RED]); frieze(m, x0, z0, x1, z1, h - 1, [BLUE, SMOOTH, GREEN, SMOOTH, RED, SMOOTH])
    cornice(m, x0, 1, x1, 9, 9); cornice(m, x0, 9, x1, 18, 11, colours=[BLUE, SMOOTH, RED, SMOOTH]); 
    for x in (x0 - 1, x1 + 1):
        for z in range(19, 30):
            put(m, x, 7, z, st(SMOOTH, "east" if x < c else "west", "top")); put(m, x, 8, z, sl(SMOOTH))
    # pylon
    H = 17
    for s in (-1, 1):
        lo, hi = (1, c - 3) if s < 0 else (c + 3, WX - 2)
        a0, a1, b0, b1 = pylon(m, lo, hi, 29, 34, H)
        for x in range(lo + 1, hi):                                       # reliefs: rows of coloured figures
            for y, blk in ((4, BLUE), (5, RED), (8, GREEN), (9, BLUE), (12, RED)):
                z = next((q for q in (34, 33, 32, 31) if m.get(x, y, q) in STONE), None)
                if z and mix([1, 1, 0, 1, 0, 0], x, y, 1):
                    m.set(x, y, z, blk)
        for k in (5, 9):                                                 # flag masts
            x = c + k * s
            for y in range(1, H + 5):
                m.set(x, y, 35, f"{NS}stripped_cedar_log[axis=y]")
            m.set(x, H + 5, 35, GOLD)
            for q in range(3):
                m.set(x + s, H + 4 - q, 35, MC + ("red_wool" if k == 5 else "light_blue_wool")) if q < 2 else None
    for x in range(c - 2, c + 3):                                         # the gate between the towers
        for z in range(29, 35):
            for y in range(1, 10):
                m.set(x, y, z, None if abs(x - c) < 2 and y < 8 else mix(STONE, x, y, z) if abs(x - c) == 2 or y >= 8 else None)
            m.set(x, 10, z, SMOOTH); m.set(x, 11, z, sl(SMOOTH))
    for s in (-1, 1):
        for y in range(1, 9):
            m.set(c + 2 * s, y, 34, RED if y % 2 else SMOOTH)
    m.set(c, 9, 34, GOLD); m.set(c - 1, 9, 34, BLUE); m.set(c + 1, 9, 34, BLUE); m.set(c - 2, 9, 34, GREEN); m.set(c + 2, 9, 34, GREEN)
    # obelisks and the avenue
    for s in (-1, 1):
        obelisk(m, c + 4 * s, 38, 13)
        for z in (39, 42):
            ram(m, c + 7 * s, z, -s) if False else None
        for z in (37, 40, 43):
            ram(m, c + 9 * s, z, -s)
    path(m, 1, 35, WX - 2, WZ - 1, PAVE)
    for s in (-1, 1):
        palm(m, c + 12 * s, 38, h=8, lean=-s); palm(m, c + 12 * s, 43, h=7)
        m.set(c + 4 * s, 0, 38, CUT)
    return m, (c, 1, WZ - 2)


def obelisk(m, x, z, h, y=1):
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(x + dx, y, z + dz, CUT)
    for q in range(1, h):
        m.set(x, y + q, z, MC + ("polished_granite" if q % 4 else "chiseled_red_sandstone"))
    m.set(x, y + h, z, GOLD); m.set(x, y + h + 1, z, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(x + dx, y + 1, z + dz, st(SMOOTH, f))


def ram(m, x, z, look):
    """Crouching ram on a plinth, looking along x."""
    for k in (-1, 0, 1):
        m.set(x + k, 1, z, CUT)
    f = "west" if look > 0 else "east"
    m.set(x - look, 2, z, st(SMOOTH, OPP[f])); m.set(x, 2, z, SMOOTH); m.set(x + look, 2, z, sl(SMOOTH))
    m.set(x, 3, z, CARVED if False else SMOOTH); m.set(x + look, 3, z, None); m.set(x, 4, z, sl(SMOOTH))


def pyramid():
    """Pyramid with a cased, gilded top, a burial chamber one can walk into, a chapel and a causeway."""
    n, WZ = 37, 45
    m = Model(n, 26, WZ)
    c = n // 2
    m.fill(0, 0, 0, n - 1, 0, WZ - 1, GRASS)
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, mix(YARD + [MC + "sand"], x, 0, z))
    cz, R = 17, 16
    for y in range(1, R + 2):                                              # stepped with stairs: smooth to the eye
        r = R - (y - 1)
        if r < 0:
            break
        for x in range(c - r, c + r + 1):
            for z in range(cz - r, cz + r + 1):
                e = max(abs(x - c), abs(z - cz)) == r
                top = y > R - 4
                if e and r > 0:
                    f = "south" if z == cz - r else "north" if z == cz + r else "east" if x == c - r else "west"
                    if abs(x - c) == abs(z - cz):
                        m.set(x, y, z, GOLD if top else CUT if y < 3 else SMOOTH)
                    else:
                        m.set(x, y, z, GOLD if top else st(SMOOTH, f))
                else:
                    m.set(x, y, z, GOLD if top else mix(STONE, x, y, z) if r - max(abs(x - c), abs(z - cz)) < 3 else MC + "sandstone")
    # corridor and burial chamber
    zf = cz + R
    for z in range(cz - 3, zf + 1):
        for x in (c,):
            for y in (1, 2, 3):
                m.set(x, y, z, None)
            m.set(x, 0, z, CUT if z % 2 else SMOOTH)
        if (z - cz) % 4 == 2 and z < zf - 2:
            m.set(c - 1, 2, z, SU + "sconce_wall[facing=east,lit=true]") if False else None
            m.set(c, 4, z, MC + "sandstone"); m.set(c, 3, z, d.lantern())
    for x in range(c - 4, c + 5):
        for z in range(cz - 6, cz + 3):
            for y in range(1, 6):
                m.set(x, y, z, None)
            e = x in (c - 4, c + 4) or z in (cz - 6, cz + 2)
            m.set(x, 0, z, BLUE if e else SMOOTH if (x + z) % 2 else CUT)
            m.set(x, 6, z, BLUE if (x + z) % 3 else GOLD)
    for x in range(c - 5, c + 6):
        for z in (cz - 7, cz + 3):
            for y in range(1, 6):
                if not (z == cz + 3 and x == c and y < 4):
                    m.set(x, y, z, [RED, SMOOTH, BLUE, SMOOTH, GREEN][(x + y) % 5] if y in (3, 4) else SMOOTH)
    for z in range(cz - 7, cz + 4):
        for x in (c - 5, c + 5):
            for y in range(1, 6):
                m.set(x, y, z, [RED, SMOOTH, BLUE, SMOOTH, GREEN][(z + y) % 5] if y in (3, 4) else SMOOTH)
    for x in (c - 1, c, c + 1):                                            # sarcophagus
        for z in (cz - 4, cz - 3):
            m.set(x, 1, z, GOLD if x == c else CUT); m.set(x, 2, z, sl(SMOOTH) if x != c else GOLD)
    for i, (x, z) in enumerate(((c - 3, cz - 5), (c - 2, cz - 5), (c + 2, cz - 5), (c + 3, cz - 5), (c - 3, cz + 1), (c + 3, cz + 1), (c - 3, cz - 2), (c + 3, cz - 2))):
        m.set(x, 1, z, [chest(), pot(), pot(), chest(), SU + "urn", SU + "urn", GOLD, barrel()][i])
    for s in (-1, 1):
        m.set(c + 3 * s, 5, cz - 3, d.lantern()); m.set(c + 3 * s, 1, cz, campfire()) if False else None
    # entrance and chapel before the south face
    for x in range(c - 4, c + 5):
        for z in range(zf - 1, zf + 6):
            e = abs(x - c) == 4 or z == zf + 5
            for y in range(1, 6):
                if e:
                    m.set(x, y, z, mix(STONE, x, y, z))
                elif z > zf or abs(x - c) < 2 and y < 4:
                    m.set(x, y, z, None)
            if z > zf - 1:
                m.set(x, 6, z, CUT if e else SMOOTH)
            m.set(x, 0, z, SMOOTH if (x + z) % 2 else CUT)
    for x in range(c - 3, c + 4):
        for y in range(1, 6):
            if abs(x - c) > 1 or y > 3:
                m.set(x, y, zf - 1, mix(STONE, x, y, zf - 1)); m.set(x, y, zf, SMOOTH if y != 3 else BLUE)
            elif x != c:
                m.set(x, y, zf, RED if y < 3 else BLUE); m.set(x, y, zf - 1, SMOOTH)
    for y in (1, 2, 3, 4):
        for x in (c - 1, c, c + 1):
            m.set(x, y, zf + 5, None if y < 4 else GOLD if x == c else BLUE)
        for s in (-1, 1):
            m.set(c + 2 * s, y, zf + 5, RED if y % 2 else SMOOTH)
    for s in (-1, 1):
        lotus_pillar(m, c + 2 * s, zf + 2, 1, 5) if False else None
        m.set(c + 3 * s, 1, zf + 2, campfire()); m.set(c + 3 * s, 1, zf + 4, pot()); m.set(c + 3 * s, 5, zf + 3, d.lantern())
    m.set(c, 5, zf + 3, d.lantern())
    cornice(m, c - 4, zf, c + 4, zf + 5, 6)
    for z in range(zf - 2, zf + 1):
        for x in (c - 5, c + 5):
            pass
    path(m, c - 2, zf + 6, c + 2, WZ - 1, PAVE)
    for s in (-1, 1):
        obelisk(m, c + 7 * s, zf + 6, 9)
        palm(m, c + 12 * s, zf + 7, h=7, lean=-s)
        ram(m, c + 4 * s, zf + 9, -s)
    return m, (c, 1, WZ - 2)


def granary():
    """Row of domed silos behind a wall, with the scribe's desk."""
    WX, WZ = 19, 15
    m = Model(WX, 13, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    path(m, 1, 1, WX - 2, WZ - 1, YARD)
    for cx in (4, 9, 14):
        cz = 4
        for x in range(cx - 2, cx + 3):
            for z in range(cz - 2, cz + 3):
                r = math.hypot(x - cx, z - cz)
                for y in range(1, 8):
                    R = 2.5 if y < 4 else [2.4, 2.0, 1.5, 0.6][y - 4]
                    if r <= R:
                        inner = r <= R - 1 and y < 6
                        m.set(x, y, z, (MC + "hay_block[axis=y]" if y < 3 else None) if inner else mix(MUD if y < 5 else WASH, x, y, z))
        m.set(cx, 1, cz + 2, tr(PALM, "south", "bottom", True) if False else MC + "barrel[facing=south,open=false]")
        m.set(cx, 7, cz, sl(MC + "mud_brick")); m.set(cx, 8, cz, None)
        for x in (cx - 1, cx, cx + 1):
            m.set(x, 4, cz + 2, [RED, WASH[0], BLUE][x - cx + 1]) if m.get(x, 4, cz + 2) != AIR else None
        for y in (1, 2, 3):
            m.set(cx + 1, y, cz + 3, f"{MC}ladder[facing=south,waterlogged=false]") if m.get(cx + 1, y, cz + 2) != AIR else None
    # threshing floor and scribe
    for x in range(12, 17):
        for z in range(9, 13):
            m.set(x, 0, z, MC + "hay_block[axis=y]" if (x + z) % 3 else MC + "packed_mud")
    m.set(14, 1, 10, SU + "fodder[layers=5]"); m.set(15, 1, 11, MC + "hay_block[axis=x]"); m.set(15, 1, 10, MC + "hay_block[axis=x]"); m.set(16, 1, 9, SU + "sack[open=false]"); m.set(16, 1, 10, SU + "sack[open=false]")
    canopy(m, 2, 9, 5, 12, 1, SAIL, PALM, h=4)
    m.set(3, 1, 10, MC + "lectern[facing=south,has_book=false,powered=false]"); m.set(4, 1, 10, MC + "bookshelf"); sit(m, 3, 1, 11, "north", PALM); jars(m, [(2, 13), (7, 9), (8, 9)])
    yard_wall(m, 0, 0, WX - 1, WZ - 1, MUD, sl(MC + "mud_brick"), gap={(x, WZ - 1) for x in (c - 1, c, c + 1)}, h=2)
    for x in (c - 2, c + 2):
        for y in (1, 2, 3):
            m.set(x, y, WZ - 1, WASH[0] if y < 3 else BLUE)
        m.set(x, 4, WZ - 1, d.lantern(False))
    return m, (c, 1, WZ - 2)


def brewery():
    """Bakers and brewers: conical ovens, vats, rows of beer jars under a mat roof."""
    WX, WZ = 17, 15
    m = Model(WX, 12, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); path(m, 0, 7, WX - 1, WZ - 1, YARD)
    top = cube(m, E1, 1, 1, 9, 7, 1, 4)
    gateway(m, E1, 5, 7); room(m, E1, 2, 2, 8, 6, 1, 2); m.set(5, 4, 4, d.lantern())
    slit(m, 1, 3, 4); slit(m, 3, 3, 7); slit(m, 7, 3, 7); slit(m, 9, 3, 3)
    ladder(m, 8, 6, 1, top - 1, "north"); hatch(m, 8, top - 1, 6, PALM, "north"); put(m, 8, 1, 5, None)
    parapet(m, E1, 1, 1, 9, 7, top, horns=False); reed_mat(m, 2, 2, 5, 5, top, E1); jars(m, [(7, 2), (7, 3), (8, 2)], top)
    frieze(m, 1, 1, 9, 7, 4, [RED, WASH[0], BLUE, WASH[0]])
    reed_mat(m, 10, 1, 15, 7, 1, E1, h=5)                                  # open work hall
    for i, x in enumerate((11, 13, 15)):
        m.set(x, 1, 2, MC + ["water_cauldron[level=3]", "barrel[facing=up,open=false]", "water_cauldron[level=3]"][i]); m.set(x - 1, 1, 2, pot())
    m.set(11, 1, 5, MC + "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=false]"); m.set(12, 1, 5, MC + "crafting_table"); m.set(14, 1, 5, MC + "composter[level=6]"); m.set(13, 4, 4, d.lantern())
    for i, (x, z) in enumerate(((3, 11), (7, 11))):                         # ovens
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m.set(x + dx, 1, z + dz, MC + "packed_mud" if dx and dz else MC + "mud_bricks"); m.set(x + dx, 2, z + dz, st(MC + "mud_brick", "east" if dx < 0 else "west" if dx > 0 else "south" if dz < 0 else "north") if (dx == 0) != (dz == 0) else MC + "mud_bricks" if dx == 0 else None)
        m.set(x, 3, z, campfire() if i else sl(MC + "mud_brick")); m.set(x, 1, z + 1, MC + "furnace[facing=south,lit=true]")
    for x in range(11, 16):
        put(m, x, 1, 11, pot() if x % 2 else SU + "urn")
    m.set(12, 1, 13, SU + "sack[open=false]"); m.set(13, 1, 13, SU + "sack[open=false]"); palm(m, 15, 13, h=6)
    return m, (c, 1, WZ - 2)


def watch():
    n = 11
    m = Model(n, 22, n)
    c = n // 2
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS); path(m, c - 1, 8, c + 1, n - 1, YARD)
    a = cube(m, E1, 1, 1, 9, 8, 1, 5)
    b = cube(m, E2, 2, 2, 8, 7, a, 5, ceiling=False)
    gateway(m, E1, c, 8); room(m, E1, 2, 2, 8, 7, 1, 1); m.set(5, 5, 5, d.lantern())
    for y in range(1, b):
        m.set(3, y, 3, f"{MC}ladder[facing=south,waterlogged=false]")
        if y not in (a - 1, b - 1):
            m.set(3, y, 2, mix(MUD if y < a else WASH, 3, y, 2))
    m.set(3, 1, 4, None); hatch(m, 3, b - 1, 3, PALM); put(m, 2, 1, 3, None)
    m.set(5, a, 3, MC + "fletching_table"); m.set(6, a, 3, barrel()); m.set(7, a, 3, chest()); m.set(5, a + 4, 5, d.lantern())
    for x, z in ((2, 5), (8, 5), (c, 2), (c + 2, 7), (c - 2, 7)):
        slit(m, x, a + 2, z)
    door(m, c, a, 7, WOOD)
    parapet(m, E1, 1, 1, 9, 8, a, gap={(x, z) for x in range(2, 9) for z in range(2, 8)}); parapet(m, E2, 2, 2, 8, 7, b)
    cornice(m, 2, 2, 8, 7, b - 1, colours=[BLUE, SMOOTH, RED, SMOOTH])
    m.set(5, b, 4, CUT); m.set(5, b + 1, 4, CUT); m.set(5, b + 2, 4, campfire())
    return m, (c, 1, n - 2)


def chapel():
    """Household god's chapel: small pylon, court with offering table, shrine."""
    n, WZ = 13, 17
    m = Model(n, 14, WZ)
    c = n // 2
    m.fill(0, 0, 0, n - 1, 0, WZ - 1, GRASS); path(m, 1, 1, n - 2, WZ - 1, PAVE)
    top = cube(m, E3, 2, 1, 10, 6, 1, 5, ceiling=False)
    for x in (c - 1, c, c + 1):
        for y in (1, 2, 3):
            m.set(x, y, 6, None)
        m.set(x, 4, 6, GOLD if x == c else BLUE)
    for s in (-1, 1):
        for y in (1, 2, 3, 4):
            m.set(c + 2 * s, y, 6, RED if y % 2 else SMOOTH)
        lotus_pillar(m, c + 2 * s, 4, 1, 5); m.set(c + 3 * s, 1, 2, campfire()); m.set(c + 3 * s, 1, 5, pot())
        slit(m, c + 4 * s, 4, 3)
    m.set(c, 1, 2, CUT); m.set(c, 2, 2, GOLD); m.set(c, 3, 2, st(MC + "waxed_cut_copper", "south")); m.set(c - 1, 1, 2, st(SMOOTH, "east")); m.set(c + 1, 1, 2, st(SMOOTH, "west")); m.set(c, 5, 3, d.lantern())
    parapet(m, E3, 2, 1, 10, 6, top, horns=False); cornice(m, 2, 1, 10, 6, top - 1, colours=[BLUE, SMOOTH, RED, SMOOTH]); frieze(m, 2, 1, 10, 6, 1, [RED])
    m.set(c, 1, 9, CUT); m.set(c, 2, 9, MC + "yellow_carpet"); m.set(c - 1, 1, 9, st(SMOOTH, "east", "top")); m.set(c + 1, 1, 9, st(SMOOTH, "west", "top"))
    for x in (1, n - 2):
        for z in (8, 11):
            m.set(x, 1, z, st(SMOOTH, "west" if x == 1 else "east"))
    yard_wall(m, 0, 7, n - 1, WZ - 2, WASH, sl(SMOOTH), gap={(x, WZ - 2) for x in range(c - 1, c + 2)} | {(x, 7) for x in range(1, n - 1)}, h=1)
    for s in (-1, 1):
        lo, hi = (1, c - 2) if s < 0 else (c + 2, n - 2)
        for y in range(1, 7):
            for x in range(lo, hi + 1):
                for z in (WZ - 3, WZ - 2):
                    m.set(x, y, z, mix(STONE, x, y, z) if y != 4 else [BLUE, SMOOTH, RED][x % 3])
        cornice(m, lo, WZ - 3, hi, WZ - 2, 6)
        for x in range(lo, hi + 1):
            for z in (WZ - 3, WZ - 2):
                m.set(x, 7, z, sl(SMOOTH))
    for x in (c - 1, c, c + 1):
        for z in (WZ - 3, WZ - 2):
            for y in (1, 2, 3, 6, 7):
                m.set(x, y, z, None)
            m.set(x, 4, z, CUT if x != c else GOLD); m.set(x, 5, z, sl(SMOOTH))
    palm(m, 2, 10, h=6) if False else None
    return m, (c, 1, WZ - 2)


def shaduf_garden():
    """Fields on both sides of a channel, a shaduf lifting water, date palms and papyrus."""
    n = 15
    m = Model(n, 13, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            if z in (6, 7, 8) and 0 < x < n - 1:
                m.set(x, 0, z, MC + "water[level=0]" if z == 7 else MC + "packed_mud")
            elif 1 < x < n - 2 and z not in (0, n - 1) and x != c:
                m.set(x, 0, z, MC + "farmland[moisture=7]"); m.set(x, 1, z, MC + ["wheat[age=7]", "wheat[age=6]", "carrots[age=7]", "beetroots[age=3]"][(x // 3 + (z > 7) * 2) % 4])
            else:
                m.set(x, 0, z, mix(YARD, x, 0, z))
    for z in (6, 8):
        put(m, c, 1, z, None)
    m.set(c, 0, 7, f"{PALM}_planks")
    # shaduf: two posts, a long arm with a counterweight of mud and a bucket
    for x in (4, 4):
        for y in (1, 2, 3):
            m.set(x, y, 5, fence(PALM))
    m.set(4, 0, 5, MC + "packed_mud"); m.set(4, 4, 5, f"{NS}stripped_cedar_log[axis=z]"); m.set(4, 4, 4, f"{NS}stripped_cedar_log[axis=z]"); m.set(4, 5, 6, f"{NS}stripped_cedar_log[axis=z]"); m.set(4, 5, 7, f"{NS}stripped_cedar_log[axis=z]")
    m.set(4, 3, 3, MC + "packed_mud"); m.set(4, 4, 3, f"{NS}stripped_cedar_log[axis=z]")
    for y in (4, 3):
        m.set(4, y, 7, MC + "chain[axis=y,waterlogged=false]")
    m.set(4, 2, 7, MC + "cauldron"); m.set(4, 1, 4, None); m.set(4, 1, 3, None)
    palm(m, 0, 2, h=7, lean=1); palm(m, n - 1, 4, h=6, lean=-1); palm(m, n - 1, 12, h=7, lean=-1); palm(m, 0, 11, h=6)
    for x in (2, 11, 12):
        m.set(x, 1, 6, MC + "sugar_cane[age=0]"); m.set(x, 2, 6, MC + "sugar_cane[age=0]"); m.set(x, 0, 6, MC + "sand")
    return m, (c, 1, n - 1)


def square_obelisk():
    """Plaza centre: obelisk of red granite on steps, with four small palms and offering bowls."""
    n = 11
    m = Model(n, 18, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            r = max(abs(x - c), abs(z - c))
            m.set(x, 0, z, mix(PAVE, x, 0, z) if r > 3 else BLUE if r == 3 and (x + z) % 2 else SMOOTH)
            if r == 2:
                f = "south" if z == c - 2 else "north" if z == c + 2 else "east" if x == c - 2 else "west"
                m.set(x, 1, z, CUT if abs(x - c) == abs(z - c) else st(SMOOTH, f))
            elif r < 2:
                m.set(x, 1, z, SMOOTH)
    obelisk(m, c, c, 12, y=2)
    for x, z in ((c - 4, c - 4), (c + 4, c - 4), (c - 4, c + 4), (c + 4, c + 4)):
        m.set(x, 1, z, CUT); m.set(x, 2, z, campfire())
    return m, (c, 1, n - 1)


PIECES = {f"house{l}": (lambda l=l: house(l)) for l in range(1, 6)}
PIECES.update({f"hut{l}": (lambda l=l: hut(l)) for l in range(1, 4)})
PIECES.update({f"nomarch{l}": (lambda l=l: nomarch(l)) for l in range(1, 6)})
PIECES.update(pylon_temple=pylon_temple, pyramid=pyramid, granary=granary, brewery=brewery, watch=watch, chapel=chapel, shaduf_garden=shaduf_garden, square_obelisk=square_obelisk)

if __name__ == "__main__":
    write(PIECES, "egypt")
