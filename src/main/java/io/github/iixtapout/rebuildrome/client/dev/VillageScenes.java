package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.road.RoadState;
import io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService;
import io.github.iixtapout.rebuildrome.settlement.SettlementService;
import io.github.iixtapout.rebuildrome.settlement.plan.MainStreets;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Settlements, their gates and the roads between them in the real world, for the console autotest (dev only). */
final class VillageScenes {
    private VillageScenes() {}

    private static final List<SettlementState> VILLAGES = new ArrayList<>();
    private static BlockPos start;
    /** Local frame of the camera: a point on the ground and the direction "out". */
    private static Vec3 origin = Vec3.ZERO;
    private static double dx = 0, dz = 1;

    static Vec3 at(double out, double right, double up) {
        return origin.add(dx * out - dz * right, up, dz * out + dx * right);
    }

    /** A point in the coordinates of building {@code n} of the gallery (as in its generator). */
    static Vec3 inBuilding(int n, double x, double y, double z) {
        int[] g = GALLERY.get(n);
        return new Vec3(g[0] + x + 0.5, g[1] + y, g[2] + z + 0.5);
    }

    static void run(ServerLevel level, ServerPlayer player, String line) {
        String[] a = line.split("\\s+");
        switch (a[0]) {
            case "village" -> village(level, player, a[1], Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]));
            case "link" -> link(level);
            case "walk" -> walk(level);
            case "grow" -> SettlementGrowthService.growNow(level, VILLAGES.get(Integer.parseInt(a[1])));
            case "gate" -> gate(level, VILLAGES.get(Integer.parseInt(a[1])), Integer.parseInt(a[2]));
            case "centre" -> {
                BlockPos c = VILLAGES.get(Integer.parseInt(a[1])).center();
                origin = Vec3.atBottomCenterOf(io.github.iixtapout.rebuildrome.military.Duty.surface(level, c.getX(), c.getZ()));
                dx = 0;
                dz = 1;
            }
            case "roadpoint" -> {                                      // a place on the first road: 0 = start, 1 = end
                var r = RoadState.get(level).roads().iterator().next();
                int k = (int) Math.min(r.points() - 9, Double.parseDouble(a[1]) * (r.points() - 1));
                origin = new Vec3(r.px[k] + 0.5, r.ph[k] / 2.0 + 1, r.pz[k] + 0.5);
                int ex = r.px[k + 8] - r.px[k], ez = r.pz[k + 8] - r.pz[k];
                dx = Math.abs(ex) >= Math.abs(ez) ? Integer.signum(ex) : 0;
                dz = dx == 0 ? Integer.signum(ez) : 0;
            }
            case "army" -> army(level, Double.parseDouble(a[1]));
            case "column" -> {                                         // look at the army: "out" = direction of march
                var c = io.github.iixtapout.rebuildrome.military.campaign.CampaignState.get(level).campaigns().get(0);
                // the autotest player is a spectator and does not call armies into the world
                io.github.iixtapout.rebuildrome.military.campaign.CampaignService.materialize(level, c, VILLAGES.get(0));
                double[] p = c.position(), q = c.at(c.done + 3);
                StringBuilder at = new StringBuilder();
                for (java.util.UUID u : c.soldiers) if (level.getEntity(u) instanceof net.minecraft.world.entity.Mob m)
                    at.append(String.format(java.util.Locale.ROOT, " %.0f%s", Math.hypot(m.getX() - p[0], m.getZ() - p[1]), m.isPassenger() ? "r" : ""));
                RebuildRome.LOGGER.info("[Console] army {} at {} of {}, closed up {}, halt {}, distances to the head:{}", c.phase, (int) c.done, (int) c.length, c.closedUp, c.halt, at);
                double len = Math.max(0.01, Math.hypot(q[0] - p[0], q[1] - p[1]));
                BlockPos look = c.camp != null ? c.camp.center : BlockPos.containing(p[0], 0, p[1]);
                origin = Vec3.atBottomCenterOf(io.github.iixtapout.rebuildrome.military.Duty.surface(level, look.getX(), look.getZ()));
                dx = (q[0] - p[0]) / len;
                dz = (q[1] - p[1]) / len;
            }
            case "gallery" -> gallery(level, player, a[1].split(","));
            case "building" -> {                                       // look <n>: origin = front centre of building n, "out" = towards the viewer (south)
                int[] g = GALLERY.get(Integer.parseInt(a[1]));
                origin = new Vec3(g[0] + g[3] / 2.0, g[1] + 1, g[2] + g[4]);
                dx = 0;
                dz = 1;
            }
            default -> { }
        }
    }

    /** {x, y, z, sizeX, sizeZ, sizeY} of the buildings on show. */
    private static final List<int[]> GALLERY = new ArrayList<>();

    /** Places blueprints side by side on a lawn high above the ground; repeating it shows edited files (no restart). */
    private static void gallery(ServerLevel level, ServerPlayer player, String[] paths) {
        if (start == null) start = player.blockPosition();
        int y = 200, x = start.getX() - 40, z = start.getZ();
        for (int[] g : GALLERY)
            for (int dx = -3; dx < g[3] + 3; dx++) for (int dz = -3; dz < g[4] + 3; dz++) for (int dy = 0; dy < g[5] + 4; dy++)
                level.setBlock(new BlockPos(g[0] + dx, y + dy, g[2] + dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(x, y, z, x, y, z).inflate(120)).forEach(net.minecraft.world.entity.Entity::discard);
        GALLERY.clear();
        for (String p : paths) {
            var bp = io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load((p.startsWith("minecolonies/") || p.startsWith("byzantine/") ? "" : "rebuildrome/") + p + ".blueprint");
            if (bp.isEmpty()) { RebuildRome.LOGGER.error("[Console] no blueprint {}", p); GALLERY.add(new int[]{x, y, z, 5, 5, 5}); continue; }
            var b = bp.get();
            int z0 = z - b.sizeZ(), low = y - b.groundLevel();               // layers below the ground go into it
            for (int dx = -6; dx < b.sizeX() + 6; dx++) for (int dz = -6; dz < b.sizeZ() + 14; dz++) {
                for (int dy = -4; dy < 0; dy++) level.setBlock(new BlockPos(x + dx, y + dy, z0 + dz), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(new BlockPos(x + dx, y, z0 + dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.place(level, b, new BlockPos(x, y, z0), net.minecraft.world.level.block.Rotation.NONE);
            GALLERY.add(new int[]{x, low, z0, b.sizeX(), b.sizeZ(), b.sizeY()});
            x += b.sizeX() + 8;
        }
        RebuildRome.LOGGER.info("[Console] gallery: {} buildings", GALLERY.size());
    }

    private static void village(ServerLevel level, ServerPlayer player, String culture, int tier, int ox, int oz) {
        if (start == null || ox == 0 && oz == 0) start = player.blockPosition();                  // 0 0 = here
        // try a few spots: the site must be dry and buildable
        for (int t = 0; t < 40; t++) {
            int x = start.getX() + ox + (t % 7 - 3) * 24 * (t > 0 ? 1 : 0), z = start.getZ() + oz + (t / 7) * 32;
            for (int cx = -5; cx <= 5; cx++) for (int cz = -5; cz <= 5; cz++) {
                level.setChunkForced((x >> 4) + cx, (z >> 4) + cz, true);
                level.getChunk((x >> 4) + cx, (z >> 4) + cz);
            }
            BlockPos c = new BlockPos(x, RoadService.realColumn(level, x, z)[0] + 1, z);
            if (RoadService.realColumn(level, x, z)[1] != Integer.MIN_VALUE) continue;
            var f = SettlementService.found(level, c, culture, tier, 77L + VILLAGES.size(), 8);
            if (f.isEmpty()) continue;
            VILLAGES.add(f.get().state());
            RebuildRome.LOGGER.info("[Console] village {} ({}) at {}", f.get().state().name(), culture, c);
            return;
        }
        RebuildRome.LOGGER.warn("[Console] no site for {}", culture);
    }

    /** The first village sends its army against the second; it appears after {@code share} of the way. */
    private static void army(ServerLevel level, double share) {
        var from = VILLAGES.get(0);
        var to = VILLAGES.get(1);
        io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.set(level, from.factionId(), to.factionId(),
                io.github.iixtapout.rebuildrome.diplomacy.Relation.NEUTRAL.withFlags(true, false, false));
        io.github.iixtapout.rebuildrome.military.campaign.CampaignService.launch(level, from, to).ifPresent(c -> {
            c.done = c.length * share;
            c.pinned = true;
            double[] p = c.position();
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.setChunkForced(((int) p[0] >> 4) + x, ((int) p[1] >> 4) + z, true);
        });
    }

    private static void gate(ServerLevel level, SettlementState s, int n) {
        var gates = MainStreets.exits(s.roadMask(), s.gridWidth(), s.gridDepth(), s.center().getX() - s.planOrigin().getX(),
                s.center().getZ() - s.planOrigin().getZ(), MainStreets.GATE_RADIUS, MainStreets.GATE_RADIUS);
        RebuildRome.LOGGER.info("[Console] {} has {} gates", s.name(), gates.size());
        if (gates.isEmpty()) return;
        var g = gates.get(n % gates.size());
        int x = s.planOrigin().getX() + g.x(), z = s.planOrigin().getZ() + g.z();
        // the street in front of the gate (the gatehouse itself would count as surface)
        double y = io.github.iixtapout.rebuildrome.military.Duty.surface(level, x + g.dx() * 5, z + g.dz() * 5).getY();
        origin = new Vec3(x + 0.5, y, z + 0.5);
        dx = g.dx();
        dz = g.dz();
    }

    private static void link(ServerLevel level) {
        var a = RoadService.node(level, RoadState.settlementNode(VILLAGES.get(0).id())).orElseThrow();
        var b = RoadService.node(level, RoadState.settlementNode(VILLAGES.get(1).id())).orElseThrow();
        var road = RoadService.planNow(level, a, b, false);
        if (road.isEmpty()) { RebuildRome.LOGGER.warn("[Console] no road"); return; }
        var r = road.get();
        for (int k = 0; k < r.points(); k += 8)
            for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
                level.setChunkForced((r.px[k] >> 4) + cx, (r.pz[k] >> 4) + cz, true);
                level.getChunk((r.px[k] >> 4) + cx, (r.pz[k] >> 4) + cz);
            }
        for (int n = 0; n < 200 && !r.complete(); n++) RoadService.build(level, 100000);
        RebuildRome.LOGGER.info("[Console] road {} blocks, complete {}", r.points(), r.complete());
    }

    /** Walks from plaza to plaza: main street, gate, road, gate, main street; reports every step a man cannot take. */
    private static void walk(ServerLevel level) {
        var r = RoadState.get(level).roads().iterator().next();
        List<double[]> way = new ArrayList<>();
        SettlementState a = VILLAGES.get(0), b = VILLAGES.get(1);
        street(way, a, r.x(0), r.z(0), true);
        for (int k = 0; k < r.points(); k++) way.add(new double[]{r.x(k), r.z(k)});
        street(way, b, r.x(r.points() - 1), r.z(r.points() - 1), false);
        double y = Double.NaN;
        int bad = 0;
        double[] p0 = way.get(0);
        double jump = 0;
        for (int i = 0; i < way.size(); i++) {
            double[] p = way.get(i);
            jump = Math.max(jump, Math.hypot(p[0] - p0[0], p[1] - p0[1]));
            p0 = p;
            double ref = Double.isNaN(y) ? io.github.iixtapout.rebuildrome.military.Duty.surface(level, (int) Math.floor(p[0]), (int) Math.floor(p[1])).getY() : y;
            double g = FormationService.ground(level, p[0], p[1], ref);
            if ((Double.isNaN(g) || Math.abs(g - ref) > 1.1) && i > 0) {     // the sampled line may jump a corner: try the cell between
                double[] q = way.get(i - 1);
                for (double t = 0.25; t < 1; t += 0.25) {
                    double m = FormationService.ground(level, q[0] + (p[0] - q[0]) * t, q[1] + (p[1] - q[1]) * t, ref);
                    if (!Double.isNaN(m) && Math.abs(m - ref) <= 1.1) { ref = m; g = FormationService.ground(level, p[0], p[1], ref); }
                }
            }
            if (Double.isNaN(g) || Math.abs(g - ref) > 1.1) {
                if (bad++ < 12) RebuildRome.LOGGER.warn("[Console] walk: blocked at {} ({},{}) from {} to {}: {}", i, (int) p[0], (int) p[1], ref, g,
                        level.getBlockState(BlockPos.containing(p[0], ref, p[1])));
                y = Double.NaN;
            } else y = g;
        }
        RebuildRome.LOGGER.info("[Console] walk from {} to {}: {} points, longest gap {}, {} obstacles", a.name(), b.name(), way.size(), String.format("%.1f", jump), bad);
    }

    private static void street(List<double[]> way, SettlementState s, double rx, double rz, boolean fromPlaza) {
        double cx = s.center().getX() + 0.5, cz = s.center().getZ() + 0.5, len = Math.hypot(rx - cx, rz - cz);
        List<double[]> l = new ArrayList<>();
        for (double t = 15; t < len; t++) l.add(new double[]{cx + (rx - cx) * t / len, cz + (rz - cz) * t / len});
        if (!fromPlaza) java.util.Collections.reverse(l);
        way.addAll(l);
    }
}
