#!/usr/bin/env python3
"""
Isometric renderer for GameTest scene exports (run/rr_exports/*.scene → PNG).

Lets us (and Finn) judge terrain blending and buildings without launching the game.
Block colours are averaged from the vanilla textures inside the Minecraft client jar.

Usage:
    python3 tools/render_scene.py run/rr_exports/*.scene --out renders/ [--jar path/to/client.jar] [--scale 14]
    python3 tools/render_scene.py scene.scene --angle 1   # rotate camera by 90° steps (0-3)
    python3 tools/render_scene.py path/to/house5.blueprint  # preview a style-pack blueprint directly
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
SKIP = ("short_grass", "tall_grass", "fern", "dead_bush", "torch", "flower", "dandelion", "poppy",
        "tulip", "azure_bluet", "oxeye_daisy", "cornflower", "allium", "lily_of_the_valley", "sapling", "button",
        "barrier", "structure_void", "light")
STRIP_SUFFIXES = ("_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_trapdoor",
                  "_door", "_pane", "_carpet", "_vertical_slab")
WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped")


ALIASES = {"chest": "oak_planks", "trapped_chest": "oak_planks", "barrel": "barrel_side", "campfire": "campfire_log",
           "smooth_quartz": "quartz_block_bottom", "quartz": "quartz_block", "wall_sign": "oak_planks",
           "crafting_table": "crafting_table_top", "furnace": "furnace_front", "bookshelf": "bookshelf"}
MOD_JAR_GLOBS = [os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.ldtteam/*/*/*/*.jar")]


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

    def _avg(self, tex, ns="minecraft"):
        hit = self.index.get((ns, tex)) or self.index.get(("minecraft", tex))
        if not hit:
            return None
        try:
            data = hit[0].read(hit[1])
            img = Image.open(io.BytesIO(data)).convert("RGBA").crop((0, 0, 16, 16))
        except Exception:
            return None
        px = [p for p in img.getdata() if p[3] > 30]
        if not px:
            return None
        n = len(px)
        return tuple(sum(p[i] for p in px) // n for i in range(3))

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
        key = (block_id, face)
        if key in self.cache:
            return self.cache[key]
        full = block_id.split("|")[0]
        ns = full.split(":")[0] if ":" in full else "minecraft"
        name = full.split(":")[-1].replace("block/", "")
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
                n = names[flat[(y * sz + z) * sx + x]]
                if n.startswith("structurize:") or "blockhut" in n:
                    n = "minecraft:air"
                if n.startswith("domum_ornamentum:") and (x, y, z) in tex_at:
                    n = tex_at[(x, y, z)] + "|" + n.split(":")[1]
                if n not in index:
                    index[n] = len(palette)
                    palette.append(n)
                layer.append(index[n])
        layers.append(layer)
    return sx, sy, sz, palette, layers


def load_scene(path):
    if path.endswith(".blueprint"):
        return load_blueprint(path)
    with open(path) as f:
        sx, sy, sz = map(int, f.readline().split())
        palette = f.readline().split()
        layers = [list(map(int, f.readline().split())) for _ in range(sy)]
    return sx, sy, sz, palette, layers


def render(path, out_dir, pal, scale, angle):
    sx, sy, sz, palette, layers = load_scene(path)
    solid = [i != 0 and not any(s in palette[i].split("|")[0] for s in SKIP) for i in range(len(palette))]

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

    blocks = []
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                idx = get(x, y, z)
                if not solid[idx]:
                    continue
                rx, rz = rot(x, z)
                blocks.append((rx + rz, y, rx, rz, x, z, idx))
    blocks.sort()

    def shade(c, f):
        return tuple(max(0, min(255, int(v * f))) for v in c)

    for _, y, rx, rz, x, z, idx in blocks:
        bid = palette[idx]
        top = pal.color(bid, "top")
        side = pal.color(bid, "side")
        px = ox + (rx - rz) * w2
        py = oy + (rx + rz) * h4 - y * h2
        t = [(px, py), (px + w2, py + h4), (px, py + h2), (px - w2, py + h4)]
        left = [(px - w2, py + h4), (px, py + h2), (px, py + h2 + h2), (px - w2, py + h4 + h2)]
        right = [(px, py + h2), (px + w2, py + h4), (px + w2, py + h4 + h2), (px, py + h2 + h2)]
        d.polygon(left, fill=shade(side, 0.78))
        d.polygon(right, fill=shade(side, 0.62))
        d.polygon(t, fill=top)

    name = os.path.splitext(os.path.basename(path))[0]
    try:
        font = ImageFont.load_default(size=16)
    except TypeError:
        font = ImageFont.load_default()
    d.text((10, 8), name.replace("_", " "), fill=(30, 30, 30), font=font)
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, f"{name}{'_a' + str(angle) if angle else ''}.png")
    img.save(out)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("scenes", nargs="+")
    ap.add_argument("--out", default="renders")
    ap.add_argument("--jar", default=None)
    ap.add_argument("--scale", type=int, default=14)
    ap.add_argument("--angle", type=int, default=0)
    a = ap.parse_args()
    jar = a.jar or next((j for j in DEFAULT_JARS if os.path.exists(j)), None)
    if not jar:
        print("warning: no Minecraft client jar found, using grey", file=sys.stderr)
    pal = Palette(jar)
    files = [f for s in a.scenes for f in glob.glob(s)]
    for f in files:
        print(render(f, a.out, pal, a.scale, a.angle))
    if pal.unknown:
        print("no texture for:", ", ".join(sorted(pal.unknown)[:30]), file=sys.stderr)


if __name__ == "__main__":
    main()
