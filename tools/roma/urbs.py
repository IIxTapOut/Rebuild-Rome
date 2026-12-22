"""The city of Rome in its splendour: town house (domus), tenement (insula) and forum. Used by gen_roma.py.

Painted plaster (Pompeian red, ochre), marble columns with coloured shafts, tiled roofs at the low Roman pitch, statues,
mosaics and gardens. Domus and insula have five levels with the same footprint and anchor (they are upgraded in place).
"""
import math
from voxel import Model, stairs, slab, AIR
import details as d
import ornament as o

MC, SU = "minecraft:", "supplementaries:"
PLASTER, RED, OCHRE, BLACK = MC + "white_concrete", MC + "red_terracotta", MC + "yellow_terracotta", MC + "black_terracotta"
MARBLE, QUARTZ, STONE, TRAVERTINE = MC + "smooth_quartz", MC + "quartz_block", MC + "stone_bricks", MC + "smooth_sandstone"
PORPHYRY, GRANITE, GOLD = MC + "polished_granite", MC + "polished_andesite", "rebuildrome:gilded_stone"
BRICK, GRASS, WATER = MC + "bricks", MC + "grass_block[snowy=false]", MC + "water[level=0]"
PANE = MC + "glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]"
LEAF = MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]"
CYPRESS = MC + "spruce_leaves[distance=1,persistent=true,waterlogged=false]"
STATUE = SU + "statue[facing={},powered=false,waterlogged=false]"
WOOD = MC + "spruce_planks"
JAR, SACK, URN = SU + "jar", SU + "sack[open=false]", SU + "urn[treasure=false,waterlogged=false]"
BARREL, BARREL_S = MC + "barrel[facing=up,open=false]", MC + "barrel[facing=south,open=false]"
POT = MC + "decorated_pot[cracked=false,facing=south,waterlogged=false]"


def put(m, x, y, z, s):
    if m.get(x, y, z) == AIR:
        m.set(x, y, z, s)


def awning(colour, facing="south"):
    return f"{SU}awning_{colour}[bottom=true,facing={facing},slanted=true]"


def bed(m, x, y, z, facing="north", colour="red"):
    dx, dz = d.STEP[d.OPP[facing]]
    m.set(x, y, z, f"{MC}{colour}_bed[facing={facing},occupied=false,part=head]")
    m.set(x + dx, y, z + dz, f"{MC}{colour}_bed[facing={facing},occupied=false,part=foot]")


def door(m, x, y, z, facing="south", wood="dark_oak", hinge="left"):
    m.set(x, y, z, f"{MC}{wood}_door[facing={facing},half=lower,hinge={hinge},open=false,powered=false]")
    m.set(x, y + 1, z, f"{MC}{wood}_door[facing={facing},half=upper,hinge={hinge},open=false,powered=false]")


def sconce(m, x, y, z, facing):
    put(m, x, y, z, f"{SU}sconce_wall[facing={facing},lit=true]")


def couch(facing, colour="red"):
    return stairs("dark_oak", d.OPP[facing])


def painted(m, x0, z0, x1, z1, y0, y1, dado=RED, field=PLASTER, frieze=OCHRE, plinth=STONE):
    """Painted wall ring: stone foot, coloured dado, plaster, painted frieze."""
    for y in range(y0, y1 + 1):
        s = plinth if y == y0 else dado if y == y0 + 1 else frieze if y == y1 else field
        m.walls(x0, y, z0, x1, y, z1, s)


def mosaic(m, x0, z0, x1, z1, y=0, border=BLACK, field=MARBLE, dot=RED, heart=GOLD):
    """Mosaic: double border, field with a diagonal lattice, star in the middle."""
    cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e, r = min(x - x0, x1 - x, z - z0, z1 - z), abs(x - cx) + abs(z - cz)
            m.set(x, y, z, border if e == 0 else heart if r < 1.1 else dot if r < 2.6 else
                  field if (int(x - x0) + int(z - z0)) % 4 and (int(x - x0) - int(z - z0)) % 4 else MC + "polished_diorite")


def window(m, x, y, z, facing, h=2, hood=True, shutter=None, box=None):
    """Window with marble frame: sill with flower box, arched or gabled head."""
    dx, dz = d.STEP[facing]
    sx, sz = (1, 0) if dx == 0 else (0, 1)
    for i in range(h):
        m.set(x, y + i, z, PANE)
    if hood:
        put(m, x + dx, y + h, z + dz, o.panel("full", facing, "bottom", False, QUARTZ))     # thin marble hood
        m.set(x, y + h, z, stairs("quartz", d.OPP[facing], "top"))
    if box:
        put(m, x + dx, y - 1, z + dz, f"{SU}flower_box[face=wall,facing={facing}]")
    else:
        put(m, x + dx, y - 1, z + dz, o.panel("full", facing, "top", False, QUARTZ))
    if shutter:
        for s in (-1, 1):
            for i in range(h):
                put(m, x + dx + s * sx, y + i, z + dz + s * sz, d.trapdoor(shutter, facing, "top", True))


def cypress(m, x, z, h=6):
    m.set(x, 0, z, GRASS)
    for y in range(1, h + 1):
        m.set(x, y, z, CYPRESS)
    for y in range(2, h - 1):
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if y in (2, 3) and h > 5:
                put(m, x + dx, y, z + dz, CYPRESS)


def fountain(m, cx, cz, r=2, statue=True, y=1):
    """Round marble basin with a statue or a jet in the middle."""
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            q = math.hypot(x - cx, z - cz)
            if q > r + 0.3:
                continue
            rim = q > r - 0.7
            m.set(x, y - 1, z, MARBLE)
            m.set(x, y, z, MC + "quartz_bricks" if False else (slab("smooth_quartz") if rim else WATER))
    m.set(cx, y, cz, QUARTZ)
    if statue:
        m.set(cx, y + 1, cz, STATUE.format("south"))
    else:
        m.set(cx, y + 1, cz, o.post("up", "turned")); m.set(cx, y + 2, cz, slab("smooth_quartz"))


def pedestal(m, x, y, z, facing="south", gold=False):
    m.set(x, y, z, MC + "chiseled_quartz_block")
    m.set(x, y + 1, z, STATUE.format(facing) if not gold else o.pillar("full_pillar", GOLD, "blockypillar"))


def roses(m, x, z):
    m.set(x, 0, z, GRASS); m.set(x, 1, z, MC + "rose_bush[half=lower]"); m.set(x, 2, z, MC + "rose_bush[half=upper]")


def shop(m, x0, x1, zb, zf, y=1, trade=0, colour="red"):
    """Taberna behind the wall zf (south): marble counter with sunk jars, shelves, goods, awning."""
    goods = [(BARREL, JAR, SACK), (POT, URN, JAR), (SACK, MC + "hay_block[axis=y]", BARREL_S), (MC + "melon", MC + "pumpkin", SACK)][trade % 4]
    for x in range(x0, x1 + 1):
        for q in range(3):
            m.set(x, y + q, zf, None)
        m.set(x, y, zf, stairs("quartz", "north", "top") if x > x0 else None)      # one bay stays open as the way in
        put(m, x, y + 3, zf + 1, awning(colour if x % 2 else "white"))
        if x > x0:
            m.set(x, y + 1, zf, goods[(x + trade) % 3] if x % 2 else JAR)
    for i, x in enumerate(range(x0, x1 + 1)):
        put(m, x, y, zb, goods[i % 3]); put(m, x, y + 1, zb, goods[(i + 1) % 3] if i % 2 else AIR)
        put(m, x, y + 2, zb, f"{SU}item_shelf[facing=south]") if i % 2 == 0 else None
    m.set((x0 + x1) // 2, y + 3, (zb + zf) // 2, d.lantern())


# ============================================================================================================= domus
W, D, H = 19, 31, 5


def domus(level):
    m = Model(W, 24, D)
    x0, x1, z0, z1, cx = 1, 17, 1, 29, 9
    fz0 = 22
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(0, 0, 30, W - 1, 0, 30, MC + "polished_andesite")
    front(m, level, x0, x1, fz0, z1, cx)
    if level <= 2:
        kitchen_yard(m, level, x0, x1, z0, fz0, cx)
        o.hipped(m, x0, fz0, x1, z1, H + 1)
        return m
    atrium(m, level, x0, x1, 13, fz0, cx)
    hole = (cx - 2, 15, cx + 2, 19)
    if level <= 4:
        back_wall(m, x0, x1, 13, cx)
        garden_court(m, level, x0, x1, z0, 13, cx)
        if level == 3:
            o.hipped(m, x0, 13, x1, z1, H + 1, holes=[hole])
        else:
            o.shed(m, x0 - 1, 12, x1 + 1, 12, H + 1, "south")
            roof_atrium(m, x0, x1, 12, fz0, hole)
            upper(m, level, x0, x1, fz0, z1, cx)
        return m
    peristyle(m, x0, x1, z0, 13, cx)
    roof_atrium(m, x0, x1, 0, fz0, hole, extra=[(5, 4, 13, 10)])
    upper(m, level, x0, x1, fz0, z1, cx)
    return m


def cornice(m, x0, z0, x1, z1, y, sides="nswe"):
    d.cornice(m, x0, z0, x1, z1, y)


def front(m, level, x0, x1, fz0, z1, cx):
    """Street front: two shops, columned porch, painted walls between pilasters."""
    m.fill(x0, 0, fz0, x1, 0, z1, MC + "polished_andesite")
    painted(m, x0, fz0, x1, z1, 1, H - 1)
    m.walls(x0, H, fz0, x1, H, z1, QUARTZ)
    d.plinth_step(m, x0, fz0, x1, z1, 0)
    m.fill(0, 0, 30, W - 1, 0, 30, MC + "polished_andesite")
    marble = PORPHYRY if level >= 3 else QUARTZ
    for x in (x0, 6, 12, x1):
        o.shaft(m, x, z1, 1, H - 1, marble, QUARTZ, "squarepillar")
    for x in (x0, x1):
        o.shaft(m, x, fz0, 1, H - 1, marble, QUARTZ, "squarepillar")
        for z in (24, 27):
            window(m, x, 2, z, "west" if x == x0 else "east", shutter="spruce" if level < 4 else "dark_oak", box=level >= 2)
    # inner walls: shops left and right, passage in the middle
    for xw in (6, 12):
        for z in range(fz0 + 1, z1):
            for y in range(1, H):
                m.set(xw, y, z, STONE if y == 1 else RED if y in (2,) else PLASTER if y < H - 1 else OCHRE)
    mosaic(m, 7, fz0 + 1, 11, z1 - 1, heart=RED if level < 3 else GOLD, dot=PORPHYRY)
    shop(m, 2, 5, fz0 + 2, z1, trade=level, colour="red"); shop(m, 13, 16, fz0 + 2, z1, trade=level + 1, colour="yellow" if level < 4 else "purple")
    for x in range(x0 + 1, 6):
        for y in range(1, H):
            m.set(x, y, fz0 + 1, WOOD if y < 4 else PLASTER)
            m.set(x + 11, y, fz0 + 1, WOOD if y < 4 else PLASTER)
    # entrance: door between pilasters, porch with columns and a small pediment
    m.set(cx, 1, z1, None); door(m, cx, 1, z1)
    for s in (-1, 1):
        o.shaft(m, cx + s, z1, 1, 3, marble, GOLD if level == 5 else QUARTZ, "squarepillar")
        o.shaft(m, cx + 2 * s, z1 + 1, 1, 4, marble, GOLD if level == 5 else QUARTZ)
        sconce(m, cx + s, 3, z1 + 1, "south")
    m.set(cx, 3, z1, MC + "chiseled_quartz_block")
    m.fill(cx - 2, H, z1 + 1, cx + 2, H, z1 + 1, QUARTZ)
    for x, s in ((cx - 3, None), (cx + 3, None)):
        put(m, x, H, z1 + 1, stairs("quartz", "east" if x < cx else "west", "top"))
    cornice(m, x0, fz0, x1, z1, H)
    m.fill(cx - 2, H, z1 + 1, cx + 2, H, z1 + 1, QUARTZ)
    m.set(cx, H - 1, 26, d.lantern()); m.set(cx, H, 26, d.lantern()) if False else None
    m.fill(x0 + 1, H, fz0 + 1, x1 - 1, H, z1 - 1, WOOD)
    # way into the house
    if level <= 2:
        door(m, cx, 1, fz0, "north"); m.set(cx, 3, fz0, MC + "chiseled_quartz_block")
        furnish_small(m, level)
    m.set(7, 1, 23, URN); m.set(11, 1, 23, URN)


def furnish_small(m, level):
    """The family of a small house lives behind the right-hand shop."""
    pass


def back_wall(m, x0, x1, z, cx):
    door(m, cx, 1, z, "north"); m.set(cx, 3, z, MC + "chiseled_quartz_block")
    for x in (4, 14):
        window(m, x, 2, z, "north", shutter="spruce")


def kitchen_yard(m, level, x0, x1, z0, fz0, cx):
    """Walled yard: rooms along one side, vegetables, fig tree, well; from level 2 a vine arbour on columns."""
    for x in range(x0, x1 + 1):
        for z in range(z0, fz0):
            if x in (x0, x1) or z == z0:
                m.set(x, 1, z, STONE); m.set(x, 2, z, PLASTER if level > 1 else MC + "mud_bricks"); m.set(x, 3, z, slab("brick"))
    for z in range(z0 + 2, fz0):
        m.set(cx, 0, z, MC + "gravel")
    # wing with kitchen and bedroom
    a, b = 13, fz0
    m.fill(11, 0, a, x1, 0, b - 1, MC + "packed_mud" if level == 1 else MC + "bricks")
    for x in range(11, x1 + 1):
        for y in range(1, 4):
            m.set(x, y, a, STONE if y == 1 else PLASTER)
    for z in range(a, b):
        for y in range(1, 4):
            m.set(11, y, z, STONE if y == 1 else RED if y == 2 and level == 2 else PLASTER); m.set(x1, y, z, STONE if y == 1 else PLASTER)
    for x in range(11, x1 + 1):
        for y in range(1, 4):
            m.set(x, y, 17, PLASTER if y > 1 else STONE)
    door(m, 11, 1, 15, "west", "spruce"); door(m, 11, 1, 19, "west", "spruce")
    window(m, x1, 2, 15, "east"); window(m, x1, 2, 20, "east")
    bed(m, 16, 1, 14, "north", "red"); bed(m, 14, 1, 14, "north", "white"); m.set(15, 1, 14, MC + "chest[facing=south,type=single,waterlogged=false]"); m.set(12, 1, 14, POT)
    m.set(16, 1, 21, MC + "furnace[facing=west,lit=true]"); m.set(16, 1, 20, MC + "smoker[facing=west,lit=true]"); m.set(16, 1, 18, BARREL); m.set(15, 1, 18, SACK); m.set(13, 1, 21, MC + "water_cauldron[level=3]"); m.set(12, 1, 21, JAR)
    m.set(14, 1, 19, d.fence("spruce")); m.set(14, 2, 19, MC + "spruce_pressure_plate[powered=false]"); m.set(13, 1, 19, stairs("spruce", "west"))
    m.set(14, 3, 15, d.lantern()); m.set(14, 3, 20, d.lantern())
    o.shed(m, 10, a - 1, x1 + 1, b - 1, 4, "east")
    for x in range(12, x1 + 1):                                        # wall above the shed's low side
        for z in (a,):
            for y in range(4, 4 + (x - 10) // 2):
                put(m, x, y, z, PLASTER)
    for z in range(a, b):
        for y in range(4, 7):
            put(m, x1, y, z, PLASTER)
    # vegetables, tree, well
    for z in range(4, 12, 3):
        for x in range(2, 8):
            m.set(x, 0, z, MC + "farmland[moisture=7]"); m.set(x, 0, z + 1, MC + "farmland[moisture=7]" if x != 5 else WATER)
            m.set(x, 1, z, MC + ["wheat[age=7]", "carrots[age=7]", "beetroots[age=3]"][(z // 3) % 3])
            if x != 5:
                m.set(x, 1, z + 1, MC + ["carrots[age=7]", "wheat[age=7]", "potatoes[age=7]"][(z // 3) % 3])
    for y in (1, 2, 3):
        m.set(14, y, 7, MC + "oak_log[axis=y]")
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for y in (4, 5):
                if abs(dx) + abs(dz) < 4 - (y - 4):
                    put(m, 14 + dx, y, 7 + dz, LEAF if (dx * 3 + dz + y) % 5 else MC + "flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]")
    fountain(m, 5, 16, 1, statue=False)
    if level == 2:                                                     # arbour over the path
        for z in (13, 17, 21):
            for x in (3, 7):
                o.shaft(m, x, z, 1, 3, QUARTZ)
        for x in range(2, 9):
            for z in range(13, 22):
                if x in (3, 7) or z % 2:
                    m.set(x, 4, z, d.trapdoor("spruce", "north", "bottom"))
                if (x * 5 + z * 3) % 4:
                    m.set(x, 5, z, LEAF)
        m.set(5, 1, 20, d.fence("spruce")); m.set(5, 2, 20, MC + "spruce_pressure_plate[powered=false]"); m.set(4, 1, 20, stairs("spruce", "west")); m.set(6, 1, 20, stairs("spruce", "east"))
        pedestal(m, 9, 1, 3)
        for x in (8, 10):
            roses(m, x, 3)


def atrium(m, level, x0, x1, az0, fz0, cx):
    """Hall with the rain basin: coloured columns, frescoes, bedrooms on both sides, house shrine."""
    m.fill(x0, 0, az0, x1, 0, fz0, MC + "polished_andesite")
    painted(m, x0, az0, x1, fz0, 1, H - 1); m.walls(x0, H, az0, x1, H, fz0, QUARTZ)
    d.plinth_step(m, x0, az0, x1, fz0 - 1, 0)
    for z in range(az0, fz0 + 1):
        m.set(x0, 0, z, MC + "polished_andesite"); m.set(x1, 0, z, MC + "polished_andesite")
    for z in (15, 19):
        window(m, x0, 2, z, "west", shutter="spruce", box=True); window(m, x1, 2, z, "east", shutter="spruce", box=True)
    mosaic(m, 5, az0 + 1, 13, fz0 - 1, heart=MARBLE, dot=PORPHYRY)
    # passage to the front, framed
    for x in (8, 9, 10):
        for y in (1, 2, 3):
            m.set(x, y, fz0, None)
    for x in (7, 11):
        o.shaft(m, x, fz0, 1, 4, PORPHYRY, QUARTZ, "squarepillar")
    m.set(8, 3, fz0, stairs("quartz", "west", "top")); m.set(10, 3, fz0, stairs("quartz", "east", "top")); m.set(9, 4, fz0, MC + "chiseled_quartz_block")
    # impluvium
    for x in range(cx - 2, cx + 3):
        for z in range(15, 20):
            e = min(x - cx + 2, cx + 2 - x, z - 15, 19 - z)
            m.set(x, 0, z, MARBLE if e == 0 else WATER)
            if e == 0:
                m.set(x, 1, z, slab("smooth_quartz"))
            else:
                m.set(x, -1, z, MARBLE)
    m.set(cx, 0, 17, QUARTZ); m.set(cx, 1, 17, STATUE.format("south") if level > 3 else o.post("up", "turned"))
    for x in (cx - 3, cx + 3):
        for z in (14, 20):
            o.shaft(m, x, z, 1, H, PORPHYRY if level < 5 else MC + "polished_blackstone", QUARTZ if level < 5 else GOLD)
    # bedrooms
    for xw in (4, 14):
        for z in range(az0 + 1, fz0):
            for y in range(1, H + 1):
                m.set(xw, y, z, STONE if y == 1 else RED if y == 2 else OCHRE if y == H else (PLASTER if (z % 4) else RED))
        s = 1 if xw == 4 else -1
        for z in (15, 20):
            m.set(xw, 1, z, None); door(m, xw, 1, z, "west" if s > 0 else "east", "spruce")
        for z in range(az0 + 1, fz0):
            sconce(m, xw + s, 3, z, "east" if s > 0 else "west") if z == 17 else None
        xa, xb = (2, 3) if s > 0 else (16, 15)
        for x in (xa, xb):
            for y in range(1, H + 1):
                m.set(x, y, 17, OCHRE if y == H else PLASTER)
        bed(m, xa, 1, az0 + 1, "north", "red" if s > 0 else "blue"); m.set(xb, 1, az0 + 1, MC + "chest[facing=south,type=single,waterlogged=false]")
        bed(m, xa, 1, 18, "north", "yellow"); m.set(xb, 1, 18, POT); m.set(xb, 1, 21, MC + "bookshelf"); m.set(xb, 2, 21, SU + "book_pile[books=3,waterlogged=false]"); m.set(xa, 1, 21, SACK if s > 0 else MC + "loom[facing=north]")
        m.set(xb, H, 15, d.lantern()); m.set(xb, H, 20, d.lantern())
    # house shrine on the right of the passage, treasure chest on the left
    m.set(12, 1, 21, QUARTZ); m.set(12, 2, 21, MC + "candle[candles=3,lit=true,waterlogged=false]"); m.set(12, 3, 21, GOLD if level > 3 else MC + "chiseled_quartz_block")
    m.set(6, 1, 21, MC + "chest[facing=north,type=single,waterlogged=false]")
    for x, z in ((6, 18), (12, 16)):
        m.set(x, 1, z, URN)
    cornice(m, x0, az0, x1, fz0 + 2, H)


def roof_atrium(m, x0, x1, z0, fz0, hole, extra=()):
    """Roof over the one-storey part of the house; it leans against the upper floor of the front."""
    holes = [hole, *extra]
    cells = {}
    za = max(z0, 0)
    for x in range(x0 - 1, x1 + 2):
        for z in range(za, fz0):
            if any(h[0] <= x <= h[2] and h[1] <= z <= h[3] for h in holes):
                continue
            dd = min(x - x0 + 1, x1 + 1 - x, z - za)
            for h in holes:
                dd = min(dd, max(h[0] - x, x - h[2], h[1] - z, z - h[3]) - 1)
            cells[(x, z)] = dd
    o.tiles(m, cells, H + 1)


def upper(m, level, x0, x1, fz0, z1, cx):
    """Upper floor of the front with a loggia over the street."""
    y0, y1 = H + 1, H + 4
    m.fill(x0, H, fz0, x1, H, z1, QUARTZ); m.fill(x0 + 1, H, fz0 + 1, x1 - 1, H, z1 - 1, WOOD)
    m.fill(x0 + 1, y0, fz0 + 1, x1 - 1, y1, z1 - 1, None)
    for y in range(y0, y1 + 1):
        s = RED if y == y0 else OCHRE if y == y1 else PLASTER
        m.walls(x0, y, fz0, x1, y, z1, s)
    # loggia: columns, balustrade, painted back wall with doors
    for x in range(x0 + 1, x1):
        for y in range(y0, y1 + 1):
            m.set(x, y, z1, None)
            m.set(x, y, z1 - 2, STONE if y == y0 and False else RED if y == y0 else OCHRE if y == y1 else PLASTER)
        m.set(x, y1, z1, QUARTZ)
        m.set(x, y0, z1, o.post("up", "turned"))
    for x in range(x0, x1 + 1, 2):
        o.shaft(m, x, z1, y0, y1 - 1, PORPHYRY if x not in (x0, x1) else QUARTZ, GOLD if level == 5 else QUARTZ, "blockypillar" if x not in (x0, x1) else "squarepillar")
    m.walls(x0, y1, z1, x1, y1, z1, QUARTZ)
    for x in range(x0 + 1, x1):                                        # painted frieze with marble medallions
        m.set(x, y1, z1, RED)
        m.set(x, y1, z1 + 1, o.panel("roundel" if x % 2 else "slot", "south", mat=GOLD if level == 5 and x % 2 else QUARTZ))
    for x in (4, 9, 14):
        door(m, x, y0, z1 - 2, "south", "spruce")
    for x in (6, 12):
        m.set(x, y0 + 1, z1 - 2, PANE)
        sconce(m, x + 1, y0 + 2, z1 - 1, "south")
    for x in (2, 16):
        m.set(x, y0, z1 - 1, URN)
    for z in (24, 26):
        window(m, x0, y0 + 1, z, "west", h=2, shutter="dark_oak", box=True); window(m, x1, y0 + 1, z, "east", h=2, shutter="dark_oak", box=True)
    for x in (4, 9, 14):
        window(m, x, y0 + 1, fz0, "north", h=2, hood=False)
    # rooms: bedroom, dining room, study
    for xw in (6, 12):
        for z in range(fz0 + 1, z1 - 2):
            for y in range(y0, y1 + 1):
                m.set(xw, y, z, RED if y == y0 else OCHRE if y == y1 else PLASTER)
        door(m, xw, y0, 25, "east", "spruce")
    bed(m, 2, y0, 23, "north", "purple" if level == 5 else "red"); bed(m, 3, y0, 23, "north", "purple" if level == 5 else "red"); m.set(5, y0, 23, MC + "chest[facing=south,type=single,waterlogged=false]"); m.set(4, y0, 23, POT)
    for x in (8, 9, 10):
        m.set(x, y0, 23, couch("south")); m.set(x, y0, 25, MC + ("red_carpet" if x != 9 else "yellow_carpet"))
    m.set(7, y0, 24, couch("east")); m.set(11, y0, 24, couch("west")); m.set(9, y0, 24, o.post("up", "heavy")); m.set(9, y0 + 1, 24, SU + "goblet") if False else m.set(9, y0 + 1, 24, MC + "light_weighted_pressure_plate[power=0]")
    for z in (23, 24):
        m.set(16, y0, z, MC + "bookshelf"); m.set(16, y0 + 1, z, MC + "bookshelf")
    m.set(13, y0, 23, MC + "lectern[facing=south,has_book=false,powered=false]"); m.set(14, y0, 24, stairs("dark_oak", "south")); m.set(15, y0, 23, SU + "globe") if level == 5 else None
    for x in (4, 9, 14):
        m.set(x, y1, 25, d.lantern())
    for y in range(1, y0):                                             # ladder behind the left shop
        m.set(2, y, fz0 + 1, WOOD) if False else None
    m.set(11, H, 23, None)
    for y in range(1, H + 1):
        m.set(11, y, 23, MC + "ladder[facing=south,waterlogged=false]")
        if m.get(11, y, 22) in (AIR,):
            m.set(11, y, 22, PLASTER)
    m.set(11, 1, 22, PORPHYRY) if False else None
    cornice(m, x0, fz0, x1, z1, y1 + 1)
    m.walls(x0, y1 + 1, fz0, x1, y1 + 1, z1, QUARTZ)
    m.fill(x0 + 1, y1 + 1, fz0 + 1, x1 - 1, y1 + 1, z1 - 1, WOOD)
    top = o.hipped(m, x0, fz0, x1, z1, y1 + 2)
    # small pediment over the entrance, on the edge of the roof
    if level == 5:
        for x in (x0, x1):
            m.set(x, y1 + 3, z1, o.post("up", "pinched", GOLD)) if m.get(x, y1 + 3, z1) == AIR else None


def garden_court(m, level, x0, x1, z0, za, cx):
    """Walled garden behind the atrium."""
    for x in range(x0, x1 + 1):
        for z in range(z0, za):
            if x in (x0, x1) or z == z0:
                m.set(x, 1, z, STONE); m.set(x, 2, z, RED); m.set(x, 3, z, PLASTER); m.set(x, 4, z, slab("brick"))
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, za):
            if x == cx or z == 7:
                m.set(x, 0, z, MC + "gravel")
    fountain(m, cx, 7, 2, statue=level == 4)
    for x in (3, 15):
        for z in (3, 11):
            cypress(m, x, z, 6)
    for x in (6, 12):
        for z in (3, 11):
            roses(m, x, z)
    if level == 3:
        for z in (4, 10):
            for x in (3, 4, 5, 13, 14, 15):
                put(m, x, 1, z, MC + ["poppy", "dandelion", "azure_bluet"][x % 3])
        m.set(cx - 1, 1, 2, stairs("quartz", "south")); m.set(cx, 1, 2, stairs("quartz", "south")); m.set(cx + 1, 1, 2, stairs("quartz", "south"))
    else:                                                              # columns along the back, statues between them
        m.fill(x0 + 1, 0, 2, x1 - 1, 0, 3, MC + "polished_andesite")
        for x in range(3, 17, 3):
            o.shaft(m, x, 3, 1, 4, QUARTZ)
        for x in (3, 15):
            m.set(x, 0, 3, MC + "polished_andesite")
        o.shed(m, x0, z0 - 1, x1, 4, 5, "south") if False else None
        for x in range(x0, x1 + 1):
            m.set(x, 5, 3, QUARTZ); m.set(x, 4, 1, PLASTER); m.set(x, 5, 1, PLASTER)
        for z in (0, 1, 2, 3, 4):
            for x in range(x0 - 1, x1 + 2):
                m.set(x, 6 + (4 - z) // 2, z, o.shingle("north", "bottom", "straight", kind="shingle_flat_lower" if (4 - z) % 2 == 0 else "shingle_flat")) if z > 0 else None
        for x in range(x0, x1 + 1):
            put(m, x, 6, 1, PLASTER)
        for x in (4, 7, 11, 14):
            pedestal(m, x, 1, 2)
        m.set(cx, 1, 2, QUARTZ); m.set(cx, 2, 2, GOLD); m.set(cx - 1, 1, 2, stairs("quartz", "south")); m.set(cx + 1, 1, 2, stairs("quartz", "south"))
        for x in (5, 13):
            m.set(x, 4, 2, d.lantern()); m.set(x, 5, 2, QUARTZ)


def peristyle(m, x0, x1, z0, za, cx):
    """Level 5: garden with a colonnade on all sides, summer dining room at the back."""
    m.fill(x0, 0, z0, x1, 0, za - 1, MARBLE)
    painted(m, x0, z0, x1, za, 1, H - 1); m.walls(x0, H, z0, x1, H, za, QUARTZ)
    m.fill(x0 + 1, 1, z0 + 1, x1 - 1, H, za - 1, None)
    d.plinth_step(m, x0, z0, x1, za, 0)
    # wide opening to the atrium between columns
    for x in range(7, 12):
        for y in range(1, 5):
            m.set(x, y, za, None)
    for x in (7, 11):
        o.shaft(m, x, za, 1, 4, MC + "polished_blackstone", GOLD, "squarepillar")
    m.fill(7, H, za, 11, H, za, QUARTZ)
    gx0, gz0, gx1, gz1 = 5, 4, 13, 10
    for x in range(gx0, gx1 + 1):
        for z in range(gz0, gz1 + 1):
            m.set(x, 0, z, GRASS if x != cx and z != 7 else MC + "gravel")
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, za):
            if not (gx0 <= x <= gx1 and gz0 <= z <= gz1) and (x + z) % 2:
                m.set(x, 0, z, MC + "polished_diorite")
    for x in range(gx0 - 1, gx1 + 2, 2):
        o.shaft(m, x, gz0 - 1, 1, H - 1, QUARTZ, GOLD); o.shaft(m, x, gz1 + 1, 1, H - 1, QUARTZ, GOLD)
    for z in range(gz0 + 1, gz1 + 1, 2):
        o.shaft(m, gx0 - 1, z, 1, H - 1, QUARTZ, GOLD); o.shaft(m, gx1 + 1, z, 1, H - 1, QUARTZ, GOLD)
    m.walls(gx0 - 1, H, gz0 - 1, gx1 + 1, H, gz1 + 1, QUARTZ)
    fountain(m, cx, 7, 2)
    for x in (gx0 + 1, gx1 - 1):
        for z in (gz0 + 1, gz1 - 1):
            cypress(m, x, z, 5)
    for x in (gx0, gx1):
        roses(m, x, 7) if False else None
        for z in (gz0, gz1):
            m.set(x, 1, z, MC + "azalea" if (x + z) % 2 else MC + "flowering_azalea")
    for x in (7, 11):
        for z in (gz0, gz1):
            roses(m, x, z)
    # niches with statues between the painted fields, sconces
    for z in (4, 7, 10):
        pedestal(m, x0 + 1, 1, z, "east"); pedestal(m, x1 - 1, 1, z, "west")
        m.set(x0, 3, z, RED); m.set(x1, 3, z, RED)
    for z in (5, 9):
        sconce(m, x0 + 1, 3, z, "east"); sconce(m, x1 - 1, 3, z, "west")
    # summer triclinium: three couches round a marble table, trellis of gold above
    for x in range(cx - 1, cx + 2):
        m.set(x, 1, 2, couch("south"))
    m.set(cx - 2, 1, 2, stairs("dark_oak", "north", shape="straight")); m.set(cx + 2, 1, 2, stairs("dark_oak", "north"))
    for x in (cx - 3, cx + 3):
        m.set(x, 1, 2, URN)
    for x in range(cx - 2, cx + 3):
        m.set(x, 3, 1, OCHRE if x % 2 else BLACK)
    m.set(cx, 3, 1, GOLD)
    cornice(m, x0, z0, x1, za + 2, H)
    for z in range(za, za + 4):
        for x in (x0 - 1, x1 + 1):
            pass


# ============================================================================================================ insula
IW, G, FH = 17, 5, 4


def insula(level):
    """Tenement after the brick houses of Ostia: arcaded shops, balconies on consoles, flats round a light well."""
    floors = {1: 2, 2: 3, 3: 3, 4: 4, 5: 5}[level]
    m = Model(IW, G + floors * FH + 14, IW)
    x0, z0, x1, z1, cx = 1, 1, 15, 15, 8
    well = floors >= 3
    m.fill(0, 0, 0, IW - 1, 0, IW - 1, MC + "polished_andesite"); m.fill(x0, 0, z0, x1, 0, z1, MC + "smooth_stone")
    # ground floor: brick piers, travertine arches
    m.walls(x0, 1, z0, x1, G - 1, z1, BRICK); m.walls(x0, 1, z0, x1, 1, z1, STONE); m.walls(x0, G, z0, x1, G, z1, TRAVERTINE)
    for a, t, col in ((2, level, "red"), (12, level + 1, "green")):
        shop(m, a, a + 2, 11, z1, trade=t, colour=col)
        m.set(a, 3, z1, stairs("smooth_sandstone", "west", "top")); m.set(a + 2, 3, z1, stairs("smooth_sandstone", "east", "top"))
        m.set(a + 1, 4, z1, MC + "chiseled_sandstone")
        for x in range(a, a + 3):
            put(m, x, 4, z1 + 1, awning(col if x % 2 else "white")); m.set(x, 4, z1 + 1, awning(col if x % 2 else "white"))
            m.set(x, 3, 10, WOOD)
        m.fill(a - 1 if a > 2 else a, 1, 10, a + 2, G - 1, 10, BRICK)
    for x in (x0, 5, 11, x1):
        o.shaft(m, x, z1, 1, G - 1, BRICK, TRAVERTINE, "squarepillar")
    for z in range(z0, z1, 1):
        pass
    for z in (3, 7, 11):
        for x, f in ((x0, "west"), (x1, "east")):
            window(m, x, 2, z, f, shutter="spruce" if z != 11 else None)
    for x in (4, 8, 12):
        window(m, x, 2, z0, "north", shutter="spruce")
    # entrance with a small pediment
    m.fill(7, 1, z1, 9, 3, z1, None)
    door(m, cx, 1, z1, wood="dark_oak")
    for s in (-1, 1):
        o.shaft(m, cx + s, z1, 1, 3, PORPHYRY, QUARTZ, "squarepillar"); o.shaft(m, cx + 2 * s, z1 + 1, 1, 3, QUARTZ if level < 4 else PORPHYRY, QUARTZ)
        sconce(m, cx + s, 2, z1 + 1, "south")
    m.set(cx, 3, z1, MC + "chiseled_quartz_block"); m.fill(cx - 1, 4, z1, cx + 1, 4, z1, OCHRE)
    m.fill(cx - 2, 4, z1 + 1, cx + 2, 4, z1 + 1, QUARTZ)
    # hall
    mosaic(m, 6, 10, 10, z1 - 1, heart=PORPHYRY, dot=GRANITE)
    for xw in (5, 11):
        m.fill(xw, 1, 10, xw, G - 1, z1 - 1, PLASTER); m.fill(xw, 1, 10, xw, 1, z1 - 1, STONE); m.fill(xw, 2, 10, xw, 2, z1 - 1, RED)
    m.set(cx, G - 1, 12, d.lantern())
    m.fill(x0 + 1, G, z0 + 1, x1 - 1, G, z1 - 1, WOOD)
    walls = [BRICK, MC + "orange_terracotta", PLASTER, OCHRE, PLASTER]
    for f in range(1, floors):
        storey(m, f, floors, level, G + (f - 1) * FH, walls[(f - 1) % 5], x0, z0, x1, z1, cx)
    top = G + (floors - 1) * FH
    if well:
        light_well(m, top, cx)
    flats(m, floors, level, x0, z0, x1, z1, cx, well)
    m.walls(x0, top, z0, x1, top, z1, TRAVERTINE)
    d.cornice(m, x0, z0, x1, z1, top, block="sandstone")
    holes = [(6, 5, 10, 8)] if well else []
    o.hipped(m, x0, z0, x1, z1, top + 1, holes=holes)
    if level == 5:                                                     # roof garden over the south-west corner
        roof_garden(m, top + 1, x0, z1)
    else:
        for x, z in ((4, 4),):
            y = top + 2
            for q in range(y, y + 3):
                m.set(x, q, z, BRICK)
            m.set(x, y + 3, z, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    return m


def storey(m, f, floors, level, y, wall_, x0, z0, x1, z1, cx):
    """Upper floor f; y = its floor beam."""
    a, b = y + 1, y + FH - 1
    m.walls(x0, a, z0, x1, b, z1, wall_)
    last = f == floors - 1
    if last and level >= 2:                                            # light top floor of timber and plaster
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    n = x - x0 if z in (z0, z1) else z - z0
                    corner = x in (x0, x1) and z in (z0, z1)
                    for q in range(a, b + 1):
                        m.set(x, q, z, MC + "stripped_spruce_log[axis=y]" if corner or n % 4 == 0 else SU + "daub")
    m.walls(x0, y + FH, z0, x1, y + FH, z1, TRAVERTINE if not last else TRAVERTINE)
    m.fill(x0 + 1, y + FH, z0 + 1, x1 - 1, y + FH, z1 - 1, WOOD)
    if not last:
        for x, z in ((x0, z0), (x1, z0), (x0, z1), (x1, z1)):
            o.shaft(m, x, z, a, b, BRICK if wall_ != BRICK else TRAVERTINE, TRAVERTINE, "squarepillar")
    for x in (3, 6, 10, 13):
        window(m, x, a, z0, "north", shutter="spruce", hood=not last, box=(x + f) % 2 == 0)
    for z in (3, 6, 10, 13):
        window(m, x0, a, z, "west", shutter="spruce", hood=not last, box=(z + f) % 3 == 0)
        window(m, x1, a, z, "east", shutter="spruce", hood=not last, box=(z + f) % 3 == 1)
    if f == 1:                                                         # balcony along the whole front, on consoles
        for x in range(x0, x1 + 1):
            m.set(x, y, z1 + 1, slab("smooth_sandstone", "top"))
            if x % 2:
                m.set(x, y - 1, z1 + 1, stairs("sandstone", "north", "top")) if m.get(x, y - 1, z1 + 1) == AIR else None
            m.set(x, a, z1 + 1, o.post("up", "turned", TRAVERTINE) if x not in (x0, x1, 5, 11) else TRAVERTINE)
        for x in (3, 13):
            m.set(x, a, z1, None); door(m, x, a, z1, wood="spruce")
        for x in (5, 11):
            window(m, x, a, z1, "south", hood=True)
            m.set(x, a - 0, z1 + 1, TRAVERTINE)
        loggia(m, a, b, z1, cx, PORPHYRY)
        for x in (x0, 5, 11, x1):
            m.set(x, a + 1, z1 + 1, MC + "potted_" + ["red_tulip", "fern", "azalea_bush", "poppy"][x % 4])
    elif f % 2 == 0 and not last or (last and level in (1,)):
        for x in (3, 5, 11, 13):
            window(m, x, a, z1, "south", shutter="dark_oak" if x in (3, 13) else None, box=True, hood=not last)
        for x in (cx - 1, cx, cx + 1):                                 # small balcony in the middle
            m.set(x, y, z1 + 1, slab("spruce", "top")); m.set(x, a, z1 + 1, d.fence("spruce", east=x < cx + 1, west=x > cx - 1))
        m.set(cx, a, z1, None); door(m, cx, a, z1, wood="spruce")
        for x in (cx - 1, cx, cx + 1):
            put(m, x, b, z1 + 1, awning("yellow" if x % 2 else "white"))
    else:                                                              # row of windows under a continuous sill
        for x in (3, 5, 11, 13):
            window(m, x, a, z1, "south", shutter="spruce" if x in (3, 13) else None, box=x in (5, 11), hood=not last)
        loggia(m, a, b, z1, cx, OCHRE if not last else MC + "stripped_spruce_log")


def loggia(m, a, b, z1, cx, mat):
    """Open gallery of three bays in the middle of the front."""
    for x in range(cx - 2, cx + 3):
        for q in range(a, b + 1):
            m.set(x, q, z1, None)
            m.set(x, q, z1 - 2, PLASTER if q > a else RED)
        m.set(x, a, z1, o.post("up", "turned", TRAVERTINE)); m.set(x, b, z1, TRAVERTINE)
    for x in (cx - 2, cx, cx + 2):
        o.shaft(m, x, z1, a, b - 1, mat, TRAVERTINE)
    for x in (cx - 3, cx + 3):
        for q in range(a, b + 1):
            m.set(x, q, z1 - 1, PLASTER)
    door(m, cx, a, z1 - 2, "south", "spruce")
    m.set(cx - 2, a, z1 - 1, URN); m.set(cx + 1, b, z1 - 1, d.lantern())


def light_well(m, top, cx):
    """Court of the big houses: open to the sky, galleries on every floor, cistern below."""
    for x in range(5, 12):
        for z in range(4, 10):
            edge = x in (5, 11) or z in (4, 9)
            for y in range(1, top + 1):
                if not edge:
                    m.set(x, y, z, None)
                else:
                    m.set(x, y, z, STONE if y == 1 else RED if y == 2 else PLASTER)
            if not edge:
                m.set(x, 0, z, MC + "polished_diorite" if (x + z) % 2 else MARBLE)
    for y in range(G, top, FH):
        for x in range(6, 11):
            m.set(x, y, 5, slab("spruce", "top")); m.set(x, y + 1, 5, d.fence("spruce", east=x < 10, west=x > 6))
        for x in (7, 9):
            m.set(x, y + 2, 4, PANE); m.set(x, y + 3, 4, None) if False else None
        m.set(cx, y + 2, 9, PANE)
        for z in (6, 7):
            m.set(5, y + 2, z, PANE); m.set(11, y + 2, z, PANE)
    door(m, cx, 1, 9, "south", "spruce"); m.set(cx, 3, 9, MC + "chiseled_quartz_block")
    door(m, cx, 1, 4, "south", "spruce"); m.set(cx, 3, 4, MC + "chiseled_quartz_block")     # to the back rooms and the ladder
    m.set(cx, 1, 6, MC + "water_cauldron[level=3]"); m.set(cx, 0, 6, STONE)
    for x in (6, 10):
        m.set(x, 1, 5, MC + "potted_azalea_bush"); m.set(x, 1, 8, POT)


def flats(m, floors, level, x0, z0, x1, z1, cx, well):
    """Beds, chests and tables on every floor, a ladder in the back corner."""
    for f in range(0, floors):
        y = 1 if f == 0 else G + (f - 1) * FH + 1
        if f > 0:
            for x, z, c in ((2, 2, "red"), (14, 2, "blue"), (2, 12, "yellow"), (14, 12, "white")):
                bed(m, x, y, z, "north", c)
                sx = 1 if x == 2 else -1
                put(m, x + sx, y, z, MC + "chest[facing=south,type=single,waterlogged=false]")
            for x in (3, 13):
                put(m, x, y, 8, d.fence("spruce")); put(m, x, y + 1, 8, MC + "spruce_pressure_plate[powered=false]"); put(m, x, y, 9, stairs("spruce", "south"))
                put(m, x, y, 5, [BARREL, POT, SACK, MC + "loom[facing=south]", URN][(f + x) % 5]); put(m, x, y + FH - 2, 7, d.lantern())
            if not well:
                for q in range(y, y + FH - 1):
                    m.fill(x0 + 1, q, 9, x1 - 1, q, 9, PLASTER)
                door(m, 5, y, 9, "south", "spruce"); m.set(8, y, 4, MC + "smoker[facing=south,lit=true]"); m.set(9, y, 4, MC + "water_cauldron[level=2]")
        else:
            for x in (3, 13):
                put(m, x, y, 4, BARREL); put(m, x, y, 5, SACK); put(m, x, y + 2, 5, d.lantern()) if False else None
        for q in range(y, y + (G if f == 0 else FH)):
            if f < floors - 1:
                m.set(cx - 5 + 1, q, 2, MC + "ladder[facing=south,waterlogged=false]")
                if m.get(cx - 5 + 1, q, 1) == PANE:
                    m.set(cx - 5 + 1, q, 1, BRICK)


def roof_garden(m, y, x0, z1):
    """Altana: flat terrace with a vine arbour on the corner of the roof."""
    for x in range(x0, x0 + 5):
        for z in range(z1 - 4, z1 + 1):
            for q in range(y, y + 8):
                m.set(x, q, z, None)
            m.set(x, y, z, WOOD if min(x - x0, x0 + 4 - x, z - z1 + 4, z1 - z) else TRAVERTINE)
            if x == x0 or z == z1:
                m.set(x, y + 1, z, o.post("up", "turned", TRAVERTINE))
            elif x == x0 + 4 or z == z1 - 4:
                m.set(x, y + 1, z, PLASTER); m.set(x, y + 2, z, PLASTER)
    for x, z in ((x0, z1), (x0 + 4, z1), (x0, z1 - 4), (x0 + 4, z1 - 4)):
        o.shaft(m, x, z, y + 1, y + 3, PORPHYRY, QUARTZ)
    for x in range(x0, x0 + 5):
        for z in range(z1 - 4, z1 + 1):
            if (x - x0) % 2 == 0 or z in (z1, z1 - 4):
                m.set(x, y + 4, z, d.trapdoor("spruce", "north", "bottom"))
            if (x * 3 + z) % 3:
                m.set(x, y + 5, z, LEAF)
    m.set(x0 + 2, y + 1, z1 - 2, d.fence("spruce")); m.set(x0 + 2, y + 2, z1 - 2, MC + "spruce_pressure_plate[powered=false]")
    m.set(x0 + 1, y + 1, z1 - 2, stairs("spruce", "west")); m.set(x0 + 3, y + 1, z1 - 2, stairs("spruce", "east"))
    m.set(x0 + 1, y + 1, z1 - 3, MC + "potted_azalea_bush"); m.set(x0 + 3, y + 1, z1 - 1, MC + "potted_red_tulip")


# ============================================================================================================= forum

def forum():
    """Imperial forum: temple front on a podium, two-storeyed porticoes with shops, victory column, speakers' platform,
    fountains, gilded statues and laurel trees; triumphal gate to the south."""
    S = 37
    m = Model(S, 34, S)
    c, e = 18, S - 2
    pave = [MARBLE, MC + "polished_andesite", MC + "smooth_stone"]
    for x in range(S):
        for z in range(S):
            k = max(abs(x - c), abs(z - 20))
            m.set(x, 0, z, STONE if x in (0, S - 1) or z in (0, S - 1) else MC + "polished_andesite" if (x - c) % 6 == 0 or (z - 20) % 6 == 0
                  else MARBLE if ((x - c) // 6 + (z - 20) // 6) % 2 else MC + "smooth_stone")
    for s in (-1, 1):
        portico(m, s, c)
    temple_front(m, c)
    # victory column with a gilded spiral of reliefs
    for r, y, blk in ((3, 1, STONE), (2, 2, QUARTZ), (2, 3, QUARTZ)):
        m.fill(c - r, y, 21 - r, c + r, y, 21 + r, blk)
    d.plinth_step(m, c - 3, 18, c + 3, 24, 1)
    for x, f in ((c, "south"),):
        for y in (2, 3):
            pass
    for f, (dx, dz) in d.STEP.items():
        m.set(c + 3 * dx, 2, 21 + 3 * dz, o.panel("roundel", f, mat=GOLD))
        for q in (-1, 1):
            m.set(c + 3 * dx + (q if dx == 0 else 0), 2, 21 + 3 * dz + (q if dz == 0 else 0), o.panel("boss", f, mat=QUARTZ))
    m.fill(c - 1, 4, 20, c + 1, 4, 22, QUARTZ); d.plinth_step(m, c - 1, 20, c + 1, 22, 4)
    for f, (dx, dz) in d.STEP.items():
        m.set(c + 2 * dx, 4, 21 + 2 * dz, stairs("quartz", d.OPP[f]))
    ring = [(0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1)]
    for y in range(5, 21):
        m.set(c, y, 21, QUARTZ)
        for i, (dx, dz) in enumerate(ring):
            if dx == 0 or dz == 0:
                m.set(c + dx, y, 21 + dz, o.pillar("pillar_column", GOLD if (i + 2 * y) % 8 in (0, 1) else QUARTZ, "blockypillar") if False else
                      (MC + "chiseled_sandstone" if (i // 2 + y) % 4 == 0 else QUARTZ))
                f = [k for k, v in d.STEP.items() if v == (dx, dz)][0]
                m.set(c + 2 * dx, y, 21 + 2 * dz, o.panel("roundel" if y % 2 else "slot", f, mat=GOLD)) if (i // 2 + y) % 4 == 0 else None
    m.fill(c - 1, 21, 20, c + 1, 21, 22, QUARTZ); d.cornice(m, c - 1, 20, c + 1, 22, 21)
    m.set(c, 22, 21, GOLD); m.set(c, 23, 21, STATUE.format("south"))
    for dx, dz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        m.set(c + dx, 22, 21 + dz, o.post("up", "pinched", GOLD))
    # speakers' platform in front of the temple with ship prows
    m.fill(c - 5, 1, 12, c + 5, 1, 14, QUARTZ) if False else None
    # fountains, statues, trees, braziers
    for x in (c - 8, c + 8):
        fountain(m, x, 21, 2)
        for z in (15, 27):
            pedestal(m, x, 1, z, "south", gold=False); m.set(x, 0, z, PORPHYRY)
            m.set(x, 1, z, GOLD if z == 27 else MC + "chiseled_quartz_block")
    for x in (c - 5, c + 5):
        for z in (16, 26, 31):
            tree(m, x, z)
    for x in (c - 3, c + 3):
        d.brazier(m, x, 1, 28)
        for z in (30, 33):
            m.set(x, 1, z, o.post("up", "heavy")); m.set(x, 2, z, o.post("up", "turned")); m.set(x, 3, z, d.lantern(False))
    for x in (c - 9, c + 9):
        for z in (17, 24):
            m.set(x, 1, z, stairs("smooth_quartz", "west" if x < c else "east"))
            m.set(x, 1, z + 1, stairs("smooth_quartz", "west" if x < c else "east"))
    gate(m, c)
    return m


def tree(m, x, z):
    """Clipped laurel in a marble box."""
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx or dz:
                put(m, x + dx, 1, z + dz, slab("smooth_quartz"))
    m.set(x, 0, z, MC + "dirt"); m.set(x, 1, z, MC + "oak_log[axis=y]"); m.set(x, 2, z, MC + "oak_log[axis=y]")
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            for y in (3, 4):
                put(m, x + dx, y, z + dz, LEAF if (dx + dz + y) % 3 else MC + "azalea_leaves[distance=1,persistent=true,waterlogged=false]")
    m.set(x, 5, z, LEAF)


def portico(m, s, c):
    """Two storeys along the side (s = −1 west, +1 east): shops behind a colonnade below, open gallery above."""
    out, inn = (1, 7) if s < 0 else (35, 29)                           # back wall, colonnade
    f_in = "east" if s < 0 else "west"
    lo, hi = min(out, inn), max(out, inn)
    m.fill(lo, 0, 1, hi, 0, 35, MC + "polished_andesite")
    for z in range(1, 36):
        for x in range(lo, hi + 1):
            if (x + z) % 2 and x not in (out,):
                m.set(x, 0, z, MARBLE)
        for y in range(1, 12):
            m.set(out, y, z, STONE if y == 1 else QUARTZ if y in (6, 11) else RED if y in (2, 7) else PLASTER)
        m.set(inn, 6, z, QUARTZ); m.set(inn, 11, z, QUARTZ)
        for x in range(lo + 1, hi):
            m.set(x, 6, z, WOOD)
        m.set(out + (3 if s < 0 else -3), 6, z, WOOD)
        if z % 2 == 1:
            o.shaft(m, inn, z, 1, 5, QUARTZ if z % 4 == 1 else PORPHYRY, QUARTZ)
            o.shaft(m, inn, z, 7, 10, PORPHYRY if z % 4 == 1 else QUARTZ, GOLD if z % 4 == 1 else QUARTZ)
        else:
            m.set(inn, 7, z, o.post("up", "turned"))
        # shops: party walls every 6, open fronts
        w = out + (3 if s < 0 else -3)
        for y in range(1, 6):
            m.set(w, y, z, BRICK if z % 6 in (0, 1) or z in (1, 35) else (OCHRE if y == 5 else None))
        if z % 6 == 0 or z in (1, 35):
            for x in range(min(out, w), max(out, w) + 1):
                for y in range(1, 6):
                    m.set(x, y, z, PLASTER if y > 1 else STONE)
    goods = [BARREL, JAR, SACK, POT, URN, MC + "hay_block[axis=y]", MC + "melon", MC + "pumpkin"]
    w, b = out + (3 if s < 0 else -3), out + (1 if s < 0 else -1)
    for i, z in enumerate(range(1, 31, 6)):
        for q in range(2, 6):
            zz = z + q
            if zz > 34:
                continue
            m.set(b, 1, zz, goods[(i * 3 + q) % 8]); put(m, b, 2, zz, goods[(i + q * 3) % 8] if q % 2 else AIR)
            if q > 2:
                m.set(w, 1, zz, stairs("quartz", d.OPP[f_in], "top")); m.set(w, 2, zz, goods[(i + q) % 8] if q % 2 else JAR)
            put(m, w + (1 if s < 0 else -1), 4, zz, awning(["red", "green", "yellow", "blue", "purple", "orange"][i % 6] if q % 2 else "white", f_in))
        m.set(out + (2 if s < 0 else -2), 5, z + 3, d.lantern())
    x_mid = (w + inn) // 2 + (0 if s < 0 else 1)
    for z in range(4, 34, 6):
        m.set(x_mid, 5, z, d.lantern()); m.set(x_mid, 10, z, d.lantern()); m.set(x_mid, 11, z, WOOD)
    for z in range(3, 35, 4):                                          # upper gallery: statues against the painted wall
        pedestal(m, out + (1 if s < 0 else -1), 7, z, f_in)
        m.set(out, 9, z, OCHRE)
    m.fill(min(out, inn), 11, 1, max(out, inn), 11, 1, QUARTZ); m.fill(min(out, inn), 11, 35, max(out, inn), 11, 35, QUARTZ)
    for x in range(lo, hi + 1):                                        # end walls
        for y in range(1, 11):
            for z in (1, 35):
                if x not in (inn,):
                    m.set(x, y, z, STONE if y == 1 else QUARTZ if y == 6 else RED if y in (2, 7) else PLASTER)
    for z in (1, 35):
        m.set(x_mid, 3, z, PANE); m.set(x_mid, 8, z, PANE)
    for q in range(1, 7):                                              # ladder to the gallery
        m.set(out + (4 if s < 0 else -4), q, 2, MC + "ladder[facing=south,waterlogged=false]")
    m.set(out + (4 if s < 0 else -4), 6, 2, d.trapdoor("spruce", "south", "top"))
    d.cornice(m, lo, 1, hi, 35, 11)
    o.gable(m, lo, 1, hi, 35, 12, axis="z", overhang=1, fill=PLASTER, marble=True)


def temple_front(m, c):
    """Temple of the city gods against the north side: podium, eight steps, six coloured columns, gilded pediment."""
    x0, x1, z0, z1 = c - 8, c + 8, 1, 11
    m.fill(x0, 1, z0, x1, 4, z1, STONE); m.fill(x0, 4, z0, x1, 4, z1, MARBLE)
    m.walls(x0, 4, z0, x1, 4, z1, QUARTZ); m.walls(x0, 1, z0, x1, 1, z1, QUARTZ)
    for i in range(4):
        z = z1 + 1 + i
        m.fill(c - 5, 4 - i, z, c + 5, 4 - i, z, stairs("quartz", "north"))
        if 4 - i > 1:
            m.fill(c - 5, 1, z, c + 5, 3 - i, z, STONE)
    for x in (c - 7, c - 6, c + 6, c + 7):
        m.fill(x, 1, z1 + 1, x, 3, z1 + 3, QUARTZ)
    for x in (c - 6, c + 6):                                           # flanks of the stairs: speakers' stands with prows and riders
        pedestal(m, x, 4, z1 + 2, "south"); m.set(x + (1 if x > c else -1), 4, z1 + 3, o.post("up", "pinched", GOLD))
        m.set(x, 2, z1 + 4, MC + "dark_oak_stairs[facing=north,half=top,shape=straight,waterlogged=false]")
        m.set(x + (1 if x > c else -1), 2, z1 + 4, MC + "dark_oak_stairs[facing=north,half=top,shape=straight,waterlogged=false]")
    h0, h1 = 5, 12
    for i, x in enumerate(range(x0 + 1, x1, 3)):
        o.shaft(m, x, z1 - 1, h0, h1, PORPHYRY, GOLD)
    for x in (x0 + 1, x1 - 1):
        o.shaft(m, x, z1 - 4, h0, h1, PORPHYRY, GOLD)
    # cella
    a0, a1, b1 = x0 + 1, x1 - 1, z1 - 5
    for y in range(h0, h1 + 1):
        m.walls(a0, y, z0 + 1, a1, y, b1, QUARTZ if y in (h0, h1) else RED if y == h0 + 1 else MC + "quartz_bricks")
    for x in range(a0, a1 + 1, 4):
        o.shaft(m, x, b1, h0, h1, QUARTZ, GOLD, "squarepillar"); o.shaft(m, x, z0 + 1, h0, h1, QUARTZ, QUARTZ, "squarepillar")
    m.fill(c - 1, h0, b1, c + 1, h0 + 3, b1, None)
    for x, hinge in ((c - 1, "left"),):
        pass
    m.set(c - 1, h0 + 3, b1, stairs("quartz", "west", "top")); m.set(c + 1, h0 + 3, b1, stairs("quartz", "east", "top"))
    mosaic(m, a0 + 1, z0 + 2, a1 - 1, b1 - 1, y=4, dot=PORPHYRY)
    for s in (-1, 1):
        d.brazier(m, c + 3 * s, h0, b1 + 1); m.set(c + 4 * s, h0, z0 + 2, d.brazier and MC + "chiseled_quartz_block"); m.set(c + 4 * s, h0 + 1, z0 + 2, STATUE.format("south"))
        m.set(c + 2 * s, h0 + 3, z0 + 2, MC + "red_wall_banner[facing=south]")
    m.fill(c - 1, h0, z0 + 2, c + 1, h0, z0 + 2, MC + "chiseled_quartz_block"); m.set(c, h0 + 1, z0 + 2, GOLD); m.set(c, h0 + 2, z0 + 2, STATUE.format("south"))
    m.set(c, h1, z0 + 3, d.lantern()); m.fill(a0, h1 + 1, z0 + 1, a1, h1 + 1, z1 - 1, QUARTZ)
    # entablature with gilded frieze, tiled roof, pediment
    d.entablature(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, h1 + 1)
    for x in range(x0 + 2, x1 - 1, 2):
        m.set(x, h1 + 2, z1 - 1, o.pillar("full_pillar", GOLD, "squarepillar") if False else MC + "chiseled_sandstone")
    d.gable_roof(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, h1 + 3, axis="z", overhang=1, gable=None)
    d.pediment(m, x0 + 1, x1 - 1, z1 - 1, h1 + 3); d.pediment(m, x0 + 1, x1 - 1, z0 + 1, h1 + 3, facing="north", relief=False)


def gate(m, c):
    """Triumphal gate in the open south side."""
    z = 35
    for x in range(8, 29):
        if abs(x - c) > 5:
            m.set(x, 1, z, STONE); m.set(x, 2, z, o.post("up", "turned")); m.set(x, 3, z, slab("smooth_quartz"))
            if (x - c) % 4 == 0:
                m.set(x, 2, z, QUARTZ); m.set(x, 3, z, URN)
    for s in (-1, 1):
        for x in (c + 3 * s, c + 4 * s, c + 5 * s):
            for y in range(1, 9):
                m.set(x, y, z, QUARTZ if y not in (1,) else STONE)
        o.shaft(m, c + 3 * s, z + 1, 1, 7, PORPHYRY, GOLD); o.shaft(m, c + 5 * s, z + 1, 1, 7, PORPHYRY, GOLD)
        m.set(c + 4 * s, 4, z + 1, o.panel("roundel", "south", mat=GOLD)); m.set(c + 4 * s, 3, z + 1, o.panel("boss", "south", mat=QUARTZ)); m.set(c + 4 * s, 6, z + 1, MC + "red_wall_banner[facing=south]")
        m.set(c + 4 * s, 4, z - 1, o.panel("roundel", "north", mat=GOLD))
        m.set(c + 2 * s, 6, z, stairs("quartz", "east" if s > 0 else "west", "top")); m.set(c + s, 7, z, stairs("quartz", "east" if s > 0 else "west", "top")); m.set(c + 2 * s, 7, z, QUARTZ)
    m.fill(c - 5, 8, z, c + 5, 8, z, QUARTZ); m.fill(c - 5, 8, z + 1, c + 5, 8, z + 1, QUARTZ)
    m.fill(c - 5, 9, z, c + 5, 11, z, QUARTZ)
    for x in range(c - 4, c + 5):
        m.set(x, 10, z, RED if abs(x - c) > 3 else MC + "red_terracotta"); m.set(x, 10, z + 1, o.panel("slot" if x % 2 else "roundel", "south", mat=GOLD))
    d.cornice(m, c - 5, z, c + 5, z, 11)
    m.fill(c - 1, 12, z, c + 1, 12, z, QUARTZ); m.set(c, 13, z, GOLD); m.set(c, 14, z, STATUE.format("south"))
    for x in (c - 1, c + 1):
        m.set(x, 13, z, o.post("up", "pinched", GOLD))
    for x in (c - 5, c + 5):
        m.set(x, 12, z, MC + "chiseled_quartz_block"); m.set(x, 13, z, STATUE.format("south"))
