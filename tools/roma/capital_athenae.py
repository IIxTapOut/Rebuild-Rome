"""The Acropolis, wonder of Athens: a rock with walls, up a flight of steps through the Propylaea, past the bronze Athena to the Parthenon; the
Erechtheion with its maidens, the little temple of Nike on her bastion, the olive tree of the goddess, and at the foot of the rock the cave of Pan.

    python3 tools/roma/capital_athenae.py [preview.png]
"""
import math
import os
import sys

from capital_graecia import (MC, SU, RED, OCHRE, BLACK, MARBLE, QUARTZ, STONE, GRANITE, GOLD, GRASS, WATER, STATUE, URN, POT, BLUE, AZURE, BRONZE, BRONZE2, PATINA, VEIN, BRICKS, LIME, FLAGS, DARK, CHEST, FIRE,
                             capsule, egg, pick, floor, wall_ring, gap, doric, triglyphs, coffered, light, herm, temple, door, sconce, stairs, slab, AIR, d, o)
from squares import new, olive_tree, cypress, bench, spot, PRAY, VIEW, TALK
from urbs import TRAVERTINE, roses

W, D, H = 101, 124, 16                                                  # rock: height of the plateau above the land
CX, CZ, A, B = 50, 51, 48, 49
GATE = 30                                                               # middle of the way up
STEPS = 93                                                              # row where it reaches the top


class Up:
    """A part of the model with an origin of its own, so that everything drawn on level ground can stand on the rock."""

    def __init__(self, m, x, y, z):
        self.m, self.x, self.y, self.z, self.spots = m, x, y, z, m.spots
        self.sx, self.sy, self.sz = m.sx - x, m.sy - y, m.sz - z

    def set(self, x, y, z, s):
        self.m.set(self.x + x, self.y + y, self.z + z, s)

    def get(self, x, y, z):
        return self.m.get(self.x + x, self.y + y, self.z + z)

    @property
    def blocks(self):
        return {(x - self.x, y - self.y, z - self.z): s for (x, y, z), s in self.m.blocks.items() if y >= self.y}


def inside(x, z):
    """Blocks to the edge of the plateau, inside positive."""
    q = (abs((x - CX) / A) ** 7 + abs((z - CZ) / B) ** 7) ** (1 / 7)
    a = math.atan2(z - CZ, x - CX)
    return (1 - q) * 47 + 1.6 * math.sin(5 * a + 1) + 1.1 * math.sin(11 * a) + 0.7 * math.sin(23 * a + 2)


HEIGHTS = {}
_h, _z = H, STEPS
for run, down in ((6, True), (4, False), (5, True), (4, False), (5, True)):
    for _ in range(run):
        _z += 1
        if down:
            _h -= 1
        HEIGHTS[_z] = (_h, down)
FOOT = _z


def grain(x, y, z):
    """Which stone: broad veins of limestone in grey rock, not a mottle of single blocks."""
    n = math.sin(x * 0.21 + y * 0.5) + math.sin(z * 0.17 - y * 0.42 + 2) + 0.7 * math.sin((x + z) * 0.33 + y * 0.9)
    k = (x * 7349 ^ y * 3571 ^ z * 9127) % 97
    if n > 1.25:
        return MC + ("calcite" if k < 70 else "diorite")
    if n < -1.3:
        return MC + ("tuff" if k < 50 else "andesite")
    return MC + ("andesite" if k < 24 else "cobblestone" if k < 32 else "mossy_cobblestone" if k < 38 else "stone")


def rock(m):
    for x in range(W):
        for z in range(D):
            q = inside(x, z)
            n = math.sin(x * 0.55 + z * 0.2) + math.sin(z * 0.5 - x * 0.2) + 0.8 * math.sin((x + z) * 1.1)
            if q >= 4:
                h = H
            elif q > -1:                                                # the cliff, with ledges
                h = int(H * min(1, ((q + 1) / 5) ** 0.55) + n * 0.9)
                h = max(1, min(H - 1, h))
            elif q > -4 and n > 1.5:
                h = 1 + int(n > 2.1)                                    # boulders at its foot
            else:
                h = 0
            m.set(x, 0, z, GRASS if h == 0 else MC + "stone")
            for y in range(1, h + 1):
                m.set(x, y, z, grain(x, y, z) if q < 7 else MC + "stone")
            if h == 0 and (x * 31 + z * 17) % 13 == 0:
                m.set(x, 1, z, MC + ("short_grass", "poppy", "oxeye_daisy", "short_grass")[(x + z) % 4])
            if 0 < h < H - 2 and (x * 13 + z * 7) % 9 == 0 and q < 3:
                m.set(x, h + 1, z, MC + ("oak_leaves[distance=1,persistent=true,waterlogged=false]", "short_grass", "azalea")[(x + z) % 3])
    for x in range(W):                                                  # its wall: ashlar grown out of the rock, a parapet
        for z in range(D):
            q = inside(x, z)
            if 3.4 <= q < 5.4:
                for y in range(H - 5, H + 2):
                    m.set(x, y, z, QUARTZ if y == H + 1 else pick(LIME, x, y, z))
                m.set(x, H + 2, z, slab("smooth_quartz"))
            elif q >= 5.4:
                g = (x * 7 + z * 11) % 23
                m.set(x, H, z, GRASS if math.sin(x * 0.23) + math.sin(z * 0.19 + 1) + 0.5 * math.sin((x - z) * 0.4) > 0.1 else pick([MC + "stone", MC + "calcite", MC + "andesite", MC + "gravel"], x, 0, z))
                if m.get(x, H, z) == GRASS and g < 3:
                    m.set(x, H + 1, z, MC + ("poppy", "short_grass", "azure_bluet")[g])


def pave(m, x0, z0, x1, z1):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if inside(x, z) >= 5.4:
                m.set(x, H, z, MARBLE if (x + z) % 5 == 0 else pick(FLAGS, x, 0, z))
                m.set(x, H + 1, z, None)


def ascent(m):
    """Broad steps between walls, on the landings lions and fires; at the right hand the bastion of Nike."""
    w = 8
    for z in range(STEPS - 1, D):
        h, step = HEIGHTS.get(z, (H, False) if z <= STEPS else (0, False))
        for x in range(GATE - w - 2, GATE + w + 3):
            e = abs(x - GATE)
            for y in range(1, H + 9):
                m.set(x, y, z, None)
            if e <= w:
                for y in range(1, h + 1):
                    m.set(x, y, z, pick(LIME, x, y, z))
                m.set(x, h, z, MARBLE if e in (0, 1, w) else pick(FLAGS, x, 0, z))
                if step:
                    m.set(x, h + 1, z, stairs("quartz" if e in (0, 1) else "smooth_quartz", "north"))
            elif z <= FOOT + 1:
                for y in range(0, h + 4):
                    m.set(x, y, z, QUARTZ if y == h + 3 else pick(LIME, x, y, z))
    for z in (STEPS + 8, STEPS + 17):                                   # landings
        h = HEIGHTS[z][0]
        for x in (GATE - w - 1, GATE + w + 1):
            m.set(x, h + 4, z, MC + "chiseled_quartz_block"); m.set(x, h + 5, z, STATUE.format("east" if x < GATE else "west"))
            m.set(x, h + 4, z + 1, FIRE); m.set(x, h + 4, z - 1, FIRE)
    for x in (GATE - w - 1, GATE + w + 1):                              # the foot of the steps
        for y in range(1, 5):
            m.set(x, y, FOOT + 2, QUARTZ if y in (1, 4) else MARBLE)
        m.set(x, 5, FOOT + 2, GOLD); m.set(x, 6, FOOT + 2, STATUE.format("south"))
    for z in range(FOOT + 1, D):
        for x in range(GATE - 4, GATE + 5):
            m.set(x, 0, z, pick(FLAGS, x, 0, z))


def nike(m):
    x0, x1, z0, z1 = GATE + 11, GATE + 25, 88, 107
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(1, H + 1):
                e = x in (x0, x1) or z in (z0, z1)
                if e or y == H:
                    m.set(x, y, z, (QUARTZ if y in (1, H) else BLUE if y == H - 1 and (x + z) % 3 else pick(LIME, x, y, z)) if e else MARBLE if (x + z) % 2 else VEIN)
                else:
                    m.set(x, y, z, MC + "stone")
            for y in range(H + 1, H + 12):
                m.set(x, y, z, None)
            if (x in (x0, x1) and z > 92) or z == z1:
                m.set(x, H + 1, z, QUARTZ if (x + z) % 4 == 0 else MC + "quartz_slab[type=bottom,waterlogged=false]")
    p, F = Up(m, x0 + 2, H, z0 + 3), 2                                  # the temple of the wingless Nike, eleven by fourteen
    for x in range(0, 11):
        for z in range(0, 14):
            e = min(x, 10 - x, z, 13 - z)
            p.set(x, 1, z, MARBLE if e else stairs("quartz", "east" if x == 0 else "west" if x == 10 else "south" if z == 0 else "north") if not (x in (0, 10) and z in (0, 13)) else slab("smooth_quartz"))
            if e:
                p.set(x, F, z, VEIN if (x + z) % 2 else MARBLE)
    for x in (1, 4, 6, 9):
        for z in (1, 12):
            doric(p, x, z, F + 1, F + 6)
    wall_ring(p, 1, 3, 9, 9, F + 1, F + 6, lambda x, y, z: BLUE if y == F + 6 else MARBLE)
    gap(p, 4, 6, 9, 9, F + 1, 4)
    for x in range(1, 10):
        for z in range(1, 13):
            p.set(x, F + 7, z, QUARTZ if x in (1, 9) or z in (1, 12) else BLUE if (x + z) % 2 else GOLD)
    d.cornice(p, 1, 1, 9, 12, F + 8)
    for x in range(1, 10):
        for z in range(1, 13):
            p.set(x, F + 8, z, (BLUE if (x + z) % 3 else MARBLE) if x in (1, 9) or z in (1, 12) else MARBLE)
    d.gable_roof(p, 1, 1, 9, 12, F + 9, axis="z", overhang=1)
    d.pediment(p, 1, 9, 12, F + 9); d.pediment(p, 1, 9, 1, F + 9, facing="north")
    p.set(5, F + 1, 4, MC + "chiseled_quartz_block"); p.set(5, F + 2, 4, GOLD); p.set(5, F + 3, 4, STATUE.format("south")); p.set(5, F + 6, 6, d.lantern())
    for x in (3, 7):
        p.set(x, F + 1, 4, URN)


def hall(m, x0, x1, z0, z1, F, top, axis="z"):
    """Roof with cornice and pediments over everything between the corners."""
    d.cornice(m, x0, z0, x1, z1, top)
    d.gable_roof(m, x0, z0, x1, z1, top + 1, axis=axis, overhang=1)
    if axis == "z":
        d.pediment(m, x0, x1, z1, top + 1); d.pediment(m, x0, x1, z0, top + 1, facing="north")


def propylaea(m):
    """The gate: six columns before and behind, a wall with five doors, painted ceiling; the picture gallery in the left wing."""
    x0, x1, z0, z1 = GATE - 14, GATE + 14, 77, 92
    top = H + 10
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(H + 1, top + 14):
                m.set(x, y, z, None)
            m.set(x, H, z, MARBLE if (x + z) % 2 else VEIN)
            m.set(x, top, z, (QUARTZ if x in (x0, x1) or z in (z0, z1) else DARK if (x - x0) % 3 == 0 or (z - z0) % 3 == 0 else GOLD if (x + z) % 2 else BLUE))
    for x in (GATE - 13, GATE - 8, GATE - 3, GATE + 3, GATE + 8, GATE + 13):
        for z in (z0 + 1, z1 - 1):
            doric(m, x, z, H + 1, top - 1, r=1 if abs(x - GATE) != 3 else 0)
    for x in range(x0 + 1, x1):
        for y in range(H + 1, top):
            m.set(x, y, 84, BLUE if y == H + 1 else RED if y == top - 1 and x % 2 else BRICKS if y % 4 == 0 else MARBLE)
    for a, b, h in ((GATE - 2, GATE + 2, 7), (GATE - 8, GATE - 6, 5), (GATE + 6, GATE + 8, 5), (GATE - 12, GATE - 11, 4), (GATE + 11, GATE + 12, 4)):
        gap(m, a, b, 84, 84, H + 1, h)
    for z in (80, 88):
        for x in (GATE - 6, GATE + 6):
            light(m, x, top - 1, z, 2)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                m.set(x, top + 1, z, BLUE if (x + z) % 3 == 0 else MARBLE); m.set(x, top + 2, z, BLUE if (x + z) % 3 == 0 else RED if (x + z) % 3 == 1 else MARBLE)
            else:
                m.set(x, top + 1, z, MARBLE)
    hall(m, x0, x1, z0, z1, H, top + 3)
    g0, g1 = x0 - 12, x0 - 1                                            # picture gallery
    for x in range(g0, g1 + 1):
        for z in range(79, 92):
            for y in range(1, H):                                       # its foundations go down to the rock
                if m.get(x, y, z) == AIR:
                    m.set(x, y, z, pick(LIME, x, y, z))
            for y in range(H + 1, H + 11):
                m.set(x, y, z, None)
            m.set(x, H, z, MARBLE if (x + z) % 2 else BLACK)
            e = x in (g0, g1) or z in (79, 91)
            for y in range(H + 1, H + 7):
                if e:
                    m.set(x, y, z, BLUE if y in (H + 1, H + 6) else MARBLE)
            m.set(x, H + 7, z, QUARTZ if e else DARK if x % 3 == 0 else OCHRE)
    d.cornice(m, g0, 79, g1, 91, H + 8)
    d.gable_roof(m, g0, 79, g1, 91, H + 8, axis="x", overhang=1)
    gap(m, g1, g1, 86, 88, H + 1, 4)
    for x in (g0 + 4, g0 + 9):
        gap(m, x, x + 1, 91, 91, H + 2, 3, head=False)
    for i, x in enumerate(range(g0 + 2, g1 - 1, 3)):
        for k in range(2):
            m.set(x + k, H + 3, 80, [RED, OCHRE, AZURE, BLACK][(i + k) % 4]); m.set(x + k, H + 4, 80, [AZURE, BLACK, OCHRE, RED][(i * 2 + k) % 4])
    m.set(g0 + 6, H + 1, 85, MC + "chiseled_quartz_block"); m.set(g0 + 6, H + 2, 85, STATUE.format("east")); light(m, g0 + 6, H + 6, 87, 1)
    bench(Up(m, 0, H, 0), [(x, 84) for x in (g0 + 9, g0 + 10)], "north")


def promachos(m, x, z):
    """Athena who fights in the front row: bronze, sixteen blocks high, the tip of her spear is seen from the sea."""
    y = H + 1
    for a in range(-4, 5):
        for b in range(-4, 5):
            e = max(abs(a), abs(b))
            m.set(x + a, y, z + b, MARBLE if e < 4 else stairs("quartz", "east" if a == -4 else "west" if a == 4 else "south" if b == -4 else "north") if abs(a) != abs(b) else slab("smooth_quartz"))
            if e <= 2:
                for k in (1, 2, 3):
                    m.set(x + a, y + k, z + b, QUARTZ if k != 2 else BLUE if e == 2 and (a + b) % 2 else MARBLE)
    b = y + 4
    robe = lambda px, py, pz: BRONZE2 if math.sin(math.atan2(pz - z, px - x) * 9) > 0.2 else BRONZE
    capsule(m, (x, b, z), (x, b + 7, z), 2.4, 1.9, robe)
    egg(m, (x, b + 8.5, z), (2.9, 2.2, 1.9), BRONZE); m.set(x, b + 9, z + 2, PATINA); m.set(x - 1, b + 8, z + 2, PATINA); m.set(x + 1, b + 8, z + 2, PATINA)
    egg(m, (x, b + 12, z), (1.5, 1.8, 1.5), BRONZE2)
    for k in range(-2, 3):
        m.set(x, b + 14 - (abs(k) == 2), z + k - 1, MC + "red_wool" if k < 2 else GOLD)
    m.set(x, b + 12, z + 1, GOLD)
    capsule(m, (x - 3, b + 9, z), (x - 4, b + 6, z + 2), 0.9, 0.8, BRONZE); capsule(m, (x + 3, b + 9, z), (x + 4, b + 7, z + 1), 0.9, 0.8, BRONZE)
    for a in range(-2, 3):                                              # shield at her knee
        for k in range(-2, 3):
            if a * a + k * k <= 5:
                m.set(x + 4 + a, b + 3 + k, z + 3, GOLD if a * a + k * k > 3 or a == k == 0 else BRONZE2)
    for k in range(0, 19):
        m.set(x - 4, b + k, z + 3, MC + "waxed_copper_grate[waterlogged=false]" if False else o.post("up", "plain", GOLD) if k < 17 else GOLD if k == 17 else o.post("up", "pinched", MC + "gold_block"))


def erechtheion(m):
    """Hall of the oldest images: Ionic porch in the south, on the east side six maidens carry the roof."""
    x0, x1, z0, z1 = 11, 27, 18, 46
    top = H + 10
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            e = x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1)
            m.set(x, H + 1, z, stairs("quartz", "east" if x == x0 - 1 else "west" if x == x1 + 1 else "south" if z == z0 - 1 else "north") if e and not (x in (x0 - 1, x1 + 1) and z in (z0 - 1, z1 + 1)) else slab("smooth_quartz") if e else VEIN if (x + z) % 2 else MARBLE)
    F = H + 2
    wall_ring(m, x0 + 1, z0, x1 - 1, z1 - 5, F, top - 1, lambda x, y, z: BLUE if y == F else RED if y == top - 1 and (x + z) % 2 else BRICKS if y % 4 == 0 else MARBLE)
    for x in (x0 + 1, x0 + 4, x0 + 7, x1 - 7, x1 - 4, x1 - 1):          # six slender columns
        for y in range(F, top):
            m.set(x, y, z1 - 1, o.pillar("pillar_base" if y == F else "pillar_capital" if y == top - 1 else "pillar_column", MARBLE))
    gap(m, (x0 + x1) // 2 - 1, (x0 + x1) // 2 + 1, z1 - 5, z1 - 5, F, 6)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = x in (x0, x1) or z in (z0, z1)
            m.set(x, top, z, QUARTZ if e else DARK if (z - z0) % 3 == 0 else BLUE); m.set(x, top + 1, z, (BLACK if (x + z) % 4 else GOLD) if e else MARBLE)
    hall(m, x0, x1, z0, z1, F, top + 2)
    c = (x0 + x1) // 2                                                  # the wooden image, the well of Poseidon, a lamp that never goes out
    mid = z0 + 11
    for x in range(x0 + 2, x1 - 1):
        for y in range(F, top):
            m.set(x, y, mid, MARBLE if y % 4 else BRICKS)
    gap(m, c - 1, c + 1, mid, mid, F, 5)
    m.set(c, F, z0 + 2, MC + "chiseled_quartz_block"); m.set(c, F + 1, z0 + 2, MC + "stripped_oak_log[axis=y]"); m.set(c, F + 2, z0 + 2, STATUE.format("south"))
    for x in (c - 3, c + 3):
        d.brazier(m, x, F, z0 + 3); m.set(x + (2 if x > c else -2), F, z0 + 2, URN)
    for a in range(-2, 3):
        for b in range(-2, 3):
            m.set(c + a, H + 1, mid + 6 + b, QUARTZ if max(abs(a), abs(b)) == 2 else WATER)
    light(m, c, top - 1, z0 + 6, 3); light(m, c, top - 1, mid + 6, 2)
    m.set(x0 + 2, F, z0 + 1, CHEST.format("south")); m.set(x1 - 2, F, mid + 1, CHEST.format("south"))
    # the porch of the maidens
    a0, a1, b0, b1 = x1, x1 + 7, 28, 39
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            for y in range(H + 1, H + 4):
                m.set(x, y, z, BLUE if y == H + 3 and (x == a1 or z in (b0, b1)) and (x + z) % 2 else MARBLE)
            m.set(x, H + 9, z, QUARTZ if x == a1 or z in (b0, b1) else BLUE); m.set(x, H + 10, z, slab("smooth_quartz"))
    for x, z in ((a1, b0), (a1, b0 + 4), (a1, b1 - 4), (a1, b1), (a0 + 3, b0), (a0 + 3, b1)):
        m.set(x, H + 4, z, MC + "quartz_pillar[axis=y]"); m.set(x, H + 5, z, MC + "quartz_pillar[axis=y]"); m.set(x, H + 6, z, STATUE.format("east" if x == a1 else "north" if z == b0 else "south")); m.set(x, H + 7, z, MC + "chiseled_quartz_block")
        m.set(x, H + 8, z, QUARTZ)
    gap(m, x1 - 1, x1 - 1, 33, 34, H + 4, 4)
    for z in (33, 34):
        m.set(x1 - 2, H + 3, z, stairs("quartz", "east")); m.set(x1 - 2, H + 2, z, MARBLE); m.set(x1 - 3, H + 2, z, stairs("quartz", "east"))
        for y in range(H + 3, H + 7):
            m.set(x1 - 3, y, z, None)
        for y in range(H + 4, H + 7):
            m.set(x1 - 2, y, z, None)


def cave(m):
    """The cave of Pan in the west face of the rock: a spring, an altar, candles, what shepherds have left."""
    z = 52
    for x in range(0, 13):
        for a in range(-3, 4):
            for y in range(1, 7):
                if (a / 3.4) ** 2 + ((y - 1) / 5.2) ** 2 + max(0, x - 9) ** 2 / 14 <= 1 and x > -1:
                    m.set(x, y, z + a, None)
            if x > 1:
                m.set(x, 0, z + a, pick([MC + "stone", MC + "moss_block", MC + "gravel"], x, 0, a))
    for a in (-1, 0, 1):
        m.set(11, 1, z + a, QUARTZ if a else MC + "chiseled_quartz_block")
    m.set(11, 2, z, STATUE.format("west")); m.set(10, 1, z - 2, URN); m.set(10, 1, z + 2, CHEST.format("west"))
    m.set(8, 0, z + 2, WATER); m.set(7, 0, z + 2, WATER); m.set(8, 0, z + 1, WATER)
    for x, a in ((9, -2), (6, 2), (5, -2)):
        m.set(x, 1, z + a, MC + "candle[candles=3,lit=true,waterlogged=false]")
    m.set(8, 5, z, d.lantern()) if m.get(8, 6, z) != AIR else None


def acropolis():
    m = new(W, H + 42, D)
    rock(m)
    pave(m, GATE - 4, 60, GATE + 4, 77)                                 # the way of the great procession
    pave(m, GATE - 4, 66, 89, 76)
    pave(m, 29, 14, 45, 66)
    t, _ = temple()
    ox, oz = 48, 11
    for (x, y, z), s in t.blocks.items():                               # the Parthenon, as all Greeks know it from the great temple
        if y > 0 or s != GRASS:
            m.set(ox + x, H + y, oz + z, s)
    for x in range(41):
        for z in range(53):
            m.set(ox + x, H, oz + z, pick(FLAGS, x, 0, z) if min(x, 40 - x, z, 52 - z) > 0 else MARBLE)
            for y in range(1, 34):
                if (x, y, z) in t.carved and (x, y, z) not in t.blocks:
                    m.set(ox + x, H + y, oz + z, None)
    erechtheion(m)
    propylaea(m)
    ascent(m)
    nike(m)
    cave(m)
    promachos(m, 20, 66)
    u = Up(m, 0, H, 0)
    for x in range(66, 73):                                             # great altar before the temple
        for z in range(69, 74):
            u.set(x, 1, z, slab("smooth_quartz") if x in (66, 72) or z in (69, 73) else MARBLE)
    for x in range(68, 71):
        u.set(x, 2, 71, QUARTZ); u.set(x, 3, 71, FIRE if x == 69 else GOLD)
    spot(u, PRAY, 69, 1, 75, "north")
    olive_tree(u, 38, 24, h=4)                                          # her gift to the city
    for a, b in ((-2, 0), (2, 0), (0, -2), (0, 2)):
        u.set(38 + a, 1, 24 + b, stairs("smooth_quartz", "east" if a > 0 else "west" if a < 0 else "south" if b > 0 else "north"))
    for x, z in ((36, 44), (36, 56), (42, 72), (52, 72), (80, 72), (12, 56), (9, 66)):
        herm(u, x, 1, z, "west" if x > 60 else "east")
    for x, z in ((36, 50), (28, 72), (32, 60)):
        d.brazier(u, x, 1, z)
    for x, z in ((14, 58), (9, 60), (30, 10), (22, 10), (42, 8), (91, 40), (92, 60), (8, 28), (84, 80), (76, 84)):
        if inside(x, z) > 7:
            olive_tree(u, x, z, h=3)
    for x, z in ((90, 24), (91, 32), (40, 12), (60, 80), (68, 82), (90, 74)):
        if inside(x, z) > 6.5:
            cypress(u, x, z, h=8)
    bench(u, [(x, 62) for x in (10, 11, 12)], "south"); bench(u, [(x, 78) for x in (62, 63, 64)], "north")
    spot(u, VIEW, 88, 1, 70, "east"); spot(u, TALK, 34, 1, 70, "west")
    for x, z in ((3, 112), (12, 118), (68, 112), (80, 116), (94, 110), (60, 118)):       # at the foot of the rock
        if inside(x, z) < -3:
            (olive_tree if (x + z) % 2 else cypress)(m, x, z)
    return m, (GATE, 1, D - 1)


if __name__ == "__main__":
    m, off = acropolis()
    out = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/greece/wonder/acropolis.blueprint"))
    m.save(out, "wonder/acropolis.blueprint", off)
    print("wrote", out, f"{m.sx}x{m.sy}x{m.sz}", len(m.blocks), "blocks", os.path.getsize(out) // 1024, "KiB")
