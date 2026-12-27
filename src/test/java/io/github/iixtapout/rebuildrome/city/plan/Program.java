package io.github.iixtapout.rebuildrome.city.plan;

import java.util.ArrayList;
import java.util.List;

/** What the bench asks the planner to build: the measured buildings of the Roman list (city_plan/roman.json). */
final class Program {
    private Program() {}

    private static void add(List<CityWish> out, int count, String id, CityWish.Site site, int sx, int sz, int side, int door, int tier, int near) {
        for (int i = 0; i < count; i++) out.add(new CityWish(id, site, sx, sz, side, door, tier + i / 4, near + i * 5));
    }

    static List<CityWish> full() {
        List<CityWish> w = new ArrayList<>();
        add(w, 1, "forum", CityWish.Site.FORUM, 37, 37, 2, 18, 1, 0);
        add(w, 1, "townhall", CityWish.Site.AT_FORUM, 25, 28, 2, 12, 0, 0);
        add(w, 1, "temple", CityWish.Site.AT_FORUM, 21, 35, 2, 10, 1, 0);
        add(w, 1, "basilica", CityWish.Site.AT_FORUM, 23, 39, 2, 11, 2, 0);
        add(w, 1, "mercatus", CityWish.Site.AT_FORUM, 27, 25, 2, 13, 1, 0);
        add(w, 1, "moneta", CityWish.Site.AT_FORUM, 17, 19, 2, 8, 2, 5);
        add(w, 1, "pantheon", CityWish.Site.AT_FORUM, 27, 37, 2, 13, 4, 10);
        add(w, 1, "palatium", CityWish.Site.AT_FORUM, 51, 49, 2, 25, 4, 0);
        add(w, 1, "macellum", CityWish.Site.TOWN, 39, 39, 2, 19, 2, 15);
        add(w, 1, "thermae", CityWish.Site.TOWN, 33, 35, 2, 16, 3, 25);
        add(w, 1, "theatrum", CityWish.Site.TOWN, 47, 36, 2, 23, 3, 40);
        add(w, 2, "builder", CityWish.Site.TOWN, 17, 19, 2, 8, 0, 20);
        add(w, 1, "tavern", CityWish.Site.TOWN, 17, 19, 2, 8, 0, 15);
        add(w, 1, "restaurant", CityWish.Site.TOWN, 17, 19, 2, 8, 0, 20);
        add(w, 1, "warehouse", CityWish.Site.TOWN, 21, 22, 2, 10, 0, 30);
        add(w, 1, "postoffice", CityWish.Site.TOWN, 12, 24, 0, 5, 0, 35);
        add(w, 1, "guard", CityWish.Site.TOWN, 9, 9, 2, 4, 0, 40);
        add(w, 6, "casa", CityWish.Site.TOWN, 13, 15, 2, 6, 0, 25);
        add(w, 6, "casa_b", CityWish.Site.TOWN, 13, 15, 2, 6, 0, 25);
        add(w, 8, "insula", CityWish.Site.TOWN, 17, 17, 3, 9, 1, 40);
        add(w, 4, "domus", CityWish.Site.TOWN, 19, 31, 2, 9, 1, 45);
        add(w, 1, "barracks", CityWish.Site.TOWN, 37, 32, 2, 18, 1, 70);
        add(w, 1, "stonemason", CityWish.Site.TOWN, 17, 19, 2, 8, 1, 70);
        add(w, 1, "sawmill", CityWish.Site.TOWN, 17, 19, 2, 8, 1, 70);
        add(w, 1, "blacksmith", CityWish.Site.TOWN, 17, 19, 2, 8, 1, 60);
        add(w, 1, "smelter", CityWish.Site.TOWN, 16, 26, 2, 8, 2, 80);
        add(w, 1, "baker", CityWish.Site.TOWN, 17, 19, 2, 8, 1, 45);
        add(w, 1, "fletcher", CityWish.Site.TOWN, 15, 12, 2, 7, 2, 70);
        add(w, 1, "glassblower", CityWish.Site.TOWN, 19, 15, 2, 9, 3, 80);
        add(w, 1, "dyer", CityWish.Site.TOWN, 9, 20, 0, 4, 3, 80);
        add(w, 1, "hospital", CityWish.Site.TOWN, 21, 25, 2, 10, 1, 50);
        add(w, 1, "library", CityWish.Site.TOWN, 25, 25, 1, 12, 2, 40);
        add(w, 1, "florist", CityWish.Site.TOWN, 21, 21, 0, 10, 3, 80);
        add(w, 1, "horreum", CityWish.Site.TOWN, 27, 19, 2, 13, 2, 80);
        add(w, 1, "campus", CityWish.Site.TOWN, 33, 30, 2, 16, 2, 90);
        add(w, 2, "farm", CityWish.Site.OUTSIDE, 16, 24, 0, 8, 0, 25);
        add(w, 1, "forester", CityWish.Site.OUTSIDE, 13, 21, 0, 6, 0, 40);
        add(w, 1, "mine", CityWish.Site.SLOPE, 21, 22, 2, 10, 0, 40);
        add(w, 1, "cows", CityWish.Site.OUTSIDE, 21, 23, 3, 10, 1, 45);
        add(w, 1, "villa_rustica", CityWish.Site.OUTSIDE, 43, 35, 2, 21, 2, 70);
        add(w, 1, "lapicidina", CityWish.Site.SLOPE, 25, 25, 2, 12, 1, 60);
        add(w, 1, "amphitheatrum", CityWish.Site.OUTSIDE, 61, 51, 2, 30, 3, 20);
        add(w, 1, "circus", CityWish.Site.OUTSIDE, 106, 37, 2, 9, 4, 30);
        add(w, 1, "horrea_portus", CityWish.Site.SHORE, 19, 15, 2, 9, 2, 40);
        // squares, fountains and gardens; the small ones go into gaps
        add(w, 1, "forum_holitorium", CityWish.Site.TOWN, 17, 15, 2, 8, 1, 12);
        add(w, 1, "area_fontis", CityWish.Site.TOWN, 21, 21, 2, 10, 2, 18);
        add(w, 1, "viridarium", CityWish.Site.TOWN, 21, 21, 2, 10, 1, 35);
        add(w, 1, "viridarium", CityWish.Site.TOWN, 21, 21, 2, 10, 3, 80);
        add(w, 1, "nymphaeum", CityWish.Site.TOWN, 23, 15, 2, 11, 3, 30);
        add(w, 1, "area_obelisci", CityWish.Site.TOWN, 15, 15, 2, 7, 4, 22);
        add(w, 5, "lacus", CityWish.Site.FILLER, 9, 9, 2, 4, 0, 12);
        add(w, 5, "hortulus", CityWish.Site.FILLER, 11, 11, 2, 5, 0, 25);
        add(w, 2, "rosarium", CityWish.Site.FILLER, 13, 13, 2, 6, 2, 35);
        add(w, 3, "exedra", CityWish.Site.FILLER, 13, 9, 2, 6, 1, 15);
        add(w, 4, "compitum", CityWish.Site.FILLER, 7, 7, 2, 3, 0, 30);
        return w;
    }

    /** Rome herself: city_plan/rome.json with the sizes measured by tools/roma/rome_plan.py. */
    static List<CityWish> rome() { return city("rome", "/rome_sizes.txt"); }

    /** Any city with a plan of its own; sizes measured by the tool that wrote the plan. */
    static List<CityWish> city(String name, String sizes) {
        java.util.Map<String, int[]> size = new java.util.HashMap<>();
        try (var in = Program.class.getResourceAsStream(sizes)) {
            for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                String[] t = l.split(" ");
                size.put(t[0], new int[]{Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3])});
            }
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        List<CityWish> w = new ArrayList<>();
        for (var e : json(name).getAsJsonArray("buildings")) {
            var o = e.getAsJsonObject();
            String id = o.get("pack").getAsString() + ":" + o.get("path").getAsString();
            int[] s = size.get(id);
            CityWish.Site site = CityWish.Site.valueOf(o.get("site").getAsString().toUpperCase(java.util.Locale.ROOT));
            int step = o.has("spread") ? o.get("spread").getAsInt() : o.has("laid") && o.get("laid").getAsBoolean() ? 45 : 6;
            for (int i = 0; i < o.getAsJsonArray("tiers").size(); i++) w.add(new CityWish(id, site, s[0], s[1], 2, s[2], 1, o.get("near").getAsInt() + step * i));
        }
        return w;
    }

    static CityCore romeCore() { return core("rome"); }

    static CityCore core(String name) {
        var o = json(name).getAsJsonObject("core");
        List<String> sides = List.of("north", "east", "south", "west");
        List<List<CityCore.Strip>> quarters = new ArrayList<>();
        for (var q : o.getAsJsonArray("quarters")) {
            List<CityCore.Strip> strips = new ArrayList<>();
            for (var s : q.getAsJsonArray()) {
                List<CityCore.Block> blocks = new ArrayList<>();
                for (var b : s.getAsJsonObject().getAsJsonArray("blocks")) {
                    List<CityCore.Site> lots = new ArrayList<>();
                    for (var l : b.getAsJsonObject().getAsJsonArray("lots")) {
                        var x = l.getAsJsonObject();
                        lots.add(new CityCore.Site(x.get("id").getAsString(), sides.indexOf(x.get("side").getAsString()), x.has("at") ? x.get("at").getAsInt() : -1));
                    }
                    blocks.add(new CityCore.Block(b.getAsJsonObject().get("length").getAsInt(), lots, b.getAsJsonObject().has("street") ? b.getAsJsonObject().get("street").getAsInt() : 3));
                }
                strips.add(new CityCore.Strip(s.getAsJsonObject().get("depth").getAsInt(), blocks));
            }
            quarters.add(strips);
        }
        List<CityCore.Arch> arches = new ArrayList<>();
        if (o.has("arches")) for (var a : o.getAsJsonArray("arches")) arches.add(new CityCore.Arch(a.getAsJsonObject().get("id").getAsString(), sides.indexOf(a.getAsJsonObject().get("leg").getAsString()), a.getAsJsonObject().get("at").getAsInt()));
        return new CityCore(o.get("radius").getAsInt(), quarters, arches, o.get("along").getAsInt(), o.get("across").getAsInt());
    }

    private static com.google.gson.JsonObject json(String name) {
        try {
            return com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/rebuildrome/rebuildrome/city_plan/" + name + ".json"))).getAsJsonObject();
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    /** A small town: everything up to the given tier. */
    /** The capital of the Egyptians (city_plan/egyptian.json): a palace and a temple larger than any insula. */
    static List<CityWish> memphis() {
        List<CityWish> w = new ArrayList<>();
        add(w, 1, "forum", CityWish.Site.FORUM, 35, 35, 2, 17, 1, 0);
        add(w, 1, "palace", CityWish.Site.AT_FORUM, 51, 49, 2, 25, 1, 0);
        add(w, 1, "temple", CityWish.Site.AT_FORUM, 41, 63, 2, 20, 1, 0);
        add(w, 1, "bazaar", CityWish.Site.AT_FORUM, 25, 21, 2, 12, 1, 0);
        add(w, 1, "house_of_life", CityWish.Site.AT_FORUM, 23, 23, 2, 11, 1, 6);
        add(w, 2, "barracks", CityWish.Site.TOWN, 27, 25, 2, 13, 1, 62);
        add(w, 1, "dockyard", CityWish.Site.TOWN, 27, 25, 2, 13, 1, 55);
        add(w, 2, "nomarch", CityWish.Site.TOWN, 21, 21, 2, 10, 1, 36);
        add(w, 1, "pylon_temple", CityWish.Site.TOWN, 19, 31, 2, 9, 2, 60);
        add(w, 3, "granary", CityWish.Site.TOWN, 13, 13, 2, 6, 2, 60);
        add(w, 14, "house", CityWish.Site.TOWN, 15, 15, 2, 7, 2, 26);
        add(w, 16, "hut", CityWish.Site.TOWN, 11, 11, 2, 5, 3, 60);
        add(w, 3, "garden", CityWish.Site.OUTSIDE, 15, 15, 2, 7, 4, 25);
        add(w, 4, "well", CityWish.Site.FILLER, 7, 7, 2, 3, 1, 22);
        add(w, 4, "oven", CityWish.Site.FILLER, 7, 7, 2, 3, 2, 45);
        return w;
    }

    static List<CityWish> upTo(int tier) { return full().stream().filter(w -> w.tier() <= tier).toList(); }
}
