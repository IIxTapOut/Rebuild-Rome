"""Squares, fountains and small parks of the player's city (docs/systeme/stadtplaner.md, "Zierplätze").

    python3 tools/roma/squares.py

Written to src/main/resources/blueprints/rebuildrome/roma/horti/. The city lays them out by itself together with the
streets, nobody has to pay or build them. Entrance south (+z), anchor = front centre on the ground, y = 0 ground layer.

Every piece carries *spots* for the townspeople (city/life): places to sit, to fetch water, to look at something, to
trade, to pray, to play. They are saved in the blueprint (optional_data.rebuildrome.spots) as {kind, x, y, z, yaw};
y = the block the feet are in (benches: the bench itself), yaw = the way one looks there.
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, stairs, slab, AIR
import details as d
import ornament as o
from urbs import (MC, SU, MARBLE, QUARTZ, STONE, PORPHYRY, GRANITE, GOLD, GRASS, WATER, STATUE, RED, OCHRE, BLACK, JAR, SACK, URN, BARREL, POT,
                  put, sconce, awning, mosaic)

NS = "natures_spirit:"
TRAV, TILES, BRICKS, CHIS = NS + "polished_travertine", NS + "travertine_tiles", NS + "travertine_bricks", NS + "chiseled_travertine"
LEAVES = "[distance=1,persistent=true,waterlogged=false]"
OAK, AZALEA, OLIVE, CYP = MC + "oak_leaves" + LEAVES, MC + "flowering_azalea_leaves" + LEAVES, NS + "olive_leaves" + LEAVES, NS + "cypress_leaves" + LEAVES
BOX = MC + "azalea_leaves" + LEAVES                                        # clipped box hedge
YAW = {"south": 0, "west": 90, "north": 180, "east": 270}
SIT, WET, VIEW, SELL, BUY, PRAY, PLAY, TALK = range(8)
KINDS = ("sit", "water", "view", "sell", "buy", "pray", "play", "talk")


def new(w, h, dz):
    m = Model(w, h, dz)
    m.spots = []
    return m


def spot(m, kind, x, y, z, look):
    m.spots.append((kind, x, y, z, YAW[look] if isinstance(look, str) else int(look) % 360))


def toward(x, z, tx, tz):
    return round(math.degrees(math.atan2(-(tx - x), tz - z))) % 360


def nst(block, facing, half="bottom", shape="straight"):
    return f"{NS}{block}_stairs[facing={facing},half={half},shape={shape},waterlogged=false]"


def nsl(block, typ="bottom"):
    return f"{NS}{block}_slab[type={typ},waterlogged=false]"


def bench(m, cells, look, block="smooth_quartz", ends=True):
    """Marble bench along `cells` [(x, z), …]; people sit on it and look towards `look`."""
    for x, z in cells:
        m.set(x, 1, z, stairs(block, d.OPP[look]))
        spot(m, SIT, x, 1, z, look)


def lamp(m, x, z, h=3):
    """Bronze candelabrum: slim post with a lantern."""
    m.set(x, 1, z, MC + "chiseled_quartz_block")
    for y in range(2, h + 1):
        m.set(x, y, z, o.post("up", "turned", MC + "smooth_quartz"))
    m.set(x, h + 1, z, d.lantern(False))


def paving(m, x0, z0, x1, z1, field=TRAV, second=TILES, border=GRANITE, step=4):
    """Travertine flags in panels with a darker frame."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            e = min(x - x0, x1 - x, z - z0, z1 - z)
            line = (x - x0) % step == 0 or (z - z0) % step == 0
            m.set(x, 0, z, border if e == 0 else BRICKS if line else (field if ((x - x0) // step + (z - z0) // step) % 2 else second))


def crown(m, cx, y, cz, rx, ry, leaf, flowering=None):
    """Rounded, slightly ragged tree crown."""
    for dx in range(-rx, rx + 1):
        for dz in range(-rx, rx + 1):
            for dy in range(-ry, ry + 1):
                q = (dx * dx + dz * dz) / (rx + 0.35) ** 2 + dy * dy / (ry + 0.35) ** 2
                h = ((cx + dx) * 7349 ^ (cz + dz) * 9127 ^ (y + dy) * 3571) % 97
                if q > 1 or q > 0.8 and h % 3 == 0:
                    continue
                put(m, cx + dx, y + dy, cz + dz, flowering if flowering and h % 6 == 0 else leaf)


def plane_tree(m, x, z, h=5, r=3):
    """Shade tree (plane): trunk with two branches, wide crown."""
    m.set(x, 0, z, MC + "rooted_dirt")
    for y in range(1, h + 1):
        m.set(x, y, z, MC + "oak_log[axis=y]")
    m.set(x + 1, h, z, MC + "oak_log[axis=x]"); m.set(x, h, z - 1, MC + "oak_log[axis=z]")
    crown(m, x, h + 1, z, r, 2, OAK)


def olive_tree(m, x, z, h=3):
    m.set(x, 0, z, MC + "coarse_dirt")
    for y in range(1, h + 1):
        m.set(x, y, z, NS + "olive_log[axis=y]")
    crown(m, x, h + 1, z, 2, 1, OLIVE)


def cypress(m, x, z, h=7):
    """Slender column of leaves; at the edge of a plot it has no sides to spare, so the trunk only shows at the foot."""
    m.set(x, 0, z, GRASS)
    m.set(x, 1, z, NS + "cypress_log[axis=y]")
    for y in range(2, h + 2):
        m.set(x, y, z, CYP)
    if 0 < x < m.sx - 1 and 0 < z < m.sz - 1:
        for y in range(2, h - 1):
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                put(m, x + dx, y, z + dz, CYP)


def bed(m, cells, plants):
    for i, (x, z) in enumerate(sorted(cells)):
        m.set(x, 0, z, GRASS)
        p = plants[((x * 31 + z * 17) ^ (x * z)) % len(plants)]
        if p.endswith("|2"):                                               # two blocks high
            m.set(x, 1, z, p[:-2] + "[half=lower]"); m.set(x, 2, z, p[:-2] + "[half=upper]")
        elif p:
            m.set(x, 1, z, p)


ROSES = [MC + "rose_bush|2", MC + "poppy", MC + "red_tulip", MC + "peony|2"]
MIXED = [NS + "lavender|2", MC + "allium", MC + "oxeye_daisy", MC + "cornflower", MC + "short_grass", MC + "pink_tulip"]
BLUE = [MC + "cornflower", MC + "allium", MC + "azure_bluet", MC + "lily_of_the_valley"]


def mushroom(m, cx, cz, y0, bowls):
    """Tiers of a fountain: from the topmost bowl real water runs over each rim into the one below.
    bowls = [(radius, y), …] from bottom to top; the lowest one falls into the basin."""
    top = bowls[-1][1]
    for y in range(y0, top + 1):
        m.set(cx, y, cz, o.pillar("pillar_column", QUARTZ, "blockypillar"))
    for r, y in bowls:
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if math.hypot(dx, dz) <= r + 0.45:
                    m.set(cx + dx, y, cz + dz, MARBLE if (dx or dz) else CHIS)
        for dx, dz, f in ((r, 0, "west"), (-r, 0, "east"), (0, r, "north"), (0, -r, "south")):          # moulding under the rim
            put(m, cx + dx, y - 1, cz + dz, stairs("quartz", f, "top"))
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m.set(cx + dx, top + 1, cz + dz, WATER)


def basin(m, cx, cz, r, y=1, rim="smooth_quartz", floor=MARBLE):
    """Octagonal basin, water up to the rim (a slab keeps it in). Returns the cells of the rim."""
    edge = []
    for dx in range(-r, r + 1):
        for dz in range(-r, r + 1):
            if abs(dx) + abs(dz) > r + r // 2 + 1:
                continue
            out = max(abs(dx), abs(dz)) == r or abs(dx) + abs(dz) == r + r // 2 + 1 or abs(dx) + abs(dz) == r + r // 2 + 1
            m.set(cx + dx, y - 1, cz + dz, floor)
            if out:
                m.set(cx + dx, y, cz + dz, QUARTZ if (abs(dx) == abs(dz)) else slab(rim, "double"))
                edge.append((cx + dx, cz + dz))
            else:
                m.set(cx + dx, y, cz + dz, WATER)
    return edge


# ================================================================================================= fountains


def lacus():
    """Street fountain as on every corner of Pompeii: trough of travertine, pillar with a spout, a bench under an olive tree."""
    m = new(9, 9, 9)
    paving(m, 0, 0, 8, 8, step=4)
    for x in range(2, 7):                                                  # trough
        for z in range(2, 5):
            rim = x in (2, 6) or z in (2, 4)
            m.set(x, 0, z, BRICKS)
            m.set(x, 1, z, BRICKS if rim else WATER)
    for x in range(2, 7):
        m.set(x, 2, 2, nsl("polished_travertine") if x != 4 else CHIS)
    m.set(4, 3, 2, CHIS); m.set(4, 4, 2, nsl("polished_travertine"))
    m.set(4, 2, 3, SU + "faucet[enabled=false,extended_signal=false,facing=south,has_jar=false,has_water=true,light_level=0,powered=false]")
    m.set(2, 2, 4, URN); m.set(6, 2, 3, JAR)
    for x, z, look in ((3, 5, "north"), (5, 5, "north"), (1, 3, "east"), (7, 3, "west")):
        spot(m, WET, x, 1, z, look)
    bench(m, [(1, 6), (1, 7)], "east", "polished_andesite"); bench(m, [(7, 6), (7, 7)], "west", "polished_andesite")
    cypress(m, 0, 0, 6); cypress(m, 8, 0, 6)
    lamp(m, 0, 8, 3)
    m.set(8, 1, 8, POT)
    spot(m, TALK, 4, 1, 7, "north")
    return m, (4, 1, 8)


def area_fontis():
    """The great fountain: octagonal basin with two bowls one above the other, statues in the water, benches and trees around."""
    S = 21
    m = new(S, 14, S)
    c = S // 2
    paving(m, 0, 0, S - 1, S - 1, step=5)
    for x in range(S):
        for z in range(S):
            q = math.hypot(x - c, z - c)
            if q < 9.4:
                a = math.degrees(math.atan2(z - c, x - c)) % 45
                m.set(x, 0, z, PORPHYRY if 7.6 < q < 8.5 else (TILES if a < 22.5 else TRAV) if q >= 8.5 else TRAV if (x + z) % 2 else MC + "smooth_sandstone")
    edge = basin(m, c, c, 5)
    for x, z in edge:                                                      # a step around the basin to sit on, open where one fetches water
        for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
            a, b = x + dx, z + dz
            if m.get(a, 1, b) == AIR and abs(a - c) + abs(b - c) <= 9 and a != c and b != c:
                m.set(a, 1, b, nst("polished_travertine", f))
                if abs(a - c) == 6 and abs(b - c) == 2 or abs(b - c) == 6 and abs(a - c) == 2:
                    spot(m, SIT, a, 1, b, d.OPP[f])
    mushroom(m, c, c, 1, [(2, 4), (1, 7)])
    m.set(c, 8, c, MC + "chiseled_quartz_block"); m.set(c, 9, c, STATUE.format("south"))
    for dx, dz, f in ((3, 3, "south"), (-3, 3, "south"), (3, -3, "north"), (-3, -3, "north")):       # river gods in the corners
        m.set(c + dx, 1, c + dz, QUARTZ); m.set(c + dx, 2, c + dz, STATUE.format(f))
    for k, (dx, dz, look) in enumerate(((0, 6, "north"), (0, -6, "south"), (6, 0, "west"), (-6, 0, "east"))):   # way to the water, one step up
        spot(m, WET, c + dx, 1, c + dz, look)
        spot(m, VIEW, c + dx * 4 // 3 + (dz and 2), 1, c + dz * 4 // 3 + (dx and 2), look)
    for sx in (0, 1):
        for sz in (0, 1):
            tx, tz = (2 if sx == 0 else S - 3), (2 if sz == 0 else S - 3)
            for dx in (-1, 0, 1):                                          # planted corner with a shade tree
                for dz in (-1, 0, 1):
                    m.set(tx + dx, 0, tz + dz, GRASS)
                    if dx or dz:
                        m.set(tx + dx, 1, tz + dz, [BOX, MC + "lily_of_the_valley", MC + "pink_tulip"][(dx + dz * 3) % 3])
            plane_tree(m, tx, tz, 5, 2)
            lx, lz = "east" if sx == 0 else "west", "south" if sz == 0 else "north"
            bench(m, [(tx + (2 if sx == 0 else -2) * 1, tz + k) for k in (0,)], lx)
            bench(m, [(tx + k, tz + (2 if sz == 0 else -2)) for k in (0,)], lz)
    for x, z in ((7, 0), (13, 0), (7, S - 1), (13, S - 1), (0, 7), (0, 13), (S - 1, 7), (S - 1, 13)):
        lamp(m, x, z, 3)
    for x, z in ((c, 2), (2, c), (S - 3, c)):
        spot(m, TALK, x, 1, z, "south")
    spot(m, PLAY, c, 1, S - 3, "north")
    spot(m, TALK, c - 3, 1, S - 2, "north")
    return m, (c, 1, S - 1)


def nymphaeum():
    """Show front of an aqueduct: two storeys of niches with coloured columns and statues, water falling from the middle one
    into a long basin."""
    W, D = 23, 15
    m = new(W, 18, D)
    c = W // 2
    paving(m, 0, 0, W - 1, D - 1, step=4)
    mosaic(m, c - 4, 9, c + 4, 13, border=BLACK, dot=PORPHYRY)
    wall = 2                                                               # plane of the show front, one block behind it the back wall
    for x in range(1, W - 1):
        for y in range(1, 12):
            m.set(x, y, 0, BRICKS); m.set(x, y, 1, MC + "red_terracotta" if y in (4, 5, 9, 10) else MARBLE)
    niches = [3, 7, c, W - 8, W - 4]
    for x in range(1, W - 1):
        inside = any(abs(x - n) <= (2 if n == c else 1) for n in niches)
        for y in range(1, 12):
            if not inside or y in (6, 7) or y == 11:
                m.set(x, y, wall, QUARTZ if y not in (6, 11) else CHIS if x % 2 else MARBLE)
    for n in niches:
        r = 2 if n == c else 1
        for q in (-r, r):                                                  # round heads of the niches
            m.set(n + q, 5 if n != c else 10, wall, stairs("quartz", "west" if q < 0 else "east", "top"))
            if n != c:
                m.set(n + q, 10, wall, stairs("quartz", "west" if q < 0 else "east", "top"))
        for y in ((2, 8) if n != c else ()):                               # statues on both floors
            m.set(n, y - 1 if y == 2 else 7, wall, MC + "chiseled_quartz_block")
            m.set(n, y, wall, STATUE.format("south"))
    for y in range(6, 8):                                                  # the middle niche goes through both floors
        for x in range(c - 1, c + 2):
            m.set(x, y, wall, None)
        for x in (c - 2, c + 2):
            m.set(x, y, wall, QUARTZ)
    for x in range(c - 2, c + 3):
        m.set(x, 11, wall, GOLD if x == c else MARBLE)
    # basin in front of it, water steps in the middle
    for x in range(1, W - 1):
        for z in range(wall + 1, 7):
            rim = x in (1, W - 2) or z == 6
            m.set(x, 0, z, MARBLE)
            m.set(x, 1, z, slab("smooth_quartz", "double") if rim else WATER)
    for y in range(1, 6):
        for x in range(c - 1, c + 2):
            m.set(x, y, wall, MARBLE)
    m.set(c, 7, wall, None); m.set(c, 6, wall, None); m.set(c - 1, 6, wall, MARBLE); m.set(c + 1, 6, wall, MARBLE)
    m.set(c, 6, wall, WATER)                                               # spring: runs forward over two sills into the basin
    for x in range(c - 1, c + 2):
        m.set(x, 4, wall + 1, stairs("quartz", "north", "top") if x != c else MARBLE)
        m.set(x, 2, wall + 2, stairs("quartz", "north", "top") if x != c else MARBLE)
    m.set(c, 9, wall, None); m.set(c - 1, 8, wall, None); m.set(c + 1, 8, wall, None)
    m.set(c, 8, 1, GOLD); m.set(c, 9, 1, GOLD)                             # gilded shell behind the river god
    m.set(c - 1, 7, wall, URN); m.set(c + 1, 7, wall, URN)
    # columns before the front, on pedestals in the water
    cols = [1, 5, 9, W - 10, W - 6, W - 2]
    for i, x in enumerate(cols):
        stone = PORPHYRY if i % 2 else MC + "polished_granite"
        m.set(x, 1, wall + 1, MARBLE)
        o.shaft(m, x, wall + 1, 2, 5, stone, QUARTZ)
        o.shaft(m, x, wall + 1, 7, 10, stone, QUARTZ)
    for x in range(1, W - 1):                                              # entablatures
        if abs(x - c) > 1:
            put(m, x, 6, wall + 1, slab("smooth_quartz", "top") if x not in cols else QUARTZ)
        put(m, x, 11, wall + 1, stairs("quartz", "north", "top") if x not in cols else QUARTZ)
        m.set(x, 12, 1, MARBLE); m.set(x, 12, wall, slab("smooth_quartz"))
    for i, x in enumerate(cols):
        m.set(x, 12, wall + 1, GOLD if i in (2, 3) else MC + "chiseled_quartz_block")
        if i not in (2, 3):
            m.set(x, 13, wall + 1, URN)
    for k, y in ((0, 13), (1, 13), (2, 13), (3, 13), (0, 14), (1, 14), (0, 15)):       # little gable in the middle
        for x in {c - k, c + k}:
            m.set(x, y, 1, MC + "red_terracotta" if y < 15 and k < 2 else MARBLE)
    for k in range(4):
        for x, f in ((c - 1 - k, "east"), (c + 1 + k, "west")):
            m.set(x, 16 - k if k else 15, 1, slab("smooth_quartz")) if False else None
    m.set(c, 16, 1, STATUE.format("south"))
    # wings closing the square
    for x in (0, W - 1):
        for z in range(0, 8):
            for y in range(1, 5 if z < 4 else 3):
                m.set(x, y, z, QUARTZ if y == 1 else MARBLE)
            m.set(x, 5 if z < 4 else 3, z, slab("smooth_quartz"))
    for x, look in ((1, "east"), (W - 2, "west")):
        bench(m, [(x, 9), (x, 10), (x, 11)], look)
        cypress(m, x - (1 if x == 1 else -1), 13, 7)
    for x in (c - 7, c - 3, c + 3, c + 7):
        spot(m, WET, x, 1, 7, "north")
    for x in (c - 5, c + 5):
        spot(m, VIEW, x, 1, 9, "north"); spot(m, TALK, x, 1, 12, "north")
    spot(m, VIEW, c, 1, 11, "north")
    for x in (4, W - 5):
        lamp(m, x, D - 1, 3)
    spot(m, PLAY, c, 1, 12, "north")
    return m, (c, 1, D - 1)


# ================================================================================================= parks


def viridarium():
    """Public garden: gravel walks round a lotus pond with a little bridge, wisteria pergola, plane trees, box hedges, statues."""
    W, D = 21, 21
    m = new(W, 12, D)
    c = W // 2
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    for x in range(W):                                                     # low wall with a hedge, open in the south
        for z in range(D):
            if x in (0, W - 1) or z in (0, D - 1):
                m.set(x, 0, z, BRICKS)
                if not (z == D - 1 and abs(x - c) <= 2):
                    m.set(x, 1, z, BRICKS); m.set(x, 2, z, nsl("polished_travertine") if (x + z) % 4 else CHIS)
    for x in (c - 3, c + 3):
        for y in (1, 2, 3):
            m.set(x, y, D - 1, CHIS if y == 3 else BRICKS)
        m.set(x, 4, D - 1, URN)
    def path(x, z):
        q = math.hypot((x - c) / 1.0, (z - 10) / 0.95)
        return 6.1 <= q <= 7.6 or abs(x - c) <= 1 and z > 16 or abs(z - 10) <= 0 and q > 6 and 1 <= x <= W - 2
    for x in range(1, W - 1):
        for z in range(1, D - 1):
            if path(x, z):
                m.set(x, 0, z, MC + "gravel" if (x * 5 + z * 3) % 7 else MC + "coarse_dirt")
    pond = set()
    for x in range(W):
        for z in range(D):
            q = ((x - c) / 4.6) ** 2 + ((z - 10) / 3.7) ** 2
            if q <= 1:
                pond.add((x, z))
    for x, z in pond:
        m.set(x, 0, z, WATER)
    for x, z in list(pond):
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            e = (x + dx, z + dz)
            if e not in pond:
                m.set(e[0], 0, e[1], TILES if (e[0] + e[1]) % 3 else BRICKS)
    for x, z in ((c - 3, 9), (c + 3, 12), (c + 2, 8), (c - 2, 12)):
        m.set(x, 1, z, MC + "lily_pad")
    m.set(c - 3, 1, 11, NS + "lotus_flower") if False else m.set(c - 3, 1, 11, MC + "lily_pad")
    for z in range(6, 15):                                                 # arched foot-bridge across the pond
        up = 7 <= z <= 13
        for x in (c - 1, c, c + 1):
            if z in (6, 14):
                m.set(x, 1, z, nst("polished_travertine", "south" if z == 6 else "north"))
            elif up:
                m.set(x, 1, z, nsl("polished_travertine", "top")) if x == c else m.set(x, 1, z, TRAV)
        if up:
            for x in (c - 1, c + 1):
                m.set(x, 2, z, NS + "polished_travertine_wall[east=none,north=low,south=low,up=" + ("true" if z in (7, 10, 13) else "false") + ",waterlogged=false,west=none]")
    for z in (7, 13):
        for x in (c - 1, c + 1):
            m.set(x, 3, z, d.lantern(False))
    # pergola with wisteria along the back
    for x in range(3, W - 3):
        for z in (2, 4):
            if (x - 3) % 3 == 2 or x in (3, W - 4):
                for y in (1, 2, 3):
                    m.set(x, y, z, o.pillar("pillar_base" if y == 1 else "pillar_capital" if y == 3 else "pillar_column", MARBLE, "blockypillar"))
            m.set(x, 4, z, NS + "wisteria_log[axis=x]")
        for z in (1, 2, 3, 4, 5):
            colour = ("purple", "white", "blue")[(x // 5) % 3]
            if (x + z) % 5 != 0 and not (z in (1, 5) and x % 2):
                put(m, x, 5, z, f"{NS}{colour}_wisteria_leaves" + LEAVES)
            if z in (1, 5) and (x * 3 + z) % 4 == 0:
                put(m, x, 4, z, f"{NS}part_{colour}_wisteria_leaves" + LEAVES)
        m.set(x, 0, 3, MC + "gravel"); m.set(x, 0, 2, MC + "gravel"); m.set(x, 0, 4, MC + "gravel")
    bench(m, [(5, 1), (6, 1), (9, 1), (10, 1), (11, 1), (14, 1), (15, 1)], "south")
    # trees, statues, beds
    for x, z in ((3, 16), (W - 4, 16)):
        plane_tree(m, x, z, 5, 3)
    for x, z in ((2, 7), (W - 3, 7)):
        m.set(x, 0, z, TRAV); m.set(x, 1, z, MC + "chiseled_quartz_block"); m.set(x, 2, z, STATUE.format("east" if x < c else "west"))
    for x, z in ((1, 1), (W - 2, 1)):
        cypress(m, x, z, 8)
    taken = {(x, z) for (x, y, z) in m.blocks if y > 0}
    free = [(x, z) for x in range(1, W - 1) for z in range(6, D - 1) if (x, z) not in taken and m.get(x, 0, z) == GRASS]
    near = [(x, z) for x, z in free if any(m.get(x + a, 0, z + b).startswith((MC + "gravel", MC + "coarse")) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    bed(m, [p for p in near if (p[0] + 2 * p[1]) % 5], MIXED)
    for x, z in free:
        if (x, z) not in near and (x * 11 + z * 7) % 4 == 0:
            m.set(x, 1, z, MC + "short_grass")
    for x, z, look in ((4, 10, "east"), (W - 5, 10, "west")):              # benches by the water
        for k in (-1, 1):
            m.set(x, 0, z + k, TILES)
            bench(m, [(x, z + k)], look)
    spot(m, VIEW, c, 2, 10, "west"); spot(m, VIEW, c, 2, 9, "east")
    spot(m, TALK, c, 1, 17, "north"); spot(m, TALK, 7, 1, 3, "east"); spot(m, PLAY, c, 1, 16, "south")
    spot(m, WET, c + 5, 1, 7, "west") if False else None
    return m, (c, 1, D - 1)


def rosarium():
    """Rose garden: four beds between box hedges, rose arches over the walks, a sundial in the middle."""
    S = 13
    m = new(S, 7, S)
    c = S // 2
    m.fill(0, 0, 0, S - 1, 0, S - 1, GRASS)
    for x in range(S):
        for z in range(S):
            walk = abs(x - c) <= 1 or abs(z - c) <= 1
            edge = x in (0, S - 1) or z in (0, S - 1)
            if walk:
                m.set(x, 0, z, TILES if (x + z) % 2 else TRAV)
            elif edge or x in (c - 2, c + 2) or z in (c - 2, c + 2):
                m.set(x, 1, z, BOX)
    for q in (0, S - 1):                                                   # the walks end at the hedge, only the south side is open
        for k in (-1, 0, 1):
            if q == 0:
                m.set(c + k, 1, q, BOX)
            m.set(q, 1, c + k, BOX)
    cells = [(x, z) for x in range(1, S - 1) for z in range(1, S - 1) if m.get(x, 1, z) == AIR and m.get(x, 0, z) == GRASS]
    bed(m, cells, ROSES)
    for x, z in ((c - 2, c - 2), (c + 2, c - 2), (c - 2, c + 2), (c + 2, c + 2)):
        m.set(x, 1, z, MC + "chiseled_quartz_block"); m.set(x, 2, z, URN)
    for x in (c - 2, c + 2):                                               # rose arch at the entrance
        for y in (1, 2, 3):
            m.set(x, y, S - 1, NS + "wisteria_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
    for x in range(c - 2, c + 3):
        m.set(x, 4, S - 1, AZALEA)
        if abs(x - c) == 2:
            put(m, x, 3, S - 2, AZALEA)
    m.set(c, 5, S - 1, AZALEA)
    m.set(c, 1, c, o.pillar("pillar_base", MARBLE, "blockypillar")); m.set(c, 2, c, o.pillar("pillar_capital", MARBLE, "blockypillar"))
    m.set(c, 3, c, SU + "hourglass[facing=up,light_level=0,waterlogged=false]") if False else m.set(c, 3, c, MC + "light_weighted_pressure_plate[power=0]")
    bench(m, [(c - 1, 1), (c, 1), (c + 1, 1)], "south")
    bench(m, [(1, c)], "east"); bench(m, [(S - 2, c)], "west")
    spot(m, VIEW, c, 1, c + 2, "north"); spot(m, VIEW, c - 1, 1, 3, "west"); spot(m, VIEW, c + 1, 1, 9, "east")
    spot(m, TALK, c, 1, S - 3, "north")
    return m, (c, 1, S - 1)


def hortulus():
    """A corner of green: one big plane tree with a round bench, flowers, a bird bath."""
    S = 11
    m = new(S, 10, S)
    c = S // 2
    for x in range(S):
        for z in range(S):
            q = math.hypot(x - c, z - c)
            m.set(x, 0, z, GRASS if q > 3.6 else TRAV if q > 1.6 else GRASS)
    for z in range(c + 3, S):
        for x in (c - 1, c, c + 1):
            m.set(x, 0, z, TRAV if (x + z) % 2 else TILES)
    plane_tree(m, c, c, 6, 4)
    for dx, dz, look in ((0, 1, "south"), (0, -1, "north"), (1, 0, "east"), (-1, 0, "west")):
        bench(m, [(c + dx, c + dz)], look, "spruce")
    for dx, dz, f, sh in ((1, 1, "north", "outer_left"), (-1, 1, "north", "outer_right"), (1, -1, "south", "outer_right"), (-1, -1, "south", "outer_left")):
        m.set(c + dx, 1, c + dz, stairs("spruce", f, shape=sh))
    ring = [(x, z) for x in range(S) for z in range(S) if m.get(x, 0, z) == GRASS and m.get(x, 1, z) == AIR and math.hypot(x - c, z - c) < 5.2 and math.hypot(x - c, z - c) > 3.6]
    bed(m, [p for p in ring if (p[0] * 3 + p[1]) % 4], MIXED)
    for x, z in ((0, 0), (S - 1, 0)):
        cypress(m, x, z, 7)
    m.set(1, 1, S - 2, MC + "chiseled_quartz_block"); m.set(1, 2, S - 2, MC + "water_cauldron[level=3]") if False else m.set(1, 2, S - 2, URN)
    lamp(m, S - 2, S - 2, 3)
    spot(m, TALK, c, 1, S - 3, "north"); spot(m, PLAY, c - 2, 1, c + 2, "east")
    return m, (c, 1, S - 1)


def exedra():
    """Half-round marble bench for conversation, a philosopher in the middle, cypresses behind."""
    W, D = 13, 9
    m = new(W, 10, D)
    c = W // 2
    m.fill(0, 0, 0, W - 1, 0, D - 1, GRASS)
    cz = D - 2
    for x in range(W):
        for z in range(D):
            q = math.hypot(x - c, z - cz)
            if q <= 5.4 or z == D - 1 and abs(x - c) <= 5:
                m.set(x, 0, z, PORPHYRY if 2.4 < q < 3.3 else TRAV if (x + z) % 2 else TILES)
    for x in range(W):
        for z in range(0, cz + 1):
            q = math.hypot(x - c, z - cz)
            if 5.4 < q <= 6.5:                                             # back rest
                m.set(x, 0, z, BRICKS); m.set(x, 1, z, MARBLE); m.set(x, 2, z, slab("smooth_quartz"))
            elif 4.4 < q <= 5.4:
                a, b = x - c, z - cz
                look = ("south" if abs(b) >= abs(a) else "east" if a < 0 else "west")
                bench(m, [(x, z)], look)
    m.set(c, 0, cz - 2, MARBLE); m.set(c, 1, cz - 2, MC + "chiseled_quartz_block"); m.set(c, 2, cz - 2, STATUE.format("south"))
    for x, z in ((0, 0), (W - 1, 0), (2, 0), (W - 3, 0)):
        if m.get(x, 1, z) == AIR:
            cypress(m, x, z, 7)
    for x in (0, W - 1):
        m.set(x, 1, D - 1, MC + "chiseled_quartz_block"); m.set(x, 2, D - 1, URN)
    spot(m, TALK, c, 1, cz, "north"); spot(m, VIEW, c - 1, 1, cz, "north")
    return m, (c, 1, D - 1)


# ================================================================================================= squares


def area_obelisci():
    """Obelisk of red granite brought from Egypt, on a stepped base, with benches between flower tubs."""
    S = 15
    m = new(S, 22, S)
    c = S // 2
    paving(m, 0, 0, S - 1, S - 1, step=7)
    for r, y in ((3, 1),):
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                e = max(abs(dx), abs(dz))
                if e == r:
                    f = "north" if dz == r else "south" if dz == -r else "west" if dx == r else "east"
                    m.set(c + dx, y, c + dz, slab("polished_andesite") if abs(dx) == abs(dz) else stairs("polished_andesite", f))
                else:
                    m.set(c + dx, y, c + dz, GRANITE)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(c + dx, 2, c + dz, MARBLE); m.set(c + dx, 3, c + dz, CHIS if (dx == 0) != (dz == 0) else MARBLE)
            m.set(c + dx, 4, c + dz, slab("smooth_quartz")) if dx or dz else None
    red, carved = MC + "polished_granite", MC + "chiseled_red_sandstone"
    for y in range(4, 16):                                                 # shaft: full block with thin shoulders below
        m.set(c, y, c, carved if y == 4 else red)
    m.set(c, 16, c, GOLD); m.set(c, 17, c, o.post("up", "pinched", GOLD))
    for dx, dz in ((2, 2), (-2, 2), (2, -2), (-2, -2)):                    # bollards with lions' bronze bowls
        m.set(c + dx, 2, c + dz, d.wall_post("polished_andesite") if False else MC + "chiseled_stone_bricks"); m.set(c + dx, 3, c + dz, d.lantern(False))
    for x, z in ((1, 1), (S - 2, 1), (1, S - 2), (S - 2, S - 2)):
        for dx, dz in ((0, 0), (1 if x == 1 else -1, 0), (0, 1 if z == 1 else -1)):
            m.set(x + dx, 0, z + dz, GRASS); m.set(x + dx, 1, z + dz, BOX)
        olive_tree(m, x, z, 3)
    bench(m, [(c - 1, 1), (c, 1), (c + 1, 1)], "south"); bench(m, [(1, c - 1), (1, c), (1, c + 1)], "east"); bench(m, [(S - 2, c - 1), (S - 2, c), (S - 2, c + 1)], "west")
    for x, z, look in ((c - 1, S - 3, "north"), (c + 4, c + 3, "west")):
        spot(m, VIEW, x, 1, z, look)
    spot(m, TALK, 3, 1, c + 4, "east"); spot(m, TALK, c + 3, 1, S - 3, "north"); spot(m, PLAY, c, 1, S - 3, "north")
    return m, (c, 1, S - 1)


def compitum():
    """Shrine of the Lares where streets meet: little temple with a painted back wall, altar with fire, garlands."""
    W, D = 7, 7
    m = new(W, 11, D)
    c = W // 2
    paving(m, 0, 0, W - 1, D - 1, step=3)
    m.fill(1, 1, 0, 5, 1, 2, MARBLE)
    for x in (2, 3, 4):
        m.set(x, 1, 3, stairs("smooth_quartz", "north"))
    for x in range(1, 6):
        for y in range(2, 5):
            m.set(x, y, 0, MC + ("red_terracotta" if x != c else "yellow_terracotta") if 1 < x < 5 else QUARTZ)
    for x in (1, 5):
        o.shaft(m, x, 2, 2, 4, PORPHYRY, QUARTZ)
    m.set(c, 2, 1, STATUE.format("south")); m.set(2, 2, 1, MC + "candle[candles=3,lit=true,waterlogged=false]"); m.set(4, 2, 1, URN)
    for x in range(0, 7):                                                  # architrave, tiled gable roof with a painted pediment
        for z in range(0, 4):
            m.set(x, 5, z, (MARBLE if z < 3 else slab("smooth_quartz", "top")) if 1 <= x <= 5 else slab("smooth_quartz", "top"))
    for z in range(0, 4):
        for k, y in ((0, 6), (1, 7), (2, 8)):
            m.set(k, y, z, stairs("brick", "east")); m.set(6 - k, y, z, stairs("brick", "west"))
        m.set(3, 9, z, slab("brick"))
        if z in (0, 2):
            for y, r in ((6, 2), (7, 1), (8, 0)):
                for x in range(3 - r, 4 + r):
                    m.set(x, y, z, MC + "red_terracotta" if z == 2 and y == 6 and abs(x - 3) < 2 else MARBLE)
    m.set(3, 6, 2, GOLD)
    m.set(c, 1, 5, MC + "chiseled_quartz_block"); m.set(c, 2, 5, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    for x in (0, 6):
        m.set(x, 0, 3, GRASS); m.set(x, 1, 3, MC + "rose_bush[half=lower]"); m.set(x, 2, 3, MC + "rose_bush[half=upper]")
    spot(m, PRAY, c - 2, 1, 5, toward(c - 2, 5, c, 1)); spot(m, PRAY, c + 2, 1, 5, toward(c + 2, 5, c, 1))
    spot(m, VIEW, 0, 1, 6, toward(0, 6, c, 1))
    return m, (c, 1, D - 1)


def forum_holitorium():
    """Little vegetable market: four stalls with striped awnings around a well, sacks and baskets."""
    W, D = 17, 15
    m = new(W, 8, D)
    c = W // 2
    paving(m, 0, 0, W - 1, D - 1, step=4)
    goods = [(MC + "melon", SACK, BARREL), (MC + "pumpkin", JAR, MC + "hay_block[axis=y]"), (POT, URN, JAR), (BARREL, MC + "carved_pumpkin[facing=south]", SACK)]
    stalls = [(2, 2, "red", "south"), (11, 2, "yellow", "south"), (2, 9, "green", "south"), (11, 9, "blue", "south")]
    for k, (x0, z0, colour, _) in enumerate(stalls):
        for x in (x0, x0 + 3):
            for y in (1, 2, 3):
                m.set(x, y, z0, d.fence("spruce")); m.set(x, y, z0 + 2, d.fence("spruce")) if y > 1 or True else None
        for x in range(x0, x0 + 4):
            m.set(x, 1, z0 + 2, MC + "spruce_planks" if x in (x0, x0 + 3) else stairs("spruce", "north", "top"))
            for z in range(z0, z0 + 3):
                m.set(x, 4, z, f"{MC}{colour if (x - x0) % 2 == 0 else 'white'}_wool")
            m.set(x, 4, z0 + 3, awning(colour if (x - x0) % 2 == 0 else "white"))
        g = goods[k]
        m.set(x0 + 1, 2, z0 + 2, JAR if k % 2 else SU + "flower_box[face=floor,facing=south]"); m.set(x0 + 2, 2, z0 + 2, POT if k % 2 else JAR)
        m.set(x0, 1, z0, g[0]); m.set(x0 + 3, 1, z0, g[1]); m.set(x0 + 3, 2, z0, g[2]) if k % 2 else None
        m.set(x0 + 3, 1, z0 + 1, g[2])
        spot(m, SELL, x0 + 1, 1, z0 + 1, "south")
        spot(m, BUY, x0 + 1, 1, z0 + 4, "north"); spot(m, BUY, x0 + 2, 1, z0 + 4, "north")
    # well in the middle
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m.set(c + dx, 0, 7 + dz, BRICKS)
            m.set(c + dx, 1, 7 + dz, BRICKS if dx or dz else WATER)
    for dx in (-1, 1):
        for y in (2, 3):
            m.set(c + dx, y, 7, d.fence("spruce"))
        m.set(c + dx, 4, 7, slab("spruce"))
    m.set(c, 4, 7, MC + "spruce_planks"); m.set(c, 3, 7, MC + "chain[axis=y,waterlogged=false]")
    spot(m, WET, c, 1, 9, "north"); spot(m, WET, c, 1, 5, "south")
    for x, z in ((0, 0), (W - 1, 0), (0, D - 1), (W - 1, D - 1)):
        lamp(m, x, z, 3)
    for x, z in ((c, 1), (c - 1, 1)):
        m.set(x, 1, z, SACK)
    spot(m, TALK, c, 1, D - 3, "north"); spot(m, PLAY, c, 1, 11, "south")
    bench(m, [(7, 0), (8, 0), (9, 0)], "south", "spruce") if False else None
    return m, (c, 1, D - 1)


PIECES = {
    "horti/lacus": lacus,
    "horti/area_fontis": area_fontis,
    "horti/nymphaeum": nymphaeum,
    "horti/viridarium": viridarium,
    "horti/rosarium": rosarium,
    "horti/hortulus": hortulus,
    "horti/exedra": exedra,
    "horti/area_obelisci": area_obelisci,
    "horti/compitum": compitum,
    "horti/forum_holitorium": forum_holitorium,
}


def main():
    from gen_roma import trim
    out = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/roma"))
    for rel, fn in PIECES.items():
        m, off = fn()
        trim(m)
        path = os.path.join(out, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        blocked = [(KINDS[k], x, y, z, m.get(x, y, z)) for k, x, y, z, _ in m.spots if k != SIT and (m.get(x, y, z) != AIR or m.get(x, y + 1, z) != AIR)]
        if blocked:
            print("  spots not free:", rel, blocked)
        m.save(path, rel + ".blueprint", off)
        print("wrote", rel + ".blueprint", f"{m.sx}x{m.sy}x{m.sz}, {len(m.spots)} spots, {len(m.blocks)} blocks")


if __name__ == "__main__":
    main()
