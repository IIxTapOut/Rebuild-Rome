"""Buildings of the player's own town that no workshop is: town hall (curia), barracks (castra), farm (fundus), pasture (pascua), hospital
(valetudinarium), school (ludus litterarius) and library (bibliotheca). Every one grows on one footprint with one anchor.

    python3 tools/roma/town.py [part of a name ...]
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from urbs import *
from officinae import logx, win, ring, PLANK, LOG, COBBLE, DIRT, GRAVEL, PAVE, FORGE

BOARD = "rebuildrome:recruitment_board[facing={}]"
SHELF = MC + "bookshelf"
RAILS = MC + "spruce_fence_gate[facing={},in_wall=false,open=false,powered=false]"


def grass(m, x0, z0, x1, z1):
    m.fill(x0, 0, z0, x1, 0, z1, GRASS)


def wall_of(level):
    """Kind of wall the workshops have at this level."""
    return min(5, level)


def roof(m, level, x0, z0, x1, z1, y, axis="z", over=1):
    """Shingles of split wood at first, tiles from the second level on; the best has a marble edge."""
    if level == 1:
        a0, a1 = (x0, x1) if axis == "z" else (z0, z1)
        n = (a1 - a0) // 2 + 2
        for i in range(n):
            h = y + i // 2
            for a in {a0 - 1 + i, a1 + 1 - i}:
                for b in range((z0 if axis == "z" else x0) - over, (z1 if axis == "z" else x1) + over + 1):
                    x, z = (a, b) if axis == "z" else (b, a)
                    m.set(x, h, z, slab("spruce", "top" if i % 2 else "bottom"))
                if a0 <= a <= a1:
                    for b in ((z0, z1) if axis == "z" else (x0, x1)):
                        for q in range(y, h):
                            m.set(*((a, q, b) if axis == "z" else (b, q, a)), PLANK)
        return
    o.gable(m, x0, z0, x1, z1, y, axis=axis, overhang=over, fill=PLASTER if level < 4 else MARBLE, marble=level >= 4)


# ------------------------------------------------------------------------------------------------ halls with a porch

def hall(level, w, dp, h=None, colour="red"):
    """A public hall: closed room, porch of columns towards the street, steps. Returns the model and the inner room
    (x0, z0, x1, z1, floor)."""
    m = Model(w, 30, dp)
    grass(m, 0, 0, w - 1, dp - 1)
    base = [0, 0, 1, 1, 2][level - 1]
    h = h or [5, 5, 6, 7, 8][level - 1]
    cx = w // 2
    x0, x1, zb, zf = 2, w - 3, 2, dp - 8                                    # walls of the room; the porch reaches to dp - 4
    zp = dp - 4
    foot = [COBBLE, STONE, STONE, TRAVERTINE, MARBLE][level - 1]
    m.fill(x0 - 1, 0, zb - 1, x1 + 1, 0, zp + 1, foot)
    if base:                                                                # podium with a flight of steps in front
        m.fill(x0 - 1, 1, zb - 1, x1 + 1, base, zp, foot)
        d.ring(m, x0 - 1, zb - 1, x1 + 1, zp, base, lambda *a: MARBLE) if level > 3 else None
        for i in range(base):
            for x in range(cx - 4, cx + 5):
                m.set(x, base - i, zp + 1 + i, stairs("quartz" if level > 3 else "stone_brick", "north"))
                for y in range(1, base - i):
                    m.set(x, y, zp + 1 + i, foot)
        for s in (-5, 5):
            m.fill(cx + s, 1, zp + 1, cx + s, base, zp + base, foot); m.set(cx + s, base + 1, zp + 1, URN if level < 5 else GOLD)
    m.fill(0, 0, dp - 1, w - 1, 0, dp - 1, PAVE); m.fill(cx - 2, 0, zp + 1, cx + 2, 0, dp - 1, PAVE)
    f = base + 1
    floor = [PLANK, MC + "smooth_stone", MC + "smooth_stone", MC + "polished_diorite", MC + "polished_diorite"][level - 1]
    m.fill(x0 + 1, base, zb + 1, x1 - 1, base, zf - 1, floor)
    m.fill(x0, base, zf + 1, x1, base, zp, PAVE if level < 4 else MARBLE)
    if level >= 4:
        mosaic(m, x0 + 3, zb + 3, x1 - 3, zf - 2, y=base, heart=GOLD if level == 5 else RED, dot=PORPHYRY)
    ring(m, x0, zb, x1, zf, f, f + h - 1, wall_of(level))
    beam = [logx("x"), logx("x"), TRAVERTINE, QUARTZ, MARBLE][level - 1]
    top = f + h
    m.walls(x0, top, zb, x1, top, zf, beam)
    m.fill(x0, top, zf + 1, x1, top, zp, beam if level > 2 else AIR) if level > 2 else None
    # door of two leaves, windows high up
    for s in (-1, 1):
        door(m, cx + s if False else cx + (0 if s < 0 else 1), f, zf, wood="spruce" if level < 4 else "dark_oak", hinge="left" if s < 0 else "right")
    for x in (cx - 1, cx + 2):
        m.fill(x, f, zf, x, f + 2, zf, LOG if level < 3 else QUARTZ)
    m.fill(cx - 1, f + 2, zf, cx + 2, f + 2, zf, LOG if level < 3 else CHISEL)
    for z in range(zb + 3, zf - 1, 4):
        for x, face in ((x0, "west"), (x1, "east")):
            win(m, level, x, f + max(1, h - 4), z, face, shutter="spruce" if 1 < level < 4 else None, hood=False)
    for x in (x0 + 3, x1 - 3):
        win(m, level, x, f + 1, zf, "south", shutter="spruce" if level > 1 else None, box=level > 2 and x < cx)
        win(m, level, x, f + max(1, h - 4), zb, "north", hood=False)
    # porch
    n = max(4, (x1 - x0) // 4 + 1) if level > 3 else 4
    cols = sorted({x0 + round(i * (x1 - x0) / (n - 1)) for i in range(n)} - {cx, cx + 1})
    for x in cols:
        if level <= 2:
            m.fill(x, f, zp, x, top - 1, zp, LOG); m.set(x, f, zp, foot)
        else:
            o.shaft(m, x, zp, f, top - 1, [None, None, TRAVERTINE, QUARTZ, PORPHYRY][level - 1], [None, None, TRAVERTINE, QUARTZ, GOLD][level - 1], "blockpillar")
    if level <= 2:
        for x in range(x0, x1 + 1):
            m.set(x, top, zp, logx("x"))
        for z in range(zf + 1, zp):
            for x in (x0, x1):
                m.set(x, top, z, logx("z"))
        for x in range(x0 + 1, x1):
            for z in range(zf + 1, zp):
                m.set(x, top, z, PLANK)
    else:
        for x in range(x0, x1 + 1):
            put(m, x, top, zp + 1, stairs("smooth_quartz" if level > 3 else "smooth_sandstone", "north", "top"))
    if level == 5:                                                          # frieze with gilded letters
        for x in range(x0 + 1, x1, 2):
            m.set(x, top, zp, GOLD if abs(x - cx) < 6 else MARBLE)
    m.fill(x0 + 1, top, zb + 1, x1 - 1, top, zf - 1, WOOD)
    for z in range(zb + 2, zf - 1, 3):
        for x in range(x0 + 1, x1):
            put(m, x, top - 1, z, logx("x", "spruce" if level < 4 else "dark_oak"))
    for z in range(zb + 2, zf - 1, 6):
        for x in (x0 + 3, x1 - 3):
            m.set(x, top - 2, z, d.lantern())
    for x in (cx - 3, cx + 4):
        m.set(x, top - 1, zp - 2, d.lantern())
        sconce(m, x, f + 2, zf + 1, "south") if level > 1 else m.set(x, f + 2, zf + 1, MC + "wall_torch[facing=south]")
    roof(m, level, x0, zb, x1, zp, top + 1)
    if level >= 2:                                                          # standards of the town
        for x in (x0 + 1, x1 - 1):
            m.set(x, top - 2, zf + 1, MC + f"{colour}_wall_banner[facing=south]")
    if level == 5:
        for x in (x0 - 1, x1 + 1):
            for z in (zb - 1, zp):
                pedestal(m, x, base + 1, z, "south", gold=True) if z == zp else None
    for x in (1, w - 2):                                                    # green beside the steps
        if level > 2:
            cypress(m, x, dp - 2, 5 + level)
        elif level == 2:
            m.set(x, 1, dp - 2, LEAF)
    return m, (x0 + 1, zb + 1, x1 - 1, zf - 1, f)


CHISEL = MC + "chiseled_quartz_block"


def curia(level):
    """Town hall: benches of the council on both sides, the chair of the magistrate, the archive, the board with the news."""
    m, (x0, z0, x1, z1, f) = hall(level, 23, 27)
    cx = 11
    wood = "spruce" if level < 4 else "dark_oak"
    for z in range(z0 + 3, z1 - 1):
        for s, face in ((-1, "west"), (1, "east")):
            x = cx + (0 if s < 0 else 1) + s * 5
            m.set(x, f, z, stairs(wood, face)); m.set(x + s, f, z, slab(wood, "top") if False else stairs(wood, face)); m.set(x + s, f, z, WOOD if level < 4 else MC + "dark_oak_planks"); m.set(x + s, f + 1, z, stairs(wood, face))
    m.fill(cx - 3, f, z0, cx + 4, f, z0 + 1, [PLANK, STONE, STONE, TRAVERTINE, MARBLE][level - 1])
    for x in range(cx - 3, cx + 5):
        m.set(x, f, z0 + 2, stairs("spruce" if level == 1 else "stone_brick" if level < 4 else "quartz", "north"))
    m.set(cx, f + 1, z0, stairs(wood, "north")); m.set(cx + 1, f + 1, z0, stairs(wood, "north"))
    for x in (cx - 2, cx + 3):
        m.set(x, f + 1, z0, MC + "lectern[facing=south,has_book=false,powered=false]")
    for x in (x0, x0 + 1, x1 - 1, x1):
        for y in range(f, f + (1 if level == 1 else 3)):
            m.set(x, y, z0, SHELF if level > 1 else BARREL_S)
    m.set(x0, f, z0 + 1, MC + "chest[facing=east,type=single,waterlogged=false]"); m.set(x1, f, z0 + 1, MC + "chest[facing=west,type=single,waterlogged=false]")
    if level > 1:
        m.set(cx - 1, f + 3, z0, MC + "red_wall_banner[facing=south]"); m.set(cx + 2, f + 3, z0, MC + "red_wall_banner[facing=south]")
    if level > 3:
        m.set(cx - 3, f + 1, z0, STATUE.format("south")); m.set(cx + 4, f + 1, z0, STATUE.format("south"))
        for z in range(z0 + 3, z1):
            put(m, cx, f, z, MC + "red_carpet"); put(m, cx + 1, f, z, MC + "red_carpet")
    # bell of the town in the porch, a board beside the door
    m.set(x0 + 1, f, z1 + 3, MC + "bell[attachment=floor,facing=south,powered=false]")
    m.set(x1 - 1, f, z1 + 2, MC + "lectern[facing=south,has_book=true,powered=false]")
    return m, (cx, 1, 8)


def bibliotheca(level):
    """Library: shelves to the ceiling, reading tables, scrolls in jars."""
    lv = [1, 2, 4][level - 1] + (0 if level < 2 else 1 if level == 2 else 1)
    m, (x0, z0, x1, z1, f) = hall(lv, 19, 25, colour="light_blue")
    cx = 9
    high = [2, 3, 4][level - 1]
    for z in range(z0 + 1, z1, 2):
        for x in (x0, x1):
            for y in range(f, f + high):
                put(m, x, y, z, SHELF)
    for x in range(x0 + 1, x1):
        for y in range(f, f + high):
            m.set(x, y, z0, SHELF if (x + y) % 5 else BARREL_S)
    for z in range(z0 + 3, z1 - 1, 3):
        for x in (cx - 3, cx + 4):
            m.set(x, f, z, d.fence("spruce")); m.set(x, f + 1, z, MC + "spruce_pressure_plate[powered=false]")
            m.set(x + 1, f, z, stairs("spruce", "east")); m.set(x - 1, f, z, stairs("spruce", "west"))
    m.set(cx, f, z0 + 2, MC + "lectern[facing=south,has_book=true,powered=false]"); m.set(cx + 1, f, z0 + 2, MC + "cartography_table")
    m.set(cx - 1, f, z0 + 1, JAR if level > 1 else BARREL); m.set(cx + 2, f, z0 + 1, URN if level > 1 else BARREL)
    return m, (cx, 1, 8)


def schola(level):
    """School: benches before the master's desk, wax tablets, a counting frame."""
    lv = [1, 3, 4][level - 1]
    m, (x0, z0, x1, z1, f) = hall(lv, 19, 23, colour="yellow")
    cx = 9
    m.fill(x0 + 2, f, z0, x1 - 2, f, z0 + 1, WOOD)
    m.set(cx, f + 1, z0 + 1, MC + "lectern[facing=south,has_book=true,powered=false]"); m.set(cx + 1, f + 1, z0, stairs("spruce", "north"))
    for x in range(cx - 2, cx + 4):
        for y in (f + 2, f + 3):
            m.set(x, y, z0, MC + "green_terracotta") if x not in (cx - 2, cx + 3) else None
    for z in range(z0 + 3, z1, 2):
        for x in list(range(x0 + 1, cx - 1)) + list(range(cx + 3, x1)):
            m.set(x, f, z, stairs("spruce", "south"))
    for y in range(f, f + 2):
        m.set(x0, y, z0, SHELF); m.set(x1, y, z0, SHELF)
    m.set(x0, f, z1, BARREL); m.set(x1, f, z1, MC + "crafting_table")
    return m, (cx, 1, 7)


def valetudinarium(level):
    """Hospital: beds along the walls, herbs, a basin."""
    lv = [2, 3, 4][level - 1]
    m, (x0, z0, x1, z1, f) = hall(lv, 21, 25, colour="white")
    cx = 10
    for i, z in enumerate(range(z0 + 1, z1, 2)):
        bed(m, x0, f, z, "west", "white" if i % 2 else "light_blue"); bed(m, x1, f, z, "east", "white" if i % 2 else "light_blue")
        if i % 2 == 0:
            m.set(x0, f, z + 1, BARREL); m.set(x1, f, z + 1, BARREL); m.set(x0, f + 1, z + 1, MC + "potted_oxeye_daisy"); m.set(x1, f + 1, z + 1, MC + "potted_azure_bluet")
    for x in (cx - 2, cx + 3):
        m.set(x, f, z0, MC + "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=false]")
    m.set(cx - 1, f, z0, MC + "bookshelf"); m.set(cx + 2, f, z0, MC + "bookshelf"); m.set(cx, f, z0, MC + "water_cauldron[level=3]"); m.set(cx + 1, f, z0, MC + "water_cauldron[level=3]")
    for z in (z0 + 4, z0 + 8):
        if z < z1 - 1:
            m.set(cx, f, z, WOOD); m.set(cx + 1, f, z, WOOD); m.set(cx, f + 1, z, MC + "white_carpet"); m.set(cx + 1, f + 1, z, URN)
    return m, (cx, 1, 8)


# ------------------------------------------------------------------------------------------------ barracks

def castra(level):
    """Barracks round a yard: sleeping rooms at the back, armoury and kitchen at the sides, gate and watch towers to the street; the board for
    recruits hangs beside the gate."""
    W, D = 27, 27
    m = Model(W, 26, D)
    grass(m, 0, 0, W - 1, D - 1)
    cx = 13
    x0, x1, z0, z1 = 1, W - 2, 1, D - 3
    foot = [COBBLE, STONE, STONE, STONE, TRAVERTINE][level - 1]
    m.fill(x0, 0, z0, x1, 0, z1, foot)
    m.fill(x0 + 5, 0, z0 + 6, x1 - 5, 0, z1 - 1, MC + "sand" if level > 1 else DIRT)
    for x in range(x0 + 5, x1 - 4):                                          # a paved way across the yard
        for z in range(z0 + 6, z1):
            if abs(x - cx) < 2:
                m.set(x, 0, z, GRAVEL if level == 1 else PAVE)
    h = [4, 4, 5, 5, 5][level - 1]
    lv = wall_of(level)
    top = h + 1
    floor = PLANK if level < 3 else MC + "smooth_stone"
    beam = logx("x") if level < 3 else TRAVERTINE if level < 5 else QUARTZ
    # back range and two wings
    rooms = ((x0, z0, x1, z0 + 5), (x0, z0 + 5, x0 + 4, z1 - 4), (x1 - 4, z0 + 5, x1, z1 - 4))
    for a, b, c, e in rooms:
        m.fill(a + 1, 0, b + 1, c - 1, 0, e - 1, floor)
        ring(m, a, b, c, e, 1, h, lv); m.walls(a, top, b, c, top, e, beam); m.fill(a + 1, top, b + 1, c - 1, top, e - 1, WOOD)
    for x in (x0 + 7, cx, x1 - 7):
        door(m, x, 1, z0 + 5, wood="spruce")
        m.set(x, 3, z0 + 5, beam)
    for z in (z0 + 10,):
        door(m, x0 + 4, 1, z, "east", "spruce"); door(m, x1 - 4, 1, z, "west", "spruce"); m.set(x0 + 4, 3, z, beam); m.set(x1 - 4, 3, z, beam)
    for x in (x0 + 4, x0 + 10, x1 - 10, x1 - 4):
        win(m, level, x, 2, z0, "north", hood=False)
    for x in (x0 + 9, x1 - 9):
        win(m, level, x, 2, z0 + 5, "south", shutter="spruce" if level > 1 else None, hood=False)
    for z in (z0 + 8, z0 + 13):
        win(m, level, x0, 2, z, "west", hood=False); win(m, level, x1, 2, z, "east", hood=False)
        if z != z0 + 10:
            win(m, level, x0 + 4, 2, z, "east", shutter="spruce" if level > 1 else None, hood=False); win(m, level, x1 - 4, 2, z, "west", shutter="spruce" if level > 1 else None, hood=False)
    # beds, chests, weapon stands
    for i, x in enumerate(range(x0 + 1, x1, 2)):
        if x in (x0 + 3, x0 + 11, x1 - 3):
            m.set(x, 1, z0 + 1, MC + "chest[facing=south,type=single,waterlogged=false]")
        else:
            bed(m, x, 1, z0 + 1, "north", "red" if level > 2 else "brown")
    for x in (x0 + 5, cx + 4, x1 - 5):
        m.set(x, h - 0, z0 + 3, d.lantern())
    for z in range(z0 + 7, z1 - 5, 2):
        m.set(x0 + 1, 1, z, BARREL if z % 4 else MC + "smithing_table"); m.set(x1 - 1, 1, z, BARREL if z % 4 else MC + "smoker[facing=west,lit=false]")
        m.set(x0 + 1, 2, z, MC + "red_wall_banner[facing=east]") if False else None
    m.set(x0 + 2, h, z0 + 9, d.lantern()); m.set(x1 - 2, h, z0 + 9, d.lantern())
    m.set(x0 + 1, 1, z1 - 5, MC + "grindstone[face=floor,facing=east]"); m.set(x1 - 1, 1, z1 - 5, MC + "crafting_table"); m.set(x1 - 2, 1, z0 + 7, MC + "water_cauldron[level=3]")
    # posts and butts in the yard
    for x in (x0 + 7, x1 - 7):
        for z in (z0 + 9, z0 + 13):
            m.fill(x, 1, z, x, 2, z, MC + "stripped_spruce_wood[axis=y]")
            for s, f in ((-1, "west"), (1, "east")):
                put(m, x + s, 2, z, MC + f"spruce_button[face=wall,facing={f},powered=false]")
    m.set(x0 + 6, 1, z0 + 17 if False else z1 - 6, MC + "target[power=0]"); m.set(x1 - 6, 1, z1 - 6, MC + "target[power=0]")
    # front: palisade, then wall; two towers
    fz = z1
    wh = [3, 4, 5, 5, 6][level - 1]
    mat = [MC + "stripped_spruce_log[axis=y]", STONE, STONE, MC + "bricks", TRAVERTINE][level - 1]
    for x in range(x0, x1 + 1):
        if abs(x - cx) <= 1:
            continue
        m.fill(x, 1, fz, x, wh, fz, mat)
        if level == 1:
            m.set(x, wh + 1, fz, MC + "spruce_trapdoor[facing=south,half=bottom,open=true,powered=false,waterlogged=false]") if x % 2 else None
        else:
            m.set(x, wh + 1, fz, mat if x % 2 else slab("stone_brick"))
    for z in range(z1 - 3, fz):
        for x in (x0, x1):
            m.fill(x, 1, z, x, wh, z, mat)
            m.set(x, wh + 1, z, (mat if z % 2 else slab("stone_brick")) if level > 1 else None)
    if level > 1:                                                           # walk behind the wall
        for x in range(x0 + 1, x1):
            if abs(x - cx) > 2:
                put(m, x, wh - 1, fz - 1, slab("spruce", "top"))
    tw = wh + [2, 3, 4, 5, 5][level - 1]
    for s in (-1, 1):
        tx = cx + s * 4
        m.walls(tx - 1, 1, fz - 1, tx + 1, tw, fz + 1, mat); m.fill(tx, 1, fz, tx, tw - 1, fz, AIR)
        for y in range(1, tw):
            m.set(tx, y, fz, MC + "ladder[facing=south,waterlogged=false]") if level > 2 else m.set(tx, y, fz, mat)
        m.fill(tx - 1, tw, fz - 1, tx + 1, tw, fz + 1, WOOD); m.set(tx, tw, fz, MC + "spruce_trapdoor[facing=north,half=top,open=false,powered=false,waterlogged=false]") if level > 2 else None
        for x, z in ((tx - 1, fz - 1), (tx + 1, fz - 1), (tx - 1, fz + 1), (tx + 1, fz + 1)):
            m.set(x, tw + 1, z, mat if level > 1 else d.fence("spruce")); m.set(x, tw + 2, z, d.fence("spruce"))
        for x, z in ((tx, fz + 1), (tx, fz - 1), (tx - 1, fz), (tx + 1, fz)):
            m.set(x, tw + 1, z, slab("stone_brick") if level > 1 else d.fence("spruce"))
        if level == 1:
            for x in range(tx - 2, tx + 3):
                for z in range(fz - 2, fz + 3):
                    if z < D:
                        m.set(x, tw + 3 + (1 if x == tx and z == fz else 0), z, slab("spruce"))
        else:
            o.hipped(m, tx - 1, fz - 1, tx + 1, fz + 1, tw + 3)
        m.set(tx, tw + 1, fz, d.lantern(False)) if level < 3 else None
        m.set(tx, wh, fz + 2, MC + "red_wall_banner[facing=south]") if fz + 2 < D else None
        m.set(tx, 3, fz + 2, MC + "wall_torch[facing=south]" if level == 1 else f"{SU}sconce_wall[facing=south,lit=true]")
    for x in range(cx - 2, cx + 3):                                          # beam over the gate
        m.set(x, wh, fz, beam); m.set(x, wh + 1, fz, mat if level > 1 else slab("spruce"))
    for x in (cx - 2, cx + 2):
        m.fill(x, 1, fz, x, wh - 1, fz, mat)
    m.set(cx, wh + 1, fz, GOLD if level > 3 else mat) if level > 1 else None
    m.set(cx, wh - 1, fz, d.lantern())
    for x in range(cx - 1, cx + 2):
        for z in (fz, fz + 1, fz + 2):
            if z < D:
                m.set(x, 0, z, PAVE)
    m.set(cx - 2, 2, fz - 1, None); m.set(cx + 3, 1, z0 + 6, None)
    m.set(cx + 2, 1, z0 + 6, BOARD.format("south"))                           # the board for recruits, before the back range
    m.set(cx + 3, 1, z0 + 6, BARREL)
    # roofs
    if level == 1:
        roof(m, 1, x0, z0, x1, z0 + 5, top + 1, axis="x"); roof(m, 1, x0, z0 + 6, x0 + 4, z1 - 4, top + 1, axis="z"); roof(m, 1, x1 - 4, z0 + 6, x1, z1 - 4, top + 1, axis="z")
    else:
        roof(m, 2 if level < 5 else 5, x0, z0, x1, z0 + 5, top + 1, axis="x")
        for a, b in ((x0, x0 + 4), (x1 - 4, x1)):
            o.gable(m, a, z0 + 6, b, z1 - 4, top + 1, axis="z", overhang=1, fill=PLASTER)
    return m, (cx, 1, 13)


# ------------------------------------------------------------------------------------------------ the country

def cottage(m, level, x0, z0, x1, z1, front="south"):
    """Small house of a farmer: one room, hearth, bed."""
    lv = [1, 2, 4][level - 1]
    foot = [COBBLE, STONE, TRAVERTINE][level - 1]
    m.fill(x0, 0, z0, x1, 0, z1, foot); m.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, PLANK if level < 3 else MC + "smooth_stone")
    ring(m, x0, z0, x1, z1, 1, 4, lv)
    m.walls(x0, 5, z0, x1, 5, z1, logx("x") if level < 3 else TRAVERTINE); m.fill(x0 + 1, 5, z0 + 1, x1 - 1, 5, z1 - 1, WOOD)
    cx = (x0 + x1) // 2
    door(m, cx, 1, z1, wood="spruce"); m.set(cx, 3, z1, LOG if level < 3 else TRAVERTINE)
    for x in (cx - 3, cx + 3):
        if x0 < x < x1:
            win(m, lv, x, 2, z1, "south", shutter="spruce" if level > 1 else None, box=level > 1); win(m, lv, x, 2, z0, "north", hood=False)
    bed(m, x0 + 1, 1, z0 + 1, "north", "brown" if level == 1 else "red"); bed(m, x0 + 2, 1, z0 + 1, "north", "brown" if level == 1 else "yellow")
    m.set(x1 - 1, 1, z0 + 1, MC + "furnace[facing=south,lit=false]"); m.set(x1 - 2, 1, z0 + 1, MC + "crafting_table"); m.set(x1 - 1, 1, z0 + 2, BARREL)
    m.set(x0 + 1, 1, z1 - 1, MC + "chest[facing=east,type=single,waterlogged=false]"); m.set(cx + 1, 1, z0 + 2, d.fence("spruce")); m.set(cx + 1, 2, z0 + 2, MC + "spruce_pressure_plate[powered=false]")
    m.set(cx, 4, (z0 + z1) // 2, d.lantern())
    m.set(cx - 1, 3, z1 + 1, MC + "wall_torch[facing=south]")
    roof(m, 1 if level == 1 else 2, x0, z0, x1, z1, 6, axis="x")


CROPS = ["wheat[age=7]", "carrots[age=7]", "wheat[age=7]", "beetroots[age=3]", "wheat[age=7]", "potatoes[age=7]"]


def fundus(level):
    """Farm: the cottage at the back, beds of corn and vegetables along water channels, a barn and an orchard as it grows."""
    W, D = 27, 25
    m = Model(W, 18, D)
    grass(m, 0, 0, W - 1, D - 1)
    cottage(m, level, 2, 1, 12, 8)
    # fields
    zf0, zf1 = 11, D - 3
    beds = [(3, 11), (15, 23)] if level > 1 else [(3, 11)]
    for k, (a, b) in enumerate(beds):
        mid = (a + b) // 2
        for x in range(a, b + 1):
            for z in range(zf0, zf1):
                if x == mid:
                    m.set(x, 0, z, WATER)
                else:
                    m.set(x, 0, z, MC + "farmland[moisture=7]"); m.set(x, 1, z, MC + CROPS[(x // 2 + k) % len(CROPS)])
        for x in range(a - 1, b + 2):
            for z in (zf0 - 1, zf1):
                m.set(x, 0, z, DIRT if level < 3 else GRAVEL)
        for z in range(zf0, zf1):
            for x in (a - 1, b + 1):
                m.set(x, 0, z, DIRT if level < 3 else GRAVEL)
        m.set(mid, 1, (zf0 + zf1) // 2, slab("spruce"))
    # fence all round, gate in front
    for x in range(1, W - 1):
        for z in (D - 2,):
            if abs(x - 13) > 0:
                m.set(x, 1, z, d.fence("spruce", east=True, west=True))
    m.set(13, 1, D - 2, RAILS.format("south"))
    for z in range(9, D - 2):
        for x in (1, W - 2):
            m.set(x, 1, z, d.fence("spruce", north=True, south=True))
    for z in range(9, D):
        m.set(13, 0, z, MC + "dirt_path")
    for x in range(7, 14):
        m.set(x, 0, 9, MC + "dirt_path")
    m.set(12, 1, D - 3, d.fence("spruce")); m.set(12, 2, D - 3, d.lantern(False))
    # scarecrow, hay, well
    m.set(7 if level == 1 else 19, 1, 16, d.fence("spruce")); m.set(7 if level == 1 else 19, 2, 16, MC + "carved_pumpkin[facing=south]") if level > 1 else m.set(7, 2, 16, MC + "hay_block[axis=y]")
    for x, z in ((14, 2), (15, 2), (14, 3)):
        m.set(x, 1, z, MC + "hay_block[axis=y]")
    m.set(15, 1, 3, MC + "composter[level=5]"); m.set(16, 1, 2, BARREL)
    if level >= 2:                                                          # barn, open to the yard
        bx0, bx1 = 17, 25
        m.fill(bx0, 0, 1, bx1, 0, 7, DIRT if level < 3 else GRAVEL)
        for x in range(bx0, bx1 + 1):
            for y in range(1, 5):
                m.set(x, y, 1, PLANK if level == 2 else STONE if y < 2 else PLASTER)
        for z in range(1, 8):
            for x in (bx0, bx1):
                for y in range(1, 5):
                    m.set(x, y, z, LOG if z in (1, 7) else PLANK if level == 2 else STONE if y < 2 else PLASTER)
        m.fill(21, 1, 7, 21, 4, 7, LOG)
        for x in range(bx0, bx1 + 1):
            m.set(x, 5, 7, logx("x")); m.set(x, 5, 1, logx("x"))
        for z in range(2, 7):
            m.set(bx0, 5, z, logx("z")); m.set(bx1, 5, z, logx("z"))
        for x, z, y in ((18, 2, 1), (19, 2, 1), (20, 2, 1), (18, 2, 2), (19, 2, 2), (18, 3, 1), (24, 2, 1), (24, 2, 2), (24, 3, 1)):
            m.set(x, y, z, MC + "hay_block[axis=x]")
        m.set(22, 1, 2, SACK); m.set(23, 1, 2, BARREL); m.set(21, 4, 4, None); m.set(21, 5, 4, logx("x")); m.set(21, 4, 4, d.lantern())
        roof(m, 2, bx0, 1, bx1, 7, 6, axis="x")
    if level == 3:                                                          # fruit trees, bees, a gate with a roof
        for x in (15, 25):
            m.set(x, 1, 9, MC + "bee_nest[facing=south,honey_level=3]") if x == 25 else None
        for x in (13,):
            for s in (-1, 1):
                m.fill(x + s, 1, D - 2, x + s, 3, D - 2, LOG)
            for x_ in range(11, 16):
                m.set(x_, 4, D - 2, slab("brick") if x_ in (11, 15) else MC + "bricks")
        for x in (3, 7, 11):
            put(m, x, 1, 9, MC + "potted_red_tulip")
    return m, (13, 1, 9)


def pascua(level):
    """Pasture: meadow behind a fence, a shed with hay, troughs; sheep and cows come with the shepherd."""
    W, D = 25, 23
    m = Model(W, 16, D)
    grass(m, 0, 0, W - 1, D - 1)
    cottage(m, level, 2, 1, 10, 7)
    for x in range(1, W - 1):
        for z in (9, D - 2):
            if x not in (12, 13):
                m.set(x, 1, z, d.fence("spruce", east=x not in (11,), west=x not in (14,)))
    for z in range(10, D - 2):
        for x in (1, W - 2):
            m.set(x, 1, z, d.fence("spruce", north=True, south=True))
    for z in (9, D - 2):
        m.set(12, 1, z, RAILS.format("south")); m.set(13, 1, z, RAILS.format("south"))
    for x in (11, 14):
        m.set(x, 2, D - 2, d.lantern(False))
    # shed
    x0, x1 = 13, 23
    m.fill(x0, 0, 1, x1, 0, 6, DIRT)
    for x in range(x0, x1 + 1):
        for y in range(1, 4):
            m.set(x, y, 1, PLANK if level < 3 else STONE)
    for z in range(1, 7):
        for x in (x0, x1):
            for y in range(1, 4):
                m.set(x, y, z, LOG if z in (1, 6) else PLANK if level < 3 else STONE)
    m.fill(18, 1, 6, 18, 3, 6, LOG)
    for x in range(x0, x1 + 1):
        m.set(x, 4, 6, logx("x")); m.set(x, 4, 1, logx("x"))
    for z in range(2, 6):
        for x in (x0, x1, 18):
            m.set(x, 4, z, logx("z"))
    for x in (14, 15, 21, 22):
        m.set(x, 1, 2, MC + "hay_block[axis=x]")
    m.set(14, 2, 2, MC + "hay_block[axis=x]"); m.set(18, 3, 3, d.lantern()); m.set(16, 1, 2, BARREL)
    roof(m, 1 if level == 1 else 2, x0, 1, x1, 6, 5, axis="x")
    for x in (6, 7, 8):                                                     # trough
        m.set(x, 1, 11, MC + "water_cauldron[level=3]")
    for x, z in ((18, 12), (19, 12), (18, 13)):
        m.set(x, 1, z, MC + "hay_block[axis=y]")
    for x, z in ((4, 15), (9, 18), (16, 17), (21, 15), (12, 14), (6, 19), (19, 19)):
        put(m, x, 1, z, MC + ("short_grass" if (x + z) % 3 else "dandelion"))
    if level > 1:
        m.set(3, 1, 12, LEAF); tree(m, 21, 18) if level == 3 else None
    return m, (12, 1, 8)


PIECES = {}
for _n, _f, _k in (("town/curia", curia, 5), ("town/castra", castra, 5), ("town/fundus", fundus, 3), ("town/pascua", pascua, 3), ("town/valetudinarium", valetudinarium, 3),
                   ("town/schola", schola, 3), ("town/bibliotheca", bibliotheca, 3)):
    PIECES.update({f"{_n}{l}": (lambda f=_f, l=l: f(l)) for l in range(1, _k + 1)})


def main():
    want = [a for a in sys.argv[1:] if not a.startswith("-")]
    base = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/roma"))
    for rel, fn in PIECES.items():
        if want and not any(w in rel for w in want):
            continue
        m, off = fn()
        path = os.path.join(base, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        # one height for all levels of a building does no harm, empty air above does
        high = max(y for (x, y, z), s in m.blocks.items() if s and s != AIR)
        m.sy = high + 1
        for c in [c for c in m.blocks if c[1] > high]:
            del m.blocks[c]
        m.save(path, rel.split("/")[-1] + ".blueprint", off)
        print("wrote", rel, f"{m.sx}x{m.sy}x{m.sz}, {len([1 for s in m.blocks.values() if s and s != AIR])} blocks")


if __name__ == "__main__":
    main()
