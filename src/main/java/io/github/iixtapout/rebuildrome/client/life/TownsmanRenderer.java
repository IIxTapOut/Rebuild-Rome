package io.github.iixtapout.rebuildrome.client.life;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.List;

public class TownsmanRenderer extends EntityRenderer<Townsman> {
    public static final ModelLayerLocation WIDE = new ModelLayerLocation(id("townsman"), "main"), SLIM = new ModelLayerLocation(id("townsman_slim"), "main");
    /** Number of textures per wardrobe, see tools/townsfolk.py. */
    private static final int[] LOOKS = {10, 10, 4, 4, 3, 4, 4, 2};
    /** The same for man, woman, boy and girl of other peoples ({@link Townsman#FOLKS}). */
    private static final int[][] FOLK = {null, {6, 5, 2, 2}, {5, 4, 2, 2}, {5, 4, 2, 2}};
    private static final java.util.Map<String, ResourceLocation> FOREIGN = new java.util.HashMap<>();
    private static final ResourceLocation[][] TEXTURES = new ResourceLocation[Wardrobe.values().length][];
    static {
        for (Wardrobe w : Wardrobe.values()) {
            TEXTURES[w.ordinal()] = new ResourceLocation[LOOKS[w.ordinal()]];
            for (int k = 0; k < LOOKS[w.ordinal()]; k++) TEXTURES[w.ordinal()][k] = id("textures/entity/townsfolk/" + w.name().toLowerCase(java.util.Locale.ROOT) + "_" + k + ".png");
        }
    }

    private final TownsmanModel wide, slim;
    private final ItemRenderer items;

    public TownsmanRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        wide = new TownsmanModel(ctx.bakeLayer(WIDE), false);
        slim = new TownsmanModel(ctx.bakeLayer(SLIM), true);
        items = ctx.getItemRenderer();
        shadowRadius = 0.42f;
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, path); }

    @Override
    public ResourceLocation getTextureLocation(Townsman t) {
        int k = switch (t.wardrobe()) { case MAN -> 0; case WOMAN -> 1; case BOY -> 2; case GIRL -> 3; default -> -1; };
        if (t.folk() > 0 && k >= 0)
            return FOREIGN.computeIfAbsent("textures/entity/townsfolk/" + Townsman.FOLKS.get(t.folk()) + "_" + t.wardrobe().name().toLowerCase(java.util.Locale.ROOT) + "_" + t.variant() % FOLK[t.folk()][k] + ".png", TownsmanRenderer::id);
        ResourceLocation[] of = TEXTURES[t.wardrobe().ordinal()];
        return of[t.variant() % of.length];
    }

    @Override
    public void render(Townsman t, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (t.isInvisible()) return;
        Wardrobe w = t.wardrobe();
        boolean narrow = w == Wardrobe.WOMAN || w.child(), sits = t.pose() == Townsman.Pose.SIT;
        TownsmanModel m = narrow ? slim : wide;
        float body = Mth.rotLerp(partial, t.yRotO, t.getYRot()), head = Mth.clamp(Mth.wrapDegrees(t.headYaw(partial) - body), -75, 75);
        // everybody has his own height
        float size = (w.child() ? 0.6f : 0.94f) + (t.getId() * 37 % 11) * 0.006f - (narrow && !w.child() ? 0.03f : 0);
        pose.pushPose();
        if (sits) pose.translate(0, TownsmanModel.SEAT - 0.75f * size, 0);        // hips on the seat, half a block up
        pose.mulPose(Axis.YP.rotationDegrees(180 - body));
        if (sits) pose.translate(0, 0, -0.2);
        pose.scale(-size, -size, size);
        pose.translate(0, -1.501f, 0);
        m.setupAnim(t, Mth.lerp(partial, t.strideO, t.stride), Mth.lerp(partial, t.swingO, t.swing), t.tickCount + partial, head, 0);
        m.renderToBuffer(pose, buffers.getBuffer(m.renderType(getTextureLocation(t))), light, OverlayTexture.NO_OVERLAY, -1);
        if (!t.hand().isEmpty()) {
            pose.pushPose();
            m.toHand(pose);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(1 / 16f, 0.125f, -0.625f);
            items.renderStatic(t.hand(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, light, OverlayTexture.NO_OVERLAY, pose, buffers, t.level(), t.getId());
            pose.popPose();
        }
        if (!t.load().isEmpty()) {
            pose.pushPose();
            if (t.pose() == Townsman.Pose.DRAW) pose.translate(0, 0.62, -0.78);      // in both hands, down at the water
            else {
                if (w.child()) pose.scale(1.28f, 1.28f, 1.28f);
                m.toHead(pose);
                pose.translate(0, -0.5, 0);
            }
            pose.scale(0.62f, -0.62f, -0.62f);
            pose.translate(0, 0.44, 0);
            items.renderStatic(t.load(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, t.level(), t.getId());
            pose.popPose();
        }
        pose.popPose();
        if (t.speech() != null && entityRenderDispatcher.distanceToSqr(t) < (t.people() == 1 ? 34 * 34 : 14 * 14)) speech(t.speech(), pose, buffers, light, size * (sits ? 1.62f : w.child() ? 2.25f : 2.12f));
        super.render(t, yaw, partial, pose, buffers, light);
    }

    /** What he says, over his head, in short lines. */
    private void speech(Component text, PoseStack pose, MultiBufferSource buffers, int light, float up) {
        Font font = getFont();
        List<FormattedCharSequence> lines = font.split(text, 130);
        pose.pushPose();
        pose.translate(0, up + lines.size() * 0.2, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.scale(0.02f, -0.02f, 0.02f);
        int back = (int) (Minecraft.getInstance().options.getBackgroundOpacity(0.35f) * 255) << 24;
        for (int k = 0; k < lines.size(); k++) {
            float x = -font.width(lines.get(k)) / 2f;
            font.drawInBatch(lines.get(k), x, k * 10, 0x20FFF3D6, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, back, light);
        }
        pose.translate(0, 0, 0.6);                                       // the letters in front of the ground they stand on
        for (int k = 0; k < lines.size(); k++)
            font.drawInBatch(lines.get(k), -font.width(lines.get(k)) / 2f, k * 10, 0xFFFFF3D6, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }
}
