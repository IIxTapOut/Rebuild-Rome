package io.github.iixtapout.rebuildrome.client.stage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.rome.travel.Carriage;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** The covered wagon, two horses that wait, and the driver on his bench. Texture: tools/carriage.py. */
public class CarriageRenderer extends EntityRenderer<Carriage> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "carriage"), "main");
    private static final ResourceLocation CAR = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/stage/carriage.png");
    private static final String[][] TEAM = {{"brown", "chestnut"}, {"gray", "white"}, {"darkbrown", "black"}, {"creamy", "brown"}};
    private static final float FRONT = 3.05f, SIZE = 0.86f, BESIDE = 0.52f;

    private final ModelPart wagon, wheel, horse;
    private final PlayerModel<LivingEntity> man;

    public CarriageRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        ModelPart car = ctx.bakeLayer(LAYER);
        wagon = car.getChild("wagon");
        wheel = car.getChild("wheel");
        horse = ctx.bakeLayer(ModelLayers.HORSE);
        for (String s : new String[]{"right_hind_baby_leg", "left_hind_baby_leg", "right_front_baby_leg", "left_front_baby_leg"}) if (horse.hasChild(s)) horse.getChild(s).visible = false;
        ModelPart body = horse.getChild("body"), head = horse.getChild("head_parts");
        if (body.hasChild("saddle")) body.getChild("saddle").visible = false;
        for (String s : new String[]{"left_saddle_line", "right_saddle_line"}) if (head.hasChild(s)) head.getChild(s).visible = false;
        man = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false);
        shadowRadius = 1.5f;
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("wagon", CubeListBuilder.create()
                .texOffs(96, 0).addBox(-10, 10, -10, 20, 1, 36)                                              // floor
                .texOffs(72, 38).addBox(-11, 4, -10, 1, 7, 36).texOffs(72, 38).addBox(10, 4, -10, 1, 7, 36)
                .texOffs(170, 90).addBox(-9, 4, 25, 18, 7, 1).texOffs(170, 100).addBox(-9, 5, -16, 18, 6, 1)  // back, foot-board
                .texOffs(0, 38).addBox(-10, -11, -8, 1, 15, 34).texOffs(0, 38).addBox(9, -11, -8, 1, 15, 34)
                .texOffs(148, 38).addBox(-9, -13, -8, 2, 2, 34).texOffs(148, 38).addBox(7, -13, -8, 2, 2, 34)
                .texOffs(0, 0).addBox(-7, -14, -8, 14, 1, 34)
                .texOffs(130, 90).addBox(-9, -11, -4, 18, 15, 0).texOffs(130, 90).addBox(-9, -11, 24, 18, 15, 0)
                .texOffs(84, 90).addBox(-8, 4, -14, 16, 1, 5).texOffs(40, 90).addBox(-7, 2, 26, 14, 8, 6)     // bench, luggage
                .texOffs(40, 108).addBox(-0.5f, 11, -50, 1, 1, 36).texOffs(84, 98).addBox(-15, 8.5f, -50, 30, 1, 1), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("wheel", CubeListBuilder.create().texOffs(0, 90).addBox(0, -9, -9, 0, 18, 18).texOffs(0, 90).addBox(0.9f, -9, -9, 0, 18, 18), PartPose.offset(0, 15, 0));
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override public ResourceLocation getTextureLocation(Carriage c) { return CAR; }

    @Override
    public void render(Carriage c, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(pose, buffers, light, c.look(), 180 - c.getYRot(), c.tickCount + partial, 0);
        super.render(c, yaw, partial, pose, buffers, light);
    }

    /** @param roll how far the wheels have turned; 0 = it stands */
    void draw(PoseStack pose, MultiBufferSource buffers, int light, int look, float turn, float time, float roll) {
        int no = OverlayTexture.NO_OVERLAY;
        float fast = roll == 0 ? 0 : 1;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.pushPose();
        pose.translate(0, Math.abs(Mth.sin(roll * 1.7f)) * 0.03f * fast, 0);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501f, 0);
        VertexConsumer car = buffers.getBuffer(RenderType.entityCutoutNoCull(CAR));
        wagon.render(pose, car, light, no, -1);
        for (int s = -1; s <= 1; s += 2) for (int f = 0; f < 2; f++) {
            wheel.x = s * 12.2f - 0.45f;
            wheel.z = f == 0 ? -4 : 19;
            wheel.xRot = f * 0.5f - roll / 0.56f;
            wheel.render(pose, car, light, no, -1);
        }
        driver(pose, buffers, light, time);
        pose.popPose();
        for (int k = 0; k < 2; k++) {
            pose.pushPose();
            pose.translate(k == 0 ? -BESIDE : BESIDE, 0, -FRONT);
            pose.scale(-SIZE, -SIZE, SIZE);
            pose.translate(0, -1.501f, 0);
            horse(time + k * 47, roll * 1.5f + k * 1.1f, fast);
            horse.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/entity/horse/horse_" + TEAM[Math.floorMod(look, 4)][k] + ".png"))), light, no, -1);
            pose.popPose();
        }
        reins(pose, buffers, light);
        pose.popPose();
    }

    /** They wait: a tail that swings, a head that nods, now and then a hoof that scrapes. */
    private void horse(float time, float beat, float fast) {
        horse.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = horse.getChild("head_parts"), body = horse.getChild("body");
        head.xRot += Mth.sin(time * 0.045f) * 0.07f + Math.max(0, Mth.sin(time * 0.013f) - 0.8f) * 1.6f + 0.15f * fast;
        head.yRot = Mth.sin(time * 0.021f) * 0.1f;
        if (body.hasChild("tail")) { body.getChild("tail").yRot = Mth.sin(time * 0.09f) * 0.22f; body.getChild("tail").xRot += 0.4f * fast; }
        if (fast > 0) {
            horse.getChild("left_front_leg").xRot = Mth.sin(beat) * 0.6f;
            horse.getChild("right_hind_leg").xRot = Mth.sin(beat + 0.3f) * 0.55f;
            horse.getChild("right_front_leg").xRot = Mth.sin(beat + Mth.PI) * 0.6f;
            horse.getChild("left_hind_leg").xRot = Mth.sin(beat + Mth.PI + 0.3f) * 0.55f;
            horse.y = Math.abs(Mth.sin(beat)) * -0.8f;
        } else if (Mth.sin(time * 0.017f) > 0.93f) horse.getChild("left_front_leg").xRot = Math.min(0, Mth.sin(time * 0.35f)) * 0.5f;
    }

    private void driver(PoseStack pose, MultiBufferSource buffers, int light, float time) {
        man.setAllVisible(true);
        for (ModelPart p : new ModelPart[]{man.head, man.body, man.rightArm, man.leftArm, man.rightLeg, man.leftLeg}) p.resetPose();
        man.head.yRot = Mth.sin(time * 0.02f) * 0.5f;
        man.head.xRot = 0.08f + Mth.sin(time * 0.031f) * 0.06f;
        man.rightArm.xRot = -0.85f;
        man.leftArm.xRot = -0.85f;
        man.rightArm.yRot = -0.25f;
        man.leftArm.yRot = 0.25f;
        man.rightLeg.xRot = man.leftLeg.xRot = -1.35f;
        man.rightLeg.yRot = 0.16f;
        man.leftLeg.yRot = -0.16f;
        man.hat.copyFrom(man.head);
        man.jacket.copyFrom(man.body);
        man.rightSleeve.copyFrom(man.rightArm);
        man.leftSleeve.copyFrom(man.leftArm);
        man.rightPants.copyFrom(man.rightLeg);
        man.leftPants.copyFrom(man.leftLeg);
        pose.pushPose();
        pose.translate(0, -0.5f, -0.74f);
        pose.scale(0.92f, 0.92f, 0.92f);
        man.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ChariotRenderer.driver(1))), light, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
    }

    private void reins(PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(CAR));
        PoseStack.Pose p = pose.last();
        float u = 252 / 256f;
        for (int k = 0; k < 2; k++) {
            float x0 = k == 0 ? -0.2f : 0.2f, y0 = 1.42f, z0 = -1.18f, x1 = k == 0 ? -BESIDE : BESIDE, y1 = 1.5f, z1 = -FRONT - 0.78f;
            for (int n = 0; n < 6; n++) {
                float a = n / 6f, b = (n + 1) / 6f;
                float ya = Mth.lerp(a, y0, y1) - Mth.sin(a * Mth.PI) * 0.16f, yb = Mth.lerp(b, y0, y1) - Mth.sin(b * Mth.PI) * 0.16f, xa = Mth.lerp(a, x0, x1), xb = Mth.lerp(b, x0, x1), za = Mth.lerp(a, z0, z1), zb = Mth.lerp(b, z0, z1);
                float[][] q = {{xa, ya, za}, {xb, yb, zb}, {xb, yb + 0.035f, zb}, {xa, ya + 0.035f, za}};
                for (float[] c : q) v.addVertex(p, c[0], c[1], c[2]).setColor(-1).setUv(u, u).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
            }
        }
    }
}
