"""Roman monuments for the Roma pack: triumphal arch (more to come: aqueduct, bridge, ...).

Front = south (+z), the road runs along z through the main arch.
"""
from voxel import Model, stairs, slab
import details as d
import ornament as o

MARBLE = "minecraft:quartz_bricks"
SMOOTH = "minecraft:smooth_quartz"
CHISEL = "minecraft:chiseled_quartz_block"
PILLAR = "minecraft:quartz_pillar[axis=y]"
PORPHYRY = "minecraft:polished_granite"
BASE = "minecraft:polished_diorite"
GOLD = "rebuildrome:gilded_stone"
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
            o.shaft(m, cx, zc, 4, 12, PORPHYRY, GOLD)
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
    BR = GOLD
    for x in (cx - 3, cx - 1, cx + 1, cx + 3):
        m.set(x, py + 1, cz, "minecraft:lightning_rod[facing=up,powered=false,waterlogged=false]")
        m.set(x, py + 1, cz + 2, "minecraft:lightning_rod[facing=up,powered=false,waterlogged=false]")
        for z in (cz, cz + 1, cz + 2):
            m.set(x, py + 2, z, BR)
        m.set(x, py + 3, cz + 2, BR)
        m.set(x, py + 3, cz + 3, o.post("south", "plain", GOLD))
        m.set(x, py + 2, cz - 1, o.post("south", "pinched", GOLD))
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


# ------------------------------------------------------------------ theatre
def pilaster_corners(m, y0, y1, keep=(SMOOTH,)):
    """Diagonal (stair-stepped) facades: every convex corner column becomes a marble pilaster with a small window
    above the ground storey, so the steps read as a rhythm of pilasters instead of a zigzag."""
    cells = {(x, z) for (x, y, z), st in m.blocks.items() if y == y0 and st == TRAV}
    for (x, z) in cells:
        out = [(dx, dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) if m.get(x + dx, y0, z + dz) == AIR]
        if len(out) != 2 or out[0][0] == -out[1][0] and out[0][1] == -out[1][1]:
            continue
        for y in range(y0, y1 + 1):
            if m.get(x, y, z) == TRAV:
                m.set(x, y, z, MARBLE)


import math as _m


def theatrum():
    """Roman theatre after the Theatre of Marcellus / Orange: semicircular cavea (marble lower rows, stone upper
    rows, walkway, radial stairways), orchestra in coloured marble, stage with niches, two-storey scaenae frons with
    columns, royal and guest doors and statues, side wings, outer arcade facade with velarium masts."""
    R, r0 = 20, 5
    OUT = R + 2
    W = 2 * OUT + 3
    zc = 12
    D = zc + OUT + 2
    cx = W // 2
    m = Model(W, 26, D)

    def h(r):
        return int((r - (r0 + 1)) * 0.7) + 1

    HT = h(R) + 3
    for x in range(W):
        for z in range(D):
            m.set(x, 0, z, "minecraft:stone_bricks")
    for x in range(W):
        for z in range(zc, D):
            dx, dz = x - cx, z - zc
            r = _m.hypot(dx, dz)
            ang = _m.degrees(_m.atan2(dz, dx))                  # 0..180 over the cavea
            if r <= r0 + 0.5:
                m.set(x, 0, z, PORPHYRY if (x + z) % 2 else BASE)
                continue
            if r <= R + 0.5:
                hh = h(r)
                for y in range(1, hh):
                    m.set(x, y, z, "minecraft:stone_bricks")
                facing = ("south" if dz >= 0 else "north") if abs(dz) >= abs(dx) else ("east" if dx > 0 else "west")
                aisle = any(abs(ang - a0) < 3.2 for a0 in (30, 60, 90, 120, 150))
                walk = 12.5 <= r <= 13.6
                lower = r < 12.5
                if walk:
                    m.set(x, hh, z, "minecraft:smooth_stone")
                elif aisle:
                    m.set(x, hh, z, stairs("polished_andesite", facing))
                else:
                    m.set(x, hh, z, stairs("smooth_quartz" if lower else "stone_brick", facing))
                continue
            ro = max(abs(dx), abs(dz), (abs(dx) + abs(dz)) * 0.7071)   # octagon norm
            if ro <= OUT + 0.5:
                outer = ro > OUT - 0.5
                for y in range(1, HT + 1):
                    m.set(x, y, z, SMOOTH if (outer and y in (5, 10, HT)) else TRAV if outer or ro > OUT - 1.5 else "minecraft:stone_bricks")
                if not outer and ro <= OUT - 1.5:
                    m.set(x, h(R), z, "minecraft:smooth_stone")
                    for y in range(h(R) + 1, HT + 1):
                        m.set(x, y, z, AIR)
                if outer:
                    m.set(x, HT + 1, z, slab("smooth_sandstone"))
    # arcades on the three straight faces (south, east, west): two storeys of round arches
    a_half = int(OUT * 0.41)
    for i, ax in enumerate(range(cx - a_half + 1, cx + a_half - 1, 5)):
        cut_arch(m, ax, 3, 2, zc + OUT - 1, zc + OUT, ring=SMOOTH, key=_w.KEY, stair="sandstone", coffer=None)
        cut_arch(m, ax, 3, 1, zc + OUT - 1, zc + OUT, ring=SMOOTH, key=_w.KEY, stair="sandstone", base=5, coffer=None)
        if i % 2 == 0:
            for y in range(HT + 1, HT + 4):
                m.set(ax + 1, y, zc + OUT, d.fence("spruce"))
            m.set(ax + 1, HT + 4, zc + OUT, d.lantern(False))
    for sgn in (-1, 1):
        fx = cx + sgn * OUT
        for az in range(zc + 1, zc + a_half - 1, 5):
            for z in range(az, az + 3):
                for xx in (fx, fx - sgn):
                    for y in (1, 2, 3):
                        m.set(xx, y, z, AIR)
                    for y in (7, 8):
                        m.set(xx, y, z, AIR)
            for xx in (fx, fx - sgn):
                m.set(xx, 4, az, stairs("sandstone", "north", "top")); m.set(xx, 4, az + 2, stairs("sandstone", "south", "top"))
                m.set(xx, 9, az + 1, _w.KEY)
                m.set(xx, 4, az + 1, AIR)
            m.set(fx, 5, az + 1, _w.KEY)
    pilaster_corners(m, 1, HT - 1)
    # velarium masts on the diagonal faces too
    for (dxm, dzm) in ((-14, 14), (14, 14)):
        mx, mz = cx + dxm, zc + dzm
        for y in range(HT + 1, HT + 4):
            m.set(mx, y, mz, d.fence("spruce"))
        m.set(mx, HT + 4, mz, d.lantern(False))
    # inner floors of the arcade passages (ambulacrum) under the seats are left solid; entrances lead to stairs
    # stage (pulpitum) with niches in its front, scaenae frons behind
    sw = R - 3
    for x in range(cx - sw, cx + sw + 1):
        for z in range(zc - 5, zc):
            m.set(x, 1, z, "minecraft:spruce_planks")
            m.set(x, 0, z, "minecraft:stone_bricks")
        m.set(x, 1, zc - 1, MARBLE if (x - cx) % 4 else AIR)
        m.set(x, 2, zc - 1, slab("spruce"))
        for z in range(zc - 5, zc - 1):
            m.set(x, 2, z, slab("spruce"))
    fz = zc - 6
    for x in range(cx - sw, cx + sw + 1):
        for y in range(1, HT + 1):
            m.set(x, y, fz, MARBLE if y not in (9, 15) else SMOOTH)
        for z in range(fz - 4, fz):
            for y in range(1, HT + 1):
                m.set(x, y, z, TRAV if z == fz - 4 or y in (1, HT) else AIR)
    # columns in two storeys in front of the wall, entablatures, doors, statues
    for dx in range(-sw + 1, sw, 3):
        x = cx + dx
        d.column(m, x, fz + 1, 2, 7, mat=PORPHYRY, trim=GOLD)
        d.column(m, x, fz + 1, 9, 6, mat="minecraft:polished_andesite" if (dx + sw) % 2 else MARBLE, trim=GOLD)
    for x in range(cx - sw, cx + sw + 1):
        m.set(x, 9, fz + 1, SMOOTH if m.get(x, 9, fz + 1) == AIR else m.get(x, 9, fz + 1))
        m.set(x, 15, fz + 1, SMOOTH if m.get(x, 15, fz + 1) == AIR else m.get(x, 15, fz + 1))
        m.set(x, 16, fz + 1, stairs("quartz", "north", "top"))
    for (dcx, wdt, ht) in ((0, 3, 5), (-9, 2, 4), (9, 2, 4)):
        x0 = cx + dcx - wdt // 2
        for x in range(x0, x0 + wdt):
            for y in range(2, 2 + ht):
                m.set(x, y, fz, AIR)
            m.set(x, 2 + ht, fz, PORPHYRY)
    for dcx in (-6, -3, 3, 6):
        m.set(cx + dcx, 10, fz, AIR)
        m.set(cx + dcx, 10, fz + 1, f"supplementaries:statue[facing=south]")
        m.set(cx + dcx, 9, fz + 1, SMOOTH)
    # wooden roof over the stage
    for x in range(cx - sw, cx + sw + 1):
        for z in range(fz + 1, fz + 3):
            m.set(x, HT + 1 - (z - fz - 1), z, slab("spruce", "top"))
    # side wings (versurae) closing the stage, with the side entrances (parodoi) to the orchestra
    for sgn in (-1, 1):
        for x in range(cx + sgn * (sw + 1), cx + sgn * (OUT + 1), sgn):
            for z in range(fz - 4, zc):
                for y in range(1, HT + 1):
                    m.set(x, y, z, TRAV if y not in (5, 10, HT) else SMOOTH)
                m.set(x, HT + 1, z, slab("smooth_sandstone"))
            for z in range(zc - 3, zc):
                for y in (1, 2, 3):
                    m.set(x, y, z, AIR)
                m.set(x, 0, z, TILE)
        ex = cx + sgn * OUT
        m.set(ex, 4, zc - 2, _w.KEY)
    for x in (cx - OUT - 1, cx + OUT + 1):
        for z in (zc - 4, zc):
            m.set(x, 3, z, "supplementaries:sconce_wall[facing=" + ("west" if x < cx else "east") + ",lit=true]")
    # altar in the orchestra, braziers at the stage corners
    m.set(cx, 1, zc + 2, "minecraft:chiseled_stone_bricks"); m.set(cx, 2, zc + 2, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for x in (cx - sw, cx + sw):
        d.brazier(m, x, 2, zc - 2)
    return m, (cx, 1, D - 1)


# ------------------------------------------------------------------ amphitheatre
def amphitheatrum():
    """Amphitheatre after the Colosseum, scaled to Minecraft: sand arena with lift trapdoors, marble podium with a
    railing, rising seat rings with walkway and stairways, emperor's box, gates at both ends; outer shell as a
    chamfered rectangle so the long and short faces carry clean three-storey arcades with engaged columns."""
    a, b, K = 13, 8, 14
    A, B, C = a + K + 2, b + K + 2, 12
    W, D = 2 * A + 3, 2 * B + 3
    cx, cz = W // 2, D // 2
    m = Model(W, 26, D)

    def h(k):
        return int(k * 0.7) + 4

    HT = h(K) + 4

    def ring(dx, dz):
        for k in range(0, K + 1):
            if (dx / (a + k)) ** 2 + (dz / (b + k)) ** 2 <= 1.0:
                return k
        return None

    def inside(dx, dz, shrink=0):
        return abs(dx) <= A - shrink and abs(dz) <= B - shrink and abs(dx) + abs(dz) <= A + B - C - shrink

    for x in range(W):
        for z in range(D):
            m.set(x, 0, z, "minecraft:stone_bricks")
            dx, dz = x - cx, z - cz
            if not inside(dx, dz):
                continue
            k = ring(dx, dz)
            if k == 0:
                m.set(x, 0, z, "minecraft:sand")
                continue
            outer = not inside(dx, dz, 1)
            shell = not inside(dx, dz, 2)
            if k is not None and not shell:
                hh = h(k)
                for y in range(1, hh):
                    m.set(x, y, z, "minecraft:stone_bricks")
                if k == 1:
                    for y in range(1, 4):
                        m.set(x, y, z, MARBLE if y < 3 else SMOOTH)
                    m.set(x, 4, z, "minecraft:iron_bars[east=true,north=true,south=true,waterlogged=false,west=true]")
                    continue
                ang = _m.degrees(_m.atan2(dz / (b + k), dx / (a + k))) % 360
                aisle = any(abs(ang - a0) < 3.0 for a0 in range(0, 360, 30))
                facing = ("south" if dz > 0 else "north") if abs(dz) * (a + k) >= abs(dx) * (b + k) else ("east" if dx > 0 else "west")
                if k == 8:
                    m.set(x, hh, z, "minecraft:smooth_stone")
                elif aisle:
                    m.set(x, hh, z, stairs("polished_andesite", facing))
                else:
                    m.set(x, hh, z, stairs("smooth_quartz" if k < 8 else "stone_brick", facing))
                continue
            # shell and the band between seats and shell
            for y in range(1, HT + 1):
                if outer:
                    st = SMOOTH if y in (5, 10, 15, HT) else TRAV
                elif shell:
                    st = TRAV
                else:
                    st = "minecraft:stone_bricks" if y < h(K) else (AIR if y > h(K) else "minecraft:smooth_stone")
                m.set(x, y, z, st)
            if outer:
                m.set(x, HT + 1, z, slab("smooth_sandstone"))
    # arcades on the long faces (north/south) and short faces (east/west), engaged columns between the arches
    lx = A - C // 2 - 1
    for zf, zo, f in ((cz + B, cz + B + 1, "south"), (cz - B, cz - B - 1, "north")):
        z0, z1 = (zf - 1, zf) if f == "south" else (zf, zf + 1)
        for ax in range(cx - lx + 1, cx + lx - 2, 4):
            cut_arch(m, ax, 3, 2, z0, z1, ring=SMOOTH, key=_w.KEY, stair="sandstone", coffer=None)
            cut_arch(m, ax, 3, 1, z0, z1, ring=SMOOTH, key=_w.KEY, stair="sandstone", base=5, coffer=None)
            cut_arch(m, ax, 3, 1, z0, z1, ring=SMOOTH, key=_w.KEY, stair="sandstone", base=10, coffer=None)
            m.set(ax + 1, 17, zf, AIR)
            px = ax - 1
            for (y0, hc) in ((1, 4), (6, 4), (11, 4)):
                d.column(m, px, zo, y0, hc)
            if (ax - cx) % 8 == 1:
                for y in range(HT + 1, HT + 4):
                    m.set(ax + 1, y, zf, d.fence("spruce"))
    for xf, xo, f in ((cx + A, cx + A + 1, "east"), (cx - A, cx - A - 1, "west")):
        x0, x1 = (xf - 1, xf) if f == "east" else (xf, xf + 1)
        lz = B - C // 2 - 1
        for az in range(cz - lz + 1, cz + lz - 2, 4):
            for (base, top) in ((0, 3), (5, 7), (10, 12)):
                for z in range(az, az + 3):
                    for xx in (x0, x1):
                        for y in range(base + 1, top + 1):
                            m.set(xx, y, z, AIR)
                for xx in (x0, x1):
                    m.set(xx, top + 1, az, stairs("sandstone", "north", "top")); m.set(xx, top + 1, az + 2, stairs("sandstone", "south", "top"))
                    m.set(xx, top + 1, az + 1, AIR); m.set(xx, top + 2, az + 1, _w.KEY)
            for (y0, hc) in ((1, 4), (6, 4), (11, 4)):
                d.column(m, xo, az - 1, y0, hc)
    pilaster_corners(m, 1, HT - 1)
    # gates at both ends: passage from outside to the arena at dz = 0, with arena doors
    for sgn in (-1, 1):
        for x in range(cx + sgn * (a - 1), cx + sgn * (A + 1), sgn):
            for z in range(cz - 1, cz + 2):
                for y in range(1, 5):
                    m.set(x, y, z, AIR)
                m.set(x, 5, z, CHISEL if z == cz else SMOOTH)
                m.set(x, 0, z, TILE)
        for z in (cz - 2, cz + 2):
            m.set(cx + sgn * (a + 1), 3, z, "supplementaries:sconce_wall[facing=" + ("west" if sgn > 0 else "east") + ",lit=true]")
    # emperor's box on the south side
    bz = cz + b + 2
    for x in range(cx - 3, cx + 4):
        for z in range(bz, bz + 3):
            m.set(x, 4, z, PORPHYRY if (x + z) % 2 else BASE)
            for y in range(5, 8):
                m.set(x, y, z, AIR)
        m.set(x, 5, bz, "rebuildrome:gilded_stone" if x == cx else "minecraft:iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
    for x in (cx - 3, cx + 3):
        d.column(m, x, bz, 4, 4)
    for x in range(cx - 3, cx + 4):
        for z in range(bz, bz + 3):
            m.set(x, 8, z, slab("smooth_quartz"))
    m.set(cx, 5, bz + 2, stairs("quartz", "south"))
    for x in (cx - 1, cx + 1):
        m.set(x, 5, bz + 2, "minecraft:red_banner[rotation=8]")
    # arena: lift trapdoors of the hypogeum, a few props
    for (tx, tz) in ((cx - 6, cz), (cx + 6, cz), (cx, cz - 4), (cx, cz + 4)):
        m.set(tx, 0, tz, "minecraft:spruce_trapdoor[facing=north,half=top,open=false,powered=false,waterlogged=false]")
    m.set(cx, 1, cz, "minecraft:hay_block[axis=y]")
    return m, (cx, 1, D - 1)


# ------------------------------------------------------------------ circus
def circus():
    """Chariot-racing circus after the Circus Maximus (shortened): sand track round a spina with obelisk, basins,
    lap counters and turning posts (metae); seats on both long sides and round the curved end; starting gates
    (carceres) with towers at the straight end; long faces with two-storey arcades, imperial box."""
    L, hw, K = 78, 8, 7                    # straight track length, half width, seat tiers
    xs = 9                                 # track starts (carceres in front of it)
    xe = xs + L                            # centre of the curved end
    OUTW = hw + K + 2
    W = xe + hw + K + 4
    D = 2 * OUTW + 3
    cz = D // 2
    m = Model(W, 28, D)

    def h(k):
        return k + 2

    HT = h(K) + 3

    def dist(x, z):
        """0 on the track, k = tier ring outside it (None beyond the seats)."""
        dz = abs(z - cz)
        if x <= xe:
            k = max(0, dz - hw)
        else:
            k = max(0, int(round(_m.hypot(x - xe, z - cz) - hw)))
        return k

    for x in range(W):
        for z in range(D):
            m.set(x, 0, z, "minecraft:stone_bricks")
            if x < xs:
                continue
            k = dist(x, z)
            dz = z - cz
            if k == 0:
                m.set(x, 0, z, "minecraft:sand" if (x + z) % 7 else "minecraft:coarse_dirt")
                continue
            if k == 1:
                for y in (1, 2):
                    m.set(x, y, z, MARBLE)
                m.set(x, 3, z, d.wall_post("stone_brick") if (x + z) % 4 == 0 else slab("smooth_quartz"))
                continue
            if k <= K:
                hh = h(k)
                for y in range(1, hh):
                    m.set(x, y, z, "minecraft:stone_bricks")
                if x <= xe:
                    facing = "south" if dz > 0 else "north"
                else:
                    ddx, ddz = x - xe, dz
                    facing = ("south" if ddz > 0 else "north") if abs(ddz) > abs(ddx) else "east"
                aisle = x <= xe and (x - xs) % 12 == 6
                m.set(x, hh, z, stairs("polished_andesite" if aisle else ("smooth_quartz" if k < 5 else "stone_brick"), facing))
                continue
            if k <= K + 2:
                outer = k == K + 2
                for y in range(1, HT + 1):
                    m.set(x, y, z, (SMOOTH if (outer and y in (5, 10, HT)) else TRAV) if k > K + 0 else "minecraft:stone_bricks")
                if k == K + 1:
                    m.set(x, h(K), z, "minecraft:smooth_stone")
                    for y in range(h(K) + 1, HT):
                        m.set(x, y, z, AIR)
                if outer:
                    m.set(x, HT + 1, z, slab("smooth_sandstone"))
    # arcades on the long faces
    for zf, f in ((cz + OUTW, "south"), (cz - OUTW, "north")):
        z0, z1 = (zf - 1, zf) if f == "south" else (zf, zf + 1)
        zo = zf + (1 if f == "south" else -1)
        for ax in range(xs + 2, xe - 3, 4):
            cut_arch(m, ax, 3, 2, z0, z1, ring=SMOOTH, key=_w.KEY, stair="sandstone", coffer=None)
            cut_arch(m, ax, 3, 1, z0, z1, ring=SMOOTH, key=_w.KEY, stair="sandstone", base=5, coffer=None)
            d.column(m, ax - 1, zo, 1, 4); d.column(m, ax - 1, zo, 6, 4)
            if (ax - xs) % 16 == 2:
                for y in range(HT + 1, HT + 4):
                    m.set(ax + 1, y, zf, d.fence("spruce"))
                m.set(ax + 1, HT + 4, zf, "minecraft:red_banner[rotation=0]")
    # spina: low wall with basins, obelisk, lap counters (eggs and dolphins -> urns and copper), metae at both ends
    s0, s1 = xs + 12, xe - 8
    for x in range(s0, s1 + 1):
        for z in (cz - 1, cz, cz + 1):
            m.set(x, 1, z, MARBLE)
            m.set(x, 2, z, WATER if z == cz and (x - s0) % 10 not in (0, 9) else SMOOTH)
        m.set(x, 0, cz, "minecraft:stone_bricks")
    ox = (s0 + s1) // 2
    m.set(ox, 2, cz, BASE); m.set(ox, 3, cz, BASE)
    for y in range(4, 14):
        m.set(ox, y, cz, "minecraft:quartz_pillar[axis=y]" if y < 13 else "minecraft:chiseled_quartz_block")
    m.set(ox, 14, cz, GOLD)
    for (lx, item) in ((ox - 14, "supplementaries:urn"), (ox + 14, "minecraft:waxed_cut_copper_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]")):
        for z in (cz - 1, cz + 1):
            d.column(m, lx, z, 2, 4)
        for z in (cz - 1, cz, cz + 1):
            m.set(lx, 6, z, SMOOTH)
        for i in range(-1, 2):
            m.set(lx, 7, cz + i, item)
    for x in (ox - 7, ox + 7):
        m.set(x, 3, cz, "supplementaries:statue[facing=south]")
    for mx in (s0 - 2, s1 + 2):
        for z in (cz - 1, cz, cz + 1):
            m.set(mx, 1, z, BASE); m.set(mx, 2, z, SMOOTH)
            for y in (3, 4, 5):
                m.set(mx, y, z, "minecraft:quartz_pillar[axis=y]")
            m.set(mx, 6, z, "minecraft:waxed_cut_copper_slab[type=bottom,waterlogged=false]")
    # carceres: starting gates across the straight end, towers at the corners, magistrate's box above
    gx0, gx1 = xs - 6, xs - 1
    for x in range(gx0, gx1 + 1):
        for z in range(cz - hw - 1, cz + hw + 2):
            for y in range(1, 7):
                m.set(x, y, z, TRAV if y not in (6,) else SMOOTH)
            m.set(x, 7, z, slab("smooth_sandstone"))
    for i, z in enumerate(range(cz - hw + 1, cz + hw, 2)):
        for y in (1, 2, 3):
            m.set(gx1, y, z, AIR); m.set(gx1 - 1, y, z, AIR); m.set(gx1 - 2, y, z, AIR)
        m.set(gx1, 1, z, "minecraft:spruce_fence_gate[facing=east,in_wall=false,open=false,powered=false]")
        m.set(gx1, 4, z, _w.KEY)
        m.set(gx1 - 2, 1, z, "minecraft:hay_block[axis=y]")
    for z in (cz - hw - 3, cz + hw + 3):
        for x in range(gx0 - 1, gx0 + 4):
            for zz in range(z - 2, z + 3):
                for y in range(1, 11):
                    edge = x in (gx0 - 1, gx0 + 3) or zz in (z - 2, z + 2)
                    m.set(x, y, zz, (SMOOTH if y in (5, 10) else TRAV) if edge else AIR)
                m.set(x, 11, zz, w_cren(x, zz))
    for z in range(cz - 2, cz + 3):
        for y in (8, 9):
            m.set(gx1, y, z, AIR if y == 9 else slab("smooth_quartz"))
        m.set(gx1 + 1, 7, z, stairs("quartz", "west", "top"))
    m.set(gx1, 9, cz, "rebuildrome:gilded_stone")
    # imperial box (pulvinar) on the south side in the middle
    px = (xs + xe) // 2
    pz = cz + hw + 2
    for x in range(px - 3, px + 4):
        for z in range(pz, pz + 3):
            m.set(x, 5, z, PORPHYRY if (x + z) % 2 else BASE)
            for y in range(6, 9):
                m.set(x, y, z, AIR)
            m.set(x, 9, z, slab("smooth_quartz"))
    for x in (px - 3, px + 3):
        d.column(m, x, pz, 5, 4)
    m.set(px, 6, pz + 2, stairs("quartz", "south"))
    m.set(px, 6, pz, GOLD)
    return m, (xs, 1, D - 1)


def w_cren(x, z):
    return slab("smooth_sandstone") if (x + z) % 2 else "minecraft:cut_sandstone"


# ------------------------------------------------------------------ pantheon
def pantheon():
    """The Pantheon: brick rotunda with a coffered hemispherical dome and oculus (stepped rings outside), marble floor
    of circles and squares, exedrae with statues, apse with a gilded altar, bronze doors, intermediate block and a
    portico of eight granite columns under a pediment."""
    RO, RI = 12, 10                    # outer / inner radius of the drum
    sx = 2 * RO + 3
    cx = cz = sx // 2
    PD = 10                            # portico depth
    D = sx + PD
    m = Model(sx, 32, D)
    DRUM = 12
    for x in range(sx):
        for z in range(D):
            m.set(x, 0, z, "minecraft:stone_bricks")
    # drum and floor
    for x in range(sx):
        for z in range(sx):
            r = _m.hypot(x - cx, z - cz)
            if r <= RI + 0.5:
                ring = int(r) % 4
                m.set(x, 0, z, PORPHYRY if (abs(x - cx) % 4 < 2) == (abs(z - cz) % 4 < 2) else BASE)
                if r < 1.5:
                    m.set(x, 0, z, "minecraft:polished_granite")
            elif r <= RO + 0.5:
                for y in range(1, DRUM + 1):
                    outer = r > RO - 0.5
                    if outer:
                        ang = (_m.degrees(_m.atan2(z - cz, x - cx)) + 367.5) % 30
                        st = ("minecraft:stone_bricks" if y == 1 else SMOOTH if y in (6, DRUM) else MARBLE if ang < 5.5
                              else "minecraft:red_terracotta" if y in (2, 7) else "minecraft:white_concrete")
                    else:
                        st = (BASE if y == 1 else "minecraft:red_terracotta" if y == 2 else SMOOTH if y in (7, DRUM) else "minecraft:yellow_terracotta" if y == 8
                              else PORPHYRY if y > 8 and int((_m.degrees(_m.atan2(z - cz, x - cx)) + 360) / 11.25) % 2 else MARBLE)
                    m.set(x, y, z, st)
    # dome: lead-grey outer shell, coffered inner layer, stepped rings at the base, oculus
    R = RO
    for x in range(sx):
        for z in range(sx):
            hd = _m.hypot(x - cx, z - cz)
            for y in range(0, R + 1):
                d3 = _m.sqrt(hd * hd + y * y)
                if hd < 2.5 and y >= R - 2:
                    continue
                yy = DRUM + y
                if R - 0.5 < d3 <= R + 0.5:
                    m.set(x, yy, z, "minecraft:waxed_oxidized_cut_copper" if y > 1 else SMOOTH)
                elif R - 1.5 < d3 <= R - 0.5:
                    ang = int((_m.degrees(_m.atan2(z - cz, x - cx)) + 180) / 15)
                    m.set(x, yy, z, "minecraft:red_terracotta" if (ang + y) % 2 == 0 and y < 9 else GOLD if y in (9, 10) and ang % 2 else MARBLE)
    for k, y in enumerate((DRUM + 1, DRUM + 2, DRUM + 3)):
        for x in range(sx):
            for z in range(sx):
                hd = _m.hypot(x - cx, z - cz)
                if RO - 0.5 - k < hd <= RO + 0.5 - k and m.get(x, y, z) == AIR:
                    m.set(x, y, z, slab("smooth_quartz"))
    for x in range(cx - 2, cx + 3):
        for z in range(cz - 2, cz + 3):
            if _m.hypot(x - cx, z - cz) <= 2.6 and _m.hypot(x - cx, z - cz) > 1.5:
                m.set(x, DRUM + R - 1, z, SMOOTH)
    # exedrae with statues, apse with altar
    for angd in (0, 45, 135, 180, 225, 315):
        ra = _m.radians(angd)
        for t in (-1, 0, 1):
            nx = int(round(cx + _m.cos(ra) * (RI + 1) - _m.sin(ra) * t))
            nz = int(round(cz + _m.sin(ra) * (RI + 1) + _m.cos(ra) * t))
            for y in range(1, 6):
                m.set(nx, y, nz, AIR)
            m.set(nx, 6, nz, SMOOTH)
        sx_, sz_ = int(round(cx + _m.cos(ra) * (RI + 1))), int(round(cz + _m.sin(ra) * (RI + 1)))
        m.set(sx_, 1, sz_, BASE); m.set(sx_, 2, sz_, "supplementaries:statue[facing=" + _face_to(cx - sx_, cz - sz_) + "]")
        for t in (-2, 2):
            px = int(round(cx + _m.cos(ra) * RI - _m.sin(ra) * t)); pz = int(round(cz + _m.sin(ra) * RI + _m.cos(ra) * t))
            d.column(m, px, pz, 1, 6, mat=PORPHYRY, trim=GOLD)
    for x in range(cx - 2, cx + 3):
        for z in range(cz - RI - 1, cz - RI + 1):
            for y in range(1, 8):
                m.set(x, y, z, AIR)
    m.set(cx, 1, cz - RI - 1, "minecraft:chiseled_quartz_block"); m.set(cx, 2, cz - RI - 1, GOLD)
    for x in (cx - 2, cx + 2):
        d.column(m, x, cz - RI, 1, 7, mat=PORPHYRY, trim=GOLD)
        d.brazier(m, x, 1, cz - RI + 2)
    m.set(cx, 3, cz - RI - 1, "supplementaries:statue[facing=south]")
    for i in range(16):                                                # lamps on the cornice and round the floor
        a = _m.radians(i * 22.5 + 11.25)
        x, z = int(round(cx + (RI - 0.6) * _m.cos(a))), int(round(cz + (RI - 0.6) * _m.sin(a)))
        if m.get(x, 7, z) == AIR:
            m.set(x, 7, z, slab("smooth_quartz", "top")); m.set(x, 8, z, d.lantern(False))
    for dx, dz in ((-5, -5), (5, -5), (-5, 5), (5, 5)):
        d.brazier(m, cx + dx, 1, cz + dz)
    # entrance with bronze doors
    for x in range(cx - 1, cx + 2):
        for z in range(cz + RI, cz + RO + 1):
            for y in range(1, 7):
                m.set(x, y, z, AIR)
            m.set(x, 0, z, BASE)
    for x, hinge in ((cx - 1, "left"), (cx + 1, "right")):
        m.set(x, 1, cz + RO, f"minecraft:waxed_copper_door[facing=north,half=lower,hinge={hinge},open=true,powered=false]")
        m.set(x, 2, cz + RO, f"minecraft:waxed_copper_door[facing=north,half=upper,hinge={hinge},open=true,powered=false]")
    # intermediate block and portico
    bz0, bz1 = cz + RO - 2, cz + RO + 2
    px0, px1 = cx - 8, cx + 8
    TOPB = DRUM + 3
    for x in range(px0, px1 + 1):
        for z in range(bz0, bz1 + 1):
            if _m.hypot(x - cx, z - cz) <= RI + 0.5:
                continue
            for y in range(1, TOPB + 1):
                if m.get(x, y, z) == AIR or z > cz + RO - 1:
                    m.set(x, y, z, MARBLE if y > 1 else BASE)
    for x in range(cx - 1, cx + 2):
        for z in range(bz0, bz1 + 1):
            for y in range(1, 7):
                m.set(x, y, z, AIR)
            m.set(x, 0, z, BASE)
    pz0, pz1 = bz1 + 1, bz1 + PD - 2
    for x in range(px0 - 1, px1 + 2):
        for z in range(pz0, pz1 + 2):
            m.set(x, 0, z, "minecraft:stone_bricks" if x in (px0 - 1, px1 + 1) or z == pz1 + 1 else SMOOTH if (x + z) % 2 else PORPHYRY)
    COLH = 11
    for x in range(px0, px1 + 1, 2):                                   # front row of grey and red granite, two rows behind it
        o.shaft(m, x, pz1, 1, COLH, "minecraft:polished_andesite" if (x - px0) % 4 else PORPHYRY, GOLD)
    for x in (px0, px0 + 4, px1 - 4, px1):
        for z in (pz1 - 3, pz1 - 6):
            o.shaft(m, x, z, 1, COLH, PORPHYRY, GOLD)
    for x in range(px0, px1 + 1):
        for z in range(pz0, pz1 + 1):
            m.set(x, COLH + 1, z, SMOOTH)
            m.set(x, COLH + 2, z, MARBLE)
            if m.get(x, COLH, z) == AIR:
                m.set(x, COLH, z, o.panel("coffer", "north", "top", False, GOLD if (x - px0) % 4 == 2 and (z - pz0) % 3 == 1 else MARBLE))
        m.set(x, COLH + 1, pz1 + 1, o.panel("roundel" if (x - px0) % 2 else "slot", "south", mat=GOLD))
        m.set(x, COLH + 2, pz1 + 1, stairs("quartz", "north", "top"))
    for z in range(pz0, pz1 + 1):
        m.set(px0 - 1, COLH + 2, z, stairs("quartz", "east", "top")); m.set(px1 + 1, COLH + 2, z, stairs("quartz", "west", "top"))
    base = COLH + 3
    o.gable(m, px0, pz0, px1, pz1, base, axis="z", overhang=1, over_ends=0, fill=MARBLE, marble=True)
    d.pediment(m, px0, px1, pz1, base)
    for x in (px0, px1):
        m.set(x, 1, pz1 + 1, stairs("smooth_quartz", "north"))
    m.set(cx - 2, 3, pz0, "supplementaries:sconce_wall[facing=south,lit=true]")
    m.set(cx + 2, 3, pz0, "supplementaries:sconce_wall[facing=south,lit=true]")
    return m, (cx, 1, D - 1)


def _face_to(dx, dz):
    if abs(dx) > abs(dz):
        return "east" if dx > 0 else "west"
    return "south" if dz > 0 else "north"


# ------------------------------------------------------------------ lighthouse and harbour
def pharos():
    """Lighthouse after the Pharos of Alexandria / Tower of Hercules: square base with a ramp-like stair inside,
    octagonal middle stage, round lantern with an eternal fire behind glass, gilded statue on top."""
    sx = 15
    c = sx // 2
    m = Model(sx, 33, sx)
    for x in range(sx):
        for z in range(sx):
            m.set(x, 0, z, "minecraft:stone_bricks")
    B1, B2, B3 = 14, 23, 28
    for x in range(sx):
        for z in range(sx):
            dx, dz = abs(x - c), abs(z - c)
            if dx <= 5 and dz <= 5:                                  # square base 11x11
                for y in range(1, B1 + 1):
                    edge = dx == 5 or dz == 5
                    m.set(x, y, z, (SMOOTH if y in (1, 7, B1) else TRAV) if edge else AIR)
            o = max(dx, dz, (dx + dz) * 0.7071)
            if o <= 4.2:                                             # octagon middle stage
                for y in range(B1 + 1, B2 + 1):
                    edge = o > 3.2
                    m.set(x, y, z, (SMOOTH if y in (B1 + 1, B2) else TRAV) if edge else AIR)
            r = _m.hypot(dx, dz)
            if r <= 3.0:                                             # round lantern
                for y in range(B2 + 1, B3 + 1):
                    edge = r > 2.0
                    m.set(x, y, z, ("minecraft:glass" if 2 <= (y - B2) <= 4 and (x + z) % 2 == 0 else SMOOTH) if edge else AIR)
    # floors, stair (ladders), windows, terraces with parapets
    for y in (7, B1):
        m.fill(c - 4, y, c - 4, c + 4, y, c + 4, "minecraft:smooth_stone")
    m.fill(c - 3, B2, c - 3, c + 3, B2, c + 3, "minecraft:smooth_stone")
    for y in range(1, B3):
        if y < B2:
            m.set(c + 2, y, c + 2, "minecraft:ladder[facing=west,waterlogged=false]")
    for (x, z) in ((c, c - 5), (c, c + 5), (c - 5, c), (c + 5, c)):
        for y in (4, 10):
            m.set(x, y, z, "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
    m.set(c, 1, c + 5, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false,powered=false]")
    m.set(c, 2, c + 5, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false,powered=false]")
    m.set(c, 3, c + 5, _w.KEY)
    for x in range(sx):
        for z in range(sx):
            dx, dz = abs(x - c), abs(z - c)
            if dx <= 5 and dz <= 5 and (dx == 5 or dz == 5):
                m.set(x, B1 + 1, z, _w.CUT if max(dx, dz, (dx + dz) * 0.7071) > 4.2 else m.get(x, B1 + 1, z))
                if max(dx, dz, (dx + dz) * 0.7071) > 4.2 and (x + z) % 2 == 0:
                    m.set(x, B1 + 2, z, slab("smooth_sandstone"))
    # fire: campfires on a magma hearth inside the lantern, cupola and statue
    m.set(c, B2 + 1, c, "minecraft:magma_block")
    m.set(c, B2 + 2, c, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for (x, z) in ((c - 1, c), (c + 1, c), (c, c - 1), (c, c + 1)):
        m.set(x, B2 + 1, z, "minecraft:glowstone")
    for x in range(c - 3, c + 4):
        for z in range(c - 3, c + 4):
            r = _m.hypot(x - c, z - c)
            if r <= 3.4:
                m.set(x, B3 + 1, z, slab("smooth_quartz") if r > 2.2 else SMOOTH)
            if r <= 2.2:
                m.set(x, B3 + 2, z, slab("smooth_quartz") if r > 1.2 else SMOOTH)
    m.set(c, B3 + 3, c, GOLD)
    m.set(c, B3 + 4, c, "minecraft:lightning_rod[facing=up,powered=false,waterlogged=false]")
    # entrance stairs and harbour-side braziers
    for x in (c - 2, c + 2):
        d.brazier(m, x, 1, c + 7)
    return m, (c, 1, c)


G_Q = 3                          # quay pieces reach 3 layers below the ground (into the water)


def crepido():
    """Quay wall segment (8 long): masonry from the harbour bottom up to the paved quay, bollards with chains, a stair
    down to the water every second piece is left to the builder (one stair per piece here), amphorae stacks.
    Water side = south; no water in the blueprint (place it at the shore)."""
    sx, sz = 8, 7
    m = Model(sx, 10, sz)
    for x in range(sx):
        for z in range(sz):
            for y in range(0, G_Q + 1):
                m.set(x, y, z, _tuff(x, y, z) if z == sz - 1 else ("minecraft:stone_bricks" if y < G_Q else TILE))
        m.set(x, G_Q, sz - 1, "minecraft:smooth_stone")
        if x % 4 not in (1,):
            m.set(x, G_Q + 1, sz - 1, slab("smooth_stone"))
    for x in (1, 5):
        m.set(x, G_Q + 1, sz - 1, "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
        m.set(x, G_Q + 2, sz - 1, slab("stone_brick"))
    # steps down to the water on the east end
    z = sz - 1
    for i in range(G_Q):
        x, y = 6 - i, G_Q - 1 - i
        m.set(x, y, z, stairs("stone_brick", "east"))
        for yy in range(y + 1, G_Q + 2):
            m.set(x, yy, z, AIR)
    for (x, z) in ((1, 1), (2, 1), (1, 2)):
        m.set(x, G_Q + 1, z, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]")
    m.set(1, G_Q + 2, 1, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]")
    m.set(4, G_Q + 1, 1, "supplementaries:sack[open=false]")
    m.set(5, G_Q + 1, 1, "minecraft:barrel[facing=up,open=false]")
    return m, (sx // 2, G_Q + 1, sz - 1)


def horrea_portus():
    """Harbour warehouse after the horrea of Ostia: brick, two storeys, travertine door frame, arcaded front onto the
    quay, central yard with stores round it, amphorae, sacks and barrels."""
    W, D = 19, 15
    m = Model(W, 18, D)
    x0, z0, x1, z1 = 1, 1, W - 2, D - 2
    for x in range(W):
        for z in range(D):
            m.set(x, 0, z, TILE)
    H = 9
    for y in range(1, H + 1):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.set(x, y, z, "minecraft:stone_bricks" if y == 1 else (TRAV if y in (5, H) else "minecraft:bricks"))
    m.fill(x0 + 1, 5, z0 + 1, x1 - 1, 5, z1 - 1, "minecraft:spruce_planks")
    # arcade on the quay side (south): brick arches on travertine piers
    for ax in range(x0 + 1, x1 - 1, 4):
        cut_arch(m, ax, 3, 1, z1, z1, ring=TRAV, key=_w.KEY, stair="sandstone", coffer=None)
    for ax in range(x0 + 2, x1 - 1, 4):
        m.set(ax, 7, z1, "minecraft:spruce_trapdoor[facing=south,half=top,open=true,powered=false,waterlogged=false]")
    # main door on the land side (north) with travertine frame and pediment
    cxm = W // 2
    for y in (1, 2, 3):
        m.set(cxm, y, z0, AIR)
    for y in (1, 2, 3, 4):
        m.set(cxm - 1, y, z0, TRAV); m.set(cxm + 1, y, z0, TRAV)
    m.set(cxm, 4, z0, _w.KEY)
    m.set(cxm - 1, 5, z0 - 1, stairs("smooth_quartz", "east")); m.set(cxm, 5, z0 - 1, SMOOTH); m.set(cxm + 1, 5, z0 - 1, stairs("smooth_quartz", "west"))
    # stores: amphorae rows, sacks, barrels on both floors
    for x in range(x0 + 1, x1):
        for z in (z0 + 1, z0 + 2):
            m.set(x, 1, z, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]" if (x + z) % 2 else "supplementaries:sack[open=false]")
            m.set(x, 6, z, "minecraft:barrel[facing=up,open=false]" if x % 2 else "supplementaries:sack[open=false]")
    for x in (x0 + 1, x1 - 1):
        for z in range(z0 + 3, z1 - 1):
            m.set(x, 1, z, "minecraft:barrel[facing=up,open=false]")
            m.set(x, 6, z, "minecraft:hay_block[axis=y]" if z % 2 else "minecraft:barrel[facing=up,open=false]")
    for y in range(1, 6):
        m.set(x1 - 2, y, z0 + 3, "minecraft:ladder[facing=west,waterlogged=false]")
    for x in (x0 + 4, x1 - 4):
        m.set(x, 4, (z0 + z1) // 2, d.lantern(True)); m.set(x, H - 1, (z0 + z1) // 2, d.lantern(True))
    d.cornice(m, x0, z0, x1, z1, H, block="sandstone")
    d.low_hip_roof(m, x0, z0, x1, z1, H + 1)
    return m, (cxm, 1, D - 1)


def grus():
    """Roman treadwheel crane (polyspastos) on a stone base: A-frame of logs, inclined jib with pulley and rope,
    treadwheel on the side, a load of amphorae on a pallet."""
    sx, sz = 11, 9
    m = Model(sx, 18, sz)
    for x in range(sx):
        for z in range(sz):
            m.set(x, 0, z, TILE)
    m.fill(2, 1, 2, 6, 1, 6, "minecraft:stone_bricks")
    # A-frame legs
    for (x, z) in ((2, 2), (2, 6), (6, 2), (6, 6)):
        m.set(x, 2, z, "minecraft:stripped_spruce_log[axis=y]")
    for y in range(2, 12):
        m.set(4, y, 4, "minecraft:spruce_log[axis=y]")
    for (x, z) in ((3, 3), (3, 5), (5, 3), (5, 5)):
        for y in (3, 4):
            m.set(x, y, z, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
    # inclined jib towards the quay (south-east)
    for i in range(0, 6):
        m.set(4 + i, 11 + i // 2, 4, "minecraft:stripped_spruce_log[axis=x]")
    tipx, tipy = 9, 13
    m.set(tipx, tipy + 1, 4, "supplementaries:pulley_block")
    for y in range(4, tipy):
        m.set(tipx, y, 4, "supplementaries:rope")
    for (x, z) in ((tipx, 3), (tipx, 5)):
        m.set(x, 1, z, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]")
    m.set(tipx, 1, 4, slab("spruce"))
    m.set(tipx, 3, 4, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]")
    # treadwheel (vertical ring of planks) on the west side, axle into the mast
    wc_y, wc_x = 6, 1
    for z in range(1, 8):
        for y in range(2, 11):
            r = _m.hypot(z - 4, y - wc_y)
            if 2.6 <= r <= 3.6:
                m.set(wc_x, y, z, "minecraft:spruce_planks" if (y + z) % 3 else "minecraft:stripped_spruce_wood[axis=y]")
    for x in (2, 3):
        m.set(x, wc_y, 4, "minecraft:stripped_spruce_log[axis=x]")
    m.set(4, 11, 4, "minecraft:spruce_log[axis=y]")
    return m, (4, 1, 4)


PIECES = {
    "monuments/arcus": arcus,
    "aqueduct/aquaeductus": lambda: aquaeductus(False),
    "aqueduct/aquaeductus_altus": lambda: aquaeductus(True),
    "aqueduct/castellum": castellum,
    "bridge/pons": pons,
    "bridge/pons_caput": pons_caput,
    "entertainment/theatrum": theatrum,
    "entertainment/amphitheatrum": amphitheatrum,
    "entertainment/circus": circus,
    "religion/pantheon": pantheon,
    "harbour/pharos": pharos,
    "harbour/crepido": crepido,
    "harbour/horrea_portus": horrea_portus,
    "harbour/grus": grus,
}
