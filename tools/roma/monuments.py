"""Roman monuments for the Roma pack: triumphal arch (more to come: aqueduct, bridge, ...).

Front = south (+z), the road runs along z through the main arch.
"""
from voxel import Model, stairs, slab
import details as d

MARBLE = "minecraft:quartz_bricks"
SMOOTH = "minecraft:smooth_quartz"
CHISEL = "minecraft:chiseled_quartz_block"
PILLAR = "minecraft:quartz_pillar[axis=y]"
PORPHYRY = "minecraft:polished_granite"
BASE = "minecraft:polished_diorite"
GOLD = "minecraft:gold_block"
TILE = "supplementaries:stone_tile"
AIR = "minecraft:air"

# 3x5 pixel font for the dedication (only the letters we need)
FONT = {
    "S": ["###", "#..", "###", "..#", "###"],
    "P": ["###", "#.#", "###", "#..", "#.."],
    "Q": ["###", "#.#", "#.#", "###", "..#"],
    "R": ["##.", "#.#", "##.", "#.#", "#.#"],
}


def arch_open(width, spring):
    """Cells (dx, y) open in a round arch of the given width whose semicircle starts at y = spring."""
    r = width / 2
    c = (width - 1) / 2
    cells = set()
    for dx in range(width):
        for y in range(0, spring + width):
            if y <= spring or (dx - c) ** 2 + (y - spring) ** 2 <= r * r:
                cells.add((dx, y))
    return cells


def cut_arch(m, x0, width, spring, z0, z1, ring=SMOOTH, key=CHISEL, stair="quartz", base=0, coffer=CHISEL):
    """Cut an arched passage through z0..z1 (x0..x0+width-1, floor y=1): stair-rounded intrados, voussoirs and a
    keystone on both faces, coffers in the vault."""
    open_ = arch_open(width, spring)
    top = max(y for _, y in open_)
    mid = (width - 1) / 2
    for (dx, y) in open_:
        for z in range(z0, z1 + 1):
            m.set(x0 + dx, base + y + 1, z, AIR)
    for dx in range(width):
        ct = max(y for (ddx, y) in open_ if ddx == dx)       # highest open cell of this column
        for z in range(z0, z1 + 1):
            if dx < mid and (dx + 1, ct + 1) in open_:
                st = stairs(stair, "west", "top")
            elif dx > mid and (dx - 1, ct + 1) in open_:
                st = stairs(stair, "east", "top")
            else:
                st = ring if z in (z0, z1) else None
            if st:
                m.set(x0 + dx, base + ct + 2, z, st)
    for z in (z0, z1):
        m.set(x0 + width // 2, base + top + 2, z, key)
    if coffer:
        for z in range(z0 + 1, z1, 2):
            m.set(x0 + width // 2, base + top + 2, z, coffer)


def arcus():
    """Triumphal arch after the Arch of Constantine: three arches, eight free columns on pedestals, porphyry
    roundels, entablature with ressauts, attic with gilded SPQR and a gilded quadriga on top."""
    W, D = 25, 7
    sx, sz = W, D + 4
    m = Model(sx, 34, sz)
    b0, b1 = 2, 2 + D - 1                    # body z range
    ENT = 13                                 # architrave level
    ATT0, ATT1 = 16, 22                      # attic
    # ground: road through the central arch, paving elsewhere
    for x in range(sx):
        for z in range(sz):
            m.set(x, 0, z, TILE if 9 <= x <= 15 else "minecraft:smooth_stone")
    # body
    for x in range(W):
        for z in range(b0, b1 + 1):
            for y in range(1, ENT + 2):
                m.set(x, y, z, MARBLE)
            m.set(x, 1, z, BASE)
            m.set(x, 2, z, SMOOTH)
    # base moulding outside the body (stairs)
    for x in range(W):
        m.set(x, 1, b0 - 1, stairs("smooth_quartz", "south")); m.set(x, 1, b1 + 1, stairs("smooth_quartz", "north"))
    # arches
    cut_arch(m, 9, 7, 7, b0, b1)                   # main arch 7 wide, clear to y=8 + vault
    cut_arch(m, 3, 3, 4, b0, b1)                   # side arches
    cut_arch(m, 19, 3, 4, b0, b1)
    # lateral passages linking the arches (as on the real arch), small and low
    for x in range(6, 9):
        for y in range(1, 4):
            m.set(x, y, (b0 + b1) // 2, AIR)
    for x in range(16, 19):
        for y in range(1, 4):
            m.set(x, y, (b0 + b1) // 2, AIR)
    for (zf, out, dz) in ((b0, "north", -1), (b1, "south", 1)):
        zc = zf + dz                                # column line
        # columns on pedestals in front of the four piers
        for cx in (1, 7, 17, 23):
            m.set(cx, 1, zc, BASE); m.set(cx, 2, zc, CHISEL); m.set(cx, 3, zc, SMOOTH)
            for y in range(4, 12):
                m.set(cx, y, zc, PILLAR)
            m.set(cx, 12, zc, CHISEL)
            # ressaut of the entablature over the column
            m.set(cx, ENT, zc, SMOOTH); m.set(cx, ENT + 1, zc, MARBLE)
            m.set(cx, ENT + 2, zc + dz, stairs("quartz", OPP(out), "top"))
            for sxx in (cx - 1, cx + 1):
                m.set(sxx, ENT + 2, zc + dz, stairs("quartz", OPP(out), "top"))
                m.set(sxx, ENT, zc, stairs("smooth_quartz", OPP(out), "top"))
            # captive statue on the attic above each column
            m.set(cx, ATT0, zc, SMOOTH)
            m.set(cx, ATT0 + 1, zc, BASE)
            m.set(cx, ATT0 + 2, zc, f"supplementaries:statue[facing={out}]")
            # pilaster behind the column
            for y in range(3, 12):
                m.set(cx, y, zf, SMOOTH)
        # entablature: architrave, frieze, cornice over the whole face
        for x in range(W):
            m.set(x, ENT, zf, SMOOTH)
            m.set(x, ENT + 1, zf, CHISEL if x % 3 == 1 else MARBLE)
            m.set(x, ENT + 2, zf, SMOOTH)
            if m.get(x, ENT + 2, zc) == AIR:
                m.set(x, ENT + 2, zc, stairs("quartz", OPP(out), "top"))
        # porphyry roundels above the side arches, victories in the spandrels of the main arch
        for rx in (4, 20):
            for dx in (-1, 0, 1):
                for y in (9, 10, 11):
                    m.set(rx + dx, y, zf, PORPHYRY)
            m.set(rx, 10, zf, CHISEL)
        for vx in (8, 16):
            m.set(vx, 10, zf, CHISEL); m.set(vx, 11, zf, CHISEL)
        # relief band over the side arches
        for x in list(range(2, 7)) + list(range(18, 23)):
            m.set(x, 12, zf, "minecraft:chiseled_stone_bricks" if x % 2 else MARBLE)
    # attic
    for x in range(W):
        for z in range(b0, b1 + 1):
            for y in range(ATT0, ATT1 + 1):
                m.set(x, y, z, MARBLE)
        for z in (b0, b1):
            m.set(x, ATT0, z, SMOOTH)
            m.set(x, ATT1, z, SMOOTH)
    for x in range(W):
        m.set(x, ATT1 + 1, b0 - 1, stairs("quartz", "south", "top")); m.set(x, ATT1 + 1, b1 + 1, stairs("quartz", "north", "top"))
        for z in range(b0, b1 + 1):
            m.set(x, ATT1 + 1, z, SMOOTH)
    # dedication: gilded SPQR on a framed panel (both faces)
    text = "SPQR"
    tw = len(text) * 4 - 1
    tx0 = (W - tw) // 2
    for zf in (b0, b1):
        for x in range(tx0 - 2, tx0 + tw + 2):
            for y in range(ATT0 + 1, ATT1):
                m.set(x, y, zf, PORPHYRY if x in (tx0 - 2, tx0 + tw + 1) else SMOOTH)
        for i, ch in enumerate(text):
            for row, line in enumerate(FONT[ch]):
                for col, px in enumerate(line):
                    if px == "#":
                        xx = tx0 + i * 4 + col
                        if zf == b0:                      # mirror on the back face so it reads correctly
                            xx = W - 1 - xx
                        m.set(xx, ATT1 - 1 - row, zf, GOLD)
    # gilded quadriga on a plinth
    cx, cz = W // 2, (b0 + b1) // 2
    py = ATT1 + 2
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 2, cz + 3):
            m.set(x, py, z, SMOOTH)
    for x in range(cx - 3, cx + 4):
        m.set(x, py, cz - 3, stairs("smooth_quartz", "north")); m.set(x, py, cz + 3, stairs("smooth_quartz", "south"))
    # gilded bronze quadriga: four horses walking south, chariot with the triumphator behind
    BR = "minecraft:waxed_cut_copper"
    for x in (cx - 3, cx - 1, cx + 1, cx + 3):
        m.set(x, py + 1, cz, "minecraft:lightning_rod[facing=up,powered=false,waterlogged=false]")
        m.set(x, py + 1, cz + 2, "minecraft:lightning_rod[facing=up,powered=false,waterlogged=false]")
        for z in (cz, cz + 1, cz + 2):
            m.set(x, py + 2, z, BR)
        m.set(x, py + 3, cz + 2, BR)
        m.set(x, py + 3, cz + 3, "minecraft:waxed_cut_copper_stairs[facing=north,half=top,shape=straight,waterlogged=false]")
        m.set(x, py + 2, cz - 1, "minecraft:waxed_cut_copper_slab[type=top,waterlogged=false]")
    for x in (cx - 1, cx, cx + 1):
        m.set(x, py + 1, cz - 2, "minecraft:waxed_cut_copper_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]")
    m.set(cx - 2, py + 1, cz - 2, "minecraft:waxed_copper_bulb[lit=false,powered=false]")
    m.set(cx + 2, py + 1, cz - 2, "minecraft:waxed_copper_bulb[lit=false,powered=false]")
    m.set(cx, py + 2, cz - 2, "supplementaries:statue[facing=south]")
    for x in (1, W - 2):
        m.set(x, py, cz, SMOOTH); m.set(x, py + 1, cz, "supplementaries:urn")
    # lamps on the ground at the main arch
    for x in (8, 16):
        for z in (0, sz - 1):
            d.brazier(m, x, 1, z)
    return m, (W // 2, 1, sz - 1)


def OPP(f):
    return d.OPP[f]


# ------------------------------------------------------------------ aqueduct
import walls as _w

WATER = "minecraft:water[level=0]"
BRICK = "minecraft:bricks"


def _channel(m, sx, y, z0, z1):
    """Covered water channel (specus) on top: side walls, cover slabs, a vent shaft every 4 blocks. No water in the
    segments, so a single piece never spills."""
    zc = (z0 + z1) // 2
    for x in range(sx):
        for z in range(z0, z1 + 1):
            m.set(x, y - 1, z, "minecraft:smooth_stone")
            m.set(x, y, z, AIR if z == zc else _w.CUT)
            m.set(x, y + 1, z, slab("smooth_stone"))
        if x % 4 == 2:
            m.set(x, y + 1, zc, "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")


def _aq_body(m, sx, y0, y1, z0, z1):
    for x in range(sx):
        for z in range(z0, z1 + 1):
            for y in range(y0, y1 + 1):
                m.set(x, y, z, _w.plinth(x, y, z) if y <= 2 else _w.ashlar(x, y, z))


def _cornice(m, sx, y, z0, z1, block="sandstone", only=None):
    for x in range(sx):
        if only and not only(x):
            continue
        m.set(x, y, z0 - 1, stairs(block, "south", "top")); m.set(x, y, z1 + 1, stairs(block, "north", "top"))


def aquaeductus(tall=False):
    """Tileable aqueduct segment (8 long, piers 2 + arch 6). tall=True: two tiers after the Pont du Gard (lower arch
    6 wide, two small arches above). The channel carries real water; segments placed in a row join up."""
    sx = 8
    z0, z1 = 1, 3
    top = 20 if tall else 9
    m = Model(sx, top + 5, z1 + 2)
    for x in range(sx):
        for z in range(z0 - 1, z1 + 2):
            m.set(x, 0, z, "minecraft:stone_bricks")
    _aq_body(m, sx, 1, top, z0, z1)
    # pier footing step
    for x in (0, 1):
        m.set(x, 1, z0 - 1, stairs("stone_brick", "south")); m.set(x, 1, z1 + 1, stairs("stone_brick", "north"))
    lower_spring = 8 if tall else 4
    cut_arch(m, 2, 6, lower_spring, z0, z1, ring=BRICK, key=_w.KEY, stair="sandstone", coffer=None)
    # imposts on the piers at the springing line
    _cornice(m, sx, lower_spring + 1, z0, z1, only=lambda x: x in (0, 1))
    if tall:
        band = 13
        _cornice(m, sx, band, z0, z1)
        for x in range(sx):
            for z in (z0, z1):
                m.set(x, band, z, _w.CUT)
        for ax in (1, 5):
            cut_arch(m, ax, 3, 1, z0, z1, ring=BRICK, key=_w.KEY, stair="sandstone", base=band, coffer=None)
    _cornice(m, sx, top, z0, z1)
    _channel(m, sx, top + 1, z0, z1)
    return m, (sx // 2, 1, (z0 + z1) // 2)


def castellum():
    """Water castle at the end of the aqueduct: square tower with an open cistern on top at channel height (low
    aqueduct), pediment front, a public fountain with a bronze spout in front."""
    W, D = 9, 9
    sx, sz = W + 2, D + 7
    m = Model(sx, 20, sz)
    x0, z0, x1, z1 = 1, 1, W, D
    H = 9                                        # cistern water at y=10 like the low aqueduct's channel
    for x in range(sx):
        for z in range(sz):
            m.set(x, 0, z, TILE if z > z1 else "minecraft:stone_bricks")
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(1, H + 1):
                edge = x in (x0, x1) or z in (z0, z1)
                m.set(x, y, z, (_w.plinth(x, y, z) if y <= 2 else _w.ashlar(x, y, z)) if edge else AIR)
    d.plinth_step(m, x0, z0, x1, z1, 1)
    # pilasters + entablature
    for x in (x0, x0 + 4, x1):
        for y in range(3, H - 1):
            m.set(x, y, z1, SMOOTH)
        m.set(x, H - 1, z1, CHISEL)
    for x in range(x0, x1 + 1):
        m.set(x, H, z1, SMOOTH)
    d.cornice(m, x0, z0, x1, z1, H, block="sandstone")
    # cistern on top: rim, still water, channel inlet from the west (aqueduct arrives along x)
    cx = (x0 + x1) // 2
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            rim = x in (x0, x1) or z in (z0, z1)
            m.set(x, H + 1, z, _w.CUT if rim else WATER)
            m.set(x, H, z, m.get(x, H, z) if rim else "minecraft:smooth_stone")
    czm = (z0 + z1) // 2
    for x in (x0, x1):
        for z in (z0, z1):
            m.set(x, H + 2, z, d.wall_post("sandstone")); m.set(x, H + 3, z, d.lantern(False))
    # pediment over the front door, door, inner floor
    m.set(cx, 1, z1, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false,powered=false]")
    m.set(cx, 2, z1, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false,powered=false]")
    m.set(cx, 3, z1, _w.KEY)
    m.set(cx - 1, 4, z1 + 1, stairs("quartz", "east")); m.set(cx, 4, z1 + 1, SMOOTH); m.set(cx + 1, 4, z1 + 1, stairs("quartz", "west"))
    m.set(cx, 5, z1 + 1, slab("smooth_quartz"))
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            m.set(x, 0, z, TILE)
    m.set(cx, H - 1, (z0 + z1) // 2, d.lantern(True))
    for (x, z) in ((x0 + 1, z0 + 1), (x1 - 1, z0 + 1)):
        m.set(x, 1, z, "minecraft:barrel[facing=up,open=false]")
    # public fountain in front: basin, column with bronze spout, water pouring is still water in a raised bowl
    fz = z1 + 4
    for x in range(cx - 2, cx + 3):
        for z in range(fz - 2, fz + 3):
            rim = abs(x - cx) == 2 or abs(z - fz) == 2
            m.set(x, 0, z, "minecraft:stone_bricks")
            m.set(x, 1, z, slab("smooth_quartz") if rim else WATER)
    m.set(cx, 1, fz, BASE); m.set(cx, 2, fz, PILLAR); m.set(cx, 3, fz, CHISEL)
    m.set(cx, 4, fz, slab("smooth_quartz"))
    for f, (dx, dz) in d.STEP.items():
        m.set(cx + dx, 3, fz + dz, f"minecraft:waxed_cut_copper_stairs[facing={d.OPP[f]},half=top,shape=straight,waterlogged=false]")
    for x in (cx - 3, cx + 3):
        d.brazier(m, x, 1, fz)
    # the aqueduct joins here: one slice of channel west of the cistern
    for zz in range(czm - 1, czm + 2):
        m.set(0, H, zz, "minecraft:smooth_stone")
        m.set(0, H + 1, zz, AIR if zz == czm else _w.CUT)
        m.set(0, H + 2, zz, slab("smooth_stone"))
    return m, (0, 1, czm)


def aqueduct_preview():
    """Dev-only composite: five low aqueduct segments running into the water castle."""
    row = [aquaeductus(False) for _ in range(5)]
    cas, coff = castellum()
    seg_len = sum(p[0].sx for p in row)
    zc = coff[2]
    m = Model(seg_len + cas.sx, 20, cas.sz)
    x = 0
    for pm, off in row:
        dz = zc - off[2]
        for (bx, by, bz), st in pm.blocks.items():
            m.set(x + bx, by, bz + dz, st)
        x += pm.sx
    for (bx, by, bz), st in cas.blocks.items():
        m.set(x + bx, by, bz, st)
    return m, (m.sx // 2, 1, zc)


# ------------------------------------------------------------------ bridge
TUFF = ["minecraft:tuff_bricks", "minecraft:tuff_bricks", "minecraft:polished_tuff"]
ROAD = "minecraft:smooth_basalt"
TRAV = "minecraft:smooth_sandstone"
G = 3                       # bridge blueprints reach 3 layers below the ground (piers stand in the river bed)
DECK = 10                   # road layer (people walk on y = 11)


def _tuff(x, y, z):
    return TUFF[_w.hsh(x, y, z, 7) % len(TUFF)]


def _deck(m, x, z0, z1, y=DECK, lamp=False):
    """Road (basalt with stone-tile curbs), parapets with travertine cap, lamp post optionally."""
    for z in range(z0, z1 + 1):
        if z in (z0, z1):
            m.set(x, y, z, _tuff(x, y, z))
            m.set(x, y + 1, z, _tuff(x, y + 1, z))
            m.set(x, y + 2, z, slab("smooth_sandstone"))
        elif z in (z0 + 1, z1 - 1):
            m.set(x, y, z, TILE)
        else:
            m.set(x, y, z, ROAD)
    if lamp:
        for z in (z0, z1):
            m.set(x, y + 2, z, d.wall_post("tuff_brick")); m.set(x, y + 3, z, d.lantern(False))


def pons():
    """Tileable bridge span (10 long: pier 3 + arch 7) after the Pons Fabricius: travertine arch rings, tuff
    masonry, cutwaters on both sides, flood opening through each pier, basalt road with curbs and parapets."""
    sx = 10
    z0, z1 = 2, 8                                   # body / deck z range (road 5 wide incl. curbs)
    sz = z1 + 3
    m = Model(sx, DECK + 5, sz)
    for x in range(sx):
        for z in range(z0, z1 + 1):
            for y in range(0, DECK):
                m.set(x, y, z, _tuff(x, y, z))
    cut_arch(m, 3, 7, 5, z0, z1, ring=TRAV, key=_w.KEY, stair="sandstone", base=-1, coffer=None)
    # flood opening through the pier (x 0..2), small arch
    for z in range(z0, z1 + 1):
        m.set(1, G + 3, z, AIR); m.set(1, G + 4, z, AIR)
    for z in (z0, z1):
        m.set(0, G + 5, z, TRAV); m.set(1, G + 5, z, _w.KEY); m.set(2, G + 5, z, TRAV)
        m.set(0, G + 3, z, TRAV); m.set(2, G + 3, z, TRAV); m.set(0, G + 4, z, TRAV); m.set(2, G + 4, z, TRAV)
    # cutwaters: pointed pier noses up- and downstream, capped with stairs at the high-water line
    for (zn, f, dz) in ((z0 - 1, "north", -1), (z1 + 1, "south", 1)):
        for y in range(0, G + 2):
            m.set(0, y, zn, _tuff(0, y, zn)); m.set(1, y, zn, _tuff(1, y, zn)); m.set(2, y, zn, _tuff(2, y, zn))
            m.set(1, y, zn + dz, _tuff(1, y, zn + dz))
        m.set(0, G + 2, zn, stairs("tuff_brick", "east")); m.set(2, G + 2, zn, stairs("tuff_brick", "west"))
        m.set(1, G + 2, zn, stairs("tuff_brick", d.OPP[f]))
        m.set(1, G + 2, zn + dz, stairs("tuff_brick", d.OPP[f]))
    # string course under the parapet
    for x in range(sx):
        m.set(x, DECK - 1, z0 - 1, stairs("sandstone", "south", "top")); m.set(x, DECK - 1, z1 + 1, stairs("sandstone", "north", "top"))
        _deck(m, x, z0, z1, lamp=(x == 1))
    return m, (sx // 2, G + 1, (z0 + z1) // 2)


def pons_caput():
    """Bridge head: the road ramps up in half blocks from the bank (x=0, ground) to the deck (east end, joins a span);
    parapets follow the slope, wing walls and two pillars with lamps at the foot."""
    lo = 2 * (G + 1) + 1                              # road height (half blocks) at x = 0
    hi = 2 * (DECK + 1)                               # deck surface
    L = hi - lo + 1
    z0, z1 = 2, 8
    sz = z1 + 3
    m = Model(L, DECK + 6, sz)

    def column(x, z, h2, road=None, cap=None):
        top, half = divmod(h2, 2)
        for y in range(0, top):
            m.set(x, y, z, _tuff(x, y, z))
        if road and top > 0:
            m.set(x, top - 1, z, road)
        if half:
            m.set(x, top, z, cap)

    for x in range(L):
        h2 = lo + x
        for z in range(z0, z1 + 1):
            if z in (z0, z1):
                column(x, z, h2 + 3, cap=slab("smooth_sandstone"))
                top = (h2 + 3) // 2
                if (h2 + 3) % 2 == 0:
                    m.set(x, top - 1, z, TRAV)
            elif z in (z0 + 1, z1 - 1):
                column(x, z, h2, road=TILE, cap="supplementaries:stone_tile_slab[type=bottom,waterlogged=false]")
            else:
                column(x, z, h2, road=ROAD, cap="minecraft:smooth_stone_slab[type=bottom,waterlogged=false]")
    for (zz, dz) in ((z0, -1), (z1, 1)):
        for k in range(1, 3):
            m.set(0, G + 1, zz + dz * k, _tuff(0, G + 1, zz + dz * k))
            m.set(0, G + 2, zz + dz * k, slab("smooth_sandstone"))
        for y in range(G + 1, G + 4):
            m.set(0, y, zz, "minecraft:chiseled_tuff_bricks")
        m.set(0, G + 4, zz, TRAV); m.set(0, G + 5, zz, d.lantern(False))
    for x in range(L):
        for z in range(z0 - 2, z1 + 3):
            if m.get(x, G, z) == AIR:
                m.set(x, G, z, "minecraft:stone_bricks")
    return m, (0, G + 1, (z0 + z1) // 2)


def _rot180(m):
    r = Model(m.sx, m.sy, m.sz)
    sw = {"north": "south", "south": "north", "east": "west", "west": "east"}
    for (x, y, z), st in m.blocks.items():
        for k, v in sw.items():
            if f"facing={k}" in st:
                st = st.replace(f"facing={k}", f"facing={v}")
                break
        r.set(m.sx - 1 - x, y, m.sz - 1 - z, st)
    return r


def bridge_preview():
    """Dev-only: bridge head, three spans, bridge head (turned) over a river in a trench."""
    head, hoff = pons_caput()
    span, soff = pons()
    parts = [head] + [span] * 3 + [_rot180(head)]
    total = sum(p.sx for p in parts)
    sz = 22
    zc = 11
    m = Model(total, DECK + 8, sz)
    dz = zc - soff[2]
    x = 0
    for p in parts:
        for (bx, by, bz), st in p.blocks.items():
            m.set(x + bx, by, bz + dz, st)
        x += p.sx
    # river under the middle spans
    for xx in range(head.sx, head.sx + 3 * span.sx):
        for z in range(sz):
            for y in range(0, G + 1):
                if m.get(xx, y, z) == AIR:
                    m.set(xx, y, z, "minecraft:water[level=0]" if y <= G - 1 else AIR)
    return m, (total // 2, G + 1, zc)


PIECES = {
    "monuments/arcus": arcus,
    "aqueduct/aquaeductus": lambda: aquaeductus(False),
    "aqueduct/aquaeductus_altus": lambda: aquaeductus(True),
    "aqueduct/castellum": castellum,
    "bridge/pons": pons,
    "bridge/pons_caput": pons_caput,
}
