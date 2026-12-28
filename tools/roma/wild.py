"""Small places in the empty country (docs/systeme/unterwegs.md): wells and camps of the caravans, ruins and bones in the desert, mounds and tents on the
steppe, huts, shrines and stone circles elsewhere. They stand alone, a few steps off the way, and nothing of the ground around them is touched.

    python3 tools/roma/wild.py [part of a name ...]
"""
import json
import math
import os
import random
import sys

from voxel import Model, AIR
import details as d
from peoples_parts import MC, NS, SU, st, sl, tr, fence, wall, mix, free, put, ground, roof
from peoples import log, pot, barrel, chest, campfire
from peoples_orient import palm
from peoples_scythia import yurt, wagon, hitching, standard, stele, rack, FELT, FINE
from peoples_germania import giant_oak, birch, wattle, pen, woodpile, hay_barrack, god_post
from squares import cypress, olive_tree

SAND, RED_SAND = [MC + "sand"], MC + "red_sand"
STONE_ = [MC + "stone", MC + "cobblestone", MC + "andesite", MC + "stone", MC + "mossy_cobblestone"]
YELLOW = [MC + "sandstone", MC + "smooth_sandstone", MC + "sandstone", MC + "cut_sandstone"]
MARBLE_ = [MC + "smooth_quartz", MC + "quartz_bricks", MC + "calcite", MC + "smooth_quartz"]
FIRE = MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"
CHEST = MC + "chest[facing={},type=single,waterlogged=false]"
SACK, JAR, URN = SU + "sack[open=false]", SU + "jar", SU + "urn[treasure=false,waterlogged=false]"
LEAF = MC + "{}_leaves[distance=1,persistent=true,waterlogged=false]"


def new(w, h, dz):
    return Model(w, h, dz)


def blob(m, cx, cz, r, h, of, seed=1, y0=0):
    """A rounded boulder or drift, rough at its edge."""
    rnd = random.Random(seed)
    ph = [rnd.uniform(0, 6.28) for _ in range(4)]
    for x in range(m.sx):
        for z in range(m.sz):
            a = math.atan2(z - cz, x - cx)
            q = math.hypot(x - cx, z - cz) / (r * (1 + 0.16 * math.sin(2 * a + ph[0]) + 0.10 * math.sin(3 * a + ph[1]) + 0.05 * math.sin(7 * a + ph[2])))
            if q < 1:
                for y in range(0, int(round(h * math.sqrt(1 - q * q))) + 1):
                    if y0 + y > 0:
                        m.set(x, y0 + y, z, of(x, y, z) if callable(of) else mix(of, x, y, z))


def awning(m, x0, z0, x1, z1, y, colours, poles="acacia"):
    """Cloth on poles, sagging in the middle."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, y, z, MC + f"{colours[(x - x0) % len(colours)]}_wool" if x in (x0, x1) or z in (z0, z1) else MC + f"{colours[(x - x0) % len(colours)]}_carpet" if False else MC + f"{colours[(x - x0) % len(colours)]}_wool")
    for x, z in ((x0, z0), (x1, z0), (x0, z1), (x1, z1)):
        for q in range(1, y):
            m.set(x, q, z, fence(MC + poles))


def black_tent(m, x0, z0, w=7, dz=5, stripe="white"):
    """Tent of the desert people, long and low, open to the south, rugs and cushions inside."""
    for x in range(x0, x0 + w):
        c = MC + ("brown" if (x - x0) % 3 else stripe)
        for z in range(z0, z0 + dz):
            h = 2 + min(z - z0, 1) + (1 if z - z0 == dz // 2 else 0)
            h = min(h, 4) if z < z0 + dz - 1 else 3
            m.set(x, h, z, c + "_wool")
        m.set(x, 1, z0, c + "_wool")
    for x in (x0, x0 + w - 1):
        for z in range(z0 + 1, z0 + dz - 1):
            for y in (1, 2):
                m.set(x, y, z, MC + "brown_wool")
        for y in (1, 2):
            m.set(x, y, z0 + dz - 1, fence(MC + "acacia"))
    for x in range(x0 + 1, x0 + w - 1):
        for z in range(z0 + 1, z0 + dz):
            m.set(x, 1, z, MC + ("red" if (x + z) % 3 else "orange") + "_carpet")
    m.set(x0 + 1, 1, z0 + 1, barrel()); m.set(x0 + w - 2, 1, z0 + 1, SACK); m.set(x0 + w // 2, 3, z0 + dz // 2, d.lantern())


def broken_column(m, x, z, h, stone=MARBLE_, y0=1, cap=False):
    m.set(x, y0, z, mix(stone, x, 0, z))
    for y in range(y0 + 1, y0 + h):
        m.set(x, y, z, MC + "quartz_pillar[axis=y]" if stone is MARBLE_ else MC + "cut_sandstone" if y % 3 == 0 else MC + "smooth_sandstone")
    if cap:
        m.set(x, y0 + h, z, mix(stone, x, 9, z))


def lying(m, x, z, n, axis="x", stone=MARBLE_):
    for i in range(n):
        p = (x + i, 1, z) if axis == "x" else (x, 1, z + i)
        m.set(*p, MC + f"quartz_pillar[axis={axis}]" if stone is MARBLE_ else mix(YELLOW, *p))


# ------------------------------------------------------------------ desert

def caravan_well():
    """Where the caravans water: a round stone mouth with a beam, troughs, two palms, a mat roof to sit under."""
    m = new(17, 12, 15)
    cx, cz = 8, 6
    for x in range(cx - 2, cx + 3):
        for z in range(cz - 2, cz + 3):
            q = math.hypot(x - cx, z - cz)
            if q < 2.6:
                m.set(x, 0, z, mix(YELLOW, x, 0, z) if q > 1.2 else MC + "water[level=0]" if q < 1 else mix(YELLOW, x, 0, z))
                if 0.9 < q < 1.6:
                    m.set(x, 1, z, wall(MC + "sandstone") if (x + z) % 2 else MC + "smooth_sandstone")
    for y in (1, 2, 3):
        m.set(cx - 2, y, cz, log("stripped_acacia")); m.set(cx + 2, y, cz, log("stripped_acacia"))
    for x in range(cx - 2, cx + 3):
        m.set(x, 4, cz, MC + "stripped_acacia_log[axis=x]")
    m.set(cx, 3, cz, MC + "chain[axis=y,waterlogged=false]"); m.set(cx, 2, cz, MC + "chain[axis=y,waterlogged=false]")
    for x in range(12, 16):                                              # trough
        m.set(x, 1, 5, MC + "water_cauldron[level=3]")
    palm(m, 3, 3, 1, 7); palm(m, 13, 11, 1, 6); palm(m, 2, 11, 1, 5)
    awning(m, 1, 5, 4, 8, 3, ("red", "white"))
    for x in (2, 3):
        for z in (6, 7):
            m.set(x, 1, z, MC + "orange_carpet")
    m.set(1, 1, 9, JAR); m.set(5, 1, 9, URN); m.set(6, 1, 10, FIRE); m.set(5, 1, 11, st(MC + "acacia", "north")); m.set(8, 1, 11, st(MC + "acacia", "west"))
    hitching(m, 10, 12, 3)
    return m, (8, 1, 14)


def caravan_camp():
    """Night camp of traders: two long tents in a corner round the fire, their loads in a row."""
    m = new(21, 9, 17)
    black_tent(m, 1, 1, 9, 5); black_tent(m, 13, 2, 7, 5, "red")
    m.set(10, 1, 10, FIRE)
    for x, z, f in ((8, 10, "west"), (12, 10, "east"), (10, 12, "south"), (10, 8, "north")):
        m.set(x, 1, z, MC + "red_carpet" if f in ("north", "south") else st(MC + "acacia", d.OPP[f] if False else f))
    for i, x in enumerate(range(2, 8)):
        m.set(x, 1, 13, [barrel(), SACK, MC + "brown_wool", SACK, JAR, barrel()][i]); m.set(x, 1, 14, [SACK, MC + "white_wool", barrel(), URN, SACK, SACK][i])
        if i in (0, 2):
            m.set(x, 2, 13, SACK)
    m.set(5, 1, 7, CHEST.format("south"))
    hitching(m, 14, 12, 4)
    m.set(17, 1, 10, MC + "hay_block[axis=y]"); m.set(18, 1, 10, MC + "hay_block[axis=x]")
    return m, (10, 1, 16)


def sunk_temple():
    """Gate and court of a temple the sand has swallowed to the shoulders."""
    m = new(23, 13, 19)
    rnd = random.Random(4)
    for x in range(4, 19):                                               # pylon, one half fallen
        top = 9 if x < 10 else 7 - (x - 13) if x > 12 else 5
        for z in (4, 5):
            for y in range(0, max(2, top)):
                if 10 <= x <= 12 and y < 5:
                    continue
                m.set(x, y, z, MC + "chiseled_sandstone" if y == 3 and x % 2 else MC + "cyan_terracotta" if y == top - 1 and x < 10 else mix(YELLOW, x, y, z))
    for x in range(9, 14):
        m.set(x, 5, 4, MC + "cut_sandstone"); m.set(x, 5, 5, MC + "cut_sandstone")
    for i, (x, z, h) in enumerate(((6, 9, 5), (6, 13, 3), (16, 9, 4), (16, 13, 6), (9, 15, 2), (13, 15, 4))):
        for dx, dz in ((0, 0), (1, 0), (0, 1), (1, 1)):
            for y in range(0, h - (dx + dz + i) % 2):
                m.set(x + dx, y, z + dz, MC + "red_terracotta" if y == 3 else MC + "cut_sandstone" if y % 4 == 0 else MC + "smooth_sandstone")
    for x in range(5, 12):
        m.set(x, 6 if x < 8 else 1, 9 if x < 8 else 12, mix(YELLOW, x, 1, 9))
    blob(m, 18, 6, 4.4, 3, SAND, 2); blob(m, 4, 14, 3.4, 2, SAND, 5); blob(m, 12, 11, 2.2, 1, SAND, 8)
    m.set(11, 1, 7, MC + "chiseled_sandstone"); m.set(11, 2, 7, SU + "statue[facing=south,powered=false,waterlogged=false]")
    m.set(8, 1, 6, CHEST.format("south")); m.set(14, 1, 7, URN); m.set(7, 1, 6, POT_)
    for _ in range(9):
        x, z = rnd.randrange(3, 20), rnd.randrange(8, 18)
        put(m, x, 1, z, sl(MC + "sandstone") if rnd.random() < 0.6 else MC + "dead_bush")
    return m, (11, 1, 18)


POT_ = MC + "decorated_pot[cracked=false,facing=south,waterlogged=false]"


KING = """....SSSSS....
..SSSSSSSSS..
.SSGGGGGGGSS.
.SSFFFFFFFSS.
SSSBBBFBBBSSS
SSSFOOFOOFSSS
SSSFFFNFFFSSS
SSSFFFNFFFSSS
SSSFFLLLFFSSS
.SSFFFFFFFSS.
.SS..FDF..SS.
.SS...D...S..""".split("\n")


def fallen_king():
    """Head and foot of a colossal king, the rest is sand."""
    m = new(23, 13, 17)
    S = lambda x, y, z: mix([MC + "smooth_sandstone", MC + "smooth_sandstone", MC + "smooth_sandstone", MC + "cut_sandstone"], x, y, z)
    front = 11
    for row, line in enumerate(KING):                                    # looks south
        y = 11 - row
        for x, k in enumerate(line):
            if k == ".":
                continue
            cloth = k == "S"
            deep = int(round(8.5 * math.sqrt(max(0, 1 - ((x - 6) / 6.9) ** 2)) * (1 - (y / 13.5) ** 4)))
            z1 = front - (1 if cloth or k == "O" else 0) - (1 if y >= 10 else 0)
            for z in range(front - max(2, deep), z1 + 1):
                skin = z > z1 - 2 and not cloth
                m.set(2 + x, y, z, S(x, y, z) if skin or y % 2 == 0 else MC + "cyan_terracotta")
            if k in "BGLD":
                m.set(2 + x, y, z1, {"B": MC + "cyan_terracotta", "G": MC + "yellow_terracotta", "L": MC + "cut_sandstone", "D": MC + "cyan_terracotta"}[k])
            if k == "N":
                m.set(2 + x, y, z1 + 1, MC + "smooth_sandstone" if y == 4 else st(MC + "smooth_sandstone", "north"))
    m.set(8, 9, front + 1, MC + "gold_block"); m.set(8, 10, front + 1, MC + "gold_block")
    for x, y, z in ((13, 11, 7), (14, 8, 10), (14, 7, 10), (14, 7, 9), (13, 9, 10), (14, 3, 10), (13, 0, 10)):    # what time has broken off
        m.set(x, y, z, None)
    for x in range(16, 21):                                              # a foot
        for z in range(9, 14):
            for y in range(0, 3 if z < 11 else 2):
                m.set(x, y, z, S(x, y, z))
        m.set(x, 1, 14, sl(MC + "smooth_sandstone") if x % 2 == 0 else S(x, 1, 14))
    blob(m, 16, 6, 4, 3, SAND, 3); blob(m, 2, 12, 3, 2, SAND, 6); blob(m, 8, 2, 4, 2, SAND, 8)
    m.set(14, 1, 14, MC + "dead_bush"); m.set(5, 1, 14, URN)
    return m, (9, 1, 16)


def obelisk():
    """A needle of the kings, its upper half in the sand beside it."""
    m = new(13, 15, 11)
    c = 4
    for x in range(c - 1, c + 2):
        for z in range(c - 1, c + 2):
            m.set(x, 0, z, MC + "cut_sandstone"); m.set(x, 1, z, MC + "smooth_sandstone")
    for y in range(2, 9):
        m.set(c, y, c, MC + ("chiseled_sandstone" if y % 3 == 0 else "smooth_sandstone"))
        if y < 5:
            m.set(c + 1, y, c, MC + "smooth_sandstone"); m.set(c, y, c + 1, MC + "smooth_sandstone"); m.set(c + 1, y, c + 1, MC + ("chiseled_sandstone" if y == 3 else "smooth_sandstone"))
    m.set(c, 9, c, wall(MC + "sandstone"))
    for i, x in enumerate(range(6, 12)):
        m.set(x, 1, 7, MC + ("chiseled_sandstone" if i == 2 else "smooth_sandstone") if i < 5 else "rebuildrome:gilded_stone")
        if i < 3:
            m.set(x, 1, 8, MC + "smooth_sandstone")
    blob(m, 9, 3, 2.6, 2, SAND, 9)
    m.set(2, 1, 8, MC + "dead_bush"); m.set(7, 1, 5, sl(MC + "sandstone")); m.set(1, 1, 5, POT_)
    return m, (6, 1, 10)


def old_bones():
    """Ribs and skull of a beast from before the flood; travellers have hung their charms on them."""
    m = new(27, 11, 11)
    B = MC + "bone_block[axis={}]"
    for x in range(4, 21):
        m.set(x, 0, 5, B.format("x"))
        if x % 2 == 0:
            m.set(x, 1, 5, B.format("y"))
    for i, x in enumerate(range(6, 20, 3)):
        r = 4 - abs(i - 2) * 0.55
        for s in (-1, 1):
            last = None
            for k in range(0, 41):
                a = k / 40 * 1.45
                y, z = int(round(1 + r * 1.55 * math.sin(a))), 5 + s * int(round(r * math.cos(a) * 1.05))
                if last and last[0] != y and last[1] != z:                 # no rib with a gap
                    m.set(x, y, last[1], B.format("y"))
                m.set(x, y, z, B.format("y" if k < 24 else "z"))
                last = (y, z)
        if i in (1, 3):
            top = int(round(1 + r * 1.55))
            m.set(x, top - 1, 5, d.lantern()) if False else None
    for x in range(21, 26):                                              # skull
        for z in range(3, 8):
            for y in range(0, 4 if x < 24 else 2):
                if abs(z - 5) <= (2 if x < 24 else 1):
                    m.set(x, y, z, B.format("x"))
    m.set(22, 2, 3, None); m.set(22, 2, 7, None); m.set(22, 2, 4, MC + "black_concrete"); m.set(22, 2, 6, MC + "black_concrete")
    blob(m, 3, 6, 2.8, 2, SAND, 4); blob(m, 14, 8, 2.2, 1, SAND, 7)
    m.set(12, 1, 9, MC + "red_banner[rotation=0]"); m.set(18, 1, 1, MC + "dead_bush"); m.set(9, 1, 3, URN)
    return m, (13, 1, 10)


def rock_arch():
    """An arch the wind has cut out of the rock."""
    m = new(27, 17, 11)
    def R(x, y, z):
        k = (y + (x + z) // 11 + (x * 3 + z * 5) % 7 // 6) % 9
        return MC + ("orange_terracotta" if k == 2 else "smooth_red_sandstone" if k == 3 and (x + z) % 3 else "yellow_terracotta" if k == 6 else "smooth_sandstone" if (x * 7 + y * 3 + z) % 4 else "sandstone")
    for x in range(27):
        for z in range(11):
            for y in range(0, 16):
                u, v = (x - 13) / 11.5, (z - 5 - 0.8 * math.sin(x * 0.4)) / (3.0 + 0.5 * math.sin(x * 0.7) - 0.10 * y)
                outer = 13.6 * math.sqrt(max(0, 1 - u * u)) + 0.8 * math.sin(x * 0.9)
                inner = 8.8 * math.sqrt(max(0, 1 - ((x - 13.6) / 6.4) ** 2)) if abs(x - 13.6) < 6.4 else 0
                if inner <= y < outer and abs(v) < 1:
                    m.set(x, y, z, R(x, y, z))
    for x, z in ((3, 9), (22, 1), (24, 8)):
        m.set(x, 1, z, MC + "dead_bush")
    return m, (13, 1, 10)


# ------------------------------------------------------------------ steppe

def small_kurgan():
    """Burial mound of a rider with a ring of kerbstones and his likeness on top."""
    n, c = 21, 10
    m = new(n, 13, n)
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - c)
            if q < 9.4:
                h = int(round(6.2 * math.cos(q / 9.4 * math.pi / 2) ** 1.15))
                for y in range(1, h + 1):
                    m.set(x, y, z, MC + "grass_block[snowy=false]" if y == h else MC + "dirt")
                if h and (x * 7 + z * 13) % 11 == 0:
                    m.set(x, h + 1, z, MC + "short_grass")
            elif q < 10.3 and (x + 2 * z) % 3:
                m.set(x, 1, z, mix(STONE_, x, 1, z))
    top = max(y for (x, y, z) in m.blocks if x == c and z == c)
    m.set(c, top, c, MC + "polished_andesite"); stele(m, c, c, top + 1, True)
    for x in (c - 2, c + 2):
        standard(m, x, c + 9, 5, 1, False)
    m.set(c, 1, n - 1, MC + "skeleton_skull[powered=false,rotation=8]"); m.set(c - 1, 1, n - 1, POT_)
    return m, (c, 1, n - 1)


def nomads():
    """A family of herders: two yurts, a wagon, the fire between them."""
    m = new(25, 13, 25)
    yurt(m, 6, 7, 5, FINE); yurt(m, 18, 6, 4, FELT)
    wagon(m, 17, 14, "white")
    m.set(11, 1, 13, FIRE)
    for x, z in ((9, 13), (13, 13), (11, 15)):
        m.set(x, 1, z, MC + "red_carpet")
    rack(m, 2, 15); hitching(m, 7, 17, 4)
    m.set(14, 1, 9, SACK); m.set(13, 1, 9, barrel()); m.set(3, 1, 18, MC + "hay_block[axis=y]"); m.set(4, 1, 18, MC + "hay_block[axis=x]")
    return m, (12, 1, 24)


def stone_men():
    """Figures of stone in a row, looking east where the sun rises."""
    m = new(17, 9, 9)
    for i, x in enumerate((2, 5, 8, 11, 14)):
        stele(m, x, 4, 1, i in (1, 2, 3))
        m.set(x, 0, 4, MC + "coarse_dirt")
        if i % 2 == 0:
            m.set(x, 1, 6, MC + "short_grass")
    m.set(8, 1, 7, sl(MC + "andesite")); m.set(7, 1, 7, POT_)
    return m, (8, 1, 8)


# ------------------------------------------------------------------ north

def stone_circle():
    """Ring of upright stones, three pairs still bear their lintels, the altar in the middle."""
    n, c = 23, 11
    m = new(n, 10, n)
    for i in range(14):
        a = 2 * math.pi * i / 14
        x, z = c + int(round(9 * math.cos(a))), c + int(round(9 * math.sin(a)))
        h = (5, 4, 5, 3, 5, 5, 2, 4, 5, 5, 3, 5, 4, 5)[i]
        for y in range(0, h):
            m.set(x, y, z, mix(STONE_, x, y, z))
            w = (x + 1, z) if abs(math.sin(a)) > 0.7 else (x, z + 1)
            if y < h - 1:
                m.set(w[0], y, w[1], mix(STONE_, w[0], y, w[1]))
    for i in (0, 4, 8):
        a0, a1 = 2 * math.pi * i / 14, 2 * math.pi * (i + 1) / 14
        for k in range(0, 7):
            a = a0 + (a1 - a0) * k / 6
            m.set(c + int(round(9 * math.cos(a))), 5, c + int(round(9 * math.sin(a))), mix(STONE_, k, 5, i))
    for x in range(c - 1, c + 2):
        m.set(x, 1, c, MC + "smooth_stone" if x != c else MC + "polished_andesite")
    m.set(c, 2, c, MC + "candle[candles=3,lit=true,waterlogged=false]"); m.set(c - 1, 1, c + 1, URN)
    m.set(4, 1, 13, st(MC + "cobblestone", "east")); m.set(15, 1, 6, sl(MC + "mossy_cobblestone")); m.set(16, 1, 6, MC + "mossy_cobblestone")
    return m, (c, 1, n - 1)


def hunters():
    """Lean-to of hunters: bark roof against the wind, fire, hides on frames, a deer on the pole."""
    m = new(15, 9, 13)
    for x in range(2, 10):
        for i, z in enumerate(range(2, 7)):
            m.set(x, 1 + i if i < 4 else 4, z, st(MC + "spruce", "south") if i < 4 else sl(MC + "spruce", "top"))
        m.set(x, 1, 3, MC + "brown_carpet" if x % 2 else MC + "white_carpet") if 2 < x < 9 else None
        m.set(x, 1, 4, MC + "brown_carpet" if x % 3 else MC + "hay_block[axis=y]") if 2 < x < 9 else None
    for x in (2, 9):
        for y in range(1, 4):
            m.set(x, y, 6, log("spruce"))
    m.set(6, 1, 9, FIRE)
    m.set(4, 1, 9, MC + "spruce_log[axis=z]"); m.set(4, 1, 10, MC + "spruce_log[axis=z]"); m.set(8, 1, 10, MC + "stripped_spruce_log[axis=x]"); m.set(9, 1, 10, MC + "stripped_spruce_log[axis=x]")
    rack(m, 11, 4); rack(m, 11, 8)
    m.set(3, 1, 5, CHEST.format("east")); m.set(8, 1, 5, barrel())
    m.set(12, 1, 11, MC + "chopping_block") if False else m.set(12, 1, 11, log("stripped_oak"))
    birch(m, 1, 10, 6)
    return m, (7, 1, 12)


def holy_oak():
    """A tree nobody may fell: ribbons and skulls in its branches, gifts between the roots."""
    n, c = 23, 11
    m = new(n, 26, n)
    giant_oak(m, c, c, 11, 8)
    for a in range(0, 12):
        x, z = c + int(round(6 * math.cos(a * math.pi / 6))), c + int(round(6 * math.sin(a * math.pi / 6)))
        put(m, x, 1, z, mix(STONE_, x, 1, z) if a % 3 else MC + "torch")
    for x, z, k in ((c, c + 3, URN), (c - 2, c + 3, POT_), (c + 2, c + 3, MC + "skeleton_skull[powered=false,rotation=8]"), (c + 3, c + 2, SU + "goblet") if False else (c + 3, c + 2, POT_)):
        put(m, x, 1, z, k)
    god_post(m, c - 6, c + 6, 4)
    return m, (c, 1, n - 1)


def charcoal():
    """Charcoal burners: two smoking stacks under turf, their hut, cut wood."""
    m = new(17, 9, 13)
    for cx, cz in ((4, 8), (10, 9)):
        for x in range(cx - 3, cx + 4):
            for z in range(cz - 3, cz + 4):
                q = math.hypot(x - cx, z - cz)
                if q < 3.2:
                    for y in range(1, int(round(3.6 * math.sqrt(1 - (q / 3.3) ** 2))) + 1):
                        m.set(x, y, z, MC + ("coarse_dirt" if (x + y + z) % 3 else "podzol[snowy=false]") if q > 1.6 or y > 2 else MC + "coal_block" if (x + z) % 2 else log("dark_oak"))
        top = max(y for (x, y, z) in m.blocks if x == cx and z == cz)
        m.set(cx, top, cz, MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
    for i in range(4):                                                   # hut of poles
        for z in range(1, 5):
            m.set(7 + i, 1 + i if i < 3 else 3, z, st(MC + "spruce", "east") if i < 3 else MC + "spruce_planks")
            m.set(13 - i, 1 + i if i < 3 else 3, z, st(MC + "spruce", "west") if i < 3 else MC + "spruce_planks")
    for x in range(8, 13):
        for y in range(1, 3):
            put(m, x, y, 1, MC + "spruce_planks")
    m.set(9, 1, 2, MC + "hay_block[axis=x]"); m.set(11, 1, 2, barrel()); m.set(10, 1, 2, MC + "brown_carpet")
    woodpile(m, 14, 16, 8, 3) if False else None
    for z in range(7, 11):
        for y in (1, 2):
            m.set(15, y, z, MC + "oak_log[axis=x]"); m.set(14, y, z, MC + "oak_log[axis=x]")
    m.set(14, 3, 8, MC + "oak_log[axis=x]"); m.set(15, 3, 8, MC + "oak_log[axis=x]")
    return m, (8, 1, 12)


def dolmen():
    """House of the giants: three great slabs on uprights, turf creeping over it."""
    m = new(13, 8, 13)
    for x in range(3, 10):
        for z in range(2, 11):
            q = max(abs(x - 6) / 3.6, abs(z - 6) / 4.8)
            if x in (4, 8) and 3 <= z <= 9 or z == 3 and 4 <= x <= 8:
                for y in range(0, 4):
                    m.set(x, y, z, mix(STONE_, x, y, z))
            if q < 1 and z <= 10:
                m.set(x, 4, z, mix(STONE_, x, 4, z))
                if q < 0.72:
                    m.set(x, 5, z, MC + "moss_block" if (x + z) % 3 else MC + "mossy_cobblestone")
    blob(m, 2, 5, 2.4, 2, lambda x, y, z: MC + "grass_block[snowy=false]", 3); blob(m, 10, 6, 2.4, 2, lambda x, y, z: MC + "grass_block[snowy=false]", 5)
    m.set(6, 1, 4, CHEST.format("south")); m.set(5, 1, 5, URN); m.set(7, 1, 5, POT_); m.set(6, 1, 6, MC + "candle[candles=2,lit=true,waterlogged=false]")
    return m, (6, 1, 12)


# ------------------------------------------------------------------ round the sea

def shepherd():
    """Hut of dry stone under thatch, a fold of wattle beside it."""
    m = new(21, 9, 15)
    for x in range(2, 9):
        for z in range(2, 8):
            for y in range(1, 4):
                if x in (2, 8) or z in (2, 7):
                    m.set(x, y, z, mix(STONE_ + [MC + "calcite"], x, y, z))
            if 2 < x < 8 and 2 < z < 7:
                m.set(x, 0, z, MC + "packed_mud")
    m.set(5, 1, 7, None); m.set(5, 2, 7, None)
    roof(m, 2, 2, 8, 7, 4, NS + "thatch" if False else MC + "spruce", MC + "dark_oak", axis="x", over=1, gable=lambda x, y, z: mix(STONE_, x, y, z))
    m.set(3, 1, 3, MC + "hay_block[axis=x]"); m.set(4, 1, 3, MC + "white_carpet"); m.set(7, 1, 3, CHEST.format("west")); m.set(7, 1, 5, barrel()); m.set(6, 3, 4, d.lantern())
    pen(m, 11, 2, 19, 10, gate=(15, 10))
    m.set(12, 1, 3, MC + "hay_block[axis=y]"); m.set(18, 1, 3, MC + "water_cauldron[level=3]")
    m.set(4, 1, 10, FIRE); m.set(6, 1, 10, MC + "oak_log[axis=z]"); m.set(2, 1, 11, URN)
    olive_tree(m, 8, 12, 3)
    return m, (9, 1, 14)


def shrine():
    """A little house for the god of the crossroads between two cypresses."""
    m = new(11, 10, 11)
    c = 5
    for x in range(c - 2, c + 3):
        for z in range(2, 7):
            m.set(x, 0, z, mix(MARBLE_, x, 0, z)); m.set(x, 1, z, sl(MC + "smooth_quartz") if x in (c - 2, c + 2) or z in (2, 6) else MC + "smooth_quartz")
    for x in range(c - 1, c + 2):
        for y in range(2, 5):
            m.set(x, y, 3, MC + ("red_terracotta" if x == c else "smooth_quartz"))
    for x in (c - 1, c + 1):
        for y in range(2, 5):
            m.set(x, y, 5, MC + "quartz_pillar[axis=y]")
    for x in range(c - 1, c + 2):
        for z in range(3, 6):
            m.set(x, 5, z, MC + "quartz_block")
    for z in range(3, 6):
        m.set(c - 1, 6, z, st(MC + "brick", "east")); m.set(c + 1, 6, z, st(MC + "brick", "west")); m.set(c, 6, z, MC + "bricks"); m.set(c, 7, z, sl(MC + "brick"))
    m.set(c, 2, 4, MC + "chiseled_quartz_block"); m.set(c, 3, 4, SU + "statue[facing=south,powered=false,waterlogged=false]")
    m.set(c, 1, 7, MC + "quartz_block"); m.set(c, 2, 7, MC + "candle[candles=4,lit=true,waterlogged=false]")
    cypress(m, 1, 5, 8); cypress(m, 9, 5, 8)
    for x, z, f in ((2, 8, "poppy"), (8, 8, "oxeye_daisy"), (3, 9, "azure_bluet"), (7, 9, "poppy")):
        m.set(x, 1, z, MC + f)
    m.set(c - 1, 1, 8, POT_); m.set(c + 1, 1, 8, URN)
    return m, (c, 1, 10)


def old_temple():
    """What is left of a temple: the floor, nine columns, some of them as they fell; grass between the slabs."""
    m = new(19, 12, 25)
    for x in range(2, 17):
        for z in range(2, 23):
            e = min(x - 2, 16 - x, z - 2, 22 - z)
            if e == 0:
                m.set(x, 1, z, sl(MC + "smooth_quartz")) if (x * 5 + z * 3) % 7 else None
            elif (x * 11 + z * 7) % 13:
                m.set(x, 1, z, mix(MARBLE_ + [MC + "mossy_cobblestone"], x, 1, z))
            else:
                m.set(x, 0, z, MC + "grass_block[snowy=false]"); m.set(x, 1, z, MC + "short_grass")
    hs = {(4, 4): 7, (8, 4): 7, (12, 4): 4, (14, 4): 0, (4, 8): 7, (14, 8): 2, (4, 12): 5, (14, 12): 7, (4, 16): 1, (14, 16): 7, (4, 20): 3, (9, 20): 6, (14, 20): 7}
    for (x, z), h in hs.items():
        if h:
            broken_column(m, x, z, h, y0=2, cap=h == 7)
    for x in range(4, 9):
        m.set(x, 10, 4, mix(MARBLE_, x, 10, 4))
    for z in range(4, 9):
        m.set(4, 10, z, mix(MARBLE_, 4, 10, z))
    for z in range(12, 21):
        m.set(14, 10, z, mix(MARBLE_, 14, 10, z)) if z != 17 else None
    lying(m, 7, 14, 5); lying(m, 11, 16, 1, "z"); lying(m, 17, 9, 4, "z")
    for i in range(5):
        m.set(7 + i, 1, 14, mix(MARBLE_, i, 1, 14)); m.set(7 + i, 2, 14, MC + "quartz_pillar[axis=x]")
    m.set(9, 2, 8, MC + "chiseled_quartz_block"); m.set(9, 3, 8, SU + "statue[facing=south,powered=false,waterlogged=false]"); m.set(11, 2, 7, CHEST.format("south")); m.set(7, 2, 8, URN)
    for x, y, z in ((4, 9, 4), (14, 9, 16), (8, 9, 4)):
        m.set(x, y, z + 1, MC + "vine[east=false,north=true,south=false,up=false,west=false]") if free(m, x, y, z + 1) else None
    return m, (9, 1, 24)


def aqueduct():
    """Three arches of an aqueduct that nobody mends any more."""
    m = new(31, 17, 7)
    B = [MC + "stone_bricks", MC + "cracked_stone_bricks", MC + "stone_bricks", MC + "mossy_stone_bricks", MC + "bricks"]
    tops = lambda x: 13 if x < 13 else 12 - (x * 7 % 3) if x < 23 else max(2, 9 - (x - 23) * 2)
    for x in range(1, 30):
        u = (x - 1) % 9
        pier = u in (0, 1, 2) or x < 3
        for z in range(2, 5):
            for y in range(0, tops(x)):
                arch = not pier and y < 7 + math.sqrt(max(0, 9 - (u - 5.5) ** 2)) - 0.4
                if not arch:
                    m.set(x, y, z, MC + "bricks" if not pier and y == int(7 + math.sqrt(max(0, 9 - (u - 5.5) ** 2)) - 0.4) + 1 else mix(B, x, y, z))
            if x < 15 and z in (2, 4):
                m.set(x, 13, z, sl(MC + "stone_brick"))
        if pier and tops(x) > 8:
            for z in (1, 5):
                for y in range(0, 5):
                    m.set(x, y, z, mix(B, x, y, z)) if u != 1 else None
    blob(m, 27, 3, 2.8, 2, B, 6)
    for x, z in ((20, 5), (24, 1), (25, 5), (28, 1)):
        put(m, x, 1, z, sl(MC + "stone_brick")); put(m, x + 1, 1, z, MC + "short_grass")
    return m, (15, 1, 6)


def vintner():
    """Rows of vines, a treading floor under a roof, jars waiting."""
    m = new(21, 8, 17)
    for z in range(1, 11, 3):
        for x in range(1, 13):
            m.set(x, 0, z, MC + "coarse_dirt")
            m.set(x, 1, z, fence(MC + "oak") if x % 4 == 1 else LEAF.format("oak")); m.set(x, 2, z, LEAF.format("oak") if x % 4 != 1 else fence(MC + "oak"))
            if x % 3 == 0:
                m.set(x, 1, z + 1, MC + "sweet_berry_bush[age=3]")
    for x in range(14, 20):
        for z in range(3, 10):
            m.set(x, 0, z, mix(STONE_, x, 0, z))
    for x, z in ((14, 3), (19, 3), (14, 9), (19, 9)):
        for y in range(1, 4):
            m.set(x, y, z, log("stripped_oak"))
    roof(m, 14, 3, 19, 9, 4, MC + "brick", MC + "brick", axis="z", over=1)
    for x in (15, 16):
        for z in (5, 6):
            m.set(x, 1, z, MC + "red_wool")
    for x in range(14, 18):
        for z in range(4, 8):
            if x in (14, 17) or z in (4, 7):
                m.set(x, 1, z, sl(MC + "stone_brick")) if (x, z) != (14, 4) else None
    for z in (5, 6, 7, 8):
        m.set(18, 1, z, [barrel(), URN, JAR, barrel()][z - 5])
    m.set(15, 1, 12, CHEST.format("south")); m.set(17, 1, 12, st(MC + "oak", "south"))
    olive_tree(m, 6, 14, 3)
    return m, (12, 1, 16)


# ------------------------------------------------------------------ mountains

def pass_cairn():
    """Everyone who crosses the pass adds a stone; poles show the way in the snow."""
    m = new(11, 9, 11)
    c = 5
    for x in range(1, 10):
        for z in range(1, 10):
            q = math.hypot(x - c, z - c)
            for y in range(1, 6):
                if q < 3.4 - 0.66 * y + 0.4 * ((x * 5 + z * 3 + y) % 3 == 0):
                    m.set(x, y, z, mix(STONE_, x, y, z))
    top = max(y for (x, y, z) in m.blocks if x == c and z == c)
    for y in range(top + 1, top + 4):
        m.set(c, y, c, fence(MC + "spruce"))
    m.set(c - 1, top + 3, c, MC + "red_wall_banner[facing=west]"); m.set(c + 1, top + 3, c, MC + "yellow_wall_banner[facing=east]")
    m.set(c, 1, 8, sl(MC + "stone")); m.set(c + 1, 1, 8, MC + "candle[candles=2,lit=true,waterlogged=false]"); m.set(1, 1, 9, fence(MC + "spruce")); m.set(1, 2, 9, d.lantern(False)); m.set(9, 1, 1, fence(MC + "spruce")); m.set(9, 2, 1, d.lantern(False))
    return m, (c, 1, 10)


def adit():
    """Mouth of an old mine in its own hillock: props, a cart, what was left lying."""
    m = new(15, 10, 15)
    for x in range(15):
        for z in range(0, 11):
            h = int(round(6.5 * max(0, 1 - ((x - 7) / 7.4) ** 2) * max(0, 1 - ((z - 3) / 7.6) ** 2) + 0.6 * math.sin(x * 1.3 + z)))
            for y in range(1, h + 1):
                m.set(x, y, z, MC + "grass_block[snowy=false]" if y == h and z < 8 else mix(STONE_ + [MC + "tuff", MC + "stone"], x, y, z))
    for z in range(3, 12):
        for x in range(6, 9):
            m.set(x, 0, z, MC + "gravel")
            for y in range(1, 4):
                m.set(x, y, z, None)
        if z % 3 == 0:
            for y in range(1, 3):
                m.set(6, y, z, fence(MC + "oak")); m.set(8, y, z, fence(MC + "oak"))
            for x in range(6, 9):
                m.set(x, 3, z, MC + "oak_planks")
        m.set(7, 1, z, MC + "rail[shape=north_south,waterlogged=false]") if z > 3 else None
    for x, y, z, k in ((5, 1, 4, "iron_ore"), (5, 2, 5, "coal_ore"), (9, 1, 6, "copper_ore"), (9, 2, 4, "iron_ore"), (7, 2, 2, "gold_ore"), (6, 1, 2, "iron_ore")):
        m.set(x, y, z, MC + k)
    m.set(6, 1, 3, CHEST.format("south")); m.set(8, 1, 4, d.lantern(False)); m.set(11, 1, 11, MC + "cobblestone"); m.set(12, 1, 11, MC + "gravel"); m.set(12, 1, 12, MC + "cobblestone"); m.set(12, 2, 11, sl(MC + "cobblestone")); m.set(3, 1, 12, barrel())
    m.set(9, 1, 12, fence(MC + "oak")); m.set(9, 2, 12, d.lantern(False))
    return m, (7, 1, 14)


def alp():
    """Summer hut of herders: a cabin of whole logs, stones on the shingles, a pen for the goats."""
    m = new(21, 10, 15)
    for x in range(2, 10):
        for z in range(2, 9):
            m.set(x, 0, z, mix(STONE_, x, 0, z))
            for y in range(1, 4):
                if x in (2, 9) or z in (2, 8):
                    m.set(x, y, z, log("spruce") if x in (2, 9) and z in (2, 8) else MC + f"stripped_spruce_log[axis={'z' if x in (2, 9) else 'x'}]")
    m.set(5, 1, 8, None); m.set(5, 2, 8, None); m.set(7, 2, 8, MC + "glass_pane[east=true,north=false,south=false,waterlogged=false,west=true]")
    roof(m, 2, 2, 9, 8, 4, MC + "dark_oak", MC + "spruce", axis="x", over=1, gable=lambda x, y, z: MC + "spruce_planks")
    for x in (3, 6, 8):
        y = max(b[1] for b in m.blocks if b[0] == x and b[2] == 6)
        m.set(x, y + 1, 6, MC + "stone_button[face=floor,facing=north,powered=false]")
    m.set(3, 1, 3, MC + "hay_block[axis=x]"); m.set(4, 1, 3, MC + "brown_carpet"); m.set(8, 1, 3, CHEST.format("west")); m.set(8, 1, 5, MC + "furnace[facing=west,lit=true]"); m.set(6, 3, 5, d.lantern())
    for y in range(4, 9):
        m.set(8, y, 5, MC + "cobblestone")
    pen(m, 12, 3, 19, 10, gate=(15, 10)); m.set(13, 1, 4, MC + "hay_block[axis=y]"); m.set(18, 1, 4, MC + "water_cauldron[level=3]")
    for x in range(3, 6):
        for y in (1, 2):
            m.set(x + 4, y, 10, MC + "spruce_log[axis=z]")
    m.set(4, 1, 11, st(MC + "spruce", "north")); m.set(3, 1, 11, st(MC + "spruce", "north"))
    return m, (10, 1, 14)


DESERT = ["#c:is_desert", "minecraft:desert", "minecraft:badlands", "natures_spirit:drylands", "natures_spirit:wooded_drylands", "natures_spirit:dusty_slopes", "natures_spirit:arid_highlands", "natures_spirit:lively_dunes", "natures_spirit:blooming_dunes"]
STEPPE = ["minecraft:plains", "minecraft:sunflower_plains", "minecraft:savanna", "natures_spirit:prairie", "natures_spirit:shrubland", "natures_spirit:arid_savanna", "natures_spirit:flowering_shrubland"]
NORTH = ["minecraft:forest", "minecraft:birch_forest", "minecraft:old_growth_birch_forest", "minecraft:dark_forest", "minecraft:flower_forest", "#minecraft:is_taiga", "natures_spirit:fir_forest", "natures_spirit:snowy_fir_forest", "natures_spirit:heather_fields", "natures_spirit:maple_woodlands"]
SOUTH = ["natures_spirit:cypress_fields", "natures_spirit:xeric_plains", "natures_spirit:oak_savanna", "natures_spirit:lavender_fields", "natures_spirit:carnation_fields", "natures_spirit:floral_ridges", "natures_spirit:cedar_thicket", "natures_spirit:flowering_shrubland", "minecraft:plains", "minecraft:meadow",
         "rebuildrome:nile_valley"]
HEIGHTS = ["minecraft:meadow", "minecraft:grove", "minecraft:snowy_slopes", "minecraft:snowy_plains", "minecraft:stony_peaks", "natures_spirit:alpine_clearings", "natures_spirit:alpine_highlands", "natures_spirit:snowy_fir_forest", "minecraft:windswept_hills", "minecraft:windswept_forest"]
# where it stands, how often, how uneven the ground may be, what lives there
WHERE = dict(caravan_well=(DESERT, 14, 4, {"minecraft:camel": 2}), caravan_camp=(DESERT, 12, 4, {"minecraft:camel": 3}), sunk_temple=(DESERT, 9, 5, {}), fallen_king=(DESERT, 6, 5, {}), obelisk=(DESERT, 9, 4, {}), old_bones=(DESERT, 7, 4, {}), rock_arch=(DESERT, 9, 7, {}),
             small_kurgan=(STEPPE, 10, 4, {}), nomads=(STEPPE, 14, 4, {"minecraft:horse": 3}), stone_men=(STEPPE, 9, 4, {}),
             stone_circle=(NORTH + ["minecraft:plains", "minecraft:meadow"], 9, 4, {}), hunters=(NORTH, 13, 5, {}), holy_oak=(NORTH, 9, 5, {}), charcoal=(NORTH, 11, 4, {}), dolmen=(NORTH, 9, 5, {}),
             shepherd=(SOUTH, 14, 4, {"minecraft:sheep": 4}), shrine=(SOUTH + ["minecraft:forest"], 14, 4, {}), old_temple=(SOUTH, 9, 4, {}), aqueduct=(SOUTH, 7, 5, {}), vintner=(SOUTH, 11, 4, {}),
             pass_cairn=(HEIGHTS, 10, 5, {}), adit=(HEIGHTS + NORTH, 8, 6, {}), alp=(HEIGHTS, 11, 5, {"minecraft:goat": 3}))

PIECES = {k: globals()[k] for k in ("caravan_well", "caravan_camp", "sunk_temple", "fallen_king", "obelisk", "old_bones", "rock_arch", "small_kurgan", "nomads", "stone_men", "stone_circle", "hunters", "holy_oak", "charcoal", "dolmen",
                                     "shepherd", "shrine", "old_temple", "aqueduct", "vintner", "pass_cairn", "adit", "alp")}

if __name__ == "__main__":
    out = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/wild"))
    os.makedirs(out, exist_ok=True)
    os.makedirs(os.path.join(out, "..", "..", "..", "data/rebuildrome/rebuildrome/wild"), exist_ok=True)
    for name, fn in PIECES.items():
        if sys.argv[1:] and not any(a in name for a in sys.argv[1:]):
            continue
        m, off = fn()
        m.save(os.path.join(out, name + ".blueprint"), name + ".blueprint", off)
        where, weight, span, animals = WHERE[name]
        with open(os.path.join(out, "..", "..", "..", "data/rebuildrome/rebuildrome/wild", name + ".json"), "w") as f:
            json.dump({"blueprint": f"rebuildrome/wild/{name}.blueprint", "biomes": where, "weight": weight, "span": span, **({"animals": animals} if animals else {})}, f, indent=1)
            f.write("\n")
        print("wrote wild/" + name, f"{m.sx}x{m.sy}x{m.sz}", len(m.blocks))
