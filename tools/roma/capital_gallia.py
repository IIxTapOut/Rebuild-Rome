"""Bibracte, capital of the Gauls (docs/systeme/hauptstaedte.md): the square round the great oak, the hall of the king behind its
gate towers, market hall, house of the druids, hall of the warriors, orchards and little squares, the murus Gallicus, and in
the country the wonder: the ring of the giants with its avenue of standing stones and the passage grave.

    python3 tools/roma/capital_gallia.py [part of a name ...]

Front = south (+z), anchor = front centre on the ground. Squares carry spots for the townspeople, see squares.py.
"""
import math, sys
from peoples_gallia import *
from squares import new, spot, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK, toward

GOLD = "rebuildrome:gilded_stone"
STATUE = SU + "statue[facing={},powered=false,waterlogged=false]"
WATER = MC + "water[level=0]"
SMOKE = MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]"
MOOR = [MC + "stone", MC + "andesite", MC + "stone", MC + "tuff", MC + "stone", MC + "mossy_cobblestone", MC + "andesite", MC + "cobblestone"]
TURF = [GRASS, GRASS, GRASS, GRASS, GRASS, MC + "moss_block", GRASS, GRASS, GRASS]
MOSS = MC + "moss_carpet"
LEAF = MC + LEAVES


def way(x, z):
    return mix(PAVED, x, 0, z)


def light(m, x, y, z, n=1):
    for k in range(n):
        m.set(x, y - k, z, MC + "chain[axis=y,waterlogged=false]")
    m.set(x, y - n, z, d.lantern())


def great_oak(m, x, z, h, r, lean=0):
    """Old oak: trunk of a cross of five, roots, boughs that carry three crowns."""
    for y in range(1, h + 1):
        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            if y < h - 1 or (dx, dz) == (0, 0):
                m.set(x + dx, y, z + dz, MC + "oak_wood[axis=y]")
    for dx, dz in ((2, 0), (-2, 0), (0, 2), (0, -2), (1, 1), (-1, -1), (1, -1), (-1, 1)):
        m.set(x + dx, 1, z + dz, MC + "oak_wood[axis=y]")
        if abs(dx) == 1:
            m.set(x + dx, 2, z + dz, MC + "oak_wood[axis=y]")
    for i in range(5):
        a = i * 2 * math.pi / 5 + 0.4
        for k in range(1, r - 1):
            bx, bz, by = x + int(round(math.cos(a) * k)), z + int(round(math.sin(a) * k)), h - 3 + k // 2 + (i % 2)
            m.set(bx, by, bz, MC + "oak_wood[axis=%s]" % ("x" if abs(math.cos(a)) > abs(math.sin(a)) else "z"))
        tip = (x + math.cos(a) * (r - 2), h - 1 + i % 2, z + math.sin(a) * (r - 2))
        clump(m, *tip, r * 0.55, 2.4)
    clump(m, x, h + 2, z, r * 0.75, 3.2)


def clump(m, cx, cy, cz, r, ry):
    for bx in range(int(cx - r) - 1, int(cx + r) + 2):
        for bz in range(int(cz - r) - 1, int(cz + r) + 2):
            for by in range(int(cy - ry) - 1, int(cy + ry) + 2):
                q = ((bx - cx) / r) ** 2 + ((bz - cz) / r) ** 2 + ((by - cy) / ry) ** 2
                if q <= 1 and not (q > 0.75 and (bx * 7 + by * 5 + bz * 3) % 4 == 0):
                    put(m, bx, by, bz, LEAF)


def carved(m, x, z, h=4, colour=RED):
    """Carved post: painted trunk with a face looking south."""
    for y in range(1, h + 1):
        m.set(x, y, z, SPOST if y % 3 else colour)
    m.set(x, h, z, MC + "carved_pumpkin[facing=south]" if False else MC + "chiseled_stone_bricks"); m.set(x, h + 1, z, sl(OA))


def stall(m, x0, z0, x1, z1, goods, cols):
    """Market stall on four posts under a little reed roof, checked cloth in front."""
    for x in (x0, x1):
        for z in (z0, z1):
            for y in (1, 2, 3):
                m.set(x, y, z, POST)
    ring_beam(m, x0, z0, x1, z1, 4, BEAM)
    reed(m, x0, z0, x1, z1, 4, over=1, hips=1, axis="x" if x1 - x0 >= z1 - z0 else "z")
    for i, x in enumerate(range(x0 + 1, x1)):
        m.set(x, 1, z1, OA + "_planks"); put(m, x, 2, z1, goods[i % len(goods)]); put(m, x, 3, z1, None)
        put(m, x, 1, z0, goods[(i + 1) % len(goods)] if "carpet" not in goods[(i + 1) % len(goods)] else barrel())


# ------------------------------------------------------------------ squares

def agora():
    """The square of the free men: the great oak with its ring of benches, stalls, a fire with a boar on the spit, carved posts,
    the stone from which the king speaks."""
    n = 37
    m = new(n, 24, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, MC + "podzol[snowy=false]" if q < 4.2 else way(x, z) if q < 7 or abs(x - c) < 2 or abs(z - c) < 2 or max(abs(x - c), abs(z - c)) > c - 2 else mix(YARD, x, 0, z))
    great_oak(m, c, c, 10, 8)
    for x in range(c - 6, c + 7):
        for z in range(c - 6, c + 7):
            q = math.hypot(x - c, z - c)
            if 5.0 < q <= 6.0 and min(abs(x - c), abs(z - c)) > 1:
                look = ("east" if x > c else "west") if abs(x - c) > abs(z - c) else ("south" if z > c else "north")
                m.set(x, 1, z, st(MC + "cobblestone", OPP[look])); spot(m, SIT, x, 1, z, look) if (x + z) % 2 else None
    for dx, dz in ((3, 3), (-3, 3), (3, -3), (-3, -3)):
        carved(m, c + dx, c + dz, 4, RED if dx > 0 else OCHRE)
    m.set(c, 1, c + 4, MC + "water_cauldron[level=3]"); m.set(c - 1, 1, c + 4, MC + "mossy_cobblestone"); m.set(c + 1, 1, c + 4, MC + "mossy_cobblestone"); m.set(c - 1, 2, c + 4, MC + "candle[candles=3,lit=true,waterlogged=false]"); m.set(c + 1, 2, c + 4, MC + "candle[candles=3,lit=true,waterlogged=false]")
    spot(m, PRAY, c, 1, c + 6, "north")
    # fire with the spit
    fx, fz = c + 11, c + 9
    for dx in range(-2, 3):
        for dz in range(-1, 2):
            m.set(fx + dx, 0, fz + dz, MC + "cobblestone")
            if abs(dx) == 2 or dz:
                m.set(fx + dx, 1, fz + dz, sl(MC + "cobblestone"))
    for dx in (-1, 0, 1):
        m.set(fx + dx, 1, fz, campfire())
    for dx in (-3, 3):
        for y in (1, 2, 3):
            m.set(fx + dx, y, fz, fence(OA))
    for dx in range(-3, 4):
        m.set(fx + dx, 3, fz, BEAM + "[axis=x]" if abs(dx) > 1 else MC + "brown_terracotta")
    m.set(fx - 2, 3, fz, MC + "piglin_wall_head[facing=west,powered=false]") if False else None
    for dx in (-3, 0, 3):
        m.set(fx + dx, 1, fz + 3, log("oak", "x")); m.set(fx + dx + 1, 1, fz + 3, log("oak", "x")); spot(m, TALK, fx + dx, 1, fz + 4, "north")
    m.set(fx + 4, 1, fz - 2, barrel()); m.set(fx + 4, 1, fz - 3, barrel()); m.set(fx + 4, 2, fz - 2, barrel("west"))
    # stalls in the other corners
    for i, (x, z) in enumerate(((4, 4), (n - 10, 4), (4, n - 9), (4, 11))):
        goods = [[pot(), MC + "melon", SU + "sack[open=false]"], [MC + "green_carpet", MC + "yellow_carpet", MC + "orange_carpet"], [MC + "honeycomb_block", pot(), barrel()], [MC + "iron_block", MC + "raw_iron_block", pot()]][i]
        stall(m, x, z, x + 5, z + 3, goods, None)
        spot(m, SELL, x + 2, 1, z + 2, "south"); spot(m, BUY, x + 2, 1, z + 5, "north"); spot(m, BUY, x + 4, 1, z + 5, "north") if i % 2 else None
    # the king's stone with the boar standards
    for x in range(c - 3, c + 4):
        for z in range(1, 5):
            m.set(x, 1, z, mix(MOOR, x, 1, z) if z < 4 else st(MC + "cobblestone", "north") if abs(x - c) < 3 else sl(MC + "cobblestone"))
    m.set(c, 2, 1, MC + "stone"); m.set(c, 3, 1, MC + "stone"); m.set(c, 4, 1, sl(MC + "stone")); spot(m, TALK, c, 2, 2, "south")
    boar(m, c - 4, 2, 6); boar(m, c + 4, 2, 6, "yellow")
    for z in (c - 9, c + 9):
        for x in (2, n - 3):
            m.set(x, 1, z, MC + "cobblestone"); m.set(x, 2, z, campfire())
    well(m, n - 6, c - 4, MC + "cobblestone", OA, REED); spot(m, WET, n - 6, 1, c - 2, "north")
    spot(m, PLAY, c - 8, 1, c + 9, "east"); spot(m, VIEW, c - 7, 1, c, "east")
    return m, (c, 1, n - 1)


def orchard():
    """Apple garden with bees and a pond with a jetty."""
    WX, WZ = 25, 21
    m = new(WX, 14, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, mix(TURF, x, 0, z))
    for z in range(8, WZ):
        for x in (c - 1, c, c + 1):
            m.set(x, 0, z, mix(YARD, x, 0, z))
    for x in range(WX):                                                   # pond
        for z in range(WZ):
            q = ((x - 18.5) / 5.4) ** 2 + ((z - 8) / 5.0) ** 2
            if q <= 1:
                m.set(x, 0, z, WATER)
                if (x * 5 + z * 3) % 7 == 0 and q < 0.8:
                    m.set(x, 1, z, MC + "lily_pad")
            elif q < 1.45 and (x * 3 + z) % 3 == 0:
                m.set(x, 1, z, MC + ("fern" if (x + z) % 2 else "short_grass"))
    for x in range(13, 18):
        m.set(x, 0, 9, OA + "_planks")
    m.set(17, 1, 9, fence(OA)); m.set(17, 2, 9, d.lantern(False)); spot(m, SIT, 16, 1, 9, "east") if False else None
    for x, z in ((3, 3), (8, 3), (3, 9), (8, 9), (3, 15), (8, 15)):
        for y in (1, 2, 3):
            m.set(x, y, z, log("oak"))
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                for y in (4, 5):
                    if abs(dx) + abs(dz) <= (3 if y == 4 else 2):
                        put(m, x + dx, y, z + dz, MC + ("flowering_azalea_leaves" if (dx * 3 + dz + z) % 5 == 0 else "oak_leaves") + "[distance=1,persistent=true,waterlogged=false]")
        m.set(x + 1, 1, z + 1, MC + "poppy")
    for i, z in enumerate((5, 7, 11, 13)):
        m.set(1, 1, z, MC + "cobblestone"); m.set(1, 2, z, MC + "bee_nest[facing=east,honey_level=%d]" % (i + 1))
    for z in (12, 14):
        for s in (-1, 1):
            m.set(c + 3 * s, 1, z, log("oak", "z")); spot(m, SIT, c + 3 * s, 1, z, "west" if s > 0 else "east") if False else None
    m.set(20, 1, 16, barrel()); m.set(21, 1, 16, barrel()); m.set(20, 1, 17, SU + "sack[open=false]"); ladder_(m, 9, 4) if False else None
    yard_fence(m, 0, 0, WX - 1, WZ - 1, OA, gap={(x, WZ - 1) for x in (c - 1, c, c + 1)})
    spot(m, TALK, c - 1, 1, 14, "east"); spot(m, TALK, c + 1, 1, 14, "west"); spot(m, VIEW, 13, 1, 11, "east")
    return m, (c, 1, WZ - 1)


def corner(kind):
    """Little squares between the houses."""
    n = {"menhir": 9, "fire": 9, "well": 7, "carved": 7, "stacks": 9}[kind]
    m = new(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            m.set(x, 0, z, mix(YARD, x, 0, z) if (x + z * 2) % 5 else GRASS)
    if kind == "menhir":
        for y in range(1, 7):
            for dx, dz in ((0, 0), (1, 0), (0, -1), (1, -1)):
                if y < 5 or (dx, dz) == (0, 0) or y == 5 and dx == 0:
                    m.set(c + dx, y, c + dz, mix(MOOR, c + dx, y, c + dz))
        for x, z, h in ((1, 2, 2), (n - 2, 2, 1), (2, n - 3, 1)):
            for y in range(1, h + 1):
                m.set(x, y, z, mix(MOOR, x, y, z))
        put(m, c - 1, 1, c, MC + "candle[candles=2,lit=true,waterlogged=false]"); put(m, c + 2, 1, c, MOSS); put(m, c, 1, c + 1, pot())
        spot(m, PRAY, c, 1, c + 3, "north"); spot(m, VIEW, 1, 1, c + 2, "east")
    elif kind == "fire":
        for x in range(c - 1, c + 2):
            for z in range(c - 1, c + 2):
                m.set(x, 0, z, MC + "cobblestone"); m.set(x, 1, z, sl(MC + "cobblestone") if (x, z) != (c, c) else campfire())
        for dx, dz, a, look in ((-3, 0, "z", "east"), (3, 0, "z", "west"), (0, -3, "x", "south"), (0, 3, "x", "north")):
            for k in (-1, 0, 1):
                m.set(c + dx + (k if a == "x" else 0), 1, c + dz + (k if a == "z" else 0), st(OA, OPP[look])); 
            spot(m, SIT, c + dx, 1, c + dz, look)
        m.set(1, 1, 1, barrel()); m.set(n - 2, 1, 1, log("oak", "x")); m.set(n - 2, 2, 1, log("oak", "x"))
    elif kind == "well":
        well(m, c, c, MC + "cobblestone", OA, REED); spot(m, WET, c, 1, c + 2, "north"); m.set(1, 1, 1, barrel()); m.set(n - 2, 1, 1, pot()); spot(m, TALK, 1, 1, n - 2, "east")
    elif kind == "carved":
        carved(m, c, 2, 6, RED); carved(m, 1, 3, 4, OCHRE); carved(m, n - 2, 3, 4, YELLOW)
        m.set(c, 1, 3, MC + "cobblestone"); m.set(c, 2, 3, MC + "candle[candles=3,lit=true,waterlogged=false]"); spot(m, PRAY, c, 1, 5, "north")
    else:
        for x, z, r in ((3, 3, 2), (6, 5, 1)):
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    for y in range(1, 2 * r + 1):
                        if abs(dx) + abs(dz) <= r + 1 - y // 2:
                            m.set(x + dx, y, z + dz, MC + "hay_block[axis=y]")
            m.set(x, 2 * r + 1, z, fence(SP))
        m.set(1, 1, n - 2, MC + "composter[level=4]"); m.set(n - 2, 1, 1, SU + "sack[open=false]"); spot(m, PLAY, 5, 1, n - 2, "west")
    return m, (c, 1, n - 1)


# ------------------------------------------------------------------ the hall of the king

def royal_hall():
    """Court of the king: gate between two towers, on both sides guest house and treasury, across the back the great hall, its reed
    roof twenty blocks high on two rows of oaks, with three hearths and the high seat."""
    WX, WZ = 49, 47
    m = Model(WX, 36, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    for x in range(2, WX - 2):
        for z in range(21, WZ):
            m.set(x, 0, z, way(x, z) if abs(x - c) < 3 or (x + z) % 7 == 0 else mix(YARD, x, 0, z))
    # ---- hall
    x0, z0, x1, z1 = 5, 3, 43, 19
    m.fill(x0, 0, z0, x1, 0, z1, OA + "_planks")
    for x in range(x0 + 1, x1):                                           # floor: boards with an inlaid way to the high seat
        for z in range(z0 + 1, z1):
            if abs(x - c) == 3 or z in (z0 + 1,):
                m.set(x, 0, z, DO + "_planks")
    murus(m, x0, z0, x1, z1, 1, 4)
    frame(m, x0, z0, x1, z1, 5, 8, paint=RED, every=4, fill=WHITE)
    for x in range(x0 + 1, x1):
        for z in (z0, z1):
            if m.get(x, 8, z) == WHITE:
                m.set(x, 8, z, YELLOW if x % 2 else OCHRE)
    for z in range(z0 + 1, z1):
        for x in (x0, x1):
            if m.get(x, 8, z) == WHITE:
                m.set(x, 8, z, YELLOW if z % 2 else OCHRE)
    top = reed(m, x0, z0, x1, z1, 9, over=2, hips=4)
    zm = (z0 + z1) // 2
    for i, x in enumerate(range(x0 + 6, x1 - 4, 9)):
        y = finial(m, x, zm, SP); m.set(x, y + 1, zm, MC + "piglin_head[powered=false,rotation=%d]" % (4 if x < c else 12)) if i in (0, 3) else None
    for x in range(x0 + 2, x1 - 1, 4):                                    # windows, shields between them
        if abs(x - c) > 4:
            window(m, x, 6, z1, "south", DO, box=True)
            banner(m, x + 2, 7, z1 + 1, ("green", "yellow", "red")[(x // 4) % 3], "south") if x + 2 < x1 - 1 and abs(x + 2 - c) > 4 else None
        window(m, x, 6, z0, "north", DO) if x != c else None
    for z in (7, 11, 15):
        window(m, x0, 6, z, "west", DO); window(m, x1, 6, z, "east", DO)
    # porch with carved posts, double door
    for x in range(c - 1, c + 2):
        door(m, x, 1, z1, "dark_oak", hinge="left" if x < c else "right"); m.set(x, 3, z1, BEAM + "[axis=x]"); m.set(x, 4, z1, RED if x != c else GOLD)
    for y in range(1, 6):
        for x in (c - 2, c + 2):
            m.set(x, y, z1, SPOST)
    for x in range(c - 1, c + 2):
        m.set(x, 5, z1, BEAM + "[axis=x]")
    dormer(m, c, z1, 6, half=4, depth=5, eaves=9, over=2, face=FRAME, lamp=False)
    for s in (-1, 1):
        m.set(c + 4 * s, 3, z1 + 4, RED) if m.get(c + 4 * s, 3, z1 + 4) != AIR else None
        carved(m, c + 6 * s, z1 + 6, 6, RED)
        m.set(c + 2 * s, 4, z1 + 1, d.lantern()) if False else None
        m.set(c + 3 * s, 1, z1 + 2, st(OA, "west" if s < 0 else "east")); m.set(c + 3 * s, 1, z1 + 3, st(OA, "west" if s < 0 else "east"))
    # inside
    for x in range(x0 + 5, x1 - 3, 5):
        for z in (z0 + 4, z1 - 4):
            if abs(x - c) < 2:
                continue
            for q in range(1, 13):
                m.set(x, q, z, SPOST if q not in (4, 8) else RED)
            m.set(x, 0, z, MC + "cobblestone")
    for z in (z0 + 4, z1 - 4):
        for x in range(x0 + 1, x1):
            m.set(x, 9, z, BEAM + "[axis=x]")
    for x in range(x0 + 5, x1 - 3, 5):
        for z in range(z0 + 5, z1 - 4):
            m.set(x, 9, z, BEAM + "[axis=z]")
    for x in (c - 12, c + 12):                                            # hearths with benches and boards
        for k in (-2, -1, 0, 1, 2):
            m.set(x + k, 0, zm, MC + "cobblestone"); m.set(x + k, 1, zm, campfire() if abs(k) < 2 else sl(MC + "cobblestone"))
        for k in range(-4, 5):
            for s in (-1, 1):
                put(m, x + k, 1, zm + 2 * s, OA + "_slab[type=top,waterlogged=false]"); put(m, x + k, 2, zm + 2 * s, [MC + "green_carpet", pot(), MC + "candle[candles=2,lit=true,waterlogged=false]", MC + "yellow_carpet", MC + "cake[bites=1]"][(k + 4 + s) % 5]) if k % 2 == 0 else None
                put(m, x + k, 1, zm + 3 * s, st(OA, "south" if s > 0 else "north"))
        light(m, x, 8, zm, 2)
    m.set(c, 8, zm, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 7, zm, CHANDELIER)
    for x in range(c - 3, c + 4):                                         # high seat: two steps, furs, tusks and shields behind
        for z in range(z0 + 1, z0 + 5):
            e = z == z0 + 4
            m.set(x, 1, z, st(OA, "north") if e and abs(x - c) < 3 else OA + "_planks")
    for x in range(c - 1, c + 2):
        for y in range(2, 8):
            m.set(x, y, z0 + 1, RED if y < 7 else GOLD)
    m.set(c, 2, z0 + 2, st(DO, "north")); m.set(c - 1, 2, z0 + 2, DO + "_planks"); m.set(c + 1, 2, z0 + 2, DO + "_planks"); m.set(c, 3, z0 + 1, MC + "brown_wool"); m.set(c, 4, z0 + 1, GOLD)
    m.set(c, 6, z0 + 2, MC + "piglin_wall_head[facing=south,powered=false]")
    for s in (-1, 1):
        m.set(c + 2 * s, 2, z0 + 1, MC + "cobblestone"); m.set(c + 2 * s, 3, z0 + 1, campfire())
        banner(m, c + 3 * s, 5, z0 + 1, "green" if s < 0 else "yellow", "south")
        m.set(c + 3 * s, 2, z0 + 2, pot())
        for k, z in enumerate(range(z0 + 1, z1, 2)):                      # stores and beds of the guard at the short sides
            sx = x0 + 1 if s < 0 else x1 - 1
            put(m, sx, 1, z, [barrel(), chest("east" if s < 0 else "west"), SU + "sack[open=false]", pot(), barrel(), MC + "hay_block[axis=y]"][k % 6]); put(m, sx, 2, z, barrel()) if k % 4 == 0 else None
        for x in (c + 16 * s, c + 13 * s, c + 10 * s, c + 7 * s):
            bed(m, x, 1, z0 + 1, "green" if s < 0 else "yellow")
        for z in (z0 + 6, z0 + 10):
            shelf(m, x0 + 1 if s < 0 else x1 - 1, 4, z, "east" if s < 0 else "west")
    for z in range(z0 + 5, z1):
        for x in (c - 1, c, c + 1):
            put(m, x, 1, z, MC + ("green_carpet" if (x + z) % 2 else "yellow_carpet"))
    # ---- guest house (west) and treasury (east)
    for s, (a, b) in ((-1, (2, 12)), (1, (WX - 13, WX - 3))):
        g0, g1 = 25, 34
        m.fill(a, 0, g0, b, 0, g1, OA + "_planks")
        murus(m, a, g0, b, g1, 1, 3); frame(m, a, g0, b, g1, 4, 5, paint=OCHRE if s < 0 else RED, every=3)
        inn = b if s < 0 else a
        for y in (1, 2):
            m.set(inn, y, 30, None)
        door(m, inn, 1, 30, "dark_oak", facing="east" if s < 0 else "west"); m.set(inn, 3, 30, BEAM + "[axis=z]")
        reed(m, a, g0, b, g1, 6, over=1, hips=2, axis="z")
        for z in (27, 33):
            window(m, inn, 4, z, "east" if s < 0 else "west", DO, box=True); window(m, a if s < 0 else b, 4, z, "west" if s < 0 else "east", DO)
        mx = (a + b) // 2
        light(m, mx, 6, 30, 1)
        if s < 0:
            for i, z in enumerate((26, 28, 32)):
                m.set(a + 1, 1, z, f"{MC}{('green', 'brown', 'yellow')[i]}_bed[facing=west,occupied=false,part=head]"); m.set(a + 2, 1, z, f"{MC}{('green', 'brown', 'yellow')[i]}_bed[facing=west,occupied=false,part=foot]")
            hearth(m, mx + 1, 28, MC + "cobblestone"); table(m, mx + 2, 32, 1, OA); m.set(b - 1, 1, 26, MC + "loom[facing=south]"); m.set(b - 2, 1, 26, barrel()); m.set(a + 1, 1, 30, chest("east")); m.set(b - 1, 1, 33, pot())
        else:
            for i, (x, z) in enumerate(((a + 2, 26), (a + 4, 26), (a + 6, 26), (a + 8, 26), (b - 1, 28), (b - 1, 30), (b - 1, 32), (a + 6, 33), (a + 4, 33), (a + 2, 33))):
                m.set(x, 1, z, [chest(), MC + "gold_block", pot(), chest(), MC + "raw_gold_block", chest("west"), GOLD, SU + "urn", barrel(), MC + "iron_block"][i])
            for x, z in ((mx, 29), (mx + 1, 29), (mx, 30)):
                m.set(x, 1, z, [GOLD, MC + "raw_gold_block", MC + "gold_block"][(x + z) % 3])
            m.set(mx + 1, 1, 30, pot()); m.set(a + 1, 2, 27, None)
    # ---- court: trophies, chariot, fire, boars; wall and gate towers
    for s in (-1, 1):
        boar(m, c + 4 * s, 29, 7, "green" if s < 0 else "yellow"); trophy(m, c + 7 * s, 33); trophy(m, c + 7 * s, 29)
        m.set(c + 4 * s, 1, 35, MC + "cobblestone"); m.set(c + 4 * s, 2, 35, campfire())
    for x, z in ((c + 9, 25), (c + 9, 27)):                               # war chariot
        m.set(x, 1, z, MC + "dark_oak_trapdoor[facing=north,half=bottom,open=true,powered=false,waterlogged=false]")
    m.set(c + 9, 1, 26, sl(OA)); m.set(c + 8, 1, 26, sl(OA)); m.set(c + 7, 1, 26, fence(OA)); m.set(c + 6, 1, 26, fence(OA)); m.set(c + 9, 2, 26, None); banner(m, c + 9, 2, 24, "green", "south") if False else None
    for x in list(range(1, c - 8)) + list(range(c + 9, WX - 1)):          # murus Gallicus with a breastwork
        for z in (39, 40):
            for y in range(1, 5):
                along = x
                m.set(x, y, z, log("oak", "z") if y % 2 == 0 and along % 2 == 0 else mix(RUBBLE, x, y, z))
        m.set(x, 5, 40, OA + "_planks" if x % 2 else POST); m.set(x, 6, 40, fence(OA) if x % 2 == 0 else None)
    for z in range(21, 40):
        for x in (0, WX - 1):
            for y in (1, 2, 3):
                m.set(x, y, z, POST if (z + y) % 5 else SPOST)
            m.set(x, 4, z, POST if z % 2 else fence(OA))
    for tx in (c - 10, c + 4):
        tower_body(m, tx, 36, 7, 16)
    for x in range(c - 3, c + 4):                                         # bridge over the gate
        for z in range(38, 42):
            m.set(x, 6, z, OA + "_planks"); m.set(x, 5, z, BEAM + "[axis=x]" if z in (38, 41) else None)
        m.set(x, 7, 41, OA + "_planks" if x % 2 else fence(OA)); m.set(x, 7, 38, fence(OA))
    for x in (c - 2, c, c + 2):
        m.set(x, 6, 42, MC + "skeleton_wall_skull[facing=south,powered=false]")
    m.set(c - 1, 4, 40, d.lantern()); m.set(c + 1, 4, 40, d.lantern())
    return m, (c, 1, WZ - 1)


def market():
    """Market hall: one long reed roof on four rows of oak posts, open on all sides, with stalls below and a loft for wool."""
    WX, WZ = 39, 21
    m = new(WX, 24, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, way(x, z) if 1 < x < WX - 2 and 1 < z < WZ - 2 or abs(x - c) < 2 else mix(YARD, x, 0, z))
    x0, z0, x1, z1 = 4, 4, WX - 5, 16
    for x in range(x0, x1 + 1, 5):
        for z in (z0, z0 + 4, z1 - 4, z1):
            for y in range(1, 6):
                m.set(x, y, z, POST if z in (z0, z1) else SPOST)
            for s in (-1, 1):
                if x0 <= x + s <= x1 and z in (z0, z1):
                    put(m, x + s, 5, z, st(OA, "east" if s < 0 else "west", "top"))
    ring_beam(m, x0, z0, x1, z1, 6, BEAM)
    for z in (z0 + 4, z1 - 4):
        for x in range(x0, x1 + 1):
            m.set(x, 6, z, BEAM + "[axis=x]")
    for x in range(x0, x1 + 1, 5):
        for z in range(z0 + 1, z1):
            m.set(x, 6, z, BEAM + "[axis=z]")
    for x in range(x0 + 1, x1):                                           # loft over the middle
        for z in range(z0 + 5, z1 - 4):
            m.set(x, 6, z, OA + "_planks") if abs(x - c) > 3 else None
    reed(m, x0, z0, x1, z1, 7, over=3, hips=3)
    for x in (x0 + 4, c, x1 - 4):
        finial(m, x, (z0 + z1) // 2, SP)
    G = [[barrel(), pot(), barrel()], [MC + "green_wool", MC + "yellow_wool", MC + "orange_wool"], [MC + "anvil[facing=south]", MC + "smithing_table", MC + "iron_block"], [SU + "sack[open=false]", MC + "hay_block[axis=y]", MC + "melon"],
         [MC + "loom[facing=south]", MC + "white_wool", MC + "red_wool"], [MC + "honeycomb_block", pot(), barrel()]]
    for i in range(6):
        a = x0 + 1 + (i % 3) * 5 + (15 if False else 0)
        x = x0 + 1 + i * 5
        back, front_ = (z0 + 1, z0 + 3) if i % 2 == 0 else (z1 - 1, z1 - 3)
        for k in range(3):
            m.set(x + k + (1 if False else 0), 1, back, G[i][k]); put(m, x + k, 2, back, barrel("south")) if G[i][k] == barrel() and k == 0 else None
            m.set(x + k, 1, front_, OA + "_planks" if k < 2 else None); put(m, x + k, 2, front_, [pot(), MC + "green_carpet", MC + "yellow_carpet"][(i + k) % 3]) if k < 2 else None
        look = "south" if i % 2 == 0 else "north"
        spot(m, SELL, x + 1, 1, (back + front_) // 2, look); spot(m, BUY, x + 1, 1, front_ + (2 if i % 2 == 0 else -2), OPP[look])
        m.set(x + 1, 5, (back + front_) // 2, d.lantern()) if m.get(x + 1, 6, (back + front_) // 2) != AIR else None
    for x in (x0 + 2, x0 + 3, x1 - 3, x1 - 2):
        m.set(x, 7, (z0 + z1) // 2, MC + ("white_wool" if x % 2 else "brown_wool"))
    for y in range(1, 7):
        m.set(x1 - 6, y, z1 - 5, f"{MC}ladder[facing=north,waterlogged=false]") if False else None
    for x in (c - 2, c + 2):
        m.set(x, 1, WZ - 2, MC + "cobblestone"); m.set(x, 2, WZ - 2, campfire())
    for x in range(1, 4):
        m.set(x, 1, 2, log("oak", "z")); m.set(x, 2, 2, log("oak", "z")) if x < 3 else None
    m.set(WX - 3, 1, 3, SU + "sack[open=false]"); m.set(WX - 2, 1, 3, barrel()); m.set(WX - 3, 1, WZ - 3, MC + "hay_block[axis=x]"); m.set(WX - 2, 1, WZ - 3, MC + "hay_block[axis=x]")
    spot(m, TALK, c, 1, 9, "east"); spot(m, TALK, c + 2, 1, 9, "west"); boar(m, c + 6, WZ - 2, 5) if False else None
    return m, (c, 1, WZ - 1)


def druids():
    """House of the druids: a round hall under a cone of reed with the sky in its middle, stars in the floor, books of bark; round it a
    ring of posts and mistletoe oaks."""
    n = 29
    m = Model(n, 24, n)
    c, zc = n // 2, 13
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - zc)
            m.set(x, 0, z, mix(TURF, x, 0, z) if q > 11 and not (abs(x - c) < 2 and z > zc) else way(x, z))
    R = 9
    for x in range(n):
        for z in range(n):
            q = math.hypot(x - c, z - zc)
            if q <= R + 0.4:
                m.set(x, 0, z, DO + "_planks" if q > 6.6 else OA + "_planks" if q > 2.6 else MC + "cobblestone")
                if q > R - 0.6:
                    a = (math.degrees(math.atan2(z - zc, x - c)) + 360) % 360
                    for y in range(1, 6):
                        m.set(x, y, z, mix(RUBBLE, x, y, z) if y < 3 else SPOST if int(a / 15) % 2 == 0 and a % 15 < 7 else (RED if y == 3 else WHITE if y == 4 else OCHRE))
                    m.set(x, 6, z, BEAM + "[axis=%s]" % ("x" if abs(z - zc) > abs(x - c) else "z"))
    for x in range(n):                                                    # cone of reed, open at the top
        for z in range(n):
            q = math.hypot(x - c, z - zc)
            if q <= R + 2.4:
                h = 6 + int((R + 2.4 - q) * 0.95)
                if q > 1.6:
                    dx, dz = x - c, z - zc
                    f = ("west" if dx > 0 else "east") if abs(dx) > abs(dz) else ("north" if dz > 0 else "south")
                    m.set(x, h, z, st(REED2 if q > R + 1.3 else REED, f)); put(m, x, h - 1, z, st(REED, OPP[f], "top")) if q < R else None
    for a in range(0, 360, 45):                                           # ring of inner posts
        x, z = c + int(round(5 * math.cos(math.radians(a + 22)))), zc + int(round(5 * math.sin(math.radians(a + 22))))
        for y in range(1, 11):
            if m.get(x, y, z) == AIR:
                m.set(x, y, z, SPOST)
            else:
                break
        put(m, x, 4, z, SPOST)
    for y in range(1, 5):                                                 # door
        for x in (c - 1, c, c + 1):
            for z in (zc + R - 1, zc + R, zc + R + 1):
                m.set(x, y, z, None if y < 4 else BEAM + "[axis=x]" if z == zc + R else None)
    for x in (c - 2, c + 2):
        for y in range(1, 5):
            m.set(x, y, zc + R, SPOST); m.set(x, y, zc + R + 2, SPOST)
    for x in range(c - 2, c + 3):
        m.set(x, 5, zc + R + 2, BEAM + "[axis=x]"); put(m, x, 5, zc + R + 1, OA + "_planks")
    m.set(c, 1, zc, MC + "water_cauldron[level=3]"); m.set(c, 0, zc, MC + "gold_block")
    for a in range(0, 360, 60):                                           # stars in the floor, candles round the cauldron
        x, z = c + int(round(3.4 * math.cos(math.radians(a)))), zc + int(round(3.4 * math.sin(math.radians(a))))
        m.set(x, 0, z, YELLOW)
        x, z = c + int(round(2 * math.cos(math.radians(a)))), zc + int(round(2 * math.sin(math.radians(a))))
        put(m, x, 1, z, MC + "candle[candles=2,lit=true,waterlogged=false]")
    for i, a in enumerate(range(150, 400, 14)):                           # shelves, desks, herbs along the wall
        x, z = c + int(round((R - 1.5) * math.cos(math.radians(a)))), zc + int(round((R - 1.5) * math.sin(math.radians(a))))
        if z < zc + 5:
            put(m, x, 1, z, [MC + "bookshelf", barrel(), MC + "bookshelf", pot(), MC + "brewing_stand[has_bottle_0=true,has_bottle_1=false,has_bottle_2=true]", MC + "bookshelf", chest(), MC + "composter[level=3]"][i % 8])
            put(m, x, 2, z, MC + "bookshelf") if i % 8 in (0, 2, 5) else None
    m.set(c, 1, zc - 5, MC + "lectern[facing=south,has_book=false,powered=false]")
    for x, z in ((c - 3, zc + 3), (c + 3, zc + 3), (c - 4, zc), (c + 4, zc)):
        put(m, x, 1, z, st(OA, "south" if z > zc else "west" if x < c else "east"))
    for a in range(30, 360, 30):                                          # posts with garlands
        if 60 < a < 120:
            continue
        x, z = c + int(round(13 * math.cos(math.radians(a)))), zc + int(round(13 * math.sin(math.radians(a))))
        if 0 <= x < n and 0 <= z < n:
            carved(m, x, z, 4, [RED, OCHRE, YELLOW][a // 30 % 3])
    for x, z in ((2, 2), (n - 3, 2), (2, n - 4), (n - 3, n - 4)):
        oak(m, x, z, 5, 2)
    return m, (c, 1, n - 1)


def warriors():
    """Hall of the warriors: a longhouse for forty men, forge, stable with chariots, a yard to train in."""
    WX, WZ = 37, 31
    m = Model(WX, 24, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); ground(m, 1, 12, WX - 2, WZ - 1, YARD)
    x0, z0, x1, z1 = 3, 2, 27, 11
    m.fill(x0, 0, z0, x1, 0, z1, OA + "_planks")
    murus(m, x0, z0, x1, z1, 1, 3); frame(m, x0, z0, x1, z1, 4, 6, paint=RED, every=4)
    mx = (x0 + x1) // 2
    doorway(m, mx, 1, z1, "dark_oak"); reed(m, x0, z0, x1, z1, 7, over=2, hips=3)
    for x in range(x0 + 2, x1 - 1, 4):
        window(m, x, 5, z1, "south", DO) if abs(x - mx) > 1 else None; window(m, x, 5, z0, "north", DO)
    for i, x in enumerate(range(x0 + 2, x1 - 1, 2)):
        bed(m, x, 1, z0 + 1, ("green", "brown", "yellow", "red")[i % 4]) if abs(x - mx) > 0 else m.set(x, 1, z0 + 1, chest())
    for k in (-6, 0, 6):
        hearth(m, mx + k, 7, MC + "cobblestone"); light(m, mx + k, 7, 7, 1) if False else None
        for s in (-1, 1):
            put(m, mx + k + 2 * s, 1, 7, st(OA, "east" if s > 0 else "west"))
    for x in (x0 + 5, x1 - 5):
        for z in (5, 9):
            for y in range(1, 9):
                m.set(x, y, z, SPOST) if m.get(x, y, z) == AIR else None
    for z in (5, 9):
        for x in range(x0 + 1, x1):
            put(m, x, 7, z, BEAM + "[axis=x]")
    for x in (mx - 6, mx + 6):
        m.set(x, 6, 5, d.lantern()); m.set(x, 6, 9, d.lantern())
    for x in range(x0 + 1, x0 + 5):
        put(m, x, 1, z1 - 1, [barrel(), MC + "smithing_table", MC + "fletching_table", MC + "grindstone[face=floor,facing=north]"][x - x0 - 1])
    # stable on the east side, open to the yard
    for x in range(29, 36):
        for z in range(3, 20):
            m.set(x, 0, z, mix(YARD, x, 0, z))
    for z in range(3, 20, 4):
        for x in (29, 35):
            for y in range(1, 5):
                m.set(x, y, z, POST)
        for x in range(32, 35):
            m.set(x, 1, z, OA + "_planks"); m.set(x, 2, z, fence(OA))
    for z in range(3, 20):
        for y in range(1, 5):
            put(m, 35, y, z, mix(RUBBLE, 35, y, z) if y < 3 else DAUB)
        if z % 4 == 1:
            m.set(34, 1, z, MC + "hay_block[axis=y]")
    ring_beam(m, 29, 3, 35, 19, 5, BEAM); reed(m, 29, 3, 35, 19, 6, over=1, hips=2, axis="z")
    m.set(32, 4, 9, None); m.set(29, 4, 9, None)
    # yard
    for i, x in enumerate((5, 9, 13)):
        m.set(x, 1, 17, fence(OA)); m.set(x, 2, 17, MC + ("target" if i % 2 else "hay_block[axis=y]")); m.set(x, 3, 17, MC + "carved_pumpkin[facing=south]") if i % 2 == 0 else None
    for x, z in ((20, 16), (20, 18), (24, 16), (24, 18)):                 # chariots
        m.set(x, 1, z, MC + "dark_oak_trapdoor[facing=north,half=bottom,open=true,powered=false,waterlogged=false]")
    for x in (20, 24):
        m.set(x, 1, 17, sl(OA)); m.set(x + 1, 1, 17, sl(OA)); m.set(x + 2, 1, 17, fence(OA))
    trophy(m, c - 6, 27); trophy(m, c + 6, 27); boar(m, c - 3, 28, 6); boar(m, c + 3, 28, 6, "yellow")
    for x in range(2, WX - 2):
        for y in (1, 2):
            if abs(x - c) > 2:
                m.set(x, y, WZ - 2, mix(RUBBLE, x, y, WZ - 2) if y == 1 or x % 2 else log("oak", "z"))
        if abs(x - c) > 2:
            m.set(x, 3, WZ - 2, fence(OA))
    for z in range(13, WZ - 2):
        for y in (1, 2):
            m.set(1, y, z, mix(RUBBLE, 1, y, z) if y == 1 or z % 2 else log("oak", "x"))
        m.set(1, 3, z, fence(OA))
        if z > 20:
            for y in (1, 2):
                m.set(WX - 2, y, z, mix(RUBBLE, 1, y, z) if y == 1 or z % 2 else log("oak", "x"))
            m.set(WX - 2, 3, z, fence(OA))
    m.set(4, 1, 24, MC + "cobblestone"); m.set(4, 2, 24, campfire()); m.set(6, 1, 24, log("oak", "z")); m.set(2, 1, 22, barrel()); m.set(2, 1, 23, barrel()); m.set(2, 2, 22, barrel("east"))
    return m, (c, 1, WZ - 1)


# ------------------------------------------------------------------ walls

def murus_walls():
    """The wall set of the Roman city (walls.py: same measures) as murus Gallicus: rubble laced with oak beams, towers with reed caps."""
    import walls as w
    saved = {k: getattr(w, k) for k in ("face", "ashlar", "plinth", "tower", "STONE", "TILE", "PLANKS", "KEY", "QUOIN", "BANNER")}
    side = {"x": False}

    def face(x, y, z, top=None):
        if y == 1:
            return MC + "cobblestone"
        if y == top:
            return OA + "_planks"
        if y % 2 == 0 and (x + z) % 2 == 0:
            return log("oak", "x" if side["x"] and x in (1, 11) and z not in (1, 11) else "z")
        return mix(RUBBLE, x, y, z)

    def flat(*a, **k):
        side["x"] = True
        saved["tower"](*a, **{**k, "roof": False})
        side["x"] = False
    w.face, w.ashlar, w.plinth, w.tower = face, lambda x, y, z: mix(RUBBLE, x, y, z), lambda x, y, z: MC + "cobblestone", flat
    w.STONE, w.TILE, w.PLANKS, w.KEY, w.QUOIN, w.BANNER = MC + "cobblestone", MC + "stone", OA + "_planks", SPOST, POST, MC + "green_wall_banner[facing={}]"
    swap = (("minecraft:mossy_stone_bricks", MC + "mossy_cobblestone"), ("minecraft:cracked_stone_bricks", MC + "cobblestone"), ("minecraft:stone_bricks", MC + "cobblestone"), ("minecraft:stone_brick_", "minecraft:cobblestone_"),
            ("supplementaries:stone_tile_stairs", "minecraft:cobblestone_stairs"), ("minecraft:red_bed", "minecraft:green_bed"), ("minecraft:stone_brick[", "minecraft:cobblestone["), ("minecraft:smooth_sandstone", MC + "stone"),
            ("minecraft:cut_sandstone", OA + "_planks"), ("minecraft:sandstone", MC + "cobblestone"))
    out = {}
    for k, fn in {"murus": w.murus, "turris": lambda: w.turris(False), "turris_angularis": lambda: w.turris(True), "turris_angularis_interna": lambda: w.turris(True, True), "porta": gate}.items():
        m, off = fn()
        if k != "porta":
            for p, b in list(m.blocks.items()):
                for x, y in swap:
                    b = b.replace(x, y)
                m.blocks[p] = b
        if k.startswith("turris"):
            for x in range(1, 12):                                        # breastwork and posts of the fighting deck
                for z in range(1, 12):
                    if x in (1, 11) or z in (1, 11):
                        m.set(x, 16, z, OA + "_planks" if (x + z) % 2 else fence(OA))
            for x in (1, 6, 11):
                for z in (1, 6, 11):
                    if (x, z) != (6, 6):
                        for y in range(16, 20):
                            m.set(x, y, z, POST)
            ring_beam(m, 1, 1, 11, 11, 20, BEAM)
            hip(m, 1, 1, 11, 11, 21, REED, REED2, over=1); finial(m, 6, 6, SP)
            m.set(2, 15, 2, tr(OA, "east", "top"))
            for y in range(9, 15):
                m.set(2, y, 2, f"{MC}ladder[facing=east,waterlogged=false]")
            for x in range(2, 11):
                put(m, x, 20, 6, BEAM + "[axis=x]")
            m.set(6, 19, 6, d.lantern())
        out["walls/" + k] = (m, off)
    for k, v in saved.items():
        setattr(w, k, v)
    return out


def gate():
    """City gate: two square towers of murus and timber, a passage five wide under a fighting gallery with a reed roof of its own."""
    import walls as w
    SX, SZ, zc = 25, 17, 5
    m = Model(SX, 34, SZ)
    W8 = w.WALK
    for x in range(SX):
        for z in range(13):
            m.set(x, 0, z, MC + "cobblestone")
    for lo, hi in ((0, 8), (16, 24)):
        s = -1 if lo == 0 else 1
        cx = (lo + hi) // 2
        for x in range(lo, hi + 1):
            for z in range(0, 13):
                e = x in (lo, hi) or z in (0, 12)
                k = x if z in (0, 12) else z
                for y in range(1, 17):
                    edge = x in (lo, hi) and z in (0, 12)
                    m.set(x, y, z, None if not e else POST if edge or y > 11 and k % 3 == 0 else (log("oak", "z" if z in (0, 12) else "x") if y % 2 == 0 and k % 2 == 0 else mix(RUBBLE, x, y, z)) if y < 11 else BEAM + ("[axis=x]" if z in (0, 12) else "[axis=z]") if y in (11, 16) else RED if y == 12 else DAUB)
                m.set(x, W8, z, OA + "_planks"); m.set(x, 17, z, OA + "_planks")
                if e:
                    m.set(x, 18, z, OA + "_planks" if (x + z) % 2 else fence(OA))
        for x in (lo, cx, hi):
            for z in (0, 6, 12):
                if (x, z) != (cx, 6):
                    for y in range(18, 22):
                        m.set(x, y, z, POST)
        ring_beam(m, lo, 0, hi, 12, 22, BEAM); hip(m, lo, 0, hi, 12, 23, REED, REED2, over=0); finial(m, cx, 6, SP)
        for y in (1, 2):
            m.set(cx, y, 0, None)
        door(m, cx, 1, 0, "dark_oak", facing="north"); m.set(cx, 3, 0, BEAM + "[axis=x]")
        for x in range(lo - 1, hi + 2):
            for z in range(4, 7):
                if 0 <= x < SX:
                    for y in (W8 + 1, W8 + 2, W8 + 3):
                        m.set(x, y, z, None)
                    m.set(x, W8, z, OA + "_planks")
        lx = lo + 1 if s < 0 else hi - 1
        for y in range(1, 18):
            m.set(lx, y, 10, f"{MC}ladder[facing=north,waterlogged=false]")
        m.set(lx, 17, 10, tr(OA, "north", "top"))
        for y in (13, 14):
            m.set(cx, y, 12, PANE); m.set(lo if s < 0 else hi, y, 8, PANE); m.set(cx, y, 0, PANE)
        m.set(cx, 6, 12, PANE); m.set(cx, 4, 6, d.lantern()); m.set(cx, 16, 6, d.lantern()); m.set(cx, 21, 6, d.lantern()); m.set(cx, 22, 6, BEAM + "[axis=x]")
        for x in range(lo + 1, hi):
            put(m, x, 22, 6, BEAM + "[axis=x]")
        m.set(cx + 2, 1, 10, barrel()); m.set(cx - 1, 1, 10, MC + "fletching_table"); m.set(cx, W8 + 1, 10, chest("north"))
        banner(m, cx - 2, 9, 13, "green", "south"); banner(m, cx + 2, 9, 13, "yellow", "south"); m.set(cx, 9, 13, MC + "skeleton_wall_skull[facing=south,powered=false]")
    for x in range(9, 16):
        for z in range(1, 12):
            for y in range(1, 8):
                m.set(x, y, z, None if 10 <= x <= 14 else POST if z % 3 == 1 else mix(RUBBLE, x, y, z))
            for y in range(8, W8 + 1):
                m.set(x, y, z, BEAM + "[axis=x]" if y == 8 and z % 3 == 1 else OA + "_planks" if y in (8, W8) else (log("oak", "z") if x % 2 == 0 else mix(RUBBLE, x, y, z)) if z in (1, 11) else None)
        for z in (1, 11):
            m.set(x, W8 + 1, z, OA + "_planks" if x % 2 else fence(OA))
    for x in (9, 15):
        for z in range(2, 11):
            m.set(x, W8 + 1, z, None)
    for x in (9, 15):
        for z in (1, 11):
            for y in range(W8 + 1, W8 + 5):
                m.set(x, y, z, POST)
    ring_beam(m, 9, 1, 15, 11, W8 + 5, BEAM)
    for x in range(10, 15):
        for z in range(1, 12):
            m.set(x, W8 + 6 + min(x - 9, 15 - x) - 1, z, st(REED if 1 < z < 11 else REED2, "east" if x < 12 else "west") if x != 12 else sl(REED))
    for z in (3, 9):
        m.set(12, 7, z, d.lantern())
    for x in (10, 12, 14):
        m.set(x, 9, 12, MC + "skeleton_wall_skull[facing=south,powered=false]") if m.get(x, 9, 11) != AIR else None
    for x in range(10, 15):
        for z in (13, 14):
            m.set(x, 0, z, way(x, z))
    return m, (12, 1, zc)


# ------------------------------------------------------------------ the wonder

def stone(m, cx, cz, w, t, h, a, y0=1, skew=0.0):
    """Standing stone: w wide, t thick, h high, turned by a (radians); the head is rounded and a little ragged."""
    r = int(max(w, t)) + 2
    for x in range(int(cx) - r, int(cx) + r + 1):
        for z in range(int(cz) - r, int(cz) + r + 1):
            u, v = (x - cx) * math.cos(a) + (z - cz) * math.sin(a), -(x - cx) * math.sin(a) + (z - cz) * math.cos(a)
            for y in range(y0 - 1, y0 + h):
                k = (y - y0) / max(1, h - 1)
                s = 1 - 0.28 * max(0, k - 0.6) / 0.4 + (0.06 if y < y0 + 2 else 0)
                if abs(u - skew * k * 2) <= w / 2 * s + 0.1 and abs(v) <= t / 2 * s + 0.1:
                    m.set(x, y, z, mix(MOOR, x, y, z))


def beam(m, ax, az, bx, bz, y, w, h):
    """Lintel from a to b."""
    n = int(max(abs(bx - ax), abs(bz - az)) * 2) + 1
    dx, dz = bx - ax, bz - az
    l = math.hypot(dx, dz) or 1
    for x in range(int(min(ax, bx) - w) - 1, int(max(ax, bx) + w) + 2):
        for z in range(int(min(az, bz) - w) - 1, int(max(az, bz) + w) + 2):
            t = ((x - ax) * dx + (z - az) * dz) / l
            v = abs(-(x - ax) * dz + (z - az) * dx) / l
            if -0.6 <= t <= l + 0.6 and v <= w / 2 + 0.1:
                for k in range(h):
                    m.set(x, y + k, z, mix(MOOR, x, y + k, z))


def giants_ring():
    """The ring of the giants: thirty stones under a ring of lintels, within it five gates of stone up to nineteen blocks high round
    the altar, a ditch and a bank, and an avenue of standing stones in six rows to the south."""
    N, S = 109, 50
    m = Model(N, 28, N + S)
    c = N // 2
    top = N + S
    for x in range(N):
        for z in range(top):
            q = math.hypot(x - c, z - c)
            lane = abs(x - c) <= 3 and z > c
            m.set(x, 0, z, mix([MC + "gravel", MC + "dirt_path", MC + "coarse_dirt", MC + "gravel"], x, 0, z) if lane and z < top else mix([GRASS, MC + "coarse_dirt", GRASS, MC + "podzol[snowy=false]", GRASS], x, 0, z) if q < 30 else mix(TURF, x, 0, z))
            # bank and ditch
            if 44 < q <= 52 and not lane:
                h = 3 - abs(q - 48) * 0.75
                for y in range(1, int(h) + 1):
                    m.set(x, y, z, GRASS if y == int(h) else MC + "dirt")
                if h - int(h) > 0.5 and h > 0:
                    pass
            elif 38 < q <= 43 and not lane:
                m.set(x, 0, z, MC + "coarse_dirt" if q > 42 or q < 39 else MC + "mud" if (x + z) % 3 else MC + "moss_block")
            if q < 36 and (x * 31 + z * 17) % 23 == 0 and not lane and m.get(x, 1, z) == AIR:
                m.set(x, 1, z, MC + ("short_grass", "fern", "moss_carpet", "short_grass")[(x + z) % 4])
    # outer ring
    R, k = 27, 30
    P = [(c + R * math.cos(2 * math.pi * (i + 0.5) / k), c + R * math.sin(2 * math.pi * (i + 0.5) / k)) for i in range(k)]
    fallen = {3, 4, 17}
    for i, (x, z) in enumerate(P):
        a = 2 * math.pi * (i + 0.5) / k + math.pi / 2
        if i in fallen:
            stone(m, x + 2 * math.cos(a), z + 2 * math.sin(a), 3, 2.4, 3 + i % 3, a)
            continue
        stone(m, x, z, 3.2, 2.2, 10, a)
    for i in range(k):
        j = (i + 1) % k
        if i in fallen or j in fallen:
            continue
        beam(m, P[i][0], P[i][1], P[j][0], P[j][1], 11, 2.4, 2)
    for (x, z, a) in ((c + 20, c - 24, 0.7), (c + 21, c + 21, 0.3), (c - 25, c + 19, 2.0)):     # lintels that have come down
        beam(m, x, z, x + 5 * math.cos(a), z + 5 * math.sin(a), 1, 2, 2)
    # small blue stones
    for i in range(36):
        a = 2 * math.pi * i / 36 + 0.09
        x, z = int(round(c + 21 * math.cos(a))), int(round(c + 21 * math.sin(a)))
        if abs(x - c) > 3 or z < c:
            for y in range(1, 3 + (i * 7) % 3):
                m.set(x, y, z, MC + ("cobbled_deepslate" if (i + y) % 3 else "deepslate[axis=y]"))
    # the five gates, open to the south; the greatest at the back
    for i, (deg, h, g) in enumerate(((-90, 17, 5.4), (-150, 15, 5), (-30, 15, 5), (155, 13, 4.6), (25, 13, 4.6))):
        a = math.radians(deg)
        x, z = c + 14 * math.cos(a), c + 14 * math.sin(a)
        tx, tz = -math.sin(a), math.cos(a)
        for s in (-1, 1):
            stone(m, x + tx * g * 0.72 * s, z + tz * g * 0.72 * s, 4.2, 3.0, h, a + math.pi / 2)
        beam(m, x - tx * (g * 0.72 + 1.6), z - tz * (g * 0.72 + 1.6), x + tx * (g * 0.72 + 1.6), z + tz * (g * 0.72 + 1.6), 1 + h, 3.0, 3)
        put(m, int(round(x + tx * g * 0.72)), 1 + h + 3, int(round(z + tz * g * 0.72)), MOSS)
    # altar with the fire, spirals of quartz in the turf round it
    for x in range(c - 3, c + 4):
        for z in range(c - 2, c + 2):
            m.set(x, 1, z, mix(MOOR, x, 1, z)); m.set(x, 2, z, MC + "smooth_stone" if abs(x - c) < 3 or z in (c - 1, c) else sl(MC + "stone"))
    m.set(c, 3, c - 1, SMOKE); m.set(c - 2, 3, c - 1, MC + "candle[candles=4,lit=true,waterlogged=false]"); m.set(c + 2, 3, c, MC + "candle[candles=3,lit=true,waterlogged=false]"); m.set(c - 2, 3, c, pot()); m.set(c + 2, 3, c - 1, GOLD)
    m.set(c - 3, 1, c + 3, st(MC + "cobblestone", "north")) if False else None
    for x in (c - 1, c, c + 1):
        m.set(x, 1, c + 2, st(MC + "stone", "north"))
    for i in range(150):
        a = i * 0.19
        r = 3.8 + i * 0.045
        x, z = int(round(c + r * math.cos(a))), int(round(c + r * math.sin(a)))
        if m.get(x, 1, z) == AIR or "grass" in m.get(x, 1, z) or "fern" in m.get(x, 1, z):
            m.set(x, 0, z, WHITE); m.set(x, 1, z, None)
    # heel stone and pair of gate stones where the avenue comes in
    for s in (-1, 1):
        stone(m, c + 6 * s, c + 47, 4, 3, 12, 0)
        m.set(c + 4 * s, 1, c + 40, MC + "cobblestone"); m.set(c + 4 * s, 2, c + 40, campfire())
    # avenue of six rows, growing towards the ring
    for r_, off in enumerate((7, 14, 21)):
        for i, z in enumerate(range(c + 56, top - 2, 6)):
            h = 9 - i - r_
            for s in (-1, 1):
                if h > 1 and (i + r_ * 2 + (s > 0)) % 9 != 4:
                    stone(m, c + off * s + ((i * 5 + r_) % 3 - 1) * 0.4, z + (r_ % 2) * 2, 2.2 + (i + r_) % 2 * 0.6, 1.8, h, ((i * 3 + r_) % 5 - 2) * 0.12)
                elif h > 0:
                    stone(m, c + off * s, z, 2, 1.6, 2, 0)
    # old oaks on the bank
    for deg in (-140, -45, 170, 10, 60, 125):
        a = math.radians(deg)
        x, z = int(round(c + 47 * math.cos(a))), int(round(c + 47 * math.sin(a)))
        if 9 < x < N - 10 and 9 < z:
            pass
    for deg, h in ((-135, 8), (-45, 9), (180, 8), (0, 8)):
        a = math.radians(deg)
        x, z = int(round(c + 34 * math.cos(a))), int(round(c + 34 * math.sin(a)))
        great_oak(m, x, z, h, 6)
    return m, (c, 1, top - 1)


def passage_grave():
    """Passage grave: a kerbed mound; behind a stone door a long passage with carved slabs leads to a chamber with three cells, a
    corbelled roof and the gifts for the dead."""
    N = 45
    m = Model(N, 20, N + 8)
    c = N // 2
    R, H = 21, 13
    for x in range(N):
        for z in range(N + 8):
            m.set(x, 0, z, mix(TURF, x, 0, z))
            q = math.hypot(x - c, z - c)
            if q <= R:
                h = int(round(H * math.sqrt(max(0, 1 - (q / R) ** 2)) ** 0.9)) if q < R - 0.8 else 2
                for y in range(1, h + 1):
                    m.set(x, y, z, mix(MOOR, x, y, z) if q > R - 1.6 and y < 4 else GRASS if y == h else MC + "dirt")
                if q < R - 2 and (x * 13 + z * 7) % 17 == 0:
                    m.set(x, h + 1, z, MC + ("short_grass" if (x + z) % 2 else "fern"))
    def line(x, y, z):
        if m.get(x, y, z) not in (AIR,):
            m.set(x, y, z, mix(MOOR, x, y, z))
    # facade of white quartz on both sides of the entrance
    for x in range(c - 12, c + 13):
        dz = int(round(math.sqrt(R * R - (x - c) ** 2)))
        for y in range(1, 6 - abs(x - c) // 4):
            m.set(x, y, c + dz, WHITE if (x + y) % 4 else MC + "cobblestone"); m.set(x, y, c + dz - 1, MC + "cobblestone")
    # passage
    for z in range(c + 3, c + R + 2):
        h = 3 if z > c + 12 else 4
        for x in range(c - 2, c + 3):
            for y in range(1, h + 3):
                if abs(x - c) <= 1 and y <= h:
                    m.set(x, y, z, None)
                elif z <= c + R:
                    m.set(x, y, z, (MC + "chiseled_stone_bricks" if (z + x) % 4 == 0 and y == 2 else mix(MOOR, x, y, z)) if abs(x - c) == 2 else mix(MOOR, x, y, z) if y == h + 1 else m.get(x, y, z))
            m.set(x, 0, z, MC + "stone" if (x + z) % 3 else MC + "andesite")
        if z % 5 == 0 and z < c + R - 2:
            m.set(c, h, z, d.lantern())
    for x in (c - 2, c + 2):
        for y in range(1, 6):
            m.set(x, y, c + R + 1, mix(MOOR, x, y, 0))
    for x in range(c - 3, c + 4):
        m.set(x, 5, c + R + 1, mix(MOOR, x, 5, 0)); m.set(x, 6, c + R + 1, mix(MOOR, x, 6, 1)) if abs(x - c) < 3 else None
    for x in (c - 1, c, c + 1):
        m.set(x, 4, c + R, MC + "chiseled_stone_bricks" if x == c else MC + "stone"); m.set(x, 4, c + R + 1, None)
    # chamber with a corbelled vault and three cells
    for x in range(c - 12, c + 13):
        for z in range(c - 12, c + 6):
            q = math.hypot(x - c, z - (c - 1))
            for y in range(1, 11):
                rr = 5.2 if y < 4 else 5.2 - (y - 3) * 0.75
                cell = (abs(z - (c - 1)) <= 2 and abs(x - c) <= 10 or abs(x - c) <= 2 and c - 11 <= z < c) and y <= 3
                if q <= rr or cell:
                    m.set(x, y, z, None)
                elif q <= rr + 1.5 or (abs(z - (c - 1)) <= 3 and abs(x - c) <= 11 or abs(x - c) <= 3 and c - 12 <= z < c) and y <= 4:
                    line(x, y, z)
            if q <= 5.2 or abs(z - (c - 1)) <= 2 and abs(x - c) <= 10 or abs(x - c) <= 2 and c - 11 <= z < c:
                m.set(x, 0, z, MC + "smooth_stone" if (x + z) % 2 else MC + "stone")
    zc = c - 1
    m.set(c, 1, zc, MC + "chiseled_stone_bricks"); m.set(c, 2, zc, campfire())
    for i in range(48):                                                   # spiral in the floor
        a, r = i * 0.32, 1.4 + i * 0.07
        x, z = int(round(c + r * math.cos(a))), int(round(zc + r * math.sin(a)))
        if (x, z) != (c, zc):
            m.set(x, 0, z, WHITE)
    for s in (-1, 1):
        x = c + 9 * s
        for z in (zc - 1, zc, zc + 1):
            m.set(x, 1, z, MC + "smooth_stone"); m.set(x + s, 1, z, chest("west" if s > 0 else "east") if z == zc else pot() if z < zc else SU + "urn")
        m.set(x, 2, zc, MC + "skeleton_skull[powered=false,rotation=%d]" % (4 if s > 0 else 12)); m.set(x, 2, zc + 1, GOLD); m.set(x, 2, zc - 1, MC + "candle[candles=2,lit=true,waterlogged=false]")
        m.set(c + 6 * s, 3, zc, d.lantern()) if m.get(c + 6 * s, 4, zc) != AIR else None
    for x in (c - 1, c, c + 1):
        m.set(x, 1, c - 10, MC + "smooth_stone"); m.set(x, 1, c - 11, chest() if x == c else MC + "gold_block" if x > c else MC + "raw_gold_block")
    m.set(c, 2, c - 10, MC + "skeleton_skull[powered=false,rotation=0]"); m.set(c - 1, 2, c - 10, pot()); m.set(c + 1, 2, c - 10, MC + "candle[candles=3,lit=true,waterlogged=false]")
    m.set(c, 3, c - 8, d.lantern()) if m.get(c, 4, c - 8) != AIR else None
    for x in (c - 1, c, c + 1):
        for z in range(c + R + 2, N + 8):
            m.set(x, 0, z, way(x, z))
    for s in (-1, 1):
        stone(m, c + 6 * s, N + 4, 2.4, 2, 5, 0)
        m.set(c + 3 * s, 1, N + 2, MC + "cobblestone"); m.set(c + 3 * s, 2, N + 2, campfire())
    return m, (c, 1, N + 7)


PIECES = {"wonder/giants_ring": giants_ring, "wonder/passage_grave": passage_grave, "capital/agora": agora, "capital/orchard": orchard, "capital/royal_hall": royal_hall, "capital/market": market,
          "capital/druids": druids, "capital/warriors": warriors}
PIECES.update({f"capital/{k}": (lambda k=k: corner(k)) for k in ("menhir", "fire", "well", "carved", "stacks")})


def save(pieces, walls_, base):
    """Writes city pieces, wonders and wall set of a capital below blueprints/rebuildrome/<base>; used by the capitals that follow, too."""
    import os
    here = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome", base))
    for sub in ("walls", "capital", "wonder"):
        os.makedirs(os.path.join(here, sub), exist_ok=True)
    want = sys.argv[1:]
    todo = {k: f for k, f in pieces.items() if not want or any(q in k for q in want)}
    write({k: f for k, f in todo.items() if not k.startswith("wonder/")}, base)
    for k, f in todo.items():
        if k.startswith("wonder/"):
            m, off = f()
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print(f"wrote {base}/{k} {m.sx}x{m.sy}x{m.sz}")
    if not want or "walls" in want:
        from gen_roma import clear_doors
        for k, (m, off) in walls_().items():
            clear_doors(m)
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print(f"wrote {base}/{k} {m.sx}x{m.sy}x{m.sz}")


if __name__ == "__main__":
    save(PIECES, murus_walls, "gallia")
