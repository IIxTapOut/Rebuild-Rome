package io.github.iixtapout.rebuildrome.mixin;

import io.github.iixtapout.rebuildrome.mare.MareVisitor;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Named parts of the world generator can be exchanged by {@link MareVisitor}: a visitor of the game sees them only after their names are gone. */
@Mixin(targets = "net.minecraft.world.level.levelgen.DensityFunctions$HolderHolder")
abstract class HolderHolderMixin {
    @Shadow @Final private Holder<DensityFunction> function;

    @Inject(method = "mapAll", at = @At("HEAD"), cancellable = true)
    private void rebuildrome$exchange(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunction> info) {
        if (!(visitor instanceof MareVisitor m)) return;
        DensityFunction f = m.instead(function);
        if (f != null) info.setReturnValue(f);
    }
}
