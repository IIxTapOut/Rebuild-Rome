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

    @GameTest(template = "empty_small", timeoutTicks = 2400, required = false)
    public static void worldgen_preview(GameTestHelper helper) throws Exception {
        if (!Boolean.getBoolean("rebuildrome.worldgenPreview")) { // slow (~1 min): only on demand
            helper.succeed();
            return;
        }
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
                    .invoke(null, reg, stems, 20261220L);
            gen = stems.get(net.minecraft.world.level.dimension.LevelStem.OVERWORLD).generator();
            source = gen.getBiomeSource();
            RebuildRome.LOGGER.info("[GameTest] Lithostitched biome injection replayed: {} biomes possible", source.possibleBiomes().size());
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("[GameTest] could not replay Lithostitched injection: {}", t.toString());
        }
        RandomState rs = RandomState.create(settings.value(), reg.lookupOrThrow(Registries.NOISE), 20261220L);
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
