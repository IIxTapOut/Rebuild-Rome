package io.github.iixtapout.rebuildrome.tomb;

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

/**
 * A kind of tomb, from {@code data/<ns>/rebuildrome/tombs/*.json}.
 *
 * @param blueprint what is built ({@code tools/roma/tombs.py} explains the markers in it)
 * @param biomes    biome ids or {@code #tags}; empty = everywhere on land
 * @param guards    who watches over it: entity and gear, drawn at random for every post
 * @param guardian  who rises from the sarcophagus and carries the legend
 */
public record TombType(String id, String blueprint, List<String> biomes, int weight, List<Guard> guards, Guard guardian) {

    public record Guard(String entity, List<String> gear, double health) {
        static final Codec<Guard> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("entity").forGetter(Guard::entity),
                Codec.STRING.listOf().optionalFieldOf("gear", List.of()).forGetter(Guard::gear),
                Codec.DOUBLE.optionalFieldOf("health", 24.0).forGetter(Guard::health)
        ).apply(i, Guard::new));
    }

    private record Data(String blueprint, List<String> biomes, int weight, List<Guard> guards, Guard guardian) {
        static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("blueprint").forGetter(Data::blueprint),
                Codec.STRING.listOf().optionalFieldOf("biomes", List.of()).forGetter(Data::biomes),
                Codec.INT.optionalFieldOf("weight", 10).forGetter(Data::weight),
                Guard.CODEC.listOf().fieldOf("guards").forGetter(Data::guards),
                Guard.CODEC.fieldOf("guardian").forGetter(Data::guardian)
        ).apply(i, Data::new));
    }

    public boolean at(Holder<Biome> biome) {
        for (String b : biomes)
            if (b.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, ResourceLocation.parse(b.substring(1)))) : biome.is(ResourceLocation.parse(b))) return true;
        return false;
    }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private Map<String, TombType> all = Map.of();

        private Registry() { super(new Gson(), "rebuildrome/tombs"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, TombType> m = new TreeMap<>();
            files.forEach((id, json) -> Data.CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid tomb {}: {}", id, err))
                    .ifPresent(d -> m.put(id.getPath(), new TombType(id.getPath(), d.blueprint, d.biomes, d.weight, d.guards, d.guardian))));
            all = java.util.Collections.unmodifiableMap(m);
        }

        public Map<String, TombType> all() { return all; }

        /** Draws a kind that fits the biome; kinds without a list of biomes fit wherever no other does. */
        public TombType choose(Holder<Biome> biome, double roll) {
            List<TombType> fit = all.values().stream().filter(t -> t.at(biome)).toList();
            if (fit.isEmpty()) fit = all.values().stream().filter(t -> t.biomes.isEmpty()).toList();
            double left = roll * fit.stream().mapToInt(TombType::weight).sum();
            for (TombType t : fit) if ((left -= t.weight) < 0) return t;
            return fit.isEmpty() ? null : fit.getLast();
        }
    }
}
