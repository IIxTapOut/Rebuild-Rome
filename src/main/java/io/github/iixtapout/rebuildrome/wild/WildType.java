package io.github.iixtapout.rebuildrome.wild;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * A kind of small place in the empty country, from {@code data/<ns>/rebuildrome/wild/*.json} (docs/systeme/unterwegs.md).
 *
 * @param blueprint what stands there (drawn by {@code tools/roma/wild.py})
 * @param biomes    biome ids or {@code #tags}
 * @param span      how uneven the ground may be
 * @param animals   entity ids and how many of them live there
 */
public record WildType(String id, String blueprint, List<String> biomes, int weight, int span, Map<String, Integer> animals) {

    private record Data(String blueprint, List<String> biomes, int weight, int span, Map<String, Integer> animals) {
        static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("blueprint").forGetter(Data::blueprint),
                Codec.STRING.listOf().fieldOf("biomes").forGetter(Data::biomes),
                Codec.INT.optionalFieldOf("weight", 10).forGetter(Data::weight),
                Codec.INT.optionalFieldOf("span", 5).forGetter(Data::span),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("animals", Map.of()).forGetter(Data::animals)
        ).apply(i, Data::new));
    }

    public boolean at(Holder<Biome> biome) {
        for (String b : biomes)
            if (b.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, ResourceLocation.parse(b.substring(1)))) : biome.is(ResourceLocation.parse(b))) return true;
        return false;
    }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private Map<String, WildType> all = Map.of();

        private Registry() { super(new Gson(), "rebuildrome/wild"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, WildType> out = new TreeMap<>();
            files.forEach((id, json) -> Data.CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(e -> RebuildRome.LOGGER.error("Invalid wild place {}: {}", id, e))
                    .ifPresent(d -> out.put(id.getPath(), new WildType(id.getPath(), d.blueprint, d.biomes, d.weight, d.span, d.animals))));
            all = out;
            RebuildRome.LOGGER.info("Loaded {} kinds of small places", all.size());
        }

        public Map<String, WildType> all() { return all; }

        /** One of those that fit the land; {@code wanted} leaves out what stands nearby already. Null = none. */
        WildType choose(Holder<Biome> biome, double roll, Predicate<WildType> wanted) {
            List<WildType> fit = all.values().stream().filter(t -> t.at(biome) && wanted.test(t)).toList();
            double sum = fit.stream().mapToInt(WildType::weight).sum() * roll;
            for (WildType t : fit) if ((sum -= t.weight) < 0) return t;
            return null;
        }
    }
}
