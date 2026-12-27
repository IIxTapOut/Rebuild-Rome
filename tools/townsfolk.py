#!/usr/bin/env python3
"""Clothes and faces of the townspeople, and the models of what they carry (docs/systeme/stadtleben.md).

    python3 tools/townsfolk.py [--sheet preview.png]

Writes src/main/resources/assets/rebuildrome/textures/entity/townsfolk/<wardrobe>_<n>.png (128×64, layout of
client/life/TownsmanModel) and the item models amphora, basket, travel_bundle. Everything is drawn here, nothing is copied.
"""
import colorsys, json, os, random, sys
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/rebuildrome"))
OUT = os.path.join(ROOT, "textures/entity/townsfolk")
CLEAR = (0, 0, 0, 0)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)


def mixc(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


class Skin:
    """Paints on the faces of boxes instead of on raw coordinates."""

    def __init__(self, seed):
        self.im = Image.new("RGBA", (128, 64), CLEAR)
        self.px = self.im.load()
        self.r = random.Random(seed)

    def face(self, box, side):
        """Origin and size of one side of a box (u, v, w, h, d)."""
        u, v, w, h, d = box
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
                "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}[side]

    def put(self, box, side, x, y, c):
        ox, oy, w, h = self.face(box, side)
        if 0 <= x < w and 0 <= y < h:
            self.px[ox + x, oy + y] = c if len(c) == 4 else c + (255,)

    def fill(self, box, colour, y0=0, y1=99, sides=("front", "back", "left", "right", "top", "bottom"), folds=0.0, noise=0.035, dark=0.0):
        """Cloth or skin: grain, vertical folds, darker towards the lower edge. `colour` may be a function (side, x, y) -> rgb or None."""
        for s in sides:
            ox, oy, w, h = self.face(box, s)
            if s in ("top", "bottom") and (s == "top" and y0 > 0 or s == "bottom" and y1 < box[3]):
                continue
            wave = [1 - folds * (0.5 + 0.5 * ((i * 7 + len(s) % 3) % 3 - 1)) for i in range(w)]
            for y in range(h):
                if s not in ("top", "bottom") and not y0 <= y <= y1:
                    continue
                for x in range(w):
                    c = colour(s, x, y) if callable(colour) else colour
                    if c is None:
                        continue
                    k = wave[x] if s not in ("top", "bottom") else 0.95
                    k *= 1 + self.r.uniform(-noise, noise) - dark * (y / max(1, h - 1))
                    self.px[ox + x, oy + y] = shade(c, k)

    def edge(self, box, y, colour, sides=("front", "back", "left", "right"), n=1):
        for s in sides:
            ox, oy, w, h = self.face(box, s)
            for q in range(n):
                if 0 <= y + q < h:
                    for x in range(w):
                        self.px[ox + x, oy + y + q] = shade(colour, 1 + self.r.uniform(-0.04, 0.04))


def boxes(slim):
    a = 3 if slim else 4
    return dict(head=(0, 0, 8, 8, 8), hat=(32, 0, 8, 8, 8), veil=(64, 32, 8, 11, 8), bun=(96, 0, 4, 4, 3), body=(16, 16, 8, 12, 4), coat=(16, 32, 8, 12, 4), drape=(64, 16, 8, 12, 4),
                skirt=(64, 0, 9, 11, 5), rarm=(40, 16, a, 12, 4), rsleeve=(40, 32, a, 12, 4), larm=(32, 48, a, 12, 4), lsleeve=(48, 48, a, 12, 4),
                rleg=(0, 16, 4, 12, 4), rpants=(0, 32, 4, 12, 4), lleg=(16, 48, 4, 12, 4), lpants=(0, 48, 4, 12, 4))


SKINS = [(236, 188, 150), (224, 172, 130), (205, 150, 108), (186, 130, 90), (160, 108, 74), (118, 78, 54)]
HAIR = [(44, 30, 22), (68, 44, 28), (96, 62, 36), (30, 24, 22), (124, 78, 40), (150, 110, 62)]
GREY = [(170, 166, 160), (200, 196, 190), (140, 136, 132)]
WOOL = {"natur": (222, 208, 178), "weiss": (236, 230, 216), "ocker": (198, 148, 74), "rost": (168, 84, 48), "rot": (150, 46, 40), "krapp": (180, 78, 74), "gruen": (108, 124, 72), "oliv": (132, 124, 70),
        "blau": (78, 104, 138), "waid": (118, 146, 164), "braun": (124, 88, 58), "grau": (150, 142, 130), "safran": (222, 170, 72), "rosa": (208, 146, 136), "violett": (112, 74, 112)}
PURPLE, GOLD, LEATHER = (104, 34, 78), (206, 164, 70), (108, 68, 40)


def person(s, b, skin, hair, eyes, female=False, beard=0, old=False, child=False, bald=False):
    r = s.r
    for part in ("head", "rarm", "larm", "rleg", "lleg", "body"):
        s.fill(b[part], skin, noise=0.022, dark=0.05)
    H, F = b["head"], "front"
    # face: brows, eyes, nose, mouth, cheeks
    white, iris = (240, 238, 232), eyes
    y = 4
    for x, c in ((1, white), (2, iris), (5, iris), (6, white)):
        s.put(H, F, x, y, c)
    brow = shade(hair, 0.85)
    for x in (1, 2, 5, 6):
        s.put(H, F, x, y - 1, mixc(skin, brow, 0.75 if not female else 0.5) + (255,))
    s.put(H, F, 3, 5, shade(skin, 0.90)); s.put(H, F, 4, 5, shade(skin, 0.86))
    lip = mixc(skin, (170, 66, 60), 0.55 if female else 0.32)
    s.put(H, F, 3, 6, lip + (255,)); s.put(H, F, 4, 6, lip + (255,))
    if female or child:
        s.put(H, F, 1, 5, mixc(skin, (214, 120, 100), 0.28) + (255,)); s.put(H, F, 6, 5, mixc(skin, (214, 120, 100), 0.28) + (255,))
    if old:
        for x in (1, 6):
            s.put(H, F, x, 5, shade(skin, 0.87))
        for x in (2, 3, 4, 5):
            s.put(H, F, x, 2, shade(skin, 0.94))
    for side in ("left", "right"):                                        # ears
        s.put(H, side, 3 if side == "right" else 4, 4, shade(skin, 0.88)); s.put(H, side, 3 if side == "right" else 4, 5, shade(skin, 0.84))
    if beard:
        full = beard > 1
        for x in range(8):
            for yy in range(6 if full else 7, 8):
                if yy == 6 and 3 <= x <= 4 and full:
                    continue
                s.put(H, F, x, yy, shade(hair, r.uniform(0.85, 1.08)))
        for side in ("left", "right"):
            for x in range(8):
                front = x if side == "left" else 7 - x
                if front < 3:
                    for yy in range(5, 8):
                        s.put(H, side, x, yy, shade(hair, r.uniform(0.85, 1.05)))
        if full:
            for x in range(1, 7):
                s.put(H, "bottom", x, 7, shade(hair, 0.8))
    if bald:
        for side in ("left", "right", "back"):
            ww = 8
            for x in range(ww):
                front = x if side == "left" else 7 - x if side == "right" else 9
                for yy in range(2, 5 if side != "back" else 7):
                    if front > 2:
                        s.put(H, side, x, yy, shade(hair, r.uniform(0.85, 1.1)))
        return
    # hair on the head and a little volume on the outer layer
    style = r.randrange(3)
    for box, vol in ((b["head"], False), (b["hat"], True)):
        for yy in range(8):
            for x in range(8):
                k = r.uniform(0.82, 1.12)
                s.put(box, "top", x, yy, shade(hair, k)) if not vol or r.random() < 0.9 else None
                back = 7 if female or child and r.random() < 0.5 else 5
                if yy <= back:
                    s.put(box, "back", x, yy, shade(hair, k * (0.94 if yy > 3 else 1)))
                for side in ("left", "right"):
                    front = x if side == "left" else 7 - x
                    low = (6 if front > 4 else 5 if front > 2 else 2) if female else (5 if front > 4 else 3 if front > 2 else 1)
                    if yy <= low:
                        s.put(box, side, x, yy, shade(hair, k))
                fringe = (1 if 2 <= x <= 5 else 2) if style == 0 else (0 if x in (3, 4) else 2 if x in (0, 7) else 1) if female else (1 if (x + style) % 3 else 0)
                if yy <= fringe:
                    s.put(box, "front", x, yy, shade(hair, k))


def sandals(s, b, boots=False):
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], LEATHER, 10 if not boots else 6, 11, noise=0.06)
        for y in ((7, 9) if not boots else ()):
            s.edge(b[leg], y, mixc(LEATHER, (60, 36, 20), 0.2), ("front", "left", "right", "back"))
        if not boots:
            s.put(b[leg], "front", 1, 10, shade((214, 160, 120), 1)); s.put(b[leg], "front", 2, 10, shade((214, 160, 120), 1))


def tunic(s, b, colour, trim=None, long=False, belt=LEATHER, sleeve=5, clavi=None, knee=6):
    """Belted tunic; the skirt of the model hangs over the legs."""
    s.fill(b["body"], colour, folds=0.10)
    s.fill(b["coat"], lambda side, x, y: colour if y > 8 else None, 9, 11, folds=0.12)
    for arm in ("rarm", "larm"):
        s.fill(b[arm], colour, 0, sleeve, folds=0.06)
        s.edge(b[arm], sleeve, trim or shade(colour, 0.82))
    low = 10 if long else knee
    s.fill(b["skirt"], colour, 0, low, folds=0.17, dark=0.12, sides=("front", "back", "left", "right", "top"))
    s.edge(b["skirt"], low, trim or shade(colour, 0.78))
    for leg in ("rleg", "lleg"):
        s.fill(b[leg], shade(colour, 0.7), 0, min(9, low))
    if clavi:                                                             # two narrow stripes from the shoulders down
        for y in range(12):
            for x in (1, 6):
                s.put(b["body"], "front", x, y, shade(clavi, s.r.uniform(0.92, 1.05))); s.put(b["body"], "back", x, y, shade(clavi, s.r.uniform(0.92, 1.05)))
        for y in range(low + 1):
            for x in (1, 7):
                s.put(b["skirt"], "front", x, y, shade(clavi, s.r.uniform(0.9, 1.05))); s.put(b["skirt"], "back", x, y, shade(clavi, s.r.uniform(0.9, 1.05)))
    if belt:
        s.edge(b["body"], 9, belt); s.edge(b["coat"], 9, belt)
        s.put(b["coat"], "front", 3, 9, shade(GOLD, 1)); s.put(b["coat"], "front", 4, 9, shade(GOLD, 0.85))
    for x in (3, 4):
        s.put(b["body"], "front", x, 0, None or shade(colour, 0.8))


def cloak(s, b, colour, border=None, over="left", full=False, veil=False):
    """Cloth laid over one shoulder: across chest and back, falling over the arm."""
    def lies(side, x, y):
        if full:
            return True
        k = x if side == "front" else 7 - x if side == "back" else None
        if k is None:
            return side == "left" if over == "left" else side == "right"
        k = k if over == "left" else 7 - k
        return k * 1.25 + 2.2 >= y * 0.95 if side == "front" else k * 1.4 + 1 >= y * 0.7
    def c(side, x, y):
        if side == "top":
            return colour if (x >= 3 if over == "left" else x <= 4) or full else None
        if side == "bottom" or not lies(side, x, y):
            return None
        if border and side in ("front", "back"):
            k = x if side == "front" else 7 - x
            if not lies(side, x, y + 1) or not lies(side, x, y + 2) and side == "front":
                return border
        return colour
    s.fill(b["drape"], c, folds=0.15, dark=0.08)
    arm = b["lsleeve"] if over == "left" else b["rsleeve"]
    s.fill(arm, colour, 0, 9, folds=0.14, dark=0.06)
    if border:
        s.edge(arm, 9, border)
    if veil:
        s.fill(b["veil"], lambda side, x, y: None if side == "bottom" or side == "front" and 1 <= x <= 6 and y > 0 or side == "front" and y > 8 or
               side in ("left", "right") and ((x if side == "left" else 7 - x) < 1 and y > 7) else colour, folds=0.10, dark=0.06)


def man(n):
    r = random.Random(100 + n); s = Skin(200 + n); b = boxes(False)
    skin, hair = SKINS[[0, 1, 2, 3, 1, 5, 2, 4, 0, 3][n]], HAIR[[1, 0, 3, 0, 4, 3, 2, 3, 5, 1][n]]
    person(s, b, skin, hair, [(84, 60, 36), (64, 84, 96), (52, 40, 30)][n % 3], beard=[0, 1, 0, 2, 0, 1, 2, 0, 1, 0][n])
    sandals(s, b)
    c = ["natur", "rost", "gruen", "grau", "ocker", "weiss", "braun", "blau", "natur", "krapp"][n]
    tunic(s, b, WOOL[c], trim=[None, WOOL["natur"], None, WOOL["rot"], WOOL["braun"], WOOL["blau"], None, WOOL["natur"], WOOL["gruen"], None][n], clavi=[PURPLE, None, None, None, WOOL["rost"], WOOL["blau"], None, None, None, WOOL["weiss"]][n],
          knee=[6, 5, 6, 7, 5, 6, 6, 5, 7, 6][n])
    if n in (3, 6, 8):
        cloak(s, b, WOOL[["braun", "rot", "oliv"][(3, 6, 8).index(n)]], over="right" if n == 6 else "left")
    return s.im


def woman(n):
    s = Skin(400 + n); b = boxes(True)
    skin, hair = SKINS[[0, 1, 2, 1, 3, 0, 5, 2, 1, 4][n]], HAIR[[2, 0, 1, 4, 3, 5, 3, 0, 1, 3][n]]
    person(s, b, skin, hair, [(78, 58, 38), (70, 96, 74), (58, 80, 104)][n % 3], female=True)
    s.fill(b["bun"], hair, noise=0.09)
    sandals(s, b)
    c, over = [("krapp", "natur"), ("weiss", "blau"), ("safran", None), ("waid", "weiss"), ("rost", "safran"), ("gruen", None), ("weiss", "krapp"), ("violett", "natur"), ("rosa", None), ("ocker", "gruen")][n]
    tunic(s, b, WOOL[c], trim=[GOLD, WOOL["rot"], WOOL["rost"], WOOL["blau"], None, WOOL["natur"], GOLD, GOLD, WOOL["krapp"], None][n], long=True, belt=None, sleeve=4 if n % 2 else 6)
    s.edge(b["body"], 4, GOLD if n % 3 == 0 else shade(WOOL[c], 0.72)); s.edge(b["coat"], 4, GOLD if n % 3 == 0 else shade(WOOL[c], 0.72))          # girdle under the breast
    if over:
        cloak(s, b, WOOL[over], border=[WOOL["rot"], None, None, WOOL["blau"], None, None, None, PURPLE, None, None][n], over="left" if n % 2 else "right", veil=n in (1, 3, 6, 9))
    if n in (0, 2, 7):                                                    # necklace, earrings
        for x in (2, 3, 4, 5):
            s.put(b["body"], "front", x, 1 if x in (3, 4) else 0, shade(GOLD, 1.05))
    return s.im


def toga(n):
    s = Skin(600 + n); b = boxes(False)
    skin, hair = SKINS[[0, 1, 2, 0][n]], [HAIR[1], GREY[0], HAIR[3], GREY[2]][n]
    person(s, b, skin, hair, (70, 60, 48), beard=0, old=n in (1, 3), bald=n == 3)
    sandals(s, b)
    white = [(240, 234, 220), (232, 226, 210), (238, 232, 222), (226, 216, 196)][n]
    tunic(s, b, white, trim=None, long=True, belt=None, clavi=PURPLE if n != 2 else None)
    cloak(s, b, white, border=PURPLE if n in (0, 1) else None, over="left")
    if n in (0, 1):
        s.edge(b["skirt"], 9, PURPLE)
    for y in range(11):                                                   # the folds that fall in front
        s.put(b["skirt"], "front", 5, y, shade(white, 0.80)); s.put(b["skirt"], "front", 6, y, shade(white, 0.90)); s.put(b["skirt"], "front", 3, y, shade(white, 0.86))
    if n in (0, 1):
        s.edge(b["skirt"], 10, PURPLE)
    return s.im


def elder(n):
    s = Skin(700 + n); b = boxes(False)
    person(s, b, SKINS[[0, 2, 1, 3][n]], GREY[[0, 1, 2, 1][n]], (80, 84, 86), beard=2, old=True, bald=n == 1)
    sandals(s, b)
    c = ["grau", "natur", "braun", "waid"][n]
    tunic(s, b, WOOL[c], long=True, belt=LEATHER, sleeve=8)
    cloak(s, b, WOOL[["braun", "rost", "natur", "grau"][n]], over="left", veil=n == 2)
    return s.im


def watchman(n):
    s = Skin(800 + n); b = boxes(False)
    person(s, b, SKINS[[1, 2, 0][n]], HAIR[[0, 1, 2][n]], (66, 56, 42), beard=[1, 0, 2][n])
    sandals(s, b, boots=True)
    tunic(s, b, WOOL[["rot", "braun", "rot"][n]], belt=LEATHER, knee=5, sleeve=5)
    s.fill(b["coat"], lambda side, x, y: LEATHER if y < 9 else None, 0, 8, folds=0.08, noise=0.06)                # leather jerkin
    for y in (2, 5):
        s.edge(b["coat"], y, shade(LEATHER, 0.72))
    s.fill(b["hat"], lambda side, x, y: (132, 86, 48) if side == "top" or side != "bottom" and y < (2 if side == "front" else 4) else None, noise=0.07)       # felt and leather cap
    s.edge(b["hat"], 1, GOLD, ("front",))
    cloak(s, b, WOOL["oliv" if n == 1 else "braun"], over="right")
    return s.im


def boy(n):
    s = Skin(900 + n); b = boxes(True)
    person(s, b, SKINS[[0, 2, 1, 3][n]], HAIR[[4, 0, 2, 3][n]], (74, 60, 40), child=True)
    sandals(s, b)
    tunic(s, b, WOOL[["natur", "gruen", "waid", "safran"][n]], trim=WOOL[["rot", "natur", "weiss", "rost"][n]], knee=5, clavi=PURPLE if n == 0 else None)
    s.put(b["body"], "front", 3, 2, shade(GOLD, 1.1)); s.put(b["body"], "front", 4, 2, shade(GOLD, 0.9))          # bulla, the child's amulet
    return s.im


def girl(n):
    s = Skin(950 + n); b = boxes(True)
    hair = HAIR[[2, 1, 5, 0][n]]
    person(s, b, SKINS[[0, 1, 2, 4][n]], hair, (64, 84, 80), female=True, child=True)
    s.fill(b["bun"], hair, noise=0.09)
    sandals(s, b)
    tunic(s, b, WOOL[["rosa", "weiss", "ocker", "waid"][n]], trim=WOOL[["weiss", "krapp", "rot", "natur"][n]], long=False, knee=8, belt=WOOL[["krapp", "rot", "natur", "blau"][n]], sleeve=4)
    return s.im


SETS = {"man": (man, 10), "woman": (woman, 10), "toga": (toga, 4), "elder": (elder, 4), "watchman": (watchman, 3), "boy": (boy, 4), "girl": (girl, 4)}


# ================================================================================================= other peoples

FAIR = [(214, 172, 96), (186, 120, 58), (150, 84, 40), (112, 76, 44), (196, 148, 74), (92, 60, 36)]
DARK = [(30, 24, 22), (22, 18, 18), (44, 30, 22)]
LINEN = [(240, 236, 224), (230, 222, 202), (244, 240, 232), (222, 212, 188)]


def trousers(s, b, colour, other=None):
    """Long trousers, checked if there is a second colour, bound at the ankle."""
    for leg in ("rleg", "lleg", "rpants", "lpants"):
        s.fill(b[leg], (lambda side, x, y: mixc(colour, other, 0.55) if x % 3 == 0 and y % 3 == 0 else other if x % 3 == 0 or y % 3 == 0 else colour) if other else colour, 0, 10, folds=0.05, dark=0.08)
        s.fill(b[leg], LEATHER, 10, 11, noise=0.06)
        s.edge(b[leg], 8, shade(LEATHER, 0.8))


def checks(s, b, colour, other):
    """Checked cloth on chest and skirt."""
    for part in ("body", "skirt"):
        for side in ("front", "back", "left", "right"):
            _, _, w, h = s.face(b[part], side)
            for y in range(h if part == "body" else 7):
                for x in range(w):
                    if x % 4 == 1 or y % 4 == 2:
                        s.put(b[part], side, x, y, shade(mixc(colour, other, 0.75 if x % 4 == 1 and y % 4 == 2 else 0.45), s.r.uniform(0.94, 1.04)))


def north_man(n):
    """Gauls, Germans, Thracians, Illyrians, Scythians: trousers, belted smock, cloak with a brooch, beards."""
    s = Skin(1200 + n); b = boxes(False)
    person(s, b, SKINS[[0, 1, 0, 2, 1, 0][n]], FAIR[n], [(84, 116, 140), (96, 110, 72), (76, 60, 40)][n % 3], beard=[2, 1, 2, 2, 0, 2][n])
    c, o = [("gruen", "braun"), ("waid", "natur"), ("rost", "ocker"), ("grau", "braun"), ("oliv", "rot"), ("braun", "natur")][n]
    trousers(s, b, WOOL[["braun", "grau", "gruen", "braun", "blau", "oliv"][n]], WOOL[["ocker", None, "natur", None, "natur", None][n]] if [1, 0, 1, 0, 1, 0][n] else None)
    keep = s.im.copy()
    tunic(s, b, WOOL[c], trim=WOOL[o], knee=4, sleeve=9)
    for leg in ("rleg", "lleg"):                                          # the smock paints the thighs, the trousers stay
        for side in ("front", "back", "left", "right"):
            ox, oy, w, h = s.face(b[leg], side)
            s.im.paste(keep.crop((ox, oy, ox + w, oy + h)), (ox, oy))
    if n in (0, 2, 5):
        checks(s, b, WOOL[c], WOOL[o])
    if n in (1, 2, 3, 5):
        cloak(s, b, WOOL[["rot", "braun", "waid", "gruen", "grau", "rost"][n]], over="right", full=n == 3)
        s.put(b["drape"], "front", 6, 1, shade(GOLD, 1.1))
    if n in (0, 4):                                                       # torc
        for x in (2, 3, 4, 5):
            s.put(b["body"], "front", x, 0, shade(GOLD, 1.05))
    return s.im


def north_woman(n):
    s = Skin(1300 + n); b = boxes(True)
    hair = FAIR[[0, 1, 4, 3, 2][n]]
    person(s, b, SKINS[[0, 0, 1, 1, 0][n]], hair, [(84, 116, 140), (70, 96, 74), (78, 58, 38)][n % 3], female=True)
    for x in (0, 1, 6, 7):                                                # two braids over the shoulders
        for y in range(7):
            s.put(b["coat"], "front", x if x < 4 else x, y, shade(hair, 0.8 + 0.25 * ((x + y) % 2))) if x in (1, 6) else None
    sandals(s, b, boots=True)
    c, o = [("krapp", "natur"), ("gruen", "ocker"), ("waid", "weiss"), ("braun", "safran"), ("rost", "natur")][n]
    tunic(s, b, WOOL[c], trim=WOOL[o], long=True, belt=LEATHER, sleeve=9)
    if n in (0, 1, 3):
        checks(s, b, WOOL[c], WOOL[o])
    s.put(b["body"], "front", 1, 1, shade(GOLD, 1.1)); s.put(b["body"], "front", 6, 1, shade(GOLD, 1.1))              # a brooch on each shoulder
    if n in (2, 4):
        cloak(s, b, WOOL[["", "", "grau", "", "oliv"][n]], over="left")
    return s.im


def nile_man(n):
    """Egypt: linen kilt, broad collar, shaven or black hair."""
    s = Skin(1400 + n); b = boxes(False)
    skin = SKINS[[3, 4, 5, 4, 3][n]]
    person(s, b, skin, DARK[n % 3], (48, 34, 24), bald=n in (1, 4))
    sandals(s, b)
    white = LINEN[n % 4]
    s.fill(b["skirt"], white, 0, 6, folds=0.20, dark=0.10, sides=("front", "back", "left", "right", "top"))
    s.fill(b["body"], white, 9, 11, folds=0.08); s.edge(b["body"], 8, [GOLD, WOOL["blau"], WOOL["rot"], GOLD, WOOL["blau"]][n])
    for y in range(7):
        s.put(b["skirt"], "front", 4, y, shade(white, 0.78)); s.put(b["skirt"], "front", 5, y, shade(white, 0.88))
    if n in (2, 3):                                                       # a shirt of thin linen above it
        s.fill(b["body"], white, 0, 7, folds=0.10); s.fill(b["rarm"], white, 0, 3); s.fill(b["larm"], white, 0, 3)
    for y, c in ((0, GOLD), (1, [(40, 116, 130), (150, 46, 40), (40, 116, 130), (60, 84, 150), GOLD][n])):          # collar
        for x in range(1 if y else 0, 7 if y else 8):
            s.put(b["body"], "front", x, y, shade(c, s.r.uniform(0.92, 1.08))); s.put(b["body"], "back", x, y, shade(c, s.r.uniform(0.92, 1.08)))
    s.edge(b["rarm"], 4, GOLD) if n in (0, 3) else None
    for x in (1, 6):
        s.put(b["head"], "front", x - (1 if x == 1 else -1), 4, (26, 20, 20, 255))                                # painted eyes
    return s.im


def nile_woman(n):
    s = Skin(1500 + n); b = boxes(True)
    hair = DARK[n % 3]
    person(s, b, SKINS[[3, 4, 3, 5][n]], hair, (44, 32, 24), female=True)
    s.fill(b["veil"], lambda side, x, y: None if side == "bottom" or side == "front" and 1 <= x <= 6 and y > 1 or y > 8 or side == "front" and y > 8 else hair, noise=0.10)      # the straight black wig
    s.edge(b["veil"], 1, [GOLD, WOOL["rot"], (40, 116, 130), GOLD][n])
    sandals(s, b)
    tunic(s, b, LINEN[n], trim=[GOLD, WOOL["blau"], None, WOOL["rot"]][n], long=True, belt=None, sleeve=2 if n % 2 else 4)
    for y, c in ((0, GOLD), (1, (40, 116, 130)), (2, WOOL["rot"])):
        for x in range(8):
            s.put(b["body"], "front", x, y, shade(c, s.r.uniform(0.92, 1.08)))
    s.edge(b["body"], 6, [WOOL["rot"], GOLD, WOOL["blau"], GOLD][n])
    s.put(b["head"], "front", 0, 4, (26, 20, 20, 255)); s.put(b["head"], "front", 7, 4, (26, 20, 20, 255))
    return s.im


def punic_man(n):
    """Carthage: long robe with bright borders, beard, felt cap."""
    s = Skin(1600 + n); b = boxes(False)
    person(s, b, SKINS[[2, 3, 3, 4, 2][n]], HAIR[[0, 3, 0, 3, 1][n]], (56, 42, 30), beard=[2, 2, 1, 2, 0][n])
    sandals(s, b)
    c, o = [("violett", "safran"), ("natur", "violett"), ("rot", "natur"), ("safran", "rot"), ("waid", "ocker")][n]
    tunic(s, b, WOOL[c], trim=WOOL[o], long=True, belt=None, sleeve=9)
    s.edge(b["skirt"], 7, WOOL[o]); s.edge(b["skirt"], 9, WOOL[o]); s.edge(b["body"], 8, WOOL[o], n=2)
    if n in (0, 1, 3):                                                    # the conical cap
        s.fill(b["hat"], lambda side, x, y: WOOL[o] if side == "top" or side != "bottom" and y < 3 else None, noise=0.05); s.edge(b["hat"], 2, GOLD)
    if n in (1, 2):
        cloak(s, b, WOOL[["", "rot", "blau"][n]], border=GOLD, over="left")
    return s.im


def punic_woman(n):
    s = Skin(1700 + n); b = boxes(True)
    hair = HAIR[[3, 0, 3, 1][n]]
    person(s, b, SKINS[[2, 3, 2, 4][n]], hair, (56, 42, 30), female=True)
    s.fill(b["bun"], hair, noise=0.09)
    sandals(s, b)
    c, o = [("rosa", "violett"), ("violett", "safran"), ("weiss", "rot"), ("safran", "blau")][n]
    tunic(s, b, WOOL[c], trim=WOOL[o], long=True, belt=None, sleeve=7)
    s.edge(b["skirt"], 8, WOOL[o]); s.edge(b["body"], 4, GOLD); s.edge(b["coat"], 4, GOLD)
    cloak(s, b, WOOL[o], border=GOLD, over="right" if n % 2 else "left", veil=n in (0, 2))
    for x in (2, 3, 4, 5):
        s.put(b["body"], "front", x, 1, shade(GOLD, 1.05))
    return s.im


def small(folk, n, female):
    """Children wear what their elders wear, in short."""
    s = Skin(1800 + n + 40 * female + 200 * ["north", "nile", "punic"].index(folk)); b = boxes(True)
    skin, hair = {"north": (SKINS[n], FAIR[n * 3]), "nile": (SKINS[3 + n], DARK[n]), "punic": (SKINS[2 + n], HAIR[3 * n])}[folk]
    person(s, b, skin, hair, (84, 116, 140) if folk == "north" else (48, 36, 26), female=female, child=True)
    sandals(s, b)
    c, o = {"north": [("ocker", "gruen"), ("waid", "rost")], "nile": [("weiss", "blau"), ("natur", "rot")], "punic": [("safran", "violett"), ("krapp", "natur")]}[folk][(n + female) % 2]
    tunic(s, b, WOOL[c], trim=WOOL[o], knee=8 if female else 5, belt=WOOL[o], sleeve=4)
    if female:
        s.fill(b["bun"], hair, noise=0.09)
    if folk == "north":
        checks(s, b, WOOL[c], WOOL[o])
    return s.im


SETS.update({"north_man": (north_man, 6), "north_woman": (north_woman, 5), "nile_man": (nile_man, 5), "nile_woman": (nile_woman, 4), "punic_man": (punic_man, 5), "punic_woman": (punic_woman, 4)})
for _f in ("north", "nile", "punic"):
    SETS[_f + "_boy"] = (lambda n, f=_f: small(f, n, False), 2)
    SETS[_f + "_girl"] = (lambda n, f=_f: small(f, n, True), 2)


# ================================================================================================= what they carry


def weave(colour, seed, bands=()):
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            k = 1.08 if (x // 2 + y // 2) % 2 else 0.86
            im.putpixel((x, y), shade(bands[y] if y in bands else colour, k * r.uniform(0.94, 1.05)))
    return im


def clay(seed):
    """Reddish clay with a black band and a meander."""
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = (178, 98, 58)
            if y in (5, 9) or y in (6, 8) and x % 4 == 0 or y == 7 and x % 4 in (1, 2):
                c = (46, 34, 30)
            im.putpixel((x, y), shade(c, (1.08 - abs(x - 7) * 0.022) * r.uniform(0.95, 1.05)))
    return im


def cube(a, b, tex="#0", uv=None, rot=None):
    faces = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        w = (b[0] - a[0]) if f in ("north", "south", "up", "down") else (b[2] - a[2])
        h = (b[1] - a[1]) if f in ("north", "south", "east", "west") else (b[2] - a[2])
        u, v = uv or (0, 0)
        faces[f] = {"uv": [u, v, min(16, u + w), min(16, v + h)], "texture": tex}
    e = {"from": list(a), "to": list(b), "faces": faces}
    if rot:
        e["rotation"] = rot
    return e


DISPLAY = {"thirdperson_righthand": {"rotation": [75, 0, 0], "translation": [0, 0.5, 1.5], "scale": [0.55, 0.55, 0.55]}, "thirdperson_lefthand": {"rotation": [75, 0, 0], "translation": [0, 0.5, 1.5], "scale": [0.55, 0.55, 0.55]},
           "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]}, "ground": {"translation": [0, 3, 0], "scale": [0.45, 0.45, 0.45]},
           "gui": {"rotation": [25, 45, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]}, "fixed": {"scale": [0.8, 0.8, 0.8]}}


def items():
    tex, mod = os.path.join(ROOT, "textures/item"), os.path.join(ROOT, "models/item")
    clay(3).save(os.path.join(tex, "amphora.png")); weave((178, 136, 82), 5, {0: (140, 98, 54), 15: (140, 98, 54)}).save(os.path.join(tex, "basket.png"))
    weave((150, 120, 84), 8, {4: (92, 60, 36), 11: (92, 60, 36)}).save(os.path.join(tex, "travel_bundle.png"))
    amphora = [cube((6.5, 0, 6.5), (9.5, 1, 9.5), uv=(0, 13)), cube((5.5, 1, 5.5), (10.5, 3, 10.5), uv=(4, 12)), cube((4.5, 3, 4.5), (11.5, 10, 11.5), uv=(2, 3)), cube((5.5, 10, 5.5), (10.5, 11.5, 10.5), uv=(4, 0)),
               cube((6.75, 11.5, 6.75), (9.25, 14.5, 9.25), uv=(6, 0)), cube((6, 14.5, 6), (10, 15.5, 10), uv=(5, 0)),
               cube((4, 9, 7.5), (5, 13.5, 8.5), uv=(0, 0)), cube((5, 12.8, 7.5), (6.8, 13.6, 8.5), uv=(0, 0)), cube((11, 9, 7.5), (12, 13.5, 8.5), uv=(0, 0)), cube((9.2, 12.8, 7.5), (11, 13.6, 8.5), uv=(0, 0))]
    json.dump({"credit": "tools/townsfolk.py", "textures": {"0": "rebuildrome:item/amphora", "particle": "rebuildrome:item/amphora"}, "elements": amphora, "display": DISPLAY}, open(os.path.join(mod, "amphora.json"), "w"), indent=1)
    basket = [cube((3, 0, 4), (13, 1, 12)), cube((3, 1, 4), (4, 6, 12)), cube((12, 1, 4), (13, 6, 12)), cube((4, 1, 4), (12, 6, 5)), cube((4, 1, 11), (12, 6, 12)),
              cube((7.5, 6, 4.2), (8.5, 11, 5)), cube((7.5, 6, 11), (8.5, 11, 11.8)), cube((7.5, 11, 4.2), (8.5, 11.8, 11.8)),
              cube((4.5, 3, 5.5), (8, 7, 8.5), "#1"), cube((8.5, 3, 5.5), (11.5, 6.5, 10), "#2"), cube((4.5, 3, 8.7), (8, 6.6, 10.6), "#3")]
    json.dump({"credit": "tools/townsfolk.py", "textures": {"0": "rebuildrome:item/basket", "1": "minecraft:block/melon_side", "2": "minecraft:block/hay_block_side", "3": "minecraft:block/red_terracotta", "particle": "rebuildrome:item/basket"},
               "elements": basket, "display": DISPLAY}, open(os.path.join(mod, "basket.json"), "w"), indent=1)
    bundle = [cube((1.5, 1, 5), (14.5, 7, 11)), cube((2.5, 0.4, 5.6), (13.5, 7.6, 10.4)), cube((4, 0.2, 4.7), (5, 7.8, 11.3), "#1"), cube((11, 0.2, 4.7), (12, 7.8, 11.3), "#1"), cube((5.5, 7, 6.4), (10.5, 10, 9.6), "#2")]
    json.dump({"credit": "tools/townsfolk.py", "textures": {"0": "rebuildrome:item/travel_bundle", "1": "minecraft:block/stripped_dark_oak_log", "2": "minecraft:block/terracotta", "particle": "rebuildrome:item/travel_bundle"},
               "elements": bundle, "display": DISPLAY}, open(os.path.join(mod, "travel_bundle.json"), "w"), indent=1)


def main():
    os.makedirs(OUT, exist_ok=True)
    n = 0
    for name, (fn, count) in SETS.items():
        for k in range(count):
            fn(k).save(os.path.join(OUT, f"{name}_{k}.png"))
            n += 1
    items()
    print(n, "townspeople")


if __name__ == "__main__":
    main()
