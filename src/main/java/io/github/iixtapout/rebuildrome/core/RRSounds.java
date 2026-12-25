package io.github.iixtapout.rebuildrome.core;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sounds of the games (made by {@code tools/sounds.py}). */
public final class RRSounds {
    private RRSounds() {}

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, RebuildRome.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MURMUR = of("stage.murmur", 72), CHEER = of("stage.cheer", 96), ROAR = of("stage.roar", 128), GASP = of("stage.gasp", 80), FANFARE = of("stage.fanfare", 128), CHARIOT = of("stage.chariot", 48);

    private static DeferredHolder<SoundEvent, SoundEvent> of(String name, float range) {
        return SOUNDS.register(name, () -> SoundEvent.createFixedRangeEvent(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, name), range));
    }
}
