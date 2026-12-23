package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The streets as a chain of cross-sections: all columns of a cross-section have the same height, a crossing is one
 * level square. So steps always run straight across a street and never through a crossing.
 */
final class StreetNet {
    final int w, d;
    /** Cross-section of every column, −1 = no street. */
    final int[] at;
    int count;
    /** Kind of the widest street a cross-section belongs to, and its columns. */
    final List<Street.Kind> kind = new ArrayList<>();
    final List<List<Integer>> cells = new ArrayList<>();
    /** Pairs of neighbouring cross-sections with the number of columns they share: {a, b, columns}. */
    int[][] links;
    int[][] around;

    /** @param level areas that are one level square whatever crosses them (gate passages) */
    StreetNet(CityMap map, List<Street> streets, List<Rect> level) {
        w = map.w;
        d = map.d;
        at = new int[w * d];
        Arrays.fill(at, -1);
        byte[] dir = new byte[w * d];                                // 1 = a street along x, 2 = along z
        int[] owner = new int[w * d];
        Arrays.fill(owner, -1);
        for (int s = 0; s < streets.size(); s++) {
            Street st = streets.get(s);
            int n = s;
            CityPlan.each(st.rect(), w, d, i -> {
                if (map.fixed[i]) return;                            // what stands already stays; the street leads past it
                dir[i] |= (byte) (st.alongX() ? 1 : 2); if (owner[i] < 0) owner[i] = n; });
        }
        for (Rect r : level) {
            int id = add(Street.Kind.MAIN);
            CityPlan.each(r, w, d, i -> { if (owner[i] >= 0) put(i, id); });
        }
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int s = 0; s < w * d; s++) {                            // crossings
            if (dir[s] != 3 || at[s] >= 0) continue;
            int id = add(streets.get(owner[s]).kind());
            put(s, id);
            q.add(s);
            while (!q.isEmpty()) {
                int i = q.poll(), x = i % w, z = i / w;
                for (int k = 0; k < 4; k++) {
                    int nx = x + Lot.DX[k], nz = z + Lot.DZ[k];
                    if (nx < 0 || nz < 0 || nx >= w || nz >= d) continue;
                    int j = nz * w + nx;
                    if (dir[j] == 3 && at[j] < 0) { put(j, id); q.add(j); }
                }
            }
        }
        Map<Long, Integer> section = new HashMap<>();
        for (int i = 0; i < w * d; i++) {
            if (owner[i] < 0 || at[i] >= 0) continue;
            Street st = streets.get(owner[i]);
            long key = ((long) owner[i] << 32) | (st.alongX() ? i % w : i / w);
            Integer id = section.get(key);
            if (id == null) section.put(key, id = add(st.kind()));
            put(i, id);
        }
        link();
    }

    private int add(Street.Kind k) {
        kind.add(k);
        cells.add(new ArrayList<>());
        return count++;
    }

    private void put(int cell, int id) {
        at[cell] = id;
        cells.get(id).add(cell);
    }

    /** Adds a winding path (columns in walking order, each neighbouring the last), {@code half} wide to both sides. */
    void path(List<int[]> line, int half, boolean[] water) {
        int first = count;
        for (int k = 0; k < line.size(); k++) add(Street.Kind.OUTSIDE);
        for (int r = 0; r <= half; r++)
            for (int k = 0; k < line.size(); k++) {
                int x = line.get(k)[0], z = line.get(k)[1];
                for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r || x + dx < 0 || z + dz < 0 || x + dx >= w || z + dz >= d) continue;
                    if (at[(z + dz) * w + x + dx] < 0 && !water[(z + dz) * w + x + dx]) put((z + dz) * w + x + dx, first + k);
                }
            }
        link();
    }

    private void link() {
        Map<Long, Integer> n = new HashMap<>();
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int a = at[z * w + x];
                if (a < 0) continue;
                if (x + 1 < w) count(n, a, at[z * w + x + 1]);
                if (z + 1 < d) count(n, a, at[(z + 1) * w + x]);
            }
        links = new int[n.size()][];
        int k = 0;
        for (var e : n.entrySet()) links[k++] = new int[]{(int) (e.getKey() >> 32), (int) (long) e.getKey(), e.getValue()};
        Arrays.sort(links, (p, q) -> p[0] != q[0] ? p[0] - q[0] : p[1] - q[1]);
        int[] deg = new int[count];
        for (int[] l : links) { deg[l[0]]++; deg[l[1]]++; }
        around = new int[count][];
        for (int i = 0; i < count; i++) around[i] = new int[deg[i]];
        Arrays.fill(deg, 0);
        for (int[] l : links) { around[l[0]][deg[l[0]]++] = l[1]; around[l[1]][deg[l[1]]++] = l[0]; }
    }

    private static void count(Map<Long, Integer> n, int a, int b) {
        if (b < 0 || a == b) return;
        n.merge(((long) Math.min(a, b) << 32) | Math.max(a, b), 1, Integer::sum);
    }

    int[] around(int section) { return around[section]; }

    /** Ids whose columns all belong to other streets already (start of a path that branches off) are empty. */
    boolean empty(int section) { return cells.get(section).isEmpty(); }

    /** Cross-sections reachable on foot from {@code start} when neighbours differ by at most one block. */
    boolean[] walkable(int start, int[] level) { return walk(start, level); }

    /** For every section the next one on the shortest way to a street of this kind (−1 there and where no way leads). */
    int[] towards(Street.Kind goal) {
        int[] next = new int[count];
        Arrays.fill(next, -1);
        boolean[] seen = new boolean[count];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int s = 0; s < count; s++) if (kind.get(s) == goal) { seen[s] = true; q.add(s); }
        while (!q.isEmpty()) {
            int s = q.poll();
            for (int o : around[s]) if (!seen[o]) { seen[o] = true; next[o] = s; q.add(o); }
        }
        return next;
    }

    private boolean[] walk(int start, int[] level) {
        boolean[] seen = new boolean[count];
        ArrayDeque<Integer> q = new ArrayDeque<>(List.of(start));
        seen[start] = true;
        while (!q.isEmpty()) {
            int i = q.poll();
            for (int j : around[i]) if (!seen[j] && Math.abs(level[i] - level[j]) <= 1) { seen[j] = true; q.add(j); }
        }
        return seen;
    }
}
