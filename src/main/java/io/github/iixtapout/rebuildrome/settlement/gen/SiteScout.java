package io.github.iixtapout.rebuildrome.settlement.gen;

import io.github.iixtapout.rebuildrome.road.RoadRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Where in its cell a village could stand: a dozen places are compared by the numbers of the world generator (nothing is loaded), the
 * most even dry ones come first. With mountains as high as ours a single place picked by lot lies on a cliff more often than not.
 */
public final class SiteScout {
    private SiteScout() {}

    private static final int PLACES = 14, STEP = 20, REACH = 2;
    /** Water in the middle, or more than a third of the site under water: no village. */
    static final double NO = 1000;

    /** Places {x, z} of a cell, the best first; places without a chance are left out. */
    public static List<int[]> places(int cx, int cz, int spacing, long worldSeed, RoadRules.Terrain land) {
        Random rnd = new Random(worldSeed ^ SettlementCells.key(cx, cz) * 0x9E3779B97F4A7C15L);
        int border = Math.min(spacing / 4, 160), range = Math.max(1, spacing - 2 * border);
        List<int[]> at = new ArrayList<>();
        at.add(SettlementCells.candidate(cx, cz, spacing, worldSeed));
        while (at.size() < PLACES) at.add(new int[]{cx * spacing + border + rnd.nextInt(range), cz * spacing + border + rnd.nextInt(range)});
        double[] score = new double[PLACES];
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < PLACES; i++) {
            score[i] = score(land, at.get(i)[0], at.get(i)[1]);
            if (score[i] < NO) order.add(i);
        }
        order.sort(Comparator.comparingDouble(i -> score[i]));
        return order.stream().map(at::get).toList();
    }

    /** Mean rise between neighbouring points of the site in blocks, water counts as a steep slope. */
    public static double score(RoadRules.Terrain land, int x, int z) {
        int n = 2 * REACH + 1, wet = 0;
        int[][] h = new int[n][n];
        for (int b = 0; b < n; b++)
            for (int a = 0; a < n; a++) {
                int px = x + (a - REACH) * STEP, pz = z + (b - REACH) * STEP;
                h[b][a] = land.roughGround(px, pz);
                if (land.roughWater(px, pz) > h[b][a]) {
                    if (a == REACH && b == REACH) return NO;
                    wet++;
                }
            }
        if (wet * 3 > n * n) return NO;
        double sum = 0;
        for (int b = 0; b < n; b++)
            for (int a = 0; a < n; a++) {
                if (a + 1 < n) sum += Math.abs(h[b][a + 1] - h[b][a]);
                if (b + 1 < n) sum += Math.abs(h[b + 1][a] - h[b][a]);
            }
        return sum / (2 * n * (n - 1)) + wet * 0.5;
    }
}
