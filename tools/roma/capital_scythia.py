"""Gelonos, wooden capital of the Scythians (docs/systeme/hauptstaedte.md): the square of the great hearth, the king's court of felt
halls behind a palisade, the mound of the sword, market of the Greek traders, camp of the riders, the wooden rampart; in the
steppe the wonder: a royal kurgan thirty-four blocks high with a spiral way to the golden stag on its top and the grave
chamber of the king in its heart.

    python3 tools/roma/capital_scythia.py [part of a name ...]

Front = south (+z), anchor = front centre on the ground. Squares carry spots for the townspeople, see squares.py.
"""
import math, random, sys
from peoples_scythia import *
from capital_graecia import capsule
from capital_gallia import save, light
import capital_germania as cg
from squares import new, spot, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK

GOLD = "rebuildrome:gilded_stone"
LOG, BARE, DARK = log("spruce"), log("spruce", stripped=True), MC + "stripped_dark_oak_log[axis=y]"
GRASSY = [GRASS, GRASS, MC + "coarse_dirt", GRASS, GRASS, GRASS, MC + "dirt_path"]
WAY = [MC + "dirt_path", MC + "packed_mud", MC + "dirt_path", MC + "coarse_dirt", MC + "dirt_path"]
STEPS = MC + "andesite"


def way(x, z):
    return mix(WAY, x, 0, z)


def rail_wall(m, cells, h=4):
    """Palisade: every other trunk ends in a point."""
    for x, z in cells:
        for y in range(1, h + 1):
            m.set(x, y, z, BARE if (x + z) % 2 else LOG)
        m.set(x, h + 1, z, fence(SP) if (x + z) % 2 else None)


def awning_stall(m, x, z, goods, colour="red", w=5):
    """Felt roof on four poles, goods on a board."""
    for dx in (0, w - 1):
        for dz in (0, 3):
            for y in (1, 2, 3):
                m.set(x + dx, y, z + dz, fence(SP))
    for dx in range(-1, w + 1):
        for dz in range(-1, 5):
            m.set(x + dx, 4, z + dz, sl(chalk(colour if dx % 2 else "white"), "bottom"))
    for k in range(1, w - 1):
        m.set(x + k, 1, z, goods[k % len(goods)]); m.set(x + k, 1, z + 3, f"{SP}_planks"); m.set(x + k, 2, z + 3, [pot(), MC + colour + "_carpet", MC + "white_carpet"][k % 3])
    spot(m, SELL, x + w // 2, 1, z + 2, "south"); spot(m, BUY, x + w // 2, 1, z + 5, "north")


def rider(m, x, z, face="south", stone_=None):
    """Horseman of stone, ten blocks long and as high, looking along x (east/west) or z."""
    B = stone_ or (lambda a, b, c: mix(STONES, a, b, c))
    dx, dz = STEP[face]
    P = lambda f, s, y: (x + dx * f - dz * s, y, z + dz * f + dx * s)
    for y in range(1, 5):
        for f, s in ((-3, -1), (-3, 1), (3, -1), (3, 1)):
            m.set(*P(f, s, y), B(x + f, y, z + s))
    for f in range(-4, 5):
        for s in (-1, 0, 1):
            for y in (4, 5, 6):
                if not (abs(s) == 1 and y == 6 and abs(f) > 2):
                    m.set(*P(f, s, y), B(x + f, y, z + s))
    for k, (f, y) in enumerate(((4, 7), (4, 8), (5, 8), (5, 9), (6, 9), (7, 9), (6, 10), (7, 8))):
        m.set(*P(f, 0, y), B(x + f, y, z))
    m.set(*P(5, 0, 10), wall(MC + "andesite")); m.set(*P(-5, 0, 5), wall(MC + "andesite")); m.set(*P(-5, 0, 4), wall(MC + "andesite"))
    for y in range(7, 11):
        m.set(*P(0, 0, y), B(x, y, z + 1))
    for s in (-1, 1):
        m.set(*P(0, 2 * s, 5), B(x, 1, s)); m.set(*P(0, 2 * s, 4), B(x, 2, s)); m.set(*P(0, s, 9), B(x, 9, s)); m.set(*P(0, s, 8), wall(MC + "andesite"))
    m.set(*P(0, 0, 11), MC + "chiseled_stone_bricks"); m.set(*P(0, 0, 12), wall(MC + "andesite"))
    for y in range(5, 14):
        m.set(*P(1, 2, y), wall(MC + "andesite") if y < 13 else MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    for f in range(-4, 5):
        for s in range(-2, 3):
            m.set(*P(f, s, 0), MC + "polished_andesite" if abs(s) < 2 else MC + "cobblestone")


# ------------------------------------------------------------------ squares

def agora():
    """The square of the great hearth: the fire of the hearth goddess on a round mound, horse-tail standards in a ring, wagons of the
    traders, rails for a hundred horses."""
    n = 37
    m = new(n, 18, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, way(x, z) if q < 14 or min(abs(x - c), abs(z - c)) < 2 or max(abs(x - c), abs(z - c)) > c - 2 else mix(GRASSY, x, 0, z))
            if q <= 5.5:
                m.set(x, 1, z, sl(MC + "andesite") if q > 4.5 else mix(STONES, x, 1, z))
                if q <= 3.4:
                    m.set(x, 2, z, sl(MC + "andesite") if q > 2.4 else mix(STONES, x, 2, z))
    for x in range(c - 1, c + 2):
        for z in range(c - 1, c + 2):
            m.set(x, 3, z, campfire() if (x + z) % 2 == 0 else MC + "gold_block" if False else sl(MC + "polished_andesite"))
    m.set(c, 3, c, MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
    for i in range(8):
        a = i * math.pi / 4 + math.pi / 8
        x, z = c + int(round(9 * math.cos(a))), c + int(round(9 * math.sin(a)))
        standard(m, x, z, h=8 + i % 2, banner_=True)
        x, z = c + int(round(6.6 * math.cos(a))), c + int(round(6.6 * math.sin(a)))
        if m.get(x, 1, z) == AIR:
            look = ("west" if x > c else "east") if abs(x - c) > abs(z - c) else ("north" if z > c else "south")
            m.set(x, 1, z, st(SP, OPP[look])); spot(m, SIT, x, 1, z, look)
    spot(m, PRAY, c, 1, c + 7, "north"); spot(m, PRAY, c - 1, 1, c - 7, "south"); spot(m, VIEW, c + 7, 1, c, "west"); spot(m, PLAY, c - 8, 1, c + 5, "east")
    wagon(m, 3, 4, "white"); wagon(m, n - 8, 4, "red")
    for i, (x, z, col, G) in enumerate(((3, n - 9, "red", [SU + "urn", pot(), SU + "urn"]), (n - 8, n - 9, "yellow", [MC + "brown_wool", MC + "white_wool", MC + "black_wool"]),
                                       (10, 3, "orange", [barrel(), SU + "sack[open=false]", HAYB()]), (n - 15, 3, "red", [MC + "raw_gold_block", MC + "gold_block", MC + "raw_iron_block"]))):
        awning_stall(m, x, z, G, col)
    for x in (2, n - 3):
        hitching(m, x, 16, 5, "z")
        m.set(x, 1, 22, MC + "hay_block[axis=y]") if False else None
    for s in (-1, 1):
        cg.g.god_post(m, c + 5 * s, n - 4, 6) if False else m.set(c + 5 * s, 1, n - 4, MC + "polished_andesite")
        m.set(c + 5 * s, 2, n - 4, campfire())
    spot(m, TALK, 9, 1, 14, "east"); spot(m, TALK, 11, 1, 14, "west"); spot(m, TALK, n - 11, 1, 22, "west")
    return m, (c, 1, n - 1)


def HAYB():
    return MC + "hay_block[axis=x]"


def pasture():
    """Pasture of the royal mares with a stream, felt shelter, kumis bags and a stone warrior."""
    WX, WZ = 27, 23
    m = new(WX, 14, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, mix([GRASS, GRASS, GRASS, MC + "coarse_dirt", GRASS], x, 0, z) if z < 18 else way(x, z) if abs(x - c) < 2 or z > 20 else GRASS)
    for x in range(1, WX - 1):
        for z in (1, 17):
            if not (z == 17 and abs(x - c) < 2):
                m.set(x, 1, z, fence(SP) if x % 4 else POST)
    for z in range(1, 18):
        for x in (1, WX - 2):
            m.set(x, 1, z, fence(SP) if z % 4 else POST)
    for z in range(3, 16):                                                # stream
        x = 18 + int(round(1.6 * math.sin(z * 0.6)))
        for k in (0, 1):
            m.set(x + k, 0, z, MC + "water[level=0]")
        for k in (-1, 2):
            m.set(x + k, 0, z, MC + ("gravel" if z % 3 else "mossy_cobblestone"))
    for x in (4, 5, 6, 7, 8, 9):                                          # shelter
        for z in (4, 5, 6):
            m.set(x, 3, z, sl(chalk("white" if x % 2 else "light_gray"), "bottom"))
        m.set(x, 1, 3, MC + "white_wool"); m.set(x, 2, 3, MC + ("red_wool" if x % 2 else "orange_wool"))
    for x in (4, 9):
        for y in (1, 2):
            m.set(x, y, 6, fence(SP))
    m.set(5, 1, 4, SU + "fodder[layers=5]"); m.set(7, 1, 4, MC + "hay_block[axis=x]"); m.set(8, 1, 4, MC + "hay_block[axis=y]")
    rack(m, 4, 12); rack(m, 10, 13); standard(m, c - 4, 20, 7); standard(m, c + 4, 20, 7); stele(m, 23, 5, 1, True); stele(m, 23, 12, 1, False)
    for x, z in ((3, 9), (12, 5), (13, 11), (22, 8), (7, 15), (24, 15)):
        put(m, x, 1, z, MC + ("tall_grass[half=lower]" if False else "short_grass"))
    spot(m, WET, 16, 1, 10, "east"); spot(m, VIEW, c - 2, 1, 19, "north"); spot(m, VIEW, c + 2, 1, 19, "north"); spot(m, VIEW, 22, 1, 7, "north")
    return m, (c, 1, WZ - 1)


def corner(kind):
    n = {"warrior": 7, "standards": 7, "fire": 9, "wagon": 11, "well": 9}[kind]
    m = new(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, way(x, z) if (x + z * 2) % 5 else GRASS)
    if kind == "warrior":
        for x in range(c - 1, c + 2):
            for z in (1, 2, 3):
                m.set(x, 0, z, MC + "cobblestone")
        stele(m, c, 2, 1, True); m.set(c, 1, 3, pot()); m.set(1, 1, 1, MC + "short_grass"); spot(m, PRAY, c, 1, 5, "north")
    elif kind == "standards":
        for k in (1, c, n - 2):
            standard(m, k, 2, 7 if k == c else 5)
        m.set(c, 1, 4, MC + "polished_andesite"); m.set(c, 2, 4, campfire()); spot(m, VIEW, c - 1, 1, 5, "north")
    elif kind == "fire":
        for x in range(c - 1, c + 2):
            for z in range(c - 1, c + 2):
                m.set(x, 0, z, MC + "cobblestone"); m.set(x, 1, z, sl(MC + "andesite") if (x, z) != (c, c) else campfire())
        for i, (dx, dz) in enumerate(((-3, 0), (3, 0), (0, -3), (-2, 2), (2, 2), (-2, -2), (2, -2))):
            m.set(c + dx, 1, c + dz, MC + ("red", "orange", "yellow", "white")[i % 4] + "_carpet")
            look = ("east" if dx < 0 else "west") if abs(dx) >= abs(dz) else ("south" if dz < 0 else "north")
            spot(m, TALK, c + dx, 1, c + dz, look)
        rack(m, 1, 0); m.set(n - 2, 1, 1, barrel())
    elif kind == "wagon":
        wagon(m, 3, 1, "orange"); m.set(1, 1, 3, MC + "hay_block[axis=y]"); m.set(1, 1, 5, barrel()); m.set(9, 1, 4, SU + "sack[open=false]"); spot(m, TALK, 1, 1, 8, "east"); spot(m, TALK, 3, 1, 9, "west")
    else:
        for x in range(c - 1, c + 2):
            for z in range(c - 1, c + 2):
                m.set(x, 0, z, MC + "water[level=0]" if (x, z) == (c, c) else MC + "cobblestone"); m.set(x, 1, z, None if (x, z) == (c, c) else wall(MC + "andesite") if (x + z) % 2 else mix(STONES, x, 1, z))
        for y in range(1, 6):
            m.set(c - 3, y, c, POST)
        for k in range(-5, 3):                                            # sweep
            put(m, c - 3 + (k if k > -4 else -4) + 0, 6 + (1 if k < -1 else 0), c, fence(SP)) if 0 <= c - 3 + k else None
        for x in range(c - 4, c + 1):
            m.set(x, 6, c, MC + "stripped_spruce_log[axis=x]")
        m.set(c, 5, c, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 4, c, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 3, c, MC + "cauldron")
        spot(m, WET, c, 1, c + 2, "north"); m.set(n - 2, 1, n - 2, pot()); spot(m, TALK, 1, 1, n - 2, "east")
    return m, (c, 1, n - 1)


# ------------------------------------------------------------------ halls

def royal_court():
    """Court of the king of kings: palisade with a gate of tusks and tails, two guest yurts, wagons of the queens, the felt hall of
    the king, twenty-seven blocks across, on a deck of trunks."""
    WX, WZ = 49, 49
    m = Model(WX, 34, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    for x in range(1, WX - 1):
        for z in range(1, WZ):
            if math.hypot(x - c, z - 17) > 15 and z > 6:
                m.set(x, 0, z, way(x, z) if z > 24 or (x + z) % 3 else GRASS)
    cz, R, y0 = 17, 13, 3
    for x in range(WX):
        for z in range(WZ):
            q = math.hypot(x - c, z - cz)
            if q <= R + 2.6:
                m.set(x, 0, z, MC + "coarse_dirt"); m.set(x, 1, z, BARE if q > R + 1.6 else f"{SP}_planks"); m.set(x, 2, z, f"{DO}_planks" if q > R + 1.6 else f"{SP}_planks")
                if q > R + 1.7 and not (z > cz and abs(x - c) < 5):
                    m.set(x, 3, z, fence(DO))
    front = cz + R
    for k, z in enumerate((front + 4, front + 5)):                        # steps
        for x in range(c - 4, c + 5):
            m.set(x, 0, z, MC + "polished_andesite")
    for x in range(c - 4, c + 5):
        for z in range(front, front + 3):
            m.set(x, 1, z, f"{SP}_planks"); m.set(x, 2, z, f"{DO}_planks")
        m.set(x, 1, front + 3, f"{SP}_planks"); m.set(x, 2, front + 3, st(DO, "north")); m.set(x, 1, front + 4, st(DO, "north"))
    crown = yurt(m, c, cz, R, KING, y0=y0, walls=5, crown_gold=True, door_wood="dark_oak", floor=f"{DO}_planks", rise=0.66)
    for x in (c - 1, c + 1):                                              # three doors
        door(m, x, y0, front, "dark_oak", hinge="left" if x < c else "right")
    for x in range(c - 3, c + 4):
        for y in range(y0, y0 + 5):
            if abs(x - c) >= 2:
                m.set(x, y, front, DARK if abs(x - c) == 2 else MC + ("red_wool" if y % 2 else "yellow_wool"))
                if math.hypot(x - c, R) > R + 0.5:
                    pass
            elif y == y0 + 2:
                m.set(x, y, front, MC + "stripped_dark_oak_log[axis=x]")
            elif y > y0 + 2:
                m.set(x, y, front, GOLD if x == c and y == y0 + 3 else MC + ("red_wool" if (x + y) % 2 else "yellow_wool"))
    # porch: a felt canopy on gilded poles
    for s in (-1, 1):
        for y in range(y0, y0 + 6):
            m.set(c + 4 * s, y, front + 2, DARK)
        m.set(c + 4 * s, y0 + 6, front + 2, MC + "gold_block")
        for y in range(1, 11):
            m.set(c + 8 * s, y, front + 4, fence(DO)) if y > 1 else m.set(c + 8 * s, 1, front + 4, MC + "polished_andesite")
        m.set(c + 8 * s, 11, front + 4, GOLD); m.set(c + 8 * s, 12, front + 4, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
        banner(m, c + 8 * s, 10, front + 5, "red", "south"); banner(m, c + 8 * s, 10, front + 3, "yellow", "north"); banner(m, c + 8 * s + 1, 9, front + 4, "black", "east"); banner(m, c + 8 * s - 1, 9, front + 4, "black", "west")
    for x in range(c - 5, c + 6):
        for z in range(front, front + 4):
            y = y0 + 6 if abs(x - c) < 5 else y0 + 5
            if m.get(x, y, z) == AIR:
                m.set(x, y, z, sl(chalk("red" if (abs(x - c)) % 2 else "yellow"), "bottom" if abs(x - c) < 5 else "top"))
    for x in range(c - 4, c + 5):
        put(m, x, y0 + 5, front + 2, MC + "stripped_dark_oak_log[axis=x]") if abs(x - c) < 4 else None
    m.set(c - 2, y0 + 4, front + 2, d.lantern()); m.set(c + 2, y0 + 4, front + 2, d.lantern())
    # inside
    F = y0
    for i in range(10):                                                   # ring of gilded posts
        a = i * 2 * math.pi / 10
        x, z = c + int(round(7.6 * math.cos(a))), cz + int(round(7.6 * math.sin(a)))
        y = F
        while y < 32 and (m.get(x, y, z) == AIR or "trapdoor" in m.get(x, y, z)):
            m.set(x, y, z, MC + "gold_block" if y in (F, F + 5) else DARK if y % 4 else MC + "red_wool"); y += 1
        ix, iz = c + int(round(6.4 * math.cos(a))), cz + int(round(6.4 * math.sin(a)))
        put(m, ix, F + 3, iz, SU + "sconce_wall[facing=%s,lit=true]" % (("west" if x > c else "east") if abs(x - c) > abs(z - cz) else ("north" if z > cz else "south"))) if abs(ix - x) + abs(iz - z) == 1 else None
    for dx in range(-1, 2):                                               # great hearth
        for dz in range(-1, 2):
            m.set(c + dx, F - 1, cz + dz, MC + "polished_andesite"); m.set(c + dx, F, cz + dz, campfire() if (dx + dz) % 2 == 0 else sl(MC + "polished_andesite"))
    m.set(c, crown - 1, cz, MC + "chain[axis=y,waterlogged=false]") if False else None
    for x in range(c - R, c + R + 1):
        for z in range(cz - R, cz + R + 1):
            q = math.hypot(x - c, z - cz)
            if 2.3 < q < 11.6 and m.get(x, F, z) == AIR:
                k = int(q)
                col = "yellow" if abs(x - c) == 1 and z > cz else "red" if abs(x - c) < 1 and z > cz else ("red", "orange", "red", "brown", "white", "red", "yellow")[k % 7] if (x + z) % 5 else "orange"
                m.set(x, F, z, MC + col + "_carpet")
    tz = cz - R + 2                                                       # throne at the back, two steps up
    for x in range(c - 4, c + 5):
        for z in range(cz - R + 1, tz + 3):
            if math.hypot(x - c, z - cz) < R - 0.5:
                m.set(x, F, z, st(DO, "north") if z == tz + 2 else f"{DO}_planks"); [m.set(x, y, z, None) for y in (F + 1, F + 2)]
    for x in range(c - 2, c + 3):
        for y in range(F + 1, F + 6):
            m.set(x, y, tz - 1, GOLD if (abs(x - c) == 2 and y % 2) else MC + ("red_wool" if (x + y) % 2 else "yellow_wool") if abs(x - c) < 2 else DARK)
    m.set(c, F + 1, tz, st(DO, "north")); m.set(c - 1, F + 1, tz, MC + "gold_block"); m.set(c + 1, F + 1, tz, MC + "gold_block"); m.set(c - 1, F + 2, tz, sl(GOLD[:-6] + "stone" if False else MC + "cut_copper") if False else MC + "white_carpet"); m.set(c + 1, F + 2, tz, MC + "white_carpet")
    m.set(c, F + 4, tz, MC + "skeleton_wall_skull[facing=south,powered=false]"); m.set(c, F + 5, tz - 1, MC + "gold_block")
    for s in (-1, 1):
        m.set(c + 3 * s, F + 1, tz, MC + "gold_block"); m.set(c + 3 * s, F + 2, tz, d.lantern(False)); m.set(c + 4 * s, F + 1, tz, chest())
        for k, (dx, dz) in enumerate(((10, -4), (11, -2), (11, 0), (11, 2), (10, 4), (9, 6))):
            x, z = c + dx * s, cz + dz
            f = "west" if s > 0 else "east"
            m.set(x, F, z, [MC + "raw_gold_block", chest(f), barrel(), SU + "urn", chest(f), pot()][k]) if m.get(x, F, z).endswith("_carpet") or m.get(x, F, z) == AIR else None
        for z in (cz - 3, cz - 2, cz + 2, cz + 3):                        # low tables, cushions on both sides
            m.set(c + 5 * s, F, z, sl(SP, "top")); m.set(c + 5 * s, F + 1, z, pot() if z % 2 else MC + "candle[candles=3,lit=true,waterlogged=false]")
            m.set(c + 6 * s, F, z, MC + ("red" if z % 2 else "yellow") + "_wool") if False else None
        bx = c + 8 * s
        bed(m, bx, F, cz - 8, "red") if math.hypot(bx - c, 8) < R - 1 else None
        light(m, c + 4 * s, crown - 3, cz - 3, 2) if False else None
    # guest yurts, queens' wagons, spoils
    for s in (-1, 1):
        yx = c + 17 * s
        yurt(m, yx, 38, 5, NOBLE if s < 0 else FINE, face="east" if s < 0 else "west", floor=f"{SP}_planks"); rugs(m, yx, 38, 5)
        for k, (dx, dz) in enumerate(((-3, -2), (-3, 2), (3, -2), (3, 2), (0, -4), (0, 4))):
            x, z = yx + dx, 38 + dz
            m.set(x, 1, z, [chest(), barrel(), pot(), SU + "urn", chest(), chest("north")][k]) if math.hypot(dx, dz) < 4.5 else None
        bed(m, yx - 3 * s * -1, 1, 38, "red" if s < 0 else "orange") if False else None
    wagon(m, 2, 24, "white"); wagon(m, WX - 7, 24, "white")
    hitching(m, c - 9, 41, 5); hitching(m, c + 4, 41, 5); m.set(c - 8, 1, 40, SU + "fodder[layers=5]"); m.set(c + 6, 1, 40, SU + "fodder[layers=5]")
    # palisade and gate
    rail_wall(m, [(x, WZ - 3) for x in range(0, WX) if abs(x - c) > 4] + [(x, z) for z in range(8, WZ - 3) for x in (0, WX - 1)])
    for s in (-1, 1):
        for x in (c + 4 * s, c + 5 * s):
            for z in (WZ - 4, WZ - 2):
                for y in range(1, 8):
                    m.set(x, y, z, DARK if y % 3 else MC + "red_wool")
        for y in range(1, 8):
            m.set(c + 4 * s, y, WZ - 3, BARE); m.set(c + 5 * s, y, WZ - 3, BARE)
        stele(m, c + 7 * s, WZ - 1, 1, True); m.set(c + 4 * s, 8, WZ - 2, None)
        banner(m, c + 4 * s, 6, WZ - 1, "red", "south"); banner(m, c + 5 * s, 6, WZ - 1, "yellow", "south")
    for x in range(c - 6, c + 7):
        for z in range(WZ - 5, WZ):
            m.set(x, 8, z, chalk("red" if x % 2 else "white") if abs(z - WZ + 3) < 2 else sl(chalk("yellow"), "top")) if z < WZ - 0 else None
            if abs(z - WZ + 3) < 1:
                m.set(x, 9, z, sl(chalk("yellow")))
    m.set(c, 9, WZ - 3, GOLD); m.set(c, 10, WZ - 3, MC + "skeleton_skull[powered=false,rotation=0]"); m.set(c - 1, 7, WZ - 3, d.lantern()); m.set(c + 1, 7, WZ - 3, d.lantern())
    return m, (c, 1, WZ - 1)


def sword_mound():
    """Mound of the sword god: a stepped platform of bundles of brushwood, one side to climb, on top the old iron sword."""
    WX, WZ = 33, 35
    m = Model(WX, 32, WZ)
    c, cz = WX // 2, 15
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z) if abs(x - c) < 3 and z > 28 or max(abs(x - c), abs(z - cz)) > 13 and (x + z) % 3 else GRASS)
    H = 9
    BUND = [f"{MC}spruce_log[axis=x]", f"{MC}spruce_log[axis=z]", MC + "stripped_spruce_log[axis=x]", MC + "stripped_spruce_log[axis=z]"]
    for k in range(3):
        a = 13 - 3 * k
        for y in range(1 + 3 * k, 4 + 3 * k):
            for x in range(c - a, c + a + 1):
                for z in range(cz - a, cz + a + 1):
                    e = abs(x - c) == a or abs(z - cz) == a
                    m.set(x, y, z, (log("spruce", "x" if abs(z - cz) == a else "z") if y % 3 else log("dark_oak", "x" if abs(z - cz) == a else "z")) if e else MC + "packed_mud" if y == 3 + 3 * k and (x + z) % 3 else MC + "dirt" if y < 3 + 3 * k else f"{SP}_planks")
    for i in range(H):                                                    # the way up, south
        z = cz + 13 + 2 - i - 0
        for x in range(c - 2, c + 3):
            y = i + 1
            zz = cz + 15 - i
            for q in range(y, y + 4):
                m.set(x, q, zz, None)
            m.set(x, y, zz, st(SP, "north") if abs(x - c) < 2 else BARE)
            for q in range(1, y):
                m.set(x, q, zz, LOG if (x + q) % 2 else BARE)
            if abs(x - c) == 2:
                m.set(x, y + 1, zz, fence(SP))
    for x in range(c - 2, c + 3):
        for zz in range(cz + 7, cz + 16 - H):
            for q in range(H + 1, H + 4):
                m.set(x, q, zz, None)
    for x in range(c - 1, c + 2):                                         # sword: 13 blocks
        for z in (cz - 1, cz, cz + 1):
            m.set(x, H + 1, z, mix(STONES, x, 1, z))
    IRON = MC + "iron_block"
    for y in range(H + 2, H + 11):
        m.set(c, y, cz, IRON); 
        if y > H + 3:
            m.set(c - 1, y, cz, st(MC + "polished_andesite", "east", "top") if y == H + 4 else IRON) if y == H + 4 else m.set(c - 1, y, cz, IRON)
            m.set(c + 1, y, cz, st(MC + "polished_andesite", "west", "top") if y == H + 4 else IRON)
    for x in range(c - 4, c + 5):
        m.set(x, H + 11, cz, GOLD if abs(x - c) < 4 else st(MC + "polished_andesite", "east" if x < c else "west", "top"))
    for y in range(H + 12, H + 15):
        m.set(c, y, cz, MC + "red_wool" if y % 2 else MC + "stripped_dark_oak_log[axis=y]")
    m.set(c - 1, H + 15, cz, GOLD); m.set(c, H + 15, cz, MC + "gold_block"); m.set(c + 1, H + 15, cz, GOLD); m.set(c, H + 16, cz, sl(MC + "cut_sandstone"))
    for dx, dz in ((-5, -5), (5, -5), (-5, 5), (5, 5)):
        m.set(c + dx, H + 1, cz + dz, MC + "polished_andesite"); m.set(c + dx, H + 2, cz + dz, campfire())
    for s in (-1, 1):
        for a, y in ((11, 4), (8, 7)):
            for z in range(cz - a, cz + a + 1, 5 if a > 9 else 4):
                put(m, c + a * s + (1 if False else 0), y, z, fence(DO)); put(m, c + a * s, y + 1, z, MC + "skeleton_skull[powered=false,rotation=%d]" % (12 if s > 0 else 4))
        stele(m, c + 5 * s, WZ - 4, 1, True); standard(m, c + 9 * s, WZ - 3, 8); m.set(c + 3 * s, H + 1, cz + 3, SU + "urn"); m.set(c + 3 * s, H + 1, cz - 3, barrel())
    m.set(c, H + 1, cz + 4, MC + "polished_andesite"); m.set(c, H + 2, cz + 4, MC + "candle[candles=4,lit=true,waterlogged=false]")
    return m, (c, 1, WZ - 1)


def olbia_market():
    """Market of the Greek traders from the coast: a white house with a tiled roof, amphorae, a ring of felt stalls, the goldsmith."""
    WX, WZ = 37, 27
    m = new(WX, 18, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z))
    WHITE, TILE = NS + "white_chalk", MC + "brick"
    masonry(m, 11, 2, 25, 9, 0, 0, STONES); m.fill(12, 0, 3, 24, 0, 8, f"{SP}_planks")
    masonry(m, 11, 2, 25, 9, 1, 4, [WHITE], corner=NS + "travertine_bricks")
    for x in range(11, 26):
        for z in (2, 9):
            m.set(x, 1, z, NS + "red_kaolin")
    for z in range(2, 10):
        for x in (11, 25):
            m.set(x, 1, z, NS + "red_kaolin")
    roof(m, 11, 2, 25, 9, 5, TILE, TILE, over=1, gable=WHITE, under=None)
    door(m, c, 1, 9, "dark_oak"); m.set(c, 3, 9, NS + "chiseled_travertine")
    for x in (13, 15, 21, 23):
        m.set(x, 2, 9, PANE); m.set(x, 3, 9, PANE); m.set(x, 3, 2, PANE)
    for x in range(12, 25, 3):                                            # porch
        for y in (1, 2, 3):
            m.set(x, y, 12, BARE)
    for x in range(11, 26):
        m.set(x, 4, 12, MC + "stripped_spruce_log[axis=x]")
        for z in (10, 11, 12, 13):
            put(m, x, 5 if z < 12 else 4, z, sl(TILE, "bottom" if z != 13 else "top"))
    m.set(c - 1, 3, 11, None)
    for i, x in enumerate(range(12, 25)):
        if x != c:
            m.set(x, 1, 3, [SU + "urn", barrel(), pot(), chest()][i % 4])
    bed(m, 12, 1, 5, "blue"); hearth(m, 24, 5, MC + "cobblestone") if False else m.set(24, 1, 5, campfire()); m.set(24, 0, 5, MC + "cobblestone"); table(m, 15, 6); table(m, 21, 6); m.set(c, 4, 6, d.lantern()); [put(m, c, 4, z, MC + "stripped_spruce_log[axis=z]") for z in range(3, 9) if z != 6]; m.set(c, 5, 6, MC + "stripped_spruce_log[axis=z]"); m.set(24, 1, 8, MC + "lectern[facing=west,has_book=false,powered=false]")
    for i, (x, z, col, G) in enumerate(((2, 4, "red", [SU + "urn", pot(), SU + "urn"]), (30, 4, "yellow", [MC + "gold_block", MC + "raw_gold_block", MC + "raw_gold_block"]), (2, 17, "orange", [MC + "brown_wool", MC + "white_wool", MC + "black_wool"]),
                                       (11, 18, "yellow", [barrel(), HAYB(), SU + "sack[open=false]"]), (22, 18, "red", [MC + "raw_iron_block", MC + "iron_block", barrel()]), (30, 17, "white", [MC + "honey_block", MC + "honeycomb_block", pot()]))):
        awning_stall(m, x, z, G, col)
    m.set(31, 1, 10, MC + "anvil[facing=east]"); m.set(33, 1, 10, MC + "blast_furnace[facing=south,lit=true]"); m.set(29, 1, 10, MC + "smithing_table")
    spot(m, TALK, 8, 1, 14, "east"); spot(m, TALK, 10, 1, 14, "west"); spot(m, TALK, 28, 1, 14, "west"); standard(m, c, 15, 7) if False else None
    return m, (c, 1, WZ - 1)


def riders():
    """Camp of the king's riders: five yurts round a fire, a long stable, rails, butts to shoot at from the saddle."""
    WX, WZ = 41, 33
    m = Model(WX, 20, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z) if math.hypot((x - c) / 1.3, z - 18) < 12 or abs(x - c) < 3 and z > 18 else mix(GRASSY, x, 0, z))
    for i in range(6, 35):                                                # stable along the north
        for z in range(2, 7):
            m.set(i, 0, z, mix([MC + "coarse_dirt", MC + "podzol[snowy=false]", MC + "coarse_dirt"], i, 0, z))
        for y in (1, 2, 3):
            m.set(i, y, 2, BARE if i % 4 == 2 else f"{SP}_planks"); m.set(i, y, 7, BARE if i % 4 == 2 else None)
        if i % 4 == 2:
            for z in (3, 4, 5):
                m.set(i, 1, z, fence(SP))
        else:
            m.set(i, 1, 3, SU + "fodder[layers=%d]" % (3 + i % 4) if i % 4 != 1 else MC + "water_cauldron[level=3]")
        m.set(i, 4, 2, MC + "stripped_spruce_log[axis=x]"); m.set(i, 4, 7, MC + "stripped_spruce_log[axis=x]")
    for x in (6, 34):
        for z in range(2, 8):
            for y in (1, 2, 3):
                m.set(x, y, z, BARE if z % 3 == 1 else f"{SP}_planks")
            m.set(x, 4, z, MC + "stripped_spruce_log[axis=z]")
    roof(m, 6, 2, 34, 7, 5, SP, DO, over=1, gable=f"{SP}_planks")
    for (x, z, f, sch) in ((6, 15, "east", FINE), (34, 15, "west", NOBLE), (7, 26, "east", NOBLE), (33, 26, "west", FINE)):
        yurt(m, x, z, 5, sch, face=f, floor=f"{SP}_planks"); rugs(m, x, z, 5)
        for k, (dx, dz) in enumerate(((-3, -3), (0, -4), (3, -3), (-3, 3), (0, 4), (3, 3))):
            if math.hypot(dx, dz) < 4.6:
                m.set(x + dx, 1, z + dz, [chest(), MC + "fletching_table", barrel(), SU + "sack[open=false]", chest("north"), pot()][k])
        s = 1 if f == "east" else -1
        for zz, col in ((z - 1, "red"), (z + 1, "orange")):
            m.set(x - 3 * s, 1, zz, f"{MC}{col}_bed[facing={'west' if s > 0 else 'east'},occupied=false,part=head]"); m.set(x - 2 * s, 1, zz, f"{MC}{col}_bed[facing={'west' if s > 0 else 'east'},occupied=false,part=foot]")
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            m.set(c + dx, 0, 18 + dz, MC + "cobblestone"); m.set(c + dx, 1, 18 + dz, campfire() if dx == dz == 0 else sl(MC + "andesite"))
    for s in (-1, 1):
        hitching(m, c - 8 if s < 0 else c + 4, 11, 4); m.set(c + 5 * s, 1, 24, MC + "polished_andesite") if False else None
        m.set(c + 4 * s, 1, 29, fence(SP)); m.set(c + 4 * s, 2, 29, MC + "target"); standard(m, c + 6 * s, WZ - 2, 8); rack(m, c - 8 if s < 0 else c + 5, 22)
        m.set(c + 3 * s, 1, 17, st(SP, "west" if s < 0 else "east")); m.set(c + 3 * s, 1, 19, st(SP, "west" if s < 0 else "east"))
    return m, (c, 1, WZ - 1)


def log_walls():
    """Rampart of whole trunks with shingled towers, red felt and horse tails."""
    out = {}
    for k, (m, off) in cg.staves().items():
        for p, b in list(m.blocks.items()):
            b = b.replace(cg.g.REED2 + "_", DO + "_").replace(cg.g.REED + "_", SP + "_").replace("minecraft:brown_wall_banner", "minecraft:red_wall_banner").replace("natures_spirit:white_kaolin", "natures_spirit:orange_kaolin")
            b = b.replace("minecraft:mossy_cobblestone", "minecraft:andesite")
            m.blocks[p] = b
        out[k] = (m, off)
    return out


# ------------------------------------------------------------------ the wonder

def stag(m, x, y, z, s=1.0):
    """The golden stag in full leap, body along x, antlers in waves over the whole back."""
    gold = lambda a, b, c: MC + "gold_block" if (a * 3 + b * 5 + c * 7) % 9 else MC + "raw_gold_block"
    P = lambda a, b, c: (x + a * s, y + b * s, z + c * s)
    capsule(m, P(-6, 8, 0), P(5, 9.5, 0), 2.9 * s, 3.0 * s, gold); capsule(m, P(5, 10, 0), P(9.5, 16, 0), 2.2 * s, 1.4 * s, gold)
    capsule(m, P(9.3, 16.6, 0), P(14, 15.6, 0), 1.6 * s, 0.8 * s, gold)
    for side in (-1, 1):
        capsule(m, P(5, 8, 1.6 * side), P(8.5, 4.5, 1.9 * side), 1.3 * s, 0.9 * s, gold); capsule(m, P(8.5, 4.5, 1.9 * side), P(5, 1.5, 1.9 * side), 0.9 * s, 0.7 * s, gold)
        capsule(m, P(-6, 7.5, 1.7 * side), P(-8.5, 4.2, 2.0 * side), 1.7 * s, 1.0 * s, gold); capsule(m, P(-8.5, 4.2, 2.0 * side), P(-4.5, 1.5, 2.0 * side), 0.9 * s, 0.7 * s, gold)
        capsule(m, P(9, 18, 0.8 * side), P(8, 20, 1.6 * side), 0.7 * s, 0.6 * s, gold)
        p = P(8, 20, 1.6 * side)                                          # main beam sweeps back over the spine
        for k in range(1, 9):
            q = P(8 - 2.2 * k, 20 + 1.0 * math.sin(k * 0.8) + 0.15 * k, side * (1.6 + 0.28 * k))
            capsule(m, p, q, 0.75 * s, 0.7 * s, gold)
            if k % 2:                                                     # tines curl up and forward
                a = (q[0], q[1], q[2]); b = (q[0] - 1.0 * s, q[1] + 3.6 * s, q[2] + 0.5 * side * s); e = (q[0] + 1.6 * s, q[1] + 4.6 * s, q[2] + 0.8 * side * s)
                capsule(m, a, b, 0.65 * s, 0.6 * s, gold); capsule(m, b, e, 0.6 * s, 0.5 * s, gold)
            p = q
        capsule(m, P(9, 17.6, side), P(7.6, 18.2, 2.6 * side), 0.6 * s, 0.5 * s, gold)
        ex, ey, ez = P(11, 16.8, 1.3 * side); m.set(int(round(ex)), int(round(ey)), int(round(ez)), MC + "sea_lantern")
    capsule(m, P(-8.6, 10, 0), P(-10, 11.5, 0), 0.8 * s, 0.6 * s, gold)


def royal_kurgan():
    """Kurgan of the first king."""
    N, R, H = 125, 55.0, 34
    G = 1
    m = Model(N, 80, N)
    c = N // 2
    rnd = random.Random(5)

    def height(q):                                                        # ground blocks above the plain at distance q
        if q >= R:
            return 0.0
        t = q / R
        return H * (1 - t ** 1.7) ** 0.92 if t > 0.17 else H * (1 - 0.17 ** 1.7) ** 0.92

    top = int(round(height(0)))
    for x in range(N):
        for z in range(N):
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, mix([GRASS, GRASS, GRASS, MC + "coarse_dirt", GRASS, GRASS], x, 0, z))
            h = int(round(height(q)))
            for y in range(1, h + 1):
                m.set(x, y, z, GRASS if y == h else MC + "dirt" if y > h - 4 else MC + "stone")
            if R - 1.5 < q <= R + 0.8:                                    # kerb
                for y in (1, 2, 3):
                    m.set(x, y, z, mix(STONES, x, y, z))
                m.set(x, 4, z, sl(MC + "andesite") if (x + z) % 2 else None)
            elif h and (x * 7 + z * 11 + h) % 23 == 0:
                m.set(x, h + 1, z, MC + ("short_grass", "fern", "poppy", "short_grass", "cornflower")[(x + z) % 5])
    # spiral way to the top: starts beside the entrance, once and a half round
    turns, a0 = 1.55, math.pi / 2 - 0.42
    lo, hi = 0.0, float(top)
    def radius(h):
        a, b = 0.17 * R, R - 1
        for _ in range(30):
            mid = (a + b) / 2
            a, b = (mid, b) if height(mid) > h else (a, mid)
        return (a + b) / 2
    path = {}
    n = 2600
    for i in range(n + 1):
        t = i / n
        hh = t * top
        r = radius(max(hh, 0.6)) if t > 0.004 else R + 3 - 0 * t
        a = a0 - turns * 2 * math.pi * t
        for w in (-1.6, -0.8, 0, 0.8, 1.6):
            x, z = int(round(c + (r - 1.0 + w) * math.cos(a))), int(round(c + (r - 1.0 + w) * math.sin(a)))
            path.setdefault((x, z), []).append(hh)
    for (x, z), hs in path.items():
        hh = sum(hs) / len(hs) if max(hs) - min(hs) < 3 else min(hs)
        half = int(round(hh * 2))
        y = half // 2
        for q in range(y + 1, y + 5):
            m.set(x, q, z, None)
        if half % 2:
            m.set(x, y + 1, z, sl(MC + "andesite"))
        m.set(x, max(y, 0), z, mix([MC + "dirt_path", MC + "gravel", MC + "andesite", MC + "dirt_path"], x, 0, z) if not half % 2 else MC + "coarse_dirt")
        for q in range(1, y):
            put(m, x, q, z, MC + "dirt") if m.get(x, q, z) == AIR else None
    for i in range(1, 30):                                                # posts with fires along it
        t = i / 30
        r = radius(t * top) + 1.6
        a = a0 - turns * 2 * math.pi * t
        x, z = int(round(c + r * math.cos(a))), int(round(c + r * math.sin(a)))
        if (x, z) not in path:
            y = max((q for q in range(0, top + 2) if m.get(x, q, z) not in (AIR,) and "short" not in m.get(x, q, z)), default=0)
            for q in range(1, 4):
                m.set(x, y + q, z, fence(DO))
            m.set(x, y + 4, z, d.lantern(False))
    # top: a stone ring, fires, the stag
    for x in range(c - 11, c + 12):
        for z in range(c - 11, c + 12):
            q = math.hypot(x - c, z - c)
            if q <= 9.3:
                m.set(x, top, z, mix([MC + "polished_andesite", MC + "andesite", MC + "stone"], x, 0, z)); 
                for y in range(top + 1, top + 4):
                    m.set(x, y, z, None)
    for x in range(c - 6, c + 7):
        for z in range(c - 2, c + 3):
            e = abs(x - c) == 6 or abs(z - c) == 2
            m.set(x, top + 1, z, MC + "polished_andesite"); m.set(x, top + 2, z, MC + "polished_andesite" if not e else sl(MC + "polished_andesite")); m.set(x, top + 3, z, GOLD if not e and abs(x - c) < 5 else None)
    for px in (c - 3, c + 4):                                             # it stands on two short pillars
        for y in range(top + 3, top + 10):
            m.set(px, y, c, MC + "polished_andesite")
    stag(m, c, top + 3, c, 1.15)
    for i in range(6):
        a = i * math.pi / 3 + math.pi / 6
        x, z = int(round(c + 8 * math.cos(a))), int(round(c + 8 * math.sin(a)))
        m.set(x, top + 1, z, MC + "polished_andesite"); m.set(x, top + 2, z, campfire())
    # entrance and passage: stone front, corbelled roof, chamber in the heart
    BR = [MC + "stone_bricks", MC + "polished_andesite", MC + "stone_bricks", MC + "andesite", MC + "stone_bricks"]
    zf = c + 57
    for z in range(c + 8, zf + 1):
        for x in range(c - 6, c + 7):
            k = abs(x - c)
            for y in range(1, 13):
                inside = k <= 2 and y <= 5 or k <= 1 and y <= 7 or k == 0 and y <= 8
                if inside:
                    m.set(x, y, z, None)
                elif (k <= 4 and y <= 10) and (y <= height(math.hypot(x - c, z - c)) + 0 or z >= zf - 9):
                    m.set(x, y, z, mix(BR, x, y, z))
            if k <= 2:
                m.set(x, 0, z, MC + ("polished_andesite" if k else "stone_bricks"))
        if (z - c) % 7 == 0:
            for s in (-1, 1):
                m.set(c + 2 * s, 3, z, SU + "sconce_wall[facing=%s,lit=true]" % ("west" if s > 0 else "east"))
    for z in range(zf - 9, zf + 1):                                       # walls of the forecourt, stepping down
        for x in range(c - 7, c + 8):
            k = abs(x - c)
            if k <= 4:
                for y in range(1, 14):
                    if z > zf - 3 and k <= 2:
                        m.set(x, y, z, None)
            if 3 <= k <= 5:
                hh = 10 - max(0, (z - (zf - 6)))
                for y in range(1, 14):
                    if y <= hh:
                        m.set(x, y, z, mix(BR, x, y, z))
                    elif y == hh + 1:
                        m.set(x, y, z, sl(MC + "stone_brick"))
                    elif k < 5 or y > hh + 1:
                        m.set(x, y, z, None) if m.get(x, y, z) not in (AIR,) and z > zf - 6 else None
    for x in range(c - 5, c + 6):                                         # gable over the door with a golden pectoral
        for y in range(6, 14):
            k = abs(x - c)
            if y > (8 - k if k < 3 else 5) and y <= 13 - k * 0.6:
                m.set(x, y, zf - 6, mix(BR, x, y, 1)); m.set(x, y, zf - 7, mix(BR, x, y, 2))
    for x, y in ((c - 2, 10), (c - 1, 9), (c, 9), (c + 1, 9), (c + 2, 10), (c, 11)):
        m.set(x, y, zf - 5, MC + "gold_block") if y == 11 else m.set(x, y, zf - 6, MC + "gold_block")
    m.set(c, 11, zf - 5, None)
    # chamber 19 x 19, stepped vault
    A = 9
    for y in range(1, 20):
        a = A - max(0, (y - 6)) * 0.72
        for x in range(c - A - 2, c + A + 3):
            for z in range(c - A - 2, c + A + 3):
                q = max(abs(x - c), abs(z - c))
                if q <= a:
                    m.set(x, y, z, None)
                elif q <= a + 2.2:
                    m.set(x, y, z, mix(BR, x, y, z))
    for x in range(c - A, c + A + 1):
        for z in range(c - A, c + A + 1):
            m.set(x, 0, z, MC + "polished_andesite" if (x + z) % 2 else MC + "stone_bricks")
    for z in range(c + 8, c + 13):
        for x in range(c - 2, c + 3):
            for y in range(1, 6):
                m.set(x, y, z, None)
    for x in range(c - 3, c + 4):                                         # bier of the king
        for z in range(c - 5, c + 1):
            e = abs(x - c) == 3 or z in (c - 5, c)
            m.set(x, 1, z, st(STEPS, "north" if z == c else "south" if z == c - 5 else "east" if x < c else "west") if e else MC + "polished_andesite")
    for z in range(c - 4, c):
        for x in (c - 1, c, c + 1):
            m.set(x, 2, z, MC + "gold_block" if x != c else DO + "_planks")
        m.set(c, 3, z, MC + ("red_carpet" if z % 2 else "yellow_carpet"))
    m.set(c, 3, c - 4, MC + "skeleton_skull[powered=false,rotation=0]"); m.set(c, 3, c - 1, chest("south"))
    for s in (-1, 1):
        for z, b in ((c - 7, MC + "gold_block"), (c - 5, chest("west" if s > 0 else "east")), (c - 3, MC + "raw_gold_block"), (c - 1, SU + "urn"), (c + 1, chest("west" if s > 0 else "east")), (c + 3, pot()), (c + 5, barrel())):
            m.set(c + 8 * s, 1, z, b)
        for z in (c - 6, c, c + 6):
            m.set(c + 8 * s, 4, z, SU + "sconce_wall[facing=%s,lit=true]" % ("west" if s > 0 else "east")) if m.get(c + 9 * s, 4, z) != AIR else m.set(c + 9 * s, 4, z, SU + "sconce_wall[facing=%s,lit=true]" % ("west" if s > 0 else "east"))
        for x in (c + 5 * s,):                                            # his horses, in stone, guard the bier
            for z in (c - 4, c + 4):
                m.set(x, 1, z, MC + "polished_andesite"); m.set(x, 2, z, SU + "statue[facing=%s,powered=false,waterlogged=false]" % ("west" if s > 0 else "east"))
    for x in range(c - 5, c + 6, 2):
        m.set(x, 1, c - 8, [MC + "gold_block", SU + "urn", chest(), chest(), SU + "urn", MC + "gold_block"][(x - c + 5) // 2])
    for dx, dz in ((-6, -6), (6, -6), (-6, 6), (6, 6)):                   # standing lamps in the corners
        m.set(c + dx, 1, c + dz, MC + "polished_andesite"); m.set(c + dx, 2, c + dz, wall(MC + "andesite")); m.set(c + dx, 3, c + dz, d.lantern(False))
    light(m, c, 14, c, 6); m.set(c, 15, c, MC + "stone_bricks") if m.get(c, 15, c) == AIR else None
    for y in range(15, 20):
        if m.get(c, y, c) == AIR:
            m.set(c, y, c, MC + "chain[axis=y,waterlogged=false]")
    # riders of stone on guard and the avenue
    for i in range(10):
        a = math.pi / 2 + (i + 0.5) * 2 * math.pi / 10
        x, z = int(round(c + 59 * math.cos(a) * 0.985)), int(round(c + 59 * math.sin(a) * 0.985))
        if 6 < x < N - 7 and 6 < z < N - 7:
            f = "north" if math.cos(a) > 0.7 else "south" if math.cos(a) < -0.7 else ("west" if math.sin(a) > 0 else "east")
            for y in range(1, 14):
                pass
            rider(m, x, z, f) if math.hypot(x - c, z - c) > R + 2.5 else None
    for x in range(c - 2, c + 3):
        for z in range(zf + 1, N):
            m.set(x, 0, z, way(x, z))
    for s in (-1, 1):
        for z in (zf + 1, N - 2):
            stele(m, c + 7 * s, z, 1, True)
        standard(m, c + 5 * s, zf + 2, 10)
    return m, (c, G, N - 1)


PIECES = {"wonder/royal_kurgan": royal_kurgan, "capital/agora": agora, "capital/pasture": pasture, "capital/royal_court": royal_court, "capital/sword_mound": sword_mound, "capital/olbia_market": olbia_market, "capital/riders": riders}
PIECES.update({f"capital/{k}": (lambda k=k: corner(k)) for k in ("warrior", "standards", "fire", "wagon", "well")})

if __name__ == "__main__":
    save(PIECES, log_walls, "scythia")
