"""Memphis, capital of the Egyptians (docs/systeme/hauptstaedte.md): the king's palace, the temple of Ptah, market, barracks,
house of life, the dockyard of the sacred barque, squares and shrines, the white walls, and the wonder of the world outside:
the great pyramid with its gallery and burial chamber, the queens' pyramids, the mortuary temple and the sphinx.

    python3 tools/roma/capital_aegyptus.py [name …]

Front = south (+z), anchor = front centre on the ground. Squares carry spots for the townspeople, see squares.py.
"""
import math, sys
from peoples_aegyptus import *
from squares import new, spot, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK

WHITE_LIME = [NS + "white_chalk", NS + "white_chalk", MC + "smooth_sandstone", NS + "white_chalk", MC + "calcite"]
GRANITE = [MC + "polished_granite", MC + "polished_granite", MC + "granite"]
YELLOW = NS + "yellow_kaolin"
CEDAR_LOG = NS + "stripped_cedar_log"
BRONZE = MC + "waxed_cut_copper"
SKY = MC + "blue_terracotta"
WATER = MC + "water[level=0]"


def pave(m, x0, z0, x1, z1, options=PAVE):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, 0, z, mix(options, x, 0, z))


def inlay(m, x0, z0, x1, z1, edge, field):
    """Floor with a coloured border and a chequered field."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = x in (x0, x1) or z in (z0, z1)
            m.set(x, 0, z, edge if e else field[(x + z) % len(field)])


def big_pillar(m, x, z, y0, y1, r=1):
    """Column as thick as a tree of the first world: five blocks in a cross, painted bands, an open papyrus flower on top."""
    ring = ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1))
    n = y1 - y0
    for y in range(y0, y1 + 1):
        k = y - y0
        b = CUT if k == 0 else RED if k == 1 else BLUE if k == n - 2 else YELLOW if k == n - 3 else GREEN if k == n - 1 else CARVED if k == n // 2 else SMOOTH
        for dx, dz in ring:
            m.set(x + dx, y, z + dz, b)
    for dx in (-1, 0, 1):                                                 # the flower
        for dz in (-1, 0, 1):
            m.set(x + dx, y1, z + dz, GREEN if dx and dz else BLUE)
    for dx, dz, f in ((2, 0, "west"), (-2, 0, "east"), (0, 2, "north"), (0, -2, "south")):
        for s in (-1, 0, 1):
            put(m, x + dx + (s if dz else 0), y1, z + dz + (s if dx else 0), st(NS + "green_kaolin", f, "top"))


def relief(m, x0, x1, z, y0, rows, step=-1, face="south"):
    """Rows of painted figures sunk into a wall: kings striding, gods with staffs, abstracted into colour."""
    for r in range(rows):
        y = y0 + r * 4
        for i, x in enumerate(range(x0, x1 + 1)):
            k = i % 4
            if k == 3:
                continue
            for dy, c in ((0, RED if k == 1 else None), (1, (YELLOW, RED, BLUE)[(i // 4 + r) % 3] if k < 2 else None), (2, BLUE if k == 1 else GREEN if k == 0 and (i // 4) % 2 else None)):
                if c and m.get(x, y + dy, z) in STONE + WHITE + [SMOOTH, CUT]:
                    m.set(x, y + dy, z, c)


KING = ["...YB...", "..YBBR..", "..YRR...", ".B.RR..Y", "..WWWWRY", ".RWYYW.Y", ".RWWWW.Y", "..YBBY.Y", "..WWWW.Y", "..W.WW.Y", "..R..R.Y", "..R..R.Y", ".RR.RR.Y"]
GOD = ["...GG...", "..BRRB..", "..BRRR..", "..BBB..Y", ".RGGGRRY", ".RGYYG.Y", ".R.GG..Y", "...BB..Y", "..BBBB.Y", "..B..B.Y", "..R..R.Y", "..R..R.Y", ".RR.RR.Y"]
FALCON = ["YY.........YY", ".YBB.....BBY.", "..BRB.Y.BRB..", "...BBYYYBB...", ".....GYG.....", "......G......"]


def picture(m, x0, y0, zs, rows, mirror=False):
    """Painted figure sunk into a wall; `zs` = planes to look for the wall in, outermost first."""
    colour = {"Y": YELLOW, "B": BLUE, "R": RED, "W": NS + "white_chalk", "G": GREEN}
    for r, row in enumerate(rows):
        y = y0 + len(rows) - 1 - r
        for i, ch in enumerate(row[::-1] if mirror else row):
            z = next((q for q in zs if m.get(x0 + i, y, q) != AIR), None)
            if ch != "." and z is not None and m.get(x0 + i, y, z) in STONE + WHITE + WHITE_LIME + [SMOOTH, CUT]:
                m.set(x0 + i, y, z, colour[ch])


def lion(m, x, z, look, y=1):
    """Lying lion on a plinth, longways along z."""
    dz = 1 if look == "south" else -1
    for k in range(-2, 3):
        m.set(x, y, z + k, CUT)
    m.set(x, y + 1, z - 2 * dz, st(SMOOTH, look)); m.set(x, y + 1, z - dz, SMOOTH); m.set(x, y + 1, z, SMOOTH); m.set(x, y + 1, z + dz, SMOOTH); m.set(x, y + 1, z + 2 * dz, sl(SMOOTH))
    m.set(x, y + 2, z - dz, sl(SMOOTH)); m.set(x, y + 2, z, sl(SMOOTH)); m.set(x, y + 2, z + dz, YELLOW); m.set(x, y + 3, z + dz, sl(SMOOTH))


def colossus(m, x, z, look="south", y=1, h=2):
    """Seated king of stone, nine blocks high, hands on his knees, with striped headcloth and beard."""
    s = 1 if look == "south" else -1
    def at(dx, dy, dz, b):
        m.set(x + dx, y + dy, z + dz * s, b)
    front, back = look, OPP[look]
    for dx in (-2, -1, 0, 1, 2):                                           # base and throne
        for dz in (-2, -1, 0, 1, 2, 3):
            at(dx, 0, dz, CUT)
    for dx in (-2, -1, 0, 1, 2):
        for dz in (-2, -1, 0):
            for dy in (1, 2):
                at(dx, dy, dz, SMOOTH if abs(dx) < 2 else CARVED if dy == 2 and dz == 0 else SMOOTH)
        at(dx, 3, -2, SMOOTH); at(dx, 4, -2, SMOOTH if abs(dx) < 2 else sl(SMOOTH))
    for dx in (-1, 1):                                                     # legs
        at(dx, 1, 2, SMOOTH); at(dx, 2, 2, SMOOTH); at(dx, 1, 3, sl(SMOOTH)); at(dx, 3, 1, SMOOTH); at(dx, 3, 2, st(SMOOTH, back)); at(dx, 3, 0, SMOOTH); at(dx, 2, 1, SMOOTH)
    at(0, 2, 1, SMOOTH); at(0, 3, 1, YELLOW); at(0, 3, 0, SMOOTH); at(0, 2, 2, BLUE); at(0, 1, 2, SMOOTH)
    for dy in (4, 5, 6):                                                   # body and arms
        for dx in (-1, 0, 1):
            at(dx, dy, -1, SMOOTH if dy < 6 else YELLOW if dx else BLUE); at(dx, dy, 0, SMOOTH if dy < 6 else BLUE if dx else YELLOW)
        at(-2, dy, -1, SMOOTH if dy > 4 else None); at(2, dy, -1, SMOOTH if dy > 4 else None)
    for dx in (-2, 2):
        at(dx, 4, 0, SMOOTH); at(dx, 4, 1, sl(SMOOTH)); at(dx, 5, 0, st(SMOOTH, back))
    for dy in (7, 8):                                                      # head with nemes
        for dx in (-1, 0, 1):
            for dz in (-1, 0):
                at(dx, dy, dz, YELLOW if (dx + dy + dz) % 2 else BLUE)
        at(0, dy, 0, MC + "smooth_red_sandstone")
    at(-1, 6, 0, BLUE); at(1, 6, 0, YELLOW)
    at(0, 7, 1, sl(YELLOW) if False else MC + "waxed_cut_copper_slab[type=bottom,waterlogged=false]")
    for dx in (-1, 0, 1):
        at(dx, 9, -1, sl(SMOOTH) if dx else YELLOW); at(dx, 9, 0, GOLD if dx == 0 else sl(SMOOTH))
    at(0, 10, 0, sl(BRONZE))


def standard(m, x, z, h, colour, y=1):
    for q in range(h):
        m.set(x, y + q, z, CEDAR_LOG + "[axis=y]")
    m.set(x, y + h, z, GOLD)
    for q in range(3):
        m.set(x, y + h - 1 - q, z + 1, f"{MC}{colour}_wall_banner[facing=south]") if q == 0 else None


# ------------------------------------------------------------------ squares

def agora():
    """Square before palace and temple: a long pool of lotus, two obelisks, colossi of the king, stalls under sails, palms."""
    n = 35
    m = new(n, 20, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            r = max(abs(x - c), abs(z - c))
            m.set(x, 0, z, CUT if r == c else BLUE if r == c - 2 else SMOOTH if r == c - 1 else mix(PAVE, x, 0, z) if (x - c) % 6 and (z - c) % 6 else CUT)
    for x in range(c - 9, c + 10):                                         # pool
        for z in range(c - 2, c + 3):
            e = abs(x - c) == 9 or abs(z - c) == 2
            m.set(x, 0, z, CUT if e else WATER)
            if e:
                m.set(x, 1, z, sl(SMOOTH) if (x + z) % 4 else None)
            elif mix([0, 1, 0, 0, 1], x, 4, z):
                m.set(x, 1, z, MC + "lily_pad")
    for s in (-1, 1):
        m.set(c + 9 * s, 1, c, None); spot(m, WET, c + 10 * s, 1, c, "west" if s > 0 else "east")
        obelisk(m, c + 12 * s, c, 15)
        for x in (c - 5, c + 5):
            sit(m, x, 1, c + 4 * s, "north" if s > 0 else "south", SMOOTH); sit(m, x + 1, 1, c + 4 * s, "north" if s > 0 else "south", SMOOTH)
            for q in (0, 1):
                spot(m, SIT, x + q, 1, c + 4 * s, "north" if s > 0 else "south")
        for z in (5, n - 6):
            palm(m, c + 15 * s, z, h=8, lean=-s, soil=MC + "coarse_dirt")
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                put(m, c + 15 * s + dx, 1, z + dz, sl(SMOOTH))
    for s in (-1, 1):                                                      # the king, twice, looking down the square
        colossus(m, c + 6 * s, 4)
        spot(m, VIEW, c + 6 * s, 1, 10, "north")
    for i, x in enumerate((c - 11, c - 4, c + 4, c + 11)):                 # stalls on the south side
        z = n - 7
        cloth = ["white", "light_blue"] if i % 2 else ["white", "yellow"]
        canopy(m, x - 2, z - 1, x + 2, z + 1, 1, cloth, PALM, h=4)
        for k in (-1, 0, 1):
            m.set(x + k, 1, z, MC + "barrel[facing=up,open=false]" if k else SU + "sack[open=false]")
        put(m, x - 1, 2, z, [pot(), SU + "urn", MC + "melon", MC + "honeycomb_block"][i]); put(m, x + 1, 2, z, [MC + "hay_block[axis=y]", pot(), pot(), SU + "urn"][i])
        spot(m, SELL, x, 1, z - 1, "south"); spot(m, BUY, x, 1, z + 2, "north")
    for x, z in ((c - 8, c - 8), (c + 8, c - 8), (c - 8, c + 7), (c + 8, c + 7)):
        m.set(x, 1, z, CUT); m.set(x, 2, z, campfire())
        spot(m, TALK, x + (2 if x < c else -2), 1, z, "west" if x < c else "east")
    spot(m, PLAY, c, 1, c + 8, "south")
    return m, (c, 1, n - 1)


def lake():
    """Sacred lake of the temple: steps down to the water on two sides, tamarisks, a little barque."""
    WX, WZ = 21, 17
    m = new(WX, 11, WZ)
    c = WX // 2
    pave(m, 0, 0, WX - 1, WZ - 1)
    for x in range(3, WX - 3):
        for z in range(3, WZ - 3):
            m.set(x, 0, z, WATER)
            if mix([0, 0, 1, 0, 0], x, 9, z) and not (7 < x < 13):
                m.set(x, 1, z, MC + "lily_pad")
    for x in range(2, WX - 2):
        for z in (2, WZ - 3):
            m.set(x, 0, z, CUT)
    for z in range(2, WZ - 2):
        for x in (2, WX - 3):
            m.set(x, 0, z, BLUE)
    for k in (-3, -2, -1, 0, 1, 2, 3):                                      # barque
        m.set(c + k, 1, 8, f"{PALM}_planks" if abs(k) < 3 else st(PALM, "west" if k < 0 else "east", "top"))
        if abs(k) < 2:
            for dz in (-1, 1):
                m.set(c + k, 1, 8 + dz, sl(PALM))
    m.set(c - 4, 2, 8, st(PALM, "west", "top")); m.set(c + 4, 2, 8, st(PALM, "east", "top")); m.set(c, 2, 8, fence(PALM)); m.set(c, 3, 8, fence(PALM)); m.set(c, 4, 8, MC + "white_wool"); m.set(c, 3, 9, MC + "white_wool"); m.set(c, 2, 9, None)
    m.set(c, 3, 9, None)
    for x, z in ((1, 1), (WX - 2, 1), (1, WZ - 2), (WX - 2, WZ - 2)):
        palm(m, x, z, h=7, lean=1 if x < c else -1)
    for x in (5, 9, 13):
        sit(m, x, 1, WZ - 2, "north", SMOOTH); spot(m, SIT, x, 1, WZ - 2, "north")
        sit(m, x, 1, 1, "south", SMOOTH); spot(m, SIT, x, 1, 1, "south")
    spot(m, WET, c, 1, WZ - 3, "north"); spot(m, VIEW, 1, 1, 8, "east"); spot(m, PRAY, WX - 2, 1, 8, "west")
    return m, (c, 1, WZ - 1)


def garden_court():
    """Garden after the paintings of Thebes: a pool in the middle, rows of palms and pomegranates, vines on a pergola."""
    n = 17
    m = new(n, 12, n)
    c = n // 2
    pave(m, 0, 0, n - 1, n - 1, YARD)
    for x in range(c - 3, c + 4):
        for z in range(c - 3, c + 4):
            e = abs(x - c) == 3 or abs(z - c) == 3
            m.set(x, 0, z, CUT if e else WATER)
            if not e and mix([0, 1, 0], x, 2, z):
                m.set(x, 1, z, MC + "lily_pad")
    for x, z in ((1, 1), (n - 2, 1), (1, n - 2), (n - 2, n - 2)):
        palm(m, x, z, h=7)
    for x in range(2, n - 2):
        for z in (2, n - 3):
            if abs(x - c) > 1:
                m.set(x, 0, z, MC + "grass_block[snowy=false]"); m.set(x, 1, z, [MC + "red_tulip", MC + "oxeye_daisy", MC + "cornflower", MC + "short_grass"][(x * 3 + z) % 4])
    for z in range(4, n - 4):                                               # beds along the sides
        for x in (2, n - 3):
            m.set(x, 0, z, MC + "grass_block[snowy=false]"); m.set(x, 1, z, MC + "flowering_azalea" if z % 3 == 1 else MC + "white_tulip")
    pergola(m, c - 2, 0, c + 2, 1, PALM, y=4)
    for x in (c - 1, c, c + 1):
        sit(m, x, 1, 0, "south", PALM); spot(m, SIT, x, 1, 0, "south")
    spot(m, VIEW, c - 5, 1, c, "east"); spot(m, WET, c + 4, 1, c, "west"); spot(m, PLAY, c, 1, n - 2, "south"); spot(m, TALK, c + 5, 1, c + 5, "west")
    return m, (c, 1, n - 1)


def small(kind):
    """Little squares between the houses: well, obelisk, statue, bread oven, shrine of a god."""
    n = 7
    m = new(n, 13, n)
    c = n // 2
    pave(m, 0, 0, n - 1, n - 1)
    if kind == "well":
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m.set(c + dx, 0, c + dz, CUT); m.set(c + dx, 1, c + dz, SMOOTH if dx == 0 or dz == 0 else sl(SMOOTH))
        m.set(c, 0, c, WATER); m.set(c, 1, c, None)
        for s in (-1, 1):
            for y in (2, 3):
                m.set(c + s, y, c, fence(PALM))
            m.set(c + s, 4, c, f"{CEDAR_LOG}[axis=x]")
        m.set(c, 4, c, f"{CEDAR_LOG}[axis=x]"); m.set(c, 3, c, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 2, c, MC + "cauldron")
        jars(m, [(0, 0), (6, 0)]); spot(m, WET, c, 1, c + 2, "north"); spot(m, WET, c + 2, 1, c, "west"); spot(m, TALK, 0, 1, c + 2, "east")
    elif kind == "obelisk":
        obelisk(m, c, c, 9)
        for x, z in ((0, 0), (6, 0), (0, 6), (6, 6)):
            m.set(x, 1, z, CUT); m.set(x, 2, z, campfire() if z else pot())
        spot(m, VIEW, c, 1, 6, "north"); spot(m, TALK, 6, 1, c, "west")
    elif kind == "statue":                                                  # walking god with staff and disc
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m.set(c + dx, 1, c + dz, CUT)
        m.set(c, 2, c, SMOOTH); m.set(c, 3, c, SMOOTH); m.set(c, 4, c, BLUE); m.set(c, 5, c, MC + "smooth_red_sandstone"); m.set(c, 6, c, YELLOW); m.set(c, 7, c, GOLD)
        m.set(c - 1, 4, c, st(SMOOTH, "east", "top")); m.set(c + 1, 4, c, st(SMOOTH, "west", "top")); m.set(c, 2, c + 1, sl(SMOOTH))
        for y in (2, 3, 4, 5):
            m.set(c + 1, y, c + 1, fence(PALM))
        for x in (1, 5):
            sit(m, x, 1, 6, "south", SMOOTH); spot(m, SIT, x, 1, 6, "south")
        spot(m, PRAY, c, 1, 6, "north"); m.set(c, 1, 5, pot()); m.set(0, 1, 0, MC + "terracotta"); m.set(0, 2, 0, MC + "fern"); m.set(6, 1, 0, MC + "terracotta"); m.set(6, 2, 0, MC + "fern")
    elif kind == "oven":
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m.set(c + dx, 1, 2 + dz, MC + "mud_bricks")
                m.set(c + dx, 2, 2 + dz, MC + "mud_bricks" if dx == 0 and dz == 0 else sl(MC + "mud_brick"))
        m.set(c, 1, 3, MC + "furnace[facing=south,lit=true]"); m.set(c, 3, 2, campfire()); m.set(0, 1, 1, MC + "hay_block[axis=y]"); m.set(0, 1, 2, SU + "sack[open=false]"); m.set(6, 1, 1, barrel()); m.set(6, 1, 2, pot())
        table(m, 1, 5, 1, PALM); spot(m, SELL, c, 1, 4, "south"); spot(m, BUY, c, 1, 6, "north"); spot(m, SIT, 0, 1, 5, "east")
    else:                                                                   # shrine
        for x in range(1, 6):
            for z in range(0, 4):
                e = x in (1, 5) or z == 0
                for y in (1, 2, 3, 4):
                    m.set(x, y, z, (mix(WHITE, x, y, z) if y != 3 else [RED, SMOOTH, BLUE][(x + z) % 3]) if e else None)
                m.set(x, 5, z, CUT if e else SMOOTH)
        cornice(m, 1, 0, 5, 3, 5); m.set(c, 1, 1, CUT); m.set(c, 2, 1, GOLD); m.set(c, 3, 1, st(BRONZE, "south")); m.set(2, 1, 1, pot()); m.set(4, 1, 1, pot()); m.set(c, 4, 2, d.lantern())
        for s in (-1, 1):
            for y in (1, 2, 3, 4):
                m.set(c + 2 * s, y, 3, RED if y % 2 else SMOOTH)
            m.set(c + 3 * s, 1, 5, campfire())
        spot(m, PRAY, c, 1, 4, "north"); spot(m, PRAY, c + 1, 1, 5, "north"); spot(m, VIEW, 1, 1, 6, "north")
    return m, (c, 1, n - 1)


# ------------------------------------------------------------------ the king's palace

def great_palace():
    """The palace of the pharaoh: pylon with flag masts, a court with colonnades and pools, the throne hall with its raised
    nave, on both sides two floors of rooms (council, archive, treasury; bath, kitchen, bedchambers) and roof gardens."""
    WX, WZ = 51, 49
    m = Model(WX, 32, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    pave(m, 1, 1, WX - 2, WZ - 1)
    S = E3
    # ---- side wings, two floors, z 2..23
    for s in (-1, 1):
        x0, x1 = (2, 13) if s < 0 else (WX - 14, WX - 3)
        a = cube(m, S, x0, 2, x1, 23, 1, 5, ceiling=False)
        b = cube(m, S, x0, 2, x1, 23, a, 4, ceiling=False)
        cornice(m, x0, 2, x1, 23, b - 1, colours=[BLUE, SMOOTH, RED, SMOOTH])
        frieze(m, x0, 2, x1, 23, 1, [RED]); frieze(m, x0, 2, x1, 23, 5, [BLUE, WHITE[0], GREEN, WHITE[0]])
        parapet(m, S, x0, 2, x1, 23, b, horns=False)
        out = x0 if s < 0 else x1
        inn = x1 if s < 0 else x0
        for z in (4, 8, 12, 16, 20):
            slit(m, out, 4, z); slit(m, out, a + 2, z)
        for x in range(x0 + 2, x1 - 1, 3):
            slit(m, x, 4, 2); slit(m, x, a + 2, 2)
            window(m, x, a + 1, 23, "south", PALM)
        # rooms below: three behind each other, doors in a row beside the inner wall
        for z in (9, 16):
            for x in range(x0 + 1, x1):
                for y in range(1, 6):
                    m.set(x, y, z, mix(WHITE, x, y, z))
            door(m, inn + s * 2, 1, z, WOOD)
        for z in (8, 15):                                                    # rooms above
            for x in range(x0 + 1, x1):
                for y in range(a, a + 4):
                    m.set(x, y, z, mix(WHITE, x, y, z))
            door(m, inn + s * 2, a, z, WOOD)
        for zc in (5, 12, 19):
            for x in (x0 + 3, x1 - 3):
                m.set(x, 5, zc, d.lantern()); m.set(x, a + 3, zc, d.lantern())
        # stairs to the upper floor: along the outer wall of the southern room, 2 wide, with a landing
        hx = x0 + 1 if s < 0 else x1 - 2
        for i in range(6):
            for w in (0, 1):
                z = 22 - i
                m.set(hx + w, 1 + i, z, st(SMOOTH, "north"))
                for q in range(1, 1 + i):
                    m.set(hx + w, q, z, SMOOTH)
                for q in range(1, 5):
                    if 1 + i + q <= a + 2:
                        m.set(hx + w, 1 + i + q, z, None)
        for w in (0, 1):                                                     # opening in the floor
            for z in range(18, 23):
                m.set(hx + w, a - 1, z, None) if z > 17 else None
            m.set(hx + w, a - 1, 17, st(SMOOTH, "north"))
        m.set(hx, 5, 18, st(SMOOTH, "north")); m.set(hx + 1, 5, 18, st(SMOOTH, "north"))
        for z in range(18, 23):                                              # rail
            put(m, hx + (2 if s < 0 else -1), a, z, fence(PALM))
        ladder(m, inn + s * 1, 3, a, b - 1, "south"); m.set(inn + s * 1, b - 1, 3, tr(PALM, "south", "top"))
        m.set(inn + s, a, 4, None)
    # west: council, archive of the scribes, treasury; above bedchambers
    x0, x1 = 3, 12
    inlay(m, x0, 17, x1, 22, BLUE, [SMOOTH, CUT]); inlay(m, x0, 10, x1, 15, RED, [SMOOTH, CUT]); inlay(m, x0, 3, x1, 8, YELLOW, [SMOOTH, CUT])
    for x in range(7, 11):                                                   # council table with chairs
        m.set(x, 1, 19, f"{PALM}_planks"); m.set(x, 1, 20, f"{PALM}_planks"); m.set(x, 2, 19, MC + ("yellow_carpet" if x % 2 else "white_carpet")); m.set(x, 2, 20, MC + ("white_carpet" if x % 2 else "yellow_carpet"))
        m.set(x, 1, 18, st(PALM, "north")); m.set(x, 1, 21, st(PALM, "south"))
    m.set(8, 2, 19, SU + "urn"); m.set(9, 2, 20, SU + "candle_holder[candles=3,face=floor,facing=south,lit=true,waterlogged=false]")
    for x in range(3, 10):                                                   # archive
        for y in (1, 2, 3):
            m.set(x, y, 10, MC + "bookshelf" if (x + y) % 5 else MC + "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=false,slot_3_occupied=true,slot_4_occupied=true,slot_5_occupied=true]")
    for x in (4, 7):
        m.set(x, 1, 13, MC + "lectern[facing=north,has_book=false,powered=false]"); m.set(x, 1, 14, st(PALM, "south"))
    m.set(3, 1, 15, chest("east")); m.set(3, 1, 13, pot()); m.set(9, 1, 15, MC + "cartography_table")
    for i, (x, z) in enumerate(((3, 3), (4, 3), (5, 3), (6, 3), (7, 3), (3, 4), (3, 5), (3, 6), (8, 3), (4, 7), (3, 7))):                  # treasury
        m.set(x, 1, z, [GOLD, chest("south"), GOLD, MC + "lapis_block", chest("south"), SU + "urn", GOLD, chest("east"), BRONZE, pot(), MC + "raw_gold_block"][i])
    m.set(3, 2, 3, GOLD); m.set(5, 2, 3, SU + "urn"); m.set(3, 2, 6, pot())
    # east: kitchen, bath, store; above rooms of the queen
    x0, x1 = WX - 13, WX - 4
    inlay(m, x0, 17, x1, 22, RED, [SMOOTH, CUT]); inlay(m, x0, 10, x1, 15, BLUE, [SMOOTH, CUT]); inlay(m, x0, 3, x1, 8, CUT, [SMOOTH, MC + "packed_mud"])
    for i, x in enumerate(range(x0 + 1, x0 + 6)):
        m.set(x, 1, 22, [MC + "furnace[facing=north,lit=true]", MC + "smoker[facing=north,lit=true]", MC + "crafting_table", MC + "water_cauldron[level=3]", barrel()][i])
    m.set(x0 + 1, 2, 22, sl(MC + "mud_brick")); m.set(x0 + 2, 2, 22, sl(MC + "mud_brick")); table(m, x0 + 4, 19, 1, PALM); jars(m, [(x0 + 5, 17), (x0 + 6, 17), (x0 + 4, 17)])
    for x in range(x0 + 2, x0 + 8):                                          # bath sunk into the floor
        for z in (12, 13, 14):
            m.set(x, 0, z, WATER)
    for x in range(x0 + 1, x0 + 9):
        for z in (11, 15):
            m.set(x, 0, z, BLUE)
    m.set(x0 + 9, 1, 10, pot()); m.set(x0 + 9, 1, 15, MC + "white_wool"); m.set(x0 + 9, 1, 14, MC + "light_blue_wool"); m.set(x0 + 4, 1, 10, st(SMOOTH, "north")); m.set(x0 + 5, 1, 10, st(SMOOTH, "north"))
    jars(m, [(x, 3) for x in range(x0 + 3, x1 + 1)]); jars(m, [(x1, z) for z in range(4, 8)]); m.set(x0 + 5, 1, 6, MC + "hay_block[axis=y]"); m.set(x0 + 6, 1, 6, SU + "sack[open=false]"); m.set(x0 + 6, 1, 7, SU + "sack[open=false]"); m.set(x0 + 5, 1, 7, barrel())
    a = 7
    for s, (x0, x1) in ((-1, (3, 12)), (1, (WX - 13, WX - 4))):              # upper rooms
        inn = x1 if s < 0 else x0
        o = x0 if s < 0 else x1
        i = 1 if s < 0 else -1
        for k, z in enumerate((3, 10)):
            beds(m, S, [(o + i, z), (o + 3 * i, z)], a); m.set(o + 2 * i, a, z, chest()); m.set(o + 5 * i, a, z, MC + "bookshelf"); m.set(o + 6 * i, a, z, pot())
            rug(m, min(o + 2 * i, o + 6 * i), z + 2, max(o + 2 * i, o + 6 * i), z + 3, a, "light_blue" if s < 0 else "red", "white"); palm_pot(m, o, a, z + 4)
        table(m, o + 5 * i, 19, a, PALM); m.set(o + 7 * i, a, 22, MC + "loom[facing=north]"); m.set(o + 6 * i, a, 22, SU + "urn"); m.set(o + 5 * i, a, 22, chest("north"))
    # painted partitions: red foot, white plaster, a frieze of lotus colours below the ceiling; hangings beside the doors
    for s, (xa, xb) in ((-1, (3, 12)), (1, (WX - 13, WX - 4))):
        for y0, hh in ((1, 5), (a, 4)):
            for z in (9, 16) if y0 == 1 else (9, 15):
                for x in range(xa, xb + 1):
                    for y in range(y0, y0 + hh):
                        if m.get(x, y, z).split("[")[0] in WHITE_LIME + WHITE + [SMOOTH, CUT, RED]:
                            m.set(x, y, z, RED if y == y0 else [BLUE, YELLOW, RED, YELLOW][x % 4] if y == y0 + hh - 1 else NS + "white_chalk")
        for z, col in ((17, "yellow"), (15, "light_blue"), (10, "red"), (8, "yellow")):
            for x in (xa + 2, xb - 2):
                if m.get(x, 3, z) == AIR and m.get(x, 3, z + (-1 if z in (17, 10) else 1)) not in (AIR,) and z != 10:
                    m.set(x, 3, z, f"{MC}{col}_wall_banner[facing={'south' if z in (17, 10) else 'north'}]")
    for i, (x, z) in enumerate(((8, 5), (9, 5), (8, 6), (9, 6), (10, 6), (9, 7), (10, 5), (11, 3), (12, 3), (12, 4), (11, 8), (12, 8))):              # the hoard: heaped gold, vessels, tribute
        m.set(x, 1, z, [GOLD, MC + "raw_gold_block", MC + "raw_gold_block", GOLD, BRONZE, MC + "raw_copper_block", MC + "lapis_block", chest("south"), GOLD, SU + "urn", barrel(), SU + "sack[open=false]"][i])
    m.set(9, 2, 6, MC + "raw_gold_block"); m.set(8, 2, 5, SU + "urn"); m.set(9, 2, 5, MC + "bell[attachment=floor,facing=south,powered=false]"); m.set(12, 2, 3, pot()); m.set(10, 2, 6, sl(MC + "waxed_cut_copper"))
    m.set(12, 1, 22, SU + "urn"); m.set(12, 1, 17, CUT); m.set(12, 2, 17, SU + "candle_holder[candles=4,face=floor,facing=south,lit=true,waterlogged=false]"); m.set(11, 1, 22, chest("north")); rug(m, 6, 18, 11, 21, 1, "red", "yellow")
    for x in range(7, 11):                                                   # the rug lies under the table, not in it
        m.set(x, 1, 19, f"{PALM}_planks"); m.set(x, 1, 20, f"{PALM}_planks"); m.set(x, 1, 18, st(PALM, "north")); m.set(x, 1, 21, st(PALM, "south"))
    # ---- throne hall, z 2..23, x 14..36: aisles 9 high, nave 13
    X0, X1 = 14, WX - 15
    H, N = 9, 14
    for x in range(X0, X1 + 1):
        for z in range(2, 24):
            e = z in (2, 23)
            nave = abs(x - c) <= 5
            top = N if nave else H
            for y in range(1, top):
                wallish = e or (abs(x - c) == 5 and y >= H)
                m.set(x, y, z, mix(WHITE, x, y, z) if wallish else (m.get(x, y, z) if x in (X0, X1) and False else None))
            m.set(x, top, z, CUT if e or abs(x - c) == 5 or x in (X0, X1) else SKY if (x * 5 + z * 3) % 7 else GOLD)
            m.set(x, top + 1, z, SMOOTH)
    for x in (X0 - 1, X1 + 1):                                               # inner walls of the wings close the hall
        for z in range(2, 24):
            for y in range(1, H + 1):
                m.set(x, y, z, mix(WHITE, x, y, z))
    for x in range(c - 4, c + 5):                                            # light from above
        for z in (2, 23):
            if (x - c) % 2:
                slit(m, x, H + 2, z); slit(m, x, H + 3, z) if False else None
    for z in range(4, 23, 2):
        for x in (c - 5, c + 5):
            slit(m, x, H + 2, z)
            m.set(x, H + 3, z, BLUE if z % 4 else RED)
    inlay(m, X0, 3, X1, 22, BLUE, [SMOOTH, CUT])
    for z in range(3, 23):
        for x in range(c - 1, c + 2):
            m.set(x, 0, z, YELLOW if x == c else BLUE)
            if z > 8:
                m.set(x, 1, z, MC + ("yellow_carpet" if x == c else "blue_carpet"))
    for z in (11, 15, 19):
        for s in (-1, 1):
            big_pillar(m, c + 5 * s, z, 1, H - 1)
            lotus_pillar(m, c + 9 * s, z, 1, H - 1)
            sconce(m, c + 11 * s, 4, z + 2, "east" if s < 0 else "west")
    for x in range(X0, X1 + 1):
        for y in (1, 4, 5, 8):
            for z in (2, 23):
                if m.get(x, y, z) in WHITE:
                    m.set(x, y, z, RED if y == 1 else BLUE if y == 8 else m.get(x, y, z))
    relief(m, X0 + 1, c - 5, 2, 3, 1); relief(m, c + 5, X1 - 1, 2, 3, 1)
    for s in (-1, 1):                                                        # doors into the wings
        w = c + 12 * s if False else (X0 - 1 if s < 0 else X1 + 1)
        for z in (19,):
            door(m, w, 1, z, WOOD, facing="east" if s < 0 else "west")
            m.set(w, 3, z, GOLD)
    # dais of three steps, throne of gold between two lions, winged disc above
    for x in range(c - 4, c + 5):
        for z in range(3, 9):
            m.set(x, 1, z, SMOOTH if z < 8 else st(SMOOTH, "north"))
            if abs(x - c) < 4 and z < 7:
                m.set(x, 2, z, CUT if z < 6 else st(SMOOTH, "north"))
    for z in range(3, 8):
        for x in (c - 4, c + 4):
            m.set(x, 1, z, BLUE)
    for z in (6, 7, 8):
        for x in (c - 1, c, c + 1):
            put(m, x, 2 if z > 6 else 3, z, None)
    m.set(c, 3, 4, st(BRONZE, "north")); m.set(c, 3, 3, GOLD); m.set(c, 4, 3, GOLD); m.set(c, 5, 3, MC + "lapis_block"); m.set(c, 6, 3, GOLD)
    for s in (-1, 1):
        m.set(c + s, 3, 3, GOLD); m.set(c + s, 4, 3, BLUE); m.set(c + s, 5, 3, sl(BRONZE)); m.set(c + s, 3, 4, GOLD if False else st(BRONZE, "west" if s > 0 else "east", "top"))
        lion(m, c + 3 * s, 5, "south", y=2) if False else None
        m.set(c + 3 * s, 3, 5, campfire()); m.set(c + 3 * s, 3, 3, CUT); m.set(c + 3 * s, 4, 3, SU + "urn")
        for k, col in enumerate((GOLD, BLUE, YELLOW, RED)):
            m.set(c + s * (k + 1), 8, 2, col)
        banner(m, c + 3 * s, 7, 3, "light_blue", "south"); banner(m, c + 2 * s, 7, 3, "yellow", "south")
    m.set(c, 8, 2, GOLD); m.set(c, 9, 2, GOLD)
    for z in (6, 13, 17, 21):
        m.set(c, N - 1, z, MC + "chain[axis=y,waterlogged=false]"); m.set(c, N - 2, z, d.lantern())
        m.set(c - 8, H - 1, z, d.lantern()); m.set(c + 8, H - 1, z, d.lantern())
    cornice(m, c - 5, 2, c + 5, 23, N + 1, colours=[BLUE, SMOOTH, RED, SMOOTH])
    parapet(m, S, X0 - 1, 2, c - 6, 23, H + 2, horns=False, gap={(c - 6, z) for z in range(0, 30)}); parapet(m, S, c + 6, 2, X1 + 1, 23, H + 2, horns=False, gap={(c + 6, z) for z in range(0, 30)})
    # gate of the hall
    for x in range(c - 2, c + 3):
        for y in range(1, 8):
            m.set(x, y, 23, None if abs(x - c) < 2 and y < 6 else GOLD if y == 6 and x == c else BLUE if y == 6 else RED if abs(x - c) == 2 and y % 2 else SMOOTH)
    # ---- court, z 24..38
    pave(m, 2, 24, WX - 3, 38)
    for s in (-1, 1):
        xo = 2 if s < 0 else WX - 3
        for z in range(24, 40):                                              # outer walls with colonnade
            for y in range(1, 8):
                m.set(xo, y, z, mix(WHITE, xo, y, z) if y not in (1, 6) else RED if y == 1 else [BLUE, SMOOTH, GREEN, SMOOTH][z % 4])
            m.set(xo, 8, z, sl(SMOOTH))
            for k in (1, 2, 3, 4):
                m.set(xo - s * k, 7, z, CUT if k == 4 else SMOOTH)
            put(m, xo - s * 5, 7, z, st(SMOOTH, "west" if s > 0 else "east", "top") if False else None) if False else None
        for z in (25, 28, 31, 34, 37):
            lotus_pillar(m, xo - 4 * s, z, 1, 6)
            put(m, xo - s, 1, z + 1, st(SMOOTH, "east" if s > 0 else "west")); put(m, xo - 2 * s, 6, z, d.lantern())
        # pool with palms and flower beds
        px = c - 13 if s < 0 else c + 7
        for x in range(px, px + 7):
            for z in range(27, 36):
                e = x in (px, px + 6) or z in (27, 35)
                m.set(x, 0, z, CUT if e else WATER)
                if not e and mix([0, 1, 0, 0], x, 1, z):
                    m.set(x, 1, z, MC + "lily_pad")
        for z in (26, 36):
            for x in (px + 1, px + 5):
                palm(m, x, z, h=6 + (z > 30), soil=MC + "coarse_dirt")
            m.set(px + 3, 1, z, MC + "terracotta"); m.set(px + 3, 2, z, MC + "fern")
        colossus(m, c + 5 * s, 26) if False else None
        lion(m, c + 4 * s, 26, "south"); lion(m, c + 4 * s, 35, "south")
        m.set(c + 4 * s, 1, 31, CUT); m.set(c + 4 * s, 2, 31, campfire())
    for z in range(24, 41):
        for x in range(c - 2, c + 3):
            m.set(x, 0, z, BLUE if abs(x - c) == 2 else YELLOW if x == c else SMOOTH)
    # ---- pylon, z 39..45
    P = 18
    for s in (-1, 1):
        lo, hi = (1, c - 4) if s < 0 else (c + 4, WX - 2)
        pylon(m, lo, hi, 39, 45, P)
        front = (45, 44, 43, 42)                                              # the king on both sides of the gate, a god before him
        for x in range(lo, hi + 1):
            picture(m, x, 1, front, ["R"]); picture(m, x, 2, front, ["B" if x % 2 else "Y"])
        for k, art in ((8, KING), (15, GOD)):
            at = c + k * s - (0 if s > 0 else 7)
            picture(m, at, 3, front, art, mirror=s < 0)
        for i, k in enumerate((6, 14, 22)):
            x = c + k * s
            for y in range(1, P + 6):
                m.set(x, y, 46, CEDAR_LOG + "[axis=y]")
            m.set(x, P + 6, 46, GOLD)
            for q in (0, 1):
                m.set(x + s, P + 5 - q, 46, MC + ("red_wool", "light_blue_wool", "yellow_wool")[i]); m.set(x + 2 * s, P + 5 - q, 46, MC + ("red_wool", "light_blue_wool", "yellow_wool")[i]) if q == 0 else None
        # guard room in the foot of the tower, door from the court
        gx = c + 9 * s
        for x in range(gx - 2, gx + 3):
            for z in range(40, 44):
                for y in (1, 2, 3):
                    m.set(x, y, z, None)
                m.set(x, 0, z, SMOOTH)
        door(m, gx, 1, 39, WOOD, facing="north"); m.set(gx - 2, 1, 43, barrel()); m.set(gx + 2, 1, 43, chest("north")); m.set(gx + 1, 1, 43, MC + "fletching_table"); m.set(gx, 3, 42, d.lantern())
        colossus(m, c + 6 * s if False else c + 7 * s, 47) if False else None
    for x in range(c - 3, c + 4):
        for z in range(39, 46):
            for y in range(1, 13):
                m.set(x, y, z, None if abs(x - c) < 3 and y < 9 else mix(STONE, x, y, z))
            m.set(x, 13, z, SMOOTH)
    cornice(m, c - 3, 39, c + 3, 45, 12, colours=[BLUE, GOLD, RED, GOLD])
    for x in range(c - 2, c + 3):
        for z in (39, 45):
            m.set(x, 9, z, GOLD if x == c else BLUE if abs(x - c) == 1 else GREEN)
    picture(m, c - 6, 10, (45,), FALCON[:3]) if False else None
    for y in range(1, 9):
        for x in (c - 3, c + 3):
            for z in (39, 45):
                m.set(x, y, z, RED if y % 2 else SMOOTH)
    m.set(c, 8, 42, d.lantern())
    for z in range(39, WZ):
        for x in range(c - 2, c + 3):
            m.set(x, 0, z, BLUE if abs(x - c) == 2 else YELLOW if x == c else SMOOTH)
    for x in (1, WX - 2):                                                    # wall behind the pylons and along the wings
        for z in range(24, 39):
            put(m, x, 0, z, SMOOTH)
    # roof gardens
    b = 12
    for s, (x0, x1) in ((-1, (3, 12)), (1, (WX - 13, WX - 4))):
        reed_mat(m, x0 + 2, 9, x1 - 2, 14, b, S, h=4); rug(m, x0 + 3, 10, x1 - 3, 13, b, "light_blue", "white"); table(m, (x0 + x1) // 2, 11, b, PALM)
        for z in (17, 21):
            for x in (x0 + 1, x1 - 1):
                palm_pot(m, x, b, z)
    return m, (c, 1, WZ - 2)


# ------------------------------------------------------------------ temple of Ptah

def ptah_temple():
    """Great temple of Ptah: pylon twenty-two blocks high, court with colossi, hypostyle hall with a raised nave, shrine of
    gold in the dark, side chapels, stores and a stair to the roof."""
    WX, WZ = 41, 63
    m = Model(WX, 36, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    pave(m, 1, 1, WX - 2, WZ - 1)
    x0, x1 = 4, WX - 5
    def block(z0, z1, h):
        """One part of the house: thick walls, floor, roof."""
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                e = x in (x0, x0 + 1, x1 - 1, x1) or z in (z0, z1)
                for y in range(1, h + 1):
                    m.set(x, y, z, mix(STONE, x, y, z) if e else None)
                m.set(x, h + 1, z, CUT if e else SKY if (x * 5 + z * 3) % 6 else GOLD)
                m.set(x, h + 2, z, SMOOTH)
    block(1, 12, 9); block(12, 32, 12)
    # nave of the hall
    for x in range(c - 5, c + 6):
        for z in range(12, 33):
            e = abs(x - c) == 5 or z in (12, 32)
            for y in range(13, 18):
                m.set(x, y, z, mix(STONE, x, y, z) if e else None)
            m.set(x, 18, z, CUT if e else SKY if (x * 5 + z * 3) % 6 else GOLD); m.set(x, 19, z, SMOOTH)
    for z in range(14, 32, 2):
        for x in (c - 5, c + 5):
            slit(m, x, 15, z); slit(m, x, 16, z)
    inlay(m, x0 + 2, 13, x1 - 2, 31, BLUE, [SMOOTH, CUT]); inlay(m, x0 + 2, 2, x1 - 2, 11, RED, [SMOOTH, CUT])
    for z in (15, 19, 23, 27):                                              # columns: giants beside the nave, slimmer ones in the aisles
        for s in (-1, 1):
            big_pillar(m, c + 5 * s, z, 1, 12)
            lotus_pillar(m, c + 9 * s, z, 1, 12); lotus_pillar(m, c + 12 * s, z, 1, 12)
            put(m, c + 7 * s, 12, z + 2, d.lantern()); put(m, c + 11 * s, 12, z + 2, d.lantern())
    for z in range(12, 50):
        for x in range(c - 1, c + 2):
            m.set(x, 0, z, YELLOW if x == c else BLUE)
    for z in (14, 18, 22, 26, 30):
        m.set(c, 17, z, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 16, z, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 15, z, d.lantern())
    # sanctuary: vestibule and shrine with two chapels
    for z in range(2, 12):
        for x in (c - 5, c + 5):
            for y in range(1, 10):
                m.set(x, y, z, mix(STONE, x, y, z) if y != 5 else [RED, SMOOTH, BLUE, SMOOTH][z % 4])
    for x in range(c - 2, c + 3):
        for y in range(1, 7):
            m.set(x, y, 12, None if abs(x - c) < 2 and y < 6 else GOLD if y == 6 else RED if y % 2 else SMOOTH)
    for s in (-1, 1):
        for y in (1, 2, 3):
            m.set(c + 5 * s, y, 9, None)
        m.set(c + 5 * s, 4, 9, BLUE)
        w = c + 10 * s
        for x in range(w - 3, w + 4):
            m.set(x, 0, 6, BLUE)
        m.set(w, 1, 3, CUT); m.set(w, 2, 3, GOLD); m.set(w, 3, 3, st(BRONZE, "south")); m.set(w - 1, 1, 3, pot()); m.set(w + 1, 1, 3, pot()); m.set(w - 3, 1, 3, campfire()); m.set(w + 3, 1, 3, campfire())
        m.set(w, 9, 6, d.lantern()); m.set(w - 2, 1, 10, chest("north")); m.set(w + 2, 1, 10, SU + "urn"); m.set(w + 3 * s, 1, 7, MC + "bookshelf"); m.set(w + 3 * s, 1, 8, MC + "bookshelf"); m.set(w + 3 * s, 2, 7, MC + "bookshelf")
    for x in range(c - 2, c + 3):                                           # shrine
        for z in range(3, 6):
            m.set(x, 1, z, CUT if z < 5 else st(SMOOTH, "north"))
    for x in (c - 2, c + 2):
        for y in range(2, 7):
            m.set(x, y, 3, GOLD if y % 2 == 0 else BLUE); m.set(x, y, 4, GOLD if y in (2, 6) else None)
    for x in range(c - 1, c + 2):
        for y in range(2, 7):
            m.set(x, y, 3, GOLD if y == 6 or y == 2 else MC + "lapis_block")
        m.set(x, 7, 3, sl(BRONZE)); m.set(x, 7, 4, sl(BRONZE)); m.set(x, 6, 4, GOLD)
    m.set(c, 2, 4, MC + "smooth_red_sandstone"); m.set(c, 3, 4, NS + "white_chalk"); m.set(c, 4, 4, GREEN); m.set(c, 5, 4, MC + "lapis_block")               # Ptah: white mummy, green face, blue cap
    m.set(c, 1, 7, CUT); m.set(c, 2, 7, MC + "yellow_carpet"); m.set(c - 1, 1, 7, sl(SMOOTH)); m.set(c + 1, 1, 7, sl(SMOOTH))
    for s in (-1, 1):
        m.set(c + 3 * s, 1, 4, CUT); m.set(c + 3 * s, 2, 4, campfire()); m.set(c + 3 * s, 1, 10, SU + "urn")
    m.set(c, 9, 8, d.lantern())
    # stair to the roof in the south-western corner of the hall, inside the wall
    ladder(m, x0 + 2, 31, 1, 13, "north"); m.set(x0 + 2, 14, 31, tr(PALM, "north", "top")); put(m, x0 + 2, 1, 30, None)
    m.set(x0 + 2, 13, 31, f"{MC}ladder[facing=north,waterlogged=false]")
    # facade of the hall towards the court: half-high screens between columns, a wide gate
    for x in range(c - 2, c + 3):
        for y in range(1, 10):
            for z in (32,):
                m.set(x, y, z, None if abs(x - c) < 2 and y < 8 else GOLD if y == 8 and x == c else BLUE if y == 8 else RED if abs(x - c) == 2 and y % 2 else SMOOTH)
    for s in (-1, 1):
        picture(m, c + 4 * s if s > 0 else c - 11, 1, (32,), KING, mirror=s < 0)
    # court with colonnades, z 33..46
    for z in range(33, 48):
        for s in (-1, 1):
            xo = x0 if s < 0 else x1
            for k in (0, 1):
                for y in range(1, 9):
                    m.set(xo - s * k, y, z, mix(STONE, xo - s * k, y, z) if y not in (1, 7) or k else RED if y == 1 else [BLUE, SMOOTH, GREEN, SMOOTH][z % 4])
                m.set(xo - s * k, 9, z, SMOOTH)
            for k in (2, 3, 4, 5):
                m.set(xo - s * k, 8, z, CUT if k == 5 else SMOOTH)
            put(m, xo - 2 * s, 1, z, st(SMOOTH, "east" if s > 0 else "west")) if z % 4 else None
            if z in (34, 38, 42, 46):
                lotus_pillar(m, xo - 5 * s, z, 1, 7); put(m, xo - 3 * s, 7, z, d.lantern())
    for s in (-1, 1):
        colossus(m, c + 6 * s, 36)
        m.set(c + 6 * s, 1, 43, CUT); m.set(c + 6 * s, 2, 43, campfire())
    for x in range(c - 1, c + 2):                                           # altar in the open
        m.set(x, 1, 41, CUT); m.set(x, 1, 42, st(SMOOTH, "north"))
    m.set(c, 2, 41, campfire()); m.set(c - 1, 2, 41, sl(SMOOTH)); m.set(c + 1, 2, 41, sl(SMOOTH))
    # bands and cornices
    for z0, z1, h in ((1, 12, 9), (12, 32, 12)):
        frieze(m, x0, z0, x1, z1, 1, [RED]); frieze(m, x0, z0, x1, z1, h - 1, [BLUE, SMOOTH, GREEN, SMOOTH, RED, SMOOTH])
        cornice(m, x0, z0, x1, z1, h + 1)
    cornice(m, c - 5, 12, c + 5, 32, 18, colours=[BLUE, SMOOTH, RED, SMOOTH])
    for x in (x0 - 1, x1 + 1):
        for z in range(33, 48):
            put(m, x, 8, z, st(SMOOTH, "east" if x < c else "west", "top")); put(m, x, 9, z, sl(SMOOTH))
    # pylon
    H = 22
    for s in (-1, 1):
        lo, hi = (1, c - 3) if s < 0 else (c + 3, WX - 2)
        pylon(m, lo, hi, 47, 53, H)
        front = (53, 52, 51, 50)
        for x in range(lo, hi + 1):
            picture(m, x, 1, front, ["R"]); picture(m, x, 2, front, ["B" if x % 2 else "Y"]); picture(m, x, 17, front, ["Y" if x % 2 else "R"])
        picture(m, c + 4 * s if s > 0 else c - 11, 3, front, KING, mirror=s < 0); picture(m, c + 11 * s if s > 0 else c - 18, 3, front, GOD, mirror=s < 0)
        for i, k in enumerate((5, 13)):
            x = c + k * s
            for y in range(1, H + 6):
                m.set(x, y, 54, CEDAR_LOG + "[axis=y]")
            m.set(x, H + 6, 54, GOLD); m.set(x + s, H + 5, 54, MC + ("red_wool" if i else "light_blue_wool")); m.set(x + 2 * s, H + 5, 54, MC + ("red_wool" if i else "light_blue_wool")); m.set(x + s, H + 4, 54, MC + ("red_wool" if i else "light_blue_wool"))
    for x in range(c - 2, c + 3):
        for z in range(47, 54):
            for y in range(1, 14):
                m.set(x, y, z, None if abs(x - c) < 2 and y < 10 else mix(STONE, x, y, z))
            m.set(x, 14, z, SMOOTH)
    cornice(m, c - 2, 47, c + 2, 53, 13, colours=[BLUE, GOLD, RED, GOLD])
    picture(m, c - 6, 10, (53, 52, 51), FALCON[:4])
    for s in (-1, 1):
        for y in range(1, 10):
            for z in (47, 53):
                m.set(c + 2 * s, y, z, RED if y % 2 else SMOOTH)
    m.set(c, 9, 50, d.lantern())
    # avenue of rams and obelisks
    for s in (-1, 1):
        obelisk(m, c + 5 * s, 57, 17)
        for z in (56, 59, 62):
            ram(m, c + 9 * s, z, -s) if z < 62 else None
        palm(m, c + 15 * s, 57, h=8, lean=-s); palm(m, c + 15 * s, 61, h=7)
        lion(m, c + 3 * s, 60, "south") if False else None
    return m, (c, 1, WZ - 2)


# ------------------------------------------------------------------ work and service

def barracks():
    """Barracks of the Medjay: walled yard with straw men and a stand for spears, sleeping halls, chariot shed, watch tower."""
    WX, WZ = 27, 25
    m = Model(WX, 20, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); pave(m, 0, 0, WX - 1, WZ - 1, YARD)
    a = cube(m, E2, 1, 1, WX - 2, 8, 1, 5)
    for x in (9, 17):
        for z in range(2, 8):
            for y in range(1, 6):
                m.set(x, y, z, mix(WASH, x, y, z))
        door(m, x, 1, 5, WOOD, facing="east")
    gateway(m, E2, c, 8)
    for x in (4, 7, 19, 22):
        window(m, x, 2, 8, "south", PALM)
    for x in range(3, WX - 2, 4):
        slit(m, x, 4, 1)
    beds(m, E2, [(2, 2), (4, 2), (6, 2), (8, 2)], 1); beds(m, E2, [(18, 2), (20, 2), (22, 2), (24, 2)], 1)
    for x in (3, 5, 7, 19, 21, 23):
        m.set(x, 1, 2, chest())
    for x in (4, 22):
        m.set(x, 5, 5, d.lantern()); table(m, x, 6, 1, PALM)
    for i, x in enumerate(range(10, 17)):                                    # armoury
        m.set(x, 1, 2, [MC + "smithing_table", MC + "anvil[facing=east]", MC + "grindstone[face=floor,facing=south]", MC + "blast_furnace[facing=south,lit=true]", MC + "fletching_table", barrel(), chest()][i])
    m.set(c, 5, 5, d.lantern()); m.set(10, 3, 2, SU + "item_shelf[facing=south]"); m.set(12, 3, 2, SU + "item_shelf[facing=south]"); m.set(15, 3, 2, SU + "item_shelf[facing=south]")
    parapet(m, E2, 1, 1, WX - 2, 8, a); frieze(m, 1, 1, WX - 2, 8, 1, [RED]); frieze(m, 1, 1, WX - 2, 8, 5, [WASH[0], BLUE, WASH[0], RED])
    ladder(m, 16, 7, 1, a - 1, "north"); hatch(m, 16, a - 1, 7, PALM, "north"); put(m, 16, 1, 6, None)
    reed_mat(m, 3, 3, 7, 6, a, E2, h=4); m.set(20, a, 4, CUT); m.set(20, a + 1, 4, campfire())
    # yard wall with a gate between two small towers
    yard_wall(m, 0, 9, WX - 1, WZ - 2, WASH, sl(SMOOTH), gap={(x, WZ - 2) for x in range(c - 1, c + 2)} | {(x, 9) for x in range(1, WX - 1)}, h=4)
    for s in (-1, 1):
        for x in range(c + 2 * s if s > 0 else c - 4, (c + 4 if s > 0 else c - 2) + 1):
            for z in range(WZ - 4, WZ - 1):
                for y in range(1, 9):
                    m.set(x, y, z, mix(WASH, x, y, z) if y not in (1, 7) else RED if y == 1 else BLUE)
        cornice(m, c + 2 * s if s > 0 else c - 4, WZ - 4, c + 4 if s > 0 else c - 2, WZ - 2, 8)
        banner(m, c + 3 * s, 6, WZ - 1, "red", "south"); m.set(c + 3 * s, 9, WZ - 3, campfire())
    for x in range(c - 1, c + 2):
        for z in range(WZ - 4, WZ - 1):
            m.set(x, 6, z, CUT); m.set(x, 7, z, sl(SMOOTH)); m.set(x, 5, z, tr(PALM, "south", "top") if z == WZ - 3 else None)
    # straw men, spears, chariot under a roof
    for x, z in ((4, 13), (4, 17), (8, 15)):
        m.set(x, 1, z, fence(PALM)); m.set(x, 2, z, MC + "hay_block[axis=y]"); m.set(x, 3, z, MC + "carved_pumpkin[facing=south]")
    for x in range(2, 9):
        put(m, x, 1, 21, fence(PALM)) if x % 2 else None
    for x in range(18, 26):
        for z in range(11, 17):
            put(m, x, 4, z, sl(NS + "xeric_thatch"))
    for x in (18, 25):
        for z in (11, 16):
            for y in (1, 2, 3):
                m.set(x, y, z, fence(PALM))
    for z in (12, 15):
        m.set(21, 1, z, tr(PALM, "north" if z == 12 else "south", "bottom", True))
    m.set(21, 1, 13, sl(PALM, "top")); m.set(21, 1, 14, sl(PALM, "top")); m.set(20, 1, 13, tr(PALM, "west", "top", True)); m.set(20, 1, 14, tr(PALM, "west", "top", True)); m.set(22, 1, 13, fence(PALM)); m.set(23, 1, 13, fence(PALM))
    m.set(24, 1, 11, MC + "hay_block[axis=y]"); m.set(23, 1, 11, MC + "hay_block[axis=y]"); m.set(24, 2, 11, MC + "hay_block[axis=x]"); m.set(19, 1, 11, MC + "water_cauldron[level=3]")
    palm(m, 23, 20, h=7); palm(m, 3, 10, h=6) if False else None
    m.set(c, 1, 14, CUT); m.set(c, 2, 14, campfire())
    return m, (c, 1, WZ - 2)


def bazaar():
    """Market hall: two rows of shops open to a lane under striped sails, stores above, a money changer."""
    WX, WZ = 25, 21
    m = new(WX, 14, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); pave(m, 0, 0, WX - 1, WZ - 1)
    goods = [[MC + "melon", MC + "pumpkin", MC + "hay_block[axis=y]"], [pot(), SU + "urn", pot()], [MC + "white_wool", MC + "light_blue_wool", MC + "yellow_wool"], [SU + "sack[open=false]", barrel(), SU + "sack[open=false]"],
             [MC + "honeycomb_block", pot(), MC + "honeycomb_block"], [MC + "raw_copper_block", GOLD, MC + "lapis_block"], [barrel(), MC + "dried_kelp_block", barrel()], [SU + "urn", SU + "urn", MC + "red_wool"]]
    k = 0
    for s in (-1, 1):
        x0, x1 = (1, 8) if s < 0 else (WX - 9, WX - 2)
        for i in range(3):
            z0 = 1 + i * 6
            top = cube(m, E2, x0, z0, x1, z0 + 6, 1, 4, ceiling=False)
            face = x1 if s < 0 else x0
            for z in range(z0 + 1, z0 + 6):                                  # open front with a counter
                for y in range(1, 4):
                    m.set(face, y, z, None)
                if z != z0 + 5:
                    m.set(face, 1, z, goods[k][z % 3] if z % 2 == 0 else f"{PALM}_planks")
                    if z % 2:
                        m.set(face, 2, z, MC + ["yellow_carpet", "red_carpet", "light_blue_carpet", "white_carpet"][k % 4])
                put(m, face - s, 4, z, MC + f"{SAIL[(z + k) % 4]}_wool"); put(m, face - 2 * s, 4, z, MC + f"{SAIL[(z + k) % 4]}_wool")
            out = x0 if s < 0 else x1
            slit(m, out, 3, z0 + 3)
            i1 = out - s * 1 if False else (x0 + 1 if s < 0 else x1 - 1)
            for q, g in enumerate(goods[k]):
                m.set(i1, 1, z0 + 1 + q * 2, g); put(m, i1, 2, z0 + 1 + q * 2, goods[k][(q + 1) % 3] if q % 2 else None) if q % 2 else None
            m.set(i1 - s * 2 if False else (x0 + 3 if s < 0 else x1 - 3), 1, z0 + 1, chest()); m.set((x0 + x1) // 2, 4, z0 + 3, d.lantern())
            spot(m, SELL, face + (s if False else (-1 if s < 0 else 1)), 1, z0 + 3, "east" if s < 0 else "west"); spot(m, BUY, face + (2 if s < 0 else -2), 1, z0 + 3, "west" if s < 0 else "east")
            k += 1
        parapet(m, E2, x0, 1, x1, 19, top, horns=False); cornice(m, x0, 1, x1, 19, top - 1, colours=[BLUE, WASH[0], RED, WASH[0]]) if False else frieze(m, x0, 1, x1, 19, 4, [BLUE, WASH[0], RED, WASH[0]])
        reed_mat(m, x0 + 1, 3, x1 - 1, 7, top, E2, h=3); jars(m, [(x0 + 1, 10), (x0 + 2, 10), (x1 - 1, 15), (x1 - 2, 15)], top)
        o = x0 + 1 if s < 0 else x1 - 1
        for y in range(1, top):
            m.set(o, y, 18, f"{MC}ladder[facing=north,waterlogged=false]")
        m.set(o, top - 1, 18, tr(PALM, "north", "top")); put(m, o, 1, 17, None)
    for z in range(1, 20):                                                    # sails over the lane
        for x in range(11, 14):
            if (z // 3) % 2 == 0:
                put(m, x, 5, z, MC + ["white_wool", "yellow_wool", "white_wool", "light_blue_wool"][(z // 3) % 4])
    for z in (4, 10, 16):
        m.set(c, 4, z, d.lantern())
    for z in range(0, WZ):
        for x in range(9, 16):
            m.set(x, 0, z, BLUE if x in (9, 15) else mix(PAVE, x, 0, z))
    for s in (-1, 1):
        for y in range(1, 6):
            for z in (0, 20):
                m.set(c + 3 * s, y, z, RED if y % 2 else SMOOTH)
    for x in range(c - 3, c + 4):
        for z in (0, 20):
            m.set(x, 6, z, CUT); m.set(x, 7, z, sl(SMOOTH))
    m.set(c, 6, 20, GOLD); m.set(c, 6, 0, GOLD)
    spot(m, TALK, c, 1, 8, "south"); spot(m, TALK, c + 1, 1, 9, "north")
    return m, (c, 1, WZ - 1)


def house_of_life():
    """House of life: school of the scribes with a library, desks round a small court, a terrace to watch the stars."""
    WX, WZ = 23, 23
    m = Model(WX, 20, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); pave(m, 0, 0, WX - 1, WZ - 1)
    a = cube(m, E3, 1, 1, WX - 2, 18, 1, 5, ceiling=False)
    b = cube(m, E3, 5, 1, WX - 6, 8, a, 5, ceiling=False)
    for x in range(8, 15):                                                    # court in the middle
        for z in range(10, 16):
            e = x in (8, 14) or z in (10, 15)
            for y in range(1, 8):
                m.set(x, y, z, None)
            m.set(x, 0, z, CUT if e else WATER if x in (10, 11, 12) and z in (12, 13) else SMOOTH)
            if e and (x in (8, 14) and z in (10, 15) or x == c and z == 10 or x in (8, 14) and z == 13):
                lotus_pillar(m, x, z, 1, 5)
            if e:
                m.set(x, 6, z, CUT)
    m.set(11, 1, 12, MC + "lily_pad")
    gateway(m, E3, c, 18)
    for x in range(2, WX - 2):                                                # library along the back wall
        for y in (1, 2, 3, 4):
            if x not in (c - 1, c, c + 1):
                m.set(x, y, 2, MC + "bookshelf" if (x + 2 * y) % 7 else MC + "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=false,slot_2_occupied=true,slot_3_occupied=true,slot_4_occupied=true,slot_5_occupied=false]")
    m.set(c, 1, 2, CUT); m.set(c, 2, 2, GOLD); m.set(c, 3, 2, st(BRONZE, "south")); m.set(c - 1, 1, 2, pot()); m.set(c + 1, 1, 2, pot())
    for x in (4, 7, 15, 18):
        m.set(x, 1, 5, MC + "lectern[facing=north,has_book=false,powered=false]"); m.set(x, 1, 6, st(PALM, "south"))
    for z in (10, 13, 16):                                                    # pupils on mats at the sides
        for x in (3, 5, WX - 6, WX - 4):
            m.set(x, 1, z, MC + ("yellow_carpet" if z % 2 else "white_carpet"))
        for x in (2, WX - 3):
            m.set(x, 1, z, SU + "urn" if z != 13 else chest("east" if x < c else "west"))
    m.set(4, 1, 9, MC + "cartography_table"); m.set(WX - 5, 1, 9, MC + "brewing_stand[has_bottle_0=true,has_bottle_1=false,has_bottle_2=true]")
    for x in (4, WX - 5):
        for z in (5, 12, 16):
            m.set(x, 5, z, d.lantern())
    m.set(c, 5, 5, d.lantern())
    for z in (5, 9, 13):
        slit(m, 1, 4, z); slit(m, WX - 2, 4, z)
    for x in (4, 7, 15, 18):
        window(m, x, 2, 18, "south", PALM)
    ladder(m, WX - 3, 17, 1, a - 1, "north"); hatch(m, WX - 3, a - 1, 17, PALM, "north"); put(m, WX - 3, 1, 16, None)
    # upper room: maps of the sky
    door(m, c, a, 8, WOOD); inl = [BLUE, SMOOTH]
    for x in range(6, WX - 6):
        m.set(x, a, 2, MC + "bookshelf" if x % 3 else MC + "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=true,slot_3_occupied=false,slot_4_occupied=true,slot_5_occupied=true]"); m.set(x, a + 1, 2, MC + "bookshelf")
    m.set(8, a, 5, MC + "cartography_table"); m.set(14, a, 5, MC + "lectern[facing=north,has_book=false,powered=false]"); m.set(14, a, 6, st(PALM, "south")); rug(m, 9, 4, 13, 6, a, "blue", "yellow"); m.set(c, a + 4, 5, d.lantern())
    for z in (3, 6):
        slit(m, 5, a + 3, z); slit(m, WX - 6, a + 3, z)
    parapet(m, E3, 1, 1, WX - 2, 18, a, horns=False, gap={(x, z) for x in range(5, WX - 5) for z in range(0, 9)}); parapet(m, E3, 5, 1, WX - 6, 8, b)
    for x in range(8, 15):
        for z in (9, 16):
            put(m, x, a, z, sl(SMOOTH)) if m.get(x, a - 1, z) != AIR and not (z == 9 and abs(x - c) < 2) else None
    ladder(m, WX - 7, 7, a, b - 1, "north"); hatch(m, WX - 7, b - 1, 7, PALM, "north"); put(m, WX - 7, a, 6, None)
    m.set(c, b, 4, CUT); m.set(c, b + 1, 4, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]"); m.set(c - 2, b, 4, MC + "lodestone"); m.set(c + 2, b, 4, st(PALM, "south"))
    cornice(m, 1, 1, WX - 2, 18, a - 1, colours=[BLUE, SMOOTH, RED, SMOOTH]); cornice(m, 5, 1, WX - 6, 8, b - 1, colours=[BLUE, SMOOTH, RED, SMOOTH]); frieze(m, 1, 1, WX - 2, 18, 1, [RED])
    for s in (-1, 1):
        lion(m, c + 3 * s, 20, "south"); palm(m, c + 8 * s, 20, h=6)
    return m, (c, 1, WZ - 2)


def dockyard():
    """Dockyard of the sacred barque: a basin with quays, the gilded ship of the god under its shed, timber, ropes, a crane."""
    WX, WZ = 27, 25
    m = Model(WX, 17, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); pave(m, 0, 0, WX - 1, WZ - 1)
    for x in range(2, WX - 2):
        for z in range(3, 16):
            m.set(x, 0, z, CUT if x in (2, WX - 3) or z in (3, 15) else WATER)
    # hull, lying along x, bow and stern curling up like papyrus
    zc = 9
    for x in range(5, WX - 5):
        k = abs(x - c)
        w = 2 if k < 5 else 1 if k < 8 else 0
        for dz in range(-w, w + 1):
            m.set(x, 0, zc + dz, f"{NS}cedar_planks")
            m.set(x, 1, zc + dz, (f"{NS}cedar_planks" if abs(dz) == w else sl(NS + "cedar")) if k < 8 else f"{NS}cedar_planks")
        if k < 8:
            for dz in (-w, w):
                m.set(x, 2, zc + dz, tr(PALM, "north" if dz < 0 else "south", "bottom")) if x % 3 else None
    for s in (-1, 1):
        f = "west" if s < 0 else "east"
        m.set(c + 9 * s, 1, zc, f"{NS}cedar_planks"); m.set(c + 9 * s, 2, zc, BLUE); m.set(c + 10 * s, 2, zc, st(NS + "cedar", OPP[f], "top")); m.set(c + 10 * s, 3, zc, GOLD); m.set(c + 10 * s, 4, zc, GREEN); m.set(c + 9 * s, 5, zc, YELLOW) if False else None
        m.set(c + 8 * s, 2, zc, GOLD if s > 0 else YELLOW)
    for x in range(c - 2, c + 3):                                             # cabin of the god
        for dz in (-1, 0, 1):
            e = abs(x - c) == 2 or dz
            for y in (2, 3):
                m.set(x, y, zc + dz, (GOLD if y == 3 or abs(x - c) == 2 else BLUE) if e and not (x == c - 2 and dz == 0) else None)
            m.set(x, 4, zc + dz, sl(BRONZE))
    m.set(c, 2, zc, MC + "lapis_block")
    for y in range(2, 11):                                                    # mast with a furled sail
        m.set(c - 5, y, zc, CEDAR_LOG + "[axis=y]")
    for dz in (-3, -2, -1, 1, 2, 3):
        m.set(c - 5, 9, zc + dz, MC + "white_wool" if abs(dz) < 3 else CEDAR_LOG + "[axis=z]"); m.set(c - 5, 10, zc + dz, CEDAR_LOG + "[axis=z]") if abs(dz) < 4 else None
    m.set(c - 5, 11, zc, GOLD)
    for x, z in ((c - 1, 12), (c, 12), (c + 1, 12), (c - 1, 13), (c, 13), (c + 1, 13), (c - 1, 14), (c, 14), (c + 1, 14)):                       # gangway
        m.set(x, 0, z, f"{PALM}_planks"); m.set(x, 1, z, None)
    m.set(c, 1, 12, sl(PALM)); m.set(c - 1, 1, 12, sl(PALM)); m.set(c + 1, 1, 12, sl(PALM))
    # shed on the north side
    for x in range(3, WX - 3):
        for z in range(0, 3):
            put(m, x, 5, z, sl(NS + "xeric_thatch") if (x + z) % 5 else sl(NS + "coconut_thatch"))
    for x in range(3, WX - 3, 5):
        for y in range(1, 5):
            m.set(x, y, 0, fence(PALM)); m.set(x, y, 2, fence(PALM))
    for x in (5, 6, 7, 8):
        m.set(x, 1, 0, CEDAR_LOG + "[axis=x]"); m.set(x, 1, 1, CEDAR_LOG + "[axis=x]"); m.set(x, 2, 0, CEDAR_LOG + "[axis=x]")
    jars(m, [(11, 0), (12, 0), (14, 0), (15, 0)]); m.set(17, 1, 0, chest()); m.set(19, 1, 0, MC + "crafting_table"); m.set(20, 1, 0, MC + "white_wool"); m.set(21, 1, 0, MC + "white_wool"); m.set(10, 4, 1, d.lantern()); m.set(16, 4, 1, d.lantern())
    # office of the harbour master, crane
    top = cube(m, E2, 1, 17, 8, 22, 1, 4, ceiling=False)
    gateway(m, E2, 5, 22, painted=True); room(m, E2, 2, 18, 7, 21, 1, 2); m.set(4, 4, 20, d.lantern()); window(m, 7, 2, 22, "south", PALM); slit(m, 1, 3, 20); slit(m, 8, 3, 19)
    parapet(m, E2, 1, 17, 8, 22, top, horns=False); frieze(m, 1, 17, 8, 22, 4, [BLUE, WASH[0], RED, WASH[0]]); ladder(m, 7, 18, 1, top - 1, "west"); hatch(m, 7, top - 1, 18, PALM, "west"); put(m, 6, 1, 18, None)
    for y in range(1, 8):
        m.set(21, y, 18, CEDAR_LOG + "[axis=y]")
    for k in range(0, 5):
        m.set(21, 8, 18 - k, CEDAR_LOG + "[axis=z]")
    for y in (7, 6, 5, 4):
        m.set(21, y, 14, MC + "chain[axis=y,waterlogged=false]")
    m.set(21, 3, 14, barrel()); m.set(21, 8, 19, CEDAR_LOG + "[axis=z]"); m.set(21, 7, 19, MC + "packed_mud")
    for i, (x, z) in enumerate(((18, 18), (19, 18), (18, 19), (24, 20), (24, 21), (23, 21), (19, 21))):
        m.set(x, 1, z, [barrel(), SU + "sack[open=false]", pot(), barrel(), barrel(), SU + "urn", MC + "hay_block[axis=y]"][i])
    m.set(24, 2, 20, SU + "sack[open=false]"); palm(m, 24, 17, h=7, lean=-1); palm(m, 11, 19, h=6)
    for x in (3, 8, 18, 23):
        m.set(x, 1, 15, fence(PALM)) if x != 8 else None
    return m, (c, 1, WZ - 2)


# ------------------------------------------------------------------ the wonder

CASING = NS + "white_chalk"


def cased(m, cx, cz, R, y0=1, tip=4, granite=3):
    """Solid pyramid with a smooth white casing, lowest courses of granite, capstone of gold."""
    for i in range(R + 1):
        y, r = y0 + i, R - i
        gold = r < tip
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                e = max(abs(x - cx), abs(z - cz))
                if e < r - 1:
                    m.set(x, y, z, GOLD if gold else MC + "sandstone")
                elif e == r - 1:
                    m.set(x, y, z, GOLD if gold else SMOOTH)
                elif abs(x - cx) == abs(z - cz):
                    m.set(x, y, z, GOLD if gold else MC + "polished_granite" if i < granite else CASING)
                else:
                    f = "south" if z == cz - r else "north" if z == cz + r else "east" if x == cx - r else "west"
                    m.set(x, y, z, GOLD if gold else st(MC + "polished_granite", f) if i < granite else st(SMOOTH if mix([0] * 10 + [1], x, y, z) else CASING, f))


def great_pyramid():
    """The great pyramid. A stair climbs the south face to the entrance; inside, a corridor leads on to the queen's chamber
    and the great gallery up to the burial chamber of the king, another one down into the rock."""
    R, B = 48, 5
    n = 2 * (R + B) + 1
    m = Model(n, R + 5, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            e = max(abs(x - c), abs(z - c))
            m.set(x, 0, z, mix(PAVE, x, 0, z) if e < R + B else SMOOTH)
    cased(m, c, c, R)
    for x in range(n):                                                      # low wall round the court, open in the middle of each side
        for z in range(n):
            e = max(abs(x - c), abs(z - c))
            if e == R + B and min(abs(x - c), abs(z - c)) > 4:
                m.set(x, 1, z, mix(STONE, x, 1, z)); m.set(x, 2, z, sl(SMOOTH) if (x + z) % 3 else mix(STONE, x, 2, z))
    def room_(x0, x1, y0, y1, z0, z1, wall_, floor_, roof_=None):
        """Hollows a room out and lines it."""
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, z1 + 2):
                for y in range(y0 - 1, y1 + 2):
                    inside = x0 <= x <= x1 and z0 <= z <= z1 and y0 <= y <= y1
                    if inside:
                        m.set(x, y, z, None)
                    elif m.get(x, y, z) != AIR:
                        m.set(x, y, z, floor_[(x + z) % len(floor_)] if y == y0 - 1 else (roof_ or wall_[0]) if y == y1 + 1 else wall_[(x + y + z) % len(wall_)])
    E = 11                                                                  # height of the entrance
    face = c + R - (E - 1)                                                  # column of the south face at that height
    # stair up the face, three wide between low cheeks
    for i in range(E - 1):
        z = c + R + 1 - i
        for x in (c - 1, c, c + 1):
            m.set(x, 1 + i, z, st(SMOOTH, "north"))
            for q in range(1, 5):
                m.set(x, 1 + i + q, z, None)
            for q in range(1, 1 + i):
                m.set(x, q, z, mix(STONE, x, q, z))
        for x in (c - 2, c + 2):
            m.set(x, 1 + i, z, mix(STONE, x, i, z)); m.set(x, 2 + i, z, sl(SMOOTH) if i < E - 2 else SMOOTH)
    for i, (x, z) in enumerate(((c - 2, c + R + 2), (c + 2, c + R + 2))):
        m.set(x, 1, z, CUT); m.set(x, 2, z, campfire())
    # portal of huge blocks leaning together
    for x in range(c - 4, c + 5):
        for y in range(E, E + 9):
            for z in range(face - 1, face + 1):
                h = 8 - abs(x - c)
                if y - E < h + 1:
                    m.set(x, y, z, mix(GRANITE, x, y, z) if y - E in (h, h - 1) or abs(x - c) in (3, 4) else SMOOTH)
    for x in (c - 1, c, c + 1):
        for y in range(E, E + 4):
            for z in range(face - 1, face + 3):
                m.set(x, y, z, None)
    m.set(c, E + 5, face, GOLD); m.set(c - 1, E + 5, face, BLUE); m.set(c + 1, E + 5, face, BLUE); m.set(c, E + 4, face, CARVED)
    m.set(c - 2, E + 2, face + 1, d.lantern(False)) if False else None
    # corridor to the fork
    fork = c + 20
    room_(c - 1, c + 1, E, E + 2, fork, face - 2, [SMOOTH, CUT], [CUT, SMOOTH])
    for z in range(fork + 2, face - 1, 5):
        m.set(c, E + 2, z, d.lantern())
    # queen's chamber: straight on
    room_(c, c, E, E + 1, c + 5, fork - 1, [SMOOTH, MC + "sandstone"], [CUT])
    room_(c - 3, c + 3, E, E + 4, c - 3, c + 4, [WHITE[0], WHITE[0], SMOOTH], [BLUE, SMOOTH], roof_=SKY)
    for x in range(c - 3, c + 4):
        m.set(x, E + 2, c - 4, [RED, YELLOW, BLUE, GOLD, BLUE, YELLOW, RED][x - c + 3]); m.set(x, E + 3, c - 4, [BLUE, SMOOTH, RED, CARVED, RED, SMOOTH, BLUE][x - c + 3])
    m.set(c - 3, E, c - 3, chest()); m.set(c + 3, E, c - 3, SU + "urn"); m.set(c - 1, E, c - 3, CUT); m.set(c, E, c - 3, CUT); m.set(c + 1, E, c - 3, CUT); m.set(c, E + 1, c - 3, GOLD); m.set(c - 1, E + 1, c - 3, pot()); m.set(c + 1, E + 1, c - 3, pot()); m.set(c, E + 4, c, d.lantern())
    m.set(c - 3, E, c + 4, pot()); m.set(c + 3, E, c + 4, pot()); m.set(c + 3, E, c, barrel())
    # great gallery: its stair begins on both sides of the low way and closes over it; the walls draw together above
    L = 13
    for i in range(L + 1):
        z, y = fork - 1 - i, E + i
        for x in range(c - 3, c + 4):
            k = abs(x - c)
            for q in range(0, 10):
                if x == c and y + q < E + 2:
                    continue                                                # the low way itself
                if q == 0:
                    m.set(x, y, z, st(SMOOTH, "north") if k <= 1 else CUT if k == 2 else SMOOTH)
                elif q == 9:
                    m.set(x, y + q, z, SMOOTH)
                elif k <= (1 if q > 5 else 2):
                    m.set(x, y + q, z, None)
                else:
                    m.set(x, y + q, z, (SMOOTH, CUT)[(q // 2) % 2])
        for s in (-1, 1):                                                   # benches along both sides, lamps on them
            m.set(c + 2 * s, y + 1, z, CUT if i % 5 == 2 else sl(SMOOTH))
            if i % 5 == 2:
                m.set(c + 2 * s, y + 2, z, d.lantern(False))
    top = E + L + 1                                                         # floor at the head of the gallery
    zk = fork - L - 2
    # antechamber with the slabs that were to close it
    room_(c - 1, c + 1, top, top + 3, zk - 4, zk, GRANITE, [MC + "polished_granite"])
    for x in (c - 1, c, c + 1):                                             # the room has paved over the last step
        m.set(x, top - 1, zk + 1, st(SMOOTH, "north"))
    for z in (zk - 1, zk - 3):
        for x in (c - 1, c, c + 1):
            m.set(x, top + 3, z, MC + "polished_granite")
        for x in (c - 2, c + 2):
            for y in range(top, top + 4):
                m.set(x, y, z, MC + "polished_deepslate")
    m.set(c, top + 3, zk - 2, d.lantern()); m.set(c, top + 3, zk, d.lantern())
    # the king's chamber
    kz1, kz0 = zk - 6, zk - 15
    room_(c - 6, c + 6, top, top + 6, kz0, kz1, GRANITE, [MC + "polished_granite", MC + "polished_granite", BLUE], roof_=SKY)
    for x in (c - 1, c, c + 1):
        for y in range(top, top + 3):
            m.set(x, y, zk - 5, None)
        m.set(x, top - 1, zk - 5, MC + "polished_granite"); m.set(x, top + 3, zk - 5, GOLD if x == c else BLUE)
    for x in range(c - 6, c + 7):
        for z in range(kz0, kz1 + 1):
            if (x * 5 + z * 3) % 7 == 0:
                m.set(x, top + 7, z, GOLD)                                  # stars
    for z in (kz0 + 1, kz0 + 4, kz1 - 1):
        for s in (-1, 1):
            lotus_pillar(m, c + 5 * s, z, top, top + 6)
    for x in range(c - 6, c + 7):                                           # painted wall behind the sarcophagus
        for q, col in ((1, RED), (2, YELLOW), (4, BLUE)):
            m.set(x, top + q, kz0 - 1, col if (x + q) % 3 else SMOOTH)
    picture(m, c - 4, top, (kz0 - 1,), GOD[6:]) if False else None
    for x in range(c - 2, c + 3):                                           # dais, sarcophagus of granite, golden mummy case
        for z in range(kz0 + 1, kz0 + 5):
            m.set(x, top, z, CUT if abs(x - c) < 2 and z in (kz0 + 2, kz0 + 3) else sl(SMOOTH))
    for x in (c - 1, c, c + 1):
        for z in (kz0 + 2, kz0 + 3):
            m.set(x, top + 1, z, GOLD if z == kz0 + 2 else MC + "polished_granite")
        m.set(x, top + 2, kz0 + 2, MC + "lapis_block" if x == c else GOLD); m.set(x, top + 2, kz0 + 3, sl(MC + "polished_granite"))
    for i, (x, z) in enumerate(((c - 6, kz0), (c - 5, kz0), (c + 6, kz0), (c + 5, kz0), (c - 6, kz1), (c - 5, kz1), (c + 6, kz1), (c + 5, kz1), (c - 6, kz0 + 6), (c + 6, kz0 + 6), (c - 3, kz0), (c + 3, kz0))):
        m.set(x, top, z, [chest("south"), GOLD, chest("south"), GOLD, SU + "urn", pot(), SU + "urn", pot(), chest("east"), chest("west"), MC + "raw_gold_block", MC + "raw_gold_block"][i])
    m.set(c - 5, top + 1, kz0, SU + "urn"); m.set(c + 5, top + 1, kz0, SU + "urn")
    for x in (c - 3, c + 3):
        for z in (kz0 + 2, kz1 - 2):
            m.set(x, top + 6, z, d.lantern())
    # way down into the rock: steep stair from the corridor to the unfinished chamber
    for i in range(9):
        z, y = fork + 11 - i, E - 1 - i
        for x in (c - 5, c - 4):
            m.set(x, y, z, st(SMOOTH, "south"))
            for q in range(1, 4):
                m.set(x, y + q, z, None)
    room_(c - 5, c - 2, E, E + 2, fork + 12, fork + 13, [SMOOTH, CUT], [CUT])
    for y in (E, E + 1, E + 2):
        for z in (fork + 12, fork + 13):
            m.set(c - 2, y, z, None)
    for i in range(9):                                                      # headroom once more: the room above has put its floor over the first steps
        z, y = fork + 11 - i, E - 1 - i
        for x in (c - 5, c - 4):
            for q in range(1, 4):
                m.set(x, y + q, z, None)
    room_(c - 10, c - 3, 1, 4, fork - 9, fork + 2, [MC + "sandstone", MC + "sandstone", MC + "smooth_sandstone"], [MC + "sand", MC + "sandstone"])
    for x in (c - 5, c - 4):
        m.set(x, 1, fork + 3, st(SMOOTH, "south"))
        for q in (2, 3, 4):
            m.set(x, q, fork + 3, None)
    for i, (x, z) in enumerate(((c - 10, fork - 9), (c - 9, fork - 9), (c - 7, fork - 8), (c - 4, fork - 9), (c - 10, fork - 3), (c - 3, fork - 6), (c - 8, fork + 1), (c - 10, fork + 2))):
        m.set(x, 1, z, [chest("south"), pot(), MC + "sand", SU + "urn", pot(), MC + "sand", MC + "suspicious_sand[dusted=0]", MC + "cobweb"][i])
    m.set(c - 6, 4, fork - 4, d.lantern()); m.set(c - 3, 4, fork + 2, MC + "cobweb"); m.set(c - 10, 4, fork - 9, MC + "cobweb")
    m.spots = []
    return m, (c, 1, n - 1)


def queen_pyramid():
    """Pyramid of a queen with its chapel."""
    n, WZ = 27, 31
    m = Model(n, 18, WZ)
    c = n // 2
    pave(m, 0, 0, n - 1, WZ - 1)
    cased(m, c, 13, 12, tip=3, granite=1)
    zf = 25
    for x in range(c - 3, c + 4):
        for z in range(zf - 3, zf + 3):
            e = abs(x - c) == 3 or z == zf + 2
            for y in range(1, 5):
                if e:
                    m.set(x, y, z, mix(WHITE, x, y, z) if y != 3 else [RED, SMOOTH, BLUE][(x + z) % 3])
                elif z > zf - 1:
                    m.set(x, y, z, None)
            m.set(x, 5, z, CUT if e else SMOOTH)
    cornice(m, c - 3, zf, c + 3, zf + 2, 5)
    for y in (1, 2, 3):
        m.set(c, y, zf + 2, None)
        for s in (-1, 1):
            m.set(c + s, y, zf + 2, RED if y % 2 else SMOOTH)
    m.set(c, 4, zf + 2, GOLD); m.set(c, 1, zf, CUT); m.set(c, 2, zf, SU + "urn"); m.set(c - 2, 1, zf + 1, pot()); m.set(c + 2, 1, zf + 1, pot()); m.set(c, 4, zf + 1, d.lantern())
    for s in (-1, 1):
        m.set(c + 5 * s, 1, zf + 3, CUT); m.set(c + 5 * s, 2, zf + 3, campfire())
    return m, (c, 1, WZ - 1)


def mortuary_temple():
    """Temple before the pyramid: a court of granite pillars, five niches with statues of the king, long offering halls."""
    WX, WZ = 45, 31
    m = Model(WX, 16, WZ)
    c = WX // 2
    pave(m, 0, 0, WX - 1, WZ - 1)
    x0, x1, z0, z1 = 3, WX - 4, 1, 25
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = x in (x0, x0 + 1, x1, x1 - 1) or z in (z1, z1 - 1) or z == z0
            for y in range(1, 9):
                m.set(x, y, z, (mix(GRANITE, x, y, z) if y < 3 else mix(STONE, x, y, z)) if e else None)
            m.set(x, 9, z, CUT if e else None)
    # court with square pillars, roof over the gallery round it
    for x in range(x0 + 2, x1 - 1):
        for z in range(z0 + 1, z1 - 1):
            inner = x0 + 7 <= x <= x1 - 7 and 9 <= z <= z1 - 5
            m.set(x, 9, z, None if inner else SMOOTH)
            m.set(x, 0, z, MC + "polished_basalt[axis=y]" if inner and (x + z) % 2 else CUT if inner else SMOOTH)
    for x in range(x0 + 7, x1 - 6, 4):
        for z in (9, z1 - 5):
            for y in range(1, 9):
                m.set(x, y, z, mix(GRANITE, x, y, z))
    for z in range(9, z1 - 4, 4):
        for x in (x0 + 7, x1 - 7):
            for y in range(1, 9):
                m.set(x, y, z, mix(GRANITE, x, y, z))
    # niches with statues along the back, the middle one leads on to the pyramid
    for k in (-2, -1, 1, 2):
        x = c + 7 * k
        colossus(m, x, 4) if False else None
        for dx in (-2, 2):
            for y in range(1, 9):
                m.set(x + dx, y, 2, mix(GRANITE, x + dx, y, 2)); m.set(x + dx, y, 3, mix(GRANITE, x + dx, y, 3))
        for dx in (-1, 0, 1):
            m.set(x + dx, 1, 2, CUT); m.set(x + dx, 1, 3, st(SMOOTH, "north"))
        m.set(x, 2, 2, SMOOTH); m.set(x, 3, 2, NS + "white_chalk"); m.set(x, 4, 2, BLUE); m.set(x, 5, 2, MC + "smooth_red_sandstone"); m.set(x, 6, 2, YELLOW); m.set(x - 1, 4, 2, st(SMOOTH, "east", "top")); m.set(x + 1, 4, 2, st(SMOOTH, "west", "top"))
        m.set(x, 8, 3, d.lantern())
    for x in range(c - 2, c + 3):
        for y in range(1, 7):
            m.set(x, y, z0, None if abs(x - c) < 2 and y < 5 else mix(GRANITE, x, y, z0))
    m.set(c, 5, z0, GOLD)
    for s in (-1, 1):
        for y in range(1, 7):
            m.set(c + 2 * s, y, z0, RED if y % 2 else SMOOTH)
    # gate and front
    for x in range(c - 3, c + 4):
        for y in range(1, 12):
            for z in (z1 - 1, z1):
                m.set(x, y, z, None if abs(x - c) < 2 and y < 7 else mix(GRANITE, x, y, z) if abs(x - c) == 3 or y > 8 else SMOOTH)
    for x in (c - 1, c, c + 1):
        m.set(x, 7, z1, GOLD if x == c else BLUE)
    for s in (-1, 1):
        for y in range(1, 8):
            m.set(c + 2 * s, y, z1, RED if y % 2 else SMOOTH)
        picture(m, c + 5 * s if s > 0 else c - 12, 1, (z1,), KING[4:], mirror=s < 0)
        for x in (c + 14 * s,):
            picture(m, x - 4, 1, (z1,), GOD[4:], mirror=s < 0)
    cornice(m, x0, z0, x1, z1, 9, colours=[BLUE, SMOOTH, RED, SMOOTH]); cornice(m, c - 3, z1 - 1, c + 3, z1, 11, colours=[GOLD, BLUE])
    frieze(m, x0, z0, x1, z1, 3, [RED])
    m.set(c, 1, 14, CUT); m.set(c - 1, 1, 14, CUT); m.set(c + 1, 1, 14, CUT); m.set(c, 2, 14, campfire())
    for x in (x0 + 4, x1 - 4):
        for z in (7, 12, 17, 21):
            m.set(x, 8, z, d.lantern())
        for z in (10, 15, 19):
            m.set(x - 1 if x < c else x + 1, 1, z, [SU + "urn", pot(), barrel()][z % 3])
    for s in (-1, 1):
        obelisk(m, c + 6 * s, 28, 11)
        lion(m, c + 3 * s, 28, "south")
    return m, (c, 1, WZ - 1)


def sphinx():
    """The sphinx: a lion of rock sixty blocks long with the head of a king, looking south; between its paws stele and altar."""
    WX, WZ = 31, 73
    m = Model(WX, 28, WZ)
    c = WX // 2
    pave(m, 0, 0, WX - 1, WZ - 1)
    def egg(cx, cy, cz, rx, ry, rz, y0=1):
        for x in range(int(cx - rx) - 1, int(cx + rx) + 2):
            for y in range(max(y0, int(cy - ry) - 1), int(cy + ry) + 2):
                for z in range(int(cz - rz) - 1, int(cz + rz) + 2):
                    if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rz) ** 2 <= 1.0:
                        m.set(x, y, z, SMOOTH if y % 4 else MC + "sandstone")
    # body
    egg(c, 4.5, 26, 7.2, 6.6, 24)
    for z in range(8, 45):                                                  # flat underside, back with a ridge
        for x in range(c - 6, c + 7):
            for y in range(1, 6):
                m.set(x, y, z, SMOOTH if y % 4 else MC + "sandstone")
        for x in range(c - 4, c + 5):
            for y in range(6, 11 - (abs(x - c) > 2)):
                m.set(x, y, z, SMOOTH if y % 4 else MC + "sandstone") if z > 10 else None
    for s in (-1, 1):
        egg(c + 6.5 * s, 4.5, 14, 3.4, 5.6, 7.5); egg(c + 7 * s, 1.5, 23, 2.4, 2.6, 7)                 # haunches and hind paws
        egg(c + 5.5 * s, 5, 43, 3.6, 5.2, 5)                                                     # shoulders
        for z in range(42, 66):                                             # forelegs and paws
            for x in range(3, 8):
                for y in range(1, 6 if z < 60 else 5 if z < 64 else 4):
                    if (x in (3, 7) and y == (5 if z < 60 else 4 if z < 64 else 3)) or (z == 65 and x in (3, 7)):
                        continue
                    m.set(c + x * s, y, z, SMOOTH if y % 4 else MC + "sandstone")
        for x in (4, 6):                                                    # claws
            for y in (1, 2, 3):
                m.set(c + x * s, y, 65, MC + "sandstone"); m.set(c + x * s, y, 64, CUT)
    for i, (x, y, z) in enumerate([(c + 8, 1, 6), (c + 9, 1, 7), (c + 10, 1, 8), (c + 10, 1, 9), (c + 11, 1, 10), (c + 11, 2, 11), (c + 11, 3, 12), (c + 11, 4, 13), (c + 11, 4, 14), (c + 11, 5, 15), (c + 11, 5, 16), (c + 11, 5, 17)]):
        m.set(x, y, z, SMOOTH if i < 11 else CUT); m.set(x, max(1, y - 1), z, SMOOTH)                # tail
        for q in range(1, y):
            m.set(x, q, z, SMOOTH)
    # chest and neck
    egg(c, 8, 43, 5.8, 8.5, 5.5)
    for x in range(c - 4, c + 5):
        for y in range(1, 15):
            for z in range(40, 48 - (abs(x - c) > 2)):
                m.set(x, y, z, SMOOTH if y % 4 else MC + "sandstone")
    # head: nemes with stripes, face, uraeus, beard
    zf = 49
    for y in range(13, 26):
        w = {13: 6, 14: 6, 15: 6, 16: 6, 17: 6, 18: 5, 19: 5, 20: 5, 21: 5, 22: 5, 23: 4, 24: 4, 25: 3}[y]
        for x in range(c - w, c + w + 1):
            for z in range(39 + (y > 23), 48 - (1 if y > 23 else 0)):
                edge = abs(x - c) == w and (z in (39, 47) or y > 22)
                if edge:
                    continue
                m.set(x, y, z, YELLOW if y % 2 else BLUE)
    for y in range(9, 14):                                                  # lappets on the chest
        for s in (-1, 1):
            for x in (4, 5):
                for z in (46, 47, 48):
                    m.set(c + x * s, y, z, (YELLOW if y % 2 else BLUE) if z < 48 or y > 9 else None)
    skin = MC + "terracotta"
    for y in range(14, 24):
        w = 3 if 15 < y < 23 else 2
        for x in range(c - w, c + w + 1):
            for z in (47, 48, 49 if 15 <= y <= 22 else 48):
                m.set(x, y, z, skin)
    for x in range(c - 4, c + 5):                                           # golden band over the brow
        m.set(x, 23, 48, GOLD); m.set(x, 23, 49, GOLD) if abs(x - c) < 4 else None
    for s in (-1, 1):
        m.set(c + 2 * s, 20, 49, NS + "white_chalk"); m.set(c + s, 20, 49, MC + "black_terracotta") if False else None
        m.set(c + 2 * s, 20, 49, MC + "black_concrete"); m.set(c + s, 20, 49, NS + "white_chalk"); m.set(c + 3 * s, 20, 49, NS + "white_chalk"); m.set(c + 2 * s, 21, 49, MC + "blue_terracotta"); m.set(c + 3 * s, 21, 49, MC + "blue_terracotta")
        m.set(c + 4 * s, 19, 48, skin); m.set(c + 4 * s, 20, 48, skin)                                    # ears
        m.set(c + s, 16, 49, MC + "red_terracotta")
    for y in (18, 19, 20):
        m.set(c, y, 50, skin if y < 20 else st(MC + "granite", "north"))
    m.set(c, 18, 50, skin)
    m.set(c, 16, 49, MC + "red_terracotta"); m.set(c, 16, 50, st(MC + "red_sandstone", "north", "top")) if False else None
    for y in range(9, 15):                                                  # beard
        for x in (c - 1, c, c + 1):
            for z in (49,) if y > 12 else (49, 50):
                m.set(x, y, z, BLUE if (y + x) % 2 else GOLD) if y < 15 else None
            m.set(x, y, 48, SMOOTH) if m.get(x, y, 48) == AIR else None
    for y in (24, 25, 26):                                                  # cobra on the brow
        m.set(c, y, 48 if y > 24 else 49, GOLD); m.set(c, y, 47, YELLOW)
    m.set(c, 26, 49, MC + "lapis_block"); m.set(c, 25, 49, GOLD)
    # stele of the dream and altar between the paws
    for x in (c - 1, c, c + 1):
        for y in range(1, 6):
            m.set(x, y, 50, MC + "polished_granite")
        m.set(x, 6, 50, sl(MC + "polished_granite") if x != c else MC + "polished_granite")
    m.set(c, 4, 51, st(BRONZE, "north", "top")) if False else None
    m.set(c, 1, 55, CUT); m.set(c, 2, 55, campfire()); m.set(c - 1, 1, 55, sl(SMOOTH)); m.set(c + 1, 1, 55, sl(SMOOTH))
    for z in range(52, WZ):
        for x in (c - 1, c, c + 1):
            m.set(x, 0, z, YELLOW if x == c else BLUE)
    # enclosure, avenue
    for x in range(WX):
        for z in range(WZ):
            if (x in (0, WX - 1) or z == 0) and free(m, x, 1, z):
                m.set(x, 1, z, mix(STONE, x, 1, z)); m.set(x, 2, z, sl(SMOOTH))
    for s in (-1, 1):
        for z in (68, 71):
            ram(m, c + 5 * s, z, -s)
        m.set(c + 11 * s, 1, 68, CUT); m.set(c + 11 * s, 2, 68, campfire()); palm(m, c + 11 * s, 71, h=7)
    return m, (c, 1, WZ - 1)


def sacred_way():
    """Way of the processions from the edge of the plateau to the gate of the mortuary temple, between rams and fires."""
    WX, WZ = 17, 41
    m = Model(WX, 9, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            k = abs(x - c)
            m.set(x, 0, z, YELLOW if k == 0 else SMOOTH if k == 1 else BLUE if k == 2 else CUT if k == 3 else mix(PAVE, x, 0, z) if k < 7 or (x * 3 + z) % 4 else MC + "sand")
    for i, z in enumerate(range(3, WZ - 2, 6)):
        for s in (-1, 1):
            if i % 2 == 0:
                ram(m, c + 5 * s, z, -s)
            else:
                m.set(c + 5 * s, 1, z, CUT); m.set(c + 5 * s, 2, z, campfire())
    for s in (-1, 1):                                                       # flags where it begins
        for y in range(1, 7):
            m.set(c + 7 * s, y, WZ - 2, CEDAR_LOG + "[axis=y]")
        m.set(c + 7 * s, 7, WZ - 2, GOLD); m.set(c + 6 * s, 6, WZ - 2, MC + ("red_wool" if s < 0 else "light_blue_wool"))
    return m, (c, 1, WZ - 1)


def mastaba():
    """Tomb of a high official: sloping sides with false doors, a small chapel with offerings, the shaft to the burial."""
    WX, WZ = 19, 15
    m = Model(WX, 9, WZ)
    c = WX // 2
    pave(m, 0, 0, WX - 1, WZ - 1)
    for y in range(1, 5):
        in_ = 1 + (y > 2)
        for x in range(in_, WX - in_):
            for z in range(in_, WZ - 2 - in_):
                m.set(x, y, z, mix(STONE, x, y, z) if y > 1 else CUT)
    for x in range(2, WX - 2):
        for z in range(2, WZ - 4):
            m.set(x, 5, z, SMOOTH)
    cornice(m, 2, 2, WX - 3, WZ - 5, 5, colours=[RED, SMOOTH])
    for x in range(c - 2, c + 3):                                            # chapel
        for z in range(5, WZ - 3):
            for y in (1, 2, 3):
                m.set(x, y, z, None)
            m.set(x, 0, z, YELLOW if x == c else SMOOTH)
    for y in (1, 2, 3):
        for x in range(c - 2, c + 3):
            m.set(x, y, WZ - 4, None if abs(x - c) < 1 else mix(WHITE, x, y, 0) if y != 2 else RED)
            m.set(x, y, 4, [WHITE[0], RED, BLUE, RED, WHITE[0]][x - c + 2] if y != 3 else YELLOW)
        m.set(c, y, WZ - 5, None); m.set(c, y, WZ - 3, None)
    for x in (c - 2, c - 1, c + 1, c + 2):
        m.set(x, 4, WZ - 4, CUT)
    m.set(c, 4, WZ - 4, GOLD); m.set(c, 1, 5, CUT); m.set(c, 2, 5, SU + "candle_holder[candles=3,face=floor,facing=south,lit=true,waterlogged=false]"); m.set(c - 2, 1, 5, SU + "urn"); m.set(c + 2, 1, 5, pot()); m.set(c - 1, 1, 5, sl(SMOOTH)); m.set(c + 1, 1, 5, sl(SMOOTH)); m.set(c - 2, 1, 8, pot())
    for x in (4, WX - 5):                                                    # false doors on the front
        for y in (1, 2, 3):
            z = WZ - 4 if y < 3 else WZ - 5
            m.set(x, y, z, RED); m.set(x - 1, y, z, SMOOTH); m.set(x + 1, y, z, SMOOTH)
    return m, (c, 1, WZ - 1)


# ------------------------------------------------------------------ the white walls

def white_walls():
    """The wall set of the Roman city (walls.py: same measures, so the planner needs to know nothing) in the dress of
    Memphis, "the white walls": limewashed, a red foot, a painted band, flat towers with sails, a pylon as gate."""
    import walls as w
    band = lambda x, z: (BLUE, SMOOTH, RED, SMOOTH)[(x + z) % 4]
    saved = {k: getattr(w, k) for k in ("face", "ashlar", "plinth", "tower", "STONE", "TILE", "PLANKS", "KEY", "QUOIN", "BANNER")}

    def face(x, y, z, top=None):
        if y == 1:
            return MC + "red_sandstone" if False else CUT
        if y == 2:
            return RED
        if y == top:
            return CUT
        return band(x, z) if y % 7 == 0 else mix(WHITE_LIME, x, y, z)

    def flat(*a, **k):
        saved["tower"](*a, **{**k, "roof": False})
    w.face, w.ashlar, w.plinth, w.tower = face, lambda x, y, z: mix(WHITE_LIME, x, y, z), lambda x, y, z: CUT, flat
    w.STONE, w.TILE, w.PLANKS, w.KEY, w.QUOIN, w.BANNER = CUT, SMOOTH, f"{PALM}_planks", CARVED, SMOOTH, MC + "light_blue_wall_banner[facing={}]"
    swap = (("minecraft:mossy_stone_bricks", CUT), ("minecraft:cracked_stone_bricks", CUT), ("minecraft:stone_bricks", CUT), ("minecraft:stone_brick_", "minecraft:sandstone_"),
            ("supplementaries:stone_tile_stairs", "minecraft:smooth_sandstone_stairs"), ("minecraft:spruce_", PALM + "_"), ("minecraft:red_bed", "minecraft:white_bed"), ("minecraft:stone_brick[", "minecraft:sandstone["))

    def dress(fn, tower=False):
        def make():
            m, off = fn()
            for k, s in list(m.blocks.items()):
                for a, b in swap:
                    s = s.replace(a, b)
                m.blocks[k] = s
            if tower:
                parapet(m, E3, 1, 1, 11, 11, 16)
                reed_mat(m, 3, 3, 9, 9, 16, E3, h=4)
                for x in range(1, 12):
                    for z in range(1, 12):
                        if (x in (1, 11) or z in (1, 11)) and m.get(x, 14, z).split("[")[0] in WHITE_LIME:
                            m.set(x, 14, z, band(x, z))
                m.set(2, 15, 2, tr(PALM, "east", "top"))
                for y in range(9, 15):
                    m.set(2, y, 2, f"{MC}ladder[facing=east,waterlogged=false]")
            return m, off
        return make
    out = {"walls/murus": dress(w.murus), "walls/turris": dress(lambda: w.turris(False), True), "walls/turris_angularis": dress(lambda: w.turris(True), True),
           "walls/turris_angularis_interna": dress(lambda: w.turris(True, True), True), "walls/porta": dress(pylon_gate)}
    done = {k: f() for k, f in out.items()}
    for k, v in saved.items():
        setattr(w, k, v)
    return done


def pylon_gate():
    """City gate: two pylons, a passage five blocks wide and seven high between them, the walkway running through at the height of the wall."""
    import walls as w
    SX, SZ, zc = 25, 17, 5
    m = Model(SX, 30, SZ)
    H, W8 = 18, w.WALK
    for lo, hi in ((1, 9), (15, 23)):
        s = -1 if lo == 1 else 1
        for x in range(lo - 1 if s < 0 else lo, hi + 1 if s < 0 else hi + 2):
            for z in range(0, 13):
                m.set(x, 0, z, CUT)
        pylon(m, lo, hi, 0, 12, H)
        front = (12, 11, 10)
        for x in range(lo, hi + 1):
            picture(m, x, 1, front, ["R"]); picture(m, x, 2, front, ["B" if x % 2 else "Y"]); picture(m, x, 1, (0, 1, 2), ["R"])
        picture(m, lo + (1 if s > 0 else 0), 3, front, KING, mirror=s < 0)
        cx = (lo + hi) // 2
        # guard room with a door to the city, ladder up to the walk and on to the roof
        for x in range(lo + 2, hi - 1):
            for z in range(2, 10):
                for y in (1, 2, 3, 4):
                    m.set(x, y, z, None)
                m.set(x, 0, z, SMOOTH)
        for z in (0, 1):
            for y in (1, 2):
                m.set(cx, y, z, None)
        door(m, cx, 1, 1, "acacia", facing="north"); m.set(cx, 3, 0, GOLD); m.set(cx, 4, 5, d.lantern())
        m.set(lo + 2, 1, 9, barrel()); m.set(hi - 2, 1, 9, chest("north")); m.set(cx, 1, 9, MC + "fletching_table"); m.set(lo + 2, 1, 7, SU + "sack[open=false]")
        # walk through the tower on the height of the wall, chamber beside it
        for x in range(lo - 1, hi + 2):
            for z in range(4, 7):
                for y in (W8 + 1, W8 + 2, W8 + 3):
                    m.set(x, y, z, None)
                m.set(x, W8, z, SMOOTH)
        for x in range(lo + 2, hi - 1):
            for z in range(3, 9):
                for y in range(W8 + 1, W8 + 5):
                    m.set(x, y, z, None)
                m.set(x, W8, z, SMOOTH)
        m.set(cx, W8 + 4, 6, d.lantern()); m.set(lo + 2, W8 + 1, 8, barrel()); m.set(hi - 2, W8 + 1, 8, MC + "white_bed[facing=west,occupied=false,part=head]"); m.set(hi - 1 - 2, W8 + 1, 8, None) if False else None
        m.set(hi - 2, W8 + 1, 8, chest("north"))
        slit(m, cx, W8 + 2, 10); slit(m, cx, W8 + 2, 11); slit(m, cx, W8 + 2, 9)
        lx = lo + 2 if s < 0 else hi - 2
        for y in range(1, H + 1):
            m.set(lx, y, 3 if False else 4, f"{MC}ladder[facing={'east' if s < 0 else 'west'},waterlogged=false]")
        m.set(lx, H, 4, tr(PALM, "east" if s < 0 else "west", "top")) if False else m.set(lx, H + 1, 4, tr(PALM, "east" if s < 0 else "west", "bottom"))
        for x in range(lo - 1, hi + 2):                                      # roof behind a breastwork
            for z in range(0, 13):
                if m.get(x, H + 1, z) == SMOOTH and (m.get(x - 1, H + 1, z) == AIR or m.get(x + 1, H + 1, z) == AIR or m.get(x, H + 1, z - 1) == AIR or m.get(x, H + 1, z + 1) == AIR):
                    put(m, x, H + 2, z, sl(SMOOTH) if (x + z) % 2 else SMOOTH)
        for k, x in enumerate((lo + 2, hi - 2)):
            for y in range(1, H + 5):
                m.set(x, y, 13, CEDAR_LOG + "[axis=y]")
            m.set(x, H + 5, 13, GOLD); m.set(x + 1, H + 4, 13, MC + ("light_blue_wool" if k else "yellow_wool")); m.set(x + 2, H + 4, 13, MC + ("light_blue_wool" if k else "yellow_wool"))
    w.wall_column(m, 0, zc, arcade=False); w.wall_column(m, SX - 1, zc, arcade=False)
    for x in (0, SX - 1):
        for z in (4, 5, 6):
            for y in (W8 + 1, W8 + 2, W8 + 3):
                m.set(x, y, z, None)
    # passage and the bridge above it
    for x in range(10, 15):
        for z in range(0, 13):
            m.set(x, 0, z, SMOOTH if x != 12 else YELLOW)
            for y in range(1, 8):
                m.set(x, y, z, None)
            if 2 <= z <= 10:
                m.set(x, W8, z, SMOOTH if 3 < z < 7 else CUT)
                for y in range(W8 + 1, W8 + 5):
                    m.set(x, y, z, None)
        for z in (2, 10):
            for y in (W8 + 1,):
                m.set(x, y, z, GOLD if x == 12 else BLUE if x in (11, 13) else RED)
            m.set(x, W8 + 2, z, sl(SMOOTH)); m.set(x, W8, z, SMOOTH)
        m.set(x, W8, 11, st(SMOOTH, "north", "top")); m.set(x, W8, 1, st(SMOOTH, "south", "top"))
    for x in (10, 14):
        for z in (2, 6, 10):
            m.set(x, 7, z, st(SMOOTH, "west" if x == 10 else "east", "top"))
    m.set(12, 7, 6, d.lantern())
    for x in range(10, 15):
        for z in (13, 14):
            m.set(x, 0, z, SMOOTH)
    return m, (12, 1, zc)


PIECES = {"capital/agora": agora, "capital/great_palace": great_palace, "capital/ptah_temple": ptah_temple, "capital/barracks": barracks, "capital/bazaar": bazaar,
          "capital/house_of_life": house_of_life, "capital/dockyard": dockyard, "capital/lake": lake, "capital/garden_court": garden_court,
          "wonder/great_pyramid": great_pyramid, "wonder/queen_pyramid": queen_pyramid, "wonder/mortuary_temple": mortuary_temple, "wonder/sphinx": sphinx,
          "wonder/sacred_way": sacred_way, "wonder/mastaba": mastaba}
PIECES.update({f"capital/{k}": (lambda k=k: small(k)) for k in ("well", "obelisk", "statue", "oven", "shrine")})

if __name__ == "__main__":
    import os
    here = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/egypt"))
    for sub in ("walls", "capital", "wonder"):
        os.makedirs(os.path.join(here, sub), exist_ok=True)
    want = sys.argv[1:]
    todo = {k: f for k, f in PIECES.items() if not want or any(q in k for q in want)}
    write({k: f for k, f in todo.items() if not k.startswith("wonder/")}, "egypt")
    for k, f in todo.items():                                               # without trimming: the open sky over a pyramid is part of it
        if k.startswith("wonder/"):
            m, off = f()
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print("wrote egypt/" + k, f"{m.sx}x{m.sy}x{m.sz}")
    if not want or "walls" in want:
        from gen_roma import clear_doors
        for k, (m, off) in white_walls().items():
            clear_doors(m)
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print("wrote egypt/" + k, f"{m.sx}x{m.sy}x{m.sz}")
