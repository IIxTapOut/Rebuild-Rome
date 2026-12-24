package io.github.iixtapout.rebuildrome.client.legend;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Shapes of the legendary armour as it is worn: helm of Pluto, helmet of Ateas, lion's hide of Hercules, winged sandals of Mercury. */
public final class LegendArmorModel {
    private LegendArmorModel() {}

    private static final Map<String, Supplier<LayerDefinition>> SHAPES = Map.of("galea_plutonis", LegendArmorModel::galea, "cassis_ateae", LegendArmorModel::cassis,
            "leonis_pellis", LegendArmorModel::leonis, "talaria", LegendArmorModel::talaria);
    private static final Map<String, HumanoidModel<LivingEntity>> BAKED = new HashMap<>();

    private static ModelLayerLocation layer(String id) { return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "legend/" + id), "main"); }

    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        BAKED.clear();
        SHAPES.forEach((id, shape) -> e.registerLayerDefinition(layer(id), shape));
    }

    public static void extensions(RegisterClientExtensionsEvent e) {
        RRRegistries.LEGEND_ARMOR.forEach((id, item) -> e.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return BAKED.computeIfAbsent(id, k -> new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer(k))));
            }
        }, item.get()));
    }

    private static MeshDefinition empty() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition root = m.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12, 0));
        return m;
    }

    private static LayerDefinition galea() {
        MeshDefinition m = empty();
        m.getRoot().addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(1.05f))
                .texOffs(0, 16).addBox(-0.5f, -15.5f, -5.5f, 1, 8, 13, new CubeDeformation(0.1f, 0, 0))
                .texOffs(32, 0).addBox(-4.5f, -1.5f, 4.4f, 9, 3, 2), PartPose.ZERO);
        return LayerDefinition.create(m, 64, 64);
    }

    private static LayerDefinition cassis() {
        MeshDefinition m = empty();
        PartDefinition head = m.getRoot().addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(1.05f))
                .texOffs(32, 0).addBox(-3, -11.4f, -3, 6, 3, 6)
                .texOffs(32, 9).addBox(-1, -14.6f, -1, 2, 4, 2)
                .texOffs(0, 16).addBox(-4.5f, -8.6f, -6, 9, 7, 12, new CubeDeformation(0.7f, 0, -1)), PartPose.ZERO);
        head.addOrReplaceChild("plume", CubeListBuilder.create().texOffs(0, 36).addBox(-1.5f, -2, -0.5f, 3, 3, 6), PartPose.offsetAndRotation(0, -15, 0, 0.35f, 0, 0));
        head.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(20, 36).addBox(-1.5f, 0, -1, 3, 11, 2), PartPose.offsetAndRotation(0, -15.3f, 5, 0.18f, 0, 0));
        return LayerDefinition.create(m, 64, 64);
    }

    private static LayerDefinition leonis() {
        MeshDefinition m = empty();
        CubeDeformation d = new CubeDeformation(1.02f);
        PartDefinition body = m.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4, d), PartPose.ZERO);
        body.addOrReplaceChild("cloak", CubeListBuilder.create().texOffs(0, 40).addBox(-5, 0, 0, 10, 17, 1), PartPose.offsetAndRotation(0, 0.4f, 3.1f, 0.12f, 0, 0));
        // the lion looks back over his shoulders: whoever follows the hero sees its face
        body.addOrReplaceChild("lion", CubeListBuilder.create()
                .texOffs(24, 40).addBox(-4, -3.5f, -1.5f, 8, 7, 4)
                .texOffs(24, 52).addBox(-3, -2.5f, -3.2f, 6, 5, 4)
                .texOffs(46, 40).addBox(-2, 0, -5.4f, 4, 3, 3)
                .texOffs(46, 47).addBox(-4, -4.8f, -2, 2, 2, 1)
                .texOffs(46, 47).addBox(2, -4.8f, -2, 2, 2, 1), PartPose.offsetAndRotation(0, 1.8f, 5, -0.12f, (float) Math.PI, 0));
        m.getRoot().addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, d), PartPose.offset(-5, 2, 0));
        m.getRoot().addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4, d), PartPose.offset(5, 2, 0));
        return LayerDefinition.create(m, 64, 64);
    }

    private static LayerDefinition talaria() {
        MeshDefinition m = empty();
        for (int side : new int[]{-1, 1}) {
            CubeListBuilder shoe = CubeListBuilder.create().texOffs(0, 0), wing = CubeListBuilder.create().texOffs(20, 0);
            if (side > 0) { shoe.mirror(); wing.mirror(); }
            m.getRoot().addOrReplaceChild(side < 0 ? "right_leg" : "left_leg", shoe.addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(side < 0 ? 0.9f : 0.88f)), PartPose.offset(1.9f * side, 12, 0))
                    .addOrReplaceChild("wing", wing.addBox(-0.5f, -6, 0, 1, 8, 10, new CubeDeformation(-0.3f, 0, 0)), PartPose.offsetAndRotation(2.9f * side, 9.5f, 0.8f, 0.42f, 0.5f * side, 0));
        }
        return LayerDefinition.create(m, 64, 32);
    }
}
