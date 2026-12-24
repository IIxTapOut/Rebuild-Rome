package io.github.iixtapout.rebuildrome.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.BooleanSupplier;

/**
 * Leaving a world while land is still being made could hang for ever at "Saving world": told that it has all the time in the world, the
 * game asks one unfinished chunk without a pause whether it may be put away, and never gets round to finishing it. With a twentieth of
 * a second for each round it does both in turn. (Villages and capitals are built ahead of the player, so land is made more often.)
 */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @Shadow @Final ServerLevel level;

    @ModifyVariable(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"), argsOnly = true)
    private BooleanSupplier rebuildrome$pauseWhileClosing(BooleanSupplier hasMoreTime) {
        if (level.getServer().isRunning()) return hasMoreTime;
        long end = System.nanoTime() + 50_000_000L;
        return () -> System.nanoTime() < end && hasMoreTime.getAsBoolean();
    }
}
