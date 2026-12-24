"""Workshops of the Carthaginians, Egyptians and Illyrians: potter, glassblower and shipwright; coppersmith, papyrus maker and
linen weaver; smith, shepherds with their dairy, and the brewers of sabaia (the barley beer Ammianus mocks the Illyrians for).

    python3 tools/roma/peoples_workshops.py [part of a name ...]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import peoples_aegyptus as eg
import peoples_illyria as il
import peoples_punica as pu
from peoples_orient import *

LAMP = d.lantern()
SACK, URN = SU + "sack[open=false]", SU + "urn"


def base(WX, H, WZ, yard, z0=0):
    m = Model(WX, H, WZ)
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    path(m, 1, z0, WX - 2, WZ - 1, yard)
    return m, WX // 2


def kiln(m, cx, cz, R, H, skin, mouth="south", smoke=True):
    """Beehive kiln: a dome of clay with a fire hole, glowing inside, smoke from the vent."""
    for x in range(cx - R, cx + R + 1):
        for z in range(cz - R, cz + R + 1):
            for y in range(0, H + 1):
                r = R + 0.35 if y < 2 else (R + 0.35) * math.sqrt(max(0.0, 1 - ((y - 1) / H) ** 2))
                dist = math.hypot(x - cx, z - cz)
                if dist <= r:
                    m.set(x, y, z, mix(skin, x, y, z) if dist > r - 1.05 or y == 0 else None)
    dx, dz = STEP[mouth]
    fx, fz = cx + dx * R, cz + dz * R
    m.set(fx, 1, fz, MC + f"furnace[facing={mouth},lit=true]")
    m.set(fx, 2, fz, st(MC + "mud_brick", OPP[mouth]))
    top = max(y for y in range(0, H + 2) if m.get(cx, y, cz) != AIR)
    if smoke:
        m.set(cx, top, cz, campfire()); m.set(cx, top - 1, cz, MC + "mud_bricks")


def pillars(m, cells, y0, y1, shaft, foot, head):
    for x, z in cells:
        for y in range(y0, y1 + 1):
            m.set(x, y, z, foot if y == y0 else head if y == y1 else shaft)


def goods(m, cells, what, y=1):
    for i, (x, z) in enumerate(cells):
        put(m, x, y, z, what[i % len(what)])


def bench(m, x0, x1, z, y, wood, things):
    """Work bench along x with things on it."""
    for i, x in enumerate(range(x0, x1 + 1)):
        put(m, x, y, z, tr(wood, "south", "top") if x not in (x0, x1) else sl(wood, "top"))
        s = things[i % len(things)]
        if s:
            put(m, x, y + 1, z, s)


# ---------------------------------------------------------------------------------------------------- Carthage

def potter():
    """Kerkouane's potters: a throwing room, a drying loft under a sail, the kiln, rows of amphorae for the ships."""
    P, WX, WZ = pu.P, 19, 17
    m, c = base(WX, 14, WZ, pu.YARD, 7)
    top = cube(m, P, 1, 1, 11, 7, 1, 4)
    pu.gateway(m, 6, 7)
    pu.window(m, 3, 2, 7, "south", CEDAR, box=True); pu.window(m, 9, 2, 7, "south", CEDAR, box=True)
    slit(m, 1, 3, 4); slit(m, 4, 3, 1); slit(m, 8, 3, 1)
    for x in (3, 9):                                                        # two wheels: a turning stone with a lump of clay
        m.set(x, 1, 4, MC + "smooth_stone_slab[type=bottom,waterlogged=false]" if x == 3 else MC + "grindstone[face=floor,facing=north]")
        sit(m, x, 1, 5, "north", CEDAR)
    m.set(2, 1, 4, MC + "clay"); m.set(10, 1, 4, MC + "clay"); m.set(10, 1, 5, MC + "water_cauldron[level=3]"); m.set(2, 1, 5, MC + "water_cauldron[level=2]")
    for y in (1, 3):                                                        # shelves full of jars along the back wall
        for x in range(2, 11):
            put(m, x, y, 2, tr(CEDAR, "north", "top"))
            if y == 1:
                put(m, x, 2, 2, [pot(), URN, pot(), MC + "flower_pot"][x % 4])
    m.set(6, 4, 4, LAMP)
    ladder(m, 10, 6, 1, top - 1, "north"); hatch(m, 10, top - 1, 6, CEDAR, "north")
    parapet(m, P, 1, 1, 11, 7, top); pu.band(m, 1, 1, 11, 7, 1)
    canopy(m, 2, 2, 7, 5, top, ["orange", "white"], CEDAR)
    goods(m, [(3, 3), (4, 3), (5, 3), (6, 3), (3, 4), (5, 4), (6, 4)], [MC + "flower_pot", pot(), URN], top)
    # open drying hall beside the house
    for x in (12, 17):
        for z in (2, 7):
            for y in (1, 2, 3):
                m.set(x, y, z, pu.CUT if y == 1 else pu.SMOOTH)
    for x in range(12, 18):
        for z in range(1, 8):
            m.set(x, 0, z, mix(pu.PAVE, x, 0, z)); m.set(x, 4, z, f"{CEDAR}_log[axis=x]" if z in (2, 7) else sl(CEDAR, "top"))
    for x in range(12, 18):
        for y in (1, 2, 3):
            m.set(x, y, 1, mix(pu.SAND if y == 1 else pu.LIME, x, y, 1))
    for x in range(13, 17):
        for y in (1, 2):
            put(m, x, y, 2, pot() if (x + y) % 2 else URN)
    bench(m, 13, 16, 5, 1, CEDAR, [MC + "flower_pot", pot(), URN, MC + "potted_dead_bush"])
    m.set(14, 3, 4, LAMP)
    # kiln, clay pit, amphorae ready for the harbour
    kiln(m, 14, 12, 2, 4, [MC + "packed_mud", MC + "packed_mud", MC + "mud_bricks"])
    for x in range(1, 6):
        for z in range(10, 14):
            e = x in (1, 5) or z in (10, 13)
            m.set(x, 0, z, MC + "coarse_dirt" if e else MC + "clay" if (x + z) % 3 else MC + "mud")
    m.set(3, 0, 12, MC + "water[level=0]"); m.set(4, 1, 13, SACK); m.set(2, 1, 13, MC + "clay"); m.set(1, 1, 12, MC + "clay")
    goods(m, [(11, 10), (11, 11), (11, 12), (17, 10), (17, 11), (17, 13), (17, 14), (16, 15), (15, 15)], [URN, pot()])
    goods(m, [(17, 10), (17, 11)], [MC + "flower_pot"], 2)
    goods(m, [(16, 9), (17, 9)], [log("acacia", "x"), log("acacia", "x")])
    palm(m, 2, 15, h=6)
    return m, (c, 1, WZ - 2)


def glassblower():
    """Glass of the coast: sand and soda, a furnace that never goes out, beads and flasks in every colour in the window."""
    P, WX, WZ = pu.P, 19, 17
    m, c = base(WX, 15, WZ, pu.YARD, 8)
    top = cube(m, P, 1, 1, 17, 8, 1, 5)
    for x in range(1, 9):                                                   # the hall is open to the yard: heat has to get out
        for z in range(2, 8):
            m.set(x, 0, z, mix(pu.PAVE, x, 0, z)) if x > 1 else None
    for y in range(1, 5):
        for z in range(2, 8):
            m.set(9, y, z, mix(pu.LIME, 9, y, z))
    for x in range(2, 9):
        for y in range(1, 5):
            m.set(x, y, 8, None)
    for x in (2, 5, 8):
        for y in range(1, 5):
            m.set(x, y, 8, pu.CUT if y in (1, 4) else pu.SMOOTH)
    door(m, 9, 1, 5, "acacia", facing="east")
    pu.gateway(m, 13, 8)
    for x in (10, 11, 15, 16):                                              # the window everybody stops at
        for y in (2, 3):
            m.set(x, y, 8, MC + ["purple", "light_blue", "yellow", "magenta", "orange", "lime", "blue", "red"][(x + 3 * y) % 8] + "_stained_glass")
        put(m, x, 1, 9, sl(pu.SMOOTH, "top"))
        put(m, x, 2, 9, [URN, MC + "purple_candle[candles=3,lit=false,waterlogged=false]", MC + "light_blue_candle[candles=2,lit=false,waterlogged=false]", MC + "flower_pot"][x % 4])
    # the great furnace: three mouths round a glowing core
    for x in range(3, 8):
        for z in range(2, 5):
            for y in range(1, 4):
                m.set(x, y, z, mix([MC + "mud_bricks", MC + "bricks", MC + "packed_mud"], x, y, z))
    for x in (4, 6):
        m.set(x, 1, 4, MC + "furnace[facing=south,lit=true]"); m.set(x, 2, 4, MC + "orange_stained_glass"); m.set(x, 2, 3, MC + "shroomlight")
    m.set(5, 1, 4, MC + "blast_furnace[facing=south,lit=true]"); m.set(5, 2, 4, MC + "chiseled_sandstone")
    for y in range(4, top + 2):
        m.set(5, y, 3, MC + "bricks")
    m.set(5, top + 2, 3, campfire())
    for x, f in ((3, "east"), (7, "west")):
        m.set(x, 3, 4, st(MC + "mud_brick", f)); m.set(x, 3, 2, MC + "mud_bricks")
    m.set(2, 1, 2, SACK); m.set(2, 1, 3, MC + "sand"); m.set(2, 2, 3, None); m.set(8, 1, 2, MC + "water_cauldron[level=3]"); m.set(8, 1, 3, barrel())
    m.set(3, 1, 7, MC + "anvil[facing=east]"); m.set(7, 1, 7, sl(CEDAR, "top")); m.set(7, 2, 7, MC + "cyan_candle[candles=4,lit=false,waterlogged=false]")
    m.set(3, 4, 6, LAMP); m.set(7, 4, 6, LAMP)
    # shop and living room
    pu.room(m, 10, 2, 16, 7, 1, 2)
    for x in range(14, 17):
        put(m, x, 1, 5, tr(CEDAR, "north", "top")); put(m, x, 2, 5, MC + ["magenta", "yellow", "lime"][x - 14] + "_candle[candles=3,lit=false,waterlogged=false]")
    m.set(13, 5, 4, None); m.set(13, 4, 4, LAMP)
    for x in range(11, 16):
        put(m, x, 5, 4, f"{CEDAR}_log[axis=x]")
    slit(m, 17, 3, 4); slit(m, 1, 3, 5); slit(m, 13, 3, 1)
    parapet(m, P, 1, 1, 17, 8, top); pu.band(m, 1, 1, 17, 8, 1); pu.band(m, 1, 1, 17, 8, 5, pu.PURPLE)
    ladder(m, 16, 7, 1, top - 1, "north"); hatch(m, 16, top - 1, 7, CEDAR, "north"); put(m, 16, 1, 6, None)
    canopy(m, 10, 2, 15, 5, top, ["light_blue", "white"], CEDAR)
    goods(m, [(11, 3), (12, 3), (14, 4)], [SU + "sack[open=false]", barrel(), chest()], top)
    # sand from the beach, broken glass to melt again, wood
    for x in range(1, 6):
        for z in range(11, 15):
            r = math.hypot(x - 3, z - 12.5)
            m.set(x, 0, z, MC + "sand")
            if r < 1.9:
                m.set(x, 1, z, MC + "sand")
            if r < 0.9:
                m.set(x, 2, z, MC + "sand")
    goods(m, [(14, 12), (15, 12), (16, 12), (15, 13)], [MC + "glass", MC + "light_blue_stained_glass", MC + "purple_stained_glass", MC + "green_stained_glass"])
    goods(m, [(17, 11), (17, 12), (17, 13)], [log("acacia", "z")] * 3); goods(m, [(17, 11), (17, 12)], [log("acacia", "z")] * 2, 2)
    m.set(6, 1, 14, SACK); m.set(1, 1, 10, SU + "urn"); palm(m, 16, 15, h=6)
    return m, (c, 1, WZ - 2)


def hull(m, cx, z0, z1, y0, planks, ribs, done=0.6):
    """A ship on the slip, bow to the front: keel, stem and stern post, ribs; the planking has got as far as `done`."""
    n = z1 - z0
    for z in range(z0, z1 + 1):
        t = (z - z0) / n
        half = max(0, round(3.2 * math.sin(math.pi * min(1, max(0.06, t * 0.88 + 0.06))) ** 0.6))
        m.set(cx, y0, z, f"{ribs}[axis=z]")
        rise = 2 if t < 0.08 or t > 0.93 else 1 if t < 0.16 or t > 0.86 else 0
        for y in range(1, 5):
            w = [0, 1, 2, 3, 3][y] if half >= 3 else [0, 1, 1, 2, 2][y] if half == 2 else [0, 0, 1, 1, 1][y] if half == 1 else 0
            w = min(w, half)
            for s in (-1, 1):
                if y - 1 < rise and w == 0:
                    continue
                if (z - z0) % 3 == 0 or y <= 1 + round(3 * done * (1 if t > 0.35 else 0.55)):
                    m.set(cx + s * w, y0 + y, z, f"{ribs}[axis=y]" if (z - z0) % 3 == 0 else planks)
            if y == 1 and half >= 2:
                m.set(cx, y0 + 1, z, planks)
    for y in range(1, 7):
        m.set(cx, y0 + y, z1 + (y > 3), f"{ribs}[axis=y]")
        m.set(cx, y0 + y, z0 - (y > 4), f"{ribs}[axis=y]")
    m.set(cx, y0 + 7, z1 + 1, sl(planks.replace("_planks", ""))) if False else None


def shipwright():
    """Yard of the shipwrights: a galley on the slip under the roof of a ship shed, timber, pitch, sails."""
    P, WX, WZ = pu.P, 25, 21
    m, c = base(WX, 24, WZ, pu.YARD)
    x0, x1, zb, zf = 4, 20, 1, 16
    for x in range(x0, x1 + 1):                                             # stone slip and back wall
        for z in range(zb, zf + 1):
            m.set(x, 0, z, mix(pu.PAVE, x, 0, z))
    for z in range(zb + 1, WZ - 1):
        for x in (c - 1, c + 1):
            m.set(x, 0, z, f"{CEDAR}_log[axis=z]")
    H = 9
    cells = [(x, z) for x in (x0, x1) for z in range(zb, zf + 1, 5)]
    pillars(m, cells, 1, H, pu.SMOOTH, pu.CUT, pu.CUT)
    for x in range(x0, x1 + 1):
        for y in range(1, H + 1):
            m.set(x, y, zb, mix(pu.SAND if y < 3 else pu.LIME, x, y, zb) if y < H else pu.CUT)
    for x in (x0, x1):                                                      # low wall between the columns on one side, beams
        for z in range(zb, zf + 1):
            m.set(x, H + 1, z, f"{CEDAR}_log[axis=z]")
            if x == x0 and z < 12:
                for y in (1, 2):
                    put(m, x, y, z, mix(pu.SAND if y == 1 else pu.LIME, x, y, z))
                put(m, x, 3, z, sl(pu.SMOOTH))
    n = (x1 - x0) // 2 + 2                                                  # a low roof of red tiles, one block up for two across
    for i in range(n):
        y = H + 2 + i // 2
        for x in {x0 - 1 + i, x1 + 1 - i}:
            for z in range(zb - 1, zf + 2):
                m.set(x, y, z, sl(MC + "brick", "top" if i % 2 else "bottom"))
            for z in (zb, zf):
                for q in range(H + 2, y):
                    m.set(x, q, z, MC + "purple_wool" if z == zf and abs(x - c) < 2 else f"{CEDAR}_planks")
    for z in range(zb - 1, zf + 2):
        m.set(c, H + 2 + (n - 1) // 2, z, MC + "bricks")
    for z in range(zb, zf + 1, 5):
        for x in range(x0 + 1, x1):
            m.set(x, H + 1, z, f"{CEDAR}_log[axis=x]")
    for z in (4, 9, 14):
        m.set(c - 4, H + 1, z, f"{CEDAR}_log[axis=x]"); m.set(c - 4, H, z, LAMP); m.set(c + 4, H + 1, z, f"{CEDAR}_log[axis=x]"); m.set(c + 4, H, z, LAMP)
        for x in range(x0 + 1, x1):
            put(m, x, H + 1, z, f"{CEDAR}_log[axis=x]")
    hull(m, c, 3, 15, 1, f"{CEDAR}_planks", f"{NS}stripped_cedar_log")
    for z in (6, 11):                                                       # props and scaffolding on both sides
        for s in (-1, 1):
            for y in (1, 2):
                put(m, c + s * 4, y, z, fence(CEDAR))
            put(m, c + s * 5, 1, z, MC + "scaffolding[bottom=false,distance=0,waterlogged=false]"); put(m, c + s * 5, 2, z, MC + "scaffolding[bottom=false,distance=0,waterlogged=false]")
    # along the walls: tools, sails, oars, pitch
    bench(m, 6, 8, 2, 1, CEDAR, [MC + "potted_dead_bush", None, URN]); m.set(5, 1, 2, chest()); m.set(5, 1, 4, MC + "loom[facing=east]"); m.set(5, 1, 6, MC + "crafting_table"); m.set(5, 1, 8, MC + "smithing_table")
    for i, z in enumerate((3, 5, 7)):
        put(m, 19, 1, z, MC + ["purple_wool", "white_wool", "purple_wool"][i]); put(m, 19, 2, z, MC + "white_wool") if i == 1 else None
    m.set(19, 1, 9, barrel()); m.set(19, 1, 10, barrel()); m.set(16, 1, 2, SACK); m.set(18, 1, 2, SACK)
    for i, z in enumerate((13, 14)):                                        # pitch over the fire
        m.set(18, 1, 13, campfire()); m.set(18, 2, 13, MC + "cauldron")
    m.set(19, 1, 14, MC + "coal_block")
    for x in range(1, 3):                                                   # timber outside
        for z in range(3, 11):
            m.set(x, 1, z, log("spruce" if z % 5 else "spruce", "z"))
            if x == 1 or z in (3, 10):
                put(m, 1, 2, z, log("spruce", "z"))
    for z in range(3, 13):
        put(m, 22, 1, z, f"{CEDAR}_planks" if z % 4 else None or f"{CEDAR}_planks"); put(m, 23, 1, z, sl(CEDAR))
        put(m, 22, 2, z, sl(CEDAR)) if z < 9 else None
    palm(m, 2, 18, h=7); palm(m, 22, 18, h=6)
    goods(m, [(6, 18), (7, 18), (18, 18), (17, 18)], [URN, pot(), barrel(), SACK])
    m.set(c - 2, 1, 18, fence(CEDAR)); m.set(c - 2, 2, 18, d.lantern(False)); m.set(c + 2, 1, 18, fence(CEDAR)); m.set(c + 2, 2, 18, d.lantern(False))
    return m, (c, 1, WZ - 2)


# ---------------------------------------------------------------------------------------------------- Egypt

def coppersmith():
    """Copper and bronze: a walled yard with crucible hearths, the bellows, moulds for axes, ingots for the temple."""
    S, WX, WZ = eg.E1, 19, 17
    m, c = base(WX, 13, WZ, eg.YARD, 1)
    top = cube(m, S, 1, 1, 8, 7, 1, 4)
    eg.gateway(m, S, 5, 7); eg.room(m, S, 2, 2, 7, 6, 1, 2); m.set(5, 4, 4, LAMP)
    slit(m, 1, 3, 4); slit(m, 3, 3, 7); slit(m, 7, 3, 7); slit(m, 4, 3, 1)
    ladder(m, 7, 6, 1, top - 1, "north"); hatch(m, 7, top - 1, 6, PALM, "north"); put(m, 7, 1, 5, None)
    parapet(m, S, 1, 1, 8, 7, top, horns=False); reed_mat = eg.reed_mat; reed_mat(m, 2, 2, 5, 5, top, S)
    goods(m, [(6, 2), (7, 2), (7, 3)], [pot(), SACK, MC + "raw_copper_block"], top)
    eg.frieze(m, 1, 1, 8, 7, 4, [eg.RED, eg.WASH[0], eg.GREEN, eg.WASH[0]])
    # smelting hall under a high mat roof, back wall of mud brick
    for x in range(9, 18):
        for y in (1, 2, 3, 4):
            m.set(x, y, 1, mix(eg.BASE if y == 1 else eg.MUD, x, y, 1))
    for z in range(1, 8):
        for y in (1, 2, 3):
            m.set(17, y, z, mix(eg.BASE if y == 1 else eg.MUD, 17, y, z)) if z < 5 or y < 2 else None
    for x in range(9, 18):
        for z in range(1, 9):
            put(m, x, 5, z, sl(NS + "xeric_thatch") if (x + z) % 4 else sl(NS + "coconut_thatch"))
    for x in (9, 13, 17):
        for y in range(1, 5):
            m.set(x, y, 8, f"{PALM}_log[axis=y]")
    for x in range(9, 18):
        m.set(x, 4, 8, f"{PALM}_log[axis=x]") if x not in (9, 13, 17) else None
    for i, x in enumerate((10, 12, 14)):                                    # three hearths, the middle one roaring
        m.set(x, 1, 2, MC + ("blast_furnace[facing=south,lit=true]" if i == 1 else "furnace[facing=south,lit=true]"))
        m.set(x, 2, 2, MC + "mud_bricks"); m.set(x, 3, 2, st(MC + "mud_brick", "north")); m.set(x + 1, 1, 2, MC + "mud_bricks"); m.set(x + 1, 2, 2, sl(MC + "mud_brick"))
    m.set(12, 3, 2, MC + "mud_bricks"); m.set(12, 4, 2, MC + "mud_bricks"); m.set(12, 5, 2, MC + "mud_bricks"); m.set(12, 6, 2, campfire())
    m.set(11, 1, 4, MC + "anvil[facing=west]"); m.set(14, 1, 4, MC + "smithing_table"); m.set(16, 1, 3, MC + "water_cauldron[level=3]"); m.set(16, 1, 5, MC + "grindstone[face=floor,facing=west]")
    m.set(12, 1, 6, MC + "smooth_stone_slab[type=bottom,waterlogged=false]"); m.set(11, 4, 5, LAMP); m.set(15, 4, 5, LAMP)
    for x in (11, 15):
        put(m, x, 5, 5, f"{PALM}_log[axis=x]")
        m.set(x, 5, 5, f"{PALM}_log[axis=x]")
    # ore, charcoal, ingots, finished vessels before the scribe who weighs everything
    for x, z, s in ((14, 11, "raw_copper_block"), (15, 11, "raw_copper_block"), (15, 12, "raw_copper_block"), (16, 11, "coal_block"), (16, 12, "coal_block"), (16, 13, "raw_copper_block")):
        m.set(x, 1, z, MC + s)
    m.set(15, 2, 11, MC + "raw_copper_block"); m.set(16, 2, 12, MC + "coal_block")
    canopy(m, 2, 10, 6, 13, 1, eg.SAIL, PALM, h=4)
    m.set(3, 1, 11, MC + "lectern[facing=south,has_book=false,powered=false]"); m.set(5, 1, 11, MC + "waxed_cut_copper"); m.set(4, 1, 11, MC + "waxed_cut_copper"); m.set(5, 2, 11, sl(MC + "waxed_cut_copper"))
    sit(m, 3, 1, 12, "north", PALM); m.set(2, 1, 12, chest("east"))
    yard_wall(m, 0, 0, WX - 1, WZ - 1, eg.MUD, sl(MC + "mud_brick"), gap={(x, WZ - 1) for x in (c - 1, c, c + 1)})
    for x in (c - 2, c + 2):
        for y in (1, 2):
            m.set(x, y, WZ - 1, eg.WASH[0] if y < 2 else eg.RED)
        m.set(x, 3, WZ - 1, d.lantern(False))
    goods(m, [(1, 9), (17, 15), (1, 15), (2, 15)], [pot(), SACK, URN, pot()])
    return m, (c, 1, WZ - 2)


def papyrus_maker():
    """Papyrus from the pond to the scroll: reeds in the water, strips laid crosswise and pressed, scribes who test the sheets."""
    S, WX, WZ = eg.E2, 19, 19
    m, c = base(WX, 13, WZ, eg.YARD, 8)
    top = cube(m, S, 1, 1, 17, 7, 1, 4)
    eg.gateway(m, S, 9, 7)
    for y in range(1, 5):
        for z in range(2, 7):
            m.set(12, y, z, mix(eg.WASH, 12, y, z))
    door(m, 12, 1, 5, eg.WOOD, facing="west")
    for x in (3, 6, 15):
        window(m, x, 2, 7, "south", MC + "acacia", box=True)
    slit(m, 1, 3, 4); slit(m, 17, 3, 4); slit(m, 5, 3, 1); slit(m, 13, 3, 1)
    # workroom: strips laid out, the press, rolls on the shelves
    for x in range(2, 11):
        for y in (1, 3):
            put(m, x, y, 2, MC + "bookshelf" if (x + y) % 3 else tr(PALM, "north", "top"))
    for x in (3, 4, 5):
        m.set(x, 1, 5, tr(PALM, "south", "top")); m.set(x, 2, 5, MC + ("white_carpet" if x != 4 else "lime_carpet"))
    m.set(8, 1, 4, MC + "smooth_sandstone"); m.set(8, 2, 4, MC + "white_carpet"); m.set(7, 1, 4, MC + "cartography_table"); m.set(10, 1, 6, SACK); m.set(2, 1, 6, MC + "water_cauldron[level=3]")
    m.set(6, 4, 4, LAMP); m.set(10, 4, 4, LAMP)
    eg.room(m, S, 13, 2, 16, 6, 1, 3); m.set(14, 4, 4, LAMP)
    ladder(m, 16, 6, 1, top - 1, "north"); hatch(m, 16, top - 1, 6, PALM, "north"); put(m, 16, 1, 5, None)
    parapet(m, S, 1, 1, 17, 7, top, horns=False); eg.frieze(m, 1, 1, 17, 7, 4, [eg.GREEN, eg.WASH[0], eg.BLUE, eg.WASH[0]])
    for x in range(3, 13, 3):                                               # sheets drying in the sun on the roof
        for z in range(3, 6):
            put(m, x, top, z, MC + "white_carpet"); put(m, x + 1, top, z, MC + ("yellow_carpet" if z == 4 else "white_carpet"))
    eg.reed_mat(m, 14, 2, 16, 4, top, S)
    # the pond with papyrus and a reed boat, footbridge, bundles of cut stalks
    for x in range(1, 8):
        for z in range(10, 17):
            e = x in (1, 7) or z in (10, 16)
            m.set(x, 0, z, (eg.SMOOTH if (x + z) % 2 else eg.CUT) if e else MC + "water[level=0]")
    for x, z, h in ((2, 11, 3), (3, 11, 4), (2, 12, 4), (2, 13, 3), (6, 15, 3), (5, 15, 4), (6, 14, 4), (2, 15, 3), (6, 11, 2)):
        m.set(x, 0, z, NS + "sandy_soil")
        for y in range(1, h + 1):
            m.set(x, y, z, MC + "sugar_cane[age=0]")
    for x, z in ((4, 13), (3, 14), (5, 12)):
        m.set(x, 1, z, MC + "lily_pad")
    canopy(m, 12, 10, 16, 13, 1, ["white", "lime", "white", "light_blue"], PALM, h=4)
    for x in (13, 14, 15):
        m.set(x, 1, 11, tr(PALM, "south", "top")); m.set(x, 2, 11, MC + ["white_carpet", "lime_carpet", "white_carpet"][x - 13])
    sit(m, 14, 1, 12, "north", PALM); m.set(13, 1, 13, NS + "coconut_thatch"); m.set(15, 1, 13, NS + "coconut_thatch")
    goods(m, [(12, 15), (13, 15), (13, 16)], [MC + "hay_block[axis=x]"] * 3); m.set(13, 2, 15, MC + "hay_block[axis=x]")
    palm(m, 16, 16, h=6); goods(m, [(17, 9), (16, 9), (8, 16), (8, 9)], [pot(), URN, SACK, pot()])
    return m, (c, 1, WZ - 2)


def weaver():
    """Fine linen: a field of blue flax, the pit where it is soaked, spinning and weaving, the white cloth laid out in the sun."""
    S, WX, WZ = eg.E2, 21, 17
    m, c = base(WX, 13, WZ, eg.YARD, 8)
    top = cube(m, S, 1, 1, 13, 7, 1, 4)
    eg.gateway(m, S, 10, 7)
    for x in (3, 5, 7):
        window(m, x, 2, 7, "south", MC + "acacia")
    slit(m, 1, 3, 4); slit(m, 5, 3, 1); slit(m, 9, 3, 1); slit(m, 13, 3, 4)
    for x in (3, 5, 7):                                                     # row of looms with cloth on them
        m.set(x, 1, 3, MC + "loom[facing=south]"); m.set(x, 1, 2, MC + ["white_wool", "light_blue_wool", "white_wool"][(x - 3) // 2]); sit(m, x, 1, 4, "north", PALM)
    m.set(2, 1, 6, MC + "white_wool"); m.set(3, 1, 6, SACK); m.set(4, 1, 6, MC + "white_wool"); m.set(4, 2, 6, MC + "white_carpet")
    beds(m, S, [(12, 2)], 1); m.set(11, 1, 2, chest()); m.set(10, 1, 2, MC + "furnace[facing=south,lit=false]"); m.set(12, 1, 5, pot()); m.set(12, 1, 6, URN)
    m.set(5, 4, 5, LAMP); m.set(10, 4, 4, LAMP)
    ladder(m, 8, 2, 1, top - 1, "south"); hatch(m, 8, top - 1, 2, PALM, "south")
    parapet(m, S, 1, 1, 13, 7, top, horns=False); eg.frieze(m, 1, 1, 13, 7, 4, [eg.BLUE, eg.WASH[0], eg.WASH[0], eg.BLUE])
    eg.reed_mat(m, 9, 3, 12, 6, top, S)
    for x in range(2, 8, 2):                                                # long webs bleaching on the roof
        for z in range(3, 7):
            put(m, x, top, z, MC + ("white_carpet" if x != 4 else "light_blue_carpet"))
    # flax field behind a low wall, the retting pit, cloth on the lines
    for x in range(15, 20):
        for z in range(1, 11):
            row = z in (5, 6)
            m.set(x, 0, z, MC + "water[level=0]" if row and x < 19 else MC + "dirt_path" if row else GRASS)
            if not row:
                m.set(x, 1, z, MC + ("cornflower" if (x * 3 + z * 5) % 4 else "short_grass"))
    for x in (14, 20):
        for z in range(0, 12):
            put(m, x, 1, z, mix(eg.MUD, x, 1, z)); put(m, x, 2, z, sl(MC + "mud_brick"))
    for x in range(15, 20):
        put(m, x, 1, 0, mix(eg.MUD, x, 1, 0)); put(m, x, 2, 0, sl(MC + "mud_brick"))
        if x != 17:
            put(m, x, 1, 11, mix(eg.MUD, x, 1, 11)); put(m, x, 2, 11, sl(MC + "mud_brick"))
    m.set(17, 0, 11, MC + "dirt_path")
    for x in range(1, 6):
        for z in range(10, 14):
            e = x in (1, 5) or z in (10, 13)
            m.set(x, 0, z, (eg.SMOOTH if (x + z) % 2 else eg.CUT) if e else MC + "water[level=0]")
    m.set(2, 1, 13, MC + "hay_block[axis=x]"); m.set(1, 1, 12, SACK); m.set(5, 1, 10, pot())
    for x in range(12, 20):
        if x in (12, 19):
            for y in (1, 2, 3):
                m.set(x, y, 14, fence(PALM))
        else:
            m.set(x, 3, 14, fence(PALM)); m.set(x, 2, 14, MC + ["white_wool", "white_wool", "light_blue_wool", "white_wool"][x % 4])
    palm(m, 2, 15, h=6); goods(m, [(13, 12), (14, 12), (19, 15)], [URN, pot(), SACK])
    return m, (c, 1, WZ - 2)


# ---------------------------------------------------------------------------------------------------- Illyria

def il_base(WX, H, WZ, z0):
    m = Model(WX, H, WZ)
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    ground(m, 1, z0, WX - 2, WZ - 1, il.YARD)
    return m, WX // 2


def il_smithy():
    """Smith of the famous helmets: house of the family, the forge with its great chimney under a slab roof on posts."""
    WX, WZ = 19, 17
    m, c = il_base(WX, 17, WZ, 9)
    # the house
    x0, z0, x1, z1 = 1, 2, 9, 8
    ground(m, x0, z0, x1, z1, il.PAVE)
    il.walls_box(m, x0, z0, x1, z1, 1, 4); il.portal(m, 5, z1)
    window(m, 3, 2, z1, "south", il.CY); window(m, 7, 2, z1, "south", il.CY); window(m, x0, 2, 5, "west", il.CY); window(m, 5, 2, z0, "north", il.CY)
    top = il.slab_roof(m, x0, z0, x1, z1, 5)
    il.furnish(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 1, 2)
    for x in range(x0 + 1, x1):
        put(m, x, 4, 5, il.BEAM + "[axis=x]")
    m.set(5, 3, 6, None); m.set(4, 3, 5, d.lantern())
    il.chimney(m, 4, z0, top - 3, top)
    # the forge: back wall and chimney of stone, open to the yard
    fx0, fx1, fz0, fz1 = 10, 17, 2, 9
    ground(m, fx0, fz0, fx1, fz1, [NS + "cobbled_travertine", MC + "gravel", NS + "travertine"])
    for y in range(1, 5):
        for x in range(fx0, fx1 + 1):
            m.set(x, y, fz0, mix(il.RUBBLE, x, y, fz0))
        for z in range(fz0, 6):
            m.set(fx1, y, z, mix(il.RUBBLE, fx1, y, z)) if y < 4 or z == fz0 else None
    for x in (fx0, 14, fx1):
        for y in range(1, 5):
            m.set(x, y, fz1, il.POST)
    for x in range(fx0, fx1 + 1):
        m.set(x, 5, fz1, il.BEAM + "[axis=x]"); m.set(x, 5, fz0, il.BEAM + "[axis=x]")
    for i, z in enumerate(range(fz1 + 1, fz0 - 2, -1)):                     # lean-to climbing to the back
        for x in range(fx0, fx1 + 2):
            y = 5 + (i + 1) // 2
            m.set(x, y, z, sl(il.SLAB2 if x == fx1 + 1 or z in (fz1 + 1, fz0 - 1) else il.SLAB, "top" if i % 2 == 0 else "bottom"))
    for z in range(fz0, fz1 + 1):                                           # closed gable of the lean-to
        i = fz1 + 1 - z
        for y in range(5, 5 + (i + 1) // 2 + (0 if i % 2 == 0 else 0)):
            put(m, fx1, y, z, f"{il.CY}_planks")
    for x in range(12, 16):                                                 # hood and hearth
        for z in (3, 4):
            m.set(x, 1, z, il.QUOIN); m.set(x, 4, z, il.QUOIN if x in (12, 15) or z == 3 else st(il.BRICK, "north", "top"))
            if x in (12, 15) and z == 3:
                m.set(x, 2, z, il.QUOIN); m.set(x, 3, z, il.QUOIN)
    m.set(13, 1, 4, MC + "blast_furnace[facing=south,lit=true]"); m.set(14, 1, 4, MC + "furnace[facing=south,lit=true]")
    m.set(13, 2, 3, campfire()); m.set(14, 2, 3, campfire()); m.set(12, 2, 4, MC + "coal_block"); m.set(15, 2, 4, None)
    il.chimney(m, 13, 3, 5, 10); il.chimney(m, 14, 3, 5, 9)
    m.set(13, 1, 6, MC + "anvil[facing=west]"); m.set(15, 1, 6, MC + "grindstone[face=floor,facing=north]"); m.set(16, 1, 4, MC + "water_cauldron[level=3]"); m.set(16, 1, 7, MC + "smithing_table")
    m.set(11, 1, 3, barrel()); m.set(11, 1, 4, chest("east")); m.set(12, 4, 7, None)
    put(m, 12, 5, 7, il.BEAM + "[axis=z]"); m.set(12, 4, 7, d.lantern()); put(m, 16, 5, 6, il.BEAM + "[axis=z]"); m.set(16, 4, 6, d.lantern())
    for x in (11, 16):
        banner(m, x, 3, fz0 + 1, "light_blue", "south")
    # helmets on their blocks, shields, scrap, charcoal
    for i, x in enumerate((12, 13, 14, 15, 16)):
        put(m, x, 1, 12, fence(il.CY) if i % 2 == 0 else sl(il.CY, "top"))
        put(m, x, 2, 12, MC + "gold_block" if False else [MC + "waxed_cut_copper", None, MC + "iron_block", None, MC + "waxed_cut_copper"][i]) if i % 2 == 0 else None
    for x, z in ((16, 14), (17, 14), (17, 13)):
        m.set(x, 1, z, MC + "coal_block")
    m.set(17, 2, 14, None); goods(m, [(2, 10), (3, 10), (8, 10), (1, 12)], [log("spruce", "x"), log("spruce", "x"), SACK, URN]); m.set(2, 2, 10, log("spruce", "x"))
    il.olive(m, 3, 13)
    il.drystone(m, 0, 10, WX - 1, WZ - 1, gap={(x, WZ - 1) for x in (c - 1, c, c + 1)} | {(x, 10) for x in range(1, WX - 1)})
    return m, (c, 1, WZ - 2)


def herder():
    """Shepherds of the karst: dry-stone fold with a byre, the dairy with cheeses on the boards, wool for the looms."""
    WX, WZ = 23, 17
    m, c = il_base(WX, 14, WZ, 9)
    x0, z0, x1, z1 = 1, 2, 9, 8                                             # dairy and home
    ground(m, x0, z0, x1, z1, il.PAVE)
    il.walls_box(m, x0, z0, x1, z1, 1, 4); il.portal(m, 6, z1)
    window(m, 3, 2, z1, "south", il.CY, box=True); window(m, x0, 2, 5, "west", il.CY); window(m, x1, 2, 5, "east", il.CY)
    top = il.slab_roof(m, x0, z0, x1, z1, 5)
    m.set(5, 1, 3, campfire()); m.set(5, 0, 3, il.QUOIN); m.set(5, 2, 3, None); m.set(4, 1, 3, wall(il.BRICK)); m.set(6, 1, 3, wall(il.BRICK))
    m.set(3, 1, 3, MC + "water_cauldron[level=3]"); m.set(2, 1, 3, barrel()); m.set(2, 1, 4, barrel())
    CHEESE = [NS + "yellow_chalk_slab[type=bottom,waterlogged=false]", NS + "white_chalk_slab[type=bottom,waterlogged=false]"]
    for z in (5, 6, 7):                                                     # boards with cheeses
        put(m, 2, 1, z, tr(il.CY, "west", "top")); put(m, 2, 2, z, CHEESE[z % 2]); put(m, 2, 3, z, tr(il.CY, "west", "bottom"))
    bed(m, 8, 1, 3, "white"); put(m, 7, 1, 3, chest()); put(m, 8, 1, 6, MC + "loom[facing=west]"); put(m, 8, 1, 7, MC + "white_wool")
    for x in range(x0 + 1, x1):
        put(m, x, 4, 5, il.BEAM + "[axis=x]")
    m.set(5, 3, 5, d.lantern()); il.chimney(m, 5, z0, top - 3, top)
    # the byre, open to the fold
    bx0, bx1 = 12, 21
    ground(m, bx0, 1, bx1, 5, [MC + "coarse_dirt", MC + "dirt_path", MC + "packed_mud"])
    for x in range(bx0, bx1 + 1):
        for y in (1, 2, 3):
            m.set(x, y, 1, mix(il.DRY, x, y, 1))
    for z in range(1, 6):
        for x in (bx0, bx1):
            for y in (1, 2, 3):
                m.set(x, y, z, mix(il.DRY, x, y, z))
    for x in (15, 18):
        for y in (1, 2, 3):
            m.set(x, y, 5, il.POST)
    for x in range(bx0, bx1 + 1):
        m.set(x, 4, 5, il.BEAM + "[axis=x]") if bx0 < x < bx1 else None
    roof(m, bx0, 1, bx1, 5, 4, NS + "olive" if False else MC + "stone", MC + "cobblestone", axis="x", over=1, gable=lambda x, y, z: f"{il.CY}_planks", ridge=sl(MC + "cobblestone"))
    for x in range(bx0 + 1, bx1):
        m.set(x, 4, 5, il.BEAM + "[axis=x]")
    for x in range(13, 21):
        if x not in (15, 18):
            put(m, x, 1, 2, SU + "fodder[layers=4]" if x % 3 else MC + "hay_block[axis=x]")
    m.set(14, 1, 4, MC + "white_wool"); m.set(20, 1, 4, MC + "hay_block[axis=z]"); m.set(20, 2, 4, SU + "fodder[layers=3]"); m.set(17, 3, 5, d.lantern())
    # the fold: wall, gate, trough, a shearing bench
    fold = {(x, z) for x in range(bx0 - 1, bx1 + 2) for z in (13,)} | {(x, z) for x in (bx0 - 1, bx1 + 1) for z in range(1, 14)}
    gate = {(16, 13), (17, 13)}
    for x, z in sorted(fold - gate):
        if 0 <= x < WX and free(m, x, 1, z):
            m.set(x, 0, z, NS + "cobbled_travertine"); m.set(x, 1, z, mix(il.DRY, x, 1, z)); m.set(x, 2, z, sl(NS + "cobbled_travertine"))
    for x, z in gate:
        m.set(x, 1, z, MC + "spruce_fence_gate[facing=south,in_wall=true,open=true,powered=false]")
    for x in range(12, 22):
        for z in range(6, 13):
            m.set(x, 0, z, mix([GRASS, GRASS, MC + "coarse_dirt", GRASS, MC + "dirt_path"], x, 0, z))
    for x in (13, 14, 15):
        m.set(x, 1, 10, MC + "water_cauldron[level=3]" if x != 14 else MC + "water_cauldron[level=2]")
    m.set(19, 1, 9, MC + "hay_block[axis=x]"); m.set(20, 1, 9, SU + "fodder[layers=5]"); m.set(19, 1, 11, sl(il.CY)); m.set(20, 1, 11, MC + "white_wool"); m.set(20, 1, 12, SACK)
    for x, z in ((2, 11), (3, 11), (2, 12)):
        m.set(x, 1, z, MC + "white_wool" if x == 2 else MC + "gray_wool")
    m.set(2, 2, 11, MC + "white_wool"); goods(m, [(8, 10), (9, 10), (1, 10), (10, 15)], [barrel(), pot(), URN, SACK])
    il.olive(m, 3, 14)
    return m, (c - 3, 1, WZ - 2)


def sabaia():
    """Sabaiarii, the brewers of barley beer: malt floor, mash tuns, casks in the cool cellar room, benches under the vine."""
    WX, WZ = 19, 18
    m, c = il_base(WX, 16, WZ, 9)
    x0, z0, x1, z1 = 1, 1, 17, 8
    ground(m, x0, z0, x1, z1, il.PAVE)
    il.walls_box(m, x0, z0, x1, z1, 1, 5); il.portal(m, 9, z1)
    for x in (3, 6, 12, 15):
        window(m, x, 2, z1, "south", il.CY, box=x in (6, 12))
    window(m, x0, 2, 4, "west", il.CY); window(m, x1, 2, 4, "east", il.CY); window(m, 9, 2, z0, "north", il.CY)
    top = il.slab_roof(m, x0, z0, x1, z1, 6)
    for z in (3, 6):
        for x in range(x0 + 1, x1):
            put(m, x, 5, z, il.BEAM + "[axis=x]")
    # cellar room with the casks, behind an arch
    for y in range(1, 6):
        for z in range(2, 8):
            if not (z in (4, 5) and y < 4):
                m.set(6, y, z, mix(il.RUBBLE, 6, y, z))
    m.set(6, 3, 4, st(il.BRICK, "north", "top")); m.set(6, 3, 5, st(il.BRICK, "south", "top"))
    for z in range(2, 8):
        put(m, 2, 1, z, barrel("east")); put(m, 2, 2, z, barrel("east")) if z % 3 else None
    for z in (2, 7):
        put(m, 4, 1, z, barrel("up")); put(m, 5, 1, z, SACK)
    m.set(4, 4, 5, None); m.set(4, 4, 3, d.lantern())
    # mash tuns over the fire, malt on the floor
    for x in (12, 14):
        m.set(x, 0, 2, il.QUOIN); m.set(x, 1, 2, campfire()); m.set(x, 2, 2, MC + "water_cauldron[level=3]")
        for s in (-1, 1):
            put(m, x + s, 1, 2, il.QUOIN); put(m, x + s, 2, 2, wall(il.BRICK))
    il.chimney(m, 13, 1, 6, top + 1)
    for x in range(14, 17):
        for z in (5, 6, 7):
            put(m, x, 1, z, SU + f"fodder[layers={2 + (x + z) % 2}]")
    m.set(8, 1, 2, MC + "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=false]"); m.set(7, 1, 2, MC + "composter[level=5]"); m.set(16, 1, 3, MC + "hay_block[axis=z]"); m.set(16, 2, 3, MC + "hay_block[axis=z]"); m.set(16, 1, 4, SACK)
    table(m, 11, 5, 1, il.CY); m.set(9, 4, 3, d.lantern()); m.set(13, 4, 6, d.lantern())
    # benches under the vine, the barley field behind a wall
    pergola(m, 2, 11, 7, 15, il.CY)
    table(m, 3, 13, 1, il.CY); table(m, 6, 13, 1, il.CY)
    goods(m, [(2, 10), (4, 10), (12, 9), (13, 9), (14, 9)], [barrel("south"), pot(), barrel("up"), barrel("up"), URN]); m.set(12, 2, 9, None)
    for x in range(12, 17):
        for z in range(11, 16):
            m.set(x, 0, z, MC + "farmland[moisture=7]" if x != 14 else MC + "water[level=0]"); m.set(x, 1, z, MC + "wheat[age=7]") if x != 14 else None
    il.drystone(m, 11, 10, 17, 16, gap={(11, 13)})
    il.drystone(m, 0, 10, WX - 1, WZ - 1, gap={(x, WZ - 1) for x in (c - 1, c, c + 1)} | {(x, 10) for x in range(1, WX - 1)})
    return m, (c, 1, WZ - 2)


PIECES = {
    "carthage": {"potter": potter, "glassblower": glassblower, "shipwright": shipwright},
    "egypt": {"coppersmith": coppersmith, "papyrus_maker": papyrus_maker, "weaver": weaver},
    "illyria": {"smithy": il_smithy, "herder": herder, "sabaia": sabaia},
}

if __name__ == "__main__":
    want = [a for a in sys.argv[1:] if not a.startswith("-")]
    for land, pieces in PIECES.items():
        write({k: f for k, f in pieces.items() if not want or any(w in k for w in want)}, land)
