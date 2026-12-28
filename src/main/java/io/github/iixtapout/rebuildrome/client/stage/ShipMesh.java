package io.github.iixtapout.rebuildrome.client.stage;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** The model of a ship as tools/ships/shipyard.py has written it: quads with their light worked in, in parts that move on their own. Read once, then only drawn. */
final class ShipMesh {
    /** still, sail, furled sail, oar, rudder, flag, ropes of the set sail. */
    static final int STILL = 0, SAIL = 1, FURL = 2, OAR = 3, RUDDER = 4, FLAG = 5, SHEET = 7;
    /** Floats of a corner: x y z u v light. */
    static final int CORNER = 6;

    /** @param v corners, four to a quad, large quads first; {@code n} normals; {@code far} = so many quads are still to be seen from afar */
    record Part(String name, int kind, boolean rig, float px, float py, float pz, float extra, float[] v, float[] n, int quads, int far) {}

    final float length, beam;
    final List<Part> parts;

    private ShipMesh(float length, float beam, List<Part> parts) { this.length = length; this.beam = beam; this.parts = parts; }

    private static final Map<String, ShipMesh> KNOWN = new HashMap<>();

    static ShipMesh of(String name) { return KNOWN.computeIfAbsent(name, ShipMesh::read); }

    private static ShipMesh read(String name) {
        ResourceLocation at = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "ships/" + name + ".ship");
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Minecraft.getInstance().getResourceManager().open(at)), 1 << 16))) {
            if (in.readInt() != 0x52525331) throw new IOException("not a ship");
            float l = in.readFloat(), b = in.readFloat();
            int seats = in.readUnsignedShort();
            in.skipNBytes(16L * seats);
            int parts = in.readUnsignedShort();
            List<Part> out = new ArrayList<>();
            for (int k = 0; k < parts; k++) {
                String part = new String(in.readNBytes(in.readUnsignedByte()), java.nio.charset.StandardCharsets.UTF_8);
                int kind = in.readUnsignedByte();
                boolean rig = in.readUnsignedByte() == 1;
                float px = in.readFloat(), py = in.readFloat(), pz = in.readFloat(), extra = in.readFloat();
                int n = in.readInt();
                float[][] q = new float[n][4 * CORNER];
                float[] size = new float[n];
                for (int i = 0; i < n; i++) {
                    for (int c = 0; c < 4; c++) {
                        int o = c * CORNER;
                        q[i][o] = in.readFloat(); q[i][o + 1] = in.readFloat(); q[i][o + 2] = in.readFloat();
                        q[i][o + 3] = in.readUnsignedShort() / 65535f; q[i][o + 4] = in.readUnsignedShort() / 65535f; q[i][o + 5] = in.readUnsignedByte() / 255f;
                    }
                    size[i] = area(q[i]);
                }
                Integer[] order = new Integer[n];
                for (int i = 0; i < n; i++) order[i] = i;
                java.util.Arrays.sort(order, (x, y) -> Float.compare(size[y], size[x]));
                float[] v = new float[n * 4 * CORNER], nor = new float[n * 3];
                int far = 0;
                for (int i = 0; i < n; i++) {
                    float[] s = q[order[i]];
                    System.arraycopy(s, 0, v, i * 4 * CORNER, s.length);
                    normal(s, nor, i * 3);
                    if (size[order[i]] > 0.14f) far++;
                }
                out.add(new Part(part, kind, rig, px, py, pz, extra, v, nor, n, far));
            }
            return new ShipMesh(l, b, List.copyOf(out));
        } catch (IOException e) {
            RebuildRome.LOGGER.error("[Ships] no model of {}: {}", name, e.toString());
            return new ShipMesh(8, 3, List.of());
        }
    }

    private static void normal(float[] q, float[] out, int at) {
        int a = 0, b = CORNER, c = 2 * CORNER, d = 3 * CORNER;
        float ux = q[c] - q[a], uy = q[c + 1] - q[a + 1], uz = q[c + 2] - q[a + 2], vx = q[d] - q[b], vy = q[d + 1] - q[b + 1], vz = q[d + 2] - q[b + 2];
        float x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx, l = (float) Math.sqrt(x * x + y * y + z * z) + 1e-9f;
        out[at] = x / l; out[at + 1] = y / l; out[at + 2] = z / l;
    }

    private static float area(float[] q) {
        int a = 0, b = CORNER, c = 2 * CORNER, d = 3 * CORNER;
        float ux = q[c] - q[a], uy = q[c + 1] - q[a + 1], uz = q[c + 2] - q[a + 2], vx = q[d] - q[b], vy = q[d + 1] - q[b + 1], vz = q[d + 2] - q[b + 2];
        float x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx;
        return (float) Math.sqrt(x * x + y * y + z * z) / 2;
    }
}
