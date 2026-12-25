"""Sounds of the games, made from nothing: voices of a crowd, trumpets, wheels and hooves. No recordings.

    python3 tools/sounds.py            writes assets/rebuildrome/sounds/*.ogg (needs numpy, scipy, ffmpeg)

A voice is a pulse train at its own pitch through the resonances of a vowel; a hundred of them, each with its own rhythm, are a crowd.
"""
import os, subprocess
import numpy as np
from scipy.signal import lfilter, butter, sosfilt, fftconvolve

RATE = 32000
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/rebuildrome/sounds")
VOWELS = {"a": (730, 1090, 2440), "o": (570, 840, 2410), "e": (530, 1840, 2480), "u": (300, 870, 2240), "i": (270, 2290, 3010)}


def voice(r, n, f0, vowels, rhythm=None):
    """f0: array of pitch per sample."""
    t = np.cumsum(f0) / RATE
    x = 2 * (t % 1) - 1 + r.normal(0, 0.18, n)                             # a rough saw with breath in it
    x = np.diff(x, prepend=0) * 0.6 + x * 0.4
    out = np.zeros(n)
    seg = max(1, len(vowels))
    for k, v in enumerate(vowels):
        w = np.clip(1 - np.abs(np.arange(n) / n * seg - k - 0.5) * 1.6 + 0.3, 0, 1)
        y = np.zeros(n)
        for q, (f, g) in enumerate(zip(VOWELS[v], (1, 0.7, 0.35))):
            f = f * (1 + r.normal(0, 0.05)); bw = 70 + 40 * q
            a = np.exp(-np.pi * bw / RATE)
            y += g * lfilter([1 - a], [1, -2 * a * np.cos(2 * np.pi * f / RATE), a * a], x)
        out += y * w
    if rhythm is not None:
        out *= rhythm
    return out / (np.sqrt(np.mean(out ** 2)) + 1e-9)


def syllables(r, n, rate):
    """Loudness of somebody who talks: syllables, now and then a pause."""
    e = np.zeros(n); at = r.uniform(0, 0.5)
    while at * RATE < n:
        d = r.uniform(0.09, 0.26) / rate
        i, j = int(at * RATE), min(n, int((at + d) * RATE))
        if r.random() > 0.22 and j > i:
            e[i:j] += np.hanning(j - i) * r.uniform(0.5, 1)
        at += d * r.uniform(0.75, 1.3) + (r.uniform(0.2, 0.8) if r.random() < 0.1 else 0)
    return e


def room(x, r, seconds=1.1, wet=0.45):
    n = int(seconds * RATE)
    ir = r.normal(0, 1, n) * np.exp(-np.arange(n) / RATE * 5.2 / seconds)
    ir = sosfilt(butter(2, 3200, "low", fs=RATE, output="sos"), ir)
    ir /= np.sqrt(np.sum(ir ** 2))
    y = fftconvolve(x, ir)[:len(x)]
    return x * (1 - wet) + y * wet


def loop(x, fade=0.6):
    """Ends where it began."""
    k = int(fade * RATE); w = np.linspace(0, 1, k)
    y = x[:-k].copy()
    y[:k] = y[:k] * np.sqrt(w) + x[-k:] * np.sqrt(1 - w)
    return y


def save(name, x, peak=0.85):
    x = sosfilt(butter(2, 60, "high", fs=RATE, output="sos"), x)
    x = np.tanh(x / np.max(np.abs(x)) * 1.6) / np.tanh(1.6) * peak
    os.makedirs(OUT, exist_ok=True)
    p = os.path.join(OUT, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "3", p], input=(x * 32767).astype("<i2").tobytes(), check=True)
    print(name, round(len(x) / RATE, 1), "s", os.path.getsize(p) // 1024, "kB")


def pitch(r, n, base, wobble=0.04, bend=None):
    slow = np.interp(np.arange(n), np.linspace(0, n, 12), r.normal(0, wobble, 12))
    return base * (1 + slow) * (1 + 0.012 * np.sin(2 * np.pi * r.uniform(4.5, 6.5) * np.arange(n) / RATE)) * (1 if bend is None else bend)


def murmur(seed):
    r = np.random.default_rng(seed); n = int(6.6 * RATE); x = np.zeros(n)
    for _ in range(64):
        f = r.choice([r.uniform(95, 150), r.uniform(170, 250)])
        x += voice(r, n, pitch(r, n, f), [str(v) for v in r.choice(list("aoeui"), 9)], syllables(r, n, r.uniform(0.8, 1.25))) * r.uniform(0.25, 1) ** 1.5
    x = sosfilt(butter(2, 420, "high", fs=RATE, output="sos"), x)          # less of the dull hum, more words
    x = sosfilt(butter(1, 2600, "low", fs=RATE, output="sos"), x)
    return loop(room(x, r, 1.3, 0.5))


def cheer(seed, seconds=4.6, rise=0.35, power=1.0, vowels="aeo"):
    r = np.random.default_rng(seed); n = int(seconds * RATE); x = np.zeros(n); T = np.arange(n) / RATE
    for _ in range(80):
        f = r.choice([r.uniform(150, 260), r.uniform(280, 460)]); s = abs(r.normal(0, 0.28))
        d = r.uniform(0.6, 1) * (seconds - 1.4)
        env = np.clip((T - s) / rise, 0, 1) * np.exp(-np.clip(T - s - d * 0.55, 0, None) * 1.7)
        if r.random() < 0.3:
            env = env * (0.45 + 0.55 * syllables(r, n, 0.7))
        bend = 1 + 0.16 * np.clip((T - s) / 0.5, 0, 1) - 0.14 * np.clip((T - s - d * 0.5) / 1.5, 0, 1)
        v = str(r.choice(list(vowels)))
        x += voice(r, n, pitch(r, n, f, 0.03, bend), [v, v, str(r.choice(list(vowels)))], env) * r.uniform(0.3, 1)
    for _ in range(int(900 * power)):                                       # clapping
        i = int(r.uniform(0.3, seconds - 0.9) * RATE); k = int(0.012 * RATE)
        x[i:i + k] += r.normal(0, 1, k) * np.exp(-np.arange(k) / k * 5) * r.uniform(1, 5)
    x = lfilter([1, -0.7], [1], x)
    x = sosfilt(butter(1, 4200, "low", fs=RATE, output="sos"), x)
    e = np.clip((seconds - T) / 0.9, 0, 1)
    return room(x, r, 1.5, 0.45) * e


def gasp(seed):
    r = np.random.default_rng(seed); n = int(2.4 * RATE); x = np.zeros(n); T = np.arange(n) / RATE
    for _ in range(70):
        f = r.choice([r.uniform(110, 170), r.uniform(200, 300)]); s = abs(r.normal(0, 0.12))
        env = np.clip((T - s) / 0.12, 0, 1) * np.exp(-np.clip(T - s - 0.45, 0, None) * 3.4)
        x += voice(r, n, pitch(r, n, f, 0.02, 1.15 - 0.3 * np.clip((T - s) / 1.1, 0, 1)), ["u", "o", "o"], env) * r.uniform(0.3, 1)
    x = sosfilt(butter(1, 380, "high", fs=RATE, output="sos"), x)
    x = sosfilt(butter(1, 3000, "low", fs=RATE, output="sos"), x)
    return room(x, r, 1.5, 0.5) * np.clip((2.4 - T) / 0.5, 0, 1)


def brass(r, f, seconds, start=0.045):
    n = int(seconds * RATE); T = np.arange(n) / RATE
    env = np.clip(T / start, 0, 1) * (0.78 + 0.22 * np.exp(-T * 7)) * np.clip((seconds - T) / 0.07, 0, 1)
    ph = 2 * np.pi * np.cumsum(f * (1 - 0.035 * np.exp(-T * 45)) * (1 + 0.004 * np.sin(2 * np.pi * 5.4 * T) * np.clip(T * 2 - 0.4, 0, 1))) / RATE
    x = np.zeros(n)
    for h in range(1, 22):                                                 # the louder, the brighter
        x += np.sin(h * ph + r.uniform(0, 6)) * env ** (1 + h * 0.13) * h ** -0.55 * np.exp(-((h * f - 1300) / 2100) ** 2)
    return x + r.normal(0, 0.05, n) * env


def fanfare(notes, seed):
    r = np.random.default_rng(seed); end = sum(d for _, d in notes) + 1.3; n = int(end * RATE); x = np.zeros(n); at = 0
    for f, d in notes:
        if f:
            for detune, late in ((1, 0), (1.006, 0.011), (0.995, 0.019), (0.5, 0.006)):   # four men, one an octave lower
                y = brass(r, f * detune, d * 0.94); i = int((at + late) * RATE)
                x[i:i + len(y)] += y[:n - i] * (0.55 if detune == 0.5 else 0.8)
        at += d
    return room(x, r, 1.6, 0.32)


def wheels(seed):
    r = np.random.default_rng(seed); n = int(3.0 * RATE); T = np.arange(n) / RATE
    x = sosfilt(butter(2, [110, 700], "band", fs=RATE, output="sos"), r.normal(0, 1, n)) * (0.8 + 0.2 * np.sin(2 * np.pi * 7 * T))
    x += 0.8 * sosfilt(butter(2, [900, 3200], "band", fs=RATE, output="sos"), r.normal(0, 1, n)) * (r.random(n // 400 + 1).repeat(400)[:n] ** 3)
    for horse in range(4):                                                 # four horses at a gallop: three beats and a pause
        at = r.uniform(0, 0.3)
        while at < 3:
            for b, g in ((0, 1), (0.085, 0.8), (0.17, 1.1)):
                i = int((at + b + r.normal(0, 0.006)) * RATE); k = int(0.07 * RATE)
                if 0 <= i < n - k:
                    q = np.arange(k) / RATE
                    x[i:i + k] += (np.sin(2 * np.pi * (190 - 900 * q) * q) * np.exp(-q * 75) * 1.6 + r.normal(0, 1, k) * np.exp(-q * 150) * 1.5) * g
            at += 0.42 + r.normal(0, 0.012)
    return loop(x, 0.4)


def main():
    for k in range(2):
        save(f"stage/murmur{k + 1}", murmur(10 + k), 0.6)
    for k in range(3):
        save(f"stage/cheer{k + 1}", cheer(20 + k), 0.85)
    save("stage/roar1", cheer(30, 6.2, 0.7, 1.6, "ao"), 0.95); save("stage/roar2", cheer(31, 6.2, 0.6, 1.6, "aeo"), 0.95)
    for k in range(2):
        save(f"stage/gasp{k + 1}", gasp(40 + k), 0.7)
    C, E_, G, c, e, g = 261.6, 329.6, 392.0, 523.3, 659.3, 784.0
    save("stage/fanfare1", fanfare([(G, 0.16), (G, 0.16), (G, 0.16), (c, 0.55), (G, 0.18), (c, 0.18), (e, 0.9)], 50), 0.75)
    save("stage/fanfare2", fanfare([(c, 0.5), (G, 0.16), (c, 0.16), (e, 0.5), (c, 0.16), (e, 0.16), (g, 1.1)], 51), 0.75)
    save("stage/fanfare3", fanfare([(c, 0.3), (c, 0.15), (c, 0.15), (e, 0.45), (e, 0.15), (g, 0.45), (e, 0.15), (g, 1.2)], 52), 0.75)
    save("stage/chariots", wheels(60), 0.7)


if __name__ == "__main__":
    os.makedirs(os.path.join(OUT, "stage"), exist_ok=True)
    main()
