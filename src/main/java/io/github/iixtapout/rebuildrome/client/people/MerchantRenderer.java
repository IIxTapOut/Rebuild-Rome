package io.github.iixtapout.rebuildrome.client.people;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.WanderingTrader;

/** The merchants of the towns and caravans are people of their nation; ordinary wandering traders stay as they are. */
public final class MerchantRenderer extends WanderingTraderRenderer {
    private final Person person;

    public MerchantRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        person = new Person(ctx);
    }

    @Override
    public void render(WanderingTrader t, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (People.of(t).isEmpty()) super.render(t, yaw, partial, pose, buffers, light);
        else person.render(t, yaw, partial, pose, buffers, light);
    }

    private static final class Person extends MobRenderer<WanderingTrader, PersonModel<WanderingTrader>> {
        Person(EntityRendererProvider.Context ctx) {
            super(ctx, new PersonModel<>(ctx.bakeLayer(PersonLooks.LAYER)), 0.5f);
            addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
        }

        @Override public ResourceLocation getTextureLocation(WanderingTrader t) { return PersonLooks.texture(t); }
        @Override protected void scale(WanderingTrader t, PoseStack pose, float partial) { pose.scale(0.9375f, 0.9375f, 0.9375f); }
    }
}
