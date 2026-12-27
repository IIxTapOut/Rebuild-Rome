"""Tiny voxel model + Structurize .blueprint writer for the Rebuild Rome style generator.

Coordinates: x east, y up, z south. Layer y=0 is the ground layer (sits at terrain level, replaces the top block);
primary_offset.y = 1 so that Structurize/our placer treat layer 0 as ground (groundLevel = offset.y - 1).
Block states are written like "minecraft:brick_stairs[facing=north,half=bottom]". Blocks of Domum Ornamentum that take the
look of other blocks carry their materials behind the state: "domum_ornamentum:shingle[…]{minecraft:block/clay=minecraft:terracotta;…}"
(see ornament.py) – they become a palette entry plus a tile entity.
"""
import gzip, io
import nbtlib
from nbtlib import Compound, List, String, Short, Int, IntArray, Byte

AIR = "minecraft:air"
KEEP = "structurize:blocksubstitution"


# The generators speak of quartz (the look they were drawn with); what is built is our own marble, see tools/marble.py.
MARBLE = {"minecraft:quartz_block": "rebuildrome:marble", "minecraft:smooth_quartz": "rebuildrome:smooth_marble", "minecraft:quartz_bricks": "rebuildrome:marble_bricks",
          "minecraft:quartz_pillar": "rebuildrome:marble_pillar", "minecraft:chiseled_quartz_block": "rebuildrome:chiseled_marble",
          "minecraft:quartz_stairs": "rebuildrome:marble_stairs", "minecraft:quartz_slab": "rebuildrome:marble_slab",
          "minecraft:smooth_quartz_stairs": "rebuildrome:smooth_marble_stairs", "minecraft:smooth_quartz_slab": "rebuildrome:smooth_marble_slab"}


def marble(state):
    name, bracket, props = state.partition("[")
    return MARBLE.get(name, name) + bracket + props


def split_materials(s):
    """state{part=material;…} → (state, {part: material})"""
    if not s.endswith("}"):
        return s, {}
    st, mats = s[:-1].split("{", 1)
    return st, dict(kv.split("=") for kv in mats.split(";"))


def parse_state(s):
    if "[" in s:
        name, props = s[:-1].split("[", 1)
        p = dict(kv.split("=") for kv in props.split(",") if kv)
    else:
        name, p = s, {}
    return name, p


class Model:
    def __init__(self, sx, sy, sz):
        self.sx, self.sy, self.sz = sx, sy, sz
        self.blocks = {}
        self.carved = set()          # cells explicitly set to air (dug out), see save()
        self.kept = set()            # hidden cells left out by hollow(): whatever is there may stay

    def set(self, x, y, z, state):
        if 0 <= x < self.sx and 0 <= y < self.sy and 0 <= z < self.sz:
            if state is None or state == AIR:
                self.blocks.pop((x, y, z), None)
                self.carved.add((x, y, z))
            else:
                self.blocks[(x, y, z)] = state
                self.carved.discard((x, y, z))

    def get(self, x, y, z):
        return self.blocks.get((x, y, z), AIR)

    def fill(self, x0, y0, z0, x1, y1, z1, state):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                for x in range(min(x0, x1), max(x0, x1) + 1):
                    self.set(x, y, z, state)

    def clear(self, x0, y0, z0, x1, y1, z1):
        self.fill(x0, y0, z0, x1, y1, z1, None)

    def walls(self, x0, y0, z0, x1, y1, z1, state):
        """Hollow box walls (no floor/ceiling)."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, z0, state); self.set(x, y, z1, state)
            for z in range(z0, z1 + 1):
                self.set(x0, y, z, state); self.set(x1, y, z, state)

    def extra(self):
        """Places for the townspeople, see squares.py."""
        spots = getattr(self, "spots", None)
        return {"rebuildrome": Compound({"spots": List[IntArray]([IntArray(list(p)) for p in spots])})} if spots else {}

    def hut_data(self, at):
        """What MineColonies reads from the hut block of a blueprint: kind of building, file, size and tagged places
        (hut = {type, path, name, sits}: seats for guests)."""
        h = self.hut
        pos = lambda x, y, z: Compound({"x": Int(x), "y": Int(y), "z": Int(z)})
        tags = [Compound({"tagPos": pos(x - at[0], y - at[1], z - at[2]), "tagNameList": List[Compound]([Compound({"tagName": String("sit")})])}) for x, y, z in h["sits"]]
        file = String(h["path"] + ".blueprint")
        return Compound({"x": Short(at[0]), "y": Short(at[1]), "z": Short(at[2]), "id": String("minecolonies:colonybuilding"), "type": String(h["type"]),
                         "pack": String("Roma"), "path": file, "version": Int(2), "colony": Int(0), "inWarehouse": Byte(0), "tagSIze": Int(0), "inventory": List[Compound]([]),
                         "blueprintDataProvider": Compound({
                             "corner1": pos(-at[0], -at[1], -at[2]), "corner2": pos(self.sx - 1 - at[0], self.sy - 1 - at[1], self.sz - 1 - at[2]),
                             "path": file, "pack": String("Roma"), "schematicName": String(h["name"]), "posTagMap": List[Compound](tags)})})

    def save(self, path, name, offset):
        from steady import steady
        steady(self)
        palette, index = [AIR], {AIR: 0}
        flat, tiles = [], []
        for y in range(self.sy):
            for z in range(self.sz):
                for x in range(self.sx):
                    st = self.blocks.get((x, y, z), AIR)
                    if st == AIR and ((x, y, z) in self.kept or y < offset[1] and (x, y, z) not in self.carved):
                        st = KEEP    # ground layers: untouched cells keep the terrain (grass, water) instead of digging
                    st, mats = split_materials(st)
                    st, mats = marble(st), {k: MARBLE.get(v, v) for k, v in mats.items()}
                    if mats:
                        tiles.append(Compound({"x": Short(x), "y": Short(y), "z": Short(z), "id": String("domum_ornamentum:materially_retexturable"),
                                               "textureData": Compound({k: String(v) for k, v in mats.items()})}))
                    if st not in index:
                        index[st] = len(palette)
                        palette.append(st)
                    flat.append(index[st])
        if len(flat) % 2:
            flat.append(0)
        packed = []
        for i in range(0, len(flat), 2):
            v = (flat[i] << 16) | (flat[i + 1] & 0xFFFF)
            if v >= 2 ** 31:
                v -= 2 ** 32
            packed.append(v)
        pal = []
        for st in palette:
            n, p = parse_state(st)
            c = Compound({"Name": String(n)})
            if p:
                c["Properties"] = Compound({k: String(v) for k, v in p.items()})
            pal.append(c)
        if getattr(self, "hut", None):
            tiles.append(self.hut_data(offset))
        root = Compound({
            "size_x": Short(self.sx), "size_y": Short(self.sy), "size_z": Short(self.sz),
            "palette": List[Compound](pal),
            "blocks": IntArray(packed),
            "tile_entities": List[Compound](tiles),
            "entities": List[Compound]([]),
            "required_mods": List[String]([]),
            "name": String(name),
            "version": Byte(1),
            "mcversion": Int(3955),
            "optional_data": Compound({"structurize": Compound({"primary_offset": Compound(
                {"x": Int(offset[0]), "y": Int(offset[1]), "z": Int(offset[2])})}), **self.extra()}),
        })
        raw = io.BytesIO()
        nbtlib.File(root).write(raw)
        with open(path, "wb") as f:                                    # no timestamp: same model → same bytes
            f.write(gzip.compress(raw.getvalue(), mtime=0))


def solid(state):
    """A full opaque cube (nobody sees what is behind it)."""
    n = state.split("[")[0].split("{")[0]
    return any(n.endswith(e) for e in SOLID) and not n.endswith(("slab", "stairs", "wall", "fence", "pane"))


SOLID = ("stone_bricks", "sandstone", ":bricks", "smooth_stone", "quartz_block", "smooth_quartz", "quartz_bricks", "quartz_pillar", "white_concrete", "terracotta", "planks", "stone_tile",
         "tuff_bricks", "polished_tuff", "polished_andesite", "polished_diorite", "polished_granite", "calcite", ":andesite", ":granite", ":diorite", ":tuff", "gilded_stone", ":stone", ":cobblestone",
         "dirt", "cut_copper", "mud_bricks", "_ore")
FALLS = ("sand", "gravel", "concrete_powder")


def hollow(m):
    """Leaves out what is walled in on all six sides: a builder needs every block, and these nobody would ever see.
    Not under sand or gravel, and not in the ground layer. Returns how many blocks that saves."""
    gone = [(x, y, z) for (x, y, z), s in m.blocks.items() if y > 0 and solid(s) and not m.get(x, y + 1, z).split("[")[0].endswith(FALLS)
            and all(solid(m.get(x + a, y + b, z + c)) for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))]
    for c in gone:
        m.blocks.pop(c)
        m.kept.add(c)
    return len(gone)


# ---------------------------------------------------------------- helpers for roofs and details

def stairs(block, facing, half="bottom", shape="straight"):
    return f"minecraft:{block}_stairs[facing={facing},half={half},shape={shape},waterlogged=false]"


def slab(block, typ="bottom"):
    return f"minecraft:{block}_slab[type={typ},waterlogged=false]"


def gable_roof(m, x0, z0, x1, z1, base_y, block, ridge_axis="x", wall=None, overhang=1, ridge_slab=True):
    """Gable roof over the rectangle (inclusive), ridge along ridge_axis, eaves overhang; fills the gable ends with
    `wall` (triangles) so the attic is closed."""
    if ridge_axis == "x":
        a0, a1 = z0 - overhang, z1 + overhang        # slope direction
        b0, b1 = x0 - overhang, x1 + overhang        # along the ridge
    else:
        a0, a1 = x0 - overhang, x1 + overhang
        b0, b1 = z0 - overhang, z1 + overhang
    width = a1 - a0 + 1
    steps = width // 2
    for i in range(steps):
        y = base_y + i
        for b in range(b0, b1 + 1):
            lo, hi = a0 + i, a1 - i
            if ridge_axis == "x":
                m.set(b, y, lo, stairs(block, "south")); m.set(b, y, hi, stairs(block, "north"))
            else:
                m.set(lo, y, b, stairs(block, "east")); m.set(hi, y, b, stairs(block, "west"))
        # gable triangles (inside the walls only)
        if wall:
            for a in range(a0 + i + 1, a1 - i):
                if ridge_axis == "x":
                    if x0 <= x1:
                        if z0 <= a <= z1:
                            m.set(x0, y, a, wall); m.set(x1, y, a, wall)
                else:
                    if x0 <= a <= x1:
                        m.set(a, y, z0, wall); m.set(a, y, z1, wall)
    if width % 2 == 1:   # odd width: ridge row
        y = base_y + steps
        mid = a0 + steps
        for b in range(b0, b1 + 1):
            st = slab(block) if ridge_slab else f"minecraft:{block}s"
            if ridge_axis == "x":
                m.set(b, y, mid, st)
            else:
                m.set(mid, y, b, st)
    return base_y + steps


def hip_roof(m, x0, z0, x1, z1, base_y, block, overhang=1, hole=None):
    """Hipped roof: every cell's height = distance to the outer edge (stairs facing the higher side).
    `hole` (x0,z0,x1,z1) leaves an opening (compluvium) – the roof then slopes into it as well."""
    X0, Z0, X1, Z1 = x0 - overhang, z0 - overhang, x1 + overhang, z1 + overhang
    def dist(x, z):
        d = min(x - X0, X1 - x, z - Z0, Z1 - z)
        if hole:
            hx0, hz0, hx1, hz1 = hole
            if hx0 <= x <= hx1 and hz0 <= z <= hz1:
                return None
            dh = max(hx0 - x, x - hx1, hz0 - z, z - hz1) - 1
            d = min(d, dh)
        return d
    top = 0
    for z in range(Z0, Z1 + 1):
        for x in range(X0, X1 + 1):
            d = dist(x, z)
            if d is None:
                continue
            y = base_y + d
            top = max(top, y)
            # which neighbour is lower → stairs face away from it (towards the higher side)
            nbrs = {"north": (x, z - 1), "south": (x, z + 1), "west": (x - 1, z), "east": (x + 1, z)}
            lower = [f for f, (nx, nz) in nbrs.items()
                     if not (X0 <= nx <= X1 and Z0 <= nz <= Z1) or dist(nx, nz) is None or dist(nx, nz) < d]
            higher = [f for f, (nx, nz) in nbrs.items()
                      if X0 <= nx <= X1 and Z0 <= nz <= Z1 and dist(nx, nz) is not None and dist(nx, nz) > d]
            opp = {"north": "south", "south": "north", "east": "west", "west": "east"}
            if higher and lower:
                m.set(x, y, z, stairs(block, higher[0]))
            elif lower and not higher:
                # local top (ridge or peak)
                m.set(x, y, z, slab(block))
            else:
                m.set(x, y, z, f"minecraft:{block}s")
    return top
