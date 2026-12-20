package io.github.iixtapout.rebuildrome.integration;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import net.neoforged.fml.ModList;

/**
 * Single place where optional mod integrations are detected and bound.
 * Integration classes are only touched (class-loaded) if the target mod is present.
 */
public final class Integrations {
    private static ColonyAccess colonies = ColonyAccess.NONE;
    private static FactionAccess factions = FactionAccess.NONE;

    private Integrations() {}

    public static void init() {
        if (ModList.get().isLoaded("minecolonies")) {
            colonies = io.github.iixtapout.rebuildrome.integration.minecolonies.MineColoniesIntegration.create();
            RebuildRome.LOGGER.info("MineColonies integration active");
        }
        if (ModList.get().isLoaded("recruits")) {
            factions = io.github.iixtapout.rebuildrome.integration.recruits.RecruitsIntegration.create();
            RebuildRome.LOGGER.info("Recruits integration active");
        }
    }

    public static ColonyAccess colonies() { return colonies; }
    public static FactionAccess factions() { return factions; }
}
