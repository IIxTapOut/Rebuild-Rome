package io.github.iixtapout.rebuildrome.mare;
import com.google.gson.JsonParser;
import java.io.*; import java.util.*;
public final class Paint {
    public static void main(String[] a) throws Exception {
        String dir = "/data/rebuildrome/rebuildrome/mare/";
        var places = JsonParser.parseReader(new InputStreamReader(Paint.class.getResourceAsStream(dir + "places.json"))).getAsJsonObject();
        MareMap m = MareMap.of(f -> Paint.class.getResourceAsStream(dir + f), places); MareClimate c = new MareClimate(m);
        int s = 16, w = (m.maxX() - m.minX()) / s, h = (m.maxZ() - m.minZ()) / s;
        List<String> names = new ArrayList<>(MareClimate.BIOMES.keySet());
        byte[] b = new byte[w * h]; float[] y = new float[w * h], r = new float[w * h], co = new float[w*h], sl=new float[w*h];
        java.util.stream.IntStream.range(0, h).parallel().forEach(j -> { for (int i = 0; i < w; i++) {
            double x = m.minX() + i * s + 8, z = m.minZ() + j * s + 8; int k = j * w + i;
            b[k] = (byte) names.indexOf(c.surface(x, z)); y[k] = (float) m.surface(x, z); r[k] = (float) m.river(x, z); co[k] = (float) m.coast(x, z);
            sl[k]=(float)Math.hypot(m.surface(x+8,z)-m.surface(x-8,z), m.surface(x,z+8)-m.surface(x,z-8));
        } });
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream("/tmp/leer/map.bin")))) {
            for (int v : new int[]{w, h, s, m.minX(), m.minZ()}) o.writeInt(v); o.write(b); for (float[] f : new float[][]{y, r, co, sl}) for (float v : f) o.writeFloat(v); }
        try (PrintWriter p = new PrintWriter("/tmp/leer/names.txt")) { names.forEach(p::println); }
    }
}
