#!/usr/bin/env python3
"""
Isometric renderer for GameTest scene exports (run/rr_exports/*.scene → PNG).

Lets us (and Finn) judge terrain blending and buildings without launching the game.
Block colours are averaged from the vanilla textures inside the Minecraft client jar.

Usage:
    python3 tools/render_scene.py run/rr_exports/*.scene --out renders/ [--jar path/to/client.jar] [--scale 14]
    python3 tools/render_scene.py scene.scene --angle 1   # rotate camera by 90° steps (0-3)
    python3 tools/render_scene.py path/to/house5.blueprint  # preview a style-pack blueprint directly
    … --below 5   only the layers below y = 5: looks into the rooms;  --front 20   cuts away everything south of z = 20
"""
import argparse
import glob
import io
import os
import sys
import zipfile

from PIL import Image, ImageDraw, ImageFont

DEFAULT_JARS = [
    os.path.expanduser("~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar"),
    "build/moddev/artifacts/neoforge-21.1.268-client-extra-aka-minecraft-resources.jar",
]
GRASS_TINT = (145, 189, 89)
FOLIAGE_TINT = (119, 171, 47)
SKIP = ("torch", "button", "barrier", "structure_void", ":light")
# plants: drawn as little pictures standing in the cell
PLANTS = ("short_grass", "tall_grass", "fern", "dead_bush", "sunflower", "wildflower", "dandelion", "poppy", "tulip", "azure_bluet", "oxeye_daisy", "cornflower", "allium",
          "lily_of_the_valley", "sapling", "orchid", "rose_bush", "lilac", "peony", "wheat", "carrots", "potatoes", "beetroots", "_grass", "marigold", "hibiscus", "_iris",
          "heather", "bluebell", "lavender", "anemone", "cattail", "flax", "sweet_berry_bush", "sugar_cane", "cobweb")
NO_PLANT = ("block", "potted", "leaves")
CROPS = {"wheat": "wheat_stage7", "carrots": "carrots_stage3", "potatoes": "potatoes_stage3", "beetroots": "beetroots_stage3", "sweet_berry_bush": "sweet_berry_bush_stage3", "flax": "flax_stage7"}


def plant(state):
    n = state.split("[")[0].split("|")[0]
    return any(p in n for p in PLANTS) and not any(p in n for p in NO_PLANT) and not n.endswith(("_slab", "_stairs"))
STRIP_SUFFIXES = ("_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_trapdoor",
                  "_door", "_pane", "_carpet", "_vertical_slab")
WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped")


ALIASES = {"waxed_cut_copper": "cut_copper", "cartography_table": "cartography_table_top", "decorated_pot": "terracotta", "water_cauldron": "cauldron_side", "chest": "oak_planks", "trapped_chest": "oak_planks", "barrel": "barrel_side", "campfire": "campfire_log",
           "smooth_quartz": "quartz_block_bottom", "quartz": "quartz_block", "wall_sign": "oak_planks",
           "crafting_table": "crafting_table_top", "furnace": "furnace_front", "bookshelf": "bookshelf"}
MOD_JAR_GLOBS = [os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.ldtteam/*/*/*/*.jar"),
                 os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/maven.modrinth/natures-spirit/*/*/*.jar"),
                 os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/maven.modrinth/supplementaries/*/*/*.jar")]
OWN_TEXTURES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/rebuildrome/textures/block")


class Palette:
    """Average texture colours, looked up in the Minecraft client jar and in mod jars (Domum Ornamentum ...)."""

    def __init__(self, jar_path):
        self.cache = {}
        self.unknown = set()
        self.index = {}  # (namespace, basename) -> (zipfile, path)
        jars = ([jar_path] if jar_path else []) + [j for g in MOD_JAR_GLOBS for j in glob.glob(g)]
        for j in jars:
            try:
                z = zipfile.ZipFile(j)
            except (zipfile.BadZipFile, FileNotFoundError):
                continue
            for n in z.namelist():
                if "/textures/block/" in n and n.endswith(".png"):
                    ns = n.split("/")[1]
                    self.index.setdefault((ns, os.path.basename(n)[:-4]), (z, n))

        for f in glob.glob(os.path.join(OWN_TEXTURES, "**", "*.png"), recursive=True):
            self.index.setdefault(("rebuildrome", os.path.basename(f)[:-4]), (None, f))

    def _avg(self, tex, ns="minecraft"):
        hit = self.index.get((ns, tex)) or self.index.get(("minecraft", tex))
        if not hit:
            return None
        try:
            data = hit[0].read(hit[1]) if hit[0] else open(hit[1], "rb").read()
            img = Image.open(io.BytesIO(data)).convert("RGBA").crop((0, 0, 16, 16))
        except Exception:
            return None
        px = [p for p in getattr(img, "get_flattened_data", img.getdata)() if p[3] > 30]
        if not px:
            return None
        n = len(px)
        return tuple(sum(p[i] for p in px) // n for i in range(3))

    def sprite(self, state, size):
        """Picture of a plant, {size} pixels high, or None."""
        key = ("sprite", state, size)
        if key not in self.cache:
            full = state.split("[")[0].split("|")[0]
            ns, name = full.split(":") if ":" in full else ("minecraft", full)
            half = "upper" if "half=upper" in state else "lower"
            img = None
            for c in (CROPS.get(name), name, f"{name}_{'top' if half == 'upper' else 'bottom'}", f"{name}_{half}", f"{name}_top", f"{name}_1", f"{name}_0", f"{name}_stage7"):
                hit = c and (self.index.get((ns, c)) or self.index.get(("minecraft", c)))
                if hit:
                    img = Image.open(io.BytesIO(hit[0].read(hit[1]) if hit[0] else open(hit[1], "rb").read())).convert("RGBA").crop((0, 0, 16, 16))
                    if any(q in name for q in ("grass", "fern")):
                        r, g, b, a = img.split()
                        img = Image.merge("RGBA", [q.point(lambda v, t=t: v * t // 255) for q, t in zip((r, g, b), GRASS_TINT)] + [a])
                    img = img.resize((size, size), Image.NEAREST)
                    break
            if img is None:
                self.unknown.add(state)
            self.cache[key] = img
        return self.cache[key]

    def _candidates(self, name, face):
        base = name
        for s in STRIP_SUFFIXES:
            if base.endswith(s):
                base = base[: -len(s)]
                break
        names = [name, base]
        if base in ALIASES:
            names.append(ALIASES[base])
        for color_suffix in ("_bed", "_carpet", "_banner", "_wall_banner"):
            if name.endswith(color_suffix):
                names.append(name[: -len(color_suffix)] + "_wool")
        if base.endswith("_wall_sign") or base.endswith("_sign"):
            names.append(base.replace("_wall_sign", "").replace("_sign", "") + "_planks")
        if base.endswith("_wood"):
            names.append(base[:-5] + "_log")
        if base == "water":
            names.append("water_still")
        if base in WOODS:
            names.append(base + "_planks")
        if base.endswith("_brick"):
            names.append(base + "s")
        if base.endswith("_tile"):
            names.append(base + "s")
        if base.startswith("smooth_"):
            names.append(base[7:])
        if base.startswith("polished_"):
            names.append(base[9:])
        if base == "petrified_oak":
            names.append("oak_planks")
        out = []
        for n in names:
            out += ([n + "_top", n] if face == "top" else [n + "_side", n, n + "_front"])
        return out

    def color(self, block_id, face):
        if block_id.endswith(":water"):
            return (64, 112, 196)
        key = (block_id, face)
        if key in self.cache:
            return self.cache[key]
        full = block_id.split("|")[0]
        ns = full.split(":")[0] if ":" in full else "minecraft"
        name = full.split(":")[-1].replace("block/", "").removeprefix("waxed_")
        name = name if not name.endswith("copper_block") else "copper_block"
        col = None
        for c in self._candidates(name, face):
            col = self._avg(c, ns)
            if col:
                if c in ("grass_block_top",) or c.endswith("_leaves") or c == "vine":
                    tint = GRASS_TINT if c == "grass_block_top" else FOLIAGE_TINT
                    col = tuple(col[i] * tint[i] // 255 for i in range(3))
                break
        if col is None:
            self.unknown.add(block_id)
            col = (138, 138, 138)
        self.cache[key] = col
        return col


def load_blueprint(path):
    """Structurize .blueprint → same tuple as load_scene (Domum blocks resolved to their main texture)."""
    import nbtlib
    r = nbtlib.load(path)
    sx, sy, sz = int(r["size_x"]), int(r["size_y"]), int(r["size_z"])
    names = [str(p["Name"]) for p in r["palette"]]
    props = ["".join(f",{k}={v}" for k, v in sorted((str(a), str(b)) for a, b in p.get("Properties", {}).items())) for p in r["palette"]]
    packed = [int(v) for v in r["blocks"]]
    flat = []
    for i in range(sx * sy * sz):
        w = packed[i // 2]
        v = (w >> 16) if i % 2 == 0 else w
        flat.append(v & 0xFFFF)
    tex_at = {}
    for te in r.get("tile_entities", []):
        td = te.get("textureData")
        if td:
            first = next(iter(td.values()), None)
            if first is not None:
                tex_at[(int(te["x"]), int(te["y"]), int(te["z"]))] = str(first)
    palette, index = ["minecraft:air"], {"minecraft:air": 0}
    layers = []
    for y in range(sy):
        layer = []
        for z in range(sz):
            for x in range(sx):
                k = flat[(y * sz + z) * sx + x]
                n = names[k]
                if n.startswith("structurize:") or "blockhut" in n:
                    n = "minecraft:air"
                if n.startswith("domum_ornamentum:") and (x, y, z) in tex_at:
                    n = tex_at[(x, y, z)] + "|" + n.split(":")[1]
                if n != "minecraft:air":
                    n += "[" + props[k] + ",]"
                if n not in index:
                    index[n] = len(palette)
                    palette.append(n)
                layer.append(index[n])
        layers.append(layer)
    return sx, sy, sz, palette, layers


FULL = [(0, 0, 0, 16, 16, 16)]
SIDE = {"north": (0, 0, 16, 8), "south": (0, 8, 16, 16), "west": (0, 0, 8, 16), "east": (8, 0, 16, 16)}
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east"}


def plate(side, t, y0=0, y1=16):
    """Thin board standing at one side of the cell."""
    return {"north": (0, y0, 0, 16, y1, t), "south": (0, y0, 16 - t, 16, y1, 16), "west": (0, y0, 0, t, y1, 16), "east": (16 - t, y0, 0, 16, y1, 16)}[side]


def shape(state):
    """Boxes (x0, y0, z0, x1, y1, z1 in sixteenths) a block consists of, roughly."""
    name = state.split("[")[0].split("|")[0]
    get = lambda k, other="": state.split("," + k + "=")[1].split(",")[0].split("]")[0] if "," + k + "=" in state else other
    f = get("facing", "south")
    if name.endswith("_slab"):
        t = get("type", "bottom")
        return FULL if t == "double" else [(0, 0, 0, 16, 8, 16)] if t == "bottom" else [(0, 8, 0, 16, 16, 16)]
    if name.endswith("_stairs") and f in SIDE:
        a, b, c, d_ = SIDE[f]
        top = get("half") == "top"
        return [(0, 8 if top else 0, 0, 16, 16 if top else 8, 16), (a, 0 if top else 8, b, c, 8 if top else 16, d_)]
    if name.endswith("_carpet"):
        return [(0, 0, 0, 16, 1, 16)]
    if name.endswith("_pressure_plate"):
        return [(1, 0, 1, 15, 1, 15)]
    if name.endswith(("_fence", "_pane", "iron_bars")):
        return [(6, 0, 6, 10, 16, 10)]
    if name.endswith(("chain", "lightning_rod")):
        return [(7, 0, 7, 9, 16, 9)]
    if name.endswith("_wall"):
        return [(4, 0, 4, 12, 16, 12)]
    if name.endswith("_trapdoor"):
        return [plate(OPPOSITE.get(f, "north"), 3)] if get("open") == "true" else [(0, 13, 0, 16, 16, 16)] if get("half") == "top" else [(0, 0, 0, 16, 3, 16)]
    if name.endswith("_door"):
        return [plate(OPPOSITE.get(f, "north"), 3)]
    if name.endswith(("_wall_banner", "ladder", "awning", "sconce_wall", "item_shelf")) or "awning_" in name:
        return [plate(OPPOSITE.get(f, "north"), 2)]
    if name.endswith("lantern"):
        return [(5, 0, 5, 11, 9, 11)]
    if name.endswith(("urn", "decorated_pot", "flower_pot", "sack")):
        return [(3, 0, 3, 13, 14, 13)]
    if name.endswith("campfire"):
        return [(0, 0, 0, 16, 5, 16)]
    if name.endswith("_bed"):
        return [(0, 0, 0, 16, 9, 16)]
    if name.endswith("lily_pad"):
        return [(1, 0, 1, 15, 1, 15)]
    if name.endswith("water"):
        return [(0, 0, 0, 16, 14, 16)]
    if name.endswith(("chest", "hopper")):
        return [(1, 0, 1, 15, 14, 15)]
    return FULL


def load_scene(path):
    if path.endswith(".blueprint"):
        return load_blueprint(path)
    with open(path) as f:
        sx, sy, sz = map(int, f.readline().split())
        palette = f.readline().split()
        layers = [list(map(int, f.readline().split())) for _ in range(sy)]
    return sx, sy, sz, palette, layers


def render(path, out_dir, pal, scale, angle, below=None, front=None):
    sx, sy, sz, palette, layers = load_scene(path)
    if below is not None:
        sy, layers = min(sy, below), layers[:below]
    if front is not None:
        sz, layers = min(sz, front), [l[:min(sz, front) * sx] for l in layers]
    solid = [i != 0 and not any(palette[i].split(",")[0].split("|")[0].split("[")[0].endswith(s) if s == ":light" else s in palette[i].split("|")[0].split("[")[0] for s in SKIP) for i in range(len(palette))]

    def get(x, y, z):
        if 0 <= x < sx and 0 <= y < sy and 0 <= z < sz:
            return layers[y][z * sx + x]
        return 0

    # camera rotation: remap coordinates so the camera always looks from +x/+z
    def rot(x, z):
        for _ in range(angle):
            x, z = z, (sx if _ % 2 == 0 else sz) - 1 - x
        return x, z

    w2, h4, h2 = scale // 2, scale // 4, scale // 2
    span = sx + sz
    width = span * w2 + scale
    height = span * h4 + sy * h2 + scale * 2
    img = Image.new("RGB", (width, height), (206, 226, 240))
    d = ImageDraw.Draw(img)
    ox, oy = sz * w2, sy * h2 + scale

    shapes = [shape(p) for p in palette]
    grows = [plant(p) for p in palette]
    full = [solid[i] and not grows[i] and shapes[i] is FULL and not palette[i].split("[")[0].endswith(("_leaves", "glass")) for i in range(len(palette))]
    # neighbours that would hide a block: above and the two sides that face the camera
    inv = lambda a, b: next((dx, dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) if tuple(p - q for p, q in zip(rot(dx, dz), rot(0, 0))) == (a, b))
    seen = [(0, 1, 0)] + [(q[0], 0, q[1]) for q in (inv(1, 0), inv(0, 1))]

    def turn(b):
        x0, y0, z0, x1, y1, z1 = b
        for _ in range(angle):
            x0, z0, x1, z1 = z0, 16 - x1, z1, 16 - x0
        return x0 / 16, y0 / 16, z0 / 16, x1 / 16, y1 / 16, z1 / 16
    shapes = [sorted((turn(b) for b in q), key=lambda b: (b[1], b[0] + b[2])) for q in shapes]

    blocks = []
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                idx = get(x, y, z)
                if not solid[idx]:
                    continue
                rx, rz = rot(x, z)
                if full[idx] and all(0 <= a < sx and b < sy and 0 <= c < sz and full[get(a, b, c)] for a, b, c in ((x + dx, y + dy, z + dz) for dx, dy, dz in seen)):
                    continue
                blocks.append((rx + rz, y, rx, rz, x, z, idx))
    blocks.sort()

    def shade(c, f):
        return tuple(max(0, min(255, int(v * f))) for v in c)

    for _, y, rx, rz, x, z, idx in blocks:
        bid = palette[idx].split("[")[0]
        if grows[idx]:
            pic = pal.sprite(palette[idx], max(4, int(scale * 0.62)))
            if pic:
                img.paste(pic, (int(ox + (rx - rz) * w2 - pic.width / 2), int(oy + (rx + rz + 1) * h4 - (y - 1) * h2 - pic.height)), pic)
            continue
        top = pal.color(bid, "top")
        side = pal.color(bid, "side")
        for x0, y0, z0, x1, y1, z1 in shapes[idx]:
            at = lambda a, b, c: (ox + (rx + a - rz - c) * w2, oy + (rx + a + rz + c) * h4 - (y + b - 1) * h2)
            d.polygon([at(x0, y1, z1), at(x1, y1, z1), at(x1, y0, z1), at(x0, y0, z1)], fill=shade(side, 0.78))
            d.polygon([at(x1, y1, z0), at(x1, y1, z1), at(x1, y0, z1), at(x1, y0, z0)], fill=shade(side, 0.62))
            d.polygon([at(x0, y1, z0), at(x1, y1, z0), at(x1, y1, z1), at(x0, y1, z1)], fill=top)

    name = os.path.splitext(os.path.basename(path))[0]
    try:
        font = ImageFont.load_default(size=16)
    except TypeError:
        font = ImageFont.load_default()
    d.text((10, 8), name.replace("_", " "), fill=(30, 30, 30), font=font)
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, f"{name}{'_a' + str(angle) if angle else ''}{'_y' + str(below) if below is not None else ''}{'_z' + str(front) if front is not None else ''}.png")
    img.save(out)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("scenes", nargs="+")
    ap.add_argument("--out", default="renders")
    ap.add_argument("--jar", default=None)
    ap.add_argument("--scale", type=int, default=14)
    ap.add_argument("--angle", type=int, default=0)
    ap.add_argument("--below", type=int, default=None)
    ap.add_argument("--front", type=int, default=None)
    a = ap.parse_args()
    jar = a.jar or next((j for j in DEFAULT_JARS if os.path.exists(j)), None)
    if not jar:
        print("warning: no Minecraft client jar found, using grey", file=sys.stderr)
    pal = Palette(jar)
    files = [f for s in a.scenes for f in glob.glob(s)]
    for f in files:
        print(render(f, a.out, pal, a.scale, a.angle, a.below, a.front))
    if pal.unknown:
        print("no texture for:", ", ".join(sorted(pal.unknown)[:30]), file=sys.stderr)


if __name__ == "__main__":
    main()
