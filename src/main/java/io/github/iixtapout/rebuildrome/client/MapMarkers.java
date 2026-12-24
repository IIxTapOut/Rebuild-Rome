package io.github.iixtapout.rebuildrome.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Client copy of the settlement list for map mods; map integrations subscribe and redraw their waypoints. */
public final class MapMarkers {
    /** One settlement as the client knows it. */
    public record Marker(String id, String name, String culture, int tier, int x, int y, int z, String dim, String status) {
        /** Map colour by the player's relation. */
        public int color() {
            return switch (status) {
                case "WAR" -> 0xD03030;
                case "HOSTILE" -> 0xE08A30;
                case "TRADE" -> 0x40B040;
                case "ALLIANCE" -> 0x4070E0;
                case "PROVINCE" -> 0xE8C040;
                case "BANDITS" -> 0x8B1010;
                case "HUNT" -> 0xC86A2A;
                case "TOMB" -> 0xB070E0;
                case "ARMY" -> 0xFF5020;
                default -> 0xB0B0B0;
            };
        }
    }

    /** The rough region of a people: middle and outline. */
    public record Realm(String culture, int color, int x, int z, List<Integer> xs, List<Integer> zs, String dim) {}

    private static List<Marker> markers = List.of();
    private static List<Realm> realms = List.of();
    private static final List<Consumer<List<Marker>>> LISTENERS = new ArrayList<>();
    private static boolean jmChecked;

    private MapMarkers() {}

    public static List<Marker> all() {
        return markers;
    }

    public static List<Realm> realms() {
        return realms;
    }

    public static void listen(Consumer<List<Marker>> l) {
        LISTENERS.add(l);
        l.accept(markers);
    }

    public static void update(CompoundTag data) {
        List<Marker> out = new ArrayList<>();
        for (Tag e : data.getList("settlements", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            out.add(new Marker(t.getUUID("id").toString(), t.getString("name"), t.getString("culture"), t.getInt("tier"),
                    t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getString("dim"), t.getString("status")));
        }
        markers = List.copyOf(out);
        List<Realm> lands = new ArrayList<>();
        for (Tag e : data.getList("realms", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            lands.add(new Realm(t.getString("culture"), t.getInt("color"), t.getInt("x"), t.getInt("z"), Arrays.stream(t.getIntArray("xs")).boxed().toList(),
                    Arrays.stream(t.getIntArray("zs")).boxed().toList(), t.getString("dim")));
        }
        realms = List.copyOf(lands);
        if (!jmChecked) {
            jmChecked = true;
            if (ModList.get().isLoaded("journeymap")) io.github.iixtapout.rebuildrome.integration.journeymap.JourneyMapWaypoints.hook();
        }
        for (var l : LISTENERS) l.accept(markers);
    }
}
