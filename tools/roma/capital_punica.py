"""Carthage, capital of the Carthaginians (docs/systeme/hauptstaedte.md): the square of Tanit, the palace of the suffetes, the
temple of Eshmun on its great stair, the purple market, barracks with stalls for elephants, squares, the triple wall, and
before the city the wonder: the Cothon, the round harbour of the war fleet with the tower of the admiral on its island.

    python3 tools/roma/capital_punica.py [part of a name ...]

Front = south (+z), anchor = front centre on the ground. Squares carry spots for the townspeople, see squares.py.
"""
import math, sys
from peoples_punica import *
from squares import new, spot, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK, toward
from capital_graecia import trireme, pick
import ornament as o

GOLD = "rebuildrome:gilded_stone"
BRONZE = MC + "waxed_cut_copper"
YELLOW = NS + "yellow_kaolin"
WATER = MC + "water[level=0]"
FIRE = campfire()
BIG_FIRE = MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]"
STATUE = SU + "statue[facing={},powered=false,waterlogged=false]"
STONES = [MC + "sandstone", MC + "cut_sandstone", MC + "smooth_sandstone", MC + "sandstone"]
KERB = [CUT, SMOOTH, CUT]
AIR_ = AIR


def lime(x, y, z):
    return mix(LIME, x, y, z)


def chain(m, x, y, z, n=1):
    for k in range(n):
        m.set(x, y - k, z, MC + "chain[axis=y,waterlogged=false]")
    m.set(x, y - n, z, d.lantern())


def gap(m, x0, x1, z0, z1, y, h, head=CUT):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for k in range(h):
                m.set(x, y + k, z, None)
            if head:
                m.set(x, y + h, z, head)


def merchantman(m, xc, zc, y, sail=("purple_wool", "white_wool"), L=11):
    """Round-bellied merchant ship lying along x, a horse's head at the bow; y = water line (top water block)."""
    hull = f"{CEDAR}_planks"
    for i in range(-L, L + 1):
        w = 4 if abs(i) < L - 5 else 3 if abs(i) < L - 3 else 2 if abs(i) < L - 1 else 0
        for dz in range(-w, w + 1):
            e = abs(dz) == w or abs(i) == L
            if w > 1 or dz == 0:
                m.set(xc + i, y - 1, zc + dz, hull)
            m.set(xc + i, y, zc + dz, hull)
            m.set(xc + i, y + 1, zc + dz, PURPLE if e and abs(i) < L - 1 else hull)
            m.set(xc + i, y + 2, zc + dz, hull if e and abs(i) > L - 4 else sl(CEDAR) if e else None)
    for k in range(2, 16):
        m.set(xc, y + k, zc, f"{CEDAR}_log[axis=y]")
    for dz in range(-6, 7):
        m.set(xc + 1, y + 14, zc + dz, f"{CEDAR}_log[axis=z]")
        for k in range(6, 14):
            if abs(dz) < 6:
                m.set(xc + 1, y + k, zc + dz, MC + sail[0 if (dz + 6) // 3 % 2 == 0 else 1])
    m.set(xc, y + 16, zc, MC + "purple_wool")
    for k, (dx, b) in enumerate(((L, hull), (L, hull), (L, hull), (L + 1, hull), (L + 1, YELLOW))):       # horse's head
        m.set(xc + dx, y + 2 + k, zc, b)
    m.set(xc + L + 2, y + 5, zc, hull); m.set(xc + L, y + 6, zc, MC + "black_wool"); m.set(xc + L, y + 5, zc, MC + "black_wool")
    for k in range(3):                                                    # stern, curled
        m.set(xc - L, y + 2 + k, zc, hull if k < 2 else GOLD)
    for i, (dx, dz) in enumerate(((-3, -2), (-3, 0), (-4, 1), (3, 2), (4, -1), (5, 0), (-5, -1), (4, 2), (3, -2), (-3, 2))):
        m.set(xc + dx, y + 2, zc + dz, [pot(), SU + "urn", barrel(), SU + "sack[open=false]", MC + "purple_wool"][i % 5])
    for dx in (-L + 2, -L + 3, -L + 4):                                   # cabin
        for dz in (-1, 0, 1):
            m.set(xc + dx, y + 2, zc + dz, hull if dz else None); m.set(xc + dx, y + 3, zc + dz, hull if dz else None); m.set(xc + dx, y + 4, zc + dz, sl(CEDAR))


def cothon():
    """The round harbour of the war fleet: thirty ship sheds behind a ring of columns, the island with the admiral's tower and its
    own sheds, a bridge, and south of it the harbour of the merchants behind a chain. The ground lies four blocks above the bed."""
    N, G, S = 121, 5, 45
    m = Model(N, 46, N + S)
    c = N // 2
    RI, RW, RS = 23, 37, 55                                               # island, water, sheds up to here
    top = N + S
    bx0, bx1, bz0, bz1 = 14, N - 15, N + 1, N + S - 8                       # basin of the merchants
    chan = 5                                                              # half width of the channel
    secs = 30
    for x in range(N):
        for z in range(top):
            q = math.hypot(x - c, z - c)
            wet = RI < q <= RW or q > RI and abs(x - c) <= chan and z > c and z <= bz0 or bx0 <= x <= bx1 and bz0 <= z <= bz1
            if wet:
                m.set(x, 0, z, MC + ("gravel" if (x * 7 + z * 3) % 5 else "sand"))
                for y in range(1, G):
                    m.set(x, y, z, WATER)
                continue
            near = any((RI < math.hypot(x + a - c, z + b - c) <= RW) or (math.hypot(x + a - c, z + b - c) > RI and abs(x + a - c) <= chan and c < z + b <= bz0) or (bx0 <= x + a <= bx1 and bz0 <= z + b <= bz1)
                       for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1)))
            if near:
                for y in range(G):
                    m.set(x, y, z, CUT if y == G - 1 else pick(STONES, x, y, z))
            elif q <= RS + 5 or z > N - 8:
                m.set(x, G - 1, z, pick(PAVE, x, 0, z))
            else:
                m.set(x, G - 1, z, GRASS)
    y0 = G
    # ---- ring of sheds
    H = 8                                                                 # height of the walls
    def sector(x, z):
        a = (math.degrees(math.atan2(z - c, x - c)) + 360 + 6) % 360      # sectors of 12 degrees, one in the middle of each quarter
        return int(a // 12), a % 12
    for x in range(N):
        for z in range(N):
            q = math.hypot(x - c, z - c)
            if not RW + 0.5 < q <= RS + 0.5 or abs(x - c) <= chan + 1 and z > c:
                continue
            s_, f = sector(x, z)
            f = min(f, 12 - f) * math.pi / 180 * q                        # distance to the wall between two sheds
            gate = abs(z - c) <= 2 and x != c or abs(x - c) <= 2 and z < c             # ways in from north, east and west
            back = q > RS - 0.5
            border = f < 0.5 and q > RW + 2.5 and not gate
            if gate:
                m.set(x, G - 1, z, SMOOTH if (abs(x - c) if z < c - 5 else abs(z - c)) < 2 else PURPLE)
            else:
                m.set(x, G - 1, z, f"{CEDAR}_log[axis=y]" if int(q) % 4 == 0 and 1.4 < f < 3.1 else MC + "gravel" if f < 3.1 and q > RW + 3 else pick(PAVE, x, 0, z))
            if back and not gate:
                for y in range(y0, y0 + H + 1):
                    m.set(x, y, z, pick(STONES, x, y, z) if y < y0 + 2 else PURPLE if y == y0 + H else RED if y == y0 + 2 else lime(x, y, z))
            elif border:
                for y in range(y0, y0 + H):
                    m.set(x, y, z, pick(STONES, x, y, z) if y < y0 + 2 else lime(x, y, z))
            if gate and back:
                for y in range(y0 + 5, y0 + H + 1):
                    m.set(x, y, z, PURPLE if y == y0 + H else CUT if y == y0 + 5 else lime(x, y, z))
            # roof over the ring: terraces of plaster, a parapet with purple teeth, a higher step in the middle
            lift = 1 if q > RW + 5 else 0
            m.set(x, y0 + H + lift, z, CUT if q < RW + 1.6 else f"{CEDAR}_planks" if False else SMOOTH if (x + z) % 5 else CUT)
            if f < 0.6 and RW + 6.2 < q < RS - 0.5:                       # a ridge over every wall between two sheds
                m.set(x, y0 + H + 2, z, sl(SMOOTH) if int(q) % 6 else PURPLE)
            if lift and q <= RW + 6.2:
                m.set(x, y0 + H, z, PURPLE)
            if back or q < RW + 1.5:
                m.set(x, y0 + H + lift + 1, z, lime(x, 0, z) if (int(math.degrees(math.atan2(z - c, x - c)) + 360) // 2) % 2 or not back else PURPLE)
                if back and (int(math.degrees(math.atan2(z - c, x - c)) + 360) // 2) % 2 == 0:
                    m.set(x, y0 + H + lift + 2, z, sl(SMOOTH))
    for k in range(secs):                                                 # two columns before every shed, lamps, stores
        for a in (k * 12 - 2.0, k * 12 + 2.0) if False else (k * 12 + 6,):
            x, z = c + int(round((RW + 1.4) * math.cos(math.radians(a)))), c + int(round((RW + 1.4) * math.sin(math.radians(a))))
            if abs(x - c) <= chan + 1 and z > c:
                continue
            for y in range(y0, y0 + H):
                m.set(x, y, z, o.pillar("pillar_base" if y == y0 else "pillar_capital" if y == y0 + H - 1 else "pillar_column", GOLD if y == y0 + H - 1 else PURPLE if y == y0 + 1 else CUT))
        a = math.radians(k * 12)
        put(m, c + int(round((RW + 5) * math.cos(a))), y0 + H - 1, c + int(round((RW + 5) * math.sin(a))), d.lantern())
        if k % 15 == 0 or k in (7, 8, 22, 23):
            pass
        for j, r in enumerate((RS - 2, RS - 3)):
            x, z = c + int(round(r * math.cos(a + 0.03 * (1 if j else -1)))), c + int(round(r * math.sin(a + 0.03 * (1 if j else -1))))
            if m.get(x, y0, z) == AIR and not (abs(z - c) <= 3 or abs(x - c) <= 3):
                m.set(x, y0, z, [barrel(), f"{CEDAR}_log[axis=x]", SU + "sack[open=false]", pot(), MC + "white_wool", f"{CEDAR}_log[axis=z]", BRONZE][(k + j * 3) % 7])
        # a hull on the slip in every third shed: ribs of cedar, the ram towards the water
        if k % 3 == 1 and not (abs(math.cos(a)) > 0.97 or abs(math.sin(a)) > 0.97):
            for t in range(0, 13):
                r = RW + 3.5 + t
                w = 0 if t < 2 or t > 11 else 1
                for e in range(-w * 2, w * 2 + 1):
                    x, z = c + (r * math.cos(a) - e * 0.6 * math.sin(a)), c + (r * math.sin(a) + e * 0.6 * math.cos(a))
                    x, z = int(round(x)), int(round(z))
                    m.set(x, y0, z, f"{CEDAR}_planks"); m.set(x, y0 + 1, z, PURPLE if abs(e) == 2 * w and w else f"{CEDAR}_planks") if t > 0 else m.set(x, y0, z, BRONZE)
    for (x, z, f) in ((c, c - RS, "north"), (c + RS, c, "east"), (c - RS, c, "west")):       # gates outside: posts with golden capitals, sign of Tanit
        for e in (-3, 3):
            px, pz = (x + e, z + (-1 if f == "north" else 0)) if f == "north" else (x + (1 if f == "east" else -1), z + e)
            for y in range(y0, y0 + H + 3):
                m.set(px, y, pz, GOLD if y == y0 + H + 2 else PURPLE if y == y0 + 1 else CUT)
            m.set(px, y0 + H + 3, pz, FIRE)
    # ---- island: quay, twelve open sheds round it, in the middle the tower
    for x in range(c - RI, c + RI + 1):
        for z in range(c - RI, c + RI + 1):
            q = math.hypot(x - c, z - c)
            if q > RI:
                continue
            a = (math.degrees(math.atan2(z - c, x - c)) + 360 + 15) % 360
            f = min(a % 30, 30 - a % 30) * math.pi / 180 * q
            way = abs(x - c) <= 2 or abs(z - c) <= 2
            m.set(x, G - 1, z, SMOOTH if way else MC + "gravel" if 11 < q < 20 and f > 1 else pick(PAVE, x, 0, z))
            if 10.5 < q <= 20.5 and not way:
                if f < 0.5 or q <= 11.5:
                    for y in range(y0, y0 + 6):
                        m.set(x, y, z, pick(STONES, x, y, z) if y < y0 + 2 else lime(x, y, z))
                if q > 19.5 and (f < 0.6 or a % 30 > 13.5 and a % 30 < 16.5 and False):
                    for y in range(y0, y0 + 6):
                        m.set(x, y, z, o.pillar("pillar_base" if y == y0 else "pillar_capital" if y == y0 + 5 else "pillar_column", GOLD if y == y0 + 5 else CUT))
                m.set(x, y0 + 6, z, CUT if q > 19.5 or q < 11.5 else SMOOTH if (x + z) % 5 else CUT)
                if q > 19.5:
                    m.set(x, y0 + 7, z, PURPLE if (x + z) % 2 else lime(x, 7, z))
    # tower: three round storeys, each narrower, arches, purple bands, on top the great fire under a canopy
    y = y0
    for r, h in ((9.5, 9), (7.5, 9), (5.5, 9)):
        for x in range(c - 11, c + 12):
            for z in range(c - 11, c + 12):
                q = math.hypot(x - c, z - c)
                if q <= r + 0.4:
                    wall_ = q > r - 0.7
                    for k in range(h):
                        m.set(x, y + k, z, (pick(STONES, x, y + k, z) if k < 2 and y == y0 else PURPLE if k == h - 2 else CUT if k == h - 1 or k == 0 else lime(x, y + k, z)) if wall_ else None)
                    m.set(x, y - 1, z, mix(SIGN, x, y, z) if not wall_ else m.get(x, y - 1, z) if y > y0 else CUT)
                    m.set(x, y + h - 1, z, f"{CEDAR}_planks" if not wall_ else CUT)
                elif q <= r + 1.3:
                    m.set(x, y + h - 1, z, sl(SMOOTH, "top"))
        for i in range(12):                                               # windows
            a = math.radians(i * 30 + 15)
            x, z = c + int(round(r * math.cos(a))), c + int(round(r * math.sin(a)))
            for k in (3, 4):
                m.set(x, y + k, z, PANE)
        for dx, dz in ((0, 1), (0, -1), (1, 0), (-1, 0)):                  # doors on four sides below, above only to the terraces
            for t in range(int(r) - 1, int(r) + 2):
                for w in ((-1, 0, 1) if y == y0 else (0,)):
                    x, z = c + dx * t + (w if dz else 0), c + dz * t + (w if dx else 0)
                    if math.hypot(x - c, z - c) <= r + 0.4:
                        for k in range(0, 4 if y == y0 else 2):
                            if k or y == y0 or True:
                                m.set(x, y + k, z, None)
                        m.set(x, y + (4 if y == y0 else 2), z, GOLD)
        y += h
    for x in range(c - 6, c + 7):                                         # platform with parapet and lantern house
        for z in range(c - 6, c + 7):
            q = math.hypot(x - c, z - c)
            if 5.0 < q <= 6.2:
                m.set(x, y, z, PURPLE if (x + z) % 2 else lime(x, y, z))
                m.set(x, y - 1, z, CUT)
    for dx in (-2, 2):
        for dz in (-2, 2):
            for k in range(5):
                m.set(c + dx, y + k, c + dz, CUT if k in (0, 4) else SMOOTH)
    for x in range(c - 3, c + 4):
        for z in range(c - 3, c + 4):
            m.set(x, y + 5, z, CUT if max(abs(x - c), abs(z - c)) == 3 else BRONZE)
            if max(abs(x - c), abs(z - c)) <= 1:
                m.set(x, y + 6, z, BRONZE)
    m.set(c, y + 7, c, GOLD); m.set(c, y + 8, c, GOLD)
    m.set(c, y, c, CUT); m.set(c, y + 1, c, BIG_FIRE)
    m.set(c - 1, y - 1, c - 1, None)
    # inside: spiral ladder along the wall, storerooms, the admiral's table with the chart
    yy = y0
    for i, r in enumerate((9.5, 7.5, 5.5)):
        lx, lz = c - 3, c - 3
        for k in range(9):
            m.set(lx, yy + k, lz, f"{MC}ladder[facing=south,waterlogged=false]"); m.set(lx, yy + k, lz - 1, CUT)
        m.set(lx, yy + 8, lz, f"{MC}ladder[facing=south,waterlogged=false]")
        for x, z in ((c + 3, c - 3), (c + 3, c + 3)):
            m.set(x, yy, z, [barrel(), chest("west"), MC + "bookshelf"][i]); m.set(x - 1, yy, z, [pot(), barrel(), MC + "bookshelf"][i])
        chain(m, c, yy + 7, c + 1, 2)
        yy += 9
    for x in (c - 1, c, c + 1):
        m.set(x, y0 + 9, c + 1, MC + "dark_oak_slab[type=top,waterlogged=false]"); m.set(x, y0 + 10, c + 1, MC + ("light_blue", "yellow", "light_blue")[x - c + 1] + "_carpet")
    m.set(c, y0 + 9, c - 1, st(CEDAR, "north")); m.set(c + 2, y0 + 18, c, st(CEDAR, "east"))
    # bridge to the north quay
    for z in range(c - RW - 1, c - RI + 2):
        k = min(z - (c - RW - 1), c - RI + 1 - z)
        lift = min(2, k // 2)
        for x in range(c - 2, c + 3):
            m.set(x, G - 1 + lift, z, f"{CEDAR}_planks" if abs(x - c) < 2 else CUT)
            if k in (2, 3) and k % 2 == 0 and False:
                pass
        up = min(2, max(0, (k - 1)) // 2) if k else 0
        if lift > up:
            for x in range(c - 1, c + 2):
                m.set(x, G - 1 + lift, z, st(CEDAR, "south" if z < c - (RW + RI) / 2 else "north"))
        for x in (c - 2, c + 2):
            m.set(x, G + lift, z, fence(CEDAR))
        if (z - c + RW) % 5 == 1:
            for x in (c - 2, c + 2):
                for y_ in range(0, G - 1 + lift):
                    m.set(x, y_, z, CUT)
                m.set(x, G + 1 + lift, z, d.lantern(False))
    # ---- ships
    for s in (-1, 1):
        trireme(m, c + 30 * s, c - 13, G - 1, n=27, bow=1, cloth=("purple_wool", "white_wool", "yellow_wool"))
    merchantman(m, c - 31, bz0 + 12, G - 1); merchantman(m, c + 31, bz0 + 22, G - 1, sail=("orange_wool", "white_wool"))
    from harbours import pier                                             # berths for the ships that sail between the harbours
    for s in (-1, 1):
        pier(m, c + 12 * s, bz0, bz0 + 20, planks=f"{CEDAR}_planks", half=1)
        for x in range(c + 12 * s - 1, c + 12 * s + 2):
            m.set(x, G, bz0 - 1, st(CEDAR, "south"))
    # ---- channel: two towers and a chain; bridge is not needed, the quays meet round the basin
    for s in (-1, 1):
        tx, tz = c + s * (chan + 4), c + RS + 3
        for x in range(tx - 3, tx + 4):
            for z in range(tz - 3, tz + 4):
                e = max(abs(x - tx), abs(z - tz)) == 3
                for y in range(y0, y0 + 13):
                    m.set(x, y, z, (pick(STONES, x, y, z) if y < y0 + 3 else PURPLE if y == y0 + 11 else RED if y == y0 + 3 else lime(x, y, z)) if e else (SMOOTH if y == y0 + 12 else None))
                if e:
                    m.set(x, y0 + 13, z, lime(x, 0, z) if (x + z) % 2 else PURPLE); m.set(x, y0 + 14, z, sl(SMOOTH)) if (x + z) % 2 else None
        for y in (y0, y0 + 1):
            m.set(tx + 3 * s, y, tz, None)
        m.set(tx + 3 * s, y0 + 2, tz, GOLD)
        for y in range(y0, y0 + 13):
            m.set(tx, y, tz - 2, f"{MC}ladder[facing=south,waterlogged=false]")
        for y in (y0 + 6, y0 + 7):
            m.set(tx, y, tz + 3, PANE); m.set(tx - 3 * s, y, tz, PANE)
        m.set(tx, y0 + 13, tz + 1, CUT); m.set(tx, y0 + 14, tz + 1, FIRE); m.set(tx - 2, y0, tz + 2, barrel()); m.set(tx + 2, y0, tz + 2, chest("north")); m.set(tx, y0 + 10, tz + 1, d.lantern()); m.set(tx, y0 + 11, tz + 1, MC + "chain[axis=y,waterlogged=false]")
    for x in range(c - chan, c + chan + 1):
        m.set(x, G - 1, c + RS + 3, MC + "chain[axis=x,waterlogged=true]")
    # ---- quays of the merchants: sails over goods, cranes, palms, columns with fires
    y = G
    for i, x in enumerate(range(bx0 + 4, bx1 - 6, 12)):
        z = bz1 + 3
        if x - 1 <= c + 6 and x + 6 >= c - 6:                              # the way out to the sea is dug here
            continue
        cols = [("purple", "white"), ("orange", "white"), ("red", "yellow")][i % 3]
        canopy(m, x, z, x + 5, z + 2, y, list(cols), CEDAR, h=4)
        for k in range(1, 5):
            m.set(x + k, y, z + 1, [barrel(), pot(), SU + "sack[open=false]", MC + "purple_wool", SU + "urn", MC + "hay_block[axis=y]"][(i * 2 + k) % 6])
        put(m, x + 2, y + 1, z + 1, [pot(), barrel(), SU + "urn"][i % 3])
    for s in (-1, 1):
        x = bx0 - 6 if s < 0 else bx1 + 6
        for z in (bz0 + 6, bz0 + 18, bz0 + 30):
            palm(m, x, z, y=y, h=7, lean=-s)
        for z in (bz0 + 12, bz0 + 24):
            for k in range(5):
                m.set(x, y + k, z, CUT if k in (0, 4) else SMOOTH)
            m.set(x, y + 5, z, FIRE)
        cx = bx0 - 3 if s < 0 else bx1 + 3
        for k in range(9):
            m.set(cx, y + k, bz0 + 14, f"{CEDAR}_log[axis=y]")
        for k in range(6):
            m.set(cx - s * k, y + 9, bz0 + 14, f"{CEDAR}_log[axis=x]")
        for k in range(4):
            m.set(cx - s * 5, y + 8 - k, bz0 + 14, MC + "chain[axis=y,waterlogged=false]")
        m.set(cx - s * 5, y + 4, bz0 + 14, barrel()); m.set(cx + s, y + 9, bz0 + 14, CUT); m.set(cx + s, y + 8, bz0 + 14, CUT)
    for s in (-1, 1):                                                     # palms in the corners of the round
        for a in (35, 45, 55):
            for up in (-1, 1):
                x, z = c + int(round((RS + 5 + (a == 45) * 6) * math.cos(math.radians(a)))) * s, c + up * int(round((RS + 5 + (a == 45) * 6) * math.sin(math.radians(a))))
                if 0 < x < N - 1 and 0 < z < N - 9:
                    palm(m, x, z, y=y, h=6 + a % 3, lean=0)
    return m, (c, G, top - 1)



# ------------------------------------------------------------------ squares

def agora():
    """The square of Carthage: the sign of Tanit on a stepped base over a basin, fountains, two pillars of Melqart, the bench of the
    judges, palms, market stalls under purple sails."""
    n = 37
    m = new(n, 20, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            e = max(abs(x - c), abs(z - c))
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, CUT if e == c else PURPLE if e == c - 1 and (x + z) % 3 == 0 else SMOOTH if e == c - 1 else CUT if (x - c) % 6 == 0 or (z - c) % 6 == 0 else mix(SIGN, x, 0, z) if q > 9 else mix(PAVE, x, 0, z))
    for x in range(c - 7, c + 8):                                         # basin round the sign
        for z in range(c - 7, c + 8):
            q = math.hypot(x - c, z - c)
            if q <= 7.4:
                m.set(x, 0, z, WATER if 3.4 < q <= 6.4 else CUT)
                if q > 6.4:
                    m.set(x, 1, z, sl(SMOOTH))
                if q <= 3.4:
                    m.set(x, 1, z, SMOOTH)
                if q <= 2.3:
                    m.set(x, 2, z, CUT)
    for k in range(4):                                                    # Tanit: triangle, bar with raised hands, disc and crescent
        for dx in range(-(3 - k), 4 - k):
            m.set(c + dx, 3 + k, c, YELLOW if abs(dx) == 3 - k else PURPLE)
    for dx in range(-3, 4):
        m.set(c + dx, 7, c, GOLD)
    for dx in (-3, 3):
        m.set(c + dx, 8, c, GOLD); m.set(c + dx, 9, c, GOLD)
    for dx, dy in ((0, 8), (-1, 9), (0, 9), (1, 9), (-1, 10), (0, 10), (1, 10), (0, 11)):
        m.set(c + dx, dy, c, GOLD)
    for dx, dy in ((-2, 12), (-1, 12), (0, 12), (1, 12), (2, 12), (-3, 13), (3, 13)):
        m.set(c + dx, dy, c, YELLOW)
    for dx in (-2, 2):
        for dz in (-2, 2):
            m.set(c + dx, 2, c + dz, FIRE) if abs(dx) + abs(dz) < 4 else None
    for dx, dz in ((0, 1), (0, -1)):
        m.set(c, 2, c + 2 * dz, FIRE)
    for i in range(4):
        x, z = c + (0, 9, 0, -9)[i], c + (9, 0, -9, 0)[i]
        spot(m, VIEW if i else PRAY, x, 1, z, toward(x, z, c, c))
    for i in range(4):
        x, z = c + (5, -5, 5, -5)[i], c + (8, 8, -8, -8)[i]
        spot(m, WET, x, 1, z, toward(x, z, c, c)) if m.get(x, 1, z) == AIR else None
    for s in (-1, 1):                                                     # the two pillars of Melqart in the south
        for y in range(1, 13):
            for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                m.set(c + 6 * s + dx, y, n - 5 + dz, (CUT if y in (1, 11, 12) else (BRONZE if s < 0 else MC + "emerald_block" if False else GOLD) if y in (6, 10) else SMOOTH) if dx == dz == 0 or y < 12 else None)
        m.set(c + 6 * s, 12, n - 5, CUT); m.set(c + 6 * s, 13, n - 5, FIRE)
    # judges' bench in the north under a sail
    for x in range(c - 5, c + 6):
        for z in range(1, 5):
            m.set(x, 1, z, SMOOTH if z < 4 else st(SMOOTH, "north") if abs(x - c) < 5 else CUT)
    for x in range(c - 4, c + 5, 2):
        m.set(x, 2, 1, st(CEDAR, "north")); spot(m, SIT, x, 2, 1, "south")
    canopy(m, c - 5, 1, c + 5, 3, 2, ["purple", "white"], CEDAR, h=5)
    m.set(c, 2, 3, MC + "lectern[facing=north,has_book=false,powered=false]"); spot(m, TALK, c - 2, 1, 6, "north"); spot(m, TALK, c + 2, 1, 6, "north")
    for i, (x, z) in enumerate(((3, 9), (3, 17), (3, 25), (n - 8, 9), (n - 8, 17), (n - 8, 25))):               # stalls on both sides
        canopy(m, x, z, x + 4, z + 3, 1, [["purple", "white"], ["orange", "white"], ["red", "yellow"]][i % 3], CEDAR, h=4)
        inn = x + 3 if x < c else x + 1
        for k in (1, 2):
            m.set(inn, 1, z + k, f"{CEDAR}_planks"); m.set(inn, 2, z + k, [MC + "purple_carpet", pot(), MC + "melon", SU + "urn", MC + "honeycomb_block", MC + "orange_carpet"][(i + k) % 6])
        m.set(x if x < c else x + 4, 1, z + 1, [barrel(), MC + "purple_wool", SU + "sack[open=false]"][i % 3]) if m.get(x if x < c else x + 4, 1, z + 1) == AIR else None
        look = "east" if x < c else "west"
        spot(m, SELL, inn + (-1 if x < c else 1), 1, z + 1, look); spot(m, BUY, inn + (2 if x < c else -2), 1, z + 2, "west" if x < c else "east")
    for x, z in ((9, 4), (n - 10, 4), (9, n - 5), (n - 10, n - 5), (4, n - 4), (n - 5, n - 4), (4, 4), (n - 5, 4)):
        palm(m, x, z, h=7 + (x + z) % 3, soil=MC + "coarse_dirt")
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            put(m, x + dx, 1, z + dz, sl(SMOOTH))
    spot(m, PLAY, c - 4, 1, c + 11, "east")
    return m, (c, 1, n - 1)


def corner(kind):
    """Little squares between the houses."""
    n = {"stele": 7, "oven": 7, "cistern": 9, "bench": 7, "melqart": 9}[kind]
    m = new(n, 14, n)
    c = n // 2
    for x in range(n):
        for z in range(n):
            e = max(abs(x - c), abs(z - c))
            m.set(x, 0, z, CUT if e == c else mix(SIGN, x, 0, z))
    if kind == "stele":
        for dx in (-1, 0, 1):
            m.set(c + dx, 1, 2, CUT); m.set(c + dx, 1, 3, sl(SMOOTH))
        m.set(c, 2, 2, SMOOTH); m.set(c, 3, 2, MC + "chiseled_sandstone"); m.set(c, 4, 2, YELLOW)
        m.set(c - 1, 2, 2, pot()); m.set(c + 1, 2, 2, SU + "urn"); m.set(1, 1, 1, FIRE); m.set(n - 2, 1, 1, FIRE)
        spot(m, PRAY, c, 1, 5, "north")
    elif kind == "oven":
        for x in range(2, 5):
            for z in range(1, 4):
                m.set(x, 1, z, MC + "packed_mud"); m.set(x, 2, z, MC + "packed_mud" if x == 3 or z == 2 else sl(MC + "mud_brick"))
        m.set(3, 1, 3, MC + "furnace[facing=south,lit=true]"); m.set(3, 3, 2, sl(MC + "mud_brick")); m.set(1, 1, 2, SU + "sack[open=false]"); m.set(5, 1, 2, barrel()); m.set(5, 1, 4, f"{CEDAR}_planks"); m.set(5, 2, 4, MC + "white_carpet")
        spot(m, SELL, 3, 1, 4, "north"); spot(m, TALK, 1, 1, 5, "east")
    elif kind == "cistern":
        for x in range(c - 2, c + 3):
            for z in range(c - 2, c + 3):
                e = max(abs(x - c), abs(z - c)) == 2
                m.set(x, 0, z, CUT if e else WATER); m.set(x, 1, z, (SMOOTH if (x + z) % 2 else CUT) if e else None)
        for s in (-1, 1):
            for y in (2, 3):
                m.set(c + 2 * s, y, c, fence(CEDAR))
        for dx in range(-2, 3):
            m.set(c + dx, 4, c, f"{CEDAR}_log[axis=x]")
        m.set(c, 3, c, MC + "chain[axis=y,waterlogged=false]"); m.set(c, 2, c, barrel())
        jars(m, [(1, 1), (2, 1), (n - 2, 1)]); spot(m, WET, c, 1, c + 3, "north"); spot(m, WET, 1, 1, c, "east"); spot(m, TALK, n - 2, 1, n - 2, "west")
    elif kind == "bench":
        palm(m, c, c, h=7, soil=MC + "coarse_dirt")
        for dx, dz, look in ((1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
            m.set(c + dx, 1, c + dz, st(SMOOTH, OPP[look])); spot(m, SIT, c + dx, 1, c + dz, look)
        jars(m, [(1, 1), (n - 2, 1)])
    else:
        for x in (c - 1, c, c + 1):
            for z in (c - 1, c, c + 1):
                m.set(x, 1, z, CUT)
        m.set(c, 2, c, SMOOTH); m.set(c, 3, c, GOLD); m.set(c, 4, c, STATUE.format("south"))
        for s in (-1, 1):
            for y in range(1, 6):
                m.set(c + 3 * s, y, 1, SMOOTH if y < 5 else GOLD)
        palm(m, 1, n - 2, h=6, soil=MC + "coarse_dirt"); palm(m, n - 2, n - 2, h=6, soil=MC + "coarse_dirt")
        spot(m, VIEW, c, 1, c + 3, "north")
    return m, (c, 1, n - 1)


def gardens():
    """Garden after Mago's book: a long pool, pomegranates, vines, a summer kiosk with cushions."""
    WX, WZ = 23, 23
    m = new(WX, 14, WZ)
    c = WX // 2
    for x in range(WX):
        for z in range(WZ):
            m.set(x, 0, z, mix(PAVE, x, 0, z) if x in (c - 4, c + 4) or z in (4, WZ - 4) or abs(x - c) <= 1 and z > WZ - 5 else GRASS)
    for x in range(c - 2, c + 3):
        for z in range(6, WZ - 5):
            e = abs(x - c) == 2 or z in (6, WZ - 6)
            m.set(x, 0, z, CUT if e else WATER)
            if not e and (x * 5 + z * 3) % 7 == 0:
                m.set(x, 1, z, MC + "lily_pad")
    canopy(m, c - 3, 0, c + 3, 3, 1, ["purple", "white"], CEDAR, h=4)
    for x in range(c - 2, c + 3):
        m.set(x, 1, 1, st(CEDAR, "north")); m.set(x, 0, 1, f"{CEDAR}_planks"); m.set(x, 0, 2, f"{CEDAR}_planks"); spot(m, SIT, x, 1, 1, "south") if x % 2 else None
    m.set(c, 1, 2, fence(CEDAR)); m.set(c, 2, 2, MC + "purple_carpet")
    for s in (-1, 1):
        for z in range(5, WZ - 3, 4):
            x = c + 7 * s
            m.set(x, 1, z, MC + "oak_log[axis=y]"); m.set(x, 2, z, MC + "oak_log[axis=y]")
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    for y in (3, 4):
                        if y == 3 or not (dx and dz):
                            put(m, x + dx, y, z + dz, MC + ("flowering_azalea_leaves" if (dx + dz + z + y) % 3 == 0 else "azalea_leaves") + "[distance=1,persistent=true,waterlogged=false]")
        for z in range(1, WZ - 1):
            m.set(c + 10 * s, 1, z, NS + "olive_leaves[distance=1,persistent=true,waterlogged=false]"); m.set(c + 11 * s, 1, z, mix(SAND, c + 11 * s, 1, z)); m.set(c + 11 * s, 2, z, sl(SMOOTH))
        palm(m, c + 5 * s + s, WZ - 3, h=7, soil=MC + "coarse_dirt")
        for z in (8, 14):
            m.set(c + 3 * s, 1, z, st(SMOOTH, "west" if s > 0 else "east") if False else st(SMOOTH, "west" if s < 0 else "east")); spot(m, SIT, c + 3 * s, 1, z, "east" if s < 0 else "west")
        for z in (6, 10, 12, 16):
            m.set(c + 5 * s, 1, z, MC + ("rose_bush[half=lower]" if z % 4 else "allium")); m.set(c + 5 * s, 2, z, MC + "rose_bush[half=upper]") if z % 4 else None
    spot(m, VIEW, c, 1, WZ - 3, "north")
    return m, (c, 1, WZ - 1)



# ------------------------------------------------------------------ palace, temple, market, barracks

def elephant(m, x, z, look="south", y=1, stone=None):
    """War elephant of stone on a plinth, seven blocks long, with golden tusks and a purple cloth."""
    grey = stone or (lambda a, b, c_: MC + ("stone" if (a * 5 + b * 3 + c_ * 7) % 5 else "andesite"))
    s = 1 if look == "south" else -1
    def at(dx, dy, dz, b):
        m.set(x + dx, y + dy, z + dz * s, b(dx, dy, dz) if callable(b) else b)
    for dx in range(-2, 3):
        for dz in range(-4, 5):
            at(dx, 0, dz, CUT if abs(dx) == 2 or abs(dz) == 4 else SMOOTH)
    for dx in (-1, 1):
        for dz in (-2, 2):
            at(dx, 1, dz, grey); at(dx, 2, dz, grey)
    for dx in (-1, 0, 1):
        for dz in range(-3, 3):
            for dy in (3, 4, 5):
                if not (dy == 5 and dz == -3):
                    at(dx, dy, dz, grey)
    for dz in range(-1, 2):
        at(0, 6, dz, MC + "purple_wool")
        for dx in (-2, 2):
            for dy in (4, 5):
                at(dx, dy, dz, PURPLE if dy == 5 else YELLOW)
        for dx in (-1, 1):
            at(dx, 6, dz, MC + "purple_carpet")
    for dx in (-1, 0, 1):
        for dy in (4, 5, 6):
            at(dx, dy, 3, grey)
    at(0, 5, 4, grey); at(0, 6, 4, grey); at(-1, 6, 4, grey); at(1, 6, 4, grey); at(-1, 5, 4, grey); at(1, 5, 4, grey)
    for dy in (4, 3, 2, 1):                                               # trunk and tusks
        at(0, dy, 5 if dy > 1 else 5, grey) if dy > 1 or True else None
    at(-1, 4, 5, GOLD); at(1, 4, 5, GOLD)
    for dx in (-2, 2):                                                    # ears
        at(dx, 5, 3, grey); at(dx, 6, 3, grey); at(dx, 4, 3, grey)


def block(m, x0, z0, x1, z1, y0, h, foot=True, top=True):
    """Whitewashed cube without ceiling pillars: walls y0 … y0+h-1, floor below, flat roof on top. Returns the level one walks on up there."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = x in (x0, x1) or z in (z0, z1)
            for y in range(y0, y0 + h):
                m.set(x, y, z, (mix(SAND, x, y, z) if foot and y < y0 + 2 else RED if foot and y == y0 + 2 else PURPLE if y == y0 + h - 1 else lime(x, y, z)) if e else None)
            m.set(x, y0 - 1, z, mix(SIGN, x, 0, z) if not e else m.get(x, y0 - 1, z) if m.get(x, y0 - 1, z) not in (AIR, GRASS) else CUT)
            if top:
                m.set(x, y0 + h, z, CUT if e else f"{CEDAR}_planks")
    return y0 + h + 1


def teeth(m, x0, z0, x1, z1, y, gap_=()):
    """Parapet with stepped teeth, white and purple."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and (x, z) not in gap_:
                k = (x + z) % 3
                m.set(x, y, z, PURPLE if k == 0 else lime(x, y, z))
                if k == 0:
                    m.set(x, y + 1, z, sl(SMOOTH))


def lights(m, x0, x1, z0, z1, y, h, step=4):
    """Pairs of narrow windows with purple lintels in the walls of a block."""
    for x in range(x0 + 2, x1 - 1, step):
        for z, inn in ((z0, 1), (z1, -1)):
            if m.get(x, y, z) in LIME and m.get(x, y, z + inn) == AIR:
                for k in range(h):
                    m.set(x, y + k, z, PANE)
                m.set(x, y + h, z, PURPLE)
    for z in range(z0 + 2, z1 - 1, step):
        for x, inn in ((x0, 1), (x1, -1)):
            if m.get(x, y, z) in LIME and m.get(x + inn, y, z) == AIR:
                for k in range(h):
                    m.set(x, y + k, z, PANE)
                m.set(x, y + h, z, PURPLE)


def pillar(m, x, z, y0, y1, r=0):
    cells = ((0, 0),) if r == 0 else ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1))
    for y in range(y0, y1 + 1):
        for dx, dz in cells:
            m.set(x + dx, y, z + dz, CUT if y == y0 else GOLD if y == y1 else PURPLE if y in (y0 + 1, y1 - 1) else f"{CEDAR}_log[axis=y]" if r == 0 else SMOOTH)


def tree_tub(m, x, y, z, kind="olive"):
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(x + dx, y, z + dz, GRASS if dx == dz == 0 else CUT if (dx + dz) % 2 else SMOOTH)
    log, leaf = (NS + "olive_log[axis=y]", NS + "olive_leaves") if kind == "olive" else (MC + "oak_log[axis=y]", MC + "flowering_azalea_leaves")
    for k in (1, 2):
        m.set(x, y + k, z, log)
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for k in (3, 4):
                if abs(dx) + abs(dz) <= (3 if k == 3 else 1):
                    put(m, x + dx, y + k, z + dz, leaf + "[distance=1,persistent=true,waterlogged=false]")


def suffet_palace():
    """Palace of the suffetes on the Byrsa: gate between two towers, a court with elephants of stone and a long pool, the hall of the
    hundred and four with the seat of the suffete under ivory tusks, rooms in stepped terraces with hanging gardens above."""
    WX, WZ = 49, 47
    m = Model(WX, 36, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    path(m, 1, 1, WX - 2, WZ - 1, PAVE)
    # ---- main block: wings of two storeys, the hall between them, above it the private house of the suffete
    wa, wb, ea, eb = 2, 13, WX - 14, WX - 3
    tops = []
    for a, b in ((wa, wb), (ea, eb)):
        t1 = block(m, a, 1, b, 21, 1, 5)
        t2 = block(m, a, 1, b, 15, t1, 5, foot=False)
        tops.append((t1, t2))
    t1, t2 = tops[0]
    H = 12
    hall = block(m, wb, 1, ea, 21, 1, H)
    for x in range(wb + 1, ea):                                           # floor of the hall, painted walls
        for z in range(2, 21):
            m.set(x, 0, z, PURPLE if x in (wb + 1, ea - 1) or z in (2, 20) else YELLOW if abs(x - c) == 3 else SMOOTH if (x + z) % 2 else mix(SIGN, x, 0, z))
    for y in range(4, H + 1):
        for x in range(wb, ea + 1):
            for z in (1, 21):
                if y == H - 2 and x % 2:
                    m.set(x, y, z, YELLOW)
    for z in range(4, 20, 4):                                             # two rows of cedar columns on purple feet
        for s in (-1, 1):
            pillar(m, c + 6 * s, z, 1, H)
            chain(m, c + 9 * s, H, z + 2 if z < 18 else z, 3) if z < 18 else None
    for x in range(wb + 1, ea):                                           # beams
        for z in range(2, 21):
            if z % 4 == 0 or abs(x - c) == 6:
                m.set(x, H + 1, z, f"{CEDAR}_log[axis={'x' if z % 4 == 0 else 'z'}]")
    # seat of the suffete
    for x in range(c - 4, c + 5):
        for z in range(2, 7):
            e = abs(x - c) == 4 or z == 6
            m.set(x, 1, z, st(SMOOTH, "north" if z == 6 else "east" if x < c else "west") if e and not (abs(x - c) == 4 and z == 6) else CUT if e else SMOOTH if (x + z) % 2 else PURPLE)
    for x in range(c - 2, c + 3):
        for y in range(2, 10):
            m.set(x, y, 2, PURPLE if abs(x - c) < 2 else GOLD)
    m.set(c, 2, 3, st(CEDAR, "north")); m.set(c - 1, 2, 3, GOLD); m.set(c + 1, 2, 3, GOLD); m.set(c, 3, 2, MC + "purple_wool"); m.set(c, 4, 2, GOLD)
    tanit(m, c, 6, 3 - 1, YELLOW)
    for s in (-1, 1):                                                     # tusks bending over the seat
        for k, (dx, dy) in enumerate(((4, 2), (4, 3), (4, 4), (4, 5), (3, 6), (3, 7), (2, 8), (1, 9))):
            m.set(c + dx * s, dy, 3 if k < 7 else 3, MC + "smooth_quartz" if k < 6 else MC + "quartz_pillar[axis=y]" if False else MC + "smooth_quartz")
        m.set(c + 5 * s, 1, 3, CUT); m.set(c + 5 * s, 2, 3, FIRE)
        m.set(c + 7 * s, 1, 2, CUT); m.set(c + 7 * s, 2, 2, STATUE.format("south"))
        for z in range(8, 19, 2):                                         # benches of the elders
            m.set(c + 8 * s, 1, z, st(CEDAR, "west" if s < 0 else "east"))
        for z in (6, 12, 18):
            banner(m, wb + 1 if s < 0 else ea - 1, 5, z, "purple" if z != 12 else "yellow", "east" if s < 0 else "west")
        m.set(c + 9 * s, 1, 20, pot()); m.set(c + 10 * s, 1, 20, SU + "urn")
    for z in range(7, 21):
        for x in (c - 1, c, c + 1):
            put(m, x, 1, z, MC + "purple_carpet" if abs(x - c) == 1 else MC + "yellow_carpet")
    for s in (-1, 1):
        for k in range(3):                                                # high windows over the roofs of the wings
            for z in (4 + 5 * k + 1,):
                for y in (9, 10):
                    pass
    # doorway of the hall: porch on six columns, golden lintel
    gap(m, c - 2, c + 2, 21, 21, 1, 7, GOLD)
    for x in (c - 3, c + 3):
        for y in range(1, 9):
            m.set(x, y, 21, GOLD if y in (1, 8) else PURPLE)
    for x in range(c - 9, c + 10):
        for z in range(22, 26):
            m.set(x, 0, z, CUT if z == 25 else mix(SIGN, x, 0, z)); m.set(x, 9, z, CUT if z == 25 or abs(x - c) == 9 else f"{CEDAR}_planks"); m.set(x, 10, z, sl(SMOOTH) if z == 25 or abs(x - c) == 9 else None)
            if z == 25:
                m.set(x, 8, z, PURPLE if x % 2 else CUT)
    for x in (c - 9, c - 5, c + 5, c + 9):
        pillar(m, x, 25, 1, 7)
    for x in (c - 4, c + 4):
        m.set(x, 8, 23, d.lantern())
    for x in range(wb + 2, ea - 1, 4):
        if abs(x - c) > 4:
            for y in (3, 4, 9, 10):
                m.set(x, y, 21, PANE)
    for x in (c - 8, c - 4, c, c + 4, c + 8):
        for y in (10, 11):
            m.set(x, y, 21, PANE) if m.get(x, y, 21) != AIR else None
    # rooms of the wings: ground floor three rooms, doors to hall and court; stairs along the outer wall
    for i, (a, b, s) in enumerate(((wa, wb, -1), (ea, eb, 1))):
        inn, out = (b, a) if s < 0 else (a, b)
        for z in (8, 14):
            for x in range(a + 1, b):
                for y in range(1, 6):
                    m.set(x, y, z, RED if y == 1 else lime(x, y, z))
        for z in (5, 11):
            gap(m, inn, inn, z, z, 1, 2); door(m, inn, 1, z, "acacia", facing="east" if s < 0 else "west")
        gap(m, (a + b) // 2, (a + b) // 2, 21, 21, 1, 2); gateway(m, (a + b) // 2, 21)
        for z in (5, 11, 18):
            m.set((a + b) // 2, 5, z, d.lantern())
        # stairs in the front room: two wide along the wall z 15, away from the hall, up to the terrace
        for k in range(6):
            x = inn + (-1 if s < 0 else 1) * (3 + k)
            for z in (15, 16):
                m.set(x, 1 + k, z, st(SMOOTH, "west" if s < 0 else "east"))
                for y in range(1, 1 + k):
                    m.set(x, y, z, lime(x, y, z))
                for y in range(2 + k, t1 + 3):
                    if y <= t1 - 1 or z == 16:
                        m.set(x, y, z, None)
            m.set(x, t1, 17, fence(CEDAR)) if k < 5 else None
        m.set(inn + (-1 if s < 0 else 1) * 2, t1, 16, fence(CEDAR))
        # upper storey, set back: chambers with doors to the terrace
        for x in range(a + 1, b):
            for y in range(t1, t1 + 5):
                m.set(x, y, 8, PURPLE if y == t1 else lime(x, y, 8))
        for x in range(a + 1, b):
            for y in range(t1, t1 + 5):
                m.set(x, y, 15, m.get(x, y, 15) if m.get(x, y, 15) != AIR else RED if y == t1 else PURPLE if y == t1 + 4 else lime(x, y, 15))
        mx = (a + b) // 2
        gap(m, mx + 3 * s, mx + 3 * s, 15, 15, t1, 2, CUT); door(m, mx + 3 * s, t1, 15, "acacia")
        gap(m, mx, mx, 8, 8, t1, 2, CUT); door(m, mx, t1, 8, "acacia")
        m.set(mx, t1 + 4, 5, d.lantern()); m.set(mx, t1 + 4, 12, d.lantern())
        teeth(m, a, 1, b, 21, t1, {(x, z) for x in range(a, b + 1) for z in range(0, 16)} | {(inn, z) for z in range(0, 22)})
        teeth(m, a, 1, b, 15, t2, {(inn, z) for z in range(0, 16)})
        tree_tub(m, mx + 2 * s, t1, 19, "olive"); jars(m, [(mx - 3 * s, 20), (mx - 4 * s, 20)], t1)
        lights(m, a, b, 1, 21, 3, 2); lights(m, a, b, 1, 15, t1 + 1, 2)
        tree_tub(m, mx, t2, 5, "azalea"); tree_tub(m, mx, t2, 11, "olive"); canopy(m, mx - 4, 2, mx - 2, 13, t2, ["purple", "white"], CEDAR, h=4) if False else None
        ladder(m, out - (1 if s > 0 else -1), 13, t1, t2 - 1, "north"); hatch(m, out - (1 if s > 0 else -1), t2 - 1, 13, CEDAR, "north")
    # west below: treasury, archive; east below: kitchen, bath
    for i, (x, z) in enumerate(((3, 2), (5, 2), (7, 2), (9, 2), (11, 2), (3, 4), (3, 6), (6, 5), (7, 5), (6, 6))):
        m.set(x, 1, z, [chest(), GOLD, pot(), chest(), MC + "raw_gold_block", SU + "urn", chest("east"), GOLD, MC + "gold_block", MC + "purple_wool"][i])
    m.set(6, 2, 5, GOLD)
    for x in range(3, 12):
        if x % 3:
            for y in (1, 2, 3):
                m.set(x, y, 9, MC + "bookshelf") if x < 11 else None
    m.set(5, 1, 12, MC + "lectern[facing=north,has_book=false,powered=false]"); table(m, 8, 12, 1, CEDAR); m.set(3, 1, 13, MC + "cartography_table"); m.set(4, 1, 13, barrel())
    for x, b_ in ((ea + 1, MC + "furnace[facing=south,lit=false]"), (ea + 2, MC + "smoker[facing=south,lit=true]"), (ea + 3, barrel()), (ea + 4, MC + "crafting_table"), (ea + 6, MC + "water_cauldron[level=3]"), (ea + 8, SU + "sack[open=false]"), (ea + 9, barrel())):
        m.set(x, 1, 2, b_)
    table(m, ea + 5, 5, 1, CEDAR); jars(m, [(eb - 1, 4), (eb - 1, 5), (eb - 1, 6)])
    for x in range(ea + 3, eb - 1):
        for z in range(9, 13):
            e = x in (ea + 3, eb - 2) or z in (9, 12)
            m.set(x, 0, z, CUT if e else WATER)
    m.set(eb - 1, 1, 13, pot()); m.set(ea + 1, 1, 13, SU + "urn"); m.set(eb - 1, 1, 9, MC + "white_wool")
    for a in (wa, ea):                                                    # chambers above
        beds(m, P, [(a + 2, 2), (a + 9, 2)], t1); m.set(a + 3, t1, 2, chest()); m.set(a + 8, t1, 2, chest()); rug(m, a + 4, 4, a + 7, 6, t1, "purple", "yellow"); m.set(a + 1, t1, 6, MC + "bookshelf"); m.set(a + 10, t1, 6, MC + "loom[facing=south]")
        table(m, a + 5, 11, t1, CEDAR); m.set(a + 1, t1, 10, pot()); m.set(a + 10, t1, 9, SU + "urn"); rug(m, a + 3, 12, a + 7, 13, t1, "red", "orange")
    for (x, z) in ((wa + 8, 18), (wa + 9, 18), (ea + 8, 18), (ea + 9, 18)):
        put(m, x, 1, 20 if z == 18 else z, barrel() if x % 2 else SU + "sack[open=false]")
    # house on the roof of the hall, garden before it
    top = block(m, c - 7, 1, c + 7, 10, hall, 5, foot=False)
    gap(m, c, c, 10, 10, hall, 2, GOLD); door(m, c, hall, 10, "acacia")
    lights(m, c - 7, c + 7, 1, 10, hall + 1, 2, 3)
    beds(m, P, [(c - 5, 2), (c - 4, 2)], hall); m.set(c - 3, hall, 2, chest()); m.set(c + 5, hall, 2, MC + "bookshelf"); m.set(c + 4, hall, 2, MC + "bookshelf"); m.set(c + 2, hall, 2, MC + "enchanting_table"); rug(m, c - 4, 5, c + 4, 8, hall, "purple", "yellow"); m.set(c, hall + 4, 6, CHANDELIER); table(m, c + 5, 6, hall, CEDAR); m.set(c - 6, hall, 8, pot())
    teeth(m, c - 7, 1, c + 7, 10, top); m.set(c, top, 5, CUT); m.set(c, top + 1, 5, GOLD); m.set(c, top + 2, 5, BIG_FIRE)
    teeth(m, wb, 1, ea, 21, hall, {(x, z) for x in range(c - 7, c + 8) for z in range(0, 3)})
    for s in (-1, 1):
        tree_tub(m, c + 6 * s, hall, 18, "azalea"); tree_tub(m, c + 6 * s, hall, 13, "olive")
        for z in range(4, 20, 3):
            m.set(c + 10 * s, hall, z, MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]") if m.get(c + 10 * s, hall, z) == AIR else None
        for y in range(hall - 1, hall - 5, -1):                           # green hanging over the edges
            for z in (5, 6, 12, 13, 18):
                x = wb - 1 if s < 0 else ea + 1
                put(m, x, y, z, MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]") if y > hall - 5 + z % 3 else None
    canopy(m, c - 2, 13, c + 2, 17, hall, ["purple", "white"], CEDAR, h=4); m.set(c, hall, 15, fence(CEDAR)); m.set(c, hall + 1, 15, MC + "purple_carpet"); sit(m, c - 1, hall, 15, "east", CEDAR); sit(m, c + 1, hall, 15, "west", CEDAR)
    ladder(m, wb + 1 if False else wa + 10, 3, t2, hall - 1, "west") if False else None
    for y in range(t2, hall):                                             # from the roof of the western wing up to the garden
        m.set(wb - 1, y, 3, f"{MC}ladder[facing=west,waterlogged=false]")
    m.set(wb, hall, 3, None); m.set(wb - 1, hall, 3, None)
    # ---- court
    for x in range(wa, eb + 1):
        for z in range(22, 38):
            if not (abs(x - c) <= 9 and z < 26):
                m.set(x, 0, z, CUT if (x - c) % 7 == 0 or z in (26, 37) else mix(PAVE, x, 0, z))
    for x in range(c - 2, c + 3):
        for z in range(28, 36):
            e = abs(x - c) == 2 or z in (28, 35)
            m.set(x, 0, z, CUT if e else WATER)
            if e and (x + z) % 2 == 0:
                m.set(x, 1, z, sl(SMOOTH))
    for s in (-1, 1):
        elephant(m, c + 8 * s, 31, "south")
        palm(m, c + 13 * s, 28, h=8, lean=0, soil=MC + "coarse_dirt"); palm(m, c + 13 * s, 35, h=7, lean=0, soil=MC + "coarse_dirt")
        x0, x1 = (1, 6) if s < 0 else (WX - 7, WX - 2)                    # walks along the outer wall
        wall_x, open_x = (1, 6) if s < 0 else (WX - 2, WX - 7)
        for z in range(22, 39):
            for y in range(1, 7):
                m.set(wall_x, y, z, mix(SAND, wall_x, y, z) if y < 3 else RED if y == 3 else PURPLE if y == 6 else lime(wall_x, y, z))
            for x in range(x0, x1 + 1):
                m.set(x, 6, z, CUT if x in (x0, x1) else f"{CEDAR}_planks") if x != wall_x else None
                m.set(x, 0, z, mix(SIGN, x, 0, z))
            m.set(wall_x, 7, z, lime(wall_x, 7, z) if z % 3 else PURPLE); m.set(open_x, 7, z, sl(SMOOTH))
            if (z - 22) % 4 == 0:
                pillar(m, open_x, z, 1, 5)
            if z % 6 == 1:
                m.set((x0 + x1) // 2, 5, z, d.lantern()); m.set(wall_x + (1 if s < 0 else -1), 1, z, st(CEDAR, "west" if s < 0 else "east")); m.set(wall_x + (1 if s < 0 else -1), 1, z + 1, st(CEDAR, "west" if s < 0 else "east"))
    # ---- gate: two towers, painted passage; wall with towers at the corners
    for x in range(1, WX - 1):
        for z in (39, 40):
            for y in range(1, 8):
                m.set(x, y, z, mix(SAND, x, y, z) if y < 3 else RED if y == 3 else PURPLE if y == 7 else lime(x, y, z))
        m.set(x, 8, 40, lime(x, 8, 40) if x % 3 else PURPLE); m.set(x, 9, 40, sl(SMOOTH)) if x % 3 == 0 else None
    for a, b, h in ((c - 10, c - 4, 15), (c + 4, c + 10, 15), (0, 5, 11), (WX - 6, WX - 1, 11)):
        t = block(m, a, 37, b, 43, 1, h)
        teeth(m, a, 37, b, 43, t)
        mx = (a + b) // 2
        for y in (6, 7, 11, 12):
            if y < h:
                m.set(mx, y, 43, PANE)
        gap(m, mx, mx, 37, 37, 1, 2); door(m, mx, 1, 37, "acacia", facing="north")
        ladder(m, a + 1, 42, 1, t - 1, "north"); hatch(m, a + 1, t - 1, 42, CEDAR, "north"); m.set(a + 1, 1, 41, None)
        m.set(b - 1, 1, 42, barrel()); m.set(b - 1, 1, 41, chest("west") if h > 12 else pot()); chain(m, mx, h, 40, 2)
        if h > 12:
            tanit(m, mx, 8, 43, YELLOW)
            banner(m, mx - 2, 6, 44, "purple", "south"); banner(m, mx + 2, 6, 44, "purple", "south")
            m.set(mx, t, 40, CUT); m.set(mx, t + 1, 40, BIG_FIRE)
    for x in range(c - 3, c + 4):
        for z in range(37, 44):
            for y in range(1, 9):
                m.set(x, y, z, None if abs(x - c) < 3 else (PURPLE if y == 7 else YELLOW if y == 1 else lime(x, y, z)) if z in (38, 39, 40, 41, 42) else None) if z > 37 else m.set(x, y, z, None)
            m.set(x, 0, z, SMOOTH if abs(x - c) < 2 else PURPLE)
            m.set(x, 8, z, f"{CEDAR}_planks" if 38 < z < 43 else GOLD); m.set(x, 9, z, CUT); m.set(x, 10, z, (lime(x, 10, z) if x % 2 else PURPLE) if z in (37, 43) else None)
    m.set(c, 7, 40, d.lantern())
    for s in (-1, 1):
        m.set(c + 3 * s, 1, 44, CUT); m.set(c + 3 * s, 2, 44, FIRE)
        palm(m, c + 7 * s, 45, h=7, soil=MC + "coarse_dirt") if False else None
    return m, (c, 1, WZ - 1)



def eshmun_temple():
    """Temple of Eshmun on its hill of masonry: a stair of many steps between burning altars, a porch with two free pillars, the
    hall with the healing spring, the holy of holies with the god between serpents. The terrace is hollow: a cistern below."""
    WX, WZ = 41, 51
    m = Model(WX, 34, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    T = 9                                                                 # height of the terrace, one walks on T + 1
    x0, x1, z0, z1 = 2, WX - 3, 2, 34
    for x in range(1, WX - 1):
        for z in range(1, WZ):
            m.set(x, 0, z, mix(PAVE, x, 0, z))
    for y in range(1, T + 1):                                             # two steps of masonry
        i = 0 if y <= 4 else 2
        for x in range(x0 + i, x1 - i + 1):
            for z in range(z0 + i, z1 - i + 1):
                e = x in (x0 + i, x1 - i) or z in (z0 + i, z1 - i)
                k = x if z in (z0 + i, z1 - i) else z
                if e:
                    m.set(x, y, z, CUT if y in (1, 4, T) or k % 6 == 2 else RED if y == T - 1 else mix(SAND, x, y, z))
                elif y in (4, T):
                    m.set(x, y, z, mix(SIGN, x, y, z) if y == T else CUT)
                elif y < 4 or True:
                    m.set(x, y, z, MC + "sandstone" if min(x - x0, x1 - x, z - z0, z1 - z) < 5 or y > 6 else None)
    # cistern under the terrace, a door on the west side
    for x in range(c - 11, c + 12):
        for z in range(9, 27):
            for y in range(1, 7):
                e = x in (c - 11, c + 11) or z in (9, 26)
                m.set(x, y, z, CUT if e else SMOOTH if (x - c) % 6 == 0 and z % 5 == 0 else None)
            if not (x in (c - 11, c + 11) or z in (9, 26)):
                m.set(x, 0, z, CUT if (x - c) % 6 == 0 and z % 5 == 0 or abs(x - c) > 8 or z in (10, 25) else WATER)
                m.set(x, 7, z, CUT)
    for x in range(x0, c - 10):
        for y in (1, 2, 3):
            m.set(x, y, 17, None if y < 3 else CUT); m.set(x, y, 16, CUT) if x > x0 else None; m.set(x, y, 18, CUT) if x > x0 else None
        m.set(x, 0, 17, SMOOTH)
    door(m, x0, 1, 17, "acacia", facing="west")
    for x in (c - 9, c + 9):
        for z in (12, 23):
            m.set(x, 6, z, d.lantern())
    jars(m, [(c + 10, 11), (c + 10, 12), (c + 10, 24), (c - 10, 11), (c - 10, 24)])
    # the great stair, nine wide, with a landing and altars
    for i in range(T):
        z = z1 + 1 + i + (3 if i >= 5 else 0)
        y = T - i
        for x in range(c - 5, c + 6):
            m.set(x, y, z, st(SMOOTH, "north") if abs(x - c) < 5 else CUT)
            for q in range(1, y):
                m.set(x, q, z, mix(SAND, x, q, z) if abs(x - c) == 5 else MC + "sandstone")
    for z in range(z1 + 6, z1 + 9):
        for x in range(c - 5, c + 6):
            m.set(x, T - 5, z, SMOOTH if abs(x - c) < 5 else CUT)
            for q in range(1, T - 5):
                m.set(x, q, z, mix(SAND, x, q, z) if abs(x - c) == 5 else MC + "sandstone")
    for z in (z1 - 1, z1, z1 - 2):                                        # head of the stair joins the terrace
        for x in range(c - 5, c + 6):
            m.set(x, T, z, SMOOTH if abs(x - c) < 5 else CUT)
            for q in range(5, T):
                m.set(x, q, z, mix(SAND, x, q, z) if abs(x - c) == 5 or q > 4 else m.get(x, q, z))
    for s in (-1, 1):
        for z, y in ((z1 + 3, T - 1), (z1 + 7, T - 4), (z1 + 12, 2)):
            m.set(c + 5 * s, y, z, CUT) if z != z1 + 12 else m.set(c + 6 * s, 1, z, CUT)
            m.set(c + 5 * s if z != z1 + 12 else c + 6 * s, y + 1 if z != z1 + 12 else 2, z, FIRE)
    Y = T + 1
    # court of the terrace: parapet, corner cressets, palms in tubs
    teeth(m, x0 + 2, z0 + 2, x1 - 2, z1 - 2, Y, {(x, z1 - 2) for x in range(c - 5, c + 6)})
    for x, z in ((x0 + 5, z1 - 5), (x1 - 5, z1 - 5), (x0 + 5, z1 - 11), (x1 - 5, z1 - 11)):
        m.set(x, T, z, MC + "coarse_dirt"); palm(m, x, z, y=Y, h=6, soil=MC + "coarse_dirt")
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            put(m, x + dx, Y, z + dz, sl(SMOOTH))
        m.set(x, T, z, MC + "coarse_dirt")
    m.set(c, Y, z1 - 6, CUT); m.set(c - 1, Y, z1 - 6, SMOOTH); m.set(c + 1, Y, z1 - 6, SMOOTH); m.set(c, Y + 1, z1 - 6, FIRE)
    # the house of the god
    a, b, g0, g1 = c - 9, c + 9, 5, 23
    H = 10
    t = block(m, a, g0, b, g1, Y, H)
    for x in range(a, b + 1):                                             # pilasters with golden heads, cavetto of stone
        for z in range(g0, g1 + 1):
            if x in (a, b) or z in (g0, g1):
                k = x - a if z in (g0, g1) else z - g0
                if k % 6 == 0:
                    for y in range(Y, Y + H):
                        m.set(x, y, z, GOLD if y == Y + H - 2 else PURPLE if y == Y + H - 1 else SMOOTH)
    for x in range(a - 1, b + 2):
        for z in range(g0 - 1, g1 + 2):
            if x in (a - 1, b + 1) or z in (g0 - 1, g1 + 1):
                f = "south" if z == g0 - 1 else "north" if z == g1 + 1 else "east" if x == a - 1 else "west"
                m.set(x, Y + H, z, sl(SMOOTH, "top") if x in (a - 1, b + 1) and z in (g0 - 1, g1 + 1) else st(SMOOTH, f, "top"))
    teeth(m, a, g0, b, g1, t)
    # porch: two pillars of bronze and gold standing free, a deep doorway with the winged disc
    for s in (-1, 1):
        for y in range(Y, Y + 12):
            for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                m.set(c + 6 * s + dx, y, g1 + 3 + dz, CUT if y in (Y, Y + 11) else PURPLE if y == Y + 1 else GOLD if y in (Y + 5, Y + 10) else BRONZE if s < 0 else SMOOTH)
        m.set(c + 6 * s, Y + 12, g1 + 3, CUT); m.set(c + 6 * s, Y + 13, g1 + 3, FIRE)
    gap(m, c - 2, c + 2, g1, g1, Y, 7, GOLD)
    for y in range(Y, Y + 8):
        for x in (c - 3, c + 3):
            m.set(x, y, g1, GOLD if y % 3 == 1 else PURPLE)
    for dx in range(-4, 5):
        m.set(c + dx, Y + 8, g1 + 1, YELLOW if abs(dx) < 2 else PURPLE if abs(dx) < 4 else None) if abs(dx) < 4 else None
    m.set(c, Y + 8, g1 + 1, GOLD)
    # hall with the spring, holy of holies behind a curtain
    wall_z = g0 + 6
    for x in range(a + 1, b):
        for y in range(Y, Y + H):
            m.set(x, y, wall_z, PURPLE if y in (Y, Y + H - 1) else YELLOW if y == Y + H - 2 and x % 2 else lime(x, y, wall_z))
        for z in range(g0 + 1, g1):
            m.set(x, T, z, PURPLE if x in (a + 1, b - 1) else SMOOTH if (x + z) % 2 else mix(SIGN, x, 0, z))
    gap(m, c - 1, c + 1, wall_z, wall_z, Y, 5, GOLD)
    for x in (c - 1, c + 1):
        m.set(x, Y + 4, wall_z, MC + "purple_wool")
    for z in (g0 + 9, g0 + 13, g0 + 16):
        for s in (-1, 1):
            pillar(m, c + 5 * s, z, Y, Y + H - 1)
    for x in range(c - 2, c + 3):
        for z in range(g0 + 10, g0 + 15):
            e = abs(x - c) == 2 or z in (g0 + 10, g0 + 14)
            m.set(x, T, z, CUT if e else WATER)
            if e and (x + z) % 2:
                m.set(x, Y, z, sl(SMOOTH))
    for s in (-1, 1):
        for z in (g0 + 8, g0 + 12, g0 + 16):
            m.set(c + 8 * s, Y, z, [pot(), chest("west" if s > 0 else "east"), SU + "urn"][(z // 4) % 3]); banner(m, c + 8 * s, Y + 5, z + 2 if z < g0 + 16 else z, "purple" if z % 8 else "yellow", "west" if s > 0 else "east") if z < g0 + 16 else None
        m.set(c + 3 * s, Y, g0 + 8, FIRE); chain(m, c + 7 * s, Y + H - 1, g0 + 14, 3)
        for y in (Y + 3, Y + 4):
            for z in (g0 + 8, g0 + 15):
                m.set(a if s < 0 else b, y, z, PANE)
    # Eshmun: gold, staff with a serpent, on both sides serpents of bronze
    gz = g0 + 2
    for x in range(c - 3, c + 4):
        for z in range(g0 + 1, g0 + 4):
            m.set(x, Y, z, st(SMOOTH, "north") if z == g0 + 3 else CUT)
    for y, b_ in ((1, MC + "purple_wool"), (2, MC + "purple_wool"), (3, GOLD), (4, GOLD), (5, MC + "smooth_quartz"), (6, GOLD)):
        m.set(c, Y + y, gz, b_)
        if y in (3, 4):
            m.set(c - 1, Y + y, gz, GOLD); m.set(c + 1, Y + y, gz, GOLD)
    m.set(c + 2, Y + 3, gz, GOLD)
    for y in range(1, 7):
        m.set(c + 2, Y + y, gz + 0, o.post("up", "turned", GOLD) if y != 3 else GOLD)
    for s in (-1, 1):
        for k, (dx, dy) in enumerate(((6, 0), (6, 1), (5, 2), (5, 3), (6, 4), (6, 5), (5, 6))):
            m.set(c + dx * s, Y + dy, gz, BRONZE if k % 2 else MC + "waxed_oxidized_cut_copper")
        m.set(c + 4 * s, Y + 1 if False else Y, gz + 1, pot()); m.set(c + 7 * s, Y, g0 + 4, chest("west" if s > 0 else "east"))
    m.set(c, Y + H - 1, g0 + 3, MC + "chain[axis=y,waterlogged=false]"); m.set(c, Y + H - 2, g0 + 3, d.lantern())
    m.set(c, Y, g0 + 4, FIRE) if False else None
    return m, (c, 1, WZ - 1)


def market():
    """Purple market: a lane between two rows of shops under sails, store rooms and lodgings above, a dyer's vats at the end, a gate
    at the front."""
    WX, WZ = 35, 29
    m = new(WX, 20, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); path(m, 0, 0, WX - 1, WZ - 1, PAVE)
    for s in (-1, 1):
        a, b = (1, 11) if s < 0 else (WX - 12, WX - 2)
        t = block(m, a, 1, b, 25, 1, 4)
        t2 = block(m, a if s < 0 else a + 4, 1, b - 4 if s < 0 else b, 25, t, 4, foot=False)
        inn = b if s < 0 else a
        out = a if s < 0 else b
        step = 1 if s > 0 else -1
        for i, z in enumerate(range(3, 24, 6)):                           # four shops, open to the lane
            for x in range(a + 1, b):
                for y in range(1, 5):
                    m.set(x, y, z - 2 if z > 3 else 1, lime(x, y, z - 2 if z > 3 else 1) if y > 1 else RED)
            for dz in (0, 1, 2):
                for y in (1, 2, 3):
                    m.set(inn, y, z + dz, None)
                m.set(inn, 4, z + dz, f"{CEDAR}_log[axis=z]")
                m.set(inn, 1, z + dz, f"{CEDAR}_planks") if dz != 2 else None
                put(m, inn, 2, z + dz, [[MC + "purple_carpet", pot()], [SU + "urn", MC + "melon"], [MC + "orange_carpet", pot()], [BRONZE, SU + "urn"]][i][dz]) if dz != 2 else None
            goods = [[MC + "purple_wool", MC + "magenta_wool", MC + "loom[facing=south]", MC + "white_wool"], [barrel(), SU + "sack[open=false]", MC + "hay_block[axis=y]", pot()],
                     [MC + "bookshelf", pot(), chest("east" if s < 0 else "west"), SU + "urn"], [MC + "smithing_table", MC + "anvil[facing=north]", barrel(), BRONZE]][i]
            for k in range(4):
                m.set(out - step, 1, z + k - 1, goods[k]) if m.get(out - step, 1, z + k - 1) == AIR else None
                put(m, out - step, 2, z + k - 1, goods[(k + 2) % 4]) if k % 2 == 0 and "loom" not in goods[(k + 2) % 4] and "chest" not in goods[(k + 2) % 4] and "anvil" not in goods[(k + 2) % 4] and "chest" not in goods[k] else None
            m.set((a + b) // 2, 4, z + 1, d.lantern())
            spot(m, SELL, inn + step, 1, z + 1, "east" if s < 0 else "west"); spot(m, BUY, inn - step * 2, 1, z + 1, "west" if s < 0 else "east")
        # stairs up from the lane's end, a gallery over the shops, lodgings
        gx0, gx1 = (b - 3, b) if s < 0 else (a, a + 3)
        for z in range(1, 26):
            put(m, inn, t, z, fence(CEDAR) if z % 6 else CUT)
        for k in range(5):
            z = 27 - k
        for i, z in enumerate((4, 12, 20)):
            wx = b - 4 if s < 0 else a + 4
            gap(m, wx, wx, z, z, t, 2); door(m, wx, t, z, "acacia", facing="east" if s < 0 else "west")
            hx = a + 2 if s < 0 else b - 2
            m.set(hx, t, z - 1, f"{MC}{['purple', 'orange', 'red'][i]}_bed[facing={'west' if s < 0 else 'east'},occupied=false,part=head]"); m.set(hx - step * 1 if False else hx + (1 if s < 0 else -1), t, z - 1, f"{MC}{['purple', 'orange', 'red'][i]}_bed[facing={'west' if s < 0 else 'east'},occupied=false,part=foot]")
            m.set(hx, t, z + 1, chest("east" if s < 0 else "west")); m.set(hx, t, z + 2, pot()); m.set(hx + (2 if s < 0 else -2), t + 3, z, d.lantern())
            if i:
                for x in range(min(wx, out), max(wx, out)):
                    if x not in (wx, out):
                        for y in range(t, t + 4):
                            m.set(x, y, z - 4, lime(x, y, z - 4) if y > t else RED)
        m.set(b - 4 if s < 0 else a + 4, t + 1, 8, PANE); m.set(b - 4 if s < 0 else a + 4, t + 1, 16, PANE)
        ladder(m, inn + step, 24, 1, t - 1, "north"); hatch(m, inn + step, t - 1, 24, CEDAR, "north"); m.set(inn + step, 1, 23, None); m.set(inn + step, 2, 23, None)
        m.set(inn, t, 24, m.get(inn, t, 24))
        teeth(m, a if s < 0 else a + 4, 1, b - 4 if s < 0 else b, 25, t2)
        lights(m, a, b, 1, 25, 3, 1, 5)
    # sails over the lane
    for z in range(2, 24):
        if z % 6 == 0:
            continue
        for x in range(12, WX - 12):
            k = abs(x - c)
            m.set(x, 5 if k > 3 else 4 if False else 5, z, MC + ("purple_wool" if (z // 2) % 3 == 0 else "white_wool" if (z // 2) % 3 == 1 else "orange_wool")) if z % 6 in (2, 3, 4) else None
    for z in (6, 12, 18, 24):
        for x in range(12, WX - 12):
            m.set(x, 5, z, f"{CEDAR}_log[axis=x]")
        m.set(c, 4, z, d.lantern())
    # dyer at the north end: vats of purple, shells, cloth to dry
    for x in range(12, WX - 12):
        for y in range(1, 5):
            m.set(x, y, 1, mix(SAND, x, y, 1) if y < 3 else lime(x, y, 1))
    for i, x in enumerate((13, 15, 17, 19, 21)):
        m.set(x, 1, 2, MC + "water_cauldron[level=3]" if i % 2 else MC + "purple_glazed_terracotta[facing=south]" if False else PURPLE); m.set(x, 1, 3, sl(SMOOTH)) if i % 2 == 0 else None
    # gate
    for x in range(12, WX - 12):
        for z in (25, 26):
            for y in range(1, 9):
                if abs(x - c) > 2 or y > 5:
                    m.set(x, y, z, mix(SAND, x, y, z) if y < 3 else RED if y == 3 else PURPLE if y == 8 else GOLD if y == 6 and abs(x - c) <= 2 else lime(x, y, z))
                else:
                    m.set(x, y, z, None)
        m.set(x, 9, 26, lime(x, 9, 26) if x % 2 else PURPLE); m.set(x, 9, 25, None)
    tanit(m, c, 9, 25, YELLOW)
    for s in (-1, 1):
        banner(m, c + 4 * s, 6, 27, "purple", "south"); m.set(c + 4 * s, 1, 27, pot()); palm(m, c + 8 * s, 27, h=6, soil=MC + "coarse_dirt")
    m.set(c, 1, 13, CUT); m.set(c, 2, 13, SU + "globe" if False else pot())
    spot(m, TALK, c - 2, 1, 9, "east"); spot(m, TALK, c, 1, 9, "west")
    return m, (c, 1, WZ - 1)


def barracks():
    """Barracks in the wall: stalls for elephants below, soldiers above, a yard with straw men, a tower."""
    WX, WZ = 39, 31
    m = Model(WX, 24, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS); path(m, 0, 0, WX - 1, WZ - 1, YARD)
    t = block(m, 1, 1, WX - 2, 12, 1, 7)
    for x in range(2, WX - 2):
        for z in range(2, 12):
            m.set(x, 0, z, mix(YARD, x, 0, z))
    for i in range(5):                                                    # five stalls, open to the yard under round-headed gates
        a = 1 + i * 7
        for z in range(2, 12):
            for y in range(1, 8):
                if a > 1:
                    m.set(a, y, z, mix(SAND, a, y, z) if y < 3 else lime(a, y, z))
        for x in range(a + 2, a + 6):
            for y in range(1, 6):
                m.set(x, y, 12, None)
        for x in (a + 1, a + 6):
            m.set(x, 5, 12, None) if False else None
        for x in range(a + 2, a + 6):
            m.set(x, 6, 12, YELLOW)
        for x in (a + 2, a + 5):
            m.set(x, 1, 2, MC + "hay_block[axis=y]"); m.set(x, 2, 2, MC + "hay_block[axis=x]") if i % 2 else None
        m.set(a + 3, 1, 2, MC + "water_cauldron[level=3]"); m.set(a + 4, 1, 2, barrel()); m.set(a + 4, 7, 6, d.lantern())
        for x in range(a + 2, a + 6, 3):
            m.set(x, 1, 12, fence(CEDAR)); m.set(x, 2, 12, fence(CEDAR))
        banner(m, a + 1 if i else a + 1, 5, 13, "purple" if i % 2 else "yellow", "south")
    elephant(m, 1 + 7 * 2 + 3 + 1, 7, "south") if False else None
    # quarters above, set back, with a walk before them
    t2 = block(m, 1, 1, WX - 2, 8, t, 4, foot=False)
    teeth(m, 1, 1, WX - 2, 12, t, {(x, z) for x in range(1, WX - 1) for z in range(0, 9)}); teeth(m, 1, 1, WX - 2, 8, t2)
    for i in range(4):
        a = 1 + i * 9
        for z in range(2, 8):
            for y in range(t, t + 4):
                if i:
                    m.set(a, y, z, RED if y == t else lime(a, y, z))
        gap(m, a + 5, a + 5, 8, 8, t, 2); door(m, a + 5, t, 8, "acacia"); m.set(a + 5, t + 3, 5, d.lantern())
        for k in range(3):
            x = a + 2 + k * 2
            m.set(x, t, 2, f"{MC}{['purple', 'white', 'red', 'orange'][i]}_bed[facing=north,occupied=false,part=head]"); m.set(x, t, 3, f"{MC}{['purple', 'white', 'red', 'orange'][i]}_bed[facing=north,occupied=false,part=foot]")
        m.set(a + 7, t, 2, chest()); m.set(a + 1, t, 7, [MC + "fletching_table", barrel(), MC + "smithing_table", pot()][i]); m.set(a + 3, t + 1, 8, PANE); m.set(a + 7, t + 1, 8, PANE)
    # yard with wall, gate, stairs up to the walk
    yard_wall(m, 1, 13, WX - 2, WZ - 3, SAND, sl(SMOOTH), gap={(x, WZ - 3) for x in range(c - 2, c + 3)} | {(x, 13) for x in range(2, WX - 2)}, h=4)
    for k in range(t - 1):
        z = 13 + (t - 2) - k
        for x in (2, 3):
            m.set(x, 1 + k, z, st(SMOOTH, "north"))
            for y in range(1, 1 + k):
                m.set(x, y, z, mix(SAND, x, y, z))
    for x in (2, 3):
        m.set(x, t, 12, None); m.set(x, t + 1, 12, None)
    for s in (-1, 1):
        for y in range(1, 7):
            m.set(c + 3 * s, y, WZ - 3, CUT if y in (1, 6) else SMOOTH)
        m.set(c + 3 * s, 7, WZ - 3, FIRE)
    for i, x in enumerate(range(10, 28, 4)):                              # straw men, targets, racks
        m.set(x, 1, 18, fence(CEDAR)); m.set(x, 2, 18, MC + "hay_block[axis=y]" if i % 2 else MC + "target"); m.set(x, 3, 18, MC + "carved_pumpkin[facing=south]") if i % 2 else None
    for x in range(c - 5, c + 6):
        for z in range(21, 26):
            m.set(x, 0, z, MC + "sand")
    canopy(m, 8, 23, 12, 26, 1, ["purple", "white"], CEDAR, h=4); table(m, 10, 24, 1, CEDAR)
    a, b = WX - 9, WX - 3                                                  # tower in the corner of the yard
    tt = block(m, a, 20, b, 26, 1, 14); teeth(m, a, 20, b, 26, tt); mx = (a + b) // 2
    gap(m, a, a, 23, 23, 1, 2); door(m, a, 1, 23, "acacia", facing="west"); ladder(m, b - 1, 21, 1, tt - 1, "south"); hatch(m, b - 1, tt - 1, 21, CEDAR); m.set(b - 1, 1, 25, barrel()); m.set(a + 1, 1, 25, chest("north")); chain(m, mx, 14, 23, 4)
    for y in (5, 6, 10, 11):
        m.set(mx, y, 26, PANE); m.set(b, y, 23, PANE); m.set(a, y, 23, PANE) if y > 6 else None
    m.set(mx, tt, 23, CUT); m.set(mx, tt + 1, 23, BIG_FIRE); tanit(m, mx, 7, 26, YELLOW)
    palm(m, 5, 26, h=7, soil=MC + "coarse_dirt"); palm(m, WX - 11, 27, h=6, soil=MC + "coarse_dirt")
    return m, (c, 1, WZ - 2)


def triple_walls():
    """The wall set of the Roman city (walls.py: same measures) in the dress of Carthage: limewash on dressed stone, red and purple bands."""
    import walls as w
    saved = {k: getattr(w, k) for k in ("face", "ashlar", "plinth", "tower", "STONE", "TILE", "PLANKS", "KEY", "QUOIN", "BANNER")}

    def face(x, y, z, top=None):
        if y <= 2:
            return mix(SAND, x, y, z)
        if y == 3:
            return RED
        if y == top:
            return CUT
        return PURPLE if y % 7 == 0 else lime(x, y, z)

    def flat(*a, **k):
        saved["tower"](*a, **{**k, "roof": False})
    w.face, w.ashlar, w.plinth, w.tower = face, lime, lambda x, y, z: CUT, flat
    w.STONE, w.TILE, w.PLANKS, w.KEY, w.QUOIN, w.BANNER = CUT, SMOOTH, f"{CEDAR}_planks", YELLOW, SMOOTH, MC + "purple_wall_banner[facing={}]"
    swap = (("minecraft:mossy_stone_bricks", CUT), ("minecraft:cracked_stone_bricks", CUT), ("minecraft:stone_bricks", CUT), ("minecraft:stone_brick_", "minecraft:sandstone_"),
            ("supplementaries:stone_tile_stairs", "minecraft:smooth_sandstone_stairs"), ("minecraft:spruce_", CEDAR + "_"), ("minecraft:red_bed", "minecraft:purple_bed"), ("minecraft:stone_brick[", "minecraft:sandstone["))
    out = {}
    for k, fn in {"murus": w.murus, "turris": lambda: w.turris(False), "turris_angularis": lambda: w.turris(True), "turris_angularis_interna": lambda: w.turris(True, True), "porta": gate}.items():
        m, off = fn()
        for p_, b in list(m.blocks.items()):
            for x, y in swap:
                b = b.replace(x, y)
            m.blocks[p_] = b
        if k.startswith("turris"):
            teeth(m, 1, 1, 11, 11, 16)
            canopy(m, 3, 3, 9, 9, 16, ["purple", "white"], CEDAR, h=4)
            m.set(2, 15, 2, tr(CEDAR, "east", "top"))
            for y in range(9, 15):
                m.set(2, y, 2, f"{MC}ladder[facing=east,waterlogged=false]")
        out["walls/" + k] = (m, off)
    for k, v in saved.items():
        setattr(w, k, v)
    return out


def gate():
    """City gate: two square towers, a passage five wide with a ceiling of cedar, elephants' heads of stone beside it."""
    import walls as w
    SX, SZ, zc = 25, 17, 5
    m = Model(SX, 30, SZ)
    W8 = w.WALK
    for x in range(SX):
        for z in range(13):
            m.set(x, 0, z, CUT)
    for lo, hi in ((0, 8), (16, 24)):
        s = -1 if lo == 0 else 1
        cx = (lo + hi) // 2
        for x in range(lo, hi + 1):
            for z in range(0, 13):
                e = x in (lo, hi) or z in (0, 12)
                for y in range(1, 19):
                    m.set(x, y, z, (mix(SAND, x, y, z) if y < 4 else RED if y == 4 else PURPLE if y in (12, 18) else lime(x, y, z)) if e else None)
                m.set(x, W8, z, CUT if e else SMOOTH); m.set(x, 19, z, CUT if e else SMOOTH)
        teeth(m, lo, 0, hi, 12, 20)
        for z in (0,):
            for y in (1, 2):
                m.set(cx, y, z, None)
        door(m, cx, 1, 0, "acacia", facing="north"); m.set(cx, 3, 0, YELLOW)
        for x in range(lo - 1, hi + 2):                                   # the walk of the wall leads through
            for z in range(4, 7):
                for y in (W8 + 1, W8 + 2, W8 + 3):
                    if 0 <= x < SX:
                        m.set(x, y, z, None)
                if 0 <= x < SX:
                    m.set(x, W8, z, SMOOTH)
        lx = lo + 1 if s < 0 else hi - 1
        for y in list(range(1, 20)):
            m.set(lx, y, 10, f"{MC}ladder[facing=north,waterlogged=false]")
        m.set(lx, 19, 10, tr(CEDAR, "north", "top"))
        for y in (6, 7, 14, 15):
            m.set(cx, y, 12, PANE); m.set(lo if s < 0 else hi, y, 9, PANE)
        m.set(cx, 4, 6, d.lantern()); m.set(cx, 18, 6, d.lantern()); m.set(cx + 2, 1, 10, barrel()); m.set(cx - 2 if s > 0 else cx + 1, 1, 10, MC + "fletching_table"); m.set(cx, W8 + 1, 10, chest("north"))
        tanit(m, cx, 8, 12, YELLOW)
        for y in range(7, W8):
            pass
        m.set(cx, 20, 6, CUT); m.set(cx, 21, 6, BIG_FIRE)
    for x in range(9, 16):                                                # passage
        for z in range(1, 12):
            for y in range(1, 8):
                m.set(x, y, z, None if 10 <= x <= 14 else (mix(SAND, x, y, z) if y < 3 else RED if y == 3 else lime(x, y, z)))
            for y in range(8, W8 + 1):
                m.set(x, y, z, f"{CEDAR}_planks" if y == 8 and 2 < z < 10 else SMOOTH if y == W8 else GOLD if y == 8 else PURPLE if y == W8 - 1 and z in (1, 11) else lime(x, y, z))
        for z in (1, 11):
            m.set(x, W8 + 1, z, lime(x, 0, z) if x % 2 else PURPLE); m.set(x, W8 + 2, z, sl(SMOOTH)) if x % 2 == 0 else None
    for x in (9, 15):
        for z in range(1, 12):
            m.set(x, W8 + 1, z, None) if 2 <= z <= 10 else None
    for z in (3, 9):
        m.set(12, 7, z, d.lantern())
    for s in (-1, 1):                                                     # heads of elephants beside the way
        x = 12 + 4 * s
        for dx in (0,):
            for y in (5, 6, 7):
                m.set(x, y, 12, MC + "stone"); m.set(x, y, 13, MC + "stone") if y < 7 else m.set(x, y, 13, sl(MC + "stone"))
            for y in (4, 3, 2):
                m.set(x, y, 13, MC + "stone")
            m.set(x - 1, 5, 13, GOLD); m.set(x + 1, 5, 13, GOLD)
    for x in range(10, 15):
        for z in (13, 14):
            m.set(x, 0, z, SMOOTH)
    return m, (12, 1, zc)


PIECES = {"wonder/cothon": cothon, "capital/agora": agora, "capital/gardens": gardens, "capital/suffet_palace": suffet_palace, "capital/eshmun_temple": eshmun_temple,
          "capital/market": market, "capital/barracks": barracks}
PIECES.update({f"capital/{k}": (lambda k=k: corner(k)) for k in ("stele", "oven", "cistern", "bench", "melqart")})

if __name__ == "__main__":
    import os
    here = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/carthage"))
    for sub in ("walls", "capital", "wonder"):
        os.makedirs(os.path.join(here, sub), exist_ok=True)
    want = sys.argv[1:]
    todo = {k: f for k, f in PIECES.items() if not want or any(q in k for q in want)}
    write({k: f for k, f in todo.items() if not k.startswith("wonder/")}, "carthage")
    for k, f in todo.items():
        if k.startswith("wonder/"):
            m, off = f()
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print("wrote carthage/" + k, f"{m.sx}x{m.sy}x{m.sz}")
    if not want or "walls" in want:
        from gen_roma import clear_doors
        for k, (m, off) in triple_walls().items():
            clear_doors(m)
            m.save(os.path.join(here, k + ".blueprint"), k + ".blueprint", off)
            print("wrote carthage/" + k, f"{m.sx}x{m.sy}x{m.sz}")
