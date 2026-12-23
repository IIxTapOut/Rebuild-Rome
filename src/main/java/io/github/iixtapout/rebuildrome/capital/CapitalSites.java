package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.plan.CityMap;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.CityPlanner;
import io.github.iixtapout.rebuildrome.road.RoadRules;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Looks for the place of a capital and of its wonder in land nobody has seen yet, with the numbers of the world generator:
 * nothing is loaded for it. Runs in the background.
 */
final class CapitalSites {
    private CapitalSites() {}

    /** Something to keep away from: column and distance. */
    record Avoid(int x, int z, int distance) {}

    private static boolean near(List<Avoid> avoid, int x, int z, int more) {
        for (Avoid a : avoid) if (Math.hypot(a.x - x, a.z - z) < a.distance + more) return true;
        return false;
    }

    private static Holder<Biome> biome(ServerLevel level, int x, int z) {
        var src = level.getChunkSource();
        return src.getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(level.getSeaLevel() + 8), QuartPos.fromBlock(z), src.randomState().sampler());
    }

    private static List<TagKey<Biome>> tags(CapitalDefinition d) {
        return d.biomes().stream().map(t -> TagKey.create(Registries.BIOME, ResourceLocation.parse(t.startsWith("#") ? t.substring(1) : t))).toList();
    }

    /** How much this is the land the people comes from: 1 = the first tag of its list, less for those after it, 0 = not at all. */
    private static double fits(Holder<Biome> b, List<TagKey<Biome>> tags) {
        for (int i = 0; i < tags.size(); i++) if (b.is(tags.get(i))) return i == 0 ? 1 : 0.35;
        return 0;
    }

    /** Share of the points of a grid around x, z whose biome fits; rivers count as fitting. */
    private static double fitting(ServerLevel level, List<TagKey<Biome>> tags, int x, int z, int radius) {
        int n = 0;
        double ok = 0;
        for (int b = -3; b <= 3; b++)
            for (int a = -3; a <= 3; a++) {
                if (a * a + b * b > 12) continue;
                n++;
                Holder<Biome> h = biome(level, x + a * radius / 3, z + b * radius / 3);
                ok += h.is(BiomeTags.IS_RIVER) ? 1 : fits(h, tags);
            }
        return ok / (double) n;
    }

    /** One place that was looked at. */
    private record Place(int x, int z, double score) {}

    /**
     * The best place for this capital, or null. Rings around the spawn are searched for land of the right kind; the most
     * promising places are then moved about until the ground is as even as it gets.
     */
    static BlockPos city(ServerLevel level, CapitalDefinition d, List<Avoid> avoid, long seed) {
        long t = System.nanoTime();
        var tags = tags(d);
        Random rnd = new Random(seed ^ d.culture().hashCode() * 0x9E3779B97F4A7C15L);
        BlockPos spawn = level.getSharedSpawnPos();
        RoadRules.Terrain land = RoadService.land(level);
        List<Place> found = new ArrayList<>();
        int first = -1;
        for (int r = d.from(); r <= (first < 0 ? d.to() * 8 / 5 : d.to()); r += 150) {
            if (found.size() >= 48 || first >= 0 && r > first + 3000 && found.size() >= 12) break;
            int n = Math.max(16, (int) (2 * Math.PI * r / 190));
            double turn = rnd.nextDouble() * Math.PI * 2;
            for (int k = 0; k < n; k++) {
                double a = turn + k * 2 * Math.PI / n;
                int x = spawn.getX() + (int) (Math.cos(a) * r), z = spawn.getZ() + (int) (Math.sin(a) * r);
                if (near(avoid, x, z, d.radius()) || fits(biome(level, x, z), tags) == 0) continue;
                double f = fitting(level, tags, x, z, d.radius());
                if (f < 0.3) continue;
                if (first < 0) first = r;
                found.add(new Place(x, z, score(land, d, spawn, x, z, f, 4)));
            }
        }
        int looked = found.size();
        found.sort(Comparator.comparingDouble(q -> -q.score));
        Place best = null;
        List<Place> tried = new ArrayList<>();
        for (int i = 0; i < Math.min(6, found.size()) && tried.size() < 10; i++) {
            Place at = found.get(i);
            at = new Place(at.x, at.z, score(land, d, spawn, at.x, at.z, fitting(level, tags, at.x, at.z, d.radius()), 7));
            List<Place> here = new ArrayList<>(List.of(at));
            for (int step = 112; step >= 28; step /= 2)
                for (boolean moved = true; moved; ) {
                    moved = false;
                    for (int k = 0; k < 8; k++) {
                        int x = at.x + (int) Math.round(Math.cos(k * Math.PI / 4) * step), z = at.z + (int) Math.round(Math.sin(k * Math.PI / 4) * step);
                        if (near(avoid, x, z, d.radius()) || fits(biome(level, x, z), tags) == 0) continue;
                        double f = fitting(level, tags, x, z, d.radius()), s = f < 0.3 ? Double.NEGATIVE_INFINITY : score(land, d, spawn, x, z, f, 7);
                        looked++;
                        here.add(new Place(x, z, s));
                        if (s > at.score + 0.5) { at = here.getLast(); moved = true; }
                    }
                }
            // the evenest ground is not always the one a city fits on best: the three best places there are planned for a trial
            here.sort(Comparator.comparingDouble(q -> -q.score));
            int trials = 0;
            for (Place q : here) {
                if (trials >= 3 || q.score < CapitalRules.WORST) break;
                if (tried.stream().anyMatch(o -> Math.hypot(o.x - q.x, o.z - q.z) < 45)) continue;
                tried.add(q);
                trials++;
                double fits = trial(land, d, q.x, q.z);
                RebuildRome.LOGGER.debug("[Capital] {} at {} {}: score {}, trial {}", d.name(), q.x, q.z, q.score, fits);
                if (best == null || q.score + fits > best.score) best = new Place(q.x, q.z, q.score + fits);
            }
        }
        BlockPos out = best == null || best.score < CapitalRules.WORST ? null : new BlockPos(best.x, land.roughGround(best.x, best.z), best.z);
        RebuildRome.LOGGER.info("[Capital] {}: {} places looked at, {} ({} ms)", d.name(), looked,
                out == null ? "no land for it" : "best at " + out.toShortString() + ", score " + Math.round(best.score) + ", rough " + Math.round(survey(land, best.x, best.z, d.radius(), 7)[0]), (System.nanoTime() - t) / 1_000_000);
        return out;
    }

    /** Has the city planned on the rough lie of the land: what the place is worth more or less for it. */
    private static double trial(RoadRules.Terrain land, CapitalDefinition d, int x, int z) {
        final int step = 6;
        int half = d.radius() + CityService.AROUND, n = 2 * half / step + 2, w = 2 * half + 1;
        int[] g = new int[n * n], water = new int[n * n], ground = new int[w * w], wet = new int[w * w];
        for (int b = 0; b < n; b++)
            for (int a = 0; a < n; a++) {
                g[b * n + a] = land.roughGround(x - half + a * step, z - half + b * step);
                water[b * n + a] = land.roughWater(x - half + a * step, z - half + b * step);
            }
        for (int b = 0; b < w; b++)
            for (int a = 0; a < w; a++) {
                int i = b / step * n + a / step;
                double u = a % step / (double) step, v = b % step / (double) step;
                ground[b * w + a] = (int) Math.round((g[i] * (1 - u) + g[i + 1] * u) * (1 - v) + (g[i + n] * (1 - u) + g[i + n + 1] * u) * v);
                int q = (b % step < step / 2 ? 0 : n) + (a % step < step / 2 ? 0 : 1) + i;
                wet[b * w + a] = water[q] > ground[b * w + a] ? water[q] : CityMap.DRY;
            }
        CityPlan p = CityPlanner.plan(new CityMap(new HeightGrid(w, w, ground), wet, null), half, half,
                CityCatalog.wishes(CityCatalog.INSTANCE.buildings().join(), 5, java.util.Map.of(), d.radius(), d.culture()), new CityPlanner.Params(d.radius(), true, true, 0));
        if (p == null) return -100;
        boolean palace = p.lots.stream().anyMatch(l -> l.wish().id().equals(d.palace()) && !l.wish().site().outside());
        return CapitalRules.trial(palace, (int) p.lots.stream().filter(l -> l.wish().site() == io.github.iixtapout.rebuildrome.city.plan.CityWish.Site.AT_FORUM).count(), p.lots.size(), p.wall.gates().size());
    }

    private static double score(RoadRules.Terrain land, CapitalDefinition d, BlockPos spawn, int x, int z, double fitting, int steps) {
        double[] s = survey(land, x, z, d.radius(), steps);
        if (s[3] > 0) return Double.NEGATIVE_INFINITY;                          // the crossing itself in the water
        return CapitalRules.score(fitting, (int) s[0], s[1], s[2] > 0, d.river()) - Math.hypot(x - spawn.getX(), z - spawn.getZ()) / 400
                - 0.12 * Math.max(0, s[4] - 90);                                  // a king does not live up in the mountains
    }

    /** {height span without the extremes, share of water inside, water around, middle wet, usual height}. */
    private static double[] survey(RoadRules.Terrain land, int x, int z, int radius, int steps) {
        List<Integer> h = new ArrayList<>();
        int wet = 0, around = 0, n = 0;
        for (int b = -steps; b <= steps; b++)
            for (int a = -steps; a <= steps; a++) {
                double r = Math.hypot(a, b) / steps;
                if (r > 1.05) continue;
                int px = x + a * radius * 5 / 4 / steps, pz = z + b * radius * 5 / 4 / steps;
                int g = land.roughGround(px, pz), w = land.roughWater(px, pz);
                boolean water = w > g;
                if (water) around++;
                if (r <= 0.8) { n++; if (water) wet++; }
                if (!water && r <= 0.85) h.add(g);
            }
        if (h.size() < 8) return new double[]{99, 1, 1, 1, 0};
        h.sort(null);
        int span = h.get(h.size() - 1 - h.size() / 12) - h.get(h.size() / 12);
        return new double[]{span, wet / (double) n, around, land.roughWater(x, z) > land.roughGround(x, z) ? 1 : 0, h.get(h.size() / 2)};
    }

    /** Open land for the wonder: beyond the fields before the gates, as flat as there is, never in the water. */
    static BlockPos wonder(ServerLevel level, CapitalDefinition d, BlockPos city, int cityReach, List<Avoid> avoid) {
        RoadRules.Terrain land = RoadService.land(level);
        var tags = tags(d);
        int reach = d.wonder().reach();
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (int r = cityReach + reach + 12; r <= cityReach + reach + (d.wonder().shore() ? 332 : 172); r += 32)
            for (int k = 0; k < 28; k++) {
                double a = k * 2 * Math.PI / 28;
                int x = city.getX() + (int) (Math.cos(a) * r), z = city.getZ() + (int) (Math.sin(a) * r);
                if (near(avoid, x, z, reach)) continue;
                int wet = 0, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
                double sum = 0, square = 0;
                int n = 0;
                for (int b = -4; b <= 4; b++)
                    for (int c = -4; c <= 4; c++) {
                        int px = x + c * reach / 4, pz = z + b * reach / 4, g = land.roughGround(px, pz);
                        if (land.roughWater(px, pz) > g) wet++;
                        low = Math.min(low, g);
                        high = Math.max(high, g);
                        sum += g;
                        square += (double) g * g;
                        n++;
                    }
                double rough = Math.sqrt(Math.max(0, square / n - sum / n * sum / n));
                double cost = rough * 5 + (high - low) * 0.6 + wet * 4 + (r - cityReach - reach) * 0.03 + 8 * (1 - fits(biome(level, x, z), tags)) + (biome(level, x, z).is(BiomeTags.IS_FOREST) ? 12 : 0);
                if (d.wonder().shore()) {                                // the lower the better, and best of all with the sea before the mole
                    int sea = 0;
                    for (int t = 0; t < 24; t++) {
                        int px = x + (int) (Math.cos(t * Math.PI / 12) * reach * (t % 2 == 0 ? 1.35 : 1.7)), pz = z + (int) (Math.sin(t * Math.PI / 12) * reach * (t % 2 == 0 ? 1.35 : 1.7));
                        if (land.roughWater(px, pz) > land.roughGround(px, pz)) sea++;
                    }
                    cost += Math.max(0, sum / n - level.getSeaLevel() - 3) * 0.7 - Math.min(8, sea) * 4;
                }
                if (cost < least) { least = cost; best = new BlockPos(x, (int) Math.round(sum / n), z); }
            }
        return best;
    }
}
