"""Texture of the travelling wagon (raeda): planks in dark red with a gilded edge, a canvas cover on hoops, wheels with iron tyres.

    python3 tools/carriage.py          -> assets/rebuildrome/textures/entity/stage/carriage.png
"""
import math, os, random
from PIL import Image
from townsfolk import shade

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/rebuildrome/textures/entity/stage")


def carriage():
    im = Image.new("RGBA", (256, 256), (0, 0, 0, 0)); px = im.load(); r = random.Random(11)

    def net(u, v, w, h, d, fn, noise=0.05):
        for y in range(d + h):
            for x in range(2 * (w + d)):
                if y < d and not d <= x < d + 2 * w:
                    continue
                c = fn(x, y - d, w, h, d)
                if c:
                    px[u + x, v + y] = shade(c, r.uniform(1 - noise, 1 + noise))
    dark = lambda x, y, w, h, d: (92, 60, 38)
    wood = lambda x, y, w, h, d: (128, 88, 52) if (x + y) % 5 else (104, 70, 42)

    def canvas(x, y, w, h, d):                                              # hoops show through, seams, a little dirt towards the bottom
        along = x % d if y >= 0 else (y + d)
        c = (226, 214, 184)
        if along % 8 == 1:
            c = (198, 182, 146)
        if along % 8 == 2:
            c = (240, 231, 206)
        if y >= h - 3 and h > 4:
            c = (196, 176, 138) if y < h - 1 else (166, 142, 104)
        return c

    def planks(x, y, w, h, d):                                              # painted boards with a gilded edge and rosettes
        if y < 0:
            return (106, 70, 42)
        if y == 0 or y == h - 1:
            return (214, 170, 70) if (x // 2) % 3 else (184, 140, 52)
        k = (x % 9) - 4
        if h >= 6 and abs(k) + abs(y - h // 2) <= 1:
            return (222, 180, 78)
        return (126, 34, 28) if y % 3 else (104, 26, 22)

    def crates(x, y, w, h, d):
        if y < 0 or x % 7 == 0 or y in (0, h - 1):
            return (104, 70, 42)
        return (158, 116, 70) if (x + 2 * y) % 5 else (140, 100, 58)

    def dusk(x, y, w, h, d):                                                # the inside behind the driver, with a curtain on either side
        k = min(x % w, w - 1 - x % w)
        return (140, 36, 30) if k < 3 + (y > h // 2) else (30, 22, 18)
    net(0, 0, 14, 1, 34, canvas)                                           # top of the cover
    net(96, 0, 20, 1, 36, wood)                                            # floor
    net(0, 38, 1, 15, 34, canvas)                                          # its sides
    net(72, 38, 1, 7, 36, planks)                                          # boards
    net(148, 38, 2, 2, 34, canvas)                                         # shoulders
    net(40, 90, 14, 8, 6, crates)
    net(84, 90, 16, 1, 5, wood)                                            # bench
    net(84, 98, 30, 1, 1, wood)                                            # yoke
    net(130, 90, 18, 15, 0, dusk, 0.03)
    net(170, 90, 18, 7, 1, planks)                                         # back
    net(170, 100, 18, 6, 1, planks)                                        # front
    net(40, 108, 1, 1, 36, dark)                                           # pole
    ox, oy, n = 18, 90 + 18, 18                                            # wheel as on the chariot
    for y in range(n):
        for x in range(n):
            dx, dy = x - 8.5, y - 8.5; q = math.hypot(dx, dy); a = math.atan2(dy, dx)
            spoke = min(abs(math.sin(a - k * math.pi / 5)) for k in range(5)) * q < 0.75
            if q > 9.1:
                continue
            c = (112, 110, 108) if q > 8.0 else (118, 78, 44) if q > 6.2 else (196, 154, 64) if q < 2.2 else (138, 94, 54) if spoke else None
            if c:
                px[ox + x, oy + y] = px[ox - 18 + x, oy + y] = shade(c, r.uniform(0.92, 1.06))
    for x in range(4):
        for y in range(4):
            px[250 + x, 250 + y] = shade((74, 46, 30), r.uniform(0.95, 1.05))
    im.save(os.path.join(OUT, "carriage.png"))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    carriage()
    print("carriage")
