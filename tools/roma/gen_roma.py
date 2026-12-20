"""Generates the Rebuild Rome "Roma" blueprints (Structurize format).

    python3 tools/roma/gen_roma.py [out_dir]

Default out_dir: src/main/resources/blueprints/rebuildrome/roma (shipped in the mod jar as a Structurize pack).
Buildings: domus 1–5 (house with atrium and peristyle), insula 1–5 (brick apartment block, one storey per level),
temple (podium temple, landmark). Entrances face south (+z).
"""
import os, sys, json
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, stairs, slab, gable_roof, hip_roof

# ---------------------------------------------------------------- palette
PLINTH = "minecraft:stone_bricks"
FLOOR = "minecraft:smooth_stone"
MOSAIC_A = "minecraft:smooth_quartz"
MOSAIC_B = "minecraft:terracotta"
WALL = "minecraft:calcite"
WALL_BAND = "minecraft:smooth_sandstone"
COLUMN = "minecraft:quartz_pillar[axis=y]"
CAPITAL = "minecraft:chiseled_quartz_block"
BRICK = "minecraft:bricks"
ROOF = "brick"
WOOD = "minecraft:spruce_planks"
DOOR_L = "minecraft:spruce_door[facing=south,half={h},hinge=left,open=false,powered=false]"
DOOR_R = "minecraft:spruce_door[facing=south,half={h},hinge=right,open=false,powered=false]"
BARS = "minecraft:iron_bars"
SHUTTER = "minecraft:spruce_trapdoor[facing={f},half=top,open=true,powered=false,waterlogged=false]"
GRASS = "minecraft:grass_block[snowy=false]"
WATER = "minecraft:water[level=0]"
LANTERN = "minecraft:lantern[hanging=true,waterlogged=false]"


def door(m, x, y, z, double=False):
    m.set(x, y, z, DOOR_L.format(h="lower")); m.set(x, y + 1, z, DOOR_L.format(h="upper"))
    if double:
        m.set(x + 1, y, z, DOOR_R.format(h="lower")); m.set(x + 1, y + 1, z, DOOR_R.format(h="upper"))


def mosaic(m, x0, z0, x1, z1, y=0):
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            border = x in (x0, x1) or z in (z0, z1)
            m.set(x, y, z, MOSAIC_B if border or (x + z) % 4 == 0 else MOSAIC_A)


def column(m, x, z, y0, y1):
    for y in range(y0, y1):
        m.set(x, y, z, COLUMN)
    m.set(x, y1, z, CAPITAL)


def plaster_walls(m, x0, z0, x1, z1, y0, h):
    """Walls with an andesite plinth, plaster and a sandstone band under the eaves."""
    m.walls(x0, y0, z0, x1, y0, z1, PLINTH)
    m.walls(x0, y0 + 1, z0, x1, y0 + h - 2, z1, WALL)
    m.walls(x0, y0 + h - 1, z0, x1, y0 + h - 1, z1, WALL_BAND)


# ---------------------------------------------------------------- domus
DW, DD = 17, 23  # footprint of all levels (level 5 size)


def domus(level):
    m = Model(DW, 14, DD)
    # ground layer: garden lawn everywhere first
    m.fill(0, 0, 0, DW - 1, 0, DD - 1, GRASS)
    H = 5  # wall height (y1..y5)

    # --- front block (always): two tabernae (shops) + fauces (entrance) ; z 15..22
    fz0, fz1 = 15, 22
    m.fill(0, 0, fz0, DW - 1, 0, fz1, FLOOR)
    plaster_walls(m, 0, fz0, DW - 1, fz1, 1, H)
    # shop openings to the street with counters
    for sx0, sx1 in ((1, 5), (11, 15)):
        m.clear(sx0, 1, fz1, sx1, 3, fz1)
        m.fill(sx0, 1, fz1, sx1, 1, fz1, slab("spruce", "top"))
        m.set(sx0, 1, fz1, "minecraft:barrel[facing=up,open=false]")
        m.walls(sx0 - 1, 1, fz0, sx0 - 1, H - 1, fz1, WALL) if sx0 > 1 else None
    # inner walls: shops | fauces | shops
    m.fill(6, 1, fz0, 6, H - 1, fz1, WALL); m.fill(10, 1, fz0, 10, H - 1, fz1, WALL)
    m.fill(6, 1, fz0, 6, 1, fz1, PLINTH); m.fill(10, 1, fz0, 10, 1, fz1, PLINTH)
    # fauces: corridor x7..9 with a double door on the street and a mosaic floor
    mosaic(m, 7, fz0, 9, fz1)
    door(m, 7, 1, fz1, double=True)
    m.set(9, 1, fz1, WALL); m.set(9, 2, fz1, WALL)
    m.set(8, 3, fz1, CAPITAL)  # keystone over the door
    # small barred windows up high on the street front
    for x in (3, 13):
        m.set(x, 4, fz1, BARS)
    # shop awnings (red banners would be nicer, stairs read as tiled awning)
    for x in list(range(0, 6)) + list(range(11, 17)):
        m.set(x, 4, fz1 + 1 if fz1 + 1 < DD else fz1, None)

    if level <= 2:
        # back wall of the front block, a door to the yard
        m.fill(1, 1, fz0, DW - 2, H - 1, fz0, WALL)
        m.fill(1, 1, fz0, DW - 2, 1, fz0, PLINTH)
        door(m, 8, 1, fz0)
        roof_top = gable_roof(m, 0, fz0, DW - 1, fz1, H + 1, ROOF, "x", wall=WALL, overhang=0)
        # yard: hedge fence, vegetable beds, a well
        for x in range(DW):
            m.set(x, 1, 0, "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]")
        for z in range(0, fz0):
            m.set(0, 1, z, "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]")
            m.set(DW - 1, 1, z, "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]")
        for z in range(3, 12, 3):
            m.fill(2, 0, z, 6, 0, z, "minecraft:farmland[moisture=7]")
            for x in range(2, 7):
                m.set(x, 1, z, "minecraft:wheat[age=7]" if (x + z) % 2 else "minecraft:carrots[age=7]")
        m.fill(11, 1, 6, 13, 1, 8, "minecraft:stone_bricks"); m.set(12, 1, 7, WATER)
        m.set(11, 2, 6, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
        m.set(13, 2, 6, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
        m.fill(11, 3, 6, 13, 3, 6, slab("spruce"))
        m.fill(7, 0, 1, 9, 0, fz0 - 1, "minecraft:dirt_path")
        if level == 2:
            # level 2: a pergola with vines and a bench
            for x in (2, 6):
                for z in (12, 14):
                    m.fill(x, 1, z, x, 3, z, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
            m.fill(2, 4, 12, 6, 4, 14, slab("spruce"))
        return m, roof_top

    # --- atrium block (level ≥ 3): z 6..15 (shares wall z=15 with the front block)
    az0 = 6
    m.fill(0, 0, az0, DW - 1, 0, fz0, FLOOR)
    plaster_walls(m, 0, az0, DW - 1, fz0, 1, H)
    mosaic(m, 4, az0 + 2, 12, fz0 - 2)
    # opening from fauces into the atrium
    m.clear(7, 1, fz0, 9, 3, fz0)
    # impluvium (water basin) under the compluvium opening
    ix0, iz0, ix1, iz1 = 6, 8, 10, 12
    m.fill(ix0, 0, iz0, ix1, 0, iz1, MOSAIC_A)
    m.fill(ix0 + 1, 0, iz0 + 1, ix1 - 1, 0, iz1 - 1, WATER)
    for x in range(ix0, ix1 + 1):
        m.set(x, 1, iz0, slab("smooth_quartz")); m.set(x, 1, iz1, slab("smooth_quartz"))
    for z in range(iz0, iz1 + 1):
        m.set(ix0, 1, z, slab("smooth_quartz")); m.set(ix1, 1, z, slab("smooth_quartz"))
    # four columns at the corners of the impluvium carry the roof
    for x, z in ((ix0 - 1, iz0 - 1), (ix1 + 1, iz0 - 1), (ix0 - 1, iz1 + 1), (ix1 + 1, iz1 + 1)):
        column(m, x, z, 1, H)
    # cubicula (bedrooms) along both sides with doorways
    for x in (3, 13):
        m.fill(x, 1, az0 + 1, x, H - 1, fz0 - 1, WALL)
        m.fill(x, 1, az0 + 1, x, 1, fz0 - 1, PLINTH)
        for z in (az0 + 2, az0 + 6):
            m.clear(x, 1, z, x, 2, z)
    for xr in ((1, 2), (14, 15)):
        for z in (az0 + 4,):
            m.fill(xr[0], 1, z, xr[1], H - 1, z, WALL)
        m.set(xr[0], 2, az0 + 2, "minecraft:red_bed[facing=north,occupied=false,part=foot]") if False else None
    # lantern in the atrium
    m.set(8, H - 1, az0 + 1, LANTERN)

    if level <= 4:
        m.fill(1, 1, az0, DW - 2, H - 1, az0, WALL)
        m.fill(1, 1, az0, DW - 2, 1, az0, PLINTH)
        door(m, 8, 1, az0)
        # one roof over front + atrium: hipped, open above the impluvium
        roof_top = hip_roof(m, 0, az0, DW - 1, fz1, H + 1, ROOF, overhang=0, hole=(ix0, iz0, ix1, iz1))
        # garden behind: level 4 walled with a fountain
        if level == 4:
            m.walls(0, 1, 0, DW - 1, 2, az0, WALL)
            m.walls(0, 3, 0, DW - 1, 3, az0, slab("smooth_sandstone"))
            m.clear(1, 1, 1, DW - 2, 3, az0 - 1)
            m.fill(7, 0, 2, 9, 0, 4, "minecraft:stone_bricks"); m.set(8, 0, 3, WATER)
            for x, z in ((3, 2), (13, 2), (3, 4), (13, 4)):
                m.set(x, 1, z, "minecraft:rose_bush[half=lower]"); m.set(x, 2, z, "minecraft:rose_bush[half=upper]")
        return m, roof_top

    # --- level 5: tablinum + peristyle garden (z 0..6) with a colonnade
    m.clear(7, 1, az0, 9, 3, az0)           # tablinum opening into the garden
    m.walls(0, 1, 0, DW - 1, H - 1, az0, WALL)
    m.walls(0, 1, 0, DW - 1, 1, az0, PLINTH)
    m.walls(0, H, 0, DW - 1, H, az0, WALL_BAND)
    m.clear(1, 1, 1, DW - 2, H, az0 - 1)
    m.fill(1, 0, 1, DW - 2, 0, az0 - 1, FLOOR)
    gx0, gz0, gx1, gz1 = 4, 2, 12, 4
    m.fill(gx0, 0, gz0, gx1, 0, gz1, GRASS)
    m.set(8, 0, 3, "minecraft:stone_bricks"); m.set(8, 1, 3, "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    m.set(8, 2, 3, WATER)
    for x, z in ((5, 3), (11, 3)):
        m.set(x, 1, z, "minecraft:peony[half=lower]"); m.set(x, 2, z, "minecraft:peony[half=upper]")
    for x in range(gx0 - 1, gx1 + 2, 2):
        column(m, x, gz0 - 1, 1, H - 1); column(m, x, gz1 + 1, 1, H - 1)
    roof_top = hip_roof(m, 0, 0, DW - 1, fz1, H + 1, ROOF, overhang=0, hole=(ix0, iz0, ix1, iz1))
    # second opening over the garden: remove roof cells above the garden and give them a small hip inward
    for z in range(gz0 - 1, gz1 + 2):
        for x in range(gx0 - 1, gx1 + 2):
            for y in range(H + 1, 14):
                m.set(x, y, z, None)
    for x in range(gx0 - 2, gx1 + 3):
        m.set(x, H + 1, gz0 - 2, stairs(ROOF, "north")); m.set(x, H + 1, gz1 + 2, stairs(ROOF, "south"))
    for z in range(gz0 - 2, gz1 + 3):
        m.set(gx0 - 2, H + 1, z, stairs(ROOF, "west")); m.set(gx1 + 2, H + 1, z, stairs(ROOF, "east"))
    m.fill(gx0 - 1, H, gz0 - 1, gx1 + 1, H, gz0 - 1, WALL_BAND); m.fill(gx0 - 1, H, gz1 + 1, gx1 + 1, H, gz1 + 1, WALL_BAND)
    m.fill(gx0 - 1, H, gz0 - 1, gx0 - 1, H, gz1 + 1, WALL_BAND); m.fill(gx1 + 1, H, gz0 - 1, gx1 + 1, H, gz1 + 1, WALL_BAND)
    return m, roof_top


# ---------------------------------------------------------------- insula
IW, ID = 15, 15


def insula(level):
    floors = min(5, level + 1)
    FH = 4
    m = Model(IW, floors * FH + 6, ID)
    m.fill(0, 0, 0, IW - 1, 0, ID - 1, FLOOR)
    # ground floor: arcade of shops on the south and east side, brick piers
    m.walls(0, 1, 0, IW - 1, FH, ID - 1, BRICK)
    for x0 in range(1, IW - 1, 4):
        m.clear(x0, 1, ID - 1, x0 + 2, 3, ID - 1)
        m.set(x0, 3, ID - 1, stairs("brick", "east", "top")); m.set(x0 + 2, 3, ID - 1, stairs("brick", "west", "top"))
        m.set(x0 + 1, 1, ID - 1, slab("spruce", "top")) if x0 != 5 else None
    door(m, 6, 1, ID - 1)
    m.set(6, 3, ID - 1, BRICK); m.set(7, 3, ID - 1, BRICK)
    m.fill(1, FH, 1, IW - 2, FH, ID - 2, WOOD)  # ceiling / next floor
    # upper floors: brick with travertine bands, shuttered windows, a wooden balcony on the first floor
    for f in range(1, floors):
        y0 = f * FH
        m.walls(0, y0 + 1, 0, IW - 1, y0 + FH - 1, ID - 1, BRICK)
        m.walls(0, y0 + FH, 0, IW - 1, y0 + FH, ID - 1, WALL_BAND)
        m.fill(1, y0 + FH, 1, IW - 2, y0 + FH, ID - 2, WOOD)
        for i in range(2, IW - 2, 3):
            for (x, z, face) in ((i, ID - 1, "south"), (i, 0, "north"), (IW - 1, i, "east"), (0, i, "west")):
                m.set(x, y0 + 2, z, "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
                m.set(x, y0 + 3, z, "minecraft:spruce_planks")
        if f == 1:
            # loggia: recessed balcony over the entrance with columns and a railing
            m.clear(4, y0 + 1, ID - 1, 10, y0 + 3, ID - 1)
            for x in (4, 7, 10):
                column(m, x, ID - 1, y0 + 1, y0 + 3)
            for x in (5, 6, 8, 9):
                m.set(x, y0 + 1, ID - 1, "minecraft:spruce_fence[east=true,north=false,south=false,waterlogged=false,west=true]")
            m.fill(4, y0 + 1, ID - 2, 10, y0 + 3, ID - 2, None)
            m.fill(4, y0 + 1, ID - 3, 10, y0 + 3, ID - 3, BRICK)
            door(m, 7, y0 + 1, ID - 3)
    m.walls(0, FH, 0, IW - 1, FH, ID - 1, WALL_BAND)
    # inner light well (courtyard) for bigger insulae
    if floors >= 3:
        m.clear(5, 1, 5, 9, floors * FH, 9)
        m.walls(5, 1, 5, 9, floors * FH, 9, WALL)
        m.clear(6, 1, 6, 8, floors * FH + 2, 8)
        m.fill(6, 0, 6, 8, 0, 8, MOSAIC_A); m.set(7, 0, 7, WATER)
    top = hip_roof(m, 0, 0, IW - 1, ID - 1, floors * FH + 1, ROOF, overhang=0,
                   hole=(6, 6, 8, 8) if floors >= 3 else None)
    return m, top


# ---------------------------------------------------------------- temple
def temple():
    W, D = 15, 27
    m = Model(W, 20, D)
    P = 3  # podium height
    m.fill(0, 0, 0, W - 1, P, D - 1, "minecraft:stone_bricks")
    m.fill(0, P, 0, W - 1, P, D - 1, "minecraft:smooth_stone")
    # front stairs over the full width (south)
    for i in range(P):
        m.fill(1, i + 1, D - 1 - (P - 1 - i) * 1, W - 2, i + 1, D - 1 - (P - 1 - i) * 1, stairs("stone_brick", "north"))
        m.fill(1, 1, D - 1 - (P - 1 - i), W - 2, i, D - 1 - (P - 1 - i), "minecraft:stone_bricks")
    m.clear(1, P, D - 3, W - 2, P, D - 1)
    for i in range(3):
        z = D - 1 - i
        m.fill(1, P - i, z, W - 2, P - i, z, stairs("stone_brick", "north"))
        m.fill(1, 0, z, W - 2, P - i - 1, z, "minecraft:stone_bricks")
    CH = 8
    floor = P + 1
    # portico: 6 columns at the front, 2 rows deep
    for z in (D - 4, D - 8):
        for x in range(1, W, 2 if W > 12 else 2):
            if x in (1, 3, 5, 9, 11, 13) or x == 7:
                column(m, x, z, floor, floor + CH - 1)
    # cella
    cz0, cz1 = 2, D - 10
    m.walls(2, floor, cz0, W - 3, floor + CH - 1, cz1, "minecraft:smooth_quartz")
    m.walls(2, floor, cz0, W - 3, floor, cz1, PLINTH)
    m.clear(6, floor, cz1, 8, floor + 4, cz1)
    door(m, 6, floor, cz1, double=True)
    m.set(8, floor, cz1, "minecraft:smooth_quartz"); m.set(8, floor + 1, cz1, "minecraft:smooth_quartz")
    mosaic(m, 3, cz0 + 1, W - 4, cz1 - 1, y=P)
    # cult statue base + braziers
    m.fill(6, floor, cz0 + 1, 8, floor, cz0 + 2, "minecraft:chiseled_stone_bricks")
    m.set(7, floor + 1, cz0 + 1, "minecraft:gold_block")
    for x in (4, 10):
        m.set(x, floor, cz0 + 3, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    # side columns along the cella (peripteral look)
    for z in range(cz0, cz1 + 1, 3):
        column(m, 0, z, floor, floor + CH - 1); column(m, W - 1, z, floor, floor + CH - 1)
    # entablature + pediment roof
    eb = floor + CH
    m.fill(0, eb, 0, W - 1, eb, D - 2, "minecraft:smooth_quartz")
    top = gable_roof(m, 0, 0, W - 1, D - 2, eb + 1, ROOF, ridge_axis="z", wall="minecraft:smooth_quartz", overhang=0)
    # pediment front & back in quartz (tympanum)
    return m, top


def trim(m):
    """Shrinks the model height to the used blocks + 1."""
    ys = [y for (_, y, _) in m.blocks]
    m.sy = max(ys) + 2 if ys else 1
    return m


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "..",
                                                            "src/main/resources/blueprints/rebuildrome/roma")
    out = os.path.abspath(out)
    for sub in ("civil", "religion"):
        os.makedirs(os.path.join(out, sub), exist_ok=True)
    written = []
    for lvl in range(1, 6):
        m, _ = domus(lvl); trim(m)
        p = os.path.join(out, "civil", f"domus{lvl}.blueprint"); m.save(p, f"civil/domus{lvl}.blueprint", (8, 1, DD - 1)); written.append(p)
        m, _ = insula(lvl); trim(m)
        p = os.path.join(out, "civil", f"insula{lvl}.blueprint"); m.save(p, f"civil/insula{lvl}.blueprint", (7, 1, ID - 1)); written.append(p)
    m, _ = temple(); trim(m)
    p = os.path.join(out, "religion", "temple.blueprint"); m.save(p, "religion/temple.blueprint", (7, 1, 26)); written.append(p)
    with open(os.path.join(out, "pack.json"), "w") as f:
        json.dump({"version": "1", "pack-format": 1, "name": "Rebuild Rome – Roma", "authors": ["Rebuild Rome"],
                   "desc": "Römische Gebäude: Domus, Insula, Tempel.", "mods": ["structurize"], "icon": ""}, f, indent=2)
    for p in written:
        print("wrote", os.path.relpath(p))


if __name__ == "__main__":
    main()
