package io.github.iixtapout.rebuildrome.town;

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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a kind of building does for its town, by level ({@code data/<ns>/rebuildrome/town/*.json}, by the path of its blueprint without level).
 * Lists give the value of every level; a short list goes on with its last value.
 *
 * @param role   what other systems know it as: {@code townhall}, {@code barracks} …; empty = nothing special
 * @param homes  people who can live there
 * @param mood   how much happier the town is
 * @param crews  more teams of builders; {@code yard} = its level makes them faster
 * @param tax    percent more taxes
 * @param goods  what it brings into the storehouse every day, by item
 * @param free   no lot is planned for it, the player puts it where he likes, from this rank of the town on; −1 = only on lots
 * @param raw    set as it is, without levelling the ground: arches, bridges, quays
 * @param saves  percent of a building material its craftsmen save, by {@link Stuff}
 */
public record TownBuilding(String role, String icon, List<Integer> homes, List<Integer> mood, List<Integer> crews, boolean yard, List<Integer> tax,
                           Map<String, List<Integer>> goods, Map<String, List<Integer>> saves, int free, boolean raw) {
    private static final Codec<List<Integer>> LEVELS = Codec.INT.listOf();
    private static final Codec<TownBuilding> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("role", "").forGetter(TownBuilding::role),
            Codec.STRING.optionalFieldOf("icon", "minecraft:bricks").forGetter(TownBuilding::icon),
            LEVELS.optionalFieldOf("homes", List.of()).forGetter(TownBuilding::homes),
            LEVELS.optionalFieldOf("mood", List.of()).forGetter(TownBuilding::mood),
            LEVELS.optionalFieldOf("crews", List.of()).forGetter(TownBuilding::crews),
            Codec.BOOL.optionalFieldOf("yard", false).forGetter(TownBuilding::yard),
            LEVELS.optionalFieldOf("tax", List.of()).forGetter(TownBuilding::tax),
            Codec.unboundedMap(Codec.STRING, LEVELS).optionalFieldOf("goods", Map.of()).forGetter(TownBuilding::goods),
            Codec.unboundedMap(Codec.STRING, LEVELS).optionalFieldOf("saves", Map.of()).forGetter(TownBuilding::saves),
            Codec.INT.optionalFieldOf("free", -1).forGetter(TownBuilding::free),
            Codec.BOOL.optionalFieldOf("raw", false).forGetter(TownBuilding::raw)
    ).apply(i, TownBuilding::new));

    public static final TownBuilding PLAIN = new TownBuilding("", "minecraft:bricks", List.of(), List.of(), List.of(), false, List.of(), Map.of(), Map.of(), -1, false);

    /** Value of a level (1 = first), 0 before the first. */
    public static int at(List<Integer> values, int level) { return level <= 0 || values.isEmpty() ? 0 : values.get(Math.min(level, values.size()) - 1); }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private Map<String, TownBuilding> all = Map.of();

        private Registry() { super(new Gson(), "rebuildrome/town"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, TownBuilding> m = new HashMap<>();
            files.forEach((id, json) -> Codec.unboundedMap(Codec.STRING, CODEC).parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid town buildings {}: {}", id, err)).ifPresent(m::putAll));
            all = Map.copyOf(m);
            RebuildRome.LOGGER.info("Loaded {} kinds of town buildings", all.size());
        }

        /** @param path of the blueprint without its level, e.g. {@code officina/casa} */
        public TownBuilding of(String path) { return all.getOrDefault(path, PLAIN); }

        public Map<String, TownBuilding> all() { return all; }

        /** The building with this role, as a path; null if there is none. */
        public String path(String role) { return all.entrySet().stream().filter(e -> e.getValue().role.equals(role)).map(Map.Entry::getKey).sorted().findFirst().orElse(null); }
    }
}
