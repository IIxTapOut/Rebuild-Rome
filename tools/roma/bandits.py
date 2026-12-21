"""Bandit camp blueprint (not part of the Roma pack): rough palisade, tents, campfire, lookout, loot chests.
Written to blueprints/rebuildrome/bandits/ by gen_roma.py. Centre of the camp = anchor."""
from voxel import Model, stairs, slab
import details as d

LOG = "minecraft:stripped_spruce_log[axis=y]"
DARK = "minecraft:spruce_log[axis=y]"
AIR = "minecraft:air"


def tent(m, x0, z0, length, wool, door="south"):
    """A-frame tent 5 wide along z: wool roof, poles, bedroll inside, open end facing `door`."""
    for z in range(z0, z0 + length):
        for (dx, y) in ((0, 1), (4, 1), (1, 2), (3, 2), (2, 3)):
            m.set(x0 + dx, y, z, wool)
        m.set(x0 + 2, 0, z, "minecraft:coarse_dirt")
    back = z0 if door == "south" else z0 + length - 1
    for (dx, y) in ((1, 1), (2, 1), (3, 1), (2, 2)):
        m.set(x0 + dx, y, back, wool)
    front = z0 + length - 1 if door == "south" else z0
    m.set(x0 + 2, 4, front, d.fence("spruce"))
    m.set(x0 + 2, 4, back, d.fence("spruce"))
    m.set(x0 + 1, 1, front - (1 if door == "south" else -1) * (length - 2),
          "minecraft:white_bed[facing=" + ("north" if door == "south" else "south") + ",occupied=false,part=head]")
    m.set(x0 + 1, 1, front - (1 if door == "south" else -1) * (length - 3),
          "minecraft:white_bed[facing=" + ("north" if door == "south" else "south") + ",occupied=false,part=foot]")


def castra_latronum():
    S = 27
    c = S // 2
    m = Model(S, 12, S)
    import math
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r <= 11.5:
                m.set(x, 0, z, "minecraft:coarse_dirt" if (x * 7 + z * 3) % 5 else "minecraft:dirt_path")
            # palisade ring with two gaps (south and north-east)
            if 11.5 < r <= 12.5:
                ang = math.degrees(math.atan2(z - c, x - c)) % 360
                if 80 <= ang <= 100 or 300 <= ang <= 312:
                    m.set(x, 0, z, "minecraft:dirt_path")
                    continue
                h = 3 + (x + z) % 2
                for y in range(1, h + 1):
                    m.set(x, y, z, LOG if (x + z) % 3 else DARK)
                m.set(x, h + 1, z, d.fence("spruce"))
    # campfire ring with log benches in the middle
    m.set(c, 0, c, "minecraft:stone")
    m.set(c, 1, c, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for (dx, dz, ax) in ((-2, 0, "z"), (2, 0, "z"), (0, -2, "x"), (0, 2, "x")):
        m.set(c + dx, 1, c + dz, f"minecraft:stripped_oak_log[axis={ax}]")
    m.set(c + 1, 1, c + 1, "minecraft:smoker[facing=north,lit=false]")
    # tents
    tent(m, c - 9, c - 8, 6, "minecraft:brown_wool")
    tent(m, c + 4, c - 8, 6, "minecraft:green_wool")
    tent(m, c - 9, c + 3, 5, "minecraft:gray_wool", door="north")
    # leader's tent (bigger, red) with the loot chest
    lx, lz = c + 4, c + 3
    tent(m, lx, lz, 6, "minecraft:red_wool", door="north")
    m.set(lx + 3, 1, lz + 4, "minecraft:chest[facing=west,type=single,waterlogged=false]")
    m.set(lx + 2, 1, lz + 5, "minecraft:barrel[facing=up,open=false]")
    m.set(lx + 3, 1, lz + 2, "supplementaries:sack[open=false]")
    # store: barrels, sacks, stolen amphorae, second chest
    for (x, z, st) in ((c - 3, c - 9, "minecraft:barrel[facing=up,open=false]"), (c - 2, c - 9, "supplementaries:sack[open=false]"),
                       (c - 1, c - 9, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]"),
                       (c + 1, c - 9, "minecraft:chest[facing=south,type=single,waterlogged=false]"),
                       (c + 2, c - 9, "minecraft:hay_block[axis=y]"), (c - 3, c - 8, "minecraft:grindstone[face=floor,facing=south]")):
        m.set(x, 1, z, st)
    # cage with a captive's remains, weapon corner
    m.set(c - 6, 1, c, "supplementaries:cage")
    m.set(c - 6, 1, c + 1, "minecraft:bone_block[axis=y]")
    m.set(c + 7, 1, c - 1, "minecraft:smithing_table")
    # lookout platform in the north-west
    ox, oz = c - 7, c - 2
    for (x, z) in ((ox, oz), (ox + 2, oz), (ox, oz + 2), (ox + 2, oz + 2)):
        for y in range(1, 6):
            m.set(x, y, z, DARK)
    for x in range(ox - 1, ox + 4):
        for z in range(oz - 1, oz + 4):
            m.set(x, 6, z, slab("spruce"))
            if x in (ox - 1, ox + 3) or z in (oz - 1, oz + 3):
                m.set(x, 7, z, d.fence("spruce", east=x < ox + 3 and z in (oz - 1, oz + 3), west=x > ox - 1 and z in (oz - 1, oz + 3),
                                       north=z > oz - 1 and x in (ox - 1, ox + 3), south=z < oz + 3 and x in (ox - 1, ox + 3)))
    for y in range(1, 7):
        m.set(ox + 1, y, oz + 3, "minecraft:ladder[facing=south,waterlogged=false]")
    m.set(ox + 1, 7, oz + 3, AIR)
    m.set(ox + 1, 8, oz + 1, d.lantern(False))
    # black banners at the gate, skulls on stakes
    for x in (c - 2, c + 2):
        m.set(x, 1, S - 2, d.fence("spruce")); m.set(x, 2, S - 2, d.fence("spruce"))
        m.set(x, 3, S - 2, "minecraft:black_banner[rotation=0]")
    m.set(c, 1, S - 4, d.fence("spruce")); m.set(c, 2, S - 4, "minecraft:skeleton_skull[rotation=8]")
    return m, (c, 1, c)


PIECES = {
    "castra_latronum": castra_latronum,
}
