package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the city planner has to know about a building, measured from its blueprints: the ground it covers over all levels,
 * where its anchor (hut block) sits, how high that is above the ground outside, and where one walks out of it.
 *
 * @param sizeX   footprint over all levels, unrotated
 * @param anchorX position of the anchor inside that footprint
 * @param lift    how many blocks the anchor lies above the top ground block outside
 * @param side    side of the entrance (0 north, 1 east, 2 south, 3 west), {@code door} its position along that side
 * @param hut     id of the hut block at the anchor, or null for a decoration
 */
public record BuildingShape(int sizeX, int sizeZ, int anchorX, int anchorZ, int lift, int side, int door, String hut) {

    /** @param levels the building's blueprints, lowest level first; {@code south} = the entrance is known to face south, in line with the anchor */
    public static BuildingShape measure(List<Blueprint> levels, boolean south) {
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (Blueprint b : levels) {
            int[] a = b.anchor();
            x0 = Math.min(x0, -a[0]);
            z0 = Math.min(z0, -a[2]);
            x1 = Math.max(x1, b.sizeX() - 1 - a[0]);
            z1 = Math.max(z1, b.sizeZ() - 1 - a[2]);
        }
        Blueprint first = levels.getFirst();
        int[] a = first.anchor();
        int ground = groundLevel(first);
        String id = first.blockId(a[0], a[1], a[2]);
        // the way out, by majority over the levels; a building without one gets the side its anchor is nearest to
        int side = 2, door = 0;
        if (!south) {
            int[] votes = new int[4];
            int[][] exits = new int[4][];
            for (int l = levels.size() - 1; l >= 0; l--) {
                int[] e = exit(levels.get(l));
                if (e == null) continue;
                votes[e[2]] += 2;
                if (exits[e[2]] == null) exits[e[2]] = new int[]{e[0] - levels.get(l).anchor()[0], e[1] - levels.get(l).anchor()[2]};
            }
            int[] near = {-z0, x1, z1, -x0};
            int best = -1;
            for (int s = 0; s < 4; s++) if (votes[s] > 0 && (best < 0 || votes[s] > votes[best])) best = s;
            if (best < 0) {
                best = 0;
                for (int s = 1; s < 4; s++) if (near[s] < near[best]) best = s;
                exits[best] = new int[]{0, 0};
            }
            side = best;
            door = side % 2 == 0 ? exits[best][0] - x0 : exits[best][1] - z0;
        } else door = -x0;
        int length = side % 2 == 0 ? x1 - x0 : z1 - z0;
        return new BuildingShape(x1 - x0 + 1, z1 - z0 + 1, -x0, -z0, a[1] - ground, side, Math.max(1, Math.min(length - 1, door)),
                id.startsWith("minecolonies:blockhut") ? id : null);
    }

    /** Layer of the ground outside: what most columns along the edge of the first level end with. */
    static int groundLevel(Blueprint b) {
        Map<Integer, Integer> n = new HashMap<>();
        for (int z = 0; z < b.sizeZ(); z++)
            for (int x = 0; x < b.sizeX(); x++) {
                if (x > 0 && z > 0 && x < b.sizeX() - 1 && z < b.sizeZ() - 1) continue;
                for (int y = 0; y < Math.min(b.anchor()[1], b.sizeY() - 2); y++)              // the hut never lies below the ground
                    if (!low(b, x, y, z) && low(b, x, y + 1, z) && low(b, x, y + 2, z)) { n.merge(y, 1, Integer::sum); break; }
            }
        int best = Math.max(0, b.anchor()[1] - 1), most = 0;
        for (var e : n.entrySet()) if (e.getValue() > most) { most = e.getValue(); best = e.getKey(); }
        return best;
    }

    /** Shortest way on foot from the anchor out of the footprint: {x, z, side}, or null. */
    static int[] exit(Blueprint b) {
        int[] a = b.anchor();
        int sx = b.sizeX(), sy = b.sizeY(), sz = b.sizeZ();
        boolean[] seen = new boolean[sx * sy * sz];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int dy = 1; dy >= -2; dy--)
            for (int dz = -2; dz <= 2; dz++)
                for (int dx = -2; dx <= 2; dx++) visit(b, seen, q, a[0] + dx, a[1] + dy, a[2] + dz);
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int x = c[0], y = c[1], z = c[2];
            if (z == 0) return new int[]{x, z, 0};
            if (x == sx - 1) return new int[]{x, z, 1};
            if (z == sz - 1) return new int[]{x, z, 2};
            if (x == 0) return new int[]{x, z, 3};
            for (int k = 0; k < 4; k++)
                for (int dy = 1; dy >= -3; dy--)
                    if (visit(b, seen, q, x + (k == 0 ? 1 : k == 1 ? -1 : 0), y + dy, z + (k == 2 ? 1 : k == 3 ? -1 : 0))) break;
        }
        return null;
    }

    private static boolean visit(Blueprint b, boolean[] seen, ArrayDeque<int[]> q, int x, int y, int z) {
        if (x < 0 || y < 1 || z < 0 || x >= b.sizeX() || y >= b.sizeY() - 1 || z >= b.sizeZ()) return false;
        if (!open(b, x, y, z) || !open(b, x, y + 1, z) || open(b, x, y - 1, z)) return false;
        int i = (y * b.sizeZ() + z) * b.sizeX() + x;
        if (seen[i]) return true;
        seen[i] = true;
        q.add(new int[]{x, y, z});
        return true;
    }

    private static final java.util.regex.Pattern OPEN = java.util.regex.Pattern.compile(
            "air$|(?<!trap)door$|carpet|torch|lantern|grass$|fern|vine|sign|banner|button|pressure_plate|lever|rail$|sapling|structurize:block(fluid)?substitution"
                    + "|flower|tulip|poppy|dandelion|daisy|bluet|allium|orchid|cornflower|petals|fence_gate|light$|candle|snow$|structure_void");

    /** Nothing that could be the ground: air, plants, hedges and fences. */
    private static boolean low(Blueprint b, int x, int y, int z) {
        String id = b.blockId(x, y, z);
        return open(b, x, y, z) || id.endsWith("leaves") || id.endsWith("fence") || id.endsWith("_wall") || id.endsWith("_log");
    }

    /** Can one walk through this block? Substitution markers stand for what the world has there: air above the ground. */
    private static boolean open(Blueprint b, int x, int y, int z) {
        String id = b.blockId(x, y, z);
        return OPEN.matcher(id).find() && !id.endsWith("trapdoor") && !id.endsWith("grass_block");
    }
}
