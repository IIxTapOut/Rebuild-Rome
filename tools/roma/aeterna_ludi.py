"""Games of Rome: the Flavian amphitheatre with the bronze sun god before it, the Circus Maximus, the great school of gladiators. See aeterna.py."""
from aeterna import *

SAND, COARSE = MC + "sand", MC + "coarse_dirt"
WHITE, SCARLET = MC + "white_wool", MC + "red_wool"
BARS = MC + "iron_bars[east=true,north=true,south=true,waterlogged=false,west=true]"


def outward(dx, dz, sx=1.0, sz=1.0):
    """Cardinal direction nearest to the normal of an ellipse."""
    u, v = dx * sx, dz * sz
    return ("east" if u > 0 else "west") if abs(u) >= abs(v) else ("south" if v > 0 else "north")


# =============================================================================================== colosseum

def colosseum():
    """Four storeys on an ellipse of 101 by 85: three rows of 56 arches with half columns, statues in the upper ones, attic with masts and sails.
    Inside sand, the marble podium with the box of the consuls, two tiers of stairs, walkways and a covered gallery on top. Eight stairways lead up
    from the ring corridor, eight passages from the upper corridor; the gates of the fighters lie at both ends."""
    A, B, K = 50.4, 42.4, 28
    W, D = 103, 97
    cx, cz = 51, 43
    m = new(W, 46, D)
    # arc length along the outer line, so that all bays are equally wide
    N, STEP = 56, 4000
    tab, s, last = [0.0], 0.0, (A, 0.0)
    for i in range(1, STEP + 1):
        a = 2 * math.pi * i / STEP
        p = (A * math.cos(a), B * math.sin(a))
        s += math.hypot(p[0] - last[0], p[1] - last[1]); tab.append(s); last = p
    L = s / N

    def depth(dx, dz):
        """0 on the outer line, K at the edge of the arena; negative outside, more than K on the sand."""
        lo, hi = -4.0, K + 14.0
        if (dx / (A - hi)) ** 2 + (dz / max(0.3, B - hi)) ** 2 <= 1:
            return hi
        for _ in range(18):
            k = (lo + hi) / 2
            if (dx / (A - k)) ** 2 + (dz / (B - k)) ** 2 <= 1:
                lo = k
            else:
                hi = k
        return lo

    def h(k):
        """Height one stands on in the seats, k = whole depth."""
        if k >= 27: return 4
        if k >= 20: return 4 + 26 - k + 0
        if k >= 18: return 10
        if k >= 12: return 12 + 17 - k
        if k >= 10: return 17
        return 20

    floor(m, 0, 0, W - 1, D - 1, 0, TRAVERTINE, VELLUM, GRANITE, 8, PORPHYRY, cx, D - 5)
    aisles = [22.5 * i for i in range(16) if i % 4]
    vomit = [11.25 + 45 * i for i in range(8)]
    upper = [33.75 + 45 * i for i in range(8)]
    for x in range(W):
        for z in range(D):
            dx, dz = x - cx, z - cz
            kk = depth(dx, dz)
            if kk < -1.5:
                continue
            phi = math.atan2(dz / B, dx / A)
            deg = math.degrees(phi) % 360
            t = tab[int((phi % (2 * math.pi)) / (2 * math.pi) * STEP)]
            u = (t + L / 2) % L - L / 2                                   # 0 = middle of an arch (bays centred on the axes)
            bay = int((t + L / 2) // L) % N
            f = outward(dx, dz, 1 / A, 1 / B)
            lat = lambda a0: math.radians((deg - a0 + 180) % 360 - 180) * math.sqrt(((A - kk) * math.sin(phi)) ** 2 + ((B - kk) * math.cos(phi)) ** 2)
            k = int(math.floor(kk))
            gate_x = abs(dz) <= 2 and k < K                               # way of the fighters
            gate_z = abs(dx) <= 2 and k < K and dz > 0                    # way of the visitors to the sand, in the front
            if kk < 0:                                                    # engaged columns, cornices
                m.set(x, 0, z, MARBLE)
                pier = abs(abs(u) - L / 2) < 0.62
                for st in range(3):
                    y0 = 1 + 8 * st
                    if pier and kk > -1.02:
                        o.shaft(m, x, z, y0, y0 + 6, VELLUM, [QUARTZ, QUARTZ, GOLD][st], "blockpillar")
                    if kk > -1.02:
                        m.set(x, y0 + 7, z, stairs("smooth_sandstone", d.OPP[f], "top"))
                if kk > -1.02:
                    if pier:
                        for y in range(25, 33):
                            m.set(x, y, z, o.panel("full", f, "top", True, VELLUM)) if False else None
                    m.set(x, 33, z, stairs("smooth_sandstone", d.OPP[f], "top"))
                    if abs(u) < 0.6 or abs(abs(u) - L / 2) < 0.5:
                        m.set(x, 30, z, stairs("smooth_sandstone", d.OPP[f], "top"))        # corbels of the masts
                continue
            if k >= K:                                                    # arena
                q = max(abs(dx), abs(dz) * 1.4)
                m.set(x, 0, z, SAND if (x * 13 + z * 7) % 9 else COARSE)
                continue
            m.set(x, 0, z, STONE)
            if k < 2:                                                     # facade, two blocks thick
                for y in range(1, 34):
                    m.set(x, y, z, MARBLE if y in (8, 16, 24, 33) and k == 0 else VELLUM if y % 8 == 1 and y < 25 else TRAVERTINE)
                for st in range(3):
                    y0, top = 1 + 8 * st, 6 if abs(u) < 0.75 else 5
                    if abs(u) < 1.55:
                        for y in range(y0, y0 + top):
                            m.set(x, y, z, None if st != 1 or k == 0 else BRICKS)
                        if abs(u) >= 0.75 and k == 0:
                            pass
                        if st == 1 and k == 0:
                            m.set(x, y0, z, MARBLE)
                            if abs(u) < 0.5:
                                m.set(x, y0 + 1, z, CHISEL); m.set(x, y0 + 2, z, STATUE.format(f))
                        if st == 2 and k == 0:
                            m.set(x, y0, z, slab("smooth_quartz")) if abs(u) > 0.5 else (m.set(x, y0, z, CHISEL), m.set(x, y0 + 1, z, STATUE.format(f)))
                if 26 <= 28 and abs(u) < 0.6 and bay % 2 == 0:
                    m.set(x, 28, z, PANE); m.set(x, 29, z, PANE)
                elif abs(u) < 1.1 and bay % 2 and k == 0:
                    m.set(x, 28, z, GOLD if abs(u) < 0.6 else BRONZE); m.set(x, 29, z, BRONZE)      # gilded shields
                if abs(abs(u) - L / 2) < 0.62 and k == 0:
                    for y in range(25, 33):
                        m.set(x, y, z, PILLAR if y < 32 else CHISEL)
                m.set(x, 34, z, slab("smooth_sandstone"))
                if k == 0 and (abs(u) < 0.5):
                    for y in range(34, 39):
                        m.set(x, y, z, d.fence("spruce"))
                    m.set(x, 39, z, GOLD)
            elif k < 5:                                                   # ring corridor below, upper corridor at 16
                pave = DIORITE if int(t) % 4 < 2 else PORPHYRY if k == 3 else MARBLE
                m.set(x, 0, z, pave)
                m.set(x, 7, z, MARBLE); m.set(x, 8, z, STONE)
                for y in range(9, 16):
                    m.set(x, y, z, BRICK if k in (2, 4) else MC + "stone")
                m.set(x, 16, z, pave); m.set(x, 24, z, MARBLE if k != 3 else VELLUM)
                m.set(x, 25, z, slab("smooth_stone"))
                for y in list(range(1, 7)) + list(range(17, 24)):
                    m.set(x, y, z, None)
                if k == 3 and abs(abs(u) - L / 2) < 0.6:
                    m.set(x, 6, z, d.lantern()); m.set(x, 23, z, d.lantern())
            elif k < 6:                                                   # inner wall of the corridors
                for y in range(1, 27):
                    m.set(x, y, z, MARBLE if y in (7, 16, 24, 26) else RED if y in (2, 18) else GIALLO if y in (6, 23) else PLASTER if y not in (1, 17) else STONE)
            else:                                                         # seats
                top = h(k)
                wall2, wall3 = k == 17, k in (9,)
                for y in range(1, top):
                    m.set(x, y, z, MC + "stone" if 0 < y < top - 1 else STONE)
                aisle = min(abs(lat(a0)) for a0 in aisles) < 1.0
                if k == 27:
                    for y in range(1, 5):
                        m.set(x, y, z, PORPHYRY if y == 2 else MARBLE)
                    m.set(x, 5, z, GOLD if int(t) % 7 == 0 else BARS)
                elif k >= 20:
                    y = top
                    if k == 26:
                        m.set(x, y, z, MARBLE); m.set(x, y - 1, z, STONE)
                        if int(t * 0.7) % 2 == 0 and not aisle:
                            m.set(x, y + 1, z, stairs("quartz", f))
                    else:
                        m.set(x, y, z, stairs("polished_andesite" if aisle else "smooth_quartz", f))
                elif k >= 18:
                    m.set(x, top, z, MC + "smooth_stone")
                    if aisle and k == 18:
                        m.set(x, 11, z, stairs("polished_andesite", f))
                elif k >= 12:
                    if k == 17 and not aisle:
                        m.set(x, 11, z, MARBLE); m.set(x, 12, z, MARBLE); m.set(x, 13, z, slab("smooth_quartz")) if False else None
                    elif k == 17:
                        m.set(x, 11, z, STONE); m.set(x, 12, z, stairs("polished_andesite", f))
                    else:
                        m.set(x, top, z, stairs("polished_andesite" if aisle else "smooth_sandstone", f))
                elif k >= 10:
                    m.set(x, top, z, MC + "smooth_stone")
                    if aisle:
                        m.set(x, 18 if k == 11 else 19, z, stairs("polished_andesite", f)); m.set(x, 18, z, STONE) if k == 10 else None
                else:                                                     # gallery with wooden benches behind columns
                    m.set(x, 20, z, MC + "spruce_planks" if k < 9 else MARBLE if not aisle else stairs("polished_andesite", f))
                    m.set(x, 26, z, MARBLE if k == 9 else WOOD); m.set(x, 27, z, slab("smooth_stone") if k < 9 else MARBLE)
                    if k == 9:
                        for y in (18, 19):
                            m.set(x, y, z, MARBLE if not aisle else STONE)
                        if int(t * (A - 9.5) / A) % 4 == 0 and not aisle:
                            o.shaft(m, x, z, 21, 25, PORPHYRY if bay % 2 else QUARTZ, GOLD, "blockpillar")
                        elif not aisle:
                            m.set(x, 21, z, o.post("up", "turned"))
                    elif k in (7, 6):
                        m.set(x, 21, z, MC + f"spruce_stairs[facing={f},half=bottom,shape=straight,waterlogged=false]") if min(abs(lat(a0)) for a0 in upper) > 2.2 else None
                    if k == 8 and int(t) % 9 == 0:
                        m.set(x, 25, z, d.lantern())
                # stairways from the corridor up to the lower walkway
                for a0 in vomit:
                    w = abs(lat(a0))
                    if w < 1.6 and 6 <= k <= 17:
                        y = min(10, k - 5)
                        for q in range(y + 1, y + 5):
                            if q < h(k) or k == 17:
                                m.set(x, q, z, None)
                        m.set(x, y, z, stairs("polished_andesite", d.OPP[f]) if k < 15 else MC + "smooth_stone")
                    elif w < 2.8 and k == 17:
                        for q in (11, 12, 13):
                            m.set(x, q, z, MARBLE)
                    if w < 1.6 and k == 17:
                        m.set(x, 13, z, MARBLE); m.set(x, 11, z, None); m.set(x, 12, z, None)
                    if w < 1.6 and k in (16, 15):
                        m.set(x, h(k), z, MARBLE); m.set(x, h(k) - 1, z, STONE) if h(k) - 1 > 13 else None
                for a0 in upper:                                          # level passages from the upper corridor to the upper walkway
                    if abs(lat(a0)) < 1.1 and 6 <= k <= 9:
                        m.set(x, 16, z, STONE); m.set(x, 17, z, None); m.set(x, 18, z, None); m.set(x, 19, z, None)
                        m.set(x, 17, z, slab("smooth_quartz") if k < 9 else MARBLE)
                        m.set(x, 20, z, MC + "spruce_planks")
            if k == 5:
                for a0 in vomit:
                    if abs(lat(a0)) < 1.6:
                        for y in (1, 2, 3, 4):
                            m.set(x, y, z, None)
                        m.set(x, 0, z, GRANITE)
                for a0 in upper:
                    if abs(lat(a0)) < 1.1:
                        for y in (17, 18, 19):
                            m.set(x, y, z, None)
            if gate_x or gate_z:                                          # the four ways through
                w = abs(dz) if gate_x else abs(dx)
                H = 6 if w < 2 else 5
                for y in range(1, H + 1):
                    if y < h(k) + 1 or k < 6 or k == 27:
                        m.set(x, y, z, None)
                m.set(x, 0, z, PORPHYRY if w == 0 else GRANITE)
                if 6 <= k < 27 and h(k) > H:
                    m.set(x, H + 1, z, MARBLE)
                if k == 27:
                    m.set(x, 6, z, MARBLE); m.set(x, 7, z, BARS)
                    if w == 2:
                        for y in range(1, 6):
                            m.set(x, y, z, GOLD if y in (1, 5) else PORPHYRY)
                    else:
                        m.set(x, 5, z, BARS)
                if 20 <= k < 27 and h(k) <= 9:                             # where the seats are lower than the way it has a vault of its own
                    for y in range(7, max(8, h(k)) + 1):
                        m.set(x, y, z, MARBLE)
                    m.set(x, 6, z, MARBLE if w == 2 else None)
                elif k == 27:
                    m.set(x, 8, z, slab("smooth_quartz") if w != 0 else GOLD)
            side = abs(dz) if abs(dx) > A - K - 4 else abs(dx) if dz > 0 and abs(dz) > B - K - 4 else 9
            if side == 3 and 20 <= k < K and h(k) <= 9:                       # cheeks beside it: nobody falls from his seat into the way of the lions
                for y in range(1, 9):
                    m.set(x, y, z, STONE if y < h(k) - 1 else MARBLE)
                m.set(x, 9, z, slab("smooth_quartz"))
            # sails over every other bay, fixed to the masts
            if 1 <= kk < 15 and (bay // 4) % 2 == 0:
                y = 33 - int((kk - 1) * 0.28)
                if m.get(x, y, z) == AIR:
                    m.set(x, y, z, WHITE if bay % 2 else SCARLET)
    # box of the consuls in the north, of the magistrates above the front gate
    for s, deep in ((-1, 6), (1, 5)):
        for x in range(cx - 6, cx + 7):
            for i in range(deep):
                z = cz + s * (14 + i)
                m.set(x, 6 if s < 0 else 8, z, PORPHYRY if (x + z) % 2 else MARBLE)
                fl = 6 if s < 0 else 8
                for y in range(1 if s < 0 else 7, fl):
                    if m.get(x, y, z) == AIR or s < 0:
                        m.set(x, y, z, MARBLE if i == 0 else STONE)
                for y in range(fl + 1, fl + 7):
                    m.set(x, y, z, None)
                if i == 0:
                    m.set(x, fl + 1, z, GOLD if (x - cx) % 3 == 0 else o.post("up", "turned", GOLD))
                m.set(x, fl + 7, z, SCARLET if (x - cx) % 4 < 2 else WHITE)
                if i == deep - 1:
                    for y in range(fl + 1, fl + 7):
                        m.set(x, y, z, PORPHYRY if y < fl + 6 else GOLD)
        fl = 6 if s < 0 else 8
        for x in (cx - 6, cx - 2, cx + 2, cx + 6):
            o.shaft(m, x, cz + s * 14, fl + 1, fl + 6, PORPHYRY, GOLD, "blockpillar")
        zz = cz + s * (14 + deep - 2)
        m.set(cx, fl + 1, zz, MC + f"dark_oak_stairs[facing={'north' if s < 0 else 'south'},half=bottom,shape=straight,waterlogged=false]")
        for x in (cx - 1, cx + 1):
            m.set(x, fl + 1, zz, GOLD); m.set(x * 1 + (x - cx) * 2, fl + 1, zz, MC + f"red_banner[rotation={0 if s < 0 else 8}]")
        # way to the box: from the seats beside it
        for x in (cx - 7, cx + 7):
            for i in range(deep):
                z = cz + s * (14 + i)
                for y in range(fl + 1, fl + 4):
                    if m.get(x, y, z) != AIR and y > h(27 - i) + 1:
                        m.set(x, y, z, None)
    for i in range(40):                                                    # light in the ring corridors and the gallery
        a = 2 * math.pi * (i + 0.5) / 40
        for k, y in ((3.5, 4), (3.5, 21), (7.5, 24)):
            x, z = int(round(cx + (A - k) * math.cos(a))), int(round(cz + (B - k) * math.sin(a)))
            glow(m, x, y, z, x, y, z, 6, 13)
    for a0 in vomit:
        a = math.radians(a0)
        for k, y in ((8, 6), (14, 11)):
            x, z = int(round(cx + (A - k) * math.cos(a))), int(round(cz + (B - k) * math.sin(a)))
            glow(m, x, y, z, x, y, z, 6, 12)
    # lamps along the four ways to the sand, under their vaults
    for k in range(9, 26, 4):
        for x, z in ((cx, cz + B - k), (cx, cz - B + k), (cx + A - k, cz), (cx - A + k, cz)):
            top = next((y for y in range(2, 9) if m.get(x, y, z) != AIR), None)
            if top and top > 4:
                m.set(x, top - 1, z, d.lantern())
    # sand: lifts, stage scenery
    for dx, dz in ((-12, 0), (12, 0), (-6, -6), (6, -6), (-6, 6), (6, 6), (0, 0)):
        m.set(cx + dx, 0, cz + dz, MC + "spruce_trapdoor[facing=north,half=top,open=false,powered=false,waterlogged=false]")
    # ---- forecourt: colossus of the sun god and the sweating fountain
    fz = D - 6
    gx = cx - 26
    m.fill(gx - 4, 1, fz - 4, gx + 4, 1, fz + 4, MARBLE); m.fill(gx - 3, 2, fz - 3, gx + 3, 5, fz + 3, PORPHYRY); m.walls(gx - 3, 2, fz - 3, gx + 3, 2, fz + 3, MARBLE); m.walls(gx - 3, 5, fz - 3, gx + 3, 5, fz + 3, MARBLE)
    d.cornice(m, gx - 3, fz - 3, gx + 3, fz + 3, 5)
    for f, (dx, dz) in d.STEP.items():
        m.set(gx + 4 * dx, 3, fz + 4 * dz, o.panel("boss", f, mat=GOLD))
    sol(m, gx, 6, fz)
    mx = cx + 26
    disc(m, mx, fz, 5, 0, MARBLE)
    for x in range(mx - 6, mx + 7):
        for z in range(fz - 6, fz + 6):
            q = math.hypot(x - mx, z - fz)
            if q <= 5.3 and z < D:
                m.set(x, 1, z, MARBLE if q > 4.2 else WATER)
    for y in range(1, 13):
        r = max(0.4, 2.3 - y * 0.18)
        disc(m, mx, fz, r, y, lambda x, y, z: MARBLE if (y % 4) else GOLD)
    m.set(mx, 13, fz, o.post("up", "pinched", GOLD))
    for dx, dz in ((3, 0), (-3, 0), (0, 3), (0, -3)):
        m.set(mx + dx, 2, fz + dz, SU + "urn[treasure=false,waterlogged=false]") if False else None
        spot(m, WET, mx + 2 * dx, 1, fz + 2 * dz, toward(mx + 2 * dx, fz + 2 * dz, mx, fz)) if fz + 2 * dz < D else None
    for x in (cx - 12, cx - 4, cx + 4, cx + 12):
        lamp(m, x, 1, D - 2, 4)
    for x in (cx - 40, cx + 40):
        plane_tree(m, x, D - 6, 5, 3)
        bench(m, [(x - 1, D - 2), (x, D - 2), (x + 1, D - 2)], "south")
    for x in (cx - 9, cx + 9):
        spot(m, TALK, x, 1, D - 4, "east" if x < cx else "west"); spot(m, TALK, x + (2 if x < cx else -2), 1, D - 4, "west" if x < cx else "east")
    return m, (cx, 1, D - 1)


def sol(m, x, y, z):
    """The sun god in gilded bronze, eighteen blocks high: rays about his head, globe in the left hand, rudder in the right."""
    skin = mix(BRONZE, BRONZE, BRONZE2)
    for s in (-1, 1):
        capsule(m, (x + 1.4 * s, y + 8, z), (x + 1.6 * s, y + 1, z + (0.8 if s < 0 else 0)), 1.5, 0.95, skin)
        capsule(m, (x + 1.6 * s, y + 0.3, z), (x + 1.8 * s, y + 0.3, z + 2), 0.8, 0.7, skin)
    egg(m, (x, y + 9, z), (2.6, 1.7, 1.7), skin)
    capsule(m, (x, y + 9.6, z), (x, y + 12.6, z), 2.0, 2.6, skin, 0.75)
    for s in (-1, 1):
        egg(m, (x + 3.0 * s, y + 13.2, z), (1.3, 1.3, 1.3), skin)
    capsule(m, (x - 3.2, y + 13, z), (x - 4.0, y + 9.5, z + 0.6), 1.05, 0.8, skin); capsule(m, (x - 4.0, y + 9.5, z + 0.6), (x - 3.6, y + 8.0, z + 2.6), 0.8, 0.6, skin)
    capsule(m, (x + 3.2, y + 13, z), (x + 4.0, y + 10, z + 0.4), 1.05, 0.8, skin); capsule(m, (x + 4.0, y + 10, z + 0.4), (x + 3.4, y + 10.4, z + 2.8), 0.8, 0.6, skin)
    egg(m, (x + 3.3, y + 12.0, z + 3), (1.1, 1.1, 1.0), GOLD)
    for q in range(0, 9):
        m.set(x - 4, y + q, z + 3, o.pillar("pillar_column", GOLD, "blockypillar"))
    m.fill(x - 4, y, z + 3, x - 4, y + 2, z + 3, GOLD); m.set(x - 5, y, z + 3, GOLD); m.set(x - 5, y + 1, z + 3, GOLD)
    egg(m, (x, y + 16.0, z), (1.3, 1.7, 1.35), skin)
    for i in range(7):
        a = math.radians(180 * i / 6)
        for r in (2, 3):
            m.set(int(round(x + r * 1.05 * math.cos(a))), int(round(y + 16.4 + r * 1.05 * math.sin(a))), z, GOLD)
    for q in range(1, 13):                                               # cloak down his back
        w = 2 if q > 6 else 1
        for xx in range(x - w, x + w + 1):
            put(m, xx, y + q, z - 2, PATINA if (xx + q) % 3 else MC + "waxed_oxidized_copper")
    m.fill(x - 2, y + 7, z + 2, x + 2, y + 7, z + 2, GOLD) if False else None


# =============================================================================================== circus maximus

def circus_maximus():
    """The great circus: a track of 145 by 27, seats for a people on both sides under a tiled gallery, the spina with two obelisks, pools,
    shrines and lap counters, twelve starting gates between towers, an arch in the curved end, and the emperor's box like a temple in the front."""
    hw, K = 13, 11
    O = hw + K + 4                                                        # half depth to the outer line
    xs, xe = 13, 157
    W, D = xe + O + 2, 2 * O + 3
    cz = D // 2
    m = new(W, 36, D)

    def kof(x, z):
        return abs(z - cz) - hw if x <= xe else math.hypot(x - xe, z - cz) - hw

    def h(k):
        return 3 if k <= 1 else 1 + k if k <= 6 else 7 if k == 7 else k + 1

    HT = 18
    span = xe - xs
    for x in range(W):
        for z in range(D):
            m.set(x, 0, z, TRAVERTINE if (x + z) % 5 else VELLUM)
            if x < xs:
                continue
            q = kof(x, z)
            k = int(round(q)) if x > xe else int(q)
            dz = z - cz
            if k <= 0:
                m.set(x, 0, z, SAND if (x * 5 + z * 11) % 8 else COARSE)
                continue
            a = math.atan2(dz, x - xe) if x > xe else None
            t = (x - xs) if x <= xe else span + (O - 1) * (math.pi / 2 - abs(a))      # way along the outer line
            f = ("south" if dz > 0 else "north") if x <= xe else outward(x - xe, dz)
            u = t % 6 - 2.5
            aisle = abs(t % 18 - 9) < 1.0
            vom = abs(t % 36 - 18) < 1.6 and x < xe + 4
            if k > K + 4:
                if k == K + 5 and u == 2.5 or x > xe and k == K + 5 and abs(abs(u) - 2.6) < 0.55:
                    for y0 in (1, 7):
                        o.shaft(m, x, z, y0, y0 + 4, QUARTZ if y0 == 1 else PORPHYRY, GOLD, "blockpillar")
                if k == K + 5:
                    m.set(x, 6, z, stairs("smooth_sandstone", d.OPP[f], "top")); m.set(x, 12, z, stairs("smooth_sandstone", d.OPP[f], "top"))
                continue
            m.set(x, 0, z, STONE)
            if k <= K:
                top = h(k)
                for y in range(1, top):
                    m.set(x, y, z, STONE)
                if k == 1:
                    for y in (1, 2, 3):
                        m.set(x, y, z, MARBLE if y != 2 else PORPHYRY)
                    m.set(x, 4, z, GOLD if int(t) % 9 == 0 else BARS)
                elif k == 7:
                    m.set(x, 7, z, MC + "smooth_stone")
                    if aisle:
                        m.set(x, 8, z, stairs("polished_andesite", f))
                elif k == 8:
                    m.set(x, 8, z, MARBLE); m.set(x, 9, z, stairs("polished_andesite" if aisle else "smooth_sandstone", f))
                else:
                    m.set(x, top, z, stairs("polished_andesite" if aisle else "smooth_quartz" if k < 7 else "smooth_sandstone", f))
            else:                                                         # arcades, corridor, gallery under tiles
                outer = k == K + 4
                for y in range(1, 13):
                    m.set(x, y, z, MARBLE if outer and y in (6, 12) else TRAVERTINE if outer else BRICK if k == K + 1 else None)
                m.set(x, 0, z, GRANITE if (x + z) % 3 == 0 else MARBLE)
                m.set(x, 12, z, MARBLE if not (K + 1 < k < K + 4) else WOOD)
                m.set(x, 13, z, MC + "smooth_stone")
                if k in (K + 2, K + 3):
                    m.set(x, 6, z, WOOD); m.set(x, 11, z, None)
                    if int(t) % 12 == 5 and k == K + 2:
                        m.set(x, 5, z, d.lantern())
                if outer:
                    for y in range(14, HT + 1):
                        m.set(x, y, z, MARBLE if y == HT else PLASTER if y > 15 else RED if y == 15 else TRAVERTINE)
                    if abs(u) < 1.6:
                        for y in range(1, 5 if abs(u) >= 0.6 else 6):
                            m.set(x, y, z, None)
                        for y in range(7, 11 if abs(u) >= 0.6 else 12):
                            m.set(x, y, z, None)
                        if abs(u) >= 0.6:
                            pass
                        m.set(x, 7, z, slab("smooth_quartz"))
                        if abs(u) < 0.6:
                            m.set(x, 16, z, PANE); m.set(x, 17, z, PANE)
                            if int(t / 6) % 2 == 0:
                                m.set(x, 7, z, CHISEL); m.set(x, 8, z, STATUE.format(f))
                elif k == K + 1 and (int(t) % 4 == 0) and not vom:
                    o.shaft(m, x, z, 14, HT - 1, QUARTZ if int(t) % 8 else PORPHYRY, GOLD, "blockpillar")
                if k == K + 1:
                    m.set(x, HT, z, MARBLE)
                if k > K and not outer:
                    m.set(x, HT, z, MARBLE if k == K + 1 else WOOD)
                y = HT + 1 + (K + 4 - k) // 2                               # tiled roof falling outwards
                m.set(x, y, z, o.shingle(d.OPP[f], "bottom", "straight", kind="shingle_flat_lower" if (K + 4 - k) % 2 == 0 else "shingle_flat"))
                if k == K + 1:
                    m.set(x, HT + 1, z, MARBLE); m.set(x, HT + 3, z, None)
            if vom and 7 <= k <= K + 3 and x <= xe:                       # stairways from the corridor to the walkway
                y = max(1, min(7, K + 3 - k + 1))
                if k <= K + 1:
                    y = min(7, K + 2 - k + 1)
                    for q_ in range(y + 1, y + 4):
                        m.set(x, q_, z, None)
                    m.set(x, y, z, stairs("polished_andesite", d.OPP[f]) if y < 7 else MC + "smooth_stone")
                    for q_ in range(1, y):
                        m.set(x, q_, z, STONE)
                    if k in (8, 9):
                        m.set(x, 11, z, MARBLE); m.set(x, 10, z, MARBLE if k == 9 else None) if k == 9 else None
                        for q_ in (8, 9, 10):
                            m.set(x, q_, z, None)
                        m.set(x, 11, z, MARBLE)
    # outer end of the roof: eaves
    # ---- spina
    s0, s1 = xs + 24, xe - 6
    for x in range(s0, s1 + 1):
        for z in range(cz - 3, cz + 4):
            edge = abs(z - cz) == 3 or x in (s0, s1)
            m.set(x, 1, z, MARBLE if edge else STONE); m.set(x, 0, z, STONE)
            m.set(x, 2, z, MARBLE if edge else WATER if (x - s0) % 14 not in (0, 1, 2, 3) else DIORITE if (x + z) % 2 else MARBLE)
            if edge and x % 2:
                m.set(x, 1, z, PORPHYRY)
    mid = (s0 + s1) // 2

    def island(ix):
        return s0 + 14 * round((ix - s0) / 14) + 1

    def obelisk(ox, height, shaft):
        m.fill(ox - 2, 2, cz - 2, ox + 2, 2, cz + 2, MARBLE); m.fill(ox - 1, 3, cz - 1, ox + 1, 5, cz + 1, PORPHYRY); m.walls(ox - 1, 5, cz - 1, ox + 1, 5, cz + 1, GOLD)
        for y in range(6, height):
            r = 1 if y < height * 0.62 else 0
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if abs(dx) + abs(dz) <= 1:
                        m.set(ox + dx, y, cz + dz, shaft if (y + abs(dx) + 2 * abs(dz)) % 5 else MC + "chiseled_red_sandstone")
        m.set(ox, height, cz, GOLD); m.set(ox, height + 1, cz, GOLD); m.set(ox, height + 2, cz, o.post("up", "pinched", GOLD))
    obelisk(island(mid), 27, PORPHYRY); obelisk(island(mid + 34), 21, PORPHYRY)
    for i, ix in enumerate((mid - 14, mid + 14, mid - 44, mid + 50)):     # lap counters: seven eggs, seven dolphins
        lx = island(ix)
        for z in (cz - 3, cz + 3):
            o.shaft(m, lx, z, 3, 8, QUARTZ, GOLD)
        for z in range(cz - 3, cz + 4):
            m.set(lx, 9, z, MARBLE); m.set(lx, 10, z, URN if i % 2 == 0 else MC + "waxed_cut_copper_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]")
    for ix in (mid - 28, mid + 62, mid - 58):                             # little shrines
        sx = island(ix)
        m.fill(sx - 1, 3, cz - 2, sx + 1, 3, cz + 2, MARBLE)
        for z in (cz - 2, cz + 2):
            for x in (sx - 1, sx + 1):
                o.shaft(m, x, z, 4, 7, PORPHYRY, GOLD)
        m.fill(sx - 1, 8, cz - 2, sx + 1, 8, cz + 2, MARBLE)
        o.gable(m, sx - 1, cz - 2, sx + 1, cz + 2, 9, axis="z", overhang=1, fill=MARBLE, marble=True)
        m.set(sx, 4, cz, GOLD); m.set(sx, 5, cz, STATUE.format("south"))
    for x in range(s0 + 9, s1 - 4, 14):                                   # statues and palms between the pools
        for z in (cz - 3, cz + 3):
            m.set(x, 3, z, CHISEL); m.set(x, 4, z, STATUE.format("south" if z > cz else "north"))
    for mx, sg in ((s0 - 5, -1), (s1 + 5, 1)):                            # turning posts: three gilded cones on a round base
        for x in range(mx - 4, mx + 5):
            for z in range(cz - 4, cz + 5):
                if math.hypot(x - mx, z - cz) <= 4.3:
                    m.set(x, 1, z, MARBLE); m.set(x, 2, z, PORPHYRY if math.hypot(x - mx, z - cz) > 3.4 else MARBLE); m.set(x, 0, z, STONE)
        for z in (cz - 2, cz, cz + 2):
            for y in range(3, 11 if z == cz else 9):
                m.set(mx, y, z, GOLD if y in (3, 8, 10) else PILLAR)
                if y < 6 and z == cz:
                    m.set(mx + 1, y, z, PILLAR); m.set(mx - 1, y, z, PILLAR)
    # ---- starting gates
    g0, g1 = 3, xs - 1
    for x in range(g0, g1 + 1):
        for z in range(cz - hw - 1, cz + hw + 2):
            for y in range(1, 9):
                m.set(x, y, z, MARBLE if y in (1, 8) else TRAVERTINE)
            m.set(x, 9, z, DIORITE if (x + z) % 2 else MARBLE)
            m.set(x, 0, z, COARSE)
    for i in range(13):
        z = cz - hw + 1 + 2 * i
    for z in range(cz - hw, cz + hw + 1):
        lane = (z - cz) % 4 != 0
        for x in range(g0 + 2, g1 + 1):
            if lane:
                for y in range(1, 6 if (z - cz) % 4 == 2 else 5):
                    m.set(x, y, z, None)
        if lane:
            m.set(g1, 1, z, MC + "spruce_fence_gate[facing=east,in_wall=false,open=false,powered=false]")
            if (z - cz) % 4 == 2:
                m.set(g0 + 3, 1, z, MC + "hay_block[axis=y]"); m.set(g0 + 5, 5, z, d.lantern())
        else:
            o.shaft(m, g1 + 1, z, 1, 6, PORPHYRY, GOLD, "blockpillar")
        m.set(g1 + 1, 7, z, stairs("quartz", "west", "top"))
    for z in range(cz - hw, cz + hw + 1):                                 # corridor behind the boxes, door at both ends
        for y in (1, 2, 3, 4):
            m.set(g0 + 1, y, z, None); m.set(g0 + 2, y, z, None)
    balustrade(m, [(g1, z) for z in range(cz - hw, cz + hw + 1)], 10, 4); balustrade(m, [(g0, z) for z in range(cz - hw, cz + hw + 1)], 10, 4)
    for x in range(g0 + 2, g1 - 1):                                       # box of the giver of the games
        for z in range(cz - 3, cz + 4):
            m.set(x, 15, z, MARBLE); m.set(x, 9, z, PORPHYRY if (x + z) % 2 else MARBLE)
    for x in (g0 + 2, g1 - 2):
        for z in (cz - 3, cz + 3):
            o.shaft(m, x, z, 10, 14, PORPHYRY, GOLD)
    o.gable(m, g0 + 2, cz - 3, g1 - 2, cz + 3, 16, axis="x", overhang=1, fill=MARBLE, marble=True)
    m.set(g1 - 4, 10, cz, MC + "dark_oak_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]")
    for s in (-1, 1):                                                     # towers
        tz = cz + s * (hw + 8)
        for x in range(1, xs + 1):
            for z in range(tz - 6, tz + 7):
                e = min(x - 1, xs - x, z - tz + 6, tz + 6 - z)
                for y in range(1, 22):
                    m.set(x, y, z, (MARBLE if y in (7, 14, 21) else TRAVERTINE) if e == 0 else None)
                m.set(x, 0, z, MARBLE if (x + z) % 2 else GRANITE); m.set(x, 9, z, WOOD if e else m.get(x, 9, z)); m.set(x, 16, z, WOOD if e else m.get(x, 16, z)); m.set(x, 21, z, MARBLE if e == 0 else WOOD)
        for y0 in (2, 10, 16):
            for x in (4, 7, 10):
                for z, f in ((tz - 6, "north"), (tz + 6, "south")):
                    for y in range(y0 + 1, y0 + 4):
                        m.set(x, y, z, PANE if y0 > 2 else (PANE if y > 3 else TRAVERTINE)) if not (y0 == 2 and x == 7) else None
            for z in (tz - 3, tz, tz + 3):
                for y in range(y0 + 1, y0 + 4):
                    m.set(1, y, z, PANE if y0 > 2 else None if z == tz and False else PANE if y > 3 else TRAVERTINE)
        d.cornice(m, 1, tz - 6, xs, tz + 6, 21); d.cornice(m, 1, tz - 6, xs, tz + 6, 14)
        o.hipped(m, 1, tz - 6, xs, tz + 6, 22, 1)
        of = "south" if s > 0 else "north"
        oz = tz + 6 * s
        for x in (6, 7, 8):
            for y in (1, 2, 3, 4):
                m.set(x, y, oz, None)
            m.set(x, 5, oz, MARBLE)
        iz = tz - 6 * s
        for x in (g0 + 1, g0 + 2):                                        # door to the corridor of the gates, and up on the terrace
            for y in (1, 2, 3):
                m.set(x, y, iz, None); m.set(x, y, iz - s, None)
            for y in (10, 11, 12):
                m.set(x + 3, y, iz, None); m.set(x + 3, y, iz - s, None)
        for y in range(1, 17):
            m.set(xs - 1, y, tz, MC + "ladder[facing=west,waterlogged=false]")
        for y in (9, 16):
            m.set(xs - 1, y, tz, MC + "ladder[facing=west,waterlogged=false]")
        for y in (8, 15, 20):
            m.set(5, y, tz, d.lantern()) if m.get(5, y + 1, tz) != AIR else None
        for z in (tz - 4, tz + 4):
            m.set(3, 1, z, BARREL); m.set(4, 1, z, MC + "hay_block[axis=y]")
        for y in range(2, 6):
            m.set(xs, y, tz + 2, TRAVERTINE)
    # ---- arch in the curved end
    ax = xe + hw
    for x in range(ax, W):
        for z in range(cz - 6, cz + 7):
            q = abs(z - cz)
            for y in range(1, 23):
                m.set(x, y, z, None if x == W - 1 or y > 20 else (MARBLE if y in (1, 14, 20) else QUARTZ if y < 14 else RED if q < 5 and x in (ax, W - 2) and y in (16, 17, 18) else MARBLE))
            m.set(x, 0, z, GRANITE if q == 2 else MARBLE)
            if q <= 2:
                for y in range(1, 9 if q < 2 else 8):
                    m.set(x, y, z, None)
    for x, f in ((ax - 1, "west"), (W - 1, "east")):
        for z in (cz - 6, cz - 3, cz + 3, cz + 6):
            o.shaft(m, x, z, 1, 12, PORPHYRY, GOLD, "blockpillar"); m.set(x, 13, z, MARBLE); m.set(x, 14, z, STATUE.format(f))
        for z in range(cz - 6, cz + 7):
            put(m, x, 14, z, stairs("quartz", d.OPP[f], "top")); put(m, x, 20, z, stairs("quartz", d.OPP[f], "top"))
            if abs(z - cz) < 5:
                m.set(x, 17, z, o.panel("roundel" if z % 2 else "slot", f, mat=GOLD))
    m.fill((ax + W) // 2 - 3, 21, cz - 4, (ax + W) // 2 + 3, 21, cz + 4, MARBLE)
    t = new(15, 10, 15); quadriga(t, 7, 0, 6, 1, GOLD)
    for (px, py, pz), st in t.blocks.items():                             # looks out over the track to the west
        m.set((ax + W) // 2 + 5 - pz + 1, 22 + py, cz + px - 7, st.replace("facing=north", "facing=east"))
    for x in range(xs + 6, xe, 12):                                       # corridors under the seats, galleries under the tiles
        for s in (-1, 1):
            for k, y in ((K + 2, 4), (K + 2, 9), (K + 2, 16)):
                glow(m, x, y, cz + s * (hw + k), x, y, cz + s * (hw + k), 6, 12)
    # ---- the emperor's box, a temple front above the southern seats
    px = (xs + xe) // 2
    z0, z1 = cz + hw + 3, cz + O
    for x in range(px - 9, px + 10):
        for z in range(z0, z1 + 1):
            for y in range(1, 8):
                m.set(x, y, z, MARBLE if x in (px - 9, px + 9) or z == z0 else STONE) if z < cz + hw + K + 1 else None
            m.set(x, 8, z, PORPHYRY if (x + z) % 2 else MARBLE)
            for y in range(9, 26):
                m.set(x, y, z, None)
            m.set(x, 17, z, MARBLE); m.set(x, 16, z, o.panel("coffer", "north", "top", False, GOLD if (x + z) % 3 == 0 else QUARTZ))
            if z == z1:
                for y in range(9, 17):
                    m.set(x, y, z, MARBLE if y in (9, 16) else RED if y == 10 else PLASTER)
    for x in range(px - 9, px + 10, 3):
        o.shaft(m, x, z0, 9, 16, PORPHYRY, GOLD, "blockpillar")
        if abs(x - px) == 9:
            for z in (z0 + 5, z1 - 4):
                o.shaft(m, x, z, 9, 16, QUARTZ, GOLD, "blockpillar")
    for x in range(px - 8, px + 9):
        if (x - px) % 3:
            m.set(x, 9, z0, o.post("up", "turned", GOLD))
        put(m, x, 17, z0 - 1, o.panel("roundel" if x % 2 else "slot", "north", mat=GOLD))
    o.gable(m, px - 9, z0, px + 9, z1, 18, axis="z", overhang=1, fill=MARBLE, marble=True)
    pediment(m, px - 9, px + 9, z0, 18, -1); pediment(m, px - 9, px + 9, z1, 18, 1)
    m.set(px, 9, z0 + 4, PORPHYRY); m.set(px, 10, z0 + 4, MC + "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
    for s in (-1, 1):
        m.set(px + 2 * s, 9, z0 + 4, MC + "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]"); m.set(px + 4 * s, 9, z0 + 4, MC + "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
        m.set(px + 6 * s, 12, z1 - 1, MC + "red_wall_banner[facing=north]"); m.set(px + 3 * s, 12, z1 - 1, MC + "red_wall_banner[facing=north]"); d.brazier(m, px + 7 * s, 9, z0 + 8)
        chandelier(m, px + 5 * s, 17, z0 + 7, 2)
    # its stair from the front: broad hall below, two flights up
    for x in range(px - 5, px + 6):
        for z in range(z1 - 8, z1 + 1):
            for y in range(1, 8):
                m.set(x, y, z, None)
            m.set(x, 0, z, PORPHYRY if (x + z) % 2 else MARBLE)
        for y in range(1, 8):
            m.set(x, y, z1, (None if abs(x - px) < 2 and y < 6 else MARBLE))
            m.set(x, y, z1 - 8, MARBLE)
    for s in (-1, 1):
        for y in range(1, 8):
            for z in range(z1 - 8, z1 + 1):
                m.set(px + 6 * s, y, z, MARBLE)
        for i in range(8):                                                # along the back wall of the hall
            z = z1 - 1 - i
            if z > z1 - 8:
                for q in range(1, i + 1):
                    m.set(px + 5 * s, q, z, BRICKS); m.set(px + 4 * s, q, z, BRICKS)
                m.set(px + 5 * s, i + 1, z, stairs("quartz", "north")); m.set(px + 4 * s, i + 1, z, stairs("quartz", "north"))
                for q in range(max(i + 2, 7), 12):
                    m.set(px + 5 * s, q, z, None); m.set(px + 4 * s, q, z, None)
        for i in range(7):
            m.set(px + 3 * s, 9, z1 - 1 - i, o.post("up", "turned")) if i > 2 else None
        pedestal(m, px + 2 * s, 1, z1 - 7, "south")
        o.shaft(m, px + 3 * s, z1 + 1, 1, 6, PORPHYRY, GOLD, "blockpillar")
    m.set(px, 7, z1 - 4, d.lantern())
    for x in range(px - 4, px + 5):
        put(m, x, 7, z1 + 1, stairs("quartz", "north", "top"))
    for x in (px - 5, px + 5):
        for q in range(8, 9):
            pass
    return m, (px, 1, D - 1)


# =============================================================================================== ludus magnus

def ludus_magnus():
    """The great school of gladiators: three wings of cells round a court with a small arena, dining hall, armoury, baths of the doctor."""
    W, D = 45, 43
    m = new(W, 26, D)
    c, cz = 22, 21
    X0, X1, Z0, Z1 = 1, W - 2, 1, D - 3
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    ax, az = 13.4, 9.4
    I0, I1, J0, J1 = X0 + 5, X1 - 5, Z0 + 5, Z1 - 5                       # inner line of the wings
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            inside = I0 < x < I1 and J0 < z < J1
            q = math.hypot((x - c) / ax, (z - cz) / az)
            if not inside:
                m.set(x, 0, z, GRANITE if (x + z) % 2 else MC + "smooth_stone"); m.set(x, 5, z, WOOD); m.set(x, 10, z, WOOD)
                continue
            m.set(x, 0, z, SAND if q <= 0.8 else TRAVERTINE)
            if q > 0.8:
                k = int((q - 0.8) * 11)
                f = outward(x - c, z - cz, 1 / ax ** 2 * 100, 1 / az ** 2 * 100)
                if k == 0:
                    m.set(x, 1, z, MARBLE); m.set(x, 2, z, BARS)
                elif k <= 3:
                    m.fill(x, 1, z, x, k, z, STONE); m.set(x, k + 1, z, stairs("smooth_sandstone", f))
    for z in range(J0 + 1, J1):                                           # ways to the sand on the long axis
        for s in (-1, 1):
            pass
    for x in range(I0 + 1, I1):
        for z in range(cz - 1, cz + 2):
            q = math.hypot((x - c) / ax, (z - cz) / az)
            if q > 0.8:
                for y in range(1, 7):
                    m.set(x, y, z, None)
                m.set(x, 0, z, GRANITE)
    # walls: outside, colonnade inside
    for y in range(1, 11):
        s = STONE if y == 1 else RED if y in (2, 6) else MARBLE if y in (5, 10) else PLASTER
        m.walls(X0, y, Z0, X1, y, Z1, s)
    ring = [(x, z) for x in range(I0, I1 + 1) for z in (J0, J1)] + [(x, z) for z in range(J0 + 1, J1) for x in (I0, I1)]
    for x, z in ring:
        t = x - c if z in (J0, J1) else z - cz
        corner = x in (I0, I1) and z in (J0, J1)
        m.set(x, 5, z, MARBLE); m.set(x, 10, z, MARBLE)
        if corner or t % 4 == 2:
            o.shaft(m, x, z, 1, 4, GRANITE, QUARTZ); o.shaft(m, x, z, 6, 9, QUARTZ, GOLD)
        else:
            m.set(x, 6, z, o.post("up", "turned"))
    # cells: a wall three blocks in, partitions, doors, on both floors
    for lv in (0, 5):
        y = lv + 1
        for x in range(X0 + 1, X1):
            for z in (Z0 + 3, Z1 - 3):
                for h in range(y, y + 4):
                    m.set(x, h, z, STONE if h == y else BRICK if h == y + 1 else PLASTER)
        for z in range(Z0 + 3, Z1 - 2):
            for x in (X0 + 3, X1 - 3):
                for h in range(y, y + 4):
                    m.set(x, h, z, STONE if h == y else BRICK if h == y + 1 else PLASTER)
        for i, x in enumerate(range(X0 + 3, X1 - 2, 4)):                  # north and south rows
            for (a, b, f, df, wz) in ((Z0 + 1, Z0 + 2, "south", "south", Z0 + 3), (Z1 - 2, Z1 - 1, "north", "north", Z1 - 3)):
                if wz == Z1 - 3 and abs(x + 2 - c) < 5 and lv == 0:
                    continue
                for z in (a, b):
                    for h in range(y, y + 4):
                        m.set(x, h, z, PLASTER if h > y else STONE)
                if x + 4 <= X1 - 2:
                    door(m, x + 2, y, wz, df, "spruce")
                    bz = a if wz == Z0 + 3 else b
                    m.set(x + 1, y, bz, MC + "brown_bed[facing=west,occupied=false,part=head]"); m.set(x + 2, y, bz, MC + "brown_bed[facing=west,occupied=false,part=foot]")
                    m.set(x + 3, y, bz, BARREL if i % 2 else MC + "grindstone[face=floor,facing=south]")
                    wzz = Z0 if wz == Z0 + 3 else Z1
                    m.set(x + 2, y + 2, wzz, MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
        for i, z in enumerate(range(Z0 + 7, Z1 - 6, 4)):                  # west: armoury below, east: dining hall below, cells above
            for s in (-1, 1):
                wx = X0 + 3 if s < 0 else X1 - 3
                oxx = X0 + 1 if s < 0 else X1 - 1
                f = "east" if s < 0 else "west"
                if lv or s < 0:
                    if i % 2 == 0:
                        door(m, wx, y, z + 1, f, "spruce")
                    m.set(oxx, y, z, SU + "item_shelf[facing=%s]" % f if False else [MC + "smithing_table", BARREL, MC + "anvil[facing=north]", MC + "chest[facing=%s,type=single,waterlogged=false]" % f][i % 4] if not lv else BARREL)
                    if lv:
                        m.set(oxx, y, z + 2, MC + "brown_bed[facing=north,occupied=false,part=head]"); m.set(oxx, y, z + 3, MC + "brown_bed[facing=north,occupied=false,part=foot]")
                    m.set(X0 if s < 0 else X1, y + 2, z + 1, MC + "iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
                else:
                    if i % 2 == 0:
                        for h in (y, y + 1, y + 2):
                            m.set(wx, h, z + 1, None)
                    m.set(oxx, y, z, MC + "spruce_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]"); m.set(oxx, y, z + 1, MC + "spruce_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]")
                    m.set(oxx - 1, y, z, MC + "spruce_slab[type=top,waterlogged=false]") if i % 2 else None
                    m.set(X1, y + 2, z + 1, PANE)
        for x in range(X0 + 6, X1 - 4, 8):
            for z in (Z0 + 4, Z1 - 4):
                m.set(x, y + 3, z, d.lantern())
        for z in range(Z0 + 8, Z1 - 6, 8):
            for x in (X0 + 4, X1 - 4):
                m.set(x, y + 3, z, d.lantern())
    # stairs in the walk, both back corners
    for s in (-1, 1):
        x = X0 + 4 if s < 0 else X1 - 4
        for i in range(5):                                                # one leads south, the other north: the opening cuts the walk in two
            z = Z0 + 6 + i if s < 0 else Z0 + 11 - i
            for h in range(1, i + 1):
                m.set(x, h, z, BRICKS)
            m.set(x, i + 1, z, stairs("quartz", "south" if s < 0 else "north"))
            for h in range(i + 2, i + 5):
                if h != 10:
                    m.set(x, h, z, None)
    # gate in the south
    for z in range(Z1 - 4, Z1 + 1):
        for x in range(c - 2, c + 3):
            for y in range(1, 5):
                m.set(x, y, z, None)
            m.set(x, 0, z, PORPHYRY if x == c else GRANITE)
        for x in (c - 3, c + 3):
            for y in range(1, 5):
                m.set(x, y, z, PLASTER if y > 1 else STONE) if z > Z1 - 4 else None
    for x in (c - 5, c - 3, c + 3, c + 5):
        o.shaft(m, x, Z1 + 1, 1, 9, PORPHYRY, GOLD, "blockpillar")
    m.fill(c - 5, 10, Z1 + 1, c + 5, 10, Z1 + 1, MARBLE)
    for x in range(c - 4, c + 5):
        m.set(x, 9, Z1 + 1, o.panel("slot" if x % 2 else "roundel", "south", mat=GOLD)) if m.get(x, 9, Z1 + 1) == AIR else None
    m.set(c, 7, Z1, GOLD); m.set(c, 7, Z1 + 1, o.panel("boss", "south", mat=GOLD))
    for x in (c - 4, c + 4):
        m.set(x, 1, Z1 + 1, CHISEL); m.set(x, 2, Z1 + 1, STATUE.format("south"))
    for x in range(X0 + 3, X1 - 1, 5):
        if abs(x - c) > 6:
            for y in (3, 8):
                m.set(x, y, Z1, MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
    d.cornice(m, X0, Z0, X1, Z1, 10)
    o.hipped(m, X0, Z0, X1, Z1, 11, 1, holes=[(I0 + 1, J0 + 1, I1 - 1, J1 - 1)])
    # posts to train on
    for dx, dz in ((-5, -2), (-5, 2), (5, -2), (5, 2)):
        m.set(c + dx, 1, cz + dz, MC + "spruce_log[axis=y]"); m.set(c + dx, 2, cz + dz, MC + "spruce_log[axis=y]"); m.set(c + dx, 3, cz + dz, MC + "hay_block[axis=y]")
    return m, (c, 1, D - 1)
