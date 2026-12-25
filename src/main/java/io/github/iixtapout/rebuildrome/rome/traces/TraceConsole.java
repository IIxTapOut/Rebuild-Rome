package io.github.iixtapout.rebuildrome.rome.traces;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.city.Avenue;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.rome.traces.TraceRules.Work;
import io.github.iixtapout.rebuildrome.rome.traces.TraceState.Trace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.List;

/** Doors for tests and the test console. */
public final class TraceConsole {
    private TraceConsole() {}

    private static CityState.City city(ServerLevel level) { return CityState.get(level).of(CapitalService.rome(level).settlement); }

    public static List<Integer> places(ServerLevel level) { return List.copyOf(TraceService.places(city(level)).keySet()); }

    /** Middle of a place on the ground. */
    public static BlockPos ground(ServerLevel level, int at) {
        CityState.City c = city(level);
        Avenue.Item i = TraceService.places(c).get(at).item();
        return new BlockPos(c.x0 + i.x(), i.level(), c.z0 + i.z());
    }

    /**
     * {@code here <work>}: the nearest free place gets it, the masons are done at once; {@code arch}; {@code trophy <people>}; {@code see <n> [far] [up]}: in front
     * of the n-th monument; {@code seearch <n>}; {@code clear}.
     */
    public static boolean run(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        TraceState st = TraceState.get(level);
        CityState.City c = city(level);
        switch (a[0]) {
            case "here" -> {
                Work w = Work.of(a[1]);
                Integer at = TraceService.places(c).entrySet().stream().filter(e -> st.at(e.getKey()) == null && w.room <= e.getValue().room()).map(java.util.Map.Entry::getKey)
                        .min(Comparator.comparingDouble(k -> ground(level, k).distSqr(p.blockPosition()))).orElse(null);
                if (at == null || !TraceService.act(p, new String[]{"trace", "set", "" + at, a[1]})) return false;
                st.at(at).ready = 0;
            }
            case "arch" -> TraceService.triumph(p);
            case "trophy" -> TraceService.conquered(p, "rebuildrome:" + a[1]);
            case "see" -> {
                Trace t = st.traces.get(Integer.parseInt(a[1]));
                double far = a.length > 2 ? Double.parseDouble(a[2]) : 8, up = a.length > 3 ? Double.parseDouble(a[3]) : 1, side = a.length > 4 ? Double.parseDouble(a[4]) : 0;
                Direction d = Direction.SOUTH;
                for (int k = 0; k < t.turns; k++) d = d.getClockWise();
                look(p, ground(level, t.at).getCenter(), d, far, up, side);
            }
            case "seearch" -> {
                var h = c.plan.arches.get(Integer.parseInt(a[1]));
                double far = a.length > 2 ? Double.parseDouble(a[2]) : 16, up = a.length > 3 ? Double.parseDouble(a[3]) : 4;
                Direction d = Direction.getNearest(io.github.iixtapout.rebuildrome.city.plan.Lot.DX[h.side()], 0, io.github.iixtapout.rebuildrome.city.plan.Lot.DZ[h.side()]);
                look(p, new BlockPos(c.x0 + h.x(), h.level() + 10, c.z0 + h.z()).getCenter(), d, far, up - 10, 0);
            }
            case "capitol" -> {
                var v = io.github.iixtapout.rebuildrome.rome.life.Venue.of(level, io.github.iixtapout.rebuildrome.rome.life.Venue.CAPITOL);
                boolean right = a.length > 1 && a[1].equals("right");
                var at = v.at(right ? 38 : 11, 14, a.length > 2 ? Double.parseDouble(a[2]) : 41);
                p.stopRiding();
                p.teleportTo(level, at.x, at.y, at.z, v.yaw(right ? -90 : 90), 5);
            }
            case "clear" -> { st.traces.clear(); st.honours.clear(); st.trophies.clear(); st.setDirty(); }
            default -> { return false; }
        }
        return true;
    }

    private static void look(ServerPlayer p, net.minecraft.world.phys.Vec3 at, Direction d, double far, double up, double side) {
        Direction s = d.getClockWise();
        double x = at.x + d.getStepX() * far + s.getStepX() * side, z = at.z + d.getStepZ() * far + s.getStepZ() * side, y = at.y + up;
        p.stopRiding();
        p.teleportTo(p.server.overworld(), x, y, z, (float) Math.toDegrees(Math.atan2(-(at.x - x), at.z - z)), (float) -Math.toDegrees(Math.atan2(at.y + 3 - y - 1.6, Math.hypot(at.x - x, at.z - z))));
    }
}
