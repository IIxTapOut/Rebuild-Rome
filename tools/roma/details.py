"""Architectural details for the Roma style. All functions draw into a voxel.Model.
Front of every building = south (+z). Directions: north = -z, south = +z, west = -x, east = +x."""
import math
from voxel import stairs, slab

STONE = "minecraft:stone_bricks"
TRIM = "minecraft:smooth_quartz"
COLUMN = "minecraft:quartz_pillar[axis=y]"
CAPITAL = "minecraft:chiseled_quartz_block"
FRIEZE = "minecraft:chiseled_sandstone"
GOLD = "minecraft:gold_block"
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


def column(m, x, z, y0, h, flare=False, base=TRIM):
    """Column of total height h: base, quartz shaft, chiseled capital (optionally flared with upside-down stairs)."""
    m.set(x, y0, z, base)
    for y in range(y0 + 1, y0 + h - 1):
        m.set(x, y, z, COLUMN)
    m.set(x, y0 + h - 1, z, CAPITAL)
    if flare:
        for f, (dx, dz) in STEP.items():
            if m.get(x + dx, y0 + h - 1, z + dz) == "minecraft:air":
                m.set(x + dx, y0 + h - 1, z + dz, stairs("quartz", OPP[f], "top"))
            if m.get(x + dx, y0, z + dz) == "minecraft:air":
                m.set(x + dx, y0, z + dz, stairs("smooth_quartz", OPP[f], "bottom"))


def pilasters(m, x0, z0, x1, z1, y0, y1, every=4):
    """Flat quartz pilasters set into the wall line every n blocks (and at the corners)."""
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
        for y in range(y0, y1):
            m.set(x, y, z, COLUMN)
        m.set(x, y1, z, CAPITAL)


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
    """Window in a wall facing `facing`: glass, lintel (upside-down stairs) above, sill (top trapdoor) outside,
    optional open shutters (wood name) on both sides outside."""
    dx, dz = STEP[facing]
    for i in range(h):
        m.set(x, y + i, z, glass)
    m.set(x, y + h, z, stairs("smooth_quartz", OPP[facing], "top"))
    m.set(x + dx, y - 1, z + dz, trapdoor("spruce", OPP[facing], "top"))
    if shutters:
        sx, sz = (1, 0) if facing in ("north", "south") else (0, 1)
        for sgn in (-1, 1):
            ox, oz = x + dx + sgn * sx, z + dz + sgn * sz
            for i in range(h):
                if m.get(ox, y + i, oz) == "minecraft:air":
                    m.set(ox, y + i, oz, trapdoor(shutters, OPP[facing] if False else facing, "top", True))


def awning(m, x0, x1, y, z, facing, colours=("crimson", "birch")):
    """Striped awning: closed top trapdoors one block in front of the wall line, alternating colours."""
    dx, dz = STEP[facing]
    for i, x in enumerate(range(x0, x1 + 1)):
        m.set(x + dx * 0, y, z + dz, trapdoor(colours[i % 2], OPP[facing], "top"))


def planter(m, x, y, z, plant="red_tulip"):
    m.set(x, y, z, f"minecraft:potted_{plant}")


def gable_roof(m, x0, z0, x1, z1, base_y, block="brick", axis="x", overhang=1, gable=None, ridge_post=True):
    """Gable roof over walls x0..x1/z0..z1. axis = ridge direction. Overhang on all sides (needs model margin).
    gable: block for the triangular end walls (inside the wall line). Ridge: slab row with wall posts at the ends."""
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
                # underside of the overhang at the gable ends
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
            st = slab(block)
            if axis == "x":
                m.set(b, top, mid, st)
            else:
                m.set(mid, top, b, st)
        if ridge_post:
            ends = (b0, b1)
            for b in ends:
                if axis == "x":
                    m.set(b, top, mid, wall_post("brick"))
                else:
                    m.set(mid, top, b, wall_post("brick"))
    return top


def hip_roof(m, x0, z0, x1, z1, base_y, block="brick", overhang=1, holes=()):
    """Hipped roof; holes = list of (x0,z0,x1,z1) openings (compluvium) the roof slopes into."""
    X0, Z0, X1, Z1 = x0 - overhang, z0 - overhang, x1 + overhang, z1 + overhang

    def inside_hole(x, z):
        return any(h[0] <= x <= h[2] and h[1] <= z <= h[3] for h in holes)

    def dist(x, z):
        if not (X0 <= x <= X1 and Z0 <= z <= Z1) or inside_hole(x, z):
            return -1
        d = min(x - X0, X1 - x, z - Z0, Z1 - z)
        for h in holes:
            d = min(d, max(h[0] - x, x - h[2], h[1] - z, z - h[3]) - 1)
        return d

    top = base_y
    for z in range(Z0, Z1 + 1):
        for x in range(X0, X1 + 1):
            d = dist(x, z)
            if d < 0:
                continue
            y = base_y + d
            top = max(top, y)
            nb = {f: dist(x + dx, z + dz) for f, (dx, dz) in STEP.items()}
            higher = [f for f, v in nb.items() if v > d]
            lower = [f for f, v in nb.items() if v < d]
            if lower and higher:
                m.set(x, y, z, stairs(block, higher[0]))
            elif lower:
                m.set(x, y, z, slab(block))
            else:
                m.set(x, y, z, f"minecraft:{block}s")
    return top


def pediment(m, x0, x1, z, base_y, facing="south", fill=TRIM, relief=True):
    """Triangular pediment (tympanum) in the plane z between x0..x1 starting at base_y, with a relief band and a
    gold acroterion on top. Returns the apex height."""
    w = x1 - x0 + 1
    steps = w // 2
    for i in range(steps + (w % 2)):
        y = base_y + i
        for x in range(x0 + i, x1 - i + 1):
            m.set(x, y, z, fill)
    if relief and steps >= 3:
        mid = (x0 + x1) // 2
        for i, dx in enumerate(range(-steps + 2, steps - 1)):
            if abs(dx) <= steps - 2 - 0:
                m.set(mid + dx, base_y + 1, z, FRIEZE if (dx % 2 == 0) else fill)
        m.set(mid, base_y + 2, z, CAPITAL)
    apex = base_y + steps - (0 if w % 2 else 1)
    m.set((x0 + x1) // 2, apex + 1, z, GOLD)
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


def statue_plinth(m, x, y, z, top=GOLD):
    m.set(x, y, z, "minecraft:chiseled_stone_bricks")
    m.set(x, y + 1, z, "minecraft:polished_andesite")
    m.set(x, y + 2, z, top)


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
    """Shallow Roman tiled hip roof (rise 1 per 2 blocks, slabs), optional holes (open courts) it slopes into."""
    X0, Z0, X1, Z1 = x0 - overhang, z0 - overhang, x1 + overhang, z1 + overhang

    def dist(x, z):
        if any(h[0] <= x <= h[2] and h[1] <= z <= h[3] for h in holes):
            return -1
        dd = min(x - X0, X1 - x, z - Z0, Z1 - z)
        for h in holes:
            dd = min(dd, max(h[0] - x, x - h[2], h[1] - z, z - h[3]) - 1)
        return dd

    top = base_y
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            dd = dist(x, z)
            if dd < 0:
                continue
            y = base_y + dd // 2
            top = max(top, y)
            m.set(x, y, z, slab(block, "bottom" if dd % 2 == 0 else "top"))
            for yy in range(base_y, y):
                if dd >= 2:
                    m.set(x, yy, z, f"minecraft:{block}s")
    return top
