package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;

import java.util.ArrayDeque;

/**
 * The land the planner works on, in grid coordinates: natural ground, water and what already stands (never touched).
 * Pure data; sums are prepared so that a building site can be judged in a few look-ups.
 */
public final class CityMap {
    public final int w, d;
    public final HeightGrid ground;
    /** Columns under water that must stay water (sea, rivers, lakes). Puddles, brooks and swamps are left out: they may be filled. */
    public final boolean[] water;
    /** Houses, roads and walls that exist already. */
    public final boolean[] fixed;
    private final long[] sumH;
    private final int[] sumBad;
    /** Distance of every column to the next water, up to {@link #FAR}. */
    public final byte[] shore;
    static final int FAR = 40;
    /** Ground averaged over 9 × 9 columns: what the eye takes for the slope. */
    public final float[] smooth;

    /** A pond smaller than this is filled when the city is built over it. */
    static final int PUDDLE = 70;
    /** So is water that is nowhere wider than this many blocks and no deeper than {@link #SHALLOW}: swamps and brooks. */
    static final int NARROW = 4, SHALLOW = 2;
    /** Deep water with this many columns is a lake or a river; shallows this close to it are its bank. */
    static final int LAKE = 300, BANK = 14;

    /** Marks a dry column in {@link #waterTop}. */
    public static final int DRY = Integer.MIN_VALUE;
    /** y of the topmost water block, or {@link #DRY}. */
    public final int[] waterTop;

    private final HeightGrid bed;
    private CityMap drained;

    /** @param waterTop may be null (all dry); {@code bed} is the bed there */
    public CityMap(HeightGrid bed, int[] waterTop, boolean[] fixed) { this(bed, waterTop, fixed, false); }

    /** The same land with its swamps counted as ground: for places where there is nothing else to build on. */
    CityMap drained() {
        if (drained == null) drained = new CityMap(bed, waterTop, fixed, true);
        return drained;
    }

    private CityMap(HeightGrid bed, int[] waterTop, boolean[] fixed, boolean drain) {
        this.bed = bed;
        this.w = bed.width();
        this.d = bed.depth();
        this.waterTop = waterTop != null ? waterTop.clone() : new int[w * d];
        if (waterTop == null) java.util.Arrays.fill(this.waterTop, DRY);
        boolean[] wet = new boolean[w * d];
        for (int i = 0; i < wet.length; i++) wet[i] = this.waterTop[i] != DRY;
        this.water = withoutPuddles(withoutSwamps(wet, bed, this.waterTop, drain), w, d);
        // what may be filled counts as land at the height of its water
        int[] g = new int[w * d];
        for (int i = 0; i < w * d; i++) g[i] = wet[i] && !this.water[i] ? Math.max(bed.get(i % w, i / w), this.waterTop[i]) : bed.get(i % w, i / w);
        HeightGrid ground = new HeightGrid(w, d, g);
        this.ground = ground;
        this.fixed = fixed == null ? new boolean[w * d] : fixed;
        this.sumH = new long[(w + 1) * (d + 1)];
        this.sumBad = new int[(w + 1) * (d + 1)];
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int i = (z + 1) * (w + 1) + x + 1;
                sumH[i] = ground.get(x, z) + sumH[i - 1] + sumH[i - w - 1] - sumH[i - w - 2];
                sumBad[i] = (this.water[z * w + x] || this.fixed[z * w + x] ? 1 : 0) + sumBad[i - 1] + sumBad[i - w - 1] - sumBad[i - w - 2];
            }
        this.shore = new byte[w * d];
        for (int i = 0; i < w * d; i++) shore[i] = (byte) (this.water[i] ? 0 : FAR);
        for (int pass = 0; pass < 2; pass++)
            for (int n = 0; n < w * d; n++) {
                int i = pass == 0 ? n : w * d - 1 - n, x = i % w, z = i / w;
                for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)
                    if (in(x + dx, z + dz)) shore[i] = (byte) Math.min(shore[i], shore[(z + dz) * w + x + dx] + 1);
            }
        for (int i = 0; i < w * d; i++) if (this.water[i]) shore[i] = 0;
        this.smooth = new float[w * d];
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) smooth[z * w + x] = (float) mean(new Rect(x - 4, z - 4, x + 4, z + 4));
    }

    public boolean in(int x, int z) { return x >= 0 && z >= 0 && x < w && z < d; }

    public boolean in(Rect r) { return r.minX() >= 0 && r.minZ() >= 0 && r.maxX() < w && r.maxZ() < d; }

    public int g(int x, int z) { return ground.get(x, z); }

    public boolean wet(int x, int z) { return water[z * w + x]; }

    /** Columns of the rectangle that are water or built on already. */
    public int blocked(Rect r) {
        int x0 = Math.max(0, r.minX()), z0 = Math.max(0, r.minZ()), x1 = Math.min(w, r.maxX() + 1), z1 = Math.min(d, r.maxZ() + 1);
        if (x1 <= x0 || z1 <= z0) return 0;
        return sumBad[z1 * (w + 1) + x1] - sumBad[z0 * (w + 1) + x1] - sumBad[z1 * (w + 1) + x0] + sumBad[z0 * (w + 1) + x0];
    }

    /** Distance from the rectangle to the next water. */
    public int shore(Rect r) {
        int n = FAR;
        for (int z = Math.max(0, r.minZ()); z <= Math.min(d - 1, r.maxZ()); z++)
            for (int x = Math.max(0, r.minX()); x <= Math.min(w - 1, r.maxX()); x += z == r.minZ() || z == r.maxZ() ? 1 : Math.max(1, r.maxX() - r.minX())) n = Math.min(n, shore[z * w + x]);
        return n;
    }

    /** Mean height of the rectangle (clipped to the map). */
    public double mean(Rect r) {
        int x0 = Math.max(0, r.minX()), z0 = Math.max(0, r.minZ()), x1 = Math.min(w, r.maxX() + 1), z1 = Math.min(d, r.maxZ() + 1);
        long s = sumH[z1 * (w + 1) + x1] - sumH[z0 * (w + 1) + x1] - sumH[z1 * (w + 1) + x0] + sumH[z0 * (w + 1) + x0];
        return s / (double) ((x1 - x0) * (z1 - z0));
    }

    /** {mean deviation from the level {@code h}, deepest cut, highest fill} of a building site, sampled every third column. */
    public double[] earthwork(Rect r, double h) {
        double sum = 0, cut = 0, fill = 0;
        int n = 0;
        for (int z = r.minZ(); ; z = Math.min(z + 3, r.maxZ())) {
            for (int x = r.minX(); ; x = Math.min(x + 3, r.maxX())) {
                double k = g(x, z) - h;
                sum += Math.abs(k);
                cut = Math.max(cut, k);
                fill = Math.max(fill, -k);
                n++;
                if (x == r.maxX()) break;
            }
            if (z == r.maxZ()) break;
        }
        return new double[]{sum / n, cut, fill};
    }

    /** Houses that stand already, as rectangles (columns less than three apart belong together; single blocks are left out). */
    java.util.List<Rect> standing() {
        java.util.List<Rect> out = new java.util.ArrayList<>();
        boolean[] seen = new boolean[w * d];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int s = 0; s < w * d; s++) {
            if (!fixed[s] || seen[s]) continue;
            int x0 = w, z0 = d, x1 = 0, z1 = 0, n = 0;
            q.add(s);
            seen[s] = true;
            while (!q.isEmpty()) {
                int i = q.poll(), x = i % w, z = i / w;
                n++;
                x0 = Math.min(x0, x); z0 = Math.min(z0, z); x1 = Math.max(x1, x); z1 = Math.max(z1, z);
                for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                    if (!in(x + dx, z + dz)) continue;
                    int j = (z + dz) * w + x + dx;
                    if (fixed[j] && !seen[j]) { seen[j] = true; q.add(j); }
                }
            }
            if (n >= 12) out.add(new Rect(x0, z0, x1, z1));
        }
        return out;
    }

    /** Is there water in this column that the city may fill? */
    public boolean pond(int i) { return waterTop[i] != DRY && !water[i]; }

    /**
     * Drops brooks, and swamps if they are to be drained. Water stays if it is deep, or wider than {@link #NARROW}; a swamp
     * is shallow and not the bank of a river, a lake or the sea ({@link #BANK}).
     */
    private static boolean[] withoutSwamps(boolean[] wet, HeightGrid bed, int[] top, boolean drain) {
        int w = bed.width(), d = bed.depth(), k = NARROW + 1;
        int[] sum = new int[(w + 1) * (d + 1)];
        boolean[] deep = new boolean[w * d];
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int i = z * w + x;
                sum[(z + 1) * (w + 1) + x + 1] = (wet[i] ? 1 : 0) + sum[(z + 1) * (w + 1) + x] + sum[z * (w + 1) + x + 1] - sum[z * (w + 1) + x];
                deep[i] = wet[i] && top[i] - bed.get(x, z) > SHALLOW;
            }
        // how far every column is from deep water of some size
        int[] far = new int[w * d];
        java.util.Arrays.fill(far, 999);
        boolean[] seen = new boolean[w * d];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        java.util.ArrayList<Integer> part = new java.util.ArrayList<>();
        for (int s = 0; s < w * d; s++) {
            if (!deep[s] || seen[s]) continue;
            part.clear();
            q.add(s);
            seen[s] = true;
            while (!q.isEmpty()) {
                int i = q.poll(), x = i % w, z = i / w;
                part.add(i);
                for (int n = 0; n < 4; n++) {
                    int nx = x + Lot.DX[n], nz = z + Lot.DZ[n];
                    if (nx < 0 || nz < 0 || nx >= w || nz >= d || !deep[nz * w + nx] || seen[nz * w + nx]) continue;
                    seen[nz * w + nx] = true;
                    q.add(nz * w + nx);
                }
            }
            if (part.size() >= LAKE) for (int i : part) far[i] = 0;
        }
        for (int pass = 0; pass < 2; pass++)
            for (int n = 0; n < w * d; n++) {
                int i = pass == 0 ? n : w * d - 1 - n, x = i % w, z = i / w;
                for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)
                    if (x + dx >= 0 && z + dz >= 0 && x + dx < w && z + dz < d) far[i] = Math.min(far[i], far[(z + dz) * w + x + dx] + 1);
            }
        boolean[] out = deep.clone();
        for (int z = 0; z + k <= d; z++)
            for (int x = 0; x + k <= w; x++) {
                if (sum[(z + k) * (w + 1) + x + k] - sum[z * (w + 1) + x + k] - sum[(z + k) * (w + 1) + x] + sum[z * (w + 1) + x] < k * k) continue;
                for (int b = 0; b < k; b++) for (int a = 0; a < k; a++) if (!drain || far[(z + b) * w + x + a] <= BANK) out[(z + b) * w + x + a] = true;
            }
        return out;
    }

    private static boolean[] withoutPuddles(boolean[] water, int w, int d) {
        boolean[] out = water.clone(), seen = new boolean[w * d];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        java.util.ArrayList<Integer> pond = new java.util.ArrayList<>();
        for (int s = 0; s < w * d; s++) {
            if (!water[s] || seen[s]) continue;
            pond.clear();
            boolean edge = false;                       // a pond that leaves the map may be a lake
            q.add(s);
            seen[s] = true;
            while (!q.isEmpty()) {
                int i = q.poll(), x = i % w, z = i / w;
                pond.add(i);
                if (x == 0 || z == 0 || x == w - 1 || z == d - 1) edge = true;
                for (int k = 0; k < 4; k++) {
                    int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0), nz = z + (k == 2 ? 1 : k == 3 ? -1 : 0);
                    if (nx < 0 || nz < 0 || nx >= w || nz >= d) continue;
                    int j = nz * w + nx;
                    if (water[j] && !seen[j]) { seen[j] = true; q.add(j); }
                }
            }
            if (!edge && pond.size() < PUDDLE) for (int i : pond) out[i] = false;
        }
        return out;
    }
}
