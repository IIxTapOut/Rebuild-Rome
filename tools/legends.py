#!/usr/bin/env python3
"""Draws the item pictures of the legendary weapons and armour (tomb/Legend) and what is worn of them.

    python3 tools/legends.py [preview.png]

Everything is drawn here from scratch, pixel by pixel. Weapons lie on the diagonal with the grip at the lower left, as long as the ordinary
weapon they take their place of, so that they sit in the hand the same way (models inherit its display settings).
"""
import math, os, sys
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src/main/resources/assets/rebuildrome/textures/")
INK = (24, 18, 20)


def hexes(s): return [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in s.split()]


# dark to light
GOLD = hexes("5A3208 8E5A12 C98A1E F0BE3C FFE68A FFF8D2")
STEEL = hexes("2B3038 565E6B 8A94A3 BCC6D2 E6EDF4 FFFFFF")
BRONZE = hexes("3B1E0C 6E3C16 A3642A CF9345 EBC27A FBE6B4")
IVORY = hexes("5B4A36 8F7A5A C4B08A E6D8B6 F8F0DA FFFFFF")
RED = hexes("3E060A 6E0D12 A31A1C CC3A2C E86A4E FFB090")
NIGHT = hexes("08080D 14141E 242436 3A3A56 5C5C86 9090C0")
GREEN = hexes("0B2A18 17502B 2A8044 4DB465 8CE28E D6FFC6")
BLUE = hexes("0A1A3C 14346E 2458A8 3E86D8 7CB8F4 D4ECFF")
WOOD = hexes("2A160A 4A2A14 6E4422 946338 BC8A56 DDB484")
FUR = hexes("4A2608 7A4412 A8681E CE9232 E8BA5C F8DE9A")
MANE = hexes("2A1204 4E240A 7A3C12 9E561C C07A30 E0A45A")
VIOLET = hexes("1E0A34 3E1668 6A2AA8 9A50DC C890FF F0DCFF")


class Pic:
    def __init__(self, n): self.n = n; self.px = {}

    def put(self, x, y, c, a=255):
        if 0 <= x < self.n and 0 <= y < self.n: self.px[(x, y)] = (*c, a)

    def outline(self, c=INK, keep=()):
        """A dark line around everything, as Minecraft's items have it; inside colours stay."""
        for (x, y) in list(self.px):
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if q not in self.px and 0 <= q[0] < self.n and 0 <= q[1] < self.n and q not in keep:
                    self.px[q] = (*c, 254)
        return self

    def image(self):
        im = Image.new("RGBA", (self.n, self.n))
        for p, c in self.px.items(): im.putpixel(p, (*c[:3], 255 if c[3] >= 254 else c[3]))
        return im


def diagonal(p, start, end, part, bend=None):
    """Colours every pixel near the line start→end (pixels, y down). part(t, w): t = way along the line in pixels, w = distance to the
    upper left (−) or lower right (+); returns a colour or None. bend(t) moves the middle line sideways."""
    (x0, y0), (x1, y1) = start, end
    L = math.hypot(x1 - x0, y1 - y0)
    ux, uy = (x1 - x0) / L, (y1 - y0) / L
    for y in range(p.n):
        for x in range(p.n):
            dx, dy = x + .5 - x0, y + .5 - y0
            t, w = dx * ux + dy * uy, -(dx * uy - dy * ux)
            c = part(t, w - (bend(t) if bend else 0))
            if c: p.put(x, y, c)


def shade(ramp, w, half):
    """Light falls from the upper left."""
    k = (w + half) / (2 * half)                                        # 0 = lit edge … 1 = shaded edge
    return ramp[max(0, min(len(ramp) - 1, int(round((len(ramp) - 1) * (0.92 - 0.72 * k)))))]


def disc(p, cx, cy, r, ramp, sy=1.0):
    for y in range(p.n):
        for x in range(p.n):
            dx, dy = x + .5 - cx, (y + .5 - cy) / sy
            if dx * dx + dy * dy <= r * r:
                k = (dx + dy) / (2 * r) + .5
                p.put(x, y, ramp[max(0, min(len(ramp) - 1, int(round((len(ramp) - 1) * (0.95 - 0.75 * k)))))])


def sprite(p, x0, y0, rows, pal):
    for j, r in enumerate(rows):
        for i, ch in enumerate(r):
            if ch != "." and ch != " ": p.put(x0 + i, y0 + j, pal[ch])


# ------------------------------------------------------------------------------------------------ weapons

def gladius_romuli():
    """The founder's sword: golden she-wolf as a pommel, ivory grip, a blade with a line of gold."""
    p = Pic(32)
    def part(t, w):
        a = abs(w)
        if 3.4 <= t < 8.2 and a < 1.25: return shade(IVORY, w, 1.3) if int(t * 1.05) % 2 else IVORY[1]
        if 8.2 <= t < 9.6 and a < 3.9: return shade(GOLD, w, 3.9)
        if 9.6 <= t < 11 and a < 3.1: return shade(GOLD, w, 3.1) if a > 1 else RED[3]
        if 11 <= t < 26.4:
            half = 2.35 if t < 22 else 2.35 * (26.4 - t) / 4.4
            waist = 0.35 * math.sin((t - 11) / 11 * math.pi) if t < 22 else 0
            if a < half - waist:
                if a < 0.62 and t < 22.5: return GOLD[4] if int(t) % 3 else GOLD[2]
                return shade(STEEL, w, half) if a > .6 else STEEL[4]
        return None
    diagonal(p, (1, 31), (31, 1), part)
    sprite(p, 0, 26, [".Gg..", "GLGg.", "GGLGg", "eGGg.", ".dg.."], {"G": GOLD[3], "g": GOLD[1], "L": GOLD[5], "e": RED[3], "d": GOLD[0]})
    return p.outline()


def spatha_brenni():
    """"Woe to the vanquished": a Celtic sword whose hilt is a man with raised arms, blue enamel, waves in the steel."""
    p = Pic(32)
    def part(t, w):
        a = abs(w)
        if 5.6 <= t < 9.4 and a < 1.3: return BLUE[3] if int(t) % 2 and a < .7 else shade(BRONZE, w, 1.3)
        if 10.6 <= t < 30:
            half = 1.95 if t < 25.5 else 1.95 * (30 - t) / 4.5
            if a < half:
                if a < 0.6: return STEEL[1] if (int(t * 1.1) // 2) % 2 else STEEL[2]
                return STEEL[4] if w < 0 else STEEL[2]
        return None
    diagonal(p, (1, 31), (31, 1), part)
    # arms and legs of the little man, his head between the arms
    def limbs(t, w):
        a = abs(w)
        if 9 <= t < 12.2 and abs(a - (1.4 + (t - 9) * 0.9)) < .8: return shade(GOLD, w, 4.5)
        if 2.2 <= t < 5.8 and abs(a - (1.2 + (5.8 - t) * 0.85)) < .8: return shade(GOLD, w, 4.5)
        return None
    diagonal(p, (1, 31), (31, 1), limbs)
    disc(p, 3.6, 28.4, 1.5, GOLD)
    return p.outline()


def harpe_persei():
    """The sickle sword that took Medusa's head: a snake winds round the grip, its eye is green."""
    p = Pic(16)
    rows = ["................", "........LLLm....", ".......Ll..mLs..", "............Lms.", "............Lms.", "............Lms.", "..........hLLms.", ".........hLLms..",
            "........hLms....", ".......hLms.....", "......ZLms......", ".....GzZs.......", "....zWG.........", "...WzG..........", "..GWz...........", ".gG............."]
    pal = {"L": STEEL[5], "l": STEEL[3], "m": STEEL[3], "s": STEEL[1], "h": STEEL[4], "Z": GREEN[4], "z": GREEN[3], "G": GREEN[1], "W": WOOD[2], "g": GOLD[3]}
    sprite(p, 0, 0, rows, pal)
    p.put(6, 10, GREEN[5]); p.put(1, 15, GOLD[3]); p.put(2, 15, GOLD[1])
    return p.outline()


def hasta_achillis():
    """The ash spear from Mount Pelion: a broad leaf of bronze that glows, golden rings, a red horse tail."""
    p = Pic(48)
    def part(t, w):
        a = abs(w)
        if t < 4 and a < 1.1: return shade(GOLD, w, 1.1)
        if t < 43.5 and a < .95:
            if 23 <= t < 30: return RED[2] if int(t) % 2 else RED[1]
            if int(t) in (12, 13, 34, 35): return GOLD[4] if w < 0 else GOLD[2]
            return WOOD[4] if w < 0 else WOOD[2]
        if 43.5 <= t < 46 and a < 1.9: return shade(GOLD, w, 1.9)
        if 46 <= t < 58.5:
            u = (t - 46) / 12.5
            half = 3.3 * math.sin(math.pi * min(1, u * .72 + .16)) ** 1.1 if u < .5 else 3.3 * (1 - (u - .5) / .5) ** .8
            if a < half: return BRONZE[5] if a < .6 else shade(BRONZE[1:], w, half)
        return None
    diagonal(p, (0, 48), (48, 0), part)
    def tail(t, w):
        if 37.5 <= t < 44 and .8 <= w < .9 + (44 - t) * .55 + (.6 if int(t) % 2 else 0): return RED[3] if int(w * 1.4 + t) % 2 else RED[2]
        return None
    diagonal(p, (0, 48), (48, 0), tail)
    return p.outline()


def rhomphaia_zalmoxis():
    """The Dacians' long blade: black steel with an edge of cold light, the dragon's head of their standard at the hilt."""
    p = Pic(32)
    bend = lambda t: 0 if t < 16 else -0.0165 * (t - 16) ** 2
    def part(t, w):
        a = abs(w)
        if t < 11.5 and a < 1.05: return (RED[1] if int(t) % 3 else GOLD[2]) if w > -.2 else (RED[3] if int(t) % 3 else GOLD[4])
        if 11.5 <= t < 36.5:
            half = 1.75 if t < 31 else 1.75 * (36.5 - t) / 5.5
            if a < half + .1:
                if w < -half + .85: return VIOLET[5] if t > 15 else VIOLET[4]
                if w < -half + 1.7: return VIOLET[3]
                return NIGHT[3] if int(t) % 5 else NIGHT[4]
        return None
    diagonal(p, (0, 32), (30.5, 0.5), part, bend)
    sprite(p, 5, 19, ["..Gl.", ".GLGg", "GeGGg", "LGGg.", ".gg.."], {"G": GOLD[3], "L": GOLD[5], "l": GOLD[4], "g": GOLD[1], "e": VIOLET[4]})
    return p.outline()


def arcus_ulixis(pull):
    """The bow nobody but Odysseus could string: horn and ivory, gold where the hand lies. pull 0–3: drawn how far."""
    p = Pic(32)
    # the bow lies as Minecraft's: grip at the upper left, string towards the lower right. Points along the diagonal frame:
    # s = way along the string (−1 … 1), d = distance of the bow from the string
    n = 15.2 - pull * 1.1
    cx, cy = 14.5 - pull * .3, 14.5 - pull * .3                          # middle between the tips
    ux, uy = math.sqrt(.5), -math.sqrt(.5)                              # along the string: lower left → upper right
    vx, vy = -math.sqrt(.5), -math.sqrt(.5)                             # towards the grip
    depth = 6.4 + pull * 1.5
    steps = 400
    off = 5.2
    pts = []
    for i in range(steps + 1):
        s = -1 + 2 * i / steps
        d = depth * (1 - abs(s) ** 2.1) + (1.9 * max(0, abs(s) - .82) / .18 if True else 0) - 0.9 * math.exp(-(s / .13) ** 2)
        x, y = cx + off + ux * s * n + vx * d, cy + off + uy * s * n + vy * d
        pts.append((s, x, y))
    tips = (pts[0][1:], pts[-1][1:])
    # string
    back = 1.0 + pull * 3.0
    mid = (cx + off - vx * (0 if pull == 0 else back), cy + off - vy * (0 if pull == 0 else back))
    for a, b in ((tips[0], mid), (mid, tips[1])):
        for i in range(200):
            k = i / 199
            p.put(int(a[0] + (b[0] - a[0]) * k), int(a[1] + (b[1] - a[1]) * k), IVORY[3] if i % 40 < 34 else IVORY[1])
    if pull:                                                            # the arrow: ivory shaft, golden head, red feathers
        gx, gy = pts[steps // 2][1:]
        hx, hy = gx + vx * 5.5, gy + vy * 5.5
        for i in range(300):
            k = i / 299
            p.put(int(mid[0] + (hx - mid[0]) * k), int(mid[1] + (hy - mid[1]) * k), WOOD[4])
        for (dx, dy, c) in ((0, 0, GOLD[5]), (1, 0, GOLD[3]), (0, 1, GOLD[3]), (1, 1, GOLD[2])): p.put(int(hx) + dx, int(hy) + dy, c)
        for k in (0, 1, 2):
            p.put(int(mid[0]) - k + 1, int(mid[1]) - k - 0, RED[3]); p.put(int(mid[0]) - k - 0, int(mid[1]) - k + 1, RED[2])
    for s, x, y in pts:
        a = abs(s)
        ramp = GOLD if a < .16 or .47 < a < .53 or a > .93 else (RED if a < .2 else IVORY if a > .53 else WOOD)
        for w, c in ((-.75, ramp[4]), (.05, ramp[3]), (.8, ramp[1])):
            p.put(int(x - vx * w), int(y - vy * w), c)
    return p.outline(keep=())


# ------------------------------------------------------------------------------------------------ armour, as it lies in the bag

def galea_plutonis():
    """The helm of the dark: black iron without a face, two cold lights in it, a crest like smoke."""
    p = Pic(32)
    for y in range(32):
        for x in range(32):
            dx, dy = x + .5 - 16, y + .5 - 16.5
            r = math.hypot(dx / 9.2, dy / 9.6)
            if y < 17 and r <= 1 or 17 <= y < 28 and abs(dx) <= 9.2 - max(0, y - 22) * .35:
                k = (dx + dy * .6) / 18 + .5
                p.put(x, y, NIGHT[max(0, min(5, int(4.7 - 4.2 * k)))])
    for y in range(14, 28):
        for x in range(32):
            a = abs(x + .5 - 16)
            if y < 18 and 1.5 < a < 6.6 - (y - 14) * .1 or y >= 18 and a < 1.2 + (y - 18) * .12: p.put(x, y, (4, 4, 8))
    for x in (12, 13, 18, 19): p.put(x, 16, VIOLET[4]); p.put(x, 15, VIOLET[5] if x in (12, 19) else VIOLET[3])
    for x in range(7, 25): p.put(x, 13, GOLD[2] if x % 3 else GOLD[4])
    for i in range(26):                                                # crest
        s = i / 25
        x, y = 16 + math.sin(s * 5) * .8 + (s - .3) * 5, 8.5 - math.sin(min(1, s * 1.15) * math.pi) * 6.5
        for k in range(3): p.put(int(x), int(y) + k, VIOLET[3 - k] if i % 3 else VIOLET[2])
    return p.outline()


def cassis_ateae():
    """The golden helmet of the Scythian king: a stag at full gallop beaten into the gold, a plume of white hair."""
    p = Pic(32)
    for y in range(32):
        for x in range(32):
            dx, dy = x + .5 - 16, y + .5 - 18
            if (y < 19 and math.hypot(dx / 10, dy / 10.5) <= 1) or 19 <= y < 23 and abs(dx) <= 10 or 23 <= y < 28 and 6 < abs(dx) <= 10 - (y - 23) * .3:
                k = (dx + dy) / 24 + .5
                p.put(x, y, GOLD[max(1, min(5, int(5.3 - 3.8 * k)))])
    for x in range(6, 26): p.put(x, 21, GOLD[1]); p.put(x, 22, RED[3] if x % 4 == 1 else GOLD[4])
    sprite(p, 9, 11, ["..........a.a.", "...........aa.", ".........aaad.", "..bbbbbbbbbd..", ".bbbbbbbbbb...", "b.bb....bb....", ".bb......bb...", "b..........b.."], {"a": GOLD[0], "b": GOLD[0], "d": GOLD[0]})
    for i in range(30):
        s = i / 29
        x, y = 16 + s * 9, 7 - math.sin(s * 2.6) * 5
        for k in range(4): p.put(int(x + k * .4), int(y) + k, IVORY[5 - k] if (i + k) % 3 else IVORY[2])
    for y in range(6, 9): p.put(15, y, GOLD[4]); p.put(16, y, GOLD[2])
    return p.outline()


def leonis_pellis():
    """The hide of the Nemean lion: its head is the hood, the paws are knotted before the chest."""
    p = Pic(32)
    disc(p, 16, 11, 10.2, MANE, .95)
    for i in range(20):
        a = i / 20 * 2 * math.pi
        x, y = 16 + math.cos(a) * 10.6, 11 + math.sin(a) * 10
        p.put(int(x), int(y), MANE[3 if i % 2 else 1])
    disc(p, 16, 11.5, 6.6, FUR, 1.0)
    for x in (8, 9, 22, 23): p.put(x, 3, FUR[3]); p.put(x, 4, FUR[2])
    for x in (12, 13, 19, 20): p.put(x, 9, INK)
    p.put(12, 9, GOLD[4]); p.put(19, 9, GOLD[4])
    for x in range(14, 18):
        for y in range(11, 14): p.put(x, y, FUR[5])
    p.put(15, 11, INK); p.put(16, 11, INK); p.put(15, 12, INK)
    for x in range(12, 20): p.put(x, 14, (60, 16, 16)); p.put(x, 15, (40, 8, 10))
    for x in (12, 14, 17, 19): p.put(x, 14, IVORY[5]); p.put(x, 15, IVORY[4]) if x in (12, 19) else None
    for y in range(18, 31):                                            # hide below, with paws
        half = 10.5 - abs(y - 21) * .22
        for x in range(32):
            dx = x + .5 - 16
            if abs(dx) < half and (x, y) not in p.px or abs(dx) < half and y > 20: p.put(x, y, shade(FUR[:5], dx + (1 if (x * 7 + y * 3) % 5 == 0 else 0), half))
    for sx in (-1, 1):
        for y in range(20, 28):
            for k in range(-2, 2): p.put(int(16 + sx * (6.5 - (y - 20) * .62)) + k, y, FUR[4 if k < 0 else 3])
        for k in (-2, 0, 1): p.put(int(16 + sx * 2) + k, 28, IVORY[5])
    return p.outline()


def talaria():
    """The sandals of Mercury: golden straps, a white wing at the heel of each."""
    p = Pic(32)
    def shoe(ox, oy, dark):
        g = lambda i: GOLD[max(0, i - dark)]
        for x in range(9, 27):
            p.put(ox + x, oy + 28, g(2)); p.put(ox + x, oy + 27, g(4 if x % 4 else 3))
        for i in range(12):                                            # the straps over the foot
            y = 26 - int(11 * (1 - i / 11) ** 1.5)
            for k in range(2): p.put(ox + 14 + i, oy + y - k, g(4 - 2 * k))
        for y in (24, 22): 
            for x in range(11, 22 - (26 - y)): p.put(ox + x, oy + y, g(3))
        for y in range(10, 27):
            for x in range(9, 14):
                if (x - 9 + (y // 2)) % 3 != 1 or x in (9, 13): p.put(ox + x, oy + y, g(5 if x < 11 else 3 if x < 13 else 2))
        for x in range(8, 15): p.put(ox + x, oy + 9, g(5)); p.put(ox + x, oy + 10, g(3))
        for f, (ln, y, lift) in enumerate(((9, 9, 1.05), (10, 12, .8), (9, 15, .55), (7, 18, .35), (5, 21, .2))):       # feathers
            for i in range(ln):
                yy = y - int(i * lift)
                for k in range(3): p.put(ox + 10 - i, oy + yy + k, IVORY[max(1, 5 - k - dark - (1 if i == ln - 1 else 0))])
    shoe(4, -3, 2)
    back = dict(p.px); p.px = {}
    shoe(0, 1, 0)
    front = p.outline().px
    q = Pic(32); q.px = back; q.outline(); q.px.update(front)
    return q


def ancile():
    """Texture of the shield that fell from heaven (64×64): front 0,0–27,40 · back 32,0–59,40 · rim 0,44."""
    im = Image.new("RGBA", (64, 64))
    for side in (0, 1):
        for y in range(40):
            for x in range(28):
                dx, dy = x + .5 - 14, y + .5 - 20
                waist = 13.6 - 3.6 * math.exp(-(dy / 4.2) ** 2)
                ell = 1 - (max(0, abs(dy) - 8) / 12.0) ** 2
                half = waist * math.sqrt(max(0, ell))
                if abs(dx) > half: continue
                edge = half - abs(dx) < 1.7 or abs(dy) > 18.2
                k = (dx / 14 + dy / 20) / 2 + .5
                if side == 0:
                    if edge: c = GOLD[max(1, min(5, int(5.2 - 3.4 * k)))]
                    else:
                        c = RED[max(1, min(4, int(4.2 - 2.8 * k)))]
                        r = math.hypot(dx, dy)
                        if r < 4.6: c = GOLD[max(1, min(5, int(5.6 - 4.5 * ((dx + dy) / 9 + .5))))]              # boss
                        if r >= 4.6:                                                        # rays of heaven, eight of them, straight
                            a = math.degrees(math.atan2(dy, dx)) % 45
                            if min(a, 45 - a) < (7 if r < 11 else 3.6) and r < 16: c = GOLD[4 if (dx + dy) < 0 else 2]
                        if abs(abs(dy) - 13.5) < .6 and abs(dx) < half - 3: c = GOLD[3]
                else:
                    c = WOOD[1 + (x // 3 + (1 if y % 9 == 0 else 0)) % 3] if not edge else BRONZE[2]
                    if abs(dy) < 1.6 or abs(dx) < 1.2 and abs(dy) < 8: c = RED[1]
                im.putpixel((x + 32 * side, y), (*c, 255))
    for x in range(64):
        for y in range(44, 48): im.putpixel((x, y), (*GOLD[3 if (x + y) % 5 else 4], 255))
    return im


# ------------------------------------------------------------------------------------------------ armour, as it is worn (LegendArmorModel)

class Skin:
    """A texture for boxes laid out as Minecraft does it: box(u, v, w, h, d, f), f(face, x, y) with faces top bottom right front left back."""
    def __init__(self, w, h): self.im = Image.new("RGBA", (w, h))

    def box(self, u, v, w, h, d, f):
        for name, x0, y0, fw, fh in (("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("right", u, v + d, d, h), ("front", u + d, v + d, w, h),
                                     ("left", u + d + w, v + d, d, h), ("back", u + d + w + d, v + d, w, h)):
            for y in range(fh):
                for x in range(fw):
                    c = f(name, x, y, fw, fh)
                    if c: self.im.putpixel((x0 + x, y0 + y), (*c[:3], c[3] if len(c) > 3 else 255))


def noise(x, y, s=0): return ((x * 73 + y * 151 + s * 37 + x * y * 11) % 97) / 97


def tone(ramp, k): return ramp[max(0, min(len(ramp) - 1, int(k * len(ramp))))]


def worn_galea():
    s = Skin(64, 64)
    def helm(face, x, y, w, h):
        k = .55 - y / h * .35 + (noise(x, y) - .5) * .12
        if face in ("top", "bottom"): return None if face == "bottom" else tone(NIGHT, .6 + (noise(x, y) - .5) * .15)
        if y == 2: return GOLD[4 if x % 3 == 0 else 2]
        if face == "front":
            m = abs(x + .5 - w / 2)
            if y == 3 and .9 < m < 3.2: return VIOLET[4] if m > 2 else VIOLET[5]
            if y == 4 and .9 < m < 3.2: return (6, 6, 12)
            if y >= 4 and m < 1: return (6, 6, 12)
        return tone(NIGHT, k)
    s.box(0, 0, 8, 8, 8, helm)
    def crest(face, x, y, w, h):                                       # smoke: the upper edge is frayed
        if face in ("right", "left"):
            top = 1.2 + 2.2 * noise(x, 3) + (abs(x - w * .45) / w) * 3
            if y < top: return None
            return tone(VIOLET, .75 - y / h * .7 + (noise(x, y, 5) - .5) * .25)
        return tone(VIOLET, .35) if face in ("front", "back") and y > 4 else None
    s.box(0, 16, 1, 8, 13, crest)
    s.box(32, 0, 9, 3, 2, lambda f, x, y, w, h: tone(NIGHT, .45 - y / h * .25) if y < 2 else GOLD[2])     # neck guard
    return s.im


def worn_cassis():
    s = Skin(64, 64)
    stag = ["......a.a...", ".......aa...", ".....aaad...", "bbbbbbbbd...", ".bbbbbbb....", "b..b...bb...", "..b......b.."]
    def helm(face, x, y, w, h):
        if face == "bottom": return None
        if face == "top": return tone(GOLD, .75 + (noise(x, y) - .5) * .2)
        if face == "front" and y >= 5: return None                     # the face is free
        if y == 4: return RED[3] if x % 3 == 1 else GOLD[1]
        if y == 7 and face != "back": return GOLD[1]
        return tone(GOLD, .82 - y / h * .5 + (noise(x, y) - .5) * .1)
    s.box(0, 0, 8, 8, 8, helm)
    s.box(32, 0, 6, 3, 6, lambda f, x, y, w, h: None if f == "bottom" else tone(GOLD, .9 - y / h * .4 + (noise(x, y) - .5) * .1))        # crown
    s.box(32, 9, 2, 4, 2, lambda f, x, y, w, h: tone(GOLD, .95 - y / h * .6))                                                      # socket of the plume
    def stagplate(face, x, y, w, h):                                    # beaten figure on both sides, a thin plate over the helmet
        if face not in ("right", "left"): return None
        row = stag[y] if y < len(stag) else ""
        i = x if face == "left" else w - 1 - x
        ch = row[i] if i < len(row) else "."
        return None if ch == "." else GOLD[5] if ch == "a" else BRONZE[0] if ch == "d" else BRONZE[1]
    s.box(0, 16, 9, 7, 12, stagplate)
    def plume(face, x, y, w, h):
        if face == "bottom" or face != "top" and h > 5 and y > h - 1 - 2.5 * noise(x, 1): return None
        return tone(IVORY, .95 - y / max(h, 1) * .55 + (noise(x, y, 2) - .5) * .35)
    s.box(0, 36, 3, 3, 6, plume)
    s.box(20, 36, 3, 11, 2, plume)
    return s.im


def worn_leonis():
    s = Skin(64, 64)
    def hide(face, x, y, w, h):
        k = .62 - y / h * .22 + (noise(x, y, 1) - .5) * .3
        return tone(FUR, k)
    def body(face, x, y, w, h):
        c = hide(face, x, y, w, h)
        if face == "front":
            m = abs(x + .5 - w / 2)
            if abs(m - (3.6 - y * .55)) < .75 and y < 7: return FUR[5] if y < 6 else IVORY[5]            # the paws, crossed before the chest
            if y in (6, 7) and m < 1.1: return GOLD[4 if y == 6 else 2]                                  # a golden clasp holds them
            if y == 10: return RED[2]
            if y == 11: return RED[1] if x % 2 else GOLD[3]
        elif y >= 10 and face not in ("top", "bottom"): return RED[2] if y == 10 else RED[1] if x % 2 else GOLD[3]
        return c
    s.box(16, 16, 8, 12, 4, body)
    def arm(face, x, y, w, h):
        if y > 5 + 2 * noise(x, 4) and face not in ("top", "bottom") or face == "bottom": return None
        return hide(face, x, y, w, h)
    s.box(40, 16, 4, 12, 4, arm)
    def cloak(face, x, y, w, h):
        if face == "bottom" or face in ("front", "back") and y > h - 2 - 3 * noise(x, 7): return None
        if face in ("front", "back") and 4 <= x <= 5 and y < h - 4: return MANE[2]                        # the darker line down the back
        return tone(FUR, .6 - y / h * .3 + (noise(x, y, 3) - .5) * .3)
    s.box(0, 40, 10, 17, 1, cloak)
    def mane(face, x, y, w, h):
        return tone(MANE, .72 - y / h * .4 + (noise(x, y, 4) - .5) * .4)
    s.box(24, 40, 8, 7, 4, mane)
    def head(face, x, y, w, h):
        if face == "front":
            if y == 1 and x in (1, w - 2): return INK
            if y == 1 and x in (0, w - 1): return GOLD[4]
            return tone(FUR, .75 - y / h * .25)
        return tone(FUR, .65 - y / h * .25 + (noise(x, y, 6) - .5) * .15)
    s.box(24, 52, 6, 5, 4, head)
    def snout(face, x, y, w, h):
        if face == "front" and y == 0 and 1 <= x <= w - 2: return INK
        if y == h - 1 and face in ("front", "left", "right"): return IVORY[5] if x % 2 == 0 else (60, 14, 14)
        return FUR[5]
    s.box(46, 40, 4, 3, 3, snout)
    s.box(46, 47, 2, 2, 1, lambda f, x, y, w, h: FUR[2] if f != "front" else MANE[1])                      # ears
    return s.im


def worn_talaria():
    s = Skin(64, 32)
    def shoe(face, x, y, w, h):
        if face == "top": return None
        if face == "bottom": return GOLD[1]
        if y >= 11: return GOLD[2 if y == 11 else 3]
        if y < 5: return None
        if y in (5, 8): return GOLD[4 if face == "front" else 3]        # two straps round the ankle, one down the shin, a plate at the heel
        if face == "front": return GOLD[5] if x in (1, 2) and y in (6, 7) else GOLD[3] if x in (1, 2) else GOLD[2] if y == 10 else None
        if face == "back": return GOLD[2] if x in (1, 2) else None
        return GOLD[3] if y == 10 - x // 2 and y > 8 else None
    s.box(0, 0, 4, 12, 4, shoe)
    def wing(face, x, y, w, h):                                        # five feathers, longest above; the box lies with its length along z
        if face not in ("right", "left"): return None
        i = x if face == "right" else w - 1 - x                       # 0 = tip at the back … w−1 = root at the heel
        i = w - 1 - i
        f = y // 2
        length = (10, 9, 7, 5)[min(3, f)]
        if i >= length: return None
        return IVORY[max(1, 5 - (y % 2) * 1 - (2 if i == length - 1 else 0) - (1 if (i + f) % 4 == 3 else 0))]
    s.box(20, 0, 1, 8, 10, wing)
    return s.im


WORN = {"galea_plutonis": worn_galea, "cassis_ateae": worn_cassis, "leonis_pellis": worn_leonis, "talaria": worn_talaria}

ITEMS = {"gladius_romuli": gladius_romuli, "spatha_brenni": spatha_brenni, "harpe_persei": harpe_persei, "hasta_achillis": hasta_achillis, "rhomphaia_zalmoxis": rhomphaia_zalmoxis,
         "arcus_ulixis": lambda: arcus_ulixis(0), "arcus_ulixis_0": lambda: arcus_ulixis(1), "arcus_ulixis_1": lambda: arcus_ulixis(2), "arcus_ulixis_2": lambda: arcus_ulixis(3),
         "galea_plutonis": galea_plutonis, "cassis_ateae": cassis_ateae, "leonis_pellis": leonis_pellis, "talaria": talaria}


def main():
    os.makedirs(OUT + "item/legend", exist_ok=True)
    pics = {n: f().image() for n, f in ITEMS.items()}
    pics["ancile"] = ancile()
    for n, im in pics.items(): im.save(OUT + f"item/legend/{n}.png")
    os.makedirs(OUT + "models/armor/legend", exist_ok=True)
    for n, f in WORN.items(): f().save(OUT + f"models/armor/legend/{n}.png")
    if len(sys.argv) > 1:
        W = Image.new("RGBA", (5 * 270, 3 * 270), (118, 122, 134, 255))
        for i, (n, im) in enumerate(pics.items()): W.alpha_composite(im.resize((256, 256), 0), ((i % 5) * 270 + 7, i // 5 * 270 + 7))
        W.convert("RGB").save(sys.argv[1])


if __name__ == "__main__": main()
