"""Buildings of the Greek villages: houses, villa, temple, smithy, bakery, library and town hall, all of our own design.

    python3 tools/roma/peoples_graecia.py [part of a name ...]

How they look: warm white lime plaster over a foot of rough limestone, low roofs of weathered red tiles on rafters one can see,
shutters and doors in the blue-green of the Aegean, courts with a wall that carries its own little tiles, vines, olives, jars.
Inside after the houses of Olynthos: the porch (pastas) before the rooms, the hearth, the men's room (andron) with a pebble mosaic
and couches, looms on the upper floor. Public buildings: marble, blue and red paint, a little gold (as in Rhodes, capital_graecia.py).

Every model: y = 0 is the ground/floor layer, entrance south (+z), anchor = front centre on the ground. The stages of one
building share footprint and anchor.
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, AIR, stairs, slab
import details as d
import ornament as o
from peoples import door, bed, log, pot, barrel, chest, campfire, PANE, GRASS
from peoples_parts import MC, NS, SU, OPP, STEP, st, sl, tr, fence, wall, mix, free, put, ground, shelf, sconce, write
from squares import crown, OLIVE, CYP, OAK

W = 19
C = W // 2
CHALK = [NS + "white_chalk"] * 5 + [MC + "calcite"] * 2                  # lime plaster
RUBBLE = [NS + "cobbled_travertine", NS + "travertine", NS + "cobbled_travertine", NS + "travertine_bricks", NS + "light_gray_chalk"]
QUOIN = NS + "travertine_bricks"
PAVE = [NS + "travertine_tiles", NS + "polished_travertine", NS + "travertine_tiles", NS + "travertine", NS + "cracked_travertine_tiles"]
COURT = [NS + "travertine", NS + "cobbled_travertine", NS + "travertine_tiles", NS + "cobbled_travertine", NS + "travertine", MC + "gravel"]
PATH = [MC + "dirt_path"] * 6 + [MC + "coarse_dirt", MC + "gravel"]
CY, OL = NS + "cypress", NS + "olive"
BEAM = NS + "stripped_cypress_log[axis=%s]"
TEAL = MC + "warped"
MARBLE, QUARTZ, VEIN = MC + "smooth_quartz", MC + "quartz_block", MC + "polished_diorite"
RED, OCHRE, BLACK, BLUE = MC + "red_terracotta", MC + "yellow_terracotta", MC + "black_terracotta", SU + "lapis_bricks"
GOLD, BRONZE = "rebuildrome:gilded_stone", MC + "waxed_cut_copper"
STATUE = SU + "statue[facing={},powered=false,waterlogged=false]"
URN, SACK, JAR = SU + "urn[treasure=false,waterlogged=false]", SU + "sack[open=false]", SU + "jar"
WATER = MC + "water[level=0]"
CARPET = MC + "{}_carpet"
BOOKS = MC + "bookshelf"
CANDLE = MC + "candle[candles=3,lit=true,waterlogged=false]"
CLAYS = [NS + "kaolin_bricks"] * 3 + [NS + "orange_kaolin_bricks"]         # tiles, a few of them bleached by the sun


# ------------------------------------------------------------------ walls

def plaster(m, x0, z0, x1, z1, y0, y1, foot=1, dado=None, band=None):
    """Plastered wall ring on a foot of rough stone; `dado` = painted course above it, `band` = painted course at the top."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, mix(RUBBLE, x, y, z) if y < y0 + foot else dado if dado and y == y0 + foot else band if band and y == y1 else mix(CHALK, x, y, z))


def partition(m, cells, y0, y1, dado=None):
    for x, z in cells:
        for y in range(y0, y1 + 1):
            m.set(x, y, z, dado if dado and y == y0 else mix(CHALK, x, y, z))


def foot_step(m, x0, z0, x1, z1, gap=()):
    """The stone foot stands out a little: a course of low slabs round the wall, where nothing else is."""
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if (x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1)) and (x, z) not in gap:
                put(m, x, 1, z, sl(NS + "cobbled_travertine"))


def window(m, x, y, z, facing, h=1, shut=TEAL, box=False, glass=PANE):
    """Opening with a stone lintel, open shutters, flowers on the sill if wanted."""
    dx, dz = STEP[facing]
    sx, sz = (1, 0) if dx == 0 else (0, 1)
    for q in range(h):
        m.set(x, y + q, z, glass)
        for s in (-1, 1):
            if shut:
                put(m, x + dx + s * sx, y + q, z + dz + s * sz, tr(shut, facing, "top", True))
    if box:                                                              # a board with a flower pot
        put(m, x + dx, y - 1, z + dz, tr(CY, facing, "top"))
        put(m, x + dx, y, z + dz, MC + mix(["potted_red_tulip", "potted_azure_bluet", "potted_poppy", "potted_allium"], x, y, z))


def doorway(m, x, y, z, facing="south", wood=TEAL, frame=QUOIN, step=True):
    """Door in a stone frame, with a threshold."""
    kind = wood.split(":")[1]
    ns = wood.split(":")[0]
    m.set(x, y, z, f"{ns}:{kind}_door[facing={facing},half=lower,hinge=left,open=false,powered=false]")
    m.set(x, y + 1, z, f"{ns}:{kind}_door[facing={facing},half=upper,hinge=left,open=false,powered=false]")
    sx, sz = (1, 0) if STEP[facing][0] == 0 else (0, 1)
    if frame:
        for s in (-1, 1):
            for q in (0, 1):
                m.set(x + s * sx, y + q, z + s * sz, frame)
        for s in (-1, 0, 1):
            m.set(x + s * sx, y + 2, z + s * sz, frame)
    m.set(x, y - 1, z, NS + "polished_travertine") if step else None


def rafters(m, cells, y, facing, wood=NS + "stripped_cypress_log", every=2, shift=0):
    """Ends of the rafters below the eaves: `cells` just outside the wall."""
    for i, (x, z) in enumerate(cells):
        if (i + shift) % every == 0:
            put(m, x, y, z, o.post(facing, "plain", wood).replace("conditional=true", "conditional=false"))


# ------------------------------------------------------------------ roofs

def weather(m):
    """The warm tiles of the Greeks instead of the plain Roman ones; no two were fired alike. Same cell, same tile."""
    for (x, y, z), s in list(m.blocks.items()):
        if "shingle" in s:
            m.blocks[(x, y, z)] = s.replace("=" + o.TILE, "=" + mix(CLAYS, x, 0, z))


def slope(m, cells, y, ends=None, fill=None, **kw):
    """Roof over {(x, z): distance from the eaves}. `ends` = 'x' or 'z': the axis along which it runs on beyond its ends (gables)."""
    ghosts = {}
    if ends:
        k = "xz".index(ends)
        lo, hi = min(c[k] for c in cells), max(c[k] for c in cells)
        for c, dd in cells.items():
            if c[k] in (lo, hi):
                e = (c[k] - 1 if c[k] == lo else c[k] + 1)
                ghosts[(e, c[1]) if k == 0 else (c[0], e)] = dd
    return o.tiles(m, cells, y, ghosts=ghosts, flush=True, **kw)


def gable_ends(m, cells, y, walls, fill=None):
    """Closes the triangles between wall top and roof: `walls` = cells of the end walls."""
    for x, z in walls:
        if (x, z) in cells:
            for q in range(y, y + cells[(x, z)] // 2):
                m.set(x, q, z, fill or mix(CHALK, x, q, z))


def coping(m, x0, z0, x1, z1, y):
    """Little tiles on a garden wall."""
    run = "east" if z0 == z1 else "north"
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            m.set(x, y, z, o.ridge(run, "two_way"))


def yard_wall(m, runs, h=2, y=1):
    """Plastered court wall under tiles; runs = [(x0, z0, x1, z1), …], corners belong to the first run."""
    for x0, z0, x1, z1 in runs:
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                if free(m, x, y, z) or "slab" in m.get(x, y, z):
                    for q in range(h):
                        m.set(x, y + q, z, mix(RUBBLE if q == 0 else CHALK, x, y + q, z))
        coping(m, x0, z0, x1, z1, y + h)
    for i, (x0, z0, x1, z1) in enumerate(runs):                          # corners: the tiles meet
        for a in ((x0, z0), (x1, z1)):
            if any(j != i and min(b[0], b[2]) <= a[0] <= max(b[0], b[2]) and min(b[1], b[3]) <= a[1] <= max(b[1], b[3]) for j, b in enumerate(runs)):
                m.set(a[0], y + h, a[1], o.ridge("north", "four_way"))


def court_gate(m, c, z, h=3, half=1, eaves=(2, 2)):
    """Gate of a court: two piers, a beam, a small saddle roof over them. The way through is 2 * half + 1 wide; `eaves` = how far
    the roof reaches beyond it on the left and on the right."""
    for s in (-1, 1):
        x = c + s * (half + 1)
        for y in range(1, h + 1):
            m.set(x, y, z, mix(RUBBLE, x, y, z) if y == 1 else QUOIN if y == h else mix(CHALK, x, y, z))
    for x in range(c - half, c + half + 1):
        for y in range(1, h):
            m.set(x, y, z, None)
        m.set(x, h, z, BEAM % "x")
    for x in range(c - half - eaves[0], c + half + eaves[1] + 1):        # saddle roof: the ridge right on the beam
        for dz, f in ((1, "north"), (-1, "south")):
            m.set(x, h, z + dz, o.shingle(f, kind="shingle_flat"))
        m.set(x, h + 1, z, o.ridge("east"))


# ------------------------------------------------------------------ yard and garden

def olive(m, x, z, h=2, r=2):
    m.set(x, 0, z, MC + "rooted_dirt")
    for y in range(1, h + 1):
        m.set(x, y, z, OL + "_log[axis=y]")
    m.set(x + 1, h + 1, z, OL + "_log[axis=x]"); m.set(x, h + 1, z, OL + "_wood[axis=y]")
    crown(m, x, h + 2, z, r, 1, OLIVE)


def cypress(m, x, z, h=8):
    m.set(x, 0, z, MC + "podzol[snowy=false]"); m.set(x, 1, z, CY + "_log[axis=y]")
    for y in range(2, h + 1):
        m.set(x, y, z, CYP)
        if y < h - 2:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                put(m, x + dx, y, z + dz, CYP) if 0 <= x + dx < m.sx and 0 <= z + dz < m.sz else None


def well(m, x, z):
    """Draw well: a round stone mouth, a beam on two posts with the rope and the bucket."""
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(x + dx, 0, z + dz, mix(RUBBLE, x + dx, 0, z + dz))
            if dx and dz:
                m.set(x + dx, 1, z + dz, sl(NS + "travertine_brick"))
            elif dx or dz:
                f = {(1, 0): "west", (-1, 0): "east", (0, 1): "north", (0, -1): "south"}[(dx, dz)]
                m.set(x + dx, 1, z + dz, st(NS + "travertine_brick", f))
    m.set(x, 0, z, WATER); m.set(x, 1, z, None)
    for s in (-1, 1):
        m.set(x + s, 1, z, QUOIN)
        for y in (2, 3):
            m.set(x + s, y, z, fence(CY))
        m.set(x + s, 4, z, CY + "_slab[type=bottom,waterlogged=false]")
    m.set(x, 4, z, BEAM % "x"); m.set(x, 3, z, MC + "chain[axis=y,waterlogged=false]"); m.set(x, 2, z, MC + "cauldron")


def oven(m, x, z, lit=True):
    """Domed bread oven, three wide and two deep, its mouth to the south; a chimney pot behind."""
    CLAY = [MC + "packed_mud", MC + "mud_bricks", MC + "packed_mud"]
    for dx in (0, 1, 2):
        for dz in (0, 1):
            m.set(x + dx, 0, z + dz, mix(RUBBLE, x + dx, 0, z + dz)); m.set(x + dx, 1, z + dz, mix(RUBBLE, x + dx, 1, z + dz))
    m.set(x + 1, 1, z + 1, MC + "coal_block"); m.set(x + 1, 1, z + 1, MC + f"furnace[facing=south,lit={'true' if lit else 'false'}]")
    m.set(x, 2, z, st(MC + "mud_brick", "south", shape="outer_left")); m.set(x + 2, 2, z, st(MC + "mud_brick", "south", shape="outer_right"))
    m.set(x + 1, 2, z, mix(CLAY, x, 2, z)); m.set(x + 1, 2, z + 1, st(MC + "mud_brick", "north"))
    m.set(x, 2, z + 1, st(MC + "mud_brick", "north", shape="outer_right")); m.set(x + 2, 2, z + 1, st(MC + "mud_brick", "north", shape="outer_left"))
    m.set(x + 1, 3, z, wall(MC + "mud_brick"))


def jars(m, cells, y=1, kinds=None):
    for i, (x, z) in enumerate(cells):
        put(m, x, y, z, (kinds or [pot(), URN, pot(), barrel()])[i % len(kinds or (0, 0, 0, 0))])


def vine(m, cells, y, dense=3):
    """Vine leaves on a beam or trellis."""
    for x, z in cells:
        if mix(list(range(4)), x, y, z) < dense:
            put(m, x, y, z, OAK)


def trellis(m, x0, z0, x1, z1, y=3, posts=True, wood=CY):
    """Vine arbour: posts, beams, laths, leaves."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            corner = x in (x0, x1) and z in (z0, z1)
            if corner and posts:
                for q in range(1, y):
                    put(m, x, q, z, fence(wood))
            if z in (z0, z1):
                put(m, x, y, z, BEAM % "x")
            elif (x - x0) % 2 == 0:
                put(m, x, y, z, tr(wood, "north", "bottom"))
            if mix([0, 1, 1, 1, 0], x, y, z):
                put(m, x, y + 1, z, OAK)


def flowers(m, cells, kinds=("lavender", "poppy", "allium", "oxeye_daisy", "short_grass")):
    for x, z in cells:
        k = mix(list(kinds), x, 5, z)
        if m.get(x, 1, z) != AIR:
            continue
        m.set(x, 0, z, GRASS)
        if k == "lavender":
            m.set(x, 1, z, NS + "lavender[half=lower]"); put(m, x, 2, z, NS + "lavender[half=upper]")
        elif k == "rose_bush":
            m.set(x, 1, z, MC + "rose_bush[half=lower]"); put(m, x, 2, z, MC + "rose_bush[half=upper]")
        elif k:
            m.set(x, 1, z, k if ":" in k else MC + k)


# ------------------------------------------------------------------ furniture

def table(m, x, z, y=1, long=1, wood=CY, seats="ns", top=()):
    """Table `long` blocks along x with stools north and south of it."""
    for i in range(long):
        m.set(x + i, y, z, sl(wood, "top"))
        if i < len(top) and top[i]:
            put(m, x + i, y + 1, z, top[i])
        if "n" in seats:
            put(m, x + i, y, z - 1, st(wood, "north"))
        if "s" in seats:
            put(m, x + i, y, z + 1, st(wood, "south"))


def hearth(m, x, z, y=1):
    """Square hearth sunk into the floor with a kerb, open on no side: fire in the middle of the room."""
    m.set(x, y - 1, z, MC + "cobblestone"); m.set(x, y, z, campfire())
    for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(x + dx, y - 1, z + dz, QUOIN)


def rug(m, x0, z0, x1, z1, y, a="red", b="white"):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            put(m, x, y, z, CARPET.format(a if x in (x0, x1) or z in (z0, z1) else b))


def lamp(m, x, y, z, drop=0):
    for k in range(drop):
        m.set(x, y - k, z, MC + "chain[axis=y,waterlogged=false]")
    m.set(x, y - drop, z, d.lantern())


def altar(m, x, z, y=1):
    """House altar with a small flame."""
    m.set(x, y, z, MC + "chiseled_quartz_block"); m.set(x, y + 1, z, CANDLE)


def pebbles(m, x0, z0, x1, z1, y=0):
    """Pebble mosaic of a men's room: dark ground, white wave border, a rosette in the middle."""
    cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = min(x - x0, x1 - x, z - z0, z1 - z)
            q = max(abs(x - cx), abs(z - cz))
            m.set(x, y, z, MC + "polished_blackstone" if e == 0 else (MC + "calcite" if (x + z) % 2 else RED) if e == 1 and q > 1.1 else MC + "chiseled_quartz_block" if q < 0.6 else MC + "calcite" if q < 1.1 else MC + "blackstone")


# ================================================================== houses

def paved_way(m, x0, z0, x1, z1, mat=PATH):
    ground(m, x0, z0, x1, z1, mat)


def house1():
    """A farmer's house: living room and chamber under one low roof that reaches out over the porch, the kitchen in a wing beside it;
    in the court an olive tree, the well, jars along the wall, a gate with a little roof."""
    m = Model(W, 20, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    x0, x1, z0, z1 = 2, 16, 2, 7                                         # rooms; porch z 8-9, eaves z 1 and 10
    ground(m, x0, z0, x1, z1, [MC + "packed_mud", MC + "packed_mud", NS + "travertine_tiles", MC + "packed_mud"])
    ground(m, x0, 8, 11, 9, PAVE)
    cells = {(x, z): min(z - 1, 10 - z) for x in range(x0 - 1, x1 + 2) for z in range(1, 11)}
    plaster(m, x0, z0, x1, z1, 1, 3)
    for x in range(x0, x1 + 1):                                          # the front wall is one course higher, the roof still climbs there
        m.set(x, 4, z1, mix(CHALK, x, 4, z1))
    gable_ends(m, cells, 4, [(x, z) for x in (x0, x1) for z in range(z0, z1 + 1)])
    partition(m, [(11, z) for z in range(z0 + 1, z1)], 1, 3); gable_ends(m, cells, 4, [(11, z) for z in range(z0, z1 + 1)])
    # wing of the kitchen
    a0, a1, b1 = 12, 16, 12
    ground(m, a0, 8, a1, b1, [MC + "packed_mud", NS + "cobbled_travertine", MC + "packed_mud"])
    plaster(m, a0, z1, a1, b1, 1, 3)
    for x in range(a0, a1 + 1):
        m.set(x, 4, z1, mix(CHALK, x, 4, z1))
    wing = {(x, z): min(x - a0 + 1, a1 + 1 - x) for x in range(a0 - 1, a1 + 2) for z in range(8, b1 + 2)}
    gable_ends(m, wing, 4, [(x, b1) for x in range(a0, a1 + 1)])
    slope(m, cells, 4, "x")
    for (x, z) in list(wing):                                            # where the big roof is higher it stays
        if (x, z) in cells and cells[(x, z)] // 2 >= wing[(x, z)] // 2 and z < 10 and x in (a0 - 1, a1 + 1, a0, a1):
            wing.pop((x, z))
    slope(m, wing, 4, "z")
    # porch: posts, beam, vine
    for x in range(x0, a0):
        m.set(x, 3, 9, BEAM % "x")
    for x in (x0, 7, 11):
        for y in (1, 2):
            m.set(x, y, 9, OL + "_log[axis=y]")
    for x in (4, 6, 9, 10):
        rafters(m, [(x, 8)], 4, "south")
    vine(m, [(x, 10) for x in range(1, 7)], 3, 3); vine(m, [(1, 10), (2, 10)], 2, 4); vine(m, [(1, 10)], 1, 4)
    # doors and windows
    doorway(m, 9, 1, z1); doorway(m, 11, 1, 5, "east", wood=CY, frame=None); doorway(m, a0, 1, 9, "west", wood=CY, frame=None)
    window(m, 5, 2, z1, "south", box=True)
    window(m, x0, 2, 5, "west"); window(m, 5, 2, z0, "north"); window(m, 9, 2, z0, "north"); window(m, 14, 2, z0, "north"); window(m, x1, 2, 4, "east", box=True)
    window(m, x1, 2, 10, "east"); window(m, 14, 2, b1, "south", box=True)
    rafters(m, [(x, 1) for x in range(x0, x1 + 1)], 3, "north"); rafters(m, [(a1 + 1, z) for z in range(8, b1 + 1)], 3, "east"); rafters(m, [(a0 - 1, z) for z in range(10, b1 + 1)], 3, "west")
    # living room: hearth in the middle, loom, table under the window, bench along the wall, stores
    hearth(m, 7, 4)
    for x in (4, 7, 10):
        for z in range(z0 + 1, z1):
            m.set(x, 4, z, BEAM % "z")
    m.set(3, 1, 3, MC + "loom[facing=south]"); m.set(4, 1, 3, MC + "white_wool"); m.set(5, 1, 3, barrel())
    for x in (8, 9):
        m.set(x, 1, 3, st(CY, "north"))
    m.set(10, 1, 3, pot()); m.set(10, 2, 3, None); shelf(m, 6, 2, 3, "south"); shelf(m, 7, 2, 3, "south")
    table(m, 4, 6, long=2, seats="", top=(pot(), CANDLE)); m.set(3, 1, 6, st(CY, "west")); m.set(3, 1, 5, st(CY, "west")); m.set(6, 1, 6, st(CY, "east"))
    rug(m, 5, 5, 6, 5, 1, "red")
    lamp(m, 4, 3, 5)
    # chamber: beds, chest, the altar of the house
    bed(m, 13, 1, 3, "white"); bed(m, 15, 1, 3, "light_blue"); m.set(14, 1, 3, chest("south")); altar(m, 15, 6); m.set(12, 1, 3, URN); rug(m, 13, 5, 14, 6, 1, "blue")
    for z in range(z0 + 1, z1):
        m.set(14, 4, z, BEAM % "z")
    lamp(m, 14, 3, 5)
    # kitchen
    m.set(13, 1, 8, MC + "furnace[facing=south,lit=true]"); m.set(14, 1, 8, MC + "smoker[facing=south,lit=false]"); m.set(15, 1, 8, barrel()); m.set(15, 2, 8, URN)
    m.set(15, 1, 10, MC + "crafting_table"); m.set(15, 1, 11, SACK); m.set(13, 1, 11, pot()); m.set(14, 1, 11, barrel()); shelf(m, 13, 3, 8, "south"); shelf(m, 14, 3, 8, "south")
    m.set(14, 3, 10, BEAM % "x"); m.set(13, 3, 10, BEAM % "x"); m.set(15, 3, 10, BEAM % "x")
    m.set(14, 4, 10, None); sconce(m, 13, 2, 10, "east")
    # court
    paved_way(m, 8, 10, 10, 18); ground(m, 2, 10, 11, 10, COURT); ground(m, 8, 11, 12, 16, COURT); ground(m, 5, 11, 7, 12, COURT)
    olive(m, 4, 14)
    well(m, 14, 15)
    yard_wall(m, [(1, 11, 1, 17), (1, 17, 17, 17), (17, 13, 17, 17)], h=1)
    court_gate(m, C, 17, eaves=(1, 1))
    jars(m, [(2, 16), (3, 16), (11, 11), (2, 12)]); m.set(11, 1, 10, SU + "sack[open=true]")
    m.set(6, 1, 16, st(CY, "south")); m.set(5, 1, 16, st(CY, "south"))
    m.set(3, 1, 8, st(CY, "north")); m.set(4, 1, 8, st(CY, "north")); m.set(10, 1, 8, URN); m.set(6, 1, 8, pot())
    weather(m)
    return m, (C, 1, W - 1)


def balustrade(m, cells, y, axis="x", wood=TEAL):
    """Railing of slats: fences joined along the axis."""
    ew, ns = ("true", "false") if axis == "x" else ("false", "true")
    for x, z in cells:
        put(m, x, y, z, f"{wood}_fence[east={ew},north={ns},south={ns},waterlogged=false,west={ew}]")


def column(m, x, z, y0, y1, mat=MARBLE, low=None, trim=None, kind="blockpillar"):
    """Round column with base and capital; `low` = painted lower part of the shaft."""
    o.shaft(m, x, z, y0, y1, mat, trim, kind)
    if low and y1 - y0 > 2:
        for y in range(y0 + 1, y0 + 1 + (y1 - y0) // 3):
            m.set(x, y, z, o.pillar("pillar_column", low, kind))


def flight(m, x, z, dx, dz, y0, n, wood=CY, under=True):
    """Stairs of n steps from (x, z) in direction (dx, dz); clears the head room."""
    f = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}[(dx, dz)]
    for i in range(n):
        px, pz = x + dx * i, z + dz * i
        m.set(px, y0 + i, pz, st(wood, f))
        if under and i:
            m.set(px, y0 + i - 1, pz, st(wood, OPP[f], "top"))
        for q in range(1, 4):
            m.set(px, y0 + i + q, pz, None)


def house3():
    """A well-to-do house after those of Olynthos: two storeys under a broad roof, before them the porch with columns and a balcony
    in blue-green; the men's room with its pebble floor in a wing towards the street; in the court the olive tree, the well, an altar."""
    m = Model(W, 24, W)
    m.fill(0, 0, 0, W - 1, 0, W - 1, GRASS)
    U, E = 4, 8                                                          # upper floor, eaves of the main roof
    x0, x1, xw = 1, 17, 11                                               # outer walls, wall between house and wing
    ground(m, x0, 1, xw, 8, PAVE); ground(m, xw, 1, x1, 17, PAVE)
    # ---- main house
    plaster(m, x0, 1, x1, 6, 1, U - 1)
    plaster(m, xw, 6, x1, 17, 1, U)
    m.fill(x0 + 1, U, 2, x1 - 1, U, 8, CY + "_planks")
    plaster(m, x0, 1, xw, 6, U, E - 1, foot=0, band=RED); plaster(m, xw, 1, x1, 8, U, E - 1, foot=0, band=RED)
    for x in range(x0, x1 + 1):                                          # string course between the storeys
        m.set(x, U, 1, NS + "polished_travertine")
    for z in range(1, 9):
        m.set(x1, U, z, NS + "polished_travertine")
        m.set(x0, U, z, NS + "polished_travertine")
    for z in (7, 8):                                                     # end wall of porch and balcony
        for y in range(1, E):
            m.set(x0, y, z, mix(RUBBLE if y == 1 else CHALK, x0, y, z) if y != U else NS + "polished_travertine")
    cells = {(x, z): min(z, 9 - z) for x in range(x0 - 1, x1 + 2) for z in range(0, 10)}
    gable_ends(m, cells, E, [(x, z) for x in (x0, x1) for z in range(1, 9)])
    partition(m, [(xw, z) for z in range(2, 6)], 1, U - 1)
    m.fill(x0 + 1, U, 2, x1 - 1, U, 5, CY + "_planks")
    slope(m, cells, E, "x")
    for x in range(x0 + 1, x1):                                          # ceiling of the upper rooms
        for z in range(2, 8 if x > xw else 6):
            put(m, x, E, z, sl(CY, "top")) if m.get(x, E, z) == AIR else None
    # ---- porch and balcony
    for x in range(x0 + 1, xw):
        m.set(x, U, 8, BEAM % "x"); m.set(x, U, 7, CY + "_planks"); m.set(x, E - 1, 8, BEAM % "x")
    for x in (4, 7):
        column(m, x, 8, 1, U - 1)
        for y in (U + 1, U + 2):
            m.set(x, y, 8, NS + "stripped_cypress_log[axis=y]")
    balustrade(m, [(x, 8) for x in range(x0 + 1, xw)], U + 1)
    m.set(2, U + 1, 8, None)
    for i in range(4):                                                   # stone steps from the court up to the balcony
        for q in range(1, 1 + i):
            m.set(2, q, 12 - i, mix(RUBBLE, 2, q, 12 - i))
        m.set(2, 1 + i, 12 - i, st(NS + "travertine_brick", "north"))
    doorway(m, 8, 1, 6); doorway(m, xw, 1, 8, "west", wood=CY, frame=None); doorway(m, xw, 1, 4, "west", wood=CY, frame=None)
    doorway(m, 8, U + 1, 6, frame=None, step=False)
    doorway(m, xw, U + 1, 7, "west", frame=None, step=False)
    window(m, 5, 2, 6, "south", shut=None); window(m, 10, U + 2, 6, "south", shut=None)
    for x in (4, 8, 13, 15):
        window(m, x, 2, 1, "north", shut=CY)
    for x in (4, 8, 14):
        window(m, x, U + 2, 1, "north")
    window(m, x0, 2, 4, "west", shut=CY); window(m, x0, U + 2, 4, "west", box=True); window(m, x1, 2, 4, "east", shut=CY); window(m, x1, U + 2, 3, "east", box=True); window(m, x1, U + 2, 6, "east", box=True)
    rafters(m, [(x, 0) for x in range(x0, x1 + 1)], E - 1, "north"); rafters(m, [(x, 9) for x in range(x0, x1 + 1)], E - 1, "south")
    # ---- wing: kitchen, men's room
    wing = {(x, z): min(x - xw + 1, x1 + 1 - x) for x in range(xw - 1, x1 + 2) for z in range(9, 19)}
    for x in range(xw, x1 + 1):                                          # gable to the street
        for q in range(U + 1, U + 1 + wing[(x, 17)] // 2):
            m.set(x, q, 17, mix(CHALK, x, q, 17))
        m.set(x, U, 17, RED)
    slope(m, wing, U + 1, "z", only_free=True)
    m.set((xw + x1) // 2, U + 1, 18, o.panel("roundel", "south", mat=BRONZE))
    partition(m, [(x, 11) for x in range(xw + 1, x1)], 1, U)
    for x in range(xw + 1, x1):
        for z in range(9, 17):
            if z != 11:
                put(m, x, U + 1, z, CY + "_planks")
    for z in (8, 14):                                                    # beams
        for x in range(xw + 1, x1):
            put(m, x, U, z, BEAM % "x")
    doorway(m, xw, 1, 14, "west", frame=QUOIN); window(m, xw, 2, 10, "west", shut=TEAL)
    for x in (13, 15):
        window(m, x, 2, 17, "south", box=True, h=1)
    window(m, x1, 2, 9, "east", shut=CY); window(m, x1, 2, 14, "east", box=True)
    rafters(m, [(x1 + 1, z) for z in range(9, 18)], U, "east"); rafters(m, [(xw - 1, z) for z in range(10, 18)], U, "west", shift=1)
    # ---- court
    ground(m, 2, 9, 10, 16, COURT); ground(m, 8, 9, 10, 18, [NS + "travertine_tiles", NS + "polished_travertine", NS + "travertine_tiles"])
    for x, z in ((3, 13), (4, 13), (5, 13), (3, 14), (5, 14), (3, 15), (4, 15), (5, 15)):
        m.set(x, 0, z, GRASS); m.set(x, 1, z, sl(NS + "cobbled_travertine"))
    olive(m, 4, 14, h=3)
    yard_wall(m, [(1, 9, 1, 17), (1, 17, 10, 17)])
    court_gate(m, C, 17, h=3, eaves=(2, 0))
    m.set(xw, 3, 17, mix(CHALK, xw, 3, 17)); m.set(xw, 4, 17, RED)
    m.set(6, 1, 11, MC + "chiseled_quartz_block"); m.set(6, 2, 11, campfire()); m.set(6, 0, 11, MARBLE)
    jars(m, [(2, 16), (3, 16), (2, 15)], kinds=[pot(), URN, pot()]); m.set(10, 1, 16, pot()); m.set(10, 1, 12, URN); m.set(10, 1, 11, pot())
    m.set(3, 1, 10, MC + "water_cauldron[level=3]"); m.set(3, 1, 11, URN)
    for x in (2, 3):
        m.set(x, 1, 7, st(CY, "north"))
    m.set(5, 1, 7, pot())
    # ---- inside, below: living room with the hearth, store, kitchen, men's room
    hearth(m, 6, 4)
    m.set(2, 1, 2, chest("south")); m.set(3, 1, 2, pot()); m.set(2, 1, 3, URN); shelf(m, 2, 3, 2, "south"); shelf(m, 3, 3, 2, "south")
    table(m, 3, 4, long=2, seats="", top=(JAR, CANDLE)); m.set(2, 1, 4, st(CY, "west")); m.set(2, 1, 5, st(CY, "west"))
    for x in (5, 6, 7):
        m.set(x, 1, 2, st(CY, "north"))
    m.set(9, 1, 2, BOOKS); m.set(10, 1, 2, BOOKS); m.set(10, 2, 2, MC + "potted_azure_bluet"); m.set(9, 2, 2, URN)
    altar(m, 10, 5); rug(m, 8, 3, 9, 5, 1, "red", "red")
    for z in (4,):
        lamp(m, 4, U - 1, z); lamp(m, 9, U - 1, z)
    for i, (x, z) in enumerate(((12, 2), (13, 2), (14, 2), (15, 2), (16, 2), (16, 3), (16, 4), (16, 5), (12, 5))):      # store
        m.set(x, 1, z, [barrel(), pot(), barrel("south"), SACK, pot(), barrel(), URN, SACK, pot()][i])
    m.set(12, 2, 2, SACK); m.set(14, 2, 2, barrel("south")); lamp(m, 14, U - 1, 4); doorway(m, 14, 1, 6, wood=CY, frame=None)
    m.set(16, 1, 7, MC + "furnace[facing=west,lit=true]"); m.set(16, 1, 8, MC + "smoker[facing=west,lit=false]"); m.set(16, 2, 7, MC + "bricks"); m.set(16, 3, 7, MC + "bricks"); m.set(16, 1, 10, barrel()); m.set(16, 2, 10, URN)
    table(m, 13, 9, long=2, seats="", top=(pot(), None)); m.set(12, 1, 10, SACK); m.set(13, 1, 10, MC + "crafting_table"); m.set(14, 1, 10, pot()); shelf(m, 12, 3, 10, "north"); shelf(m, 13, 3, 10, "north"); lamp(m, 14, U - 1, 8)
    pebbles(m, 12, 12, 16, 16)
    for x, z, f, col in ((12, 12, "west", "red"), (14, 12, "west", "blue"), (16, 12, "north", "red"), (16, 14, "north", "blue"), (15, 16, "east", "red"), (13, 16, "east", "blue")):
        bed(m, x, 1, z, col, facing=f)
    m.set(14, 1, 14, sl(CY, "top")); m.set(14, 2, 14, URN); m.set(12, 1, 16, pot()); lamp(m, 14, U - 1, 14)
    for z in (13, 15):
        sconce(m, 16, 3, z, "west")
    banner_(m, 14, 3, 12, "blue", "south")
    # ---- above: bedroom, women's room with looms
    partition(m, [(6, z) for z in range(2, 6)], U + 1, E - 1); doorway(m, 6, U + 1, 4, "east", wood=CY, frame=None, step=False)
    bed(m, 2, U + 1, 2, "white"); bed(m, 3, U + 1, 2, "light_blue"); m.set(4, U + 1, 2, chest("south")); m.set(5, U + 1, 2, URN)
    for x in (2, 3, 4):
        put(m, x, U + 1, 4, CARPET.format("light_blue")); put(m, x, U + 1, 5, CARPET.format("light_blue"))
    lamp(m, 4, E - 1, 4); lamp(m, 9, E - 1, 4)
    bed(m, 10, U + 1, 2, "yellow"); m.set(9, U + 1, 2, chest("south")); m.set(7, U + 1, 2, BOOKS); m.set(7, U + 2, 2, MC + "potted_oxeye_daisy")
    for i, x in enumerate((12, 13, 14, 15, 16)):
        m.set(x, U + 1, 2, [MC + "loom[facing=south]", MC + "white_wool", MC + "loom[facing=south]", MC + "blue_wool", MC + "red_wool"][i])
    m.set(16, U + 2, 2, MC + "yellow_wool"); m.set(16, U + 1, 7, chest("west")); m.set(16, U + 1, 4, st(CY, "east")); m.set(16, U + 1, 5, st(CY, "east")); rug(m, 13, 4, 14, 6, U + 1, "red", "red")
    m.set(12, U + 1, 5, URN); lamp(m, 14, E - 1, 5)
    weather(m)
    return m, (C, 1, W - 1)


def banner_(m, x, y, z, colour, facing):
    put(m, x, y, z, f"{MC}{colour}_wall_banner[facing={facing}]")


def carpet_bed(m, cells):
    """Flower bed with a clipped edge."""
    flowers(m, cells, ("lavender", "rose_bush", "allium", "poppy", NS + "blue_iris", "oxeye_daisy"))


def spiral(m, x0, z0, y, mat=NS + "travertine_brick", solid=QUOIN):
    """Stairs round the north side of a 4 x 4 room, five up: from (x0, z0 + 3) north, east, and south again to the floor at y + 4."""
    m.set(x0, y, z0 + 2, st(mat, "north")); m.set(x0, y + 1, z0 + 1, st(mat, "north")); m.set(x0, y, z0 + 1, solid)
    m.set(x0, y, z0, solid); m.set(x0, y + 1, z0, solid)
    m.set(x0 + 1, y + 2, z0, st(mat, "east")); m.set(x0 + 2, y + 3, z0, st(mat, "east")); m.set(x0 + 1, y + 1, z0, st(mat, "west", "top")); m.set(x0 + 2, y + 2, z0, st(mat, "west", "top"))
    m.set(x0 + 3, y + 3, z0, solid); m.set(x0 + 3, y + 4, z0 + 1, st(mat, "south")); m.set(x0 + 3, y + 3, z0 + 1, st(mat, "north", "top"))
    for dx in range(4):
        for q in range(y + 4, y + 7):
            m.set(x0 + dx, q, z0, None)
    for q in (y + 5, y + 6):
        m.set(x0 + 3, q, z0 + 1, None)


def villa3():
    """Country house of a rich family: behind a porch with a painted gable a court of columns round a pool, the men's room and the
    library at the street, kitchen and bath, weaving room and guest room at the sides; in the north the great hall under an open
    gallery, beside it a tower with a view over the fields."""
    WX, WZ = 23, 28
    m = Model(WX, 26, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    x0, x1, z0, z1 = 1, 21, 1, 24
    w0, w1, n1, s0 = 5, 17, 6, 18                                        # inner walls: west, east, north, south
    H, U, E = 4, 5, 9                                                    # low wall top, upper floor, eaves of the north wing
    q0, q1, r0, r1 = 8, 14, 9, 15                                        # open part of the court
    ground(m, x0, z0, x1, z1, PAVE)
    foot = lambda x, y, z: QUOIN if y == 1 else BLUE if y == H else mix(CHALK, x, y, z)
    inner = lambda x, y, z: RED if y == 1 else OCHRE if y == H else mix(CHALK, x, y, z)
    for y in range(1, H + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, foot(x, y, z))
                elif x in (w0, w1) and n1 <= z <= s0 or z in (n1, s0):
                    m.set(x, y, z, inner(x, y, z))
    inside = lambda cells: [m.set(x, y, z, inner(x, y, z)) for x, z in cells for y in range(1, H + 1)]
    inside([(x, 12) for x in (2, 3, 4, 18, 19, 20)] + [(x, z) for x in (9, 13) for z in range(19, 24)] + [(6, z) for z in range(2, 6)] + [(16, z) for z in range(2, 6)])
    # ---- low roofs: one ring round the court, open in the middle
    cells, ghosts = {}, {}
    for x in range(x0 - 1, x1 + 2):
        for z in range(n1, z1 + 2):
            if q0 <= x <= q1 and r0 <= z <= r1:
                continue
            k = max(q0 - x, x - q1, r0 - z, z - r1) - 1
            dd = min(x - x0 + 1, x1 + 1 - x, z1 + 1 - z, k)
            (ghosts if z == n1 else cells)[(x, z)] = dd
    for (x, z), dd in cells.items():                                     # ceilings, and the walls up to the tiles
        if dd >= 2 and x0 < x < x1 and z < z1:
            wall_ = x in (w0, w1) and z <= s0 or z == s0
            m.set(x, H + 1, z, mix(CHALK, x, H + 1, z) if wall_ else CY + "_planks")
    o.tiles(m, cells, H + 1, ghosts=ghosts, flush=True, only_free=True)
    # ---- court: columns, beam, floor, pool
    for x in range(w0 + 1, w1):
        for z in range(n1 + 1, s0):
            e = max(q0 - x, x - q1, r0 - z, z - r1)
            m.set(x, 0, z, (MARBLE if (x + z) % 2 else VEIN) if e == 2 else MARBLE if e == 1 else mix(PAVE, x, 0, z))
            if e == 1:
                m.set(x, H, z, QUARTZ if (x + z) % 2 else BLUE)
    for x, z in ((7, 8), (11, 8), (15, 8), (7, 12), (15, 12), (7, 16), (11, 16), (15, 16)):
        if (x, z) != (11, 16):
            column(m, x, z, 1, H - 1)
        m.set(x, H, z, QUARTZ)
    for x in range(c - 2, c + 3):
        for z in range(10, 15):
            e = abs(x - c) == 2 or z in (10, 14)
            m.set(x, 0, z, MARBLE if e else WATER)
            if e and (abs(x - c), z) in ((2, 10), (2, 14)):
                m.set(x, 1, z, sl(MC + "smooth_quartz"))
    m.set(c, 0, 12, QUARTZ); m.set(c, 1, 12, MC + "chiseled_quartz_block"); m.set(c, 2, 12, STATUE.format("south"))
    m.set(c - 1, 1, 11, MC + "lily_pad"); m.set(c + 1, 1, 13, MC + "lily_pad")
    carpet_bed(m, [(8, 9), (9, 9), (8, 10), (14, 9), (13, 9), (14, 10), (8, 15), (9, 15), (8, 14), (14, 15), (13, 15), (14, 14)])
    for x, z in ((6, 7), (16, 7), (6, 17), (16, 17)):
        m.set(x, 1, z, URN if x == z - 1 else pot())
    for x, z in ((6, 12), (16, 12)):
        m.set(x, H, z, None); lamp(m, x, H, z)
    for x in (9, 13):
        lamp(m, x, H, 7); lamp(m, x, H, 17)
    for z in (13, 14):
        m.set(6, 1, z, st(MC + "smooth_quartz", "west"))
    for z in (10, 11):
        m.set(16, 1, z, st(MC + "smooth_quartz", "east"))
    # ---- north wing: hall, bedroom; above the open gallery between two rooms; tower
    m.fill(x0, U, z0, 15, U, n1, CY + "_planks")
    up = lambda x, y, z: NS + "polished_travertine" if y == U else RED if y == E - 1 else mix(CHALK, x, y, z)
    for y in range(U, E):
        for x in range(x0, 16):
            for z in range(z0, n1 + 1):
                if x == x0 or z in (z0, n1):
                    m.set(x, y, z, up(x, y, z))
    for x in range(8, 15):                                               # gallery towards the court
        for y in range(U + 1, E - 1):
            m.set(x, y, n1, None)
        m.set(x, E - 1, n1, BEAM % "x")
    for x in (8, 11, 14):
        column(m, x, n1, U + 1, E - 2)
    balustrade(m, [(x, n1) for x in (9, 10, 12, 13)], U + 1)
    for z in range(2, 6):
        for y in range(U + 1, E):
            m.set(7, y, z, mix(CHALK, 7, y, z) if y > U + 1 else RED)
    top = {(x, z): min(z - z0 + 1, n1 + 1 - z) for x in range(x0 - 1, 16) for z in range(z0 - 1, n1 + 2)}
    gable_ends(m, top, E, [(x0, z) for z in range(z0, n1 + 1)])
    slope(m, top, E, "x")
    for x in range(x0 + 1, 16):
        for z in range(2, 6):
            put(m, x, E, z, sl(CY, "top"))
    T = 13                                                               # the tower
    for y in range(U, T):
        for x in range(16, x1 + 1):
            for z in range(z0, n1 + 1):
                if x in (16, x1) or z in (z0, n1):
                    m.set(x, y, z, NS + "polished_travertine" if y in (U, E) else BLUE if y == T - 1 else QUOIN if x in (16, x1) and z in (z0, n1) and y > E else mix(CHALK, x, y, z))
    m.fill(17, U, 2, 20, U, 5, CY + "_planks"); m.fill(17, E, 2, 20, E, 5, CY + "_planks")
    spiral(m, 17, 2, 1)
    for x, z, f in ((18, n1, "south"), (19, n1, "south"), (18, z0, "north"), (19, z0, "north"), (16, 3, "west"), (16, 4, "west"), (x1, 3, "east"), (x1, 4, "east")):
        m.set(x, E + 1, z, None); m.set(x, E + 2, z, None)               # open windows with railings in the top room
        balustrade(m, [(x, z)], E + 1, "x" if f in ("south", "north") else "z")
    o.hipped(m, 16, z0, x1, n1, T); rafters(m, [(x, n1 + 1) for x in range(16, x1 + 1)], T - 1, "south"); rafters(m, [(x1 + 1, z) for z in range(z0, n1 + 1)], T - 1, "east")
    rafters(m, [(15, z) for z in range(z0, n1 + 1)], T - 1, "west"); rafters(m, [(x, 0) for x in range(16, x1 + 1)], T - 1, "north")
    for x in range(17, 21):
        for z in range(2, 6):
            put(m, x, T, z, CY + "_planks")
    for y in range(U + 1, E + 1):
        m.set(20, y, 5, MC + "ladder[facing=west,waterlogged=false]")
    window(m, x1, U + 2, 4, "east", box=True); window(m, 18, U + 2, z0, "north"); window(m, 18, U + 3, n1, "south", shut=TEAL)
    rafters(m, [(x, 0) for x in range(x0, 16)], E - 1, "north"); rafters(m, [(x, 7) for x in range(x0, 16)], E - 1, "south")
    for x in (3, 12, 9):
        window(m, x, U + 2, z0, "north")
    window(m, 4, U + 2, n1, "south", box=False); window(m, x0, U + 2, 4, "west", box=True)
    doorway(m, 16, U + 1, 4, "west", wood=CY, frame=None, step=False); doorway(m, 7, U + 1, 4, "east", wood=CY, frame=None, step=False)
    # hall, open to the court between two columns
    for x in range(8, 15):
        for y in (1, 2, 3):
            m.set(x, y, n1, None)
    for x in (8, 14):
        for y in (1, 2, 3):
            m.set(x, y, n1, QUARTZ if y != 2 else MC + "quartz_pillar[axis=y]")
    pebbles(m, 8, 2, 14, 5); m.set(11, 0, 3, MC + "chiseled_quartz_block")
    doorway(m, 16, 1, 5, "west", wood=CY, frame=None); doorway(m, 6, 1, 4, "east", wood=CY, frame=None)
    m.set(10, 1, 2, st(CY, "north")); m.set(11, 1, 2, st(CY, "north")); m.set(12, 1, 2, st(CY, "north")); m.set(11, 1, 4, sl(CY, "top")); m.set(11, 2, 4, pot()); m.set(10, 1, 4, sl(CY, "top")); m.set(10, 2, 4, CANDLE)
    m.set(7, 1, 2, MC + "chiseled_quartz_block"); m.set(7, 2, 2, STATUE.format("south")); m.set(15, 1, 2, MC + "chiseled_quartz_block"); m.set(15, 2, 2, STATUE.format("south")); m.set(8, 1, 2, URN); m.set(14, 1, 2, URN)
    for x in (9, 13):
        lamp(m, x, H, 4); banner_(m, x, 3, 2, "blue", "south")
    # bedroom of the house, below
    bed(m, 2, 1, 2, "purple"); bed(m, 3, 1, 2, "purple"); m.set(4, 1, 2, chest("south")); m.set(5, 1, 2, pot()); rug(m, 2, 4, 4, 5, 1, "purple", "white"); m.set(5, 1, 5, URN); lamp(m, 4, H, 4)
    window(m, x0, 2, 4, "west"); window(m, 3, 3, z0, "north"); window(m, 9, 3, z0, "north"); window(m, 13, 3, z0, "north")
    # above: children's room, gallery with couches, study in the tower
    bed(m, 2, U + 1, 2, "yellow"); bed(m, 4, U + 1, 2, "light_blue"); m.set(3, U + 1, 2, chest("south")); m.set(6, U + 1, 2, BOOKS); m.set(6, U + 2, 2, MC + "potted_azure_bluet"); rug(m, 3, 4, 5, 5, U + 1, "light_blue", "white"); lamp(m, 4, E - 1, 4)
    for x in (9, 12):
        for k in (0, 1):
            m.set(x + k, U + 1, 2, st(CY, "north"))
        m.set(x, U + 1, 4, sl(CY, "top")); m.set(x, U + 2, 4, URN if x == 9 else CANDLE)
    m.set(11, U + 1, 2, pot()); m.set(15, U + 1, 2, MC + "loom[facing=south]"); m.set(8, U + 1, 5, None); lamp(m, 11, E - 1, 4)
    m.set(17, U + 1, 5, BOOKS); m.set(18, U + 1, 5, MC + "lectern[facing=north,has_book=false,powered=false]"); m.set(17, U + 2, 5, URN); lamp(m, 18, E - 1, 4)
    m.set(17, E + 1, 2, pot()); m.set(18, E + 1, 4, sl(CY, "top")); m.set(18, E + 2, 4, CANDLE); m.set(17, E + 1, 4, st(CY, "west")); lamp(m, 19, T - 1, 3)
    # ---- west: kitchen, bath
    doorway(m, w0, 1, 9, "west", wood=CY, frame=None); doorway(m, w0, 1, 15, "west", wood=CY, frame=None)
    m.set(2, 1, 7, MC + "furnace[facing=south,lit=true]"); m.set(3, 1, 7, MC + "smoker[facing=south,lit=true]"); m.set(4, 1, 7, barrel()); m.set(2, 2, 7, MC + "bricks"); m.set(2, 3, 7, MC + "bricks")
    m.set(2, 1, 9, SACK); m.set(2, 1, 10, pot()); m.set(2, 1, 11, URN); m.set(3, 1, 11, MC + "crafting_table"); m.set(4, 1, 11, barrel()); shelf(m, 3, 3, 11, "north"); shelf(m, 4, 3, 7, "south"); lamp(m, 3, H, 9)
    for x in (2, 3):
        for z in (15, 16):
            m.set(x, 0, z, WATER)
    m.set(2, 1, 14, sl(MC + "smooth_quartz")); m.set(3, 1, 14, sl(MC + "smooth_quartz")); m.set(4, 0, 15, MARBLE); m.set(4, 0, 16, MARBLE); m.set(4, 1, 17, URN); m.set(2, 1, 13, MC + "water_cauldron[level=3]"); m.set(3, 1, 13, pot()); m.set(2, 0, 17, MARBLE); m.set(2, 1, 17, MC + "potted_fern"); lamp(m, 3, H, 14)
    # ---- east: weaving room, guest room
    doorway(m, w1, 1, 9, "east", wood=CY, frame=None); doorway(m, w1, 1, 15, "east", wood=CY, frame=None)
    m.set(20, 1, 7, MC + "loom[facing=west]"); m.set(20, 1, 8, MC + "loom[facing=west]"); m.set(20, 1, 10, MC + "white_wool"); m.set(20, 2, 10, MC + "blue_wool"); m.set(20, 1, 11, MC + "red_wool"); m.set(19, 1, 11, chest("north")); m.set(18, 1, 11, URN); m.set(18, 1, 7, st(CY, "north")); lamp(m, 19, H, 9)
    bed(m, 20, 1, 13, "lime"); m.set(19, 1, 13, chest("south")); m.set(18, 1, 13, pot()); m.set(20, 1, 17, BOOKS); m.set(20, 2, 17, MC + "potted_red_tulip"); m.set(18, 1, 17, URN); lamp(m, 19, H, 15)
    for z in (9, 15):
        window(m, x0, 3, z, "west", shut=TEAL); window(m, x1, 3, z, "east", shut=TEAL)
    # ---- south: entrance, men's room, library
    for x in (10, 11, 12):
        for y in (1, 2, 3):
            m.set(x, y, s0, None)
        for z in range(19, 24):
            m.set(x, 0, z, MARBLE if x == c else BLUE if z % 2 else MARBLE)
    for x in (9, 13):
        for y in (1, 2, 3):
            m.set(x, y, s0, QUARTZ if y != 2 else MC + "quartz_pillar[axis=y]")
    doorway(m, 9, 1, 21, "east", wood=CY, frame=None); doorway(m, 13, 1, 21, "west", wood=CY, frame=None)
    m.set(10, 1, 19, MC + "chiseled_quartz_block"); m.set(10, 2, 19, STATUE.format("south")); m.set(12, 1, 19, pot()); m.set(10, 1, 23, URN); lamp(m, c, H, 21)
    pebbles(m, 2, 19, 8, 23); m.set(5, 0, 21, MC + "chiseled_quartz_block")
    for x, z, f, col in ((2, 19, "west", "red"), (4, 19, "west", "blue"), (6, 19, "west", "red"), (2, 22, "south", "blue"), (3, 23, "west", "red"), (5, 23, "west", "blue"), (7, 23, "west", "red")):
        if (x, z) != (2, 22):
            bed(m, x, 1, z, col, facing=f)
    bed(m, 2, 1, 21, "blue", facing="south"); m.set(8, 1, 19, URN)
    m.set(5, 1, 21, sl(CY, "top")); m.set(5, 2, 21, pot()); m.set(4, 1, 21, sl(CY, "top")); m.set(4, 2, 21, CANDLE); lamp(m, 5, H, 21); sconce(m, 2, 3, 20, "east"); banner_(m, 5, 3, 19, "red", "south")
    for x in range(14, 21):
        if x != 17:
            m.set(x, 1, 19, BOOKS); m.set(x, 2, 19, BOOKS); m.set(x, 3, 19, BOOKS if x % 2 else None)
    m.set(17, 1, 19, MC + "chiseled_quartz_block"); m.set(17, 2, 19, STATUE.format("south")); m.set(20, 1, 20, BOOKS); m.set(20, 2, 20, BOOKS)
    m.set(17, 1, 22, sl(CY, "top")); m.set(18, 1, 22, sl(CY, "top")); m.set(17, 2, 22, CANDLE); m.set(18, 2, 22, MC + "potted_azure_bluet"); m.set(17, 1, 23, st(CY, "south")); m.set(18, 1, 21, st(CY, "north")); m.set(20, 1, 22, MC + "lectern[facing=west,has_book=false,powered=false]"); m.set(20, 1, 23, MC + "cartography_table"); m.set(14, 1, 23, chest("north")); rug(m, 15, 20, 18, 21, 1, "blue", "white"); lamp(m, 17, H, 21)
    for x in (4, 6, 16, 18):
        window(m, x, 2, z1, "south", box=True)
    window(m, x0, 3, 21, "west"); window(m, x1, 3, 21, "east")
    # ---- porch
    for x in range(8, 15):
        for z in (25, 26):
            m.set(x, 0, z, MARBLE if (x + z) % 2 else VEIN)
            m.set(x, H + 1, z, QUARTZ)
        m.set(x, 0, 27, mix(PAVE, x, 0, 27))
        m.set(x, H + 1, 26, BLUE if (x - 8) % 2 == 0 else QUARTZ); m.set(x, H, 25, None)
    for x in (8, 14):
        m.set(x, H + 1, 25, QUARTZ)
        column(m, x, 26, 1, H)
        for y in range(1, H + 1):
            m.set(x, y, z1, QUARTZ if y in (1, H) else MC + "quartz_pillar[axis=y]")
    for x in (10, 12):
        column(m, x, 26, 1, H)
    porch = {(x, z): min(x - 7, 15 - x) for x in range(7, 16) for z in range(20, 28)}
    for x in range(8, 15):
        for q in range(H + 2, H + 2 + porch[(x, 26)] // 2):
            m.set(x, q, 26, RED if abs(x - c) < 3 else MARBLE)
    slope(m, porch, H + 2, "z", only_free=True, rake=lambda x, z: z == 27)
    m.set(c, H + 2, 27, o.panel("roundel", "south", mat=GOLD))
    acroterion(m, c, 27); acroterion(m, 7, 27); acroterion(m, 15, 27)
    doorway(m, c, 1, z1, wood=MC + "dark_oak", frame=QUARTZ); m.set(c, 3, z1, GOLD)
    for x in (9, 13):
        m.set(x, 1, 25, pot())
    lamp(m, c, H, 25)
    rafters(m, [(x, z1 + 1) for x in range(x0, 8)] , H, "south"); rafters(m, [(x, z1 + 1) for x in range(15, x1 + 1)], H, "south"); rafters(m, [(0, z) for z in range(8, z1 + 1)], H, "west"); rafters(m, [(22, z) for z in range(8, z1 + 1)], H, "east")
    for x in (2, 20):
        cypress(m, x, 26, h=8)
    carpet_bed(m, [(x, 26) for x in (4, 5, 6, 16, 17, 18)] + [(x, 25) for x in (2, 3, 5, 17, 19, 20)])
    weather(m)
    return m, (c, 1, WZ - 1)


def acroterion(m, x, z):
    """Gilded ornament on the edge of a roof, standing on whatever is highest there."""
    y = max((q[1] for q in m.blocks if q[0] == x and q[2] == z and q[1] > 2), default=None)
    if y is None:
        return
    top = m.get(x, y, z)
    if "_slab[type=bottom" in top:
        m.set(x, y, z, top.replace("type=bottom", "type=double"))
    m.set(x, y + 1, z, o.post("up", "pinched", GOLD))


def crepis(m, x0, z0, x1, z1, n, mat="smooth_quartz", fill=QUARTZ):
    """n steps all round; the top one is the rectangle x0..x1, z0..z1. Its upper side is y = n + 1."""
    for i in range(n):
        k = n - 1 - i
        a0, a1, b0, b1 = x0 - k, x1 + k, z0 - k, z1 + k
        for x in range(a0, a1 + 1):
            for z in range(b0, b1 + 1):
                e = x in (a0, a1) or z in (b0, b1)
                if not e:
                    m.set(x, 1 + i, z, fill)
                elif x in (a0, a1) and z in (b0, b1):
                    m.set(x, 1 + i, z, slab(mat))
                else:
                    m.set(x, 1 + i, z, stairs(mat, "east" if x == a0 else "west" if x == a1 else "south" if z == b0 else "north"))


def doric_frieze(m, x0, z0, x1, z1, y, at=None, step=3):
    """One course: blue triglyphs of slit panels, between them painted metopes with golden stars."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                k = (x - x0) if z in (z0, z1) else (z - z0)
                t = k % step == 0
                m.set(x, y, z, BLUE if t else MARBLE if k % 2 else RED)
                for f, on in (("south", z == z1), ("north", z == z0), ("east", x == x1), ("west", x == x0)):
                    dx, dz = STEP[f]
                    if on and 0 <= x + dx < m.sx and 0 <= z + dz < m.sz:
                        put(m, x + dx, y, z + dz, o.panel("vertical_bars" if t else "boss" if (x * 3 + z) % 4 == 0 else "roundel", f, mat=MC + "lapis_block" if t else GOLD if (x * 3 + z) % 4 == 0 else MARBLE))


def coffers(m, x0, z0, x1, z1, y, a=BLUE, beam=MC + "dark_oak_planks"):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            on = (x - x0) % 3 == 0 or (z - z0) % 3 == 0
            put(m, x, y, z, beam if on else GOLD if (x + z) % 2 else a)


def zeus(m, c, y, z):
    """The father of the gods on his throne, after the image of Olympia: so tall that he would lift off the roof if he stood up.
    Body of ivory, mantle of gold, throne of ebony, Nike on his right hand, the sceptre with the eagle in his left, a wreath of olive.
    (c, z) = middle of the throne's back, y = floor; eleven high, looks south."""
    IV, EBON, HAIR = MC + "smooth_quartz", MC + "dark_oak_planks", MC + "raw_gold_block"
    cloth = lambda x, q, w: MC + "gold_block" if (x + (w if q > 4 else 0)) % 2 else OCHRE
    for x in range(c - 3, c + 4):                                        # pedestal, footstool
        for q in range(z, z + 7):
            e = abs(x - c) == 3 or q == z + 6
            m.set(x, y, q, (BLUE if (x + q) % 2 else QUARTZ) if e else QUARTZ)
    for x in range(c - 1, c + 2):
        m.set(x, y + 1, z + 5, EBON)
    for x in range(c - 3, c + 4):                                        # throne: back, seat, arms
        for q in range(1, 9):
            m.set(x, y + q, z, GOLD if abs(x - c) == 3 else RED if q > 3 and (x + q) % 2 else EBON)
        for w in (1, 2, 3):
            for q in (1, 2, 3):
                m.set(x, y + q, z + w, GOLD if abs(x - c) == 3 and q == 3 else EBON if abs(x - c) != 3 or w == 3 or q == 1 else BLUE)
    for x in (c - 3, c + 3):
        for w in (1, 2, 3):
            m.set(x, y + 4, z + w, GOLD if w == 3 else EBON)
        m.set(x, y + 9, z, STATUE.format("south"))
    for x in range(c - 2, c + 3):                                        # lap and shins under the mantle
        for w in (1, 2, 3, 4):
            m.set(x, y + 4, z + w, cloth(x, 4, w))
        if x != c:
            for q in (2, 3):
                m.set(x, y + q, z + 4, cloth(x, q, 4))
            m.set(x, y + 1, z + 4, IV if abs(x - c) == 1 else cloth(x, 1, 4))
    for x in (c - 1, c + 1):
        m.set(x, y + 1, z + 5, EBON); m.set(x, y + 2, z + 5, slab("smooth_quartz"))
    for x in range(c - 2, c + 3):                                        # trunk, the mantle over the left shoulder
        for q in (5, 6, 7):
            if abs(x - c) == 2 and q < 7:
                continue
            for w in (1, 2):
                m.set(x, y + q, z + w, cloth(x, q, w) if x - c >= 8 - q else IV)
    m.set(c - 3, y + 7, z + 1, stairs("smooth_quartz", "east")); m.set(c + 3, y + 7, z + 1, IV)
    for q, w in ((6, 2), (5, 2), (5, 3)):                                # right arm, Nike on the open hand
        m.set(c - 2 if q == 6 else c - 3, y + q, z + w, IV)
    m.set(c - 3, y + 5, z + 4, slab("smooth_quartz", "top")); m.set(c - 3, y + 6, z + 4, STATUE.format("south"))
    m.set(c + 3, y + 7, z + 2, IV); m.set(c + 3, y + 7, z + 3, IV)       # left arm raised to the sceptre
    for q in range(1, 11):
        if q != 7:
            m.set(c + 3, y + q, z + 4, o.post("up", "plain", GOLD))
    m.set(c + 3, y + 7, z + 4, GOLD); m.set(c + 3, y + 10, z + 4, GOLD)
    for x in (c - 1, c, c + 1):                                          # head: hair and beard of gold, the wreath
        for w in (0, 1, 2):
            for q in (8, 9, 10):
                m.set(x, y + q, z + w, IV if q == 9 and w == 2 or q == 9 and x == c else HAIR)
    m.set(c, y + 9, z + 3, o.post("up", "plain", IV))                    # nose; the beard falls on the chest
    for x in (c - 1, c, c + 1):
        m.set(x, y + 8, z + 3, o.panel("vertically_striped", "south", mat=HAIR))
        m.set(x, y + 7, z + 3, o.panel("vertically_striped", "south", mat=HAIR)) if x == c else None
    for x in (c - 1, c + 1):
        m.set(x, y + 9, z + 3, MC + "polished_blackstone_button[face=wall,facing=south,powered=false]")
    for w in (0, 1, 2):
        for x in (c - 2, c + 2):
            put(m, x, y + 10, z + w, OLIVE)
    for x in range(c - 1, c + 2):
        m.set(x, y + 10, z + 2, OLIVE)


def stairs_gold(facing, half="bottom"):
    return MC + f"waxed_cut_copper_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def temple():
    """Temple of Zeus: six by eight columns on three steps, blue and red frieze, sculptures in the gable; inside the god on his throne
    before a dark mirror of polished stone. In front the altar between olive trees."""
    WX, WZ = 25, 36
    m = Model(WX, 28, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    a0, a1, b0, b1 = 4, 20, 4, 25                                        # line of the columns
    m.fill(1, 0, 1, 23, 0, 28, QUARTZ)
    crepis(m, a0 - 1, b0 - 1, a1 + 1, b1 + 1, 3)
    F, T = 3, 11                                                         # floor, architrave
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            m.set(x, F, z, MARBLE if (x + z) % 2 else VEIN)
    xs, zs = (4, 7, 10, 14, 17, 20), range(b0, b1 + 1, 3)
    for x in xs:
        for z in zs:
            if x in (a0, a1) or z in (b0, b1):
                column(m, x, z, F + 1, T - 1)
                for f in ("east", "west") if z in (b0, b1) else ("north", "south"):       # broad capitals
                    dx, dz = STEP[f]
                    if a0 <= x + dx <= a1 and b0 <= z + dz <= b1:
                        put(m, x + dx, T - 1, z + dz, stairs("smooth_quartz", OPP[f], "top"))
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            if x in (a0, a1) or z in (b0, b1):
                m.set(x, T, z, QUARTZ)
    doric_frieze(m, a0, b0, a1, b1, T + 1)
    # ---- the house of the god
    h0, h1, g0, g1, gd = 7, 17, 6, 22, 18                                # side walls, back, front of the porch, door wall
    HI = T + 4                                                           # ceiling over the god: up under the roof
    for y in range(F + 1, T + 1):
        for x in range(h0, h1 + 1):
            for z in range(g0, g1 + 1):
                if x in (h0, h1) or z in (g0, gd):
                    m.set(x, y, z, BLUE if y == F + 1 else RED if y == T else MC + "quartz_bricks" if (y - F) % 3 == 0 else MARBLE)
    for x in (h0, h1):                                                   # ends of the walls
        for y in range(F + 1, T):
            m.set(x, y, g1, QUARTZ if y in (F + 1, T - 1) else MC + "quartz_pillar[axis=y]")
    for x in (10, 14):
        column(m, x, g1, F + 1, T - 1)
    for x in range(h0, h1 + 1):
        m.set(x, T, g1, QUARTZ)
    for x in range(h0, h1 + 1):                                          # the hall goes up into the roof
        for z in range(g0, gd + 1):
            for y in range(T + 1, HI + 1):
                if x in (h0, h1) or z in (g0, gd):
                    m.set(x, y, z, OCHRE if y == HI else MC + "quartz_bricks" if y == T + 1 else MARBLE)
                elif y < HI:
                    m.set(x, y, z, SU + "stick")                         # keeps the coffers of the walk out, see below
    coffers(m, a0 + 1, b0 + 1, a1 - 1, b1 - 1, T + 1)
    coffers(m, h0 + 1, g0 + 1, h1 - 1, gd - 1, HI)
    for q, v in list(m.blocks.items()):
        if v == SU + "stick":
            m.blocks.pop(q)
    for x in range(c - 1, c + 2):                                        # the great door
        for y in range(F + 1, F + 6):
            m.set(x, y, gd, None)
        m.set(x, F, gd, GOLD if x == c else BLACK); m.set(x, F + 6, gd, GOLD if x % 2 else QUARTZ)
    for x in (c - 2, c + 2):
        for y in range(F + 1, F + 7):
            m.set(x, y, gd, GOLD if y % 3 == 0 else QUARTZ)
    for s, x in ((-1, 9), (1, 15)):
        m.set(x, F + 1, gd + 1, MC + "chiseled_quartz_block"); m.set(x, F + 2, gd + 1, STATUE.format("south")); sconce(m, x, F + 5, gd + 1, "south")
    i0, i1, k0, k1 = h0 + 1, h1 - 1, g0 + 1, gd - 1                      # inside
    for x in range(i0, i1 + 1):
        for z in range(k0, k1 + 1):
            e = min(x - i0, i1 - x, z - k0, k1 - z)
            m.set(x, F, z, BLACK if e == 0 else OCHRE if e == 1 and (x + z) % 2 else MARBLE if (x + z) % 2 else VEIN)
        for y in (F + 2, F + 3):
            m.set(x, y, g0, RED)
    for z in range(k0, k1 + 1):
        for x in (h0, h1):
            m.set(x, F + 2, z, RED); m.set(x, F + 3, z, RED); m.set(x, F + 4, z, OCHRE if z % 2 else GOLD)
    zeus(m, c, F + 1, 7)
    for x, y, z in ((c - 3, F + 9, 12), (c + 1, F + 10, 13), (c, F + 6, 13)):          # hidden light on the face of the god
        put(m, x, y, z, MC + "light[level=15,waterlogged=false]")
    for x in range(c - 2, c + 3):                                        # mirror of dark stone in a marble rim
        for z in (15, 16):
            m.set(x, F, z, QUARTZ if abs(x - c) == 2 else MC + "polished_blackstone")
    for x in (i0, i1):
        for i, z in enumerate((11, 13, 16)):
            m.set(x, F + 1, z, [URN, pot(), MC + "chiseled_quartz_block"][i]); m.set(x, F + 2, z, GOLD) if i == 2 else None
            sconce(m, x, F + 5, z, "east" if x == i0 else "west")
    for x in (9, 15):
        m.set(x, F + 1, 14, o.post("up", "turned", BRONZE)); m.set(x, F + 2, 14, campfire()); m.set(x, F + 1, 17, chest("north")) if x == 9 else m.set(x, F + 1, 17, URN)
    for x in (9, 15):
        lamp(m, x, HI - 1, 15, 4)
    lamp(m, c, T, 20, 2)
    for x in (h0, h1):
        for z in (11, 14):
            m.set(x + (1 if x == h1 else -1), F + 4, z, o.panel("roundel", "east" if x == h1 else "west", mat=BRONZE))
    # ---- roof, gables
    for x in range(a0, a1 + 1):
        for z in range(b0, b1 + 1):
            if x in (a0, a1) or z in (b0, b1):
                put(m, x, T + 2, z, QUARTZ)
    B = T + 3
    for x in range(a0 - 1, a1 + 2):
        for z in (b0 - 1, b1 + 1):
            put(m, x, T + 2, z, stairs("quartz", "south" if z < b0 else "north", "top"))
    for z in range(b0, b1 + 1):
        for x in (a0 - 1, a1 + 1):
            put(m, x, T + 2, z, stairs("quartz", "east" if x < a0 else "west", "top"))
    cells = {(x, z): min(x - a0 + 1, a1 + 1 - x) for x in range(a0 - 1, a1 + 2) for z in range(b0 - 1, b1 + 2)}
    for z in (b0, b1):
        for x in range(a0, a1 + 1):
            for q in range(B, B + cells[(x, z)] // 2):
                m.set(x, q, z, BLUE if q < B + cells[(x, z)] // 2 - 1 or cells[(x, z)] % 2 and cells[(x, z)] > 2 else MARBLE)
    slope(m, cells, B, "z", rake=lambda x, z: z in (b0 - 1, b1 + 1))
    for x, h in ((c, 3), (c - 2, 2), (c + 2, 2), (c - 4, 1), (c + 4, 1), (c - 5, 1), (c + 5, 1)):           # figures in the front gable
        for q in range(h):
            put(m, x, B + q, b1 + 1, GOLD if x == c and q == h - 1 else o.panel("vertically_striped" if q < h - 1 else "boss", "south", mat=MARBLE if x != c else GOLD))
    for z in (b0 - 1, b1 + 1):
        for x in (a0 - 1, c, a1 + 1):
            acroterion(m, x, z)
    # ---- before the temple
    ground(m, c - 1, 29, c + 1, WZ - 1, [MARBLE, NS + "polished_travertine", NS + "travertine_tiles"])
    ground(m, 8, 30, 16, 33, [NS + "travertine_tiles", NS + "polished_travertine", NS + "travertine_tiles"])
    for x in range(c - 2, c + 3):
        for z in (31, 32):
            m.set(x, 1, z, slab("smooth_quartz") if abs(x - c) == 2 else QUARTZ if x != c else MC + "chiseled_quartz_block")
    m.set(c, 2, 31, campfire()); m.set(c - 1, 2, 31, URN); m.set(c + 1, 2, 31, pot()); m.set(c - 1, 2, 32, stairs("smooth_quartz", "south")); m.set(c + 1, 2, 32, stairs("smooth_quartz", "south")); m.set(c, 2, 32, campfire())
    for x in (3, 21):
        olive(m, x, 32, h=3)
        for dx, dz in ((-1, -1), (0, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (0, 1), (1, 1)):
            put(m, x + dx, 1, 32 + dz, slab("smooth_quartz"))
    for x in (7, 17):
        m.set(x, 0, 30, QUARTZ); m.set(x, 1, 30, MC + "chiseled_quartz_block"); m.set(x, 2, 30, QUARTZ); m.set(x, 3, 30, STATUE.format("south"))
    flowers(m, [(x, z) for x in list(range(0, 3)) + list(range(5, 8)) + list(range(17, 20)) + list(range(22, 25)) for z in (34, 35)] + [(x, 30) for x in (0, 1, 23, 24)] + [(x, z) for x in (0, 24) for z in range(2, 29, 2)],
            ("lavender", "poppy", "short_grass", "oxeye_daisy", NS + "blue_iris", "short_grass", "allium"))
    weather(m)
    return m, (c, 1, WZ - 1)


def anvil(m, x, z, f="east"):
    m.set(x, 1, z, MC + f"anvil[facing={f}]")


def smithy3():
    """The smith's yard: an open hall with the great forge and its chimney, shields on the wall; in the court a shaft furnace from which
    the bronze runs glowing into the casting pit, a crane over it; beside it the shop with the smith's rooms above."""
    WX, WZ = 19, 18
    m = Model(WX, 24, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    SOOT = [MC + "tuff", MC + "cobblestone", NS + "cobbled_travertine", MC + "tuff", MC + "andesite"]
    a0, a1, b0, b1 = 1, 11, 1, 8                                         # hall
    ground(m, a0, b0, a1, b1, [MC + "tuff", MC + "cobblestone", MC + "andesite", MC + "cobblestone", NS + "cobbled_travertine"])
    for y in range(1, 5):
        for x in range(a0, a1 + 1):
            m.set(x, y, b0, mix(SOOT if 3 <= x <= 9 else RUBBLE, x, y, b0))
        for z in range(b0, b1 + 1):
            m.set(a0, y, z, mix(RUBBLE, a0, y, z))
    for x in (a0, 6):
        for y in (1, 2, 3):
            m.set(x, y, b1, QUOIN)
    for x in range(a0, a1 + 1):
        m.set(x, 4, b1, BEAM % "x")
    roof_ = {(x, z): min(z - b0 + 1, b1 + 1 - z) for x in range(a0 - 1, a1 + 1) for z in range(b0 - 1, b1 + 2)}
    gable_ends(m, roof_, 5, [(a0, z) for z in range(b0, b1 + 1)], fill=NS + "travertine_bricks")
    slope(m, roof_, 5, "x")
    for x in (3, 6, 9):                                                  # tie beams
        for z in range(b0 + 1, b1):
            put(m, x, 5, z, BEAM % "z")
    rafters(m, [(x, 9) for x in range(a0, a1)], 4, "south")
    # the forge: hearth of brick, glowing coals, hood and chimney
    BR = MC + "bricks"
    for x in range(4, 8):
        for z in (2, 3):
            m.set(x, 0, z, BR); m.set(x, 1, z, BR); m.set(x, 2, z, None)
    for x in (4, 7):
        for z in (2, 3):
            m.set(x, 2, z, wall(MC + "brick") if z == 3 else BR); m.set(x, 3, z, wall(MC + "brick") if z == 3 else BR)
    for x in (5, 6):
        m.set(x, 1, 2, MC + "magma_block"); m.set(x, 2, 2, campfire()); m.set(x, 1, 3, MC + f"blast_furnace[facing=south,lit=true]") if x == 5 else m.set(x, 1, 3, MC + "coal_block")
    for x in range(4, 8):
        m.set(x, 4, 3, st(MC + "brick", "north")); m.set(x, 4, 2, BR if x in (4, 7) else None); m.set(x, 5, 2, BR)
    for y in range(5, 11):
        for x in (5, 6):
            m.set(x, y, 2, BR if y < 10 else wall(MC + "brick"))
    m.set(5, 10, 2, BR); m.set(6, 10, 2, BR); m.set(5, 11, 2, campfire()); m.set(6, 11, 2, campfire())
    for x, f in ((4, "east"), (7, "west")):
        m.set(x, 9, 2, st(MC + "brick", f, "top"))
    m.set(3, 1, 3, SU + "bellows[facing=east,power=0]"); m.set(3, 1, 2, MC + "coal_block"); m.set(2, 1, 2, MC + "coal_block"); m.set(2, 2, 2, sl(MC + "blackstone")); m.set(8, 1, 2, MC + "water_cauldron[level=3]"); m.set(9, 1, 2, BRONZE_BLOCK); m.set(9, 2, 2, sl(MC + "waxed_cut_copper")); m.set(10, 1, 2, MC + "raw_iron_block"); m.set(10, 1, 3, MC + "raw_copper_block")
    anvil(m, 5, 5); anvil(m, 8, 5, "south"); m.set(3, 1, 6, MC + "smithing_table"); m.set(2, 1, 6, MC + "grindstone[face=floor,facing=east]"); m.set(2, 1, 5, barrel()); m.set(10, 1, 6, MC + "stonecutter[facing=west]"); m.set(10, 1, 7, barrel("west"))
    for i, z in enumerate((3, 4, 5, 6)):                                 # finished shields along the west wall, tools on boards
        m.set(2, 3, z, o.panel("roundel", "east", mat=[BRONZE, GOLD, BRONZE, MC + "waxed_exposed_cut_copper"][i]))
    for x in (8, 9, 10):
        shelf(m, x, 3, 2, "south")
    lamp(m, 3, 4, 5); lamp(m, 9, 4, 5)
    # ---- shop, above it the smith's rooms
    h0, h1, k0, k1, U, E = 11, 17, 1, 10, 4, 8
    ground(m, h0, k0, h1, k1, PAVE)
    plaster(m, h0, k0, h1, k1, 1, U - 1); m.fill(h0 + 1, U, k0 + 1, h1 - 1, U, k1 - 1, CY + "_planks")
    plaster(m, h0, k0, h1, k1, U, E - 1, foot=0, band=OCHRE)
    for x in range(h0, h1 + 1):
        for z in (k0, k1):
            m.set(x, U, z, BEAM % "x")
    for z in range(k0 + 1, k1):
        for x in (h0, h1):
            m.set(x, U, z, BEAM % "z")
    big = {(x, z): min(x - h0 + 1, h1 + 1 - x) for x in range(h0 - 1, h1 + 2) for z in range(k0 - 1, k1 + 2)}
    gable_ends(m, big, E, [(x, z) for z in (k0, k1) for x in range(h0, h1 + 1)])
    slope(m, big, E, "z")
    m.set((h0 + h1) // 2, E, k1 + 1, o.panel("roundel", "south", mat=BRONZE))
    rafters(m, [(h1 + 1, z) for z in range(k0, k1 + 1)], E - 1, "east"); rafters(m, [(h0 - 1, z) for z in range(k0, k1 + 1)], E - 1, "west")
    doorway(m, 13, 1, k1)                                                # door and counter to the street, passage to the forge
    for x in (15, 16):
        m.set(x, 1, k1, sl(CY, "top")); m.set(x, 2, k1, None); m.set(x, 3, k1, BEAM % "x")
    m.set(15, 2, k1, SU + "goblet"); m.set(16, 2, k1, URN)
    for x in range(14, 18):
        put(m, x, 3, k1 + 1, SU + f"awning_{'red' if x % 2 else 'white'}[bottom=true,facing=south,slanted=true]")
    doorway(m, h0, 1, 7, "west", wood=CY, frame=None)
    window(m, h1, 2, 4, "east"); window(m, h1, U + 2, 3, "east", box=True); window(m, h1, U + 2, 7, "east", box=True)
    for x in (13, 15):
        window(m, x, U + 2, k1, "south", box=True)
    window(m, 14, U + 2, k0, "north"); window(m, h0, U + 3, 9, "west", shut=None)
    for i in range(4):                                                   # stairs along the east wall
        m.set(16, 1 + i, 7 - i, st(CY, "north")); m.set(16, i, 7 - i, st(CY, "south", "top")) if i else None
        for q in range(2 + i, 6 + i):
            if q <= U + 2 and (q != 1 + i):
                m.set(16, q, 7 - i, None)
    m.set(16, U, 7, None); m.set(16, U, 8, CY + "_planks")
    for z in (4, 5, 6, 7):
        m.set(15, U + 1, z, fence(TEAL).replace("north=false,south=false", "north=true,south=true"))
    for x in range(12, 16):                                              # weapons, armour, chest of the shop
        m.set(x, 1, 2, [chest("south"), barrel(), MC + "fletching_table", chest("south")][x - 12]); shelf(m, x, 3, 2, "south") if x % 2 else m.set(x, 3, 2, o.panel("roundel", "south", mat=[BRONZE, GOLD][x % 4 // 2]))
    m.set(12, 1, 4, MC + "chiseled_quartz_block"); m.set(12, 2, 4, STATUE.format("east")); m.set(12, 1, 9, pot()); m.set(16, 1, 9, barrel()); rug(m, 13, 4, 14, 6, 1, "red", "red"); lamp(m, 14, U - 1, 5); m.set(16, 1, 2, SACK)
    bed(m, 12, U + 1, 2, "red"); bed(m, 13, U + 1, 2, "white"); m.set(14, U + 1, 2, chest("south")); m.set(16, U + 1, 2, URN)
    table(m, 13, 7, U + 1, seats="ns", top=(CANDLE,)); m.set(16, U + 1, 9, BOOKS); m.set(16, U + 2, 9, MC + "potted_allium"); m.set(12, U + 1, 9, barrel()); m.set(12, U + 1, 8, MC + "smoker[facing=east,lit=false]"); m.set(12, U + 1, 5, pot()); altar(m, 14, 9, U + 1); lamp(m, 13, E - 1, 5)
    for x in range(h0 + 1, h1):
        for z in range(k0 + 1, k1):
            put(m, x, E, z, sl(CY, "top"))
    # ---- court: shaft furnace, channel, casting pit under the crane
    ground(m, 1, 9, 10, 16, [MC + "coarse_dirt", MC + "gravel", MC + "cobblestone", MC + "tuff", MC + "gravel"]); ground(m, 8, 9, 10, 17, COURT); ground(m, 11, 11, 17, 13, COURT)
    MUD = [MC + "packed_mud", MC + "mud_bricks", MC + "packed_mud", MC + "bricks"]
    for x in (2, 3, 4):
        for z in (11, 12, 13):
            for y in range(1, 6):
                edge = x != 3 and z != 12
                if y < 3 or not edge and y < 5 or (x, z) == (3, 12):
                    m.set(x, y, z, mix(MUD, x, y, z))
            if x != 3 and z != 12:
                m.set(x, 3, z, st(MC + "mud_brick", "north" if z == 13 else "south", shape=("outer_right" if x == 2 else "outer_left") if z == 13 else ("outer_left" if x == 2 else "outer_right")))
    m.set(3, 5, 12, campfire()); m.set(3, 1, 13, MC + "blast_furnace[facing=south,lit=true]"); m.set(4, 1, 12, MC + "magma_block")
    for x in (5, 6):                                                     # the bronze runs
        m.set(x, 0, 12, MC + "magma_block")
        for z in (11, 13):
            m.set(x, 1, z, sl(MC + "mud_brick"))
    m.set(7, 0, 12, MC + "magma_block"); m.set(7, 1, 11, sl(MC + "mud_brick")); m.set(7, 1, 13, sl(MC + "mud_brick")); m.set(7, 1, 12, MC + "lava_cauldron")
    for z in (10, 14):
        for y in (1, 2, 3):
            m.set(7, y, z, NS + "stripped_cypress_log[axis=y]")
        m.set(7, 4, z, BEAM % "z")
    for z in (11, 12, 13):
        m.set(7, 4, z, BEAM % "z")
    m.set(7, 3, 12, MC + "chain[axis=y,waterlogged=false]")
    m.set(2, 1, 15, MC + "raw_copper_block"); m.set(3, 1, 15, MC + "raw_copper_block"); m.set(2, 2, 15, MC + "raw_iron_block"); m.set(4, 1, 15, SACK); m.set(5, 1, 15, barrel())
    for x in (2, 3, 4):                                                  # charcoal and wood against the back of the furnace
        m.set(x, 1, 9, None); 
    m.set(2, 1, 10, log("oak", "z")); m.set(3, 1, 10, log("oak", "z")); m.set(2, 2, 10, log("oak", "z")); m.set(3, 2, 10, sl(MC + "spruce")); m.set(4, 1, 10, MC + "coal_block")
    yard_wall(m, [(1, 9, 1, 16), (1, 16, 6, 16)], h=1)
    # before the shop: bench, trough, flowers
    m.set(12, 1, 11, st(CY, "north")); m.set(11, 1, 11, st(CY, "north")); m.set(17, 1, 12, MC + "water_cauldron[level=3]"); m.set(17, 1, 11, pot())
    flowers(m, [(x, z) for x in (12, 13, 16, 17) for z in (15, 16)] + [(17, 14), (11, 16)])
    weather(m)
    return m, (c, 1, WZ - 1)


def loaves(m, cells, y):
    """Loaves of bread, fresh from the oven."""
    for i, (x, z) in enumerate(cells):
        put(m, x, y, z, MC + f"{('oak', 'jungle', 'acacia')[i % 3]}_button[face=floor,facing={('north', 'east')[i % 2]},powered=false]")


def bakery3():
    """Bakery: two great domed ovens in a vaulted hall, kneading troughs, sacks up to the ceiling; at the street the shop under a
    striped awning, on its flat roof a terrace with vines; in the court the mill that the donkey turns."""
    W_, D_ = 17, 18
    m = Model(W_, 22, D_)
    c = W_ // 2
    m.fill(0, 0, 0, W_ - 1, 0, D_ - 1, GRASS)
    x0, x1, z0, z1, U, E = 1, 15, 1, 7, 4, 8
    # ---- main house, two storeys, hipped roof
    ground(m, x0, z0, x1, z1, PAVE)
    plaster(m, x0, z0, x1, z1, 1, U - 1)
    m.fill(x0 + 1, U, z0 + 1, x1 - 1, U, z1 - 1, CY + "_planks")
    plaster(m, x0, z0, x1, z1, U, E - 1, foot=0, band=BLUE)
    for x in range(x0, x1 + 1):
        m.set(x, U, z0, BEAM % "x"); m.set(x, U, z1, BEAM % "x")
    for z in range(z0 + 1, z1):
        m.set(x0, U, z, BEAM % "z"); m.set(x1, U, z, BEAM % "z")
    cells = {(x, z): min(x - x0 + 1, x1 + 1 - x, z - z0 + 1, z1 + 1 - z) for x in range(x0 - 1, x1 + 2) for z in range(z0 - 1, z1 + 2)}
    o.tiles(m, cells, E, flush=True)
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            put(m, x, E, z, sl(CY, "top"))
    rafters(m, [(x, 0) for x in range(x0, x1 + 1)], E - 1, "north"); rafters(m, [(x, z1 + 1) for x in range(x0, x1 + 1)], E - 1, "south")
    rafters(m, [(0, z) for z in range(z0, z1 + 1)], E - 1, "west"); rafters(m, [(x1 + 1, z) for z in range(z0, z1 + 1)], E - 1, "east")
    # ---- shop in front, its roof a terrace
    s0, s1, t1 = 1, 7, 13
    ground(m, s0, z1, s1, t1, PAVE)
    plaster(m, s0, z1, s1, t1, 1, U - 1)
    for x in range(s0, s1 + 1):
        for z in range(z1 + 1, t1 + 1):
            edge = x in (s0, s1) or z == t1
            m.set(x, U, z, (NS + "polished_travertine") if edge else NS + "travertine_tiles")
            if edge:
                m.set(x, U + 1, z, mix(CHALK, x, U + 1, z)); m.set(x, U + 2, z, sl(NS + "travertine_brick"))
        m.set(x, U, z1, BEAM % "x") if x not in (s0,) else None
    for x in (s0, s1):                                                   # vine arbour on the terrace
        for z in (9, t1):
            m.set(x, U + 2, z, fence(CY)); m.set(x, U + 3, z, fence(CY))
    for x in range(s0, s1 + 1):
        for z in range(9, t1 + 1):
            if z in (9, 11, t1):
                m.set(x, U + 4, z, BEAM % "x")
            elif x % 2:
                m.set(x, U + 4, z, tr(CY, "north", "bottom"))
            if mix([0, 1, 1, 1], x, U + 5, z):
                put(m, x, U + 5, z, OAK)
    vine(m, [(s0 - 1, t1), (s0 - 1, 12), (s1 + 1, t1)], U + 4, 4); vine(m, [(s0 - 1, t1), (s1 + 1, t1)], U + 3, 4); vine(m, [(s0 - 1, t1)], U + 2, 4)
    m.set(3, U + 1, 11, sl(CY, "top")); m.set(4, U + 1, 11, sl(CY, "top")); m.set(3, U + 2, 11, URN); m.set(4, U + 2, 11, CANDLE)
    for x in (3, 4):
        m.set(x, U + 1, 12, st(CY, "south")); m.set(x, U + 1, 10, st(CY, "north"))
    m.set(6, U + 1, 12, pot()); m.set(2, U + 1, 9, MC + "potted_blue_orchid"); lamp(m, 4, U + 3, 11)
    # counter to the street, door beside it
    for x in range(4, 7):
        m.set(x, 1, t1, sl(CY, "top")); m.set(x, 2, t1, None); m.set(x, 3, t1, BEAM % "x")
    loaves(m, [(4, t1), (5, t1), (6, t1)], 2)
    for x in range(2, 8):
        put(m, x, 3, t1 + 1, SU + f"awning_{'blue' if x % 2 else 'white'}[bottom=true,facing=south,slanted=true]")
    doorway(m, 2, 1, t1, frame=None); m.set(2, 3, t1, BEAM % "x")
    m.set(1, 1, t1, QUOIN); m.set(1, 2, t1, QUOIN); m.set(1, 3, t1, QUOIN); m.set(7, 1, t1, QUOIN); m.set(7, 2, t1, QUOIN); m.set(7, 3, t1, QUOIN); m.set(3, 1, t1, QUOIN); m.set(3, 2, t1, QUOIN); m.set(3, 3, t1, BEAM % "x")
    for x in (3, 4, 5):                                                  # shop is open to the bakehouse
        for y in (1, 2, 3):
            m.set(x, y, z1, None)
    window(m, s0, 2, 10, "west", box=True); window(m, s1, 2, 10, "east", box=True)
    for i, z in enumerate((8, 9, 10, 11, 12)):                           # shelves with bread along both walls
        m.set(6, 1, z, [barrel(), sl(CY, "top"), sl(CY, "top"), barrel(), None][i]) if i < 4 else None
    loaves(m, [(6, 9), (6, 10)], 2); m.set(6, 2, 8, SACK); m.set(2, 1, 8, barrel()); m.set(2, 1, 9, barrel("east")); m.set(2, 2, 8, URN); shelf(m, 2, 3, 9, "east"); shelf(m, 6, 3, 9, "west"); m.set(5, 1, 12, None)
    rug(m, 3, 9, 4, 11, 1, "blue", "white"); lamp(m, 4, U - 1, 10)
    # ---- bakehouse: two ovens in the back wall
    BR = MC + "bricks"
    for a in (3, 8):
        for x in range(a, a + 4):
            mouth = x in (a + 1, a + 2)
            for z in (2, 3):
                m.set(x, 0, z, BR); m.set(x, 1, z, QUOIN)
                m.set(x, 2, z, mix(CHALK, x, 2, z)); m.set(x, 3, z, mix(CHALK, x, 3, z))
            m.set(x, 0, 4, BR)
            if mouth:                                                    # wood below, the fire behind an arch of brick
                m.set(x, 1, 3, log("oak", "z")); m.set(x, 2, 3, None); m.set(x, 2, 2, campfire()); m.set(x, 1, 2, BR)
                m.set(x, 3, 3, st(MC + "brick", "west" if x == a + 1 else "east", "top")); m.set(x, 3, 2, None)
            else:
                m.set(x, 3, 3, st(NS + "white_chalk", "east" if x == a else "west")); m.set(x, 3, 2, st(NS + "white_chalk", "east" if x == a else "west"))
        for y in range(3, 11):                                           # chimney in the back wall
            for x in (a + 1, a + 2):
                m.set(x, y, 1, BR)
        for x in (a + 1, a + 2):
            m.set(x, 11, 1, campfire())
    m.set(7, 1, 2, log("oak", "z")); m.set(7, 1, 3, log("oak", "z")); m.set(7, 2, 2, log("oak", "z")); m.set(7, 2, 3, sl(MC + "spruce")); m.set(2, 1, 2, SACK); m.set(2, 1, 3, SACK); m.set(2, 2, 2, SACK)
    for x in (7, 8, 9, 10):                                              # kneading table
        m.set(x, 1, 6, sl(CY, "top"))
    loaves(m, [(7, 6), (8, 6), (9, 6), (10, 6)], 2); m.set(2, 1, 6, MC + "water_cauldron[level=3]"); m.set(2, 1, 5, barrel())
    lamp(m, 2, U - 1, 4); lamp(m, 7, U - 1, 5); lamp(m, 12, U - 1, 5)
    for i in range(4):                                                   # stairs at the east wall
        m.set(14, 1 + i, 6 - i, st(CY, "north"))
        if i:
            m.set(14, i, 6 - i, st(CY, "south", "top"))
    for z in (3, 4, 5, 6):
        for y in range(U + (z == 3), U + 4):
            m.set(14, y, z, None)
        m.set(13, U + 1, z, fence(TEAL).replace("north=false,south=false", "north=true,south=true"))
    m.set(12, 1, 2, barrel()); m.set(13, 1, 2, SACK); m.set(13, 2, 2, SACK); m.set(12, 2, 2, SACK)
    doorway(m, 12, 1, z1); window(m, x1, 2, 4, "east", shut=CY); window(m, x0, 2, 4, "west", shut=CY); window(m, 9, 2, z1, "south", shut=None)
    # ---- upstairs
    partition(m, [(7, z) for z in range(2, 7)], U + 1, E - 1); doorway(m, 7, U + 1, 5, "east", wood=CY, frame=None, step=False)
    bed(m, 2, U + 1, 2, "red"); bed(m, 3, U + 1, 2, "white"); bed(m, 6, U + 1, 2, "yellow"); m.set(4, U + 1, 2, chest("south")); m.set(5, U + 1, 2, BOOKS); m.set(5, U + 2, 2, MC + "potted_oxeye_daisy"); rug(m, 3, 4, 5, 5, U + 1, "red", "white"); lamp(m, 4, E - 1, 4)
    doorway(m, 4, U + 1, z1, frame=None, step=False)
    table(m, 9, 4, U + 1, long=2, top=(URN, CANDLE)); m.set(8, U + 1, 2, MC + "loom[facing=south]"); m.set(10, U + 1, 2, barrel()); m.set(11, U + 1, 2, chest("south")); altar(m, 8, 6, U + 1); m.set(12, U + 1, 6, URN); lamp(m, 11, E - 1, 4)
    for x in (10, 12):
        window(m, x, U + 2, z1, "south", box=True)
    window(m, x0, U + 2, 4, "west", box=True); window(m, x1, U + 2, 4, "east", box=True)
    # ---- court with the donkey mill
    ground(m, 8, 8, 15, 15, COURT); ground(m, 1, 14, 15, D_ - 1, COURT); ground(m, s0, t1 + 1, s1, t1 + 2, PAVE)
    mx, mz = 12, 11
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            q = abs(dx) + abs(dz)
            if max(abs(dx), abs(dz)) == 2 and q < 4 or q == 2 and abs(dx) == 1:
                m.set(mx + dx, 0, mz + dz, mix([MC + "packed_mud", MC + "coarse_dirt"], mx + dx, 0, mz + dz))
            elif q < 2:
                m.set(mx + dx, 0, mz + dz, MC + "polished_andesite")
    m.set(mx, 1, mz, MC + "polished_andesite"); m.set(mx, 2, mz, wall(MC + "polished_blackstone")); m.set(mx, 3, mz, MC + "smooth_basalt"); m.set(mx, 4, mz, sl(MC + "polished_blackstone"))
    for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(mx + dx, 1, mz + dz, st(MC + "polished_andesite", f))
    for dx in (1, 2):
        m.set(mx + dx, 3, mz, SU + "stick[axis_x=true,axis_y=false,axis_z=false,waterlogged=false]"); m.set(mx - dx, 3, mz, SU + "stick[axis_x=true,axis_y=false,axis_z=false,waterlogged=false]")
    m.set(15, 1, 9, MC + "hay_block[axis=y]"); m.set(15, 1, 8, MC + "hay_block[axis=x]"); m.set(15, 2, 8, MC + "hay_block[axis=x]"); m.set(14, 1, 8, SU + "fodder[layers=5]"); m.set(8, 1, 8, SACK); m.set(8, 1, 9, SACK); m.set(8, 2, 8, SACK); m.set(9, 1, 8, barrel())
    for z in (14,):
        m.set(15, 1, z, log("oak", "x")); m.set(14, 1, z, log("oak", "x")); m.set(15, 2, z, log("oak", "x")); m.set(14, 2, z, sl(MC + "spruce"))
    yard_wall(m, [(16, 8, 16, 16), (13, 16, 16, 16)], h=1)
    for x in (9, 13):                                                    # way in between two piers with lamps
        for y in (1, 2):
            m.set(x, y, 16, QUOIN if y == 2 else mix(RUBBLE, x, y, 16))
        m.set(x, 3, 16, d.lantern(False))
    m.set(8, 1, 14, pot()); m.set(8, 1, 13, URN)
    weather(m)
    return m, (c, 1, D_ - 1)


def shelves(m, cells, y0, y1, every=0):
    """Book cases, here and there a gap with a scroll jar or a bust."""
    for i, (x, z) in enumerate(cells):
        for y in range(y0, y1 + 1):
            if every and i % every == every - 1 and y > y0:
                if y == y0 + 1:
                    m.set(x, y, z, [URN, MC + "potted_azure_bluet", pot()][(i // every) % 3])
            else:
                m.set(x, y, z, BOOKS)


def library3():
    """Library after Pergamon: a porch of six columns with a painted gable, a great hall lit from a raised roof; book cases on two
    storeys round a gallery, Athena in her niche, reading tables under hanging lamps; at the side a bench for the philosophers."""
    WX, WZ = 23, 29
    m = Model(WX, 28, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    x0, x1, z0, z1, F = 2, 20, 2, 20, 2                                  # hall, floor on two steps
    U, E = 7, 12                                                         # gallery, eaves
    m.fill(1, 0, 1, 21, 0, 26, QUARTZ)
    for i, (a0, a1, b0, b1) in enumerate(((x0 - 1, x1 + 1, z0 - 1, 26), (x0, x1, z0, 25))):
        for x in range(a0, a1 + 1):
            for z in range(b0, b1 + 1):
                e = x in (a0, a1) or z in (b0, b1)
                co = x in (a0, a1) and z in (b0, b1)
                step = i == 0 or z == b1
                m.set(x, 1 + i, z, QUARTZ if not e or not step else slab("smooth_quartz") if co else stairs("smooth_quartz", "east" if x == a0 else "west" if x == a1 else "south" if z == b0 else "north"))
    for x in range(x0, x1 + 1):
        for z in range(z0, 25):
            m.set(x, F, z, MARBLE if (x + z) % 2 else VEIN)
    # ---- walls: marble foot, plaster in fields between pilasters, blue band, frieze
    def face(x, y, z):
        k = (x - x0) if z in (z0, z1) else (z - z0)
        if k % 6 == 0:
            return QUARTZ if y in (F + 1, U - 1, U, E - 1) else MC + "quartz_pillar[axis=y]"
        return MARBLE if y == F + 1 else BLUE if y == U else RED if y == E - 1 else mix(CHALK, x, y, z)
    for y in range(F + 1, E):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, face(x, y, z))
    for k in (3, 9, 15):                                                 # tall windows above, small ones below
        for x, z, f in ((x0, z0 + k, "west"), (x1, z0 + k, "east"), (x0 + k, z0, "north")):
            for y in (U + 2, U + 3):
                m.set(x, y, z, PANE)
            dx, dz = STEP[f]
            m.set(x, U + 4, z, QUARTZ); put(m, x + dx, U + 1, z + dz, o.panel("full", f, "top", False)); put(m, x + dx, U + 4, z + dz, o.panel("full", f, "bottom", False))
    # ---- gallery on columns, three deep, open in the middle
    g0, g1, r0, r1 = x0 + 4, x1 - 4, z0 + 4, z1 - 4
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            k = max(g0 - x, x - g1, r0 - z, z - r1)                      # 0 = edge of the opening
            if k >= 0:
                m.set(x, U, z, QUARTZ if k == 0 else CY + "_planks" if (x + z) % 5 else MC + "dark_oak_planks")
                if k > 0:
                    m.set(x, E, z, MC + "dark_oak_planks")
            if k == 0:
                m.set(x, U - 1, z, BLUE if (x + z) % 2 else QUARTZ)
                put(m, x, U + 1, z, o.post("up", "turned", MARBLE)); m.set(x, E, z, QUARTZ); m.set(x, E - 1, z, QUARTZ)
    for x, z in [(x, z) for x in (g0, g0 + 3, g1 - 3, g1) for z in (r0, r1)] + [(g0, 11), (g1, 11)]:      # the middle stays open: one sees Athena from the door
        column(m, x, z, F + 1, U - 2); column(m, x, z, U + 1, E - 2)
    # ---- roof: low hips, over the opening a lantern with windows
    L = E + 5
    cells = {}
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if g0 <= x <= g1 and r0 <= z <= r1:
                continue
            cells[(x, z)] = min(x - x0 + 1, x1 + 1 - x, z - z0 + 1, z1 + 1 - z)
    o.tiles(m, cells, E + 0, ghosts={(x, z): 9 for x in range(g0, g1 + 1) for z in range(r0, r1 + 1)}, flush=True, only_free=False)
    for x in range(g0, g1 + 1):
        for z in range(r0, r1 + 1):
            if x in (g0, g1) or z in (r0, r1):
                for y in range(E + 1, L + 1):
                    co = x in (g0, g1) and z in (r0, r1) or (x - g0) % 5 == 0 and z in (r0, r1) or (z - r0) % 5 == 0 and x in (g0, g1)
                    m.set(x, y, z, QUARTZ if co or y == L else PANE if y in (L - 1, L - 2) else mix(CHALK, x, y, z))
    top = {(x, z): min(x - g0 + 1, g1 + 1 - x, z - r0 + 1, r1 + 1 - z) for x in range(g0 - 1, g1 + 2) for z in range(r0 - 1, r1 + 2)}
    o.tiles(m, top, L + 1, flush=True)
    coffers(m, g0 + 1, r0 + 1, g1 - 1, r1 - 1, L + 1)
    # ---- porch
    p0, p1 = 5, 17
    for x in range(p0, p1 + 1):
        for z in range(z1 + 1, 25):
            m.set(x, E - 2, z, QUARTZ if x in (p0, p1) or z == 24 else BLUE if (x + z) % 3 else MC + "dark_oak_planks")
    P = E - 2
    for x in (p0, 8, 10, 12, 14, p1):
        column(m, x, 24, F + 1, P - 1)
    for x in (p0, p1):
        for y in range(F + 1, P):
            m.set(x, y, z1, QUARTZ if y in (F + 1, P - 1) else MC + "quartz_pillar[axis=y]")
    doric_frieze(m, p0, z1 + 1, p1, 24, P + 1)
    pc = {(x, z): min(x - p0 + 1, p1 + 1 - x) for x in range(p0 - 1, p1 + 2) for z in range(z1 - 3, 26)}
    for x in range(p0, p1 + 1):
        for q in range(P + 2, P + 2 + pc[(x, 24)] // 2):
            m.set(x, q, 24, BLUE if abs(x - c) < 4 else MARBLE)
    for (x, z), dd in list(pc.items()):                                  # runs back into the big roof
        if z <= z1 + 1 and (x, z) in cells and E + cells[(x, z)] // 2 > P + 2 + dd // 2:
            pc.pop((x, z))
    slope(m, pc, P + 2, "z", rake=lambda x, z: z == 25)
    for x, t in ((c, "boss"), (c - 2, "roundel"), (c + 2, "roundel")):
        put(m, x, P + 2, 25, o.panel(t, "south", mat=GOLD if x == c else MARBLE))
    for x in (p0 - 1, c, p1 + 1):
        acroterion(m, x, 25)
    for x in range(c - 1, c + 2):                                        # the door: bronze, tall
        for y in range(F + 1, F + 5):
            m.set(x, y, z1, None)
        m.set(x, F + 5, z1, GOLD if x == c else QUARTZ)
    for x in (c - 2, c + 2):
        for y in range(F + 1, F + 6):
            m.set(x, y, z1, GOLD if y % 3 == 0 else QUARTZ)
    for x in (7, 15):
        m.set(x, F + 1, z1 + 1, MC + "chiseled_quartz_block"); m.set(x, F + 2, z1 + 1, STATUE.format("south")); sconce(m, x + (1 if x < c else -1), F + 4, z1 + 1, "south")
    for x in range(6, 17):
        if m.get(x, F + 1, z1) != AIR and abs(x - c) > 3:
            for y in (F + 3, F + 4, F + 5):
                m.set(x, y, z1, OCHRE if y == F + 5 else RED)
    lamp(m, c, P - 1, z1 + 2, 1)
    # ---- inside, below: cases along the walls, Athena in the north, tables in the light
    y = F + 1
    shelves(m, [(x, z0 + 1) for x in list(range(x0 + 1, c - 2)) + list(range(c + 3, x1))], y, y + 2, 4)
    shelves(m, [(x0 + 1, z) for z in range(z0 + 2, z1 - 4)], y, y + 2, 5); shelves(m, [(x1 - 1, z) for z in range(z0 + 2, z1)], y, y + 2, 5)
    for z in (7, 15):                                                    # cases standing in the room, below the gallery
        for x in (4, 18):
            m.set(x, y, z, BOOKS); m.set(x, y + 1, z, BOOKS); m.set(x, y + 2, z, [URN, MC + "potted_allium"][x > c])
    for x in range(c - 2, c + 3):                                        # niche of the goddess
        for q in range(y, U):
            m.set(x, q, z0 + 1, BLUE if abs(x - c) < 2 else QUARTZ)
        m.set(x, U, z0, GOLD if abs(x - c) < 2 else QUARTZ)
    for x in (c - 1, c, c + 1):
        for z in (z0 + 2, z0 + 3):
            m.set(x, y, z, MC + "chiseled_quartz_block" if (x, z) == (c, z0 + 2) else slab("smooth_quartz") if z == z0 + 3 or x != c else QUARTZ)
    athena_small(m, c, y + 1, z0 + 2)
    for x in (c - 2, c + 2):
        m.set(x, y, z0 + 2, o.post("up", "turned", BRONZE)); m.set(x, y + 1, z0 + 2, campfire())
    for x in range(g0 + 1, g1):                                          # mosaic in the light: the sun with its rays
        for z in range(r0 + 1, r1):
            q = math.hypot(x - c, z - 11)
            a = math.atan2(z - 11, x - c) * 6 / math.pi
            m.set(x, F, z, GOLD if q < 1.2 else (OCHRE if abs(a - round(a)) < 0.3 else MARBLE) if q < 3.4 else BLUE if q < 4.4 else BLACK)
    for x in (c - 3, c + 3):                                             # reading tables
        for z in (10, 11, 12):
            m.set(x, y, z, sl(MC + "dark_oak", "top")); put(m, x, y + 1, z, [CANDLE, SU + "book_pile[books=3,waterlogged=false]", MC + "potted_fern"][z - 10])
            m.set(x + (1 if x < c else -1), y, z, st(MC + "dark_oak", "east" if x < c else "west"))
    m.set(c, y, 14, MC + "lectern[facing=south,has_book=false,powered=false]"); m.set(c - 1, y, 14, None)
    m.set(x0 + 1, y, z1 - 1, MC + "cartography_table"); m.set(x1 - 1, y, z1 - 1, URN)
    for x, z in ((4, 5), (18, 5), (4, 11), (18, 11), (6, 18), (16, 18)):
        lamp(m, x, U - 1, z)
    for x, z in ((c - 2, 11), (c + 2, 11)):
        lamp(m, x, L, z, 9)
    # stairs to the gallery along the west wall, from the entrance northwards
    for i in range(5):
        z = z1 - 2 - i
        for x in (x0 + 1, x0 + 2):
            m.set(x, y + i, z, st(MC + "dark_oak", "north"))
            for q in range(y, y + i):
                m.set(x, q, z, MC + "dark_oak_planks" if q == y + i - 1 or z == z1 - 2 - 4 else MC + "dark_oak_planks")
            for q in range(y + i + 1, U + 4):
                m.set(x, q, z, None)
    for z in range(z1 - 6, z1 - 1):
        m.set(x0 + 3, U + 1, z, o.post("up", "turned", MARBLE))
    for x in (x0 + 1, x0 + 2, x0 + 3):
        m.set(x, U, z1 - 1, QUARTZ if x == x0 + 3 else MC + "dark_oak_planks"); m.set(x, U + 1, z1 - 1, None)
    for x in (x0 + 1, x0 + 2):
        m.set(x, U + 1, z1 - 1, o.post("up", "turned", MARBLE))
    # above: cases between the windows, desks, globe
    y = U + 1
    for k in range(1, 18):
        if k % 6 not in (2, 3, 4):
            for x, z in ((x0 + k, z0 + 1), (x1 - 1, z0 + k), (x0 + 1, z0 + k)):
                if x0 < x < x1 and z0 < z < z1 and not (x == x0 + 1 and z > z1 - 8):
                    for q in (0, 1, 2):
                        m.set(x, y + q, z, BOOKS)
    for k in (3, 9, 15):
        m.set(x0 + k, y, z0 + 1, sl(MC + "dark_oak", "top")); m.set(x0 + k, y + 1, z0 + 1, [CANDLE, MC + "potted_blue_orchid", CANDLE][k // 6]); m.set(x0 + k, y, z0 + 2, st(MC + "dark_oak", "south"))
        m.set(x1 - 1, y, z0 + k, sl(MC + "dark_oak", "top")); m.set(x1 - 1, y + 1, z0 + k, [URN, CANDLE, MC + "potted_oxeye_daisy"][k // 6]); m.set(x1 - 2, y, z0 + k, st(MC + "dark_oak", "west"))
    for x in (7, 8, 14, 15):
        for q in (0, 1, 2):
            m.set(x, y + q, z1 - 1, BOOKS)
    m.set(c, y, z1 - 1, MC + "chiseled_quartz_block"); m.set(c, y + 1, z1 - 1, STATUE.format("north")); m.set(c - 2, y, z1 - 1, chest("north")); m.set(c + 2, y, z1 - 1, MC + "cartography_table"); m.set(17, y, z1 - 1, pot())
    for x, z in ((4, 4), (18, 4), (4, 11), (18, 11), (18, 18), (8, 18)):
        lamp(m, x, E - 1, z)
    # ---- outside: semicircle of seats for the philosophers, cypresses, beds
    for x in (1, 21):
        m.set(x, 1, 27, QUARTZ); m.set(x, 2, 27, STATUE.format("south"))
    ground(m, c - 2, 27, c + 2, 28, [NS + "travertine_tiles", NS + "polished_travertine", NS + "travertine_tiles"])
    flowers(m, [(x, z) for x in (3, 4, 5, 6, 16, 17, 18, 19) for z in (27, 28)] + [(0, z) for z in range(2, 27, 3)] + [(22, z) for z in range(3, 27, 3)], ("lavender", "allium", NS + "blue_iris", "oxeye_daisy", "lavender"))
    weather(m)
    return m, (c, 1, WZ - 1)


def athena_small(m, c, y, z):
    """Athena, four high: helmet with a red crest, round shield, spear."""
    m.set(c, y, z, o.pillar("pillar_base", GOLD)); m.set(c, y + 1, z, o.pillar("pillar_column", GOLD)); m.set(c, y + 2, z, MC + "smooth_quartz"); m.set(c, y + 3, z, MC + "gold_block")
    put(m, c, y + 4, z, MC + "red_carpet") if m.get(c, y + 4, z) == AIR else None
    m.set(c - 1, y + 1, z, o.panel("roundel", "south", mat=GOLD)); m.set(c + 1, y, z, None)
    for q in range(4):
        m.set(c + 1, y + q, z, o.post("up", "plain", GOLD))
    m.set(c, y + 2, z + 1, o.panel("boss", "south", mat=GOLD)); m.set(c, y + 3, z + 1, None)


def townhall3():
    """Town hall: between two wings with columned fronts a forecourt with the heroes of the tribes; behind a stoa the council hall,
    seats rising on three sides round the speaker's floor under a painted roof; in the west wing the hearth of Hestia that never
    goes out and the table of the guests of honour, in the east wing the archive and the strongroom."""
    WX, WZ = 33, 30
    m = Model(WX, 30, WZ)
    c = WX // 2
    m.fill(0, 0, 0, WX - 1, 0, WZ - 1, GRASS)
    F = 1
    # ---- one step under everything
    for x in range(1, WX - 1):
        for z in range(1, 28):
            wingx = x <= 10 or x >= WX - 11
            if z <= 18 and (5 <= x <= WX - 6 or z >= 13) or wingx and z >= 13:
                m.set(x, 0, z, QUARTZ); m.set(x, F, z, MARBLE if (x + z) % 2 else VEIN)
    ground(m, 11, 19, 21, WZ - 1, [NS + "polished_travertine", NS + "travertine_tiles", NS + "travertine_tiles"])
    for x in range(1, WX - 1):
        for z in range(1, 28):
            if m.get(x, F, z) == AIR:
                continue
            sides = [f for f, (dx, dz) in STEP.items() if m.get(x + dx, F, z + dz) == AIR]
            if len(sides) == 1:
                m.set(x, F, z, stairs("smooth_quartz", OPP[sides[0]]))
            elif len(sides) > 1:
                m.set(x, F, z, slab("smooth_quartz"))
    # ---- council hall
    x0, x1, z0, z1, E = 6, 26, 2, 15, 12
    def face(x, y, z):
        k = (x - x0) if z in (z0, z1) else (z - z0)
        if k % 5 == 0 or x in (x0, x1) and z in (z0, z1):
            return QUARTZ if y in (F + 1, 7, 8, E - 1) else MC + "quartz_pillar[axis=y]"
        return MARBLE if y == F + 1 else BLUE if y == F + 2 else QUARTZ if y == 7 else RED if y == E - 1 else mix(CHALK, x, y, z)
    for y in range(F + 1, E):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, face(x, y, z))
    for k in range(20):                                                  # row of windows high up, shields between them
        for x, z, f in ((x0 + k, z0, "north"), (x0 + k, z1, "south")):
            if k % 5 in (2, 3) and x < x1:
                m.set(x, 9, z, PANE); m.set(x, 10, z, PANE)
            elif k % 5 == 0 and 0 < k < 20:
                dx, dz = STEP[f]
                put(m, x + dx, 9, z + dz, o.panel("roundel", f, mat=GOLD if k % 10 else BRONZE))
    for k in range(13):
        for x, f in ((x0, "west"), (x1, "east")):
            if k % 5 in (2, 3):
                m.set(x, 9, z0 + k, PANE); m.set(x, 10, z0 + k, PANE)
    roof_ = {(x, z): min(x - x0 + 1, x1 + 1 - x, z - z0 + 1, z1 + 1 - z) for x in range(x0 - 1, x1 + 2) for z in range(z0 - 1, z1 + 2)}
    o.tiles(m, roof_, E, flush=True)
    for x in range(x0 + 1, x1):                                          # painted ceiling
        for z in range(z0 + 1, z1):
            m.set(x, E, z, MC + "dark_oak_planks" if (x - c) % 4 == 0 or (z - z0) % 4 == 0 else BLUE if (x + z) % 2 else OCHRE)
    for x, z in ((c, z0 + 6), (x0 + 6, z0 + 6), (x1 - 6, z0 + 6)):
        y = max(q[1] for q in m.blocks if q[0] == x and q[2] == z)
        m.set(x, y, z, QUARTZ); m.set(x, y + 1, z, o.post("up", "pinched", GOLD)) if x != c else (m.set(x, y + 1, z, GOLD), m.set(x, y + 2, z, o.post("up", "pinched", GOLD)))
    # seats: four rows on three sides, stairs in the corners and the middle
    i0, i1, k0, k1 = x0 + 1, x1 - 1, z0 + 1, z1 - 1
    for x in range(i0, i1 + 1):
        for z in range(k0, k1 + 1):
            k = min(x - i0, i1 - x, z - k0)
            if k < 5 and z < k1 - 1:
                h = 5 - k                                                # 5 = walk at the wall, 1 = lowest row
                look = "south" if z - k0 == k and z - k0 < min(x - i0, i1 - x) else "east" if x - i0 == k else "west"
                aisle = x in (c - 1, c, c + 1) and look == "south" or z == k0 + 8 and look != "south"
                for q in range(1, h):
                    m.set(x, F + q, z, QUARTZ if q == h - 1 else STONE_)
                if h == 5:
                    m.set(x, F + 4, z, MARBLE)
                elif aisle:
                    m.set(x, F + h, z, stairs("smooth_quartz", OPP[look]))
                else:
                    corner = x - i0 == z - k0 or i1 - x == z - k0
                    m.set(x, F + h, z, slab("smooth_quartz") if corner else st(MC + ("dark_oak" if k % 2 else "smooth_quartz"), OPP[look]))
            elif k < 5 and z == k1 - 1:                                  # end walls of the seats
                for q in range(1, 6 - k):
                    m.set(x, F + q, z, QUARTZ if q == 5 - k else MARBLE)
                m.set(x, F + 6 - k, z, None)
            elif k >= 5:
                q = math.hypot(x - c, z - (k0 + 8))
                m.set(x, F, z, GOLD if q < 0.6 else BLACK if 2.6 < q < 3.5 else OCHRE if q < 1.5 else MARBLE if (x + z) % 2 else VEIN)
    m.set(c, F + 1, k0 + 8, MC + "chiseled_quartz_block"); m.set(c, F + 2, k0 + 8, campfire())        # the altar in the middle
    m.set(c + 3, F + 1, k0 + 10, slab("smooth_quartz")); m.set(c + 3, F + 1, k0 + 9, MC + "lectern[facing=north,has_book=false,powered=false]")
    for x, z in ((i0 + 4, k0 + 4), (i1 - 4, k0 + 4), (i0 + 4, k1 - 2), (i1 - 4, k1 - 2)):                                # four columns carry the roof
        for y in range(F + 1, E):
            if y == F + 1:
                m.set(x, y, z, QUARTZ)
        column(m, x, z, F + 2, E - 1)
    for x in (c - 5, c + 5):
        lamp(m, x, E - 1, k0 + 7, 3)
    lamp(m, c, E - 1, k0 + 8, 2)
    m.set(c, F + 5, k0, MC + "chiseled_quartz_block"); m.set(c, F + 6, k0, STATUE.format("south"))
    for x in (c - 2, c + 2):
        banner_(m, x, F + 8, k0, "blue", "south")
    for x in (i0 + 3, i1 - 3):
        banner_(m, x, F + 8, k0, "white", "south")
    for s, x in ((-1, i0), (1, i1)):
        for z in (k0 + 3, k0 + 7):
            sconce(m, x, F + 6, z, "east" if s < 0 else "west")
    # doors to the stoa
    for a in (c - 1, c, c + 1):
        for y in range(F + 1, F + 5):
            m.set(a, y, z1, None)
        m.set(a, F + 5, z1, GOLD if a == c else QUARTZ); m.set(a, F, z1, MARBLE)
    for a in (c - 2, c + 2):
        for y in range(F + 1, F + 6):
            m.set(a, y, z1, GOLD if y % 3 == 0 else QUARTZ)
    # ---- stoa before the hall
    H = 7
    for x in range(10, 23):
        for z in (16, 17):
            m.set(x, H, z, QUARTZ if z == 17 else MC + "dark_oak_planks" if x % 3 else BLUE)
        m.set(x, H - 1, 17, BLUE if x % 2 else QUARTZ)
    for x in (12, 14, 18, 20):
        column(m, x, 17, F + 1, H - 2)
    for x in range(10, 23):
        m.set(x, H + 1, 16, o.shingle("north", kind="shingle_flat")); m.set(x, H + 1, 17, o.shingle("north", kind="shingle_flat_lower"))
    for x in (13, 19):
        m.set(x, F + 1, 16, MC + "chiseled_quartz_block"); m.set(x, F + 2, 16, STATUE.format("south"))
    lamp(m, 14, H - 1, 16); lamp(m, 18, H - 1, 16)
    # ---- wings
    for s in (-1, 1):
        a0, a1 = (2, 10) if s < 0 else (WX - 11, WX - 3)
        b0, b1 = 14, 23                                                  # rooms; porch 24-26
        w = (a0 + a1) // 2
        out, inn = (a0, a1) if s < 0 else (a1, a0)
        for y in range(F + 1, H + 1):
            for x in range(a0, a1 + 1):
                for z in range(b0, b1 + 1):
                    if x in (a0, a1) or z in (b0, b1):
                        if x0 <= x <= x1 and z <= z1 and not (z == z1 and x in (a0, a1)):
                            continue                                     # the hall's own wall
                        k = (x - a0) if z in (b0, b1) else (z - b0)
                        m.set(x, y, z, QUARTZ if y == H else (MC + "quartz_pillar[axis=y]" if F + 1 < y < H - 1 else QUARTZ) if x in (a0, a1) and z in (b0, b1) else MARBLE if y == F + 1 else BLUE if y == F + 2 else OCHRE if y == H - 1 else mix(CHALK, x, y, z))
        for x in range(a0, a1 + 1):
            for z in range(24, 27):
                m.set(x, H, z, QUARTZ if x in (a0, a1) or z == 26 else MC + "dark_oak_planks")
        for x in (a0, a0 + 3, a1 - 3, a1):
            column(m, x, 26, F + 1, H - 1)
        doric_frieze(m, a0, b0 + 2, a1, 26, H + 1, step=2)
        g = {(x, z): min(x - a0 + 1, a1 + 1 - x) for x in range(a0 - 1, a1 + 2) for z in range(b0 - 1, 28)}
        for z in (26, b0 + 2):
            for x in range(a0, a1 + 1):
                for q in range(H + 2, H + 2 + g[(x, z)] // 2):
                    m.set(x, q, z, RED if abs(x - w) < 3 else MARBLE)
        keep = {(x, z): v for (x, z), v in g.items() if not ((x, z) in roof_ and E + roof_[(x, z)] // 2 > H and z <= z1 + 1 and x0 - 1 <= x <= x1 + 1) or (z > z1 + 1)}
        keep = {k_: v for k_, v in keep.items() if k_[1] > z1 or not x0 <= k_[0] <= x1}
        slope(m, keep, H + 2, "z", rake=lambda x, z: z == 27, only_free=True)
        for x, t in ((w, "boss"), (w - 2, "roundel"), (w + 2, "roundel")):
            m.set(x, H + 2, 27, o.panel(t, "south", mat=GOLD if x == w else MARBLE))
        for x in (a0 - 1, w, a1 + 1):
            acroterion(m, x, 27)
        for x in range(a0 + 1, a1):                                      # ceiling
            for z in range(b0 + 1, b1):
                put(m, x, H, z, MC + "dark_oak_planks" if (x - a0) % 2 else CY + "_planks")
        doorway(m, w, F + 1, b1, wood=MC + "dark_oak", frame=QUARTZ, step=False); doorway(m, inn, F + 1, 21, "west" if s < 0 else "east", wood=MC + "dark_oak", frame=None, step=False)
        for x in (a0 + 1, a1 - 1):
            m.set(x, F + 3, b1, PANE); m.set(x, F + 4, b1, PANE)
        for z in (17, 20):
            m.set(out, F + 3, z, PANE); m.set(out, F + 4, z, PANE); m.set(out, F + 5, z, QUARTZ)
        for x in (w - 2, w + 2):
            m.set(x, F + 1, 24, MC + "chiseled_quartz_block"); m.set(x, F + 2, 24, URN)
        lamp(m, w, H - 1, 25)
    # west: hearth of Hestia, table of the guests of honour
    a0, a1, w = 2, 10, 6
    for x in range(a0 + 1, a1):
        for z in range(15, 23):
            if z > z1 or x < x0:
                e = min(x - a0 - 1, a1 - 1 - x)
                m.set(x, F, z, BLACK if e == 0 else MARBLE if (x + z) % 2 else RED)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(w + dx, F + 1, 19 + dz, slab("smooth_quartz") if dx or dz else QUARTZ)
    m.set(w, F + 2, 19, campfire()); m.set(w, H, 19, None); m.set(w, H - 1, 19, None)
    for z in (17, 18, 20, 21):
        m.set(a0 + 1, F + 1, z, st(MC + "dark_oak", "west"))
    for x in (7, 8, 9):
        m.set(x, F + 1, 16, st(MC + "dark_oak", "north")); m.set(x, F + 1, 17, None)
    m.set(a0 + 1, F + 1, 16, MC + "chiseled_quartz_block"); m.set(a0 + 1, F + 2, 16, STATUE.format("east")); m.set(4, F + 1, 16, URN); m.set(a0 + 1, F + 1, 22, pot()); m.set(a0 + 2, F + 1, 22, barrel()); m.set(8, F + 1, 22, sl(MC + "dark_oak", "top")); m.set(9, F + 1, 22, sl(MC + "dark_oak", "top")); m.set(8, F + 2, 22, MC + "cake[bites=0]"); m.set(9, F + 2, 22, URN); m.set(9, F + 1, 19, st(MC + "dark_oak", "east")); m.set(9, F + 1, 18, st(MC + "dark_oak", "east"))
    for x in (4, 8):
        lamp(m, x, H - 1, 18)
    banner_(m, 8, F + 4, 16, "red", "south")
    # east: archive, strongroom of the city
    a0, a1, w = WX - 11, WX - 3, WX - 7
    for z in (16, 17, 18, 19, 20, 21, 22):
        if z not in (17, 20):
            for q in (1, 2, 3):
                m.set(a1 - 1, F + q, z, BOOKS)
        else:
            m.set(a1 - 1, F + 1, z, BOOKS)
    for x in (23, 24, 25):
        for q in (1, 2, 3):
            m.set(x, F + q, 16, BOOKS if q < 3 or x != 24 else URN)
    m.set(26, F + 1, 16, chest("south"))
    for x in (25, 26, 27):
        m.set(x, F + 1, 19, sl(MC + "dark_oak", "top"))
    m.set(25, F + 2, 19, CANDLE); m.set(26, F + 2, 19, SU + "book_pile[books=4,waterlogged=false]"); m.set(27, F + 2, 19, MC + "potted_azure_bluet"); m.set(26, F + 1, 18, st(MC + "dark_oak", "north")); m.set(25, F + 1, 20, st(MC + "dark_oak", "south")); m.set(27, F + 1, 20, st(MC + "dark_oak", "south"))
    m.set(23, F + 1, 18, MC + "lectern[facing=east,has_book=false,powered=false]"); m.set(23, F + 1, 22, MC + "cartography_table"); m.set(24, F + 1, 22, pot()); m.set(28, F + 1, 22, chest("north")) if m.get(28, F + 1, 22) == AIR else None
    for x in (24, 28):
        lamp(m, x, H - 1, 18)
    # the back rooms of the wings, beside the hall: store and strongroom
    # ---- forecourt: heroes of the tribes on one long base, olive trees, benches, flags
    for x in range(c - 3, c + 4):
        m.set(x, 0, 23, QUARTZ); m.set(x, 1, 23, QUARTZ); m.set(x, 2, 23, MARBLE if x % 2 else MC + "chiseled_quartz_block")
        if x % 2 == 0:
            m.set(x, 3, 23, STATUE.format("south"))
            m.set(x, 1, 24, o.panel("roundel", "south", mat=BRONZE))
    m.set(c - 4, 1, 23, stairs("smooth_quartz", "east")); m.set(c + 4, 1, 23, stairs("smooth_quartz", "west"))
    for x in (12, 20):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m.set(x + dx, 1, 27 + dz, slab("smooth_quartz") if dx or dz else None)
                m.set(x + dx, 0, 27 + dz, GRASS)
        olive(m, x, 27, h=3)
    for x in (11, 21):
        for z in (20, 21, 22):
            m.set(x, 1, z, stairs("smooth_quartz", "west" if x < c else "east"))
    for x in (11, 21):
        for y in range(1, 8):
            m.set(x, y, 24, fence(MC + "dark_oak"))
        m.set(x, 8, 24, GOLD)
        m.set(x, 7, 25, None)
    flowers(m, [(x, 28) for x in list(range(1, 10)) + list(range(23, 32)) if abs(x - 6) > 1 and abs(x - 26) > 1] + [(x, 29) for x in (1, 2, 3, 9, 23, 29, 30, 31)] + [(0, z) for z in range(3, 28, 3)] + [(32, z) for z in range(3, 28, 3)], ("lavender", "poppy", NS + "blue_iris", "allium", "oxeye_daisy"))
    for s in (-1, 1):                                                    # gardens beside the hall
        g = lambda x: x if s < 0 else WX - 1 - x
        cypress(m, g(2), 3, h=10); cypress(m, g(2), 10, h=10)
        for x in (1, 2, 3):
            m.set(g(x), 1, 6, stairs("smooth_quartz", "north"))
        flowers(m, [(g(x), z) for x in (1, 3, 4) for z in (1, 2, 4, 5, 8, 9, 11)], ("lavender", "rose_bush", "allium", "poppy", "short_grass", NS + "blue_iris"))
    weather(m)
    return m, (c, 1, WZ - 1)


STONE_ = MC + "stone_bricks"
BRONZE_BLOCK = MC + "waxed_copper_block"
PIECES = {"house1": house1, "house3": house3, "villa3": villa3, "temple": temple, "smithy3": smithy3, "bakery3": bakery3, "library3": library3, "townhall3": townhall3}


def main():
    want = [a for a in sys.argv[1:] if not a.startswith("-")]
    write({k: f for k, f in PIECES.items() if not want or any(w in k for w in want)}, "greece")


if __name__ == "__main__":
    main()
