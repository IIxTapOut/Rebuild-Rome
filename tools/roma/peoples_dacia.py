"""Levelled Dacian/Thracian houses: from a thatched one-room hut to the tower house of the Dacian nobles
(stone ground floor in murus dacicus, brick storey, open timber gallery – as excavated at Costești).

    python3 tools/roma/peoples_dacia.py
"""
from peoples_parts import *

SP, DO = MC + "spruce", MC + "dark_oak"
POST, BEAM = log("spruce", stripped=True), MC + "stripped_spruce_log"
DARKPOST = log("dark_oak")
STONES = [MC + "polished_andesite", MC + "andesite", MC + "polished_andesite", MC + "stone_bricks"]
RUBBLE = [MC + "andesite", MC + "cobblestone", MC + "stone", MC + "andesite"]
THATCH, THATCH2 = NS + "xeric_thatch", NS + "evergreen_thatch"
DAUB, BRACE = SU + "daub", SU + "daub_brace"
YARD = [MC + "coarse_dirt", MC + "dirt_path", MC + "dirt_path", MC + "packed_mud"]
W = 19


def furnish(m, x0, z0, x1, z1, y, level):
    """One living room: hearth in the middle, beds at the back, store and loom, table from level 3."""
    cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
    hearth(m, cx, cz, MC + "stone_bricks", y)
    bed(m, x0, y, z0, "brown"); m.set(x0 + 1, y, z0, chest())
    bed(m, x1, y, z0, "red"); m.set(x1 - 1, y, z0, MC + "loom[facing=south]")
    m.set(x0, y, z1, SU + "sack[open=false]"); m.set(x0, y + 1, z1, AIR)
    m.set(x1, y, z1, barrel()); m.set(x1, y + 1, z1, pot())
    shelf(m, x0, y + 1, z1 - 1, "east")
    if x1 - x0 >= 8:
        table(m, cx + 3, cz, y)
        m.set(cx - 3, y, z0, MC + "bookshelf" if level > 3 else barrel("south"))
    if level > 2:                                                      # woven rug before the beds, light on the gable walls
        for x in range(cx - 2, cx + 3):
            put(m, x, y, z0 + 1, MC + ("red_carpet" if (x - cx) % 2 else "purple_carpet"))
        sconce(m, x0, y + 1, cz - 1, "east"); sconce(m, x1, y + 1, cz - 1, "west")


def house(level):
    m = Model(W, 26, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    c = W // 2
    door_z = {1: 10, 2: 10, 3: 10, 4: 11, 5: 11}[level]
    # path from the gate to the door, trodden yard
    ground(m, c - 1, door_z + 1, c + 1, W - 1, YARD if level < 4 else [MC + "andesite", MC + "polished_andesite", MC + "gravel", MC + "andesite"])
    for x in range(c - 4, c + 5):
        for z in range(door_z + 1, door_z + 4):
            if (x * 7 + z * 5) % 4:
                m.set(x, 0, z, mix(YARD, x, 0, z))
    if level <= 2:
        cottage(m, level, c)
    elif level == 3:
        longhouse(m, c)
    elif level == 4:
        two_storeys(m, c)
    else:
        tower_house(m, c)
    yard(m, level, c)
    return m, (c, 1, W - 2)


def cottage(m, level, c):
    x0, z0, x1, z1 = (5, 4, 13, 10) if level == 1 else (4, 3, 14, 10)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "packed_mud")
    y0 = 1
    if level == 2:
        masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE); y0 = 2
    timber(m, x0, z0, x1, z1, y0, 3, log("spruce"), DAUB, BRACE, every=4)
    ring_beam(m, x0, z0, x1, z1, 4, MC + "spruce_log")
    door(m, c, 1, z1); m.set(c, 3, z1, log("spruce", "x"))
    m.set(c - 1, 1, z1, log("spruce")); m.set(c + 1, 1, z1, log("spruce"))
    for q in (2, 3):
        m.set(c - 1, q, z1, log("spruce")); m.set(c + 1, q, z1, log("spruce"))
    for x in (x0 + 2, x1 - 2):
        window(m, x, 2, z1, "south", SP, box=level == 2)
    window(m, x0, 2, (z0 + z1) // 2, "west", SP); window(m, x1, 2, (z0 + z1) // 2, "east", SP)
    top = roof(m, x0, z0, x1, z1, 5, THATCH, THATCH2, over=1, gable=lambda x, y, z: DAUB, ridge=sl(THATCH2))
    zm = (z0 + z1) // 2
    # smoke hole and crossed gable poles
    for x in (x0 - 1, x1 + 1):
        finial(m, x, zm, SP)
    m.set(x0, top - 2, zm, tr(DO, "west", "top", True)); m.set(x1, top - 2, zm, tr(DO, "east", "top", True))
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, level)
    m.set(c, 4, z0 + 2, None); m.set(c, 4, zm, SU + "rope_chandelier")
    if level == 2:
        porch(m, c, z1, THATCH, 2)


def porch(m, c, z1, roof_block, half, y=4, post=None):
    for x in (c - half, c + half):
        for q in range(1, y):
            m.set(x, q, z1 + 2, post or fence(SP))
        m.set(x, 0, z1 + 2, MC + "andesite")
    for x in range(c - half - 1, c + half + 2):
        m.set(x, y, z1 + 2, st(roof_block, "north")); m.set(x, y + 1, z1 + 1, st(roof_block, "north"))
        put(m, x, y, z1 + 1, sl(SP, "top"))
    m.set(c - half, 1, z1 + 1, pot()); m.set(c + half, 1, z1 + 1, st(SP, "north"))
    m.set(c, y - 1, z1 + 2, d.lantern()); m.set(c, y, z1 + 2, st(roof_block, "north"))


def longhouse(m, c):
    x0, z0, x1, z1 = 3, 3, 15, 10
    m.fill(x0, 0, z0, x1, 0, z1, MC + "spruce_planks")
    masonry(m, x0, z0, x1, z1, 1, 1, STONES, MC + "polished_andesite")
    timber(m, x0, z0, x1, z1, 2, 4, POST, DAUB, BRACE, every=3)
    ring_beam(m, x0, z0, x1, z1, 5, BEAM)
    door(m, c, 1, z1); m.set(c, 3, z1, BEAM + "[axis=x]")
    for q in (1, 2, 3):
        m.set(c - 1, q, z1, POST); m.set(c + 1, q, z1, POST)
    for x in (x0 + 2, x1 - 2):
        window(m, x, 2, z1, "south", SP, box=True, h=2)
    for z in (5, 8):
        window(m, x1, 3, z, "east", SP)
    window(m, x0, 3, 6, "west", SP)
    top = roof(m, x0, z0, x1, z1, 6, SP, DO, over=1, gable=lambda x, y, z: SU + "daub_frame" if y > 7 else DAUB, ridge=sl(DO))
    m.fill(x0 + 1, 5, z0 + 1, x1 - 1, 5, z1 - 1, sl(SP, "top"))
    for x in (x0 - 1, x1 + 1):
        finial(m, x, (z0 + z1) // 2, DO)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 3)
    m.set(c, 5, (z0 + z1) // 2, None); m.set(c, 4, (z0 + z1) // 2, SU + "rope_chandelier")
    m.set(c, 5, (z0 + z1) // 2, BEAM + "[axis=z]")
    porch(m, c, z1, SP, 2)
    # lean-to stable at the east side
    for z in (4, 9):
        for q in (1, 2, 3):
            m.set(18, q, z, log("spruce"))
    for z in range(3, 11):
        m.set(18, 4, z, st(SP, "west")); m.set(17, 5, z, st(SP, "west")); m.set(16, 5, z, sl(SP, "top")) if free(m, 16, 5, z) else None
        m.set(17, 4, z, sl(SP, "top")); m.set(16, 0, z, MC + "coarse_dirt"); m.set(17, 0, z, MC + "coarse_dirt"); m.set(18, 0, z, MC + "coarse_dirt")
    for z in (5, 6, 7, 8):
        m.set(18, 1, z, fence(SP))
    m.set(16, 1, 4, MC + "hay_block[axis=y]"); m.set(17, 1, 4, MC + "hay_block[axis=x]"); m.set(16, 2, 4, SU + "fodder[layers=6]")
    m.set(16, 1, 8, MC + "water_cauldron[level=3]"); m.set(17, 1, 9, SU + "fodder[layers=2]")


def stone_base(m, x0, z0, x1, z1, y1, c, bands=True):
    masonry(m, x0, z0, x1, z1, 1, y1, STONES, MC + "polished_andesite")
    if bands:                                                          # timber lacing of the murus dacicus
        for x in range(x0 + 1, x1):
            for z in (z0, z1):
                if (x - x0) % 2 == 0:
                    m.set(x, y1 - 1, z, MC + "spruce_log[axis=z]")
        for z in range(z0 + 1, z1):
            for x in (x0, x1):
                if (z - z0) % 2 == 0:
                    m.set(x, y1 - 1, z, MC + "spruce_log[axis=x]")
    door(m, c, 1, z1, wood="dark_oak")
    for s in (-1, 1):
        for q in (1, 2, 3):
            m.set(c + s, q, z1, MC + "polished_andesite")
        m.set(c + s, 3, z1, st(MC + "polished_andesite", "west" if s < 0 else "east", "top"))
    m.set(c, 3, z1, MC + "chiseled_stone_bricks")


def two_storeys(m, c):
    x0, z0, x1, z1 = 4, 3, 14, 11
    m.fill(x0, 0, z0, x1, 0, z1, MC + "polished_andesite")
    stone_base(m, x0, z0, x1, z1, 3, c)
    for x in (x0 + 2, x1 - 2):
        m.set(x, 2, z1, wall(MC + "andesite")); m.set(x, 2, z0, wall(MC + "andesite"))
    # jettied upper floor on beam ends
    X0, Z0, X1, Z1 = x0 - 1, z0 - 1, x1 + 1, z1 + 1
    m.fill(X0, 4, Z0, X1, 4, Z1, MC + "spruce_planks")
    for x in range(X0, X1 + 1, 2):
        put(m, x, 3, Z0, BEAM + "[axis=z]"); put(m, x, 3, Z1, BEAM + "[axis=z]")
    timber(m, X0, Z0, X1, Z1, 5, 7, POST, DAUB, BRACE, every=4)
    ring_beam(m, X0, Z0, X1, Z1, 8, BEAM)
    for x in (X0 + 2, X1 - 2):
        window(m, x, 5, Z1, "south", DO, box=True, h=2)
        window(m, x, 6, Z0, "north", DO)
    window(m, X0, 6, 5, "west", DO); window(m, X1, 6, 5, "east", DO); window(m, X1, 6, 9, "east", DO)
    top = roof(m, X0, Z0, X1, Z1, 9, SP, DO, over=1, gable=lambda x, y, z: SU + ("daub_cross_brace" if y == 10 else "daub_frame"), ridge=sl(DO))
    finial(m, X0 - 1, 7, DO); finial(m, X1 + 1, 7, DO)
    # balcony over the door on two posts, door to it
    door(m, c, 5, Z1, wood="spruce")
    m.set(c, 7, Z1, BEAM + "[axis=x]")
    for x in range(c - 2, c + 3):
        m.set(x, 4, Z1 + 1, sl(SP, "top")); m.set(x, 4, Z1 + 2, sl(SP, "top"))
        m.set(x, 5, Z1 + 2, fence(SP))
    for x in (c - 2, c + 2):
        m.set(x, 5, Z1 + 1, fence(SP))
        for q in (1, 2, 3):
            m.set(x, q, Z1 + 2, POST)
        m.set(x, 0, Z1 + 2, MC + "polished_andesite")
    m.set(c, 3, Z1 + 1, d.lantern())
    # outside stairs on the west side to the upper floor
    door(m, X0, 5, 9, facing="west")
    for i in range(4):
        z = 5 + i
        m.set(X0 - 1, 1 + i, z, st(SP, "south"))
        for q in range(1, 1 + i):
            m.set(X0 - 1, q, z, MC + "andesite")
    m.set(X0 - 1, 4, 9, MC + "spruce_planks"); m.set(X0 - 1, 4, 10, sl(SP, "top"))
    for q in (1, 2, 3):
        m.set(X0 - 1, q, 9, MC + "andesite")
    m.set(X0 - 1, 5, 10, fence(SP))
    # ground floor: store and stable; upper floor: living
    furnish(m, X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, 5, 4)
    m.set(X0 + 1, 5, 9, None)
    for x in range(x0 + 1, x1):
        if x % 2 == 0:
            m.set(x, 1, z0 + 1, barrel() if x % 4 == 0 else SU + "sack[open=false]")
    m.set(x0 + 1, 2, z0 + 1, barrel("south")); m.set(x1 - 1, 1, z0 + 2, MC + "hay_block[axis=y]")
    m.set(x1 - 1, 1, z1 - 2, MC + "smithing_table"); m.set(x0 + 1, 1, z1 - 2, chest("east"))
    m.set(c, 3, 7, d.lantern())
    m.set(c, 7, 7, SU + "rope_chandelier")
    m.set(c, 8, 7, BEAM + "[axis=z]")


def tower_house(m, c):
    x0, z0, x1, z1 = 4, 3, 14, 11
    m.fill(x0, 0, z0, x1, 0, z1, MC + "polished_andesite")
    # battered foot
    for x in range(x0 - 1, x1 + 2):
        m.set(x, 1, z0 - 1, st(MC + "andesite", "south"))
        if abs(x - c) > 1:
            m.set(x, 1, z1 + 1, st(MC + "andesite", "north"))
    for z in range(z0, z1 + 1):
        m.set(x0 - 1, 1, z, st(MC + "andesite", "east")); m.set(x1 + 1, 1, z, st(MC + "andesite", "west"))
    stone_base(m, x0, z0, x1, z1, 5, c)
    for z in (5, 9):
        m.set(x0, 3, z, wall(MC + "andesite")); m.set(x1, 3, z, wall(MC + "andesite"))
    for x in (6, 12):
        m.set(x, 3, z0, wall(MC + "andesite")); m.set(x, 3, z1, wall(MC + "andesite"))
    # brick storey
    m.fill(x0, 5, z0, x1, 5, z1, MC + "spruce_planks")
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                m.set(x, 5, z, MC + "polished_andesite")
                for y in (6, 7, 8):
                    corner = x in (x0, x1) and z in (z0, z1)
                    m.set(x, y, z, MC + "polished_andesite" if corner else mix([MC + "bricks", MC + "bricks", MC + "mud_bricks", MC + "bricks"], x, y, z))
                m.set(x, 9, z, BEAM + ("[axis=x]" if z in (z0, z1) else "[axis=z]"))
    for x in (6, 12):
        window(m, x, 7, z1, "south", DO, box=True); window(m, x, 7, z0, "north", DO)
    m.set(c, 7, z1, PANE); m.set(c, 8, z1, st(MC + "brick", "south", "top"))
    window(m, x0, 7, 7, "west", DO); window(m, x1, 7, 7, "east", DO)
    # open timber gallery all round
    X0, Z0, X1, Z1 = x0 - 1, z0 - 1, x1 + 1, z1 + 1
    m.fill(X0, 10, Z0, X1, 10, Z1, MC + "spruce_planks")
    for x in range(X0, X1 + 1):
        for z in (Z0, Z1):
            m.set(x, 9, z, st(SP, "south" if z == Z0 else "north", "top") if x % 2 else BEAM + "[axis=z]")
            m.set(x, 11, z, fence(SP))
    for z in range(Z0, Z1 + 1):
        for x in (X0, X1):
            m.set(x, 9, z, st(SP, "east" if x == X0 else "west", "top") if z % 2 else BEAM + "[axis=x]")
            m.set(x, 11, z, fence(SP))
    for x in range(X0, X1 + 1, 4):
        for z in (Z0, Z1):
            for y in (11, 12, 13):
                m.set(x, y, z, log("spruce", stripped=True))
    for z in (Z0 + 5,):
        for x in (X0, X1):
            for y in (11, 12, 13):
                m.set(x, y, z, log("spruce", stripped=True))
    ring_beam(m, X0, Z0, X1, Z1, 14, BEAM)
    for x in range(X0 + 1, X1):
        for z in (Z0, Z1):
            if (x - X0) % 4 in (1, 3):
                put(m, x, 13, z, st(SP, "west" if (x - X0) % 4 == 1 else "east", "top"))
    top = hip(m, X0, Z0, X1, Z1, 15, SP, DO, over=1)
    for x in range(X0 + 6, X1 - 5):
        finial(m, x, 7, DO)
    # rooms
    m.set(x0 + 1, 1, z0 + 1, chest()); m.set(x0 + 2, 1, z0 + 1, barrel()); m.set(x0 + 3, 1, z0 + 1, barrel()); m.set(x0 + 2, 2, z0 + 1, barrel("south"))
    m.set(x1 - 1, 1, z0 + 1, MC + "smithing_table"); m.set(x1 - 2, 1, z0 + 1, SU + "sack[open=false]"); m.set(x1 - 3, 1, z0 + 1, SU + "urn")
    table(m, c + 3, 8, 1, DO); m.set(c, 4, 7, d.lantern())
    for y in range(1, 10):                                             # ladder through both floors
        m.set(x0 + 1, y, 7, MC + "ladder[facing=east,waterlogged=false]")
    m.set(x0, 7, 7, MC + "bricks"); m.set(x0 - 1, 7, 6, None); m.set(x0 - 1, 7, 8, None)
    furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 6, 5)
    m.set(x0 + 1, 6, 7, MC + "ladder[facing=east,waterlogged=false]"); m.set(x0 + 1, 7, 7, MC + "ladder[facing=east,waterlogged=false]")
    m.set(x0 + 1, 10, 7, tr(SP, "east", "top"))
    m.set(c, 9, 7, d.lantern())
    m.set(X0 + 2, 11, Z0 + 1, MC + "target"); m.set(X1 - 1, 11, Z1 - 1, barrel()); m.set(X1 - 2, 11, Z1 - 1, MC + "fletching_table")
    for x in (X0 + 4, X1 - 4):
        m.set(x, 14, 7, BEAM + "[axis=z]"); m.set(x, 13, 7, d.lantern())
    # porch steps and torches, colours of the house
    m.set(c, 0, z1 + 1, MC + "polished_andesite")
    for s in (-2, 2):
        m.set(c + s, 1, z1 + 1, MC + "polished_andesite"); m.set(c + s, 2, z1 + 1, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        banner(m, c + s, 8, z1 + 1, "purple", "south")
    m.set(c + 3, 8, z1 + 1, None)


def yard(m, level, c):
    e = W - 1
    if level == 1:
        garden(m, 1, 12, 4, 16)
        m.set(14, 1, 12, MC + "hay_block[axis=y]"); m.set(15, 1, 12, MC + "hay_block[axis=y]"); m.set(15, 1, 13, MC + "hay_block[axis=x]"); m.set(15, 2, 12, MC + "hay_block[axis=z]")
        hearth(m, 13, 15, MC + "cobblestone"); m.set(12, 1, 15, log("spruce", "z")); m.set(13, 1, 16, log("spruce", "x"))
        for x in range(1, 5):
            put(m, x, 1, 17, fence(SP))
    elif level == 2:
        garden(m, 1, 12, 5, 16)
        for x in range(13, 17):
            for q in (1, 2):
                m.set(x, q, 2, log("spruce", "z"))
            m.set(x, 3, 2, sl(SP))
        well(m, 15, 14, MC + "andesite", SP, SP)
        m.set(1, 1, 3, MC + "beehive[facing=south,honey_level=3]"); m.set(1, 1, 5, MC + "beehive[facing=east,honey_level=1]")
    elif level == 3:
        garden(m, 1, 12, 5, 16)
        well(m, 14, 14, MC + "andesite", SP, SP)
        m.set(1, 1, 4, MC + "beehive[facing=west,honey_level=3]"); m.set(1, 1, 7, MC + "composter[level=5]")
    else:
        garden(m, 1, 14, 5, 17) if level == 4 else None
        if level == 4:
            well(m, 15, 15, MC + "polished_andesite", SP, DO)
            m.set(1, 1, 12, MC + "composter[level=5]")
        else:
            pergola(m, 1, 13, 5, 16, SP)
            table(m, 3, 15); m.set(3, 1, 13, SU + "urn"); m.set(1, 0, 14, MC + "coarse_dirt")
            well(m, 15, 14, MC + "polished_andesite", DO, DO)
            for x, z in ((1, 1), (17, 1)):
                m.set(x, 1, z, MC + "rose_bush[half=lower]"); m.set(x, 2, z, MC + "rose_bush[half=upper]")
    gap = {(c - 1, e), (c, e), (c + 1, e)}
    if level in (2, 3):
        yard_fence(m, 0, 11, e, e, SP, gap=gap | {(x, 11) for x in range(0, e + 1)}, post=log("spruce"))
        for x in (c - 2, c + 2):
            m.set(x, 1, e, log("spruce")); m.set(x, 2, e, d.lantern(False) if level == 3 else fence(SP))
    if level >= 4:
        yard_wall(m, 0, 0, e, e, STONES if level == 5 else RUBBLE, sl(MC + "andesite"), gap=gap, h=1 if level == 4 else 2)
        for x in (c - 2, c + 2):
            for q in range(1, 5 if level == 5 else 4):
                m.set(x, q, e, MC + "polished_andesite" if level == 5 else log("spruce"))
        if level == 5:
            for x in range(c - 3, c + 4):
                m.set(x, 5, e, sl(DO)); m.set(x, 4, e, BEAM + "[axis=x]") if abs(x - c) < 2 else None
            m.set(c, 3, e, d.lantern())
            m.set(c - 2, 5, e, MC + "dark_oak_planks"); m.set(c + 2, 5, e, MC + "dark_oak_planks"); m.set(c, 6, e, sl(DO))
        else:
            for x in (c - 2, c + 2):
                m.set(x, 4, e, d.lantern(False))


def hut(level):
    """Small home (13 × 13) for the gaps: pit hut, plinth house, house with a sleeping loft and gable balcony."""
    n, c = 13, 6
    m = Model(n, 18, n)
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS)
    x0, z0, x1, z1 = (3, 2, 9, 7) if level == 1 else (2, 2, 10, 8)
    ground(m, c - 1, z1 + 1, c + 1, n - 1, YARD)
    m.fill(x0, 0, z0, x1, 0, z1, MC + ("packed_mud" if level < 3 else "spruce_planks"))
    y0 = 1 if level == 1 else 2
    if level > 1:
        masonry(m, x0, z0, x1, z1, 1, 1, RUBBLE if level == 2 else STONES)
    timber(m, x0, z0, x1, z1, y0, 3, log("spruce") if level < 3 else POST, DAUB, BRACE, every=4)
    ring_beam(m, x0, z0, x1, z1, 4, BEAM if level == 3 else MC + "spruce_log")
    door(m, c, 1, z1); m.set(c, 3, z1, BEAM + "[axis=x]")
    if level > 1:
        window(m, x0 + 2, 2, z1, "south", SP, box=level == 3); window(m, x1 - 2, 2, z1, "south", SP, box=level == 3)
    window(m, x0, 2, 5, "west", SP); window(m, x1, 2, 5, "east", SP)
    mat, trim_ = {1: (THATCH, THATCH2), 2: (THATCH2, SP), 3: (SP, DO)}[level]
    axis = "x" if level < 3 else "z"
    top = roof(m, x0, z0, x1, z1, 5, mat, trim_, axis=axis, over=1, gable=lambda x, y, z: SU + "daub_frame" if level == 3 else DAUB, ridge=sl(trim_))
    zm = (z0 + z1) // 2
    for p in (((x0 - 1, zm), (x1 + 1, zm)) if axis == "x" else ((c, z0 - 1), (c, z1 + 1))):
        finial(m, p[0], p[1], SP)
    # inside
    hearth(m, c, 4, MC + "andesite"); bed(m, x0 + 1, 1, z0 + 1, "brown"); m.set(x1 - 1, 1, z0 + 1, chest()); m.set(x1 - 2, 1, z0 + 1, barrel())
    m.set(x1 - 1, 1, z1 - 1, pot()); m.set(x0 + 1, 1, z1 - 1, SU + "sack[open=false]")
    if level > 1:
        m.set(x1 - 1, 1, 5, MC + "loom[facing=west]"); shelf(m, x0 + 1, 3, 5, "east")
        for x in range(x0 + 1, x1):
            put(m, x, 4, 5, BEAM + "[axis=x]")
        m.set(c, 3, 5, d.lantern())
    if level == 3:                                                     # loft, balcony in the south gable
        for x in range(x0 + 1, x1):
            for z in range(z0 + 1, z1):
                put(m, x, 4, z, sl(SP, "top"))
        m.set(c, 4, 4, None); bed(m, c + 1, 5, z0 + 1, "red"); m.set(c - 1, 5, z0 + 1, chest())
        for y in range(1, 5):
            m.set(x1 - 1, y, 6, f"{MC}ladder[facing=west,waterlogged=false]")
        door(m, c, 5, z1)
        for x in (c - 1, c, c + 1):
            m.set(x, 4, z1 + 1, sl(SP, "top")); m.set(x, 4, z1 + 2, sl(SP, "top")); m.set(x, 5, z1 + 2, fence(SP))
        for x in (c - 1, c + 1):
            m.set(x, 5, z1 + 1, fence(SP))
            for y in (1, 2, 3):
                m.set(x, y, z1 + 2, POST)
        m.set(c, 3, z1 + 2, d.lantern())
    # yard
    if level < 3:
        garden(m, 1, 10, 4, 11, edge=None); woodpile_(m, 8, 10) if level == 2 else m.set(9, 1, 10, MC + "hay_block[axis=y]")
    else:
        garden(m, 0, 9, 3, 11); m.set(9, 1, 10, barrel()); m.set(10, 1, 10, MC + "composter[level=4]"); m.set(12, 1, 3, MC + "beehive[facing=south,honey_level=2]")
    return m, (c, 1, n - 2)


def hall(level):
    """Residence of the chieftain: hall on a dressed-stone podium; from level 3 a high porch, from 4 two gate towers."""
    WX, WZ = 29, 25
    m = Model(WX, 30, WZ)
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    c, pod = WX // 2, 1 if level < 3 else 2
    x0, z0, x1, z1 = 4, 3, 24, 13
    h = 4 if level < 3 else 5
    ground(m, c - 2, z1 + 1, c + 2, WZ - 1, [MC + "andesite", MC + "polished_andesite", MC + "gravel", MC + "andesite"] if level > 1 else YARD)
    # podium
    for y in range(1, pod + 1):
        m.fill(x0 - 1, y, z0 - 1, x1 + 1, y, z1 + (1 if level < 2 else 3), MC + "andesite")
        masonry(m, x0 - 1, z0 - 1, x1 + 1, z1 + (1 if level < 2 else 3), y, y, STONES, MC + "polished_andesite")
    m.fill(x0, pod, z0, x1, pod, z1, MC + "spruce_planks")
    for x in range(c - 2, c + 3):
        for i in range(pod):
            z = z1 + (1 if level < 2 else 3) + pod - i
            m.set(x, 1 + i, z, st(MC + "polished_andesite", "north"))
            for q in range(1, 1 + i):
                m.set(x, q, z, MC + "andesite")
    y0 = pod + 1
    if level >= 3:
        masonry(m, x0, z0, x1, z1, y0, y0 + 1, STONES, MC + "polished_andesite")
        timber(m, x0, z0, x1, z1, y0 + 2, y0 + h, DARKPOST, DAUB, SU + "daub_brace", every=4)
    else:
        timber(m, x0, z0, x1, z1, y0, y0 + h, DARKPOST, DAUB, BRACE, every=4)
    ring_beam(m, x0, z0, x1, z1, y0 + h + 1, MC + "stripped_dark_oak_log")
    door(m, c, y0, z1, "dark_oak")
    for s in (-1, 1):
        for q in range(3):
            m.set(c + s, y0 + q, z1, DARKPOST)
    m.set(c, y0 + 2, z1, MC + "stripped_dark_oak_log[axis=x]"); m.set(c, y0 + 3, z1, PANE)
    for x in (x0 + 2, x0 + 6, x1 - 6, x1 - 2):
        window(m, x, y0 + 2, z1, "south", DO, box=level > 1, h=2); window(m, x, y0 + 3, z0, "north", DO)
    for z in (6, 10):
        window(m, x0, y0 + 3, z, "west", DO); window(m, x1, y0 + 3, z, "east", DO)
    ry = y0 + h + 2
    main, trim_ = (THATCH, THATCH2) if level == 1 else (DO, SP)
    top = roof(m, x0, z0, x1, z1, ry, main, trim_, over=1, gable=lambda x, y, z: SU + ("daub_cross_brace" if (y - ry) % 3 == 1 else "daub_frame"), ridge=sl(trim_))
    zm = (z0 + z1) // 2
    for x in (x0 - 1, x1 + 1):                                         # crossed wolf-head finials
        m.set(x, finial(m, x, zm, SP) + 1, zm, tr(DO, "east" if x > c else "west", "bottom"))
    # hall: rows of posts, hearths, long tables, high seat
    for x in range(x0 + 4, x1 - 2, 4):
        for z in (z0 + 3, z1 - 3):
            for q in range(h + 1):
                m.set(x, y0 + q, z, POST)
            m.set(x, y0 + h + 1, z, BEAM + "[axis=z]")
    for x in range(x0 + 1, x1):
        m.set(x, y0 + h + 1, z0 + 3, BEAM + "[axis=x]"); m.set(x, y0 + h + 1, z1 - 3, BEAM + "[axis=x]")
    for x in (c - 6, c + 6):
        hearth(m, x, zm, MC + "polished_andesite", y0); m.set(x, y0 + h + 1, zm, BEAM + "[axis=z]"); m.set(x, y0 + h, zm, SU + "rope_chandelier")
        for q in range(z0 + 4, z1 - 3):
            m.set(x, y0 + h + 1, q, BEAM + "[axis=z]")
    for x in range(c - 2, c + 3):
        for z in range(z0 + 1, z1):
            if abs(x - c) < 2:
                m.set(x, y0, z, MC + ("purple_carpet" if abs(x - c) == 0 else "red_carpet"))
    for x in range(c - 2, c + 3):
        m.set(x, y0, z0 + 1, MC + "polished_andesite"); m.set(x, y0, z0 + 2, st(MC + "polished_andesite", "north"))
    m.set(c, y0 + 1, z0 + 1, st(DO, "north")); banner(m, c, y0 + 3, z0 + 1, "purple", "south")
    for s in (-1, 1):
        m.set(c + s, y0 + 1, z0 + 1, st(SP, "north")); banner(m, c + 2 * s, y0 + 3, z0 + 1, "red", "south")
        m.set(c + 2 * s, y0 + 1, z0 + 1, d.lantern(False))
        for x in range(3):
            px = c + s * (4 + x)
            m.set(px, y0, z1 - 1, st(SP, "north")) if px not in (x0 + 2, x1 - 2) else None
        sx = x0 + 1 if s < 0 else x1 - 1
        for z in range(z0 + 1, z1, 2):
            put(m, sx, y0, z, [barrel(), chest("east" if s < 0 else "west"), SU + "sack[open=false]", pot(), barrel(), MC + "bookshelf"][(z // 2) % 6])
        for z in (z0 + 2, z1 - 2):
            shelf(m, sx, y0 + 2, z, "east" if s < 0 else "west")
        for x in (c + 5 * s, c + 7 * s):
            bed(m, x, y0, z0 + 1, "purple" if level > 3 else "red")
        table(m, c + 4 * s, zm, y0, DO)
    if level >= 2:                                                     # porch on heavy posts
        for x in range(x0, x1 + 1, 4):
            for q in range(y0, y0 + h):
                m.set(x, q, z1 + 3, DARKPOST)
        for x in range(x0 - 1, x1 + 2):
            m.set(x, y0 + h, z1 + 3, MC + "stripped_dark_oak_log[axis=x]")
            m.set(x, y0 + h + 1, z1 + 3, st(main, "north")); m.set(x, y0 + h + 2, z1 + 2, st(main, "north"))
            put(m, x, y0 + h + 1, z1 + 2, sl(SP, "top")); put(m, x, y0 + h + 1, z1 + 1, sl(SP, "top"))
            m.set(x, y0 + h + 3, z1 + 1, st(main, "north"))
        for x in range(x0 + 1, x1):
            if abs(x - c) > 2 and (x - x0) % 4:
                m.set(x, y0, z1 + 3, fence(DO))
        for x in (c - 4, c + 4):
            m.set(x, y0 + h - 1, z1 + 2, d.lantern())
        for s in (-1, 1):
            m.set(c + 5 * s, y0, z1 + 1, st(DO, "north")); m.set(c + 6 * s, y0, z1 + 1, st(DO, "north")); m.set(c + 8 * s, y0, z1 + 1, pot())
    if level >= 4:
        for tx in (2, WX - 7):
            corner_tower(m, tx, 14, 5, 11 if level == 4 else 14, "east" if tx < c else "west", pod)
    if level >= 3:                                                     # court: braziers, standards of the dragon
        for s in (-1, 1):
            for z in ((19, 23) if level > 3 else (21,)):
                m.set(c + 4 * s, 1, z, MC + "polished_andesite"); m.set(c + 4 * s, 2, z, campfire())
            for q in range(1, 7):
                m.set(c + 6 * s, q, 23, fence(DO))
            banner(m, c + 6 * s, 6, 24, "purple", "south"); m.set(c + 6 * s, 7, 23, MC + "dragon_head[powered=false,rotation=8]" if level == 5 else MC + "skeleton_skull[powered=false,rotation=8]")
    else:
        garden(m, 2, 18, 7, 22); woodpile_(m, 21, 19)
    return m, (c, 1, WZ - 2)


def woodpile_(m, x, z):
    for i in range(5):
        for q in (1, 2):
            m.set(x + i, q, z, log("spruce", "z"))
        m.set(x + i, 3, z, sl(SP))


def corner_tower(m, x, z, n, h, face, pod):
    x1, z1 = x + n - 1, z + n - 1
    masonry(m, x, z, x1, z1, 1, h - 4, STONES, MC + "polished_andesite")
    for y in range(3, h - 4, 3):
        for i in range(n):
            m.set(x + i, y, z1, MC + "bricks"); m.set(x + i, y, z, MC + "bricks"); m.set(x, y, z + i, MC + "bricks"); m.set(x1, y, z + i, MC + "bricks")
    m.fill(x + 1, 0, z + 1, x1 - 1, 0, z1 - 1, MC + "polished_andesite")
    c = x + n // 2
    door(m, c, 1, z1, "dark_oak")
    for y in range(4, h - 4, 3):
        m.set(c, y + 1, z1, wall(MC + "andesite")); m.set(x if face == "east" else x1, y + 1, z + 2, wall(MC + "andesite"))
    # timber fighting deck, one block out
    m.fill(x - 1, h - 3, z - 1, x1 + 1, h - 3, z1 + 1, MC + "spruce_planks")
    for i in range(-1, n + 1):
        for a, b, f in ((x + i, z - 1, "south"), (x + i, z1 + 1, "north")):
            m.set(a, h - 4, b, st(SP, f, "top")); m.set(a, h - 2, b, MC + "spruce_planks" if i % 2 else fence(SP))
        for a, b, f in ((x - 1, z + i, "east"), (x1 + 1, z + i, "west")):
            m.set(a, h - 4, b, st(SP, f, "top")); m.set(a, h - 2, b, MC + "spruce_planks" if i % 2 else fence(SP))
    for a in (x - 1, x1 + 1):
        for b in (z - 1, z1 + 1):
            for y in range(h - 2, h + 1):
                m.set(a, y, b, log("spruce"))
    ring_beam(m, x - 1, z - 1, x1 + 1, z1 + 1, h + 1, MC + "spruce_log")
    top = hip(m, x - 1, z - 1, x1 + 1, z1 + 1, h + 2, DO, SP, over=1)
    finial(m, c, z + n // 2, DO)
    for y in range(1, h - 2):
        m.set(c, y, z + 1, MC + "ladder[facing=south,waterlogged=false]")
    m.set(c, h - 3, z + 1, tr(SP, "south", "top"))
    m.set(c + 1, 1, z + 2, barrel()); m.set(c - 1, 1, z + 2, MC + "hay_block[axis=y]"); m.set(c, h + 1, z + 2, BEAM + "[axis=x]"); m.set(c, h, z + 2, d.lantern())
    banner(m, c, h - 6, z1 + 1, "purple", "south")


def great_sanctuary():
    """Prachtbau: sacred terrace of Sarmizegetusa – great round sanctuary, column temple and the andesite sun altar."""
    WX, WZ = 33, 33
    m = Model(WX, 16, WZ)
    c = WX // 2
    # terrace: retaining wall of dressed blocks, two steps in front
    for x in range(1, WX - 1):
        for z in range(1, WZ - 3):
            m.set(x, 0, z, MC + "andesite")
            edge = x in (1, WX - 2) or z in (1, WZ - 4)
            m.set(x, 1, z, MC + "polished_andesite" if edge else mix([MC + "grass_block[snowy=false]", MC + "gravel", MC + "grass_block[snowy=false]", MC + "coarse_dirt"], x, 1, z))
    for x in range(0, WX):
        for z in range(0, WZ):
            put(m, x, 0, z, GRASS)
    for x in range(c - 3, c + 4):
        m.set(x, 1, WZ - 3, st(MC + "polished_andesite", "north"))
        for z in range(WZ - 2, WZ):
            m.set(x, 0, z, mix([MC + "polished_andesite", MC + "andesite"], x, 0, z))
        for z in range(4, WZ - 3):
            if abs(x - c) < 3:
                m.set(x, 1, z, mix([MC + "polished_andesite", MC + "andesite", MC + "polished_andesite", MC + "stone_bricks"], x, 1, z))
    for x in range(1, WX - 1):
        if abs(x - c) > 3 and x % 2:
            m.set(x, 2, WZ - 4, sl(MC + "polished_andesite"))
    # great round sanctuary in the west half
    import math
    ox, oz = 9, 14
    for x in range(1, WX - 1):
        for z in range(1, WZ - 4):
            r = math.hypot(x - ox, z - oz)
            if r <= 7.6 and x < c - 2:
                m.set(x, 1, z, MC + ("sand" if r < 5.5 else "polished_andesite" if r > 6.5 else "gravel"))
    k = 0
    for i in range(48):
        a = i * math.pi / 24
        x, z = ox + round(math.cos(a) * 7), oz + round(math.sin(a) * 7)
        if x < 2 or x > c - 3 or not free(m, x, 2, z):
            continue
        k += 1
        if k % 6 == 0:                                                 # the wide, low marker after six narrow pillars
            m.set(x, 2, z, MC + "chiseled_stone_bricks")
        else:
            m.set(x, 2, z, wall(MC + "andesite")); m.set(x, 3, z, wall(MC + "andesite"))
    for i in range(20):                                                # ring of tall timber posts with daub between
        a = i * math.pi / 10
        x, z = ox + round(math.cos(a) * 5), oz + round(math.sin(a) * 5)
        if abs(math.sin(a) - 1) < 0.06:
            continue
        for q in range(2, 6):
            m.set(x, q, z, DARKPOST if i % 2 else POST)
        m.set(x, 6, z, sl(DO))
    for i in range(9):                                                 # inner horseshoe, open to the winter sunrise
        a = math.pi * (0.75 + i * 1.5 / 8)
        x, z = ox + round(math.cos(a) * 3), oz + round(math.sin(a) * 3)
        for q in range(2, 8):
            m.set(x, q, z, log("dark_oak", stripped=True))
        m.set(x, 8, z, fence(DO))
    m.set(ox, 1, oz, MC + "chiseled_stone_bricks"); m.set(ox, 2, oz, campfire()); m.set(ox - 1, 1, oz, MC + "polished_andesite"); m.set(ox + 1, 1, oz, MC + "polished_andesite")
    # rectangular temple in the east half: 4 × 6 timber columns on round bases under a shingle roof
    x0, z0, x1, z1 = 20, 5, 29, 20
    m.fill(x0 - 1, 1, z0 - 1, x1 + 1, 1, z1 + 1, MC + "polished_andesite")
    m.fill(x0, 1, z0, x1, 1, z1, MC + "spruce_planks")
    for x in (x0, x0 + 3, x1 - 3, x1):
        for z in range(z0, z1 + 1, 3):
            if x in (x0, x1) or z in (z0, z1):
                m.set(x, 2, z, MC + "chiseled_stone_bricks")
                for q in range(3, 7):
                    m.set(x, q, z, log("dark_oak", stripped=True))
    ring_beam(m, x0, z0, x1, z1, 7, MC + "dark_oak_log")
    masonry(m, x0 + 2, z0 + 2, x1 - 2, z1 - 4, 2, 6, [DAUB])
    for x in (x0 + 2, x1 - 2):
        for z in (z0 + 2, z1 - 4):
            for q in range(2, 7):
                m.set(x, q, z, DARKPOST)
    mx = (x0 + x1) // 2
    door(m, mx, 2, z1 - 4, "dark_oak"); m.set(mx + 1, 2, z1 - 4, DARKPOST); m.set(mx - 1, 2, z1 - 4, DARKPOST)
    for q in (3, 4):
        m.set(mx + 1, q, z1 - 4, DARKPOST); m.set(mx - 1, q, z1 - 4, DARKPOST)
    top = roof(m, x0, z0, x1, z1, 8, DO, SP, axis="z", over=1, gable=lambda x, y, z: SU + ("daub_cross_brace" if y % 2 else "daub_frame"))
    m.fill(x0 + 1, 7, z0 + 1, x1 - 1, 7, z1 - 1, sl(SP, "top"))
    for z in (z0 - 1, z1 + 1):
        m.set(mx, top, z, MC + "gold_block"); m.set(mx + 1, top, z, MC + "gold_block")
    m.set(mx, 2, z0 + 3, MC + "gold_block"); m.set(mx, 3, z0 + 3, MC + "dragon_head[powered=false,rotation=8]"); m.set(mx + 1, 2, z0 + 3, MC + "polished_andesite"); m.set(mx - 1, 2, z0 + 3, MC + "polished_andesite")
    for s in (-1, 2):
        m.set(mx + s, 3, z0 + 3, MC + "candle[candles=3,lit=true,waterlogged=false]") if s == -1 else m.set(mx + 1, 3, z0 + 3, MC + "candle[candles=3,lit=true,waterlogged=false]")
    for z in range(z0 + 5, z1 - 4):
        m.set(mx, 2, z, MC + "purple_carpet")
    m.set(mx, 6, z0 + 7, d.lantern()); m.set(x0 + 3, 2, z0 + 3, MC + "decorated_pot[cracked=false,facing=south,waterlogged=false]"); m.set(x1 - 3, 2, z0 + 3, chest())
    for x in (x0 + 1, x1 - 1):
        m.set(x, 6, z1, d.lantern())
    # the andesite sun in front, with its measuring stone
    sx, sz = 25, 25
    for x in range(sx - 4, sx + 5):
        for z in range(sz - 3, sz + 4):
            r = math.hypot(x - sx, z - sz)
            if r <= 3.5 and z < WZ - 4:
                ray = x == sx or z == sz or abs(x - sx) == abs(z - sz)
                m.set(x, 1, z, MC + ("polished_andesite" if ray else "smooth_quartz")); m.set(x, 2, z, None)
    m.set(sx, 1, sz, MC + "gold_block")
    # fire altar on the other side, torches, trophies
    ax, az = 8, 25
    for x in range(ax - 1, ax + 2):
        for z in range(az - 1, az + 2):
            m.set(x, 2, z, st(MC + "polished_andesite", "north" if z > az else "south") if z != az else MC + "polished_andesite")
    m.set(ax, 3, az, MC + "chiseled_stone_bricks"); m.set(ax, 4, az, campfire())
    for x, z in ((3, 27), (13, 27), (19, 27), (30, 27), (2, 3), (15, 3)):
        for q in (2, 3):
            m.set(x, q, z, wall(MC + "andesite"))
        m.set(x, 4, z, MC + "polished_andesite"); m.set(x, 5, z, campfire())
    for s in (-1, 1):
        for q in range(2, 8):
            m.set(c + 3 * s, q, WZ - 5, fence(DO))
        banner(m, c + 3 * s, 7, WZ - 4, "purple", "south"); m.set(c + 3 * s, 8, WZ - 5, MC + "skeleton_skull[powered=false,rotation=8]")
    return m, (c, 1, WZ - 2)


PIECES = {f"house{l}": (lambda l=l: house(l)) for l in range(1, 6)}
PIECES.update({f"chief_hall{l}": (lambda l=l: hall(l)) for l in range(1, 6)})
PIECES.update({f"hut{l}": (lambda l=l: hut(l)) for l in range(1, 4)})
PIECES["great_sanctuary"] = great_sanctuary

if __name__ == "__main__":
    write(PIECES, "thracia")
