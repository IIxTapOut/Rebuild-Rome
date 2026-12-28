"""The ships and boats of the drawn world (docs/systeme/schiffe.md), written to assets/rebuildrome/ships/<name>.ship.

    python3 tools/ships/shipyard.py [name ...] [--look picture.png]

Every people builds its own. Lengths are blocks; the water line is y = 0, the bow points to +z.
"""
import math
import os
import sys

from mesh import Ship, Y, curve, lerp, light, picture, write

OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/assets/rebuildrome/ships"))


def eyes(s, z, y, size=0.75, out=0.06):
    """The ship sees her way."""
    x0, ty, w, h = Y["eye"]
    for side in (1, -1):
        def P(dz, dy): return side * (s.width(z + dz, y + dy) + out), y + dy, z + dz
        a, b, c, d = P(-size / 2, -size / 2), P(size / 2, -size / 2), P(size / 2, size / 2), P(-size / 2, size / 2)
        uv = ((x0, ty + 16), (x0 + 16, ty + 16), (x0 + 16, ty), (x0, ty))
        s.hull.quad(*((a, b, c, d) if side < 0 else (d, c, b, a)), uv if side < 0 else uv[::-1])


def shrouds(s, z, top, feet, y0=None, rig=None, ladder=True):
    """Ropes from the masthead to the rail; on the first one a ladder."""
    for side in (1, -1):
        ends = []
        for f in feet:
            a = (side * (s.half(f) - 0.02), float(s.sheer(f)) + 0.12, f)
            s.rope(a, (0, top, z), rig); ends.append(a)
        if ladder and len(ends) > 1:
            a, b = ends[0], ends[1]
            n = int((top - a[1]) / 0.55)
            for k in range(1, int(n * 0.86)):
                t = k / n
                p, q = tuple(lerp(u, v, t) for u, v in zip(a, (0, top, z))), tuple(lerp(u, v, t) for u, v in zip(b, (0, top, z)))
                (rig or s.hull).tube([p, q], 0.03, Y["rope"], 3, False)


def cabin(s, z0, z1, w, h, deck, wall="ochre", roof="roof", door=True):
    """House on deck with a low roof of tiles or mats."""
    p = s.hull
    y0 = deck
    t = Y["pine"]
    p.box(-w, y0, z0, w, y0 + h, z1, (0, t, 256, 32), "tb")
    p.box(-w - 0.03, y0 + h - 0.5, z0 - 0.03, w + 0.03, y0 + h - 0.02, z1 + 0.03, Y[wall], "tb")
    r = Y[roof]
    e = 0.3
    p.patch((-w - e, y0 + h - 0.02, z1 + e), (-w - e, y0 + h - 0.02, z0 - e), (0, y0 + h + w * 0.5, z0 - e), (0, y0 + h + w * 0.5, z1 + e), r) if False else None
    top = y0 + h + w * 0.42
    p.patch((w + e, y0 + h - 0.05, z1 + e), (w + e, y0 + h - 0.05, z0 - e), (0, top, z0 - e), (0, top, z1 + e), r, both=True)
    p.patch((-w - e, y0 + h - 0.05, z0 - e), (-w - e, y0 + h - 0.05, z1 + e), (0, top, z1 + e), (0, top, z0 - e), r, both=True)
    x, ty, tw, th = 0, t, 256, 32
    for z, flip in ((z1, False), (z0, True)):
        q = [(-w, y0 + h - 0.02, z), (w, y0 + h - 0.02, z), (0, top - 0.04, z), (0, top - 0.04, z)]
        uv = [(0, t + 16), (w * 32, t + 16), (w * 16, t), (w * 16, t)]
        p.quad(*(q if not flip else [q[1], q[0], q[3], q[2]]), uv if not flip else [uv[1], uv[0], uv[3], uv[2]])
    if door:
        p.box(-0.42, y0, z1 - 0.02, 0.42, y0 + 1.7, z1 + 0.03, Y["tar"], "bn")
        for side in (1, -1):
            p.box(side * 0.95 - 0.22, y0 + 0.9, z1 - 0.02, side * 0.95 + 0.22, y0 + 1.4, z1 + 0.03, Y["lamp"], "bn")


def crate(s, x, y, z, w=0.45, h=0.6, turn=0, part=None):
    (part or s.hull).box(x - w, y, z - w, x + w, y + h, z + w, (0, Y["cedar"], 256, 32), "b", turn=(turn, x, z))


def corbita():
    """Roman grain ship: thirty blocks long, round and high, a goose's neck at the stern, a small foremast that leans over the bow."""
    s = Ship("corbita", 31, 8.8)
    L = s.L / 2
    half = curve([-L, -L + 1.6, -L + 4, -7, -1, 5, 9, 12.4, L - 0.7, L], [0.35, 1.7, 2.9, 3.95, 4.4, 4.2, 3.35, 1.95, 0.55, 0.04])
    sheer = curve([-L, -12, -7, 0, 6, 11, L], [4.6, 3.6, 2.6, 2.05, 2.15, 2.85, 4.0])
    keel = curve([-L, -L + 1.2, -12.2, -9, -4, 5, 9, 12.5, L - 0.6, L], [3.3, 1.5, -0.3, -1.35, -1.8, -1.75, -1.35, 0.1, 2.3, 3.3])
    s.shape(half, sheer, keel, 0.5, 0.72)
    s.strakes([(0.5, "red", 0.05), (0.34, "tar", 0.13), (0.55, "cedar", 0), (0.34, "tar", 0.11), (6, "cedar", 0)], n=26, bulwark=0.95, rail="pine")
    h, dk = s.hull, s.deck_
    # stern post: a goose looks back over the wake; bow: a tall stem with a knob
    neck = [(0, 3.2, -L + 0.2), (0, 4.9, -L - 0.5), (0, 6.3, -L - 0.55), (0, 7.2, -L + 0.1), (0, 7.35, -L + 0.95), (0, 6.95, -L + 1.55)]
    h.tube(neck, [0.42, 0.34, 0.25, 0.22, 0.24, 0.2], Y["gold"], 6); h.tube([neck[-1], (0, 6.7, -L + 2.2)], [0.15, 0.04], Y["linenflag"], 5)
    h.tube([(0, 1.0, L - 1.3), (0, 2.6, L - 0.4), (0, 4.2, L + 0.15), (0, 5.2, L + 0.3)], [0.3, 0.3, 0.28, 0.2], Y["tar"], 6); h.lathe(0, 5.1, L + 0.3, [(0.2, 0), (0.34, 0.2), (0.3, 0.5), (0.02, 0.7)], Y["gold"], 6)
    # gallery round the stern
    for side in (1, -1):
        pts = [(side * (float(half(z)) + 0.28), float(sheer(z)) + 0.62, z) for z in (-L + 0.4, -13.5, -11.5, -9.5)]
        h.tube(pts, 0.07, Y["cedar"], 4)
        for q in pts:
            h.tube([(q[0] - side * 0.2, q[1] - 0.6, q[2]), q], 0.05, Y["cedar"], 4, False)
    # house for the master and his guests, before it the hatch, cargo, boat
    cabin(s, -12.6, -8.6, 2.05, 2.25, dk(-8.6) + 0.02, "red", "roof")
    d0 = dk(-2)
    h.box(-1.5, d0, -6.4, 1.5, d0 + 0.35, -3.4, (0, Y["pine"], 256, 32), "b"); h.box(-1.35, d0 + 0.35, -6.25, 1.35, d0 + 0.42, -3.55, Y["mat"], "b")
    for i, (x, z) in enumerate(((-2.7, 2.6), (-2.2, 2.5), (-2.6, 3.1), (-2.1, 3.0), (-2.45, 3.6), (2.6, 2.7), (2.15, 2.6), (2.5, 3.2), (2.05, 3.1))):
        s.amphora(x, dk(z), z, None, 1.05, (0.06 * (i % 3 - 1), 0.05 * (i % 2)))
    for x, z, t, k in ((2.4, -1.6, 10, 0), (2.5, -0.9, -20, 0), (2.3, -1.2, 60, 1), (-2.6, -2.2, 30, 0), (-2.5, -1.5, 5, 0), (-2.9, -0.9, 80, 0), (-2.55, -1.8, 50, 1)):
        s.sack(x, dk(z) + 0.38 * k, z, None, t)
    crate(s, 1.9, dk(6), 5.6, 0.5, 0.7, 12); crate(s, -1.8, dk(6), 6.0, 0.42, 0.55, -20); s.barrel(2.3, dk(4.6), 4.6); s.barrel(-2.6, dk(5), 4.9)
    # rig
    mz = 0.6
    s.mast(mz, dk(mz), 15.6, 0.30)
    s.square_sail(mz, 13.0, 12.6, 9.0, "sail_red", "wreath", 1.9, name="sail", signsize=5.0)
    shrouds(s, mz, 14.6, (-1.4, -0.4, 1.7, 2.6))
    s.rope((0, 15.0, mz), (0, 5.0, L + 0.3)); s.rope((0, 15.0, mz), (1.2, float(sheer(-13)) + 0.1, -13)); s.rope((0, 15.0, mz), (-1.2, float(sheer(-13)) + 0.1, -13))
    for x in (6.0, -6.0):
        s.rope((x, 13.1, mz + 0.3), (0, 15.2, mz))
    s.pennant(15.75, mz, "linenflag", 2.6)
    h.tube([(0, dk(10.5), 10.4), (0, 5.4, 13.6), (0, 8.0, 16.4)], [0.2, 0.18, 0.11], Y["pine"], 6)       # artemon
    s.square_sail(15.0, 7.3, 5.0, 3.5, "linen", None, 0.8, name="fore", r=0.08, nx=4, ny=3)
    s.rope((0, 7.9, 16.3), (0, 13.6, mz)); s.rope((0, 7.0, 15.4), (1.9, float(sheer(11.5)), 11.5)); s.rope((0, 7.0, 15.4), (-1.9, float(sheer(11.5)), 11.5))
    for side in (1, -1):
        s.steering_oar(-12.4, 3.35, side, 6.0)
    # crew and passengers
    y = dk(-13.4)
    s.man(4, 0.6, y, -13.4, 0, (55, 55)); s.man(0, 1.3, dk(8.8), 8.8, 20, (15, -25)); s.man(1, -2.9, dk(1.2), 1.1, -80, (70, 60)); s.man(3, 2.9, dk(-3), -2.9, 200, (12, 40)); s.man(2, -0.9, d0 + 0.42, -4.6, 120, (50, 50), True)
    s.seats = [(-1.0, dk(-7.6), -7.4, 0), (1.0, dk(-7.6), -7.4, 0), (0.0, dk(6.6), 7.0, 0), (-1.9, dk(-13), -13.0, 0)]
    return s


def holkas():
    """Greek merchantman: slender and black, with eyes at the bow, a fan at the stern, a dolphin on the white sail, wicker along the rail."""
    s = Ship("holkas", 27, 7.2)
    L = s.L / 2
    half = curve([-L, -L + 1.4, -9.5, -5, 0, 5, 9, 11.8, L - 0.5, L], [0.2, 1.3, 2.6, 3.4, 3.6, 3.3, 2.4, 1.15, 0.3, 0.04])
    sheer = curve([-L, -11, -6, 0, 6, 10.5, L], [4.3, 3.0, 2.05, 1.75, 1.9, 2.6, 3.5])
    keel = curve([-L, -L + 1.0, -10.5, -7, -2, 5, 9, 11.5, L - 0.5, L], [3.0, 1.2, -0.5, -1.35, -1.6, -1.5, -1.0, 0.3, 2.2, 2.9])
    s.shape(half, sheer, keel, 0.55, 0.8)
    s.strakes([(0.5, "blue", 0.05), (0.3, "pine", 0.1), (0.5, "tar", 0), (0.28, "pine", 0.09), (5, "tar", 0)], n=24, bulwark=0.85, rail="cedar")
    h, dk = s.hull, s.deck_
    for k in range(5):                                                     # aphlaston: the fan of planks that bends forward over the helmsman
        a = 0.35 + 0.17 * k
        h.tube([(0, 3.9, -L + 0.1), (0, 5.2, -L - 0.55 + 0.05 * k), (0, 6.3 + 0.12 * k, -L - 0.2 + 0.5 * a * k), (0, 6.6 - 0.25 * k + 0.5, -L + 0.8 + 0.75 * a * k * 0.8)], [0.24, 0.16, 0.12, 0.05], Y["cedar" if k % 2 else "pine"], 4)
    h.tube([(0, 0.8, L - 1.2), (0, 2.3, L - 0.35), (0, 3.6, L + 0.1), (0, 4.7, L - 0.2), (0, 5.0, L - 0.7)], [0.28, 0.27, 0.24, 0.17, 0.08], Y["cedar"], 6)
    eyes(s, 11.1, 1.75, 0.95)
    for side in (1, -1):                                                   # wicker against the spray
        zs = [-7 + 1.6 * i for i in range(9)]
        for a, b in zip(zs, zs[1:]):
            q = [(side * float(half(z)), float(sheer(z)) + 0.1 + u, z) for z, u in ((a, 0), (b, 0), (b, 0.62), (a, 0.62))]
            x, y, w, t = Y["wicker"]
            h.quad(*(q if side < 0 else q[::-1]), *[[(x, y + 10), (x + 26, y + 10), (x + 26, y), (x, y)][::1 if side < 0 else -1]], True)
        h.tube([(side * float(half(z)), float(sheer(z)) + 0.75, z) for z in zs], 0.05, Y["cedar"], 4)
    d0 = dk(-1)
    h.box(-1.2, d0, -4.6, 1.2, d0 + 0.3, -2.0, (0, Y["pine"], 256, 32), "b"); h.box(-1.05, d0 + 0.3, -4.45, 1.05, d0 + 0.36, -2.15, Y["mat"], "b")
    h.box(-1.7, dk(-9), -10.6, 1.7, dk(-9) + 0.5, -8.4, (0, Y["pine"], 256, 32), "b")        # raised deck aft
    for i in range(12):
        s.amphora((-2.0 + 0.5 * (i % 3)), dk(3.5), 2.8 + 0.5 * (i // 3), None, 0.95, (0.05 * (i % 2), 0.04))
    for i in range(8):
        s.amphora(1.4 + 0.5 * (i % 2), dk(3.5), 2.9 + 0.5 * (i // 2), None, 0.95, (0.0, 0.05 * (i % 2)))
    s.sack(1.9, dk(-6), -6.3, None, 20); s.sack(1.7, dk(-6), -5.7, None, -30); crate(s, -1.9, dk(-6), -6.2, 0.42, 0.6, 15)
    mz = 0.8
    s.mast(mz, dk(mz), 13.6, 0.26, tile="cedar")
    s.square_sail(mz, 11.6, 10.8, 7.7, "linen", "dolphin", 1.6, signsize=4.6)
    shrouds(s, mz, 12.8, (-0.9, 0.0, 1.8, 2.6))
    s.rope((0, 13.0, mz), (0, 4.6, L - 0.2)); s.rope((0, 13.0, mz), (1.0, float(sheer(-11.5)) + 0.1, -11.5)); s.rope((0, 13.0, mz), (-1.0, float(sheer(-11.5)) + 0.1, -11.5))
    for x in (5.2, -5.2):
        s.rope((x, 11.7, mz + 0.3), (0, 13.2, mz))
    s.pennant(13.75, mz, "white", 2.0)
    for side in (1, -1):
        s.steering_oar(-10.9, 2.9, side, 5.4)
    s.man(2, 0.4, dk(-9) + 0.5, -10.0, 0, (60, 50)); s.man(0, -1.9, dk(7.2), 7.4, -30, (15, -20)); s.man(3, 2.2, dk(-0.2), -0.6, 90, (60, 70)); s.man(5, 0.2, d0 + 0.36, -3.0, 60, (45, 40), True)
    s.seats = [(-0.8, dk(-7), -7.4, 0), (0.8, dk(-7), -7.4, 0), (0.6, dk(7.6), 8.2, 0), (-1.0, dk(-9) + 0.5, -9.2, 0)]
    return s


def gaulos():
    """Punic trader: broad and round, a horse's head at the bow, a fish's tail at the stern, purple and gold, the palm tree on the sail."""
    s = Ship("gaulos", 27, 8.2)
    L = s.L / 2
    half = curve([-L, -L + 1.2, -10, -6, 0, 5.5, 9.5, 12, L - 0.4, L], [0.25, 1.6, 2.95, 3.9, 4.1, 3.8, 2.8, 1.4, 0.35, 0.05])
    sheer = curve([-L, -11.5, -7, 0, 7, 11, L], [4.2, 3.3, 2.35, 1.95, 2.1, 2.9, 3.9])
    keel = curve([-L, -L + 1.0, -10.8, -7.5, -2, 5, 9.5, 12, L - 0.4, L], [2.9, 1.1, -0.6, -1.45, -1.7, -1.65, -1.0, 0.6, 2.6, 3.3])
    s.shape(half, sheer, keel, 0.5, 0.72)
    s.strakes([(0.5, "purple", 0.05), (0.32, "cedar", 0.12), (0.55, "pine", 0), (0.32, "cedar", 0.1), (6, "pine", 0)], n=24, bulwark=0.95, rail="cedar", inside="cedar")
    h, dk = s.hull, s.deck_
    hb, tr = Y["horse"], (0, Y["cedar"], 256, 32)                              # the horse's head
    h.tube([(0, 0.8, L - 1.3), (0, 2.4, L - 0.4), (0, 4.0, L + 0.15), (0, 5.3, L + 0.55), (0, 6.3, L + 0.75)], [0.34, 0.38, 0.44, 0.42, 0.34], hb, 6)
    h.tube([(0, 6.25, L + 0.55), (0, 6.35, L + 1.0), (0, 5.95, L + 1.7), (0, 5.75, L + 1.95)], [0.30, 0.36, 0.25, 0.2], hb, 6)
    for side in (1, -1):
        h.tube([(side * 0.2, 6.55, L + 0.55), (side * 0.26, 7.05, L + 0.5)], [0.11, 0.03], hb, 4); h.box(side * 0.30 - 0.05, 6.32, L + 1.05, side * 0.30 + 0.05, 6.46, L + 1.2, Y["black"])
        h.tube([(side * 0.22, 6.0, L + 1.55), (side * 0.36, 6.0, L + 0.9), (side * 0.40, 5.4, L + 0.55)], 0.05, Y["gold"], 4)
    for k in range(7):                                                     # mane
        t = k / 6
        h.box(-0.07, lerp(3.9, 6.15, t), lerp(L - 0.32, L + 0.36, t) - 0.12, 0.07, lerp(3.9, 6.15, t) + 0.46, lerp(L - 0.32, L + 0.36, t) + 0.16, Y["black"])
    h.tube([(0, 3.4, -L + 0.2), (0, 5.0, -L - 0.5), (0, 6.2, -L - 0.7)], [0.36, 0.3, 0.22], Y["cedar"], 6)       # the fish's tail
    for a, b in (((0, 6.1, -L - 0.7), (0, 7.5, -L - 1.6)), ((0, 6.1, -L - 0.7), (0, 7.6, -L + 0.3))):
        h.tube([a, tuple((u + v) / 2 for u, v in zip(a, b)), b], [0.2, 0.26, 0.05], Y["gold"], 4, flat=0.4)
    eyes(s, 11.3, 2.0, 0.9)
    cabin(s, -11.2, -7.9, 1.8, 2.05, dk(-7.9) + 0.02, "purple", "mat")
    d0 = dk(-2)
    h.box(-1.4, d0, -5.6, 1.4, d0 + 0.32, -3.0, tr, "b"); h.box(-1.25, d0 + 0.32, -5.45, 1.25, d0 + 0.38, -3.15, Y["leather"], "b")
    for i, (x, z, c) in enumerate(((-2.4, 2.4, "sail_plainred"), (-2.4, 3.5, "sail_purple"), (-1.5, 3.0, "leather"), (2.3, 2.5, "sail_purple"), (2.3, 3.6, "linen"))):       # bales of dyed cloth
        h.box(x - 0.42, dk(z), z - 0.48, x + 0.42, dk(z) + 0.62, z + 0.48, Y[c], "b", turn=(i * 23, x, z))
    for i in range(9):
        s.amphora(1.4 + 0.45 * (i % 3), dk(5.6), 5.0 + 0.5 * (i // 3), None, 0.95, (0.03 * (i % 2), 0.05))
    s.barrel(-2.5, dk(-1.2), -1.4); s.barrel(-2.5, dk(-1.2), -0.5); crate(s, 2.6, dk(-1), -0.8, 0.45, 0.65, 20)
    mz = 0.6
    s.mast(mz, dk(mz), 14.0, 0.28, tile="cedar")
    s.square_sail(mz, 12.0, 11.8, 8.0, "sail_purple", "palmtree", 1.8, signsize=4.8)
    shrouds(s, mz, 13.2, (-1.2, -0.3, 1.7, 2.6))
    s.rope((0, 13.4, mz), (0, 5.2, L + 0.6)); s.rope((0, 13.4, mz), (1.2, float(sheer(-11.8)) + 0.1, -11.8)); s.rope((0, 13.4, mz), (-1.2, float(sheer(-11.8)) + 0.1, -11.8))
    for x in (5.7, -5.7):
        s.rope((x, 12.1, mz + 0.3), (0, 13.6, mz))
    s.pennant(14.15, mz, "linenflag", 2.3)
    for side in (1, -1):
        s.steering_oar(-11.0, 3.1, side, 5.6)
    s.man(4, 0.5, dk(-12), -12.0, 0, (55, 55)); s.man(3, -2.7, dk(0.8), 0.8, -90, (60, 75)); s.man(1, 1.7, dk(8.3), 8.4, 25, (15, -20)); s.man(2, 0.6, d0 + 0.38, -3.9, 100, (50, 45), True)
    s.seats = [(-0.9, dk(-6.6), -6.7, 0), (0.9, dk(-6.6), -6.7, 0), (-0.6, dk(8), 8.6, 0), (2.4, dk(-6.4), -6.2, 0)]
    return s


def liburna():
    """Roman warship: long and low, a bronze ram, two banks of oars, shields along the rail, a small tower, a red sail."""
    s = Ship("liburna", 33, 5.6)
    L = s.L / 2
    half = curve([-L, -L + 1.4, -12, -6, 0, 7, 12, 14.6, L - 0.4, L], [0.25, 1.0, 1.9, 2.6, 2.8, 2.6, 1.85, 0.95, 0.3, 0.05])
    sheer = curve([-L, -13.5, -8, 0, 8, 13, L], [4.0, 2.7, 1.95, 1.8, 1.85, 2.2, 2.9])
    keel = curve([-L, -L + 1.0, -13.5, -9, 0, 8, 13, 15, L], [2.8, 1.0, -0.3, -0.95, -1.1, -1.05, -0.8, -0.3, 0.6])
    s.shape(half, sheer, keel, 0.6, 0.85)
    s.strakes([(0.5, "red", 0.06), (0.3, "tar", 0.12), (0.45, "cedar", 0), (5, "cedar", 0)], n=26, bulwark=0.75, rail="tar", inside="cedar")
    h, dk = s.hull, s.deck_
    h.tube([(0, 0.05, L - 2.2), (0, 0.0, L - 0.4), (0, 0.05, L + 1.0), (0, 0.15, L + 1.9)], [0.30, 0.42, 0.36, 0.14], Y["bronze"], 6)            # the ram: three blades
    for y_ in (-0.28, 0.02, 0.32):
        h.box(-0.52, y_, L + 0.5, 0.52, y_ + 0.09, L + 2.0, Y["bronze"])
    h.tube([(0, 0.3, L - 0.6), (0, 2.2, L - 0.1), (0, 3.7, L - 0.3), (0, 4.6, L - 1.1), (0, 4.5, L - 1.8)], [0.24, 0.25, 0.22, 0.17, 0.12], Y["gold"], 6)
    eyes(s, 13.7, 1.35, 0.8)
    for k in range(4):                                                     # fan at the stern, before it the eagle's staff
        a = 0.3 + 0.2 * k
        h.tube([(0, 3.4, -L + 0.2), (0, 5.0, -L - 0.55), (0, 6.2, -L - 0.1 + 0.4 * a * k), (0, 6.4 - 0.16 * k, -L + 1.0 + 0.7 * a * k)], [0.24, 0.17, 0.12, 0.05], Y["gold" if k % 2 else "linenflag"], 4)
    cabin(s, -13.8, -11.2, 1.25, 1.7, dk(-11.2) + 0.02, "red", "sail_plainred")
    x0, ty, _, _ = Y["shield"]
    for side in (1, -1):                                                   # shields
        for i in range(17):
            z = -9 + i * 1.12
            a = side * (float(half(z)) + 0.2)
            y_ = float(sheer(z)) - 0.02
            q = [(a, y_ - 0.42, z - 0.42), (a, y_ - 0.42, z + 0.42), (a, y_ + 0.42, z + 0.42), (a, y_ + 0.42, z - 0.42)]
            uv = [(x0, ty + 16), (x0 + 16, ty + 16), (x0 + 16, ty), (x0, ty)]
            h.quad(*(q if side < 0 else q[::-1]), uv if side < 0 else uv[::-1])
    tr = (0, Y["cedar"], 256, 32)
    z0 = 9.4                                                               # tower for archers
    d0 = dk(10.5)
    h.box(-1.1, d0, z0, 1.1, d0 + 1.7, z0 + 2.2, tr, "b"); h.box(-1.2, d0 + 1.35, z0 - 0.1, 1.2, d0 + 1.75, z0 + 2.3, Y["red"], "tb")
    for a in (-1.1, -0.35, 0.4):
        for b in (z0 - 0.05, z0 + 1.95):
            h.box(a, d0 + 1.7, b, a + 0.6, d0 + 2.25, b + 0.3, tr, "b")
    for b in (z0 + 0.75,):
        for a in (-1.15, 0.85):
            h.box(a, d0 + 1.7, b, a + 0.3, d0 + 2.25, b + 0.7, tr, "b")
    s.oars(13, -9.0, 8.2, 0.95, 4.6, 0.55)
    s.oars(12, -8.3, 7.5, 1.45, 4.9, 0.50)
    mz = 1.6
    s.mast(mz, dk(mz), 11.4, 0.22)
    s.square_sail(mz, 10.0, 9.4, 6.2, "sail_plainred", "wreath", 1.4, signsize=4.0)
    shrouds(s, mz, 10.8, (0.2, 2.6), ladder=False)
    s.rope((0, 11.0, mz), (0, 4.6, L - 1.2)); s.rope((0, 11.0, mz), (0.8, float(sheer(-13)) + 0.1, -13)); s.rope((0, 11.0, mz), (-0.8, float(sheer(-13)) + 0.1, -13))
    s.pennant(11.55, mz, "gold", 2.2)
    for side in (1, -1):
        s.steering_oar(-13.6, 2.5, side, 4.8)
    s.man(1, 0.4, dk(-14.4), -14.4, 0, (55, 50)); s.man(1, -0.5, d0 + 1.7, z0 + 1.2, -20, (60, 10)); s.man(1, 0.4, d0 + 1.7, z0 + 1.0, 30, (10, 60))
    for i, z in enumerate((-7.4, -4.6, -1.8, 4.0, 6.6)):
        s.man((1, 7, 1, 0, 1)[i], 1.4 * (1 if i % 2 else -1), dk(z), z, 180 if i % 2 else 160, (35, 35), True)
    s.seats = [(0.0, dk(-8), -9.6, 0), (0.0, dk(4), 5.4, 0)]
    return s


def scapha():
    """Fishing boat of the Mediterranean: a man at the net, one at the oars."""
    s = Ship("scapha", 7.6, 2.5)
    L = s.L / 2
    half = curve([-L, -L + 0.5, -2, 0, 2, L - 0.5, L], [0.12, 0.6, 1.1, 1.25, 1.05, 0.4, 0.04])
    sheer = curve([-L, -2, 0, 2, L], [1.35, 0.85, 0.72, 0.85, 1.4])
    keel = curve([-L, -L + 0.5, -2, 0, 2, L - 0.4, L], [0.7, 0.0, -0.42, -0.5, -0.42, 0.1, 0.9])
    s.shape(half, sheer, keel, 0.6, 0.85)
    s.strakes([(0.26, "plainblue", 0.03), (0.2, "pine", 0.05), (2, "pine", 0)], n=12, bulwark=0.5, rail="cedar", cap=0.07, deck=lambda z: max(0.16, float(sheer(z)) - 0.55))
    h = s.hull
    eyes(s, 2.75, 0.62, 0.34, 0.05)
    for z in (-1.7, 0.2, 1.7):
        h.box(-float(half(z)) + 0.1, 0.52, z - 0.16, float(half(z)) - 0.1, 0.6, z + 0.16, Y["pine"])
    s.man(7, 0.0, 0.62, -1.7, 180, (45, 45), True)
    s.oars(1, -0.9, -0.9, 0.8, 2.6, 0.25, inboard=0.8)
    s.man(3, -0.35, 0.2, 2.2, -90, (75, 60))
    x, ty, w, t = Y["net"]
    h.patch((-1.0, 0.95, 1.2), (-1.0, 0.95, 3.0), (-2.6, -0.15, 3.1), (-2.6, -0.15, 1.1), Y["net"], both=True)
    h.box(0.2, 0.2, 0.7, 0.85, 0.55, 1.35, Y["mat"], "b"); h.box(0.26, 0.5, 0.76, 0.79, 0.62, 1.29, Y["fish"], "b")
    s.amphora(-0.55, 0.2, -0.4, None, 0.7)
    s.seats = [(0.0, 0.62, 0.2, 0)]
    return s


def baris():
    """Barge of the Nile: spoon-shaped, high ends, a house of mats, a tall narrow sail. Before a bridge the mast is laid down."""
    s = Ship("baris", 15, 4.6)
    L = s.L / 2
    half = curve([-L, -L + 0.8, -4.5, -1, 2, 5, L - 0.7, L], [0.25, 0.9, 1.9, 2.3, 2.25, 1.6, 0.6, 0.12])
    sheer = curve([-L, -5.5, -2.5, 0, 3, 5.6, L], [3.0, 1.45, 0.95, 0.85, 0.95, 1.5, 2.7])
    keel = curve([-L, -L + 0.6, -5.5, -2.5, 1, 4.5, L - 0.6, L], [2.4, 1.3, 0.1, -0.55, -0.65, -0.35, 1.1, 2.1])
    s.shape(half, sheer, keel, 0.5, 0.75)
    s.strakes([(0.36, "ochre", 0.04), (0.26, "cedar", 0.06), (3, "pine", 0)], n=18, bulwark=0.42, rail="cedar", cap=0.09, deck=lambda z: max(0.28, float(sheer(z)) - 0.42))
    h, dk = s.hull, s.deck_
    h.tube([(0, 2.3, L - 0.3), (0, 3.2, L + 0.2), (0, 4.0, L + 0.3), (0, 4.4, L - 0.1)], [0.2, 0.2, 0.24, 0.3], Y["reed"], 6); h.lathe(0, 4.35, L - 0.12, [(0.1, 0), (0.34, 0.2), (0.4, 0.42), (0.02, 0.44)], Y["plainblue"] if False else Y["water"], 6)
    h.tube([(0, 2.6, -L + 0.3), (0, 3.7, -L - 0.25), (0, 4.5, -L + 0.05), (0, 4.8, -L + 0.7)], [0.2, 0.2, 0.18, 0.12], Y["reed"], 6); h.lathe(0, 4.7, -L + 0.75, [(0.1, 0), (0.32, 0.2), (0.36, 0.4), (0.02, 0.42)], Y["water"], 6)
    cabin(s, -4.3, -1.5, 1.25, 1.55, 0.44, "green", "mat")
    x0, ty, w, t = Y["udjat"]
    for side in (1, -1):
        z = 4.7
        q = [(side * (s.width(a, b) + 0.07), b, a) for a, b in ((z - 0.5, 0.12), (z + 0.5, 0.2), (z + 0.5, 0.86), (z - 0.5, 0.78))]
        uv = [(x0, ty + 44), (x0 + 48, ty + 44), (x0 + 48, ty + 4), (x0, ty + 4)]
        if side > 0:
            uv = [(x0 + 48, ty + 44), (x0, ty + 44), (x0, ty + 4), (x0 + 48, ty + 4)]
        h.quad(*(q if side < 0 else q[::-1]), uv if side < 0 else uv[::-1])
    for x, z, k in ((-1.3, 1.6, 0), (-0.75, 1.7, 0), (-1.0, 1.65, 1), (-1.35, 2.5, 0), (-0.8, 2.5, 0), (0.95, 3.4, 0), (1.0, 2.7, 0)):       # sheaves of corn, jars
        h.box(x - 0.27, 0.42 + 0.42 * k, z - 0.42, x + 0.27, 0.84 + 0.42 * k, z + 0.42, Y["grain_"], "b", turn=(z * 40 % 30 - 15, x, z))
    for i in range(6):
        s.amphora(0.7 + 0.42 * (i % 3), 0.42, 0.7 + 0.45 * (i // 3), None, 0.85, (0, 0.04))
    mz = 0.6
    rig = s.part("mast", "still", (0, 0.55, mz), rig=True)
    rig.tube([(-0.32, 0.45, mz), (0, 8.6, mz)], [0.13, 0.08], Y["cedar"], 5); rig.tube([(0.32, 0.45, mz), (0, 8.6, mz)], [0.13, 0.08], Y["cedar"], 5)        # a mast of two legs
    for k in range(1, 7):
        t_ = k / 8
        rig.tube([(-0.32 * (1 - t_), lerp(0.45, 8.6, t_), mz), (0.32 * (1 - t_), lerp(0.45, 8.6, t_), mz)], 0.05, Y["pine"], 4)
    rig.lathe(0, 8.5, mz, [(0.1, 0), (0.18, 0.15), (0.18, 0.35), (0.02, 0.5)], Y["gold"], 6)
    s.square_sail(mz, 8.0, 5.4, 5.8, "sail_green", None, 0.9, rig=True, r=0.09, nx=6, ny=5)
    s.pennant(8.95, mz, "linenflag", 1.5, rig=True)
    for side in (1, -1):
        rig.tube([(side * 2.0, 1.0, -1.0), (0, 8.4, mz)], 0.03, Y["rope"], 3, False)
        s.steering_oar(-5.9, 1.7, side, 4.0, r=0.08)
    s.man(3, 0.3, dk(-5.5), -5.6, 0, (60, 45)); s.man(3, -0.6, dk(4.2), 4.3, 15, (20, -15)); s.man(4, 1.2, 0.42, -0.6, 120, (45, 45), True)
    s.seats = [(-0.8, 0.44, -0.6, 0), (0.5, 0.44, 4.6, 0)]
    return s


def papyrus():
    """A skiff bound from papyrus: two men, one poles, one has caught a perch."""
    s = Ship("papyrus", 7.2, 1.7)
    h = s.hull
    reed, bind = Y["reed"], Y["rope"]
    for x, y_, r in ((-0.52, 0.0, 0.34), (0.52, 0.0, 0.34), (0.0, -0.06, 0.38)):
        h.tube([(x * 0.1, 1.9, -3.75), (x * 0.45, 0.95, -3.2), (x * 0.85, 0.28, -2.2), (x, y_, -1.0), (x, y_, 1.0), (x * 0.85, 0.24, 2.3), (x * 0.45, 0.9, 3.3), (x * 0.1, 1.75, 3.95)], [0.08, 0.2, r * 0.9, r, r, r * 0.9, 0.2, 0.07], reed, 6)
    for z in (-2.3, -1.4, -0.5, 0.5, 1.4, 2.3):
        w = 0.93 - 0.05 * abs(z)
        yy = 0.02 + max(0, abs(z) - 1) * 0.17
        h.tube([(-w, yy - 0.1, z), (-w * 0.6, yy + 0.36, z), (w * 0.6, yy + 0.36, z), (w, yy - 0.1, z)], 0.055, bind, 4, False)
    h.box(-0.55, 0.30, -0.9, 0.55, 0.40, 1.3, Y["mat"], "b")
    s.man(3, 0, 0.40, -1.9, 0, (120, 60)); s.man(7, 0.05, 0.42, 1.0, 180, (50, 40), True)
    h.tube([(0.42, -1.7, -2.9), (0.36, 1.7, -1.75), (0.3, 3.4, -1.2)], 0.05, Y["pine"], 4)
    h.box(-0.3, 0.40, -0.55, 0.32, 0.62, -0.05, Y["mat"], "b"); h.box(-0.24, 0.58, -0.5, 0.26, 0.7, -0.1, Y["fish"], "b")
    s.seats = [(0.0, 0.42, 0.3, 0)]
    return s


def monoxyl():
    """Boat hewn from one oak: Gauls, Germans, Thracians, Scythians have them on every river."""
    s = Ship("monoxyl", 7.4, 1.5)
    L = s.L / 2
    half = curve([-L, -L + 0.35, -2.4, 0, 2.4, L - 0.4, L], [0.3, 0.55, 0.7, 0.75, 0.7, 0.42, 0.1])
    sheer = curve([-L, -2.4, 0, 2.4, L], [0.86, 0.6, 0.55, 0.62, 1.0])
    keel = curve([-L, -L + 0.3, -2.4, 0, 2.4, L - 0.5, L], [0.2, -0.05, -0.3, -0.34, -0.3, 0.02, 0.6])
    s.shape(half, sheer, keel, 0.42, 0.6)
    s.strakes([(0.4, "tar", 0), (2, "tar", 0)], n=10, bulwark=0.4, rail="cedar", inside="cedar", deckwood="cedar", cap=0.03, deck=lambda z: max(0.12, float(sheer(z)) - 0.46))
    h = s.hull
    for z in (-1.9, 0.4):
        h.box(-0.62, 0.36, z - 0.16, 0.62, 0.43, z + 0.16, Y["pine"])
    s.man(5, 0, 0.46, -1.9, 0, (70, 30), True); s.man(6, 0, 0.46, 0.4, 0, (30, 70), True)
    for x, z, a in ((0.75, -1.4, 1), (-0.75, 0.95, -1)):                      # paddles
        p = s.part("oar", "oar", (x, 0.75, z), a)
        p.tube([(x - 0.55 * a, 1.35, z), (x, 0.75, z), (x + 0.45 * a, -0.05, z)], 0.045, Y["pine"], 4)
        p.quad((x + 0.40 * a, 0.12, z - 0.13), (x + 0.62 * a, -0.42, z - 0.15), (x + 0.62 * a, -0.42, z + 0.15), (x + 0.40 * a, 0.12, z + 0.13), ((0, Y["pine"]), (10, Y["pine"]), (10, Y["pine"] + 5), (0, Y["pine"] + 5)), True)
    h.box(-0.36, 0.14, 1.6, 0.36, 0.5, 2.2, Y["mat"], "b"); h.box(-0.3, 0.46, 1.66, 0.3, 0.6, 2.14, Y["fish"], "b"); s.sack(0.0, 0.14, -0.75)
    s.seats = [(0.0, 0.3, 1.3, 0)]
    return s


def prahm():
    """River barge of the north, flat with sloping ends; it carries wine down the Rhine. The short mast is for the tow rope, and a small sail of leather."""
    s = Ship("prahm", 18, 4.4)
    L = s.L / 2
    half = curve([-L, -L + 1, -5, 0, 5, L - 1, L], [1.35, 1.7, 2.1, 2.2, 2.1, 1.6, 1.2])
    sheer = curve([-L, -6, 0, 6, L], [1.75, 1.08, 0.95, 1.08, 1.9])
    keel = curve([-L, -6, -4.5, 0, 4.5, 6, L], [1.35, -0.25, -0.5, -0.55, -0.5, -0.25, 1.45])
    s.shape(half, sheer, keel, 0.25, 0.35)
    s.strakes([(0.28, "tar", 0.06), (0.4, "cedar", 0), (3, "cedar", 0)], n=16, bulwark=0.62, rail="pine", cap=0.09, deck=lambda z: max(0.22, float(sheer(z)) - 0.7))
    h, dk = s.hull, s.deck_
    for z, up in ((L, 1), (-L, -1)):                                        # the ends are closed by a beam
        w = float(half(z))
        h.box(-w - 0.05, float(sheer(z)) - 0.5, z - 0.12, w + 0.05, float(sheer(z)) + 0.12, z + 0.12, (0, Y["tar"], 256, 32))
    for i in range(4):                                                     # barrels lying in two rows, a third on top
        for x in (-0.95, 0.0, 0.95):
            z = -3.6 + i * 1.25
            pts = [(x, 0.68, z - 0.52), (x, 0.68, z - 0.25), (x, 0.68, z + 0.25), (x, 0.68, z + 0.52)]
            h.tube(pts, [0.36, 0.45, 0.45, 0.36], Y["barrel"], 8)
        for x in (-0.48, 0.48):
            if i < 3:
                z = -3.0 + i * 1.25
                h.tube([(x, 1.44, z - 0.52), (x, 1.44, z - 0.25), (x, 1.44, z + 0.25), (x, 1.44, z + 0.52)], [0.36, 0.45, 0.45, 0.36], Y["barrel"], 8)
    cabin(s, -7.0, -5.0, 1.2, 1.35, 0.36, "green", "mat", True)
    for x, z in ((1.2, 5.2), (0.6, 5.4), (1.0, 5.8)):
        s.sack(x, dk(5.4), z, None, z * 30 % 60)
    crate(s, -1.1, dk(5), 5.4, 0.4, 0.5, 10)
    mz = 3.0
    rig = s.part("mast", "still", (0, 0.4, mz), rig=True)
    rig.tube([(0, 0.25, mz), (0, 6.4, mz)], [0.17, 0.10], Y["pine"], 6); rig.lathe(0, 6.3, mz, [(0.1, 0), (0.18, 0.12), (0.02, 0.3)], Y["iron"], 6)
    s.square_sail(mz, 5.9, 4.6, 3.7, "leather", None, 0.7, rig=True, r=0.08, nx=5, ny=4)
    for side in (1, -1):
        rig.tube([(side * 2.0, 1.05, 1.6), (0, 6.2, mz)], 0.03, Y["rope"], 3, False)
    s.steering_oar(-L + 0.9, 1.5, 1, 4.6, r=0.08)
    s.man(5, 0.9, dk(-7.9), -7.9, 10, (65, 60)); s.man(6, -1.3, dk(1.6), 1.7, -10, (85, 80)); s.man(0, 0.4, dk(6.6), 6.8, 0, (10, -10))
    h.tube([(-2.35, -1.2, 1.0), (-1.75, 1.6, 2.0), (-1.45, 3.4, 2.6)], 0.05, Y["pine"], 4)                          # he pushes with a pole
    s.seats = [(0.7, dk(4), 4.4, 0), (-0.8, dk(6.6), 6.6, 0)]
    return s


SHIPS = {k: globals()[k] for k in ("corbita", "holkas", "gaulos", "liburna", "scapha", "baris", "papyrus", "monoxyl", "prahm")}


def outline(s, step=0.25):
    """How high the ship is over the water, for every quarter block away from her middle line, with the sail furled and the mast laid down: what has to pass under a bridge."""
    import math
    foot = next((p.pivot[2] for p in s.parts if p.rig and p.name == "mast"), 0)
    c, d = math.cos(math.radians(-81)), math.sin(math.radians(-81))
    high = [0.0] * 40
    for p in s.parts:
        if p.kind in ("sail", "oar", "sheet"):
            continue
        for q in p.quads:
            pts = []
            for x, y, z in (v[:3] for v in q):
                if p.rig and p.kind == "furl":                                 # the yard is turned so that it lies along the boat
                    e, f = math.cos(math.radians(84)), math.sin(math.radians(84))
                    x, z = x * e + (z - p.pivot[2]) * f, p.pivot[2] - x * f + (z - p.pivot[2]) * e
                if p.rig:
                    y, z = 0.9 + (y - 0.9) * c - (z - foot) * d, z
                pts.append((abs(float(x)), float(y)))
            top, a, b = max(y for _, y in pts), min(x for x, _ in pts), max(x for x, _ in pts)
            for i in range(int(a / step), min(39, int(b / step)) + 1):
                high[i] = max(high[i], top)
    while high and high[-1] <= 0.02:
        high.pop()
    return [round(h, 2) for h in high]


def facts(s):
    """What the server has to know of a ship: size, where one sits (x, y, z), the deck from stern to bow (z, height, half breadth), whether the mast can be laid down."""
    if hasattr(s, "deck_"):
        zs = [s.L * (i / 6 - 0.5) * 0.86 for i in range(7)]
        deck = [[round(z, 2), round(float(s.deck_(z)), 2), round(float(s.half(z)), 2)] for z in zs]
    else:
        deck = [[round(s.L * (i / 2 - 0.5) * 0.7, 2), 0.36, s.B / 2] for i in range(3)]
    return {"length": s.L, "beam": s.B, "seats": [[round(float(v), 2) for v in q[:3]] for q in s.seats], "deck": deck, "rig": any(p.rig for p in s.parts), **({"outline": outline(s)} if s.L < 20 else {})}


if __name__ == "__main__":
    import json
    known = {}
    args = sys.argv[1:]
    look = None
    if "--look" in args:
        i = args.index("--look"); look = args[i + 1]; del args[i:i + 2]
    pics = []
    for name, f in SHIPS.items():
        if args and name not in args:
            continue
        s = f()
        known[name] = facts(s)
        light(s)
        n = write(s, OUT)
        print(f"{name:10s} {s.L} x {s.B} blocks, {len(s.parts)} parts, {n} quads, {os.path.getsize(os.path.join(OUT, name + '.ship')) // 1024} kB")
        if look:
            r = max(s.L, 9)
            top = 0.22 * r
            pics += picture(s, [(r * 0.75, r * 0.38, r * 0.85, 0, top, 0, 46), (-r * 0.95, r * 0.30, -r * 0.7, 0, top, 0, 46), (r * 1.25, r * 0.16, 0, 0, top, 0, 46), (r * 0.22, r * 0.62, -r * 0.62, 0, top * 0.3, 0, 42)])
    if len(known) == len(SHIPS):
        with open(os.path.join(OUT, "..", "..", "..", "data/rebuildrome/rebuildrome/mare/ships.json"), "w") as f:
            f.write("{" + ",\n".join(json.dumps(k) + ": " + json.dumps(v, separators=(",", ":")) for k, v in known.items()) + "}\n")
    if look:
        import numpy as np
        from PIL import Image
        rows = [np.concatenate(pics[i:i + 2], 1) for i in range(0, len(pics), 2)]
        Image.fromarray(np.concatenate(rows, 0)).save(look, quality=90)
