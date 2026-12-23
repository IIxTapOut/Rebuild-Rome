package io.github.iixtapout.rebuildrome.captive;

import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Pictures: somebody is held without a battle. */
public final class CaptiveProbe {
    private CaptiveProbe() {}

    public static void hold(ServerLevel level, int colony, String name, String culture, String unit, String faction, int ransom, boolean rests) {
        CaptiveState.get(level).add(colony, new CaptiveState.Captive(UUID.randomUUID(), name, "rebuildrome:" + culture, unit, faction, ransom, rests ? 1e9 : 0));
    }
}
