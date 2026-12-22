package io.github.iixtapout.rebuildrome.industry;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A kind of resource building ({@code data/<ns>/rebuildrome/industries/*.json}): its blueprint and what it brings per day. */
public record Industry(String id, int order, String blueprint, String icon, Map<String, Integer> products) {
    private static Codec<Industry> codec(String id) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("order", 0).forGetter(Industry::order),
                Codec.STRING.fieldOf("blueprint").forGetter(Industry::blueprint),
                Codec.STRING.fieldOf("icon").forGetter(Industry::icon),
                Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("products").forGetter(Industry::products)
        ).apply(i, (order, blueprint, icon, products) -> new Industry(id, order, blueprint, icon, new LinkedHashMap<>(products))));
    }

    /** All kinds, in the order of the menu. */
    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private List<Industry> all = List.of();

        private Registry() { super(new Gson(), "rebuildrome/industries"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<Industry> loaded = new ArrayList<>();
            files.forEach((id, json) -> codec(id.getPath().substring(id.getPath().lastIndexOf('/') + 1)).parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid industry {}: {}", id, err)).ifPresent(loaded::add));
            loaded.sort(Comparator.comparingInt(Industry::order));
            all = List.copyOf(loaded);
            RebuildRome.LOGGER.info("Loaded {} industries with {} goods", all.size(), all.stream().mapToInt(x -> x.products().size()).sum());
        }

        public List<Industry> all() { return all; }
    }
}
