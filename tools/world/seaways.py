"""The ways of all ships and boats of the drawn world, worked out beforehand (docs/systeme/schiffe.md).

    python3 tools/world/seaways.py [picture.png]        writes mare/seaways.json and mare/seaways.bin

Every ship goes round and round on one track in one fixed time, so where it is follows from the clock alone: server and client reckon the same, nothing has to
be calculated for ships that nobody sees, and that no two ships ever meet too closely can be proved here. A track is a list of places two seconds apart.
Where a road bridges a river is only known in the game; there the boats shift sideways into the middle opening (ship/Seaways.java).
"""
import gzip
import json
import math
import os
import subprocess
import sys

import numpy as np
from scipy import ndimage as nd
from skimage.graph import MCP_Geometric

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
MARE = os.path.join(ROOT, "src/main/resources/data/rebuildrome/rebuildrome/mare")
WATER = 62.9                                                              # top of the sea
TICKS = 40                                                                # between two places of a track
ROUND = 144000                                                            # every track fits so many times into this: two hours
FRONT = [(0, 1), (-1, 0), (0, -1), (1, 0)]

# length, breadth, draught, height over the water (mast down where it can be laid down), speed in blocks a second
SHIPS = {"corbita": (32.6, 9.2, 1.9, 16, 7.4), "holkas": (28, 7.6, 1.7, 14, 7.8), "gaulos": (29, 8.6, 1.8, 14.5, 7.6), "liburna": (36, 14.6, 1.3, 12, 8.2), "scapha": (7.8, 5.6, 0.6, 2.4, 2.4),
         "baris": (15.8, 5.0, 0.75, 4.9, 3.3), "papyrus": (7.7, 2.0, 0.5, 3.0, 2.2), "monoxyl": (7.6, 2.6, 0.45, 2.2, 3.0), "prahm": (18.4, 4.8, 0.65, 3.2, 3.0)}

# measured from the middle of the wonder, its front = +: where the bow lies; how far the pier reaches to either side (negative = the piers lie outside, this far from
# the middle to their inner edge); where the way in begins to swing over to the berth, and how far before the berth it has done so (any pair for which `strikes` finds
# nothing will do); length of the channel that is dug
GAP = 0.8                                                                 # water between hull and pier
HARBOURS = {"ostia": (-36.5, 2.5, 44, 12, 16), "alexandreia": (-37.0, 2.5, 44, 12, 8), "syrakusai": (-7.0, 2.5, 44, 0, 0), "peiraieus": (-7.0, 2.5, 44, 0, 16), "rhodos": (-7.0, 2.5, 44, 0, 16), "karthago": (40.5, -10.5, 96, 0, 16)}


# ------------------------------------------------------------------ the water

def depths():
    out = "/tmp/seaways"
    os.makedirs(out, exist_ok=True)
    f = out + "/depth.bin"
    src = [os.path.join(ROOT, "src/main/java/io/github/iixtapout/rebuildrome/mare", n + ".java") for n in ("MareMap", "MareClimate", "MareRock")] + [os.path.join(ROOT, "tools/world/Depth.java")]
    newest = max(os.path.getmtime(p) for p in src + [os.path.join(MARE, n + ".png") for n in ("coast", "high", "river", "climate")])
    if not os.path.exists(f) or os.path.getmtime(f) < newest:
        gson = subprocess.run("find /root/.gradle ~/.gradle -name 'gson-2.10.1.jar' | head -1", shell=True, capture_output=True, text=True).stdout.strip()
        env = {**os.environ, "JAVA_TOOL_OPTIONS": ""}
        subprocess.run(["javac", "-d", out, "-cp", gson, *src], check=True, env=env)
        subprocess.run(["java", "-cp", f"{out}:{gson}:{ROOT}/src/main/resources", "io.github.iixtapout.rebuildrome.mare.Depth", f], check=True, env=env)
    with open(f, "rb") as b:
        w, h, s, x0, z0 = (int(v) for v in np.frombuffer(b.read(20), ">i4"))
        y = np.frombuffer(b.read(4 * w * h), ">f4").reshape(h, w).astype(np.float32)
        r = np.frombuffer(b.read(4 * w * h), ">f4").reshape(h, w).astype(np.float32)
    return y, r, s, x0, z0


Y, R, S, X0, Z0 = depths()
H, W = Y.shape
SEA = R > 500
cell = lambda x, z: (int(math.floor((z - Z0) / S)), int(math.floor((x - X0) / S)))
place = lambda j, i: (X0 + i * S + S / 2, Z0 + j * S + S / 2)


def smoothstep(t):
    t = np.clip(t, 0, 1)
    return t * t * (3 - 2 * t)


def resample(p, step):
    p = np.asarray(p, float)
    l = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(p, axis=0).T))])
    keep = np.concatenate([[True], np.diff(l) > 1e-6])
    p, l = p[keep], l[keep]
    n = max(2, int(round(l[-1] / step)) + 1)
    u = np.linspace(0, l[-1], n)
    return np.stack([np.interp(u, l, p[:, 0]), np.interp(u, l, p[:, 1])], 1)


def soften(p, sigma, ends=None):
    """Rounds a line; its ends stay where they are and keep their direction."""
    if len(p) < 5:
        return p
    q = np.concatenate([2 * p[0] - p[1:80][::-1], p, 2 * p[-1] - p[-80:-1][::-1]])
    k = len(p[1:80])
    return nd.gaussian_filter1d(q, sigma, axis=0, mode="nearest")[k:k + len(p)]


def bilinear(a, p):
    u, v = (p[:, 0] - X0) / S - 0.5, (p[:, 1] - Z0) / S - 0.5
    return nd.map_coordinates(a, [v, u], order=1, mode="nearest")


# ------------------------------------------------------------------ on the open sea

def sea_room():
    """Distance to water too shallow for the great ships, every four blocks."""
    deep = (Y < WATER - 2.9) & SEA
    return nd.distance_transform_edt(deep).astype(np.float32) * S


ROOM = sea_room()
COARSE = 2                                                                # the search runs on a grid of eight blocks
room8 = ROOM[:H // COARSE * COARSE, :W // COARSE * COARSE].reshape(H // COARSE, COARSE, W // COARSE, COARSE).min((1, 3))
cost8 = np.where(room8 < 7, -1, 1 + 4 * np.exp(-room8 / 16) + 0.5 * np.exp(-room8 / 90)).astype(np.float64)


def sail(a, b):
    """Shortest safe way over the open sea."""
    c = lambda p: (int((p[1] - Z0) / (S * COARSE)), int((p[0] - X0) / (S * COARSE)))
    m = MCP_Geometric(cost8, fully_connected=True)
    ca, cb = c(a), c(b)
    assert cost8[ca] > 0 and cost8[cb] > 0, ("no open water", a, b, room8[ca], room8[cb])
    m.find_costs([ca], [cb])
    way = m.traceback(cb)
    p = np.array([(X0 + (i + 0.5) * S * COARSE, Z0 + (j + 0.5) * S * COARSE) for j, i in way], float)
    p[0], p[-1] = a, b
    return straighten(p)


def straighten(p):
    """The grid knows eight directions only: where the sea is wide the way runs straight from one corner to the next."""
    out, i = [p[0]], 0
    while i < len(p) - 1:
        j = len(p) - 1
        while j > i + 1:
            n = max(2, int(np.hypot(*(p[j] - p[i])) / 8))
            u = np.linspace(0, 1, n)[:, None]
            if bilinear(ROOM, p[i] * (1 - u) + p[j] * u).min() > 60:
                break
            j -= max(1, (j - i) // 12)
        j = max(j, i + 1)
        out.append(p[j]); i = j
    return resample(np.array(out), 8.0) if len(out) > 1 else p


def turn(p, h, side, angle, radius, step=2.0):
    """Points of an arc that starts at p in direction h (unit vector); side +1 = to the right."""
    n = max(2, int(abs(angle) * radius / step))
    r = np.array((-h[1], h[0])) * side                                     # to the right of h on a map whose z runs down
    c = p + r * radius
    out = []
    for k in range(1, n + 1):
        a = angle * k / n
        out.append(c - r * radius * math.cos(a) + np.array(h) * radius * math.sin(a))
    d = np.array(h) * math.cos(angle) + r * math.sin(angle)
    return out, d


class Port:
    def __init__(self, w):
        self.id, self.x, self.z = w["town"], w["x"] + 0.5, w["z"] + 0.5
        self.f = np.array(FRONT[w["turns"]], float)
        self.bow, self.pier, self.straight, self.last, self.channel = HARBOURS[self.id]
        self.mouth = {"karthago": 74, "ostia": 57, "alexandreia": 57}.get(self.id, 55)
        self.out = self.mouth + self.channel + 46                         # here the ships turn

    def at(self, dx, dz):
        f = self.f
        return np.array((self.x + dx * f[1] + dz * f[0], self.z - dx * f[0] + dz * f[1]))

    def lane(self, ship, berth):
        """The way in, from the open water to the berth. berth: -1 or 1."""
        L, B = SHIPS[ship][:2]
        B = 6.6 if ship == "liburna" else B                             # the oars are shipped
        off = berth * (self.pier + GAP + B / 2 if self.pier > 0 else -self.pier - GAP - B / 2)
        end = self.bow + L / 2
        a, b = self.straight, end + self.last
        z = np.linspace(self.out, end, 160)
        x = off * smoothstep((a - z) / (a - b))
        return np.array([self.at(u, v) for u, v in zip(x, z)])


# ------------------------------------------------------------------ time

def pace(p, vmax, a=0.16, start=0.0, end=0.0, slow=None, lateral=0.32):
    """Time at every point of a line (points one block apart or so): gathers way, slows down in bends and before the end."""
    d = np.hypot(*np.diff(p, axis=0).T)
    t = np.gradient(nd.gaussian_filter1d(p, 3, axis=0, mode="nearest"), axis=0)
    h = np.unwrap(np.arctan2(t[:, 1], t[:, 0]))
    k = np.abs(np.gradient(h)) / np.maximum(1e-6, np.gradient(np.concatenate([[0], np.cumsum(d)])))
    v = np.minimum(vmax, np.sqrt(lateral / np.maximum(nd.gaussian_filter1d(k, 4), 1e-5)))
    if slow is not None:
        v = np.minimum(v, slow)
    v[0], v[-1] = start, end
    for i in range(1, len(v)):
        v[i] = min(v[i], math.sqrt(v[i - 1] ** 2 + 2 * a * d[i - 1]))
    for i in range(len(v) - 2, -1, -1):
        v[i] = min(v[i], math.sqrt(v[i + 1] ** 2 + 2 * a * d[i]))
    dt = 2 * d / np.maximum(0.05, v[1:] + v[:-1])
    return np.concatenate([[0], np.cumsum(dt)]), v


class Track:
    """Pieces of way one after the other; becomes places every two seconds."""
    def __init__(self, name, ship, kind):
        self.name, self.ship, self.kind = name, ship, kind
        self.t, self.p, self.h, self.sail, self.calls = [0.0], [], [], [], []

    def go(self, p, vmax, back=False, slow=None, sails=True, a=0.16):
        p = resample(p, 1.0)
        if slow is not None:
            slow = np.interp(np.linspace(0, 1, len(p)), np.linspace(0, 1, len(slow)), slow)
        t, v = pace(p, vmax, a, slow=slow)
        g = np.gradient(nd.gaussian_filter1d(p, 2, axis=0, mode="nearest"), axis=0)
        h = np.arctan2(g[:, 1], g[:, 0]) + (math.pi if back else 0)
        t0 = self.t[-1]
        self._add(t0 + t, p, h, (v > 0.62 * vmax) & sails)

    def _add(self, t, p, h, s):
        first = not self.p
        self.t = (self.t[:-1] if first else self.t) + list(t if first else t[1:])
        self.p += list(p if first else p[1:]); self.h += list(h if first else h[1:]); self.sail += list(s if first else s[1:])

    def wait(self, seconds, call=None):
        t0 = self.t[-1]
        self.t.append(t0 + seconds); self.p.append(self.p[-1]); self.h.append(self.h[-1]); self.sail.append(False)
        if call:
            self.calls.append([t0, t0 + seconds, *call])

    def pivot(self, angle, seconds):
        """Turns on the spot."""
        n = 8
        t0, h0 = self.t[-1], self.h[-1]
        for k in range(1, n + 1):
            self.t.append(t0 + seconds * k / n); self.p.append(self.p[-1]); self.h.append(h0 + angle * float(smoothstep(k / n))); self.sail.append(False)

    def finish(self, period=None):
        """Places in even steps of time. The whole round takes a fraction of ROUND: what is left over is spent at the berths and by sailing a little slower."""
        t, p, h = np.array(self.t), np.array(self.p), np.unwrap(np.array(self.h))
        total = t[-1] * 20
        m = 1
        while ROUND / (2 * m) >= total * 0.94:                             # halves of halves: so two boats that meet always meet at the same places
            m *= 2
        want = (period or ROUND / m) / 20
        self.period = int(round(want * 20))
        assert self.period % TICKS == 0
        if total > self.period * 1.12:
            print('TOO LONG', self.name, round(total / 1200, 1), 'min')
        rest = sum(c[1] - c[0] for c in self.calls)
        spare = want - t[-1]
        longer = min(max(0.0, spare), 0.8 * rest)
        if rest > 0 and longer > 0:                                        # stay longer
            add = np.zeros_like(t)
            for c in self.calls:
                add[t >= c[1] - 1e-6] += longer * (c[1] - c[0]) / rest
            old = t.copy()
            t = t + add
            for c in self.calls:
                c[0], c[1] = float(np.interp(c[0], old, t)), float(np.interp(c[1] - 1e-3, old, t)) if False else float(t[np.argmin(np.abs(old - c[1]))])
        k = want / t[-1]
        t = t * k
        for c in self.calls:
            c[0] *= k; c[1] *= k
        n = self.period // TICKS
        u = np.arange(n) * TICKS / 20
        self.x, self.z = np.interp(u, t, p[:, 0]), np.interp(u, t, p[:, 1])
        self.head = np.interp(u, t, h)
        turnover = h[-1] - h[0]
        self.head_step = turnover
        self.sails = np.interp(u, t, np.array(self.sail, float)) > 0.5
        self.n = n
        self.speed = 1 / k
        return self


# ------------------------------------------------------------------ the great lines

def bearing(v): return math.atan2(v[1], v[0])


def line(name, ship, stops, speed=None):
    """A ship that begins at anchor lies there as she came in at the end of her round."""
    tr = line_(name, ship, stops, speed)
    return tr if isinstance(stops[0][0], Port) else line_(name, ship, stops, speed, tr.h[-1])


def line_(name, ship, stops, speed=None, first=0.0):
    """stops: (port, berth) or ("sea", x, z, seconds) = lies at anchor off a coast, or ("by", x, z) = only passes there. Round and round."""
    v = speed or SHIPS[ship][4]
    n = len(stops)
    tr = Track(name, ship, "sea")
    # for every stop: how one arrives there and how one leaves
    def where(s): return s[0].at(0, s[0].out) if isinstance(s[0], Port) else np.array((float(s[1]), float(s[2])))
    legs = []
    for i in range(n):
        a, b = stops[i], stops[(i + 1) % n]
        if b[0] == "by":
            continue
        via, k = [], i
        if a[0] == "by":
            continue
        pts = [a]
        k = (i + 1) % n
        while stops[k][0] == "by":
            pts.append(stops[k]); k = (k + 1) % n
        pts.append(stops[k])
        legs.append(pts)
    for i in range(n):
        if stops[i][0] != "by" and stops[(i + 1) % n][0] == "by":
            pts, k = [stops[i]], (i + 1) % n
            while stops[k][0] == "by":
                pts.append(stops[k]); k = (k + 1) % n
            pts.append(stops[k])
            legs = [l for l in legs if l[0] is not stops[i]] + [pts]
    order = [s for s in stops if s[0] != "by"]
    legs.sort(key=lambda l: next(k for k, s in enumerate(order) if s is l[0]))
    last_h = None
    for leg in legs:
        a, b = leg[0], leg[-1]
        # 1: at the quay, then backwards out of the harbour, the stern swings aside
        points = [where(s) for s in leg]
        if isinstance(a[0], Port):
            port, berth = a
            inward = port.lane(ship, berth)
            tr.p or tr._add(np.array([0.0]), inward[-1:], np.array([bearing(-port.f)]), np.array([False]))
            tr.wait(70, ("port", port.id, berth))
            go = resample(sail(points[0] + port.f * 40, points[1] if len(leg) > 2 or not isinstance(b[0], Port) else points[1] + b[0].f * 40), 8)
            d = go[min(len(go) - 1, 16)] - points[0]
            d = d / np.linalg.norm(d)
            right = np.array((-port.f[1], port.f[0]))                      # of somebody who looks out to sea
            side = 1 if np.dot(right, d) > 0 else -1                      # to this side the bow is to point in the end: the stern goes to the other
            back = list(inward[::-1])
            arc, h = turn(back[-1], port.f, -side, math.radians(78), 30)
            path = resample(np.array(back + arc), 1.0)
            slow = np.interp(np.arange(len(path)), [0, 25, 70, len(path)], [1.1, 1.3, 1.9, 1.9])
            tr.go(path, 1.9, back=True, slow=slow, sails=False, a=0.10)
            tr.wait(3)
            start, h = path[-1], -np.array(h)                              # where the bow points now
        else:
            start = points[0]
            tr.p or tr._add(np.array([0.0]), np.array([start]), np.array([first]), np.array([False]))
            tr.wait(a[3], ("road", a[5] if len(a) > 5 else "", 0))
            ahead = points[1] + (b[0].f * 55 if isinstance(b[0], Port) and len(points) == 2 else 0)
            go = resample(sail(start, ahead), 8)                           # she swings round at her anchor until the way is free before her
            w = bearing(go[min(len(go) - 1, 8)] - start)
            tr.pivot((w - tr.h[-1] + math.pi) % (2 * math.pi) - math.pi, 32)
            h = np.array((math.cos(w), math.sin(w)))
        # 2: over the sea
        goal = points[-1]
        way = [start, start + h * 26]
        mids = points[1:-1]
        cur = next((start + h * q for q in (60, 44, 30, 16) if room_at(start + h * q) > 24), start)
        way = [start, start + h * 8] if cur is start else [start, cur - h * 6]
        ends = mids + [goal + b[0].f * 55 if isinstance(b[0], Port) else goal]
        for e in ends:
            s_ = sail(cur, e)
            way += list(s_[3:-3] if len(s_) > 8 else s_[1:-1]); cur = e
        if isinstance(b[0], Port):
            lane = b[0].lane(ship, b[1])
            way += [goal + b[0].f * 40, goal + b[0].f * 14]
            way = resample(np.array(way + [goal]), 4.0)
            way = keep_right(round_off(way, name), 60, 90)
            whole = np.concatenate([way[:-1], lane])
            whole = resample(whole, 1.0)
            left = np.arange(len(whole))[::-1]
            slow = np.interp(left, [0, 12, 60, 150, 210], [0.7, 1.2, 2.2, 3.4, v])
        else:
            way = resample(np.array(way + [goal]), 4.0)
            whole = resample(keep_right(round_off(way, name), 60, 70), 1.0)
            slow = np.interp(np.arange(len(whole))[::-1], [0, 30, 120], [0.8, 2.4, v])
        tr.go(whole, v, slow=slow)
    return tr


def room_at(p):
    j, i = cell(p[0], p[1])
    return ROOM[min(max(j, 0), H - 1), min(max(i, 0), W - 1)]


def keep_right(p, first, last, off=15.0):
    """Whoever comes the other way passes on the left."""
    g = np.gradient(nd.gaussian_filter1d(p, 4, axis=0, mode="nearest"), axis=0)
    g /= np.maximum(1e-9, np.hypot(g[:, 0], g[:, 1]))[:, None]
    s = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(p, axis=0).T))])
    room = nd.minimum_filter1d(bilinear(ROOM, p), 15)
    o = np.minimum(off, np.maximum(0, room - 9) * 0.6) * smoothstep(s / first - 0.15) * smoothstep((s[-1] - s) / last - 0.3)
    return p + np.stack([-g[:, 1], g[:, 0]], 1) * nd.gaussian_filter1d(o, 6)[:, None]


def round_off(way, name):
    for sigma in (11, 8, 6, 4, 3, 2):
        q = soften(way, sigma)
        m = bilinear(ROOM, q)
        if m[8:-24].min() > 7.5 if len(m) > 40 else True:
            return q
    k = 8 + m[8:-24].argmin()
    raise AssertionError((name, "too close to the land", way[k], m[k]))


# ------------------------------------------------------------------ on the rivers

def water_of(name):
    """Mask of the water of one river system, from the sheet of rivers itself: what is deep enough for a boat and not the sea."""
    return (Y < WATER - 1.6) & ~SEA


FLOW = (Y < WATER - 1.4)
FLOOR = nd.distance_transform_edt(FLOW).astype(np.float32) * S            # room on a river: distance to the bank


def follow(points):
    """The middle of a river from place to place."""
    out = []
    for a, b in zip(points, points[1:]):
        (ja, ia), (jb, ib) = snap(a), snap(b)
        j0, j1, i0, i1 = max(0, min(ja, jb) - 260), min(H, max(ja, jb) + 260), max(0, min(ia, ib) - 260), min(W, max(ia, ib) + 260)
        room = FLOOR[j0:j1, i0:i1]
        cost = np.where(room < 5, -1.0, 1 + 60 / (room + 1.0) ** 1.3 + 1.5 * SEA[j0:j1, i0:i1]).astype(np.float64)
        m = MCP_Geometric(cost, fully_connected=True)
        c, _ = m.find_costs([(ja - j0, ia - i0)], [(jb - j0, ib - i0)])
        assert np.isfinite(c[jb - j0, ib - i0]), ("the river is cut", a, b)
        out += [place(j + j0, i + i0) for j, i in m.traceback((jb - j0, ib - i0))]
    return unspur(np.array(out, float))


def unspur(p, near=22.0, far=320):
    """A place to pass by may lie in a side arm: the way would go in and out again. Such a way there and back is left out."""
    out, i = [], 0
    while i < len(p):
        out.append(p[i])
        q = p[i + 1:i + 1 + far]
        if len(q) < 8:
            i += 1; continue
        d = np.hypot(*(q - p[i]).T)
        l = np.cumsum(np.hypot(*np.diff(np.concatenate([p[i:i + 1], q]), axis=0).T))
        k = np.nonzero((d < near) & (l > 2.6 * d + 26))[0]
        k = [c for c in k if (bilinear(FLOOR, p[i] + (q[c] - p[i]) * np.linspace(0, 1, 6)[:, None]) > 4).all()]
        i = i + 1 + k[-1] if k else i + 1
    return np.array(out)


def snap(p, far=70):
    """Nearest cell in the middle of a stream."""
    j, i = cell(*p)
    n = far // S + 30
    j0, i0 = max(0, j - n), max(0, i - n)
    room = FLOOR[j0:j + n + 1, i0:i + n + 1]
    jj, ii = np.mgrid[j0:j0 + room.shape[0], i0:i0 + room.shape[1]]
    d = np.hypot(jj - j, ii - i) * S
    k = np.where(room > 7, d - 1.2 * np.minimum(room, 40), 1e9).argmin()
    a, b = np.unravel_index(k, room.shape)
    assert room[a, b] > 7, ("no river at", p)
    return a + j0, b + i0


class River:
    """One stretch of a river: its middle, a point every two blocks."""
    def __init__(self, name, points):
        self.name = name
        self.mid = resample(soften(resample(follow(points), 4.0), 5), 2.0)
        self.len = 2.0 * (len(self.mid) - 1)
        g = np.gradient(nd.gaussian_filter1d(self.mid, 4, axis=0, mode="nearest"), axis=0)
        g /= np.maximum(1e-9, np.hypot(g[:, 0], g[:, 1]))[:, None]
        self.dir, self.right = g, np.stack([-g[:, 1], g[:, 0]], 1)
        self.room = nd.minimum_filter1d(bilinear(FLOOR, self.mid), 9)

    def near(self, p):
        d = np.hypot(self.mid[:, 0] - p[0], self.mid[:, 1] - p[1])
        k = int(d.argmin())
        return k, float(d[k])


LANDINGS = []                                                             # where a small jetty is built: x, z of its head, dx, dz from the bank out, length, people


def landing(river, town):
    """A jetty on the bank that lies nearest to a village: (index along the river, side, distance of the boat from the middle, number of the jetty)."""
    k0, d0 = river.near((town["x"], town["z"]))
    if d0 > 330 or k0 < 25 or k0 > len(river.mid) - 26:
        return None
    best = None
    for k in range(max(20, k0 - 45), min(len(river.mid) - 20, k0 + 46), 3):
        m, r = river.mid[k], river.right[k]
        side = 1 if np.dot(np.array((town["x"], town["z"])) - m, r) > 0 else -1
        bend = np.hypot(*(river.dir[min(k + 14, len(river.dir) - 1)] - river.dir[max(0, k - 14)]))
        out = None                                                        # from the middle to the bank
        for q in range(4, 90, 1):
            p = m + r * side * q
            if bilinear(Y, p[None])[0] > WATER + 0.05:
                out = q; break
        if out is None or out < 9:
            continue
        deep = None                                                       # from the bank back to where a barge floats
        for q in range(out, 3, -1):
            p = m + r * side * q
            if bilinear(Y, p[None])[0] < WATER - 1.7:
                deep = q; break
        if deep is None or out - deep > 9 or deep < 7:
            continue
        p = m + r * side * out
        cost = np.hypot(p[0] - town["x"], p[1] - town["z"]) + 60 * bend + 5 * (out - deep)
        if best is None or cost < best[0]:
            best = (cost, k, side, out, deep)
    if best is None:
        return None
    _, k, side, out, deep = best
    return k, side, out, deep


def boats(name, river, ship, stops, lane=0.42):
    """Up and down a stretch of river, on the right side of the stream, alongside at every jetty. stops: from landing() with the jetty's number behind."""
    L, B, draught, high, v = SHIPS[ship]
    n = len(river.mid)
    k0, k1 = stops[0][0], stops[-1][0]
    tr = Track(name, ship, "river")
    side_ = np.minimum(lane * np.maximum(0, river.room - 1), np.maximum(0, np.minimum(river.room - B / 2 - 2.5, 24)))
    # on the inside of a bend a line beside the middle is tighter than the middle itself, and folds if it lies too far in
    head = np.unwrap(np.arctan2(river.dir[:, 1], river.dir[:, 0]))
    kappa = nd.gaussian_filter1d(np.gradient(head), 2) / 2.0
    inner = nd.minimum_filter1d(np.maximum(0, 1 / np.maximum(1e-4, np.abs(kappa)) - max(10, 0.9 * L)), 11)
    lanes = {w: nd.gaussian_filter1d(np.where(kappa * w > 0, np.minimum(side_, inner), side_), 5) for w in (1, -1)}
    for way in (1, -1):
        lst = stops if way > 0 else stops[::-1]
        for a, b in zip(lst, lst[1:]):
            ks = np.arange(a[0], b[0] + way, way)
            s = np.abs(ks - a[0]) * 2.0
            whole = s[-1]
            off = lanes[way][ks] * way                                          # to the right of somebody who goes this way
            fa, fb = 1 - smoothstep((s - 6) / 50), 1 - smoothstep((whole - s - 6) / 50)
            quay = lambda c: c[1] * (c[3] - 0.0 - B / 2 + 0.2)
            off = off * (1 - fa) * (1 - fb) + quay(a) * fa * (1 - fb) + quay(b) * fb
            off = nd.gaussian_filter1d(off, 3, mode="nearest")
            p = river.mid[ks] + river.right[ks] * off[:, None]
            if not tr.p:
                h = river.dir[ks[0]] * way
                tr._add(np.array([0.0]), p[:1], np.array([bearing(h)]), np.array([False]))
            if a is lst[0]:                                                # at the end of the line: lies there, then turns round on the spot
                tr.wait(55 if L > 10 else 40, ("jetty", a[4], a[1] * way))
                h = river.dir[ks[0]] * way
                diff = (bearing(h) - tr.h[-1] + math.pi) % (2 * math.pi) - math.pi
                if abs(diff) > 1:
                    # out into the stream first, so that the stern does not sweep over the jetty
                    q = tr.p[-1]
                    m = river.mid[ks[0]] - q
                    m = m / np.linalg.norm(m) * (L / 2 + 1.5 - B / 2)
                    drift(tr, m, 14)
                    away = river.dir[ks[0]] * way
                    tr.pivot(diff, 16 if L > 10 else 9)
                    s2 = np.minimum(1, s / 34)
                    p = p + m[None] * (1 - smoothstep(s2))[:, None]
            else:
                tr.wait(38 if L > 10 else 25, ("jetty", a[4], a[1] * way))
            slow = np.interp(np.arange(int(whole) + 1), [0, whole], [v, v])
            tr.go(p, v, sails=ship in ("baris", "prahm") and True, a=0.09)
    # back at the first jetty, turned the wrong way: closes with a turn
    q, h0 = tr.p[-1], tr.h[0]
    diff = (h0 - tr.h[-1] + math.pi) % (2 * math.pi) - math.pi
    m = river.mid[stops[0][0]] - q
    m = m / np.linalg.norm(m) * (L / 2 + 1.5 - B / 2)
    drift(tr, m, 14); tr.pivot(diff, 16 if L > 10 else 9); drift(tr, tr.p[0] - tr.p[-1], 14)
    return tr


def drift(tr, by, seconds):
    """Pushed sideways, the heading stays."""
    t0, p0 = tr.t[-1], np.array(tr.p[-1])
    for k in range(1, 9):
        tr.t.append(t0 + seconds * k / 8); tr.p.append(p0 + np.array(by) * float(smoothstep(k / 8))); tr.h.append(tr.h[-1]); tr.sail.append(False)


# ------------------------------------------------------------------ fishermen before the villages by the sea

def fisher(town, ship, rng):
    j, i = cell(town["x"], town["z"])
    n = 60
    j0, i0 = max(0, j - n), max(0, i - n)
    y, sea = Y[j0:j + n, i0:i + n], SEA[j0:j + n, i0:i + n]
    room = nd.distance_transform_edt((Y[j0:j + n, i0:i + n] < WATER - 2.0) & sea) * S
    jj, ii = np.mgrid[j0:j0 + y.shape[0], i0:i0 + y.shape[1]]
    x, z = X0 + (ii + 0.5) * S, Z0 + (jj + 0.5) * S
    d = np.hypot(x - town["x"], z - town["z"])
    shore = np.where((room > 2) & (room < 9), d, 1e9)
    if shore.min() > 220:
        return None
    a, b = np.unravel_index(shore.argmin(), shore.shape)
    far = nd.gaussian_filter(room, 3)
    g = np.array((np.gradient(far, axis=1)[a, b], np.gradient(far, axis=0)[a, b]))
    if np.hypot(*g) < 1e-6:
        return None
    g /= np.hypot(*g)
    c = np.array((x[a, b], z[a, b]))
    # along the line from the land out: where the land ends, where a boat floats
    bank = head = None
    for q in np.arange(-30, 30, 0.5):
        h = bilinear(Y, (c + g * q)[None])[0]
        if h > WATER + 0.05:
            bank = q; head = None
        elif bank is not None and head is None and h < WATER - 1.6:
            head = q
    if bank is None or head is None or head - bank > 11:
        return None
    r = np.array((-g[1], g[0]))
    L, B = SHIPS[ship][:2]
    length = int(round(max(6, head - bank + 4)))
    base = c + g * bank
    tip = base + g * length
    LANDINGS.append((base, g, length, town["culture"], town["id"], "sea"))
    me = len(LANDINGS) - 1
    s = 1 if rng.random() < 0.5 else -1
    lie = tip - g * 2.6 + r * s * (1.2 + B / 2 * (0.5 if ship == "scapha" else 1))
    spots = []
    for t in range(200):
        q = tip + g * rng.uniform(34, 105) + r * rng.uniform(-60, 60)
        if room_small(q) > 9 and off_lanes(tip, q) and all(room_small(tip + (q - tip) * k) > 5 for k in np.linspace(0.15, 1, 12)) and all(np.hypot(*(q - o)) > 34 for o in spots):
            spots.append(q)
        if len(spots) == 2:
            break
    if len(spots) < 2:
        LANDINGS.pop()
        return None
    v = SHIPS[ship][4]
    tr = Track("fisher_" + town["id"], ship, "fisher")
    h = bearing(g)
    tr._add(np.array([0.0]), np.array([lie]), np.array([h]), np.array([False]))
    tr.wait(70, ("jetty", me, s))
    A = [lie, lie + g * 9, spots[0]]
    tr.go(soften(resample(np.array(A), 1.0), 5), v, a=0.2); tr.wait(95, ("net", 0, 0))
    m = (spots[0] + spots[1]) / 2 + g * 9
    d_ = np.array((math.cos(tr.h[-1]), math.sin(tr.h[-1])))
    tr_turn(tr, spots[1]); tr.go(soften(resample(np.array([spots[0], spots[1]]), 1.0), 4), v, a=0.2); tr.wait(80, ("net", 0, 0))
    home = lie + g * 11
    tr_turn(tr, home); tr.go(soften(resample(np.array([spots[1], home, lie + g * 4]), 1.0), 4), v, a=0.2)
    diff = (h - tr.h[-1] + math.pi) % (2 * math.pi) - math.pi
    tr.pivot(diff, 9)
    drift(tr, lie - tr.p[-1], 6)
    return tr


LANES = []


def off_lanes(a, b):
    """Fishermen keep out of the way of the great ships."""
    if not LANES:
        return True
    u = np.linspace(0, 1, 9)[:, None]
    return LANES[0].query(a * (1 - u) + b * u)[0].min() > 32


def tr_turn(tr, to):
    w = bearing(np.array(to) - np.array(tr.p[-1]))
    tr.pivot((w - tr.h[-1] + math.pi) % (2 * math.pi) - math.pi, 7)


ROOM2 = nd.distance_transform_edt((Y < WATER - 1.8)).astype(np.float32) * S


def room_small(p):
    j, i = cell(p[0], p[1])
    return ROOM2[min(max(j, 0), H - 1), min(max(i, 0), W - 1)]


# ------------------------------------------------------------------ everything together

def main():
    places = json.load(open(f"{MARE}/places.json", encoding="utf-8"))
    ports = {w["town"]: Port(w) for w in places["wonders"] if w["town"] in HARBOURS}
    assert len(ports) == len(HARBOURS)
    towns = {t["id"]: t for t in places["towns"]}
    P = lambda n, b: (ports[n], b)
    tracks = []                                                            # (track, how many ships on it)
    O, A, Y_, K, E_, R_ = "ostia", "alexandreia", "syrakusai", "karthago", "peiraieus", "rhodos"

    def off(town, far=130, seconds=60):
        """Lies at anchor before a town that has no harbour."""
        t = towns[town]
        j, i = cell(t["x"], t["z"])
        n = 110
        jj, ii = np.mgrid[max(0, j - n):min(H, j + n), max(0, i - n):min(W, i + n)]
        room = ROOM[jj, ii]
        d = np.hypot((ii + 0.5) * S + X0 - t["x"], (jj + 0.5) * S + Z0 - t["z"])
        k = np.where((room > 34) & (d > 150), d, 1e9).argmin()
        a, b = np.unravel_index(k, d.shape)
        assert d[a, b] < 420, ("no roadstead", town, d[a, b])
        x, z = place(jj[a, b], ii[a, b])
        return ("sea", x, z, seconds, 0.0, town)
    lines = [
        ("annona", "corbita", [P(O, -1), P(Y_, -1), P(A, -1)], 3),                                            # the grain of Egypt for Rome
        ("mare_punicum", "gaulos", [P(K, 1), off("melita"), P(Y_, 1), off("lilybaion"), P(O, 1), off("caralis"), off("hippo_regius")], 3),
        ("columnae", "gaulos", [P(K, -1), off("icosium"), off("carthagonova"), off("gades"), off("carthagonova"), off("saguntum"), off("palma"), off("tharros")], 3),
        ("aigaion", "holkas", [P(E_, -1), P(R_, -1), P(A, 1), off("knossos")], 2),
        ("ionia", "holkas", [P(E_, 1), off("pergamon"), off("ephesos"), off("knossos")], 2),
        ("pontos", "holkas", [off("tomis"), off("neapolis"), off("sinope"), off("trapezus"), off("sinope")], 3),        # stays beyond the straits: the roads from Europe to Asia have their bridges there
        ("ionion", "holkas", [P(Y_, 1), P(E_, -1), off("brundisium")], 2),
        ("massalia", "corbita", [P(O, 1), off("massalia"), off("tarraco"), off("caralis")], 2),
        ("levante", "gaulos", [P(R_, 1), off("kition"), off("pelusion"), P(A, 1)], 2),
        ("classis", "liburna", [P(O, -1), off("aleria", seconds=40), off("caralis", seconds=30), off("rhegium", seconds=40), off("pompeji", seconds=40)], 1),
        ("adria", "holkas", [off("byllis"), off("brundisium"), off("ancona"), off("salona")], 2),
    ]
    only = os.environ.get("ONLY", "")
    for name, ship, stops, n in lines:
        if only and only not in name:
            continue
        t = line(name, ship, stops)
        nat = t.t[-1]
        t.finish(36000 if nat < 33.4 * 60 else 72000)                     # an hour or half of one: so the same ships always meet at the same places
        print(f"{name:14s} {ship:8s} {nat / 60:5.1f} min -> {t.period / 1200:5.1f} min, speed x {t.speed:.2f}, {n} ships, {len(t.calls)} calls")
        tracks.append((t, n))
    # rivers: name, course, what floats there (ship, how many on every stretch), longest stretch
    import mare_nostrum as mn
    sys.path.insert(0, os.path.dirname(__file__))
    at = lambda q: (float(mn.bx(q[0])) - mn.ORIGIN[0], float(mn.bz(q[1])) - mn.ORIGIN[1])
    course = {}
    for name, w, pts in mn.RIVERS:
        course.setdefault(name, [at(q) for q in pts])
    far = lambda *n: at(n)
    course["nil"] = course["nil"] + [far(31.42, 30.5), far(31.3, 31.1)]
    course["nil_west"] = [at(q) for q in ((31.35, 28.9), (31.35, 29.6), (31.3, 30.0), (30.98, 30.4), (30.72, 30.95), (30.52, 31.5), (30.55, 32.1))]
    streams = [("nil", [("baris", 3), ("papyrus", 2)], 2400), ("nil_west", [("baris", 2), ("papyrus", 2)], 2400), ("tiber", [("prahm", 2), ("scapha", 1)], 2400), ("padus", [("prahm", 2)], 2400), ("rhodanus", [("prahm", 2), ("monoxyl", 1)], 2400), ("rhenus", [("prahm", 2), ("monoxyl", 2)], 2400),
               ("danuvius", [("prahm", 2), ("monoxyl", 2)], 2200), ("albis", [("monoxyl", 2)], 2400), ("borysthenes", [("monoxyl", 2)], 2400), ("tanais", [("monoxyl", 2)], 2400), ("iberus", [("monoxyl", 2)], 2400), ("baetis", [("scapha", 2)], 2400),
               ("liger", [("monoxyl", 2)], 2400), ("sequana", [("prahm", 1), ("monoxyl", 2)], 2400), ("garumna", [("monoxyl", 2)], 2400), ("hebrus", [("monoxyl", 2)], 2400), ("euphrates", [("baris", 2)], 2400), ("tigris", [("papyrus", 2)], 2400),
               ("tisia", [("monoxyl", 2)], 2400), ("viadrus", [("monoxyl", 2)], 2400), ("vistula", [("monoxyl", 2)], 2400), ("savus", [("monoxyl", 2)], 2400), ("tagus", [("monoxyl", 2)], 2400), ("tyras", [("monoxyl", 2)], 2400), ("hypanis", [("monoxyl", 1)], 2400),
               ("tamesis", [("monoxyl", 2)], 2400), ("axius", [("scapha", 1)], 2400)]
    for name, fleet, longest in streams:
        if only and only not in name:
            continue
        line_ = resample(np.array(course[name]), 260.0)
        good = []
        for q in line_:
            try:
                j, i = snap(q, 110)
                good.append(place(j, i))
            except AssertionError:
                pass
        if len(good) < 2:
            print(name, "no water"); continue
        rv, at_ = None, []
        for a, b in zip(good, good[1:]):                                   # the longest part that hangs together
            try:
                follow([a, b])
                if at_ and at_[-1][-1] == a:
                    at_[-1].append(b)
                else:
                    at_.append([a, b])
            except AssertionError as e:
                print("   ", e.args[0], b if False else "")
        good = max(at_, key=len, default=[])
        if len(good) < 3:
            print(name, "is no way for boats"); continue
        rv = River(name, good)
        stops = []
        for t in places["towns"]:
            l = landing(rv, t)
            if l and all(abs(l[0] - o[0]) > 130 for o in stops):
                stops.append((*l, t))
        stops.sort(key=lambda l: l[0])
        full = []
        for k, side, out, deep, t in stops:
            m, r = rv.mid[k], rv.right[k] * side
            LANDINGS.append((m + r * out, -r, int(round(out - deep + 3)), t["culture"], t["id"], "river"))
            full.append((k, side, out, deep - 0.0, len(LANDINGS) - 1))
        full = [(k, s_, out, float(out - LANDINGS[n][2]), n) for k, s_, out, deep, n in full]
        groups, cur = [], []
        for f in full:                                                    # stretches that can be done in an hour
            cur.append(f)
            if len(cur) > 1 and (f[0] - cur[0][0]) * 2 > 0.55 * longest:
                groups.append(cur); cur = [f]
        if len(cur) > 1:
            groups.append(cur)
        print(f"{name:12s} {rv.len:6.0f} blocks, narrowest {2 * rv.room[30:-30].min():.0f}, jetties: {', '.join(LANDINGS[f[4]][4] for f in full)}; stretches {[int((g[-1][0] - g[0][0]) * 2) for g in groups]}")
        for gi, g in enumerate(groups):
            part = rv.room[g[0][0]:g[-1][0]]
            kinds = [k for i in range(4) for k, n in fleet if i < n and part.min() >= SHIPS[k][1] / 2 + 2.5]
            kinds = kinds[:1 + int((g[-1][0] - g[0][0]) * 2 / 420)]            # not more than the jetties can take
            own = [(ship, boats(f"{name}_{gi}_{ship}", rv, ship, g)) for ship in dict.fromkeys(kinds)]
            if not own:
                print("   too narrow", part.min()); continue
            longest_ = max(t.t[-1] for _, t in own) * 20                       # all boats of a stretch keep the same time
            period = min(ROUND // q for q in (1, 2, 4, 8, 16) if ROUND / q >= longest_ * 0.94)
            for ship, t in own:
                nat = t.t[-1]
                t.finish(period)
                tracks.append((t, kinds.count(ship)))
                print(f"   {ship:8s} {nat / 60:5.1f} -> {t.period / 1200:5.1f} min x {t.speed:.2f}, {kinds.count(ship)} boats")
    if not only or "fisher" in only:
        from scipy.spatial import cKDTree
        if tracks:
            LANES.append(cKDTree(np.concatenate([np.stack([np.interp(np.arange(0, t.n, 0.4), np.arange(t.n), v) for v in (t.x, t.z)], 1) for t, _ in tracks])))
        rng = np.random.default_rng(44)
        for t in places["towns"]:
            if t["id"] in HARBOURS and t["id"] not in ("rhodos",):
                pass
            ship = {"gallic": "monoxyl", "germanic": "monoxyl", "thracian": "monoxyl", "scythian": "monoxyl", "egyptian": "papyrus"}.get(t["culture"], "scapha")
            f = fisher(t, ship, rng)
            if f:
                f.finish()
                tracks.append((f, 1))
        print(sum(t.kind == "fisher" for t, _ in tracks), "fishermen, e.g.", next((round(t.period / 1200, 1) for t, _ in tracks if t.kind == "fisher"), 0), "min")
    return places, ports, towns, tracks


# ------------------------------------------------------------------ nobody runs into anybody

def outline(ship, docked=False):
    """Points round the hull seen from above: x to the right, z towards the bow."""
    L, B = SHIPS[ship][:2]
    if ship == "liburna":
        B = 6.6
    out = []
    for k in np.linspace(-1, 1, max(9, int(L / 1.5))):
        w = B / 2 * max(0.12, (1 - abs(k) ** 2.6)) ** 0.8
        out += [(w, k * L / 2), (-w, k * L / 2)]
    return np.array(out)


def poses(t, phase):
    """Places and headings during the whole ROUND of a ship that is `phase` ticks ahead."""
    n = ROUND // TICKS
    k = (np.arange(n) + phase // TICKS) % t.n
    return t.x[k], t.z[k], t.head[k]


def gap(a, b, sa, sb):
    """Least distance between two hulls, taken as lines, at every moment."""
    La, Lb = SHIPS[sa][0] * 0.5 - SHIPS[sa][1] * 0.3, SHIPS[sb][0] * 0.5 - SHIPS[sb][1] * 0.3
    dx, dz = b[0] - a[0], b[1] - a[1]
    near = np.hypot(dx, dz) < La + Lb + 26
    out = np.full(len(dx), 1e3)
    if not near.any():
        return out
    dx, dz, ha, hb = dx[near], dz[near], a[2][near], b[2][near]
    best = np.full(len(dx), 1e3)
    ux, uz, vx, vz = np.cos(ha), np.sin(ha), np.cos(hb), np.sin(hb)
    for q in np.linspace(-1, 1, 7):                                         # points of one against the line of the other, both ways
        px, pz = dx + vx * q * Lb, dz + vz * q * Lb
        k = np.clip(px * ux + pz * uz, -La, La)
        best = np.minimum(best, np.hypot(px - k * ux, pz - k * uz))
        px, pz = -dx + ux * q * La, -dz + uz * q * La
        k = np.clip(px * vx + pz * vz, -Lb, Lb)
        best = np.minimum(best, np.hypot(px - k * vx, pz - k * vz))
    out[near] = best
    return out


def schedule(tracks, want=1.3):
    """Gives every ship its hour. How badly two tracks get into each other's way depends on nothing but by how much one is ahead of the other: that is worked out
    once for every pair, then the ships choose in turn, each the hour at which it is least in the way, until nobody is in anybody's way."""
    rng = np.random.default_rng(12)
    ts = [t for t, _ in tracks]
    half = [SHIPS[t.ship][1] / 2 for t in ts]
    trees = [np.stack([t.x, t.z], 1) for t in ts]
    from scipy.spatial import cKDTree
    kd = [cKDTree(q) for q in trees]
    table, near = {}, {k: [] for k in range(len(ts))}
    for i in range(len(ts)):
        for j in range(i, len(ts)):
            if i != j and (kd[i].query(trees[j], distance_upper_bound=60)[0] > 59).all():
                continue
            if i == j and tracks[i][1] < 2:
                continue
            g, l = math.gcd(ts[i].n, ts[j].n), math.lcm(ts[i].n, ts[j].n)
            k = np.arange(l)
            a_ = ts[i].x[k % ts[i].n], ts[i].z[k % ts[i].n], ts[i].head[k % ts[i].n]
            c = np.zeros(g)
            for d in range(g):
                q = (k + d) % ts[j].n
                m = gap(a_, (ts[j].x[q], ts[j].z[q], ts[j].head[q]), ts[i].ship, ts[j].ship) - half[i] - half[j]
                c[d] = np.maximum(0, want - m).sum() * ROUND / TICKS / l
            if c.any():
                table[i, j] = c
                near[i].append(j)
                if i != j:
                    near[j].append(i)

    def cost(i, j, pi, pj):
        """pi may be an array."""
        if i <= j:
            c = table[i, j]
            return c[(pj - pi) % len(c)]
        c = table[j, i]
        return c[(pi - pj) % len(c)]
    ships = [(i, k) for i, (t, n) in enumerate(tracks) for k in range(n)]
    best = None
    for attempt in range(40):
        ph = {(i, k): int(rng.integers(ts[i].n)) for i, k in ships}
        for i, k in ships:
            ph[i, k] = int((ph[i, 0] + k * ts[i].n / tracks[i][1])) % ts[i].n
        for sweep in range(90):
            total = 0.0
            for q in rng.permutation(len(ships)):
                i, k = ships[q]
                all_ = np.arange(ts[i].n)
                c = np.zeros(ts[i].n)
                for j in near[i]:
                    for m in range(tracks[j][1]):
                        if (j, m) != (i, k):
                            c += cost(i, j, all_, ph[j, m])
                now = c[ph[i, k]]
                total += now
                n = tracks[i][1]
                if n > 1:                                                  # evenly spread over the round, if that can be
                    for m in range(n):
                        if m != k:
                            d = np.abs((all_ - ph[i, m] + ts[i].n / 2) % ts[i].n - ts[i].n / 2) / (ts[i].n / n)
                            c = c + 3.0 * np.maximum(0, 0.75 - d)
                if now > 0 or sweep < 3:
                    ph[i, k] = int((c + rng.random(ts[i].n) * (12.0 if sweep < 25 else 4.0 if sweep < 50 else 0.5)).argmin())
            if total == 0:
                break
        if best is None or total < best[0]:
            best = (total, dict(ph))
        if total == 0:
            break
    total, ph = best
    for i, (t, n) in enumerate(tracks):
        t.phases = [ph[i, k] * TICKS for k in range(n)]
    left = sorted(((float(cost(i, j, ph[i, k], ph[j, m])), ts[i].name, ts[j].name) for a_, (i, k) in enumerate(ships) for (j, m) in ships[a_ + 1:] if j in near[i]), reverse=True)
    print(f"{len(table)} pairs of tracks meet; attempt {attempt + 1}, left over {total / 2:.1f}", [(round(c), a_, b_) for c, a_, b_ in left[:6] if c > 0])
    assert total < 1, "ships collide"                                      # all in all less than a block below the distance that is wanted


def blueprints():
    """For every harbour: where a hull is stopped, where a yard is, middle of its footprint."""
    sys.path.insert(0, os.path.join(ROOT, "tools/roma"))
    import capital_graecia
    import capital_punica
    import harbours
    greek = capital_graecia.harbour()[0]
    models = {"ostia": (harbours.portus()[0], 0), "alexandreia": (harbours.alexandria()[0], 0), "syrakusai": (harbours.syracuse()[0], 21), "peiraieus": (greek, 21), "rhodos": (greek, 21), "karthago": (capital_punica.cothon()[0], 0)}
    out = {}
    for id_, (m, dz) in models.items():
        full = np.zeros((m.sx, m.sy, m.sz), bool)
        for (x, y, z), st in m.blocks.items():
            if "water" not in st.split("[")[0] and "light[" not in st:
                full[x, y, z] = True
        hull, yard = full[:, 2:8].any(1), full[:, 13:19].any(1)                # the water stands four high above the bed
        cut = np.abs(np.arange(m.sx) - m.sx // 2) <= 8
        south = {"ostia": 114, "alexandreia": 114, "karthago": 159}.get(id_, 73)
        hull[cut, south:] = False                                          # the channel is dug through the outer quay
        yard[cut, south:] = False
        out[id_] = hull, yard, dz
    return out


YARD = {"corbita": 6.9, "holkas": 6.0, "gaulos": 6.5, "liburna": 5.3}


def strikes(port, plan, ship, x, z, h):
    """What the ship at this place runs into, or None."""
    hull, yard, dz = plan
    f, w = port.f, YARD[ship]
    c, s_ = math.cos(h), math.sin(h)
    for pts, mask, what in ((outline(ship), hull, "hull"), (np.array([(q, 0.9) for q in np.linspace(-w, w, 9)]), yard, "yard")):
        wx, wz = x + pts[:, 1] * c - pts[:, 0] * s_, z + pts[:, 1] * s_ + pts[:, 0] * c
        ux, uz = wx - port.x, wz - port.z
        lx, lz = ux * f[1] - uz * f[0], ux * f[0] + uz * f[1]
        i, k = np.floor(lx + 0.5).astype(int) + hull.shape[0] // 2, np.floor(lz + 0.5 - dz).astype(int) + hull.shape[1] // 2
        ok = (i >= 0) & (k >= 0) & (i < hull.shape[0]) & (k < hull.shape[1])
        hit = mask[i[ok], k[ok]]
        if hit.any():
            q = int(np.nonzero(hit)[0][0])
            return what, int(i[ok][q]), int(k[ok][q]), round(float((x - port.x) * f[1] - (z - port.z) * f[0]), 1), round(float((x - port.x) * f[0] + (z - port.z) * f[1]), 1)
    return None


def harbours_clear(ports, tracks):
    """Lays every hull at every moment over the blueprint of the harbour: only water under it, nothing standing where the yard passes."""
    plans = blueprints()
    for id_, port in ports.items():
        count = 0
        for t, _ in tracks:
            if t.kind != "sea":
                continue
            for k in range(t.n):
                if abs(t.x[k] - port.x) > 100 or abs(t.z[k] - port.z) > 100:
                    continue
                count += 1
                hit = strikes(port, plans[id_], t.ship, t.x[k], t.z[k], t.head[k])
                assert hit is None, (id_, t.name, *hit)
        print(f"{id_:12s} {count} places of ships in the harbour, all clear")


# ships that lie in a harbour all the time: harbour, ship, column and row in its blueprint, the way the bow points there (degrees, 0 = to the sea, 90 = to the right)
MOORED = [("ostia", "liburna", 31, 39, -30), ("ostia", "corbita", 88, 73, 150), ("ostia", "scapha", 80, 24, 90), ("alexandreia", "baris", 19, 40, 0), ("alexandreia", "holkas", 97, 40, 180), ("alexandreia", "papyrus", 40, 21, 90), ("alexandreia", "papyrus", 84, 21, 80),
          ("syrakusai", "scapha", 30, 64, 90), ("peiraieus", "scapha", 28, 64, 90), ("peiraieus", "scapha", 66, 64, 270), ("rhodos", "scapha", 28, 64, 90), ("karthago", "scapha", 84, 126, 0)]


def moored(ports):
    plans, out = blueprints(), []
    for id_, ship, i, k, deg in MOORED:
        port = ports[id_]
        hull, _, dz = plans[id_]
        a = math.radians(deg)
        d = np.array((math.sin(a) * port.f[1] + math.cos(a) * port.f[0], -math.sin(a) * port.f[0] + math.cos(a) * port.f[1]))
        YARD.setdefault(ship, 1.5)
        for r in range(0, 9):                                              # as near to that place as there is room
            ring = [(0, 0)] if r == 0 else [(round(r * math.cos(q / (3 * r) * math.pi)), round(r * math.sin(q / (3 * r) * math.pi))) for q in range(6 * r)]
            spot = next((port.at(i + a_ - hull.shape[0] // 2, k + b_ - hull.shape[1] // 2 + dz) for a_, b_ in ring
                         if strikes(port, plans[id_], ship, *port.at(i + a_ - hull.shape[0] // 2, k + b_ - hull.shape[1] // 2 + dz), bearing(d)) is None), None)
            if spot is not None:
                break
        assert spot is not None, (id_, ship)
        p = spot
        out.append((id_, ship, float(p[0]), float(p[1]), bearing(d)))
    return out


def store(tracks, ports, still):
    """seaways.json: who sails where and when; seaways.bin (gzip): x, z (32 bit), heading (1/65536 of a turn), 1 = sails set, one track after the other."""
    raw, at, js = [], 0, []
    for t, _ in tracks:
        a = np.zeros(t.n, dtype=[("x", ">f4"), ("z", ">f4"), ("h", ">u2"), ("s", "u1")])
        a["x"], a["z"], a["h"], a["s"] = t.x, t.z, np.round(t.head / (2 * math.pi) * 65536).astype(np.int64) & 0xFFFF, t.sails
        raw.append(a.tobytes())
        js.append({"name": t.name, "ship": t.ship, "kind": t.kind, "at": at, "n": t.n, "ships": t.phases,
                   "calls": [[round(c[0] * 20), round(c[1] * 20), c[2], c[3], int(c[4])] for c in t.calls if c[2] != "net"]})
        at += t.n
    with open(f"{MARE}/seaways.bin", "wb") as f:
        f.write(gzip.compress(b"".join(raw), mtime=0))
    d = {"ticks": TICKS, "round": ROUND, "tracks": js,
         "harbours": [{"id": p.id, "x": int(p.x - 0.5), "z": int(p.z - 0.5), "fx": int(p.f[0]), "fz": int(p.f[1]), "bell": [int(math.floor(v)) for v in p.at(*BELL.get(p.id, (0, 0)))]} for p in ports.values()],
         "moored": [[i, s, round(x, 2), round(z, 2), round(math.degrees(h), 1)] for i, s, x, z, h in still],
         "jetties": [[round(float(b[0]), 2), round(float(b[1]), 2), round(float(g[0]), 3), round(float(g[1]), 3), n, c, i, k] for b, g, n, c, i, k in LANDINGS]}
    with open(f"{MARE}/seaways.json", "w") as f:
        f.write("{" + ",\n".join(json.dumps(k) + ": " + ("[\n  " + ",\n  ".join(json.dumps(e, separators=(",", ":")) for e in v) + "]" if isinstance(v, list) else json.dumps(v)) for k, v in d.items()) + "}\n")
    print(len(js), "tracks,", sum(len(t["ships"]) for t in js), "ships,", at, "places,", os.path.getsize(f"{MARE}/seaways.bin") // 1024, "kB,", len(LANDINGS), "jetties")


# the bell on the pier, from the middle of the wonder: across, towards the sea
BELL = {"ostia": (0, -35), "alexandreia": (0, -35), "syrakusai": (0, -5), "peiraieus": (0, -5), "rhodos": (0, -5), "karthago": (12, 43)}


if __name__ == "__main__":
    places, ports, towns, tracks = main()
    harbours_clear(ports, tracks)
    still = moored(ports)
    schedule(tracks)
    if not os.environ.get("ONLY"):
        store(tracks, ports, still)
    if len(sys.argv) > 1:
        from PIL import Image, ImageDraw
        im = Image.open("/tmp/mare.png").convert("RGB").resize((1536, 1120))
        d = ImageDraw.Draw(im)
        for t, n in tracks:
            c = {"corbita": "red", "gaulos": (190, 60, 190), "holkas": "white", "liburna": "orange", "prahm": "orange", "baris": "orange"}.get(t.ship, "yellow")
            d.line([((x - X0) / 8, (z - Z0) / 8) for x, z in zip(t.x, t.z)], fill=c, width=2)
        im.save(sys.argv[1])
