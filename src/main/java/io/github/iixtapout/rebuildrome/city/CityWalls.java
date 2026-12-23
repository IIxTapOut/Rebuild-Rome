package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.monument.MonumentRegistry;
import io.github.iixtapout.rebuildrome.monument.MonumentRules;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** What the rest of the mod gets to know about the wall and the gates of a planned city. */
public final class CityWalls {
    private CityWalls() {}

    /** Towers and gates count like those the builders put up: bonuses, protected ground, ends of the roads. */
    static void register(ServerLevel level, CityState.City c) {
        if (c.colony < 0) return;
        List<MonumentState.Site> sites = new ArrayList<>();
        for (WallPlan.Tower t : c.plan.wall.towers())
            sites.add(new MonumentState.Site(t.corner() < 0 ? "walls/turris" : "walls/turris_angularis", WallBuilder.anchor(c.x0 + t.x(), c.z0 + t.z(), t.level())));
        for (WallPlan.Gate g : c.plan.wall.gates()) sites.add(new MonumentState.Site("walls/porta", WallBuilder.anchor(c.x0 + g.x(), c.z0 + g.z(), g.level())));
        MonumentState st = MonumentState.get(level);
        for (MonumentState.Site s : sites) {
            st.addWall(c.colony, s);
            if (MonumentRules.definitionFor(s.path(), MonumentRegistry.INSTANCE.all()).isPresent()) st.addBuilt(c.colony, s);
        }
    }

    /** End of a main street outside a gate: {x, z, dx, dz} in world columns, dx/dz pointing away from the city. */
    public static List<int[]> exits(ServerLevel level, int colony) {
        return exits(CityState.get(level).of(colony));
    }

    public static List<int[]> exits(CityState.City c) {
        List<int[]> out = new ArrayList<>();
        if (c == null) return out;
        for (WallPlan.Gate g : c.plan.wall.gates()) {
            int dx = CityWorks.DX[g.side()], dz = CityWorks.DZ[g.side()], n = 0;
            while (street(c, g.x() + dx * (n + 1), g.z() + dz * (n + 1))) n++;
            out.add(new int[]{c.x0 + g.x() + dx * n, c.z0 + g.z() + dz * n, dx, dz});
        }
        return out;
    }

    private static boolean street(CityState.City c, int x, int z) {
        return x >= 0 && z >= 0 && x < c.plan.w && z < c.plan.d && c.plan.streetKind[z * c.plan.w + x] >= 0;
    }

    /** Is this world column inside the wall of a planned city, or closer to it than {@code margin}? */
    public static boolean within(CityState.City c, int x, int z, int margin) {
        int gx = x - c.x0, gz = z - c.z0;
        for (int dz = -margin; dz <= margin; dz += Math.max(1, margin))
            for (int dx = -margin; dx <= margin; dx += Math.max(1, margin)) {
                int px = gx + dx, pz = gz + dz;
                if (px >= 0 && pz >= 0 && px < c.plan.w && pz < c.plan.d && c.plan.inside[pz * c.plan.w + px]) return true;
            }
        return false;
    }
}
