package io.github.iixtapout.rebuildrome.mare;

import com.google.gson.JsonParser;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

/** Writes the height of the drawn land every four blocks for seaways.py (it starts this program itself). Argument: the file. */
public final class Depth {
    public static void main(String[] a) throws Exception {
        String dir = "/data/rebuildrome/rebuildrome/mare/";
        var places = JsonParser.parseReader(new InputStreamReader(Depth.class.getResourceAsStream(dir + "places.json"))).getAsJsonObject();
        MareMap m = MareMap.of(f -> Depth.class.getResourceAsStream(dir + f), places);
        int s = 4, w = (m.maxX() - m.minX()) / s, h = (m.maxZ() - m.minZ()) / s;
        float[] y = new float[w * h], r = new float[w * h];
        java.util.stream.IntStream.range(0, h).parallel().forEach(j -> {
            for (int i = 0; i < w; i++) {
                double x = m.minX() + i * s + s / 2.0, z = m.minZ() + j * s + s / 2.0;
                y[j * w + i] = (float) m.ground(x, z);
                r[j * w + i] = (float) (m.coast(x, z) < 0 ? 1000 + m.coast(x, z) : m.river(x, z));
            }
        });
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(a[0]), 1 << 20))) {
            for (int v : new int[]{w, h, s, m.minX(), m.minZ()}) out.writeInt(v);
            for (float v : y) out.writeFloat(v);
            for (float v : r) out.writeFloat(v);
        }
    }
}
