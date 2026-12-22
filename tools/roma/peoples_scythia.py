"""Levelled Scythian felt yurts (small tent of a herdsman … camp of a noble), the king's yurt and, as the great
monument, a royal kurgan with corbelled passage and burial chamber (after the Tsar's kurgan near Kerch).

    python3 tools/roma/peoples_scythia.py
"""
import math
from peoples_parts import *

SP, DO, OAK = MC + "spruce", MC + "dark_oak", MC + "oak"
POST = log("spruce", stripped=True)
EARTH = [MC + "coarse_dirt", MC + "dirt_path", MC + "dirt_path", MC + "packed_mud"]
STONES = [MC + "andesite", MC + "stone", MC + "cobblestone", MC + "andesite", MC + "polished_andesite"]
W = 19


def chalk(colour):
    """Felt with slabs to match: pale tones in chalk, strong dyes in kaolin."""
    return f"{NS}{colour}_{'kaolin' if colour in ('red', 'orange', 'yellow') else 'chalk'}"


# colour schemes: (wall felt, band A, band B, roof colour by ring from the eaves to the crown)
PLAIN = ("light_gray_wool", "brown_wool", "brown_wool", ("light_gray", "light_gray", "light_gray"))
FELT = ("white_wool", "brown_wool", "orange_wool", ("white", "light_gray", "white"))
FINE = ("white_wool", "red_wool", "orange_wool", ("red", "white", "white", "white", "orange"))
NOBLE = ("white_wool", "red_wool", "yellow_wool", ("red", "yellow", "white", "white", "white", "red"))
KING = ("white_wool", "red_wool", "yellow_wool", ("yellow", "red", "white", "white", "red", "white", "yellow"))


def yurt(m, cx, cz, R, scheme, y0=1, walls=3, face="south", rise=0.62, floor=None, door_wood="spruce", crown_gold=False):
    """Felt yurt: round wall with an ornamental band, smooth shallow dome (half-block steps), open crown over the
    hearth, lattice inside. Returns the height of the crown."""
    felt, a, b, rings = scheme
    cells = {}
    for x in range(cx - R - 1, cx + R + 2):
        for z in range(cz - R - 1, cz + R + 2):
            r = math.hypot(x - cx, z - cz)
            if r <= R + 0.5:
                cells[(x, z)] = r
    top0 = 2 * (y0 + walls)                                            # half blocks; the dome starts on the wall
    height = {p: top0 + 1 + int(round(2 * rise * (R + 0.5 - r) * (1.18 - 0.36 * (1 - r / (R + 0.5))))) for p, r in cells.items()}
    for (x, z), r in cells.items():
        inside = r <= R - 0.5
        m.set(x, y0 - 1, z, floor or f"{SP}_planks" if inside else MC + "coarse_dirt" if y0 == 1 else f"{SP}_planks")
        for y in range(y0, y0 + walls):
            if inside:
                m.set(x, y, z, None)
            elif y == y0 + walls - 1:
                m.set(x, y, z, MC + (a if (x + z) % 2 else b))
            else:
                m.set(x, y, z, MC + (felt if y > y0 or walls < 3 else ("brown_wool" if felt.startswith("light") else felt)))
        if r <= 1.05:                                                  # smoke hole
            continue
        low = min(height.get(q, top0 - 0) for q in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)))
        low = min(low, height[(x, z)] - 1)
        col = rings[min(len(rings) - 1, int((R + 0.5 - r) / (R + 0.5) * len(rings)))]
        for y in range(max(y0 + walls, low // 2), height[(x, z)] // 2 + 1):
            if 2 * (y + 1) <= height[(x, z)]:
                m.set(x, y, z, chalk(col))
            elif 2 * y + 1 == height[(x, z)]:
                m.set(x, y, z, sl(chalk(col)))
    crown = max(height[p] for p, r in cells.items() if 1.05 < r <= 2) // 2
    for dx, dz, f in ((0, -1, "south"), (0, 1, "north"), (-1, 0, "east"), (1, 0, "west")):   # crown ring
        m.set(cx + dx, crown, cz + dz, st(DO, f, "top"))
        m.set(cx + dx, crown + 1, cz + dz, MC + "gold_block" if crown_gold else sl(DO))
    # hearth
    m.set(cx, y0 - 1, cz, MC + "polished_andesite"); m.set(cx, y0, cz, campfire())
    # door frame, painted lintel, rolled felt
    dx, dz = STEP[face]
    ex, ez = cx + dx * R, cz + dz * R
    sx, sz = (1, 0) if dx == 0 else (0, 1)
    door(m, ex, y0, ez, door_wood, facing=face)
    m.set(ex, y0 + 2, ez, f"{DO}_log[axis={'x' if dx == 0 else 'z'}]")
    for s in (-1, 1):
        for q in range(2):
            m.set(ex + s * sx, y0 + q, ez + s * sz, MC + "stripped_dark_oak_log[axis=y]")
    # lattice (khana) inside the wall
    for (x, z), r in cells.items():
        if r <= R - 0.5:
            for f in ("south", "north", "west", "east"):
                qx, qz = x + STEP[f][0], z + STEP[f][1]
                if cells.get((qx, qz), 0) > R - 0.5 and abs((x - ex) * sx + (z - ez) * sz) + abs((x - ex) * dx + (z - ez) * dz) > 2:
                    put(m, x, y0 + 1, z, tr(OAK, OPP[f], "bottom", True))
                    break
    return crown


def rugs(m, cx, cz, R, y=1, colours=("red", "orange", "red", "brown")):
    for x in range(cx - R, cx + R + 1):
        for z in range(cz - R, cz + R + 1):
            r = math.hypot(x - cx, z - cz)
            if 1.2 < r <= R - 0.6 and free(m, x, y, z):
                edge = (x + z) % 4 == 0 and int(r) % 2
                m.set(x, y, z, MC + (("yellow" if edge else colours[int(r) % len(colours)]) + "_carpet"))


def furnish(m, cx, cz, R, y=1, level=2):
    """Women's side right, men's side left, chests of honour opposite the door."""
    back = cz - R + 1
    m.set(cx, y, back, chest()); m.set(cx - 1, y, back, barrel("south") if level < 4 else chest())
    m.set(cx + 1, y, back, pot())
    side = R - 1
    bed(m, cx - side, y, cz - 1, "red"); bed(m, cx + side, y, cz - 1, "orange" if level < 4 else "red")
    if R >= 4:
        m.set(cx - side, y, cz + 1, SU + "sack[open=false]"); m.set(cx + side, y, cz + 1, MC + "loom[facing=west]")
    if R >= 5:
        m.set(cx - 2, y, back + (1 if R == 5 else 0), MC + "fletching_table"); m.set(cx + 2, y, back + (1 if R == 5 else 0), SU + "urn")
        table(m, cx + 3, cz + 2, y, SP, chairs=("west",))
    if R >= 6:
        bed(m, cx - side + 1, y, cz - 3, "yellow"); bed(m, cx + side - 1, y, cz - 3, "red")
        m.set(cx - 3, y, cz + 3, barrel()); m.set(cx + side - 1, y, cz + 3, MC + "bookshelf" if level > 4 else barrel())


def hitching(m, x, z, n=3, axis="x", y=1):
    """Hitching rail with hay and a trough."""
    for i in range(n + 1):
        px, pz = (x + i, z) if axis == "x" else (x, z + i)
        if i in (0, n):
            m.set(px, y, pz, POST); m.set(px, y + 1, pz, fence(SP))
        else:
            m.set(px, y, pz, fence(SP))


def rack(m, x, z, y=1):
    """Drying rack: poles with hides and strips of meat."""
    for s in (0, 3):
        for q in range(3):
            m.set(x + s, y + q, z, fence(SP))
    for i in range(1, 3):
        m.set(x + i, y + 2, z, fence(SP))
        m.set(x + i, y + 1, z, tr(MC + ("mangrove" if i == 1 else "acacia"), "south", "top", True))


def wagon(m, x, z, colour="white", y=1):
    """Covered wagon (kibitka), 5 wide with wheels, 9 long, pole towards +z."""
    for zz in (z + 1, z + 5):
        for w, f in ((x, "west"), (x + 4, "east")):
            m.set(w, y, zz, tr(DO, f, "bottom", True))
        for w in (x + 1, x + 2, x + 3):
            m.set(w, y, zz, MC + "stripped_spruce_log[axis=x]")
    for zz in range(z, z + 7):
        for w in (x + 1, x + 2, x + 3):
            m.set(w, y + 1, zz, f"{SP}_planks") if zz in (z, z + 6) else m.set(w, y + 1, zz, sl(SP))
        for w in (x, x + 4):
            m.set(w, y + 1, zz, st(SP, "east" if w == x else "west", "top"))
        if zz < z + 6:
            m.set(x, y + 2, zz, MC + f"{colour}_wool"); m.set(x + 4, y + 2, zz, MC + f"{colour}_wool")
            m.set(x, y + 3, zz, sl(chalk(colour))); m.set(x + 4, y + 3, zz, sl(chalk(colour)))
            for w in (x + 1, x + 3):
                m.set(w, y + 3, zz, chalk(colour)); m.set(w, y + 4, zz, sl(chalk("red" if zz % 2 else colour)))
            m.set(x + 2, y + 4, zz, chalk("red" if zz % 2 else colour))
    for w in (x + 1, x + 2, x + 3):
        m.set(w, y + 2, z, MC + f"{colour}_wool"); m.set(w, y + 3, z, MC + f"{colour}_wool")
    m.set(x + 1, y + 2, z + 1, chest()); m.set(x + 3, y + 2, z + 1, barrel()); m.set(x + 2, y + 2, z + 3, MC + "red_carpet"); m.set(x + 2, y + 2, z + 4, MC + "red_carpet")
    m.set(x + 1, y + 2, z + 4, SU + "sack[open=false]"); m.set(x + 2, y + 3, z + 3, d.lantern())
    m.set(x + 2, y + 1, z + 7, fence(SP)); m.set(x + 2, y + 1, z + 8, fence(SP))


def standard(m, x, z, h=6, y=1, banner_=True):
    """Horse-tail standard with a gilded tip."""
    m.set(x, y, z, MC + "polished_andesite")
    for q in range(1, h):
        m.set(x, y + q, z, fence(DO))
    m.set(x, y + h, z, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    banner(m, x, y + h - 1, z - 1, "black", "north")
    if banner_:
        banner(m, x, y + h - 1, z + 1, "red", "south")


def corral(m, x0, z0, x1, z1, gate):
    ground(m, x0, z0, x1, z1, EARTH)
    yard_fence(m, x0, z0, x1, z1, SP, gap={gate}, post=log("spruce"))
    f = "south" if gate[1] in (z0, z1) else "west"
    m.set(gate[0], 1, gate[1], f"{SP}_fence_gate[facing={f},in_wall=false,open=false,powered=false]")
    m.set(x0 + 1, 1, z0 + 1, MC + "hay_block[axis=y]"); m.set(x1 - 1, 1, z0 + 1, MC + "water_cauldron[level=3]"); m.set(x0 + 2, 1, z0 + 1, SU + "fodder[layers=5]")


def camp(level):
    m = Model(W, 20, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    c = W // 2
    R, cz, scheme = {1: (3, 6, PLAIN), 2: (4, 6, FELT), 3: (5, 7, FINE), 4: (5, 7, NOBLE), 5: (6, 8, KING)}[level]
    cx = c if level < 4 else {4: c - 2, 5: c}[level]
    ground(m, c - 1, cz + R + 1, c + 1, W - 1, EARTH)
    for x in range(c - 5, c + 6):                                      # trodden ground before the door
        for z in range(cz + R, min(W - 1, cz + R + 4)):
            if (x * 5 + z * 3) % 7 < 4:
                m.set(x, 0, z, mix(EARTH, x, 0, z))
    if level <= 3:
        yurt(m, cx, cz, R, scheme, walls=2 if level == 1 else 3)
        furnish(m, cx, cz, R, 1, level); rugs(m, cx, cz, R, 1, ("brown", "orange") if level < 3 else ("red", "orange", "red", "brown"))
    if level == 1:
        rack(m, 14, 5); m.set(4, 1, 12, campfire()); m.set(3, 1, 12, log("spruce", "z")); m.set(5, 1, 13, log("spruce", "x"))
        hitching(m, 13, 11, 3); m.set(14, 1, 12, MC + "hay_block[axis=y]"); m.set(2, 1, 5, barrel()); m.set(3, 1, 5, SU + "sack[open=false]")
    elif level == 2:
        rack(m, 14, 3); rack(m, 14, 6); hitching(m, 1, 12, 4); m.set(2, 1, 13, MC + "hay_block[axis=x]"); m.set(4, 1, 13, SU + "fodder[layers=4]")
        m.set(14, 1, 12, campfire()); m.set(14, 0, 12, MC + "cobblestone"); m.set(13, 1, 13, log("spruce", "x")); m.set(15, 1, 11, log("spruce", "z")); m.set(16, 1, 13, barrel())
        for z in (4, 5, 6):
            m.set(1, 1, z, log("spruce", "x")); m.set(1, 2, z, log("spruce", "x")) if z < 6 else None
    elif level == 3:
        corral(m, 13, 13, 18, 18, (13, 15)); wagon(m, 0, 10, "light_gray")
        rack(m, 15, 2); m.set(2, 1, 2, barrel()); m.set(3, 1, 2, pot()); m.set(2, 1, 3, SU + "sack[open=false]")
    elif level == 4:
        # living yurt and kitchen yurt joined by a felt passage
        yurt(m, 15, 6, 3, FELT, face="south", walls=3); yurt(m, cx, cz, 5, scheme)
        m.set(12, 0, 6, f"{SP}_planks"); m.set(12, 1, 6, None); m.set(12, 2, 6, None)
        for z in (5, 7):
            m.set(12, 1, z, POST); m.set(12, 2, z, POST)
        furnish(m, cx, cz, 5, 1, 4); rugs(m, cx, cz, 5)
        m.set(cx + 4, 1, 6, None); m.set(cx + 4, 1, 7, None); m.set(cx + 4, 2, 6, None); m.set(cx + 5, 1, 6, None); m.set(cx + 5, 2, 6, None)
        bed(m, cx - 3, 1, 4, "orange")
        for x, z, b in ((14, 4, MC + "smoker[facing=south,lit=true]"), (15, 4, barrel()), (16, 4, pot()), (17, 5, SU + "sack[open=false]"), (17, 7, barrel())):
            m.set(x, 1, z, b)
        rugs(m, 15, 6, 3, 1, ("brown", "orange"))
        corral(m, 12, 12, 18, 18, (12, 15)); hitching(m, 1, 14, 4); m.set(2, 1, 15, MC + "hay_block[axis=x]"); m.set(3, 1, 15, SU + "fodder[layers=6]")
        standard(m, 3, 17, 5)
        m.set(6, 1, 14, MC + "polished_andesite"); m.set(6, 2, 14, campfire())
    else:
        # noble's yurt on a plank deck with an awning, standards, wagon and horse shelter
        for x in range(cx - 8, cx + 9):
            for z in range(cz - 7, cz + 8):
                if math.hypot(x - cx, z - cz) <= 7.7 and 0 <= x < W:
                    m.set(x, 0, z, f"{SP}_planks")
        crown = yurt(m, cx, cz, 6, scheme, crown_gold=True, door_wood="dark_oak", floor=f"{DO}_planks")
        furnish(m, cx, cz, 6, 1, 5); rugs(m, cx, cz, 6, 1, ("red", "yellow", "red", "orange", "brown"))
        for s in (-1, 1):                                              # awning on poles
            for q in (1, 2, 3):
                m.set(cx + 2 * s, q, cz + 9, fence(DO))
            standard(m, cx + 5 * s, W - 3, 6)
        for x in range(cx - 2, cx + 3):
            m.set(x, 4, cz + 7, chalk("red" if x % 2 else "yellow")); m.set(x, 4, cz + 8, sl(chalk("red" if x % 2 else "yellow"), "top")); m.set(x, 4, cz + 9, sl(chalk("red" if x % 2 else "yellow")))
            m.set(x, 0, cz + 8, f"{SP}_planks"); m.set(x, 0, cz + 9, f"{SP}_planks")
        m.set(cx, 3, cz + 8, d.lantern()); m.set(cx - 2, 1, cz + 7, SU + "urn"); m.set(cx + 2, 1, cz + 7, pot())
        for x, z in ((0, 1), (18, 1), (0, 0), (18, 0), (1, 0), (17, 0)):
            put(m, x, 1, z, barrel() if (x + z) % 2 else MC + "hay_block[axis=y]")
        hitching(m, 0, 13, 4, "z"); hitching(m, 18, 13, 4, "z")
        m.set(1, 1, 14, MC + "hay_block[axis=x]"); m.set(17, 1, 15, SU + "fodder[layers=6]"); m.set(17, 1, 14, MC + "water_cauldron[level=3]")
        for x in (cx - 3, cx + 3):
            m.set(x, 1, 18, MC + "polished_andesite"); m.set(x, 2, 18, campfire())
    return m, (c, 1, W - 2)


def tent(level):
    """Small yurt (13 × 13) for the gaps between the camps."""
    n, c = 13, 6
    m = Model(n, 16, n)
    m.fill(0, 0, 0, n - 1, 0, n - 1, GRASS)
    R, cz, scheme = {1: (3, 4, PLAIN), 2: (4, 5, FELT), 3: (4, 5, NOBLE)}[level]
    ground(m, c - 1, cz + R + 1, c + 1, n - 1, EARTH)
    yurt(m, c, cz, R, scheme, walls=2 if level == 1 else 3)
    furnish(m, c, cz, R, 1, level + 1); rugs(m, c, cz, R, 1, ("brown", "orange") if level < 3 else ("red", "orange", "red"))
    if level == 1:
        rack(m, 0, 9); m.set(9, 1, 9, campfire()); m.set(9, 0, 9, MC + "cobblestone"); m.set(10, 1, 10, log("spruce", "x"))
    elif level == 2:
        hitching(m, 9, 10, 3); m.set(10, 1, 11, MC + "hay_block[axis=x]"); m.set(2, 1, 10, barrel()); m.set(3, 1, 10, SU + "sack[open=false]")
    else:
        hitching(m, 0, 10, 3); m.set(1, 1, 11, MC + "hay_block[axis=x]"); standard(m, 9, 10, 5); m.set(11, 1, 10, MC + "polished_andesite"); m.set(11, 2, 10, campfire())
    return m, (c, 1, n - 2)


# ------------------------------------------------------------------------------------------------------- the king

def royal_yurt(level):
    WX, WZ = 29, 25
    m = Model(WX, 26, WZ)
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    c = WX // 2
    R = {1: 6, 2: 7, 3: 7, 4: 8, 5: 9}[level]
    cz = {1: 9, 2: 9, 3: 9, 4: 10, 5: 10}[level]
    y0 = 1 if level < 4 else 2
    scheme = {1: FELT, 2: FINE, 3: NOBLE, 4: NOBLE, 5: KING}[level]
    front = cz + R
    ground(m, c - 1, front + 1, c + 1, WZ - 1, EARTH)
    for x in range(c - 7, c + 8):
        for z in range(front, min(WZ, front + 6)):
            if (x * 5 + z * 3) % 7 < 5:
                m.set(x, 0, z, mix(EARTH, x, 0, z))
    if y0 == 2:                                                        # round timber platform with steps
        for x in range(WX):
            for z in range(WZ):
                r = math.hypot(x - c, z - cz)
                if r <= R + 1.6:
                    m.set(x, 0, z, MC + "coarse_dirt"); m.set(x, 1, z, f"{SP}_planks" if r <= R + 0.8 else log("spruce", stripped=True))
        for x in range(c - 2, c + 3):
            m.set(x, 1, front + 2, st(SP, "north")); m.set(x, 0, front + 3, f"{SP}_planks"); m.set(x, 1, front + 1, f"{SP}_planks")
    crown = yurt(m, c, cz, R, scheme, y0=y0, walls=3 if level < 4 else 4, crown_gold=level > 2, door_wood="dark_oak", floor=f"{DO}_planks", rise=0.62)
    # inside: throne of honour, gilded chests, weapons, sleeping places behind
    back = cz - R + 1
    m.set(c, y0, back, MC + "gold_block"); m.set(c, y0 + 1, back, st(DO, "north")); m.set(c, y0, back + 1, st(DO, "north"))
    m.set(c, y0 + 1, back + 1, None); banner(m, c, y0 + 2, back, "yellow", "south")
    for s in (-1, 1):
        m.set(c + s, y0, back, MC + "gold_block" if level > 2 else barrel()); m.set(c + s, y0 + 1, back, d.lantern(False)); banner(m, c + s, y0 + 2, back, "red", "south")
        m.set(c + 2 * s, y0, back + 1, chest()); m.set(c + 3 * s, y0, back + 1, SU + "urn")
        e = R - 1
        f = "west" if s > 0 else "east"
        bed(m, c + e * s, y0, cz - 1, "red"); m.set(c + e * s, y0, cz + 1, chest(f)); m.set(c + e * s, y0, cz + 2 if R > 6 else cz + 1, barrel())
        bed(m, c + (e - 1) * s, y0, cz - 3, "orange"); shelf(m, c + e * s, y0 + 2, cz, f)
        m.set(c + (e - 2) * s, y0, cz + 3, MC + ("fletching_table" if s < 0 else "loom[facing=north]"))
        if R >= 7:
            for z in (cz - 1, cz, cz + 1):
                m.set(c + 3 * s, y0, z, sl(SP, "top")); m.set(c + 4 * s, y0, z, st(SP, OPP[f]))
            m.set(c + 3 * s, y0 + 1, cz, MC + "candle[candles=3,lit=true,waterlogged=false]")
        if R >= 8:                                                     # carved posts carrying the crown
            for q in range(y0, crown + 1):
                put(m, c + 2 * s, q, cz - 2, MC + "stripped_dark_oak_log[axis=y]"); put(m, c + 2 * s, q, cz + 2, MC + "stripped_dark_oak_log[axis=y]")
                if q > y0 + 7:
                    break
            for z in (cz - 2, cz + 2):
                sconce(m, c + 2 * s, y0 + 2, z + 1, "south")
    rugs(m, c, cz, R, y0, ("red", "yellow", "red", "orange", "red", "brown"))
    # awning
    ay = y0 + 3
    if level >= 2:
        for x in range(c - 2, c + 3):
            k = chalk("red" if (x - c) % 2 else "yellow" if level > 2 else "orange")
            m.set(x, ay, front + 1, k); m.set(x, ay, front + 2, sl(k, "top")); m.set(x, ay, front + 3, sl(k))
        for s in (-1, 1):
            for q in range(1, ay):
                m.set(c + 2 * s, q, front + 3, fence(DO))
        m.set(c, ay - 1, front + 2, d.lantern())
    # standards and fires
    for s in (-1, 1):
        standard(m, c + 5 * s, min(front + 4, WZ - 3), 6 + level // 2)
        m.set(c + 3 * s, 1, WZ - 2, MC + "polished_andesite"); m.set(c + 3 * s, 2, WZ - 2, campfire())
    # side yurts of the household and guard
    sides = {1: (), 2: ((24, 20, 3),), 3: ((24, 20, 3), (4, 20, 3)), 4: ((24, 20, 3), (4, 20, 3)), 5: ((24, 20, 3), (4, 20, 3))}[level]
    for (x, z, r) in sides:
        face = "west" if x > c else "east"
        yurt(m, x, z, r, FINE if level > 3 else FELT, face=face)
        m.set(x, 1, z - 2, chest()); m.set(x + 1, 1, z - 2, barrel()); bed(m, x + (2 if x > c else -2), 1, z, "orange"); rugs(m, x, z, r, 1, ("brown", "orange"))
    if level == 1:
        hitching(m, 20, 18, 5); m.set(21, 1, 19, MC + "hay_block[axis=x]"); m.set(23, 1, 19, SU + "fodder[layers=5]"); rack(m, 3, 18); rack(m, 3, 21)
    elif level == 2:
        hitching(m, 2, 19, 5); m.set(3, 1, 20, MC + "hay_block[axis=x]"); m.set(5, 1, 20, SU + "fodder[layers=5]"); rack(m, 1, 4)
    if level >= 2:
        for z in range(2, 12, 3):
            m.set(27, 1, z, MC + "hay_block[axis=y]") if z % 2 else m.set(27, 1, z, barrel())
        rack(m, 0, 3)
    if level >= 3:                                                     # palisade with a skull gate
        for x in range(WX):
            for z in range(WZ):
                if (x in (0, WX - 1) and z >= 0) or z == 0 or (z == WZ - 1 and abs(x - c) > 3):
                    m.set(x, 1, z, log("spruce")); m.set(x, 2, z, log("spruce") if (x + z) % 2 else fence(SP))
        for s in (-1, 1):
            for q in range(1, 6):
                m.set(c + 3 * s, q, WZ - 1, log("dark_oak"))
            m.set(c + 3 * s, 6, WZ - 1, MC + "skeleton_skull[powered=false,rotation=8]")
        if level >= 4:
            for x in range(c - 4, c + 5):
                m.set(x, 5, WZ - 1, MC + "stripped_dark_oak_log[axis=x]")
            banner(m, c - 1, 4, WZ - 1, "red", "south"); banner(m, c + 1, 4, WZ - 1, "red", "south")
            for s in (-1, 1):
                m.set(c + s, 4, WZ - 1, None); m.set(c + 2 * s, 4, WZ - 1, st(DO, "west" if s < 0 else "east", "top"))
    return m, (c, 1, WZ - 2)


# ----------------------------------------------------------------------------------------------------- the kurgan

def great_kurgan():
    """Royal burial mound: stone kerb, corbelled passage, stepped-vault chamber with the king's gold, stone warriors."""
    WX = WZ = 33
    m = Model(WX, 22, WZ)
    c, oz, R, H = WX // 2, 14, 13.6, 12
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)

    def height(x, z):
        r = math.hypot(x - c, z - oz)
        return 0 if r > R else int(round(1 + (H - 1) * (0.5 * (0.5 + 0.5 * math.cos(math.pi * r / (R + 0.6))) + 0.5 * math.cos(math.pi / 2 * r / (R + 0.6)))))

    for x in range(WX):
        for z in range(WZ):
            h = height(x, z)
            for y in range(1, h + 1):
                m.set(x, y, z, GRASS if y == h else MC + ("dirt" if (x * 3 + y + z) % 5 else "coarse_dirt"))
            r = math.hypot(x - c, z - oz)
            if R - 1.0 < r <= R + 0.6:                                 # kerb of upright slabs
                m.set(x, 1, z, mix(STONES, x, 1, z)); m.set(x, 2, z, mix(STONES, x, 2, z) if (x + z) % 3 else wall(MC + "andesite")); m.set(x, 0, z, MC + "cobblestone")
            elif h and mix([0, 0, 1, 0], x, 5, z):
                put(m, x, h + 1, z, MC + mix(["short_grass", "short_grass", "fern", "poppy"], x, 1, z))
    # passage (dromos): 3 wide, corbelled in three steps, from the south kerb to the chamber
    z_in, z_out = oz + 5, oz + 14
    for z in range(z_in - 1, z_out + 1):
        for x in range(c - 4, c + 5):
            for y in range(1, 9):
                if abs(x - c) in (2, 3) and y <= 7 or y == 7 or (y == 8 and abs(x - c) < 2):
                    if z < z_out - 1 or y <= 6:
                        m.set(x, y, z, mix(STONES, x, y, z)) if abs(x - c) < 4 else None
        for y in range(1, 7):
            half = 1 if y <= 3 else 0
            for x in range(c - 1, c + 2):
                m.set(x, y, z, None if abs(x - c) <= half else mix(STONES, x, y, z))
            if y == 4:
                m.set(c - 1, y, z, st(MC + "andesite", "west", "top")); m.set(c + 1, y, z, st(MC + "andesite", "east", "top"))
        for x in range(c - 1, c + 2):
            m.set(x, 0, z, mix([MC + "polished_andesite", MC + "andesite"], x, 0, z))
        m.set(c, 6, z, MC + "andesite")
        if z % 4 == 0 and z < z_out - 1:
            m.set(c, 5, z, d.lantern())
    # portal
    for y in range(1, 9):
        for x in range(c - 4, c + 5):
            if abs(x - c) > 1 or y > 4:
                if y <= 8 - max(0, abs(x - c) - 2):
                    m.set(x, y, z_out - 1, MC + "polished_andesite" if abs(x - c) in (2,) or y == 5 else mix(STONES, x, y, z_out))
    m.set(c - 1, 4, z_out - 1, st(MC + "polished_andesite", "west", "top")); m.set(c + 1, 4, z_out - 1, st(MC + "polished_andesite", "east", "top")); m.set(c, 4, z_out - 1, None)
    for x in range(c - 4, c + 5):
        for y in range(1, 9):
            m.set(x, y, z_out, None)
    for x, y in ((c, 6), (c - 1, 7), (c + 1, 7), (c, 7)):
        m.set(x, y, z_out - 1, MC + "gold_block" if y == 7 and x == c else MC + "chiseled_stone_bricks")
    # chamber 7 × 7 with stepped vault
    for x in range(c - 5, c + 6):
        for z in range(oz - 5, oz + 6):
            for y in range(0, 11):
                k = max(abs(x - c), abs(z - oz))
                half = 3 if y <= 4 else 7 - y                           # 5→2, 6→1, 7→0
                if y == 0:
                    m.set(x, 0, z, MC + "polished_andesite" if k <= 3 else MC + "dirt")
                elif k <= half and half >= 0:
                    m.set(x, y, z, None)
                elif k <= max(half, 0) + 1 or (k == 4 and y <= 5):
                    m.set(x, y, z, mix(STONES, x, y, z) if y < 5 else MC + "stone_bricks")
    for x, z in ((c - 3, oz - 3), (c + 3, oz - 3), (c - 3, oz + 3), (c + 3, oz + 3)):
        for y in range(1, 5):
            m.set(x, y, z, MC + "stripped_dark_oak_log[axis=y]")
    for y in (1, 2, 3):
        m.set(c, y, oz + 4, None); m.set(c - 1, y, oz + 4, MC + "polished_andesite"); m.set(c + 1, y, oz + 4, MC + "polished_andesite")
    m.set(c, 4, oz + 4, MC + "chiseled_stone_bricks"); door(m, c, 1, oz + 4, "dark_oak"); m.set(c, 3, oz + 4, MC + "polished_andesite"); m.set(c, 0, oz + 4, MC + "polished_andesite")
    # the king on his bier, gold all round, a chariot horse beside him
    for z in (oz - 1, oz):
        m.set(c, 1, z, MC + "gold_block"); m.set(c, 2, z, MC + ("red_carpet" if z == oz else "yellow_carpet"))
    m.set(c, 1, oz - 2, st(DO, "north")); m.set(c, 2, oz - 2, MC + "skeleton_skull[powered=false,rotation=8]")
    for x, z, b in ((c - 2, oz - 3, chest()), (c - 1, oz - 3, MC + "gold_block"), (c + 1, oz - 3, SU + "urn"), (c + 2, oz - 3, chest()),
                    (c - 3, oz - 1, MC + "decorated_pot[cracked=false,facing=east,waterlogged=false]"), (c - 3, oz, SU + "urn"), (c + 3, oz - 1, MC + "decorated_pot[cracked=false,facing=west,waterlogged=false]"),
                    (c + 3, oz, MC + "gold_block"), (c + 3, oz + 1, barrel()), (c - 3, oz + 1, MC + "hay_block[axis=y]"), (c - 2, oz + 3, MC + "polished_andesite"), (c + 2, oz + 3, MC + "polished_andesite")):
        m.set(x, 1, z, b)
    m.set(c - 3, 2, oz + 1, MC + "skeleton_skull[powered=false,rotation=4]"); m.set(c - 2, 2, oz + 3, campfire()); m.set(c + 2, 2, oz + 3, campfire())
    banner(m, c - 1, 3, oz - 3, "red", "south"); banner(m, c + 1, 3, oz - 3, "red", "south"); banner(m, c, 3, oz - 3, "yellow", "south")
    m.set(c, 7, oz, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 6, oz, d.lantern())
    for z in range(oz + 1, oz + 4):
        m.set(c, 1, z, MC + "red_carpet")
    # summit: stone warrior (baba) on a stepped base with fire bowls
    t = height(c, oz)
    for x in range(c - 1, c + 2):
        for z in range(oz - 1, oz + 2):
            m.set(x, t + 1, z, MC + "polished_andesite" if x == c or z == oz else sl(MC + "polished_andesite"))
    stele(m, c, oz, t + 2, True)
    # ring of horsemen: skulls on stakes; avenue of stone warriors
    for i in range(20):
        a = 2 * math.pi * (i + 0.5) / 20
        x, z = c + round(math.cos(a) * 15.6), oz + round(math.sin(a) * 15.6)
        if 0 <= x < WX and 0 <= z < WZ and free(m, x, 1, z) and abs(x - c) > 5:
            for q in (1, 2):
                m.set(x, q, z, fence(DO))
            m.set(x, 3, z, MC + f"skeleton_skull[powered=false,rotation={int((math.degrees(a) + 90) / 22.5) % 16}]")
    for x in range(c - 3, c + 4):
        for z in range(z_out, WZ):
            m.set(x, 0, z, mix(EARTH + [MC + "andesite", MC + "polished_andesite"], x, 0, z))
    for z in (29, 32):
        for s in (-1, 1):
            stele(m, c + 5 * s, z, 1, False)
    for s in (-1, 1):
        standard(m, c + 8 * s, 31, 7); m.set(c + 3 * s, 1, 28, MC + "polished_andesite"); m.set(c + 3 * s, 2, 28, campfire())
    # offering altar and horse graves in the front corners
    for s in (-1, 1):
        x = c + 13 * s
        for dx in range(-2, 3):
            for z in range(27, 32):
                r = math.hypot(dx, z - 29)
                if r <= 2.4:
                    m.set(x + dx, 1, z, GRASS if r > 1 else MC + "coarse_dirt"); m.set(x + dx, 2, z, GRASS) if r < 1.2 else None
        m.set(x, 3, 29, wall(MC + "andesite")); m.set(x, 4, 29, MC + "skeleton_skull[powered=false,rotation=8]")
    return m, (c, 1, WZ - 2)


def stele(m, x, z, y, big):
    m.set(x, y, z, MC + "polished_andesite"); m.set(x, y + 1, z, MC + "chiseled_stone_bricks")
    if big:
        m.set(x, y + 2, z, MC + "polished_andesite")
        for s in (-1, 1):
            m.set(x + s, y + 1, z, st(MC + "andesite", "east" if s < 0 else "west", "top"))
            m.set(x + s, y, z, wall(MC + "andesite"))
        y += 1
    m.set(x, y + 2, z, wall(MC + "andesite")); m.set(x, y + 3, z, sl(MC + "polished_andesite"))


PIECES = {f"yurt{l}": (lambda l=l: camp(l)) for l in range(1, 6)}
PIECES.update({f"royal_yurt{l}": (lambda l=l: royal_yurt(l)) for l in range(1, 6)})
PIECES.update({f"tent{l}": (lambda l=l: tent(l)) for l in range(1, 4)})
PIECES["great_kurgan"] = great_kurgan

if __name__ == "__main__":
    write(PIECES, "scythia")
