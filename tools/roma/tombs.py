"""Old tombs and ruins with traps and treasure (docs/systeme/graeber.md). Written to blueprints/rebuildrome/tombs/:
    python3 tools/roma/tombs.py
What the game reads out of a finished tomb (city/…/tomb/TombService): structure_void = a guard stands here, barrier = the
guardian rises here (lid of the sarcophagus around it), chest / trapped_chest (gas) = treasure, stone_pressure_plate = darts from
the dispensers near it, cracked_deepslate_tiles = floor that gives way.
"""
import math
from voxel import Model, stairs, slab
import details as d
from peoples_parts import MC, SU, st, sl, mix, put, fence, wall, write

GUARD, GUARDIAN = MC + "structure_void", MC + "barrier"
PLATE, WEAK = MC + "stone_pressure_plate[powered=false]", MC + "cracked_deepslate_tiles"
WEB, SPIKE = MC + "cobweb", MC + "pointed_dripstone[thickness=tip,vertical_direction=up,waterlogged=false]"
SOUL = MC + "soul_lantern[hanging=true,waterlogged=false]"
GRASS = MC + "grass_block[snowy=false]"


def chest(facing, gas=False):
    return MC + ("trapped_chest" if gas else "chest") + f"[facing={facing},type=single,waterlogged=false]"


def dispenser(facing):
    return MC + f"dispenser[facing={facing},triggered=false]"


def pot(facing="south"):
    return MC + f"decorated_pot[cracked=false,facing={facing},waterlogged=false]"


def candles(n=3):
    return MC + f"candle[candles={n},lit=true,waterlogged=false]"


def noise(x, y, z, n):
    return (x * 73856093 ^ y * 19349663 ^ z * 83492791) % 1000003 % n


class Tomb:
    """Rooms are dug first, walls, floors and ceilings close around whatever has been dug."""

    def __init__(self, sx, up, down, sz, floor, walls, ceiling):
        self.G = down
        self.m = Model(sx, up + down + 1, sz)
        self.floor, self.walls, self.ceiling = floor, walls, ceiling
        self.dug, self.open = set(), set()
        self.c = sx // 2

    def dig(self, x0, y0, z0, x1, y1, z1):
        """Heights are relative to the ground: 0 = ground layer, −1 = one block below."""
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(y0, y1 + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.dug.add((x, y, z))

    def vault(self, x0, x1, y, z0, z1):
        """Barrel vault over a room, two or three blocks high."""
        w, k = x1 - x0, 1
        while x0 + k <= x1 - k and k <= 2:
            self.dig(x0 + k, y + k - 1, z0, x1 - k, y + k - 1, z1)
            k += 1

    def stairs_down(self, x0, x1, z, y, n, dz=-1, head=4):
        """n steps down along z, starting on height y (feet) at z."""
        for i in range(n):
            self.dig(x0, y - i - 1, z + dz * i, x1, y - i - 1 + head, z + dz * i)
        self.steps = getattr(self, "steps", []) + [(x0, x1, z, y, n, dz)]

    def close(self):
        m, G = self.m, self.G
        for (x, y, z) in list(self.dug):
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        p = (x + dx, y + dy, z + dz)
                        if p in self.dug or p in self.open or m.get(p[0], p[1] + G, p[2]) != MC + "air" and m.get(p[0], p[1] + G, p[2]) != GRASS and "dirt" not in m.get(p[0], p[1] + G, p[2]):
                            continue
                        if p[1] > 0 and m.get(p[0], p[1] + G, p[2]) == MC + "air":
                            continue                                       # above ground a shell is only wanted inside the mound
                        below = (p[0], p[1] + 1, p[2]) in self.dug
                        above = (p[0], p[1] - 1, p[2]) in self.dug
                        s = self.floor if below else self.ceiling if above else self.walls
                        m.set(p[0], p[1] + G, p[2], mix(s, *p) if not isinstance(s, str) else s)
        for (x, y, z) in self.dug:
            m.set(x, y + G, z, None)
        for (x0, x1, z, y, n, dz) in getattr(self, "steps", []):
            for i in range(n):
                for x in range(x0, x1 + 1):
                    m.set(x, y - i - 1 + G, z + dz * i, st(self.step, "south" if dz < 0 else "north"))
                    m.set(x, y - i - 2 + G, z + dz * i, mix(self.walls, x, i, z))

    def set(self, x, y, z, s):
        self.m.set(x, y + self.G, z, s)

    def put(self, x, y, z, s):
        if self.m.get(x, y + self.G, z) == MC + "air":
            self.set(x, y, z, s)

    # ---------------------------------------------------------------- furniture of the dead

    def pit(self, x0, z0, x1, z1, y, deep=4):
        """The floor (height y−1) gives way above spikes; a ladder leads out again."""
        G = self.G
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, z1 + 2):
                inside = x0 <= x <= x1 and z0 <= z <= z1
                for k in range(1, deep + 2):
                    self.set(x, y - 1 - k, z, None if inside and k <= deep else mix(self.walls, x, k, z))
                if inside:
                    self.set(x, y - 1, z, WEAK)
                    self.set(x, y - 1 - deep, z, SPIKE if noise(x, y, z, 5) < 3 else (MC + "bone_block[axis=x]" if noise(x, 1, z, 4) == 0 else None))
        for k in range(1, deep + 1):
            self.set(x0, y - 1 - k, z0, MC + "ladder[facing=south,waterlogged=false]")

    def darts(self, z, y, x0, x1, plates):
        """Plates in the floor of a corridor, dispensers in the walls at chest height."""
        self.set(x0 - 1, y + 1, z, dispenser("east")); self.set(x1 + 1, y + 1, z, dispenser("west"))
        for (x, zz) in plates:
            self.set(x, y, zz, PLATE)

    def sarcophagus(self, x, y, z, stone, lid, along="z"):
        """Two cells long with a lid; the guardian's marker lies in the middle of the lid."""
        for k in (-1, 0, 1):
            a, b = (x, z + k) if along == "z" else (x + k, z)
            self.set(a, y, b, stone)
            self.set(a, y + 1, b, GUARDIAN if k == 0 else sl(lid))

    def webs(self, cells):
        for (x, y, z) in cells:
            self.put(x, y, z, WEB)

    def niches(self, x, y, z0, z1, side, every=2):
        """Urn niches (columbarium) in a side wall."""
        for z in range(z0, z1 + 1, every):
            for k in (0, 2):
                self.set(x, y + k, z, SU + "urn" if noise(x, k, z, 3) else MC + "skeleton_skull[powered=false,rotation=%d]" % (4 if side < 0 else 12))
                self.set(x + side, y + k, z, mix(self.walls, x, k, z)); self.set(x, y + k - 1, z, mix(self.walls, x, k + 3, z))


def mound(t, cx, cz, R, H, steep=0.72, dirt=("dirt", "dirt", "coarse_dirt", "rooted_dirt"), skin=GRASS):
    for x in range(t.m.sx):
        for z in range(t.m.sz):
            r = math.hypot(x - cx, z - cz)
            if r > R:
                continue
            h = int(round(H * (0.5 + 0.5 * math.cos(math.pi * r / (R + 0.5))) ** steep))
            for y in range(0, h + 1):
                t.set(x, y, z, skin if y == h else MC + mix(dirt, x, y, z))
            if h > 0 and noise(x, 3, z, 5) == 0:
                t.set(x, h + 1, z, MC + mix(["short_grass", "short_grass", "fern", "poppy", "dandelion"], x, 1, z))


def height(t, x, z):
    for y in range(t.m.sy - 1 - t.G, -1, -1):
        s = t.m.get(x, y + t.G, z)
        if s != MC + "air" and "grass[" not in s and not s.endswith(("short_grass", "fern", "poppy", "dandelion")):
            return y
    return 0


# ---------------------------------------------------------------------------------------------------- the tombs

def tumulus():
    """Etruscan tumulus: mound on a moulded stone drum; steps, a pit, the banquet room with side chambers, darts, the painted burial chamber."""
    S, Z = 31, 37
    t = Tomb(S, 15, 13, Z, [MC + "polished_tuff", MC + "tuff_bricks", MC + "tuff"], [MC + "tuff_bricks", MC + "tuff_bricks", MC + "tuff", MC + "polished_tuff"], [MC + "tuff", MC + "tuff_bricks"])
    t.step = MC + "tuff_brick"
    c, cz, R = t.c, 16, 13.4
    mound(t, c, cz, R - 1, 9, 0.4)
    for x in range(S):
        for z in range(Z):
            r = math.hypot(x - c, z - cz)
            if R - 1.6 < r <= R:                                              # the drum
                for y in range(0, 4):
                    t.set(x, y, z, MC + ("chiseled_tuff_bricks" if y == 2 and (x + z) % 3 == 0 else "polished_tuff" if y in (0, 3) else mix(["tuff_bricks", "tuff_bricks", "tuff", "mossy_stone_bricks"], x, y, z)))
                t.set(x, 4, z, MC + "tuff_brick_slab[type=bottom,waterlogged=false]" if noise(x, 4, z, 6) else None)
    # cypress-like cippus on top
    top = height(t, c, cz)
    for k in range(1, 4):
        t.set(c, top + k, cz, MC + ("polished_tuff" if k == 1 else "tuff_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]" if k == 2 else "chiseled_tuff"))
    F = -8                                                                     # feet height downstairs
    # way in from the south
    t.dig(c - 1, 1, 28, c + 1, 3, 32)
    t.stairs_down(c - 1, c + 1, 28, 1, 9)
    t.dig(c - 1, F, 15, c + 1, F + 2, 19)                                      # passage with the pit
    t.dig(c - 4, F, 9, c + 4, F + 3, 14); t.vault(c - 4, c + 4, F + 4, 9, 14)   # banquet room
    t.dig(c - 10, F, 9, c - 6, F + 2, 14); t.dig(c - 5, F, 12, c - 5, F + 1, 12)
    t.dig(c + 6, F, 9, c + 10, F + 2, 14); t.dig(c + 5, F, 12, c + 5, F + 1, 12)
    t.dig(c - 1, F, 7, c + 1, F + 2, 8)                                        # dart corridor
    t.dig(c - 4, F, 1, c + 4, F + 3, 6); t.vault(c - 4, c + 4, F + 4, 1, 6)     # burial chamber
    t.close()
    # portal
    for y in range(1, 6):
        for dx in (-2, 2):
            t.set(c + dx, y, 29, MC + "polished_tuff")
    for dx in range(-2, 3):
        t.set(c + dx, 4, 29, MC + "chiseled_tuff"); t.set(c + dx, 5, 29, MC + "tuff_brick_slab[type=bottom,waterlogged=false]" if abs(dx) == 2 else MC + "tuff_bricks")
    for z in range(30, Z):
        for dx in range(-3, 4):
            for y in range(0, 7):
                if abs(dx) <= 1:
                    t.set(c + dx, y, z, (MC + mix(["gravel", "coarse_dirt", "dirt_path"], dx, 0, z)) if y == 0 else None)
                elif abs(dx) == 2 and z <= 33 and y <= 1:
                    t.set(c + dx, y, z, MC + "tuff_bricks" if y == 0 else MC + "tuff_brick_wall[east=none,north=low,south=low,up=true,waterlogged=false,west=none]")
    # passage: pit
    t.pit(c - 1, 16, c + 1, 17, F)
    t.set(c, F + 2, 19, SOUL)
    # banquet room: painted frieze, couches, table
    for x in range(c - 4, c + 5):
        for z in (9, 14):
            t.set(x, F + 3, z + (-1 if z == 9 else 1), MC + ("red_terracotta" if x % 2 else "yellow_terracotta"))
    for z in range(9, 15):
        for x in (c - 5, c + 5):
            t.set(x, F + 3, z, MC + ("red_terracotta" if z % 2 else "yellow_terracotta"))
    for (x, z, f) in ((c - 4, 9, "east"), (c - 4, 10, "east"), (c + 4, 9, "west"), (c + 4, 10, "west")):
        t.set(x, F, z, st(MC + "tuff_brick", "west" if f == "east" else "east"))
    t.set(c, F, 11, MC + "polished_tuff_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"); t.set(c, F + 1, 11, MC + "tuff_slab[type=bottom,waterlogged=false]")
    t.set(c - 4, F, 14, pot("east")); t.set(c + 4, F, 14, SU + "urn"); t.set(c + 3, F, 14, SU + "urn")
    t.set(c, F + 5, 11, SOUL)
    t.set(c - 2, F, 12, GUARD); t.set(c + 2, F, 12, GUARD)
    # west room: robbers were here, and one of them stayed
    t.set(c - 10, F, 9, MC + "skeleton_skull[powered=false,rotation=6]"); t.set(c - 9, F, 9, MC + "bone_block[axis=z]"); t.set(c - 10, F, 13, chest("east", True)); t.set(c - 7, F, 9, pot()); t.set(c - 8, F + 2, 11, SOUL)
    t.set(c - 10, F, 11, MC + "cracked_stone_bricks"); t.webs([(c - 6, F + 2, 9), (c - 10, F + 2, 14), (c - 9, F + 2, 14)])
    # east room: the women's chamber
    t.set(c + 10, F, 10, st(MC + "tuff_brick", "east")); t.set(c + 10, F, 11, st(MC + "tuff_brick", "east")); t.set(c + 10, F, 13, chest("west")); t.set(c + 9, F, 9, SU + "urn"); t.set(c + 8, F + 2, 11, SOUL)
    t.set(c + 7, F, 14, pot("north")); t.set(c + 8, F, 10, GUARD); t.webs([(c + 6, F + 2, 14), (c + 10, F + 2, 9)])
    # darts
    t.darts(8, F, c - 1, c + 1, [(c, 8), (c - 1, 7), (c + 1, 7)])
    # burial chamber
    for z in range(1, 7):
        for x in (c - 5, c + 5):
            t.set(x, F + 2, z, MC + ("red_terracotta" if z % 2 else "orange_terracotta")); t.set(x, F + 3, z, MC + ("cyan_terracotta" if z % 3 == 0 else "yellow_terracotta"))
    for x in range(c - 4, c + 5):
        t.set(x, F + 2, 0, MC + ("red_terracotta" if x % 2 else "orange_terracotta")); t.set(x, F + 3, 0, MC + ("chiseled_tuff_bricks" if x == c else "yellow_terracotta"))
    for x in range(c - 2, c + 3):
        for z in range(1, 5):
            t.set(x, F - 1, z, MC + "polished_tuff")
    t.sarcophagus(c, F, 3, MC + "chiseled_tuff_bricks", MC + "polished_tuff")
    for dx in (-2, 2):
        t.set(c + dx, F, 1, candles(4)); t.set(c + dx, F, 5, candles(2))
    t.set(c - 4, F, 1, MC + "gold_block"); t.set(c + 4, F, 1, MC + "gold_block"); t.set(c - 4, F, 2, chest("east")); t.set(c + 4, F, 2, chest("west")); t.set(c - 4, F, 4, SU + "urn"); t.set(c + 4, F, 4, pot("west"))
    t.set(c, F + 5, 4, SOUL)
    t.set(c - 3, F, 6, GUARD); t.set(c + 3, F, 6, GUARD)
    return t.m, (c, t.G + 1, Z - 1)


def tholos():
    """Mycenaean beehive tomb: open passage between stone walls, relieving triangle, the great vault – looted long ago; the real grave lies below."""
    S, Z = 31, 43
    W = [MC + "stone_bricks", MC + "andesite", MC + "polished_andesite", MC + "mossy_stone_bricks", MC + "stone_bricks", MC + "cracked_stone_bricks"]
    t = Tomb(S, 17, 13, Z, [MC + "andesite", MC + "polished_andesite", MC + "stone_bricks"], W, W)
    t.step = MC + "stone_brick"
    c, cz = t.c, 14
    mound(t, c, cz, 14.5, 13)
    for y in range(1, 11):                                                     # the vault
        r = 5.6 * math.sqrt(max(0, 1 - (y / 11.5) ** 1.7))
        for x in range(c - 6, c + 7):
            for z in range(cz - 6, cz + 7):
                if math.hypot(x - c, z - cz) <= r:
                    t.dig(x, y, z, x, y, z)
    t.dig(c - 1, 1, cz + 5, c + 1, 4, cz + 13)
    F = -8
    t.dig(c + 6, 1, cz - 1, c + 8, 3, cz + 1)                                  # side chamber with the shaft
    t.stairs_down(c + 7, c + 8, cz - 2, 1, 9)
    t.dig(c + 7, F, cz - 13, c + 8, F + 2, cz - 11)
    t.dig(c - 1, F, cz - 13, c + 6, F + 2, cz - 12)                            # passage west, pit, darts
    t.dig(c - 9, F, cz - 13, c - 2, F + 3, cz - 5); t.vault(c - 9, c - 2, F + 4, cz - 13, cz - 5)
    t.close()
    # facade: lintel, triangle, half columns; the walls of the passage fall to the ground outside
    f = cz + 12
    for y in range(1, 10):
        for dx in range(-4, 5):
            if y <= 9 - abs(dx) // 2 and not (abs(dx) <= 1 and y <= 4):
                t.set(c + dx, y, f, mix(W, dx, y, 1))
    for dx in range(-2, 3):
        t.set(c + dx, 5, f, MC + "polished_andesite")
    for (dx, y) in ((-1, 6), (0, 6), (1, 6), (0, 7)):
        t.set(c + dx, y, f, MC + ("red_terracotta" if (dx + y) % 2 else "chiseled_stone_bricks"))
    for dx in (-2, 2):
        for y in range(1, 5):
            t.set(c + dx, y, f + 1, MC + ("green_glazed_terracotta[facing=south]" if False else "mossy_stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"))
    for z in range(f + 1, Z):
        h = max(1, 7 - (z - f) // 2)
        for dx in range(-4, 5):
            for y in range(0, 14):
                if abs(dx) <= 1:
                    t.set(c + dx, y, z, MC + mix(["gravel", "andesite", "coarse_dirt"], dx, 0, z) if y == 0 else None)
                elif abs(dx) == 2:
                    if t.m.get(c + dx, y + t.G, z).endswith("up=true,waterlogged=false,west=none]"):
                        continue
                    t.set(c + dx, y, z, mix(W, dx, y, z) if y <= h else None)
                else:
                    top = h - (abs(dx) - 2)
                    t.set(c + dx, y, z, (GRASS if y == top else MC + "dirt") if y <= top else None)
    # the vault: robbed, birds and roots
    for (x, z, s) in ((c - 4, cz, pot("east")), (c - 3, cz - 3, MC + "bone_block[axis=x]"), (c + 2, cz - 4, SU + "urn"), (c - 2, cz + 3, MC + "cobblestone_slab[type=bottom,waterlogged=false]"), (c + 3, cz + 3, WEB)):
        t.put(x, 1, z, s)
    t.set(c, 0, cz, MC + "chiseled_stone_bricks"); t.put(c, 10, cz, MC + "hanging_roots[waterlogged=false]")
    t.put(c - 3, 1, cz + 1, GUARD); t.put(c + 1, 1, cz - 3, GUARD)
    t.set(c, 1, cz, MC + "soul_campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    t.set(c + 5, 1, cz, None); t.set(c + 5, 2, cz, None); t.set(c + 5, 3, cz, MC + "polished_andesite")
    t.put(c + 8, 1, cz + 1, chest("west")); t.webs([(c + 6, 3, cz + 1), (c + 8, 3, cz - 1)]); t.set(c + 7, 3, cz, SOUL)
    # below
    t.set(c + 7, F + 2, cz - 11, SOUL)
    t.pit(c + 3, cz - 13, c + 4, cz - 12, F)
    t.set(c, F + 1, cz - 14, dispenser("south")); t.set(c, F + 1, cz - 11, dispenser("north")); t.set(c, F, cz - 13, PLATE); t.set(c, F, cz - 12, PLATE)
    for z in range(cz - 12, cz - 5, 3):
        for x in (c - 9, c - 2):
            if (x, z) != (c - 2, cz - 12):
                for y in range(0, 4):
                    t.set(x, F + y, z, MC + ("chiseled_stone_bricks" if y == 3 else "polished_andesite"))
    g, k = c - 6, cz - 7
    for x in range(g - 1, g + 2):
        for z in range(k - 2, k + 2):
            t.set(x, F - 1, z, MC + "chiseled_stone_bricks")
    t.sarcophagus(g, F, k, MC + "polished_andesite", MC + "polished_andesite")
    t.set(c - 9, F, cz - 5, chest("east")); t.set(c - 2, F, cz - 5, chest("west", True)); t.set(c - 8, F, cz - 5, MC + "gold_block"); t.set(c - 3, F, cz - 5, SU + "urn"); t.set(c - 9, F, cz - 13, chest("south"))
    t.set(c - 8, F, cz - 13, candles(3)); t.set(g - 2, F, k + 1, candles(4)); t.set(g + 2, F, k + 1, candles(4)); t.set(g, F + 5, cz - 9, SOUL)
    t.put(c - 7, F, cz - 11, GUARD); t.put(c - 4, F, cz - 11, GUARD); t.webs([(c - 3, F + 3, cz - 13), (c - 8, F + 3, cz - 6)])
    return t.m, (c, t.G + 1, Z - 1)


def templum():
    """Ruined temple; behind the fallen statue steps lead down into the crypt of a founder."""
    S, Z = 27, 37
    Q, SM = MC + "quartz_block", MC + "smooth_quartz"
    W = [MC + "stone_bricks", MC + "smooth_stone", MC + "stone_bricks", MC + "cracked_stone_bricks", MC + "mossy_stone_bricks"]
    t = Tomb(S, 14, 13, Z, [MC + "polished_andesite", MC + "smooth_stone", MC + "stone_bricks"], W, W)
    t.step = MC + "stone_brick"
    c = t.c
    F = -8
    t.stairs_down(c - 1, c + 1, 14, 3, 11, dz=1)                               # from the cella southwards, under the temple
    t.dig(c - 1, F, 25, c + 1, F + 2, 27)
    t.dig(c - 5, F, 26, c + 5, F + 3, 31); t.vault(c - 5, c + 5, F + 4, 26, 31)
    t.dig(c - 11, F, 28, c - 6, F + 2, 30)
    t.dig(c + 6, F, 28, c + 8, F + 2, 30)
    t.dig(c + 7, F, 12, c + 8, F + 2, 27)                                      # long dart passage north
    t.dig(c - 6, F, 4, c + 8, F + 3, 11); t.vault(c - 6, c + 8, F + 4, 4, 11)
    # podium first, so that the walls of the crypt keep clear of it
    for x in range(4, S - 4):
        for z in range(5, 32):
            for y in range(0, 3):
                edge = min(x - 4, S - 5 - x, z - 5, 31 - z)
                if edge >= (1 if y == 2 else 0):
                    t.set(x, y, z, MC + mix(["stone_bricks", "stone_bricks", "mossy_stone_bricks", "andesite", "cracked_stone_bricks"], x, y, z) if edge < 2 else MC + "stone")
    for x in range(5, S - 5):
        for z in range(6, 31):
            t.set(x, 2, z, SM if noise(x, 2, z, 6) else MC + mix(["mossy_cobblestone", "cracked_stone_bricks", "gravel"], x, 2, z))
    t.close()
    for i, z in enumerate(range(32, 36)):                                       # front steps
        for x in range(c - 5, c + 6):
            if i < 3:
                t.set(x, 2 - i, z, st(MC + "stone_brick", "north") if noise(x, i, z, 7) else MC + "stone_brick_slab[type=bottom,waterlogged=false]")
                for y in range(0, 2 - i):
                    t.set(x, y, z, MC + "stone_bricks")
    # columns: whole, broken, fallen
    cols = [(x, z) for x in (6, S - 7) for z in range(7, 31, 4)] + [(x, 30) for x in (10, 16)] + [(x, 7) for x in (10, 16)]
    for i, (x, z) in enumerate(cols):
        h = [7, 3, 7, 5, 1, 7, 2, 7, 4, 7, 7, 2, 6, 7, 3, 7][i % 16]
        t.set(x, 3, z, Q)
        for y in range(4, 3 + h):
            t.set(x, y, z, MC + "quartz_pillar[axis=y]")
        if h == 7:
            t.set(x, 10, z, MC + "chiseled_quartz_block"); t.set(x, 11, z, SM)
        elif h > 2:
            t.put(x, 3 + h, z, MC + "quartz_slab[type=bottom,waterlogged=false]")
    for z in range(23, 31):                                                      # what is left of the architrave
        if noise(6, 11, z, 4):
            t.set(6, 11, z, SM); t.set(6, 12, z, MC + "smooth_quartz_slab[type=bottom,waterlogged=false]" if noise(6, 12, z, 3) else None)
    for (x0, z, ax, n) in ((9, 27, "x", 4), (18, 22, "x", 3)):                    # drums on the ground
        for k in range(n):
            t.put(x0 + k, 3, z, MC + f"quartz_pillar[axis={ax}]")
    # cella: walls up to different heights, the statue lies in front of its base
    for x in range(9, 18):
        for z in range(10, 23):
            if x in (9, 17) or z in (10, 22):
                h = 1 + noise(x // 2, 5, z // 2, 6)
                if z == 22 and abs(x - c) <= 1:
                    continue
                for y in range(3, 3 + h):
                    t.set(x, y, z, MC + mix(["quartz_bricks", "quartz_block", "quartz_bricks", "stone_bricks"], x, y, z))
    for x in range(c - 1, c + 2):
        t.set(x, 3, 12, Q); t.set(x, 4, 12, MC + "quartz_slab[type=bottom,waterlogged=false]")
    t.set(c - 2, 3, 13, None)
    for (x, z, s) in ((c - 3, 18, MC + "quartz_pillar[axis=x]"), (c - 2, 18, MC + "quartz_pillar[axis=x]"), (c - 4, 18, MC + "chiseled_quartz_block"), (c + 3, 20, pot()), (c - 3, 11, SU + "urn"), (c + 3, 11, MC + "quartz_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]")):
        t.put(x, 3, z, s)
    for x in range(S):
        for z in range(Z):
            if noise(x, 21, z, 17) == 0 and not (4 <= x < S - 4 and 5 <= z < 35):
                t.put(x, 1, z, MC + mix(["mossy_cobblestone", "quartz_slab[type=bottom,waterlogged=false]", "stone_brick_slab[type=bottom,waterlogged=false]", "cobblestone"], x, 0, z))
    for (x, z) in ((7, 9), (S - 8, 25), (12, 25), (15, 9)):
        t.put(x, 3, z, MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]")
    # crypt: hall of urns
    for dx in (-1, 1):
        t.set(c + dx * 6, F + 2, 26, SOUL) if False else None
    for x in range(c - 4, c + 5, 2):
        t.set(x, F + 1, 32, SU + "urn"); t.set(x, F + 1, 33, mix(W, x, 1, 33)); t.set(x, F, 32, mix(W, x, 0, 32)); t.set(x, F + 2, 32, mix(W, x, 2, 32))
    t.set(c, F + 5, 29, SOUL); t.set(c - 3, F, 31, pot("north")); t.set(c + 3, F, 31, SU + "urn"); t.put(c - 3, F, 28, GUARD); t.put(c + 3, F, 28, GUARD)
    t.put(c - 4, F, 27, candles(3)); t.put(c + 4, F, 30, candles(3)); t.put(c + 4, F, 27, candles(2))
    t.pit(c - 8, 28, c - 7, 30, F)
    t.set(c - 11, F, 29, chest("east")); t.set(c - 11, F, 28, MC + "gold_block"); t.set(c - 11, F, 30, SU + "urn"); t.set(c - 10, F + 2, 29, SOUL)
    # dart passage: two pairs
    for z in (22, 17):
        t.set(c + 6, F + 1, z, dispenser("east")); t.set(c + 9, F + 1, z, dispenser("west"))
    for (x, z) in ((c + 7, 23), (c + 8, 22), (c + 7, 18), (c + 8, 16)):
        t.set(x, F, z, PLATE)
    t.set(c + 7, F + 2, 25, SOUL); t.set(c + 8, F + 2, 14, SOUL); t.webs([(c + 7, F + 2, 20), (c + 8, F + 2, 19), (c + 7, F + 2, 12)])
    # founder's hall
    for x in range(c - 5, c + 9, 3):
        for z in (4, 11):
            if (x, z) in ((c + 7, 11), (c + 8, 11)):
                continue
            for y in range(0, 4):
                t.set(x, F + y, z, MC + "quartz_pillar[axis=y]" if y < 3 else MC + "chiseled_quartz_block")
    for x in range(c - 5, c + 1):
        for z in range(6, 10):
            t.set(x, F - 1, z, SM if (x + z) % 2 else MC + "polished_andesite")
    t.sarcophagus(c - 4, F, 7, Q, SM)
    t.set(c - 6, F, 5, chest("east")); t.set(c - 6, F, 10, chest("east", True)); t.set(c - 6, F, 7, MC + "gold_block"); t.set(c - 6, F, 8, candles(4)); t.set(c - 6, F, 6, candles(4)); t.set(c + 8, F, 5, chest("west"))
    t.set(c - 1, F + 5, 7, SOUL); t.set(c + 4, F + 5, 7, SOUL)
    t.put(c, F, 6, GUARD); t.put(c, F, 9, GUARD); t.put(c + 4, F, 7, GUARD); t.webs([(c + 8, F + 3, 4), (c - 6, F + 3, 11), (c - 5, F + 3, 5)])
    return t.m, (c, t.G + 1, Z - 1)


def barrow():
    """Passage grave of the north: a long mound with kerb stones, a gallery of boulders with side cells, the chief at its end."""
    S, Z = 21, 37
    W = [MC + "stone", MC + "cobblestone", MC + "mossy_cobblestone", MC + "andesite", MC + "stone"]
    t = Tomb(S, 10, 12, Z, [MC + "gravel", MC + "coarse_dirt", MC + "cobblestone"], W, [MC + "stone", MC + "deepslate", MC + "stone"])
    t.step = MC + "cobblestone"
    c = t.c
    for x in range(S):
        for z in range(2, 32):
            e = max(abs(x - c) / 9.0, abs(z - 16.5) / 15.5)
            q = math.hypot(abs(x - c) / 9.2, max(0, abs(z - 16.5) - 7) / 8.5)
            if q > 1:
                continue
            h = int(round(6.4 * math.sqrt(max(0, 1 - q * q))))
            for y in range(0, h + 1):
                t.set(x, y, z, GRASS if y == h else MC + mix(["dirt", "coarse_dirt", "dirt"], x, y, z))
            if q > 0.86:
                n = 1 + noise(x, 9, z, 3)
                for y in range(0, n + 1):
                    t.set(x, y, z, mix(W, x, y, z))
            elif noise(x, 3, z, 6) == 0:
                t.set(x, h + 1, z, MC + mix(["fern", "short_grass", "short_grass"], x, 1, z))
    F = -5
    t.dig(c - 1, 1, 26, c + 1, 3, 33)
    t.stairs_down(c - 1, c + 1, 26, 1, 6)
    t.dig(c - 1, F, 10, c + 1, F + 2, 20)
    for z in (18, 14):
        t.dig(c - 5, F, z - 1, c - 2, F + 2, z + 1); t.dig(c + 2, F, z - 1, c + 5, F + 2, z + 1)
    t.dig(c - 4, F, 3, c + 4, F + 3, 9)
    t.close()
    # portal of three giant stones
    for z in (30, 31):
        for y in range(0, 4):
            t.set(c - 2, y, z, mix(W, 0, y, z)); t.set(c + 2, y, z, mix(W, 4, y, z))
        for dx in range(-3, 4):
            t.set(c + dx, 4, z, MC + "stone"); t.set(c + dx, 5, z, MC + ("mossy_cobblestone_slab[type=bottom,waterlogged=false]" if noise(dx, 5, z, 2) else "moss_carpet"))
    for z in range(30, Z):
        for dx in (-1, 0, 1):
            t.set(c + dx, 0, z, MC + mix(["gravel", "coarse_dirt", "dirt_path"], dx, 0, z))
            for y in (1, 2, 3):
                t.set(c + dx, y, z, None)
    for (x, z) in ((c - 5, 34), (c + 5, 34), (c - 8, 33), (c + 8, 33)):                 # standing stones
        for y in range(1, 3 + noise(x, 0, z, 3)):
            t.set(x, y, z, mix(W, x, y, z))
    # gallery
    t.set(c, F + 2, 20, SOUL); t.set(c, F + 2, 12, SOUL)
    t.set(c - 5, F, 18, chest("east")); t.set(c - 5, F, 17, MC + "bone_block[axis=z]"); t.set(c + 5, F, 18, SU + "urn"); t.set(c + 5, F, 19, MC + "skeleton_skull[powered=false,rotation=10]"); t.set(c + 4, F, 18, GUARD)
    t.set(c - 5, F, 14, SU + "urn"); t.set(c - 4, F, 14, GUARD); t.set(c + 5, F, 14, chest("west", True)); t.set(c + 5, F, 13, MC + "bone_block[axis=y]")
    t.pit(c - 1, 15, c + 1, 16, F, deep=4)
    t.set(c - 2, F + 1, 11, dispenser("east")); t.set(c + 2, F + 1, 11, dispenser("west")); t.set(c, F, 11, PLATE); t.set(c - 1, F, 11, PLATE)
    # the chief's chamber
    for (x, z) in ((c - 4, 3), (c + 4, 3), (c - 4, 9), (c + 4, 9)):
        for y in range(0, 4):
            t.set(x, F + y, z, MC + "deepslate")
    t.sarcophagus(c, F, 5, MC + "cobblestone", MC + "stone")
    for (x, z, s) in ((c - 3, 3, MC + "gold_block"), (c + 3, 3, chest("south")), (c - 4, 5, chest("east")), (c + 4, 5, SU + "urn"), (c - 2, 3, candles(3)), (c + 2, 3, candles(3)), (c + 4, 7, pot("west")), (c - 4, 7, MC + "bone_block[axis=x]")):
        t.set(x, F, z, s)
    t.set(c, F + 3, 7, SOUL); t.put(c - 3, F, 8, GUARD); t.put(c + 3, F, 8, GUARD); t.webs([(c - 3, F + 3, 4), (c + 3, F + 3, 8), (c + 4, F + 2, 18)])
    return t.m, (c, t.G + 1, Z - 1)


def kurgan():
    """Steppe mound: the robbers' shaft from the top, timbered galleries, horses at the king's side, much gold."""
    S, Z = 33, 33
    LOGS = MC + "stripped_spruce_log[axis=y]"
    W = [MC + "stripped_spruce_log[axis=y]", MC + "spruce_planks", MC + "stripped_spruce_log[axis=y]", MC + "spruce_log[axis=y]"]
    t = Tomb(S, 17, 11, Z, [MC + "spruce_planks", MC + "coarse_dirt", MC + "spruce_planks"], W, [MC + "spruce_log[axis=x]"])
    t.step = MC + "spruce"
    c = t.c
    mound(t, c, c, 15.4, 12)
    for a in range(0, 360, 6):                                                    # ring of low stones
        x, z = int(round(c + 15.6 * math.cos(math.radians(a)))), int(round(c + 15.6 * math.sin(math.radians(a))))
        t.set(x, 0, z, MC + "cobblestone"); t.set(x, 1, z, MC + mix(["andesite", "cobblestone", "mossy_cobblestone"], x, 1, z))
    F = -7
    top = height(t, c, c)
    t.dig(c + 4, F + 3, c + 4, c + 5, top + 2, c + 5)                              # the shaft
    t.dig(c + 3, F, c + 3, c + 7, F + 3, c + 7)
    t.dig(c + 4, F, c - 3, c + 5, F + 2, c + 2)                                    # gallery north, pit
    t.dig(c + 1, F, c - 10, c + 9, F + 3, c - 4)                                   # horses
    t.dig(c - 4, F, c - 8, c, F + 2, c - 7)                                        # darts
    t.dig(c - 13, F, c - 11, c - 5, F + 4, c - 2)                                  # the king
    t.dig(c - 10, F, c - 1, c - 8, F + 2, c + 3); t.dig(c - 11, F, c + 4, c - 7, F + 2, c + 7)
    t.close()
    for y in range(F, height(t, c + 4, c + 6) + 1):
        t.set(c + 4, y, c + 5, MC + "ladder[facing=north,waterlogged=false]")
        t.set(c + 4, y, c + 6, MC + "spruce_planks") if y > F + 3 else t.set(c + 4, y, c + 6, LOGS)
    for (x, z) in ((c + 3, c + 4), (c + 6, c + 5), (c + 3, c + 5), (c + 6, c + 4), (c + 5, c + 3)):
        h = height(t, x, z)
        t.set(x, h + 1, z, MC + mix(["coarse_dirt", "gravel", "spruce_slab[type=bottom,waterlogged=false]"], x, h, z))
    # stone warrior on top
    for k, s in enumerate(("andesite", "andesite_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]", "chiseled_stone_bricks")):
        t.set(c - 1, height(t, c - 1, c - 1) + 1, c - 1, MC + s)
    # foot of the shaft: the robbers' camp
    t.set(c + 7, F, c + 3, MC + "skeleton_skull[powered=false,rotation=2]"); t.set(c + 7, F, c + 7, MC + "barrel[facing=up,open=false]"); t.set(c + 3, F, c + 7, chest("north")); t.set(c + 6, F + 3, c + 4, SOUL); t.webs([(c + 7, F + 3, c + 7), (c + 3, F + 3, c + 3)])
    t.pit(c + 4, c - 1, c + 5, c, F)
    # horses with their gold
    for (x, z) in ((c + 3, c - 9), (c + 6, c - 9), (c + 3, c - 6), (c + 7, c - 6)):
        t.set(x, F, z, MC + "bone_block[axis=x]"); t.set(x + 1, F, z, MC + "bone_block[axis=x]"); t.set(x + 1, F + 1, z, MC + "skeleton_skull[powered=false,rotation=4]")
    t.set(c + 9, F, c - 10, chest("west")); t.set(c + 9, F, c - 4, SU + "urn"); t.set(c + 5, F + 3, c - 7, SOUL); t.put(c + 1, F, c - 5, GUARD); t.put(c + 8, F, c - 8, GUARD)
    t.set(c - 2, F + 1, c - 9, dispenser("south")); t.set(c - 2, F + 1, c - 6, dispenser("north")); t.set(c - 2, F, c - 8, PLATE); t.set(c - 1, F, c - 7, PLATE)
    # the king's chamber
    for (x, z) in ((c - 13, c - 11), (c - 5, c - 11), (c - 13, c - 2), (c - 5, c - 2), (c - 13, c - 7), (c - 5, c - 4)):
        for y in range(0, 5):
            t.set(x, F + y, z, MC + "spruce_log[axis=y]")
    for x in range(c - 12, c - 5):
        for z in range(c - 10, c - 5):
            t.set(x, F - 1, z, MC + ("red_wool" if (x + z) % 2 else "yellow_wool") if x in (c - 12, c - 6) or z in (c - 10, c - 6) else MC + "red_wool")
    t.sarcophagus(c - 9, F, c - 8, MC + "gold_block", MC + "spruce")
    for (x, z, s) in ((c - 12, c - 11, chest("south")), (c - 6, c - 11, chest("south", True)), (c - 10, c - 11, MC + "gold_block"), (c - 8, c - 11, MC + "gold_block"), (c - 9, c - 11, candles(4)), (c - 13, c - 9, SU + "urn"), (c - 13, c - 5, pot("east")), (c - 5, c - 10, SU + "urn"),
                      (c - 12, c - 3, candles(3)), (c - 6, c - 3, candles(3))):
        t.set(x, F, z, s)
    t.set(c - 9, F + 4, c - 5, SOUL); t.put(c - 11, F, c - 4, GUARD); t.put(c - 7, F, c - 4, GUARD); t.webs([(c - 12, F + 4, c - 10), (c - 6, F + 4, c - 3)])
    # the servants' room behind him
    t.set(c - 11, F, c + 7, chest("north")); t.set(c - 7, F, c + 7, SU + "urn"); t.set(c - 9, F, c + 7, MC + "bone_block[axis=x]"); t.set(c - 9, F + 2, c + 5, SOUL); t.put(c - 9, F, c + 4, GUARD)
    return t.m, (c, t.G + 1, Z - 1)


PIECES = {"tumulus": tumulus, "tholos": tholos, "templum": templum, "barrow": barrow, "kurgan": kurgan}

if __name__ == "__main__":
    write(PIECES, "tombs")
