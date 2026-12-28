package io.github.iixtapout.rebuildrome.client.stage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.sea.Seaways;
import io.github.iixtapout.rebuildrome.sea.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws ships and boats: the model of {@link ShipMesh} with sails that fill, oars, a mast that is laid down before a bridge, the swell of the sea, and the wake. From
 * afar only the large faces are drawn.
 */
public class ShipRenderer extends EntityRenderer<ShipEntity> {
    private static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/ships.png");
    private static final RenderType TYPE = RenderType.entityCutout(SHEET), OPEN = RenderType.entityCutoutNoCull(SHEET);
    private static final float FOAM = 352 / 384f, TILE_V = 32 / 384f, TILE_U = 32 / 256f;

    public ShipRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public ResourceLocation getTextureLocation(ShipEntity s) { return SHEET; }

    @Override
    public void render(ShipEntity ship, float entityYaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Seaways.Hull hull = ship.hull();
        if (hull == null || ship.now() == null) return;
        ShipMesh mesh = ShipMesh.of(hull.name());
        var cam = entityRenderDispatcher.camera.getPosition();
        double x = Mth.lerp(partial, ship.xOld, ship.getX()), z = Mth.lerp(partial, ship.zOld, ship.getZ()), away = Math.hypot(x - cam.x, z - cam.z);
        float yaw = Mth.rotLerp(partial, ship.yRotO, ship.getYRot()), t = ship.tickCount + partial + ship.getId() % 97 * 13, sail = Mth.lerp(partial, ship.sailO, ship.sail), mast = ease(Mth.lerp(partial, ship.mastO, ship.mast)),
                still = Mth.lerp(partial, ship.stillO, ship.still), stroke = Mth.lerp(partial, ship.strokeO, ship.stroke), list = Mth.lerp(partial, ship.listO, ship.list);
        boolean great = hull.length() > 20, close = away < (great ? 84 : 44);
        int bright = bright(ship, x, z, great);

        // the swell: slow and small for a great ship, quicker for a boat; next to nothing at a quay
        float sea = (great ? 1 : 0.7f) * (0.3f + 0.7f * (1 - still)), slow = great ? 0.045f : 0.085f;
        float roll = list + sea * (1.5f * Mth.sin(t * slow) + 0.6f * Mth.sin(t * slow * 1.73f + 1)), pitch = sea * (great ? 0.75f : 1.3f) * Mth.sin(t * slow * 0.81f + 2), heave = sea * 0.055f * Mth.sin(t * slow * 0.9f + 0.7f);

        if (Math.abs(ship.now().speed()) > 0.02 && away < 150) wake(ship, hull, x, z, pose, buffers.getBuffer(OPEN), bright, partial);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.translate(0, heave, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        VertexConsumer out = buffers.getBuffer(TYPE);
        for (ShipMesh.Part p : mesh.parts) {
            if (p.kind() == ShipMesh.SAIL && sail < 0.05f || p.kind() == ShipMesh.FURL && sail > 0.9f || p.kind() == ShipMesh.SHEET && sail < 0.96f) continue;
            if (!close && p.kind() == ShipMesh.OAR && away > 130) continue;
            pose.pushPose();
            if (p.rig() && mast > 0) {                                                            // aft and down, about the foot of the mast
                pose.translate(0, 0.9, foot(mesh));
                pose.mulPose(Axis.XP.rotationDegrees(-81 * mast));
                pose.translate(0, -0.9, -foot(mesh));
            }
            if (p.rig() && mast > 0 && p.kind() == ShipMesh.FURL) {                                 // the yard is turned so that it lies along the boat
                pose.translate(0, 0, p.pz());
                pose.mulPose(Axis.YP.rotationDegrees(84 * mast));
                pose.translate(0, 0, -p.pz());
            }
            switch (p.kind()) {
                case ShipMesh.SAIL -> {                                                           // let down from the yard, it swells and slackens
                    pose.translate(0, p.py(), p.pz());
                    pose.scale(1, sail, 0.35f + sail * (0.62f + 0.05f * Mth.sin(t * 0.06f)));
                    pose.translate(0, -p.py(), -p.pz());
                }
                case ShipMesh.FURL -> { if (sail > 0) { pose.translate(0, p.py(), p.pz()); pose.scale(1, 1 - 0.6f * sail, 1 - 0.6f * sail); pose.translate(0, -p.py(), -p.pz()); } }
                case ShipMesh.OAR -> {
                    float a = stroke + p.pz() * 0.035f, rows = 1 - still;
                    pose.translate(p.px(), p.py(), p.pz());
                    pose.mulPose(Axis.YP.rotationDegrees(p.extra() * rows * 24 * Mth.sin(a)));
                    pose.mulPose(Axis.ZP.rotationDegrees(p.extra() * (rows * 9 * Math.max(-0.35f, Mth.cos(a)) + still * 14)));
                    if (great) pose.translate(-p.extra() * still * 3.4f, 0, 0);                     // at the quay they are drawn in
                    pose.translate(-p.px(), -p.py(), -p.pz());
                }
                case ShipMesh.RUDDER -> {
                    pose.translate(p.px(), p.py(), p.pz());
                    pose.mulPose(Axis.YP.rotationDegrees(Mth.clamp(ship.now().turn() * 40, -22, 22)));
                    pose.translate(-p.px(), -p.py(), -p.pz());
                }
                case ShipMesh.FLAG -> {
                    pose.translate(p.px(), p.py(), p.pz());
                    pose.mulPose(Axis.YP.rotationDegrees(12 * Mth.sin(t * 0.13f) + 5 * Mth.sin(t * 0.31f)));
                    pose.translate(-p.px(), -p.py(), -p.pz());
                }
                default -> {}
            }
            draw(p, close ? p.quads() : p.far(), pose.last(), out, bright);
            pose.popPose();
        }
        pose.popPose();
        super.render(ship, entityYaw, partial, pose, buffers, light);
    }

    private static float ease(float v) { return v * v * (3 - 2 * v); }

    private static float foot(ShipMesh m) { for (ShipMesh.Part p : m.parts) if (p.rig() && p.name().equals("mast")) return p.pz(); return 0; }

    /** Light of the sky and of lamps at the quay, taken once for the whole ship. */
    private static int bright(ShipEntity ship, double x, double z, boolean great) {
        var level = ship.level();
        BlockPos p = BlockPos.containing(x, ship.getY() + (great ? 3 : 1.5), z);
        return level.hasChunkAt(p) ? LevelRenderer.getLightColor(level, p) : 0xF00000;
    }

    private static final Vector3f AT = new Vector3f(), N = new Vector3f();

    private static void draw(ShipMesh.Part p, int quads, PoseStack.Pose pose, VertexConsumer out, int light) {
        float[] v = p.v(), n = p.n();
        Matrix4f m = pose.pose();
        for (int q = 0; q < quads; q++) {
            pose.transformNormal(n[q * 3], n[q * 3 + 1], n[q * 3 + 2], N);
            for (int c = 0; c < 4; c++) {
                int o = (q * 4 + c) * ShipMesh.CORNER, g = (int) (v[o + 5] * 255);
                m.transformPosition(v[o], v[o + 1], v[o + 2], AT);
                out.addVertex(AT.x, AT.y, AT.z, 0xFF000000 | g << 16 | g << 8 | g, v[o + 3], v[o + 4], OverlayTexture.NO_OVERLAY, light, N.x, N.y, N.z);
            }
        }
    }

    // ------------------------------------------------------------------ the wake

    /** Foam at the bow that runs along the hull, two bands that spread from it, and what the stern leaves behind. All of it lies where the ship has really been. */
    private static void wake(ShipEntity ship, Seaways.Hull hull, double x, double z, PoseStack pose, VertexConsumer out, int light, float partial) {
        boolean great = hull.length() > 20;
        double speed = Math.abs(ship.now().speed()), each = great ? 7 : 6, bow = hull.length() / 2 - (great ? 2.2 : 0.7), stern = hull.length() * 0.40, beam = hull.beam() / 2, far = 0, lx = 0, lz = 0;
        float strong = (float) Math.min(1, speed / (great ? 0.3 : 0.14));
        int steps = great ? 20 : 11, way = ship.now().speed() < 0 ? -1 : 1;
        Matrix4f m = pose.last().pose();
        double[] was = null;
        for (int k = 0; k <= steps; k++) {
            Seaways.Pose p = ship.before(k * each + 1 - partial);
            if (p == null) return;
            double a = Math.toRadians(p.yaw()), fx = -Math.sin(a), fz = Math.cos(a);
            if (k > 0) far += Math.hypot(p.x() - lx, p.z() - lz);
            lx = p.x(); lz = p.z();
            double along = bow - far, hug = along > -bow ? hull.half(along * way) : 0;
            double in = Math.max(hug * 0.72, 0.1 + far * 0.17), to = Math.max(hug * 0.97 + (great ? 0.45 : 0.22) * strong, in + (great ? 0.5 : 0.25) + far * 0.045), wash = beam * 0.62 + far * 0.022;
            double cx = p.x() + fx * bow * way - x, cz = p.z() + fz * bow * way - z, sx = p.x() - fx * stern * way - x, sz = p.z() - fz * stern * way - z, rx = fz, rz = -fx;
            double[] now = {cx + rx * in, cz + rz * in, cx + rx * to, cz + rz * to, cx - rx * in, cz - rz * in, cx - rx * to, cz - rz * to, sx + rx * wash, sz + rz * wash, sx - rx * wash, sz - rz * wash};
            if (was != null) {
                int age = Math.min(5, (int) ((k - 1) * 5.4f / steps + (1 - strong) * 2.6f));
                float u = age * TILE_U, y = 0.045f - k * 0.0012f;
                strip(m, out, light, was[0], was[1], was[2], was[3], now[2], now[3], now[0], now[1], y, u, 0);
                strip(m, out, light, was[4], was[5], was[6], was[7], now[6], now[7], now[4], now[5], y, u, 0);
                strip(m, out, light, was[8], was[9], was[10], was[11], now[10], now[11], now[8], now[9], y - 0.012f, u, 0.5f);
            }
            was = now;
        }
    }

    private static void strip(Matrix4f m, VertexConsumer out, int light, double ax, double az, double bx, double bz, double cx, double cz, double dx, double dz, float y, float u, float half) {
        float v0 = FOAM + TILE_V * half + 0.0006f, v1 = v0 + TILE_V * 0.5f - 0.0012f;
        corner(m, out, light, ax, y, az, u + 0.001f, v0);
        corner(m, out, light, bx, y, bz, u + 0.001f, v1);
        corner(m, out, light, cx, y, cz, u + TILE_U - 0.001f, v1);
        corner(m, out, light, dx, y, dz, u + TILE_U - 0.001f, v0);
    }

    private static void corner(Matrix4f m, VertexConsumer out, int light, double x, float y, double z, float u, float v) {
        m.transformPosition((float) x, y, (float) z, AT);
        out.addVertex(AT.x, AT.y, AT.z, 0xFFFFFFFF, u, v, OverlayTexture.NO_OVERLAY, light, 0, 1, 0);
    }
}
