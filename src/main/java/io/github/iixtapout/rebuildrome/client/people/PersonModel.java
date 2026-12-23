package io.github.iixtapout.rebuildrome.client.people;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.WanderingTrader;

/**
 * A man of one of the peoples: the usual body (so that armour, weapons and stances fit) plus tunic, cloth over the shoulders,
 * beard, long hair, cap and what else is worn. What a texture leaves empty does not show. Textures: tools/peoples.py (128×64).
 */
public class PersonModel<T extends LivingEntity> extends HumanoidModel<T> {
    private final ModelPart skirt, knot, cap, tip, ears;

    public PersonModel(ModelPart root) {
        super(root);
        skirt = body.getChild("skirt");
        knot = head.getChild("knot");
        cap = head.getChild("cap");
        tip = cap.getChild("tip");
        ears = head.getChild("ears");
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeDeformation none = CubeDeformation.NONE, over = new CubeDeformation(0.2f);
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, none), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.35f)), PartPose.ZERO);
        head.addOrReplaceChild("veil", CubeListBuilder.create().texOffs(64, 32).addBox(-4, -8, -4, 8, 11, 8, new CubeDeformation(0.7f)), PartPose.ZERO);
        head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(96, 8).addBox(-4, -2, -4.7f, 8, 5, 1, new CubeDeformation(0.02f)), PartPose.ZERO);
        head.addOrReplaceChild("mane", CubeListBuilder.create().texOffs(96, 16).addBox(-4, -2, 2.6f, 8, 7, 2, new CubeDeformation(0.1f)), PartPose.ZERO);
        head.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(96, 0).addBox(3.2f, -8.4f, -2, 4, 4, 3, new CubeDeformation(-0.4f)), PartPose.ZERO);
        PartDefinition cap = head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(96, 28).addBox(-2.5f, -4, -2.5f, 5, 5, 5, new CubeDeformation(0.35f)), PartPose.offsetAndRotation(0, -8.4f, 0, 0.12f, 0, 0));
        cap.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(96, 40).addBox(-1.5f, -3, -1.5f, 3, 3, 3, new CubeDeformation(0.2f)), PartPose.offsetAndRotation(0, -3.6f, 0, 0.45f, 0, 0));
        head.addOrReplaceChild("ears", CubeListBuilder.create().texOffs(116, 0).addBox(-4.1f, -11, -1.5f, 2, 3, 1, none)
                .texOffs(116, 0).mirror().addBox(2.1f, -11, -1.5f, 2, 3, 1, none), PartPose.ZERO);
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4, none)
                .texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, over)
                .texOffs(64, 16).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0.45f)), PartPose.ZERO);
        body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 0).addBox(-4.5f, 0, -2.5f, 9, 11, 5, new CubeDeformation(0.05f)), PartPose.offset(0, 10.5f, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, none)
                .texOffs(40, 32).addBox(-3, -2, -2, 4, 12, 4, over), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 48).addBox(-1, -2, -2, 4, 12, 4, none)
                .texOffs(48, 48).addBox(-1, -2, -2, 4, 12, 4, over), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 12, 4, none)
                .texOffs(0, 32).addBox(-2, 0, -2, 4, 12, 4, over), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48).addBox(-2, 0, -2, 4, 12, 4, none)
                .texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4, over), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);           // stances included (HumanoidModelMixin)
        knot.visible = cap.visible = ears.visible = e.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        // the tunic follows the legs
        skirt.xRot = riding ? -1.15f : 0;
        skirt.zScale = riding ? 1 : 1 + Math.min(0.35f, Math.abs(rightLeg.xRot - leftLeg.xRot) * 0.3f);
        tip.zRot = Mth.sin(age * 0.05f) * 0.06f;
        if (e instanceof WanderingTrader && limbSwingAmount < 0.05f) {                      // the merchant waits with folded arms
            rightArm.xRot = -0.78f; rightArm.yRot = -0.62f; rightArm.zRot = 0;
            leftArm.xRot = -0.70f; leftArm.yRot = 0.62f; leftArm.zRot = 0;
        }
    }
}
