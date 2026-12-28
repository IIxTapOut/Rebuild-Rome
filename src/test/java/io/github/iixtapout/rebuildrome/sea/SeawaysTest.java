package io.github.iixtapout.rebuildrome.sea;

import io.github.iixtapout.rebuildrome.road.BridgeRules;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeawaysTest {
    /** Length of a day on the water after which everything repeats. */
    private static final int ROUND = 144000;

    @Test
    void everyTrackHasShipsAndPlaces() {
        assertTrue(Seaways.tracks().size() > 100, "tracks: " + Seaways.tracks().size());
        assertEquals(6, Seaways.harbours().size());
        for (Seaways.Track t : Seaways.tracks()) {
            assertTrue(t.ships.length > 0 && t.hull != null, t.name);
            assertEquals(0, ROUND % t.period(), t.name + " is back at the beginning when the others are");
            if (!t.kind.equals("sea")) assertTrue(t.hull.outline().length > 2, t.name + ": how high is a " + t.hull.name() + "?");
        }
        for (String id : List.of("ostia", "alexandreia", "syrakusai", "karthago", "peiraieus", "rhodos"))
            assertTrue(Seaways.tracks().stream().anyMatch(t -> t.kind.equals("sea") && t.calls.stream().anyMatch(c -> c.kind().equals("port") && c.place().equals(id))), "no ship calls at " + id);
    }

    @Test
    void shipsMoveSmoothlyAndLieStillAtTheQuay() {
        for (Seaways.Track t : Seaways.tracks()) {
            Seaways.Pose was = t.pose(0, 0, List.of());
            double fast = 0, turn = 0;
            for (int k = 1; k <= t.period(); k++) {
                Seaways.Pose p = t.pose(0, k, List.of());
                fast = Math.max(fast, Math.hypot(p.x() - was.x(), p.z() - was.z()));
                turn = Math.max(turn, Math.abs(((p.yaw() - was.yaw()) % 360 + 540) % 360 - 180));
                was = p;
            }
            assertTrue(fast < 0.55, t.name + " leaps " + fast);
            assertTrue(turn < (t.hull.length() > 20 ? 1.2 : 3), t.name + " whirls round " + turn);
            for (Seaways.Call c : t.calls) if (!c.kind().equals("road")) {
                Seaways.Pose a = t.pose(0, c.from() + 60 - t.ships[0], List.of()), b = t.pose(0, c.to() - 60 - t.ships[0], List.of());
                assertTrue(Math.hypot(a.x() - b.x(), a.z() - b.z()) < 0.3, t.name + " drifts at " + c.place());
            }
        }
    }

    private record Box(String name, double x, double z, double ux, double uz, double l, double b) {}

    /** Blocks between two hulls; negative = they are in one another. */
    private static double gap(Box a, Box b) {
        double best = -1e9, dx = b.x - a.x, dz = b.z - a.z;
        double[][] axes = {{a.ux, a.uz}, {-a.uz, a.ux}, {b.ux, b.uz}, {-b.uz, b.ux}};
        for (double[] n : axes) {
            double ra = a.l * Math.abs(n[0] * a.ux + n[1] * a.uz) + a.b * Math.abs(-n[0] * a.uz + n[1] * a.ux), rb = b.l * Math.abs(n[0] * b.ux + n[1] * b.uz) + b.b * Math.abs(-n[0] * b.uz + n[1] * b.ux);
            best = Math.max(best, Math.abs(n[0] * dx + n[1] * dz) - ra - rb);
        }
        return best;
    }

    @Test
    void noShipRunsIntoAnother() {
        List<Box> lying = new ArrayList<>();
        for (Seaways.Moored m : Seaways.moored()) lying.add(box("moored at " + m.harbour(), m.x(), m.z(), m.yaw(), m.hull()));
        for (int time = 0; time < ROUND; time += 20) {
            Map<Long, List<Box>> near = new HashMap<>();
            for (Box b : lying) near.computeIfAbsent(cell(b.x, b.z), k -> new ArrayList<>()).add(b);
            for (Seaways.Track t : Seaways.tracks()) for (int k = 0; k < t.ships.length; k++) {
                Seaways.Pose p = t.pose(k, time, List.of());
                Box b = box(t.name + " " + k, p.x(), p.z(), p.yaw(), t.hull);
                for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (Box o : near.getOrDefault(cell(b.x + 40 * i, b.z + 40 * j), List.of()))
                    assertTrue(gap(b, o) > 0.3, b.name + " and " + o.name + " touch at " + time + ", " + (int) b.x + " " + (int) b.z);
                near.computeIfAbsent(cell(b.x, b.z), q -> new ArrayList<>()).add(b);
            }
        }
    }

    private static long cell(double x, double z) { return Math.floorDiv((long) Math.floor(x), 40) * 1000003L + Math.floorDiv((long) Math.floor(z), 40); }

    private static Box box(String name, double x, double z, float yaw, Seaways.Hull h) {
        double a = Math.toRadians(yaw);
        return new Box(name, x, z, -Math.sin(a), Math.cos(a), h.length() / 2, h.beam() / 2);
    }

    /** Whatever a road builds: every boat finds room between the piers and below the arch. */
    @Test
    void everyBoatPassesUnderEveryBridge() {
        for (int length = 12; length <= 104; length++) {
            List<double[]> all = new ArrayList<>();
            for (String s : List.of("scapha", "monoxyl", "papyrus", "prahm")) all.add(Seaways.hull(s).outline());
            if (length >= 20) all.add(Seaways.hull("baris").outline());            // the barges of the Nile have wide water below them
            for (double wanted : new double[]{0, length * 0.3, length * 0.5, length * 0.62, length}) {                                   // the opening lies where the boats come along
                double mid = BridgeRules.opening(length, wanted);
                int lift = BridgeRules.lift(length, mid, all);
                for (double[] o : all) assertTrue(BridgeRules.lane(new BridgeRules.Span(0, length - 1, 62, true, lift, mid), o) >= 0, "bridge of " + length + ", opening at " + mid + ", lift " + lift + ", boat " + o.length * 0.5 + " wide");
            }
        }
    }

    /** A boat is led square through the opening, also when its way crosses the bridge aslant and far from the middle. */
    @Test
    void boatsKeepClearOfThePiers() {
        int seen = 0;
        for (Seaways.Track t : Seaways.tracks()) {
            if (!t.kind.equals("river")) continue;
            for (double part : new double[]{0.13, 0.37, 0.61, 0.88}) for (double slant : new double[]{-35, -20, 0, 20, 35}) {
                double at = t.length() * part;
                int k = 0;
                while (t.along(k + 1) < at && k < t.n - 2) k++;
                double vx = t.x(k + 1) - t.x(k), vz = t.z(k + 1) - t.z(k), v = Math.hypot(vx, vz);
                if (v < 0.5 || t.rests(k, t.hull.length() + 30)) continue;
                int far = (int) (26 / v);
                double before = Math.atan2(t.z(k) - t.z(k - far), t.x(k) - t.x(k - far)), after = Math.atan2(t.z(k + far) - t.z(k), t.x(k + far) - t.x(k));
                if (Math.cos(before - after) < 0.8) continue;                           // nobody builds a bridge into a sharp bend
                double a = Math.atan2(vz, vx) + Math.toRadians(slant), nx = Math.cos(a), nz = Math.sin(a), by = slant * 0.3, mx = t.x(k) - nz * by, mz = t.z(k) + nx * by;
                List<Seaways.Shift> shift = List.of(new Seaways.Shift(t.along(k), mx, mz, nx, nz, Math.abs(by)));
                double hour = k * (t.period() / (double) t.n) - t.ships[0];
                float yaw = t.pose(0, hour, shift).yaw();
                for (double q = hour - 400; q <= hour + 400; q += 5) {
                    Seaways.Pose p = t.pose(0, q, shift);
                    double b = Math.toRadians(p.yaw()), fx = -Math.sin(b), fz = Math.cos(b);
                    for (double along = -t.hull.length() / 2; along <= t.hull.length() / 2; along += 0.5) for (int side = -1; side <= 1; side += 2) {
                        double x = p.x() + fx * along - fz * side * t.hull.beam() / 2 - mx, z = p.z() + fz * along + fx * side * t.hull.beam() / 2 - mz;
                        if (Math.abs(x * nx + z * nz) > 4.5 || Math.abs(-x * nz + z * nx) > 14) continue;       // not under the deck, or where the river comes back
                        assertTrue(Math.abs(-x * nz + z * nx) < t.hull.beam() / 2 + 0.35, t.name + " swerves under the bridge, slant " + slant + ": " + Math.abs(-x * nz + z * nx) + " at " + (int) mx + " " + (int) mz + ", " + (q - hour) * v / 40 + " blocks past it");
                        seen++;
                    }
                    assertFalse(Double.isNaN(p.yaw()));
                }
                assertEquals(0, Math.abs(((yaw - Math.toDegrees(Math.atan2(-nx, nz))) % 360 + 540) % 360 - 180), 2, t.name + " lies square to the bridge");
            }
        }
        assertTrue(seen > 1000);
    }
}
