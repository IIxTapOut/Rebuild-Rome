"""Nothing hangs in the air: before a model is written, every torch, sconce, banner, ladder and lantern gets the wall, ceiling or floor it needs –
it is turned to a wall beside it, hung on a chain, put on the ground, or left out. {@code check_hanging.py} looks at the finished files."""
from check_hanging import BEHIND, airy, gap

CHAIN = "minecraft:chain[axis=y,waterlogged=false]"
POST = "minecraft:stripped_spruce_log[axis=y]"
FACES = ("north", "south", "west", "east")


def _plain(st):
    s = st.split("{")[0]
    return s if "[" in s else s + "[]"


def _name(st):
    return st.split("[")[0].split("{")[0].split(":")[1]


def _facing(st):
    for f in FACES:
        if "facing=" + f in st:
            return f
    return None


def _wall(n):
    return "wall_torch" in n or "wall_banner" in n or "sconce_wall" in n or n == "ladder" or "wall_sign" in n


def steady(m):
    """Changes the model in place; returns how many things were put right."""
    b, n = m.blocks, 0
    size = lambda x, y, z: 0 <= x < m.sx and 0 <= y < m.sy and 0 <= z < m.sz
    kept = getattr(m, "kept", ())

    def at(x, y, z):
        if not size(x, y, z) or (x, y, z) in kept:
            return None                                                   # somebody else's ground or wall
        return _plain(b.get((x, y, z), "minecraft:air"))

    def loose(st, f):
        if st is None:
            return False
        k = _name(st)
        return gap(st, f) or "pane" in k or k == "iron_bars"

    def firm(st):
        k = _name(st) if st else "air"
        return not airy(st or "minecraft:air[]") and not k.endswith(("stairs", "slab", "fence", "wall", "dirt", "grass_block", "path", "cage")) and "door" not in k
    for (x, y, z), st in sorted(b.items(), key=lambda e: (e[0][1], e[0][0], e[0][2])):
        if (x, y, z) not in b or st is None:
            continue
        k = _name(st)
        if _wall(k):
            f = _facing(st)
            if f is None:
                continue
            dx, dz = BEHIND[f]
            back = at(x + dx, y, z + dz)
            if not loose(back, f):
                continue
            if "banner" in k and _name(back).endswith("fence"):
                continue                                                  # a flag on its pole
            # a wall on another side, as long as the thing does not hang in front of its own light
            other = [g for g in FACES if g != f and size(x + BEHIND[g][0], y, z + BEHIND[g][1]) and not loose(at(x + BEHIND[g][0], y, z + BEHIND[g][1]), g)]
            if k == "ladder":
                window = "pane" in _name(back) or _name(back) in ("iron_bars", "marble_stairs", "cypress_stairs")
                src = next((s for s in (-1, 1, -2, 2, -3, 3) if firm(at(x + dx, y + s, z + dz))), None)
                if window and src:
                    b[(x + dx, y, z + dz)] = b[(x + dx, y + src, z + dz)]      # a window behind a ladder is walled up
                elif other:
                    b[(x, y, z)] = st.replace("facing=" + f, "facing=" + other[0])
                else:                                                         # a free ladder leans on a post
                    b[(x + dx, y, z + dz)] = POST
                n += 1
                continue
            if other:
                b[(x, y, z)] = st.replace("facing=" + f, "facing=" + other[0])
            else:
                del b[(x, y, z)]
            n += 1
        elif k in ("lantern", "soul_lantern"):
            if "hanging=true" in st:
                up = at(x, y + 1, z)
                if up is None or not (_name(up).endswith("air") or airy(up) and not any(q in _name(up) for q in ("chain", "rope", "iron_bars"))):
                    continue
                roof = next((s for s in range(2, 9) if size(x, y + s, z) and not _name(at(x, y + s, z)).endswith("air")), None) if _name(up).endswith("air") else None
                if roof and not airy(at(x, y + roof, z)):
                    for s in range(1, roof):
                        b[(x, y + s, z)] = CHAIN
                elif at(x, y - 1, z) is not None and not airy(at(x, y - 1, z)):
                    b[(x, y, z)] = st.replace("hanging=true", "hanging=false")
                else:
                    del b[(x, y, z)]
                n += 1
            else:
                dn = at(x, y - 1, z)
                if dn is not None and _name(dn).endswith("air"):
                    del b[(x, y, z)]
                    n += 1
        elif k.endswith("_banner"):                                           # a standard on a post of its own
            for s in range(1, 5):
                dn = at(x, y - s, z)
                if dn is None or not _name(dn).endswith("air"):
                    break
                b[(x, y - s, z)] = "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
                n += 1
    return n


class Finished:
    """A written blueprint, read far enough to be put right in place."""

    def __init__(self, path):
        import nbtlib
        self.path, self.file = path, nbtlib.load(path)
        r = self.file
        self.sx, self.sy, self.sz = int(r["size_x"]), int(r["size_y"]), int(r["size_z"])
        self.pal = [str(p["Name"]) + "[" + ",".join(f"{k}={v}" for k, v in p.get("Properties", {}).items()) + "]" for p in r["palette"]]
        w = [int(v) & 0xFFFFFFFF for v in r["blocks"]]
        self.blocks, self.kept = {}, set()
        for i in range(self.sx * self.sy * self.sz):
            v = (w[i // 2] >> 16) if i % 2 == 0 else (w[i // 2] & 0xFFFF)
            at = (i % self.sx, i // (self.sx * self.sz), i // self.sx % self.sz)
            if self.pal[v].startswith("structurize:"):
                self.kept.add(at)
            elif self.pal[v] != "minecraft:air[]":
                self.blocks[at] = self.pal[v]
        self.before = dict(self.blocks)
        self.retextured = {(int(t["x"]), int(t["y"]), int(t["z"])) for t in r["tile_entities"]}

    def write(self):
        import gzip
        import io
        from nbtlib import Compound, IntArray, String
        r = self.file
        words = [int(v) & 0xFFFFFFFF for v in r["blocks"]]
        for at in set(self.before) | set(self.blocks):
            st = self.blocks.get(at, "minecraft:air[]")
            if st == self.before.get(at, "minecraft:air[]"):
                continue
            st = st if "[" in st else st + "[]"
            if st not in self.pal:
                self.pal.append(st)
                n, p = st[:-1].split("[")
                c = Compound({"Name": String(n)})
                if p:
                    c["Properties"] = Compound({k: String(v) for k, v in (q.split("=") for q in p.split(","))})
                r["palette"].append(c)
            i, v = (at[1] * self.sz + at[2]) * self.sx + at[0], self.pal.index(st)
            words[i // 2] = (v << 16) | (words[i // 2] & 0xFFFF) if i % 2 == 0 else (words[i // 2] & 0xFFFF0000) | v
        r["blocks"] = IntArray([w - 2 ** 32 if w >= 2 ** 31 else w for w in words])
        raw = io.BytesIO()
        r.write(raw)
        with open(self.path, "wb") as f:
            f.write(gzip.compress(raw.getvalue(), mtime=0))


if __name__ == "__main__":
    import glob
    import os
    import sys
    from check_holes import BASE
    for p in sorted(glob.glob(os.path.join(BASE, "**", "*.blueprint"), recursive=True)):
        rel = os.path.relpath(p, BASE)
        if rel.startswith("dev/") or sys.argv[1:] and not any(q in rel for q in sys.argv[1:]):
            continue
        m = Finished(p)
        n = steady(m)
        if n:
            m.write()
            print(rel, n)
