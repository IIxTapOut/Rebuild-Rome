package io.github.iixtapout.rebuildrome.client.stage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.rome.stage.Audience;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Draws everybody on the seats of a building. The seats are the stairs of its blueprint that look towards the arena. Near ones get arms and
 * sides, far ones only what one sees of them; who is out of sight is left out. Texture: tools/audience.py.
 */
public class AudienceRenderer extends EntityRenderer<Audience> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/stage/audience.png");
    private static final int WHO = 32;
    private static final float K = 0.94f / 16;
    /** Colours of the stables: white, red, blue, green. */
    private static final int[] STABLES = {0xFFF2EEE2, 0xFFC23A2C, 0xFF3E6FB4, 0xFF4C9A48};

    /** Seats of one blueprint around its anchor, not yet turned. */
    private static final class Seats {
        final int n;
        final float[] x, y, z, sin, cos, angle, rank;
        final byte[] who, team;
        final int[] light;
        long lit;
        int next;
        /** They stand about in the open; how high the ground is under them is only known once it has been loaded (NaN: not yet, or no room there). */
        boolean open;
        float[] near;

        Seats(List<float[]> l, int size) {
            n = l.size();
            x = new float[n]; y = new float[n]; z = new float[n]; sin = new float[n]; cos = new float[n]; angle = new float[n]; rank = new float[n];
            who = new byte[n]; team = new byte[n]; light = new int[n];
            Random r = new Random(size);
            // friends sit together: how early a seat is taken goes by neighbourhood as well
            for (int i = 0; i < n; i++) {
                float[] s = l.get(i);
                x[i] = s[0]; y[i] = s[1]; z[i] = s[2]; sin[i] = Mth.sin(s[3]); cos[i] = Mth.cos(s[3]); angle[i] = s[4];
                double hood = 0.5 + 0.5 * Math.sin(s[0] * 0.31 + s[1] * 0.9) * Math.cos(s[2] * 0.27 - s[1] * 0.5);
                rank[i] = (float) (0.55 * r.nextDouble() + 0.30 * hood + 0.15 * Math.min(1, s[1] / 24));
                who[i] = (byte) r.nextInt(WHO);
                team[i] = (byte) (r.nextInt(5) == 0 ? r.nextInt(4) : Math.floorMod((int) Math.floor(s[4] / Mth.TWO_PI * 12), 4));
                light[i] = 0xF000F0;
            }
        }
    }

    private static final Map<String, Seats> SEATS = new HashMap<>();

    public AudienceRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public ResourceLocation getTextureLocation(Audience a) { return TEXTURE; }

    /** People in rows, see {@link Audience#of(net.minecraft.server.level.ServerLevel, List, Vec3)}. */
    private static Seats rows(String path) {
        List<float[]> out = new ArrayList<>();
        Random r = new Random(path.hashCode());
        for (String row : path.substring(1).split(";")) {
            String[] w = row.split(" ");
            float[] v = new float[7];
            for (int i = 0; i < 7; i++) v[i] = Float.parseFloat(w[i]);
            double far = Math.hypot(v[3] - v[0], v[4] - v[2]);
            int n = (int) Math.max(1, Math.floor(far / v[5]));
            for (int i = 0; i < n; i++) {
                double t = (i + 0.5 + (r.nextDouble() - 0.5) * 0.5) / n, off = (r.nextDouble() - 0.5) * 0.45, dx = far < 0.1 ? 0 : (v[3] - v[0]) / far, dz = far < 0.1 ? 0 : (v[4] - v[2]) / far;
                out.add(new float[]{(float) (v[0] + (v[3] - v[0]) * t - dz * off), v[1], (float) (v[2] + (v[4] - v[2]) * t + dx * off), (float) Math.toRadians(v[6] + (r.nextDouble() - 0.5) * 36), (float) (t * Mth.TWO_PI)});
            }
        }
        Seats s = new Seats(out, 7);
        s.open = true;
        s.near = s.y.clone();
        java.util.Arrays.fill(s.y, Float.NaN);
        return s;
    }

    /** Ground for somebody who wants to stand there: a free place at most two blocks higher or lower than expected; the result is the seat below him. */
    private static float ground(net.minecraft.world.level.Level level, BlockPos.MutableBlockPos at, double x, float near, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) return Float.NaN;
        for (int y = Mth.floor(near) + 1; y >= Mth.floor(near) - 3; y--) {
            var shape = level.getBlockState(at.set(bx, y, bz)).getCollisionShape(level, at);
            if (shape.isEmpty()) continue;
            double top = shape.max(net.minecraft.core.Direction.Axis.Y);
            if (y == Mth.floor(near) + 1 || top > 1) return Float.NaN;
            for (int k = 1; k < 3; k++) if (!level.getBlockState(at.set(bx, y + k, bz)).getCollisionShape(level, at).isEmpty()) return Float.NaN;
            return (float) (y + top - 0.5);
        }
        return Float.NaN;
    }

    private static Seats seats(String path) {
        if (path.startsWith("@")) return SEATS.computeIfAbsent(path, AudienceRenderer::rows);
        return SEATS.computeIfAbsent(path, p -> {
            Blueprint b = BlueprintLocator.load(p + ".blueprint").orElse(null);
            List<float[]> out = new ArrayList<>();
            if (b == null) return new Seats(out, 0);
            int n = b.palette().size();
            int[] face = new int[n];                                     // 1-4: a step to sit on, the side its back is on; -1 air
            for (int i = 0; i < n; i++) {
                CompoundTag t = b.palette().get(i), q = t.getCompound("Properties");
                String id = t.getString("Name");
                if (id.endsWith(":air") || id.endsWith(":light")) face[i] = -1;
                else if (id.endsWith("_stairs") && !id.contains("andesite") && q.getString("half").equals("bottom"))
                    face[i] = switch (q.getString("facing")) { case "north" -> 1; case "east" -> 2; case "south" -> 3; case "west" -> 4; default -> 0; };
            }
            double m = Math.min(b.sizeX(), b.sizeZ()) / 2.0;
            // the arena lies behind the front (south); long buildings have a line instead of a middle
            double front = b.sizeX() > b.sizeZ() * 1.5 ? b.sizeZ() / 2.0 : b.sizeZ() / 2.0 - (b.sizeZ() - b.sizeX() * 0.83) / 2.0;
            for (int y = 4; y < b.sizeY() - 3; y++) for (int z = 0; z < b.sizeZ(); z++) for (int x = 0; x < b.sizeX(); x++) {
                int f = face[b.paletteIndex(x, y, z)];
                if (f <= 0 || face[b.paletteIndex(x, y + 1, z)] >= 0 || face[b.paletteIndex(x, y + 2, z)] >= 0) continue;
                double fx = f == 2 ? -1 : f == 4 ? 1 : 0, fz = f == 1 ? 1 : f == 3 ? -1 : 0;                 // he looks away from the back
                double tx = Mth.clamp(x + 0.5, m, b.sizeX() - m) - x - 0.5, tz = front - z - 0.5;
                if (fx * tx + fz * tz <= 0) continue;
                double want = Math.atan2(-tx, tz), seat = Math.atan2(-fx, fz), off = Mth.clamp(Math.IEEEremainder(want - seat, Math.PI * 2), -0.75, 0.75);
                out.add(new float[]{x - b.anchor()[0], y - b.anchor()[1], z - b.anchor()[2], (float) (seat + off * 0.8), (float) Math.atan2(z + 0.5 - front, x + 0.5 - b.sizeX() / 2.0)});
            }
            return new Seats(out, b.sizeX());
        });
    }

    @Override
    public boolean shouldRender(Audience a, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return a.shown > 0.005f; }

    @Override
    public void render(Audience a, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Seats s = seats(a.path());
        if (s.n == 0 || a.shown <= 0) return;
        float turn = a.turns() * Mth.HALF_PI, ts = Mth.sin(turn), tc = Mth.cos(turn);
        Vec3 c = entityRenderDispatcher.camera.getPosition();
        // the camera as the blueprint sees it
        double wx = c.x - a.getX(), wz = c.z - a.getZ();
        float cx = (float) (wx * tc + wz * ts), cz = (float) (-wx * ts + wz * tc), cy = (float) (c.y - a.base());
        Vector3f v = entityRenderDispatcher.camera.getLookVector();
        float vx = v.x * tc + v.z * ts, vz = -v.x * ts + v.z * tc, vy = v.y;
        relight(a, s, ts, tc);
        pose.pushPose();
        pose.translate(0, (s.open ? 0 : a.base()) - a.getY(), 0);
        pose.mulPose(Axis.YP.rotation(-turn));
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose p = pose.last();
        float time = a.level().getGameTime() % 100000 + partial, since = a.since + partial;
        for (int i = 0; i < s.n; i++) {
            if (s.rank[i] > a.shown || Float.isNaN(s.y[i])) continue;
            float dx = s.x[i] - cx, dy = s.y[i] + 1 - (s.open ? (float) c.y : cy), dz = s.z[i] - cz, d2 = dx * dx + dy * dy + dz * dz;
            float along = dx * vx + dy * vy + dz * vz;
            if (s.open && d2 > 120 * 120) continue;
            if (along < 0 ? d2 > 9 : d2 > 100 && along * along < d2 * 0.12f) continue;
            person(out, p, a, s, i, d2 < 40 * 40, time, since);
        }
        pose.popPose();
    }

    /** Some of the seats per frame. */
    private void relight(Audience a, Seats s, float ts, float tc) {
        if (s.n == 0) return;
        int n = s.lit == a.getId() ? 24 : s.n;
        s.lit = a.getId();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int k = 0; k < n; k++) {
            int i = s.next = (s.next + 1) % s.n;
            if (s.open && Float.isNaN(s.y[i])) {
                s.y[i] = ground(a.level(), at, a.getX() + s.x[i], s.near[i], a.getZ() + s.z[i]);
                if (Float.isNaN(s.y[i])) continue;
            }
            at.set(a.getX() + s.x[i] * tc - s.z[i] * ts, (s.open ? 0 : a.base()) + s.y[i] + 1, a.getZ() + s.x[i] * ts + s.z[i] * tc);
            s.light[i] = LevelRenderer.getLightColor(a.level(), at);
        }
    }

    /** 0 = sits, 1 = stands. */
    private static float up(Audience.Mood m, float angle, float seed, float time, float since) {
        float r = seed * 7.13f % 1;
        switch (m) {
            case CHEER, ROAR -> {
                if (r > (m == Audience.Mood.ROAR ? 0.93f : 0.6f)) return 0;
                return Mth.clamp((since - seed * 14) / 5, 0, 1);
            }
            case WAVE -> {                                               // runs round the seats once in five seconds
                float phase = Mth.positiveModulo(angle / Mth.TWO_PI - since / 100f, 1);
                return Mth.clamp(1 - Math.abs(phase - 0.5f) * 11, 0, 1);
            }
            case GASP -> { return r < 0.35f ? Mth.clamp((since - seed * 4) / 3, 0, 1) * Mth.clamp((50 - since) / 10, 0, 1) : 0; }
            default -> { return r < 0.05f && Mth.sin(time * 0.011f + seed * 40) > 0.55f ? 1 : 0; }
        }
    }

    private void person(VertexConsumer out, PoseStack.Pose p, Audience a, Seats s, int i, boolean near, float time, float since) {
        float seed = s.rank[i] * 13.7f % 1;
        Audience.Mood mood = a.mood();
        float rise = up(mood, s.angle[i], seed, time, since), up = s.open ? 1 : rise;
        boolean moved = mood != Audience.Mood.CALM && mood != Audience.Mood.GASP;
        float hop = moved && rise > 0.9f && mood != Audience.Mood.WAVE ? Math.abs(Mth.sin(time * 0.42f + seed * 9)) * 0.14f : 0;
        float sn = s.sin[i], cs = s.cos[i];                              // looks to (-sn, cs), his right hand is at (-cs, -sn)
        float x = s.x[i], z = s.z[i], floor = s.y[i] + 0.5f;
        float hip = floor + 0.05f + up * (12 * K - 0.05f) + hop, neck = hip + 12 * K, back = 0.04f * (1 - up);
        int light = s.light[i], tile = s.who[i];
        float u0 = tile % 4 * 64 / 256f, v0 = tile / 4 * 32 / 256f;
        float half = 4 * K, deep = 2 * K, sway = Mth.sin(time * 0.05f + seed * 20) * 0.012f;
        x += sn * back;
        z -= cs * back;
        // head, a little larger than life so that far people do not look like posts
        float hx = x + cs * sway, hz = z + sn * sway, h = 4 * K;
        side(out, p, hx, hz, sn, cs, h, h, neck, neck + 8 * K, u0, v0, 0, 0, 8, 8, light, near);
        // body
        front(out, p, x, z, sn, cs, near ? half : half + 3 * K, deep, hip, neck, u0, v0 + 8 / 256f, 8, 12, light);
        if (near) back(out, p, x, z, sn, cs, half, deep, hip, neck, u0 + 8 / 256f, v0 + 8 / 256f, 8, 12, light);
        // legs: across the seat, or straight down
        float knee = 9 * K * (1 - up);
        if (up < 1) {
            top(out, p, x, z, sn, cs, half, deep, deep + knee, hip + 3.5f * K, u0 + 28 / 256f, v0 + 8 / 256f, 8, 12, light);
            front(out, p, x - sn * knee, z + cs * knee, sn, cs, half, deep, hip + 3.5f * K - Math.min(12 * K, 0.5f), hip + 3.5f * K, u0 + 36 / 256f, v0 + 8 / 256f, 8, 12, light);
        }
        if (up > 0.05f) {
            front(out, p, x, z, sn, cs, half, deep, floor + hop, hip, u0 + 28 / 256f, v0 + 8 / 256f, 8, 12, light);
            if (near) back(out, p, x, z, sn, cs, half, deep, floor + hop, hip, u0 + 28 / 256f, v0 + 8 / 256f, 8, 12, light);
        }
        boolean arms = moved && rise > 0.5f || !moved && rise > 0.9f && seed > 0.5f;
        if (near || arms) for (int q = -1; q <= 1; q += 2) {
            float w = 2 * K, off = (half + w) * q, y0 = arms ? neck - 3 * K : neck - 12 * K, lean = arms ? Mth.sin(time * 0.35f + seed * 11 + q) * 0.05f : 0;
            float ax = x - cs * off, az = z - sn * off;
            front(out, p, ax - cs * lean, az - sn * lean, sn, cs, w, deep, y0, y0 + 12 * K, u0 + 16 / 256f, v0 + (arms ? 20 : 8) / 256f, 4, arms ? -12 : 12, light);
            if (near) flank(out, p, ax, az, sn, cs, w * q, deep, y0, y0 + 12 * K, u0 + 20 / 256f, v0 + 8 / 256f, 4, 12, light);
        }
        // a cloth in the colour of his stable
        if (a.colours() && seed * 5.77f % 1 < 0.34f) {
            float w = Mth.sin(time * 0.33f + seed * 17), y = arms ? neck + 9 * K : hip + 5 * K, fx = x - cs * (half + 2 * K) - sn * 0.22f, fz = z - sn * (half + 2 * K) + cs * 0.22f;
            int col = STABLES[s.team[i]];
            float ex = -cs * 0.42f + sn * w * 0.12f, ez = -sn * 0.42f - cs * w * 0.12f, u = u0 + 24.5f / 256f, vv = v0 + 8.5f / 256f;
            quad(out, p, fx, y, fz, fx + ex, y + w * 0.05f, fz + ez, fx + ex, y + 0.3f + w * 0.05f, fz + ez, fx, y + 0.3f, fz, u, vv, u + 0.004f, vv + 0.004f, 0, 1, 0, light, col);
        }
    }

    /** All sides of a head. */
    private static void side(VertexConsumer o, PoseStack.Pose p, float x, float z, float sn, float cs, float w, float d, float y0, float y1, float u, float v, int tu, int tv, int tw, int th, int light, boolean near) {
        front(o, p, x, z, sn, cs, w, d, y0, y1, u, v, tw, th, light);
        flank(o, p, x, z, sn, cs, w, d, y0, y1, u + 8 / 256f, v, tw, th, light);
        flank(o, p, x, z, sn, cs, -w, d, y0, y1, u + 16 / 256f, v, tw, th, light);
        back(o, p, x, z, sn, cs, w, d, y0, y1, u + 24 / 256f, v, tw, th, light);
        top(o, p, x, z, sn, cs, w, -d, d, y1, u + 32 / 256f, v, tw, th, light);
    }

    // forward = (-sn, cs), right hand = (-cs, -sn); the left edge of a picture is his right hand
    private static void front(VertexConsumer o, PoseStack.Pose p, float x, float z, float sn, float cs, float w, float d, float y0, float y1, float u, float v, int tw, int th, int light) {
        float fx = x - sn * d, fz = z + cs * d;
        quad(o, p, fx - cs * w, y0, fz - sn * w, fx + cs * w, y0, fz + sn * w, fx + cs * w, y1, fz + sn * w, fx - cs * w, y1, fz - sn * w, u, v, u + tw / 256f, v + th / 256f, -sn, 0, cs, light, -1);
    }

    private static void back(VertexConsumer o, PoseStack.Pose p, float x, float z, float sn, float cs, float w, float d, float y0, float y1, float u, float v, int tw, int th, int light) {
        float fx = x + sn * d, fz = z - cs * d;
        quad(o, p, fx + cs * w, y0, fz + sn * w, fx - cs * w, y0, fz - sn * w, fx - cs * w, y1, fz - sn * w, fx + cs * w, y1, fz + sn * w, u, v, u + tw / 256f, v + th / 256f, sn, 0, -cs, light, -1);
    }

    /** The side at his right hand (w > 0) or left hand. */
    private static void flank(VertexConsumer o, PoseStack.Pose p, float x, float z, float sn, float cs, float w, float d, float y0, float y1, float u, float v, int tw, int th, int light) {
        float sx = x - cs * w, sz = z - sn * w, k = w > 0 ? 1 : -1;
        quad(o, p, sx + sn * d * k, y0, sz - cs * d * k, sx - sn * d * k, y0, sz + cs * d * k, sx - sn * d * k, y1, sz + cs * d * k, sx + sn * d * k, y1, sz - cs * d * k, u, v, u + tw / 256f, v + th / 256f, -cs * k, 0, -sn * k, light, -1);
    }

    private static void top(VertexConsumer o, PoseStack.Pose p, float x, float z, float sn, float cs, float w, float d0, float d1, float y, float u, float v, int tw, int th, int light) {
        float ax = x - sn * d0, az = z + cs * d0, bx = x - sn * d1, bz = z + cs * d1;
        quad(o, p, bx - cs * w, y, bz - sn * w, bx + cs * w, y, bz + sn * w, ax + cs * w, y, az + sn * w, ax - cs * w, y, az - sn * w, u, v, u + tw / 256f, v + th / 256f, 0, 1, 0, light, -1);
    }

    /** Corners from the lower left on, picture from its upper left corner (u0, v0). */
    private static void quad(VertexConsumer o, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float v0, float u1, float v1, float nx, float ny, float nz, int light, int col) {
        o.addVertex(p, x0, y0, z0).setColor(col).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        o.addVertex(p, x1, y1, z1).setColor(col).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        o.addVertex(p, x2, y2, z2).setColor(col).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        o.addVertex(p, x3, y3, z3).setColor(col).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
