package io.github.iixtapout.rebuildrome.core;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Common config (rebuildrome-common.toml). Content balancing lives in datapack JSON, not here. */
public final class RRConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // --- Terrain (docs/systeme/terrain.md) ---
    public static final ModConfigSpec.IntValue TERRAIN_MAX_FILL = BUILDER
            .comment("Max. blocks of plain earth fill under a building before a culture podium is used.")
            .defineInRange("terrain.maxFill", 3, 0, 32);
    public static final ModConfigSpec.IntValue TERRAIN_MAX_CUT = BUILDER
            .comment("Max. blocks cut into terrain above the floor level.")
            .defineInRange("terrain.maxCut", 6, 0, 64);
    public static final ModConfigSpec.IntValue TERRAIN_MIN_BLEND = BUILDER
            .defineInRange("terrain.minBlendWidth", 2, 1, 32);
    public static final ModConfigSpec.IntValue TERRAIN_MAX_BLEND = BUILDER
            .defineInRange("terrain.maxBlendWidth", 12, 1, 48);
    public static final ModConfigSpec.IntValue SITE_MAX_HEIGHT_SPAN = BUILDER
            .comment("Building sites with a larger height span inside the footprint are rejected.")
            .defineInRange("terrain.siteMaxHeightSpan", 10, 1, 64);

    // --- Settlements (docs/systeme/siedlungen.md) ---
    public static final ModConfigSpec.IntValue SETTLEMENT_SPACING = BUILDER
            .comment("Average distance in blocks between generated foreign settlements.")
            .defineInRange("settlements.spacing", 1000, 200, 10000);
    public static final ModConfigSpec.DoubleValue SETTLEMENT_GROWTH_SPEED = BUILDER
            .defineInRange("settlements.growthSpeed", 1.0, 0.0, 10.0);

    // --- Building / placement ---
    public static final ModConfigSpec.IntValue BLOCKS_PER_TICK = BUILDER
            .comment("World edits (terrain + buildings) per server tick done by the placement queue.")
            .defineInRange("build.blocksPerTick", 2048, 64, 65536);
    public static final ModConfigSpec.BooleanValue PLAYER_BUILDING_TERRAIN = BUILDER
            .comment("Blend the terrain around buildings finished by MineColonies builders.")
            .define("build.playerBuildingTerrainPass", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private RRConfig() {}
}
