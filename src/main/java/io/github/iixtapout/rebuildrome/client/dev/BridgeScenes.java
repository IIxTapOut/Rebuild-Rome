package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.road.RoadState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Roads and bridges for the pictures of the test client. */
final class BridgeScenes {
    private BridgeScenes() {}

    private static int asked;

    /** road x z x z people: from here to there; road wait: until all that is planned nearby is laid. Returns false to be asked again. */
    static boolean run(ServerLevel level, String[] a) {
        if (a[1].equals("wait")) {
            var p = level.getServer().getPlayerList().getPlayers().get(0);
            boolean done = RoadState.get(level).roads().stream().filter(r -> r.a.startsWith("p:")).allMatch(r -> {
                for (int seg = 0; seg < r.segments(); seg++) {
                    int k = Math.min(r.points() - 1, seg * RoadState.Road.SEG + 16);
                    if (!r.built.get(seg) && Math.hypot(r.px[k] - p.getX(), r.pz[k] - p.getZ()) < 110) return false;
                }
                return true;
            });
            if (++asked > 90 || done && asked > 6) { RebuildRome.LOGGER.info("[Console] roads laid: {}", done); asked = 0; return true; }
            return false;
        }
        int x0 = Integer.parseInt(a[1]), z0 = Integer.parseInt(a[2]), x1 = Integer.parseInt(a[3]), z1 = Integer.parseInt(a[4]);
        RoadService.schedule(level, RoadService.pointNode(new BlockPos(x0, 64, z0), a[5]), RoadService.pointNode(new BlockPos(x1, 64, z1), a[5]), false);
        return true;
    }
}
