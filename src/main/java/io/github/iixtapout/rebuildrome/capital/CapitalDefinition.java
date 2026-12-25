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
 * @param name    of the city, {@code rulers} = names of which one is drawn, {@code title} = translation key of his dignity
 * @param radius  how far the city may reach from its crossing
 * @param biomes  tags of the land it is looked for in; {@code from}/{@code to} = distance from the world spawn
 * @param river   it wants water near
 * @param palace  id of the building in the city plan where the ruler sits
 * @param throne  his seat in the palace: column and height from its anchor before rotation, and which way he looks
 * @param wonder  pieces of the wonder, laid out around one middle
 * @param mapColor colour of the realm on the map, {@code "map_color": "#RRGGBB"}
 * @param people   whose city plan it is built by, if not that of its culture (Rome: the player's own towns have the Roman one)
 * @param home     Rome: looked for first and near the start, laid out round a middle given beforehand; the game begins before its gates
 */
public record CapitalDefinition(String culture, String name, String title, List<String> rulers, int radius, List<String> biomes, int from, int to, boolean river,
                                String palace, int[] throne, Wonder wonder, int mapColor, String people, boolean home) {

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

    static Codec<CapitalDefinition> codec(String culture) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(CapitalDefinition::name),
                Codec.STRING.fieldOf("title").forGetter(CapitalDefinition::title),
                Codec.STRING.listOf().fieldOf("rulers").forGetter(CapitalDefinition::rulers),
                Codec.intRange(70, 200).optionalFieldOf("radius", 100).forGetter(CapitalDefinition::radius),
                Codec.STRING.listOf().fieldOf("biomes").forGetter(CapitalDefinition::biomes),
                Codec.INT.optionalFieldOf("from", 1200).forGetter(CapitalDefinition::from),
                Codec.INT.optionalFieldOf("to", 5000).forGetter(CapitalDefinition::to),
                Codec.BOOL.optionalFieldOf("river", false).forGetter(CapitalDefinition::river),
                Codec.STRING.fieldOf("palace").forGetter(CapitalDefinition::palace),
                TRIPLE.fieldOf("throne").forGetter(CapitalDefinition::throne),
                Wonder.CODEC.optionalFieldOf("wonder", Wonder.NONE).forGetter(CapitalDefinition::wonder),
                COLOR.optionalFieldOf("map_color", 0xB0B0B0).forGetter(CapitalDefinition::mapColor),
                Codec.STRING.optionalFieldOf("people", culture).forGetter(CapitalDefinition::people),
                Codec.BOOL.optionalFieldOf("home", false).forGetter(CapitalDefinition::home)
        ).apply(i, (name, title, rulers, radius, biomes, from, to, river, palace, throne, wonder, color, people, home) ->
                new CapitalDefinition(culture, name, title, rulers, radius, biomes, from, to, river, palace, throne, wonder, color, people, home)));
    }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private List<CapitalDefinition> all = List.of();

        private Registry() { super(new Gson(), "rebuildrome/capital"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<CapitalDefinition> loaded = new ArrayList<>();
            files.forEach((id, json) -> codec(id.getPath().substring(id.getPath().lastIndexOf('/') + 1)).parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid capital {}: {}", id, err)).ifPresent(loaded::add));
            loaded.sort(Comparator.comparing((CapitalDefinition c) -> !c.home).thenComparing(CapitalDefinition::culture));       // Rome first, the others keep away from it
            all = List.copyOf(loaded);
            RebuildRome.LOGGER.info("Loaded {} capitals", all.size());
        }

        /** Without Rome, if it is switched off. */
        public List<CapitalDefinition> all() {
            return io.github.iixtapout.rebuildrome.core.RRConfig.ROME.get() ? all : all.stream().filter(c -> !c.home).toList();
        }

        public CapitalDefinition of(String culture) {
            for (CapitalDefinition c : all) if (c.culture.equals(culture)) return c;
            return null;
        }
    }
}
