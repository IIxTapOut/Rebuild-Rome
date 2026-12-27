package io.github.iixtapout.rebuildrome.road;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.road.RoadService.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which places are linked with which, so that in the end every village, town and capital hangs together (Finn, 27.12.: "dass die ganzen Ländereien, die
 * ganzen Dörfer und Städte und auch die Hauptstädte verbunden werden"). The trunk roads between the capitals are drawn first, before anybody has seen
 * them; whatever is founded later joins the net at the nearest town or at the nearest road that leads past. One road is planned at a time.
 */
public final class RoadNet {
    private RoadNet() {}

    /** Roads of a village and of a capital; how far a link may reach. */
    private static final int ROADS = 3, CAPITAL_ROADS = 5, TRUNK = 7500, SECOND = 4200, JOIN = 1700;
    /** Forks keep away from the ends of the road they lie on: there are gates and signposts. */
    private static final int FROM_END = 130;

    /** Places as they are now, and which of them hang together. */
    private static final class Net {
        final List<Node> nodes = new ArrayList<>();
        final Map<String, String> up = new HashMap<>();
        final Map<String, Integer> have = new HashMap<>();
        final RoadState st;

        Net(ServerLevel level) {
            st = RoadState.get(level);
            long now = level.getGameTime();
            for (Node n : RoadService.nodes(level)) if (n.settlement() == null || now - n.settlement().foundedGameTime() >= RoadService.SETTLE_DELAY) nodes.add(n);
            for (RoadState.Road r : st.roads()) {
                have.merge(r.a, 1, Integer::sum);
                have.merge(r.b, 1, Integer::sum);
                join(r.a, r.b);
                for (String e : new String[]{r.a, r.b}) if (e.startsWith("j:")) {
                    String on = e.split(":")[1];
                    for (RoadState.Road o : st.roads()) if (o.id.toString().equals(on)) join(e, o.a);
                }
            }
        }

        String root(String k) {
            String r = k;
            while (!up.getOrDefault(r, r).equals(r)) r = up.get(r);
            up.put(k, r);
            return r;
        }

        void join(String a, String b) { up.put(root(a), root(b)); }

        boolean free(Node a, Node b) { return !a.key().equals(b.key()) && st.between(a.key(), b.key()).isEmpty() && !st.failed(a.key(), b.key()); }
    }

    // ------------------------------------------------------------------ ways over several roads

    /** A piece of a road between two places on it: its ends, or forks. */
    private record Leg(String from, String to, RoadState.Road road, int k0, int k1) { int length() { return Math.abs(k1 - k0); } }

    /** Passing through a town costs that much. */
    private static final int THROUGH = 150;

    private static Map<String, List<Leg>> web(ServerLevel level, boolean finished) {
        List<RoadState.Road> roads = RoadState.get(level).roads();
        Map<String, List<Leg>> out = new HashMap<>();
        for (RoadState.Road r : roads) {
            if (finished && RoadService.progress(level, r) < r.points()) continue;
            var stops = new java.util.TreeMap<Integer, String>();
            for (RoadState.Road o : roads) for (String e : new String[]{o.a, o.b}) {
                String[] j = e.split(":");
                if (!e.startsWith("j:") || !j[1].equals(r.id.toString())) continue;
                int x = Integer.parseInt(j[2]), z = Integer.parseInt(j[3]), best = 0;
                for (int k = 0; k < r.points(); k++) if (Math.abs(r.px[k] - x) + Math.abs(r.pz[k] - z) < Math.abs(r.px[best] - x) + Math.abs(r.pz[best] - z)) best = k;
                stops.put(best, e);
            }
            stops.put(0, r.a);
            stops.put(r.points() - 1, r.b);
            Map.Entry<Integer, String> was = null;
            for (var e : stops.entrySet()) {
                if (was != null) {
                    out.computeIfAbsent(was.getValue(), k -> new ArrayList<>()).add(new Leg(was.getValue(), e.getValue(), r, was.getKey(), e.getKey()));
                    out.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(new Leg(e.getValue(), was.getValue(), r, e.getKey(), was.getKey()));
                }
                was = e;
            }
        }
        return out;
    }

    /** The shortest way over the roads, or null. {@code through}: other towns may lie on it. */
    private static List<Leg> legs(Map<String, List<Leg>> web, String from, String to, boolean through) {
        Map<String, Integer> far = new HashMap<>(Map.of(from, 0));
        Map<String, Leg> by = new HashMap<>();
        var next = new java.util.PriorityQueue<Map.Entry<String, Integer>>(Map.Entry.comparingByValue());
        next.add(Map.entry(from, 0));
        while (!next.isEmpty()) {
            var e = next.poll();
            String at = e.getKey();
            if (e.getValue() > far.get(at)) continue;
            if (at.equals(to)) {
                List<Leg> out = new ArrayList<>();
                for (String k = to; !k.equals(from); k = by.get(k).from) out.addFirst(by.get(k));
                return out;
            }
            boolean town = !at.equals(from) && !at.startsWith("j:");
            if (town && !through) continue;
            for (Leg l : web.getOrDefault(at, List.of())) {
                int d = e.getValue() + l.length() + (town ? THROUGH : 0);
                if (d >= far.getOrDefault(l.to, Integer.MAX_VALUE)) continue;
                far.put(l.to, d);
                by.put(l.to, l);
                next.add(Map.entry(l.to, d));
            }
        }
        return null;
    }

    /** The way over finished roads from one place to another, with a point every few blocks; through the middle of the towns on it. */
    public static java.util.Optional<List<double[]>> way(ServerLevel level, String from, String to, boolean through) {
        List<Leg> legs = from.equals(to) ? null : legs(web(level, true), from, to, through);
        if (legs == null) return java.util.Optional.empty();
        List<double[]> pts = new ArrayList<>();
        for (Leg l : legs) {
            if (!pts.isEmpty() && !l.from.startsWith("j:")) RoadService.node(level, l.from).ifPresent(n -> pts.add(new double[]{n.center().getX() + 0.5, n.center().getZ() + 0.5}));
            int step = l.k1 > l.k0 ? 4 : -4;
            for (int k = l.k0; step > 0 ? k < l.k1 : k > l.k1; k += step) pts.add(new double[]{l.road.x(k), l.road.z(k)});
            pts.add(new double[]{l.road.x(l.k1), l.road.z(l.k1)});
        }
        return java.util.Optional.of(pts);
    }

    /** Whether a road between the two would spare a long way round. */
    static boolean worth(Map<String, List<Leg>> web, Node a, Node b) {
        List<Leg> legs = legs(web, a.key(), b.key(), true);
        return legs == null || legs.stream().mapToInt(Leg::length).sum() > 1.6 * far(a, b) + 60;
    }

    static boolean worth(ServerLevel level, Node a, Node b) { return worth(web(level, false), a, b); }

    // ------------------------------------------------------------------ what is linked next

    static boolean capital(Node n) { return n.key().startsWith("k:") || n.settlement() != null && n.settlement().planned(); }

    private static boolean rome(Node n) { return n.key().equals("k:roman") || n.settlement() != null && io.github.iixtapout.rebuildrome.senate.SenateService.isRome(n.settlement()); }

    private static double far(Node a, Node b) { return Math.hypot(a.center().getX() - b.center().getX(), a.center().getZ() - b.center().getZ()); }

    static void tick(ServerLevel level) {
        if (!RoadService.PENDING.isEmpty()) return;
        var seats = CapitalService.seats(level);
        if (seats == null) return;                                            // the capitals are still being looked for
        Net net = new Net(level);
        moved(level, net);
        List<Node> capitals = net.nodes.stream().filter(RoadNet::capital).toList();
        if (trunk(level, net, capitals)) return;
        Node rome = capitals.stream().filter(RoadNet::rome).findFirst().orElse(capitals.isEmpty() ? null : capitals.getFirst());
        if (rome != null && spokes(level, net, rome, capitals)) return;
        List<Node> places = new ArrayList<>(net.nodes);
        places.sort(Comparator.comparingDouble(n -> level.players().stream().mapToDouble(p -> p.distanceToSqr(n.center().getCenter())).min().orElse(0)));
        String main = rome != null ? net.root(rome.key()) : largest(net);
        for (Node n : places) if (!capital(n) && !net.root(n.key()).equals(main) && attach(level, net, n, main)) return;
        Map<String, List<Leg>> web = web(level, false);
        for (Node n : places) if (n.settlement() != null && neighbours(level, net, web, n)) return;
    }

    /** The shortest link between two groups of capitals that do not hang together yet. */
    private static boolean trunk(ServerLevel level, Net net, List<Node> capitals) {
        Node a = null, b = null;
        for (int i = 0; i < capitals.size(); i++) for (int k = i + 1; k < capitals.size(); k++) {
            Node p = capitals.get(i), q = capitals.get(k);
            if (net.root(p.key()).equals(net.root(q.key())) || !net.free(p, q) || far(p, q) > TRUNK) continue;
            if (a == null || far(p, q) < far(a, b)) { a = p; b = q; }
        }
        return a != null && RoadService.schedule(level, a, b, false);
    }

    /** Rome itself has at least three of them. */
    private static boolean spokes(ServerLevel level, Net net, Node rome, List<Node> capitals) {
        if (net.have.getOrDefault(rome.key(), 0) >= 3) return false;
        for (Node n : capitals.stream().filter(n -> n != rome && far(n, rome) <= SECOND).sorted(Comparator.comparingDouble(n -> far(n, rome))).limit(4).toList())
            if (net.free(rome, n) && RoadService.schedule(level, rome, n, false)) return true;
        return false;
    }

    /** A place outside the net joins it where that is nearest: at a town, or at a road that leads past. */
    private static boolean attach(ServerLevel level, Net net, Node n, String main) {
        List<Node> to = new ArrayList<>();
        for (Node o : net.nodes) if (net.root(o.key()).equals(main) && far(n, o) <= JOIN) to.add(o);
        for (RoadState.Road r : net.st.roads()) {
            if (!net.root(r.a).equals(main) || r.a.startsWith("p:") || r.b.startsWith("p:")) continue;
            int best = -1;
            double least = JOIN;
            for (int k = FROM_END; k < r.points() - FROM_END; k += 12) {
                double d = Math.hypot(r.px[k] - n.center().getX(), r.pz[k] - n.center().getZ());
                if (d < least) { least = d; best = k; }
            }
            if (best >= 0 && least > 70) RoadService.node(level, RoadState.junction(r.id, r.px[best], r.pz[best])).ifPresent(to::add);
        }
        to.sort(Comparator.comparingDouble(o -> far(n, o) + (o.key().startsWith("j:") ? 60 : 0)));       // rather to a town than to a fork beside it
        boolean town = n.settlement() == null;
        for (Node o : to.subList(0, Math.min(8, to.size()))) if (net.free(n, o) && RoadService.schedule(level, n, o, town)) return true;
        return false;
    }

    /** Beyond that a village has roads to its natural neighbours where the way over the net would be a long one. */
    private static boolean neighbours(ServerLevel level, Net net, Map<String, List<Leg>> web, Node n) {
        int most = capital(n) ? CAPITAL_ROADS : ROADS;
        if (net.have.getOrDefault(n.key(), 0) >= most) return false;
        List<Node> others = net.nodes.stream().filter(o -> o != n && o.settlement() != null).toList();
        List<int[]> xz = others.stream().map(o -> new int[]{o.center().getX(), o.center().getZ()}).toList();
        for (int k : RoadRules.neighbours(n.center().getX(), n.center().getZ(), xz, most))
            if (net.have.getOrDefault(others.get(k).key(), 0) < CAPITAL_ROADS && net.free(n, others.get(k)) && worth(web, n, others.get(k)) && RoadService.schedule(level, n, others.get(k), false)) return true;
        return false;
    }

    /** A capital whose ground proved unfit lies elsewhere now: the roads to its old place are forgotten. */
    private static void moved(ServerLevel level, Net net) {
        Map<String, Node> by = new HashMap<>();
        net.nodes.forEach(n -> by.put(n.key(), n));
        boolean gone = net.st.roads().removeIf(r -> {
            for (int e = 0; e < 2; e++) {
                String key = e == 0 ? r.a : r.b;
                if (!key.startsWith("k:")) continue;
                Node n = by.get(key);
                int k = e == 0 ? 0 : r.points() - 1;
                if (n == null || Math.hypot(r.px[k] - n.center().getX(), r.pz[k] - n.center().getZ()) > (n.maxX() - n.minX()) / 2.0 + 140) return true;
            }
            return false;
        });
        if (gone) net.st.setDirty();
    }

    private static String largest(Net net) {
        Map<String, Integer> size = new HashMap<>();
        net.nodes.forEach(n -> size.merge(net.root(n.key()), 1, Integer::sum));
        return size.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
    }

    /** Commands and tests: {places, those that hang together with the most others, roads, blocks of road}. */
    public static int[] survey(ServerLevel level) {
        Net net = new Net(level);
        String main = largest(net);
        int in = (int) net.nodes.stream().filter(n -> net.root(n.key()).equals(main)).count();
        Set<String> out = new HashSet<>();
        net.nodes.stream().filter(n -> !net.root(n.key()).equals(main)).forEach(n -> out.add(n.name()));
        int blocks = net.st.roads().stream().mapToInt(RoadState.Road::points).sum();
        RebuildRome.LOGGER.info("[Roads] {} of {} places hang together, {} roads, {} blocks; without a link: {}", in, net.nodes.size(), net.st.roads().size(), blocks, out);
        return new int[]{net.nodes.size(), in, net.st.roads().size(), blocks};
    }

    /** For the big map: every road that starts or ends at a place the player knows, or that branches off such a road. {@code places}: "x z" of their middles. */
    public static net.minecraft.nbt.ListTag known(ServerLevel level, Set<String> places) {
        Map<String, Node> by = new HashMap<>();
        RoadService.nodes(level).forEach(n -> by.put(n.key(), n));
        Set<String> ids = new HashSet<>();
        net.minecraft.nbt.ListTag out = new net.minecraft.nbt.ListTag();
        List<RoadState.Road> roads = RoadState.get(level).roads();
        for (int round = 0; round < 2; round++) for (RoadState.Road r : roads) {
            if (ids.contains(r.id.toString())) continue;
            boolean known = r.player;
            for (String e : new String[]{r.a, r.b}) {
                Node n = by.get(e);
                known |= n != null && places.contains(n.center().getX() + " " + n.center().getZ()) || e.startsWith("j:") && ids.contains(e.split(":")[1]);
            }
            if (!known) continue;
            ids.add(r.id.toString());
            var t = new net.minecraft.nbt.CompoundTag();
            t.putUUID("id", r.id);
            t.putIntArray("xz", course(r, 40));
            t.putString("style", r.style);
            t.putString("dim", level.dimension().location().toString());
            out.add(t);
        }
        return out;
    }

    /** Course of a road for the map: x, z every few blocks. */
    public static int[] course(RoadState.Road r, int step) {
        int n = (r.points() - 1) / step + 2;
        int[] out = new int[2 * n];
        for (int i = 0; i < n; i++) {
            int k = Math.min(r.points() - 1, i * step);
            out[2 * i] = r.px[k];
            out[2 * i + 1] = r.pz[k];
        }
        return out;
    }
}
