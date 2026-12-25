"""Round the Forum Romanum: the square itself, the Capitol with Jupiter's temple, the Curia of the senate, two great basilicas, the temples of
Castor, Saturn and Vesta. See aeterna.py."""
from aeterna import *


# =============================================================================================== the square

def forum_romanum():
    """The open square: speakers' platform with ships' beaks in the west, the temple of the divine Caesar in the east, the bronze rider in
    the middle, a row of honorary columns towards the Via Sacra. The street runs along the south side; all sides are open."""
    W, D = 79, 49
    m = new(W, 30, D)
    cx, cz = 39, 24
    for x in range(W):
        for z in range(D):
            e = min(x, W - 1 - x, z, D - 1 - z)
            u, v = (x - cx) % 8, (z - cz) % 8
            m.set(x, 0, z, GRANITE if e == 0 else TRAVERTINE if e < 3 else GRANITE if u == 0 or v == 0 else
                  (MARBLE if ((x - cx) // 8 + (z - cz) // 8) % 2 else VELLUM) if (u + v) % 7 else TRAVERTINE)
    # ---- rostra, looking east over the square
    r0, r1, a, b = 5, 13, 15, 33
    m.fill(r0, 1, a, r1, 3, b, QUARTZ); m.fill(r0, 3, a, r1, 3, b, MARBLE); m.walls(r0, 1, a, r1, 1, b, MARBLE)
    for z in range(a, b + 1):
        m.set(r1, 2, z, PORPHYRY if z % 3 else GOLD)
        if (z - a) % 3 == 1:
            prow(m, r1, 1, z, "east")
    for x in range(r0 + 1, r1 + 1):
        for z in range(a + 1, b):
            m.set(x, 3, z, DIORITE if (x + z) % 2 else MARBLE)
    balustrade(m, [(r1, z) for z in range(a, b + 1) if abs(z - cz) > 2], 4, 3)
    balustrade(m, [(x, a) for x in range(r0 + 1, r1)], 4, 4); balustrade(m, [(x, b) for x in range(r0 + 1, r1)], 4, 4)
    for i in range(6):                                                   # steps behind, over the whole breadth of nine
        x = r0 - 1 - i
        if x >= 0:
            m.fill(x, 1, cz - 5, x, 1 + (5 - i) // 2, cz + 5, QUARTZ)
            m.fill(x, 1 + (5 - i) // 2, cz - 5, x, 1 + (5 - i) // 2, cz + 5, slab("smooth_quartz") if i % 2 else MARBLE)
    for k, z in enumerate((a + 2, a + 6, b - 6, b - 2)):                 # four columns of the emperors, Jupiter's in the middle
        honorary(m, r0 + 2, z, 11, [PORPHYRY, GRANITE][k in (1, 2)], y=4, facing="east")
    honorary(m, r0 + 2, cz, 14, PORPHYRY, y=4, facing="east")
    m.set(r1 - 1, 4, cz, MC + "lectern[facing=west,has_book=false,powered=false]")
    spot(m, VIEW, r1 - 3, 4, cz, "east")
    # golden milestone and navel of the city
    m.fill(r1 + 2, 1, b + 3, r1 + 4, 1, b + 5, MARBLE); o.shaft(m, r1 + 3, b + 4, 2, 6, GOLD, GOLD, "blockpillar"); m.set(r1 + 3, 7, b + 4, o.post("up", "pinched", GOLD))
    disc(m, r1 + 3, a - 5, 2, 1, BRICK); disc(m, r1 + 3, a - 5, 1, 2, MARBLE); m.set(r1 + 3, 3, a - 5, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    # ---- the bronze rider
    bx = 39
    m.fill(bx - 7, 1, cz - 4, bx + 7, 1, cz + 4, MARBLE); d.plinth_step(m, bx - 7, cz - 4, bx + 7, cz + 4, 1)
    for x in range(bx - 8, bx + 9):
        for z in (cz - 5, cz + 5):
            m.set(x, 1, z, stairs("smooth_quartz", "south" if z < cz else "north") if abs(x - bx) < 8 else slab("smooth_quartz"))
    for z in range(cz - 4, cz + 5):
        m.set(bx - 8, 1, z, stairs("smooth_quartz", "east")); m.set(bx + 8, 1, z, stairs("smooth_quartz", "west"))
    m.fill(bx - 5, 2, cz - 2, bx + 5, 6, cz + 2, PORPHYRY); m.walls(bx - 5, 2, cz - 2, bx + 5, 2, cz + 2, MARBLE); m.walls(bx - 5, 6, cz - 2, bx + 5, 6, cz + 2, MARBLE)
    d.cornice(m, bx - 5, cz - 2, bx + 5, cz + 2, 6)
    for x in (bx - 3, bx, bx + 3):
        for z, f in ((cz - 3, "north"), (cz + 3, "south")):
            m.set(x, 4, z, o.panel("boss" if x == bx else "roundel", f, mat=GOLD))
    t = new(13, 24, 13)                                                  # drawn along z, set down along x
    horse(t, 6, 0, 6, 1, mix(OLD, OLD, OLD2), mix(OLD, OLD3, OLD2), GOLD)
    for (x, y, z), s in t.blocks.items():
        m.set(bx + 6 - z if False else bx - 6 + z, y + 7, cz - 6 + x, s)
    # ---- temple of the divine Caesar in the east, looking west along the square
    tx0, tz0, tz1 = 63, 15, 33
    m.fill(tx0, 1, tz0, 77, 3, tz1, QUARTZ); m.walls(tx0, 1, tz0, 77, 1, tz1, MARBLE); m.walls(tx0, 3, tz0, 77, 3, tz1, MARBLE)
    for x in range(tx0 + 1, 77):
        for z in range(tz0 + 1, tz1):
            m.set(x, 3, z, DIORITE if (x + z) % 2 else MARBLE)
    for i in range(6):
        x = tx0 - 1 - i
        for z in range(cz - 6, cz + 7):
            h = 1 + (5 - i) // 2
            m.fill(x, 1, z, x, h, z, QUARTZ); m.set(x, h, z, slab("smooth_quartz") if i % 2 else MARBLE)
    for s in (-1, 1):
        m.fill(tx0 - 5, 1, cz + 7 * s, tx0 - 1, 3, cz + 7 * s, QUARTZ); d.brazier(m, tx0 - 4, 4, cz + 7 * s)
    H = 11
    for z in range(tz0 + 1, tz1, 4):
        for x in (tx0 + 1, tx0 + 5):
            if x == tx0 + 1 or z in (tz0 + 1, tz1 - 1):
                o.shaft(m, x, z, 4, H, QUARTZ if x == tx0 + 5 else PORPHYRY, GOLD, "blockpillar")
    c0 = tx0 + 6
    for y in range(4, H + 1):
        m.walls(c0, y, tz0 + 1, 76, y, tz1 - 1, MARBLE if y in (4, H) else RED if y == 5 else BRICKS)
    for x, z in ((c0, tz0 + 1), (c0, tz1 - 1), (76, tz0 + 1), (76, tz1 - 1)):
        for y in range(4, H + 1):
            m.set(x, y, z, CHISEL if y in (4, H) else PILLAR)
    for z in range(cz - 2, cz + 3):
        for y in range(4, 10):
            m.set(c0, y, z, GOLD if abs(z - cz) == 2 or y == 9 else None)
    m.fill(tx0, H + 1, tz0, 77, H + 2, tz1, QUARTZ); d.cornice(m, tx0, tz0, 77, tz1, H + 2)
    for z in range(tz0, tz1 + 1):
        put(m, tx0 - 1, H + 1, z, o.panel("roundel" if (z - cz) % 2 == 0 else "slot", "west", mat=GOLD if (z - cz) % 2 == 0 else QUARTZ))
    o.gable(m, tx0, tz0, 77, tz1, H + 3, axis="x", overhang=1, over_ends=1, fill=MARBLE, marble=True)
    for z in range(tz0 + 3, tz1 - 2):
        up = (min(z - tz0, tz1 - z) + 1) // 2
        for h in range(0, up - 1):
            m.set(tx0, H + 3 + h, z, RED)
        if up > 2:
            put(m, tx0 - 1, H + 3, z, o.panel("boss" if z == cz else "roundel", "west", mat=GOLD if (z - cz) % 2 == 0 else QUARTZ))
    m.set(75, 4, cz, CHISEL); m.set(75, 5, cz, GOLD); m.set(75, 6, cz, STATUE.format("west")); m.set(75, 7, cz, GOLD)
    for s in (-1, 1):
        d.brazier(m, 74, 4, cz + 3 * s); m.set(72, 9, cz + 5 * s, d.lantern()); m.set(72, 10, cz + 5 * s, MC + "chain[axis=y,waterlogged=false]")
    # ---- row of columns towards the street
    for i, x in enumerate(range(19, 62, 7)):
        honorary(m, x, 43, 10 + (i % 2) * 2, [PORPHYRY, GRANITE, QUARTZ][i % 3], facing="south")
    # ---- fountains, trees, benches, braziers, altars
    for x in (22, 56):
        disc(m, x, cz, 3, 0, MARBLE)
        for px in range(x - 4, x + 5):
            for pz in range(cz - 4, cz + 5):
                q = math.hypot(px - x, pz - cz)
                if q <= 4.3:
                    m.set(px, 1, pz, MARBLE if q > 3.2 else WATER)
        o.shaft(m, x, cz, 1, 3, QUARTZ, GOLD); m.fill(x - 1, 4, cz - 1, x + 1, 4, cz + 1, slab("smooth_quartz", "top")); m.set(x, 4, cz, QUARTZ); m.set(x, 5, cz, STATUE.format("south"))
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            spot(m, WET, x + 5 * dx, 1, cz + 5 * dz, toward(x + 5 * dx, cz + 5 * dz, x, cz))
    for x in range(20, 60, 8):                                           # laurels in boxes along the north side, benches between them
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if dx or dz:
                    put(m, x + dx, 1, 5 + dz, slab("smooth_quartz"))
        m.set(x, 0, 5, MC + "dirt"); m.set(x, 1, 5, MC + "oak_log[axis=y]"); m.set(x, 2, 5, MC + "oak_log[axis=y]")
        crown(m, x, 4, 5, 2, 1, LEAF); m.set(x, 6, 5, LEAF)
        if x + 4 < 60:
            bench(m, [(x + 3, 4), (x + 4, 4), (x + 5, 4)], "south")
    for x in (17, 31, 47, 61):
        for z in (12, 37):
            lamp(m, x, 1, z, 4)
    for x, z in ((28, 37), (50, 37), (28, 11), (50, 11)):
        m.set(x, 1, z, CHISEL); m.set(x, 2, z, STATUE.format("south" if z < cz else "north"))
    for x in (33, 45):                                                   # ground where the three trees of the people grew
        spot(m, TALK, x, 1, 34, "east" if x < 39 else "west"); spot(m, TALK, x + 1, 1, 35, "west" if x < 39 else "east")
    for x in (26, 40, 54):
        spot(m, SELL, x, 1, 38, "south"); spot(m, BUY, x, 1, 40, "north")
    return m, (cx, 1, D - 1)


# =============================================================================================== capitol

def capitolium():
    """The Capitol: a rock with retaining walls, the arcades of the state archive towards the forum, a flight of forty steps between
    gardens, and on the height the temple of Jupiter with three cellae, gilded roof and quadriga."""
    W, D, HH = 49, 62, 12
    m = new(W, 58, D)
    c = 24
    rock = mix(TUFF, TUFF, TUFF2, MC + "andesite", TUFF, MC + "mossy_cobblestone")
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    back = 45                                                             # z of the front wall of the hill
    for x in range(1, W - 1):
        for z in range(1, back + 1):
            e = min(x - 1, W - 2 - x, z - 1, back - z)
            for y in range(1, HH + 1):
                if e == 0:
                    m.set(x, y, z, STONE if y == 1 else MARBLE if y == HH else PILLAR if ((x if z in (1, back) else z) % 6 == 0) else rock(x, y, z) if y < 9 else BRICKS)
                elif e == 1 or y == HH:
                    m.set(x, y, z, STONE)
                else:
                    m.set(x, y, z, MC + "stone")
    d.cornice(m, 1, 1, W - 2, back, HH)
    floor(m, 2, 2, W - 3, back - 1, HH, TRAVERTINE, MARBLE, GRANITE, 6, PORPHYRY, c, 20)
    # gardens left and right of the stairs, five blocks high
    for s in (-1, 1):
        x0, x1 = (1, 14) if s < 0 else (34, 47)
        for x in range(x0, x1 + 1):
            for z in range(back + 1, D - 3):
                edge = x in (x0, x1) or z == D - 4
                for y in range(1, 5):
                    m.set(x, y, z, (MARBLE if y in (1, 4) else rock(x, y, z)) if edge else MC + "stone")
                m.set(x, 4, z, MARBLE if edge else GRASS)
        for x in range(x0, x1 + 1):                                       # paved walk before the archive
            for z in (back + 1, back + 2):
                m.set(x, 4, z, TRAVERTINE)
        gx = (x0 + x1) // 2
        balustrade(m, [(x, D - 4) for x in range(x0, x1 + 1)], 5, 5)
        balustrade(m, [(x0 if s < 0 else x1, z) for z in range(back + 1, D - 4)], 5, 4)
        # river god: a basin whose water falls down the front
        for x in range(gx - 3, gx + 4):
            for z in range(D - 9, D - 4):
                rim = x in (gx - 3, gx + 3) or z in (D - 9, D - 5)
                m.set(x, 4, z, MARBLE); m.set(x, 5, z, slab("smooth_quartz") if rim else WATER)
        m.set(gx, 5, D - 9, CHISEL); m.set(gx, 6, D - 9, GOLD); m.set(gx, 7, D - 9, STATUE.format("south"))
        for dx in (-1, 1):
            m.set(gx + dx, 5, D - 9, QUARTZ); m.set(gx + dx, 6, D - 9, URN)
        for x, z in ((x0 + 2, back + 5), (x1 - 2, back + 5), (x0 + 2, D - 7), (x1 - 2, D - 7)):
            t = new(5, 12, 5); cypress(t, 2, 2, 7)
            for (px, py, pz), st in t.blocks.items():
                if py > 0:
                    put(m, x - 2 + px, 4 + py, z - 2 + pz, st)
        for x in range(x0 + 1, x1):
            for z in range(back + 3, D - 4):
                if m.get(x, 4, z) == GRASS and m.get(x, 5, z) == AIR and (x * 5 + z * 3) % 7 == 0:
                    m.set(x, 5, z, MC + ["poppy", "azure_bluet", "oxeye_daisy", "allium"][(x + z) % 4])
        # way up into the garden: beside the great flight
        sx = 14 if s < 0 else 34
        for i in range(8):
            z = D - 4 + 0 - 0 + 0
        wx = x1 if s < 0 else x0
        for i, z in enumerate(range(D - 4, D - 12, -1)):                  # half steps cut into the inner edge
            for y in range(1, 9):
                m.set(wx, y, z, None) if y > 1 + i // 2 else m.set(wx, y, z, QUARTZ)
            m.set(wx, 1 + i // 2, z, slab("smooth_quartz") if i % 2 == 0 else MARBLE)
            for y in range(5, 8):
                m.set(wx, y, z, None)
        # archive: arcade in the rock, corridor and shelves behind it
        for x in range(x0 + 1, x1):
            for z in range(back - 4, back + 1):
                for y in range(5, 11):
                    m.set(x, y, z, None if back - 4 < z else BRICKS)
                m.set(x, 4, z, DIORITE if (x + z) % 2 else MARBLE); m.set(x, 11, z, MARBLE)
        for x in range(x0, x1 + 1):
            pier = (x - x0) % 4 == 0 or x in (x0, x1)
            for y in range(5, 12):
                m.set(x, y, back, MARBLE if pier or y >= 10 else None)
            if pier and x0 < x < x1:
                o.shaft(m, x, back + 1, 5, 10, QUARTZ, GOLD, "blockypillar")
                for dx in (-1, 1):
                    m.set(x + dx, 9, back, stairs("quartz", "west" if dx > 0 else "east", "top"))
            m.set(x, 11, back + 1, stairs("quartz", "north", "top"))
        for x in range(x0 + 1, x1):
            if (x - x0) % 4:
                for y in (5, 6, 7):
                    m.set(x, y, back - 3, MC + "bookshelf" if (x + y) % 4 else MC + "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=false,slot_3_occupied=true,slot_4_occupied=true,slot_5_occupied=false]")
            else:
                for y in range(5, 11):
                    m.set(x, y, back - 3, PILLAR)
        m.set(gx, 10, back - 1, d.lantern()); m.set(gx - 4, 10, back - 1, d.lantern()); m.set(gx + 4, 10, back - 1, d.lantern())
        m.set(gx, 5, back - 2, MC + "lectern[facing=south,has_book=false,powered=false]")
        m.set(gx + 4, 5, back - 2, MC + "cartography_table")
    # ---- the great flight: 12 up in 24
    for x in range(c - 8, c + 9):
        for z in range(37, D):
            for y in range(1, HH + 8):
                m.set(x, y, z, None)
    end = steps(m, c - 7, c + 7, D - 2, 0, HH)
    for x in range(c - 7, c + 8):
        for z in range(end - 1, 37 + 1):
            m.set(x, HH, z, MARBLE)
        m.set(x, 0, D - 1, MARBLE)
    for s in (-1, 1):                                                     # stepped cheeks with lions below and the horse tamers above
        x = c + 8 * s
        for z in range(36, D - 1):
            top = min(HH, max(1, (D - 2 - z) // 2 + 1))
            m.fill(x, 1, z, x, top, z, QUARTZ); m.set(x, top, z, MARBLE)
            put(m, x, top + 1, z, slab("smooth_quartz"))
        m.set(x, 2, D - 2, CHISEL); m.set(x, 3, D - 2, GOLD); m.set(x, 1, D - 2, QUARTZ)
        hx = c + 13 * s
        m.fill(hx - 2, HH + 1, 38, hx + 2, HH + 2, 44, MARBLE); m.walls(hx - 2, HH + 1, 38, hx + 2, HH + 1, 44, PORPHYRY)
        t = new(11, 24, 15); horse(t, 5, 0, 7, 1, QUARTZ, None, MARBLE); standing(t, 5 - 3 * s, 0, 9, 1.0, QUARTZ, MARBLE, 1, -s)
        for (px, py, pz), st in t.blocks.items():
            put(m, hx - 5 + px, HH + 3 + py, 34 + pz, st) if HH + 3 + py > HH + 2 else None
        m.fill(hx - 3 * s - 1, HH + 1, 41, hx - 3 * s + 1, HH + 2, 44, MARBLE)
    balustrade(m, [(x, back - 1) for x in range(2, c - 8)], HH + 1, 5); balustrade(m, [(x, back - 1) for x in range(c + 9, W - 2)], HH + 1, 5)
    balustrade(m, [(2, z) for z in range(2, back - 1)], HH + 1, 6); balustrade(m, [(W - 3, z) for z in range(2, back - 1)], HH + 1, 6)
    balustrade(m, [(x, 2) for x in range(3, W - 3)], HH + 1, 6)
    # ---- Jupiter Optimus Maximus
    x0, x1, f, H, a0, a1, apex = temple(m, c, 4, 30, HH, 6, 6, 14, (6, 19), 3, PILLAR, MARBLE, True, 2, clay=GOLD, ground=MC + "red_terracotta", stairs_w=13)
    for x in range(a0 + 1, a1):                                           # three cellae side by side
        for z in range(7, 19):
            m.set(x, f, z, PORPHYRY if (x + z) % 4 == 0 else MARBLE if (x + z) % 2 else DIORITE)
    for wx in (c - 5, c + 5):
        for y in range(f + 1, H + 1):
            for z in range(6, 20):
                m.set(wx, y, z, MARBLE if y in (f + 1, H) else RED if y == f + 2 else GIALLO if y == H - 1 else BRICKS)
    for z in range(7, 19):
        for x in (a0, a1):
            m.set(x, f + 2, z, RED); m.set(x, H - 1, z, GIALLO)
    for x in range(a0 + 1, a1):
        m.set(x, f + 2, 6, RED); m.set(x, H - 1, 6, GIALLO)
        for z in range(7, 19):
            put(m, x, H, z, o.panel("coffer", "north", "top", False, GOLD if (x + z) % 3 == 0 else QUARTZ))
    doorway(m, c, f + 1, 19, 2, 9)
    seated(m, c, f + 1, 11, 0.95, QUARTZ, GOLD, PORPHYRY, True, True, True)
    for s, nm in ((-1, "juno"), (1, "minerva")):
        mx = c + s * 9
        doorway(m, mx, f + 1, 19, 1, 6)
        m.fill(mx - 1, f + 1, 8, mx + 1, f + 2, 10, PORPHYRY); m.fill(mx - 1, f + 2, 8, mx + 1, f + 2, 10, MARBLE)
        standing(m, mx, f + 3, 9, 0.95, QUARTZ, GOLD if s < 0 else BRONZE2, 1, -s, spear=s > 0)
        m.set(mx, f + 1, 14, CHISEL); m.set(mx, f + 2, 14, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        for z in (12, 17):
            chandelier(m, mx, H, z, 3)
    for s in (-1, 1):
        d.brazier(m, c + 3 * s, f + 1, 17); d.brazier(m, c + 7 * s, f + 1, 23)
        m.set(c + 4 * s, f + 6, 12, f"{MC}red_wall_banner[facing={'east' if s < 0 else 'west'}]"); m.set(c + 4 * s, f + 6, 16, f"{MC}red_wall_banner[facing={'east' if s < 0 else 'west'}]")
        chandelier(m, c + 9 * s, H, 24, 3); chandelier(m, c + 3 * s, H, 24, 3)
    top = apex
    m.fill(c - 4, top, 26, c + 4, top + 1, 31, MARBLE); d.cornice(m, c - 4, 26, c + 4, 31, top + 1)
    quadriga(m, c, top + 2, 27, 1, GOLD)
    for x0_, x1_ in ((a0 + 2, c - 7), (c - 3, c + 3), (c + 7, a1 - 2)):
        glow(m, x0_, f + 4, 9, x1_, H - 2, 17, 5)
    glow(m, x0 + 3, f + 5, 22, x1 - 3, H - 2, 26, 6, 12)
    # height: small shrines, altar before the steps, trees, trophies
    m.fill(c - 2, HH + 1, 39, c + 2, HH + 1, 41, MARBLE) if False else None
    for s in (-1, 1):
        for z in (6, 14, 22):
            x = c + 20 * s
            m.fill(x - 1, HH + 1, z - 1, x + 1, HH + 1, z + 1, MARBLE); m.set(x, HH + 2, z, GOLD); m.set(x, HH + 3, z, STATUE.format("east" if s < 0 else "west"))
        for z in (10, 18, 26):
            x = c + 20 * s
            m.set(x, HH, z, MC + "dirt"); m.set(x, HH + 1, z, MC + "oak_log[axis=y]"); m.set(x, HH + 2, z, MC + "oak_log[axis=y]"); crown(m, x, HH + 4, z, 2, 1, LEAF)
        lamp(m, c + 10 * s, HH + 1, 41, 4); lamp(m, c + 20 * s, HH + 1, 42, 4)
        spot(m, VIEW, c + 11 * s, HH + 1, 42, "south")
    spot(m, PRAY, c, HH + 1, 38, "north")
    return m, (c, 1, D - 1)


# =============================================================================================== curia

def curia():
    """Curia Julia, the house of the senate: a tall plain hall with bronze doors; inside three rows of seats on either side of a floor of
    coloured marble, the consuls' platform and the altar of Victory at the end, a gilded coffered ceiling eighteen blocks up."""
    W, D = 29, 41
    m = new(W, 40, D)
    c, x0, x1, z0, z1, H = 14, 2, 26, 2, 33, 20
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    floor(m, 0, 34, W - 1, D - 1, 0, TRAVERTINE, MARBLE, GRANITE, 7, PORPHYRY, c, 37)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = min(x - x0, x1 - x, z - z0, z1 - z)
            if e > 1:
                continue
            for y in range(1, H + 1):
                m.set(x, y, z, (MARBLE if y < 7 and y not in (1, 6) else QUARTZ if y in (6, H, 13) else STONE if y == 1 else PLASTER) if e == 0 else BRICKS)
    for (x, z) in [(x, z) for x in (x0, x1) for z in (z0, z1)] + [(x, z) for x in (x0, x1) for z in range(z0 + 8, z1 - 4, 8)]:
        for y in range(1, H + 1):
            m.set(x, y, z, CHISEL if y in (1, 13, H) else PILLAR)
    d.cornice(m, x0, z0, x1, z1, H); d.cornice(m, x0, z0, x1, z1, 6); d.plinth_step(m, x0, z0, x1, z1, 1)
    # floor of cut marbles
    for x in range(x0 + 2, x1 - 1):
        for z in range(z0 + 2, z1 - 1):
            m.set(x, 0, z, MARBLE)
    for x in range(c - 4, c + 5):
        for z in range(z0 + 2, z1 - 1):
            u, v = abs(x - c), (z - 6) % 6
            m.set(x, 0, z, SERPENTINE if u == 4 else GIALLO if v == 0 else PORPHYRY if (u, v) in ((0, 3), (1, 3), (0, 2), (0, 4)) else SERPENTINE if (u + abs(v - 3)) == 2 else MARBLE if (u + v) % 2 else DIORITE)
    # seats: three broad steps along both sides
    for s in (-1, 1):
        for k in range(3):
            for w in (0, 1):
                x = c + s * (5 + 2 * k + w)
                if not x0 + 2 <= x <= x1 - 2:
                    continue
                for z in range(9, z1 - 4):
                    m.fill(x, 1, z, x, max(1, k), z, QUARTZ) if k else None
                    if w == 0 and k:
                        m.set(x, k, z, QUARTZ)
                    if w == 1 or True:
                        base = k
                        if w == 0:
                            m.set(x, base, z, MARBLE) if base else None
                        else:
                            m.set(x, base, z, MARBLE) if base else None
                            if (z - 9) % 6 != 5:
                                m.set(x, base + 1, z, MC + f"dark_oak_stairs[facing={'west' if s < 0 else 'east'},half=bottom,shape=straight,waterlogged=false]")
                                if z % 3 == 0:
                                    spot(m, SIT, x, base + 1, z, "east" if s < 0 else "west")
        for z in range(9, z1 - 4):                                        # gangways up: half steps
            if (z - 9) % 6 == 5:
                for k in (1, 2):
                    m.set(c + s * (5 + 2 * k - 1), k, z, slab("smooth_quartz")); m.set(c + s * (5 + 2 * k), k, z, MARBLE)
    # platform of the consuls with the altar of Victory
    for z in range(z0 + 2, 8):
        for x in range(x0 + 2, x1 - 1):
            m.set(x, 1, z, MARBLE if (x + z) % 2 else PORPHYRY)
    for x in range(x0 + 2, x1 - 1):
        m.set(x, 1, 8, slab("smooth_quartz")) if abs(x - c) <= 9 else m.set(x, 1, 8, QUARTZ)
    m.fill(c - 2, 2, 4, c + 2, 3, 4, PORPHYRY); m.fill(c - 1, 4, 4, c + 1, 4, 4, GOLD); m.set(c, 5, 4, DIORITE)
    egg(m, (c, 5.6, 4.4), (1.1, 1.1, 1.0), GIALLO); standing(m, c, 7, 4, 0.8, GOLD, GOLD, 1, -1)
    for s in (-1, 1):                                                     # her wings
        for k in range(1, 4):
            m.set(c + s * (1 + k), 10 + k, 4, GOLD); m.set(c + s * (1 + k), 9 + k, 4, GOLD)
        m.set(c + 3 * s, 2, 7, stairs("quartz", "north")); m.set(c + 3 * s, 2, 6, None); m.set(c + 3 * s, 3, 6, None)
        for x in (c + 3 * s,):                                            # curule chairs
            m.set(x, 2, 6, MC + "dark_oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]"); m.set(x, 2, 7, None); m.set(x, 2, 5, None)
            m.set(x + s, 2, 6, o.pillar("full_pillar", GOLD, "blockypillar"))
        d.brazier(m, c + 8 * s, 2, 6)
        m.set(c + 6 * s, 6, 4, MC + "red_wall_banner[facing=south]"); m.set(c + 9 * s, 6, 4, MC + "red_wall_banner[facing=south]")
        # niches with statues between coloured columns along the walls
        x, f = c + s * 11, "east" if s < 0 else "west"
        for z in range(10, z1 - 4, 6):
            wx = x + s
            for y in range(6, 11):
                for q in (-1, 0, 1):
                    m.set(wx, y, z + q, PORPHYRY if q == 0 or y < 10 else GOLD) if False else None
            for y in range(5, 9):
                m.set(wx, y, z, None)
            m.set(wx, 4, z, MARBLE); m.set(wx, 5, z, CHISEL); m.set(wx, 6, z, STATUE.format(f)); m.set(wx, 9, z, GOLD)
            for q in (-1, 1):
                o.shaft(m, x, z + q, 4, 9, PORPHYRY, GOLD) if m.get(x, 3, z + q) == AIR or True else None
                m.set(x, 3, z + q, o.panel("full", f, "top", False, QUARTZ)) if m.get(x, 3, z + q) == AIR else None
            m.fill(x, 10, z - 1, x, 10, z + 1, MARBLE); m.set(x, 11, z, o.pillar("full_pillar", GOLD, "blockypillar"))
            sconce(m, x, 6, z + 3, f)
    for y, blk in ((11, None), (12, RED), (13, MARBLE), (H - 1, GIALLO), (H, MARBLE)):
        if blk:
            m.walls(x0 + 1, y, z0 + 1, x1 - 1, y, z1 - 1, blk)
    for x in range(x0 + 2, x1 - 1):                                       # ceiling
        for z in range(z0 + 2, z1 - 1):
            u, v = (x - c) % 4, (z - 5) % 4
            m.set(x, H + 1, z, RED if u and v else GOLD); m.set(x, H, z, o.panel("coffer", "north", "top", False, GOLD if u == 2 and v == 2 else QUARTZ)) if u and v else m.set(x, H, z, o.panel("full", "north", "top", False, GOLD))
    for z in (11, 18, 25):
        for x in (c - 6, c, c + 6):
            m.set(x, H, z, None); chandelier(m, x, H + 1, z, 9 if x == c else 11)
    # windows: three high ones in the front, one row in the sides
    for z in range(z0 + 6, z1 - 4, 8):
        for x, f in ((x0, "west"), (x1, "east")):
            for y in range(15, 18):
                for q in (0, 1):
                    m.set(x, y, z + q, PANE); m.set(x + (1 if x == x0 else -1), y, z + q, None)
    for k in (-1, 0, 1):
        for x in range(c + 7 * k - 1, c + 7 * k + 2):
            for y in range(13, 18):
                m.set(x, y, z1, PANE if y < 17 or x == c + 7 * k else MARBLE); m.set(x, y, z1 - 1, None)
        for x in (c + 7 * k - 2, c + 7 * k + 2):
            for y in range(12, 19):
                m.set(x, y, z1, PILLAR)
        m.fill(c + 7 * k - 2, 18, z1, c + 7 * k + 2, 18, z1, MARBLE); m.fill(c + 7 * k - 2, 12, z1, c + 7 * k + 2, 12, z1, MARBLE)
    # roof and pediment
    m.fill(x0, H + 1, z0, x1, H + 1, z0 + 1, MARBLE); m.fill(x0, H + 1, z1 - 1, x1, H + 1, z1, MARBLE); m.fill(x0, H + 1, z0, x0 + 1, H + 1, z1, MARBLE); m.fill(x1 - 1, H + 1, z0, x1, H + 1, z1, MARBLE)
    o.gable(m, x0, z0, x1, z1, H + 2, axis="z", overhang=1, fill=MARBLE, marble=True)
    apex = pediment(m, x0, x1, z1, H + 2, 1, PLASTER); pediment(m, x0, x1, z0, H + 2, -1, PLASTER, relief=False)
    m.set(c, apex + 1, z1, GOLD); m.set(c, apex + 2, z1, STATUE.format("south"))
    for x in (x0, x1):
        m.set(x, H + 4, z1, STATUE.format("south")); m.set(x, H + 3, z1, GOLD)
    glow(m, x0 + 3, 5, z0 + 4, x1 - 3, H - 3, z1 - 4, 6)
    # porch with bronze doors
    pz = 38
    m.fill(3, 0, z1 + 1, W - 4, 0, pz + 1, MARBLE)
    for i, x in enumerate(range(4, W - 4, 4)):
        o.shaft(m, x, pz, 1, 6, PORPHYRY, GOLD)
    m.fill(3, 7, z1 + 1, W - 4, 7, pz, QUARTZ); d.cornice(m, 3, z1 + 1, W - 4, pz, 8); m.fill(3, 8, z1 + 1, W - 4, 8, pz, MARBLE)
    for x in range(4, W - 4):
        put(m, x, 7, pz + 1, o.panel("roundel" if x % 2 else "slot", "south", mat=GOLD if x % 2 else QUARTZ))
        for z in range(z1 + 1, pz):
            if (x + z) % 2 == 0:
                put(m, x, 6, z, o.panel("coffer", "north", "top", False, QUARTZ))
    balustrade(m, [(x, pz) for x in range(3, W - 3)], 9, 4)
    for x in (4, 12, 16, 24):
        m.set(x, 10, pz, GOLD); m.set(x, 11, pz, STATUE.format("south"))
    for z in (z1 - 1, z1):
        for x in range(c - 2, c + 3):
            for y in range(1, 7):
                m.set(x, y, z, None)
            m.set(x, 0, z, PORPHYRY)
        for y in range(1, 7):
            m.set(c - 3, y, z, GOLD if z == z1 else MARBLE); m.set(c + 3, y, z, GOLD if z == z1 else MARBLE)
        m.fill(c - 3, 7, z, c + 3, 7, z, GOLD if z == z1 else MARBLE)
    for s in (-1, 1):
        for y in (1, 3, 5):
            m.set(c + 2 * s, y, z1 - 1, f"minecraft:waxed_copper_door[facing={'west' if s > 0 else 'east'},half=lower,hinge={'left' if s > 0 else 'right'},open=false,powered=false]")
            m.set(c + 2 * s, y + 1, z1 - 1, f"minecraft:waxed_copper_door[facing={'west' if s > 0 else 'east'},half=upper,hinge={'left' if s > 0 else 'right'},open=false,powered=false]")
        pedestal(m, c + 6 * s, 1, z1 + 1, "south"); sconce(m, c + 4 * s, 4, z1 + 1, "south"); lamp(m, c + 11 * s, 1, D - 1, 3)
    return m, (c, 1, D - 1)


# =============================================================================================== basilicas

def basilica_magna(kind="julia"):
    """Great basilica with its long side to the forum: two storeys of arcades, a nave with galleries under a painted ceiling, tribunal at one
    end. `aemilia` has shops behind its front, `julia` stands open on all sides."""
    W, D = (57, 33) if kind == "aemilia" else (57, 35)
    m = new(W, 40, D)
    c = W // 2
    x0, x1, z0, z1 = 2, W - 3, 2, D - 5
    A, G, N = 8, 15, 21                                                   # ceilings of the arcade, the gallery, the nave
    stone, shade, deep = (MARBLE, QUARTZ, PORPHYRY) if kind == "julia" else (QUARTZ, MARBLE, SERPENTINE)
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    floor(m, 1, 1, W - 2, D - 2, 0, MARBLE, DIORITE, GRANITE, 6, deep, c, (z0 + z1) // 2)
    n0, n1 = z0 + 7, z1 - 7                                               # nave between the inner rows of piers
    e0, e1 = x0 + 6, x1 - 6
    # outer ring: arcades below and above, half columns between them
    def wall(cells, out):
        dx, dz = d.STEP[out]
        L = len(cells)
        for i, (x, z) in enumerate(cells):
            k = i % 5
            pier = k in (0, 1) if False else k == 0 or i == L - 1
            for y in range(1, G + 1):
                s = stone if y in (A, G) else None
                m.set(x, y, z, s or (stone if pier else None))
            if pier:
                o.shaft(m, x + dx, z + dz, 1, A - 1, deep if kind == "aemilia" else QUARTZ, GOLD, "blockypillar"); o.shaft(m, x + dx, z + dz, A + 1, G - 1, QUARTZ if kind == "aemilia" else deep, GOLD, "blockypillar")
            else:
                left, right = ("west", "east") if dx == 0 else ("north", "south")
                if k in (1, 4):
                    f = left if k == 1 else right
                    m.set(x, A - 1, z, stairs("quartz", f, "top")); m.set(x, G - 1, z, stairs("quartz", f, "top"))
                m.set(x, A + 1, z, o.post("up", "turned")); m.set(x, A + 2, z, slab("smooth_quartz"))
            put(m, x + dx, A, z + dz, stairs("quartz", d.OPP[out], "top")); put(m, x + dx, G, z + dz, stairs("quartz", d.OPP[out], "top"))
            if k in (2, 3) and not pier:
                put(m, x + dx, A - 1 if False else G, z + dz, stairs("quartz", d.OPP[out], "top"))
    span = [(x, z1) for x in range(x0, x1 + 1)]
    wall(span, "south"); wall([(x, z0) for x in range(x0, x1 + 1)], "north")
    side = [(x0, z) for z in range(z0, z1 + 1)]
    wall(side, "west"); wall([(x1, z) for z in range(z0, z1 + 1)], "east")
    for x, z in ((x0, z0), (x1, z0), (x0, z1), (x1, z1)):
        for y in range(1, G + 1):
            m.set(x, y, z, CHISEL if y in (1, A, G) else PILLAR)
    # gallery floor and flat roof over it
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if not (e0 < x < e1 and n0 < z < n1):
                m.set(x, A, z, DIORITE if (x + z) % 2 else MARBLE); m.set(x, G, z, WOOD)
                if (x - c) % 5 == 0 or (z - z0) % 5 == 0:
                    m.set(x, G, z, MC + "stripped_dark_oak_log[axis=%s]" % ("z" if (x - c) % 5 == 0 else "x"))
    # inner row: piers with coloured columns, architrave, clerestory
    ring = [(x, z) for x in range(e0, e1 + 1) for z in (n0, n1)] + [(x, z) for z in range(n0 + 1, n1) for x in (e0, e1)]
    for x, z in ring:
        along = x - c if z in (n0, n1) else z - (n0 + n1) // 2
        corner = x in (e0, e1) and z in (n0, n1)
        m.set(x, A, z, MARBLE); m.set(x, G, z, MARBLE)
        if corner or along % 5 == 0:
            for y in range(1, A):
                m.set(x, y, z, PILLAR if corner else MARBLE if y in (1, A - 1) else deep)
            if not corner:
                o.shaft(m, x, z, 1, A - 1, deep, GOLD, "blockpillar")
            o.shaft(m, x, z, A + 1, G - 1, QUARTZ if not corner else MARBLE, GOLD, "blockpillar")
        else:
            m.set(x, A + 1, z, o.post("up", "turned")); m.set(x, A + 2, z, slab("smooth_quartz"))
        for y in range(G + 1, N + 1):
            m.set(x, y, z, MARBLE if y == N else RED if y == G + 1 else GIALLO if y == N - 1 else PILLAR if corner or along % 5 == 0 else PANE if abs(along) % 5 in (2, 3) and y < N - 1 and y > G + 2 else PLASTER)
    d.cornice(m, e0, n0, e1, n1, N)
    for x in range(e0 + 1, e1):
        for z in range(n0 + 1, n1):
            u, v = (x - c) % 5, (z - n0) % 4
            m.set(x, N, z, GOLD if u == 0 and v == 0 else MC + "stripped_dark_oak_log[axis=z]" if u == 0 else RED); m.set(x, N - 1, z, AIR)
            if u:
                m.set(x, N - 1, z, o.panel("coffer", "north", "top", False, GOLD if v == 2 and u in (2, 3) else QUARTZ))
    o.gable(m, e0, n0, e1, n1, N + 1, axis="x", overhang=1, fill=MARBLE, marble=True)
    # terrace roof of the outer ring with statues over every pier
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (e0 <= x <= e1 and n0 <= z <= n1):
                put(m, x, G + 1, z, slab("smooth_stone") if min(x - x0, x1 - x, z - z0, z1 - z) else MARBLE)
    for i, x in enumerate(range(x0, x1 + 1, 5)):
        for z, f in ((z1, "south"), (z0, "north")):
            m.set(x, G + 2, z, GOLD if i % 2 else CHISEL); m.set(x, G + 3, z, STATUE.format(f) if i % 2 == 0 else URN)
    # nave: lamps, tribunal at the west end, benches, bankers' tables
    for x in range(e0 + 4, e1 - 2, 8):
        chandelier(m, x, N - 1, (n0 + n1) // 2, 6, 2)
        for z in (z0 + 3, z1 - 3):
            m.set(x, A - 1, z, d.lantern()); m.set(x, G - 1, z, d.lantern())
    zc = (n0 + n1) // 2
    for x in range(e0 + 1, e0 + 7):
        for z in range(n0 + 1, n1):
            m.set(x, 1, z, PORPHYRY if (x + z) % 2 else MARBLE)
    for z in range(n0 + 1, n1):
        m.set(e0 + 7, 1, z, slab("smooth_quartz"))
    m.set(e0 + 1, 2, zc, CHISEL); m.set(e0 + 1, 3, zc, GOLD); m.set(e0 + 1, 4, zc, STATUE.format("east"))
    m.set(e0 + 3, 2, zc, MC + "dark_oak_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]"); m.set(e0 + 5, 2, zc, MC + "lectern[facing=west,has_book=false,powered=false]")
    for s in (-1, 1):
        d.brazier(m, e0 + 2, 2, zc + 3 * s); m.set(e0 + 1, 6, zc + 2 * s, MC + "red_wall_banner[facing=east]")
        for x in range(e0 + 10, e0 + 19, 3):
            for q in (1, 2, 3):
                m.set(x, 1, zc + s * (1 + q), MC + "dark_oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]") ; spot(m, SIT, x, 1, zc + s * (1 + q), "west") if q == 2 else None
    for x in range(c + 6, e1 - 2, 6):
        m.set(x, 1, zc - 3, MC + "dark_oak_slab[type=top,waterlogged=false]"); m.set(x + 1, 1, zc - 3, MC + "dark_oak_slab[type=top,waterlogged=false]"); m.set(x, 2, zc - 3, SU + "globe" if x % 4 == 0 else POT)
        m.set(x, 1, zc + 3, CHISEL); m.set(x, 2, zc + 3, STATUE.format("north"))
        spot(m, SELL, x, 1, zc - 4, "south"); spot(m, BUY, x, 1, zc - 2, "north")
    # stairs to the gallery in both back corners
    for s in (-1, 1):
        sx = x0 + 2 if s < 0 else x1 - 2
        for i in range(A):
            z = z0 + 2 + i
            for q in (0, 1):
                xx = sx + (q if s < 0 else -q)
                for y in range(1, i + 1):
                    m.set(xx, y, z, BRICKS)
                m.set(xx, i + 1, z, stairs("quartz", "south"))
                for y in range(i + 2, min(G, i + 6)):
                    m.set(xx, y, z, None)
        for z in range(z0 + 1, z0 + 2 + A):                               # railing round the opening
            xx = sx + (2 if s < 0 else -2)
            m.set(xx, A + 1, z, o.post("up", "turned")); m.set(xx, A + 2, z, slab("smooth_quartz"))
        for q in (0, 1):
            m.set(sx + (q if s < 0 else -q), A + 1, z0 + 1, o.post("up", "turned")) if False else None
    if kind == "aemilia":                                                 # the new shops: party walls behind the front arcade
        zb = z1 - 4
        goods = [BARREL, JAR, SACK, POT, URN, MC + "melon", MC + "pumpkin", MC + "hay_block[axis=y]"]
        for i, x in enumerate(range(x0, x1 + 1, 5)):
            if abs(x + 2.5 - c) < 4 or x + 5 > x1 or x < x0 + 5:
                continue
            for z in range(zb, z1):
                for y in range(1, A):
                    m.set(x, y, z, PLASTER if y > 2 else RED if y == 2 else STONE)
                    if x + 5 > x1 - 5 or abs(x + 7.5 - c) < 4:
                        m.set(x + 5, y, z, PLASTER if y > 2 else RED if y == 2 else STONE)
            for q in range(1, 5):
                for y in range(1, A):
                    m.set(x + q, y, zb, PLASTER if y > 2 else RED if y == 2 else STONE)
                m.set(x + q, 1, zb + 1, goods[(i * 3 + q) % 8]); put(m, x + q, 3, zb + 1, SU + "item_shelf[facing=south]")
                if q > 1:
                    m.set(x + q, 1, z1 - 1, stairs("quartz", "north", "top")); m.set(x + q, 2, z1 - 1, goods[(i + q) % 5] if q % 2 else JAR)
            m.set(x + 2, A - 1, zb + 2, d.lantern())
            spot(m, SELL, x + 3, 1, z1 - 2, "south"); spot(m, BUY, x + 3, 1, z1 + 2, "north")
    glow(m, e0 + 3, 5, n0 + 2, e1 - 3, N - 3, n1 - 2, 7)
    for z in (z0 + 3, z1 - 3):
        glow(m, x0 + 5, A - 3, z, x1 - 5, A - 3, z, 8, 11); glow(m, x0 + 5, G - 2, z, x1 - 5, G - 2, z, 8, 11)
    # steps along the front
    for x in range(1, W - 1):
        m.set(x, 0, D - 1, STONE); m.set(x, 0, D - 2, MARBLE)
    for x in range(6, W - 4, 10):
        lamp(m, x, 1, D - 1, 3)
    return m, (c, 1, D - 1)


def basilica_julia():
    return basilica_magna("julia")


def basilica_aemilia():
    return basilica_magna("aemilia")


# =============================================================================================== temples in the south

def aedes_castoris():
    """Temple of Castor and Pollux: tall podium, eight columns, two gods with their horses inside, a spring before the steps."""
    W, D = 31, 45
    m = new(W, 42, D)
    c = 15
    floor(m, 0, 0, W - 1, D - 1, 0, TRAVERTINE, MARBLE, GRANITE, 6, PORPHYRY, c, D - 4)
    x0, x1, f, H, a0, a1, apex = temple(m, c, 2, 33, 0, 7, 4, 11, (4, 20), 4, QUARTZ, QUARTZ, False, 2, ground=RED, stairs_w=9)
    mosaic(m, a0 + 1, 5, a1 - 1, 19, y=f, dot=PORPHYRY)
    for y, s in ((f + 2, RED), (H - 1, GIALLO)):
        m.walls(a0, y, 4, a1, y, 20, s)
    for x in range(a0 + 1, a1):
        for z in range(5, 20):
            put(m, x, H, z, o.panel("coffer", "north", "top", False, GOLD if (x - c) % 4 == 2 and z % 4 == 2 else QUARTZ))
    doorway(m, c, f + 1, 20, 1, 7)
    for s in (-1, 1):
        px = c + 5 * s
        m.fill(px - 1, f + 1, 6, px + 1, f + 1, 9, PORPHYRY); m.fill(px - 1, f + 2, 6, px + 1, f + 2, 9, MARBLE)
        standing(m, px, f + 3, 7, 0.8, QUARTZ, GOLD, 1, -s, spear=False)
        d.brazier(m, c + 3 * s, f + 1, 13); chandelier(m, c + 5 * s, H, 14, 2)
        for z in (12, 16):
            o.shaft(m, a0 + 1 if s < 0 else a1 - 1, z, f + 1, H - 1, PORPHYRY, GOLD)
    glow(m, a0 + 2, f + 4, 7, a1 - 2, H - 2, 18, 6)
    m.set(c, f + 1, 9, CHISEL); m.set(c, f + 2, 9, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    spot(m, PRAY, c, f + 1, 12, "north")
    for s in (-1, 1):
        lamp(m, c + 13 * s, 1, D - 2, 3)
    return m, (c, 1, D - 1)


def aedes_saturni():
    """Temple of Saturn, the treasury of the state: six granite columns with white capitals, strong room with chests behind the god."""
    W, D = 31, 45
    m = new(W, 44, D)
    c = 15
    floor(m, 0, 0, W - 1, D - 1, 0, TRAVERTINE, MARBLE, GRANITE, 6, SERPENTINE, c, D - 4)
    x0, x1, f, H, a0, a1, apex = temple(m, c, 2, 33, 0, 6, 5, 12, (4, 21), 4, GRANITE, QUARTZ, False, 2, ground=MC + "green_terracotta", gilt=False, stairs_w=9) if False else temple(
        m, c, 2, 33, 0, 7, 4, 12, (4, 21), 4, GRANITE, QUARTZ, False, 2, ground=MC + "green_terracotta", gilt=False, stairs_w=9)
    for x in range(a0 + 1, a1):
        for z in range(5, 21):
            m.set(x, f, z, SERPENTINE if (x + z) % 4 == 0 else MARBLE if (x + z) % 2 else DIORITE)
            put(m, x, H, z, o.panel("coffer", "north", "top", False, QUARTZ))
    m.walls(a0, f + 2, 4, a1, f + 2, 21, MC + "green_terracotta"); m.walls(a0, H - 1, 4, a1, H - 1, 21, GIALLO)
    doorway(m, c, f + 1, 21, 1, 7, QUARTZ)
    glow(m, a0 + 2, f + 4, 12, a1 - 2, H - 3, 19, 6); glow(m, a0 + 2, f + 4, 7, a1 - 2, f + 4, 7, 6)
    for x in range(a0 + 1, a1):                                           # strong room behind an iron grille
        for y in range(f + 1, H):
            m.set(x, y, 9, QUARTZ if y == H - 1 or abs(x - c) == 3 or x in (a0 + 1, a1 - 1) else MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
    for y in (f + 1, f + 2):
        m.set(c, y, 9, f"minecraft:iron_door[facing=south,half={'lower' if y == f + 1 else 'upper'},hinge=left,open=true,powered=false]")
    for x in range(a0 + 1, a1):
        if abs(x - c) > 1:
            m.set(x, f + 1, 5, [MC + "gold_block", "rebuildrome:gilded_stone", BARREL, MC + "raw_gold_block"][x % 4]); put(m, x, f + 2, 5, GOLD if x % 3 == 0 else SACK) if x % 2 else None
    for s in (-1, 1):
        m.set(c + 4 * s, f + 1, 7, MC + f"chest[facing=south,type=single,waterlogged=false]"); m.set(c + 2 * s, f + 1, 5, MC + "chest[facing=south,type=single,waterlogged=false]")
        d.brazier(m, c + 5 * s, f + 1, 17); chandelier(m, c + 5 * s, H, 15, 2); m.set(c + 5 * s, H - 2, 7, d.lantern()); m.set(c + 5 * s, H - 1, 7, MC + "chain[axis=y,waterlogged=false]")
        lamp(m, c + 13 * s, 1, D - 2, 3)
    for s in (-1, 1):
        mx = c + 5 * s
        m.fill(mx - 1, f + 1, 11, mx + 1, f + 2, 12, PORPHYRY); m.set(mx, f + 3, 11, GOLD); m.set(mx, f + 4, 11, STATUE.format("south"))
    return m, (c, 1, D - 1)


def atrium_vestae():
    """Round temple of Vesta with the eternal fire, and behind it the house of the six Vestals round a garden court with three pools."""
    W, D = 33, 45
    m = new(W, 32, D)
    c, tz = 16, 36
    floor(m, 0, 27, W - 1, D - 1, 0, TRAVERTINE, MARBLE, GRANITE, 6, PORPHYRY, c, tz)
    # temple: podium, sixteen columns, bronze cone with a smoke hole
    disc(m, c, tz, 8, 0, MARBLE)
    disc(m, c, tz, 6.4, 1, QUARTZ); disc(m, c, tz, 6.4, 2, MARBLE)
    disc(m, c, tz, 5, 2, lambda x, y, z: PORPHYRY if (x + z) % 2 else DIORITE)
    for x in range(c - 1, c + 2):
        for k in range(4):
            z = tz + 7 + k - 1 + 0
            if z < D:
                m.set(x, 1, z, QUARTZ if k < 1 else None); m.set(x, 2, z, None)
        m.set(x, 1, tz + 7, MARBLE); m.set(x, 2, tz + 7, slab("smooth_quartz")) if False else None
        m.set(x, 2, tz + 6, slab("smooth_quartz")); m.set(x, 1, tz + 6, QUARTZ); m.set(x, 1, tz + 8, slab("smooth_quartz"))
    for i in range(16):
        a = math.radians(i * 22.5 + 11.25)
        x, z = int(round(c + 6 * math.cos(a))), int(round(tz + 6 * math.sin(a)))
        o.shaft(m, x, z, 3, 9, QUARTZ, GOLD, "blockpillar")
    for x in range(c - 5, c + 6):
        for z in range(tz - 5, tz + 6):
            q = math.hypot(x - c, z - tz)
            if 3.6 < q <= 4.6:
                for y in range(3, 10):
                    m.set(x, y, z, MARBLE if y in (3, 9) else o.panel("vertical_bars", "north", "top", True, GOLD) if False else (GOLD if y == 8 else BRICKS) if abs(x - c) > 1 or z < tz else None)
    for x in (c - 2, c + 2):
        for y in range(3, 9):
            m.set(x, y, tz + 4, PILLAR)
    disc(m, c, tz, 7, 10, MARBLE); disc(m, c, tz, 6.4, 11, QUARTZ)
    for x in range(c - 8, c + 9):
        for z in range(tz - 8, tz + 9):
            q = math.hypot(x - c, z - tz)
            if 6.4 < q <= 7.4:
                put(m, x, 11, z, slab("smooth_quartz", "top"))
    for k in range(7):
        disc(m, c, tz, 6.4 - k, 12 + k // 2 if False else 12 + int(k * 0.75), BRONZE2 if k % 2 else MC + "waxed_exposed_cut_copper", hole=1.2)
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m.set(c + dx, 17, tz + dz, GOLD)
    disc(m, c, tz, 1.2, 10, lambda x, y, z: None); disc(m, c, tz, 1.2, 11, lambda x, y, z: None)
    m.fill(c - 1, 3, tz - 1, c + 1, 3, tz + 1, MARBLE); m.set(c, 3, tz, MC + "hay_block[axis=y]"); m.set(c, 4, tz, MC + "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
    for dx, dz in ((1, 0), (-1, 0), (0, -1)):
        m.set(c + 3 * dx, 3, tz + 3 * dz, URN)
    spot(m, PRAY, c, 3, tz + 3, "north")
    # house: two storeys round the court
    X0, X1, Z0, Z1 = 1, W - 2, 1, 25
    q0, q1, g0, g1 = X0 + 6, X1 - 6, Z0 + 6, Z1 - 4
    m.fill(X0, 0, Z0, X1, 0, Z1, MC + "smooth_stone")
    for y in range(1, 11):
        s = STONE if y == 1 else RED if y in (2, 7) else MARBLE if y in (6, 11) else GIALLO if y in (5, 10) else PLASTER
        m.walls(X0, y, Z0, X1, y, Z1, s)
        m.walls(X0 + 4, y, Z0 + 4, X1 - 4, y, Z1 - 2 if False else Z1, s) if False else None
    m.walls(X0, 11, Z0, X1, 11, Z1, MARBLE)
    for x in range(X0 + 1, X1):
        for z in range(Z0 + 1, Z1):
            if not (q0 < x < q1 and g0 < z < g1):
                m.set(x, 6, z, WOOD); m.set(x, 0, z, DIORITE if (x + z) % 2 else MARBLE)
    ring = [(x, z) for x in range(q0, q1 + 1) for z in (g0, g1)] + [(x, z) for z in range(g0 + 1, g1) for x in (q0, q1)]
    for x, z in ring:
        k = x - c if z in (g0, g1) else z - (g0 + g1) // 2
        corner = x in (q0, q1) and z in (g0, g1)
        m.set(x, 6, z, MARBLE); m.set(x, 11, z, MARBLE)
        if corner or k % 3 == 0:
            o.shaft(m, x, z, 1, 5, QUARTZ, GOLD); o.shaft(m, x, z, 7, 10, SERPENTINE, GOLD)
        else:
            m.set(x, 7, z, o.post("up", "turned"))
    for x in range(q0 + 1, q1):                                           # court: lawn, three pools, statues of the chief Vestals
        for z in range(g0 + 1, g1):
            m.set(x, 0, z, GRASS)
            if (x * 3 + z * 5) % 6 == 0:
                m.set(x, 1, z, MC + ["poppy", "white_tulip", "oxeye_daisy"][(x + z) % 3])
    pz = (g0 + g1) // 2
    for px, r in ((c - 6, 1), (c, 2), (c + 6, 1)):
        for x in range(px - r - 1, px + r + 2):
            for z in range(pz - 2, pz + 3):
                if q0 < x < q1:
                    m.set(x, 0, z, MARBLE); m.set(x, 1, z, slab("smooth_quartz") if abs(x - px) == r + 1 or abs(z - pz) == 2 else WATER)
    for x in range(q0 + 2, q1, 3):
        for z, f in ((g0 + 1, "south"), (g1 - 1, "north")):
            m.set(x, 1, z, CHISEL); m.set(x, 2, z, STATUE.format(f))
    # rooms on three sides: party walls, doors, beds below and above
    for lvl in (0, 6):
        y = lvl + 1
        rb = Z0 + 4
        for x in range(X0 + 1, X1):
            for h in range(y, y + 5 if lvl == 0 else y + 4):
                m.set(x, h, rb, RED if h == y + 1 else GIALLO if h == y + 4 - (lvl > 0) else PLASTER if h > y else STONE)
        rooms = [X0, X0 + 6, X0 + 12, X0 + 18, X0 + 24, X1]
        for i, x in enumerate(rooms[1:-1]):
            for z in range(Z0 + 1, rb):
                for h in range(y, y + 5 if lvl == 0 else y + 4):
                    m.set(x, h, z, RED if h == y + 1 else PLASTER if h > y else STONE)
        for i in range(5):
            a, b = rooms[i] + 1, rooms[i + 1] - 1
            mid = (a + b) // 2
            door(m, mid, y, rb, "south")
            m.set(a, y, Z0 + 1, MC + "white_bed[facing=west,occupied=false,part=head]"); m.set(a + 1, y, Z0 + 1, MC + "white_bed[facing=west,occupied=false,part=foot]")
            m.set(b, y, Z0 + 1, MC + "chest[facing=south,type=single,waterlogged=false]"); m.set(b, y, Z0 + 3, MC + "potted_azalea_bush"); m.set(mid, y + 3, Z0 + 2, d.lantern())
            if lvl:
                for q in (2,):
                    m.set(mid, y + 1, Z0, PANE); m.set(mid, y + 2, Z0, PANE)
        for z in range(g0 + 1, g1 + 1, 5):
            for x in (X0 + 3, X1 - 3):
                m.set(x, y + 3 + (1 if lvl == 0 else 0), z, d.lantern()) if m.get(x, y + 4 + (1 if lvl == 0 else 0), z) != AIR or lvl == 0 else None
    for s in (-1, 1):                                                     # side wings: mill and oven, shrine of the household gods
        x = X0 + 1 if s < 0 else X1 - 1
        f = "east" if s < 0 else "west"
        for z, b in ((9, MC + f"furnace[facing={f},lit=false]"), (10, MC + "crafting_table"), (12, BARREL), (13, SACK), (15, JAR), (17, MC + "loom[facing=%s]" % f)):
            m.set(x, 1, z, b)
        for z in range(9, 22, 4):
            m.set(X0 if s < 0 else X1, 8, z, PANE); m.set(X0 if s < 0 else X1, 9, z, PANE); m.set(X0 if s < 0 else X1, 3, z, PANE); m.set(X0 if s < 0 else X1, 4, z, PANE)
    for i in range(6):                                                    # stairs in the west wing
        z = 20 - i
        m.set(X0 + 1, i + 1, z, stairs("quartz", "north"))
        for h in range(1, i + 1):
            m.set(X0 + 1, h, z, BRICKS)
        for h in range(i + 2, 8):
            m.set(X0 + 1, h, z, None) if h >= 6 or m.get(X0 + 1, h, z) == WOOD else None
        m.set(X0 + 2, 7, z, o.post("up", "turned"))
    for z in range(9, 16):
        if m.get(X0 + 1, 1, z) not in (AIR,) and z >= 15:
            m.set(X0 + 1, 1, z, BRICKS)
    # entrance from the temple side
    for x in (c - 1, c, c + 1):
        for y in (1, 2, 3, 4):
            m.set(x, y, Z1, None)
    for x in (c - 2, c + 2):
        o.shaft(m, x, Z1 + 1, 1, 5, PORPHYRY, GOLD)
    m.fill(c - 2, 6, Z1 + 1, c + 2, 6, Z1 + 1, MARBLE); m.set(c, 7, Z1 + 1, GOLD)
    for x in range(X0 + 3, X1 - 1, 5):
        if abs(x - c) > 3:
            for y in (3, 4, 8, 9):
                m.set(x, y, Z1, PANE)
    o.hipped(m, X0, Z0, X1, Z1, 12, 1, holes=[(q0 + 1, g0 + 1, q1 - 1, g1 - 1)])
    d.cornice(m, X0, Z0, X1, Z1, 11)
    for x in range(X0 + 1, X1):
        for z in range(Z0 + 1, Z1):
            if not (q0 < x < q1 and g0 < z < g1):
                put(m, x, 11, z, WOOD)
    for s in (-1, 1):
        lamp(m, c + 14 * s, 1, D - 2, 3); cypress(m, c + 12 * s, 31, 7); cypress(m, c + 14 * s, 36, 7)
        bench(m, [(c + 11 * s, 37), (c + 11 * s, 38), (c + 11 * s, 39)], "west" if s > 0 else "east")
    return m, (c, 1, D - 1)
