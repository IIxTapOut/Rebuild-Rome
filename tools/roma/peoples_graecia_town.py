"""Workshops, public buildings, gardens and market stalls of the Greek towns; look and helpers as in peoples_graecia.py.

    python3 tools/roma/peoples_graecia_town.py [part of a name ...]
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, AIR, stairs, slab
import details as d
import ornament as o
from peoples import bed, log, pot, barrel, chest, campfire, PANE, GRASS
from peoples_parts import MC, NS, SU, OPP, STEP, st, sl, tr, fence, wall, mix, put, ground, shelf, sconce, write
from peoples_graecia import *
from peoples_graecia import banner_

OAKLOG = NS + "stripped_cypress_log[axis=y]"
CHIS = MC + "chiseled_quartz_block"
SOIL = MC + "farmland[moisture=7]"


def plot(w, dz, h=22):
    m = Model(w, h, dz)
    m.fill(0, 0, 0, w - 1, 0, dz - 1, GRASS)
    return m, w // 2


def open_hall(m, x0, z0, x1, z1, H, posts, back=RUBBLE, sides=(True, True), floor=None):
    """Shed with a gable roof along x: wall in the north (and at the sides), posts and a beam in the south."""
    ground(m, x0, z0, x1, z1, floor or [MC + "cobblestone", NS + "cobbled_travertine", NS + "travertine_tiles", NS + "cobbled_travertine"])
    for y in range(1, H + 1):
        for x in range(x0, x1 + 1):
            m.set(x, y, z0, mix(back if y == 1 else CHALK, x, y, z0))
        for z in range(z0, z1 + 1):
            for x, on in ((x0, sides[0]), (x1, sides[1])):
                if on:
                    m.set(x, y, z, QUOIN if z == z1 else mix(back if y == 1 else CHALK, x, y, z))
    for x in range(x0, x1 + 1):
        m.set(x, H, z1, BEAM % "x")
    for x in posts:
        m.set(x, 1, z1, QUOIN)
        for y in range(2, H):
            m.set(x, y, z1, OAKLOG)
    r = {(x, z): min(z - z0 + 1, z1 + 1 - z) for x in range(x0 - 1, x1 + 2) for z in range(z0 - 1, z1 + 2)}
    gable_ends(m, r, H + 1, [(x, z) for x in (x0, x1) for z in range(z0, z1 + 1)])
    slope(m, r, H + 1, "x")
    for x in posts:
        for z in range(z0 + 1, z1):
            put(m, x, H + 1, z, BEAM % "z")
    rafters(m, [(x, z0 - 1) for x in range(x0, x1 + 1)], H, "north"); rafters(m, [(x, z1 + 1) for x in range(x0, x1 + 1)], H, "south")


def ring_roof(m, x0, z0, x1, z1, q0, r0, q1, r1, y, over=1):
    """Low roofs round a court that is open over q0..q1, r0..r1; returns {(x, z): distance from the eaves}."""
    cells = {}
    for x in range(x0 - over, x1 + over + 1):
        for z in range(z0 - over, z1 + over + 1):
            if q0 <= x <= q1 and r0 <= z <= r1:
                continue
            k = max(q0 - x, x - q1, r0 - z, z - r1) - 1
            cells[(x, z)] = min(x - x0 + over, x1 + over - x, z - z0 + over, z1 + over - z, k)
    o.tiles(m, cells, y, flush=True)
    return cells


def pithos(m, x, z):
    """Great storage jar, sunk into the ground."""
    m.set(x, 0, z, MC + "terracotta"); m.set(x, 1, z, pot()); put(m, x, 2, z, tr(CY, "north", "bottom"))


# ================================================================== workshops

def pottery():
    """Potter's yard: wheels and drying boards under an open roof, the domed kiln with its stoke hole, the clay pit, at the street
    the shop with the painted vases."""
    m, c = plot(17, 17)
    open_hall(m, 1, 1, 9, 6, 4, (1, 5, 9), sides=(True, False), floor=[MC + "packed_mud", MC + "clay", MC + "packed_mud", NS + "cobbled_travertine"])
    # shop: small house at the right
    a0, a1, b0, b1, H = 9, 15, 1, 8, 4
    ground(m, a0, b0, a1, b1, PAVE)
    plaster(m, a0, b0, a1, b1, 1, H, band=OCHRE)
    r = {(x, z): min(x - a0 + 1, a1 + 1 - x) for x in range(a0 - 1, a1 + 2) for z in range(b0 - 1, b1 + 2)}
    for (x, y, z), s in list(m.blocks.items()):                          # the gable of the house stands before the roof of the shed
        if y > H and x >= a0 - 1 and "shingle" in s:
            m.set(x, y, z, None)
    gable_ends(m, r, H + 1, [(x, z) for z in (b0, b1) for x in range(a0, a1 + 1)])
    for z in range(b0, b1 + 1):
        for q in range(H + 1, H + 2):
            m.set(a0, q, z, mix(CHALK, a0, q, z)) if z in (b0, b1) else None
    slope(m, r, H + 1, "z")
    for x in range(a0 + 1, a1):
        for z in range(b0 + 1, b1):
            put(m, x, H + 1, z, CY + "_planks")
    m.set(12, H + 1, b1 + 1, o.panel("roundel", "south", mat=BLACK))
    doorway(m, 11, 1, b1); doorway(m, a0, 1, 4, "west", wood=CY, frame=None)
    for x in (13, 14):                                                   # counter
        m.set(x, 1, b1, sl(CY, "top")); m.set(x, 2, b1, None); m.set(x, 3, b1, BEAM % "x")
    m.set(13, 2, b1, URN); m.set(14, 2, b1, pot())
    for x in (12, 13, 14, 15):
        put(m, x, 3, b1 + 1, SU + f"awning_{'orange' if x % 2 else 'white'}[bottom=true,facing=south,slanted=true]")
    window(m, a1, 2, 4, "east", box=True); window(m, 12, 2, b0, "north")
    for z in (2, 3, 5, 6):                                               # vases on boards along the wall
        m.set(14, 1, z, sl(CY, "top")); m.set(14, 2, z, [pot(), URN, pot(), URN][z % 4])
    for x in (10, 11, 13):
        m.set(x, 1, 2, [chest("south"), pot(), 0, barrel()][x - 10]); shelf(m, x, 3, 2, "south")
    m.set(12, 1, 2, CHIS); m.set(12, 2, 2, URN); m.set(10, 1, 7, barrel()); rug(m, 11, 4, 12, 6, 1, "orange", "orange"); lamp(m, 12, H, 5)
    # wheels, clay, drying boards
    for x in (3, 6):
        m.set(x, 1, 4, MC + "grindstone[face=floor,facing=north]"); m.set(x, 1, 5, st(CY, "south")); put(m, x + 1, 1, 4, MC + ("clay" if x == 3 else "water_cauldron[level=3]"))
        lamp(m, x, 4, 4)
    for x in range(2, 9):
        m.set(x, 1, 2, sl(CY, "top")); m.set(x, 3, 2, sl(CY, "top"))
        m.set(x, 2, 2, [pot(), URN, pot(), MC + "flower_pot", pot(), URN, pot()][x - 2])
    for x in (2, 4, 7):
        put(m, x, 4, 2, MC + "flower_pot") if m.get(x, 4, 2) == AIR else None
    m.set(2, 1, 3, MC + "clay"); m.set(2, 2, 3, sl(MC + "brick"))
    # kiln: round, of mud brick, smoke at the top
    kx, kz = 4, 11
    MUD = [MC + "packed_mud", MC + "mud_bricks", MC + "bricks", MC + "mud_bricks"]
    for y, rr in ((1, 2.3), (2, 2.3), (3, 1.6), (4, 1.0)):
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                q = math.hypot(dx, dz)
                if q <= rr:
                    m.set(kx + dx, y, kz + dz, mix(MUD, kx + dx, y, kz + dz))
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                m.set(kx + dx, 0, kz + dz, MC + "coarse_dirt")
    for dx, dz, f in ((2, 0, "west"), (-2, 0, "east"), (0, -2, "south"), (0, 2, "north")):
        m.set(kx + dx, 3, kz + dz, st(MC + "mud_brick", f))
        m.set(kx + dx // 2, 4, kz + dz // 2, st(MC + "mud_brick", f))
    for dx in (-1, 1):
        for dz in (-1, 1):
            put(m, kx + 2 * dx, 1, kz + dz, st(MC + "mud_brick", "west" if dx > 0 else "east"))
    m.set(kx, 4, kz, None); m.set(kx, 3, kz, campfire())
    m.set(kx, 1, kz + 2, MC + "blast_furnace[facing=south,lit=true]"); m.set(kx, 2, kz + 2, MC + "bricks")
    for x in (6, 7):
        m.set(x + 1, 1, 9, log("oak", "z")); m.set(x + 1, 1, 10, log("oak", "z"))
    m.set(7, 2, 9, log("oak", "z")); m.set(8, 2, 9, sl(MC + "spruce"))
    # clay pit, jars to dry in the sun
    for x in range(11, 15):
        for z in range(11, 15):
            e = x in (11, 14) or z in (11, 14)
            m.set(x, 0, z, MC + "clay" if not e else mix([MC + "mud", MC + "coarse_dirt", MC + "packed_mud"], x, 0, z))
    m.set(12, 0, 12, WATER); m.set(13, 0, 12, WATER); m.set(12, 1, 14, SU + "sack[open=true]"); m.set(14, 1, 11, MC + "clay")
    ground(m, 1, 7, 10, 8, [MC + "packed_mud", MC + "coarse_dirt", MC + "gravel"]); ground(m, 7, 7, 10, 16, COURT); ground(m, 11, 9, 15, 10, COURT)
    jars(m, [(1, 14), (2, 14), (3, 14), (1, 13), (5, 14)], kinds=[pot(), pot(), URN, pot(), URN])
    yard_wall(m, [(0, 7, 0, 15), (0, 15, 6, 15), (10, 15, 16, 15), (16, 9, 16, 15)], h=1)
    for x in (6, 10):
        m.set(x, 1, 15, mix(RUBBLE, x, 1, 15)); m.set(x, 2, 15, QUOIN); m.set(x, 3, 15, pot())
    weather(m)
    return m, (c, 1, 16)


def mason():
    """Sculptor's yard: under the roof the half-finished statues and reliefs, outside a colossus on its scaffold, marble blocks, column
    drums and the crane that lifts them."""
    m, c = plot(19, 18)
    DUST = [NS + "cobbled_travertine", MC + "gravel", NS + "white_chalk", MC + "gravel", NS + "cobbled_travertine"]
    open_hall(m, 1, 1, 17, 6, 4, (1, 5, 9, 13, 17), floor=DUST)
    for x in range(2, 17):
        if x % 4 != 1:
            put(m, x, 2, 2, None)
    for i, x in enumerate((3, 7, 11)):                                   # finished work on plinths, painted reliefs between
        m.set(x, 1, 2, CHIS); m.set(x, 2, 2, STATUE.format("south"))
    for x, t in ((5, "roundel"), (9, "boss"), (13, "roundel")):
        m.set(x, 2, 2, o.panel(t, "south", mat=GOLD if t == "boss" else MARBLE)); m.set(x, 1, 2, QUARTZ)
    m.set(15, 1, 2, chest("south")); m.set(16, 1, 2, barrel()); m.set(16, 1, 3, SACK); shelf(m, 15, 3, 2, "south"); shelf(m, 16, 3, 2, "south")
    m.set(3, 1, 4, MC + "stonecutter[facing=south]"); m.set(4, 1, 4, QUARTZ); m.set(4, 2, 4, o.pillar("pillar_capital", MARBLE))
    m.set(7, 1, 4, sl(CY, "top")); m.set(8, 1, 4, sl(CY, "top")); m.set(7, 2, 4, URN); m.set(8, 2, 4, CANDLE)
    m.set(11, 1, 4, MARBLE); m.set(11, 2, 4, st(MC + "quartz", "west")); m.set(12, 1, 4, st(MC + "smooth_quartz", "west")); m.set(15, 1, 4, MC + "grindstone[face=floor,facing=east]"); m.set(14, 1, 4, MC + "smithing_table")
    for x in (3, 7, 11, 15):
        lamp(m, x, 4, 4)
    ground(m, 1, 7, 17, 16, DUST); ground(m, 8, 7, 10, 17, COURT)
    # the colossus: legs, body, one arm still in the block; a scaffold on both sides
    x, z = 4, 11
    for q in range(-2, 3):
        for w in (-1, 0, 1):
            m.set(x + q, 1, z + w, QUOIN if abs(q) == 2 else QUARTZ)
    for s in (-1, 1):
        for y in (2, 3):
            m.set(x + s, y, z, MC + "quartz_pillar[axis=y]")
        m.set(x + s, 2, z + 1, st(MC + "smooth_quartz", "north"))
    for q in (-1, 0, 1):
        m.set(x + q, 4, z, MARBLE); m.set(x + q, 5, z, MARBLE); m.set(x + q, 6, z, QUARTZ)
        m.set(x + q, 4, z + 1, st(MC + "smooth_quartz", "north", "top"))
    m.set(x, 7, z, MC + "chiseled_quartz_block"); m.set(x, 8, z, sl(MC + "smooth_quartz")); m.set(x - 2, 6, z, st(MC + "smooth_quartz", "east", "top")); m.set(x - 2, 5, z, QUARTZ); m.set(x - 2, 4, z, st(MC + "smooth_quartz", "east", "top"))
    m.set(x + 2, 6, z, QUARTZ); m.set(x + 2, 5, z, MC + "calcite"); m.set(x + 2, 4, z, MC + "calcite")
    for s in (-3, 3):
        if 0 < x + s:
            for w in (-1, 1):
                for y in range(1, 7):
                    m.set(x + s, y, z + w, fence(CY))
            for w in (-1, 0, 1):
                m.set(x + s, 7 if s < 0 else 4, z + w, CY + "_planks" if s > 0 else sl(CY))
    for y in range(1, 5):
        m.set(x + 4, y, z, None)
    # blocks, drums, crane
    for q, w in ((13, 9), (14, 9), (13, 10), (14, 10), (16, 9)):
        m.set(q, 1, w, MARBLE)
    m.set(13, 2, 9, QUARTZ); m.set(14, 2, 9, sl(MC + "smooth_quartz")); m.set(16, 1, 10, MC + "calcite")
    for q in (12, 14, 16):                                               # drums of a column
        m.set(q, 1, 15, o.pillar("pillar_column", MARBLE)); m.set(q, 2, 15, o.pillar("pillar_column", MARBLE)) if q == 12 else None
    m.set(16, 2, 15, o.pillar("pillar_capital", MARBLE))
    for q, w in ((11, 11), (11, 13), (16, 12)):                          # three legs and the hanging block
        for y in range(1, 6):
            m.set(q, y, w, OAKLOG)
    for q in range(11, 17):
        m.set(q, 6, 12, BEAM % "x")
    m.set(11, 6, 11, BEAM % "z"); m.set(11, 6, 13, BEAM % "z"); m.set(11, 5, 12, None)
    for y in (4, 5):
        m.set(14, y, 12, MC + "chain[axis=y,waterlogged=false]")
    m.set(14, 3, 12, QUARTZ); m.set(12, 1, 12, MC + "grindstone[face=floor,facing=north]")
    yard_wall(m, [(0, 7, 0, 16), (0, 16, 6, 16), (12, 16, 18, 16), (18, 7, 18, 16)], h=1)
    for q in (7, 11):
        m.set(q, 1, 16, QUOIN); m.set(q, 2, 16, CHIS); m.set(q, 3, 16, STATUE.format("south"))
    flowers(m, [(x_, 17) for x_ in (1, 3, 4, 13, 14, 16)])
    weather(m)
    return m, (c, 1, 17)


def oil_press():
    """Olive press: the mill with its two stones, the long press beam weighted with a stone, the basin the oil runs into, a store of
    great jars; two olive trees before the door."""
    m, c = plot(19, 16)
    x0, x1, z0, z1, H, E = 1, 17, 1, 7, 4, 5
    ground(m, x0, z0, x1, z1, [NS + "cobbled_travertine", NS + "travertine_tiles", NS + "travertine"])
    plaster(m, x0, z0, x1, z1, 1, H)
    r = {(x, z): min(z, 8 - z) for x in range(x0 - 1, x1 + 2) for z in range(0, 9)}
    gable_ends(m, r, E, [(x, z) for x in (x0, x1) for z in range(z0, z1 + 1)])
    slope(m, r, E, "x")
    partition(m, [(12, z) for z in range(2, 7)], 1, H); gable_ends(m, r, E, [(12, z) for z in range(z0, z1 + 1)])
    rafters(m, [(x, 0) for x in range(x0, x1 + 1)], H, "north"); rafters(m, [(x, 8) for x in range(x0, x1 + 1)], H, "south")
    for x in (4, 8, 14):
        for z in range(2, 7):
            m.set(x, E, z, BEAM % "z")
    for x in (c - 1, c, c + 1):                                          # wide gate
        for y in (1, 2, 3):
            m.set(x, y, z1, None)
        m.set(x, H, z1, BEAM % "x"); m.set(x, 0, z1, NS + "polished_travertine")
    for x in (c - 2, c + 2):
        for y in (1, 2, 3, 4):
            m.set(x, y, z1, QUOIN)
    doorway(m, 12, 1, 5, "east", wood=CY, frame=None); doorway(m, 15, 1, z1)
    window(m, 4, 2, z1, "south", box=True); window(m, x0, 2, 4, "west"); window(m, x1, 2, 4, "east", box=True)
    for x in (4, 9, 15):
        window(m, x, 2, z0, "north", shut=CY)
    # mill: basin, axle, two stones
    kx, kz = 10, 4
    m.set(kx, 1, kz, MC + "polished_andesite"); m.set(kx, 2, kz, wall(MC + "andesite")); m.set(kx, 3, kz, fence(CY))
    for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(kx + dx, 1, kz + dz, st(MC + "polished_andesite", f))
    m.set(kx - 1, 2, kz, MC + "smooth_basalt"); m.set(kx + 1, 2, kz, MC + "smooth_basalt")
    # press: bed with baskets, beam from the wall, weight
    m.set(2, 1, 3, QUOIN); m.set(2, 2, 3, QUOIN)
    for x in range(1, 8):
        m.set(x, 3, 3, MC + "stripped_oak_log[axis=x]")
    m.set(3, 0, 3, MC + "polished_andesite"); m.set(3, 1, 3, MC + "hay_block[axis=y]"); m.set(3, 2, 3, MC + "brown_wool"); m.set(4, 0, 3, MC + "polished_andesite"); m.set(4, 1, 3, sl(MC + "polished_andesite")); m.set(4, 0, 4, MC + "polished_andesite")
    m.set(4, 0, 5, MC + "yellow_stained_glass"); m.set(7, 2, 3, MC + "chain[axis=y,waterlogged=false]"); m.set(7, 1, 3, MC + "polished_andesite")
    m.set(2, 1, 5, URN); m.set(2, 1, 6, pot()); m.set(3, 1, 6, SACK); m.set(2, 1, 2, SU + "sack[open=true]"); m.set(5, 1, 6, barrel()); m.set(6, 1, 6, barrel("south"))
    lamp(m, 5, H, 5); lamp(m, 10, H, 6); m.set(8, 1, 2, SACK); m.set(7, 1, 2, SU + "sack[open=true]"); m.set(11, 1, 2, MC + "composter[level=5]")
    # store
    for x in (13, 14, 15, 16):
        for z in (2, 4):
            if (x, z) != (13, 4):
                pithos(m, x, z)
    m.set(13, 1, 6, chest("north")); lamp(m, 15, H, 5)
    # before the house: trees, ladder, cart of baskets, bench
    ground(m, 3, 8, 15, 10, COURT); ground(m, 8, 8, 10, 15, PATH); ground(m, 14, 8, 16, 9, COURT)
    olive(m, 4, 12, h=2); olive(m, 14, 12, h=2)
    m.set(5, 1, 14, MC + "composter[level=7]"); m.set(6, 1, 13, SU + "sack[open=true]"); m.set(13, 1, 14, MC + "composter[level=6]"); m.set(2, 1, 8, st(CY, "north")); m.set(3, 1, 8, st(CY, "north"))
    m.set(5, 1, 8, pot()); m.set(12, 1, 8, URN)
    yard_wall(m, [(0, 9, 0, 15), (0, 15, 6, 15), (12, 15, 18, 15), (18, 9, 18, 15)], h=1)
    for q in (6, 12):
        m.set(q, 1, 15, mix(RUBBLE, q, 1, 15)); m.set(q, 2, 15, QUOIN); m.set(q, 3, 15, MC + "potted_fern")
    weather(m)
    return m, (c, 1, 15)


def tavern():
    """Tavern: taproom with a masonry counter and jars let into it, kitchen, guest rooms above behind a balcony; before it the court
    with long tables under the vine and the board of the kottabos players."""
    m, c = plot(19, 20)
    x0, x1, z0, z1, U, E = 1, 17, 1, 7, 4, 8
    ground(m, x0, z0, x1, z1, PAVE)
    plaster(m, x0, z0, x1, z1, 1, U - 1); m.fill(x0 + 1, U, z0 + 1, x1 - 1, U, z1 - 1, CY + "_planks"); plaster(m, x0, z0, x1, z1, U, E - 1, foot=0, band=RED)
    for x in range(x0, x1 + 1):
        m.set(x, U, z0, BEAM % "x"); m.set(x, U, z1, BEAM % "x")
    for z in range(z0 + 1, z1):
        m.set(x0, U, z, BEAM % "z"); m.set(x1, U, z, BEAM % "z")
    r = {(x, z): min(z, 10 - z) for x in range(x0 - 1, x1 + 2) for z in range(0, 11)}
    gable_ends(m, r, E, [(x, z) for x in (x0, x1) for z in range(z0, z1 + 1)])
    slope(m, r, E, "x")
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            put(m, x, E, z, sl(CY, "top"))
    for x in range(x0, x1 + 1):                                          # front wall reaches up below the wide roof
        m.set(x, E, z1, mix(CHALK, x, E, z1))
    # balcony on posts, the roof over it
    for x in range(x0, x1 + 1):
        m.set(x, U, 8, CY + "_planks"); m.set(x, U, 9, BEAM % "x"); m.set(x, E - 1, 9, BEAM % "x")
    for x in (x0, 5, 13, x1):
        for y in (1, 2, 3):
            m.set(x, y, 9, OAKLOG if y > 1 else QUOIN)
        for y in (5, 6):
            m.set(x, y, 9, OAKLOG)
    balustrade(m, [(x, 9) for x in range(x0, x1 + 1)], U + 1); balustrade(m, [(x, 8) for x in (x0, x1)], U + 1, "z")
    ground(m, x0, 8, x1, 9, PAVE)
    # taproom
    doorway(m, c, 1, z1); window(m, 6, 2, z1, "south"); window(m, 3, 2, z1, "south"); window(m, 15, 2, z1, "south"); window(m, x0, 2, 4, "west", box=True); window(m, x1, 2, 4, "east", box=True)
    for x in range(4, 8):                                                # counter with jars
        m.set(x, 1, 4, NS + "polished_travertine" if x % 2 else pot()); m.set(x, 2, 4, sl(NS + "travertine_brick") if x % 2 else URN if x == 4 else None)
    m.set(8, 1, 4, NS + "polished_travertine"); m.set(8, 2, 4, SU + "goblet"); m.set(5, 2, 4, SU + "goblet")
    for x in range(3, 10):
        m.set(x, 1, 2, barrel("south") if x % 3 else MC + "smoker[facing=south,lit=true]"); m.set(x, 2, 2, [URN, barrel("south"), JAR][x % 3]); shelf(m, x, 3, 2, "south") if x % 3 == 0 else None
    for x, z in ((3, 6), (13, 5)):
        m.set(x, 1, z, sl(CY, "top")); m.set(x, 2, z, CANDLE); m.set(x - 1, 1, z, st(CY, "west")); m.set(x + 1, 1, z, st(CY, "east"))
    lamp(m, 6, U - 1, 5); lamp(m, 11, U - 1, 5)
    for i in range(4):                                                   # stairs at the back wall to the east
        m.set(12 + i, 1 + i, 2, st(CY, "east"))
        if i:
            m.set(12 + i, i, 2, st(CY, "west", "top"))
        for q in range(2 + i, 5 + i):
            m.set(12 + i, q, 2, None)
    m.set(16, 1, 2, barrel()); m.set(16, 1, 3, SACK); m.set(16, 1, 6, chest("west"))
    balustrade(m, [(x, 3) for x in range(12, 16)], U + 1)
    # guest rooms above
    y = U + 1
    for a in (6, 11):
        partition(m, [(a, z) for z in range(2 if a == 6 else 4, 7)], y, E - 1)
    doorway(m, 6, y, 5, "east", wood=CY, frame=None, step=False); doorway(m, 11, y, 5, "east", wood=CY, frame=None, step=False)
    doorway(m, c, y, z1, frame=None, step=False); doorway(m, 14, y, z1, frame=None, step=False); doorway(m, 4, y, z1, frame=None, step=False)
    bed(m, 2, y, 2, "red"); bed(m, 4, y, 2, "yellow"); m.set(3, y, 2, chest("south")); m.set(2, y, 6, URN); bed(m, 7, y, 2, "blue"); bed(m, 9, y, 2, "white"); m.set(8, y, 2, chest("south")); m.set(10, y, 2, pot()); m.set(12, y, 6, barrel()); m.set(16, y, 6, pot())
    rug(m, 2, 4, 4, 5, y, "red", "white"); rug(m, 7, 4, 9, 5, y, "blue", "white"); lamp(m, 4, E - 1, 4); lamp(m, 8, E - 1, 4); lamp(m, 14, E - 1, 5)
    for x in (3, 8, 15):
        window(m, x, y + 1, z0, "north")
    window(m, x0, y + 1, 4, "west", box=True); window(m, x1, y + 1, 5, "east", box=True); window(m, 6, y + 1, z1, "south", box=True); window(m, 12, y + 1, z1, "south", box=True)
    for x in (3, 15):
        lamp(m, x, U - 1, 8)
    # court
    ground(m, 1, 10, 17, 18, COURT); ground(m, 8, 10, 10, 19, PAVE)
    trellis(m, 1, 11, 6, 17, y=4); trellis(m, 12, 11, 17, 17, y=4)
    for a in (2, 13):
        for z in (13, 15):
            for i in range(4):
                m.set(a + i, 1, z, sl(CY, "top")); put(m, a + i, 2, z, [URN, CANDLE, SU + "goblet", pot()][(i + z) % 4])
            for i in range(4):
                m.set(a + i, 1, z - 1, st(CY, "north")) if z == 13 else m.set(a + i, 1, z + 1, st(CY, "south"))
    for x, z in ((4, 14), (15, 14)):
        m.set(x, 1, z, CARPET.format("red")); lamp(m, x, 4, z) if m.get(x, 4, z) == AIR else None
    m.set(1, 1, 10, pot()); m.set(17, 1, 10, barrel()); m.set(17, 2, 10, URN); m.set(7, 1, 10, pot()); m.set(11, 1, 10, pot())
    yard_wall(m, [(0, 10, 0, 18), (0, 18, 18, 18), (18, 10, 18, 18)], h=1)
    court_gate(m, c, 18)
    weather(m)
    return m, (c, 1, 19)


# ================================================================== soldiers

def barracks():
    """Barracks round the drill yard: gate tower to the street, sleeping rooms and armoury in the two-storey block behind, open halls
    with weapon racks at the sides, straw men to stab at."""
    m, c = plot(27, 26, h=24)
    STONE = [NS + "travertine_bricks", NS + "travertine_bricks", NS + "cobbled_travertine", NS + "travertine"]
    ground(m, 1, 8, 25, 22, [MC + "coarse_dirt", MC + "gravel", MC + "packed_mud", MC + "coarse_dirt", MC + "sand"])
    # north block
    x0, x1, z0, z1, U, E = 1, 25, 1, 7, 5, 9
    ground(m, x0, z0, x1, z1, PAVE)
    plaster(m, x0, z0, x1, z1, 1, U - 1, foot=2); m.fill(x0 + 1, U, z0 + 1, x1 - 1, U, z1 - 1, CY + "_planks"); plaster(m, x0, z0, x1, z1, U, E - 1, foot=0, band=RED)
    for x in range(x0, x1 + 1):
        m.set(x, U, z0, NS + "polished_travertine"); m.set(x, U, z1, NS + "polished_travertine")
    for z in range(z0, z1 + 1):
        m.set(x0, U, z, NS + "polished_travertine"); m.set(x1, U, z, NS + "polished_travertine")
    r = {(x, z): min(x - x0 + 1, x1 + 1 - x, z - z0 + 1, z1 + 1 - z) for x in range(x0 - 1, x1 + 2) for z in range(z0 - 1, z1 + 2)}
    o.tiles(m, r, E, flush=True)
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            put(m, x, E, z, sl(CY, "top"))
    rafters(m, [(x, 0) for x in range(x0, x1 + 1)], E - 1, "north"); rafters(m, [(x, 8) for x in range(x0, x1 + 1)], E - 1, "south")
    for a in (9, 17):
        partition(m, [(a, z) for z in range(2, 7)], 1, U - 1); partition(m, [(a, z) for z in range(2, 7)], U + 1, E - 1)
        doorway(m, a, 1, 5, "east", wood=CY, frame=None); doorway(m, a, U + 1, 5, "east", wood=CY, frame=None, step=False)
    doorway(m, c, 1, z1, wood=MC + "dark_oak"); m.set(c, 4, z1, GOLD)
    for x in (4, 7, 19, 22):
        window(m, x, 3, z1, "south"); window(m, x, 3, z0, "north", shut=None); window(m, x, U + 2, z1, "south"); window(m, x, U + 2, z0, "north", shut=None)
    for x in (11, 15):
        window(m, x, 3, z1, "south", shut=None); window(m, x, U + 2, z1, "south")
    window(m, x0, 3, 4, "west"); window(m, x1, 3, 4, "east"); window(m, x0, U + 2, 4, "west"); window(m, x1, U + 2, 4, "east")
    for i, x in enumerate((9, 17, 6, 20)):
        put(m, x, U + 2, z1 + 1, o.panel("roundel", "south", mat=BRONZE if i < 2 else GOLD))
    # hall with stairs, mess to the left, armoury to the right
    for i in range(5):
        m.set(10 + i, 1 + i, 2, st(CY, "east"))
        if i:
            m.set(10 + i, i, 2, st(CY, "west", "top"))
        for q in range(2 + i, 6 + i):
            if q < E:
                m.set(10 + i, q, 2, None)
    balustrade(m, [(x, 3) for x in range(10, 15)], U + 1); balustrade(m, [(10, 2)], U + 1, "z")
    m.set(16, 1, 2, CHIS); m.set(16, 2, 2, STATUE.format("south")); lamp(m, c, U - 1, 5)
    for x in range(3, 8):
        m.set(x, 1, 4, sl(CY, "top")); m.set(x, 1, 3, st(CY, "north")); m.set(x, 1, 5, st(CY, "south")); put(m, x, 2, 4, [URN, None, CANDLE, SU + "goblet", pot()][x - 3]) if x != 4 else None
    m.set(2, 1, 2, MC + "furnace[facing=south,lit=true]"); m.set(3, 1, 2, MC + "smoker[facing=south,lit=false]"); m.set(8, 1, 2, barrel()); m.set(7, 1, 2, barrel("south")); m.set(8, 2, 2, SACK); lamp(m, 5, U - 1, 4)
    for x in range(18, 25):
        if x % 2 == 0:
            m.set(x, 1, 2, chest("south")); m.set(x, 3, 2, o.panel("roundel", "south", mat=[BRONZE, GOLD, BRONZE][x // 2 % 3]))
        else:
            for q in (1, 2, 3):
                m.set(x, q, 2, o.post("up", "plain", OL + "_planks"))
    m.set(24, 1, 6, MC + "smithing_table"); m.set(23, 1, 6, MC + "grindstone[face=floor,facing=north]"); m.set(24, 1, 5, MC + "anvil[facing=north]"); m.set(20, 1, 5, MC + "fletching_table"); m.set(21, 1, 5, barrel()); lamp(m, 21, U - 1, 4)
    y = U + 1                                                            # sleeping rooms
    for a in (2, 18):
        for i in range(4):
            bed(m, a + 2 * i, y, 2, ["red", "white"][i % 2]); m.set(a + 2 * i, y, 6, chest("north") if i % 2 == 0 and a + 2 * i not in (4, 20) else barrel()) if a + 2 * i not in (8,) else None
        lamp(m, a + 3, E - 1, 4)
    m.set(8, y, 6, None); m.set(16, y, 2, chest("south")); m.set(16, y, 3, MC + "cartography_table"); lamp(m, c, E - 1, 5); m.set(12, y, 6, sl(CY, "top")); m.set(12, y + 1, 6, CANDLE)
    # open halls at the sides: lean-to against the outer wall
    for s in (-1, 1):
        q = lambda x: x if s < 0 else 26 - x
        for z in range(8, 23):
            for y_ in range(1, 6):
                m.set(q(1), y_, z, mix(STONE, q(1), y_, z))
            m.set(q(5), 4, z, BEAM % "z") if z > 8 else None
            for x in range(2, 6):
                m.set(q(x), 0, z, mix(PAVE, q(x), 0, z))
        cells = {(q(x), z): 6 - x for x in range(1, 7) for z in range(9, 23)}
        o.tiles(m, cells, 5, ghosts={**{(q(0), z): 6 for z in range(9, 23)}, **{(q(x), z): 6 - x for x in range(1, 7) for z in (8, 23)}}, flush=True, only_free=False)
        for z in range(8, 23):
            for y_ in range(5, 8):
                m.set(q(1), y_, z, mix(STONE, q(1), y_, z))
            m.set(q(1), 8, z, wall(NS + "travertine_brick") if z % 2 else QUOIN)
        for z in (10, 14, 18, 22):
            m.set(q(5), 1, z, QUOIN)
            for y_ in (2, 3):
                m.set(q(5), y_, z, OAKLOG)
        for z in range(10, 22):                                          # racks with spears and shields, benches
            if z % 3 == 0:
                m.set(q(2), 2, z, o.panel("roundel", "east" if s < 0 else "west", mat=BRONZE if z % 2 else GOLD))
            elif z % 3 == 1:
                for y_ in (1, 2, 3):
                    m.set(q(2), y_, z, o.post("up", "plain", OL + "_planks"))
            else:
                m.set(q(2), 1, z, st(CY, "west" if s < 0 else "east"))
        sconce(m, q(2), 4, 12, "east" if s < 0 else "west"); sconce(m, q(2), 4, 18, "east" if s < 0 else "west")
    # south wall and gate tower
    for x in range(1, 26):
        for y_ in range(1, 7):
            m.set(x, y_, 22, mix(STONE, x, y_, 22))
        m.set(x, 7, 22, NS + "polished_travertine"); m.set(x, 8, 22, wall(NS + "travertine_brick") if x % 2 else QUOIN)
    t0, t1, u0, u1, T = c - 3, c + 3, 19, 24, 11
    for y_ in range(1, T + 1):
        for x in range(t0, t1 + 1):
            for z in range(u0, u1 + 1):
                e = x in (t0, t1) or z in (u0, u1)
                m.set(x, y_, z, (QUOIN if x in (t0, t1) and z in (u0, u1) or y_ in (6, T) else BLUE if y_ == T - 1 else mix(STONE, x, y_, z)) if e or y_ in (6, T) else None)
    for x in (c - 1, c, c + 1):
        for z in range(u0, u1 + 1):
            for y_ in (1, 2, 3, 4):
                m.set(x, y_, z, None)
            m.set(x, 0, z, mix(PAVE, x, 0, z))
            m.set(x, 5, z, st(NS + "travertine_brick", "west" if x < c else "east", "top") if x != c else QUOIN)
    for x in (c - 2, c + 2):
        for z in range(u0 + 1, u1):
            for y_ in range(1, 6):
                m.set(x, y_, z, mix(STONE, x, y_, z))
    for x in range(t0, t1 + 1):                                          # crown
        for z in range(u0, u1 + 1):
            if x in (t0, t1) or z in (u0, u1):
                m.set(x, T + 1, z, QUOIN if (x + z) % 2 else sl(NS + "travertine_brick"))
    for x in (c - 1, c + 1):
        for z, f in ((u1, "south"), (u0, "north")):
            m.set(x, 8, z, PANE)
    m.set(c, 8, u1 + 1, o.panel("boss", "south", mat=GOLD)) if u1 + 1 < 26 else None
    for x in (c - 2, c + 2):
        put(m, x, 5, u1 + 1, MC + "red_wall_banner[facing=south]")
    m.set(c, 10, u0 + 2, None); lamp(m, c, 5, 21) if m.get(c, 5, 21) == AIR else m.set(c, 4, 21, d.lantern())
    for y_ in range(1, T + 1):                                           # ladder on the inner side of the tower
        m.set(c + 2, y_, u0 - 1, MC + "ladder[facing=north,waterlogged=false]")
    m.set(c + 2, 7, u0, None); m.set(c + 2, 8, u0, None)                 # way from the ladder into the guard room
    m.set(c + 2, T + 1, u0, None); m.set(c - 1, 7, 21, barrel()); m.set(c + 1, 7, 22, chest("north")); m.set(c, T + 1, 22, MC + "campfire[facing=south,lit=true,signal_fire=false,waterlogged=false]"); m.set(c, T + 1, 21, None)
    # drill yard: straw men, targets, altar of Ares
    for x, z in ((9, 11), (9, 14), (17, 11), (17, 14)):
        m.set(x, 1, z, fence(OL)); m.set(x, 2, z, MC + "hay_block[axis=y]"); m.set(x, 3, z, MC + "carved_pumpkin[facing=south]"); m.set(x, 2, z + 1, o.panel("roundel", "south", mat=BRONZE))
    for x in (8, 18):
        m.set(x, 1, 17, MC + "target[power=0]"); m.set(x, 2, 17, MC + "target[power=0]")
    m.set(c, 1, 11, QUARTZ); m.set(c, 2, 11, campfire()); m.set(c - 1, 1, 11, stairs("smooth_quartz", "east")); m.set(c + 1, 1, 11, stairs("smooth_quartz", "west"))
    m.set(7, 1, 9, MC + "water_cauldron[level=3]"); m.set(19, 1, 9, MC + "water_cauldron[level=3]"); m.set(19, 1, 20, MC + "hay_block[axis=x]"); m.set(7, 1, 20, log("oak", "x")); m.set(8, 1, 20, log("oak", "x"))
    ground(m, c - 1, 8, c + 1, 18, COURT); ground(m, c - 1, 25, c + 1, 25, PAVE)
    m.set(c, 0, 11, QUARTZ)
    flowers(m, [(x, 24) for x in (2, 4, 5, 7, 19, 21, 22, 24)], ("lavender", "poppy", "short_grass"))
    weather(m)
    return m, (c, 1, 25)


def tower():
    """Watch tower of squared limestone: guard room, sleeping room, on top the platform under a tiled roof with the signal fire."""
    m, c = plot(11, 12, h=26)
    STONE = [NS + "travertine_bricks", NS + "travertine_bricks", NS + "travertine", NS + "travertine_bricks", NS + "cobbled_travertine"]
    x0, x1, z0, z1 = 2, 8, 2, 8
    for x in range(1, 10):                                               # sloping foot
        for z in range(1, 10):
            if x in (1, 9) or z in (1, 9):
                f = "north" if z == 9 else "south" if z == 1 else "east" if x == 1 else "west"
                m.set(x, 1, z, st(NS + "travertine_brick", f) if not (x in (1, 9) and z in (1, 9)) else sl(NS + "travertine_brick"))
    ground(m, x0, z0, x1, z1, PAVE)
    A, B, T = 5, 9, 13                                                   # floors, platform
    for y in range(1, T):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, NS + "polished_travertine" if y in (A, B) else QUOIN if x in (x0, x1) and z in (z0, z1) else mix(STONE, x, y, z))
    for y in (A, B, T):
        m.fill(x0 + 1, y, z0 + 1, x1 - 1, y, z1 - 1, CY + "_planks")
    for x in range(x0 - 1, x1 + 2):                                      # platform on corbels, battlements
        for z in range(z0 - 1, z1 + 2):
            e = x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1)
            if e:
                f = "north" if z == z1 + 1 else "south" if z == z0 - 1 else "east" if x == x0 - 1 else "west"
                m.set(x, T - 1, z, st(NS + "travertine_brick", f, "top") if not (x in (x0 - 1, x1 + 1) and z in (z0 - 1, z1 + 1)) else sl(NS + "travertine_brick", "top"))
                m.set(x, T, z, NS + "polished_travertine"); m.set(x, T + 1, z, QUOIN); m.set(x, T + 2, z, QUOIN if (x + z) % 2 == 0 else None)
    for x in (x0 - 1, x1 + 1):
        for z in (z0 - 1, z1 + 1):
            for y in (T + 2, T + 3, T + 4):
                m.set(x, y, z, QUOIN if y == T + 2 else OAKLOG)
    for x in range(x0 - 1, x1 + 2):
        for z in (z0 - 1, z1 + 1):
            m.set(x, T + 5, z, BEAM % "x")
    for z in range(z0, z1 + 1):
        for x in (x0 - 1, x1 + 1):
            m.set(x, T + 5, z, BEAM % "z")
    r = {(x, z): min(x, 10 - x, z, 10 - z) for x in range(0, 11) for z in range(0, 11)}
    o.tiles(m, r, T + 6, flush=True); acroterion(m, 5, 5)
    doorway(m, c, 1, z1, wood=MC + "dark_oak"); m.set(c, 1, 9, None); m.set(c, 0, 9, QUOIN)
    for q in (c - 1, c + 1):
        m.set(q, 1, 9, QUOIN); m.set(q, 2, 9, URN)
    put(m, c, 4, z1 + 1, o.panel("roundel", "south", mat=BRONZE))
    for y in (A + 2, B + 2):
        for x, z, f in ((c, z1, "south"), (x0, 5, "west"), (x1, 5, "east")):
            window(m, x, y, z, f)
    for y in range(1, T + 1):                                            # ladder in the north
        m.set(c, y, z0 + 1, MC + "ladder[facing=south,waterlogged=false]")
    m.set(3, 1, 3, barrel()); m.set(7, 1, 3, MC + "smithing_table"); m.set(3, 1, 6, st(CY, "west")); m.set(3, 1, 5, st(CY, "west")); m.set(7, 1, 7, chest("west")); m.set(7, 3, 5, o.panel("roundel", "west", mat=BRONZE)); m.set(3, 3, 5, o.panel("roundel", "east", mat=GOLD)); lamp(m, 5, A - 1, 5); m.set(7, 1, 4, barrel())
    bed(m, 3, A + 1, 4, "red"); bed(m, 7, A + 1, 4, "red"); m.set(3, A + 1, 7, chest("north")); m.set(7, A + 1, 7, pot()); lamp(m, 5, B - 1, 5)
    m.set(3, B + 1, 3, MC + "cartography_table"); m.set(7, B + 1, 3, barrel()); m.set(3, B + 1, 6, MC + "fletching_table"); m.set(7, B + 1, 7, st(CY, "east")); m.set(7, B + 1, 6, sl(CY, "top")); m.set(7, B + 2, 6, CANDLE); lamp(m, 5, T - 1, 5)
    m.set(5, T + 1, 6, QUOIN); m.set(5, T + 2, 6, campfire()); m.set(2, T + 1, 2, barrel()); m.set(8, T + 1, 8, SU + "sack[open=true]")
    m.set(5, T + 1, 3, None)
    flowers(m, [(0, 2), (0, 7), (10, 3), (10, 8), (2, 10), (8, 10), (3, 0), (7, 0)])
    ground(m, 4, 10, 6, 11, PATH)
    weather(m)
    return m, (c, 1, 11)


# ================================================================== public buildings

def bath():
    """Greek bath house: two round rooms under domes with a hole for the light, hip baths all round the wall, between them the furnace;
    in front the hall with the cold pool behind a porch of columns."""
    m, c = plot(23, 22)
    WALLS = lambda x, y, z: MARBLE if y == 1 else BLUE if y == 4 else mix(CHALK, x, y, z)
    # front hall
    x0, x1, z0, z1, H = 3, 19, 10, 17, 5
    ground(m, x0, z0, x1, z1, [MARBLE, VEIN, MARBLE])
    for y in range(1, H + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, QUARTZ if x in (x0, x1) and z in (z0, z1) or y == H else WALLS(x, y, z))
    # round rooms
    R = 5
    for a in (5, 17):
        kz = 5
        for dx in range(-R, R + 1):
            for dz in range(-R, R + 1):
                q = math.hypot(dx, dz)
                x, z = a + dx, kz + dz
                if not (0 <= x < 23 and 0 <= z < 22):
                    continue
                if q <= R + 0.4:
                    if q > R - 0.6:
                        for y in range(1, 6):
                            m.set(x, y, z, QUARTZ if y == 5 else WALLS(x, y, z))
                    else:
                        for y in range(1, 6):
                            m.set(x, y, z, None)
                        ang = math.atan2(dz, dx) * 8 / math.pi
                        m.set(x, 0, z, GOLD if q < 0.6 else OCHRE if q < 1.5 else (BLUE if round(ang) % 2 else MARBLE) if q < 3.2 else MARBLE)
        for y in range(0, 5):                                            # dome
            rr = [5.4, 5.0, 4.3, 3.2, 1.9][y]; ri = [4.5, 4.0, 3.0, 1.7, 0.6][y]
            for dx in range(-R, R + 1):
                for dz in range(-R, R + 1):
                    q = math.hypot(dx, dz)
                    x, z = a + dx, kz + dz
                    if ri < q <= rr and 0 <= x < 23 and 0 <= z < 22:
                        m.set(x, 6 + y, z, mix(CLAYS, x, y, z))
        for k in range(12):                                              # hip baths round the wall
            t = 2 * math.pi * k / 12 + math.pi / 12
            x, z = a + round(3.6 * math.cos(t)), kz + round(3.6 * math.sin(t))
            if math.sin(t) > 0.7:
                continue
            f = ("west" if math.cos(t) < 0 else "east") if abs(math.cos(t)) > abs(math.sin(t)) else ("north" if math.sin(t) < 0 else "south")
            m.set(x, 1, z, MC + "water_cauldron[level=3]" if k % 2 else stairs("smooth_quartz", f))
        m.set(a, 1, kz, o.pillar("pillar_base", BRONZE)); m.set(a, 2, kz, campfire())
        for x in (a - 1, a, a + 1):                                      # way in from the hall
            for y in (1, 2, 3):
                for z in (9, 10):
                    m.set(x, y, z, None)
            for z in (9, 10):
                m.set(x, 0, z, MARBLE); m.set(x, 4, z, BLUE if x != a else GOLD)
        for s in (-2, 2):
            for y in (1, 2, 3, 4):
                m.set(a + s, y, 10, QUARTZ)
    # furnace between the round rooms
    for x in range(9, 14):
        for z in range(3, 10):
            m.set(x, 0, z, MC + "bricks") if m.get(x, 1, z) == AIR else None
    for x in (10, 11, 12):
        for y in range(1, 6):
            m.set(x, y, 3, MC + "bricks" if x != 11 or y > 2 else None)
    for x in (10, 11, 12):
        for z in range(4, 10):
            put(m, x, 5, z, MC + "bricks")
    m.set(11, 1, 5, MC + "bricks"); m.set(11, 2, 5, MC + "bricks"); m.set(10, 1, 5, MC + "furnace[facing=north,lit=true]"); m.set(12, 1, 5, MC + "furnace[facing=north,lit=true]"); m.set(11, 1, 5, MC + "blast_furnace[facing=north,lit=true]")
    m.set(10, 2, 5, MC + "bricks"); m.set(12, 2, 5, MC + "bricks")
    for x in (10, 11, 12):
        for y in (3, 4):
            m.set(x, y, 5, MC + "bricks")
    for y in range(6, 11):
        m.set(11, y, 6, MC + "bricks" if y < 10 else MC + "campfire[facing=south,lit=true,signal_fire=false,waterlogged=false]")
    ground(m, 10, 0, 12, 4, [MC + "gravel", MC + "coarse_dirt"]); m.set(10, 1, 1, log("oak", "z")); m.set(10, 1, 0, log("oak", "z")); m.set(12, 1, 1, MC + "coal_block"); m.set(10, 2, 0, sl(MC + "spruce"))
    # roof of the hall: hipped with a wide eave, ceiling
    r = {(x, z): min(x - x0 + 1, x1 + 1 - x, z1 + 1 - z, z - 9) for x in range(x0 - 1, x1 + 2) for z in range(10, z1 + 2)}
    for (x, z), v in list(r.items()):
        if z < z0 or v < 0:
            r.pop((x, z))
    o.tiles(m, r, H + 1, only_free=True, flush=True)
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            put(m, x, H + 1, z, MC + "dark_oak_planks" if (x - c) % 3 == 0 else BLUE if (x + z) % 2 else CY + "_planks")
    # cold pool
    for x in range(c - 4, c + 5):
        for z in range(12, 16):
            e = x in (c - 4, c + 4) or z in (12, 15)
            m.set(x, 0, z, BLUE if e and (x + z) % 2 else QUARTZ if e else WATER)
    for x in (c - 4, c + 4):
        for z in (12, 15):
            m.set(x, 1, z, o.pillar("pillar_base", MARBLE)); m.set(x, 2, z, o.pillar("pillar_column", MARBLE)); m.set(x, 3, z, o.pillar("pillar_column", MARBLE)); m.set(x, 4, z, o.pillar("pillar_column", MARBLE)); m.set(x, 5, z, o.pillar("pillar_capital", MARBLE))
    m.set(c, 1, 11, CHIS); m.set(c, 2, 11, STATUE.format("south"))
    for z in (12, 13, 14, 15):
        m.set(x0 + 1, 1, z, stairs("smooth_quartz", "west")); m.set(x1 - 1, 1, z, stairs("smooth_quartz", "east"))
    m.set(x0 + 1, 1, 16, URN); m.set(x1 - 1, 1, 16, chest("west")); m.set(x0 + 1, 1, 11, pot()); m.set(x1 - 1, 1, 11, pot())
    for x in (6, 16):
        m.set(x, 1, 16, st(CY, "south")); lamp(m, x, H, 14)
    lamp(m, c, H, 13)
    for x in (5, 7, 15, 17):
        for y in (2, 3):
            m.set(x, y, z1, PANE)
    for x in (x0, x1):
        for z in (13, 14):
            m.set(x, 3, z, PANE)
    # porch of four columns with a gable
    for x in range(7, 16):
        for z in (18, 19):
            m.set(x, 0, z, MARBLE if (x + z) % 2 else VEIN); m.set(x, H, z, QUARTZ if z == 19 or x in (7, 15) else MC + "dark_oak_planks")
    for x in (7, 9, 13, 15):
        column(m, x, 19, 1, H - 1, low=BLUE)
    p = {(x, z): min(x - 6, 16 - x) for x in range(6, 17) for z in range(15, 21)}
    for x in range(7, 16):
        for q in range(H + 1, H + 1 + p[(x, 19)] // 2):
            m.set(x, q, 19, BLUE if abs(x - c) < 3 else MARBLE)
    for (x, z), v in list(p.items()):
        if z < 18 and (x, z) in r and r[(x, z)] >= v:
            p.pop((x, z))
    for (x, z) in p:
        if (x, z) in r and r[(x, z)] // 2 < p[(x, z)] // 2 and "shingle" in m.get(x, H + 1 + r[(x, z)] // 2, z):
            m.set(x, H + 1 + r[(x, z)] // 2, z, None)
    slope(m, p, H + 1, "z", rake=lambda x, z: z == 20)
    m.set(c, H + 1, 20, o.panel("boss", "south", mat=GOLD)); m.set(c - 2, H + 1, 20, o.panel("roundel", "south", mat=MARBLE)); m.set(c + 2, H + 1, 20, o.panel("roundel", "south", mat=MARBLE))
    for x in (6, c, 16):
        acroterion(m, x, 20)
    doorway(m, c, 1, z1, wood=MC + "dark_oak", frame=QUARTZ)
    lamp(m, c, H, 18) if m.get(c, H, 18) == AIR else m.set(c, H - 1, 18, d.lantern())
    ground(m, 9, 20, 13, 21, PAVE)
    for x in (8, 14):
        m.set(x, 1, 18, pot())
    cypress(m, 1, 13, h=8); cypress(m, 21, 13, h=8)
    carpet_bed(m, [(x, 19) for x in (2, 3, 4, 5, 17, 18, 19, 20)] + [(1, 16), (1, 17), (21, 16), (21, 17)])
    weather(m)
    return m, (c, 1, 21)


def school():
    """Palaestra: a sand court with colonnades on all sides, in the north the class room with benches and the teacher's chair, a room for
    the lyre players and the oil room of the wrestlers; Hermes watches over it."""
    m, c = plot(23, 24)
    x0, x1, z0, z1, n1, H = 1, 21, 1, 21, 6, 5
    q0, q1, r0, r1 = 6, 16, 11, 17                                       # open sky
    ground(m, x0, z0, x1, z1, PAVE)
    for y in range(1, H + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, QUOIN if y == 1 or x in (x0, x1) and z in (z0, z1) else RED if y == H else mix(CHALK, x, y, z))
                elif z == n1 or z < n1 and x in (7, 15):
                    m.set(x, y, z, OCHRE if y == 1 else BLUE if y == H else mix(CHALK, x, y, z))
    cells = ring_roof(m, x0, z0, x1, z1, q0, r0, q1, r1, H + 1)
    for (x, z), v in cells.items():
        if v >= 2 and x0 < x < x1 and z0 < z < z1:
            if z == n1 or z < n1 and x in (7, 15):
                for q in range(H + 1, H + 1 + v // 2):
                    m.set(x, q, z, mix(CHALK, x, q, z))
            else:
                put(m, x, H + 1, z, CY + "_planks")
    # columns round the court
    for x in range(q0 - 1, q1 + 2):
        for z in range(r0 - 1, r1 + 2):
            if x in (q0 - 1, q1 + 1) or z in (r0 - 1, r1 + 1):
                m.set(x, H, z, QUARTZ if (x + z) % 2 else BLUE); m.set(x, 0, z, MARBLE)
            else:
                m.set(x, 0, z, MC + "sand" if mix([0, 1, 1, 1], x, 0, z) else MC + "packed_mud")
    for x, z in [(x, z) for x in (5, 9, 13, 17) for z in (r0 - 1, r1 + 1)] + [(x, 14) for x in (5, 17)]:
        column(m, x, z, 1, H - 1, low=RED); m.set(x, H, z, QUARTZ)
    # class room
    doorway(m, c, 1, n1, frame=QUOIN); doorway(m, 4, 1, n1, wood=CY, frame=None); doorway(m, 18, 1, n1, wood=CY, frame=None)
    for x in (9, 13):
        window(m, x, 3, n1, "south", shut=None)
    m.set(c, 1, 2, st(MC + "smooth_quartz", "north")); m.set(c + 1, 1, 2, MC + "lectern[facing=south,has_book=false,powered=false]"); m.set(c - 1, 1, 2, SU + "globe")
    for x in (8, 9, 13, 14):
        for z in (3, 4):
            m.set(x, 1, z, st(CY, "south" if z == 4 else "south"))
    for x in (8, 14):
        m.set(x, 1, 2, BOOKS); m.set(x, 2, 2, BOOKS); m.set(x, 3, 2, URN)
    for x in (9, 10, 12, 13):
        m.set(x, 3, 2, o.panel("full", "south", mat=MC + "black_concrete"))
    m.set(8, 1, 5, chest("east")); m.set(14, 1, 5, pot()); lamp(m, 9, H, 4); lamp(m, 13, H, 4)
    # music on the left, oil room on the right
    for x in (2, 3, 5):
        m.set(x, 1, 2, [0, 0, MC + "note_block[instrument=harp,note=0,powered=false]", st(CY, "north"), 0, st(CY, "north")][x])
    m.set(2, 1, 4, st(CY, "west")); m.set(6, 1, 2, URN); m.set(6, 1, 4, chest("west")); banner_(m, 4, 3, 2, "yellow", "south"); rug(m, 3, 4, 5, 4, 1, "yellow", "yellow"); lamp(m, 4, H, 4); m.set(2, 1, 5, pot())
    for x in (16, 17, 18, 19, 20):
        m.set(x, 1, 2, [pot(), URN, pot(), URN, pot()][x - 16])
    m.set(20, 1, 4, MC + "water_cauldron[level=3]"); m.set(20, 1, 5, MC + "water_cauldron[level=3]"); m.set(16, 1, 4, st(MC + "smooth_quartz", "west")); m.set(16, 1, 5, barrel()); lamp(m, 18, H, 4)
    window(m, 11, 3, z0, "north"); window(m, 4, 3, z0, "north"); window(m, 18, 3, z0, "north"); window(m, x0, 3, 4, "west", box=True); window(m, x1, 3, 4, "east", box=True)
    for z in (10, 14, 18):
        window(m, x0, 3, z, "west", shut=TEAL); window(m, x1, 3, z, "east", shut=TEAL)
    # colonnades: benches, tables with games, paintings of athletes
    for z in (9, 10, 12, 13, 15, 16):
        m.set(x0 + 1, 1, z, st(MC + "smooth_quartz", "west")); m.set(x1 - 1, 1, z, st(MC + "smooth_quartz", "east"))
    for z in (11, 14):
        m.set(x0 + 1, 1, z, pot()); m.set(x1 - 1, 1, z, URN)
    for x in (3, 19):
        lamp(m, x, H, 8); lamp(m, x, H, 14); lamp(m, x, H, 19)
    lamp(m, c, H, 8)
    for x in (4, 5, 6, 16, 17, 18):
        m.set(x, 2, z1 - 1, o.panel("roundel", "north", mat=BRONZE if x % 2 else GOLD)) if x in (4, 6, 16, 18) else None
    m.set(3, 1, 20, SU + "checker_block"); m.set(2, 1, 20, st(CY, "west")); m.set(4, 1, 20, st(CY, "east"))
    m.set(19, 1, 20, sl(CY, "top")); m.set(19, 2, 20, SU + "book_pile[books=3,waterlogged=false]"); m.set(20, 1, 20, st(CY, "east"))
    # court: Hermes, jumping weights, discus, ring for the wrestlers
    m.set(c, 1, r0, CHIS); m.set(c, 2, r0, QUARTZ); m.set(c, 3, r0, STATUE.format("south"))
    for x in range(c - 2, c + 3):
        for z in range(13, 17):
            if x in (c - 2, c + 2) or z in (13, 16):
                m.set(x, 0, z, MC + "smooth_sandstone")
    m.set(q0 + 1, 1, r0 + 1, MC + "target[power=0]"); m.set(q1 - 1, 1, r0 + 1, SACK); m.set(q1 - 1, 1, r1 - 1, sl(MC + "smooth_stone")); m.set(q0 + 1, 1, r1 - 1, MC + "water_cauldron[level=3]")
    # entrance with a small porch
    for x in (c - 1, c, c + 1):
        for y in (1, 2, 3):
            m.set(x, y, z1, None)
        m.set(x, 4, z1, GOLD if x == c else QUARTZ); m.set(x, 0, z1, MARBLE); m.set(x, 0, 22, MARBLE); m.set(x, 0, 23, mix(PAVE, x, 0, 23))
    for x in (c - 2, c + 2):
        for y in (1, 2, 3, 4):
            m.set(x, y, z1, QUARTZ if y in (1, 4) else MC + "quartz_pillar[axis=y]")
        m.set(x, 1, 22, CHIS); m.set(x, 2, 22, URN)
    put(m, c, 5, 22, None)
    rafters(m, [(0, z) for z in range(z0, z1 + 1)], H, "west"); rafters(m, [(22, z) for z in range(z0, z1 + 1)], H, "east"); rafters(m, [(x, 22) for x in range(x0, x1 + 1) if abs(x - c) > 2], H, "south"); rafters(m, [(x, 0) for x in range(x0, x1 + 1)], H, "north")
    flowers(m, [(x, z) for x in (1, 2, 3, 5, 6, 16, 17, 19, 20, 21) for z in (23,)], ("lavender", "poppy", "allium", NS + "blue_iris"))
    weather(m)
    return m, (c, 1, 23)


def asklepieion():
    """Sanctuary of Asklepios: the god of healing in his small temple, the hall where the sick sleep and wait for his dream, the sacred
    spring and beds of healing herbs; the snake winds up its golden staff by the way."""
    m, c = plot(25, 25)
    ground(m, 1, 2, 23, 22, COURT)
    # ---- temple: four columns in front, on three steps
    a0, a1, b0, b1, F, P = c - 3, c + 3, 2, 10, 2, 8
    crepis(m, a0, b0, a1, b1 + 2, F)
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 3):
            m.set(x, F, z, MARBLE if (x + z) % 2 else VEIN) if a0 < x < a1 and b0 < z < b1 + 2 else None
    for y in range(F + 1, P):
        for x in range(a0, a1 + 1):
            for z in range(b0, 9):
                if x in (a0, a1) or z in (b0, 8):
                    m.set(x, y, z, QUARTZ if x in (a0, a1) and z in (b0, 8) else MARBLE if y == F + 1 else BLUE if y == P - 1 else mix(CHALK, x, y, z))
    for x in range(a0, a1 + 1):
        for z in range(b0, 12):
            m.set(x, P, z, QUARTZ if x in (a0, a1) or z in (b0, 11) else MC + "dark_oak_planks" if (x - c) % 3 == 0 else BLUE)
    for x in (a0, a0 + 2, a1 - 2, a1):
        column(m, x, 11, F + 1, P - 1)
    r = {(x, z): min(x - a0 + 1, a1 + 1 - x) for x in range(a0 - 1, a1 + 2) for z in range(b0 - 1, 13)}
    doric_frieze(m, a0, b0, a1, 11, P + 1, step=2)
    for z in (b0, 11):
        for x in range(a0, a1 + 1):
            for q in range(P + 2, P + 2 + r[(x, z)] // 2):
                m.set(x, q, z, BLUE if abs(x - c) < 2 else MARBLE)
    slope(m, r, P + 2, "z", rake=lambda x, z: z in (b0 - 1, 12))
    m.set(c, P + 2, 12, o.panel("boss", "south", mat=GOLD))
    for x in (a0 - 1, c, a1 + 1):
        acroterion(m, x, 12)
    for x in (c - 1, c, c + 1):
        for y in (F + 1, F + 2, F + 3):
            m.set(x, y, 8, None)
        m.set(x, F + 4, 8, GOLD if x == c else QUARTZ)
    m.set(c, F + 1, 4, CHIS); m.set(c, F + 2, 4, o.pillar("pillar_base", GOLD)); m.set(c, F + 3, 4, o.pillar("pillar_column", MARBLE)); m.set(c, F + 4, 4, STATUE.format("south"))
    m.set(c + 1, F + 1, 4, o.post("up", "turned", GOLD)); m.set(c + 1, F + 2, 4, o.post("up", "turned", GOLD)); m.set(c - 1, F + 1, 4, CHIS); m.set(c - 1, F + 2, 4, CANDLE)
    for x in (a0 + 1, a1 - 1):
        m.set(x, F + 1, 3, URN); m.set(x, F + 1, 7, pot()); sconce(m, x, F + 3, 5, "east" if x < c else "west")
    lamp(m, c, P - 1, 6)
    # ---- west: sleeping hall, open to the court behind columns
    H = 4
    for z in range(2, 20):
        for y in range(1, H + 1):
            m.set(1, y, z, QUOIN if y == 1 else RED if y == H else mix(CHALK, 1, y, z))
        for x in range(2, 6):
            m.set(x, 0, z, mix(PAVE, x, 0, z))
        m.set(5, H, z, BEAM % "z")
    for z in (2, 19):
        for x in range(1, 6):
            for y in range(1, H + 1):
                m.set(x, y, z, QUOIN if y == 1 or x == 5 else mix(CHALK, x, y, z))
    west = {(x, z): min(x, 7 - x) for x in range(0, 8) for z in range(1, 21)}
    for z in (2, 19):
        for x in range(1, 6):
            for q in range(H + 1, H + 1 + west[(x, z)] // 2):
                m.set(x, q, z, mix(CHALK, x, q, z))
        m.set(6, H, z, None)
    slope(m, west, H + 1, "z")
    for z in (6, 10, 14):
        column(m, 5, z, 1, H - 1, low=RED)
        for x in (2, 3, 4):
            m.set(x, H, z, BEAM % "x")
    for i, z in enumerate((3, 5, 8, 11, 13, 16)):
        bed(m, 2, 1, z, "white" if i % 2 else "light_blue", facing="west")
        put(m, 2, 1, z + 1, [chest("east"), URN, sl(CY, "top"), pot(), sl(CY, "top"), chest("east")][i]) if z + 1 not in (5, 8, 11, 13, 16) else None
        put(m, 2, 2, z + 1, CANDLE) if i in (2, 4) else None
    for z in (4, 8, 12, 16):
        lamp(m, 3, H, z); window(m, 1, 2, z, "west", shut=TEAL)
    rafters(m, [(0, z) for z in range(2, 20)], H, "west")
    # ---- east: the doctor's room with shelves of remedies
    e0, e1, f0, f1 = 18, 23, 2, 9
    ground(m, e0, f0, e1, f1, PAVE)
    plaster(m, e0, f0, e1, f1, 1, H, band=RED)
    er = {(x, z): min(z - f0 + 1, f1 + 1 - z) for x in range(e0 - 1, e1 + 2) for z in range(f0 - 1, f1 + 2)}
    gable_ends(m, er, H + 1, [(x, z) for x in (e0, e1) for z in range(f0, f1 + 1)])
    slope(m, er, H + 1, "x")
    for x in range(e0 + 1, e1):
        for z in range(f0 + 1, f1):
            put(m, x, H + 1, z, CY + "_planks")
    doorway(m, 21, 1, f1); window(m, 19, 2, f1, "south", box=True); window(m, e1, 2, 5, "east", box=True); window(m, 21, 2, f0, "north"); window(m, e0, 2, 6, "west")
    for x in (19, 20, 22):
        m.set(x, 1, 3, [MC + "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=false]", 0, 0, barrel()][x - 19] or BOOKS); shelf(m, x, 3, 3, "south")
    m.set(21, 1, 3, sl(CY, "top")); m.set(21, 2, 3, MC + "potted_dandelion"); bed(m, 19, 1, 6, "white"); m.set(22, 1, 5, sl(CY, "top")); m.set(22, 2, 5, CANDLE); m.set(22, 1, 6, st(CY, "east")); m.set(22, 1, 8, chest("west")); m.set(19, 1, 8, pot()); lamp(m, 21, H, 6)
    # ---- spring and herbs
    for x in range(19, 23):
        for z in range(12, 16):
            e = x in (19, 22) or z in (12, 15)
            m.set(x, 0, z, QUARTZ if e else WATER)
            m.set(x, 1, z, (sl(MC + "smooth_quartz") if x != 19 or z in (12, 15) else None) if e else None)
    m.set(22, 1, 13, QUARTZ); m.set(22, 2, 13, CHIS); m.set(22, 3, 13, URN); m.set(21, 2, 13, None); m.set(20, 1, 14, MC + "lily_pad")
    HERBS = [NS + "lavender|2", MC + "oxeye_daisy", MC + "allium", MC + "poppy", NS + "blue_iris", MC + "lily_of_the_valley", MC + "fern", MC + "azure_bluet"]
    for a, b in ((8, 15), (8, 19), (14, 19), (19, 18)):
        for x in range(a, a + 3):
            for z in range(b, b + 2):
                h = HERBS[(x + 3 * z + a) % 8]
                m.set(x, 0, z, GRASS)
                if h.endswith("|2"):
                    m.set(x, 1, z, h[:-2] + "[half=lower]"); m.set(x, 2, z, h[:-2] + "[half=upper]")
                else:
                    m.set(x, 1, z, h)
    # golden staff with the snake
    sx, sz = 15, 16
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(sx + dx, 1, sz + dz, slab("smooth_quartz") if dx or dz else QUARTZ)
    for y in range(2, 7):
        m.set(sx, y, sz, o.post("up", "plain", GOLD))
    for y, (dx, dz) in zip(range(2, 6), ((1, 0), (0, 1), (-1, 0), (0, -1))):
        f = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}[(dx, dz)]
        m.set(sx + dx, y, sz + dz, o.panel("boss", f, mat=MC + "emerald_block"))
    ground(m, c - 1, 13, c + 1, 24, PAVE)
    m.set(c, 1, 15, None)
    for x, z in ((9, 13), (15, 13)):
        m.set(x, 1, z, QUARTZ); m.set(x, 2, z, campfire())
    # ---- wall and gate
    yard_wall(m, [(1, 20, 1, 23), (1, 23, 23, 23), (23, 10, 23, 23)], h=1)
    court_gate(m, c, 23)
    cypress(m, 3, 21, h=8)
    cypress(m, 21, 21, h=8)
    weather(m)
    return m, (c, 1, 24)


def cemetery():
    """Graves along a street, as in the Kerameikos: reliefs in small temple fronts, tall marble jars, a chest of stone, a round mound;
    cypresses, candles and flowers of those who remember."""
    m, c = plot(21, 22)
    ground(m, c - 1, 1, c + 1, 21, [MC + "gravel", MC + "dirt_path", NS + "cobbled_travertine", MC + "gravel"])
    def stele(x, z, f, h=3, relief="roundel", mat=MARBLE):
        dx, dz = STEP[f]
        m.set(x, 0, z, QUARTZ)
        for y in range(1, h + 1):
            m.set(x, y, z, MC + "quartz_pillar[axis=y]" if y < h else MARBLE)
        m.set(x, h + 1, z, o.post("up", "pinched", MARBLE))
        put(m, x + dx, 2, z + dz, o.panel(relief, f, mat=mat)); put(m, x + dx, 1, z + dz, MC + "white_candle[candles=2,lit=true,waterlogged=false]")
    def naiskos(x, z, f):
        """Small temple front with the dead person in it, 3 wide."""
        sx, sz = (1, 0) if f in ("south", "north") else (0, 1)
        dx, dz = STEP[f]
        for s in (-1, 0, 1):
            px, pz = x + s * sx, z + s * sz
            m.set(px, 1, pz, QUARTZ); m.set(px - dx, 1, pz - dz, QUARTZ)
            for y in (2, 3, 4):
                m.set(px - dx, y, pz - dz, BLUE if s == 0 else MARBLE)
                if s:
                    m.set(px, y, pz, o.pillar("pillar_base" if y == 2 else "pillar_capital" if y == 4 else "pillar_column", MARBLE))
            m.set(px, 5, pz, RED if s == 0 else QUARTZ); m.set(px - dx, 5, pz - dz, QUARTZ)
            t = st(MC + "smooth_quartz", {"south": ("east", "west"), "north": ("east", "west"), "east": ("south", "north"), "west": ("south", "north")}[f][0 if s < 0 else 1]) if s else MARBLE
            m.set(px, 6, pz, t); m.set(px - dx, 6, pz - dz, t)
        m.set(x, 2, z, STATUE.format(f)); m.set(x, 7, z, o.post("up", "pinched", GOLD))
        put(m, x + dx, 1, z + dz, MC + "white_candle[candles=3,lit=true,waterlogged=false]")
    def lekythos(x, z):
        m.set(x, 1, z, CHIS); m.set(x, 2, z, o.pillar("pillar_column", MARBLE)); m.set(x, 3, z, URN)
    naiskos(5, 16, "east"); naiskos(15, 12, "west"); naiskos(5, 6, "east")
    for x, z, f, h, t, mt in ((6, 19, "east", 2, "roundel", GOLD), (6, 13, "east", 3, "boss", MARBLE), (6, 11, "east", 2, "roundel", MARBLE), (14, 18, "west", 3, "roundel", MARBLE), (14, 16, "west", 2, "boss", GOLD), (6, 9, "east", 2, "roundel", MARBLE), (14, 8, "west", 3, "roundel", GOLD), (6, 3, "east", 3, "roundel", MARBLE)):
        stele(x, z, f, h, t, mt)
    for x, z in ((7, 18), (13, 14), (7, 8), (13, 10)):
        lekythos(x, z)
    # sarcophagus
    for x in (15, 16, 17):
        for z in (4, 5):
            m.set(x, 0, z, QUARTZ); m.set(x, 1, z, MARBLE); m.set(x, 2, z, st(MC + "smooth_quartz", "south" if z == 4 else "north"))
    for x in (15, 17):
        m.set(x, 1, 6, o.panel("roundel", "south", mat=GOLD))
    m.set(16, 1, 6, MC + "white_candle[candles=4,lit=true,waterlogged=false]")
    # mound with a marble jar
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            q = math.hypot(dx, dz)
            if q <= 2.3:
                m.set(3 + dx, 1, 11 + dz, GRASS if q < 2 else sl(NS + "cobbled_travertine")) if 0 < 3 + dx else None
            if q <= 1:
                m.set(3 + dx, 2, 11 + dz, GRASS if q == 0 else None)
    m.set(3, 3, 11, CHIS); m.set(3, 4, 11, URN)
    # altar at the end of the way, bench
    for x in (c - 1, c, c + 1):
        m.set(x, 1, 2, QUARTZ if x == c else stairs("smooth_quartz", "east" if x < c else "west"))
    m.set(c, 2, 2, campfire())
    for x in (17, 18):
        m.set(x, 1, 9, stairs("smooth_quartz", "south"))
    for x, z in ((2, 3), (2, 18), (18, 19), (18, 13), (18, 2), (2, 7)):
        cypress(m, x, z, h=8)
    yard_wall(m, [(0, 0, 0, 20), (0, 0, 20, 0), (20, 0, 20, 20), (0, 20, 20, 20)], h=1)
    court_gate(m, c, 20)
    flowers(m, [(4, 4), (4, 9), (8, 12), (8, 4), (12, 5), (12, 7), (12, 17), (16, 15), (17, 16), (4, 14), (8, 16), (16, 8), (12, 12), (3, 15), (17, 11)], ("poppy", "white_tulip", "oxeye_daisy", "lily_of_the_valley", "allium"))
    weather(m)
    return m, (c, 1, 21)


# ================================================================== gardens, square

def vineyard():
    """Vines on trellises, a hut for the baskets, the treading vat."""
    m, c = plot(15, 15, h=12)
    for z in (2, 5, 8, 11):
        for x in range(1, 14):
            if abs(x - c) < 1 or z == 11 and x > 9:
                continue
            m.set(x, 0, z, MC + "rooted_dirt")
            if x % 3 == 1:
                for y in (1, 2):
                    m.set(x, y, z, fence(OL))
            else:
                m.set(x, 1, z, OAK if mix([0, 1, 1], x, 1, z) else fence(OL)); m.set(x, 2, z, OAK)
            if mix([0, 1], x, 3, z):
                m.set(x, 3, z, OAK)
    ground(m, c, 0, c, 14, [MC + "dirt_path", MC + "coarse_dirt"])
    for x in range(10, 14):                                              # vat for treading the grapes
        for z in range(11, 14):
            e = x in (10, 13) or z in (11, 13)
            m.set(x, 0, z, QUOIN); m.set(x, 1, z, st(NS + "travertine_brick", "south" if z == 11 else "north") if e and z in (11, 13) and x not in (10, 13) else QUOIN if e else MC + "purple_wool")
    m.set(9, 1, 13, pot()); m.set(9, 1, 12, URN); m.set(9, 1, 11, SU + "sack[open=true]")
    m.set(2, 1, 13, MC + "composter[level=6]"); m.set(4, 1, 13, barrel()); m.set(3, 1, 13, MC + "composter[level=4]")
    weather(m)
    return m, (c, 1, 14)


def olive_garden():
    """Four old olive trees round a stone table, bee skeps, lavender."""
    m, c = plot(13, 13, h=12)
    for x, z in ((3, 3), (9, 3), (3, 9), (9, 9)):
        olive(m, x, z, h=2)
    ground(m, c - 1, 5, c + 1, 12, PATH); ground(m, c - 1, 5, c + 1, 7, COURT)
    m.set(c, 1, 6, sl(NS + "travertine_brick", "top")); m.set(c, 2, 6, URN); m.set(c - 1, 1, 6, st(NS + "travertine_brick", "west")); m.set(c + 1, 1, 6, st(NS + "travertine_brick", "east"))
    for x in (4, 5, 7, 8):
        m.set(x, 1, 1, QUOIN if x in (4, 8) else MC + "beehive[facing=south,honey_level=5]"); m.set(x, 2, 1, sl(NS + "travertine_brick") if x in (4, 8) else sl(CY))
    m.set(5, 0, 1, QUOIN); m.set(7, 0, 1, QUOIN); m.set(6, 1, 1, URN)
    flowers(m, [(x, z) for x, z in ((1, 6), (2, 6), (10, 6), (11, 6), (1, 5), (11, 5), (1, 7), (11, 7), (3, 11), (9, 11), (6, 3), (5, 3), (7, 3))], ("lavender", "lavender", "allium", "oxeye_daisy"))
    m.set(4, 1, 11, MC + "composter[level=5]"); m.set(11, 1, 11, SU + "sack[open=true]")
    return m, (c, 1, 12)


def well_yard():
    """The well of a quarter with a trough and a bench under a small vine."""
    m, c = plot(7, 7, h=10)
    ground(m, 1, 1, 5, 6, COURT)
    well(m, c, 2)
    m.set(1, 1, 5, MC + "water_cauldron[level=3]"); m.set(1, 1, 4, pot()); m.set(5, 1, 4, st(NS + "travertine_brick", "east")); m.set(5, 1, 5, st(NS + "travertine_brick", "east"))
    flowers(m, [(0, 1), (0, 3), (6, 2), (6, 6), (0, 6), (6, 0)], ("lavender", "poppy", "allium"))
    return m, (c, 1, 6)


def herb_garden():
    """Vegetables and herbs behind a low wall, a bee hive, a barrel for the rain."""
    m, c = plot(7, 7, h=8)
    yard_wall(m, [(0, 0, 0, 6), (0, 0, 6, 0), (6, 0, 6, 6), (0, 6, 6, 6)], h=1)
    for x in range(c - 1, c + 2):
        for y in (1, 2):
            m.set(x, y, 6, None)
    ground(m, c, 1, c, 6, PATH)
    crops = ["carrots[age=7]", "beetroots[age=3]", "potatoes[age=7]", "wheat[age=7]", "carrots[age=4]"]
    for x in (1, 2, 4, 5):
        for z in range(1, 6):
            if (x, z) in ((1, 1), (5, 1), (5, 5)):
                continue
            m.set(x, 0, z, SOIL); m.set(x, 1, z, MC + crops[(x * 2 + z // 2) % 5])
    m.set(1, 1, 1, MC + "beehive[facing=south,honey_level=5]"); m.set(5, 1, 1, MC + "water_cauldron[level=3]"); m.set(5, 1, 5, MC + "composter[level=5]"); m.set(2, 0, 3, WATER); m.set(2, 1, 3, None); m.set(4, 0, 3, WATER); m.set(4, 1, 3, None)
    weather(m)
    return m, (c, 1, 6)


def agora_fountain():
    """Fountain of the village square: stone basin with a pillar, a nymph with her jar, water from four bronze heads."""
    m, c = plot(9, 9, h=12)
    for x in range(9):
        for z in range(9):
            e = max(abs(x - c), abs(z - c)); q = math.hypot(x - c, z - c)
            m.set(x, 0, z, NS + "polished_travertine" if e == 4 else mix(PAVE, x, 0, z))
            if q <= 3.3:
                m.set(x, 0, z, QUOIN)
                if q > 2.3:
                    m.set(x, 1, z, NS + "polished_travertine" if abs(x - c) == abs(z - c) else QUOIN)
                else:
                    m.set(x, 1, z, WATER)
    m.set(c, 1, c, QUARTZ); m.set(c, 2, c, CHIS); m.set(c, 3, c, QUARTZ); m.set(c, 4, c, STATUE.format("south"))
    for dx, dz, f in ((1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
        m.set(c + dx, 2, c + dz, o.panel("boss", f, mat=GOLD))
    m.set(c - 1, 1, c + 1, WATER)
    for x, z in ((0, 0), (8, 0), (0, 8), (8, 8)):
        m.set(x, 1, z, pot() if x == z else URN)
    return m, (c, 1, 8)


def stall(kind):
    """Market stall, 7 x 5: four posts, a sail in two colours, the counter to the south."""
    colours = {"fish": ("blue", "white"), "cloth": ("purple", "white"), "pots": ("orange", "white"), "food": ("red", "white")}[kind]
    m = Model(7, 8, 5)
    c = 3
    ground(m, 0, 0, 6, 4, PAVE)
    for x in (1, 5):
        for z in (0, 3):
            for y in (1, 2, 3):
                m.set(x, y, z, fence(CY))
    for x in range(0, 7):
        for z in range(0, 5):
            y = 4 if z < 3 else 3
            m.set(x, y, z, f"{MC}{colours[x % 2]}_wool" if z < 3 else SU + f"awning_{colours[x % 2]}[bottom={'false' if z == 3 else 'true'},facing=south,slanted=true]" if z == 3 else None)
    for x in range(1, 6):
        put(m, x, 1, 3, sl(CY, "top")) if x not in (1, 5) else None
    goods = {"fish": ([SU + "sack[open=true]", MC + "dried_kelp_block", JAR], [barrel("south"), MC + "water_cauldron[level=3]", MC + "composter[level=5]"]),
             "cloth": ([MC + "purple_carpet", MC + "light_blue_carpet", MC + "yellow_carpet"], [MC + "purple_wool", MC + "loom[facing=south]", MC + "white_wool"]),
             "pots": ([URN, pot(), URN], [pot(), pot(), URN]),
             "food": ([MC + "cake[bites=0]", MC + "honeycomb_block", MC + "melon"], [SACK, MC + "hay_block[axis=y]", barrel()])}[kind]
    for i, x in enumerate((2, 3, 4)):
        m.set(x, 2, 3, goods[0][i]); m.set(x, 1, 0, goods[1][i])
    m.set(2, 2, 0, goods[1][2]) if kind != "food" else m.set(2, 2, 0, SACK)
    m.set(0, 1, 3, [pot(), URN][len(kind) % 2]); m.set(6, 1, 1, barrel()); m.set(0, 1, 1, SACK)
    m.set(3, 3, 1, MC + "lantern[hanging=true,waterlogged=false]")
    return m, (c, 1, 4)


PIECES = {"pottery": pottery, "mason": mason, "oil_press": oil_press, "tavern": tavern, "barracks": barracks, "tower": tower, "bath": bath, "school": school,
          "asklepieion": asklepieion, "cemetery": cemetery, "vineyard": vineyard, "olive_garden": olive_garden, "well_yard": well_yard, "herb_garden": herb_garden,
          "agora_fountain": agora_fountain,
          **{"stall_" + k: (lambda k=k: stall(k)) for k in ("fish", "cloth", "pots", "food")}}


if __name__ == "__main__":
    want = [a for a in sys.argv[1:] if not a.startswith("-")]
    write({k: f for k, f in PIECES.items() if not want or any(w in k for w in want)}, "greece")
