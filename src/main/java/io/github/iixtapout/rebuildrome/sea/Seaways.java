package io.github.iixtapout.rebuildrome.sea;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Who sails where in the drawn world, and when (docs/systeme/schiffe.md). Worked out beforehand by tools/world/seaways.py: every ship goes round and round on its
 * track in a fixed time, so where it is follows from the clock alone. Server and client ask the same question and get the same answer. No Minecraft code.
 */
public final class Seaways {
    private Seaways() {}

    /** A stay: from … to in ticks of the round. {@code kind}: port (a great harbour), jetty (on a river or before a village), road (at anchor). {@code side}: berth, or the side of the jetty. */
    public record Call(int from, int to, String kind, String place, int side) {}

    /** What the server has to know of a kind of ship; {@code deck} = (z, height, half breadth) from stern to bow, heights over the water. {@code rig} = the mast can be laid down; {@code outline} = height over the water for every quarter block away from the middle line, with the mast down (boats only). */
    public record Hull(String name, double length, double beam, double[][] seats, double[][] deck, boolean rig, double[] outline) {
        /** Height of the deck over the water at a place along the ship. */
        public double deck(double z) {
            int k = 0;
            while (k < deck.length - 2 && z > deck[k + 1][0]) k++;
            double u = Math.clamp((z - deck[k][0]) / (deck[k + 1][0] - deck[k][0]), 0, 1);
            return deck[k][1] + u * (deck[k + 1][1] - deck[k][1]);
        }

        public double half(double z) {
            int k = 0;
            while (k < deck.length - 2 && z > deck[k + 1][0]) k++;
            double u = Math.clamp((z - deck[k][0]) / (deck[k + 1][0] - deck[k][0]), 0, 1);
            return deck[k][2] + u * (deck[k + 1][2] - deck[k][2]);
        }

    }

    public record Harbour(String id, int x, int z, int fx, int fz, int[] bell) {}
    public record Moored(String harbour, Hull hull, double x, double z, float yaw) {}
    /** A landing stage: where the bank begins, which way it points (out over the water), how long; whose land, before which village, on a river or by the sea. */
    public record Jetty(double x, double z, double dx, double dz, int length, String people, String town, boolean river) {}

    /** Where a track passes under a bridge: at this length of the track through (x, z), straight on along (dx, dz), which is square to the bridge; {@code by} = so far from where the track would run. */
    public record Shift(double at, double x, double z, double dx, double dz, double by) {}

    /** Place and heading at one moment; {@code yaw} in degrees as the game counts them, {@code speed} in blocks a tick (negative = backwards), {@code turn} in degrees a tick. */
    public record Pose(double x, double z, float yaw, double speed, float turn, boolean sails) {}

    public static final class Track {
        public final int index, n;
        public final String name, kind;
        public final Hull hull;
        /** By how many ticks each of its ships is ahead. */
        public final int[] ships;
        public final List<Call> calls;
        final float[] x, z;
        final short[] head;
        final byte[] sails;
        /** Length of the way from the beginning to every place. */
        final float[] along;

        Track(int index, String name, String kind, Hull hull, int n, int[] ships, List<Call> calls) {
            this.index = index;
            this.name = name;
            this.kind = kind;
            this.hull = hull;
            this.n = n;
            this.ships = ships;
            this.calls = calls;
            x = new float[n];
            z = new float[n];
            head = new short[n];
            sails = new byte[n];
            along = new float[n + 1];
        }

        /** Ticks of one round. */
        public int period() { return n * ticks; }
        public double x(int k) { return x[Math.floorMod(k, n)]; }
        public double z(int k) { return z[Math.floorMod(k, n)]; }
        public double length() { return along[n]; }
        public double along(int k) { return along[Math.floorMod(k, n)]; }

        /** Tick of the round at which a ship is. */
        public double hour(int ship, double time) { double p = period(), t = (time + ships[ship]) % p; return t < 0 ? t + p : t; }

        /** Does a ship of this track lie at a jetty within so many blocks of the way before or after a place? */
        public boolean rests(int k, double near) {
            for (Call c : calls) for (int e : new int[]{c.from, c.to}) if (Math.abs(off(along(k), along(Math.floorMod(e / ticks, n)))) < near) return true;
            return false;
        }

        /** The stay it is in now, or null. */
        public Call call(int ship, double time) {
            double h = hour(ship, time);
            for (Call c : calls) if (h >= c.from && h < c.to) return c;
            return null;
        }

        private static double curve(double a, double b, double c, double d, double u) {
            return 0.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u * u * u);
        }

        private static double slope(double a, double b, double c, double d, double u) {
            return 0.5 * ((c - a) + 2 * (2 * a - 5 * b + 4 * c - d) * u + 3 * (3 * b - a - 3 * c + d) * u * u);
        }

        /** Signed way from one length of the track to another, the shorter way round. */
        private double off(double way, double at) { double q = way - at; return q - length() * Math.round(q / length()); }

        /** Over so many blocks it swings over: the further it has to go to the side, the earlier it begins. */
        private static double reach(Shift s) { return Math.max(26, 3.4 * s.by); }

        private static double soft(double u) { u = Math.clamp(u, 0, 1); return u * u * (3 - 2 * u); }

        /** A place {@code q} blocks past the bridge, led to the opening: from afar only shifted, close by on the straight line through it. */
        private double[] moved(Shift s, double q, double px, double pz) {
            double full = hull.length / 2 + 8, wide = soft(1 - (Math.abs(q) - full) / reach(s)), near = soft(1 - (Math.abs(q) - full) / 22);
            double[] c = centre(s);
            double ax = px + wide * (s.x - c[0]), az = pz + wide * (s.z - c[1]);
            return new double[]{ax + near * (s.x + s.dx * q - ax), az + near * (s.z + s.dz * q - az)};
        }

        /** Where the track itself crosses the bridge. */
        private double[] centre(Shift s) {
            int lo = 0, hi = n;
            while (hi - lo > 1) { int mid = (lo + hi) / 2; if (along[mid] <= s.at) lo = mid; else hi = mid; }
            double u = (s.at - along[lo]) / Math.max(1e-6, along[lo + 1] - along[lo]);
            return new double[]{x(lo) + u * (x(lo + 1) - x(lo)), z(lo) + u * (z(lo + 1) - z(lo))};
        }

        /** Where the ship is, {@code time} = ticks the world is old. */
        public Pose pose(int ship, double time, List<Shift> shifts) {
            double at = hour(ship, time) / ticks;
            int k = (int) Math.floor(at);
            double u = at - k;
            double px = curve(x(k - 1), x(k), x(k + 1), x(k + 2), u), pz = curve(z(k - 1), z(k), z(k + 1), z(k + 2), u);
            double vx = slope(x(k - 1), x(k), x(k + 1), x(k + 2), u) / ticks, vz = slope(z(k - 1), z(k), z(k + 1), z(k + 2), u) / ticks;
            // headings are 65536ths of a turn: their differences are short enough to have a sign
            int h0 = head[Math.floorMod(k, n)];
            double a = (short) (head[Math.floorMod(k - 1, n)] - h0), c = (short) (head[Math.floorMod(k + 1, n)] - h0), d = c + (short) (head[Math.floorMod(k + 2, n)] - head[Math.floorMod(k + 1, n)]);
            double turn = 360.0 / 65536, h = (h0 + curve(a, 0, c, d, u)) * turn, dh = slope(a, 0, c, d, u) * turn / ticks;
            double way = along[Math.floorMod(k, n)] + u * (along[Math.floorMod(k, n) + 1] - along[Math.floorMod(k, n)]);
            for (Shift s : shifts) {
                double q = off(way, s.at), full = hull.length / 2 + 8;
                if (Math.abs(q) >= full + reach(s)) continue;
                double[] m = moved(s, q, px, pz);
                double step = Math.hypot(vx, vz) * 4;
                if (step > 0.02) {                                                // she swings over, and her bow with her
                    double fx = vx * 4, fz = vz * 4;
                    double[] n = moved(s, q + step, px + fx, pz + fz), o = moved(s, q - step, px - fx, pz - fz);
                    double was = Math.atan2(vz, vx), is = Math.atan2(n[1] - o[1], n[0] - o[0]);
                    double swing = Math.toDegrees(is - was);
                    h += swing - 360 * Math.round(swing / 360);
                }
                px = m[0];
                pz = m[1];
            }
            double dir = Math.toRadians(h), speed = vx * Math.cos(dir) + vz * Math.sin(dir);
            return new Pose(px, pz, (float) (h - 90), speed, (float) dh, sails[Math.floorMod(k + (u > 0.5 ? 1 : 0), n)] != 0);
        }
    }

    // ------------------------------------------------------------------ the tables

    private static int ticks = 40;
    private static List<Track> tracks;
    private static final Map<String, Hull> HULLS = new LinkedHashMap<>();
    private static List<Harbour> harbours = List.of();
    private static List<Moored> moored = List.of();
    private static List<Jetty> jetties = List.of();

    public static List<Track> tracks() { load(); return tracks; }
    public static List<Harbour> harbours() { load(); return harbours; }
    public static List<Moored> moored() { load(); return moored; }
    public static List<Jetty> jetties() { load(); return jetties; }
    /** Is this the water before a jetty, where boats lie and turn round? */
    public static boolean berth(int x, int z) {
        load();
        for (Jetty j : BERTHS.getOrDefault(key(x >> 6, z >> 6), List.of())) if (Math.hypot(x - j.x, z - j.z) < BERTH && (x - j.x) * j.dx + (z - j.z) * j.dz > -2) return true;
        return false;
    }

    /** Do great ships sail here? They pass under no bridge. */
    public static boolean lane(int x, int z) { load(); return LANES.contains(key(x >> 4, z >> 4)); }

    private static final java.util.Set<Long> LANES = new java.util.HashSet<>();
    private static final double BERTH = 34;
    private static final Map<Long, List<Jetty>> BERTHS = new java.util.HashMap<>();
    private static long key(int cx, int cz) { return (long) cx << 32 ^ cz & 0xFFFFFFFFL; }

    public static Hull hull(String name) { load(); return HULLS.get(name); }
    public static Harbour harbour(String id) { for (Harbour h : harbours()) if (h.id.equals(id)) return h; return null; }

    /** Id of the town a stay belongs to: a harbour bears the name of its town, a jetty its number. */
    public static String town(Call c) { return c.kind.equals("jetty") ? jetties().get(Integer.parseInt(c.place)).town : c.place; }

    private static InputStream open(String file) { return Seaways.class.getResourceAsStream("/data/rebuildrome/rebuildrome/mare/" + file); }

    private static JsonObject json(String file) throws IOException {
        try (var r = new InputStreamReader(open(file), StandardCharsets.UTF_8)) { return JsonParser.parseReader(r).getAsJsonObject(); }
    }

    private static double[][] rows(JsonArray a) {
        double[][] out = new double[a.size()][];
        for (int i = 0; i < out.length; i++) {
            JsonArray r = a.get(i).getAsJsonArray();
            out[i] = new double[r.size()];
            for (int k = 0; k < r.size(); k++) out[i][k] = r.get(k).getAsDouble();
        }
        return out;
    }

    private static synchronized void load() {
        if (tracks != null) return;
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(open("seaways.bin")), 1 << 16))) {
            for (var e : json("ships.json").entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                HULLS.put(e.getKey(), new Hull(e.getKey(), o.get("length").getAsDouble(), o.get("beam").getAsDouble(), rows(o.getAsJsonArray("seats")), rows(o.getAsJsonArray("deck")), o.get("rig").getAsBoolean(),
                        o.has("outline") ? new com.google.gson.Gson().fromJson(o.get("outline"), double[].class) : new double[0]));
            }
            JsonObject o = json("seaways.json");
            ticks = o.get("ticks").getAsInt();
            List<Track> out = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("tracks")) {
                JsonObject t = e.getAsJsonObject();
                int[] ships = new com.google.gson.Gson().fromJson(t.get("ships"), int[].class);
                List<Call> calls = new ArrayList<>();
                for (JsonElement c : t.getAsJsonArray("calls")) {
                    JsonArray a = c.getAsJsonArray();
                    calls.add(new Call(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsString(), a.get(3).getAsString(), a.get(4).getAsInt()));
                }
                Track track = new Track(out.size(), t.get("name").getAsString(), t.get("kind").getAsString(), HULLS.get(t.get("ship").getAsString()), t.get("n").getAsInt(), ships, List.copyOf(calls));
                for (int k = 0; k < track.n; k++) {
                    track.x[k] = in.readFloat();
                    track.z[k] = in.readFloat();
                    track.head[k] = in.readShort();
                    track.sails[k] = in.readByte();
                }
                for (int k = 0; k < track.n; k++) track.along[k + 1] = track.along[k] + (float) Math.hypot(track.x(k + 1) - track.x(k), track.z(k + 1) - track.z(k));
                out.add(track);
                if (track.kind.equals("sea")) for (int k = 0; k < track.n; k++) for (double u = 0; u < 1; u += 0.5) {
                    int cx = (int) Math.floor(track.x(k) + u * (track.x(k + 1) - track.x(k))) >> 4, cz = (int) Math.floor(track.z(k) + u * (track.z(k + 1) - track.z(k))) >> 4;
                    for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) LANES.add(key(cx + i, cz + j));
                }
            }
            List<Harbour> h = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("harbours")) {
                JsonObject a = e.getAsJsonObject();
                h.add(new Harbour(a.get("id").getAsString(), a.get("x").getAsInt(), a.get("z").getAsInt(), a.get("fx").getAsInt(), a.get("fz").getAsInt(), new com.google.gson.Gson().fromJson(a.get("bell"), int[].class)));
            }
            List<Moored> m = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("moored")) {
                JsonArray a = e.getAsJsonArray();
                m.add(new Moored(a.get(0).getAsString(), HULLS.get(a.get(1).getAsString()), a.get(2).getAsDouble(), a.get(3).getAsDouble(), a.get(4).getAsFloat() - 90));
            }
            List<Jetty> j = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("jetties")) {
                JsonArray a = e.getAsJsonArray();
                j.add(new Jetty(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(), a.get(3).getAsDouble(), a.get(4).getAsInt(), a.get(5).getAsString(), a.get(6).getAsString(), a.get(7).getAsString().equals("river")));
            }
            for (Jetty y : j) for (int cx = (int) Math.floor(y.x - BERTH) >> 6; cx <= (int) Math.floor(y.x + BERTH) >> 6; cx++) for (int cz = (int) Math.floor(y.z - BERTH) >> 6; cz <= (int) Math.floor(y.z + BERTH) >> 6; cz++)
                BERTHS.computeIfAbsent(key(cx, cz), q -> new ArrayList<>()).add(y);
            harbours = List.copyOf(h);
            moored = List.copyOf(m);
            jetties = List.copyOf(j);
            tracks = List.copyOf(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
