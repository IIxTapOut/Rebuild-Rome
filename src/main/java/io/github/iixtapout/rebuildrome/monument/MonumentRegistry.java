package io.github.iixtapout.rebuildrome.monument;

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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Loads prestige building definitions from data/<ns>/rebuildrome/monuments/*.json (id = file name). */
public final class MonumentRegistry extends SimpleJsonResourceReloadListener {
    public static final MonumentRegistry INSTANCE = new MonumentRegistry();

    private record Json(List<String> blueprints, int max, Map<String, Integer> bonuses) {}

    private static final Codec<Json> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().fieldOf("blueprints").forGetter(Json::blueprints),
            Codec.INT.optionalFieldOf("max", 1).forGetter(Json::max),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("bonuses", Map.of()).forGetter(Json::bonuses)
    ).apply(i, Json::new));

    private List<MonumentDefinition> all = List.of();

    private MonumentRegistry() {
        super(new Gson(), "rebuildrome/monuments");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<MonumentDefinition> loaded = new ArrayList<>();
        files.forEach((id, json) -> CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid monument {}: {}", id, err))
                .ifPresent(j -> {
                    Map<Bonus, Integer> b = new EnumMap<>(Bonus.class);
                    j.bonuses().forEach((k, v) -> {
                        Bonus bonus = Bonus.byKey(k);
                        if (bonus == null) RebuildRome.LOGGER.error("Monument {}: unknown bonus {}", id, k);
                        else b.put(bonus, v);
                    });
                    String name = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
                    loaded.add(new MonumentDefinition(name, List.copyOf(j.blueprints()), j.max(), Map.copyOf(b)));
                }));
        all = List.copyOf(loaded);
        RebuildRome.LOGGER.info("Loaded {} monument definitions", all.size());
    }

    public List<MonumentDefinition> all() {
        return all;
    }
}
