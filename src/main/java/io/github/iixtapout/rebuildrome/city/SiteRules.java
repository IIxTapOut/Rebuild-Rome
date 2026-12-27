package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.road.RoadRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What makes a good place for a town, and the search for one. Pure apart from the land. */
public final class SiteRules {
    private SiteRules() {}

    /** How far the search goes, and how fine. */
    private static final int REACH = 720, STEP = 48, FINE = 16;

    /** @param span height between the lowest and the highest parts, the extremes left out; {@code wet} share of water; {@code middle} the crossing itself lies in water */
    public record Land(int span, double wet, boolean middle, double steep) {
        /** 0 even, 1 rolling, 2 hilly, 3 steep, 4 too much water. */
        public int grade() { return middle || wet > 0.3 ? 4 : span <= 9 && steep < 1.6 ? 0 : span <= 17 && steep < 2.6 ? 1 : span <= 27 ? 2 : 3; }

        /** Less is better. */
        double cost() { return (middle ? 500 : 0) + span + 6 * steep + 90 * wet; }
    }

    /** @param steps samples from the middle to the edge */
    public static Land look(RoadRules.Terrain land, int x, int z, int radius, int steps) {
        List<Integer> h = new ArrayList<>();
        int wet = 0, n = 0, pairs = 0;
        double rise = 0;
        int[][] at = new int[2 * steps + 1][2 * steps + 1];
        for (int b = -steps; b <= steps; b++) for (int a = -steps; a <= steps; a++) {
            at[b + steps][a + steps] = Integer.MIN_VALUE;
            if (Math.hypot(a, b) > steps + 0.3) continue;
            int px = x + a * radius / steps, pz = z + b * radius / steps, g = land.roughGround(px, pz);
            n++;
            if (land.roughWater(px, pz) > g) { wet++; continue; }
            h.add(g);
            at[b + steps][a + steps] = g;
        }
        for (int b = 0; b <= 2 * steps; b++) for (int a = 0; a <= 2 * steps; a++) for (int[] d : new int[][]{{1, 0}, {0, 1}}) {
            if (b + d[1] > 2 * steps || a + d[0] > 2 * steps || at[b][a] == Integer.MIN_VALUE || at[b + d[1]][a + d[0]] == Integer.MIN_VALUE) continue;
            rise += Math.abs(at[b][a] - at[b + d[1]][a + d[0]]) * 10.0 * steps / radius;          // blocks per ten blocks
            pairs++;
        }
        boolean middle = land.roughWater(x, z) > land.roughGround(x, z);
        if (h.size() < n / 3) return new Land(99, wet / (double) n, middle, 9);
        h.sort(null);
        return new Land(h.get(h.size() - 1 - h.size() / 12) - h.get(h.size() / 12), wet / (double) n, middle, rise / Math.max(1, pairs));
    }

    /** The best place within reach, or null if everything is worse than here; with {@code away} it has to be another place. Pure apart from the land. */
    static int[] best(RoadRules.Terrain land, int x0, int z0, int radius, List<int[]> others, boolean away) {
        record Place(int x, int z, double cost) {}
        double here = look(land, x0, z0, radius, 4).cost();
        List<Place> l = new ArrayList<>();
        for (int dz = -REACH; dz <= REACH; dz += STEP) for (int dx = -REACH; dx <= REACH; dx += STEP) {
            double way = Math.hypot(dx, dz);
            if (way > REACH || taken(others, x0 + dx, z0 + dz)) continue;
            l.add(new Place(x0 + dx, z0 + dz, look(land, x0 + dx, z0 + dz, radius, 3).cost() + way / 80));
        }
        l.sort(Comparator.comparingDouble(Place::cost));
        Place best = null;
        for (Place c : l.subList(0, Math.min(8, l.size()))) for (int b = -FINE; b <= FINE; b += FINE) for (int a = -FINE; a <= FINE; a += FINE) {       // the crossing itself on even ground
            int x = c.x + a, z = c.z + b;
            double cost = look(land, x, z, radius, 6).cost() + 1.5 * look(land, x, z, 28, 2).span() + Math.hypot(x - x0, z - z0) / 80;
            if (best == null || cost < best.cost) best = new Place(x, z, cost);
        }
        return best == null || !away && look(land, best.x, best.z, radius, 6).cost() > here - 2 ? null : new int[]{best.x, land.roughGround(best.x, best.z) + 1, best.z};
    }

    static boolean taken(List<int[]> others, int x, int z) {
        for (int[] o : others) if (Math.hypot(o[0] - x, o[1] - z) < o[2]) return true;
        return false;
    }
}
