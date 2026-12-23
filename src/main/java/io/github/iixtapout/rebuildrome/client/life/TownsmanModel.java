package io.github.iixtapout.rebuildrome.client.life;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.iixtapout.rebuildrome.life.Townsman;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** A person in a tunic: the usual body plus a skirt that hangs over the legs, a drape across the chest, a veil and a bun. Textures: tools/townsfolk.py (128×64). */
public class TownsmanModel extends EntityModel<Townsman> {
    final ModelPart root, head, body, rightArm, leftArm, rightLeg, leftLeg, skirt, veil, bun;
    private final boolean slim;
    private boolean child;

    public TownsmanModel(ModelPart root, boolean slim) {
        super(net.minecraft.client.renderer.RenderType::entityCutoutNoCull);
        this.root = root;
        this.slim = slim;
        head = root.getChild("head");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        skirt = body.getChild("skirt");
        veil = head.getChild("veil");
        bun = head.getChild("bun");
    }

    public static LayerDefinition layer(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeDeformation none = CubeDeformation.NONE, over = new CubeDeformation(0.25f);
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, none)
                .texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.45f)), PartPose.ZERO);
        head.addOrReplaceChild("veil", CubeListBuilder.create().texOffs(64, 32).addBox(-4, -8, -4, 8, 11, 8, new CubeDeformation(0.8f)), PartPose.ZERO);
        head.addOrReplaceChild("bun", CubeListBuilder.create().texOffs(96, 0).addBox(-2, -5.5f, 4, 4, 4, 3, none), PartPose.ZERO);
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4, none)
                .texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, over)
                .texOffs(64, 16).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0.6f)), PartPose.ZERO);
        body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 0).addBox(-4.5f, 0, -2.5f, 9, 11, 5, new CubeDeformation(0.15f)), PartPose.offset(0, 10.5f, 0));
        int w = slim ? 3 : 4;
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(slim ? -2 : -3, -2, -2, w, 12, 4, none)
                .texOffs(40, 32).addBox(slim ? -2 : -3, -2, -2, w, 12, 4, over), PartPose.offset(-5, slim ? 2.5f : 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 48).addBox(-1, -2, -2, w, 12, 4, none)
                .texOffs(48, 48).addBox(-1, -2, -2, w, 12, 4, over), PartPose.offset(5, slim ? 2.5f : 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 12, 4, none)
                .texOffs(0, 32).addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(0.2f)), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48).addBox(-2, 0, -2, 4, 12, 4, none)
                .texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(0.2f)), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override public void setupAnim(Townsman t, float stride, float swing, float age, float headYaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        child = t.wardrobe().child();
        boolean robe = t.wardrobe().robe();
        float s = Mth.cos(stride), c = Mth.cos(stride + Mth.PI), id = t.getId() * 1.7f, slow = Mth.sin(age * 0.067f + id);
        float reach = robe ? 0.55f : 0.95f;
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD + slow * 0.02f;
        rightLeg.xRot = s * reach * swing;
        leftLeg.xRot = c * reach * swing;
        rightArm.xRot = c * 0.65f * swing;
        leftArm.xRot = s * 0.65f * swing;
        rightArm.zRot = 0.05f + (Mth.cos(age * 0.06f + id) + 1) * 0.02f;
        leftArm.zRot = -rightArm.zRot;
        // the cloth follows the step
        skirt.xRot = Mth.sin(stride * 2) * 0.045f * swing;
        skirt.zRot = Mth.sin(stride) * 0.035f * swing;
        body.yRot = Mth.sin(stride) * 0.05f * swing;
        boolean held = !t.hand().isEmpty(), load = !t.load().isEmpty();
        if (held) rightArm.xRot = rightArm.xRot * 0.35f - (t.wardrobe() == Townsman.Wardrobe.WATCHMAN ? 0.95f : 0.45f);
        if (load) {                                                      // steadies the load with one hand
            leftArm.xRot = -2.95f + slow * 0.02f;
            leftArm.zRot = -0.16f;
            leftArm.x = 6;
            head.xRot = Math.min(head.xRot, 0);
        }
        float in = Math.min(1, t.poseSince / 8f), word = Mth.sin(age * 0.21f + id), beat = Mth.sin(age * 0.13f + id * 2);
        switch (t.pose()) {
            case SIT -> {
                rightLeg.xRot = leftLeg.xRot = -1.42f;
                rightLeg.yRot = 0.12f;
                leftLeg.yRot = -0.12f;
                skirt.xRot = -1.25f;
                skirt.y = 10.6f;
                skirt.z = -0.4f;
                if (!held) rightArm.xRot = -0.62f;
                leftArm.xRot = -0.62f;
                rightArm.zRot = 0.1f;
                leftArm.zRot = -0.1f;
            }
            case TALK -> {
                if (!held) { rightArm.xRot = Mth.lerp(in, 0, -1.05f + word * 0.32f); rightArm.yRot = -0.25f + beat * 0.28f; }
                if (!load) { leftArm.xRot = Mth.lerp(in, 0, -0.55f + beat * 0.35f); leftArm.yRot = 0.2f; }
                head.xRot += word * 0.07f;
                body.yRot = beat * 0.06f;
            }
            case LISTEN -> {
                if (!held && t.getId() % 3 == 0) {                      // arms folded
                    rightArm.xRot = -0.75f; rightArm.yRot = -0.62f; leftArm.xRot = -0.68f; leftArm.yRot = 0.62f;
                }
                head.xRot += Math.max(0, Mth.sin(age * 0.09f + id) - 0.6f) * 0.55f;                       // nods now and then
                body.zRot = 0.02f;
            }
            case PRAY -> {
                rightArm.xRot = leftArm.xRot = Mth.lerp(in, 0, -2.35f + slow * 0.05f);
                rightArm.zRot = 0.38f;
                leftArm.zRot = -0.38f;
                head.xRot = -0.25f + Math.max(0, slow) * 0.7f;
            }
            case DRAW -> {                                              // bends down to the water
                float bow = Mth.lerp(in, 0, 0.55f + slow * 0.06f);
                body.xRot = bow;
                head.y = 0.5f; head.z = -bow * 4.5f; head.xRot = 0.35f;
                rightArm.z = leftArm.z = -bow * 3.6f;
                rightArm.xRot = -1.05f + word * 0.12f;
                leftArm.xRot = load ? -0.9f : -0.95f - word * 0.12f;
                leftArm.zRot = -0.05f;
                skirt.xRot = -bow * 0.95f;
            }
            case TRADE -> {
                if (!held) rightArm.xRot = -0.95f + word * 0.18f; else leftArm.xRot = -0.9f + word * 0.2f;
                head.xRot = 0.22f + beat * 0.12f;
            }
            case CALL -> {
                rightArm.xRot = Mth.lerp(in, 0, -2.2f);
                rightArm.zRot = 0.45f + word * 0.4f;
                leftArm.xRot = -0.6f;
                head.xRot = -0.12f;
            }
            case WAVE -> { rightArm.xRot = -2.8f; rightArm.zRot = 0.2f + Mth.sin(age * 0.5f) * 0.45f; }
            case FEAR -> { rightArm.xRot = -2.5f + word * 0.1f; leftArm.xRot = -2.5f - word * 0.1f; rightArm.zRot = 0.3f; leftArm.zRot = -0.3f; }
            case STAND -> { }
        }
    }

    /** Height of the hips of somebody who sits, above the bottom of the block he sits on. */
    static final float SEAT = 0.6f;

    void toHand(PoseStack pose) {
        rightArm.translateAndRotate(pose);
        if (slim) pose.translate(0.03, 0, 0);
    }

    void toHead(PoseStack pose) { head.translateAndRotate(pose); }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer out, int light, int overlay, int colour) {
        if (!child) { root.render(pose, out, light, overlay, colour); return; }
        // children: a larger head on a small body
        head.visible = false;
        root.render(pose, out, light, overlay, colour);
        head.visible = true;
        pose.pushPose();
        pose.scale(1.28f, 1.28f, 1.28f);
        head.render(pose, out, light, overlay, colour);
        pose.popPose();
    }
}
