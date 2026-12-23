"""The palace of the ruler of Rome, after the Domus Flavia on the Palatine: a portico of eight columns over a flight of steps,
a vestibule, a colonnaded court with garden and fountain, and behind it the Aula Regia with the throne in an apse. In the
wings dining hall, bath, study with the map of the empire, treasury, chapel and guard room; above them the private rooms.
Used by gen_roma.py; the city planner gives it an insula of its own beside the forum.
"""
import math
from voxel import Model, stairs, slab, AIR
import details as d
import ornament as o
from urbs import (MC, SU, PLASTER, RED, OCHRE, BLACK, MARBLE, QUARTZ, STONE, PORPHYRY, GRANITE, GOLD, GRASS, WATER, PANE, STATUE, WOOD,
                  JAR, URN, BARREL, BARREL_S, POT, SACK, put, door, sconce, mosaic, cypress, fountain, pedestal, bed, roses)
from civic import arched, coffers, AZURE, BRONZE

W, D, P = 51, 49, 2                                                     # P = height of the podium: floors lie at y = P
C = W // 2
G = P + 1                                                               # first block above the floor
U = P + 7                                                               # floor of the upper storey (block), one walks on U + 1
EAVE = U + 6                                                            # cornice of the wings
XW, XE = 2, W - 3                                                       # outer walls
IW, IE = 13, W - 14                                                     # inner walls of the wings
ZN, ZA, ZV, ZF = 3, 19, 34, 41                                          # back wall, front of the aula, back of the vestibule, front wall
PURPLE, GREEN, NAVY = MC + "purple_terracotta", MC + "green_terracotta", MC + "blue_terracotta"
DARK = MC + "dark_oak_planks"
CARPET = MC + "{}_carpet"
VEIN = MC + "polished_diorite"


def mix(x, y, z, a=MARBLE, b=QUARTZ):
    return b if (x * 7 + y * 13 + z * 5) % 9 == 0 else a


def outer(x, y, z):
    """Face of the outside walls: stone foot, porphyry dado, marble, a gilded frieze under the cornice."""
    if y <= G:
        return STONE
    if y == G + 1:
        return PORPHYRY
    if y == U:
        return QUARTZ
    if y == EAVE - 1:
        return GOLD if (x + z) % 4 == 0 else OCHRE
    if y == EAVE:
        return QUARTZ
    return mix(x, y, z)


def room(m, x0, z0, x1, z1, y0, y1, dado=RED, field=PLASTER, frieze=OCHRE, only=(PLASTER, MARBLE, QUARTZ, STONE, RED, OCHRE, WOOD)):
    """Paints the walls round the inside x0..x1/z0..z1: foot, coloured dado, plaster in panels, frieze."""
    for y in range(y0, y1 + 1):
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, z1 + 2):
                if x0 <= x <= x1 and z0 <= z <= z1 or m.get(x, y, z) not in only:
                    continue
                if x in (XW, XE) or z == ZN or z == ZF:                 # never the outside face
                    continue
                k = (x if z in (z0 - 1, z1 + 1) else z)
                m.set(x, y, z, BLACK if y == y0 else dado if y == y0 + 1 else frieze if y == y1 else (dado if k % 5 == 0 else field))


def line(m, x0, z0, x1, z1, y0, y1, s=PLASTER):
    m.fill(min(x0, x1), y0, min(z0, z1), max(x0, x1), y1, max(z0, z1), s)


def opening(m, x0, x1, z, y0, h, axis="x", key=GOLD):
    """Doorway with a marble frame and a gilded keystone; axis = direction the wall runs in."""
    for a in range(x0 - 1, x1 + 2):
        for y in range(y0, y0 + h + 1):
            inside = x0 <= a <= x1 and y < y0 + h
            p = (a, y, z) if axis == "x" else (z, y, a)
            m.set(*p, None if inside else QUARTZ)
    mid = (x0 + x1) // 2
    m.set(*((mid, y0 + h, z) if axis == "x" else (z, y0 + h, mid)), key)


def rug(m, x0, z0, x1, z1, y, a, b):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if m.get(x, y, z) == AIR:
                m.set(x, y, z, CARPET.format(b if x in (x0, x1) or z in (z0, z1) else a))


def candles(m, x, y, z, n=4):
    put(m, x, y, z, f"{SU}candle_holder[candles={n},face=floor,facing=south,lit=true,waterlogged=false]")


def table(m, cells, y, cloth="white"):
    for x, z in cells:
        m.set(x, y, z, DARK if cloth is None else MC + "dark_oak_slab[type=top,waterlogged=false]")
        if cloth:
            put(m, x, y + 1, z, CARPET.format(cloth))


def chandelier(m, x, y, z, drop=1):
    """Lamp on a chain below the ceiling block at y."""
    for k in range(1, drop + 1):
        m.set(x, y - k, z, MC + "chain[axis=y,waterlogged=false]")
    m.set(x, y - drop - 1, z, d.lantern())


# ------------------------------------------------------------------ the shell

def shell(m):
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(0, 0, ZF - 1, W - 1, 0, D - 1, STONE)
    # podium with a marble edge
    m.fill(XW - 1, 0, ZN - 1, XE + 1, P - 1, ZF + 1, STONE)
    m.fill(XW, P, ZN, XE, P, ZF, MARBLE)
    d.ring(m, XW, ZN, XE, ZF, P - 1, lambda f: stairs("quartz", d.OPP[f]))
    for x, z in ((XW - 1, ZN - 1), (XE + 1, ZN - 1), (XW - 1, ZF + 1), (XE + 1, ZF + 1)):
        m.set(x, P - 1, z, slab("smooth_quartz"))
    # outside walls of the wings and the back, two storeys
    for x0, x1 in ((XW, IW), (IE, XE)):
        for y in range(G, EAVE + 1):
            for x in range(x0, x1 + 1):
                for z in range(ZN, ZF + 1):
                    if x in (x0, x1) or z in (ZN, ZF):
                        m.set(x, y, z, outer(x, y, z) if x in (XW, XE) or z in (ZN, ZF) else PLASTER if y not in (U, EAVE) else QUARTZ)
        for x in range(x0 + 1, x1):                                     # floors and ceilings
            for z in range(ZN + 1, ZF):
                m.set(x, P, z, MARBLE if (x + z) % 2 else VEIN)
                m.set(x, U, z, DARK if (x + z) % 5 else WOOD)
                m.set(x, EAVE, z, DARK)
        d.cornice(m, x0, ZN, x1, ZF, EAVE)
    # pilasters over both storeys on the outside
    for z in range(ZN, ZF + 1):
        if (z - ZN) % 6 == 1 or z in (ZN, ZF):
            for x in (XW, XE):
                o.shaft(m, x, z, G, U - 1, kind="squarepillar"); o.shaft(m, x, z, U + 1, EAVE - 1, kind="squarepillar")
    for x in list(range(XW, IW + 1)) + list(range(IE, XE + 1)):
        for z in (ZN, ZF):
            if x in (XW, IW, IE, XE) or x in (XW + 5, XW + 6, XE - 5, XE - 6) and False:
                o.shaft(m, x, z, G, U - 1, kind="squarepillar"); o.shaft(m, x, z, U + 1, EAVE - 1, kind="squarepillar")
    # windows: arched below, a pair above
    for z in range(ZN + 4, ZF - 2, 6):
        for x, f in ((XW, "west"), (XE, "east")):
            arched(m, x, z, G + 2, G + 3, f, half=1, mull=False)
            for zz in (z - 1, z + 1):
                d.window(m, x, U + 2, zz, f, h=2)
    for x in (XW + 3, XW + 8, XE - 8, XE - 3):
        for z, f in ((ZN, "north"), (ZF, "south")):
            arched(m, x, z, G + 2, G + 3, f, half=1, mull=False)
            d.window(m, x, U + 2, z, f, h=2)
    for x0, x1 in ((XW, IW), (IE, XE)):
        o.hipped(m, x0, ZN, x1, ZF, EAVE + 1)


# ------------------------------------------------------------------ front, vestibule, court

def front(m):
    """Portico of eight porphyry columns with a gilded pediment over a broad flight of steps."""
    x0, x1, zc = IW, IE, 45
    m.fill(x0 - 1, 0, ZF + 1, x1 + 1, P - 1, zc + 1, STONE)
    m.fill(x0 - 1, P, ZF + 1, x1 + 1, P, zc, MARBLE)
    for x in range(x0 + 1, x1):
        for z in range(ZF + 1, zc):
            if (x + z) % 2:
                m.set(x, P, z, VEIN)
    for i, z in enumerate((zc + 1, zc + 2)):                            # steps between two cheeks with statues
        for x in range(x0 + 1, x1):
            m.set(x, P - i, z, stairs("quartz", "north"))
            for y in range(0, P - i):
                m.set(x, y, z, STONE)
    for x in (x0 - 1, x0, x1, x1 + 1):
        for z in (zc + 1, zc + 2):
            for y in range(1, P + 1):
                m.set(x, y, z, QUARTZ if y == P else MARBLE)
    for x in (x0, x1):
        m.set(x, P + 1, zc + 1, GOLD); m.set(x, P + 2, zc + 1, STATUE.format("south"))
        d.brazier(m, x, P + 1, zc + 2) if False else None
    for x in (x0 - 1, x1 + 1):
        d.brazier(m, x, P + 1, zc + 2)
    for z in range(zc + 3, D):
        for x in range(C - 3, C + 4):
            m.set(x, 0, z, GOLD if x == C else MC + "polished_andesite" if abs(x - C) < 3 else PORPHYRY)
    top = G + 8                                                         # architrave
    for x in (x0 + 1, x0 + 4, x0 + 7, x0 + 10, x1 - 10, x1 - 7, x1 - 4, x1 - 1):
        o.shaft(m, x, zc, G, top - 1, PORPHYRY, GOLD)
    for x in (x0 + 1, x1 - 1):
        o.shaft(m, x, ZF + 1, G, top - 1, kind="squarepillar")
    d.entablature(m, x0 + 1, ZF + 1, x1 - 1, zc, top)
    for x in range(x0 + 2, x1 - 1):
        for z in range(ZF + 1, zc):
            m.set(x, top, z, RED); put(m, x, top - 1, z, o.panel("coffer", "north", "top", False, GOLD if x % 4 == 1 and z % 2 else QUARTZ))
    for x in range(x0 + 4, x1, 5):
        m.set(x, top - 1, ZF + 2, d.lantern())
    m.gable = d.gable_roof(m, x0 + 1, ZF - 5, x1 - 1, zc, top + 2, axis="z", overhang=1)
    d.pediment(m, x0 + 1, x1 - 1, zc, top + 2)
    # front wall of the vestibule: three doors under a frieze
    for x in range(x0 + 1, x1):
        for y in range(G, top):
            m.set(x, y, ZF, STONE if y == G else PORPHYRY if y == G + 1 else GOLD if y == top - 1 and x % 4 == 1 else OCHRE if y == top - 1 else mix(x, y, ZF))
    for x in range(x0 + 1, x1):
        for y in range(top, top + 6):
            m.set(x, y, ZF, None) if False else None
    opening(m, C - 1, C + 1, ZF, G, 5)
    for x in (C - 7, C + 7):
        opening(m, x, x, ZF, G, 3, key=QUARTZ); door(m, x, G, ZF); m.set(x, G + 2, ZF, QUARTZ)
    for x in (C - 4, C + 4):
        o.shaft(m, x, ZF, G, top - 2, kind="squarepillar"); m.set(x, G, ZF + 1, MC + "chiseled_quartz_block"); m.set(x, G + 1, ZF + 1, STATUE.format("south"))
    for x in (C - 2, C + 2):
        sconce(m, x, G + 3, ZF + 1, "south")
    for x in (C - 10, C + 10):
        m.set(x, G + 5, ZF + 1, MC + "red_wall_banner[facing=south]")


def vestibule(m):
    x0, x1, top = IW + 1, IE - 1, G + 7
    for x in range(x0, x1 + 1):
        for z in range(ZV, ZF):
            m.set(x, P, z, MARBLE)
            for y in range(G, top):
                m.set(x, y, z, None)
            m.set(x, top, z, PURPLE); m.set(x, top + 1, z, STONE)
        for y in range(G, top + 1):
            m.set(x, y, ZV, QUARTZ if y == top else BLACK if y == G else RED if y == G + 1 else OCHRE if y == top - 1 else PLASTER)
    mosaic(m, x0 + 1, ZV + 1, x1 - 1, ZF - 1, y=P, dot=PORPHYRY)
    for x in range(x0, x1 + 1):
        for z in range(ZV + 1, ZF):
            put(m, x, top - 1, z, o.panel("coffer", "north", "top", False, GOLD if (x + z) % 4 == 0 else QUARTZ))
    for x in (C - 8, C - 4, C + 4, C + 8):
        for z in (ZV + 2, ZF - 2):
            m.set(x, top - 1, z, None); o.shaft(m, x, z, G, top - 1, GRANITE, GOLD)
    for x in (C - 6, C + 6):
        m.set(x, top - 1, ZV + 3, None); m.set(x, top - 1, ZV + 3, MC + "chain[axis=y,waterlogged=false]"); m.set(x, top - 2, ZV + 3, d.lantern())
    m.set(C, top - 1, ZV + 3, MC + "chain[axis=y,waterlogged=false]"); m.set(C, top - 2, ZV + 3, d.lantern())
    opening(m, C - 1, C + 1, ZV, G, 4)
    for x in (C - 6, C + 6):
        m.set(x, G, ZV + 1, MC + "chiseled_quartz_block"); m.set(x, G + 1, ZV + 1, GOLD); m.set(x, G + 2, ZV + 1, STATUE.format("south"))
    rug(m, C - 1, ZV + 1, C + 1, ZF - 1, G, "red", "red")
    for x, z, f in ((x0, ZF - 3, "east"), (x1, ZF - 3, "west")):
        m.set(x, G, z, stairs("dark_oak", d.OPP[f])); m.set(x, G, z - 2, URN); m.set(x, G, z + 1, POT)


def court(m):
    """Peristyle: walks behind white columns on all four sides, in the middle a garden with a long pool and a fountain."""
    x0, x1, z0, z1 = IW + 1, IE - 1, ZA + 1, ZV - 1
    top = G + 5                                                         # architrave of the colonnade
    cx0, cx1, cz0, cz1 = x0 + 3, x1 - 3, z0 + 2, z1 - 2
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            walk = not (cx0 < x < cx1 and cz0 < z < cz1)
            m.set(x, P, z, (MARBLE if (x + z) % 2 else PORPHYRY if (x - x0) % 4 == 0 else VEIN) if walk else GRASS)
            m.set(x, 0, z, STONE); m.set(x, 1, z, STONE if walk else MC + "dirt")
            for y in range(G, EAVE + 8):
                m.set(x, y, z, None)
    ring_ = [(x, z) for x in range(cx0, cx1 + 1) for z in (cz0, cz1)] + [(x, z) for z in range(cz0 + 1, cz1) for x in (cx0, cx1)]
    for x, z in ring_:
        m.set(x, top, z, QUARTZ)
    for x in range(cx0, cx1 + 1, 4):
        for z in (cz0, cz1):
            o.shaft(m, x, z, G, top - 1, MARBLE, GOLD)
    for z in range(cz0, cz1 + 1, 3):
        for x in (cx0, cx1):
            o.shaft(m, x, z, G, top - 1, MARBLE, GOLD)
    # tiled roof of the walks, falling towards the garden
    cells = {}
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            k = max(cx0 - x, x - cx1, cz0 - z, z - cz1)
            if k >= -1:
                cells[(x, z)] = k + 1
    o.tiles(m, cells, top + 1)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if max(cx0 - x, x - cx1, cz0 - z, z - cz1) > 0:
                put(m, x, top, z, WOOD)
    for x in range(x0 + 3, x1, 4):
        for z in (z0, z1):
            m.set(x, top - 1, z, d.lantern())
    for z in (z0 + 5, z1 - 5):
        for x in (x0 + 1, x1 - 1):
            m.set(x, top - 1, z, d.lantern())
    # garden
    for x in range(C - 5, C + 6):
        for z in range(ZA + 6, ZV - 5):
            rim = x in (C - 5, C + 5) or z in (ZA + 6, ZV - 6)
            m.set(x, P, z, QUARTZ if rim else WATER); m.set(x, 1, z, AZURE if not rim else STONE)
    for z in range(ZA + 7, ZV - 6):
        m.set(C, P, z, QUARTZ)
    m.set(C, P, (ZA + ZV) // 2, QUARTZ); m.set(C, G, (ZA + ZV) // 2, MC + "chiseled_quartz_block"); m.set(C, G + 1, (ZA + ZV) // 2, GOLD); m.set(C, G + 2, (ZA + ZV) // 2, STATUE.format("south"))
    for x in (C - 3, C + 3):
        m.set(x, P, (ZA + ZV) // 2, QUARTZ); m.set(x, G, (ZA + ZV) // 2, o.post("up", "turned")); m.set(x, G + 1, (ZA + ZV) // 2, WATER) if False else None
    for x in (cx0 + 1, cx1 - 1):
        for z in range(cz0 + 1, cz1):
            m.set(x, P, z, GRASS)
            put(m, x, G, z, MC + ("rose_bush[half=lower]" if z % 3 == 0 else "oak_leaves[distance=1,persistent=true,waterlogged=false]" if z % 3 == 1 else "white_tulip"))
            if z % 3 == 0:
                put(m, x, G + 1, z, MC + "rose_bush[half=upper]")
    for x in (cx0 + 3, cx1 - 3):
        for z in (cz0 + 1, cz1 - 1):
            for y in range(G, G + 5):
                m.set(x, y, z, MC + "spruce_leaves[distance=1,persistent=true,waterlogged=false]")
    for x in (C - 1, C, C + 1):                                          # a paved way across, round the pool
        for z in list(range(cz0 + 1, ZA + 6)) + list(range(ZV - 5, cz1)):
            m.set(x, P, z, MARBLE); m.set(x, G, z, None)
    for z in range(cz0 + 1, cz1):
        for x in (C - 6, C + 6):
            m.set(x, P, z, MARBLE); m.set(x, G, z, None); m.set(x, G + 1, z, None)
    for x in range(C - 6, C + 7):
        for z in (cz0 + 1, cz1 - 1):
            m.set(x, P, z, MARBLE); m.set(x, G, z, None)
    for x in (C - 6, C + 6):
        m.set(x, G, (ZA + ZV) // 2, stairs("smooth_quartz", "west" if x > C else "east")) if False else None
    # walls of the wings to the court, painted like a garden
    for z in range(z0, z1 + 1):
        for x in (IW, IE):
            for y in range(G, top + 1):
                if m.get(x, y, z) == PLASTER:
                    m.set(x, y, z, BLACK if y == G else RED if y == G + 1 or z % 5 == 0 else OCHRE if y == top else PLASTER)


# ------------------------------------------------------------------ the great hall

def aula(m):
    """Aula Regia: nave of thirteen between coloured columns, clerestory, coffered ceiling in gold and purple, throne in the apse."""
    x0, x1, z0, z1 = IW, IE, ZN, ZA
    n0, n1 = C - 7, C + 7
    AH, NH = G + 7, G + 15
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            m.set(x, P, z, MARBLE if (x + z) % 2 else VEIN)
            for y in range(G, NH + 1):
                m.set(x, y, z, None)
            m.set(x, AH, z, DARK if not n0 < x < n1 else None)
    for x in range(x0 + 1, x1):                                          # back wall and front wall
        for z in (z0, z1):
            nave = n0 <= x <= n1
            for y in range(G, (NH if nave else AH + 1) + 1):
                m.set(x, y, z, outer(x, y, z) if z == z0 and y < EAVE - 1 else QUARTZ if y in (AH, NH) else BLACK if y == G else PORPHYRY if y == G + 1 else OCHRE if y == NH - 1 else PLASTER if z == z1 else mix(x, y, z))
    for x in (n0, n1):                                                   # colonnade, architrave, upper wall with windows
        for z in range(z0 + 1, z1):
            m.set(x, AH, z, QUARTZ)
            for y in range(AH + 1, NH + 1):
                m.set(x, y, z, QUARTZ if y == NH else PURPLE if y == AH + 1 else GOLD if y == NH - 1 and z % 3 == 0 else OCHRE if y == NH - 1 else PLASTER)
        for i, z in enumerate(range(z0 + 3, z1 - 1, 3)):
            o.shaft(m, x, z, G, AH - 1, PORPHYRY if i % 2 else NAVY, GOLD)
        for z in range(z0 + 3, z1 - 1, 4):
            arched(m, x, z, AH + 3, NH - 3, "west" if x == n0 else "east", half=1, mull=False)
    for x in (n0, n1):
        for z in (z0, z1):
            o.shaft(m, x, z, AH + 1, NH - 1, QUARTZ, GOLD, "squarepillar")
    d.cornice(m, n0, z0, n1, z1, NH)
    mosaic(m, n0 + 1, z0 + 4, n1 - 1, z1 - 1, y=P, dot=PORPHYRY)
    coffers(m, n0 + 1, z0 + 1, n1 - 1, z1 - 1, NH - 1, ground=PURPLE)
    o.shed(m, x0 + 1, z0 - 1, n0 - 1, z1, AH + 1, "east"); o.shed(m, n1 + 1, z0 - 1, x1 - 1, z1, AH + 1, "west")
    d.gable_roof(m, n0, z0, n1, z1, NH + 1, axis="z", overhang=1)
    d.pediment(m, n0, n1, z1, NH + 1); d.pediment(m, n0, n1, z0, NH + 1, facing="north", relief=False)
    # doors to the court
    opening(m, C - 2, C + 2, z1, G, 5)
    for x in (C - 10, C + 10):
        opening(m, x, x, z1, G, 3, key=QUARTZ); door(m, x, G, z1); m.set(x, G + 2, z1, QUARTZ)
    for x in range(C - 5, C + 6, 5):                                     # windows above the door
        if x != C:
            arched(m, x, z1, AH + 3, NH - 3, "south", half=1, mull=False)
    m.set(C, AH + 3, z1 + 1, STATUE.format("south")); m.set(C, AH + 2, z1 + 1, QUARTZ)
    # throne: niche with a half dome painted on the back wall, dais of three steps, golden seat below a canopy
    for x in range(C - 5, C + 6):
        for y in range(G, G + 10):
            r = math.hypot(x - C, max(0, y - (G + 5)))
            if r < 4.6:
                m.set(x, y, z0 + 1, GOLD if 3.6 < r else (GOLD if (x + y) % 4 == 0 else PURPLE) if y > G + 5 else MC + "red_terracotta" if (x - C) % 2 else MC + "purple_terracotta")
            elif r < 5.6 and y > G + 1:
                m.set(x, y, z0 + 1, QUARTZ)
    for x in (C - 5, C + 5):
        o.shaft(m, x, z0 + 2, G, G + 5, PORPHYRY, GOLD); m.set(x, G + 6, z0 + 2, GOLD); m.set(x, G + 7, z0 + 2, STATUE.format("south"))
    for i in range(3):                                                   # steps of the dais
        q, zz = 4 - 0 * i, z0 + 7 - i
        for x in range(C - 4, C + 5):
            for z in range(z0 + 2, zz):
                m.set(x, G + i, z, MARBLE if (x + z) % 2 else PORPHYRY) if abs(x - C) <= 4 - i and i < 2 else None
            if abs(x - C) <= 4 - i and i < 2:
                m.set(x, G + i, zz, stairs("quartz", "north"))
        if i < 2:
            for z in range(z0 + 2, zz):
                for x, f in ((C - 5 + i, "east"), (C + 5 - i, "west")):
                    put(m, x, G + i, z, stairs("quartz", f))
    t = G + 2                                                            # one stands on the dais at this height
    m.set(C, t, z0 + 3, stairs("waxed_cut_copper", "north")); m.set(C - 1, t, z0 + 3, GOLD); m.set(C + 1, t, z0 + 3, GOLD)
    for x in (C - 1, C, C + 1):
        m.set(x, t, z0 + 2, GOLD); m.set(x, t + 1, z0 + 2, MC + "purple_wool" if x == C else GOLD); m.set(x, t + 2, z0 + 2, GOLD if x == C else o.post("up", "pinched", GOLD))
    m.set(C, t + 3, z0 + 2, o.pillar("full_pillar", GOLD, "blockypillar"))
    for x in (C - 3, C + 3):
        d.brazier(m, x, t, z0 + 3)
        m.set(x, t + 2, z0 + 2, MC + "purple_wall_banner[facing=south]")
    rug(m, C - 1, z0 + 9, C + 1, z1 - 1, G, "red", "red")
    for x in (C - 1, C, C + 1):
        put(m, x, t, z0 + 4, CARPET.format("red"))
    # benches of the senators, statues and lights in the aisles
    for z in range(z0 + 10, z1 - 1, 2):
        for x, f in ((C - 5, "west"), (C + 5, "east")):
            m.set(x, G, z, stairs("dark_oak", f))
    for i, z in enumerate(range(z0 + 4, z1 - 1, 4)):
        for x, f in ((x0 + 1, "east"), (x1 - 1, "west")):
            m.set(x, G, z, MC + "chiseled_quartz_block"); m.set(x, G + 1, z, STATUE.format(f) if i % 2 == 0 else URN)
            m.set(x + (1 if f == "east" else -1) * 2, AH - 1, z, d.lantern())
            put(m, x, G + 3, z + 2, f"{MC}{'red' if i % 2 else 'purple'}_wall_banner[facing={f}]")
    for z in (z0 + 7, z0 + 12):
        for x in (C - 4, C, C + 4):
            m.set(x, NH - 1, z, MC + "chain[axis=y,waterlogged=false]")
            for k in (2, 3):
                m.set(x, NH - k, z, MC + "chain[axis=y,waterlogged=false]")
            m.set(x, NH - 4, z, d.lantern())


# ------------------------------------------------------------------ rooms in the wings

def partitions(m):
    """Walls across the wings with their doors; doors to court and hall; stairs in both wings."""
    for s, (a, b, inn) in ((-1, (XW + 1, IW - 1, IW)), (1, (IE + 1, XE - 1, IE))):
        for z in (12, 20, 33):
            line(m, a, z, b, z, G, U - 1)
        for z in (12, 25):
            line(m, a, z, b, z, U + 1, EAVE - 1)
        # doors: treasury/kitchen and stair hall to the aisles of the aula, dining hall/bath and guard room/study to the court
        near = inn + s * 2                                               # a column close to the inner wall
        for z in (8, 16):
            opening(m, z, z, inn, G, 2, axis="z", key=GOLD if z == 16 else QUARTZ)
            door(m, inn, G, z, "west" if s < 0 else "east")
        opening(m, 26, 28, inn, G, 4, axis="z")
        opening(m, 37, 37, inn, G, 2, axis="z", key=GOLD); door(m, inn, G, 37, "west" if s < 0 else "east")
        door(m, near, G, 20, "south"); m.set(near, G + 2, 20, QUARTZ); door(m, near, G, 33, "south"); m.set(near, G + 2, 33, QUARTZ)
        for z in (12, 25):
            door(m, near, U + 1, z, "south"); m.set(near, U + 3, z, QUARTZ)
        # stair along the outer wall, two wide
        for w in (0, 1):
            x = (a + 0 + w) if s < 0 else (b - w)
            for i in range(7):
                z = 13 + i
                m.set(x, G + i, z, stairs("quartz", "south"))
                for y in range(G, G + i):
                    m.set(x, y, z, QUARTZ)
                for y in range(G + i + 1, U + 4):
                    m.set(x, y, z, None) if y < EAVE else None
        rail = a + 2 if s < 0 else b - 2
        for z in range(13, 19):
            put(m, rail, U + 1, z, d.fence("dark_oak"))
        put(m, a if s < 0 else b, U + 1, 12, None)


def west(m):
    a, b = XW + 1, IW - 1
    # treasury: vault behind an iron door, coin, silver and the spoils of war
    room(m, a, 4, b, 11, G, U - 1, dado=BLACK, field=STONE, frieze=GOLD)
    for x in range(a, b + 1):
        for z in range(4, 12):
            m.set(x, P, z, BLACK if (x + z) % 2 else GOLD if (x - a) % 4 == 2 and z % 4 == 1 else MC + "polished_blackstone")
    for i, x in enumerate(range(a, b)):
        m.set(x, G, 4, [MC + "chest[facing=south,type=single,waterlogged=false]", GOLD, MC + "gold_block", MC + "chest[facing=south,type=single,waterlogged=false]", MC + "raw_gold_block", BARREL, MC + "chest[facing=south,type=single,waterlogged=false]", MC + "gold_block", GOLD][i % 9])
        if i % 3 == 1:
            m.set(x, G + 1, 4, [URN, MC + "gold_block", POT][i // 3 % 3])
        m.set(x, G + 3, 4, f"{SU}item_shelf[facing=south]")
    for z in range(6, 11):
        m.set(a, G, z, MC + "chest[facing=east,type=single,waterlogged=false]" if z % 2 else MC + "raw_gold_block"); m.set(a, G + 1, z, None if z % 2 else URN)
    for x, z in ((a + 4, 8), (a + 5, 8), (a + 4, 9)):
        m.set(x, G, z, MC + "gold_block")
    m.set(a + 4, G + 1, 8, MC + "bell[attachment=floor,facing=south,powered=false]"); m.set(a + 5, G + 1, 8, URN); m.set(b, G, 5, MC + "anvil[facing=west]"); m.set(b - 1, G, 11, BARREL); m.set(b - 2, G, 11, SACK)
    chandelier(m, (a + b) // 2, U, 8)
    door(m, IW, G, 8, "west", "iron") if False else None
    # stair hall with a mosaic and the household gods
    room(m, a, 13, b, 19, G, U - 1, dado=PURPLE); mosaic(m, a + 2, 13, b, 19, y=P, dot=AZURE)
    m.set(b, G, 13, MC + "chiseled_quartz_block"); m.set(b, G + 1, 13, STATUE.format("south")); m.set(b, G, 19, POT); chandelier(m, b - 3, U, 16)
    # triclinium: three couches round a table, sideboard, painted in black and red
    room(m, a, 21, b, 32, G, U - 1, dado=RED, field=BLACK, frieze=OCHRE); mosaic(m, a, 21, b, 32, y=P, dot=GREEN)
    cx = (a + b) // 2
    for z in range(24, 30):
        for x, f in ((cx - 3, "west"), (cx + 3, "east")):
            m.set(x, G, z, stairs("dark_oak", f)); put(m, x, G + 1, z, None)
    for x in range(cx - 2, cx + 3):
        m.set(x, G, 23, stairs("dark_oak", "north"))
    table(m, [(x, z) for x in range(cx - 1, cx + 2) for z in range(25, 30)], G, "red")
    for i, (x, z) in enumerate(((cx - 1, 25), (cx + 1, 26), (cx, 28), (cx - 1, 29), (cx + 1, 29))):
        m.set(x, G + 1, z, [URN, JAR, MC + "cake[bites=0]", JAR, URN][i])
    m.set(cx, G + 1, 26, None); candles(m, cx, G + 1, 26)
    for x in range(a + 1, b, 2):
        m.set(x, G, 32, BARREL if x % 4 else MC + "chiseled_quartz_block"); m.set(x, G + 1, 32, [JAR, POT, URN][x % 3])
    m.set(a, G, 21, MC + "chiseled_quartz_block"); m.set(a, G + 1, 21, STATUE.format("south")); m.set(a, G, 32, MC + "chiseled_quartz_block"); m.set(a, G + 1, 32, STATUE.format("north"))
    chandelier(m, cx, U, 24); chandelier(m, cx, U, 30)
    # guard room: bunks, table, racks
    room(m, a, 34, b, 40, G, U - 1, dado=RED)
    for i, x in enumerate((a, a + 2, a + 4)):
        bed(m, x, G, 40, "south", "red") if False else bed(m, x, G, 34, "north", "red")
    for i, x in enumerate(range(a, b)):
        m.set(x, G, 40, [BARREL, MC + "chest[facing=north,type=single,waterlogged=false]", MC + "smithing_table", MC + "grindstone[face=floor,facing=north]", BARREL, MC + "fletching_table", MC + "chest[facing=north,type=single,waterlogged=false]", SACK, BARREL][i % 9])
        if i % 2 == 0:
            m.set(x, G + 2, 40, f"{SU}item_shelf[facing=north]")
    table(m, [(a + 4, 37), (a + 5, 37)], G, None); candles(m, a + 4, G + 1, 37, 2); m.set(a + 3, G, 37, stairs("dark_oak", "west")); m.set(a + 6, G, 37, stairs("dark_oak", "east")); m.set(a, G + 3, 37, MC + "red_wall_banner[facing=east]")
    chandelier(m, a + 5, U, 37)


def east(m):
    a, b = IE + 1, XE - 1
    # kitchen
    room(m, a, 4, b, 11, G, U - 1, dado=MC + "brown_terracotta")
    for x in range(a, b + 1):
        for z in range(4, 12):
            m.set(x, P, z, MC + "polished_andesite" if (x + z) % 2 else STONE)
    for i, x in enumerate(range(a + 1, b + 1)):
        m.set(x, G, 4, [MC + "smoker[facing=south,lit=true]", MC + "furnace[facing=south,lit=true]", MC + "furnace[facing=south,lit=false]", MC + "crafting_table", MC + "water_cauldron[level=3]", BARREL, MC + "composter[level=0]", BARREL, JAR][i % 9])
        m.set(x, G + 2, 4, slab("brick", "top") if i < 3 else f"{SU}item_shelf[facing=south]")
    for z in range(6, 11):
        m.set(b, G, z, [BARREL, SACK, MC + "hay_block[axis=y]", BARREL, POT][z - 6]); put(m, b, G + 1, z, [JAR, None, SACK, URN, None][z - 6] or AIR) if [JAR, None, SACK, URN, None][z - 6] else None
    table(m, [(a + 4, 8), (a + 5, 8), (a + 6, 8)], G, None); m.set(a + 4, G + 1, 8, MC + "cake[bites=0]"); m.set(a + 6, G + 1, 8, JAR); chandelier(m, a + 5, U, 7)
    # stair hall with the shrine of the household gods
    room(m, a, 13, b, 19, G, U - 1, dado=PURPLE); mosaic(m, a, 13, b - 2, 19, y=P, dot=RED)
    for y in (G, G + 1, G + 2):
        for dz in (-1, 1):
            m.set(a, y, 13 + 0, QUARTZ)
    m.set(a, G, 13, MC + "chiseled_quartz_block"); m.set(a, G + 1, 13, GOLD); m.set(a, G + 2, 13, STATUE.format("south")); m.set(a + 1, G, 13, slab("smooth_quartz")); candles(m, a + 1, G + 1, 13, 3) if False else None
    m.set(a, G, 19, POT); chandelier(m, a + 3, U, 16)
    # bath: warm pool with steps, cold plunge, benches, glass mosaic
    room(m, a, 21, b, 32, G, U - 1, dado=AZURE, field=PLASTER, frieze=NAVY)
    for x in range(a, b + 1):
        for z in range(21, 33):
            pool = a + 3 <= x <= b - 1 and 23 <= z <= 30
            edge = pool and (x in (a + 3, b - 1) or z in (23, 30))
            m.set(x, P, z, QUARTZ if edge else WATER if pool else AZURE if (x + z) % 4 == 0 else MARBLE)
            if pool and not edge:
                m.set(x, P - 1, z, NAVY if (x + z) % 3 == 0 else AZURE)
    for z in (24, 29):
        for x in (a + 3, b - 1):
            o.shaft(m, x, z, G, U - 1, GRANITE, GOLD)
    m.set(b - 1, G, 27, MC + "chiseled_quartz_block") if False else None
    for z in (26, 27):
        m.set(a + 4, P, z, stairs("quartz", "west", "bottom"))
    for i, x in enumerate(range(a, b, 2)):
        m.set(x, G, 32, [stairs("smooth_quartz", "south"), MC + "white_wool", POT, stairs("smooth_quartz", "south"), JAR][i % 5])
    m.set(b, G, 21, MC + "chiseled_quartz_block"); m.set(b, G + 1, 21, STATUE.format("south")); m.set(a, G, 21, URN); m.set(b, G, 32, POT)
    chandelier(m, (a + b) // 2 + 1, U, 26); m.set(a + 1, U - 1, 30, d.lantern()); m.set(a + 1, U - 1, 23, d.lantern())
    # study: table with the map of the empire, scrolls, desk
    room(m, a, 34, b, 40, G, U - 1, dado=GREEN, frieze=GOLD)
    book = MC + "chiseled_bookshelf[facing=north,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=false,slot_3_occupied=true,slot_4_occupied=true,slot_5_occupied=true]"
    for x in range(a, b + 1):
        for y in range(G, G + 4):
            if m.get(x, y, 40) == AIR and x not in (XE - 3, XE - 8):
                m.set(x, y, 40, MC + "bookshelf" if (x + y) % 3 else book)
    table(m, [(x, z) for x in range(a + 3, a + 7) for z in (36, 37)], G, "green")
    m.set(a + 3, G + 1, 36, None); candles(m, a + 3, G + 1, 36); m.set(a + 6, G + 1, 37, URN)
    for x in (a + 4, a + 5):
        m.set(x, G, 38, stairs("dark_oak", "south"))
    m.set(b, G, 36, MC + "cartography_table"); m.set(b, G, 37, MC + "lectern[facing=west,has_book=false,powered=false]"); m.set(b, G, 34, MC + "chiseled_quartz_block"); m.set(b, G + 1, 34, STATUE.format("west")); m.set(a, G, 39, POT); m.set(b, G, 38, MC + "chest[facing=west,type=single,waterlogged=false]")
    rug(m, a + 2, 35, a + 7, 39, G, "red", "yellow"); chandelier(m, a + 5, U, 36)


def upstairs(m):
    Y = U + 1
    for s, (a, b) in ((-1, (XW + 1, IW - 1)), (1, (IE + 1, XE - 1))):
        out, inn = (a, b) if s < 0 else (b, a)
        i = 1 if s < 0 else -1
        for x in range(a, b + 1):                                        # lights
            pass
        for z in (8, 22, 33):
            chandelier(m, (a + b) // 2 + i, EAVE, z)
        # rooms at the back: guests (west), servants (east)
        room(m, a, 4, b, 11, Y, EAVE - 1, dado=GREEN if s < 0 else RED)
        for k in range(2 if s < 0 else 3):
            x = out + i * (1 + k * (5 if s < 0 else 3))
            bed(m, x, Y, 4, "north", "green" if s < 0 else "brown"); m.set(x + i, Y, 4, MC + "chest[facing=south,type=single,waterlogged=false]"); put(m, x + i, Y + 1, 4, None)
            if s < 0:
                candles(m, x + i, Y + 1, 4, 2)
                rug(m, min(x, x + 2 * i), 7, max(x, x + 2 * i), 9, Y, "green", "white")
        m.set(out, Y, 11, POT); m.set(out + 2 * i, Y, 11, MC + "loom[facing=north]" if s > 0 else MC + "bookshelf"); m.set(out + 3 * i, Y, 11, BARREL if s > 0 else MC + "lectern[facing=north,has_book=false,powered=false]")
        # gallery by the stairs
        room(m, a, 13, b, 24, Y, EAVE - 1, dado=PURPLE)
        for z in (14, 18, 22):
            m.set(inn, Y, z, MC + "chiseled_quartz_block"); m.set(inn, Y + 1, z, STATUE.format("west" if s < 0 else "east"))
        m.set(out, Y, 24, URN); rug(m, min(out + 3 * i, out + 5 * i), 14, max(out + 3 * i, out + 5 * i), 24, Y, "purple", "yellow")
    # west: bedchamber of the ruler with bed on a dais below a canopy, wardrobe, bath corner, balcony over the court
    a, b = XW + 1, IW - 1
    cx = (a + b) // 2
    room(m, a, 26, b, 40, Y, EAVE - 1, dado=RED, field=PLASTER, frieze=GOLD)
    for x in range(a, b + 1):
        for z in range(26, 41):
            m.set(x, U, z, DARK if (x + z) % 2 else MC + "stripped_dark_oak_wood[axis=y]")
    for x in range(cx - 2, cx + 4):
        for z in range(37, 41):
            m.set(x, Y, z, MARBLE if z > 37 else stairs("quartz", "south"))
    for x in (cx, cx + 1):
        bed(m, x, Y + 1, 40, "south", "purple")
    for x in (cx - 1, cx + 2):
        m.set(x, Y + 1, 40, MC + "chest[facing=north,type=single,waterlogged=false]" if x < cx else BARREL); m.set(x, Y + 2, 40, None); candles(m, x, Y + 2, 40, 3)
        for y in (Y + 1, Y + 2, Y + 3):
            m.set(x + (-1 if x < cx else 1), y, 38, d.fence("dark_oak"))
    for x in range(cx - 2, cx + 4):
        for z in (38, 39, 40):
            put(m, x, Y + 4, z, MC + "purple_wool") if Y + 4 < EAVE else None
    rug(m, cx - 2, 29, cx + 3, 35, Y, "red", "yellow")
    for i, z in enumerate(range(27, 36)):
        if m.get(a, Y + 1, z) == AIR:
            m.set(a, Y, z, [MC + "chest[facing=east,type=single,waterlogged=false]", BARREL, MC + "chiseled_quartz_block", MC + "bookshelf", MC + "bookshelf", MC + "chest[facing=east,type=single,waterlogged=false]", POT, BARREL, URN][i % 9])
    table(m, [(b - 1, 28)], Y, None); m.set(b - 1, Y + 1, 28, None); candles(m, b - 1, Y + 1, 28); m.set(b - 1, Y, 29, stairs("dark_oak", "south")); m.set(b, Y, 40, MC + "chiseled_quartz_block"); m.set(b, Y + 1, 40, STATUE.format("west"))
    # east: library with reading desks
    a, b = IE + 1, XE - 1
    room(m, a, 26, b, 40, Y, EAVE - 1, dado=GREEN, frieze=GOLD)
    for z in range(28, 40, 3):
        for x in range(a + 2, b - 1):
            for y in range(Y, Y + 3):
                m.set(x, y, z, MC + "bookshelf" if (x * 3 + y + z) % 5 else MC + f"chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=true,slot_3_occupied=false,slot_4_occupied=true,slot_5_occupied=true]")
    for z in (27, 30, 33, 36):
        m.set(b - 1, Y, z, MC + "lectern[facing=west,has_book=false,powered=false]") if z % 2 else m.set(b - 1, Y, z, stairs("dark_oak", "east"))
    m.set(a, Y, 40, MC + "chiseled_quartz_block"); m.set(a, Y + 1, 40, STATUE.format("east")); m.set(b, Y, 40, URN); m.set(b - 3, Y, 40, MC + "cartography_table"); chandelier(m, a + 1, EAVE, 37); chandelier(m, b, EAVE, 30)
    # balconies: doors to a marble ledge over the walks of the court
    for x, f, dx in ((IW, "east", 1), (IE, "west", -1)):
        for z in (30, 31):
            m.set(x, Y, z, None); m.set(x, Y + 1, z, None); m.set(x, Y + 2, z, stairs("quartz", d.OPP[f], "top"))
            door(m, x, Y, z, f, hinge="left" if (z == 30) == (dx > 0) else "right")
        for z in range(28, 34):
            for k in (1, 2):
                for y in range(U - 3, U + 6):
                    q = m.get(x + dx * k, y, z)
                    if y > U and q != AIR and "shingle" in q:
                        m.set(x + dx * k, y, z, None)
                m.set(x + dx * k, U, z, QUARTZ if k == 2 or z in (28, 33) else MARBLE)
                m.set(x + dx * k, U + 1, z, None); m.set(x + dx * k, U + 2, z, None)
            m.set(x + dx * 2, U + 1, z, MC + "quartz_brick_wall" if False else d.wall_post("diorite"))
        for z in (28, 33):
            m.set(x + dx, U + 1, z, d.wall_post("diorite"))


def palatium():
    m = Model(W, 40, D)
    shell(m)
    court(m)
    aula(m)
    vestibule(m)
    front(m)
    partitions(m)
    west(m)
    east(m)
    upstairs(m)
    for x in (4, 9, W - 10, W - 5):                                      # cypresses and roses along the front
        cypress(m, x, 46, 7)
    for x in (2, 6, 7, 11, W - 12, W - 8, W - 7, W - 3):
        roses(m, x, 45)
    for x in list(range(1, 12)) + list(range(W - 12, W - 1)):
        put(m, x, 1, 44, MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]"); m.set(x, 0, 44, GRASS)
    return m
