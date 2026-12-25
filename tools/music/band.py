"""The instruments, the room and the mixing desk of the music. Everything is computed, nothing is recorded or sampled.

Strings are loops that lose their high partials (Karplus and Strong), pipes, horns, voices and fiddles are built from their harmonics and the resonances of
wood, bronze or a mouth, drums and jingles from the modes of a skin or a piece of metal. See docs/systeme/musik.md.
"""
import ctypes, os, subprocess, tempfile
from dataclasses import dataclass, replace
import numpy as np
from scipy.signal import butter, sosfilt, lfilter, fftconvolve

RATE = 44100
HERE = os.path.dirname(os.path.abspath(__file__))
_so = os.path.join(tempfile.gettempdir(), "rr_voices.so")
if not os.path.exists(_so) or os.path.getmtime(_so) < os.path.getmtime(os.path.join(HERE, "voices.c")):
    subprocess.run(["gcc", "-O3", "-march=native", "-ffast-math", "-shared", "-fPIC", os.path.join(HERE, "voices.c"), "-o", _so, "-lm"], check=True)
_c = ctypes.CDLL(_so)
_f, _p, _i = ctypes.c_float, ctypes.POINTER(ctypes.c_float), ctypes.c_int
_c.pluck.argtypes = [_p, _i] + [_f] * 9 + [ctypes.c_uint32]
_c.tone.argtypes = [_p, _i, _f, _p, _p, _p, _p, _i, _f, _p, _i, _p, _f, _f, _f]


def ptr(a):
    return a.ctypes.data_as(_p)


@dataclass
class Note:
    t: float                    # seconds
    d: float
    m: float                    # midi
    v: float = 0.8
    o: str = ""                 # ornaments: m mordent, g grace from above, u grace from below, t trill, s slide in, f falls off
    up: float = 2               # the next step of the scale, for the ornaments
    down: float = 2


def hz(m):
    return 440 * 2 ** ((np.asarray(m, float) - 69) / 12)


# ---------------------------------------------------------------------------------------------------------------------- strings

#            pluck  damp  pos   t60  noise  resonances of the body: Hz, width, gain
STRINGS = {
    "kithara": (0.42, 0.42, 0.21, 3.4, 0.30, [(118, 14, 1.0), (215, 26, 0.9), (330, 40, 0.6), (520, 70, 0.45), (890, 120, 0.3), (1500, 260, 0.2)]),
    "lyra":    (0.55, 0.38, 0.17, 2.2, 0.35, [(196, 24, 0.9), (342, 40, 0.9), (610, 80, 0.6), (1040, 150, 0.45), (1900, 300, 0.25)]),
    "kinnor":  (0.62, 0.30, 0.14, 2.5, 0.35, [(170, 20, 0.8), (290, 34, 0.9), (560, 70, 0.6), (1220, 170, 0.45), (2300, 380, 0.25)]),
    "harp":    (0.34, 0.45, 0.27, 4.6, 0.22, [(84, 10, 1.0), (140, 16, 0.9), (236, 30, 0.7), (410, 60, 0.4), (760, 120, 0.25)]),
    "bronze":  (0.60, 0.10, 0.12, 6.0, 0.25, [(180, 18, 0.6), (320, 34, 0.7), (640, 70, 0.6), (1400, 160, 0.5), (2900, 420, 0.35)]),
    "gutlyre": (0.40, 0.52, 0.19, 2.6, 0.35, [(150, 18, 1.0), (262, 30, 0.9), (455, 60, 0.6), (830, 120, 0.35)]),
    "lute":    (0.72, 0.42, 0.10, 1.5, 0.45, [(130, 16, 0.9), (240, 26, 1.0), (420, 50, 0.8), (980, 140, 0.55), (2100, 320, 0.3)]),
    "bass":    (0.28, 0.50, 0.30, 3.2, 0.20, [(70, 10, 1.0), (112, 14, 0.9), (190, 26, 0.6), (330, 50, 0.3)]),
}


def body(modes, seconds=0.25):
    t = np.arange(int(seconds * RATE)) / RATE
    ir = sum(1.3 * g * 2 * np.pi * (1.6 * w) / RATE * np.sin(2 * np.pi * f * t) * np.exp(-np.pi * 1.6 * w * t) for f, w, g in modes)       # each lifts its place by 1.3 g at most
    ir[0] += 1
    return ir


def strings(notes, n, kind="kithara", ring=0.6, r=None, soft=0.0, strum=0.0):
    """ring: seconds a string goes on sounding after its written end."""
    r = r or np.random.default_rng(1)
    hard, damp, pos, t60, noise, modes = STRINGS[kind]
    out, cache = np.zeros(n, np.float32), {}
    for q in expand(notes, r, plucked=True):
        level = int(np.clip(q.v * 6, 1, 6)); var = int(r.integers(0, 3)); bend = -0.9 if "s" in q.o else 0
        hold = q.d + ring; key = (round(q.m, 2), level, var, bend)
        T = t60 * 2 ** (-(q.m - 57) / 24)
        if key not in cache:
            a = np.zeros(int(min(T * 1.15 + 0.2, 5) * RATE), np.float32); f = float(hz(q.m))
            h = hard * (0.55 + 0.45 * level / 6) * (1 - soft)
            for k, (cents, g) in enumerate(((-1.1, 0.6), (1.3, 0.5))):                      # two directions in which the string swings
                b = np.zeros(len(a), np.float32)
                _c.pluck(ptr(b), len(b), RATE, f * 2 ** (cents / 1200), T * (1 if k else 0.7), h, damp, pos + 0.015 * var, bend, 0.05, noise, int(q.m * 10) * 31 + level * 7 + var * 3 + k + 1)
                a += b * g
            cache[key] = a / (np.max(np.abs(a)) + 1e-9)
        a = cache[key]; k = min(len(a), int(hold * RATE)); s = int(max(0, q.t) * RATE)
        k = min(k, n - s)
        if k <= 0: continue
        w = a[:k].copy() * q.v; e = min(k, int(0.09 * RATE))
        if k < len(a): w[-e:] *= np.linspace(1, 0, e) ** 1.5
        out[s:s + k] += w
    return fftconvolve(out, body(modes))[:n].astype(np.float32)


# ---------------------------------------------------------------------------------------------------------------------- pipes, horns, voices, fiddles

def spectrum(kind, H=40):
    h = np.arange(1, H + 1, dtype=float)
    return {
        "flute": np.array([1, 0.34, 0.16, 0.05, 0.03, 0.012] + [0.004] * (H - 6)),
        "ney": np.array([0.8, 0.5, 0.36, 0.13, 0.08, 0.05, 0.03] + [0.008] * (H - 7)),
        "pan": np.array([1, 0.06, 0.22, 0.02, 0.05] + [0.003] * (H - 5)),
        "reed": 1 / h ** 0.75,
        "double": np.where(h % 2 == 1, 1.0, 0.45) / h ** 0.7,
        "brass": 1 / h ** 0.55,
        "voice": 1 / h ** 1.05,
        "bow": 1 / h ** 0.95,
        "organ": np.array([1, 0.55, 0.38, 0.3, 0.12, 0.14, 0.05, 0.1] + [0.02] * (H - 8)),
        "drone": 1 / h ** 0.8,
    }[kind].astype(np.float32)


def resonance(peaks, floor=0.12, top=16000):
    f = np.arange(0, top, 25.0)
    g = np.full(len(f), floor) * np.exp(-f / 5000)
    for c, w, a in peaks: g = g + a / (1 + ((f - c) / w) ** 2)
    return g.astype(np.float32)


VOWEL = {"o": [(430, 90, 1.0), (800, 110, 0.6), (2500, 220, 0.12)], "a": [(690, 110, 1.0), (1120, 130, 0.65), (2600, 230, 0.2)], "u": [(320, 80, 1.0), (700, 100, 0.4), (2300, 220, 0.06)],
         "m": [(250, 80, 1.0), (1000, 200, 0.08)], "e": [(480, 90, 1.0), (1720, 160, 0.35), (2500, 220, 0.22)]}

#           spectrum  resonances                                                                          attack release dip  vib  rate  glide  bright(min,max) tilt breath (lo,hi) chiff
PIPES = {
    "flute":   ("flute", [(900, 1500, 1.0)],                                                              0.045, 0.06, 0.45, 16, 5.1, 0.014, (0.55, 1.0), 0.6, 0.10, (900, 5200), 0.7),
    "ney":     ("ney", [(700, 700, 1.0), (1900, 700, 0.5)],                                               0.060, 0.09, 0.30, 22, 4.7, 0.028, (0.45, 1.0), 0.45, 0.24, (700, 6500), 0.9),
    "pan":     ("pan", [(900, 1500, 1.0)],                                                                0.030, 0.10, 0.80, 7, 4.9, 0.006, (0.6, 1.0), 0.5, 0.20, (600, 4200), 1.6),
    "bone":    ("flute", [(1300, 1000, 1.0)],                                                             0.035, 0.05, 0.50, 10, 5.4, 0.012, (0.5, 1.0), 0.5, 0.17, (1200, 7000), 1.1),
    "tibia":   ("double", [(620, 260, 1.0), (1500, 420, 0.55), (2900, 600, 0.22)],                        0.030, 0.04, 0.40, 12, 5.3, 0.012, (0.45, 0.85), 0.16, 0.02, (1500, 6000), 0.3),
    "aulos":   ("reed", [(780, 260, 1.0), (1650, 420, 0.7), (3100, 650, 0.35)],                           0.025, 0.04, 0.45, 14, 5.6, 0.010, (0.5, 0.95), 0.13, 0.02, (1500, 6000), 0.3),
    "gaida":   ("reed", [(950, 330, 1.0), (1900, 460, 0.8), (3300, 700, 0.4)],                            0.012, 0.03, 0.05, 9, 5.8, 0.006, (0.75, 0.95), 0.12, 0.01, (1500, 6000), 0.1),
    "diple":   ("double", [(700, 240, 1.0), (1420, 330, 0.8), (2700, 560, 0.3)],                          0.020, 0.04, 0.35, 8, 5.7, 0.008, (0.5, 0.9), 0.14, 0.02, (1500, 6000), 0.3),
    "cornu":   ("brass", [(480, 260, 1.0), (980, 360, 0.55), (1800, 500, 0.18)],                          0.070, 0.12, 0.35, 5, 4.6, 0.030, (0.15, 0.80), 0.42, 0.015, (400, 2500), 0.2),
    "tuba":    ("brass", [(720, 340, 1.0), (1450, 480, 0.75), (2500, 700, 0.35)],                         0.035, 0.07, 0.55, 4, 5.0, 0.016, (0.25, 0.92), 0.34, 0.015, (600, 4000), 0.4),
    "lur":     ("brass", [(330, 200, 1.0), (760, 300, 0.6), (1400, 420, 0.2)],                            0.110, 0.20, 0.25, 4, 4.2, 0.045, (0.10, 0.72), 0.50, 0.02, (300, 1800), 0.2),
    "carnyx":  ("brass", [(560, 260, 0.9), (1240, 330, 1.0), (2300, 520, 0.6)],                           0.050, 0.12, 0.40, 9, 5.2, 0.035, (0.35, 1.0), 0.28, 0.03, (500, 4500), 0.6),
    "shell":   ("brass", [(300, 160, 1.0), (620, 260, 0.35)],                                             0.140, 0.25, 0.20, 5, 4.0, 0.060, (0.05, 0.5), 0.7, 0.04, (300, 1800), 0.4),
    "fiddle":  ("bow", [(290, 90, 0.8), (480, 130, 1.0), (900, 260, 0.6), (1700, 420, 0.4), (2900, 600, 0.2)], 0.070, 0.09, 0.40, 20, 5.0, 0.034, (0.45, 0.9), 0.12, 0.035, (1200, 6000), 0.6),
    "organ":   ("organ", [(700, 2500, 1.0)],                                                              0.022, 0.07, 0.75, 0, 5.0, 0.002, (1.0, 1.0), 0.0, 0.035, (900, 5000), 1.6),
}


def expand(notes, r, plucked=False):
    """Writes the ornaments out."""
    out = []
    for q in notes:
        k = float(np.clip(q.d * 0.22, 0.045, 0.085)); done = False
        for c in q.o:
            if c in "gu" and q.d > 0.16:
                b = q.up if c == "g" else -q.down
                out += [replace(q, d=k, m=q.m + b, v=q.v * 0.75, o=""), replace(q, t=q.t + k, d=q.d - k, o=q.o.replace(c, "") if not plucked else "")]; done = True; break
            if c == "m" and q.d > 0.2:
                out += [replace(q, d=k, o=""), replace(q, t=q.t + k, d=k, m=q.m + q.up, v=q.v * 0.7, o=""), replace(q, t=q.t + 2 * k, d=q.d - 2 * k, v=q.v * 0.9, o="")]; done = True; break
            if c == "t" and q.d > 0.3:
                t, i = 0.0, 0; end = q.d * 0.68
                while t < end:
                    s = 0.088 - 0.018 * min(1, t / 0.6); out.append(replace(q, t=q.t + t, d=s, m=q.m + (q.up if i % 2 else 0), v=q.v * (0.72 if i else 1), o="")); t += s; i += 1
                out.append(replace(q, t=q.t + t, d=q.d - t, v=q.v * 0.85, o="")); done = True; break
        if not done: out.append(q)
    return out


def phrases(notes, gap=0.12):
    groups = []
    for q in sorted(notes, key=lambda q: q.t):
        if groups and q.t - (groups[-1][-1].t + groups[-1][-1].d) < gap: groups[-1].append(q)
        else: groups.append([q])
    return groups


def smooth(x, seconds, start):
    a = np.exp(-1 / (seconds * RATE))
    return lfilter([1 - a], [1, -a], x, zi=[start * a])[0]


def drift(n, r, cents, every=0.35):
    k = int(n / RATE / every) + 4
    return np.interp(np.arange(n) / RATE / every, np.arange(k), r.normal(0, cents / 1200, k))


def contour(group, r, attack, release, dip, vib, rate, glide, delay=0.28, swell=0.22):
    """Pitch, loudness and tongue strokes of one breath."""
    t0 = group[0].t - 0.02; tail = release * 7 + 0.03; n = int((group[-1].t + group[-1].d - t0 + tail) * RATE)
    lf = np.full(n, np.log2(hz(group[0].m)), float); amp = np.zeros(n); tongue = np.zeros(n); t = np.arange(n) / RATE
    vibrato = np.zeros(n); ph = np.cumsum(rate * (1 + drift(n, r, 90))) / RATE
    for i, q in enumerate(expand(group, r)):
        a = int((q.t - t0) * RATE); e = min(n, int((q.t + q.d - t0) * RATE))
        if e <= a: continue
        x = t[a:e] - t[a]; lf[a:] = np.log2(hz(q.m))
        if "s" in q.o: lf[a:e] -= 1.6 / 12 * np.exp(-x / 0.075)
        if "f" in q.o: lf[a:e] -= 2.2 / 12 * np.clip((x - q.d * 0.75) / (q.d * 0.25 + 1e-6), 0, 1) ** 2
        u = x / max(q.d, 1e-3)
        amp[a:e] = q.v * (1 - swell * 0.5 + swell * np.sin(np.pi * np.clip(u * 0.9 + 0.08, 0, 1)) - 0.10 * u)
        if q.d > 0.4: vibrato[a:e] = vib / 1200 * np.clip((x - delay) / 0.45, 0, 1) * np.clip((q.d - x) / 0.12, 0.3, 1)
        k = min(n - a, int(0.09 * RATE)); tongue[a:a + k] = np.maximum(tongue[a:a + k], np.exp(-t[:k] / 0.018) * q.v)
    lf = smooth(lf, glide, lf[0]) + vibrato * np.sin(2 * np.pi * ph) + drift(n, r, 2.2)
    end = int((group[-1].t + group[-1].d - t0) * RATE); env = np.ones(n); env[end:] = np.exp(-(t[end:] - t[end]) / release); amp[end:] = amp[end - 1]
    amp = smooth(amp, attack * 0.45, 0) * env * (1 - dip * np.clip(tongue / (np.max(tongue) + 1e-9), 0, 1) * (t > group[0].t - t0 + 0.05))
    amp *= 1 + 0.6 * vib / 100 * np.sin(2 * np.pi * ph + 0.6) * (vibrato > 0)
    amp[-200:] *= np.linspace(1, 0, 200)
    return int(t0 * RATE), n, (2 ** lf).astype(np.float32), amp.astype(np.float32), tongue


def band(x, lo, hi):
    return sosfilt(butter(2, (lo, hi), "band", fs=RATE, output="sos"), x)


def place(out, a, x):
    s = max(0, -a); e = min(len(x), len(out) - a)
    if e > s: out[a + s:a + e] += x[s:e]


def pipe(notes, n, kind, r=None, poly=False, growl=0.0, bright=0.0, vib=None):
    r = r or np.random.default_rng(2)
    sp, peaks, att, rel, dip, vb, rate, glide, (b0, b1), tilt, breath, (lo, hi), chiff = PIPES[kind]
    spec = spectrum(sp); res = resonance(peaks); out = np.zeros(n, np.float32)
    for g in ([[q] for q in notes] if poly else phrases(notes)):
        a, m, f, amp, tongue = contour(g, r, att, rel, dip, vb if vib is None else vib, rate, glide)
        br = np.clip(b0 + (b1 - b0) * amp ** 0.9 + bright, 0, 1).astype(np.float32); x = np.zeros(m, np.float32)
        if growl: amp = (amp * (1 - growl * (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(27 * (1 + drift(m, r, 60))) / RATE)))).astype(np.float32)
        _c.tone(ptr(x), m, RATE, ptr(f), ptr(amp), ptr(br), ptr(spec), len(spec), tilt, ptr(res), len(res), None, 0, 1, 0)
        x *= 0.25 / (np.sqrt(np.sum((spec * np.interp(np.arange(1, len(spec) + 1) * float(np.median(f)), np.arange(len(res)) * 25, res)) ** 2) / 2) + 1e-9)
        if breath:                                                                          # wind: some of it hisses, most of it sounds in the pipe
            x += band(r.normal(0, 1, m), lo, hi).astype(np.float32) * (amp * breath * 0.16 + tongue * breath * chiff * 0.22)
            k = sosfilt(butter(2, 45, "low", fs=RATE, output="sos"), r.normal(0, 1, m)); k /= np.std(k) + 1e-9; ph = 2 * np.pi * np.cumsum(f.astype(float)) / RATE
            x += (k * (np.sin(ph) + 0.5 * np.sin(2 * ph + 1)) * amp * breath * 0.16).astype(np.float32)
        place(out, a, x)
    return out


def choir(notes, n, vowel="o", size=5, r=None, spread=9, poly=False, women=False, vib=18):
    """Several people on the same tune, each a little late, a little off and with his own breath."""
    r = r or np.random.default_rng(3); out = np.zeros((2, n), np.float32); spec = spectrum("voice", 36)
    for k in range(size):
        s = r.normal(1.13 if women else 1, 0.035); res = resonance([(c * s, w * s, a) for c, w, a in VOWEL[vowel]], 0.02); late = r.uniform(0, 0.035); det = r.normal(0, spread / 100); pan = (k + 0.5) / size
        mine = [replace(q, t=q.t + late + r.normal(0, 0.008), m=q.m + det, v=q.v * r.uniform(0.85, 1.05)) for q in notes]
        one = np.zeros(n, np.float32)
        for g in ([[q] for q in mine] if poly else phrases(mine)):
            a, m, f, amp, _ = contour(g, r, 0.13, 0.13, 0.18, vib * r.uniform(0.6, 1.3), r.uniform(4.6, 5.8), 0.045, 0.35)
            f = f * (2 ** drift(m, r, 7, 0.05)).astype(np.float32); x = np.zeros(m, np.float32); br = np.clip(0.55 + 0.45 * amp, 0, 1).astype(np.float32)
            _c.tone(ptr(x), m, RATE, ptr(f.astype(np.float32)), ptr(amp), ptr(br), ptr(spec), len(spec), 0.12, ptr(res), len(res), None, 0, 1, float(r.random()))
            x += band(r.normal(0, 1, m), 800, 5000).astype(np.float32) * amp * 0.012
            place(one, a, x)
        out[0] += one * np.cos(pan * np.pi / 2); out[1] += one * np.sin(pan * np.pi / 2)
    return out * 0.35


def throat(n, f0, parts, r=None, amp=1.0):
    """A deep held voice in which one harmonic after the other is made to sing. parts: (t, d, harmonic or 0, loudness)."""
    r = r or np.random.default_rng(4); out = np.zeros(n, np.float32); spec = (1 / np.arange(1, 41) ** 0.55).astype(np.float32)
    res = resonance([(330, 120, 1.0), (620, 140, 0.45), (2400, 300, 0.05)], 0.015)
    for t, d, melody in parts:
        m = int((d + 0.5) * RATE); x = np.zeros(m, np.float32); s = np.arange(m) / RATE
        e = (np.clip(s / 0.35, 0, 1) * np.clip((d + 0.3 - s) / 0.5, 0, 1)) ** 1.3 * amp; mf = np.full(m, f0 * (melody[0][2] if melody else 4), float)
        for a, b, h in melody: mf[int(a * RATE):] = f0 * h
        mf = smooth(mf, 0.05, mf[0]); f = f0 * 2 ** (drift(m, r, 5, 0.12) + 5 / 1200 * np.sin(2 * np.pi * 4.8 * s)); g = 1 - 0.18 * (0.5 + 0.5 * np.sin(2 * np.pi * f0 / 2 * s))
        _c.tone(ptr(x), m, RATE, ptr(f.astype(np.float32)), ptr((e * g).astype(np.float32)), ptr(np.ones(m, np.float32)), ptr(spec), 40, 0, ptr(res), len(res), ptr(mf.astype(np.float32)), 2.6 if melody else 0.5, 34.0, 0)
        place(out, int(t * RATE), x)
    return out


def jawharp(hits, n, f0, r=None):
    """hits: (t, loudness, formant from, formant to)"""
    r = r or np.random.default_rng(5); out = np.zeros(n, np.float32); spec = (1 / np.arange(1, 41) ** 0.35).astype(np.float32); res = resonance([(500, 300, 0.5)], 0.05)
    for t, v, a, b in hits:
        m = int(0.7 * RATE); s = np.arange(m) / RATE; x = np.zeros(m, np.float32); mf = a + (b - a) * np.clip(s / 0.28, 0, 1)
        e = v * np.exp(-s / 0.2) * np.clip(s / 0.003, 0, 1)
        _c.tone(ptr(x), m, RATE, ptr(np.full(m, f0, np.float32)), ptr(e.astype(np.float32)), ptr(np.ones(m, np.float32)), ptr(spec), 40, 0, ptr(res), len(res), ptr(mf.astype(np.float32)), 1.6, 160.0, 0)
        place(out, int(t * RATE), x)
    return out


# ---------------------------------------------------------------------------------------------------------------------- drums and jingles

SKIN = np.array([1, 1.594, 2.136, 2.296, 2.653, 2.918, 3.156, 3.50, 3.60, 4.06])


def skin(f0, decay, edge, noise, r, seconds=1.4, drop=0.07, dull=0.8):
    """edge 0: hit in the middle, deep; 1: at the rim, bright."""
    n = int(seconds * RATE); t = np.arange(n) / RATE; x = np.zeros(n); f0 = f0 * (1 + r.normal(0, 0.006))
    for i, k in enumerate(SKIN):
        g = (1 if i == 0 else 0.55 * edge + 0.10 + 0.1 * r.random()) * np.exp(-i * dull * (1 - edge) * 0.5) * (1 - 0.62 * edge if i == 0 else 1)
        ph = np.cumsum(f0 * k * (1 + drop * np.exp(-t / 0.035))) / RATE
        x += g * np.sin(2 * np.pi * ph + r.uniform(0, 0.4)) * np.exp(-t / (decay / k ** 0.85))
    c = band(r.normal(0, 1, n), 300 + 900 * edge, 3500 + 4500 * edge) * np.exp(-t / (0.006 + 0.012 * edge)) * noise
    x = x + c; x *= np.clip(t / 0.0012, 0, 1)
    return x / np.max(np.abs(x))


def metal(freqs, decay, r, seconds=1.0, strike=0.0):
    n = int(seconds * RATE); t = np.arange(n) / RATE
    x = sum(g * np.sin(2 * np.pi * f * t + r.uniform(0, 6)) * np.exp(-t / (decay * d)) for f, g, d in freqs) + (band(r.normal(0, 1, n), 2500, 12000) * np.exp(-t / 0.008) * strike if strike else 0)
    x *= np.clip(t / 0.0008, 0, 1)
    return x / np.max(np.abs(x))


def jingle(r, count, spread, decay, lo=3200, hi=9500, seconds=0.5):
    n = int(seconds * RATE); x = np.zeros(n)
    for _ in range(count):
        s = int(min(abs(r.normal(0, spread)), seconds * 0.6) * RATE); m = n - s; t = np.arange(m) / RATE; f = r.uniform(lo, hi)
        x[s:] += r.uniform(0.3, 1) * (np.sin(2 * np.pi * f * t) + 0.6 * np.sin(2 * np.pi * f * 1.483 * t)) * np.exp(-t / (decay * r.uniform(0.5, 1.4)))
    return x / np.max(np.abs(x))


def clack(r, f, q, seconds=0.16):
    n = int(seconds * RATE); t = np.arange(n) / RATE; x = np.zeros(n)
    for k, g in ((1, 1), (2.32, 0.6), (3.9, 0.35)): x += g * np.sin(2 * np.pi * f * k * t) * np.exp(-t / (q / k ** 0.6))
    x += band(r.normal(0, 1, n), 1200, 7000) * np.exp(-t / 0.005) * 0.7
    return x / np.max(np.abs(x))


def clap(r):
    n = int(0.22 * RATE); t = np.arange(n) / RATE; x = np.zeros(n)
    for k in range(4):                                                                      # a few pairs of hands
        s = int(abs(r.normal(0, 0.011)) * RATE); c = r.uniform(900, 1700); y = band(r.normal(0, 1, n), c * 0.7, c * 1.9) * np.exp(-t / r.uniform(0.012, 0.028)); x[s:] += y[:n - s]
    return x / np.max(np.abs(x))


HITS = {
    "D": lambda r: skin(82, 0.34, 0.05, 0.25, r), "T": lambda r: skin(196, 0.13, 0.85, 0.7, r, 0.6),                                      # frame drum: deep, rim
    "B": lambda r: skin(52, 0.62, 0.0, 0.22, r, 2.2, 0.10), "b": lambda r: skin(68, 0.42, 0.1, 0.25, r, 1.6, 0.09),                      # great drums
    "K": lambda r: skin(262, 0.08, 1.0, 0.9, r, 0.4), "O": lambda r: skin(74, 0.26, 0.12, 0.55, r, 1.0, 0.12),                            # switch and beater of the double drum
    "S": lambda r: jingle(r, 14, 0.030, 0.045, 3600, 9800, 0.4), "s": lambda r: jingle(r, 7, 0.018, 0.022, 4200, 10500, 0.25),           # sistrum
    "R": lambda r: jingle(r, 9, 0.012, 0.055, 4500, 11000, 0.4) * 0.6 + np.pad(skin(230, 0.09, 0.9, 0.6, r, 0.3), (0, int(0.4 * RATE) - int(0.3 * RATE))) * 0.7,     # hand drum with jingles
    "Z": lambda r: metal([(2350, 1, 1), (2362, 0.8, 1), (3870, 0.6, 0.7), (5610, 0.5, 0.5), (7900, 0.35, 0.35)], 0.55, r, 1.6, 0.3),       # finger cymbals
    "C": lambda r: metal([(f, r.uniform(0.3, 1), r.uniform(0.3, 1.2)) for f in np.geomspace(420, 9500, 46) * r.uniform(0.96, 1.04, 46)], 0.85, r, 3.2, 0.5),          # bronze cymbals
    "W": lambda r: clack(r, 780, 0.022), "w": lambda r: clack(r, 1250, 0.014), "H": lambda r: clack(r, 520, 0.03), "h": lambda r: clack(r, 640, 0.022),               # wooden clapper, hooves
    "P": lambda r: clap(r),
}


def drums(hits, n, r=None):
    """hits: (t, letter, loudness)"""
    r = r or np.random.default_rng(6); out = np.zeros(n, np.float32); cache = {}
    for t, c, v in hits:
        if c not in cache: cache[c] = [HITS[c](r).astype(np.float32) for _ in range(5)]
        x = cache[c][int(r.integers(0, 5))]
        if v < 0.55: x = sosfilt(butter(1, 1800 + 9000 * v, "low", fs=RATE, output="sos"), x)
        place(out, int(t * RATE), (x * v).astype(np.float32))
    return out


# ---------------------------------------------------------------------------------------------------------------------- the room and the desk

#         length  low   high  first echoes ms                   darkness
ROOMS = {"open": (0.9, 1.0, 0.5, (17, 29, 43, 61), 3800), "hall": (1.7, 1.15, 0.5, (13, 23, 37, 53, 71), 4600), "temple": (2.7, 1.2, 0.45, (21, 38, 57, 83, 110), 4000), "forest": (1.4, 0.8, 0.6, (31, 47, 74, 101), 2900),
         "court": (1.2, 1.0, 0.55, (11, 19, 31, 44), 5200), "steppe": (1.1, 0.8, 0.5, (90, 140), 2600), "bay": (1.9, 0.9, 0.5, (41, 77, 120), 3300)}


def room(kind, r):
    T, low, high, early, dark = ROOMS[kind]; n = int(T * 1.3 * RATE); t = np.arange(n) / RATE; ir = np.zeros((2, n))
    edges = [60, 250, 700, 1800, 4500, 11000]
    for c in range(2):
        for k in range(5):
            q = T * (low + (high - low) * k / 4)
            ir[c] += band(r.normal(0, 1, n), edges[k], edges[k + 1]) * 10 ** (-3 * t / q) * (1 if edges[k] < dark else 0.4)
        ir[c] *= np.clip((t - 0.012) / 0.03, 0, 1)
        ir[c] /= np.sqrt(np.sum(ir[c] ** 2))
        for i, ms in enumerate(early): ir[c, int((ms + (3.1 * c)) * RATE / 1000)] += 0.32 * 0.8 ** i * (1 if (i + c) % 2 else -1)
    return ir


def _k(x):
    """The ear's weighting of BS.1770."""
    f0, G, Q = 1681.97, 4.0, 0.7072; K = np.tan(np.pi * f0 / RATE); Vh = 10 ** (G / 20); Vb = Vh ** 0.4997; a0 = 1 + K / Q + K * K
    x = lfilter([(Vh + Vb * K / Q + K * K) / a0, 2 * (K * K - Vh) / a0, (Vh - Vb * K / Q + K * K) / a0], [1, 2 * (K * K - 1) / a0, (1 - K / Q + K * K) / a0], x)
    f0, Q = 38.135, 0.5003; K = np.tan(np.pi * f0 / RATE); a0 = 1 + K / Q + K * K
    return lfilter([1, -2, 1], [1, 2 * (K * K - 1) / a0, (1 - K / Q + K * K) / a0], x)


def loudness(x):
    x = np.atleast_2d(x); h = int(0.1 * RATE); y = sum(_k(c) ** 2 for c in x); m = len(y) // h
    p = y[:m * h].reshape(m, h).mean(1); p = np.convolve(p, np.ones(4) / 4, "valid")
    p = p[p > 10 ** ((-70 + 0.691) / 10)]
    if not len(p): return -99.0
    p = p[p > p.mean() * 0.1]
    return -0.691 + 10 * np.log10(p.mean())


class Desk:
    def __init__(self, seconds, kind, seed):
        self.n = int(seconds * RATE); self.r = np.random.default_rng(seed); self.dry = np.zeros((2, self.n), np.float32); self.wet = np.zeros((2, self.n), np.float32); self.kind = kind; self.stems = {}

    def add(self, name, x, level, pan=0.0, send=0.3):
        """level: how loud the part is on its own, in LUFS; pan -1..1; send: share of the room."""
        now = loudness(x)
        if now < -90: return
        if name.startswith(("great", "bass")): level -= 3
        x = x * 10 ** ((level - now) / 20)
        if x.ndim == 1:
            a = (pan + 1) * np.pi / 4; late = int(abs(pan) * 0.0004 * RATE); L, R = x * np.cos(a) * 1.414, x * np.sin(a) * 1.414
            if pan > 0 and late: L = np.concatenate((np.zeros(late, L.dtype), L[:-late]))
            if pan < 0 and late: R = np.concatenate((np.zeros(late, R.dtype), R[:-late]))
            x = np.stack((L, R)) * 0.7071
        self.stems[name] = max(self.stems.get(name, -99), level); self.dry += x; self.wet += x * send

    def finish(self, target=-19.0, fade=2.5, end=None):
        """end: seconds at which the last tone has died away."""
        if end and int(end * RATE) < self.n: self.n = int(end * RATE); self.dry, self.wet = self.dry[:, :self.n], self.wet[:, :self.n]
        ir = room(self.kind, self.r); y = np.stack([self.dry[c] + fftconvolve(self.wet[c] * 0.75 + self.wet[1 - c] * 0.25, ir[c])[:self.n] for c in range(2)])
        y = sosfilt(butter(2, 34, "high", fs=RATE, output="sos"), y, axis=1)
        low = sosfilt(butter(1, 105, "low", fs=RATE, output="sos"), y, axis=1); y = y - 0.24 * low
        y *= 10 ** ((target - loudness(y)) / 20)
        top = 0.84; peak = np.max(np.abs(y), 0); need = np.minimum(1, top / np.maximum(peak, 1e-9)); h = 220                       # a limiter that looks ahead 5 ms
        k = len(need) // h + 1; m = np.pad(need, (0, k * h - len(need)), constant_values=1).reshape(k, h).min(1); m = np.minimum(np.minimum(m, np.roll(m, 1)), np.roll(m, -1))
        g = np.copy(m)
        for i in range(1, k): g[i] = min(m[i], g[i - 1] + (1 - g[i - 1]) * 0.06)
        y *= np.interp(np.arange(self.n), np.arange(k) * h + h / 2, g)
        y = np.clip(y, -0.95, 0.95); e = int(fade * RATE); y[:, -e:] *= np.linspace(1, 0, e) ** 1.4
        self.squeeze = 20 * np.log10(g.min())
        return y.astype(np.float32)
