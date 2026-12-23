"""Workshops, watch posts, small shrines and square centres of the later peoples, in the same materials as their
levelled houses (peoples_dacia/_illyria/_scythia.py).

    python3 tools/roma/peoples_crafts.py
"""
import math
import details as d
from peoples_parts import *
import peoples_dacia as D
import peoples_illyria as I
import peoples_scythia as S

SP, DO, CY = D.SP, D.DO, I.CY


def plot(w, dz, h=20):
    m = Model(w, h, dz)
    m.fill(0, 0, 0, w - 1, 0, dz - 1, GRASS)
    return m


# ------------------------------------------------------------------------------------------------------- Dacia

def granary():
    """Raised store on staddle stones, threshing floor and hay barn."""
    m = plot(17, 15)
    x0, z0, x1, z1, c = 2, 2, 10, 7, 6
    for x in range(x0, x1 + 1, 4):
        for z in (z0, z1):
            m.set(x, 0, z, MC + "polished_andesite"); m.set(x, 1, z, wall(MC + "andesite")); m.set(x, 2, z, sl(MC + "polished_andesite", "top"))
    m.fill(x0, 3, z0, x1, 3, z1, f"{SP}_planks")
    timber(m, x0, z0, x1, z1, 4, 6, D.POST, D.DAUB, D.BRACE, every=4); ring_beam(m, x0, z0, x1, z1, 7, D.BEAM)
    door(m, c, 4, z1); m.set(c, 6, z1, D.BEAM + "[axis=x]")
    top = roof(m, x0, z0, x1, z1, 8, D.THATCH, D.THATCH2, over=1, gable=lambda x, y, z: SU + "daub_frame", ridge=sl(D.THATCH2))
    for x in (x0 - 1, x1 + 1):
        finial(m, x, (z0 + z1) // 2 if (z1 - z0) % 2 == 0 else z0 + 2, SP)
    for x in range(c - 2, c + 3):                                      # loading platform with a stair
        for z in (z1 + 1, z1 + 2):
            m.set(x, 3, z, sl(SP, "top"))
        if x != c:
            m.set(x, 4, z1 + 2, fence(SP))
    for x in (c - 2, c + 2):
        for y in (1, 2):
            m.set(x, y, z1 + 2, log("spruce"))
        m.set(x, 4, z1 + 1, fence(SP))
    for i in range(3):
        m.set(c, 3 - i, z1 + 3 + i, st(SP, "north"))
        for q in range(1, 3 - i):
            m.set(c, q, z1 + 3 + i, log("spruce"))
    for x in range(x0 + 1, x1):
        put(m, x, 4, z0 + 1, [SU + "sack[open=false]", barrel(), MC + "hay_block[axis=y]", barrel("south")][x % 4])
        if x % 3 == 0:
            put(m, x, 5, z0 + 1, barrel("south"))
    for z in (4, 5):
        put(m, x0 + 1, 4, z, SU + "sack[open=false]"); put(m, x1 - 1, 4, z, pot())
    m.set(c, 7, 4, D.BEAM + "[axis=z]"); m.set(c, 6, 4, d.lantern()); m.set(c + 2, 6, z1 + 1, None)
    # threshing floor and open hay barn
    for x in range(11, 17):
        for z in range(8, 14):
            if math.hypot(x - 13.5, z - 10.5) < 3.2:
                m.set(x, 0, z, MC + "packed_mud" if math.hypot(x - 13.5, z - 10.5) < 2.5 else MC + "andesite")
    m.set(13, 1, 10, SU + "fodder[layers=5]"); m.set(14, 1, 10, SU + "fodder[layers=3]"); m.set(14, 1, 11, SU + "fodder[layers=2]")
    for x in (12, 16):
        for z in (2, 6):
            for y in (1, 2, 3):
                m.set(x, y, z, log("spruce"))
    hip(m, 12, 2, 16, 6, 4, D.THATCH, D.THATCH2, over=0)
    for x in (13, 14, 15):
        for z in (2, 3, 4):
            m.set(x, 1, z, MC + "hay_block[axis=x]"); m.set(x, 2, z, MC + "hay_block[axis=z]") if z < 4 else None
    ground(m, c - 1, 13, c + 1, 14, D.YARD); m.set(1, 1, 11, barrel()); m.set(2, 1, 11, barrel()); m.set(2, 1, 12, SU + "sack[open=false]")
    return m, (c, 1, 13)


def smithy():
    """Smith's house with an open forge hall, bloomery and charcoal store."""
    m = plot(17, 15)
    x0, z0, x1, z1 = 2, 2, 14, 7
    m.fill(x0, 0, z0, x1, 0, z1 + 3, MC + "andesite"); ground(m, x0, z1 + 1, x1, z1 + 5, [MC + "coarse_dirt", MC + "gravel", MC + "andesite"])
    masonry(m, x0, z0, 8, z1, 1, 1, D.STONES, MC + "polished_andesite"); timber(m, x0, z0, 8, z1, 2, 4, D.POST, D.DAUB, D.BRACE, every=3)
    ring_beam(m, x0, z0, x1, z1, 5, D.BEAM)
    door(m, 5, 1, z1); m.set(5, 3, z1, D.BEAM + "[axis=x]")
    window(m, 3, 3, z1, "south", SP); window(m, x0, 3, 4, "west", SP); window(m, 5, 3, z0, "north", SP)
    masonry(m, 9, z0, x1, z0, 1, 4, D.STONES); masonry(m, x1, z0, x1, 4, 1, 4, D.STONES)
    for x in (11, 14):
        for y in range(1, 5):
            m.set(x, y, z1, D.DARKPOST)
    top = roof(m, x0, z0, x1, z1, 6, DO, SP, over=1, gable=lambda x, y, z: SU + "daub_frame", ridge=sl(SP))
    for z in range(z0, z1 + 1):                                        # the wall between house and forge goes up to the roof
        for y in range(5, top + 1):
            if free(m, 8, y, z) and any(not free(m, 8, q, z) for q in range(y + 1, top + 2)):
                m.set(8, y, z, D.DAUB)
    # forge with a tall brick chimney
    for x in (10, 11, 12):
        m.set(x, 1, 3, MC + "bricks"); m.set(x, 2, 3, MC + "bricks" if x != 11 else campfire()); m.set(x, 0, 3, MC + "bricks")
        m.set(x, 4, 3, st(MC + "brick", "north", "top") if x == 11 else MC + "bricks"); m.set(x, 3, 3, wall(MC + "brick") if x != 11 else None)
    m.set(11, 1, 3, MC + "blast_furnace[facing=south,lit=true]"); m.set(11, 2, 3, MC + "magma_block")
    for y in range(4, top + 3):
        m.set(12, y, 3, MC + "bricks")
    m.set(12, top + 3, 3, campfire()); m.set(13, 1, 3, MC + "anvil[facing=east]"); m.set(11, 1, 5, MC + "anvil[facing=south]")
    m.set(9, 1, 3, MC + "water_cauldron[level=3]"); m.set(13, 1, 6, MC + "grindstone[face=floor,facing=south]"); m.set(9, 1, 5, MC + "smithing_table"); m.set(9, 1, 6, barrel())
    m.set(11, 5, 5, D.BEAM + "[axis=x]"); m.set(11, 4, 5, d.lantern())
    for z in (4, 6):
        shelf(m, 9, 3, z, "east")
    # living room
    bed(m, 3, 1, 3, "brown"); m.set(4, 1, 3, chest()); m.set(7, 1, 3, barrel()); m.set(7, 1, 6, SU + "sack[open=false]"); m.set(6, 1, 3, pot())
    m.set(5, 5, 5, D.BEAM + "[axis=z]"); m.set(5, 4, 5, d.lantern()); table(m, 7, 4, 1, SP, chairs=("west",)) if free(m, 7, 1, 4) else None
    # yard: charcoal, ore, bloomery
    for x in (1, 2, 3):
        for y in (1, 2):
            m.set(x, y, 11, log("spruce", "z"))
        m.set(x, 3, 11, sl(SP))
    for x, z, h in ((13, 11, 3), (12, 11, 1), (14, 11, 1), (13, 10, 1), (13, 12, 1)):
        for y in range(1, h + 1):
            m.set(x, y, z, MC + "mud_bricks")
    m.set(13, 1, 12, MC + "furnace[facing=south,lit=true]"); m.set(13, 4, 11, campfire())
    m.set(10, 1, 12, MC + "raw_iron_block"); m.set(9, 1, 12, MC + "coal_block"); m.set(9, 1, 11, MC + "coal_block"); m.set(9, 2, 11, sl(MC + "blackstone"))
    ground(m, 4, 12, 6, 14, D.YARD)
    return m, (5, 1, 13)


def dacian_tower():
    """Watch tower of the Dacian forts: masonry with timber lacing and brick courses, roofed fighting deck."""
    m = plot(13, 13, 26)
    D.corner_tower(m, 3, 3, 7, 14, "east", 1)
    for x in range(2, 11):
        for z in range(2, 11):
            if (x in (2, 10) or z in (2, 10)) and not (z == 10 and 5 <= x <= 7):
                f = "south" if z == 2 else "north" if z == 10 else "east" if x == 2 else "west"
                put(m, x, 1, z, st(MC + "andesite", f))
    m.fill(4, 6, 4, 8, 6, 8, f"{SP}_planks"); m.set(6, 6, 4, f"{MC}ladder[facing=south,waterlogged=false]")
    bed(m, 4, 7, 5, "brown"); m.set(8, 7, 5, chest("west")); m.set(8, 7, 8, MC + "fletching_table"); m.set(4, 7, 8, barrel()); m.set(6, 10, 6, d.lantern())
    m.set(4, 1, 8, MC + "hay_block[axis=y]"); m.set(8, 1, 5, barrel()); m.set(8, 1, 8, barrel()); m.set(6, 5, 6, d.lantern())
    ground(m, 5, 10, 7, 12, D.YARD)
    for s in (-1, 1):
        m.set(6 + 3 * s, 1, 12, MC + "polished_andesite"); m.set(6 + 3 * s, 2, 12, campfire())
    return m, (6, 1, 11)


def vineyard():
    """Vines on trellises between low walls, press and barrels."""
    m = plot(15, 13, 8)
    yard_wall(m, 0, 0, 14, 12, D.RUBBLE, sl(MC + "andesite"), gap={(6, 12), (7, 12), (8, 12)})
    for z in (2, 4, 6, 8):
        for x in range(2, 13):
            m.set(x, 0, z, MC + "coarse_dirt")
            if x in (2, 7, 12):
                m.set(x, 1, z, fence(SP)); m.set(x, 2, z, fence(SP))
            else:
                m.set(x, 1, z, fence(SP) if x % 3 == 0 else MC + "sweet_berry_bush[age=3]")
                m.set(x, 2, z, MC + "oak_leaves[distance=1,persistent=true,waterlogged=false]")
        for x in range(2, 13):
            m.set(x, 0, z + 1, MC + "dirt_path")
    m.set(2, 1, 10, barrel()); m.set(3, 1, 10, barrel()); m.set(2, 2, 10, barrel("south")); m.set(5, 1, 10, MC + "cauldron")
    table(m, 11, 10, 1, SP); m.set(12, 1, 11, SU + "urn")
    ground(m, 6, 10, 8, 12, D.YARD)
    return m, (7, 1, 11)


# ------------------------------------------------------------------------------------------------------ Illyria

def boatyard():
    """Fisher's house with a slipway: a lembus on the stocks, nets, smoking racks."""
    m = plot(19, 15)
    x0, z0, x1, z1 = 1, 2, 9, 7
    ground(m, x0, z0, x1, z1, I.PAVE); I.walls_box(m, x0, z0, x1, z1, 1, 4); I.portal(m, 5, z1)
    for x in (3, 7):
        window(m, x, 2, z1, "south", CY); window(m, x, 2, z0, "north", CY)
    window(m, x0, 2, 5, "west", CY)
    top = I.slab_roof(m, x0, z0, x1, z1, 5); I.chimney(m, 5, z0, top - 2, top)
    m.set(5, 1, 3, campfire()); bed(m, 2, 1, 3, "blue"); m.set(3, 1, 3, chest()); m.set(8, 1, 3, barrel()); m.set(7, 1, 3, MC + "smoker[facing=south,lit=true]")
    m.set(8, 1, 4, barrel()); m.set(8, 1, 6, pot()); m.set(2, 1, 6, MC + "composter[level=3]"); m.set(5, 4, 5, I.BEAM + "[axis=x]"); m.set(5, 3, 5, d.lantern())
    # boat on the stocks
    sx = 14
    ground(m, 11, 1, 17, 13, [MC + "gravel", MC + "sand", MC + "sand", MC + "coarse_dirt"])
    for z in (3, 6, 9):
        for x in range(sx - 2, sx + 3):
            m.set(x, 1, z, f"{NS}cypress_log[axis=x]")
    for z in range(2, 11):
        end = z in (2, 10)
        m.set(sx, 2, z, f"{CY}_planks")
        for s in (-1, 1):
            if not end:
                m.set(sx + s, 2, z, st(CY, "east" if s < 0 else "west", "top"))
                m.set(sx + 2 * s, 3, z, st(CY, "east" if s < 0 else "west", "top")) if 3 < z < 9 else m.set(sx + s, 3, z, f"{CY}_planks")
        if z in (4, 6, 8):
            for x in (sx - 1, sx, sx + 1):
                m.set(x, 3, z, sl(CY, "top"))
    for y, z, b in ((3, 2, f"{CY}_planks"), (4, 2, st(CY, "south")), (3, 1, st(CY, "south", "top")), (4, 1, fence(CY)), (3, 10, f"{CY}_planks"), (4, 10, st(CY, "north")), (3, 11, st(CY, "north", "top"))):
        m.set(sx, y, z, b)
    for x, z in ((11, 4), (17, 4), (11, 8), (17, 8)):
        for y in (1, 2, 3):
            m.set(x, y, z, fence(CY))
    m.set(11, 1, 6, MC + "crafting_table"); m.set(17, 1, 6, f"{CY}_planks"); m.set(17, 2, 6, sl(CY)); m.set(17, 1, 11, f"{NS}cypress_log[axis=z]"); m.set(17, 1, 10, f"{NS}cypress_log[axis=z]")
    # nets and fish racks
    for x in (1, 4):
        for y in (1, 2, 3):
            m.set(x, y, 11, fence(CY))
    for x in (2, 3):
        m.set(x, 3, 11, fence(CY)); m.set(x, 2, 11, MC + "cobweb"); m.set(x, 1, 11, MC + "cobweb")
    m.set(8, 1, 10, MC + "campfire[facing=south,lit=true,signal_fire=false,waterlogged=false]"); m.set(7, 1, 12, barrel()); m.set(8, 1, 12, MC + "dried_kelp_block"); m.set(9, 1, 12, barrel())
    ground(m, 4, 8, 6, 14, I.YARD)
    return m, (5, 1, 13)


def illyrian_watch():
    m = plot(13, 13, 24)
    cx, cz = I.tower(m, 3, 3, 9, 9, 13, (5, 9), 99)
    door(m, cx, 1, 9, "dark_oak"); m.set(cx, 3, 9, NS + "chiseled_travertine")
    I.beacon(m, cx, cz, 15); banner(m, cx, 11, 10, "blue", "south")
    I.jars(m, [(8, 4), (8, 5), (8, 8), (4, 8)]); bed(m, 7, 6, 5, "blue"); m.set(8, 6, 4, chest()); m.set(4, 6, 8, MC + "fletching_table"); m.set(8, 10, 4, barrel()); m.set(8, 10, 8, MC + "target")
    for y in (4, 8, 12):
        m.set(cx, y, cz, d.lantern())
    I.drystone(m, 0, 0, 12, 12, gap={(5, 12), (6, 12), (7, 12)})
    ground(m, 5, 10, 7, 12, I.YARD); m.set(2, 1, 11, MC + "hay_block[axis=y]")
    return m, (6, 1, 11)


def illyrian_shrine():
    """Small open sanctuary of the spring: basin before a niche, two olives, votive stones."""
    m = plot(15, 13)
    ground(m, 2, 2, 12, 11, I.PAVE)
    for x in range(3, 12):
        h = 6 - max(0, abs(x - 7) - 2)
        for y in range(1, h + 1):
            for z in (1, 2):
                m.set(x, y, z, mix(I.RUBBLE, x, y, z))
        m.set(x, h + 1, 2, sl(I.BRICK)); m.set(x, h + 1, 1, sl(I.BRICK))
    for x in (5, 9):
        m.set(x, 1, 3, MC + "chiseled_quartz_block")
        for y in (2, 3):
            m.set(x, y, 3, MC + "quartz_pillar[axis=y]")
        m.set(x, 4, 3, MC + "chiseled_quartz_block")
    for x in range(4, 11):
        m.set(x, 5, 3, NS + "polished_travertine"); m.set(x, 6, 3, st(NS + "polished_travertine", "east" if x < 7 else "west") if x != 7 else NS + "chiseled_travertine")
    m.set(7, 7, 3, sl(NS + "polished_travertine"))
    for x in (6, 7, 8):
        for y in (1, 2, 3, 4):
            m.set(x, y, 2, NS + "cyan_kaolin" if y > 1 else NS + "travertine_bricks")
    m.set(7, 2, 2, None); m.set(7, 3, 2, None); m.set(7, 2, 1, NS + "chiseled_travertine"); m.set(7, 3, 1, MC + "gold_block"); m.set(7, 2, 2, MC + "candle[candles=3,lit=true,waterlogged=false]")
    for x in range(5, 10):
        for z in range(4, 8):
            e = x in (5, 9) or z == 7
            m.set(x, 0, z, NS + "travertine_bricks" if e else MC + "water[level=0]")
            if e:
                m.set(x, 1, z, sl(I.BRICK))
    m.set(7, 1, 3, MC + "water_cauldron[level=3]")
    for x in (3, 11):
        m.set(x, 1, 8, NS + "travertine_bricks"); m.set(x, 2, 8, campfire()); m.set(x, 1, 5, NS + "chiseled_travertine"); m.set(x, 2, 5, wall(NS + "polished_travertine")); m.set(x, 3, 5, sl(NS + "polished_travertine"))
    I.olive(m, 2, 10); I.olive(m, 11, 11); m.set(9, 1, 9, SU + "urn"); m.set(5, 1, 9, pot())
    return m, (7, 1, 11)


def illyrian_cistern():
    """Square: covered well-house over the cistern with stone benches."""
    m = plot(11, 11, 10)
    ground(m, 0, 0, 10, 10, I.PAVE)
    for x in range(3, 8):
        for z in range(3, 8):
            e = x in (3, 7) or z in (3, 7)
            m.set(x, 0, z, NS + "travertine_bricks" if e else MC + "water[level=0]")
            if e:
                m.set(x, 1, z, sl(I.BRICK))
    for x in (3, 7):
        for z in (3, 7):
            m.set(x, 1, z, NS + "travertine_bricks")
            for y in (2, 3):
                m.set(x, y, z, wall(NS + "polished_travertine"))
            m.set(x, 4, z, NS + "travertine_bricks")
    ring_beam(m, 3, 3, 7, 7, 4, I.BEAM)
    hip(m, 3, 3, 7, 7, 5, I.SLAB, I.SLAB2, over=1)
    m.set(5, 4, 5, I.BEAM + "[axis=x]"); m.set(4, 4, 5, I.BEAM + "[axis=x]"); m.set(6, 4, 5, I.BEAM + "[axis=x]"); m.set(5, 3, 5, MC + "chain[axis=y,waterlogged=false]"); m.set(5, 2, 5, d.lantern())
    for z in (4, 5, 6):
        m.set(0, 1, z, st(I.BRICK, "west")); m.set(10, 1, z, st(I.BRICK, "east"))
    for x, z in ((0, 0), (10, 0), (0, 10), (10, 10)):
        m.set(x, 1, z, NS + "chiseled_travertine"); m.set(x, 2, z, d.lantern(False))
    m.set(2, 1, 1, pot()); m.set(8, 1, 1, SU + "urn")
    return m, (5, 1, 10)


# ------------------------------------------------------------------------------------------------------ Scythia

def wagon_camp():
    """Wagon of a family on the move: covered wagon, felt awning at its side, fire with a kettle, rail, washing on a line."""
    m = plot(11, 13, 10)
    ground(m, 1, 1, 9, 12, S.EARTH)
    for x, z in ((0, 0), (1, 3), (10, 0), (10, 12), (0, 7), (9, 1)):
        m.set(x, 0, z, GRASS); put(m, x, 1, z, MC + "short_grass")
    S.wagon(m, 3, 1, "white")
    for z in range(2, 7):                                                 # awning on two poles
        for x in (8, 9):
            m.set(x, 3 if x == 9 else 4, z, sl(S.chalk("red" if z % 2 else "orange"), "top" if x == 9 else "bottom"))
    for z in (2, 6):
        for y in (1, 2):
            m.set(9, y, z, fence(SP))
    m.set(8, 1, 3, MC + "red_carpet"); m.set(8, 1, 4, MC + "orange_carpet"); m.set(8, 1, 5, MC + "red_carpet"); m.set(9, 1, 3, barrel()); m.set(9, 1, 4, SU + "sack[open=false]"); m.set(9, 1, 5, pot())
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(2 + dx, 0, 10 + dz, MC + "cobblestone")
    m.set(2, 1, 10, campfire()); m.set(1, 1, 10, fence(SP)); m.set(3, 1, 10, fence(SP)); m.set(1, 2, 10, fence(SP)); m.set(3, 2, 10, fence(SP)); m.set(2, 3, 10, MC + "stripped_spruce_log[axis=x]"); m.set(2, 2, 10, MC + "cauldron")
    m.set(1, 3, 10, fence(SP)); m.set(3, 3, 10, fence(SP)); m.set(2, 1, 12, st(SP, "south")); m.set(0, 1, 11, log("spruce", "z")); m.set(0, 1, 12, log("spruce", "z"))
    S.hitching(m, 9, 8, 3, "z"); m.set(8, 1, 9, MC + "hay_block[axis=x]"); m.set(8, 1, 10, SU + "fodder[layers=4]")
    for z in (1, 6):                                                      # washing line
        for y in (1, 2, 3):
            m.set(1, y, z, fence(SP))
    for z in range(2, 6):
        m.set(1, 3, z, MC + "chain[axis=z,waterlogged=false]"); m.set(1, 2, z, tr(MC + ("birch" if z % 2 else "mangrove"), "east", "top", True)) if z != 4 else None
    return m, (5, 1, 11)


def horse_ring():
    """Horse ring with an open felt-roofed stable, tack rack, breaking post."""
    m = plot(21, 17, 12)
    c, oz = 10, 9
    for x in range(21):
        for z in range(17):
            r = math.hypot((x - c) / 9.4, (z - oz) / 7.2)
            if r <= 1:
                m.set(x, 0, z, mix(S.EARTH + [GRASS], x, 0, z))
                if r > 0.88:
                    if not (z > oz and abs(x - c) < 2):
                        m.set(x, 1, z, fence(SP) if (x + z) % 3 else log("spruce"))
                        if (x + z) % 3 == 0:
                            m.set(x, 2, z, fence(SP))
    for x in (c - 1, c, c + 1):
        for z in (15, 16):
            if m.get(x, 1, z) == AIR and z == 16:
                m.set(x, 1, z, f"{SP}_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
    for x in (c - 2, c + 2):
        for q in (1, 2, 3):
            m.set(x, q, 16, log("dark_oak"))
        m.set(x, 4, 16, MC + "skeleton_skull[powered=false,rotation=8]")
    # stable along the back
    for x in range(3, 18):
        for z in range(0, 4):
            m.set(x, 0, z, MC + "coarse_dirt"); m.set(x, 1, z, None); m.set(x, 2, z, None)
        m.set(x, 1, 0, f"{SP}_planks"); m.set(x, 2, 0, tr(SP, "south", "bottom", True)); m.set(x, 3, 0, f"{SP}_planks")
        k = S.chalk("red" if (x // 2) % 2 else "white")
        m.set(x, 4, 0, k); m.set(x, 4, 1, k); m.set(x, 4, 2, sl(k, "top")); m.set(x, 4, 3, sl(k)); m.set(x, 4, 4, sl(k))
        if (x - 3) % 4 == 2 and x < 17:
            m.set(x, 1, 1, MC + "hay_block[axis=x]"); m.set(x + 1, 1, 1, SU + "fodder[layers=5]")
    for x in range(3, 19, 4):
        px = min(x, 17)
        for q in (1, 2, 3):
            m.set(px, q, 3, log("spruce", stripped=True))
        m.set(px, 1, 1, fence(SP)); m.set(px, 1, 2, fence(SP))
    m.set(14, 1, 5, MC + "water_cauldron[level=3]"); m.set(15, 1, 5, MC + "water_cauldron[level=3]"); m.set(c, 3, 2, d.lantern())
    for q in (1, 2):
        m.set(c, q, oz, fence(DO))
    return m, (c, 1, 16)


def scythian_smith():
    """Smith's yurt with an open felt awning over the forge."""
    m = plot(17, 15, 14)
    S.yurt(m, 5, 5, 4, S.FINE); S.furnish(m, 5, 5, 4, 1, 3); S.rugs(m, 5, 5, 4)
    ground(m, 9, 2, 15, 10, [MC + "coarse_dirt", MC + "gravel", MC + "andesite", MC + "coarse_dirt"])
    for x, z in ((10, 2), (15, 2), (10, 8), (15, 8)):
        for q in (1, 2, 3):
            m.set(x, q, z, log("spruce", stripped=True))
    for x in range(10, 16):
        for z in range(1, 10):
            k = S.chalk("red" if z % 2 else "orange")
            m.set(x, 4 if 3 <= z <= 7 else 4, z, k if 3 <= z <= 7 else sl(k))
    for x in (12, 13):
        m.set(x, 4, 3, None); m.set(x, 4, 4, None)
    for x in (12, 13):
        m.set(x, 1, 2, MC + "blast_furnace[facing=south,lit=true]"); m.set(x, 2, 2, MC + "mud_bricks"); m.set(x, 0, 3, MC + "andesite")
    m.set(11, 1, 2, MC + "mud_bricks"); m.set(14, 1, 2, MC + "mud_bricks"); m.set(12, 3, 2, wall(MC + "mud_brick")); m.set(12, 1, 3, None)
    m.set(12, 1, 5, MC + "anvil[facing=east]"); m.set(14, 1, 4, MC + "water_cauldron[level=3]"); m.set(14, 1, 6, MC + "smithing_table"); m.set(14, 1, 7, MC + "grindstone[face=floor,facing=west]"); m.set(11, 1, 7, MC + "gold_block"); m.set(11, 1, 6, chest("east")); m.set(13, 3, 6, d.lantern())
    m.set(1, 1, 11, log("spruce", "z")); m.set(2, 1, 11, log("spruce", "z")); m.set(1, 2, 11, log("spruce", "z")); m.set(15, 1, 11, MC + "coal_block"); m.set(14, 1, 11, MC + "raw_gold_block")
    ground(m, 4, 10, 6, 14, S.EARTH); m.set(8, 1, 12, campfire())
    return m, (5, 1, 13)


def scythian_lookout():
    m = plot(13, 13, 20)
    for x, z in ((4, 4), (8, 4), (4, 8), (8, 8)):
        for y in range(1, 9):
            m.set(x, y, z, log("spruce"))
    for y in (3, 6):
        for i in (5, 6, 7):
            m.set(i, y, 4, MC + "stripped_spruce_log[axis=x]"); m.set(i, y, 8, MC + "stripped_spruce_log[axis=x]") if y == 6 else None
            m.set(4, y, i, MC + "stripped_spruce_log[axis=z]"); m.set(8, y, i, MC + "stripped_spruce_log[axis=z]")
    m.fill(3, 9, 3, 9, 9, 9, f"{SP}_planks")
    for x in range(3, 10):
        for z in range(3, 10):
            if x in (3, 9) or z in (3, 9):
                m.set(x, 10, z, MC + ("red_wool" if (x + z) % 2 else "yellow_wool") if (x + z) % 3 else fence(SP))
                m.set(x, 8, z, st(SP, "south" if z == 3 else "north" if z == 9 else "east" if x == 3 else "west", "top"))
    for x, z in ((3, 3), (9, 3), (3, 9), (9, 9)):
        for y in (10, 11, 12):
            m.set(x, y, z, fence(DO))
    for i in range(5):
        for x in range(2 + i, 11 - i):
            for z in range(2 + i, 11 - i):
                if x in (2 + i, 10 - i) or z in (2 + i, 10 - i):
                    k = S.chalk("red" if i % 2 == 0 else "white")
                    m.set(x, 13 + i // 2, z, sl(k) if i % 2 == 0 else sl(k, "top"))
    m.set(6, 15, 6, S.chalk("yellow")); m.set(6, 16, 6, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    for y in range(1, 10):
        m.set(6, y, 5, f"{MC}ladder[facing=south,waterlogged=false]")
        if y not in (3, 6):
            m.set(6, y, 4, f"{SP}_planks")
    m.set(6, 9, 4, f"{SP}_planks"); m.set(4, 10, 4, barrel()); m.set(8, 10, 4, MC + "fletching_table"); m.set(6, 12, 6, d.lantern()); m.set(8, 10, 8, MC + "target")
    m.set(6, 13, 6, S.chalk("yellow"))
    S.hitching(m, 1, 10, 3); m.set(2, 1, 11, MC + "hay_block[axis=x]"); m.set(10, 1, 10, campfire()); m.set(10, 0, 10, MC + "cobblestone"); m.set(11, 1, 11, log("spruce", "x")); ground(m, 5, 9, 7, 12, S.EARTH)
    return m, (6, 1, 11)


def scythian_altar():
    """Ares' altar as Herodotus tells it: a platform of brushwood with the iron sword on top, stone warriors round it."""
    m = plot(17, 17, 14)
    c = 8
    for x in range(17):
        for z in range(17):
            r = math.hypot(x - c, z - c)
            if r < 7.6:
                m.set(x, 0, z, mix(S.EARTH, x, 0, z))
    for i, h in enumerate((1, 2, 3)):
        a = 4 - i
        for x in range(c - a, c + a + 1):
            for z in range(c - a, c + a + 1):
                m.set(x, h, z, MC + f"spruce_log[axis={'x' if (z + i) % 2 else 'z'}]" if (x + z) % 5 else MC + "mangrove_roots[waterlogged=false]")
    for i in range(3):
        for x in (c - 1, c, c + 1):
            m.set(x, 1 + i, c + 5 - i, st(SP, "north"))
    m.fill(c - 1, 4, c - 1, c + 1, 4, c + 1, MC + "polished_andesite")
    m.set(c, 4, c + 1, st(MC + "polished_andesite", "north")); m.set(c, 5, c, MC + "chiseled_stone_bricks"); m.set(c, 6, c, MC + "iron_block"); m.set(c, 7, c, MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]"); m.set(c - 1, 7, c, MC + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=false]"); m.set(c + 1, 7, c, MC + "iron_bars[east=false,north=false,south=false,waterlogged=false,west=true]"); m.set(c, 8, c, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    for s in (-1, 1):
        m.set(c + 2 * s, 4, c - 2, campfire()); m.set(c + 2 * s, 4, c + 2, campfire())
    for i in range(8):
        a = math.pi * (i + 0.5) / 4
        S.stele(m, c + round(math.cos(a) * 7), c + round(math.sin(a) * 7), 1, False)
    for s in (-1, 1):
        S.standard(m, c + 6 * s, 15, 6)
    ground(m, c - 1, 14, c + 1, 16, S.EARTH)
    return m, (c, 1, 15)


def scythian_fire():
    """Square: great fire with log seats, kettle and horse-tail standards."""
    m = plot(11, 11, 12)
    c = 5
    for x in range(11):
        for z in range(11):
            r = math.hypot(x - c, z - c)
            if r <= 5.2:
                m.set(x, 0, z, mix(S.EARTH, x, 0, z) if r > 1.6 else MC + "cobblestone")
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(c + dx, 1, c + dz, campfire() if dx == dz == 0 else sl(MC + "cobblestone") if dx and dz else MC + "stripped_spruce_log[axis=" + ("x" if dx else "z") + "]")
    for s in (-1, 1):
        for q in (1, 2, 3):
            m.set(c + 2 * s, q, c, fence(DO))
        m.set(c + s, 3, c, fence(DO))
    m.set(c, 3, c, fence(DO))
    for k in (-1, 0, 1):
        m.set(c - 4, 1, c + k, log("spruce", "z", True)); m.set(c + 4, 1, c + k, log("spruce", "z", True)); m.set(c + k, 1, c - 4, log("spruce", "x", True))
    for x, z in ((1, 1), (9, 1), (1, 9), (9, 9)):
        S.standard(m, x, z, 5, banner_=False); banner(m, x, 5, z + 1, "red", "south")
    m.set(2, 1, 2, barrel()); m.set(8, 1, 2, SU + "sack[open=false]")
    return m, (c, 1, 10)


# -------------------------------------------------------------------------------------------------------- fillers

def orchard():
    """Bee garden on two low terraces: fruit trees between drystone, straw hives on a shelf, flowers in rows, a bench by the gate."""
    m = plot(13, 11, 10)
    for x in range(13):
        for z in range(11):
            e = x in (0, 12) or z in (0, 10)
            if abs(x - 6) < 2 and z > 4:
                m.set(x, 0, z, mix(D.YARD, x, 0, z))
            if e and not (z == 10 and abs(x - 6) < 2):
                m.set(x, 1, z, mix(D.RUBBLE, x, 1, z)); m.set(x, 2, z, sl(MC + "andesite") if (x + z) % 3 else None)
    for x in range(1, 12):
        for z in (1, 2, 3, 4):
            m.set(x, 1, z, GRASS if z < 4 else mix(D.RUBBLE, x, 1, z))
    for x in (5, 6, 7):
        m.set(x, 1, 4, st(MC + "andesite", "north"))
    for x, z, y0 in ((2, 2, 2), (10, 2, 2), (2, 7, 1), (10, 7, 1)):
        m.set(x, y0 - 1, z, MC + "coarse_dirt")
        for y in range(y0, y0 + 3):
            m.set(x, y, z, log("oak"))
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                for y, r in ((2, 1.6), (3, 2.3), (4, 1.6), (5, 0.5)):
                    if math.hypot(dx, dz) <= r and 0 <= x + dx < 13 and 0 <= z + dz < 11 and (y != 2 or math.hypot(dx, dz) > 0):
                        put(m, x + dx, y0 + y, z + dz, MC + ("flowering_azalea" if (dx * 3 + dz + x) % 3 == 0 else "oak") + "_leaves[distance=1,persistent=true,waterlogged=false]")
    for x in range(4, 9):                                                 # hives under a little roof
        m.set(x, 2, 1, f"{SP}_planks" if x in (4, 8) else sl(SP, "top")); m.set(x, 4, 1, sl(D.THATCH2)); m.set(x, 4, 2, sl(D.THATCH2)); m.set(x, 3, 1, MC + "bee_nest[facing=south,honey_level=%d]" % (x % 5) if x not in (4, 8) else log("spruce"))
    for x in (4, 8):
        m.set(x, 2, 2, fence(SP)); m.set(x, 3, 2, fence(SP))
    for x in (4, 5, 7, 8):
        m.set(x, 2, 3, MC + ("cornflower", "allium", "oxeye_daisy", "cornflower")[x % 4])
    for z in (5, 6, 8):
        for x in (4, 8):
            m.set(x, 1, z, MC + ("allium", "cornflower", "lily_of_the_valley")[(x + z) % 3])
    m.set(3, 1, 9, st(SP, "south")); m.set(4, 1, 9, st(SP, "south")); m.set(8, 1, 9, barrel()); m.set(9, 1, 9, pot()); m.set(11, 1, 9, SU + "sack[open=false]")
    for x in (4, 8):
        for y in (1, 2, 3):
            m.set(x, y, 10, D.POST)
    for x in range(4, 9):
        m.set(x, 4, 10, D.BEAM + "[axis=x]")
    m.set(6, 3, 10, d.lantern())
    return m, (6, 1, 9)


def olive_grove():
    """Terrace with olives, a press and oil jars."""
    m = plot(15, 11, 9)
    I.drystone(m, 0, 0, 14, 0); I.drystone(m, 0, 0, 0, 10); I.drystone(m, 14, 0, 14, 10)
    for x, z in ((3, 3), (10, 3), (3, 8)):
        I.olive(m, x, z)
    ground(m, 9, 6, 12, 9, I.PAVE)
    m.set(10, 1, 7, NS + "polished_travertine"); m.set(10, 2, 7, wall(I.BRICK)); m.set(11, 1, 7, MC + "cauldron"); m.set(9, 1, 7, sl(I.BRICK))
    I.jars(m, [(12, 7), (12, 8), (12, 9), (9, 9)])
    return m, (7, 1, 9)


def hide_racks():
    """Tanner's yard: racks with hides and strips of meat under a felt awning, soaking vats, the scraping beam, a smoking fire."""
    m = plot(11, 9, 8)
    ground(m, 1, 1, 9, 8, S.EARTH)
    for x, z in ((0, 3), (10, 2), (10, 7), (0, 8)):
        put(m, x, 1, z, MC + "short_grass")
    S.rack(m, 1, 1); S.rack(m, 1, 3)
    for x in (6, 9):                                                      # awning over the vats
        for z in (1, 4):
            for y in (1, 2, 3):
                m.set(x, y, z, S.POST)
    for x in range(5, 11):
        for z in range(0, 6):
            m.set(x, 4, z, sl(S.chalk("red" if x % 2 else "white")))
    for x, b in ((6, MC + "water_cauldron[level=3]"), (7, MC + "cauldron"), (8, MC + "water_cauldron[level=2]")):
        m.set(x, 1, 2 if x != 6 else 3, b)
    m.set(8, 1, 1, barrel()); m.set(7, 1, 1, MC + "brown_wool"); m.set(7, 2, 1, MC + "white_carpet"); m.set(9, 1, 3, MC + "loom[facing=west]"); m.set(9, 1, 2, pot())
    m.set(4, 1, 6, st(SP, "west")); m.set(5, 1, 6, sl(SP, "top")); m.set(5, 2, 6, MC + "brown_carpet")    # scraping beam with a hide on it
    for dx in (-1, 0, 1):
        for dz in (-1, 0):
            m.set(8 + dx, 0, 7 + dz, MC + "cobblestone")
    m.set(8, 1, 7, campfire()); m.set(7, 1, 7, fence(SP)); m.set(9, 1, 7, fence(SP)); m.set(7, 2, 7, fence(SP)); m.set(9, 2, 7, fence(SP)); m.set(8, 3, 7, MC + "stripped_spruce_log[axis=x]"); m.set(7, 3, 7, fence(SP)); m.set(9, 3, 7, fence(SP)); m.set(8, 2, 7, MC + "chain[axis=y,waterlogged=false]")
    m.set(1, 1, 7, MC + "hay_block[axis=x]"); m.set(2, 1, 7, MC + "hay_block[axis=x]"); m.set(1, 2, 7, MC + "hay_block[axis=z]"); m.set(3, 1, 7, SU + "fodder[layers=5]"); m.set(1, 1, 6, SU + "sack[open=false]"); m.set(10, 1, 6, log("spruce", "z")); m.set(10, 1, 5, log("spruce", "z"))
    return m, (5, 1, 7)


def stone_warriors():
    """Stone warriors on a grave mound inside a ring of slabs: the old man with his cup in the middle, his sons beside him, offerings."""
    m = plot(9, 9, 9)
    for x in range(9):
        for z in range(9):
            r = math.hypot(x - 4, z - 3.5)
            if r < 3.4:
                m.set(x, 1, z, GRASS if (x * 3 + z) % 5 else MC + "coarse_dirt")
                if r < 2.0:
                    m.set(x, 2, z, GRASS)
            elif r < 4.6 and z < 8:
                m.set(x, 0, z, MC + "gravel")
                if (x + z) % 2:
                    m.set(x, 1, z, mix(S.STONES, x, 1, z)); m.set(x, 2, z, sl(MC + "andesite")) if (x * z) % 3 == 0 else None
    for x in (3, 4, 5):
        m.set(x, 1, 7, None); m.set(x, 0, 7, MC + "polished_andesite"); m.set(x, 0, 8, mix(S.EARTH, x, 0, 8)); m.set(x, 1, 6, st(MC + "andesite", "north"))
    S.stele(m, 4, 3, 3, True); S.stele(m, 2, 4, 2, False); S.stele(m, 6, 4, 2, False)
    for x in (2, 6):
        m.set(x, 1, 7, None)
    m.set(4, 2, 5, sl(MC + "polished_andesite")); m.set(1, 1, 8, MC + "polished_andesite"); m.set(1, 2, 8, campfire()); m.set(7, 1, 8, MC + "polished_andesite"); m.set(7, 2, 8, campfire())
    m.set(3, 2, 5, MC + "candle[candles=2,lit=true,waterlogged=false]"); m.set(5, 2, 5, pot()); m.set(0, 1, 0, MC + "short_grass"); m.set(8, 1, 0, MC + "fern"); m.set(0, 1, 8, MC + "short_grass")
    return m, (4, 1, 8)


ALL = {
    "thracia": {"granary": granary, "smithy": smithy, "tower": dacian_tower, "vineyard": vineyard, "orchard": orchard},
    "illyria": {"fisher": boatyard, "watchtower": illyrian_watch, "shrine": illyrian_shrine, "cistern": illyrian_cistern, "olive_grove": olive_grove},
    "scythia": {"wagon": wagon_camp, "corral": horse_ring, "smith": scythian_smith, "lookout": scythian_lookout, "sword_altar": scythian_altar, "fire": scythian_fire,
                "hide_racks": hide_racks, "stone_warriors": stone_warriors},
}

if __name__ == "__main__":
    for base, pieces in ALL.items():
        write(pieces, base)
