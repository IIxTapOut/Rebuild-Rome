package io.github.iixtapout.rebuildrome.settlement.safety;

import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.plan.MainStreets;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * No monsters appear by themselves inside villages and cities, neither at night nor in dark houses. A few blocks before
 * the walls they may (config {@code settlements.spawnMargin}). Spawners, raids and everything that walks in are not touched.
 */
public final class SpawnGuard {
    private SpawnGuard() {}

    private static final int REFRESH = 200;
    /** Cellars and mines close to the surface belong to the city, caves further down do not. */
    private static final int CELLAR = 8;

    /** @param settlement id of the foreign settlement, null for a colony of the player */
    public record Place(UUID settlement, SafeZone zone) {}

    private record Cache(long time, List<Place> places) {}
    private static final Map<ResourceKey<Level>, Cache> caches = new HashMap<>();

    public static List<Place> places(ServerLevel level) {
        Cache c = caches.get(level.dimension());
        long now = level.getGameTime();
        if (c == null || now - c.time >= REFRESH || now < c.time) caches.put(level.dimension(), c = new Cache(now, compute(level)));
        return c.places;
    }

    /** Forgets the calculated areas (after founding, for tests). */
    public static void refresh() { caches.clear(); }

    private static List<Place> compute(ServerLevel level) {
        List<Place> out = new ArrayList<>();
        for (SettlementState s : SettlementManager.get(level).all()) out.add(new Place(s.id(), zone(s)));
        for (var c : Integrations.colonies().colonies(level)) {
            SafeZone z = zone(level, c.id());
            if (z != null) out.add(new Place(null, z));
        }
        return out;
    }

    /** Foreign settlement: its ring wall if it has one, otherwise the houses that stand. */
    static SafeZone zone(SettlementState s) {
        BlockPos o = s.planOrigin();
        List<double[]> points = new ArrayList<>();
        int low = s.center().getY();
        for (var p : s.plots()) {
            if (p.builtLevel() <= 0) continue;
            Rect r = p.footprint();
            points.addAll(SafeZone.corners(new Rect(o.getX() + r.minX(), o.getZ() + r.minZ(), o.getX() + r.maxX(), o.getZ() + r.maxZ())));
            if (p.floor() != SettlementState.PlotState.UNKNOWN_FLOOR) low = Math.min(low, p.floor());
        }
        if (s.plaza() != null) points.addAll(SafeZone.corners(new Rect(o.getX() + s.plaza().minX(), o.getZ() + s.plaza().minZ(), o.getX() + s.plaza().maxX(), o.getZ() + s.plaza().maxZ())));
        boolean ring = CultureRegistry.INSTANCE.all().entrySet().stream().anyMatch(e -> (e.getKey().toString().equals(s.culture()) || e.getKey().getPath().equals(s.culture()))
                && e.getValue().layout() == CultureDefinition.Layout.HILL_FORT);
        if (ring) for (int i = 0; i < 24; i++)
            points.add(new double[]{s.center().getX() + 0.5 + Math.cos(i * Math.PI / 12) * MainStreets.GATE_RADIUS, s.center().getZ() + 0.5 + Math.sin(i * Math.PI / 12) * MainStreets.GATE_RADIUS});
        return SafeZone.of(points, List.of(), low - CELLAR);
    }

    /** The player's city: what lies within the walls built from the Roma pack; without walls the ground around the buildings. */
    private static SafeZone zone(ServerLevel level, int colony) {
        List<Rect> houses = new ArrayList<>();
        int low = Integer.MAX_VALUE;
        for (var a : Integrations.colonies().buildingAreas(level, colony)) {
            houses.add(new Rect(Math.min(a[0].getX(), a[1].getX()), Math.min(a[0].getZ(), a[1].getZ()), Math.max(a[0].getX(), a[1].getX()), Math.max(a[0].getZ(), a[1].getZ())));
            low = Math.min(low, Math.min(a[0].getY(), a[1].getY()));
        }
        List<double[]> walls = new ArrayList<>();
        for (MonumentState.Site w : MonumentState.get(level).walls(colony)) {
            walls.addAll(SafeZone.corners(new Rect(w.pos().getX() - 4, w.pos().getZ() - 4, w.pos().getX() + 3, w.pos().getZ() + 3)));
            low = Math.min(low, w.pos().getY());
        }
        if (houses.isEmpty() && walls.isEmpty()) return null;
        if (walls.size() >= 4 * 8) return SafeZone.of(walls, houses, low - CELLAR);
        List<double[]> all = new ArrayList<>(walls);
        houses.forEach(r -> all.addAll(SafeZone.corners(r)));
        return SafeZone.of(all, List.of(), low - CELLAR);
    }

    /** The place whose ground this is, or null. */
    public static Place at(ServerLevel level, double x, double y, double z, double margin) {
        for (Place p : places(level)) if (p.zone.contains(x, y, z, margin)) return p;
        return null;
    }

    /** True if no monster may appear here. */
    public static boolean safe(ServerLevel level, double x, double y, double z) {
        return RRConfig.SPAWN_PROTECTION.get() && at(level, x, y, z, RRConfig.SPAWN_MARGIN.get()) != null;
    }

    private static boolean concerns(Entity e, MobSpawnType type) {
        if (!(e instanceof Enemy)) return false;
        return switch (type) {
            case NATURAL, CHUNK_GENERATION, PATROL, REINFORCEMENT, JOCKEY -> true;
            case EVENT -> e instanceof Zombie;                         // zombie siege of the vanilla villages; raids stay
            default -> false;
        };
    }

    public static void onPosition(MobSpawnEvent.PositionCheck e) {
        if (concerns(e.getEntity(), e.getSpawnType()) && e.getEntity().level() instanceof ServerLevel level && safe(level, e.getX(), e.getY(), e.getZ()))
            e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    /** Also catches what does not ask for the position first (phantoms, reinforcements). */
    public static void onSpawn(FinalizeSpawnEvent e) {
        if (concerns(e.getEntity(), e.getSpawnType()) && e.getEntity().level() instanceof ServerLevel level && safe(level, e.getX(), e.getY(), e.getZ()))
            e.setSpawnCancelled(true);
    }
}
