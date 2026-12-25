package io.github.iixtapout.rebuildrome.client.siege;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.siege.BatteringRam;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class RamRenderer extends MobRenderer<BatteringRam, RamModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/entity/battering_ram.png");

    public RamRenderer(EntityRendererProvider.Context c) { super(c, new RamModel(c.bakeLayer(RamModel.LAYER)), 1.3f); }

    @Override public ResourceLocation getTextureLocation(BatteringRam e) { return TEXTURE; }

    @Override protected boolean shouldShowName(BatteringRam e) { return false; }
}
