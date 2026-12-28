"""Paints the sheet all ships are clothed with (assets/rebuildrome/textures/entity/ships.png, 256 x 384, sixteen pixels to a block), see shipyard.py.

    python3 tools/ships/paint.py
"""
import math
import os

import numpy as np
from PIL import Image

W, H = 256, 384
OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/assets/rebuildrome/textures/entity/ships.png"))
im = np.zeros((H, W, 4), np.float32)
rnd = np.random.default_rng(753)


def rect(x, y, w, h, c, noise=0.0):
    a = np.array(list(c) + [255], np.float32)[None, None] * np.ones((h, w, 1), np.float32)
    if noise:
        a[..., :3] *= 1 + noise * (rnd.random((h, w, 1)) - 0.5) * 2
    im[y:y + h, x:x + w] = a
    return im[y:y + h, x:x + w]


def grain(w, h, amount=0.10, long=9):
    """Streaks along x."""
    n = rnd.random((h, w + long))
    k = np.cumsum(n, 1)
    s = (k[:, long:] - k[:, :-long]) / long
    return 1 + (s[:, :w, None] - 0.5) * 2 * amount * 1.8


# ------------------------------------------------------------------ timber
WOODS = {"cedar": (156, 104, 62), "pine": (186, 148, 96), "tar": (78, 56, 42)}
Y = {}                                                                     # where everything lies: name -> y (strips) or (x, y, w, h)
y = 0
for name, c in WOODS.items():
    Y[name] = y
    for k in range(4):                                                     # four strakes, eight pixels high each
        a = rect(0, y, W, 8, c)
        a[..., :3] *= grain(W, 8) * (0.93 + 0.14 * rnd.random())
        a[0, :, :3] *= 1.16; a[6, :, :3] *= 0.86; a[7, :, :3] *= 0.58
        x = int(rnd.integers(10, 40))
        while x < W:                                                       # butts and treenails
            a[1:7, x, :3] *= 0.62
            for dx in (-2, 2):
                if 0 <= x + dx < W:
                    a[2, x + dx, :3] *= 0.7; a[5, x + dx, :3] *= 0.7
            x += int(rnd.integers(44, 84))
        for x in range(7, W, 16):
            a[3 + (x // 16) % 2, x, :3] *= 0.74
        y += 8
Y["deck"] = y
for k in range(8):                                                         # deck: planks four pixels wide
    a = rect(0, y, W, 4, (192, 156, 104))
    a[..., :3] *= grain(W, 4, 0.12) * (0.92 + 0.16 * rnd.random())
    a[3, :, :3] *= 0.66
    for x in range(int(rnd.integers(0, 40)), W, 56):
        a[:3, x, :3] *= 0.66
    y += 4

# ------------------------------------------------------------------ painted bands, eight pixels high
def band(name, ground, draw):
    global y
    a = rect(0, y, W, 8, ground, 0.05)
    for x in range(W):
        for j in range(8):
            c = draw(x, j)
            if c is not None:
                a[j, x, :3] = np.array(c) * (0.96 + 0.08 * rnd.random())
    a[7, :, :3] *= 0.7; a[0, :, :3] *= 1.08
    Y[name] = y
    y += 8


GOLD, WHITE, RED, BLUE, PURPLE, OCHRE, GREEN, BLACK = (226, 180, 72), (232, 226, 210), (158, 44, 36), (44, 84, 140), (112, 44, 104), (202, 146, 60), (70, 112, 66), (40, 36, 38)
MEANDER = ["XXXXXXX.", "X.....X.", "X.XXX.X.", "X.X...X.", "X.XXXXX.", "X......."]
band("red", RED, lambda x, j: GOLD if 1 <= j <= 6 and MEANDER[j - 1][x % 8] == "X" else None)
band("blue", BLUE, lambda x, j: WHITE if abs((j - 3.5) - 2.2 * math.sin(x * math.pi / 8)) < 0.9 else GOLD if j in (0,) else None)
band("purple", PURPLE, lambda x, j: GOLD if (x % 12 - 6) ** 2 + (j - 3.5) ** 2 < 5 else WHITE if j in (0, 6) else None)
band("ochre", OCHRE, lambda x, j: RED if (x + j) % 8 < 2 or (x - j) % 8 < 2 else None)
band("green", GREEN, lambda x, j: OCHRE if j in (1, 5) else WHITE if j == 3 and x % 4 == 0 else None)
band("check", WHITE, lambda x, j: BLACK if (x // 4 + j // 4) % 2 else None)
band("plainred", RED, lambda x, j: None)
band("plainblue", BLUE, lambda x, j: None)

# ------------------------------------------------------------------ cloth and other stuffs, 32 x 32
def tile(name, x, ground, draw=None, noise=0.06):
    a = rect(x, y, 32, 32, ground, noise)
    if draw:
        for j in range(32):
            for i in range(32):
                c = draw(i, j)
                if c is not None:
                    a[j, i] = (0, 0, 0, 0) if c == 0 else tuple(np.array(c[:3]) * (0.95 + 0.1 * rnd.random())) + (255,)
    Y[name] = (x, y, 32, 32)
    return a


def cloth(name, x, a, b, wide=16):
    t = tile(name, x, a, lambda i, j: b if b is not None and (i // wide) % 2 else None, 0.03)
    t[:, :, :3] *= (1 + 0.03 * np.sin(np.arange(32) * 2.1))[None, :, None]
    t[15, :, :3] *= 0.90; t[31, :, :3] *= 0.86; t[:, 0, :3] *= 0.90; t[:, 16, :3] *= 0.93      # seams
    for i in range(4, 32, 8):                                              # patches of leather the brails run through
        t[15:17, i:i + 2, :3] = (120, 82, 52)


LINEN = (228, 218, 192)
cloth("linen", 0, LINEN, None); cloth("sail_red", 32, (176, 52, 42), LINEN); cloth("sail_blue", 64, LINEN, (64, 104, 158)); cloth("sail_purple", 96, (124, 52, 112), LINEN)
cloth("sail_ochre", 128, LINEN, (206, 150, 66)); cloth("sail_plainred", 160, (170, 48, 40), None); cloth("leather", 192, (134, 96, 64), None); cloth("sail_green", 224, LINEN, (96, 128, 82), 8)
y += 32
tile("roof", 0, (176, 92, 62), lambda i, j: (120, 58, 40) if j % 8 == 7 else (196, 112, 78) if i % 8 in (2, 3) else (138, 70, 48) if i % 8 == 7 else None)
tile("mat", 32, (190, 164, 98), lambda i, j: (150, 124, 68) if (i // 2 + j // 2) % 2 else None)
tile("reed", 64, (176, 158, 92), lambda i, j: (112, 88, 46) if i % 16 in (0, 1) else (142, 126, 66) if j % 4 == 3 else (196, 180, 112) if j % 4 == 1 else None)       # bundles along x, bound every block
tile("wicker", 96, (150, 112, 66), lambda i, j: 0 if i % 8 in (2, 3, 4, 5) and j % 8 in (2, 3, 4, 5) else (120, 86, 48) if j % 8 == 7 or i % 8 == 7 else None)
tile("net", 128, (150, 138, 108), lambda i, j: None if (i + j) % 8 == 0 or (i - j) % 8 == 0 else 0)
tile("clay", 160, (186, 112, 74), lambda i, j: (160, 92, 60) if j % 16 == 5 else (204, 132, 92) if i % 16 in (3, 4) else None)
tile("sack", 192, (196, 176, 132), lambda i, j: (164, 144, 102) if (i + j) % 4 == 0 else (120, 96, 60) if j % 16 == 2 else None)
tile("barrel", 224, (150, 108, 64), lambda i, j: (70, 66, 66) if j % 16 in (3, 12) else (118, 82, 46) if i % 4 == 3 else None)
y += 32

# ------------------------------------------------------------------ signs on the sails, 48 x 48, painted on nothing
def sign(name, x, rows, colours):
    """Pixel picture, drawn with half or a third as many cells as pixels."""
    n = max(len(r) for r in rows)
    k = 48 / max(n, len(rows))
    for j in range(48):
        for i in range(48):
            a, b = int(j / k), int(i / k)
            ch = rows[a][b] if a < len(rows) and b < len(rows[a]) else "."
            if ch != ".":
                im[y + j, x + i, :3] = np.array(colours[ch]) * (0.94 + 0.1 * rnd.random()); im[y + j, x + i, 3] = 255
    Y[name] = (x, y, 48, 48)


WREATH = ["......GG....GG......", "....GGG......GGG....", "...GGOG......GOGG...", "..GGOG........GOGG..", "..GOG..........GOG..", ".GGG............GGG.", ".GOG....OOOO....GOG.", "GGG....OOOOOO....GGG", "GOG....OO..OO....GOG", "GG.....OO..OO.....GG",
          "GG.....OO..OO.....GG", "GOG....OO..OO....GOG", "GGG....OOOOOO....GGG", ".GOG....OOOO....GOG.", ".GGG............GGG.", "..GOG..........GOG..", "..GGOG........GOGG..", "...GGOGG....GGOGG...", "....GGGGGRRGGGGG....", "......GG.RR.GG......"]
AMPHORA = ["......OOOO......", ".......OO.......", "...OOO.OO.OOO...", "...O.O.OO.O.O...", "...O..OOOO..O...", "...OO.OOOO.OO...", "....OOOOOOOO....", "....OOOOOOOO....", "....OORRRROO....", "....OOOOOOOO....", ".....OOOOOO.....", ".....OOOOOO.....", "......OOOO......", "......OOOO......", ".......OO.......", ".......OO......."]
DOLPHIN = ["....................", "...........BBB......", "........BBBBBB......", ".....BBBBBBBBBBB....", "...BBBBBBBBBBBBBB...", "..BBBBBBBBBBBWBBBBB.", ".BBBBBBBWWWWWBBBBBBB", ".BBBBWWWWWWBBB...BBB", "BBBBWWWWBBBB........", "BBB......BBB........", "BB........BB........", "BB..................", "BBB.................", "BBBBB...............", ".BBB................", "..BB................", "....................", "WWWW..WWWW..WWWW..WW", "BBBBWWBBBBWWBBBBWWBB", "BBBBBBBBBBBBBBBBBBBB"]
PALMTREE = ["...GGG....GGG...", ".GGGGGG..GGGGGG.", "GGG..GGGGGG..GGG", "G...GGGGGGGG...G", "..GGG.GOOG.GGG..", ".GG..OOOOOO..GG.", ".G...O.OO.O...G.", ".......OO.......", ".......OO.......", ".......OO.......", ".......OO.......", ".......OO.......", "......OOOO......", ".....OOOOOO.....", "...YYYYYYYYYY...", "................"]
EYE = ["................", "................", "....LLLLLLLL....", "..LLLLLLLLLLLL..", ".LL..........LL.", "....KKKKKKKK....", "..KKWWWKKWWWKK..", ".KKWWWKKKKWWWKKK", ".KWWWWKKKKWWWWK.", "..KKWWWKKWWWKK..", "....KKKKKKKK....", ".....K..K.......", ".....K...K......", "....KK....K..KK.", "..........KKKK..", "................"]
sign("wreath", 0, WREATH, {"G": (74, 104, 56), "O": GOLD, "R": RED}); sign("amphora", 48, AMPHORA, {"O": (152, 74, 44), "R": (232, 214, 170)}); sign("dolphin", 96, DOLPHIN, {"B": (40, 78, 134), "W": (236, 236, 228)})
sign("palmtree", 144, PALMTREE, {"G": (236, 214, 150), "O": GOLD, "Y": GOLD}); sign("udjat", 192, EYE, {"L": (52, 96, 138), "K": (32, 30, 34), "W": (240, 236, 220)})
y += 48

# ------------------------------------------------------------------ small things, 16 x 16
def bit(name, i, ground, draw=None, noise=0.06):
    a = rect(i * 16, y, 16, 16, ground, noise)
    if draw:
        for j in range(16):
            for k in range(16):
                c = draw(k, j)
                if c is not None:
                    a[j, k] = (0, 0, 0, 0) if c == 0 else tuple(c) + (255,)
    Y[name] = (i * 16, y, 16, 16)


bit("rope", 0, (150, 124, 84), lambda i, j: (112, 90, 56) if (i + j) % 4 == 0 else None); bit("gold", 1, (228, 182, 74), lambda i, j: (250, 220, 130) if (i + 2 * j) % 11 == 0 else (186, 138, 48) if j % 8 == 7 else None); bit("bronze", 2, (176, 118, 66), lambda i, j: (214, 160, 100) if (i * 3 + j) % 13 == 0 else (112, 132, 104) if (i * 7 + j * 5) % 19 == 0 else None)
bit("iron", 3, (92, 90, 94)); bit("stone", 4, (168, 160, 148), None, 0.12); bit("black", 5, (44, 38, 38))
bit("eye", 6, (236, 230, 214), lambda i, j: 0 if ((i - 7.5) / 8) ** 2 + ((j - 7.5) / 5.4) ** 2 > 1 else (34, 30, 34) if ((i - 7.5) / 8) ** 2 + ((j - 7.5) / 5.4) ** 2 > 0.72 or math.hypot(i - 7.5, j - 7.5) < 2.1 else (172, 60, 44) if math.hypot(i - 7.5, j - 7.5) < 4 else None)
bit("grain_", 7, (214, 176, 84), lambda i, j: (176, 134, 52) if (i * 5 + j * 3) % 7 == 0 else None, 0.12); bit("fish", 8, (150, 164, 176), lambda i, j: (96, 112, 128) if (i // 2 + j) % 4 == 0 else (210, 216, 220) if (i + j * 3) % 9 == 0 else None); bit("lamp", 9, (250, 214, 130), lambda i, j: (110, 82, 50) if i % 15 == 0 or j % 15 == 0 or i == 8 else None)
bit("white", 10, (232, 228, 216)); bit("horse", 11, (142, 92, 58), lambda i, j: (112, 70, 42) if (i + j * 2) % 9 == 0 else None); bit("water", 12, (62, 110, 150)); bit("linenflag", 13, (170, 46, 40)); bit("shield", 14, (170, 48, 40), lambda i, j: 0 if math.hypot(i - 7.5, j - 7.5) > 7.9 else GOLD if math.hypot(i - 7.5, j - 7.5) > 6.4 or math.hypot(i - 7.5, j - 7.5) < 2.2 else None)
bit("reedend", 15, (196, 178, 108), lambda i, j: (128, 106, 56) if (i % 4 == 0) ^ (j % 4 == 0) else None)
y += 16

# ------------------------------------------------------------------ sailors, 32 x 32 each: head front, side, back and top; body; arm; leg
def sailor(i, skin, hair, tunic, belt, beard=False, cap=None):
    x0 = i * 32
    s, h, t = np.array(skin, np.float32), np.array(hair, np.float32), np.array(tunic, np.float32)

    def r(x, yy, w, hh, c, n=0.05):
        rect(x0 + x, y + yy, w, hh, c, n)
    for k in range(4):                                                     # head
        r(k * 8, 0, 8, 8, skin); r(k * 8, 0, 8, 2, cap or hair)
    r(16, 0, 8, 6, cap or hair); r(24, 0, 8, 8, cap or hair); r(8, 2, 3, 3, hair)
    for ex in (1, 5):                                                      # eyes
        rect(x0 + ex, y + 4, 2, 1, (240, 240, 236)); rect(x0 + ex + (1 if ex == 1 else 0), y + 4, 1, 1, (60, 44, 36))
    rect(x0 + 3, y + 5, 2, 1, tuple(s * 0.82))
    if beard:
        r(0, 6, 8, 2, hair); r(8, 6, 6, 2, hair)
    else:
        rect(x0 + 3, y + 6, 2, 1, tuple(s * 0.7))
    r(0, 8, 8, 12, tunic); r(0, 14, 8, 1, belt); r(8, 8, 8, 12, tuple(t * 0.93)); r(8, 14, 8, 1, belt)
    for q in range(0, 8, 3):
        im[y + 15:y + 20, x0 + q, :3] *= 0.86
    r(16, 8, 4, 12, skin); r(16, 8, 4, 4, tunic)
    r(20, 8, 4, 12, skin); r(20, 8, 4, 3, tunic); r(20, 17, 4, 3, (96, 66, 42))
    Y[f"man{i}"] = (x0, y, 32, 32)


sailor(0, (206, 154, 116), (70, 48, 34), (204, 196, 172), (112, 72, 44), True)
sailor(1, (214, 164, 126), (44, 34, 30), (164, 60, 46), (84, 56, 38))
sailor(2, (196, 142, 104), (52, 38, 32), (72, 104, 146), (190, 150, 80), True)
sailor(3, (170, 114, 78), (30, 24, 24), (226, 220, 204), (196, 152, 60), False, (30, 26, 30))
sailor(4, (184, 128, 90), (36, 28, 26), (120, 56, 108), (216, 176, 82), True, (150, 50, 44))
sailor(5, (224, 180, 146), (176, 124, 66), (92, 108, 66), (90, 62, 40), True)
sailor(6, (222, 176, 140), (120, 80, 46), (128, 92, 60), (70, 50, 36), True, (150, 128, 84))
sailor(7, (202, 150, 112), (90, 90, 90), (180, 150, 96), (100, 70, 44), True, (196, 176, 112))
y += 32

# ------------------------------------------------------------------ foam: whole pixels, fewer and fewer of them. Upper half: a band that is thickest near its inner edge; lower half: what the stern leaves behind, thick in the middle
for k, dense in enumerate((0.66, 0.50, 0.36, 0.25, 0.15, 0.08)):
    n = rnd.random((32, 32))
    q = sum(np.roll(np.roll(n, a, 0), b, 1) for a in (0, 1) for b in (-2, -1, 0, 1, 2)) / 10 * 0.62 + n * 0.38            # streaks along the way
    q = (q.argsort(axis=None).argsort() / q.size).reshape(q.shape)
    v = (np.arange(16) + 0.5) / 16
    edge = np.concatenate([np.minimum(1, v / 0.10) * np.clip(1.25 * (1 - v) ** 1.1, 0, 1), np.sin(np.pi * v) ** 1.2])[:, None]
    a = rect(k * 32, y, 32, 32, (238, 246, 250), 0.03)
    a[..., 3] = np.where(q < dense * edge, 255, 0)
    a[..., :3] *= np.where(q < dense * edge * 0.55, 1.0, 0.86)[..., None]
    Y[f"foam{k}"] = (k * 32, y, 32, 32)
y += 32
assert y <= H, y

if __name__ == "__main__":
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    Image.fromarray(np.clip(im, 0, 255).astype(np.uint8), "RGBA").save(OUT)
    print("wrote", OUT, y)
