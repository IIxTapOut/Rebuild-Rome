package io.github.iixtapout.rebuildrome.settlement.plan;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Loads data/<ns>/rebuildrome/blueprint_pools/*.json; the file name is the culture id (e.g. greek). */
public final class BlueprintPoolRegistry extends SimpleJsonResourceReloadListener {
    public static final BlueprintPoolRegistry INSTANCE = new BlueprintPoolRegistry();
    private Map<String, BlueprintPool> pools = Map.of();

    private BlueprintPoolRegistry() {
        super(new Gson(), "rebuildrome/blueprint_pools");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, BlueprintPool> loaded = new HashMap<>();
        files.forEach((id, json) -> BlueprintPool.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid blueprint pool {}: {}", id, err))
                .ifPresent(pool -> loaded.put(id.getPath(), pool)));
        pools = Map.copyOf(loaded);
        RebuildRome.LOGGER.info("Loaded blueprint pools: {}", pools.keySet());
    }

    public Optional<BlueprintPool> get(String cultureId) {
        return Optional.ofNullable(pools.get(cultureId));
    }
}
