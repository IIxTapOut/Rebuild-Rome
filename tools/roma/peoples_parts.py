"""Shared building parts for the levelled houses of the later peoples (peoples_dacia/_illyria/_scythia.py).

Everything draws into a voxel.Model; coordinates as there (front = south = +z). Blocks of the pack's own mods are used
on purpose: daub and timber frames (Supplementaries), thatch, travertine, chalk and olive wood (Nature's Spirit).
"""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, AIR
import details as d
from peoples import door, bed, log, pot, barrel, chest, campfire, PANE, GRASS

MC, NS, SU = "minecraft:", "natures_spirit:", "supplementaries:"
OPP, STEP = d.OPP, d.STEP
CHANDELIER = SU + "candle_holder[candles=4,face=ceiling,facing=south,lit=true,waterlogged=false]"


def st(block, facing, half="bottom", shape="straight"):
    return f"{block}_stairs[facing={facing},half={half},shape={shape},waterlogged=false]"


def sl(block, typ="bottom"):
    return f"{block}_slab[type={typ},waterlogged=false]"


def tr(wood, facing, half="top", open_=False):
    return f"{wood}_trapdoor[facing={facing},half={half},open={'true' if open_ else 'false'},powered=false,waterlogged=false]"


def fence(wood):
    return f"{wood}_fence[east=false,north=false,south=false,waterlogged=false,west=false]"


def wall(block):
    return f"{block}_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"


def mix(options, x, y, z):
    """Deterministic scatter of materials (so walls look laid, not painted)."""
    h = (x * 73856093) ^ (y * 83492791) ^ (z * 19349663)
    return options[((h >> 7) ^ h) % len(options)]


def free(m, x, y, z):
    return m.get(x, y, z) == AIR


def put(m, x, y, z, s):
    """Only into empty cells."""
    if free(m, x, y, z):
        m.set(x, y, z, s)


def ground(m, x0, z0, x1, z1, options, y=0):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, y, z, mix(options, x, y, z))


def masonry(m, x0, z0, x1, z1, y0, y1, options, corner=None):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            for z in (z0, z1):
                m.set(x, y, z, corner if corner and x in (x0, x1) else mix(options, x, y, z))
        for z in range(z0 + 1, z1):
            for x in (x0, x1):
                m.set(x, y, z, mix(options, x, y, z))


def timber(m, x0, z0, x1, z1, y0, y1, post, fill, brace=None, every=4, beam=None):
    """Timber frame: posts every `every` blocks and at the corners, `fill` between, braces beside the corner posts."""
    def side(n0, n1, at, axis):
        for n in range(n0, n1 + 1):
            is_post = n in (n0, n1) or ((n - n0) % every == 0 and n1 - n > 1)
            for y in range(y0, y1 + 1):
                if is_post:
                    s = post
                elif brace and y == y0 and (n - 1 == n0 or n + 1 == n1):
                    s = f"{brace}[flipped={'true' if n - 1 == n0 else 'false'}]"
                else:
                    s = fill
                m.set(*((n, y, at) if axis == "x" else (at, y, n)), s)
    side(x0, x1, z0, "x"); side(x0, x1, z1, "x")
    side(z0, z1, x0, "z"); side(z0, z1, x1, "z")
    if beam:
        ring_beam(m, x0, z0, x1, z1, y1 + 1, beam)


def ring_beam(m, x0, z0, x1, z1, y, wood):
    for x in range(x0, x1 + 1):
        m.set(x, y, z0, f"{wood}[axis=x]"); m.set(x, y, z1, f"{wood}[axis=x]")
    for z in range(z0 + 1, z1):
        m.set(x0, y, z, f"{wood}[axis=z]"); m.set(x1, y, z, f"{wood}[axis=z]")


def roof(m, x0, z0, x1, z1, y, main, trim, axis="x", over=1, gable=None, ridge=None, under=None):
    """Gable roof with a darker verge; `gable(x,y,z)` or a state closes the gable ends, `under` = beam below the verge."""
    lo, hi = (z0 - over, z1 + over) if axis == "x" else (x0 - over, x1 + over)
    b0, b1 = (x0 - over, x1 + over) if axis == "x" else (z0 - over, z1 + over)
    steps = (hi - lo + 1) // 2
    up = ("south", "north") if axis == "x" else ("east", "west")
    g = gable if callable(gable) or gable is None else (lambda *_: gable)
    for i in range(steps):
        for b in range(b0, b1 + 1):
            blk = trim if b in (b0, b1) else main
            for a, f in ((lo + i, up[0]), (hi - i, up[1])):
                p = (b, y + i, a) if axis == "x" else (a, y + i, b)
                m.set(*p, st(blk, f))
                if under and b in (b0, b1) and i > 0:
                    q = (b, y + i - 1, a) if axis == "x" else (a, y + i - 1, b)
                    put(m, *q, st(blk, OPP[f], "top"))
        if g:
            for a in range(lo + i + 1, hi - i):
                for b in ((x0, x1) if axis == "x" else (z0, z1)):
                    p = (b, y + i, a) if axis == "x" else (a, y + i, b)
                    if (z0 <= a <= z1) if axis == "x" else (x0 <= a <= x1):
                        m.set(*p, g(*p))
    top = y + steps
    if (hi - lo + 1) % 2 == 1:
        for b in range(b0, b1 + 1):
            p = (b, top, lo + steps) if axis == "x" else (lo + steps, top, b)
            m.set(*p, ridge or sl(trim))
            below = (p[0], top - 1, p[2])
            if g and b in ((x0, x1) if axis == "x" else (z0, z1)):
                put(m, *below, g(*below))
    return top


def finial(m, x, z, wood):
    """Post on the ridge above (x, z); a half slab below becomes a full one so the post does not hover. Returns its y."""
    y = max(b[1] for b in m.blocks if b[0] == x and b[2] == z)
    s = m.get(x, y, z)
    if "_slab[type=bottom" in s:
        m.set(x, y, z, s.replace("type=bottom", "type=double"))
    m.set(x, y + 1, z, fence(wood))
    return y + 1


def hip(m, x0, z0, x1, z1, y, main, trim, over=1, cap=None, max_h=99):
    """Hipped roof; stops flat at max_h (platform)."""
    X0, Z0, X1, Z1 = x0 - over, z0 - over, x1 + over, z1 + over
    n = min(X1 - X0, Z1 - Z0) // 2
    for i in range(min(n + 1, max_h)):
        a0, c0, a1, c1 = X0 + i, Z0 + i, X1 - i, Z1 - i
        if a0 > a1 or c0 > c1:
            break
        if a0 == a1 and c0 == c1:
            m.set(a0, y + i, c0, sl(trim)); break
        if a0 == a1 or c0 == c1:
            for x in range(a0, a1 + 1):
                for z in range(c0, c1 + 1):
                    m.set(x, y + i, z, sl(trim))
            break
        for x in range(a0 + 1, a1):
            m.set(x, y + i, c0, st(main, "south")); m.set(x, y + i, c1, st(main, "north"))
        for z in range(c0 + 1, c1):
            m.set(a0, y + i, z, st(main, "east")); m.set(a1, y + i, z, st(main, "west"))
        m.set(a0, y + i, c0, st(trim, "south", shape="outer_left")); m.set(a1, y + i, c0, st(trim, "south", shape="outer_right"))
        m.set(a0, y + i, c1, st(trim, "north", shape="outer_right")); m.set(a1, y + i, c1, st(trim, "north", shape="outer_left"))
    return y + min(n, max_h)


def window(m, x, y, z, facing, wood, box=None, h=1):
    """Pane with shutters, optional flower box below."""
    dx, dz = STEP[facing]
    sx, sz = (1, 0) if facing in ("north", "south") else (0, 1)
    for q in range(h):
        m.set(x, y + q, z, PANE)
        for s in (-1, 1):
            put(m, x + dx + s * sx, y + q, z + dz + s * sz, tr(wood, facing, "top", True))
    if box:
        put(m, x + dx, y - 1, z + dz, f"{SU}flower_box[facing={facing},face=wall]" if box is True else box)


def steps_up(m, x, z, facing, y0, n, block, width=1, solid=None):
    """Flight of n steps climbing towards `facing`; returns the landing cell {x, y, z} after the last step."""
    dx, dz = STEP[facing]
    sx, sz = (1, 0) if facing in ("north", "south") else (0, 1)
    for i in range(n):
        for w in range(width):
            px, pz = x + dx * i + sx * w, z + dz * i + sz * w
            m.set(px, y0 + i, pz, st(block, facing))
            if solid:
                for q in range(1, y0 + i):
                    m.set(px, q, pz, solid)
    return x + dx * n, y0 + n, z + dz * n


def rail(m, cells, y, wood):
    for x, z in cells:
        m.set(x, y, z, fence(wood))


def yard_fence(m, x0, z0, x1, z1, wood, gap=(), post=None, y=1):
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            if (x, z) not in gap:
                put(m, x, y, z, fence(wood))
    for z in range(z0 + 1, z1):
        for x in (x0, x1):
            if (x, z) not in gap:
                put(m, x, y, z, fence(wood))
    if post:
        for x in (x0, x1):
            for z in (z0, z1):
                m.set(x, y, z, post)


def yard_wall(m, x0, z0, x1, z1, options, cap, gap=(), h=1):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and (x, z) not in gap and free(m, x, 1, z):
                for y in range(1, h + 1):
                    m.set(x, y, z, mix(options, x, y, z))
                m.set(x, h + 1, z, cap)


def garden(m, x0, z0, x1, z1, crops=("wheat[age=6]", "carrots[age=6]", "beetroots[age=3]"), edge=None):
    """Vegetable beds with a water channel in the middle."""
    mid = (x0 + x1) // 2
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x == mid and x1 - x0 > 2:
                m.set(x, 0, z, MC + "water[level=0]" if z not in (z0, z1) else MC + "spruce_planks")
            else:
                m.set(x, 0, z, MC + "farmland[moisture=7]")
                m.set(x, 1, z, MC + crops[(abs(x - mid) + (x > mid)) % len(crops)])


def well(m, x, z, stone, wood, roof_block):
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(x + dx, 0, z + dz, stone)
            if dx or dz:
                m.set(x + dx, 1, z + dz, stone if (dx == 0 or dz == 0) else wall(MC + "andesite" if "andesite" in stone else MC + "cobblestone"))
    m.set(x, 0, z, MC + "water[level=0]"); m.set(x, 1, z, None)
    for s in (-1, 1):
        for y in (2, 3):
            m.set(x + s, y, z, fence(wood))
        m.set(x + s, 4, z, sl(roof_block)); m.set(x, 4, z, f"{wood}_planks")
    put(m, x, 3, z, f"{MC}chain[axis=y,waterlogged=false]"); put(m, x, 2, z, f"{MC}cauldron")


def pergola(m, x0, z0, x1, z1, wood, y=3, vine="oak_leaves[distance=1,persistent=true,waterlogged=false]"):
    for x in (x0, x1):
        for z in range(z0, z1 + 1, max(1, z1 - z0)):
            for q in range(1, y):
                m.set(x, q, z, fence(wood))
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x - x0) % 2 == 0 or z in (z0, z1):
                m.set(x, y, z, tr(wood, "north", "bottom"))
            if mix([0, 1, 1], x, y, z):
                m.set(x, y + 1, z, MC + vine)


def table(m, x, z, y=1, wood=MC + "spruce", chairs=("west", "east")):
    m.set(x, y, z, fence(wood)); m.set(x, y + 1, z, f"{wood}_pressure_plate[powered=false]")
    for f in chairs:
        dx, dz = STEP[f]
        put(m, x + dx, y, z + dz, st(wood, f))


def shelf(m, x, y, z, facing):
    put(m, x, y, z, f"{SU}item_shelf[facing={facing}]")


def sconce(m, x, y, z, facing):
    put(m, x, y, z, f"{SU}sconce_wall[facing={facing},lit=true]")


def banner(m, x, y, z, colour, facing):
    put(m, x, y, z, f"{MC}{colour}_wall_banner[facing={facing}]")


def hearth(m, x, z, stone, y=1):
    m.set(x, y - 1, z, stone); m.set(x, y, z, campfire())


def write(pieces, base):
    """Saves {rel: fn} – fn returns (model, offset)."""
    from gen_roma import trim
    out = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome", base))
    os.makedirs(out, exist_ok=True)
    for rel, fn in pieces.items():
        m, off = fn()
        import yards
        scenes = yards.dress(m, off, base, rel)
        trim(m)
        m.save(os.path.join(out, rel + ".blueprint"), rel + ".blueprint", off)
        print("wrote", base + "/" + rel, f"{m.sx}x{m.sy}x{m.sz}", *(scenes or ()))
