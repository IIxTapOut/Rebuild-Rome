package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan.Promenade;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;

import java.util.ArrayList;
import java.util.List;

/**
 * Trees, statues, fountains, benches and fires along the broad streets of a city, the same on both sides (docs/systeme/rom.md, "Prachtstraßen";
 * pieces: tools/roma/aeterna_via.py). Where a street branches off, a door opens, an arch stands or a step crosses the street, there is nothing.
 */
public final class Avenue {
    private Avenue() {}

    static final String FOLDER = "rebuildrome/rome/via/";
    private static final java.util.Map<String, Boolean> OWN = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whose city it is: a drawn city goes by its own name, its streets tell. */
    private static String culture(String people) { return CityStyle.of(people).road().id(); }

    /** The peoples have their own trees, statues, fires and wells under the same names (tools/roma/via_gentium.py); what one lacks comes from Rome. */
    static String own(String people, String name) {
        String own = culture(people) + "/" + name;
        return OWN.computeIfAbsent(own, k -> BlueprintLocator.exists(FOLDER + k + ".blueprint")) ? own : name;
    }

    /** One of them: middle column of the plan and quarter turns; its front looks at the road. */
    public record Item(String piece, int x, int z, int turns, int level) {}

    /** A statue, fountain or fire that can make way for another monument; {@code room}: 1 = three blocks each way, 2 = five, 3 = eleven along the road. */
    public record Place(Item item, int room) {}

    private record Kind(String piece, int along, int across) {}

    private static final Kind PINE1 = new Kind("pinus1", 1, 1), PINE2 = new Kind("pinus2", 1, 1), CYPRESS1 = new Kind("cupressus1", 1, 1), CYPRESS2 = new Kind("cupressus2", 1, 1), SLIM = new Kind("cupressus_parva", 1, 1),
            FIRE = new Kind("candelabrum", 1, 1), BENCH = new Kind("sedes", 2, 1), FOUNTAIN = new Kind("fons", 2, 2),
            STATUE1 = new Kind("statua1", 1, 1), STATUE2 = new Kind("statua2", 1, 1), STATUE3 = new Kind("statua3", 1, 1), STATUE4 = new Kind("statua4", 1, 1);
    private static final Kind RIDER = new Kind("", 5, 2);
    /** Order in which they follow each other, for a wide and for a narrow promenade. */
    private static final Kind[] WIDE = {PINE1, STATUE2, CYPRESS1, BENCH, PINE2, FIRE, CYPRESS1, FOUNTAIN, PINE1, STATUE4, CYPRESS1, BENCH, PINE2, FIRE, CYPRESS1, STATUE1},
            NARROW = {CYPRESS2, FIRE, SLIM, BENCH, CYPRESS2, STATUE3, SLIM, BENCH};
    /** On the Nile the way to the temples runs between sphinxes. */
    private static final Kind[] SPHINXES = {PINE1, STATUE2, STATUE1, PINE2, STATUE2, STATUE1, FIRE, PINE1, STATUE2, FOUNTAIN, STATUE1, PINE2, BENCH, STATUE2, STATUE1, STATUE4};
    private static final int EVERY = 7;

    public static List<Item> items(CityPlan p, String people) { return items(p, people, null); }

    /** Where statues, fountains and fires stand. */
    public static List<Place> places(CityPlan p) {
        List<Place> out = new ArrayList<>();
        items(p, CityCatalog.ROMAN, out);
        return out;
    }

    private static List<Item> items(CityPlan p, String people, List<Place> places) {
        List<Item> out = new ArrayList<>();
        for (Promenade r : p.promenades) {
            int width = (r.alongX() ? r.rect().sizeZ() : r.rect().sizeX()) / 2 - r.road();
            if (width < 3) continue;
            Kind[] row = width < 5 ? NARROW : culture(people).equals("egyptian") ? SPHINXES : WIDE;
            int axis = r.alongX() ? r.rect().centerZ() : r.rect().centerX(), from = r.alongX() ? r.rect().minX() : r.rect().minZ(), to = r.alongX() ? r.rect().maxX() : r.rect().maxZ();
            int middle = r.alongX() ? p.cx : p.cz;
            if (middle < from || middle > to) middle = (from + to) / 2;
            for (int k = -(middle - from) / EVERY; k <= (to - middle) / EVERY; k++) {
                int t = middle + k * EVERY;
                Kind kind = row[Math.floorMod(Math.abs(k), row.length)];
                for (int side = -1; side <= 1; side += 2) {
                    int a = axis + side * (r.road() + 1 + (width - 1) / 2), x = r.alongX() ? t : a, z = r.alongX() ? a : t;
                    if (!free(p, r, kind, t, side, axis, width, from, to)) continue;
                    Item i = new Item(kind.piece, x, z, r.alongX() ? side < 0 ? 0 : 2 : side < 0 ? 3 : 1, p.level[z * p.w + x]);
                    out.add(i);
                    if (places != null && (kind.piece.startsWith("statua") || kind == FOUNTAIN || kind == FIRE))
                        places.add(new Place(i, !free(p, r, FOUNTAIN, t, side, axis, width, from, to) ? 1 : free(p, r, RIDER, t, side, axis, width, from, to) ? 3 : 2));
                }
            }
        }
        return out;
    }

    private static boolean free(CityPlan p, Promenade r, Kind kind, int t, int side, int axis, int width, int from, int to) {
        if (t - kind.along < from + 3 || t + kind.along > to - 3) return false;
        int mid = axis + side * (r.road() + 1 + (width - 1) / 2), edge = axis + side * (r.road() + width + 1);
        for (int k = -kind.along - 1; k <= kind.along + 1; k++) {
            int ex = r.alongX() ? t + k : edge, ez = r.alongX() ? edge : t + k;
            if (p.use[ez * p.w + ex] == CityPlan.STREET) return false;     // a street branches off here
            for (int q = -kind.across; q <= kind.across; q++) {
                int x = r.alongX() ? t + k : mid + q, z = r.alongX() ? mid + q : t + k;
                if (p.use[z * p.w + x] != CityPlan.STREET || p.level[z * p.w + x] != p.level[(r.alongX() ? mid * p.w + t : t * p.w + mid)] || p.promenade(x, z) == null) return false;
            }
        }
        for (Lot l : p.lots) {                                             // free sight and way to a door
            int door = r.alongX() ? l.doorX() : l.doorZ(), away = Math.abs((r.alongX() ? l.doorZ() : l.doorX()) - edge);
            if ((l.side() % 2 == 0) == r.alongX() && away <= 4 && Math.abs(door - t) <= kind.along + (l.wish().front() > 30 ? 5 : 2)) return false;
        }
        for (CityPlan.Arch a : p.arches) if (Math.abs((r.alongX() ? a.x() : a.z()) - t) <= kind.along + 5 && Math.abs((r.alongX() ? a.z() : a.x()) - axis) < 5) return false;
        return true;
    }

    /** Sets them all down; the streets have to be paved, and the houses built, so that no crown is cut in half by a wall. */
    public static PlacementQueue.Job plant(ServerLevel level, CityState.City city) {
        List<PlacementQueue.Job> jobs = new ArrayList<>();
        for (Item i : items(city.plan, city.people)) jobs.add(PlacementQueue.lazy("avenue", () -> {
            var job = piece(level, own(city.people, i.piece), new BlockPos(city.x0 + i.x, i.level, city.z0 + i.z), i.turns);
            return job == null ? PlacementQueue.noop() : job;
        }));
        return PlacementQueue.sequence(jobs);
    }

    /** Takes away what of a piece stands above the ground. */
    public static PlacementQueue.Job clear(ServerLevel level, String name, BlockPos ground, int turns) {
        Blueprint b = BlueprintLocator.load(FOLDER + name + ".blueprint").orElse(null);
        if (b == null) return PlacementQueue.noop();
        Rotation rot = Rotation.values()[turns & 3];
        int[] a = BlueprintPlacer.rotate(b.anchor()[0], b.anchor()[2], b, rot);
        return PlacementQueue.once("clear " + name, l -> {
            for (int y = b.sizeY() - 1; y > b.groundLevel(); y--) for (int z = 0; z < b.sizeZ(); z++) for (int x = 0; x < b.sizeX(); x++) {
                String id = b.palette().get(b.paletteIndex(x, y, z)).getString("Name");
                if (id.endsWith(":air") || id.startsWith("structurize:")) continue;
                int[] q = BlueprintPlacer.rotate(x, z, b, rot);
                l.setBlock(ground.offset(q[0] - a[0], y - b.groundLevel(), q[1] - a[1]), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        });
    }

    /** A piece with its middle over a block of the ground. */
    public static PlacementQueue.Job piece(ServerLevel level, String name, BlockPos ground, int turns) {
        Blueprint b = BlueprintLocator.load(FOLDER + name + ".blueprint").orElse(null);
        if (b == null) return null;
        Rotation rot = Rotation.values()[turns & 3];
        int[] a = BlueprintPlacer.rotate(b.anchor()[0], b.anchor()[2], b, rot);
        return PlacementQueue.blueprint(BlueprintPlacer.prepare(level, b, ground.offset(-a[0], 0, -a[1]), rot));
    }
}
