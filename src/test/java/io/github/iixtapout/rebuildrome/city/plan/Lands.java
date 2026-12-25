package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.terrain.HeightGrid;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.zip.GZIPInputStream;

/** Ground for the city planner's test bench: made-up shapes and height maps of real places from the world generator. */
final class Lands {
    static final int SIZE = Integer.getInteger("lands.size", 385), MID = SIZE / 2, SEA = 62;

    private Lands() {}

    static CityMap of(DoubleBinaryOperator h) {
        int[] g = new int[SIZE * SIZE], water = new int[SIZE * SIZE];
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int y = (int) Math.round(h.applyAsDouble(x - MID, z - MID));
                g[z * SIZE + x] = y;
                water[z * SIZE + x] = y < SEA ? SEA : CityMap.DRY;
            }
        return new CityMap(new HeightGrid(SIZE, SIZE, g), water, null);
    }

    /** A height map written by the GameTest {@code city_terrains}, with a little roughness the coarse map lacks. */
    /** A survey written by the game itself ({@code LandSurvey.write}): the city lies in the middle. */
    static CityMap survey(InputStream in) throws IOException {
        try (DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(in)))) {
            int w = d.readInt(), h = d.readInt();
            int[] g = new int[w * h], water = new int[w * h];
            boolean[] fixed = new boolean[w * h];
            for (int i = 0; i < w * h; i++) {
                g[i] = d.readShort();
                short v = d.readShort();
                water[i] = v == Short.MIN_VALUE ? CityMap.DRY : v;
                fixed[i] = d.readBoolean();
            }
            return new CityMap(new HeightGrid(w, h, g), water, fixed);
        }
    }

    static CityMap read(InputStream in) throws IOException {
        try (DataInputStream d = new DataInputStream(new GZIPInputStream(in))) {
            int n = d.readInt(), step = d.readInt();
            d.readInt();
            double[] v = new double[n * n];
            for (int i = 0; i < v.length; i++) v[i] = d.readShort();
            double half = (n - 1) * step / 2.0;
            return of((x, z) -> {
                double fx = (x + half) / step, fz = (z + half) / step;
                int ix = (int) Math.min(n - 2, fx), iz = (int) Math.min(n - 2, fz);
                double tx = fx - ix, tz = fz - iz;
                double a = v[iz * n + ix] * (1 - tx) + v[iz * n + ix + 1] * tx, b = v[(iz + 1) * n + ix] * (1 - tx) + v[(iz + 1) * n + ix + 1] * tx;
                return a * (1 - tz) + b * tz + 0.35 * Math.sin(x * 0.9 + z * 0.37) * Math.sin(z * 0.8 - x * 0.21);
            });
        }
    }

    static Map<String, CityMap> madeUp() {
        Map<String, CityMap> m = new LinkedHashMap<>();
        m.put("flat", of((x, z) -> 70));
        m.put("bumpy", of((x, z) -> 72 + 1.6 * Math.sin(x / 9.0) + 1.4 * Math.cos(z / 7.0)));
        m.put("rolling", of((x, z) -> 78 + 4 * Math.sin(x / 17.0) + 3 * Math.cos(z / 13.0) + 1.5 * Math.sin((x + z) / 9.0)));
        m.put("hills", of((x, z) -> 82 + 9 * Math.sin(x / 38.0) + 8 * Math.cos(z / 31.0) + 2 * Math.sin((x - z) / 14.0)));
        m.put("slope_ns", of((x, z) -> 110 + z * 0.22 + 1.2 * Math.sin(x / 15.0)));
        m.put("slope_we_steep", of((x, z) -> 130 + x * 0.42 + 1.5 * Math.sin(z / 18.0)));
        m.put("slope_diagonal", of((x, z) -> 110 + (x + z) * 0.2));
        m.put("hilltop", of((x, z) -> 110 - Math.pow(Math.hypot(x, z) / 26, 1.7)));
        m.put("valley", of((x, z) -> 70 + Math.pow(Math.abs(x + 20 * Math.sin(z / 60.0)) / 22, 1.8)));
        m.put("coast_south", of((x, z) -> 66 + (55 + 14 * Math.sin(x / 28.0) - z) * 0.12 + Math.sin(x / 11.0)));
        m.put("river", of((x, z) -> { double r = Math.abs(x - 62 - 18 * Math.sin(z / 45.0)); return r < 9 ? 57 : 65 + Math.min(6, (r - 9) * 0.12); }));
        m.put("river_through", of((x, z) -> { double r = Math.abs(z - 30 - 10 * Math.sin(x / 50.0)); return r < 7 ? 58 : 65 + Math.min(4, (r - 7) * 0.2); }));
        m.put("peninsula", of((x, z) -> 63.5 + 6 - Math.max(Math.abs(x) - 50, 0) * 0.2 - Math.max(-z - 80, 0) * 0.2 + Math.max(0, z) * 0.03));
        m.put("cliff", of((x, z) -> 72 + (x > 48 + 8 * Math.sin(z / 20.0) ? 22 : 0) + Math.sin(z / 9.0)));
        m.put("terraces", of((x, z) -> 70 + 8 * Math.floor((z + 200 + 12 * Math.sin(x / 40.0)) / 55.0)));
        m.put("lake", of((x, z) -> 70 - 12 * Math.exp(-(Math.pow(x + 70, 2) + Math.pow(z - 40, 2)) / 700.0) + Math.sin(x / 12.0)));
        m.put("island", of((x, z) -> 72 - Math.pow(Math.hypot(x, z * 1.2) / 78, 6) * 6));
        m.put("mountains", of((x, z) -> 90 + 14 * Math.sin(x / 26.0) * Math.cos(z / 24.0) + 5 * Math.sin(x / 11.0 + z / 13.0)));
        return m;
    }
}
