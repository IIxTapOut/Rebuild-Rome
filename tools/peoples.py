#!/usr/bin/env python3
"""Faces, hair and clothes of the peoples: soldiers, merchants, robbers (docs/systeme/volksmodelle.md).

    python3 tools/peoples.py [--sheet preview.png]

Writes src/main/resources/assets/rebuildrome/textures/entity/people/<people>_<n>.png (128×64, layout of client/people/PersonModel:
the townsman's plus beard, long hair, knot, cap, tip and ears). Everything is drawn here, nothing is copied.
"""
import os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import townsfolk as t
from townsfolk import Skin, SKINS, HAIR, GREY, WOOL, GOLD, LEATHER, shade, mixc, person, tunic

OUT = os.path.join(t.ROOT, "textures/entity/people")
FAIR = [(214, 176, 104), (196, 142, 72), (168, 92, 46), (222, 194, 132), (186, 112, 58), (142, 88, 48)]
PALE = [(244, 204, 172), (238, 194, 158), (232, 184, 146)]
WOAD, INK = (52, 92, 140), (46, 52, 74)
SIDES = ("front", "back", "left", "right")


def boxes():
    b = t.boxes(False)
    b.update(beard=(96, 8, 8, 5, 1), mane=(96, 16, 8, 7, 2), knot=(96, 0, 4, 4, 3), cap=(96, 28, 5, 5, 5), tip=(96, 40, 3, 3, 3), ears=(116, 0, 2, 3, 1))
    return b


# ------------------------------------------------------------------ hair


def beard(s, b, hair, rows, moustache=True, curls=False):
    """A beard that stands out from the chin. rows 1 short … 5 long."""
    r = s.r
    shape = [(0, 1, 6, 7), range(8), range(1, 7), range(2, 6), (3, 4)]
    for y in range(rows):
        for x in shape[y]:
            k = r.uniform(0.80, 1.12) * (1.0 - 0.05 * y) * ((1.12 if (x + y) % 2 else 0.84) if curls else 1)
            s.put(b["beard"], "front", x, y, shade(hair, k))
            s.put(b["beard"], "back", x, y, shade(hair, 0.7))
        for side in ("left", "right"):
            if y < 2:
                s.put(b["beard"], side, 0, y, shade(hair, r.uniform(0.75, 1)))
    for x in range(8):
        if rows > 1:
            s.put(b["beard"], "bottom", x, 0, shade(hair, 0.7))
            s.put(b["beard"], "top", x, 0, shade(hair, 0.95)) if x in (0, 1, 6, 7) else None
    if moustache:
        lip(s, b, hair)


def lip(s, b, hair, droop=False):
    """Moustache; the Gauls' hangs down over the corners of the mouth."""
    for x in (2, 3, 4, 5):
        s.put(b["head"], "front", x, 5 if x in (2, 5) else 6, shade(hair, s.r.uniform(0.9, 1.1)))
    if droop:
        for x in (1, 6):
            s.put(b["hat"], "front", x, 6, shade(hair, 1.05)); s.put(b["hat"], "front", x, 7, shade(hair, 0.92))
        for x in (2, 5):
            s.put(b["hat"], "front", x, 5, shade(hair, 1.0)); s.put(b["hat"], "front", x, 6, shade(hair, 1.1))


def mane(s, b, hair, rows, braid=False):
    """Hair down to the shoulders or farther."""
    r = s.r
    for y in range(8):
        for x in range(8):
            for box in ("head", "hat"):
                s.put(b[box], "back", x, y, shade(hair, r.uniform(0.82, 1.08)))
                for side in ("left", "right"):
                    front = x if side == "left" else 7 - x
                    if front > 3 or y < 3 and front > 0:
                        s.put(b[box], side, x, y, shade(hair, r.uniform(0.84, 1.1)))
    for y in range(rows):
        for x in range(8):
            if y == rows - 1 and r.random() < 0.4:
                continue
            s.put(b["mane"], "back", x, y, shade(hair, r.uniform(0.80, 1.06) * (1 - 0.03 * y)))
            s.put(b["mane"], "front", x, y, shade(hair, 0.7))
        for side in ("left", "right"):
            for x in range(2):
                s.put(b["mane"], side, x, y, shade(hair, r.uniform(0.8, 1)))
    if braid:                                                              # a plait in front of each ear
        for y in range(3, 8):
            s.put(b["hat"], "left", 1, y, shade(hair, 1.15 if y % 2 else 0.8)); s.put(b["hat"], "right", 6, y, shade(hair, 1.15 if y % 2 else 0.8))


# ------------------------------------------------------------------ cloth and skin


def paint(s, box, pattern, sides=SIDES, y0=0, y1=99, k=0.05):
    for side in sides:
        ox, oy, w, h = s.face(box, side)
        for y in range(max(0, y0), min(h, y1 + 1)):
            for x in range(w):
                c = pattern(side, x, y)
                if c:
                    s.px[ox + x, oy + y] = shade(c, 1 + s.r.uniform(-k, k))


def checks(a, b_, c):
    """Celtic checks: crossing stripes of two colours on a ground."""
    def f(side, x, y):
        v, h = x % 4 == 1, y % 4 == 2
        return mixc(b_, c, 0.5) if v and h else b_ if v else c if h else mixc(a, (0, 0, 0), 0.08) if (x + y) % 2 else a
    return f


def zigzag(a, b_, step=4, on=None):
    return lambda side, x, y: b_ if (y + abs((x % 4) - 2)) % step == 0 else a if on is None or on(side, x, y) else None


def stripes(a, b_, every=3):
    return lambda side, x, y: b_ if y % every == 0 else a


def fur(s, b, colour, box="drape", rows=5):
    def f(side, x, y):
        if side == "bottom" or side in ("front", "back") and y > rows - (x * 7 + y) % 3:
            return None
        return mixc(colour, (30, 22, 16), 0.45 * ((x * 5 + y * 3) % 4 == 0))
    s.fill(b[box], f, noise=0.13)
    for arm in ("rsleeve", "lsleeve"):
        s.fill(b[arm], lambda side, x, y: colour if y < 3 - (x % 2) and side != "bottom" else None, noise=0.15)


def ink(s, b, colour, chest=True):
    """Painted or tattooed spirals and bars."""
    spiral = [(1, 2), (2, 2), (3, 2), (3, 3), (3, 4), (2, 4), (1, 4), (1, 3), (2, 6), (5, 5), (6, 5), (6, 6), (6, 7), (5, 7), (4, 7), (4, 6), (4, 9), (2, 9)]
    if chest:
        for x, y in spiral:
            s.put(b["body"], "front", x, y, mixc(colour, (240, 200, 170), 0.12) + (255,))
            s.put(b["body"], "back", 7 - x, y, mixc(colour, (240, 200, 170), 0.12) + (255,))
    for arm in ("rarm", "larm"):
        for side in SIDES:
            for x in range(4):
                for y in (5, 8):
                    if (x + y) % 2 or y == 5:
                        s.put(b[arm], side, x, y + (x % 2 if y == 5 else 0), mixc(colour, (240, 200, 170), 0.15) + (255,))
    s.put(b["head"], "front", 1, 6, mixc(colour, (240, 200, 170), 0.2) + (255,)); s.put(b["head"], "front", 6, 6, mixc(colour, (240, 200, 170), 0.2) + (255,))


def muscles(s, b, skin):
    for x, y, k in ((3, 3, .88), (4, 3, .88), (1, 4, .9), (2, 4, .88), (5, 4, .88), (6, 4, .9), (3, 6, .9), (4, 6, .92), (2, 8, .92), (5, 8, .92), (3, 9, .88), (4, 9, .9), (2, 1, 1.05), (5, 1, 1.05)):
        s.put(b["body"], "front", x, y, shade(skin, k))


def trousers(s, b, pattern, wraps=None, low=9):
    for leg in ("rleg", "lleg"):
        paint(s, b[leg], pattern, y1=low)
        s.fill(b[leg], pattern("front", 0, 0), 0, 0, sides=("top",))
        if wraps:                                                          # bands about the shins
            for y in range(6, low + 1):
                s.edge(b[leg], y, shade(wraps, 1.0 if y % 2 else 0.78))


def shoes(s, b, colour=LEATHER, high=9, straps=False, toes=False):
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], colour, high, 11, noise=0.06)
        s.fill(b[leg], shade(colour, 0.7), sides=("bottom",))
        if straps:
            for y in range(max(5, high - 3), high):
                if y % 2:
                    s.edge(b[leg], y, mixc(colour, (60, 36, 20), 0.2))
            for y in range(high, 11):
                s.put(b[leg], "front", 1 if y % 2 else 2, y, shade(colour, 0.6))
        if toes:
            s.put(b[leg], "front", 1, 11, shade((214, 160, 120), 1)); s.put(b[leg], "front", 2, 11, shade((214, 160, 120), 0.94))


def torc(s, b, colour=GOLD):
    for x in (1, 2, 5, 6):
        s.put(b["body"], "front", x, 0, shade(colour, 1.08))
    s.put(b["body"], "front", 2, 1, shade(colour, 1.15)); s.put(b["body"], "front", 5, 1, shade(colour, 1.0))


def rim(s, b, y, a, c, skirt=True):
    """Woven border: meander-like, two colours."""
    for box in (("skirt",) if skirt else ("body", "coat")):
        for side in SIDES:
            ox, oy, w, h = s.face(b[box], side)
            for x in range(w):
                s.px[ox + x, oy + y] = shade(a if x % 3 else c, s.r.uniform(0.95, 1.05))
                if skirt and y > 0:
                    s.px[ox + x, oy + y - 1] = shade(a if x % 3 == 1 else c, s.r.uniform(0.95, 1.05))


def cap(s, b, colour, point=True, flaps=False, band=None):
    """Felt cap over the hair; with a point (Phrygian, Scythian) or as a low cone."""
    def f(side, x, y):
        if side == "bottom":
            return None
        low = 2 if side == "front" else 3
        if flaps and side in ("left", "right") and (x if side == "left" else 7 - x) in (1, 2, 3):
            low = 7
        if flaps and side == "back":
            low = 7
        return colour if side == "top" or y <= low else None
    for y in range(8):
        for side in SIDES:
            for x in range(8):
                s.put(b["hat"], side, x, y, t.CLEAR)
    s.fill(b["hat"], f, noise=0.06)
    s.fill(b["cap"], colour, noise=0.06, dark=0.05)
    if point:
        s.fill(b["tip"], shade(colour, 1.05), noise=0.06)
    if band:
        for side in SIDES:
            for x in range(8):
                s.put(b["hat"], side, x, 2, shade(band if x % 2 else mixc(band, (255, 255, 255), 0.35), 1))


def fox(s, b):
    """Alopekis: the skin of a fox with its ears, tail down the neck."""
    c = (190, 104, 50)
    cap(s, b, c, point=False, flaps=True)
    s.fill(b["cap"], lambda side, x, y: None)
    for y in range(5):
        for x in range(5):
            for side in SIDES + ("top", "bottom"):
                s.put(b["cap"], side, x, y, t.CLEAR)
    s.fill(b["hat"], lambda side, x, y: (236, 220, 196) if side in ("left", "right") and y > 5 and (x if side == "left" else 7 - x) in (1, 2, 3) or side == "front" and y == 2 and x in (3, 4) else
           c if side == "top" or side != "bottom" and (y <= 1 or side == "back" or side in ("left", "right") and (y <= 3 or (x if side == "left" else 7 - x) in (1, 2, 3))) else None, noise=0.10)
    s.fill(b["ears"], c, noise=0.08)
    s.put(b["ears"], "front", 0, 1, (60, 38, 28)); s.put(b["ears"], "front", 1, 1, (60, 38, 28)); s.put(b["ears"], "front", 0, 2, (236, 220, 196)); s.put(b["ears"], "front", 1, 2, (236, 220, 196))


def eyes(n):
    return [(84, 60, 36), (64, 84, 96), (52, 40, 30), (70, 104, 84), (86, 116, 150)][n % 5]


# ------------------------------------------------------------------ the peoples


def roman(n):
    s = Skin(1000 + n); b = boxes()
    skin, hair = SKINS[[0, 1, 2, 1, 3, 0, 2, 1][n]], [HAIR[1], HAIR[0], HAIR[3], HAIR[2], HAIR[3], HAIR[4], GREY[2], HAIR[0]][n]
    person(s, b, skin, hair, eyes(n % 3), beard=1 if n in (3, 6) else 0, old=n == 6)
    if n in (1, 4):                                                        # three days old
        for x in range(1, 7):
            s.put(b["head"], "front", x, 7, mixc(skin, hair, 0.35) + (255,))
    c = WOOL[["rot", "rot", "natur", "krapp", "rot", "weiss", "rot", "krapp"][n]]
    shoes(s, b, LEATHER, 9, straps=True, toes=True)
    tunic(s, b, c, trim=None if n % 2 else shade(c, 0.7), sleeve=5, knee=6)
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], skin, 7, 8)
        s.edge(b[leg], 7, mixc(LEATHER, (60, 36, 20), 0.2))
    scarf = WOOL[["natur", "ocker", "rot", "weiss", "braun", "rot", "natur", "grau"][n]]                        # focale against the edge of the armour
    s.fill(b["drape"], lambda side, x, y: scarf if side == "top" or side == "front" and (y == 0 and 1 < x < 6 or y == 1 and x in (3, 4)) or side == "back" and y == 0 else None, folds=0.1)
    if n == 6:                                                             # old scar
        for y in (2, 3, 4, 5):
            s.put(b["head"], "front", 6, y, shade((206, 128, 108), 1)) if y != 4 else None
    return s.im


def greek(n):
    s = Skin(1100 + n); b = boxes()
    skin, hair = SKINS[[1, 2, 0, 2, 3, 1, 2, 0][n]], [HAIR[3], HAIR[0], HAIR[1], HAIR[3], HAIR[3], HAIR[2], GREY[2], HAIR[0]][n]
    person(s, b, skin, hair, eyes(n % 3), beard=2 if n not in (2, 5) else 0, old=n == 6)
    for side in ("left", "right", "back"):                                 # curls
        for x in range(8):
            for y in range(6):
                if (x + y) % 2 and s.px[s.face(b["hat"], side)[0] + x, s.face(b["hat"], side)[1] + y][3]:
                    s.put(b["hat"], side, x, y, shade(hair, 1.3))
    if n not in (2, 5):
        beard(s, b, hair, 2 + (n in (0, 3, 6)), moustache=n % 2 == 0, curls=True)
    if n in (1, 3, 7):
        mane(s, b, hair, 3)
    c = WOOL[["weiss", "krapp", "blau", "weiss", "rot", "waid", "natur", "safran"][n]]
    shoes(s, b, LEATHER, 10, straps=True, toes=True)
    trim = [WOOL["blau"], WOOL["weiss"], WOOL["weiss"], WOOL["rot"], GOLD, WOOL["natur"], WOOL["violett"], WOOL["rot"]][n]
    tunic(s, b, c, trim=trim, sleeve=3, knee=5)
    rim(s, b, 5, trim, c)
    if n in (1, 4, 7):                                                     # exomis: the right shoulder bare
        s.fill(b["rarm"], skin, noise=0.022, dark=0.05)
        for side in ("front", "back"):
            for y in range(6):
                for x in range(8):
                    k = x if side == "front" else 7 - x
                    if k < 4 - y * 0.7:
                        s.put(b["body"], side, x, y, shade(skin, s.r.uniform(0.96, 1.02)))
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], skin, 6, 7, dark=0.04)
    if n == 5:                                                             # fillet
        for side in SIDES:
            for x in range(8):
                s.put(b["hat"], side, x, 2, shade(WOOL["rot"], 1.05))
    return s.im


def gallic(n):
    s = Skin(1200 + n); b = boxes()
    skin, hair = PALE[n % 3], FAIR[[0, 2, 3, 1, 4, 0, 2, 5][n]]
    person(s, b, skin, hair, eyes([4, 3, 4, 1, 3, 4, 1, 4][n]))
    mane(s, b, hair, [4, 5, 3, 5, 4, 6, 4, 5][n], braid=n % 3 == 1)
    for x in range(8):                                                     # washed with lime and combed back like a horse's mane
        for y in range(8):
            s.put(b["hat"], "top", x, y, shade(mixc(hair, (240, 226, 190), 0.45 if x in (2, 3, 4, 5) else 0.15), s.r.uniform(0.86, 1.1)))
        s.put(b["hat"], "front", x, 0, shade(mixc(hair, (240, 226, 190), 0.25), 1)); s.put(b["hat"], "front", x, 1, t.CLEAR); s.put(b["hat"], "front", x, 2, t.CLEAR)
        s.put(b["head"], "front", x, 1, shade(skin, 1)); s.put(b["head"], "front", x, 2, shade(skin, 1)) if 1 <= x <= 6 else None
    lip(s, b, hair, droop=True)
    if n in (4, 7):
        beard(s, b, hair, 2)
    grounds = [("gruen", "safran", "rot"), ("blau", "natur", "rot"), ("rost", "gruen", "natur"), ("ocker", "blau", "rot"), ("waid", "natur", "braun"), ("oliv", "safran", "rost"), ("rot", "gruen", "safran"), ("grau", "blau", "natur")]
    g, h, i = (WOOL[k] for k in grounds[n]); g2, h2, i2 = (WOOL[k] for k in grounds[(n + 3) % 8])
    if n in (1, 4, 6):                                                     # into battle bare-chested, painted with woad
        muscles(s, b, skin); ink(s, b, WOAD, chest=n != 4)
        s.edge(b["body"], 10, LEATHER); s.edge(b["body"], 11, shade(LEATHER, 0.8)); s.put(b["body"], "front", 3, 10, shade(GOLD, 1)); s.put(b["body"], "front", 4, 10, shade(GOLD, 0.9))
    else:
        tunic(s, b, g, trim=i, sleeve=9, knee=5)
        paint(s, b["body"], checks(g, h, i)); paint(s, b["skirt"], checks(g, h, i), y1=4)
        for arm in ("rarm", "larm"):
            paint(s, b[arm], checks(g, h, i), y1=8)
        s.edge(b["coat"], 9, LEATHER)
        s.fill(b["coat"], lambda *a: None)
    trousers(s, b, checks(g2, h2, i2), low=9)
    shoes(s, b, (92, 60, 38), 10)
    torc(s, b)
    return s.im


def germanic(n):
    s = Skin(1300 + n); b = boxes()
    skin, hair = PALE[(n + 1) % 3], FAIR[[3, 0, 2, 3, 1, 0, 4, 5][n]]
    person(s, b, skin, hair, eyes([4, 4, 3, 1, 4, 4, 3, 1][n]), beard=2)
    beard(s, b, hair, [4, 3, 5, 3, 4, 5, 3, 4][n])
    if n % 2 == 0:                                                         # the knot of the Suebi at the temple
        for y in range(8):
            for x in range(8):
                for side in ("left", "right"):
                    s.put(b["hat"], side, x, y, shade(hair, s.r.uniform(0.82, 1.1) * (0.8 if (x + y) % 3 == 0 else 1)) if y < 4 else t.CLEAR)
        s.fill(b["knot"], lambda side, x, y: hair if (x + y) % 2 else shade(hair, 0.78), noise=0.08)
    else:
        mane(s, b, hair, [0, 5, 0, 6, 0, 7, 0, 5][n], braid=n in (3, 7))
    c = WOOL[["braun", "oliv", "grau", "gruen", "natur", "braun", "waid", "grau"][n]]
    if n in (0, 2, 5):
        muscles(s, b, skin)
        s.edge(b["body"], 10, LEATHER); s.edge(b["body"], 11, shade(LEATHER, 0.8))
    else:
        tunic(s, b, c, trim=shade(c, 0.7), sleeve=9, knee=4)
    if n in (0, 1, 2, 4, 7):
        fur(s, b, [(96, 70, 48), (78, 60, 46), (120, 96, 70), (0, 0, 0), (66, 52, 42), 0, 0, (110, 84, 58)][n], rows=[5, 4, 6, 0, 5, 0, 0, 4][n])
    p = WOOL[["oliv", "braun", "braun", "grau", "braun", "grau", "oliv", "braun"][n]]
    trousers(s, b, lambda side, x, y: shade(p, 0.88 if (x + y) % 3 == 0 else 0.96)[:3], wraps=[(150, 132, 104), None, (128, 108, 84), (150, 132, 104), None, (128, 108, 84), (110, 90, 66), None][n], low=9)
    shoes(s, b, (84, 58, 38), 10)
    return s.im


def thracian(n):
    s = Skin(1400 + n); b = boxes()
    skin, hair = SKINS[[0, 1, 0, 2, 1, 0, 1, 2][n]], [FAIR[2], FAIR[5], FAIR[2], HAIR[2], FAIR[4], HAIR[4], FAIR[2], HAIR[1]][n]
    person(s, b, skin, hair, eyes([3, 1, 4, 0, 3, 1, 4, 2][n]), beard=2 if n % 2 else 0)
    beard(s, b, hair, [4, 2, 5, 3, 2, 4, 3, 2][n]) if n != 4 else lip(s, b, hair, droop=True)
    if n in (0, 3, 6):
        fox(s, b)
    elif n in (1, 5):
        cap(s, b, WOOL[["rot", "natur"][n == 5]], point=True, flaps=True, band=WOOL["safran"])
    else:
        mane(s, b, hair, 3)
    a, c = [("natur", "rot"), ("rost", "natur"), ("weiss", "blau"), ("safran", "braun"), ("krapp", "safran"), ("natur", "gruen"), ("braun", "natur"), ("blau", "safran")][n]
    a, c = WOOL[a], WOOL[c]
    tunic(s, b, a, trim=c, sleeve=4, knee=5)
    paint(s, b["skirt"], zigzag(a, c, 3), y0=1, y1=4)
    paint(s, b["body"], lambda side, x, y: (c if (x + y) % 2 else a) if y in (2, 5) else None)
    for arm in ("rarm", "larm"):
        s.fill(b[arm], skin, 5, 11, noise=0.02)
    ink(s, b, INK, chest=False)
    # high boots with flaps of fawn skin
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], skin, 5, 6)
        s.fill(b[leg], (150, 104, 64), 7, 11, noise=0.07)
        for side in SIDES:
            for x in range(4):
                s.put(b[leg], side, x, 7, shade((222, 196, 156) if x % 2 else (150, 104, 64), 1)); s.put(b[leg], side, x, 6, shade((222, 196, 156), 0.95)) if x % 2 == 0 else None
    return s.im


def scythian(n):
    s = Skin(1500 + n); b = boxes()
    skin, hair = SKINS[[1, 0, 2, 1, 2, 0, 1, 2][n]], [HAIR[2], FAIR[5], HAIR[1], FAIR[1], HAIR[0], FAIR[4], HAIR[3], HAIR[2]][n]
    person(s, b, skin, hair, eyes([0, 1, 2, 4, 0, 3, 2, 1][n]), beard=2)
    beard(s, b, hair, [4, 3, 4, 5, 3, 4, 2, 5][n])
    mane(s, b, hair, [5, 6, 4, 6, 5, 6, 4, 6][n])
    felt = WOOL[["braun", "ocker", "rot", "natur", "grau", "krapp", "oliv", "rost"][n]]
    if n != 6:
        keep = [[s.px[s.face(b["hat"], "back")[0] + x, s.face(b["hat"], "back")[1] + y] for x in range(8)] for y in range(8)]
        cap(s, b, felt, point=True, flaps=True, band=GOLD if n in (0, 3, 5) else WOOL["natur"])
    a, c = [("rot", "safran"), ("blau", "rot"), ("ocker", "braun"), ("gruen", "natur"), ("krapp", "blau"), ("natur", "rot"), ("rost", "waid"), ("waid", "safran")][n]
    a, c = WOOL[a], WOOL[c]
    tunic(s, b, a, trim=c, sleeve=10, knee=6)
    for y in range(9):                                                     # kaftan crossed over the chest, fur or braid along the edge
        x = min(7, 2 + y // 2)
        s.put(b["body"], "front", x, y, shade(c, 1.05)); s.put(b["body"], "front", max(0, x - 1), y, shade(c, 0.85))
    for y in range(7):
        s.put(b["skirt"], "front", 6, y, shade(c, 1)); s.put(b["skirt"], "front", 5, y, shade(c, 0.85))
    for arm in ("rarm", "larm"):
        paint(s, b[arm], lambda side, x, y: c if y in (3, 9) or y == 6 and x % 2 else None)
    for x in (0, 2, 5, 7):
        s.put(b["coat"], "front", x, 9, shade(GOLD, 1.1))                  # gold plaques on the belt
    trousers(s, b, zigzag(mixc(c, (60, 44, 34), 0.25), a, 3), low=9)
    shoes(s, b, (112, 72, 46), 9)
    s.edge(b["rleg"], 9, WOOL["rot"]); s.edge(b["lleg"], 9, WOOL["rot"])
    return s.im


def illyrian(n):
    s = Skin(1600 + n); b = boxes()
    skin, hair = SKINS[[1, 0, 2, 1, 0, 2, 1, 1][n]], HAIR[[0, 1, 3, 2, 3, 0, 1, 3][n]]
    person(s, b, skin, hair, eyes(n % 4), beard=2 if n % 3 else 1)
    if n % 3:
        beard(s, b, hair, 2 + n % 2)
    if n in (0, 2, 5, 7):                                                  # the round felt cap still worn there today
        cap(s, b, WOOL[["weiss", "", "natur", "", "", "grau", "", "weiss"][n]], point=False)
    else:
        mane(s, b, hair, 2)
    c, d = [("waid", "natur"), ("natur", "rot"), ("braun", "safran"), ("blau", "weiss"), ("natur", "blau"), ("rost", "natur"), ("grau", "waid"), ("weiss", "krapp")][n]
    c, d = WOOL[c], WOOL[d]
    tunic(s, b, c, trim=d, sleeve=7, knee=5)
    paint(s, b["body"], lambda side, x, y: d if side in ("front", "back") and x in (0, 7) and y < 9 else None)
    for side in SIDES:                                                     # fringes along the hem
        ox, oy, w, h = s.face(b["skirt"], side)
        for x in range(w):
            if x % 2:
                s.px[ox + x, oy + 6] = shade(d, 0.9)
    trousers(s, b, stripes(mixc(WOOL["natur"], WOOL["braun"], 0.35), mixc(d, WOOL["braun"], 0.4), 4), wraps=(132, 112, 84) if n % 2 else None, low=9)
    shoes(s, b, (98, 66, 42), 10, straps=True)
    if n in (3, 6):
        ink(s, b, INK, chest=False)
    return s.im


def carthaginian(n):
    s = Skin(1700 + n); b = boxes()
    skin, hair = SKINS[[2, 3, 3, 4, 2, 5, 3, 4][n]], [HAIR[3], HAIR[0], HAIR[3], HAIR[3], HAIR[0], HAIR[3], GREY[2], HAIR[3]][n]
    person(s, b, skin, hair, eyes([2, 0, 2, 2, 0, 2, 2, 0][n]), beard=2 if n != 5 else 0, old=n == 6)
    if n != 5:                                                             # curled beard, the upper lip shaven
        beard(s, b, hair, [4, 3, 4, 3, 5, 0, 5, 3][n], moustache=False, curls=True)
    if n in (0, 4, 6):
        cap(s, b, WOOL[{0: "violett", 4: "rot", 6: "safran"}[n]], point=False, band=GOLD)
    elif n in (3, 5):                                                      # Numidian: many thin plaits
        mane(s, b, hair, 3)
        for side in ("left", "right", "back"):
            for x in range(0, 8, 2):
                for y in range(1, 8):
                    if s.px[s.face(b["hat"], side)[0] + x, s.face(b["hat"], side)[1] + y][3]:
                        s.put(b["hat"], side, x, y, shade(hair, 1.6 if y % 2 else 0.7))
    c, d = [("violett", "safran"), ("natur", "violett"), ("safran", "rot"), ("weiss", "ocker"), ("krapp", "safran"), ("natur", "rost"), ("violett", "weiss"), ("ocker", "blau")][n]
    c, d = WOOL[c], WOOL[d]
    tunic(s, b, c, trim=d, long=n in (0, 6), sleeve=6, knee=6 if n not in (3, 5) else 4, belt=None if n in (3, 5) else mixc(d, LEATHER, 0.3))
    rim(s, b, 10 if n in (0, 6) else 6 if n not in (3, 5) else 4, d, c)
    paint(s, b["body"], lambda side, x, y: d if side in ("front", "back") and x in (3, 4) and y < 9 and (y % 2 or x == 3) else None)
    s.put(b["head"], "left", 4, 6, shade(GOLD, 1.15)); s.put(b["head"], "right", 3, 6, shade(GOLD, 1.15)); s.put(b["hat"], "left", 4, 6, shade(GOLD, 1.15)); s.put(b["hat"], "right", 3, 6, shade(GOLD, 1.15))       # earrings
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], skin, 7, 9)
    shoes(s, b, LEATHER, 10, straps=True, toes=True)
    return s.im


def egyptian(n):
    s = Skin(1800 + n); b = boxes()
    skin, hair = [(176, 116, 76), (160, 102, 66), (146, 92, 60), (122, 80, 54), (168, 110, 72), (100, 66, 46), (156, 100, 64), (172, 114, 74)][n], (26, 22, 24)
    person(s, b, skin, hair, eyes([2, 0, 2, 2, 0, 2, 2, 0][n]))
    linen, gold, blue = (238, 232, 216), (214, 170, 70), (52, 92, 150)
    H = b["head"]
    for x, y in ((0, 4), (7, 4)):                                          # kohl about the eyes
        s.put(H, "front", x, y, (30, 26, 30, 255))
    for x in (1, 2, 5, 6):
        s.put(H, "front", x, 3, (34, 28, 32, 255))
    for side in SIDES + ("top",):
        for x in range(8):
            for y in range(8):
                s.put(b["hat"], side, x, y, t.CLEAR)
    if n in (0, 3, 6):                                                     # striped headcloth falling on the shoulders
        k, m = [(linen, blue), 0, 0, (linen, WOOL["rot"]), 0, 0, (gold, blue)][n]
        s.fill(b["hat"], lambda side, x, y: None if side == "bottom" or side == "front" and (y > 1 and 0 < x < 7) else (m if (y if side != "top" else x) % 2 else k), noise=0.03)
        s.fill(b["mane"], lambda side, x, y: (m if y % 2 else k) if y < 5 else None, noise=0.03)
        for side in ("left", "right"):
            for x in range(8):
                for y in range(8):
                    if (x if side == "left" else 7 - x) < 1:
                        s.put(b["hat"], side, x, y, t.CLEAR)
    elif n in (1, 5):                                                      # cropped wig with a fillet
        s.fill(b["hat"], lambda side, x, y: None if side == "bottom" or side == "front" and (y > 1 and 0 < x < 7) or side in ("left", "right") and y > 6 else (hair if (x + y) % 2 else (48, 40, 44)), noise=0.04)
        for side in SIDES:
            for x in range(8):
                s.put(b["hat"], side, x, 2 if side != "front" else 1, shade(gold if n == 1 else blue, 1.05))
    else:                                                                  # shaven
        for side in ("left", "right", "back", "top"):
            for x in range(8):
                for y in range(8 if side != "top" else 8):
                    if side == "top" or y < 6:
                        s.put(H, side, x, y, shade(mixc(skin, hair, 0.12), s.r.uniform(0.97, 1.03)))
        for x in range(8):
            for y in range(3):
                s.put(H, "front", x, y, shade(skin, s.r.uniform(0.97, 1.02)))
    if n in (2, 7):
        tunic(s, b, linen, trim=shade(linen, 0.85), sleeve=4, knee=6, belt=blue)
    else:
        muscles(s, b, skin)
        s.fill(b["skirt"], lambda side, x, y: linen if (x % 2) else shade(linen, 0.84)[:3], 0, 6, sides=SIDES + ("top",), dark=0.08)
        for leg in ("rleg", "lleg"):
            s.fill(b[leg], shade(linen, 0.72), 0, 5)
        sash = [blue, WOOL["rot"], 0, gold, WOOL["gruen"], WOOL["rot"], blue, 0][n]
        s.edge(b["body"], 11, sash)
        s.edge(b["skirt"], 0, sash)
        for y in range(8):
            s.put(b["skirt"], "front", 4, y, shade(sash, 1.0 if y % 2 else 0.8)); s.put(b["skirt"], "front", 3, y, shade(sash, 0.9))
    if n in (0, 1, 4, 6):                                                  # broad collar
        for y in range(3):
            for x in range(8):
                if y < 2 or 1 <= x <= 6:
                    s.put(b["body"], "front", x, y, shade([gold, blue, (180, 70, 50)][(x + y) % 3] if y != 1 else gold, 1)); s.put(b["body"], "back", x, y, shade(gold if y % 2 else blue, 0.95)) if y < 2 else None
    for arm in ("rarm", "larm"):
        if n % 2 == 0:
            s.edge(b[arm], 3, gold); s.edge(b[arm], 9, gold)
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], skin, 7, 10)
    shoes(s, b, (176, 140, 92), 11, toes=True)
    return s.im


def bandit(n):
    s = Skin(1900 + n); b = boxes()
    skin, hair = SKINS[[0, 2, 1, 3, 1, 0, 2, 4][n]], [HAIR[0], HAIR[3], FAIR[5], HAIR[3], HAIR[1], FAIR[2], GREY[2], HAIR[3]][n]
    person(s, b, skin, hair, eyes(n % 4), beard=2 if n % 2 else 1, old=n == 6)
    if n in (1, 5, 6):
        beard(s, b, hair, 3)
    rag = [(96, 78, 58), (84, 80, 74), (112, 92, 64), (70, 62, 52), (102, 84, 70), (88, 92, 70), (118, 104, 84), (92, 70, 54)][n]
    if n in (0, 4, 7):                                                     # hood
        s.fill(b["veil"], lambda side, x, y: None if side == "bottom" or side == "front" and (1 <= x <= 6 and y > 1 or y > 8) else shade(rag, 0.72)[:3], folds=0.12, noise=0.07)
    elif n in (2, 3):                                                      # cloth tied about the head
        for side in SIDES:
            for x in range(8):
                for y in (1, 2):
                    s.put(b["hat"], side, x, y, shade(WOOL["rot" if n == 2 else "braun"], s.r.uniform(0.8, 1)))
    if n in (3, 6):                                                        # one eye
        for x, y in ((5, 4), (6, 4), (5, 3), (6, 3), (6, 5)):
            s.put(b["head"], "front", x, y, (36, 28, 24, 255))
        for x, y in ((4, 2), (3, 1), (2, 1), (7, 5)):
            s.put(b["head"], "front", x, y, (48, 36, 28, 255))
    tunic(s, b, rag, trim=shade(rag, 0.7), sleeve=7 if n % 2 else 4, knee=5 + n % 2)
    for k in range(9):                                                     # patches and stains
        x, y = s.r.randrange(8), s.r.randrange(9)
        c = mixc(rag, [(60, 44, 34), (150, 130, 100), (120, 60, 44)][k % 3], 0.5)
        for dx in (0, 1):
            for dy in (0, 1):
                s.put(b["body"], "front" if k % 2 else "back", min(7, x + dx), y + dy, shade(c, 1))
    for side in SIDES:                                                     # torn hem
        ox, oy, w, h = s.face(b["skirt"], side)
        for x in range(w):
            if s.r.random() < 0.45:
                s.px[ox + x, oy + 5 + n % 2] = t.CLEAR
    p = mixc(rag, (70, 58, 46), 0.5)
    trousers(s, b, lambda side, x, y: mixc(p, (40, 32, 26), 0.3) if (x * 3 + y * 5) % 7 == 0 else p, wraps=(120, 104, 82) if n % 3 == 0 else None, low=9)
    shoes(s, b, (76, 52, 36), 10)
    if n in (1, 7):
        fur(s, b, (88, 68, 50), rows=4)
    return s.im


def scaeva(s, b):
    """Marcus Cassius Scaeva: one eye under a patch, stubble, the scar of a spear."""
    skin, hair = SKINS[1], (64, 50, 40)
    person(s, b, skin, hair, (84, 60, 36), beard=1)
    H, F = b["head"], "front"
    for x in range(8):                                                     # going grey
        for y in range(8):
            if s.r.random() < 0.3:
                s.put(b["hat"], "top", x, y, shade(GREY[2], s.r.uniform(0.8, 1.0)))
    black = (30, 22, 18)
    for x, y in ((5, 3), (6, 3), (5, 4), (6, 4), (5, 5), (6, 5)):         # his left eye
        s.put(H, F, x, y, shade(black, s.r.uniform(0.9, 1.2))); s.put(b["hat"], F, x, y, shade(black, s.r.uniform(0.9, 1.3)))
    for x, y in ((7, 3), (4, 2), (3, 2), (2, 1), (1, 1), (0, 0)):         # and its strap
        s.put(b["hat"], F, x, y, shade(black, 1.2))
    for x in range(8):
        s.put(b["hat"], "left", x, 3, shade(black, 1.2)); s.put(b["hat"], "back", x, 3 - x // 4, shade(black, 1.2)); s.put(b["hat"], "right", x, 1 if x < 4 else 0, shade(black, 1.2))
    scar = shade(mixc(skin, (190, 90, 78), 0.55), 1)
    for x, y in ((6, 6), (6, 7), (7, 5)):
        s.put(H, F, x, y, scar)
    return skin, hair


def dentatus(s, b):
    """Lucius Siccius Dentatus: old, grey, short beard, a broken nose, scars in front only."""
    skin, hair = SKINS[2], GREY[2]
    person(s, b, skin, hair, (64, 84, 96), beard=2, old=True)
    H, F = b["head"], "front"
    for x in range(8):                                                     # not all of it is grey yet
        for y in range(8):
            if s.r.random() < 0.35:
                s.put(b["hat"], "top", x, y, shade(HAIR[0], s.r.uniform(1.0, 1.4)))
    scar = shade(mixc(skin, (196, 96, 82), 0.6), 1)
    for x, y in ((1, 2), (1, 3), (1, 5), (5, 1), (6, 2), (4, 4)):
        s.put(H, F, x, y, scar)
    s.put(H, F, 3, 5, shade(skin, 0.78))
    return skin, hair


def soldier(n):
    """The two of them in the streets of Rome (wardrobe SOLDIER of the townspeople): military tunic, broad belt, what they have won on the chest."""
    s = Skin(2300 + n); b = boxes()
    (scaeva if n == 0 else dentatus)(s, b)
    wool = (150, 46, 40) if n == 0 else (222, 208, 178)
    t.sandals(s, b, boots=True)
    tunic(s, b, wool, trim=GOLD if n else shade(wool, 0.7), sleeve=5, knee=6, belt=(92, 54, 34))
    F = "front"
    s.edge(b["coat"], 9, (92, 54, 34)); s.edge(b["coat"], 10, (70, 42, 28))
    for x in (1, 3, 4, 6):                                                 # studs of the belt, straps with metal ends below it
        s.put(b["coat"], F, x, 9, shade(GOLD, 1.1))
    for y in range(1, 5):
        for x in (3, 5):
            s.put(b["skirt"], F, x, y, shade(GOLD if y == 4 else (92, 54, 34), 1.0))
    if n == 0:                                                             # the strap of the shield he no longer has, and a bandaged arm
        for y in range(9):
            s.put(b["coat"], F, min(7, y), y, shade(LEATHER, 0.9)); s.put(b["coat"], "back", max(0, 7 - y), y, shade(LEATHER, 0.9))
        for y in (7, 8, 9):
            s.edge(b["larm"], y, (226, 216, 196) if y != 8 else (204, 192, 170))
    else:                                                                  # nine discs of gold on their straps, two collars, bracelets; a dark cloak
        for y in (2, 4, 6):
            s.edge(b["coat"], y, shade(LEATHER, 0.8), (F,))
            for x in (1, 4, 6):
                s.put(b["coat"], F, x, y, shade(GOLD, 1.18))
        torc(s, b)
        for arm in ("rarm", "larm"):
            s.edge(b[arm], 8, GOLD); s.edge(b[arm], 10, shade(GOLD, 0.8))
        t.cloak(s, b, (74, 60, 52), over="left")
    return s.im


def guard(n):
    """The player's bodyguards: 0 Scaeva, 4 Dentatus; the others are left from before (0-3 shield bearers, 4-7 swordsmen). White wool with a golden border, straps over the arms, bracelets for bravery."""
    s = Skin(2000 + n); b = boxes()
    skin, hair = SKINS[[1, 0, 2, 1, 2, 0, 5, 3][n]], [HAIR[0], FAIR[1], HAIR[3], GREY[2], HAIR[3], FAIR[2], HAIR[3], HAIR[1]][n]
    person(s, b, skin, hair, [(84, 60, 36), (86, 116, 150), (52, 40, 30), (64, 84, 96), (52, 40, 30), (70, 104, 84), (60, 44, 34), (84, 60, 36)][n], beard=1 if n in (2, 5) else 0, old=n == 3, bald=n == 7)
    if n in (0, 4):
        s = Skin(2000 + n)
        skin, hair = (scaeva if n == 0 else dentatus)(s, b)
    H, F = b["head"], "front"
    for x in (1, 6) if n not in (0, 4) else ():                            # firm jaw
        s.put(H, F, x, 7, shade(skin, 0.90)) if n not in (2, 5) else None
    if n == 2:
        beard(s, b, hair, 2)
    if n == 7:
        beard(s, b, hair, 4)
    if n == 3:                                                             # still dark on top
        for x in range(8):
            for y in range(8):
                if s.r.random() < 0.45:
                    s.put(b["hat"], "top", x, y, shade(HAIR[1], s.r.uniform(0.9, 1.1)))
    if n == 6:                                                             # cropped close
        for side in SIDES + ("top",):
            for x in range(8):
                for y in range(8):
                    s.put(b["hat"], side, x, y, t.CLEAR)
    scar = shade(mixc(skin, (190, 90, 78), 0.55), 1)
    for x, y in {3: [(2, 5), (1, 6), (2, 6)], 5: [(6, 5), (6, 6), (5, 7)], 7: [(1, 2), (2, 1), (2, 2)]}.get(n, []):
        s.put(H, F, x, y, scar)
    wool, purple = [(238, 232, 216), (226, 214, 188), (236, 228, 208), (216, 204, 180)][n % 4], (112, 42, 92)
    tunic(s, b, wool, trim=GOLD, sleeve=5, knee=6, clavi=purple, belt=(92, 54, 34))
    rim(s, b, 6, GOLD, purple)
    for x in (2, 3, 4, 5):
        s.put(b["coat"], F, x, 9, shade(GOLD, 1.12 if x in (3, 4) else 0.9)); s.put(b["coat"], F, x, 10, shade(GOLD, 0.8)) if x in (3, 4) else None
    for arm in ("rsleeve", "lsleeve"):                                     # leather straps with golden ends over the shoulder
        s.fill(b[arm], lambda side, x, y: None if side == "bottom" or y > 3 else (LEATHER if x % 2 == 0 else shade(LEATHER, 0.7)[:3]) if y < 3 else GOLD if x % 2 == 0 else None, noise=0.05)
    for arm in ("rarm", "larm"):
        s.edge(b[arm], 8, GOLD); s.edge(b[arm], 10, shade(GOLD, 0.8))
    scarf = purple if n % 2 else (150, 46, 40)
    s.fill(b["drape"], lambda side, x, y: scarf if side == "top" or side == "front" and (y == 0 and 1 < x < 6 or y == 1 and x in (3, 4)) or side == "back" and y == 0 else None, folds=0.1)
    shoes(s, b, (72, 44, 30), 7)
    for leg in ("rleg", "lleg"):
        s.edge(b[leg], 7, GOLD)
        for y in (8, 9, 10):
            s.put(b[leg], F, 1 + y % 2, y, shade((178, 146, 96), 1))
        s.fill(b[leg], shade(wool, 0.7), 0, 6)
    return s.im


def gladiator(n):
    """Men of the arena, from everywhere: loincloth, broad belt, old wounds."""
    s = Skin(2100 + n); b = boxes()
    skin = [SKINS[1], PALE[1], SKINS[5], SKINS[2], SKINS[3], PALE[2], SKINS[0], SKINS[4]][n]
    hair = [HAIR[0], FAIR[2], HAIR[3], HAIR[3], HAIR[1], FAIR[0], HAIR[4], HAIR[3]][n]
    person(s, b, skin, hair, eyes([0, 4, 2, 2, 0, 4, 1, 2][n]), beard=[1, 2, 0, 2, 0, 2, 1, 0][n], bald=n == 4)
    if n in (1, 3, 5):
        beard(s, b, hair, [0, 3, 0, 2, 0, 4][n])
    if n == 5:
        mane(s, b, hair, 4)
    muscles(s, b, skin)
    scar = shade(mixc(skin, (190, 90, 78), 0.5), 1)
    for k in range(5):
        x, y = s.r.randrange(1, 6), s.r.randrange(1, 8)
        for q in range(3):
            s.put(b["body"], "front" if k % 2 else "back", min(7, x + q), min(9, y + q), scar)
    for q in range(3):
        s.put(b["rarm"], "front", q, 6 + q, scar); s.put(b["larm"], "left", q + 1, 4 + q, scar)
    c = WOOL[["rot", "natur", "weiss", "krapp", "ocker", "waid", "rot", "natur"][n]]
    s.fill(b["body"], c, 10, 11, folds=0.1); s.edge(b["body"], 9, (150, 104, 48)); s.edge(b["body"], 10, (120, 80, 40))          # balteus
    for x in (1, 3, 4, 6):
        s.put(b["body"], "front", x, 9, shade(GOLD, 1.1)); s.put(b["body"], "front", x, 10, shade(GOLD, 0.85))
    s.fill(b["skirt"], lambda side, x, y: c if side == "top" or side in ("front", "back") and y < 5 - abs(x - 4) // 2 or side in ("left", "right") and y < 2 else None, folds=0.15, dark=0.1)
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], shade(c, 0.75), 0, 1)
        for y in (5, 7):                                                   # padding below the knee
            s.edge(b[leg], y, (196, 178, 142)); s.edge(b[leg], y + 1, (150, 132, 100))
    for arm in ("rarm", "larm")[: 1 + n % 2]:
        for y in (8, 9):
            s.edge(b[arm], y, shade(LEATHER, 1 if y == 8 else 0.8))
    return s.im


def king(n):
    """The rulers in their capitals: 0 Egyptian, 1 Punic, 2 Greek, 3 Gallic, 4 Germanic, 5 Thracian, 6 Scythian, 7 Illyrian (RulerService.kings)."""
    base, m = [(egyptian, 6), (carthaginian, 0), (greek, 3), (gallic, 0), (germanic, 0), (thracian, 0), (scythian, 0), (illyrian, 0)][n]
    s = Skin(1900 + n); b = boxes()
    s.im = base(m); s.px = s.im.load()
    gold, dark, purple = (232, 188, 72), (176, 128, 44), (108, 40, 96)

    def cloak(colour, edge, rows=11):
        """Mantle over both shoulders, open in front, with a woven border and golden stars."""
        def f(side, x, y):
            if side == "bottom" or y > rows or side == "front" and 1 < x < 6 and y > 1 or side == "front" and 2 < x < 5:
                return None
            if y == rows or side == "front" and x in (1, 6) and y > 1:
                return edge
            return gold if side == "back" and (x * 3 + y * 5) % 11 == 0 else colour
        s.fill(b["drape"], f, noise=0.05)
        for arm in ("rsleeve", "lsleeve"):
            s.fill(b[arm], lambda side, x, y: None if side == "bottom" or y > 4 else edge if y == 4 else colour, noise=0.05)

    def ring(y, stones=None, points=False):
        """Diadem: a band of gold round the brow, with stones or points."""
        for side in SIDES:
            for x in range(8):
                s.put(b["hat"], side, x, y, shade(stones if stones and x % 3 == 1 else gold, 1.12 if x % 2 else 0.96))
                if points and x % 2 == 0 and y > 0:
                    s.put(b["hat"], side, x, y - 1, shade(gold, 1.1))

    def jewels():
        for arm in ("rarm", "larm"):
            for y in (3, 8):
                s.edge(b[arm], y, shade(gold, 1.05))
    if n == 0:                                                              # nemes, cobra on the brow, false beard, broad collar, pleated kilt with a golden apron
        blue = (38, 74, 148)
        ring(2)
        for y, c in ((0, (196, 52, 40)), (1, gold), (2, gold)):
            s.put(b["hat"], "front", 3, y, shade(c, 1.1)); s.put(b["hat"], "front", 4, y, shade(c, 0.95))
        for y in range(5):
            for x in (3, 4):
                for side in ("front", "back"):
                    s.put(b["beard"], side, x, y, shade(blue if y % 2 else gold, 1))
        for y in range(4):
            for x in range(8):
                if y < 3 or 1 <= x <= 6:
                    c = [gold, blue, (180, 62, 44), gold][y]
                    s.put(b["body"], "front", x, y, shade(c, 1.1 if x % 2 else 0.92)); s.put(b["body"], "back", x, y, shade(c, 1.0)) if y < 3 else None
        for y in range(9):
            for x in (2, 3, 4, 5):
                s.put(b["skirt"], "front", x, y, shade(blue if (x + y) % 3 == 0 else gold, 1.05 if y % 2 else 0.9))
        for y in range(7):                                                  # thin white mantle down the back
            for x in range(8):
                s.put(b["drape"], "back", x, y + 2, shade((240, 236, 224), 0.94 if x % 2 else 1.02))
        jewels()
    elif n == 1:
        cloak(purple, gold); ring(2, (60, 120, 150)); jewels(); torc(s, b, gold)
    elif n == 2:                                                            # white fillet of the kings, purple chlamys with stars
        cloak(purple, gold)
        for side in SIDES:
            for x in range(8):
                s.put(b["hat"], side, x, 2, shade((246, 242, 232), 1.0 if x % 2 else 0.93))
        for y in (3, 4, 5):
            s.put(b["hat"], "back", 3, y, shade((246, 242, 232), 1)); s.put(b["hat"], "back", 5, y, shade((246, 242, 232), 0.94))
        s.put(b["drape"], "front", 1, 1, shade(gold, 1.2)); jewels()
    elif n == 3:
        cloak((150, 40, 34), gold); paint(s, b["drape"], checks((150, 40, 34), (40, 84, 60), gold), sides=("back",), y1=10); ring(1, None); torc(s, b, gold)
        for x in range(1, 7):
            s.put(b["body"], "front", x, 0, shade(gold, 1.1 if x % 2 else 0.95))
        jewels()
    elif n == 4:
        fur(s, b, (92, 66, 44), rows=9); ring(1, (150, 40, 40)); jewels(); torc(s, b, gold)
    elif n == 5:
        cap(s, b, (150, 34, 34), point=True, band=gold); fur(s, b, (120, 92, 62), rows=8); torc(s, b, gold); jewels()
    elif n == 6:                                                            # sewn with golden plaques all over
        cap(s, b, (140, 36, 32), point=True, flaps=True, band=gold)
        for box in ("body", "skirt", "rarm", "larm", "rleg", "lleg"):
            for side in SIDES:
                ox, oy, w, h = s.face(b[box], side)
                for y in range(h if box not in ("rleg", "lleg") else 9):
                    for x in range(w):
                        if (x + 2 * y) % 5 == 0 and s.px[ox + x, oy + y][3]:
                            s.px[ox + x, oy + y] = shade(gold, 1.1)
        torc(s, b, gold)
    else:
        cloak((40, 66, 120), gold); ring(2, (160, 40, 40)); torc(s, b, gold); jewels()
    return s.im


def senator(n):
    """Fathers of the senate: white tunic with the broad purple stripe, white toga over the left shoulder, red shoes; 0 and 1 are the consuls, with a purple border."""
    s = Skin(2200 + n); b = boxes()
    skin = SKINS[[0, 1, 2, 0, 1, 3, 0, 2][n]]
    hair = [HAIR[1], GREY[2], GREY[2], HAIR[0], GREY[0], HAIR[3], GREY[1], HAIR[1]][n]
    person(s, b, skin, hair, eyes(n % 3), beard=1 if n in (3, 6) else 0, old=n in (1, 2, 4, 6), bald=n in (2, 6))
    white, purple = (240, 236, 224), (118, 30, 62)
    shoes(s, b, (136, 38, 30), 7)
    tunic(s, b, white, trim=None, sleeve=5, knee=9, clavi=purple)
    edge = purple if n < 2 else (222, 216, 200)

    def toga(side, x, y):                                                  # over the left shoulder, down across the chest, its folds in the bend of the arm
        if side == "bottom":
            return None
        k = {"front": x, "back": 7 - x}.get(side)
        if side == "top":
            return white if x > 2 else None
        if side == "left":
            return edge if y > 10 else white
        if side == "right":
            return None if y < 7 else edge if y in (7, 11) else white
        line = 9 - k * 1.25                                                 # upper hem, from the right hip to the left shoulder
        return None if y < line else edge if y < line + 1.3 or y > 10 else shade(white, 0.86 if (x + y) % 3 == 0 else 1.0)[:3]
    s.fill(b["drape"], toga, folds=0.12)
    s.fill(b["skirt"], lambda side, x, y: None if side == "bottom" else edge if y >= 9 else shade(white, 0.88 if (x * 2 + y) % 5 == 0 else 1)[:3], folds=0.12)
    s.fill(b["lsleeve"], lambda side, x, y: None if side == "bottom" or y > 8 else edge if y == 8 else white, folds=0.12)
    if n in (0, 1):                                                         # wreath of laurel
        for side in SIDES:
            for x in range(8):
                s.put(b["hat"], side, x, 1 + (x % 2), shade((92, 122, 58) if x % 3 else (128, 150, 74), 1.05 if x % 2 else 0.9))
    for x in (3, 4):
        s.put(b["rarm"], "front", 1, 10, shade(GOLD, 1.0))                  # signet ring
    return s.im


PEOPLES = {"senator": senator, "king": king, "guard": guard, "gladiator": gladiator, "roman": roman, "greek": greek, "gallic": gallic, "germanic": germanic, "thracian": thracian, "scythian": scythian, "illyrian": illyrian, "carthaginian": carthaginian, "egyptian": egyptian, "bandit": bandit}
COUNT = 8                                                                  # see People.VARIANTS


def sheet(path):
    """Front and back of everybody, put together from the faces of the boxes."""
    from PIL import Image
    b = boxes()
    out = Image.new("RGB", (COUNT * 200, len(PEOPLES) * 190), (150, 170, 140))
    for row, name in enumerate(PEOPLES):
        for n in range(COUNT):
            im = Image.open(os.path.join(OUT, f"{name}_{n}.png"))
            fig = Image.new("RGBA", (50, 46), t.CLEAR)
            def paste(box, side, x, y):
                u, v, w, h, d = box
                q = {"front": (u + d, v + d), "back": (u + 2 * d + w, v + d)}[side]
                fig.alpha_composite(im.crop((q[0], q[1], q[0] + w, q[1] + h)), (x, y))
            for ox, side in ((4, "front"), (28, "back")):
                y0 = 8
                if side == "front":
                    paste(b["mane"], side, ox + 4, y0 + 6)
                for part, x, y in (("rleg", 4, 20), ("lleg", 8, 20), ("rarm", 0, 8), ("larm", 12, 8), ("rsleeve", 0, 8), ("lsleeve", 12, 8), ("body", 4, 8), ("skirt", 4, 18), ("coat", 4, 8), ("drape", 4, 8), ("head", 4, 0), ("hat", 4, 0), ("veil", 4, 0)):
                    paste(b[part], side, ox + (x if side == "front" or part not in ("rarm", "rsleeve", "larm", "lsleeve") else 12 - x), y0 + y)
                paste(b["cap"], side, ox + 5, y0 - 4); paste(b["tip"], side, ox + 6, y0 - 7)
                if side == "front":
                    paste(b["beard"], side, ox + 4, y0 + 6); paste(b["knot"], side, ox + 11, y0); paste(b["ears"], side, ox + 4, y0 - 3); paste(b["ears"], side, ox + 10, y0 - 3)
                else:
                    paste(b["mane"], side, ox + 4, y0 + 6)
            big = fig.resize((200, 184), Image.NEAREST)
            out.paste(big, (n * 200, row * 190), big)
    out.save(path)


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in PEOPLES.items():
        for n in range(COUNT):
            fn(n).save(os.path.join(OUT, f"{name}_{n}.png"))
    for n in range(2):
        soldier(n).save(os.path.join(t.OUT, f"soldier_{n}.png"))
    print(len(PEOPLES) * COUNT + 2, "people")
    if "--sheet" in sys.argv:
        sheet(sys.argv[sys.argv.index("--sheet") + 1])


if __name__ == "__main__":
    main()
