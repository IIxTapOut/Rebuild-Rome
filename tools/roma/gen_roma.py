"""Generates the Rebuild Rome "Roma" blueprints (Structurize format) – prestige buildings in Roman style.

    python3 tools/roma/gen_roma.py [out_dir]

Default out_dir: src/main/resources/blueprints/rebuildrome/roma (shipped in the mod jar as a Structurize pack, so
MineColonies builders can build them as decorations). Every model keeps a 1-block margin (M) around the walls for
overhangs, cornices, sills and awnings. Entrances face south (+z).
"""
import os, sys, json, math
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, stairs, slab
import details as d
import walls
import monuments

M = 1
PLINTH = "minecraft:stone_bricks"
FLOOR = "minecraft:smooth_stone"
WALL = "minecraft:calcite"
BAND = "minecraft:smooth_sandstone"
TRIM = d.TRIM
BRICK = "minecraft:bricks"
WOOD = "minecraft:spruce_planks"
GRASS = "minecraft:grass_block[snowy=false]"
WATER = "minecraft:water[level=0]"
MARBLE_A = "minecraft:smooth_quartz"
MARBLE_B = "minecraft:polished_granite"
MARBLE_C = "minecraft:polished_diorite"
PAVING = ["minecraft:smooth_stone", "minecraft:polished_andesite", "minecraft:smooth_stone", "minecraft:stone_bricks"]
LEAVES = "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]"
CYPRESS = "minecraft:spruce_leaves[distance=1,persistent=true,waterlogged=false]"


def door(m, x, y, z, double=False, facing="south", wood="spruce"):
    for i, hinge in enumerate(("left", "right") if double else ("left",)):
        m.set(x + i, y, z, f"minecraft:{wood}_door[facing={facing},half=lower,hinge={hinge},open=false,powered=false]")
        m.set(x + i, y + 1, z, f"minecraft:{wood}_door[facing={facing},half=upper,hinge={hinge},open=false,powered=false]")


def mosaic(m, x0, z0, x1, z1, y=0, a=MARBLE_A, b="minecraft:terracotta", c=MARBLE_B):
    """Floor mosaic: border, diagonal lattice and a centre medallion."""
    cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                st = b
            elif abs(x - cx) + abs(z - cz) <= 1.5:
                st = c
            elif (x + z) % 3 == 0 or (x - z) % 3 == 0:
                st = b
            else:
                st = a
            m.set(x, y, z, st)


def paving(m, x0, z0, x1, z1, y=0):
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            m.set(x, y, z, PAVING[(x * 7 + z * 13) % len(PAVING)] if (x + z) % 5 else "minecraft:stone_bricks")


def walls_dressed(m, x0, z0, x1, z1, y0, h, wall=WALL):
    """Plastered walls with stone plinth, travertine band under the eaves and a stepped base outside."""
    m.walls(x0, y0, z0, x1, y0, z1, PLINTH)
    m.walls(x0, y0 + 1, z0, x1, y0 + h - 2, z1, wall)
    m.walls(x0, y0 + h - 1, z0, x1, y0 + h - 1, z1, BAND)
    d.plinth_step(m, x0, z0, x1, z1, y0)


def cypress(m, x, z, y0=1, h=5):
    m.set(x, y0 - 1, z, GRASS)
    for y in range(y0, y0 + h):
        m.set(x, y, z, CYPRESS)
    m.set(x, y0 + h, z, CYPRESS)


def fountain(m, cx, cz, y=1, r=1):
    """Basin with a quartz slab rim and water inside (water cannot flow into slabs, so nothing spills)."""
    for z in range(cz - r - 1, cz + r + 2):
        for x in range(cx - r - 1, cx + r + 2):
            m.set(x, y - 1, z, PLINTH)
            rim = abs(x - cx) == r + 1 or abs(z - cz) == r + 1
            m.set(x, y, z, slab("smooth_quartz") if rim else WATER)
    m.set(cx, y - 1, cz, "minecraft:sea_lantern")


def trim(m):
    ys = [y for (_, y, _) in m.blocks]
    m.sy = max(ys) + 2 if ys else 1
    return m


# ===================================================================== domus (house, 5 levels)
DW, DD = 17 + 2 * M, 29 + 2 * M


def domus(level):
    m = Model(DW, 16, DD)
    x0, z0, x1, z1 = M, M, DW - 1 - M, DD - 1 - M         # outer wall line
    H = 5
    m.fill(0, 0, 0, DW - 1, 0, DD - 1, GRASS)
    fz0 = z1 - 7                                          # front block z fz0..z1
    # ---------------- front block: two shops, entrance with portico
    m.fill(x0, 0, fz0, x1, 0, z1, FLOOR)
    walls_dressed(m, x0, fz0, x1, z1, 1, H)
    for sx0, sx1 in ((x0 + 1, x0 + 5), (x1 - 5, x1 - 1)):
        m.clear(sx0, 1, z1, sx1, 3, z1)                   # shop opening
        m.set(sx0 - 1, 1, z1, PLINTH)
        m.fill(sx0, 1, z1, sx1, 1, z1, slab("spruce", "top"))   # counter
        m.set(sx0, 2, z1, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]")
        m.set(sx1, 2, z1, "minecraft:barrel[facing=up,open=false]")
        d.awning(m, sx0, sx1, 4, z1, "south")
        m.set(sx0 + 2, 3, z1 - 1, d.lantern())
        m.fill(sx0, 1, fz0 + 1, sx1, 1, fz0 + 1, "minecraft:barrel[facing=up,open=false]") if level >= 2 else None
    m.fill(x0 + 6, 1, fz0, x0 + 6, H - 1, z1, WALL); m.fill(x1 - 6, 1, fz0, x1 - 6, H - 1, z1, WALL)
    m.fill(x0 + 6, 1, fz0, x0 + 6, 1, z1, PLINTH); m.fill(x1 - 6, 1, fz0, x1 - 6, 1, z1, PLINTH)
    cx = (x0 + x1) // 2
    mosaic(m, cx - 2, fz0, cx + 2, z1)
    door(m, cx - 1, 1, z1, double=True)
    m.set(cx + 1, 1, z1, PLINTH); m.set(cx + 1, 2, z1, WALL)
    # entrance portico: two columns, small pediment roof over the door
    for x in (cx - 2, cx + 2):
        d.column(m, x, z1 + 1, 0, H - 1)
    m.fill(cx - 2, H - 1, z1 + 1, cx + 2, H - 1, z1 + 1, TRIM)
    m.set(cx - 2, H, z1 + 1, stairs("quartz", "east")); m.set(cx + 2, H, z1 + 1, stairs("quartz", "west"))
    m.fill(cx - 1, H, z1 + 1, cx + 1, H, z1 + 1, TRIM); m.set(cx, H + 1, z1 + 1, slab("smooth_quartz"))
    m.set(cx, 3, z1, d.CAPITAL)
    for x in (x0 + 3, x1 - 3):
        d.window(m, x, 2, fz0, "north") if level <= 2 else None
    for zz in (fz0 + 2, fz0 + 5):
        d.window(m, x0, 2, zz, "west", shutters="spruce"); d.window(m, x1, 2, zz, "east", shutters="spruce")
    roof_holes = []

    if level <= 2:
        m.fill(x0 + 1, 1, fz0, x1 - 1, H - 1, fz0, WALL); m.fill(x0 + 1, 1, fz0, x1 - 1, 1, fz0, PLINTH)
        door(m, cx, 1, fz0, facing="north")
        d.cornice(m, x0, fz0, x1, z1, H)
        d.gable_roof(m, x0, fz0, x1, z1, H + 1, axis="x", gable=WALL)
        # yard with hedges, beds, well, fig tree; level 2 adds a pergola with vines
        for x in range(x0, x1 + 1):
            m.set(x, 1, z0, LEAVES)
        for z in range(z0, fz0):
            m.set(x0, 1, z, LEAVES); m.set(x1, 1, z, LEAVES)
        for zb in range(z0 + 2, fz0 - 2, 3):
            for x in range(x0 + 2, x0 + 7):
                m.set(x, 0, zb, "minecraft:farmland[moisture=7]")
                m.set(x, 1, zb, "minecraft:wheat[age=7]" if (x + zb) % 2 else "minecraft:carrots[age=7]")
        m.fill(x1 - 5, 1, z0 + 4, x1 - 3, 1, z0 + 6, PLINTH); m.set(x1 - 4, 1, z0 + 5, WATER)
        for x in (x1 - 5, x1 - 3):
            m.fill(x, 2, z0 + 4, x, 3, z0 + 4, d.fence())
        m.fill(x1 - 5, 4, z0 + 4, x1 - 3, 4, z0 + 4, slab("spruce"))
        m.fill(cx, 0, z0 + 1, cx, 0, fz0 - 1, "minecraft:dirt_path")
        m.set(x1 - 3, 1, fz0 - 3, "minecraft:oak_log[axis=y]"); m.set(x1 - 3, 2, fz0 - 3, "minecraft:oak_log[axis=y]")
        m.fill(x1 - 4, 3, fz0 - 4, x1 - 2, 4, fz0 - 2, LEAVES)
        if level == 2:
            for x in (x0 + 2, x0 + 6):
                for z in (fz0 - 4, fz0 - 1):
                    m.fill(x, 1, z, x, 3, z, d.fence())
            m.fill(x0 + 2, 4, fz0 - 4, x0 + 6, 4, fz0 - 1, d.trapdoor("spruce", "north", "bottom"))
            for x in range(x0 + 2, x0 + 7):
                m.set(x, 3, fz0 - 4, "minecraft:vine[east=false,north=false,south=true,up=true,west=false]")
            m.fill(x0 + 3, 1, fz0 - 2, x0 + 5, 1, fz0 - 2, stairs("spruce", "north"))
        return m

    # ---------------- atrium (level ≥ 3)
    az0 = fz0 - 9
    m.fill(x0, 0, az0, x1, 0, fz0, FLOOR)
    walls_dressed(m, x0, az0, x1, fz0, 1, H)
    mosaic(m, x0 + 4, az0 + 1, x1 - 4, fz0 - 1)
    m.clear(cx - 1, 1, fz0, cx + 1, 3, fz0)
    m.set(cx - 1, 3, fz0, stairs("smooth_quartz", "east", "top")); m.set(cx + 1, 3, fz0, stairs("smooth_quartz", "west", "top"))
    ix0, iz0, ix1, iz1 = cx - 2, az0 + 2, cx + 2, fz0 - 3
    m.fill(ix0, 0, iz0, ix1, 0, iz1, MARBLE_A)
    m.fill(ix0 + 1, 0, iz0 + 1, ix1 - 1, 0, iz1 - 1, WATER)
    m.set(cx, 0, (iz0 + iz1) // 2, "minecraft:sea_lantern")
    for x in range(ix0, ix1 + 1):
        m.set(x, 1, iz0, slab("smooth_quartz")); m.set(x, 1, iz1, slab("smooth_quartz"))
    for z in range(iz0, iz1 + 1):
        m.set(ix0, 1, z, slab("smooth_quartz")); m.set(ix1, 1, z, slab("smooth_quartz"))
    for x, z in ((ix0 - 1, iz0 - 1), (ix1 + 1, iz0 - 1), (ix0 - 1, iz1 + 1), (ix1 + 1, iz1 + 1)):
        d.column(m, x, z, 1, H, flare=True)
    for (px, pz) in ((ix0, iz0 - 1), (ix1, iz1 + 1)):
        d.planter(m, px, 1, pz, "fern")
    # cubicula with doorways and beds
    for xw in (x0 + 3, x1 - 3):
        m.fill(xw, 1, az0 + 1, xw, H - 1, fz0 - 1, WALL); m.fill(xw, 1, az0 + 1, xw, 1, fz0 - 1, PLINTH)
        for z in (az0 + 2, az0 + 6):
            m.clear(xw, 1, z, xw, 2, z)
    for (xa, xb) in ((x0 + 1, x0 + 2), (x1 - 2, x1 - 1)):
        m.fill(xa, 1, az0 + 4, xb, H - 1, az0 + 4, WALL)
        m.set(xa, 1, az0 + 1, "minecraft:red_bed[facing=south,occupied=false,part=head]")
        m.set(xa, 1, az0 + 2, "minecraft:red_bed[facing=south,occupied=false,part=foot]")
        m.set(xa, 1, az0 + 6, "minecraft:bookshelf"); m.set(xb, 1, az0 + 6, "minecraft:lectern[facing=east,has_book=false,powered=false]")
    m.set(cx, H - 1, az0 + 1, d.lantern()); m.set(cx, H - 1, fz0 - 1, d.lantern())
    for zz in (az0 + 2, az0 + 6):
        d.window(m, x0, 2, zz, "west", shutters="spruce"); d.window(m, x1, 2, zz, "east", shutters="spruce")
    roof_holes.append((ix0, iz0, ix1, iz1))

    if level <= 4:
        m.fill(x0 + 1, 1, az0, x1 - 1, H - 1, az0, WALL); m.fill(x0 + 1, 1, az0, x1 - 1, 1, az0, PLINTH)
        door(m, cx, 1, az0, facing="north")
        d.cornice(m, x0, az0, x1, z1, H)
        d.hip_roof(m, x0, az0, x1, z1, H + 1, holes=roof_holes)
        # garden: level 4 walled with fountain and cypresses
        if level == 4:
            m.walls(x0, 1, z0, x1, 2, az0, WALL); m.walls(x0, 3, z0, x1, 3, az0, slab("smooth_sandstone"))
            m.clear(x0 + 1, 1, z0 + 1, x1 - 1, 3, az0 - 1)
            fountain(m, cx, (z0 + az0) // 2)
            for x in (x0 + 2, x1 - 2):
                cypress(m, x, z0 + 2); cypress(m, x, az0 - 2)
        return m

    # ---------------- level 5: tablinum + peristyle garden with colonnade
    m.clear(cx - 1, 1, az0, cx + 1, 3, az0)
    walls_dressed(m, x0, z0, x1, az0, 1, H)
    m.clear(x0 + 1, 1, z0 + 1, x1 - 1, H, az0 - 1)
    m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, az0 - 1, MARBLE_C)
    gx0, gz0, gx1, gz1 = x0 + 4, z0 + 2, x1 - 4, az0 - 3
    m.fill(gx0, 0, gz0, gx1, 0, gz1, GRASS)
    fountain(m, cx, (gz0 + gz1) // 2)
    for x in (gx0 + 1, gx1 - 1):
        cypress(m, x, (gz0 + gz1) // 2, h=4)
    for x, z in ((gx0, gz0), (gx1, gz0), (gx0, gz1), (gx1, gz1)):
        m.set(x, 1, z, "minecraft:rose_bush[half=lower]"); m.set(x, 2, z, "minecraft:rose_bush[half=upper]")
    for x in range(gx0 - 1, gx1 + 2, 2):
        d.column(m, x, gz0 - 1, 1, H - 1); d.column(m, x, gz1 + 1, 1, H - 1)
    for z in range(gz0 + 1, gz1 + 1, 2):
        d.column(m, gx0 - 1, z, 1, H - 1); d.column(m, gx1 + 1, z, 1, H - 1)
    roof_holes.append((gx0, gz0, gx1, gz1))
    d.cornice(m, x0, z0, x1, z1, H)
    d.hip_roof(m, x0, z0, x1, z1, H + 1, holes=roof_holes)
    m.fill(gx0 - 1, H, gz0 - 1, gx1 + 1, H, gz0 - 1, TRIM); m.fill(gx0 - 1, H, gz1 + 1, gx1 + 1, H, gz1 + 1, TRIM)
    m.fill(gx0 - 1, H, gz0 - 1, gx0 - 1, H, gz1 + 1, TRIM); m.fill(gx1 + 1, H, gz0 - 1, gx1 + 1, H, gz1 + 1, TRIM)
    return m


# ===================================================================== insula (apartment block, 5 levels)
IW, ID = 15 + 2 * M, 15 + 2 * M


def insula(level):
    floors = {1: 2, 2: 3, 3: 3, 4: 4, 5: 5}[level]
    FH = 4
    m = Model(IW, floors * FH + 8, ID)
    x0, z0, x1, z1 = M, M, IW - 1 - M, ID - 1 - M
    m.fill(0, 0, 0, IW - 1, 0, ID - 1, "minecraft:stone_bricks")
    m.fill(x0, 0, z0, x1, 0, z1, FLOOR)
    # ground floor: arcade of shops (arches), entrance in the middle
    m.walls(x0, 1, z0, x1, FH - 1, z1, BRICK)
    d.plinth_step(m, x0, z0, x1, z1, 0)
    for (ax, face) in ((x0 + 1, "south"), (x1 - 3, "south")):
        m.clear(ax, 1, z1, ax + 2, 2, z1)
        m.set(ax, 3, z1, stairs("brick", "east", "top")); m.set(ax + 2, 3, z1, stairs("brick", "west", "top"))
        m.set(ax + 1, 3, z1, "minecraft:chiseled_stone_bricks")
        m.fill(ax, 1, z1, ax + 2, 1, z1, slab("spruce", "top"))
        d.awning(m, ax, ax + 2, 3, z1, "south")
        m.set(ax + 1, 2, z1 - 1, d.lantern())
    cx = (x0 + x1) // 2
    m.clear(cx - 1, 1, z1, cx, 2, z1)
    door(m, cx - 1, 1, z1, double=True)
    m.set(cx - 1, 3, z1, stairs("smooth_quartz", "east", "top")); m.set(cx, 3, z1, stairs("smooth_quartz", "west", "top"))
    for z in range(z0 + 3, z1 - 1, 4):
        for (x, face) in ((x0, "west"), (x1, "east")):
            m.clear(x, 1, z, x, 2, z)
            m.set(x, 3, z, stairs("brick", OPP_(face), "top"))
    m.fill(x0 + 1, FH, z0 + 1, x1 - 1, FH, z1 - 1, WOOD)
    m.walls(x0, FH, z0, x1, FH, z1, BAND)
    d.cornice(m, x0, z0, x1, z1, FH, block="sandstone")
    for f in range(1, floors):
        y0 = f * FH
        m.walls(x0, y0 + 1, z0, x1, y0 + FH - 1, z1, BRICK)
        m.walls(x0, y0 + FH, z0, x1, y0 + FH, z1, BAND)
        m.fill(x0 + 1, y0 + FH, z0 + 1, x1 - 1, y0 + FH, z1 - 1, WOOD)
        for i in range(x0 + 2, x1 - 1, 3):
            d.window(m, i, y0 + 1, z1, "south", shutters="spruce"); d.window(m, i, y0 + 1, z0, "north", shutters="spruce")
        for i in range(z0 + 2, z1 - 1, 3):
            d.window(m, x0, y0 + 1, i, "west", shutters="spruce"); d.window(m, x1, y0 + 1, i, "east", shutters="spruce")
        for i in range(x0 + 1, x1, 3):
            d.planter(m, i, y0, z1 + 1, ["red_tulip", "dandelion", "fern", "poppy"][(i + f) % 4]) if f % 2 else None
        if f == 1:
            # loggia with balustrade over the entrance
            m.clear(cx - 3, y0 + 1, z1, cx + 2, y0 + 2, z1)
            for x in (cx - 3, cx + 2):
                d.column(m, x, z1, y0 + 1, 3)
            m.fill(cx - 2, y0 + 1, z1, cx + 1, y0 + 1, z1, d.fence(east=True, west=True))
            m.fill(cx - 3, y0 + 1, z1 - 1, cx + 2, y0 + 2, z1 - 1, None)
            m.fill(cx - 3, y0 + 1, z1 - 2, cx + 2, y0 + 3, z1 - 2, BRICK)
            door(m, cx - 1, y0 + 1, z1 - 2)
            for x in range(cx - 2, cx + 2):
                m.set(x, y0 + 3, z1 - 1, d.lantern()) if x == cx - 1 else None
    if floors >= 3:
        m.clear(x0 + 5, 1, z0 + 5, x1 - 5, floors * FH, z1 - 5)
        m.walls(x0 + 5, 1, z0 + 5, x1 - 5, floors * FH, z1 - 5, WALL)
        m.clear(x0 + 6, 1, z0 + 6, x1 - 6, floors * FH + 2, z1 - 6)
        mosaic(m, x0 + 6, z0 + 6, x1 - 6, z1 - 6)
        m.set(cx, 1, (z0 + z1) // 2, "minecraft:potted_azalea_bush")
    top_y = floors * FH
    d.cornice(m, x0, z0, x1, z1, top_y, block="sandstone")
    d.hip_roof(m, x0, z0, x1, z1, top_y + 1, holes=[(x0 + 6, z0 + 6, x1 - 6, z1 - 6)] if floors >= 3 else [])
    return m


def OPP_(f):
    return d.OPP[f]


# ===================================================================== temple (peripteral, landmark)
def temple():
    W, D = 19 + 2 * M, 33 + 2 * M
    m = Model(W, 26, D)
    x0, z0, x1, z1 = M, M, W - 1 - M, D - 1 - M
    P = 3
    m.fill(x0, 0, z0, x1, P, z1, PLINTH)
    m.fill(x0, P, z0, x1, P, z1, "minecraft:smooth_stone")
    m.walls(x0, P, z0, x1, P, z1, TRIM)
    # monumental stairs at the front between the side walls of the podium
    for i in range(P):
        z = z1 - i
        m.fill(x0 + 2, P - i, z, x1 - 2, P - i, z, stairs("stone_brick", "north"))
        m.fill(x0 + 2, 1, z, x1 - 2, P - i - 1, z, PLINTH)
    for (x, z) in ((x0 + 1, z1), (x1 - 1, z1)):
        m.fill(x, 1, z - 2, x, P, z, PLINTH)
        d.brazier(m, x, P + 1, z)
    # altar in front of the stairs (outside the model? keep inside: on the lowest step area)
    base = P + 1
    CH = 9
    # peristyle: columns all around
    xs = list(range(x0 + 1, x1, 2))
    zs = list(range(z0 + 1, z1 - 3, 2))
    for x in xs:
        d.column(m, x, z1 - 4, base, CH, flare=True)
        d.column(m, x, z0 + 1, base, CH, flare=True)
    for z in zs:
        d.column(m, x0 + 1, z, base, CH, flare=True)
        d.column(m, x1 - 1, z, base, CH, flare=True)
    # second front row (pronaos depth)
    for x in xs[1:-1]:
        d.column(m, x, z1 - 7, base, CH)
    # cella
    cx0, cz0, cx1, cz1 = x0 + 4, z0 + 4, x1 - 4, z1 - 10
    m.walls(cx0, base, cz0, cx1, base + CH - 1, cz1, TRIM)
    m.walls(cx0, base, cz0, cx1, base, cz1, PLINTH)
    d.pilasters(m, cx0, cz0, cx1, cz1, base + 1, base + CH - 2, every=3)
    cx = (x0 + x1) // 2
    m.clear(cx - 1, base, cz1, cx + 1, base + 4, cz1)
    door(m, cx - 1, base, cz1, double=True, wood="dark_oak")
    m.set(cx + 1, base, cz1, TRIM); m.set(cx + 1, base + 1, cz1, TRIM)
    m.fill(cx - 1, base + 4, cz1, cx + 1, base + 4, cz1, d.FRIEZE)
    mosaic(m, cx0 + 1, cz0 + 1, cx1 - 1, cz1 - 1, y=P, c="minecraft:gold_block")
    # cult statue on a pedestal, braziers, banners
    m.fill(cx - 1, base, cz0 + 1, cx + 1, base, cz0 + 2, "minecraft:chiseled_stone_bricks")
    m.set(cx, base + 1, cz0 + 1, "minecraft:polished_andesite"); m.set(cx, base + 2, cz0 + 1, "minecraft:polished_andesite")
    m.set(cx, base + 3, cz0 + 1, d.GOLD)
    for x in (cx0 + 1, cx1 - 1):
        d.brazier(m, x, base, cz0 + 4)
        m.set(x, base + 4, cz0, "minecraft:red_wall_banner[facing=south]")
    # entablature + roof + pediments
    eb = base + CH
    d.entablature(m, x0 + 1, z0 + 1, x1 - 1, z1 - 4, eb)
    top = d.gable_roof(m, x0 + 1, z0 + 1, x1 - 1, z1 - 4, eb + 2, axis="z", overhang=1, gable=None)
    d.pediment(m, x0 + 1, x1 - 1, z1 - 4, eb + 2)
    d.pediment(m, x0 + 1, x1 - 1, z0 + 1, eb + 2)
    return m


# ===================================================================== forum (open square with porticoes)
def forum():
    W, D = 35 + 2 * M, 35 + 2 * M
    m = Model(W, 24, D)
    x0, z0, x1, z1 = M, M, W - 1 - M, D - 1 - M
    m.fill(0, 0, 0, W - 1, 0, D - 1, "minecraft:stone_bricks")
    paving(m, x0, z0, x1, z1)
    PD, PH = 5, 6          # portico depth, column height
    cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
    # porticoes on west, north and east; back wall with shop doors and niches
    def portico(side):
        if side == "north":
            rng = [(x, z0) for x in range(x0, x1 + 1)]
        elif side == "west":
            rng = [(x0, z) for z in range(z0, z1 + 1)]
        else:
            rng = [(x1, z) for z in range(z0, z1 + 1)]
        for (x, z) in rng:
            m.fill(x, 1, z, x, PH, z, WALL)
            m.set(x, 1, z, PLINTH); m.set(x, PH, z, BAND)
        # inner colonnade line
        if side == "north":
            for x in range(x0 + PD, x1 - PD + 1, 2):
                d.column(m, x, z0 + PD, 1, PH)
            m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z0 + PD - 1, MARBLE_C)
            for x in range(x0 + 3, x1 - 2, 4):
                door(m, x, 1, z0, facing="south")
                m.set(x, PH - 1, z0 + 1, d.lantern())
        else:
            xl = x0 + PD if side == "west" else x1 - PD
            xa, xb = (x0 + 1, x0 + PD - 1) if side == "west" else (x1 - PD + 1, x1 - 1)
            for z in range(z0 + PD, z1 - 1, 2):
                d.column(m, xl, z, 1, PH)
            m.fill(xa, 0, z0 + 1, xb, 0, z1 - 1, MARBLE_C)
            wx = x0 if side == "west" else x1
            for z in range(z0 + 3, z1 - 2, 4):
                door(m, wx, 1, z, facing="east" if side == "west" else "west")
                m.set(xl + (-1 if side == "west" else 1), PH - 1, z + 1, d.lantern())
    for s in ("north", "west", "east"):
        portico(s)
    # entablature over the colonnades and lean-to roofs sloping outwards
    m.fill(x0 + PD, PH + 1, z0 + PD, x1 - PD, PH + 1, z0 + PD, TRIM)
    m.fill(x0 + PD, PH + 1, z0 + PD, x0 + PD, PH + 1, z1 - 1, TRIM)
    m.fill(x1 - PD, PH + 1, z0 + PD, x1 - PD, PH + 1, z1 - 1, TRIM)
    for i in range(PD + 1):
        y = PH + 1 + (PD - i) // 2 if False else PH + 1 + (i // 2)
        # north roof: from colonnade (z0+PD) up towards the back wall? -> slope outwards (towards z0)
    for k in range(PD + 2):
        y = PH + 2 + (k // 2) if k < PD + 1 else PH + 2
    # simple: shed roofs one row of stairs per block, rising towards the colonnade
    for z in range(z0 - 1, z0 + PD + 1):
        y = PH + 1 + max(0, (z - (z0 - 1)) // 2)
        for x in range(x0 - 1, x1 + 2):
            if x0 + PD <= x <= x1 - PD or z <= z0 + PD:
                m.set(x, y, z, stairs("brick", "south"))
    for x in range(x0 - 1, x0 + PD + 1):
        y = PH + 1 + max(0, (x - (x0 - 1)) // 2)
        for z in range(z0 + PD, z1 + 1):
            m.set(x, y, z, stairs("brick", "east"))
    for x in range(x1 - PD, x1 + 2):
        y = PH + 1 + max(0, ((x1 + 1) - x) // 2)
        for z in range(z0 + PD, z1 + 1):
            m.set(x, y, z, stairs("brick", "west"))
    # centre: honorary column on a stepped base with an inscription band
    m.fill(cx - 2, 1, cz - 2, cx + 2, 1, cz + 2, "minecraft:stone_bricks")
    d.plinth_step(m, cx - 2, cz - 2, cx + 2, cz + 2, 1)
    m.fill(cx - 1, 2, cz - 1, cx + 1, 3, cz + 1, "minecraft:chiseled_stone_bricks")
    m.fill(cx - 1, 4, cz - 1, cx + 1, 4, cz + 1, TRIM)
    for y in range(5, 19):
        m.set(cx, y, cz, d.COLUMN if y % 4 else d.CAPITAL)
    m.set(cx, 19, cz, d.CAPITAL); m.set(cx, 20, cz, d.GOLD)
    # two fountains and statue plinths along the axis, lantern posts
    for fz in (cz - 9, cz + 9):
        fountain(m, cx, fz, r=1)
    for (sx, sz) in ((cx - 8, cz), (cx + 8, cz), (cx - 8, z1 - 3), (cx + 8, z1 - 3)):
        d.statue_plinth(m, sx, 1, sz)
    for (lx, lz) in ((cx - 5, cz - 5), (cx + 5, cz - 5), (cx - 5, cz + 5), (cx + 5, cz + 5)):
        m.fill(lx, 1, lz, lx, 3, lz, d.wall_post("stone_brick")); m.set(lx, 4, lz, d.lantern(False))
    # open south side: two pillars with banners framing the entrance
    for x in (x0 + PD, x1 - PD):
        m.fill(x, 1, z1, x, PH + 2, z1, PLINTH); m.set(x, PH + 3, z1, d.GOLD)
        m.set(x, PH, z1 + 1, "minecraft:red_wall_banner[facing=south]")
    return m


# ===================================================================== basilica (hall with apse and clerestory)
def basilica():
    W, D = 21 + 2 * M, 37 + 2 * M
    m = Model(W, 26, D)
    x0, z0, x1, z1 = M, M, W - 1 - M, D - 1 - M
    az = z0 + 6                          # apse occupies z0..az
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(x0, 0, az, x1, 0, z1 - 4, FLOOR)
    AH, NH = 7, 12                       # aisle height, nave height
    walls_dressed(m, x0, az, x1, z1 - 4, 1, AH)
    # nave walls with clerestory windows
    nx0, nx1 = x0 + 5, x1 - 5
    for x in (nx0, nx1):
        m.fill(x, AH, az, x, NH - 1, z1 - 4, WALL)
        m.fill(x, NH, az, x, NH, z1 - 4, BAND)
        for z in range(az + 2, z1 - 5, 3):
            m.set(x, AH + 2, z, "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
            m.set(x, AH + 3, z, "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
            m.set(x, AH + 4, z, stairs("smooth_quartz", "east" if x == nx0 else "west", "top"))
    m.fill(nx0, AH, z1 - 4, nx1, NH, z1 - 4, WALL)
    m.fill(nx0, AH, az, nx1, NH, az, WALL)
    # interior: arcades of columns between nave and aisles, mosaic nave floor
    for z in range(az + 2, z1 - 5, 2):
        d.column(m, nx0, z, 1, AH - 1, flare=False); d.column(m, nx1, z, 1, AH - 1, flare=False)
    m.fill(nx0, 1, az + 1, nx0, AH - 1, z1 - 5, None); m.fill(nx1, 1, az + 1, nx1, AH - 1, z1 - 5, None)
    for z in range(az + 2, z1 - 5, 2):
        d.column(m, nx0, z, 1, AH - 1); d.column(m, nx1, z, 1, AH - 1)
    mosaic(m, nx0 + 1, az + 1, nx1 - 1, z1 - 5)
    # side windows
    for z in range(az + 2, z1 - 5, 3):
        d.window(m, x0, 2, z, "west", h=3); d.window(m, x1, 2, z, "east", h=3)
    # apse: half circle behind the nave with a raised tribunal
    acx, r = (x0 + x1) // 2, (nx1 - nx0) // 2
    for z in range(az - r, az + 1):
        for x in range(acx - r, acx + r + 1):
            dd = math.hypot(x - acx, z - az)
            if dd <= r + 0.5:
                m.set(x, 0, z, MARBLE_A)
                if dd > r - 0.5:
                    m.fill(x, 1, z, x, NH - 2, z, WALL); m.set(x, 1, z, PLINTH)
                else:
                    m.set(x, 1, z, slab("smooth_quartz", "bottom"))
    m.clear(nx0 + 1, 1, az, nx1 - 1, NH - 2, az)
    m.fill(nx0 + 1, 1, az, nx1 - 1, 1, az, slab("smooth_quartz"))
    m.set(acx, 2, az - r + 1, "minecraft:lectern[facing=south,has_book=false,powered=false]")
    m.set(acx, 1, az - r + 1, slab("smooth_quartz", "bottom"))
    for x in (acx - 2, acx + 2):
        m.set(x, 2, az - r + 2, stairs("spruce", "north"))
    m.set(acx, NH - 3, az - 1, "minecraft:red_wall_banner[facing=south]")
    # apse half dome (stepped)
    for k in range(r + 1):
        rr = r - k
        for z in range(az - rr, az + 1):
            for x in range(acx - rr, acx + rr + 1):
                if rr - 0.5 < math.hypot(x - acx, z - az) <= rr + 0.5:
                    m.set(x, NH - 1 + k // 1, z, stairs("brick", "south") if z < az else slab("brick"))
    # roofs: lean-to over the aisles, gable over the nave
    for x in range(x0 - 1, nx0 + 1):
        y = AH + 1 + (x - (x0 - 1)) // 2
        for z in range(az - 1, z1 - 2):
            m.set(x, y, z, stairs("brick", "east"))
    for x in range(nx1, x1 + 2):
        y = AH + 1 + ((x1 + 1) - x) // 2
        for z in range(az - 1, z1 - 2):
            m.set(x, y, z, stairs("brick", "west"))
    d.gable_roof(m, nx0, az, nx1, z1 - 4, NH + 1, axis="z", overhang=1, gable=WALL)
    # entrance portico with 6 columns and pediment
    pz = z1
    m.fill(x0 + 2, 0, z1 - 3, x1 - 2, 0, z1, MARBLE_C)
    for x in range(x0 + 2, x1 - 1, 3):
        d.column(m, x, pz - 1, 1, AH)
    for i in range(3):
        m.fill(x0 + 2, 0, z1 - i + 1 if False else z1, x1 - 2, 0, z1, stairs("stone_brick", "north")) if i == 0 else None
    d.entablature(m, x0 + 2, z1 - 4, x1 - 2, pz - 1, AH + 1)
    d.gable_roof(m, x0 + 2, z1 - 4, x1 - 2, pz - 1, AH + 3, axis="z", overhang=0, ridge_post=False)
    d.pediment(m, x0 + 2, x1 - 2, pz - 1, AH + 3)
    m.clear((x0 + x1) // 2 - 1, 1, z1 - 4, (x0 + x1) // 2 + 1, 4, z1 - 4)
    door(m, (x0 + x1) // 2 - 1, 1, z1 - 4, double=True, wood="dark_oak")
    return m


# ===================================================================== thermae (baths)
def thermae():
    W, D = 31 + 2 * M, 33 + 2 * M
    m = Model(W, 22, D)
    x0, z0, x1, z1 = M, M, W - 1 - M, D - 1 - M
    m.fill(0, 0, 0, W - 1, 0, D - 1, "minecraft:stone_bricks")
    H = 7
    # palaestra (exercise court) in the south with a colonnade
    pz0 = z1 - 11
    m.fill(x0, 0, pz0, x1, 0, z1, "minecraft:sandstone")
    m.walls(x0, 1, pz0, x1, 3, z1, WALL); m.walls(x0, 1, pz0, x1, 1, z1, PLINTH)
    m.walls(x0, 4, pz0, x1, 4, z1, slab("smooth_sandstone"))
    cx = (x0 + x1) // 2
    m.clear(cx - 2, 1, z1, cx + 2, 4, z1)
    for x in (cx - 3, cx + 3):
        d.column(m, x, z1, 1, 5); m.set(x, 6, z1, d.GOLD)
    for x in range(x0 + 2, x1 - 1, 3):
        d.column(m, x, pz0 + 2, 1, 4)
    m.fill(x0 + 1, 5, pz0 + 1, x1 - 1, 5, pz0 + 2, slab("brick"))
    for x in (x0 + 4, x1 - 4):
        cypress(m, x, z1 - 3)
    m.set(cx, 1, z1 - 4, d.wall_post("stone_brick")); m.set(cx, 2, z1 - 4, d.GOLD)
    # main block: frigidarium (west), tepidarium (middle), caldarium with dome (east)
    bz0, bz1 = z0, pz0
    m.fill(x0, 0, bz0, x1, 0, bz1, FLOOR)
    walls_dressed(m, x0, bz0, x1, bz1, 1, H)
    for x in range(x0 + 3, x1 - 2, 4):
        d.window(m, x, 3, bz0, "north", h=3)
    for z in range(bz0 + 3, bz1 - 1, 4):
        d.window(m, x0, 3, z, "west", h=3); d.window(m, x1, 3, z, "east", h=3)
    w1, w2 = x0 + 10, x1 - 10
    for xw in (w1, w2):
        m.fill(xw, 1, bz0 + 1, xw, H - 1, bz1 - 1, WALL); m.fill(xw, 1, bz0 + 1, xw, 1, bz1 - 1, PLINTH)
        m.clear(xw, 1, (bz0 + bz1) // 2 - 1, xw, 3, (bz0 + bz1) // 2 + 1)
    for xa, xb in ((x0 + 1, w1 - 1), (w1 + 1, w2 - 1), (w2 + 1, x1 - 1)):
        mosaic(m, xa, bz0 + 1, xb, bz1 - 1, a=MARBLE_A, b="minecraft:light_blue_terracotta", c="minecraft:cyan_terracotta")
    # pools: cold (frigidarium) and hot (caldarium); tepidarium with benches
    for (xa, xb, hot) in ((x0 + 2, w1 - 2, False), (w2 + 2, x1 - 2, True)):
        za, zb = bz0 + 3, bz1 - 3
        m.fill(xa, 0, za, xb, 0, zb, TRIM)
        m.fill(xa + 1, 0, za + 1, xb - 1, 0, zb - 1, WATER)
        m.fill(xa + 1, -0, za + 1, xb - 1, 0, za + 1, stairs("smooth_quartz", "south")) if False else None
        for x in range(xa, xb + 1):
            m.set(x, 1, za, slab("smooth_quartz")); m.set(x, 1, zb, slab("smooth_quartz"))
        for z in range(za, zb + 1):
            m.set(xa, 1, z, slab("smooth_quartz")); m.set(xb, 1, z, slab("smooth_quartz"))
        m.set((xa + xb) // 2, 1, za, "minecraft:air")
        if hot:
            for (x, z) in ((xa + 1, za + 1), (xb - 1, zb - 1)):
                m.set(x, 0, z, "minecraft:magma_block")
    for z in range(bz0 + 2, bz1 - 1, 2):
        m.set(w1 + 1, 1, z, stairs("smooth_quartz", "west")); m.set(w2 - 1, 1, z, stairs("smooth_quartz", "east"))
    m.set((w1 + w2) // 2, 1, (bz0 + bz1) // 2, "minecraft:water_cauldron[level=3]")
    # entrance from the palaestra
    m.clear(cx - 1, 1, bz1, cx + 1, 3, bz1)
    m.set(cx - 1, 3, bz1, stairs("smooth_quartz", "east", "top")); m.set(cx + 1, 3, bz1, stairs("smooth_quartz", "west", "top"))
    # roofs: gable over frigidarium + tepidarium, dome over the caldarium; furnace at the back
    d.cornice(m, x0, bz0, x1, bz1, H)
    d.gable_roof(m, x0, bz0, w2, bz1, H + 1, axis="x", overhang=1, gable=WALL)
    m.fill(w2 + 1, H, bz0 + 1, x1 - 1, H, bz1 - 1, FLOOR)
    for x in range(w2, x1 + 1):
        for z in range(bz0, bz1 + 1):
            if m.get(x, H, z) == "minecraft:air":
                m.set(x, H, z, FLOOR)
    dcx, dcz = (w2 + x1) // 2, (bz0 + bz1) // 2
    d.dome(m, dcx, dcz, min((x1 - w2) // 2, (bz1 - bz0) // 2), H + 1, block="minecraft:smooth_stone", oculus=1)
    m.set(dcx, H, dcz, "minecraft:glass")
    m.fill(x1 - 3, 1, bz0 - 1 if bz0 > 0 else bz0, x1 - 2, 1, bz0 - 1 if bz0 > 0 else bz0, "minecraft:furnace[facing=north,lit=true]")
    m.set(x1 - 4, 1, bz0 - 1 if bz0 > 0 else bz0, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    return m


# ===================================================================== output
BUILDINGS = {
    "civil/domus{l}": (domus, range(1, 6)),
    "civil/insula{l}": (insula, range(1, 6)),
    "religion/temple": (lambda _: temple(), [0]),
    "civic/forum": (lambda _: forum(), [0]),
    "civic/basilica": (lambda _: basilica(), [0]),
    "civic/thermae": (lambda _: thermae(), [0]),
}


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "..",
                                                            "src/main/resources/blueprints/rebuildrome/roma")
    out = os.path.abspath(out)
    for name, (fn, levels) in BUILDINGS.items():
        for lvl in levels:
            rel = name.format(l=lvl) + ".blueprint"
            m = fn(lvl)
            trim(m)
            os.makedirs(os.path.dirname(os.path.join(out, rel)), exist_ok=True)
            m.save(os.path.join(out, rel), rel, (m.sx // 2, 1, m.sz - 1 - M))
            print("wrote", rel, f"{m.sx}x{m.sy}x{m.sz}")
    for rel, fn in {**walls.PIECES, **monuments.PIECES}.items():
        m, off = fn()
        trim(m)
        path = os.path.join(out, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        m.save(path, rel + ".blueprint", off)
        print("wrote", rel + ".blueprint", f"{m.sx}x{m.sy}x{m.sz}")
    # dev-only composite of the wall set for the client autotest gallery (outside the Roma pack folder)
    m, off = walls.preview()
    trim(m)
    dev = os.path.join(os.path.dirname(out), "dev")
    os.makedirs(dev, exist_ok=True)
    m.save(os.path.join(dev, "walls_preview.blueprint"), "walls_preview.blueprint", off)
    m, off = monuments.bridge_preview()
    trim(m)
    m.save(os.path.join(dev, "bridge_preview.blueprint"), "bridge_preview.blueprint", off)
    m, off = monuments.aqueduct_preview()
    trim(m)
    m.save(os.path.join(dev, "aqueduct_preview.blueprint"), "aqueduct_preview.blueprint", off)
    with open(os.path.join(out, "pack.json"), "w") as f:
        json.dump({"version": "1", "pack-format": 1, "name": "Roma", "authors": ["Rebuild Rome"],
                   "desc": "Römische Prachtbauten: Tempel, Forum, Basilika, Thermen, Domus, Insula, Stadtmauer mit Türmen und Tor.",
                   "mods": ["structurize"], "icon": "icon.png"}, f, indent=2)


if __name__ == "__main__":
    main()
