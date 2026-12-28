package io.github.iixtapout.rebuildrome.mare;

import javax.imageio.ImageIO;
import com.google.gson.JsonObject;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferUShort;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.Function;

/**
 * The drawn world "Mare Nostrum" (tools/world/mare_nostrum.py): height of the land, coast, rivers and climate at any column. The layers know one point
 * every eight blocks; between them they are smooth, and everything finer than that is added here. Pure: no world needed, the same in every world.
 */
public final class MareMap {
    /** Sea level: the first block of air above the water is one higher. */
    public static final int SEA = 63;
    /** Highest peaks. */
    private static final double ROOF = 300;

    private final int step, x0, z0, w, h;
    private final short[] coast, high, river;
    private final byte[] climate;
    private final Volcano[] volcanoes;
    private final Crag[] crags;
    private final Gorge[] gorges;

    /** @param height of the rim above the plain, {@code radius} of the foot, {@code crater} radius of the crater */
    public record Volcano(String id, int x, int z, int height, int radius, int crater) {}

    /** A single rock. {@code kind}: mountain = many ridges up to one summit, rock = a cliff on all sides, tower = a pillar with a meadow on top; {@code rx}, {@code rz} half axes. */
    public record Crag(String id, int x, int z, int height, int rx, int rz, String kind) {
        /** 0 in the middle, 1 at its foot. */
        double at(double px, double pz) { return Math.hypot((px - x) / rx, (pz - z) / rz); }
    }

    /** Where a river breaks through mountains: its banks are walls. */
    public record Gorge(String id, int x, int z, int half) {}

    /** @param open the files of {@code data/rebuildrome/rebuildrome/mare/} by name; {@code places} = places.json */
    public static MareMap of(Function<String, InputStream> open, JsonObject places) throws IOException {
        return new MareMap(open, places.get("step").getAsInt(), places.get("x").getAsInt(), places.get("z").getAsInt(),
                all(places, "volcanoes", o -> new Volcano(text(o, "id"), number(o, "x"), number(o, "z"), number(o, "height"), number(o, "radius"), number(o, "crater"))).toArray(new Volcano[0]),
                all(places, "crags", o -> new Crag(text(o, "id"), number(o, "x"), number(o, "z"), number(o, "height"), number(o, "rx"), number(o, "rz"), text(o, "kind"))).toArray(new Crag[0]),
                all(places, "gorges", o -> new Gorge(text(o, "id"), number(o, "x"), number(o, "z"), number(o, "half"))).toArray(new Gorge[0]));
    }

    private static <T> java.util.List<T> all(JsonObject o, String list, Function<JsonObject, T> read) {
        java.util.List<T> out = new java.util.ArrayList<>();
        for (var e : o.getAsJsonArray(list)) out.add(read.apply(e.getAsJsonObject()));
        return out;
    }

    private static String text(JsonObject o, String k) { return o.get(k).getAsString(); }
    private static int number(JsonObject o, String k) { return o.get(k).getAsInt(); }

    private MareMap(Function<String, InputStream> open, int step, int x0, int z0, Volcano[] volcanoes, Crag[] crags, Gorge[] gorges) throws IOException {
        BufferedImage c = read(open, "coast.png"), k = read(open, "climate.png");
        w = c.getWidth();
        h = c.getHeight();
        this.step = step;
        this.x0 = x0;
        this.z0 = z0;
        this.volcanoes = volcanoes;
        this.crags = crags;
        this.gorges = gorges;
        coast = ((DataBufferUShort) c.getRaster().getDataBuffer()).getData();
        high = ((DataBufferUShort) read(open, "high.png").getRaster().getDataBuffer()).getData();
        river = ((DataBufferUShort) read(open, "river.png").getRaster().getDataBuffer()).getData();
        byte[] raw = ((DataBufferByte) k.getRaster().getDataBuffer()).getData();
        int bands = raw.length / (w * h), first = k.getSampleModel() instanceof java.awt.image.ComponentSampleModel m ? m.getBandOffsets()[0] : 0;
        climate = new byte[3 * w * h];
        for (int i = 0; i < w * h; i++) for (int b = 0; b < 3; b++) climate[3 * i + b] = raw[bands * i + (first == 0 ? b : 2 - b)];      // some readers give blue first
    }

    private static BufferedImage read(Function<String, InputStream> open, String file) throws IOException {
        try (InputStream in = open.apply(file)) {
            if (in == null) throw new IOException("missing: " + file);
            return ImageIO.read(in);
        }
    }

    public Volcano[] volcanoes() { return volcanoes; }

    /** The rock this place belongs to, or null. */
    public Crag crag(double x, double z) {
        for (Crag c : crags) if (Math.abs(x - c.x) < c.rx * 1.25 && Math.abs(z - c.z) < c.rz * 1.25 && c.at(x, z) < 1) return c;
        return null;
    }

    public int minX() { return x0; }
    public int minZ() { return z0; }
    public int maxX() { return x0 + w * step; }
    public int maxZ() { return z0 + h * step; }

    // ------------------------------------------------------------------ layers

    private interface Point { double at(int i); }

    /** Cubic B-spline: no edges between the points. Beyond the map its rim goes on. */
    private double smooth(Point p, double x, double z) {
        double u = (x - x0) / step - 0.5, v = (z - z0) / step - 0.5;
        int i = (int) Math.floor(u), k = (int) Math.floor(v);
        double a = u - i, b = v - k, sum = 0;
        for (int dz = -1; dz <= 2; dz++) {
            int row = Math.max(0, Math.min(h - 1, k + dz)) * w;
            double line = 0;
            for (int dx = -1; dx <= 2; dx++) line += weight(dx - a) * p.at(row + Math.max(0, Math.min(w - 1, i + dx)));
            sum += weight(dz - b) * line;
        }
        return sum;
    }

    private static double weight(double t) {
        t = Math.abs(t);
        return t < 1 ? 2 / 3.0 + t * t * (t / 2 - 1) : t < 2 ? (2 - t) * (2 - t) * (2 - t) / 6 : 0;
    }

    private double distance(short[] a, double x, double z) { return smooth(i -> ((a[i] & 0xFFFF) - 32768) / 16.0, x, z); }

    /** Blocks to the coast, land positive, with small bays and headlands. */
    public double coast(double x, double z) {
        double c = distance(coast, x, z), wild = Math.min(1, rough(x, z) + 0.25);
        return c + wild * (11 * fbm(x / 85, z / 85, 3, 3) + 3 * fbm(x / 19, z / 19, 2, 9));
    }

    /** Blocks to the edge of the nearest river or lake; in the water negative. */
    public double river(double x, double z) { return distance(river, x, z) + 5 * fbm(x / 60, z / 60, 3, 17); }

    /** Height of the land above the plain, without the finer hills. */
    public double high(double x, double z) { return smooth(i -> (high[i] & 0xFFFF) / 128.0, x, z); }

    private double band(int b, double x, double z) { return smooth(i -> (climate[3 * i + b] & 0xFF) / 255.0, x, z); }

    /** 0 the cold north, 1 the hot south. */
    public double warm(double x, double z) { return band(0, x, z); }

    /** 0 desert, 1 rain forest. */
    public double wet(double x, double z) { return band(1, x, z); }

    /** 0 = level ground for a town, 1 = as nature made it. */
    public double rough(double x, double z) { return band(2, x, z); }

    // ------------------------------------------------------------------ the land

    /** Height of the topmost block, in fractions; below {@link #SEA} it is covered by water. The large forms only, as far as the generator's own noise can follow them. */
    public double surface(double x, double z) { return land(x, z, false); }

    /** The same with everything finer: hollows, scarps, knobs of rock, ledges and cracks in the walls. This is what lies there in the end. */
    public double ground(double x, double z) { return land(x, z, true); }

    private double land(double x, double z, boolean fine) {
        double c = coast(x, z), rough = rough(x, z), y, hi = 0, ragged = fine && Math.abs(c) < 140 && rough > 0.3 ? 2.8 * (rough - 0.3) * fbm(x / 12, z / 12, 2, 311) : 0;
        c += ragged;
        if (c > 0) {
            hi = high(x, z);
            double rise = ease(c / 95);
            double hills = fbm(x / 130, z / 130, 4, 31) * (3 + 0.13 * hi) + fbm(x / 34, z / 34, 2, 37) * (0.7 + 0.04 * hi);
            double ridge = hi > 35 ? (0.55 - Math.abs(fbm(x / 210, z / 210, 4, 41)) * 1.6) * Math.min(1, (hi - 35) / 40) * 0.42 * hi : 0;
            y = SEA + (fine ? 0.1 + 1.1 * ease(c / 9) : 1.2) + Math.min(c, 14) * 0.13 + rise * Math.max(0, hi + rough * (hills + ridge));
        } else {
            double d = -c;
            y = SEA - 0.8 - Math.min(d, 9) * 0.26 - Math.min(d, 50) * 0.1 - Math.max(0, Math.min(d - 50, 330)) * 0.075 + Math.min(1, d / 40) * 2.2 * fbm(x / 55, z / 55, 3, 43);
        }
        for (Volcano v : volcanoes) if (Math.hypot(x - v.x, z - v.z) < 1.25 * v.radius) y = cone(v, x, z, y);
        double r = 1e6;
        if (c > -25) {
            r = river(x, z) + (fine && rough > 0.3 ? 3.4 * (rough - 0.3) * fbm(x / 14, z / 14, 2, 313) : 0);
            if (r < 0) y = Math.min(y, SEA - 1.2 - Math.min(8.5, -r * 0.42));
            else if (r < 160) {
                double wall = wall(x, z), up = Math.max(0, r - 3);
                if (fine && wall > 0) up = Math.max(0, up + Math.min(1, up / 3) * (6 * fbm(x / 23, z / 23, 3, 241) - 7 * crack(x / 30, z / 30, 243)));      // buttresses, and clefts between them
                double high = SEA + (fine ? 0.1 + 1.2 * ease(r / 7) : 1.3) + 0.11 * r + r * r / 60 + up * 5 * wall;
                y = Math.min(y, fine && wall > 0 ? strata(high, SEA + 2, 27, x, z, 0.7 * wall) : high);
            }
        }
        if (fine && c > 6 && r > 3) {
            double free = ease((c - 5) / 16) * ease((r - 3) / 16), slope = free < 0.01 ? 0 : slope(x, z);
            y += relief(x, z, hi, rough * free, slope) + free * (0.4 + 0.6 * rough) * (0.16 + 0.84 * slope) * (0.8 * fbm(x / 8.5, z / 8.5, 2, 217) + 0.6 * fbm(x / 2.6, z / 2.6, 1, 215));      // even the gentle land before a town is no staircase
        }
        for (Crag k : crags) if (Math.abs(x - k.x) < k.rx * 1.3 && Math.abs(z - k.z) < k.rz * 1.3) {
            double up = Math.max(0, rock(k, x, z, y, fine) - y);
            y += k.kind.equals("mountain") ? up * ease((c + 4) / 45) * ease((river(x, z) - 4) / 40) : up;      // a mountain leaves shore and river free, a rock stands in the sea
        }
        return Math.min(y, ROOF);
    }

    // ------------------------------------------------------------------ what is finer than the generator can follow

    /** 0 = a plain, 1 = a hillside. Only a hillside needs broken steps; in a plain the same noise would be nothing but holes and humps. */
    private double slope(double x, double z) {
        double y = land(x, z, false);
        return ease((Math.hypot(land(x + 8, z, false) - y, land(x, z + 8, false) - y) / 8 - 0.045) / 0.15);
    }

    /** How much a column lies above or below the large forms. {@code free}: 0 = level ground for houses, shores and banks, 1 = wild; {@code slope} 0 = plain, 1 = hillside. */
    private static double relief(double x, double z, double hi, double free, double slope) {
        if (free < 0.01) return 0;
        double up = Math.min(1, hi / 26);
        double d = slope * (fbm(x / 15, z / 15, 3, 211) * (2.1 + 0.5 * up + Math.min(1.8, hi / 80)) + (0.5 + 0.6 * up) * fbm(x / 5.3, z / 5.3, 1, 213));                           // no slope runs even: its steps break up
        d += (1 - slope) * (1.7 + 0.8 * up) * fbm(x / 46, z / 46, 2, 219) + 2.6 * slope * (1 - slope) * fbm(x / 17, z / 17, 2, 221);      // a plain is calm, with broad swells; where it begins to rise its lines wind
        double g = 1 - Math.min(1, Math.abs(fbm(x / 105, z / 105, 3, 223)) * 4.6);
        d -= g * g * Math.min(8, 0.8 + 0.17 * hi) * up;                                                                         // hollows and dry gullies
        double where = ease((fbm(x / 270, z / 270, 2, 229) + 0.22) / 0.4) * up;
        if (where > 0) {
            double e = fbm(x / 160, z / 160, 4, 227) - 0.03;
            if (e > 0) d += where * Math.min(13, 3 + 0.2 * hi) * ease(e / 0.045) * (1 - ease((e - 0.05) / 0.5));                // scarps: a wall on one side, a gentle back on the other
        }
        double t = fbm(x / 36, z / 36, 3, 233) + 0.35 * fbm(x / 330, z / 330, 2, 239);
        if (t > 0.56) d += up * (2.5 + 4.5 * ease((t - 0.62) / 0.25)) * ease((t - 0.56) / 0.07);                                // knobs of rock
        return d * free;
    }

    /** 1 in the middle of a cleft, 0 elsewhere. */
    private static double crack(double u, double v, int seed) {
        double q = 1 - Math.min(1, Math.abs(fbm(u, v, 2, seed)) * 5.5);
        return q * q;
    }

    /** Lays a steep wall in ledges: flat for a few steps, then straight up. The layers wander and merge, so that no line goes round the whole rock. */
    private static double strata(double y, double base, double thick, double x, double z, double much) {
        double shift = 0.55 * fbm(x / 48, z / 48, 3, 251), k = (y - base) / thick + shift, n = Math.floor(k), f = k - n;
        double flat = Math.max(0, Math.min(0.88, 0.62 + 0.5 * fbm(x / 34 + n * 7.7, z / 34 - n * 3.1, 2, 257)));
        double p = f < flat ? 0.10 * f / Math.max(0.01, flat) : 0.10 + 0.90 * ease((f - flat) / (1 - flat));
        return y + much * ((n + p - k) * thick);
    }

    /** Grass, rock, loose stones, sand, bare earth. */
    public static final int GRASS = 0, ROCK = 1, SCREE = 2, DUST = 3, EARTH = 5;

    /** What lies on a column of the wild land; {@code dx}, {@code dz} = how much it falls over two blocks. */
    public int cover(double x, double z, double y, double dx, double dz) {
        double s = Math.max(Math.abs(dx), Math.abs(dz)) / 2, grain = fbm(x / 6, z / 6, 2, 163), hi = high(x, z);
        if (y < SEA + 2.4 && s < 3) return GRASS;                                                     // the beach is laid later
        double patch = fbm(x / 19, z / 19, 3, 263), bare = 1.25 + Math.min(0.7, hi / 170);                 // on high mountains grass and snow hold on to steeper ground
        if (s > bare + 0.45 * grain - 0.55 * patch) return ROCK;
        if (hi > 95 && s < 1.8) return GRASS;                                                         // there it is snow
        if (hi > 12 && s > 0.75 + 0.3 * grain && patch > 0.12) return patch > 0.34 ? ROCK : SCREE;
        if (wet(x, z) < 0.16) return DUST;
        return hi > 12 && hi < 60 && s > 0.6 && patch < -0.45 ? EARTH : GRASS;
    }

    /** Is there a gorge or a single rock within so many blocks? */
    boolean steep(double x, double z, int near) {
        for (Gorge o : gorges) if (Math.hypot(x - o.x, z - o.z) < 1.4 * o.half + near) return true;
        for (Crag k : crags) if (Math.abs(x - k.x) < 1.2 * k.rx + near && Math.abs(z - k.z) < 1.2 * k.rz + near) return true;
        return false;
    }

    /** How much of the generator's own ups and downs may stay: none in the bed of a river, on its banks and at the shore. */
    double loose(double x, double z) {
        double c = coast(x, z);
        return c < 0 ? ease((-c - 12) / 40) : 0.7 * ease((c - 4) / 40) * ease((river(x, z) - 6) / 45) * Math.min(1, rough(x, z));
    }

    /** 1 = the ground is exactly what the formula says (walls of gorges, single rocks), 0 = the generator has its own way. */
    double carved(double x, double z) {
        double w = ease(2.2 * wall(x, z));
        for (Crag k : crags) if (Math.abs(x - k.x) < k.rx * 1.35 && Math.abs(z - k.z) < k.rz * 1.35) w = Math.max(w, ease((1.32 - k.at(x, z)) / 0.18));
        return w;
    }

    /** 1 = in a gorge the banks rise like walls, 0 = elsewhere they are gentle. */
    private double wall(double x, double z) {
        double g = 0;
        for (Gorge o : gorges) if (Math.abs(x - o.x) < 1.4 * o.half && Math.abs(z - o.z) < 1.4 * o.half) g = Math.max(g, ease(1.35 - Math.hypot(x - o.x, z - o.z) / o.half));
        return g;
    }

    /** Height of a single rock at a column. */
    private static double rock(Crag k, double x, double z, double land, boolean fine) {
        double a = Math.atan2((z - k.z) / k.rz, (x - k.x) / k.rx), t = k.at(x, z) / (1 + 0.15 * fbm(Math.cos(a) * 1.6 + k.x, Math.sin(a) * 1.6 + k.z, 3, 131));
        if (t >= 1) return land;
        double rough = fbm(x / 26, z / 26, 3, 137);
        if (fine) {
            double size = Math.min(k.rx, k.rz), turn = size / 26;                // buttresses and clefts, the same width on a large rock and on a small one
            t += Math.min(1, 6 * (1 - t)) * (crack(Math.cos(a) * turn + k.x, Math.sin(a) * turn + k.z, 269) * Math.min(0.16, 5 / size) - 3.2 / size * fbm(x / 11, z / 11, 2, 271));
            if (t >= 1) return land;
            double y = shape(k, x, z, land, a, Math.max(0, t), rough), much = k.kind.equals("mountain") ? 0.75 * Math.min(1, Math.max(0, y - SEA - 14) / 30) : Math.min(1, Math.max(0, y - SEA - 2) / 6);
            return Math.max(land, strata(y, SEA + 2, k.kind.equals("tower") ? 19 : 29, x, z, 0.75 * much * ease((t - 0.12) / 0.2)));
        }
        return shape(k, x, z, land, a, t, rough);
    }

    private static double shape(Crag k, double x, double z, double land, double a, double t, double rough) {
        return switch (k.kind) {
            case "tower" -> Math.max(land, SEA) + k.height * (0.93 * ease((1 - t) / 0.36) + 0.07 * (1 - t)) * (1 + 0.05 * rough) + 1.4 * rough;                     // walls and a flat top
            case "rock" -> SEA + 1 + k.height * (0.58 * ease((1 - t) / 0.42) + 0.42 * Math.pow(1 - t, 0.9)) * (1 + 0.10 * rough) + 2 * fbm(x / 9, z / 9, 2, 139);
            default -> {                                                       // ridges run down from the summit, with ravines between them
                double ridge = 1 - Math.min(1, Math.abs(fbm(Math.cos(a) * 2.2 + k.z, Math.sin(a) * 2.2 + t * 1.2, 3, 149)) * 2.6), up = Math.pow(1 - t, 1.35);
                yield land * (1 - Math.min(1, 2 * up)) + (SEA + 3) * Math.min(1, 2 * up) + k.height * up * (0.80 + 0.20 * ridge) + 7 * rough * Math.min(1, 3 * (1 - t)) * Math.min(1, 3 * up);
            }
        };
    }

    /** Depth of the crater below its rim, and of the lava below that. */
    static final int CRATER = 24, LAVA = 15;

    /** The mean height of a crater's rim. */
    static double rim(Volcano v) { return SEA + 2 + v.height * profile(v.crater / (double) v.radius); }

    /** Height of a flank: gentle at the foot, steeper and steeper towards the top. */
    private static double profile(double t) { return Math.pow(Math.max(0, 1 - t), 1.75); }

    /** A volcano on the {@code land}: hollow flanks with gullies running down them, a jagged rim, and a crater with room for a lake of lava. */
    private static double cone(Volcano v, double x, double z, double land) {
        double dx = x - v.x, dz = z - v.z, d = Math.hypot(dx, dz), a = Math.atan2(dz, dx) + 0.3 * fbm(x / 95, z / 95, 3, 69);
        double t = d / v.radius / (1 + 0.12 * fbm(Math.cos(a) * 1.3 + v.x, Math.sin(a) * 1.3 + v.z, 2, 71));                   // no perfect circle
        if (t >= 1) return land;
        double gully = 1 - Math.min(1, Math.abs(fbm(Math.cos(a) * 3.4 + v.z, Math.sin(a) * 3.4 + t * 1.4, 3, 73)) * 3.2);       // much the same all the way down
        double up = profile(t), y = land * (1 - up) + (SEA + 2) * up + v.height * up - gully * 11 * Math.min(1, t * 3) * Math.min(1, (1 - t) * 1.8) + 2.6 * fbm(x / 23, z / 23, 2, 79) * Math.min(1, 3 * (1 - t));
        double edge = v.crater * (1 + 0.16 * fbm(Math.cos(a) * 1.6 + 7, Math.sin(a) * 1.6, 2, 83)), top = rim(v) + 5 * fbm(Math.cos(a) * 1.9, Math.sin(a) * 1.9 + 3, 2, 89);
        if (d < edge + 5) y = Math.min(Math.max(y, top - 1), top);                                                             // the rim
        if (d < edge) y = top - (CRATER + 4) * ease((edge - d) / (0.55 * edge));                                               // walls, then a floor
        return y;
    }

    private static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------------ what decides the biomes (values as in the vanilla world)

    /** From the deep sea (-1) to far inland (1). */
    public double continent(double x, double z) {
        double c = coast(x, z);
        if (c < -20) return Math.max(-0.95, -0.24 - (-c - 20) / 1100.0 * 0.95);
        if (c < 16) return -0.15;
        return Math.min(0.75, -0.09 + (c - 16) / 1000);
    }

    /** From peaks (-1) to lowlands (1). */
    public double erosion(double x, double z) {
        double hi = high(x, z);
        for (Volcano v : volcanoes) if (Math.hypot(x - v.x, z - v.z) < v.radius * 0.6) return -0.5;
        double e = hi > 60 ? -0.42 - (hi - 60) / 90 * 0.5 : 0.24 - hi / 60 * 0.5;
        return Math.max(-0.95, e) + (hi > 60 ? 0 : 0.12 * fbm(x / 260, z / 260, 2, 53));
    }

    /** Rivers at 0, peaks at 2/3, the sign chooses between two kinds of a biome. */
    public double weird(double x, double z) {
        if (coast(x, z) > -10 && river(x, z) < 1.5) return 0;
        double hi = high(x, z), kind = fbm(x / 420, z / 420, 2, 59);
        double w = hi > 95 ? 0.66 : hi > 45 ? 0.52 : 0.46;
        return kind > 0.12 ? w : -w;
    }

    private static final double[] WARM = {0, 0.15, 0.3, 0.45, 0.6, 0.7, 0.8, 1}, HEAT = {-0.4, -0.27, -0.04, 0.24, 0.4, 0.5, 0.72, 0.95};

    /** From snow (-1) to desert (1). */
    public double temperature(double x, double z) {
        double t = warm(x, z), hi = high(x, z), v = HEAT[HEAT.length - 1];
        for (int i = 1; i < WARM.length; i++) if (t <= WARM[i]) { v = HEAT[i - 1] + (HEAT[i] - HEAT[i - 1]) * Math.max(0, t - WARM[i - 1]) / (WARM[i] - WARM[i - 1]); break; }
        return Math.max(-1, v + 0.05 * fbm(x / 300, z / 300, 2, 61) - Math.max(0, hi - 65) * 0.008);
    }

    /** From desert (-1) to jungle (1). */
    public double humidity(double x, double z) { return Math.max(-1, Math.min(1, (wet(x, z) - 0.5) * 1.75 + 0.2 * fbm(x / 340, z / 340, 3, 67))); }

    /** How closely the ground keeps to the drawn height: high for towns, so that their land is level. */
    public double firm(double x, double z) {
        for (Volcano v : volcanoes) if (Math.hypot(x - v.x, z - v.z) < v.radius) return 13;                  // the shape of a crater is not left to chance
        if (crag(x, z) != null) return 13;
        return 6.2 + 11 * Math.max(1 - rough(x, z), 0.7 * wall(x, z));
    }

    // ------------------------------------------------------------------ noise

    /** About -1..1. */
    static double fbm(double x, double z, int octaves, int seed) {
        double sum = 0, amp = 1, all = 0;
        for (int o = 0; o < octaves; o++) {
            sum += amp * gradient(x, z, seed + 101 * o);
            all += amp;
            amp *= 0.5;
            x = x * 2.03 + 17.3;
            z = z * 2.03 - 9.1;
        }
        return 1.7 * sum / all;
    }

    private static double gradient(double x, double z, int seed) {
        int i = (int) Math.floor(x), k = (int) Math.floor(z);
        double a = x - i, b = z - k, u = a * a * a * (a * (a * 6 - 15) + 10), v = b * b * b * (b * (b * 6 - 15) + 10);
        double top = slope(i, k, seed, a, b) * (1 - u) + slope(i + 1, k, seed, a - 1, b) * u, low = slope(i, k + 1, seed, a, b - 1) * (1 - u) + slope(i + 1, k + 1, seed, a - 1, b - 1) * u;
        return top * (1 - v) + low * v;
    }

    private static double slope(int i, int k, int seed, double a, double b) {
        int n = i * 374761393 + k * 668265263 + seed * 1274126177;
        n = (n ^ n >>> 13) * 1103515245;
        double t = ((n ^ n >>> 16) & 0xFFFF) * (Math.PI * 2 / 65536);
        return Math.cos(t) * a + Math.sin(t) * b;
    }
}
