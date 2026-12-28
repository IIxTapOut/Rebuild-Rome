package io.github.iixtapout.rebuildrome.mare;
import com.google.gson.JsonParser; import java.io.*; import java.awt.image.BufferedImage; import javax.imageio.ImageIO;
/** Relief out.png x z [x z ...] : the ground from above, one block = 3 pixels, every step up lit, every step down dark; prints how restless it is. */
public final class Relief {
    public static void main(String[] a) throws Exception {
        String dir = "/data/rebuildrome/rebuildrome/mare/";
        var places = JsonParser.parseReader(new InputStreamReader(Relief.class.getResourceAsStream(dir + "places.json"))).getAsJsonObject();
        MareMap m = MareMap.of(f -> Relief.class.getResourceAsStream(dir + f), places);
        int n = 200, k = 3, c = (a.length - 1) / 2; BufferedImage im = new BufferedImage((n * k + 8) * Math.min(3,c), (n * k + 8) * ((c + 2) / 3), 1);
        for (int q = 0; q < c; q++) {
            int X = Integer.parseInt(a[1 + 2 * q]), Z = Integer.parseInt(a[2 + 2 * q]); int[][] h = new int[n + 2][n + 2]; long t0=System.nanoTime();
            for (int i = 0; i < n + 2; i++) for (int j = 0; j < n + 2; j++) h[i][j] = (int) Math.floor(m.ground(X - n / 2 + i + 0.5, Z - n / 2 + j + 0.5));
            long t1=System.nanoTime(); int step = 0, single = 0, lo = 999, hi = 0;
            for (int i = 1; i <= n; i++) for (int j = 1; j <= n; j++) { int y = h[i][j]; lo = Math.min(lo, y); hi = Math.max(hi, y);
                if (h[i - 1][j] != y) step++;
                int up = 0, dn = 0; for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int o = h[i + d[0]][j + d[1]]; if (o > y) up++; if (o < y) dn++; } if (up >= 3 || dn >= 3) single++; }
            for (int i = 1; i <= n; i++) for (int j = 1; j <= n; j++) { int y = h[i][j], l = 150 + 34 * Math.max(-3, Math.min(3, y - h[i - 1][j])) + 22 * Math.max(-3, Math.min(3, y - h[i][j - 1])); l += (y - lo) * 40 / Math.max(8, hi - lo) - 20; l = Math.max(0, Math.min(255, l));
                for (int u = 0; u < k; u++) for (int v = 0; v < k; v++) im.setRGB((q % 3) * (n * k + 8) + (i - 1) * k + u, (q / 3) * (n * k + 8) + (j - 1) * k + v, l << 16 | l << 8 | l * 3 / 4); }
            System.out.printf("%6d %6d  Höhe %d..%d  Stufen %.0f%%  einzelne Löcher/Höcker %.1f%%  %.1f µs je Säule%n", X, Z, lo, hi, 100.0 * step / n / n, 100.0 * single / n / n, (t1 - t0) / 1e3 / n / n);
        }
        ImageIO.write(im, "png", new File(a[0]));
    }
}
