package io.github.iixtapout.rebuildrome.client.elephant;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.iixtapout.rebuildrome.client.people.PersonLooks;
import io.github.iixtapout.rebuildrome.client.people.PersonModel;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.List;

/**
 * Tower, cloth, head plate and mahout on elephants that carry the mark of a people (People attachment). Hangs on the moving
 * parts of the animal's own model, found by name, so there is no dependency on the Naturalist mod.
 */
public final class HowdahLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final List<String> TO_BODY = List.of("root", "body"), TO_HEAD = List.of("root", "body", "skullRot", "attack", "neck");
    private final ModelPart body, tower, plate;
    private final PersonModel<T> mahout;

    private HowdahLayer(RenderLayerParent<T, M> parent, EntityModelSet models) {
        super(parent);
        ModelPart root = models.bakeLayer(HowdahModel.LAYER);
        body = root.getChild("body");
        tower = body.getChild("tower");
        plate = root.getChild("plate");
        mahout = new PersonModel<>(models.bakeLayer(PersonLooks.LAYER));
    }

    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) { e.registerLayerDefinition(HowdahModel.LAYER, HowdahModel::layer); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void attach(EntityRenderersEvent.AddLayers e) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("naturalist", "elephant")).orElse(null);
        if (type != null && e.getRenderer((EntityType) type) instanceof LivingEntityRenderer r) r.addLayer(new HowdahLayer(r, e.getEntityModels()));
    }

    /** Moves to the named part; false if the model is built differently than expected. */
    private static boolean walk(ModelPart from, List<String> names, PoseStack pose) {
        ModelPart p = from;
        p.translateAndRotate(pose);
        for (String n : names) {
            if (!p.hasChild(n)) { if (n.equals("root")) continue; return false; }
            p = p.getChild(n);
            p.translateAndRotate(pose);
        }
        return true;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (beast.isInvisible() || !People.marked(beast) || !(getParentModel() instanceof HierarchicalModel<?> model)) return;
        int overlay = LivingEntityRenderer.getOverlayCoords(beast, 0);
        // the player's own animal: cloth in his colour, then head plate, then tower and mahout
        String look = People.of(beast);
        int own = look.startsWith("mount#") ? Integer.parseInt(look.substring(6)) : -1, stage = own < 0 ? 3 : own / 8;
        ResourceLocation texture = own < 0 ? HowdahModel.TEXTURE : HowdahModel.OWN[own % 8];
        tower.visible = stage >= 2;
        var gear = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        pose.pushPose();
        if (walk(model.root(), TO_BODY, pose)) {
            body.render(pose, gear, light, overlay);
            if (own >= 0 ? stage >= 2 : beast.isVehicle() && !(beast.getFirstPassenger() instanceof net.minecraft.world.entity.player.Player)) {                                   // the mahout sits on the neck, in front of the tower
                pose.pushPose();
                pose.translate(0, -29 / 16f, -19 / 16f);
                mahout.riding = true;
                mahout.young = false;
                mahout.setupAnim(beast, 0, 0, age, 0, 0);
                mahout.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(own < 0 ? PersonLooks.texture(beast) : PersonLooks.texture("roman", 5))), light, overlay);
                pose.popPose();
            }
        }
        pose.popPose();
        pose.pushPose();
        if (stage >= 1 && walk(model.root(), TO_HEAD, pose)) plate.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, overlay);
        pose.popPose();
    }
}
