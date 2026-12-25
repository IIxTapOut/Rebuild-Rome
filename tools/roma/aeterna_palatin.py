"""The Palatine and the gardens: the player's ground on the hill, the park of Maecenas. See aeterna.py."""
from aeterna import *

HEDGE = MC + "azalea_leaves[distance=1,persistent=true,waterlogged=false]"


def area_domus():
    """Ground for the player's own house on the Palatine, before anything stands on it: a low wall with a gate, meadow, pegs and lines of the
    surveyors, stones and timber ready."""
    W, D = 61, 45
    m = new(W, 8, D)
    c = 30
    for x in range(W):
        for z in range(D):
            e = min(x, W - 1 - x, z, D - 1 - z)
            m.set(x, 0, z, STONE if e == 0 else TRAVERTINE if abs(x - c) < 3 and z > 24 else GRASS)
            if e == 0 and not (z == D - 1 and abs(x - c) < 3):
                t = x if z in (0, D - 1) else z
                m.set(x, 1, z, STONE); m.set(x, 2, z, MARBLE if t % 6 == 0 else slab("smooth_quartz"))
                if t % 6 == 0:
                    m.set(x, 3, z, slab("smooth_quartz"))
            elif m.get(x, 0, z) == GRASS and (x * 7 + z * 13) % 17 == 0:
                m.set(x, 1, z, MC + ["poppy", "oxeye_daisy", "short_grass", "dandelion", "short_grass"][(x + z) % 5])
    for s in (-1, 1):
        x = c + 3 * s
        for y in range(1, 5):
            m.set(x, y, D - 1, MARBLE if y in (1, 4) else PILLAR)
        m.set(x, 5, D - 1, URN)
        lamp(m, c + 4 * s, 1, D - 3, 3)
    for x, z in ((10, 8), (50, 8), (10, 36), (50, 36), (20, 8), (40, 8), (20, 36), (40, 36)):      # pegs of the surveyors
        m.set(x, 1, z, d.fence("oak")); m.set(x, 2, z, MC + "red_wool")
    m.set(c, 1, 23, CHISEL); m.set(c, 2, 23, MC + "lectern[facing=south,has_book=false,powered=false]")
    for x in range(44, 49):
        m.set(x, 1, 30, MC + "spruce_log[axis=x]"); m.set(x, 1, 31, MC + "spruce_log[axis=x]")
        if x < 48:
            m.set(x, 2, 30, MC + "spruce_log[axis=x]")
    for x, z in ((12, 30), (13, 30), (14, 30), (12, 31), (13, 31)):
        m.set(x, 1, z, MARBLE)
    m.set(12, 2, 30, MARBLE); m.set(13, 2, 30, BRICK); m.set(15, 1, 31, BRICK); m.set(16, 1, 31, BRICK)
    for x, z in ((4, 5), (56, 6), (5, 40), (55, 40)):
        olive(m, x, z)
    return m, (c, 1, D - 1)


def olive(m, x, z):
    from squares import olive_tree
    olive_tree(m, x, z)


def horti_maecenatis():
    """Park on the Esquiline: a long canal with statues between rows of cypresses, clipped hedges, two pergolas, a round pavilion on an island, the
    reading room of the poets with its apse at the upper end, plane trees and benches."""
    W, D = 73, 74
    m = new(W, 30, D)
    c = 36
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    way = set()
    for x in range(W):
        for z in range(D):
            on = min(x, W - 1 - x) < 2 or z > D - 4 or z < 2 or 7 <= abs(x - c) <= 9 or (abs(z - 40) <= 1) or 25 <= abs(x - c) <= 26 and z > 12 or abs(z - 22) <= 1 or abs(z - 58) <= 1
            if on:
                m.set(x, 0, z, TRAVERTINE if (x * 3 + z * 5) % 7 else MC + "gravel"); way.add((x, z))
    # canal
    for x in range(c - 5, c + 6):
        for z in range(24, 70):
            rim = x in (c - 5, c + 5) or z in (24, 69)
            m.set(x, 0, z, MARBLE if rim else MC + "prismarine_bricks" if (x + z) % 3 else MC + "dark_prismarine")
            m.set(x, 1, z, MARBLE if rim else WATER)
    for z in range(26, 69, 6):
        for s in (-1, 1):
            m.set(c + 5 * s, 2, z, CHISEL); m.set(c + 5 * s, 3, z, STATUE.format("east" if s < 0 else "west"))
            m.set(c + 5 * s, 2, z + 3, URN) if z + 3 < 69 else None
    # island with a round pavilion
    iz = 47
    disc(m, c, iz, 8.4, 0, MARBLE)
    for x in range(c - 9, c + 10):
        for z in range(iz - 9, iz + 10):
            q = math.hypot(x - c, z - iz)
            if q <= 8.5:
                rim = q > 7.5
                m.set(x, 1, z, MARBLE if rim or q < 4.6 else WATER); m.set(x, 2, z, None); m.set(x, 3, z, None)
                if not rim and q >= 4.6:
                    m.set(x, 0, z, MC + "prismarine_bricks")
    for x in range(c - 8, c + 9):
        if abs(x - c) >= 4:
            m.set(x, 1, iz, MARBLE); m.set(x, 1, iz - 1, MARBLE); m.set(x, 1, iz + 1, MARBLE)
    for s in (-1, 1):
        for z in (iz - 1, iz, iz + 1):
            m.set(c + 9 * s, 1, z, slab("smooth_quartz"))
    for i in range(10):
        a = 2 * math.pi * (i + 0.5) / 10
        o.shaft(m, int(round(c + 4 * math.cos(a))), 0 + int(round(iz + 4 * math.sin(a))), 2, 7, PORPHYRY if i % 2 else QUARTZ, GOLD, "blockpillar")
    disc(m, c, iz, 4.6, 8, MARBLE)
    for k in range(5):
        disc(m, c, iz, 4.4 - k, 9 + k, PATINA)
    disc(m, c, iz, 2.6, 8, lambda x, y, z: None); m.set(c, 13, iz, GOLD); m.set(c, 14, iz, o.post("up", "pinched", GOLD))
    m.set(c, 2, iz, CHISEL); m.set(c, 3, iz, GOLD); m.set(c, 4, iz, STATUE.format("south"))
    # cypress avenues
    for z in range(26, 70, 5):
        for s in (-1, 1):
            if abs(z - 40) > 2 and abs(z - 58) > 2 and abs(z - iz) > 1:
                cypress(m, c + 11 * s, z, 7 + z % 3)
    # beds with clipped hedges on both sides
    for s in (-1, 1):
        for z0, z1 in ((25, 37), (43, 55), (61, 69)):
            x0, x1 = (c - 23, c - 14) if s < 0 else (c + 14, c + 23)
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    e = min(x - x0, x1 - x, z - z0, z1 - z)
                    mid = abs(x - (x0 + x1) / 2) < 1 or abs(z - (z0 + z1) // 2) < 1
                    if e == 0 and not mid:
                        m.set(x, 1, z, HEDGE)
                    elif mid and e < 3:
                        m.set(x, 0, z, TRAVERTINE)
                    elif e >= 1:
                        m.set(x, 1, z, MC + ["poppy", "white_tulip", "allium", "red_tulip", "cornflower", "oxeye_daisy", "pink_tulip"][(x * 2 + z + (z0 // 7)) % 7]) if (x + z) % 2 and not mid else None
            xm, zm = (x0 + x1) // 2, (z0 + z1) // 2
            for dx in (0, 1):
                m.set(xm + dx, 0, zm, MARBLE)
            m.set(xm, 1, zm, CHISEL); m.set(xm, 2, zm, URN); m.set(xm + 1, 1, zm, CHISEL); m.set(xm + 1, 2, zm, URN)
        # outer strip: planes, benches
        for z in (17, 30, 48, 66):
            plane_tree(m, c + 31 * s, z, 5, 3)
        for z in (24, 36, 54, 62):
            bench(m, [(c + 28 * s, z), (c + 28 * s, z + 1)], "west" if s > 0 else "east")
        for z in (22, 40, 58):
            lamp(m, c + 24 * s, 1, z + 2, 3); lamp(m, c + 13 * s, 1, z + 2, 3)
    # pergolas with vines before the reading room
    for s in (-1, 1):
        x0, x1 = (c - 31, c - 14) if s < 0 else (c + 14, c + 31)
        for x in range(x0, x1 + 1):
            for z in range(8, 13):
                m.set(x, 0, z, MARBLE if (x + z) % 2 else VELLUM)
                if z in (8, 12):
                    if (x - x0) % 4 == 0 or x == x1:
                        o.shaft(m, x, z, 1, 4, QUARTZ, QUARTZ)
                    m.set(x, 5, z, MC + "stripped_spruce_log[axis=x]")
                elif (x - x0) % 2 == 0:
                    m.set(x, 5, z, MC + "stripped_spruce_log[axis=z]")
                if (x * 3 + z) % 4:
                    m.set(x, 6, z, LEAF)
        for x in range(x0 + 2, x1, 5):
            m.set(x, 4, 10, d.lantern()) if (x - x0) % 2 == 0 else None
            bench(m, [(x, 9)], "south")
    # reading room: hall with stepped apse in the north, painted garden walls
    X0, X1, Z0, Z1, H = c - 9, c + 9, 9, 19, 10
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            m.set(x, 0, z, PORPHYRY if (x + z) % 4 == 0 else MARBLE if (x + z) % 2 else GIALLO)
            m.set(x, H, z, RED)
            put(m, x, H - 1, z, o.panel("coffer", "north", "top", False, GOLD if (x + z) % 3 == 0 else QUARTZ))
    for y in range(1, H + 1):
        m.walls(X0, y, Z0, X1, y, Z1, STONE if y == 1 else RED if y == 2 else MARBLE if y in (7, H) else MC + "green_terracotta" if y in (3, 4, 5, 6) else PLASTER)
    for x in range(X0, X1 + 1, 6):
        for z in (Z0, Z1):
            for y in range(1, H + 1):
                m.set(x, y, z, PILLAR if 1 < y < H else CHISEL)
    for x in range(c - 8, c + 9):
        for z in range(1, Z0 + 1):
            q = math.hypot(x - c, z - Z0)
            if q > 7.6:
                continue
            for y in range(1, 9):
                if q > 6.6:
                    m.set(x, y, z, STONE if y == 1 else RED if y == 2 else PLASTER if y < 8 else MARBLE)
                else:
                    m.set(x, y, z, None)
            for y in range(0, 8):
                e = math.sqrt(q * q + y * y)
                if 6.6 < e <= 7.6:
                    m.set(x, 8 + y, z, MC + "terracotta" if y else MARBLE)
                elif e <= 6.6 and z >= Z0 - 1 and 8 + y < H:
                    m.set(x, 8 + y, z, None)
            if q <= 6.6:
                k = int(q)
                m.set(x, 0, z, MARBLE)
                if k >= 3:
                    m.fill(x, 1, z, x, k - 2, z, QUARTZ); m.set(x, k - 2, z, MARBLE if k % 2 else PORPHYRY)
    for x in range(c - 5, c + 6):
        for y in range(1, 9):
            m.set(x, y, Z0, None if y < 8 else MARBLE)
    glow(m, c - 6, 4, Z0 + 3, c + 6, 7, Z1 - 3, 6); glow(m, c, 6, 6, c, 6, 6)
    for x in range(c - 2, c + 3):
        for y in range(1, 6):
            m.set(x, y, Z1, None)
    for s in (-1, 1):
        m.set(c + 3 * s, 6, Z1, GOLD); d.brazier(m, c + 7 * s, 1, Z1 - 2)
        for z in (12, 16):
            m.set(c + 8 * s, 1, z, CHISEL); m.set(c + 8 * s, 2, z, STATUE.format("east" if s < 0 else "west"))
        for y in (4, 5, 6):
            m.set(c + 6 * s, y, Z1, PANE)
        pedestal(m, c + 4 * s, 1, Z1 + 1, "south")
        bench(m, [(c + 5 * s, 14), (c + 5 * s, 15)], "west" if s > 0 else "east")
    for x in range(c - 2, c + 3):
        m.set(x, 6, Z1, GOLD)
    m.set(c, 1, Z0 + 3, MC + "lectern[facing=south,has_book=false,powered=false]"); chandelier(m, c, H, 14, 2)
    o.gable(m, X0, Z0, X1, Z1, H + 1, axis="z", overhang=1, fill=MARBLE, marble=True)
    pediment(m, X0, X1, Z1, H + 1, 1, MC + "green_terracotta")
    spot(m, VIEW, c, 1, 21, "south"); spot(m, TALK, c - 8, 1, 44, "east"); spot(m, TALK, c - 7, 1, 44, "west")
    for x in (c - 3, c + 3):
        lamp(m, x, 1, D - 1, 3)
    for s in (-1, 1):
        for x in range(c + 12 * s, c + 35 * s, s):                        # hedge along the street with gaps for the walks
            if abs(abs(x - c) - 25.5) > 2:
                m.set(x, 1, D - 4, HEDGE); m.set(x, 0, D - 4, GRASS)
    return m, (c, 1, D - 1)
