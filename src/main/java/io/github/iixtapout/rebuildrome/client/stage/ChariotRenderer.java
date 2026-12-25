package io.github.iixtapout.rebuildrome.client.stage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.rome.race.Chariot;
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

/** Car, four horses abreast, driver and reins. Textures: tools/chariot.py and the horses of the game. */
public class ChariotRenderer extends EntityRenderer<Chariot> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "chariot"), "main");
    private static final ResourceLocation CAR = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/stage/chariot.png");
    private static final ResourceLocation[] DRIVERS = new ResourceLocation[5];
    private static final String[] COATS = {"white", "brown", "chestnut", "black", "darkbrown", "gray", "creamy"};
    private static final ResourceLocation[] HORSES = new ResourceLocation[COATS.length];
    static {
        for (int k = 0; k < 5; k++) DRIVERS[k] = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/stage/driver_" + k + ".png");
        for (int k = 0; k < COATS.length; k++) HORSES[k] = ResourceLocation.withDefaultNamespace("textures/entity/horse/horse_" + COATS[k] + ".png");
    }
    private static final int[] PAINT = {0xFFF4EFE2, 0xFFB92E26, 0xFF345FA8, 0xFF3F8A42, 0xFF6A2350};
    /** Horses from left to right in blocks, how far they stand back, their size. */
    private static final float[] BESIDE = {-0.9f, -0.3f, 0.3f, 0.9f}, BACK = {0.16f, 0, 0, 0.16f};
    private static final float SIZE = 0.8f, FRONT = 2.15f;

    private final ModelPart paint, wood, gold, wheel, horse;
    private final PlayerModel<LivingEntity> man;

    public ChariotRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        ModelPart car = ctx.bakeLayer(LAYER);
        paint = car.getChild("paint");
        wood = car.getChild("wood");
        gold = car.getChild("gold");
        wheel = car.getChild("wheel");
        horse = ctx.bakeLayer(ModelLayers.HORSE);
        for (String s : new String[]{"right_hind_baby_leg", "left_hind_baby_leg", "right_front_baby_leg", "left_front_baby_leg"}) if (horse.hasChild(s)) horse.getChild(s).visible = false;
        ModelPart body = horse.getChild("body"), head = horse.getChild("head_parts");
        if (body.hasChild("saddle")) body.getChild("saddle").visible = false;
        for (String s : new String[]{"left_saddle_line", "right_saddle_line"}) if (head.hasChild(s)) head.getChild(s).visible = false;
        man = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false);
        shadowRadius = 1.1f;
    }

    static ResourceLocation driver(int stable) { return DRIVERS[stable]; }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("paint", CubeListBuilder.create().texOffs(0, 0).addBox(-9, 2, -7, 18, 10, 1).texOffs(40, 0).addBox(-10, 4, -7, 1, 8, 8).texOffs(40, 0).addBox(9, 4, -7, 1, 8, 8)
                .texOffs(60, 0).addBox(-10, 8, 1, 1, 4, 5).texOffs(60, 0).addBox(9, 8, 1, 1, 4, 5), PartPose.ZERO);
        root.addOrReplaceChild("wood", CubeListBuilder.create().texOffs(0, 12).addBox(-9, 11, -6, 18, 1, 13).texOffs(64, 12).addBox(-13, 14.5f, 0, 26, 1, 1).texOffs(0, 32).addBox(-0.5f, 10.5f, -40, 1, 1, 34)
                .texOffs(46, 28).addBox(-20, 7.5f, -39, 40, 1, 1), PartPose.ZERO);
        root.addOrReplaceChild("gold", CubeListBuilder.create().texOffs(0, 28).addBox(-10, 1, -8, 20, 1, 2), PartPose.ZERO);
        // two pictures of a wheel: boxes without width
        root.addOrReplaceChild("wheel", CubeListBuilder.create().texOffs(82, 18).addBox(0, -9, -9, 0, 18, 18).texOffs(82, 18).addBox(0.9f, -9, -9, 0, 18, 18), PartPose.offset(0, 15, 0.5f));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override public ResourceLocation getTextureLocation(Chariot c) { return CAR; }

    @Override
    public void render(Chariot c, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float body = Mth.rotLerp(partial, c.yRotO, c.getYRot()), roll = Mth.lerp(partial, c.rollO, c.roll), fallen = Mth.lerp(partial, c.fallenO, c.fallen), time = c.tickCount + partial;
        int stable = Mth.clamp(c.stable(), 0, 4), no = OverlayTexture.NO_OVERLAY;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - body));
        float shake = Math.min(1, c.pace * 1.4f);
        // the car, sliding outwards in a turn, on its side after a crash
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(c.slide * 16));
        if (fallen > 0.01f) { pose.translate(fallen * 0.75, fallen * 0.55, 0); pose.mulPose(Axis.ZP.rotationDegrees(fallen * 84)); }
        pose.translate(0, Math.abs(Mth.sin(roll * 1.9f)) * 0.035f * shake, 0);
        pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(roll * 1.3f) * 1.2f * shake));
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501f, 0);
        VertexConsumer car = buffers.getBuffer(RenderType.entityCutoutNoCull(CAR));
        paint.render(pose, car, light, no, PAINT[stable]);
        wood.render(pose, car, light, no, -1);
        gold.render(pose, car, light, no, -1);
        for (int s = -1; s <= 1; s += 2) {
            wheel.x = s * 11.8f;
            wheel.xRot = fallen > 0.5f ? 0 : -roll / 0.56f;
            wheel.render(pose, car, light, no, -1);
        }
        if (c.driver()) driver(pose, buffers, light, stable, roll, shake, fallen, time);
        pose.popPose();
        // the horses
        for (int k = 0; k < 4; k++) {
            int coat = stable == 4 || stable == 0 ? 0 : new int[][]{{1, 2, 2, 1}, {3, 5, 5, 3}, {4, 6, 6, 4}, {2, 1, 4, 2}}[(c.horses() + stable) % 4][k];
            pose.pushPose();
            pose.translate(BESIDE[k], 0, -FRONT + BACK[k]);
            pose.scale(-SIZE, -SIZE, SIZE);
            pose.translate(0, -1.501f, 0);
            horse(roll * 1.55f + k * 0.9f, shake * (1 - fallen), time + k * 31);
            horse.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HORSES[coat])), light, no, -1);
            pose.popPose();
        }
        if (fallen < 0.3f) reins(pose, buffers, light);
        pose.popPose();
        super.render(c, yaw, partial, pose, buffers, light);
    }

    /** Legs and neck at a gallop; standing they breathe. */
    private void horse(float beat, float fast, float time) {
        ModelPart body = horse.getChild("body"), head = horse.getChild("head_parts");
        horse.getAllParts().forEach(ModelPart::resetPose);
        float a = Mth.sin(beat), b = Mth.sin(beat + 0.7f), c = Mth.sin(beat + 2.6f), d = Mth.sin(beat + 3.2f);
        horse.getChild("left_front_leg").xRot = a * 0.85f * fast;
        horse.getChild("right_front_leg").xRot = b * 0.85f * fast;
        horse.getChild("left_hind_leg").xRot = c * 0.75f * fast;
        horse.getChild("right_hind_leg").xRot = d * 0.75f * fast;
        float lift = Mth.sin(beat + 1.4f);
        horse.y = lift * 1.4f * fast;
        horse.xRot = Mth.cos(beat + 1.4f) * 0.06f * fast;
        head.xRot += 0.22f * fast + Mth.sin(beat + 0.5f) * 0.12f * fast + Mth.sin(time * 0.05f) * 0.04f * (1 - fast);
        if (body.hasChild("tail")) body.getChild("tail").xRot += 0.55f * fast;
    }

    private void driver(PoseStack pose, MultiBufferSource buffers, int light, int stable, float roll, float shake, float fallen, float time) {
        man.setAllVisible(true);
        for (ModelPart p : new ModelPart[]{man.head, man.body, man.rightArm, man.leftArm, man.rightLeg, man.leftLeg}) p.resetPose();
        man.body.xRot = 0.16f * shake;
        man.head.z = -2f * shake;
        man.head.xRot = 0.05f;
        man.rightArm.xRot = -1.15f + Mth.sin(roll * 0.9f) * 0.12f * shake;
        man.leftArm.xRot = -1.05f - Mth.sin(roll * 0.9f) * 0.12f * shake;
        man.rightArm.yRot = -0.22f;
        man.leftArm.yRot = 0.22f;
        man.rightArm.z = man.leftArm.z = -1.4f * shake;
        if (stable != 4 && Mth.sin(time * 0.045f + roll * 0.01f) > 0.35f && shake > 0.7f) {           // the whip
            man.rightArm.xRot = -2.5f + Mth.sin(time * 0.5f) * 0.5f;
        }
        man.rightLeg.zRot = 0.1f;
        man.leftLeg.zRot = -0.1f;
        man.rightLeg.xRot = -0.12f;
        man.leftLeg.xRot = 0.16f;
        man.hat.copyFrom(man.head);
        man.jacket.copyFrom(man.body);
        man.rightSleeve.copyFrom(man.rightArm);
        man.leftSleeve.copyFrom(man.leftArm);
        man.rightPants.copyFrom(man.rightLeg);
        man.leftPants.copyFrom(man.leftLeg);
        pose.pushPose();
        pose.translate(0, -0.77f + fallen * 0.2f, 0.05f);
        pose.scale(0.94f, 0.94f, 0.94f);
        pose.translate(0, 0.09f, 0);
        man.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(DRIVERS[stable])), light, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
    }

    /** From his hands over the rim to the mouths of the horses. */
    private void reins(PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(CAR));
        PoseStack.Pose p = pose.last();
        float u = 126 / 128f, w = 62 / 128f;
        for (int k = 0; k < 4; k++) {
            float x0 = k < 2 ? -0.22f : 0.22f, y0 = 1.72f, z0 = -0.5f, x1 = BESIDE[k], y1 = 1.42f, z1 = -FRONT - 0.72f + BACK[k];
            for (int n = 0; n < 4; n++) {                                // hangs a little
                float a = n / 4f, b = (n + 1) / 4f;
                float ya = Mth.lerp(a, y0, y1) - Mth.sin(a * Mth.PI) * 0.1f, yb = Mth.lerp(b, y0, y1) - Mth.sin(b * Mth.PI) * 0.1f, xa = Mth.lerp(a, x0, x1), xb = Mth.lerp(b, x0, x1), za = Mth.lerp(a, z0, z1), zb = Mth.lerp(b, z0, z1);
                float[][] q = {{xa, ya, za}, {xb, yb, zb}, {xb, yb + 0.035f, zb}, {xa, ya + 0.035f, za}};
                for (float[] c : q) v.addVertex(p, c[0], c[1], c[2]).setColor(-1).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
            }
        }
    }
}
