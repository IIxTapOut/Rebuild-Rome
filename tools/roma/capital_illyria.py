"""Skodra, capital of the Illyrians on its rock above the sea (docs/systeme/hauptstaedte.md): the cistern square, the queen's castle
with three towers, the ship shed of the liburnae, market, tower house of the shield bearers, olive garden; near it the wonder:
two serpents of stone, Kadmos and Harmonia turned into snakes, wound round their tomb, rearing fifty blocks high face to face
over an eternal fire.

    python3 tools/roma/capital_illyria.py [part of a name ...]

Front = south (+z), anchor = front centre on the ground. Squares carry spots for the townspeople, see squares.py.
"""
import math, random, sys
from peoples_illyria import *
import details as d
from capital_graecia import capsule
from capital_gallia import save, light
import capital_gallia as gal
from squares import new, spot, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK

GOLD = "rebuildrome:gilded_stone"
CYP = NS + "cypress"
WATER = MC + "water[level=0]"
CHIS = NS + "chiseled_travertine"


def way(x, z):
    return mix(PAVE, x, 0, z)


def cypress(m, x, z, h=8, y=1):
    m.set(x, y - 1, z, MC + "coarse_dirt")
    for q in range(h + 1):
        r = 0 if q == 0 else 1.1 if q < h - 1 else 0.3
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                if math.hypot(a, b) <= r:
                    put(m, x + a, y + q, z + b, NS + "cypress_leaves[distance=1,persistent=true,waterlogged=false]")
        if q < h - 1:
            m.set(x, y + q, z, NS + "cypress_log[axis=y]")


def awning(m, x0, z0, x1, z1, y, colour):
    for x in (x0, x1):
        for z in (z0, z1):
            for q in range(1, y):
                m.set(x, q, z, fence(CYP))
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            m.set(x, y, z, MC + ("white" if x % 2 else colour) + "_carpet") if False else m.set(x, y, z, sl(NS + ("white_chalk" if x % 2 else f"{colour}_chalk")))


def booth(m, x, z, goods, colour):
    awning(m, x, z, x + 4, z + 3, 4, colour)
    for k in range(3):
        m.set(x + 1 + k, 1, z, goods[k]); m.set(x + 1 + k, 1, z + 3, f"{CYP}_planks"); m.set(x + 1 + k, 2, z + 3, [pot(), MC + colour + "_carpet", MC + "white_carpet"][k])
    spot(m, SELL, x + 2, 1, z + 1, "south"); spot(m, BUY, x + 2, 1, z + 5, "north")


# ------------------------------------------------------------------ squares

def agora():
    """The cistern square: a round well house with a serpent spout, olives, booths of oil, wine, silver and fish."""
    n = 37
    m = new(n, 16, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, NS + "travertine_bricks" if 6.5 < q < 7.6 or 13.5 < q < 14.5 else way(x, z))
            if q <= 4.6:
                m.set(x, 0, z, WATER if q < 3.6 else QUOIN); m.set(x, 1, z, sl(BRICK) if q >= 3.6 else None)
    for y in range(0, 7):                                                 # serpent rears out of the basin
        m.set(c, y, c, CHIS if y in (0, 6) else NS + "polished_travertine")
    for k in range(20):
        a = k * 0.7; y = 1 + k * 0.27
        m.set(c + int(round(1.4 * math.cos(a))), int(y), c + int(round(1.4 * math.sin(a))), NS + "mossy_travertine_bricks" if k % 3 else NS + "travertine_bricks")
    m.set(c, 7, c, NS + "travertine_bricks"); m.set(c, 7, c + 1, st(BRICK, "north", "top")); m.set(c, 8, c, sl(BRICK)); m.set(c + 1, 7, c, MC + "sea_lantern") if False else None
    for i in range(8):
        a = (i + 0.5) * math.pi / 4
        x, z = c + int(round(6.1 * math.cos(a))), c + int(round(6.1 * math.sin(a)))
        look = ("west" if x > c else "east") if abs(x - c) > abs(z - c) else ("north" if z > c else "south")
        out_ = OPP[look]
        m.set(x, 1, z, st(BRICK, look)); spot(m, SIT, x, 1, z, out_)
    for i, (x, z) in enumerate(((8, 9), (n - 9, 9), (8, n - 10), (n - 9, n - 10))):
        for a in range(-2, 3):
            for b in range(-2, 3):
                m.set(x + a, 0, z + b, GRASS)
        olive(m, x, z)
        for a in (-2, 2):
            m.set(x + a, 1, z, sl(BRICK)) if m.get(x + a, 1, z) == AIR else None
    for x, z, G, col in ((15 - 13, 2, [SU + "urn", pot(), SU + "urn"], "blue"), (n - 8, 2, [barrel(), barrel("south"), pot()], "cyan"), (2, n - 8, [MC + "raw_iron_block", MC + "iron_block", MC + "chain[axis=y,waterlogged=false]"], "blue"), (n - 8, n - 8, [barrel(), MC + "wet_sponge", barrel("south")], "cyan")):
        booth(m, x, z, G, col)
    spot(m, WET, c, 1, c + 5, "north"); spot(m, WET, c + 5, 1, c, "west"); spot(m, WET, c - 5, 1, c, "east"); spot(m, PLAY, c - 9, 1, c + 1, "east"); spot(m, TALK, c + 10, 1, c - 1, "east"); spot(m, TALK, c + 12, 1, c - 1, "west"); spot(m, VIEW, c, 1, c + 9, "north")
    for s in (-1, 1):
        for z in (2, n - 3):
            m.set(c + 4 * s, 1, z, QUOIN); m.set(c + 4 * s, 2, z, wall(BRICK)); m.set(c + 4 * s, 3, z, wall(BRICK)); m.set(c + 4 * s, 4, z, d.lantern(False))
    return m, (c, 1, n - 1)


def olives():
    """Olive garden with drystone terraces, an oil press and a view-out bench."""
    WX, WZ = 25, 23
    m = new(WX, 14, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z) if abs(x - c) < 2 or z > 20 else mix([GRASS, GRASS, MC + "coarse_dirt", GRASS], x, 0, z))
    for z in (6, 13, 19):
        for x in range(1, WX - 1):
            if abs(x - c) > 1:
                m.set(x, 1, z, mix(DRY, x, 1, z)); m.set(x, 2, z, sl(NS + "cobbled_travertine")) if x % 3 == 0 else None
    for x, z in ((4, 3), (WX - 6, 3), (5, 10), (WX - 6, 10), (4, 16), (WX - 6, 16)):
        olive(m, x, z)
    for x in range(c - 1, c + 2):
        for z in (1, 2, 3):
            m.set(x, 0, z, QUOIN)
    m.set(c, 1, 2, MC + "grindstone[face=floor,facing=south]"); m.set(c - 1, 1, 1, SU + "urn"); m.set(c + 1, 1, 1, SU + "urn"); m.set(c, 1, 1, MC + "cauldron")
    for s in (-1, 1):
        m.set(c + 3 * s, 1, 17, st(BRICK, "south")); spot(m, SIT, c + 3 * s, 1, 17, "north"); cypress(m, c + 9 * s, 21, 7) if False else None
    spot(m, TALK, c - 1, 1, 9, "east"); spot(m, TALK, c + 1, 1, 9, "west"); spot(m, VIEW, c, 1, 6, "north")
    return m, (c, 1, WZ - 1)


def corner(kind):
    n = {"serpent_stone": 7, "cistern": 9, "beacon": 7, "bench": 9, "boat": 11}[kind]
    m = new(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, way(x, z) if (x + 2 * z) % 5 else GRASS)
    if kind == "serpent_stone":
        for y in range(1, 6):
            m.set(c, y, 2, QUOIN if y < 5 else CHIS)
        for k, (dx, y, dz) in enumerate(((1, 1, 0), (1, 2, 1), (0, 2, 1), (-1, 3, 1), (-1, 3, 0), (-1, 4, -1), (0, 4, -1), (1, 5, -1), (1, 5, 0), (1, 6, 0))):
            m.set(c + dx, y, 2 + dz, NS + "mossy_travertine_bricks" if k % 2 else st(BRICK, "south") if k == 9 else NS + "travertine_bricks")
        m.set(c, 1, 4, pot()); spot(m, PRAY, c, 1, 5, "north")
    elif kind == "cistern":
        for x in range(c - 2, c + 3):
            for z in range(c - 2, c + 3):
                q = math.hypot(x - c, z - c)
                if q < 2.6:
                    m.set(x, 0, z, WATER if q < 1.5 else QUOIN); m.set(x, 1, z, sl(BRICK) if q >= 1.5 else None)
        for s in (-1, 1):
            for y in (1, 2, 3):
                m.set(c + 2 * s, y, c, POST)
        for x in range(c - 2, c + 3):
            m.set(x, 4, c, BEAM + "[axis=x]")
        m.set(c, 3, c, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 2, c, MC + "cauldron"); spot(m, WET, c, 1, c + 3, "north"); m.set(1, 1, n - 2, pot())
    elif kind == "beacon":
        for x in range(c - 1, c + 2):
            for z in (1, 2, 3):
                for y in range(1, 5):
                    m.set(x, y, z, mix(DRY, x, y, z))
        m.set(c, 5, 2, campfire()); [m.set(x, 5, z, sl(BRICK)) for x in (c - 1, c + 1) for z in (1, 3)]; spot(m, VIEW, c, 1, 5, "north")
    elif kind == "bench":
        olive(m, c - 1, 2); 
        for x in range(1, n - 1):
            m.set(x, 1, 5, st(BRICK, "north")) if x % 3 else m.set(x, 1, 5, QUOIN)
        spot(m, SIT, 2, 1, 5, "south"); spot(m, SIT, 5, 1, 5, "south"); m.set(n - 2, 1, 2, SU + "urn")
    else:                                                                 # a boat on trestles, nets
        for x in range(2, 9):
            k = abs(x - 5)
            m.set(x, 1, 4, BEAM + "[axis=z]" if k == 2 else None); m.set(x, 2, 4, f"{CYP}_planks")
            for s in (-1, 1):
                m.set(x, 2 if k > 2 else 2, 4 + s, st(CYP, "north" if s > 0 else "south", "top") if k < 3 else None); m.set(x, 3, 4 + s, tr(CYP, "south" if s > 0 else "north", "bottom", True)) if k < 3 else None
        m.set(1, 3, 4, f"{CYP}_planks"); m.set(9, 3, 4, f"{CYP}_planks"); m.set(1, 2, 4, st(CYP, "east", "top")); m.set(9, 2, 4, st(CYP, "west", "top"))
        for x in (2, 5, 8):
            m.set(x, 1, 8, fence(CYP)); m.set(x, 2, 8, fence(CYP))
        for x in (3, 4, 6, 7):
            m.set(x, 2, 8, MC + "cobweb"); 
        m.set(9, 1, 8, barrel()); spot(m, TALK, 4, 1, 9, "north"); spot(m, TALK, 6, 1, 6, "south")
    return m, (c, 1, n - 1)


# ------------------------------------------------------------------ halls

def castle():
    """The queen's castle: a rock terrace, curtain wall with two round-crowned towers and a keep, the great hall with a loggia over
    the court, cistern, cypresses."""
    WX, WZ = 49, 47
    m = Model(WX, 48, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    for x in range(1, WX - 1):
        for z in range(1, WZ):
            m.set(x, 0, z, way(x, z) if z > 38 or abs(x - c) < 3 or (x * 3 + z) % 5 else NS + "cobbled_travertine")
    # curtain wall, walkway on y 7
    def curtain(x, z, ax):
        for y in range(1, 8):
            m.set(x, y, z, QUOIN if y == 7 else mix(RUBBLE if y > 2 else DRY, x, y, z))
        k = x if ax == "x" else z
        m.set(x, 8, z, QUOIN if k % 2 else sl(BRICK)); m.set(x, 9, z, sl(BRICK)) if k % 2 else None
    for x in range(9, WX - 9):
        if abs(x - c) > 3:
            curtain(x, 38, "x")
            for z in (36, 37):
                m.set(x, 7, z, f"{CYP}_planks"); 
                if x % 4 == 0 and z == 36:
                    for y in range(1, 7):
                        m.set(x, y, z, POST)
    for z in range(20, 33):
        for x in (1, WX - 2):
            curtain(x, z, "z")
    # gate: passage five wide, arch, room above
    for x in range(c - 5, c + 6):
        for z in range(35, 41):
            k = abs(x - c)
            for y in range(1, 13):
                m.set(x, y, z, None if k <= 2 and y <= 5 else QUOIN if k == 5 and z in (35, 40) or y in (7, 12) else mix(RUBBLE, x, y, z) if k in (3, 4, 5) and y < 7 or y == 6 or y > 7 and (k == 5 or z in (35, 40)) else None)
    for z in (35, 40):
        arch(m, c, 5, z, 2); m.set(c, 6, z, CHIS)
        for x in (c - 3, c, c + 3):
            m.set(x, 9, z, PANE); m.set(x, 10, z, PANE)
    slab_roof(m, c - 5, 35, c + 5, 40, 13)
    for z in (36, 37):                                                    # doors to the walkway
        for y in (8, 9, 10):
            for x in (c - 5, c + 5):
                m.set(x, y, z, None)
    m.set(c - 1, 5, 37, d.lantern()); m.set(c + 1, 5, 37, d.lantern()); m.set(c, 11, 37, d.lantern()); m.set(c + 3, 8, 39, barrel()); m.set(c + 2, 8, 39, chest("north")); m.set(c - 3, 8, 39, MC + "fletching_table")
    # corner towers (tower() starts at the ground)
    for x0, x1 in ((0, 8), (WX - 9, WX - 1)):
        tower(m, x0, 33, x1, 41, 15, (5, 10))
        cx = (x0 + x1) // 2
        s = 1 if x0 == 0 else -1
        inn = x1 if s > 0 else x0
        for y in range(1, 6):
            for z in range(34, 41):
                pass
        for y in (1, 2, 3):
            m.set(cx, y, 33, None if y < 3 else CHIS)
        door(m, cx, 1, 33, "spruce", facing="north")
        for y in (8, 9):                                                  # from the walkway into the tower
            for z in (36, 37):
                m.set(inn, y, z, None)
        for z in (36, 37):
            m.set(inn, 7, z, QUOIN); m.set(inn - s, 7, z, f"{CYP}_planks"); m.set(inn - 2 * s, 6, z, st(CYP, "east" if s > 0 else "west")); m.set(inn - 2 * s, 7, z, None); m.set(inn - s, 6, z, f"{CYP}_planks")
        m.set(x1 - 1, 1, 40, barrel()); m.set(x1 - 1, 1, 39, chest("west")); m.set(x1 - 1, 6, 40, chest("north")); m.set(x0 + 1, 11, 40, barrel())
        m.set(cx, 4, 37, d.lantern()); m.set(cx, 9, 38, d.lantern()); m.set(cx, 14, 37, d.lantern())
        beacon(m, cx, 37, 17)
    # great hall on a terrace of three steps
    a0, b0, a1, b1, F = 9, 3, 39, 18, 3
    for x in range(a0 - 2, a1 + 3):
        for z in range(b0 - 2, b1 + 4):
            for y in range(0, F):
                e = x in (a0 - 2, a1 + 2) or z in (b0 - 2, b1 + 3)
                m.set(x, y, z, mix(DRY, x, y, z) if e else MC + "stone" if y < F - 1 else way(x, z))
    for i in range(2):
        for x in range(c - 5, c + 6):
            m.set(x, 1 + i, b1 + 5 - i, st(BRICK, "north")); m.set(x, 1, b1 + 4, QUOIN) if i == 1 else None
    m.fill(a0, F - 1, b0, a1, F - 1, b1, NS + "travertine_tiles")
    for y in range(F, F + 13):
        walls_box(m, a0, b0, a1, b1, y, y, RUBBLE if y < F + 6 else [PLASTER])
    masonry(m, a0, b0, a1, b1, F + 6, F + 6, [QUOIN]); masonry(m, a0, b0, a1, b1, F + 12, F + 12, [QUOIN])
    slab_roof(m, a0, b0, a1, b1, F + 13)
    for x in range(a0 + 3, a1 - 1, 4):
        for z in (b0, b1):
            for y in (F + 8, F + 9, F + 10):
                m.set(x, y, z, PANE)
            m.set(x, F + 11, z, CHIS)
            if abs(x - c) > 3:
                m.set(x, F + 3, z, PANE); m.set(x, F + 4, z, PANE)
    for z in range(b0 + 3, b1 - 1, 4):
        for x in (a0, a1):
            for y in (F + 8, F + 9, F + 10):
                m.set(x, y, z, PANE)
    for x in (c - 1, c, c + 1):
        door(m, x, F, b1, "spruce", hinge="left" if x < c else "right"); m.set(x, F + 2, b1, QUOIN); m.set(x, F + 3, b1, CHIS if x == c else QUOIN)
    # loggia over the terrace: arches below, gallery above
    for x in range(a0, a1 + 1):
        k = (x - a0) % 6
        for y in range(F, F + 6):
            m.set(x, y, b1 + 3, QUOIN if k == 0 else None)
        m.set(x, F + 4, b1 + 3, st(BRICK, "west", "top") if k == 1 else st(BRICK, "east", "top") if k == 5 else m.get(x, F + 4, b1 + 3)); m.set(x, F + 5, b1 + 3, QUOIN)
        for z in (b1 + 1, b1 + 2, b1 + 3):
            m.set(x, F + 6, z, NS + "travertine_tiles")
        m.set(x, F + 7, b1 + 3, wall(BRICK))
        if k == 0:
            for y in range(F + 7, F + 10):
                m.set(x, y, b1 + 3, wall(BRICK) if y > F + 7 else QUOIN)
        m.set(x, F + 10, b1 + 3, BEAM + "[axis=x]")
        for z in range(b1 + 1, b1 + 5):
            m.set(x, F + 11 if z < b1 + 3 else F + 10 if z == b1 + 4 else F + 11, z, sl(SLAB, "top" if z == b1 + 1 else "bottom") if z != b1 + 4 else sl(SLAB, "top"))
    m.set(c - 9, F + 6, b1 + 1, m.get(c - 9, F + 6, b1 + 1))
    door(m, c, F + 7, b1, "spruce"); m.set(c, F + 9, b1, PANE); m.set(c, F + 10, b1, PANE)
    for x in range(a0 + 3, a1, 6):
        m.set(x, F + 5, b1 + 2, d.lantern())
    # inside: open hall in the middle, galleries at both ends, the throne
    for x in range(a0 + 1, a1):
        for z in range(b0 + 1, b1):
            if x < c - 7 or x > c + 7 or z >= b1 - 3:
                m.set(x, F + 6, z, f"{CYP}_planks")
    for z in range(b0 + 1, b1 - 3):
        for x in (c - 8, c + 8):
            m.set(x, F + 7, z, fence(CYP))
    for x in range(c - 7, c + 8):
        m.set(x, F + 7, b1 - 3, fence(CYP))
    for x in (c - 8, c - 3, c + 3, c + 8):
        for z in (b0 + 5, b1 - 3):
            for y in range(F, F + 13):
                if m.get(x, y, z) in (AIR,) or y < F + 6:
                    if abs(x - c) == 8 or z == b1 - 3 or True:
                        m.set(x, y, z, QUOIN if y in (F, F + 5) else POST) if m.get(x, y, z) == AIR or y < F + 6 else None
    for x in (c - 8, c - 3, c + 3, c + 8):
        for z in range(b0 + 1, b1):
            put(m, x, F + 13, z, BEAM + "[axis=z]")
    for x in (c - 3, c + 3):
        light(m, x, F + 12, b0 + 9, 4) if m.get(x, F + 12, b0 + 9) == AIR else None
    light(m, c - 12, F + 5, b0 + 8, 1); light(m, c + 12, F + 5, b0 + 8, 1); light(m, c, F + 5, b1 - 2, 1)
    for x in (c - 12, c + 12):
        put(m, x, F + 13, b0 + 8, BEAM + "[axis=z]"); light(m, x, F + 12, b0 + 8, 2)
    for i in range(7):                                                    # stair in the west end, up towards the gable
        for z in (b0 + 1, b0 + 2):
            x = a0 + 8 - i
            for y in range(F + i + 1, F + i + 5):
                m.set(x, y, z, None)
            m.set(x, F + i, z, st(CYP, "west"))
            for y in range(F, F + i):
                m.set(x, y, z, f"{CYP}_planks")
    for x in range(a0 + 3, a0 + 8):
        m.set(x, F + 7, b0 + 3, fence(CYP))
    for y in range(F + 7, F + 9):
        m.set(a0 + 8, y, b0 + 1, fence(CYP)) if False else None
    for x in range(c - 4, c + 5):
        for z in range(b0 + 1, b0 + 4):
            m.set(x, F, z, st(BRICK, "north") if z == b0 + 3 else QUOIN)
    for x in range(c - 3, c + 4):
        for y in range(F + 1, F + 10):
            k = abs(x - c)
            m.set(x, y, b0 + 1, QUOIN if k == 3 else (CHIS if y == F + 9 else MC + ("cyan_wool" if k == 2 else "blue_wool")))
    for k in range(10):                                                   # two serpents in gold beside the seat
        y = F + 1 + k * 0.6
        for s in (-1, 1):
            m.set(c + s * (1 + (1 if k % 4 in (1, 2) else 0)), int(y) + 1, b0 + 1, GOLD)
    m.set(c, F + 1, b0 + 2, st(CYP, "north")); m.set(c - 1, F + 1, b0 + 2, QUOIN); m.set(c + 1, F + 1, b0 + 2, QUOIN); m.set(c - 1, F + 2, b0 + 2, GOLD); m.set(c + 1, F + 2, b0 + 2, GOLD); m.set(c, F + 6, b0 + 1, MC + "gold_block")
    for s in (-1, 1):
        m.set(c + 4 * s, F + 1, b0 + 1, QUOIN); m.set(c + 4 * s, F + 2, b0 + 1, campfire()); m.set(c + 6 * s, F, b0 + 1, SU + "urn")
        for x in (c + 10 * s, c + 12 * s, c + 14 * s):
            put(m, x, F, b1 - 1, [barrel(), chest("north"), SU + "urn"][abs(x - c) % 3])
        put(m, c + 11 * s, F, b0 + 6, sl(CYP, "top")); put(m, c + 12 * s, F, b0 + 6, sl(CYP, "top")); put(m, c + 11 * s, F + 1, b0 + 6, pot())
        for x in (c + 11 * s, c + 12 * s):
            put(m, x, F, b0 + 7, st(CYP, "south")); put(m, x, F, b0 + 5, st(CYP, "north"))
        bed(m, c + 13 * s, F + 7, b0 + 6, "blue" if s < 0 else "cyan"); put(m, c + 14 * s, F + 7, b0 + 6, chest("west" if s > 0 else "east")); put(m, c + 14 * s, F + 7, b0 + 9, MC + "bookshelf"); put(m, c + 14 * s, F + 7, b0 + 11, MC + "loom[facing=north]")
        banner(m, c + 5 * s, F + 5, b0 + 1, "blue" if s < 0 else "cyan", "south")
        put(m, c + 7 * s, F + 2, b0 + 1, SU + "sconce_wall[facing=south,lit=true]"); put(m, c + 11 * s, F + 3, b0 + 1, SU + "sconce_wall[facing=south,lit=true]") if s > 0 else None
    hearth_z = b0 + 9
    for x in (c - 1, c, c + 1):
        m.set(x, F - 1, hearth_z, QUOIN); m.set(x, F, hearth_z, campfire())
    for z in range(b0 + 4, b1):
        for x in (c - 1, c, c + 1):
            put(m, x, F, z, MC + ("blue" if x == c else "cyan") + "_carpet")
    # keep in the north-west, joined to the hall
    # court: cistern, cypresses, a liburna's ram as a trophy
    for s in (-1, 1):
        cypress(m, c + 14 * s, 25, 9); cypress(m, c + 18 * s, 27, 8)
        for y in (1, 2, 3):
            m.set(c + 7 * s, y, 27, QUOIN if y != 2 else NS + "polished_travertine")
        m.set(c + 7 * s, 4, 27, SU + "statue[facing=south,powered=false,waterlogged=false]")
        m.set(c + 6 * s, 1, 42, QUOIN); m.set(c + 6 * s, 2, 42, campfire()); banner(m, c + 4 * s, 9, 41, "blue" if s < 0 else "cyan", "south"); olive(m, c + 14 * s, 43)
    for x in range(c + 8, c + 13):
        for z in range(29, 33):
            e = x in (c + 8, c + 12) or z in (29, 32)
            m.set(x, 0, z, QUOIN if e else WATER); m.set(x, 1, z, sl(BRICK) if e else None)
    m.set(c - 10, 1, 31, BEAM + "[axis=x]"); m.set(c - 9, 1, 31, BEAM + "[axis=x]"); m.set(c - 8, 1, 31, MC + "raw_copper_block"); m.set(c - 8, 2, 31, MC + "cut_copper"); m.set(c - 7, 1, 31, st(MC + "cut_copper", "west", "top")); m.set(c - 9, 2, 31, f"{CYP}_planks"); m.set(c - 10, 2, 31, st(CYP, "east"))
    return m, (c, 1, WZ - 1)


def ship_shed():
    """Shed of the liburnae: a vault of beams over a slip with a finished galley, ropewalk, sails, the smith of the rams."""
    WX, WZ = 37, 29
    m = Model(WX, 24, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z))
    x0, z0, x1, z1 = 3, 2, 33, 14
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z == z0:
                k = x - x0 if z == z0 else z - z0
                for y in range(1, 8):
                    m.set(x, y, z, QUOIN if k % 5 == 0 or y == 7 else mix(RUBBLE, x, y, z) if y != 5 or k % 5 != 2 else PANE)
            elif z == z1 and (x - x0) % 10 == 0:
                for y in range(1, 8):
                    m.set(x, y, z, QUOIN)
        m.set(x, 7, z1, QUOIN)
        for z in (z0, z1):
            pass
    for x in range(x0, x1 + 1):
        for s, cx in ((0, 8), (0, 18), (0, 28)):
            if abs(x - cx) in (4,):
                m.set(x, 6, z1, st(BRICK, "west" if x < cx else "east", "top"))
    slab_roof(m, x0, z0, x1, z1, 8)
    for x in range(x0 + 5, x1, 5):
        for z in range(z0 + 1, z1):
            put(m, x, 8, z, BEAM + "[axis=z]")
        m.set(x, 7, 8, d.lantern())
    # galley on the slip along x
    L0, L1, zc = 7, 29, 8
    for x in range(L0, L1 + 1):
        t = (x - (L0 + L1) / 2) / ((L1 - L0) / 2)
        w = 2.4 * (1 - abs(t) ** 3)
        lift = int(round(2.2 * abs(t) ** 4))
        for dz in range(-3, 4):
            if abs(dz) <= w + 0.3:
                m.set(x, 2 + lift, zc + dz, f"{CYP}_planks")
                if abs(dz) > w - 0.8:
                    m.set(x, 3 + lift, zc + dz, BEAM + "[axis=x]" if (x % 5) else MC + "blue_wool"); m.set(x, 2 + lift, zc + dz, st(CYP, "north" if dz > 0 else "south", "top") if abs(dz) > 0 else f"{CYP}_planks")
        if abs(x - 18) % 5 == 0 and abs(t) < 0.9:
            for dz in (-1, 0, 1):
                m.set(x, 1, zc + dz, BEAM + "[axis=z]")
    for k, (x, y) in enumerate(((L1 + 1, 5), (L1 + 1, 6), (L1 + 2, 7))):
        m.set(x, y, zc, BEAM + "[axis=y]" if k < 2 else GOLD)
    m.set(L0 - 1, 3, zc, MC + "cut_copper"); m.set(L0 - 1, 2, zc, MC + "raw_copper_block"); m.set(L0 - 2, 2, zc, st(MC + "cut_copper", "east", "top"))
    m.set(L0 - 1, 5, zc, BEAM + "[axis=y]"); m.set(L0 - 1, 4, zc, BEAM + "[axis=y]")
    for i, x in enumerate(range(x0 + 1, x1, 3)):
        m.set(x, 1, z0 + 1, [barrel(), BEAM + "[axis=x]", MC + "white_wool", chest(), BEAM + "[axis=x]", MC + "cyan_wool"][i % 6]); m.set(x, 2, z0 + 1, [barrel("south"), BEAM + "[axis=x]", None, None, None, MC + "white_wool"][i % 6]) if i % 6 in (0, 1, 5) else None
    for i in range(3):                                                    # ladder on board
        m.set(18, 1 + i, zc + 3, f"{MC}ladder[facing=south,waterlogged=false]") if m.get(18, 1 + i, zc + 2) != AIR else None
    # yard: ropewalk, smith, stacks
    for x in range(4, 16):
        m.set(x, 1, 20, fence(CYP) if x in (4, 8, 12, 15) else None); m.set(x, 2, 20, MC + "tripwire[attached=false,disarmed=false,east=true,north=false,powered=false,south=false,west=true]" if False else MC + "chain[axis=x,waterlogged=false]" if x not in (4, 8, 12, 15) else fence(CYP))
    awning(m, 24, 18, 31, 22, 4, "blue"); m.set(25, 1, 19, MC + "blast_furnace[facing=south,lit=true]"); m.set(27, 1, 20, MC + "anvil[facing=east]"); m.set(29, 1, 19, MC + "water_cauldron[level=3]"); m.set(30, 1, 19, MC + "raw_copper_block"); m.set(30, 2, 19, MC + "cut_copper"); m.set(26, 1, 19, MC + "smithing_table")
    for x in range(5, 11):
        for k, (dz, y) in enumerate(((0, 1), (1, 1), (2, 1), (0.5, 2))):
            m.set(x, y, 24 + int(dz), BEAM + "[axis=x]" if k % 2 else CY + "_log[axis=x]")
    for s in (-1, 1):
        m.set(c + 3 * s, 1, 26, QUOIN); m.set(c + 3 * s, 2, 26, campfire())
    m.set(33, 1, 25, barrel()); m.set(33, 1, 24, barrel()); m.set(33, 2, 24, barrel("west")); m.set(32, 1, 25, MC + "white_wool")
    return m, (c, 1, WZ - 1)


def market():
    """Market under arcades on three sides, a tower with a sundial, booths in the middle."""
    WX, WZ = 37, 25
    m = new(WX, 24, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z))
    def side(x0, z0, x1, z1, axis, back):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                k = x - x0 if axis == "x" else z - z0
                b = z == z0 if back == "n" else x == x0 if back == "w" else x == x1
                f = z == z1 if back == "n" else x == x1 if back == "w" else x == x0
                e = x in (x0, x1) if axis == "x" else z in (z0, z1)
                for y in range(1, 6):
                    if b or e:
                        m.set(x, y, z, QUOIN if y == 5 or (b or f) and e else mix(RUBBLE, x, y, z))
                    elif f:
                        m.set(x, y, z, QUOIN if k % 4 == 0 or y == 5 else st(BRICK, ("west" if k % 4 == 1 else "east") if axis == "x" else ("north" if k % 4 == 1 else "south"), "top") if y == 4 and k % 4 in (1, 3) else None)
        slab_roof(m, x0, z0, x1, z1, 6, axis=axis)
    side(3, 2, 33, 7, "x", "n"); side(2, 10, 7, 21, "z", "w"); side(29, 10, 34, 21, "z", "e")
    G = [SU + "urn", pot(), SU + "urn", barrel(), barrel("south"), MC + "raw_iron_block", MC + "iron_block", SU + "sack[open=false]", MC + "wet_sponge", barrel(), MC + "blue_wool", MC + "white_wool", MC + "cyan_wool", chest(), pot()]
    for i, x in enumerate(range(4, 33)):
        if (x - 3) % 4:
            m.set(x, 1, 3, G[i % len(G)]); 
        if (x - 3) % 4 == 2 and x != c:
            m.set(x, 1, 6, f"{CYP}_planks"); m.set(x, 2, 6, pot() if i % 3 else MC + "cyan_carpet"); spot(m, SELL, x, 1, 5, "south"); spot(m, BUY, x, 1, 8, "north"); m.set(x, 5, 5, d.lantern()) if m.get(x, 6, 5) != AIR else None
    for s, bx, fx, look in ((-1, 3, 6, "east"), (1, 33, 30, "west")):
        for i, z in enumerate(range(11, 21)):
            m.set(bx, 1, z, G[(i * 2 + (3 if s > 0 else 8)) % len(G)]) if (z - 10) % 4 else None
            if (z - 10) % 4 == 2:
                m.set(fx, 1, z, f"{CYP}_planks"); m.set(fx, 2, z, pot()); spot(m, SELL, fx - (1 if s < 0 else -1), 1, z, look); spot(m, BUY, fx + (3 if s < 0 else -3), 1, z, OPP[look])
    booth(m, 11, 12, [SU + "urn", SU + "urn", pot()], "blue"); booth(m, 21, 12, [barrel(), MC + "wet_sponge", barrel("south")], "cyan")
    m.set(c, 1, 18, QUOIN); m.set(c, 2, 18, CHIS); m.set(c, 3, 18, d.lantern(False)); spot(m, TALK, c - 1, 1, 20, "east"); spot(m, TALK, c + 1, 1, 20, "west"); olive(m, 11, 21); olive(m, 24, 21)
    return m, (c, 1, WZ - 1)


def shield_house():
    """Tower house of the shield bearers: two towers joined by a hall with beds in two rows, armoury, court with butts."""
    WX, WZ = 37, 29
    m = Model(WX, 30, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); ground(m, 1, 12, WX - 2, WZ - 1, [MC + "gravel", MC + "dirt_path", NS + "cobbled_travertine", MC + "coarse_dirt"])
    a0, b0, a1, b1 = 8, 3, 28, 11
    m.fill(a0, 0, b0, a1, 0, b1, f"{CYP}_planks")
    for y in range(1, 11):
        walls_box(m, a0, b0, a1, b1, y, y, RUBBLE if y < 6 else [PLASTER])
    m.fill(a0 + 1, 5, b0 + 1, a1 - 1, 5, b1 - 1, f"{CYP}_planks"); masonry(m, a0, b0, a1, b1, 5, 5, [QUOIN])
    slab_roof(m, a0, b0, a1, b1, 11)
    portal(m, c, b1); 
    for x in range(a0 + 3, a1 - 1, 3):
        for z in (b0, b1):
            m.set(x, 7, z, PANE); m.set(x, 8, z, PANE); m.set(x, 3, z, PANE) if abs(x - c) > 1 else None
    for x0, x1 in ((1, 8), (28, 35)):
        tower(m, x0, 2, x1, 10, 13, (5, 9))
        cx = (x0 + x1) // 2
        s = 1 if x0 == 1 else -1
        inn = x1 if s > 0 else x0
        door(m, inn, 1, 8, "spruce", facing="east" if s > 0 else "west"); m.set(inn, 3, 8, QUOIN)
        door(m, inn, 6, 8, "spruce", facing="east" if s > 0 else "west"); m.set(inn, 8, 8, QUOIN)
        for y in (4, 8, 12):
            m.set(cx, y, 6, d.lantern())
        beacon(m, cx, 6, 15); m.set(x1 - 1, 1, 9, barrel()) if s > 0 else m.set(x0 + 1, 1, 9, barrel()); m.set(cx, 1, 9, chest("north")); m.set(cx + 1, 1, 9, chest("north")); m.set(cx, 6, 9, barrel()); m.set(cx, 10, 9, MC + "fletching_table")
    for i, x in enumerate(range(a0 + 2, a1 - 1, 2)):
        bed(m, x, 1, b0 + 1, ("blue", "cyan", "white")[i % 3]) if abs(x - c) > 0 else None; bed(m, x, 6, b0 + 1, ("cyan", "white", "blue")[i % 3])
        if 3 < i:
            bed(m, x, 6, b1 - 1, ("white", "blue", "cyan")[i % 3], "south") if x < a1 - 2 else None
    for x in range(a0 + 5, a1 - 2, 5):
        m.set(x, 4, 7, d.lantern()); m.set(x, 10, 7, d.lantern()); [put(m, x, 11, z, BEAM + "[axis=z]") for z in range(b0 + 1, b1)]
    table(m, c - 5, 8, 1); table(m, c + 5, 8, 1); m.set(a0 + 1, 1, b1 - 1, MC + "smithing_table"); m.set(a0 + 2, 1, b1 - 1, barrel()); m.set(a1 - 1, 1, b1 - 1, barrel()); m.set(a1 - 2, 1, b1 - 1, chest("north"))
    drystone(m, 1, 12, WX - 2, WZ - 2, gap={(x, WZ - 2) for x in range(c - 2, c + 3)} | {(x, 12) for x in range(0, WX)}, h=2)
    for s in (-1, 1):
        for y in range(1, 6):
            m.set(c + 3 * s, y, WZ - 2, QUOIN)
        m.set(c + 3 * s, 6, WZ - 2, campfire())
    for i, x in enumerate((6, 10, 14)):
        m.set(x, 1, 16, fence(CYP)); m.set(x, 2, 16, MC + ("target" if i % 2 else "hay_block[axis=y]")); m.set(x, 3, 16, MC + "carved_pumpkin[facing=south]") if i % 2 == 0 else None
    awning(m, 25, 16, 32, 20, 4, "blue"); m.set(26, 1, 17, MC + "grindstone[face=floor,facing=south]"); m.set(28, 1, 17, MC + "anvil[facing=east]"); m.set(30, 1, 17, barrel()); m.set(31, 1, 17, barrel()); olive(m, 7, 23); olive(m, 28, 24); m.set(c, 0, 20, QUOIN)
    return m, (c, 1, WZ - 1)


def rock_walls():
    out = {}
    for k, (m, off) in gal.murus_walls().items():
        for p, b in list(m.blocks.items()):
            x, y, z = p
            if y > 0 and (b in gal.RUBBLE or b.startswith("minecraft:oak_log[axis=") and b != MC + "oak_log[axis=y]"):
                b = mix(DRY if y < 4 else RUBBLE, x, y, z)
            b = b.replace("minecraft:oak_", CYP + "_").replace("minecraft:stripped_oak_", NS + "stripped_cypress_").replace("minecraft:stripped_spruce_", NS + "stripped_cypress_").replace("minecraft:spruce_", CYP + "_")
            if "_wall[" in b:
                b = b.replace("minecraft:cobblestone_wall", NS + "travertine_brick_wall")
            else:
                b = b.replace("minecraft:cobblestone_", NS + "travertine_brick_")
            b = b.replace(gal.REED2 + "_", SLAB2 + "_").replace(gal.REED + "_", SLAB + "_").replace("minecraft:green_wall_banner", "minecraft:blue_wall_banner").replace("minecraft:yellow_wall_banner", "minecraft:cyan_wall_banner").replace("minecraft:green_bed", "minecraft:blue_bed")
            b = b.replace(gal.DAUB, PLASTER) if b in (gal.DAUB,) else b
            m.blocks[p] = b
        out[k] = (m, off)
    return out


# ------------------------------------------------------------------ the wonder

def serpents():
    """Kadmos and Harmonia: a round tomb on a rock of three ledges, two serpents wound round it, their necks reared over the way to
    the door, a bowl of fire between their heads. A stair in the rock leads from the tomb to the fire."""
    N = 113
    m = Model(N, 96, N)
    c = N // 2
    rnd = random.Random(3)
    ROCK = [NS + "travertine", NS + "cobbled_travertine", NS + "travertine", MC + "calcite", NS + "mossy_cobbled_travertine", NS + "travertine"]
    def rockr(a, base):
        return base + 1.6 * math.sin(a * 3 + 1) + 1.1 * math.sin(a * 7 + base)
    for x in range(N):
        for z in range(N):
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, mix([GRASS, GRASS, MC + "coarse_dirt", GRASS, NS + "cobbled_travertine", GRASS, GRASS], x, 0, z) if q > 30 else NS + "travertine")
            a = math.atan2(z - c, x - c)
            h = 0
            for base, top in ((31, 4), (24, 9), (17, 15)):
                if q <= rockr(a, base):
                    h = top
            if h and q < 31:
                edge = min(abs(q - rockr(a, b)) for b in (31, 24, 17))
                h2 = h - (1 if (x * 7 + z * 13) % 5 == 0 and edge < 2 else 0)
                for y in range(1, h2 + 1):
                    m.set(x, y, z, mix(ROCK, x, y, z))
                if (x * 5 + z * 3) % 6 == 0 and h < 15:
                    m.set(x, h2, z, GRASS); m.set(x, h2 + 1, z, MC + ("short_grass" if x % 2 else "fern"))
    # round tomb on top: drum with half columns, dome of slabs
    T = 16
    for x in range(c - 13, c + 14):
        for z in range(c - 13, c + 14):
            q = math.hypot(x - c, z - c)
            a = math.atan2(z - c, x - c)
            if q <= 13.4:
                m.set(x, T - 1, z, way(x, z))
                for y in range(T, T + 22):
                    m.set(x, y, z, None)
            for y in range(T, T + 11):
                if 8.0 < q <= 9.8:
                    col = int((a + math.pi) / (2 * math.pi) * 24) % 2
                    m.set(x, y, z, QUOIN if y in (T, T + 10) or col else NS + "polished_travertine")
                elif 9.8 < q <= 10.9 and y in (T, T + 10):
                    m.set(x, y, z, QUOIN)
            if q <= 10.9:
                hd = 10.9 - q
                y = T + 11 + int(math.sqrt(max(0, 10.9 ** 2 - q * q)) * 0.75)
                for k in range(3):
                    m.set(x, y - k, z, NS + "travertine_tiles" if k else (MC + "cut_copper" if False else NS + "travertine_tiles")) if y - k >= T + 11 else None
    for z in range(c + 7, c + 12):                                        # door
        for x in range(c - 2, c + 3):
            for y in range(T, T + 6):
                m.set(x, y, z, None if abs(x - c) <= 1 and y < T + 4 else QUOIN if z in (c + 9, c + 10) or abs(x - c) == 2 else m.get(x, y, z)) if z < c + 11 else None
    m.set(c, T + 4, c + 10, CHIS); m.set(c, T + 5, c + 11, GOLD) if False else None
    for s in (-1, 1):
        m.set(c + 2 * s, T + 2, c + 11, SU + "sconce_wall[facing=south,lit=true]")
    # stair from the south up the three ledges
    top_steps = 15
    for i in range(2 * top_steps + 1):
        z = c + 12 + 2 * top_steps - i
        y = i // 2
        for x in range(c - 3, c + 4):
            for q in range(y + 1, y + 8):
                m.set(x, q, z, None) if q > y else None
            for q in range(1, y + 1):
                m.set(x, q, z, QUOIN if abs(x - c) == 3 else mix(ROCK, x, q, z))
            if i % 2 and y < top_steps:
                m.set(x, y + 1, z, sl(BRICK) if abs(x - c) < 3 else QUOIN)
            elif y:
                m.set(x, y, z, QUOIN if abs(x - c) == 3 else NS + "travertine_tiles")
            if abs(x - c) == 3:
                m.set(x, y + 1 + i % 2, z, wall(BRICK) if i % 4 == 0 else sl(BRICK)) if y + 1 + i % 2 <= T + 1 else None
    # inside: two sarcophagi side by side, gifts, lamp
    for x in range(c - 8, c + 9):
        for z in range(c - 8, c + 9):
            if math.hypot(x - c, z - c) <= 8.0:
                m.set(x, T - 1, z, NS + "travertine_tiles" if (x + z) % 2 else MC + "blue_terracotta" if math.hypot(x - c, z - c) > 6.5 else NS + "polished_travertine")
    for s in (-1, 1):
        for z in range(c - 4, c):
            m.set(c + 2 * s, T, z, NS + "polished_travertine"); m.set(c + 2 * s, T + 1, z, sl(BRICK)) if z not in (c - 4,) else m.set(c + 2 * s, T + 1, z, GOLD)
        for i, (dx, dz) in enumerate(((7, -1), (6, -4), (4, -6), (7, 2), (6, 4))):
            m.set(c + dx * s, T, c + dz, [chest("west" if s > 0 else "east"), MC + "gold_block", SU + "urn", pot(), MC + "raw_gold_block"][i])
        m.set(c + 5 * s, T, c + 5, QUOIN); m.set(c + 5 * s, T + 1, c + 5, campfire())
        m.set(c + 7 * s, T + 4, c, SU + "sconce_wall[facing=%s,lit=true]" % ("west" if s > 0 else "east")) if m.get(c + 8 * s, T + 4, c) == AIR and m.get(c + 9 * s, T + 4, c) == AIR else m.set(c + 8 * s, T + 4, c, SU + "sconce_wall[facing=%s,lit=true]" % ("west" if s > 0 else "east"))
    m.set(c, T, c - 7, chest()); m.set(c, T, c - 3, MC + "candle[candles=4,lit=true,waterlogged=false]")
    light(m, c, T + 17, c, 5) if m.get(c, T + 18, c) != AIR else light(m, c, T + 16, c, 5)
    # the serpents
    SK = {-1: ([MC + "oxidized_cut_copper", MC + "oxidized_copper", MC + "oxidized_cut_copper"], MC + "dark_prismarine"), 1: ([MC + "prismarine_bricks", MC + "prismarine", MC + "prismarine_bricks"], MC + "dark_prismarine")}
    for s in (-1, 1):
        main, dark = SK[s]
        pts = []
        n = 170
        # one and a half turns from the tail (front) up round the rock, the two mirror each other
        for i in range(n + 1):
            t = i / n
            a = math.pi / 2 - s * (0.62 + 2 * math.pi * 0.80 * t)
            r = 37 - 9 * t + 1.5 * math.sin(t * 20)
            y = 1.6 + 2.2 * min(1, t * 3) + 9.5 * t ** 1.6
            pts.append((c + r * math.cos(a), y, c + r * math.sin(a), 0.6 + 3.1 * min(1, t * 3.0) ** 0.8))
        x0, y0, z0, r0 = pts[-1]
        # neck: from the flank up and forward over the stair, then the head bends inwards
        s = -s                                                            # it has come round to the other side
        ctrl = [(x0, y0, z0), (c + s * 15, 14, c + 33), (c + s * 26, 36, c + 24), (c + s * 17, 53, c + 20), (c + s * 9, 52, c + 20)]
        def bez(t):
            P = [list(p) for p in ctrl]
            while len(P) > 1:
                P = [[P[i][k] * (1 - t) + P[i + 1][k] * t for k in range(3)] for i in range(len(P) - 1)]
            return P[0]
        for i in range(1, 41):
            t = i / 40
            x, y, z = bez(t)
            pts.append((x, y, z, 3.7 - 1.0 * t + (1.1 * math.exp(-((t - 0.72) / 0.12) ** 2))))
        for i in range(1, len(pts)):
            a_, b_ = pts[i - 1], pts[i]
            seg = i
            def g(x, y, z, seg=seg):
                k = (seg // 3)
                if k % 4 == 0:
                    return dark
                return main[(x + y * 2 + z) % 3] if (x * 3 + y + z * 5) % 37 else MC + "gold_block"
            capsule(m, a_[:3], b_[:3], a_[3], b_[3], g)
        # head: wedge looking at the other one, jaws open, crest, eyes, tongue
        hx, hy, hz = c + s * 9, 52, c + 20
        for k in range(9):
            w = 3.2 - 0.26 * k if k > 2 else 2.9 + 0.1 * k
            x = hx - s * (k - 1)
            for dz in range(-4, 5):
                if abs(dz) <= w:
                    for dy in range(0, 4):
                        if dy <= 3 - (k // 4) - (abs(dz) > w - 1):
                            m.set(int(x), hy + dy, hz + dz, dark if dy == 3 - (k // 4) - (abs(dz) > w - 1) else main[(k + dz) % 3])
                    low = hy - 1 - (k + 1) // 3
                    if abs(dz) <= w - 0.6:
                        m.set(int(x), low, hz + dz, main[(k + dz) % 3]); m.set(int(x), low - 1, hz + dz, dark) if k < 5 else None
                        for q in range(low + 1, hy):
                            m.set(int(x), q, hz + dz, main[1] if k < 2 else None)
        for dz in (-2, 2):
            m.set(int(hx - s * 7), hy - 1, hz + dz, MC + "quartz_block"); 
        for dz in (-3, 3):
            m.set(int(hx - s * 2), hy + 2, hz + dz, MC + "sea_lantern"); m.set(int(hx - s * 3), hy + 2, hz + dz, MC + "gold_block")
        for k in range(5):                                                # golden crest
            m.set(int(hx + s * (k - 1)), hy + 4, hz, MC + "gold_block"); m.set(int(hx + s * (k)), hy + 5, hz, MC + "gold_block") if k < 3 else None
        for k in range(4, 8):
            m.set(int(hx - s * k), hy - 2 + 0, hz, MC + "red_wool") if m.get(int(hx - s * k), hy - 2, hz) == AIR else None
    # eternal fire between and below the heads, on a slender column over the stair's foot
    bz = c + 20
    for y in range(1, 42):
        pass
    for s in (-1, 1):                                                     # two piers and a bridge carry the bowl
        for y in range(1, 34):
            for dx in (0, 1):
                for dz in (-1, 0, 1):
                    x = c + s * (6 + dx)
                    m.set(x, y, bz + dz, QUOIN if y % 6 == 0 else NS + "polished_travertine") if m.get(x, y, bz + dz) == AIR or y > 14 else None
    for x in range(c - 7, c + 8):
        k = abs(x - c)
        for dz in (-1, 0, 1):
            m.set(x, 34, bz + dz, QUOIN); m.set(x, 33, bz + dz, st(BRICK, "west" if x < c else "east", "top") if k == 5 else m.get(x, 33, bz + dz))
        m.set(x, 35, bz - 1, wall(BRICK)) if k > 3 else None; m.set(x, 35, bz + 1, wall(BRICK)) if k > 3 else None
    for y in range(35, 42):
        r = 1.2 if y < 37 else 1.2 + (y - 37) * 0.9
        for dx in range(-6, 7):
            for dz in range(-6, 7):
                q = math.hypot(dx, dz)
                if q <= r:
                    m.set(c + dx, y, bz + dz, GOLD if y > 39 and q > r - 1.1 else MC + "netherrack" if y == 41 else QUOIN)
                    if y == 41 and q <= r - 1.1:
                        m.set(c + dx, y, bz + dz, MC + "magma_block" if (dx + dz) % 2 else MC + "shroomlight"); m.set(c + dx, y + 1, bz + dz, MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]") if (dx * dz) % 2 == 0 else None
    # the way and olive trees, cypresses round about
    for x in range(c - 3, c + 4):
        for z in range(c + 43, N):
            m.set(x, 0, z, way(x, z))
    for i in range(18):
        a = math.pi / 2 + 0.35 + i * (2 * math.pi - 0.7) / 17
        r = 49 + (i % 3) * 2
        x, z = int(round(c + r * math.cos(a))), int(round(c + r * math.sin(a)))
        if 2 < x < N - 3 and 2 < z < N - 3 and m.get(x, 1, z) == AIR:
            cypress(m, x, z, 9 + i % 3) if i % 3 else olive(m, x, z)
    for s in (-1, 1):
        for z in (c + 46, c + 52):
            for y in (1, 2, 3):
                m.set(c + 5 * s, y, z, QUOIN if y != 2 else NS + "polished_travertine")
            m.set(c + 5 * s, 4, z, campfire())
    return m, (c, 1, N - 1)


PIECES = {"wonder/serpents": serpents, "capital/agora": agora, "capital/olives": olives, "capital/castle": castle, "capital/ship_shed": ship_shed, "capital/market": market, "capital/shield_house": shield_house}
PIECES.update({f"capital/{k}": (lambda k=k: corner(k)) for k in ("serpent_stone", "cistern", "beacon", "bench", "boat")})

if __name__ == "__main__":
    save(PIECES, rock_walls, "illyria")
