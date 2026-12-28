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

    // --- The drawn world (docs/projekte/mare-nostrum.md) ---
    public static final ModConfigSpec.BooleanValue PLACE_NAMES = BUILDER
            .comment("Mare Nostrum: the name of a sea, a river, a mountain range, a country or a town is shown when somebody gets there for the first time.")
            .define("mare.placeNames", true);

    // --- Rome (docs/systeme/rom.md) ---
    public static final ModConfigSpec.BooleanValue ROME = BUILDER
            .comment("Rome itself lies in the world, near the start: the largest city of all, with the senate. Off = the world knows no Rome but the one you build.")
            .define("rome.enabled", true);
    public static final ModConfigSpec.BooleanValue ROME_START = BUILDER
            .comment("New worlds begin before the gates of Rome.")
            .define("rome.startAtTheGates", true);

    public static final ModConfigSpec.BooleanValue DOMUS = BUILDER
            .comment("Your own house on the Palatine in Rome, built from parts of your choice (docs/systeme/haus-in-rom.md).")
            .define("rome.house", true);
    public static final ModConfigSpec.BooleanValue DOMUS_FREE = BUILDER
            .comment("The house needs no office: every part can be built from the beginning, for its price.")
            .define("rome.houseWithoutOffice", false);
    public static final ModConfigSpec.DoubleValue DOMUS_COST = BUILDER
            .comment("What the parts of the house cost. 0 = nothing.")
            .defineInRange("rome.houseCost", 1.0, 0.0, 10.0);

    // --- Life in Rome (docs/systeme/rom-lebt.md) ---
    public static final ModConfigSpec.BooleanValue ROME_LIFE = BUILDER
            .comment("Rome keeps its calendar: games in the Colosseum, races in the circus, meetings of the senate, sacrifices, market days.")
            .define("rome.life", true);
    public static final ModConfigSpec.DoubleValue ROME_PEOPLE = BUILDER
            .comment("People in the streets of Rome, compared to a city of yours.")
            .defineInRange("rome.people", 1.8, 0.0, 4.0);
    public static final ModConfigSpec.BooleanValue ROME_FIGURES = BUILDER
            .comment("Twelve people of Rome one knows by name: they remember what one does for them, and vote accordingly (docs/systeme/roemer.md).")
            .define("rome.figures", true);
    public static final ModConfigSpec.DoubleValue ROME_RIVAL = BUILDER
            .comment("How strong the rival is who wants the same offices as you. 0 = there is none.")
            .defineInRange("rome.rival", 1.0, 0.0, 3.0);
    public static final ModConfigSpec.BooleanValue ROME_CARRIAGE = BUILDER
            .comment("Wagons that take a player from Rome to his cities and back for a fare (docs/systeme/reisewagen.md).")
            .define("rome.carriage", true);
    public static final ModConfigSpec.BooleanValue SHIPS = BUILDER
            .comment("Merchantmen between the harbours, boats on the rivers and fishermen before the villages of the drawn world (docs/systeme/schiffe.md).")
            .define("mare.ships", true);
    public static final ModConfigSpec.BooleanValue PROVINCES = BUILDER
            .comment("Conquered towns are governed: taxes, soldiers, governors, unrest (docs/systeme/provinzen.md). Off: they simply pay their tribute.")
            .define("diplomacy.provinces", true);
    public static final ModConfigSpec.DoubleValue PROVINCE_UNREST = BUILDER
            .comment("How restless provinces are: 1 = as intended, 0 = nobody ever rises.")
            .defineInRange("diplomacy.provinceUnrest", 1.0, 0.0, 3.0);
    public static final ModConfigSpec.BooleanValue ROME_PLACES = BUILDER
            .comment("Taverns, baths, temples and the library of Rome are good for something (docs/systeme/orte.md).")
            .define("rome.places", true);
    public static final ModConfigSpec.BooleanValue ROME_EXPERTS = BUILDER
            .comment("Centurion, physician, master builder, steward and spy can be hired in Rome (docs/systeme/fachleute.md).")
            .define("rome.experts", true);
    public static final ModConfigSpec.BooleanValue ROME_LUDUS = BUILDER
            .comment("The great school of gladiators in Rome can be bought: men to take on, to train, to send into the Colosseum and to set free (docs/systeme/gladiatorenschule.md).")
            .define("rome.ludus", true);
    public static final ModConfigSpec.BooleanValue ROME_TRACES = BUILDER
            .comment("Statues, fountains and columns of yours in the streets of Rome, your name on an arch, spoils on the Capitol (docs/systeme/spuren.md).")
            .define("rome.traces", true);
    public static final ModConfigSpec.DoubleValue ROME_TRADE = BUILDER
            .comment("What the trading house in Rome pays: 1 = as intended, 0 = it stays closed (docs/systeme/handelshaus.md).")
            .defineInRange("rome.trade", 1.0, 0.0, 3.0);
    public static final ModConfigSpec.DoubleValue ROME_AFFAIRS = BUILDER
            .comment("How often something happens in Rome that asks for your decision: 1 = every three or four days, 0 = never (docs/systeme/ereignisse.md).")
            .defineInRange("rome.affairs", 1.0, 0.0, 3.0);

    // --- The senate (docs/systeme/senat.md); only where there is a Rome ---
    public static final ModConfigSpec.BooleanValue SENATE = BUILDER
            .comment("The senate: standing, tasks, offices and votes. Off = offices come with the stage of your city, as in a world without Rome.")
            .define("senate.enabled", true);
    public static final ModConfigSpec.BooleanValue SENATE_ELECTIONS = BUILDER
            .comment("Offices are given by election. Off = you get them as soon as your city and your standing are enough.")
            .define("senate.elections", true);
    public static final ModConfigSpec.BooleanValue SENATE_MOTIONS = BUILDER
            .comment("What you bring before the senate is voted on. Off = the word of your office is enough.")
            .define("senate.votes", true);
    public static final ModConfigSpec.BooleanValue SENATE_LETTERS = BUILDER
            .comment("Elections and votes can be settled by letter from anywhere. Off = you have to be in Rome for them.")
            .define("senate.byLetter", false);
    public static final ModConfigSpec.BooleanValue SENATE_LENIENT = BUILDER
            .comment("The senate forgives: wars of your own, tasks not done, broken promises and lost legionaries cost no standing.")
            .define("senate.lenient", false);
    public static final ModConfigSpec.BooleanValue CIVIL_WAR = BUILDER
            .comment("A real civil war after the Rubicon: generals take sides, armies march, Rome is fought for from the gate to the forum, and emperors have rivals (docs/systeme/buergerkrieg.md). Off: beating the garrison of Rome is enough.")
            .define("senate.civilWar", true);
    public static final ModConfigSpec.DoubleValue CIVIL_STRENGTH = BUILDER
            .comment("Size of the armies of the civil war: 1 = as intended.")
            .defineInRange("senate.civilStrength", 1.0, 0.25, 2.0);
    public static final ModConfigSpec.DoubleValue CIVIL_USURPERS = BUILDER
            .comment("How often generals rise and senators plot against an emperor: 1 = as intended, 0 = never.")
            .defineInRange("senate.usurpers", 1.0, 0.0, 3.0);
    public static final ModConfigSpec.BooleanValue SENATE_RUBICON = BUILDER
            .comment("A consul can march on Rome and make himself emperor.")
            .define("senate.rubicon", true);
    public static final ModConfigSpec.BooleanValue SENATE_OUTFIT = BUILDER
            .comment("Who is sent to found a city gets a groma, tools, food, some denarii and four soldiers for the first days.")
            .define("senate.outfit", true);
    public static final ModConfigSpec.DoubleValue SENATE_SPEED = BUILDER
            .comment("How fast your standing with the senate grows.")
            .defineInRange("senate.speed", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.IntValue SENATE_WAIT = BUILDER
            .comment("Days between standing for an office and the election.")
            .defineInRange("senate.daysToElection", 1, 0, 10);
    public static final ModConfigSpec.IntValue SETTLEMENT_MIN_SPAWN_DISTANCE = BUILDER
            .comment("No settlements closer than this to the world spawn (room for the player's own city).")
            .defineInRange("settlements.minSpawnDistance", 400, 0, 10000);
    public static final ModConfigSpec.IntValue SETTLEMENT_MIN_COLONY_DISTANCE = BUILDER
            .comment("No AI settlement closer than this to the centre of a player town.")
            .defineInRange("settlements.minColonyDistance", 300, 0, 10000);
    public static final ModConfigSpec.IntValue ARMY_RATION_MINUTES = BUILDER
            .comment("Every this many minutes recruited soldiers with little food get rations from the colony warehouse (Annona).")
            .defineInRange("army.rationIntervalMinutes", 5, 1, 120);
    public static final ModConfigSpec.BooleanValue ARMY_PAY = BUILDER
            .comment("Your soldiers get a small pay every morning, from the warehouse or from your purse. Unpaid men stay, but fight a little worse.")
            .define("army.dailyPay", true);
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
    // --- Small places (docs/systeme/unterwegs.md) ---
    public static final ModConfigSpec.BooleanValue WILD_PLACES = BUILDER
            .comment("Wells, camps, ruins, huts and shrines in the empty country between the towns.")
            .define("wild.enabled", true);
    public static final ModConfigSpec.IntValue WILD_SPACING = BUILDER
            .comment("Size of a world cell in blocks; at most one small place per cell.")
            .defineInRange("wild.spacing", 300, 150, 5000);
    public static final ModConfigSpec.DoubleValue WILD_CHANCE = BUILDER
            .comment("Chance that a cell gets one.")
            .defineInRange("wild.chance", 0.75, 0.0, 1.0);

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
    public static final ModConfigSpec.BooleanValue LIFE_PATROLS = BUILDER
            .comment("Soldiers without a post walk their rounds through the streets of Rome and other capitals; in the player's city those he sends out.")
            .define("life.patrols", true);
    public static final ModConfigSpec.BooleanValue LIFE_VILLAGES = BUILDER
            .comment("People of their own in the villages of other peoples, there while a player is near.")
            .define("life.villages", true);

    // --- Building / placement ---
    public static final ModConfigSpec.DoubleValue BUILD_SPEED = BUILDER
            .comment("How fast the builders of your town work and how fast people move in (1 = a cottage in one to two minutes).")
            .defineInRange("build.speed", 1.0, 0.1, 50.0);
    public static final ModConfigSpec.DoubleValue BUILD_COST = BUILDER
            .comment("Factor on the wood, stone, brick and marble the buildings of your town need.")
            .defineInRange("build.cost", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.IntValue BLOCKS_PER_TICK = BUILDER
            .comment("World edits (terrain + buildings) per server tick done by the placement queue.")
            .defineInRange("build.blocksPerTick", 2048, 64, 65536);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private RRConfig() {}
}
