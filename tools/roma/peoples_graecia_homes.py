"""The other stages of the Greek houses and of the town hall; look and helpers as in peoples_graecia.py.

    python3 tools/roma/peoples_graecia_homes.py [part of a name ...]

house 1-5 (19 x 19): farmer's house, house with a porch, two storeys, two storeys all round the court, house of a merchant of Delos.
hut 1-3 (13 x 13): cottage; with a flat-roofed annexe and a terrace; with an upper room. townhall 1-5 (33 x 30): council house of a
village, the same with two pavilions, the great hall with its wings, with a lantern storey, with the monuments of the city.
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, AIR, stairs, slab
import ornament as o
from peoples import bed, log, pot, barrel, chest, campfire, PANE, GRASS
from peoples_parts import MC, NS, SU, STEP, st, sl, tr, fence, mix, put, ground, shelf, sconce, write
from peoples_graecia import *
from peoples_graecia import banner_
import peoples_graecia as g


def cross_roof(m, main, wing, y):
    """Two gable roofs that meet at the same height: `main` runs along x, `wing` along z and ends in the south. Where they cross the
    higher one counts, so the valleys come out by themselves."""
    cells = {c: max(main.get(c, -1), wing.get(c, -1)) for c in set(main) | set(wing)}
    lo, hi = min(c[0] for c in main), max(c[0] for c in main)
    end = max(c[1] for c in wing)
    ghosts = {(lo - 1, z): v for (x, z), v in main.items() if x == lo}
    ghosts.update({(hi + 1, z): v for (x, z), v in main.items() if x == hi})
    ghosts.update({(x, end + 1): v for (x, z), v in wing.items() if z == end})
    o.tiles(m, cells, y, ghosts=ghosts, flush=True)
    return cells


def clear(m, x0, y0, z0, x1, y1, z1):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                m.set(x, y, z, None)


# ================================================================== houses

def house2():
    """House with a porch (pastas): living room and chamber behind three columns, kitchen and a small men's room in the wing."""
    m = Model(W, 22, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    H, E, x0, x1, xw, s = 4, 5, 1, 17, 11, 14
    ground(m, x0, 1, x1, 6, [NS + "travertine_tiles", MC + "packed_mud", NS + "travertine_tiles", NS + "cobbled_travertine"]); ground(m, x0, 7, xw, 8, PAVE); ground(m, xw, 7, x1, s, PAVE)
    plaster(m, x0, 1, x1, 6, 1, H); plaster(m, xw, 6, x1, s, 1, H)
    for x in range(x0, x1 + 1):
        m.set(x, E, 6, mix(CHALK, x, E, 6))
    for z in (7, 8):                                                     # end wall of the porch
        for y in range(1, E):
            m.set(x0, y, z, mix(RUBBLE if y == 1 else CHALK, x0, y, z))
    main = {(x, z): min(z, 9 - z) for x in range(x0 - 1, x1 + 2) for z in range(0, 10)}
    wing = {(x, z): min(x - xw + 1, x1 + 1 - x) for x in range(xw - 1, x1 + 2) for z in range(5, s + 2)}
    gable_ends(m, main, E, [(x, z) for x in (x0, x1) for z in range(1, 9)]); gable_ends(m, wing, E, [(x, s) for x in range(xw, x1 + 1)])
    partition(m, [(xw, z) for z in range(2, 6)], 1, H); gable_ends(m, main, E, [(xw, z) for z in range(2, 6)])
    cross_roof(m, main, wing, E)
    m.set((xw + x1) // 2, E, s + 1, o.panel("roundel", "south", mat=OCHRE))
    # porch
    for x in range(x0 + 1, xw):
        m.set(x, H, 8, BEAM % "x")
    for x in (4, 7):
        column(m, x, 8, 1, H - 1, low=None)
    for x in (2, 4, 6, 8, 10):
        put(m, x, E, 7, BEAM % "z")
    vine(m, [(x, 9) for x in (1, 2, 3)], H, 3); vine(m, [(1, 9)], H - 1, 4)
    doorway(m, 8, 1, 6); doorway(m, xw, 1, 4, "west", wood=CY, frame=None); doorway(m, xw, 1, 8, "west", wood=CY, frame=None); doorway(m, xw, 1, 12, "west")
    window(m, 5, 2, 6, "south", shut=None); window(m, x0, 2, 4, "west", box=True); window(m, x1, 2, 4, "east", box=True)
    for x in (4, 8, 14):
        window(m, x, 2, 1, "north")
    window(m, x1, 2, 8, "east"); window(m, x1, 2, 12, "east", box=True); window(m, 13, 2, s, "south", box=True); window(m, 15, 2, s, "south", box=True)
    rafters(m, [(x, 0) for x in range(x0, x1 + 1)], H, "north"); rafters(m, [(x1 + 1, z) for z in range(9, s + 1)], H, "east"); rafters(m, [(xw - 1, z) for z in range(10, s + 1)], H, "west")
    # living room, chamber
    hearth(m, 6, 4)
    for x in (4, 6, 8, 13, 15):
        for z in range(2, 6):
            m.set(x, E, z, BEAM % "z")
    m.set(2, 1, 2, chest("south")); m.set(3, 1, 2, pot()); shelf(m, 2, 3, 2, "south"); shelf(m, 3, 3, 2, "south")
    for x in (5, 6, 7):
        m.set(x, 1, 2, st(CY, "north"))
    m.set(9, 1, 2, MC + "loom[facing=south]"); m.set(10, 1, 2, MC + "white_wool"); m.set(10, 2, 2, MC + "blue_wool"); altar(m, 10, 5)
    table(m, 3, 4, long=2, seats="", top=(JAR, CANDLE)); m.set(2, 1, 4, st(CY, "west")); m.set(2, 1, 5, st(CY, "west")); rug(m, 8, 3, 9, 5, 1, "red", "red"); m.set(8, 1, 5, None); m.set(8, 1, 4, CARPET.format("red"))
    lamp(m, 4, H, 4); lamp(m, 8, H, 4)
    bed(m, 13, 1, 2, "white"); bed(m, 15, 1, 2, "light_blue"); m.set(14, 1, 2, chest("south")); m.set(16, 1, 2, URN); m.set(12, 1, 2, pot()); m.set(16, 1, 5, chest("west")); rug(m, 13, 4, 14, 5, 1, "blue", "blue"); lamp(m, 15, H, 4)
    # kitchen; men's room
    partition(m, [(x, 10) for x in range(xw + 1, x1)], 1, H); doorway(m, 14, 1, 6, wood=CY, frame=None)
    gable_ends(m, wing, E, [(x, 10) for x in range(xw + 1, x1)])
    m.set(16, 1, 7, MC + "furnace[facing=west,lit=true]"); m.set(16, 1, 8, MC + "smoker[facing=west,lit=false]"); m.set(16, 1, 9, barrel()); m.set(16, 2, 9, URN); m.set(15, 1, 9, MC + "crafting_table"); m.set(14, 1, 9, SACK); m.set(12, 1, 9, pot())
    shelf(m, 13, 3, 9, "north"); shelf(m, 14, 3, 9, "north")
    pebbles(m, 12, 11, 16, 13)
    for x, z, f, col in ((16, 11, "north", "red"), (14, 11, "west", "blue"), (15, 13, "east", "red")):
        bed(m, x, 1, z, col, facing=f)
    m.set(14, 1, 12, sl(CY, "top")); m.set(14, 2, 12, URN); m.set(12, 1, 13, pot())
    for z in (8, 12):
        for x in range(xw + 1, x1):
            put(m, x, E, z, BEAM % "x")
        lamp(m, 14, H, z)
    # court: fig tree, altar, cistern
    ground(m, 2, 9, 10, 16, COURT); ground(m, 8, 9, 10, 18, [NS + "travertine_tiles", NS + "cobbled_travertine", NS + "travertine_tiles"])
    for x in (3, 4, 5):
        for z in (13, 14, 15):
            m.set(x, 0, z, GRASS)
            if (x, z) != (4, 14):
                m.set(x, 1, z, sl(NS + "cobbled_travertine"))
    olive(m, 4, 14, h=2)
    yard_wall(m, [(1, 9, 1, 17), (1, 17, 17, 17), (17, 15, 17, 17)], h=1)
    court_gate(m, C, 17, eaves=(1, 1))
    m.set(6, 1, 11, MC + "chiseled_quartz_block"); m.set(6, 2, 11, campfire()); m.set(6, 0, 11, MARBLE)
    m.set(3, 1, 10, MC + "water_cauldron[level=3]"); jars(m, [(2, 16), (3, 16), (2, 11), (10, 11), (10, 14)], kinds=[pot(), URN, pot(), pot(), URN])
    for x in (2, 3):
        m.set(x, 1, 7, st(CY, "north"))
    m.set(5, 1, 7, pot()); m.set(10, 1, 7, barrel())
    flowers(m, [(x, 16) for x in range(12, 17)] + [(12, 15), (14, 15), (16, 15)])
    weather(m)
    return m, (C, 1, W - 1)


def house4():
    """The house of stage 3 with an upper floor over the wing as well: study and guest room; marble columns before the balcony."""
    m, off = g.house3()
    U, E, x0, x1, xw = 4, 8, 1, 17, 11
    clear(m, 10, 5, 9, 18, 23, 18)
    for (x, y, z), s in list(m.blocks.items()):
        if y >= E and "shingle" in s:
            m.set(x, y, z, None)
    m.set(xw, U, 17, NS + "polished_travertine")
    m.fill(xw + 1, U, 9, x1 - 1, U, 16, CY + "_planks")
    for z in range(9, 18):
        for x in (xw, x1):
            m.set(x, U, z, NS + "polished_travertine")
    for x in range(xw, x1 + 1):
        m.set(x, U, 17, NS + "polished_travertine")
    plaster(m, xw, 8, x1, 17, U + 1, E - 1, foot=0, band=RED)
    main = {(x, z): min(z, 9 - z) for x in range(x0 - 1, x1 + 2) for z in range(0, 10)}
    wing = {(x, z): min(x - xw + 1, x1 + 1 - x) for x in range(xw - 1, x1 + 2) for z in range(5, 19)}
    gable_ends(m, wing, E, [(x, 17) for x in range(xw, x1 + 1)])
    cross_roof(m, main, wing, E)
    m.set(14, E, 18, o.panel("roundel", "south", mat=GOLD))
    for x in range(xw + 1, x1):
        for z in range(8, 17):
            put(m, x, E, z, sl(CY, "top"))
    rafters(m, [(x1 + 1, z) for z in range(9, 18)], E - 1, "east"); rafters(m, [(xw - 1, z) for z in range(10, 18)], E - 1, "west", shift=1)
    # rooms above the wing
    doorway(m, 14, U + 1, 8, wood=CY, frame=None, step=False)
    partition(m, [(x, 12) for x in range(xw + 1, x1)], U + 1, E - 1); doorway(m, 14, U + 1, 12, wood=CY, frame=None, step=False)
    for z, box in ((10, False), (14, True)):
        window(m, xw, U + 2, z, "west", box=box); window(m, x1, U + 2, z, "east", box=True)
    for x in (13, 15):
        window(m, x, U + 2, 17, "south", box=True)
    y = U + 1
    for x in (12, 13, 15, 16):
        m.set(x, y, 11, BOOKS); m.set(x, y + 1, 11, BOOKS if x % 2 else URN)
    m.set(16, y, 9, MC + "lectern[facing=west,has_book=false,powered=false]"); m.set(12, y, 9, chest("south")); rug(m, 13, 9, 14, 10, y, "blue", "blue"); lamp(m, 14, E - 1, 10)
    bed(m, 12, y, 15, "yellow", facing="north"); bed(m, 16, y, 15, "lime", facing="north"); m.set(12, y, 13, chest("south")); m.set(16, y, 13, URN); m.set(14, y, 16, sl(CY, "top")); m.set(14, y + 1, 16, MC + "potted_oxeye_daisy")
    rug(m, 13, 14, 15, 15, y, "orange", "white"); lamp(m, 14, E - 1, 15)
    # balcony on marble columns, the shafts below painted red
    for x in (4, 7):
        column(m, x, 8, 1, U - 1, low=RED); column(m, x, 8, U + 1, E - 2)
    acroterion(m, 14, 18)
    # court: a floor of coloured stones round the altar
    for x in range(5, 8):
        for z in range(10, 13):
            m.set(x, 0, z, MARBLE if (x, z) == (6, 11) else BLUE if (x + z) % 2 else MARBLE)
    weather(m)
    return m, off


def house5():
    """House of a merchant of Delos: a pool with a mosaic in the court, marble floors, a blue frieze with gilded bosses."""
    m, off = house4()
    U, E = 4, 8
    for (x, y, z), s in list(m.blocks.items()):                          # painted frieze below the eaves instead of the plain red
        if s == RED and y == E - 1:
            m.set(x, y, z, BLUE)
    for x in range(12, 17, 2):
        put(m, x, E - 1, 18, o.panel("boss", "south", mat=GOLD))
    clear(m, 2, 1, 13, 7, 9, 16)                                         # the olive tree makes room for the pool
    for x in range(2, 11):
        for z in range(9, 17):
            if m.get(x, 0, z) != GRASS or z > 11:
                m.set(x, 0, z, MARBLE if (x + z) % 2 else VEIN)
    for x in range(2, 8):
        for z in range(12, 17):
            e = x in (2, 7) or z in (12, 16)
            m.set(x, 0, z, WATER if not e else BLUE if (x + z) % 2 else QUARTZ)
            m.set(x, 1, z, None)
    for x, z in ((2, 12), (7, 12), (2, 16), (7, 16)):
        m.set(x, 1, z, URN if (x + z) % 2 else pot())
    m.set(4, 0, 14, QUARTZ); m.set(4, 1, 14, MC + "chiseled_quartz_block"); m.set(4, 2, 14, STATUE.format("east")); m.set(5, 1, 13, MC + "lily_pad"); m.set(3, 1, 15, MC + "lily_pad"); m.set(6, 1, 15, MC + "lily_pad")
    clear(m, 5, 1, 9, 7, 3, 11)
    for i in range(4):                                                   # the steps to the balcony stay
        for q in range(1, 1 + i):
            m.set(2, q, 12 - i, QUARTZ)
        m.set(2, 1 + i, 12 - i, st(MC + "quartz", "north"))
    m.set(6, 1, 10, MC + "chiseled_quartz_block"); m.set(6, 2, 10, campfire())
    for x, z in ((1, 13), (1, 16)):                                      # half columns on the court wall
        put(m, x + 1, 2, z, o.panel("roundel", "east", mat=BRONZE))
    for x in (8, 10):
        m.set(x, 1, 16, None)
    for y in range(U + 1, U + 2):                                        # railing of marble
        for x in range(3, 11):
            if "fence" in m.get(x, y, 8):
                m.set(x, y, 8, o.post("up", "turned", MARBLE))
    for x in range(2, 11):
        for z in (7, 8):
            m.set(x, 0, z, MARBLE if (x + z) % 2 else BLUE)
    for x in (3, 5, 9):
        put(m, x, U - 1, 7, banner_state("blue"))
    for x, z in ((10, 9), (10, 14)):
        m.set(x, 1, z, MC + "potted_flowering_azalea_bush")
    acroterion(m, 0, 0)
    weather(m)
    return m, off


def banner_state(colour):
    return f"{MC}{colour}_wall_banner[facing=south]"


# ================================================================== huts

def hut(stage):
    """Small folk: a cottage with a vegetable bed; then a flat-roofed annexe, its roof a terrace one reaches by stone steps; then an
    upper room that opens to it."""
    n = 13
    m = Model(n, 20, n)
    c = n // 2
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS)
    x0, x1, z0, z1, H, U, E = 1, 11, 1, 5, 3, 4, 8
    ground(m, x0, z0, x1, z1, [MC + "packed_mud", MC + "packed_mud", NS + "travertine_tiles"] if stage == 1 else PAVE)
    plaster(m, x0, z0, x1, z1, 1, H)
    low = {(x, z): min(z, 6 - z) for x in range(x0 - 1, x1 + 2) for z in range(0, 7)}
    if stage == 3:                                                       # upper room over the western half
        plaster(m, x0, z0, 6, z1, U, E - 1, foot=0, band=TEAL_)
        m.fill(x0 + 1, U, z0 + 1, 5, U, z1 - 1, CY + "_planks")
        for x in range(x0, 7):
            m.set(x, U, z0, BEAM % "x"); m.set(x, U, z1, BEAM % "x")
        up = {(x, z): min(z, 6 - z) for x in range(x0 - 1, 8) for z in range(0, 7)}
        gable_ends(m, up, E, [(x, z) for x in (x0, 6) for z in range(z0, z1 + 1)])
        slope(m, up, E, "x")
        for x in range(x0 + 1, 6):
            for z in range(z0 + 1, z1):
                put(m, x, E, z, sl(CY, "top"))
        cells = {k: v for k, v in low.items() if k[0] > 6}
        o.tiles(m, cells, U, ghosts={(e, z): min(z, 6 - z) for e in (6, x1 + 2) for z in range(7)}, flush=True)
        gable_ends(m, low, U, [(x1, z) for z in range(z0, z1 + 1)])
        rafters(m, [(x, 0) for x in range(x0, 7)], E - 1, "north"); rafters(m, [(x, 6) for x in range(x0, 7)], E - 1, "south")
        rafters(m, [(x, 0) for x in range(7, x1 + 1)], H, "north")
    else:
        gable_ends(m, low, U, [(x, z) for x in (x0, x1) for z in range(z0, z1 + 1)])
        slope(m, low, U, "x")
        rafters(m, [(x, 0) for x in range(x0, x1 + 1)], H, "north")
        for x in (3, 5, 9):
            for z in range(z0 + 1, z1):
                put(m, x, U, z, BEAM % "z")
    doorway(m, 3, 1, z1); window(m, x0, 2, 3, "west"); window(m, 3, 2, z0, "north"); window(m, 9, 2, z0, "north", box=True); window(m, x1, 2, 3, "east")
    # living room
    partition(m, [(7, z) for z in range(z0 + 1, z1)], 1, H)
    if stage < 3:
        gable_ends(m, low, U, [(7, z) for z in range(z0, z1 + 1)])
    doorway(m, 7, 1, 3, "east", wood=CY, frame=None)
    m.set(5, 1, 2, MC + "furnace[facing=south,lit=true]"); m.set(6, 1, 2, barrel()); m.set(4, 1, 2, pot()); m.set(2, 1, 2, chest("south")); shelf(m, 6, 3, 2, "south") if stage < 3 else None
    m.set(5, 1, 4, sl(CY, "top")); m.set(5, 2, 4, CANDLE); m.set(6, 1, 4, st(CY, "east")); lamp(m, 4, H, 3) if stage == 3 else lamp(m, 5, H, 3)
    bed(m, 9, 1, 2, "white"); bed(m, 10, 1, 2, "yellow"); m.set(8, 1, 2, URN); m.set(10, 1, 4, chest("west")); lamp(m, 9, H, 3) if stage < 3 else m.set(9, U, 3, BEAM % "z") or lamp(m, 9, H, 3)
    if stage == 1:
        window(m, 9, 2, z1, "south", box=True)
        trellis(m, 6, 6, 11, 8, y=3)
        table(m, 8, 7, long=2, seats="", top=(pot(), None)); m.set(7, 1, 7, st(CY, "west")); m.set(10, 1, 7, st(CY, "east"))
        for x in range(6, 12):
            for z in (6, 7, 8):
                m.set(x, 0, z, mix(COURT, x, 0, z))
    else:                                                                # annexe: kitchen or workshop, on it the terrace
        a0, b1 = 7, 9
        ground(m, a0, z1, x1, b1, PAVE)
        plaster(m, a0, z1, x1, b1, 1, H)
        for x in range(a0, x1 + 1):
            for z in range(6, b1 + 1):
                e = x in (a0, x1) or z == b1
                m.set(x, U, z, NS + "polished_travertine" if e else NS + "travertine_tiles")
                m.set(x, U + 1, z, mix(CHALK, x, U + 1, z) if e else None)
        for x in range(a0 - 1, x1 + 2):
            if m.get(x, U, 6) != AIR and "shingle" in m.get(x, U, 6):
                m.set(x, U, 6, None)
        m.set(a0, U + 1, 6, None)
        for i in range(4):                                               # stone steps along its west wall
            for q in range(1, 1 + i):
                m.set(6, q, b1 - i, mix(RUBBLE, 6, q, b1 - i))
            m.set(6, 1 + i, b1 - i, st(NS + "travertine_brick", "north"))
        doorway(m, 9, 1, b1); doorway(m, 9, 1, z1, wood=CY, frame=None); window(m, x1, 2, 7, "east", box=True)
        m.set(8, 1, 8, MC + "loom[facing=north]") if stage == 2 else m.set(8, 1, 8, MC + "smoker[facing=east,lit=false]")
        m.set(8, 1, 6, barrel()); m.set(10, 1, 6, SACK); m.set(10, 1, 8, URN); lamp(m, 9, H, 7)
        # terrace: table, pots
        m.set(x1, U + 2, b1, MC + "potted_red_tulip"); m.set(a0, U + 2, b1, MC + "potted_azure_bluet"); m.set(10, U + 1, 7, sl(CY, "top")); m.set(10, U + 2, 7, URN); m.set(10, U + 1, 8, st(CY, "south"))
    if stage == 3:
        m.set(5, U, 6, CY + "_planks"); m.set(4, U, 6, CY + "_planks")   # landing before the door
        for x in (4, 5):
            put(m, x, U - 1, 6, tr(CY, "south", "top"))
        balustrade(m, [(4, 6)], U + 1)
        doorway(m, 5, U + 1, z1, frame=None, step=False)
        window(m, 2, U + 2, z1, "south", box=True); window(m, x0, U + 2, 3, "west", box=True); window(m, 4, U + 2, z0, "north")
        bed(m, 2, U + 1, 2, "red"); bed(m, 3, U + 1, 2, "white"); m.set(5, U + 1, 2, chest("south")); m.set(2, U + 1, 4, MC + "loom[facing=east]"); rug(m, 3, 4, 4, 4, U + 1, "red", "red"); lamp(m, 4, E - 1, 3)
    # yard: way, beds, wall
    ground(m, 5, 10, 7, 12, PATH); ground(m, 2, 6, 5, 9, COURT); ground(m, 5, 9, 7, 11, COURT)
    if stage == 1:
        ground(m, 3, 6, 5, 11, PATH)
    for i, (x, z) in enumerate(((2, 9), (3, 9), (2, 10), (3, 10))):
        m.set(x, 0, z, MC + "farmland[moisture=7]"); m.set(x, 1, z, MC + ["carrots[age=7]", "beetroots[age=3]", "carrots[age=5]", "potatoes[age=7]"][i])
    yard_wall(m, [(1, 6, 1, 11), (1, 11, 11, 11), (11, 10, 11, 11)], h=1)
    clear(m, c - 1, 1, 11, c + 1, 3, 11)
    for x in (c - 2, c + 2):
        m.set(x, 1, 11, mix(RUBBLE, x, 1, 11)); m.set(x, 2, 11, QUOIN); m.set(x, 3, 11, MC + ("potted_poppy" if x < c else "potted_allium"))
    m.set(2, 1, 6, MC + "water_cauldron[level=3]"); m.set(2, 1, 7, pot())
    if stage > 1:
        m.set(4, 1, 7, st(CY, "north")); m.set(3, 1, 7, st(CY, "north")) if stage == 3 else None
    flowers(m, [(9, 10), (10, 10), (8, 10), (12, 8), (12, 4), (0, 3), (0, 8)])
    weather(m)
    return m, (c, 1, n - 1)


TEAL_ = MC + "light_blue_terracotta"


# ================================================================== town halls

def council(m, stage):
    """The council house of a village: one big hipped roof over hall and porch, three rows of wooden seats round the hearth."""
    c = 16
    x0, x1, z0, z1, H, E = 8, 24, 3, 13, 5, 6
    ground(m, x0, z0, x1, z1, PAVE); ground(m, x0 - 1, z1 + 1, x1 + 1, 17, PAVE)
    for y in range(1, H + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    k = x - x0 if z in (z0, z1) else z - z0
                    co = x in (x0, x1) and z in (z0, z1)
                    m.set(x, y, z, QUOIN if co else mix(RUBBLE, x, y, z) if y == 1 else RED if y == H else mix(CHALK, x, y, z))
    roof_ = {(x, z): min(x - x0 + 1, x1 + 1 - x, z - z0 + 1, 17 - z) for x in range(x0 - 1, x1 + 2) for z in range(z0 - 1, 18)}
    for x in range(x0, x1 + 1):
        for q in range(E, E + roof_[(x, z1)] // 2):
            m.set(x, q, z1, mix(CHALK, x, q, z1))
    o.tiles(m, roof_, E, flush=True)
    for x in range(x0 + 1, x1):                                          # ceilings with beams
        for z in range(z0 + 1, 16):
            if z != z1:
                put(m, x, E, z, BEAM % "z" if (x - c) % 4 == 0 else CY + "_planks")
    for x in range(x0, x1 + 1):                                          # porch of six columns
        m.set(x, H, 16, BEAM % "x")
    for x in (x0, 11, 14, 18, 21, x1):
        column(m, x, 16, 1, H - 1, low=RED if stage > 1 else None)
    for x in (x0, x1):
        for z in (14, 15):
            m.set(x, H, z, BEAM % "z")
    rafters(m, [(x, z0 - 1) for x in range(x0, x1 + 1)], H, "north"); rafters(m, [(x0 - 1, z) for z in range(z0, 17)], H, "west"); rafters(m, [(x1 + 1, z) for z in range(z0, 17)], H, "east")
    y = max(q[1] for q in m.blocks if q[0] == c and q[2] == 9)
    acroterion(m, c, 9)
    for x in (c - 1, c, c + 1):                                          # wide entrance
        for q in (1, 2, 3):
            m.set(x, q, z1, None)
        m.set(x, 4, z1, OCHRE if x != c else GOLD); m.set(x, 0, z1, NS + "polished_travertine")
    for x in (c - 2, c + 2):
        for q in (1, 2, 3, 4):
            m.set(x, q, z1, QUOIN)
    for x in (11, 21):
        window(m, x, 2, z1, "south", h=2)
    for x in (12, 16, 20):
        window(m, x, 3, z0, "north", shut=TEAL)
    for z in (6, 10):
        window(m, x0, 3, z, "west"); window(m, x1, 3, z, "east")
    for x in (10, 22):
        m.set(x, 1, 14, st(CY, "north")); m.set(x + (1 if x < c else -1), 1, 14, st(CY, "north"))
    for x in (13, 19):
        m.set(x, 1, 14, MC + "chiseled_quartz_block"); m.set(x, 2, 14, STATUE.format("south"))
    lamp(m, 13, H, 15); lamp(m, 19, H, 15)
    # seats on three sides, the hearth in the middle
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            k = min(x - x0 - 1, x1 - 1 - x, z - z0 - 1)
            if k < 2 and z < z1 - 1:
                look = "south" if z - z0 - 1 == k and z - z0 - 1 < min(x - x0 - 1, x1 - 1 - x) else "east" if x - x0 - 1 == k else "west"
                if k == 0:
                    m.set(x, 1, z, CY + "_planks")
                corner = x - x0 == z - z0 or x1 - x == z - z0
                m.set(x, 2 - k, z, sl(CY) if corner else st(CY, {"south": "north", "east": "west", "west": "east"}[look]))
            else:
                m.set(x, 0, z, mix(PAVE, x, 0, z) if (x + z) % 2 else NS + "polished_travertine")
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(c + dx, 0, 8 + dz, RED if dx or dz else MARBLE)
    m.set(c, 1, 8, MC + "chiseled_quartz_block"); m.set(c, 2, 8, campfire())
    m.set(c + 3, 1, 10, MC + "lectern[facing=north,has_book=false,powered=false]"); m.set(c - 3, 1, 10, sl(CY, "top")); m.set(c - 3, 2, 10, URN)
    m.set(x0 + 1, 1, z1 - 1, chest("north")); m.set(x0 + 2, 1, z1 - 1, pot()); m.set(x1 - 1, 1, z1 - 1, BOOKS); m.set(x1 - 1, 2, z1 - 1, BOOKS); m.set(x1 - 2, 1, z1 - 1, BOOKS)
    for x in (11, 21):
        lamp(m, x, H, 8, 1)
    lamp(m, c - 2, H, 11); lamp(m, c + 2, H, 11)
    for x, col in ((14, "blue"), (18, "blue")):
        banner_(m, x, 4, z0 + 1, col, "south")
    sconce(m, x0 + 1, 4, 8, "east"); sconce(m, x1 - 1, 4, 8, "west")


def townhall_low(stage):
    """Town hall of a small place: council house with a columned porch, before it the square with the altar and two olive trees; as the
    village grows two pavilions join it, the table of the guests of honour and the archive."""
    WX, WZ = 33, 30
    m = Model(WX, 30, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    council(m, stage)
    ground(m, 10, 18, 22, 27, COURT if stage == 1 else PAVE); ground(m, c - 1, 18, c + 1, WZ - 1, PAVE)
    # altar in the middle, heroes' base
    for x in range(c - 2, c + 3):
        for z in range(21, 24):
            e = abs(x - c) == 2 or z != 22
            m.set(x, 1, z, sl(NS + "travertine_brick") if e else QUOIN)
    m.set(c, 2, 22, MC + "chiseled_quartz_block"); m.set(c, 3, 22, campfire()); m.set(c - 1, 2, 22, URN); m.set(c + 1, 2, 22, pot())
    for s in (-1, 1):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m.set(c + s * 4 + dx, 0, 25 + dz, GRASS)
                if dx or dz:
                    m.set(c + s * 4 + dx, 1, 25 + dz, sl(NS + "cobbled_travertine"))
        olive(m, c + s * 4, 25, h=3)
    if stage == 1:
        yard_wall(m, [(3, 18, 3, 28), (3, 28, 29, 28), (29, 18, 29, 28), (3, 18, 6, 18), (26, 18, 29, 18)], h=1)
        ground(m, 4, 19, 9, 27, COURT); ground(m, 23, 19, 28, 27, COURT)
        well(m, 6, 23)
        for z in range(20, 27):                                          # table of the village under a vine
            m.set(25, 0, z, mix(PAVE, 25, 0, z))
        trellis(m, 23, 20, 28, 26, y=4)
        for z in (22, 23, 24):
            m.set(25, 1, z, sl(CY, "top")); m.set(24, 1, z, st(CY, "west")); m.set(26, 1, z, st(CY, "east")); m.set(25, 2, z, [URN, CANDLE, pot()][z - 22])
        jars(m, [(4, 20), (4, 21), (4, 26), (28, 19), (27, 19)])
        for x in (8, 9):
            m.set(x, 1, 27, st(CY, "south"))
    else:
        for s in (-1, 1):                                                # two pavilions with doors to the square
            a0, a1, b0, b1, H = (2, 8, 19, 26, 4) if s < 0 else (24, 30, 19, 26, 4)
            w = (a0 + a1) // 2
            ground(m, a0, b0, a1, b1, PAVE)
            plaster(m, a0, b0, a1, b1, 1, H, band=BLUE)
            for x, z in ((a0, b0), (a1, b0), (a0, b1), (a1, b1)):
                for y in range(1, H + 1):
                    m.set(x, y, z, QUOIN)
            r = {(x, z): min(x - a0 + 1, a1 + 1 - x) for x in range(a0 - 1, a1 + 2) for z in range(b0 - 1, b1 + 2)}
            gable_ends(m, r, H + 1, [(x, z) for z in (b0, b1) for x in range(a0, a1 + 1)])
            slope(m, r, H + 1, "z")
            for x in range(a0 + 1, a1):
                for z in range(b0 + 1, b1):
                    put(m, x, H + 1, z, CY + "_planks")
            m.set(w, H + 1, b1 + 1, o.panel("roundel", "south", mat=GOLD)); acroterion(m, w, b1 + 1)
            inn, out, f = (a1, a0, "east") if s < 0 else (a0, a1, "west")
            doorway(m, inn, 1, 22, f)
            for x in (w - 1, w + 1):
                window(m, x, 2, b1, "south", box=True)
            for z in (21, 24):
                window(m, out, 2, z, "west" if s < 0 else "east")
            window(m, w, 2, b0, "north"); window(m, inn, 2, 24, f, box=True)
            rafters(m, [(out + (-1 if s < 0 else 1), z) for z in range(b0, b1 + 1)], H, "west" if s < 0 else "east"); rafters(m, [(inn + (1 if s < 0 else -1), z) for z in range(b0, b1 + 1)], H, f)
            lamp(m, w, H, 22)
        # west: hearth and couches; east: archive
        pebbles(m, 3, 20, 7, 25)
        m.set(5, 1, 22, MC + "chiseled_quartz_block"); m.set(5, 2, 22, campfire()); m.set(5, 5, 22, None); m.set(5, 4, 22, None); lamp(m, 5, 4, 24)
        for x, z, f, col in ((3, 20, "west", "red"), (6, 20, "west", "blue"), (3, 24, "north", "red")):
            bed(m, x, 1, z, col, facing=f)
        m.set(5, 1, 25, sl(CY, "top")); m.set(5, 2, 25, MC + "cake[bites=0]"); m.set(6, 1, 25, sl(CY, "top")); m.set(6, 2, 25, URN); m.set(7, 1, 25, pot())
        for z in range(20, 26):
            m.set(29, 1, z, BOOKS)
            if z not in (21, 24):
                m.set(29, 2, z, BOOKS); m.set(29, 3, z, BOOKS)
        m.set(27, 1, 24, sl(CY, "top")); m.set(27, 2, 24, CANDLE); m.set(27, 1, 25, st(CY, "south")); m.set(25, 1, 20, chest("south")); m.set(26, 1, 20, barrel()); m.set(25, 1, 25, MC + "cartography_table")
        for x in (11, 21):
            for z in (19, 20):
                m.set(x, 1, z, st(MC + "smooth_quartz", "west" if x < c else "east"))
        for x in (12, 20):
            for y in range(1, 7):
                m.set(x, y, 28, fence(MC + "dark_oak"))
            m.set(x, 7, 28, GOLD)
        carpet_bed(m, [(x, 28) for x in (3, 4, 5, 6, 7, 25, 26, 27, 28, 29)])
    for s in (-1, 1):                                                    # gardens beside the hall
        q = lambda x: x if s < 0 else WX - 1 - x
        cypress(m, q(2), 5, h=9); cypress(m, q(2), 13, h=9); olive(m, q(4), 9, h=2)
        flowers(m, [(q(x), z) for x in (5, 6) for z in (4, 6, 8, 10, 12, 14)] + [(q(x), 3) for x in (1, 3, 4)], ("lavender", "allium", "poppy", NS + "blue_iris", "short_grass"))
        for z in (8, 9, 10):
            put(m, q(1), 1, z, st(NS + "travertine_brick", "west" if s < 0 else "east"))
    weather(m)
    return m, (c, 1, WZ - 1)


def townhall_high(stage):
    """The great hall of stage 3 with a lantern storey on its roof; in the capital of a region also the gilded chariot of the sun, two
    columns with sphinxes and a floor of coloured marble."""
    m, off = g.townhall3()
    c = off[0]
    a0, a1, b0, b1, y0 = c - 5, c + 5, 5, 12, 13                         # lantern
    clear(m, a0, y0, b0, a1, 24, b1)
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            if x in (a0, a1) or z in (b0, b1):
                k = x - a0 if z in (b0, b1) else z - b0
                co = x in (a0, a1) and z in (b0, b1) or z in (b0, b1) and k % 5 == 0
                for y in range(y0, y0 + 6):
                    m.set(x, y, z, QUARTZ if co or y == y0 + 5 else PANE if y in (y0 + 3, y0 + 4) and k % 5 else BLUE if y == y0 + 2 else mix(CHALK, x, y, z))
    r = {(x, z): min(x - a0 + 1, a1 + 1 - x, z - b0 + 1, b1 + 1 - z) for x in range(a0 - 1, a1 + 2) for z in range(b0 - 1, b1 + 2)}
    o.tiles(m, r, y0 + 6, flush=True)
    m.fill(a0 + 1, y0 + 5, b0 + 1, a1 - 1, y0 + 5, b1 - 1, MC + "dark_oak_planks"); m.fill(a0 + 1, y0, b0 + 1, a1 - 1, y0, b1 - 1, MC + "dark_oak_planks")
    for x in (a0 + 2, a1 - 2):
        for z in (b0 + 2, b1 - 2):
            m.set(x, y0 + 4, z, MC + "lantern[hanging=true,waterlogged=false]")
    for x in (a0 - 1, a1 + 1):
        for z in (b0 - 1, b1 + 1):
            acroterion(m, x, z)
    for x in (c - 3, c, c + 3):
        put(m, x, y0 + 1, b1 + 1, o.panel("boss", "south", mat=GOLD))
    # gable over the entrance of the stoa
    H = 8
    for x in range(c - 4, c + 5):
        for z in (17, 18):
            for q in range(H, H + 5):
                if "shingle" in m.get(x, q, z):
                    m.set(x, q, z, None)
    p = {(x, z): min(x - c + 5, c + 5 - x) for x in range(c - 5, c + 6) for z in range(16, 19)}
    for x in range(c - 4, c + 5):
        m.set(x, H, 17, BLUE if x % 2 else QUARTZ)
        for q in range(H + 1, H + 1 + p[(x, 17)] // 2):
            m.set(x, q, 17, RED if abs(x - c) < 3 else MARBLE)
    slope(m, p, H + 1, "z", rake=lambda x, z: z == 18)
    for x, t in ((c - 2, "roundel"), (c, "boss"), (c + 2, "roundel")):
        m.set(x, H + 1, 18, o.panel(t, "south", mat=GOLD if x == c else MARBLE))
    for x in (c - 5, c, c + 5):
        acroterion(m, x, 18)
    for x in (c - 2, c + 2):                                             # fire bowls at the doors
        m.set(x, 2, 18, o.post("up", "turned", BRONZE)); m.set(x, 3, 18, campfire()); m.set(x, 1, 18, QUARTZ)
    if stage == 5:
        for x in range(11, 22):                                          # floor of coloured marble
            for z in range(19, WZ_ - 1):
                if m.get(x, 0, z) != GRASS and m.get(x, 0, z) != MC + "rooted_dirt" and abs(x - c) < 4:
                    q = math.hypot(x - c, z - 26)
                    m.set(x, 0, z, GOLD if q < 0.8 else OCHRE if q < 1.6 else BLUE if q < 2.4 else MARBLE if (x + z) % 2 else VEIN)
        for s in (-1, 1):                                                # columns with sphinxes at the street
            x = c + s * 2
            m.set(x, 1, 28, QUARTZ)
            o.shaft(m, x, 28, 2, 8, MARBLE, GOLD); m.set(x, 9, 28, QUARTZ); m.set(x, 10, 28, STATUE.format("south"))
        y = max(q[1] for q in m.blocks if q[0] == c and q[2] in (8, 9))  # the chariot of the sun on the roof
        for x in range(c - 2, c + 3):
            for z in (8, 9):
                m.set(x, y, z, QUARTZ)
                m.set(x, y + 1, z, GOLD if z == 8 and x == c else None)
        for x in (c - 2, c - 1, c + 1, c + 2):                           # four horses
            m.set(x, y + 1, 9, o.pillar("pillar_column", GOLD)); m.set(x, y + 2, 9, st(GOLD_ST, "north")); m.set(x, y + 1, 8, st(GOLD_ST, "south", "top"))
        m.set(c, y + 2, 8, STATUE.format("south")); m.set(c, y + 3, 8, o.panel("full", "south", mat=GOLD)); m.set(c, y + 1, 9, o.panel("roundel", "south", mat=GOLD))
        for x in (c - 4, c + 4):
            acroterion(m, x, 8)
    weather(m)
    return m, off


WZ_ = 30
GOLD_ST = MC + "waxed_cut_copper"

PIECES = {"house2": house2, "house4": house4, "house5": house5, "hut1": lambda: hut(1), "hut2": lambda: hut(2), "hut3": lambda: hut(3),
          "townhall1": lambda: townhall_low(1), "townhall2": lambda: townhall_low(2), "townhall4": lambda: townhall_high(4), "townhall5": lambda: townhall_high(5)}


if __name__ == "__main__":
    want = [a for a in sys.argv[1:] if not a.startswith("-")]
    write({k: f for k, f in PIECES.items() if not want or any(w in k for w in want)}, "greece")
