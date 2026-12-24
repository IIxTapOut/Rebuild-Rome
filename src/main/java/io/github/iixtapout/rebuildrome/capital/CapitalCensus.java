package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.road.RoadService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.ArrayList;
import java.util.List;

/** Looks up where the capitals and their wonders would come to lie in a world of a given seed, without that world (for tests). */
public final class CapitalCensus {
    private CapitalCensus() {}

    private static CapitalSites.World world(ChunkGenerator gen, RandomState rs) {
        var heights = LevelHeightAccessor.create(-64, 384);
        return new CapitalSites.World(gen.getBiomeSource(), rs.sampler(), RoadService.land(rs, 63, heights), 63, new BlockPos(0, 70, 0), CapitalSites.World.floor(gen, rs, heights));
    }

    /** @param harbours only the capitals by the sea; returns how many harbours have none */
    public static int report(ChunkGenerator gen, RandomState rs, long seed, boolean harbours) {
        var world = world(gen, rs);
        List<CapitalSites.Avoid> avoid = new ArrayList<>();
        int dry = 0;
        for (CapitalDefinition d : CapitalDefinition.Registry.INSTANCE.all()) {
            if (harbours && !d.wonder().shore()) continue;
            BlockPos city = CapitalSites.city(world, d, avoid, seed);
            if (city == null) { RebuildRome.LOGGER.info("[Census] {} {}: nowhere", seed, d.name()); if (d.wonder().shore()) dry++; continue; }
            avoid.add(new CapitalSites.Avoid(city.getX(), city.getZ(), CapitalRules.APART));
            var around = new ArrayList<>(avoid);
            around.removeLast();
            var spot = CapitalSites.wonder(world, d, city, d.radius() + CityService.AROUND, around);
            if (d.wonder().shore() && spot == null) dry++;
            RebuildRome.LOGGER.info("[Census] {} {}: {} blocks from the spawn, wonder {}", seed, d.name(), (int) Math.hypot(city.getX(), city.getZ()),
                    spot == null ? "NONE" : (int) Math.hypot(spot.at().getX() - city.getX(), spot.at().getZ() - city.getZ()) + " blocks off, ground " + spot.at().getY() + (d.wonder().shore() ? ", sea after " + spot.channel() : ""));
        }
        return dry;
    }

    /** The seats of all capitals of a world. */
    public static List<io.github.iixtapout.rebuildrome.settlement.gen.Realms.Seat> seats(ChunkGenerator gen, RandomState rs, long seed) {
        var world = world(gen, rs);
        List<CapitalSites.Avoid> avoid = new ArrayList<>();
        List<io.github.iixtapout.rebuildrome.settlement.gen.Realms.Seat> out = new ArrayList<>();
        for (CapitalDefinition d : CapitalDefinition.Registry.INSTANCE.all()) {
            BlockPos city = CapitalSites.city(world, d, avoid, seed);
            if (city == null) continue;
            avoid.add(new CapitalSites.Avoid(city.getX(), city.getZ(), CapitalRules.APART));
            out.add(new io.github.iixtapout.rebuildrome.settlement.gen.Realms.Seat(d.culture(), city.getX(), city.getZ()));
        }
        return out;
    }
}
