#!/usr/bin/env python3
"""Pictures over the menus of the places of Rome (tavern, baths, temple, library), 344 x 50 pixels each.

    python3 tools/places.py            writes textures/gui/place/*.png
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw

W, H = 344, 50
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/rebuildrome/textures/gui/place')


class Pic:
    def __init__(self, seed):
        self.i = Image.new('RGB', (W, H)); self.d = ImageDraw.Draw(self.i); self.r = random.Random(seed)

    def rect(self, x, y, w, h, c): self.d.rectangle([x, y, x + w - 1, y + h - 1], fill=c)
    def dot(self, x, y, c):
        if 0 <= x < W and 0 <= y < H: self.i.putpixel((int(x), int(y)), c)

    def fade(self, y0, y1, a, b):
        for y in range(y0, y1):
            u = (y - y0) / max(1, y1 - y0 - 1); self.d.line([0, y, W, y], fill=tuple(round(p + (q - p) * u) for p, q in zip(a, b)))

    def grain(self, amount):
        a = np.asarray(self.i).astype(np.int16); n = np.random.default_rng(self.r.randrange(1 << 30)).integers(-amount, amount + 1, (H, W, 1)); self.i = Image.fromarray(np.clip(a + n, 0, 255).astype(np.uint8)); self.d = ImageDraw.Draw(self.i)

    def glow(self, x, y, radius, colour, strength):
        a = np.asarray(self.i).astype(np.float32); yy, xx = np.mgrid[0:H, 0:W]
        k = np.clip(1 - np.hypot(xx - x, (yy - y) * 1.15) / radius, 0, 1) ** 1.6 * strength
        k = np.floor(k * 9) / 9                                                       # in steps, as pixel pictures do
        a += k[..., None] * np.array(colour, np.float32); self.i = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)); self.d = ImageDraw.Draw(self.i)

    def column(self, x, y0, y1, w, light, dark, cap):
        for k in range(w):
            u = k / max(1, w - 1); s = 1 - abs(u - 0.35) * 1.2 - (0.12 if k % 3 == 2 else 0)
            self.d.line([x + k, y0, x + k, y1], fill=tuple(round(dark[i] + (light[i] - dark[i]) * max(0, min(1, s))) for i in range(3)))
        self.rect(x - 2, y0 - 3, w + 4, 2, cap); self.rect(x - 1, y0 - 1, w + 2, 1, dark); self.rect(x - 2, y1 - 1, w + 4, 2, cap)

    def save(self, name):
        os.makedirs(OUT, exist_ok=True); self.i.save(os.path.join(OUT, name + '.png'))


def amphora(p, x, y, c):
    dark = tuple(int(v * 0.7) for v in c); lite = tuple(min(255, int(v * 1.2)) for v in c)
    for k, w in enumerate((2, 1, 2, 4, 5, 5, 4, 3, 2, 1)):
        p.rect(x - w // 2, y - 10 + k, w, 1, c); p.dot(x - w // 2, y - 10 + k, lite); p.dot(x - w // 2 + w - 1, y - 10 + k, dark)
    p.dot(x - 2, y - 8, dark); p.dot(x + 2, y - 8, dark)


def man(p, x, y, coat, skin=(196, 146, 108), hair=(52, 34, 24), sits=True, turn=1):
    p.rect(x - 2, y - 13, 5, 5, skin); p.rect(x - 2, y - 14, 5, 2, hair); p.rect(x - 2 if turn > 0 else x + 2, y - 13, 1, 3, hair)
    dark = tuple(int(v * 0.72) for v in coat)
    p.rect(x - 3, y - 8, 7, 8, coat); p.rect(x - 3 if turn > 0 else x + 2, y - 8, 2, 8, dark)
    p.rect(x + (3 if turn > 0 else -5), y - 6, 3, 2, skin)


def tavern():
    p = Pic(3); p.fade(0, H, (58, 36, 24), (84, 54, 34))
    for x in range(0, W, 43): p.rect(x, 0, 5, 40, (44, 27, 17)); p.rect(x, 0, 1, 40, (70, 46, 28))
    p.rect(0, 0, W, 4, (40, 24, 15)); p.rect(0, 4, W, 1, (74, 48, 29))
    p.rect(0, 40, W, 10, (66, 45, 32))
    for y in (43, 47): p.rect(0, y, W, 1, (52, 35, 25))
    for x in range(0, W, 23): p.rect(x + (y % 5), 40, 1, 10, (54, 36, 26))
    # shelves with amphorae and jugs
    for sx, n in ((12, 8), (226, 9)):
        for row, y in enumerate((17, 29)):
            p.rect(sx, y, n * 11, 2, (96, 62, 36)); p.rect(sx, y + 2, n * 11, 1, (36, 22, 14))
            for k in range(n):
                if p.r.random() < 0.85: amphora(p, sx + 5 + k * 11, y, p.r.choice([(176, 98, 56), (158, 84, 50), (192, 120, 72), (128, 74, 50), (90, 104, 84)]))
    # the counter with its jars let into the stone
    p.rect(118, 27, 92, 15, (150, 60, 44)); p.rect(114, 24, 100, 4, (206, 194, 172)); p.rect(114, 28, 100, 1, (120, 108, 92))
    for x in range(124, 206, 14): p.rect(x, 31, 9, 7, (186, 92, 60)); p.rect(x + 1, 32, 7, 5, (120, 44, 34))
    for x in range(126, 206, 20): p.rect(x, 24, 11, 2, (70, 40, 28)); p.rect(x + 1, 24, 9, 1, (150, 90, 40))
    man(p, 164, 24, (188, 170, 140))
    # a table with cups and dice
    p.rect(30, 34, 56, 3, (120, 80, 48)); p.rect(30, 37, 56, 1, (60, 38, 24)); p.rect(35, 38, 3, 10, (84, 54, 34)); p.rect(78, 38, 3, 10, (84, 54, 34))
    man(p, 24, 44, (118, 42, 34)); man(p, 93, 44, (72, 88, 66), turn=-1); man(p, 60, 33, (150, 132, 100), hair=(110, 84, 50))
    for x in (40, 72): p.rect(x, 31, 3, 3, (178, 112, 60)); p.dot(x, 31, (210, 150, 90))
    for x in (50, 54, 66): p.rect(x, 32, 2, 2, (236, 226, 204))
    p.rect(258, 36, 46, 3, (120, 80, 48)); p.rect(262, 39, 3, 9, (84, 54, 34)); p.rect(297, 39, 3, 9, (84, 54, 34)); man(p, 250, 45, (86, 74, 110)); man(p, 311, 45, (160, 120, 60), turn=-1); p.rect(276, 33, 3, 3, (178, 112, 60)); p.rect(286, 33, 6, 3, (200, 160, 96))
    p.grain(4)
    for x in (58, 136, 200, 282):
        p.rect(x, 5, 1, 5, (30, 18, 12)); p.rect(x - 2, 10, 5, 2, (150, 100, 40)); p.dot(x, 9, (255, 236, 150)); p.glow(x, 11, 46 if x in (58, 282) else 38, (104, 68, 26), 1.0)
    p.save('tavern')


def baths():
    p = Pic(5); p.fade(0, 34, (176, 186, 178), (214, 208, 186))
    # vault with coffers, windows full of light
    for k in range(6):
        x = 6 + k * 58
        p.rect(x, 5, 46, 26, (226, 216, 192)); p.d.pieslice([x + 8, 3, x + 37, 32], 180, 360, fill=(190, 222, 232)); p.rect(x + 8, 17, 30, 11, (206, 232, 238))
        for g in (15, 22, 29): p.rect(x + g, 5, 1, 23, (168, 158, 134))
        p.rect(x + 8, 17, 30, 1, (168, 158, 134))
    p.rect(0, 0, W, 4, (168, 120, 58)); p.rect(0, 4, W, 1, (112, 76, 38)); p.rect(0, 30, W, 3, (182, 96, 70)); p.rect(0, 33, W, 1, (120, 58, 44))
    for k in range(7): p.column(-1 + k * 58, 9, 32, 7, (240, 234, 218), (160, 148, 128), (206, 170, 84))
    # the pool
    for y in range(34, H):
        u = (y - 34) / 16; p.d.line([0, y, W, y], fill=(round(70 - 26 * u), round(170 - 52 * u), round(178 - 38 * u)))
    for _ in range(150):
        x, y = p.r.randrange(W), p.r.randrange(35, H); n = p.r.randrange(3, 12); p.rect(x, y, n, 1, (140, 214, 214) if p.r.random() < 0.6 else (44, 122, 134))
    for k in range(7): p.rect(-1 + k * 58, 35, 7, 9, (112, 182, 182))
    # marble steps, bathers
    p.rect(0, 33, 40, 4, (232, 226, 212)); p.rect(0, 37, 30, 4, (214, 206, 190)); p.rect(0, 41, 20, 4, (196, 188, 172)); p.rect(304, 33, 40, 4, (232, 226, 212)); p.rect(314, 37, 30, 4, (214, 206, 190))
    for x, y, h in ((92, 42, (60, 40, 26)), (112, 44, (150, 146, 140)), (206, 41, (40, 28, 22)), (238, 45, (120, 84, 44))):
        p.rect(x - 2, y - 6, 5, 5, (206, 158, 122)); p.rect(x - 2, y - 7, 5, 2, h); p.rect(x - 4, y - 1, 9, 2, (198, 148, 112)); p.rect(x - 6, y + 1, 13, 1, (190, 236, 234))
    man(p, 22, 33, (236, 232, 222)); man(p, 322, 33, (220, 200, 160), turn=-1)
    p.grain(3)
    for x, y, r in ((70, 30, 44), (170, 28, 60), (270, 30, 46)): p.glow(x, y, r, (52, 54, 50), 0.8)
    p.save('baths')


def cypress(p, x, y, h):
    for k in range(h):
        w = max(1, min(5, k // 3 + 1)); p.rect(x - w // 2, y - h + k, w, 1, (38, 58, 40) if (k + w) % 3 else (48, 72, 46))


def temple():
    p = Pic(7); p.fade(0, 42, (74, 62, 104), (236, 158, 96)); p.rect(0, 40, W, 10, (150, 126, 104))
    for x, y, r in ((40, 38, 60), (300, 39, 70), (190, 44, 90)): p.d.ellipse([x - r, y - 8, x + r, y + 30], fill=(122, 84, 96))
    p.rect(0, 40, W, 10, (168, 146, 122))
    for y in (43, 46): p.rect(0, y, W, 1, (140, 120, 100))
    for x in (18, 30, 44, 70, 268, 292, 308, 330): cypress(p, x, 42, p.r.randrange(20, 32))
    # the temple of Iuppiter
    x0, w = 112, 120
    p.rect(x0 - 8, 38, w + 16, 4, (206, 192, 170)); p.rect(x0 - 12, 42, w + 24, 4, (190, 176, 154)); p.rect(x0 - 16, 46, w + 32, 4, (174, 160, 140))
    p.rect(x0 + 2, 18, w - 4, 20, (92, 48, 44)); p.rect(x0 + 48, 21, 24, 17, (52, 30, 30)); p.rect(x0 + 50, 23, 20, 15, (120, 82, 40)); p.rect(x0 + 59, 23, 2, 15, (74, 48, 26))
    for k in range(6): p.column(x0 + 2 + k * 22, 20, 38, 6, (246, 236, 216), (170, 146, 126), (222, 178, 80))
    p.rect(x0 - 3, 13, w + 6, 4, (232, 222, 200)); p.rect(x0 - 3, 16, w + 6, 1, (176, 120, 60))
    p.d.polygon([(x0 - 5, 12), (x0 + w + 4, 12), (x0 + w // 2, 0)], fill=(222, 208, 184)); p.d.line([(x0 - 5, 12), (x0 + w // 2, 0), (x0 + w + 4, 12)], fill=(210, 160, 70)); p.rect(x0 + w // 2 - 4, 5, 9, 6, (214, 168, 74)); p.rect(x0 + w // 2 - 9, 7, 19, 1, (214, 168, 74))
    # altar, fire, priest, the ox
    p.rect(66, 36, 18, 9, (222, 212, 194)); p.rect(64, 34, 22, 2, (240, 230, 210)); p.rect(66, 40, 18, 1, (170, 120, 60))
    for k, c in enumerate(((255, 214, 96), (246, 150, 50), (220, 88, 36))): p.d.polygon([(69 + k, 34), (81 - k, 34), (75, 26 + k * 2)], fill=c)
    for k in range(12): p.d.ellipse([72 + k * 1.6, 22 - k * 2, 77 + k * 2.4, 27 - k * 2], fill=tuple(int(a + (b - a) * k / 12) for a, b in zip((196, 176, 168), (136, 108, 122))))
    man(p, 96, 46, (238, 232, 220), hair=(200, 196, 188), turn=-1); man(p, 54, 47, (150, 54, 44))
    p.rect(258, 34, 18, 8, (232, 224, 210)); p.rect(274, 31, 6, 6, (222, 212, 196)); p.dot(279, 30, (120, 96, 60)); p.dot(280, 29, (120, 96, 60)); p.rect(260, 42, 2, 5, (190, 178, 160)); p.rect(272, 42, 2, 5, (190, 178, 160)); p.rect(263, 33, 7, 2, (196, 60, 48)); man(p, 288, 47, (120, 92, 60), turn=-1)
    p.grain(3); p.glow(75, 32, 40, (110, 66, 20), 1.0); p.save('temple')


def library():
    p = Pic(9); p.fade(0, H, (120, 82, 52), (96, 62, 40))
    p.rect(0, 0, W, 4, (206, 176, 112)); p.rect(0, 4, W, 1, (120, 84, 44))
    # pigeon-holes full of scrolls between marble pillars
    for s in range(5):
        x = 8 + s * 68
        if s == 2: continue
        p.rect(x, 6, 56, 34, (88, 56, 34)); p.rect(x, 6, 56, 1, (150, 104, 60))
        for row in range(4):
            for c in range(7):
                hx, hy = x + 2 + c * 8 - (0 if c < 7 else 0), 8 + row * 8
                p.rect(hx, hy, 6, 6, (40, 25, 17))
                for (ox, oy) in ((0, 3), (3, 3), (1, 0), (4, 1)):
                    if p.r.random() < 0.8:
                        col = p.r.choice([(236, 220, 180), (222, 202, 158), (242, 230, 200), (206, 182, 138)]); p.rect(hx + ox, hy + oy, 2, 2, col); p.dot(hx + ox + 1, hy + oy + 1, tuple(int(v * 0.72) for v in col))
                if p.r.random() < 0.18: p.rect(hx + 2, hy + 5, 1, 3, (170, 40, 34))
    # niche with a bust in the middle
    p.rect(142, 5, 60, 36, (222, 212, 192)); p.d.pieslice([152, 5, 191, 44], 180, 360, fill=(134, 54, 44)); p.rect(152, 24, 40, 16, (134, 54, 44))
    p.rect(166, 33, 12, 7, (206, 198, 182)); p.rect(164, 31, 16, 2, (236, 230, 216)); p.rect(166, 24, 12, 7, (240, 236, 226)); p.rect(169, 15, 7, 9, (244, 240, 230)); p.rect(168, 13, 8, 3, (206, 200, 188)); p.rect(169, 21, 6, 4, (212, 206, 194)); p.rect(166, 28, 4, 3, (212, 206, 194))
    for x in (0, 68, 136, 202, 270, 337): p.column(x, 8, 39, 6, (240, 232, 214), (166, 148, 126), (214, 172, 84))
    p.rect(0, 40, W, 10, (190, 172, 148))
    for x in range(-10, W, 20): p.d.polygon([(x, 50), (x + 10, 40), (x + 20, 50)], fill=(150, 78, 62)); p.d.polygon([(x + 10, 50), (x + 15, 45), (x + 20, 50)], fill=(206, 190, 166))
    # copyists at their desks
    for x, coat in ((44, (150, 120, 84)), (104, (92, 104, 120)), (238, (164, 70, 52)), (300, (110, 122, 84))):
        man(p, x, 45, coat); p.rect(x + 5, 37, 18, 2, (120, 78, 46)); p.rect(x + 7, 39, 2, 9, (84, 54, 32)); p.rect(x + 19, 39, 2, 9, (84, 54, 32)); p.rect(x + 7, 35, 9, 2, (244, 234, 206)); p.dot(x + 6, 35, (206, 182, 138)); p.dot(x + 16, 35, (206, 182, 138)); p.rect(x + 19, 34, 2, 3, (176, 120, 50)); p.dot(x + 19, 33, (255, 226, 130))
    p.grain(3)
    for x in (64, 124, 258, 320): p.glow(x, 33, 34, (96, 64, 24), 0.9)
    p.save('library')


if __name__ == '__main__':
    tavern(); baths(); temple(); library()
