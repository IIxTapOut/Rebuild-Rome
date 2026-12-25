"""The huts of MineColonies in Roman dress: workshops and shops (officinae, tabernae) and the small house (casa). They take the
place of the Byzantine ones in the city plan. Five levels on one footprint with one anchor (the hut block), upgraded in place:
timber and planks at first, then plaster and tiles, then a brick storey with a dwelling above, at last marble and a colonnade.

What MineColonies needs to find in a hut: the hut block at the anchor, racks, for some trades furnaces, beds and seats
(stairs marked with the tag "sit"). See voxel.Model.hut.

    python3 tools/roma/officinae.py [part of a name ...]
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(__file__))
from urbs import *
import industry as ind

W, D = 17, 19
X0, X1, ZB, ZF, CX = 1, 15, 7, 17, 8
G, FH = 5, 5
HUT = (10, 1, 8)
RACK = "minecolonies:blockminecoloniesrack[facing={},variant=blockrackemptysingle]"
COBBLE, PLANK, LOG = MC + "cobblestone", MC + "spruce_planks", MC + "stripped_spruce_log[axis=y]"
DIRT, GRAVEL = MC + "coarse_dirt", MC + "gravel"
PAVE = MC + "polished_andesite"
FORGE = MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"
STONECUT = MC + "stonecutter[facing={}]"


def logx(axis, wood="stripped_spruce"):
    return f"{MC}{wood}_log[axis={axis}]"


def fence(wood="spruce"):
    return d.fence(wood)


def furnace(m, x, y, z, facing="south", kind="furnace"):
    m.set(x, y, z, f"{MC}{kind}[facing={facing},lit=false]")


# ------------------------------------------------------------------------------------------------ the shell

def ring(m, x0, z0, x1, z1, y0, y1, level, upper=False):
    """Outer wall by level: planks between posts, plaster between posts, brick, painted plaster between pilasters."""
    if level <= 2 or upper and level == 3:
        fill = PLANK if level == 1 else PLASTER
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    n = x - x0 if z in (z0, z1) else z - z0
                    corner = x in (x0, x1) and z in (z0, z1)
                    for y in range(y0, y1 + 1):
                        foot = y == y0 and not upper
                        m.set(x, y, z, (COBBLE if level == 1 else STONE) if foot else LOG if corner or n % 7 == 0 else (RED if y == y0 + 1 and level > 1 and not upper else fill))
        return
    if level == 3:
        m.walls(x0, y0, z0, x1, y1, z1, BRICK); m.walls(x0, y0, z0, x1, y0, z1, STONE)
    else:
        painted(m, x0, z0, x1, z1, y0, y1, dado=RED if not upper else OCHRE, field=PLASTER, frieze=OCHRE if not upper else RED, plinth=STONE if not upper else TRAVERTINE)
    for x, z in ((x0, z0), (x1, z0), (x0, z1), (x1, z1)):
        o.shaft(m, x, z, y0, y1, QUARTZ, QUARTZ, "squarepillar") if level >= 4 else m.fill(x, y0, z, x, y1, z, TRAVERTINE)


def win(m, level, x, y, z, facing, shutter=None, box=None, hood=None):
    """Window; the plain ones of the first two levels have neither sill nor hood of marble."""
    if level >= 3:
        window(m, x, y, z, facing, h=2, hood=level >= 4 if hood is None else hood, shutter=shutter, box=box)
        if hood is False and not box:                                      # towards the neighbour: no sill either
            m.set(x + d.STEP[facing][0], y - 1, z + d.STEP[facing][1], None)
        return
    dx, dz = d.STEP[facing]
    sx, sz = (1, 0) if dx == 0 else (0, 1)
    for i in range(2):
        m.set(x, y + i, z, PANE)
        for s in (-1, 1) if shutter else ():
            put(m, x + dx + s * sx, y + i, z + dz + s * sz, d.trapdoor(shutter, facing, "top", True))
    if box:
        put(m, x + dx, y - 1, z + dz, f"{SU}flower_box[face=wall,facing={facing}]")


PLAIN = {URN: MC + "flower_pot", JAR: BARREL, SACK: BARREL, POT: BARREL, MC + "packed_mud": GRAVEL, BRICK: COBBLE, STONE: COBBLE, MC + "coal_block": MC + "spruce_wood[axis=y]",
         MC + "iron_ore": MC + "cobblestone", MC + "orange_terracotta": COBBLE, MC + "anvil[facing=east]": MC + "stone"}


def plain(m):
    """The first level is built before the city has anything: no goods of the other mods, torches instead of sconces."""
    for c, s in list(m.blocks.items()):
        if s in PLAIN:
            m.set(*c, PLAIN[s])
        elif s.startswith(SU + "sconce_wall"):
            m.set(*c, MC + "wall_torch[facing=" + s.split("facing=")[1].split(",")[0] + "]")
        elif s.startswith(SU):
            m.set(*c, None)


def shutters(level):
    return "spruce" if level < 5 else "dark_oak"


def opening(m, x0, x1, level, goods, colour="red", counter=True, h=3):
    """Shop front in the south wall: counter with goods, sliding boards, awning."""
    top = stairs("quartz", "north", "top") if level >= 3 else slab("spruce", "top") if level == 1 else slab("stone_brick", "top")
    for x in range(x0, x1 + 1):
        for q in range(h):
            m.set(x, 1 + q, ZF, None)
        if counter and x > x0:
            m.set(x, 1, ZF, top)
            g = goods[(x - x0) % len(goods)]
            if g:
                m.set(x, 2, ZF, g)
        if level >= 2:
            put(m, x, h + 1, ZF + 1, awning(colour if x % 2 else "white"))
        else:
            put(m, x, h + 1, ZF + 1, d.trapdoor("spruce", "south", "top"))
    if level >= 3:
        for x, f in ((x0, "west"), (x1, "east")):
            m.set(x, h, ZF, stairs("smooth_sandstone", f, "top"))


def shell(level, left, right, colour="red", gate=False):
    """The house: workshop hall with two fronts to the street, court behind, from level 3 a dwelling above."""
    m = Model(W, 24, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(X0, 0, 0, X1, 0, ZB - 1, DIRT if level < 3 else GRAVEL)
    for x in range(X0, X1 + 1):
        for z in range(0, ZB):
            if (x * 7 + z * 13) % 5 == 0:
                m.set(x, 0, z, MC + "packed_mud" if level < 3 else PAVE)
    m.fill(0, 0, ZF + 1, W - 1, 0, ZF + 1, GRAVEL if level == 1 else PAVE)
    floor = PLANK if level == 1 else MC + "smooth_stone" if level < 4 else MC + "polished_diorite"
    m.fill(X0, 0, ZB, X1, 0, ZF, STONE if level > 1 else COBBLE)
    m.fill(X0 + 1, 0, ZB + 1, X1 - 1, 0, ZF - 1, floor)
    if level >= 4:
        mosaic(m, 6, 12, 10, 16, heart=RED if level < 5 else GOLD, dot=PORPHYRY)
    ring(m, X0, ZB, X1, ZF, 1, G - 1, level)
    beam = logx("x") if level < 3 else TRAVERTINE if level == 3 else QUARTZ
    for x in range(X0, X1 + 1):
        for z in (ZB, ZF):
            m.set(x, G, z, beam)
    for z in range(ZB + 1, ZF):
        for x in (X0, X1):
            m.set(x, G, z, beam.replace("axis=x", "axis=z"))
    # windows to the sides and the back, the two fronts, the door in the middle
    for z in (10, 14):
        for x, f in ((X0, "west"), (X1, "east")):
            win(m, level, x, 2, z, f, shutter=shutters(level) if level > 1 else None, box=level >= 4 and z == 14, hood=False)
    for x in (3, 13):
        win(m, level, x, 2, ZB, "north", shutter="spruce" if level == 2 else None)
    if gate:                                                                # wide enough for a cart
        opening(m, 2, 5, level, [None], colour, counter=False, h=4)
    else:
        opening(m, 2, 5, level, left, colour)
    opening(m, 11, 14, level, right, colour)
    for x in (CX - 1, CX + 1):
        if level >= 4:
            o.shaft(m, x, ZF, 1, G - 1, QUARTZ, QUARTZ, "squarepillar")
        elif level == 1:
            m.fill(x, 1, ZF, x, G - 1, ZF, LOG)
        sconce(m, x, 3, ZF + 1, "south")
    door(m, CX, 1, ZF, wood="spruce" if level < 4 else "dark_oak"); m.set(CX, 3, ZF, LOG if level == 1 else MC + "chiseled_stone_bricks" if level < 4 else MC + "chiseled_quartz_block")
    door(m, 7, 1, ZB, "north", "spruce"); m.set(7, 3, ZB, LOG if level < 3 else TRAVERTINE)
    # court wall
    if level == 1:
        for x in range(X0, X1 + 1):
            for z in range(0, ZB):
                if x in (X0, X1) or z == 0:
                    m.set(x, 1, z, d.fence("spruce", east=z == 0 and x < X1, west=z == 0 and x > X0, north=x in (X0, X1) and z > 0, south=x in (X0, X1)))
    else:
        mat = STONE if level < 4 else BRICK
        for x in range(X0, X1 + 1):
            for z in range(0, ZB):
                if x in (X0, X1) or z == 0:
                    m.set(x, 1, z, mat); m.set(x, 2, z, mat if level > 2 else slab("stone_brick"))
                    if level > 2:
                        m.set(x, 3, z, o.ridge("east" if z == 0 else "north") if (x, z) not in ((X0, 0), (X1, 0)) else slab("smooth_sandstone"))
    # beams under the ceiling, lamps
    for x in (4, 8, 12):
        for z in range(ZB + 1, ZF):
            put(m, x, G - 1 if level > 2 else G, z, logx("z", "spruce" if level < 3 else "dark_oak"))
    for x, z in ((4, 11), (12, 11), (8, 15)):
        m.set(x, G - 2 if level > 2 else G - 1, z, d.lantern())
    if level <= 2:                                                          # one storey under the open roof
        if level == 1:
            wood_roof(m)
        else:
            m.set(CX, 10, 12, None)
            o.gable(m, X0, ZB, X1, ZF, G + 1, axis="x", overhang=1, fill=PLASTER)
        return m
    upper(m, level)
    return m


def wood_roof(m):
    """Split shingles of spruce at the low pitch: slabs, one up for two across."""
    n = (ZF - ZB) // 2 + 2
    for i in range(n):
        y = G + 1 + i // 2
        for z in {ZB - 1 + i, ZF + 1 - i}:
            for x in range(X0 - 1, X1 + 2):
                m.set(x, y, z, slab("spruce", "top" if i % 2 else "bottom"))
            if ZB <= z <= ZF:
                for x in (X0, X1):
                    for q in range(G + 1, y):
                        m.set(x, q, z, PLANK)


def upper(m, level):
    """Dwelling of the owner above the shop: two rooms, windows on all sides, balcony, roof."""
    y = G
    m.fill(X0 + 1, y, ZB + 1, X1 - 1, y, ZF - 1, WOOD)
    ring(m, X0, ZB, X1, ZF, y + 1, y + 4, level, upper=True)
    top = y + FH
    m.walls(X0, top, ZB, X1, top, ZF, logx("x") if level == 3 else QUARTZ if level == 5 else TRAVERTINE)
    if level == 3:
        for z in range(ZB + 1, ZF):
            for x in (X0, X1):
                m.set(x, top, z, logx("z"))
    m.fill(X0 + 1, top, ZB + 1, X1 - 1, top, ZF - 1, WOOD)
    for z in (9, 12, 15):
        for x, f in ((X0, "west"), (X1, "east")):
            win(m, level, x, y + 2, z, f, shutter=shutters(level), box=z == 12, hood=False)
    for x in (4, 8, 12):
        win(m, level, x, y + 2, ZB, "north", shutter="spruce")
    for x in ((3, 6, 10, 13) if level == 3 else (3, 13)):
        win(m, level, x, y + 2, ZF, "south", shutter=shutters(level), box=True)
    if level >= 4:                                                          # open gallery in the middle, balcony along the front
        for x in range(CX - 2, CX + 3):
            for q in range(y + 1, y + 5):
                m.set(x, q, ZF, None); m.set(x, q, ZF - 2, PLASTER if q > y + 1 else RED)
            m.set(x, y + 1, ZF, o.post("up", "turned", TRAVERTINE)); m.set(x, y + 4, ZF, QUARTZ)
        for x in (CX - 2, CX + 2):
            o.shaft(m, x, ZF, y + 1, y + 3, PORPHYRY, QUARTZ)
        for x in (CX - 3, CX + 3):
            m.fill(x, y + 1, ZF - 1, x, y + 4, ZF - 1, PLASTER)
        door(m, CX, y + 1, ZF - 2, "south", "spruce"); m.set(CX - 2, y + 1, ZF - 1, URN); m.set(CX, y + 4, ZF - 1, d.lantern())
        d.cornice(m, X0, ZB, X1, ZF, top)
    if level == 5:                                                          # colonnade over the pavement carries a terrace
        for x in range(0, W):
            m.set(x, y, ZF + 1, QUARTZ); m.set(x, y + 1, ZF + 1, o.post("up", "turned", MARBLE) if x % 4 else MC + "chiseled_quartz_block")
        for x in (0, 6, 10, 16):
            o.shaft(m, x, ZF + 1, 1, G - 1, PORPHYRY, GOLD)
        for x in (CX - 1, CX + 1):
            m.set(x, 3, ZF + 1, None)
        for x in (0, 4, 12, 16):
            m.set(x, y + 2, ZF + 1, MC + "potted_" + ["azalea_bush", "red_tulip", "fern"][x % 3])
        for x in range(CX - 2, CX + 3):
            m.set(x, y + 1, ZF, None)
    # stair, rooms: sleeping room to the west, living room to the east
    for q in range(1, y + 1):
        m.set(14, q, 8, MC + "ladder[facing=west,waterlogged=false]") if False else m.set(14, q, 8, MC + "ladder[facing=south,waterlogged=false]")
    m.set(14, y + 1, 8, None)
    for q in range(y + 1, y + 5):
        for z in range(ZB + 1, ZF - 1 if level >= 4 else ZF):
            put(m, 7, q, z, PLASTER if q > y + 1 else RED)
    door(m, 7, y + 1, 11, "east", "spruce")
    bed(m, 2, y + 1, 9, "west"); m.set(2, y + 1, 9, None); m.set(3, y + 1, 9, None)
    bed(m, 2, y + 1, 8, "north"); bed(m, 5, y + 1, 8, "north", "yellow")
    m.set(3, y + 1, 8, MC + "chest[facing=south,type=single,waterlogged=false]"); m.set(2, y + 1, 14, MC + "loom[facing=east]"); m.set(2, y + 1, 12, JAR)
    m.set(4, y + 4, 12, d.lantern()); m.set(11, y + 4, 12, d.lantern())
    m.set(11, y + 1, 12, fence()); m.set(11, y + 2, 12, MC + "spruce_pressure_plate[powered=false]")
    for s, f in ((-1, "west"), (1, "east")):
        m.set(11 + s, y + 1, 12, stairs("spruce", f))
    m.set(9, y + 1, 8, MC + "bookshelf"); m.set(10, y + 1, 8, URN); m.set(12, y + 1, 8, BARREL_S); m.set(14, y + 1, 15, POT)
    if level >= 4:
        for x in range(9, 14):
            for z in (11, 13):
                put(m, x, y + 1, z, MC + ("red_carpet" if x in (9, 13) else "orange_carpet"))
    if level == 5:
        o.hipped(m, X0, ZB, X1, ZF, top + 1);
    elif level == 4:
        o.hipped(m, X0, ZB, X1, ZF, top + 1)
    else:
        o.gable(m, X0, ZB, X1, ZF, top + 1, axis="x", overhang=1, fill=PLASTER)


def chimney(m, x, z, level, y0=G):
    """Through ceiling and roof, smoking."""
    top = max(y for (a, y, b) in m.blocks if a == x and b == z) if any(a == x and b == z for a, _, b in m.blocks) else y0
    mat = COBBLE if level == 1 else BRICK
    for y in range(y0, top + 2):
        m.set(x, y, z, mat)
    m.set(x, top + 2, z, FORGE)


def racks(m, level, more=0):
    """Racks along the walls of the hall, more of them with every level; the last ones upstairs."""
    cells = [(12, 1, 8, "south"), (13, 1, 8, "south"), (11, 1, 8, "south"), (14, 1, 10, "west"), (14, 1, 11, "west"), (14, 1, 12, "west"), (12, 2, 8, "south"), (13, 2, 8, "south"),
             (14, 2, 10, "west"), (14, 2, 11, "west"), (14, 2, 12, "west"), (11, 2, 8, "south")]
    if level < 3:
        cells = [c for c in cells if c[:3] != (14, 1, 8)]
    for x, y, z, f in cells[:[1, 2, 3, 4, 6][level - 1] + more]:
        m.set(x, y, z, RACK.format(f))


def mirrored(m):
    """The same house with left and right exchanged."""
    swap = {"east": "west", "west": "east", "left": "right", "right": "left"}
    out = {}
    for (x, y, z), s in m.blocks.items():
        head, dot, rest = s.partition("[") if s else (s, "", "")
        if dot:
            props, end, tail = rest.partition("]")
            ps = dict(q.split("=") for q in props.split(",") if q)
            new = {}
            for k, v in ps.items():
                if k in ("facing", "hinge"):
                    v = swap.get(v, v)
                elif k == "shape":
                    v = re.sub("left|right", lambda q: swap[q.group()], v)
                elif k == "rotation":
                    v = str(-int(v) % 16)
                new[swap.get(k, k)] = v
            s = head + "[" + ",".join(f"{k}={new[k]}" for k in sorted(new)) + "]" + tail
        out[(m.sx - 1 - x, y, z)] = s
    m.blocks = out
    m.kept = {(m.sx - 1 - x, y, z) for x, y, z in m.kept}
    m.carved = {(m.sx - 1 - x, y, z) for x, y, z in m.carved}
    return m


CLAY, SANDSTONE = MC + "terracotta", MC + "cut_sandstone"
# what each trade makes of the common shell: other walls by level, other wood, some turned round. The first level needs nothing but
# oak, spruce, cobblestone and andesite: it is built before there is any industry
DRESS = {
    "faber": ({1: {PLANK: COBBLE}, 5: {RED: PORPHYRY}}, None, False),
    "pistor": ({1: {PLANK: MC + "oak_planks"}, 2: {PLASTER: OCHRE}, 3: {BRICK: OCHRE}, 4: {RED: OCHRE, OCHRE: RED}, 5: {RED: OCHRE, OCHRE: RED}}, "oak", True),
    "marmorarius": ({1: {PLANK: MC + "andesite"}, 2: {PLASTER: TRAVERTINE, RED: STONE}, 3: {BRICK: SANDSTONE}, 4: {RED: MARBLE, OCHRE: TRAVERTINE}, 5: {RED: MARBLE, OCHRE: PORPHYRY}}, None, False),
    "materiarius": ({2: {PLASTER: PLANK, RED: PLANK}, 3: {PLASTER: PLANK}, 4: {RED: PLANK, PLASTER: OCHRE, OCHRE: PLASTER}, 5: {RED: MC + "dark_oak_planks"}}, "dark_oak", True),
    "architectus": ({2: {PLASTER: CLAY, RED: STONE}, 3: {BRICK: PLASTER}, 4: {OCHRE: CLAY, RED: CLAY}, 5: {OCHRE: MC + "light_blue_concrete", RED: STONE}}, "oak", False),
    "thermopolium": ({1: {PLANK: COBBLE}, 2: {PLASTER: RED}, 3: {PLASTER: OCHRE, BRICK: RED}, 4: {PLASTER: RED, RED: OCHRE, OCHRE: PLASTER}, 5: {PLASTER: RED, RED: OCHRE, OCHRE: PLASTER}}, "oak", True),
    "caupona": ({1: {PLANK: MC + "oak_planks"}, 2: {PLASTER: OCHRE, BRICK: PLASTER}, 3: {OCHRE: RED, RED: PORPHYRY}}, "dark_oak", False),
}


def dress(m, level, trade):
    """Walls, wood and side of one trade; furniture and goods stay as they are."""
    walls, wood, turned = DRESS[trade]
    paint = walls.get(level, {})
    wood = None if level == 1 and wood == "dark_oak" else wood
    for (x, y, z), s in list(m.blocks.items()):
        if not s or not y:
            continue
        outer = z in (ZB, ZF) or x in (X0, X1) and ZB <= z <= ZF
        if outer and s in paint or level >= 4 and z == ZF - 2 and y > G and s in paint:
            m.blocks[x, y, z] = paint[s]
        elif wood and "spruce" in s and (outer or y >= G or z >= ZF) and level <= (5 if trade == "caupona" else 3) and "domum" not in s and ":spruce_door" not in s:
            m.blocks[x, y, z] = s.replace("spruce", wood)
    return mirrored(m) if turned else m


def finish(m, level, kind, name, sits=()):
    trade = name[:-1]
    if name[-1] == "1":
        plain(m)
    m.set(*HUT, f"minecolonies:blockhut{kind[0]}[facing=south]")
    dress(m, level, trade)
    turned = DRESS[trade][2]
    flip = lambda c: (W - 1 - c[0], c[1], c[2]) if turned else tuple(c)
    m.hut = dict(type="minecolonies:" + kind[1], path="officina/" + name, name=name, sits=[flip(c) for c in sits])
    return m, flip(HUT)


# ------------------------------------------------------------------------------------------------ the trades

def faber(level):
    """Faber ferrarius, the blacksmith: forge with a hood, anvils, a grindstone, tools for sale."""
    IRON = [MC + "iron_block", None, SU + "item_shelf[facing=south]" if False else URN, MC + "lantern[hanging=false,waterlogged=false]"]
    m = shell(level, [MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]", MC + "lantern[hanging=false,waterlogged=false]", URN], IRON, "red")
    brick = COBBLE if level == 1 else STONE if level == 2 else BRICK
    for x in range(2, 6):                                                   # the hearth along the back wall
        m.set(x, 1, 8, brick)
    furnace(m, 3, 1, 8, kind="blast_furnace" if level > 2 else "furnace"); furnace(m, 4, 1, 8)
    for x in (3, 4):
        m.set(x, 2, 8, FORGE)
    for x in (2, 5):
        m.set(x, 2, 8, brick); m.set(x, 3, 8, brick)
    for x in range(2, 6):
        m.set(x, 4, 8, brick); put(m, x, 4, 9, stairs("brick" if level > 2 else "cobblestone", "north", "top"))
    for x in (3, 4):
        m.set(x, 3, 8, None)
    chimney(m, 3, 8, level);
    m.set(3, 4, 8, brick)
    m.set(4, 1, 11, MC + "anvil[facing=east]"); m.set(2, 1, 10, MC + "water_cauldron[level=3]"); m.set(2, 1, 12, SACK)
    m.set(6, 1, 10, MC + "crafting_table")
    if level > 1:
        m.set(12, 1, 11, MC + "grindstone[face=floor,facing=south]"); m.set(2, 1, 14, BARREL)
    if level > 2:
        m.set(6, 1, 12, MC + "smithing_table"); m.set(10, 1, 11, MC + "anvil[facing=north]"); m.set(14, 1, 14, MC + "iron_block")
    racks(m, level)
    for x in (12, 13):                                                      # tools on the wall of the shop
        put(m, x, 3, 9, None)
    # court: charcoal, ore, wood
    for x, z, h in ((2, 1, 2), (3, 1, 2), (2, 2, 1), (4, 1, 1)):
        for y in range(1, h + 1):
            m.set(x, y, z, MC + "coal_block")
    ind.stack(m, 11, 1, 3, 2, 1 + (level > 2), logx("x", "spruce"))
    for x, z in ((6, 1), (7, 1), (6, 2)):
        m.set(x, 1, z, MC + ("raw_iron_block" if level > 1 else "iron_ore"))
    m.set(9, 1, 4, MC + "water_cauldron[level=3]"); m.set(3, 1, 5, BARREL)
    lean_to(m, level, 10, 14, 3)
    return finish(m, level, ("blacksmith", "blacksmith"), f"faber{level}")


def lean_to(m, level, x0, x1, z0=3):
    """Roof over part of the court, against the back wall."""
    for x in (x0, x1):
        for y in (1, 2):
            put(m, x, y, z0, fence() if level < 3 else o.pillar("pillar_column", TRAVERTINE) if False else MC + "stripped_spruce_log[axis=y]")
    if level == 1:
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, ZB):
                put(m, x, 3 + (z - z0 + 1) // 3, z, slab("spruce", "bottom" if (z - z0 + 1) % 3 < 2 else "top"))
    else:
        cells = {(x, z): z - z0 + 1 for x in range(x0 - 1, min(x1 + 1, X1 - 1) + 1) for z in range(z0 - 1, ZB)}
        for (x, z), dd in cells.items():
            m.set(x, 3 + dd // 2 - (dd // 2 > 1), z, o.shingle("south", kind="shingle_flat_lower" if dd % 2 == 0 else "shingle_flat")) if dd // 2 < 2 else m.set(x, 4, z, slab("spruce", "top"))


def pistor(level):
    """Pistrinum, the bakery: donkey mill in the court, domed oven, kneading troughs, loaves on the counter."""
    LOAF = [MC + "hay_block[axis=x]", SACK, MC + "cake[bites=0]"]
    m = shell(level, [SACK, MC + "cake[bites=0]", URN], LOAF, "yellow")
    n = [1, 1, 2, 2, 3][level - 1]
    brick = COBBLE if level == 1 else BRICK
    for x in range(2, 7):                                                   # oven: fire below, dome of brick above
        for z in (8, 9):
            for y in (1, 2, 3):
                if not (y == 3 and (x in (2, 6) or z == 9)):
                    m.set(x, y, z, brick)
    m.set(4, 4, 8, brick)
    for x in (2, 6):
        m.set(x, 3, 8, stairs("cobblestone" if level == 1 else "brick", "east" if x == 2 else "west"))
    for x in range(2, 7):
        put(m, x, 3, 9, stairs("cobblestone" if level == 1 else "brick", "north"))
    for x in ([4], [3, 5], [2, 4, 6])[n - 1]:
        furnace(m, x, 1, 9)
    m.set(4, 2, 9, MC + "orange_terracotta") if n != 2 else None
    chimney(m, 4, 8, level)
    for x in range(3, 6):                                                   # table with dough
        m.set(x, 1, 12, slab("spruce", "top")); m.set(x, 2, 12, [MC + "white_carpet", None, MC + "white_carpet"][x - 3]) if x != 4 else None
    m.set(6, 1, 11, MC + "crafting_table"); m.set(2, 1, 11, SACK); m.set(2, 1, 12, SACK); m.set(2, 1, 13, BARREL)
    if level > 1:
        m.set(12, 1, 11, MC + "water_cauldron[level=3]"); m.set(12, 1, 12, SACK)
    racks(m, level)
    # mill in the court: lower stone, upper stone, beam for the donkey, track around it
    for x in range(3, 8):
        for z in range(1, 6):
            if max(abs(x - 5), abs(z - 3)) == 2 or abs(x - 5) + abs(z - 3) > 1:
                m.set(x, 0, z, MC + "dirt_path" if level < 4 else PAVE)
    m.set(5, 0, 3, STONE); m.set(5, 1, 3, MC + "polished_andesite" if level > 1 else MC + "andesite"); m.set(5, 2, 3, MC + "grindstone[face=floor,facing=south]")
    m.set(4, 2, 3, None); m.set(4, 1, 3, slab("andesite", "bottom")); m.set(6, 1, 3, slab("andesite", "bottom"))
    for x, z in ((2, 1), (2, 2)):
        m.set(x, 1, z, MC + "hay_block[axis=y]")
    m.set(2, 2, 1, MC + "hay_block[axis=x]") if level > 1 else None
    ind.stack(m, 11, 1, 3, 2, 1, logx("x", "oak"))
    m.set(13, 1, 5, SACK); m.set(12, 1, 5, SACK); m.set(10, 1, 5, BARREL)
    lean_to(m, level, 10, 14, 3)
    return finish(m, level, ("baker", "baker"), f"pistor{level}")


def marmorarius(level):
    """Stonemason: blocks under the crane, a half finished column, saw and bench, tombstones and mortars for sale."""
    m = shell(level, [None], [MC + "chiseled_stone_bricks", URN, MC + "flower_pot"], "white", gate=True)
    m.set(3, 1, 12, MC + "polished_andesite"); m.set(4, 1, 12, MC + "polished_andesite"); m.set(3, 2, 12, slab("smooth_stone"))
    m.set(5, 1, 9, STONECUT.format("south")); m.set(3, 1, 8, MC + "crafting_table"); m.set(2, 1, 8, BARREL); m.set(4, 1, 8, SACK)
    if level > 1:
        m.set(2, 1, 11, MC + "grindstone[face=floor,facing=east]"); m.set(12, 1, 11, MC + "stone_bricks")
    if level > 2:                                                           # a column in the making, lying on blocks
        for z in (13, 14, 15):
            m.set(2, 1, z, f"{MC}quartz_pillar[axis=z]")
        m.set(12, 1, 11, STATUE.format("south")); m.set(12, 1, 13, MC + "chiseled_quartz_block")
    racks(m, level)
    for x, z, s in ((2, 1, "stone"), (3, 1, "stone"), (2, 2, "andesite"), (3, 2, "diorite")):
        m.set(x, 1, z, MC + s)
    m.set(2, 2, 1, MC + "stone"); m.set(3, 2, 1, slab("stone")) if level > 1 else None
    ind.crane(m, 9, 3, 4, 5 + (level > 2), MC + ("stone_bricks" if level < 3 else "quartz_block"))
    for x, z in ((12, 1), (13, 1), (12, 2)):
        m.set(x, 1, z, MC + ("cobblestone" if level < 3 else "quartz_block"))
    m.set(5, 1, 5, SACK); m.set(4, 1, 5, STONECUT.format("north")) if level > 1 else None
    return finish(m, level, ("stonemason", "stonemason"), f"marmorarius{level}")


def materiarius(level):
    """Sawmill: trunks on trestles over the saw pit, boards stacked to season, planes and benches."""
    m = shell(level, [None], [PLANK, None, MC + "oak_planks"], "green", gate=True)
    for x in (3, 4, 5):
        m.set(x, 1, 11, slab("spruce", "top"))
    m.set(4, 2, 11, slab("oak")); m.set(2, 1, 8, MC + "crafting_table"); m.set(4, 1, 8, STONECUT.format("south")); m.set(3, 1, 8, BARREL); m.set(5, 1, 8, SACK)
    for z in (13, 14):
        m.set(2, 1, z, logx("z", "oak"))
    m.set(2, 2, 13, logx("z", "oak")) if level > 1 else None
    if level > 1:
        m.set(12, 1, 11, MC + "fletching_table")
    if level > 2:
        m.set(12, 1, 13, MC + "loom[facing=north]"); m.set(10, 1, 11, slab("dark_oak", "top"))
    racks(m, level)
    # the saw pit with a trunk across it, a stack of boards, trunks
    for x in range(3, 8):
        m.set(x, 0, 3, MC + "packed_mud")
        m.set(x, 2, 3, logx("x", "stripped_oak"))
    for x in (3, 7):
        m.set(x, 1, 3, fence()); m.set(x, 1, 2, fence()) if level > 1 else None
    m.set(5, 1, 3, MC + "iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
    for y in range(1, 2 + (level > 1) + (level > 3)):
        for x in range(10, 14):
            m.set(x, y, 1, PLANK if y % 2 else MC + "oak_planks"); m.set(x, y, 2, slab("spruce" if y % 2 else "oak", "top")) if y < 3 else None
    for x in (2, 3, 4):
        m.set(x, 1, 5, logx("x", "oak"))
    m.set(3, 2, 5, logx("x", "oak")) if level > 1 else None
    m.set(7, 1, 1, SU + "fodder[layers=2]"); m.set(6, 1, 1, SU + "fodder[layers=1]")
    lean_to(m, level, 10, 14, 3)
    return finish(m, level, ("sawmill", "sawmill"), f"materiarius{level}")


def architectus(level):
    """Builder: plans on the table, a model of the next house, tools, ropes, a crane and scaffolding in the yard."""
    m = shell(level, [None], [MC + "scaffolding[bottom=false,distance=0,waterlogged=false]", None, URN], "light_blue", gate=True)
    for x in (3, 4, 5):                                                     # drawing table
        m.set(x, 1, 11, slab("spruce", "top"))
    m.set(3, 2, 11, MC + "white_carpet"); m.set(4, 2, 11, MC + "light_blue_carpet"); m.set(5, 2, 11, MC + "white_carpet")
    m.set(2, 1, 8, MC + "crafting_table"); m.set(3, 1, 8, "domum_ornamentum:architectscutter[facing=south]"); furnace(m, 4, 1, 8); m.set(5, 1, 8, BARREL)
    if level > 1:
        m.set(12, 1, 13, MC + "cartography_table"); m.set(2, 1, 13, STONECUT.format("east"))
    if level > 2:
        m.set(2, 1, 11, MC + "lectern[facing=east,has_book=false,powered=false]"); m.set(2, 1, 14, MC + "smithing_table"); furnace(m, 2, 1, 10, "east")
    racks(m, level, more=[1, 2, 4, 5, 6][level - 1])
    # yard: crane, bricks, sand, boards, scaffolding
    ind.crane(m, 5, 3, 4, 5 + (level > 2), PLANK if level < 3 else BRICK)
    for x, z, s in ((12, 1, "cobblestone"), (13, 1, "cobblestone"), (12, 2, "spruce_planks"), (13, 2, "spruce_planks"), (2, 1, "sand"), (2, 5, "bricks" if level > 1 else "clay"), (3, 5, "bricks" if level > 1 else "clay")):
        m.set(x, 1, z, MC + s)
    m.set(13, 2, 1, MC + "cobblestone") if level > 1 else None
    for z in (4, 5):
        for y in range(1, 3 + (level > 2)):
            m.set(12, y, z, MC + "scaffolding[bottom=false,distance=0,waterlogged=false]")
    return finish(m, level, ("builder", "builder"), f"architectus{level}")


def seat(m, sits, x, y, z, facing, wood="spruce"):
    """Bench for a guest looking to `facing`."""
    m.set(x, y, z, stairs(wood, d.OPP[facing])); sits.append((x, y, z))


def dining(m, sits, x, z, y=1, level=1):
    """Table for two."""
    m.set(x, y, z, fence()); m.set(x, y + 1, z, MC + ("spruce" if level < 4 else "dark_oak") + "_pressure_plate[powered=false]")
    seat(m, sits, x - 1, y, z, "east", "spruce" if level < 4 else "dark_oak"); seat(m, sits, x + 1, y, z, "west", "spruce" if level < 4 else "dark_oak")


def thermopolium(level):
    """Cookshop: the masonry counter with its sunk jars to the street, hearths, tables in the hall and in the court."""
    m = shell(level, [JAR, URN, MC + "cake[bites=0]"], [JAR, SACK, JAR], "orange")
    sits = []
    brick = COBBLE if level == 1 else BRICK
    for x in range(2, 7):
        m.set(x, 1, 8, brick); m.set(x, 2, 8, None)
    for i in range(level):                                                  # one hearth more with every level
        furnace(m, 2 + i, 1, 8) if i < 5 else None
    m.set(3, 2, 8, FORGE); m.set(2, 2, 8, POT); m.set(5, 2, 8, URN)
    for x in range(2, 7):
        m.set(x, 4, 8, brick) if level > 1 else None
    chimney(m, 3, 8, level, y0=4)
    m.set(6, 1, 11, MC + "crafting_table") if False else m.set(2, 1, 9, SACK)
    racks(m, level)
    for x in (3, 7) if level < 3 else (3, 7):
        dining(m, sits, x if x == 3 else 11, 11, 1, level)
    dining(m, sits, 3, 14, 1, level); dining(m, sits, 12, 14, 1, level)
    if level > 1:
        dining(m, sits, 7, 13, 1, level) if level < 4 else dining(m, sits, 7, 11, 1, level)
    # garden with tables under a vine
    vine(m, 2, 1, 14, 5, level)
    for x in (4, 8, 12) if level > 2 else (4, 12):
        dining(m, sits, x, 2, 1, level)
    if level > 1:
        for x in (4, 12):
            dining(m, sits, x, 4, 1, level)
    return finish(m, level, ("cook", "cook"), f"thermopolium{level}", sits)


def vine(m, x0, z0, x1, z1, level):
    """Pergola with vine leaves over the court."""
    for x in (x0, (x0 + x1) // 2, x1):
        for z in (z0, z1):
            for y in (1, 2, 3):
                m.set(x, y, z, fence() if level < 4 else o.post("up", "turned", MARBLE) if y > 1 else MC + "chiseled_quartz_block")
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x - x0) % 3 == 0 or z in (z0, z1):
                m.set(x, 4, z, d.trapdoor("spruce", "north", "bottom"))
                if (x * 5 + z * 3) % 4:
                    put(m, x, 5, z, LEAF)


def caupona(level):
    """Tavern with rooms for travellers: bar, casks, gaming table; the guests of the city sleep upstairs."""
    lv = {1: 1, 2: 3, 3: 5}[level]                                          # three levels only, but the last is the finest
    m = shell(lv, [JAR, URN, JAR], [BARREL, None, JAR], "purple")
    sits = []
    furnace(m, 2, 1, 8); m.set(3, 1, 8, BRICK); m.set(3, 2, 8, FORGE); m.set(4, 1, 8, BARREL_S); m.set(5, 1, 8, BARREL_S); m.set(5, 2, 8, BARREL_S); furnace(m, 2, 1, 9, "east")
    chimney(m, 3, 8, lv, y0=4)
    for x in (2, 3, 4, 5):                                                  # the bar
        m.set(x, 1, 11, slab("spruce", "top") if lv < 5 else stairs("quartz", "south", "top"))
    m.set(3, 2, 11, JAR); m.set(5, 2, 11, URN)
    for x in (3, 4):
        seat(m, sits, x, 1, 12, "north")
    dining(m, sits, 3, 14, 1, lv); dining(m, sits, 12, 11, 1, lv); dining(m, sits, 12, 14, 1, lv); dining(m, sits, 8, 13, 1, lv) if lv == 5 else None
    racks(m, 1)
    # beds for four guests: below the roof on level 1, upstairs from level 2
    if lv == 1:
        loft(m)
    else:
        y = G + 1
        for x in (3, 4):
            m.set(x, y, 8, None)
        for x, c in ((2, "yellow"), (3, "red"), (4, "yellow"), (5, "red"), (6, "yellow")):
            m.set(x, y, 8, None); m.set(x, y, 9, None); bed(m, x, y, 8, "north", c)
        if lv == 5:
            bed(m, 13, y, 14, "north", "red")
        m.set(3, y, 14, MC + "chest[facing=north,type=single,waterlogged=false]")
        chimney(m, 3, 8, lv, y0=4) if False else None
        m.set(3, y, 8, None); m.set(3, y, 9, None)
        for q in range(y, y + 4):
            m.set(3, q, 8, BRICK)
        bed(m, 3, y, 11, "north", "red"); m.set(3, y, 13, None); m.set(3, y, 14, None)
    vine(m, 2, 1, 14, 5, lv)
    for x in (4, 12):
        dining(m, sits, x, 3, 1, lv)
    m.set(8, 1, 1, BARREL); m.set(9, 1, 1, BARREL); m.set(9, 2, 1, BARREL_S)
    return finish(m, level, ("tavern", "tavern"), f"caupona{level}", sits)


def loft(m):
    """Sleeping loft over the east half of a one-storey house."""
    for x in range(9, X1):
        for z in range(ZB + 1, ZF):
            m.set(x, G, z, WOOD)
    for z in range(ZB + 1, ZF):
        put(m, 9, G + 1, z, d.fence("spruce", north=z > ZB + 1, south=z < ZF - 1)) if z != 12 else None
    for y in range(1, G + 1):
        m.set(9, y, 12, MC + "ladder[facing=west,waterlogged=false]"); m.set(10, y, 12, LOG) if y < G else None
    for x, z in ((11, 10), (13, 10), (11, 13), (13, 13)):
        bed(m, x, G + 1, z, "north", "yellow" if z == 10 else "red")
    m.set(12, G + 1, 12, None); m.set(12, G + 2, 12, None)


# ------------------------------------------------------------------------------------------------ the house of a citizen

CW, CD = 13, 15


def casa(level):
    """Small town house: one room and a hearth at first; later a court with a pool, an upper floor, a garden room. A bed per level."""
    m = Model(CW, 20, CD)
    x0, x1, zb, zf, cx = 1, 11, 4, 13, 6
    m.fill(0, 0, 0, CW - 1, 0, CD - 1, GRASS)
    m.fill(0, 0, CD - 1, CW - 1, 0, CD - 1, GRAVEL if level == 1 else PAVE)
    m.fill(x0, 0, zb, x1, 0, zf, COBBLE if level == 1 else STONE)
    m.fill(x0 + 1, 0, zb + 1, x1 - 1, 0, zf - 1, PLANK if level == 1 else MC + "smooth_stone")
    if level >= 4:
        mosaic(m, 4, 8, 8, 12, heart=RED if level < 5 else GOLD, dot=PORPHYRY)
    ring(m, x0, zb, x1, zf, 1, G - 1, level)
    beam = logx("x") if level < 3 else TRAVERTINE if level < 5 else QUARTZ
    m.walls(x0, G, zb, x1, G, zf, beam)
    for z in range(zb + 1, zf):
        for x in (x0, x1):
            m.set(x, G, z, beam.replace("axis=x", "axis=z"))
    for x in (3, 9):
        win(m, level, x, 2, zf, "south", shutter=shutters(level) if level > 1 else None, box=level >= 2)
    for z in (6, 11):
        for x, f in ((x0, "west"), (x1, "east")):
            win(m, level, x, 2, z, f, shutter="spruce" if level > 1 else None, hood=False)
    door(m, cx, 1, zf, wood="spruce" if level < 4 else "dark_oak"); m.set(cx, 3, zf, LOG if level == 1 else MC + "chiseled_stone_bricks" if level < 4 else MC + "chiseled_quartz_block")
    for s in (-1, 1):
        sconce(m, cx + s, 3, zf + 1, "south")
        if level >= 4:
            o.shaft(m, cx + s, zf, 1, G - 1, QUARTZ, QUARTZ, "squarepillar");
        if level == 5:
            o.shaft(m, cx + 2 * s, zf + 1, 1, G - 1, PORPHYRY, GOLD)
    if level == 5:
        for x in range(cx - 2, cx + 3):
            m.set(x, G, zf + 1, QUARTZ); m.set(x, G + 1, zf + 1, o.post("up", "turned", MARBLE))
        m.set(cx, G + 1, zf, None)
    door(m, 4, 1, zb, "north", "spruce"); m.set(4, 3, zb, LOG if level < 3 else TRAVERTINE)
    # living room: hearth, table, chest; beds downstairs until there is an upper floor
    brick = COBBLE if level == 1 else BRICK
    m.set(2, 1, 5, brick); m.set(2, 2, 5, FORGE) if level == 1 else furnace(m, 2, 1, 5, "south"); m.set(2, 2, 5, FORGE)
    m.set(3, 1, 7, None); m.set(2, 1, 7, MC + "crafting_table"); m.set(2, 1, 8, BARREL); m.set(2, 1, 12, URN); m.set(10, 1, 12, POT)
    m.set(3, 1, 10, fence()); m.set(3, 2, 10, MC + "spruce_pressure_plate[powered=false]"); m.set(3, 1, 9, stairs("spruce", "north")); m.set(3, 1, 11, stairs("spruce", "south"))
    for q in range(1, G):                                                   # partition of the back room
        for x in range(7, x1):
            m.set(x, q, 8, (PLANK if level == 1 else PLASTER if q > 1 else RED)) if x != 8 else None
    door(m, 8, 1, 8, "south", "spruce"); m.set(8, 3, 8, PLANK if level == 1 else PLASTER); m.set(8, 4, 8, PLANK if level == 1 else PLASTER)
    colours = ["red", "yellow", "red", "orange", "yellow"]
    if level <= 2:
        for i, x in enumerate((10, 7)[:level]):
            bed(m, x, 1, 5, "north", colours[i])
        m.set(9, 1, 5, MC + "chest[facing=south,type=single,waterlogged=false]")
    else:
        bed(m, 10, 1, 5, "north", colours[0]); m.set(9, 1, 5, MC + "chest[facing=south,type=single,waterlogged=false]"); m.set(7, 1, 5, MC + "loom[facing=south]")
    m.set(cx, G - 1, 10, d.lantern()); m.set(cx, G, 10, logx("x", "spruce")); m.set(9, G - 1, 6, d.lantern()); m.set(9, G, 6, logx("x", "spruce"))
    if level <= 2:
        for x in range(x0 + 1, x1):
            put(m, x, G, 10, logx("x", "spruce")); put(m, x, G, 6, logx("x", "spruce"))
        if level == 1:
            n = (zf - zb) // 2 + 2
            for i in range(n):
                y = G + 1 + i // 2
                for z in {zb - 1 + i, zf + 1 - i}:
                    for x in range(x0 - 1, x1 + 2):
                        m.set(x, y, z, slab("spruce", "top" if i % 2 else "bottom"))
                    if zb <= z <= zf:
                        for x in (x0, x1):
                            for q in range(G + 1, y):
                                m.set(x, q, z, PLANK)
        else:
            o.gable(m, x0, zb, x1, zf, G + 1, axis="x", overhang=1, fill=PLASTER)
        chim = (2, 5)
    else:
        m.fill(x0 + 1, G, zb + 1, x1 - 1, G, zf - 1, WOOD)
        ring(m, x0, zb, x1, zf, G + 1, G + 4, level, upper=True)
        top = G + FH
        m.walls(x0, top, zb, x1, top, zf, logx("x") if level == 3 else QUARTZ)
        if level == 3:
            for z in range(zb + 1, zf):
                for x in (x0, x1):
                    m.set(x, top, z, logx("z"))
        m.fill(x0 + 1, top, zb + 1, x1 - 1, top, zf - 1, WOOD)
        for x in ((3, 6, 9) if level < 5 else (3, 9)):
            win(m, level, x, G + 2, zf, "south", shutter=shutters(level) if x != 6 else None, box=True)
        if level == 5:
            door(m, cx, G + 1, zf, wood="dark_oak"); m.set(cx, G + 3, zf, MC + "chiseled_quartz_block")
            m.set(cx, G + 1, zf + 1, None)
            for x in range(cx - 2, cx + 3):
                m.set(x, G + 1, zf + 1, o.post("up", "turned", MARBLE))
        for z in (6, 11):
            for x, f in ((x0, "west"), (x1, "east")):
                win(m, level, x, G + 2, z, f, shutter="spruce", hood=False)
        for x in (4, 8):
            win(m, level, x, G + 2, zb, "north", shutter="spruce")
        for q in range(1, G + 1):
            m.set(5, q, 5, MC + "ladder[facing=south,waterlogged=false]")
        m.set(5, G + 1, 5, None)
        for i, (x, z) in enumerate(((10, 5), (7, 5), (10, 10), (7, 10))[: level - 1]):
            bed(m, x, G + 1, z, "north", colours[1 + i])
        m.set(2, G + 1, 12, MC + "bookshelf"); m.set(3, G + 1, 12, URN); m.set(2, G + 1, 9, MC + "chest[facing=east,type=single,waterlogged=false]"); m.set(cx, G + 4, 9, d.lantern())
        if level >= 4:
            d.cornice(m, x0, zb, x1, zf, top); o.hipped(m, x0, zb, x1, zf, top + 1)
            for x in range(4, 9):
                put(m, x, G + 1, 8, MC + ("red_carpet" if x in (4, 8) else "orange_carpet"))
        else:
            o.gable(m, x0, zb, x1, zf, top + 1, axis="x", overhang=1, fill=PLASTER)
        for q in range(G + 1, top):
            m.set(2, q, 5, BRICK)
        chim = (2, 5)
    chimney(m, *chim, level, y0=G if level < 3 else G)
    # little garden behind: herbs, a tree, later a pool
    for x in range(1, 12):
        for z in range(0, 4):
            m.set(x, 0, z, MC + "dirt_path" if x == 4 else GRASS)
    if level == 1:
        for x in (7, 8, 9, 10):
            for z in (1, 2):
                m.set(x, 0, z, MC + "farmland[moisture=7]"); m.set(x, 1, z, MC + ["carrots[age=6]", "wheat[age=6]"][z - 1])
        m.set(2, 1, 1, logx("x", "spruce")); m.set(2, 1, 2, BARREL)
    else:
        for x, z, s in ((7, 1, "lavender"), (8, 1, "poppy"), (9, 1, "oxeye_daisy"), (10, 1, "cornflower"), (10, 2, "azure_bluet"), (7, 3, "allium")):
            m.set(x, 1, z, MC + (s if s != "lavender" else "allium"))
        m.set(2, 1, 1, MC + "composter[level=4]"); m.set(2, 1, 3, URN)
        if level >= 3:
            for x in range(6, 10):
                for z in (0, 1, 2):
                    m.set(x, 1, z, None); m.set(x, 0, z, MARBLE if x in (6, 9) or z in (0, 2) else WATER)
            m.set(10, 1, 3, BARREL)
        for x in range(0, CW):
            if x != 4:
                put(m, x, 1, 0, LEAF) if level < 4 and not 6 <= x <= 9 else None
        if level >= 4:
            cypress(m, 1, 1, 6); cypress(m, 11, 1, 6)
    hut = (8, 1, 5)
    if level == 1:
        plain(m)
    m.set(*hut, "minecolonies:blockhutcitizen[facing=south]")
    m.hut = dict(type="minecolonies:residence", path="officina/casa", name=f"casa{level}", sits=[])
    m.hut["path"] = f"officina/casa{level}"
    return m, hut


def casa_b(level):
    """The neighbour's house: ochre walls, oak instead of spruce, green shutters."""
    m, hut = casa(level)
    paint = {PLASTER: OCHRE, OCHRE: PLASTER, PLANK: MC + "oak_planks"}
    for c, s in list(m.blocks.items()):
        if s in paint:
            m.blocks[c] = paint[s]
        elif s.startswith(MC + "spruce_") and "door[" in s or s.startswith(MC + "stripped_spruce_log") and level < 3:
            m.blocks[c] = s.replace("spruce", "oak")
        elif level == 1 and s.startswith(MC + "spruce_slab"):
            m.blocks[c] = s.replace("spruce", "oak")
    m.hut.update(path=f"officina/casa_b{level}", name=f"casa_b{level}")
    return mirrored(m), (CW - 1 - hut[0], hut[1], hut[2])


PIECES = {}
for _n, _f in (("faber", faber), ("pistor", pistor), ("marmorarius", marmorarius), ("materiarius", materiarius), ("architectus", architectus), ("thermopolium", thermopolium), ("casa", casa), ("casa_b", casa_b)):
    PIECES.update({f"officina/{_n}{l}": (lambda f=_f, l=l: f(l)) for l in range(1, 6)})
PIECES.update({f"officina/caupona{l}": (lambda l=l: caupona(l)) for l in range(1, 4)})


def main():
    from gen_roma import trim
    want = [a for a in sys.argv[1:] if not a.startswith("-")]
    base = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/roma"))
    for rel, fn in PIECES.items():
        if want and not any(w in rel for w in want):
            continue
        m, off = fn()
        trim(m)
        path = os.path.join(base, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        m.save(path, rel.split("/")[-1] + ".blueprint", off)
        print("wrote", rel, f"{m.sx}x{m.sy}x{m.sz}")


if __name__ == "__main__":
    main()
