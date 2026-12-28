"""What stands beside the broad streets of the other peoples (docs/systeme/stadtplaner.md): the pieces of aeterna_via.py under the same names, but palms and
sphinxes on the Nile, carved posts and oaks in Gaul and Germania, stone men and horse-tails on the steppe. Written to blueprints/rebuildrome/rome/via/<people>.
What a people does not have of its own is taken from Rome (city/Avenue).

    python3 tools/roma/via_gentium.py [people ...]

As there: the road runs along x south of a piece (+z), anchor = middle on the ground, y = 0 is the ground. Trees, statues and fires stand on 3x3, a fountain on 5x5,
a bench on 5x3; crowns may reach further.
"""
import os
import sys

from urbs import PORPHYRY
from squares import new, spot, bench, olive_tree, WET, SIT
from peoples_parts import MC, NS, SU, st, sl, fence, wall, mix, put, banner
from peoples import log
from peoples_orient import palm
from peoples_aegyptus import lotus_pillar, obelisk
from peoples_germania import god_post, birch
from peoples_gallia import oak, boar
from peoples_scythia import standard, stele

R = "rebuildrome:"
FIRE = MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"
ROD = MC + "lightning_rod[facing=up,powered=false,waterlogged=false]"
STEP = ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south"))
LEAF = MC + "{}_leaves[distance=1,persistent=true,waterlogged=false]"
GOLD, SAND, CUT, CHIS = R + "gilded_stone", MC + "smooth_sandstone", MC + "cut_sandstone", MC + "chiseled_sandstone"
LAWN = MC + "moss_block"


def bed(m, c, kerb, soil=LAWN):
    """Ground round a tree with flush corners of stone."""
    for x in range(c - 1, c + 2):
        for z in range(c - 1, c + 2):
            m.set(x, 0, z, kerb if x != c and z != c else soil)


def fir(h, wide=1):
    m = new(5, h + 4, 5)
    bed(m, 2, MC + "mossy_cobblestone")
    leaf = NS + "fir_leaves[distance=1,persistent=true,waterlogged=false]"
    for y in range(1, h):
        m.set(2, y, 2, MC + "spruce_log[axis=y]")
    for y in range(2, h + 2):
        k = (h + 1 - y)
        r = 0 if k < 2 else 2 if wide > 1 and k > 4 and k % 3 == 0 else 1
        for x in range(5):
            for z in range(5):
                a, b = abs(x - 2), abs(z - 2)
                if a + b <= r and (a + b or y >= h):
                    put(m, x, y, z, leaf)
    return m, (2, 1, 2)


def palms(h, kerb):
    m = new(9, h + 4, 9)
    bed(m, 4, kerb)
    palm(m, 4, 4, 1, h, soil=LAWN)
    for x, z in ((3, 4), (5, 4), (4, 3), (4, 5)):
        m.set(x, 1, z, MC + ("fern" if x == 4 else "short_grass"))
    return m, (4, 1, 4)


# ------------------------------------------------------------------ the Nile

def sphinx(head):
    """Lying on its plinth, forepaws towards the road."""
    m = new(3, 7, 3)
    blue = MC + "cyan_terracotta" if head == "king" else SAND
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, CUT); m.set(x, 1, z, CHIS if z == 2 and x == 1 else CUT)
    m.set(1, 2, 0, st(SAND, "south")); m.set(1, 2, 1, SAND)
    m.set(0, 2, 2, sl(SAND)); m.set(2, 2, 2, sl(SAND)); m.set(1, 2, 2, SAND)
    m.set(0, 2, 1, st(SAND, "east")); m.set(2, 2, 1, st(SAND, "west")); m.set(0, 2, 0, sl(SAND)); m.set(2, 2, 0, sl(SAND))
    m.set(1, 3, 1, blue); m.set(1, 4, 1, blue)
    if head == "king":
        m.set(1, 3, 2, st(SAND, "north", "top")); m.set(1, 4, 2, SAND)
        m.set(0, 4, 1, MC + "cyan_terracotta"); m.set(2, 4, 1, MC + "cyan_terracotta"); m.set(0, 3, 1, st(SAND, "east", "top")); m.set(2, 3, 1, st(SAND, "west", "top"))
        m.set(1, 5, 1, st(R + "gilded_stone", "north") if False else GOLD); m.set(1, 5, 2, sl(SAND))
    else:                                                                  # the ram of Amun with the disc between his horns
        m.set(1, 3, 2, SAND); m.set(1, 4, 2, sl(SAND)); m.set(0, 4, 1, wall(MC + "sandstone")); m.set(2, 4, 1, wall(MC + "sandstone"))
        m.set(1, 5, 1, GOLD)
    return m, (1, 1, 1)


def nile_obelisk():
    m = new(3, 14, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, CUT)
    obelisk(m, 1, 1, 8)
    return m, (1, 1, 1)


def falcon():
    """Horus on a painted pillar."""
    m = new(3, 10, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, CUT)
    m.set(1, 1, 1, CHIS)
    for dx, dz, f in STEP:
        m.set(1 + dx, 1, 1 + dz, st(SAND, f))
    for y in range(2, 5):
        m.set(1, y, 1, MC + ("red_terracotta" if y == 3 else "smooth_sandstone"))
    m.set(1, 5, 1, CUT)
    for dx, dz, f in STEP:
        m.set(1 + dx, 5, 1 + dz, st(SAND, f, "top"))
    m.set(1, 6, 1, MC + "cyan_terracotta"); m.set(1, 6, 0, st(MC + "deepslate_tile", "south")); m.set(1, 7, 1, GOLD); m.set(1, 7, 2, MC + "stone_button[face=wall,facing=south,powered=false]")
    m.set(0, 6, 1, MC + "deepslate_tile_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"); m.set(2, 6, 1, MC + "deepslate_tile_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    return m, (1, 1, 1)


def lotus_fire():
    m = new(3, 8, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, CUT if (x + z) % 2 else SAND)
    lotus_pillar(m, 1, 1, 1, 4)
    m.set(1, 5, 1, CUT); m.set(1, 6, 1, FIRE)
    return m, (1, 1, 1)


def lotus_pool(kerb, step, stand):
    """A sunken basin with water lilies and something growing in the middle."""
    m = new(5, 5, 5)
    for x in range(5):
        for z in range(5):
            e = x in (0, 4) or z in (0, 4)
            m.set(x, 0, z, kerb if e else MC + "water[level=0]")
            if e and (x in (0, 4)) and (z in (0, 4)):
                m.set(x, 1, z, stand)
                m.set(x, 2, z, MC + "potted_flowering_azalea_bush" if (x + z) % 8 else MC + "potted_fern")
    for x, z in ((1, 1), (3, 2), (2, 3), (1, 3)):
        m.set(x, 1, z, MC + "lily_pad")
    m.set(2, 0, 2, kerb); m.set(2, 1, 2, stand); m.set(2, 2, 2, step); m.set(2, 3, 2, ROD)
    return m, (2, 1, 2)


def stone_bench(seat, ground, pot, behind=LEAF.format("azalea")):
    m = new(5, 4, 3)
    for x in range(5):
        for z in range(3):
            m.set(x, 0, z, LAWN if z == 0 else ground)
        m.set(x, 1, 0, behind)
    bench(m, [(1, 1), (2, 1), (3, 1)], "south", block=seat) if seat.startswith("smooth") else [m.set(x, 1, 1, st(MC + seat, "north")) for x in (1, 2, 3)] and [spot(m, SIT, x, 1, 1, "south") for x in (1, 3)]
    for x in (0, 4):
        m.set(x, 1, 1, pot); m.set(x, 2, 1, MC + "potted_flowering_azalea_bush")
    return m, (2, 1, 1)


# ------------------------------------------------------------------ Carthage

def tanit():
    """Votive stone with the sign of the goddess: a disc over crossed arms and a triangle."""
    m = new(3, 7, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, CUT)
        m.set(x, 1, 1, SAND); m.set(x, 1, 2, sl(SAND))
    for y in (2, 3):
        m.set(1, y, 1, SAND)
    m.set(0, 2, 1, st(SAND, "east")); m.set(2, 2, 1, st(SAND, "west"))
    m.set(0, 3, 1, st(SAND, "east", "top")); m.set(2, 3, 1, st(SAND, "west", "top"))
    m.set(1, 4, 1, GOLD); m.set(1, 5, 1, sl(SAND))
    m.set(1, 2, 2, MC + "purple_wall_banner[facing=south]")
    return m, (1, 1, 1)


def punic_column(top):
    m = new(3, 11, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, CUT)
    m.set(1, 1, 1, CHIS)
    for dx, dz, f in STEP:
        m.set(1 + dx, 1, 1 + dz, st(SAND, f))
    for y in range(2, 6):
        m.set(1, y, 1, PORPHYRY if y in (2, 5) else MC + "quartz_pillar[axis=y]")
    m.set(1, 6, 1, GOLD)
    for dx, dz, f in STEP:
        m.set(1 + dx, 6, 1 + dz, st(MC + "smooth_quartz", f, "top"))
    if top == "horse":                                                     # the horse of Carthage
        m.set(1, 7, 1, SAND); m.set(1, 8, 1, SAND); m.set(1, 8, 2, st(SAND, "north")); m.set(1, 9, 1, sl(SAND))
        m.set(1, 7, 0, st(SAND, "south"))
    else:
        m.set(1, 7, 1, MC + "gold_block"); m.set(1, 8, 1, ROD)
    return m, (1, 1, 1)


def bowl(foot, shaft, rim):
    m = new(3, 7, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, foot)
    m.set(1, 1, 1, foot)
    for y in (2, 3):
        m.set(1, y, 1, shaft)
    m.set(1, 4, 1, rim); m.set(1, 5, 1, FIRE)
    for dx, dz, f in STEP:
        m.set(1 + dx, 4, 1 + dz, st(rim, f, "top"))
    return m, (1, 1, 1)


def pomegranate():
    m = new(5, 7, 5)
    bed(m, 2, CUT)
    m.set(2, 1, 2, log("acacia")); m.set(2, 2, 2, log("acacia"))
    for x in range(5):
        for y in range(3, 6):
            for z in range(5):
                if (x - 2) ** 2 + (z - 2) ** 2 + 1.4 * (y - 3.7) ** 2 < 4.4:
                    m.set(x, y, z, LEAF.format("flowering_azalea" if (x + 2 * y + 3 * z) % 4 == 0 else "azalea"))
    return m, (2, 1, 2)


# ------------------------------------------------------------------ the North

def oaks(h, r, kerb=MC + "mossy_cobblestone"):
    n = 2 * r + 3
    m = new(n, h + r + 5, n)
    bed(m, n // 2, kerb)
    oak(m, n // 2, n // 2, h, r)
    return m, (n // 2, 1, n // 2)


def birches():
    m = new(7, 12, 7)
    bed(m, 3, MC + "mossy_cobblestone")
    birch(m, 3, 3, 6)
    return m, (3, 1, 3)


def idol(h, stones=True):
    m = new(3, h + 4, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, MC + ("mossy_cobblestone" if (x + z) % 2 else "coarse_dirt"))
    god_post(m, 1, 1, h)
    if stones:
        for x, z in ((0, 2), (2, 2), (0, 0), (2, 0)):
            m.set(x, 1, z, sl(MC + "mossy_cobblestone") if x else MC + "mossy_cobblestone")
        m.set(1, 1, 2, SU + "urn[treasure=false,waterlogged=false]")
    return m, (1, 1, 1)


def menhir():
    m = new(3, 7, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, LAWN)
    for y in range(1, 6):
        for x, z in ((1, 1), (0, 1), (1, 0)):
            if y < 5 - (x == 0) - 2 * (z == 0) + (x == 1 and z == 1):
                m.set(x, y, z, mix([MC + "stone", MC + "andesite", MC + "mossy_cobblestone", MC + "stone"], x, y, z))
    m.set(1, 3, 1, MC + "chiseled_stone_bricks"); m.set(2, 1, 1, sl(MC + "mossy_cobblestone")); m.set(1, 1, 2, MC + "candle[candles=2,lit=true,waterlogged=false]")
    return m, (1, 1, 1)


def boar_standard():
    m = new(3, 9, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, MC + "cobblestone")
    boar(m, 1, 1, 5)
    for dx, dz, f in STEP:
        if dz < 1:
            put(m, 1 + dx, 1, 1 + dz, st(MC + "cobblestone", f))
    return m, (1, 1, 1)


def fire_basket(wood, stone):
    m = new(3, 6, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, stone)
    for x in (0, 2):
        for z in (0, 2):
            m.set(x, 1, z, fence(MC + wood)); m.set(x, 2, z, fence(MC + wood))
    m.set(1, 1, 1, stone); m.set(1, 2, 1, FIRE)
    return m, (1, 1, 1)


def spring(stone, wood):
    """A spring in a ring of stones, its water runs through a hollow trunk into a trough."""
    m = new(5, 5, 5)
    for x in range(5):
        for z in range(5):
            e = x in (0, 4) or z in (0, 4)
            m.set(x, 0, z, mix(stone, x, 0, z) if e else MC + "water[level=0]")
            if e and (x * 3 + z * 5) % 4 != 1:
                b = mix(stone, x, 1, z).replace("bricks", "brick")
                m.set(x, 1, z, sl(MC + "smooth_quartz" if b.endswith("calcite") else b))
    m.set(2, 0, 2, stone[0]); m.set(2, 1, 2, MC + f"stripped_{wood}_log[axis=y]"); m.set(2, 2, 2, MC + f"stripped_{wood}_log[axis=y]"); m.set(2, 3, 2, sl(MC + wood))
    m.set(1, 1, 1, MC + "lily_pad"); m.set(3, 1, 3, MC + "lily_pad")
    return m, (2, 1, 2)


def log_bench(wood, ground, pot):
    m = new(5, 4, 3)
    for x in range(5):
        for z in range(3):
            m.set(x, 0, z, LAWN if z == 0 else ground)
        m.set(x, 1, 0, LEAF.format("oak") if x % 2 else MC + "large_fern[half=lower]")
        if x % 2 == 0:
            m.set(x, 2, 0, MC + "large_fern[half=upper]")
    for x in (1, 2, 3):
        m.set(x, 1, 1, st(MC + wood, "north"))
    for x in (1, 3):
        spot(m, SIT, x, 1, 1, "south")
    for x in (0, 4):
        m.set(x, 1, 1, MC + f"{wood}_log[axis=y]"); m.set(x, 2, 1, pot)
    return m, (2, 1, 1)


# ------------------------------------------------------------------ the mountains of Thracia and Illyria

def rider():
    """The Thracian horseman, cut in stone."""
    m = new(3, 7, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, MC + "stone_bricks")
        for y in range(1, 5):
            m.set(x, y, 1, MC + "polished_diorite" if 0 < y < 4 else MC + "stone_bricks")
        m.set(x, 1, 2, st(MC + "stone_brick", "north"))
    m.set(1, 5, 1, MC + "stone_bricks"); m.set(0, 5, 1, st(MC + "stone_brick", "east")); m.set(2, 5, 1, st(MC + "stone_brick", "west"))
    m.set(1, 3, 1, MC + "chiseled_stone_bricks"); m.set(0, 2, 2, wall(MC + "diorite")); m.set(2, 2, 2, wall(MC + "diorite")); m.set(1, 2, 2, st(MC + "polished_diorite", "north", "top")); m.set(1, 3, 2, wall(MC + "diorite"))
    return m, (1, 1, 1)


def trophy():
    """Weapons of beaten foes on a pole."""
    m = new(3, 8, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, MC + "stone_bricks")
    m.set(1, 1, 1, MC + "chiseled_stone_bricks")
    for dx, dz, f in STEP:
        m.set(1 + dx, 1, 1 + dz, st(MC + "stone_brick", f))
    for y in range(2, 5):
        m.set(1, y, 1, MC + "stripped_spruce_log[axis=y]")
    m.set(0, 4, 1, fence(MC + "spruce")); m.set(2, 4, 1, fence(MC + "spruce")); m.set(1, 5, 1, MC + "carved_pumpkin[facing=south]") if False else m.set(1, 5, 1, GOLD)
    m.set(1, 4, 2, MC + "red_wall_banner[facing=south]"); m.set(1, 6, 1, ROD)
    return m, (1, 1, 1)


# ------------------------------------------------------------------ the steppe

def baba(big):
    m = new(3, 7, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, MC + ("coarse_dirt" if (x + z) % 2 else "gravel"))
    stele(m, 1, 1, 1, big)
    m.set(1, 1, 2, SU + "urn[treasure=false,waterlogged=false]") if big else m.set(1, 1, 2, sl(MC + "andesite"))
    return m, (1, 1, 1)


def horse_tail(h):
    m = new(3, h + 4, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, MC + "coarse_dirt")
    standard(m, 1, 1, h)
    return m, (1, 1, 1)


def poplar(h):
    m = new(3, h + 3, 3)
    bed(m, 1, MC + "coarse_dirt")
    for y in range(1, h):
        m.set(1, y, 1, log("birch"))
    for y in range(3, h + 2):
        put(m, 1, y, 1, LEAF.format("birch"))
        if y < h:
            for dx, dz, _ in STEP:
                m.set(1 + dx, y, 1 + dz, LEAF.format("birch"))
    return m, (1, 1, 1)


def rug_seat():
    """Rugs and cushions in the open."""
    m = new(5, 3, 3)
    for x in range(5):
        for z in range(3):
            m.set(x, 0, z, MC + "coarse_dirt")
            m.set(x, 1, z, MC + ("red" if (x + z) % 2 else "orange") + "_carpet")
    m.set(0, 1, 0, MC + "hay_block[axis=x]"); m.set(4, 1, 0, SU + "sack[open=false]")
    for x in (1, 2, 3):
        m.set(x, 1, 1, st(MC + "dark_oak", "north"))
    for x in (1, 3):
        spot(m, SIT, x, 1, 1, "south")
    return m, (2, 1, 1)


def trough():
    m = new(5, 4, 5)
    for x in range(5):
        for z in range(5):
            m.set(x, 0, z, MC + ("gravel" if (x + z) % 3 else "coarse_dirt"))
    for x in (1, 2, 3):
        m.set(x, 1, 2, MC + "water_cauldron[level=3]")
    for x in (0, 4):
        m.set(x, 1, 2, log("dark_oak")); m.set(x, 2, 2, fence(MC + "dark_oak"))
    m.set(1, 1, 4, MC + "hay_block[axis=x]"); m.set(3, 1, 0, MC + "hay_block[axis=z]")
    return m, (2, 1, 2)


def olive():
    m = new(9, 10, 9)
    bed(m, 4, MC + "smooth_quartz")
    olive_tree(m, 4, 4, 3)
    return m, (4, 1, 4)


MOSS = [MC + "cobblestone", MC + "mossy_cobblestone", MC + "stone"]
POT = MC + "potted_oxeye_daisy"
north = {"pinus1": lambda: oaks(5, 3), "pinus2": birches, "pinus3": lambda: oaks(4, 2), "cupressus1": lambda: fir(9), "cupressus2": lambda: fir(8), "cupressus_parva": lambda: fir(6), "statua1": lambda: idol(4), "statua2": menhir, "statua3": lambda: idol(3, False),
         "candelabrum": lambda: fire_basket("spruce", MC + "cobblestone"), "fons": lambda: spring(MOSS, "oak"), "sedes": lambda: log_bench("spruce", MC + "gravel", POT)}
PIECES = {
    "greek": {"pinus2": olive},
    "egyptian": {"pinus1": lambda: palms(7, CUT), "pinus2": lambda: palms(8, CUT), "pinus3": lambda: palms(6, CUT), "cupressus1": lambda: palms(5, CUT), "cupressus2": lambda: palms(6, CUT), "cupressus_parva": lambda: palms(4, CUT),
                 "statua1": lambda: sphinx("king"), "statua2": lambda: sphinx("ram"), "statua3": nile_obelisk, "statua4": falcon, "candelabrum": lotus_fire, "fons": lambda: lotus_pool(CUT, GOLD, CHIS),
                 "sedes": lambda: stone_bench("smooth_sandstone", SAND, CHIS)},
    "punic": {"pinus1": lambda: palms(7, CUT), "pinus2": lambda: palms(8, CUT), "pinus3": lambda: palms(6, CUT), "cupressus1": pomegranate, "cupressus2": lambda: palms(5, CUT), "cupressus_parva": pomegranate,
                     "statua1": tanit, "statua2": lambda: punic_column("horse"), "statua3": tanit, "statua4": lambda: punic_column("rod"), "candelabrum": lambda: bowl(CUT, PORPHYRY, SAND), "fons": lambda: lotus_pool(CUT, GOLD, PORPHYRY),
                     "sedes": lambda: stone_bench("smooth_sandstone", SAND, CHIS)},
    "gallic": {**north, "statua4": boar_standard},
    "germanic": {**north, "statua4": lambda: idol(5), "pinus3": birches},
    "thracian": {"pinus2": lambda: fir(10, 2), "cupressus1": lambda: fir(9), "cupressus2": lambda: fir(8), "cupressus_parva": lambda: fir(6), "statua1": rider, "statua2": trophy, "statua3": rider, "statua4": trophy,
                 "candelabrum": lambda: bowl(MC + "stone_bricks", MC + "polished_andesite", MC + "polished_andesite"), "fons": lambda: spring([MC + "stone_bricks", MC + "stone_bricks", MC + "mossy_stone_bricks"], "spruce"), "sedes": lambda: log_bench("spruce", MC + "stone_bricks", POT)},
    "illyrian": {"pinus2": olive, "statua1": trophy, "statua2": menhir, "statua3": trophy, "statua4": rider, "candelabrum": lambda: bowl(MC + "stone_bricks", MC + "polished_diorite", MC + "polished_diorite"),
                 "fons": lambda: spring([MC + "stone_bricks", MC + "calcite", MC + "stone_bricks"], "oak"), "sedes": lambda: log_bench("oak", MC + "stone_bricks", POT)},
    "scythian": {"pinus1": lambda: poplar(9), "pinus2": lambda: horse_tail(7), "pinus3": lambda: poplar(8), "cupressus1": lambda: poplar(8), "cupressus2": lambda: horse_tail(6), "cupressus_parva": lambda: poplar(6),
                 "statua1": lambda: baba(True), "statua2": lambda: baba(True), "statua3": lambda: baba(False), "statua4": lambda: horse_tail(8), "candelabrum": lambda: fire_basket("dark_oak", MC + "gravel"), "fons": trough, "sedes": rug_seat},
}

if __name__ == "__main__":
    from gen_roma import trim
    out = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/rome/via"))
    for people, pieces in PIECES.items():
        if sys.argv[1:] and people not in sys.argv[1:]:
            continue
        os.makedirs(os.path.join(out, people), exist_ok=True)
        for name, fn in pieces.items():
            m, off = fn()
            trim(m)
            m.save(os.path.join(out, people, name + ".blueprint"), name + ".blueprint", off)
        print("wrote", people, len(pieces))
