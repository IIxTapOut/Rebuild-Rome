"""Settlement blueprints for the three later peoples: Thracians/Dacians, Scythians, Illyrians.

    python3 tools/roma/peoples.py            (also run by gen_roma.py)

Written to src/main/resources/blueprints/rebuildrome/{thracia,scythia,illyria}/. Every model: y=0 is the ground/floor
layer, entrances face south (+z), primary offset = front centre on the ground (like the Roma houses), 1-2 blocks of
yard around the walls for porches, woodpiles and fences.

Looks (from the historical record, simplified for Minecraft):
- Thracia/Dacia: houses on dry-stone plinths (murus dacicus: dressed andesite blocks), wattle-and-daub walls between
  timber posts, steep shingle roofs; granaries on stilts; the round andesite sanctuary of Sarmizegetusa with its
  "andesite sun"; vineyards (Thracian wine).
- Scythia: nomads – felt yurts (white/grey felt, red bands), covered wagons, horse corrals, a royal kurgan with
  stone stelae and horse skulls.
- Illyria: rough limestone houses with stone-slab roofs (Dalmatian style), outside stairs to the living floor,
  dry-stone garden walls, olive trees, fishing huts, a fortified chief's tower.
"""
import os, sys, math
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, stairs, slab
import details as d

AIR = "minecraft:air"
GRASS = "minecraft:grass_block[snowy=false]"
PANE = "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]"


def door(m, x, y, z, wood="spruce", facing="south", hinge="left"):
    m.set(x, y, z, f"minecraft:{wood}_door[facing={facing},half=lower,hinge={hinge},open=false,powered=false]")
    m.set(x, y + 1, z, f"minecraft:{wood}_door[facing={facing},half=upper,hinge={hinge},open=false,powered=false]")


def bed(m, x, y, z, colour, facing="north"):
    """Bed with the head at (x,z), foot one step opposite to `facing`."""
    dx, dz = d.STEP[d.OPP[facing]]
    m.set(x, y, z, f"minecraft:{colour}_bed[facing={facing},occupied=false,part=head]")
    m.set(x + dx, y, z + dz, f"minecraft:{colour}_bed[facing={facing},occupied=false,part=foot]")


def log(wood, axis="y", stripped=False):
    return f"minecraft:{'stripped_' if stripped else ''}{wood}_log[axis={axis}]"


def pot():
    return "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]"


def barrel(face="up"):
    return f"minecraft:barrel[facing={face},open=false]"


def chest(facing="south"):
    return f"minecraft:chest[facing={facing},type=single,waterlogged=false]"


def campfire(lit=True):
    return f"minecraft:campfire[facing=north,lit={'true' if lit else 'false'},signal_fire=false,waterlogged=false]"


def woodpile(m, x0, z, x1, y=1, wood="spruce", h=2):
    for x in range(x0, x1 + 1):
        for yy in range(y, y + h):
            m.set(x, yy, z, log(wood, "z"))
    for x in range(x0, x1 + 1):
        m.set(x, y + h, z, slab(wood))


def haystack(m, x, z, y=1):
    for dx, dz in ((0, 0), (1, 0), (0, 1), (1, 1)):
        m.set(x + dx, y, z + dz, "minecraft:hay_block[axis=y]")
    m.set(x, y + 1, z, "minecraft:hay_block[axis=x]")


def roof(m, x0, z0, x1, z1, base_y, block, axis="x", overhang=1, gable=None, ridge=None):
    """Plain gable roof (stairs) with a ridge of `ridge` (full block or slab) along the top; gable ends filled."""
    if axis == "x":
        a0, a1, b0, b1 = z0 - overhang, z1 + overhang, x0 - overhang, x1 + overhang
    else:
        a0, a1, b0, b1 = x0 - overhang, x1 + overhang, z0 - overhang, z1 + overhang
    steps = (a1 - a0 + 1) // 2
    for i in range(steps):
        y = base_y + i
        for b in range(b0, b1 + 1):
            if axis == "x":
                m.set(b, y, a0 + i, stairs(block, "south")); m.set(b, y, a1 - i, stairs(block, "north"))
            else:
                m.set(a0 + i, y, b, stairs(block, "east")); m.set(a1 - i, y, b, stairs(block, "west"))
        if gable:
            for a in range(a0 + i + 1, a1 - i):
                if axis == "x" and z0 <= a <= z1:
                    m.set(x0, y, a, gable); m.set(x1, y, a, gable)
                if axis == "z" and x0 <= a <= x1:
                    m.set(a, y, z0, gable); m.set(a, y, z1, gable)
    top = base_y + steps
    if (a1 - a0 + 1) % 2 == 1:
        mid = a0 + steps
        for b in range(b0, b1 + 1):
            st = ridge or slab(block)
            if axis == "x":
                m.set(b, top, mid, st)
            else:
                m.set(mid, top, b, st)
    return top


def saved(m, off=None):
    return m, off or (m.sx // 2, 1, m.sz - 2)


# ======================================================================================== THRACIA / DACIA
T_PLINTH = ["minecraft:polished_andesite", "minecraft:andesite", "minecraft:stone_bricks", "minecraft:polished_andesite"]
T_DAUB = "minecraft:mud_bricks"
T_POST = log("spruce", stripped=True)
T_BEAM = "minecraft:stripped_spruce_log[axis=x]"
T_BEAMZ = "minecraft:stripped_spruce_log[axis=z]"
T_ROOF = "spruce"
T_RIDGE = "minecraft:dark_oak_planks"


def t_plinth(m, x0, z0, x1, z1, y=1):
    """Murus dacicus course: dressed andesite blocks in a running pattern."""
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            m.set(x, y, z, T_PLINTH[(x * 3 + z) % 4])
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            m.set(x, y, z, T_PLINTH[(x + z * 3) % 4])


def t_walls(m, x0, z0, x1, z1, y0, y1, every=3):
    """Wattle-and-daub between timber posts (corners + every `every` blocks), tie beam on top."""
    m.walls(x0, y0, z0, x1, y1, z1, T_DAUB)
    for x in range(x0, x1 + 1):
        if x in (x0, x1) or (x - x0) % every == 0:
            for y in range(y0, y1 + 1):
                m.set(x, y, z0, T_POST); m.set(x, y, z1, T_POST)
    for z in range(z0, z1 + 1):
        if z in (z0, z1) or (z - z0) % every == 0:
            for y in range(y0, y1 + 1):
                m.set(x0, y, z, T_POST); m.set(x1, y, z, T_POST)
    for x in range(x0, x1 + 1):
        m.set(x, y1 + 1, z0, T_BEAM); m.set(x, y1 + 1, z1, T_BEAM)
    for z in range(z0, z1 + 1):
        m.set(x0, y1 + 1, z, T_BEAMZ); m.set(x1, y1 + 1, z, T_BEAMZ)


def t_window(m, x, y, z, facing):
    m.set(x, y, z, PANE)
    dx, dz = d.STEP[facing]
    sx, sz = (1, 0) if facing in ("north", "south") else (0, 1)
    for s in (-1, 1):
        if m.get(x + dx + s * sx, y, z + dz + s * sz) == AIR:
            m.set(x + dx + s * sx, y, z + dz + s * sz, d.trapdoor("spruce", facing, "top", True))


def thracian_house(big=False):
    W, D = (15, 15) if big else (13, 13)
    m = Model(W, 14, D)
    x0, z0, x1, z1 = 2, 2, W - 3, D - 5 if big else D - 4
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(x0, 0, z0, x1, 0, z1, "minecraft:packed_mud")
    m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, "minecraft:spruce_planks")
    t_plinth(m, x0, z0, x1, z1)
    t_walls(m, x0, z0, x1, z1, 2, 3)
    cx = (x0 + x1) // 2
    door(m, cx, 1, z1)
    m.set(cx, 3, z1, T_POST)
    for x in (x0 + 2, x1 - 2):
        t_window(m, x, 2, z1, "south")
    t_window(m, x0, 2, (z0 + z1) // 2, "west")
    t_window(m, x1, 2, (z0 + z1) // 2, "east")
    top = roof(m, x0, z0, x1, z1, 5, T_ROOF, axis="x", gable=T_DAUB, ridge=T_RIDGE)
    # gable vents
    m.set(x0, top - 1, (z0 + z1) // 2, d.trapdoor("dark_oak", "west", "top", True))
    m.set(x1, top - 1, (z0 + z1) // 2, d.trapdoor("dark_oak", "east", "top", True))
    # porch in front on two posts with a lean-to roof
    pz = z1 + 1
    for x in (cx - 2, cx + 2):
        for y in range(1, 4):
            m.set(x, y, pz + 1, d.fence("spruce"))
        m.set(x, 0, pz + 1, "minecraft:polished_andesite")
    for x in range(cx - 3, cx + 4):
        m.set(x, 4, pz + 1, stairs(T_ROOF, "north"))
        m.set(x, 4, pz, slab(T_ROOF, "top"))
    for x in range(cx - 2, cx + 3):
        m.set(x, 0, pz, "minecraft:polished_andesite"); m.set(x, 0, pz + 1, "minecraft:polished_andesite")
    m.set(cx - 2, 1, pz, pot()); m.set(cx + 2, 1, pz, pot())
    # interior: hearth, beds, loom, storage
    m.set(cx, 0, (z0 + z1) // 2, "minecraft:stone_bricks")
    m.set(cx, 1, (z0 + z1) // 2, campfire())
    for y in range(4, 6):
        pass
    bed(m, x0 + 1, 1, z0 + 1, "brown", "north")
    bed(m, x1 - 1, 1, z0 + 1, "red", "north")
    m.set(x0 + 2, 1, z0 + 1, chest())
    m.set(x1 - 2, 1, z0 + 1, "minecraft:loom[facing=south]")
    m.set(x0 + 1, 1, z1 - 1, barrel()); m.set(x0 + 1, 2, z1 - 1, pot())
    m.set(x1 - 1, 1, z1 - 1, "minecraft:smoker[facing=west,lit=false]")
    m.set(cx, 4, z0 + 1, d.lantern()); m.set(cx, 4, z1 - 1, d.lantern())
    for x in range(x0 + 1, x1):
        m.set(x, 4, (z0 + z1) // 2, T_BEAM)
    # yard: woodpile at the side, haystack behind, little vine trellis
    woodpile(m, x1 + 1, z0 + 1, x1 + 1, h=2) if W - 1 > x1 + 1 else None
    if big:
        # attached sheep pen on the west + vineyard row
        for z in range(z1 + 1, D - 1):
            m.set(0, 1, z, d.fence("spruce", north=True, south=True))
        haystack(m, x1 + 1, z1 - 1)
        for x in range(x0, x0 + 4):
            m.set(x, 0, D - 1, "minecraft:farmland[moisture=7]")
            m.set(x, 1, D - 1, d.fence("oak", east=True, west=True))
            m.set(x, 2, D - 1, "minecraft:sweet_berry_bush[age=3]" if False else "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]")
    else:
        haystack(m, x0 - 2 if x0 >= 2 else 0, z0 - 2 if z0 >= 2 else 0)
    return saved(m, (cx, 1, D - 2))


def thracian_hall():
    """Chief's hall (townhall): long hall on a high andesite plinth, timber gallery in front, carved gable posts."""
    W, D = 21, 17
    m = Model(W, 18, D)
    x0, z0, x1, z1 = 2, 2, W - 3, D - 6
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(x0, 0, z0, x1, 0, z1, "minecraft:polished_andesite")
    m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, "minecraft:dark_oak_planks")
    for y in (1, 2):
        t_plinth(m, x0, z0, x1, z1, y)
    t_walls(m, x0, z0, x1, z1, 3, 5, every=3)
    cx = (x0 + x1) // 2
    # raised entrance: steps up to a double door
    door(m, cx, 1, z1, "dark_oak", hinge="left"); door(m, cx + 1, 1, z1, "dark_oak", hinge="right")
    m.clear(cx, 3, z1, cx + 1, 3, z1)
    m.set(cx, 3, z1, T_POST); m.set(cx + 1, 3, z1, T_POST)
    m.set(cx, 3, z1, d.trapdoor("dark_oak", "south", "top", True))
    for x in (x0 + 2, x0 + 5, x1 - 5, x1 - 2):
        t_window(m, x, 4, z1, "south"); t_window(m, x, 4, z0, "north")
    for z in (z0 + 3, z1 - 3):
        t_window(m, x0, 4, z, "west"); t_window(m, x1, 4, z, "east")
    top = roof(m, x0, z0, x1, z1, 7, "dark_oak", axis="x", gable=T_DAUB, ridge="minecraft:dark_oak_planks")
    # carved crossed gable boards (horse heads)
    for x, f in ((x0 - 1, "west"), (x1 + 1, "east")):
        m.set(x, top + 1, (z0 + z1) // 2, d.fence("dark_oak"))
        m.set(x, top + 2, (z0 + z1) // 2, "minecraft:skeleton_skull[rotation=0]" if False else d.fence("dark_oak"))
    # gallery (front porch) the whole length, on posts, with railing
    gz0, gz1 = z1 + 1, z1 + 3
    for x in range(x0, x1 + 1):
        for z in range(gz0, gz1 + 1):
            m.set(x, 0, z, "minecraft:polished_andesite")
        m.set(x, 6, gz1, stairs("dark_oak", "north"))
        m.set(x, 6, gz0, slab("dark_oak", "top")); m.set(x, 6, gz0 + 1, slab("dark_oak", "top"))
    for x in range(x0, x1 + 1, 3):
        for y in range(1, 6):
            m.set(x, y, gz1, log("spruce", stripped=True))
    for x in range(x0, x1 + 1):
        if m.get(x, 1, gz1) == AIR and not cx - 1 <= x <= cx + 2:
            m.set(x, 1, gz1, d.fence("spruce", east=True, west=True))
    for x in (cx - 1, cx + 2):
        m.set(x, 1, gz1, d.wall_post("andesite"))
        m.set(x, 2, gz1, d.lantern(False))
    # banners of the dragon standard (draco) by the door
    for x in (cx - 1, cx + 2):
        m.set(x, 3, gz0, "minecraft:red_wall_banner[facing=south]")
    # interior: long table, chief's seat, hearth, weapon rack (item frames not possible → barrels/chests)
    m.fill(cx - 3, 1, z0 + 3, cx + 4, 1, z0 + 3, "minecraft:dark_oak_slab[type=top,waterlogged=false]")
    for x in range(cx - 3, cx + 5):
        m.set(x, 1, z0 + 2, stairs("spruce", "south")); m.set(x, 1, z0 + 4, stairs("spruce", "north"))
    m.set(cx, 1, z0 + 1, stairs("dark_oak", "south")); m.set(cx + 1, 1, z0 + 1, stairs("dark_oak", "south"))
    m.set(cx, 2, z0, "minecraft:red_wall_banner[facing=south]"); m.set(cx + 1, 2, z0, "minecraft:red_wall_banner[facing=south]")
    m.set(x0 + 2, 0, z1 - 2, "minecraft:stone_bricks"); m.set(x0 + 2, 1, z1 - 2, campfire())
    m.set(x1 - 2, 0, z1 - 2, "minecraft:stone_bricks"); m.set(x1 - 2, 1, z1 - 2, campfire())
    m.set(x0 + 1, 1, z0 + 1, chest("east")); m.set(x1 - 1, 1, z0 + 1, chest("west"))
    m.set(x0 + 1, 1, z1 - 1, barrel()); m.set(x1 - 1, 1, z1 - 1, barrel())
    m.set(x0 + 1, 2, z1 - 1, pot()); m.set(x1 - 1, 2, z1 - 1, pot())
    for x in range(x0 + 1, x1):
        m.set(x, 6, (z0 + z1) // 2, T_BEAM)
    for x in (x0 + 4, cx, x1 - 4):
        m.set(x, 5, (z0 + z1) // 2, d.lantern())
    return saved(m, (cx, 1, D - 2))


def thracian_sanctuary():
    """Round sanctuary after Sarmizegetusa: outer ring of andesite posts, inner horseshoe of timber posts,
    the 'andesite sun' (a radial stone disc) beside it. Culture landmark."""
    S = 23
    m = Model(S, 8, S)
    c = S // 2
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r <= 11:
                m.set(x, 0, z, "minecraft:grass_block[snowy=false]" if r > 9.6 else
                      ("minecraft:polished_andesite" if r > 8.6 else "minecraft:packed_mud"))
            # outer ring: andesite drum posts with gaps
            if 8.6 < r <= 9.6:
                ang = math.atan2(z - c, x - c)
                if int((ang + math.pi) / (2 * math.pi) * 40) % 2 == 0 and not (z > c and abs(x - c) <= 1):
                    m.set(x, 1, z, "minecraft:polished_andesite")
                    m.set(x, 2, z, d.wall_post("andesite"))
            # inner ring of timber posts
            if 5.5 < r <= 6.4:
                ang = math.atan2(z - c, x - c)
                k = int((ang + math.pi) / (2 * math.pi) * 28)
                if k % 2 == 0 and not (z > c and abs(x - c) <= 1):
                    for y in range(1, 4):
                        m.set(x, y, z, log("spruce", stripped=True) if k % 4 else log("dark_oak"))
    # centre: apse of posts around the altar
    for (dx, dz) in ((-2, -1), (2, -1), (-2, 1), (2, 1), (-1, -2), (1, -2), (0, -2)):
        for y in range(1, 3):
            m.set(c + dx, y, c + dz, log("dark_oak"))
    m.set(c, 1, c, "minecraft:chiseled_stone_bricks")
    m.set(c, 2, c, campfire())
    # path in from the south
    for z in range(c + 2, S):
        for dx in (-1, 0, 1):
            m.set(c + dx, 0, z, "minecraft:polished_andesite" if dx == 0 else "minecraft:andesite")
    # braziers at the entrance
    for dx in (-2, 2):
        m.set(c + dx, 1, c + 10, d.wall_post("andesite"))
        m.set(c + dx, 2, c + 10, campfire())
    return saved(m, (c, 1, S - 1))


def andesite_sun():
    """Plaza centre: the andesite sun – stone disc with ten radial 'rays' and a raised centre."""
    S = 11
    m = Model(S, 4, S)
    c = S // 2
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r <= 5.2:
                ang = math.atan2(z - c, x - c)
                ray = int((ang + math.pi) / (2 * math.pi) * 20) % 2 == 0
                m.set(x, 0, z, "minecraft:polished_andesite" if (ray and r > 1.5) or r > 4.5 else "minecraft:andesite")
            if 4.5 < r <= 5.2:
                m.set(x, 1, z, slab("polished_andesite"))
    m.set(c, 1, c, "minecraft:polished_andesite")
    m.set(c, 2, c, "minecraft:chiseled_stone_bricks")
    m.set(c, 3, c, campfire())
    return saved(m, (c, 1, S - 1))


def thracian_granary():
    """Granary on stilts (keeps mice and damp out), ladder, grain sacks = hay."""
    W, D = 11, 11
    m = Model(W, 12, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, z0, x1, z1 = 2, 2, 8, 7
    for x in (x0, x1):
        for z in (z0, z1):
            m.set(x, 0, z, "minecraft:polished_andesite")
            m.set(x, 1, z, d.wall_post("andesite"))
            m.set(x, 2, z, slab("polished_andesite", "top"))
    m.fill(x0, 3, z0, x1, 3, z1, "minecraft:spruce_planks")
    t_walls(m, x0, z0, x1, z1, 4, 5)
    door(m, (x0 + x1) // 2, 4, z1)
    for y in range(1, 4):
        m.set((x0 + x1) // 2, y, z1 + 1, "minecraft:ladder[facing=south,waterlogged=false]")
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1 - 1):
            m.set(x, 4, z, "minecraft:hay_block[axis=y]")
            if (x + z) % 2:
                m.set(x, 5, z, "minecraft:hay_block[axis=y]")
    roof(m, x0, z0, x1, z1, 7, T_ROOF, axis="x", gable=T_DAUB, ridge=T_RIDGE)
    haystack(m, 0, 8)
    m.set(9, 1, 8, barrel())
    return saved(m, ((x0 + x1) // 2, 1, D - 2))


def thracian_smithy():
    W, D = 13, 12
    m = Model(W, 12, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, z0, x1, z1 = 2, 2, 8, 7
    m.fill(x0, 0, z0, W - 2, 0, D - 2, "minecraft:packed_mud")
    t_plinth(m, x0, z0, x1, z1)
    t_walls(m, x0, z0, x1, z1, 2, 3)
    door(m, (x0 + x1) // 2, 1, z1)
    t_window(m, x0, 2, (z0 + z1) // 2, "west")
    roof(m, x0, z0, x1, z1, 5, T_ROOF, axis="x", gable=T_DAUB, ridge=T_RIDGE)
    # open forge lean-to on the east side
    fx0, fx1 = x1 + 1, W - 2
    for z in (z0, z1):
        for y in range(1, 4):
            m.set(fx1, y, z, log("spruce", stripped=True))
    for z in range(z0 - 1, z1 + 2):
        m.set(fx1 + 1 if fx1 + 1 < W else fx1, 4, z, stairs(T_ROOF, "west"))
        for x in range(fx0, fx1 + 1):
            m.set(x, 4, z, slab(T_ROOF, "top"))
    m.set(fx0 + 1, 1, z0 + 1, "minecraft:blast_furnace[facing=west,lit=true]")
    m.set(fx0 + 1, 2, z0 + 1, "minecraft:stone_bricks"); m.set(fx0 + 1, 3, z0 + 1, "minecraft:stone_bricks")
    m.set(fx0 + 1, 1, z0 + 3, "minecraft:anvil[facing=north]")
    m.set(fx0 + 1, 1, z0 + 4, "minecraft:water_cauldron[level=3]")
    m.set(fx0 + 1, 1, z1, "minecraft:grindstone[face=floor,facing=north]")
    m.set(x0 + 1, 1, z0 + 1, "minecraft:smithing_table"); m.set(x0 + 2, 1, z0 + 1, chest())
    m.set(x1 - 1, 1, z0 + 1, barrel())
    woodpile(m, 1, D - 2, 3)
    return saved(m, ((x0 + x1) // 2, 1, D - 2))


def thracian_tower():
    """Watchtower on a murus dacicus base, timber upper storey, shingled pyramid roof."""
    W = D = 9
    m = Model(W, 18, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, z0, x1, z1 = 2, 2, 6, 6
    m.fill(x0, 0, z0, x1, 0, z1, "minecraft:polished_andesite")
    for y in range(1, 6):
        t_plinth(m, x0, z0, x1, z1, y)
    door(m, 4, 1, z1)
    m.fill(x0 + 1, 6, z0 + 1, x1 - 1, 6, z1 - 1, "minecraft:spruce_planks")
    m.set(3, 6, 3, AIR)
    for y in range(1, 7):
        m.set(3, y, 3, "minecraft:ladder[facing=south,waterlogged=false]")
    # timber storey with openings
    t_walls(m, x0, z0, x1, z1, 7, 8, every=2)
    for (x, z) in ((4, z0), (4, z1), (x0, 4), (x1, 4)):
        m.set(x, 8, z, AIR); m.set(x, 7, z, d.fence("spruce"))
    # pyramid roof
    for i in range(4):
        y = 10 + i
        a0, a1 = x0 - 1 + i, x1 + 1 - i
        if a0 > a1:
            break
        for a in range(a0, a1 + 1):
            m.set(a, y, a0, stairs("dark_oak", "south")); m.set(a, y, a1, stairs("dark_oak", "north"))
            m.set(a0, y, a, stairs("dark_oak", "east")); m.set(a1, y, a, stairs("dark_oak", "west"))
    m.set(4, 13, 4, "minecraft:dark_oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
    m.set(4, 14, 4, "minecraft:red_banner[rotation=0]")
    m.set(4, 9, 4, d.lantern())
    return saved(m, (4, 1, D - 2))


def thracian_vineyard():
    """Decor: three trellis rows with vines (leaves as grapes) and a wine press."""
    W, D = 11, 9
    m = Model(W, 5, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, "minecraft:coarse_dirt")
    for z in (1, 4, 7):
        for x in range(1, W - 1):
            m.set(x, 0, z, "minecraft:rooted_dirt")
            if x in (1, W - 2) or x % 3 == 0:
                m.set(x, 1, z, d.fence("spruce")); m.set(x, 2, z, d.fence("spruce"))
            m.set(x, 3, z, "minecraft:jungle_leaves[distance=1,persistent=true,waterlogged=false]" if x % 2 else
                  "minecraft:azalea_leaves[distance=1,persistent=true,waterlogged=false]")
    m.set(W - 2, 1, D - 2, barrel()); m.set(W - 3, 1, D - 2, pot())
    m.set(1, 1, D - 2, "minecraft:composter[level=0]")
    return saved(m, (W // 2, 1, D - 1))


# ======================================================================================== SCYTHIA
FELT = ["minecraft:white_wool", "minecraft:light_gray_wool"]


def yurt(m, cx, cz, R, felt="minecraft:white_wool", band="minecraft:red_wool", roof="minecraft:light_gray_wool",
         crown="spruce", door_face="south"):
    """Felt yurt of radius R: lattice wall (2 high) with a coloured band, conical felt roof up to an open crown
    (smoke hole) over the hearth, carpet floor. Returns the roof apex height."""
    for x in range(cx - R - 1, cx + R + 2):
        for z in range(cz - R - 1, cz + R + 2):
            r = math.hypot(x - cx, z - cz)
            if r <= R + 0.5:
                m.set(x, 0, z, "minecraft:coarse_dirt")
            if R - 0.5 < r <= R + 0.5:
                m.set(x, 1, z, felt); m.set(x, 2, z, band)
            elif r <= R - 0.5:
                m.set(x, 1, z, AIR); m.set(x, 2, z, AIR)
                m.set(x, 0, z, "minecraft:spruce_planks")
    # cone
    y, rr = 3, R + 0.5
    while rr > 1.2:
        for x in range(cx - R - 1, cx + R + 2):
            for z in range(cz - R - 1, cz + R + 2):
                r = math.hypot(x - cx, z - cz)
                if rr - 1.0 < r <= rr:
                    m.set(x, y, z, roof)
        y += 1
        rr -= 1.1 if R <= 4 else 1.0
    apex = y
    # crown ring (toono) of trapdoors around the smoke hole
    for (dx, dz, f) in ((0, -1, "north"), (0, 1, "south"), (-1, 0, "west"), (1, 0, "east")):
        m.set(cx + dx, apex - 1, cz + dz, d.trapdoor(crown, d.OPP[f], "bottom", False))
    # roof poles (uni) visible as fence ribs under the cone? keep: a central post-free hearth
    m.set(cx, 0, cz, "minecraft:stone")
    m.set(cx, 1, cz, campfire())
    # door + doorway frame
    dx, dz = d.STEP[door_face]
    ex, ez = cx + dx * R, cz + dz * R
    door(m, ex, 1, ez, "spruce", facing=door_face)
    m.set(ex, 3, ez, log("spruce", "x" if door_face in ("north", "south") else "z"))
    return apex


def carpets(m, cx, cz, R, colours=("red", "orange", "black")):
    for x in range(cx - R, cx + R + 1):
        for z in range(cz - R, cz + R + 1):
            r = math.hypot(x - cx, z - cz)
            if 1.2 < r <= R - 0.6 and m.get(x, 1, z) == AIR:
                m.set(x, 1, z, f"minecraft:{colours[int(r) % len(colours)]}_carpet")


def scythian_yurt(big=False):
    R = 5 if big else 4
    S = 2 * R + 7
    m = Model(S, 12, S)
    m.fill(0, 0, 0, S - 1, 0, S - 1, GRASS)
    c = S // 2
    cz = c - 1
    band = "minecraft:red_wool" if big else "minecraft:brown_wool"
    yurt(m, c, cz, R, felt="minecraft:white_wool", band=band, roof="minecraft:white_wool" if big else "minecraft:light_gray_wool")
    carpets(m, c, cz, R, ("red", "orange", "red") if big else ("brown", "orange", "red"))
    # furniture along the wall: beds left/right of the hearth, chest at the back (place of honour)
    bed(m, c - R + 1, 1, cz - 1, "red", "east" if False else "north")
    bed(m, c + R - 1, 1, cz - 1, "red", "north")
    m.set(c, 1, cz - R + 1, chest())
    m.set(c - 1, 1, cz - R + 1, barrel()); m.set(c + 1, 1, cz - R + 1, pot())
    if big:
        m.set(c - 2, 1, cz - R + 2, "minecraft:loom[facing=south]")
        bed(m, c - R + 2, 1, cz + 2, "white", "north")
    # outside: hitching post with saddle hay, felt drying rack, drying meat
    hx = c + R + 2
    for y in (1, 2):
        m.set(hx, y, cz + 2, d.fence("spruce"))
    m.set(hx, 3, cz + 2, d.fence("spruce", north=True))
    m.set(hx, 3, cz + 1, d.fence("spruce", south=True))
    m.set(hx, 1, cz + 1, "minecraft:hay_block[axis=y]")
    m.set(c - R - 2, 1, cz + 3, barrel()); m.set(c - R - 2, 1, cz + 2, "minecraft:white_wool")
    m.set(c - R - 2, 1, cz - 2, "minecraft:smoker[facing=east,lit=false]")
    return saved(m, (c, 1, S - 2))


def scythian_royal_yurt():
    """Chieftain's great yurt (townhall) with gold crown, standards and an antechamber."""
    R = 7
    S = 2 * R + 9
    m = Model(S, 16, S)
    m.fill(0, 0, 0, S - 1, 0, S - 1, GRASS)
    c = S // 2
    cz = c - 1
    apex = yurt(m, c, cz, R, felt="minecraft:white_wool", band="minecraft:red_wool", roof="minecraft:white_wool",
                crown="dark_oak")
    # second band higher up + gold rim at the eaves
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - cz)
            if R + 0.5 - 1.0 < r <= R + 0.5 and m.get(x, 3, z) != AIR:
                m.set(x, 3, z, "minecraft:yellow_wool")
            if R - 1.6 < r <= R - 0.6 and m.get(x, 5, z) != AIR:
                m.set(x, 5, z, "minecraft:red_wool")
    m.set(c, apex, cz, "minecraft:gold_block")
    m.set(c, apex - 1, cz, AIR)
    carpets(m, c, cz, R, ("red", "yellow", "red", "black"))
    # throne at the back, gold-trimmed
    m.set(c, 1, cz - R + 1, stairs("dark_oak", "south"))
    m.set(c - 1, 1, cz - R + 1, "minecraft:gold_block"); m.set(c + 1, 1, cz - R + 1, "minecraft:gold_block")
    m.set(c - 1, 2, cz - R + 1, d.lantern(False)); m.set(c + 1, 2, cz - R + 1, d.lantern(False))
    for dx in (-3, 3):
        m.set(c + dx, 1, cz - R + 2, chest())
    bed(m, c - R + 1, 1, cz, "red", "north"); bed(m, c + R - 1, 1, cz, "red", "north")
    m.set(c - R + 2, 1, cz + 3, barrel()); m.set(c + R - 2, 1, cz + 3, barrel())
    # antechamber: felt porch in front
    for x in range(c - 1, c + 2):
        for z in range(cz + R + 1, cz + R + 3):
            m.set(x, 0, z, "minecraft:spruce_planks")
            m.set(x, 3, z, "minecraft:red_wool")
        m.set(x, 3, cz + R + 3, stairs("dark_oak", "north"))
    for x in (c - 1, c + 1):
        for y in (1, 2):
            m.set(x, y, cz + R + 2, d.fence("dark_oak"))
    # standards: horse-tail poles with banners on both sides
    for x in (c - 4, c + 4):
        z = cz + R + 2
        for y in range(1, 5):
            m.set(x, y, z, d.fence("dark_oak"))
        m.set(x, 5, z, "minecraft:skeleton_skull[rotation=8]")
        m.set(x, 3, z + 1 if z + 1 < S else z, "minecraft:red_wall_banner[facing=south]")
    return saved(m, (c, 1, S - 2))


def scythian_wagon():
    """Covered nomad wagon (kibitka): plank bed on log axles, felt hood, yoke pole."""
    W, D = 9, 11
    m = Model(W, 8, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, x1, z0, z1 = 2, 6, 2, 7
    for z in (z0 + 1, z1 - 1):
        for x in (x0 - 1, x1 + 1):
            m.set(x, 1, z, "minecraft:dark_oak_trapdoor[facing=" + ("west" if x < x0 else "east") + ",half=bottom,open=true,powered=false,waterlogged=false]")
        for x in range(x0, x1 + 1):
            m.set(x, 1, z, log("spruce", "x"))
    m.fill(x0, 2, z0, x1, 2, z1, slab("spruce"))
    for z in range(z0, z1 + 1):
        m.set(x0, 3, z, "minecraft:white_wool"); m.set(x1, 3, z, "minecraft:white_wool")
        m.set(x0 + 1, 4, z, "minecraft:white_wool"); m.set(x1 - 1, 4, z, "minecraft:white_wool")
        m.set(x0 + 2, 5, z, "minecraft:light_gray_wool")
    for x in range(x0 + 1, x1):
        m.set(x, 3, z0, "minecraft:white_wool")
    m.set(x0 + 2, 4, z0, "minecraft:white_wool")
    m.set(x0 + 1, 3, z0 + 1, chest("south")); m.set(x1 - 1, 3, z0 + 1, barrel())
    m.set(x0 + 2, 3, z0 + 2, "minecraft:red_carpet"); m.set(x0 + 2, 3, z0 + 3, "minecraft:red_carpet")
    for z in range(z1 + 1, D):
        m.set(x0 + 2, 2, z, d.fence("spruce", north=True, south=True))
    return saved(m, (W // 2, 1, D - 1))


def scythian_corral():
    """Horse corral (craft): fenced pen, felt shelter, troughs, hay."""
    W, D = 17, 13
    m = Model(W, 7, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    for x in range(1, W - 1):
        for z in range(1, D - 1):
            if (x * 5 + z * 3) % 4 == 0:
                m.set(x, 0, z, "minecraft:coarse_dirt")
    for x in range(1, W - 1):
        for z in (1, D - 2):
            if not (z == D - 2 and W // 2 - 1 <= x <= W // 2 + 1):
                m.set(x, 1, z, d.fence("spruce", east=x < W - 2, west=x > 1))
    for z in range(1, D - 1):
        for x in (1, W - 2):
            m.set(x, 1, z, d.fence("spruce", north=z > 1, south=z < D - 2))
    for x in (W // 2 - 1, W // 2 + 1):
        m.set(x, 1, D - 2, d.fence("spruce"))
        m.set(x, 2, D - 2, d.fence("spruce"))
    m.set(W // 2, 1, D - 2, "minecraft:spruce_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
    # felt shelter along the north fence
    for x in range(2, 8):
        m.set(x, 3, 2, "minecraft:brown_wool"); m.set(x, 3, 3, "minecraft:brown_wool")
        m.set(x, 2, 2, "minecraft:brown_wool")
    for x in (2, 7):
        m.set(x, 1, 3, d.fence("spruce")); m.set(x, 2, 3, d.fence("spruce"))
    m.set(3, 1, 2, "minecraft:hay_block[axis=x]"); m.set(4, 1, 2, "minecraft:hay_block[axis=x]")
    m.set(5, 1, 2, "minecraft:hay_block[axis=y]")
    for x in range(10, 14):
        m.set(x, 1, 2, "minecraft:water_cauldron[level=3]" if x % 2 else stairs("spruce", "south"))
    haystack(m, W - 4, D - 5)
    return saved(m, (W // 2, 1, D - 1))


def scythian_kurgan():
    """Royal kurgan: grass mound with a stone stele on top, ring of stone 'babas' and horse skulls."""
    S = 21
    m = Model(S, 9, S)
    c = S // 2
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            m.set(x, 0, z, GRASS)
            h = int(round(max(0.0, 5 * math.cos(min(r / 7.5, 1) * math.pi / 2)))) if r < 7.5 else 0
            for y in range(1, h + 1):
                m.set(x, y, z, GRASS if y == h else "minecraft:dirt")
            if 9 <= r < 9.8:
                ang = math.atan2(z - c, x - c)
                k = int((ang + math.pi) / (2 * math.pi) * 12 + 0.5)
                if abs((ang + math.pi) / (2 * math.pi) * 12 - k) < 0.12:
                    m.set(x, 1, z, "minecraft:stone"); m.set(x, 2, z, "minecraft:chiseled_stone_bricks")
                    m.set(x, 3, z, "minecraft:skeleton_skull[rotation=" + str((int((math.degrees(ang) + 90) / 22.5) + 8) % 16) + "]")
    top = max(y for (x, y, z) in m.blocks if x == c and z == c)
    m.set(c, top + 1, c, "minecraft:polished_andesite")
    m.set(c, top + 2, c, "minecraft:chiseled_stone_bricks")
    m.set(c, top + 3, c, "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    return saved(m, (c, 1, S - 1))


def scythian_fire():
    """Plaza centre: big fire ring with stakes, horse-tail standards and log benches."""
    S = 11
    m = Model(S, 6, S)
    c = S // 2
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r <= 5:
                m.set(x, 0, z, "minecraft:coarse_dirt" if r > 1.5 else "minecraft:stone")
    m.set(c, 1, c, campfire())
    for (dx, dz) in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        m.set(c + dx, 1, c + dz, "minecraft:cobblestone_slab[type=bottom,waterlogged=false]")
    for (dx, dz, ax) in ((-3, 0, "z"), (3, 0, "z"), (0, -3, "x")):
        for k in (-1, 0, 1):
            m.set(c + dx + (k if ax == "x" else 0), 1, c + dz + (k if ax == "z" else 0), log("spruce", ax, True))
    for (dx, dz) in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        for y in range(1, 4):
            m.set(c + dx, y, c + dz, d.fence("dark_oak"))
        m.set(c + dx, 4, c + dz, "minecraft:skeleton_skull[rotation=0]")
    return saved(m, (c, 1, S - 1))


def scythian_smith():
    """Smith's tent: open-fronted felt tent over forge and anvil."""
    W, D = 11, 10
    m = Model(W, 8, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, x1, z0, z1 = 2, 8, 2, 7
    m.fill(x0, 0, z0, x1, 0, z1, "minecraft:coarse_dirt")
    for z in range(z0, z1 + 1):
        m.set(x0, 1, z, "minecraft:brown_wool"); m.set(x1, 1, z, "minecraft:brown_wool")
        m.set(x0, 2, z, "minecraft:brown_wool"); m.set(x1, 2, z, "minecraft:brown_wool")
        m.set(x0 + 1, 3, z, "minecraft:brown_wool"); m.set(x1 - 1, 3, z, "minecraft:brown_wool")
        for x in range(x0 + 2, x1 - 1):
            m.set(x, 4, z, "minecraft:light_gray_wool")
    for x in range(x0, x1 + 1):
        if m.get(x, 1, z0) == AIR:
            m.set(x, 1, z0, "minecraft:brown_wool"); m.set(x, 2, z0, "minecraft:brown_wool")
    for x in (x0 + 1, x1 - 1):
        m.set(x, 1, z1 + 1, d.fence("spruce")); m.set(x, 2, z1 + 1, d.fence("spruce"))
    m.set(x0 + 2, 1, z0 + 1, "minecraft:blast_furnace[facing=south,lit=true]")
    m.set(x0 + 2, 2, z0 + 1, "minecraft:cobblestone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    m.set(x0 + 2, 3, z0 + 1, AIR)
    m.set(x0 + 4, 1, z0 + 3, "minecraft:anvil[facing=east]")
    m.set(x1 - 2, 1, z0 + 1, chest()); m.set(x1 - 1, 1, z0 + 1, "minecraft:smithing_table")
    m.set(x1 - 2, 1, z0 + 3, "minecraft:water_cauldron[level=3]")
    m.set(x0 + 1, 1, z1, barrel())
    return saved(m, ((x0 + x1) // 2, 1, D - 1))


def scythian_lookout():
    """Lookout platform on four poles (military): the steppe is flat, you see riders from far."""
    W = D = 7
    m = Model(W, 12, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    for x in (1, 5):
        for z in (1, 5):
            for y in range(1, 7):
                m.set(x, y, z, log("spruce"))
    m.fill(1, 7, 1, 5, 7, 5, "minecraft:spruce_planks")
    m.set(3, 7, 3, AIR)
    for y in range(1, 8):
        m.set(3, y, 4, "minecraft:ladder[facing=north,waterlogged=false]")
    for x in range(1, 6):
        for z in range(1, 6):
            if x in (1, 5) or z in (1, 5):
                m.set(x, 8, z, d.fence("spruce", east=x < 5 and z in (1, 5), west=x > 1 and z in (1, 5),
                                       north=z > 1 and x in (1, 5), south=z < 5 and x in (1, 5)))
    for x in range(0, 7):
        for z in range(0, 7):
            if x in (0, 6) or z in (0, 6):
                m.set(x, 10, z, "minecraft:brown_wool")
            else:
                m.set(x, 11, z, "minecraft:brown_wool")
    for (x, z) in ((1, 1), (5, 5), (1, 5), (5, 1)):
        m.set(x, 9, z, d.fence("spruce"))
    m.set(3, 1, 6, "minecraft:hay_block[axis=y]")
    return saved(m, (3, 1, D - 1))


# ======================================================================================== ILLYRIA
I_STONE = ["minecraft:cobblestone", "minecraft:stone", "minecraft:andesite", "minecraft:cobblestone",
           "minecraft:mossy_cobblestone", "minecraft:stone"]
I_QUOIN = "minecraft:stone_bricks"
I_ROOF = "cobblestone"     # stone-slab roofs of the Dalmatian coast


def i_walls(m, x0, z0, x1, z1, y0, y1):
    """Rough limestone rubble walls with dressed corner stones."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            for z in (z0, z1):
                m.set(x, y, z, I_STONE[(x * 7 + y * 3 + z * 5) % len(I_STONE)])
        for z in range(z0, z1 + 1):
            for x in (x0, x1):
                m.set(x, y, z, I_STONE[(x * 5 + y * 7 + z * 3) % len(I_STONE)])
        for x, z in ((x0, z0), (x0, z1), (x1, z0), (x1, z1)):
            m.set(x, y, z, I_QUOIN if (y % 2) else "minecraft:polished_andesite")


def i_window(m, x, y, z, facing):
    m.set(x, y, z, PANE)
    dx, dz = d.STEP[facing]
    m.set(x, y + 1, z, stairs("stone_brick", d.OPP[facing], "top"))
    sx, sz = (1, 0) if facing in ("north", "south") else (0, 1)
    for s in (-1, 1):
        if m.get(x + dx + s * sx, y, z + dz + s * sz) == AIR:
            m.set(x + dx + s * sx, y, z + dz + s * sz, d.trapdoor("dark_oak", facing, "top", True))


def olive(m, x, z, y=1):
    for yy in range(y, y + 2):
        m.set(x, yy, z, log("oak"))
    m.set(x + 1, y + 2, z, "minecraft:oak_log[axis=x]")
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for yy in (y + 2, y + 3):
                if abs(dx) + abs(dz) <= (3 if yy == y + 2 else 2) and m.get(x + dx, yy, z + dz) == AIR:
                    m.set(x + dx, yy, z + dz, "minecraft:azalea_leaves[distance=1,persistent=true,waterlogged=false]"
                          if (dx + dz) % 3 else "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]")


def drystone(m, x0, z0, x1, z1, y=1, gap=None):
    """Low dry-stone wall (cobblestone walls) around a yard, with an opening at `gap` (x, z)."""
    pts = [(x, z0) for x in range(x0, x1 + 1)] + [(x, z1) for x in range(x0, x1 + 1)] + \
          [(x0, z) for z in range(z0, z1 + 1)] + [(x1, z) for z in range(z0, z1 + 1)]
    for (x, z) in set(pts):
        if gap and abs(x - gap[0]) <= gap[2] and z == gap[1]:
            continue
        if m.get(x, y, z) == AIR:
            m.set(x, y, z, "minecraft:mossy_cobblestone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"
                  if (x + z) % 3 == 0 else "minecraft:cobblestone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")


def illyrian_house(big=False):
    """Two-storey stone house: storeroom/stable below, living floor above reached by an outside stair."""
    W, D = (17, 15) if big else (13, 13)
    m = Model(W, 16, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, z0 = 2, 2
    x1, z1 = (x0 + 8, z0 + 6) if big else (x0 + 6, z0 + 5)
    m.fill(x0, 0, z0, x1, 0, z1, "minecraft:cobblestone")
    i_walls(m, x0, z0, x1, z1, 1, 7)
    m.fill(x0 + 1, 4, z0 + 1, x1 - 1, 4, z1 - 1, "minecraft:spruce_planks")   # upper floor
    cx = (x0 + x1) // 2
    # ground floor: arched storeroom door
    door(m, cx, 1, z1, "dark_oak")
    m.set(cx, 3, z1, stairs("stone_brick", "south", "top"))
    i_window(m, x1, 2, (z0 + z1) // 2, "east")
    # upper floor: door on the west side reached by the stair along the front wall
    door(m, x0, 5, z1 - 1, "spruce", facing="west")
    for i in range(4):
        m.set(x0 - 1, 1 + i, z1 + 1 - i if False else z1 - 1 + 0, AIR)
    # outside stair running up along the west wall (north → south view: rises from the front)
    for i in range(4):
        z = z1 + 1 - i if False else None
    stair_x = x0 - 1
    for i in range(4):
        zz = z1 + 2 - i
        if 0 <= zz < D:
            m.set(stair_x, 1 + i, zz, stairs("cobblestone", "north"))
            for y in range(1, 1 + i):
                m.set(stair_x, y, zz, "minecraft:cobblestone")
    m.set(stair_x, 4, z1 - 1, "minecraft:cobblestone"); m.set(stair_x, 4, z1 - 2, "minecraft:cobblestone")
    m.set(stair_x, 5, z1 - 2, d.wall_post("cobblestone"))
    for z in range(z1 - 2, z1 + 3):
        if 0 <= z < D and m.get(stair_x - 1, 1, z) == AIR:
            pass
    i_window(m, cx - 1, 5, z1, "south"); i_window(m, cx + 1, 5, z1, "south")
    i_window(m, cx, 5, z0, "north"); i_window(m, x1, 5, (z0 + z1) // 2, "east")
    if big:
        i_window(m, x0 + 2, 2, z1, "south"); i_window(m, x1 - 2, 2, z1, "south")
    top = roof(m, x0, z0, x1, z1, 8, I_ROOF, axis="x", gable="minecraft:cobblestone",
               ridge="minecraft:stone_brick_slab[type=bottom,waterlogged=false]")
    # chimney
    m.set(x1 - 1, top, z0 + 1, "minecraft:stone_bricks"); m.set(x1 - 1, top + 1, z0 + 1, "minecraft:stone_bricks")
    m.set(x1 - 1, top + 2, z0 + 1, campfire(False) if False else "minecraft:stone_brick_slab[type=bottom,waterlogged=false]")
    # ground floor interior: storage
    for x in range(x0 + 1, x0 + 3):
        m.set(x, 1, z0 + 1, barrel()); m.set(x, 2, z0 + 1, barrel("north"))
    m.set(x1 - 1, 1, z0 + 1, pot()); m.set(x1 - 2, 1, z0 + 1, pot())
    m.set(x1 - 1, 1, z1 - 1, "minecraft:hay_block[axis=y]")
    m.set(x0 + 1, 3, (z0 + z1) // 2, d.lantern())
    # upper floor interior
    bed(m, x1 - 1, 5, z0 + 1, "blue", "north" if False else "south") if False else bed(m, x1 - 1, 5, z0 + 2, "blue", "north")
    m.set(x1 - 2, 5, z0 + 1, chest())
    m.set(x0 + 1, 5, z0 + 1, "minecraft:furnace[facing=south,lit=false]")
    m.set(x0 + 2, 5, z0 + 1, "minecraft:crafting_table")
    m.set(cx, 7, (z0 + z1) // 2, d.lantern())
    if big:
        bed(m, x1 - 3, 5, z0 + 2, "cyan", "north")
        m.set(x0 + 3, 5, z0 + 1, "minecraft:loom[facing=south]")
    # yard: dry-stone wall, olive tree, pergola with vines
    yz1 = D - 1
    drystone(m, 0, z1 + 1 if big else z1 + 2, W - 1, yz1, gap=(cx, yz1, 1))
    olive(m, W - 3, z1 + 3 if big else z1 + 3)
    if big:
        for x in range(x0 + 1, x0 + 5):
            for z in (z1 + 1, z1 + 3):
                if x in (x0 + 1, x0 + 4):
                    for y in (1, 2, 3):
                        m.set(x, y, z, d.fence("oak"))
                m.set(x, 4, z, "minecraft:jungle_leaves[distance=1,persistent=true,waterlogged=false]")
            m.set(x, 4, z1 + 2, "minecraft:jungle_leaves[distance=1,persistent=true,waterlogged=false]")
        m.set(x0 + 2, 1, z1 + 2, stairs("spruce", "east")); m.set(x0 + 3, 1, z1 + 2, slab("spruce", "top"))
    return saved(m, (cx, 1, D - 2))


def illyrian_tower():
    """Chief's tower house (townhall): fortified stone tower with a hall, battlements and a war banner."""
    W, D = 19, 17
    m = Model(W, 24, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    # tower
    tx0, tz0, tx1, tz1 = 2, 2, 8, 8
    m.fill(tx0, 0, tz0, tx1, 0, tz1, "minecraft:cobblestone")
    i_walls(m, tx0, tz0, tx1, tz1, 1, 15)
    for y in (5, 10):
        m.fill(tx0 + 1, y, tz0 + 1, tx1 - 1, y, tz1 - 1, "minecraft:spruce_planks")
        m.set(tx0 + 1, y, tz0 + 1, AIR)
    for y in range(1, 15):
        m.set(tx0 + 1, y, tz0 + 1, "minecraft:ladder[facing=south,waterlogged=false]")
    m.fill(tx0 + 1, 15, tz0 + 1, tx1 - 1, 15, tz1 - 1, "minecraft:stone_bricks")
    m.set(tx0 + 1, 15, tz0 + 1, AIR)
    for x in range(tx0, tx1 + 1):
        for z in range(tz0, tz1 + 1):
            if x in (tx0, tx1) or z in (tz0, tz1):
                m.set(x, 16, z, "minecraft:stone_bricks" if (x + z) % 2 == 0 else AIR)
    for y in (7, 12):
        i_window(m, (tx0 + tx1) // 2, y, tz1, "south"); i_window(m, tx0, y, (tz0 + tz1) // 2, "west")
        i_window(m, (tx0 + tx1) // 2, y, tz0, "north")
    for y in range(16, 20):
        m.set(tx1 - 1, y, tz0 + 1, d.fence("dark_oak"))
    m.set(tx1 - 1, 20, tz0 + 1, "minecraft:blue_banner[rotation=8]")
    # hall attached to the east
    hx0, hz0, hx1, hz1 = tx1, 3, W - 3, 10
    m.fill(hx0, 0, hz0, hx1, 0, hz1, "minecraft:cobblestone")
    i_walls(m, hx0, hz0, hx1, hz1, 1, 5)
    m.fill(hx0 + 1, 0, hz0 + 1, hx1 - 1, 0, hz1 - 1, "minecraft:spruce_planks")
    hcx = (hx0 + hx1) // 2
    door(m, hcx, 1, hz1, "dark_oak", hinge="left"); door(m, hcx + 1, 1, hz1, "dark_oak", hinge="right")
    m.set(hcx, 3, hz1, stairs("stone_brick", "south", "top")); m.set(hcx + 1, 3, hz1, stairs("stone_brick", "south", "top"))
    i_window(m, hx0 + 2, 3, hz1, "south"); i_window(m, hx1 - 1, 3, hz1, "south")
    i_window(m, hx1, 3, (hz0 + hz1) // 2, "east")
    roof(m, hx0, hz0, hx1, hz1, 6, I_ROOF, axis="x", gable="minecraft:cobblestone",
         ridge="minecraft:stone_brick_slab[type=bottom,waterlogged=false]")
    door(m, tx1, 1, 6, "spruce", facing="west")
    # hall interior: table, seat, shields (banners), hearth
    for x in range(hx0 + 2, hx1 - 1):
        m.set(x, 1, hz0 + 3, "minecraft:spruce_slab[type=top,waterlogged=false]")
        m.set(x, 1, hz0 + 2, stairs("spruce", "south")); m.set(x, 1, hz0 + 4, stairs("spruce", "north"))
    m.set(hx1 - 1, 1, hz0 + 3, stairs("dark_oak", "west"))
    for x in (hx0 + 2, hx1 - 2):
        m.set(x, 3, hz0, "minecraft:blue_wall_banner[facing=south]")
    m.set(hx1 - 1, 0, hz1 - 1, "minecraft:stone_bricks"); m.set(hx1 - 1, 1, hz1 - 1, campfire())
    m.set(hx0 + 1, 1, hz1 - 1, chest()); m.set(hx0 + 1, 1, hz0 + 1, barrel())
    m.set(hcx, 4, hz0 + 3, d.lantern())
    m.set(5, 1, 5, chest()); m.set(6, 1, 5, barrel())
    m.set(5, 6, 5, "minecraft:blue_bed[facing=north,occupied=false,part=head]")
    m.set(5, 6, 6, "minecraft:blue_bed[facing=north,occupied=false,part=foot]")
    # courtyard with dry-stone wall and cistern
    drystone(m, 0, hz1 + 1, W - 1, D - 1, gap=(hcx, D - 1, 1))
    m.set(4, 0, 12, "minecraft:stone_bricks"); m.fill(3, 0, 11, 5, 0, 13, "minecraft:stone_bricks")
    m.set(4, 0, 12, "minecraft:water[level=0]")
    for (x, z) in ((3, 11), (5, 11), (3, 13), (5, 13)):
        m.set(x, 1, z, d.wall_post("stone_brick"))
    olive(m, W - 4, 13)
    return saved(m, (hcx, 1, D - 2))


def illyrian_shrine():
    """Open-air shrine (culture): stepped stone altar with the serpent (green terracotta coil), stelae, braziers."""
    W, D = 13, 13
    m = Model(W, 7, D)
    c = W // 2
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    m.fill(2, 0, 2, W - 3, 0, D - 3, "minecraft:stone_bricks")
    m.fill(3, 0, 3, W - 4, 0, D - 4, "minecraft:polished_andesite")
    m.fill(c - 2, 1, 3, c + 2, 1, 5, "minecraft:stone_bricks")
    m.fill(c - 1, 2, 3, c + 1, 2, 4, "minecraft:polished_andesite")
    for x in range(c - 2, c + 3):
        m.set(x, 1, 6, stairs("stone_brick", "north"))
    m.set(c, 3, 3, "minecraft:green_glazed_terracotta[facing=south]")
    m.set(c - 1, 3, 4, "minecraft:moss_carpet"); m.set(c + 1, 3, 4, "minecraft:moss_carpet")
    for x in (c - 1, c + 1):
        m.set(x, 3, 3, stairs("mossy_stone_brick", "south"))
    for (x, z) in ((2, 2), (W - 3, 2), (2, D - 3), (W - 3, D - 3)):
        m.set(x, 1, z, "minecraft:chiseled_stone_bricks")
        m.set(x, 2, z, d.wall_post("stone_brick"))
        m.set(x, 3, z, campfire())
    for x in (3, W - 4):
        for y in (1, 2, 3):
            m.set(x, y, 4, "minecraft:stone_bricks" if y < 3 else stairs("stone_brick", "south", "top"))
    olive(m, 1, D - 2) if False else None
    m.set(c, 1, D - 3, pot())
    return saved(m, (c, 1, D - 1))


def illyrian_fisher():
    """Fishing hut (craft): stone ground floor, timber loft, nets (cobweb-free: barrels, hanging lanterns),
    boat ramp in front."""
    W, D = 13, 13
    m = Model(W, 12, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, z0, x1, z1 = 2, 2, 8, 7
    m.fill(x0, 0, z0, x1, 0, z1, "minecraft:cobblestone")
    i_walls(m, x0, z0, x1, z1, 1, 3)
    cx = (x0 + x1) // 2
    m.clear(cx - 1, 1, z1, cx + 1, 2, z1)
    m.set(cx - 1, 3, z1, stairs("stone_brick", "south", "top")); m.set(cx + 1, 3, z1, stairs("stone_brick", "south", "top"))
    m.set(cx, 3, z1, "minecraft:spruce_slab[type=top,waterlogged=false]")
    roof(m, x0, z0, x1, z1, 4, I_ROOF, axis="x", gable="minecraft:spruce_planks",
         ridge="minecraft:stone_brick_slab[type=bottom,waterlogged=false]")
    m.set(x0 + 1, 1, z0 + 1, barrel()); m.set(x0 + 2, 1, z0 + 1, barrel()); m.set(x0 + 1, 2, z0 + 1, barrel("north"))
    m.set(x1 - 1, 1, z0 + 1, chest()); m.set(x1 - 2, 1, z0 + 1, "minecraft:smoker[facing=south,lit=false]")
    m.set(x1 - 1, 1, z0 + 3, "minecraft:water_cauldron[level=3]")
    m.set(cx, 3, (z0 + z1) // 2, d.lantern())
    # drying racks outside (fences with dried kelp blocks)
    for x in range(x1 + 1, W - 1):
        m.set(x, 1, z0 + 1, d.fence("spruce")); m.set(x, 2, z0 + 1, "minecraft:dried_kelp_block")
    # slipway of planks
    for z in range(z1 + 1, D):
        for x in (cx - 1, cx, cx + 1):
            m.set(x, 0, z, "minecraft:spruce_planks" if x == cx else "minecraft:stripped_spruce_log[axis=z]")
    m.set(cx - 2, 1, D - 2, barrel()); m.set(cx + 2, 1, D - 2, pot())
    return saved(m, (cx, 1, D - 1))


def illyrian_watchtower():
    W = D = 9
    m = Model(W, 16, D)
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    x0, z0, x1, z1 = 2, 2, 6, 6
    m.fill(x0, 0, z0, x1, 0, z1, "minecraft:cobblestone")
    i_walls(m, x0, z0, x1, z1, 1, 9)
    door(m, 4, 1, z1, "dark_oak")
    m.fill(x0 + 1, 10, z0 + 1, x1 - 1, 10, z1 - 1, "minecraft:stone_bricks")
    m.set(3, 10, 3, AIR)
    for y in range(1, 10):
        m.set(3, y, 3, "minecraft:ladder[facing=south,waterlogged=false]")
    for y in (4, 7):
        i_window(m, 4, y, z0, "north"); i_window(m, x0, y, 4, "west"); i_window(m, x1, y, 4, "east")
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                m.set(x, 10, z, "minecraft:stone_bricks")
                if (x + z) % 2 == 0:
                    m.set(x, 11, z, "minecraft:stone_bricks")
    m.set(4, 11, 4, campfire())
    return saved(m, (4, 1, D - 2))


def illyrian_cistern():
    """Plaza centre: stone cistern with a well head and troughs."""
    S = 9
    m = Model(S, 5, S)
    c = S // 2
    m.fill(0, 0, 0, S - 1, 0, S - 1, "minecraft:cobblestone")
    m.fill(1, 0, 1, S - 2, 0, S - 2, "minecraft:stone_bricks")
    m.fill(c - 1, 0, c - 1, c + 1, 0, c + 1, "minecraft:water[level=0]")
    for x in range(c - 2, c + 3):
        for z in (c - 2, c + 2):
            m.set(x, 1, z, "minecraft:stone_bricks"); m.set(z, 1, x, "minecraft:stone_bricks")
    for (x, z) in ((c - 2, c - 2), (c + 2, c - 2), (c - 2, c + 2), (c + 2, c + 2)):
        m.set(x, 2, z, d.wall_post("stone_brick"))
        m.set(x, 3, z, "minecraft:stone_brick_slab[type=bottom,waterlogged=false]")
    m.set(c, 1, S - 1, "minecraft:water_cauldron[level=3]")
    return saved(m, (c, 1, S - 1))


PIECES = {
    "thracia/house": lambda: thracian_house(False),
    "thracia/house_long": lambda: thracian_house(True),
    "thracia/chief_hall": thracian_hall,
    "thracia/sanctuary": thracian_sanctuary,
    "thracia/andesite_sun": andesite_sun,
    "thracia/granary": thracian_granary,
    "thracia/smithy": thracian_smithy,
    "thracia/tower": thracian_tower,
    "thracia/vineyard": thracian_vineyard,
    "scythia/yurt": lambda: scythian_yurt(False),
    "scythia/yurt_large": lambda: scythian_yurt(True),
    "scythia/royal_yurt": scythian_royal_yurt,
    "scythia/wagon": scythian_wagon,
    "scythia/corral": scythian_corral,
    "scythia/kurgan": scythian_kurgan,
    "scythia/fire": scythian_fire,
    "scythia/smith": scythian_smith,
    "scythia/lookout": scythian_lookout,
    "illyria/house": lambda: illyrian_house(False),
    "illyria/house_large": lambda: illyrian_house(True),
    "illyria/chief_tower": illyrian_tower,
    "illyria/shrine": illyrian_shrine,
    "illyria/fisher": illyrian_fisher,
    "illyria/watchtower": illyrian_watchtower,
    "illyria/cistern": illyrian_cistern,
}


def main():
    from gen_roma import trim
    out = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome"))
    for rel, fn in PIECES.items():
        m, off = fn()
        trim(m)
        path = os.path.join(out, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        m.save(path, rel.split("/")[1] + ".blueprint", off)
        print("wrote", rel, f"{m.sx}x{m.sy}x{m.sz}")


if __name__ == "__main__":
    main()
