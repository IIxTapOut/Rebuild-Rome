package io.github.iixtapout.rebuildrome.trade.market;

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

/**
 * One counter of the city's market ({@code data/<ns>/rebuildrome/market/*.json}).
 * @param pocket the goods go to the buyer himself, never to the storehouse
 */
public record MarketGroup(String id, int order, String icon, boolean pocket, List<Lot> lots) {
    /** So many pieces for so many denarii, from this city tier on. */
    public record Lot(String item, int count, int price, int tier) {
        static final Codec<Lot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("item").forGetter(Lot::item),
                Codec.intRange(1, 1024).fieldOf("count").forGetter(Lot::count),
                Codec.intRange(1, 10000).fieldOf("price").forGetter(Lot::price),
                Codec.INT.optionalFieldOf("tier", 0).forGetter(Lot::tier)
        ).apply(i, Lot::new));
    }

    private static Codec<MarketGroup> codec(String id) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("order", 0).forGetter(MarketGroup::order),
                Codec.STRING.fieldOf("icon").forGetter(MarketGroup::icon),
                Codec.BOOL.optionalFieldOf("pocket", false).forGetter(MarketGroup::pocket),
                Lot.CODEC.listOf().fieldOf("lots").forGetter(MarketGroup::lots)
        ).apply(i, (order, icon, pocket, lots) -> new MarketGroup(id, order, icon, pocket, List.copyOf(lots))));
    }

    /** All counters, in the order of the menu. */
    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private List<MarketGroup> all = List.of();

        private Registry() { super(new Gson(), "rebuildrome/market"); }

        @Override
        protected void apply(java.util.Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<MarketGroup> loaded = new ArrayList<>();
            files.forEach((id, json) -> codec(id.getPath().substring(id.getPath().lastIndexOf('/') + 1)).parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid market group {}: {}", id, err)).ifPresent(loaded::add));
            loaded.sort(Comparator.comparingInt(MarketGroup::order));
            all = List.copyOf(loaded);
            RebuildRome.LOGGER.info("Loaded {} market groups with {} lots", all.size(), all.stream().mapToInt(g -> g.lots().size()).sum());
        }

        public List<MarketGroup> all() { return all; }
    }
}
