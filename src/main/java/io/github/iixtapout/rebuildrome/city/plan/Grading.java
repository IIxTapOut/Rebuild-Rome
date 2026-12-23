package io.github.iixtapout.rebuildrome.city.plan;

import java.util.Arrays;

/**
 * The ground between streets and buildings: it stays as it is wherever it can, and only where it would stand too high or
 * too low beside a street or a house it is sloped off or banked up. Where two levels lie too close together for a slope
 * a step remains; the builder clads it as a terrace wall.
 */
final class Grading {
    /** What a column is used for. */
    static final byte NATURAL = 0, GRADED = 1, STREET = 2, SITE = 3, WALL = 4;

    private Grading() {}

    /**
     * @param level heights that are given (streets, sites), {@code MIN_VALUE} elsewhere
     * @return height of the ground in every column
     */
    static int[] grade(CityMap map, int[] level, byte[] use) {
        int w = map.w, d = map.d;
        // for every column the street or site that limits it most, from above and from below: its height and how far it is
        float[] lo = new float[w * d], hi = new float[w * d], loAt = new float[w * d], hiAt = new float[w * d], loFar = new float[w * d], hiFar = new float[w * d];
        Arrays.fill(lo, -1e6f);
        Arrays.fill(hi, 1e6f);
        for (int i = 0; i < w * d; i++) if (level[i] != Integer.MIN_VALUE && use[i] != WALL) lo[i] = hi[i] = loAt[i] = hiAt[i] = level[i];
        for (int pass = 0; pass < 8; pass++) {
            boolean changed = false;
            for (int n = 0; n < w * d; n++) {
                int i = pass % 2 == 0 ? n : w * d - 1 - n, x = i % w, z = i / w;
                if (level[i] != Integer.MIN_VALUE && use[i] != WALL) continue;
                float k = slope(x, z);
                for (int dz = -1; dz <= 1; dz++)
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0 || x + dx < 0 || z + dz < 0 || x + dx >= w || z + dz >= d) continue;
                        int j = (z + dz) * w + x + dx;
                        float step = dx != 0 && dz != 0 ? 1.414f : 1;
                        if (hi[j] < 1e5f) {
                            float far = hiFar[j] + step, v = hiAt[j] + rise(k, far);
                            if (v < hi[i] - 1e-3f) { hi[i] = v; hiAt[i] = hiAt[j]; hiFar[i] = far; changed = true; }
                        }
                        if (lo[j] > -1e5f) {
                            float far = loFar[j] + step, v = loAt[j] - rise(k, far);
                            if (v > lo[i] + 1e-3f) { lo[i] = v; loAt[i] = loAt[j]; loFar[i] = far; changed = true; }
                        }
                    }
            }
            if (!changed) break;
        }
        int[] out = new int[w * d];
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int i = z * w + x, g = map.g(x, z);
                if (level[i] != Integer.MIN_VALUE) { out[i] = level[i]; continue; }
                if (map.water[i] || map.fixed[i]) { out[i] = g; continue; }
                int t;
                if (lo[i] > hi[i]) t = Math.round((lo[i] + hi[i]) / 2);
                else t = Math.max((int) Math.ceil(lo[i] - 0.01), Math.min((int) Math.floor(hi[i] + 0.01), g));
                for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)          // the shore holds the water back
                    if (map.in(x + dx, z + dz) && map.water[(z + dz) * w + x + dx] && t < g) t = Math.max(t, Math.min(g, map.waterTop[(z + dz) * w + x + dx]));
                out[i] = t;
                if (t != g && use[i] == NATURAL) use[i] = GRADED;
            }
        // a pond beside ground that lies lower now would run out: its edge is filled up to the surface
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int i = z * w + x;
                if (!map.pond(i) || level[i] != Integer.MIN_VALUE || out[i] < map.waterTop[i]) continue;
                boolean low = false;
                for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if (map.in(x + dx, z + dz) && out[(z + dz) * w + x + dx] < map.waterTop[i]) low = true;
                if (low && use[i] == NATURAL) use[i] = GRADED;
            }
        return out;
    }

    /**
     * How much higher or lower than a street the ground may be at a distance: a gentle bank first, then steeper and steeper.
     * On a mountainside the cut ends after a few blocks that way instead of taking half the mountain with it.
     */
    private static float rise(float k, float far) { return k * far + 0.075f * far * far; }

    /** Rise per block of slopes beside streets: it varies gently from place to place, so that banks do not look machined. */
    private static float slope(int x, int z) {
        double n = Math.sin(x * 0.11 + 1.7 * Math.sin(z * 0.07)) + Math.sin(z * 0.13 + 1.3 * Math.sin(x * 0.05));
        return (float) (0.72 + 0.13 * n);
    }
}
