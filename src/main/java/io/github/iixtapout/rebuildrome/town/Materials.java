package io.github.iixtapout.rebuildrome.town;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which goods count as wood, stone, brick or marble, and for how many pieces ({@code data/<ns>/rebuildrome/town_materials/*.json}:
 * {@code {"wood": {"minecraft:oak_log": 4, "#minecraft:planks": 1}, …}}).
 */
public final class Materials extends SimpleJsonResourceReloadListener {
    public static final Materials INSTANCE = new Materials();

    /** @param value pieces one item is worth */
    public record Worth(Stuff stuff, double value) {}

    private Map<Stuff, Map<String, Double>> read = Map.of();
    private Map<String, Worth> goods;

    private Materials() { super(new Gson(), "rebuildrome/town_materials"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<Stuff, Map<String, Double>> m = new HashMap<>();
        files.forEach((id, json) -> {
            for (Stuff s : Stuff.values()) {
                var o = json.getAsJsonObject().getAsJsonObject(s.name().toLowerCase(java.util.Locale.ROOT));
                if (o != null) o.entrySet().forEach(e -> m.computeIfAbsent(s, k -> new LinkedHashMap<>()).put(e.getKey(), e.getValue().getAsDouble()));
            }
        });
        read = m;
        goods = null;
        BuildCost.clear();
    }

    /** By item id; tags are looked up once the game knows them. */
    private Map<String, Worth> goods() {
        Map<String, Worth> g = goods;
        if (g != null) return g;
        g = new HashMap<>();
        for (boolean tags : new boolean[]{true, false})                       // what is named itself counts more than what a tag says
            for (var e : read.entrySet()) for (var x : e.getValue().entrySet()) {
                Worth w = new Worth(e.getKey(), x.getValue());
                if (x.getKey().startsWith("#") != tags) continue;
                if (!tags) g.put(x.getKey(), w);
                else for (var h : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, ResourceLocation.parse(x.getKey().substring(1))))) g.put(BuiltInRegistries.ITEM.getKey(h.value()).toString(), w);
            }
        if (g.size() > 100) goods = g;                                        // (tags are bound a moment after the data is read)
        else RebuildRome.LOGGER.debug("Town materials are not complete yet: {}", g.size());
        return g;
    }

    /** What a good is worth on a building site, null if it is no building material. */
    public Worth of(String item) { return goods().get(item); }

    public Worth of(Item item) { return item == Items.AIR ? null : of(BuiltInRegistries.ITEM.getKey(item).toString()); }
}
