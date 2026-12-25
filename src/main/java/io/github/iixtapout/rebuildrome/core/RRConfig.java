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
    public static final ModConfigSpec.BooleanValue SETTLEMENTS_ENABLED = BUILDER
            .comment("Generate foreign settlements (Greeks, Barbarians) while exploring.")
            .define("settlements.enabled", true);
    public static final ModConfigSpec.IntValue SETTLEMENT_SPACING = BUILDER
            .comment("Size of a world-generation cell in blocks; at most one settlement per cell.")
            .defineInRange("settlements.spacing", 800, 300, 10000);
    public static final ModConfigSpec.DoubleValue SETTLEMENT_CHANCE = BUILDER
            .comment("Chance that a cell with a suitable biome gets a settlement.")
            .defineInRange("settlements.chance", 0.7, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue CAPITALS = BUILDER
            .comment("Every people has one great capital with the seat of its ruler and a wonder of the world near it")
            .define("settlements.capitals", true);
    public static final ModConfigSpec.IntValue SETTLEMENT_MIN_SPAWN_DISTANCE = BUILDER
            .comment("No settlements closer than this to the world spawn (room for the player's own city).")
            .defineInRange("settlements.minSpawnDistance", 400, 0, 10000);
    public static final ModConfigSpec.IntValue SETTLEMENT_MIN_COLONY_DISTANCE = BUILDER
            .comment("No AI settlement closer than this to the centre of a player colony (MineColonies).")
            .defineInRange("settlements.minColonyDistance", 300, 0, 10000);
    public static final ModConfigSpec.IntValue ARMY_RATION_MINUTES = BUILDER
            .comment("Every this many minutes recruited soldiers with little food get rations from the colony warehouse (Annona).")
            .defineInRange("army.rationIntervalMinutes", 5, 1, 120);
    public static final ModConfigSpec.BooleanValue ARMY_PAY = BUILDER
            .comment("Your soldiers get a small pay every morning, from the warehouse or from your purse. Unpaid men stay, but fight a little worse.")
            .define("army.dailyPay", true);
    public static final ModConfigSpec.BooleanValue SIEGES = BUILDER
            .comment("Walled places shut their gates before an enemy: it takes a battering ram or ladders to get in.")
            .define("siege.gates", true);
    public static final ModConfigSpec.IntValue ARMY_RECOVERY_SECONDS = BUILDER
            .comment("The player's soldiers recover by themselves out of battle: seconds from almost dead to unhurt.")
            .defineInRange("army.recoverySeconds", 60, 5, 3600);
    public static final ModConfigSpec.DoubleValue SETTLEMENT_GROWTH_SPEED = BUILDER
            .defineInRange("settlements.growthSpeed", 1.0, 0.0, 10.0);

    public static final ModConfigSpec.BooleanValue SPAWN_PROTECTION = BUILDER
            .comment("No monsters spawn inside villages and cities (foreign ones and the player's), day or night.")
            .define("settlements.spawnProtection", true);
    public static final ModConfigSpec.IntValue SPAWN_MARGIN = BUILDER
            .comment("Blocks before the walls (or houses) from which monsters may spawn again.")
            .defineInRange("settlements.spawnMargin", 5, 0, 64);
    public static final ModConfigSpec.BooleanValue VILLAGE_REPAIRS = BUILDER
            .comment("The people of foreign villages close the holes explosions leave.")
            .define("settlements.repairs", true);

    // --- Skills of the player (docs/systeme/faehigkeiten.md) ---
    public static final ModConfigSpec.BooleanValue SKILLS_ENABLED = BUILDER
            .comment("Skill tree of the player: glory for defeated enemies buys skills.")
            .define("skills.enabled", true);
    public static final ModConfigSpec.DoubleValue SKILLS_GLORY = BUILDER
            .comment("Factor on all glory gained.")
            .defineInRange("skills.gloryFactor", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue MONSTER_GLORY = BUILDER
            .comment("Additional factor on the glory for monsters (soldiers and bandits not included).")
            .defineInRange("skills.monsterGloryFactor", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue DEED_SPEED = BUILDER
            .comment("How fast skills grow that are earned by deeds (weapon mastery, battles, empire).")
            .defineInRange("skills.deedFactor", 1.0, 0.0, 100.0);

    // --- Bodyguards and horse (docs/systeme/gefolge.md) ---
    public static final ModConfigSpec.DoubleValue RETINUE_XP = BUILDER
            .comment("How fast bodyguards and the own horse rise in rank.")
            .defineInRange("retinue.experienceFactor", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue RETINUE_RECOVERY = BUILDER
            .comment("Factor on the time a wounded bodyguard or horse needs to recover.")
            .defineInRange("retinue.recoveryFactor", 1.0, 0.0, 10.0);

    // --- Money ---
    public static final ModConfigSpec.DoubleValue PRICE_FACTOR = BUILDER
            .comment("Factor on what soldiers and bodyguards cost (denarii and goods).")
            .defineInRange("economy.priceFactor", 1.0, 0.05, 20.0);
    public static final ModConfigSpec.DoubleValue INDUSTRY_FACTOR = BUILDER
            .comment("Factor on what the resource buildings (quarry, brickworks ...) bring per day.")
            .defineInRange("economy.industryFactor", 1.0, 0.0, 50.0);
    public static final ModConfigSpec.DoubleValue REWARD_FACTOR = BUILDER
            .comment("Factor on denarii from orders, escorts, bandits and beaten armies (not from trading).")
            .defineInRange("economy.rewardFactor", 1.0, 0.0, 20.0);

    // --- Bandits ---
    public static final ModConfigSpec.BooleanValue BANDITS_ENABLED = BUILDER
            .comment("Generate bandit camps while exploring.")
            .define("bandits.enabled", true);
    public static final ModConfigSpec.IntValue BANDIT_SPACING = BUILDER
            .comment("Size of a bandit world cell in blocks; at most one camp per cell.")
            .defineInRange("bandits.spacing", 600, 200, 10000);
    public static final ModConfigSpec.DoubleValue BANDIT_CHANCE = BUILDER
            .comment("Chance that a bandit cell gets a camp.")
            .defineInRange("bandits.chance", 0.45, 0.0, 1.0);

    // --- Tombs ---
    public static final ModConfigSpec.BooleanValue TOMBS_ENABLED = BUILDER
            .comment("Generate old tombs and ruins while exploring.")
            .define("tombs.enabled", true);
    public static final ModConfigSpec.IntValue TOMB_SPACING = BUILDER
            .comment("Size of a tomb world cell in blocks; at most one tomb per cell.")
            .defineInRange("tombs.spacing", 700, 250, 10000);
    public static final ModConfigSpec.DoubleValue TOMB_CHANCE = BUILDER
            .comment("Chance that a cell gets a tomb.")
            .defineInRange("tombs.chance", 0.6, 0.0, 1.0);

    // --- People in the streets (docs/systeme/stadtleben.md) ---
    public static final ModConfigSpec.DoubleValue LIFE_FACTOR = BUILDER
            .comment("How many townspeople walk the streets of the player's city; 0 = none.")
            .defineInRange("life.factor", 1.0, 0.0, 3.0);
    public static final ModConfigSpec.IntValue LIFE_MOST = BUILDER
            .comment("Never more townspeople than this at once in one city.")
            .defineInRange("life.most", 45, 0, 150);
    public static final ModConfigSpec.BooleanValue LIFE_CITIZENS = BUILDER
            .comment("Citizens of the colony spend their free time in the squares and gardens (benches, fountains, a chat).")
            .define("life.citizens", true);

    // --- Building / placement ---
    public static final ModConfigSpec.IntValue BLOCKS_PER_TICK = BUILDER
            .comment("World edits (terrain + buildings) per server tick done by the placement queue.")
            .defineInRange("build.blocksPerTick", 2048, 64, 65536);
    public static final ModConfigSpec.BooleanValue PLAYER_BUILDING_TERRAIN = BUILDER
            .comment("Blend the terrain around buildings finished by MineColonies builders.")
            .define("build.playerBuildingTerrainPass", true);

    public static final ModConfigSpec.BooleanValue ONLY_ROMAN_STYLES = BUILDER
            .comment("Show only the building styles of the Roman city (Roma, Byzantine) in the build tool and when founding a colony.")
            .define("build.onlyRomanStyles", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private RRConfig() {}
}
