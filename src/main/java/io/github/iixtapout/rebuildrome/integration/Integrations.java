package io.github.iixtapout.rebuildrome.integration;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.terrain.BuildingTerrainPass;
import net.minecraft.core.BlockPos;
import net.neoforged.fml.ModList;

/**
 * Single place where optional mod integrations are detected and bound.
 * Integration classes are only touched (class-loaded) if the target mod is present.
 */
public final class Integrations {
    private static ColonyAccess colonies = ColonyAccess.NONE;
    private static FactionAccess factions = FactionAccess.NONE;
    private static io.github.iixtapout.rebuildrome.api.UnitAccess units = io.github.iixtapout.rebuildrome.api.UnitAccess.NONE;
    private static io.github.iixtapout.rebuildrome.api.GearAccess gear = io.github.iixtapout.rebuildrome.api.GearAccess.NONE;

    private Integrations() {}

    public static void init() {
        if (ModList.get().isLoaded("minecolonies")) {
            colonies = io.github.iixtapout.rebuildrome.integration.minecolonies.MineColoniesIntegration.create();
            colonies.onBuildingFinished(Integrations::onPlayerBuildingFinished);
            RebuildRome.LOGGER.info("MineColonies integration active");
        }
        if (ModList.get().isLoaded("recruits")) {
            factions = io.github.iixtapout.rebuildrome.integration.recruits.RecruitsIntegration.create();
            units = (io.github.iixtapout.rebuildrome.api.UnitAccess) factions;
            RebuildRome.LOGGER.info("Recruits integration active");
        }
        if (ModList.get().isLoaded("magistuarmory")) {
            gear = io.github.iixtapout.rebuildrome.integration.epicknights.EpicKnightsGear.create();
            RebuildRome.LOGGER.info("Epic Knights integration active (armour decorations)");
        }

    }

    /** Player city: blend the terrain around every finished/upgraded building (docs/systeme/terrain.md). */
    private static void onPlayerBuildingFinished(ColonyAccess.BuildingFinished e) {
        io.github.iixtapout.rebuildrome.skill.SkillService.onBuilt(e.level(), e.colonyId());
        BlockPos min = BlockPos.min(e.corner1(), e.corner2());
        BlockPos max = BlockPos.max(e.corner1(), e.corner2());
        io.github.iixtapout.rebuildrome.city.YardPlants.plant(e.level(), min, max, e.anchor().getY() - 1);
        if (!RRConfig.PLAYER_BUILDING_TERRAIN.get()) return;
        BuildingTerrainPass.schedule(e.level(), min, max, e.anchor().getY() - 1, BuildingTerrainPass.params());
    }

    public static ColonyAccess colonies() { return colonies; }
    public static FactionAccess factions() { return factions; }
    public static io.github.iixtapout.rebuildrome.api.UnitAccess units() { return units; }
    public static io.github.iixtapout.rebuildrome.api.GearAccess gear() { return gear; }
}
