package io.github.iixtapout.rebuildrome.capital;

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

/**
 * Capital of a people ({@code data/<ns>/rebuildrome/capital/*.json}): one great city in the world, seat of its ruler, with a
 * wonder of the world near it. Its buildings stand in {@code city_plan/<people>.json}, like those of the Roman city.
 *
 * @param id      name of its file: that of its culture for a capital
 * @param town    not the seat of a king but a lesser city of his people: no ruler, no more than half as large; only in the drawn world, where it has its place
 * @param name    of the city, {@code rulers} = names of which one is drawn, {@code title} = translation key of his dignity
 * @param radius  how far the city may reach from its crossing
 * @param biomes  tags of the land it is looked for in; {@code from}/{@code to} = distance from the world spawn
 * @param river   it wants water near
 * @param palace  id of the building in the city plan where the ruler sits
 * @param throne  his seat in the palace: column and height from its anchor before rotation, and which way he looks
 * @param wonder  pieces of the wonder, laid out around one middle
 * @param mapColor colour of the realm on the map, {@code "map_color": "#RRGGBB"}
 * @param people   whose city plan it is built by, if not that of its culture (Rome: the player's own towns have the Roman one)
 * @param walls    has the city any
 * @param drawn    what is different in the drawn world: its plan there, and its name and wonder if they are others
 * @param home     Rome: looked for first and near the start, laid out round a middle given beforehand; the game begins before its gates
 */
public record CapitalDefinition(String id, String culture, boolean town, String name, String title, List<String> rulers, int radius, List<String> biomes, int from, int to, boolean river,
                                String palace, int[] throne, Wonder wonder, int mapColor, String people, boolean home, boolean walls, Drawn drawn) {

    /**
     * @param name   translation key; {@code reach} = half the side of the open land it needs
     * @param height blocks above the ground its highest point reaches (for the map and the first look)
     * @param ground block the land around it is covered with (desert sand), empty = as it is
     * @param mouth  a harbour: blocks from its middle to the seaward edge of its basin (south before it is turned), 0 = none.
     *               It only comes to be on a coast, on the level of the sea, with a channel out to open water.
     */
    public record Wonder(String name, int reach, int height, String ground, int mouth, List<Piece> pieces) {
        public boolean shore() { return mouth > 0; }

        /** A city that is wonder enough itself. */
        static final Wonder NONE = new Wonder("", 0, 0, "", 0, List.of());

        static final Codec<Wonder> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Wonder::name),
                Codec.INT.fieldOf("reach").forGetter(Wonder::reach),
                Codec.INT.fieldOf("height").forGetter(Wonder::height),
                Codec.STRING.optionalFieldOf("ground", "").forGetter(Wonder::ground),
                Codec.INT.optionalFieldOf("mouth", 0).forGetter(Wonder::mouth),
                Piece.CODEC.listOf().fieldOf("pieces").forGetter(Wonder::pieces)).apply(i, Wonder::new));
    }

    /** The city in the drawn world: name of its plan (empty = the same as everywhere), its name and its wonder if it has others there. */
    public record Drawn(String plan, String name, Wonder wonder) {
        static final Drawn SAME = new Drawn("", "", Wonder.NONE);
        static final Codec<Drawn> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("plan").forGetter(Drawn::plan),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Drawn::name),
                Wonder.CODEC.optionalFieldOf("wonder", Wonder.NONE).forGetter(Drawn::wonder)).apply(i, Drawn::new));
    }

    /** One blueprint: middle of its footprint relative to that of the wonder. {@code level} = keeps to the height of the first piece. */
    public record Piece(String path, int dx, int dz, int turns, boolean level) {
        static final Codec<Piece> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("path").forGetter(Piece::path),
                Codec.INT.optionalFieldOf("dx", 0).forGetter(Piece::dx),
                Codec.INT.optionalFieldOf("dz", 0).forGetter(Piece::dz),
                Codec.INT.optionalFieldOf("turns", 0).forGetter(Piece::turns),
                Codec.BOOL.optionalFieldOf("level", false).forGetter(Piece::level)).apply(i, Piece::new));
    }

    private static final Codec<int[]> TRIPLE = Codec.INT.listOf(4, 4).xmap(l -> l.stream().mapToInt(Integer::intValue).toArray(), a -> java.util.Arrays.stream(a).boxed().toList());

    private static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(t -> t.matches("#[0-9a-fA-F]{6}") ? com.mojang.serialization.DataResult.success(Integer.parseInt(t.substring(1), 16))
            : com.mojang.serialization.DataResult.error(() -> "not a colour: " + t), c -> String.format("#%06X", c));

    private record Kind(String culture, boolean town, boolean walls, Drawn drawn) {}

    private static com.mojang.serialization.MapCodec<Kind> kind(String id) {
        return RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.optionalFieldOf("culture", id).forGetter(Kind::culture), Codec.BOOL.optionalFieldOf("town", false).forGetter(Kind::town),
                Codec.BOOL.optionalFieldOf("walls", true).forGetter(Kind::walls), Drawn.CODEC.optionalFieldOf("drawn", Drawn.SAME).forGetter(Kind::drawn)).apply(i, Kind::new));
    }

    static Codec<CapitalDefinition> codec(String id) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(CapitalDefinition::name),
                Codec.STRING.optionalFieldOf("title", "").forGetter(CapitalDefinition::title),
                Codec.STRING.listOf().optionalFieldOf("rulers", List.of()).forGetter(CapitalDefinition::rulers),
                Codec.intRange(50, 200).optionalFieldOf("radius", 100).forGetter(CapitalDefinition::radius),
                Codec.STRING.listOf().optionalFieldOf("biomes", List.of()).forGetter(CapitalDefinition::biomes),
                Codec.INT.optionalFieldOf("from", 1200).forGetter(CapitalDefinition::from),
                Codec.INT.optionalFieldOf("to", 5000).forGetter(CapitalDefinition::to),
                Codec.BOOL.optionalFieldOf("river", false).forGetter(CapitalDefinition::river),
                Codec.STRING.optionalFieldOf("palace", "").forGetter(CapitalDefinition::palace),
                TRIPLE.optionalFieldOf("throne", new int[]{0, 0, 0, 0}).forGetter(CapitalDefinition::throne),
                Wonder.CODEC.optionalFieldOf("wonder", Wonder.NONE).forGetter(CapitalDefinition::wonder),
                COLOR.optionalFieldOf("map_color", 0xB0B0B0).forGetter(CapitalDefinition::mapColor),
                Codec.STRING.optionalFieldOf("people", id).forGetter(CapitalDefinition::people),
                Codec.BOOL.optionalFieldOf("home", false).forGetter(CapitalDefinition::home),
                kind(id).forGetter(d -> new Kind(d.culture, d.town, d.walls, d.drawn))
        ).apply(i, (name, title, rulers, radius, biomes, from, to, river, palace, throne, wonder, color, people, home, kind) ->
                new CapitalDefinition(id, kind.culture, kind.town, name, title, rulers, radius, biomes, from, to, river, palace, throne, wonder, color, people, home, kind.walls, kind.drawn)));
    }

    /** The same city as the drawn world has it: laid out by a plan of its own. */
    private CapitalDefinition inDrawnWorld() {
        if (drawn.plan.isEmpty()) return this;
        var core = io.github.iixtapout.rebuildrome.city.CityCatalog.INSTANCE.core(drawn.plan);
        return new CapitalDefinition(id, culture, town, drawn.name.isEmpty() ? name : drawn.name, title, rulers, core == null ? radius : core.radius(), biomes, from, to, river,
                palace.isEmpty() ? "" : drawn.plan + palace.substring(palace.indexOf(':')), throne, drawn.wonder.pieces().isEmpty() ? wonder : drawn.wonder, mapColor, core == null ? people : drawn.plan, home, walls, drawn);
    }

    /** Its wonder, if that stands within the walls as one of the buildings of the city; else null. */
    public io.github.iixtapout.rebuildrome.city.plan.Lot wonderIn(io.github.iixtapout.rebuildrome.city.plan.CityPlan plan) {
        if (wonder.pieces().size() != 1) return null;
        String path = wonder.pieces().getFirst().path();
        return plan.lots.stream().filter(l -> path.endsWith("/" + l.wish().id().substring(l.wish().id().indexOf(':') + 1))).findFirst().orElse(null);
    }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private List<CapitalDefinition> all = List.of(), towns = List.of(), drawn;
        private boolean mare;

        /** Whether the world that is played now is the drawn one; known as soon as it is loaded. */
        public void world(boolean mare) {
            this.mare = mare;
            drawn = null;
        }

        private List<CapitalDefinition> capitals() {
            if (!mare) return all;
            if (drawn == null) drawn = all.stream().map(CapitalDefinition::inDrawnWorld).toList();
            return drawn;
        }

        private Registry() { super(new Gson(), "rebuildrome/capital"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<CapitalDefinition> loaded = new ArrayList<>();
            files.forEach((id, json) -> codec(id.getPath().substring(id.getPath().lastIndexOf('/') + 1)).parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid capital {}: {}", id, err)).ifPresent(loaded::add));
            loaded.sort(Comparator.comparing((CapitalDefinition c) -> !c.home).thenComparing(CapitalDefinition::town).thenComparing(CapitalDefinition::id));       // Rome first, the others keep away from it
            drawn = null;
            all = loaded.stream().filter(c -> !c.town).toList();
            towns = loaded.stream().filter(CapitalDefinition::town).toList();
            RebuildRome.LOGGER.info("Loaded {} capitals and {} towns", all.size(), towns.size());
        }

        /** Without Rome, if it is switched off. */
        public List<CapitalDefinition> all() {
            return io.github.iixtapout.rebuildrome.core.RRConfig.ROME.get() ? capitals() : capitals().stream().filter(c -> !c.home).toList();
        }

        /** All great cities of a world: the capitals, in the drawn one the towns of their peoples as well. */
        public List<CapitalDefinition> all(net.minecraft.server.level.ServerLevel level) {
            if (towns.isEmpty() || !mare) return all();
            List<CapitalDefinition> out = new ArrayList<>(all());
            out.addAll(towns);
            return out;
        }

        public CapitalDefinition of(String id) {
            for (CapitalDefinition c : capitals()) if (c.id.equals(id)) return c;
            for (CapitalDefinition c : towns) if (c.id.equals(id)) return c;
            return null;
        }
    }
}
