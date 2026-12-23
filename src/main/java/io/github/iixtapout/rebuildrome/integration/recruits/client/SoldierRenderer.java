package io.github.iixtapout.rebuildrome.integration.recruits.client;

import com.talhanation.recruits.client.render.RecruitHumanRenderer;
import com.talhanation.recruits.client.render.layer.RecruitHumanBiomeLayer;
import com.talhanation.recruits.client.render.layer.RecruitHumanCompanionLayer;
import com.talhanation.recruits.client.render.layer.RecruitHumanTeamColorLayer;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.init.ModEntityTypes;
import io.github.iixtapout.rebuildrome.client.people.PersonLooks;
import io.github.iixtapout.rebuildrome.client.people.PersonModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Draws the soldiers of Recruits as people of their nation instead of villagers: their own renderer for humans, with our model
 * and textures and without the layers that belong to theirs. Armour, weapons and arm poses stay theirs.
 */
public final class SoldierRenderer extends RecruitHumanRenderer {
    private SoldierRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        model = new PersonModel<>(ctx.bakeLayer(PersonLooks.LAYER));
        layers.removeIf(l -> l instanceof RecruitHumanBiomeLayer || l instanceof RecruitHumanTeamColorLayer || l instanceof RecruitHumanCompanionLayer);
    }

    @Override public ResourceLocation getTextureLocation(AbstractRecruitEntity e) { return PersonLooks.texture(e); }

    /** We load after Recruits, so this replaces its choice (villager or human). */
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntityTypes.RECRUIT.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.RECRUIT_SHIELDMAN.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.BOWMAN.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.CROSSBOWMAN.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.NOMAD.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.HORSEMAN.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.MESSENGER.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.SCOUT.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.PATROL_LEADER.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.CAPTAIN.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.SIEGE_ENGINEER.get(), SoldierRenderer::new);
        e.registerEntityRenderer(ModEntityTypes.VILLAGER_NOBLE.get(), SoldierRenderer::new);
    }
}
