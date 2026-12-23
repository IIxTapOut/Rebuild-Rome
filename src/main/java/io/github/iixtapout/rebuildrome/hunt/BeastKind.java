package io.github.iixtapout.rebuildrome.hunt;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * A kind of big game, from {@code data/<ns>/rebuildrome/beasts/*.json}. The first entity that exists is used, so a kind
 * can fall back to a vanilla animal, or is left out if there is none.
 *
 * @param trophy what the hunter takes home: always from a named beast, now and then from an ordinary animal
 * @param nbt    entity data as in {@code /summon}
 * @param names  how many names there are ({@code rebuildrome.beast.<id>.1} …)
 */
public record BeastKind(String id, List<String> entities, List<String> biomes, double health, double strength, double scale, String trophy, int reward, int names, String nbt) {

    private record Data(List<String> entities, List<String> biomes, double health, double strength, double scale, String trophy, int reward, int names, String nbt) {
        static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("entities").forGetter(Data::entities),
                Codec.STRING.listOf().optionalFieldOf("biomes", List.of()).forGetter(Data::biomes),
                Codec.DOUBLE.fieldOf("health").forGetter(Data::health),
                Codec.DOUBLE.optionalFieldOf("strength", 1.4).forGetter(Data::strength),
                Codec.DOUBLE.optionalFieldOf("scale", 1.5).forGetter(Data::scale),
                Codec.STRING.optionalFieldOf("trophy", "").forGetter(Data::trophy),
                Codec.INT.optionalFieldOf("reward", 40).forGetter(Data::reward),
                Codec.INT.optionalFieldOf("names", 4).forGetter(Data::names),
                Codec.STRING.optionalFieldOf("nbt", "").forGetter(Data::nbt)
        ).apply(i, Data::new));
    }

    /** Gives an animal entity data in the notation of {@code /summon}, for example a lion his mane. */
    public static void dress(net.minecraft.world.entity.Mob m, String nbt) {
        if (nbt.isEmpty()) return;
        try {
            var t = m.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            t.merge(net.minecraft.nbt.TagParser.parseTag(nbt));
            m.load(t);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { RebuildRome.LOGGER.error("Bad entity data {}: {}", nbt, e.getMessage()); }
    }

    public Optional<EntityType<?>> entity() {
        for (String e : entities) {
            var t = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(e));
            if (t.isPresent()) return t.map(x -> x);
        }
        return Optional.empty();
    }

    public boolean at(Holder<Biome> biome) {
        if (biomes.isEmpty()) return true;
        for (String b : biomes)
            if (b.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, ResourceLocation.parse(b.substring(1)))) : biome.is(ResourceLocation.parse(b))) return true;
        return false;
    }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private Map<String, BeastKind> all = Map.of();

        private Registry() { super(new Gson(), "rebuildrome/beasts"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, BeastKind> m = new TreeMap<>();
            files.forEach((id, json) -> Data.CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid beast {}: {}", id, err))
                    .ifPresent(d -> m.put(id.getPath(), new BeastKind(id.getPath(), d.entities, d.biomes, d.health, d.strength, d.scale, d.trophy, d.reward, d.names, d.nbt))));
            all = java.util.Collections.unmodifiableMap(m);
        }

        public Map<String, BeastKind> all() { return all; }
    }
}
