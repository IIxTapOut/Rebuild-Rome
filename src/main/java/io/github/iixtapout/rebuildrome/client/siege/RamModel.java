package io.github.iixtapout.rebuildrome.client.siege;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.siege.BatteringRam;
import io.github.iixtapout.rebuildrome.siege.SiegeRules;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The battering ram: frame on four wheels, a roof of hides, the beam on ropes. The boxes and {@code tools/siege.py} belong together. */
public final class RamModel extends HierarchicalModel<BatteringRam> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "battering_ram"), "main");

    private final ModelPart root, beam;
    private final ModelPart[] wheels = new ModelPart[4];

    public RamModel(ModelPart root) {
        this.root = root;
        beam = root.getChild("beam");
        for (int i = 0; i < 4; i++) wheels[i] = root.getChild("wheel" + i);
    }

    @Override public ModelPart root() { return root; }

    /** Front = −z, ground = y 24. */
    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? -14 : 14, z = i < 2 ? -18 : 18;
            PartDefinition w = r.addOrReplaceChild("wheel" + i, CubeListBuilder.create().texOffs(140, 0).addBox(-1, -5, -5, 2, 10, 10), PartPose.offset(x, 19, z));
            w.addOrReplaceChild("turned", CubeListBuilder.create().texOffs(140, 0).addBox(-0.9f, -5, -5, 1.8f, 10, 10), PartPose.rotation(Mth.PI / 4, 0, 0));
        }
        for (int s = -1; s <= 1; s += 2) {
            r.addOrReplaceChild("side" + s, CubeListBuilder.create().texOffs(0, 70).addBox(-1.5f, 0, -28, 3, 3, 56), PartPose.offset(s * 11, 14, 0));
            for (int k = -1; k <= 1; k++) r.addOrReplaceChild("post" + s + k, CubeListBuilder.create().texOffs(170, 0).addBox(-1, 0, -1, 2, 17, 2), PartPose.offset(s * 11, -3, k * 24));
            // roof: hides over the rafters, down to the shoulders of the men
            r.addOrReplaceChild("roof" + s, CubeListBuilder.create().texOffs(0, 130).addBox(s < 0 ? -22 : 0, 0, -30, 22, 1, 60), PartPose.offsetAndRotation(0, -13, 0, 0, 0, s * 0.52f));
        }
        for (int k = -1; k <= 1; k++) {
            r.addOrReplaceChild("cross" + k, CubeListBuilder.create().texOffs(140, 24).addBox(-10, 0, -1.5f, 20, 2, 3), PartPose.offset(0, 14.5f, k * 24));
            r.addOrReplaceChild("tie" + k, CubeListBuilder.create().texOffs(140, 24).addBox(-10, 0, -1.5f, 20, 2, 3), PartPose.offset(0, -5, k * 24));
        }
        r.addOrReplaceChild("ridge", CubeListBuilder.create().texOffs(0, 192).addBox(-1, 0, -31, 2, 2, 62), PartPose.offset(0, -13.2f, 0));
        PartDefinition b = r.addOrReplaceChild("beam", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5f, -2.5f, -32, 5, 5, 64), PartPose.offset(0, 7, 0));
        b.addOrReplaceChild("head", CubeListBuilder.create().texOffs(140, 40).addBox(-3.5f, -3.5f, -8, 7, 7, 8), PartPose.offset(0, 0, -31));
        for (int s = -1; s <= 1; s += 2) {
            b.addOrReplaceChild("horn" + s, CubeListBuilder.create().texOffs(180, 40).addBox(-1, -2, -2, 2, 4, 4), PartPose.offsetAndRotation(s * 4.3f, -1.5f, -34, 0.5f, 0, 0));
            b.addOrReplaceChild("tip" + s, CubeListBuilder.create().texOffs(180, 40).addBox(-0.7f, -1, -1.5f, 1.4f, 2, 3), PartPose.offsetAndRotation(s * 4.8f, 1.6f, -36, -0.4f, 0, 0));
            for (int k = -1; k <= 1; k += 2) r.addOrReplaceChild("rope" + s + k, CubeListBuilder.create().texOffs(200, 0).addBox(-0.5f, 0, -0.5f, 1, 10, 1), PartPose.offset(s * 2.6f, -4, k * 18));
        }
        for (int k = -1; k <= 1; k++) b.addOrReplaceChild("band" + k, CubeListBuilder.create().texOffs(140, 60).addBox(-3, -3, -1.5f, 6, 6, 3), PartPose.offset(0, 0, k * 18));
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(BatteringRam e, float limb, float amount, float age, float headYaw, float headPitch) {
        for (ModelPart w : wheels) w.xRot = limb * 0.7f;
        beam.z = -pull(e.swing + Mth.frac(age)) * 11;
    }

    /** −1 = drawn back, +1 = driven home, at rest 0. */
    static float pull(float t) {
        int hit = BatteringRam.HIT, all = SiegeRules.SWING;
        if (t < 0 || t > all) return 0;
        if (t < hit - 6) return -Mth.sin(t / (hit - 6) * Mth.HALF_PI);
        if (t < hit) return -1 + 2 * (t - hit + 6) / 6 * ((t - hit + 6) / 6);
        return Math.max(0, 1 - (t - hit) / (all - hit) * 1.2f);
    }
}
