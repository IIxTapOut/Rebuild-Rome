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
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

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

    /** What the search knows of a world: biomes and heights as its generator will make them. */
    record World(BiomeSource source, Climate.Sampler sampler, RoadRules.Terrain land, int sea, BlockPos spawn, IntBinaryOperator floor, boolean drawn) {
        /** In the drawn world every capital has its place. */
        private int[] fixed(CapitalDefinition d) {
            if (!drawn) return null;
            return io.github.iixtapout.rebuildrome.mare.MareWorld.places().stream().filter(p -> d.town() ? p.id().equals(d.id()) : p.rank() == 3 && p.culture().equals(d.culture())).findFirst().map(p -> new int[]{p.x(), p.z()}).orElse(null);
        }

        static World of(ServerLevel level) { return of(level, level.getSharedSpawnPos()); }

        static World of(ServerLevel level, BlockPos start) {
            var src = level.getChunkSource();
            return new World(src.getGenerator().getBiomeSource(), src.randomState().sampler(), RoadService.land(level), level.getSeaLevel(), start,
                    floor(src.getGenerator(), src.randomState(), LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight())), io.github.iixtapout.rebuildrome.mare.MareWorld.is(level));
        }

        /**
         * Topmost solid block of a column exactly as it will be generated, under water too. Two hundred times the cost of the estimate in {@link #ground}:
         * only for the last word on a harbour.
         */
        static IntBinaryOperator floor(ChunkGenerator gen, RandomState rs, LevelHeightAccessor heights) {
            Map<Long, Integer> known = new ConcurrentHashMap<>();
            return (x, z) -> known.computeIfAbsent((long) x << 32 ^ z & 0xFFFFFFFFL, k -> gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, rs) - 1);
        }

        /** Water of at least this depth in the finished world? */
        boolean deep(int x, int z, int depth) { return floor.applyAsInt(x + 4 & ~7, z + 4 & ~7) < sea - depth; }

        /** Height every sixteen blocks: with large terrain mods one costs a millisecond, and a coast is looked at from many sides. */
        int ground(int x, int z) { return land.roughGround(x + 8 & ~15, z + 8 & ~15); }

        boolean wet(int x, int z) { return land.roughWater(x + 8 & ~15, z + 8 & ~15) > ground(x, z); }
    }

    /** Place of a wonder: middle on the ground, quarter turns, blocks from the edge of its basin to the open water (harbours). */
    record Spot(BlockPos at, int turns, int channel) {}

    /** Where south (+z) looks after so many quarter turns, as {@link net.minecraft.world.level.block.Rotation} turns it. */
    static final int[][] FRONT = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};

    private static Holder<Biome> biome(World w, int x, int z) {
        return w.source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(w.sea + 8), QuartPos.fromBlock(z), w.sampler);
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
    private static double fitting(World level, List<TagKey<Biome>> tags, int x, int z, int radius) {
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

    /** Rings of the country around a capital, {blocks, points}: there its villages will lie. */
    private static final int[][] COUNTRY = {{450, 8}, {900, 12}, {1400, 16}};

    /** Share of the country around where the people could live; the sea does not count for a people of the coast. */
    static double country(World w, CapitalDefinition d, int x, int z) {
        double ok = 0;
        int n = 0;
        for (int[] ring : COUNTRY)
            for (int k = 0; k < ring[1]; k++) {
                double a = (k + (ring[1] % 3) * 0.33) * 2 * Math.PI / ring[1];
                Holder<Biome> h = biome(w, x + (int) (Math.cos(a) * ring[0]), z + (int) (Math.sin(a) * ring[0]));
                if (h.is(BiomeTags.IS_RIVER) || d.wonder().shore() && (h.is(BiomeTags.IS_OCEAN) || h.is(BiomeTags.IS_DEEP_OCEAN))) continue;
                n++;
                ok += io.github.iixtapout.rebuildrome.settlement.gen.Realms.lives(h, d.culture());
            }
        return ok / Math.max(12, n);
    }

    /** One place the biomes speak for: {@code fit} for the city itself, {@code country} for the land around. */
    private record Hope(int x, int z, double fit, double worth) {}

    /** One place that was looked at. */
    private record Place(int x, int z, double score, double effort) {
        Place(int x, int z, double score) { this(x, z, score, 0); }
    }

    /**
     * The best place for this capital, or null. Rings around the spawn are searched for land of the right kind; the most
     * promising places are then moved about until the ground is as even as it gets.
     */
    static BlockPos city(World level, CapitalDefinition d, List<Avoid> avoid, long seed) {
        int[] fixed = level.fixed(d);
        if (fixed != null && !d.home()) return new BlockPos(fixed[0], level.floor.applyAsInt(fixed[0], fixed[1]), fixed[1]);
        if (CityCatalog.INSTANCE.core(d.people()) != null) {
            Home h = home(level, d, avoid, false);
            return h == null ? null : h.site;
        }
        if (d.wonder().shore()) {                                               // a harbour town lies by the sea: rather on foreign ground than inland
            BlockPos at = city(level, d, avoid, seed, true, false);
            if (at == null) at = city(level, d, avoid, seed, true, true);
            if (at != null) return at;
            RebuildRome.LOGGER.warn("[Capital] no coast for {}: it is founded without its harbour", d.name());
        }
        return city(level, d, avoid, seed, false, false);
    }

    // ------------------------------------------------------------------ Rome

    /** Place of Rome's crossing, and where a traveller stands before one of its gates: {x, y, z, side he looks to}. */
    record Home(BlockPos site, int[] arrival) {}

    /** How far from the start Rome is looked for in a world that is being played already; if there is no land for it, farther. */
    private static final int[] HOME_REACH = {1500, 3000, 5000};
    /** In a new world the start comes to Rome: there the best land wins, wherever it is. */
    private static final int[] FREE_REACH = {5200, 9000};
    private static final int HOME_STEP = 128;

    /**
     * The great middle of Rome cannot give way to the ground as other cities do, so the ground is chosen with care: a quick look at many places,
     * the earth its great buildings would need at the best of them, moved about until it is least, and a whole plan at the best of those.
     *
     * @param free the start is put before its gates, it does not matter where that is
     */
    static Home home(World w, CapitalDefinition d, List<Avoid> avoid, boolean free) {
        long t = System.nanoTime();
        var tags = tags(d);
        var wishes = CityCatalog.wishes(CityCatalog.INSTANCE.buildings().join(), 5, java.util.Map.of(), d.radius(), d.people());
        var params = new CityPlanner.Params(d.radius(), true, true, 0, CityCatalog.INSTANCE.core(d.people()));
        int half = d.radius() + CityService.AROUND, all = params.core().size(), from = 0;
        int[] fixed = w.fixed(d);
        if (fixed != null) {
            Tried r = trial(w, d, new Place(fixed[0], fixed[1], 0), wishes, params);
            if (r.home != null) return r.home;
        }
        double farther = free ? 0.004 : 0.04, most = -1e9;
        Home best = null;
        for (int reach : free ? FREE_REACH : HOME_REACH) {
            int n = reach / HOME_STEP, inner = from;
            List<Place> places = new ArrayList<>(java.util.stream.IntStream.range(0, (2 * n + 1) * (2 * n + 1)).parallel().mapToObj(i -> {
                int a = i % (2 * n + 1) - n, b = i / (2 * n + 1) - n, x = w.spawn.getX() + a * HOME_STEP, z = w.spawn.getZ() + b * HOME_STEP;
                double far = Math.hypot(a, b) * HOME_STEP;
                if (far > reach || far <= inner && inner > 0 || near(avoid, x, z, d.radius())) return null;
                double[] s = survey(w.land, x, z, d.radius(), 2);
                if (s[3] > 0 || s[1] > 0.25 || s[0] > 40) return null;
                double fit = fitting(w, tags, x, z, d.radius());
                if (fit < 0.25) return null;
                s = survey(w.land, x, z, d.radius(), 4);
                return s[1] > 0.2 ? null : new Place(x, z, CapitalRules.home(fit, s[0], s[1], far * farther, tiber(w, x, z)));
            }).filter(java.util.Objects::nonNull).toList());
            from = reach;
            long looked = (System.nanoTime() - t) / 1_000_000;
            places.sort(Comparator.comparingDouble(q -> -q.score));
            java.util.function.ToDoubleBiFunction<Integer, Integer> effort = (x, z) -> CityPlanner.effort(rough(w.land, x, z, half, 16), half, wishes, params);
            List<Place> even = new ArrayList<>(places.subList(0, Math.min(48, places.size())).parallelStream().map(q -> {
                double e = effort.applyAsDouble(q.x, q.z);
                return new Place(q.x, q.z, q.score - e, e);
            }).toList());
            even.sort(Comparator.comparingDouble(q -> -q.score));
            RebuildRome.LOGGER.debug("[Capital] {}: {} places by their look after {} ms, the earth for {} of them after {} ms", d.name(), places.size(), looked, even.size(), (System.nanoTime() - t) / 1_000_000);
            List<Place> chosen = new ArrayList<>();
            for (Place q : even) {                                              // different places, not the same one six times
                if (chosen.size() >= 6) break;
                if (chosen.stream().anyMatch(o -> Math.hypot(o.x - q.x, o.z - q.z) < 300)) continue;
                chosen.add(q);
            }
            chosen = new ArrayList<>(chosen.parallelStream().map(q -> {
                Place at = q;
                for (int step : new int[]{64, 32, 16}) {
                    Place better = at;
                    for (int k = 0; k < 8; k++) {
                        int x = at.x + new int[]{0, 1, 1, 1, 0, -1, -1, -1}[k] * step, z = at.z + new int[]{-1, -1, 0, 1, 1, 1, 0, -1}[k] * step;
                        if (near(avoid, x, z, d.radius())) continue;
                        double v = q.score + q.effort - effort.applyAsDouble(x, z);
                        if (v > better.score) better = new Place(x, z, v);
                    }
                    at = better;
                }
                return at;
            }).toList());
            chosen.sort(Comparator.comparingDouble(q -> -q.score));
            int[] reaches = free ? FREE_REACH : HOME_REACH;
            if (reach != reaches[reaches.length - 1]) chosen.removeIf(q -> q.score < -160);          // not worth a trial while there is more land to look at
            boolean good = false;
            for (int i = 0; i < chosen.size() && !good; i += 3)                     // three at a time, the most promising first; the first good land is taken
                for (Tried r : chosen.subList(i, Math.min(i + 3, chosen.size())).parallelStream().map(q -> trial(w, d, q, wishes, params)).toList()) {
                    if (r.home == null || r.value <= most) continue;
                    most = r.value;
                    good = r.good;
                    best = r.home;
                }
            RebuildRome.LOGGER.info("[Capital] {}: {} places within {} blocks, {} ({} ms)", d.name(), places.size(), reach, best == null ? "none does" : (good ? "good land at " : "best at ") + best.site.toShortString(), (System.nanoTime() - t) / 1_000_000);
            if (good) break;
        }
        return best;
    }

    private record Tried(Home home, double value, boolean good) {}

    /** The quick estimate, put right by the real height at every {@code step}th column: that costs three milliseconds, near the sea it matters. */
    private static IntBinaryOperator corrected(World w, int x0, int z0, int step) {
        Map<Long, Integer> known = new java.util.HashMap<>();
        IntBinaryOperator off = (a, b) -> known.computeIfAbsent((long) a << 32 ^ b & 0xFFFFFFFFL, k -> {
            int x = x0 + a * step, z = z0 + b * step;
            return Math.max(-14, Math.min(14, w.floor.applyAsInt(x, z) - w.land.roughGround(x, z)));
        });
        return (x, z) -> {
            int a = Math.floorDiv(x - x0, step), b = Math.floorDiv(z - z0, step);
            double u = (x - x0 - a * step) / (double) step, v = (z - z0 - b * step) / (double) step;
            return w.land.roughGround(x, z) + (int) Math.round((off.applyAsInt(a, b) * (1 - u) + off.applyAsInt(a + 1, b) * u) * (1 - v) + (off.applyAsInt(a, b + 1) * (1 - u) + off.applyAsInt(a + 1, b + 1) * u) * v);
        };
    }

    /** The whole plan of Rome on the land as it will really be. */
    private static Tried trial(World w, CapitalDefinition d, Place q, List<io.github.iixtapout.rebuildrome.city.plan.CityWish> wishes, CityPlanner.Params params) {
        int half = d.radius() + CityService.AROUND, all = params.core().size();
        IntBinaryOperator ground = corrected(w, q.x - half, q.z - half, 24);
        CityMap map = map(ground, (x, z) -> ground.applyAsInt(x, z) < w.sea - 1 ? w.sea - 1 : Integer.MIN_VALUE, q.x, q.z, half, 6);
        CityPlan p = CityPlanner.plan(map, half, half, wishes, params);
        if (p == null) return new Tried(null, 0, false);
        var check = new io.github.iixtapout.rebuildrome.city.plan.PlanCheck(map, p);
        int great = (int) p.lots.stream().filter(l -> params.core().holds(l.wish().id())).count();
        double v = q.score + CapitalRules.homeTrial(great, all, p.lots.size(), p.wall.gates().size(), check.perLot, check.faults.size());
        RebuildRome.LOGGER.info(String.format(java.util.Locale.ROOT, "[Capital] %s at %d %d: %.0f before the trial, %.0f after it; %d of %d great buildings, %s", d.name(), q.x, q.z, q.score, v, great, all, check));
        if (p.lots.stream().noneMatch(l -> l.wish().id().equals(d.palace()))) return new Tried(null, 0, false);
        boolean good = great == all && check.faults.isEmpty() && p.wall.gates().size() > 1 && p.lots.size() > 80 && v > -240;
        return new Tried(new Home(new BlockPos(q.x, w.floor.applyAsInt(q.x, q.z), q.z), arrival(w, p, q.x - half, q.z - half, w.fixed(d) != null)), good ? v + 50 : v, good);
    }

    /** A river in the west, as it should be. */
    private static boolean tiber(World w, int x, int z) {
        int wet = 0;
        for (int b = -3; b <= 3; b++) for (int r = 260; r <= 420; r += 40) if (w.wet(x - r, z + b * 60)) wet++;
        return wet >= 4 && wet <= 28;
    }

    /** A few steps beside the road that leaves the gate with the gentlest land before it. */
    private static int[] arrival(World w, CityPlan p, int x0, int z0, boolean drawn) {
        int[] best = null;
        double least = Double.MAX_VALUE;
        for (var g : p.wall.gates()) {
            int dx = new int[]{0, 1, 0, -1}[g.side()], dz = new int[]{-1, 0, 1, 0}[g.side()], wet = 0;
            double rough = 0;
            for (int r = 20; r <= 130; r += 10) {
                int x = x0 + g.x() + dx * r, z = z0 + g.z() + dz * r;
                if (w.land.roughWater(x, z) > w.land.roughGround(x, z)) wet++;
                rough += Math.abs(w.land.roughGround(x, z) - w.land.roughGround(x + dx * 10, z + dz * 10));
            }
            double cost = rough + wet * 25 + (g.side() == 2 ? 0 : (g.side() == 1 ? 2 : 4) + (drawn ? 60 : 0));              // rather from the south, on the Appian Way
            if (cost >= least) continue;
            least = cost;
            int r = 105, x = x0 + g.x() + dx * r - dz * 5, z = z0 + g.z() + dz * r + dx * 5;
            best = new int[]{x, Math.max(w.sea, w.floor.applyAsInt(x, z)) + 1, z, (g.side() + 2) & 3};
        }
        return best;
    }

    /** Is there a sea or a great lake near enough for the harbour of a city here? A quick look before the thorough one. */
    private static boolean coast(World w, CapitalDefinition d, int x, int z) {
        int wet = 0;
        for (int r : new int[]{d.radius() + 160, d.radius() + 260, d.radius() + 360})
            for (int k = 0; k < 16; k++)
                if (w.wet(x + (int) (Math.cos(k * Math.PI / 8) * r), z + (int) (Math.sin(k * Math.PI / 8) * r))) wet++;
        return wet >= 6;
    }

    /** By the biomes alone: is any sea to be seen from here? Spares most places the look at the heights. */
    private static boolean nearSea(World w, CapitalDefinition d, int x, int z) {
        int r = d.radius() + 260, wet = 0;
        for (int k = 0; k < 16; k++) {
            Holder<Biome> h = biome(w, x + (int) (Math.cos(k * Math.PI / 8) * r), z + (int) (Math.sin(k * Math.PI / 8) * r));
            if (h.is(BiomeTags.IS_OCEAN) || h.is(BiomeTags.IS_DEEP_OCEAN) || h.is(BiomeTags.IS_BEACH)) wet++;
        }
        return wet >= 2;
    }

    /** @param shore only where its harbour finds the sea; {@code anywhere} = on any land, not only where the people comes from */
    private static BlockPos city(World level, CapitalDefinition d, List<Avoid> avoid, long seed, boolean shore, boolean anywhere) {
        long t = System.nanoTime();
        var tags = tags(d);
        Random rnd = new Random(seed ^ d.culture().hashCode() * 0x9E3779B97F4A7C15L);
        BlockPos spawn = level.spawn;
        RoadRules.Terrain land = level.land;
        List<Place> found = new ArrayList<>();
        // biomes are cheap to look up, heights are not: all rings by biome first, then the ground of the best of them
        List<Hope> hopes = new ArrayList<>();
        double widest = 0;                                                      // no country for its people within the usual distance: look farther out
        for (int r = d.from(); r <= (hopes.size() < 12 ? d.to() * 8 / 5 : widest < 0.55 ? d.to() * 13 / 10 : d.to()); r += 150) {
            int n = Math.max(16, (int) (2 * Math.PI * r / 190));
            double turn = rnd.nextDouble() * Math.PI * 2;
            for (int k = 0; k < n; k++) {
                double a = turn + k * 2 * Math.PI / n;
                int x = spawn.getX() + (int) (Math.cos(a) * r), z = spawn.getZ() + (int) (Math.sin(a) * r);
                if (near(avoid, x, z, d.radius()) || (anywhere ? level.wet(x, z) : fits(biome(level, x, z), tags) == 0)) continue;
                double f = fitting(level, tags, x, z, d.radius());
                if (f < 0.3 && !anywhere) continue;
                double wide = country(level, d, x, z);
                widest = Math.max(widest, wide);
                hopes.add(new Hope(x, z, f, 40 * f + CapitalRules.COUNTRY * wide - r / 400.0));
            }
        }
        hopes.sort(Comparator.comparingDouble(q -> -q.worth));
        long byBiome = (System.nanoTime() - t) / 1_000_000;
        for (Hope q : hopes) {
            if (found.size() >= 48) break;
            if (shore && (!nearSea(level, d, q.x, q.z) || !coast(level, d, q.x, q.z))) continue;
            found.add(new Place(q.x, q.z, score(level, d, q.x, q.z, q.fit, 4)));
        }
        int looked = found.size();
        RebuildRome.LOGGER.debug("[Capital] {}: {} places by their biome in {} ms, {} by their ground after {} ms", d.name(), hopes.size(), byBiome, looked, (System.nanoTime() - t) / 1_000_000);
        found.sort(Comparator.comparingDouble(q -> -q.score));
        List<Place> fit = new ArrayList<>();
        List<Place> tried = new ArrayList<>();
        for (int i = 0; i < Math.min(shore ? 14 : 6, found.size()) && tried.size() < 10; i++) {
            Place at = found.get(i);
            at = new Place(at.x, at.z, score(level, d, at.x, at.z, fitting(level, tags, at.x, at.z, d.radius()), 7));
            List<Place> here = new ArrayList<>(List.of(at));
            for (int step = 112; step >= 28; step /= 2)
                for (boolean moved = true; moved; ) {
                    moved = false;
                    for (int k = 0; k < 8; k++) {
                        int x = at.x + (int) Math.round(Math.cos(k * Math.PI / 4) * step), z = at.z + (int) Math.round(Math.sin(k * Math.PI / 4) * step);
                        if (near(avoid, x, z, d.radius()) || !anywhere && fits(biome(level, x, z), tags) == 0) continue;
                        double f = fitting(level, tags, x, z, d.radius()), s = f < 0.3 && !anywhere ? Double.NEGATIVE_INFINITY : score(level, d, x, z, f, 7);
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
                if (shore && wonder(level, d, new BlockPos(q.x, 0, q.z), d.radius() + CityService.AROUND, avoid, false) == null) { trials++; continue; }
                tried.add(q);
                trials++;
                double fits = trial(land, d, q.x, q.z);
                RebuildRome.LOGGER.debug("[Capital] {} at {} {}: score {}, trial {}", d.name(), q.x, q.z, q.score, fits);
                fit.add(new Place(q.x, q.z, q.score + fits));
            }
        }
        fit.sort(Comparator.comparingDouble(q -> -q.score));
        Place best = null;                                                      // the best one, harbours only with the sea proved
        for (Place q : fit) if (!shore || wonder(level, d, new BlockPos(q.x, 0, q.z), d.radius() + CityService.AROUND, avoid) != null) { best = q; break; }
        BlockPos out = best == null || best.score < CapitalRules.WORST ? null : new BlockPos(best.x, land.roughGround(best.x, best.z), best.z);
        RebuildRome.LOGGER.info("[Capital] {}: {} places looked at, {} ({} ms)", d.name(), looked,
                out == null ? "no land for it" : "best at " + out.toShortString() + ", score " + Math.round(best.score) + ", rough " + Math.round(survey(land, best.x, best.z, d.radius(), 7)[0]), (System.nanoTime() - t) / 1_000_000);
        return out;
    }

    /** Has the city planned on the rough lie of the land: what the place is worth more or less for it. */
    private static double trial(RoadRules.Terrain land, CapitalDefinition d, int x, int z) {
        int half = d.radius() + CityService.AROUND;
        CityPlan p = CityPlanner.plan(rough(land, x, z, half, 6), half, half,
                CityCatalog.wishes(CityCatalog.INSTANCE.buildings().join(), 5, java.util.Map.of(), d.radius(), d.people()), new CityPlanner.Params(d.radius(), true, true, 0));
        if (p == null) return -100;
        boolean palace = p.lots.stream().anyMatch(l -> l.wish().id().equals(d.palace()) && !l.wish().site().outside());
        return CapitalRules.trial(palace, (int) p.lots.stream().filter(l -> l.wish().site() == io.github.iixtapout.rebuildrome.city.plan.CityWish.Site.AT_FORUM).count(), p.lots.size(), p.wall.gates().size());
    }

    /** The land around a place as a map for the planner, looked at every {@code step} blocks. */
    private static CityMap rough(RoadRules.Terrain land, int x, int z, int half, int step) { return map(land::roughGround, land::roughWater, x, z, half, step); }

    /** @param height topmost solid block of a column @param surface that of the water, if it is above it */
    private static CityMap map(IntBinaryOperator height, IntBinaryOperator surface, int x, int z, int half, int step) {
        int n = 2 * half / step + 2, w = 2 * half + 1;
        int[] g = new int[n * n], water = new int[n * n], ground = new int[w * w], wet = new int[w * w];
        for (int b = 0; b < n; b++)
            for (int a = 0; a < n; a++) {
                g[b * n + a] = height.applyAsInt(x - half + a * step, z - half + b * step);
                water[b * n + a] = surface.applyAsInt(x - half + a * step, z - half + b * step);
            }
        for (int b = 0; b < w; b++)
            for (int a = 0; a < w; a++) {
                int i = b / step * n + a / step;
                double u = a % step / (double) step, v = b % step / (double) step;
                ground[b * w + a] = (int) Math.round((g[i] * (1 - u) + g[i + 1] * u) * (1 - v) + (g[i + n] * (1 - u) + g[i + n + 1] * u) * v);
                int q = (b % step < step / 2 ? 0 : n) + (a % step < step / 2 ? 0 : 1) + i;
                wet[b * w + a] = water[q] > ground[b * w + a] ? water[q] : CityMap.DRY;
            }
        return new CityMap(new HeightGrid(w, w, ground), wet, null);
    }

    private static double score(World w, CapitalDefinition d, int x, int z, double fitting, int steps) {
        BlockPos spawn = w.spawn;
        double[] s = survey(w.land, x, z, d.radius(), steps);
        if (s[3] > 0) return Double.NEGATIVE_INFINITY;                          // the crossing itself in the water
        return CapitalRules.score(fitting, (int) s[0], s[1], s[2] > 0, d.river()) + CapitalRules.COUNTRY * country(w, d, x, z) - Math.hypot(x - spawn.getX(), z - spawn.getZ()) / 400
                - (d.wonder().shore() ? 0.3 : 0.12) * Math.max(0, s[4] - 90);     // a king does not live up in the mountains, a seafaring one still less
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

    /** Open land for the wonder: beyond the fields before the gates, as flat as there is, never in the water. Harbours: a coast, or null. */
    static Spot wonder(World world, CapitalDefinition d, BlockPos city, int cityReach, List<Avoid> avoid) { return wonder(world, d, city, cityReach, avoid, true); }

    /** @param prove harbours: ask the finished land for the way to the sea, not only the estimate */
    private static Spot wonder(World world, CapitalDefinition d, BlockPos city, int cityReach, List<Avoid> avoid, boolean prove) {
        var tags = tags(d);
        boolean shore = d.wonder().shore();
        int reach = d.wonder().reach();
        record Offer(Spot spot, double cost) {}
        List<Offer> offers = new ArrayList<>();
        for (int r = cityReach + reach + 12; r <= cityReach + reach + (shore ? 332 : 172); r += shore ? 24 : 32)
            for (int k = 0; k < (shore ? 36 : 28); k++) {
                double a = k * 2 * Math.PI / (shore ? 36 : 28);
                int x = city.getX() + (int) (Math.cos(a) * r), z = city.getZ() + (int) (Math.sin(a) * r);
                if (Math.max(Math.abs(x - city.getX()), Math.abs(z - city.getZ())) < d.radius() + reach + 8 || near(avoid, x, z, reach)) continue;     // not into a corner of the walls either
                int[] sea = shore ? sea(world, d, x, z) : new int[]{0, 0};
                if (sea == null) continue;
                int wet = 0, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
                double sum = 0, square = 0;
                int n = 0;
                for (int b = -4; b <= 4; b++)
                    for (int c = -4; c <= 4; c++) {
                        int px = x + c * reach / 4, pz = z + b * reach / 4, g = world.ground(px, pz);
                        if (world.wet(px, pz)) wet++;
                        low = Math.min(low, g);
                        high = Math.max(high, g);
                        sum += g;
                        square += (double) g * g;
                        n++;
                    }
                double rough = Math.sqrt(Math.max(0, square / n - sum / n * sum / n));
                double cost = rough * 5 + (high - low) * 0.6 + wet * 4 + (r - cityReach - reach) * 0.03 + 8 * (1 - fits(biome(world, x, z), tags)) + (biome(world, x, z).is(BiomeTags.IS_FOREST) ? 12 : 0);
                if (shore) {                                             // on the level of the sea: neither a pit in the hills nor an island of rubble
                    if (wet > n * 45 / 100 || sum / n > world.sea + 9 || high > world.sea + 26) continue;
                    cost = rough * 2 + Math.max(0, high - world.sea) * 0.8 + wet * 1.2 + (r - cityReach - reach) * (world.drawn ? 0.2 : 0.03) + sea[1] * 0.4 + (sea[1] == 0 ? 6 : 0);
                }
                offers.add(new Offer(new Spot(new BlockPos(x, shore ? world.sea : (int) Math.round(sum / n), z), sea[0], sea[1]), cost));
            }
        offers.sort(Comparator.comparingDouble(Offer::cost));
        if (!shore || !prove) return offers.isEmpty() ? null : offers.getFirst().spot;
        for (Offer o : offers.subList(0, Math.min(PROOFS, offers.size()))) {    // so far the water was an estimate: now the finished land is asked
            int channel = channel(world, d, o.spot.at.getX(), o.spot.at.getZ(), FRONT[o.spot.turns]);
            if (channel >= 0) return new Spot(o.spot.at, o.spot.turns, channel);
        }
        return null;
    }

    /** So many places for a harbour are measured in the finished land before the city is looked for elsewhere. */
    private static final int PROOFS = 12;

    /** Blocks from the edge of the basin to deep, wide water in the finished land; −1 = no ship gets out of here. */
    private static int channel(World w, CapitalDefinition d, int x, int z, int[] f) {
        for (int s = 0; s <= CHANNEL; s += 8) {
            int m = d.wonder().mouth() + s;
            if (!w.deep(x + f[0] * m, z + f[1] * m, 3) || !w.deep(x + f[0] * (m + 8), z + f[1] * (m + 8), 3)) continue;
            int dry = 0;
            for (int far = 16; far <= 112 && dry <= 3; far += 16)
                for (int side = -1; side <= 1; side++) {
                    int q = m + far, off = side * (8 + far / 2);
                    if (!w.deep(x + f[0] * q - f[1] * off, z + f[1] * q + f[0] * off, side == 0 ? 2 : 1)) dry++;
                }
            return dry <= 3 ? s : -1;
        }
        return -1;
    }

    /** Longest channel dug from the basin of a harbour to the open water. */
    static final int CHANNEL = 56;

    /** Which way a harbour in the middle x, z has to look to lie on open water, and how far off that is; null = in none. */
    private static int[] sea(World w, CapitalDefinition d, int x, int z) {
        int[] best = null;
        for (int turns = 0; turns < 4; turns++) {
            int fx = FRONT[turns][0], fz = FRONT[turns][1], blue = 0;
            for (int far = 32; far <= 112; far += 16) {                          // the sea, not a river or a low meadow: the biome knows, and is cheap to ask
                int q = d.wonder().mouth() + CHANNEL / 2 + far;
                Holder<Biome> b = biome(w, x + fx * q, z + fz * q);
                if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_DEEP_OCEAN)) blue++;
            }
            if (blue < 4) continue;
            for (int s = 0; s <= CHANNEL; s += 8) {
                int m = d.wonder().mouth() + s;
                if (!w.wet(x + fx * m, z + fz * m)) continue;
                int open = 0;                                            // from there on nothing but water, a broad stretch of it
                for (int far = 16; far <= 112; far += 16)
                    for (int side = -1; side <= 1; side++) {
                        int q = m + far, off = side * (8 + far / 2);
                        if (w.wet(x + fx * q - fz * off, z + fz * q + fx * off)) open++;
                    }
                if (open >= 18 && (best == null || s < best[1])) best = new int[]{turns, s};
                break;
            }
        }
        return best;
    }
}
