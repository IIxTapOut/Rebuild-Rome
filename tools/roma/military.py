"""Roman military buildings for the Roma pack: limes watchtower, limes palisade with ditch, auxiliary fort (castellum).

Front = south (+z) = the enemy side for the limes pieces. Run from gen_roma.py.
"""
from voxel import Model, stairs, slab
import details as d
import ornament as o
import walls as w

LOG = "minecraft:stripped_spruce_log[axis=y]"
PLANKS = "minecraft:spruce_planks"
WALL = "minecraft:calcite"
PLINTH = "minecraft:stone_bricks"
GRASS = "minecraft:grass_block[snowy=false]"
AIR = "minecraft:air"
TILE = w.TILE
G2 = 2                      # limes pieces reach 2 layers below the ground (ditch)


def turris_limitis():
    """Limes watchtower after the reconstructions on the German limes: plastered stone tower 5x5, three storeys,
    entrance on the first floor by a ladder, wooden gallery round the top floor, shallow tiled roof, signal brazier."""
    sx = 11
    m = Model(sx, 22, sx)
    x0, z0, x1, z1 = 3, 3, 7, 7
    for x in range(sx):
        for z in range(sx):
            m.set(x, 0, z, GRASS)
    F1, F2, TOP = 5, 9, 13
    for y in range(1, TOP + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                edge = x in (x0, x1) or z in (z0, z1)
                if edge:
                    corner = x in (x0, x1) and z in (z0, z1)
                    st = PLINTH if y <= 2 else ("minecraft:smooth_sandstone" if corner and y % 2 else WALL)
                    if y in (F1, F2):
                        st = "minecraft:stripped_spruce_wood[axis=y]" if corner else st
                    m.set(x, y, z, st)
    for f in (F1, F2):
        m.fill(x0 + 1, f, z0 + 1, x1 - 1, f, z1 - 1, PLANKS)
        # beam ends sticking out
        for x in (x0 + 1, x1 - 1):
            m.set(x, f, z0 - 1, "minecraft:stripped_spruce_log[axis=z]"); m.set(x, f, z1 + 1, "minecraft:stripped_spruce_log[axis=z]")
    d.plinth_step(m, x0, z0, x1, z1, 1)
    # first-floor door on the inside (north) reached by a ladder, no ground door
    cx = (x0 + x1) // 2
    m.set(cx, F1 + 1, z0, f"minecraft:spruce_door[facing=north,half=lower,hinge=left,open=false,powered=false]")
    m.set(cx, F1 + 2, z0, f"minecraft:spruce_door[facing=north,half=upper,hinge=left,open=false,powered=false]")
    for y in range(1, F1 + 1):
        m.set(cx, y, z0 - 1, "minecraft:ladder[facing=north,waterlogged=false]")
    m.set(cx, F1 + 3, z0, "minecraft:chiseled_sandstone")
    # small windows, ladder inside to the top floor
    for (x, z, f) in ((cx, z1, "south"), (x0, cx, "west"), (x1, cx, "east")):
        m.set(x, F1 + 2, z, "minecraft:spruce_trapdoor[facing=" + f + ",half=top,open=true,powered=false,waterlogged=false]")
    for y in range(F1 + 1, F2 + 1):
        m.set(x1 - 1, y, z1 - 1, "minecraft:ladder[facing=west,waterlogged=false]")
    # top floor: open windows on all sides onto the gallery
    for (x, z) in ((cx, z0), (cx, z1), (x0, cx), (x1, cx)):
        m.set(x, F2 + 1, z, AIR); m.set(x, F2 + 2, z, AIR)
    # gallery: plank floor round the tower, railing of fences, posts carrying the roof eaves
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                m.set(x, F2, z, slab("spruce", "top"))
                corner = x in (x0 - 1, x1 + 1) and z in (z0 - 1, z1 + 1)
                if corner:
                    for y in range(F2 + 1, TOP + 1):
                        m.set(x, y, z, "minecraft:stripped_spruce_log[axis=y]")
                else:
                    sides = {"east": x < x1 + 1 and z in (z0 - 1, z1 + 1), "west": x > x0 - 1 and z in (z0 - 1, z1 + 1),
                             "north": z > z0 - 1 and x in (x0 - 1, x1 + 1), "south": z < z1 + 1 and x in (x0 - 1, x1 + 1)}
                    m.set(x, F2 + 1, z, d.fence("spruce", **sides))
    # braces under the gallery
    for (x, z, f) in ((cx, z0 - 1, "south"), (cx, z1 + 1, "north"), (x0 - 1, cx, "east"), (x1 + 1, cx, "west")):
        m.set(x, F2 - 1, z, stairs("spruce", f, "top"))
    d.low_hip_roof(m, x0 - 1, z0 - 1, x1 + 1, z1 + 1, TOP + 1)
    m.set(cx, TOP, cx, d.lantern(True))
    # signal fire on a stone base next to the tower, wood pile
    m.set(x1 + 2, 1, z1 + 2, PLINTH); m.set(x1 + 2, 2, z1 + 2, "minecraft:campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]")
    for z in (z0 - 2, z0 - 1):
        m.set(x1 + 2, 1, z, "minecraft:spruce_log[axis=x]")
    furnish = [(x0 + 1, F2 + 1, z0 + 1, "minecraft:barrel[facing=up,open=false]"),
               (x0 + 1, F1 + 1, z1 - 2, "minecraft:red_bed[facing=north,occupied=false,part=head]"),
               (x0 + 1, F1 + 1, z1 - 1, "minecraft:red_bed[facing=north,occupied=false,part=foot]"),
               (x1 - 1, F1 + 1, z0 + 1, "minecraft:chest[facing=west,type=single,waterlogged=false]")]
    for (x, y, z, st) in furnish:
        m.set(x, y, z, st)
    return m, (cx, 1, cx)


def vallum():
    """Limes segment (8 long): ditch outside (south), earth bank, palisade of pointed oak posts with a walkway behind.
    Reaches 2 layers below the ground for the ditch."""
    sx, sz = 8, 13
    m = Model(sx, 12, sz)
    g = G2
    for x in range(sx):
        for z in range(sz):
            for y in range(0, g + 1):
                m.set(x, y, z, "minecraft:dirt" if y < g else GRASS)
        # ditch (V shaped), z 9..12
        for z, depth in ((9, 1), (10, 2), (11, 2), (12, 1)):
            for y in range(g - depth + 1, g + 1):
                m.set(x, y, z, AIR)
            m.set(x, g - depth, z, "minecraft:coarse_dirt")
        # bank behind the palisade (z 4..7) one block high, palisade at z 7
        for z in range(3, 7):
            m.set(x, g + 1, z, "minecraft:coarse_dirt" if z > 3 else "minecraft:dirt_path")
        for y in range(g + 1, g + 6):
            m.set(x, y, 7, "minecraft:stripped_oak_log[axis=y]" if (x % 2 == 0) else "minecraft:oak_log[axis=y]")
        m.set(x, g + 6, 7, d.fence("oak") if x % 2 == 0 else stairs("oak", "south"))
        # walkway on posts behind the palisade
        m.set(x, g + 3, 6, slab("spruce", "top"))
        if x % 4 == 0:
            for y in range(g + 2, g + 3):
                m.set(x, y, 6, d.fence("spruce"))
            m.set(x, g + 3, 5, slab("spruce", "top"))
        # berm stones
        m.set(x, g, 8, "minecraft:gravel")
    for x in (2, 6):
        m.set(x, g + 4, 6, d.lantern(False))
    return m, (sx // 2, g + 1, 7)


# ------------------------------------------------------------------ auxiliary fort
def crenellate(m, x0, z0, x1, z1, top):
    """Battlement on a flat tower top: stone-tile platform, parapet with merlons."""
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            m.set(x, top, z, TILE)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                m.set(x, top + 1, z, w.CUT)
                if (x + z) % 2 == 0:
                    m.set(x, top + 2, z, w.ashlar(x, top + 2, z)); m.set(x, top + 3, z, slab("smooth_sandstone"))
                else:
                    m.set(x, top + 2, z, slab("smooth_sandstone"))


def castellum_fort():
    """Auxiliary fort (castellum) in the classic playing-card plan: stone curtain wall with corner towers and four
    gates, principia with court and shrine of the standards, commander's house, granary, four barrack blocks."""
    import gen_roma as g
    W, D = 53, 63
    m = Model(W, 26, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    wx0, wz0, wx1, wz1 = 5, 5, W - 6, D - 6           # wall centre lines
    cxm = W // 2
    gate_x = (cxm - 3, cxm + 3)                       # north/south gate gap (towers outside it)
    vz = 24                                           # via principalis centre
    gate_z = (vz - 3, vz + 3)
    # curtain walls (runs between corner towers and gate towers)
    def run_x(z, outside, a, b):
        if b >= a:
            w.wall_run(m, b - a + 1, outside, a, z)

    def run_z(x, outside, a, b):
        if b >= a:
            w.wall_run(m, b - a + 1, outside, x, a)
    # runs stop where the corner towers (7x7) and the gate towers (7x7 at +-6 from the gate axis) begin
    run_x(wz1, "south", wx0 + 4, gate_x[0] - 7); run_x(wz1, "south", gate_x[1] + 7, wx1 - 4)
    run_x(wz0, "north", wx0 + 4, gate_x[0] - 7); run_x(wz0, "north", gate_x[1] + 7, wx1 - 4)
    run_z(wx0, "west", wz0 + 4, gate_z[0] - 7); run_z(wx0, "west", gate_z[1] + 7, wz1 - 4)
    run_z(wx1, "east", wz0 + 4, gate_z[0] - 7); run_z(wx1, "east", gate_z[1] + 7, wz1 - 4)
    # corner towers 9x9 on the corners
    for (tx, tz) in ((wx0, wz0), (wx1, wz0), (wx0, wz1), (wx1, wz1)):
        w.tower(m, tx - 3, tz - 3, tx + 3, tz + 3, 12, floors=(w.WALK,), banner=None, roof=False,
                passages=[("east" if tx == wx0 else "west", tz, w.WALK + 1), ("south" if tz == wz0 else "north", tx, w.WALK + 1)],
                windows=[("south" if tz == wz1 else "north", tx, w.WALK + 2), ("west" if tx == wx0 else "east", tz, w.WALK + 2)],
                door=("north" if tz == wz1 else "south", tx + (2 if tx == wx0 else -2)),
                ladder=(tx + (-2 if tx == wx0 else 2), tz + (2 if tz == wz1 else -2), "east" if tx == wx0 else "west"))
        crenellate(m, tx - 3, tz - 3, tx + 3, tz + 3, 12)
    # gates: two square towers (7x7) either side of a 5-wide arched passage
    def gate(cx, cz, along_x, outside):
        for sgn in (-1, 1):
            if along_x:
                tx0, tz0 = cx + sgn * 6 - 3, cz - 3
            else:
                tx0, tz0 = cx - 3, cz + sgn * 6 - 3
            tx1, tz1 = tx0 + 6, tz0 + 6
            inward = {"south": "north", "north": "south", "east": "west", "west": "east"}[outside]
            w.tower(m, tx0, tz0, tx1, tz1, 13, floors=(w.WALK,), roof=False,
                    windows=[(outside, (tx0 + tx1) // 2 if along_x else (tz0 + tz1) // 2, w.WALK + 2)],
                    slits=[(outside, (tx0 + tx1) // 2 if along_x else (tz0 + tz1) // 2, 4)],
                    door=(inward, (tx0 + tx1) // 2 if along_x else (tz0 + tz1) // 2),
                    banner=(outside, (tx0 + tx1) // 2 if along_x else (tz0 + tz1) // 2, 11),
                    passages=[(("west" if sgn > 0 else "east") if along_x else ("north" if sgn > 0 else "south"),
                               cz if along_x else cx, w.WALK + 1)])
            crenellate(m, tx0, tz0, tx1, tz1, 13)
        # passage with arch and bridge over it
        for a in range(-2, 3):
            for b in range(-3, 4):
                x, z = (cx + a, cz + b) if along_x else (cx + b, cz + a)
                m.set(x, 0, z, TILE)
                for y in range(1, 6):
                    m.set(x, y, z, AIR)
                for y in range(6, w.WALK + 1):
                    m.set(x, y, z, w.face(x, y, z) if abs(b) == 3 else (w.TILE if y == w.WALK else AIR))
                if abs(b) == 3:
                    m.set(x, w.WALK + 1, z, w.CUT)
                    if (x + z) % 2 == 0:
                        m.set(x, w.WALK + 2, z, slab("smooth_sandstone"))
        for b in (-3, 3):
            for a in (-2, 2):
                x, z = (cx + a, cz + b) if along_x else (cx + b, cz + a)
                f = ("west" if a < 0 else "east") if along_x else ("north" if a < 0 else "south")
                m.set(x, 5, z, stairs("sandstone", f, "top"))
            x, z = (cx, cz + b) if along_x else (cx + b, cz)
            m.set(x, 6, z, w.KEY)
    gate(cxm, wz1, True, "south"); gate(cxm, wz0, True, "north")
    gate(wx0, vz, False, "west"); gate(wx1, vz, False, "east")
    # roads: via principalis (x), via praetoria (z, south), via decumana (z, north)
    for x in range(wx0 + 3, wx1 - 2):
        for z in range(vz - 2, vz + 3):
            m.set(x, 0, z, TILE if abs(z - vz) < 2 else "minecraft:gravel")
    for z in range(vz + 3, wz1 - 2):
        for x in range(cxm - 2, cxm + 3):
            m.set(x, 0, z, TILE if abs(x - cxm) < 2 else "minecraft:gravel")
    for z in range(wz0 + 3, vz - 15):
        for x in range(cxm - 1, cxm + 2):
            m.set(x, 0, z, "minecraft:gravel")
    # intervallum road inside the wall
    for x in range(wx0 + 3, wx1 - 2):
        for z in (wz0 + 3, wz1 - 3):
            if m.get(x, 0, z) == GRASS:
                m.set(x, 0, z, "minecraft:dirt_path")
    for z in range(wz0 + 3, wz1 - 2):
        for x in (wx0 + 3, wx1 - 3):
            if m.get(x, 0, z) == GRASS:
                m.set(x, 0, z, "minecraft:dirt_path")
    # ---------- principia (HQ) facing the via principalis
    px0, px1, pz0, pz1 = cxm - 8, cxm + 8, vz - 15, vz - 3
    H = 6
    m.fill(px0, 0, pz0, px1, 0, pz1, g.FLOOR)
    g.walls_dressed(m, px0, pz0, px1, pz1, 1, H)
    # court with portico, rooms at the back incl. the shrine of the standards (aedes)
    ax0, ax1 = cxm - 2, cxm + 2
    m.fill(px0 + 1, 1, pz0 + 4, px1 - 1, H - 1, pz0 + 4, g.WALL)
    m.fill(px0 + 1, 1, pz0 + 4, px1 - 1, 1, pz0 + 4, g.PLINTH)
    for x in (px0 + 5, ax0 - 1, ax1 + 1, px1 - 5):
        m.fill(x, 1, pz0 + 1, x, H - 1, pz0 + 3, g.WALL)
    m.clear(ax0, 1, pz0 + 4, ax1, 4, pz0 + 4)
    for x in (ax0, ax1):
        d.column(m, x, pz0 + 4, 1, 5)
    g.mosaic(m, ax0, pz0 + 1, ax1, pz0 + 3, c="rebuildrome:gilded_stone")
    # aquila: golden eagle on a pole with standards
    m.set(cxm, 1, pz0 + 1, "minecraft:chiseled_stone_bricks")
    m.set(cxm, 2, pz0 + 1, d.fence("dark_oak")); m.set(cxm, 3, pz0 + 1, d.fence("dark_oak"))
    m.set(cxm, 4, pz0 + 1, "rebuildrome:gilded_stone")
    for x in (cxm - 2, cxm + 2):
        m.set(x, 1, pz0 + 1, d.fence("dark_oak")); m.set(x, 2, pz0 + 1, d.fence("dark_oak"))
        m.set(x, 3, pz0 + 1, "minecraft:red_banner[rotation=0]")
    for x in (cxm - 1, cxm + 1):
        d.brazier(m, x, 1, pz0 + 3)
    for (x0r, x1r) in ((px0 + 1, px0 + 4), (px0 + 6, ax0 - 2), (ax1 + 2, px1 - 6), (px1 - 4, px1 - 1)):
        m.set((x0r + x1r) // 2, 1, pz0 + 4, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false,powered=false]")
        m.set((x0r + x1r) // 2, 2, pz0 + 4, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false,powered=false]")
        m.set(x0r, 1, pz0 + 1, "minecraft:lectern[facing=south,has_book=false,powered=false]")
        m.set(x1r, 1, pz0 + 1, "minecraft:chest[facing=south,type=single,waterlogged=false]")
    # court colonnade
    for x in range(px0 + 2, px1 - 1, 2):
        d.column(m, x, pz0 + 6, 1, H - 1)
        d.column(m, x, pz1 - 2, 1, H - 1)
    g.paving(m, px0 + 1, pz0 + 5, px1 - 1, pz1 - 1)
    m.clear(cxm - 1, 1, pz1, cxm + 1, 3, pz1)
    for x in (cxm - 2, cxm + 2):
        m.set(x, 3, pz1 + 1, "supplementaries:sconce_wall[facing=south,lit=true]")
    d.cornice(m, px0, pz0, px1, pz1, H)
    d.low_hip_roof(m, px0, pz0, px1, pz1, H + 1, holes=[(px0 + 2, pz0 + 6, px1 - 2, pz1 - 2)])
    # ---------- praetorium (east) and horreum (west)
    for (bx0, bx1, kind) in ((px1 + 3, wx1 - 4, "praetorium"), (wx0 + 4, px0 - 3, "horreum")):
        bz0, bz1 = pz0, pz1
        m.fill(bx0, 0, bz0, bx1, 0, bz1, g.FLOOR if kind == "praetorium" else "minecraft:spruce_planks")
        if kind == "horreum":
            # raised floor on stone, buttresses, vents, loading ramp
            g.walls_dressed(m, bx0, bz0, bx1, bz1, 1, 7)
            m.fill(bx0 + 1, 1, bz0 + 1, bx1 - 1, 1, bz1 - 1, g.PLINTH)
            m.fill(bx0 + 1, 2, bz0 + 1, bx1 - 1, 2, bz1 - 1, "minecraft:spruce_planks")
            for z in range(bz0 + 1, bz1, 3):
                for x in (bx0 - 1, bx1 + 1):
                    m.set(x, 1, z, g.PLINTH); m.set(x, 2, z, g.PLINTH)
                    m.set(x, 3, z, stairs("stone_brick", "east" if x == bx0 - 1 else "west"))
                m.set(bx0, 1, z + 1, "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
                m.set(bx1, 1, z + 1, "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
            for x in range(bx0 + 1, bx1):
                for z in range(bz0 + 1, bz1):
                    if (x + z) % 2 == 0:
                        m.set(x, 3, z, "supplementaries:sack[open=false]" if (x * z) % 3 else "minecraft:hay_block[axis=y]")
            mid = (bx0 + bx1) // 2
            m.clear(mid, 3, bz1, mid + 1, 5, bz1)
            m.set(mid, 1, bz1 + 1, stairs("stone_brick", "north")); m.set(mid + 1, 1, bz1 + 1, stairs("stone_brick", "north"))
            m.set(mid, 2, bz1 + 1, stairs("spruce", "north")); m.set(mid + 1, 2, bz1 + 1, stairs("spruce", "north"))
            d.gable_roof(m, bx0, bz0, bx1, bz1, 8, axis="z", gable=g.WALL)
        else:
            g.walls_dressed(m, bx0, bz0, bx1, bz1, 1, 5)
            mid = (bx0 + bx1) // 2
            g.door(m, mid, 1, bz1)
            g.mosaic(m, bx0 + 2, bz0 + 3, bx1 - 2, bz1 - 3)
            m.set(bx0 + 1, 1, bz0 + 1, "minecraft:red_bed[facing=south,occupied=false,part=head]")
            m.set(bx0 + 1, 1, bz0 + 2, "minecraft:red_bed[facing=south,occupied=false,part=foot]")
            m.set(bx1 - 1, 1, bz0 + 1, "minecraft:lectern[facing=west,has_book=false,powered=false]")
            m.set(bx1 - 1, 1, bz0 + 2, "minecraft:bookshelf")
            for z in (bz0 + 4, bz1 - 4):
                d.window(m, bx0, 2, z, "west", shutters="spruce"); d.window(m, bx1, 2, z, "east", shutters="spruce")
            m.set(mid, 4, (bz0 + bz1) // 2, d.lantern(True))
            d.cornice(m, bx0, bz0, bx1, bz1, 5)
            d.low_hip_roof(m, bx0, bz0, bx1, bz1, 6)
    # ---------- barrack blocks in the front part (praetentura), along z, doors to the lanes
    for (bx0, door_side) in ((wx0 + 4, "east"), (cxm - 11, "west"), (cxm + 5, "east"), (wx1 - 10, "west")):
        bx1 = bx0 + 6
        bz0, bz1 = vz + 5, wz1 - 6
        m.fill(bx0, 0, bz0, bx1, 0, bz1, "minecraft:spruce_planks")
        g.walls_dressed(m, bx0, bz0, bx1, bz1, 1, 4)
        # contubernia: rooms 4 long with a door each; officer's house at the end (south)
        for z in range(bz0 + 4, bz1 - 6, 4):
            m.fill(bx0 + 1, 1, z, bx1 - 1, 3, z, g.WALL)
        m.fill(bx0 + 1, 1, bz1 - 6, bx1 - 1, 3, bz1 - 6, g.WALL)
        dx = bx1 if door_side == "east" else bx0
        for z in range(bz0 + 2, bz1 - 6, 4):
            m.set(dx, 1, z, f"minecraft:spruce_door[facing={door_side},half=lower,hinge=left,open=false,powered=false]")
            m.set(dx, 2, z, f"minecraft:spruce_door[facing={door_side},half=upper,hinge=left,open=false,powered=false]")
            ix = bx0 + 1 if door_side == "east" else bx1 - 1
            m.set(ix, 1, z + 1, "minecraft:barrel[facing=up,open=false]")
            m.set(ix, 1, z - 1, "minecraft:white_bed[facing=" + "north" + ",occupied=false,part=foot]")
            m.set(ix, 1, z - 2, "minecraft:white_bed[facing=north,occupied=false,part=head]")
            m.set((bx0 + bx1) // 2, 3, z, d.lantern(True))
        m.set(dx, 1, bz1 - 3, f"minecraft:spruce_door[facing={door_side},half=lower,hinge=left,open=false,powered=false]")
        m.set(dx, 2, bz1 - 3, f"minecraft:spruce_door[facing={door_side},half=upper,hinge=left,open=false,powered=false]")
        # veranda roof along the door side
        vx = bx1 + 1 if door_side == "east" else bx0 - 1
        for z in range(bz0, bz1 + 1):
            if (z - bz0) % 4 == 0:
                m.set(vx, 1, z, d.fence("spruce")); m.set(vx, 2, z, d.fence("spruce")); m.set(vx, 3, z, d.fence("spruce"))
        d.low_hip_roof(m, bx0, bz0, bx1, bz1, 5)
        o.shed(m, vx, bz0, vx, bz1, 4, "west" if door_side == "east" else "east")
    return m, (cxm, 1, wz1)


def campus():
    """Training ground (campus): sand yard behind a low wall with a gate, tiled portico with weapon racks at the back, a
    tribunal for the drill master, posts (pali) for sword practice, three butts for the pila, ten marked places for shield
    drill and a marching track around everything. The game finds the stations by their blocks, see TrainingService:
    stripped spruce wood = post, target = butt, smooth sandstone in the sand = drill place, packed mud = track."""
    W, D = 33, 30
    m = Model(W, 11, D)
    MC, SAND, TRACK, SPOT = "minecraft:", "minecraft:sand", "minecraft:packed_mud", "minecraft:smooth_sandstone"
    x0, x1, z0, z1 = 2, W - 3, 2, D - 4                       # outer wall
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(x0, 0, z0, x1, 0, z1, SAND)
    cx = W // 2
    # track: two wide, just inside the wall and before the portico
    tx0, tx1, tz0, tz1 = x0 + 2, x1 - 2, z0 + 6, z1 - 2
    for x in range(tx0, tx1 + 1):
        for z in range(tz0, tz1 + 1):
            if x < tx0 + 2 or x > tx1 - 2 or z < tz0 + 2 or z > tz1 - 2: m.set(x, 0, z, TRACK)
    # enclosure: plinth, white wall, tile coping; posts with lanterns every six blocks
    def wall_cell(x, z, along, post):
        m.set(x, 0, z, PLINTH); m.set(x, 1, z, PLINTH)
        if post:
            m.set(x, 2, z, MC + "chiseled_quartz_block"); m.set(x, 3, z, MC + "smooth_quartz_slab[type=bottom,waterlogged=false]")
        else: m.set(x, 2, z, MC + "brick_slab[type=bottom,waterlogged=false]")
    for x in range(x0, x1 + 1):
        if abs(x - cx) > 2: wall_cell(x, z1, "x", (x - x0) % 7 == 0 or x == x1)
    for z in range(z0, z1 + 1):
        for x in (x0, x1): wall_cell(x, z, "z", (z - z0) % 6 == 0 or z == z1)
    for (x, z) in ((x0, z1), (x1, z1), (x0, z0 + 12), (x1, z0 + 12)): m.set(x, 3, z, PLINTH); m.set(x, 4, z, d.lantern(False))
    # gate: two piers, beam with gilded letters' band, pediment of tiles
    for sx in (-3, 3):
        for y in range(0, 6): m.set(cx + sx, y, z1, PLINTH if y < 2 else MC + "quartz_bricks")
        m.set(cx + sx, 1, z1 + 1, stairs("stone_brick", "north")); m.set(cx + sx, 4, z1 + 1, w.BANNER.format("south"))
        for y in range(0, 6): m.set(cx + sx, y, z1 - 1, PLINTH if y < 2 else MC + "quartz_bricks")
    for x in range(cx - 3, cx + 4):
        for z in (z1 - 1, z1): m.set(x, 6, z, "rebuildrome:gilded_stone" if z == z1 and abs(x - cx) < 3 and (x - cx) % 2 == 0 else MC + "smooth_quartz")
        m.set(x, 6, z1 + 1, stairs("smooth_quartz", "north", "top"))
    o.gable(m, cx - 3, z1 - 1, cx + 3, z1, 7, axis="x", overhang=1, fill=MC + "smooth_quartz")
    for x in (cx - 2, cx + 2): m.set(x, 5, z1, stairs("quartz", "west" if x < cx else "east", "top"))
    for x in range(cx - 2, cx + 3):
        for z in (z1 - 1, z1, z1 + 1): m.set(x, 0, z, MC + "smooth_stone" if abs(x - cx) < 2 else PLINTH)
        m.set(x, 0, z1 + 2, MC + "gravel")
    # portico along the back
    px0, px1, back, front = x0, x1, z0, z0 + 4
    m.fill(px0, 0, back, px1, 0, front, MC + "smooth_stone")
    for x in range(px0, px1 + 1):
        m.set(x, 0, front, MC + "stone_bricks")
        for y in range(1, 6): m.set(x, y, back, PLINTH if y == 1 else MC + "red_terracotta" if y == 2 else MC + "white_concrete" if y < 5 else MC + "smooth_sandstone")
    for z in range(back, front):
        for x in (px0, px1):
            for y in range(1, 6): m.set(x, y, z, PLINTH if y == 1 else MC + "white_concrete" if y < 5 else MC + "smooth_sandstone")
    for x in range(px0, px1 + 1, 4):
        d.column(m, x, front, 1, 4, trim="rebuildrome:gilded_stone")
        for y in range(1, 6): m.set(x, y, back, MC + ("chiseled_quartz_block" if y in (1, 5) else "quartz_pillar[axis=y]"))
    for x in range(px0, px1 + 1): m.set(x, 5, front, MC + "smooth_quartz")
    o.shed(m, px0 - 1, back - 1, px1 + 1, front + 1, 6, "north")
    for x in range(px0, px1 + 1):
        for z in range(back, front):
            if m.get(x, 6, z) == AIR: m.set(x, 6, z, MC + "spruce_planks")
        for y in range(6, 9):
            if m.get(x, y, back) == AIR: m.set(x, y, back, MC + "white_concrete")
    for z in range(back, front + 1):                        # closed gables of the lean-to
        for x in (px0, px1):
            for y in range(6, 9):
                if m.get(x, y, z) == AIR and any(m.get(x, yy, z) != AIR for yy in range(y + 1, 10)): m.set(x, y, z, MC + "white_concrete")
    # racks of pila (lightning rods look like iron shanks), chests, armourer's corner, water
    for x in range(px0 + 1, px1):
        k = (x - px0) % 8
        if k in (1, 2, 3): m.set(x, 1, back + 1, MC + "spruce_planks"); m.set(x, 2, back + 1, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
        elif k == 5: m.set(x, 1, back + 1, MC + "barrel[facing=up,open=false]")
        elif k == 6: m.set(x, 1, back + 1, MC + ("grindstone[face=floor,facing=south]" if x < cx else "smithing_table"))
        elif k == 7 and x > cx: m.set(x, 1, back + 1, MC + "water_cauldron[level=3]")
        if k == 4 and (x - px0) % 4 == 0: m.set(x, 3, back + 1, w.BANNER.format("south"))
    for x in range(px0 + 2, px1, 4): m.set(x, 4, front - 1, d.lantern(True)); m.set(x, 5, front - 1, MC + "spruce_planks")
    for x in range(px0 + 2, px1, 4): m.set(x, 1, front - 1, stairs("spruce", "south"))
    # tribunal between track and butts: platform for the drill master with a standard
    bx, bz = cx, tz0 + 3
    for x in range(bx - 1, bx + 2):
        for z in (bz, bz + 1): m.set(x, 0, z, PLINTH); m.set(x, 1, z, MC + "smooth_quartz")
    m.set(bx, 1, bz + 2, stairs("smooth_quartz", "north")); m.set(bx - 1, 1, bz + 2, PLINTH); m.set(bx + 1, 1, bz + 2, PLINTH)
    m.set(bx - 1, 2, bz + 2, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"); m.set(bx + 1, 2, bz + 2, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    m.set(bx, 2, bz, d.fence("dark_oak")); m.set(bx, 3, bz, d.fence("dark_oak")); m.set(bx, 4, bz, "rebuildrome:gilded_stone"); m.set(bx, 3, bz + 1, w.BANNER.format("south"))
    # sword posts in the west, wrapped in straw
    for x in (tx0 + 4, tx0 + 8):
        for z in (tz0 + 4, tz0 + 8):
            m.set(x, 0, z, MC + "coarse_dirt"); m.set(x, 1, z, MC + "stripped_spruce_wood[axis=y]"); m.set(x, 2, z, MC + "hay_block[axis=y]"); m.set(x, 3, z, slab("spruce"))
    # butts for the pila in the east, thrown at from the south
    for i, x in enumerate((tx1 - 9, tx1 - 6, tx1 - 3)):
        z = tz0 + 3
        m.set(x, 1, z, MC + "hay_block[axis=x]"); m.set(x, 2, z, MC + "target[power=0]"); m.set(x, 3, z, slab("spruce"))
        for dx in (-1, 1): m.set(x + dx, 1, z, MC + "hay_block[axis=x]") if (i + dx) % 2 else m.set(x + dx, 1, z, d.fence("spruce"))
        m.set(x, 0, z + 9, PLINTH); m.set(x - 1, 0, z + 9, PLINTH); m.set(x + 1, 0, z + 9, PLINTH)
    # ten places for shield drill
    for x in range(tx0 + 4, tx0 + 13, 2):
        for z in (tz1 - 6, tz1 - 4): m.set(x, 0, z, SPOT)
    return m, (cx, 1, z1 + 1)


PIECES = {
    "military/turris_limitis": turris_limitis,
    "military/vallum": vallum,
    "military/castellum": castellum_fort,
    "military/campus": campus,
}
