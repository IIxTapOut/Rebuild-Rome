package io.github.iixtapout.rebuildrome.retinue;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** The places in a player's retinue, from data/&lt;ns&gt;/rebuildrome/retinue/*.json. */
public final class RetinueRegistry extends SimpleJsonResourceReloadListener {
    public static final RetinueRegistry INSTANCE = new RetinueRegistry();
    private List<RetinueDefinition> all = List.of();

    private RetinueRegistry() {
        super(new Gson(), "rebuildrome/retinue");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<RetinueDefinition> loaded = new ArrayList<>();
        files.forEach((id, json) -> RetinueDefinition.codec(id.getPath().substring(id.getPath().lastIndexOf('/') + 1)).parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid retinue {}: {}", id, err)).ifPresent(loaded::add));
        loaded.sort(Comparator.comparingInt(RetinueDefinition::order));
        all = List.copyOf(loaded);
        RebuildRome.LOGGER.info("Loaded retinue: {}", all.stream().map(RetinueDefinition::id).toList());
    }

    public List<RetinueDefinition> all() { return all; }

    public RetinueDefinition byId(String id) {
        for (RetinueDefinition d : all) if (d.id().equals(id)) return d;
        return null;
    }

    /** The places for something to ride on. */
    public List<RetinueDefinition> mounts() { return all.stream().filter(RetinueDefinition::horse).toList(); }

    public RetinueDefinition horse() {
        for (RetinueDefinition d : all) if (d.horse()) return d;
        return null;
    }
}
