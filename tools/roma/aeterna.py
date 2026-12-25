"""Rome herself, the eternal city: helpers and the buildings round the Forum Romanum. Written by capital_roma.py.

Larger than anything a colony builds: a giant order of columns, vaults, colossal statues. Front = south (+z) as everywhere; the plan
(city_plan/rome.json, "core") turns the pieces.
"""
import math
from voxel import Model, stairs, slab, AIR
import details as d
import ornament as o
from urbs import (MC, SU, PLASTER, RED, OCHRE, BLACK, MARBLE, QUARTZ, STONE, TRAVERTINE, PORPHYRY, GRANITE, GOLD, BRICK, GRASS, WATER, PANE, LEAF, STATUE, WOOD,
                  JAR, URN, BARREL, POT, SACK, put, door, sconce, mosaic, fountain, pedestal, roses, painted)
from squares import new, spot, bench, plane_tree, cypress, crown, OAK, toward, SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK
from capital_graecia import capsule, egg
from monuments import cut_arch

DIORITE, BRICKS, PILLAR, CHISEL = MC + "polished_diorite", MC + "quartz_bricks", MC + "quartz_pillar[axis=y]", MC + "chiseled_quartz_block"
BRONZE, BRONZE2, PATINA = MC + "waxed_copper_block", MC + "waxed_cut_copper", MC + "waxed_oxidized_cut_copper"
OLD, OLD2, OLD3 = MC + "waxed_weathered_copper", MC + "waxed_weathered_cut_copper", MC + "waxed_exposed_copper"      # bronze that has stood in the rain
SERPENTINE, GIALLO, TUFF, TUFF2 = MC + "prismarine_bricks", MC + "yellow_terracotta", MC + "tuff", MC + "tuff_bricks"
VELLUM = MC + "smooth_sandstone"
LAMP = d.lantern(False)


def mix(*blocks):
    """Slightly mottled masonry."""
    return lambda x, y, z: blocks[((x * 7349) ^ (y * 9127) ^ (z * 3571)) % 97 % len(blocks)]


def disc(m, cx, cz, r, y, s, hole=0.0):
    for x in range(int(cx - r) - 1, int(cx + r) + 2):
        for z in range(int(cz - r) - 1, int(cz + r) + 2):
            if hole < math.hypot(x - cx, z - cz) <= r + 0.4:
                m.set(x, y, z, s(x, y, z) if callable(s) else s)


def floor(m, x0, z0, x1, z1, y=0, a=MARBLE, b=DIORITE, line=GRANITE, step=6, dot=PORPHYRY, cx=None, cz=None):
    """Opus sectile: squares in two marbles between dark bands, a dot where the bands cross."""
    cx, cz = (x0 + x1) // 2 if cx is None else cx, (z0 + z1) // 2 if cz is None else cz
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            u, v = (x - cx) % step, (z - cz) % step
            m.set(x, y, z, dot if u == 0 and v == 0 else line if u == 0 or v == 0 else a if ((x - cx) // step + (z - cz) // step) % 2 else b)


def giant(m, x, z, y0, y1, shaft=PILLAR, trim=MARBLE, gilt=True):
    """Column of the giant order: a round shaft three blocks across, moulded base, gilded leaves under the abacus."""
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            corner = dx and dz
            m.set(x + dx, y0, z + dz, trim)
            if not corner:
                for y in range(y0 + 1, y1):
                    m.set(x + dx, y, z + dz, shaft)
                m.set(x + dx, y1 - 1, z + dz, GOLD if gilt else CHISEL)
            else:
                m.set(x + dx, y0 + 1, z + dz, slab("smooth_quartz"))
                m.set(x + dx, y1 - 1, z + dz, slab("smooth_quartz", "top"))
            m.set(x + dx, y1, z + dz, trim)


def steps(m, x0, x1, z, y0, y1, up="north", block="smooth_quartz", fill=QUARTZ, half=True):
    """Broad flight along x: starts at z on height y0 (top of the ground block below) and climbs to y1 (top of the last block).
    `half` = half a block per step (two cells for each block of height). Returns the first z behind the flight."""
    s = -1 if up == "north" else 1
    y, zz = y0, z
    while y < y1:
        if half:
            m.fill(x0, y + 1, zz, x1, y + 1, zz, slab(block))
            if y > 0:
                m.fill(x0, max(1, y0), zz, x1, y, zz, fill)
            zz += s
            m.fill(x0, max(1, y0 + 1), zz, x1, y, zz, fill) if y >= max(1, y0 + 1) else None
            m.fill(x0, y + 1, zz, x1, y + 1, zz, QUARTZ if block == "smooth_quartz" else MC + block)
        else:
            m.fill(x0, y + 1, zz, x1, y + 1, zz, stairs(block, up))
            if y >= 1:
                m.fill(x0, 1, zz, x1, y, zz, fill)
        zz += s
        y += 1
    return zz


# ------------------------------------------------------------------ sculpture

def horse(m, cx, y, cz, face=1, skin=BRONZE, rider=None, cloth=BRONZE2, step=True):
    """Horse nine blocks long, looking along z (face = ±1); rider = material or None. y = height its hooves stand on."""
    p = lambda a, b, c: (cx + a, y + b, cz + c * face)
    for sx, z0, z1, h in ((-1, 2.3, 3.4 if step else 2.4, 1.6 if step else 0), (1, 2.3, 2.6, 0), (-1, -2.4, -2.8, 0), (1, -2.4, -3.2, 0)):
        capsule(m, p(sx, 4, z0), p(sx, 0.2 + h, z1), 0.9, 0.55, skin)
    capsule(m, p(0, 4.8, -2.4), p(0, 4.9, 2.0), 1.75, 1.7, skin)
    capsule(m, p(0, 5.6, 2.4), p(0, 8.4, 3.8), 1.35, 0.95, skin)
    capsule(m, p(0, 8.8, 3.9), p(0, 7.7, 5.9), 0.95, 0.6, skin)
    capsule(m, p(0, 5.2, -3.9), p(0, 2.2, -5.0), 0.7, 0.45, cloth)
    for k in range(4):
        m.set(cx, y + 7 + k if k < 3 else y + 9, int(round(cz + (2 + 0.6 * k) * face)), cloth)
    if rider:
        capsule(m, p(0, 6.6, -0.6), p(0, 9.8, -0.4), 1.2, 1.45, rider)
        egg(m, p(0, 12.0, -0.2), (1.05, 1.35, 1.05), rider)
        for s in (-1, 1):
            capsule(m, p(1.3 * s, 6.6, -0.2), p(2.0 * s, 4.0, 1.2), 0.8, 0.6, rider)
        capsule(m, p(-1.7, 10.4, 0), p(-2.4, 11.2, 3.2), 0.65, 0.5, rider)
        capsule(m, p(1.7, 10.2, 0), p(1.6, 8.2, 2.0), 0.65, 0.5, rider)
        for h in range(5, 11):                                          # the general's cloak
            m.set(cx, y + h, int(round(cz + (-1.9 - (10 - h) * 0.25) * face)), cloth); m.set(cx + 1, y + h, int(round(cz + (-1.9 - (10 - h) * 0.25) * face)), cloth)


def quadriga(m, cx, y, cz, face=1, gold=GOLD):
    """Four horses and the chariot of the god, all gilt; seven wide, eight long."""
    for x in (cx - 3, cx - 1, cx + 1, cx + 3):
        a = 1 if abs(x - cx) == 1 else 0
        for k in (0, 1, 2):
            m.set(x, y + 1, cz + (k + a) * face, gold)
        m.set(x, y, cz + a * face, o.post("up", "plain", gold)); m.set(x, y, cz + (2 + a) * face, o.post("up", "plain", gold))
        m.set(x, y + 2, cz + (2 + a) * face, gold); m.set(x, y + 3, cz + (2 + a) * face, gold)
        m.set(x, y + 3, cz + (3 + a) * face, stairs("quartz", "north" if face > 0 else "south", "top"))
        m.set(x, y + 1, cz - face + a * face if a == 0 else cz, gold)
    for x in range(cx - 1, cx + 2):
        m.set(x, y, cz - 3 * face, gold); m.set(x, y + 1, cz - 2 * face, gold)
        m.set(x, y, cz - 2 * face, slab("smooth_quartz", "top"))
    for x in (cx - 2, cx + 2):
        m.set(x, y, cz - 3 * face, o.pillar("full_pillar", gold, "blockpillar"))
    m.set(cx, y + 2, cz - 3 * face, gold); m.set(cx, y + 1, cz - 3 * face, gold); m.set(cx, y + 3, cz - 3 * face, gold); m.set(cx, y + 4, cz - 3 * face, QUARTZ)
    m.set(cx - 1, y + 3, cz - 3 * face, o.post("up", "plain", gold)); m.set(cx - 1, y + 4, cz - 3 * face, o.post("up", "plain", gold)); m.set(cx + 1, y + 2, cz - 3 * face, gold)


def seated(m, cx, y, cz, k=1.0, skin=QUARTZ, robe=GOLD, throne=PORPHYRY, staff=True, bolt=True, beard=True):
    """A god or emperor on his throne, looking south; k = 1 is eleven blocks high. y = height of the floor he stands on."""
    p = lambda a, b, c: (cx + a * k, y + b * k, cz + c * k)
    r = lambda v: max(0.55, v * k)
    q = lambda v: int(round(v * k))
    for x in range(cx - q(3), cx + q(3) + 1):                            # throne: seat, high back, arm rests
        for z in range(cz - q(3), cz + q(1.2) + 1):
            for h in range(0, q(3.2)):
                m.set(x, y + h, z, throne if abs(x - cx) == q(3) or h in (0, q(3.2) - 1) else MARBLE)
        for h in range(q(3.2), q(8.6)):
            m.set(x, y + h, cz - q(3), GOLD if abs(x - cx) == q(3) or h == q(8.6) - 1 else throne)
    for s in (-1, 1):
        for z in range(cz - q(2), cz + q(1.2) + 1):
            for h in range(q(3.2), q(5) + 1):
                m.set(cx + s * q(3), y + h, z, GOLD if h == q(5) else throne)
        m.set(cx + s * q(3), y + q(8.6), cz - q(3), o.post("up", "pinched", GOLD))
        capsule(m, p(1.3 * s, 4.0, -0.6), p(1.5 * s, 4.0, 2.4), r(1.15), r(1.05), robe)       # thighs, shins, feet
        capsule(m, p(1.5 * s, 4.0, 2.4), p(1.6 * s, 0.9, 2.8), r(1.05), r(0.8), robe)
        capsule(m, p(1.6 * s, 0.4, 2.8), p(1.7 * s, 0.4, 4.2), r(0.75), r(0.6), skin)
        egg(m, p(2.1 * s, 7.9, -0.7), (r(1.05), r(1.05), r(1.05)), skin)
    capsule(m, p(0, 4.2, -0.8), p(0, 7.6, -0.9), r(1.8), r(1.95), skin)
    for x in range(cx - q(2), cx + q(2) + 1):                            # robe over the lap and one shoulder
        for z in range(cz - q(1), cz + q(3) + 1):
            if m.get(x, y + q(5), z) in (skin, robe) and z > cz:
                m.set(x, y + q(5), z, robe)
    capsule(m, p(1.9, 8.2, -0.4), p(-1.0, 4.8, 1.0), r(0.65), r(0.65), robe)
    capsule(m, p(0, 9.4, -0.7), p(0, 9.8, -0.7), r(0.8), r(0.8), skin)
    egg(m, p(0, 10.6, -0.6), (r(1.15), r(1.4), r(1.2)), skin)
    hair = BRONZE2 if skin != BRONZE else BRONZE2
    for x in range(cx - q(2), cx + q(2) + 1):
        for h in range(q(9), q(12.6) + 1):
            for z in range(cz - q(3), cz + q(1.4) + 1):
                if m.get(x, y + h, z) == skin and (h >= q(11.4) or z <= cz - q(1.1)) and h > q(9.6):
                    m.set(x, y + h, z, GOLD if h == q(11.4) else hair)
    if beard:
        put(m, cx, y + q(9.6), cz + q(0.7), hair); put(m, cx, y + q(9.2), cz + q(0.6), hair)
    capsule(m, p(-2.2, 7.6, -0.4), p(-3.2, 6.6, 1.6), r(0.7), r(0.6), skin)
    capsule(m, p(-3.2, 6.6, 1.6), p(-3.4, 8.6, 2.6), r(0.6), r(0.55), skin)
    capsule(m, p(2.2, 7.6, -0.4), p(3.0, 5.6, 1.0), r(0.7), r(0.6), skin)
    capsule(m, p(3.0, 5.6, 1.0), p(2.8, 5.4, 2.8), r(0.6), r(0.55), skin)
    if staff:
        for h in range(0, q(11.5)):
            m.set(cx - q(3.4), y + h, cz + q(3), o.pillar("pillar_column", GOLD, "blockypillar"))
        m.set(cx - q(3.4), y + q(11.5), cz + q(3), GOLD)
    if bolt:
        for z in (2, 3, 4):
            m.set(cx + q(2.8), y + q(6), cz + q(z * 0.9 + 0.6), GOLD)


def standing(m, cx, y, cz, k=1.0, skin=BRONZE, robe=BRONZE2, face=1, arm=1, spear=False):
    """Standing figure in a toga, one arm raised in speech; k = 1 is seven blocks high."""
    p = lambda a, b, c: (cx + a * k, y + b * k, cz + c * k * face)
    r = lambda v: max(0.5, v * k)
    for s in (-1, 1):
        capsule(m, p(0.6 * s, 0.4, 0.2 if s == arm else 0), p(0.6 * s, 3, 0), r(0.55), r(0.75), robe)
    capsule(m, p(0, 2.4, 0), p(0, 4.8, 0), r(1.2), r(1.25), robe)
    egg(m, p(0, 6.4, 0), (r(0.72), r(0.9), r(0.72)), skin)
    capsule(m, p(1.3 * arm, 5.0, 0), p(2.2 * arm, 5.6, 1.4), r(0.5), r(0.45), skin)
    capsule(m, p(2.2 * arm, 5.6, 1.4), p(2.4 * arm, 6.8, 1.8), r(0.45), r(0.45), skin)
    capsule(m, p(-1.3 * arm, 5.0, 0), p(-1.4 * arm, 3.2, 0.6), r(0.5), r(0.45), robe)
    if spear:
        for h in range(0, int(8.5 * k)):
            m.set(int(round(cx - 2 * arm * k)), y + h, int(round(cz + k * face)), o.post("up", "plain", GOLD))


def honorary(m, x, z, h, shaft=PORPHYRY, y=1, facing="south", gilt=True):
    """Column with a gilded statue on top."""
    m.fill(x - 1, y, z - 1, x + 1, y, z + 1, MARBLE); m.fill(x - 1, y + 1, z - 1, x + 1, y + 2, z + 1, QUARTZ)
    for f, (dx, dz) in d.STEP.items():
        put(m, x + 2 * dx, y + 1, z + 2 * dz, o.panel("roundel", f, mat=GOLD)); put(m, x + 2 * dx, y, z + 2 * dz, stairs("smooth_quartz", d.OPP[f]))
    o.shaft(m, x, z, y + 3, y + h, shaft, GOLD if gilt else QUARTZ, "blockpillar")
    m.fill(x - 1, y + h + 1, z - 1, x + 1, y + h + 1, z + 1, slab("smooth_quartz", "top")); m.set(x, y + h + 1, z, QUARTZ)
    m.set(x, y + h + 2, z, GOLD); m.set(x, y + h + 3, z, STATUE.format(facing))


def prow(m, x, y, z, facing):
    """Bronze beak of a captured ship on the front of the speakers' platform."""
    dx, dz = d.STEP[facing]
    m.set(x + dx, y, z + dz, MC + f"dark_oak_stairs[facing={d.OPP[facing]},half=top,shape=straight,waterlogged=false]")
    m.set(x + dx, y + 1, z + dz, MC + "stripped_dark_oak_log[axis=%s]" % ("x" if dx else "z"))
    m.set(x + 2 * dx, y + 1, z + 2 * dz, o.post(facing, "pinched", GOLD))


def balustrade(m, cells, y, every=4):
    """Marble balusters with posts; cells in order."""
    for i, (x, z) in enumerate(cells):
        if i % every == 0 or i == len(cells) - 1:
            m.set(x, y, z, QUARTZ); put(m, x, y + 1, z, slab("smooth_quartz"))
        else:
            m.set(x, y, z, o.post("up", "turned")); put(m, x, y + 1, z, slab("smooth_quartz"))


def lamp(m, x, y, z, h=3):
    m.set(x, y, z, CHISEL)
    for q in range(1, h):
        m.set(x, y + q, z, o.post("up", "turned", MC + "smooth_quartz"))
    m.set(x, y + h, z, LAMP)


def chandelier(m, x, y, z, drop=2, r=1):
    """Bronze ring with lamps on a chain below the ceiling (y = ceiling block)."""
    for q in range(1, drop + 1):
        m.set(x, y - q, z, MC + "chain[axis=y,waterlogged=false]")
    m.set(x, y - drop - 1, z, GOLD)
    m.set(x, y - drop - 2, z, d.lantern())
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for q in range(1, r + 1):
            m.set(x + dx * q, y - drop - 1, z + dz * q, o.panel("full", "north", "top", False, GOLD))
        m.set(x + dx * r, y - drop, z + dz * r, LAMP)


def glow(m, x0, y0, z0, x1, y1, z1, step=6, level=14):
    """Daylight for a great hall: invisible light blocks in the free air, `step` apart, never beside each other."""
    lit = MC + f"light[level={level},waterlogged=false]"
    n = lambda a, b: max(1, round((b - a) / step))
    for i in range(n(x0, x1) + 1):
        for k in range(n(z0, z1) + 1):
            for q in range(n(y0, y1) + 1):
                x, y, z = (round(a + (b - a) * v / n(a, b)) for a, b, v in ((x0, x1, i), (y0, y1, q), (z0, z1, k)))
                if m.get(x, y, z) == AIR:
                    m.set(x, y, z, lit)


def seal(m):
    """Slabs, stairs and posts between two water sources fill with water themselves and leak: such places of a rim become whole blocks."""
    wet = lambda c: "water[" in m.blocks.get(c, "")
    out = []
    for (x, y, z), s in list(m.blocks.items()):
        if "waterlogged=false" in s and "light[" not in s and sum(wet((x + a, y, z + b)) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) > 1:
            m.set(x, y, z, MARBLE); out.append((x, y, z))
    return out


# ------------------------------------------------------------------ temples

def pediment(m, x0, x1, z, y, face=1, ground=RED, relief=True, block=MARBLE):
    """Large tympanum under a gable of 1:2 over x0..x1 with gilded figures in relief. Returns the height of its apex."""
    mid, top = (x0 + x1) / 2, y
    f = "south" if face > 0 else "north"
    for x in range(x0, x1 + 1):
        up = (min(x - x0, x1 - x) + 1) // 2
        for h in range(0, up):
            m.set(x, y + h, z, ground if h < up - 1 else block)
        top = max(top, y + up)
        if relief and up > 2:                                              # gods on the cornice, shields in the corners
            k = int(round(abs(x - mid)))
            if k >= 2 and up > 3 and k % 2 == 0:
                put(m, x, y, z + face, STATUE.format(f))
            elif k % 2 == 1 or up == 3:
                put(m, x, y, z + face, o.panel("roundel", f, mat=GOLD))
            if up > 4 and k % 4 == 2:
                put(m, x, y + 2, z + face, o.panel("boss", f, mat=GOLD))
    if relief:
        c, up = int(mid), (x1 - x0) // 4
        for h in range(0, max(2, min(4, up - 2))):                          # the god of the house, twice as tall, between palm branches
            m.set(c, y + h, z + face, GOLD if h < max(1, min(3, up - 3)) else QUARTZ)
        if up > 5:
            for s in (-1, 1):
                put(m, c + s, y + 2, z + face, stairs("quartz", "west" if s < 0 else "east", "top")); put(m, c + 2 * s, y + 3, z + face, o.panel("full", f, mat=GOLD)); put(m, c + s, y + 3, z + face, o.panel("full", f, mat=GOLD))
    return top


def temple(m, cx, z0, z1, y, cols, gap, h, cella, podium=3, shaft=PILLAR, trim=MARBLE, big=True, rows=2, clay=o.TILE, ground=RED, wall=BRICKS, cella_h=None, back=False,
           stairs_w=None, statue=True, gilt=True):
    """Temple on a podium, front south. cols columns in the front, gap = distance of their axes; z0..z1 = colonnade floor from the back wall
    to the front edge, y = ground (top block below the podium). Steps lie in front (podium * 2 cells). Returns (x0, x1, floor, top of walls)."""
    half = gap * (cols - 1) // 2
    e = 2 if big else 1
    x0, x1 = cx - half - e, cx + half + e
    f = y + podium
    m.fill(x0, y + 1, z0, x1, f, z1, MARBLE)
    m.walls(x0, y + 1, z0, x1, f, z1, QUARTZ)
    m.walls(x0, f, z0, x1, f, z1, MARBLE)
    for x in range(x0 - 1, x1 + 2):                                      # mouldings of the podium
        for z in (z0 - 1, z1 + 1):
            if 0 <= z < m.sz:
                put(m, x, y + 1, z, slab("smooth_quartz")) if x in (x0 - 1, x1 + 1) else put(m, x, y + 1, z, stairs("quartz", "south" if z < z0 else "north"))
    for z in range(z0, z1 + 1):
        put(m, x0 - 1, y + 1, z, stairs("quartz", "east")); put(m, x1 + 1, y + 1, z, stairs("quartz", "west"))
        put(m, x0 - 1, f, z, stairs("quartz", "east", "top")); put(m, x1 + 1, f, z, stairs("quartz", "west", "top"))
    w = stairs_w if stairs_w is not None else half - 1
    for z in range(z1 + 1, z1 + 1 + 2 * podium):                         # flight between two cheeks
        for x in range(cx - w, cx + w + 1):
            m.set(x, y + 1, z, None)
    steps(m, cx - w, cx + w, z1 + 2 * podium, y, f)
    for x in range(cx - w, cx + w + 1):
        for q in range(y + 1, f):
            m.set(x, q, z1, QUARTZ)
    for s in (-1, 1):
        for x in (cx + s * (w + 1), cx + s * (w + 2)):
            if x0 <= x <= x1:
                m.fill(x, y + 1, z1 + 1, x, f - 1, z1 + 2 * podium - 1, QUARTZ); m.fill(x, f, z1 + 1, x, f, z1 + 2 * podium - 1, MARBLE)
        px = cx + s * (w + 1)
        if podium >= 2:
            d.brazier(m, px, f + 1, z1 + 2 * podium - 2)
    H = f + h
    col = (lambda x, z: giant(m, x, z, f + 1, H, shaft, trim, gilt)) if big else (lambda x, z: o.shaft(m, x, z, f + 1, H, shaft if shaft != PILLAR else QUARTZ, GOLD if gilt else trim, "blockpillar"))
    front = z1 - e
    xs = [cx - half + gap * i for i in range(cols)]
    for r_ in range(rows):
        for i, x in enumerate(xs):
            if r_ and cella[0] <= front - r_ * gap <= cella[1] and False:
                continue
            if r_ == 0 or i in (0, cols - 1) or (r_ < rows - 1 or rows > 2):
                if front - r_ * gap > cella[1] + e:
                    col(x, front - r_ * gap)
    zz = front - rows * gap                                              # columns down the sides
    while zz >= z0 + e:
        if zz <= cella[1] + e:
            for x in (xs[0], xs[-1]):
                if big or True:
                    col(x, zz)
        zz -= gap
    inset = 3 if big else 2
    a0, a1 = xs[0] + inset, xs[-1] - inset                                # cella between the columns of the sides
    for q in range(f + 1, H + 1):
        s = MARBLE if q in (f + 1, H) else wall
        m.walls(a0, q, cella[0], a1, q, cella[1], s)
    for (x, z) in ((a0, cella[0]), (a1, cella[0]), (a0, cella[1]), (a1, cella[1])):
        for q in range(f + 1, H + 1):
            m.set(x, q, z, CHISEL if q in (f + 1, H) else PILLAR)
    # entablature: architrave, frieze with gilded roundels, cornice; coffered ceiling
    m.fill(x0, H + 1, z0, x1, H + 1, z1, MARBLE)
    m.walls(x0, H + 2, z0, x1, H + 2, z1, QUARTZ)
    for x in range(x0, x1 + 1):
        for z, fc in ((z0 - 1, "north"), (z1 + 1, "south")):
            put(m, x, H + 2, z, o.panel("roundel" if (x - cx) % 2 == 0 else "slot", fc, mat=GOLD if (x - cx) % 2 == 0 else QUARTZ))
    for z in range(z0, z1 + 1):
        for x, fc in ((x0 - 1, "west"), (x1 + 1, "east")):
            put(m, x, H + 2, z, o.panel("roundel" if (z - z1) % 2 == 0 else "slot", fc, mat=GOLD if (z - z1) % 2 == 0 else QUARTZ))
    m.fill(x0, H + 3, z0, x1, H + 3, z1, MARBLE); d.cornice(m, x0, z0, x1, z1, H + 3)
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if not (a0 <= x <= a1 and cella[0] <= z <= cella[1]):
                put(m, x, H, z, o.panel("coffer", "north", "top", False, GOLD if (x - cx) % 6 == 3 and (z - z1) % 6 == 3 else QUARTZ))
    base = H + 4
    o.gable(m, x0, z0, x1, z1, base, axis="z", overhang=1, over_ends=1, fill=MARBLE, marble=True, clay=clay)
    apex = pediment(m, x0, x1, z1, base, 1, ground)
    pediment(m, x0, x1, z0, base, -1, ground, relief=back)
    for x in (x0, x1):
        for z in (z0, z1):
            q = base
            while m.get(x, q, z) != AIR:
                q += 1
            m.set(x, q, z, QUARTZ); m.set(x, q + 1, z, STATUE.format("south") if statue else o.post("up", "pinched", GOLD))
    return x0, x1, f, H, a0, a1, apex


def doorway(m, cx, y, z, w=1, h=5, frame=GOLD):
    """Tall doorway with a gilded frame; bronze leaves stand open. w = half width."""
    for x in range(cx - w - 1, cx + w + 2):
        for q in range(y, y + h + 1):
            m.set(x, q, z, frame if abs(x - cx) == w + 1 or q == y + h else None)
    for s in (-1, 1):
        m.set(cx + s * (w + 1), y, z, MARBLE)
    put(m, cx, y + h + 1, z + 1, o.panel("boss", "south", mat=GOLD))


def shrine(m, cx, y, z0, x0, x1, H, god="south", back=PORPHYRY, colour="red"):
    """Statue niche at the back of a cella: two coloured columns, gilded gable, altar with fire."""
    for x in range(cx - 2, cx + 3):
        for q in range(y, y + 7):
            if abs(x - cx) < 2:
                m.set(x, q, z0, back)
    for s in (-1, 1):
        o.shaft(m, cx + 2 * s, z0 + 1, y, y + 5, back, GOLD)
    m.fill(cx - 2, y + 6, z0 + 1, cx + 2, y + 6, z0 + 1, GOLD)
    m.set(cx, y + 7, z0 + 1, o.pillar("full_pillar", GOLD, "blockypillar"))
    m.set(cx, y, z0 + 1, CHISEL); m.set(cx, y + 1, z0 + 1, GOLD); m.set(cx, y + 2, z0 + 1, STATUE.format(god))
    m.set(cx, y, z0 + 4, CHISEL); m.set(cx, y + 1, z0 + 4, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
