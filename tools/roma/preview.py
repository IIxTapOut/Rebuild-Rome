"""Isometric picture of a model, seen from the south-east: a quick look without the game, and the icons of the house in Rome.

    python3 tools/roma/preview.py aeterna_domus:turris out.png [rich]
"""
import re, sys
import numpy as np
from PIL import Image

COLOURS = [("gilded", (230, 185, 60)), ("gold", (240, 200, 60)), ("red_terra", (150, 60, 45)), ("yellow_terra", (190, 140, 50)), ("orange", (170, 90, 45)), ("black", (46, 38, 40)), ("white", (238, 236, 230)),
           ("oxidized", (80, 160, 130)), ("copper", (190, 110, 80)), ("iron", (120, 120, 124)), ("granite", (155, 105, 88)), ("andesite", (135, 138, 138)), ("diorite", (195, 195, 198)), ("sandstone", (222, 210, 165)),
           ("stone_brick", (125, 125, 125)), ("quartz", (236, 233, 226)), ("marble", (236, 233, 226)), ("nether_brick", (90, 30, 30)), ("brick", (150, 95, 80)), ("grass", (100, 150, 60)), ("spruce_leaves", (45, 80, 50)),
           ("azalea", (120, 150, 80)), ("leaves", (60, 110, 45)), ("water", (60, 100, 210)), ("sand", (220, 205, 160)), ("log", (100, 75, 45)), ("dark_oak", (74, 50, 28)), ("spruce", (110, 80, 48)), ("oak", (160, 130, 80)),
           ("terracotta", (165, 88, 62)), ("glass", (170, 205, 225)), ("statue", (225, 225, 220)), ("purple", (110, 60, 130)), ("green", (80, 110, 60)), ("blue", (60, 70, 150)), ("red", (170, 40, 45)), ("lantern", (250, 200, 90)),
           ("campfire", (250, 150, 50)), ("candle", (250, 225, 150)), ("bookshelf", (140, 100, 60)), ("prismarine", (90, 150, 140)), ("urn", (190, 120, 80)), ("jar", (200, 180, 150)), ("pot", (160, 90, 65)), ("tulip", (200, 60, 50)),
           ("chest", (150, 105, 50)), ("barrel", (120, 85, 50)), ("wall", (190, 188, 184)), ("furnace", (110, 110, 110)), ("smoker", (100, 90, 80))]


def colour(s):
    mats = re.findall(r"=([a-z_]+:[a-z_]+)", s) if "{" in s else []
    if "shingle" in s and mats:
        s = next((x for x in mats if "spruce" not in x), mats[0])
    elif mats:
        s = mats[0]
    s = s.split("[")[0]
    return next((c for k, c in COLOURS if k in s), (190, 170, 140))


def render(m, scale=5, skip=None, cut=None):
    """RGBA array; `cut(x, y, z)` leaves cells out."""
    grid, palette, known = np.zeros((m.sx, m.sy, m.sz), dtype=np.int32), [(0, 0, 0)], {}
    for (x, y, z), s in m.blocks.items():
        if s == skip or "light[" in s or cut and cut(x, y, z):
            continue
        if s not in known:
            palette.append(colour(s)); known[s] = len(palette) - 1
        grid[x, y, z] = known[s]
    sx, sy, sz = grid.shape
    S, h = scale, max(2, int(scale * 1.1))
    im = np.zeros((int((sx + sz) * S * 0.5 + sy * h) + 4 * S, (sx + sz) * S + 4, 4), dtype=np.uint8)
    ox, oy = sz * S + 2, sy * h + S
    full = grid > 0
    top, east, south = full.copy(), full.copy(), full.copy()
    top[:, :-1] &= ~full[:, 1:]; east[:-1] &= ~full[1:]; south[:, :, :-1] &= ~full[:, :, 1:]
    pts = np.argwhere(top | east | south)
    pts = pts[np.lexsort((pts[:, 1], pts[:, 0] + pts[:, 2]))]
    tm = np.array([(dy, dx) for dy in range(-S, S + 1) for dx in range(-S, S) if abs(dx + 0.5) / S + abs(dy) / (S * 0.5) <= 1])
    lm = np.array([(round((dx + S) * 0.5) + k, dx) for dx in range(-S, 0) for k in range(h)])
    rm = np.array([(round((S - dx) * 0.5) + k, dx) for dx in range(0, S) for k in range(h)])
    colours = np.array(palette)
    for x, y, z in pts:
        c, px, py, n = colours[grid[x, y, z]], ox + (x - z) * S, oy + int((x + z) * S * 0.5) - y * h, ((x * 7 + y * 13 + z * 5) % 5 - 2) * 2
        for on, q, k in ((south[x, y, z], lm, 0.82), (east[x, y, z], rm, 0.62), (top[x, y, z], tm, 1.0)):
            if on:
                im[py + q[:, 0], px + q[:, 1], :3] = np.clip(c * k + n, 0, 255)
                im[py + q[:, 0], px + q[:, 1], 3] = 255
    return im


def icon(m, path, w, h, skip=None):
    im = Image.fromarray(render(m, 6, skip))
    im = im.crop(im.getbbox())
    k = min(w / im.size[0], h / im.size[1])
    im = im.resize((max(1, round(im.size[0] * k)), max(1, round(im.size[1] * k))), Image.LANCZOS)
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    out.paste(im, ((w - im.size[0]) // 2, h - im.size[1]))
    out.save(path)


if __name__ == "__main__":
    import importlib
    mod, fn = sys.argv[1].split(":")
    r = getattr(importlib.import_module(mod), fn)(*([True] if "rich" in sys.argv else [False] if mod == "aeterna_domus" else []))
    Image.fromarray(render(r[0] if isinstance(r, tuple) else r, 6)).save(sys.argv[2])
