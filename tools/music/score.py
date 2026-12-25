"""How the tunes are written down.

    5:2 6:1g 1':3 | ...      step of the scale, octave marks ' and , sharp # or flat b, length in units of the bar (stays until the next one), ornaments
    -:2                      silence
    m mordent  g grace from above  u grace from below  t trill  s slide in  f falls off  ! louder  ? softer

Every bar is checked: a tune whose bars do not add up is refused.
"""
import re
import numpy as np
from band import Note, Desk, strings, pipe, choir, drums

MODES = {"dorian": (0, 2, 3, 5, 7, 9, 10), "aeolian": (0, 2, 3, 5, 7, 8, 10), "mixolydian": (0, 2, 4, 5, 7, 9, 10), "phrygian": (0, 1, 3, 5, 7, 8, 10), "hijaz": (0, 1, 4, 5, 7, 8, 10),
         "harmonic": (0, 2, 3, 5, 7, 8, 11), "dorian4": (0, 2, 3, 6, 7, 9, 10), "lydian": (0, 2, 4, 6, 7, 9, 11)}
TOKEN = re.compile(r"^(\d|-)([#b]?)([',]*)(?::(\d+(?:\.\d+)?))?([mgutsf!?]*)$")


class Piece:
    """bar: units in a bar; bpm: units a minute; tempo: (bar, factor) points between which the tempo moves."""

    def __init__(self, name, tonic, mode, bar, bpm, bars, space, seed, tempo=(), tail=4.5):
        self.name, self.tonic, self.mode, self.bar, self.bars = name, tonic, MODES[mode], bar, bars
        g = np.arange(0, (bars + 4) * bar * 8 + 1) / 8; pts = [(0, 1.0)] + list(tempo); f = np.interp(g / bar, [p[0] for p in pts], [p[1] for p in pts])
        self.grid = g; self.time = np.concatenate(([0], np.cumsum(60 / bpm / f[:-1] / 8))) + 0.35
        self.seconds = float(np.interp(bars * bar, self.grid, self.time)) + tail
        self.desk = Desk(self.seconds, space, seed); self.n = self.desk.n; self.r = np.random.default_rng(seed + 1); self.log = []

    def at(self, u): return float(np.interp(u, self.grid, self.time))

    def midi(self, step, alter=0): return self.tonic + 12 * (step // 7) + self.mode[step % 7] + alter

    def parse(self, text):
        """(start in units, length, step or None, alteration, ornaments)"""
        out, at, d = [], 0.0, 1.0
        for b, bar in enumerate(text.split("|")):
            s = at
            for w in bar.split():
                m = TOKEN.match(w)
                if not m: raise ValueError(f"{self.name}: what is '{w}'?")
                if m[4]: d = float(m[4])
                out.append((at, d, None if m[1] == "-" else int(m[1]) - 1 + 7 * (m[3].count("'") - m[3].count(",")), {"#": 1, "b": -1, "": 0}[m[2]], m[5])); at += d
            if abs(at - s - self.bar) > 1e-6: raise ValueError(f"{self.name}: bar {b + 1} of '{text[:40]}…' has {at - s} units instead of {self.bar}: {bar}")
        return out

    def tune(self, text, bar, oct=0, vel=0.8, shift=0, legato=0.96, human=0.008, plain=False, arch=True, chrom=None):
        """Notes of a tune from this bar on; shift: so many steps of the scale higher (a second voice)."""
        w = self.parse(text); total = w[-1][0] + w[-1][1]; notes = []
        for at, d, step, alt, orn in w:
            if step is None: continue
            u = bar * self.bar + at; a, e = self.at(u), self.at(u + d * legato); step += shift; m = self.midi(step, alt if not shift else 0) + 12 * oct
            v = vel * (1.08 if at % self.bar == 0 else 1.0 if (at % self.bar) * 2 == self.bar else 0.92) * (0.9 + 0.16 * np.sin(np.pi * min(1, at / total * 1.05)) if arch else 1) * (1.25 if "!" in orn else 0.7 if "?" in orn else 1)
            notes.append(Note(a + self.r.normal(0, human), e - a, m, float(np.clip(v, 0.08, 1)), "" if plain else orn.replace("!", "").replace("?", ""), self.midi(step + 1) - self.midi(step), self.midi(step) - self.midi(step - 1)))
        self.log += [(self.name, q.t, q.d, q.m, "tune") for q in notes]
        return notes

    def figure(self, pattern, roots, bar, oct=0, vel=0.6, human=0.007, legato=0.95):
        """An accompaniment: the pattern counts steps above the root of each bar (0 root, 2 third, 4 fifth, 7 octave), '.' is silence."""
        notes = []; roots = roots.split(); pats = pattern if isinstance(pattern, (list, tuple)) else [pattern]
        for b, root in enumerate(roots):
            if root == "-": continue
            m = TOKEN.match(root); base = int(m[1]) - 1 + 7 * (m[3].count("'") - m[3].count(",")); at, d = 0.0, 1.0
            for w in pats[b % len(pats)].split():
                w, _, l = w.partition(":")
                if l: d = float(l)
                if w != ".":
                    for k, s in enumerate(w.split("+")):
                        a, e = self.at((bar + b) * self.bar + at), self.at((bar + b) * self.bar + at + d * legato); step = base + int(s)
                        notes.append(Note(a + self.r.normal(0, human) + k * 0.012, e - a, self.midi(step) + 12 * oct, float(np.clip(vel * (1.12 if at == 0 else 0.9) * self.r.uniform(0.9, 1.08), 0.08, 1))))
                at += d
            if abs(at - self.bar) > 1e-6: raise ValueError(f"{self.name}: figure '{pats[b % len(pats)]}' has {at} units instead of {self.bar}")
        self.log += [(self.name, q.t, q.d, q.m, "figure") for q in notes]
        return notes

    def beat(self, pattern, bar, times=1, vel=0.8, human=0.006, every=None):
        """A drum line, one sign for each unit or an even part of it; small letters are softer where a drum has no small sign of its own."""
        hits = []; pattern = pattern.replace(" ", "").split("|"); k = 0
        for b in range(times * len(pattern)):
            p = pattern[b % len(pattern)]; step = self.bar / len(p)
            for i, c in enumerate(p):
                if c == ".": continue
                soft = c in "dtkoz"; c2 = c.upper() if soft else c
                hits.append((max(0, self.at((bar + b) * self.bar + i * step) + self.r.normal(0, human)), c2, float(np.clip(vel * (0.55 if soft else 1) * self.r.uniform(0.86, 1.06), 0.05, 1))))
        return hits

    # shortcuts to the desk
    def pluck(self, name, notes, level, pan=0.0, send=0.3, **kw): self.desk.add(name, strings(notes, self.n, r=self.r, **kw), level, pan, send)
    def blow(self, name, notes, level, pan=0.0, send=0.35, **kw): self.desk.add(name, pipe(notes, self.n, name.split("/")[0], r=self.r, **kw), level, pan, send)
    def sing(self, name, notes, level, send=0.5, **kw): self.desk.add(name, choir(notes, self.n, r=self.r, **kw), level, 0, send)
    def strike(self, name, hits, level, pan=0.0, send=0.3): self.desk.add(name, drums(hits, self.n, r=self.r), level, pan, send)
    def drone(self, steps, bar, bars, oct=0, vel=0.7, breath=4):
        """Held tones, taken up again every few bars."""
        out = []
        for s in steps.split():
            m = TOKEN.match(s); st = int(m[1]) - 1 + 7 * (m[3].count("'") - m[3].count(","))
            for b in range(0, bars, breath):
                a, e = self.at((bar + b) * self.bar), self.at((bar + min(b + breath, bars)) * self.bar); out.append(Note(a, e - a - 0.05, self.midi(st) + 12 * oct, vel))
        self.log += [(self.name, q.t, q.d, q.m, "drone") for q in out]
        return out


def clashes(log, least=0.28):
    """Moments in which two parts rub a half tone against each other for longer than a passing note. (t, note, note, seconds)"""
    out = []; log = sorted(log, key=lambda q: q[1])
    for i, a in enumerate(log):
        for b in log[i + 1:]:
            if b[1] >= a[1] + a[2]: break
            o = min(a[1] + a[2], b[1] + b[2]) - b[1]; k = abs(a[3] - b[3]) % 12
            if o >= least and k in (1, 11) and abs(a[3] - b[3]) < 26: out.append((round(b[1], 1), a[3], b[3], round(o, 2), a[4] + "/" + b[4]))
    return out
