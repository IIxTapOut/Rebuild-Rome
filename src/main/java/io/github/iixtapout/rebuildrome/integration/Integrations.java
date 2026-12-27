package io.github.iixtapout.rebuildrome.integration;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import net.minecraft.core.BlockPos;
import net.neoforged.fml.ModList;

/**
 * Single place where optional mod integrations are detected and bound.
 * Integration classes are only touched (class-loaded) if the target mod is present.
 */
public final class Integrations {
    private static final ColonyAccess colonies = new io.github.iixtapout.rebuildrome.town.Towns();
    private static FactionAccess factions = FactionAccess.NONE;
    private static io.github.iixtapout.rebuildrome.api.UnitAccess units = io.github.iixtapout.rebuildrome.api.UnitAccess.NONE;
    private static io.github.iixtapout.rebuildrome.api.GearAccess gear = io.github.iixtapout.rebuildrome.api.GearAccess.NONE;

    private Integrations() {}

    public static void init() {
        colonies.onBuildingFinished(Integrations::onPlayerBuildingFinished);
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

    /** Flowers and grass for the yard; the ground itself has been laid out before the first stone. */
    private static void onPlayerBuildingFinished(ColonyAccess.BuildingFinished e) {
        io.github.iixtapout.rebuildrome.skill.SkillService.onBuilt(e.level(), e.colonyId());
        BlockPos min = BlockPos.min(e.corner1(), e.corner2()), max = BlockPos.max(e.corner1(), e.corner2());
        io.github.iixtapout.rebuildrome.city.YardPlants.plant(e.level(), min, max, Math.max(min.getY(), e.anchor().getY()));
    }

    public static ColonyAccess colonies() { return colonies; }
    public static FactionAccess factions() { return factions; }
    public static io.github.iixtapout.rebuildrome.api.UnitAccess units() { return units; }
    public static io.github.iixtapout.rebuildrome.api.GearAccess gear() { return gear; }
}
