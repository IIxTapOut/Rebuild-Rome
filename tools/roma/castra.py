"""Roman marching camp (castra aestiva) for the Feldlager feature: earth rampart with palisade and rounded corners,
four gates with banners and a titulum (mound) in front, via principalis and via praetoria, the commander's tent
(praetorium) with the standard (signum) at the crossing, leather tents (contubernia) for the men, cooking place,
armoury and horse lines. Written to blueprints/rebuildrome/castra/ by gen_roma.py. Centre of the camp = anchor."""
import math
from voxel import Model, slab
import details as d
from bandits import tent

S = 33
C = S // 2
LOG = "minecraft:stripped_spruce_log[axis=y]"
DARK = "minecraft:spruce_log[axis=y]"


def ring(dx, dz):
    """Distance on the camp outline: a square with rounded corners (the Roman 'playing card' shape)."""
    ax, az = abs(dx), abs(dz)
    if ax > 9 and az > 9:
        return 9 + math.hypot(ax - 9, az - 9)
    return max(ax, az)


def path(x, z):
    return "minecraft:dirt_path" if (x * 5 + z * 3) % 7 else "minecraft:gravel"


def castra_aestiva():
    m = Model(S, 10, S)
    for x in range(S):
        for z in range(S):
            dx, dz = x - C, z - C
            r = ring(dx, dz)
            gate = (abs(dx) <= 1 and abs(dz) >= 9) or (abs(dz) <= 1 and abs(dx) >= 9)
            if 11.5 < r <= 13.5:
                if gate:
                    m.set(x, 0, z, path(x, z))
                    continue
                # agger: earth bank, walkway inside, stakes on the outer edge
                m.set(x, 0, z, "minecraft:coarse_dirt")
                m.set(x, 1, z, "minecraft:rooted_dirt" if (x + z) % 3 == 0 else "minecraft:coarse_dirt")
                if r > 12.5:
                    h = 3 if (x + z) % 2 else 2
                    for y in range(2, 2 + h):
                        m.set(x, y, z, LOG if (x * 3 + z) % 4 else DARK)
                    m.set(x, 2 + h, z, d.fence("spruce"))
                else:
                    m.set(x, 2, z, "minecraft:dirt_path" if (x + z) % 4 else "minecraft:coarse_dirt")
            elif r <= 11.5:
                # the two main streets
                if abs(dx) <= 1 or abs(dz) <= 1:
                    m.set(x, 0, z, path(x, z))
            # titulum: a short bank with stakes in front of each gate
            if 15 <= r <= 16 and (abs(dx) <= 2 or abs(dz) <= 2) and (abs(dx) >= 15 or abs(dz) >= 15):
                m.set(x, 0, z, "minecraft:coarse_dirt")
                m.set(x, 1, z, "minecraft:coarse_dirt")
                m.set(x, 2, z, d.fence("spruce"))

    # gate posts with banners and lanterns
    for (gx, gz, rot) in ((C, S - 1 - 3, 0), (C, 3, 8), (3, C, 4), (S - 1 - 3, C, 12)):
        horiz = gz in (3, S - 4)
        for s in (-2, 2):
            px, pz = (gx + s, gz) if horiz else (gx, gz + s)
            for y in range(1, 6):
                m.set(px, y, pz, DARK)
            m.set(px, 6, pz, d.lantern(False))
        bx, bz = (gx - 2, gz + (1 if gz > C else -1)) if horiz else (gx + (1 if gx > C else -1), gz - 2)
        m.set(bx, 4, bz, "minecraft:red_banner[rotation=%d]" % rot)

    # signum at the crossing: the camp standard on a base, lanterns at the corners
    m.set(C, 0, C, "minecraft:polished_andesite")
    m.set(C, 1, C, "minecraft:stripped_dark_oak_log[axis=y]")
    m.set(C, 2, C, d.fence("dark_oak"))
    m.set(C, 3, C, d.fence("dark_oak"))
    m.set(C, 4, C, "minecraft:red_banner[rotation=0]")
    for (sx, sz) in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        m.set(C + sx, 0, C + sz, "minecraft:polished_andesite")
        m.set(C + sx, 1, C + sz, d.wall_post("andesite"))
        m.set(C + sx, 2, C + sz, d.lantern(False))

    # praetorium: the commander's tent north of the crossing (red, open towards the standard)
    px0, pz0 = C - 4, C - 10
    for x in range(px0, px0 + 9):
        for z in range(pz0, pz0 + 7):
            m.set(x, 0, z, "minecraft:spruce_planks" if (x + z) % 2 else "minecraft:stripped_spruce_wood[axis=x]")
    for z in range(pz0, pz0 + 7):
        for (dx, y) in ((0, 1), (0, 2), (8, 1), (8, 2), (1, 3), (7, 3), (2, 4), (6, 4), (3, 5), (5, 5), (4, 6)):
            m.set(px0 + dx, y, z, "minecraft:white_wool" if y == 6 else "minecraft:red_wool")
    for (dx, y) in ((1, 1), (2, 1), (3, 1), (5, 1), (6, 1), (7, 1), (1, 2), (2, 2), (3, 2), (5, 2), (6, 2), (7, 2),
                    (2, 3), (3, 3), (4, 3), (5, 3), (6, 3), (3, 4), (4, 4), (5, 4), (4, 5)):
        m.set(px0 + dx, y, pz0, "minecraft:red_wool")
        if y >= 3:
            m.set(px0 + dx, y, pz0 + 6, "minecraft:red_wool")
    for y in range(1, 4):
        m.set(px0 + 4, y, pz0 + 7, DARK)
    m.set(px0 + 4, 4, pz0 + 7, "minecraft:red_banner[rotation=0]")
    # inside: map table, desk, chest, bed, lantern
    m.set(px0 + 2, 1, pz0 + 2, "minecraft:cartography_table")
    m.set(px0 + 3, 1, pz0 + 2, "minecraft:lectern[facing=south,has_book=false,powered=false]")
    m.set(px0 + 6, 1, pz0 + 1, "minecraft:chest[facing=south,type=single,waterlogged=false]")
    m.set(px0 + 7, 1, pz0 + 1, "minecraft:barrel[facing=up,open=false]")
    m.set(px0 + 6, 1, pz0 + 3, "minecraft:red_bed[facing=north,occupied=false,part=head]")
    m.set(px0 + 6, 1, pz0 + 4, "minecraft:red_bed[facing=north,occupied=false,part=foot]")
    m.set(px0 + 1, 1, pz0 + 4, "minecraft:crafting_table")
    m.set(px0 + 4, 5, pz0 + 3, d.lantern(True))

    # contubernia: leather tents in rows along the streets
    leather = "minecraft:brown_wool"
    for x0 in (C - 11, C + 7):
        tent(m, x0, C - 10, 4, leather)
        tent(m, x0, C - 6, 4, leather if x0 < C else "minecraft:white_wool")
    tent(m, C - 11, C + 3, 4, "minecraft:white_wool", door="north")
    tent(m, C - 11, C + 7, 4, leather, door="north")

    # kitchen (south-west corner of the streets): fire, kettle, stores
    kx, kz = C - 4, C + 5
    m.set(kx, 0, kz, "minecraft:stone")
    m.set(kx, 1, kz, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    m.set(kx - 1, 1, kz + 2, "minecraft:water_cauldron[level=3]")
    m.set(kx + 1, 1, kz + 2, "minecraft:barrel[facing=up,open=false]")
    m.set(kx, 1, kz + 3, "supplementaries:sack[open=false]")
    m.set(kx + 1, 1, kz + 3, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]")
    for (bx, bz, ax) in ((kx - 2, kz, "z"), (kx + 2, kz, "z")):
        m.set(bx, 1, bz, f"minecraft:stripped_oak_log[axis={ax}]")

    # armoury and horse lines (south-east)
    ax0, az0 = C + 4, C + 4
    m.set(ax0, 1, az0, "minecraft:smithing_table")
    m.set(ax0 + 1, 1, az0, "minecraft:grindstone[face=floor,facing=south]")
    m.set(ax0 + 2, 1, az0, "minecraft:anvil[facing=east]")
    m.set(ax0, 1, az0 + 1, "minecraft:barrel[facing=up,open=false]")
    for x in range(ax0 + 1, ax0 + 8):
        m.set(x, 1, az0 + 5, d.fence("spruce", east=x < ax0 + 7, west=x > ax0 + 1))
        if x % 2 == 0:
            m.set(x, 1, az0 + 6, "minecraft:hay_block[axis=y]")
    m.set(ax0 + 7, 1, az0 + 3, "minecraft:hay_block[axis=x]")
    m.set(ax0 + 7, 2, az0 + 3, "minecraft:hay_block[axis=z]")
    m.set(ax0 + 6, 1, az0 + 3, "minecraft:water_cauldron[level=3]")
    return m, (C, 1, C)


PIECES = {
    "castra_aestiva": castra_aestiva,
}
