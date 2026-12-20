package io.github.iixtapout.rebuildrome.culture;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Loads all cultures from data/<ns>/rebuildrome/cultures/*.json on every datapack reload. */
public final class CultureRegistry extends SimpleJsonResourceReloadListener {
    public static final CultureRegistry INSTANCE = new CultureRegistry();

    private Map<ResourceLocation, CultureDefinition> cultures = Map.of();

    private CultureRegistry() {
        super(new Gson(), "rebuildrome/cultures");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, CultureDefinition> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> CultureDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid culture {}: {}", id, err))
                .ifPresent(def -> loaded.put(id, def)));
        cultures = Collections.unmodifiableMap(loaded);
        RebuildRome.LOGGER.info("Loaded {} cultures: {}", cultures.size(), cultures.keySet());
    }

    public Optional<CultureDefinition> get(ResourceLocation id) {
        return Optional.ofNullable(cultures.get(id));
    }

    public Map<ResourceLocation, CultureDefinition> all() {
        return cultures;
    }
}
