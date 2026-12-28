package io.github.iixtapout.rebuildrome.city;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.plan.CityCore;
import io.github.iixtapout.rebuildrome.city.plan.CityWish;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The buildings a planned city may consist of, for each people ({@code data/<ns>/rebuildrome/city_plan/*.json}, all files together). A new
 * building only needs a line there: size, anchor and entrance are measured from its blueprints.
 */
public final class CityCatalog extends SimpleJsonResourceReloadListener {
    public static final CityCatalog INSTANCE = new CityCatalog();

    /** @param name of the pack; {@code path} of its folder below {@code blueprints/} */
    public record Pack(String name, String path) {
        static final Codec<Pack> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("name").forGetter(Pack::name),
                Codec.STRING.fieldOf("path").forGetter(Pack::path)).apply(i, Pack::new));
    }

    /**
     * @param tiers    one number per copy: the city tier it is built with
     * @param near     wished distance from the forum (or length of the path from the gate) in blocks
     * @param leveled  blueprints end with a level digit
     * @param order    which comes first within a tier (small numbers first); {@code name} = translation key if the hut has none
     * @param laid     the city lays it out by itself with the streets (fountains, gardens): no order, no costs
     * @param room     smallest radius of a city that has room for it
     * @param spread   how much farther out every further copy is wanted
     * @param start    so many copies stand as soon as the streets are laid, for nothing
     * @param entrance "south" if it is known to be there; otherwise it is found by walking out of the building
     */
    public record Entry(String pack, String path, String site, List<Integer> tiers, int near, boolean leveled, Optional<String> entrance, int order, Optional<String> name,
                        boolean laid, int room, int spread, int start) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("pack").forGetter(Entry::pack),
                Codec.STRING.fieldOf("path").forGetter(Entry::path),
                Codec.STRING.optionalFieldOf("site", "town").forGetter(Entry::site),
                Codec.INT.listOf().optionalFieldOf("tiers", List.of(0)).forGetter(Entry::tiers),
                Codec.INT.optionalFieldOf("near", 40).forGetter(Entry::near),
                Codec.BOOL.optionalFieldOf("leveled", true).forGetter(Entry::leveled),
                Codec.STRING.optionalFieldOf("entrance").forGetter(Entry::entrance),
                Codec.INT.optionalFieldOf("order", 50).forGetter(Entry::order),
                Codec.STRING.optionalFieldOf("name").forGetter(Entry::name),
                Codec.BOOL.optionalFieldOf("laid", false).forGetter(Entry::laid),
                Codec.INT.optionalFieldOf("room", 0).forGetter(Entry::room),
                Codec.INT.optionalFieldOf("spread", -1).forGetter(Entry::spread),
                Codec.INT.optionalFieldOf("start", 0).forGetter(Entry::start)
        ).apply(i, Entry::new));

        public String id() { return pack + ":" + path; }

        /** Path of the first level inside the pack, as build orders name it. */
        public String firstLevel() { return path + (leveled ? "1" : "") + ".blueprint"; }

        CityWish.Site where() {
            return switch (site) {
                case "forum" -> CityWish.Site.FORUM;
                case "at_forum" -> CityWish.Site.AT_FORUM;
                case "outside" -> CityWish.Site.OUTSIDE;
                case "slope" -> CityWish.Site.SLOPE;
                case "shore" -> CityWish.Site.SHORE;
                case "filler" -> CityWish.Site.FILLER;
                default -> CityWish.Site.TOWN;
            };
        }
    }

    /**
     * {@code people}: whose city it is; the player builds the Roman one, the others are the capitals of foreign kings and the towns of the drawn world, each
     * with a plan of its own. {@code style}: whose streets, walls and gardens it has ({@link CityStyle}), {@code rich}: no wild corner inside the walls.
     */
    private record File(String people, Map<String, Pack> packs, List<Entry> buildings, Optional<CityCore> core, Optional<String> style, boolean rich) {
        static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("people", ROMAN).forGetter(File::people),
                Codec.unboundedMap(Codec.STRING, Pack.CODEC).optionalFieldOf("packs", Map.of()).forGetter(File::packs),
                Entry.CODEC.listOf().fieldOf("buildings").forGetter(File::buildings),
                CORE.optionalFieldOf("core").forGetter(File::core), Codec.STRING.optionalFieldOf("style").forGetter(File::style),
                Codec.BOOL.optionalFieldOf("rich", false).forGetter(File::rich)).apply(i, File::new));
    }

    private static final List<String> SIDES = List.of("north", "east", "south", "west");
    private static final Codec<Integer> SIDE = Codec.STRING.comapFlatMap(t -> SIDES.contains(t) ? com.mojang.serialization.DataResult.success(SIDES.indexOf(t))
            : com.mojang.serialization.DataResult.error(() -> "not a side: " + t), SIDES::get);
    /** Middle of a city that is laid down beforehand, see {@link CityCore}. */
    private static final Codec<CityCore> CORE = coreCodec();

    private static Codec<CityCore> coreCodec() {
        Codec<CityCore.Site> site = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(CityCore.Site::id), SIDE.fieldOf("side").forGetter(CityCore.Site::side),
                Codec.INT.optionalFieldOf("at", -1).forGetter(CityCore.Site::at)).apply(i, CityCore.Site::new));
        Codec<CityCore.Block> block = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("length").forGetter(CityCore.Block::length),
                site.listOf().fieldOf("lots").forGetter(CityCore.Block::lots), Codec.INT.optionalFieldOf("street", 3).forGetter(CityCore.Block::street)).apply(i, CityCore.Block::new));
        Codec<CityCore.Strip> strip = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("depth").forGetter(CityCore.Strip::depth),
                block.listOf().fieldOf("blocks").forGetter(CityCore.Strip::blocks)).apply(i, CityCore.Strip::new));
        Codec<CityCore.Arch> arch = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(CityCore.Arch::id), SIDE.fieldOf("leg").forGetter(CityCore.Arch::leg),
                Codec.INT.fieldOf("at").forGetter(CityCore.Arch::at)).apply(i, CityCore.Arch::new));
        return RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("radius").forGetter(CityCore::radius), strip.listOf().listOf(4, 4).fieldOf("quarters").forGetter(CityCore::quarters),
                arch.listOf().optionalFieldOf("arches", List.of()).forGetter(CityCore::arches),
                Codec.INT.optionalFieldOf("along", 0).forGetter(CityCore::along), Codec.INT.optionalFieldOf("across", 0).forGetter(CityCore::across)).apply(i, CityCore::new));
    }

    private Map<String, CityCore> cores = Map.of();
    private Map<String, CityStyle> styles = Map.of();

    /** Style a plan has chosen for its city, or null. */
    CityStyle style(String people) { return styles.get(people); }

    /** The middle laid down beforehand for the city of this people, or null. */
    public CityCore core(String people) { return cores.get(people); }

    /** Whose cities have a drawn middle. */
    public Set<String> drawn() { return cores.keySet(); }

    /** Folder and name of an arch or another piece of the pack, as {@code pack:path}. */
    public String path(String id) {
        int k = id.indexOf(':');
        Pack p = packs.get(id.substring(0, k));
        return p == null ? null : p.path() + id.substring(k).replace(':', '/');
    }

    /** A building of the catalogue with its measures. */
    public record Building(Entry entry, Pack pack, BuildingShape shape, String people) {
        /** Position of the anchor for a lot: column relative to the lot's corner after {@code turns} quarter turns. */
        public int[] anchor(int turns) {
            int x = shape.anchorX(), z = shape.anchorZ(), sx = shape.sizeX(), sz = shape.sizeZ();
            for (int k = 0; k < (turns & 3); k++) {
                int nx = sz - 1 - z;
                z = x;
                x = nx;
                int t = sx;
                sx = sz;
                sz = t;
            }
            return new int[]{x, z};
        }
    }

    public static final String ROMAN = "roman";
    private Map<String, Pack> packs = Map.of();
    private List<Entry> entries = List.of();
    /** Whose building an entry is, by position in {@link #entries}. */
    private List<String> peoples = List.of();
    private volatile CompletableFuture<Map<String, Building>> measured;

    private CityCatalog() { super(new Gson(), "rebuildrome/city_plan"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, Pack> p = new LinkedHashMap<>();
        List<Entry> e = new ArrayList<>();
        List<String> whose = new ArrayList<>();
        Map<String, CityCore> middle = new LinkedHashMap<>();
        Map<String, CityStyle> look = new LinkedHashMap<>();
        files.forEach((id, json) -> File.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid city plan {}: {}", id, err))
                .ifPresent(f -> {
                    p.putAll(f.packs());
                    f.core().ifPresent(c -> middle.put(f.people(), c));
                    if (f.style().isPresent() || f.rich()) {
                        CityStyle s = CityStyle.named(f.style().orElse(f.people()));
                        look.put(f.people(), f.rich() ? s.tended() : s);
                    }
                    e.addAll(f.buildings());
                    for (int i = 0; i < f.buildings().size(); i++) whose.add(f.people());
                }));
        packs = Map.copyOf(p);
        cores = Map.copyOf(middle);
        styles = Map.copyOf(look);
        entries = List.copyOf(e);
        peoples = List.copyOf(whose);
        measured = null;
        RebuildRome.LOGGER.info("Loaded city plan: {} kinds of buildings", e.size());
    }

    /** The same garden may be wanted inside the walls and outside of them: then the second wish stands under a key of its own, its building is found under the first. */
    private static void enter(Map<String, Building> out, Building b) { out.put(out.containsKey(b.entry().id()) ? b.entry().id() + "#" + b.entry().where() : b.entry().id(), b); }

    /** Measures all buildings once, in the background; reading a few hundred blueprints takes some seconds. */
    public CompletableFuture<Map<String, Building>> buildings() {
        CompletableFuture<Map<String, Building>> m = measured;
        if (m != null) return m;
        List<Entry> list = entries;
        List<String> whose = peoples;
        Map<String, Pack> folders = packs;
        return measured = CompletableFuture.supplyAsync(() -> {
            long t = System.nanoTime();
            Map<String, Building> out = new LinkedHashMap<>();
            Map<String, BuildingShape> known = new java.util.HashMap<>();                // the towns share their houses
            for (int i = 0; i < list.size(); i++) {
                Entry e = list.get(i);
                Pack pack = folders.get(e.pack());
                if (pack == null) { RebuildRome.LOGGER.error("City plan: unknown pack {}", e.pack()); continue; }
                List<Blueprint> levels = new ArrayList<>();
                String base = pack.path() + "/" + e.path(), same = base + e.leveled() + e.entrance();
                if (known.containsKey(same)) { enter(out, new Building(e, pack, known.get(same), whose.get(i))); continue; }
                if (!e.leveled()) BlueprintLocator.load(base + ".blueprint").ifPresent(levels::add);
                else for (int l = 1; l <= 5; l++) {
                    if (l > 1 && !BlueprintLocator.exists(base + l + ".blueprint")) break;
                    BlueprintLocator.load(base + l + ".blueprint").ifPresent(levels::add);
                }
                if (levels.isEmpty()) { RebuildRome.LOGGER.warn("City plan: no blueprint for {}", e.id()); continue; }
                known.put(same, BuildingShape.measure(levels, e.entrance().filter("south"::equals).isPresent()));
                enter(out, new Building(e, pack, known.get(same), whose.get(i)));
            }
            RebuildRome.LOGGER.info("Measured {} kinds of buildings in {} ms", out.size(), (System.nanoTime() - t) / 1_000_000);
            for (Building b : out.values()) if (b.people().equals(ROMAN) && !b.entry().laid()) {              // counted now, so that the first look at the plan does not stall
                String base = b.pack().path() + "/" + b.entry().path();
                if (!b.entry().leveled()) io.github.iixtapout.rebuildrome.town.BuildCost.of(base, null);
                else for (int l = 1; l <= 5 && BlueprintLocator.exists(base + l + ".blueprint"); l++) io.github.iixtapout.rebuildrome.town.BuildCost.of(base + l, l == 1 ? null : base + (l - 1));
            }
            return out;
        });
    }

    static CityWish wish(Building b, int tier) {
        BuildingShape s = b.shape();
        return new CityWish(b.entry().id(), b.entry().where(), s.sizeX(), s.sizeZ(), s.side(), s.door(), tier, b.entry().near());
    }

    /** What a city of this radius should get up to {@code tier}, less what stands already ({@code have}: path → number). A small one has each large garden once. */
    public static List<CityWish> wishes(Map<String, Building> buildings, int tier, Map<String, Integer> have, int radius) { return wishes(buildings, tier, have, radius, ROMAN); }

    public static List<CityWish> wishes(Map<String, Building> buildings, int tier, Map<String, Integer> have, int radius, String people) {
        List<CityWish> out = new ArrayList<>();
        Map<String, Integer> left = new java.util.HashMap<>(have);
        boolean small = radius < 110 && INSTANCE.core(people) == null;                 // a small town has one square of a kind; a drawn one has what has been drawn
        for (Building b : buildings.values()) {
            BuildingShape s = b.shape();
            int n = 0;
            if (b.entry().room() > radius || !b.people().equals(people)) continue;
            for (int t : small && b.entry().laid() && b.entry().where() == CityWish.Site.TOWN ? b.entry().tiers().subList(0, 1) : b.entry().tiers()) {
                String key = b.entry().path();
                if (left.getOrDefault(key, 0) > 0) { left.merge(key, -1, Integer::sum); continue; }
                if (t > tier) continue;
                out.add(new CityWish(b.entry().id(), b.entry().where(), s.sizeX(), s.sizeZ(), s.side(), s.door(), t, b.entry().near() + (b.entry().spread() >= 0 ? b.entry().spread() : b.entry().laid() ? 45 : 6) * n++));
            }
        }
        out.sort(java.util.Comparator.comparingInt(CityWish::tier));
        return out;
    }
}
