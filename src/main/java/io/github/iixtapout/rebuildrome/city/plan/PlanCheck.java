package io.github.iixtapout.rebuildrome.city.plan;

import java.util.ArrayList;
import java.util.List;

/** Checks a plan against the rules a city has to keep, and measures how much earth it moves. */
public final class PlanCheck {
    /** Broken rules; empty = the plan is sound. */
    public final List<String> faults = new ArrayList<>();
    /** Lots, share of the walled ground that is built on, blocks of earth moved per lot, highest step beside a street or house. */
    public int lots, outside, gates, stepMax, cut, fill, terraces, quay, standing;
    public double used, perLot, siteEarth, siteWorst;

    /** So many columns of the lane may stand on an embankment in the water. */
    static final int QUAY = 60;

    public PlanCheck(CityMap survey, CityPlan p) {
        CityMap map = p.land(survey);
        StreetNet net = p.net;
        int start = net.at[p.cz * p.w + p.cx];
        boolean[] walk = net.walkable(start, p.sectionLevel);
        int lost = 0;
        for (int s = 0; s < net.count; s++) if (!walk[s] && !net.empty(s)) lost++;
        if (lost > 0) faults.add(lost + " of " + net.count + " street sections cannot be reached on foot");
        int area = 0, inside = 0, i = 0;
        for (Lot l : p.lots) {
            boolean market = i++ == 0;
            lots++;
            if (l.wish().site().outside()) outside++;
            else area += l.rect().sizeX() * l.rect().sizeZ();
            String name = l.wish().id() + " @" + l.rect().minX() + "," + l.rect().minZ();
            if (map.blocked(l.rect()) > 0) faults.add(name + " stands in water or on a building");
            for (Lot o : p.lots) if (o != l && o.rect().intersects(l.rect())) faults.add(name + " overlaps " + o.wish().id());
            int[] over = new int[1];
            CityPlan.each(l.rect(), p.w, p.d, c -> { if (p.streetKind[c] >= 0) over[0]++; });
            if (over[0] > 0) faults.add(name + " stands on " + over[0] + " columns of a street");
            double[] e = map.earthwork(l.rect(), l.level());
            siteEarth += e[0];
            siteWorst = Math.max(siteWorst, Math.max(e[1], e[2]));
            if (market) continue;
            int s = LevelSolver.section(map, net, l);
            if (s < 0) faults.add(name + ": no street at the entrance");
            else if (!walk[s]) faults.add(name + " cannot be reached");
            else if (p.sectionLevel[s] != l.level()) faults.add(name + ": entrance " + (l.level() - p.sectionLevel[s]) + " above the street");
        }
        siteEarth /= Math.max(1, lots);
        for (int z = 0; z < p.d; z++)
            for (int x = 0; x < p.w; x++) {
                int c = z * p.w + x;
                if (p.inside[c]) inside++;
                if (map.fixed[c] && p.graded[c] != CityPlan.NATURAL && standing++ == 0) faults.add("runs over something that stands already at " + x + "," + z + " (" + p.graded[c] + ")");
                int k = p.target[c] - map.g(x, z);
                if (p.graded[c] != CityPlan.WALL) { cut += Math.max(0, -k); fill += Math.max(0, k); }
                if (p.graded[c] == CityPlan.NATURAL || p.graded[c] == CityPlan.WALL) continue;
                for (int n = 0; n < 4; n++) {
                    int nx = x + Lot.DX[n], nz = z + Lot.DZ[n];
                    if (nx < 0 || nz < 0 || nx >= p.w || nz >= p.d || p.graded[nz * p.w + nx] == CityPlan.WALL || map.water[nz * p.w + nx]) continue;
                    int step = p.target[c] - p.target[nz * p.w + nx];
                    if (step >= 2) terraces++;
                    stepMax = Math.max(stepMax, step);
                }
                if (p.graded[c] == CityPlan.STREET && map.water[c]) {
                    if (++quay == QUAY) faults.add("streets run through the water");
                    if (p.target[c] <= map.waterTop[c]) faults.add("street under water at " + x + "," + z);
                }
            }
        used = area / (double) Math.max(1, inside);
        perLot = (cut + fill) / (double) Math.max(1, lots);
        gates = p.wall.gates().size();
        if (gates == 0) faults.add("no gate");
        for (WallPlan.Gate g : p.wall.gates()) if (!walk[net.at[g.z() * p.w + g.x()]]) faults.add("gate cannot be reached");
        wall(p);
    }

    /** Follows the wall piece by piece: the pieces must cover every column of its axis. */
    private void wall(CityPlan p) {
        if (p.wall.towers().isEmpty()) return;
        int open = 0;
        for (int z = 1; z < p.d - 1; z++)
            for (int x = 1; x < p.w - 1; x++) {
                int c = z * p.w + x;
                if (!p.inside[c]) continue;
                boolean edge = false;
                for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if (!p.inside[c + dz * p.w + dx]) edge = true;
                if (edge && p.graded[c] != CityPlan.WALL && p.streetKind[c] != Street.Kind.MAIN.ordinal()) open++;
            }
        if (open > 0) faults.add("wall open at " + open + " columns");
    }

    @Override public String toString() {
        return String.format(java.util.Locale.ROOT, "lots %d (%d outside), gates %d, used %.0f%%, earth/lot %.0f, site dev %.1f max %.0f, step max %d, terrace edges %d%s", lots, outside,
                gates, used * 100, perLot, siteEarth, siteWorst, stepMax, terraces, faults.isEmpty() ? "" : "  FAULTS " + faults.size() + ": " + faults.subList(0, Math.min(4, faults.size())));
    }
}
