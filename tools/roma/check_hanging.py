"""Finds what hangs in the air: torches, sconces, banners, ladders, signs, levers and lanterns whose wall, ceiling or floor is missing.

    python3 tools/roma/check_hanging.py [folder or name part ...]      (default: all of our own blueprints)
"""
import glob
import os
import sys
from collections import Counter

sys.path.insert(0, os.path.dirname(__file__))
from check_holes import BASE, read

BEHIND = {"north": (0, 1), "south": (0, -1), "west": (1, 0), "east": (-1, 0)}
AIRY = ("air", "torch", "banner", "carpet", "button", "lever", "vine", "short_grass", "fern", "flower", "candle", "lantern", "sconce", "ladder", "sign", "water", "rope", "chain", "tripwire",
        "pane", "iron_bars", "sapling", "rail", "pressure_plate", "tulip", "poppy", "dandelion", "bluet", "allium", "daisy", "orchid", "statue", "pot", "fire", "bush", "string", "globe", "cage",
        "armor_stand", "urn", "jar", "sack")
KEEP = ("_block", "_planks", "_log", "_bricks", "_wood", "leaves")


def airy(state):
    n = state.split("[")[0].split(":")[1]
    if n.startswith("potted"):
        return True
    return any(a in n for a in AIRY) and not n.endswith(KEEP) and n != "decorated_pot"


def states(path):
    d = read(path)
    sx, sy, sz = d["size_x"], d["size_y"], d["size_z"]
    pal = [e["Name"] + "[" + ",".join(f"{k}={v}" for k, v in sorted(e.get("Properties", {}).items())) + "]" for e in d["palette"]]
    words = d["blocks"]

    def at(x, y, z):
        if not (0 <= x < sx and 0 <= y < sy and 0 <= z < sz):
            return None
        i = (y * sz + z) * sx + x
        w = words[i // 2] & 0xFFFFFFFF
        return pal[(w >> 16) if i % 2 == 0 else (w & 0xFFFF)]
    return sx, sy, sz, at, pal


def prop(state, key):
    for p in state[state.index("[") + 1:-1].split(","):
        if p.startswith(key + "="):
            return p[len(key) + 1:]
    return None


def gap(state, facing):
    """Does a wall block leave a gap where something is fixed to the face looking to {@code facing}?"""
    if state is None:
        return False                                                    # somebody else's wall
    n = state.split("[")[0].split(":")[1]
    if airy(state):
        return True
    if n.endswith("_stairs"):                                            # the high side and the lower half are whole enough
        return False
    if "trapdoor" in n or n.endswith(("_fence", "_fence_gate", "_door", "end_rod", "lightning_rod")):
        return True
    return False


def hanging(path):
    sx, sy, sz, at, pal = states(path)
    want = {}
    for k, s in enumerate(pal):
        n = s.split("[")[0].split(":")[1]
        f = prop(s, "facing")
        if ("wall_torch" in n or "wall_banner" in n or "sconce_wall" in n or n == "ladder" or "wall_sign" in n or n.endswith("wall_hanging_sign") or n == "tripwire_hook") and f in BEHIND:
            want[s] = ("wall", f)
        elif (n.endswith("_button") or n == "lever") and prop(s, "face") == "wall":
            want[s] = ("wall", f)
        elif n in ("lantern", "soul_lantern"):
            want[s] = ("above" if prop(s, "hanging") == "true" else "below", None)
        elif n in ("torch", "soul_torch", "redstone_torch") or n.endswith(("_carpet", "_banner")) or n.endswith("candle") or n == "sconce" or n.endswith("flower_pot") or n.startswith("potted_"):
            want[s] = ("below", None)
    out = []
    if not want:
        return out
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                s = at(x, y, z)
                if s not in want:
                    continue
                how, f = want[s]
                if how == "wall":
                    dx, dz = BEHIND[f]
                    b = at(x + dx, y, z + dz)
                    if gap(b, f):
                        out.append((x, y, z, s, b))
                else:
                    b = at(x, y + (1 if how == "above" else -1), z)
                    n = b.split("[")[0].split(":")[1] if b else ""
                    if b is None:
                        continue
                    if how == "above" and (n.endswith("air") or airy(b) and "chain" not in n and "rope" not in n and "iron_bars" not in n):
                        out.append((x, y, z, s, b))
                    if how == "below" and (n.endswith("air") or "torch" in n or "banner" in n):
                        out.append((x, y, z, s, b))
    return out


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("-")]
    total = 0
    for p in sorted(glob.glob(os.path.join(BASE, "**", "*.blueprint"), recursive=True)):
        r = os.path.relpath(p, BASE)
        if args and not any(a in r for a in args):
            continue
        h = hanging(p)
        if h:
            total += len(h)
            print(f"{r}: {len(h)}")
            for (x, y, z, s, b) in h[: (999 if "-v" in sys.argv else 6)]:
                print(f"    {x},{y},{z}  {s.replace('minecraft:', '')}  an  {b.replace('minecraft:', '').split('[')[0]}")
    print("hanging in the air:", total)
