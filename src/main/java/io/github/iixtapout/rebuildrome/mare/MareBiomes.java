package io.github.iixtapout.rebuildrome.mare;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/** The biomes of the drawn world, see {@link MareClimate}. */
public final class MareBiomes extends BiomeSource {
    public static final MapCodec<MareBiomes> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(RegistryOps.retrieveGetter(Registries.BIOME)).apply(i, i.stable(MareBiomes::new)));

    private final Map<String, Holder<Biome>> biomes = new HashMap<>();

    private MareBiomes(HolderGetter<Biome> all) {
        MareClimate.BIOMES.forEach((id, otherwise) -> {
            var b = all.get(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(id)));
            biomes.put(id, b.isPresent() || otherwise == null ? b.orElseThrow() : all.getOrThrow(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(otherwise))));
        });
    }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }
    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() { return biomes.values().stream().distinct(); }

    /** The last columns asked for: a chunk asks for the same sixteen again on every level. */
    private static final class Columns {
        final long[] key = new long[256];
        final String[] land = new String[256];
        final double[] height = new double[256];
        MareClimate of;
    }

    private static final ThreadLocal<Columns> COLUMNS = ThreadLocal.withInitial(Columns::new);

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        MareClimate m = MareWorld.climate();
        Columns c = COLUMNS.get();
        if (c.of != m) { c.of = m; java.util.Arrays.fill(c.land, null); }
        int slot = (qx & 15) << 4 | qz & 15;
        long key = (long) qx << 32 | qz & 0xFFFFFFFFL;
        double x = qx * 4 + 2, z = qz * 4 + 2, y = qy * 4 + 2;
        if (c.land[slot] == null || c.key[slot] != key) {
            c.key[slot] = key;
            c.land[slot] = m.surface(x, z);
            c.height[slot] = MareWorld.map().surface(x, z);
        }
        String below = m.below(x, y, z, c.height[slot] - y);
        return biomes.get(below == null ? c.land[slot] : below);
    }
}
