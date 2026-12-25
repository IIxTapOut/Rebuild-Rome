"""Renders the music of the peoples.

    python3 tools/music/make.py                 all of it
    python3 tools/music/make.py roman_night     only these

Needs numpy, scipy, gcc and ffmpeg. Writes assets/rebuildrome/sounds/music/*.ogg and prints how loud each piece came out and where parts rub against each other.
"""
import os, subprocess, sys, tempfile, time
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from band import RATE, loudness
from score import clashes
from pieces import ALL

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src/main/resources/assets/rebuildrome/sounds/music")


def write(name, y, out=OUT, q="1.5"):
    os.makedirs(out, exist_ok=True); path = os.path.join(out, name + ".ogg")
    pcm = (np.clip(y, -1, 1) * 32767).astype("<i2").T.tobytes()
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "2", "-i", "-", "-c:a", "libvorbis", "-q:a", q, "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", path], input=pcm, check=True)
    return path


if __name__ == "__main__":
    names = [a for a in sys.argv[1:] if not a.startswith("-")] or list(ALL)
    for name in names:
        t = time.time(); p = ALL[name](); y = p.desk.finish(end=max(q[1] + q[2] for q in p.log) + 5); path = write(name, y); bad = clashes(p.log)
        print(f"{name:22s} {y.shape[1] / RATE:6.1f} s  {loudness(y):6.1f} LUFS  limiter {p.desk.squeeze:5.1f} dB  {os.path.getsize(path) / 1024:6.0f} KB  rubs {len(bad):3d}  ({time.time() - t:.0f} s)", flush=True)
        if "-v" in sys.argv:
            for b in bad[:14]: print("     ", b)
