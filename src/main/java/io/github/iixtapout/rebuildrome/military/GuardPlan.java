package io.github.iixtapout.rebuildrome.military;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.plan.SettlementPlan;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a settlement's garrison stands and walks, in plan grid coordinates (pure logic, unit-tested).
 * <ul>
 *   <li><b>gates</b>: the outer ends of the main streets – one per direction (N, E, S, W) where the street reaches the edge;</li>
 *   <li><b>gate posts</b>: two per gate, left and right of the street, a few blocks inside the settlement;</li>
 *   <li><b>plaza posts</b>: the four corners of the agora/forum, one block inside;</li>
 *   <li><b>plaza round</b>: a walk around the plaza edge;</li>
 *   <li><b>street round</b>: plaza edge → gate → next plaza edge → gate … (walks every main street).</li>
 *   <li><b>palace posts</b>: beside the doors of a king's palace, for his elite; empty in ordinary towns.</li>
 * </ul>
 */
public record GuardPlan(List<int[]> gates, List<int[]> gatePosts, List<int[]> plazaPosts, List<int[]> plazaRound,
                        List<int[]> streetRound, List<int[]> palacePosts) {

    public GuardPlan(List<int[]> gates, List<int[]> gatePosts, List<int[]> plazaPosts, List<int[]> plazaRound, List<int[]> streetRound) {
        this(gates, gatePosts, plazaPosts, plazaRound, streetRound, List.of());
    }

    /** A main-street end counts as a gate only this far beyond the plaza edge (shorter stubs are no real entrance). */
    static final int MIN_GATE_DISTANCE = 10;
    /** Gate guards stand this many blocks inside the street end. */
    static final int INSIDE = 3;

    public static GuardPlan of(SettlementPlan plan) {
        Rect pz = plan.plaza();
        int cx = plan.centerX(), cz = plan.centerZ();
        int[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        List<int[]> gates = new ArrayList<>();
        List<int[]> gatePosts = new ArrayList<>();
        for (int[] d : dirs) {
            int x = cx, z = cz, lastX = -1, lastZ = -1, steps = 0;
            // the street runs on beyond the gate to the overland road: the guards stand at the gate
            while (steps++ <= io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS
                    && x >= 0 && z >= 0 && x < plan.width() && z < plan.depth()) {
                if (plan.isRoad(x, z)) { lastX = x; lastZ = z; }
                else if (!pz.contains(x, z)) break;
                x += d[0];
                z += d[1];
            }
            if (lastX < 0) continue;
            int beyond = Math.max(Math.abs(lastX - cx) - (pz.sizeX() / 2), Math.abs(lastZ - cz) - (pz.sizeZ() / 2));
            if (beyond >= MIN_GATE_DISTANCE) {
                gates.add(new int[]{lastX, lastZ});
                int side = 2; // main street is 3 wide → ±2 is just beside it
                int inX = lastX - d[0] * INSIDE, inZ = lastZ - d[1] * INSIDE;
                gatePosts.add(new int[]{inX + d[1] * side, inZ + d[0] * side});
                gatePosts.add(new int[]{inX - d[1] * side, inZ - d[0] * side});
            }
        }
        // streets that end inside the ring (cliff outside) are no entrances, if there are real ones
        int ring = io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS;
        if (gates.stream().anyMatch(g -> Math.max(Math.abs(g[0] - cx), Math.abs(g[1] - cz)) >= ring))
            for (int i = gates.size() - 1; i >= 0; i--)
                if (Math.max(Math.abs(gates.get(i)[0] - cx), Math.abs(gates.get(i)[1] - cz)) < ring) {
                    gates.remove(i);
                    gatePosts.remove(2 * i + 1);
                    gatePosts.remove(2 * i);
                }
        List<int[]> posts = List.of(
                new int[]{pz.minX() + 1, pz.minZ() + 1}, new int[]{pz.maxX() - 1, pz.minZ() + 1},
                new int[]{pz.maxX() - 1, pz.maxZ() - 1}, new int[]{pz.minX() + 1, pz.maxZ() - 1});
        List<int[]> plazaRound = List.of(
                new int[]{cx, pz.minZ() + 1}, posts.get(1), new int[]{pz.maxX() - 1, cz}, posts.get(2),
                new int[]{cx, pz.maxZ() - 1}, posts.get(3), new int[]{pz.minX() + 1, cz}, posts.get(0));
        // street round: plaza edge → gate for every gate (never the plaza centre: fountains, lamps or stones stand there)
        List<int[]> streetRound = new ArrayList<>();
        for (int[] g : gates) {
            int sx = Integer.signum(g[0] - cx), sz = Integer.signum(g[1] - cz);
            streetRound.add(new int[]{cx + sx * (pz.sizeX() / 2 + 1), cz + sz * (pz.sizeZ() / 2 + 1)});
            // turn round inside the gate (the gatehouse roof would count as the surface there)
            boolean gatehouse = Math.max(Math.abs(g[0] - cx), Math.abs(g[1] - cz)) >= ring;
            streetRound.add(gatehouse ? new int[]{g[0] - sx * 5, g[1] - sz * 5} : g);
        }
        return new GuardPlan(List.copyOf(gates), List.copyOf(gatePosts), posts, plazaRound, List.copyOf(streetRound));
    }
}
