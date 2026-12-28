package io.github.iixtapout.rebuildrome.sea;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.mare.MareWorld;
import io.github.iixtapout.rebuildrome.road.RoadState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Life on the water of the drawn world (docs/systeme/schiffe.md). Every ship has its hour ({@link Seaways}); it is only made real while a player is near, so the
 * many others cost nothing. Boats on rivers are led through the middle opening of whatever bridge the roads have thrown over their way.
 */
public final class ShipService {
    private ShipService() {}

    /** Blocks from a player at which a ship comes to be, and at which it is taken away again. */
    private static final int COMES = 236, GOES = 284, SMALL = 132;
    /** The drawn land has changed since version 0.9.0: the ways fit only worlds made with this map or a later one like it. */
    static final int MAP = 2;

    /** Remembers with which map the world was made, and which jetties stand. */
    static final class State extends SavedData {
        int map;
        final Set<Integer> jetties = new HashSet<>();
        /** Who left the game at sea, and where he goes ashore when he comes back. */
        final Map<java.util.UUID, String> aboard = new HashMap<>();

        static State get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(() -> {
                State s = new State();
                s.map = level.getServer().overworld().getGameTime() < 2400 ? MAP : 1;            // no such note in a world that has been played in: it is from before
                s.setDirty();
                return s;
            }, State::load, (DataFixTypes) null), "rebuildrome_ships");
        }

        private static State load(CompoundTag t, HolderLookup.Provider r) {
            State s = new State();
            s.map = t.getInt("map");
            for (int k : t.getIntArray("jetties")) s.jetties.add(k);
            CompoundTag a = t.getCompound("aboard");
            for (String k : a.getAllKeys()) s.aboard.put(java.util.UUID.fromString(k), a.getString(k));
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
            t.putInt("map", map);
            t.putIntArray("jetties", jetties.stream().mapToInt(Integer::intValue).toArray());
            CompoundTag a = new CompoundTag();
            aboard.forEach((k, v) -> a.putString(k.toString(), v));
            t.put("aboard", a);
            return t;
        }
    }

    private static final Map<Integer, ShipEntity> LIVE = new HashMap<>();
    private static final Map<Integer, List<Seaways.Shift>> BRIDGES = new HashMap<>();
    private static int roads = -1;

    public static boolean on(ServerLevel level) { return RRConfig.SHIPS.get() && MareWorld.is(level) && State.get(level).map >= MAP; }

    /** The ships that are to be seen at the moment, for tests and the console. */
    public static java.util.Collection<ShipEntity> live() { return LIVE.values(); }

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        int tick = event.getServer().getTickCount();
        if (level.players().isEmpty() && LIVE.isEmpty()) return;
        long begin = System.nanoTime();
        if (tick % 10 == 3) muster(level);
        long time = level.getGameTime();
        for (ShipEntity s : LIVE.values()) if (!s.isRemoved()) s.sail(time);
        if (tick % 20 == 7) ShipPassage.watch(level);
        if (tick % 40 == 11 && on(level)) Jetties.watch(level);
        spent += System.nanoTime() - begin;
        ticks++;
    }

    private static long spent, ticks;

    /** Milliseconds a tick since the last question. */
    public static double cost() { double v = ticks == 0 ? 0 : spent / 1e6 / ticks; spent = ticks = 0; return v; }

    /** Which ships ought to be there? */
    private static void muster(ServerLevel level) {
        boolean on = on(level);
        LIVE.values().removeIf(s -> {
            if (s.isRemoved()) return true;
            if (on && (!s.getPassengers().isEmpty() || nearest(level, s.getX(), s.getZ()) < GOES && !(s.track() != null && early(level, s.track(), s.getX(), s.getZ())))) return false;
            s.discard();
            return true;
        });
        if (!on) return;
        if (level.getServer().getTickCount() % 200 == 3) bridges(level);
        long time = level.getGameTime();
        for (Seaways.Track t : Seaways.tracks()) {
            int far = t.hull.length() > 20 ? COMES : SMALL;
            for (int k = 0; k < t.ships.length; k++) {
                int id = t.index * 100 + k;
                if (LIVE.containsKey(id)) continue;
                int at = (int) (t.hour(k, time) / (t.period() / (double) t.n));
                if (nearest(level, t.x(at), t.z(at)) > far + 12) continue;
                Seaways.Pose p = t.pose(k, time, shifts(t));
                if (nearest(level, p.x(), p.z()) > far || !level.hasChunk((int) Math.floor(p.x()) >> 4, (int) Math.floor(p.z()) >> 4) || early(level, t, p.x(), p.z())) continue;
                ShipEntity s = new ShipEntity(RRRegistries.SHIP.get(), level);
                s.be(t, k);
                s.shift(shifts(t));
                launch(level, id, s, time);
            }
        }
        for (int k = 0; k < Seaways.moored().size(); k++) {
            Seaways.Moored m = Seaways.moored().get(k);
            if (LIVE.containsKey(-1 - k) || nearest(level, m.x(), m.z()) > (m.hull().length() > 20 ? COMES : SMALL) || !level.hasChunk((int) Math.floor(m.x()) >> 4, (int) Math.floor(m.z()) >> 4) || !stands(level, m.harbour())) continue;
            ShipEntity s = new ShipEntity(RRRegistries.SHIP.get(), level);
            s.lie(k);
            launch(level, -1 - k, s, time);
        }
    }

    private static void launch(ServerLevel level, int id, ShipEntity s, long time) {
        s.sail(time);
        if (level.addFreshEntity(s)) LIVE.put(id, s);
    }

    private static double nearest(ServerLevel level, double x, double z) {
        double best = 1e9;
        for (ServerPlayer p : level.players()) best = Math.min(best, Math.hypot(p.getX() - x, p.getZ() - z));
        return best;
    }

    /** Has the harbour been built yet? Before that no ship lies in what is still a meadow. */
    static boolean stands(ServerLevel level, String town) {
        CapitalState.Capital c = capital(level, town);
        return c != null && c.wonderBuilt;
    }

    /** The city that bears this name in the drawn world. */
    static CapitalState.Capital capital(ServerLevel level, String town) {
        for (CapitalState.Capital c : CapitalState.get(level).all()) if (c.id.equals(town) || c.definition() != null && c.definition().drawn().plan().equals(town)) return c;
        return null;
    }

    /** A great ship that is about to run into a harbour that is still a meadow. */
    private static boolean early(ServerLevel level, Seaways.Track t, double x, double z) {
        if (!t.kind.equals("sea")) return false;
        for (Seaways.Harbour h : Seaways.harbours()) if (Math.hypot(h.x() - x, h.z() - z) < 190) return !stands(level, h.id());
        return false;
    }

    // ------------------------------------------------------------------ bridges

    static List<Seaways.Shift> shifts(Seaways.Track t) { return BRIDGES.getOrDefault(t.index, List.of()); }

    /** Looks up where the roads of this world cross the ways of the boats. */
    private static void bridges(ServerLevel level) {
        List<RoadState.Road> all = RoadState.get(level).roads();
        int now = all.stream().mapToInt(r -> r.spans.isEmpty() ? r.points() : r.points() * 31 + r.spans.hashCode() + r.built.hashCode()).sum();
        if (now == roads) return;
        roads = now;
        BRIDGES.clear();
        BRIDGES.putAll(crossings(all));
        for (ShipEntity s : LIVE.values()) if (s.track() != null) s.shift(shifts(s.track()));
        RebuildRome.LOGGER.info("[Ships] {} times a boat passes under a bridge", BRIDGES.values().stream().mapToInt(List::size).sum());
    }

    /** Where a track crosses a line from bank to bank: at place {@code k} and {@code u} of the way to the next, {@code lat} blocks beside its middle; (vx, vz) = which way. */
    private record Crossing(Seaways.Track track, int k, double u, double lat, double vx, double vz) {}

    private static List<Crossing> across(double ax, double az, double bx, double bz) {
        List<Crossing> out = new ArrayList<>();
        double len = Math.max(1, Math.hypot(bx - ax, bz - az)), dx = (bx - ax) / len, dz = (bz - az) / len, mx = (ax + bx) / 2, mz = (az + bz) / 2;
        for (Seaways.Track t : Seaways.tracks()) {
            if (t.kind.equals("sea")) continue;
            for (int k = 0; k < t.n; k++) {
                double x0 = t.x(k) - mx, z0 = t.z(k) - mz;
                if (Math.abs(x0) > len || Math.abs(z0) > len) continue;
                double x1 = t.x(k + 1) - mx, z1 = t.z(k + 1) - mz, n0 = -x0 * dz + z0 * dx, n1 = -x1 * dz + z1 * dx;                       // does it get to the other side of the bridge here?
                if (n0 == n1 || n0 > 0 == n1 > 0) continue;
                double u = n0 / (n0 - n1), lat = (x0 + u * (x1 - x0)) * dx + (z0 + u * (z1 - z0)) * dz;
                if (Math.abs(lat) <= len / 2 + 8) out.add(new Crossing(t, k, u, lat, x1 - x0, z1 - z0));
            }
        }
        return out;
    }

    /** For every track the shifts that lead it through the openings of the bridges in its way. */
    public static Map<Integer, List<Seaways.Shift>> crossings(List<RoadState.Road> all) {
        Map<Integer, List<Seaways.Shift>> out = new HashMap<>();
        for (RoadState.Road r : all) for (var s : r.spans) {
            if (s.length() < 8 || s.k1() >= r.points() || !s.measured() || !r.built.get((s.k0() + s.k1()) / 2 / RoadState.Road.SEG)) continue;
            double ax = r.x(s.k0()), az = r.z(s.k0()), bx = r.x(s.k1()), bz = r.z(s.k1()), len = Math.max(1, Math.hypot(bx - ax, bz - az)), dx = (bx - ax) / len, dz = (bz - az) / len, off = s.mid() - s.length() / 2.0;
            for (Crossing c : across(ax, az, bx, bz)) {
                Seaways.Track t = c.track;
                double side = Math.max(0, io.github.iixtapout.rebuildrome.road.BridgeRules.lane(s, t.hull.outline()));                 // everybody keeps to his right if there is room for two
                double go = off + (-c.vz * dx + c.vx * dz >= 0 ? side : -side);
                int on = c.vx * -dz + c.vz * dx >= 0 ? 1 : -1;
                if (Math.abs(go - c.lat) > 0.5 && t.rests(c.k, t.hull.length() + 12)) continue;                                      // it lies just there: rather a corner of a pier than a boat that is pushed off its jetty
                out.computeIfAbsent(t.index, q -> new ArrayList<>()).add(new Seaways.Shift(t.along(c.k) + c.u * Math.hypot(c.vx, c.vz), (ax + bx) / 2 + dx * go, (az + bz) / 2 + dz * go, -dz * on, dx * on, Math.abs(go - c.lat)));
            }
        }
        return out;
    }

    /** The boats that pass under a bridge between these banks: their outlines, and where along it the middle of their ways lies. */
    public record Below(List<double[]> outlines, double mid) {}

    /** Null if no boat comes along there. */
    public static Below below(double ax, double az, double bx, double bz) {
        List<Crossing> all = across(ax, az, bx, bz);
        if (all.isEmpty()) return null;
        double min = all.stream().mapToDouble(Crossing::lat).min().orElse(0), max = all.stream().mapToDouble(Crossing::lat).max().orElse(0);
        return new Below(all.stream().map(c -> c.track.hull).distinct().map(Seaways.Hull::outline).toList(), Math.hypot(bx - ax, bz - az) / 2 + 0.5 + (min + max) / 2);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        LIVE.clear();
        BRIDGES.clear();
        roads = -1;
        ShipPassage.clear();
    }

    /** Surface of quay or jetty nearest to a place: where one can stand. */
    static BlockPos footing(ServerLevel level, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        BlockPos p = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        return level.getFluidState(p.below()).isEmpty() ? p : null;
    }

    static ChunkPos chunk(double x, double z) { return new ChunkPos((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4); }
}
