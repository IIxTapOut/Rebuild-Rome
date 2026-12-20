#!/usr/bin/env python3
"""Renders rr_exports/worldgen_preview.map (height + biome samples) as a shaded top-down map.
Usage: python3 tools/render_worldgen.py run/rr_exports/worldgen_preview.map out.png "Titel"
"""
import sys, math
from PIL import Image, ImageDraw, ImageFont

def color(biome, h):
    b = biome.split(":")[1] if ":" in biome else biome
    if h < 62 or "ocean" in b: return (40, 90, 160) if h < 45 else (70, 130, 190)
    if "river" in b: return (80, 140, 200)
    if "beach" in b or "shore" in b: return (225, 210, 150)
    if "snow" in b or "frozen" in b or "ice" in b or "peak" in b or "slope" in b: return (235, 240, 245)
    if "desert" in b or "dune" in b or "badlands" in b: return (215, 180, 110)
    if any(k in b for k in ("cypress", "xeric", "chaparral", "shrub", "dryland", "olive", "white_cliffs")): return (170, 170, 90)
    if "savanna" in b or "arid" in b: return (175, 165, 85)
    if "taiga" in b or "fir" in b or "redwood" in b or "boreal" in b: return (60, 100, 70)
    if "forest" in b or "wood" in b or "jungle" in b or "grove" in b or "thicket" in b: return (55, 120, 55)
    if "swamp" in b or "marsh" in b or "wetland" in b: return (80, 110, 80)
    if "mountain" in b or "highland" in b or "windswept" in b or "stony" in b or "hill" in b: return (130, 130, 120)
    return (110, 165, 80)

def main(path, out, title):
    rows = open(path).read().split("\n")
    n, step = map(int, rows[0].split())
    H = [[0]*n for _ in range(n)]; B = [[""]*n for _ in range(n)]
    for z in range(n):
        for x, cell in enumerate(rows[1 + z].split()):
            h, b = cell.split(",", 1); H[z][x] = int(h); B[z][x] = b
    scale = 4
    img = Image.new("RGB", (n * scale, n * scale + 60), (255, 255, 255))
    px = img.load()
    for z in range(n):
        for x in range(n):
            c = color(B[z][x], H[z][x])
            dz = H[z][x] - H[max(0, z - 1)][max(0, x - 1)]
            shade = max(0.6, min(1.35, 1 + dz * 0.04))
            if H[z][x] >= 62:
                shade *= 0.85 + min(0.35, (H[z][x] - 62) / 400)
            c = tuple(max(0, min(255, int(v * shade))) for v in c)
            for a in range(scale):
                for bb in range(scale):
                    px[x * scale + a, z * scale + bb + 60] = c
    d = ImageDraw.Draw(img)
    try: f = ImageFont.load_default(size=18)
    except TypeError: f = ImageFont.load_default()
    land = [H[z][x] for z in range(n) for x in range(n) if H[z][x] >= 62]
    flat = sum(1 for z in range(1, n) for x in range(1, n) if H[z][x] >= 62 and abs(H[z][x] - H[z-1][x]) <= 2 and abs(H[z][x] - H[z][x-1]) <= 2)
    d.text((8, 6), title, fill=(0, 0, 0), font=f)
    d.text((8, 32), f"{n*step} x {n*step} Bloecke | Land {len(land)*100//(n*n)}% | flach {flat*100//max(1,len(land))}% des Landes | max. Hoehe {max(land) if land else 0}", fill=(0, 0, 0), font=f)
    img.save(out); print(out)

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else "")
