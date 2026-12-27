"""Draft of the hand-made world "Mare Nostrum": coast, heights, rivers, climate, cities and roads as arrays, and a picture from above.

    python3 tools/world/mare_nostrum.py <land-10m.json> <out.png>

Coast: Natural Earth 1:10m (public domain), as TopoJSON from the npm package world-atlas. Everything else is set by hand here, in degrees.
The middle of the map (Italy, Greece, the Adriatic) is stretched, the far edges are squeezed, so that there is room for cities where history was dense.
"""
import heapq
import json
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage as nd

PX = 8                                      # blocks per pixel of the draft
W, H = 1536, 1120                           # 12288 x 8960 blocks
LON, LAT = (-10.5, 44.5), (26.5, 54.5)


def warp(lo, hi, centre, width, gain):
    """Degrees -> 0..1, stretched by `gain` round `centre`."""
    t = np.linspace(lo, hi, 4001)
    d = 1 + gain * np.exp(-((t - centre) / width) ** 2)
    c = np.concatenate([[0], np.cumsum((d[1:] + d[:-1]) / 2 * (t[1] - t[0]))])
    return t, c / c[-1]


TX, CX = warp(*LON, 17, 10, 0.9)
TY, CY = warp(*LAT, 40.5, 5.5, 0.55)
px = lambda lon: np.interp(lon, TX, CX) * W
py = lambda lat: (1 - np.interp(lat, TY, CY)) * H
lon_of = np.interp((np.arange(W) + 0.5) / W, CX, TX)
lat_of = np.interp(1 - (np.arange(H) + 0.5) / H, CY, TY)


def noise(seed, scale, octaves=5, gain=0.5):
    out, amp, total = np.zeros((H, W)), 1.0, 0.0
    for o in range(octaves):
        s = scale / 2 ** o
        n = np.random.default_rng(seed + o).normal(size=(int(H / s) + 4, int(W / s) + 4))
        z = nd.zoom(n, s, order=3)[:H, :W]
        out += amp * z / z.std()
        total += amp * amp
        amp *= gain
    return out / total ** 0.5


# (where), how many times larger, moved by
ISLANDS = [((27.95, 36.17), 2.7, (-0.05, -0.75)), ((24.9, 35.2), 1.2, (-0.75, -0.45)), ((33.2, 35.05), 1.25, (0, -0.1)), ((14.0, 37.5), 1.12, (-0.1, -0.25)), ((9.1, 42.15), 1.25, (0, 0.1)), ((9.05, 40.05), 1.12, (0, -0.1)),
           ((2.95, 39.6), 1.7, (0, 0))]


def land_mask(path):
    t = json.load(open(path))
    (sx, sy), (ox, oy) = t['transform']['scale'], t['transform']['translate']
    arcs = [np.cumsum(np.array(a), 0) * (sx, sy) + (ox, oy) for a in t['arcs']]
    k = 2
    im = Image.new('L', (W * k, H * k), 0)
    dr = ImageDraw.Draw(im)
    geo = t['objects']['land']
    for g in geo.get('geometries', [geo]):
        for poly in g['arcs'] if g['type'] == 'MultiPolygon' else [g['arcs']]:
            for n, ring in enumerate(poly):
                pts = np.concatenate([arcs[i] if i >= 0 else arcs[~i][::-1] for i in ring])
                if pts[:, 0].max() < LON[0] - 2 or pts[:, 0].min() > LON[1] + 2 or pts[:, 1].max() < LAT[0] - 2 or pts[:, 1].min() > LAT[1] + 2:
                    continue
                for (lon, lat), grow, (dx, dy) in ISLANDS:                  # islands that carry a city, or deserve one
                    mid = (pts.max(0) + pts.min(0)) / 2
                    if np.hypot(*(mid - (lon, lat))) < 0.3 and np.ptp(pts[:, 0]) < 3.5:
                        pts = mid + (pts - mid) * grow + (dx, dy)
                p = np.clip(pts, (LON[0] - 1, LAT[0] - 1), (LON[1] + 1, LAT[1] + 1))
                xy = np.stack([np.interp(p[:, 0], TX, CX) * W * k, (1 - np.interp(p[:, 1], TY, CY)) * H * k], 1)
                dr.polygon([tuple(q) for q in xy], fill=0 if n else 255)
    return np.asarray(im.resize((W, H), Image.BOX)) > 110


def lines(paths, width=1):
    """Distance in pixels to a set of (lon, lat) lines and the value given at each line."""
    im = Image.new('I', (W, H), 0)
    dr = ImageDraw.Draw(im)
    vals = [0]
    for v, pts in paths:
        vals.append(v)
        dr.line([(float(px(a)), float(py(b))) for a, b in pts], fill=len(vals) - 1, width=width)
    a = np.asarray(im)
    d, (iy, ix) = nd.distance_transform_edt(a == 0, return_indices=True)
    return d, np.array(vals)[a[iy, ix]]


# (height above the plain, width in pixels), course
MOUNTAINS = [
    ((205, 30), [(6.2, 44.1), (6.9, 45.3), (7.6, 46.0), (9.3, 46.5), (11.2, 46.9), (13.0, 47.0), (14.8, 47.2)]),       # Alps
    ((90, 17), [(8.6, 44.4), (10.2, 44.3), (11.8, 43.8), (13.2, 42.7), (13.9, 41.9), (15.2, 40.8), (16.1, 39.6), (16.3, 38.6)]),   # Apennines
    ((130, 20), [(-1.6, 43.0), (0.4, 42.7), (2.4, 42.4)]),                                                    # Pyrenees
    ((105, 24), [(14.6, 45.6), (16.4, 44.3), (18.4, 43.2), (20.0, 42.4), (21.2, 40.8), (21.6, 39.3), (22.3, 37.8)]),   # Dinarides, Pindus
    ((90, 18), [(22.9, 43.3), (24.8, 42.75), (26.9, 42.8)]),                                                 # Haemus
    ((130, 26), [(19.2, 49.2), (21.4, 49.2), (24.0, 48.2), (25.6, 46.6), (25.2, 45.6), (22.8, 45.4)]),         # Carpathians
    ((80, 26), [(2.6, 45.6), (3.8, 44.4)]), ((60, 14), [(7.0, 48.5), (6.9, 47.6)]), ((55, 20), [(13.0, 50.4), (15.8, 50.6)]), ((50, 16), [(8.2, 48.6), (9.0, 47.9)]),
    ((150, 30), [(-5.5, 32.4), (-1.0, 33.6), (3.2, 35.0), (6.5, 35.3), (8.6, 36.2)]),                          # Atlas
    ((110, 26), [(-6.0, 40.4), (-3.4, 41.0)]), ((120, 18), [(-4.6, 36.9), (-2.4, 37.3)]), ((70, 22), [(-7.4, 43.0), (-4.0, 43.1)]),
    ((135, 28), [(29.6, 36.9), (32.5, 36.9), (35.0, 37.6), (38.6, 38.0), (42.5, 38.6)]), ((90, 22), [(31.0, 40.7), (35.5, 40.9), (40.5, 40.6)]),
    ((190, 26), [(39.0, 44.1), (43.0, 43.0), (45.0, 42.5)]), ((85, 9), [(35.7, 33.1), (36.2, 34.6)]), ((70, 9), [(33.9, 28.3), (34.4, 29.4)]),
    ((110, 9), [(14.7, 37.75), (15.1, 37.75)]), ((60, 10), [(13.4, 37.8), (14.6, 37.9)]), ((85, 9), [(9.0, 42.4), (9.2, 41.8)]), ((60, 12), [(9.2, 40.4), (9.4, 39.8)]),
    ((85, 7), [(23.6, 35.3), (25.1, 35.2)]), ((70, 7), [(32.6, 34.95), (33.1, 34.95)]), ((55, 8), [(27.55, 35.2), (27.5, 34.95)]),
]
# width in blocks
RIVERS = [
    ('Nil', 40, [(31.4, 26.0), (30.9, 27.6), (31.2, 29.2), (31.2, 30.1)]), ('', 24, [(31.2, 30.1), (30.4, 31.6)]), ('', 24, [(31.2, 30.1), (31.9, 31.6)]), ('', 16, [(31.2, 30.1), (31.1, 31.7)]),
    ('Tiber', 26, [(12.1, 43.6), (12.4, 42.7), (12.55, 42.0), (12.1, 41.65)]), ('Padus', 28, [(7.3, 44.8), (9.0, 45.1), (11.0, 45.05), (12.7, 44.95)]),
    ('Rhodanus', 28, [(8.2, 46.5), (6.3, 46.3), (4.85, 45.8), (4.7, 44.4), (4.7, 43.2)]), ('Rhenus', 32, [(9.4, 46.9), (8.6, 47.6), (7.7, 48.0), (8.3, 49.6), (6.9, 51.0), (5.0, 52.0), (3.8, 52.0)]),
    ('Danuvius', 36, [(8.6, 48.0), (11.5, 48.8), (14.5, 48.3), (17.0, 48.0), (19.0, 47.6), (19.0, 45.9), (21.0, 44.9), (23.0, 43.9), (26.0, 44.0), (28.0, 45.2), (30.0, 45.1)]),
    ('Rhodos', 0, []), ('Albis', 26, [(14.6, 49.6), (14.2, 50.6), (12.4, 51.9), (10.0, 53.4), (8.4, 54.2)]), ('Borysthenes', 34, [(31.5, 54.6), (30.6, 50.5), (33.6, 49.0), (35.1, 48.2), (33.5, 46.9), (31.6, 46.4)]),
    ('Tyras', 22, [(24.5, 49.3), (27.0, 48.4), (30.3, 46.2)]), ('Tanais', 30, [(39.0, 53.0), (40.5, 49.5), (42.5, 48.6), (40.0, 47.4), (38.8, 47.0)]), ('Iberus', 24, [(-3.8, 42.8), (-0.9, 41.6), (1.0, 40.6)]),
    ('Baetis', 22, [(-3.2, 38.0), (-5.6, 37.5), (-6.6, 36.7)]), ('Liger', 26, [(4.0, 45.2), (3.1, 47.0), (0.6, 47.4), (-2.6, 47.2)]), ('Sequana', 24, [(4.6, 47.7), (2.4, 48.8), (0.0, 49.7)]),
    ('Garumna', 24, [(0.8, 42.9), (1.0, 44.0), (-0.9, 45.2), (-1.6, 45.7)]), ('Savus', 20, [(14.6, 46.3), (17.0, 45.2), (20.4, 44.85)]), ('Hebrus', 20, [(23.8, 42.1), (26.4, 41.7), (26.0, 40.5)]),
    ('Drilon', 16, [(20.6, 41.4), (20.2, 42.1), (19.3, 41.8)]), ('Bagradas', 18, [(8.3, 36.2), (9.4, 36.7), (10.4, 37.2)]), ('Orontes', 14, [(36.4, 34.2), (36.4, 36.0), (35.8, 36.1)]),
    ('Euphrates', 28, [(39.5, 39.0), (38.4, 37.2), (40.5, 35.0), (44.6, 32.8)]),
]
LAKES = [(6.55, 46.45, 9, 5), (9.4, 47.6, 9, 5), (10.7, 45.6, 5, 10), (18.9, 46.8, 13, 5), (12.1, 42.6, 4, 4), (20.75, 41.05, 4, 6), (35.5, 31.5, 3, 10), (12.25, 42.15, 3, 3)]
# name, culture, lon, lat
CITIES = [('Roma', 'roman', 12.62, 41.95), ('Karthago', 'carthaginian', 10.25, 36.8), ('Memphis', 'egyptian', 31.05, 29.75), ('Rhodos', 'greek', 27.95, 35.5), ('Bibracte', 'gallic', 3.9, 47.0),
          ('Marobudum', 'germanic', 14.0, 50.1), ('Skodra', 'illyrian', 19.6, 42.15), ('Sarmizegetusa', 'thracian', 23.9, 45.1), ('Gelonos', 'scythian', 34.6, 49.4)]
COLORS = dict(roman=(196, 44, 40), carthaginian=(150, 80, 190), egyptian=(226, 176, 40), greek=(50, 120, 220), gallic=(60, 160, 80), germanic=(120, 128, 140), illyrian=(30, 160, 160), thracian=(170, 70, 40), scythian=(216, 130, 50))


def build(path):
    n1, n2, n3 = noise(1, 60), noise(20, 24), noise(40, 150, 4)
    raw = land_mask(path)
    signed = nd.distance_transform_edt(raw) - nd.distance_transform_edt(~raw)
    signed += 1.3 * n2 * np.clip(np.abs(signed) / 3, 0.2, 1)                 # a livelier coast; narrow straits stay open
    big, k = nd.label(signed > 0)
    size = nd.sum(signed > 0, big, np.arange(k + 1))
    land = (signed > 0) & (size[big] >= 14)                                 # rocks of a few blocks are left out
    coast = nd.distance_transform_edt(land)
    d, tag = np.full((H, W), 1e9), np.zeros((H, W))
    m = np.zeros((H, W))
    for (height, wide), course in MOUNTAINS:
        dist, _ = lines([(1, course)])
        dist = dist * (1 + 0.22 * n1)
        m = np.maximum(m, height * np.exp(-(dist / wide) ** 2) * (1 + 0.25 * n2 + 0.12 * n1))
    hills = 5 + 5 * np.clip(n1 + 0.5 * n2, -1, 3) + 4 * np.clip(n3, 0, 3)
    h = (np.clip(coast / 5, 0, 1) * hills + m * np.clip(coast / 7, 0, 1)) * land + 1
    river = np.zeros((H, W), bool)
    for name, wide, course in RIVERS:
        if not course:
            continue
        pts = np.array([(float(px(a)), float(py(b))) for a, b in course])
        fine = np.concatenate([np.linspace(pts[i], pts[i + 1], 40, endpoint=False) for i in range(len(pts) - 1)] + [pts[-1:]])
        fine = nd.gaussian_filter1d(fine, 14, axis=0, mode='nearest')
        rng = np.random.default_rng(len(name) + int(wide * 7 + pts[0, 0]))
        side = nd.gaussian_filter1d(rng.normal(size=len(fine)), 7) * 9
        t = np.gradient(fine, axis=0)
        t /= np.maximum(1e-6, np.hypot(t[:, 0], t[:, 1]))[:, None]
        fade = np.minimum(1, np.minimum(np.arange(len(fine)), np.arange(len(fine))[::-1]) / 20)[:, None]
        fine = fine + np.stack([-t[:, 1], t[:, 0]], 1) * side[:, None] * fade
        im = Image.new('L', (W, H), 0)
        ImageDraw.Draw(im).line([tuple(q) for q in fine], fill=255, width=max(2, round(wide / PX)), joint='curve')
        r = np.asarray(im) > 0
        dist = nd.distance_transform_edt(~r)
        h = np.minimum(h, 2 + np.maximum(0, dist - 2) * 1.7 + np.maximum(0, dist - 12) * 5)        # its valley
        river |= r & land
    for lon, lat, a, b in LAKES:
        yy, xx = np.mgrid[:H, :W]
        river |= (((xx - px(lon)) / a) ** 2 + ((yy - py(lat)) / b) ** 2 + 0.25 * n2 < 1) & land
    for name, culture, lon, lat in CITIES:                                 # level land for the capitals
        yy, xx = np.mgrid[:H, :W]
        dist = np.hypot(xx - px(lon), yy - py(lat))
        f = np.clip((dist - 26) / 26, 0, 1)
        f = f * f * (3 - 2 * f)
        want = 6 + 3 * n1 * 0.5
        h = np.where(land, h * f + np.minimum(h, want) * (1 - f), h)
    lat = lat_of[:, None] + 0.5 * n3
    lon = lon_of[None, :] + 0.6 * n1
    warm = np.clip((52 - lat) / 22, 0, 1)
    wet = 0.62 - 0.55 * np.clip((36.5 - lat) / 4.5, 0, 1) - 0.32 * np.clip((lon - 27) / 6, 0, 1) * np.clip((lat - 43) / 3, 0, 1) + 0.18 * np.clip((lat - 45) / 4, 0, 1) * np.clip((22 - lon) / 8, 0, 1)
    wet += 0.35 * np.exp(-((np.hypot(lon - 6.8, (lat - 36.9) * 1.6)) / 3.2) ** 2) - 0.12 * np.clip((lon - 34) / 5, 0, 1) * (lat < 41)
    nile, _ = lines([(1, c) for n, w, c in RIVERS if c and c[0][0] > 31 and c[0][1] < 31])
    wet = np.maximum(wet, 0.6 * np.exp(-(nile / 13) ** 2) * (lon > 28)) + 0.06 * n1
    return dict(land=land, h=h, river=river, warm=warm, wet=np.clip(wet, 0, 1), n=n2, coast=coast, sea=nd.distance_transform_edt(~land))


def roads(w):
    """Trunk roads between the capitals on the same land, and the villages' links, on a coarse grid."""
    s = 4
    land, h, river = w['land'][::s, ::s], w['h'][::s, ::s], w['river'][::s, ::s]
    gh, gw = land.shape

    def path(a, b):
        start, goal = tuple(int(v / s) for v in a[::-1]), tuple(int(v / s) for v in b[::-1])
        best, frm, q = {start: 0}, {}, [(0, start)]
        while q:
            f, p = heapq.heappop(q)
            if p == goal:
                out = [p]
                while p in frm:
                    p = frm[p]
                    out.append(p)
                return [(x * s + s / 2, y * s + s / 2) for y, x in out[::-1]], best[goal]
            for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0), (1, 1), (1, -1), (-1, 1), (-1, -1), (1, 2), (2, 1), (-1, 2), (2, -1), (1, -2), (-2, 1), (-1, -2), (-2, -1)):
                y, x = p[0] + dy, p[1] + dx
                if not (0 <= y < gh and 0 <= x < gw) or not land[y, x]:
                    continue
                l = np.hypot(dx, dy)
                c = best[p] + l * (1 + 0.22 * abs(h[y, x] - h[p]) / l + 0.012 * h[y, x]) + (4 if river[y, x] else 0)
                if c < best.get((y, x), 1e9):
                    best[(y, x)] = c
                    frm[(y, x)] = p
                    heapq.heappush(q, (c + np.hypot(goal[0] - y, goal[1] - x), (y, x)))
        return None, None

    at = {n: (float(px(a)), float(py(b))) for n, c, a, b in CITIES}
    out = []
    for a, b in (('Roma', 'Skodra'), ('Roma', 'Bibracte'), ('Roma', 'Marobudum'), ('Skodra', 'Sarmizegetusa'), ('Marobudum', 'Bibracte'), ('Marobudum', 'Sarmizegetusa'), ('Sarmizegetusa', 'Gelonos'), ('Karthago', 'Memphis')):
        p, c = path(at[a], at[b])
        print(a, b, 'road' if p else 'no way')
        if p:
            out.append(p)
    return out


def picture(w, out, ways):
    h, warm, wet, land = w['h'], w['warm'], w['wet'], w['land']
    c = lambda *v: np.array(v, float)
    f = lambda t: np.clip(t, 0, 1)[..., None]
    forest, meadow, medit, steppe, desert, savanna = c(74, 112, 62), c(122, 156, 84), c(150, 164, 92), c(178, 178, 104), c(222, 200, 142), c(176, 164, 88)
    cool = meadow + (forest - meadow) * f((wet - 0.55) * 5 + 0.5 * w['n'] + 0.3)
    cool = cool + (steppe - cool) * f((0.5 - wet) * 6)
    hot = medit + (forest * 0.6 + medit * 0.4 - medit) * f(w['n'] * 0.5)
    hot = hot + (savanna - hot) * f((0.42 - wet) * 7)
    hot = hot + (desert - hot) * f((0.26 - wet) * 10)
    rgb = cool + (hot - cool) * f((warm - 0.36) * 6)
    rgb = rgb + (c(150, 140, 122) - rgb) * f((h - 75) / 60)
    rgb = rgb + (c(244, 246, 248) - rgb) * f((h - 122 - 30 * (warm - 0.3)) / 22)
    gy, gx = np.gradient(nd.gaussian_filter(h, 0.7))
    rgb = rgb * np.clip(1 + (gx + gy) * 0.035, 0.6, 1.35)[..., None]
    deep = f(w['sea'] / 40)
    sea = c(98, 160, 188) + (c(48, 92, 146) - c(98, 160, 188)) * deep
    rgb = np.where(land[..., None], rgb, sea)
    rgb[w['river']] = (84, 146, 184)
    im = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8))
    dr = ImageDraw.Draw(im)
    for width, col in ((5, (50, 34, 20)), (3, (250, 226, 160))):
        for p in ways:
            q = nd.gaussian_filter1d(np.array(p), 1.2, axis=0, mode='nearest')
            dr.line([tuple(v) for v in q], fill=col, width=width, joint='curve')
    bold = lambda s: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', s)
    for name, culture, lon, lat in CITIES:
        x, y = float(px(lon)), float(py(lat))
        dr.ellipse([x - 11, y - 11, x + 11, y + 11], fill=COLORS[culture], outline='white', width=3)
        dr.text((x, y + 14), name, font=bold(22), anchor='ma', fill='white', stroke_width=3, stroke_fill=(20, 16, 12))
    for t, lon, lat in (('ALPEN', 9.6, 46.95), ('GALLIEN', 1.2, 47.4), ('GERMANIEN', 10.4, 51.6), ('SKYTHIEN', 38.5, 50.6), ('ÄGYPTEN', 27.6, 28.6), ('AFRICA', 5.0, 33.0), ('HISPANIEN', -4.0, 39.4), ('SIZILIEN', 14.0, 37.45), ('KRETA', 24.1, 34.6),
                        ('THRAKIEN', 26.6, 44.1), ('ASIEN', 32.0, 39.2)):
        dr.text((float(px(lon)), float(py(lat))), t, font=bold(17), anchor='mm', fill=(255, 255, 255), stroke_width=2, stroke_fill=(60, 50, 40))
    n = 1000 // PX
    dr.line([(30, H - 30), (30 + n, H - 30)], fill='white', width=5)
    dr.text((30 + n / 2, H - 38), '1.000 Blöcke', font=bold(16), anchor='mb', fill='white', stroke_width=2, stroke_fill=(20, 30, 50))
    im.save(out)


if __name__ == '__main__':
    w = build(sys.argv[1])
    print('land', w['land'].mean().round(2), 'highest', int(w['h'].max()))
    picture(w, sys.argv[2], roads(w))
