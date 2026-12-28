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
    public record Marker(String id, String name, String culture, int tier, int x, int y, int z, String dim, String status, boolean capital) {
        /** Symbol on the map (tools/map_icons.py). */
        public String symbol() {
            return switch (status) {
                case "OWN" -> "own";
                case "SPOT" -> "spot";
                case "TOMB", "HUNT", "ARMY", "BANDITS" -> status.toLowerCase(java.util.Locale.ROOT);
                default -> capital ? culture.equals("roman") ? "rome" : "capital" : tier >= 2 ? "town" : "village";
            };
        }

        /** Seen from afar in the world too: what one is looking for or running from. */
        public boolean important() { return status.equals("OWN") || status.equals("SPOT") || status.equals("HUNT") || status.equals("ARMY") || capital && culture.equals("roman"); }

        /** What stands on the map: a town with its people and how one gets on with it, a hunt, a grave by its name alone. */
        public String label() {
            String people = "rebuildrome.culture." + culture, how = "rebuildrome.map.status." + status.toLowerCase(java.util.Locale.ROOT);
            return switch (status) {
                case "TOMB", "BANDITS", "OWN", "SPOT" -> name;
                case "HUNT", "ARMY" -> net.minecraft.client.resources.language.I18n.get(how, name);
                default -> name + " (" + net.minecraft.client.resources.language.I18n.get(people) + ", " + net.minecraft.client.resources.language.I18n.get(how) + ")";
            };
        }

        /** Map colour by the player's relation. */
        public int color() {
            return switch (status) {
                case "OWN" -> 0xFFD860;
                case "SPOT" -> 0x7CE070;
                case "WAR" -> 0xD03030;
                case "HOSTILE" -> 0xE08A30;
                case "TRADE" -> 0x40B040;
                case "ALLIANCE" -> 0x4070E0;
                case "PROVINCE" -> 0xE8C040;
                case "BANDITS" -> 0x8B1010;
                case "HUNT" -> 0xC86A2A;
                case "TOMB" -> 0xB070E0;
                case "ARMY" -> 0xFF5020;
                default -> 0xE4DCC8;
            };
        }
    }

    /** The rough region of a people: middle and outline. */
    public record Realm(String culture, int color, int x, int z, List<Integer> xs, List<Integer> zs, String dim) {}

    /** The course of a road over land: x, z in turn. */
    public record Road(String id, String style, List<Integer> xz, String dim) {}

    private static List<Marker> markers = List.of();
    private static List<Road> roads = List.of();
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

    public static List<Road> roads() {
        return roads;
    }

    private static int[] volcanoes = new int[0];
    private static boolean mare;

    /** Craters that smoke: x, height of the rim, z and radius in turn; only in the drawn world. */
    public static int[] volcanoes() { return volcanoes; }

    /** Is it the drawn world, whose seas and mountains have names? */
    public static boolean mare() { return mare; }

    public static void listen(Consumer<List<Marker>> l) {
        LISTENERS.add(l);
        l.accept(markers);
    }

    public static void update(CompoundTag data) {
        List<Marker> out = new ArrayList<>();
        for (Tag e : data.getList("settlements", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            out.add(new Marker(t.getUUID("id").toString(), t.getString("name"), t.getString("culture"), t.getInt("tier"),
                    t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getString("dim"), t.getString("status"), t.getBoolean("capital")));
        }
        markers = List.copyOf(out);
        List<Realm> lands = new ArrayList<>();
        for (Tag e : data.getList("realms", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            lands.add(new Realm(t.getString("culture"), t.getInt("color"), t.getInt("x"), t.getInt("z"), Arrays.stream(t.getIntArray("xs")).boxed().toList(),
                    Arrays.stream(t.getIntArray("zs")).boxed().toList(), t.getString("dim")));
        }
        realms = List.copyOf(lands);
        List<Road> ways = new ArrayList<>();
        for (Tag e : data.getList("roads", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            ways.add(new Road(t.getUUID("id").toString(), t.getString("style"), Arrays.stream(t.getIntArray("xz")).boxed().toList(), t.getString("dim")));
        }
        roads = List.copyOf(ways);
        volcanoes = data.getIntArray("volcanoes");
        mare = data.getBoolean("mare");
        if (!jmChecked) {
            jmChecked = true;
            if (ModList.get().isLoaded("journeymap")) io.github.iixtapout.rebuildrome.integration.journeymap.JourneyMapWaypoints.hook();
        }
        for (var l : LISTENERS) l.accept(markers);
    }
}
