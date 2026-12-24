"""Life in the yards: what stands and grows around the houses of all peoples.

dress() runs over a finished village building and fills the bare grass around it: little scenes of daily work (woodpile, clay oven,
bee skeps, drying rack, jars, fireplace with seats …) that belong to the people, trodden earth around them, a tree or bush where there
is room, and grass and flowers in drifts – dense along walls and fences, thin where people walk. Ways, doors and open fronts stay
free: a scene is only put where everybody can still get everywhere afterwards. Same building, same yard: a house keeps its scenes
when it is extended, as far as they still fit.
"""
import math, os, random, sys
from collections import deque

sys.path.insert(0, os.path.dirname(__file__))
from voxel import AIR
import details as d
from peoples import log, pot, barrel, campfire, GRASS
from peoples_parts import MC, NS, SU, st, sl, tr, fence, wall, mix, put

LEAF = "[distance=1,persistent=true,waterlogged=false]"
SOIL = {MC + "podzol[snowy=false]", MC + "podzol"}
THIN = ("carpet", "banner", "torch", "sconce", "lantern", "_leaves", "sign", "button", "vine", "grass", "fern")


def two(name):
    return [f"{name}[half=lower]", f"{name}[half=upper]"]


# what grows there: (grasses, flowers, tall plants, leaves of the bushes)
PLANTS = {
    "gallia": (["short_grass", "short_grass", "fern"], ["oxeye_daisy", "cornflower", "dandelion", "poppy"], ["tall_grass", "rose_bush"], ["oak_leaves", "azalea_leaves"]),
    "germania": (["fern", "short_grass", "fern"], ["lily_of_the_valley", "azure_bluet", "dandelion", NS + "purple_heather"], ["large_fern", "tall_grass"], ["spruce_leaves", "oak_leaves"]),
    "thracia": (["short_grass", "short_grass", NS + "melic_grass"], ["poppy", "red_tulip", "allium", "oxeye_daisy"], ["rose_bush", "rose_bush", "tall_grass"], ["oak_leaves", "azalea_leaves"]),
    "scythia": ([NS + "oat_grass", "short_grass", NS + "melic_grass"], ["poppy", "dandelion", NS + "purple_wildflower"], ["tall_grass"], []),
    "illyria": (["short_grass", NS + "sedge_grass", NS + "oat_grass"], [NS + "blue_iris", "allium", "oxeye_daisy", "cornflower"], ["lilac", "tall_grass"], [NS + "olive_leaves", "azalea_leaves"]),
    "carthage": (["short_grass", NS + "beach_grass", NS + "sedge_grass"], [NS + "hibiscus", "orange_tulip", NS + "marigold"], ["tall_grass"], ["flowering_azalea_leaves", "azalea_leaves"]),
    "egypt": ([NS + "sedge_grass", "short_grass", NS + "beach_grass"], ["blue_orchid", NS + "marigold", "white_tulip"], ["tall_grass"], ["azalea_leaves", "jungle_leaves"]),
    "greece": (["short_grass", NS + "sedge_grass", NS + "melic_grass"], ["poppy", "allium", "oxeye_daisy", NS + "blue_iris", "cornflower"], ["rose_bush", "tall_grass"], ["azalea_leaves", NS + "olive_leaves"]),
}


def name(s):
    return s if ":" in s else MC + s


# ------------------------------------------------------------------ scenes: fn(m, x, z, rnd) draws into w x d cells from (x, z)

def woodpile(m, x, z, rnd, wood="oak"):
    for i in range(3):
        for y in (1, 2):
            if y == 1 or i != 2:
                m.set(x + i, y, z, log(wood if (i + y) % 3 else "spruce", "z"))
    m.set(x, 3, z, sl(MC + "spruce")); m.set(x + 1, 3, z, sl(MC + "spruce")); m.set(x + 2, 2, z, sl(MC + "spruce"))


def chopping(m, x, z, rnd):
    m.set(x, 1, z, MC + "stripped_oak_log[axis=y]")
    m.set(x + 1, 1, z, log("oak", "x")); m.set(x + 1, 1, z + 1, SU + "stick[axis_x=true,axis_y=false,axis_z=true,waterlogged=false]")
    m.set(x, 0, z, MC + "coarse_dirt"); m.set(x + 1, 0, z + 1, MC + "coarse_dirt")


def skeps(m, x, z, rnd):
    """Bee skeps on a plank bench among the flowers."""
    for i in range(3):
        m.set(x + i, 1, z, sl(MC + "spruce", "top"))
    m.set(x, 2, z, MC + "beehive[facing=south,honey_level=3]"); m.set(x + 2, 2, z, MC + "bee_nest[facing=south,honey_level=5]")


def oven(m, x, z, rnd, clay="packed_mud", brick="mud_brick"):
    """Domed clay oven with its fire hole to the front, wood beside it."""
    m.set(x, 1, z, MC + clay); m.set(x + 1, 1, z, MC + "furnace[facing=south,lit=false]")
    m.set(x, 2, z, st(MC + brick, "east")); m.set(x + 1, 2, z, st(MC + brick, "west"))
    m.set(x + 1, 0, z + 1, MC + "coarse_dirt"); m.set(x, 0, z + 1, MC + "coarse_dirt")
    m.set(x, 1, z + 1, sl(MC + "spruce"))


def fireplace(m, x, z, rnd, wood="spruce"):
    """Open hearth with logs to sit on."""
    c, e = x + 2, z + 2
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            m.set(c + dx, 0, e + dz, mix([MC + "coarse_dirt", MC + "packed_mud", MC + "gravel"], c + dx, 0, e + dz))
    m.set(c, 0, e, MC + "cobblestone"); m.set(c, 1, e, campfire())
    m.set(c, 1, z, log(wood, "x", True)); m.set(c - 1, 1, z, log(wood, "x", True))
    m.set(x, 1, e, log(wood, "z", True)); m.set(x + 4, 1, e + 1, MC + f"stripped_{wood}_log[axis=y]")


def rick(m, x, z, rnd):
    """Hay rick round a pole."""
    for y in range(1, 5):
        m.set(x + 1, y, z + 1, fence(MC + "spruce"))
    for dx, dz in ((0, 1), (2, 1), (1, 0), (1, 2)):
        m.set(x + dx, 1, z + dz, MC + "hay_block[axis=y]"); m.set(x + dx, 2, z + dz, MC + "hay_block[axis=y]" if rnd.random() < 0.6 else SU + "fodder[layers=5]")
    m.set(x + 1, 3, z + 1, MC + "hay_block[axis=y]")
    for dx, dz in ((0, 0), (2, 0), (0, 2), (2, 2)):
        if rnd.random() < 0.8:
            m.set(x + dx, 1, z + dz, SU + f"fodder[layers={rnd.choice((3, 5, 6))}]")


def handcart(m, x, z, rnd, wood="spruce", load=None):
    for i in range(3):
        m.set(x + i, 1, z + 1, sl(MC + wood, "top"))
    m.set(x + 3, 1, z + 1, fence(MC + wood))
    m.set(x + 1, 1, z, tr(MC + wood, "north", "bottom", True)); m.set(x + 1, 1, z + 2, tr(MC + wood, "south", "bottom", True))
    m.set(x, 2, z + 1, load or barrel()); m.set(x + 1, 2, z + 1, SU + "sack[open=false]")


def hides(m, x, z, rnd, wood="spruce", cloth=("brown", "white")):
    """Rack with hides or cloth to dry."""
    for q in range(1, 4):
        m.set(x, q, z, fence(MC + wood)); m.set(x + 3, q, z, fence(MC + wood))
    for i in (1, 2):
        m.set(x + i, 3, z, f"{MC}stripped_{wood}_log[axis=x]"); m.set(x + i, 2, z, MC + f"{cloth[i % len(cloth)]}_wool")


def jarline(m, x, z, rnd):
    for i in range(3):
        m.set(x + i, 1, z, [SU + "urn", pot(), SU + "urn"][(i + rnd.randrange(3)) % 3])


def stones(m, x, z, rnd, mats=("mossy_cobblestone", "cobblestone", "andesite")):
    m.set(x, 1, z, MC + mats[0]); m.set(x + 1, 1, z, sl(MC + mats[1])); m.set(x, 1, z + 1, sl(MC + mats[2]))


def trough(m, x, z, rnd):
    """Hollowed log with water for the animals."""
    m.set(x, 1, z, MC + "water_cauldron[level=3]"); m.set(x + 1, 1, z, MC + "water_cauldron[level=2]")
    m.set(x + 2, 1, z, log("spruce", "x"))


def bench(m, x, z, rnd, wood="spruce", bloom="potted_poppy"):
    m.set(x, 1, z, st(MC + wood, "north")); m.set(x + 1, 1, z, st(MC + wood, "north")); m.set(x + 2, 1, z, MC + f"stripped_{wood}_log[axis=y]"); m.set(x + 2, 2, z, MC + bloom)


def bed_of(m, x, z, rnd, flowers, rim):
    """A small bed of herbs and flowers with stones around it."""
    for i in range(4):
        for k in range(3):
            if i in (0, 3) or k in (0, 2):
                if (i, k) != (2, 2):
                    m.set(x + i, 1, z + k, sl(rim))
            else:
                m.set(x + i, 0, z + k, MC + "podzol[snowy=false]"); m.set(x + i, 1, z + k, name(flowers[(i + k) % len(flowers)]))


def tree(m, x, z, rnd, wood, leaves, h=4, fruit=None):
    """Small round-headed tree, 5 x 5 with its crown."""
    c, e = x + 2, z + 2
    for y in range(1, h + 1):
        m.set(c, y, e, f"{wood}_log[axis=y]")
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for y, r in ((h - 1, 2.3), (h, 2.3), (h + 1, 1.5), (h + 2, 0.6)):
                q = math.hypot(dx, dz)
                if q <= r and not (q > 1.9 and mix([0, 1, 2], c + dx, y, e + dz) == 0):
                    put(m, c + dx, y, e + dz, (fruit if fruit and mix([0, 1, 2, 3], c + dx, y * 3, e + dz) == 0 else leaves) + LEAF)
    m.set(c, 0, e, MC + "coarse_dirt")


def olive(m, x, z, rnd):
    import peoples_illyria as il
    il.olive(m, x + 2, z + 2)


def palm(m, x, z, rnd):
    import peoples_orient as po
    po.palm(m, x + 3, z + 3, 1, 5 + rnd.randrange(2), 0, MC + "coarse_dirt")


def slim(m, x, z, rnd):
    """Cypress."""
    m.set(x + 1, 1, z + 1, NS + "cypress_log[axis=y]")
    for y in range(2, 9):
        m.set(x + 1, y, z + 1, NS + "cypress_leaves" + LEAF)
        if y < 6:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                put(m, x + 1 + dx, y, z + 1 + dz, NS + "cypress_leaves" + LEAF)


def camp_rug(m, x, z, rnd, a="red", b="orange", wood="spruce"):
    """Rug in the open with a low table and a jug."""
    for i in range(4):
        for k in range(3):
            m.set(x + i, 1, z + k, MC + f"{a if i in (0, 3) or k in (0, 2) else b}_carpet")
    m.set(x + 1, 1, z + 1, sl(MC + wood)); m.set(x + 2, 1, z + 1, SU + "urn")


def kettle(m, x, z, rnd):
    """Cauldron over the fire on a tripod of poles."""
    for dx, dz in ((0, 0), (2, 0), (1, 2)):
        for y in (1, 2):
            m.set(x + dx, y, z + dz, fence(MC + "spruce"))
    m.set(x + 1, 0, z + 1, MC + "coarse_dirt"); m.set(x + 1, 1, z + 1, campfire()); m.set(x + 1, 3, z + 1, MC + "chain[axis=y,waterlogged=false]")
    m.set(x + 1, 2, z + 1, MC + "cauldron"); m.set(x, 3, z, sl(MC + "spruce")); m.set(x + 2, 3, z, sl(MC + "spruce")); m.set(x + 1, 3, z + 2, sl(MC + "spruce")); m.set(x + 1, 4, z + 1, sl(MC + "spruce"))
    m.set(x + 1, 3, z, sl(MC + "spruce"))


def bricks(m, x, z, rnd):
    """Mud bricks drying in the sun beside the pit."""
    for i in range(4):
        m.set(x + i, 1, z, sl(MC + "mud_brick")); m.set(x + i, 1, z + 2, sl(MC + "mud_brick")) if i < 3 else None
    m.set(x, 1, z, MC + "mud_bricks"); m.set(x + 1, 1, z, MC + "mud_bricks"); m.set(x, 2, z, sl(MC + "mud_brick"))
    m.set(x + 3, 0, z + 1, MC + "mud"); m.set(x + 2, 0, z + 1, MC + "packed_mud")


def pool(m, x, z, rnd, rim="smooth_sandstone"):
    """Little basin with lotus."""
    for i in range(4):
        for k in range(4):
            if i in (0, 3) or k in (0, 3):
                m.set(x + i, 0, z + k, MC + rim); m.set(x + i, 1, z + k, sl(MC + rim) if (i in (0, 3)) != (k in (0, 3)) else None)
            else:
                m.set(x + i, 0, z + k, MC + "water[level=0]")
    m.set(x + 1, 1, z + 1, MC + "lily_pad"); m.set(x + 2, 1, z + 2, MC + "lily_pad")


def nets(m, x, z, rnd):
    """Nets over a pole, a basket below."""
    for i in (0, 3):
        for y in (1, 2):
            m.set(x + i, y, z, fence(MC + "oak"))
    for i in range(1, 3):
        m.set(x + i, 2, z, MC + "cobweb"); m.set(x + i, 3, z, sl(MC + "oak"))
    m.set(x, 3, z, sl(MC + "oak")); m.set(x + 3, 3, z, sl(MC + "oak")); m.set(x + 1, 1, z, barrel())


def millstone(m, x, z, rnd):
    """Saddle quern on a block with a sack of grain."""
    m.set(x, 1, z, MC + "smooth_stone"); m.set(x, 2, z, MC + "stone_pressure_plate[powered=false]"); m.set(x + 1, 1, z, SU + "sack[open=false]")


# name: (width, depth, height it needs, wants a wall behind it, fn)
S = {
    "woodpile": (3, 1, 3, True, woodpile), "chopping": (2, 2, 2, False, chopping), "skeps": (3, 1, 3, True, skeps),
    "oven": (2, 2, 3, False, oven), "fire": (5, 4, 4, False, fireplace), "rick": (3, 3, 4, False, rick),
    "cart": (4, 3, 3, False, handcart), "hides": (4, 1, 3, False, hides), "jars": (3, 1, 2, True, jarline),
    "stones": (2, 2, 1, False, stones), "trough": (3, 1, 2, False, trough), "bench": (3, 1, 2, True, bench),
    "rug": (4, 3, 3, False, camp_rug), "kettle": (3, 3, 5, False, kettle), "bricks": (4, 3, 2, False, bricks),
    "pool": (4, 4, 2, False, pool), "nets": (4, 1, 3, False, nets), "quern": (2, 1, 2, True, millstone),
    "olive": (5, 5, 6, False, olive), "palm": (7, 7, 8, False, palm), "cypress": (3, 3, 9, False, slim),
    "oak": (5, 5, 7, False, lambda m, x, z, r: tree(m, x, z, r, MC + "oak", MC + "oak_leaves")),
    "apple": (5, 5, 7, False, lambda m, x, z, r: tree(m, x, z, r, MC + "oak", MC + "oak_leaves", 4, MC + "flowering_azalea_leaves")),
    "birch": (5, 5, 8, False, lambda m, x, z, r: tree(m, x, z, r, MC + "birch", MC + "birch_leaves", 5)),
    "plum": (5, 5, 7, False, lambda m, x, z, r: tree(m, x, z, r, MC + "cherry", MC + "cherry_leaves", 4)),
    "pomegranate": (5, 5, 7, False, lambda m, x, z, r: tree(m, x, z, r, MC + "acacia", MC + "azalea_leaves", 3, MC + "flowering_azalea_leaves")),
    "herbs_n": (4, 3, 1, False, lambda m, x, z, r: bed_of(m, x, z, r, ["allium", "oxeye_daisy", "cornflower"], MC + "mossy_cobblestone")),
    "herbs_s": (4, 3, 1, False, lambda m, x, z, r: bed_of(m, x, z, r, [NS + "blue_iris", "allium", "white_tulip"], NS + "cobbled_travertine")),
    "herbs_t": (4, 3, 1, False, lambda m, x, z, r: bed_of(m, x, z, r, ["poppy", "red_tulip", "pink_tulip"], MC + "andesite")),
    "herbs_e": (4, 3, 1, False, lambda m, x, z, r: bed_of(m, x, z, r, [NS + "hibiscus", NS + "marigold", "blue_orchid"], MC + "smooth_sandstone")),
}
# trees first: they need the most room; then work, then small things
SCENES = {
    "gallia": (["apple", "oak"], ["fire", "cart", "oven", "herbs_n", "hides", "rick"], ["woodpile", "skeps", "chopping", "jars", "bench", "stones", "trough"]),
    "germania": (["birch", "oak"], ["kettle", "rick", "hides", "fire", "cart"], ["woodpile", "chopping", "stones", "skeps", "trough", "quern"]),
    "thracia": (["plum", "apple"], ["herbs_t", "oven", "cart", "fire", "hides"], ["woodpile", "jars", "bench", "chopping", "skeps", "quern"]),
    "scythia": ([], ["kettle", "rug", "hides", "fire", "rick", "cart"], ["trough", "stones", "jars", "quern"]),
    "illyria": (["olive", "cypress"], ["herbs_s", "oven", "nets", "fire", "cart"], ["jars", "bench", "woodpile", "stones", "skeps", "trough"]),
    "carthage": (["palm", "pomegranate"], ["rug", "oven", "herbs_e", "cart", "hides"], ["jars", "bench", "quern", "trough"]),
    "egypt": (["palm", "pomegranate"], ["pool", "bricks", "oven", "rug", "herbs_e"], ["jars", "quern", "bench", "trough"]),
    "greece": (["olive", "cypress"], ["herbs_s", "cart", "herbs_t"], ["jars", "bench", "skeps", "quern", "woodpile"]),
}
# holy ground and monuments: trees and flowers, nobody chops wood there
QUIET = ("nemeton", "sanctuary", "assembly_oak", "grove", "bog", "thing_place", "andesite_sun", "kurgan", "sword_altar", "stone_warriors", "shrine",
         "royal_tombs", "temple", "tophet", "tanit", "pylon", "chapel", "pyramid", "obelisk", "cistern", "garden", "orchard", "vineyard", "flax_field", "fire", "cemetery", "asklepieion")
CLOTH = {"carthage": ("purple", "white"), "egypt": ("white", "light_blue"), "thracia": ("white", "red"), "gallia": ("green", "white"), "scythia": ("brown", "orange")}
WOOD = {"carthage": "acacia", "egypt": "acacia", "illyria": "oak", "thracia": "dark_oak"}


# ------------------------------------------------------------------ where there is room

def thin(s):
    n = s.split("[")[0]
    return s == AIR or any(k in n for k in THIN) and not n.endswith("grass_block") and "leaves" not in n


class Yard:
    def __init__(self, m, off):
        self.m, self.g = m, off[1] - 1
        self.off = off
        self.taken = set()

    def ground(self, x, z):
        return self.m.get(x, self.g, z)

    def green(self, x, z):
        s = self.ground(x, z)
        return s.startswith(MC + "grass_block") or s in SOIL

    def air(self, x, z, h):
        return all(self.m.get(x, self.g + k, z) == AIR for k in range(1, h + 1))

    def roofed(self, x, z, h=9):
        return any(not thin(self.m.get(x, self.g + k, z)) for k in range(2, h + 1))

    def walkable(self, x, z):
        m, g = self.m, self.g
        if not (0 <= x < m.sx and 0 <= z < m.sz):
            return -2 < x < m.sx + 1 and -2 < z < m.sz + 1                 # a way round the outside
        low = m.get(x, g + 1, z)
        door = "door" in low or "gate" in low
        return (door or thin(low) or "slab[type=bottom" in low or "_stairs" in low or "pressure_plate" in low) and (door or thin(m.get(x, g + 2, z)))

    def reach(self):
        seen, q = set(), deque([(self.off[0], self.m.sz)])
        while q:
            c = q.popleft()
            if c in seen or not self.walkable(*c):
                continue
            seen.add(c)
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q.append((c[0] + dx, c[1] + dz))
        return seen

    def kept_free(self):
        """Doors, open fronts, ladders, the way in from the street and what people use: nothing solid in front of it."""
        m, g, out = self.m, self.g, set()
        for x in range(m.sx):
            for z in range(m.sz):
                low = m.get(x, g + 1, z)
                if ("door" in low and "trapdoor" not in low) or "gate" in low or "ladder" in low or "_stairs" in low:
                    out |= {(x + i, z + k) for i in range(-2, 3) for k in range(-2, 3) if abs(i) + abs(k) < 4}
                elif any(k in low for k in ("chest", "barrel", "furnace", "loom", "anvil", "smithing", "grindstone", "cauldron", "crafting", "fletching", "cartography", "stonecutter", "lectern", "composter")):
                    out |= {(x + i, z + k) for i in range(-1, 2) for k in range(-1, 2)}
                elif not self.green(x, z) and thin(low):                    # a floor or a way; open halls keep their front
                    if self.roofed(x, z):
                        out |= {(x + i, z + k) for i in range(-2, 3) for k in range(-2, 3)}
        for z in range(m.sz - 1, -1, -1):
            if not self.walkable(self.off[0], z):
                break
            out |= {(self.off[0] + i, z) for i in range(-1, 2)}
        return out

    def beside(self, x, z, w, dd):
        """How much of its back and sides leans against something (wall, fence, edge of the plot)."""
        m, n = self.m, 0
        for i in range(w):
            if z == 0 or not thin(m.get(x + i, self.g + 1, z - 1)):
                n += 1
        for k in range(dd):
            n += (x == 0 or not thin(m.get(x - 1, self.g + 1, z + k))) + (x + w >= m.sx or not thin(m.get(x + w, self.g + 1, z + k)))
        return n


def dress(m, off, land, rel):
    """Fills the yard of a village building in place, and the empty rooms upstairs."""
    for (x, y, z), s in list(m.blocks.items()):                         # tall plants are two blocks high
        if s in (NS + "lavender",):
            m.set(x, y, z, s + "[half=lower]")
            if m.get(x, y + 1, z) == AIR:
                m.set(x, y + 1, z, s + "[half=upper]")
    if land not in SCENES or off[1] != 1:
        return
    base = rel.rstrip("12345")
    n = 0 if any(k in base for k in QUIET) else stock(m, off, land, rel)
    return (yard(m, off, land, rel) or []) + ([f"+{n} oben"] if n else [])


def yard(m, off, land, rel):
    base = rel.rstrip("12345")
    lvl = int(rel[len(base):] or 3)
    y = Yard(m, off)
    keep = y.kept_free()
    green = {(x, z) for x in range(m.sx) for z in range(m.sz) if y.green(x, z) and y.air(x, z, 2)}
    if len(green) < 14:
        return
    trees, work, small = SCENES[land]
    seed = sum(ord(c) * (i + 3) * 7 for i, c in enumerate(land + base))
    order = random.Random(seed)
    work, small, trees = (order.sample(q, len(q)) for q in (work, small, trees))
    n = len(green)
    if any(k in base for k in QUIET):
        work, small = [], []
        trees = trees * 2 if "garden" not in base and "orchard" not in base else []
    wish = (trees[:1] if n > 90 else []) + work[:1 + (n > 120) + (n > 200)] + small[:1 + (n > 60) + (n > 110) + (n > 170)] + work[3:] + small[4:]
    limit, done = 2 + n // 55, []
    before, was = y.reach(), walk(m, off)
    for kind in wish:
        if len(done) >= limit:
            break
        w, dd, h, back, fn = S[kind]
        rnd = random.Random(seed + sum(map(ord, kind)))
        spots = []
        for x in range(0, m.sx - w + 1):
            for z in range(0, m.sz - dd + 1):
                cells = [(x + i, z + k) for i in range(w) for k in range(dd)]
                if any(c not in green or c in keep or c in y.taken for c in cells) or not all(y.air(cx, cz, h) for cx, cz in cells):
                    continue
                lean = y.beside(x, z, w, dd)
                if back and lean == 0:
                    continue
                far = min((math.hypot(x + w / 2 - a, z + dd / 2 - b) for a, b in done_centres(done)), default=9)
                spots.append((min(lean, 4) * 0.8 + min(far, 9) * 0.5 + (z + dd / 2) / m.sz * 1.5 + rnd.random() * 1.6, x, z))
        for _, x, z in sorted(spots, reverse=True)[:12]:
            old, carved = dict(m.blocks), set(m.carved)
            fn(m, x, z, rnd, *extras(kind, land))
            cells = {(x + i, z + k) for i in range(w) for k in range(dd)}
            now = y.reach()
            if before - now - cells or any(not touches(c, now) for c in things(m, cells, y.g)) or worse(m, off, was):
                m.blocks, m.carved = old, carved
                continue
            before = now
            y.taken |= {(cx + i, cz + k) for cx, cz in cells for i in range(-1, 2) for k in range(-1, 2)}
            done.append((kind, x + w / 2, z + dd / 2, w, dd))
            break
    trodden(y, done, rnd=random.Random(seed))
    bushes = plant(y, land, lvl, seed)
    if bushes and worse(m, off, was):
        for c in bushes:
            m.set(*c, None)
    return [k[0] for k in done]


# what lies about in upper storeys: on the decks of towers, and under the roofs of houses
DECK = {"": [barrel(), SU + "sack[open=false]", MC + "target[power=0]", barrel("east"), MC + "fletching_table"],
        "scythia": [barrel(), SU + "sack[open=false]", MC + "target[power=0]"]}
LOFT = {"": [SU + "sack[open=false]", barrel(), MC + "hay_block[axis=x]", pot(), SU + "fodder[layers=4]", MC + "loom[facing=south]", barrel("east"), SU + "sack[open=false]"],
        "carthage": [SU + "urn", pot(), SU + "sack[open=false]", barrel(), SU + "urn", MC + "loom[facing=south]"],
        "egypt": [SU + "urn", pot(), SU + "sack[open=false]", SU + "urn", barrel(), MC + "loom[facing=south]"],
        "illyria": [pot(), barrel(), SU + "sack[open=false]", SU + "urn", MC + "loom[facing=south]"]}
FLOORS = ("planks", "daub", "travertine", "sandstone", "brick", "stone", "andesite", "chalk", "kaolin", "mud", "cobble", "_log", "_wood", "tile", "quartz")


def rooms(m, y0):
    """Upper rooms: {y: list of sets of free floor cells}."""
    for y in range(y0, m.sy - 2):
        floor = set()
        for x in range(1, m.sx - 1):
            for z in range(1, m.sz - 1):
                under = m.get(x, y - 1, z).split("[")[0]
                if any(k in under for k in FLOORS) and not under.endswith(("_slab", "_stairs", "_wall", "_fence")) and m.get(x, y, z) == AIR and m.get(x, y + 1, z) == AIR \
                        and any(m.get(x, q, z) != AIR for q in range(y + 2, min(m.sy, y + 10))):
                    floor.add((x, z))
        while floor:
            q, room = [floor.pop()], set()
            while q:
                c = q.pop()
                room.add(c)
                for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    e = (c[0] + dx, c[1] + dz)
                    if e in floor:
                        floor.remove(e); q.append(e)
            if len(room) >= 12:
                yield y, room


def stock(m, off, land, rel):
    """Upper rooms with next to nothing in them get their stores: weapons and arrows on the decks, sacks and jars under the roof."""
    was, rnd, n = None, random.Random(sum(map(ord, land + rel.rstrip("12345")))), 0
    m.sy, tall = max(q[1] for q in m.blocks) + 2, m.sy
    for y, room in list(rooms(m, off[1] + 3)):
        edge = {(x + i, z + k) for x, z in room for i in (-1, 0, 1) for k in (-1, 0, 1)} - room
        if len(room) < 9 * (sum(any(k in m.get(x, y, z) for k in ("barrel", "chest", "bed", "sack", "loom", "shelf", "hay", "urn", "pot", "campfire", "table")) for x, z in edge) + 1):
            continue
        walls = sum(not thin(m.get(x, y + 1, z)) for x, z in edge)
        deck = walls * 10 < len(edge) * 6                               # open all round above the parapet
        goods = (DECK if deck else LOFT).get(land) or (DECK if deck else LOFT)[""]
        no = {(x + i, z + k) for x, z in edge | room for i in (-1, 0, 1) for k in (-1, 0, 1)
              if any(q in m.get(x, h, z) for h in (y - 1, y, y + 1) for q in ("ladder", "trapdoor", "_door", "gate"))} \
            | {(x + i, z + k) for x, z in edge for i in (-1, 0, 1) for k in (-1, 0, 1) if "_stairs" in m.get(x, y - 1, z) or "_stairs" in m.get(x, y, z)}
        spots = [c for c in sorted(room - no) if sum((c[0] + dx, c[1] + dz) in edge and not thin(m.get(c[0] + dx, y, c[1] + dz)) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        rnd.shuffle(spots)
        spots.sort(key=lambda c: -sum(not thin(m.get(c[0] + dx, y, c[1] + dz)) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))))      # corners first
        was = was or walk(m, off)
        placed = []
        for c in spots:
            if len(placed) >= max(2, len(room) // 8):
                break
            if any(abs(c[0] - a) + abs(c[1] - b) == 2 for a, b in placed):      # things stand together or well apart
                continue
            m.set(c[0], y, c[1], goods[(len(placed) + n) % len(goods)])
            if worse(m, off, was):
                m.set(c[0], y, c[1], None)
            else:
                placed.append(c)
        n += len(placed)
    m.sy = tall
    return n


def walk(m, off):
    """What check_ways has to say about the building as it stands now: (out of reach, only by jumping)."""
    import tempfile
    from check_ways import check
    with tempfile.NamedTemporaryFile(suffix=".blueprint") as f:
        sy = m.sy
        m.sy = max(q[1] for q in m.blocks) + 2
        m.save(f.name, "yard", off)
        m.sy = sy
        _, never, hop = check(f.name)
    return set(never), set(never) | set(hop)


def worse(m, off, was):
    never, hop = walk(m, off)
    return bool(never - was[0] or hop - was[1])


def extras(kind, land):
    if kind == "hides" and land in CLOTH:
        return (WOOD.get(land, "spruce"), CLOTH[land])
    if kind in ("cart", "bench", "fire") and land in WOOD:
        return (WOOD[land],)
    if kind == "rug" and land == "carthage":
        return ("purple", "yellow", "acacia")
    if kind == "rug" and land == "egypt":
        return ("light_blue", "yellow", "acacia")
    if kind == "oven" and land in ("egypt", "carthage"):
        return ("packed_mud", "mud_brick")
    return ()


def done_centres(done):
    return [(k[1], k[2]) for k in done]


def things(m, cells, g):
    return [c for c in cells if any(k in m.get(c[0], g + 1, c[1]) for k in ("furnace", "barrel", "cauldron", "campfire"))]


def touches(c, reach):
    return any((c[0] + dx, c[1] + dz) in reach for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def trodden(y, done, rnd):
    """Bare earth where people stand at their work."""
    m, g = y.m, y.g
    for kind, cx, cz, w, dd in done:
        if kind in ("oak", "apple", "birch", "plum", "olive", "palm", "cypress", "pomegranate", "stones", "pool") or kind.startswith("herbs"):
            continue
        for x in range(int(cx - w / 2) - 1, int(cx + w / 2) + 2):
            for z in range(int(cz - dd / 2), int(cz + dd / 2) + 2):
                if 0 <= x < m.sx and 0 <= z < m.sz and y.green(x, z) and rnd.random() < 0.5:
                    m.set(x, g, z, MC + ("coarse_dirt" if rnd.random() < 0.7 else "dirt_path" if y.air(x, z, 1) else "coarse_dirt"))


def plant(y, land, lvl, seed):
    """Grass and flowers in drifts: thick along walls, fences and stones, thin in the open, nothing on the ways."""
    m, g = y.m, y.g
    grasses, flowers, tall, bushes = PLANTS[land]
    rnd = random.Random(seed * 31 + lvl)
    ph = [rnd.random() * 6.3 for _ in range(4)]
    grown = []
    for x in range(m.sx):
        for z in range(m.sz):
            if not y.green(x, z) or m.get(x, g + 1, z) != AIR:
                continue
            solid = sum(1 for i in (-1, 0, 1) for k in (-1, 0, 1) if (i or k) and not thin(m.get(x + i, g + 1, z + k)) and 0 <= x + i < m.sx and 0 <= z + k < m.sz)
            way = any(not y.green(x + i, z + k) and thin(m.get(x + i, g + 1, z + k)) for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)) if 0 <= x + i < m.sx and 0 <= z + k < m.sz)
            drift = math.sin(x * 0.62 + ph[0]) + math.sin(z * 0.55 + ph[1]) + math.sin((x + z) * 0.41 + ph[2])      # -3 … 3
            p = 0.27 + 0.16 * drift + (0.2 if solid else 0) - (0.24 if way else 0)
            r = rnd.random()
            if r >= p:
                continue
            q = rnd.random()
            if q < 0.1 and solid >= 2 and not way and m.get(x, g + 2, z) == AIR and tall:
                n = name(tall[rnd.randrange(len(tall))])
                m.set(x, g + 1, z, n + "[half=lower]"); m.set(x, g + 2, z, n + "[half=upper]")
            elif q < 0.14 and solid >= 3 and not way and bushes and y.air(x, z, 3):
                m.set(x, g + 1, z, name(bushes[rnd.randrange(len(bushes))]) + LEAF)
                grown.append((x, g + 1, z))
            elif q < 0.44:
                k = int((math.sin(x * 0.31 + ph[3]) + math.sin(z * 0.37 + ph[1]) + 2) / 4 * len(flowers))      # one kind to a drift
                m.set(x, g + 1, z, name(flowers[max(0, min(len(flowers) - 1, k))]))
            else:
                m.set(x, g + 1, z, name(grasses[rnd.randrange(len(grasses))]))
    return grown
