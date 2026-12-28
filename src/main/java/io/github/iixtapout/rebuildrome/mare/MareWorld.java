package io.github.iixtapout.rebuildrome.mare;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.MapCodec;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The world type "Mare Nostrum": the Mediterranean, drawn by hand (tools/world/mare_nostrum.py, docs/projekte/mare-nostrum.md). Its files are read
 * once, when somebody opens or creates such a world.
 */
public final class MareWorld {
    private MareWorld() {}

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, RebuildRome.MOD_ID);

    private static final DeferredRegister<MapCodec<? extends net.minecraft.world.level.biome.BiomeSource>> BIOMES = DeferredRegister.create(Registries.BIOME_SOURCE, RebuildRome.MOD_ID);

    static {
        GENERATORS.register("mare_nostrum", () -> MareGenerator.CODEC);
        BIOMES.register("mare_nostrum", () -> MareBiomes.CODEC);
    }

    public static void register(IEventBus modBus) {
        GENERATORS.register(modBus);
        BIOMES.register(modBus);
    }

    /** A town of the map; rank 3 = capital, 2 = town, 1 = village. */
    public record Place(String id, String name, String culture, int x, int z, int rank) {}

    /** Where the wonder of a town stands: middle, quarter turns, half the side of its land. */
    public record Wonder(String town, int x, int z, int turns, int reach) {
        /** Does the column lie on its land? */
        public boolean on(int px, int pz, int more) { return Math.abs(px - x) <= reach + more && Math.abs(pz - z) <= reach + more; }
    }

    private static List<Wonder> wonders = List.of();

    public static List<Wonder> wonders() { map(); return wonders; }

    private static volatile MareMap map;
    private static MareClimate climate;
    private static List<Place> places = List.of();

    /** Is this level the drawn world? */
    public static boolean is(ServerLevel level) { return level.getChunkSource().getGenerator() instanceof MareGenerator; }

    public static MareMap map() {
        MareMap m = map;
        if (m != null) return m;
        synchronized (MareWorld.class) {
            if (map == null) load();
            return map;
        }
    }

    /** The craters that smoke: x, height of the rim, z, radius in turn. */
    public static int[] craters() {
        return java.util.Arrays.stream(map().volcanoes()).flatMapToInt(v -> java.util.stream.IntStream.of(v.x(), (int) Math.round(MareMap.rim(v)), v.z(), v.crater())).toArray();
    }

    static MareClimate climate() { map(); return climate; }

    public static List<Place> places() { map(); return places; }

    private static List<io.github.iixtapout.rebuildrome.settlement.gen.RealmMap.Region> realms;

    /** Whose land is whose, for the great map. */
    public static synchronized List<io.github.iixtapout.rebuildrome.settlement.gen.RealmMap.Region> realms() {
        if (realms == null) realms = io.github.iixtapout.rebuildrome.settlement.gen.RealmMap.drawn(places().stream().sorted(java.util.Comparator.comparingInt(p -> -p.rank()))
                .map(p -> new io.github.iixtapout.rebuildrome.settlement.gen.Realms.Seat(p.culture(), p.x(), p.z())).toList(), map()::coast);
        return realms;
    }

    private static InputStream open(String file) { return MareWorld.class.getResourceAsStream("/data/rebuildrome/rebuildrome/mare/" + file); }

    private static void load() {
        long t = System.nanoTime();
        try (var in = new InputStreamReader(open("places.json"), StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            List<Place> l = new ArrayList<>();
            for (var e : o.getAsJsonArray("towns")) {
                var q = e.getAsJsonObject();
                l.add(new Place(q.get("id").getAsString(), q.get("name").getAsString(), q.get("culture").getAsString(), q.get("x").getAsInt(), q.get("z").getAsInt(), q.get("rank").getAsInt()));
            }
            places = List.copyOf(l);
            List<Wonder> great = new ArrayList<>();
            for (var e : o.getAsJsonArray("wonders")) {
                var q = e.getAsJsonObject();
                great.add(new Wonder(q.get("town").getAsString(), q.get("x").getAsInt(), q.get("z").getAsInt(), q.get("turns").getAsInt(), q.get("reach").getAsInt()));
            }
            wonders = List.copyOf(great);
            MareMap m = MareMap.of(MareWorld::open, o);
            climate = new MareClimate(m);
            map = m;
        } catch (IOException e) {
            throw new IllegalStateException("The map of the Mediterranean cannot be read", e);
        }
        RebuildRome.LOGGER.info("[Mare] map read in {} ms, {} places", (System.nanoTime() - t) / 1_000_000, places.size());
    }
}
