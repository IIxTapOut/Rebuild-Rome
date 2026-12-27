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
    ((185, 240), [(6.2, 44.1), (6.9, 45.3), (7.6, 46.0), (9.3, 46.5), (11.2, 46.9), (13.0, 47.0), (14.8, 47.2)]),                                       # Alps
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
# name, width in blocks, course
RIVERS = [
    ('nil', 44, [(31.4, 26.0), (30.9, 27.6), (31.35, 29.2), (31.35, 30.1)]), ('nil', 26, [(31.35, 30.1), (30.5, 31.6)]), ('nil', 26, [(31.35, 30.1), (32.0, 31.6)]), ('nil', 18, [(31.35, 30.1), (31.25, 31.8)]),
    ('tiber', 26, [(12.1, 43.6), (12.3, 42.8), (12.15, 42.0), (11.5, 41.75), (10.9, 41.5)]), ('padus', 30, [(7.3, 44.8), (9.0, 45.1), (11.0, 45.05), (12.9, 44.95)]),
    ('rhodanus', 28, [(8.2, 46.5), (6.3, 46.3), (4.85, 45.8), (4.7, 44.4), (4.7, 43.1)]), ('rhenus', 34, [(9.4, 46.9), (8.6, 47.6), (7.7, 48.0), (8.3, 49.6), (6.9, 51.0), (5.0, 52.0), (3.6, 52.0)]),
    ('danuvius', 38, [(8.6, 48.0), (11.5, 48.8), (14.5, 48.3), (17.0, 48.0), (19.0, 47.6), (19.0, 45.9), (21.0, 44.9), (23.0, 43.9), (26.0, 44.0), (28.0, 45.2), (30.2, 45.1)]),
    ('albis', 28, [(14.9, 49.6), (14.7, 50.6), (12.4, 51.9), (10.0, 53.4), (8.2, 54.2)]), ('borysthenes', 36, [(31.5, 54.6), (30.6, 50.5), (33.6, 48.8), (35.1, 48.0), (33.5, 46.9), (31.4, 46.3)]),
    ('tyras', 22, [(24.5, 49.3), (27.0, 48.4), (30.5, 46.1)]), ('tanais', 32, [(39.0, 53.0), (40.5, 49.5), (42.5, 48.6), (40.0, 47.4), (38.6, 46.9)]), ('iberus', 24, [(-3.8, 42.8), (-0.9, 41.6), (1.1, 40.5)]),
    ('baetis', 22, [(-3.2, 38.0), (-5.6, 37.5), (-6.7, 36.6)]), ('liger', 28, [(4.0, 45.2), (3.1, 47.0), (0.6, 47.4), (-2.8, 47.1)]), ('sequana', 26, [(4.6, 47.7), (2.4, 48.8), (0.0, 49.8)]),
    ('garumna', 24, [(0.8, 42.9), (1.0, 44.0), (-0.9, 45.2), (-1.8, 45.8)]), ('savus', 22, [(14.6, 46.3), (17.0, 45.2), (20.4, 44.85)]), ('hebrus', 22, [(23.8, 42.1), (26.4, 41.7), (26.0, 40.4)]),
    ('drilon', 18, [(21.4, 41.2), (20.9, 41.6), (20.3, 41.35), (19.0, 41.3)]), ('bagradas', 18, [(8.3, 36.2), (9.4, 36.9), (10.4, 37.4)]), ('orontes', 16, [(36.4, 34.2), (36.4, 36.0), (35.6, 36.1)]),
    ('euphrates', 30, [(39.5, 39.0), (38.4, 37.2), (40.5, 35.0), (44.8, 32.6)]),
]
# lon, lat, half axes in blocks
LAKES = [(6.55, 46.45, 75, 42), (9.4, 47.6, 75, 42), (10.7, 45.6, 42, 85), (18.9, 46.8, 110, 42), (12.0, 42.75, 36, 34), (20.75, 41.05, 34, 52), (35.5, 31.5, 26, 85), (19.3, 42.5, 50, 36)]
# land that must be there, whatever the real coast says: lon, lat, radius in blocks
FILL = [(23.75, 38.05, 330), (22.4, 37.05, 220), (28.0, 35.45, 270), (12.62, 41.98, 330), (14.5, 40.85, 260), (14.75, 40.4, 230), (10.1, 36.65, 330), (19.7, 42.1, 280), (15.15, 37.15, 200), (11.8, 41.35, 210), (-0.95, 37.75, 220), (30.0, 31.05, 230),
        (8.5, 37.0, 230), (24.2, 34.77, 190), (33.0, 34.93, 190), (14.4, 35.9, 165), (17.65, 40.5, 190), (16.7, 40.75, 200)]
# name of the file, name on the map, people, lon, lat, rank (3 = capital, 2 = town)
TOWNS = [
    ('roma', 'Roma', 'roman', 12.62, 41.95, 3), ('karthago', 'Karthago', 'carthaginian', 10.22, 36.72, 3), ('memphis', 'Memphis', 'egyptian', 30.35, 29.7, 3), ('athenai', 'Athenai', 'greek', 23.75, 38.05, 3),
    ('bibracte', 'Bibracte', 'gallic', 3.9, 47.0, 3), ('marobudum', 'Marobudum', 'germanic', 13.6, 50.0, 3), ('skodra', 'Skodra', 'illyrian', 19.75, 42.0, 3), ('sarmizegetusa', 'Sarmizegetusa', 'thracian', 23.9, 44.9, 3),
    ('gelonos', 'Gelonos', 'scythian', 34.4, 49.6, 3),
    ('pompeji', 'Pompeji', 'roman', 14.72, 40.42, 2), ('ostia', 'Ostia', 'roman', 11.75, 41.2, 2), ('mediolanum', 'Mediolanum', 'roman', 9.2, 45.45, 2), ('sparta', 'Sparta', 'greek', 22.42, 37.1, 2), ('peiraieus', 'Peiraieus', 'greek', 23.88, 37.34, 2), ('rhodos', 'Rhodos', 'greek', 28.0, 35.5, 2),
    ('syrakusai', 'Syrakusai', 'greek', 15.1, 37.15, 2), ('utica', 'Utica', 'carthaginian', 8.5, 37.0, 2), ('carthagonova', 'Carthago Nova', 'carthaginian', -1.0, 37.8, 2), ('thebai', 'Thebai', 'egyptian', 31.9, 27.3, 2),
    ('alexandreia', 'Alexandreia', 'egyptian', 29.75, 31.05, 2), ('alesia', 'Alesia', 'gallic', 4.9, 48.0, 2), ('lutetia', 'Lutetia', 'gallic', 2.1, 48.5, 2), ('mattium', 'Mattium', 'germanic', 9.6, 50.9, 2), ('asciburgium', 'Asciburgium', 'germanic', 17.6, 51.4, 2),
    ('salona', 'Salona', 'illyrian', 16.6, 43.75, 2), ('segestica', 'Segestica', 'illyrian', 16.3, 45.05, 2), ('seuthopolis', 'Seuthopolis', 'thracian', 25.4, 42.35, 2), ('tomis', 'Tomis', 'thracian', 27.9, 44.0, 2),
    ('neapolis', 'Neapolis Skythika', 'scythian', 34.2, 45.2, 2), ('tanais', 'Tanais', 'scythian', 39.6, 47.8, 2),
]
# villages: people, then name, lon, lat; each is moved to the nearest good ground (see settle)
VILLAGES = {
    'roman': [('Arretium', 11.9, 43.5), ('Ariminum', 12.5, 44.1), ('Ancona', 13.4, 43.5), ('Genua', 8.6, 44.35), ('Aquileia', 13.3, 45.9), ('Bononia', 11.4, 44.5), ('Luna', 10.2, 44.0), ('Beneventum', 15.4, 41.4), ('Reate', 13.4, 42.7),
              ('Cosentia', 16.3, 39.4), ('Caralis', 9.1, 39.3), ('Aleria', 9.4, 42.1), ('Volsinii', 11.6, 42.7), ('Aternum', 14.2, 42.4), ('Verona', 11.0, 45.7), ('Brundisium', 17.7, 40.5), ('Luceria', 15.4, 41.7), ('Tarraco', 1.1, 41.2), ('Rhegium', 16.0, 38.2)],
    'greek': [('Olympia', 21.6, 37.7), ('Delphoi', 22.4, 38.6), ('Larissa', 22.3, 39.6), ('Pella', 22.4, 40.8), ('Philippoi', 24.3, 41.1), ('Byzantion', 28.6, 41.2), ('Ephesos', 27.6, 38.0), ('Miletos', 28.0, 37.4), ('Pergamon', 27.4, 39.1),
              ('Knossos', 24.2, 34.77), ('Ambrakia', 20.9, 39.2), ('Taras', 16.7, 40.7), ('Kroton', 16.8, 39.1), ('Akragas', 13.6, 37.4), ('Massalia', 5.6, 43.5), ('Emporion', 2.8, 42.2), ('Kyrene', 21.8, 32.6), ('Kition', 33.0, 34.93), ('Sinope', 35.0, 41.7),
              ('Trapezus', 39.6, 40.8), ('Tarsos', 34.9, 37.0), ('Antiocheia', 36.5, 36.4), ('Damaskos', 36.6, 33.5), ('Edessa', 39.4, 37.1), ('Lampsakos', 27.0, 40.2), ('Herakleia', 31.6, 41.1), ('Attaleia', 30.7, 37.0)],
    'carthaginian': [('Hadrumetum', 10.4, 35.7), ('Hippo Regius', 7.2, 36.7), ('Saldae', 5.1, 36.6), ('Icosium', 3.0, 36.5), ('Siga', -1.3, 35.1), ('Rusaddir', -2.9, 35.0), ('Tingis', -5.7, 35.5), ('Gades', -6.0, 36.6), ('Malaka', -4.4, 36.9), ('Lilybaion', 12.7, 37.75),
                     ('Leptis Magna', 14.3, 32.5), ('Oea', 13.1, 32.7), ('Takape', 10.0, 34.0), ('Melita', 14.4, 35.9), ('Tharros', 8.7, 39.9), ('Saguntum', -0.5, 39.6), ('Olisipo', -9.0, 38.8), ('Tyros', 35.4, 33.3), ('Byblos', 35.8, 34.2)],
    'egyptian': [('Bubastis', 32.0, 30.3), ('Pelusion', 32.7, 30.9), ('Hermopolis', 30.4, 28.4), ('Abydos', 31.0, 26.9), ('Ammonion', 25.5, 29.2), ('Paraitonion', 27.2, 31.1), ('Gaza', 34.6, 31.5), ('Berenike', 33.6, 27.6), ('Oasis Maior', 28.5, 27.2)],
    'gallic': [('Gergovia', 2.9, 45.9), ('Avaricum', 2.2, 47.1), ('Genava', 6.0, 46.0), ('Burdigala', -0.5, 44.8), ('Tolosa', 1.5, 43.6), ('Nemausus', 4.1, 43.9), ('Vesontio', 6.0, 47.3), ('Samarobriva', 2.4, 49.9), ('Durocortorum', 4.2, 49.4), ('Condate', -1.6, 48.1),
               ('Lugdunum', 5.4, 45.6), ('Divodurum', 6.2, 49.2), ('Londinion', -0.2, 51.6), ('Numantia', -2.4, 41.7), ('Toletum', -4.0, 39.8), ('Bracara', -8.2, 41.5), ('Gordion', 31.9, 39.6), ('Ankyra', 33.6, 39.9), ('Limonum', 0.3, 46.5)],
    'germanic': [('Treva', 10.2, 53.6), ('Idistaviso', 9.2, 52.3), ('Aliso', 7.6, 51.6), ('Eburodunum', 16.6, 49.3), ('Rugium', 15.4, 53.8), ('Siatutanda', 7.4, 53.1), ('Locoritum', 10.4, 49.7), ('Lupfurdum', 12.6, 51.2), ('Navalia', 6.2, 52.2), ('Ascaucalis', 18.6, 53.1), ('Vindobona', 16.0, 48.4),
                 ('Carrodunum', 20.0, 50.2), ('Semnonum', 13.5, 52.6)],
    'illyrian': [('Rhizon', 18.5, 42.8), ('Daorson', 17.7, 43.3), ('Iader', 15.4, 44.2), ('Nesactium', 13.95, 45.1), ('Sirmium', 19.4, 45.2), ('Emona', 14.6, 46.0), ('Bylazora', 21.6, 41.8), ('Ulpiana', 21.2, 42.7), ('Byllis', 19.9, 40.5), ('Naissos', 21.9, 43.4), ('Aquincum', 18.7, 47.4)],
    'thracian': [('Kabyle', 26.6, 42.5), ('Serdika', 23.3, 42.7), ('Bizye', 27.8, 41.7), ('Ainos', 26.3, 40.9), ('Argidava', 21.8, 45.2), ('Piroboridava', 27.3, 46.2), ('Napoka', 23.5, 46.9), ('Odessos', 27.7, 43.2), ('Drobeta', 22.5, 44.5), ('Novae', 25.4, 43.5), ('Porolissum', 22.6, 47.4)],
    'scythian': [('Olbia', 32.0, 46.8), ('Kamianka', 34.6, 47.4), ('Pantikapaion', 36.2, 45.3), ('Tyras', 30.0, 46.4), ('Amadoka', 30.9, 49.2), ('Metropolis', 36.4, 48.6), ('Naubaris', 37.6, 47.6), ('Exopolis', 41.2, 50.2), ('Serimon', 33.0, 51.6), ('Azagarion', 36.8, 51.2), ('Gorgippia', 38.2, 45.0)],
}
VOLCANOES = [('vesuvius', 14.42, 41.02, 122, 190, 24), ('aetna', 14.72, 37.9, 182, 290, 30)]          # height, radius at the foot, radius of the crater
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


def build(path):
    raw = land_mask(path)
    n1 = noise(1, 60)
    coast = ((nd.distance_transform_edt(raw) - nd.distance_transform_edt(~raw)) * FINE).astype(np.float32)
    ragged = nd.zoom(noise(70, 34), K, order=1)
    for lon, lat, r in FILL:
        coast = np.maximum(coast, np.minimum(r * (1.08 + 0.13 * ragged) - grid(lon, lat, SHAPE, FINE), r * 0.9))
    lab, k = nd.label(coast > 0)
    size = nd.sum_labels(np.ones_like(lab, np.uint8), lab, np.arange(k + 1)) * FINE * FINE
    rocks = (lab > 0) & (size[lab] < 9000)                                  # rocks of a few blocks are left out
    solid = (coast > 0) & ~rocks
    coast = ((nd.distance_transform_edt(solid) - nd.distance_transform_edt(~solid)) * FINE).astype(np.float32)
    coast = down(coast)
    # rivers and lakes
    im = Image.new('L', SHAPE[::-1], 0)
    dr = ImageDraw.Draw(im)
    river = np.full(SHAPE, 1e9, np.float32)
    for name, wide, course in RIVERS:
        pts = np.array([(float(fx(a)), float(fz(b))) for a, b in course])
        fine = np.concatenate([np.linspace(pts[i], pts[i + 1], 60, endpoint=False) for i in range(len(pts) - 1)] + [pts[-1:]])
        fine = nd.gaussian_filter1d(fine, 20, axis=0, mode='nearest')
        rng = np.random.default_rng(len(name) * 31 + int(wide * 7 + pts[0, 0]))
        side = nd.gaussian_filter1d(rng.normal(size=len(fine)), 7) * 70 / FINE
        t = np.gradient(fine, axis=0)
        t /= np.maximum(1e-6, np.hypot(t[:, 0], t[:, 1]))[:, None]
        ends = np.minimum(np.arange(len(fine)), np.arange(len(fine))[::-1])
        fine = fine + np.stack([-t[:, 1], t[:, 0]], 1) * side[:, None] * np.minimum(1, ends / 24)[:, None]
        im = Image.new('L', SHAPE[::-1], 0)
        ImageDraw.Draw(im).line([tuple(q) for q in fine], fill=255, width=1)
        river = np.minimum(river, nd.distance_transform_edt(np.asarray(im) == 0).astype(np.float32) * FINE - wide / 2)
    n2 = noise(20, 24)
    river = down(river)
    yy, xx = np.ogrid[:H, :W]
    for lon, lat, a, b in LAKES:
        q = np.hypot(((xx + 0.5) * PX - bx(lon)) / a, ((yy + 0.5) * PX - bz(lat)) / b)
        river = np.minimum(river, (q - 1) * min(a, b) + 6 * n1)
    # heights
    m = np.zeros((H, W), np.float32)
    for (height, wide), course in MOUNTAINS:
        dist = near([course], 6 * wide) * (1 + 0.22 * n1)
        m = np.maximum(m, height * np.exp(-(dist / wide) ** 2) * (1 + 0.24 * n2 + 0.12 * n1))
    hills = 4 + 6 * np.clip(n1 + 0.5 * n2, -0.6, 3) + 4 * np.clip(noise(40, 150, 4), 0, 3)
    high = np.maximum(0, hills + m)
    high = np.minimum(high, 1 + np.maximum(0, river - 10) * 0.16 + np.maximum(0, river - 90) * 0.55)           # its valley
    rough = np.ones((H, W), np.float32)
    for _, _, _, lon, lat, rank in TOWNS:                                   # level land for the towns
        r = 215 if rank == 3 else 140
        f = smooth((grid(lon, lat) - r) / 230)
        high = high * f + np.minimum(high, 5 + 1.2 * np.clip(n1, -1, 2)) * (1 - f)
        rough = np.minimum(rough, f)
    villages = settle(coast, river, high, rough)
    # climate
    lat = np.interp(1 - (np.arange(H) + 0.5) / H, CY, TY)[:, None] + 0.5 * noise(40, 150, 4)
    lon = np.interp((np.arange(W) + 0.5) / W, CX, TX)[None, :] + 0.6 * n1
    warm = np.clip((54 - lat) / 26, 0, 1)
    wet = 0.62 - 0.55 * np.clip((36.5 - lat) / 4.5, 0, 1) - 0.36 * np.clip((lon - 27) / 6, 0, 1) * np.clip((lat - 43) / 3, 0, 1) + 0.2 * np.clip((lat - 45) / 4, 0, 1) * np.clip((22 - lon) / 8, 0, 1)
    wet += 0.35 * np.exp(-((np.hypot(lon - 6.8, (lat - 36.9) * 1.6)) / 3.2) ** 2) - 0.12 * np.clip((lon - 34) / 5, 0, 1) * (lat < 41)
    nile = near([c for n, w, c in RIVERS if n == 'nil'], 2000)
    wet = np.maximum(wet, 0.62 * np.exp(-(nile / 150) ** 2)) + 0.06 * n1
    return dict(coast=coast, high=high, river=river, warm=warm, wet=np.clip(wet, 0, 1), rough=rough, n=n2, villages=villages)


ORIGIN = (int(round(float(bx(12.62)))), int(round(float(bz(41.95)))))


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
         'volcanoes': [dict(id=i, x=at(a, b)[0], z=at(a, b)[1], height=h, radius=r, crater=c) for i, a, b, h, r, c in VOLCANOES]}
    json.dump(d, open(f'{out}/places.json', 'w'), indent=1, ensure_ascii=False)


def settle(coast, river, high, rough):
    """Puts every village on the nearest dry and fairly even ground, clear of the towns and of each other, and evens out its land a little. Returns [(name, people, column, row)]."""
    even = nd.maximum_filter(high, 17) - nd.minimum_filter(high, 17)
    dry = nd.minimum_filter(np.minimum(coast - 6, river), 21)
    taken = [(float(bx(a)) / PX, float(bz(b)) / PX, 345 if r == 3 else 235) for _, _, _, a, b, r in TOWNS] + [(float(bx(a)) / PX, float(bz(b)) / PX, r + 90) for _, a, b, _, r, _ in VOLCANOES]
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
            f = smooth((d - 75) / 130)
            level = float(high[row - 7:row + 8, col - 7:col + 8].mean())
            if coast[row, col] < 190:                                           # by the sea no village stands on a cliff
                level = min(level, 3 + 0.12 * float(coast[row, col]))
            high[:] = high * f + (0.9 * level + 0.1 * high) * (1 - f)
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
