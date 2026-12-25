package io.github.iixtapout.rebuildrome.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * Leaving a world while land is still being made could hang for ever at "Saving world": told that it has all the time in the world, the
 * game asks one unfinished chunk without a pause whether it may be put away, and never gets round to finishing it. Here every round has an end,
 * and the tasks such a chunk waits for are done right after it: the server itself does not do them, because its time for the tick is already over.
 * (Villages and capitals are built ahead of the player, so land is made more often.)
 */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @Shadow @Final ServerLevel level;

    @ModifyVariable(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"), argsOnly = true)
    private BooleanSupplier rebuildrome$pauseWhileClosing(BooleanSupplier hasMoreTime) {
        if (level.getServer().isRunning()) return hasMoreTime;
        long end = System.nanoTime() + 20_000_000L;
        return () -> System.nanoTime() < end && hasMoreTime.getAsBoolean();
    }

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("TAIL"))
    private void rebuildrome$finishWhileClosing(BooleanSupplier hasMoreTime, CallbackInfo info) {
        if (level.getServer().isRunning()) return;
        long end = System.nanoTime() + 40_000_000L;
        while (System.nanoTime() < end && level.getChunkSource().pollTask()) { }
    }
}
