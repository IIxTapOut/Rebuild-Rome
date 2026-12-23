package io.github.iixtapout.rebuildrome.client.people;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/** Textures of the peoples. */
public final class PersonLooks {
    private PersonLooks() {}

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "person"), "main");
    private static final Map<String, ResourceLocation[]> TEXTURES = new HashMap<>();
    static {
        for (String look : People.LOOKS) {
            ResourceLocation[] t = new ResourceLocation[People.VARIANTS];
            for (int k = 0; k < t.length; k++) t[k] = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/people/" + look + "_" + k + ".png");
            TEXTURES.put(look, t);
        }
    }

    public static ResourceLocation texture(String look, int variant) { return TEXTURES.get(look)[variant]; }

    public static ResourceLocation texture(Entity e) {
        People.Face f = People.face(e);
        return TEXTURES.getOrDefault(f.look(), TEXTURES.get("roman"))[f.variant()];
    }
}
