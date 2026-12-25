package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Samples the real overworld generator (incl. Tectonic + Nature's Spirit) over a 4096×4096 area and writes a
 * height/biome map to rr_exports/worldgen_preview.map – rendered by tools/render_worldgen.py.
 * Lets us judge terrain settings (mountain spacing, flat land, coasts) without generating a world.
 */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorldgenPreviewTests {
    private static final int SIZE = 4096, STEP = 32;

    /** The real overworld generator with the biomes and terrain of the installed mods, without creating a world. */
    private record Generator(net.minecraft.world.level.chunk.ChunkGenerator gen, net.minecraft.world.level.biome.BiomeSource source, RandomState rs) {}

    private static Generator overworld(GameTestHelper helper, long seed) {
        var reg = helper.getLevel().registryAccess();
        Holder<NoiseGeneratorSettings> settings = reg.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        net.minecraft.world.level.biome.BiomeSource source = MultiNoiseBiomeSource.createFromPreset(reg.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        net.minecraft.world.level.chunk.ChunkGenerator gen = new NoiseBasedChunkGenerator((MultiNoiseBiomeSource) source, settings);
        // Biome mods (Nature's Spirit) inject their biomes through Lithostitched when a real world starts.
        // Replay that injection on our temporary overworld so the preview shows them too.
        try {
            var stems = new net.minecraft.core.MappedRegistry<net.minecraft.world.level.dimension.LevelStem>(
                    Registries.LEVEL_STEM, com.mojang.serialization.Lifecycle.stable());
            var dimType = reg.registryOrThrow(Registries.DIMENSION_TYPE).getHolderOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.OVERWORLD);
            net.minecraft.core.Registry.register(stems, net.minecraft.world.level.dimension.LevelStem.OVERWORLD,
                    new net.minecraft.world.level.dimension.LevelStem(dimType, gen));
            Class.forName("dev.worldgen.lithostitched.impl.LithostitchedInternalHooks")
                    .getMethod("applyModifiersAndInjections", net.minecraft.core.RegistryAccess.class, net.minecraft.core.Registry.class, long.class)
                    .invoke(null, reg, stems, seed);
            gen = stems.get(net.minecraft.world.level.dimension.LevelStem.OVERWORLD).generator();
            source = gen.getBiomeSource();
            RebuildRome.LOGGER.info("[GameTest] Lithostitched biome injection replayed: {} biomes possible", source.possibleBiomes().size());
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("[GameTest] could not replay Lithostitched injection: {}", t.toString());
        }
        RandomState rs = RandomState.create(settings.value(), reg.lookupOrThrow(Registries.NOISE), seed);
        return new Generator(gen, source, rs);
    }

    /**
     * Height maps of real places for the city planner's test bench (src/test/resources/terrains): places on land a player
     * might found a city at, from plains to mountains, coasts and rivers. {@code -PcityTerrains=<count>}
     */
    @GameTest(template = "empty_small", timeoutTicks = 24000, required = false)
    public static void city_terrains(GameTestHelper helper) throws Exception {
        int wanted = Integer.getInteger("rebuildrome.cityTerrains", 0);
        if (wanted <= 0) { helper.succeed(); return; }
        final int half = 200, step = 4, n = 2 * half / step + 1;
        Path out = FMLPaths.GAMEDIR.get().resolve("rr_exports/terrains");
        Files.createDirectories(out);
        LevelHeightAccessor height = LevelHeightAccessor.create(-64, 384);
        java.util.Random rnd = new java.util.Random(77);
        Generator g = overworld(helper, 20261220L);
        int found = 0;
        for (int tries = 0; tries < 4000 && found < wanted; tries++) {
            int cx = (rnd.nextInt(24000) - 12000) & ~3, cz = (rnd.nextInt(24000) - 12000) & ~3;
            int min = 999, max = -99;
            boolean land = true;
            for (int dz = -24; dz <= 24 && land; dz += 12)
                for (int dx = -24; dx <= 24 && land; dx += 12) {
                    int h = g.gen().getBaseHeight(cx + dx, cz + dz, Heightmap.Types.OCEAN_FLOOR_WG, height, g.rs()) - 1;
                    min = Math.min(min, h); max = Math.max(max, h);
                    land = h >= 62;
                }
            if (!land || max - min > 16) continue;                      // nobody puts his forum here
            short[] data = new short[n * n];
            for (int z = 0; z < n; z++)
                for (int x = 0; x < n; x++)
                    data[z * n + x] = (short) (g.gen().getBaseHeight(cx - half + x * step, cz - half + z * step, Heightmap.Types.OCEAN_FLOOR_WG, height, g.rs()) - 1);
            Holder<Biome> b = g.source().getNoiseBiome(QuartPos.fromBlock(cx), QuartPos.fromBlock(min), QuartPos.fromBlock(cz), g.rs().sampler());
            String biome = b.unwrapKey().map(k -> k.location().getPath()).orElse("unknown");
            try (var o = new java.io.DataOutputStream(new java.util.zip.GZIPOutputStream(Files.newOutputStream(out.resolve(String.format("%02d_%s.hmap", found, biome)))))) {
                o.writeInt(n); o.writeInt(step); o.writeInt(62);          // size, blocks per cell, y of the sea surface
                for (short v : data) o.writeShort(v);
            }
            found++;
            RebuildRome.LOGGER.info("[GameTest] terrain {} at {},{}: {} ({}..{})", found, cx, cz, biome, min, max);
        }
        helper.succeed();
    }

    /** Where the capitals would lie in many worlds: {@code -PcapitalSeeds=<count>} (about half a minute each). Harbours must find the sea. */
    @GameTest(template = "empty_small", timeoutTicks = 240000, required = false)
    public static void capital_seeds(GameTestHelper helper) {
        int wanted = Integer.getInteger("rebuildrome.capitalSeeds", 0);
        for (int i = 0; i < wanted; i++) {
            long seed = 20261223L * 31 + i * 7919L;
            Generator g = overworld(helper, seed);
            io.github.iixtapout.rebuildrome.capital.CapitalCensus.report(g.gen(), g.rs(), seed, !Boolean.getBoolean("rebuildrome.capitalAll"));
        }
        helper.succeed();
    }

    /** Where Rome would lie in many worlds, with the land there for the test bench: {@code -PromeSeeds=<count>}. */
    @GameTest(template = "empty_small", timeoutTicks = 240000, required = false)
    public static void rome_seeds(GameTestHelper helper) throws Exception {
        Path out = FMLPaths.GAMEDIR.get().resolve("rr_exports/rome");
        Files.createDirectories(out);
        for (int i = 0; i < Integer.getInteger("rebuildrome.romeSeeds", 0); i++) {
            long seed = 20261223L * 31 + i * 7919L;
            Generator g = overworld(helper, seed);
            io.github.iixtapout.rebuildrome.capital.CapitalCensus.rome(g.gen(), g.rs(), seed, out);
        }
        helper.succeed();
    }

    /** How many cells of a world get a village, and on how even ground: {@code -PvillageSeeds=<count>}, log {@code [Villages]}. */
    @GameTest(template = "empty_small", timeoutTicks = 240000, required = false)
    public static void village_seeds(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        for (int i = 0; i < Integer.getInteger("rebuildrome.villageSeeds", 0); i++) {
            long seed = i == 0 ? 20261220L : 20261223L * 31 + i * 7919L, t = System.nanoTime();
            Generator g = overworld(helper, seed);
            var land = io.github.iixtapout.rebuildrome.road.RoadService.land(g.rs(), 63, net.minecraft.world.level.LevelHeightAccessor.create(-64, 384));
            int cells = 0, none = 0, lotWet = 0, nobody = 0;
            java.util.List<Double> lots = new java.util.ArrayList<>(), best = new java.util.ArrayList<>();
            java.util.Map<String, Integer> who = new java.util.TreeMap<>();
            for (int cx = -4; cx < 4; cx++) for (int cz = -4; cz < 4; cz++) {
                cells++;
                int[] lot = io.github.iixtapout.rebuildrome.settlement.gen.SettlementCells.candidate(cx, cz, 800, seed);
                double a = io.github.iixtapout.rebuildrome.settlement.gen.SiteScout.score(land, lot[0], lot[1]);
                if (a >= 1000) lotWet++; else lots.add(a);
                var places = io.github.iixtapout.rebuildrome.settlement.gen.SiteScout.places(cx, cz, 800, seed, land);
                if (places.isEmpty()) { none++; continue; }
                int[] p = places.get(0);
                best.add(io.github.iixtapout.rebuildrome.settlement.gen.SiteScout.score(land, p[0], p[1]));
                var biome = g.source().getNoiseBiome(p[0] >> 2, land.roughGround(p[0], p[1]) >> 2, p[1] >> 2, g.rs().sampler());
                String c = biome.is(net.minecraft.tags.BiomeTags.IS_OCEAN) || biome.is(net.minecraft.tags.BiomeTags.IS_RIVER) ? null
                        : io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, biome, io.github.iixtapout.rebuildrome.settlement.gen.SettlementCells.roll(cx, cz, seed, 2));
                if (c == null) { nobody++; RebuildRome.LOGGER.info("[Villages] nobody lives in {}", biome.unwrapKey().map(k -> k.location().toString()).orElse("?")); }
                else who.merge(c, 1, Integer::sum);
            }
            lots.sort(null);
            best.sort(null);
            RebuildRome.LOGGER.info(String.format(java.util.Locale.ROOT, "[Villages] seed %d: %d cells, lot in the water %d, rise at the lot %.1f (middle) %.1f (3 of 4), no dry place at all %d, rise at the best place %.1f / %.1f, no people %d, %s, %.0f ms a cell",
                    seed, cells, lotWet, lots.get(lots.size() / 2), lots.get(lots.size() * 3 / 4), none, best.get(best.size() / 2), best.get(best.size() * 3 / 4), nobody, who, (System.nanoTime() - t) / 1e6 / cells));
        }
        helper.succeed();
    }

    /** The quick look at a column of the generator gives exactly the generator's own numbers, and is a good deal quicker. */
    @GameTest(template = "empty_small", timeoutTicks = 2400)
    public static void a_quick_look_at_the_ground_is_exact(GameTestHelper helper) {
        RandomState rs = overworld(helper, 4711).rs();
        var plain = rs.router().initialDensityWithoutJaggedness();
        var quick = io.github.iixtapout.rebuildrome.core.ColumnNoise.surface(rs);
        java.util.Random rnd = new java.util.Random(5);
        long a = 0, b = 0;
        for (int i = 0; i < 300; i++) {
            int x = rnd.nextInt(20000) - 10000, z = rnd.nextInt(20000) - 10000;
            double[] one = new double[20], two = new double[20];
            long t = System.nanoTime();
            for (int k = 0; k < 20; k++) one[k] = plain.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 300 - 16 * k, z));
            a += System.nanoTime() - t;
            t = System.nanoTime();
            for (int k = 0; k < 20; k++) two[k] = quick.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 300 - 16 * k, z));
            b += System.nanoTime() - t;
            for (int k = 0; k < 20; k++) helper.assertTrue(one[k] == two[k], "column " + x + " " + z + " at " + (300 - 16 * k) + ": " + one[k] + " and " + two[k]);
        }
        RebuildRome.LOGGER.info("[GameTest] a column of noise: {} µs, quick {} µs", a / 300000, b / 300000);
        helper.succeed();
    }

    /**
     * Do the villages around a capital belong to its people? {@code -PrealmSeeds=<count>}, log {@code [Realms]}: of the villages within
     * 1600 blocks of every capital those of its own people, and how far the nearest of them is; first by land alone, then with realms.
     */
    @GameTest(template = "empty_small", timeoutTicks = 240000, required = false)
    public static void realm_seeds(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        if (Boolean.getBoolean("rebuildrome.realmBiomes")) {
            Generator g = overworld(helper, 1);
            for (Holder<Biome> b : g.source().possibleBiomes()) RebuildRome.LOGGER.info("[Biome] {} | {} | {} | {}", b.unwrapKey().map(k -> k.location().toString()).orElse("?"),
                    String.format(java.util.Locale.ROOT, "%.2f %.2f", b.value().getBaseTemperature(), b.value().getModifiedClimateSettings().downfall()),
                    io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b, 0.5), b.tags().map(t -> t.location().toString()).filter(t -> t.startsWith("c:is_") || t.startsWith("minecraft:is_") || t.startsWith("natures_spirit:is_")).sorted().toList());
        }
        java.util.Map<String, int[]> sum = new java.util.TreeMap<>();                // people → {own, all, own with realms, villages, villages with realms, worlds without an own village near, with realms}
        for (int i = 0; i < Integer.getInteger("rebuildrome.realmSeeds", 0); i++) {
            long seed = 20261223L * 31 + i * 7919L;
            Generator g = overworld(helper, seed);
            var land = io.github.iixtapout.rebuildrome.road.RoadService.land(g.rs(), 63, net.minecraft.world.level.LevelHeightAccessor.create(-64, 384));
            var seats = io.github.iixtapout.rebuildrome.capital.CapitalCensus.seats(g.gen(), g.rs(), seed);
            record Village(int x, int z, String before, String now, String land) {}
            java.util.List<Village> villages = new java.util.ArrayList<>();
            for (int cx = -8; cx < 8; cx++) for (int cz = -8; cz < 8; cz++) {
                boolean chance = io.github.iixtapout.rebuildrome.settlement.gen.SettlementCells.roll(cx, cz, seed, 1) <= io.github.iixtapout.rebuildrome.core.RRConfig.SETTLEMENT_CHANCE.get();
                var places = io.github.iixtapout.rebuildrome.settlement.gen.SiteScout.places(cx, cz, 800, seed, land);
                java.util.function.Function<int[], Holder<Biome>> at = p -> g.source().getNoiseBiome(p[0] >> 2, land.roughGround(p[0], p[1]) >> 2, p[1] >> 2, g.rs().sampler());
                double roll = io.github.iixtapout.rebuildrome.settlement.gen.SettlementCells.roll(cx, cz, seed, 2);
                if (chance) for (int[] p : places) {                                       // by land alone, as it was until 24.12.
                    if (seats.stream().anyMatch(s -> Math.hypot(s.x() - p[0], s.z() - p[1]) < 330)) continue;
                    if (!at.apply(p).is(net.minecraft.tags.BiomeTags.IS_OCEAN) && !at.apply(p).is(net.minecraft.tags.BiomeTags.IS_RIVER))
                        villages.add(new Village(p[0], p[1], io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, at.apply(p), roll), "-", ""));
                    break;
                }
                if (chance || io.github.iixtapout.rebuildrome.settlement.gen.Realms.ruler(cx * 800 + 400, cz * 800 + 400, seats) != null)
                    for (int[] p : io.github.iixtapout.rebuildrome.settlement.gen.Realms.prefer(places, at, q -> io.github.iixtapout.rebuildrome.settlement.gen.SiteScout.score(land, q[0], q[1]), seats)) {
                        if (seats.stream().anyMatch(s -> Math.hypot(s.x() - p[0], s.z() - p[1]) < 330)) continue;
                        if (!at.apply(p).is(net.minecraft.tags.BiomeTags.IS_OCEAN) && !at.apply(p).is(net.minecraft.tags.BiomeTags.IS_RIVER))
                            villages.add(new Village(p[0], p[1], "-", io.github.iixtapout.rebuildrome.settlement.gen.Realms.choose(biomes, at.apply(p), roll, p[0], p[1], seats), at.apply(p).unwrapKey().map(k -> k.location().getPath()).orElse("?")));
                        break;
                    }
            }
            for (var s : seats) {
                int[] n = sum.computeIfAbsent(s.culture(), k -> new int[8]);
                int own = 0, all = 0, ownNow = 0, allNow = 0;
                StringBuilder others = new StringBuilder();
                double near = 99999, nearNow = 99999;
                for (Village v : villages) {
                    double d = Math.hypot(v.x - s.x(), v.z - s.z());
                    if (java.util.Objects.equals(s.culture(), v.before)) near = Math.min(near, d);
                    if (s.culture().equals(v.now)) nearNow = Math.min(nearNow, d);
                    if (d > 1600) continue;
                    if ("-".equals(v.before)) allNow++; else all++;
                    if (!"-".equals(v.before)) ; else if (!s.culture().equals(v.now)) others.append(' ').append(v.land).append(':').append(v.now);
                    if (java.util.Objects.equals(s.culture(), v.before)) own++;
                    if (s.culture().equals(v.now)) ownNow++;
                }
                n[0] += own; n[1] += all; n[2] += ownNow; n[7] += allNow;
                n[3] += (int) villages.stream().filter(v -> java.util.Objects.equals(s.culture(), v.before)).count();
                n[4] += (int) villages.stream().filter(v -> s.culture().equals(v.now)).count();
                if (own == 0) n[5]++;
                if (ownNow == 0) n[6]++;
                RebuildRome.LOGGER.info(String.format(java.util.Locale.ROOT, "[Realms] world %d, %-12s at %6d %6d: own %d of %d (nearest %.0f), with realms %d of %d (nearest %.0f), others:%s",
                        i, s.culture(), s.x(), s.z(), own, all, near, ownNow, allNow, nearNow, others));
            }
        }
        sum.forEach((k, n) -> RebuildRome.LOGGER.info("[Realms] {}: own villages near the capital {} of {}, with realms {} of {}; in the whole country {}, with realms {}; worlds without one near {}, with realms {}", k, n[0], n[1], n[2], n[7], n[3], n[4], n[5], n[6]));
        helper.succeed();
    }

    @GameTest(template = "empty_small", timeoutTicks = 2400, required = false)
    public static void worldgen_preview(GameTestHelper helper) throws Exception {
        if (!Boolean.getBoolean("rebuildrome.worldgenPreview")) { // slow (~1 min): only on demand
            helper.succeed();
            return;
        }
        Generator g = overworld(helper, 20261220L);
        var gen = g.gen();
        var source = g.source();
        var rs = g.rs();
        LevelHeightAccessor height = LevelHeightAccessor.create(-64, 384);

        Path out = FMLPaths.GAMEDIR.get().resolve("rr_exports");
        Files.createDirectories(out);
        int n = SIZE / STEP;
        try (Writer w = Files.newBufferedWriter(out.resolve("worldgen_preview.map"), StandardCharsets.UTF_8)) {
            w.write(n + " " + STEP + "\n");
            for (int zi = 0; zi < n; zi++) {
                StringBuilder sb = new StringBuilder();
                for (int xi = 0; xi < n; xi++) {
                    int x = xi * STEP - SIZE / 2, z = zi * STEP - SIZE / 2;
                    int h = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, rs);
                    Holder<Biome> b = source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(Math.max(h, 63)), QuartPos.fromBlock(z), rs.sampler());
                    if (xi > 0) sb.append(' ');
                    sb.append(h).append(',').append(b.unwrapKey().map(k -> k.location().toString()).orElse("?"));
                }
                w.write(sb.append('\n').toString());
            }
        }
        RebuildRome.LOGGER.info("[GameTest] worldgen preview written");
        helper.succeed();
    }
}
