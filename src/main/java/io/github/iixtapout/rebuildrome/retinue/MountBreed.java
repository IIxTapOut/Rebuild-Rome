package io.github.iixtapout.rebuildrome.retinue;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Something to buy for the own stable ({@code data/<ns>/rebuildrome/mount/*.json}): a breed of horses, or the elephant and his
 * armours. Once bought it stays in the stable for good; name, rank and training belong to the place in the retinue and are the
 * same in every saddle.
 *
 * @param mount    the place in the retinue it is for ({@code equus}, {@code elephas})
 * @param cityTier order of the city tier the own city needs to sell it
 * @param peoples  peoples who sell it as well, cheaper and to anybody they are not at war with
 * @param after    what must be in the stable before (the next armour of the elephant)
 * @param coat     coat of the horse (0 white … 6 dark brown); for the elephant the stage of his armour (0–2)
 * @param bonus    ranks of training it has by nature: trait → value added
 */
public record MountBreed(String id, int order, String mount, int price, int cityTier, List<String> peoples, String after, int coat, int markings,
                         double health, Map<String, Double> attributes, Map<String, Double> bonus) {
    /** What the people itself takes less for its own breed. */
    public static final double AT_THE_SOURCE = 0.75;

    static Codec<MountBreed> codec(String id) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("order", 0).forGetter(MountBreed::order),
                Codec.STRING.fieldOf("mount").forGetter(MountBreed::mount),
                Codec.intRange(1, 100000).fieldOf("price").forGetter(MountBreed::price),
                Codec.INT.optionalFieldOf("city_tier", 0).forGetter(MountBreed::cityTier),
                Codec.STRING.listOf().optionalFieldOf("peoples", List.of()).forGetter(MountBreed::peoples),
                Codec.STRING.optionalFieldOf("after", "").forGetter(MountBreed::after),
                Codec.INT.optionalFieldOf("coat", 0).forGetter(MountBreed::coat),
                Codec.INT.optionalFieldOf("markings", 0).forGetter(MountBreed::markings),
                Codec.DOUBLE.fieldOf("health").forGetter(MountBreed::health),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).fieldOf("attributes").forGetter(MountBreed::attributes),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("bonus", Map.of()).forGetter(MountBreed::bonus)
        ).apply(i, (order, mount, price, tier, peoples, after, coat, markings, health, attributes, bonus) ->
                new MountBreed(id, order, mount, price, tier, peoples, after, coat, markings, health, attributes, bonus)));
    }

    public double attribute(String name) { return attributes.getOrDefault("minecraft:generic." + name, 0.0); }

    /** Denarii for a price factor of the seller. */
    public int cost(double factor) { return Math.max(1, (int) Math.round(price * factor)); }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private List<MountBreed> all = List.of();

        private Registry() { super(new Gson(), "rebuildrome/mount"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<MountBreed> loaded = new ArrayList<>();
            files.forEach((id, json) -> codec(id.getPath().substring(id.getPath().lastIndexOf('/') + 1)).parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid mount {}: {}", id, err)).ifPresent(loaded::add));
            loaded.sort(Comparator.comparingInt(MountBreed::order));
            all = List.copyOf(loaded);
            RebuildRome.LOGGER.info("Loaded {} mounts", all.size());
        }

        public List<MountBreed> all() { return all; }

        public MountBreed byId(String id) {
            for (MountBreed b : all) if (b.id.equals(id)) return b;
            return null;
        }
    }
}
