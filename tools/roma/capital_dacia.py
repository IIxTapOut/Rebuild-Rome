"""Sarmizegetusa, capital of the Dacians and Thracians in the mountains (docs/systeme/hauptstaedte.md): the square of the stone sun,
the king's house on its terrace of murus Dacicus, market, hall of the falx bearers, vineyard; above the city the wonder: a
mountain of five terraces with stairs and columns, crowned by a golden sun forty blocks across.

    python3 tools/roma/capital_dacia.py [part of a name ...]

Front = south (+z), anchor = front centre on the ground. Squares carry spots for the townspeople, see squares.py.
The sun is a plain disc with straight rays outside its rim: no spokes, no wheel, no crooked arms.
"""
import math, sys
from peoples_dacia import *
import details as d
from capital_graecia import capsule
from capital_gallia import save, light
import capital_gallia as gal
import capital_germania as cg
from squares import new, spot, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK

GOLD = "rebuildrome:gilded_stone"
PA, AN, SB, CH = MC + "polished_andesite", MC + "andesite", MC + "stone_bricks", MC + "chiseled_stone_bricks"
LIMED = NS + "white_chalk"
BARE, TREE = log("spruce", stripped=True), log("spruce")
PAVED = [PA, AN, PA, SB, PA, AN]
WATER = MC + "water[level=0]"
WINE, FALX = "purple", "red"


def way(x, z):
    return mix(PAVED, x, 0, z)


def murus(m, x, y, z, axis="x"):
    """Dacian wall: courses of dressed blocks, heads of the cross beams in every third course."""
    k = x if axis == "x" else z
    m.set(x, y, z, log("spruce", "z" if axis == "x" else "x") if y % 3 == 2 and k % 4 == 1 else PA if (k // 2 + y) % 2 else SB if (k + y) % 5 else AN)


def shingles(m, x0, z0, x1, z1, y, axis="x", over=1, gable=None, big=False):
    return roof(m, x0, z0, x1, z1, y, DO, SP, axis=axis, over=over, gable=gable or f"{SP}_planks", ridge=sl(SP))


def pillar(m, x, z, y, h, cap=GOLD):
    m.set(x, y, z, PA)
    for q in range(1, h - 1):
        m.set(x, y + q, z, LIMED if q % 3 else NS + "white_chalk")
    m.set(x, y + h - 1, z, cap)


def dragon(m, x, z, h=6):
    """Dragon standard: wolf's head of bronze, a long red tail in the wind."""
    m.set(x, 0, z, PA)
    for y in range(1, h):
        m.set(x, y, z, fence(DO))
    m.set(x, h, z, GOLD); m.set(x + 1, h, z, st(MC + "cut_copper", "west", "top"))
    for k, c_ in enumerate(("red_wool", "red_wool", "orange_wool", "red_wool")):
        m.set(x - 1 - k, h - (k // 2) + (k == 3), z, MC + c_)


# ------------------------------------------------------------------ squares

def agora():
    """The square of the stone sun: a disc of andesite with ten rays, its pointer, a ring of white pillars, booths of the traders."""
    n = 37
    m = new(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - c)
            a = math.atan2(z - c, x - c)
            ray = int((a + math.pi) / (2 * math.pi) * 20) % 2 == 0
            m.set(x, 0, z, PA if q < 9.4 and (ray and q > 2 or q > 8.4) else AN if q < 9.4 else way(x, z) if (x + z) % 3 else MC + "gravel")
            if 8.4 < q <= 9.4:
                m.set(x, 1, z, sl(PA)) if min(abs(x - c), abs(z - c)) > 1 else None
            if q <= 2.2:
                m.set(x, 1, z, PA if q < 1.6 else sl(PA))
    m.set(c, 2, c, CH); m.set(c, 3, c, MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]"); 
    for i in range(12):
        a = (i + 0.5) * math.pi / 6
        x, z = c + int(round(12 * math.cos(a))), c + int(round(12 * math.sin(a)))
        pillar(m, x, z, 1, 5 + i % 2)
        look = ("west" if x > c else "east") if abs(x - c) > abs(z - c) else ("north" if z > c else "south")
        bx, bz = c + int(round(10.8 * math.cos(a + 0.26))), c + int(round(10.8 * math.sin(a + 0.26)))
        if min(abs(bx - c), abs(bz - c)) > 2 and m.get(bx, 1, bz) == AIR:
            m.set(bx, 1, bz, st(PA, OPP[look])); spot(m, SIT, bx, 1, bz, look)
    spot(m, PRAY, c, 1, c + 4, "north"); spot(m, PRAY, c - 4, 1, c, "east"); spot(m, VIEW, c + 5, 1, c + 1, "west"); spot(m, PLAY, c - 6, 1, c + 4, "east")
    for i, (x, z) in enumerate(((3, 3), (n - 8, 3), (3, n - 8), (n - 8, n - 8))):
        for dx in (0, 4):
            for dz in (0, 3):
                for y in (1, 2, 3):
                    m.set(x + dx, y, z + dz, BARE)
        hip(m, x, z, x + 4, z + 3, 4, DO, SP, over=1)
        G = [[MC + "raw_gold_block", MC + "gold_block", pot()], [barrel(), barrel("south"), SU + "urn"], [MC + "raw_iron_block", MC + "iron_block", MC + "anvil[facing=south]"], [SU + "sack[open=false]", MC + "hay_block[axis=x]", pot()]][i]
        for k in range(3):
            m.set(x + 1 + k, 1, z, G[k]); m.set(x + 1 + k, 1, z + 3, f"{SP}_planks"); put(m, x + 1 + k, 2, z + 3, [pot(), MC + "purple_carpet", MC + "red_carpet"][(i + k) % 3])
        spot(m, SELL, x + 2, 1, z + 1, "south"); spot(m, BUY, x + 2, 1, z + 5, "north")
    dragon(m, c - 4, 2, 8); dragon(m, c + 5, 2, 8); dragon(m, c - 4, n - 3, 8); dragon(m, c + 5, n - 3, 8)
    spot(m, TALK, 13, 1, 5, "east"); spot(m, TALK, 15, 1, 5, "west"); spot(m, TALK, n - 13, 1, n - 5, "west")
    return m, (c, 1, n - 1)


def vines():
    """Vineyard on two terraces with the press, as laid ground of the city."""
    WX, WZ = 25, 23
    m = new(WX, 14, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z) if abs(x - c) < 2 and z > 3 or z > 20 else GRASS)
    for x in range(2, WX - 2):
        for z in range(2, 11):
            if abs(x - c) > 1 or z < 8:
                m.set(x, 1, z, MC + "coarse_dirt" if z < 10 and x not in (2, WX - 3) else PA if (x + z) % 2 else AN)
    for i, z in enumerate((8, 9, 10)):
        for x in range(c - 1, c + 2):
            m.set(x, 1, z, st(PA, "north") if z == 10 else PA); 
    for z0, y in ((3, 2), (6, 2), (13, 1), (16, 1)):
        for x in range(3, WX - 3):
            if abs(x - c) > 1:
                m.set(x, y, z0, fence(SP)); m.set(x, y + 1, z0, MC + ("azalea_leaves" if x % 3 else "flowering_azalea_leaves") + "[distance=1,persistent=true,waterlogged=false]")
    m.set(c - 1, 2, 4, barrel()); m.set(c, 2, 4, MC + "cauldron"); m.set(c + 1, 2, 4, barrel("south")); m.set(c, 2, 3, PA); m.set(c, 3, 3, MC + "piston[extended=false,facing=down]") if False else None
    pillar(m, c - 3, 19, 1, 5); pillar(m, c + 3, 19, 1, 5)
    m.set(4, 1, 19, st(PA, "south")); m.set(5, 1, 19, st(PA, "south")); spot(m, SIT, 4, 1, 19, "north"); m.set(WX - 5, 1, 19, st(PA, "south")); spot(m, SIT, WX - 5, 1, 19, "north")
    spot(m, VIEW, c, 1, 13, "north"); spot(m, TALK, c - 1, 1, 17, "east"); spot(m, TALK, c + 1, 1, 17, "west"); m.set(3, 1, 11, None)
    return m, (c, 1, WZ - 1)


def corner(kind):
    n = {"sun_stone": 9, "dragon": 7, "fire": 9, "basin": 9, "pillars": 7}[kind]
    m = new(n, 12, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, way(x, z) if (x + 2 * z) % 4 else GRASS)
    if kind == "sun_stone":
        for x in range(n):
            for z in range(n):
                q = math.hypot(x - c, z - c)
                if q <= 3.4:
                    m.set(x, 0, z, PA if int((math.atan2(z - c, x - c) + math.pi) / (2 * math.pi) * 16) % 2 else AN)
        m.set(c, 1, c, CH); m.set(c, 2, c, MC + "candle[candles=4,lit=true,waterlogged=false]"); pillar(m, 1, 1, 1, 4); pillar(m, n - 2, 1, 1, 4); spot(m, PRAY, c, 1, c + 2, "north")
    elif kind == "dragon":
        dragon(m, c + 2, 2, 7); m.set(1, 1, 4, st(PA, "west")); spot(m, SIT, 1, 1, 4, "east"); m.set(c, 1, 4, PA); m.set(c, 2, 4, campfire()); spot(m, VIEW, c + 1, 1, 5, "north")
    elif kind == "fire":
        for x in range(c - 1, c + 2):
            for z in range(c - 1, c + 2):
                m.set(x, 0, z, PA); m.set(x, 1, z, sl(PA) if (x, z) != (c, c) else campfire())
        for dx, dz, look in ((-3, 0, "east"), (3, 0, "west"), (0, -3, "south"), (0, 3, "north")):
            for k in (-1, 0, 1):
                m.set(c + dx + (k if dx == 0 else 0), 1, c + dz + (k if dz == 0 else 0), st(SP, OPP[look]))
            spot(m, SIT, c + dx, 1, c + dz, look)
    elif kind == "basin":
        for x in range(c - 2, c + 3):
            for z in range(c - 2, c + 2):
                e = abs(x - c) == 2 or z in (c - 2, c + 1)
                m.set(x, 0, z, PA if e else WATER); m.set(x, 1, z, (sl(PA) if e else None))
        for y in (1, 2, 3):
            m.set(c, y, c - 2, PA if y < 3 else CH)
        m.set(c, 2, c - 1, MC + "tripwire_hook[attached=false,facing=south,powered=false]") if False else None
        spot(m, WET, c, 1, c + 2, "north"); m.set(1, 1, n - 2, pot()); spot(m, TALK, 1, 1, c, "east")
    else:
        for i, x in enumerate((1, c, n - 2)):
            pillar(m, x, 2, 1, 5 + (i == 1) * 2)
        m.set(c, 1, 4, PA); m.set(c, 2, 4, pot()); spot(m, VIEW, c - 1, 1, 5, "north")
    return m, (c, 1, n - 1)


# ------------------------------------------------------------------ halls

def kings_house():
    """House of the king: a terrace of murus Dacicus with a broad stair, the audience hall under a tall shingled roof with galleries,
    two tower houses, a court with the dragon standards."""
    WX, WZ = 49, 47
    m = Model(WX, 40, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    for x in range(1, WX - 1):
        for z in range(28, WZ):
            m.set(x, 0, z, way(x, z))
    T = 5                                                                 # terrace: floor on y = 5, feet on 6
    X0, Z0, X1, Z1 = 1, 1, WX - 2, 28
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            e = x in (X0, X1) or z in (Z0, Z1)
            m.set(x, 0, z, MC + "cobblestone" if e else MC + "dirt")
            for y in range(1, T + 1):
                if e:
                    murus(m, x, y, z, "x" if z in (Z0, Z1) else "z")
                else:
                    m.set(x, y, z, MC + "dirt" if y < T - 1 else MC + "cobblestone" if y < T else way(x, z))
            if e:
                m.set(x, T + 1, z, PA if (x + z) % 4 == 0 else sl(PA))
    for i in range(6):                                                    # stair, 11 wide
        z = Z1 + 5 - i
        for x in range(c - 6, c + 7):
            for y in range(1, 9):
                m.set(x, y, z, None) if y > i else m.set(x, y, z, PA)
            k = abs(x - c)
            if k <= 5:
                m.set(x, i + 0, z, m.get(x, i, z)); m.set(x, i + 1, z, st(PA, "north")) if i < T else None
            else:
                m.set(x, i + 1, z, PA); m.set(x, i + 2, z, sl(PA))
    for x in range(c - 5, c + 6):
        m.set(x, T + 1, Z1, None); m.set(x, T, Z1, PA); m.set(x, T, Z1 + 1, st(PA, "north")); m.set(x, T + 1, Z1 + 1, None)
        m.set(x, T, Z1, PA)
    # audience hall 27 x 17 on the terrace
    F = T + 1
    a0, b0, a1, b1 = c - 13, 5, c + 13, 21
    m.fill(a0 + 1, T, b0 + 1, a1 - 1, T, b1 - 1, f"{DO}_planks")
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            if x in (a0, a1) or z in (b0, b1):
                ax = "x" if z in (b0, b1) else "z"
                k = x - a0 if ax == "x" else z - b0
                corner_ = x in (a0, a1) and z in (b0, b1)
                for y in range(F, F + 4):
                    murus(m, x, y, z, ax)
                for y in range(F + 4, F + 9):
                    m.set(x, y, z, BARE if corner_ or k % 4 == 0 else f"{MC}stripped_spruce_log[axis={ax}]" if y in (F + 4, F + 8) else MC + ("red_terracotta" if y == F + 5 else "white_terracotta"))
    for x in range(a0 + 2, a1 - 1, 4):
        for z in (b0, b1):
            if abs(x - c) > 3:
                m.set(x, F + 6, z, PANE); m.set(x, F + 7, z, PANE)
    for z in range(b0 + 2, b1 - 1, 4):
        for x in (a0, a1):
            m.set(x, F + 6, z, PANE); m.set(x, F + 7, z, PANE)
    top = shingles(m, a0, b0, a1, b1, F + 9, over=2, gable=lambda x, y, z: f"{SP}_planks" if (y + z) % 3 else MC + "red_terracotta")
    for x in (c - 1, c, c + 1):
        door(m, x, F, b1, "dark_oak", hinge="left" if x < c else "right"); m.set(x, F + 2, b1, MC + "stripped_dark_oak_log[axis=x]"); m.set(x, F + 3, b1, GOLD if x == c else CH)
    for s in (-1, 1):
        for y in range(F, F + 4):
            m.set(c + 2 * s, y, b1, CH if y % 3 == 0 else PA)
    # gallery on white columns in front
    for x in range(a0, a1 + 1, 3):
        if abs(x - c) != 0:
            pillar(m, x if abs(x - c) > 1 else x, 25, F, 6, cap=PA)
    for x in range(a0 - 1, a1 + 2):
        m.set(x, F + 6, 25, MC + "stripped_spruce_log[axis=x]") if a0 <= x <= a1 else None
        for z in range(b1 + 1, 28):
            y = F + 8 if z == b1 + 1 else F + 7 if z < b1 + 4 else F + 6
            if m.get(x, y, z) == AIR:
                m.set(x, y, z, st(DO, "north") if z in (b1 + 2, b1 + 4) else sl(DO, "top") if z < b1 + 5 else sl(DO, "bottom"))
    for x in (c - 9, c - 3, c + 3, c + 9):
        m.set(x, F + 5, 25, d.lantern()) if m.get(x, F + 6, 25) != AIR and m.get(x, F + 5, 25) == AIR else None
    # inside: columns, painted beams, hearth, throne
    for x in (c - 9, c - 4, c + 4, c + 9):
        for z in (b0 + 5, b1 - 5):
            for y in range(F, F + 13):
                if m.get(x, y, z) == AIR:
                    m.set(x, y, z, PA if y == F else GOLD if y == F + 8 else BARE if y % 4 else MC + "red_terracotta")
                else:
                    break
        for z in range(b0 + 1, b1):
            put(m, x, F + 9, z, MC + "stripped_spruce_log[axis=z]")
    for z in (b0 + 5, b1 - 5):
        for x in range(a0 + 1, a1):
            put(m, x, F + 9, z, MC + "stripped_spruce_log[axis=x]")
    for x in (c - 9, c - 4, c + 4, c + 9):
        light(m, x, F + 8, (b0 + b1) // 2, 2) if m.get(x, F + 9, (b0 + b1) // 2) != AIR else None
    for x in range(c - 1, c + 2):
        for z in range(b0 + 8, b0 + 11):
            m.set(x, T, z, PA); m.set(x, F, z, campfire() if (x - c, z - b0 - 9) in ((0, 0), (-1, 0), (1, 0)) else sl(PA))
    for z in range(b0 + 4, b1):
        for x in (c - 1, c, c + 1):
            put(m, x, F, z, MC + ("purple" if x == c else "red") + "_carpet")
    for x in range(c - 4, c + 5):
        for z in range(b0 + 1, b0 + 4):
            m.set(x, F, z, st(PA, "north") if z == b0 + 3 else PA); m.set(x, F + 1, z, None)
    for x in range(c - 3, c + 4):
        for y in range(F + 1, F + 8):
            k = abs(x - c)
            m.set(x, y, b0 + 1, PA if k == 3 else MC + ("purple_wool" if y < F + 7 else "gold_block") if k == 2 else MC + "red_wool")
    for dx, dy in ((0, 5), (-1, 5), (1, 5), (0, 4), (0, 6)):
        m.set(c + dx, F + dy, b0 + 1, MC + "gold_block")
    m.set(c, F + 1, b0 + 2, st(DO, "north")); m.set(c - 1, F + 1, b0 + 2, GOLD); m.set(c + 1, F + 1, b0 + 2, GOLD)
    for s in (-1, 1):
        m.set(c + 4 * s, F + 1, b0 + 1, PA); m.set(c + 4 * s, F + 2, b0 + 1, campfire()); m.set(c + 3 * s, F + 1, b0 + 2, SU + "urn")
        banner(m, c + 6 * s, F + 5, b0 + 1, "red" if s < 0 else "purple", "south"); banner(m, c + 8 * s, F + 5, b0 + 1, "purple" if s < 0 else "red", "south")
        for k, x in enumerate(range(c + 6 * s, c + 13 * s, s)):
            put(m, x, F, b0 + 1, [barrel(), chest(), SU + "urn", MC + "bookshelf", chest(), pot(), barrel()][k % 7])
        for x in range(5, 12):                                            # table and benches of the nobles
            put(m, c + x * s, F, b1 - 3, sl(DO, "top")); put(m, c + x * s, F, b1 - 2, st(SP, "south")); put(m, c + x * s, F, b1 - 4, st(SP, "north"))
            if x % 2:
                put(m, c + x * s, F + 1, b1 - 3, [pot(), MC + "candle[candles=2,lit=true,waterlogged=false]"][x // 2 % 2])
        for z in (b0 + 6, b0 + 10, b0 + 13):
            put(m, c + 12 * s, F + 2, z, SU + "sconce_wall[facing=%s,lit=true]" % ("west" if s > 0 else "east"))
        # tower houses at both sides
        t0, t1 = (3, 9) if s < 0 else (WX - 10, WX - 4)
        for x in range(t0, t1 + 1):
            for z in range(9, 18):
                e = x in (t0, t1) or z in (9, 17)
                ax = "x" if z in (9, 17) else "z"
                for y in range(F, F + 15):
                    k = x - t0 if ax == "x" else z - 9
                    cr = x in (t0, t1) and z in (9, 17)
                    if e and y < F + 6:
                        murus(m, x, y, z, ax)
                    elif e and y < F + 11:
                        m.set(x, y, z, BARE if cr or k % 4 == 0 else MC + ("white_terracotta" if y > F + 6 else "red_terracotta"))
                    elif e:
                        m.set(x, y, z, BARE if cr or k % 4 == 0 and y < F + 14 else fence(SP) if y == F + 11 else MC + f"stripped_spruce_log[axis={ax}]" if y == F + 14 else None)
                if not e:
                    m.set(x, T, z, f"{DO}_planks")
                    for y in (F + 5, F + 10):
                        m.set(x, y, z, f"{SP}_planks")
        for z in range(8, 19):                                            # overhanging gallery floor
            for x in range(t0 - 1, t1 + 2):
                if x in (t0 - 1, t1 + 1) or z in (8, 18):
                    if m.get(x, F + 10, z) == AIR:
                        m.set(x, F + 10, z, st(SP, "east" if x == t0 - 1 else "west" if x == t1 + 1 else "south" if z == 8 else "north", "top"))
        hip(m, t0, 9, t1, 17, F + 15, DO, SP, over=1)
        mid = (t0 + t1) // 2
        door(m, mid, F, 17, "dark_oak"); m.set(mid, F + 2, 17, CH)
        lx = t0 + 1 if s < 0 else t1 - 1
        for y in range(F, F + 11):
            m.set(lx, y, 10, f"{MC}ladder[facing=south,waterlogged=false]")
        m.set(lx, F + 10, 10, tr(SP, "south", "top"))
        for (x, y, z) in ((mid, F + 7, 17), (mid, F + 8, 17), (mid, F + 7, 9), (mid, F + 8, 9), (t0, F + 8, 11), (t1, F + 8, 11), (t0, F + 8, 15), (t1, F + 8, 15), (t0, F + 3, 15), (t1, F + 3, 15)):
            m.set(x, y, z, PANE)
        for y in (F + 4, F + 9, F + 14):
            m.set(mid, y, 13, d.lantern())
        for x in range(t0 + 1, t1):
            put(m, x, F + 15, 13, MC + "stripped_spruce_log[axis=x]")
        m.set(mid, F + 15, 13, MC + "stripped_spruce_log[axis=x]")
        for (dx, dz, dy, b) in ((1, 3, 0, barrel()), (1, 4, 0, SU + "sack[open=false]"), (5, 3, 0, chest("west")), (5, 5, 0, SU + "urn"), (1, 6, 0, pot()), (5, 7, 6, chest("west")), (1, 6, 6, MC + "bookshelf"), (1, 7, 6, MC + "crafting_table"), (5, 6, 11, barrel()), (1, 6, 11, MC + "fletching_table")):
            put(m, t0 + dx, F + dy, 9 + dz, b)
        bed(m, t1 - 1 if s < 0 else t0 + 1, F + 6, 11, "red" if s < 0 else "purple"); bed(m, t1 - 2 if s < 0 else t0 + 2, F + 6, 11, "purple" if s < 0 else "red")
        # court
        dragon(m, c + 9 * s + (1 if s < 0 else 0), 37, 9); dragon(m, c + 9 * s + (1 if s < 0 else 0), 42, 9)
        for z in (32, 37, 42):
            pillar(m, c + 14 * s, z, 1, 7); m.set(c + 14 * s, 8, z, campfire()) if False else None
        m.set(c + 8 * s, 1, 34, PA); m.set(c + 8 * s, 2, 34, campfire())
        for z in (34, 35, 39, 40):
            m.set(c + 19 * s, 1, z, st(PA, "east" if s > 0 else "west"))
        for x in range(c + 16 * s, c + 23 * s, s):
            m.set(x, 0, 44, GRASS); m.set(x, 1, 44, MC + "azalea_leaves[distance=1,persistent=true,waterlogged=false]")
        for x in range(c + 7 * s, c + 13 * s, s):                         # treasure under the terrace: a strongroom each side
            pass
    m.set(c, top + 0, b1 + 2, m.get(c, top, b1 + 2))
    return m, (c, 1, WZ - 1)


def market():
    """Market hall of posts and shingles round a yard: gold from the rivers, wine, iron, wool, honey."""
    WX, WZ = 37, 25
    m = new(WX, 18, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z))
    for x0, z0, x1, z1, ax in ((3, 2, 33, 7, "x"), (2, 10, 7, 21, "z"), (29, 10, 34, 21, "z")):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                back = z == z0 if ax == "x" else x == (x0 if x0 < c else x1)
                side = x in (x0, x1) if ax == "x" else z in (z0, z1)
                front = z == z1 if ax == "x" else x == (x1 if x0 < c else x0)
                k = x - x0 if ax == "x" else z - z0
                if back or side:
                    for y in (1, 2):
                        murus(m, x, y, z, "x" if (back and ax == "x") or (side and ax == "z") else "z")
                    for y in (3, 4):
                        m.set(x, y, z, BARE if k % 5 == 0 or side and (back or front) else f"{SP}_planks")
                elif front and k % 5 == 0:
                    for y in range(1, 5):
                        m.set(x, y, z, BARE)
        ring_beam(m, x0, z0, x1, z1, 5, MC + "stripped_spruce_log")
        shingles(m, x0, z0, x1, z1, 6, axis=ax)
        for k in range(1, (x1 - x0 if ax == "x" else z1 - z0)):
            G = [MC + "raw_gold_block", MC + "gold_block", pot(), None, None, barrel(), barrel("south"), SU + "urn", None, None, MC + "brown_wool", MC + "white_wool", MC + "red_wool", None, None, MC + "raw_iron_block", MC + "iron_block", MC + "anvil[facing=south]", None, None, MC + "honey_block", MC + "honeycomb_block", pot(), None, None, SU + "sack[open=false]", MC + "hay_block[axis=x]", barrel(), None, None][(k - 1 + (0 if ax == "x" else 5 if x0 < c else 15)) % 30]
            if ax == "x":
                put(m, x0 + k, 1, z0 + 1, G) if G else None
                if k % 5 in (1, 2, 3):
                    m.set(x0 + k, 1, z1 - 1, f"{SP}_planks"); put(m, x0 + k, 2, z1 - 1, [None, pot(), MC + "purple_carpet", MC + "red_carpet"][k % 5])
                if k % 5 == 2:
                    spot(m, SELL, x0 + k, 1, z1 - 2, "south"); spot(m, BUY, x0 + k, 1, z1 + 1, "north"); m.set(x0 + k, 5, z0 + 2, MC + "stripped_spruce_log[axis=x]"); m.set(x0 + k, 4, z0 + 2, d.lantern())
            else:
                bx, fx, look = (x0 + 1, x1 - 1, "east") if x0 < c else (x1 - 1, x0 + 1, "west")
                put(m, bx, 1, z0 + k, G) if G else None
                if k % 5 in (1, 2, 3):
                    m.set(fx, 1, z0 + k, f"{SP}_planks"); put(m, fx, 2, z0 + k, [None, pot(), MC + "purple_carpet", MC + "red_carpet"][k % 5])
                if k % 5 == 2:
                    spot(m, SELL, fx + (-1 if look == "east" else 1), 1, z0 + k, look); spot(m, BUY, fx + (2 if look == "east" else -2), 1, z0 + k, OPP[look]); m.set(bx, 5, z0 + k, MC + "stripped_spruce_log[axis=x]") if False else None
    for x in range(c - 2, c + 3):                                         # basin
        for z in range(12, 17):
            e = abs(x - c) == 2 or z in (12, 16)
            m.set(x, 0, z, PA if e else WATER); m.set(x, 1, z, sl(PA) if e else None)
    m.set(c, 0, 14, PA); pillar(m, c, 14, 1, 4); spot(m, WET, c, 1, 17, "north"); spot(m, WET, c - 3, 1, 14, "east"); spot(m, TALK, c + 5, 1, 12, "east"); spot(m, TALK, c + 7, 1, 12, "west"); dragon(m, c - 6, 22, 7); dragon(m, c + 7, 22, 7)
    return m, (c, 1, WZ - 1)


def falx_hall():
    """Hall of the falx bearers: a long house in two storeys round a drill yard, forge, straw men, dragon standards."""
    WX, WZ = 37, 29
    m = Model(WX, 28, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); ground(m, 1, 12, WX - 2, WZ - 1, [MC + "coarse_dirt", MC + "gravel", MC + "dirt_path", MC + "coarse_dirt"])
    x0, z0, x1, z1 = 4, 2, 32, 11
    masonry(m, x0, z0, x1, z1, 0, 0, [MC + "cobblestone"]); m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, f"{SP}_planks")
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = x in (x0, x1) or z in (z0, z1)
            ax = "x" if z in (z0, z1) else "z"
            k = x - x0 if ax == "x" else z - z0
            if e:
                for y in range(1, 5):
                    murus(m, x, y, z, ax)
                for y in range(5, 10):
                    m.set(x, y, z, BARE if k % 4 == 0 or x in (x0, x1) and z in (z0, z1) else MC + f"stripped_spruce_log[axis={ax}]" if y in (5, 9) else DAUB if y != 6 else MC + "red_terracotta")
            else:
                m.set(x, 5, z, f"{SP}_planks")
    shingles(m, x0, z0, x1, z1, 10)
    door(m, c, 1, z1, "dark_oak"); m.set(c, 3, z1, CH); m.set(c - 1, 3, z1, CH); m.set(c + 1, 3, z1, CH)
    for x in range(x0 + 2, x1, 4):
        for z in (z0, z1):
            m.set(x, 7, z, PANE); m.set(x, 8, z, PANE); m.set(x, 3, z, PANE) if abs(x - c) > 2 else None
    for x in range(x0 + 4, x1 - 2, 5):
        for y in (1, 2, 3, 4):
            put(m, x, y, 6, BARE)
        m.set(x + 1, 4, 6, d.lantern()); m.set(x + 1, 9, 6, d.lantern()); [put(m, x + 1, 10, z, MC + "stripped_spruce_log[axis=z]") for z in range(z0 + 1, z1)]
    for i, x in enumerate(range(x0 + 1, x1, 2)):
        if abs(x - c) > 0:
            bed(m, x, 1, z0 + 1, ("red", "purple", "brown")[i % 3])
        bed(m, x, 6, z0 + 1, ("brown", "red", "purple")[i % 3])
        if x < x1 - 4:
            bed(m, x, 6, z1 - 1, ("purple", "brown", "red")[i % 3], "south")
    for i in range(5):                                                    # stair to the upper floor at the east end
        for z in (z1 - 2, z1 - 1):
            m.set(x1 - 6 + i, 1 + i, z, st(SP, "east"))
            for y in range(1, 1 + i):
                put(m, x1 - 6 + i, y, z, f"{SP}_planks")
            for y in range(2 + i, 5 + i):
                m.set(x1 - 6 + i, y, z, None) if y <= 8 else None
    for x in range(x1 - 6, x1 - 1):
        m.set(x, 6, z1 - 3, fence(SP)); 
    for i in range(5):
        for z in (z1 - 2, z1 - 1):
            if 1 + i == 5:
                m.set(x1 - 6 + i, 5, z, st(SP, "east"))
    hearth(m, c - 6, 6 + 1, PA) if False else None
    for x, b in ((x0 + 1, chest()), (x0 + 1, barrel())):
        pass
    for k, z in enumerate((5, 6, 7, 8, 9, 10)):
        put(m, x0 + 1, 1, z, [barrel(), chest("east"), SU + "sack[open=false]", MC + "fletching_table", MC + "smithing_table", barrel()][k]); put(m, x0 + 1, 6, z, [chest("east"), None, barrel(), None, None, None][k]) if k in (0, 2) else None
    table(m, c + 4, 8, 1); table(m, c - 4, 8, 1)
    # yard
    cg.g.shed(m, 2, 15, 8, 20, h=3, back="staves") if False else None
    for x in range(2, 9):
        for z in (15, 20):
            for y in (1, 2, 3):
                m.set(x, y, z, BARE if x in (2, 5, 8) else (PA if y == 1 else f"{SP}_planks") if z == 15 else None)
    hip(m, 2, 15, 8, 20, 4, DO, SP, over=1)
    m.set(3, 1, 16, MC + "blast_furnace[facing=south,lit=true]"); m.set(4, 1, 16, MC + "blast_furnace[facing=south,lit=false]"); m.set(5, 1, 18, MC + "anvil[facing=east]"); m.set(7, 1, 16, MC + "water_cauldron[level=3]"); m.set(6, 1, 16, barrel()); m.set(3, 1, 19, MC + "grindstone[face=floor,facing=south]")
    for i, (x, z) in enumerate(((14, 17), (18, 17), (22, 17), (27, 15), (31, 15))):
        m.set(x, 1, z, fence(SP)); m.set(x, 2, z, MC + ("hay_block[axis=y]" if i < 3 else "target")); m.set(x, 3, z, MC + "carved_pumpkin[facing=south]") if i < 3 else None
    for x in range(1, WX - 1):
        if abs(x - c) > 2:
            for y in (1, 2):
                murus(m, x, y, WZ - 2, "x")
            m.set(x, 3, WZ - 2, sl(PA) if x % 2 else PA)
    for z in range(12, WZ - 2):
        for x in (1, WX - 2):
            for y in (1, 2):
                murus(m, x, y, z, "z")
            m.set(x, 3, z, sl(PA) if z % 2 else PA)
    for s in (-1, 1):
        for y in range(1, 6):
            m.set(c + 3 * s, y, WZ - 2, PA)
        m.set(c + 3 * s, 6, WZ - 2, campfire()); dragon(m, c + 7 * s + 2, 25, 8)
    table(m, 29, 20); table(m, 29, 24); m.set(33, 1, 25, barrel()); m.set(33, 1, 24, barrel()); m.set(33, 2, 24, barrel("west"))
    return m, (c, 1, WZ - 1)


def dacian_walls():
    out = {}
    for k, (m, off) in gal.murus_walls().items():
        for p, b in list(m.blocks.items()):
            x, y, z = p
            if y > 0 and b in gal.RUBBLE:
                b = PA if (x + z + y) % 2 else SB if (x + y * 2) % 5 else AN
            b = b.replace("minecraft:oak_", "minecraft:spruce_").replace("minecraft:stripped_oak_", "minecraft:stripped_spruce_").replace("minecraft:cobblestone_", "minecraft:polished_andesite_") if "_wall[" not in b else b.replace("minecraft:cobblestone_wall", "minecraft:andesite_wall")
            b = b.replace(gal.REED2 + "_", SP + "_").replace(gal.REED + "_", DO + "_").replace("minecraft:green_wall_banner", "minecraft:purple_wall_banner").replace("minecraft:yellow_wall_banner", "minecraft:red_wall_banner").replace("minecraft:green_bed", "minecraft:red_bed")
            m.blocks[p] = b
        out[k] = (m, off)
    return out


# ------------------------------------------------------------------ the wonder

def sun_mountain():
    """Five terraces, stairs in the middle of the front, columns and round sanctuaries on them, the chamber of the sun inside, the
    golden disc on its gate at the top."""
    N = 121
    m = Model(N, 92, N)
    c, cz = N // 2, 56
    S = 6                                                                 # height of a terrace
    half = [54, 45, 36, 27, 18]

    def level(x, z):
        """number of terraces at a column: rounded squares, the front a little drawn out"""
        dx, dz = abs(x - c), abs(z - cz)
        k = 0
        for i, h in enumerate(half):
            r = (dx ** 5 + dz ** 5) ** 0.2
            if r <= h:
                k = i + 1
        return k

    lev = {(x, z): level(x, z) for x in range(-1, N + 1) for z in range(-1, N + 1)}
    for x in range(N):
        for z in range(N):
            k = lev[(x, z)]
            m.set(x, 0, z, GRASS if k == 0 else MC + "stone")
            if k == 0:
                continue
            top = k * S
            nb = [(x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1), (x + 1, z + 1), (x - 1, z - 1), (x + 1, z - 1), (x - 1, z + 1)]
            low = min(lev[q] for q in nb)
            for y in range(1, top + 1):
                if low < k and y > low * S:
                    ax = "x" if lev[(x, z + 1)] < k or lev[(x, z - 1)] < k else "z"
                    murus(m, x, y, z, ax)
                else:
                    m.set(x, y, z, MC + "stone" if y < top - 2 else MC + "dirt" if y < top else None)
            if low < k:
                m.set(x, top + 1, z, PA if (x + z) % 5 == 0 else sl(PA)); m.set(x, top, z, PA)
            else:
                near = min(max(abs(q[0] - x), abs(q[1] - z)) for q in [(x, z)])
                m.set(x, top, z, way(x, z) if k in (2, 4, 5) or (x * 3 + z) % 7 == 0 else GRASS)
    # great stair, eleven wide, with a landing on every terrace
    fronts = [cz + int(h) for h in half]
    for i in range(5):
        zf = fronts[i]
        base = i * S
        for j in range(S):
            z = zf + S - j
            y = base + j + 1
            for x in range(c - 7, c + 8):
                k = abs(x - c)
                for q in range(y + 1, y + 7):
                    m.set(x, q, z, None)
                for q in range(base + 1, y):
                    m.set(x, q, z, PA)
                if k <= 5:
                    m.set(x, y, z, st(PA, "north"))
                else:
                    m.set(x, y, z, PA); m.set(x, y + 1, z, PA if k == 6 and j % 3 == 0 else sl(PA))
        for x in range(c - 5, c + 6):
            m.set(x, base + S + 1, zf, None); m.set(x, base + S, zf, PA)
        for s in (-1, 1):
            for q in range(1, 4):
                m.set(c + 7 * s, base + q, zf + S + 1, PA)
            m.set(c + 7 * s, base + 4, zf + S + 1, campfire())
    # way between the stairs
    for i in range(1, 5):
        for z in range(fronts[i] + S, fronts[i - 1]):
            for x in range(c - 5, c + 6):
                m.set(x, i * S, z, PA if abs(x - c) in (0, 5) else way(x, z))
    # first terrace: altars of the sun and pillars along the rim
    def rim(i, inset, step, h):
        r = half[i] - inset
        y = (i + 1) * S + 1
        for t in range(-r + 3, r - 2, step):
            for x, z in ((c + t, cz - r), (c + t, cz + r), (c - r, cz + t), (c + r, cz + t)):
                if lev.get((x, z), 0) == i + 1 and abs(x - c) > 8 and m.get(x, y, z) == AIR:
                    pillar(m, x, z, y, h)
    rim(0, 3, 6, 7); rim(1, 3, 5, 6); rim(3, 3, 4, 5)
    # second terrace: rows of columns (the square sanctuaries), west and east; third: rings of posts
    for s in (-1, 1):
        y = S + 1
        px, pz = c + 49 * s, cz
        for z in range(cz - 24, cz + 25, 12):
            for ddx in range(-1, 2):
                for ddz in range(-1, 2):
                    m.set(px + ddx, y, z + ddz, st(PA, "east" if ddx < 0 else "west" if ddx > 0 else "south" if ddz < 0 else "north") if (ddx, ddz) != (0, 0) else PA)
            m.set(px, y + 1, z, CH); m.set(px, y + 2, z, campfire())
        y = 3 * S + 1
        rx, rz = c + 31 * s, cz
        for a in range(0, 24):
            x, z = int(round(rx + 3 * math.cos(a * math.pi / 12))), int(round(rz + 12 * math.sin(a * math.pi / 12)))
            if m.get(x, y, z) == AIR and lev[(x, z)] == 3:
                h = 4 if a % 2 else 3
                for q in range(h):
                    m.set(x, y + q, z, BARE)
                m.set(x, y + h, z, sl(PA))
        m.set(rx, y, rz, CH); m.set(rx, y + 1, rz, campfire()); m.set(rx, y, rz - 6, pot()); m.set(rx, y, rz + 6, SU + "urn")
    # grass terraces get junipers
    for (dx, dz, i) in ((-40, 34, 1), (40, 34, 1), (-40, -34, 1), (40, -34, 1), (-49, 40, 0), (49, 40, 0), (-49, -36, 0), (49, -36, 0), (-31, 22, 2), (31, 22, 2), (-31, -24, 2), (31, -24, 2), (-20, 49, 0), (20, 49, 0), (-32, 49, 0), (32, 49, 0), (-22, 40, 1), (22, 40, 1), (-20, -40, 1), (20, -40, 1), (0, -49, 0), (-14, -49, 0), (14, -49, 0)):
        x, z = c + dx, cz + dz
        if lev[(x, z)] != i + 1:
            continue
        y = (i + 1) * S + 1
        m.set(x, y - 1, z, MC + "coarse_dirt")
        for q in range(9):
            r = 0 if q == 0 else 1.5 if q < 5 else 1.0 if q < 7 else 0.3
            for a in (-1, 0, 1):
                for b in (-1, 0, 1):
                    if math.hypot(a, b) <= r:
                        put(m, x + a, y + q, z + b, MC + "spruce_leaves[distance=1,persistent=true,waterlogged=false]")
            if q < 7:
                m.set(x, y + q, z, TREE)
    # crown: the gate of the sun
    Y = 5 * S + 1
    gold = lambda x, y, z: MC + "gold_block" if (x * 3 + y * 5) % 11 else MC + "raw_gold_block"
    R, cy, gz = 15.5, Y + 23, cz - 4
    for s in (-1, 1):                                                     # two stepped piers
        for y in range(Y, Y + 24):
            w = 4 if y < Y + 4 else 3 if y < Y + 12 else 2
            for dx in range(-w, w + 1):
                for dz in range(-w + (w > 2), w + 1 - (w > 2)):
                    x, z = c + 17 * s + dx, gz + dz
                    if x in range(N):
                        m.set(x, y, z, LIMED if (y - Y) % 6 == 5 else PA if (dx + y) % 2 else SB) if lev[(max(0, min(N - 1, x)), z)] == 5 or y > Y else None
        m.set(c + 17 * s, Y + 24, gz, GOLD); m.set(c + 17 * s, Y + 25, gz, campfire())
    for x in range(c - 6, c + 7):                                         # foot of the disc
        for z in range(gz - 3, gz + 4):
            for y in range(Y, Y + 9):
                k = abs(x - c) + (y - Y) * 0.35
                if k <= 6 and abs(z - gz) <= 3 - (y - Y) // 3:
                    m.set(x, y, z, PA if (x + y) % 2 else SB)
    for x in range(c - 24, c + 25):
        for y in range(cy - 24, cy + 25):
            q = math.hypot(x - c, y - cy)
            a = math.atan2(y - cy, x - c)
            if q <= R:
                for z in (gz - 1, gz, gz + 1):
                    ring = int(q)
                    if z == gz or q > R - 1.6 or q < 4.5 or 8.5 < q < 10:
                        m.set(x, y, z, gold(x, y, z) if ring not in (6, 7, 11, 12) else GOLD)
                if q < 2.4:
                    for z in (gz - 2, gz + 2):
                        m.set(x, y, z, MC + "gold_block")
                if q < 1.2:
                    for z in (gz - 2, gz + 2):
                        m.set(x, y, z, MC + "sea_lantern")
            elif q <= R + 7:                                              # sixteen straight rays, long and short
                i = (a / (2 * math.pi) * 16) % 1
                w = abs(i - round(i)) * 2 * math.pi / 16 * q
                n = int(round(a / (2 * math.pi) * 16)) % 2
                L = 6.6 if n == 0 else 4.2
                if q <= R + L and w <= 2.3 * (1 - (q - R) / (L + 0.8)):
                    m.set(x, y, gz, gold(x, y, gz)) if y > Y + 7 or abs(x - c) > 6 else None
    for x in range(c - 19, c + 20):                                       # beams hold it between the piers
        for y in (cy, ):
            if abs(x - c) > R - 1:
                m.set(x, y, gz, GOLD)
    for i in range(8):                                                    # ring of fires on the top
        a = i * math.pi / 4 + math.pi / 8
        x, z = int(round(c + 15 * math.cos(a))), int(round(cz + 3 + 12 * math.sin(a)))
        if lev[(x, z)] == 5 and m.get(x, Y, z) == AIR:
            m.set(x, Y, z, PA); m.set(x, Y + 1, z, campfire())
    for x in range(c - 7, c + 8):                                         # andesite sun in the paving
        for z in range(cz + 3, cz + 18):
            q = math.hypot(x - c, z - (cz + 9))
            if q <= 6.4:
                m.set(x, Y - 1, z, PA if q > 5.4 or int((math.atan2(z - cz - 9, x - c) + math.pi) / (2 * math.pi) * 20) % 2 else AN)
    m.set(c, Y, cz + 9, CH); m.set(c, Y + 1, cz + 9, MC + "candle[candles=4,lit=true,waterlogged=false]")
    # chamber of the sun: doors beside the stair on the third terrace lead into the mountain
    F = 3 * S + 1
    zf = fronts[3]
    A = 12
    for x in range(c - A - 1, c + A + 2):
        for z in range(cz - A - 1, cz + A + 2):
            q = math.hypot(x - c, z - cz)
            for y in range(F - 1, F + 10):
                r = A - max(0, y - F - 5) * 1.4
                if y == F - 1:
                    if q <= A + 1:
                        m.set(x, y, z, PA if int((math.atan2(z - cz, x - c) + math.pi) / (2 * math.pi) * 24) % 2 or q > A - 1 else NS + "white_chalk")
                elif q <= r:
                    m.set(x, y, z, None)
                elif q <= r + 1.8:
                    m.set(x, y, z, PA if (x + y + z) % 3 else GOLD if y == F + 4 else SB)
            if q <= A:
                m.set(x, F + 10, z, PA if (x + z) % 3 else SB)
    for s in (-1, 1):
        for z in range(cz, zf + 1):
            for x in range(c + 9 * s - 2, c + 9 * s + 3):
                k = abs(x - c - 9 * s)
                if math.hypot(x - c, z - cz) <= A:
                    continue
                for y in range(F - 1, F + 5):
                    m.set(x, y, z, PA if y == F - 1 or k == 2 or y == F + 4 else None if not (y == F + 3 and k == 1) else st(PA, "west" if x < c + 9 * s else "east", "top"))
        for x in range(c + 9 * s - 2, c + 9 * s + 3):
            m.set(x, F + 5, zf, PA if abs(x - c - 9 * s) < 2 else sl(PA)) if F + 5 <= 4 * S else None
        m.set(c + 9 * s, F + 4, zf, GOLD); m.set(c + 7 * s if s > 0 else c - 7, F + 2, zf + 1, SU + "sconce_wall[facing=south,lit=true]"); m.set(c + 11 * s, F + 2, zf + 1, SU + "sconce_wall[facing=south,lit=true]")
        for z in (cz + 16, cz + 22):
            m.set(c + 8 * s if s > 0 else c - 8, F + 2, z, SU + "sconce_wall[facing=east,lit=true]") if m.get(c + (7 if s > 0 else -11), F + 2, z) != AIR and s > 0 else None
    for i in range(12):
        a = i * math.pi / 6 + math.pi / 12
        x, z = int(round(c + 9 * math.cos(a))), int(round(cz + 9 * math.sin(a)))
        y = F
        while y < F + 10 and m.get(x, y, z) == AIR:
            m.set(x, y, z, PA if y == F else GOLD if y == F + 5 else LIMED); y += 1
        x, z = int(round(c + 11 * math.cos(a + math.pi / 12))), int(round(cz + 11 * math.sin(a + math.pi / 12)))
        if m.get(x, F, z) == AIR and not (z > cz + 5 and 6 < abs(x - c) < 12):
            m.set(x, F, z, [chest("east" if x < c else "west"), MC + "gold_block", SU + "urn", MC + "raw_gold_block", chest("north" if z > cz else "south"), pot()][i % 6])
    for x in range(c - 2, c + 3):
        for z in range(cz - 2, cz + 3):
            q = math.hypot(x - c, z - cz)
            m.set(x, F, z, PA if q < 1.6 else sl(PA)) if q <= 2.6 else None
    for y in range(F + 1, F + 4):
        m.set(c, y, cz, MC + "gold_block")
    m.set(c - 1, F + 3, cz, MC + "gold_block"); m.set(c + 1, F + 3, cz, MC + "gold_block"); m.set(c, F + 4, cz, MC + "sea_lantern")
    for dx, dz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        m.set(c + dx, F + 1, cz + dz, campfire())
    light(m, c - 5, F + 8, cz, 2) if m.get(c - 5, F + 9, cz) != AIR else None; light(m, c + 5, F + 8, cz, 2) if m.get(c + 5, F + 9, cz) != AIR else None
    # the way to it
    for x in range(c - 5, c + 6):
        for z in range(fronts[0] + S + 1, N):
            m.set(x, 0, z, way(x, z))
    return m, (c, 1, N - 1)


PIECES = {"wonder/sun_mountain": sun_mountain, "capital/agora": agora, "capital/vines": vines, "capital/kings_house": kings_house, "capital/market": market, "capital/falx_hall": falx_hall}
PIECES.update({f"capital/{k}": (lambda k=k: corner(k)) for k in ("sun_stone", "dragon", "fire", "basin", "pillars")})

if __name__ == "__main__":
    save(PIECES, dacian_walls, "thracia")
