package io.github.iixtapout.rebuildrome.mixin;

import io.github.iixtapout.rebuildrome.mare.MareGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** On the drawn map no pools of lava lie in the meadows and none runs out of a rock wall: lava belongs to the volcanoes and below the ground. */
@Mixin(ConfiguredFeature.class)
abstract class ConfiguredFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void rebuildrome$noStrayLava(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (generator instanceof MareGenerator && MareGenerator.unwanted((ConfiguredFeature<?, ?>) (Object) this, pos)) cir.setReturnValue(false);
    }
}
