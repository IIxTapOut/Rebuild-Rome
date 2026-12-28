"""Building blocks of the ships (docs/systeme/schiffe.md): hulls bent from strakes, sails, ropes, sailors. Metres = blocks; z = towards the bow, y = up from the
water line, x = port when one looks at the bow from astern... to the right seen from ahead. A mesh is a list of parts; every part moves on its own in the game.
"""
import ctypes
import gzip
import math
import os
import struct

import numpy as np

from paint import Y

STRIP = 8                                                                  # height of a strake or a painted band on the sheet
HERE = os.path.dirname(os.path.abspath(__file__))


class Part:
    """kind: still | sail | furl | rig (what is laid down before a bridge) | oar | rudder | flag | cargo | sheet (ropes of the set sail). pivot = the point it moves about."""
    def __init__(self, name, kind="still", pivot=(0, 0, 0), extra=0.0, rig=False):
        self.name, self.kind, self.pivot, self.extra, self.rig, self.quads = name, kind, pivot, extra, rig, []

    # ---------------------------------------------------------------- plain shapes
    def quad(self, a, b, c, d, uv, both=False):
        """Corners against the clock as seen from outside; uv = four pairs of pixels."""
        self.quads.append([(*p, *q) for p, q in zip((a, b, c, d), uv)])
        if both:
            self.quads.append([(*p, *q) for p, q in zip((d, c, b, a), (uv[3], uv[2], uv[1], uv[0]))])

    def patch(self, a, b, c, d, tile, w=None, h=None, both=False, off=(0, 0)):
        """A flat piece of cloth, wood … cut into cells no larger than the tile. a-b runs along u, b-c along v (a = lower left)."""
        x, y, tw, th = tile if isinstance(tile, tuple) else (0, tile, 256, STRIP)
        a, b, c, d = (np.array(p, float) for p in (a, b, c, d))
        w = w if w else (np.linalg.norm(b - a) + np.linalg.norm(c - d)) / 2 * 16
        h = h if h else (np.linalg.norm(d - a) + np.linalg.norm(c - b)) / 2 * 16
        nu, nv = max(1, math.ceil(w / tw - 1e-6)), max(1, math.ceil(h / th - 1e-6))
        at = lambda u, v: tuple((a * (1 - u) + b * u) * (1 - v) + (d * (1 - u) + c * u) * v)
        for i in range(nu):
            for j in range(nv):
                u0, u1, v0, v1 = i * tw / w, min(1, (i + 1) * tw / w), j * th / h, min(1, (j + 1) * th / h)
                X0, X1, Y0, Y1 = x + off[0], x + min(tw, off[0] + (u1 - u0) * w), y + th, y + th - min(th, (v1 - v0) * h)
                self.quad(at(u0, v0), at(u1, v0), at(u1, v1), at(u0, v1), ((X0, Y0), (X1, Y0), (X1, Y1), (X0, Y1)), both)

    def box(self, x0, y0, z0, x1, y1, z1, tile, skip="", turn=None):
        """turn = (angle about y in degrees, centre x, centre z)."""
        P = lambda x, y, z: (x, y, z)
        if turn:
            ca, sa = math.cos(math.radians(turn[0])), math.sin(math.radians(turn[0]))
            P = lambda x, y, z: (turn[1] + (x - turn[1]) * ca + (z - turn[2]) * sa, y, turn[2] - (x - turn[1]) * sa + (z - turn[2]) * ca)
        t = tile if isinstance(tile, dict) else {"*": tile}
        g = lambda k: t.get(k, t.get("*"))
        if "t" not in skip: self.patch(P(x0, y1, z1), P(x0, y1, z0), P(x1, y1, z0), P(x1, y1, z1), g("t")) if (z1 - z0) < (x1 - x0) and False else self.patch(P(x1, y1, z1), P(x1, y1, z0), P(x0, y1, z0), P(x0, y1, z1), g("t"))
        if "b" not in skip: self.patch(P(x0, y0, z1), P(x0, y0, z0), P(x1, y0, z0), P(x1, y0, z1), g("b"))
        if "n" not in skip: self.patch(P(x1, y0, z0), P(x0, y0, z0), P(x0, y1, z0), P(x1, y1, z0), g("n"))
        if "s" not in skip: self.patch(P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1), g("s"))
        if "w" not in skip: self.patch(P(x0, y0, z0), P(x0, y0, z1), P(x0, y1, z1), P(x0, y1, z0), g("w"))
        if "e" not in skip: self.patch(P(x1, y0, z1), P(x1, y0, z0), P(x1, y1, z0), P(x1, y1, z1), g("e"))

    def tube(self, points, radius, tile, sides=6, caps=True, flat=1.0):
        """A spar, a post, a rope along points; radius = number or one per point."""
        pts = [np.array(p, float) for p in points]
        rad = radius if isinstance(radius, (list, tuple, np.ndarray)) else [radius] * len(pts)
        rings, up = [], None
        for i, p in enumerate(pts):
            t = pts[min(i + 1, len(pts) - 1)] - pts[max(i - 1, 0)]
            t /= np.linalg.norm(t) + 1e-9
            if up is None:
                up = np.array((0, 1, 0.0)) if abs(t[1]) < 0.9 else np.array((0, 0, 1.0))
            s = np.cross(t, up); s /= np.linalg.norm(s) + 1e-9
            up = np.cross(s, t)
            rings.append([p + rad[i] * (math.cos(2 * math.pi * (k + 0.5) / sides) * s * flat + math.sin(2 * math.pi * (k + 0.5) / sides) * up) for k in range(sides)])
        x, y, tw, th = tile if isinstance(tile, tuple) else (0, tile, 256, STRIP)
        run = 0.0
        for i in range(len(pts) - 1):
            l = np.linalg.norm(pts[i + 1] - pts[i]) * 16
            u0 = run % tw
            u1 = u0 + min(l, tw)
            if u1 > tw:
                u0, u1 = max(0, tw - l), tw
            for k in range(sides):
                m = (k + 1) % sides
                v0, v1 = th * k / sides, th * (k + 1) / sides
                self.quad(tuple(rings[i][k]), tuple(rings[i + 1][k]), tuple(rings[i + 1][m]), tuple(rings[i][m]), ((x + u0, y + v0), (x + u1, y + v0), (x + u1, y + v1), (x + u0, y + v1)))
            run += l
        if caps:
            for ring, back in ((rings[0], False), (rings[-1], True)):
                for k in range(1, sides - 1, 2):
                    q = [ring[0], ring[k], ring[k + 1], ring[min(k + 2, sides - 1)]]
                    q = q[::-1] if back else q
                    self.quad(*map(tuple, q), ((x + 1, y + 1), (x + 4, y + 1), (x + 4, y + 4), (x + 1, y + 4)))

    def lathe(self, cx, cy, cz, profile, tile, sides=8, lean=(0, 0)):
        """Turned things: amphorae, barrels, mast tops. profile = [(radius, height)] from below."""
        x, y, tw, th = tile
        for i in range(len(profile) - 1):
            (r0, h0), (r1, h1) = profile[i], profile[i + 1]
            for k in range(sides):
                a, b = 2 * math.pi * k / sides, 2 * math.pi * (k + 1) / sides
                P = lambda r, h, w: (cx + r * math.cos(w) + lean[0] * h, cy + h, cz + r * math.sin(w) + lean[1] * h)
                u0, u1 = tw * k / sides, tw * (k + 1) / sides
                v0, v1 = th - min(th, h0 * 16) % (th + 0.01), th - min(th, h1 * 16) % (th + 0.01)
                self.quad(P(r0, h0, b), P(r0, h0, a), P(r1, h1, a), P(r1, h1, b), ((x + u1, y + v0), (x + u0, y + v0), (x + u0, y + v1), (x + u1, y + v1)))


def lerp(a, b, t): return a + (b - a) * t


def curve(xs, ys):
    """Smooth line through points (monotone in x)."""
    from scipy.interpolate import PchipInterpolator
    return PchipInterpolator(xs, ys)


class Ship:
    def __init__(self, name, length, beam):
        self.name, self.L, self.B, self.parts, self.seats, self.spots = name, length, beam, [], [], {}
        self.hull = self.part("hull")

    def part(self, name, kind="still", pivot=(0, 0, 0), extra=0.0, rig=False):
        p = Part(name, kind, pivot, extra, rig)
        self.parts.append(p)
        return p

    # ---------------------------------------------------------------- the hull
    def shape(self, half, sheer, keel, full=0.62, flare=0.8):
        """half(z), sheer(z), keel(z): half breadth at the rail, height of the rail, depth of the keel. z from -L/2 to L/2."""
        self.half, self.sheer, self.keel, self.full, self.flare = half, sheer, keel, full, flare

    def at(self, z, v):
        """Point on the starboard skin; v = 0 keel, 1 rail."""
        w, s, k = max(0.0, float(self.half(z))), float(self.sheer(z)), float(self.keel(z))
        return w * math.sin(math.pi / 2 * v ** self.full) ** self.flare, lerp(k, s, v)

    def width(self, z, y):
        """Half breadth at a height."""
        s, k = float(self.sheer(z)), float(self.keel(z))
        return self.at(z, max(0.0, min(1.0, (y - k) / max(0.01, s - k))))[0]

    def strakes(self, rows, z0=None, z1=None, n=26, deck=None, bulwark=0.8, rail="pine", inside="pine", deckwood="deck", step=1, cap=0.12):
        """rows from the rail downwards: (height in blocks, tile, how far it stands out). The last one runs down to the keel in several strakes."""
        h = self.hull
        z0, z1 = z0 if z0 is not None else -self.L / 2, z1 if z1 is not None else self.L / 2
        zs = [z0 + (z1 - z0) * (0.5 - 0.5 * math.cos(math.pi * i / n)) * 0.55 + (z1 - z0) * i / n * 0.45 for i in range(n + 1)]
        self.zs = zs
        lines = []                                                         # per station the points from the rail down
        for z in zs:
            s, k = float(self.sheer(z)), float(self.keel(z))
            high = max(0.02, s - k)
            top, pts = 0.0, []
            for height, tile, out in rows[:-1]:
                a, b = top, min(high, top + height)
                pts.append((a, b, tile, out)); top = b
            rest, m = high - top, rows[-1][0]
            for i in range(m):
                pts.append((top + rest * i / m, top + rest * (i + 1) / m, rows[-1][1], rows[-1][2]))
            lines.append((z, s, pts))
        for i in range(n):
            (za, sa, pa), (zb, sb, pb) = lines[i], lines[i + 1]
            for r in range(len(pa)):
                tile = pa[r][2]
                y = Y[tile] if isinstance(tile, str) else tile
                if tile in ("cedar", "pine", "tar"):
                    y += 8 * (r % 4)
                u0 = (za - z0) * 16 % 256
                u1 = u0 + (zb - za) * 16
                if u1 > 256:
                    u0, u1 = 256 - (zb - za) * 16, 256
                def P(z, s, q, low, out):
                    k = float(self.keel(z))
                    v = max(0.0, 1 - (q[1] if low else q[0]) / max(0.02, s - k))
                    x, yy = self.at(z, v)
                    return x + (out if x > 0.02 else 0), yy
                a0, a1 = P(za, sa, pa[r], False, pa[r][3]), P(za, sa, pa[r], True, pa[r][3])
                b0, b1 = P(zb, sb, pb[r], False, pb[r][3]), P(zb, sb, pb[r], True, pb[r][3])
                hgt = min(8, max(2, (pa[r][1] - pa[r][0] + pb[r][1] - pb[r][0]) / 2 * 16))
                v0, v1 = y, y + 8
                for s_ in (1, -1):
                    q = [(s_ * a1[0], a1[1], za), (s_ * b1[0], b1[1], zb), (s_ * b0[0], b0[1], zb), (s_ * a0[0], a0[1], za)]
                    uv = [(u0, v1), (u1, v1), (u1, v0), (u0, v0)]
                    if s_ > 0:
                        q, uv = q[::-1], uv[::-1]
                    h.quad(*q, uv)
                if pa[r][3] > 0.03:                                        # a wale has an upper and a lower edge
                    for low in (False, True):
                        n0, n1 = P(za, sa, pa[r], low, pa[r][3]), P(zb, sb, pb[r], low, pb[r][3])
                        m0, m1 = P(za, sa, pa[r], low, 0), P(zb, sb, pb[r], low, 0)
                        for s_ in (1, -1):
                            q = [(s_ * m0[0], m0[1], za), (s_ * m1[0], m1[1], zb), (s_ * n1[0], n1[1], zb), (s_ * n0[0], n0[1], za)]
                            uv = [(u0, y), (u1, y), (u1, y + 2), (u0, y + 2)]
                            if (s_ > 0) == low:
                                q, uv = q[::-1], uv[::-1]
                            h.quad(*q, uv)
        self.deck_ = deck or (lambda z: float(self.sheer(z)) - bulwark)
        # rail: a flat plank on the edge; inside the bulwark; the deck
        for i in range(n):
            za, zb = zs[i], zs[i + 1]
            wa, wb, sa, sb = float(self.half(za)), float(self.half(zb)), float(self.sheer(za)), float(self.sheer(zb))
            u0 = (za - z0) * 16 % 256
            u1 = u0 + (zb - za) * 16
            if u1 > 256:
                u0, u1 = 256 - (zb - za) * 16, 256
            t = 0.16
            ia, ib = max(0, wa - t), max(0, wb - t)
            oa, ob = wa + 0.05 if wa > 0.05 else wa, wb + 0.05 if wb > 0.05 else wb
            da, db = min(sa - 0.02, self.deck_(za)), min(sb - 0.02, self.deck_(zb))
            fa, fb = max(0, self.width(za, da) - t), max(0, self.width(zb, db) - t)
            yr, yi, yd = Y[rail], Y[inside], Y[deckwood]
            for s_ in (1, -1):
                def put(q, uv, flip):
                    if (s_ > 0) == flip:
                        q, uv = q[::-1], uv[::-1]
                    h.quad(*q, uv)
                put([(s_ * oa, sa + cap, za), (s_ * ob, sb + cap, zb), (s_ * ib, sb + cap, zb), (s_ * ia, sa + cap, za)], [(u0, yr), (u1, yr), (u1, yr + 4), (u0, yr + 4)], True)
                put([(s_ * oa, sa, za), (s_ * ob, sb, zb), (s_ * ob, sb + cap, zb), (s_ * oa, sa + cap, za)], [(u0, yr + 7), (u1, yr + 7), (u1, yr + 5), (u0, yr + 5)], True)
                if wa > 0.3 or wb > 0.3:
                    put([(s_ * fa, da, za), (s_ * fb, db, zb), (s_ * ib, sb + cap, zb), (s_ * ia, sa + cap, za)], [(u0, yi + 16), (u1, yi + 16), (u1, yi), (u0, yi)], False)
            m = max(1, math.ceil(max(fa, fb) * 2 / 2.0))
            for j in range(m):
                xa0, xa1, xb0, xb1 = lerp(-fa, fa, j / m), lerp(-fa, fa, (j + 1) / m), lerp(-fb, fb, j / m), lerp(-fb, fb, (j + 1) / m)
                vb = yd + 32 * (0 if j % 2 == 0 else 0)
                h.quad((xa1, da, za), (xa0, da, za), (xb0, db, zb), (xb1, db, zb), ((u0, vb + min(31, (xa1 - xa0) * 16)), (u0, vb), (u1, vb), (u1, vb + min(31, (xa1 - xa0) * 16))))

    # ---------------------------------------------------------------- what stands on it
    def mast(self, z, foot, top, r=0.24, rake=0.0, part=None, tile="pine", head=True):
        p = part or self.hull
        p.tube([(0, foot, z), (0, lerp(foot, top, 0.5), z + rake * 0.5), (0, top, z + rake)], [r, r * 0.92, r * 0.62], Y[tile], 6)
        for q in (0.12, 0.3, 0.55, 0.8):                                   # rope round the mast
            yy = lerp(foot, top, q)
            p.tube([(0, yy, z + rake * q), (0, yy + 0.16, z + rake * q)], r * 1.12, Y["rope"], 6, False)
        if head:
            p.lathe(0, top - 0.1, z + rake, [(r * 0.7, 0), (r * 1.3, 0.12), (r * 1.3, 0.3), (r * 0.4, 0.5), (0.02, 0.62)], Y["gold"], 6)

    def rope(self, a, b, part=None, r=0.035, sag=0.0):
        p = part or self.hull
        if sag:
            m = tuple((np.array(a) + np.array(b)) / 2 - np.array((0, sag, 0)))
            p.tube([a, m, b], r, Y["rope"], 3, False)
        else:
            p.tube([a, b], r, Y["rope"], 3, False)

    def square_sail(self, z, yard, width, drop, tile, sign=None, belly=1.5, rake=0.0, foot=0.92, rig=False, name="sail", r=0.13, nx=8, ny=6, spar="cedar", signsize=4.2):
        """Yard with a square sail that the wind from astern fills, and the rolled-up sail for the harbour."""
        y = self.part(name + "_yard", "still", rig=rig)
        zz = z + 0.32
        w = width / 2
        y.tube([(-w - 0.5, yard - 0.05, zz), (-w * 0.5, yard + 0.06, zz), (0, yard + 0.1, zz), (w * 0.5, yard + 0.06, zz), (w + 0.5, yard - 0.05, zz)], [r * 0.6, r, r * 1.25, r, r * 0.6], Y[spar], 6)
        s = self.part(name, "sail", (0, yard, zz), rig=rig)
        x, ty, tw, th = Y[tile]

        def P(u, v):                                                       # u -1..1, v 0 (yard) .. 1 (foot)
            ww = w * lerp(1, foot, v)
            b = belly * math.cos(u * math.pi / 2 * 0.86) * math.sin(math.pi * min(1, 0.12 + 0.80 * v)) ** 0.8
            return u * ww, yard - 0.12 - drop * v + 0.35 * (abs(u) ** 2) * v * 0.6 + 0.25 * (1 - u * u) * v * v, zz + b
        W, D = width * 16, drop * 16
        nx, ny = max(nx, math.ceil(W / tw)), max(ny, math.ceil(D / th))
        cu, cv = math.ceil(W / tw / 1.0), math.ceil(D / th)
        nx, ny = cu * max(1, round(nx / cu)), cv * max(1, round(ny / cv))
        for i in range(nx):
            for j in range(ny):
                u0, u1, v0, v1 = -1 + 2 * i / nx, -1 + 2 * (i + 1) / nx, j / ny, (j + 1) / ny
                k, l = nx // cu, ny // cv
                X0, X1, Y0, Y1 = x + tw * (i % k) / k, x + tw * (i % k + 1) / k, ty + th * (j % l) / l, ty + th * (j % l + 1) / l
                s.quad(P(u0, v1), P(u1, v1), P(u1, v0), P(u0, v0), ((X0, Y1), (X1, Y1), (X1, Y0), (X0, Y0)), True)
        if sign:                                                           # painted on: a second skin a finger before and behind it
            sx, sy, sw, sh = Y[sign]
            m = 6
            c, half = 0.47, signsize / 2
            for i in range(m):
                for j in range(m):
                    u0, u1 = (-half + signsize * i / m) / w, (-half + signsize * (i + 1) / m) / w
                    v0, v1 = c - half / drop + signsize / drop * j / m, c - half / drop + signsize / drop * (j + 1) / m
                    uv = ((sx + sw * i / m, sy + sh * (j + 1) / m), (sx + sw * (i + 1) / m, sy + sh * (j + 1) / m), (sx + sw * (i + 1) / m, sy + sh * j / m), (sx + sw * i / m, sy + sh * j / m))
                    f = lambda p, o: (p[0], p[1], p[2] + o)
                    a, b, cc, d = P(u0, v1), P(u1, v1), P(u1, v0), P(u0, v0)
                    s.quad(*(f(p, 0.07) for p in (a, b, cc, d)), uv)
                    s.quad(*(f(p, -0.10) for p in (d, cc, b, a)), (uv[3], uv[2], uv[1], uv[0]))
        ropes = self.part(name + "_sheets", "sheet", (0, yard, zz), rig=rig)      # only there when the sail is fully set
        for u in (-1, 1):
            a = P(u, 1)
            ropes.tube([a, (a[0] * 0.9, a[1] - 0.05, a[2] - 0.05), (u * (self.width(max(-self.L / 2 + 2, z - 5), 1.0)), self.deck_(z - 5) + 0.5 if not rig else 0.9, z - 5)], 0.035, Y["rope"], 3, False)
        f = self.part(name + "_furled", "furl", (0, yard, zz), rig=rig)
        n = max(4, int(width / 1.4))
        f.tube([(-w * 0.97 + 2 * w * 0.97 * i / n, yard - 0.32 - (0.07 if i % 2 else 0), zz + 0.05) for i in range(n + 1)], [0.20 if i in (0, n) else 0.30 if i % 2 else 0.24 for i in range(n + 1)], (x, ty, tw, th), 6)
        return y, s

    def pennant(self, y, z, tile="linenflag", long=2.4, rig=False):
        f = self.part("pennant", "flag", (0, y, z), rig=rig)
        n = 5
        x, ty, tw, th = Y[tile]
        for i in range(n):
            a, b = i / n, (i + 1) / n
            ha, hb = 0.32 * (1 - a * 0.85), 0.32 * (1 - b * 0.85)
            f.quad((0, y - ha, z + 0.05 + a * long), (0, y - hb, z + 0.05 + b * long), (0, y + hb, z + 0.05 + b * long), (0, y + ha, z + 0.05 + a * long),
                   ((x + 16 * a, ty + 15), (x + 16 * b, ty + 15), (x + 16 * b, ty + 1), (x + 16 * a, ty + 1)), True)

    def steering_oar(self, z, y, side, long=5.2, blade=1.9, r=0.10):
        """The great oar at the quarter."""
        x = side * (self.width(z, y) + 0.22)
        p = self.part("rudder", "rudder", (x, y, z), side)
        top, low = (x - side * 0.25, y + long * 0.36, z + 0.9), (x + side * 0.12, y - long * 0.64, z - 1.5)
        a, b = np.array(top), np.array(low)
        p.tube([top, tuple(a * 0.4 + b * 0.6), low], [r, r, r * 0.8], Y["pine"], 5)
        c, d = a * 0.42 + b * 0.58, b
        q = np.array((0, 0.28, -0.52)) * 0.62
        yb = Y["cedar"]
        for s_ in (0.05, -0.05):
            o_ = np.array((s_, 0, 0))
            k = [tuple(c + o_), tuple(d + q * 0.9 + o_), tuple(d - q * 0.9 + o_), tuple(c - q * 0.5 + o_)]
            k = [tuple(c + q * 0.6 + o_), tuple(d + q + o_), tuple(d - q + o_), tuple(c - q * 0.6 + o_)]
            uv = [(0, yb), (40, yb), (40, yb + 14), (0, yb + 14)]
            p.quad(*(k if s_ < 0 else k[::-1]), uv if s_ < 0 else uv[::-1])
        self.hull.box(x - side * 0.05 - 0.12, y - 0.2, z - 0.2, x + 0.12, y + 0.2, z + 0.2, Y["tar"])
        return x

    def oars(self, n, z0, z1, y, long=5.0, drop=1.0, tile="pine", inboard=0.9):
        """A bank of oars on either side; each moves in the game about its thole pin."""
        for i in range(n):
            z = lerp(z0, z1, i / max(1, n - 1))
            for s_ in (1, -1):
                x = s_ * (self.width(z, y) + 0.05)
                p = self.part("oar", "oar", (x, y, z), s_)
                k = math.hypot(long, drop + y)
                tip = (x + s_ * long, -drop, z)
                p.tube([(x - s_ * inboard, y + (y + drop) * inboard / long, z), (x, y, z), tip], [0.055, 0.055, 0.04], Y[tile], 4, False)
                a, b = np.array((x + s_ * long * 0.8, lerp(y, -drop, 0.8), z)), np.array(tip)
                yb = Y["pine"]
                for t_, (dz) in ((1, 0.17),):
                    uv = ((0, yb), (18, yb), (18, yb + 5), (0, yb + 5))
                    p.quad((a[0], a[1] + 0.02, a[2] - dz), (b[0], b[1] + 0.02, b[2] - dz), (b[0], b[1] + 0.02, b[2] + dz), (a[0], a[1] + 0.02, a[2] + dz), uv, True)

    def man(self, i, x, y, z, look=0, arms=(10, -10), sit=False, part=None, hold=None):
        """A sailor of 1.75 blocks. look = degrees, 0 = towards the bow; arms = degrees they are lifted forward."""
        p = part or self.hull
        X, T, _, _ = Y[f"man{i}"]
        ca, sa, k = math.cos(math.radians(look)), math.sin(math.radians(look)), 1.75 / 32
        base = y - (10 * k if sit else 0)

        def limb(cx, cy, cz, w, h, dd, uvs, angle=0.0, hang=True):
            """box with its joint at its upper end"""
            c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))

            def P(a, b, e):                                                # a across, b down from the joint, e forward
                f, g = e * c + b * s, -b * c + e * s
                a2, f2 = cx + a, cz + f
                return x + (a2 * ca + f2 * sa) * k, base + (cy + g) * k, z + (-a2 * sa + f2 * ca) * k
            w2, d2 = w / 2, dd / 2
            faces = {"f": [P(w2, h, d2), P(-w2, h, d2), P(-w2, 0, d2), P(w2, 0, d2)], "b": [P(-w2, h, -d2), P(w2, h, -d2), P(w2, 0, -d2), P(-w2, 0, -d2)],
                     "r": [P(-w2, h, d2), P(-w2, h, -d2), P(-w2, 0, -d2), P(-w2, 0, d2)], "l": [P(w2, h, -d2), P(w2, h, d2), P(w2, 0, d2), P(w2, 0, -d2)],
                     "t": [P(w2, 0, d2), P(-w2, 0, d2), P(-w2, 0, -d2), P(w2, 0, -d2)], "u": [P(w2, h, -d2), P(-w2, h, -d2), P(-w2, h, d2), P(w2, h, d2)]}
            for f, q in faces.items():
                (u, v, uw, vh) = uvs.get(f, uvs["*"])
                q = q[::-1]
                p.quad(*q, ((X + u, T + v), (X + u + uw, T + v), (X + u + uw, T + v + vh), (X + u, T + v + vh))) if True else None
        limb(0, 32, 0, 8, 8, 8, {"f": (0, 0, 8, 8), "l": (8, 0, 8, 8), "r": (8, 0, 8, 8), "b": (16, 0, 8, 8), "t": (24, 0, 8, 8), "*": (2, 5, 3, 2)})
        limb(0, 24, 0, 8, 12, 4, {"f": (0, 8, 8, 12), "b": (8, 8, 8, 12), "*": (8, 8, 4, 12), "t": (0, 8, 8, 4)})
        for s_, a in ((1, arms[0]), (-1, arms[1])):
            limb(s_ * 5.6, 23.6, 0, 3.4, 12, 3.6, {"*": (16, 8, 4, 12), "t": (16, 8, 4, 3), "u": (16, 17, 4, 3)}, a)
        for s_ in (1, -1):
            limb(s_ * 2, 12, 0, 3.8, 12, 3.9, {"*": (20, 8, 4, 12), "u": (20, 17, 4, 3)}, 80 if sit else s_ * 6)

    # ---------------------------------------------------------------- cargo
    def amphora(self, x, y, z, part=None, k=1.0, lean=(0, 0)):
        (part or self.hull).lathe(x, y, z, [(0.05 * k, 0), (0.17 * k, 0.24 * k), (0.21 * k, 0.55 * k), (0.15 * k, 0.76 * k), (0.07 * k, 0.86 * k), (0.07 * k, 1.02 * k), (0.10 * k, 1.05 * k)], Y["clay"], 6, lean)

    def barrel(self, x, y, z, part=None, k=1.0):
        p = part or self.hull
        p.lathe(x, y, z, [(0.30 * k, 0), (0.38 * k, 0.25 * k), (0.38 * k, 0.7 * k), (0.30 * k, 0.95 * k), (0.02, 0.95 * k)], Y["barrel"], 8)

    def sack(self, x, y, z, part=None, turn=0):
        p = part or self.hull
        p.box(x - 0.34, y, z - 0.24, x + 0.34, y + 0.30, z + 0.24, Y["sack"], turn=(turn, x, z))
        p.box(x - 0.27, y + 0.30, z - 0.18, x + 0.27, y + 0.40, z + 0.18, Y["sack"], "b", turn=(turn, x, z))


# ------------------------------------------------------------------ light, file, picture

_lib = None


def lib():
    global _lib
    if _lib is None:
        so = "/tmp/look.so"
        src = os.path.join(HERE, "look.c")
        if not os.path.exists(so) or os.path.getmtime(so) < os.path.getmtime(src):
            os.system(f"gcc -O3 -march=native -ffast-math -shared -fPIC {src} -o {so} -lm")
        _lib = ctypes.CDLL(so)
    return _lib


F = ctypes.POINTER(ctypes.c_float)


def arr(a): return a.ctypes.data_as(F)


def light(ship):
    """Darkens every corner by what stands around it. Moving parts neither give nor take shadow, but for the sail."""
    tris, pts, nor, keep = [], [], [], []
    for p in ship.parts:
        for q in p.quads:
            a, b, c, d = (np.array(v[:3], np.float32) for v in q)
            n = np.cross(c - a, d - b)
            n = n / (np.linalg.norm(n) + 1e-9)
            if p.kind in ("still", "cargo"):
                tris += [a, b, c, a, c, d]
            m = (a + b + c + d) / 4
            for v in (a, b, c, d):
                pts.append(v * 0.94 + m * 0.06); nor.append(n)
    T, P, N = (np.array(v, np.float32) for v in (tris, pts, nor))
    out = np.zeros(len(P), np.float32)
    lib().shade(arr(T), len(T) // 3, arr(P), arr(N), len(P), 72, ctypes.c_float(3.2), arr(out))
    ship.light = np.clip(0.42 + 0.62 * out ** 0.8, 0, 1).reshape(-1, 4)


def write(ship, folder):
    """parts of quads, big-endian: see client/ship/ShipMesh.java."""
    b = bytearray(b"RRS1")
    b += struct.pack(">ffH", ship.L, ship.B, len(ship.seats))
    for s in ship.seats:
        b += struct.pack(">ffff", *s)
    b += struct.pack(">H", len(ship.parts))
    k = 0
    for p in ship.parts:
        n = p.name.encode()
        b += struct.pack(">B", len(n)) + n + struct.pack(">BB", {"still": 0, "sail": 1, "furl": 2, "oar": 3, "rudder": 4, "flag": 5, "cargo": 6, "sheet": 7}[p.kind], 1 if p.rig else 0) + struct.pack(">ffffI", *p.pivot, p.extra, len(p.quads))
        for q in p.quads:
            for v, l in zip(q, ship.light[k]):
                b += struct.pack(">fffHHB", v[0], v[1], v[2], int(round(v[3] / 256 * 65535)), int(round(v[4] / 384 * 65535)), int(l * 255))
            k += 1
    os.makedirs(folder, exist_ok=True)
    with open(os.path.join(folder, ship.name + ".ship"), "wb") as f:
        f.write(gzip.compress(bytes(b), mtime=0))
    return k


def picture(ship, cams, size=(900, 560), sail=True, water=0.0):
    from PIL import Image
    tex = np.asarray(Image.open(os.path.join(HERE, "..", "..", "src/main/resources/assets/rebuildrome/textures/entity/ships.png")).convert("RGBA")).copy()
    q, k = [], 0
    for p in ship.parts:
        for a in p.quads:
            if not (p.kind == "furl" and sail or p.kind == "sail" and not sail):
                for v, l in zip(a, ship.light[k]):
                    q += [*v, l]
            k += 1
    Q = np.array(q, np.float32)
    w, h = size
    out = []
    for cam in cams:
        im = np.zeros((h, w, 3), np.uint8)
        im[:] = np.linspace((150, 190, 235), (205, 222, 240), h)[:, None].astype(np.uint8)
        eye, to = np.array(cam[:3], float), np.array(cam[3:6], float)
        f = (to - eye) / np.linalg.norm(to - eye)
        r = np.cross(f, (0, 1, 0)); r /= np.linalg.norm(r); u = np.cross(r, f)
        s = h / (2 * math.tan(math.radians(cam[6]) / 2))
        xx, yy = np.meshgrid(np.arange(w) + 0.5, np.arange(h) + 0.5)
        dy = f[1] * s + u[1] * (h / 2 - yy) + r[1] * (xx - w / 2)
        if eye[1] > water:
            im[dy < 0] = (58, 104, 168)
        D = np.zeros((h, w), np.float32)
        C = np.array(cam, np.float32)
        lib().draw(arr(Q), len(Q) // 24, tex.ctypes.data_as(ctypes.c_char_p), 256, 384, im.ctypes.data_as(ctypes.c_char_p), w, h, arr(C), ctypes.c_float(water), arr(D))
        out.append(im)
    return out
