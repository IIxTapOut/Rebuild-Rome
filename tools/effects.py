"""Pictures for effects in the world: the puffs of smoke over the volcanoes (four in one picture), and the empty symbol for names on the map.

    python3 tools/effects.py
"""
import os

import numpy as np
from PIL import Image

OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/rebuildrome/textures"))
N = 128


def noise(rng, n, cells, octaves):
    out, amp, total = np.zeros((n, n)), 1.0, 0
    for _ in range(octaves):
        g = rng.random((cells + 1, cells + 1))
        t = np.linspace(0, cells, n, endpoint=False)
        i = t.astype(int)
        f = t - i
        f = f * f * (3 - 2 * f)
        a = g[i][:, i] * (1 - f) + g[i][:, i + 1] * f
        b = g[i + 1][:, i] * (1 - f) + g[i + 1][:, i + 1] * f
        out += amp * (a * (1 - f[:, None]) + b * f[:, None])
        total += amp
        amp *= 0.55
        cells *= 2
    return out / total


def puff(seed):
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[:N, :N] / (N - 1) * 2 - 1
    x, y = x + 0.30 * (noise(rng, N, 4, 3) - 0.5), y + 0.30 * (noise(rng, N, 4, 3) - 0.5)
    d = np.zeros((N, N))
    for k in range(16):                                                   # a heap of balls, lit from above
        a, r = 2.4 * k + rng.uniform(-0.4, 0.4), 0.13 * np.sqrt(k)
        s = rng.uniform(0.30, 0.46)
        q = np.sqrt(np.clip(1 - np.hypot(x - r * np.cos(a), y - r * np.sin(a)) ** 2 / s ** 2, 0, 1)) * s
        d = np.log(np.exp(14 * d) + np.exp(14 * q)) / 14                  # they melt into each other
    d -= np.log(17) / 14
    n = noise(rng, N, 6, 4)
    alpha = np.clip(d * 5.2 - (1 - n) * 0.8, 0, 1) * np.clip((1 - np.hypot(x, y)) * 5, 0, 1)
    light = np.clip(0.80 + 5.0 * np.gradient(d, axis=0) + 0.45 * (n - 0.5), 0.5, 1)
    return np.dstack([light, light, light, alpha])


if __name__ == "__main__":
    im = np.vstack([np.hstack([puff(3), puff(5)]), np.hstack([puff(8), puff(13)])])
    Image.fromarray((im * 255).round().astype(np.uint8), "RGBA").save(os.path.join(OUT, "effect/smoke.png"))
    Image.new("RGBA", (4, 4), (0, 0, 0, 0)).save(os.path.join(OUT, "map/blank.png"))
