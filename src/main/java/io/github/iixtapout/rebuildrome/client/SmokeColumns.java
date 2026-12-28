package io.github.iixtapout.rebuildrome.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * Smoke over the craters of the drawn world, seen from much farther away than the land itself: two dozen large puffs that rise, drift with the wind and
 * thin out. Nothing but pictures turned to the eye – no particles, no entities, no light.
 */
public final class SmokeColumns {
    private SmokeColumns() {}

    private static final ResourceLocation PUFFS = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/effect/smoke.png");
    /** Puffs of a column, ticks one of them lives, blocks from which on one sees it no more, and where that begins. */
    private static final int COUNT = 34, LIFE = 1300, FAR = 1900, FADE = 1200;

    public static void render(RenderLevelStageEvent e) {
        int[] v = MapMarkers.volcanoes();
        var mc = Minecraft.getInstance();
        if (v.length == 0 || e.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || mc.level == null || mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        Vec3 cam = e.getCamera().getPosition();
        double time = mc.level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float day = Mth.clamp(Mth.cos(mc.level.getTimeOfDay(1) * Mth.TWO_PI) * 2 + 0.5f, 0, 1), rain = 1 - 0.25f * mc.level.getRainLevel(1);
        // a shader pack hides everything near the end of the view in haze: there the smoke is drawn closer to the eye, and smaller
        double limit = mc.gameRenderer.getDepthFar() * 0.8;
        if (io.github.iixtapout.rebuildrome.integration.iris.Shaders.on()) limit = Math.min(limit, mc.options.getEffectiveRenderDistance() * 16 * 0.45);
        BufferBuilder out = null;
        for (int i = 0; i + 3 < v.length; i += 4) {
            double far = Math.hypot(v[i] - cam.x, v[i + 2] - cam.z);
            if (far > FAR) continue;
            if (out == null) out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            column(out, e, cam, v[i], v[i + 1], v[i + 2], v[i + 3], time, day, rain * (float) Mth.clamp((FAR - far) / (FAR - FADE), 0, 1), limit);
        }
        if (out == null) return;
        var mesh = out.build();
        if (mesh == null) return;
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, PUFFS);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void column(BufferBuilder out, RenderLevelStageEvent e, Vec3 cam, int x, int rim, int z, int crater, double time, float day, float seen, double limit) {
        Vector3f left = e.getCamera().getLeftVector(), up = e.getCamera().getUpVector();
        double wind = 0.5 + 0.35 * Math.sin(time / 9000);                      // which way it drifts, slowly changing
        double cx = Math.cos(wind), cz = Math.sin(wind);
        double toX = x + 60 * cx - cam.x, toZ = z + 60 * cz - cam.z;
        boolean near = toX * cx + toZ * cz > 0;                                // seen from windward: the far end of the plume first
        double low = Math.hypot(x - cam.x, z - cam.z) > limit ? 0 : -14;          // drawn closer it would come out of the slope
        for (int n = 0; n < COUNT; n++) {
            int i = near ? COUNT - 1 - n : n;
            double turn = time / LIFE * COUNT, age = (turn - Math.floor(turn) + i) / COUNT;                 // i-th youngest puff
            long born = (long) Math.floor(turn) - i;
            double a = hash(born, 1) * Math.PI * 2, off = Math.sqrt(hash(born, 2)) * crater * 0.55, sway = Math.sin(time / 210 + born * 1.7) * 7 * age;
            double drift = 150 * Math.pow(age, 1.55), high = low + 205 * Math.pow(age, 0.72);
            double px = x + Math.cos(a) * off * (1 - 0.5 * age) + cx * drift - cz * sway - cam.x, pz = z + Math.sin(a) * off * (1 - 0.5 * age) + cz * drift + cx * sway - cam.z, py = rim + high - cam.y;
            double size = crater * 0.62 + 52 * Math.pow(age, 0.8) + 8 * hash(born, 3), d = Math.sqrt(px * px + py * py + pz * pz);
            double alpha = Math.min(1, age / 0.05) * Math.pow(1 - age, 1.15) * 0.82 * seen * Mth.clamp((d - size * 0.5) / size, 0, 1);
            if (alpha < 0.012) continue;
            if (d > limit) { double s = limit / d; px *= s; py *= s; pz *= s; size *= s; }
            float glow = (float) Math.max(0, 1 - age / 0.09) * (1 - 0.45f * day), grey = (0.30f + 0.42f * (float) Math.pow(age, 0.6)) * (0.24f + 0.76f * day);
            float r = Mth.lerp(glow * 0.75f, grey, 1f), g = Mth.lerp(glow * 0.6f, grey, 0.45f), b = Mth.lerp(glow * 0.6f, grey, 0.14f);
            double spin = hash(born, 4) * Math.PI * 2 + (hash(born, 5) - 0.5) * time / 900, co = Math.cos(spin) * size, si = Math.sin(spin) * size;
            int part = (int) Math.floorMod(born, 4L);
            float u = (part & 1) * 0.5f, w = (part >> 1) * 0.5f;
            for (int k = 0; k < 4; k++) {
                double q = k == 0 || k == 3 ? -1 : 1, t = k < 2 ? -1 : 1, l = q * co - t * si, h = q * si + t * co;
                out.addVertex((float) (px + left.x * l + up.x * h), (float) (py + left.y * l + up.y * h), (float) (pz + left.z * l + up.z * h))
                        .setUv(u + (q < 0 ? 0 : 0.5f), w + (t < 0 ? 0 : 0.5f)).setColor(r, g, b, (float) alpha);
            }
        }
    }

    private static double hash(long n, int k) {
        long h = (n * 0x9E3779B97F4A7C15L) ^ (k * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) / (double) (1L << 53);
    }
}
