"""The player's own house on the Palatine, in pieces that fit together (docs/systeme/haus-in-rom.md). See aeterna.py.

The ground is 61 by 45, the front looks south. In the middle the house itself: hall with the rain basin in front, garden court behind it.
On either side of both there is room for a wing. All doors are alike: three leaves, on the same lines, so every wing fits every place;
those on the right are turned round.

         wing (back left) | garden court | wing (back right)          z  1..21
         wing (front left)|     hall     | wing (front right)         z 22..42
                          |    street    |
"""
from aeterna import *
from urbs import window, bed, tree
from voxel import KEEP

AIR_ = None
W, D = 20, 21                                                          # a wing with its passage into the house (x = 19)
Z = 10                                                                 # middle of its door
LAUREL = MC + "flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]"
SHELF, ENCHANT, LECTERN = MC + "bookshelf", MC + "enchanting_table", MC + "lectern[facing={},has_book=false,powered=false]"
CANDLE = MC + "candle[candles={},lit=true,waterlogged=false]"
CARPET = MC + "{}_carpet"
CHEST = MC + "chest[facing={},type=single,waterlogged=false]"
DARK = MC + "dark_oak_planks"


class Look:
    """Materials of a wing: painted plaster under clay tiles, or marble under gold."""

    def __init__(self, rich):
        self.rich = rich
        self.wall = QUARTZ if rich else PLASTER
        self.band = PORPHYRY if rich else RED
        self.frieze = GOLD if rich else OCHRE
        self.foot = MARBLE if rich else STONE
        self.clay = GOLD if rich else o.TILE
        self.cap = GOLD if rich else CHISEL
        self.beam = GOLD if rich else DARK


class Room(Model):
    """A wing is drawn with walls at 0..18 by 0..20 and then loses one row across and two along, so that it keeps a margin for its cornice on
    the ground it has. Cells outside the walls are allowed; roofs are laid afterwards on the real walls."""

    def __init__(self, h, cx, cz):
        super().__init__(W + 6, h, D + 6)
        self.cx, self.cz, self.after, self.spots = cx, cz, [], []

    def set(self, x, y, z, s):
        super().set(x + 2, y, z + 2, s)

    def get(self, x, y, z):
        return super().get(x + 2, y, z + 2)

    def real(self, x, z):
        return x + 1 - (x > self.cx), z + 1 - (z > self.cz[0]) - (z > self.cz[1])

    def squeeze(self):
        m = Model(W, self.sy, D)
        m.spots = []
        for (x, y, z), s in self.blocks.items():
            x, z = x - 2, z - 2
            if x != self.cx and z not in self.cz:
                rx, rz = self.real(x, z)
                m.set(rx, y, rz, s)
        for kind, x, y, z, yaw in self.spots:
            if x != self.cx and z not in self.cz:
                m.spots.append((kind, self.real(x, z)[0], y, self.real(x, z)[1], yaw))
        for f in self.after:
            f(m)
        return m


def leaves(m, x, z, axis, y=1, wood="dark_oak", look=None, open_=False):
    """Door of three leaves in its marble frame; axis = 'x' if the wall runs along x. (x, z) = middle."""
    for k in (-2, -1, 0, 1, 2):
        px, pz = (x + k, z) if axis == "x" else (x, z + k)
        if abs(k) == 2:
            for yy in range(y, y + 4):
                m.set(px, yy, pz, PILLAR)
            m.set(px, y + 4, pz, CHISEL)
            continue
        m.set(px, y - 1, pz, MARBLE)
        if open_:
            for yy in (y, y + 1, y + 2):
                m.set(px, yy, pz, None)
        else:
            f = "south" if axis == "x" else "east"
            for h, yy in (("lower", y), ("upper", y + 1)):
                m.set(px, yy, pz, f"{MC}{wood}_door[facing={f},half={h},hinge={'left' if k < 0 else 'right'},open=false,powered=false]")
            m.set(px, y + 2, pz, slab("smooth_quartz", "top") if k else GOLD)
        m.set(px, y + 3, pz, GOLD if k == 0 else MARBLE)
        m.set(px, y + 4, pz, MARBLE)


def shell(m, L, h, x0=0, z0=0, x1=18, z1=20, step=6, windows=True, door=True, win=3, floor_=None):
    """Four walls with foot, band, windows between pilasters, frieze and cornice, floor of cut marble; h = height of the walls."""
    m.fill(x0, 0, z0, x1, 0, z1, STONE)
    if floor_ is None:
        floor(m, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 0, MARBLE, TRAVERTINE if not L.rich else DIORITE, GRANITE if not L.rich else PORPHYRY, 4, GOLD if L.rich else PORPHYRY)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (x in (x0, x1) or z in (z0, z1)):
                continue
            for y in range(1, h + 1):
                m.set(x, y, z, L.foot if y == 1 else L.band if y == 2 else L.frieze if y == h else L.wall)
    xs, zs = [x for x in range(x0, x1 + 1) if (x - x0) % step == 0 or x == x1], [z for z in range(z0, z1 + 1) if (z - z0) % 5 == 0 or z == z1]
    for x, z in [(x, z) for x in xs for z in (z0, z1)] + [(x, z) for x in (x0, x1) for z in zs]:
        for y in range(1, h + 1):
            m.set(x, y, z, L.foot if y == 1 else L.cap if y == h else PILLAR)
    if windows:
        for x in range(x0 + 3, x1 - 1, step):
            for z, f in ((z0, "north"), (z1, "south")):
                tall(m, x, 3, z, f, win, L)
        for z in (z0 + 7, z0 + 13):
            tall(m, x0, 3, z, "west", win, L)
        for z in (z0 + 3, z1 - 3):
            tall(m, x0, 3, z, "west", win, L)
    d.cornice(m, x0, z0, x1, z1, h)
    d.plinth_step(m, x0, z0, x1, z1, 1)
    if door:
        leaves(m, x1, (z0 + z1) // 2, "z")
        for z in range(z0, z1 + 1):                                    # the wall of the house is opened for the passage, everything else of it stays
            for y in range(0, 6):
                m.set(x1 + 1, y, z, KEEP)
        mid = (z0 + z1) // 2
        for k in (-2, -1, 0, 1, 2):
            for y in range(0, 5):
                m.set(x1 + 1, y, mid + k, MARBLE if y in (0, 4) else PILLAR if abs(k) == 2 else None)
        m.set(x1 + 1, 4, mid, GOLD)


def tall(m, x, y, z, facing, h, L):
    """Tall window with a marble sill and a small gilded head."""
    for k in range(h):
        m.set(x, y + k, z, PANE)
    m.set(x, y + h, z, L.cap)
    dx, dz = d.STEP[facing]
    m.set(x + dx, y - 1, z + dz, slab("smooth_quartz", "top"))
    m.set(x + dx, y + h, z + dz, stairs("smooth_quartz", d.OPP[facing], "top"))


def ceiling(m, L, y, x0=1, z0=1, x1=17, z1=19):
    """Coffers: beams with gilded roses between them."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            u, v = (x - x0) % 4, (z - z0) % 4
            m.set(x, y, z, L.beam if u == 0 or v == 0 else GOLD if (u, v) == (2, 2) else QUARTZ if L.rich else MC + "spruce_planks")


def roof(m, L, h, free=lambda x, z: False, box=None):
    """`free` = columns that go up through the roof; `box` = the same as a rectangle on the real ground (x0, z0, x1, z1)."""
    out = {m.real(x, z) for x in range(-1, 20) for z in range(-1, 22) if free(x, z)}
    if box:
        out |= {(x, z) for x in range(box[0], box[2] + 1) for z in range(box[1], box[3] + 1)}

    def lay(r):
        loft = Model(r.sx, r.sy, r.sz)
        o.hipped(loft, 1, 1, 18, 19, h + 1, 1, (), L.clay)
        for (x, y, z), s in loft.blocks.items():
            if (x, z) not in out and r.get(x, y, z) == AIR:
                r.set(x, y, z, s)
        if L.rich:
            for x, z in ((1, 1), (18, 1), (1, 19), (18, 19)):
                r.set(x, h + 2, z, CHISEL); r.set(x, h + 3, z, URN)
    m.after.append(lay)


def clerestory(m, L, h, box, rise=5):
    """The middle of a hall raised above the roof, with windows all round: light from above."""
    x0, z0, x1, z1 = box

    def lay(r):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                edge = x in (x0, x1) or z in (z0, z1)
                corner = x in (x0, x1) and z in (z0, z1)
                for y in range(h + 1, h + rise + 4):
                    k = (x - x0) if z in (z0, z1) else (z - z0)
                    if not edge:
                        r.set(x, y, z, L.beam if y == h + rise + 3 and (k % 3 == 0) else DARK if y == h + rise + 3 else None)
                    else:
                        r.set(x, y, z, PILLAR if corner or k % 3 == 0 else L.frieze if y == h + rise + 3 else PANE if h + rise - 1 <= y <= h + rise + 1 else L.wall)
        d.cornice(r, x0, z0, x1, z1, h + rise + 3)
        o.hipped(r, x0, z0, x1, z1, h + rise + 4, 1, (), L.clay)
        top = max(y for (x, y, z) in r.blocks if x0 <= x <= x1 and z0 <= z <= z1)
        r.set((x0 + x1) // 2, top + 1, (z0 + z1) // 2, URN)
    roof(m, L, h, box=box)
    m.after.append(lay)


def battlements(m, L, h):
    """A flat roof one can stand on, with a parapet, four small corner towers and the standards of the legion."""
    def lay(r):
        for x in range(1, 19):
            for z in range(1, 20):
                r.set(x, h + 2, z, STONE if not L.rich else MARBLE)
                e = min(x - 1, 18 - x, z - 1, 19 - z)
                if e == 0:
                    r.set(x, h + 3, z, L.wall); r.set(x, h + 4, z, L.wall if (x + z) % 2 else slab("smooth_quartz"))
        d.cornice(r, 1, 1, 18, 19, h + 2)
        for x0 in (1, 15):
            for z0 in (1, 16):
                for x in range(x0, x0 + 4):
                    for z in range(z0, z0 + 4):
                        edge = x in (x0, x0 + 3) or z in (z0, z0 + 3)
                        for y in range(h + 3, h + 8):
                            way = y < h + 5 and (x == (x0 + 3 if x0 == 1 else x0) and z in (z0 + 1, z0 + 2))
                            r.set(x, y, z, None if way or not edge else PILLAR if x in (x0, x0 + 3) and z in (z0, z0 + 3) else L.band if y == h + 3 else L.frieze if y == h + 7 else L.wall)
                d.cornice(r, x0, z0, x0 + 3, z0 + 3, h + 7)
                for x in range(x0 - 1, x0 + 5):
                    for z in range(z0 - 1, z0 + 5):
                        k = min(x - x0 + 1, x0 + 4 - x, z - z0 + 1, z0 + 4 - z)
                        r.set(x, h + 8, z, L.clay if L.rich else MC + "bricks") if k else None
                        r.set(x, h + 9, z, L.clay if L.rich else MC + "bricks") if k == 2 else None
                r.set(x0 + 1, h + 10, z0 + 1, GOLD); r.set(x0 + 2, h + 10, z0 + 2, GOLD)
        for x, z in ((9, 1), (9, 19), (1, 10), (18, 10)):                   # standards
            for y in range(h + 4, h + 8):
                r.set(x, y, z, d.fence("dark_oak") if y > h + 4 else CHISEL)
            r.set(x, h + 8, z, GOLD)
            f = {(9, 1): "north", (9, 19): "south", (1, 10): "west", (18, 10): "east"}[(x, z)]
        d.brazier(r, 10, h + 3, 10)
        for y in range(1, h + 3):                                           # up there by a ladder beside the door
            r.set(17, y, 4, MC + "ladder[facing=west,waterlogged=false]")
        r.set(17, h + 3, 4, None); r.set(17, h + 4, 4, None)
    m.after.append(lay)


def altana(m, L, h, box):
    """An open room on the roof, columns all round, for summer evenings."""
    x0, z0, x1, z1 = box

    def lay(r):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                edge = x in (x0, x1) or z in (z0, z1)
                r.set(x, h + 2, z, L.wall if edge else DARK if (x + z) % 2 else MC + "spruce_planks")
                for y in range(h + 3, h + 9):
                    post = edge and ((x - x0) % 3 == 0 if z in (z0, z1) else (z - z0) % 4 == 0)
                    r.set(x, y, z, None if not edge else L.wall if y <= h + 4 else (GOLD if y == h + 8 else o.pillar("full_pillar", MARBLE, "blockypillar")) if post else d.wall_post("diorite") if y == h + 5 else L.frieze if y == h + 8 else None)
        d.cornice(r, x0, z0, x1, z1, h + 8)
        o.hipped(r, x0, z0, x1, z1, h + 9, 1, (), L.clay)
        for x in range(x0 + 1, x1):
            for z in range(z0 + 1, z1):
                if r.get(x, h + 9, z) == AIR or True:
                    r.set(x, h + 9, z, DARK)
        for z in (z0 + 2, z0 + 4, z0 + 6):
            r.set(x0 + 1, h + 3, z, stairs("dark_oak", "west")); r.spots.append((SIT, x0 + 1, h + 3, z, 270))
        r.set(x0 + 3, h + 3, z0 + 4, slab("dark_oak", "top")); r.set(x0 + 3, h + 4, z0 + 4, CANDLE.format(3))
        r.set(x0 + 5, h + 8, (z0 + z1) // 2, d.lantern(True)) if False else None
        for x, z in ((x0 + 1, z0 + 1), (x0 + 1, z1 - 1), (x1 - 1, z1 - 1)):
            r.set(x, h + 3, z, planter())
        glow(r, x0 + 2, h + 6, z0 + 2, x1 - 2, h + 6, z1 - 2, 4, 12)
        for y in range(1, h + 4):                                           # ladder from the passage behind the door
            r.set(16, y, 8, MC + "ladder[facing=south,waterlogged=false]")
        r.set(16, h + 3, 8, None); r.set(16, h + 2, 7, L.wall if L.rich else STONE); r.set(16, h + 1, 7, L.wall)
    roof(m, L, h, box=box)
    m.after.append(lay)


def temple_roof(m, L, h):
    """Gables like those of a temple towards the street and the garden, with painted grounds and figures on their corners."""
    def lay(r):
        g = Model(r.sx, r.sy, r.sz)
        o.gable(g, 1, 1, 18, 19, h + 1, axis="z", overhang=1, fill=PORPHYRY if L.rich else RED, clay=L.clay, marble=True)
        for (x, y, z), s in g.blocks.items():
            if r.get(x, y, z) == AIR or y > h + 1:
                r.set(x, y, z, s)
        for z in (1, 19):
            for x, y in ((9, h + 4), (10, h + 4), (9, h + 5), (10, h + 5), (8, h + 4), (11, h + 4), (9, h + 6), (10, h + 6), (9, h + 3), (10, h + 3)):
                r.set(x, y, z, GOLD)
        top = max(y for (x, y, z) in r.blocks)
        for z in (0, 20):
            for x in (9, 10):
                r.set(x, top + 1, z, GOLD)
            for x in (1, 18):
                r.set(x, h + 3, z, URN) if r.get(x, h + 2, z) != AIR else None
    m.after.append(lay)


def chimneys(m, L, h):
    """Two stout chimneys over the furnaces; there is always somebody at work here."""
    def lay(r):
        for x in (8, 13):
            for y in range(h + 2, h + 10):
                for dx in (0, 1):
                    for z in (3, 4):
                        r.set(x + dx, y, z, BRICK if y not in (h + 8, h + 5) else MARBLE)
            for dx in (0, 1):
                for z in (3, 4):
                    r.set(x + dx, h + 10, z, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]" if (dx + z) % 2 else MC + "brick_slab[type=bottom,waterlogged=false]")
    clerestory(m, L, h, (6, 7, 13, 13), 4)
    m.after.append(lay)


CUTS = {"bibliotheca": (13, (4, 16)), "turris": (15, (2, 18)), "triclinium": (11, (6, 14)), "armamentarium": (16, (5, 15)), "balneum": (15, (2, 18)), "cubicula": (12, (3, 17)), "sacrarium": (9, (4, 16)),
        "viridarium": (14, (5, 15)), "officina": (9, (4, 16)), "tabularium": (14, (4, 16))}


def wing(name, rich, height=26):
    return Room(height, *CUTS[name]), Look(rich)


def table(m, x0, z0, x1, z1, y=1, cloth="red"):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m.set(x, y, z, stairs("dark_oak", "west" if x == x0 else "east", "top") if x in (x0, x1) and x1 > x0 else slab("dark_oak", "top"))
            m.set(x, y + 1, z, CARPET.format(cloth))


def chair(m, x, y, z, facing, wood="dark_oak"):
    """Somebody who sits here looks to `facing`."""
    m.set(x, y, z, stairs(wood, d.OPP[facing]))
    spot(m, SIT, x, y, z, facing)


def armour_stand_place(m, x, z):
    """Mark for the game: a stand with a suit of armour comes here (RomeHouse)."""
    m.set(x, 1, z, MC + "polished_blackstone_slab[type=bottom,waterlogged=false]")


# ------------------------------------------------------------------------------------------------ wings

def bibliotheca(rich):
    """Library: a high hall with a gallery round it, books up to the ceiling, reading tables under a dome of light, Minerva at the end."""
    m, L = wing("bibliotheca", rich)
    H = 10
    shell(m, L, H, win=5)
    # books in both storeys, between columns
    for z in range(1, 20):
        for x in (1,):
            if z % 6 in (1, 2, 4, 5) and z not in (Z - 1, Z, Z + 1):
                for y in (1, 2, 3):
                    m.set(x, y, z, SHELF)
                for y in (6, 7, 8):
                    m.set(x, y, z, SHELF)
    for x in range(2, 17):
        for z in (1, 19):
            if x % 6 != 3:
                for y in (1, 2, 3, 6, 7, 8):
                    m.set(x, y, z, SHELF)
    # gallery on columns, with a railing and a stair in the corner
    for x in range(1, 18):
        for z in range(1, 20):
            e = min(x - 1, 17 - x, z - 1, 19 - z)
            if e <= 2 and m.get(x, 5, z) == AIR:
                m.set(x, 5, z, MARBLE if e == 2 else DARK); m.set(x, 4, z, slab("smooth_quartz", "top") if e == 2 else None)
            if e == 2:
                m.set(x, 6, z, d.wall_post("diorite") if (x + z) % 2 else MC + "iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
    for x, z in [(x, z) for x in (3, 9, 15) for z in (3, 17)] + [(x, z) for x in (3, 15) for z in (8, 12)]:
        for y in range(1, 5):
            m.set(x, y, z, PORPHYRY if y == 1 else GOLD if y == 4 else o.pillar("full_pillar", MARBLE, "blockypillar"))
        for y in range(6, H + 1):
            m.set(x, y, z, PILLAR if y < H else GOLD)
    for k in range(5):                                                      # stair up along the back
        m.set(5 + k, 1 + k, 2, stairs("dark_oak", "east")); m.set(5 + k, k, 2, DARK) if k else None
        for y in range(2 + k, 7 + k):
            m.set(5 + k, y, 2, None) if y > 1 + k else None
    for x in range(5, 10):
        m.set(x, 6, 3, m.get(4, 6, 3) if x % 2 else d.wall_post("diorite"))
        if x < 9:
            m.set(x, 5, 2, None if x < 9 and m.get(x, 5, 2) == DARK and x != 9 else m.get(x, 5, 2))
    m.set(9, 5, 2, stairs("dark_oak", "east")); m.set(4, 6, 2, d.wall_post("diorite"))
    # desks, enchanting place, globe
    for z in (6, 14):
        table(m, 7, z, 11, z, cloth="green")
        m.set(9, 2, z, CANDLE.format(3)); m.set(7, 2, z, MC + "lectern[facing=west,has_book=false,powered=false]") if False else None
        for x in (8, 10):
            chair(m, x, 1, z - 1, "south"); chair(m, x, 1, z + 1, "north")
    for z in (Z - 3, Z + 3):
        m.set(5, 1, z, LECTERN.format("east")); m.set(13, 1, z, LECTERN.format("west"))
    m.set(9, 1, Z, ENCHANT)
    for x in (8, 10):
        for z in (Z - 1, Z + 1):
            m.set(x, 0, z, GOLD)
    # Minerva in her niche at the far end
    m.fill(1, 1, Z - 1, 1, 1, Z + 1, PORPHYRY); m.set(1, 2, Z, CHISEL)
    m.set(1, 3, Z, STATUE.format("east"))
    for z in (Z - 1, Z + 1):
        m.set(1, 2, z, CANDLE.format(3))
    ceiling(m, L, H + 1)
    # lantern of glass over the ridge, a shaft of light down into the hall
    for x in range(7, 12):
        for z in range(Z - 2, Z + 3):
            edge, corner = x in (7, 11) or z in (Z - 2, Z + 2), x in (7, 11) and z in (Z - 2, Z + 2)
            for y in range(H + 1, H + 10):
                m.set(x, y, z, None if not edge else L.wall if y < H + 5 else PILLAR if corner else MARBLE if y == H + 9 or y == H + 5 else PANE)
            if y == H + 9 and not edge:
                m.set(x, H + 9, z, MARBLE)
    d.cornice(m, 7, Z - 2, 11, Z + 2, H + 9)
    roof(m, L, H, lambda x, z: 7 <= x <= 11 and Z - 2 <= z <= Z + 2)
    dome_small(m, 9, Z, H + 10, 2.6, PATINA if not rich else GOLD)
    for x, z in ((9, 7), (9, 13)):
        chandelier(m, x, H, z, 2)
    glow(m, 3, 2, 3, 15, 8, 17, 6, 13)
    return m.squeeze()


def dome_small(m, cx, cz, y, r, block, finial=GOLD):
    for dy in range(0, 4):
        q = math.sqrt(max(0, r * r - dy * dy)) if dy <= r else 0
        if q > 0.4:
            disc(m, cx, cz, q, y + dy, block)
    top = max(yy for yy in range(m.sy) if m.get(cx, yy, cz) != AIR) + 1
    m.set(cx, top, cz, finial)


def turris(rich):
    """Tower: a low vaulted hall with trophies, above it a square tower with a map room, a study of the stars and an open gallery on top."""
    m, L = wing("turris", rich, 42)
    H = 6
    shell(m, L, H, win=2)
    ceiling(m, L, H + 1)
    # tower 11 x 11 over the outer half, walls through the hall below as four piers
    a0, a1, b0, b1, T = 1, 11, 5, 15, 25
    roof(m, L, H, lambda x, z: a0 <= x <= a1 and b0 <= z <= b1)
    for y in range(H + 1, T + 1):
        for x in range(a0, a1 + 1):
            for z in range(b0, b1 + 1):
                if x in (a0, a1) or z in (b0, b1):
                    corner = x in (a0, a1) and z in (b0, b1)
                    m.set(x, y, z, PILLAR if corner else L.frieze if y in (13, 19, T) else L.band if y in (14, 20) else L.wall)
                else:
                    m.set(x, y, z, None)
    for (x, z) in ((a0, b0), (a1, b0), (a0, b1), (a1, b1)):
        for y in range(1, H + 1):
            m.set(x, y, z, PILLAR if y > 1 else L.foot) if x > 1 else None
    for y in (13, 19, T):
        d.cornice(m, a0, b0, a1, b1, y)
        for x, z in ((a0, b0), (a1, b0), (a0, b1), (a1, b1)):
            m.set(x, y, z, L.cap)
    for y in (H + 1, 13, 19):                                              # floors
        for x in range(a0 + 1, a1):
            for z in range(b0 + 1, b1):
                m.set(x, y, z, DARK if (x + z) % 2 or y > H + 1 else MC + "spruce_planks")
    for y0 in (9, 15, 21):                                                 # windows in pairs, with a pillar between them
        for k in (4, 8):
            for z, f in ((b0, "north"), (b1, "south")):
                tall(m, k, y0, z, f, 2, L)
        for k in (8, 12):
            for x, f in ((a0, "west"), (a1, "east")):
                tall(m, x, y0, k, f, 2, L) if y0 > 9 or f == "west" else None
    # ladder with a hatch through all floors
    for y in range(1, T + 2):
        m.set(2, y, 13 + 1, MC + "ladder[facing=east,waterlogged=false]" if False else None) if False else None
    lx, lz = 6, b1 - 1
    for y in range(1, T + 1):
        m.set(lx, y, lz + 1, m.get(lx, y, lz + 1) if y > H else L.wall)
        m.set(lx, y, lz, MC + "ladder[facing=north,waterlogged=false]")
        if y > H + 1 and m.get(lx, y, lz + 1) == PANE:
            m.set(lx, y, lz + 1, L.wall)
    for x in (lx - 1, lx + 1):
        for y in range(1, H + 1):
            m.set(x, y, lz + 1, PILLAR)
    # ground floor: trophies
    for z in (3, 17):
        m.set(5, 1, z, CHISEL); m.set(5, 2, z, STATUE.format("south" if z < 9 else "north")); m.set(12, 1, z, CHISEL); m.set(12, 2, z, STATUE.format("south" if z < 9 else "north"))
    mosaic(m, 5, 8, 12, 12)
    for x, z in ((14, 3), (14, 17), (3, 3), (3, 17)):
        lamp(m, x, 1, z, 3)
    m.set(1, 3, 10, None) if False else None
    for z in (8, 12):
        m.set(1, 1, z, MC + "polished_blackstone_wall") if False else None
    # map room
    y = H + 2
    table(m, 4, 8, 8, 12, y, "brown")
    m.set(6, y + 1, 10, MC + "cartography_table"); m.set(6, y, 10, DARK)
    for x, z in ((5, 9), (7, 11)):
        m.set(x, y + 1, z, CANDLE.format(2))
    for z in (8, 10, 12):
        chair(m, 3, y, z, "east"); chair(m, 9, y, z, "west")
    for x in (3, 4, 5, 7, 8, 9):
        for yy in (y, y + 1):
            m.set(x, yy, b0 + 1, SHELF) if x not in (4, 8) or yy == y else None
    chandelier(m, 6, 12, 10, 1)
    # study of the stars
    y = 14
    for x in range(a0 + 1, a1):
        for z in range(b0 + 1, b1):
            if (x, z) != (lx, lz):                                          # the ladder goes on through it
                m.set(x, 18, z, MC + ("blue_concrete" if (x * 7 + z * 11) % 9 else "sea_lantern"))
    m.fill(5, y, 9, 7, y, 11, MARBLE); m.set(6, y + 1, 10, GOLD); m.set(6, y + 2, 10, MC + "end_rod[facing=up]")
    for x, z in ((5, 10), (7, 10), (6, 9), (6, 11)):
        m.set(x, y + 1, z, MC + "amethyst_cluster[facing=up,waterlogged=false]") if rich else m.set(x, y + 1, z, CANDLE.format(2))
    m.set(3, y, 7, LECTERN.format("east")); m.set(9, y, 7, MC + "brewing_stand[has_bottle_0=false,has_bottle_1=false,has_bottle_2=false]"); m.set(9, y, 6, CHEST.format("west")); m.set(3, y, 13, ENCHANT)
    for z in (9, 11):
        m.set(2, y, z, SHELF); m.set(2, y + 1, z, SHELF)
    m.set(2, y, 10, SHELF); m.set(2, y + 1, 10, JAR)
    # bedroom under the gallery
    y = 20
    for z in (9, 10):                                                      # double bed under a canopy between two windows
        m.set(9, y, z, MC + "blue_bed[facing=east,occupied=false,part=foot]"); m.set(10, y, z, MC + "blue_bed[facing=east,occupied=false,part=head]")
    for z in (8, 11):
        for yy in range(y, y + 3):
            m.set(8, yy, z, d.fence("dark_oak"))
    for x in (8, 9, 10):
        for z in (8, 9, 10, 11):
            m.set(x, y + 3, z, MC + ("yellow_wool" if x == 8 else "blue_wool"))
    m.set(10, y, 8, BARREL); m.set(10, y + 1, 8, CANDLE.format(3)); m.set(10, y, 11, BARREL); m.set(10, y + 1, 11, CANDLE.format(2))
    for x in range(4, 8):
        for z in range(8, 12):
            m.set(x, y, z, CARPET.format("blue" if x in (4, 7) or z in (8, 11) else "yellow"))
    for z in (9, 11):                                                      # books round a small god, a desk at the window, chests
        m.set(2, y, z, SHELF); m.set(2, y + 1, z, SHELF); m.set(2, y + 2, z, JAR)
    m.set(2, y, 10, CHISEL); m.set(2, y + 1, 10, STATUE.format("east"))
    for x in (5, 6, 7):
        m.set(x, y, 6, slab("dark_oak", "top"))
    m.set(5, y + 1, 6, CANDLE.format(2)); m.set(7, y + 1, 6, JAR); chair(m, 6, y, 7, "north")
    m.set(2, y, 6, planter()); m.set(10, y, 6, planter()); m.set(2, y, 14, planter()); m.set(9, y, 14, CHEST.format("north")); m.set(10, y, 14, SHELF); m.set(10, y + 1, 14, JAR)
    chandelier(m, 6, T, 10, 1)
    # open gallery with columns under a pyramid
    for x in range(a0 - 1, a1 + 2):
        for z in range(b0 - 1, b1 + 2):
            m.set(x, T + 1, z, MARBLE if (x, z) != (lx, lz) else MC + "ladder[facing=north,waterlogged=false]")
            if x in (a0 - 1, a1 + 1) or z in (b0 - 1, b1 + 1):
                m.set(x, T + 2, z, d.wall_post("diorite") if (x + z) % 2 else slab("smooth_quartz"))
    m.set(lx, T + 1, lz + 1, MARBLE)
    for x in (a0 - 1, 3, 6, 9, a1 + 1):
        for z in (b0 - 1, 7, 10, 13, b1 + 1):
            if x in (a0 - 1, a1 + 1) or z in (b0 - 1, b1 + 1):
                for y in range(T + 2, T + 6):
                    m.set(x, y, z, o.pillar("full_pillar", MARBLE, "blockypillar") if y < T + 5 else L.cap)
    for x in range(a0 - 1, a1 + 2):
        for z in range(b0 - 1, b1 + 2):
            m.set(x, T + 6, z, L.frieze if x in (a0 - 1, a1 + 1) or z in (b0 - 1, b1 + 1) else DARK)
    top = o.hipped(m, a0 - 1, b0 - 1, a1 + 1, b1 + 1, T + 7, 1, (), L.clay)
    m.set(6, top + 1, 10, GOLD); m.set(6, top + 2, 10, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    d.brazier(m, 6, T + 2, 10)
    spot(m, VIEW, 3, T + 2, 10, "west"); spot(m, VIEW, 9, T + 2, 7, "east")
    glow(m, 3, 3, 3, 15, 5, 17, 6, 13); glow(m, 3, H + 3, 7, 9, 23, 13, 6, 12)
    return m.squeeze()


def triclinium(rich):
    """Banquet hall: three broad couches round the tables, a mosaic, a stage for the flute players, kitchen and wine behind a screen."""
    m, L = wing("triclinium", rich)
    H = 8
    shell(m, L, H, win=4)
    mosaic(m, 4, 4, 14, 16)
    for z in range(5, 16):                                                  # couches along the far side and both ends
        m.set(3, 1, z, MARBLE); m.set(4, 1, z, stairs("red_nether_brick", "west") if False else stairs("dark_oak", "west")); m.set(3, 2, z, CARPET.format("red" if z % 4 else "yellow"))
        spot(m, SIT, 4, 1, z, "east") if z % 3 == 0 else None
    for x in range(5, 11):
        for z, f in ((5, "south"), (15, "north")):
            zz = z - 1 if z == 5 else z + 1
            m.set(x, 1, zz, MARBLE); m.set(x, 1, z, stairs("dark_oak", d.OPP[f])); m.set(x, 2, zz, CARPET.format("red" if x % 4 else "yellow"))
            spot(m, SIT, x, 1, z, f) if x % 2 else None
    table(m, 7, 8, 9, 12, cloth="white")
    for z, s in ((8, MC + "cake[bites=0]"), (9, JAR), (10, CANDLE.format(4)), (11, MC + "melon"), (12, URN)):
        m.set(8, 2, z, s)
    for z, s in ((8, SU + "jar"), (10, MC + "flower_pot"), (12, MC + "potted_red_tulip")):
        m.set(7, 2, z, s) if z != 10 else None
    # columns that carry the ceiling
    for x, z in ((6, 2), (12, 2), (6, 18), (12, 18)):
        for y in range(1, H + 1):
            m.set(x, y, z, PORPHYRY if y == 1 else GOLD if y == H else o.pillar("full_pillar", GIALLO if rich else MARBLE, "blockypillar"))
    # stage by the south wall, kitchen by the north wall
    for x in range(7, 12):
        m.set(x, 1, 19, MARBLE); m.set(x, 1, 18, slab("smooth_quartz"))
    m.set(9, 2, 19, MC + "note_block[instrument=harp,note=0,powered=false]"); m.set(7, 2, 19, d.fence("dark_oak")); m.set(7, 3, 19, GOLD); m.set(11, 2, 19, d.fence("dark_oak")); m.set(11, 3, 19, GOLD)
    for x, s in ((14, MC + "smoker[facing=south,lit=false]"), (15, MC + "furnace[facing=south,lit=false]"), (16, MC + "crafting_table"), (17, BARREL)):
        m.set(x, 1, 1, s)
    for z in (2, 3, 4):
        m.set(17, 1, z, BARREL if z != 3 else CHEST.format("west")); m.set(17, 2, z, JAR if z != 3 else None)
    m.set(14, 2, 1, slab("smooth_quartz")); m.set(15, 2, 1, POT); m.set(16, 2, 1, JAR)
    for z in (16, 17, 18, 19):
        m.set(17, 1, z, MC + "barrel[facing=west,open=false]"); m.set(17, 2, z, MC + "barrel[facing=west,open=false]") if z != 16 else None
    for y in range(1, 4):
        for x in (13,):
            m.set(x, y, 3, MC + "dark_oak_trapdoor[facing=south,half=bottom,open=true,powered=false,waterlogged=false]"); m.set(x, y, 17, MC + "dark_oak_trapdoor[facing=north,half=bottom,open=true,powered=false,waterlogged=false]")
    for z, f in ((1, "south"), (19, "north")):
        m.set(3, 1, z, CHISEL); m.set(3, 2, z, STATUE.format(f))
    # rose garlands of banners between the windows
    for z in (5, 15):
        put(m, 1, 6, z, MC + "red_wall_banner[facing=east]")
    ceiling(m, L, H + 1)
    clerestory(m, L, H, (5, 5, 14, 15))
    chandelier(m, 15, H, 10, 2)
    glow(m, 3, 3, 3, 15, 6, 17, 6, 13)
    return m.squeeze()


def armamentarium(rich):
    """Armoury: suits of armour in niches, racks with shields, forge and whetstone, a short range with targets, chests under the standards."""
    m, L = wing("armamentarium", rich)
    H = 7
    shell(m, L, H, win=2, floor_=1)
    for x in range(1, 18):
        for z in range(1, 20):
            m.set(x, 0, z, MC + "polished_blackstone" if (x // 2 + z // 2) % 2 else GRANITE)
    # niches for armour on the far wall
    for z in (3, 6, 14, 17):
        m.set(1, 0, z, GOLD)
        armour_stand_place(m, 1, z)
        for dz in (-1, 1):
            for y in (1, 2, 3):
                m.set(1, y, z + dz, o.pillar("full_pillar", PORPHYRY, "blockypillar") if y < 3 else GOLD)
        m.set(1, 4, z, GOLD) if False else None
    m.fill(1, 1, Z - 1, 1, 1, Z + 1, PORPHYRY); m.set(1, 2, Z, CHISEL); m.set(1, 3, Z, STATUE.format("east"))
    for z in (Z - 2, Z + 2):
        put(m, 1, 5, z, MC + "red_wall_banner[facing=east]")
    # forge along the north wall
    for x, s in ((4, MC + "blast_furnace[facing=south,lit=true]"), (5, MC + "furnace[facing=south,lit=true]"), (6, MC + "anvil[facing=west]"), (8, MC + "smithing_table"), (9, MC + "crafting_table"), (10, MC + "grindstone[face=floor,facing=south]"),
                 (12, MC + "fletching_table"), (13, CHEST.format("south")), (14, CHEST.format("south")), (15, BARREL)):
        m.set(x, 1, 1, s)
    for y in range(2, H + 1):
        m.set(4, y, 1, BRICK); m.set(5, y, 1, BRICK) if y < 4 else None
    m.set(8, 2, 1, LAMP); m.set(12, 2, 1, JAR)
    m.set(7, 1, 2, MC + "water_cauldron[level=3]")
    # range along the south wall
    for x in range(3, 16):
        m.set(x, 0, 18, MC + "sand"); m.set(x, 0, 17, MC + "sand"); m.set(x, 1, 16, d.fence("dark_oak")) if x not in (14, 15) else None
    for z in (17, 18):
        m.set(2, 1, z, MC + "hay_block[axis=y]"); m.set(2, 2, z, MC + "target"); m.set(2, 3, z, MC + "hay_block[axis=y]")
    for x in (6, 10):
        m.set(x, 1, 18, d.fence("spruce")); m.set(x, 2, 18, MC + "hay_block[axis=x]"); m.set(x, 3, 18, MC + "carved_pumpkin[facing=east]")
    # tables with plans, benches, banners between windows
    table(m, 7, 8, 11, 11, cloth="red")
    m.set(8, 2, 9, MC + "cartography_table") if False else m.set(8, 2, 9, CANDLE.format(3)); m.set(10, 2, 10, LAMP)
    for x in (8, 10):
        chair(m, x, 1, 7, "south"); chair(m, x, 1, 12, "north")
    for x in (6, 12):
        for z in (6, 14):
            for y in range(1, H + 1):
                m.set(x, y, z, STONE if y == 1 else GOLD if y == H else o.pillar("full_pillar", PORPHYRY, "blockypillar"))
            put(m, x, 4, z + 1, MC + "yellow_wall_banner[facing=south]") if z == 6 else put(m, x, 4, z - 1, MC + "yellow_wall_banner[facing=north]")
    for z in (2, 3, 4):
        m.set(17, 1, z, CHEST.format("west")) if z != 3 else None
    m.set(17, 1, 6, MC + "ender_chest[facing=west,waterlogged=false]"); m.set(17, 1, 14, CHEST.format("west")); m.set(17, 1, 16, BARREL)
    ceiling(m, L, H + 1)
    battlements(m, L, H)
    chandelier(m, 9, H, 10, 2)
    glow(m, 3, 3, 3, 15, 5, 17, 6, 12)
    return m.squeeze()


def balneum(rich):
    """Bath: a warm pool under a dome with steam, a cold plunge, benches along coloured marble, oil and towels."""
    m, L = wing("balneum", rich, height=30)
    H = 7
    shell(m, L, H, win=2)
    for x in range(1, 18):
        for z in range(1, 20):
            for y in (1, 2, 3):
                if x == 1 or z in (1, 19):
                    if m.get(x, y, z) == AIR:
                        pass
    # warm pool, two steps down, round the middle: its water stands level with the floor
    cx, cz = 7, 10
    for x in range(1, 16):
        for z in range(2, 19):
            q = math.hypot(x - cx, z - cz)
            if q <= 6.4:
                rim = q > 5.4
                m.set(x, 1, z, MARBLE if rim else WATER)
                m.set(x, 0, z, MARBLE if rim else SERPENTINE if int(q) % 2 else GIALLO)
            elif q <= 7.4 and 1 <= x <= 17:
                m.set(x, 1, z, slab("smooth_quartz")) if m.get(x, 1, z) == AIR else None
    m.set(cx, 0, cz, MC + "magma_block") if False else None
    m.set(cx, 1, cz, CHISEL); m.set(cx, 2, cz, URN)
    for a in range(0, 360, 60):                                             # columns that carry the dome
        x, z = cx + round(7.0 * math.cos(math.radians(a + 30))), cz + round(7.6 * math.sin(math.radians(a + 30)))
        if 1 <= x <= 16 and 1 <= z <= 19:
            for y in range(1, H + 1):
                m.set(x, y, z, MARBLE if y == 1 else GOLD if y == H else o.pillar("full_pillar", PORPHYRY, "blockypillar"))
    # cold plunge and dressing corner on the side of the door
    for x in range(14, 17):
        for z in range(15, 19):
            pass
    m.fill(13, 1, 15, 17, 1, 19, MARBLE); m.fill(14, 1, 16, 16, 1, 18, WATER); m.fill(14, 0, 16, 16, 0, 18, SERPENTINE)
    m.set(13, 1, 17, stairs("smooth_quartz", "east")); m.set(17, 2, 17, CHISEL); m.set(17, 3, 17, STATUE.format("west"))
    for z, s in ((1, BARREL), (2, CHEST.format("west")), (3, MC + "barrel[facing=west,open=false]")):
        m.set(17, 1, z, s)
    m.set(17, 2, 1, JAR); m.set(17, 2, 3, URN)
    for x in (13, 14, 15):
        m.set(x, 1, 1, stairs("smooth_quartz", "north")); spot(m, SIT, x, 1, 1, "south") if x == 14 else None
    for x in (13, 15):
        m.set(x, 2, 1, None)
    # walls of coloured marble up to the windows
    for x in range(1, 18):
        for z in (0, 20):
            m.set(x, 2, z, SERPENTINE) if m.get(x, 2, z) == L.band and False else None
    # dome with an eye of light
    roof(m, L, H, lambda x, z: math.hypot(x - cx, z - cz) <= 6.6)
    ceiling(m, L, H + 1)
    for x in range(0, 15):
        for z in range(3, 18):
            q = math.hypot(x - cx, z - cz)
            if q <= 6.6:
                m.set(x, H + 1, z, None if q <= 5.6 else MARBLE); m.set(x, H + 2, z, (L.frieze if q > 5.6 else None))
            elif 1 <= x <= 13 and 4 <= z <= 16:
                m.set(x, H + 1, z, MARBLE); m.set(x, H + 2, z, slab("smooth_quartz"))
    for dy in range(0, 7):
        r = math.sqrt(max(0, 6.4 ** 2 - (dy * 1.02) ** 2))
        for x in range(0, 15):
            for z in range(3, 18):
                q = math.hypot(x - cx, z - cz)
                if r - 1.25 < q <= r + 0.35 and not (dy >= 5 and q < 1.6):
                    m.set(x, H + 3 + dy, z, (GOLD if rich else PATINA))
    for x in range(cx - 1, cx + 2):
        for z in range(cz - 1, cz + 2):
            m.set(x, H + 9, z, PANE.replace("glass_pane", "glass").split("[")[0] if (x, z) != (cx, cz) else MC + "glass")
    for x, z in ((12, 6), (12, 14), (2, 3), (2, 17)):
        lamp(m, x, 1, z, 2) if m.get(x, 1, z) == AIR else None
    chandelier(m, 15, H, 10, 1)
    glow(m, 3, 3, 4, 11, 6, 16, 4, 13); glow(m, 14, 3, 3, 16, 5, 17, 6, 12)
    return m.squeeze()


def cubicula(rich):
    """Bedchambers: the master's great room with a double bed under a canopy, a dressing room, and a guest room on the other side of the passage."""
    m, L = wing("cubicula", rich)
    H = 6
    shell(m, L, H, win=2, floor_=1)
    for x in range(1, 18):
        for z in range(1, 20):
            m.set(x, 0, z, DARK if (x + z // 2) % 3 else MC + "spruce_planks")
    # passage from the door, walls to both sides
    for x in range(8, 18):
        for z in (7, 13):
            for y in range(1, H + 1):
                m.set(x, y, z, L.band if y == 2 else L.foot if y == 1 else L.frieze if y == H else L.wall)
    for z in range(1, 20):
        if z not in (9, 10, 11):
            for y in range(1, H + 1):
                m.set(8, y, z, L.band if y == 2 else L.foot if y == 1 else L.frieze if y == H else L.wall)
    leaves(m, 8, 10, "z")
    for z in (7, 13):                                                       # guests to the left, wardrobe to the right
        door(m, 13, 1, z, "south" if z == 13 else "north"); m.set(13, 3, z, GOLD)
    for x in range(9, 18):
        m.set(x, 1, 10, CARPET.format("red")); m.set(x, 1, 9, CARPET.format("yellow")); m.set(x, 1, 11, CARPET.format("yellow"))
    # the master's room: x 1..7
    for x in range(1, 8):
        for z in range(6, 15):
            m.set(x, 1, z, CARPET.format("purple" if x in (1, 7) or z in (6, 14) else "white" if (x + z) % 2 else "magenta")) if 2 <= x <= 6 and 7 <= z <= 13 else None
    for z in (Z - 1, Z):                                                     # double bed against the far wall
        m.set(1, 1, z, MC + "purple_bed[facing=west,occupied=false,part=head]"); m.set(2, 1, z, MC + "purple_bed[facing=west,occupied=false,part=foot]")
    for z in (Z - 2, Z + 1):
        for y in (1, 2, 3):
            m.set(1, y, z, d.fence("dark_oak") if y > 1 else DARK); m.set(3, y, z, d.fence("dark_oak"))
    for x in (1, 2, 3):
        for z in range(Z - 2, Z + 2):
            m.set(x, 4, z, MC + "purple_wool" if z not in (Z - 2, Z + 1) and x != 3 else MC + "yellow_wool" if x == 3 else MC + "purple_wool")
    m.set(1, 1, Z - 3, BARREL); m.set(1, 2, Z - 3, CANDLE.format(3)); m.set(1, 1, Z + 2, BARREL); m.set(1, 2, Z + 2, CANDLE.format(3))
    m.set(2, 1, 1, CHEST.format("south")); m.set(3, 1, 1, CHEST.format("south")); m.set(5, 1, 1, SHELF); m.set(5, 2, 1, SHELF); m.set(6, 1, 1, SHELF); m.set(6, 2, 1, JAR)
    m.set(4, 1, 1, POT)
    chair(m, 5, 1, 4, "west"); m.set(4, 1, 4, slab("dark_oak", "top")); m.set(4, 2, 4, CANDLE.format(2)); chair(m, 5, 1, 4, "south") if False else None
    for y in range(1, H + 1):                                                # hearth
        m.fill(3, y, 19, 5, y, 19, BRICK if y > 2 else MARBLE)
    m.set(4, 1, 19, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"); m.set(4, 2, 19, None); m.set(4, 0, 19, MC + "bricks"); m.set(3, 3, 18, None)
    m.set(1, 1, 16, CHISEL); m.set(1, 2, 16, STATUE.format("east")); m.set(6, 1, 18, planter()); m.set(1, 1, 2, planter())
    # guest room behind the north door
    for x0, col in ((10, "red"), (15, "green")):
        m.set(x0, 1, 1, MC + f"{col}_bed[facing=north,occupied=false,part=head]"); m.set(x0, 1, 2, MC + f"{col}_bed[facing=north,occupied=false,part=foot]")
        m.set(x0 + 1, 1, 1, BARREL); m.set(x0 + 1, 2, 1, CANDLE.format(2))
    m.set(13, 1, 1, CHEST.format("south")); m.fill(11, 1, 4, 15, 1, 5, CARPET.format("brown")); chair(m, 17, 1, 4, "west"); m.set(9, 1, 5, planter())
    # wardrobe and dressing room behind the south door
    for x in range(10, 17):
        m.set(x, 1, 19, CHEST.format("north") if x % 2 else BARREL); m.set(x, 2, 19, SHELF if x in (10, 16) else None)
    armour_stand_place(m, 9, 16); armour_stand_place(m, 17, 16)
    m.set(17, 1, 18, MC + "loom[facing=west]"); m.set(11, 1, 14, None)
    m.fill(11, 1, 15, 15, 1, 17, CARPET.format("red"))
    m.set(17, 1, 1, SHELF); m.set(17, 2, 1, SHELF); m.set(16, 1, 4, slab("dark_oak", "top")); m.set(16, 2, 4, CANDLE.format(2)); m.set(9, 1, 1, SHELF); m.set(9, 2, 1, JAR)
    put(m, 10, 4, 1, MC + "red_wall_banner[facing=south]"); put(m, 15, 4, 1, MC + "green_wall_banner[facing=south]")
    for z in (5, 15):
        put(m, 7, 4, z, MC + "purple_wall_banner[facing=west]")
    for x in (10, 16):
        put(m, x, 5, 8, MC + "red_wall_banner[facing=south]"); put(m, x, 5, 12, MC + "red_wall_banner[facing=north]")
    ceiling(m, L, H + 1)
    altana(m, L, H, (7, 6, 17, 14))
    for x, z in ((4, 6), (4, 15), (13, 10), (13, 3), (13, 17)):
        chandelier(m, x, H, z, 1)
    glow(m, 3, 3, 3, 6, 4, 17, 6, 12); glow(m, 11, 3, 3, 15, 4, 17, 7, 12)
    return m.squeeze()


def planter():
    return MC + "potted_azalea_bush"


def sacrarium(rich):
    """House shrine: an aedicula with the golden Jupiter under a half dome, altar and incense, the forefathers along the walls."""
    m, L = wing("sacrarium", rich)
    H = 9
    shell(m, L, H, win=4)
    # apse with the god
    shrine(m, 2, 1, Z, 1, 4, 8, "east") if False else None
    for z in range(Z - 4, Z + 5):
        for x in (1, 2, 3):
            m.set(x, 1, z, MARBLE); m.set(x, 2, z, PORPHYRY if x < 3 else slab("smooth_quartz")) if x < 3 else None
    for z in (Z - 4, Z + 4):
        for x in (1, 3):
            for y in range(2 if x == 3 else 3, 8):
                m.set(x, y, z, GOLD if y == 7 else o.pillar("full_pillar", GIALLO, "blockypillar"))
    for z in range(Z - 5, Z + 6):
        for x in (1, 2, 3):
            m.set(x, 8, z, L.frieze if x == 3 else MARBLE)
    for k in range(5):                                                       # small pediment over it
        for z in range(Z - 4 + k, Z + 5 - k):
            m.set(3, 9 + 0 if k == 0 else 9, z, MARBLE) if k == 0 else None
    standing(m, 2, 3, Z, 0.55, GOLD, GOLD, 1, 1) if False else None
    m.fill(1, 3, Z - 1, 2, 3, Z + 1, CHISEL)
    m.set(2, 4, Z, GOLD); m.set(2, 5, Z, GOLD); m.set(2, 6, Z, STATUE.format("east")); m.set(1, 4, Z, GOLD); m.set(1, 5, Z, GOLD); m.set(1, 6, Z, GOLD)
    for z in (Z - 3, Z - 2, Z + 2, Z + 3):
        m.set(2, 3, z, CANDLE.format(4))
    # altar
    m.set(6, 1, Z, CHISEL); m.set(6, 2, Z, MC + "campfire[facing=east,lit=true,signal_fire=false,waterlogged=false]"); m.set(6, 1, Z - 1, stairs("smooth_quartz", "south")); m.set(6, 1, Z + 1, stairs("smooth_quartz", "north"))
    for z in range(Z - 1, Z + 2):
        for x in range(8, 18):
            m.set(x, 1, z, CARPET.format("red" if z == Z else "yellow"))
    spot(m, PRAY, 8, 1, Z, "west")
    # forefathers between columns
    for x in (6, 10, 14):
        for z, f in ((1, "south"), (19, "north")):
            m.set(x, 1, z, PORPHYRY); m.set(x, 2, z, CHISEL); m.set(x, 3, z, STATUE.format(f))
            zz = z + 2 if z == 1 else z - 2
            m.set(x + 2, 1, zz, MARBLE)
            for y in range(1, H + 1):
                m.set(x + 2, y, zz, MARBLE if y == 1 else GOLD if y == H else o.pillar("full_pillar", PORPHYRY if not rich else GIALLO, "blockypillar"))
    # what a priest needs: brewing, books, a store of incense
    for x, s in ((15, MC + "brewing_stand[has_bottle_0=false,has_bottle_1=false,has_bottle_2=false]"), (16, CHEST.format("south")), (17, BARREL)):
        m.set(x, 1, 1, s if x > 15 else slab("dark_oak", "top")); m.set(x, 2, 1, MC + "brewing_stand[has_bottle_0=false,has_bottle_1=false,has_bottle_2=false]") if x == 15 else None
    m.set(17, 2, 1, JAR); m.set(17, 1, 19, BARREL); m.set(16, 1, 19, LECTERN.format("north")); m.set(17, 2, 19, CANDLE.format(3)); m.set(15, 1, 19, ENCHANT)
    for z in (3, 17):
        d.brazier(m, 5, 1, z)
    ceiling(m, L, H + 1)
    temple_roof(m, L, H)
    chandelier(m, 11, H, 10, 3)
    glow(m, 3, 3, 3, 15, 7, 17, 6, 12)
    return m.squeeze()


def viridarium(rich):
    """Winter garden: a glass roof on marble ribs over citrus trees and beds, a pond with a jet, beehives, a bench under roses."""
    m, L = wing("viridarium", rich)
    H = 6
    shell(m, L, H, win=3, floor_=1)
    for x in range(1, 18):
        for z in range(1, 20):
            way = x in (5, 13) or z in (4, 16) or abs(z - Z) <= 1 and x > 11 or min(x, 18 - x, z, 20 - z) == 1 and False
            m.set(x, 0, z, TRAVERTINE if way or (6 <= x <= 12 and 5 <= z <= 15) else GRASS)
    # pond in the middle
    for x in range(6, 13):
        for z in range(6, 15):
            q = max(abs(x - 9) - 0, 0)
            rim = x in (6, 12) or z in (6, 14)
            m.set(x, 1, z, MARBLE if rim else WATER); m.set(x, 0, z, SERPENTINE if not rim else MARBLE)
    m.set(9, 1, Z, CHISEL); m.set(9, 2, Z, STATUE.format("east"))
    for x, z in ((7, 7), (11, 13), (7, 12), (11, 8)):
        m.set(x, 2, z, MC + "lily_pad")
    for x, z in ((6, 6), (12, 6), (6, 14), (12, 14)):
        m.set(x, 2, z, URN)
    # beds with herbs and vegetables, water under a grating
    crops = ("wheat[age=7]", "carrots[age=7]", "potatoes[age=7]", "beetroots[age=3]")
    for i, (x0, x1) in enumerate(((2, 3), (15, 16))):
        for z in range(6, 15):
            if x0 > 9 and abs(z - Z) <= 1:
                continue
            for x in (x0, x1):
                m.set(x, 0, z, MC + "farmland[moisture=7]"); m.set(x, 1, z, MC + crops[(z // 3 + i) % 4])
            m.set(x0 - 1, 0, z, MC + "water[level=0]" if False else GRASS)
        m.set(x0 + (1 if x0 < 9 else 0), 0, 8 if x0 < 9 else 7, WATER); m.set(x0 + (1 if x0 < 9 else 0), 1, 8 if x0 < 9 else 7, slab("spruce"))
    # trees in the four corners
    for x, z in ((3, 2), (15, 2), (3, 18), (15, 18)):
        orange(m, x, z)
    for x, z in ((6, 2), (9, 1), (12, 2), (6, 18), (9, 19), (12, 18), (1, 5), (1, 15), (7, 2), (11, 18)):
        m.set(x, 1, z, MC + ["red_tulip", "allium", "cornflower", "orange_tulip", "azure_bluet"][(x + z) % 5]) if m.get(x, 0, z) == GRASS else None
    for x, s in ((8, "north"), (9, "north"), (10, "north")):
        m.set(x, 1, 18 if False else 17, None)
        m.set(x, 0, 18, TRAVERTINE); m.set(x, 1, 18, stairs("smooth_quartz", "south")); spot(m, SIT, x, 1, 18, "north") if x == 9 else None
    for x in (6, 12):
        m.set(x, 1, 1, MC + "bee_nest[facing=south,honey_level=0]"); m.set(x, 2, 1, None)
    m.set(17, 1, 1, MC + "composter[level=4]"); m.set(17, 1, 2, BARREL); m.set(17, 1, 19, CHEST.format("west")); m.set(17, 1, 18, MC + "water_cauldron[level=3]")
    # glass roof on ribs: gabled along x, marble every few blocks
    def glass(r):
        for x in range(1, 19):
            for z in range(1, 20):
                k = min(z - 1, 19 - z)
                y = H + 1 + k // 2
                rib = x in (1, 7, 12, 18)
                r.set(x, y, z, GOLD if k == 9 and rib else L.frieze if rib and k == 0 else MARBLE if rib or k == 9 else MC + "glass")
                if x in (1, 18):
                    for yy in range(H + 1, y):
                        r.set(x, yy, z, PANE if z % 3 else PILLAR)
        for x in range(1, 19):
            for z in (1, 19):
                r.set(x, H + 1, z, L.frieze)
        if rich:
            for x in (1, 18):
                r.set(x, H + 6, 10, CHISEL); r.set(x, H + 7, 10, URN)
    m.after.append(glass)
    for x, z in ((5, 4), (13, 4), (5, 16), (13, 16)):
        lamp(m, x, 1, z, 3)
    glow(m, 4, 4, 4, 14, 5, 16, 5, 13)
    return m.squeeze()


def orange(m, x, z):
    m.set(x, 0, z, GRASS)
    for y in range(1, 4):
        m.set(x, y, z, MC + "oak_log[axis=y]")
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for y in (3, 4, 5):
                q = abs(dx) + abs(dz) + abs(y - 4)
                if q <= 3 and (dx or dz or y > 3) and 1 <= x + dx <= 17 and 1 <= z + dz <= 19 and m.get(x + dx, y, z + dz) == AIR:
                    m.set(x + dx, y, z + dz, LAUREL if (dx * 5 + dz * 3 + y) % 4 == 0 else LEAF)


def officina(rich):
    """Workshop and treasury: benches for every craft, furnaces, long shelves of chests, and behind bronze bars the strongroom."""
    m, L = wing("officina", rich)
    H = 7
    shell(m, L, H, win=2, floor_=1)
    for x in range(1, 18):
        for z in range(1, 20):
            m.set(x, 0, z, MC + "stone_bricks" if (x + z) % 5 else MC + "polished_andesite")
    # strongroom at the far end: x 1..5
    for z in range(1, 20):
        for y in range(1, H + 1):
            m.set(6, y, z, L.foot if y == 1 else STONE if y < 5 else L.wall)
    for z in (Z - 1, Z, Z + 1):
        for y in (1, 2, 3):
            m.set(6, y, z, None)
    for z in range(3, 18):
        if z not in (Z - 2, Z - 1, Z, Z + 1, Z + 2) and z % 3:
            for y in (2, 3, 4):
                m.set(6, y, z, MC + "iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
    leaves(m, 6, Z, "z", wood="dark_oak")
    for z in range(2, 19):
        m.set(1, 1, z, CHEST.format("east") if z % 3 else GOLD); m.set(1, 2, z, MC + "barrel[facing=east,open=false]" if z % 3 else URN)
        m.set(1, 3, z, slab("dark_oak", "top")); m.set(1, 4, z, JAR if z % 2 else POT)
    for x in range(2, 6):
        m.set(x, 0, Z, GOLD if x % 2 else MARBLE)
    for x, z in ((3, 3), (4, 3), (3, 4), (3, 16), (4, 17), (3, 17)):
        m.set(x, 1, z, MC + "gold_block" if (x + z) % 2 == 0 and rich else GOLD)
    m.set(3, 2, 3, GOLD); m.set(3, 2, 17, GOLD); m.set(4, 1, 1, MC + "ender_chest[facing=south,waterlogged=false]")
    # benches
    north = [MC + "crafting_table", MC + "furnace[facing=south,lit=true]", MC + "furnace[facing=south,lit=true]", MC + "blast_furnace[facing=south,lit=true]", MC + "smoker[facing=south,lit=true]", MC + "stonecutter[facing=south]", MC + "smithing_table",
             MC + "anvil[facing=north]", MC + "fletching_table", MC + "loom[facing=south]", MC + "cartography_table"]
    for i, s in enumerate(north):
        m.set(7 + i, 1, 1, s)
    for x in (8, 9, 10, 11):
        for y in range(2, 5):
            m.set(x, y, 1, BRICK)
    for y in range(5, H + 1):
        m.set(9, y, 1, BRICK); m.set(10, y, 1, BRICK)
    for x in range(7, 18):
        m.set(x, 1, 19, CHEST.format("north") if x % 3 != 1 else BARREL); m.set(x, 2, 19, SHELF if x % 3 == 1 else None)
        m.set(x, 3, 19, slab("spruce", "top")); m.set(x, 4, 19, (JAR, POT, SACK)[x % 3])
    # long table with tools
    table(m, 10, 7, 14, 8, cloth="brown"); table(m, 10, 12, 14, 13, cloth="brown")
    m.set(10, 2, 7, MC + "grindstone[face=floor,facing=south]") if False else None
    m.set(11, 2, 8, LAMP); m.set(13, 2, 12, LAMP); m.set(12, 2, 7, JAR)
    for x in (11, 13):
        chair(m, x, 1, 6, "south", "spruce"); chair(m, x, 1, 14, "north", "spruce")
    m.set(17, 1, 3, MC + "grindstone[face=floor,facing=west]"); m.set(17, 1, 5, MC + "water_cauldron[level=3]"); m.set(17, 1, 15, MC + "brewing_stand[has_bottle_0=false,has_bottle_1=false,has_bottle_2=false]"); m.set(17, 1, 17, ENCHANT)
    ceiling(m, L, H + 1)
    chimneys(m, L, H)
    chandelier(m, 15, H, 10, 1); chandelier(m, 3, H, 10, 1)
    glow(m, 3, 3, 3, 15, 5, 17, 5, 12)
    return m.squeeze()


def holes(facing, full=0):
    """Six pigeonholes; `full` = how many of them hold a scroll (or none: then pigeons live there)."""
    return MC + "chiseled_bookshelf[facing=%s,%s]" % (facing, ",".join(f"slot_{k}_occupied={'true' if k in ((), (1,), (0, 4), (0, 2, 4), (0, 1, 3, 5), (0, 1, 2, 4, 5), range(6))[full] else 'false'}" for k in range(6)))


def pigeons(m, L, h, box):
    """The loft of the messengers' pigeons over the middle of the hall: marble below, holes on all four sides, a gilded roof with a bird on top."""
    x0, z0, x1, z1 = box

    def lay(r):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                edge, corner = x in (x0, x1) or z in (z0, z1), x in (x0, x1) and z in (z0, z1)
                f = "north" if z == z0 else "south" if z == z1 else "west" if x == x0 else "east"
                for y in range(h + 1, h + 13):
                    if not edge:
                        r.set(x, y, z, DARK if y == h + 12 else None)
                    else:
                        r.set(x, y, z, PILLAR if corner else L.wall if y <= h + 3 else PANE if y in (h + 4, h + 5) and (x + z) % 2 else L.wall if y <= h + 5 else L.band if y == h + 6 else L.frieze if y == h + 12 else holes(f) if y != h + 9 else L.wall)
                if edge and not corner:                                     # where they come in to land
                    dx, dz = d.STEP[f]
                    for y in (h + 6, h + 9):
                        r.set(x + dx, y, z + dz, slab("smooth_quartz", "top") if not L.rich else MC + "cut_copper_slab[type=top,waterlogged=false]" if False else slab("smooth_quartz", "top"))
        d.cornice(r, x0, z0, x1, z1, h + 12)
        o.hipped(r, x0, z0, x1, z1, h + 13, 1, (), L.clay)
        top = max(y for (x, y, z) in r.blocks if x0 <= x <= x1 and z0 <= z <= z1)
        cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
        r.set(cx, top + 1, cz, GOLD); r.set(cx, top + 2, cz, URN)
        for k, (x, z) in enumerate(((cx, z0 + 1), (cx, z1 - 1), (x0 + 1, cz), (x1 - 1, cz))):
            r.set(x, h + 11, z, d.lantern(True))
    roof(m, L, h, box=box)
    m.after.append(lay)


def tabularium(rich):
    """Office: the empire as a map on a great table, clerks at their desks, scrolls up to the ceiling, a counter for messengers, and above it all the loft of the pigeons."""
    m, L = wing("tabularium", rich)
    H = 8
    shell(m, L, H, win=4)
    # scrolls in pigeonholes along the far wall and between the windows, a ledge over them
    for z in range(1, 20):
        if z % 5 and abs(z - Z) > 1:
            for y in range(1, 6):
                m.set(1, y, z, holes("east", (z * 3 + y * 5) % 6 + 1) if y > 1 else BARREL if z % 2 else MC + "dark_oak_planks")
            m.set(1, 6, z, slab("dark_oak", "top"))
    m.fill(1, 1, Z - 1, 1, 1, Z + 1, PORPHYRY); m.set(1, 2, Z, CHISEL); m.set(1, 3, Z, STATUE.format("east"))
    for z in (Z - 1, Z + 1):
        m.set(1, 2, z, CANDLE.format(3)); put(m, 1, 5, z, MC + "red_wall_banner[facing=east]")
    m.set(1, 6, Z, GOLD)
    # the map: Italy between its seas, Rome a light, roads of gold to the cities
    land, sea = CARPET.format("green"), CARPET.format("blue")
    italy = ("LLLLLLLLL", "SLLLLLLSS", "SSSLLLSSS", "SSSSRLLSS", "LLSSSLLLS", "LLSSSSLLL", "SSSSLLSLS")
    for i, row in enumerate(italy):
        for k, c in enumerate(row):
            x, z = 4 + k, Z - 3 + i
            m.set(x, 1, z, stairs("dark_oak", {(0): "west", (8): "east"}[k], "top") if k in (0, 8) else slab("dark_oak", "top"))
            m.set(x, 2, z, CANDLE.format(1) if c == "R" else land if c == "L" else sea)
    for x, z in ((6, Z - 2), (11, Z + 2), (5, Z + 2)):
        m.set(x, 2, z, CARPET.format("yellow"))
    for x in (6, 10):
        chair(m, x, 1, Z - 4, "south"); chair(m, x, 1, Z + 4, "north")
    chair(m, 3, 1, Z - 2, "east") if False else None
    # clerks' desks along the long walls, each with lectern, light and letters
    for z, f, o_ in ((2, "south", 1), (18, "north", 19)):
        for x in (4, 8, 12):
            m.set(x, 1, z, LECTERN.format(f)); m.set(x + 1, 1, z, slab("dark_oak", "top")); m.set(x + 1, 2, z, CANDLE.format(2))
            m.set(x, 1, o_, None); chair(m, x, 1, o_, f)
            m.set(x - 1, 1, o_, BARREL); m.set(x - 1, 2, o_, JAR if x != 8 else POT)
            m.set(x + 1, 1, o_, holes(f, 5)); m.set(x + 1, 2, o_, holes(f, 3))
    # counter of the messengers beside the door: bell, chest for letters, saddles
    for z in (3, 4, 5):
        m.set(15, 1, z, MC + "dark_oak_planks" if z != 4 else CHEST.format("east")); m.set(15, 2, z, MC + "bell[attachment=floor,facing=east,powered=false]" if z == 5 else CARPET.format("red") if z == 3 else None)
    m.set(17, 1, 2, MC + "cartography_table"); m.set(17, 1, 3, MC + "loom[facing=west]"); m.set(17, 1, 17, MC + "cartography_table"); m.set(17, 1, 18, CHEST.format("west")); m.set(17, 1, 16, MC + "lodestone" if rich else BARREL)
    for x, z in ((15, 16), (15, 17)):
        m.set(x, 1, z, MC + "hay_block[axis=y]" if z == 17 else SACK)
    # columns that carry the loft
    for x in (3, 13):
        for z in (6, 14):
            for y in range(1, H + 1):
                m.set(x, y, z, PORPHYRY if y == 1 else GOLD if y == H else o.pillar("full_pillar", MARBLE, "blockypillar"))
    for z in (Z - 2, Z + 2):
        put(m, 17, 6, z, MC + "red_wall_banner[facing=west]")
    ceiling(m, L, H + 1)
    for x in range(6, 11):
        for z in range(Z - 2, Z + 3):
            m.set(x, H + 1, z, None)
    pigeons(m, L, H, (6, 7, 12, 12))
    chandelier(m, 5, H, 4, 1); chandelier(m, 5, H, 17, 1); chandelier(m, 12, H, 4, 1); chandelier(m, 12, H, 17, 1)
    glow(m, 3, 3, 3, 15, 6, 17, 5, 12)
    return m.squeeze()


WINGS = {"bibliotheca": bibliotheca, "turris": turris, "triclinium": triclinium, "armamentarium": armamentarium, "balneum": balneum, "cubicula": cubicula, "sacrarium": sacrarium,
         "viridarium": viridarium, "officina": officina, "tabularium": tabularium}


# ------------------------------------------------------------------------------------------------ the house itself

CW, CD = 21, 22                                                          # hall: x 0..20, z 0..21 (front); court: 21 by 21
C = 10


def blind(m, L, x, z=Z):
    """Where a wing may join: a panel of coloured marble in the frame of the door, until there is one."""
    for k in (-2, -1, 0, 1, 2):
        for y in range(1, 5):
            m.set(x, y, z + k, PILLAR if abs(k) == 2 else GOLD if y == 4 and k == 0 else MARBLE if y == 4 else PORPHYRY if k else L.frieze)
    for k in (-2, 2):
        m.set(x, 5, z + k, CHISEL)


def ring_wall(m, L, x0, z0, x1, z1, y0, y1, base=True):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                for y in range(y0, y1 + 1):
                    p = (x in (x0, x1) and ((z - z0) % 6 == 0 or z == z1)) or (z in (z0, z1) and ((x - x0) % 5 == 0))
                    m.set(x, y, z, L.foot if y == y0 and base else (L.cap if y == y1 else PILLAR) if p else L.band if y == y0 + 1 else L.frieze if y == y1 else L.wall)


def inner_wall(m, L, cells, h, y0=1):
    for x, z in cells:
        for y in range(y0, y0 + h):
            m.set(x, y, z, L.foot if y == y0 else L.band if y == y0 + 1 else L.frieze if y == y0 + h - 1 else L.wall)


def atrium(rich):
    """The house: porch, passage between kitchen and office, hall with the rain basin, two bedchambers, reception room towards the garden.
    As a palace it gets an upper floor with a gallery round the hall, a great salon with a balcony over the street and a gilded roof."""
    L = Look(rich)
    m = Model(CW, 34, CD)
    m.spots = []
    H = 7
    zf = 19                                                              # front wall
    m.fill(0, 0, 0, 20, 0, 21, STONE)
    floor(m, 1, 1, 19, 18, 0, MARBLE, DIORITE if rich else TRAVERTINE, PORPHYRY if rich else GRANITE, 5, GOLD if rich else PORPHYRY, 10, 10)
    ring_wall(m, L, 0, 0, 20, zf, 1, H)
    # rooms
    inner_wall(m, L, [(x, 13) for x in list(range(1, 7)) + list(range(14, 20))] + [(7, z) for z in range(14, 19)] + [(13, z) for z in range(14, 19)], H)
    inner_wall(m, L, [(x, 6) for x in list(range(1, 6)) + list(range(15, 20))] + [(6, z) for z in range(1, 7)] + [(14, z) for z in range(1, 7)], H)
    for x, z in ((7, 7), (13, 7), (7, 13), (13, 13)):                      # four columns round the basin
        for y in range(1, H + 1):
            m.set(x, y, z, MARBLE if y == 1 else GOLD if y == H else o.pillar("full_pillar", PORPHYRY if rich else GIALLO, "blockypillar"))
    for x in range(8, 13):                                                # a sunk basin with a level marble rim: that is the way round it
        for z in range(8, 13):
            rim = x in (8, 12) or z in (8, 12)
            m.set(x, 0, z, (GOLD if x in (8, 12) and z in (8, 12) else MARBLE) if rim else WATER); m.set(x, 1, z, None)
    m.set(10, 0, 10, CHISEL); m.set(10, 1, 10, CHISEL); m.set(10, 2, 10, STATUE.format("south"))
    # doors: street, garden, rooms
    leaves(m, C, zf, "x"); leaves(m, C, 0, "x")
    door(m, 7, 1, 16, "west", hinge="left"); door(m, 13, 1, 16, "east"); door(m, 6, 1, 3, "west"); door(m, 14, 1, 3, "east")
    for x, z in ((7, 16), (13, 16), (6, 3), (14, 3)):
        m.set(x, 3, z, GOLD)
    blind(m, L, 0); blind(m, L, 20)
    # windows to the street, to the garden, high ones at the sides
    for x in (3, 17):
        tall(m, x, 3, zf, "south", 2, L); tall(m, x, 3, 0, "north", 2, L)
    for z in (3, 16):
        tall(m, 0, 4, z, "west", 2, L); tall(m, 20, 4, z, "east", 2, L)
    d.plinth_step(m, 0, 0, 20, zf, 1)
    # passage: threshold with the dog, lamps
    for x in range(8, 13):
        for z in range(14, 19):
            m.set(x, 0, z, BLACK if x in (8, 12) or z in (14, 18) else MARBLE)
    for x, z in ((9, 16), (10, 16), (11, 16), (11, 15), (9, 17), (11, 17)):
        m.set(x, 0, z, BLACK)
    for x in (8, 12):
        m.set(x, 1, 15, POT); m.set(x, 1, 17, planter())
    # kitchen, left
    for x, s in ((1, MC + "smoker[facing=south,lit=true]"), (2, MC + "furnace[facing=south,lit=false]"), (3, MC + "crafting_table"), (4, BARREL), (5, CHEST.format("south"))):
        m.set(x, 1, 14, s)
    for y in range(2, H + 1):
        m.set(1, y, 14, BRICK)
    m.set(3, 2, 14, None); m.set(4, 2, 14, JAR); m.set(1, 1, 16, MC + "water_cauldron[level=3]"); m.set(1, 1, 17, BARREL); m.set(1, 1, 18, SACK); m.set(1, 2, 17, JAR)
    m.set(3, 1, 17, slab("dark_oak", "top")); m.set(4, 1, 17, slab("dark_oak", "top")); m.set(3, 2, 17, MC + "cake[bites=0]"); chair(m, 3, 1, 18, "north"); chair(m, 4, 1, 18, "north")
    # office, right; in the palace the stair is here
    if not rich:
        table(m, 16, 16, 17, 16, cloth="green"); chair(m, 16, 1, 17, "north"); m.set(17, 2, 16, CANDLE.format(3))
        for z in (14, 15, 17, 18):
            m.set(19, 1, z, SHELF); m.set(19, 2, z, SHELF)
        m.set(15, 1, 14, CHEST.format("south")); m.set(16, 1, 14, LECTERN.format("south")); m.set(17, 1, 14, BARREL); m.set(17, 2, 14, JAR)
    # two bedchambers
    for x0, f, col in ((1, "west", "red"), (19, "east", "green")):
        s = 1 if x0 == 1 else -1
        m.set(x0, 1, 2, MC + f"{col}_bed[facing={f},occupied=false,part=head]"); m.set(x0 + s, 1, 2, MC + f"{col}_bed[facing={f},occupied=false,part=foot]")
        m.set(x0, 1, 1, BARREL); m.set(x0, 2, 1, CANDLE.format(2)); m.set(x0, 1, 5, CHEST.format("east" if s > 0 else "west")); m.set(x0 + s * 3, 1, 5, planter()); m.set(x0 + s * 2, 1, 5, SHELF)
        for q in (2, 3):
            for z in (3, 4):
                m.set(x0 + s * q, 1, z, CARPET.format(col)) if m.get(x0 + s * q, 1, z) == AIR else None
        chandelier(m, x0 + 2 * s, H, 3, 1)
    # reception room: the chair of the master between his forefathers
    for x in (7, 13):
        m.set(x, 1, 1, CHISEL); m.set(x, 2, 1, STATUE.format("south"))
    for x in range(8, 13):
        for z in (2, 3, 4):
            m.set(x, 1, z, CARPET.format("red" if x in (8, 12) or z in (2, 4) else "yellow"))
    # seats and lararium in the side halls
    for s, x0 in ((1, 1), (-1, 19)):
        f = "east" if s > 0 else "west"
        for z in (7, 12):
            m.set(x0, 1, z, stairs("smooth_quartz", d.OPP[f])); spot(m, SIT, x0, 1, z, f)
        lamp(m, x0 + 4 * s, 1, 12, 2) if False else None
    for x, z in ((3, 7), (17, 7)):
        m.set(x, 1, z, CHISEL); m.set(x, 2, z, STATUE.format("south"))
    for x, z in ((3, 12), (17, 12)):
        lamp(m, x, 1, z, 2)
    hole = (8, 8, 12, 12)
    if not rich:
        d.cornice(m, 0, 0, 20, zf, H)
        for x in range(1, 20):
            for z in range(1, zf):
                if not (7 < x < 13 and 7 < z < 13):
                    m.set(x, H + 1, z, DARK if x % 4 == 1 or z % 4 == 1 else MC + "spruce_planks")
        for x in range(7, 14):
            for z in range(7, 14):
                if x in (7, 13) or z in (7, 13):
                    m.set(x, H, z, L.frieze if (x, z) not in ((7, 7), (13, 7), (7, 13), (13, 13)) else GOLD)
        o.hipped(m, 0, 0, 20, zf, H + 1, 1, [hole], L.clay)
        top = H + 1
        for x in (6, 14):                                                 # porch: two columns and a small pediment before the door
            for y in range(1, H + 1):
                m.set(x, y, 21, MARBLE if y == 1 else GOLD if y == H else o.pillar("full_pillar", MARBLE, "blockypillar"))
        for x in range(5, 16):
            m.set(x, H + 1, 21, MARBLE); m.set(x, H + 1, 20, MARBLE)
            for y in range(H + 2, H + 7):
                k = min(x - 5, 15 - x)
                if y - (H + 2) < (k + 1) // 1 and y - (H + 2) <= k and y < H + 6:
                    m.set(x, y, 21, MARBLE if y - (H + 2) == k else RED); m.set(x, y, 20, MARBLE if y - (H + 2) == k else RED)
        m.set(C, H + 3, 21, GOLD); m.set(C, H + 6, 21, URN)
        for x in (C - 5, C + 5):
            m.set(x, H + 2, 21, URN)
        steps_front(m, 6, 14)
        chandelier(m, C, H, 16, 1); chandelier(m, C, H, 3, 1); chandelier(m, 3, H, 10, 1); chandelier(m, 17, H, 10, 1); chandelier(m, 4, H, 16, 1); chandelier(m, 16, H, 16, 1)
        glow(m, 2, 3, 2, 18, 5, 17, 5, 12)
        return m
    palace(m, L, H, zf, hole)
    return m


def steps_front(m, x0, x1):
    for x in range(x0 + 1, x1):
        m.set(x, 0, 20, MARBLE); m.set(x, 0, 21, MARBLE)
    for x in (x0 + 1, x1 - 1):
        m.set(x, 1, 20, URN)


def palace(m, L, H, zf, hole):
    """Upper floor of the house: gallery round the opening, salon with balcony, the master's bedchamber over the garden."""
    F = H + 1                                                            # floor of the upper storey
    T = F + 7                                                            # top of its walls
    for x in range(0, 21):
        for z in range(0, zf + 1):
            inside = 7 < x < 13 and 7 < z < 13
            if not inside:
                m.set(x, F, z, (MARBLE if x in (0, 20) or z in (0, zf) else DARK if (x + z) % 2 else MC + "spruce_planks") if not (7 <= x <= 13 and 7 <= z <= 13) else MARBLE)
    ring_wall(m, L, 0, 0, 20, zf, F + 1, T)
    d.cornice(m, 0, 0, 20, zf, F); d.cornice(m, 0, 0, 20, zf, T)
    # stair in the right front room: six steps along the front, a landing in the corner, two more back towards the salon
    bars = MC + "iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]"
    for k in range(6):
        m.fill(14 + k, 1, 18, 14 + k, 9, 18, None) if k else None
        m.set(14 + k, 1 + k, 18, stairs("smooth_quartz", "east"))
        if k:
            m.fill(14 + k, 1, 18, 14 + k, k, 18, QUARTZ)
    for x in (14, 15, 16):
        m.set(x, F, 18, MARBLE)
    m.fill(19, 1, 15, 19, 6, 17, QUARTZ); m.fill(19, 7, 15, 19, 10, 17, None)
    m.set(19, 7, 16, stairs("smooth_quartz", "north")); m.set(19, 7, 15, QUARTZ); m.set(19, 8, 15, stairs("smooth_quartz", "north"))
    for x, z in ((16, 18), (16, 17), (17, 17), (18, 17), (18, 16)):
        m.set(x, F, z, MARBLE); m.set(x, F + 1, z, d.wall_post("diorite") if (x + z) % 2 else bars)
    m.set(15, 1, 14, CHEST.format("south")); m.set(16, 1, 14, BARREL); m.set(16, 2, 14, JAR); m.set(17, 1, 14, CHISEL); m.set(17, 2, 14, STATUE.format("south")); m.set(14, 1, 14, planter())
    # gallery: railing and columns up to the roof
    for x in range(7, 14):
        for z in range(7, 14):
            if x in (7, 13) or z in (7, 13):
                corner = x in (7, 13) and z in (7, 13)
                for y in range(F + 1, T + 1):
                    if corner:
                        m.set(x, y, z, GOLD if y == T else o.pillar("full_pillar", GIALLO, "blockypillar"))
                m.set(x, F + 1, z, m.get(x, F + 1, z) if corner else d.wall_post("diorite") if (x + z) % 2 else MC + "iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
                m.set(x, H, z, L.frieze if not corner else GOLD)
                m.set(x, T + 1, z, MARBLE)
    # partitions: bedchamber behind, salon in front
    inner_wall(m, L, [(x, 6) for x in range(1, 20)], T - F, F + 1); inner_wall(m, L, [(x, 14) for x in range(1, 20)], T - F, F + 1)
    leaves(m, C, 6, "x", F + 1, open_=True); leaves(m, C, 14, "x", F + 1, open_=True)      # wide openings one looks down into the hall from; the ways are at the sides
    for x in (4, 16):
        door(m, x, F + 1, 6, "south", hinge="left"); door(m, x, F + 1, 14, "north", hinge="left")
        m.set(x, F + 3, 6, GOLD); m.set(x, F + 3, 14, GOLD)
    # the master's bedchamber: double bed under a canopy, view over the garden
    for x in (C - 1, C):
        m.set(x, F + 1, 1, MC + "purple_bed[facing=north,occupied=false,part=head]") if False else None
    for z in (2, 3):
        m.set(2, F + 1, z, MC + "purple_bed[facing=west,occupied=false,part=foot]"); m.set(1, F + 1, z, MC + "purple_bed[facing=west,occupied=false,part=head]")
    for x, z in ((1, 1), (1, 4), (3, 1), (3, 4)):
        for y in range(F + 1, F + 4):
            m.set(x, y, z, d.fence("dark_oak"))
    for x in (1, 2, 3):
        for z in (1, 2, 3, 4):
            m.set(x, F + 4, z, MC + ("yellow_wool" if x == 3 else "purple_wool"))
    m.set(1, F + 1, 5, BARREL); m.set(1, F + 2, 5, CANDLE.format(3))
    for x in range(5, 17):
        for z in (2, 3, 4):
            m.set(x, F + 1, z, CARPET.format("purple" if x in (5, 16) or z in (2, 4) else "white"))
    m.set(19, F + 1, 1, CHEST.format("west")); m.set(19, F + 1, 2, CHEST.format("west")); m.set(19, F + 1, 4, SHELF); m.set(19, F + 2, 4, SHELF); m.set(19, F + 1, 5, SHELF); m.set(19, F + 2, 5, JAR); m.set(17, F + 1, 5, planter())
    for x in (8, 12):                                                     # forefathers, a sideboard between them, a desk, plants at the opening
        m.set(x, F + 1, 1, CHISEL); m.set(x, F + 2, 1, STATUE.format("south"))
    m.set(9, F + 1, 1, BARREL); m.set(10, F + 1, 1, CHEST.format("south")); m.set(11, F + 1, 1, BARREL); m.set(9, F + 2, 1, CANDLE.format(3)); m.set(11, F + 2, 1, JAR)
    for x in (14, 15, 16):
        m.set(x, F + 1, 1, slab("dark_oak", "top"))
    m.set(14, F + 2, 1, CANDLE.format(2)); m.set(16, F + 2, 1, LECTERN.format("south")) if False else None; chair(m, 15, F + 1, 2, "north")
    m.set(7, F + 1, 5, planter()); m.set(13, F + 1, 5, planter())
    for x in (2, 6, 14, 18):
        put(m, x, F + 5, 5, MC + "purple_wall_banner[facing=north]"); put(m, x, F + 5, 15, MC + "red_wall_banner[facing=south]")
    # salon over the street
    for x in range(3, 13):
        for z in (15, 16, 17):
            m.set(x, F + 1, z, CARPET.format("red" if x in (3, 12) or z in (15, 17) else "yellow"))
    for z in (16, 17):
        chair(m, 1, F + 1, z, "east")
    m.set(1, F + 1, 15, SHELF); m.set(1, F + 2, 15, SHELF); m.set(1, F + 1, 18, planter()); m.set(2, F + 1, 18, SHELF); m.set(2, F + 2, 18, JAR)
    for x in (5, 6, 7):
        chair(m, x, F + 1, 18, "north")
    m.set(7, F + 1, 15, planter())
    table(m, 5, 16, 6, 16, F + 1, "white"); m.set(5, F + 2, 16, CANDLE.format(4)); chair(m, 4, F + 1, 16, "east"); chair(m, 7, F + 1, 16, "west")
    m.set(12, F + 1, 18, CHISEL); m.set(12, F + 2, 18, STATUE.format("north"))
    m.set(15, F + 1, 15, MC + "cartography_table"); m.set(14, F + 1, 15, LECTERN.format("south")); m.set(13, F + 1, 15, CHEST.format("south"))
    # galleries at the sides
    for s, x0 in ((1, 1), (-1, 19)):
        f = "east" if s > 0 else "west"
        for z in (8, 12):
            m.set(x0, F + 1, z, CHISEL); m.set(x0, F + 2, z, STATUE.format(f))
        m.set(x0, F + 1, 10, stairs("smooth_quartz", d.OPP[f])); spot(m, SIT, x0, F + 1, 10, f)
        for z in (9, 11):
            put(m, x0, F + 4, z, MC + f"red_wall_banner[facing={f}]") if False else None
    # windows all round
    for x in (3, 6, 14, 17):
        tall(m, x, F + 3, zf, "south", 3, L); tall(m, x, F + 3, 0, "north", 3, L)
    for z in (3, 9, 11, 16):
        tall(m, 0, F + 3, z, "west", 3, L); tall(m, 20, F + 3, z, "east", 3, L)
    # balconies: before the salon and over the garden side (that one is only a tall door with a railing)
    leaves(m, C, zf, "x", F + 1)
    for x in range(5, 16):
        for z in (20, 21):
            m.set(x, F, z, MARBLE)
        m.set(x, F + 1, 21, d.wall_post("diorite") if x % 2 else slab("smooth_quartz")) if x not in (5, 15) else None
        m.set(x, F - 1, 21, L.frieze if x % 3 else GOLD) if x not in (5, 15) else None
    # giant columns of the front with the pediment
    for x in (5, 8, 12, 15):
        for y in range(1, T + 1):
            m.set(x, y, 21, MARBLE if y in (1, F) else GOLD if y in (T, F - 1) else PILLAR if x in (5, 15) else o.pillar("full_pillar", PORPHYRY, "blockypillar"))
    for x in range(4, 17):
        for z in (20, 21):
            m.set(x, T + 1, z, L.frieze if z == 21 and x % 2 else MARBLE)
            k = min(x - 4, 16 - x)
            for y in range(T + 2, T + 2 + k + 1):
                m.set(x, y, z, MARBLE if y == T + 2 + k else PORPHYRY)
    for x, y in ((C, T + 4), (C - 1, T + 4), (C + 1, T + 4), (C, T + 5), (C, T + 3)):
        m.set(x, y, 21, GOLD)
    m.set(C, T + 9, 21, GOLD); m.set(C, T + 10, 21, STATUE.format("south"))
    for x in (4, 16):
        m.set(x, T + 3, 21, URN) if m.get(x, T + 3, 21) == AIR else None
    steps_front(m, 5, 15)
    # ceilings and gilded roof with the opening
    for x in range(1, 20):
        for z in range(1, zf):
            if not (7 < x < 13 and 7 < z < 13):
                m.set(x, T + 1, z, L.beam if x % 4 == 1 or z % 4 == 1 else QUARTZ)
            if m.get(x, H, z) == AIR and not (7 < x < 13 and 7 < z < 13) and not (x >= 14 and z >= 16):
                pass
    o.hipped(m, 0, 0, 20, zf, T + 1, 1, [hole], L.clay)
    for x, z in ((0, 0), (20, 0), (0, zf), (20, zf)):
        m.set(x, T + 2, z, CHISEL); m.set(x, T + 3, z, URN)
    chandelier(m, C, H, 16, 1); chandelier(m, C, H, 3, 1); chandelier(m, 3, H, 10, 1); chandelier(m, 17, H, 10, 1); chandelier(m, 4, H, 16, 1)
    for x, z in ((C, 3), (5, 16), (13, 16), (3, 10), (17, 10)):
        chandelier(m, x, T, z, 2)
    glow(m, 2, 3, 2, 18, 5, 16, 5, 12); glow(m, 2, F + 3, 2, 18, F + 4, 17, 5, 12)


def peristyl(rich):
    """Garden court behind the hall: a colonnade on three sides, beds with roses and a long basin, at the end a wall of water with the river god."""
    L = Look(rich)
    m = Model(21, 20, 21)
    m.spots = []
    H = 6
    m.fill(0, 0, 0, 20, 0, 20, STONE)
    m.fill(4, 0, 4, 16, 0, 20, GRASS)
    for x in range(0, 21):
        for z in range(0, 21):
            if x in (0, 20) or z == 0:
                for y in range(1, H + 1):
                    p = (z % 5 == 0 if x in (0, 20) else x % 5 == 0)
                    m.set(x, y, z, L.foot if y == 1 else (L.cap if y == H else PILLAR) if p else L.band if y == 2 else L.frieze if y == H else L.wall)
    for x in range(1, 20):
        for z in range(1, 21):
            if x < 4 or x > 16 or z < 4:
                u, v = x % 3, z % 3
                m.set(x, 0, z, PORPHYRY if u == 0 and v == 0 else MARBLE if (u + v) % 2 else TRAVERTINE if not rich else SERPENTINE)
    blind(m, L, 0); blind(m, L, 20)
    # colonnade
    posts = [(4, z) for z in range(4, 21, 4)] + [(16, z) for z in range(4, 21, 4)] + [(8, 4), (12, 4)]
    for x, z in posts:
        for y in range(1, H):
            m.set(x, y, z, MARBLE if y == 1 else GOLD if y == H - 1 else o.pillar("full_pillar", GIALLO if rich else MARBLE, "blockypillar"))
    for x in range(4, 17):
        m.set(x, H, 4, L.frieze if x % 2 else MARBLE)
    for z in range(4, 21):
        for x in (4, 16):
            m.set(x, H, z, L.frieze if z % 2 else MARBLE)
    for x in range(1, 20):
        for z in range(1, 21):
            if x < 4 or x > 16 or z < 4:
                m.set(x, H, z, DARK if (x + z) % 3 == 0 else MC + "spruce_planks")
    # lean-to roofs, highest at the outer wall
    for x in range(-1, 22):
        for z in range(-1, 21):
            e = min(x, 20 - x, z)
            if e <= 4 and 0 <= x <= 20 and z >= 0:
                y = H + 1 + (4 - e) // 2
                f = "west" if e == x and x <= z and x < 10 else "east" if e == 20 - x and 20 - x <= z and x > 10 else "north"
                m.set(x, y, z, o.shingle(f, "bottom", "straight", L.clay, kind="shingle_flat" if (4 - e) % 2 else "shingle_flat_lower"))
                if e == 0:
                    m.set(x, H + 1, z, L.wall); m.set(x, H + 2, z, L.wall); m.set(x, H + 3, z, slab("smooth_quartz") if (x + z) % 4 else CHISEL)
                elif y > H + 1:
                    m.set(x, H + 1, z, L.wall) if False else None
    # garden: long basin on the axis, crossing paths, roses, cypresses, benches
    for x in range(8, 13):
        for z in range(7, 16):
            rim = x in (8, 12) or z in (7, 15)
            m.set(x, 0, z, MARBLE if rim else SERPENTINE); m.set(x, 1, z, MARBLE if rim else WATER)
    m.set(10, 1, 11, CHISEL); m.set(10, 2, 11, CHISEL if rich else URN)
    if rich:
        m.set(10, 3, 11, GOLD); m.set(10, 4, 11, STATUE.format("south"))
    for x, z in ((8, 7), (12, 7), (8, 15), (12, 15)):
        m.set(x, 2, z, URN)
    for x in range(5, 16):
        for z in range(5, 21):
            if m.get(x, 0, z) == GRASS and (x in (7, 13) or z in (6, 16, 17) or 9 <= x <= 11 and z > 15 or z == 5 and 9 <= x <= 11):
                m.set(x, 0, z, TRAVERTINE)
            elif m.get(x, 0, z) == GRASS and m.get(x, 1, z) == AIR:
                m.set(x, 1, z, [MC + "red_tulip", LAUREL, MC + "rose_bush[half=lower]", MC + "azure_bluet"][(x + z * 2) % 4] if (x + z * 2) % 4 != 2 else MC + "allium")
    for x, z in ((5, 7), (15, 7), (5, 14), (15, 14)):
        cypress(m, x, z, 6)
    for x, f in ((6, "east"), (14, "west")):
        for z in (10, 11, 12):
            m.set(x, 0, z, TRAVERTINE); m.set(x, 1, z, stairs("smooth_quartz", d.OPP[f])); spot(m, SIT, x, 1, z, f) if z != 11 else None
    # the wall of water at the end
    for x in range(7, 14):
        for y in range(1, H):
            m.set(x, y, 0, SERPENTINE if 8 <= x <= 12 else o.pillar("full_pillar", PORPHYRY, "blockypillar") if y < H - 1 else GOLD)
    for x in range(8, 13):
        m.set(x, 1, 1, WATER); m.set(x, 0, 1, SERPENTINE); m.set(x, 1, 2, MARBLE)
    m.set(7, 1, 1, MARBLE); m.set(13, 1, 1, MARBLE); m.set(7, 2, 1, URN); m.set(13, 2, 1, URN)
    m.set(10, 1, 1, CHISEL); m.set(10, 2, 1, CHISEL); m.set(10, 3, 1, STATUE.format("south")); m.set(7, 1, 2, MARBLE); m.set(13, 1, 2, MARBLE)
    for x, z in ((2, 5), (18, 5), (2, 15), (18, 15), (5, 2), (15, 2)):
        m.set(x, H - 1, z, d.lantern(True))
    for x, z in ((2, 3), (18, 3)):
        m.set(x, 1, z, CHISEL); m.set(x, 2, z, STATUE.format("south"))
    for x, z in ((1, 7), (19, 7), (1, 14), (19, 14)):
        m.set(x, 1, z, POT)
    return m


def cypress(m, x, z, h):
    from urbs import cypress as c
    c(m, x, z, h)


def hof(_=False):
    """Behind the hall as long as there is no court: a meadow with a well, a laundry line of herbs and an olive tree."""
    m = Model(21, 8, 21)
    m.spots = []
    for x in range(21):
        for z in range(21):
            path = 9 <= x <= 11 and z > 9 or 8 <= x <= 12 and 7 <= z <= 11
            m.set(x, 0, z, STONE if x in (0, 20) and False else TRAVERTINE if path else GRASS)
            if not path and (x * 7 + z * 13) % 11 == 0:
                m.set(x, 1, z, MC + ["poppy", "oxeye_daisy", "short_grass", "dandelion", "cornflower"][(x + z) % 5])
    for x in range(9, 12):
        for z in range(8, 11):
            m.set(x, 1, z, MARBLE if (x, z) != (10, 9) else WATER)
    m.set(10, 0, 9, STONE)
    for x in (9, 11):
        m.set(x, 2, 9, d.fence("dark_oak")); m.set(x, 3, 9, d.fence("dark_oak"))
    for x in (9, 10, 11):
        m.set(x, 4, 9, slab("dark_oak"))
    for x, z in ((4, 5), (16, 14)):
        from aeterna_palatin import olive
        olive(m, x, z)
    for z in (5, 6, 7):
        m.set(14, 0, z, MC + "farmland[moisture=7]"); m.set(14, 1, z, MC + "carrots[age=5]"); m.set(16, 0, z, MC + "farmland[moisture=7]"); m.set(16, 1, z, MC + "wheat[age=6]"); m.set(15, 0, z, WATER if z == 6 else GRASS)
    m.set(15, 1, 6, slab("spruce"))
    return m


def hortulus(_=False):
    """A place for a wing, still free: lawn with a hedge and a bench; closes the door in the wall of the house again."""
    m = Model(W, 6, D)
    m.spots = []
    for x in range(W - 1):
        for z in range(D):
            m.set(x, 0, z, GRASS)
            if (x * 5 + z * 11) % 13 == 0 and 1 < x < 17:
                m.set(x, 1, z, MC + ["poppy", "oxeye_daisy", "short_grass", "dandelion", "allium"][(x + z) % 5])
    for x in range(3, 16):
        for z in (4, 16):
            m.set(x, 1, z, LEAF if x % 6 else URN) if x != 9 else m.set(x, 1, z, None)
            if x % 6 == 0:
                m.set(x, 1, z, CHISEL); m.set(x, 2, z, URN)
    for x in range(4, 15):
        m.set(x, 0, Z, TRAVERTINE)
    for z in range(5, 16):
        m.set(9, 0, z, TRAVERTINE)
    m.set(9, 1, Z, CHISEL); m.set(9, 2, Z, STATUE.format("south"))
    for z in (Z - 1, Z + 1):
        m.set(4, 1, z, stairs("smooth_quartz", "west")); spot(m, SIT, 4, 1, z, "east")
    for x in (W - 1,):
        for z in range(D):
            for y in range(0, 6):
                m.set(x, y, z, KEEP)
        L = Look(False)
        blind(m, L, x)
        for k in range(-2, 3):
            m.set(x, 0, Z + k, STONE)
    return m


def gang(_=False):
    """Only the passage through the wall of the house: set again when the hall or the court behind a wing has been rebuilt."""
    m = Model(1, 6, D)
    m.spots = []
    for z in range(D):
        for y in range(6):
            m.set(0, y, z, KEEP)
    for k in (-2, -1, 0, 1, 2):
        for y in range(0, 5):
            m.set(0, y, Z + k, MARBLE if y in (0, 4) else PILLAR if abs(k) == 2 else None)
    m.set(0, 4, Z, GOLD)
    return m


PIECES = {"gang1": (gang, False)}
for _n, _f in list(WINGS.items()) + [("atrium", atrium), ("peristyl", peristyl)]:
    for _i, _r in ((1, False), (2, True)):
        PIECES[f"{_n}{_i}"] = (_f, _r)
PIECES["hof1"], PIECES["hortulus1"] = (hof, False), (hortulus, False)


def whole(rich, wings, court=True, mark=True):
    """The house as it stands on its ground, for pictures and for checking that all doors meet; wings = names front left, back left, front right, back right."""
    from aeterna_palatin import area_domus
    ground, _ = area_domus()
    big = Model(61, 44, 45)
    big.blocks = {k: v for k, v in ground.blocks.items() if k[1] == 0 or min(k[0], 60 - k[0], k[2], 44 - k[2]) == 0}
    parts = [(peristyl(rich) if court else hof(), 20, 1, 0), (atrium(rich), 20, 22, 0)]
    for name, (ox, oz, turn) in zip(wings, ((1, 22, 0), (1, 1, 0), (40, 22, 2), (40, 1, 2))):
        parts.append((WINGS[name](rich) if name else hortulus(), ox, oz, turn))
    for m, ox, oz, turn in parts:
        for x in range(m.sx):
            for z in range(m.sz):
                for y in range(m.sy):
                    s = m.get(x, y, z)
                    if s == KEEP:
                        continue
                    px, pz = (ox + x, oz + z) if not turn else (ox + m.sx - 1 - x, oz + m.sz - 1 - z)
                    big.set(px, y, pz, s if not turn else turned(s))
    return big


def turned(s):
    if "[" not in s:
        return s
    swap = {"north": "south", "south": "north", "east": "west", "west": "east"}
    head, props = s.split("[", 1)
    out = []
    for kv in props.split("]")[0].split(","):
        k, v = kv.split("=")
        out.append(f"{swap.get(k, k)}={swap.get(v, v)}")
    return head + "[" + ",".join(sorted(out)) + "]" + s.split("]", 1)[1]


if __name__ == "__main__":
    import os, sys
    from voxel import hollow
    from gen_roma import trim, clear_doors
    here = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/rome/domus"))
    os.makedirs(here, exist_ok=True)
    from preview import icon
    icons = os.path.abspath(os.path.join(here, "../../../../assets/rebuildrome/textures/gui/domus"))
    os.makedirs(icons, exist_ok=True)
    for name, (fn, rich) in PIECES.items():
        if sys.argv[1:] and not any(q in name for q in sys.argv[1:]):
            continue
        m = fn(rich)
        clear_doors(m)
        leaks = seal(m)
        trim(m)
        if m.sx in (1, W):                                              # the wall of the house belongs to the house: only the passage is ours
            for y in range(m.sy):
                for z in range(D):
                    if abs(z - Z) > 2 or y > 4:
                        m.set(m.sx - 1, y, z, KEEP)
        saved = hollow(m)
        m.save(os.path.join(here, name + ".blueprint"), "domus/" + name + ".blueprint", (0, 0, 0))
        if name != "gang1":
            icon(fn(rich), os.path.join(icons, name + ".png"), 160, 140, KEEP)
        print(f"wrote domus/{name} {m.sx}x{m.sy}x{m.sz}, {len(m.blocks)} blocks (+{saved} hidden)", leaks[:4] or "")
