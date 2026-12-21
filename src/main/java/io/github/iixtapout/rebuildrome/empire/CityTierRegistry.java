package io.github.iixtapout.rebuildrome.empire;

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
import java.util.Optional;

/** Loads the city tier ladder from data/<ns>/rebuildrome/city_tiers/*.json. */
public final class CityTierRegistry extends SimpleJsonResourceReloadListener {
    public static final CityTierRegistry INSTANCE = new CityTierRegistry();

    /** JSON format (kept here so {@link CityTierDefinition} stays free of Minecraft libraries for unit tests). */
    public static final Codec<CityTierDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(CityTierDefinition::id),
            Codec.INT.fieldOf("order").forGetter(CityTierDefinition::order),
            Codec.INT.optionalFieldOf("min_citizens", 0).forGetter(CityTierDefinition::minCitizens),
            Codec.INT.optionalFieldOf("min_town_hall", 0).forGetter(CityTierDefinition::minTownHall),
            Codec.INT.optionalFieldOf("min_buildings", 0).forGetter(CityTierDefinition::minBuildings),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("required_buildings", Map.of()).forGetter(CityTierDefinition::requiredBuildings),
            Codec.INT.optionalFieldOf("army_limit", 4).forGetter(CityTierDefinition::armyLimit),
            Codec.INT.optionalFieldOf("min_prestige", 0).forGetter(CityTierDefinition::minPrestige),
            Codec.STRING.optionalFieldOf("office", "").forGetter(CityTierDefinition::office),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("office_bonuses", Map.of()).forGetter(CityTierDefinition::officeBonuses)
    ).apply(i, CityTierDefinition::new));

    private List<CityTierDefinition> tiers = List.of();

    private CityTierRegistry() {
        super(new Gson(), "rebuildrome/city_tiers");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<CityTierDefinition> loaded = new ArrayList<>();
        files.forEach((id, json) -> CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid city tier {}: {}", id, err))
                .ifPresent(loaded::add));
        loaded.sort(Comparator.comparingInt(CityTierDefinition::order));
        tiers = List.copyOf(loaded);
        RebuildRome.LOGGER.info("Loaded {} city tiers: {}", tiers.size(), tiers.stream().map(CityTierDefinition::id).toList());
    }

    public List<CityTierDefinition> all() {
        return tiers;
    }

    public Optional<CityTierDefinition> byOrder(int order) {
        return tiers.stream().filter(t -> t.order() == order).findFirst();
    }
}
