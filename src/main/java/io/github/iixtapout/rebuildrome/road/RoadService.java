package io.github.iixtapout.rebuildrome.road;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The road network: plans roads between settlements (and between the player's colonies and friendly realms),
 * lays them in loaded chunks a few hundred blocks per tick and tells the player when a road is finished.
 * See docs/systeme/strassen.md.
 *
 * Planning runs on a background thread with the world generator's terrain (works for unloaded land); near the ends
 * the real terrain is used. Building happens on the server thread, only in loaded chunks.
 */
public final class RoadService {
    private RoadService() {}

    private static final int LINK_CHECK = 200, PLAYER_CHECK = 1200, BUILD_CHECK = 10, BUILD_BUDGET = 900;
    private static final int COLONY_END = 26, PLAYER_ROADS_PER_COLONY = 4;
    /** Settlements get roads this long after founding (their construction and terrain must be done). */
    static final long SETTLE_DELAY = 1200;

    private static final ExecutorService PLANNER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RebuildRome road planner");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final ConcurrentLinkedQueue<Result> DONE = new ConcurrentLinkedQueue<>();
    static final Set<String> PENDING = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** A node of the network: a settlement or a player colony. */
    public record Node(String key, String name, BlockPos center, String culture, String faction,
                       int minX, int minZ, int maxX, int maxZ, SettlementState settlement) {
        boolean contains(int x, int z, int margin) {
            return x >= minX - margin && x <= maxX + margin && z >= minZ - margin && z <= maxZ + margin;
        }
    }

    private record Result(String a, String b, String style, boolean player, int[] px, int[] pz, String error, List<BridgeRules.Span> spans) {
        Result(String a, String b, String style, boolean player, int[] px, int[] pz, String error) { this(a, b, style, player, px, pz, error, List.of()); }
    }

    // ------------------------------------------------------------------ nodes

    public static List<Node> nodes(ServerLevel level) {
        List<Node> out = new ArrayList<>();
        for (SettlementState s : SettlementManager.get(level).all()) out.add(settlementNode(s));
        for (var c : Integrations.colonies().colonies(level)) {
            BlockPos p = c.center();
            out.add(new Node(RoadState.colonyNode(c.id()), c.name(), p, "roman", null, p.getX() - 40, p.getZ() - 40, p.getX() + 40, p.getZ() + 40, null));
        }
        for (var c : io.github.iixtapout.rebuildrome.capital.CapitalState.get(level).all()) {                    // capitals still to be built
            if (c.settlement != null || c.site == null || c.definition() == null || c.phase == io.github.iixtapout.rebuildrome.capital.CapitalState.Phase.NOWHERE) continue;
            int r = c.definition().radius() + 30;
            out.add(new Node(RoadState.capitalNode(c.id), c.definition().name(), c.site, c.culture, null, c.site.getX() - r, c.site.getZ() - r, c.site.getX() + r, c.site.getZ() + r, null));
        }
        return out;
    }

    static Node settlementNode(SettlementState s) {
        BlockPos o = s.planOrigin();
        return new Node(RoadState.settlementNode(s.id()), s.name(), s.center(), s.culture(), s.factionId(),
                o.getX(), o.getZ(), o.getX() + s.gridWidth() - 1, o.getZ() + s.gridDepth() - 1, s);
    }

    public static Optional<Node> node(ServerLevel level, String key) {
        if (key.startsWith("j:")) return junction(level, key);
        return nodes(level).stream().filter(n -> n.key.equals(key)).findFirst();
    }

    /** A fork: named after the road it lies on. */
    private static Optional<Node> junction(ServerLevel level, String key) {
        String[] a = key.split(":");
        BlockPos at = new BlockPos(Integer.parseInt(a[2]), level.getSeaLevel(), Integer.parseInt(a[3]));
        String name = RoadState.get(level).roads().stream().filter(r -> r.id.toString().equals(a[1])).findFirst().map(r -> name(level, r.a) + " / " + name(level, r.b)).orElse("?");
        return Optional.of(new Node(key, name, at, "", null, at.getX(), at.getZ(), at.getX(), at.getZ(), null));
    }

    /** Blocks a road runs straight on after leaving a gate before it may turn. */
    private static final int STRAIGHT = 14;

    /**
     * Where the road leaves a node towards {@code (tx,tz)}, as {x, z, dx, dz}: the end of the main street outside the
     * best gate of a settlement, the city gate (porta) of a colony, or a point outside the colony centre.
     * {@code dx, dz} is the direction out of the gate (0,0 = none).
     */
    static int[] endpoint(ServerLevel level, Node n, int tx, int tz) {
        SettlementState s = n.settlement;
        if (s != null && s.planned()) {                                       // a planned city like the player's
            int[] gate = null;
            double least = Double.MAX_VALUE;
            for (int[] e : io.github.iixtapout.rebuildrome.city.CityWalls.exits(io.github.iixtapout.rebuildrome.city.CityState.get(level).of(s.id()))) {
                double way = Math.hypot(tx - (e[0] + e[2] * STRAIGHT), tz - (e[1] + e[3] * STRAIGHT));
                if (way < least) { least = way; gate = e; }
            }
            if (gate != null) return gate;
        }
        if (s != null && s.roads() != null) {
            boolean[] mask = s.roadMask();
            int w = s.gridWidth(), d = s.gridDepth();
            // main streets that run out through a gate: the one with the shortest way to the goal
            int[] gate = null;
            double shortest = Double.MAX_VALUE;
            for (var e : io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.exits(mask, w, d, s.center().getX() - n.minX,
                    s.center().getZ() - n.minZ, io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS, Math.max(w, d))) {
                int x = n.minX + e.x(), z = n.minZ + e.z();
                double way = Math.hypot(tx - (x + e.dx() * STRAIGHT), tz - (z + e.dz() * STRAIGHT));
                if (way < shortest) { shortest = way; gate = new int[]{x, z, e.dx(), e.dz()}; }
            }
            if (gate != null) return gate;
            int[] best = null;
            double bestD = Double.MAX_VALUE;
            for (int gz = 0; gz < d; gz++) {
                for (int gx = 0; gx < w; gx++) {
                    if (!mask[gz * w + gx]) continue;
                    int edge = Math.min(Math.min(gx, w - 1 - gx), Math.min(gz, d - 1 - gz));
                    if (edge > 3) continue;
                    int x = n.minX + gx, z = n.minZ + gz;
                    double dd = Math.hypot(tx - x, tz - z);
                    if (dd < bestD) { bestD = dd; best = new int[]{x, z, 0, 0}; }
                }
            }
            if (best != null) return best;
            // no street at the edge: nearest point of the plan border
            return new int[]{Math.max(n.minX, Math.min(n.maxX, tx)), Math.max(n.minZ, Math.min(n.maxZ, tz)), 0, 0};
        }
        if (n.key.startsWith("p:") || n.key.startsWith("j:")) return new int[]{n.center.getX(), n.center.getZ(), 0, 0};
        if (n.key.startsWith("k:")) {                                         // well before the walls that will stand here, on dry ground
            var land = new Terrain(level);
            double to = Math.atan2(tz - n.center.getZ(), tx - n.center.getX()), far = (n.maxX - n.minX) / 2.0 + 45;
            for (int k = 0; k < 9; k++) {
                double w = to + (k + 1) / 2 * (k % 2 == 0 ? 0.22 : -0.22);
                int x = (int) Math.round(n.center.getX() + Math.cos(w) * far), z = (int) Math.round(n.center.getZ() + Math.sin(w) * far);
                if (land.roughWater(x, z) == Integer.MIN_VALUE || k == 8) return new int[]{x, z, 0, 0};
            }
        }
        // a planned city: the end of the main street outside the gate that lies best
        int[] exit = null;
        double least = Double.MAX_VALUE;
        for (int[] e : io.github.iixtapout.rebuildrome.city.CityWalls.exits(level, colonyId(n.key))) {
            double way = Math.hypot(tx - (e[0] + e[2] * STRAIGHT), tz - (e[1] + e[3] * STRAIGHT));
            if (way < least) { least = way; exit = e; }
        }
        if (exit != null) return exit;
        int[] porta = porta(level, n, tx, tz);
        if (porta != null) return porta;
        double dx = tx - n.center.getX(), dz = tz - n.center.getZ(), len = Math.max(1, Math.hypot(dx, dz));
        return new int[]{(int) Math.round(n.center.getX() + dx / len * COLONY_END), (int) Math.round(n.center.getZ() + dz / len * COLONY_END), 0, 0};
    }

    private static int colonyId(String key) {
        try {
            return key.startsWith("c:") ? Integer.parseInt(key.substring(2)) : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * After a city plan was accepted: roads that ended in the middle of the colony now start at the gate that lies best.
     * The stretch inside the city is given up, the first part outside is routed anew up to where the old road is met.
     */
    public static void throughGates(ServerLevel level, io.github.iixtapout.rebuildrome.city.CityState.City city) { throughGates(level, city, RoadState.colonyNode(city.colony)); }

    /** A capital stands: the roads that waited before its place lead through its gates now. */
    public static void founded(ServerLevel level, String culture, UUID settlement) {
        RoadState.get(level).rename(RoadState.capitalNode(culture), RoadState.settlementNode(settlement));
        var city = io.github.iixtapout.rebuildrome.city.CityState.get(level).of(settlement);
        if (city != null) throughGates(level, city, RoadState.settlementNode(settlement));
    }

    private static void throughGates(ServerLevel level, io.github.iixtapout.rebuildrome.city.CityState.City city, String key) {
        RoadState st = RoadState.get(level);
        Node n = node(level, key).orElse(null);
        if (n == null) return;
        for (RoadState.Road r : List.copyOf(st.roads())) {
            if (!r.touches(key)) continue;
            boolean atEnd = r.b.equals(key);
            int points = r.points(), join = -1;
            for (int i = 0; i < points; i++) {                               // from the colony outwards: the first point well clear of the city
                int k = atEnd ? points - 1 - i : i;
                if (!io.github.iixtapout.rebuildrome.city.CityWalls.within(city, r.px[k], r.pz[k], 40)) { join = k; break; }
            }
            Node other = node(level, atEnd ? r.a : r.b).orElse(null);
            if (join < 0 || other == null) continue;
            int[] gate = endpoint(level, n, r.px[join], r.pz[join]);
            Terrain t = terrain(level, n, other, gate, new int[]{r.px[join], r.pz[join], 0, 0});
            t.live = level;
            int[] out = outside(t, gate);
            List<int[]> path = RoadRules.findPath(t, out[0], out[1], r.px[join], r.pz[join], 30000);
            if (path.isEmpty()) path = RoadRules.findPath(t, out[0], out[1], r.px[join], r.pz[join], 30000, 1.6);
            if (path.isEmpty()) { RebuildRome.LOGGER.warn("Road {}: no way from the gate to the old road", r.id); continue; }
            for (int k = 0; k < points; k += 6)                               // its lanterns and signposts would stand in the new streets
                if (io.github.iixtapout.rebuildrome.city.CityWalls.within(city, r.px[k], r.pz[k], 20) && level.getChunk(r.px[k] >> 4, r.pz[k] >> 4) != null)
                    RoadBuilder.clearFurniture(level, RoadStyle.byId(r.style), r.px[k], r.pz[k], 10);
            for (int i = 0; i < points; i += 3) {                             // the stretch that is given up
                int k = atEnd ? points - 1 - i : i;
                if (!io.github.iixtapout.rebuildrome.city.CityWalls.within(city, r.px[k], r.pz[k], 40)) break;
                if (r.built.get(k / RoadState.Road.SEG) && level.getChunk(r.px[k] >> 4, r.pz[k] >> 4) != null) RoadBuilder.takeUp(level, RoadStyle.byId(r.style), r.px[k], r.pz[k], 6);
            }
            path = new ArrayList<>(path);
            if (out != gate) path.add(0, gate);
            List<double[]> line = BridgeRules.straighten(t, RoadRules.resample(RoadRules.smooth(path, 3), 1.0));
            List<int[]> all = new ArrayList<>();                              // {fx, fz, height} from the gate to the far end
            for (double[] q : line) all.add(new int[]{(int) Math.round((q[0] + 0.5) * 8), (int) Math.round((q[1] + 0.5) * 8), Integer.MIN_VALUE});
            for (int i = 1; ; i++) {
                int k = atEnd ? join - i : join + i;
                if (k < 0 || k >= points) break;
                all.add(new int[]{r.fx[k], r.fz[k], r.ph[k]});
            }
            if (atEnd) java.util.Collections.reverse(all);
            int m = all.size();
            int[] fx = new int[m], fz = new int[m], ph = new int[m];
            for (int k = 0; k < m; k++) { fx[k] = all.get(k)[0]; fz[k] = all.get(k)[1]; ph[k] = all.get(k)[2]; }
            int begin = atEnd ? m - line.size() : 0, more = atEnd ? 0 : line.size() - 1 - join, meet = join;
            List<BridgeRules.Span> spans = new ArrayList<>(r.spans.stream().filter(s -> atEnd ? s.k1() < meet : s.k0() > meet).map(s -> s.moved(more)).toList());
            spans.addAll(bridges(t, fx, fz, begin, begin + line.size()));
            // laid again from the start: finished stretches are left alone because their paving is already there
            var fresh = new RoadState.Road(r.id, r.a, r.b, r.style, r.player, fx, fz, ph, new BitSet(), r.player ? r.progress : m, r.announced, r.planned);
            fresh.spans = sorted(spans);
            st.roads().set(st.roads().indexOf(r), fresh);
            st.setDirty();
            RebuildRome.LOGGER.info("Road {} – {} now leads through the gate at {},{}", r.a, r.b, gate[0], gate[1]);
        }
    }

    /** The bridges of a stretch that has been routed anew; they are measured when it is laid. */
    private static List<BridgeRules.Span> bridges(RoadRules.Terrain t, int[] fx, int[] fz, int from, int to) {
        List<double[]> line = new ArrayList<>();
        for (int k = from; k < to; k++) line.add(new double[]{fx[k] / 8.0, fz[k] / 8.0});
        return BridgeRules.spans(t, line).stream().map(s -> s.moved(from)).toList();
    }

    private static List<BridgeRules.Span> sorted(List<BridgeRules.Span> spans) {
        spans.sort(java.util.Comparator.comparingInt(BridgeRules.Span::k0));
        return List.copyOf(spans);
    }

    /** A piece of land. */
    public interface Area { boolean has(int x, int z); }

    /** Roads before and behind a new place begin to turn this far from it. */
    private static final int TURN = 36;

    /**
     * A place has been founded on a road that leads elsewhere: that road goes round it from now on. Returns how many were moved.
     *
     * @param key the place itself; its own roads stay as they are
     */
    public static int goRound(ServerLevel level, String key, Area area) {
        RoadState st = RoadState.get(level);
        int moved = 0;
        for (RoadState.Road r : List.copyOf(st.roads())) {
            if (r.touches(key)) continue;
            int n = r.points(), first = -1, last = -1;
            for (int k = 0; k < n; k++) if (area.has(r.px[k], r.pz[k])) { if (first < 0) first = k; last = k; }
            if (first < 0) continue;
            int k0 = first - TURN, k1 = last + TURN;
            if (k0 < 4 || k1 > n - 5) continue;                               // it ends here
            int[] ea = {r.px[k0], r.pz[k0], 0, 0}, eb = {r.px[k1], r.pz[k1], 0, 0};
            Terrain t = terrain(level, pointNode(new BlockPos(ea[0], 0, ea[1]), ""), pointNode(new BlockPos(eb[0], 0, eb[1]), ""), ea, eb);
            t.live = level;
            t.area = area;
            List<int[]> path = RoadRules.findPath(t, ea[0], ea[1], eb[0], eb[1], 40000);
            if (path.isEmpty()) path = RoadRules.findPath(t, ea[0], ea[1], eb[0], eb[1], 40000, 1.6);
            if (path.isEmpty()) { RebuildRome.LOGGER.info("Road {} – {}: no way round {}", r.a, r.b, key); continue; }
            for (int k = k0; k <= k1; k += 3) {                               // the stretch that is given up
                if (!r.built.get(k / RoadState.Road.SEG) || !Chunks.readyAt(level, r.px[k], r.pz[k])) continue;
                if (k % 2 == 0) RoadBuilder.clearFurniture(level, RoadStyle.byId(r.style), r.px[k], r.pz[k], 10);
                RoadBuilder.takeUp(level, RoadStyle.byId(r.style), r.px[k], r.pz[k], 6);
            }
            List<int[]> all = new ArrayList<>();                              // {fx, fz, height}
            for (int k = 0; k < k0; k++) all.add(new int[]{r.fx[k], r.fz[k], r.ph[k]});
            List<double[]> line = BridgeRules.straighten(t, RoadRules.resample(RoadRules.smooth(new ArrayList<>(path), 3), 1.0));
            for (double[] q : line) all.add(new int[]{(int) Math.round((q[0] + 0.5) * 8), (int) Math.round((q[1] + 0.5) * 8), Integer.MIN_VALUE});
            for (int k = k1 + 1; k < n; k++) all.add(new int[]{r.fx[k], r.fz[k], r.ph[k]});
            int m = all.size();
            int[] fx = new int[m], fz = new int[m], ph = new int[m];
            for (int k = 0; k < m; k++) { fx[k] = all.get(k)[0]; fz[k] = all.get(k)[1]; ph[k] = all.get(k)[2]; }
            var fresh = new RoadState.Road(r.id, r.a, r.b, r.style, r.player, fx, fz, ph, new BitSet(), r.player ? r.progress : m, r.announced, r.planned);
            List<BridgeRules.Span> spans = new ArrayList<>(r.spans.stream().filter(s -> s.k1() < k0).toList());
            spans.addAll(r.spans.stream().filter(s -> s.k0() > k1).map(s -> s.moved(k0 + line.size() - 1 - k1)).toList());
            spans.addAll(bridges(t, fx, fz, k0, k0 + line.size()));
            fresh.spans = sorted(spans);
            st.roads().set(st.roads().indexOf(r), fresh);
            st.setDirty();
            moved++;
            RebuildRome.LOGGER.info("Road {} – {} leads round {} now: {} blocks instead of {}", r.a, r.b, key, m, n);
        }
        return moved;
    }

    /** The colony's own city gate (Roma blueprint walls/porta) nearest to the goal: the road ends right before it. */
    private static int[] porta(ServerLevel level, Node n, int tx, int tz) {
        int[] best = null;
        double shortest = Double.MAX_VALUE;
        for (var c : Integrations.colonies().colonies(level)) {
            if (!n.key.equals(RoadState.colonyNode(c.id()))) continue;
            for (var site : io.github.iixtapout.rebuildrome.monument.MonumentState.get(level).built(c.id())) {
                if (!site.path().contains("porta")) continue;
                int ox = site.pos().getX() - n.center.getX(), oz = site.pos().getZ() - n.center.getZ();
                int dx = Math.abs(ox) >= Math.abs(oz) ? Integer.signum(ox) : 0, dz = dx == 0 ? Integer.signum(oz) : 0;
                if (dx == 0 && dz == 0) continue;
                int x = site.pos().getX() + dx * 7, z = site.pos().getZ() + dz * 7;
                double way = Math.hypot(tx - (x + dx * STRAIGHT), tz - (z + dz * STRAIGHT));
                if (way < shortest) { shortest = way; best = new int[]{x, z, dx, dz}; }
            }
        }
        return best;
    }

    /** The way point straight outside a gate, or the end itself where water or no gate is. */
    private static int[] outside(RoadRules.Terrain t, int[] e) {
        if (e[2] == 0 && e[3] == 0) return e;
        for (int i = 2; i <= STRAIGHT; i += 2)
            if (t.roughWater(e[0] + e[2] * i, e[1] + e[3] * i) != Integer.MIN_VALUE) return e;
        return new int[]{e[0] + e[2] * STRAIGHT, e[1] + e[3] * STRAIGHT, e[2], e[3]};
    }

    // ------------------------------------------------------------------ planning

    /** Plans a road between two nodes in the background (no-op if it exists, is being planned or failed before). */
    public static boolean schedule(ServerLevel level, Node a, Node b, boolean player) {
        RoadState st = RoadState.get(level);
        String pair = a.key.compareTo(b.key) < 0 ? a.key + "|" + b.key : b.key + "|" + a.key;
        if (st.between(a.key, b.key).isPresent() || st.failed(a.key, b.key) || !PENDING.add(pair)) return false;
        RoadStyle sa = RoadStyle.forCulture(a.culture), sb = RoadStyle.forCulture(b.culture);
        RoadStyle style = player ? RoadStyle.ROMAN : sa.rank() >= sb.rank() ? sa : sb;
        int[] ea = endpoint(level, a, b.center.getX(), b.center.getZ());
        int[] eb = endpoint(level, b, a.center.getX(), a.center.getZ());
        Terrain terrain = terrain(level, a, b, ea, eb);
        RebuildRome.LOGGER.info("Planning road {} – {} ({} blocks, {})", a.name, b.name, (int) Math.hypot(ea[0] - eb[0], ea[1] - eb[1]), style.id());
        PLANNER.submit(() -> {
            Result r;
            long t0 = System.nanoTime();
            try {
                r = plan(terrain, a.key, b.key, style, player, ea, eb);
                RebuildRome.LOGGER.info("Road {} – {} routed in {} ms ({} terrain samples)", a.name, b.name, (System.nanoTime() - t0) / 1_000_000, terrain.rough.size());
            } catch (RuntimeException ex) {
                RebuildRome.LOGGER.error("Road planning failed", ex);
                r = new Result(a.key, b.key, style.id(), player, null, null, ex.toString());
            }
            DONE.add(r);
        });
        return true;
    }

    /** A bare point as road end (debug command, tests). */
    public static Node pointNode(BlockPos p, String culture) {
        return new Node("p:" + p.getX() + "," + p.getZ(), p.toShortString(), p, culture, null, p.getX(), p.getZ(), p.getX(), p.getZ(), null);
    }

    /** Debug: the road builders are done with every road. */
    public static void finishAll(ServerLevel level) {
        for (var r : RoadState.get(level).roads()) if (r.player) r.finishNow(level.getGameTime());
        RoadState.get(level).setDirty();
    }

    /** Synchronous planning (GameTests and commands): adds the road and returns it. */
    public static Optional<RoadState.Road> planNow(ServerLevel level, Node a, Node b, boolean player) {
        RoadStyle style = player ? RoadStyle.ROMAN : RoadStyle.forCulture(a.culture);
        int[] ea = endpoint(level, a, b.center.getX(), b.center.getZ());
        int[] eb = endpoint(level, b, a.center.getX(), a.center.getZ());
        Terrain t = terrain(level, a, b, ea, eb);
        t.live = level;
        Result r = plan(t, a.key, b.key, style, player, ea, eb);
        return accept(level, r);
    }

    /** The route only: heights and the cross-section are worked out with the real terrain when a stretch is laid. */
    private static Result plan(RoadRules.Terrain t, String a, String b, RoadStyle style, boolean player, int[] ea, int[] eb) {
        int[] oa = outside(t, ea), ob = outside(t, eb);
        int most = (int) Math.min(420_000, 60_000 + 60 * Math.hypot(oa[0] - ob[0], oa[1] - ob[1]));
        List<int[]> wide = new ArrayList<>();                                 // water no bridge can cross: tried once, then the way leads round it
        RoadRules.Terrain land = new RoadRules.Terrain() {
            @Override public int ground(int x, int z) { return t.ground(x, z); }
            @Override public int water(int x, int z) { return t.water(x, z); }
            @Override public int roughGround(int x, int z) { return t.roughGround(x, z); }
            @Override public int roughWater(int x, int z) { return t.roughWater(x, z); }
            @Override public boolean blocked(int x, int z) {
                for (int[] w : wide) if (Math.hypot(x - w[0], z - w[1]) < 60) return true;
                return t.blocked(x, z);
            }
        };
        List<double[]> line = null;
        for (int round = 0; round < 5 && line == null; round++) {
            List<int[]> path = RoadRules.findPath(land, oa[0], oa[1], ob[0], ob[1], most);
            if (path.isEmpty()) {
                RebuildRome.LOGGER.info("Road {} – {}: no gentle route, allowing steep ramps", a, b);
                path = RoadRules.findPath(land, oa[0], oa[1], ob[0], ob[1], most, 1.6);   // only cliffs around: steep ramps
            }
            if (path.isEmpty()) return new Result(a, b, style.id(), player, null, null, round == 0 ? "no route" : "water too wide");
            path = new ArrayList<>(path);
            if (oa != ea) path.add(0, ea);                                 // straight out of the gate
            if (ob != eb) path.add(eb);
            line = BridgeRules.straighten(land, RoadRules.resample(RoadRules.smooth(path, 3), 1.0));
            int run = 0, was = wide.size();
            for (int k = 0; k <= line.size(); k += 2) {
                boolean wet = k < line.size() && t.roughWater((int) Math.floor(line.get(k)[0]), (int) Math.floor(line.get(k)[1])) != Integer.MIN_VALUE;
                if (wet) { run += 2; continue; }
                if (run > RoadRules.MAX_BRIDGE) wide.add(new int[]{(int) line.get(k - 2 - run / 2)[0], (int) line.get(k - 2 - run / 2)[1]});
                run = 0;
            }
            if (wide.size() > was) line = null;
        }
        if (line == null) return new Result(a, b, style.id(), player, null, null, "water too wide");
        int n = line.size();
        int[] px = new int[n], pz = new int[n];
        for (int k = 0; k < n; k++) { px[k] = (int) Math.round((line.get(k)[0] + 0.5) * 8); pz[k] = (int) Math.round((line.get(k)[1] + 0.5) * 8); }
        return new Result(a, b, style.id(), player, px, pz, null, BridgeRules.spans(t, line));
    }

    private static Optional<RoadState.Road> accept(ServerLevel level, Result r) {
        RoadState st = RoadState.get(level);
        PENDING.remove(r.a.compareTo(r.b) < 0 ? r.a + "|" + r.b : r.b + "|" + r.a);
        if (r.error != null) {
            RebuildRome.LOGGER.info("No road {} – {}: {}", r.a, r.b, r.error);
            st.markFailed(r.a, r.b);
            return Optional.empty();
        }
        if (st.between(r.a, r.b).isPresent()) return st.between(r.a, r.b);
        int[] ph = new int[r.px.length];
        java.util.Arrays.fill(ph, Integer.MIN_VALUE);
        var road = new RoadState.Road(UUID.randomUUID(), r.a, r.b, r.style, r.player, r.px, r.pz, ph,
                new BitSet(), r.player ? 0 : r.px.length, !r.player, level.getGameTime());
        road.spans = r.spans;
        st.add(road);
        RebuildRome.LOGGER.info("Road {} – {} planned: {} blocks", r.a, r.b, r.px.length);
        if (r.player) announceStart(level, road);
        level.players().forEach(io.github.iixtapout.rebuildrome.map.MapService::send);
        return Optional.of(road);
    }

    // ------------------------------------------------------------------ laying a stretch

    /** Extra points on each side of a stretch that shape its profile (bridges up to MAX_BRIDGE fit inside). */
    private static final int WINDOW = 90;
    /** Half width of the land a stretch may touch (cross-section + banks). */
    private static final int REACH = 12;

    /** True when every chunk the stretch [k0,k1) and its window can touch is loaded. */
    private static boolean loaded(ServerLevel level, RoadState.Road road, int w0, int w1) {
        long last = Long.MIN_VALUE;
        for (int k = w0; k < w1; k += 2) {
            for (int dx = -REACH; dx <= REACH; dx += REACH) {
                for (int dz = -REACH; dz <= REACH; dz += REACH) {
                    int cx = (road.px[k] + dx) >> 4, cz = (road.pz[k] + dz) >> 4;
                    long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
                    if (key == last) continue;
                    last = key;
                    if (!Chunks.ready(level, cx, cz)) return false;
                }
            }
        }
        return true;
    }

    /** The bridges a stretch has a part in are measured on the finished land as a whole; false while that is not there yet. */
    private static boolean measure(ServerLevel level, RoadState.Road road, int k0, int k1) {
        int n = road.points();
        for (int i = 0; i < road.spans.size(); i++) {
            BridgeRules.Span s = road.spans.get(i);
            if (s.measured() || s.k1() + 20 < k0 || s.k0() - 20 >= k1) continue;
            int from = Math.max(0, s.k0() - 18), to = Math.min(n - 1, s.k1() + 18), a = -1, b = -1, w = Integer.MIN_VALUE;
            if (!loaded(level, road, from, to + 1)) return false;
            LiveTerrain t = new LiveTerrain(level);
            for (int k = from; k <= to; k++) {
                int here = t.water(road.px[k], road.pz[k]);
                if (here == Integer.MIN_VALUE) continue;
                if (a < 0 || k - b > 24 && k < s.k0() + s.length() / 2) a = k;
                b = k;
                w = Math.max(w, here);
            }
            List<BridgeRules.Span> all = new ArrayList<>(road.spans);
            if (a < 0) all.remove(i--);
            else {
                int length = b - a + 1;
                var below = io.github.iixtapout.rebuildrome.sea.ShipService.on(level) ? io.github.iixtapout.rebuildrome.sea.ShipService.below(road.x(a), road.z(a), road.x(b), road.z(b)) : null;
                double mid = below == null ? length / 2.0 : BridgeRules.opening(length, below.mid());
                all.set(i, new BridgeRules.Span(a, b, w, true, below == null ? 0 : BridgeRules.lift(length, mid, below.outlines()), mid));
                if (b - a > 20) RebuildRome.LOGGER.info("[Roads] bridge of {} blocks from {} {} to {} {}", b - a + 1, road.px[a], road.pz[a], road.px[b], road.pz[b]);
            }
            road.spans = all;
        }
        return true;
    }

    /** Works out heights and cells of stretch {@code seg} with the real terrain and lays it. Returns the edits, −1 if the land for one of its bridges is not there yet. */
    static int laySegment(ServerLevel level, RoadState.Road road, int seg) {
        int n = road.points();
        int k0 = seg * RoadState.Road.SEG, k1 = Math.min(n, k0 + RoadState.Road.SEG);
        if (!measure(level, road, k0, k1)) return -1;
        int w0 = Math.max(0, k0 - WINDOW), w1 = Math.min(n, k1 + WINDOW);
        RoadStyle style = RoadStyle.byId(road.style);
        LiveTerrain t = new LiveTerrain(level);
        List<double[]> pts = new ArrayList<>();
        int[] preset = new int[w1 - w0];
        for (int k = w0; k < w1; k++) {
            pts.add(new double[]{road.x(k), road.z(k)});
            preset[k - w0] = road.ph[k];
        }
        int[] deck = null;
        int[][] along = new int[w1 - w0][];
        for (BridgeRules.Span s : road.spans) {
            if (!s.measured() || s.k1() < w0 || s.k0() >= w1) continue;
            if (deck == null) { deck = new int[w1 - w0]; java.util.Arrays.fill(deck, Integer.MIN_VALUE); }
            for (int k = Math.max(w0, s.k0()); k <= Math.min(w1 - 1, s.k1()); k++) {
                deck[k - w0] = BridgeRules.deck(s, k);
                along[k - w0] = new int[]{k - s.k0(), s.length(), (int) (2 * s.mid())};
            }
            for (int side = -1; side <= 1; side += 2) {                          // up to the bridge between walls of stone, not on a heap of earth
                int end = side < 0 ? s.k0() : s.k1(), top = BridgeRules.deck(s, end);
                for (int d = 1; d <= BridgeRules.RAMP; d++) {
                    final int k = end + side * d;
                    if (k < 1 || k >= n - 1) break;
                    int h = top - (int) Math.floor(0.8 * d), g = t.ground(road.px[k], road.pz[k]);
                    if (h <= 2 * g + 2 || road.spans.stream().anyMatch(o -> o != s && o.holds(k))) break;
                    if (k < w0 || k >= w1) continue;
                    deck[k - w0] = h;
                    along[k - w0] = new int[]{side < 0 ? -d : s.length() - 1 + d, s.length(), (int) (2 * s.mid())};
                }
            }
        }
        int[][] prof = RoadRules.profile(t, pts, preset, w0 == 0, w1 == n, deck);
        for (int k = 0; k < along.length; k++) {                                // brooks nobody knew of
            if (prof[1][k] == 0 || along[k] != null) continue;
            int b = k;
            while (b < along.length - 1 && prof[1][b + 1] == 1 && along[b + 1] == null) b++;
            for (int q = k; q <= b; q++) along[q] = new int[]{q - k, b - k + 1};
            k = b;
        }
        for (int k = k0; k < k1; k++) road.ph[k] = prof[0][k - w0];
        if (RebuildRome.LOGGER.isDebugEnabled() || Boolean.getBoolean("rebuildrome.roadDebug")) {
            int wet = 0;
            StringBuilder sb = new StringBuilder();
            for (int k = k0; k < k1; k += 8) sb.append(t.ground(road.px[k], road.pz[k])).append('/').append(t.water(road.px[k], road.pz[k]) == Integer.MIN_VALUE ? "-" : "w").append('/').append(road.ph[k] / 2).append(' ');
            for (int k = k0; k < k1; k++) if (prof[1][k - w0] == 1) wet++;
            RebuildRome.LOGGER.info("Road {} stretch {}: {} wet, ground/water/road: {}", road.id.toString().substring(0, 8), seg, wet, sb);
        }
        List<int[]> cells = new ArrayList<>();
        for (int[] c : RoadRules.cells(t, pts, prof[0], prof[1], style.pave(), style.curb(), style.shoulder(), along)) {
            int k = c[4] + w0;
            if (k < k0 || k >= k1) continue;
            c[4] = k;
            cells.add(c);
        }
        // furniture beside the road: milestones, lanterns, signposts
        List<int[]> signs = new ArrayList<>();
        for (int k = k0; k < k1; k++) {
            if (prof[1][k - w0] == 1) continue;   // not on bridges (their lanterns sit on the parapet)
            int me = style.milestoneEvery(), le = RoadStyle.LANTERN_EVERY;
            int part = -1, side = 1;
            if (k == 8 || k == n - 9 || (k % 500 == 250 && k < n - 100)) { part = RoadRules.SIGN; side = 1; }
            else if (k % me == me / 2 && k < n - 20) { part = RoadRules.MILESTONE; side = (k / me) % 2 == 0 ? 1 : -1; }
            else if (k % le == le / 2 && k > 10 && k < n - 10) { part = RoadRules.LANTERN; side = (k / le) % 2 == 0 ? 1 : -1; }
            if (part < 0) continue;
            double[] p0 = pts.get(Math.max(0, k - w0 - 2)), p1 = pts.get(Math.min(pts.size() - 1, k - w0 + 2));
            double dx = p1[0] - p0[0], dz = p1[1] - p0[1], len = Math.hypot(dx, dz);
            if (len == 0) continue;
            double off = style.shoulder() + (part == RoadRules.SIGN ? 1.5 : 1);
            int mx = (int) Math.floor(road.x(k) - dz / len * off * side);
            int mz = (int) Math.floor(road.z(k) + dx / len * off * side);
            cells.removeIf(c -> c[0] == mx && c[1] == mz);
            int[] cell = {mx, mz, t.ground(mx, mz) * 2, part, k, 0};
            if (part == RoadRules.SIGN) signs.add(cell); else cells.add(cell);
        }
        int edits = 0;
        long salt = road.id.getLeastSignificantBits();
        for (int[] c : cells) edits += RoadBuilder.build(level, style, salt, c);
        for (int[] c : signs) edits += signpost(level, road, c);
        road.built.set(seg);
        return edits + 1;
    }

    /** A signpost beside point k: one arm along the road to the far end, one back to where it came from. */
    private static int signpost(ServerLevel level, RoadState.Road road, int[] c) {
        int n = road.points(), k = c[4];
        int ahead = Math.min(n - 1, k + 6), back = Math.max(0, k - 6);
        double dx = road.x(ahead) - road.x(back), dz = road.z(ahead) - road.z(back);
        // which side of the road the sign stands on: left normal is (-dz, dx)
        double sx = c[0] + 0.5 - road.x(k), sz = c[1] + 0.5 - road.z(k);
        int side = (-dz * sx + dx * sz) >= 0 ? 1 : -1;
        String[] toB = {name(level, road.b), (n - 1 - k) + " m"};
        String[] toA = {name(level, road.a), k + " m"};
        return RoadBuilder.signBoard(level, RoadStyle.byId(road.style), c[0], c[1], Math.floorDiv(c[2], 2), dx, dz, side, toB, toA);
    }

    /** Real terrain of loaded chunks (laying happens on the server thread). */
    static final class LiveTerrain implements RoadRules.Terrain {
        final ServerLevel level;
        final Map<Long, int[]> cache = new HashMap<>();
        LiveTerrain(ServerLevel level) { this.level = level; }
        int[] column(int x, int z) {
            return cache.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> realColumn(level, x, z));
        }
        @Override public int ground(int x, int z) { return puddle(x, z) ? column(x, z)[1] : column(x, z)[0]; }
        @Override public int water(int x, int z) { return puddle(x, z) ? Integer.MIN_VALUE : column(x, z)[1]; }

        /** Shallow water in a marsh, or a hole of a block or two: the road goes over on a dam. */
        private boolean puddle(int x, int z) {
            int[] c = column(x, z);
            if (c[1] == Integer.MIN_VALUE || c[1] - c[0] > 2) return false;
            if (level.getBiome(new BlockPos(x, c[1], z)).unwrapKey().map(k -> k.location().getPath()).filter(p -> p.contains("marsh") || p.contains("swamp") || p.contains("nile") || p.contains("bog")).isPresent()) return true;
            return dry(x + 3, z) && dry(x - 3, z) || dry(x, z + 3) && dry(x, z - 3);
        }

        private boolean dry(int x, int z) { return column(x, z)[1] == Integer.MIN_VALUE; }
    }

    // ------------------------------------------------------------------ terrain for the planner

    private static final class Terrain implements RoadRules.Terrain {
        final RandomState rs;
        final int seaLevel;
        final net.minecraft.world.level.LevelHeightAccessor heights;
        final Map<Long, int[]> real = new HashMap<>();
        final List<int[]> rects = new ArrayList<>();      // minX, minZ, maxX, maxZ
        final List<int[]> circles = new ArrayList<>();    // x, z, r
        /** Planned cities: roads pass outside their walls. */
        final List<io.github.iixtapout.rebuildrome.city.CityState.City> cities = new ArrayList<>();
        final Map<Long, int[]> cache = new java.util.concurrent.ConcurrentHashMap<>();
        /** A place no road may cross, or null. */
        Area area;
        /** Set only for synchronous planning on the server thread: loaded chunks are read directly. */
        ServerLevel live;

        /** The drawn world, whose heights are known without asking the generator; null in others. */
        private io.github.iixtapout.rebuildrome.mare.MareMap drawn;

        Terrain(ServerLevel level) {
            this(level.getChunkSource().randomState(), level.getSeaLevel(), net.minecraft.world.level.LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight()));
            if (io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) drawn = io.github.iixtapout.rebuildrome.mare.MareWorld.map();
        }

        Terrain(RandomState rs, int seaLevel, net.minecraft.world.level.LevelHeightAccessor heights) {
            this.rs = rs;
            this.seaLevel = seaLevel;
            this.heights = heights;
        }

        int[] column(int x, int z) {
            long k = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
            int[] r = real.get(k);
            if (r != null) return r;
            if (live != null && Chunks.readyAt(live, x, z)) return cache.computeIfAbsent(k, q -> realColumn(live, x, z));
            // generated land: the quick estimate (the real heights are used when a stretch is laid)
            int g = roughGround(x, z);
            return new int[]{g, g < seaLevel - 1 ? seaLevel - 1 : Integer.MIN_VALUE};
        }

        /**
         * The generator lowers this density by so much below that of the finished land, so as never to guess too high. With 0 instead the land
         * seemed 6 to 8 blocks lower than it is, and low meadows a sea (measured over three worlds, 24.12.).
         */
        private static final double SURFACE = -0.703125;

        /** Wonders right beside one of the ends. */
        final java.util.Set<io.github.iixtapout.rebuildrome.mare.MareWorld.Wonder> near = new java.util.HashSet<>();
        final Map<Long, Integer> rough = new java.util.concurrent.ConcurrentHashMap<>();

        /**
         * Surface estimate from the noise router's smooth density (no caves, no jagged peaks): a few density
         * evaluations instead of a whole noise column. Good enough to choose the route; heights are exact later.
         */
        @Override public int roughGround(int x, int z) {
            long k = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
            int[] r = real.get(k);
            if (r != null) return r[0];
            if (live != null && Chunks.readyAt(live, x, z)) return column(x, z)[0];
            return rough.computeIfAbsent(k, q -> {
                if (drawn != null) return (int) Math.floor(drawn.surface(x + 0.5, z + 0.5));
                var f = io.github.iixtapout.rebuildrome.core.ColumnNoise.surface(rs);
                int top = heights.getMaxBuildHeight() - 8, bottom = heights.getMinBuildHeight() + 8;
                int y = top;
                while (y > bottom && f.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, y, z)) <= SURFACE) y -= 16;
                int lo = y, hi = Math.min(top, y + 16);   // solid at lo, air at hi
                while (hi - lo > 1) {
                    int mid = (lo + hi) >>> 1;
                    if (f.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, mid, z)) > SURFACE) lo = mid; else hi = mid;
                }
                return lo;
            });
        }

        @Override public int roughWater(int x, int z) {
            int[] r = real.get(((long) x << 32) ^ (z & 0xFFFFFFFFL));
            if (r != null) return r[1];
            if (live != null && Chunks.readyAt(live, x, z)) return column(x, z)[1];
            return roughGround(x, z) < seaLevel - 1 ? seaLevel - 1 : Integer.MIN_VALUE;
        }

        @Override public int ground(int x, int z) { return column(x, z)[0]; }
        @Override public int water(int x, int z) { return column(x, z)[1]; }

        @Override public boolean blocked(int x, int z) {
            if (area != null && (area.has(x, z) || area.has(x + 12, z) || area.has(x - 12, z) || area.has(x, z + 12) || area.has(x, z - 12))) return true;      // a way from point to point cuts corners
            for (int[] r : rects) if (x >= r[0] && x <= r[2] && z >= r[1] && z <= r[3]) return true;
            for (int[] c : circles) if (Math.hypot(x - c[0], z - c[1]) < c[2]) return true;
            for (var c : cities) if (io.github.iixtapout.rebuildrome.city.CityWalls.within(c, x, z, 12)) return true;
            if (drawn == null) return false;
            for (var w : io.github.iixtapout.rebuildrome.mare.MareWorld.wonders()) if (w.on(x, z, near.contains(w) ? -18 : 4)) return true;                  // the great harbours and other wonders have their place before they are built
            return io.github.iixtapout.rebuildrome.sea.Seaways.berth(x, z) || io.github.iixtapout.rebuildrome.sea.Seaways.lane(x, z);              // no bridge where the boats lie, none over the ways of the great ships
        }
    }

    /** The land as the world generator will make it (loaded chunks as they are): heights without loading anything. One per thread. */
    public static RoadRules.Terrain land(ServerLevel level) { return new Terrain(level); }

    /** The same for a generator without a world (tests over many seeds). */
    public static RoadRules.Terrain land(RandomState rs, int seaLevel, net.minecraft.world.level.LevelHeightAccessor heights) { return new Terrain(rs, seaLevel, heights); }

    /** A capital with a plan of its own: {@link Terrain#cities} keeps roads out. */
    private static boolean walled(ServerLevel level, Node n) { return n.settlement != null && io.github.iixtapout.rebuildrome.city.CityState.get(level).of(n.settlement.id()) != null; }

    private static Terrain terrain(ServerLevel level, Node a, Node b, int[] ea, int[] eb) {
        Terrain t = new Terrain(level);
        for (var c : io.github.iixtapout.rebuildrome.city.CityState.get(level).cities()) if (c.opened >= 0 || c.settlement != null) t.cities.add(c);
        for (Node n : nodes(level)) {
            if (n.key.equals(a.key) || n.key.equals(b.key)) continue;
            if (n.key.startsWith("k:")) t.circles.add(new int[]{n.center.getX(), n.center.getZ(), (n.maxX - n.minX) / 2 + 20});
            else if (walled(level, n)) continue;                              // its walls count, not the square of land around them
            else if (n.settlement != null) t.rects.add(new int[]{n.minX - 8, n.minZ - 8, n.maxX + 8, n.maxZ + 8});
            else t.circles.add(new int[]{n.center.getX(), n.center.getZ(), 48});
        }
        for (var w : io.github.iixtapout.rebuildrome.mare.MareWorld.wonders()) if (w.on(ea[0], ea[1], 24) || w.on(eb[0], eb[1], 24)) t.near.add(w);
        // the ends' own areas: the road may only touch them at the end point
        for (Node n : List.of(a, b)) {
            if (n.key.startsWith("p:") || n.key.startsWith("j:")) continue;
            if (n.key.startsWith("k:")) { t.circles.add(new int[]{n.center.getX(), n.center.getZ(), (n.maxX - n.minX) / 2 + 15}); continue; }
            if (walled(level, n)) continue;
            if (n.settlement != null) t.rects.add(new int[]{n.minX + 4, n.minZ + 4, n.maxX - 4, n.maxZ - 4});
            else t.circles.add(new int[]{n.center.getX(), n.center.getZ(), COLONY_END - 6});
        }
        for (var camp : BanditState.get(level).camps())
            if (!camp.cleared) t.circles.add(new int[]{camp.center.getX(), camp.center.getZ(), 30});
        for (var tomb : io.github.iixtapout.rebuildrome.tomb.TombState.get(level).tombs())
            t.circles.add(new int[]{tomb.center.getX(), tomb.center.getZ(), 30});
        // real terrain around the ends (already built settlements, flattened colony ground)
        for (int[] e : List.of(ea, eb))
            for (int dz = -28; dz <= 28; dz++)
                for (int dx = -28; dx <= 28; dx++) {
                    int x = e[0] + dx, z = e[1] + dz;
                    if (!Chunks.readyAt(level, x, z)) continue;
                    t.real.put(((long) x << 32) ^ (z & 0xFFFFFFFFL), realColumn(level, x, z));
                }
        return t;
    }

    /** {ground, water} of a loaded column, ignoring trees and plants. */
    public static int[] realColumn(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        int water = Integer.MIN_VALUE;
        while (p.getY() > level.getMinBuildHeight()) {
            BlockState s = level.getBlockState(p);
            if (!s.getFluidState().isEmpty() && s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
                if (water == Integer.MIN_VALUE) water = p.getY();
            } else if (!(s.isAir() || s.canBeReplaced() || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(net.minecraft.world.level.block.Blocks.BARRIER))) break;
            p.move(0, -1, 0);
        }
        return new int[]{p.getY(), water};
    }

    // ------------------------------------------------------------------ network rules

    /** Player roads: each colony to its other colonies and to friendly realms (trade, alliance, own provinces). */
    private static void linkColonies(ServerLevel level) {
        DiplomacyState ds = DiplomacyState.get(level);
        RoadState st = RoadState.get(level);
        List<Node> all = nodes(level);
        for (var colony : Integrations.colonies().colonies(level)) {
            Node cn = all.stream().filter(n -> n.key.equals(RoadState.colonyNode(colony.id()))).findFirst().orElse(null);
            if (cn == null) continue;
            Set<String> factions = new HashSet<>();
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                if (!Integrations.colonies().isMember(level, colony.id(), p)) continue;
                String pf = ds.playerFaction(p.getUUID());
                if (pf != null) factions.add(pf);
            }
            List<Node> friends = new ArrayList<>();
            for (Node n : all) {
                if (n == cn) continue;
                double d = Math.sqrt(n.center.distSqr(cn.center));
                if (d > RoadRules.MAX_LENGTH || d < 60 || n.key.startsWith("k:")) continue;
                if (n.settlement == null) { friends.add(n); continue; }   // own colonies (singleplayer: all colonies are Finn's)
                if (n.faction == null) continue;
                for (String pf : factions) {
                    Relation r = ds.relation(pf, n.faction);
                    if (pf.equals(n.faction) || r.status() == Relation.Status.TRADE || r.status() == Relation.Status.ALLIANCE) { friends.add(n); break; }
                }
            }
            friends.sort((x, y) -> Double.compare(x.center.distSqr(cn.center), y.center.distSqr(cn.center)));
            long have = st.roads().stream().filter(r -> r.touches(cn.key)).count();
            for (Node f : friends) {
                if (have >= PLAYER_ROADS_PER_COLONY) break;
                if (st.between(cn.key, f.key).isPresent()) continue;
                if (RoadNet.worth(level, cn, f) && schedule(level, cn, f, true)) have++;
            }
        }
    }

    // ------------------------------------------------------------------ ticking

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        Result r;
        while ((r = DONE.poll()) != null) accept(level, r);
        if (level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) return;   // tests drive roads themselves
        if (now % LINK_CHECK == 0) RoadNet.tick(level);
        if (now % PLAYER_CHECK == 37) linkColonies(level);
        if (now % BUILD_CHECK == 0) build(level, BUILD_BUDGET);
    }

    /** Points of a player road that the road builders have laid by now. */
    public static int progress(ServerLevel level, RoadState.Road road) {
        if (!road.player) return road.points();
        long days = (level.getGameTime() - road.planned);
        return (int) Math.min(road.points(), 30 + days * RoadRules.BUILD_PER_DAY / 24000);
    }

    /** Lays ready stretches whose land is loaded; returns the edits made. */
    public static int build(ServerLevel level, int budget) {
        RoadState st = RoadState.get(level);
        int edits = 0;
        List<int[]> sites = new ArrayList<>();                                // capitals still to be built: their ways are laid once the gates are known
        for (var c : io.github.iixtapout.rebuildrome.capital.CapitalState.get(level).all())
            if (c.settlement == null && c.site != null && c.definition() != null && c.phase != io.github.iixtapout.rebuildrome.capital.CapitalState.Phase.NOWHERE)
                sites.add(new int[]{c.site.getX(), c.site.getZ(), c.definition().radius() + 150});
        for (RoadState.Road road : st.roads()) {
            int progress = progress(level, road);
            if (road.player && progress != road.progress) { road.progress = progress; st.setDirty(); }
            if (road.player && !road.announced && progress >= road.points()) announceDone(level, road);
            if (road.complete()) continue;
            int n = road.points();
            List<int[]> near = new ArrayList<>();
            for (ServerPlayer p : level.players()) near.add(new int[]{p.getBlockX(), p.getBlockZ()});
            for (int seg = 0; seg < road.segments(); seg++) {
                if (road.built.get(seg)) continue;
                int mid = Math.min(n - 1, seg * RoadState.Road.SEG + RoadState.Road.SEG / 2);
                if (!near.isEmpty() && near.stream().allMatch(q -> Math.abs(q[0] - road.px[mid]) > 420 || Math.abs(q[1] - road.pz[mid]) > 420)) continue;      // far-off land is not there anyway
                if (sites.stream().anyMatch(q -> Math.hypot(q[0] - road.px[mid], q[1] - road.pz[mid]) < q[2])) continue;
                int k0 = seg * RoadState.Road.SEG, k1 = Math.min(n, k0 + RoadState.Road.SEG);
                if (!RoadRules.ready(k0, n, progress) || !RoadRules.ready(k1 - 1, n, progress)) continue;
                if (!loaded(level, road, Math.max(0, k0 - WINDOW), Math.min(n, k1 + WINDOW))) continue;   // the profile looks this far
                int laid = laySegment(level, road, seg);
                if (laid < 0) continue;
                edits += laid;
                st.setDirty();
                if (edits >= budget) return edits;
            }
        }
        return edits;
    }

    // ------------------------------------------------------------------ messages

    private static String name(ServerLevel level, String key) {
        if (key.startsWith("p:")) return "Mons";   // debug/test end point
        return node(level, key).map(Node::name).orElse("?");
    }

    private static void announceStart(ServerLevel level, RoadState.Road road) {
        String a = name(level, road.a), b = name(level, road.b);
        int days = (int) Math.ceil(road.points() / (double) RoadRules.BUILD_PER_DAY);
        level.players().forEach(p -> p.sendSystemMessage(Component.translatable("rebuildrome.road.started", a, b, road.points(), days)
                .withStyle(ChatFormatting.GRAY)));
    }

    private static void announceDone(ServerLevel level, RoadState.Road road) {
        road.announced = true;
        RoadState.get(level).setDirty();
        String a = name(level, road.a), b = name(level, road.b);
        level.players().forEach(p -> p.sendSystemMessage(Component.translatable("rebuildrome.road.finished", a, b).withStyle(ChatFormatting.GOLD)));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.road_finished", a, b);
    }

    public static Component describe(ServerLevel level, RoadState.Road r) {
        return Component.literal(name(level, r.a) + " – " + name(level, r.b) + ": " + r.points() + " Blöcke, "
                + r.style + ", " + (100 * r.built.cardinality() / Math.max(1, r.segments())) + " % gelegt"
                + (r.player ? ", Bau " + Math.min(100, 100 * progress(level, r) / r.points()) + " %" : ""));
    }

    // ------------------------------------------------------------------ for caravans

    /** Route along the road from node {@code from} to node {@code to}: x/z pairs, or empty if no road. */
    public static Optional<List<double[]>> route(ServerLevel level, String from, String to) {
        return RoadNet.way(level, from, to, true);
    }

    /** The same for armies: past the towns on the way, not through them. */
    public static Optional<List<double[]>> march(ServerLevel level, String from, String to) { return RoadNet.way(level, from, to, false); }
}
