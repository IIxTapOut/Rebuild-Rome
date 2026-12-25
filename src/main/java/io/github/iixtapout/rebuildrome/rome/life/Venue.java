package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * One of the great buildings of Rome, as a stage: turns points of its blueprint into points of the world.
 *
 * @param path   blueprint without its ending
 * @param turns  quarter turns clockwise
 * @param origin the anchor within the blueprint
 */
public record Venue(String path, BlockPos anchor, int turns, int[] origin) {
    public static final String COLOSSEUM = "rome:ludi/colosseum", CIRCUS = "rome:ludi/circus_maximus", CURIA = "rome:forum/curia", FORUM = "rome:forum/forum_romanum", CAPITOL = "rome:forum/capitolium", CATTLE_MARKET = "rome:campus/forum_boarium";

    /** Null as long as Rome does not stand, or where it has no such building. */
    public static Venue of(ServerLevel level, String building) {
        Capital rome = CapitalService.rome(level);
        CityState.City city = rome == null || rome.settlement == null ? null : CityState.get(level).of(rome.settlement);
        if (city == null || !CityCatalog.INSTANCE.buildings().isDone()) return null;
        if (known != city.plan) { KNOWN.clear(); known = city.plan; }
        if (KNOWN.containsKey(building)) return KNOWN.get(building);
        Venue v = find(city, building);
        KNOWN.put(building, v);
        return v;
    }

    private static final java.util.Map<String, Venue> KNOWN = new java.util.HashMap<>();
    private static Object known;

    private static Venue find(CityState.City city, String building) {
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().join().get(building);
        for (int i = 0; b != null && i < city.plan.lots.size(); i++) {
            if (!city.plan.lots.get(i).wish().id().equals(building)) continue;
            String path = CityCatalog.INSTANCE.path(building);
            Blueprint bp = BlueprintLocator.load(path + ".blueprint").orElse(null);
            return bp == null ? null : new Venue(path, CityService.anchor(city, i, b), city.plan.lots.get(i).turns() & 3, bp.anchor());
        }
        return null;
    }

    /** A point of the blueprint, the middle of its first block being 0.5 0 0.5. */
    public Vec3 at(double x, double y, double z) {
        double dx = x - origin[0] - 0.5, dz = z - origin[2] - 0.5;
        for (int k = 0; k < turns; k++) { double n = -dz; dz = dx; dx = n; }
        return new Vec3(anchor.getX() + 0.5 + dx, anchor.getY() + y - origin[1], anchor.getZ() + 0.5 + dz);
    }

    public BlockPos block(int x, int y, int z) { return BlockPos.containing(at(x + 0.5, y, z + 0.5)); }

    /** Looking direction of the blueprint → of the world. */
    public float yaw(float yaw) { return net.minecraft.util.Mth.wrapDegrees(yaw + 90 * turns); }

    /** South of the blueprint, where its front lies. */
    public Direction front() {
        Direction d = Direction.SOUTH;
        for (int k = 0; k < turns; k++) d = d.getClockWise();
        return d;
    }
}
