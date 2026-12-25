package io.github.iixtapout.rebuildrome.diplomacy.province;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Work;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceState.Province;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.MainStreets;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Roman buildings in conquered towns: where there is room for them beside the houses, and that they are really built as soon as somebody can see it. */
public final class ProvinceWorks {
    private ProvinceWorks() {}

    /** Beyond this nobody would say that a building belongs to the town. */
    private static final int REACH = 104, GAP = 4;
    private static final int[] DX = {0, -1, 0, 1}, DZ = {1, 0, -1, 0};

    /** Looked for in vain since the game was started: not again and again. */
    private static final Set<String> NO_ROOM = new HashSet<>();

    /** A building in the land: middle of its ground, quarter turns so that its front looks at the town. */
    public record Site(BlockPos middle, int turns) {}

    /** Builds what was ordered and does not stand yet, if the land is there. */
    public static void raise(ServerLevel level, SettlementState s, Province v) {
        for (Work w : Work.values()) {
            boolean broken = v.half.containsKey(w) && !v.raising.contains(w);                    // off when the world was left
            if (w.blueprint() == null || v.stands.containsKey(w) && !broken || !v.works.contains(w) && !v.building.containsKey(w) || NO_ROOM.contains(s.id() + w.id())) continue;
            if (PlacementQueue.pending() > 0 || !Chunks.around(level, s.center(), REACH + 24)) return;
            Optional<Blueprint> bp = BlueprintLocator.load("rebuildrome/roma/" + w.blueprint() + ".blueprint");
            Optional<Site> site = broken && bp.isPresent() ? Optional.of(new Site(v.stands.get(w), v.half.get(w)[0])) : bp.flatMap(b -> find(level, s, v, b));
            if (site.isEmpty()) {
                NO_ROOM.add(s.id() + w.id());
                RebuildRome.LOGGER.info("[Province] no room for {} at {}", w, s.name());
                continue;
            }
            BlockPos at = site.get().middle;
            v.stands.put(w, at);
            int[] how = v.half.computeIfAbsent(w, k -> new int[]{site.get().turns, Integer.MIN_VALUE});
            v.raising.add(w);
            ProvinceState.get(level).setDirty();
            PlacementQueue.submit(level, PlacementQueue.sequence(List.of(SettlementBuilder.alone(level, bp.get(), at, site.get().turns, Blocks.STONE_BRICKS.defaultBlockState(), new AtomicInteger(how[1]), how[1] != Integer.MIN_VALUE, f -> { how[1] = f; ProvinceState.get(level).setDirty(); }),
                    PlacementQueue.once("building stands", l -> { v.half.remove(w); v.raising.remove(w); ProvinceState.get(l).setDirty(); }),
                    PlacementQueue.snow(at, 40), PlacementQueue.once("light", l -> PlacementQueue.submit(l, PlacementQueue.light(at, 40))))));
            RebuildRome.LOGGER.info("[Province] {} is built at {} near {}", w, at.toShortString(), s.name());
            return;
        }
    }

    /** Level ground near the houses that belongs to nobody. */
    public static Optional<Site> find(ServerLevel level, SettlementState s, Province v, Blueprint bp) {
        BlockPos c = s.center();
        int from = 20, wall = MainStreets.GATE_RADIUS;
        if (s.capital()) {                                                                     // a planned city within walls: outside of them
            from = 14 + CapitalState.get(level).all().stream().filter(q -> s.id().equals(q.settlement) && q.definition() != null).mapToInt(q -> q.definition().radius()).findFirst().orElse(120);
            wall = 0;
        }
        Site best = null;
        double least = Double.MAX_VALUE;
        for (int r = from; r <= from + REACH - 20; r += 6) for (int k = 0; k < r / 2; k++) {
            double a = k * 4 * Math.PI / r;
            int x = c.getX() + (int) Math.round(Math.cos(a) * r), z = c.getZ() + (int) Math.round(Math.sin(a) * r);
            int turns = Math.abs(c.getX() - x) > Math.abs(c.getZ() - z) ? c.getX() < x ? 1 : 3 : c.getZ() > z ? 0 : 2;
            int sx = (turns & 1) == 0 ? bp.sizeX() : bp.sizeZ(), sz = (turns & 1) == 0 ? bp.sizeZ() : bp.sizeX(), hx = sx / 2 + GAP, hz = sz / 2 + GAP;
            if (!Chunks.ready(level, x - hx - 12, z - hz - 12, x + hx + 12, z + hz + 12)) continue;
            double far = Math.hypot(Math.max(0, Math.abs(x - c.getX()) - hx), Math.max(0, Math.abs(z - c.getZ()) - hz)), out = Math.hypot(Math.abs(x - c.getX()) + hx, Math.abs(z - c.getZ()) + hz);
            if (wall > 0 && out > wall - 4 && far < wall + 6 || taken(s, v, x - hx, z - hz, x + hx, z + hz)) continue;
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            boolean dry = true;
            for (int i = -2; i <= 2 && dry; i++) for (int j = -2; j <= 2 && dry; j++) {
                int[] g = RoadService.realColumn(level, x + i * (hx + 2) / 2, z + j * (hz + 2) / 2);
                dry = g[1] == Integer.MIN_VALUE;
                low = Math.min(low, g[0]);
                high = Math.max(high, g[0]);
            }
            if (!dry || high - low > 11) continue;
            double cost = r + (high - low) * 7;
            if (cost < least) { least = cost; best = new Site(new BlockPos(x, RoadService.realColumn(level, x, z)[0], z), turns); }
        }
        return Optional.ofNullable(best);
    }

    /** Houses, streets and the square of the town, and what the Romans have built already. */
    private static boolean taken(SettlementState s, Province v, int x0, int z0, int x1, int z1) {
        BlockPos o = s.planOrigin();
        for (var q : s.plots()) {
            var r = q.footprint();
            if (o.getX() + r.maxX() >= x0 && o.getX() + r.minX() <= x1 && o.getZ() + r.maxZ() >= z0 && o.getZ() + r.minZ() <= z1) return true;
        }
        var g = s.plaza();
        if (g != null && o.getX() + g.maxX() >= x0 && o.getX() + g.minX() <= x1 && o.getZ() + g.maxZ() >= z0 && o.getZ() + g.minZ() <= z1) return true;
        if (s.roads() != null) for (int z = Math.max(0, z0 - o.getZ()); z <= Math.min(s.gridDepth() - 1, z1 - o.getZ()); z++) for (int x = Math.max(0, x0 - o.getX()); x <= Math.min(s.gridWidth() - 1, x1 - o.getX()); x++)
            if (s.roads().get(z * s.gridWidth() + x)) return true;
        for (BlockPos p : v.stands.values()) if (p.getX() >= x0 - 26 && p.getX() <= x1 + 26 && p.getZ() >= z0 - 26 && p.getZ() <= z1 + 26) return true;
        return false;
    }

    static void forget(UUID town) { NO_ROOM.removeIf(k -> k.startsWith(town.toString())); }
}
