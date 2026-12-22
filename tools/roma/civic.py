"""The great halls of the city: basilica and baths (thermae). Used by gen_roma.py; same splendour as urbs.py."""
import math
from voxel import Model, stairs, slab, AIR
import details as d
import ornament as o
from urbs import (MC, SU, PLASTER, RED, OCHRE, BLACK, MARBLE, QUARTZ, STONE, PORPHYRY, GRANITE, GOLD, BRICK, GRASS, WATER, PANE, STATUE, WOOD,
                  JAR, URN, BARREL, POT, put, door, sconce, painted, mosaic, window, cypress, fountain, pedestal, tree)

BRONZE = MC + "waxed_oxidized_cut_copper"                               # weathered bronze tiles of the domes
AZURE = MC + "light_blue_terracotta"


def arched(m, x, z, y0, y1, facing, half=1, mull=True):
    """Large round-headed window (width 2·half+1) in a wall facing `facing`, with marble mullions."""
    dx, dz = d.STEP[facing]
    ax, az = (1, 0) if dx == 0 else (0, 1)
    lo, hi = ("west", "east") if ax else ("north", "south")
    for i in range(-half, half + 1):
        for y in range(y0, y1 + 1):
            m.set(x + i * ax, y, z + i * az, PANE)
        m.set(x + i * ax, y1 + 1, z + i * az, QUARTZ)
        put(m, x + i * ax + dx, y0 - 1, z + i * az + dz, o.panel("full", facing, "top", False, QUARTZ))
    m.set(x - half * ax, y1, z - half * az, stairs("quartz", lo, "top"))
    m.set(x + half * ax, y1, z + half * az, stairs("quartz", hi, "top"))
    if mull and half > 1:
        for i in (-half + 1, half - 1):
            for y in range(y0, y1 + 1):
                m.set(x + i * ax, y, z + i * az, o.pillar("pillar_column", QUARTZ, "blockypillar"))


def coffers(m, x0, z0, x1, z1, y, ground=RED, every=1):
    """Coffered ceiling hanging below the ceiling blocks at y+1."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, y + 1, z, ground)
            put(m, x, y, z, o.panel("coffer", "north", "top", False, GOLD if (x - x0) % 4 == 2 and (z - z0) % 4 == 2 else QUARTZ))


def round_dome(m, cx, cz, r, y0, block=BRONZE, inner=QUARTZ, ribs=GOLD, oculus=True):
    """Dome on a circular drum of radius r: bronze outside, marble inside, gilded lantern ring round the oculus."""
    for x in range(cx - r - 1, cx + r + 2):
        for z in range(cz - r - 1, cz + r + 2):
            q = math.hypot(x - cx, z - cz)
            for y in range(0, r + 1):
                e = math.sqrt(q * q + (y * 1.15) ** 2)
                if r - 0.5 < e <= r + 0.5:
                    m.set(x, y0 + y, z, block)
                elif r - 1.5 < e <= r - 0.5:
                    m.set(x, y0 + y, z, inner)
    top = max(y for (x, y, z) in m.blocks if x == cx and z == cz)
    if oculus:
        for y in range(y0 + 1, top + 1):
            m.set(cx, y, cz, None)
        m.set(cx, top, cz, MC + "glass")
        for i, (dx, dz) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
            m.set(cx + dx, top, cz + dz, QUARTZ)
            put(m, cx + dx, top + 1, cz + dz, slab("smooth_quartz"))
        for dx in (-1, 1):
            for dz in (-1, 1):
                put(m, cx + dx, top + 1, cz + dz, o.post("up", "pinched", ribs)) if m.get(cx + dx, top, cz + dz) != AIR else None
    return top


# ===================================================================== basilica
def basilica():
    """Law court and exchange after the Basilica Ulpia: nave between two rows of coloured columns, clerestory, coffered
    ceiling, apse with half dome and tribunal, porch of six columns under a gilded pediment."""
    W, D = 23, 39
    m = Model(W, 30, D)
    x0, x1, az, fz, n0, n1, cx = 1, 21, 8, 32, 6, 16, 11
    AH, NH = 7, 14                                                     # wall height of aisles and nave
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(0, 0, az - 1, W - 1, 0, D - 1, STONE)
    m.fill(x0, 0, az, x1, 0, fz, MC + "polished_andesite")
    for x in range(x0, x1 + 1):
        for z in range(az, fz + 1):
            if (x + z) % 2:
                m.set(x, 0, z, MARBLE)
    # aisles
    painted(m, x0, az, x1, fz, 1, AH, field=PLASTER)
    m.walls(x0, AH, az, x1, AH, fz, QUARTZ)
    d.pilasters(m, x0, az, x1, fz, 2, AH - 1, every=4, trim=GOLD)
    d.plinth_step(m, x0, az, x1, fz, 1)
    for z in range(az + 2, fz, 4):
        for x, f in ((x0, "west"), (x1, "east")):
            arched(m, x, z, 3, 5, f, half=0 if False else 1, mull=False)
    d.cornice(m, x0, az, x1, fz, AH)
    # nave: columns, architrave, upper wall with windows
    for x in (n0, n1):
        for z in range(az + 1, fz):
            for y in range(1, AH):
                m.set(x, y, z, None)
            m.set(x, AH, z, QUARTZ)
            for y in range(AH + 1, NH + 1):
                m.set(x, y, z, QUARTZ if y == NH else RED if y == AH + 1 else OCHRE if y == NH - 1 else PLASTER)
        for i, z in enumerate(range(az + 2, fz, 2)):
            o.shaft(m, x, z, 1, AH - 1, PORPHYRY if i % 2 else GRANITE, GOLD if i % 2 else QUARTZ)
        for z in range(az + 3, fz, 4):
            f = "west" if x == n0 else "east"
            arched(m, x, z, AH + 4, NH - 2, f, half=1, mull=False)
            for zz in (z - 2, z + 2):
                if az < zz < fz:
                    o.shaft(m, x, zz, AH + 1, NH - 1, QUARTZ, GOLD, "squarepillar")
    for z in (az, fz):
        for x in range(n0, n1 + 1):
            for y in range(AH + 1, NH + 1):
                m.set(x, y, z, QUARTZ if y == NH else RED if y == AH + 1 else OCHRE if y == NH - 1 else PLASTER)
        for x in (n0, n1):
            o.shaft(m, x, z, AH + 1, NH - 1, QUARTZ, GOLD, "squarepillar")
    d.cornice(m, n0, az, n1, fz, NH)
    mosaic(m, n0 + 1, az + 1, n1 - 1, fz - 1, dot=PORPHYRY)
    coffers(m, n0 + 1, az + 1, n1 - 1, fz - 1, NH - 1)
    for x in list(range(x0 + 1, n0)) + list(range(n1 + 1, x1)):        # flat wooden ceiling of the aisles
        for z in range(az + 1, fz):
            m.set(x, AH, z, WOOD)
    for z in range(az + 4, fz, 6):
        for x in (3, 19):
            m.set(x, AH - 1, z, d.lantern())
        for x in (cx - 3, cx + 3):
            m.set(x, NH - 1, z, None); m.set(x, NH - 2, z, d.lantern()); m.set(x, NH - 1, z, MC + "chain[axis=y,waterlogged=false]")
        m.set(cx, NH - 1, z, d.lantern())
    # roofs
    o.shed(m, x0 - 1, az - 1, n0 - 1, fz + 1, AH + 1, "east"); o.shed(m, n1 + 1, az - 1, x1 + 1, fz + 1, AH + 1, "west")
    for x in range(x0, n0):                                            # gables of the aisle roofs
        for xx in (x, W - 1 - x):
            for z in (az, fz):
                for y in range(AH + 1, AH + 1 + (x - x0 + 1) // 2):
                    m.set(xx, y, z, PLASTER)
    d.gable_roof(m, n0, az, n1, fz, NH + 1, axis="z", overhang=1)
    d.pediment(m, n0, n1, fz, NH + 1); d.pediment(m, n0, n1, az, NH + 1, facing="north", relief=False)
    # apse with half dome: judge's seat under a gilded statue
    r = 5
    for z in range(az - r - 1, az + 1):
        for x in range(cx - r - 1, cx + r + 2):
            q = math.hypot(x - cx, z - az)
            if q > r + 0.5:
                continue
            m.set(x, 0, z, STONE if q > r - 0.5 else PORPHYRY if int(q) % 2 else MARBLE)
            for y in range(1, 9):
                if q > r - 0.5 and z < az:
                    m.set(x, y, z, STONE if y == 1 else RED if y == 2 else QUARTZ if y == 8 else PLASTER)
                elif q <= r - 0.5:
                    m.set(x, y, z, slab("smooth_quartz", "bottom") if y == 1 else None)
            for y in range(0, r + 1):
                e = math.sqrt(q * q + y * y)
                if r - 0.5 < e <= r + 0.5 and z < az:
                    m.set(x, 8 + y, z, BRONZE if y else QUARTZ)
                elif r - 1.5 < e <= r - 0.5 and y and z < az:
                    m.set(x, 8 + y, z, GOLD if (int(math.degrees(math.atan2(z - az, x - cx))) // 18 + y) % 3 == 0 else QUARTZ)
                elif e <= r - 1.5 and 8 + y < NH and z == az:
                    m.set(x, 8 + y, z, None)
    for x in range(cx - 4, cx + 5):
        for y in range(1, 9):
            m.set(x, y, az, None)
    for x in (cx - 5, cx + 5):
        o.shaft(m, x, az, 1, 7, PORPHYRY, GOLD); m.set(x, 8, az, QUARTZ)
    for x in range(cx - 4, cx + 5):
        m.set(x, 1, az, slab("smooth_quartz", "bottom"))
    for x in (cx - 3, cx, cx + 3):                                     # windows in the apse
        z = az - int(round(math.sqrt(r * r - (x - cx) ** 2)))
        for y in (4, 5, 6):
            m.set(x, y, z, PANE)
    m.fill(cx - 1, 1, az - 4, cx + 1, 1, az - 4, QUARTZ) if False else None
    m.set(cx, 1, az - 4, MC + "chiseled_quartz_block"); m.set(cx, 2, az - 4, GOLD); m.set(cx, 3, az - 4, STATUE.format("south"))
    m.set(cx, 1, az - 3, stairs("quartz", "north")); m.set(cx - 1, 1, az - 3, QUARTZ); m.set(cx + 1, 1, az - 3, QUARTZ)
    m.set(cx, 1, az - 1, MC + "lectern[facing=north,has_book=false,powered=false]")
    for s in (-1, 1):
        d.brazier(m, cx + 3 * s, 1, az - 2)
        for z in range(az + 2, az + 7, 2):
            m.set(cx + 3 * s, 1, z, stairs("dark_oak", "west" if s < 0 else "east"))
    # statues, banners and money changers in the aisles
    for i, z in enumerate(range(az + 2, fz - 1, 4)):
        for x, f in ((x0 + 1, "east"), (x1 - 1, "west")):
            if i % 2 == 0:
                m.set(x, 1, z + 2, MC + "chiseled_quartz_block"); m.set(x, 2, z + 2, STATUE.format(f))
            else:
                m.set(x, 1, z + 2, BARREL); m.set(x, 2, z + 2, [JAR, URN, POT][i % 3])
    for z in range(az + 5, fz, 8):
        for x, f in ((n0 + 1, "east"), (n1 - 1, "west")):
            m.set(x, AH + 2, z, f"{MC}red_wall_banner[facing={f}]")
    # front: doors, porch with six columns on two steps
    pz = 36
    m.fill(x0 + 1, 0, fz + 1, x1 - 1, 0, pz + 1, MARBLE)
    m.fill(0, 0, pz + 2, W - 1, 0, D - 1, STONE)
    for x in (cx - 5, cx + 4):
        for y in (1, 2, 3):
            m.set(x, y, fz, None); m.set(x + 1, y, fz, None)
        door(m, x, 1, fz, hinge="left"); door(m, x + 1, 1, fz, hinge="right"); m.set(x, 3, fz, QUARTZ); m.set(x + 1, 3, fz, QUARTZ)
    for x in range(cx - 1, cx + 2):
        for y in range(1, 5):
            m.set(x, y, fz, None)
        m.set(x, 5, fz, QUARTZ)
    m.set(cx - 1, 4, fz, stairs("quartz", "west", "top")); m.set(cx + 1, 4, fz, stairs("quartz", "east", "top"))
    for x in (cx - 2, cx + 2):
        o.shaft(m, x, fz, 1, 5, PORPHYRY, GOLD, "squarepillar")
    p0, p1 = cx - 8, cx + 8
    for i, x in enumerate((p0, p0 + 3, p0 + 6, p1 - 6, p1 - 3, p1)):
        o.shaft(m, x, pz, 1, AH, PORPHYRY, GOLD)
    d.entablature(m, p0, fz + 1, p1, pz, AH + 1)
    for x in range(p0, p1 + 1):
        for z in range(fz + 1, pz):
            if m.get(x, AH + 1, z) != AIR:
                put(m, x, AH, z, o.panel("coffer", "north", "top", False, QUARTZ))
    d.gable_roof(m, p0, fz + 2, p1, pz, AH + 3, axis="z", overhang=1)
    d.pediment(m, p0, p1, pz, AH + 3)
    for y in range(AH + 1, NH):                                        # wall between porch roof and nave gable stays plain marble
        for x in range(n0, n1 + 1):
            if m.get(x, y, fz) == RED:
                m.set(x, y, fz, QUARTZ)
    for x in (cx - 4, cx + 4):
        sconce(m, x + (1 if x > cx else -1) * 3, 3, fz + 1, "south"); d.brazier(m, x + (4 if x > cx else -4), 1, pz + 1) if False else None
    for x in (p0 - 2, p1 + 2):
        pedestal(m, x, 1, pz, "south")
    return m


# ===================================================================== thermae
def thermae():
    """Imperial baths: porticoed exercise court with swimming pool, high cold hall with thermal windows, domed hot hall at
    the back, warm room and changing room in the wings."""
    W, D = 33, 35
    m = Model(W, 26, D)
    x0, x1, z0, z1, cx = 1, 31, 1, 33, 16
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    H, bz = 7, 21                                                      # wing walls, front of the main block
    wings(m, x0, x1, z0, bz, H)
    hot_hall(m, cx, 7, 6, H)
    cold_hall(m, cx, 13, bz, H + 4)
    court(m, x0, x1, bz, z1, cx)
    return m


def wings(m, x0, x1, z0, z1, H):
    for (a, b, side) in ((x0, 9, -1), (23, x1, 1)):
        out, inn = (a, b) if side < 0 else (b, a)
        painted(m, a, z0, b, z1, 1, H)
        m.walls(a, H, z0, b, H, z1, QUARTZ)
        d.pilasters(m, a, z0, b, z1, 2, H - 1, every=4, trim=GOLD)
        d.plinth_step(m, a, z0, b, z1, 1)
        mid = 11
        for y in range(1, H):                                          # partition with an arch
            m.fill(a + 1, y, mid, b - 1, y, mid, STONE if y == 1 else RED if y == 2 else PLASTER)
        c = (a + b) // 2
        m.fill(c - 1, 1, mid, c + 1, 3, mid, None); m.set(c - 1, 3, mid, stairs("quartz", "west", "top")); m.set(c + 1, 3, mid, stairs("quartz", "east", "top"))
        for z in (4, 8, 15, 18) if False else (3, 7, 15, 19):
            arched(m, out, z, 3, 5, "west" if side < 0 else "east", half=1, mull=False)
        arched(m, c, z0, 3, 5, "north", half=1, mull=False)
        m.fill(a + 1, H, z0 + 1, b - 1, H, z1 - 1, WOOD)
        mosaic(m, a + 1, z0 + 1, b - 1, mid - 1, border=MC + "cyan_terracotta", dot=AZURE); mosaic(m, a + 1, mid + 1, b - 1, z1 - 1, border=MC + "cyan_terracotta", dot=AZURE)
        for z in (3, 8, 14, 19):
            m.set(c, H - 1, z, d.lantern())
        d.cornice(m, a, z0, b, z1, H)
        d.hip_roof(m, a, z0, b, z1, H + 1)
    # west wing: changing room (front) with benches and clothes niches, massage room (back)
    for z in range(13, 21):
        m.set(2, 1, z, stairs("dark_oak", "west")); put(m, 2, 3, z, f"{SU}item_shelf[facing=east]") if m.get(1, 3, z) != PANE else None
    for x in (4, 6):
        m.set(x, 1, 16, stairs("quartz", "west" if x == 4 else "east"))
    for z in (4, 7):
        m.set(4, 1, z, slab("smooth_quartz")); m.set(5, 1, z, slab("smooth_quartz")); m.set(6, 1, z, MC + "white_carpet")
        m.set(2, 1, z, URN); m.set(8, 1, z, JAR) if False else None
    m.set(2, 1, 2, BARREL); m.set(8, 1, 2, POT); m.set(2, 1, 9, MC + "chiseled_quartz_block"); m.set(2, 2, 9, STATUE.format("east"))
    # east wing: warm pool (front), sweating room with fire (back)
    m.fill(25, 0, 14, 29, 0, 19, QUARTZ); m.fill(26, 0, 15, 28, 0, 18, WATER)
    for x in range(25, 30):
        for z in range(14, 20):
            if x in (25, 29) or z in (14, 19):
                m.set(x, 1, z, slab("smooth_quartz"))
    m.set(27, 1, 14, None); m.set(25, 1, 17, None)
    m.set(27, 0, 6, STONE); m.set(27, 1, 6, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m.set(27 + dx, 1, 6 + dz, MC + "iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]") if False else m.set(27 + dx, 1, 6 + dz, slab("stone_brick"))
    for z in range(2, 11, 2):
        m.set(30, 1, z, stairs("quartz", "east"))
    m.set(24, 1, 2, MC + "water_cauldron[level=3]"); m.set(24, 1, 10, URN)


def hot_hall(m, cx, cz, r, H):
    """Caldarium: round hall with marble columns, hot pool and bronze dome; furnaces in the corners behind it."""
    top = H + 2
    for x in range(cx - r - 1, cx + r + 2):
        for z in range(cz - r - 1, cz + r + 2):
            q = math.hypot(x - cx, z - cz)
            if q > r + 0.5:
                continue
            wall = q > r - 0.5
            m.set(x, 0, z, STONE if wall else MC + "cyan_terracotta" if 4.4 < q else MARBLE if (x + z) % 2 else MC + "polished_diorite")
            for y in range(1, top + 1):
                m.set(x, y, z, (STONE if y == 1 else RED if y == 2 else QUARTZ if y in (H, top) else OCHRE if y == H - 1 else PLASTER) if wall else None)
            if q <= 3.6:
                m.set(x, 0, z, QUARTZ if q > 2.7 else WATER)
                if q > 2.7:
                    m.set(x, 1, z, slab("smooth_quartz"))
    m.set(cx, 1, cz + 3, None); m.set(cx, 1, cz - 3, None)
    for dx, dz in ((1, 1), (-1, -1)):
        m.set(cx + dx, 0, cz + dz, MC + "magma_block")
    for x, z, f in ((cx, cz - r, "north"),):
        arched(m, x, z, 3, 5, f, half=1, mull=False)
    for dx in (-4, 4):                                                 # columns with statues between them
        for dz in (-3, 3):
            o.shaft(m, cx + dx, cz + dz, 1, H, PORPHYRY, GOLD)
    for x, f in ((cx - 5, "east"), (cx + 5, "west")):
        m.set(x, 1, cz, MC + "chiseled_quartz_block"); m.set(x, 2, cz, STATUE.format(f))
    for dx, dz, f in ((-3, -5, "south"), (3, -5, "south"), (-5, 2, "east"), (5, 2, "west")):
        sconce(m, cx + dx, 4, cz + dz, f)
    for a in range(0, 360, 45):                                        # little windows under the dome
        x, z = cx + int(round(r * math.cos(math.radians(a + 22.5)))), cz + int(round(r * math.sin(math.radians(a + 22.5))))
        m.set(x, H + 1, z, PANE)
    for x in range(cx - r - 2, cx + r + 3):                            # marble ring under the dome
        for z in range(cz - r - 2, cz + r + 3):
            q = math.hypot(x - cx, z - cz)
            if r + 0.5 < q <= r + 1.4:
                put(m, x, top, z, slab("smooth_quartz", "top"))
    round_dome(m, cx, cz, r, top + 1)
    for s in (-1, 1):                                                  # furnaces with chimneys in the corners at the back
        x = cx + 6 * s
        m.set(x, 0, 1, STONE); m.set(x, 1, 1, MC + "furnace[facing=north,lit=true]")
        for y in range(2, 13):
            m.set(x, y, 1, BRICK if y > 2 else MC + "blast_furnace[facing=north,lit=true]")
        m.set(x, 13, 1, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        m.fill(x, 1, 2, x, H, 2, BRICK)


def cold_hall(m, cx, z0, z1, NH):
    """Frigidarium: the highest room, with cold pool, coffered ceiling and large thermal windows to the south."""
    a, b = cx - 7, cx + 7                                              # shares its side walls with the wings
    for z in range(z0, z1 + 1):
        for x in range(a, b + 1):
            edge = x in (a, b) or z in (z0, z1)
            if not edge:
                for y in range(1, NH + 1):
                    m.set(x, y, z, None)
                m.set(x, 0, z, MARBLE if (x + z) % 2 else AZURE)
            else:
                for y in range(1, NH + 1):
                    m.set(x, y, z, STONE if y == 1 else RED if y in (2, 8) else QUARTZ if y in (7, NH) else OCHRE if y == NH - 1 else PLASTER)
    for x in (a, b):
        for z in (z0, z1):
            o.shaft(m, x, z, 2, 6, QUARTZ, GOLD, "squarepillar"); o.shaft(m, x, z, 8, NH - 1, QUARTZ, GOLD, "squarepillar")
        z = (z0 + z1) // 2                                             # arches into the wings
        m.fill(x, 1, z - 1, x, 4, z + 1, None)
        m.set(x, 4, z - 1, stairs("quartz", "north", "top")); m.set(x, 4, z + 1, stairs("quartz", "south", "top"))
        m.set(x, 0, z - 1, MARBLE); m.set(x, 0, z, MARBLE); m.set(x, 0, z + 1, MARBLE)
    m.fill(cx - 1, 1, z0 - 1, cx + 1, 4, z0, None)                     # arch into the hot hall
    m.set(cx - 1, 4, z0, stairs("quartz", "west", "top")); m.set(cx + 1, 4, z0, stairs("quartz", "east", "top"))
    m.fill(cx - 1, 0, z0 - 1, cx + 1, 0, z0, MARBLE)
    for x in (cx - 1, cx, cx + 1):                                     # main door
        for y in range(1, 5):
            m.set(x, y, z1, None)
    m.set(cx - 1, 4, z1, stairs("quartz", "west", "top")); m.set(cx + 1, 4, z1, stairs("quartz", "east", "top"))
    for x in (cx - 5, cx, cx + 5) if False else (cx - 4, cx, cx + 4):
        arched(m, x, z1, 9, 9, "south", half=1, mull=False)
        arched(m, x, z0, 9, 9, "north", half=1, mull=False) if abs(x - cx) > 0 else None
    # pool with four columns
    zm = (z0 + z1) // 2
    m.fill(cx - 4, 0, zm - 2, cx + 4, 0, zm + 2, QUARTZ); m.fill(cx - 3, 0, zm - 1, cx + 3, 0, zm + 1, WATER)
    for x in range(cx - 4, cx + 5):
        for z in range(zm - 2, zm + 3):
            if x in (cx - 4, cx + 4) or z in (zm - 2, zm + 2):
                m.set(x, 1, z, slab("smooth_quartz"))
    m.set(cx - 4, 1, zm, None); m.set(cx + 4, 1, zm, None)
    for x in (cx - 5, cx + 5):
        for z in (z0 + 1, z1 - 1):
            o.shaft(m, x, z, 1, NH - 2, PORPHYRY, GOLD)
    for x in (cx - 3, cx + 3):
        m.set(x, 1, z0 + 1, MC + "chiseled_quartz_block"); m.set(x, 2, z0 + 1, STATUE.format("south"))
    coffers(m, a + 1, z0 + 1, b - 1, z1 - 1, NH - 1)
    for x in (cx - 4, cx - 2, cx + 2, cx + 4):
        sconce(m, x, 5, z0 + 1, "south"); sconce(m, x, 5, z1 - 1, "north")
    for x in (cx - 5, cx, cx + 5):
        m.set(x, NH - 1, zm, d.lantern())
    d.cornice(m, a, z0, b, z1, NH)
    d.gable_roof(m, a, z0, b, z1, NH + 1, axis="x", overhang=1)
    for x, s in ((a, -1), (b, 1)):                                     # closed gables west and east
        for i in range(z0, z1 + 1):
            for y in range(NH + 1, NH + 1 + (min(i - z0, z1 - i) + 1) // 2):
                m.set(x, y, i, QUARTZ)


def court(m, x0, x1, bz, z1, cx):
    """Palaestra: portico on three sides, swimming pool, statues of athletes, gate."""
    e, w = 6, x1 - 5                                                   # colonnades
    m.fill(x0, 0, bz + 1, x1, 0, z1, MC + "smooth_sandstone")
    for x in range(x0, x1 + 1):
        for z in range(bz + 1, z1 + 1):
            if x <= e - 1 or x >= w + 1 or z <= bz + 3:
                m.set(x, 0, z, MARBLE if (x + z) % 2 else MC + "polished_diorite")
    for y in range(1, 6):
        s = STONE if y == 1 else RED if y == 2 else QUARTZ if y == 5 else PLASTER
        for z in range(bz + 1, z1 + 1):
            m.set(x0, y, z, s); m.set(x1, y, z, s)
        for x in list(range(x0, e)) + list(range(w + 1, x1 + 1)):
            m.set(x, y, z1, s)
        for x in range(e, w + 1):
            if y <= 3:
                m.set(x, y, z1, s if y < 3 else slab("smooth_quartz"))
    d.plinth_step(m, x0, bz + 1, x1, z1, 1) if False else None
    for z in range(bz + 3, z1, 4):
        window(m, x0, 3, z, "west", h=2); window(m, x1, 3, z, "east", h=2)
    for x in (3, x1 - 2):
        arched(m, x, z1, 3, 4, "south", half=1, mull=False)
    c0, c1, cz = e - 1, w + 1, bz + 4
    for i, z in enumerate(range(cz, z1, 2)):
        for x in (c0, c1):
            o.shaft(m, x, z, 1, 4, PORPHYRY if i % 2 else QUARTZ, QUARTZ)
    for i, x in enumerate(range(c0, c1 + 1, 2)):
        if abs(x - cx) > 1:
            o.shaft(m, x, cz, 1, 4, PORPHYRY if i % 2 else QUARTZ, QUARTZ)
    m.fill(c0, 5, cz, c1, 5, cz, QUARTZ); m.fill(c0, 5, cz, c0, 5, z1, QUARTZ); m.fill(c1, 5, cz, c1, 5, z1, QUARTZ)
    cells, ghosts = {}, {}
    for x in range(x0 - 1, x1 + 2):
        for z in range(bz + 1, z1 + 2):
            if c0 < x < c1 and z > cz:
                if c0 + 1 < x < c1 - 1 and z > cz + 1:
                    continue
            hole = max(c0 + 1 - x, x - (c1 - 1), cz + 1 - z)
            dd = min(hole, x - (x0 - 1), (x1 + 1) - x)
            (cells if z > bz else ghosts)[(x, z)] = max(0, dd)
    for x in range(x0 - 1, x1 + 2):
        ghosts[(x, bz)] = min(max(c0 + 1 - x, x - (c1 - 1), cz + 1 - bz), x - (x0 - 1), (x1 + 1) - x)
        ghosts[(x, z1 + 2)] = max(0, min(max(c0 + 1 - x, x - (c1 - 1), cz - z1), x - (x0 - 1), (x1 + 1) - x))
    o.tiles(m, cells, 6, ghosts=ghosts)
    for x in list(range(x0, c0 + 1)) + list(range(c1, x1 + 1)):        # south gables of the side arms
        dd = min(max(c0 + 1 - x, x - (c1 - 1)), x - (x0 - 1), (x1 + 1) - x)
        for y in range(6, 6 + dd // 2):
            m.set(x, y, z1, PLASTER)
    for x in range(x0 + 1, x1, 1):
        for z in (bz + 1, bz + 2, bz + 3):
            put(m, x, 5, z, WOOD) if x0 < x < x1 else None
    for z in range(cz, z1):
        for x in list(range(x0 + 1, c0)) + list(range(c1 + 1, x1)):
            put(m, x, 5, z, WOOD)
    for x in (cx - 8, cx + 8):
        m.set(x, 4, bz + 2, d.lantern())
    for z in (cz + 2, z1 - 3):
        m.set(3, 4, z, d.lantern()); m.set(x1 - 2, 4, z, d.lantern())
    for x in (cx - 11, cx - 5, cx + 5, cx + 11):
        pedestal(m, x, 1, bz + 1, "south")
    # swimming pool
    p0, p1, q0, q1 = cx - 5, cx + 5, cz + 2, z1 - 3
    m.fill(p0, 0, q0, p1, 0, q1, QUARTZ); m.fill(p0 + 1, 0, q0 + 1, p1 - 1, 0, q1 - 1, WATER)
    for x in range(p0, p1 + 1):
        for z in range(q0, q1 + 1):
            if x in (p0, p1) or z in (q0, q1):
                m.set(x, 1, z, slab("smooth_quartz"))
    m.set(cx, 1, q0, None); m.set(cx, 1, q1, None)
    for x in (p0, p1):
        for z in (q0, q1):
            pedestal(m, x, 1, z, "south")
    for x in (cx - 8, cx + 8):
        tree(m, x, cz + 4)
    # gate
    for x in range(cx - 2, cx + 3):
        for y in range(1, 6):
            m.set(x, y, z1, None)
    for s in (-1, 1):
        for x in (cx + 3 * s, cx + 4 * s):
            m.fill(x, 1, z1, x, 6, z1, QUARTZ); m.set(x, 1, z1, STONE)
            o.shaft(m, x, z1 + 1, 1, 6, PORPHYRY, GOLD) if abs(x - cx) == 3 else None
        m.set(cx + 4 * s, 4, z1 + 1, o.panel("roundel", "south", mat=GOLD))
        m.set(cx + 2 * s, 6, z1, stairs("quartz", "east" if s > 0 else "west", "top"))
    m.fill(cx - 4, 7, z1, cx + 4, 7, z1, QUARTZ); m.fill(cx - 4, 7, z1 + 1, cx + 4, 7, z1 + 1, slab("smooth_quartz", "top"))
    for x in range(cx - 1, cx + 2):
        m.set(x, 6, z1, None)
    m.fill(cx - 4, 8, z1, cx + 4, 8, z1, QUARTZ)
    for x in range(cx - 3, cx + 4):
        m.set(x, 8, z1, RED); m.set(x, 8, z1 + 1, o.panel("roundel" if x % 2 else "slot", "south", mat=GOLD))
    m.fill(cx - 4, 9, z1, cx + 4, 9, z1, slab("smooth_quartz")); m.fill(cx - 1, 9, z1, cx + 1, 9, z1, QUARTZ)
    m.set(cx, 10, z1, STATUE.format("south"))
    for x in (cx - 4, cx + 4):
        m.set(x, 9, z1, QUARTZ); m.set(x, 10, z1, URN)


# ===================================================================== moneta (mint)
def moneta():
    """Mint after the Moneta by the Colosseum: porch with four columns, counting hall, forge with striking anvils, vault."""
    W, D = 17, 19
    m = Model(W, 20, D)
    x0, x1, z0, z1, cx = 1, 15, 1, 14, 8
    H = 6
    m.fill(0, 0, 0, W - 1, 0, D - 1, STONE)
    m.fill(x0, 0, z0, x1, 0, z1, MC + "polished_andesite")
    painted(m, x0, z0, x1, z1, 1, H)
    m.walls(x0, H, z0, x1, H, z1, QUARTZ)
    d.pilasters(m, x0, z0, x1, z1, 2, H - 1, every=7)
    for x in (x0, x1):                                                 # strong corners of rusticated stone
        for z in (z0, z1):
            for y in range(1, H):
                m.set(x, y, z, STONE if y % 2 else MC + "chiseled_stone_bricks")
    d.plinth_step(m, x0, z0, x1, z1, 1)
    # vault in the back: thick walls, iron bars, gold up to the ceiling
    vz = 5
    for x in range(x0 + 1, x1):
        for y in range(1, H):
            m.set(x, y, vz, STONE if y in (1, H - 1) or x % 4 == 0 else MC + "polished_andesite")
    for x in (6, 10):
        for z in range(z0 + 1, vz):
            for y in range(1, H):
                m.set(x, y, z, STONE)
    m.set(8, 1, vz, MC + "iron_door[facing=south,half=lower,hinge=left,open=true,powered=false]"); m.set(8, 2, vz, MC + "iron_door[facing=south,half=upper,hinge=left,open=true,powered=false]")
    bars = MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]"
    for x in (3, 4, 12, 13):
        m.set(x, 2, vz, bars); m.set(x, 3, vz, bars)
    for x, n in ((7, 2), (9, 3)):
        for y in range(1, n + 1):
            m.set(x, y, 2, GOLD)
        m.set(x, 1, 3, MC + "chest[facing=%s,type=single,waterlogged=false]" % ("east" if x == 7 else "west"))
    m.set(8, 1, 2, GOLD); m.set(8, 2, 2, STATUE.format("south")); m.set(8, 4, 3, d.lantern()); m.set(8, 5, 3, STONE)
    for x in (2, 3, 4, 5, 11, 12, 13, 14):                             # ore and metal behind bars on both sides
        m.set(x, 1, 2, [MC + "raw_gold_block", BARREL, MC + "raw_iron_block", MC + "chest[facing=south,type=single,waterlogged=false]"][x % 4])
        if x % 2:
            m.set(x, 2, 2, BARREL)
    for a in (2, 13):                                                  # doors to the side stores
        m.set(a, 1, vz, None); m.set(a, 2, vz, None); door(m, a, 1, vz, wood="dark_oak")
    m.set(3, 5, 3, d.lantern()); m.set(13, 5, 3, d.lantern())
    # forge (west) and striking benches (east) in the hall
    mosaic(m, 6, 7, 10, 13, border=BLACK, dot=PORPHYRY)
    for z, b in ((7, "blast_furnace"), (8, "furnace"), (9, "blast_furnace")):
        m.set(2, 1, z, MC + b + "[facing=east,lit=true]"); m.set(2, 2, z, BRICK); m.set(2, 3, z, BRICK if z == 8 else stairs("brick", "west"))
    for y in range(3, 13):
        m.set(2, y, 8, BRICK)
    m.set(2, 13, 8, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    m.set(2, 1, 11, MC + "water_cauldron[level=3]"); m.set(2, 1, 12, MC + "smithing_table")
    for z in (7, 9, 11):
        m.set(12, 1, z, MC + "anvil[facing=north]"); m.set(14, 1, z, stairs("dark_oak", "east")) if False else m.set(14, 1, z, [BARREL, MC + "smooth_stone", GOLD][z % 3])
        m.set(14, 2, z, [SU + "urn[treasure=false,waterlogged=false]", JAR, MC + "light_weighted_pressure_plate[power=0]"][(z + 1) % 3])
    for x in (5, 11):                                                  # counting tables by the entrance
        m.set(x, 1, 12, stairs("quartz", "north", "top")); m.set(x + (-1 if x < cx else 1), 1, 12, stairs("quartz", "north", "top"))
        m.set(x, 2, 12, MC + "light_weighted_pressure_plate[power=0]")
    for x in (5, 11):
        for z in (7, 10):
            o.shaft(m, x, z, 1, H - 1, PORPHYRY, GOLD)
    for z in (7, 9, 12):
        window(m, x0, 3, z, "west", h=2) if z != 9 else None
        window(m, x1, 3, z, "east", h=2)
    for z in range(z0 + 1, z1):
        for x in range(x0 + 1, x1):
            m.set(x, H, z, WOOD)
    m.set(cx, H - 1, 9, d.lantern()); m.set(4, H - 1, 10, d.lantern()); m.set(12, H - 1, 10, d.lantern())
    # door and porch
    for x in (cx - 1, cx, cx + 1):
        for y in range(1, 5):
            m.set(x, y, z1, None)
    m.set(cx - 1, 4, z1, stairs("quartz", "west", "top")); m.set(cx + 1, 4, z1, stairs("quartz", "east", "top")); m.set(cx, 5, z1, GOLD)
    for x in (cx - 1, cx, cx + 1):
        m.set(x, 1, z1 + 1, None)
    p0, p1, pz = 2, 14, 17
    m.fill(p0 - 1, 0, z1 + 1, p1 + 1, 0, pz, MARBLE)
    for x in (p0, p0 + 4, p1 - 4, p1):
        o.shaft(m, x, pz, 1, H, PORPHYRY, GOLD)
    d.entablature(m, p0, z1 + 1, p1, pz, H + 1)
    d.cornice(m, x0, z0, x1, z1, H)
    d.gable_roof(m, x0, z0, x1, pz, H + 3, axis="z", overhang=1, gable=None)
    for x in range(x0, x1 + 1):                                        # the walls go up to the roof
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                for y in (H + 1, H + 2):
                    put(m, x, y, z, OCHRE if y == H + 1 else QUARTZ)
    d.pediment(m, x0, x1, pz, H + 3)
    for x in range(x0, x1 + 1):
        for y in range(H + 3, H + 3 + (min(x - x0, x1 - x) + 1) // 2):
            m.set(x, y, z0, QUARTZ)
    for x in (4, 12):
        sconce(m, x, 3, z1 + 1, "south")
    for x in (p0 + 2, p1 - 2):
        pedestal(m, x, 1, z1 + 1, "south")
    return m
