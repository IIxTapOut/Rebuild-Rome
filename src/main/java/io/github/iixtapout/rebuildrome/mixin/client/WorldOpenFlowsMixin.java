package io.github.iixtapout.rebuildrome.mixin.client;

import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The game warns of "experimental settings" before every new world as soon as any mod adds a landscape or a building to it. Here that says nothing and only frightens. */
@Mixin(WorldOpenFlows.class)
abstract class WorldOpenFlowsMixin {
    @ModifyVariable(method = "confirmWorldCreation", at = @At("HEAD"), argsOnly = true)
    private static boolean rebuildrome$noWarning(boolean skip) { return true; }
}
