package io.github.iixtapout.rebuildrome.life;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** A village or town of another people as a {@link Place}: its lanes, its green and the houses along them. */
public final class VillagePlace implements Place {
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    /** The land around the houses that belongs to the map. */
    private static final int EDGE = 4;

    private final ServerLevel level;
    private final SettlementState s;
    private final String folk;
    private int version;
    private boolean[] walk = new boolean[0];

    public VillagePlace(ServerLevel level, SettlementState s) {
        this.level = level;
        this.s = s;
        folk = folk(s.culture());
    }

    /** Whose clothes a people wears (tools/townsfolk.py); empty = those of the Mediterranean, tunic and mantle. */
    public static String folk(String culture) {
        return switch (culture) { case "gallic", "germanic", "thracian", "illyrian", "scythian" -> "north"; case "egyptian" -> "nile"; case "carthaginian" -> "punic"; default -> ""; };
    }

    SettlementState village() { return s; }

    static boolean near(SettlementState s, ServerPlayer p) {
        int x = p.getBlockX() - s.planOrigin().getX(), z = p.getBlockZ() - s.planOrigin().getZ();
        return s.gridWidth() > 0 && x > -40 && z > -40 && x < s.gridWidth() + 40 && z < s.gridDepth() + 40;
    }

    @Override public int x0() { return s.planOrigin().getX() - EDGE; }
    @Override public int z0() { return s.planOrigin().getZ() - EDGE; }
    @Override public int w() { return s.gridWidth() + 2 * EDGE; }
    @Override public int d() { return s.gridDepth() + 2 * EDGE; }
    @Override public String folk() { return folk; }

    @Override public boolean busy() { return s.works() != null && s.works().running; }

    @Override
    public int version() {
        int v = 31 * s.builtTier() + (s.works() == null ? 1 : 0);
        for (var p : s.plots()) v = 31 * v + p.builtLevel();
        if (v != version) { version = v; mark(); }
        return version;
    }

    private void mark() {
        int w = w();
        walk = new boolean[w * d()];
        boolean[] roads = s.roadMask();
        for (int i = 0; i < roads.length; i++) if (roads[i]) walk[(i / s.gridWidth() + EDGE) * w + i % s.gridWidth() + EDGE] = true;
        if (s.plaza() != null) fill(s.plaza());
        for (var p : s.plots()) {                                        // from the door to the lane
            if (p.builtLevel() <= 0) continue;
            int side = side(p), x = doorX(p) + EDGE, z = doorZ(p) + EDGE;
            for (int k = 1; k <= 9; k++) {
                int mx = x + DX[side] * k, mz = z + DZ[side] * k;
                if (mx < 1 || mz < 1 || mx >= w - 1 || mz >= d() - 1) break;
                boolean there = k > 1 && walk[mz * w + mx];
                for (int o = -1; o <= 1; o++) walk[(mz + DX[side] * o) * w + mx + DZ[side] * o] = true;
                if (there) break;
            }
        }
        for (var p : s.plots()) if (p.builtLevel() > 0) {                 // nobody walks through houses
            Rect r = p.footprint();
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) if (inGrid(x, z)) walk[(z + EDGE) * w + x + EDGE] = false;
        }
    }

    private boolean inGrid(int x, int z) { return x >= -EDGE && z >= -EDGE && x < s.gridWidth() + EDGE && z < s.gridDepth() + EDGE; }

    private void fill(Rect r) {
        for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) if (inGrid(x, z)) walk[(z + EDGE) * w() + x + EDGE] = true;
    }

    /** All blueprints show their front to the south, unrotated. */
    private static int side(SettlementState.PlotState p) { return 2 + p.rotation() & 3; }

    private static int doorX(SettlementState.PlotState p) { Rect r = p.footprint(); return switch (side(p)) { case 1 -> r.maxX(); case 3 -> r.minX(); default -> r.centerX(); }; }
    private static int doorZ(SettlementState.PlotState p) { Rect r = p.footprint(); return switch (side(p)) { case 0 -> r.minZ(); case 2 -> r.maxZ(); default -> r.centerZ(); }; }

    @Override
    public int walk(int column) {
        if (column >= walk.length || !walk[column]) return NO;
        int x = x0() + column % w(), z = z0() + column / w(), mid = s.center().getY();
        if (!Chunks.readyAt(level, x, z)) return mid;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        return Math.abs(y - mid) > 24 ? NO : y;
    }

    @Override
    public List<Building> buildings() {
        List<Building> out = new ArrayList<>();
        int ox = s.planOrigin().getX(), oz = s.planOrigin().getZ();
        for (var p : s.plots()) {
            Use u = use(p.blueprintId());
            if (p.builtLevel() <= 0 || u == null) continue;
            Rect r = p.footprint();
            out.add(new Building(u, ox + doorX(p), oz + doorZ(p), side(p), p.floor() == SettlementState.PlotState.UNKNOWN_FLOOR ? s.center().getY() : p.floor(), ox + r.minX(), oz + r.minZ(), ox + r.maxX(), oz + r.maxZ(), p.blueprintId()));
        }
        return out;
    }

    /** Null for fields, groves and pens: there is no door to them. */
    private static Use use(String id) {
        if (has(id, "house", "hut", "villa", "yurt", "tent", "chief", "nomarch", "byrsa", "townhall")) return Use.HOME;
        if (has(id, "tavern", "mead_hall", "sabaia")) return Use.INN;
        if (has(id, "temple", "sanctuary", "shrine", "chapel", "asklepieion", "library")) return Use.SIGHT;
        if (has(id, "granary")) return Use.STORE;
        if (has(id, "bath")) return Use.BATHS;
        if (has(id, "orchard", "vineyard", "grove", "garden", "pen", "yard", "field", "corral", "kurgan", "warriors", "racks", "altar", "nemeton", "tophet", "pyramid", "tombs", "bog", "cemetery", "capital/", "wagon", "watch", "tower", "lookout")) return null;
        return Use.WORK;
    }

    private static boolean has(String id, String... parts) {
        for (String p : parts) if (id.contains(p)) return true;
        return false;
    }

    /** Where people stand about: on the green, some talking, some looking on, children at play. */
    @Override
    public List<int[]> spots() {
        List<int[]> out = new ArrayList<>();
        Rect r = s.plaza();
        if (r == null) return out;
        int cx = s.planOrigin().getX() + r.centerX(), cz = s.planOrigin().getZ() + r.centerZ(), y = s.center().getY() + 1, a = Math.max(2, Math.min(r.sizeX(), r.sizeZ()) / 2 - 3);
        for (int k = 0; k < 10; k++) {
            double t = k * Math.PI / 5 + 0.3, f = k % 2 == 0 ? 1 : 0.6;
            int x = cx + (int) Math.round(Math.cos(t) * a * f), z = cz + (int) Math.round(Math.sin(t) * a * f);
            out.add(new int[]{(k % 5 == 4 ? Spot.Kind.PLAY : k % 2 == 0 ? Spot.Kind.TALK : Spot.Kind.VIEW).ordinal(), x, y, z, (int) Math.toDegrees(Math.atan2(x - cx, cz - z))});
        }
        for (var p : s.plots()) if (p.builtLevel() > 0 && has(p.blueprintId(), "temple", "sanctuary", "shrine", "chapel")) {
            int side = side(p);
            out.add(new int[]{Spot.Kind.PRAY.ordinal(), s.planOrigin().getX() + doorX(p) + DX[side] * 2, y, s.planOrigin().getZ() + doorZ(p) + DZ[side] * 2, new int[]{0, 90, 180, 270}[side]});
        }
        return out;
    }

    @Override
    public List<int[]> gates() {
        List<int[]> out = new ArrayList<>();
        for (var e : io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.exits(s.roadMask(), s.gridWidth(), s.gridDepth(), s.center().getX() - s.planOrigin().getX(), s.center().getZ() - s.planOrigin().getZ(),
                io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS, Math.max(s.gridWidth(), s.gridDepth()))) out.add(new int[]{e.x() + EDGE, e.z() + EDGE});
        return out;
    }

    @Override public int tier() { return s.tier(); }
    @Override public int citizens() { return 0; }

    /** Tests: {houses one could live in or work at, those whose door somebody finds, marked places on open ground, ways out}. */
    public int[] survey() {
        version();
        WalkMap map = new WalkMap(w(), d());
        for (int i = 0; i < walk.length; i++) {
            int g = walk(i);
            double y = g == NO ? Double.NaN : io.github.iixtapout.rebuildrome.military.tactics.FormationService.ground(level, x0() + i % w() + 0.5, z0() + i / w() + 0.5, g + 1);
            if (!Double.isNaN(y) && y <= g + 2.2) map.feet[i] = (float) y;
        }
        int doors = 0, spots = 0, ways = 0;
        for (Building b : buildings()) if (Door.find(level, this, map, b) != null) doors++;
        for (int[] q : spots()) if (map.open(q[1] - x0(), q[3] - z0())) spots++;
        for (int[] q : gates()) if (map.open(q[0], q[1])) ways++;
        return new int[]{buildings().size(), doors, spots, ways};
    }

    /** Whoever is at war with this people sees nobody but its soldiers. */
    @Override
    public boolean alarm(ServerLevel level) {
        DiplomacyState ds = DiplomacyState.get(level);
        if (s.factionId() == null) return false;
        for (ServerPlayer p : level.players()) if (near(s, p)) {
            String f = ds.playerFaction(p.getUUID());
            if (f != null && !f.equals(s.factionId()) && ds.relation(f, s.factionId()).war()) return true;
        }
        return false;
    }
}
