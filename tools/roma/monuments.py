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


def cut_arch(m, x0, width, spring, z0, z1, ring=SMOOTH, key=CHISEL):
    """Cut an arched passage through z0..z1 (x0..x0+width-1, floor y=1): stair-rounded intrados, voussoirs and a
    keystone on both faces, coffers in the vault."""
    open_ = arch_open(width, spring)
    top = max(y for _, y in open_)
    mid = (width - 1) / 2
    for (dx, y) in open_:
        for z in range(z0, z1 + 1):
            m.set(x0 + dx, y + 1, z, AIR)
    for dx in range(width):
        ct = max(y for (ddx, y) in open_ if ddx == dx)       # highest open cell of this column
        for z in range(z0, z1 + 1):
            if dx < mid and (dx + 1, ct + 1) in open_:
                st = stairs("quartz", "west", "top")
            elif dx > mid and (dx - 1, ct + 1) in open_:
                st = stairs("quartz", "east", "top")
            else:
                st = ring if z in (z0, z1) else None
            if st:
                m.set(x0 + dx, ct + 2, z, st)
    for z in (z0, z1):
        m.set(x0 + width // 2, top + 2, z, key)
    for z in range(z0 + 1, z1, 2):
        m.set(x0 + width // 2, top + 2, z, CHISEL)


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


PIECES = {
    "monuments/arcus": arcus,
}
