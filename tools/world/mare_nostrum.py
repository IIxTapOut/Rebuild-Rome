"""The hand-made world "Mare Nostrum": the Mediterranean as layers for the world generator, and a picture of it from above.

    python3 tools/world/mare_nostrum.py <land-10m.json> <out folder> [picture.png]

Coast: Natural Earth 1:10m (public domain), as TopoJSON from the npm package world-atlas. Everything else is set by hand here, in degrees.
The middle of the map (Italy, Greece, the Adriatic) is stretched, the far edges are squeezed, so that there is room for cities where history was dense.

Layers (one point = 8 blocks, 16 bit unless said otherwise):
  coast.png    distance to the coast in blocks, * 16 + 32768, land positive
  high.png     height of the land above the plain in blocks, * 128
  river.png    distance to the edge of the nearest river or lake in blocks, * 16 + 32768, inside negative
  climate.png  8 bit RGB: temperature, humidity, roughness of the ground (0 = level land for a city)
  places.json  origin, towns, villages, names of the lands, volcanoes; blocks, Rome's middle = 0, 0
"""
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage as nd

W, H, PX = 1536, 1120, 8                    # points, blocks per point: 12288 x 8960 blocks
K = 2                                       # everything is drawn finer than it is stored
LON, LAT = (-10.5, 44.5), (26.5, 54.5)


def warp(lo, hi, centre, width, gain):
    """Degrees -> 0..1, stretched by `gain` round `centre`."""
    t = np.linspace(lo, hi, 4001)
    d = 1 + gain * np.exp(-((t - centre) / width) ** 2)
    c = np.concatenate([[0], np.cumsum((d[1:] + d[:-1]) / 2 * (t[1] - t[0]))])
    return t, c / c[-1]


TX, CX = warp(*LON, 17, 10, 0.9)
TY, CY = warp(*LAT, 40.5, 5.5, 0.55)
bx = lambda lon: np.interp(lon, TX, CX) * W * PX              # blocks from the north-western corner
bz = lambda lat: (1 - np.interp(lat, TY, CY)) * H * PX
FINE = PX / K                                                 # blocks per fine point
fx = lambda lon: bx(lon) / FINE
fz = lambda lat: bz(lat) / FINE
SHAPE = (H * K, W * K)


def noise(seed, scale, octaves=5, gain=0.5, shape=(H, W)):
    out, amp, total = np.zeros(shape), 1.0, 0.0
    for o in range(octaves):
        s = scale / 2 ** o
        if s < 1.5:
            break
        n = np.random.default_rng(seed + o).normal(size=(int(shape[0] / s) + 4, int(shape[1] / s) + 4))
        z = nd.zoom(n, s, order=3)[:shape[0], :shape[1]]
        out += amp * z / z.std()
        total += amp * amp
        amp *= gain
    return (out / total ** 0.5).astype(np.float32)


# (where), how many times larger, moved by: islands that carry a town, or deserve one
ISLANDS = [((27.95, 36.17), 2.7, (-0.05, -0.75)), ((24.9, 35.2), 1.2, (-0.75, -0.45)), ((33.2, 35.05), 1.25, (0, -0.1)), ((14.0, 37.5), 1.12, (-0.1, -0.25)), ((9.1, 42.15), 1.25, (0, 0.1)),
           ((9.05, 40.05), 1.12, (0, -0.1)), ((2.95, 39.6), 1.7, (0, 0)), ((14.4, 35.9), 2.2, (0, 0))]


def land_mask(path):
    t = json.load(open(path))
    (sx, sy), (ox, oy) = t['transform']['scale'], t['transform']['translate']
    arcs = [np.cumsum(np.array(a), 0) * (sx, sy) + (ox, oy) for a in t['arcs']]
    im = Image.new('L', SHAPE[::-1], 0)
    dr = ImageDraw.Draw(im)
    geo = t['objects']['land']
    for g in geo.get('geometries', [geo]):
        for poly in g['arcs'] if g['type'] == 'MultiPolygon' else [g['arcs']]:
            for n, ring in enumerate(poly):
                pts = np.concatenate([arcs[i] if i >= 0 else arcs[~i][::-1] for i in ring])
                if pts[:, 0].max() < LON[0] - 2 or pts[:, 0].min() > LON[1] + 2 or pts[:, 1].max() < LAT[0] - 2 or pts[:, 1].min() > LAT[1] + 2:
                    continue
                for (lon, lat), grow, (dx, dy) in ISLANDS:
                    mid = (pts.max(0) + pts.min(0)) / 2
                    if np.hypot(*(mid - (lon, lat))) < 0.3 and np.ptp(pts[:, 0]) < 3.5:
                        pts = mid + (pts - mid) * grow + (dx, dy)
                p = np.clip(pts, (LON[0] - 1, LAT[0] - 1), (LON[1] + 1, LAT[1] + 1))
                dr.polygon(list(zip(fx(p[:, 0]).tolist(), fz(p[:, 1]).tolist())), fill=0 if n else 255)
    return np.asarray(im) > 0


def near(paths, reach):
    """Distance in blocks to a set of (lon, lat) lines, up to `reach`."""
    im = Image.new('L', (W, H), 0)
    dr = ImageDraw.Draw(im)
    for pts in paths:
        dr.line([(float(bx(a)) / PX, float(bz(b)) / PX) for a, b in pts], fill=255, width=1)
    return np.minimum(reach, nd.distance_transform_edt(np.asarray(im) == 0) * PX)


# (height above the plain, half width in blocks), course
MOUNTAINS = [
    ((190, 250), [(6.3, 44.1), (6.75, 44.8), (6.85, 45.5), (7.5, 46.0), (9.3, 46.5), (11.2, 46.9), (13.0, 47.0), (14.8, 47.2)]),                                       # Alps
    ((150, 120), [(6.6, 46.35), (7.6, 46.75), (8.7, 46.95), (10.2, 47.25), (11.9, 47.4), (13.4, 47.55)]),                                                 # and their northern range
    ((85, 130), [(8.6, 44.4), (10.2, 44.3), (11.8, 43.8), (13.2, 42.7), (13.9, 41.9), (15.2, 40.8), (16.1, 39.6), (16.3, 38.6)]),                       # Apennines
    ((130, 160), [(-1.6, 43.0), (0.4, 42.7), (2.4, 42.4)]),                                                                                         # Pyrenees
    ((100, 180), [(14.6, 45.6), (16.4, 44.3), (18.4, 43.2), (20.0, 42.4), (21.2, 40.8), (21.6, 39.3), (22.3, 37.8)]), ((130, 60), [(22.35, 40.08), (22.4, 40.0)]),   # Dinarides, Pindus, Olympus
    ((90, 140), [(22.9, 43.3), (24.8, 42.75), (26.9, 42.8)]), ((130, 200), [(19.2, 49.2), (21.4, 49.2), (24.0, 48.2), (25.6, 46.6), (25.2, 45.6), (22.8, 45.4)]),          # Haemus, Carpathians
    ((75, 200), [(2.6, 45.6), (3.8, 44.4)]), ((60, 110), [(7.0, 48.5), (6.9, 47.6)]), ((55, 160), [(13.0, 50.4), (15.8, 50.6)]), ((50, 130), [(8.2, 48.6), (9.0, 47.9)]),
    ((140, 240), [(-5.5, 32.4), (-1.0, 33.6), (3.2, 35.0), (6.5, 35.3), (8.6, 36.2)]), ((110, 200), [(-6.0, 40.4), (-3.4, 41.0)]), ((120, 140), [(-4.6, 36.9), (-2.4, 37.3)]),
    ((70, 170), [(-7.4, 43.0), (-4.0, 43.1)]), ((135, 220), [(29.6, 36.9), (32.5, 36.9), (35.0, 37.6), (38.6, 38.0), (42.5, 38.6)]), ((90, 170), [(31.0, 40.7), (35.5, 40.9), (40.5, 40.6)]),
    ((180, 210), [(39.0, 44.1), (43.0, 43.0), (45.0, 42.5)]), ((85, 75), [(35.7, 33.1), (36.2, 34.6)]), ((75, 80), [(33.9, 28.3), (34.4, 29.4)]), ((60, 80), [(13.4, 37.8), (14.6, 37.95)]),
    ((85, 75), [(9.0, 42.4), (9.2, 41.8)]), ((60, 90), [(9.2, 40.4), (9.4, 39.8)]), ((85, 60), [(22.9, 34.85), (24.3, 34.75)]), ((70, 60), [(32.6, 34.85), (33.1, 34.85)]), ((55, 60), [(27.55, 35.2), (27.5, 34.95)]),
    ((70, 60), [(22.25, 37.0), (22.35, 36.6)]),                                                                                                     # Taygetos
]
# name, width in blocks, course. Those of 50 and more are streams: with islands, banks full of life, and a bend here and there
RIVERS = [
    ('nil', 108, [(31.4, 26.0), (30.9, 27.6), (31.35, 29.2), (31.35, 30.02)]),
    # the delta: seven arms, as Herodotus counted them, and channels between them
    ('nil', 46, [(31.35, 29.95), (30.98, 30.4), (30.72, 30.95), (30.5, 31.5), (30.55, 32.4), (30.5, 33.6)]), ('nil', 32, [(31.02, 30.35), (31.0, 30.9), (30.86, 31.5), (30.98, 32.4), (30.95, 33.6)]),
    ('nil', 62, [(31.35, 29.95), (31.42, 30.5), (31.3, 31.1), (31.42, 31.8), (31.38, 33.7)]), ('nil', 36, [(31.42, 30.5), (31.78, 31.0), (31.8, 31.6), (31.95, 32.3), (32.0, 33.5)]),
    ('nil', 48, [(31.35, 29.95), (31.85, 30.35), (32.3, 30.85), (32.45, 31.4), (32.62, 32.2), (32.7, 33.4)]), ('nil', 36, [(32.2, 30.7), (32.75, 31.05), (33.3, 31.45), (34.2, 32.3)]),
    ('nil', 28, [(32.4, 31.1), (32.85, 31.45), (33.15, 32.1), (33.3, 32.9)]),
    ('nil', 16, [(30.72, 30.95), (31.0, 31.02), (31.3, 31.1), (31.8, 31.2)]), ('nil', 16, [(30.55, 31.5), (30.9, 31.42), (31.4, 31.6)]), ('nil', 16, [(31.78, 31.35), (32.1, 31.2), (32.4, 31.2)]), ('nil', 14, [(31.6, 30.72), (31.95, 30.75), (32.25, 30.8)]), ('nil', 14, [(31.8, 31.75), (32.2, 31.7), (32.5, 31.65)]),
    ('tiber', 28, [(12.1, 43.6), (12.12, 42.8), (11.9, 42.05), (11.45, 41.75), (10.9, 41.5)]), ('padus', 62, [(7.3, 44.8), (9.0, 45.1), (11.0, 45.05), (12.9, 44.95)]), ('padus', 30, [(11.7, 45.0), (12.7, 44.6)]), ('padus', 26, [(11.9, 45.05), (12.9, 45.3)]),
    ('rhodanus', 58, [(8.2, 46.5), (6.3, 46.3), (4.85, 45.8), (4.7, 44.4), (4.7, 43.1)]), ('rhodanus', 30, [(4.7, 44.1), (4.3, 43.2)]), ('rhenus', 78, [(9.4, 46.9), (8.6, 47.6), (7.7, 48.0), (8.3, 49.6), (6.9, 51.0), (5.0, 52.0), (3.6, 52.0)]),
    ('rhenus', 40, [(5.6, 51.7), (4.6, 52.7), (3.9, 53.2)]),
    ('danuvius', 88, [(8.6, 48.0), (11.5, 48.8), (14.5, 48.3), (17.0, 48.0), (19.0, 47.6), (19.0, 45.9), (21.0, 44.9), (22.0, 44.55), (23.2, 43.9), (26.0, 44.0), (28.0, 45.2), (30.2, 45.1)]), ('danuvius', 40, [(28.4, 45.1), (29.2, 44.75), (30.1, 44.5)]), ('danuvius', 34, [(28.6, 45.12), (29.4, 45.45), (30.3, 45.6)]),
    ('albis', 52, [(14.9, 49.6), (14.7, 50.6), (12.4, 51.9), (10.0, 53.4), (8.2, 54.2)]), ('borysthenes', 84, [(31.5, 54.6), (30.6, 50.5), (33.6, 48.8), (35.1, 48.0), (33.5, 46.9), (31.4, 46.3)]),
    ('tyras', 42, [(24.5, 49.3), (27.0, 48.4), (30.5, 46.1), (31.3, 45.6)]), ('tanais', 66, [(39.0, 53.0), (40.5, 49.5), (42.5, 48.6), (40.0, 47.4), (38.6, 46.9)]), ('iberus', 44, [(-3.8, 42.8), (-0.9, 41.6), (1.1, 40.5)]),
    ('baetis', 40, [(-3.2, 38.0), (-5.6, 37.5), (-6.7, 36.6)]), ('liger', 54, [(4.0, 45.2), (3.1, 47.0), (0.6, 47.4), (-2.8, 47.1)]), ('sequana', 42, [(4.6, 47.7), (2.4, 48.8), (0.0, 49.8)]),
    ('garumna', 46, [(0.8, 42.9), (1.0, 44.0), (-0.9, 45.2), (-1.8, 45.8)]), ('savus', 38, [(14.6, 46.3), (17.0, 45.2), (20.4, 44.85)]), ('hebrus', 40, [(23.8, 42.1), (26.4, 41.7), (26.0, 40.4)]),
    ('drilon', 22, [(21.4, 41.2), (20.9, 41.6), (20.3, 41.35), (19.0, 41.3)]), ('bagradas', 22, [(8.3, 36.2), (9.4, 36.9), (10.4, 37.4)]), ('orontes', 26, [(36.4, 34.2), (36.4, 36.0), (35.6, 36.1)]),
    ('euphrates', 76, [(39.5, 39.0), (38.4, 37.2), (40.5, 35.0), (43.2, 33.0), (44.0, 30.6)]), ('tigris', 60, [(40.4, 38.4), (42.6, 36.8), (43.6, 34.6), (44.1, 32.2), (44.0, 30.6)]),
    ('tagus', 48, [(-2.2, 40.5), (-4.6, 39.7), (-7.4, 39.5), (-9.2, 38.5)]), ('durius', 44, [(-2.7, 41.9), (-5.2, 41.5), (-8.9, 41.1)]), ('arnus', 22, [(11.7, 43.75), (10.9, 43.75), (10.0, 43.6)]), ('axius', 30, [(21.2, 42.2), (22.2, 41.4), (22.75, 40.3)]),
    ('halys', 46, [(37.6, 39.9), (34.8, 38.9), (33.7, 39.9), (35.4, 41.0), (36.0, 42.0)]), ('maeander', 24, [(30.0, 38.2), (28.6, 37.7), (27.0, 37.4)]), ('iordanes', 18, [(35.7, 33.2), (35.6, 32.3), (35.5, 31.5)]),
    ('viadrus', 46, [(17.7, 49.8), (16.4, 51.3), (14.6, 52.6), (14.3, 54.3)]), ('vistula', 58, [(18.9, 49.6), (21.2, 50.9), (20.4, 52.6), (18.9, 53.6), (19.0, 54.7)]), ('tamesis', 38, [(-2.0, 51.7), (-0.8, 51.4), (1.4, 51.5)]),
    ('hypanis', 40, [(28.0, 49.4), (30.4, 48.0), (31.6, 46.4)]), ('phasis', 26, [(43.4, 42.6), (42.3, 42.1), (41.0, 42.1)]), ('tisia', 42, [(23.4, 48.1), (21.0, 47.6), (20.4, 46.0), (20.6, 45.0)]), ('anas', 34, [(-3.4, 39.0), (-6.2, 38.9), (-7.2, 37.0)]),
]
# roads over the mountains have to cross somewhere: valleys carved through the ranges, height of their floor, course
PASSES = [(58, [(11.35, 47.75), (11.45, 47.2), (11.5, 46.9), (11.3, 46.4), (11.0, 45.9)]), (70, [(8.7, 47.3), (8.6, 46.8), (8.65, 46.45), (8.9, 46.1), (9.1, 45.8)]), (84, [(6.9, 46.4), (7.15, 46.0), (7.3, 45.75), (7.8, 45.5)]),
          (50, [(6.4, 44.6), (6.8, 44.55), (7.3, 44.4)]), (64, [(13.6, 47.9), (13.5, 47.3), (13.4, 46.9), (13.2, 46.3)]),                        # Brenner, Gotthard, Great Saint Bernard, Maddalena, Radstadt
          (48, [(2.9, 42.9), (2.85, 42.45), (2.9, 42.1)]), (52, [(-1.2, 43.4), (-1.3, 43.0), (-1.6, 42.6)]), (62, [(44.6, 43.6), (44.55, 42.9), (44.6, 42.2)]), (46, [(25.3, 43.2), (25.35, 42.75), (25.4, 42.4)]),   # Perthus, Roncesvalles, Dariali, Shipka
          (50, [(34.8, 37.9), (34.75, 37.35), (34.85, 37.0)]), (50, [(24.0, 45.9), (24.25, 45.5), (24.3, 45.0)]), (55, [(-5.0, 33.6), (-4.6, 32.9), (-4.3, 32.0)]), (48, [(22.0, 49.7), (21.7, 49.2), (21.6, 48.7)])]
# where a stream breaks through mountains: name, river, lon, lat, half length in blocks, height of the walls
GORGES = [('porta_ferrea', 'danuvius', 21.75, 44.62, 210, 105), ('vallis_rheni', 'rhenus', 7.65, 50.25, 250, 72)]
# single rocks, drawn block by block: name, lon, lat, height, half axes east and south, kind (mountain, rock, tower)
CRAGS = [('calpe', -5.36, 36.4, 128, 46, 92, 'rock'), ('abila', -5.42, 35.32, 150, 92, 60, 'rock'), ('olympus', 22.45, 40.12, 214, 175, 190, 'mountain')]
METEORA = (21.0, 39.95)                                                       # pillars of rock with a meadow on top
CRAGS += [('meteora', METEORA[0] + dx / 260, METEORA[1] - dz / 370, h, r, r + e, 'tower') for dx, dz, h, r, e in
          ((0, 0, 82, 27, 5), (74, -18, 66, 21, 3), (-62, 32, 73, 24, 0), (30, 66, 58, 17, 4), (-22, -72, 63, 19, 2), (112, 38, 52, 15, 2), (-108, -22, 57, 18, 5), (60, 118, 45, 13, 0), (-82, 98, 49, 15, 3), (52, -92, 47, 14, 2), (-8, 124, 38, 11, 0))]
OASES = [(25.6, 29.2, 105), (25.95, 29.12, 80), (25.2, 29.35, 60), (30.2, 31.3, 190)]                                # lon, lat, how far it is green: Siwa, and the west of the delta
# villages in the desert live by a spring: a pool, palms and gardens around them
SPRINGS = {'Garama', 'Cydamus', 'Augila', 'Alele', 'Debris', 'Boin', 'Tabudium', 'Maxalla', 'Capsa', 'Vescera', 'Palmyra', 'Dumatha', 'Thaima', 'Zerzura', 'Oasis Minor', 'Oasis Maior'}
# water where the real map has land or is too narrow: lon, lat, radius
OPEN_SEA = [(18.9, 54.75, 250), (16.6, 54.85, 230), (14.4, 54.85, 230), (21.2, 54.95, 230), (-5.35, 35.98, 66), (-5.7, 35.95, 60), (-5.0, 36.0, 60), (44.4, 30.4, 330), (44.6, 29.0, 300)]                 # the strait; the end of the Persian Gulf, moved into the corner of the map; the Baltic
# straits, which the map would close: half width, course. Bosporus, Hellespont, the Cimmerian Bosporus, Messina
STRAITS = [(26, [(28.8, 40.8), (28.95, 41.1), (29.15, 41.6)]), (26, [(25.9, 39.95), (26.4, 40.25), (27.4, 40.6)]), (42, [(36.45, 44.9), (36.55, 45.3), (36.7, 45.8)]), (34, [(15.15, 38.3), (15.47, 38.0), (15.8, 37.75)])]
# lon, lat, half axes in blocks
LAKES = [(6.55, 46.45, 75, 42), (9.4, 47.6, 75, 42), (10.7, 45.6, 42, 85), (18.9, 46.8, 110, 42), (12.0, 42.75, 36, 34), (20.75, 41.05, 34, 52), (35.5, 31.5, 26, 85), (19.3, 42.5, 50, 36),
         (25.95, 29.2, 46, 24), (31.15, 31.98, 70, 26), (32.2, 31.95, 74, 28), (32.98, 31.72, 46, 24), (30.3, 30.95, 56, 26)]          # Siwa; the lagoons of the delta
# land that must be there, whatever the real coast says: lon, lat, radius in blocks
FILL = [(23.75, 38.05, 330), (22.4, 37.05, 220), (28.0, 35.45, 270), (12.62, 41.98, 330), (14.5, 40.85, 260), (14.75, 40.4, 230), (10.1, 36.65, 330), (19.7, 42.1, 280), (15.15, 37.15, 200), (11.8, 41.35, 210), (-0.95, 37.75, 220), (31.35, 31.5, 300), (30.1, 31.5, 230), (32.2, 31.3, 230), (15.2, 38.8, 118), (-5.36, 36.45, 100), (-5.42, 35.2, 120), (32.7, 31.2, 230),
        (8.5, 37.0, 230), (24.2, 34.77, 190), (33.0, 34.93, 190), (14.4, 35.9, 165), (2.95, 39.6, 185), (17.65, 40.5, 190), (16.7, 40.75, 200)]
# name of the file, name on the map, people, lon, lat, rank (3 = capital, 2 = town)
TOWNS = [
    ('roma', 'Roma', 'roman', 12.62, 41.95, 3), ('karthago', 'Karthago', 'carthaginian', 10.22, 36.72, 3), ('memphis', 'Memphis', 'egyptian', 30.35, 29.7, 3), ('athenai', 'Athenai', 'greek', 23.75, 38.05, 3),
    ('bibracte', 'Bibracte', 'gallic', 3.9, 47.0, 3), ('marobudum', 'Marobudum', 'germanic', 13.6, 50.0, 3), ('skodra', 'Skodra', 'illyrian', 19.75, 42.0, 3), ('sarmizegetusa', 'Sarmizegetusa', 'thracian', 23.9, 44.9, 3),
    ('gelonos', 'Gelonos', 'scythian', 34.4, 49.6, 3),
    ('pompeji', 'Pompeji', 'roman', 14.72, 40.42, 2), ('ostia', 'Ostia', 'roman', 11.75, 41.2, 2), ('mediolanum', 'Mediolanum', 'roman', 9.2, 45.45, 2), ('sparta', 'Sparta', 'greek', 22.42, 37.1, 2), ('peiraieus', 'Peiraieus', 'greek', 23.88, 37.34, 2), ('rhodos', 'Rhodos', 'greek', 28.0, 35.5, 2),
    ('syrakusai', 'Syrakusai', 'greek', 15.1, 37.15, 2), ('utica', 'Utica', 'carthaginian', 8.5, 37.0, 2), ('carthagonova', 'Carthago Nova', 'carthaginian', -1.0, 37.8, 2), ('thebai', 'Thebai', 'egyptian', 31.9, 27.3, 2),
    ('alexandreia', 'Alexandreia', 'egyptian', 29.9, 31.45, 2), ('alesia', 'Alesia', 'gallic', 4.9, 48.0, 2), ('lutetia', 'Lutetia', 'gallic', 2.1, 48.5, 2), ('mattium', 'Mattium', 'germanic', 9.6, 50.9, 2), ('asciburgium', 'Asciburgium', 'germanic', 17.6, 51.4, 2),
    ('salona', 'Salona', 'illyrian', 16.6, 43.75, 2), ('segestica', 'Segestica', 'illyrian', 16.3, 45.05, 2), ('seuthopolis', 'Seuthopolis', 'thracian', 25.4, 42.35, 2), ('tomis', 'Tomis', 'thracian', 27.9, 44.0, 2),
    ('neapolis', 'Neapolis Skythika', 'scythian', 34.2, 45.2, 2), ('tanais', 'Tanais', 'scythian', 39.6, 47.8, 2),
]
# villages: people, then name, lon, lat; each is moved to the nearest good ground (see settle)
VILLAGES = {
    'roman': [('Arretium', 11.9, 43.5), ('Ariminum', 12.5, 44.1), ('Ancona', 13.4, 43.5), ('Genua', 8.6, 44.35), ('Aquileia', 13.3, 45.9), ('Bononia', 11.4, 44.5), ('Luna', 10.2, 44.0), ('Beneventum', 15.4, 41.4), ('Reate', 13.4, 42.7),
              ('Cosentia', 16.3, 39.4), ('Caralis', 9.1, 39.3), ('Aleria', 9.4, 42.1), ('Volsinii', 11.6, 42.7), ('Aternum', 14.2, 42.4), ('Verona', 11.0, 45.7), ('Brundisium', 17.7, 40.5), ('Luceria', 15.4, 41.7), ('Tarraco', 1.1, 41.2), ('Rhegium', 16.0, 38.2),
        ('Salduba', -0.9, 41.75), ('Emerita', -6.3, 38.8), ('Iuvavum', 13.0, 47.85), ('Augusta Vindelicum', 10.9, 48.35), ('Veldidena', 11.4, 47.3)],
    'greek': [('Olympia', 21.6, 37.7), ('Delphoi', 22.4, 38.6), ('Larissa', 22.3, 39.6), ('Pella', 22.4, 40.8), ('Philippoi', 24.3, 41.1), ('Byzantion', 28.6, 41.2), ('Ephesos', 27.6, 38.0), ('Miletos', 28.0, 37.4), ('Pergamon', 27.4, 39.1),
              ('Knossos', 24.2, 34.77), ('Ambrakia', 20.9, 39.2), ('Taras', 16.7, 40.7), ('Kroton', 16.8, 39.1), ('Akragas', 13.6, 37.4), ('Massalia', 5.6, 43.5), ('Emporion', 2.8, 42.2), ('Kyrene', 21.8, 32.6), ('Kition', 33.0, 34.93), ('Sinope', 35.0, 41.7),
              ('Trapezus', 39.6, 40.8), ('Tarsos', 34.9, 37.0), ('Antiocheia', 36.5, 36.4), ('Damaskos', 36.6, 33.5), ('Edessa', 39.4, 37.1), ('Lampsakos', 27.0, 40.2), ('Herakleia', 31.6, 41.1), ('Attaleia', 30.7, 37.0),
        ('Dura', 41.0, 35.3), ('Hatra', 43.2, 35.7), ('Artaxata', 43.9, 39.9), ('Melitene', 38.2, 38.4), ('Tigranokerta', 41.2, 37.9), ('Phasis', 41.7, 42.35), ('Pityus', 40.2, 43.4), ('Ikonion', 32.6, 37.9), ('Tyana', 34.6, 38.0), ('Amaseia', 36.0, 40.6), ('Nikaia', 29.8, 40.2), ('Harmozike', 43.9, 41.8), ('Antipyrgos', 24.0, 32.0), ('Euesperides', 20.1, 32.0), ('Babylon', 43.0, 32.2), ('Ninos', 43.3, 36.8)],
    'carthaginian': [('Hadrumetum', 10.4, 35.7), ('Hippo Regius', 7.2, 36.7), ('Saldae', 5.1, 36.6), ('Icosium', 3.0, 36.5), ('Siga', -1.3, 35.1), ('Rusaddir', -2.9, 35.0), ('Tingis', -5.7, 35.5), ('Gades', -6.0, 36.6), ('Malaka', -4.4, 36.9), ('Lilybaion', 12.7, 37.75),
                     ('Leptis Magna', 14.3, 32.5), ('Oea', 13.1, 32.7), ('Takape', 10.0, 34.0), ('Melita', 14.4, 35.9), ('Tharros', 8.7, 39.9), ('Saguntum', -0.5, 39.6), ('Olisipo', -9.0, 38.8), ('Tyros', 35.4, 33.3), ('Byblos', 35.8, 34.2),
        ('Garama', 13.1, 27.0), ('Cydamus', 9.5, 30.1), ('Augila', 21.3, 29.2), ('Alele', 15.4, 30.2), ('Cilliba', 17.4, 30.7), ('Debris', 14.7, 28.2), ('Thelge', 5.9, 29.4), ('Boin', 3.5, 27.5), ('Tabudium', 4.3, 31.7), ('Balla', -8.5, 29.1), ('Maxalla', -5.9, 31.0), ('Capsa', 8.8, 34.4), ('Vescera', 5.6, 34.2), ('Volubilis', -5.6, 33.9), ('Karikon Teichos', -9.0, 31.7), ('Sala', -7.7, 33.4), ('Palma', 2.95, 39.6), ('Palmyra', 38.3, 34.8), ('Petra', 35.8, 30.3), ('Dumatha', 40.0, 30.2), ('Thaima', 40.4, 27.9), ('Hegra', 37.6, 27.0), ('Salma', 43.2, 27.4), ('Alata', 41.2, 32.6), ('Makomades', 16.4, 31.4)],
    'egyptian': [('Bubastis', 32.3, 30.15), ('Pelusion', 33.1, 30.9), ('Hermopolis', 30.4, 28.4), ('Abydos', 31.0, 26.9), ('Ammonion', 25.5, 29.2), ('Paraitonion', 27.2, 31.1), ('Gaza', 34.6, 31.5), ('Berenike', 33.6, 27.6), ('Oasis Maior', 27.7, 27.3),
        ('Zerzura', 24.4, 27.3), ('Oasis Minor', 28.7, 28.75), ('Aelana', 35.3, 28.9)],
    'gallic': [('Gergovia', 2.9, 45.9), ('Avaricum', 2.2, 47.1), ('Genava', 6.0, 46.0), ('Burdigala', -0.5, 44.8), ('Tolosa', 1.5, 43.6), ('Nemausus', 4.1, 43.9), ('Vesontio', 6.0, 47.3), ('Samarobriva', 2.4, 49.9), ('Durocortorum', 4.2, 49.4), ('Condate', -1.6, 48.1),
               ('Lugdunum', 5.4, 45.6), ('Divodurum', 6.2, 49.2), ('Londinion', -0.2, 51.6), ('Numantia', -2.4, 41.7), ('Toletum', -4.0, 39.8), ('Bracara', -8.2, 41.5), ('Gordion', 31.9, 39.6), ('Ankyra', 33.6, 39.9), ('Limonum', 0.3, 46.5),
        ('Vesunna', 0.8, 45.3), ('Rotomagus', 1.1, 49.3), ('Darioritum', -2.6, 47.7), ('Argentorate', 8.4, 48.7), ('Isca', -3.7, 50.9), ('Deva', -2.9, 53.2), ('Eburacum', -1.2, 53.9), ('Camulodunum', 0.8, 52.4), ('Iuernis', -9.0, 52.0), ('Regia', -8.8, 53.9), ('Brigantium', -8.2, 43.0), ('Asturica', -5.8, 42.9), ('Salmantica', -5.6, 41.0), ('Pompelo', -2.0, 42.9), ('Conimbriga', -7.9, 40.2), ('Curia', 9.8, 47.2), ('Lauriacum', 14.5, 47.9)],
    'germanic': [('Treva', 10.2, 53.6), ('Idistaviso', 9.2, 52.3), ('Aliso', 7.6, 51.6), ('Eburodunum', 16.6, 49.3), ('Rugium', 15.4, 53.8), ('Siatutanda', 7.4, 53.1), ('Locoritum', 10.4, 49.7), ('Lupfurdum', 12.6, 51.2), ('Navalia', 6.2, 52.2), ('Ascaucalis', 18.6, 53.1), ('Vindobona', 16.0, 48.4),
                 ('Carrodunum', 20.0, 50.2), ('Semnonum', 13.5, 52.6),
        ('Kalisia', 18.2, 51.9), ('Truso', 20.4, 53.9), ('Galindia', 22.6, 54.0), ('Eraktion', 22.8, 51.2), ('Setuia', 18.5, 49.4), ('Arsonion', 20.6, 52.4), ('Marionis', 12.2, 53.8)],
    'illyrian': [('Rhizon', 18.5, 42.8), ('Daorson', 17.7, 43.3), ('Iader', 15.4, 44.2), ('Nesactium', 13.95, 45.1), ('Sirmium', 19.4, 45.2), ('Emona', 14.6, 46.0), ('Bylazora', 21.6, 41.8), ('Ulpiana', 21.2, 42.7), ('Byllis', 19.9, 40.5), ('Naissos', 21.9, 43.4), ('Aquincum', 18.7, 47.4),
        ('Partiskon', 19.9, 46.5), ('Singone', 20.2, 48.2)],
    'thracian': [('Kabyle', 26.6, 42.5), ('Serdika', 23.3, 42.7), ('Bizye', 27.8, 41.7), ('Ainos', 26.3, 40.9), ('Argidava', 21.8, 45.2), ('Piroboridava', 27.3, 46.2), ('Napoka', 23.5, 46.9), ('Odessos', 27.7, 43.2), ('Drobeta', 22.5, 44.5), ('Novae', 25.4, 43.5), ('Porolissum', 22.6, 47.4),
        ('Zargidava', 26.4, 44.9), ('Ziridava', 22.0, 46.5), ('Klepidava', 27.9, 48.8), ('Patridava', 25.2, 47.6)],
    'scythian': [('Olbia', 32.0, 46.8), ('Kamianka', 34.6, 47.4), ('Pantikapaion', 36.2, 45.3), ('Tyras', 30.0, 46.4), ('Amadoka', 30.9, 49.2), ('Metropolis', 36.4, 48.6), ('Naubaris', 37.6, 47.6), ('Exopolis', 41.2, 50.2), ('Serimon', 33.0, 51.6), ('Azagarion', 36.8, 51.2), ('Gorgippia', 38.2, 45.0),
        ('Maitonion', 25.7, 50.0), ('Vibantavarion', 25.0, 51.9), ('Neuris', 25.3, 53.9), ('Saron', 28.5, 51.4), ('Boudinon', 29.6, 53.9), ('Androphagoi', 34.6, 53.9), ('Melanchlainoi', 38.8, 53.9), ('Thyssagetai', 43.6, 53.7), ('Hexapolis', 43.7, 51.4), ('Sauromatis', 43.7, 48.6), ('Uspe', 43.8, 46.0), ('Leukon', 40.7, 52.3), ('Ampsalis', 43.6, 44.2)],
}
VOLCANOES = [('vesuvius', 14.42, 41.02, 122, 190, 24), ('aetna', 14.72, 37.9, 182, 290, 30), ('strongyle', 15.2, 38.8, 98, 112, 13)]          # height, radius at the foot, radius of the crater
COLORS = dict(roman=(196, 44, 40), carthaginian=(150, 80, 190), egyptian=(226, 176, 40), greek=(50, 120, 220), gallic=(60, 160, 80), germanic=(120, 128, 140), illyrian=(30, 160, 160), thracian=(170, 70, 40), scythian=(216, 130, 50))


def smooth(t):
    t = np.clip(t, 0, 1)
    return t * t * (3 - 2 * t)


def down(a):
    return a.reshape(H, K, W, K).mean((1, 3))


def grid(lon, lat, shape=(H, W), s=PX):
    """Distance in blocks from a place."""
    yy, xx = np.ogrid[:shape[0], :shape[1]]
    return np.hypot((xx + 0.5) * s - bx(lon), (yy + 0.5) * s - bz(lat)).astype(np.float32)


def river_line(name, wide, fine, sea, water):
    """Sees to it that a river ends where rivers end: in the sea, in a lake or in another river. Returns its line and whether it springs up here (and not
    outside the map, from a lake, or from another arm)."""
    at = lambda a, q: a[int(np.clip(round(q[1]), 0, SHAPE[0] - 1)), int(np.clip(round(q[0]), 0, SHAPE[1] - 1))]
    rim = lambda q: not (6 < q[0] < SHAPE[1] - 6 and 6 < q[1] < SHAPE[0] - 6)
    end = fine[-1]
    parts = any(n == name and np.hypot(float(fx(c[0][0])) - end[0], float(fz(c[0][1])) - end[1]) * FINE < 60 for n, _, c in RIVERS)      # goes on in its arms
    if not parts and not rim(end) and at(sea, end) > -45 and at(water, end) > 0:
        there = (sea < -45) | (water < -4)
        yy, xx = np.nonzero(there[::2, ::2])
        k = np.hypot(xx * 2 - end[0], yy * 2 - end[1]).argmin()
        assert np.hypot(xx[k] * 2 - end[0], yy[k] * 2 - end[1]) * FINE < 300, name + ' does not find the sea'
        print(f'  {name}: led on for {np.hypot(xx[k] * 2 - end[0], yy[k] * 2 - end[1]) * FINE:.0f} blocks')
        fine = np.concatenate([fine, np.linspace(end, (xx[k] * 2, yy[k] * 2), 30)[1:]])
    start = fine[0]
    return fine, not (rim(start) or at(water, start) < 6 or at(sea, start) < 0)


def bends(name, wide, fine, m, rng):
    """A river of the plain winds: bends as long as a dozen times its breadth, now wide, now flat, none in the mountains, before a town or in a gorge."""
    step = np.hypot(*np.diff(fine, axis=0, prepend=fine[:1]).T) * FINE
    along = np.cumsum(step)
    long_ = 11 * wide ** 0.93 + 90
    slow = lambda size, seed: nd.gaussian_filter1d(np.random.default_rng(seed).normal(size=len(fine)), max(1.0, size / max(1.0, step.mean()))) * (2 * np.sqrt(np.pi) * max(1.0, size / max(1.0, step.mean()))) ** 0.5
    seed = int(rng.integers(1 << 30))
    phase = 2 * np.pi * along / long_ + 1.5 * slow(1.6 * long_, seed)
    size = (0.15 if wide >= 50 else 0.115) * long_ * np.clip(0.75 + 0.55 * slow(2.2 * long_, seed + 1), 0.15, 1.6) * (0.3 if name == 'nil' else 1)
    at = np.clip(np.round(fine / K).astype(int), 0, (W - 1, H - 1))
    flat = 1 - smooth(m[at[:, 1], at[:, 0]] / 55)
    side = (np.sin(phase) + 0.25 * np.sin(2 * phase + 1)) * size * nd.gaussian_filter1d(flat, 5) / FINE
    for _, _, _, tx, tz, rank in TOWNS:
        if rank > 1:
            side *= smooth((np.hypot(fine[:, 0] - fx(tx), fine[:, 1] - fz(tz)) * FINE - 250) / 200)
    for x, z, reach in WONDERS:                                             # nor where a great building stands outside its city
        side *= smooth((np.hypot(fine[:, 0] * FINE - x - ORIGIN[0], fine[:, 1] * FINE - z - ORIGIN[1]) - reach - 130) / 200)
    for _, of, lon, lat, half, _ in GORGES:
        if of == name:
            side *= smooth((np.hypot(fine[:, 0] - fx(lon), fine[:, 1] - fz(lat)) * FINE - half) / 260)
    return side


def tangent(line, soft):
    t = np.gradient(nd.gaussian_filter1d(line, soft, axis=0), axis=0)
    return t / np.maximum(1e-6, np.hypot(t[:, 0], t[:, 1]))[:, None]


def build(path):
    raw = land_mask(path)
    n1 = noise(1, 60)
    n2 = noise(20, 24)
    coast = ((nd.distance_transform_edt(raw) - nd.distance_transform_edt(~raw)) * FINE).astype(np.float32)
    ragged = nd.zoom(noise(70, 34), K, order=1)
    for lon, lat, r in FILL:
        coast = np.maximum(coast, np.minimum(r * (1.08 + 0.13 * ragged) - grid(lon, lat, SHAPE, FINE), r * 0.9))
    for lon, lat, r in OPEN_SEA:
        coast = np.minimum(coast, grid(lon, lat, SHAPE, FINE) - r * (1 + 0.12 * ragged))
    for half, line in STRAITS:
        im = Image.new('L', SHAPE[::-1], 0)
        ImageDraw.Draw(im).line([(float(fx(a)), float(fz(b))) for a, b in line], fill=255, width=1)
        coast = np.minimum(coast, (nd.distance_transform_edt(np.asarray(im) == 0) * FINE - half * (1 + 0.15 * ragged)).astype(np.float32))
    lab, k = nd.label(coast > 0)
    size = nd.sum_labels(np.ones_like(lab, np.uint8), lab, np.arange(k + 1)) * FINE * FINE
    rocks = (lab > 0) & (size[lab] < 9000)                                  # rocks of a few blocks are left out
    solid = (coast > 0) & ~rocks
    coast = ((nd.distance_transform_edt(solid) - nd.distance_transform_edt(~solid)) * FINE).astype(np.float32)
    lab, k = nd.label(coast < 0)                                            # bays that are cut off are no sea: a river runs on through them
    size = nd.sum_labels(np.ones_like(lab, np.uint8), lab, np.arange(k + 1)) * FINE * FINE
    rim = np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))       # what goes on beyond the map is a sea, however little of it is to be seen
    size[rim[rim > 0]] += 3e6
    sea = np.where((lab > 0) & (size[lab] > 3e6), coast, np.abs(coast) + 1)
    coast = down(coast)
    # rivers and lakes
    im = Image.new('L', SHAPE[::-1], 0)
    dr = ImageDraw.Draw(im)
    river, gorges = np.full(SHAPE, 1e9, np.float32), {}
    # the mountains first: they decide where a river may wander
    m = np.zeros((H, W), np.float32)
    for (height, wide), course in MOUNTAINS:
        dist = near([course], 6 * wide) * (1 + 0.22 * n1)
        m = np.maximum(m, height * np.exp(-(dist / wide) ** 2) * (1 + 0.24 * n2 + 0.12 * n1))
    crest = np.clip(1 - 0.62 * np.abs(noise(80, 21, 5, 0.55)), 0, 1)      # crests, and valleys that run down from them on both sides
    m *= 1 + (0.72 * crest - 0.36) * smooth((m - 35) / 70)
    drawn = {}
    for lon, lat, a, b in LAKES:
        q = np.hypot((np.arange(SHAPE[1])[None, :] - fx(lon)) * FINE / a, (np.arange(SHAPE[0])[:, None] - fz(lat)) * FINE / b)
        river = np.minimum(river, ((q - 1) * min(a, b)).astype(np.float32))
    for name, wide, course in RIVERS:
        pts = np.array([(float(fx(a)), float(fz(b))) for a, b in course])
        plain = np.concatenate([np.linspace(pts[i], pts[i + 1], 60, endpoint=False) for i in range(len(pts) - 1)] + [pts[-1:]])
        cum = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(plain, axis=0).T))])
        even = np.linspace(0, cum[-1], max(120, int(cum[-1] * FINE / 14)))      # a point every fourteen blocks
        fine = np.stack([np.interp(even, cum, plain[:, 0]), np.interp(even, cum, plain[:, 1])], 1)
        fine = nd.gaussian_filter1d(fine, 260 / 14, axis=0, mode='nearest')
        joints = [(e, line[np.hypot(*(line - fine[e]).T).argmin()]) for e in (0, -1) for bed, line in drawn.get(name, []) if np.hypot(*(bed - fine[e]).T).min() * FINE < 70][:2]
        bed = fine.copy()
        rng = np.random.default_rng(len(name) * 31 + int(wide * 7 + pts[0, 0]))
        side = nd.gaussian_filter1d(rng.normal(size=len(fine)), 12) * (44 + 0.6 * wide) / FINE
        for _, _, _, tx, tz, rank in TOWNS:                                    # it does not wander into a town
            if rank > 1:
                side *= smooth((np.hypot(fine[:, 0] - fx(tx), fine[:, 1] - fz(tz)) * FINE - 250) / 160)
        t = tangent(fine, 2)
        side = side + bends(name, wide, fine, m, rng)
        ends = np.minimum(np.arange(len(fine)), np.arange(len(fine))[::-1])
        fine = fine + np.stack([-t[:, 1], t[:, 0]], 1) * side[:, None] * np.minimum(1, ends / 30)[:, None]
        for e, q in joints:                                                    # an arm leaves the stream where the stream is now
            fade = smooth(1 - np.arange(len(fine)) / 45) if e == 0 else smooth(1 - np.arange(len(fine))[::-1] / 45)
            fine = fine + (q - fine[e]) * fade[:, None]
        drawn.setdefault(name, []).append((bed, fine))
        edge = lambda q: not (6 < q[0] < SHAPE[1] - 6 and 6 < q[1] < SHAPE[0] - 6)
        if edge(pts[0]) and not edge(fine[0]):                                  # it comes from beyond the map: no spring at the rim
            fine = np.concatenate([np.linspace(pts[0], fine[0], 12, endpoint=False), fine])
        fine, spring = river_line(name, wide, fine, sea, river)
        along = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(fine, axis=0).T))])
        even = np.arange(0, along[-1], 0.5)
        fine = np.stack([np.interp(even, along, fine[:, 0]), np.interp(even, along, fine[:, 1])], 1)
        t = np.gradient(nd.gaussian_filter1d(fine, 6, axis=0), axis=0)
        t /= np.maximum(1e-6, np.hypot(t[:, 0], t[:, 1]))[:, None]
        grown = smooth(even * FINE / min(1500, 0.5 * along[-1] * FINE)) if spring else np.ones(len(even))
        width = np.maximum(min(15, wide), wide * (0.2 + 0.8 * grown))                # a brook where it springs, a stream where it ends
        breath = nd.gaussian_filter1d(rng.normal(size=len(even)), 3.2 * wide / 2 + 20)
        width *= 1 + 0.24 * np.clip(breath / max(1e-6, breath.std()), -1.6, 1.6)      # and broad here, narrow there
        mask, broad = np.zeros(SHAPE, bool), np.zeros(SHAPE, np.float32)
        q = np.round(fine).astype(int)
        inside = (q[:, 0] >= 0) & (q[:, 0] < SHAPE[1]) & (q[:, 1] >= 0) & (q[:, 1] < SHAPE[0])
        mask[q[inside, 1], q[inside, 0]] = True
        broad[q[inside, 1], q[inside, 0]] = width[inside]
        dist, (iy, ix) = nd.distance_transform_edt(~mask, return_indices=True)
        one = dist.astype(np.float32) * FINE - broad[iy, ix] / 2
        for id_, of, lon, lat, half, _ in GORGES:
            if of == name:
                at_ = np.array([float(fx(lon)), float(fz(lat))])
                q = fine[np.hypot(*(fine - at_).T).argmin()]
                if np.hypot(*(q - at_)) * FINE < 150:
                    gorges[id_] = q
                    one += 0.2 * wide * smooth(1.25 - np.hypot(np.arange(SHAPE[1])[None, :] - q[0], np.arange(SHAPE[0])[:, None] - q[1]) * FINE / half)
        if wide >= 50:                                                          # long islands, now on this side, now on that
            along = even * FINE
            turn = nd.gaussian_filter1d(t[:, 0] * np.gradient(t[:, 1]) - t[:, 1] * np.gradient(t[:, 0]), wide / FINE)
            peak = [j for j in range(20, len(turn) - 20) if abs(turn[j]) > 0.004 and abs(turn[j]) == np.abs(turn[j - 20:j + 21]).max()]
            im = Image.new('L', SHAPE[::-1], 0)
            dr = ImageDraw.Draw(im)
            reach, at_ = 0.115 * wide, (1300 if spring else 160) + 200 * rng.random()
            while at_ < along[-1] - 200:
                i, k = np.searchsorted(along, at_), np.searchsorted(along, at_ + (70 + 130 * rng.random()) * wide / 80)
                off = rng.uniform(-0.13, 0.13) * wide / FINE
                if all(np.hypot(*(fine[i] - q)) * FINE > 330 for q in gorges.values()) and not any(i - 1.3 * wide / FINE / 0.5 < j < k + 1.3 * wide / FINE / 0.5 for j in peak):      # the bends have their sandbanks
                    dr.line([tuple(fine[j] + np.array([-t[j, 1], t[j, 0]]) * off) for j in range(i, max(k, i + 2)) if j < len(fine)], fill=255, width=1)
                at_ += (330 + 420 * rng.random()) * max(1, wide / 70)
            if np.asarray(im).any():
                one = np.maximum(one, reach - nd.distance_transform_edt(np.asarray(im) == 0).astype(np.float32) * FINE)
            # sand on the inner side of the bends, quiet arms beside the stream, and bends it has left behind
            bars, arms, deep = (Image.new('L', SHAPE[::-1], 0) for _ in range(3))
            db, da, dd = ImageDraw.Draw(bars), ImageDraw.Draw(arms), ImageDraw.Draw(deep)
            left = np.stack([-t[:, 1], t[:, 0]], 1)
            for j in peak:
                reach_ = int(0.75 * width[j] / FINE / 0.5)
                run = range(max(0, j - reach_), min(len(fine), j + reach_), 3)
                line = [tuple(fine[u] + left[u] * np.sign(turn[j]) * (0.47 - 0.10 * np.cos((u - j) / max(1, reach_) * np.pi / 2)) * width[u] / FINE) for u in run]
                if len(line) > 2:
                    db.line(line, fill=255, width=1)
                    dd.line([tuple(fine[u] - left[u] * np.sign(turn[j]) * 0.14 * width[u] / FINE) for u in range(max(0, run[0] - 2 * reach_), min(len(fine), run[-1] + 2 * reach_), 3)], fill=255, width=1)
            wild = lambda q, far: 40 < q[0] < SHAPE[1] - 40 and 40 < q[1] < SHAPE[0] - 40 and m[int(q[1] / K), int(q[0] / K)] < 18 and coast[int(q[1] / K), int(q[0] / K)] > 120 \
                and all(np.hypot(q[0] - fx(a), q[1] - fz(b)) * FINE > far for _, _, _, a, b, rank in TOWNS if rank > 1) and all(np.hypot(*(q - g)) * FINE > 480 for g in gorges.values())
            at_ = 900 + 500 * rng.random()
            while name != 'nil' and at_ < along[-1] - 1400:
                i = np.searchsorted(along, at_)
                hand, w_ = rng.choice([-1, 1]), width[i]
                if wild(fine[i], 520):
                    if rng.random() < 0.5:                                          # an arm that comes back
                        k = min(len(fine) - 1, i + int(rng.uniform(7, 11) * w_ / FINE / 0.5))
                        u = np.linspace(0, 1, 40)
                        base = fine[np.round(i + u * (k - i)).astype(int)]
                        line = base + left[(i + k) // 2] * hand * (np.sin(np.pi * u) ** 0.7 * rng.uniform(1.3, 1.9) * w_ / FINE)[:, None]
                    else:                                                           # an oxbow
                        r_ = rng.uniform(0.75, 1.15) * w_
                        mid = fine[i] + left[i] * hand * (0.5 * w_ + 1.35 * r_) / FINE
                        out = np.arctan2(*(left[i] * hand)[::-1]) + np.linspace(-2.25, 2.25, 30)
                        line = mid + np.stack([np.cos(out), 0.85 * np.sin(out)], 1) * r_ / FINE
                    da.line([tuple(q) for q in nd.gaussian_filter1d(line, 1.5, axis=0, mode='nearest')], fill=255, width=1)
                at_ += rng.uniform(1100, 2100)
            if np.asarray(bars).any():
                one = np.maximum(one, np.minimum(2.2, 0.17 * wide - nd.distance_transform_edt(np.asarray(bars) == 0).astype(np.float32) * FINE))
                one = np.minimum(one, nd.distance_transform_edt(np.asarray(deep) == 0).astype(np.float32) * FINE - 0.2 * wide)        # past every sandbank there is a way for ships
            if np.asarray(arms).any():
                one = np.minimum(one, nd.distance_transform_edt(np.asarray(arms) == 0).astype(np.float32) * FINE - (0.13 * wide + 1.5 * nd.zoom(n1, K, order=1)))
        river = np.minimum(river, one)
    river = down(river)
    yy, xx = np.ogrid[:H, :W]
    for lon, lat, a, b in LAKES:
        q = np.hypot(((xx + 0.5) * PX - bx(lon)) / a, ((yy + 0.5) * PX - bz(lat)) / b)
        river = np.minimum(river, (q - 1) * min(a, b) + 6 * n1)
    # heights
    for floor, course in PASSES:
        pts = np.array(course)
        u = np.linspace(0, len(pts) - 1, 40)
        q = np.stack([np.interp(u, np.arange(len(pts)), pts[:, i]) for i in (0, 1)], 1)
        way = np.random.default_rng(int(1000 * abs(pts[0, 0]) + 7 * abs(pts[0, 1])))
        q += nd.gaussian_filter1d(way.normal(size=(40, 2)), 1.8, axis=0) * (0.42, 0.24) * np.sin(np.linspace(0, np.pi, 40))[:, None] ** 0.5       # no road over a mountain runs straight
        d = near([q], 600) * (1 + 0.24 * n2 + 0.2 * n1)
        m = np.minimum(m, floor * (1 + 0.10 * n2) + np.maximum(0, d - 14) * (1.05 + 0.3 * n1))
    ravine = np.zeros((H, W), np.float32)
    places = {}
    for id_, _, _, _, half, height in GORGES:
        gx, gz = gorges[id_] / K
        d = np.hypot(xx - gx, yy - gz) * PX
        ravine = np.maximum(ravine, smooth(1.35 - d / half))
        m = np.maximum(m, height * smooth(1.5 - d / half) * (1 + 0.16 * n2))
        places[id_] = int(gx * PX), int(gz * PX), half
    low = near([c for n, w, c in RIVERS[:1]], 1500)                          # the edge of the desert above the valley of Upper Egypt
    south = smooth((bz(29.25) - (yy + 0.5) * PX) / -240)
    m = np.maximum(m, 36 * south * smooth((low - 165 - 14 * n1) / 34) * np.exp(-(np.maximum(0, low - 230) / 330) ** 2) * (1 + 0.12 * n2))
    hills = 4 + 6 * np.clip(n1 + 0.5 * n2, -0.6, 3) + 4 * np.clip(noise(40, 150, 4), 0, 3)
    high = np.maximum(0, hills + m)
    gentle, trough = 1 + np.maximum(0, river - 10) * 0.16 + np.maximum(0, river - 90) * 0.55, 2 + np.maximum(0, river - 20) * 1.15        # its valley: broad in the lowland, a trough between mountains
    e = smooth((m - 45) / 60)
    high = np.minimum(high, gentle * (1 - e) + np.maximum(gentle, trough) * e + 400 * ravine)
    high = np.where(high > 140, 140 + 82 * (1 - np.exp(-(high - 140) / 82)), high)     # the sky is not far above: the highest crests are pressed together, not cut off
    rough = np.ones((H, W), np.float32)
    for _, _, _, lon, lat, rank in TOWNS:                                   # level land for the towns
        r = 215 if rank == 3 else 140
        f = smooth((grid(lon, lat) - r) / 230)
        high = high * f + np.minimum(high, 5 + 1.2 * np.clip(n1, -1, 2)) * (1 - f)
        rough = np.minimum(rough, f)
    villages = settle(coast, river, high, rough)
    springs = [(col, row, a) for a, (name, _, col, row) in enumerate(villages) if name in SPRINGS]
    for col, row, a in springs:                                             # the pool lies just before the houses
        best = min(((float(high[int(row + 13 * np.sin(k)), int(col + 13 * np.cos(k))]) + 0.01 * ((k * 7 + a) % 3), k) for k in np.arange(0, 6.28, 0.7) if 14 < row + 13 * np.sin(k) < H - 14 and 14 < col + 13 * np.cos(k) < W - 14))[1]
        px_, pz_ = col + 13.5 * np.cos(best), row + 13.5 * np.sin(best)
        q = np.hypot((xx - px_) * PX / 34, (yy - pz_) * PX / 24)
        river = np.minimum(river, (q - 1) * 24 + 4 * n1)
    # climate
    lat = np.interp(1 - (np.arange(H) + 0.5) / H, CY, TY)[:, None] + 0.5 * noise(40, 150, 4)
    lon = np.interp((np.arange(W) + 0.5) / W, CX, TX)[None, :] + 0.6 * n1
    warm = np.clip((54 - lat) / 26, 0, 1)
    wet = 0.62 - 0.55 * np.clip((36.5 - lat) / 4.5, 0, 1) - 0.36 * np.clip((lon - 27) / 6, 0, 1) * np.clip((lat - 43) / 3, 0, 1) + 0.2 * np.clip((lat - 45) / 4, 0, 1) * np.clip((22 - lon) / 8, 0, 1)
    wet += 0.35 * np.exp(-((np.hypot(lon - 6.8, (lat - 36.9) * 1.6)) / 3.2) ** 2) - 0.12 * np.clip((lon - 34) / 5, 0, 1) * (lat < 41)
    nile = near([c for n, w, c in RIVERS if n == 'nil'], 2000)
    wet = np.maximum(wet, 0.62 * np.exp(-(np.maximum(0, nile - 40) / 135) ** 2))
    n3 = noise(60, 11, 3)
    green = np.zeros((H, W), np.float32)
    for lon_, lat_, r in OASES:
        green = np.maximum(green, 1.55 - grid(lon_, lat_) / r)
    for col, row, a in springs:                                             # an old valley under the sand: gardens along it, broad here and narrow there, no two alike
        rng = np.random.default_rng(900 + a)
        turn, bend = rng.uniform(0, 2 * np.pi), rng.uniform(-0.5, 0.5)
        u, v = float(col), float(row)
        for step in range(rng.integers(3, 6)):
            r = (rng.uniform(78, 112) if step == 0 else rng.uniform(34, 74)) / PX
            green = np.maximum(green, 1.55 - np.hypot(xx - u, yy - v) / r)
            u, v = u + np.cos(turn) * r * 1.25, v + np.sin(turn) * r * 1.25
            turn += bend + rng.uniform(-0.45, 0.45)
    wet = np.maximum(wet, 0.62 * smooth(green - 0.34 * np.abs(n3) - 0.22 * np.abs(n2)))
    wet = wet + 0.06 * n1
    return dict(coast=coast, high=high, river=river, warm=warm, wet=np.clip(wet, 0, 1), rough=rough, n=n2, villages=villages, gorges=places)


ORIGIN = (int(round(float(bx(12.62)))), int(round(float(bz(41.95)))))
WONDERS = [(4791, 4147, 92), (-2288, -2029, 90), (291, -2856, 60), (3505, -926, 66), (5675, -2748, 68)]     # those of SITES in towns.py that lie inland


def store(w, out):
    os.makedirs(out, exist_ok=True)
    s16 = lambda a: Image.fromarray(np.clip(np.round(a), 0, 65535).astype(np.uint16))
    s16(w['coast'] * 16 + 32768).save(f'{out}/coast.png')
    s16(w['high'] * 128).save(f'{out}/high.png')
    s16(w['river'] * 16 + 32768).save(f'{out}/river.png')
    b = lambda a: np.clip(np.round(a * 255), 0, 255).astype(np.uint8)
    Image.fromarray(np.stack([b(w['warm']), b(w['wet']), b(w['rough'])], 2)).save(f'{out}/climate.png')
    at = lambda lon, lat: (int(round(float(bx(lon)))) - ORIGIN[0], int(round(float(bz(lat)))) - ORIGIN[1])
    d = {'step': PX, 'x': -ORIGIN[0], 'z': -ORIGIN[1],
         'towns': [dict(id=i, name=n, culture=c, x=at(a, b)[0], z=at(a, b)[1], rank=r) for i, n, c, a, b, r in TOWNS]
                  + [dict(id=n.lower().replace(' ', '_'), name=n, culture=c, x=int(x * PX + 4) - ORIGIN[0], z=int(z * PX + 4) - ORIGIN[1], rank=1) for n, c, x, z in w['villages']],
         'volcanoes': [dict(id=i, x=at(a, b)[0], z=at(a, b)[1], height=h, radius=r, crater=c) for i, a, b, h, r, c in VOLCANOES],
         'crags': [dict(id=i, x=at(a, b)[0], z=at(a, b)[1], height=h, rx=rx, rz=rz, kind=k) for i, a, b, h, rx, rz, k in CRAGS],
         'gorges': [dict(id=i, x=x - ORIGIN[0], z=z - ORIGIN[1], half=r) for i, (x, z, r) in w['gorges'].items()]}
    json.dump(d, open(f'{out}/places.json', 'w'), indent=1, ensure_ascii=False)


def settle(coast, river, high, rough):
    """Puts every village on the nearest dry and fairly even ground, clear of the towns and of each other, and evens out its land a little. Returns [(name, people, column, row)]."""
    even = nd.maximum_filter(high, 17) - nd.minimum_filter(high, 17)
    dry = nd.minimum_filter(np.minimum(coast - 6, river), 21)
    taken = [(float(bx(a)) / PX, float(bz(b)) / PX, 345 if r == 3 else 235) for _, _, _, a, b, r in TOWNS] + [(float(bx(a)) / PX, float(bz(b)) / PX, r + 90) for _, a, b, _, r, _ in VOLCANOES] + [(float(bx(a)) / PX, float(bz(b)) / PX, max(rx, rz) + 95) for _, a, b, _, rx, rz, _ in CRAGS]
    out = []
    yy, xx = np.mgrid[:H, :W]
    for people, list_ in VILLAGES.items():
        for name, lon, lat in list_:
            cx, cz = float(bx(lon)) / PX, float(bz(lat)) / PX
            x0, x1, z0, z1 = max(14, int(cx) - 62), min(W - 14, int(cx) + 63), max(14, int(cz) - 62), min(H - 14, int(cz) + 63)
            box = np.s_[z0:z1, x0:x1]
            far = np.hypot(xx[box] - cx, yy[box] - cz)
            cost = far + 1.1 * np.maximum(0, even[box] - 9)  + 0.12 * high[box]
            cost = np.where((dry[box] < 12) | (far > 60), 1e6, cost)
            for tx, tz, r in taken:
                cost = np.where(np.hypot(xx[box] - tx, yy[box] - tz) * PX < r, 1e6, cost)
            i = np.unravel_index(cost.argmin(), cost.shape)
            if cost[i] >= 1e5:
                print('no land for', name)
                continue
            col, row = x0 + int(i[1]), z0 + int(i[0])
            taken.append((col, row, 250))
            out.append((name, people, col, row))
            d = np.hypot(xx - col, yy - row) * PX
            f = smooth((d - 84) / 130)
            level = float(high[row - 7:row + 8, col - 7:col + 8].mean())
            if name in SPRINGS:                                                 # an oasis lies in a hollow
                level = min(level, 5)
            if coast[row, col] < 190:                                           # by the sea no village stands on a cliff
                level = min(level, 3 + 0.12 * float(coast[row, col]))
            high[:] = high * f + (0.94 * level + 0.06 * high) * (1 - f)
            rough[:] = np.minimum(rough, 0.25 + 0.75 * f)
    return out


def picture(w, out):
    coast, river, warm, wet = w['coast'], w['river'], w['warm'], w['wet']
    h = w['high'] * smooth(coast / 90)
    for _, lon, lat, top, r, c in VOLCANOES:
        d = grid(lon, lat)
        h = np.maximum(h, top * np.clip(1 - d / r, 0, 1) ** 1.6 * (d > c) + (top - 25) * (d <= c))
    c = lambda *v: np.array(v, float)
    f = lambda t: np.clip(t, 0, 1)[..., None]
    forest, meadow, medit, steppe, desert, savanna = c(74, 112, 62), c(122, 156, 84), c(150, 164, 92), c(178, 178, 104), c(222, 200, 142), c(176, 164, 88)
    cool = meadow + (forest - meadow) * f((wet - 0.55) * 5 + 0.5 * w['n'] + 0.3)
    cool = cool + (steppe - cool) * f((0.5 - wet) * 6)
    hot = medit + (forest * 0.6 + medit * 0.4 - medit) * f(w['n'] * 0.5)
    hot = hot + (savanna - hot) * f((0.42 - wet) * 7)
    hot = hot + (desert - hot) * f((0.26 - wet) * 10)
    rgb = cool + (hot - cool) * f((warm - 0.4) * 6)
    rgb = rgb + (c(150, 140, 122) - rgb) * f((h - 75) / 60)
    rgb = rgb + (c(244, 246, 248) - rgb) * f((h - 122 - 30 * (warm - 0.3)) / 22)
    gy, gx = np.gradient(nd.gaussian_filter(h, 0.7))
    rgb = rgb * np.clip(1 + (gx + gy) * 0.035, 0.6, 1.35)[..., None]
    sea = c(98, 160, 188) + (c(48, 92, 146) - c(98, 160, 188)) * f(-coast / 320)
    rgb = np.where((coast > 0)[..., None], rgb, sea)
    rgb[(river < 2) & (coast > 0)] = (84, 146, 184)
    im = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8))
    dr = ImageDraw.Draw(im)
    bold = lambda s: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', s)
    for name, culture, x, y in w['villages']:
        dr.ellipse([x - 4, y - 4, x + 4, y + 4], fill=COLORS[culture], outline='white', width=1)
        dr.text((x, y + 5), name, font=bold(10), anchor='ma', fill='white', stroke_width=1, stroke_fill=(20, 16, 12))
    for _, name, culture, lon, lat, rank in sorted(TOWNS, key=lambda t: t[5]):
        x, y = float(bx(lon)) / PX, float(bz(lat)) / PX
        s = 11 if rank == 3 else 6
        dr.ellipse([x - s, y - s, x + s, y + s], fill=COLORS[culture], outline='white', width=3 if rank == 3 else 2)
        dr.text((x, y + s + 3), name, font=bold(20 if rank == 3 else 13), anchor='ma', fill='white', stroke_width=3 if rank == 3 else 2, stroke_fill=(20, 16, 12))
    n = 1000 // PX
    dr.line([(30, H - 30), (30 + n, H - 30)], fill='white', width=5)
    dr.text((30 + n / 2, H - 38), '1.000 Blöcke', font=bold(16), anchor='mb', fill='white', stroke_width=2, stroke_fill=(20, 30, 50))
    im.save(out)


if __name__ == '__main__':
    layers = build(sys.argv[1])
    store(layers, sys.argv[2])
    if len(sys.argv) > 3:
        picture(layers, sys.argv[3])
    print('land', round(float((layers['coast'] > 0).mean()), 2), 'highest', int(layers['high'].max()), 'origin', ORIGIN)
