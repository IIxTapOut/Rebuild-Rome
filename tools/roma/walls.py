"""Roman city wall set for the Roma pack (Structurize blueprints, buildable by MineColonies builders as decorations).

Pieces share one wall axis: the wall runs along x, 5 blocks thick, centre line at z = zc of each model; inside (city)
is north (-z), outside (field) is south (+z). Every piece's anchor sits on the wall centre line, so pieces placed in a
row at the same height join seamlessly. Length of the plain segment is 8 (bays of 4, merlons every 2 blocks).

  murus            plain curtain wall: ashlar with brick bands, crenellated walkway, inner arcade niches
  murus_scalae     same with a stair up to the walkway on the inside
  turris           interval tower (11x11) the walkway runs through, upper guard room, tiled hip roof
  turris_angularis corner tower: walls come in from west and north
  porta            gatehouse after Porta Appia: two towers, arched passage with portcullis, gallery above

Block palette: stone-brick plinth (with cracked/mossy variation), sandstone ashlar (smooth/cut mixed), double brick
courses (opus listatum), brick roofs; Supplementaries stone tiles, wall sconces and sacks for detail.
"""
from voxel import Model, stairs, slab
import details as d

STONE = "minecraft:stone_bricks"
TILE = "supplementaries:stone_tile"
PLANKS = "minecraft:spruce_planks"
BRICK = "minecraft:bricks"
CUT = "minecraft:cut_sandstone"
SMOOTH = "minecraft:smooth_sandstone"
KEY = "minecraft:chiseled_sandstone"
QUOIN = "minecraft:cut_sandstone"
AIR = "minecraft:air"
LADDER = "minecraft:ladder[facing={},waterlogged=false]"
BANNER = "minecraft:red_wall_banner[facing={}]"
OPP = d.OPP
STEP = d.STEP
WALL_T = 5          # curtain thickness
WALK = 8            # walkway floor layer (people stand on y=9)
SEG = 8             # plain segment length


def sconce(facing):
    return f"supplementaries:sconce_wall[facing={facing},lit=true]"


def hsh(x, y, z, s=0):
    v = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (s * 2654435761)
    return (v ^ (v >> 13)) & 0xffff


def plinth(x, y, z):
    r = hsh(x, y, z) % 12
    return "minecraft:mossy_stone_bricks" if r == 0 else "minecraft:cracked_stone_bricks" if r == 1 else STONE


def ashlar(x, y, z):
    return CUT if hsh(x, y, z, 1) % 4 == 0 else SMOOTH


def face(x, y, z, top=None):
    """Wall material by course: plinth, ashlar, double brick bands every 7 courses, cut-sandstone top course."""
    if y <= 2:
        return plinth(x, y, z)
    if y == top:
        return CUT
    if y % 7 == 5:
        return BRICK
    return ashlar(x, y, z)


# ------------------------------------------------------------------ curtain wall
def wall_column(m, x, zc, arcade=True, top=WALK):
    """One x-slice of the curtain wall centred on zc (z zc-2 .. zc+2) with plinth step, corbel course, parapet with
    merlons outside and a low wall inside. Arcade niches on the inner face where x % 4 in 1..3."""
    zi, zo = zc - 2, zc + 2
    for z in range(zi, zo + 1):
        m.set(x, 0, z, STONE)
        for y in range(1, top + 1):
            m.set(x, y, z, face(x, y, z, top))
    m.set(x, 0, zo + 1, STONE)
    m.set(x, 1, zo + 1, stairs("stone_brick", "north"))              # plinth step outside
    m.set(x, top, zo + 1, stairs("stone_brick", "north", "top"))     # corbel course under the parapet
    for z in range(zi + 1, zo):
        m.set(x, top, z, TILE)                                       # walkway
    m.set(x, top + 1, zo, CUT)                                       # parapet
    if x % 2 == 0:
        m.set(x, top + 2, zo, ashlar(x, top + 2, zo))                # merlon
        m.set(x, top + 3, zo, slab("smooth_sandstone"))
    else:
        m.set(x, top + 2, zo, slab("smooth_sandstone"))              # crenel
    post = x % 4 == 0
    m.set(x, top + 1, zi, f"minecraft:stone_brick_wall[east=low,north=none,south=none,up={'true' if post else 'false'},waterlogged=false,west=low]")
    if x % 8 == 4:
        m.set(x, top + 2, zi, d.lantern(False))
    # loophole recess outside
    if x % 4 == 2:
        m.set(x, 4, zo, AIR); m.set(x, 5, zo, AIR)
    if arcade:
        k = x % 4
        if k == 0:
            m.set(x, 1, zi, STONE); m.set(x, 2, zi, STONE)           # pier foot
            for y in range(3, 5):
                m.set(x, y, zi, CUT)
        else:
            for z in (zi, zi + 1):
                for y in range(1, 4):
                    m.set(x, y, z, AIR)
            if k == 1:
                m.set(x, 4, zi, stairs("sandstone", "west", "top")); m.set(x, 4, zi + 1, stairs("sandstone", "west", "top"))
            elif k == 3:
                m.set(x, 4, zi, stairs("sandstone", "east", "top")); m.set(x, 4, zi + 1, stairs("sandstone", "east", "top"))
            else:
                m.set(x, 4, zi, AIR); m.set(x, 4, zi + 1, AIR)
                m.set(x, 5, zi, KEY)
                m.set(x, 3, zi + 1, sconce("north"))
            m.set(x, 0, zi, TILE); m.set(x, 0, zi + 1, TILE)
            bay = (x // 4) % 2
            if k == 1:
                m.set(x, 1, zi + 1, "minecraft:barrel[facing=up,open=false]" if bay == 0 else "supplementaries:sack[open=false]")
                if bay == 0:
                    m.set(x, 2, zi + 1, "minecraft:barrel[facing=up,open=false]")
            if k == 3:
                m.set(x, 1, zi + 1, "minecraft:hay_block[axis=y]" if bay == 1 else "minecraft:decorated_pot[cracked=false,facing=north,waterlogged=false]")


def murus():
    m = Model(SEG, 14, WALL_T + 2)
    for x in range(SEG):
        wall_column(m, x, 3)
    return m, (SEG // 2, 1, 3)


def murus_scalae():
    """Segment with a stair (2 wide) climbing along the inner face from x=0 to the walkway at x=7."""
    m = Model(SEG, 14, WALL_T + 4)
    zc = 5
    for x in range(SEG):
        wall_column(m, x, zc, arcade=False)
    zi = zc - 2
    for x in range(SEG):
        y = x + 1
        for z in (zi - 2, zi - 1):
            m.set(x, 0, z, STONE)
            for yy in range(1, y):
                m.set(x, yy, z, plinth(x, yy, z) if yy <= 2 else ashlar(x, yy, z))
            m.set(x, y, z, "supplementaries:stone_tile_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]")
        m.set(x, y + 1, zi - 3, f"minecraft:stone_brick_wall[east=low,north=none,south=none,up={'true' if x % 4 == 0 else 'false'},waterlogged=false,west=low]")
    # top step (x=7, y=8) is level with the walkway; the inner parapet is open there
    m.set(SEG - 1, WALK + 1, zi - 3, d.wall_post("stone_brick"))
    m.set(SEG - 1, WALK + 2, zi - 3, d.lantern(False))
    for x in (SEG - 3, SEG - 2, SEG - 1):
        m.set(x, WALK + 1, zi, AIR)
    m.set(SEG - 4, WALK + 1, zi, d.wall_post("stone_brick"))
    m.set(0, 3, zi, sconce("north"))
    return m, (SEG // 2, 1, zc)


# ------------------------------------------------------------------ towers
def _face_cells(x0, z0, x1, z1, side):
    if side == "north":
        return [(x, z0) for x in range(x0, x1 + 1)]
    if side == "south":
        return [(x, z1) for x in range(x0, x1 + 1)]
    if side == "west":
        return [(x0, z) for z in range(z0, z1 + 1)]
    return [(x1, z) for z in range(z0, z1 + 1)]


def _at(x0, z0, x1, z1, side, along):
    return {"north": (along, z0), "south": (along, z1), "west": (x0, along), "east": (x1, along)}[side]


def arch_window(m, x0, z0, x1, z1, side, along, y):
    """1-wide arched window: 2 high opening, keystone, top-slab sill outside, glass pane recessed."""
    x, z = _at(x0, z0, x1, z1, side, along)
    dx, dz = STEP[side]
    m.set(x, y, z, "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
    m.set(x, y + 1, z, "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
    m.set(x, y + 2, z, KEY)
    m.set(x + dx, y - 1, z + dz, slab("smooth_sandstone", "top"))


def loophole(m, x0, z0, x1, z1, side, along, y):
    x, z = _at(x0, z0, x1, z1, side, along)
    m.set(x, y, z, "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
    m.set(x, y + 1, z, "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")


def arch_opening(m, x0, z0, x1, z1, side, centre, y, w=3, h=2):
    """Passage through a tower wall (walkway door): w wide, h high, arched top."""
    half = w // 2
    for a in range(centre - half, centre + half + 1):
        x, z = _at(x0, z0, x1, z1, side, a)
        for yy in range(y, y + h):
            m.set(x, yy, z, AIR)
        if y > 0:
            m.set(x, y - 1, z, TILE)
    lo, hi = _at(x0, z0, x1, z1, side, centre - half), _at(x0, z0, x1, z1, side, centre + half)
    if side in ("north", "south"):
        m.set(lo[0], y + h, lo[1], stairs("sandstone", "west", "top")); m.set(hi[0], y + h, hi[1], stairs("sandstone", "east", "top"))
    else:
        m.set(lo[0], y + h, lo[1], stairs("sandstone", "north", "top")); m.set(hi[0], y + h, hi[1], stairs("sandstone", "south", "top"))
    for a in range(centre - half + 1, centre + half):
        x, z = _at(x0, z0, x1, z1, side, a)
        m.set(x, y + h, z, AIR)
    x, z = _at(x0, z0, x1, z1, side, centre)
    m.set(x, y + h + 1, z, KEY)


def tower(m, x0, z0, x1, z1, top, skip=(), door=None, passages=(), windows=(), slits=(), banner=None, ladder=None,
          floors=(WALK,), roof=True):
    """Hollow tower with 1-thick walls x0..x1/z0..z1 up to `top`; `skip` = outside cells not to touch (wall stubs)."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, 0, z, STONE if x in (x0, x1) or z in (z0, z1) else TILE)
    corners = {(x0, z0), (x1, z0), (x0, z1), (x1, z1)}
    for y in range(1, top + 1):
        for side in ("north", "south", "west", "east"):
            for (x, z) in _face_cells(x0, z0, x1, z1, side):
                st = face(x, y, z, top)
                if 3 <= y < top and y % 7 != 5:
                    if (x, z) in corners:
                        st = QUOIN if y % 2 else SMOOTH
                m.set(x, y, z, st)
    # quoins: alternating long/short stones at the corners
    for (cx, cz) in corners:
        for y in range(3, top):
            if y % 7 == 5:
                continue
            sx = 1 if cx == x0 else -1
            sz = 1 if cz == z0 else -1
            m.set(cx, y, cz, QUOIN)
            if y % 2:
                m.set(cx + sx, y, cz, QUOIN)
            else:
                m.set(cx, y, cz + sz, QUOIN)
    for f in floors:
        for x in range(x0 + 1, x1):
            for z in range(z0 + 1, z1):
                m.set(x, f, z, PLANKS)
        # string course outside at floor level
        d.ring(m, x0, z0, x1, z1, f, lambda fc: stairs("smooth_sandstone", OPP[fc], "top"))
    # plinth step and cornice
    d.ring(m, x0, z0, x1, z1, 1, lambda fc: stairs("stone_brick", OPP[fc]))
    for (cx, cz) in ((x0 - 1, z0 - 1), (x1 + 1, z0 - 1), (x0 - 1, z1 + 1), (x1 + 1, z1 + 1)):
        m.set(cx, 1, cz, slab("stone_brick"))
        m.set(cx, 0, cz, STONE)
    d.ring(m, x0, z0, x1, z1, 0, lambda fc: STONE)
    d.cornice(m, x0, z0, x1, z1, top, block="sandstone")
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            m.set(x, top, z, PLANKS)
    if roof:
        low_hip_roof(m, x0, z0, x1, z1, top + 1)
        cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
        ys = [y for (x, y, z) in m.blocks if x == cx and z == cz]
        m.set(cx, max(ys) + 1, cz, "supplementaries:urn")
    for side, along, y in windows:
        arch_window(m, x0, z0, x1, z1, side, along, y)
    for side, along, y in slits:
        loophole(m, x0, z0, x1, z1, side, along, y)
    for side, centre, y in passages:
        arch_opening(m, x0, z0, x1, z1, side, centre, y)
    if door:
        side, along = door
        x, z = _at(x0, z0, x1, z1, side, along)
        m.set(x, 1, z, f"minecraft:spruce_door[facing={side},half=lower,hinge=left,open=false,powered=false]")
        m.set(x, 2, z, f"minecraft:spruce_door[facing={side},half=upper,hinge=left,open=false,powered=false]")
        m.set(x, 3, z, KEY)
        dx, dz = STEP[side]
        m.set(x + dx, 0, z + dz, TILE)
        if side in ("north", "south"):
            for sx in (-1, 1):
                if (x + sx + dx, z + dz) not in skip:
                    m.set(x + sx + dx, 3, z + dz, sconce(side))
        else:
            for sz in (-1, 1):
                if (x + dx, z + sz + dz) not in skip:
                    m.set(x + dx, 3, z + sz + dz, sconce(side))
    if banner:
        side, along, y = banner
        x, z = _at(x0, z0, x1, z1, side, along)
        dx, dz = STEP[side]
        m.set(x + dx, y, z + dz, BANNER.format(side))
    if ladder:
        lx, lz, facing = ladder
        for y in range(1, floors[-1] + 1):
            m.set(lx, y, lz, LADDER.format(facing))
    # interior lights
    cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
    for f in floors:
        m.set(cx, f - 1, cz, d.lantern(True))
    m.set(cx, top - 1, cz, d.lantern(True))


def low_hip_roof(m, x0, z0, x1, z1, base_y, block="brick", overhang=1):
    """Shallow Roman tiled hip roof (rise 1 per 2 blocks) built from slabs, eaves one block out."""
    X0, Z0, X1, Z1 = x0 - overhang, z0 - overhang, x1 + overhang, z1 + overhang
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            dd = min(x - X0, X1 - x, z - Z0, Z1 - z)
            y = base_y + dd // 2
            m.set(x, y, z, slab(block, "bottom" if dd % 2 == 0 else "top"))
            for yy in range(base_y, y):
                if dd >= 2:
                    m.set(x, yy, z, f"minecraft:{block}s")
    # ridge cap
    return base_y + min(X1 - X0, Z1 - Z0) // 4


def furnish_ground(m, x0, z0, x1, z1):
    m.set(x0 + 1, 1, z1 - 1, "minecraft:barrel[facing=up,open=false]")
    m.set(x0 + 2, 1, z1 - 1, "minecraft:barrel[facing=up,open=false]")
    m.set(x0 + 1, 2, z1 - 1, "minecraft:barrel[facing=up,open=false]")
    m.set(x0 + 1, 1, z1 - 2, "supplementaries:sack[open=false]")
    m.set(x1 - 1, 1, z0 + 1, "minecraft:hay_block[axis=y]")
    m.set(x1 - 2, 1, z1 - 1, "minecraft:chest[facing=north,type=single,waterlogged=false]")
    m.set(x0 + 1, 1, z0 + 1, "minecraft:grindstone[face=floor,facing=south]")


def furnish_upper(m, x0, z0, x1, z1, y):
    m.set(x0 + 1, y, z1 - 2, "minecraft:red_bed[facing=north,occupied=false,part=head]")
    m.set(x0 + 1, y, z1 - 1, "minecraft:red_bed[facing=north,occupied=false,part=foot]")
    m.set(x0 + 3, y, z1 - 1, "minecraft:fletching_table")
    m.set(x0 + 4, y, z1 - 1, "minecraft:barrel[facing=up,open=false]")
    m.set(x1 - 1, y, z0 + 1, d.fence("spruce"))
    m.set(x1 - 1, y + 1, z0 + 1, "minecraft:spruce_pressure_plate[powered=false]")
    m.set(x1 - 2, y, z0 + 1, stairs("spruce", "east"))


def turris(corner=False):
    n = 11
    sx = n + 2
    m = Model(sx, 26, sx)
    x0, z0, x1, z1 = 1, 1, n, n
    zc = (z0 + z1) // 2
    skip = set()
    for z in range(zc - 2, zc + 3):
        skip.add((0, z))
    if corner:
        for x in range(zc - 2, zc + 3):
            skip.add((x, 0))
    else:
        for z in range(zc - 2, zc + 3):
            skip.add((sx - 1, z))
    passages = [("west", zc, WALK + 1)] + ([("north", zc, WALK + 1)] if corner else [("east", zc, WALK + 1)])
    windows = [("south", x0 + 3, WALK + 2), ("south", x1 - 3, WALK + 2), ("east", z1 - 3, WALK + 2)]
    windows += [("north", x0 + 2, WALK + 2), ("north", x1 - 2, WALK + 2)] if corner else \
               [("north", x0 + 3, WALK + 2), ("north", x1 - 3, WALK + 2), ("west", z0 + 2, WALK + 2), ("east", z0 + 2, WALK + 2)]
    windows += [("west", z1 - 2, WALK + 2)]
    if corner:
        windows += [("east", z0 + 3, WALK + 2)]
    slits = [("south", zc, 4), ("east", z1 - 2, 4), ("west", z1 - 2, 4) if not corner else ("south", x0 + 2, 4)]
    tower(m, x0, z0, x1, z1, 15, skip=skip, door=("north", x0 + 2 if corner else zc), passages=passages,
          windows=windows, slits=slits, banner=("south", zc, 13), ladder=(x1 - 1, z1 - 2, "west"))
    # wall stubs: one slice of curtain wall where the neighbouring segment joins
    wall_column(m, 0, zc, arcade=False)
    if corner:
        # rotated stub along z at x = zc (wall coming from the north)
        stub = Model(1, 14, WALL_T + 2)
        wall_column(stub, 0, 3, arcade=False)
        for (x, y, z), st in stub.blocks.items():
            m.set(zc - 3 + z, y, 0, _rot_cw(st))
    else:
        wall_column(m, sx - 1, zc, arcade=False)
    furnish_ground(m, x0, z0, x1, z1)
    furnish_upper(m, x0, z0, x1, z1, WALK + 1)
    return m, (zc, 1, zc)


def _rot_cw(st):
    """Rotate a block state 90 degrees so a stub built along x (outside = south) runs along z with outside = east."""
    rot = {"north": "west", "west": "south", "south": "east", "east": "north"}
    if "facing=" in st:
        for k, v in rot.items():
            if f"facing={k}" in st:
                return st.replace(f"facing={k}", f"facing={v}")
    if "_wall[" in st:
        return st.replace("east=low", "E").replace("west=low", "W").replace("north=none", "north=low").replace("south=none", "south=low").replace("E", "east=none").replace("W", "west=none")
    return st


def round_tower_mask(x0, x1, z0, z1):
    """Footprint: rectangle at the back, semicircle at the front (south)."""
    cx, r = (x0 + x1) / 2, (x1 - x0) / 2 + 0.5
    zr = z1 - (x1 - x0) // 2
    cells = set()
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if z <= zr or (x - cx) ** 2 + (z - zr) ** 2 <= r * r:
                cells.add((x, z))
    return cells


def _outside_dirs(mask, x, z):
    return [f for f, (dx, dz) in STEP.items() if (x + dx, z + dz) not in mask]


def mask_tower(m, mask, top, skip=(), floors=(WALK,), windows=(), slits=(), door=None, ladder=None, banner=None,
               passages=()):
    """Tower on an arbitrary footprint: 1-thick shell, floors, plinth step, string courses, crenellated platform."""
    shell = {(x, z) for (x, z) in mask
             if any((x + dx, z + dz) not in mask for dx in (-1, 0, 1) for dz in (-1, 0, 1))}
    for (x, z) in mask:
        m.set(x, 0, z, STONE if (x, z) in shell else TILE)
        if (x, z) in shell:
            for y in range(1, top + 1):
                m.set(x, y, z, face(x, y, z, top))
    for f in list(floors) + [top]:
        for (x, z) in mask - shell:
            m.set(x, f, z, TILE if f == top else PLANKS)

    def ring(y, fn):
        seen = {}
        for (x, z) in shell:
            for f in _outside_dirs(mask, x, z):
                dx, dz = STEP[f]
                c = (x + dx, z + dz)
                if c in skip:
                    continue
                seen.setdefault(c, []).append(f)
        for (x, z), fs in seen.items():
            m.set(x, y, z, fn(fs))
        return seen

    def stair_or_slab(block, half):
        return lambda fs: stairs(block, OPP[fs[0]], half) if len(fs) == 1 else slab(block, "top" if half == "top" else "bottom")

    for (x, z) in ring(1, stair_or_slab("stone_brick", "bottom")):
        m.set(x, 0, z, STONE)
    for f in floors:
        ring(f, stair_or_slab("smooth_sandstone", "top"))
    ring(top, stair_or_slab("sandstone", "top"))
    for (x, z) in shell:
        m.set(x, top + 1, z, CUT)
        if (x + z) % 2 == 0:
            m.set(x, top + 2, z, ashlar(x, top + 2, z)); m.set(x, top + 3, z, slab("smooth_sandstone"))
        else:
            m.set(x, top + 2, z, slab("smooth_sandstone"))
    for (x, z, y) in windows:
        f = "south" if "south" in _outside_dirs(mask, x, z) else _outside_dirs(mask, x, z)[0]
        dx, dz = STEP[f]
        for yy in (y, y + 1):
            m.set(x, yy, z, "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
        m.set(x, y + 2, z, KEY)
        m.set(x + dx, y - 1, z + dz, slab("smooth_sandstone", "top"))
    for (x, z, y) in slits:
        for yy in (y, y + 1):
            m.set(x, yy, z, "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
    for (cells, y) in passages:
        for (x, z) in cells:
            m.set(x, y - 1, z, TILE); m.set(x, y, z, AIR); m.set(x, y + 1, z, AIR)
    if door:
        x, z, f = door
        m.set(x, 1, z, f"minecraft:spruce_door[facing={f},half=lower,hinge=left,open=false,powered=false]")
        m.set(x, 2, z, f"minecraft:spruce_door[facing={f},half=upper,hinge=left,open=false,powered=false]")
        m.set(x, 3, z, KEY)
        dx, dz = STEP[f]
        for sgn in (-1, 1):
            m.set(x + sgn + dx, 3, z + dz, sconce(f))
    if ladder:
        lx, lz, f = ladder
        for y in range(1, top + 1):
            m.set(lx, y, lz, LADDER.format(f))
    if banner:
        x, z, y, f = banner
        m.set(x, y, z, BANNER.format(f))
    xs = [x for x, _ in mask]; zs = [z for _, z in mask]
    cx, cz = (min(xs) + max(xs)) // 2, (min(zs) + max(zs)) // 2
    for f in floors:
        m.set(cx, f - 1, cz, d.lantern(True))
    m.set(cx, top - 1, cz, d.lantern(True))
    return shell


def porta():
    """Gatehouse after the Porta Appia: two half-round towers either side of a 5-wide arched passage, a gallery
    storey with arched windows and a dedication panel above, crenellated tops."""
    sx, sz = 25, 17
    m = Model(sx, 28, sz)
    zc = 5
    z0, z1 = 1, 15          # tower depth (round front reaches z1)
    zf = 11                 # front face of the central block
    TOP = 19
    for (x0, x1) in ((1, 9), (15, 23)):
        left = x0 == 1
        mask = round_tower_mask(x0, x1, z0, z1)
        cx = (x0 + x1) // 2
        outer_x = x0 if left else x1
        inner_x = x1 if left else x0
        skip = {(0 if left else sx - 1, z) for z in range(zc - 2, zc + 3)}
        edge = [(x, z) for (x, z) in mask if _outside_dirs(mask, x, z)]
        zr = z1 - (x1 - x0) // 2

        def pick(tx, tz):
            return min(edge, key=lambda c: (c[0] - tx) ** 2 + (c[1] - tz) ** 2)
        dl, dr = pick(cx - 3.3, zr + 3.3), pick(cx + 3.3, zr + 3.3)
        win = []
        for y in (WALK + 2, 15):
            win += [(cx, z1, y), (dl[0], dl[1], y), (dr[0], dr[1], y), (cx, z0, y)]
        win += [(outer_x, zf - 2, WALK + 2), (outer_x, zf - 2, 15)]
        mask_tower(m, mask, TOP, skip=skip, floors=(WALK, 14), windows=win,
                   slits=[(cx, z1, 4), (dl[0], dl[1], 4), (dr[0], dr[1], 4), (outer_x, zf - 2, 4)],
                   door=(cx, z0, "north"), ladder=(x0 + 1 if left else x1 - 1, z0 + 1, "east" if left else "west"),
                   banner=(cx, z1 + 1, 17, "south"),
                   passages=[([(outer_x, z) for z in range(zc - 1, zc + 2)], WALK + 1),
                             ([(inner_x, 7)], WALK + 1)])
        furnish_ground(m, x0, z0, x1, zf)
    wall_column(m, 0, zc, arcade=False)
    wall_column(m, sx - 1, zc, arcade=False)
    px0, px1 = 10, 14
    for x in range(px0, px1 + 1):
        for z in range(z0, zf + 1):
            m.set(x, 0, z, TILE)
            for y in range(1, 6):
                m.set(x, y, z, AIR)
            m.set(x, 6, z, CUT)
            for y in range(7, 16):
                m.set(x, y, z, face(x, y, z, 15) if z in (z0, zf) else (PLANKS if y == WALK else AIR))
    # arches on both faces, vault ribs
    for z in (z0, zf):
        for x in range(px0, px1 + 1):
            m.set(x, 6, z, AIR if px0 < x < px1 else stairs("sandstone", "west" if x == px0 else "east", "top"))
            m.set(x, 7, z, KEY if x == 12 else CUT)
    for z in range(z0 + 2, zf - 1, 3):
        m.set(px0, 6, z, stairs("sandstone", "west", "top")); m.set(px1, 6, z, stairs("sandstone", "east", "top"))
    for x in range(px0, px1 + 1):
        m.set(x, 5, zf - 1, "minecraft:iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
    m.set(12, 5, (z0 + zf) // 2, d.lantern(True))
    # gallery windows + dedication panel with gilded centre
    for z in (z0, zf):
        side = "north" if z == z0 else "south"
        dz = STEP[side][1]
        for x in (11, 13):
            for yy in (10, 11):
                m.set(x, yy, z, "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
            m.set(x, 12, z, KEY)
            m.set(x, 9, z + dz, slab("smooth_sandstone", "top"))
        m.set(12, 10, z, d.CAPITAL); m.set(12, 11, z, d.CAPITAL)
        for x in range(px0, px1 + 1):
            m.set(x, 8, z, d.TRIM if px0 < x < px1 else "minecraft:chiseled_quartz_block")
        m.set(12, 8, z, "minecraft:gold_block")
        for x in (px0, px1):
            m.set(x, 3, z + dz, sconce(side))
    # battlement terrace over the gallery
    for x in range(px0, px1 + 1):
        for z in range(z0, zf + 1):
            m.set(x, 15, z, TILE)
        for z in (z0, zf):
            m.set(x, 16, z, CUT)
            if x % 2 == 0:
                m.set(x, 17, z, ashlar(x, 17, z)); m.set(x, 18, z, slab("smooth_sandstone"))
            else:
                m.set(x, 17, z, slab("smooth_sandstone"))
    for x in range(px0, px1 + 1):
        m.set(x, 14, z0 - 1, stairs("sandstone", "south", "top")); m.set(x, 14, zf + 1, stairs("sandstone", "north", "top"))
    # road through the gate
    for x in range(px0, px1 + 1):
        for z in (0, zf + 1, zf + 2):
            m.set(x, 0, z, TILE)
    return m, (12, 1, zc)


PIECES = {
    "walls/murus": murus,
    "walls/murus_scalae": murus_scalae,
    "walls/turris": lambda: turris(False),
    "walls/turris_angularis": lambda: turris(True),
    "walls/porta": porta,
}


def preview():
    """Dev-only composite (not part of the Roma pack): corner tower with a north arm, segments, stair, tower, gate."""
    row = [turris(True), murus(), murus_scalae(), murus(), turris(False), murus(), porta(), murus(), murus(), turris(False)]
    total = sum(p[0].sx for p in row)
    arm = 3
    zc = SEG * arm + 8
    m = Model(total, 30, zc + 12)
    x = 0
    for pm, off in row:
        dz = zc - off[2]
        for (bx, by, bz), st in pm.blocks.items():
            m.set(x + bx, by, bz + dz, st)
        x += pm.sx
    # north arm from the corner tower (tower-local wall axis x = 6, tower z0 = zc - 6)
    seg, off = murus()
    tz0 = zc - 6
    for i in range(arm):
        for (bx, by, bz), st in seg.blocks.items():
            m.set(6 - 3 + bz, by, tz0 - 1 - (i * SEG + bx), _rot_cw(st))
    return m, (total // 2, 1, zc)


# ------------------------------------------------------------------ rotation helpers
_CW = {"north": "east", "east": "south", "south": "west", "west": "north"}


def rotate_state(st, k):
    """Rotate a block state k quarter turns clockwise (seen from above)."""
    if "[" not in st or k % 4 == 0:
        return st
    name, props = st[:-1].split("[", 1)
    kv = [p.split("=", 1) for p in props.split(",") if p]
    for _ in range(k % 4):
        out = []
        for key, val in kv:
            if key == "facing" and val in _CW:
                val = _CW[val]
            elif key == "axis" and val in ("x", "z"):
                val = "z" if val == "x" else "x"
            elif key == "rotation" and val.isdigit():
                val = str((int(val) + 4) % 16)
            if key in _CW:
                key = _CW[key]
            out.append([key, val])
        kv = out
    kv.sort()
    return name + "[" + ",".join(f"{a}={b}" for a, b in kv) + "]"


def rotate_model(m, k):
    """New model turned k quarter turns clockwise: a piece whose outside faced south faces west after k=1."""
    k %= 4
    r = m
    for _ in range(k):
        n = Model(r.sz, r.sy, r.sx)
        for (x, y, z), st in r.blocks.items():
            n.set(r.sz - 1 - z, y, x, rotate_state(st, 1))
        r = n
    return r


def blit(dst, src, ox, oz, oy=0):
    for (x, y, z), st in src.blocks.items():
        dst.set(ox + x, oy + y, oz + z, st)


def wall_run(dst, length, outside, ax, az):
    """Curtain wall of `length` slices. outside = side facing the field; (ax, az) = where the run's first slice sits on
    the wall centre line. The run goes east (outside south/north) or south (outside east/west)."""
    seg = Model(length, 14, WALL_T + 2)
    for x in range(length):
        wall_column(seg, x, 3, arcade=False)
    k = {"south": 0, "west": 1, "north": 2, "east": 3}[outside]
    r = rotate_model(seg, k)
    if outside == "south":
        blit(dst, r, ax, az - 3)
    elif outside == "north":
        blit(dst, r, ax - (length - 1) + (length - 1), az - 3)  # rotated 180: x mirrored, fix below
    elif outside == "west":
        blit(dst, r, ax - 3, az)
    else:
        blit(dst, r, ax - 3, az)
    return r
