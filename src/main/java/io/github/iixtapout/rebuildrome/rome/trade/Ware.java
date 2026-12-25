package io.github.iixtapout.rebuildrome.rome.trade;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Something that is traded by the load in Rome ({@code data/<ns>/rebuildrome/exchange/*.json}).
 *
 * @param pack    pieces in a load
 * @param base    what Rome usually pays for it, in denarii
 * @param swing   how restless its price is
 * @param tag     what it is wanted for: food, feast, war, build, temple, luxury
 * @param peoples who delivers it: dear when Rome is at war with them
 */
public record Ware(String id, String item, int pack, double base, double swing, String tag, List<String> peoples) {
    private static final Codec<Ware> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Ware::id), Codec.STRING.fieldOf("item").forGetter(Ware::item), Codec.intRange(1, 1024).fieldOf("pack").forGetter(Ware::pack),
            Codec.doubleRange(0.1, 10000).fieldOf("base").forGetter(Ware::base), Codec.doubleRange(0, 1).optionalFieldOf("swing", 0.1).forGetter(Ware::swing),
            Codec.STRING.optionalFieldOf("tag", "").forGetter(Ware::tag), Codec.STRING.listOf().optionalFieldOf("peoples", List.of()).forGetter(Ware::peoples)
    ).apply(i, Ware::new));

    public Item thing() { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(item)).orElse(Items.AIR); }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private Map<String, Ware> all = Map.of();

        private Registry() { super(new Gson(), "rebuildrome/exchange"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, Ware> l = new LinkedHashMap<>();
            files.forEach((id, json) -> CODEC.listOf().fieldOf("wares").codec().parse(JsonOps.INSTANCE, json).resultOrPartial(e -> RebuildRome.LOGGER.error("Invalid wares {}: {}", id, e))
                    .ifPresent(x -> x.stream().filter(w -> w.thing() != Items.AIR).forEach(w -> l.put(w.id, w))));             // from a mod that is not there: left out
            all = java.util.Collections.unmodifiableMap(l);
            RebuildRome.LOGGER.info("Loaded {} wares of the trading house", all.size());
        }

        public List<Ware> all() { return List.copyOf(all.values()); }
        public Ware of(String id) { return all.get(id); }
    }
}
