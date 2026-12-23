"""Textures of the elephants' tower, cloth and head plate (256×128), see client/elephant/HowdahModel.java: howdah.png for the
war elephants of Carthage, own_<colour>.png for the player's own animal (cloth in his colour with a golden eagle).

    python3 tools/elephant_gear.py
"""
import os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/rebuildrome/textures/entity/elephant")
W, H = 256, 128
img = px = rnd = None

PURPLE, DARK, GOLD, PALE = (106, 42, 122), (78, 28, 92), (222, 176, 66), (240, 226, 196)
WOOD, PLANK, BEAM = (128, 86, 52), (150, 104, 64), (92, 58, 36)
BRONZE, BRONZE_D = (188, 134, 62), (132, 88, 38)
LEATHER = (96, 60, 38)


def shade(c, d):
    return tuple(max(0, min(255, int(v + d))) for v in c) + (255,)


def put(x, y, c, noise=7):
    if 0 <= x < W and 0 <= y < H:
        px[x, y] = shade(c, rnd.randint(-noise, noise))


def box(u, v, dx, dy, dz, paint):
    """Paints all six sides of a cube with paint(side, x, y, w, h); layout as in Minecraft."""
    sides = {"top": (u + dz, v, dx, dz), "bottom": (u + dz + dx, v, dx, dz), "right": (u, v + dz, dz, dy), "front": (u + dz, v + dz, dx, dy),
             "left": (u + dz + dx, v + dz, dz, dy), "back": (u + 2 * dz + dx, v + dz, dx, dy)}
    for name, (x0, y0, w, h) in sides.items():
        for y in range(h):
            for x in range(w):
                c = paint(name, x, y, w, h)
                if c is not None:
                    put(x0 + x, y0 + y, c)


TANIT = ["..###..", ".#...#.", ".#...#.", "..###..", "#######", "...#...", "..###..", ".#####.", "#######"]        # sign of Tanit


EAGLE = ["....##.....", "#...###...#", "##..##...##", "###.###.###", "###########", ".#########.", "..#######..", "....###....", "...#####...", "..#.#.#.#.."]
SIGN, MARK = TANIT, PALE


def sign(x, y, w, h):
    r, c = y - (h // 2 - 6), x - (w - len(SIGN[0])) // 2
    return 0 <= r < len(SIGN) and 0 <= c < len(SIGN[0]) and SIGN[r][c] == "#"


def cloth(side, x, y, w, h):
    if side == "bottom":
        return None
    if side == "top":
        return GOLD if x in (0, w - 1) else DARK if (x + y) % 6 == 0 else PURPLE
    if side in ("left", "right"):                                      # hangs down the flanks, fringe at the hem
        if y >= h - 2:
            return GOLD if x % 2 == 0 else None
        if y >= h - 4 or x in (0, w - 1) or y == h - 7:
            return GOLD
        return MARK if sign(x, y, w, h) else DARK if (x + y) % 8 == 0 else PURPLE
    if y >= h - 4:
        return None
    return GOLD if y in (h - 5, h - 6) or x in (0, w - 1) else PURPLE


def planks(side, x, y, w, h):
    if side in ("top", "bottom"):
        return BEAM if x % 5 == 0 else PLANK
    return BEAM if y in (0, h - 1) else WOOD


def wall(side, x, y, w, h):
    if side in ("top", "bottom"):
        return BEAM
    if y < 2 or y == h - 1:
        return BEAM
    if y == 3:
        return GOLD
    return BEAM if x % 6 == 5 else PLANK if (x // 6 + y // 3) % 2 else WOOD


def post(side, x, y, w, h):
    return GOLD if side == "top" or y < 2 else BEAM


def merlon(side, x, y, w, h):
    return GOLD if side == "top" else PURPLE if y == 1 else WOOD


def shield(side, x, y, w, h):
    if side not in ("front", "back") and side not in ("left", "right"):
        return BRONZE_D
    if w < 5:
        return BRONZE_D
    cx, cy = (w - 1) / 2, (h - 1) / 2
    d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    if d > w / 2 + 0.05:
        return None
    if d > w / 2 - 1.1:
        return BRONZE
    if SIGN is not TANIT:                                              # Roman: a boss and two wings
        return GOLD if d < 1.3 or abs(y - cy) < 0.6 else PURPLE
    return GOLD if d < 1.3 else PALE if 2.0 < d < 2.9 and y > cy - 1 else PURPLE     # disc over a crescent


def plate(side, x, y, w, h):
    if side != "front":
        return BRONZE_D
    if x in (0, w - 1) or y in (0, h - 1):
        return BRONZE_D
    cx = (w - 1) / 2
    if abs(x - cx) < 1:
        return GOLD
    if y > h * 0.55 and abs(x - cx) > w / 2 - (y - h * 0.55):
        return None
    return GOLD if (x + y) % 7 == 0 else BRONZE


def strap(side, x, y, w, h):
    return LEATHER


def paint(name):
    global img, px, rnd
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(7)
    box(0, 0, 28, 22, 26, cloth)                                       # 108 × 48
    box(0, 50, 24, 2, 22, planks)                                      # 92 × 24
    box(110, 0, 24, 11, 2, wall)                                       # 52 × 13
    box(110, 14, 2, 11, 18, wall)                                      # 40 × 29
    box(152, 14, 3, 18, 3, post)                                       # 12 × 21
    box(166, 14, 4, 3, 2, merlon)                                      # 12 × 5
    box(182, 14, 1, 9, 9, shield)                                      # 20 × 18
    box(110, 46, 14, 17, 1, plate)                                     # 30 × 18
    box(142, 46, 30, 3, 3, strap)                                      # 66 × 6
    img.save(os.path.join(OUT, name + ".png"))


os.makedirs(OUT, exist_ok=True)
paint("howdah")
SIGN, MARK = EAGLE, GOLD
for name, cloth_colour in {"purple": (91, 31, 107), "red": (158, 27, 27), "blue": (31, 63, 143), "cyan": (22, 96, 106), "green": (46, 107, 31),
                           "orange": (184, 96, 26), "white": (232, 226, 208), "black": (43, 43, 43)}.items():
    PURPLE, DARK = cloth_colour, tuple(int(v * 0.78) for v in cloth_colour)
    if name in ("white", "orange"):
        MARK = (122, 23, 18)
    else:
        MARK = GOLD
    paint("own_" + name)
