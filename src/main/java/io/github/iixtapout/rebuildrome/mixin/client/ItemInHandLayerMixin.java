package io.github.iixtapout.rebuildrome.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.iixtapout.rebuildrome.client.tactics.StancePoses;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shields and spears of soldiers in a formation are placed relative to the body, not to the swinging arm. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void rebuildrome$stance(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                    PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (StancePoses.renderItem(entity, stack, arm, pose, buffers, light)) ci.cancel();
    }
}
