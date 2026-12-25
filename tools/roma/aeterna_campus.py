"""Imperial Rome beyond the old forum: Trajan's forum with the column, the Pantheon, the great baths, the vaults of the new basilica, the temple of
Venus and Roma, the cattle market by the river, the mausoleum of Augustus, arches over the streets. See aeterna.py."""
from aeterna import *

BOOKS = MC + "bookshelf"


def bookcase(facing, k=0):
    f = "".join(f"slot_{i}_occupied={'true' if (i * 7 + k * 5) % 4 else 'false'}," for i in range(6))[:-1]
    return MC + f"chiseled_bookshelf[facing={facing},{f}]"


# =============================================================================================== forum of Trajan

def forum_traiani():
    """Gate with a six-horse chariot, square with the gilded rider between two porticoes, the Basilica Ulpia across its whole breadth, and behind it
    the column with its spiral of reliefs between two libraries. A ladder climbs inside the column to a platform."""
    W, D = 57, 72
    m = new(W, 52, D)
    c = 28
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    floor(m, 1, 1, W - 2, D - 2, 0, MARBLE, VELLUM, GRANITE, 8, PORPHYRY, c, 50)
    # ---- porticoes
    P0, P1 = 35, 66
    for s in (-1, 1):
        out, inn = (1, 8) if s < 0 else (W - 2, W - 9)
        lo, hi = min(out, inn), max(out, inn)
        f = "east" if s < 0 else "west"
        for z in range(P0, P1 + 1):
            for y in range(1, 10):
                m.set(out, y, z, STONE if y == 1 else RED if y in (2, 7) else MARBLE if y in (6, 9) else GIALLO if y == 8 else PLASTER)
            for x in range(lo, hi + 1):
                m.set(x, 0, z, PORPHYRY if (x + z) % 4 == 0 else DIORITE if (x + z) % 2 else MARBLE)
                if x != out:
                    m.set(x, 9, z, WOOD if x != inn else MARBLE)
                    put(m, x, 8, z, o.panel("coffer", "north", "top", False, GOLD if (x * 3 + z) % 7 == 0 else QUARTZ)) if x != inn else None
                m.set(x, 10, z, MARBLE); m.set(x, 11, z, MC + "smooth_stone" if x not in (out, inn) else MARBLE)
            t = z - P0
            if t % 3 == 0:
                o.shaft(m, inn, z, 1, 8, GIALLO if t % 2 else PORPHYRY, GOLD, "blockpillar")
            put(m, inn - s, 9, z, stairs("quartz", "west" if s < 0 else "east", "top")) if False else None
            m.set(inn - s, 10, z, stairs("quartz", d.OPP[f], "top"))
            m.set(inn, 12, z, QUARTZ if t % 6 == 0 else o.post("up", "turned"))
            if t % 6 == 0:                                                # captive Dacians on the attic
                m.set(inn, 13, z, PORPHYRY); m.set(inn, 14, z, STATUE.format(f))
            if t % 6 == 3:
                m.set(out - s, 1, z, CHISEL); m.set(out - s, 2, z, STATUE.format(f)); m.set(out, 5, z, GOLD)
                m.set((out + inn) // 2, 8, z, d.lantern())
            if t % 8 == 5:
                bench(m, [(out - s, z)], f)
    # ---- gate in the south
    for z in (P1 + 1, P1 + 2, P1 + 3):
        for x in range(1, W - 1):
            for y in range(1, 13):
                m.set(x, y, z, MARBLE if y in (1, 12) else QUARTZ if y != 8 else GOLD if x % 3 == 0 and z != P1 + 2 else MARBLE)
    d.cornice(m, 1, P1 + 1, W - 2, P1 + 3, 12)
    for gx, w, h in ((c, 3, 9), (c - 13, 1, 6), (c + 13, 1, 6)):
        for x in range(gx - w, gx + w + 1):
            for z in (P1 + 1, P1 + 2, P1 + 3):
                top = h if abs(x - gx) < max(1, w - 1) else h - 1
                for y in range(1, top + 1):
                    m.set(x, y, z, None)
                m.set(x, 0, z, PORPHYRY if (x + z) % 2 else MARBLE)
        for x in (gx - w - 1, gx + w + 1):
            for z in (P1 + 1, P1 + 3):
                for y in range(1, h + 1):
                    m.set(x, y, z, PILLAR if 1 < y < h else CHISEL)
    for x in (c - 9, c - 5, c + 5, c + 9, c - 17, c + 17, c - 22, c + 22):
        o.shaft(m, x, P1 + 4, 1, 11, PORPHYRY if abs(x - c) < 12 else GRANITE, GOLD, "blockpillar"); m.set(x, 12, P1 + 4, MARBLE); m.set(x, 13, P1 + 4, STATUE.format("south"))
    for gx in (c - 13, c + 13):
        m.set(gx, 9, P1 + 4, o.panel("boss", "south", mat=GOLD))
    m.fill(c - 7, 13, P1 + 1, c + 7, 16, P1 + 3, QUARTZ); m.fill(c - 7, 16, P1 + 1, c + 7, 16, P1 + 3, MARBLE); d.cornice(m, c - 7, P1 + 1, c + 7, P1 + 3, 16)
    for x in range(c - 6, c + 7):
        for q in (14, 15):
            m.set(x, q, P1 + 3, RED); put(m, x, q, P1 + 4, o.panel("slot" if (x + q) % 2 else "roundel", "south", mat=GOLD)) if x % 2 == 0 or q == 14 else None
    quadriga(m, c, 17, P1 + 1, 1, GOLD)
    # ---- the rider
    m.fill(c - 4, 1, 45, c + 4, 1, 57, MARBLE); m.fill(c - 3, 2, 46, c + 3, 6, 56, PORPHYRY); m.walls(c - 3, 2, 46, c + 3, 2, 56, MARBLE); m.walls(c - 3, 6, 46, c + 3, 6, 56, MARBLE); d.cornice(m, c - 3, 46, c + 3, 56, 6)
    for z in (48, 51, 54):
        m.set(c - 4, 4, z, o.panel("roundel", "west", mat=GOLD)); m.set(c + 4, 4, z, o.panel("roundel", "east", mat=GOLD))
    horse(m, c, 7, 51, 1, GOLD, GOLD, MC + "raw_gold_block")
    for x in (c - 12, c + 12):
        for z in (42, 60):
            fountain(m, x, z, 2)
        for z in (47, 55):
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    if dx or dz:
                        put(m, x + dx, 1, z + dz, slab("smooth_quartz"))
            m.set(x, 0, z, MC + "dirt"); m.set(x, 1, z, MC + "oak_log[axis=y]"); m.set(x, 2, z, MC + "oak_log[axis=y]"); crown(m, x, 4, z, 2, 1, LEAF)
        bench(m, [(x, 51)], "west" if x > c else "east")
        spot(m, TALK, x, 1, 44, "south"); spot(m, TALK, x, 1, 46, "north")
    # ---- Basilica Ulpia
    B0, B1 = 17, 33
    N0, N1 = B0 + 4, B1 - 4
    H, NH = 11, 19
    for x in range(1, W - 1):
        for z in range(B0, B1 + 1):
            m.set(x, 0, z, GIALLO if (x - c) % 6 < 2 and N0 < z < N1 else PORPHYRY if (x + z) % 4 == 0 else MARBLE)
    for x in range(1, W - 1):
        for z in (B0, B1):
            t = x - c
            open_ = z == B1 and (abs(t) <= 3 or 12 <= abs(t) <= 16) or z == B0 and (abs(t) <= 2 or 10 <= abs(t) <= 11)
            for y in range(1, H + 1):
                m.set(x, y, z, None if open_ and y < 8 else MARBLE if y in (1, H) else GOLD if open_ and y == 8 else RED if y == 2 else QUARTZ if y != 8 else GIALLO)
    for z in range(B0, B1 + 1):
        for x in (1, W - 2):
            for y in range(1, H + 1):
                m.set(x, y, z, MARBLE if y in (1, H) else RED if y == 2 else QUARTZ if y != 8 else GIALLO)
    for x in range(1, W - 1):
        for z in range(B0, B1 + 1):
            if z in (N0, N1) and 5 <= x <= W - 6 or x in (5, W - 6) and N0 <= z <= N1:
                t = x - c if z in (N0, N1) else z - (N0 + N1) // 2
                corner = x in (5, W - 6) and z in (N0, N1)
                m.set(x, H, z, MARBLE); m.set(x, NH, z, MARBLE)
                if corner or t % 3 == 0:
                    o.shaft(m, x, z, 1, H - 1, GRANITE, GOLD, "blockpillar")
                for y in range(H + 1, NH):
                    m.set(x, y, z, RED if y == H + 1 else PILLAR if corner or t % 6 == 0 else PANE if t % 6 in (2, 3, 4) and H + 2 < y < NH - 1 else GIALLO if y == NH - 1 else PLASTER)
            elif 5 < x < W - 6 and N0 < z < N1:
                m.set(x, NH + 0, z, RED if (x - c) % 4 and (z - N0) % 4 else MC + "stripped_dark_oak_log[axis=z]")
                put(m, x, NH - 1, z, o.panel("coffer", "north", "top", False, GOLD if (x + z) % 3 == 0 else QUARTZ)) if (x - c) % 4 else None
            elif z not in (B0, B1) and x not in (1, W - 2):
                m.set(x, H, z, WOOD)
    d.cornice(m, 5, N0, W - 6, N1, NH); d.cornice(m, 1, B0, W - 2, B1, H)
    o.gable(m, 5, N0, W - 6, N1, NH + 1, axis="x", overhang=1, fill=MARBLE, marble=True, clay=GOLD)
    for x in range(1, W - 1):
        for z in range(B0, B1 + 1):
            if not (5 <= x <= W - 6 and N0 <= z <= N1):
                put(m, x, H + 1, z, slab("smooth_stone") if x not in (1, W - 2) and z not in (B0, B1) else MARBLE)
    for x in range(c - 24, c + 25, 6):                                    # three porches, statues on the edge
        m.set(x, H + 2, B1, PORPHYRY); m.set(x, H + 3, B1, STATUE.format("south"))
    for gx, w in ((c, 4), (c - 14, 3), (c + 14, 3)):
        for x in (gx - w, gx + w):
            o.shaft(m, x, B1 + 2, 1, H - 2, GIALLO, GOLD, "blockpillar")
        m.fill(gx - w, H - 1, B1 + 1, gx + w, H, B1 + 2, MARBLE); d.cornice(m, gx - w, B1 + 1, gx + w, B1 + 2, H)
        for x in range(gx - w + 1, gx + w):
            m.set(x, H - 1, B1 + 3, o.panel("roundel" if x % 2 else "slot", "south", mat=GOLD))
        m.set(gx, H + 1, B1 + 2, GOLD); m.set(gx, H + 2, B1 + 2, STATUE.format("south"))
    for x in range(c - 16, c + 17, 8):
        chandelier(m, x, NH, (N0 + N1) // 2, 5, 2)
    for x in range(8, W - 7, 8):
        m.set(x, H - 1, B0 + 2, d.lantern()); m.set(x, H - 1, B1 - 2, d.lantern())
    glow(m, 8, 4, N0 + 2, W - 9, NH - 4, N1 - 2, 7); glow(m, 8, 7, B0 + 2, W - 9, 7, B0 + 2, 8, 11); glow(m, 8, 7, B1 - 2, W - 9, 7, B1 - 2, 8, 11)
    for s in (-1, 1):                                                     # tribunals at both ends
        for x in range(2, 5):
            for z in range(N0, N1 + 1):
                xx = x if s < 0 else W - 1 - x
                m.set(xx, 1, z, PORPHYRY if (x + z) % 2 else MARBLE)
        xx = 2 if s < 0 else W - 3
        zc = (N0 + N1) // 2
        m.set(xx, 2, zc, CHISEL); m.set(xx, 3, zc, GOLD); m.set(xx, 4, zc, STATUE.format("east" if s < 0 else "west"))
        for q in (-2, 2):
            m.set(xx, 2, zc + q, MC + "dark_oak_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]" % ("west" if s < 0 else "east"))
        for z in range(N0, N1 + 1):
            m.set(5 if s < 0 else W - 6, 1, z, slab("smooth_quartz")) if m.get(5 if s < 0 else W - 6, 1, z) == AIR else None
    # ---- column between the libraries
    kz = 8
    for x in range(c - 5, c + 6):
        for z in range(kz - 5, kz + 6):
            e = max(abs(x - c), abs(z - kz))
            if e <= 4:
                m.set(x, 1, z, MARBLE if e < 4 else slab("smooth_quartz"))
            if e <= 3:
                for y in range(2, 7):
                    m.set(x, y, z, (MARBLE if y in (2, 6) else CHISEL if (x + z) % 2 and e == 3 else QUARTZ))
    d.cornice(m, c - 3, kz - 3, c + 3, kz + 3, 6)
    disc(m, c, kz, 2.9, 7, MARBLE)
    TOP = 39
    paint = [CHISEL, QUARTZ, MC + "chiseled_sandstone", QUARTZ, CHISEL, DIORITE, MC + "chiseled_sandstone", RED, CHISEL, QUARTZ, GIALLO]
    for y in range(8, TOP):
        for x in range(c - 3, c + 4):
            for z in range(kz - 3, kz + 4):
                q = math.hypot(x - c, z - kz)
                if q <= 2.4:
                    a = math.atan2(z - kz, x - c) / (2 * math.pi)
                    band = (y - a * 4) % 4
                    m.set(x, y, z, MARBLE if band < 1 else paint[(x * 5 + z * 7 + y * 3) % 11] if q > 1.5 else STONE)
    disc(m, c, kz, 2.9, TOP, GOLD); m.fill(c - 3, TOP + 1, kz - 3, c + 3, TOP + 1, kz + 3, MARBLE); d.cornice(m, c - 3, kz - 3, c + 3, kz + 3, TOP + 1)
    ring = [(c + a, kz + b) for a, b in [(i, -3) for i in range(-3, 4)] + [(3, i) for i in range(-2, 4)] + [(i, 3) for i in range(2, -4, -1)] + [(-3, i) for i in range(2, -3, -1)]]
    balustrade(m, ring, TOP + 2, 3)
    for q in range(1, TOP + 2):                                           # inside: ladder from a door in the base
        m.set(c, q, kz, MC + "ladder[facing=south,waterlogged=false]"); m.set(c, q, kz - 1, STONE)
    m.set(c, TOP + 2, kz, None)
    for z in range(kz + 1, kz + 6):
        for y in (1, 2, 3):
            m.set(c, y, z, None)
    m.set(c, TOP + 1, kz, MC + "spruce_trapdoor[facing=south,half=top,open=true,powered=false,waterlogged=false]")
    m.fill(c - 1, TOP + 2, kz - 2, c + 1, TOP + 2, kz - 1, MARBLE); m.set(c, TOP + 3, kz - 1, GOLD); standing(m, c, TOP + 4, kz - 1, 0.8, GOLD, GOLD, 1, -1, spear=True)
    for s in (-1, 1):
        L0, L1 = (3, 19) if s < 0 else (W - 20, W - 4)
        for y in range(1, 13):
            m.walls(L0, y, 1, L1, y, 14, STONE if y == 1 else MARBLE if y in (12, 6) else RED if y == 2 else BRICKS)
        for x in range(L0 + 1, L1):
            for z in range(2, 14):
                m.set(x, 0, z, SERPENTINE if (x + z) % 4 == 0 else MARBLE if (x + z) % 2 else DIORITE)
                m.set(x, 12, z, WOOD)
                if z in (2, 3):
                    m.set(x, 6, z, WOOD if z == 3 else WOOD)
        for x in range(L0 + 1, L1):
            pil = (x - L0) % 4 == 0
            for y in range(1, 12):
                if y != 6:
                    m.set(x, y, 2, PILLAR if pil else BOOKS if (x + y) % 3 else bookcase("south", x + y))
            if (x - L0) % 4 == 0:
                o.shaft(m, x, 4, 1, 5, PORPHYRY, GOLD)
            m.set(x, 6, 4, MARBLE); m.set(x, 7, 4, o.post("up", "turned"))
        mx = (L0 + L1) // 2
        lx = L0 + 1 if s < 0 else L1 - 1
        for q in range(1, 7):
            m.set(lx, q, 5, MC + "ladder[facing=%s,waterlogged=false]" % ("east" if s < 0 else "west"))
        m.set(lx, 7, 4, None); m.set(lx, 6, 4, WOOD); m.set(lx, 7, 5, MC + "ladder[facing=%s,waterlogged=false]" % ("east" if s < 0 else "west")); m.set(lx, 6, 5, MC + "ladder[facing=%s,waterlogged=false]" % ("east" if s < 0 else "west"))
        for x in range(mx - 3, mx + 4, 3):
            m.set(x, 1, 9, MC + "lectern[facing=south,has_book=false,powered=false]"); m.set(x, 1, 7, MC + "dark_oak_slab[type=top,waterlogged=false]"); m.set(x + 1, 1, 7, MC + "dark_oak_slab[type=top,waterlogged=false]"); m.set(x, 2, 7, SU + "globe" if x == mx else SU + "candle_holder_white[candles=3,face=floor,facing=south,lit=true,waterlogged=false]")
        for z in (7, 11):
            chandelier(m, mx, 12, z, 3)
        glow(m, L0 + 3, 4, 7, L1 - 3, 9, 12, 6)
        dxw = L1 if s < 0 else L0
        for z in (7, 8, 9):
            for y in (1, 2, 3, 4):
                m.set(dxw, y, z, None)
            m.set(dxw, 5, z, GOLD)
        for z in (5, 11):
            for y in (8, 9, 10):
                m.set(dxw, y, z, PANE); m.set(L0 if s < 0 else L1, y, z, PANE)
        d.cornice(m, L0, 1, L1, 14, 12)
        o.hipped(m, L0, 1, L1, 14, 13, 1)
    for s in (-1, 1):
        cypress(m, c + 6 * s, 3, 8); cypress(m, c + 6 * s, 14, 8)
        lamp(m, c + 6 * s, 1, 11, 4)
        lamp(m, c + 26 * s, 1, D - 1, 3); lamp(m, c + 7 * s, 1, D - 1, 3)
    return m, (c, 1, D - 1)


# =============================================================================================== pantheon

def pantheum():
    """The Pantheon in half its true size: a sphere of thirty-eight blocks fits between floor and dome. Five rings of coffers with gilded stars, an open
    eye, seven niches with the gods behind coloured columns, a porch of sixteen giant columns, bronze doors."""
    W, D = 49, 74
    RI, RO, DR = 19.3, 23.4, 19                                           # inner and outer radius, height of the drum
    c, cz = 24, 24
    m = new(W, 48, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    floor(m, 0, 48, W - 1, D - 1, 0, TRAVERTINE, MARBLE, GRANITE, 7, PORPHYRY, c, 66)
    NICHE = [0, 45, 90, 135, 180, 225, 315]                               # 90 = north here (−z), the door is at 270
    for x in range(W):
        for z in range(50):
            dx, dz = x - c, z - cz
            q = math.hypot(dx, dz)
            if q > RO + 0.4:
                continue
            a = math.degrees(math.atan2(-dz, dx)) % 360
            if q <= RI:
                u, v = dx % 6, dz % 6
                sq = 1 <= u <= 5 and 1 <= v <= 5
                odd = (dx // 6 + dz // 6) % 2
                ring = math.hypot(u - 3, v - 3)
                m.set(x, 0, z, GRANITE if not sq else (PORPHYRY if ring < 2.3 else MARBLE) if odd else (GIALLO if max(abs(u - 3), abs(v - 3)) < 2 else MARBLE))
                continue
            near = min(NICHE, key=lambda n: abs((a - n + 180) % 360 - 180))
            off = math.radians((a - near + 180) % 360 - 180) * q           # way along the wall from the middle of the niche
            deep = RI + 3.2
            door_ = dz > 0 and abs(dx) <= 3
            for y in range(1, DR + 5):
                outer = q > RO - 0.7
                if y > DR and q < RI + 1.2:
                    continue
                if outer:
                    k = int(a // 7.5)
                    s = STONE if y == 1 else MARBLE if y in (8, 15, DR + 4) else BRICK if (y + k) % 9 else MC + "granite"
                    if a % 15 < 1.6 and y not in (1,):
                        s = QUARTZ
                elif q < RI + 1.1:
                    s = (MARBLE if y in (1, 11, 12, DR) else PORPHYRY if y == 2 else GOLD if y == 10 else SERPENTINE if y == 13 else
                         (GIALLO if int(a // 5) % 2 else MARBLE) if y < 10 else (PORPHYRY if int(a // 7.5) % 2 else MARBLE))
                else:
                    s = STONE
                if abs(off) < 3.0 and q < deep and y < 10 and not door_:
                    s = None
                elif abs(off) < 3.6 and q < deep + 0.9 and y < 11 and not outer and not door_:
                    s = RED if y < 8 else GOLD if y == 9 else MARBLE
                if door_ and y < 10:
                    s = None if abs(dx) < 3 else (GOLD if q > RO - 1.5 or q < RI + 1 else MARBLE)
                if door_ and y == 10:
                    s = GOLD
                m.set(x, y, z, s) if s else m.set(x, y, z, None)
            m.set(x, 0, z, PORPHYRY if door_ else MARBLE)
    # columns before the niches, gods inside, small shrines between them
    for n in NICHE:
        ra = math.radians(n)
        at = lambda r, t: (int(round(c + math.cos(ra) * r - math.sin(ra) * t)), int(round(cz - math.sin(ra) * r - math.cos(ra) * t)))
        f = {0: "west", 45: "south", 90: "south", 135: "south", 180: "east", 225: "north", 315: "north"}[n]
        for t in (-2, 2):
            x, z = at(RI + 0.4, t)
            o.shaft(m, x, z, 1, 9, GIALLO if n % 90 else PORPHYRY, GOLD, "blockpillar")
        x, z = at(RI + 2.3, 0)
        for y in range(1, 4):
            m.set(x, y, z, PORPHYRY if y == 2 else MARBLE)
        m.set(x, 4, z, GOLD); m.set(x, 5, z, STATUE.format(f)); 
        for t in (-1, 1):
            xx, zz = at(RI + 2.3, t * 2)
            put(m, xx, 1, zz, CHISEL); put(m, xx, 2, zz, SU + "candle_holder_white[candles=4,face=floor,facing=south,lit=true,waterlogged=false]")
    for n in (22.5, 67.5, 112.5, 157.5, 202.5, 247.5, 292.5, 337.5):
        ra = math.radians(n)
        x, z = int(round(c + math.cos(ra) * (RI - 0.7))), int(round(cz - math.sin(ra) * (RI - 0.7)))
        f = toward(x, z, c, cz)
        card = "west" if x > c and abs(x - c) > abs(z - cz) else "east" if x < c and abs(x - c) > abs(z - cz) else "south" if z < cz else "north"
        m.set(x, 1, z, CHISEL); m.set(x, 2, z, GOLD); m.set(x, 3, z, STATUE.format(card))
    # dome: coffered shell, steps outside, eye
    for x in range(W):
        for z in range(50):
            dx, dz = x - c, z - cz
            q = math.hypot(dx, dz)
            for y in range(0, 26):
                r = math.sqrt(q * q + y * y)
                if q < 4.2 and y > 12:
                    continue
                a = (math.degrees(math.atan2(-dz, dx)) % 360)
                if RI < r <= RI + 1.05:
                    el = math.degrees(math.atan2(y, q))
                    row = int((el - 6) // 11)
                    cell = (a + 6.43) % 12.857
                    rib = cell < 3.2 or (el - 6) % 11 < 3.2
                    m.set(x, DR + 1 + y, z, MARBLE if row < 0 or row > 4 or rib else None)
                elif RI + 1.05 < r <= RI + 2.1:
                    el = math.degrees(math.atan2(y, q))
                    star = abs((a + 6.43) % 12.857 - 8) < 1.7 and abs((el - 6) % 11 - 7) < 2.4
                    m.set(x, DR + 1 + y, z, GOLD if star else VELLUM if (el - 6) % 11 >= 2.6 and 6 < el < 61 else MARBLE)
                elif RI + 2.1 < r <= RI + 3.2:
                    step = DR + 1 + y
                    m.set(x, step, z, MARBLE if y < 5 else BRONZE2 if (int(a // 10) + y) % 7 else MC + "waxed_exposed_cut_copper")
    for k in range(5):                                                    # stepped rings at the foot of the dome
        for x in range(W):
            for z in range(50):
                q = math.hypot(x - c, z - cz)
                if RO - 0.8 - k * 0.9 < q <= RO + 0.4 - k * 0.9:
                    put(m, x, DR + 5 + k, z, MARBLE if k < 4 else slab("smooth_quartz"))
    top = DR + 1 + 22
    for x in range(c - 6, c + 7):
        for z in range(cz - 6, cz + 7):
            q = math.hypot(x - c, z - cz)
            if q <= 4.2:
                for y in range(DR + 13, DR + 30):
                    m.set(x, y, z, None)
            elif q <= 5.3:
                for y in range(DR + 19, DR + 23):
                    m.set(x, y, z, GOLD)
                m.set(x, DR + 23, z, slab("smooth_quartz"))
    for i in range(24):                                                   # lamps on the cornice
        a = math.radians(i * 15 + 7.5)
        x, z = int(round(c + (RI - 0.6) * math.cos(a))), int(round(cz + (RI - 0.6) * math.sin(a)))
        if m.get(x, 12, z) == AIR:
            m.set(x, 12, z, slab("smooth_quartz", "top")); m.set(x, 13, z, LAMP)
    for dx, dz in ((-8, -8), (8, -8), (-8, 8), (8, 8)):
        d.brazier(m, c + dx, 1, cz + dz)
    m.fill(c - 1, 1, cz - 13, c + 1, 1, cz - 12, MARBLE); m.set(c, 2, cz - 13, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for r, y in ((6, 5), (13, 5), (14, 13), (6, 14), (16, 21), (9, 24), (14, 28), (8, 32), (6, 35)):      # the light of the eye fills the whole room
        for i in range(max(4, r)):
            a = 2 * math.pi * i / max(4, r)
            glow(m, round(c + r * math.cos(a)), y, round(cz + r * math.sin(a)), round(c + r * math.cos(a)), y, round(cz + r * math.sin(a)))
    for x in (c - 4, c + 4):
        spot(m, VIEW, x, 1, cz + 6, "north"); spot(m, PRAY, x, 1, cz - 9, "north")
    # block between drum and porch
    bz0, bz1 = cz + 20, cz + 27
    for x in range(c - 19, c + 20):
        for z in range(bz0, bz1 + 1):
            q = math.hypot(x - c, z - cz)
            if q <= RO - 0.7 and z < cz + RI + 3:
                if q <= RI + 0.1:
                    continue
            for y in range(1, DR + 5):
                if abs(x - c) <= 2 and y < 10:
                    m.set(x, y, z, None); continue
                if q > RO - 0.7 or z >= cz + 23:
                    face = z == bz1 or abs(x - c) == 19
                    m.set(x, y, z, MARBLE if y in (1, 15, DR + 4) or face and y == 10 else BRICKS if face else STONE)
            m.set(x, 0, z, PORPHYRY if abs(x - c) <= 2 and (x + z) % 2 else MARBLE)
    for x in range(c - 19, c + 20):
        for z in range(bz0, bz1 + 1):
            if m.get(x, DR + 4, z) != AIR and math.hypot(x - c, z - cz) > RO:
                put(m, x, DR + 5, z, slab("smooth_quartz"))
    d.cornice(m, c - 19, bz1 - 3, c + 19, bz1, DR + 4)
    for s in (-1, 1):
        for y in range(1, 10):
            m.set(c + 3 * s, y, bz1, GOLD if y in (1, 9) else PORPHYRY)
        for y in (1, 3, 5, 7):
            fc = "west" if s > 0 else "east"
            for hf, yy in (("lower", y), ("upper", y + 1)):
                m.set(c + 2 * s, yy, bz1 - 1, f"minecraft:waxed_copper_door[facing={fc},half={hf},hinge={'left' if s > 0 else 'right'},open=false,powered=false]")
        nx = c + 11 * s                                                   # niches with Augustus and Agrippa
        for x in range(nx - 1, nx + 2):
            for y in range(3, 10):
                m.set(x, y, bz1, RED if False else None); m.set(x, y, bz1 - 1, RED)
            m.set(x, 2, bz1, MARBLE)
        standing(m, nx, 3, bz1, 0.62, QUARTZ, MARBLE, 1, s)
    m.fill(c - 3, 10, bz1, c + 3, 10, bz1, GOLD)
    # porch
    P0, P1 = bz1 + 1, bz1 + 18
    floor(m, c - 20, P0, c + 20, P1 + 1, 0, MARBLE, GIALLO, GRANITE, 5, PORPHYRY, c, P0 + 8)
    HC = 14
    xs = [c - 17.5 + 5 * i for i in range(8)]
    for i in range(8):
        x = int(math.floor(c - 17.5 + 5 * i + 0.5)) if False else c - 18 + 5 * i + (1 if i >= 4 else 0)
        giant(m, x, P1 - 1, 1, HC, GRANITE if 0 < i < 7 else PORPHYRY, MARBLE)
        if i in (0, 2, 5, 7):
            for z in (P1 - 7, P1 - 13):
                giant(m, x, z, 1, HC, PORPHYRY, MARBLE)
    x0, x1 = c - 20, c + 20
    m.fill(x0, HC + 1, P0, x1, HC + 1, P1, MARBLE)
    for x in range(x0 + 1, x1):
        for z in range(P0, P1):
            put(m, x, HC, z, o.panel("coffer", "north", "top", False, GOLD if (x - c) % 5 == 0 and (z - P0) % 4 == 2 else QUARTZ))
    m.walls(x0, HC + 2, P0, x1, HC + 2, P1, QUARTZ); m.fill(x0, HC + 3, P0, x1, HC + 3, P1, MARBLE)
    for x in range(x0, x1 + 1):                                           # M AGRIPPA L F COS TERTIVM FECIT
        put(m, x, HC + 2, P1 + 1, o.panel(["slot", "roundel", "slot", "vertical_bars"][x % 4], "south", mat=GOLD))
        m.set(x, HC + 3, P1 + 1, stairs("quartz", "north", "top"))
    for z in range(P0, P1 + 1):
        m.set(x0 - 1, HC + 3, z, stairs("quartz", "east", "top")); m.set(x1 + 1, HC + 3, z, stairs("quartz", "west", "top"))
    o.gable(m, x0, P0, x1, P1, HC + 4, axis="z", overhang=1, over_ends=0, fill=MARBLE, marble=True, clay=GOLD if False else o.TILE)
    apex = pediment(m, x0, x1, P1, HC + 4, 1, MC + "blue_terracotta")
    m.set(c, apex + 1, P1, GOLD); m.set(c, apex + 2, P1, STATUE.format("south"))
    for z in (P0 + 4, P0 + 10):
        for x in (c - 5, c + 5):
            chandelier(m, x, HC + 1, z, 3)
    for x in (c - 13, c + 13):
        lamp(m, x, 1, D - 1, 4)
    for s in (-1, 1):
        cypress(m, c + 23 * s, 56, 9); cypress(m, c + 23 * s, 62, 9)
        spot(m, TALK, c + 8 * s, 1, P1 - 4, "south"); spot(m, TALK, c + 8 * s, 1, P1 - 3, "north")
    return m, (c, 1, D - 1)


# =============================================================================================== baths

def groin(m, x0, x1, z0, z1, y, rise, s, ribs=MARBLE):
    """Cross vault over a rectangle: underside at y .. y + rise; s = material, ribs along the edges and the diagonals."""
    cx, cz, hx, hz = (x0 + x1) / 2, (z0 + z1) / 2, (x1 - x0) / 2 + 0.5, (z1 - z0) / 2 + 0.5
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            u, v = abs(x - cx) / hx, abs(z - cz) / hz
            a, b = math.sqrt(max(0, 1 - u * u)), math.sqrt(max(0, 1 - v * v))
            h = int(round(max(a, b) * rise))
            lo = int(round(max(math.sqrt(max(0, 1 - min(1, u + 1 / hx) ** 2)), math.sqrt(max(0, 1 - min(1, v + 1 / hz) ** 2))) * rise))
            rib = abs(u - v) < 0.09 or x in (x0, x1) or z in (z0, z1)
            for q in range(min(lo, h), h + 1):
                m.set(x, y + q, z, ribs if rib else s(x, y, z) if callable(s) else s)


def thermae_maximae():
    """The great baths: open swimming pool behind the front, cold hall under three cross vaults thirty blocks high, warm room, the hot rotunda with
    seven basins under a bronze dome, on both sides an exercise court with porticoes, gardens at the back."""
    W, D = 95, 74
    m = new(W, 42, D)
    c = 47
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(0, 0, 24, W - 1, 0, D - 1, STONE)
    floor(m, 0, 68, W - 1, D - 1, 0, TRAVERTINE, MARBLE, GRANITE, 7, PORPHYRY, c, 71)
    F = 67                                                                # line of the front wall
    H = 14

    def wall(x0, z0, x1, z1, h=H, y0=1):
        for y in range(y0, h + 1):
            s = STONE if y == 1 else PORPHYRY if y == 2 else MARBLE if y in (3, 9, h) else RED if y == 10 else GIALLO if y == h - 1 else PLASTER
            m.fill(x0, y, z0, x1, y, z1, s)

    def way(x0, x1, z0, z1, h=6):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                for y in range(1, h + 1):
                    m.set(x, y, z, None)
                m.set(x, 0, z, PORPHYRY if (x + z) % 2 else MARBLE)
                m.set(x, h + 1, z, GOLD)
    # ---- exercise courts
    for s in (-1, 1):
        a, b = (1, 26) if s < 0 else (68, 93)
        for z0, z1, x0, x1 in ((24, 24, a, b), (F, F, a, b)):
            wall(x0, z0, x1, z1)
        wall(a, 24, a, F); wall(b, 24, b, F)
        ia, ib, ja, jb = a + 5, b - 5, 29, F - 5
        for x in range(a + 1, b):
            for z in range(25, F):
                court = ia < x < ib and ja < z < jb
                if court:
                    m.set(x, 0, z, MC + "sand" if (x + z) % 5 else MC + "smooth_sandstone")
                else:
                    u, v = (x - a) % 4, (z - 24) % 4
                    m.set(x, 0, z, BLACK if (u, v) in ((0, 0), (1, 1), (3, 3)) else MARBLE)       # black and white mosaic
                    m.set(x, 7, z, WOOD); m.set(x, 8, z, STONE if x in (ia, ib) or z in (ja, jb) else MC + "smooth_stone")
                edge = (x in (ia, ib) and ja <= z <= jb) or (z in (ja, jb) and ia <= x <= ib)
                if edge:
                    t = (z - ja) if x in (ia, ib) else (x - ia)
                    corner = x in (ia, ib) and z in (ja, jb)
                    m.set(x, 7, z, MARBLE); m.set(x, 8, z, MARBLE)
                    m.set(x, 9, z, o.post("up", "turned") if t % 4 else CHISEL)
                    if corner or t % 4 == 0:
                        o.shaft(m, x, z, 1, 6, SERPENTINE if t % 8 else PORPHYRY, GOLD, "blockpillar")
                        if not corner and t % 8 == 0:
                            m.set(x, 10, z, STATUE.format("south" if z == ja else "north" if z == jb else "east" if x == ia else "west"))
        for z in range(31, F - 6, 6):                                     # benches, weights, lamps
            for x, f in ((a + 1, "east"), (b - 1, "west")):
                m.set(x, 1, z, stairs("smooth_quartz", d.OPP[f])); m.set(x, 1, z + 1, stairs("smooth_quartz", d.OPP[f])); spot(m, SIT, x, 1, z, f)
                m.set(x, 6, z + 3, d.lantern())
        mx = (a + b) // 2
        for z in (34, 45, 56):
            m.set(mx + 3, 1, z, SU + "sack[open=false]"); m.set(mx - 3, 1, z, MC + "hay_block[axis=y]"); spot(m, PLAY, mx - 1, 1, z, "east"); spot(m, PLAY, mx + 2, 1, z, "west")
        # upper wall of the court: windows with columns
        for z in range(27, F - 1, 4):
            for x in (a, b):
                if (s < 0) == (x == a):
                    for y in (11, 12):
                        m.set(x, y, z, PANE); m.set(x, y, z + 1, PANE)
        for x in range(a + 3, b - 2, 5):                                  # front windows and half columns
            for y in (4, 5, 6, 11, 12):
                m.set(x, y, F, PANE); m.set(x + 1, y, F, PANE)
        for x in range(a, b + 1, 5):
            o.shaft(m, x, F + 1, 1, 8, PORPHYRY, GOLD, "blockpillar"); o.shaft(m, x, F + 1, 10, 13, QUARTZ, GOLD, "blockpillar"); m.set(x, 9, F + 1, MARBLE)
            m.set(x, H + 2, F, CHISEL); m.set(x, H + 3, F, STATUE.format("south"))
        d.cornice(m, a, 24, b, F, H); m.walls(a, H + 1, 24, b, H + 1, F, MARBLE)
        for x in range(a + 1, b):
            for z in range(25, F):
                if not (ia <= x <= ib and ja <= z <= jb):
                    pass
        # garden behind
        for x in range(a + 2, b - 1, 5):
            for z in (4, 19):
                cypress(m, x, z, 8)
        for (tx, tz) in ((a + 6, 11), (b - 6, 11)):
            plane_tree(m, tx, tz, 5, 3)
        for x in range(a, b + 1):
            m.set(x, 0, 11, TRAVERTINE) if abs(x - mx) < 9 else None
        for z in range(1, 24):
            m.set(mx, 0, z, TRAVERTINE); m.set(mx + 1, 0, z, TRAVERTINE)
        fountain(m, mx, 11, 3)
        for k in (-4, 4):
            bench(m, [(mx + k, 9), (mx + k, 10)], "west" if k > 0 else "east")
        for x in range(a + 1, b):
            for z in range(1, 24):
                if m.get(x, 0, z) == GRASS and m.get(x, 1, z) == AIR and (x * 7 + z * 3) % 11 == 0:
                    m.set(x, 1, z, MC + ["poppy", "allium", "white_tulip", "oxeye_daisy", "cornflower"][(x + z) % 5])
        for y in (1, 2, 3, 4):
            m.set(mx, y, 24, None); m.set(mx + 1, y, 24, None)
        m.set(mx, 5, 24, MARBLE); m.set(mx + 1, 5, 24, MARBLE)
    # ---- the middle: pool, cold hall, warm room, rotunda
    A, B = 26, 68
    wall(A, F, B, F, 16)
    # front of the middle: five arches high as the wall
    for k in range(-2, 3):
        gx = c + 8 * k
        for x in range(gx - 2, gx + 3):
            for y in range(1, 9 if abs(x - gx) < 2 else 8):
                m.set(x, y, F, None if k in (-2, 2, 0) or y > 5 else (PORPHYRY if y == 1 else MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]"))
            for y in range(11, 15 if abs(x - gx) < 2 else 14):
                m.set(x, y, F, PANE)
        for x in (gx - 4, gx + 4):
            o.shaft(m, x, F + 1, 1, 9, PORPHYRY, GOLD, "blockpillar"); m.set(x, 10, F + 1, MARBLE); o.shaft(m, x, F + 1, 11, 15, GIALLO, GOLD, "blockpillar")
            m.set(x, 18, F, CHISEL); m.set(x, 19, F, STATUE.format("south"))
    for x in range(A, B + 1):
        put(m, x, 10, F + 1, stairs("quartz", "north", "top")); m.set(x, 17, F, MARBLE); put(m, x, 16, F + 1, stairs("quartz", "north", "top"))
    P0, P1 = 52, 66                                                       # natatio, open to the sky
    for x in range(A + 1, B):
        for z in range(P0, P1 + 1):
            pool = 34 <= x <= 60 and 54 <= z <= 63
            m.set(x, 0, z, MARBLE if (x + z) % 2 else DIORITE)
            if pool:
                rim = x in (34, 60) or z in (54, 63)
                m.set(x, 0, z, MC + "prismarine_bricks" if not rim else MARBLE); m.set(x, 1, z, MARBLE if rim else WATER); m.set(x, 2, z, slab("smooth_quartz") if rim else None)
    for x in (34, 60):
        for z in range(57, 61):
            m.set(x, 2, z, None); m.set(x, 1, z, slab("smooth_quartz"))
            m.set(x + (1 if x == 34 else -1), 1, z, WATER)
    for x in range(35, 60, 4):
        m.set(x, 2, 54, CHISEL); m.set(x, 3, 54, STATUE.format("south"))
    wall(A, 51, B, 51, 24)
    for y0, h, mat in ((1, 8, PORPHYRY), (11, 7, GIALLO)):
        for x in range(A + 2, B - 1, 5):
            o.shaft(m, x, 52, y0, y0 + h - 1, mat, GOLD, "blockpillar"); m.set(x, y0 + h, 52, MARBLE)
    for x in range(A + 1, B):
        m.set(x, 9, 52, MARBLE); m.set(x, 18, 52, stairs("quartz", "south", "top"))
    for x in range(A + 4, B - 3, 5):
        m.set(x, 10, 52, CHISEL); m.set(x, 11, 52, STATUE.format("south")) if m.get(x, 11, 52) == AIR else None
    for s in (-1, 1):                                                     # changing rooms beside the pool
        x0, x1 = (A + 1, A + 5) if s < 0 else (B - 5, B - 1)
        xx = x1 + 1 if s < 0 else x0 - 1
        for z in range(P0 + 1, P1 + 1):
            for y in range(1, 9):
                m.set(xx, y, z, PLASTER if y > 2 else PORPHYRY)
            for x in range(x0, x1 + 1):
                m.set(x, 8, z, WOOD); m.set(x, 9, z, MARBLE)
        for z in (59, 60):
            for y in (1, 2, 3, 4):
                m.set(xx, y, z, None)
        for z in range(P0 + 2, P1 - 1):
            ox = x0 if s < 0 else x1
            if not 58 <= z <= 61:
                m.set(ox, 1, z, stairs("smooth_quartz", "west" if s < 0 else "east")); m.set(ox, 3, z, SU + "item_shelf[facing=%s]" % ("east" if s < 0 else "west"))
        m.set((x0 + x1) // 2, 7, 57, d.lantern()); m.set((x0 + x1) // 2, 7, 63, d.lantern())
        way(x0 + 1, x0 + 3, P0 - 1, P0 - 1, 5); way((A if s < 0 else B), (A if s < 0 else B), 59, 60, 4)
    # cold hall: 41 by 17, three cross vaults
    Z0, Z1 = 33, 50
    wall(A, Z0 - 1, A, Z1 + 1, 24); wall(B, Z0 - 1, B, Z1 + 1, 24); wall(A, Z0 - 1, B, Z0 - 1, 24)
    floor(m, A + 1, Z0, B - 1, Z1, 0, MARBLE, GIALLO, SERPENTINE, 7, PORPHYRY, c, (Z0 + Z1) // 2)
    bays = [(A + 1, A + 14), (A + 15, B - 15), (B - 14, B - 1)]
    for a, b in bays:
        groin(m, a, b, Z0, Z1, 17, 8, lambda x, y, z: RED if (x + z) % 3 == 0 else PLASTER, GOLD)
        for z, zz in ((Z0 - 1, 0), (Z1 + 1, 0)):                          # half-round windows under the vaults
            mid = (a + b) / 2
            for x in range(a + 1, b):
                for y in range(17, 24):
                    if ((x - mid) / 5.6) ** 2 + ((y - 16.5) / 6.3) ** 2 <= 1:
                        m.set(x, y, z, PANE if abs(x - mid) not in (2.5, 1.5) or True else MARBLE)
    for x in (A + 1, A + 14, A + 15, B - 15, B - 14, B - 1):              # eight monolithic columns carry the vaults
        for z in (Z0, Z1):
            for y in range(1, 17):
                m.set(x, y, z, GRANITE if 1 < y < 14 else MARBLE if y != 14 else GOLD)
    for s in (-1, 1):                                                     # cold tubs in the four corners, statues
        for z0, z1 in ((Z0 + 1, Z0 + 5), (Z1 - 5, Z1 - 1)):
            x0, x1 = (A + 2, A + 9) if s < 0 else (B - 9, B - 2)
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    rim = x in (x0, x1) or z in (z0, z1)
                    m.set(x, 1, z, PORPHYRY if rim else WATER); m.set(x, 0, z, MC + "prismarine_bricks" if not rim else MARBLE)
                    if rim:
                        m.set(x, 2, z, slab("smooth_quartz") if (x + z) % 3 else None)
            m.set((x0 + x1) // 2, 1, z1 if z0 == Z0 + 1 else z0, slab("smooth_quartz")); m.set((x0 + x1) // 2, 2, z1 if z0 == Z0 + 1 else z0, None)
    fountain(m, c, (Z0 + Z1) // 2, 4)
    m.set(c, 2, (Z0 + Z1) // 2, GOLD); m.set(c, 3, (Z0 + Z1) // 2, STATUE.format("south"))
    for x in (A + 8, c, B - 8):
        chandelier(m, x, 25, (Z0 + Z1) // 2 - (3 if x == c else 0), 9, 2) if False else None
    for x in (c - 6, c + 6):
        d.brazier(m, x, 1, Z0 + 2); d.brazier(m, x, 1, Z1 - 2)
        m.set(x, 1, Z0 + 4, CHISEL); m.set(x, 2, Z0 + 4, STATUE.format("south"))
    for x in (A + 14, B - 14):
        for z in (Z0 + 1, Z1 - 1):
            sconce(m, x, 6, z, "south" if z == Z0 + 1 else "north")
    way(c - 2, c + 2, 51, 51, 7); m.fill(c - 2, 1, 52, c + 2, 8, 52, None); way(A, A, 41, 43, 6); way(B, B, 41, 43, 6)
    glow(m, A + 5, 5, Z0 + 3, B - 5, 19, Z1 - 3, 7)
    # flat terrace over the hall walls and a tiled cap over the vaults
    m.walls(A, 25, Z0 - 1, B, 26, Z1 + 1, MARBLE); d.cornice(m, A, Z0 - 1, B, Z1 + 1, 25)
    for x in range(A, B + 1):
        for z in range(Z0 - 1, Z1 + 2):
            if m.get(x, 25, z) == AIR:
                m.set(x, 26, z, STONE)
    o.gable(m, A, Z0 - 1, B, Z1 + 1, 27, axis="x", overhang=1, fill=MARBLE, marble=True)
    # warm room
    T0, T1 = 25, 31
    wall(c - 14, T0 - 1, c + 14, T0 - 1, 14); wall(c - 14, T0, c - 14, T1, 14); wall(c + 14, T0, c + 14, T1, 14)
    for x in range(c - 13, c + 14):
        for z in range(T0, T1 + 1):
            m.set(x, 0, z, GIALLO if (x + z) % 2 else PORPHYRY); m.set(x, 14, z, MARBLE); put(m, x, 13, z, o.panel("coffer", "north", "top", False, GOLD if (x + z) % 3 == 0 else QUARTZ))
            m.set(x, 15, z, slab("smooth_stone"))
    way(c - 2, c + 2, 32, 32, 7); way(c - 2, c + 2, T0 - 2, T0 - 1, 7)
    for s in (-1, 1):
        for x in range(c + 5 * s, c + 13 * s, 2 * s):
            m.set(x, 1, T1, stairs("smooth_quartz", "south")); spot(m, SIT, x, 1, T1, "north") if x % 4 == 1 else None
        d.brazier(m, c + 12 * s, 1, T0 + 2); chandelier(m, c + 8 * s, 14, T0 + 3, 3)
        x0, x1 = (c - 13, c - 7) if s < 0 else (c + 7, c + 13)
        for x in range(x0, x1 + 1):
            for z in range(T0, T0 + 3):
                rim = x in (x0, x1) or z == T0 + 2
                m.set(x, 1, z, MARBLE if rim else WATER)
        m.set((x0 + x1) // 2, 1, T0 + 2, slab("smooth_quartz"))
    for s in (-1, 1):                                                     # service yards between the courts and the warm room
        x0, x1 = (A + 1, c - 15) if s < 0 else (c + 15, B - 1)
        for x in range(x0, x1 + 1):
            for z in range(T0, T1 + 1):
                m.set(x, 0, z, STONE)
        for z in range(T0, T1 + 1, 2):
            m.set(x0 + 1, 1, z, MC + "spruce_log[axis=x]"); m.set(x0 + 2, 1, z, MC + "spruce_log[axis=x]"); m.set(x0 + 1, 2, z, MC + "spruce_log[axis=x]") if z % 4 == 1 else None
        for y in (1, 2, 3):
            m.set(c + 14 * s, y, T1 - 3, None)
        wall(min(x0, x1) - 0, 24, max(x0, x1), 24, 8)
        m.set(x1 - 1 if s < 0 else x0 + 1, 1, T0, MC + "blast_furnace[facing=south,lit=true]"); m.set(x1 - 2 if s < 0 else x0 + 2, 1, T0, MC + "blast_furnace[facing=south,lit=true]")
    glow(m, c - 11, 5, T0 + 3, c + 11, 9, T0 + 3, 6)
    # hot rotunda
    rz, R = 12, 11
    for x in range(c - R - 1, c + R + 2):
        for z in range(rz - R - 1, rz + R + 2):
            q = math.hypot(x - c, z - rz)
            if q > R + 0.4 or z < 0:
                continue
            a = math.degrees(math.atan2(z - rz, x - c)) % 360
            if q > R - 1.6:
                way_ = abs(x - c) <= 2 and z > rz
                for y in range(1, 17):
                    win = a % 45 < 13 and 6 <= y <= 12 and not (60 < a < 120)
                    m.set(x, y, z, None if way_ and y < 8 else PANE if win and q > R - 0.8 else None if win else
                          STONE if y == 1 else MARBLE if y in (4, 13, 16) else PORPHYRY if y in (2, 3) else GIALLO if y in (14, 15) else PLASTER)
                m.set(x, 0, z, MARBLE)
            else:
                m.set(x, 0, z, PORPHYRY if int(q) % 3 == 0 else MARBLE if int(q) % 3 == 1 else GIALLO)
                if q > R - 4.6 and not (60 < a < 120):
                    rim = q < R - 3.6 or a % 45 > 38
                    m.set(x, 1, z, PORPHYRY if rim else WATER)
                    if not rim:
                        m.set(x, 0, z, MC + "magma_block" if (x * 3 + z) % 7 == 0 else MC + "prismarine_bricks")
    for i in range(8):
        a = math.radians(i * 45 + 41)
        x, z = int(round(c + (R - 1.8) * math.cos(a))), int(round(rz + (R - 1.8) * math.sin(a)))
        o.shaft(m, x, z, 1, 15, PORPHYRY if i % 2 else GIALLO, GOLD, "blockpillar")
    from civic import round_dome
    round_dome(m, c, rz, R, 17, block=MC + "waxed_oxidized_cut_copper", inner=MARBLE)
    disc(m, c, rz, R + 0.6, 17, MARBLE, hole=R - 1.6)
    m.set(c, 1, rz, CHISEL); m.set(c, 2, rz, GOLD); m.set(c, 3, rz, STATUE.format("south"))
    glow(m, c - 6, 5, rz - 6, c + 6, 20, rz + 6, 6)
    for dx, dz in ((3, 0), (-3, 0), (0, -3), (0, 3)):
        spot(m, WET, c + dx, 1, rz + dz, "north") if False else None
    for s in (-1, 1):
        lamp(m, c + 12 * s, 1, D - 2, 4); lamp(m, c + 30 * s, 1, D - 2, 4)
        d.brazier(m, c + 4 * s, 1, rz + 5)
        plane_tree(m, c + 42 * s, D - 3, 4, 2)
    return m, (c, 1, D - 1)


# =============================================================================================== basilica nova

def basilica_nova():
    """The new basilica: a nave of three cross vaults thirty-two blocks high, on both sides three barrel vaults with gilded coffers, open to the Via
    Sacra in three arches, and in the western apse the seated colossus of the emperor."""
    W, D = 71, 51
    m = new(W, 48, D)
    c = 35
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    floor(m, 0, 0, W - 1, D - 1, 0, MARBLE, GIALLO, GRANITE, 7, PORPHYRY, c, 25)
    X0, X1, Z0, Z1 = 8, W - 6, 2, 47
    n0, n1 = 16, 33                                                       # nave, inner faces
    bays = [(X0 + 2 + 19 * i, X0 + 2 + 19 * i + 15) for i in range(3)]    # three bays of sixteen, piers of three between them
    AH, NV = 8, 21                                                        # springing of the side vaults, of the nave
    TOPA, TOPN = 18, 31

    def brick(x, y, z):
        return BRICK if (x + y * 3 + z) % 13 else MC + "granite"
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            bay = next((b for b in bays if b[0] <= x <= b[1]), None)
            aisle = z < n0 or z > n1
            if aisle:
                south = z > n1
                for y in range(1, TOPA + 1):
                    m.set(x, y, z, None)
                if bay is None:                                           # cross walls with a door
                    zz = z - (Z0 + 6 if not south else Z1 - 6)
                    for y in range(1, TOPA + 1):
                        m.set(x, y, z, None if abs(zz) <= 1 and y < 5 and X0 + 1 < x < X1 - 1 else STONE if y == 1 else PORPHYRY if y == 2 else MARBLE if y in (3, AH, TOPA) else RED if y == 4 else BRICKS if y < AH else PLASTER)
                else:
                    mid = (bay[0] + bay[1]) / 2
                    u = abs(x - mid)
                    rise = math.sqrt(max(0, 8.2 ** 2 - u * u))
                    under = AH + rise
                    for y in range(AH, TOPA + 1):
                        if y >= under:
                            cof = (int(math.degrees(math.atan2(y - AH, x - mid)) // 13) + z // 3) % 2 == 0 and z % 3 != 0
                            m.set(x, y, z, GOLD if y < under + 1 and cof and z % 3 == 1 and False else RED if y < under + 1 and cof else MARBLE if y < under + 1 else STONE)
                    end = Z0 if not south else Z1
                    if z in (end, end + (1 if not south else -1)):        # end wall: north closed with windows, south open arches
                        for y in range(1, TOPA + 1):
                            inside = y < under
                            if south:
                                if not inside:
                                    m.set(x, y, z, MARBLE if y < under + 1.2 else BRICKS if y < TOPA else MARBLE)
                            else:
                                win = inside and (u < 6.4 and (y in (4, 5, 6) or 9 <= y < under - 1) and int(u + 0.5) % 5 != 0)
                                m.set(x, y, z, (PANE if z == end else None) if win else STONE if y == 1 else PORPHYRY if y == 2 else MARBLE if y in (3, 8) else PLASTER if inside else BRICKS)
                m.set(x, TOPA + 1, z, MC + "smooth_stone")
            else:
                for y in range(1, TOPN + 2):
                    m.set(x, y, z, None)
    # walls of the nave above the side vaults, piers with giant columns
    for z in (n0 - 1, n0 - 2, n1 + 1, n1 + 2):
        for x in range(X0, X1 + 1):
            bay = next((b for b in bays if b[0] <= x <= b[1]), None)
            for y in range(TOPA + 1, TOPN + 1):
                mid = (bay[0] + bay[1]) / 2 if bay else 0
                win = bay and ((x - mid) / 6.6) ** 2 + ((y - NV) / 8.0) ** 2 <= 1 and y >= NV
                m.set(x, y, z, (PANE if z in (n0 - 2, n1 + 2) and int(abs(x - mid) + 0.5) % 4 != 2 else MARBLE if z in (n0 - 2, n1 + 2) else None) if win else MARBLE if y in (TOPA + 2, TOPN) else PLASTER if z in (n0 - 1, n1 + 1) else BRICKS)
    for x in (X0, X0 + 1, X1 - 1, X1):
        for z in range(n0 - 2, n1 + 3):
            for y in range(1, TOPN + 1):
                m.set(x, y, z, STONE if y == 1 else PORPHYRY if y == 2 else MARBLE if y in (3, 15, TOPN) else RED if y == 4 else PLASTER if x in (X0 + 1, X1 - 1) else BRICKS)
    for a, b in bays:
        groin(m, a - 1, b + 1, n0, n1, NV, 9, lambda x, y, z: RED if (x // 2 + z // 2) % 2 else PLASTER, GOLD)
    for px in (X0 + 2, X0 + 19, X0 + 38, X1 - 2):
        for z in (n0, n1):
            gx = min(max(px, X0 + 3), X1 - 3)
            giant(m, gx, z + (1 if z == n0 else -1), 1, NV - 3, PILLAR, MARBLE)
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    zz = z + (1 if z == n0 else -1) + dz
                    for y in range(NV - 2, NV + 1):
                        m.set(gx + dx, y, zz, MARBLE if y != NV - 1 else PORPHYRY)
    for a, b in bays[:-1]:
        for x in range(b + 1, b + 4):
            for z in range(n0, n1 + 1):
                for y in range(NV + 8, NV + 11):
                    if m.get(x, y, z) == AIR:
                        m.set(x, NV + 9, z, GOLD if x == b + 2 else MARBLE)
    # apse with the colossus
    az = (n0 + n1) // 2
    for x in range(0, X0 + 2):
        for z in range(az - 9, az + 11):
            q = math.hypot(x - X0 - 1, z - az - 0.5)
            if q > 8.5:
                continue
            for y in range(1, 25):
                dome = math.sqrt(q * q + max(0, y - 15) ** 2)
                if q > 7.4 and y <= 15 or y > 15 and 7.4 < dome <= 8.5:
                    m.set(x, y, z, STONE if y == 1 else PORPHYRY if y == 2 else RED if y == 4 else MARBLE if y in (3, 15) else GOLD if y > 15 and (z + y) % 3 == 0 else PLASTER)
                elif dome <= 7.4 or y <= 15 and q <= 7.4:
                    m.set(x, y, z, None)
            m.set(x, 0, z, PORPHYRY)
    t = new(17, 24, 17); seated(t, 8, 3, 7, 1.35, QUARTZ, GOLD, PORPHYRY, True, False, False)
    t.fill(3, 0, 2, 13, 2, 12, PORPHYRY); t.walls(3, 0, 2, 13, 0, 12, MARBLE); t.walls(3, 2, 2, 13, 2, 12, MARBLE)
    for (px, py, pz), st in t.blocks.items():                             # turned to look east along the nave
        for p, r in (("facing=north", "facing=@w"), ("facing=south", "facing=@e"), ("facing=east", "facing=@n"), ("facing=west", "facing=@s")):
            st = st.replace(p, r)
        st = st.replace("@w", "west").replace("@e", "east").replace("@n", "north").replace("@s", "south")
        m.set(pz + 1, 1 + py, az + 8 - px + 0, st)
    # eastern doors
    for z in range(az - 2, az + 4):
        for x in (X1 - 1, X1):
            for y in range(1, 9):
                m.set(x, y, z, None)
            m.set(x, 9, z, GOLD)
    for z in (az - 3, az + 4):
        for y in range(1, 9):
            m.set(X1, y, z, GOLD if y in (1, 8) else PORPHYRY)
    # roofs
    o.gable(m, X0, n0 - 2, X1, n1 + 2, TOPN + 1, axis="x", overhang=1, fill=MARBLE, marble=True, clay=GOLD)
    d.cornice(m, X0, n0 - 2, X1, n1 + 2, TOPN)
    for a, b in bays:
        for zr in ((Z0, n0 - 3), (n1 + 3, Z1)):
            o.gable(m, a - 1, zr[0], b + 1, zr[1], TOPA + 2, axis="z", overhang=0, over_ends=0, fill=MARBLE, marble=True)
    for z in (Z1,):
        d.cornice(m, X0, Z0, X1, Z1, TOPA)
        for x in range(X0, X1 + 1):
            put(m, x, TOPA + 1, Z1 + 1, None)
    for x in (X0, X0 + 1, X0 + 18, X0 + 19, X0 + 20, X0 + 37, X0 + 38, X0 + 39, X1 - 1, X1):
        m.set(x, TOPA + 2, Z1, MARBLE)
    for x in (X0 + 1, X0 + 19, X0 + 38, X1 - 1):
        m.set(x, TOPA + 3, Z1, GOLD); m.set(x, TOPA + 4, Z1, STATUE.format("south"))
        for zc, f in ((Z1 + 1, "south"),):
            o.shaft(m, x, zc, 1, AH + 1, PORPHYRY, GOLD, "blockpillar"); m.set(x, AH + 2, zc, MARBLE); o.shaft(m, x, zc, AH + 3, TOPA - 1, GIALLO, GOLD, "blockpillar")
    # inside: lamps, statues, clerks' tables, benches
    for a, b in bays:
        glow(m, a + 3, 6, Z0 + 4, b - 3, 12, n0 - 4, 6); glow(m, a + 3, 6, n1 + 4, b - 3, 12, Z1 - 4, 6)
    glow(m, X0 + 5, 6, n0 + 3, X1 - 4, NV + 4, n1 - 3, 7); glow(m, 4, 8, az, 7, 14, az + 1, 6)
    for a, b in bays:
        mid = (a + b) // 2
        for z in (az - 5, az + 6):
            chandelier(m, mid, NV + 9, z, 12, 2) if m.get(mid, NV + 9, z) != AIR else chandelier(m, mid, NV + 8, z, 11, 2)
        for z, f in ((Z0 + 3, "south"),):
            m.fill(mid - 1, 1, z, mid + 1, 2, z, PORPHYRY); m.set(mid, 3, z, GOLD); standing(m, mid, 4, z, 0.7, QUARTZ, MARBLE, 1, -1)
        for s in (-1, 1):
            d.brazier(m, mid + 5 * s, 1, Z0 + 4); m.set(mid + 5 * s, 1, Z1 - 6, CHISEL); m.set(mid + 5 * s, 2, Z1 - 6, STATUE.format("south"))
            bench(m, [(mid + 3 * s, Z0 + 8), (mid + 4 * s, Z0 + 8)], "north")
        spot(m, TALK, mid - 2, 1, az + 2, "east"); spot(m, TALK, mid, 1, az + 2, "west"); spot(m, VIEW, mid + 2, 1, Z1 - 3, "south")
    for x in range(X0 + 4, X1 - 2, 10):
        lamp(m, x, 1, D - 1, 4)
    return m, (c, 1, D - 1)


# =============================================================================================== Venus and Roma

def aedes_veneris_et_romae():
    """The largest temple of the city: ten columns across, two cellae back to back under one gilded roof, in each an apse with a goddess on her throne."""
    W, D = 47, 51
    m = new(W, 46, D)
    c = 23
    floor(m, 0, 0, W - 1, D - 1, 0, TRAVERTINE, MARBLE, GRANITE, 7, SERPENTINE, c, D - 4)
    x0, x1, f, H, a0, a1, apex = temple(m, c, 6, 44, 0, 11, 4, 12, (12, 38), 2, GRANITE, MARBLE, False, 1, clay=GOLD, ground=MC + "blue_terracotta", back=True, stairs_w=16, wall=BRICKS)
    for x in range(c - 16, c + 17):                                       # steps on the north side too
        for i in range(4):
            z = 5 - i
            m.set(x, 1, z, MARBLE if i < 2 else None); m.set(x, 2, z, slab("smooth_quartz") if i == 0 else None) if i < 2 else None
        m.set(x, 1, 5, MARBLE); m.set(x, 2, 5, slab("smooth_quartz")); m.set(x, 1, 4, MARBLE); m.set(x, 2, 4, None); m.set(x, 1, 3, slab("smooth_quartz")); m.set(x, 1, 2, None)
    xs = [c - 20 + 4 * i for i in range(11)]
    for x in xs:                                                          # second front in the north
        o.shaft(m, x, 7, f + 1, H, GRANITE, GOLD, "blockpillar")
    mid = 25
    for side, z0, z1, door_z, fc, gz in ((1, mid + 1, 37, 38, "south", mid + 4), (-1, 13, mid - 1, 12, "north", mid - 4)):
        for x in range(a0 + 1, a1):
            for z in range(z0, z1 + 1):
                m.set(x, f, z, PORPHYRY if (x + z) % 4 == 0 else GIALLO if (x - z) % 4 == 0 else MARBLE)
                put(m, x, H, z, o.panel("coffer", "north", "top", False, GOLD if (x - c) % 3 == 0 else QUARTZ))
        doorway(m, c, f + 1, door_z, 2, 8)
        if side < 0:
            m.set(c, f + 10, 13, AIR); 
        for z in range(z0 + 2, z1, 3):
            for s in (-1, 1):
                wx = a0 + 1 if s < 0 else a1 - 1
                o.shaft(m, wx, z, f + 1, H - 1, PORPHYRY if side > 0 else SERPENTINE, GOLD, "blockpillar")
                if z + 1 < z1:
                    m.set(wx, f + 1, z + 1, CHISEL); m.set(wx, f + 2, z + 1, STATUE.format("east" if s < 0 else "west"))
        t = new(17, 20, 17); seated(t, 8, 1, 6, 0.85, QUARTZ if side > 0 else GOLD, MC + "light_blue_terracotta" if side > 0 else PORPHYRY, PORPHYRY, True, False, False)
        t.fill(4, 0, 2, 12, 0, 10, PORPHYRY)
        for (px, py, pz), st in t.blocks.items():
            if side > 0:
                m.set(c - 8 + px, f + 1 + py, mid + 1 - 2 + pz, st)
            else:
                st = st.replace("facing=north", "facing=@").replace("facing=south", "facing=north").replace("facing=@", "facing=south")
                m.set(c + 8 - px, f + 1 + py, mid - 1 + 2 - pz, st)
        glow(m, a0 + 4, f + 4, z0 + 2, a1 - 4, H - 2, z1 - 2, 6)
        for s in (-1, 1):
            d.brazier(m, c + 5 * s, f + 1, gz + 4 * side); chandelier(m, c + 7 * s, H, gz + 5 * side, 3)
        m.set(c, f + 1, gz + 7 * side, CHISEL); m.set(c, f + 2, gz + 7 * side, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for y in range(f + 1, H + 1):                                         # wall between the two
        for x in range(a0, a1 + 1):
            m.set(x, y, mid, MARBLE if y in (f + 1, H) else GOLD if (x + y) % 5 == 0 else RED)
    for q in range(f + 1, H + 1):
        for z in (12, 38):
            for x in (a0, a1):
                m.set(x, q, z, PILLAR)
    m.fill(c - 3, apex, 41, c + 3, apex, 44, MARBLE); quadriga(m, c, apex + 1, 41, 1, GOLD)
    for s in (-1, 1):
        lamp(m, c + 20 * s, 1, D - 1, 4)
    return m, (c, 1, D - 1)


# =============================================================================================== cattle market

def forum_boarium():
    """The old cattle market by the river: round temple of Hercules, small temple of Portunus, fountain of the tritons, pens and a bronze bull."""
    W, D = 47, 41
    m = new(W, 30, D)
    c = 23
    for x in range(W):
        for z in range(D):
            e = min(x, W - 1 - x, z, D - 1 - z)
            m.set(x, 0, z, STONE if e == 0 else [MC + "cobblestone", TRAVERTINE, MC + "andesite", GRANITE, TRAVERTINE][(x * 3 + z * 7) % 5])
    hx, hz = 11, 11                                                       # Hercules
    disc(m, hx, hz, 9.4, 1, slab("smooth_quartz")); disc(m, hx, hz, 8.4, 1, MARBLE); disc(m, hx, hz, 7.6, 2, slab("smooth_quartz")); disc(m, hx, hz, 7.2, 2, MARBLE)
    for i in range(20):
        a = math.radians(i * 18 + 9)
        o.shaft(m, int(round(hx + 7 * math.cos(a))), int(round(hz + 7 * math.sin(a))), 3, 10, QUARTZ, GOLD, "blockpillar")
    for x in range(hx - 5, hx + 6):
        for z in range(hz - 5, hz + 6):
            q = math.hypot(x - hx, z - hz)
            if 3.9 < q <= 5.0:
                for y in range(3, 11):
                    m.set(x, y, z, None if abs(x - hx) < 2 and z > hz and y < 8 else MARBLE if y in (3, 10) else PANE if y in (6, 7) and (abs(x - hx) == 0 or abs(z - hz) == 0) else BRICKS)
            elif q <= 3.9:
                m.set(x, 2, z, PORPHYRY if (x + z) % 2 else DIORITE)
    disc(m, hx, hz, 8, 11, MARBLE); 
    cells = {}
    for x in range(hx - 9, hx + 10):
        for z in range(hz - 9, hz + 10):
            q = math.hypot(x - hx, z - hz)
            if q <= 8.7:
                y = 12 + int((8.7 - q) * 0.62)
                m.set(x, y, z, MC + "terracotta" if (int(math.degrees(math.atan2(z - hz, x - hx)) // 12)) % 2 else MC + "orange_terracotta")
                put(m, x, y - 1, z, STONE) if q < 8 else None
    m.set(hx, 18, hz, GOLD); m.set(hx, 19, hz, o.post("up", "pinched", GOLD))
    m.set(hx, 3, hz - 2, CHISEL); m.set(hx, 4, hz - 2, GOLD); m.set(hx, 5, hz - 2, STATUE.format("south")); m.set(hx, 9, hz, d.lantern()); m.set(hx, 10, hz, MARBLE)
    # Portunus: a small temple of its own
    t = new(17, 26, 25)
    temple(t, 8, 1, 17, 0, 4, 4, 8, (2, 11), 2, QUARTZ, QUARTZ, False, 1, ground=MC + "blue_terracotta", stairs_w=4, gilt=False)
    doorway(t, 8, 3, 11, 1, 5, QUARTZ)
    for x in range(5, 12):
        for z in range(3, 11):
            t.set(x, 2, z, SERPENTINE if (x + z) % 2 else MARBLE)
    t.set(8, 3, 4, CHISEL); t.set(8, 4, 4, GOLD); t.set(8, 5, 4, STATUE.format("south")); t.set(8, 9, 7, d.lantern()); d.brazier(t, 6, 3, 5); d.brazier(t, 10, 3, 5)
    for (px, py, pz), st in t.blocks.items():
        m.set(29 + px, py, 1 + pz, st) if py > 0 or st else None
    # triton fountain
    fx, fz = c, 30
    disc(m, fx, fz, 4.4, 0, MARBLE)
    for x in range(fx - 5, fx + 6):
        for z in range(fz - 5, fz + 6):
            q = math.hypot(x - fx, z - fz)
            if q <= 4.3:
                m.set(x, 1, z, MARBLE if q > 3.3 else WATER)
    m.fill(fx - 1, 1, fz - 1, fx + 1, 1, fz + 1, TUFF); m.set(fx, 2, fz, TUFF2); m.set(fx, 3, fz, GOLD); m.set(fx, 4, fz, STATUE.format("south"))
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m.set(fx + dx, 2, fz + dz, stairs("quartz", {(1, 0): "west", (-1, 0): "east", (0, 1): "north", (0, -1): "south"}[(dx, dz)]))
        spot(m, WET, fx + 5 * dx, 1, fz + 5 * dz, toward(fx + 5 * dx, fz + 5 * dz, fx, fz))
    # bull of bronze
    m.fill(c - 1, 1, 16, c + 1, 2, 22, MARBLE); m.walls(c - 1, 1, 16, c + 1, 1, 22, PORPHYRY)
    capsule(m, (c, 5.4, 17.6), (c, 5.6, 20.6), 1.35, 1.6, BRONZE); capsule(m, (c, 6.0, 20.8), (c, 5.8, 22.6), 1.1, 0.8, BRONZE)
    for z in (17, 21):
        for s in (-1, 1):
            m.set(c + s, 3, z, BRONZE); m.set(c + s, 4, z, BRONZE)
    for s in (-1, 1):
        m.set(c + 2 * s, 7, 22, QUARTZ); m.set(c + s, 7, 22, BRONZE)
    # pens and stalls
    for a0_, a1_ in ((3, 11), (35, 43)):
        for x in range(a0_, a1_ + 1):
            for z in range(28, 35):
                m.set(x, 0, z, MC + "coarse_dirt" if (x + z) % 3 else MC + "dirt")
                edge = x in (a0_, a1_) or z in (28, 34)
                if edge:
                    m.set(x, 1, z, d.fence("spruce", east=x < a1_ and z in (28, 34), west=x > a0_ and z in (28, 34), north=z > 28 and x in (a0_, a1_), south=z < 34 and x in (a0_, a1_)))
        gx = (a0_ + a1_) // 2
        m.set(gx, 1, 34, MC + "spruce_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
        m.set(a0_ + 1, 1, 29, MC + "hay_block[axis=y]"); m.set(a0_ + 2, 1, 29, MC + "hay_block[axis=x]"); m.set(a1_ - 1, 1, 29, MC + "water_cauldron[level=3]")
    for i, x in enumerate((15, 31)):
        for dx in (0, 1, 2):
            m.set(x + dx - 1, 1, 37, [BARREL, SACK, JAR, POT][(i + dx) % 4]); m.set(x + dx - 1, 4, 37, MC + ("red_wool" if dx % 2 else "white_wool")); m.set(x + dx - 1, 4, 36, MC + ("red_wool" if dx % 2 else "white_wool"))
        for dx in (-1, 1):
            m.set(x + dx, 1, 36, d.fence("spruce")); m.set(x + dx, 2, 36, d.fence("spruce")); m.set(x + dx, 3, 36, d.fence("spruce"))
            m.set(x + dx, 2, 37, d.fence("spruce")); m.set(x + dx, 3, 37, d.fence("spruce"))
        spot(m, SELL, x, 1, 36, "south"); spot(m, BUY, x, 1, 39, "north")
    for x in (2, W - 3):
        lamp(m, x, 1, D - 2, 3)
    plane_tree(m, c - 9, 24, 5, 3); plane_tree(m, c + 9, 27, 5, 3)
    return m, (c, 1, D - 1)


# =============================================================================================== mausoleum

def mausoleum_augusti():
    """Tomb of the first emperor: two drums of travertine with cypresses on their terraces, his bronze statue on top, two obelisks before the door,
    inside a ring corridor and the chamber with the urns."""
    W, D = 55, 61
    m = new(W, 46, D)
    c, cz, R1, R2 = 27, 27, 25.4, 14.4
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    H1, H2 = 9, 20
    for x in range(W):
        for z in range(D):
            q = math.hypot(x - c, z - cz)
            a = math.degrees(math.atan2(z - cz, x - c)) % 360
            if q <= R1 + 1.4 and q > R1 + 0.4:
                m.set(x, 0, z, TRAVERTINE)
            if q > R1 + 0.4:
                continue
            m.set(x, 0, z, STONE)
            door_ = abs(x - c) <= 1 and z > cz
            for y in range(1, H1 + 1):
                if q > R1 - 0.8:
                    s = MARBLE if y in (1, H1) else VELLUM if y == 2 else QUARTZ if a % 15 < 2.4 else TRAVERTINE
                    niche = 4 < (a % 15) < 10.5 and 3 <= y <= 6
                    if niche:
                        s = RED
                elif 17.0 < q <= 20.0 and y <= 5:
                    s = None
                elif q <= 5.4 and y <= 7:
                    s = None
                else:
                    s = TUFF if (x + y + z) % 5 else TUFF2
                if door_ and y <= 5 and q > 5:
                    s = None
                m.set(x, y, z, s)
            if 17.0 < q <= 20.0 or q <= 5.4 or door_:
                m.set(x, 0, z, PORPHYRY if (x + z) % 4 == 0 else MARBLE if (x + z) % 2 else DIORITE)
                if q > 5.4 and m.get(x, 6, z) != AIR:
                    m.set(x, 6, z, MARBLE)
            if q <= R1 - 0.8 and q > R2 + 0.4:
                m.set(x, H1, z, GRASS)
            if q <= R2 + 0.4:
                for y in range(H1, H2 + 1):
                    m.set(x, y, z, (MARBLE if y in (H1 + 1, H2) else GOLD if y == H2 - 1 and int(a) % 9 < 4 else QUARTZ if a % 22.5 < 4 else PLASTER if y < H2 - 1 else MARBLE) if q > R2 - 0.8 else TUFF)
                if q <= R2 - 0.8:
                    m.set(x, H2, z, GRASS)
    for x in range(W):
        for z in range(D):
            q = math.hypot(x - c, z - cz)
            if R1 + 0.4 < q <= R1 + 1.4:
                put(m, x, H1, z, slab("smooth_quartz", "top"))
            if R1 - 0.8 < q <= R1 + 0.4:
                put(m, x, H1 + 1, z, slab("smooth_quartz"))
            if R2 + 0.4 < q <= R2 + 1.4:
                put(m, x, H2, z, slab("smooth_quartz", "top"))
            if R2 - 0.8 < q <= R2 + 0.4:
                put(m, x, H2 + 1, z, slab("smooth_quartz"))
    def cyp(x, y, z, h):
        t = new(5, 14, 5); cypress(t, 2, 2, h)
        for (px, py, pz), st in t.blocks.items():
            if py:
                put(m, x - 2 + px, y + py, z - 2 + pz, st)
    for r, y, n, h in ((21, H1, 24, 8), (17.6, H1, 16, 6), (10.5, H2, 12, 8)):
        for i in range(n):
            a = 2 * math.pi * (i + 0.5) / n
            cyp(int(round(c + r * math.cos(a))), y, int(round(cz + r * math.sin(a))), h)
    disc(m, c, cz, 6, H2 + 1, MARBLE); disc(m, c, cz, 5, H2 + 2, QUARTZ); 
    for y in range(H2 + 3, H2 + 9):
        disc(m, c, cz, 4, y, lambda x, y, z: MARBLE if y in (H2 + 3, H2 + 8) else PILLAR)
    disc(m, c, cz, 4.6, H2 + 9, MARBLE); disc(m, c, cz, 3, H2 + 10, GOLD); standing(m, c, H2 + 11, cz, 1.35, GOLD, BRONZE2, 1, -1, spear=True)
    # chamber: urns in niches, eternal lamp; corridor lit
    for i in range(8):
        a = 2 * math.pi * i / 8 + 0.39
        x, z = int(round(c + 5 * math.cos(a))), int(round(cz + 5 * math.sin(a)))
        if abs(x - c) > 1:
            m.set(x, 1, z, CHISEL); m.set(x, 2, z, URN); m.set(x, 3, z, None)
        for r in (18.5,):
            xx, zz = int(round(c + r * math.cos(a))), int(round(cz + r * math.sin(a)))
            m.set(xx, 5, zz, d.lantern())
    m.fill(c - 1, 1, cz - 3, c + 1, 1, cz - 2, PORPHYRY); m.set(c, 2, cz - 3, GOLD); m.set(c, 3, cz - 3, STATUE.format("south")); m.set(c, 7, cz, d.lantern()); m.set(c, 8, cz, MARBLE); d.brazier(m, c - 2, 1, cz - 1); d.brazier(m, c + 2, 1, cz - 1)
    glow(m, c, 5, cz + 7, c, 5, cz + 24, 5, 12)
    # front: door, obelisks, walk between hedges
    for z in range(int(cz + R1) - 1, D):
        for x in range(c - 6, c + 7):
            m.set(x, 0, z, TRAVERTINE if abs(x - c) > 2 else MARBLE if (x + z) % 2 else DIORITE) if math.hypot(x - c, z - cz) > R1 else None
    for s in (-1, 1):
        zf = int(cz + R1) + 0
        for y in range(1, 7):
            m.set(c + 2 * s, y, zf + 1, PILLAR if y < 6 else GOLD)
        ox, oz = c + 9 * s, D - 6
        m.fill(ox - 1, 1, oz - 1, ox + 1, 2, oz + 1, MARBLE)
        for y in range(3, 17):
            m.set(ox, y, oz, PORPHYRY)
        m.set(ox, 17, oz, GOLD); m.set(ox, 18, oz, o.post("up", "pinched", GOLD))
        lamp(m, c + 5 * s, 1, D - 1, 3)
        for z in range(D - 5, D - 1, 2):
            bench(m, [(c + 6 * s, z)], "west" if s > 0 else "east") if z == D - 3 else None
        for (x, z) in ((c + 24 * s, D - 4), (c + 24 * s, 3), (c + 18 * s, D - 4)):
            plane_tree(m, x, z, 5, 2)
    m.fill(c - 2, 7, int(cz + R1) + 1, c + 2, 7, int(cz + R1) + 1, MARBLE)
    return m, (c, 1, D - 1)


# =============================================================================================== arches over the street

def arcus_viae(kind="titus"):
    """Arch over a main street (which is seven wide and runs along z): passage of five, piers in the kerb, gilded letters, chariot or trophies on top."""
    W, D = 13, 7
    m = new(W, 32, D)
    c, H = 6, 13
    shaft = {"titus": PORPHYRY, "severus": GIALLO, "constantinus": SERPENTINE}[kind]
    for x in range(1, W - 1):
        for z in range(1, D - 1):
            for y in range(1, H + 6):
                m.set(x, y, z, MARBLE if y in (1, 2, H, H + 5) else BRICKS)
    for x in range(c - 2, c + 3):
        for z in range(1, D - 1):
            top = 9 if abs(x - c) < 2 else 8
            for y in range(1, top + 1):
                m.set(x, y, z, None)
            m.set(x, top + 1, z, GOLD if (x + z) % 2 else MARBLE)
        m.set(x, 0, 1, None)
    for s in (-1, 1):
        for z in range(1, D - 1):
            m.set(c + 2 * s, 9, z, stairs("quartz", "east" if s > 0 else "west", "top"))
        for z, f in ((0, "north"), (D - 1, "south")):
            for x in (c + 3 * s, c + 5 * s):
                o.shaft(m, x, z, 1, H - 1, shaft, GOLD, "blockpillar"); m.set(x, H, z, MARBLE); m.set(x, H + 1, z, STATUE.format(f))
            m.set(c + 4 * s, 4, z, o.panel("boss", f, mat=GOLD)); m.set(c + 4 * s, 7, z, o.panel("roundel", f, mat=QUARTZ)); m.set(c + 4 * s, 10, z, o.panel("roundel", f, mat=GOLD))
        for z in (2, 4):
            m.set(c + 3 * s, 4, z, CHISEL); m.set(c + 3 * s, 5, z, RED)
    for z, f in ((0, "north"), (D - 1, "south")):
        for x in range(1, W - 1):
            put(m, x, H, z, stairs("quartz", d.OPP[f], "top")); put(m, x, H + 5, z, stairs("quartz", d.OPP[f], "top"))
        for x in range(c - 3, c + 4):
            m.set(x, H + 2, 1 if z == 0 else D - 2, RED); m.set(x, H + 3, 1 if z == 0 else D - 2, RED)
            put(m, x, H + 3, z, o.panel("slot" if x % 2 else "vertical_bars", f, mat=GOLD)); put(m, x, H + 2, z, o.panel("vertical_bars" if x % 2 else "roundel", f, mat=GOLD))
        m.set(c, 10, z, o.panel("boss", f, mat=GOLD))
    for z in range(1, D - 1):
        m.set(0, H, z, stairs("quartz", "east", "top")); m.set(W - 1, H, z, stairs("quartz", "west", "top")); m.set(0, H + 5, z, stairs("quartz", "east", "top")); m.set(W - 1, H + 5, z, stairs("quartz", "west", "top"))
    m.fill(1, H + 6, 1, W - 2, H + 6, D - 2, slab("smooth_quartz")); m.fill(c - 4, H + 6, 1, c + 4, H + 6, D - 2, MARBLE)
    if kind == "constantinus":
        for x in (2, c, W - 3):
            m.set(x, H + 6, 3, MARBLE); m.set(x, H + 7, 3, GOLD); m.set(x, H + 8, 3, STATUE.format("south"))
        standing(m, c, H + 7, 3, 0.7, GOLD, GOLD, 1, -1, spear=True)
    else:
        t = new(9, 8, 10); quadriga(t, 4, 0, 4, 1, GOLD)
        for (px, py, pz), st in t.blocks.items():
            if 0 <= pz - 1 < D:
                m.set(c - 4 + px, H + 7 + py, pz - 1, st)
    m.set(c, 9, 3, d.lantern())
    return m, (c, 1, D - 1)


def arcus_titi():
    return arcus_viae("titus")


def arcus_severi():
    return arcus_viae("severus")


def arcus_constantini():
    return arcus_viae("constantinus")
