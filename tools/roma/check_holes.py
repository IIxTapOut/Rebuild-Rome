"""Finds holes in the shells of closed buildings: starting from the furniture of a room the air is followed; if it gets out
under the open sky without passing a door or window, wall or roof have a gap.

    python3 tools/roma/check_holes.py [folder or name part ...]      (default: all blueprints of the peoples and Roma)

Open halls, porches and yards leak on purpose – they have no beds; only rooms with a bed are checked. A hole right above
a hearth is a smoke hole and allowed.
"""
import glob, gzip, io, os, struct, sys
from collections import deque

BASE = os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome")
LONG = 24 if "-v" in sys.argv else 1
OPEN = ("carpet", "torch", "lantern", "fence", "banner", "button", "pressure_plate", "chain", "candle", "sconce", "rope",
        "bed", "chest", "loom", "barrel", "campfire", "pot", "sack", "urn", "shelf", "flower", "fern", "ladder", "jar", "head", "skull",
        "cauldron", "anvil", "stand", "grass", "bush", "vine", "leaves", "lever", "tripwire", "rail", "sign", "fodder", "globe", "cage", "statue")
CLOSED = ("door", "pane", "glass", "grass_block", "bookshelf", "paper", "panel")


def read(path):
    b = io.BytesIO(gzip.open(path).read())

    def s():
        return b.read(struct.unpack(">H", b.read(2))[0]).decode()

    def p(t):
        if t in (1, 2, 3, 4, 5, 6):
            n, f = {1: (1, ">b"), 2: (2, ">h"), 3: (4, ">i"), 4: (8, ">q"), 5: (4, ">f"), 6: (8, ">d")}[t]
            return struct.unpack(f, b.read(n))[0]
        if t == 7:
            return b.read(p(3))
        if t == 8:
            return s()
        if t == 9:
            tt = b.read(1)[0]
            return [p(tt) for _ in range(p(3))]
        if t == 10:
            out = {}
            while (tt := b.read(1)[0]):
                k = s()
                out[k] = p(tt)
            return out
        n = p(3)
        return list(struct.unpack(f">{n}{'i' if t == 11 else 'q'}", b.read(n * (4 if t == 11 else 8))))
    t = b.read(1)[0]
    s()
    return p(t)


def passable(name):
    n = name.split(":")[1]
    if n in ("air", "cave_air", "void_air"):
        return True
    if n.endswith(("_stairs", "_slab", "_planks", "_log", "_wood", "_block")):
        return False
    if any(c in n for c in CLOSED) and "trapdoor" not in n or "trapdoor" in n:
        return False
    return any(o in n for o in OPEN) or n == "blocksubstitution"


def holes(path):
    d = read(path)
    sx, sy, sz = d["size_x"], d["size_y"], d["size_z"]
    names = [e["Name"] for e in d["palette"]]
    words = d["blocks"]

    def at(x, y, z):
        i = (y * sz + z) * sx + x
        w = words[i // 2] & 0xFFFFFFFF
        return names[(w >> 16) if i % 2 == 0 else (w & 0xFFFF)]
    air = [[[passable(at(x, y, z)) for z in range(sz)] for y in range(sy)] for x in range(sx)]
    top = [[max((y for y in range(sy) if not air[x][y][z]), default=-1) for z in range(sz)] for x in range(sx)]
    beds = [(x, y, z) for x in range(sx) for y in range(1, sy) for z in range(sz) if at(x, y, z).endswith("_bed")]
    seen, out, came = set(), {}, {}
    for b in beds:
        if b in seen:
            continue
        q = deque([b])
        seen.add(b)
        while q:
            x, y, z = q.popleft()
            for a, c, e in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                n = (x + a, y + c, z + e)
                if not (0 <= n[0] < sx and 0 <= n[1] < sy and 0 <= n[2] < sz):
                    out[(x, y, z)] = way(came, (x, y, z), at)
                    continue
                if n in seen or not air[n[0]][n[1]][n[2]]:
                    continue
                seen.add(n)
                came[n] = (x, y, z)
                if n[1] > top[n[0]][n[2]]:                             # open sky above
                    if any("campfire" in at(n[0], h, n[2]) for h in range(sy)):
                        continue                                       # smoke hole over the hearth
                    out[(x, y, z)] = way(came, n, at)
                    continue
                q.append(n)
    return beds, out


def way(came, c, at):
    """The last cells of the way out, with what stands in them."""
    p = []
    while c is not None and len(p) < LONG:
        p.append(f"{c[0]},{c[1]},{c[2]}:{at(*c).split(':')[1][:12]}")
        c = came.get(c)
    return " < ".join(p)


def main():
    show = "-v" in sys.argv
    want = [a for a in sys.argv[1:] if a != "-v"]
    bad = 0
    for f in sorted(glob.glob(BASE + "/**/*.blueprint", recursive=True)):
        rel = os.path.relpath(f, BASE)[:-10]
        if want and not any(w in rel for w in want) or rel.startswith(("dev", "camp", "castra", "bandits")):
            continue
        beds, h = holes(f)
        if not beds:
            continue
        if h:
            bad += 1
            print(f"{rel:28s} {len(h):4d} holes, e.g. " + ", ".join(f"{k}" for k in sorted(h, key=lambda k: (-k[1], k))[:6]))
            if show:
                for k in sorted(h, key=lambda k: (-k[1], k))[:4]:
                    print("      ", h[k])
    print("buildings with holes:", bad)
    return bad


if __name__ == "__main__":
    sys.exit(1 if main() else 0)
