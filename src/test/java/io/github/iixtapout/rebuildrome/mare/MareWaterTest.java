package io.github.iixtapout.rebuildrome.mare;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Water goes where water goes: rivers run into the sea, harbours open on it (Finn, 28.12.). */
class MareWaterTest {
    private static final MareMap MAP = MareMapTest.MAP;
    private static final int STEP = 8, W = (MAP.maxX() - MAP.minX()) / STEP, H = (MAP.maxZ() - MAP.minZ()) / STEP;
    private static final float[] Y = new float[W * H];
    private static final int[][] FRONT = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};

    @org.junit.jupiter.api.BeforeAll                                          // not while the class is being loaded: the other threads would wait for it
    static void survey() {
        IntStream.range(0, H).parallel().forEach(j -> { for (int i = 0; i < W; i++) Y[j * W + i] = (float) MAP.surface(MAP.minX() + i * STEP + 4, MAP.minZ() + j * STEP + 4); });
    }

    private static int cell(double x, double z) {
        int i = (int) Math.floor((x - MAP.minX()) / STEP), j = (int) Math.floor((z - MAP.minZ()) / STEP);
        return i < 0 || j < 0 || i >= W || j >= H ? -1 : j * W + i;
    }

    /** All water of at least that depth that hangs together with the wide sea (or the rim of the map, where rivers come from outside). */
    private static BitSet sea(double top, boolean rim) {
        BitSet seen = new BitSet();
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int c = 0; c < W * H; c++) {
            int i = c % W, j = c / W;
            if (Y[c] < top && (MAP.coast(MAP.minX() + i * STEP + 4, MAP.minZ() + j * STEP + 4) < -260 || rim && (i < 3 || j < 3 || i > W - 4 || j > H - 4))) { seen.set(c); q.add(c); }
        }
        while (!q.isEmpty()) {
            int c = q.poll(), i = c % W, j = c / W;
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                int a = i + dx, b = j + dz;
                if (a < 0 || b < 0 || a >= W || b >= H || seen.get(b * W + a) || Y[b * W + a] >= top) continue;
                seen.set(b * W + a);
                q.add(b * W + a);
            }
        }
        return seen;
    }

    @Test
    void everyRiverRunsIntoTheSea() {
        BitSet sea = sea(MareMap.SEA - 0.5, true), done = new BitSet();
        List<String> lost = new ArrayList<>();
        for (int c = 0; c < W * H; c++) {
            if (Y[c] >= MareMap.SEA - 0.5 || sea.get(c) || done.get(c)) continue;
            int x0 = W, x1 = 0, z0 = H, z1 = 0;
            ArrayDeque<Integer> q = new ArrayDeque<>(List.of(c));
            done.set(c);
            while (!q.isEmpty()) {
                int k = q.poll(), i = k % W, j = k / W;
                x0 = Math.min(x0, i); x1 = Math.max(x1, i); z0 = Math.min(z0, j); z1 = Math.max(z1, j);
                for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                    int a = i + dx, b = j + dz;
                    if (a < 0 || b < 0 || a >= W || b >= H || done.get(b * W + a) || sea.get(b * W + a) || Y[b * W + a] >= MareMap.SEA - 0.5) continue;
                    done.set(b * W + a);
                    q.add(b * W + a);
                }
            }
            int long_ = Math.max(x1 - x0, z1 - z0) * STEP, x = MAP.minX() + (x0 + x1) / 2 * STEP, z = MAP.minZ() + (z0 + z1) / 2 * STEP;
            if (long_ > 260 && MareLands.get().all.stream().filter(l -> l.is("lake")).noneMatch(l -> l.distance(x, z) < 330)) lost.add(long_ + " blocks at " + x + " " + z);
        }
        assertTrue(lost.isEmpty(), "water that goes nowhere: " + lost);
    }

    @Test
    void harboursOpenOnTheSea() {
        JsonObject places = JsonParser.parseReader(new InputStreamReader(MareMapTest.open("places.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        BitSet open = sea(59.8, false);
        int harbours = 0;
        for (var e : places.getAsJsonArray("wonders")) {
            JsonObject w = e.getAsJsonObject();
            int mouth = switch (w.get("town").getAsString()) { case "karthago" -> 74; case "peiraieus", "rhodos", "syrakusai" -> 55; case "ostia", "alexandreia" -> 57; default -> 0; };
            int x = w.get("x").getAsInt(), z = w.get("z").getAsInt(), reach = w.get("reach").getAsInt(), wet = 0, n = 0;
            double high = 0;
            for (int dz = -reach; dz <= reach; dz += 8) for (int dx = -reach; dx <= reach; dx += 8) {
                double y = MAP.surface(x + dx, z + dz);
                n++;
                if (y < MareMap.SEA - 0.5) wet++;
                high = Math.max(high, y);
            }
            for (var t : places.getAsJsonArray("towns")) {
                JsonObject o = t.getAsJsonObject();
                if (o.get("rank").getAsInt() == 1) assertTrue(Math.hypot(o.get("x").getAsInt() - x, o.get("z").getAsInt() - z) > reach + 80, w.get("town") + " lies on " + o.get("name"));
            }
            if (mouth == 0) { assertTrue(wet == 0, w.get("town") + ": its wonder stands in the water"); continue; }
            harbours++;
            assertTrue(wet < 0.4 * n && high < MareMap.SEA + 20, w.get("town") + ": wet " + wet + " of " + n + ", hills up to " + high);
            int[] f = FRONT[w.get("turns").getAsInt()];
            int way = -1;
            for (int s = 0; s <= 48 && way < 0; s += 8) if (MAP.surface(x + f[0] * (mouth + s), z + f[1] * (mouth + s)) < 60.5 && MAP.surface(x + f[0] * (mouth + s + 8), z + f[1] * (mouth + s + 8)) < 60) way = s;
            assertTrue(way >= 0, w.get("town") + ": its mouth is closed by land");
            for (int s = way + 24; s <= way + 200; s += 8) {
                int c = cell(x + f[0] * (mouth + s), z + f[1] * (mouth + s));
                assertTrue(c >= 0 && open.get(c), w.get("town") + ": " + s + " blocks before the harbour there is no open sea");
            }
        }
        assertTrue(harbours == 6);
    }
}
