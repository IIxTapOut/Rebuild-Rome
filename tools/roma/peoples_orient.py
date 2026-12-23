"""Shared building parts of the two peoples with flat roofs, Carthaginians and Egyptians (peoples_punica/_aegyptus.py):
plastered cubes with roof terraces, awnings, date palms, gardens, stairs up the outside.
"""
import math
from peoples_parts import *

CEDAR = NS + "cedar"
PALM = NS + "coconut"


class Style:
    """Materials of a people. Lists are scattered (see mix), single blocks laid."""
    def __init__(self, wall, base, corner, roof, trim, stair, floor, wood, bed, glow):
        self.wall, self.base, self.corner, self.roof, self.trim, self.stair, self.floor, self.wood, self.bed, self.glow = wall, base, corner, roof, trim, stair, floor, wood, bed, glow


def cube(m, S, x0, z0, x1, z1, y0, h, ceiling=True):
    """One storey: floor below, walls of height h, beams and the flat roof on top. Returns the level one walks on up there."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            corner = x in (x0, x1) and z in (z0, z1)
            if y0 == 1 or not edge:
                m.set(x, y0 - 1, z, mix(S.floor, x, y0 - 1, z))
            for y in range(y0, y0 + h):
                if edge:
                    m.set(x, y, z, S.corner if corner and S.corner else mix(S.base if y == y0 and y0 == 1 else S.wall, x, y, z))
                else:
                    m.set(x, y, z, None)
            m.set(x, y0 + h, z, S.trim if edge else mix(S.roof, x, y0 + h, z))
    if ceiling:                                                            # beams under the roof
        long_x = x1 - x0 >= z1 - z0
        for a in range((z0 if not long_x else x0) + 2, (z1 if not long_x else x1) - 1, 3):
            for b in range((x0 if not long_x else z0) + 1, (x1 if not long_x else z1)):
                x, z = (a, b) if long_x else (b, a)
                m.set(x, y0 + h - 1, z, f"{S.wood}_log[axis={'z' if long_x else 'x'}]") if h > 3 else None
    return y0 + h + 1


def parapet(m, S, x0, z0, x1, z1, y, gap=(), horns=True):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and (x, z) not in gap and free(m, x, y, z):
                if horns and x in (x0, x1) and z in (z0, z1):
                    m.set(x, y, z, S.trim); m.set(x, y + 1, z, sl(S.stair))
                else:
                    m.set(x, y, z, sl(S.stair) if not horns else mix(S.wall, x, y, z) if (x + z - x0 - z0) % 3 else sl(S.stair))


def canopy(m, x0, z0, x1, z1, y, colours, wood, posts=True, h=3):
    """Sun sail on posts: striped cloth a little above head height."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            put(m, x, y + h - 1, z, MC + f"{colours[(x - x0) % len(colours)]}_wool")
    if posts:
        for x in (x0, x1):
            for z in (z0, z1):
                for q in range(y, y + h - 1):
                    put(m, x, q, z, fence(wood))


def awning(m, x0, x1, y, z, colours, facing="south"):
    """Sloping awning over a shop front."""
    dz = 1 if facing == "south" else -1
    for i, x in enumerate(range(x0, x1 + 1)):
        put(m, x, y, z + dz, f"{SU}awning_{colours[i % len(colours)]}[bottom=true,facing={facing},slanted=true]")


def palm(m, x, z, y=1, h=6, lean=0, soil=MC + "sand"):
    """Date palm: slender trunk, a crown of hanging fronds, dates below it."""
    m.set(x, y - 1, z, soil)
    for q in range(h):
        m.set(x + (lean if q >= h - 2 else 0), y + q, z, f"{PALM}_log[axis=y]")
    cx, t = x + lean, y + h
    leaf = f"{PALM}_leaves[distance=1,persistent=true,waterlogged=false]"
    put(m, cx, t, z, leaf)
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        put(m, cx + dx, t, z + dz, leaf); put(m, cx + 2 * dx, t, z + 2 * dz, leaf); put(m, cx + 3 * dx, t - 1, z + 3 * dz, leaf)
    for dx in (-1, 1):
        for dz in (-1, 1):
            put(m, cx + dx, t, z + dz, leaf) if h > 4 else None
            put(m, cx + 2 * dx, t - 1, z + 2 * dz, leaf)
    put(m, cx + 1, t - 1, z, f"{MC}cocoa[age=2,facing=west]") if False else None


def outer_stairs(m, S, x, z, facing, n, width=2, y0=1, fill=None):
    """Flight up the outside of a wall; solid below."""
    dx, dz = STEP[facing]
    sx, sz = (1, 0) if facing in ("north", "south") else (0, 1)
    for i in range(n):
        for w in range(width):
            px, pz = x + dx * i + sx * w, z + dz * i + sz * w
            m.set(px, y0 + i, pz, st(S.stair, facing))
            for q in range(1, y0 + i):
                m.set(px, q, pz, mix(fill or S.wall, px, q, pz))
            for q in range(1, 4):
                if i < n:
                    m.set(px, y0 + i + q, pz, None)


def ladder(m, x, z, y0, y1, facing):
    for y in range(y0, y1 + 1):
        m.set(x, y, z, f"{MC}ladder[facing={facing},waterlogged=false]")


def hatch(m, x, y, z, wood, facing="south"):
    m.set(x, y, z, tr(wood, facing, "top"))


def slit(m, x, y, z):
    """Small high window against the heat."""
    m.set(x, y, z, MC + "sandstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")


def pane(m, x, y, z, facing, wood):
    window(m, x, y, z, facing, wood)


def beds(m, S, cells, y):
    for i, (x, z) in enumerate(cells):
        bed(m, x, y, z, S.bed[i % len(S.bed)])


def jars(m, cells, y=1):
    for i, (x, z) in enumerate(cells):
        put(m, x, y, z, [pot(), SU + "urn", pot(), barrel()][i % 4])


def rug(m, x0, z0, x1, z1, y, a, b):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            put(m, x, y, z, MC + (f"{a}_carpet" if x in (x0, x1) or z in (z0, z1) else f"{b}_carpet"))


def path(m, x0, z0, x1, z1, options):
    ground(m, x0, z0, x1, z1, options)


def sit(m, x, y, z, facing, block):
    put(m, x, y, z, st(block, OPP[facing]))


def pool(m, x0, z0, x1, z1, edge, stairs_block, lotus=True):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = x in (x0, x1) or z in (z0, z1)
            m.set(x, 0, z, edge if e else MC + "water[level=0]")
            if not e and lotus and mix([0, 0, 1, 0], x, 3, z):
                m.set(x, 1, z, MC + "lily_pad")
