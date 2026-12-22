"""Architectural details for the Roma style. All functions draw into a voxel.Model.
Front of every building = south (+z). Directions: north = -z, south = +z, west = -x, east = +x."""
import math
from voxel import stairs, slab

STONE = "minecraft:stone_bricks"
TRIM = "minecraft:smooth_quartz"
COLUMN = "minecraft:quartz_pillar[axis=y]"
CAPITAL = "minecraft:chiseled_quartz_block"
FRIEZE = "minecraft:chiseled_sandstone"
GOLD = "rebuildrome:gilded_stone"
OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}
STEP = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def fence(wood="spruce", **sides):
    s = {k: "false" for k in ("east", "north", "south", "west")}
    s.update({k: "true" for k, v in sides.items() if v})
    return f"minecraft:{wood}_fence[east={s['east']},north={s['north']},south={s['south']},waterlogged=false,west={s['west']}]"


def wall_post(block="stone_brick"):
    return f"minecraft:{block}_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"


def trapdoor(wood, facing, half="top", open_=False):
    return f"minecraft:{wood}_trapdoor[facing={facing},half={half},open={'true' if open_ else 'false'},powered=false,waterlogged=false]"


def lantern(hanging=True):
    return f"minecraft:lantern[hanging={'true' if hanging else 'false'},waterlogged=false]"


def column(m, x, z, y0, h, flare=False, base=TRIM, mat=None, trim=None, kind="blockypillar"):
    """Column of total height h with base and capital; `mat`/`trim` = stone of the shaft / of base and capital."""
    import ornament as o
    o.shaft(m, x, z, y0, y0 + h - 1, mat or o.MARBLE, trim, kind)


def pilasters(m, x0, z0, x1, z1, y0, y1, every=4, mat=None, trim=None):
    """Square pilasters with base and capital set into the wall line every n blocks (and at the corners)."""
    import ornament as o
    pts = set()
    for x in range(x0, x1 + 1):
        if (x - x0) % every == 0 or x == x1:
            pts.add((x, z0)); pts.add((x, z1))
    for z in range(z0, z1 + 1):
        if (z - z0) % every == 0 or z == z1:
            pts.add((x0, z)); pts.add((x1, z))
    for (x, z) in pts:
        if m.get(x, y0 + 1, z) == "minecraft:air":
            continue  # opening (door/shop)
        o.shaft(m, x, z, y0, y1, mat or o.MARBLE, trim, "squarepillar")


def ring(m, x0, z0, x1, z1, y, state_fn):
    """Calls state_fn(facing_outwards) for each cell of the rectangle ring one block OUTSIDE x0..x1/z0..z1."""
    for x in range(x0, x1 + 1):
        m.set(x, y, z0 - 1, state_fn("north")); m.set(x, y, z1 + 1, state_fn("south"))
    for z in range(z0, z1 + 1):
        m.set(x0 - 1, y, z, state_fn("west")); m.set(x1 + 1, y, z, state_fn("east"))


def cornice(m, x0, z0, x1, z1, y, block="quartz"):
    """Protruding cornice around walls x0..x1/z0..z1: upside-down stairs one block outside (dentil look by
    alternating with top slabs)."""
    def st(f):
        return stairs(block, OPP[f], "top")
    ring(m, x0, z0, x1, z1, y, st)
    for (x, z) in ((x0 - 1, z0 - 1), (x1 + 1, z0 - 1), (x0 - 1, z1 + 1), (x1 + 1, z1 + 1)):
        m.set(x, y, z, slab(block if block != "quartz" else "smooth_quartz", "top"))


def plinth_step(m, x0, z0, x1, z1, y=0):
    """Stepped base: stone brick stairs one block outside the walls."""
    ring(m, x0, z0, x1, z1, y, lambda f: stairs("stone_brick", OPP[f]))
    for (x, z) in ((x0 - 1, z0 - 1), (x1 + 1, z0 - 1), (x0 - 1, z1 + 1), (x1 + 1, z1 + 1)):
        m.set(x, y, z, slab("stone_brick"))


def window(m, x, y, z, facing, h=2, glass="minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]",
           shutters=None):
    """Window in a wall facing `facing`: glass, lintel, thin marble sill and hood outside, optional open shutters
    (wood name) on both sides."""
    import ornament as o
    dx, dz = STEP[facing]
    for i in range(h):
        m.set(x, y + i, z, glass)
    m.set(x, y + h, z, stairs("smooth_quartz", OPP[facing], "top"))
    if m.get(x + dx, y - 1, z + dz) == "minecraft:air":
        m.set(x + dx, y - 1, z + dz, o.panel("full", facing, "top", False))
    if m.get(x + dx, y + h, z + dz) == "minecraft:air":
        m.set(x + dx, y + h, z + dz, o.panel("full", facing, "bottom", False))
    if shutters:
        sx, sz = (1, 0) if facing in ("north", "south") else (0, 1)
        for sgn in (-1, 1):
            ox, oz = x + dx + sgn * sx, z + dz + sgn * sz
            for i in range(h):
                if m.get(ox, y + i, oz) == "minecraft:air":
                    m.set(ox, y + i, oz, trapdoor(shutters, facing, "top", True))


def awning(m, x0, x1, y, z, facing, colours=("crimson", "birch")):
    """Striped awning: closed top trapdoors one block in front of the wall line, alternating colours."""
    dx, dz = STEP[facing]
    for i, x in enumerate(range(x0, x1 + 1)):
        m.set(x + dx * 0, y, z + dz, trapdoor(colours[i % 2], OPP[facing], "top"))


def planter(m, x, y, z, plant="red_tulip"):
    m.set(x, y, z, f"minecraft:potted_{plant}")


def gable_roof(m, x0, z0, x1, z1, base_y, block="brick", axis="x", overhang=1, gable=None, ridge_post=True):
    """Tiled gable roof over walls x0..x1/z0..z1 at the low Roman pitch. axis = ridge direction.
    gable: block for the end walls. Temple-like roofs (axis z, no gable block) get a raking cornice of marble."""
    import ornament as o
    return o.gable(m, x0, z0, x1, z1, base_y, axis, overhang, gable, marble=True)


def hip_roof(m, x0, z0, x1, z1, base_y, block="brick", overhang=1, holes=()):
    """Tiled hipped roof; holes = list of (x0,z0,x1,z1) openings (compluvium) the roof slopes into."""
    import ornament as o
    return o.hipped(m, x0, z0, x1, z1, base_y, overhang, holes)


def pediment(m, x0, x1, z, base_y, facing="south", fill=TRIM, relief=True):
    """Tympanum in the plane z under the low gable roof over x0..x1 (overhang 1): painted ground, gilded relief in the
    middle, acroteria on the corners and the top. Returns the y of the ridge."""
    import ornament as o
    mid, dz = (x0 + x1) / 2, STEP[facing][1]
    apex = base_y
    for x in range(x0, x1 + 1):
        up = (min(x - x0, x1 - x) + 1) // 2
        for y in range(base_y, base_y + up):
            inner = y < base_y + up - 1 and y >= base_y
            m.set(x, y, z, "minecraft:red_terracotta" if relief and inner and up >= 2 else fill)
        apex = max(apex, base_y + up)
    if relief and x1 - x0 >= 8:
        for x in range(x0 + 3, x1 - 2):
            if m.get(x, base_y, z) == "minecraft:red_terracotta" and m.get(x, base_y, z + dz) == "minecraft:air":
                typ = "boss" if abs(x - mid) < 1 else ("roundel" if int(abs(x - mid)) % 2 == 0 else "slot")
                m.set(x, base_y, z + dz, o.panel(typ, facing, mat=GOLD if abs(x - mid) < 1.6 else TRIM))
    top = max([y for (x, y, zz) in m.blocks if zz == z and x == int(mid)] + [apex])
    m.set(int(mid), top + 1, z, o.pillar("full_pillar", GOLD, "blockypillar"))
    for x in (x0 - 1, x1 + 1):
        if m.get(x, base_y + 1, z) == "minecraft:air" and m.get(x, base_y, z) != "minecraft:air":
            m.set(x, base_y + 1, z, o.post("up", "pinched", GOLD))
    return apex


def entablature(m, x0, z0, x1, z1, y, frieze=True):
    """Architrave (quartz) + frieze band + protruding cornice on top, over a colonnade rectangle."""
    m.fill(x0, y, z0, x1, y, z1, TRIM)
    if frieze:
        for x in range(x0, x1 + 1):
            for z in (z0, z1):
                m.set(x, y + 1, z, FRIEZE if x % 2 == 0 else TRIM)
        for z in range(z0, z1 + 1):
            for x in (x0, x1):
                m.set(x, y + 1, z, FRIEZE if z % 2 == 0 else TRIM)
        m.fill(x0 + 1, y + 1, z0 + 1, x1 - 1, y + 1, z1 - 1, TRIM)
    cornice(m, x0, z0, x1, z1, y + (2 if frieze else 1) - 1)


def brazier(m, x, y, z):
    m.set(x, y, z, wall_post("stone_brick"))
    m.set(x, y + 1, z, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")


def statue_plinth(m, x, y, z, top=None, facing="south"):
    """Statue on a pedestal."""
    m.set(x, y, z, "minecraft:chiseled_stone_bricks")
    m.set(x, y + 1, z, "minecraft:smooth_quartz")
    m.set(x, y + 2, z, top or f"supplementaries:statue[facing={facing},powered=false,waterlogged=false]")


def dome(m, cx, cz, r, base_y, block="minecraft:smooth_stone", oculus=1):
    """Hemispherical dome shell (radius r) with an oculus."""
    for y in range(0, r + 1):
        rr = math.sqrt(max(0, r * r - y * y))
        inner = math.sqrt(max(0, (r - 1) ** 2 - y * y))
        for z in range(cz - r, cz + r + 1):
            for x in range(cx - r, cx + r + 1):
                d = math.hypot(x - cx, z - cz)
                if inner - 0.5 < d <= rr + 0.5 and d >= oculus - 0.5 + (0 if y < r - 1 else 0):
                    if y >= r - 1 and d < oculus + 0.5:
                        continue
                    m.set(x, base_y + y, z, block)


def low_hip_roof(m, x0, z0, x1, z1, base_y, block="brick", overhang=1, holes=()):
    """Shallow Roman tiled hip roof (rise 1 per 2 blocks), optional holes (open courts) it slopes into."""
    import ornament as o
    return o.hipped(m, x0, z0, x1, z1, base_y, overhang, holes, solid=f"minecraft:{block}s")
