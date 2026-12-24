"""Marobudum, capital of the Germanic tribes (docs/systeme/hauptstaedte.md): the ring of the assembly, the king's hall with painted
gables behind a palisade, hall of the retinue, traders' yard, paddock of the white horses, the rampart of earth and staves, and
in the country the wonder: the oak of thunder, seventy blocks high, with a stair inside its trunk, a lodge among the boughs and
a spring under its roots.

    python3 tools/roma/capital_germania.py [part of a name ...]

Front = south (+z), anchor = front centre on the ground. Squares carry spots for the townspeople, see squares.py.
"""
import math, sys
import peoples_germania as g
from peoples_germania import *
from capital_graecia import capsule
from capital_gallia import save, light, clump
from peoples_gallia import close_up
import capital_gallia as gal
from squares import new, spot, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK, toward

GOLD = "rebuildrome:gilded_stone"
WATER = MC + "water[level=0]"
LEAF = MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]"
WOOD = MC + "oak_wood[axis=y]"
WAY = [MC + "gravel", MC + "dirt_path", MC + "cobblestone", MC + "dirt_path"]
MEADOW = [GRASS, GRASS, GRASS, GRASS, MC + "moss_block", GRASS, GRASS]
DO_LOG = MC + "stripped_dark_oak_log"


def way(x, z):
    return mix(WAY, x, 0, z)


# ------------------------------------------------------------------ squares

def agora():
    """The ring of the assembly: seat stones round the fire, the stone of the judge under a lime tree, posts of the gods, the drum,
    traders at the edge."""
    n = 37
    m = new(n, 22, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, way(x, z) if q < 3 or 9.5 < q < 12.5 or min(abs(x - c), abs(z - c)) < 2 and q > 9 or max(abs(x - c), abs(z - c)) > c - 2 else mix(YARD, x, 0, z) if q < 9.5 else mix(MEADOW, x, 0, z))
    for x in range(c - 1, c + 2):                                         # great fire
        for z in range(c - 1, c + 2):
            m.set(x, 0, z, MC + "cobblestone"); m.set(x, 1, z, campfire() if (x + z) % 2 == 0 else sl(MC + "cobblestone"))
    m.set(c, 1, c, MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
    for i in range(24):                                                   # seats, two rings, open on the ways
        a = 2 * math.pi * (i + 0.5) / 24
        for r in (6, 8.4):
            x, z = c + int(round(r * math.cos(a))), c + int(round(r * math.sin(a)))
            if min(abs(x - c), abs(z - c)) < 2 or z < c - 4 and abs(x - c) < 5:
                continue
            look = ("west" if x > c else "east") if abs(x - c) > abs(z - c) else ("north" if z > c else "south")
            if m.get(x, 1, z) == AIR:
                m.set(x, 1, z, st(MC + "mossy_cobblestone" if i % 3 else MC + "cobblestone", OPP[look])); spot(m, SIT, x, 1, z, look) if i % 2 == 0 else None
    # judge's stone and the lime tree in the north
    for x in range(c - 3, c + 4):
        for z in range(c - 11, c - 6):
            e = abs(x - c) == 3 or z == c - 7
            m.set(x, 1, z, sl(MC + "mossy_cobblestone") if e else mix(BOULDER, x, 1, z))
    m.set(c, 2, c - 9, st(MC + "cobblestone", "north")); m.set(c - 1, 2, c - 9, mix(BOULDER, 1, 1, 1)); m.set(c + 1, 2, c - 9, mix(BOULDER, 2, 1, 1)); m.set(c, 2, c - 10, MC + "cobblestone"); m.set(c, 3, c - 10, MC + "chiseled_stone_bricks")
    spot(m, SIT, c, 2, c - 9, "south"); spot(m, TALK, c - 2, 1, c - 5, "north"); spot(m, TALK, c + 2, 1, c - 5, "north")
    gal.great_oak(m, c, 4, 8, 6)
    for i, (x, z) in enumerate(((c - 6, c - 9), (c + 6, c - 9), (c - 12, c + 3), (c + 12, c + 3), (c - 5, c + 13), (c + 5, c + 13))):
        god_post(m, x, z, 5 + i % 2); m.set(x, 1, z + 1, MC + "candle[candles=2,lit=true,waterlogged=false]") if i % 2 else m.set(x, 1, z + 1, pot())
    spot(m, PRAY, c - 12, 1, c + 6, "north")
    # drum and horns
    for y in (1, 2):
        m.set(c + 7, y, c - 5, barrel("up")); 
    m.set(c + 7, 3, c - 5, MC + "brown_carpet")
    # traders: furs, amber, iron, mead
    for i, (x, z) in enumerate(((3, 4), (n - 9, 4), (3, n - 9), (n - 9, n - 9))):
        shed(m, x, z, x + 5, z + 3, h=3, back="staves", over=1)
        G = [[MC + "brown_wool", MC + "white_wool", barrel()], [MC + "honeycomb_block", pot(), MC + "honey_block"], [MC + "raw_iron_block", MC + "anvil[facing=south]", MC + "iron_block"], [barrel(), barrel("south"), SU + "sack[open=false]"]][i]
        for k in range(3):
            m.set(x + 1 + k, 1, z + 1, G[k]); m.set(x + 1 + k, 1, z + 3, STAVES); put(m, x + 1 + k, 2, z + 3, [MC + "brown_carpet", pot(), MC + "white_carpet"][(i + k) % 3])
        spot(m, SELL, x + 2, 1, z + 2, "south"); spot(m, BUY, x + 2, 1, z + 5, "north")
        m.set(x + 4, 3, z + 2, d.lantern()) if m.get(x + 4, 4, z + 2) != AIR else None
    spot(m, PLAY, c + 6, 1, c + 11, "west"); spot(m, VIEW, c, 1, c + 5, "north")
    return m, (c, 1, n - 1)


def paddock():
    """Paddock of the white horses nobody may ride, with their shelter, a trough and a birch grove."""
    WX, WZ = 25, 23
    m = new(WX, 14, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, mix(MEADOW, x, 0, z) if z < 18 else way(x, z) if abs(x - c) < 2 else GRASS)
    for x in range(2, WX - 2):
        for z in (2, 17):
            m.set(x, 1, z, fence(SP) if x % 4 else BARE); m.set(x, 2, z, fence(SP)) if x % 4 == 0 else None
    for z in range(2, 18):
        for x in (2, WX - 3):
            m.set(x, 1, z, fence(SP) if z % 4 else BARE)
    m.set(c, 1, 17, f"{SP}_fence_gate[facing=south,in_wall=false,open=true,powered=false]")
    shed(m, 4, 4, 11, 7, h=3, back="staves"); m.set(5, 1, 5, SU + "fodder[layers=5]"); m.set(7, 1, 5, HAY % "y"); m.set(8, 1, 5, HAY % "x"); m.set(10, 1, 5, SU + "fodder[layers=6]")
    m.set(15, 1, 8, MC + "water_cauldron[level=3]"); m.set(16, 1, 8, MC + "water_cauldron[level=3]"); m.set(14, 1, 17, f"{SP}_fence_gate[facing=south,in_wall=false,open=true,powered=false]"); hay_barrack(m, 18, 5)
    for x, z in ((20, 12), (17, 14), (6, 13), (4, 20), (21, 20)):
        birch(m, x, z, 6)
    god_post(m, c - 4, 20, 5); god_post(m, c + 4, 20, 5)
    spot(m, VIEW, c - 2, 1, 19, "north"); spot(m, VIEW, c + 2, 1, 19, "north"); spot(m, PRAY, c, 1, 20, "north")
    return m, (c, 1, WZ - 1)


def corner(kind):
    """Little squares between the houses."""
    n = {"picture_stone": 7, "post": 7, "fire": 9, "hives": 9, "spring": 9}[kind]
    m = new(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, mix(YARD, x, 0, z) if (x + z * 2) % 5 else GRASS)
    if kind == "picture_stone":                                              # a picture stone: waves and a ship cut into it, no letters
        for x in (c - 1, c, c + 1):
            for y in range(1, 6):
                if y < 5 or x == c:
                    m.set(x, y, 2, MC + ("chiseled_stone_bricks" if x == c and y in (2, 4) else "stone"))
        m.set(c, 1, 3, pot()); m.set(c - 1, 1, 3, MC + "candle[candles=2,lit=true,waterlogged=false]"); birch(m, 1, 1, 5); spot(m, VIEW, c, 1, 5, "north")
    elif kind == "post":
        god_post(m, c, 2, 7); god_post(m, 1, 3, 4); god_post(m, n - 2, 3, 4); m.set(c, 1, 3, MC + "cobblestone"); m.set(c, 2, 3, MC + "candle[candles=3,lit=true,waterlogged=false]"); spot(m, PRAY, c, 1, 5, "north")
    elif kind == "fire":
        for x in range(c - 1, c + 2):
            for z in range(c - 1, c + 2):
                m.set(x, 0, z, MC + "cobblestone"); m.set(x, 1, z, sl(MC + "cobblestone") if (x, z) != (c, c) else campfire())
        for dx, dz, a, look in ((-3, 0, "z", "east"), (3, 0, "z", "west"), (0, -3, "x", "south"), (0, 3, "x", "north")):
            for k in (-1, 0, 1):
                m.set(c + dx + (k if a == "x" else 0), 1, c + dz + (k if a == "z" else 0), st(SP, OPP[look]))
            spot(m, SIT, c + dx, 1, c + dz, look)
        woodpile(m, 1, 2, 1); m.set(n - 2, 1, 1, barrel())
    elif kind == "hives":
        for x in (1, 3, 5):
            m.set(x, 1, 1, MC + "cobblestone"); m.set(x, 2, 1, MC + "bee_nest[facing=south,honey_level=%d]" % (x % 5))
        for x in range(1, n - 1):
            for z in (3, 4, 5):
                m.set(x, 0, z, GRASS); m.set(x, 1, z, MC + ("cornflower", "oxeye_daisy", "short_grass", "allium")[(x * 3 + z) % 4])
        m.set(n - 2, 1, 1, barrel()); spot(m, TALK, 2, 1, n - 2, "east"); spot(m, TALK, 4, 1, n - 2, "west")
    else:
        for x in range(c - 2, c + 3):
            for z in range(c - 2, c + 2):
                e = abs(x - c) == 2 or z in (c - 2, c + 1)
                m.set(x, 0, z, mix(BOULDER, x, 0, z) if e else WATER); m.set(x, 1, z, sl(MC + "mossy_cobblestone") if e and (x + z) % 2 else None)
        for x in (c - 1, c, c + 1):
            m.set(x, 1, c - 2, mix(BOULDER, x, 1, 0)); m.set(x, 2, c - 2, mix(BOULDER, x, 2, 0) if x == c else None)
        spot(m, WET, c, 1, c + 2, "north"); m.set(1, 1, n - 2, pot()); birch(m, n - 2, 1, 6); spot(m, TALK, 1, 1, c, "east")
    return m, (c, 1, n - 1)


# ------------------------------------------------------------------ halls

def long_roof_house(m, x0, z0, x1, z1, eave, kind, horses=True, hips=2, over=2, axis="x"):
    m.fill(x0, 0, z0, x1, 0, z1, STAVES); masonry(m, x0, z0, x1, z1, 0, 0, BOULDER)
    m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, STAVES)
    hull(m, x0, z0, x1, z1, 1, eave + 1, kind, post=DARK)
    return thatch(m, x0, z0, x1, z1, eave + 1, over=over, hips=hips, horses=horses, axis=axis)


def kings_hall():
    """Court of the king: palisade with a tall gate, guest house and store for the booty, the great hall under a roof with gilded horse
    heads, a fire twenty blocks long, tables for a hundred, the seat of the king under wolf skins."""
    WX, WZ = 49, 47
    m = Model(WX, 38, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    for x in range(1, WX - 1):
        for z in range(20, WZ):
            m.set(x, 0, z, way(x, z) if abs(x - c) < 3 or z < 23 else mix(YARD, x, 0, z))
    x0, z0, x1, z1 = 4, 3, 44, 18
    top = long_roof_house(m, x0, z0, x1, z1, 6, "staves", hips=2)
    zm = (z0 + z1) // 2
    for x in range(x0 + 1, x1):                                           # painted band below the eaves
        for z in (z0, z1):
            if m.get(x, 6, z) in (LOG, BARE):
                m.set(x, 6, z, RED if x % 2 else OCHRE); m.set(x, 7, z, LIME if m.get(x, 7, z) in (LOG, BARE) else m.get(x, 7, z))
    louver(m, c - 9, c + 9, zm, top) if m.get(c, top, zm) != AIR else None
    for x in range(x0 + 2, x1 - 1, 4):                                    # raking posts carry the thrust
        for z, f in ((z0 - 1, "south"), (z1 + 1, "north")):
            if abs(x - c) > 6 or f == "south":
                m.set(x, 0, z, MC + "cobblestone"); m.set(x, 1, z, DARK); m.set(x, 2, z, DARK); m.set(x, 3, z, DARK); put(m, x, 4, z, st(DO, f)); put(m, x, 5, z, st(DO, f)) if False else None
    # painted gable in the middle of the front
    front = dormer(m, c, z1, 7, half=6, depth=5, eaves=7, over=2, face=LIME, main=REED2, edge=REED, lamp=False, post=DARK, beam=DO_LOG)
    for i in range(5):
        for x in range(c - 5 + i, c + 6 - i):
            if m.get(x, 8 + i, front - 1) != AIR:
                k = abs(x - c)
                m.set(x, 8 + i, front - 1, GOLD if k == 0 and i in (1, 2) else RED if (k + i) % 3 == 0 else OCHRE if (k + i) % 3 == 1 else LIME)
    for x in range(c - 7, c + 8):                                         # the loft of the hall ends at the wall, not in the open porch
        close_up(m, x, 8, z1, STAVES)
    gy = 7 + 6 + 1
    m.set(c, gy, front, sl(REED, "double")); m.set(c, gy + 1, front, GOLD); m.set(c, gy + 2, front, st(DO, "north", "top"))
    for x in (c - 1, c, c + 1):
        door(m, x, 1, z1, "dark_oak", hinge="left" if x < c else "right"); m.set(x, 3, z1, DO_LOG + "[axis=x]"); m.set(x, 4, z1, RED if x != c else GOLD); m.set(x, 5, z1, LIME)
    for s in (-1, 1):
        for y in range(1, 7):
            m.set(c + 2 * s, y, z1, DARK)
        banner(m, c + 3 * s, 5, z1 + 1, "green" if s < 0 else "yellow", "south"); m.set(c + 4 * s, 1, z1 + 1, st(SP, "north")); m.set(c + 5 * s, 1, z1 + 1, st(SP, "north"))
        m.set(c + 3 * s, 6, z1 + 3, d.lantern()) if m.get(c + 3 * s, 7, z1 + 3) != AIR else None
        god_post(m, c + 9 * s, z1 + 5, 7)
    put(m, c, 6, z1 + 1, MC + "skeleton_wall_skull[facing=south,powered=false]")
    for x in range(x0 + 3, x1 - 1, 4):
        for z in (z0, z1):
            if abs(x - c) > 7 or z == z0:
                m.set(x, 4, z, PANE); m.set(x, 5, z, PANE)
    for z in (7, 10, 13):
        for x in (x0, x1):
            m.set(x, 4, z, PANE); m.set(x, 5, z, PANE)
    # inside: three aisles, the long fire, tables
    ty = 9
    for x in [c + k for k in (-17, -13, -9, -5, 5, 9, 13, 17)]:
        for z in (z0 + 4, z1 - 4):
            for q in range(1, 14):
                if m.get(x, q, z) == AIR or q < 8:
                    m.set(x, q, z, BARE if q % 4 else RED)
                else:
                    break
        for z in range(z0 + 4, z1 - 3):
            m.set(x, ty, z, BEAM + "[axis=z]")
    for z in (z0 + 4, z1 - 4):
        for x in range(x0 + 1, x1):
            put(m, x, ty, z, BEAM + "[axis=x]")
    for x in range(c - 10, c + 11):
        m.set(x, 0, zm, mix(BOULDER, x, 0, zm)); m.set(x, 0, zm + 1, mix(BOULDER, x, 0, zm + 1))
        for z in (zm, zm + 1):
            m.set(x, 1, z, campfire() if (x - c) % 5 == 0 and z == zm else sl(MC + "cobblestone") if (x + z) % 4 or z == zm else None)
    for x in (c - 13, c - 5, c + 5, c + 13):
        light(m, x, ty - 1, zm, 1); m.set(x, ty, zm, BEAM + "[axis=z]")
    for s, z in ((-1, z0 + 5), (1, z1 - 5)):
        for x in range(x0 + 6, x1 - 5):
            if abs(x - c) < (3 if s > 0 else 6):
                continue
            put(m, x, 1, z - s if s < 0 else z - s, None)
            if (x - x0) % 4 != 0:
                m.set(x, 1, z, SP + "_slab[type=top,waterlogged=false]"); put(m, x, 2, z, [pot(), MC + "candle[candles=2,lit=true,waterlogged=false]", None, MC + "brown_carpet", None][(x * 3 + z) % 5]) if (x * 3 + z) % 5 not in (2, 4) else None
                put(m, x, 1, z + s, st(SP, "south" if s > 0 else "north"))
    for x in range(x0 + 3, x1 - 2, 2):                                    # casks along the back wall
        put(m, x, 1, z0 + 1, barrel("south") if x % 4 else barrel()); put(m, x, 2, z0 + 1, barrel("south")) if x % 4 == 1 else None
    # the king's seat at the north wall, in the middle, behind the fire
    for x in range(c - 4, c + 5):
        for z in range(z0 + 1, z0 + 5):
            m.set(x, 1, z, st(DO, "north") if z == z0 + 4 and abs(x - c) < 4 else DO + "_planks")
            for y in (2, 3):
                m.set(x, y, z, None)
    for x in range(c - 2, c + 3):
        for y in range(2, 9):
            m.set(x, y, z0 + 1, (DARK if abs(x - c) == 2 else OCHRE if y in (2, 8) else RED if y % 2 else MC + "brown_wool"))
    m.set(c, 2, z0 + 2, st(DO, "north")); m.set(c - 1, 2, z0 + 2, DARK); m.set(c + 1, 2, z0 + 2, DARK); m.set(c - 1, 3, z0 + 2, GOLD); m.set(c + 1, 3, z0 + 2, GOLD); m.set(c, 3, z0 + 1, MC + "white_wool"); m.set(c, 7, z0 + 1, GOLD)
    m.set(c, 6, z0 + 2, MC + "skeleton_wall_skull[facing=south,powered=false]")
    for s in (-1, 1):
        m.set(c + 3 * s, 2, z0 + 1, MC + "cobblestone"); m.set(c + 3 * s, 3, z0 + 1, campfire()); m.set(c + 4 * s, 2, z0 + 2, barrel()); banner(m, c + 4 * s, 5, z0 + 1, "green" if s < 0 else "yellow", "south")
        for k, x in enumerate((c + 18 * s, c + 16 * s, c + 14 * s)):
            bed(m, x, 1, z0 + 1, ("green", "brown", "yellow")[k]) if m.get(x, 1, z0 + 1) in (AIR,) or True else None
        sx = x0 + 1 if s < 0 else x1 - 1
        for k, z in enumerate(range(z0 + 5, z1, 2)):
            put(m, sx, 1, z, [chest("east" if s < 0 else "west"), barrel(), SU + "sack[open=false]", pot(), HAY % "y"][k % 5])
        shelf(m, sx, 3, zm - 1, "east" if s < 0 else "west"); shelf(m, sx, 3, zm + 2, "east" if s < 0 else "west")
    for z in range(z0 + 5, zm):
        for x in (c - 1, c, c + 1):
            put(m, x, 1, z, MC + ("brown_carpet" if (x + z) % 2 else "white_carpet"))
    # guest house and booty store
    for s, (a, b) in ((-1, (2, 11)), (1, (WX - 12, WX - 3))):
        long_roof_house(m, a, 25, b, 34, 3, "painted" if s < 0 else "staves", horses=True, hips=1, over=1, axis="z")
        inn = b if s < 0 else a
        way_in(m, inn, 1, 30, facing="east" if s < 0 else "west", wood="dark_oak", post=DARK); 
        for y in (2, 3, 4):
            m.set(inn + (1 if s < 0 else -1), y + 1, 30, None) if False else None
        mx = (a + b) // 2
        for z in (28, 32):
            m.set(a if s < 0 else b, 3, z, PANE)
        light(m, mx, 6, 30, 2) if m.get(mx, 7, 30) != AIR else put(m, mx, 1, 27, d.lantern(False))
        for x in range(a + 1, b):
            m.set(x, 4, 30, BEAM + "[axis=x]") if m.get(x, 4, 30) == AIR else None
        m.set(mx, 3, 30, d.lantern())
        if s < 0:
            for i, z in enumerate((26, 28, 32)):
                m.set(a + 1, 1, z, f"{MC}{('green', 'brown', 'yellow')[i]}_bed[facing=west,occupied=false,part=head]"); m.set(a + 2, 1, z, f"{MC}{('green', 'brown', 'yellow')[i]}_bed[facing=west,occupied=false,part=foot]")
            hearth(m, mx + 1, 27, MC + "cobblestone"); m.set(b - 1, 1, 33, MC + "loom[facing=north]"); m.set(b - 2, 1, 33, barrel()); m.set(a + 1, 1, 30, chest("east"))
        else:                                                             # Roman silver, amphorae, an eagle nobody gave back
            for i, (x, z) in enumerate(((a + 2, 26), (a + 4, 26), (a + 6, 26), (b - 1, 28), (b - 1, 30), (b - 1, 32), (a + 6, 33), (a + 4, 33), (a + 2, 33))):
                m.set(x, 1, z, [chest(), SU + "urn", GOLD, chest("west"), MC + "raw_gold_block", pot(), chest("north"), MC + "iron_block", barrel()][i])
            m.set(mx + 1, 1, 30, GOLD); m.set(mx + 1, 2, 30, SU + "statue[facing=west,powered=false,waterlogged=false]"); m.set(mx + 1, 1, 29, SU + "urn"); m.set(mx + 1, 1, 31, MC + "red_wool")
    # palisade on a bank, gate with a lodge on top
    for x in range(1, WX - 1):
        for z in (38, 39, 40, 41):
            if abs(x - c) > 4:
                m.set(x, 1, z, GRASS if z in (38, 41) else MC + "coarse_dirt"); m.set(x, 2, z, GRASS if z in (39, 40) else None)
        if abs(x - c) > 4:
            for y in range(3, 7):
                m.set(x, y, 40, BARE if x % 2 else LOG)
            m.set(x, 7, 40, fence(SP) if x % 2 else LOG)
    for z in range(20, 41):
        for x in (0, WX - 1):
            for y in range(1, 5):
                m.set(x, y, z, BARE if z % 2 else LOG)
            m.set(x, 5, z, fence(SP) if z % 2 else None)
    for x in range(c - 5, c + 6):
        for z in range(37, 43):
            e = abs(x - c) >= 4
            for y in range(1, 7):
                m.set(x, y, z, (DARK if x in (c - 5, c + 5, c - 4, c + 4) and z in (37, 42) else BARE if z % 2 else LOG) if e else None)
            m.set(x, 7, z, STAVES)
    hull(m, c - 5, 37, c + 5, 42, 8, 10, "painted", every=2, post=DARK)
    thatch(m, c - 5, 37, c + 5, 42, 11, over=1, hips=1, horses=True)
    for x in (c - 3, c, c + 3):
        for z in (37, 42):
            m.set(x, 9, z, PANE)
    for y in range(1, 8):
        m.set(c - 3, y, 38, f"{MC}ladder[facing=east,waterlogged=false]")
    m.set(c - 3, 7, 38, tr(SP, "east", "top")); m.set(c + 3, 8, 38, barrel()); m.set(c + 4, 8, 38, chest("west")); m.set(c, 10, 40, None)
    for x in (c - 1, c + 1):
        m.set(x, 6, 40, d.lantern())
    for x in (c - 3, c - 1, c + 1, c + 3):
        put(m, x, 7, 43, MC + "skeleton_wall_skull[facing=south,powered=false]")
    for s in (-1, 1):
        god_post(m, c + 7 * s, 44, 7); m.set(c + 5 * s, 1, 44, MC + "cobblestone"); m.set(c + 5 * s, 2, 44, campfire())
        gal.great_oak(m, c + 13 * s, 23, 7, 4) if False else None
    woodpile(m, 14, 17, 36, 2); hay_barrack(m, 33, 35)
    return m, (c, 1, WZ - 1)


def retinue():
    """Hall of the retinue: forty beds, a forge, a yard with straw men, boats turned upside down on trestles."""
    WX, WZ = 37, 29
    m = Model(WX, 26, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); ground(m, 1, 13, WX - 2, WZ - 1, YARD)
    x0, z0, x1, z1 = 3, 2, 27, 11
    long_roof_house(m, x0, z0, x1, z1, 3, "staves", hips=2)
    mx, zm = (x0 + x1) // 2, 7
    way_in(m, mx, 1, z1, wood="dark_oak", post=DARK); eaves_cut(m, [(x, 4, z1 + 2) for x in (mx - 1, mx, mx + 1)])
    for i, x in enumerate(range(x0 + 1, x1, 2)):
        bed(m, x, 1, z0 + 1, ("green", "brown", "yellow", "white")[i % 4])
    for i, x in enumerate(list(range(x0 + 1, mx - 2, 2)) + list(range(mx + 3, x1, 2))):
        bed(m, x, 1, z1 - 1, ("brown", "green", "white", "yellow")[i % 4], "south")
    for k in (-7, 0, 7):
        hearth(m, mx + k, zm, MC + "cobblestone"); m.set(mx + k + 1, 1, zm, st(SP, "east")); m.set(mx + k - 1, 1, zm, st(SP, "west"))
    tie_beams(m, x0 + 4, x1 - 4, (5, 8), 6, 4, lamps=(x0 + 8, x0 + 16))
    shed(m, 29, 3, 35, 9, h=3, back="staves"); m.set(31, 1, 4, MC + "blast_furnace[facing=south,lit=true]"); m.set(33, 1, 6, MC + "anvil[facing=east]"); m.set(34, 1, 4, barrel()); m.set(30, 1, 4, MC + "water_cauldron[level=3]"); m.set(33, 1, 4, MC + "smithing_table"); m.set(32, 3, 6, d.lantern())
    for i, x in enumerate((5, 9, 13)):
        m.set(x, 1, 17, fence(SP)); m.set(x, 2, 17, MC + ("target" if i % 2 else "hay_block[axis=y]")); m.set(x, 3, 17, MC + "carved_pumpkin[facing=south]") if i % 2 == 0 else None
    for z in (16, 20):                                                    # boats keel up
        for x in range(20, 31):
            k = abs(x - 25)
            m.set(x, 1, z, BARE if k in (3,) else None); m.set(x, 2, z, STAVES if k < 5 else sl(SP)); 
            for s in (-1, 1):
                m.set(x, 2, z + s, st(SP, "south" if s < 0 else "north")) if k < 4 else None
            m.set(x, 3, z, sl(SP)) if k < 4 else None
    for x in range(1, WX - 1):
        if abs(x - c) > 2:
            for y in (1, 2, 3):
                m.set(x, y, WZ - 2, BARE if x % 2 else LOG)
            m.set(x, 4, WZ - 2, fence(SP) if x % 2 else None)
    for z in range(13, WZ - 2):
        for x in (1, WX - 2):
            for y in (1, 2, 3):
                m.set(x, y, z, BARE if z % 2 else LOG)
            m.set(x, 4, z, fence(SP) if z % 2 else None)
    for x in (c - 3, c + 3):
        for y in range(1, 6):
            m.set(x, y, WZ - 2, DARK)
    for x in range(c - 4, c + 5):
        m.set(x, 6, WZ - 2, DO_LOG + "[axis=x]")
    m.set(c, 5, WZ - 2, d.lantern()); god_post(m, 5, 24, 6); m.set(4, 1, 22, MC + "cobblestone"); m.set(4, 2, 22, campfire()); hay_barrack(m, 32, 24); woodpile(m, 9, 12, 25)
    return m, (c, 1, WZ - 1)


def traders():
    """Yard of the traders on the amber road: covered wagons, a store on posts, a guest hall with a loft, stalls."""
    WX, WZ = 37, 25
    m = new(WX, 24, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z) if z > 9 and (abs(x - c) < 3 or 12 < z < 17) else mix(YARD, x, 0, z))
    long_roof_house(m, 9, 2, 27, 9, 3, "painted", hips=2)
    way_in(m, c, 1, 9, wood="dark_oak", post=DARK); eaves_cut(m, [(x, 4, 11) for x in (c - 1, c, c + 1)])
    for x in range(11, 27, 3):
        m.set(x, 3, 2, PANE); m.set(x, 3, 9, PANE) if abs(x - c) > 1 else None
    for i, x in enumerate((10, 12, 24, 26)):
        bed(m, x, 1, 3, ("green", "brown", "yellow", "white")[i])
    hearth(m, c, 5, MC + "cobblestone"); m.set(c - 1, 1, 5, st(SP, "west")); m.set(c + 1, 1, 5, st(SP, "east")); tie_beams(m, 13, 23, (4, 7), 6, 5, lamps=(13, 23)); m.set(14, 1, 3, chest()); m.set(22, 1, 3, barrel()); m.set(21, 1, 3, barrel()); m.set(10, 1, 8, SU + "sack[open=false]"); m.set(26, 1, 8, pot())
    stilts(m, 2, 3, 6, 7, deck=3, h=2, horses=True); m.set(3, 1, 4, barrel()); m.set(4, 1, 4, SU + "sack[open=false]"); m.set(3, 1, 5, HAY % "x")
    for wx, col in ((5, "white"), (30, "brown")):                         # covered wagons
        for x in range(wx, wx + 5):
            for z in (13, 14, 15):
                m.set(x, 1, z, STAVES if z == 14 or x in (wx, wx + 4) else tr(DO, "south" if z == 15 else "north", "bottom", True)) if not (z != 14 and x in (wx + 2,)) else m.set(x, 1, z, STAVES)
                m.set(x, 2, z, None if z == 14 else MC + col + "_wool"); m.set(x, 3, z, MC + col + "_wool" if z == 14 else None)
        m.set(wx + 1, 2, 14, barrel()); m.set(wx + 2, 2, 14, SU + "sack[open=false]"); m.set(wx + 5, 1, 14, fence(SP)); m.set(wx - 1, 1, 14, fence(SP))
    for i, (x, z) in enumerate(((4, 18), (12, 18), (21, 18), (29, 18))):
        shed(m, x, z, x + 4, z + 3, h=3, back="staves", over=1)
        G = [[MC + "honeycomb_block", MC + "honey_block", pot()], [MC + "brown_wool", MC + "white_wool", MC + "black_wool"], [MC + "raw_iron_block", MC + "iron_block", barrel()], [SU + "urn", pot(), SU + "urn"]][i]
        for k in range(3):
            m.set(x + 1 + k, 1, z + 1, G[k]); m.set(x + 1 + k, 1, z + 3, STAVES) if k < 2 else None; put(m, x + 1 + k, 2, z + 3, [pot(), MC + "brown_carpet"][k % 2]) if k < 2 else None
        spot(m, SELL, x + 2, 1, z + 2, "south"); spot(m, BUY, x + 2, 1, z + 5, "north")
    god_post(m, c - 4, 12, 6); m.set(c + 4, 1, 12, MC + "cobblestone"); m.set(c + 4, 2, 12, campfire()); hay_barrack(m, 32, 5); spot(m, TALK, c - 1, 1, 15, "east"); spot(m, TALK, c + 1, 1, 15, "west")
    return m, (c, 1, WZ - 1)


def staves():
    """The rampart: the wall set of the Gauls with upright trunks on a foot of boulders, dark reed on the towers."""
    out = {}
    base = set(gal.RUBBLE)
    for k, (m, off) in gal.murus_walls().items():
        porta = k.endswith("porta")
        for p, b in list(m.blocks.items()):
            x, y, z = p
            if y > 0 and (b in base or b.startswith(MC + "oak_log[axis=") and b != MC + "oak_log[axis=y]" and not b.startswith(BEAM)):
                b = mix(BOULDER, x, y, z) if y < 3 else (BARE if (x + z) % 2 else LOG)
            b = b.replace("minecraft:oak_log", "minecraft:dark_oak_log").replace("minecraft:stripped_oak_log", "minecraft:stripped_dark_oak_log").replace("minecraft:oak_", "minecraft:spruce_")
            b = b.replace(REED2 + "_", "@").replace(REED + "_", REED2 + "_").replace("@", REED2 + "_").replace("minecraft:green_wall_banner", "minecraft:brown_wall_banner").replace(SU + "daub_frame", LIME).replace(SU + "daub_brace", LIME).replace(SU + "daub", LIME)
            m.blocks[p] = b
        out[k] = (m, off)
    return out


# ------------------------------------------------------------------ the wonder

def thunder_oak():
    """The oak of thunder. The ground lies ten blocks above the bottom of the model: under the trunk is the chamber of the spring;
    from the hall in the hollow trunk a winding stair climbs to the lodge in the boughs and on to the lookout in the crown."""
    N, G = 109, 11
    m = Model(N, 100, N)
    c = N // 2
    y0 = G                                                                # feet on the ground
    import random
    rnd = random.Random(7)
    for x in range(N):
        for z in range(N):
            q = math.hypot(x - c, z - c)
            m.set(x, G - 1, z, mix([MC + "podzol[snowy=false]", MC + "moss_block", MC + "podzol[snowy=false]", MC + "rooted_dirt", MC + "moss_block"], x, 0, z) if q < 30 + 3 * math.sin(math.atan2(z - c, x - c) * 5) else mix(MEADOW, x, 0, z))
            for y in range(0, G - 1):
                m.set(x, y, z, MC + "dirt" if y > G - 5 else MC + "stone") if q < 24 else None
    def bark(x, y, z):
        return MC + "oak_wood[axis=y]" if (x * 5 + y * 3 + z * 7) % 11 else MC + ("mossy_cobblestone" if y < y0 + 4 and False else "stripped_oak_wood[axis=y]")
    H = 52                                                                # height of the trunk
    def radius(y, a):
        t = (y - y0) / H
        return (8.2 - 3.6 * t + 4.2 * math.exp(-(y - y0) / 3.6) + 0.55 * math.sin(a * 7 + y * 0.09) + 0.35 * math.sin(a * 13 - y * 0.05)) if t <= 1 else 0
    for y in range(y0 - 1, y0 + H + 1):
        for x in range(c - 15, c + 16):
            for z in range(c - 15, c + 16):
                q = math.hypot(x - c, z - c)
                if q <= radius(max(y, y0), math.atan2(z - c, x - c)):
                    m.set(x, y, z, bark(x, y, z))
    # roots over the ground
    for i in range(9):
        a = i * 2 * math.pi / 9 + 0.25
        if abs(((a - math.pi / 2 + math.pi) % (2 * math.pi)) - math.pi) < 0.3:
            continue
        L = 15 + (i * 5) % 8
        p = (c + 8 * math.cos(a), y0 + 3.5, c + 8 * math.sin(a))
        for k in range(1, 5):
            b = a + 0.16 * k * (1 if i % 2 else -1)
            r2 = 8 + L * k / 4
            n = (c + r2 * math.cos(b), y0 + 3.2 - 1.3 * k, c + r2 * math.sin(b))
            capsule(m, p, n, 2.3 - 0.4 * k, 1.9 - 0.4 * k, bark)
            p = n
    # boughs
    lamps = []
    for i in range(13):
        a = i * 2.39996
        yb = y0 + 27 + i * 2.0
        L = 25 - i * 0.9
        up = 7 + (i % 3) * 3
        A = (c + 3 * math.cos(a), yb, c + 3 * math.sin(a))
        M_ = (c + L * 0.55 * math.cos(a + 0.12), yb + up * 0.35, c + L * 0.55 * math.sin(a + 0.12))
        B = (c + L * math.cos(a), yb + up, c + L * math.sin(a))
        capsule(m, A, M_, 2.6 - i * 0.09, 1.8, bark); capsule(m, M_, B, 1.8, 0.9, bark)
        for s in (-1, 1):
            b2 = a + 0.55 * s
            C_ = (c + L * 0.9 * math.cos(b2), yb + up * 0.9 + 2, c + L * 0.9 * math.sin(b2))
            capsule(m, M_, C_, 1.3, 0.7, bark)
            clump(m, C_[0], C_[1] + 1, C_[2], 7.0, 4.2)
        clump(m, B[0], B[1] + 1.5, B[2], 7.8, 4.8)
        clump(m, M_[0], M_[1] + 4.5, M_[2], 6.0, 3.2)
        lamps.append((int(round(M_[0])), int(round(M_[1])) - 3, int(round(M_[2]))))
    clump(m, c, y0 + H + 5, c, 13, 8.5); clump(m, c + 6, y0 + H + 1, c - 5, 9, 6); clump(m, c - 7, y0 + H + 1, c + 4, 9, 6)
    # hollow of the trunk: hall below, stair round the inside, landings
    top = y0 + 46
    for y in range(y0, top):
        for x in range(c - 9, c + 10):
            for z in range(c - 9, c + 10):
                q = math.hypot(x - c, z - c)
                rin = min(5.6, radius(y, math.atan2(z - c, x - c)) - 1.6) if y < y0 + 9 else min(3.6, radius(y, math.atan2(z - c, x - c)) - 1.3)
                if q <= rin:
                    m.set(x, y, z, None)
    for x in range(c - 6, c + 7):
        for z in range(c - 6, c + 7):
            if math.hypot(x - c, z - c) <= 5.6:
                m.set(x, G - 1, z, STAVES if (x + z) % 4 else DO + "_planks")
    steps = 0
    a, y = -0.9, y0 * 2                                                   # half blocks; the first turn is wide, in the hall
    while y < top * 2:
        yy = y / 2
        wide = yy < y0 + 8
        r0, r1 = (3.4, 5.3) if wide else (1.5, 3.4)
        for r in [r0 + 0.35 * k for k in range(int((r1 - r0) / 0.35) + 1)]:
            for da in (0, 0.12):
                x, z = int(round(c + r * math.cos(a + da))), int(round(c + r * math.sin(a + da)))
                Y = int(yy)
                if m.get(x, Y, z) == AIR or "slab" in m.get(x, Y, z):
                    m.set(x, Y, z, SP + "_planks" if y % 2 else sl(SP))
                for k in range(1, 4):
                    if m.get(x, Y + k, z) != AIR and Y + k < top and math.hypot(x - c, z - c) < (5.7 if wide else 3.8) and "slab" not in m.get(x, Y + k, z) and "planks" not in m.get(x, Y + k, z):
                        m.set(x, Y + k, z, None)
        a += 0.24 if wide else 0.42
        y += 1
        steps += 1
    for y in range(y0, top):                                              # newel post with lamps
        if y >= y0 + 9:
            m.set(c, y, c, BARE)
            if (y - y0) % 7 == 3:
                for dx, dz in ((1, 0), (-1, 0)):
                    put(m, c + dx, y, c + dz, f"{SU}sconce_wall[facing={'east' if dx > 0 else 'west'},lit=true]")
    # door in the south between two roots
    for z in range(c + 4, c + 15):
        for x in range(c - 2, c + 3):
            for y in range(y0, y0 + 5):
                if abs(x - c) <= 1 and y < y0 + 4 or y == y0 + 4 and x == c:
                    m.set(x, y, z, None)
            if abs(x - c) <= 1:
                m.set(x, G - 1, z, MC + "cobblestone" if z % 2 else MC + "mossy_cobblestone")
    for x in (c - 2, c + 2):
        for y in range(y0, y0 + 4):
            m.set(x, y, c + 12, DARK)
    for x in range(c - 3, c + 4):
        m.set(x, y0 + 4, c + 12, DO_LOG + "[axis=x]")
    m.set(c, y0 + 5, c + 12, MC + "skeleton_skull[powered=false,rotation=0]"); m.set(c - 1, y0 + 3, c + 11, d.lantern()) if m.get(c - 1, y0 + 4, c + 11) != AIR else None
    # lodge: a platform round the trunk on struts, doors from the stair, rail, two small houses
    P = y0 + 24
    for x in range(c - 14, c + 15):
        for z in range(c - 14, c + 15):
            q = math.hypot(x - c, z - c)
            if 4.2 < q <= 12.5:
                if m.get(x, P - 1, z) == AIR or "leaves" in m.get(x, P - 1, z):
                    m.set(x, P - 1, z, STAVES if int(q) % 4 else DO + "_planks")
                for y in range(P, P + 4):
                    if "leaves" in m.get(x, y, z):
                        m.set(x, y, z, None)
                if q > 11.5:
                    m.set(x, P, z, fence(SP) if (x + z) % 3 else BARE); put(m, x, P + 1, z, d.lantern(False)) if (x * 3 + z) % 11 == 0 else None
    for i in range(12):
        a = i * math.pi / 6
        capsule(m, (c + 6 * math.cos(a), P - 7, c + 6 * math.sin(a)), (c + 11.5 * math.cos(a), P - 2, c + 11.5 * math.sin(a)), 0.7, 0.6, DARK)
    for x in range(c - 9, c - 2):                                         # way out onto it: the stair passes this height in the west
        for z in (c - 1, c, c + 1):
            q = math.hypot(x - c, z - c)
            for y in range(P, P + 3):
                if 3 < q and (y < P + 2 or z == c) and "slab" not in m.get(x, y, z) and "planks" not in m.get(x, y, z):
                    m.set(x, y, z, None)
            if q > 3.3:
                m.set(x, P - 1, z, STAVES)
    for sx in (-1, 1):
        hx = c + 10 * sx
        for x in range(hx - 1, hx + 2):
            for z in range(c - 2, c + 3):
                e = x in (hx - 1, hx + 1) or z in (c - 2, c + 2)
                if math.hypot(x - c, z - c) > 7.5:
                    for y in range(P, P + 3):
                        if e and not (z == c + 2 and x == hx):
                            m.set(x, y, z, BARE if (x + z) % 2 else LOG)
        hip(m, hx - 1, c - 2, hx + 1, c + 2, P + 3, REED2, REED, over=1)
        m.set(hx, P, c - 1, chest()); m.set(hx, P, c, MC + "brown_carpet"); m.set(hx, P + 2, c, d.lantern())
    m.set(c - 5, P, c + 8, st(SP, "south")); m.set(c - 4, P, c + 8, st(SP, "south")); m.set(c + 5, P, c - 8, barrel()); m.set(c + 4, P, c - 8, pot())
    # lookout at the head of the stair: a deck in the crown with four gaps in the leaves
    for x in range(0, N):
        for z in range(0, N):
            q = math.hypot(x - c, z - c)
            lane = min(abs(x - c), abs(z - c)) <= 2
            if q <= 7.6 or lane:
                for y in range(top, top + 4):
                    if q <= 7.6 or y < top + 3 and "leaves" in m.get(x, y, z):
                        m.set(x, y, z, None)
            if 3.6 < q <= 7.6:
                m.set(x, top - 1, z, STAVES if int(q) % 3 else DO + "_planks")
                if q > 6.6:
                    m.set(x, top, z, fence(SP))
    m.set(c, top, c, None); m.set(c + 4, top, c - 4, barrel()); m.set(c - 4, top, c - 4, chest()); m.set(c + 4, top, c + 4, d.lantern(False)); m.set(c - 4, top, c + 4, d.lantern(False))
    for i, (x, y, z) in enumerate(lamps):                                 # lanterns hanging from the boughs
        for k in range(12):
            if m.get(x, y + k, z).startswith(MC + "oak_wood") or m.get(x, y + k, z).startswith(MC + "stripped_oak_wood"):
                n = 3 + i % 4
                if all(m.get(x, y + k - j, z) in (AIR, LEAF) for j in range(1, n + 1)):
                    for j in range(1, n):
                        m.set(x, y + k - j, z, MC + "chain[axis=y,waterlogged=false]")
                    m.set(x, y + k - n, z, d.lantern())
                break
    vine = lambda x, y, z: m.get(x, y, z) == AIR
    for i in range(46):                                                   # glow berries hang from the boughs and the lodge, lichen shines on the bark
        a, r = i * 2.39996, 12.2 if i % 3 == 0 else 14 + (i * 7) % 15
        x, z = int(round(c + r * math.cos(a))), int(round(c + r * math.sin(a)))
        ys = [y for y in range(y0 + 14, y0 + 44) if vine(x, y, z) and m.get(x, y + 1, z) != AIR and "chain" not in m.get(x, y + 1, z) and "lantern" not in m.get(x, y + 1, z) and "fence" not in m.get(x, y + 1, z) and "slab" not in m.get(x, y + 1, z)]
        if not ys:
            continue
        y, n = ys[0], 4 + (i * 5) % 7
        if any("leaves" in m.get(x, y + 1, z) for _ in (0,)):
            m.set(x, y + 1, z, MC + "oak_wood[axis=y]")
        for k in range(n):
            if not vine(x, y - k, z) or y - k <= y0 + 5:
                break
            last = k == n - 1 or not vine(x, y - k - 1, z) or y - k - 1 <= y0 + 5
            m.set(x, y - k, z, MC + ("cave_vines[age=25,berries=%s]" if last else "cave_vines_plant[berries=%s]") % ("true" if (k + i) % 2 or last else "false"))
    for y in range(y0 + 1, y0 + 25):
        for i in range(24):
            a = i * math.pi / 12
            if (i * 7 + y * 5) % 9:
                continue
            r = radius(y, a)
            for q in (r + 0.4, r + 0.9, r + 1.4, r + 1.9):
                x, z = int(round(c + q * math.cos(a))), int(round(c + q * math.sin(a)))
                if vine(x, y, z):
                    for f, (dx, dz) in (("west", (-1, 0)), ("east", (1, 0)), ("north", (0, -1)), ("south", (0, 1))):
                        if m.get(x + dx, y, z + dz).startswith((MC + "oak_wood", MC + "stripped_oak_wood")):
                            m.set(x, y, z, MC + "glow_lichen[down=false,east=%s,north=%s,south=%s,up=false,waterlogged=false,west=%s]" % tuple(str(f == g_).lower() for g_ in ("east", "north", "south", "west")))
                            break
                    break
    for i in range(12):                                                   # bowls of fire between the roots
        a = i * math.pi / 6 + math.pi / 12
        x, z = int(round(c + 17 * math.cos(a))), int(round(c + 17 * math.sin(a)))
        if vine(x, y0, z) and abs(x - c) > 2:
            m.set(x, y0, z, MC + "mossy_cobblestone"); m.set(x, y0 + 1, z, campfire())
    # below: chamber of the spring among the roots, a stair down behind the hall's wall
    for x in range(c - 13, c + 14):
        for z in range(c - 13, c + 14):
            q = math.hypot(x - c, z - c)
            for y in range(1, 9):
                if q <= 11.5 - max(0, y - 5) * 1.8 + 0.5 * math.sin(math.atan2(z - c, x - c) * 6):
                    m.set(x, y, z, None)
                    if y == 1:
                        m.set(x, 0, z, mix([MC + "moss_block", MC + "stone", MC + "mossy_cobblestone", MC + "moss_block"], x, 0, z))
                elif q <= 13.2:
                    m.set(x, y, z, MC + ("rooted_dirt" if (x + y + z) % 3 else "mossy_cobblestone"))
            if q <= 11.5 and m.get(x, 9, z) != AIR and (x * 7 + z * 5) % 13 == 0:
                put(m, x, 8, z, MC + "hanging_roots[waterlogged=false]") if m.get(x, 9, z) in (MC + "dirt", MC + "rooted_dirt") and m.get(x, 8, z) == AIR else None
    for i in range(8):                                                    # roots reaching down through it
        a = i * math.pi / 4 + 0.2
        capsule(m, (c + 5 * math.cos(a), 10, c + 5 * math.sin(a)), (c + (9.5 + i % 2) * math.cos(a + 0.25), 0, c + (9.5 + i % 2) * math.sin(a + 0.25)), 1.4, 0.8, bark)
    for x in range(c - 4, c + 5):
        for z in range(c - 4, c + 5):
            q = math.hypot(x - c, z - c)
            if q <= 3.4:
                m.set(x, 0, z, WATER)
                m.set(x, 9, z, m.get(x, 9, z))
            elif q <= 4.4:
                m.set(x, 0, z, mix(BOULDER, x, 0, z)); m.set(x, 1, z, sl(MC + "mossy_cobblestone")) if (x + z) % 2 else None
    m.set(c, 0, c, MC + "sea_lantern"); m.set(c, 1, c, None)
    for i, (dx, dz) in enumerate(((-7, -3), (7, -3), (-6, 5), (0, -8), (3, -7), (-3, -7))):
        x, z = c + dx, c + dz
        if m.get(x, 1, z) == AIR:
            m.set(x, 1, z, [chest("east"), chest("west"), GOLD, chest(), MC + "raw_gold_block", pot()][i])
    god_post_ = lambda x, z: [m.set(x, y, z, DARK if y % 2 else DO_LOG + "[axis=y]") for y in range(1, 5)] + [m.set(x, 5, z, sl(DO))]
    god_post_(c - 2, c - 8); god_post_(c + 2, c - 8)
    for dx, dz in ((-6, 0), (6, 2), (0, 7), (5, -6), (-5, -6)):
        put(m, c + dx, 1, c + dz, MC + "candle[candles=3,lit=true,waterlogged=false]") if m.get(c + dx, 0, c + dz) != WATER else None
    # stair from the hall down to it: straight flight to the west, two wide
    for k in range(10):
        x = c - 1 - k
        for z in (c - 1, c):
            Y = G - 1 - k
            if Y < 1:
                break
            for y in range(Y, Y + 4 if k else Y + 1):
                m.set(x, y, z, None)
            m.set(x, Y, z, st(MC + "cobblestone", "east"))
            for y in range(max(0, Y - 2), Y):
                if m.get(x, y, z) in (AIR, WATER) and y >= Y - 1:
                    m.set(x, y, z, mix(BOULDER, x, y, z))
    for x in range(c - 5, c + 1):
        m.set(x, y0, c + 1, fence(SP)) if math.hypot(x - c, 1) < 5.4 and m.get(x, y0, c + 1) == AIR else None
    # clearing: ring of posts, fires, stones, the way from the south
    for i in range(16):
        a = i * math.pi / 8 + math.pi / 16
        x, z = int(round(c + 34 * math.cos(a))), int(round(c + 34 * math.sin(a)))
        for y in range(0, 7):
            m.set(x, y0 + y, z, DARK if y % 2 else DO_LOG + "[axis=y]")
        m.set(x, y0 + 7, z, sl(DO)); m.set(x - 1, y0 + 5, z, fence(DO)); m.set(x + 1, y0 + 5, z, fence(DO))
        if i % 2:
            x, z = int(round(c + 30 * math.cos(a))), int(round(c + 30 * math.sin(a)))
            m.set(x, y0, z, MC + "cobblestone"); m.set(x, y0 + 1, z, campfire())
    for z in range(c + 14, N):
        for x in range(c - 1, c + 2):
            m.set(x, G - 1, z, way(x, z)) if "wood" not in m.get(x, y0, z) else None
            if "wood" in m.get(x, y0, z) or "wood" in m.get(x, G - 1, z):
                for y in range(y0, y0 + 4):
                    m.set(x, y, z, None)
                m.set(x, G - 1, z, way(x, z))
    for s in (-1, 1):
        for z in range(c + 38, N - 2, 6):
            gal.stone(m, c + 5 * s, z, 2, 1.8, 4 + z % 3, 0.2 * s, y0=y0)
    for i in range(70):                                                   # ferns, mushrooms, moss
        a, r = rnd.random() * 2 * math.pi, 14 + rnd.random() * 34
        x, z = int(c + r * math.cos(a)), int(c + r * math.sin(a))
        if 0 <= x < N and 0 <= z < N and m.get(x, y0, z) == AIR and abs(x - c) > 2:
            m.set(x, y0, z, MC + ("fern", "short_grass", "moss_carpet", "fern", "red_mushroom", "brown_mushroom")[i % 6])
    for dx, dz in ((-4, 3), (4, 3), (-4, -3), (5, -1)):                   # lamps on stumps
        if math.hypot(dx, dz) < 5.4 and m.get(c + dx, y0, c + dz) == AIR and m.get(c + dx, y0 + 1, c + dz) == AIR:
            m.set(c + dx, y0, c + dz, BARE); m.set(c + dx, y0 + 1, c + dz, d.lantern(False))
    for i in range(6):                                                    # and on the inner bark up the stair
        a = i * math.pi / 3
        for y in (y0 + 4, y0 + 7):
            x, z = int(round(c + 5 * math.cos(a))), int(round(c + 5 * math.sin(a)))
            f = ("west" if x > c else "east") if abs(x - c) > abs(z - c) else ("north" if z > c else "south")
            ox, oz = d.STEP[d.OPP[f]]
            if m.get(x, y, z) == AIR and m.get(x + ox, y, z + oz).startswith((MC + "oak_wood", MC + "stripped_oak_wood")):
                m.set(x, y, z, f"{SU}sconce_wall[facing={f},lit=true]")
    # acorns of gold in the hall, seats, the stone of the oath
    m.set(c + 3, y0, c - 3, chest()); m.set(c + 2, y0, c - 4, GOLD); m.set(c, y0, c - 4, DO + "_planks"); m.set(c, y0 + 1, c - 4, MC + "candle[candles=4,lit=true,waterlogged=false]")
    return m, (c, G, N - 1)


PIECES = {"wonder/thunder_oak": thunder_oak, "capital/agora": agora, "capital/paddock": paddock, "capital/kings_hall": kings_hall, "capital/retinue": retinue, "capital/traders": traders}
PIECES.update({f"capital/{k}": (lambda k=k: corner(k)) for k in ("picture_stone", "post", "fire", "hives", "spring")})

if __name__ == "__main__":
    save(PIECES, staves, "germania")
