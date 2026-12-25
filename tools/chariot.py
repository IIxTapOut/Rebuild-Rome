"""Textures of the quadrigas: the car (parts in white take the colour of the stable) and the drivers of the four stables.

    python3 tools/chariot.py          -> assets/rebuildrome/textures/entity/stage/chariot.png, driver_0..4.png
"""
import math, os, random
from PIL import Image
from townsfolk import Skin, boxes, person, sandals, tunic, shade, LEATHER, GOLD, SKINS, HAIR, WOOL, PURPLE

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "src/main/resources/assets/rebuildrome/textures/entity/stage")
STABLES = [(238, 232, 218), (178, 44, 36), (52, 92, 160), (62, 134, 62), PURPLE]


def car():
    im = Image.new("RGBA", (128, 128), (0, 0, 0, 0)); px = im.load(); r = random.Random(5)

    def net(u, v, w, h, d, fn):
        for y in range(d + h):
            for x in range(2 * (w + d)):
                if y < d and not d <= x < d + 2 * w:
                    continue
                c = fn(x, y - d, w, h, d)
                if c:
                    px[u + x, v + y] = shade(c, r.uniform(0.93, 1.05))
    white = lambda x, y, w, h, d: (236, 236, 236) if y < 0 or 1 <= y < h - 1 else (205, 205, 205)
    wood = lambda x, y, w, h, d: (128, 88, 52) if (x + y) % 5 else (106, 70, 42)
    dark = lambda x, y, w, h, d: (92, 60, 38)
    gold = lambda x, y, w, h, d: (222, 178, 74) if (x // 2 + y) % 3 else (190, 146, 54)

    def relief(x, y, w, h, d):                                             # a wreath on the front, in light grey: takes the colour, stands out
        if d <= x < d + w and y >= 0:
            q = math.hypot(x - d - w / 2 + 0.5, (y - h / 2 + 0.5) * 1.1)
            if 2.6 < q < 3.9:
                return (255, 255, 255)
        return white(x, y, w, h, d)
    net(0, 0, 18, 10, 1, relief)                                           # front
    net(40, 0, 1, 8, 8, white)                                             # sides
    net(60, 0, 1, 4, 5, white)                                             # rails behind
    net(0, 12, 18, 1, 13, wood)                                            # floor
    net(0, 28, 20, 1, 2, gold)                                             # rim
    net(64, 12, 26, 1, 1, dark)                                            # axle
    net(0, 32, 1, 1, 34, dark)                                             # pole (its net is 70 wide)
    net(46, 28, 40, 1, 1, wood)                                            # yoke
    # wheel: 18 x 18, eight spokes, both sides of a box without width
    ox, oy, n = 100, 36, 18
    for y in range(n):
        for x in range(n):
            dx, dy = x - 8.5, y - 8.5; q = math.hypot(dx, dy); a = math.atan2(dy, dx)
            spoke = min(abs(math.sin(a - k * math.pi / 4)) for k in range(4)) * q < 0.75
            if q > 9.1:
                continue
            c = (120, 118, 116) if q > 8.0 else (138, 94, 54) if q > 6.4 else (200, 158, 66) if q < 2.0 else (152, 106, 62) if spoke else None
            if c:
                px[ox + x, oy + y] = px[ox - 18 + x, oy + y] = shade(c, r.uniform(0.92, 1.06))
    for x in range(4):                                                     # leather for the reins
        for y in range(4):
            px[124 + x, 60 + y] = shade((74, 46, 30), r.uniform(0.95, 1.05))
    im.save(os.path.join(OUT, "chariot.png"))


def driver(n):
    s = Skin(950 + n); b = boxes(False); c = STABLES[n]
    person(s, b, SKINS[[1, 3, 2, 4, 0][n]], HAIR[[0, 3, 1, 3, 2][n]], (66, 50, 36), beard=[0, 1, 0, 2, 0][n])
    sandals(s, b, boots=True)
    tunic(s, b, c, trim=GOLD if n == 4 else None, knee=5, sleeve=5, belt=None)
    if n < 4:
        for y in range(1, 9, 2):                                           # straps round the chest
            s.edge(b["coat"], y, shade(LEATHER, 0.9 if y % 4 == 1 else 1.1))
        s.fill(b["hat"], lambda side, x, y: (118, 76, 44) if side == "top" or side != "bottom" and y < (3 if side == "front" else 6) else None, noise=0.06)
        s.edge(b["hat"], 2, shade(c, 1.0))
    s.im.crop((0, 0, 64, 64)).save(os.path.join(OUT, f"driver_{n}.png"))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    car()
    for k in range(5):
        driver(k)
    print("chariot and 5 drivers")
