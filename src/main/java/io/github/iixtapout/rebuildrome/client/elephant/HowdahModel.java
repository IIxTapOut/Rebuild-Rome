package io.github.iixtapout.rebuildrome.client.elephant;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * What a war elephant carries: cloth and tower in the space of the animal's body (its back is at y −15, the head at −z), and a
 * bronze plate in the space of its head. Texture: tools/elephant_gear.py (256×128).
 */
final class HowdahModel {
    private HowdahModel() {}

    static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "howdah"), "main");
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/elephant/howdah.png");

    /** The same in the player's eight colours, with an eagle instead of the sign of Tanit. */
    static final ResourceLocation[] OWN = java.util.stream.Stream.of("purple", "red", "blue", "cyan", "green", "orange", "white", "black")
            .map(c -> ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/elephant/own_" + c + ".png")).toArray(ResourceLocation[]::new);

    static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeDeformation none = CubeDeformation.NONE;
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-14, -15, -15, 28, 22, 26, new CubeDeformation(0.9f))
                .texOffs(142, 46).addBox(-15, 5, -3, 30, 3, 3, new CubeDeformation(0.4f)), PartPose.ZERO);
        PartDefinition tower = body.addOrReplaceChild("tower", CubeListBuilder.create()
                .texOffs(0, 50).addBox(-12, -18, -13, 24, 2, 22, none)
                .texOffs(110, 0).addBox(-12, -29, -13, 24, 11, 2, none)
                .texOffs(110, 0).addBox(-12, -29, 7, 24, 11, 2, none)
                .texOffs(110, 14).addBox(-12, -29, -11, 2, 11, 18, none)
                .texOffs(110, 14).addBox(10, -29, -11, 2, 11, 18, none)
                .texOffs(182, 14).addBox(-13, -28, -10, 1, 9, 9, none)
                .texOffs(182, 14).addBox(-13, -28, -1, 1, 9, 9, none)
                .texOffs(182, 14).addBox(12, -28, -10, 1, 9, 9, none)
                .texOffs(182, 14).addBox(12, -28, -1, 1, 9, 9, none), PartPose.ZERO);
        CubeListBuilder posts = CubeListBuilder.create();
        for (float x : new float[]{-13, 10}) for (float z : new float[]{-14, 7}) posts.texOffs(152, 14).addBox(x, -33, z, 3, 18, 3, new CubeDeformation(0.05f));
        for (float x : new float[]{-8, -2, 4}) for (float z : new float[]{-13, 7}) posts.texOffs(166, 14).addBox(x, -32, z, 4, 3, 2, none);
        tower.addOrReplaceChild("posts", posts, PartPose.ZERO);
        root.addOrReplaceChild("plate", CubeListBuilder.create().texOffs(110, 46).addBox(-7, -17.5f, -17, 14, 17, 1, new CubeDeformation(0.1f)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 128);
    }
}
