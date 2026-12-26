package io.github.iixtapout.rebuildrome.arena;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A kind of gladiator, from {@code data/<ns>/rebuildrome/gladiators/*.json}: his gear like that of any unit, his
 * strength in single combat ({@code rating}, a Thraex = 1), whether he throws a net, whether his curved blade reaches round a shield ({@code hook}), and how he does against certain
 * others ({@code against}: measured chance to win, where it is not what the ratings say). Animals ({@code beast}) fight the
 * player and captives, nobody bets on them; kinds whose entity does not exist are left out. {@code alone}: one single man who only fights when he is
 * asked for by name.
 */
public record Gladiator(CultureDefinition.UnitRole unit, double rating, boolean net, Map<String, Double> against, boolean beast, String nbt, boolean hook, boolean alone) {
    static final Codec<Gladiator> CODEC = RecordCodecBuilder.create(i -> i.group(
            CultureDefinition.UnitRole.CODEC.fieldOf("unit").forGetter(Gladiator::unit),
            Codec.DOUBLE.fieldOf("rating").forGetter(Gladiator::rating),
            Codec.BOOL.optionalFieldOf("net", false).forGetter(Gladiator::net),
            Codec.unboundedMap(Codec.STRING, Codec.doubleRange(0.02, 0.98)).optionalFieldOf("against", Map.of()).forGetter(Gladiator::against),
            Codec.BOOL.optionalFieldOf("beast", false).forGetter(Gladiator::beast),
            Codec.STRING.optionalFieldOf("nbt", "").forGetter(Gladiator::nbt),
            Codec.BOOL.optionalFieldOf("hook", false).forGetter(Gladiator::hook),
            Codec.BOOL.optionalFieldOf("alone", false).forGetter(Gladiator::alone)
    ).apply(i, Gladiator::new));

    public String id() { return unit.id(); }

    /** Chance of {@code a} to beat {@code b}. */
    public static double chance(Gladiator a, Gladiator b) {
        if (a.against.containsKey(b.id())) return a.against.get(b.id());
        if (b.against.containsKey(a.id())) return 1 - b.against.get(a.id());
        return ArenaRules.chance(a.rating, b.rating);
    }

    /** One bout of the career: opponents, purse, glory and a gift for the first victory. */
    public record Bout(List<String> foes, int denarii, int glory, String gift) {
        static final Codec<Bout> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("foes").forGetter(Bout::foes),
                Codec.INT.fieldOf("denarii").forGetter(Bout::denarii),
                Codec.INT.fieldOf("glory").forGetter(Bout::glory),
                Codec.STRING.optionalFieldOf("gift", "").forGetter(Bout::gift)
        ).apply(i, Bout::new));
    }

    /** All kinds of gladiators, by id. */
    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private Map<String, Gladiator> all = Map.of(), named = Map.of();

        private Registry() { super(new Gson(), "rebuildrome/gladiators"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, Gladiator> m = new TreeMap<>();
            files.forEach((id, json) -> CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid gladiator {}: {}", id, err))
                    .filter(g -> BuiltInRegistries.ENTITY_TYPE.containsKey(g.unit().entity())).ifPresent(g -> m.put(g.id(), g)));
            named = Map.copyOf(m);
            m.values().removeIf(Gladiator::alone);
            all = Map.copyOf(m);
        }

        public Map<String, Gladiator> all() { return all; }

        public Gladiator get(String id) { return named.get(id); }
    }

    /** The career of the player in the arena, bout after bout ({@code rebuildrome/arena/career.json}). */
    public static final class Career extends SimpleJsonResourceReloadListener {
        public static final Career INSTANCE = new Career();
        private List<Bout> bouts = List.of();

        private Career() { super(new Gson(), "rebuildrome/arena"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            for (var e : files.entrySet())
                Bout.CODEC.listOf().fieldOf("bouts").codec().parse(JsonOps.INSTANCE, e.getValue())
                        .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid arena career {}: {}", e.getKey(), err)).ifPresent(b -> bouts = List.copyOf(b));
        }

        /** Without the bouts against animals that no mod brings. */
        public List<Bout> bouts() { return bouts.stream().filter(b -> b.foes().stream().allMatch(f -> Registry.INSTANCE.get(f) != null)).toList(); }
    }
}
