package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.Surveyor;
import io.github.iixtapout.rebuildrome.road.RoadNet;
import io.github.iixtapout.rebuildrome.road.RoadRules;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.road.RoadState;
import net.minecraft.server.level.ServerLevel;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** {@code roads <file> [step]}: writes the road net with the land below it to {@code rr_exports/<file>.txt}, for {@code tools/draw_roads.py}. */
final class RoadScenes {
    private RoadScenes() {}

    static void export(ServerLevel level, String arg) {
        String[] a = arg.trim().split("\\s+");
        if (a[0].equals("gates")) {                                           // capitals built before their roads led through the gates
            level.getServer().execute(() -> io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all().stream().filter(s -> s.capital()).forEach(s -> RoadService.founded(level, s.culture(), s.id())));
            return;
        }
        int step = a.length > 1 ? Integer.parseInt(a[1]) : 32;
        level.getServer().execute(() -> {
            RoadNet.survey(level);
            List<RoadService.Node> nodes = RoadService.nodes(level);
            List<RoadState.Road> roads = List.copyOf(RoadState.get(level).roads());
            RoadRules.Terrain land = RoadService.land(level);
            int x0 = Integer.MAX_VALUE, z0 = x0, x1 = Integer.MIN_VALUE, z1 = x1;
            for (var n : nodes) { x0 = Math.min(x0, n.center().getX() - 300); x1 = Math.max(x1, n.center().getX() + 300); z0 = Math.min(z0, n.center().getZ() - 300); z1 = Math.max(z1, n.center().getZ() + 300); }
            int fx = x0, fz = z0, w = (x1 - x0) / step, d = (z1 - z0) / step;
            CompletableFuture.runAsync(() -> {
                try {
                    Files.createDirectories(Path.of("rr_exports"));
                    try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of("rr_exports", a[0] + ".txt")))) {
                        out.println("land " + fx + " " + fz + " " + step + " " + w + " " + d);
                        for (int j = 0; j < d; j++) {
                            StringBuilder b = new StringBuilder();
                            for (int i = 0; i < w; i++) {
                                int x = fx + i * step, z = fz + j * step, g = land.roughGround(x, z);
                                b.append(land.roughWater(x, z) > g ? -1000 : g).append(' ');
                            }
                            out.println(b);
                        }
                        for (var n : nodes) out.println("node\t" + n.key() + "\t" + n.center().getX() + "\t" + n.center().getZ() + "\t" + n.culture() + "\t" + (n.settlement() == null ? n.key().startsWith("k:") ? 5 : 0 : n.settlement().capital() ? 5 : n.settlement().tier()) + "\t" + n.name());
                        for (var r : roads) {
                            StringBuilder b = new StringBuilder("road\t" + r.a + "\t" + r.b + "\t" + r.style);
                            for (int v : RoadNet.course(r, 16)) b.append('\t').append(v);
                            out.println(b);
                        }
                    }
                    RebuildRome.LOGGER.info("[Roads] exported {}", a[0]);
                } catch (Exception e) { RebuildRome.LOGGER.error("[Roads] export failed", e); }
            }, Surveyor.scout());
        });
    }
}
