"""Rhodes, the capital of the Greeks: agora, palace of the basileus, temple of Athena, stoa, gymnasion, the marble walls,
and before the city the Colossus, the sun god in bronze over his harbour. Marble white, blue and red paint, gold.

    python3 tools/roma/capital_graecia.py [part of a name ...]
"""
import math, sys
from voxel import Model, stairs, slab, AIR
import details as d
import ornament as o
from urbs import (MC, SU, PLASTER, RED, OCHRE, BLACK, MARBLE, QUARTZ, STONE, PORPHYRY, GRANITE, GOLD, GRASS, WATER, PANE, STATUE, WOOD,
                  JAR, URN, BARREL, POT, SACK, put, door, sconce, mosaic, cypress, fountain, pedestal, bed, roses)
from squares import new, spot, bench, plane_tree, olive_tree, crown, OAK, toward, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK

BLUE, AZURE, GREEN = MC + "blue_terracotta", MC + "light_blue_terracotta", MC + "green_terracotta"
BRONZE, BRONZE2, PATINA = MC + "waxed_copper_block", MC + "waxed_cut_copper", MC + "waxed_exposed_cut_copper"
VEIN = MC + "polished_diorite"
BRICKS = MC + "quartz_bricks"


# ------------------------------------------------------------------ sculpture

def capsule(m, a, b, ra, rb, block, flat=1.0):
    """Limb from a to b, its radius running from ra to rb; `flat` < 1 makes it thinner in z. block may be a function (x, y, z)."""
    lo = [int(math.floor(min(a[i], b[i]) - max(ra, rb))) - 1 for i in range(3)]
    hi = [int(math.ceil(max(a[i], b[i]) + max(ra, rb))) + 1 for i in range(3)]
    ab = [b[i] - a[i] for i in range(3)]
    ll = sum(v * v for v in ab) or 1e-9
    for x in range(lo[0], hi[0] + 1):
        for y in range(lo[1], hi[1] + 1):
            for z in range(lo[2], hi[2] + 1):
                t = max(0, min(1, sum(((x, y, z)[i] - a[i]) * ab[i] for i in range(3)) / ll))
                q = [(x, y, z)[i] - a[i] - ab[i] * t for i in range(3)]
                r = ra + (rb - ra) * t
                if q[0] ** 2 + q[1] ** 2 + (q[2] / flat) ** 2 <= r * r:
                    m.set(x, y, z, block(x, y, z) if callable(block) else block)


def egg(m, c, r, block):
    for x in range(int(c[0] - r[0]) - 1, int(c[0] + r[0]) + 2):
        for y in range(int(c[1] - r[1]) - 1, int(c[1] + r[1]) + 2):
            for z in range(int(c[2] - r[2]) - 1, int(c[2] + r[2]) + 2):
                if sum((((x, y, z)[i] - c[i]) / r[i]) ** 2 for i in range(3)) <= 1:
                    m.set(x, y, z, block(x, y, z) if callable(block) else block)


def colossus():
    """Helios in bronze on a marble base, sixty blocks high, a fire in his raised hand and the rays of the sun about his head.
    A ladder climbs inside him to a room behind his eyes and on into the torch."""
    N, B = 41, 9                                                         # base: three steps and a block with a chamber
    m = Model(N, 92, N)
    c = N // 2
    for x in range(N):
        for z in range(N):
            e = max(abs(x - c), abs(z - c))
            m.set(x, 0, z, MARBLE if (x + z) % 2 else VEIN)
            for y in range(1, 4):                                       # steps all round
                if e == 20 - 2 * y + 2 or e == 20 - 2 * y + 1:
                    pass
            for y in (1, 2, 3):
                if e <= 18 - y:
                    f = "north" if z - c == e else "south" if c - z == e else "west" if x - c == e else "east"
                    m.set(x, y, z, stairs("quartz", f) if e == 18 - y and abs(x - c) != abs(z - c) else QUARTZ if e == 18 - y else MARBLE)
            if e <= 12:
                for y in range(4, B + 4):
                    m.set(x, y, z, QUARTZ if y in (4, B + 3) else (BLUE if (x + z) % 3 else GOLD) if y == B + 2 and e == 12 else BRICKS if e == 12 and y % 3 == 0 else MARBLE)
    T = B + 4                                                           # his feet stand on this height
    for x in range(c - 13, c + 14):                                     # cornice
        for z in range(c - 13, c + 14):
            if max(abs(x - c), abs(z - c)) == 13:
                f = "north" if z == c + 13 else "south" if z == c - 13 else "west" if x == c + 13 else "east"
                m.set(x, T - 1, z, stairs("quartz", f, "top") if abs(x - c) != abs(z - c) else slab("smooth_quartz", "top"))
    skin = lambda x, y, z: BRONZE if (x * 7 + y * 3 + z * 5) % 11 else BRONZE2
    cloth = lambda x, y, z: PATINA if (x + z) % 3 else MC + "waxed_exposed_copper"
    hx, hy = 4.2, T + 28
    # legs, the right one a step ahead
    for s, dz in ((-1, 2.0), (1, -0.5)):
        capsule(m, (c + hx * s, T + 27, c), (c + (hx + .3) * s, T + 14, c + dz), 4.3, 3.2, skin)
        capsule(m, (c + (hx + .3) * s, T + 14, c + dz), (c + (hx + .6) * s, T + 3, c + dz * 1.3), 3.3, 2.3, skin)
        capsule(m, (c + (hx + .3) * s, T + 10, c + dz - 0.8), (c + (hx + .5) * s, T + 6, c + dz), 3.1, 2.4, skin)
        capsule(m, (c + (hx + .6) * s, T + 1, c + dz * 1.3 - 1.5), (c + (hx + 1.4) * s, T + 0.6, c + dz * 1.3 + 5), 2.3, 1.9, skin)
        for y in (T,):
            for x in range(-3, 4):
                pass
    # hips and trunk
    egg(m, (c, T + 29, c), (8.2, 5.5, 5.4), skin)
    capsule(m, (c, T + 31, c), (c, T + 39, c), 6.4, 7.6, skin, 0.75)
    egg(m, (c, T + 42, c + 0.3), (9.6, 6.8, 5.9), skin)
    for s in (-1, 1):                                                   # breast, shoulders, belly
        egg(m, (c + 4.2 * s, T + 43.5, c + 3.6), (4.4, 3.2, 2.8), skin)
        egg(m, (c + 10.3 * s, T + 45.5, c), (4.0, 3.9, 3.9), skin)
        for y in (33, 35.5, 38):
            egg(m, (c + 2.2 * s, T + y, c + 4.3), (2.0, 1.3, 1.5), skin)
    # kilt with folds and a sash, the end of the cloak hanging from the left arm to the ground
    for y in range(T + 17, T + 31):
        k = (T + 31 - y) / 14
        rx, rz = 8.6 + 1.9 * k, 5.8 + 2.4 * k
        for x in range(c - 13, c + 14):
            for z in range(c - 10, c + 12):
                q = math.sqrt(((x - c) / rx) ** 2 + ((z - c - 0.4) / rz) ** 2)
                a = math.atan2(z - c, x - c)
                if 0.80 < q <= 1.0 + 0.05 * math.sin(a * 14) and not (y < T + 19 and math.sin(a * 7) > 0.3):
                    m.set(x, y, z, cloth(x, y, z) if math.sin(a * 14) > -0.35 else MC + "waxed_exposed_cut_copper")
    for x in range(c - 10, c + 11):
        for z in range(c - 8, c + 9):
            q = math.sqrt(((x - c) / 8.0) ** 2 + ((z - c - 0.3) / 5.6) ** 2)
            if q <= 1.0:
                m.set(x, T + 31, z, GOLD)
    for y in range(T, T + 40):
        w = 2.2 + 1.0 * math.sin(y * 0.35)
        for z in range(-6, 3):
            if abs(z + 2) < w + 1.5:
                x = c + 14 + int(round(0.8 * math.sin(z * 1.3 + y * 0.1)))
                m.set(x, y, c + z, cloth(x, y, z)); m.set(x + 1, y, c + z, cloth(x + 1, y, z)) if (z + y) % 5 else None
    # arms: the right one lifts the torch, the left one holds the cloak
    capsule(m, (c - 11, T + 46, c), (c - 14.5, T + 55, c + 1), 3.3, 2.7, skin)
    capsule(m, (c - 14.5, T + 55, c + 1), (c - 12.5, T + 65, c + 2.5), 2.6, 1.9, skin)
    egg(m, (c - 12.3, T + 67, c + 2.8), (2.3, 2.3, 2.3), skin)
    capsule(m, (c + 11, T + 46, c), (c + 14, T + 36.5, c - 0.5), 3.3, 2.6, skin)
    capsule(m, (c + 14, T + 36.5, c - 0.5), (c + 13.5, T + 31, c + 6), 2.5, 1.9, skin)
    egg(m, (c + 13.4, T + 30.6, c + 7.6), (2.2, 2.2, 2.2), skin)
    # torch: golden bowl with fire, a railing round it
    tx, tz, ty = c - 12, c + 3, T + 69
    for y, r in ((0, 1.5), (1, 1.5), (2, 2.5), (3, 3.6), (4, 4.3)):
        for x in range(-5, 6):
            for z in range(-5, 6):
                if math.hypot(x, z) <= r:
                    m.set(tx + x, ty + y, tz + z, GOLD if y in (2, 4) else BRONZE2)
    for x in range(-5, 6):
        for z in range(-5, 6):
            q = math.hypot(x, z)
            if 3.6 < q <= 4.5:
                m.set(tx + x, ty + 5, tz + z, slab("waxed_cut_copper") if (x + z) % 2 else GOLD)
            elif q <= 1.6:
                m.set(tx + x, ty + 5, tz + z, MC + "netherrack" if q < 1 else MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    m.set(tx, ty + 6, tz, MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
    # neck and head
    capsule(m, (c, T + 47, c), (c, T + 51, c + 0.3), 2.9, 2.6, skin)
    hc = (c, T + 55.5, c + 0.6)
    egg(m, hc, (4.3, 5.4, 4.7), skin)
    hz = c + 5
    for s in (-1, 1):                                                   # eyes: windows with a dark brow
        m.set(c + 2 * s, T + 56, hz, MC + "yellow_stained_glass"); m.set(c + s, T + 56, hz, skin(0, 1, 0)) ; m.set(c + 3 * s, T + 56, hz - 1, skin(0, 1, 0))
        m.set(c + 2 * s, T + 57, hz, PATINA); m.set(c + 1 * s, T + 57, hz, PATINA); m.set(c + 3 * s, T + 57, hz - 1, PATINA)
        egg(m, (c + 4.4 * s, T + 55, c + 0.5), (0.9, 1.6, 1.2), skin)
    for y in (53, 54, 55, 56):
        m.set(c, T + y, hz + (1 if y < 56 else 0), BRONZE)
    m.set(c, T + 54, hz + 1, BRONZE2)
    for x in (-1, 0, 1):
        m.set(c + x, T + 52, hz, PATINA)
    for x in range(c - 6, c + 7):                                       # curls, falling to the neck
        for y in range(T + 50, T + 63):
            for z in range(c - 6, c + 7):
                q = ((x - c) / 5.2) ** 2 + ((y - hc[1] - 0.6) / 6.2) ** 2 + ((z - c - 0.0) / 5.5) ** 2
                if q <= 1 and (y > T + 59 or z < c + 1 and (abs(x - c) > 2 or z < c - 1)) and (y > T + 58 or z < c + 2):
                    if m.get(x, y, z) == AIR or q > 0.72:
                        m.set(x, y, z, GOLD if (x * 3 + y * 5 + z * 7) % 4 else MC + "raw_gold_block")
    for i in range(9):                                                  # rays of the sun
        a = math.pi * (i / 8)
        for k in range(1, 8):
            x, y = c + math.cos(a) * (5.2 + k), T + 57.5 + math.sin(a) * (5.0 + k)
            if k < 7 or i % 2 == 0:
                x, y = int(math.floor(x + 0.5)), int(math.floor(y + 0.51))
                m.set(x, y, c, GOLD)
                if k < 3:
                    m.set(x, y, c - 1, GOLD)
    # inside: door in the base, chamber, ladder through the left leg and the trunk to the head
    lx, lz = c + 4, c
    for x in range(c - 6, c + 7):
        for z in range(c - 6, c + 7):
            for y in range(4, 9):
                m.set(x, y, z, None)
            m.set(x, 3, z, BLUE if max(abs(x - c), abs(z - c)) in (6, 3) else MARBLE)
    for x in (c - 1, c, c + 1):
        for z in range(c + 6, c + 14):
            for y in (4, 5, 6, 7):
                m.set(x, y, z, None if y < 7 or x == c and False else stairs("quartz", "west" if x < c else "east", "top") if x != c else None)
            m.set(x, 3, z, MARBLE)
        for i, z in enumerate((c + 17, c + 16, c + 15)):                # the steps lead right up to it
            pass
    for x in (c - 3, c + 3):
        o.shaft(m, x, c + 13, 4, 8, MARBLE, GOLD)
    for x in range(c - 3, c + 4):
        m.set(x, 9, c + 13, GOLD if x % 2 else BLUE)
    for x, z in ((c - 5, c - 5), (c + 5, c - 5), (c - 5, c + 5), (c + 5, c + 5)):
        o.shaft(m, x, z, 4, 8, PORPHYRY, GOLD)
    m.set(c, 4, c - 5, MC + "chiseled_quartz_block"); m.set(c, 5, c - 5, GOLD); m.set(c, 6, c - 5, STATUE.format("south")); m.set(c - 2, 4, c - 5, URN); m.set(c + 2, 4, c - 5, POT)
    m.set(c - 6, 4, c, MC + "chest[facing=east,type=single,waterlogged=false]"); m.set(c - 6, 4, c + 1, JAR); m.set(c - 3, 8, c, d.lantern()); m.set(c + 1, 8, c + 3, d.lantern())
    top = T + 53
    for y in range(4, top + 1):                                         # shaft
        for dx in (-1, 0, 1):
            for dz in (0, 1):
                if m.get(lx + dx, y, lz + dz) != AIR and (y > 8):
                    pass
        # the way leans from the leg into the middle of the trunk
        px = lx if y < T + 26 else c + 1
        if y > 8:
            m.set(px, y, lz, None); m.set(px, y, lz + 1, None)
        m.set(px, y, lz, f"{MC}ladder[facing=south,waterlogged=false]")
        if m.get(px, y, lz - 1) == AIR:
            m.set(px, y, lz - 1, BRONZE)
    for x in range(c, lx + 2):                                          # landing in the hips where he changes over
        for y in range(T + 26, T + 29):
            for z in (lz, lz + 1):
                if not (x == lx and z == lz) or y > T + 25:
                    m.set(x, y, z, None)
        for z in (lz, lz + 1):
            if x != lx or z != lz:
                m.set(x, T + 25, z, BRONZE)
    for y in range(T + 26, T + 29):
        m.set(c + 1, y, lz, f"{MC}ladder[facing=south,waterlogged=false]"); m.set(c + 1, y, lz - 1, BRONZE)
    m.set(lx, T + 25, lz, f"{MC}ladder[facing=south,waterlogged=false]"); m.set(lx, T + 25, lz - 1, BRONZE)
    for x in range(c - 2, c + 3):                                       # room behind his eyes
        for z in range(c - 2, c + 4):
            for y in range(T + 54, T + 58):
                if (x - c) ** 2 / 9 + (z - c - 0.6) ** 2 / 14 <= 1:
                    m.set(x, y, z, None)
            if m.get(x, T + 53, z) != AIR or True:
                m.set(x, T + 53, z, BRONZE2)
    m.set(c + 1, T + 53, lz, f"{MC}ladder[facing=south,waterlogged=false]"); m.set(c + 1, T + 54, lz, MC + "waxed_copper_trapdoor[facing=south,half=bottom,open=false,powered=false,waterlogged=false]") if False else None
    for s in (-1, 1):
        for z in (c + 4, c + 5):
            m.set(c + 2 * s, T + 56, z, MC + "yellow_stained_glass" if z == hz else None)
    m.set(c - 2, T + 54, c, stairs("dark_oak", "west")); m.set(c - 1, T + 57, c, d.lantern())
    return m, (c, 1, N - 1)


# ------------------------------------------------------------------ shared parts

LIME = [MC + "smooth_sandstone", MC + "smooth_sandstone", MC + "smooth_sandstone", MC + "cut_sandstone"]
FLAGS = [MC + "smooth_stone", MC + "smooth_stone", MC + "polished_andesite", MC + "smooth_stone", MC + "stone"]
CARPET = MC + "{}_carpet"
DARK = MC + "dark_oak_planks"
CHEST = MC + "chest[facing={},type=single,waterlogged=false]"
FIRE = MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"


def pick(options, x, y, z):
    return options[(x * 7349 ^ y * 3571 ^ z * 9127) % 97 % len(options)]


def floor(m, x0, z0, x1, z1, y=0, a=MARBLE, b=VEIN, edge=None):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, y, z, edge if edge and (x in (x0, x1) or z in (z0, z1)) else a if (x + z) % 2 else b)


def wall_ring(m, x0, z0, x1, z1, y0, y1, fn):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, fn(x, y, z))


def gap(m, x0, x1, z0, z1, y, h, head=True):
    """Doorway through a wall, whichever way it runs, with a marble lintel."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for k in range(h):
                m.set(x, y + k, z, None)
            if head:
                m.set(x, y + h, z, QUARTZ)


def doric(m, x, z, y0, y1, r=0, lower=None):
    """Doric column: no base, a broad capital. r = 1: five blocks in a cross, as thick as in the great temples."""
    if r == 0:
        o.shaft(m, x, z, y0, y1, lower or MARBLE, MARBLE)
        return
    for y in range(y0, y1 + 1):
        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            m.set(x + dx, y, z + dz, MC + "quartz_pillar[axis=y]" if y < y1 else QUARTZ)
    for dx in (-1, 1):
        for dz in (-1, 1):
            m.set(x + dx, y1, z + dz, slab("smooth_quartz", "top"))


def triglyphs(m, x0, z0, x1, z1, y, step=3):
    """Doric frieze, two courses: blue triglyphs, white metopes with a red ground."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                k = (x - x0) if z in (z0, z1) else (z - z0)
                t = k % step == 0
                m.set(x, y, z, BLUE if t else MARBLE); m.set(x, y + 1, z, BLUE if t else RED if k % step == 1 else MARBLE)


def coffered(m, x0, z0, x1, z1, y, ground=BLUE):
    """Painted wooden ceiling: beams and coloured fields with a golden star."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, y, z, DARK if (x - x0) % 3 == 0 or (z - z0) % 3 == 0 else GOLD if (x - x0) % 3 == 1 and (z - z0) % 3 == 1 and (x + z) % 2 else ground)


def light(m, x, y, z, drop=1):
    for k in range(drop):
        m.set(x, y - k, z, MC + "chain[axis=y,waterlogged=false]")
    m.set(x, y - drop, z, d.lantern())


def couch_(m, x, y, z, look, colour="red"):
    """Dining couch for two: wood, a cushion."""
    m.set(x, y, z, stairs("dark_oak", d.OPP[look]))


def tripod(m, x, y, z):
    m.set(x, y, z, o.post("up", "turned", MC + "cut_copper")); m.set(x, y + 1, z, FIRE)


def herm(m, x, y, z, look="south"):
    m.set(x, y, z, MC + "quartz_pillar[axis=y]"); m.set(x, y + 1, z, STATUE.format(look))


def sun(m, cx, cz, y, r, ray=OCHRE, disc=GOLD, field=MARBLE, ring=BLUE):
    """Mosaic of the sun god: a golden disc with sixteen rays in a blue meander ring."""
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            q = math.hypot(x - cx, z - cz)
            if q > r + 0.4:
                continue
            a = math.atan2(z - cz, x - cx) * 8 / math.pi
            on = abs(a - round(a)) < 0.28 + 0.06 * (r - q) / r
            m.set(x, y, z, ring if q > r - 0.6 else field if q > r - 1.7 else disc if q <= r * 0.28 else ray if on else (AZURE if q > r * 0.35 else field))


def trireme(m, cx, z0, y, n=33, sail=True, bow=-1, mast=True, cloth=("blue_wool", "white_wool", "red_wool")):
    """Warship: slim hull with a bronze ram, painted eyes, oars on both sides. Lies along z, the bow towards `bow`; y = water line."""
    hull, deck = MC + "spruce_planks", MC + "spruce_slab[type=bottom,waterlogged=false]"
    for i in range(n):
        z = z0 + i if bow < 0 else z0 + n - 1 - i                       # i counts from the bow
        t = i / (n - 1)
        w = 0 if i < 2 else 1 if i < 5 or i > n - 4 else 2
        rise = 1 if i > n - 6 else 0
        for dx in range(-w, w + 1):
            e = abs(dx) == w
            m.set(cx + dx, y - 1, z, hull if w < 2 or abs(dx) < 2 else m.get(cx + dx, y - 1, z)); m.set(cx + dx, y, z, hull)
            m.set(cx + dx, y + 1, z, (RED if i % 6 < 3 else MC + "dark_oak_planks") if e else hull)
            if e:
                m.set(cx + dx, y + 2, z, MC + "dark_oak_slab[type=bottom,waterlogged=false]" if 4 < i < n - 5 else hull)
            for k in range(rise):
                m.set(cx + dx, y + 2 + k, z, hull)
        if 5 <= i <= n - 7 and i % 2 == 0:                               # oars, dipping into the water
            for s in (-1, 1):
                m.set(cx + 3 * s, y + 1, z, trapdoor_(s)); m.set(cx + 4 * s, y, z, MC + "spruce_trapdoor[facing={},half=top,open=false,powered=false,waterlogged=false]".format("west" if s > 0 else "east")) if m.get(cx + 4 * s, y, z) == AIR else None
    f = lambda i: z0 + i if bow < 0 else z0 + n - 1 - i
    m.set(cx, y, f(-1), BRONZE); m.set(cx, y, f(-2), BRONZE2); m.set(cx, y + 2, f(0), hull); m.set(cx, y + 3, f(0), RED); m.set(cx, y + 4, f(0), GOLD)
    for s in (-1, 1):
        m.set(cx + s, y + 1, f(3), MC + "white_terracotta"); m.set(cx + s, y + 1, f(4), BLACK)
        m.set(cx + s, y + 3, f(n - 3), hull)
    for k, i in enumerate((n - 1, n - 1, n - 2, n - 3)):                  # the stern curls up and over
        m.set(cx, y + 3 + k, f(i), RED if k % 2 else hull)
    m.set(cx, y + 6, f(n - 4), GOLD)
    m.set(cx, y + 3, f(n - 4), stairs("dark_oak", "north" if bow < 0 else "south"))
    for z in range(min(f(6), f(n - 8)), max(f(6), f(n - 8)) + 1, 2):
        for s in (-1, 1):
            put(m, cx + s, y + 2, z, stairs("spruce", "west" if s < 0 else "east") if False else deck)
    mz = f(n // 2)
    if not mast:
        return
    for k in range(2, 14):
        m.set(cx, y + k, mz, MC + "stripped_spruce_log[axis=y]")
    if sail:
        for dx in range(-5, 6):
            m.set(cx + dx, y + 12, mz + bow, MC + "stripped_spruce_log[axis=x]")
            for k in range(5, 12):
                if abs(dx) <= 4:
                    m.set(cx + dx, y + k, mz + bow, MC + (cloth[2] if k in (8,) else cloth[0] if abs(dx) == 4 else cloth[1]))
    m.set(cx, y + 14, mz, GOLD)


def trapdoor_(s):
    return MC + "spruce_trapdoor[facing={},half=bottom,open=false,powered=false,waterlogged=false]".format("east" if s > 0 else "west")


# ------------------------------------------------------------------ squares

def agora():
    """The agora: the sun god on his column over a sun of coloured stones, altar of the twelve gods, fountain house, the row of
    the heroes of the tribes, plane trees with round benches, the speakers' stone, stalls under sails."""
    n = 37
    m = new(n, 24, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            e = max(abs(x - c), abs(z - c))
            m.set(x, 0, z, GRANITE if e == c else MARBLE if e == c - 1 else QUARTZ if (x - c) % 6 == 0 or (z - c) % 6 == 0 else pick(FLAGS, x, 0, z))
    sun(m, c, c, 0, 8)
    for x in range(c - 2, c + 3):                                        # column of Helios on three round steps
        for z in range(c - 2, c + 3):
            q = max(abs(x - c), abs(z - c))
            if q == 2:
                f = "north" if z == c + 2 else "south" if z == c - 2 else "west" if x == c + 2 else "east"
                m.set(x, 1, z, stairs("quartz", f) if abs(x - c) != abs(z - c) else slab("smooth_quartz"))
            else:
                m.set(x, 1, z, MARBLE); m.set(x, 2, z, MARBLE if q else QUARTZ)
    for x, z, f in ((c, c + 1, "south"), (c, c - 1, "north"), (c + 1, c, "east"), (c - 1, c, "west")):
        m.set(x, 3, z, o.panel("roundel", f, mat=GOLD))
    m.set(c, 3, c, QUARTZ)
    for y in range(4, 14):
        m.set(c, y, c, o.pillar("pillar_base" if y == 4 else "pillar_capital" if y == 13 else "pillar_column", GOLD if y in (4, 13) else AZURE if y == 5 else MARBLE))
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m.set(c + dx, 14, c + dz, slab("smooth_quartz", "top"))
    m.set(c, 14, c, GOLD); m.set(c, 15, c, GOLD); m.set(c, 16, c, STATUE.format("south"))
    for dx, dz in ((3, 0), (-3, 0), (0, 3), (0, -3)):
        spot(m, VIEW, c + dx, 1, c + dz, toward(c + dx, c + dz, c, c))
    # altar of the twelve gods, on the way from the south
    az = c + 11
    for x in range(c - 3, c + 4):
        for z in range(az - 2, az + 3):
            e = abs(x - c) == 3 or abs(z - az) == 2
            m.set(x, 1, z, slab("smooth_quartz") if e else MARBLE)
    for x in (c - 1, c, c + 1):
        m.set(x, 2, az, MC + "chiseled_quartz_block" if x == c else QUARTZ)
    m.set(c, 3, az, FIRE); m.set(c - 1, 3, az, URN); m.set(c + 1, 3, az, POT)
    spot(m, PRAY, c, 2, az + 1, "north"); spot(m, PRAY, c - 1, 1, az + 3, "north"); spot(m, PRAY, c + 1, 1, az + 3, "north")
    # fountain house in the west: porch of four columns, water from lions' heads
    for z in range(c - 5, c + 6):
        for x in range(1, 6):
            m.set(x, 0, z, MARBLE); m.set(x, 6, z, None)
        for y in range(1, 6):
            m.set(1, y, z, MARBLE if y > 1 else BLUE)
        m.set(2, 1, z, WATER if abs(z - c) < 5 else QUARTZ); m.set(3, 1, z, QUARTZ)
        if abs(z - c) in (0, 3):
            m.set(1, 3, z, GOLD); m.set(2, 3, z, SU + "faucet[connected_down=false,enabled=true,extended=false,facing=east,has_jar=false,has_water=true,light_level=0,powered=false]" if False else o.panel("boss", "east", mat=GOLD))
    for z in (c - 5, c + 5):
        for x in (2, 3, 4):
            for y in range(1, 6):
                m.set(x, y, z, MARBLE if x < 4 or y == 1 else None)
    for z in (c - 5, c - 2, c + 2, c + 5):
        doric(m, 5, z, 1, 5)
    for x in range(1, 6):
        for z in range(c - 5, c + 6):
            m.set(x, 6, z, QUARTZ if x in (1, 5) or abs(z - c) == 5 else BLUE)
    triglyphs(m, 1, c - 5, 5, c + 5, 7)
    o.gable(m, 1, c - 5, 5, c + 5, 9, axis="z", overhang=1, fill=MARBLE)
    for z in (c - 3, c, c + 3):
        spot(m, WET, 4, 1, z, "west")
    # heroes of the tribes in the east, on one long pedestal
    for z in range(c - 9, c + 10):
        m.set(n - 5, 1, z, QUARTZ); m.set(n - 5, 2, z, MARBLE if (z - c) % 3 else MC + "chiseled_quartz_block")
        if (z - c) % 3 == 0:
            m.set(n - 5, 3, z, STATUE.format("west"))
        elif abs(z - c) % 3 == 1:
            m.set(n - 6, 2, z, o.panel("slot", "west", mat=BLUE))
    for z in (c - 6, c + 6):
        spot(m, VIEW, n - 8, 1, z, "east")
    bench(m, [(n - 3, z) for z in range(c - 4, c + 5)], "east")
    # plane trees with round benches
    for x, z in ((6, 5), (n - 8, 5), (6, n - 7), (n - 8, n - 7)):
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                q = abs(dx) + abs(dz)
                if max(abs(dx), abs(dz)) == 2 and q < 4:
                    look = "east" if dx == 2 else "west" if dx == -2 else "south" if dz == 2 else "north"
                    m.set(x + dx, 1, z + dz, stairs("smooth_quartz", d.OPP[look])); spot(m, SIT, x + dx, 1, z + dz, look)
                elif q <= 2:
                    m.set(x + dx, 0, z + dz, GRASS)
        plane_tree(m, x, z, h=6, r=4)
    # speakers' stone in the north
    for x in range(c - 3, c + 4):
        for z in range(2, 6):
            m.set(x, 1, z, MARBLE); m.set(x, 2, z, MARBLE if z < 5 else stairs("quartz", "north") if abs(x - c) < 3 else QUARTZ)
        m.set(x, 1, 6, stairs("quartz", "north")) if abs(x - c) < 3 else None
        m.set(x, 3, 2, QUARTZ if abs(x - c) < 3 else None); put(m, x, 3, 2, None)
    m.set(c - 3, 3, 3, MC + "chiseled_quartz_block"); m.set(c - 3, 4, 3, STATUE.format("south")); tripod(m, c + 3, 3, 3)
    spot(m, TALK, c, 3, 4, "south")
    for x in (c - 2, c + 2):
        spot(m, TALK, x, 1, 9, toward(x, 9, c, 4))
    # stalls
    for i, (x, z) in enumerate(((c - 9, c + 8), (c + 9, c + 8), (c - 9, c - 9), (c + 9, c - 9))):
        cols = ("blue", "white") if i % 2 else ("red", "white")
        for dx in (-2, 2):
            for dz in (-1, 1):
                for y in (1, 2, 3):
                    m.set(x + dx, y, z + dz, d.fence("dark_oak") if y < 3 else d.fence("dark_oak"))
        for dx in range(-2, 3):
            for dz in range(-1, 2):
                m.set(x + dx, 4, z + dz, MC + cols[(dx + 2) % 2] + "_wool")
        for dx in (-1, 0, 1):
            m.set(x + dx, 1, z, [BARREL, SACK, POT, MC + "hay_block[axis=y]"][(i + dx) % 4])
            put(m, x + dx, 2, z, [URN, JAR, MC + "melon", MC + "honeycomb_block"][(i + dx + 1) % 4] if dx else None)
        spot(m, SELL, x, 1, z - 1, "south"); spot(m, BUY, x, 1, z + 2, "north")
    spot(m, PLAY, c - 5, 1, c + 5, "north")
    return m, (c, 1, n - 1)


def alsos():
    """Sacred grove: olives and cypresses round a small round temple, a spring, benches in the shade."""
    WX, WZ = 23, 21
    m = new(WX, 16, WZ)
    c, zc = WX // 2, 9
    for x in range(WX):
        for z in range(WZ):
            q = math.hypot(x - c, z - zc)
            way = abs(x - c) <= 1 and z > zc or 5.0 < q <= 6.4
            m.set(x, 0, z, pick(FLAGS, x, 0, z) if way else GRASS)
            if not way and q > 6.5 and (x * 31 + z * 17) % 11 == 0:
                m.set(x, 1, z, MC + ("poppy", "oxeye_daisy", "short_grass", "azure_bluet", "short_grass")[(x + z) % 5])
    for x in range(c - 5, c + 6):                                        # tholos: two steps, eight columns, a round roof
        for z in range(zc - 5, zc + 6):
            q = math.hypot(x - c, z - zc)
            if q <= 4.6:
                m.set(x, 0, z, MARBLE); m.set(x, 1, z, MARBLE if q <= 3.7 else slab("smooth_quartz"))
            if q <= 3.7:
                m.set(x, 1, z, VEIN if (x + z) % 2 else MARBLE)
                m.set(x, 7, z, QUARTZ if q > 2.6 else BLUE)
    for i in range(8):
        a = math.pi / 8 + i * math.pi / 4
        doric(m, c + int(round(3.4 * math.cos(a))), zc + int(round(3.4 * math.sin(a))), 2, 6)
    for x in range(c - 5, c + 6):
        for z in range(zc - 5, zc + 6):
            q = math.hypot(x - c, z - zc)
            for k, r in enumerate((4.6, 3.6, 2.5, 1.4)):
                if q <= r:
                    m.set(x, 8 + k, z, (BLUE if (x + z) % 2 else MARBLE) if k == 0 and q > 3.6 else MC + "bricks" if k else QUARTZ)
    m.set(c, 12, zc, GOLD)
    m.set(c, 2, zc, MC + "chiseled_quartz_block"); m.set(c, 3, zc, GOLD); m.set(c, 4, zc, STATUE.format("south")); light(m, c, 6, zc, 0) if False else None
    spot(m, PRAY, c, 1, zc + 6, "north"); spot(m, VIEW, c, 1, zc - 6, "south")
    for x, z in ((3, 3), (WX - 4, 3), (3, 15), (WX - 4, 15)):
        olive_tree(m, x, z, h=3)
    for x, z in ((1, 9), (WX - 2, 9), (7, 1), (WX - 8, 1), (7, WZ - 2), (WX - 8, WZ - 2)):
        cypress(m, x, z, h=8)
    bench(m, [(c - 4, z) for z in (17, 18)], "east"); bench(m, [(c + 4, z) for z in (17, 18)], "west")
    for x in (c - 3, c + 3):
        herm(m, x, 1, WZ - 2)
    return m, (c, 1, WZ - 1)


def corner(kind):
    """Little squares between the houses."""
    n = {"altar": 9, "herm": 7, "krene": 9, "exedra": 11, "olive": 7}[kind]
    m = new(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            e = max(abs(x - c), abs(z - c))
            m.set(x, 0, z, GRANITE if e == c else pick(FLAGS, x, 0, z))
    if kind == "altar":
        for x in range(c - 2, c + 3):
            for z in range(c - 2, c + 2):
                m.set(x, 1, z, slab("smooth_quartz") if abs(x - c) == 2 or z in (c - 2, c + 1) else MARBLE)
        for x in (c - 1, c, c + 1):
            m.set(x, 2, c - 1, QUARTZ if x != c else MC + "chiseled_quartz_block")
        m.set(c, 3, c - 1, FIRE); m.set(c - 1, 3, c - 1, stairs("quartz", "west")); m.set(c + 1, 3, c - 1, stairs("quartz", "east"))
        for x in (1, n - 2):
            cypress(m, x, 1, h=6); m.set(x, 1, n - 2, POT)
        spot(m, PRAY, c, 1, c + 2, "north"); spot(m, PRAY, c - 1, 1, c + 3, "north")
    elif kind == "herm":
        m.set(c, 1, c, QUARTZ)
        herm(m, c, 2, c); roses(m, 1, 1); roses(m, n - 2, 1)
        bench(m, [(1, z) for z in (3, 4)], "east"); bench(m, [(n - 2, z) for z in (3, 4)], "west")
        spot(m, TALK, c, 1, c + 2, "north")
    elif kind == "krene":
        for x in range(c - 2, c + 3):
            for z in range(c - 2, c + 2):
                e = abs(x - c) == 2 or z in (c - 2, c + 1)
                m.set(x, 1, z, QUARTZ if e else WATER); m.set(x, 0, z, MARBLE)
            for y in range(1, 5):
                m.set(x, y, c - 2, MARBLE if y < 4 else BLUE if (x - c) % 2 == 0 else MARBLE)
        for x in (c - 2, c + 2):
            doric(m, x, c + 1, 2, 4)
        for x in range(c - 2, c + 3):
            for z in range(c - 2, c + 2):
                m.set(x, 5, z, QUARTZ)
        o.gable(m, c - 2, c - 2, c + 2, c + 1, 6, axis="z", overhang=1, fill=MARBLE, marble=True)
        m.set(c, 3, c - 1, o.panel("boss", "south", mat=GOLD)); m.set(1, 1, n - 2, URN); m.set(2, 1, n - 2, POT)
        spot(m, WET, c, 1, c + 2, "north"); spot(m, WET, c - 1, 1, c + 2, "north"); spot(m, TALK, n - 2, 1, n - 2, "west")
    elif kind == "exedra":
        for i in range(13):
            a = math.pi + math.pi * i / 12
            x, z = c + int(round(4 * math.cos(a))), c + 1 + int(round(4 * math.sin(a)))
            look = "south" if abs(x - c) < abs(z - c - 1) else "east" if x < c else "west"
            m.set(x, 1, z, stairs("smooth_quartz", d.OPP[look])); spot(m, SIT, x, 1, z, look) if i % 2 else None
        sun(m, c, c + 1, 0, 3)
        m.set(c, 1, c + 1, MC + "chiseled_quartz_block"); m.set(c, 2, c + 1, STATUE.format("south"))
        cypress(m, 1, n - 2, h=7); cypress(m, n - 2, n - 2, h=7)
        spot(m, TALK, c + 2, 1, c + 2, "west")
    else:
        for x in range(c - 1, c + 2):
            for z in range(c - 1, c + 2):
                m.set(x, 0, z, GRASS)
        olive_tree(m, c, c, h=3)
        for dx, dz, look in ((2, 0, "east"), (-2, 0, "west"), (0, 2, "south"), (0, -2, "north")):
            m.set(c + dx, 1, c + dz, stairs("smooth_quartz", d.OPP[look])); spot(m, SIT, c + dx, 1, c + dz, look)
        m.set(1, 1, 1, URN); m.set(n - 2, 1, 1, POT)
    return m, (c, 1, n - 1)


# ------------------------------------------------------------------ temple of Athena

def athena(m, cx, y, z0):
    """The goddess of gold and ivory, eleven blocks high: helmet with a red crest, shield, spear, a Nike on her hand. Looks south."""
    ivory = lambda x, y, z: MC + "smooth_quartz"
    fold = lambda x, y_, z: GOLD if (x * 5 + z * 3) % 4 else MC + "gold_block"
    for x in range(cx - 4, cx + 5):                                      # pedestal
        for z in range(z0 - 2, z0 + 3):
            e = abs(x - cx) == 4 or abs(z - z0) == 2
            m.set(x, y, z, BLUE if e and (x + z) % 2 else QUARTZ); m.set(x, y + 1, z, MARBLE if not e else slab("smooth_quartz"))
    b = y + 2
    capsule(m, (cx, b, z0), (cx, b + 5, z0), 2.1, 1.7, fold)
    egg(m, (cx, b + 6, z0), (2.3, 1.9, 1.6), fold)
    m.set(cx, b + 6, z0 + 2, BLUE); m.set(cx - 1, b + 6, z0 + 1, BLUE); m.set(cx + 1, b + 6, z0 + 1, BLUE)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            for k in (8, 9, 10):
                m.set(cx + dx, b + k, z0 + dz, MC + "smooth_quartz" if k < 10 and (dz >= 0) else GOLD)
    m.set(cx, b + 8, z0 + 2, MC + "smooth_quartz"); m.set(cx, b + 7, z0 + 1, MC + "smooth_quartz")
    for dx in (-1, 1):
        m.set(cx + dx, b + 9, z0 + 1, MC + "lapis_block")
    for dz in (-2, -1, 0, 1):
        m.set(cx, b + 11, z0 + dz, MC + "red_wool")
    m.set(cx, b + 10, z0 - 2, MC + "red_wool"); m.set(cx, b + 9, z0 - 2, MC + "red_wool")
    # right hand with Nike on a little column, left hand on the shield, the spear leans in her arm
    for k, z in ((5, z0 + 1), (5, z0 + 2)):
        m.set(cx - 3, b + k, z, MC + "smooth_quartz")
    m.set(cx - 2, b + 6, z0, fold(0, 0, 1)); m.set(cx - 3, b + 6, z0, fold(1, 0, 1))
    for k in range(0, 5):
        m.set(cx - 3, b + k, z0 + 2, o.pillar("pillar_column" if 0 < k < 4 else "pillar_base" if k == 0 else "pillar_capital", MARBLE))
    m.set(cx - 3, b + 6, z0 + 2, STATUE.format("south"))
    m.set(cx + 2, b + 6, z0, fold(0, 0, 1)); m.set(cx + 3, b + 5, z0, fold(1, 0, 1)); m.set(cx + 3, b + 4, z0 + 1, MC + "smooth_quartz")
    for dx in range(-2, 3):
        for k in range(-2, 3):
            if dx * dx + k * k <= 5:
                m.set(cx + 3 + dx, b + 2 + k, z0 + 2, GOLD if dx * dx + k * k > 3 or dx == k == 0 else RED)
    for k in range(0, 12):
        m.set(cx + 4, b + k, z0, o.post("up", "plain", GOLD) if k < 11 else o.post("up", "pinched", MC + "iron_block"))


def temple():
    """Temple of Athena: six by eight mighty columns on three steps, painted frieze, the pediment with the birth of the goddess;
    within a hall in two storeys of columns with her image over a pool, behind it the treasure of the city."""
    W_, D_ = 41, 53
    m = Model(W_, 36, D_)
    c = W_ // 2
    x0, x1, z0, z1 = 3, W_ - 4, 3, D_ - 4                                # stylobate 35 x 47
    m.fill(0, 0, 0, W_ - 1, 0, D_ - 1, GRASS)
    for i in range(3):
        for x in range(x0 - 2 + i, x1 + 3 - i):
            for z in range(z0 - 2 + i, z1 + 3 - i):
                e = x in (x0 - 2 + i, x1 + 2 - i) or z in (z0 - 2 + i, z1 + 2 - i)
                if e:
                    f = "east" if x == x0 - 2 + i else "west" if x == x1 + 2 - i else "south" if z == z0 - 2 + i else "north"
                    corner_ = x in (x0 - 2 + i, x1 + 2 - i) and z in (z0 - 2 + i, z1 + 2 - i)
                    m.set(x, 1 + i, z, slab("smooth_quartz") if corner_ else stairs("smooth_quartz", f))
                else:
                    m.set(x, 1 + i, z, MARBLE if i == 2 else STONE)
    F = 3                                                               # floor block, feet at 4
    top = 15                                                            # architrave
    xs, zs = [x0 + 2 + 6 * k for k in range(6)], [z0 + 2 + 6 * k for k in range(8)]
    zs[-1] = z1 - 2
    zs = [z0 + 2 + round(k * (z1 - z0 - 4) / 7) for k in range(8)]
    for x in xs:
        for z in zs:
            if x in (xs[0], xs[-1]) or z in (zs[0], zs[-1]):
                doric(m, x, z, F + 1, top - 1, r=1)
    a0, a1, b0, b1 = x0 + 1, x1 - 1, z0 + 1, z1 - 1
    for x in range(a0, a1 + 1):                                          # architrave, frieze, cornice; ceiling of the walk
        for z in range(b0, b1 + 1):
            k = min(x - a0, a1 - x, z - b0, b1 - z)
            if k <= 2:
                m.set(x, top, z, QUARTZ if k < 2 else MARBLE)
            m.set(x, top + 1, z, DARK if (x + z) % 3 == 0 else BLUE) if k > 0 else None
            m.set(x, top + 2, z, MARBLE)
    triglyphs(m, a0, b0, a1, b1, top + 1)
    for x in range(a0, a1 + 1):                                          # shields of bronze on the architrave
        if (x - a0) % 6 == 4:
            m.set(x, top, b1 + 1, o.panel("roundel", "south", mat=GOLD)); m.set(x, top, b0 - 1, o.panel("roundel", "north", mat=GOLD))
    d.cornice(m, a0, b0, a1, b1, top + 2)
    d.gable_roof(m, a0, b0, a1, b1, top + 3, axis="z", overhang=1)
    d.pediment(m, a0, a1, b1, top + 3); d.pediment(m, a0, a1, b0, top + 3, facing="north")
    # figures in the front pediment
    for x, k in ((c, 5), (c - 3, 4), (c + 3, 4), (c - 6, 3), (c + 6, 3), (c - 9, 2), (c + 9, 2)):
        for y in range(top + 4, top + 3 + k):
            if m.get(x, y, b1) != AIR:
                m.set(x, y, b1, QUARTZ if x != c else GOLD); m.set(x, y, b1 - 1, RED)
    # the house of the goddess
    h0, h1, g0, g1 = x0 + 6, x1 - 6, z0 + 6, z1 - 6
    for x in range(h0, h1 + 1):
        for z in range(g0, g1 + 1):
            m.set(x, F, z, VEIN if (x + z) % 2 else MARBLE)
    def face(x, y, z):
        return BLUE if y == F + 1 else RED if y == top - 1 and (x + z) % 2 else BLUE if y == top - 1 else BRICKS if y % 4 == 0 else MARBLE
    wall_ring(m, h0, g0, h1, g1, F + 1, top, face)
    mid = g0 + 9                                                        # wall between hall and treasury
    for x in range(h0 + 1, h1):
        for y in range(F + 1, top + 1):
            m.set(x, y, mid, face(x, y, mid)); m.set(x, y, g1 - 4, face(x, y, g1 - 4))
    # porch: two columns between the walls, the great door
    for x in range(h0 + 1, h1):
        for y in range(F + 1, top):
            m.set(x, y, g1, None)
    for x in (c - 4, c + 4):
        doric(m, x, g1, F + 1, top - 1, r=1)
    gap(m, c - 2, c + 2, g1 - 4, g1 - 4, F + 1, 8)
    for y in range(F + 1, F + 10):
        for x in (c - 3, c + 3):
            m.set(x, y, g1 - 4, GOLD if y % 3 == 0 else QUARTZ)
    for x in range(c - 3, c + 4):
        m.set(x, F + 9, g1 - 4, GOLD if x % 2 else QUARTZ)
    for x in (c - 7, c + 7):
        m.set(x, F + 1, g1 - 3, MC + "chiseled_quartz_block"); m.set(x, F + 2, g1 - 3, STATUE.format("south")); sconce(m, x + (2 if x < c else -2), F + 4, g1 - 3, "south")
    # hall: two rows of columns in two storeys, coffered ceiling
    zi0, zi1 = mid + 1, g1 - 5
    for x in range(h0 + 1, h1):
        for z in range(zi0, zi1 + 1):
            m.set(x, F, z, BLACK if abs(x - c) in (5,) or z in (zi0, zi1) else MARBLE if (x + z) % 2 else VEIN)
            m.set(x, top, z, DARK if (x - c) % 3 == 0 or z % 3 == 0 else GOLD if (x + z) % 2 else BLUE)
    for x in (c - 6, c + 6):
        for z in range(zi0 + 1, zi1, 4):
            doric(m, x, z, F + 1, F + 6); m.set(x, F + 7, z, QUARTZ); doric(m, x, z, F + 8, top - 1)
        for z in range(zi0, zi1 + 1):
            m.set(x, F + 7, z, QUARTZ)
    athena(m, c, F + 1, zi0 + 3)
    for x in range(c - 4, c + 5):                                        # pool that mirrors her
        for z in range(zi0 + 8, zi0 + 13):
            e = abs(x - c) == 4 or z in (zi0 + 8, zi0 + 12)
            m.set(x, F, z, QUARTZ if e else WATER); m.set(x, F - 1, z, MC + "lapis_block" if not e else STONE)
    for x in (c - 3, c + 3):
        d.brazier(m, x, F + 1, zi0 + 7)
    for z in (zi0 + 2, zi0 + 8, zi0 + 14):
        for x in (c - 9, c + 9):
            if zi0 <= z <= zi1:
                m.set(x, F + 1, z, [URN, POT, MC + "chiseled_quartz_block"][z % 3]); m.set(x, top - 1, z, d.lantern())
    for z in (zi0 + 5, zi0 + 11):
        light(m, c, top - 1, z, 2)
    gap(m, h0 + 3, h0 + 3, mid, mid, F + 1, 2); door(m, h0 + 3, F + 1, mid, "south")
    # treasury of the city
    for x in range(h0 + 1, h1):
        for z in range(g0 + 1, mid):
            m.set(x, top, z, DARK)
    for x in (c - 5, c + 5):
        doric(m, x, g0 + 4, F + 1, top - 1)
    for i, (x, z) in enumerate(((h0 + 1, g0 + 1), (h0 + 3, g0 + 1), (h1 - 1, g0 + 1), (h1 - 3, g0 + 1), (c, g0 + 1), (h1 - 1, g0 + 4))):
        m.set(x, F + 1, z, CHEST.format("south" if z == g0 + 1 else "west"))
    for i, (x, z) in enumerate(((h0 + 2, g0 + 1), (c - 1, g0 + 1), (c + 1, g0 + 1), (h1 - 2, g0 + 1), (h0 + 1, g0 + 3), (h0 + 1, g0 + 5), (h1 - 1, g0 + 6), (c, g0 + 5), (c + 1, g0 + 5), (c, g0 + 6))):
        m.set(x, F + 1, z, [GOLD, URN, MC + "raw_gold_block", POT][i % 4])
    m.set(c, F + 2, g0 + 5, GOLD); light(m, c, top - 1, g0 + 4, 3); light(m, h0 + 3, top - 1, g0 + 5, 3)
    # before the steps: an altar, two bronze tripods
    for x in (c - 12, c + 12):
        m.set(x, 0, D_ - 1, MARBLE); m.set(x, 1, D_ - 1, QUARTZ); m.set(x, 2, D_ - 1, FIRE)
    return m, (c, 1, D_ - 1)


# ------------------------------------------------------------------ stoa, gymnasion, theatre

PICTURE = ("rrooggbb", "robbrrgo", "bbrooyrr", "ggbyyboo")
INK = {"r": RED, "o": OCHRE, "g": GREEN, "b": BLUE, "y": MC + "yellow_terracotta"}


def stoa():
    """The painted stoa: a hall of columns in two storeys, eight shops below, above a gallery with pictures of battles."""
    WX, WZ = 43, 17
    m = new(WX, 22, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, STONE)
    x0, x1, z0, z1 = 1, WX - 2, 1, 13
    for x in range(x0 - 1, x1 + 2):                                      # two steps
        m.set(x, 0, z1 + 2, stairs("smooth_quartz", "north")) if False else m.set(x, 0, z1 + 2, MARBLE)
        m.set(x, 0, z1 + 3, pick(FLAGS, x, 0, 3))
    for x in range(x0, x1 + 1):
        m.set(x, 1, z1 + 1, stairs("smooth_quartz", "north"))
        for z in range(z0, z1 + 1):
            m.set(x, 1, z, MARBLE if (x + z) % 2 else VEIN)
    paint = lambda x, y, z: STONE if y == 2 else BLUE if y == 3 else MARBLE if y < 6 else QUARTZ
    wall_ring(m, x0, z0, x1, z1, 2, 7, lambda x, y, z: None if z == z1 and x0 < x < x1 else pick(LIME, x, y, z) if y > 2 else STONE)
    zb = 7                                                               # wall behind the walk
    for x in range(x0 + 1, x1):
        for y in range(2, 8):
            m.set(x, y, zb, OCHRE if y == 7 else RED if y in (2, 3) else PLASTER)
    for x in range(x0, x1 + 1):                                          # floor of the gallery
        for z in range(z0, z1 + 1):
            m.set(x, 7, z, DARK if x0 < x < x1 and z0 < z < z1 else QUARTZ)
    for x in range(x0, x1 + 1, 4):
        doric(m, x, z1, 2, 6)
    triglyphs(m, x0, z1, x1, z1, 7) if False else None
    for x in range(x0, x1 + 1):
        m.set(x, 7, z1, BLUE if (x - x0) % 2 == 0 else MARBLE)
    # shops
    for i in range(8):
        a = x0 + 1 + i * 5
        if a + 4 > x1:
            break
        for z in range(z0 + 1, zb):
            for y in range(2, 7):
                m.set(a + 4, y, z, PLASTER) if a + 4 < x1 else None
        if i in (0, 7):
            continue
        for x in (a + 1, a + 2, a + 3):
            for y in (2, 3, 4):
                m.set(x, y, zb, None)
            m.set(x, 5, zb, QUARTZ)
            m.set(x, 5, zb + 1, SU + f"awning_{('blue', 'red', 'white')[i % 3]}[bottom=true,facing=south,slanted=true]")
        m.set(a + 1, 2, zb, MC + "chiseled_quartz_block"); m.set(a + 2, 2, zb, slab("smooth_quartz", "top"))
        g = [(BARREL, URN, POT), (MC + "loom[facing=south]", MC + "blue_wool", MC + "white_wool"), (MC + "anvil[facing=west]", MC + "smithing_table", BRONZE), (POT, POT, URN),
             (SACK, MC + "hay_block[axis=y]", BARREL), (MC + "bookshelf", MC + "lectern[facing=south,has_book=false,powered=false]", MC + "cartography_table")][i - 1]
        for k, x in enumerate((a, a + 1, a + 3)):
            m.set(x, 2, z0 + 1, g[k]); put(m, x, 3, z0 + 1, g[(k + 1) % 3]) if k != 1 and "loom" not in g[(k + 1) % 3] and "lectern" not in g[(k + 1) % 3] and "anvil" not in g[(k + 1) % 3] else None
        m.set(a, 2, z0 + 3, BARREL); m.set(a + 2, 6, z0 + 3, d.lantern())
        m.set(a + 2, 4, z0, PANE)
        spot(m, SELL, a + 2, 2, zb - 2, "south"); spot(m, BUY, a + 2, 2, zb + 2, "north")
    for s, a in ((-1, x0 + 1), (1, x1 - 4)):                              # stairs in both end rooms, from the walk to the gallery
        for x in range(a, a + 4):
            for y in (2, 3, 4):
                m.set(x, y, zb, None) if x in (a + 1, a + 2) and y < 4 else None
            m.set(x, 5, zb, QUARTZ) if x in (a + 1, a + 2) else None
        e = a if s < 0 else a + 3                                        # two wide, up towards the back wall and back again
        for k in range(5):                                              # first flight along the outer wall, northwards
            z = zb - 1 - k
            for x in (e, e - s):
                if k < 4:
                    m.set(x, 2 + k, z, stairs("stone_brick", "north"))
                    for y in range(2, 2 + k):
                        m.set(x, y, z, STONE)
                else:
                    for y in range(2, 6):
                        m.set(x, y, z, STONE)
        for k in range(2):                                               # landing, then two steps along the back wall
            x = e - s * (2 + k)
            m.set(x, 6 + k, z0 + 1, stairs("stone_brick", "east" if s < 0 else "west"))
            for y in range(2, 6 + k):
                m.set(x, y, z0 + 1, STONE)
            for y in (7, 8, 9) if k == 0 else (8, 9):
                m.set(x, y, z0 + 1, None)
        for x in (e, e - s):
            for z in range(z0 + 1, zb):
                m.set(x, 7, z, None)
    # gallery
    for y in range(8, 13):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z == z0:
                    m.set(x, y, z, BLUE if y == 8 else OCHRE if y == 12 else PLASTER if z == z0 or x in (x0, x1) else None)
    for x in range(x0, x1 + 1, 4):
        doric(m, x, z1, 8, 12)
    for x in range(x0, x1 + 1):
        if m.get(x, 8, z1) == AIR:
            m.set(x, 8, z1, o.post("up", "turned", MARBLE))
        m.set(x, 13, z1, QUARTZ); m.set(x, 13, z0, QUARTZ)
    for z in range(z0, z1 + 1):
        m.set(x0, 13, z, QUARTZ); m.set(x1, 13, z, QUARTZ)
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            m.set(x, 13, z, DARK if x % 4 == 1 else WOOD)
    triglyphs(m, x0, z0, x1, z1, 14)
    d.cornice(m, x0, z0, x1, z1, 15)
    d.gable_roof(m, x0, z0, x1, z1, 16, axis="x", gable=MARBLE) if False else o.gable(m, x0, z0, x1, z1, 16, axis="x", overhang=1, fill=MARBLE, marble=True)
    for i in range(4):                                                   # pictures in golden frames on the back wall
        a = x0 + 7 + i * 7
        for k in range(8):
            for y in (9, 10):
                if k < 6:
                    m.set(a + k, y, z0, INK[PICTURE[i][(k + 3 * (y - 9)) % 8]])
        for k in range(-1, 7):
            m.set(a + k, 11, z0, GOLD)
    for x in range(x0 + 6, x1 - 4, 6):
        m.set(x, 12, 6, d.lantern()); m.set(x, 6, 10, d.lantern())
        m.set(x, 8, 6, MC + "chiseled_quartz_block") if x % 4 else None; put(m, x, 9, 6, STATUE.format("south")) if x % 4 else None
    for x in (c - 6, c + 6):
        bench_row = [(x + k, z0 + 7) for k in (-1, 0, 1)]
        for (a, b) in bench_row:
            m.set(a, 2, zb + 1, stairs("smooth_quartz", "north")) if m.get(a, 2, zb) != AIR else None
    spot(m, TALK, c - 3, 2, 11, "east"); spot(m, TALK, c - 1, 2, 11, "west")
    return m, (c, 1, WZ - 1)


def gymnasion():
    """Gymnasion: a sanded court between four halls of columns, wrestlers' posts and javelin marks, school of the philosophers,
    bath, oil store, hall with Herakles."""
    WX, WZ = 41, 39
    m = new(WX, 18, WZ)
    c = WX // 2
    x0, x1, z0, z1 = 1, WX - 2, 1, WZ - 4
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    floor(m, x0, z0, x1, z1)
    H = 5
    wall_ring(m, x0, z0, x1, z1, 1, H + 1, lambda x, y, z: STONE if y == 1 else BLUE if y == H + 1 and (x + z) % 3 == 0 else QUARTZ if y == H + 1 else pick(LIME, x, y, z))
    q0, q1, r0, r1 = 11, WX - 12, 13, 28                                  # sand
    for x in range(q0, q1 + 1):
        for z in range(r0, r1 + 1):
            m.set(x, 0, z, MC + "sand" if q0 < x < q1 and r0 < z < r1 else QUARTZ)
    i0, i1, j0, j1 = q0 - 3, q1 + 3, r0 - 3, r1 + 3                       # inner walls of the rooms
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if (x in (i0 - 1, i1 + 1) and j0 - 1 <= z <= j1 + 1) or (z in (j0 - 1, j1 + 1) and i0 - 1 <= x <= i1 + 1) or (z in (j0 - 1,) and (x < i0 or x > i1)) :
                for y in range(1, H + 2):
                    m.set(x, y, z, RED if y == 1 else QUARTZ if y == H + 1 else OCHRE if y == H else PLASTER)
    for x in range(q0, q1 + 1):                                          # colonnade
        for z in (r0, r1):
            m.set(x, H, z, QUARTZ); doric(m, x, z, 1, H - 1) if (x - q0) % 3 == 0 else None
    for z in range(r0, r1 + 1):
        for x in (q0, q1):
            m.set(x, H, z, QUARTZ); doric(m, x, z, 1, H - 1) if (z - r0) % 3 == 0 else None
    # roofs: flat ceilings, one hipped roof over everything with the hole of the court
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (q0 < x < q1 and r0 < z < r1):
                put(m, x, H + 1, z, WOOD if (x + z) % 4 else DARK)
    o.hipped(m, x0, z0, x1, z1, H + 2, 1, [(q0 + 1, r0 + 1, q1 - 1, r1 - 1)])
    d.cornice(m, x0, z0, x1, z1, H + 1)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                k = (x - x0) if z in (z0, z1) else (z - z0)
                if m.get(x, 2, z) != AIR:
                    m.set(x, 2, z, BLUE)
                    if k % 5 == 0:
                        for y in range(1, H + 1):
                            m.set(x, y, z, QUARTZ if y in (1, H) else MC + "quartz_pillar[axis=y]")
    # gate with a small porch
    gap(m, c - 1, c + 1, z1, z1, 1, 4); gap(m, c - 1, c + 1, j1 + 1, j1 + 1, 1, 4)
    for x in range(c - 4, c + 5):
        for z in (z1 + 1, z1 + 2):
            m.set(x, 0, z, MARBLE); m.set(x, 6, z, QUARTZ if z == z1 + 2 or abs(x - c) == 4 else BLUE)
        m.set(x, 0, z1 + 3, pick(FLAGS, x, 0, 2))
    for x in (c - 4, c - 2, c + 2, c + 4):
        doric(m, x, z1 + 2, 1, 5)
    triglyphs(m, c - 4, z1 + 1, c + 4, z1 + 2, 7); o.gable(m, c - 4, z1 - 3, c + 4, z1 + 2, 9, axis="z", overhang=1, fill=MARBLE, marble=True); d.pediment(m, c - 4, c + 4, z1 + 2, 9, relief=False)
    for z in range(j1 + 2, z1):                                          # vestibule walls
        for x in (c - 4, c + 4):
            for y in range(1, H + 1):
                m.set(x, y, z, PLASTER if y > 1 else RED)
    m.set(c, H, z1 - 2, d.lantern())
    # hall of Herakles in the north, open to the court through columns
    for x in range(c - 5, c + 6):
        for y in range(1, H + 1):
            m.set(x, y, j0 - 1, None if y < H else QUARTZ)
    for x in (c - 5, c - 2, c + 2, c + 5):
        doric(m, x, j0 - 1, 1, H - 1)
    for x in (c - 7, c + 7):
        for z in range(z0 + 1, j0 - 1):
            for y in range(1, H + 1):
                m.set(x, y, z, RED if y == 1 else PLASTER)
    sun(m, c, z0 + 5, 0, 3)
    m.set(c, 1, z0 + 1, QUARTZ); m.set(c, 2, z0 + 1, GOLD); m.set(c, 3, z0 + 1, STATUE.format("south"))
    for x in (c - 1, c + 1):
        m.set(x, 1, z0 + 1, QUARTZ); m.set(x, 2, z0 + 1, [URN, POT][x > c])
    for z in range(z0 + 2, j0 - 2):
        m.set(c - 6, 1, z, stairs("smooth_quartz", "west")); m.set(c + 6, 1, z, stairs("smooth_quartz", "east"))
    m.set(c - 3, H, z0 + 4, d.lantern()); m.set(c + 3, H, z0 + 4, d.lantern())
    # north-west: the philosophers' school with a library; north-east: bath
    for x in range(x0 + 1, c - 7):
        m.set(x, 1, z0 + 1, MC + "bookshelf") if x % 4 else m.set(x, 1, z0 + 1, URN); m.set(x, 2, z0 + 1, MC + "bookshelf") if x % 4 else None
    for z in (z0 + 4, z0 + 6):
        for x in range(x0 + 3, c - 9):
            m.set(x, 1, z, stairs("spruce", "south"))
    m.set(x0 + 5, 1, z0 + 2, MC + "lectern[facing=south,has_book=false,powered=false]"); m.set(x0 + 5, H, z0 + 4, d.lantern()); m.set(x0 + 10, H, z0 + 4, d.lantern())
    for x in range(c + 9, x1 - 1):
        for z in range(z0 + 2, z0 + 7):
            e = x in (c + 9, x1 - 2) or z in (z0 + 2, z0 + 6)
            m.set(x, 0, z, QUARTZ if e else WATER)
    m.set(x1 - 1, 1, z0 + 1, URN); m.set(x1 - 1, 1, z0 + 7, POT); m.set(c + 12, H, z0 + 4, d.lantern()); m.set(c + 8, 1, z0 + 1, stairs("smooth_quartz", "north"))
    for x in (i0 + 1, i1 - 1):                                            # doors of the two from the walk
        gap(m, x, x, j0 - 1, j0 - 1, 1, 2)
    # rooms at the sides: oil store and changing room in the west, ball room and weapons in the east
    for s, (a, b, w) in ((-1, (x0 + 1, i0 - 2, i0 - 1)), (1, (i1 + 2, x1 - 1, i1 + 1))):
        zm = (r0 + r1) // 2
        for x in range(a, b + 1):
            for y in range(1, H + 1):
                m.set(x, y, zm, RED if y == 1 else PLASTER)
        for z in (zm - 5, zm + 5):
            gap(m, w, w, z, z, 1, 2); door(m, w, 1, z, "west" if s < 0 else "east")
            m.set((a + b) // 2, H, z, d.lantern())
        far = a if s < 0 else b
        for i, z in enumerate(range(j0, j1 + 1, 2)):
            if z != zm:
                m.set(far, 1, z, ([JAR, URN, BARREL, POT] if s < 0 else [MC + "hay_block[axis=y]", BARREL, MC + "target", CHEST.format("west")])[i % 4])
        for z in range(zm + 2, zm + 5):
            m.set(far + (1 if s < 0 else -1) * 2, 1, z, stairs("spruce", "west")) if False else None
    for x in (x0, x1):
        for z in range(z0 + 5, z1 - 2, 6):
            m.set(x, 4, z, PANE)
    for x in range(x0 + 4, x1 - 2, 5):
        m.set(x, 4, z0, PANE)
    # the court: wrestlers' ring, straw men, javelin marks, water, trees at the corners
    for x in range(c - 3, c + 4):
        for z in range(18, 25):
            q = math.hypot(x - c, z - 21)
            if 2.6 < q <= 3.5:
                m.set(x, 0, z, MC + "red_sand")
    for x, z in ((q0 + 2, r0 + 2), (q0 + 2, r1 - 2)):
        m.set(x, 1, z, d.fence("spruce")); m.set(x, 2, z, MC + "target")
    for x, z in ((q1 - 2, r0 + 2), (q1 - 2, r1 - 2)):
        m.set(x, 1, z, MC + "hay_block[axis=y]"); m.set(x, 2, z, MC + "hay_block[axis=y]"); m.set(x, 3, z, MC + "carved_pumpkin[facing=west]")
    for x in (c - 1, c, c + 1):
        m.set(x, 1, r0 + 1, MC + "water_cauldron[level=3]" if x != c else MC + "chiseled_quartz_block")
    m.set(c, 2, r0 + 1, STATUE.format("south"))
    for x in (q0 - 2, q1 + 2):
        for z in range(r0 + 1, r1, 4):
            herm(m, x, 1, z, "east" if x < c else "west") if (z - r0) % 8 == 1 else m.set(x, 1, z, stairs("smooth_quartz", "west" if x < c else "east"))
    for x in (i0 + 1, c, i1 - 1):
        for z in (j0 + 1, j1 - 1):
            m.set(x, H, z, d.lantern())
    spot(m, PLAY, c - 1, 1, 21, "east"); spot(m, PLAY, c + 1, 1, 21, "west"); spot(m, VIEW, c, 1, 26, "north"); spot(m, TALK, c - 7, 1, r1 + 1, "east"); spot(m, TALK, c - 5, 1, r1 + 1, "west")
    return m, (c, 1, WZ - 1)


def theatre():
    """Theatre: twelve rows of marble seats round the dancing floor with the altar of Dionysos, stairs between the blocks,
    the stage house with painted panels, a wall of ashlar holding the seats, an arcade under the top row."""
    R0, ROWS = 7, 12
    R = R0 + ROWS + 1
    WX, WZ = 2 * R + 3, R + 17
    m = new(WX, 22, WZ)
    c, zc = WX // 2, R + 1                                                # centre of the dancing floor
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    for x in range(WX):
        for z in range(0, zc + 3):
            dz = min(0, z - zc)
            q = math.hypot(x - c, dz)
            if q > R + 0.5 or z > zc + 2:
                continue
            if q < R0 - 0.5:
                continue
            row = min(ROWS, int(q - R0 + 0.5))                            # 0 = lowest
            h = row + 1
            a = math.degrees(math.atan2(-dz, x - c))
            stair = any(abs(math.radians(a - k)) * q < 1.0 for k in (30, 60, 90, 120, 150)) and row < ROWS
            face = abs(dz) > abs(x - c)
            look = "south" if face else ("east" if x < c else "west")
            end = z == zc + 2 or q > R - 0.5
            for y in range(0, h):
                m.set(x, y, z, pick(LIME, x, y, z) if (end or y < 1 or q > R - 1.5) else STONE)
            if row == ROWS:
                m.set(x, h, z, QUARTZ if q > R - 0.5 else MARBLE)
                if q > R - 0.5:
                    m.set(x, h + 1, z, slab("smooth_quartz"))
            elif z == zc + 2:
                m.set(x, h, z, QUARTZ)
            elif stair:
                m.set(x, h, z, stairs("stone_brick", d.OPP[look]))
            else:
                m.set(x, h, z, stairs("smooth_quartz", d.OPP[look]) if row else stairs("quartz", d.OPP[look]))
    for i, x, z, look in [(i, c + int(round((R0 + r) * math.cos(math.radians(a)))), zc - int(round((R0 + r) * math.sin(math.radians(a)))), a) for i, (r, a) in enumerate(((1, 45), (1, 75), (1, 105), (2, 135), (3, 80), (3, 100), (5, 50), (5, 70), (4, 128)))]:
        y = next((y for y in range(20, 0, -1) if m.get(x, y, z) != AIR), 0)
        if "quartz_stairs" in m.get(x, y, z):
            spot(m, SIT, x, y, z, toward(x, z, c, zc + 4))
    for x in range(c - R0, c + R0 + 1):                                    # dancing floor
        for z in range(zc - R0, zc + 9):
            if math.hypot(x - c, z - zc) <= R0 - 0.5 or z > zc and abs(x - c) <= R0 - 1 or z in range(zc + 3, zc + 7):
                m.set(x, 0, z, MARBLE if math.hypot(x - c, z - zc) > R0 - 1.6 and z <= zc else MC + "smooth_sandstone")
    for x in range(0, WX):
        for z in range(zc + 3, zc + 7):
            m.set(x, 0, z, pick(FLAGS, x, 0, z))
    sun(m, c, zc, 0, 3)
    m.set(c, 1, zc, MC + "chiseled_quartz_block"); m.set(c, 2, zc, FIRE)
    # stage house
    s0, s1, t0, t1 = c - 12, c + 12, zc + 9, zc + 13
    for x in range(s0, s1 + 1):
        for z in range(zc + 7, t1 + 1):
            m.set(x, 0, z, MARBLE)
            if z < t0:                                                    # stage on half columns, two high
                m.set(x, 2, z, DARK if x % 3 else WOOD); m.set(x, 1, z, STONE if z > zc + 7 else (RED if x % 2 else BLUE) if x % 4 else QUARTZ)
    for x in (s0 - 1, s1 + 1):                                            # steps up to the stage from both sides
        f = "east" if x < c else "west"
        m.set(x, 2, zc + 8, stairs("smooth_quartz", f)); m.set(x, 1, zc + 8, MARBLE); m.set(x + (-1 if x < c else 1), 1, zc + 8, stairs("smooth_quartz", f))
        m.set(x, 0, zc + 8, STONE)
    wall_ring(m, s0, t0, s1, t1, 1, 9, lambda x, y, z: STONE if y < 2 else QUARTZ if y == 9 else MARBLE if z == t0 else pick(LIME, x, y, z))
    for x in range(s0 + 1, s1):
        for z in range(t0 + 1, t1):
            m.set(x, 2, z, DARK); m.set(x, 1, z, STONE); m.set(x, 9, z, WOOD)
    for i, x in enumerate(range(s0 + 2, s1 - 1, 4)):                      # painted panels between half columns, three doors
        mid_ = x + 2
        for y in range(3, 9):
            m.set(x, y, t0, MC + "quartz_pillar[axis=y]" if 3 < y < 8 else QUARTZ)
        if mid_ < s1 - 1:
            if mid_ in (c, c - 8, c + 8):
                gap(m, mid_, mid_, t0, t0, 3, 3 if mid_ == c else 2); m.set(mid_, 6, t0, GOLD)
            else:
                for dx in (-1, 0, 1):
                    for y in (4, 5, 6):
                        m.set(mid_ + dx, y, t0, INK["rogby"[(dx + y + i) % 5]])
    for x in (s0, s1):
        for y in range(3, 9):
            m.set(x, y, t0, QUARTZ)
    triglyphs(m, s0, t0, s1, t1, 10); d.cornice(m, s0, t0, s1, t1, 11)
    o.gable(m, s0, t0, s1, t1, 12, axis="x", overhang=1, fill=MARBLE, marble=True)
    gap(m, c, c, t1, t1, 1, 0, False)
    m.set(c, 2, t1 - 1, None); m.set(c, 1, t1 - 1, stairs("stone_brick", "north")); m.set(c, 2, t1, None); m.set(c, 1, t1, None); m.set(c, 3, t1, None); m.set(c, 4, t1, QUARTZ); m.set(c, 0, t1, MARBLE)
    m.set(c, 2, t1 - 1, None)
    for x in (s0 + 2, s1 - 2):
        m.set(x, 3, t1 - 1, CHEST.format("north")); m.set(x + (1 if x < c else -1), 3, t1 - 1, MC + "red_wool"); m.set(x, 3, t0 + 1, BARREL)
    m.set(c - 6, 8, t0 + 2, d.lantern()); m.set(c + 6, 8, t0 + 2, d.lantern()); m.set(c, 8, t0 + 2, d.lantern())
    for x in (c - 5, c + 5):
        herm(m, x, 1, zc + 5)
    for z in range(t1 + 1, WZ):
        for x in range(WX):
            m.set(x, 0, z, pick(FLAGS, x, 0, z) if abs(x - c) < 14 else GRASS)
    for x in (2, WX - 3):
        for z in (WZ - 3, WZ - 7):
            cypress(m, x, z, h=8)
    spot(m, PLAY, c - 2, 1, zc + 2, "east"); spot(m, PLAY, c + 2, 1, zc + 2, "west")
    return m, (c, 1, WZ - 1)


# ------------------------------------------------------------------ the palace of the basileus

def anaktoron():
    """Palace of the king, after Aigai: a front of columns in two storeys with a tall gate in its middle, a great court of
    columns round the mosaic of the sun, the throne hall behind it, banquet rooms, library, bath and armoury at the sides,
    above them the private rooms along a gallery that looks down into the court."""
    WX, WZ = 49, 47
    m = Model(WX, 30, WZ)
    c = WX // 2
    x0, x1, z0, z1 = 1, WX - 2, 1, 40                                     # outer walls; z1 = front wall behind the colonnade is zf
    zf = 36                                                              # wall between the front hall and the court wing
    F = 1                                                                # floor block, feet at 2
    U = 8                                                                # upper floor block, feet at 9
    E = 14                                                               # cornice
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); m.fill(0, 0, z1, WX - 1, 0, WZ - 1, STONE)
    for x in range(WX):
        for z in range(z1 + 1, WZ):
            m.set(x, 0, z, pick(FLAGS, x, 0, z))
    m.fill(x0 - 1, 0, z0 - 1, x1 + 1, 0, z1 + 1, STONE)
    m.fill(x0, F, z0, x1, F, z1, MARBLE)
    for x in range(x0 - 1, x1 + 2):                                      # a step all round
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                f = "east" if x == x0 - 1 else "west" if x == x1 + 1 else "south" if z == z0 - 1 else "north"
                edge = x in (x0 - 1, x1 + 1) and z in (z0 - 1, z1 + 1)
                m.set(x, F, z, slab("smooth_quartz") if edge else stairs("smooth_quartz", f))
    w0, w1 = 13, WX - 14                                                 # inner walls of the wings
    t1 = 14                                                              # front wall of the throne hall
    outside = lambda x, y, z: STONE if y == F + 1 else BLUE if y == F + 2 else QUARTZ if y == U else BLUE if y == E - 1 and (x + z) % 2 else OCHRE if y == E - 1 else QUARTZ if y == E else pick(LIME, x, y, z)
    # wings and front building: walls and floors
    for a0, a1, b0, b1 in ((x0, w0, z0, zf), (w1, x1, z0, zf), (x0, x1, zf, z1)):
        for y in range(F + 1, E + 1):
            for x in range(a0, a1 + 1):
                for z in range(b0, b1 + 1):
                    if x in (a0, a1) or z in (b0, b1):
                        if x in (x0, x1) or z == z0:
                            m.set(x, y, z, outside(x, y, z))
                        elif z != z1:
                            m.set(x, y, z, QUARTZ if y in (U, E) else PLASTER)
        for x in range(a0 + 1, a1):
            for z in range(b0 + 1, b1 + (1 if b1 == z1 else 0)):
                m.set(x, F, z, MARBLE if (x + z) % 2 else VEIN)
                m.set(x, U, z, DARK if (x + z) % 5 else WOOD); m.set(x, E, z, DARK)
    for z in range(z0 + 1, zf):                                          # walls of the wings to the outside: pilasters, windows
        if (z - z0) % 7 == 0:
            for x in (x0, x1):
                for y in range(F + 1, E):
                    m.set(x, y, z, QUARTZ if y in (F + 1, U - 1, U, U + 1, E - 1) else MC + "quartz_pillar[axis=y]")
        elif (z - z0) % 7 in (3, 4):
            for x, f in ((x0, "west"), (x1, "east")):
                m.set(x, F + 4, z, PANE); m.set(x, F + 5, z, PANE); m.set(x, U + 2, z, PANE); m.set(x, U + 3, z, PANE); m.set(x, U + 4, z, QUARTZ); m.set(x, F + 6, z, QUARTZ)
    # ---- front: ten columns below and above, in the middle the gate, a storey higher
    for x in range(x0, x1 + 1):
        m.set(x, U, z1, BLUE if (x - x0) % 2 == 0 else MARBLE); m.set(x, E, z1, QUARTZ); m.set(x, U - 1, z1, QUARTZ)
        if abs(x - c) > 5 and (x - x0) % 4 != 0:
            m.set(x, U + 1, z1, o.post("up", "turned", MARBLE))
    for x in range(x0, x1 + 1, 4):
        if abs(x - c) > 5:
            doric(m, x, z1, F + 1, U - 2); doric(m, x, z1, U + 1, E - 1)
    for y in range(F + 1, E):
        m.set(x0, y, z1, QUARTZ if y in (F + 1, U - 1, U, E - 1) else MC + "quartz_pillar[axis=y]"); m.set(x1, y, z1, m.get(x0, y, z1))
    for x in range(x0 + 1, x1):                                          # wall behind the columns: painted, with windows and shields
        for y in range(F + 1, U):
            m.set(x, y, zf, RED if y in (F + 1, F + 2) else OCHRE if y == U - 1 else PLASTER)
        for y in range(U + 1, E):
            m.set(x, y, zf, BLUE if y == U + 1 else OCHRE if y == E - 1 else PLASTER)
        if (x - x0) % 4 == 2 and abs(x - c) > 6:
            m.set(x, F + 4, zf + 1, o.panel("roundel", "south", mat=GOLD if x % 8 < 4 else BRONZE2))
    P1 = z1 + 3                                                          # the gate: four mighty columns, pediment
    for x in range(c - 7, c + 8):
        for z in range(z1 + 1, P1 + 1):
            m.set(x, F, z, MARBLE if (x + z) % 2 else VEIN); m.set(x, 0, z, STONE)
        m.set(x, F, P1 + 1, stairs("smooth_quartz", "north") if abs(x - c) < 7 else slab("smooth_quartz"))
    for z in range(z1 + 1, P1 + 1):
        for x, f in ((c - 8, "east"), (c + 8, "west")):
            m.set(x, F, z, stairs("smooth_quartz", f))
    T = E + 1
    for x in range(c - 6, c + 7):                                        # opened over both storeys
        for z in range(zf + 1, z1 + 1):
            for y in range(F + 1, T + 3):
                m.set(x, y, z, None)
    for x in (c - 7, c - 3, c + 3, c + 7):
        doric(m, x, P1 - 1, F + 1, T - 1, r=1)
    for x in (c - 7, c + 7):
        for z in range(zf + 1, z1 + 1):
            for y in range(F + 1, T):
                m.set(x, y, z, QUARTZ if y in (U, F + 1) else MARBLE)
    for x in range(c - 7, c + 8):
        for z in range(zf, P1 + 1):
            m.set(x, T, z, QUARTZ if x in (c - 7, c + 7) or z in (zf, P1) else MARBLE)
            m.set(x, T - 1, z, BLUE if (x + z) % 2 else GOLD if x % 3 == 0 else DARK) if abs(x - c) < 7 and zf < z < P1 - 2 else None
            m.set(x, T + 1, z, MARBLE); m.set(x, T + 2, z, MARBLE)
    triglyphs(m, c - 7, zf, c + 7, P1, T + 1)
    d.cornice(m, c - 7, zf, c + 7, P1, T + 2)
    d.gable_roof(m, c - 7, zf - 6, c + 7, P1, T + 3, axis="z", overhang=1); d.pediment(m, c - 7, c + 7, P1, T + 3); d.pediment(m, c - 7, c + 7, zf - 6, T + 3, facing="north", relief=False)
    for x in range(c - 6, c + 7):                                        # inner face of the gate
        for y in range(F + 1, T):
            m.set(x, y, zf, STONE if y == F + 1 else BLUE if y == F + 2 else GOLD if y == U + 2 and x % 2 else MARBLE)
    gap(m, c - 2, c + 2, zf, zf, F + 1, 6)
    for y in range(F + 1, F + 8):
        for x in (c - 3, c + 3):
            m.set(x, y, zf, GOLD if y % 3 == 0 else QUARTZ)
    m.set(c, F + 7, zf, GOLD)
    for x in (c - 5, c + 5):
        m.set(x, F + 1, zf + 1, MC + "chiseled_quartz_block"); m.set(x, F + 2, zf + 1, GOLD); m.set(x, F + 3, zf + 1, STATUE.format("south"))
        m.set(x, U + 4, zf + 1, MC + "blue_wall_banner[facing=south]"); d.brazier(m, x + (1 if x > c else -1) * 0, F + 1, z1 - 1)
    light(m, c, T - 1, z1 - 2, 4)
    for s in (-1, 1):                                                    # hall behind the columns: benches, lamps; doors from the gate
        gap(m, c + 7 * s, c + 7 * s, zf + 2, zf + 2, F + 1, 3); gap(m, c + 7 * s, c + 7 * s, zf + 2, zf + 2, U + 1, 3) if False else None
        for x in (c + 11 * s, c + 19 * s):
            m.set(x, U - 1, zf + 2, d.lantern()); m.set(x, E - 1, zf + 2, d.lantern())
        for x in (c + 10 * s, c + 11 * s, c + 14 * s, c + 15 * s):
            m.set(x, F + 1, zf + 1, stairs("smooth_quartz", "north"))
    # ---- court
    q0, q1, r0, r1 = w0 + 4, w1 - 4, t1 + 4, zf - 4                       # open part, columns on its edge
    for x in range(w0 + 1, w1):
        for z in range(t1 + 1, zf):
            m.set(x, F, z, MARBLE if (x + z) % 2 else VEIN)
            for y in range(F + 1, 29):
                if z < zf - 7 or y < T + 3:
                    m.set(x, y, z, None)
    for x in range(q0, q1 + 1):
        for z in range(r0, r1 + 1):
            m.set(x, F, z, BLUE if (x in (q0 + 1, q1 - 1) or z in (r0 + 1, r1 - 1)) and (x + z) % 3 else MARBLE if x in (q0, q1) or z in (r0, r1) else pick([MC + "smooth_stone", MARBLE, MARBLE, VEIN], x, 1, z))
    sun(m, c, (r0 + r1) // 2, F, min(q1 - q0, r1 - r0) // 2 - 2)
    for x in range(w0 + 1, w1):                                          # gallery on the columns
        for z in range(t1 + 1, zf):
            k = max(q0 - x, x - q1, r0 - z, z - r1)
            if k >= 0:
                m.set(x, U - 1, z, QUARTZ if k == 0 else None); m.set(x, U, z, QUARTZ if k == 0 else WOOD if (x + z) % 4 else DARK)
                m.set(x, E, z, QUARTZ if k == 0 else DARK)
            if k == 0:
                put(m, x, U + 1, z, o.post("up", "turned", MARBLE))
    cols = [(x, z) for x in range(q0, q1 + 1, 4) for z in (r0, r1)] + [(x, z) for z in (r0 + 5, r1 - 5) for x in (q0, q1)]
    for x, z in cols:
        doric(m, x, z, F + 1, U - 2); doric(m, x, z, U + 1, E - 1)
    for x, z in [(x + 2, z) for x in range(q0, q1 - 1, 4) for z in (r0 - 2, r1 + 2)]:
        m.set(x, U - 1, z, d.lantern()); m.set(x, E - 1, z, d.lantern())
    cells = {}
    for x in range(w0, w1 + 1):                                          # its roof falls towards the court
        for z in range(t1, zf + 1):
            k = max(q0 - x, x - q1, r0 - z, z - r1)
            if k >= -1:
                cells[(x, z)] = k + 1
    o.tiles(m, cells, E + 1, only_free=True)
    for x in (q0 + 3, q1 - 3):                                           # two olive trees in marble tubs, an altar of the hearth
        for z in (r0 + 3, r1 - 3):
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    m.set(x + dx, F + 1, z + dz, GRASS if dx == dz == 0 else slab("smooth_quartz"))
            for y in range(F + 2, F + 5):
                m.set(x, y, z, "natures_spirit:olive_log[axis=y]")
            crown(m, x, F + 6, z, 2, 1, "natures_spirit:olive_leaves[distance=1,persistent=true,waterlogged=false]")
    m.set(c, F + 1, (r0 + r1) // 2, MC + "chiseled_quartz_block"); m.set(c, F + 2, (r0 + r1) // 2, FIRE)
    # ---- throne hall: nine wide nave between two rows of columns, painted walls, coffers, the seat of the king under an arch of gold
    H = E + 1
    for y in range(F + 1, H + 3):
        for x in range(w0, w1 + 1):
            for z in (z0, t1):
                m.set(x, y, z, outside(x, y, z) if z == z0 and y < E - 1 else BLUE if y == F + 1 else RED if y in (F + 2, F + 3) else QUARTZ if y in (U, H + 2) else OCHRE if y == H + 1 else PLASTER)
        for x in (w0, w1):
            for z in range(z0 + 1, t1):
                m.set(x, y, z, BLUE if y == F + 1 else RED if y in (F + 2, F + 3) else QUARTZ if y in (U, H + 2) else OCHRE if y == H + 1 else GOLD if y == F + 4 and z % 2 else PLASTER)
    for x in range(w0 + 1, w1):
        for z in range(z0 + 1, t1):
            for y in range(F + 1, H + 2):
                m.set(x, y, z, None)
            m.set(x, F, z, BLACK if x in (w0 + 1, w1 - 1) or z in (z0 + 1, t1 - 1) else GOLD if abs(x - c) == 3 else MARBLE if (x + z) % 2 else VEIN)
    coffered(m, w0 + 1, z0 + 1, w1 - 1, t1 - 1, H + 2)
    d.cornice(m, w0, z0, w1, t1, H + 2)
    d.gable_roof(m, w0, z0, w1, t1, H + 3, axis="x", gable=MARBLE)
    for x in (c - 6, c + 6):
        for z in range(z0 + 3, t1 - 1, 4):
            doric(m, x, z, F + 1, H + 1, lower=None); m.set(x, F + 2, z, o.pillar("pillar_column", AZURE)); m.set(x, F + 3, z, o.pillar("pillar_column", AZURE))
    gap(m, c - 2, c + 2, t1, t1, F + 1, 6)
    for y in range(F + 1, F + 8):
        for x in (c - 3, c + 3):
            m.set(x, y, t1, GOLD if y % 3 == 0 else QUARTZ)
    for x in (c - 8, c + 8):
        gap(m, x, x, t1, t1, F + 1, 3)
    for x in (c - 8, c - 4, c, c + 4, c + 8):                             # windows over the roof of the gallery? towards the court, above
        m.set(x, U + 2, t1, PANE); m.set(x, U + 3, t1, PANE); m.set(x, U + 4, t1, QUARTZ)
    for x in range(c - 4, c + 5):                                        # dais of two steps
        for z in range(z0 + 1, z0 + 6):
            e = abs(x - c) == 4 or z == z0 + 5
            f = "north" if z == z0 + 5 else "east" if x < c else "west"
            m.set(x, F + 1, z, slab("smooth_quartz") if e and abs(x - c) == 4 and z == z0 + 5 else stairs("smooth_quartz", f) if e else MARBLE if (x + z) % 2 else BLUE)
    for x in range(c - 2, c + 3):
        for y in range(F + 2, F + 9):
            r = math.hypot(x - c, max(0, y - F - 5))
            m.set(x, y, z0 + 1, GOLD if 1.7 < r <= 2.9 else MC + "purple_terracotta" if r <= 1.7 else None) if r <= 2.9 else None
    th = F + 2
    m.set(c, th, z0 + 2, stairs("waxed_cut_copper", "north")); m.set(c - 1, th, z0 + 2, GOLD); m.set(c + 1, th, z0 + 2, GOLD); m.set(c, th + 1, z0 + 1, MC + "purple_wool"); m.set(c, th + 2, z0 + 1, GOLD)
    for x in (c - 3, c + 3):
        tripod(m, x, th, z0 + 2)
        m.set(x + (1 if x > c else -1) * 2, F + 1, z0 + 1, MC + "chiseled_quartz_block"); m.set(x + (1 if x > c else -1) * 2, F + 2, z0 + 1, GOLD); m.set(x + (1 if x > c else -1) * 2, F + 3, z0 + 1, STATUE.format("south"))
    for z in range(z0 + 6, t1):
        for x in (c - 1, c, c + 1):
            put(m, x, F + 1, z, CARPET.format("blue" if x != c else "yellow"))
    for z in (z0 + 4, z0 + 8):
        light(m, c, H + 1, z + 1, 3)
        for x in (w0 + 2, w1 - 2):
            m.set(x, H + 1, z, d.lantern())
        for x, f in ((w0 + 1, "east"), (w1 - 1, "west")):
            m.set(x, F + 1, z + 2, URN); m.set(x, F + 5, z, MC + "blue_wall_banner[facing=%s]" % f)
    for z in range(z0 + 7, t1 - 1, 2):
        for x, f in ((c - 5, "west"), (c + 5, "east")):
            put(m, x, F + 1, z, stairs("dark_oak", f))
    # ---- ground floor of the wings: three rooms each, doors to the gallery
    def rooms(s, zs, Y, top):
        a, b, w = (x0 + 1, w0 - 1, w0) if s < 0 else (w1 + 1, x1 - 1, w1)
        for z in zs:
            for x in range(a, b + 1):
                for y in range(Y, top):
                    m.set(x, y, z, PLASTER)
        lo = [z0] + zs + [zf]
        for i in range(len(lo) - 1):                                     # dado, frieze
            for y, col in ((Y, BLACK), (Y + 1, (RED, BLUE, OCHRE)[(i + (s > 0)) % 3]), (top - 1, OCHRE if (i + (s > 0)) % 3 != 2 else BLUE)):
                for x in range(a - 1, b + 2):
                    for z in range(lo[i], lo[i + 1] + 1):
                        if m.get(x, y, z) == PLASTER and (x in (a - 1, b + 1) or z in (lo[i], lo[i + 1])):
                            m.set(x, y, z, col)
        return a, b, w, lo
    for s in (-1, 1):
        a, b, w, lo = rooms(s, [12, 23], F + 1, U)
        for z in (17, 29):
            gap(m, w, w, z, z, F + 1, 2); door(m, w, F + 1, z, "east" if s < 0 else "west")
        gap(m, w, w, 8, 8, F + 1, 2); door(m, w, F + 1, 8, "east" if s < 0 else "west")
        for z in (6, 17, 29):
            m.set((a + b) // 2, U - 1, z, d.lantern())
    # west: banquet room, armoury with treasury, kitchen
    a, b = x0 + 1, w0 - 1
    for x in range(a, b + 1):
        for z in range(z0 + 1, 12):
            m.set(x, F, z, MARBLE if x in (a, b) or z in (z0 + 1, 11) else pick([MARBLE, VEIN], x, 0, z))
    sun(m, (a + b) // 2, 6, F, 3)
    for x in range(a, b + 1):
        if x != b - 0:
            m.set(x, F + 1, z0 + 1, stairs("dark_oak", "north"))
        if x < b - 1:
            m.set(x, F + 1, 11, stairs("dark_oak", "south"))
    for z in range(z0 + 2, 11):
        m.set(a, F + 1, z, stairs("dark_oak", "west"))
    for x, z in ((a + 2, 4), (a + 2, 8), (b - 2, 4)):
        m.set(x, F + 1, z, d.fence("dark_oak")); m.set(x, F + 2, z, CARPET.format("white")); 
    m.set((a + b) // 2, F + 1, 6, MC + "chiseled_quartz_block"); m.set((a + b) // 2, F + 2, 6, URN)
    for i, z in enumerate(range(13, 23, 2)):
        m.set(a, F + 1, z, [CHEST.format("east"), GOLD, POT, CHEST.format("east"), MC + "raw_gold_block"][i]); m.set(a, F + 2, z, URN if i in (1, 4) else None) if i in (1, 4) else None
    for x in range(a + 2, b, 2):
        m.set(x, F + 1, 13, MC + "chiseled_quartz_block" if x % 4 else BARREL); m.set(x, F + 3, 13, o.panel("roundel", "south", mat=BRONZE2 if x % 4 else GOLD))
    m.set(b - 1, F + 1, 22, MC + "anvil[facing=east]"); m.set(b - 3, F + 1, 22, MC + "smithing_table"); m.set(b - 5, F + 1, 22, MC + "grindstone[face=floor,facing=north]")
    for x in range(a, a + 4):
        m.set(x, F + 1, 24, [MC + "furnace[facing=south,lit=false]", MC + "smoker[facing=south,lit=false]", BARREL, MC + "crafting_table"][x - a])
    m.set(a, F + 1, 26, MC + "water_cauldron[level=3]"); m.set(a, F + 1, 28, SACK); m.set(a, F + 1, 29, JAR); m.set(a, F + 1, 30, BARREL)
    for x in (a + 3, a + 4, a + 5):
        m.set(x, F + 1, 28, MC + "dark_oak_slab[type=top,waterlogged=false]"); put(m, x, F + 2, 28, [MC + "cake[bites=0]", POT, MC + "candle[candles=3,lit=true,waterlogged=false]"][x - a - 3])
    # east: library with the map of the world, bath, guard room
    a, b = w1 + 1, x1 - 1
    for z in range(z0 + 1, 12):
        if z % 4 != 1:
            for y in (F + 1, F + 2, F + 3):
                m.set(b, y, z, MC + "bookshelf")
    for x in range(a + 1, b):
        if x % 4 != 1:
            for y in (F + 1, F + 2, F + 3):
                m.set(x, y, z0 + 1, MC + "bookshelf")
    for x in range(a + 3, a + 7):
        for z in (6, 7):
            m.set(x, F + 1, z, MC + "dark_oak_slab[type=top,waterlogged=false]"); put(m, x, F + 2, z, CARPET.format(("green", "light_blue", "blue", "green", "yellow")[(x * 3 + z) % 5]))
    m.set(a + 2, F + 1, 6, stairs("dark_oak", "west")); m.set(a + 7, F + 1, 7, stairs("dark_oak", "east")); m.set(a + 1, F + 1, 10, MC + "lectern[facing=north,has_book=false,powered=false]"); m.set(b - 1, F + 1, 11, MC + "cartography_table")
    for x in range(a + 3, b):
        for z in range(14, 21):
            e = x in (a + 3, b - 1) or z in (14, 20)
            m.set(x, F, z, QUARTZ if e else WATER); m.set(x, 0, z, AZURE if not e else STONE)
    m.set(b, F + 1, 22, URN); m.set(b, F + 1, 13, POT); m.set(a, F + 1, 21, stairs("smooth_quartz", "west")); m.set(a + 1, F + 1, 13, MC + "chiseled_quartz_block"); m.set(a + 1, F + 2, 13, STATUE.format("south"))
    for i, z in enumerate((24, 26, 28)):
        bed(m, b, F + 1, z, "north" if False else "east", "blue") if False else None
        m.set(b, F + 1, z, f"{MC}blue_bed[facing=east,occupied=false,part=head]"); m.set(b - 1, F + 1, z, f"{MC}blue_bed[facing=east,occupied=false,part=foot]")
    m.set(a + 1, F + 1, 24, BARREL); m.set(a + 2, F + 1, 24, MC + "fletching_table"); m.set(a + 3, F + 1, 24, CHEST.format("south")); m.set(a + 4, F + 3, 24, o.panel("roundel", "south", mat=BRONZE2))
    # stairs to the upper floor, in the southern room of both wings along its front wall, two wide
    for s in (-1, 1):
        a, b = (x0 + 1, w0 - 1) if s < 0 else (w1 + 1, x1 - 1)
        near, far = (b, a) if s < 0 else (a, b)                          # climbs away from the court
        step = -1 if s < 0 else 1
        for k in range(7):
            x = near + step * (2 + k)
            for z in (zf - 1, zf - 2):
                m.set(x, F + 1 + k, z, stairs("stone_brick", "west" if step < 0 else "east"))
                for y in range(F + 1, F + 1 + k):
                    m.set(x, y, z, STONE)
                for y in range(F + 2 + k, U + 4):
                    if y <= U + 1 or k > 3:
                        m.set(x, y, z, None)
        for x in range(min(near, far), max(near, far) + 1):              # rail round the opening
            k = (x - near) * step - 2
            if 0 <= k <= 6 and k < 7:
                m.set(x, U, zf - 1, None) if k < 6 else None; m.set(x, U, zf - 2, None) if k < 6 else None
                if k < 6:
                    m.set(x, U + 1, zf - 3, d.fence("dark_oak", east=True, west=True) if False else MC + "dark_oak_fence[east=true,north=false,south=false,waterlogged=false,west=true]")
        x = near + step * 1
        for z in (zf - 1, zf - 2):
            m.set(x, U + 1, z, MC + "dark_oak_fence[east=false,north=true,south=true,waterlogged=false,west=false]")
    # ---- upper floor: rooms of the king (west) and of the queen (east), doors to the gallery
    for s in (-1, 1):
        a, b, w, lo = rooms(s, [12, 25], U + 1, E)
        for z in (17, 22):
            gap(m, w, w, z, z, U + 1, 2) if z == 17 else None
            door(m, w, U + 1, z, "east" if s < 0 else "west") if z == 17 else None
        gap(m, w, w, 29, 29, U + 1, 2); door(m, w, U + 1, 29, "east" if s < 0 else "west")
        gap(m, a + 5, a + 5, 12, 12, U + 1, 2); door(m, a + 5, U + 1, 12, "south")
        for z in (6, 18, 29):
            m.set((a + b) // 2, E - 1, z, d.lantern())
        col = "purple" if s < 0 else "blue"
        mx = (a + b) // 2
        for x in (mx - 1, mx, mx + 1):                                   # state bed on a step, under a canopy
            for z in (z0 + 1, z0 + 2, z0 + 3):
                m.set(x, U + 1, z, MARBLE if False else None)
        for x in (mx, mx + 1):
            m.set(x, U + 1, z0 + 1, f"{MC}{col}_bed[facing=north,occupied=false,part=head]"); m.set(x, U + 1, z0 + 2, f"{MC}{col}_bed[facing=north,occupied=false,part=foot]")
        for x in (mx - 1, mx + 2):
            for y in range(U + 1, U + 4):
                m.set(x, y, z0 + 3, d.fence("dark_oak"))
            m.set(x, U + 1, z0 + 1, MC + "chiseled_quartz_block"); m.set(x, U + 2, z0 + 1, MC + "candle[candles=3,lit=true,waterlogged=false]")
        for x in range(mx - 1, mx + 3):
            for z in range(z0 + 1, z0 + 4):
                m.set(x, U + 4, z, MC + col + "_wool")
        for x in range(a + 2, b - 1):
            for z in range(z0 + 5, 11):
                put(m, x, U + 1, z, CARPET.format("yellow" if x in (a + 2, b - 2) or z in (z0 + 5, 10) else "red" if s < 0 else "light_blue"))
        m.set(a, U + 1, 5, CHEST.format("east")); m.set(a, U + 1, 7, POT); m.set(b, U + 1, 5, URN); m.set(b, U + 1, 8, MC + "bookshelf"); m.set(b, U + 2, 8, MC + "potted_blue_orchid")
        # sitting room: table, couches, loom or game board
        for x in (mx - 1, mx, mx + 1):
            m.set(x, U + 1, 18, MC + "dark_oak_slab[type=top,waterlogged=false]"); m.set(x, U + 1, 16, stairs("dark_oak", "north")); m.set(x, U + 1, 20, stairs("dark_oak", "south"))
        m.set(mx, U + 2, 18, MC + "candle[candles=4,lit=true,waterlogged=false]"); m.set(mx + 1, U + 2, 18, URN)
        far = a if s < 0 else b
        m.set(far, U + 1, 14, MC + "bookshelf"); m.set(far, U + 1, 15, MC + "bookshelf"); m.set(far, U + 1, 22, MC + ("loom[facing=west]" if s > 0 else "lectern[facing=east,has_book=false,powered=false]")); m.set(far, U + 1, 23, BARREL)
        m.set(far, U + 1, 27, URN); m.set(far, U + 1, 29, CHEST.format("east" if s < 0 else "west")); m.set(far, U + 1, 30, POT)
    for x in (x0 + 2, x1 - 2):                                           # from the head of the stairs out onto the front gallery
        gap(m, x, x, zf, zf, U + 1, 2); door(m, x, U + 1, zf, "south")
    # roofs of the wings and of the front
    for a0, a1 in ((x0, w0), (w1, x1)):
        o.hipped(m, a0, z0, a1, z1, E + 1)
        d.cornice(m, a0, z0, a1, z1, E)
    for s in (-1, 1):                                                    # front building between wing and gate
        a, b = (w0 + 1, c - 8) if s < 0 else (c + 8, w1 - 1)
        for x in range(a, b + 1):
            m.set(x, E, z1 + 1, stairs("quartz", "north", "top"))
            for z in range(zf, z1 + 2):
                k = min(z - zf + 1, z1 + 1 - z)
                put(m, x, E + 1 + k // 2, z, o.shingle("south" if z <= (zf + z1) // 2 else "north", kind="shingle_flat" if k % 2 else "shingle_flat_lower")) if False else None
        o.gable(m, a, zf, b, z1, E + 1, axis="x", overhang=0, fill=MARBLE)
    m.set(c, 0, WZ - 1, MARBLE)
    return m, (c, 1, WZ - 1)


# ------------------------------------------------------------------ harbour and wonder

def neoria():
    """Ship sheds of the war harbour: two warships drawn up under long roofs on columns, timber, ropes, rams, an anchor."""
    WX, WZ = 29, 43
    m = Model(WX, 24, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, STONE)
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, pick(FLAGS, x, 0, z))
    rows = (1, c, WX - 2)
    for x in rows:                                                       # three rows of columns
        for z in range(2, WZ - 3, 5):
            for y in range(1, 11):
                m.set(x, y, z, MC + "quartz_pillar[axis=y]" if 1 < y < 10 else QUARTZ)
        for z in range(1, WZ - 3):
            m.set(x, 11, z, QUARTZ); m.set(x, 12, z, BLUE if z % 3 == 0 else MARBLE)
    for x in range(1, WX - 1):                                           # back wall
        for y in range(1, 13):
            m.set(x, y, 1, STONE if y < 3 else BLUE if y == 3 else QUARTZ if y >= 11 else pick(LIME, x, y, 1))
    for a, b in ((1, c), (c, WX - 2)):
        o.gable(m, a, 1, b, WZ - 4, 13, axis="z", overhang=0, fill=None, marble=True)
        for x in range(a, b + 1):
            m.set(x, 12, WZ - 4, QUARTZ); m.set(x, 11, WZ - 4, BLUE if x % 3 == 0 else MARBLE)
        mid = (a + b) // 2 + (1 if a == 1 else 0) * 0
        for z in range(3, WZ - 2):                                       # slip with its keel blocks, sloping down to the front
            for x in range(mid - 2, mid + 3):
                m.set(x, 0, z, MC + "stripped_spruce_log[axis=x]" if z % 3 == 0 else MC + "gravel")
            if z % 4 == 0:
                for dx in (-1, 1):
                    m.set(mid + dx, 1, z, MC + "spruce_log[axis=y]")
        trireme(m, mid, 5, 3, n=32, bow=1, mast=False)
        for z in range(8, 34, 5):                                        # props
            for s_ in (-1, 1):
                for y in (1, 2):
                    m.set(mid + 3 * s_, y, z, MC + "stripped_spruce_log[axis=y]")
        for z in (10, 20, 30):
            m.set(mid - 4, 10, z, d.lantern())
    for i, z in enumerate(range(4, 38, 3)):
        g = [BARREL, MC + "stripped_spruce_log[axis=z]", SACK, MC + "white_wool", MC + "chain[axis=y,waterlogged=false]" if False else POT, CHEST.format("east"), BRONZE2][i % 7]
        put(m, 2, 1, z, g); put(m, WX - 3, 1, z + 1, [MC + "oak_planks", BARREL, MC + "smithing_table", MC + "anvil[facing=north]", MC + "blue_wool"][i % 5])
        if "log" in g:
            put(m, 2, 2, z, g)
    for x in (c - 1, c + 1):
        put(m, x, 1, 5, MC + "crafting_table"); put(m, x, 1, 7, BARREL)
    herm(m, c, 1, WZ - 2); m.set(c - 1, 1, WZ - 2, None)
    return m, (c, 1, WZ - 1)


def harbour():
    """The harbour before the Colossus: a basin between two moles, quays with stores and columns, warships and a merchantman at
    anchor, two fires at the mouth. The ground lies four blocks above its bed."""
    WX, WZ, G = 91, 79, 5
    m = Model(WX, 34, WZ)
    c = WX // 2
    bx0, bx1, bz0, bz1 = 13, WX - 14, 9, WZ - 7                          # water
    for x in range(WX):
        for z in range(WZ):
            r = 9                                                       # rounded corners
            q = max(0, max(bx0 + r - x, x - bx1 + r)), max(0, max(bz0 + r - z, z - bz1 + r))
            wet = bx0 <= x <= bx1 and bz0 <= z <= bz1 and math.hypot(*q) <= r + 0.3
            if wet:
                m.set(x, 0, z, MC + "gravel" if (x * 7 + z * 3) % 5 else MC + "sand")
                for y in range(1, G):
                    m.set(x, y, z, WATER)
            else:
                e = min(x, z, WX - 1 - x, WZ - 1 - z)
                near = any(bx0 <= x + dx <= bx1 and bz0 <= z + dz <= bz1 and math.hypot(max(0, max(bx0 + r - x - dx, x + dx - bx1 + r)), max(0, max(bz0 + r - z - dz, z + dz - bz1 + r))) <= r + 0.3
                           for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)))
                if near:
                    for y in range(0, G):
                        m.set(x, y, z, STONE if y < 3 else QUARTZ if y == G - 1 else pick(LIME, x, y, z))
                else:
                    m.set(x, G - 1, z, GRANITE if (x % 6 == 0 or z % 6 == 0) else pick(FLAGS, x, 0, z))
                m.quay = True
    y0 = G                                                              # feet
    def mooring(x, z):
        m.set(x, y0, z, MC + "polished_andesite"); m.set(x, y0 + 1, z, slab("polished_andesite"))
    for z in range(bz0 + 10, bz1 - 8, 9):
        mooring(bx0 - 1, z); mooring(bx1 + 1, z)
    for x in range(bx0 + 12, bx1 - 10, 9):
        mooring(x, bz0 - 1)
    # two moles from the south, with a fire tower at each end; the mouth lies between them
    for s in (-1, 1):
        for x in range(c + 9 * s if s > 0 else bx0, (bx1 if s > 0 else c - 9) + 1):
            for z in range(bz1 - 17, bz1 - 11):
                edge = z in (bz1 - 17, bz1 - 12) or x == c + 9 * s
                for y in range(0, G):
                    m.set(x, y, z, STONE if y < 3 else QUARTZ if edge and y == G - 1 else pick(LIME, x, y, z) if y < G - 1 else pick(FLAGS, x, 0, z))
        tx, tz = c + 12 * s, bz1 - 15
        for y in range(y0, y0 + 13):                                     # tower
            w = 2 if y < y0 + 9 else 1
            for x in range(-2, 3):
                for z in range(-2, 3):
                    if max(abs(x), abs(z)) <= w:
                        inside = max(abs(x), abs(z)) < w and y < y0 + 9
                        m.set(tx + x, y, tz + z, None if inside else (BLUE if y == y0 + 8 else QUARTZ if abs(x) == abs(z) == w or y in (y0, y0 + 7) else pick(LIME, x, y, z)))
        for x in range(-3, 4):
            for z in range(-3, 4):
                if max(abs(x), abs(z)) == 3 and False:
                    pass
                if max(abs(x), abs(z)) <= 2:
                    m.set(tx + x, y0 + 9, tz + z, QUARTZ if max(abs(x), abs(z)) == 2 else MARBLE)
        for y in range(y0 + 10, y0 + 13):
            for x in (-1, 0, 1):
                for z in (-1, 0, 1):
                    m.set(tx + x, y, tz + z, QUARTZ if y == y0 + 12 else (o.post("up", "plain", MARBLE) if abs(x) == abs(z) == 1 else None))
        m.set(tx, y0 + 10, tz, FIRE.replace("signal_fire=false", "signal_fire=true")); m.set(tx, y0 + 12, tz, GOLD); m.set(tx, y0 + 13, tz, STATUE.format("south"))
        for y in range(y0, y0 + 10):
            m.set(tx, y, tz - 1, f"{MC}ladder[facing=south,waterlogged=false]")
        m.set(tx, y0 + 9, tz, MARBLE); m.set(tx - s, y0, tz, None)
        for y in (y0, y0 + 1):
            m.set(tx + 2 * s, y, tz, None)
        m.set(tx + 2 * s, y0 + 2, tz, GOLD); m.set(tx, y0 + 5, tz + 2, PANE); m.set(tx, y0 + 10, tz - 1, None)
        # bridge from the quay is not needed: the mole starts at the quay
        for z in range(bz1 - 16, bz1 - 12, 3):
            for x in range(c + 20 * s, (bx1 if s > 0 else bx0), 8 * s):
                put(m, x, y0, z, o.post("up", "turned", MARBLE)); put(m, x, y0 + 1, z, d.lantern(False))
    # chain across the mouth
    for x in range(c - 8, c + 9):
        m.set(x, G - 1, bz1 - 14, MC + "chain[axis=x,waterlogged=true]")
    # jetties and ships
    for s, bow in ((-1, 1), (1, 1)):
        jx = c + 22 * s
        for z in range(bz0, bz0 + 24):
            for x in (jx, jx + 1):
                m.set(x, G - 1, z, MC + "spruce_planks")
                if z % 6 == 0:
                    for y in range(0, G - 1):
                        m.set(x, y, z, MC + "stripped_spruce_log[axis=y]")
            if z % 8 == 4:
                m.set(jx, G, z, d.fence("spruce")); m.set(jx, G + 1, z, d.lantern(False))
        trireme(m, jx - 6 * s + (1 if s < 0 else 0) * 0, bz0 + 3, G - 1, n=33, bow=bow)
    # merchantman in the middle: round and broad, a square sail, amphorae on deck
    zc, xc = bz0 + 34, c + 1
    hull = MC + "oak_planks"
    for i in range(-11, 12):
        w = 4 if abs(i) < 6 else 3 if abs(i) < 8 else 2 if abs(i) < 10 else 0
        for dz in range(-w, w + 1):
            e = abs(dz) == w or abs(i) == 11
            m.set(xc + i, G - 2, zc + dz, hull if w > 1 or dz == 0 else m.get(xc + i, G - 2, zc + dz)); m.set(xc + i, G - 1, zc + dz, hull)
            m.set(xc + i, G, zc + dz, (RED if e else MC + "spruce_planks"))
            m.set(xc + i, G + 1, zc + dz, MC + "dark_oak_planks" if e and abs(i) > 7 else MC + "spruce_slab[type=bottom,waterlogged=false]" if e else None)
    for i, z in ((0, 0),):
        for k in range(1, 15):
            m.set(xc, G + k, zc, MC + "stripped_spruce_log[axis=y]")
        for dz in range(-6, 7):
            m.set(xc + 1, G + 13, zc + dz, MC + "stripped_spruce_log[axis=z]")
            for k in range(5, 13):
                if abs(dz) < 6:
                    m.set(xc + 1, G + k, zc + dz, MC + ("orange_wool" if abs(dz) in (1, 4) else "white_wool"))
        m.set(xc, G + 15, zc, MC + "blue_wool")
    for i, (dx, dz) in enumerate(((-3, -2), (-3, 0), (-4, 1), (3, 2), (4, -1), (5, 0), (-6, 1), (6, 2), (3, -2))):
        m.set(xc + dx, G + 1, zc + dz, [URN, POT, BARREL, SACK, JAR][i % 5])
    for dz in (-1, 0, 1):                                                # cabin at the stern
        for dx in (-9, -8):
            m.set(xc + dx, G + 1, zc + dz, hull if dz else None); m.set(xc + dx, G + 2, zc + dz, MC + "dark_oak_slab[type=bottom,waterlogged=false]")
    m.set(xc - 11, G + 2, zc, hull); m.set(xc - 11, G + 3, zc, GOLD); m.set(xc + 11, G + 1, zc, hull); m.set(xc + 11, G + 2, zc, RED)
    # stores along the quays: open halls with columns, goods inside; columns with lamps, cranes
    for s in (-1, 1):
        a, b = (1, 7) if s < 0 else (WX - 8, WX - 2)
        for (z0, z1) in ((14, 30), (36, 52)):
            for x in range(a, b + 1):
                for z in range(z0, z1 + 1):
                    m.set(x, G - 1, z, MARBLE if (x + z) % 2 else VEIN)
            back = a if s < 0 else b
            front_ = b if s < 0 else a
            for z in range(z0, z1 + 1):
                for y in range(y0, y0 + 5):
                    m.set(back, y, z, STONE if y == y0 else BLUE if y == y0 + 1 else pick(LIME, back, y, z))
                    if z in (z0, z1):
                        for x in range(a, b + 1):
                            m.set(x, y, z, STONE if y == y0 else BLUE if y == y0 + 1 else pick(LIME, x, y, z)) if x != front_ else None
                m.set(front_, y0 + 5, z, QUARTZ); m.set(back, y0 + 5, z, QUARTZ)
                if (z - z0) % 4 == 0:
                    doric(m, front_, z, y0, y0 + 4)
            for x in range(a, b + 1):
                m.set(x, y0 + 5, z0, QUARTZ); m.set(x, y0 + 5, z1, QUARTZ)
            triglyphs(m, a, z0, b, z1, y0 + 6)
            o.gable(m, a, z0, b, z1, y0 + 8, axis="z", overhang=1, fill=MARBLE, marble=True)
            for x in range(a + 1, b):
                for z in range(z0 + 1, z1):
                    m.set(x, y0 + 6, z, WOOD if (x + z) % 3 else DARK)
            for i, z in enumerate(range(z0 + 1, z1)):
                x = back - s
                if z % 5 != 2:
                    m.set(x, y0, z, [BARREL, URN, SACK, POT, MC + "hay_block[axis=y]", JAR, BARREL][(i * 3 + z0) % 7])
                    if i % 3 == 0:
                        put(m, x, y0 + 1, z, [BARREL, SACK, MC + "white_wool"][(i // 3) % 3])
                if z % 8 == 4:
                    m.set((a + b) // 2, y0 + 5, z, d.lantern())
            m.set(back - s, y0, z0 + 8, CHEST.format("west" if s > 0 else "east")); m.set(back - s, y0 + 1, z0 + 8, None)
        crane = (bx0 - 3 if s < 0 else bx1 + 3, 33)                       # treadwheel crane
        for y in range(y0, y0 + 9):
            m.set(crane[0], y, crane[1], MC + "stripped_spruce_log[axis=y]")
        for k in range(0, 6):
            m.set(crane[0] - s * k, y0 + 9, crane[1], MC + "stripped_spruce_log[axis=x]")
        for y in range(y0 + 5, y0 + 9):
            m.set(crane[0] - s * 5, y, crane[1], MC + "chain[axis=y,waterlogged=false]")
        m.set(crane[0] - s * 5, y0 + 4, crane[1], BARREL); m.set(crane[0] + s, y0 + 9, crane[1], STONE); m.set(crane[0] + s, y0 + 8, crane[1], STONE)
        for z in (WZ - 4, 4):
            cypress(m, 4 if s < 0 else WX - 5, z, h=8) if False else None
    for x in range(8, WX - 7, 12):                                       # columns with lamps along the south quay
        for y in range(y0, y0 + 5):
            m.set(x, y, WZ - 3, o.pillar("pillar_base" if y == y0 else "pillar_capital" if y == y0 + 4 else "pillar_column", MARBLE))
        m.set(x, y0 + 5, WZ - 3, FIRE)
    return m, (c, G, WZ - 1)


def walls_():
    """The wall set of the Roman city (walls.py: same measures) in the dress of Rhodes: pale ashlar, a blue band, towers with tiled roofs."""
    import walls as w
    saved = {k: getattr(w, k) for k in ("face", "ashlar", "plinth", "STONE", "KEY", "QUOIN", "BANNER")}
    ash = lambda x, y, z: pick([MC + "smooth_sandstone", MC + "smooth_sandstone", MC + "smooth_quartz", MC + "cut_sandstone", MC + "smooth_sandstone"], x, y, z)

    def face(x, y, z, top=None):
        if y == 1:
            return STONE
        if y == top:
            return QUARTZ
        if y % 7 == 0:
            return BLUE if (x + z) % 3 else MARBLE
        return ash(x, y, z)
    w.face, w.ashlar, w.plinth = face, ash, lambda x, y, z: STONE
    w.KEY, w.QUOIN, w.BANNER = GOLD, QUARTZ, MC + "blue_wall_banner[facing={}]"
    done = {f"walls/{k}": f() for k, f in {"murus": w.murus, "turris": lambda: w.turris(False), "turris_angularis": lambda: w.turris(True),
                                              "turris_angularis_interna": lambda: w.turris(True, True), "porta": w.porta}.items()}
    for k, v in saved.items():
        setattr(w, k, v)
    for m, _ in done.values():
        for k, s in list(m.blocks.items()):
            for a, b in (("minecraft:mossy_stone_bricks", STONE), ("minecraft:cracked_stone_bricks", STONE), ("minecraft:red_bed", "minecraft:blue_bed"), ("minecraft:bricks", BLUE)):
                s = s.replace(a, b)
            m.blocks[k] = s
    return done


PIECES = {"capital/agora": agora, "capital/anaktoron": anaktoron, "capital/temple": temple, "capital/stoa": stoa, "capital/gymnasion": gymnasion,
          "capital/theatre": theatre, "capital/neoria": neoria, "capital/alsos": alsos, "wonder/colossus": colossus, "wonder/harbour": harbour}
PIECES.update({f"capital/{k}": (lambda k=k: corner(k)) for k in ("altar", "herm", "krene", "exedra", "olive")})

if __name__ == "__main__":
    import os
    from peoples_parts import write
    here = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/greece"))
    for sub in ("walls", "capital", "wonder"):
        os.makedirs(os.path.join(here, sub), exist_ok=True)
    want = sys.argv[1:]
    todo = {k: f for k, f in PIECES.items() if not want or any(q in k for q in want)}
    write({k: f for k, f in todo.items() if not k.startswith("wonder/")}, "greece")
    for k, f in todo.items():
        if k.startswith("wonder/"):
            m, off = f()
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print("wrote greece/" + k, f"{m.sx}x{m.sy}x{m.sz}")
    if not want or "walls" in want:
        from gen_roma import clear_doors
        for k, (m, off) in walls_().items():
            clear_doors(m)
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print("wrote greece/" + k, f"{m.sx}x{m.sy}x{m.sz}")
