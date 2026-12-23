"""Tents of armies on campaign, one set per culture: camp/<culture>_tent, camp/<culture>_command and camp/fire.
Layer 0 keeps the ground of the site; the camp is laid out by military/campaign/ArmyCamp.java.

    python3 tools/roma/army_camps.py
"""
from peoples_parts import *
from voxel import KEEP
import peoples_scythia as S

SP, DO = MC + "spruce", MC + "dark_oak"


def cloth(colour):
    """Tent canvas: pale tones in chalk, dyed or leather ones in kaolin (both have stairs and slabs)."""
    return f"{NS}{colour}_{'chalk' if colour in ('white', 'light_gray', 'light_blue') else 'kaolin'}"


def plot(w, dz, h=8):
    m = Model(w, h, dz)
    m.fill(0, 0, 0, w - 1, 0, dz - 1, KEEP)
    return m


def tent(main, stripe):
    """Ridge tent, open to the south: two beds, packs, a lantern."""
    m = plot(5, 6)
    for z in range(0, 5):
        c = cloth(stripe if z in (0, 4) else main)
        m.set(0, 1, z, st(c, "east")); m.set(4, 1, z, st(c, "west"))
        m.set(1, 2, z, st(c, "east")); m.set(3, 2, z, st(c, "west"))
        m.set(2, 3, z, sl(c)); m.set(2, 2, z, sl(c, "top"))
        for x in (1, 2, 3):
            m.set(x, 0, z, MC + "coarse_dirt")
    for x in (1, 2, 3):
        m.set(x, 1, 0, cloth(main))
    m.set(2, 2, 0, cloth(main)); m.set(2, 2, 4, None); m.set(2, 2, 3, None); m.set(2, 2, 2, None); m.set(2, 2, 1, None)
    m.set(1, 1, 1, MC + "brown_bed[facing=north,occupied=false,part=head]"); m.set(1, 1, 2, MC + "brown_bed[facing=north,occupied=false,part=foot]")
    m.set(3, 1, 1, SU + "sack[open=false]"); m.set(3, 1, 2, barrel()); m.set(2, 1, 5, None)
    m.set(1, 1, 5, fence(SP)); m.set(3, 1, 5, fence(SP))
    return m, (2, 1, 5)


def command(main, stripe, banner_colour):
    """Commander's tent: high pavilion with table, chest and standards."""
    m = plot(9, 9, 10)
    for x in range(1, 8):
        for z in range(0, 7):
            m.set(x, 0, z, MC + "coarse_dirt")
            edge = x in (1, 7) or z in (0, 6)
            corner = x in (1, 7) and z in (0, 6)
            for y in (1, 2):
                if corner:
                    m.set(x, y, z, log("spruce", stripped=True))
                elif edge:
                    m.set(x, y, z, cloth(stripe if (x + z) % 3 == 0 else main))
    for i in range(4):                                                 # pavilion roof in half-block rings
        a, b, c0, d0 = 0 + i, 8 - i, -1 + i, 7 - i
        for x in range(a, b + 1):
            for z in range(max(0, c0), d0 + 1):
                if x in (a, b) or z in (c0, d0):
                    f = "east" if x == a else "west" if x == b else "south" if z == c0 else "north"
                    m.set(x, 3 + i, z, st(cloth(stripe if i in (0, 3) else main), f))
    m.set(4, 6, 3, cloth(stripe)); m.set(4, 7, 3, fence(DO)); m.set(4, 8, 3, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    for y in (1, 2):
        m.set(4, y, 6, None)
    m.set(3, 1, 6, log("spruce", stripped=True)); m.set(5, 1, 6, log("spruce", stripped=True)); m.set(3, 2, 6, log("spruce", stripped=True)); m.set(5, 2, 6, log("spruce", stripped=True))
    m.set(2, 1, 1, chest()); m.set(6, 1, 1, chest()); m.set(4, 1, 1, st(DO, "north")); m.set(4, 1, 2, fence(DO)); m.set(4, 2, 2, f"{DO}_pressure_plate[powered=false]")
    m.set(2, 1, 4, MC + f"{banner_colour}_bed[facing=north,occupied=false,part=foot]"); m.set(2, 1, 3, MC + f"{banner_colour}_bed[facing=north,occupied=false,part=head]")
    m.set(6, 1, 4, MC + "cartography_table"); m.set(6, 1, 3, barrel())
    for x in (3, 4, 5):
        for z in (3, 4, 5):
            put(m, x, 1, z, MC + f"{banner_colour}_carpet")
    m.set(4, 5, 3, d.lantern()); put(m, 4, 4, 3, None)
    for x in (1, 7):
        for y in (1, 2, 3):
            m.set(x, y, 8, fence(DO))
        m.set(x, 4, 8, MC + f"{banner_colour}_banner[rotation=0]")
    return m, (4, 1, 8)


def yurt_tent(noble):
    R = 3 if noble else 2
    n = 2 * R + 3
    m = plot(n, n + 1, 12)
    c = n // 2
    S.yurt(m, c, c, R, S.NOBLE if noble else S.FELT, walls=3 if noble else 2)
    if noble:
        S.furnish(m, c, c, R, 1, 4); S.rugs(m, c, c, R); m.set(c, 1, c - R + 1, chest())
    else:
        bed(m, c - 1, 1, c, "brown") if free(m, c - 1, 1, c) else None
        put(m, c + 1, 1, c - 1, SU + "sack[open=false]")
    return m, (c, 1, n)


def fire():
    m = plot(5, 5, 4)
    for x in range(5):
        for z in range(5):
            if abs(x - 2) + abs(z - 2) < 4:
                m.set(x, 0, z, mix([MC + "coarse_dirt", MC + "dirt_path"], x, 0, z))
    m.set(2, 0, 2, MC + "cobblestone"); m.set(2, 1, 2, campfire())
    m.set(0, 1, 2, log("spruce", "z", True)); m.set(4, 1, 2, log("spruce", "z", True)); m.set(2, 1, 0, log("spruce", "x", True))
    return m, (2, 1, 4)


def supplies():
    m = plot(5, 4, 4)
    m.set(0, 1, 0, barrel()); m.set(1, 1, 0, barrel()); m.set(0, 2, 0, barrel("south")); m.set(0, 1, 1, SU + "sack[open=false]"); m.set(2, 1, 0, SU + "sack[open=false]")
    m.set(3, 1, 0, MC + "hay_block[axis=y]"); m.set(4, 1, 0, MC + "hay_block[axis=x]"); m.set(4, 1, 1, MC + "hay_block[axis=x]"); m.set(4, 2, 0, MC + "hay_block[axis=z]")
    m.set(2, 1, 2, MC + "anvil[facing=east]"); m.set(3, 1, 2, SU + "fodder[layers=4]")
    return m, (2, 1, 3)


COLOURS = {"roman": ("brown", "red", "red"), "greek": ("white", "light_blue", "light_blue"), "gallic": ("green", "brown", "green"),
           "germanic": ("brown", "gray", "black"), "thracian": ("light_gray", "purple", "purple"), "illyrian": ("white", "cyan", "cyan"),
           "carthaginian": ("white", "purple", "purple"), "egyptian": ("white", "yellow", "light_blue")}
PIECES = {"fire": fire, "supplies": supplies, "scythian_tent": lambda: yurt_tent(False), "scythian_command": lambda: yurt_tent(True)}
for _c, (_a, _b, _d) in COLOURS.items():
    PIECES[f"{_c}_tent"] = lambda a=_a, b=_b: tent(a, b)
    PIECES[f"{_c}_command"] = lambda a=_a, b=_b, e=_d: command(a, b, e)

if __name__ == "__main__":
    write(PIECES, "camp")
