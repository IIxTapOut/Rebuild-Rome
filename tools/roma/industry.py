"""Resource buildings of the Roma pack (industry/): quarry, marble quarry, brickworks, forest yard, sand and lime pit, iron works,
and the state storehouse (horreum) their goods go to. Production: data/rebuildrome/rebuildrome/industries/*.json.

Built mostly from what one has early on (cobblestone, stone, spruce, dirt), few hundred blocks each. Front = south (+z).
"""
import math
from voxel import Model, stairs, slab
import details as d
import ornament as o
import walls as w

MC, SU = "minecraft:", "supplementaries:"
AIR = MC + "air"
GRASS = MC + "grass_block[snowy=false]"
COB, STONE, LOG, BEAM = MC + "cobblestone", MC + "stone", MC + "spruce_log[axis=y]", MC + "stripped_spruce_log[axis={}]"
PLANK, DAUB, PATH, GRAVEL = MC + "spruce_planks", SU + "daub", MC + "dirt_path", MC + "gravel"
ROPE = SU + "rope"
FENCE = d.fence("spruce")
FIRE = MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"
BARREL = MC + "barrel[facing=up,open=false]"


def pick(x, y, z, choices, seed=0):
    return choices[w.hsh(x, y, z, seed) % len(choices)]


def yard(m, x0, z0, x1, z1, gate=None, mats=(PATH, MC + "coarse_dirt", GRAVEL)):
    """Trodden ground with a dry-stone fence around it; `gate` = x range left open in the south."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): m.set(x, 0, z, pick(x, 0, z, mats))
    for x in range(x0, x1 + 1):
        if not gate or not gate[0] <= x <= gate[1]: m.set(x, 1, z1, MC + "cobblestone_wall[east=low,north=none,south=none,up=true,waterlogged=false,west=low]")
    for z in range(z0, z1):
        for x in (x0, x1): m.set(x, 1, z, MC + "cobblestone_wall[east=none,north=low,south=low,up=true,waterlogged=false,west=none]")
    if gate:
        for x in (gate[0] - 1, gate[1] + 1):
            m.set(x, 1, z1, LOG); m.set(x, 2, z1, LOG); m.set(x, 3, z1, d.lantern(False))


def rock(m, x0, z0, x1, z1, height, mats, bench=2, seed=3):
    """Worked rock face rising to the north in benches, with an uneven rim on the other sides."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            step = (z1 - z) // bench + 1
            edge = min(x - x0, x1 - x)
            top = min(height, step * 2 - (w.hsh(x // 3, 0, z // 2, seed) % 2)) - (2 if edge == 0 else 1 if edge == 1 else 0)
            for y in range(0, max(1, top) + 1): m.set(x, y, z, pick(x, y, z, mats, seed))


def hut(m, x0, z0, x1, z1, h=3, door="south", wall=DAUB, axis="x"):
    """Timber-framed workmen's hut on a cobblestone footing under a tiled roof."""
    m.fill(x0, 0, z0, x1, 0, z1, COB)
    m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, PLANK)
    m.walls(x0, 1, z0, x1, h, z1, wall); m.walls(x0, 1, z0, x1, 1, z1, COB)
    for (x, z) in ((x0, z0), (x1, z0), (x0, z1), (x1, z1)):
        for y in range(1, h + 1): m.set(x, y, z, LOG)
    for x in range(x0 + 1, x1):
        for z in (z0, z1): m.set(x, h, z, BEAM.format("x"))
    for z in range(z0 + 1, z1):
        for x in (x0, x1): m.set(x, h, z, BEAM.format("z"))
    cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
    dx, dz = {"south": (cx, z1), "north": (cx, z0), "east": (x1, cz), "west": (x0, cz)}[door]
    f = {"south": "north", "north": "south", "east": "west", "west": "east"}[door]
    m.set(dx, 1, dz, f"{MC}spruce_door[facing={f},half=lower,hinge=left,open=false,powered=false]")
    m.set(dx, 2, dz, f"{MC}spruce_door[facing={f},half=upper,hinge=left,open=false,powered=false]")
    pane = MC + "glass_pane[east={0},north={1},south={1},waterlogged=false,west={0}]"
    if door in ("south", "north"):
        for z in (z0, z1):
            for x in (x0 + 2, x1 - 2):
                if m.get(x, 2, z) == wall and x != cx: m.set(x, 2, z, pane.format("true", "false"))
        for x in (x0, x1): m.set(x, 2, cz, pane.format("false", "true"))
    else:
        for z in (z0, z1): m.set(cx, 2, z, pane.format("true", "false"))
    top = o.gable(m, x0, z0, x1, z1, h + 1, axis=axis, overhang=1, fill=wall)
    m.set(cx, h, cz, d.lantern(True)); m.set(cx, h + 1, cz, PLANK)
    m.set(x0 + 1, 1, z0 + 1, BARREL); m.set(x1 - 1, 1, z0 + 1, MC + "crafting_table")
    return top


def crane(m, x, z, reach, h, load, side=1):
    """Lifting beam: mast with stays, jib to the east (side=1) or west, pulley, rope and the load on it."""
    for y in range(1, h + 1): m.set(x, y, z, LOG)
    for (a, b) in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
        m.set(x + a, 1, z + b, FENCE); m.set(x + a, 2, z + b, FENCE)
    m.set(x, 0, z, COB)
    for i in range(-2, reach + 1): m.set(x + i * side, h + 1, z, BEAM.format("x"))
    m.set(x - 2 * side, h, z, MC + "cobblestone")
    tip = x + reach * side
    m.set(tip, h, z, SU + "pulley_block")
    for y in range(4, h): m.set(tip, y, z, ROPE)
    m.set(tip, 3, z, load)


def stack(m, x0, z0, w_, d_, h, mat, seed=0):
    """Goods piled up, the top layer already begun."""
    for x in range(x0, x0 + w_):
        for z in range(z0, z0 + d_):
            top = h - (w.hsh(x, 1, z, seed) % 2)
            for y in range(1, top + 1): m.set(x, y, z, mat(x, y, z) if callable(mat) else mat)


def cart(m, x, z, load):
    """Two-wheeled cart, drawn along x."""
    for dx in range(3): m.set(x + dx, 1, z, slab("spruce", "top"))
    for dz in (-1, 1): m.set(x + 1, 1, z + dz, MC + "spruce_trapdoor[facing={},half=bottom,open=true,powered=false,waterlogged=false]".format("south" if dz > 0 else "north"))
    m.set(x + 1, 2, z, load); m.set(x, 2, z, load); m.set(x + 3, 1, z, FENCE)


# ---------------------------------------------------------------- the sites

def quarry_site(face, cut, cut2, gem):
    W, D = 25, 25
    m = Model(W, 14, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    yard(m, 2, 2, W - 3, D - 3, gate=(11, 13))
    rock(m, 3, 2, W - 4, 11, 9, face)
    # wedge holes and blocks half broken out
    for x in range(6, W - 6, 4):
        m.set(x, 2, 11, cut); m.set(x + 1, 2, 11, stairs("cobblestone", "north"))
        m.set(x, 4, 9, cut2)
    for (x, y, z) in ((9, 1, 12), (10, 1, 12), (15, 1, 13), (18, 1, 12)): m.set(x, y, z, cut)
    # ladders and planks up the benches
    for y in range(1, 4): m.set(4, y, 12, MC + "ladder[facing=south,waterlogged=false]"); m.set(4, y, 11, face[0])
    crane(m, 12, 14, 4, 9, cut)
    hut(m, 4, 16, 9, 20, door="east", axis="z")
    stack(m, 17, 16, 4, 2, 3, cut2, 1); stack(m, 17, 19, 3, 2, 2, cut, 2)
    cart(m, 13, 18, cut)
    m.set(20, 1, 19, MC + "stonecutter[facing=south]"); m.set(16, 1, 14, FIRE)
    m.set(11, 1, 17, MC + "grindstone[face=floor,facing=south]"); m.set(20, 1, 14, gem)
    return m, (12, 1, D - 2)


def lapicidina():
    """Stone quarry: benches cut into the rock, lifting beam, masons' hut, dressed blocks ready to go."""
    return quarry_site([STONE, STONE, MC + "andesite", COB, STONE, MC + "tuff"], MC + "stone_bricks", MC + "smooth_stone", MC + "polished_andesite")


def marmor():
    """Marble quarry: the same work in white."""
    return quarry_site([MC + "diorite", MC + "diorite", MC + "polished_diorite", MC + "diorite", MC + "calcite", MC + "diorite"], MC + "quartz_bricks", MC + "smooth_quartz",
                       MC + "chiseled_quartz_block")


def figlina():
    """Brickworks: clay pit with water, drying shed with rows of bricks, domed kiln with a chimney."""
    W, D = 27, 23
    m = Model(W, 14, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    yard(m, 2, 2, W - 3, D - 3, gate=(12, 14))
    # clay pit (one deep is enough: the ground layer itself)
    for x in range(3, 10):
        for z in range(12, 19):
            r = math.hypot(x - 6, z - 15)
            if r < 3.6: m.set(x, 0, z, MC + "clay" if r > 1.8 or (x + z) % 3 == 0 else MC + "mud")
            if 3.6 <= r < 4.3 and w.hsh(x, 0, z) % 3 == 0: m.set(x, 1, z, MC + "terracotta")
    m.set(9, 1, 13, MC + "water_cauldron[level=3]"); m.set(9, 1, 17, MC + "clay"); m.set(9, 2, 17, MC + "brick_slab[type=bottom,waterlogged=false]")
    # kiln
    cx, cz, R = 7, 7, 4
    for y in range(0, 7):
        r = R - 0.2 if y < 3 else math.sqrt(max(0, R * R - (y - 2) ** 2)) - 0.1
        for x in range(cx - R, cx + R + 1):
            for z in range(cz - R, cz + R + 1):
                q = math.hypot(x - cx, z - cz)
                if q <= r: m.set(x, y, z, pick(x, y, z, (MC + "bricks", MC + "bricks", MC + "mud_bricks")) if q > r - 1.2 or y == 0 or y >= 6 else None)
    for y in range(1, 3):
        for z in (cz + 3, cz + 4): m.set(cx, y, z, None)
    m.set(cx - 1, 1, cz + 4, MC + "bricks"); m.set(cx + 1, 1, cz + 4, MC + "bricks"); m.set(cx, 3, cz + 4, stairs("brick", "north", "top"))
    m.set(cx, 1, cz, FIRE); m.set(cx + 1, 1, cz, MC + "coal_block"); m.set(cx - 1, 1, cz, MC + "terracotta")
    for y in range(6, 10): m.set(cx, y, cz, MC + "brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]" if y > 6 else MC + "bricks")
    m.set(cx, 10, cz, FIRE)
    # drying shed
    x0, x1, z0, z1 = 13, 23, 4, 10
    m.fill(x0, 0, z0, x1, 0, z1, COB)
    for x in range(x0, x1 + 1, 5):
        for z in (z0, z1):
            for y in range(1, 5): m.set(x, y, z, LOG)
    for x in range(x0, x1 + 1):
        for z in (z0, z1): m.set(x, 4, z, BEAM.format("x"))
    o.gable(m, x0, z0, x1, z1, 5, axis="x", overhang=1, fill=PLANK)
    for z in (5, 7, 9):
        for x in range(x0 + 1, x1):
            if x % 5 != 3: m.set(x, 1, z, MC + "bricks" if w.hsh(x, 1, z) % 3 else MC + "brick_slab[type=bottom,waterlogged=false]")
    stack(m, 17, 13, 4, 2, 3, MC + "bricks", 4); stack(m, 22, 13, 2, 2, 2, MC + "terracotta", 5); stack(m, 22, 16, 2, 2, 2, MC + "red_terracotta", 6)
    cart(m, 16, 17, MC + "bricks")
    return m, (13, 1, D - 2)


def silva():
    """Forest yard: sawmill under a tiled roof, log piles, planks, a charcoal clamp and rows of young trees."""
    W, D = 27, 25
    m = Model(W, 13, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    yard(m, 2, 9, W - 3, D - 3, gate=(12, 14))
    # nursery behind
    for x in range(4, W - 4, 3):
        for z in (3, 6):
            m.set(x, 0, z, MC + "podzol[snowy=false]"); m.set(x, 1, z, MC + ("spruce_sapling[stage=0]" if (x + z) % 2 else "oak_sapling[stage=0]"))
    for x in range(2, W - 2): m.set(x, 1, 8, FENCE) if x % 6 else m.set(x, 1, 8, LOG)
    # saw shed, open to the south
    x0, x1, z0, z1 = 4, 13, 10, 15
    m.fill(x0, 0, z0, x1, 0, z1, COB)
    for x in range(x0, x1 + 1): m.set(x, 1, z0, COB); m.set(x, 2, z0, PLANK); m.set(x, 3, z0, PLANK)
    for x in (x0, x0 + 4, x1):
        for z in (z0, z1):
            for y in range(1, 5): m.set(x, y, z, LOG)
    for x in range(x0, x1 + 1):
        for z in (z0, z1): m.set(x, 4, z, BEAM.format("x"))
    o.gable(m, x0, z0, x1, z1, 5, axis="x", overhang=1, fill=PLANK)
    for x in range(x0 + 1, x1): m.set(x, 1, 12, BEAM.format("x"))                       # the log on the saw
    m.set(x0 + 5, 1, 13, MC + "stonecutter[facing=south]"); m.set(x0 + 2, 1, 14, MC + "crafting_table"); m.set(x1 - 1, 1, 14, BARREL)
    m.set(x0 + 4, 3, 12, d.lantern(True)); m.set(x0 + 4, 4, 12, BEAM.format("z"))
    # log piles lying along z, planks in the dry
    for i, wood in enumerate(("spruce", "oak")):
        bx = 16 + i * 4
        for z in range(11, 16):
            for dx in range(3): m.set(bx + dx, 1, z, f"{MC}{wood}_log[axis=z]")
            for dx in range(2): m.set(bx + dx, 2, z, f"{MC}{wood}_log[axis=z]")
            m.set(bx, 3, z, f"{MC}{wood}_log[axis=z]") if i == 0 else None
    stack(m, 16, 18, 4, 2, 3, PLANK, 7)
    # charcoal clamp
    for x in range(4, 11):
        for z in range(16, 22):
            r = math.hypot(x - 7, z - 19)
            for y in range(1, 4):
                if r + (y - 1) * 0.9 < 2.9 and z < 21: m.set(x, y, z, pick(x, y, z, (MC + "coarse_dirt", MC + "rooted_dirt", MC + "coarse_dirt", MC + "coal_block")))
    m.set(7, 4, 19, FIRE)
    cart(m, 21, 18, f"{MC}oak_log[axis=x]")
    return m, (13, 1, D - 2)


def arenaria():
    """Sand and lime pit: heaps of sand and gravel, lime kiln tower, sandstone blocks, plaster tubs and a glass oven."""
    W, D = 25, 23
    m = Model(W, 13, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    yard(m, 2, 2, W - 3, D - 3, gate=(11, 13), mats=(MC + "sand", PATH, MC + "sand"))
    def heap(cx, cz, r, h, mat):
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                top = int(h * (1 - math.hypot(x - cx, z - cz) / (r + 0.5)) + 0.6)
                for y in range(1, top + 1): m.set(x, y, z, mat)
    heap(17, 7, 4, 4, MC + "sand"); heap(20, 13, 2, 2, GRAVEL)
    # lime kiln: tapering tower, fire hole in front, ramp to the top
    for y in range(0, 7):
        r = 3 if y < 4 else 2
        for x in range(7 - r, 7 + r + 1):
            for z in range(7 - r, 7 + r + 1):
                edge = max(abs(x - 7), abs(z - 7))
                if edge == r or y == 0: m.set(x, y, z, pick(x, y, z, (COB, COB, MC + "calcite", STONE)))
                elif y == 3 and edge == r - 1: m.set(x, y, z, COB)
    m.set(7, 1, 10, None); m.set(7, 2, 10, None); m.set(7, 1, 7, FIRE); m.set(6, 1, 7, MC + "calcite"); m.set(8, 1, 7, MC + "calcite"); m.set(7, 6, 7, FIRE); m.set(7, 5, 7, COB)
    for y in range(1, 4): m.set(11, y, 6, MC + "ladder[facing=east,waterlogged=false]")
    # plaster and glass
    hut(m, 4, 13, 9, 18, door="east", axis="z")
    for (x, z) in ((11, 13), (12, 13), (11, 14)): m.set(x, 1, z, MC + "white_concrete")
    m.set(13, 1, 13, MC + "water_cauldron[level=3]"); m.set(12, 1, 15, MC + "white_concrete_powder")
    stack(m, 14, 16, 3, 2, 3, MC + "smooth_sandstone", 8); stack(m, 18, 16, 2, 2, 2, MC + "cut_sandstone", 9)
    m.set(20, 1, 17, MC + "furnace[facing=south,lit=true]"); m.set(20, 2, 17, MC + "brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    for x in (18, 19): m.set(x, 1, 19, MC + "glass")
    return m, (12, 1, D - 2)


def ferraria():
    """Iron works: mine portal in the hill, rails out to the bloomery with its tall chimney, smithy under a roof."""
    W, D = 27, 25
    m = Model(W, 14, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    yard(m, 2, 2, W - 3, D - 3, gate=(12, 14))
    rock(m, 3, 2, 15, 9, 8, [STONE, MC + "tuff", STONE, MC + "iron_ore", COB, MC + "andesite", STONE, MC + "copper_ore"], seed=5)
    for z in range(4, 11):                                                              # gallery with props
        for x in (8, 9, 10):
            for y in (1, 2, 3): m.set(x, y, z, None)
            m.set(x, 0, z, GRAVEL)
        m.set(9, 1, z, MC + "rail[shape=north_south,waterlogged=false]")
        if z % 3 == 1:
            for x in (7, 11):
                for y in (1, 2, 3): m.set(x, y, z, LOG)
            for x in range(7, 12): m.set(x, 4, z, BEAM.format("x"))
            m.set(10, 3, z, d.lantern(True))
        else:
            for x in range(7, 12):
                if m.get(x, 4, z) == AIR: m.set(x, 4, z, STONE)
    for z in range(11, 16): m.set(9, 0, z, GRAVEL); m.set(9, 1, z, MC + "rail[shape=north_south,waterlogged=false]")
    m.set(9, 1, 3, MC + "iron_ore"); m.set(9, 2, 3, MC + "copper_ore"); m.set(8, 1, 3, STONE); m.set(10, 1, 3, STONE); m.set(8, 2, 3, STONE); m.set(10, 2, 3, STONE); m.set(9, 3, 3, STONE); m.set(8, 3, 3, STONE); m.set(10, 3, 3, STONE)
    # bloomery with chimney
    for y in range(0, 5):
        for x in range(18, 23):
            for z in range(4, 9):
                if y < 4 or 19 <= x <= 21 and 5 <= z <= 7: m.set(x, y, z, pick(x, y, z, (MC + "bricks", COB, MC + "stone_bricks")))
    for y in range(5, 11): m.set(20, y, 6, MC + "bricks" if y < 8 else MC + "brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    m.set(20, 11, 6, FIRE)
    for x in (19, 20, 21): m.set(x, 1, 8, MC + "blast_furnace[facing=south,lit=true]")
    m.set(20, 2, 8, stairs("brick", "north", "top"))
    # smithy
    x0, x1, z0, z1 = 16, 23, 12, 17
    m.fill(x0, 0, z0, x1, 0, z1, COB)
    for x in (x0, x1):
        for z in (z0, z1):
            for y in range(1, 5): m.set(x, y, z, LOG)
    for x in range(x0, x1 + 1):
        for z in (z0, z1): m.set(x, 4, z, BEAM.format("x"))
    o.gable(m, x0, z0, x1, z1, 5, axis="x", overhang=1, fill=PLANK)
    m.set(18, 1, 14, MC + "anvil[facing=east]"); m.set(21, 1, 14, MC + "smithing_table"); m.set(20, 1, 13, MC + "water_cauldron[level=3]"); m.set(22, 1, 13, BARREL); m.set(17, 1, 13, MC + "grindstone[face=floor,facing=south]")
    m.set(20, 3, 15, d.lantern(True)); m.set(20, 4, 15, BEAM.format("z"))
    stack(m, 4, 13, 3, 2, 2, MC + "raw_iron_block", 11); stack(m, 4, 16, 2, 2, 2, MC + "coal_block", 12); m.set(7, 1, 16, MC + "raw_copper_block"); m.set(4, 1, 19, MC + "iron_block"); m.set(5, 1, 19, MC + "iron_block")
    return m, (13, 1, D - 2)


def horreum():
    """State storehouse: long raised hall between buttresses, loading ramp, tiled roof, goods stacked in bays along the aisle."""
    W, D = 27, 19
    m = Model(W, 16, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, x1, z0, z1, H = 3, W - 4, 3, D - 6, 6
    m.fill(x0, 0, z0, x1, 0, z1, COB)
    # raised floor on little piers (against damp and mice), air slits in the footing
    m.walls(x0, 1, z0, x1, 1, z1, MC + "stone_bricks")
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1): m.set(x, 1, z, PLANK)
    for x in range(x0 + 2, x1, 4):
        for z in (z0, z1): m.set(x, 1, z, MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
    for y in range(2, H + 1):
        m.walls(x0, y, z0, x1, y, z1, MC + "bricks" if y == 2 or y == H else MC + "smooth_sandstone")
    for x in range(x0, x1 + 1, 6):                                                      # buttresses
        for z, f in ((z0 - 1, "south"), (z1 + 1, "north")):
            for y in range(0, 5): m.set(x, y, z, MC + "stone_bricks")
            m.set(x, 5, z, stairs("stone_brick", f))
    for z in range(z0, z1 + 1, 4):
        for x, f in ((x0 - 1, "east"), (x1 + 1, "west")):
            for y in range(0, 5): m.set(x, y, z, MC + "stone_bricks")
            m.set(x, 5, z, stairs("stone_brick", f))
    bars = MC + "iron_bars[east={0},north={1},south={1},waterlogged=false,west={0}]"
    for x in range(x0 + 3, x1, 6):
        for z in (z0, z1):
            m.set(x, 4, z, bars.format("true", "false")); m.set(x, 5, z, bars.format("true", "false"))
    # gate in the south with ramp
    cx = W // 2
    for x in range(cx - 1, cx + 2):
        for y in range(2, 5): m.set(x, y, z1, None)
        m.set(x, 1, z1, PLANK); m.set(x, 1, z1 + 1, stairs("stone_brick", "north")); m.set(x, 0, z1 + 1, COB)
        for z in range(z1 + 2, D): m.set(x, 0, z, pick(x, 0, z, (PATH, GRAVEL)))
    for x in (cx - 2, cx + 2):
        for y in range(1, 5): m.set(x, y, z1 + 1, MC + "quartz_pillar[axis=y]" if 1 < y < 4 else MC + "chiseled_quartz_block")
    for x in range(cx - 2, cx + 3): m.set(x, 5, z1 + 1, MC + "smooth_quartz"); m.set(x, 6, z1 + 1, MC + "brick_slab[type=bottom,waterlogged=false]")
    m.set(cx, 5, z1 + 1, "rebuildrome:gilded_stone")
    for x in (cx - 1, cx + 1): m.set(x, 4, z1, stairs("stone_brick", "west" if x < cx else "east", "top"))
    # inside: posts, bays with goods, lanterns
    goods = [MC + "stone_bricks", MC + "quartz_bricks", MC + "bricks", PLANK, MC + "smooth_sandstone", BARREL, MC + "hay_block[axis=y]", MC + "spruce_log[axis=z]"]
    for i, x in enumerate(range(x0 + 1, x1 - 1, 3)):
        front = abs(x + 1 - cx) > 2                                                     # the gate stays free
        g1, g2 = goods[i % len(goods)], goods[(i + 3) % len(goods)]
        for dx in range(2):
            for z in (z0 + 1, z0 + 2):
                for y in range(2, 4 + (w.hsh(x + dx, 0, z) % 2)): m.set(x + dx, y, z, g1)
            if front:
                for z in (z1 - 2, z1 - 1):
                    for y in range(2, 4 + (w.hsh(x + dx, 1, z) % 2)): m.set(x + dx, y, z, g2)
        for z in (z0 + 3, z1 - 3):
            if x + 2 < x1 and (front or z < z1 - 3):
                for y in range(2, H + 1): m.set(x + 2, y, z, LOG)
    for x in range(x0 + 1, x1):
        for z in (z0 + 3, z1 - 3): m.set(x, H, z, BEAM.format("x"))
    for x in range(x0 + 4, x1, 6): m.set(x, H - 1, (z0 + z1) // 2, d.lantern(True)); m.fill(x, H, z0 + 1, x, H, z1 - 1, BEAM.format("z"))
    o.gable(m, x0, z0, x1, z1, H + 1, axis="x", overhang=1, fill=MC + "smooth_sandstone")
    cart(m, cx + 5, z1 + 4, MC + "stone_bricks"); m.set(cx - 5, 1, z1 + 3, BARREL); m.set(cx - 6, 1, z1 + 3, BARREL); m.set(cx - 5, 2, z1 + 3, BARREL)
    return m, (cx, 1, D - 2)


PIECES = {
    "industry/lapicidina": lapicidina,
    "industry/marmor": marmor,
    "industry/figlina": figlina,
    "industry/silva": silva,
    "industry/arenaria": arenaria,
    "industry/ferraria": ferraria,
    "industry/horreum": horreum,
}


# ---------------------------------------------------------------- the market square

def mercatus():
    """Market square: paved court with a fountain, six stalls under striped canvas and the merchant's tiled booth in the north.
    The merchant stands behind the lectern on the counter (see trade/market/CityMarket)."""
    W, D = 27, 25
    m = Model(W, 13, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    for x in range(1, W - 1):
        for z in range(1, D - 1):
            edge = x in (1, W - 2) or z in (1, D - 2)
            band = x in (8, 18) or z in (8, 16)
            m.set(x, 0, z, MC + "stone_bricks" if edge else MC + "polished_andesite" if band else pick(x, 0, z, (MC + "smooth_sandstone", MC + "smooth_sandstone", MC + "cut_sandstone")))
    cx = W // 2
    # merchant's booth: open front between columns, painted back wall, tiled roof with a pediment-like gable
    x0, x1, z0, z1 = 8, 18, 2, 6
    m.fill(x0, 0, z0, x1, 0, z1, MC + "polished_andesite")
    for y in range(1, 6):
        mat = MC + "stone_bricks" if y == 1 else MC + "red_terracotta" if y == 2 else MC + "smooth_sandstone" if y == 5 else MC + "white_concrete"
        for x in range(x0, x1 + 1): m.set(x, y, z0, mat)
        for z in range(z0, z1): m.set(x0, y, z, mat); m.set(x1, y, z, mat)
    for x in (x0, x0 + 3, x1 - 3, x1): d.column(m, x, z1, 1, 4)
    for x in range(x0, x1 + 1): m.set(x, 5, z1, MC + "smooth_quartz")
    for x in (x0 + 1, x1 - 1): m.set(x, 5, z1, "rebuildrome:gilded_stone")
    o.gable(m, x0, z0, x1, z1, 6, axis="x", overhang=1, fill=MC + "white_concrete")
    for x in range(x0 + 1, x1):                                                         # counter, shelves
        if x != x0 + 1: m.set(x, 1, 5, slab("spruce", "top"))
        m.set(x, 1, 3, MC + "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=false,slot_3_occupied=true,slot_4_occupied=true,slot_5_occupied=true]" if x % 3 == 0 else BARREL)
        if x % 2: m.set(x, 2, 3, SU + "jar" if x % 4 == 1 else MC + "decorated_pot[cracked=false,facing=south,waterlogged=false]")
    m.set(cx, 1, 5, MC + "lectern[facing=north,has_book=false,powered=false]")
    m.set(cx - 2, 2, 5, SU + "jar"); m.set(cx + 3, 2, 5, MC + "decorated_pot[cracked=false,facing=south,waterlogged=false]")
    for x in (x0 + 2, x1 - 2): m.set(x, 5, 4, BEAM.format("x")); m.set(x, 4, 4, d.lantern(True))
    for x in range(x0 + 1, x1): m.set(x, 5, 4, BEAM.format("x"))
    # stalls: three on each side, open to the court
    goods = [(BARREL, SU + "sack[open=false]"), (MC + "melon", MC + "pumpkin"), (SU + "jar", MC + "decorated_pot[cracked=false,facing=north,waterlogged=false]"),
             (MC + "hay_block[axis=y]", SU + "sack[open=false]"), (MC + "bricks", MC + "terracotta"), (MC + "spruce_log[axis=z]", MC + "oak_log[axis=z]")]
    wool = ["red", "yellow", "green", "blue", "orange", "red"]
    for k in range(6):
        west = k < 3
        sz = 9 + (k % 3) * 5
        xs = [3, 4, 5] if west else [W - 4, W - 5, W - 6]                               # back … front
        g1, g2 = goods[k]
        for z in range(sz, sz + 4):
            m.set(xs[0], 1, z, g1 if (z - sz) % 2 else g2)
            if z in (sz + 1, sz + 2): m.set(xs[0], 2, z, g2)
            for i, x in enumerate(xs): m.set(x, 4, z, f"{MC}{wool[k] if (z - sz) % 2 == 0 else 'white'}_wool")
            front = xs[2] + (1 if west else -1)
            m.set(front, 4, z, f"{SU}awning_{wool[k] if (z - sz) % 2 == 0 else 'white'}[bottom=true,facing={'east' if west else 'west'},slanted=true]")
            if z != sz + 3: m.set(xs[2], 1, z, slab("spruce", "top"))
        m.set(xs[2], 2, sz + 1, g1 if "log" not in g1 and "bricks" not in g1 else SU + "jar")
        for z in (sz, sz + 3):
            for x in (xs[0], xs[2]):
                for y in range(1, 4):
                    if x == xs[2] and y == 1 and z == sz: continue
                    m.set(x, y, z, FENCE)
        m.set(xs[1], 3, sz + 1, d.lantern(True))
    # fountain in the middle of the court
    fx, fz, r = cx, 14, 2
    for x in range(fx - r, fx + r + 1):
        for z in range(fz - r, fz + r + 1):
            q = math.hypot(x - fx, z - fz)
            if q <= r + 0.3: m.set(x, 0, z, MC + "smooth_quartz"); m.set(x, 1, z, slab("smooth_quartz") if q > r - 0.7 else MC + "water[level=0]")
    m.set(fx, 1, fz, MC + "smooth_quartz"); m.set(fx, 2, fz, MC + "chiseled_quartz_block"); m.set(fx, 3, fz, SU + "statue[facing=south,powered=false,waterlogged=false]")
    # lamps, planters and a cart at the entrance
    for x in (9, 17):
        for z in (11, 17): m.set(x, 1, z, MC + "stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"); m.set(x, 2, z, d.lantern(False))
    for x in (2, W - 3): m.set(x, 1, 2, MC + "potted_red_tulip"); m.set(x, 1, 4, SU + "urn")
    for x in (3, 4): m.set(x, 1, 3, BARREL)
    m.set(3, 2, 3, BARREL); m.set(W - 5, 1, 3, MC + "hay_block[axis=x]"); m.set(W - 4, 1, 3, MC + "hay_block[axis=x]"); m.set(W - 4, 2, 3, MC + "hay_block[axis=x]")
    cart(m, 8, 21, SU + "sack[open=false]")
    return m, (cx, 1, D - 3)


PIECES["civic/mercatus"] = mercatus
