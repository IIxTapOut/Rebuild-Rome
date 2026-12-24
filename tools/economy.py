#!/usr/bin/env python3
"""What the buildings of the Roma pack would cost at the city's market, and what the works, trade and war bring in.

Prints the tables of docs/systeme/balance.md (section "Wirtschaft"). Run from the repository: python3 tools/economy.py
Shaped blocks that the market does not sell are priced like the block they are cut from, roof tiles like terracotta.
"""
import collections, glob, gzip, io, json, os, struct
import nbtlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "src/main/resources/data/rebuildrome/rebuildrome/")
ROMA = os.path.join(ROOT, "src/main/resources/blueprints/rebuildrome/roma/")
SKIP = {"minecraft:air", "structurize:blocksubstitution", "structurize:blocksolidsubstitution", "minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:dirt_path",
        "minecraft:water", "minecraft:podzol", "minecraft:farmland"}

price = {l["item"]: l["price"] / l["count"] for f in glob.glob(DATA + "market/*.json") for l in json.load(open(f))["lots"]}


def cost(block):
    if block in price: return price[block]
    n = block.split(":")[1]
    if "marble" in n: return 4 / 64
    if block.startswith("domum"): return 2.5 / 64
    return (1 if any(k in n for k in ("stone", "andesite", "cobble", "gravel", "sand")) else 4) / 64


def blocks(path):
    root = nbtlib.File.parse(io.BytesIO(gzip.open(path).read()))
    pal, n = [str(p["Name"]) for p in root["palette"]], collections.Counter()
    for v in root["blocks"]:
        v = int(v) & 0xFFFFFFFF
        n[v >> 16] += 1; n[v & 0xFFFF] += 1
    size = int(root["size_x"]) * int(root["size_y"]) * int(root["size_z"])
    if size % 2: n[int(root["blocks"][-1]) & 0xFFFF] -= 1
    return collections.Counter({pal[i]: c for i, c in n.items() if pal[i] not in SKIP and c > 0})


def main():
    print("| Bau | Blöcke | Denare am Markt |\n|---|---|---|")
    rows = []
    for p in glob.glob(ROMA + "**/*.blueprint", recursive=True):
        c = blocks(p); rows.append((sum(n * cost(b) for b, n in c.items()), sum(c.values()), os.path.relpath(p, ROMA)[:-10]))
    for d, n, name in sorted(rows, reverse=True): print(f"| {name} | {n:,} | {round(d)} |".replace(",", "."))
    print("\n| Betrieb | Wert je Tag (Vicus) |\n|---|---|")
    total = 0
    for f in sorted(glob.glob(DATA + "industries/*.json"), key=lambda f: json.load(open(f))["order"]):
        v = sum(n * price.get(i, 0) for i, n in json.load(open(f))["products"].items()); total += v
        print(f"| {os.path.basename(f)[:-5]} | {round(v)} |")
    print(f"| alle sechs | {round(total)} |")


if __name__ == "__main__": main()
