package io.github.iixtapout.rebuildrome.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Frames around the lots in the world while the plan is a proposal or the player holds a groma: where what will stand. */
public final class CityOutlines {
    private static final float[][] TIER = {{0.85f, 0.3f, 0.2f}, {0.9f, 0.55f, 0.2f}, {0.9f, 0.75f, 0.25f}, {0.55f, 0.75f, 0.35f}, {0.35f, 0.65f, 0.85f}, {0.7f, 0.45f, 0.8f}};
    private static int[] lots = new int[0];
    private static boolean proposal;
    private static long groma;

    private CityOutlines() {}

    static void update(CompoundTag data) {
        if (!data.contains("lots")) return;
        lots = data.getIntArray("lots");
        groma = data.getLong("groma");
        proposal = data.getString("state").equals("proposal");
    }

    public static void render(RenderLevelStageEvent e) {
        CitySheet s = CitySheet.current;
        var mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || s == null || mc.player == null || !CityPlanScreen.outlinesShown() || s.groma.asLong() != groma) return;
        if (!proposal && !mc.player.isHolding(RRRegistries.GROMA_ITEM.get())) return;
        Vec3 cam = e.getCamera().getPosition();
        if (Math.abs(cam.x - s.groma.getX()) > 260 || Math.abs(cam.z - s.groma.getZ()) > 260) return;
        PoseStack pose = e.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (int i = 0; i < s.plan.lots.size() && i < lots.length; i++) {
            if (lots[i] == 2) continue;                                   // stands already
            Lot l = s.plan.lots.get(i);
            float[] c = lots[i] == 3 ? new float[]{0.6f, 0.6f, 0.6f} : TIER[Math.clamp(l.tier(), 0, 5)];
            double y = l.level() + 1.05 - cam.y;
            LevelRenderer.renderLineBox(pose, lines, s.x0 + l.rect().minX() - cam.x, y, s.z0 + l.rect().minZ() - cam.z,
                    s.x0 + l.rect().maxX() + 1 - cam.x, y + 3, s.z0 + l.rect().maxZ() + 1 - cam.z, c[0], c[1], c[2], 1);
            // the entrance
            LevelRenderer.renderLineBox(pose, lines, s.x0 + l.doorX() - cam.x, y, s.z0 + l.doorZ() - cam.z, s.x0 + l.doorX() + 1 - cam.x, y + 2, s.z0 + l.doorZ() + 1 - cam.z, 1, 1, 1, 1);
        }
        buffers.endBatch(RenderType.lines());
    }
}
