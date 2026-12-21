package io.github.iixtapout.rebuildrome.mixin.client;

import io.github.iixtapout.rebuildrome.client.tactics.StancePoses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Soldiers in a formation hold shield and spear as ordered (after all vanilla posing). */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void rebuildrome$stance(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        StancePoses.pose((HumanoidModel<?>) (Object) this, entity, limbSwingAmount, age);
    }
}
