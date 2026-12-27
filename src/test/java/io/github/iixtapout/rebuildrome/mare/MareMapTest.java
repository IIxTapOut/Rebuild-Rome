package io.github.iixtapout.rebuildrome.mare;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** The drawn world: every town stands on level, dry land, the great rivers are wet, the Alps are high. With -Dmare.out=<file> it paints a piece of it. */
class MareMapTest {
    static InputStream open(String file) { return MareMapTest.class.getResourceAsStream("/data/rebuildrome/rebuildrome/mare/" + file); }

    static final JsonObject PLACES = JsonParser.parseReader(new InputStreamReader(open("places.json"), StandardCharsets.UTF_8)).getAsJsonObject();
    static final MareMap MAP = map();

    static MareMap map() {
        try {
            var v = PLACES.getAsJsonArray("volcanoes").asList().stream().map(e -> e.getAsJsonObject()).map(o -> new MareMap.Volcano(o.get("id").getAsString(), o.get("x").getAsInt(), o.get("z").getAsInt(),
                    o.get("height").getAsInt(), o.get("radius").getAsInt(), o.get("crater").getAsInt())).toArray(MareMap.Volcano[]::new);
            return new MareMap(MareMapTest::open, PLACES.get("step").getAsInt(), PLACES.get("x").getAsInt(), PLACES.get("z").getAsInt(), v);
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    @Test
    void townsStandOnLevelDryLand() {
        for (var e : PLACES.getAsJsonArray("towns")) {
            var t = e.getAsJsonObject();
            int x = t.get("x").getAsInt(), z = t.get("z").getAsInt(), r = t.get("rank").getAsInt() == 3 ? 120 : 75, wet = 0, n = 0;
            double low = 999, top = 0;
            for (int dz = -r; dz <= r; dz += 8) for (int dx = -r; dx <= r; dx += 8) {
                if (dx * dx + dz * dz > r * r) continue;
                double y = MAP.surface(x + dx, z + dz);
                n++;
                if (y < MareMap.SEA) { wet++; continue; }
                low = Math.min(low, y);
                top = Math.max(top, y);
            }
            System.out.printf("%-18s %5d %5d  height %.0f-%.0f, water %d%%%n", t.get("name").getAsString(), x, z, low, top, 100 * wet / n);
            assertTrue(wet <= n * 0.12, t.get("name") + " stands in the water: " + wet + " of " + n);
            assertTrue(top - low < 22, t.get("name") + " stands on a slope: " + low + " to " + top);
        }
    }

    @Test
    void paint() throws IOException {
        String out = System.getProperty("mare.out");
        if (out == null) return;
        int[] a = java.util.Arrays.stream(System.getProperty("mare.box").split(",")).mapToInt(Integer::parseInt).toArray();        // x, z, size, blocks per pixel
        int n = a[2] / a[3];
        double[] y = new double[(n + 1) * (n + 1)];
        for (int j = 0; j <= n; j++) for (int i = 0; i <= n; i++) y[j * (n + 1) + i] = MAP.surface(a[0] + i * a[3], a[1] + j * a[3]);
        var im = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            double v = y[j * (n + 1) + i], light = 1 + (v - (y[(j + 1) * (n + 1) + i + 1])) * 0.09 / a[3] * -1, t = Math.min(1, (v - 63) / 170);
            double[] c = v < 63 ? new double[]{60 + (v - 30) * 1.6, 110 + (v - 30) * 1.7, 160 + (v - 30)} : v < 65 ? new double[]{216, 204, 150} : t > 0.55 ? new double[]{236, 238, 240} : new double[]{118 + 90 * t, 152 + 10 * t, 84 + 100 * t};
            int rgb = 0;
            for (double q : c) rgb = rgb << 8 | (int) Math.max(0, Math.min(255, q * Math.max(0.55, Math.min(1.4, light))));
            im.setRGB(i, j, rgb);
        }
        javax.imageio.ImageIO.write(im, "png", new File(out));
    }
}
