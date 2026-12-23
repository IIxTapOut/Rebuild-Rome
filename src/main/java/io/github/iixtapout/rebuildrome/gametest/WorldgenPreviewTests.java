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
            io.github.iixtapout.rebuildrome.capital.CapitalCensus.report(g.source(), g.rs(), seed, !Boolean.getBoolean("rebuildrome.capitalAll"));
        }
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
