package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.SettlementService;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;

/**
 * Development-only client automation (enabled with -Drebuildrome.autotest=true, e.g. {@code ./gradlew runClient -Pautotest}).
 * Creates a fresh world, founds a settlement next to the player, flies the camera to fixed viewpoints and saves
 * real in-game screenshots to {@code run/screenshots/autotest_*.png}, then quits. Lets the AI check visuals itself.
 *
 * Culture/tier can be chosen with -Drebuildrome.autotest.culture=greek and -Drebuildrome.autotest.tier=2.
 */
public final class ClientAutotest {
    private static State state = State.WAIT_TITLE;
    private static int ticks;
    private static BlockPos center;
    private static volatile BlockPos menuBoard;
    private static int viewIndex;
    /** {dx, dz, height above the higher of terrain/centre, look-at height offset} – yaw/pitch are computed to face the centre. */
    private static final List<int[]> VIEWS = new ArrayList<>();

    private enum State { WAIT_TITLE, LOADING, FOUNDING, BUILDING, VIEW_MOVE, VIEW_WAIT, MENU, GROWING, GALLERY, GALLERY_SHOT, MAP, CHRONICLE, BANDITS, BANDITS_CLOSE, CARAVAN, ARMY, BATTLE, CASTRA, CASTRA2, CASTRA3, ROAD, ROAD2, ROAD_SIGN, ROAD_NIGHT, ROAD3, CONSOLE, DONE }

    /** -Pscene=gallery: blueprints placed side by side on a levelled strip, one screenshot each. */
    private static final String[] DEFAULT_GALLERY = {
            "rebuildrome/roma/religion/temple", "rebuildrome/roma/civic/forum", "rebuildrome/roma/civic/basilica",
            "rebuildrome/roma/civic/thermae", "rebuildrome/roma/civil/domus1", "rebuildrome/roma/civil/domus3",
            "rebuildrome/roma/civil/domus5", "rebuildrome/roma/civil/insula1", "rebuildrome/roma/civil/insula3",
            "rebuildrome/roma/civil/insula5"};
    /** -Pgallery=path1,path2 overrides the default list (paths without .blueprint). */
    private static final String[] GALLERY = System.getProperty("rebuildrome.autotest.gallery", "").isBlank()
            ? DEFAULT_GALLERY : System.getProperty("rebuildrome.autotest.gallery").split(",");
    private static final List<BlockPos> galleryAnchors = new ArrayList<>();
    private static final List<int[]> gallerySizes = new ArrayList<>();
    private static int galleryIndex;
    private static boolean galleryInside;

    private static boolean growthScene() {
        return System.getProperty("rebuildrome.autotest.scene", "settlement").equals("growth");
    }

    private static int growSteps;
    private static BlockPos banditCamp;
    private static BlockPos caravanPos;
    private static int[] roadView, roadFar, castraView, battleView;
    private static int battleShot;
    private static java.util.List<int[]> armyGroups;
    private static final java.util.List<int[]> armyRiders = new java.util.ArrayList<>();
    private static int armyShot;
    private static boolean banditClose;

    /** -Pscene=map: after the settlement, opens JourneyMap's fullscreen map and takes a screenshot. */
    private static boolean mapScene() {
        return System.getProperty("rebuildrome.autotest.scene", "settlement").equals("map");
    }

    private ClientAutotest() {}

    public static void init() {
        if (!Boolean.getBoolean("rebuildrome.autotest")) return;
        RebuildRome.LOGGER.info("[Autotest] client autotest enabled");
        NeoForge.EVENT_BUS.addListener(ClientAutotest::onScreenInit);
        NeoForge.EVENT_BUS.addListener(ClientAutotest::onClientTick);
        // overview from south-east and north-west, agora at eye level, high overview from the south
        VIEWS.add(new int[]{75, 75, 45, 0});
        VIEWS.add(new int[]{-75, -65, 40, 0});
        VIEWS.add(new int[]{9, 9, 2, 2});
        VIEWS.add(new int[]{0, 110, 90, 0});
        VIEWS.add(new int[]{0, 0, -1, 0}); // special: close-up of the gate guard furthest from the centre
    }

    private static net.minecraft.client.gui.screens.Screen agreed;

    private static void onScreenInit(ScreenEvent.Init.Post event) {
        if (state == State.LOADING && event.getScreen() instanceof net.minecraft.client.gui.screens.BackupConfirmScreen && event.getScreen() != agreed) {     // an old world: "I know what I am doing"
            agreed = event.getScreen();                                      // once: a screen can be set up again, and two servers in one world ruin it
            var buttons = event.getListenersList().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).toList();
            if (buttons.size() > 1) Minecraft.getInstance().tell(() -> buttons.get(1).onPress());
        }
        if (state != State.WAIT_TITLE || !(event.getScreen() instanceof TitleScreen)) return;
        state = State.LOADING;
        Minecraft mc = Minecraft.getInstance();
        mc.options.hideGui = true;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        mc.options.renderDistance().set(10);
        String old = System.getProperty("rebuildrome.autotest.world", "");
        if (!old.isEmpty()) {                                                // -Pworld=<folder in run/saves>: go on in a world of an earlier run
            mc.createWorldOpenFlows().openWorld(old, () -> mc.setScreen(event.getScreen()));
            return;
        }
        LevelSettings settings = new LevelSettings("autotest-" + System.currentTimeMillis(), GameType.CREATIVE, false,
                Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        long seed = Long.getLong("rebuildrome.autotest.seed", 20261220L);
        WorldOptions options = new WorldOptions(seed, true, false);
        mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, options,
                reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(Boolean.getBoolean("rebuildrome.autotest.mare")
                        ? net.minecraft.resources.ResourceKey.create(Registries.WORLD_PRESET, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("rebuildrome", "mare_nostrum")) : WorldPresets.NORMAL).value().createWorldDimensions(),
                event.getScreen());
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || state == State.WAIT_TITLE || state == State.DONE) return;
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) return;
        ticks++;
        switch (state) {
            case LOADING -> {
                if (ticks == 40) {
                    command(mc, "gamerule doDaylightCycle false");
                    command(mc, "time set 6000");
                    command(mc, "weather clear 100000");
                    command(mc, "gamerule doMobSpawning false");
                    command(mc, "gamemode spectator"); // no gravity: the camera stays where we put it
                }
                if (ticks > 200) {
                    String scene = System.getProperty("rebuildrome.autotest.scene", "settlement");
                    state = scene.equals("recruit") ? State.MENU : scene.equals("gallery") ? State.GALLERY
                            : scene.equals("console") ? State.CONSOLE : State.FOUNDING;
                    ticks = 0;
                }
            }
            case CONSOLE -> { if (AutotestConsole.tick(mc, server)) finish(mc); }
            case GROWING -> {
                // let the settlement grow two tiers (one at a time), then shoot the same view again
                if (ticks == 1) {
                    server.execute(() -> {
                        ServerLevel level = server.overworld();
                        io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).nearest(center, 50)
                                .ifPresent(s -> io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.growNow(level, s));
                    });
                }
                if (ticks > 200 && PlacementQueue.pending() == 0) {
                    growSteps++;
                    ticks = 0;
                    if (growSteps >= 3) { viewIndex = 0; state = State.VIEW_MOVE; }
                }
            }
            case GALLERY -> {
                if (ticks == 1) {
                    server.execute(() -> {
                        ServerLevel level = server.overworld();
                        var sp = server.getPlayerList().getPlayers().get(0);
                        BlockPos p0 = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sp.blockPosition());
                        int y = p0.getY(), x = p0.getX(), z = p0.getZ();
                        // blueprints side by side with 14 blocks between them (big ones get the room they need)
                        var bps = new ArrayList<io.github.iixtapout.rebuildrome.settlement.build.Blueprint>();
                        for (String g : GALLERY) {
                            var bp = io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load(g + ".blueprint");
                            if (bp.isEmpty()) RebuildRome.LOGGER.error("[Autotest] missing blueprint {}", g);
                            else bps.add(bp.get());
                        }
                        int length = 10, depth = 55;
                        for (var bp : bps) { length += bp.sizeX() + 14; depth = Math.max(depth, bp.sizeZ() + 20); }
                        // levelled strip: stone below, grass on top, air above
                        for (int dx = -10; dx < length; dx++)
                            for (int dz = -15; dz < depth; dz++) {
                                for (int dy = -4; dy < 0; dy++) level.setBlock(new BlockPos(x + dx, y + dy, z + dz), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                                level.setBlock(new BlockPos(x + dx, y, z + dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                                for (int dy = 1; dy < 32; dy++) level.setBlock(new BlockPos(x + dx, y + dy, z + dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                            }
                        int cursor = 0;
                        for (var bp : bps) {
                            BlockPos anchor = new BlockPos(x + cursor, y, z);
                            io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.place(level, bp, anchor,
                                    net.minecraft.world.level.block.Rotation.NONE);
                            galleryAnchors.add(anchor);
                            gallerySizes.add(new int[]{bp.sizeX(), bp.sizeY(), bp.sizeZ()});
                            cursor += bp.sizeX() + 14;
                        }
                        RebuildRome.LOGGER.info("[Autotest] gallery placed: {}", galleryAnchors.size());
                    });
                }
                if (ticks > 40 && galleryAnchors.size() == GALLERY.length) { state = State.GALLERY_SHOT; ticks = 0; galleryIndex = 0; }
                if (ticks > 6000) finish(mc);
            }
            case GALLERY_SHOT -> {
                if (galleryIndex > galleryAnchors.size()) { finish(mc); return; }
                boolean topView = galleryIndex == galleryAnchors.size() && GALLERY == DEFAULT_GALLERY; // extra: domus 5 from above
                if (galleryIndex == galleryAnchors.size() && GALLERY != DEFAULT_GALLERY) { finish(mc); return; }
                if (topView && ticks == 1) {
                    BlockPos a = galleryAnchors.get(6);
                    int[] s = gallerySizes.get(6);
                    double cx = a.getX() + s[0] / 2.0, cz = a.getZ() + s[2] / 2.0;
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f %.1f %.1f", cx + 4, a.getY() + 24.0, cz + 14, 165f, 58f));
                }
                if (topView && ticks > 20 && shotWhenReady(mc, 5, "autotest_gallery_domus5_top.png")) { galleryIndex++; ticks = 0; }
                if (topView) return;
                if (ticks == 1) {
                    BlockPos a = galleryAnchors.get(galleryIndex);
                    int[] s = gallerySizes.get(galleryIndex);
                    // from the south-east, a bit above, looking at the building's centre (entrance side = south)
                    double cx = a.getX() + s[0] / 2.0, cz = a.getZ() + s[2] / 2.0, cy = a.getY() + s[1] / 3.0;
                    double dist = Math.max(s[0], s[2]) * 1.0 + 8;
                    double side = galleryInside ? -1 : 1;   // second shot of preview composites: from the inside (north-west)
                    if (GALLERY[galleryIndex].contains("preview")) dist = Math.max(s[0], s[2]) * 0.55 + 8;
                    double camX = cx + side * dist * 0.5, camZ = cz + side * dist * 0.87, camY = a.getY() + Math.max(s[1] * 0.7 + 5, dist * 0.6);
                    float yaw = (float) Math.toDegrees(Math.atan2(-(cx - camX), cz - camZ));
                    float pitch = (float) Math.toDegrees(Math.atan2(camY - cy, Math.hypot(cx - camX, cz - camZ)));
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f %.1f %.1f", camX, camY, camZ, yaw, pitch));
                }
                if (ticks > 20) {
                    String gp = GALLERY[galleryIndex];
                    String name = "autotest_gallery_" + (gp.startsWith("minecolonies/") ? gp.split("/")[1] + "_" : "") + gp.substring(gp.lastIndexOf('/') + 1)
                            + (galleryInside ? "_inside" : "") + ".png";
                    if (shotWhenReady(mc, 5, name)) {
                        if (GALLERY[galleryIndex].contains("preview") && !galleryInside) galleryInside = true;
                        else { galleryInside = false; galleryIndex++; }
                        ticks = 0;
                    }
                }
            }
            case MENU -> {
                if (ticks == 1) {
                    mc.options.hideGui = false;
                    command(mc, "gamemode survival");
                    server.execute(() -> {
                        ServerLevel level = server.overworld();
                        var sp = server.getPlayerList().getPlayers().get(0);
                        var colonies = io.github.iixtapout.rebuildrome.integration.Integrations.colonies();
                        BlockPos p = sp.blockPosition();
                        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
                        int id = colonies.createColonyForTest(level, ground, sp, "Roma Nova");
                        colonies.addBuildingForTest(level, ground.offset(-8, 0, 0), "townhall", 2, sp);
                        colonies.addBuildingForTest(level, ground.offset(8, 0, 0), "barracks", 2, sp);
                        colonies.addBuildingForTest(level, ground.offset(0, 0, 8), "warehouse", 1, sp);
                        colonies.putInStorage(level, id, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 20));
                        colonies.putInStorage(level, id, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER, 6));
                        colonies.putInStorage(level, id, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 4));
                        sp.getInventory().add(new net.minecraft.world.item.ItemStack(io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get(), 12));
                        BlockPos board = ground.offset(0, 0, -3);
                        menuBoard = board;
                        level.setBlockAndUpdate(board, io.github.iixtapout.rebuildrome.core.RRRegistries.RECRUITMENT_BOARD.get().defaultBlockState()
                                .setValue(io.github.iixtapout.rebuildrome.military.recruit.RecruitmentBoardBlock.FACING, net.minecraft.core.Direction.SOUTH));
                        // a few known realms with different relations for the realms tab
                        var athen = io.github.iixtapout.rebuildrome.gametest.DiplomacyGameTests.settlement(level, "greek", "Athenai", ground.offset(420, 0, -180), 3);
                        var korinth = io.github.iixtapout.rebuildrome.gametest.DiplomacyGameTests.settlement(level, "greek", "Korinthos", ground.offset(-300, 0, 520), 2);
                        var alesia = io.github.iixtapout.rebuildrome.gametest.DiplomacyGameTests.settlement(level, "gallic", "Alesia", ground.offset(-900, 0, -200), 2);
                        String pf = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.playerFaction(sp).orElseThrow();
                        var rel = io.github.iixtapout.rebuildrome.diplomacy.Relation.NEUTRAL;
                        io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.set(level, pf, athen.factionId(), rel.withReputation(42).withFlags(false, true, false));
                        io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.set(level, pf, korinth.factionId(), rel.withReputation(-12));
                        io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.set(level, pf, alesia.factionId(), rel.withReputation(-65).withFlags(true, false, false));
                        var ds = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(level);
                        ds.addChronicle(2, "rebuildrome.chronicle.player_trade", sp.getGameProfile().getName(), "Athenai");
                        ds.addChronicle(3, "rebuildrome.chronicle.ai_war", "Korinthos", "Alesia");
                        ds.addChronicle(4, "rebuildrome.chronicle.ai_battle", "Korinthos", "Alesia");
                        ds.addTribute(pf, 12);
                        io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService.open(sp, board);
                    });
                }
                if (ticks == 120) {
                    Screenshot.grab(mc.gameDirectory, "autotest_menu.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                }
                if (ticks == 130) {
                    server.execute(() -> {
                        var sp = server.getPlayerList().getPlayers().get(0);
                        io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService.recruit(sp, menuBoard, "velites");
                        io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService.recruit(sp, menuBoard, "velites");
                        io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService.armyCommand(sp, menuBoard, "rally");
                    });
                }
                if (ticks == 150) io.github.iixtapout.rebuildrome.client.RecruitmentScreen.selectTab(1);
                if (ticks == 200) {
                    Screenshot.grab(mc.gameDirectory, "autotest_legion.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                    io.github.iixtapout.rebuildrome.client.RecruitmentScreen.selectTab(2);
                }
                if (ticks == 215) {
                    Screenshot.grab(mc.gameDirectory, "autotest_realms.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                    io.github.iixtapout.rebuildrome.client.RecruitmentScreen.selectTab(0);
                }
                if (ticks == 225) {
                    mc.setScreen(null);
                    server.execute(() -> {
                        var sp = server.getPlayerList().getPlayers().get(0);
                        BlockPos b = menuBoard;
                        // board faces south, legion forms up south of it: look north from behind the rows
                        sp.teleportTo(sp.serverLevel(), b.getX() + 0.5, b.getY() + 1, b.getZ() + 11.5, 180f, 12f);
                    });
                }
                if (ticks == 400) {
                    Screenshot.grab(mc.gameDirectory, "autotest_board.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                }
                if (ticks == 420) finish(mc);
            }
            case FOUNDING -> {
                if (ticks != 1) return;
                String culture = System.getProperty("rebuildrome.autotest.culture", "greek");
                int tier = Integer.getInteger("rebuildrome.autotest.tier", 2);
                BlockPos origin = mc.player.blockPosition();
                server.execute(() -> {
                    ServerLevel level = server.overworld();
                    for (int r = 0; r <= 6 && center == null; r++) {
                        for (int a = 0; a < Math.max(1, r * 4) && center == null; a++) {
                            double ang = a * Math.PI * 2 / Math.max(1, r * 4);
                            int x = origin.getX() + (int) (Math.cos(ang) * r * 160), z = origin.getZ() + (int) (Math.sin(ang) * r * 160);
                            level.getChunk(x >> 4, z >> 4); // force generation of the centre chunk
                            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                            BlockPos c = new BlockPos(x, y, z);
                            if (level.getBiome(c).is(BiomeTags.IS_OCEAN) || level.getBiome(c).is(BiomeTags.IS_RIVER)) continue;
                            // make sure the whole site is generated before planning
                            for (int cx = (x - 80) >> 4; cx <= (x + 80) >> 4; cx++)
                                for (int cz = (z - 80) >> 4; cz <= (z + 80) >> 4; cz++) level.getChunk(cx, cz);
                            if (SettlementService.found(level, c, culture, tier, 4242L + r * 31 + a, 5).isPresent()) center = c;
                        }
                    }
                    RebuildRome.LOGGER.info("[Autotest] settlement centre: {}", center);
                });
                state = State.BUILDING;
                ticks = 0;
            }
            case BUILDING -> {
                if (center == null) {
                    if (ticks > 2400) { RebuildRome.LOGGER.error("[Autotest] no settlement could be founded"); finish(mc); }
                    return;
                }
                if (ticks == 20) {
                    // keep the area loaded and visible while it is being built
                    command(mc, "tp @s " + center.getX() + " " + (center.getY() + 60) + " " + center.getZ());
                }
                if (ticks > 60 && PlacementQueue.pending() == 0) { state = State.VIEW_MOVE; ticks = 0; }
            }
            case VIEW_MOVE -> {
                if (growthScene() && viewIndex == 1 && growSteps < 3) { state = State.GROWING; ticks = 0; return; }
                if (growthScene() && viewIndex >= 1 && growSteps >= 3) { finish(mc); return; }
                if (mapScene() && viewIndex >= 1) { state = State.MAP; ticks = 0; return; }
                if (System.getProperty("rebuildrome.autotest.scene", "").equals("chronicle") && viewIndex >= 1) { state = State.CHRONICLE; ticks = 0; return; }
                if (System.getProperty("rebuildrome.autotest.scene", "").equals("bandits") && viewIndex >= 1) { state = State.BANDITS; ticks = 0; return; }
                if (System.getProperty("rebuildrome.autotest.scene", "").equals("caravan") && viewIndex >= 1) { state = State.CARAVAN; ticks = 0; return; }
                if (System.getProperty("rebuildrome.autotest.scene", "").equals("castra") && viewIndex >= 1) { state = State.CASTRA; ticks = 0; return; }
                if (System.getProperty("rebuildrome.autotest.scene", "").equals("battle") && viewIndex >= 1) { state = State.BATTLE; ticks = 0; return; }
                if (System.getProperty("rebuildrome.autotest.scene", "").equals("army") && viewIndex >= 1) { state = State.ARMY; ticks = 0; armyShot = 0; return; }
                if (System.getProperty("rebuildrome.autotest.scene", "").startsWith("road") && viewIndex >= 1) { state = State.ROAD; ticks = 0; return; }
                if (viewIndex >= VIEWS.size()) { finish(mc); return; }
                int[] v = VIEWS.get(viewIndex);
                ServerLevel lvl = server.overworld();
                if (v[2] == -1) {
                    var guard = server.submit(() -> lvl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                                    new net.minecraft.world.phys.AABB(center).inflate(90),
                                    m -> io.github.iixtapout.rebuildrome.military.Duty.kind(m).equals("guard"))
                            .stream().max(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(center.getX(), m.getY(), center.getZ())))
                            .map(m -> m.position()).orElse(null)).join();
                    if (guard == null) { viewIndex++; return; }
                    double ddx = center.getX() - guard.x, ddz = center.getZ() - guard.z, len = Math.max(1, Math.hypot(ddx, ddz));
                    double camX = guard.x + ddx / len * 7, camZ = guard.z + ddz / len * 7, camY = guard.y + 2.5;
                    float yaw = (float) Math.toDegrees(Math.atan2(-(guard.x - camX), guard.z - camZ));
                    float pitch = (float) Math.toDegrees(Math.atan2(camY - (guard.y + 1), 7));
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f %.1f %.1f", camX, camY, camZ, yaw, pitch));
                    state = State.VIEW_WAIT;
                    ticks = 0;
                    return;
                }
                int cx = center.getX() + v[0], cz = center.getZ() + v[1];
                int ground = server.submit(() -> lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz)).join();
                int plaza = server.submit(() -> lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ())).join();
                int cy = (v[2] <= 3 ? ground : Math.max(ground, plaza)) + v[2];
                double dx = center.getX() - cx, dz = center.getZ() - cz, dy = cy - (plaza + v[3]);
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float pitch = (float) Math.toDegrees(Math.atan2(dy, Math.max(0.1, Math.hypot(dx, dz))));
                command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d %.1f %.1f", cx, cy, cz, yaw, pitch));
                state = State.VIEW_WAIT;
                ticks = 0;
            }
            case VIEW_WAIT -> {
                String name = growthScene() ? "autotest_growth_" + (growSteps >= 3 ? "after" : "before") + ".png"
                        : "autotest_" + viewIndex + ".png";
                if (ticks > (growthScene() ? 400 : 100) && shotWhenReady(mc, 8, name)) {
                    viewIndex++;
                    state = State.VIEW_MOVE;
                    ticks = 0;
                }
            }
            case BANDITS -> {
                if (ticks == 1) {
                    BlockPos at = center.offset(120, 0, 0);
                    banditCamp = server.submit(() -> {
                        for (int i = 0; i < 12; i++) {
                            var c = io.github.iixtapout.rebuildrome.bandits.BanditService.found(server.overworld(), at.offset(i * 17, 0, (i % 3) * 23), new java.util.Random(i));
                            if (c.isPresent()) return c.get().center;
                        }
                        return null;
                    }).join();
                    if (banditCamp == null) { RebuildRome.LOGGER.error("[Autotest] no bandit camp"); finish(mc); return; }
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d 45 38", banditCamp.getX() + 14, banditCamp.getY() + 14, banditCamp.getZ() - 14));
                }
                if (ticks % 40 == 0 && banditCamp != null) server.execute(() -> {
                    var lvl = server.overworld();
                    for (var c : io.github.iixtapout.rebuildrome.bandits.BanditState.get(lvl).camps())
                        RebuildRome.LOGGER.info("[Autotest] camp {} alive {} difficulty {}", c.center, io.github.iixtapout.rebuildrome.bandits.BanditService.alive(lvl, c), lvl.getDifficulty());
                });
                if (ticks > 60 && banditCamp != null && shotWhenReady(mc, 5, "autotest_bandits.png")) {
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d 18 25", banditCamp.getX() + 2, banditCamp.getY() + 3, banditCamp.getZ() - 6));
                    banditClose = true;
                    ticks = 0;
                    state = State.BANDITS_CLOSE;
                }
            }
            case CARAVAN -> {
                if (ticks == 1) {
                    caravanPos = server.submit(() -> {
                        var lvl = server.overworld();
                        var s = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(lvl).nearest(center, 60).orElse(null);
                        if (s == null) return null;
                        var c = io.github.iixtapout.rebuildrome.trade.caravan.CaravanService.send(lvl, s, null, -1, center.offset(300, 0, 40));
                        return c.fromPos;
                    }).join();
                    if (caravanPos == null) { finish(mc); return; }
                }
                if (ticks == 420) {   // the caravan has left the agora: freeze the world and frame the whole train
                    command(mc, "tick freeze");
                    var at = server.submit(() -> {
                        var all = server.overworld().getEntities((net.minecraft.world.entity.Entity) null,
                                new net.minecraft.world.phys.AABB(center).inflate(400),
                                e -> e.getPersistentData().contains(io.github.iixtapout.rebuildrome.trade.caravan.CaravanService.TAG));
                        if (all.isEmpty()) return null;
                        double x = 0, y = 0, z = 0;
                        for (var e : all) { x += e.getX(); y += e.getY(); z += e.getZ(); }
                        RebuildRome.LOGGER.info("[Autotest] caravan entities {}", all.size());
                        return new net.minecraft.world.phys.Vec3(x / all.size(), y / all.size(), z / all.size());
                    }).join();
                    if (at != null) {
                        caravanPos = BlockPos.containing(at);
                        command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f facing %.1f %.1f %.1f",
                                at.x + 7, at.y + 5, at.z + 7, at.x, at.y + 0.5, at.z));
                    } else {
                        RebuildRome.LOGGER.warn("[Autotest] no caravan found");
                    }
                }
                if (ticks > 440 && shotWhenReady(mc, 4, "autotest_caravan.png")) finish(mc);
            }
            case BATTLE -> {   // Romans against Gauls on a platform: pila, charge, riders in motion
                if (ticks == 1 && battleShot == 0 && battleView == null) {
                    battleView = server.submit(() -> {
                        var lvl = server.overworld();
                        BlockPos base = center.offset(-30, 0, 40).atY(180);
                        for (int dx = -30; dx <= 30; dx++)
                            for (int dz = -20; dz <= 20; dz++)
                                lvl.setBlock(base.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                        return new int[]{base.getX(), base.getY() + 1, base.getZ()};
                    }).join();
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d facing %d %d %d",
                            battleView[0], battleView[1] + 7, battleView[2] + 16, battleView[0], battleView[1], battleView[2]));
                    battleShot = -1;
                }
                if (battleShot == -1) {
                    if (ticks < 40 || !shotWhenReady(mc, 4, "autotest_battle_0.png")) return;
                    server.submit(() -> {
                        var lvl = server.overworld();
                        BlockPos base = new BlockPos(battleView[0], battleView[1] - 1, battleView[2]);
                        String romans = io.github.iixtapout.rebuildrome.integration.Integrations.factions().createAiFaction("Legio Test", "roman").orElse(null);
                        String gauls = io.github.iixtapout.rebuildrome.integration.Integrations.factions().createAiFaction("Arverni Test", "gallic").orElse(null);
                        java.util.Random rnd = new java.util.Random(5);
                        String[][] sides = {{"roman", "hastati", "hastati", "hastati", "praetoriani", "praetoriani", "centurio", "equites", "equites"},
                                {"gallic", "warrior", "warrior", "warrior", "warrior", "soldurii", "soldurii", "noble_rider", "noble_rider"}};
                        for (int sIdx = 0; sIdx < 2; sIdx++) {
                            var def = io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.get(
                                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, sides[sIdx][0])).orElseThrow();
                            int x = sIdx == 0 ? -14 : 14;
                            for (int k = 1; k < sides[sIdx].length; k++) {
                                String id = sides[sIdx][k];
                                var role = def.unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
                                BlockPos at = base.offset(x + (role.mounted() ? (sIdx == 0 ? -4 : 4) : 0), 1, -8 + k * 2);
                                var mob = io.github.iixtapout.rebuildrome.military.Garrison.spawnUnit(lvl, role, at, sIdx == 0 ? romans : gauls);
                                if (mob == null) continue;
                                if (role.mounted()) io.github.iixtapout.rebuildrome.military.Garrison.mount(mob, io.github.iixtapout.rebuildrome.military.Garrison.spawnHorse(lvl, at.offset(1, 0, 0), rnd, role.horse()));
                                RebuildRome.LOGGER.info("[Autotest] battle spawn {} {} team {}", sides[sIdx][0], id, mob.getTeam() == null ? "-" : mob.getTeam().getName());
                                io.github.iixtapout.rebuildrome.integration.Integrations.units().setAggressive(mob);
                            }
                        }
                    }).join();
                    battleShot = 0;
                    ticks = 0;
                    return;
                }
                String[] names = {"autotest_battle_1.png", "autotest_battle_2.png", "autotest_battle_3.png"};
                int[] at = {50, 110, 200};
                for (int n = 0; n < 3; n++)
                    if (battleShot == n && ticks > at[n] && shotWhenReady(mc, 3, names[n])) {
                        battleShot++;
                        server.execute(() -> {
                            var all = server.overworld().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                                    new net.minecraft.world.phys.AABB(new BlockPos(battleView[0], battleView[1], battleView[2])).inflate(40),
                                    m -> m.getPersistentData().contains(io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.UNIT_KEY));
                            java.util.Map<String, Integer> byTeam = new java.util.TreeMap<>();
                            for (var m : all) byTeam.merge(m.getTeam() == null ? "-" : m.getTeam().getName(), 1, Integer::sum);
                            RebuildRome.LOGGER.info("[Autotest] battle alive {}", byTeam);
                        });
                    }
                if (battleShot == 3 && ticks > 210) {
                    // close-up of a rider in motion
                    int[] r = server.submit(() -> {
                        var riders = server.overworld().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                                new net.minecraft.world.phys.AABB(new BlockPos(battleView[0], battleView[1], battleView[2])).inflate(40),
                                m -> m.isPassenger() && m.getPersistentData().contains(io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.UNIT_KEY));
                        RebuildRome.LOGGER.info("[Autotest] battle: {} riders mounted", riders.size());
                        if (riders.isEmpty()) return null;
                        var m = riders.get(0);
                        return new int[]{(int) m.getX(), (int) m.getY(), (int) m.getZ()};
                    }).join();
                    if (r == null) { finish(mc); return; }
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d facing %d %d %d", r[0] + 4, r[1] + 2, r[2] + 4, r[0], r[1] + 1, r[2]));
                    battleShot = 4;
                    ticks = 211;
                }
                if (battleShot == 4 && ticks > 225 && shotWhenReady(mc, 2, "autotest_battle_rider.png")) finish(mc);
            }
            case ARMY -> {   // every unit of every culture in a parade row, five per picture
                if (ticks == 1 && armyGroups == null) {
                    armyGroups = server.submit(() -> {
                        var lvl = server.overworld();
                        // parade ground on a platform in the sky (no water, no terrain in the way)
                        BlockPos base = center.offset(-20, 0, -20).atY(180);
                        int y = 180;
                        for (int dx = -6; dx <= 22; dx++)
                            for (int dz = -6; dz <= 60; dz++)
                                lvl.setBlock(base.offset(dx, 0, dz).atY(y), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                        java.util.List<int[]> groups = new java.util.ArrayList<>();
                        int row = 0;
                        for (String cul : new String[]{"roman", "greek", "gallic", "germanic"}) {
                            var def = io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.get(
                                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, cul)).orElseThrow();
                            var roles = def.unitRoles();
                            for (int g = 0; g < roles.size(); g += 5) {
                                int z = base.getZ() + row * 10;
                                for (int k = g; k < Math.min(roles.size(), g + 5); k++) {
                                    var role = roles.get(k);
                                    BlockPos at = new BlockPos(base.getX() + (k - g) * 3, y + 1, z);
                                    var mob = io.github.iixtapout.rebuildrome.military.Garrison.spawnUnit(lvl, role, at, null);
                                    if (mob == null) continue;
                                    mob.setNoAi(true);
                                    mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                                    mob.setYHeadRot(0);
                                    mob.setYBodyRot(0);
                                    if (role.mounted()) {
                                        var horse = net.minecraft.world.entity.EntityType.HORSE.create(lvl);
                                        horse.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                                        horse.setTamed(true);
                                        horse.equipSaddle(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SADDLE), null);
                                        if (!role.horse().isBlank()) horse.setBodyArmorItem(io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.stack(role.horse()));
                                        horse.setNoAi(true);
                                        lvl.addFreshEntity(horse);
                                        mob.startRiding(horse, true);
                                        armyRiders.add(new int[]{at.getX(), at.getY(), at.getZ()});
                                    }
                                }
                                groups.add(new int[]{base.getX() + 6, y + 1, z});
                                row++;
                            }
                        }
                        return groups;
                    }).join();
                    RebuildRome.LOGGER.info("[Autotest] army: {} groups", armyGroups.size());
                }
                if (armyGroups == null) { finish(mc); return; }
                if (armyShot >= armyGroups.size()) {   // close-ups of the riders (seat, legs, horse armour)
                    int r = armyShot - armyGroups.size();
                    if (r >= armyRiders.size()) { finish(mc); return; }
                    int[] h = armyRiders.get(r);
                    if (ticks == 2) command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %d %.1f facing %.1f %.1f %.1f",
                            h[0] + 3.5, h[1] + 1, h[2] + 3.5, h[0] + 0.5, h[1] + 1.4, h[2] + 0.5));
                    if (ticks > 40 && shotWhenReady(mc, 2, "autotest_army_rider_" + r + ".png")) { armyShot++; ticks = 1; }
                    return;
                }
                int[] g = armyGroups.get(armyShot);
                if (ticks == 2) command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %d %.1f facing %.1f %d %d",
                        g[0] + 0.5, g[1] + 1, g[2] + 7.5, g[0] + 0.5, g[1] + 1, g[2]));
                if (ticks > 50 && shotWhenReady(mc, 3, "autotest_army_" + armyShot + ".png")) { armyShot++; ticks = 1; }
            }
            case CASTRA -> {
                if (ticks == 1) {
                    castraView = server.submit(() -> {
                        var lvl = server.overworld();
                        var sp = server.getPlayerList().getPlayers().get(0);
                        // try spots on a ring 150 blocks out until one is flat and dry enough
                        for (int a = 0; a < 24; a++) {
                            BlockPos site = center.offset((int) (Math.cos(a * Math.PI / 12) * 150), 0, (int) (Math.sin(a * Math.PI / 12) * 150));
                            for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++)
                                lvl.getChunkSource().getChunk((site.getX() >> 4) + cx, (site.getZ() >> 4) + cz, true);
                            int y = io.github.iixtapout.rebuildrome.road.RoadService.realColumn(lvl, site.getX(), site.getZ())[0] + 1;
                            sp.teleportTo(lvl, site.getX() + 0.5, y, site.getZ() + 18.5, 180, 0);   // south of the site, looking north
                            var camp = io.github.iixtapout.rebuildrome.military.field.CastraService.pitch(sp, site.atY(y));
                            if (camp.isPresent()) return new int[]{camp.get().center().getX(), camp.get().center().getY(), camp.get().center().getZ()};
                        }
                        return null;
                    }).join();
                    RebuildRome.LOGGER.info("[Autotest] castra {}", castraView == null ? "none" : castraView[0] + " " + castraView[1] + " " + castraView[2]);
                    if (castraView == null) { finish(mc); return; }
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d facing %d %d %d",
                            castraView[0] + 14, castraView[1] + 14, castraView[2] + 34, castraView[0], castraView[1], castraView[2]));
                }
                if (ticks > 80 && shotWhenReady(mc, 5, "autotest_castra.png")) { state = State.CASTRA2; ticks = 0; }
            }
            case CASTRA2 -> {
                if (ticks == 1) command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d facing %d %d %d",
                        castraView[0] + 5, castraView[1] + 4, castraView[2] + 9, castraView[0], castraView[1] + 1, castraView[2] - 4));
                if (ticks > 40 && shotWhenReady(mc, 4, "autotest_castra_inside.png")) { state = State.CASTRA3; ticks = 0; }
            }
            case CASTRA3 -> {
                if (ticks == 1) command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d facing %d %d %d",
                        castraView[0] + 4, castraView[1] + 1, castraView[2] + 5, castraView[0], castraView[1] + 2, castraView[2]));
                if (ticks > 40 && shotWhenReady(mc, 3, "autotest_castra_signum.png")) finish(mc);
            }
            case ROAD -> {
                if (ticks == 1) {
                    roadView = server.submit(() -> {
                        var lvl = server.overworld();
                        var st = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(lvl).nearest(center, 60).orElse(null);
                        if (st == null) return null;
                        var from = io.github.iixtapout.rebuildrome.road.RoadService.node(lvl, io.github.iixtapout.rebuildrome.road.RoadState.settlementNode(st.id())).orElseThrow();
                        // the highest ground 150–230 blocks away: a road up a hill (serpentines)
                        BlockPos target = center.offset(190, 0, 70);
                        int best = Integer.MIN_VALUE;
                        for (int a = 0; a < 48; a++)
                            for (int rr = 150; rr <= 230; rr += 40) {
                                int x = center.getX() + (int) (Math.cos(a * Math.PI / 24) * rr), z = center.getZ() + (int) (Math.sin(a * Math.PI / 24) * rr);
                                lvl.getChunkSource().getChunk(x >> 4, z >> 4, true);
                                int g = io.github.iixtapout.rebuildrome.road.RoadService.realColumn(lvl, x, z)[0];
                                if (io.github.iixtapout.rebuildrome.road.RoadService.realColumn(lvl, x, z)[1] == Integer.MIN_VALUE && g > best) { best = g; target = new BlockPos(x, g, z); }
                            }
                        if (System.getProperty("rebuildrome.autotest.scene", "").equals("road_hill")) {
                            // an artificial steep mountain (slope ~0.9): the road has to wind up in serpentines
                            BlockPos peak = center.offset(170, 0, 20);
                            int base = io.github.iixtapout.rebuildrome.road.RoadService.realColumn(lvl, peak.getX(), peak.getZ())[0];
                            for (int dx = -75; dx <= 75; dx++)
                                for (int dz = -75; dz <= 75; dz++) {
                                    double d = Math.hypot(dx, dz);
                                    if (d > 72) continue;
                                    int top = base + (int) Math.round((72 - d) * 0.9);
                                    int x = peak.getX() + dx, z = peak.getZ() + dz;
                                    lvl.getChunkSource().getChunk(x >> 4, z >> 4, true);
                                    for (int y = top; y > base - 4; y--) {
                                        var bp = new BlockPos(x, y, z);
                                        lvl.setBlock(bp, (y == top ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK
                                                : y > top - 3 ? net.minecraft.world.level.block.Blocks.DIRT : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState(), 2);
                                    }
                                    for (int y = top + 1; y < top + 30; y++) lvl.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                                }
                            target = peak.atY(base + 60);
                            best = base + 60;
                        }
                        RebuildRome.LOGGER.info("[Autotest] road target {} ({} above the settlement)", target, best - center.getY());
                        for (int cx = Math.min(center.getX(), target.getX()) - 48 >> 4; cx <= Math.max(center.getX(), target.getX()) + 48 >> 4; cx++)
                            for (int cz = Math.min(center.getZ(), target.getZ()) - 48 >> 4; cz <= Math.max(center.getZ(), target.getZ()) + 48 >> 4; cz++)
                                lvl.getChunkSource().getChunk(cx, cz, true);
                        var to = io.github.iixtapout.rebuildrome.road.RoadService.pointNode(target, "roman");
                        var road = io.github.iixtapout.rebuildrome.road.RoadService.planNow(lvl, from, to, true).orElse(null);
                        if (road == null) return null;
                        road.finishNow(lvl.getGameTime());
                        io.github.iixtapout.rebuildrome.road.RoadService.schedule(lvl, from,
                                io.github.iixtapout.rebuildrome.road.RoadService.pointNode(center.offset(-600, 0, 450), "greek"), false);
                        RebuildRome.LOGGER.info("[Autotest] road {} points", road.points());
                        int k = road.points() * 2 / 3;
                        return new int[]{road.px[k], lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, road.px[k], road.pz[k]), road.pz[k], road.px[k + 30], road.pz[k + 30]};
                    }).join();
                    if (roadView == null) { RebuildRome.LOGGER.warn("[Autotest] no road"); finish(mc); return; }
                    // walk the camera along so every chunk of the road gets loaded and laid
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d", roadView[0], roadView[1] + 25, roadView[2]));
                }
                if (ticks == 100) {
                    int built = server.submit(() -> io.github.iixtapout.rebuildrome.road.RoadService.build(server.overworld(), 200000)).join();
                    RebuildRome.LOGGER.info("[Autotest] road laid {} edits", built);
                    double dx = roadView[3] - roadView[0], dz = roadView[4] - roadView[2], len = Math.max(1, Math.hypot(dx, dz));
                    // stand beside and behind the road, looking along it
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %d %.1f facing %d %d %d",
                            roadView[0] - dx / len * 14 - dz / len * 7, roadView[1] + 9, roadView[2] - dz / len * 14 + dx / len * 7,
                            roadView[3], roadView[1], roadView[4]));
                }
                if (ticks > 140 && shotWhenReady(mc, 6, "autotest_road.png")) { state = State.ROAD2; ticks = 0; }
            }
            case ROAD2 -> {
                if (ticks == 1) command(mc, String.format(java.util.Locale.ROOT, "tp @s %d %d %d facing %d %d %d",
                        roadView[0] - 30, roadView[1] + 45, roadView[2] - 30, roadView[0] + 10, roadView[1], roadView[2] + 10));
                if (ticks > 40 && shotWhenReady(mc, 6, "autotest_road_top.png")) { state = State.ROAD_SIGN; ticks = 0; }
            }
            case ROAD_SIGN -> {
                if (ticks == 1) {
                    int[] sp = server.submit(() -> {
                        var lvl = server.overworld();
                        var r = io.github.iixtapout.rebuildrome.road.RoadState.get(lvl).roads().get(0);
                        for (int k : new int[]{8, r.points() - 9})
                            for (BlockPos q : BlockPos.betweenClosed(r.px[k] - 7, 40, r.pz[k] - 7, r.px[k] + 7, 140, r.pz[k] + 7))
                                if (lvl.getBlockState(q).is(net.minecraft.world.level.block.Blocks.DARK_OAK_SLAB))
                                    return new int[]{q.getX(), q.getY(), q.getZ(), r.px[k], r.pz[k]};
                        return null;
                    }).join();
                    RebuildRome.LOGGER.info("[Autotest] signpost {}", sp == null ? "missing" : sp[0] + " " + sp[1] + " " + sp[2]);
                    if (sp == null) { state = State.ROAD_NIGHT; ticks = 0; return; }
                    double dx = sp[0] - sp[3], dz = sp[2] - sp[4], len = Math.max(1, Math.hypot(dx, dz));
                    // stand on the road a few blocks before the sign, looking at it
                    // on the road some blocks before the board, looking at it
                    var r0 = server.submit(() -> io.github.iixtapout.rebuildrome.road.RoadState.get(server.overworld()).roads().get(0)).join();
                    int kk = Math.hypot(r0.px[8] - sp[3], r0.pz[8] - sp[4]) < 1 ? 1 : r0.points() - 16;
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %d %.1f facing %d %d %d",
                            r0.x(kk), sp[1] - 2, r0.z(kk), sp[0], sp[1] - 1, sp[2]));
                }
                if (ticks > 40 && shotWhenReady(mc, 4, "autotest_road_sign.png")) { state = State.ROAD_NIGHT; ticks = 0; }
            }
            case ROAD_NIGHT -> {
                if (ticks == 1) {
                    command(mc, "time set 18000");
                    double dx = roadView[3] - roadView[0], dz = roadView[4] - roadView[2], len = Math.max(1, Math.hypot(dx, dz));
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %d %.1f facing %d %d %d",
                            roadView[0] - dx / len * 14 - dz / len * 7, roadView[1] + 9, roadView[2] - dz / len * 14 + dx / len * 7,
                            roadView[3], roadView[1], roadView[4]));
                }
                if (ticks > 60 && shotWhenReady(mc, 6, "autotest_road_night.png")) { command(mc, "time set 6000"); finish(mc); }
            }
            case ROAD3 -> {   // wait for the background planner (long road) before quitting
                var far = server.submit(() -> {
                    var roads = io.github.iixtapout.rebuildrome.road.RoadState.get(server.overworld()).roads();
                    if (roads.size() < 2) return null;
                    var r = roads.get(1);
                    int k = r.points() * 2 / 5;
                    return new int[]{r.px[k], 0, r.pz[k], r.px[k + 25], r.pz[k + 25]};
                }).join();
                if (far != null && roadFar == null) {
                    roadFar = far;
                    ticks = 0;
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %d 160 %d", far[0], far[2]));
                }
                if (roadFar != null && roadFar[1] == 0 && ticks % 20 == 0 && ticks > 0) {
                    int[] ff = roadFar;
                    int y = server.submit(() -> {
                        var r = io.github.iixtapout.rebuildrome.road.RoadState.get(server.overworld()).roads().get(1);
                        int k = r.points() * 2 / 5;
                        if (ticks % 200 == 0) RebuildRome.LOGGER.info("[Autotest] far road laid {}/{} stretches", r.built.cardinality(), r.segments());
                        if (r.ph[k] == Integer.MIN_VALUE) return 0;
                        // prefer a bridge: a laid point over water
                        for (int q = 0; q < r.points() - 30; q++) {
                            if (r.ph[q] == Integer.MIN_VALUE || r.ph[q + 30] == Integer.MIN_VALUE) continue;
                            if (io.github.iixtapout.rebuildrome.road.RoadService.realColumn(server.overworld(), r.px[q], r.pz[q])[1] != Integer.MIN_VALUE) {
                                ff[0] = r.px[q]; ff[2] = r.pz[q]; ff[3] = r.px[q + 12]; ff[4] = r.pz[q + 12];
                                RebuildRome.LOGGER.info("[Autotest] bridge at {} {}", ff[0], ff[2]);
                                return Math.floorDiv(r.ph[q], 2);
                            }
                        }
                        return Math.floorDiv(r.ph[k], 2);
                    }).join();
                    if (y == 0 && ticks < 1200) return;
                    if (ticks < 600 && server.submit(() -> io.github.iixtapout.rebuildrome.road.RoadState.get(server.overworld()).roads().get(1).built.cardinality() < 14).join()) return;
                    far = roadFar;
                    far[1] = y;
                    ticks = 0;
                    double dx = far[3] - far[0], dz = far[4] - far[2], len = Math.max(1, Math.hypot(dx, dz));
                    command(mc, String.format(java.util.Locale.ROOT, "tp @s %.1f %d %.1f facing %d %d %d",
                            far[0] - dx / len * 6 - dz / len * 18, far[1] + 6, far[2] - dz / len * 6 + dx / len * 18, far[3], far[1] - 3, far[4]));
                }
                if (roadFar != null && roadFar[1] != 0 && ticks > 60 && shotWhenReady(mc, 6, "autotest_road_far.png")) finish(mc);
                if (roadFar == null && ticks > 20 * 300) finish(mc);
            }
            case BANDITS_CLOSE -> {
                if (ticks > 60 && shotWhenReady(mc, 3, "autotest_bandits_close.png")) finish(mc);
            }
            case CHRONICLE -> {
                var sp = server.getPlayerList().getPlayers().get(0);
                if (ticks == 1) server.execute(() -> {
                    var ds = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(sp.serverLevel());
                    long day = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(sp.serverLevel());
                    ds.addChronicle(day, "rebuildrome.chronicle.tier_up", "Roma Nova", "#rebuildrome.city_tier.oppidum");
                    ds.addChronicle(day, "rebuildrome.chronicle.monument", "Roma Nova", "#rebuildrome.monument.arcus");
                    ds.addChronicle(day, "rebuildrome.chronicle.ai_war", "Thasos", "Alesia");
                    var stack = new net.minecraft.world.item.ItemStack(io.github.iixtapout.rebuildrome.core.RRRegistries.CHRONICLE.get());
                    sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                });
                if (ticks == 20) server.execute(() -> {
                    RebuildRome.LOGGER.info("[Autotest] chronicle in hand: {}", sp.getMainHandItem());
                    var res = sp.getMainHandItem().use(sp.serverLevel(), sp, net.minecraft.world.InteractionHand.MAIN_HAND);
                    RebuildRome.LOGGER.info("[Autotest] chronicle use: {} pages {}", res.getResult(),
                            sp.getMainHandItem().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT) == null ? -1
                                    : sp.getMainHandItem().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).pages().size());
                });
                if (ticks == 40) RebuildRome.LOGGER.info("[Autotest] client hand {} has content {}", mc.player.getMainHandItem(),
                        mc.player.getMainHandItem().has(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT));
                if (ticks == 60) RebuildRome.LOGGER.info("[Autotest] screen {}", mc.screen);
                if (ticks == 61) Screenshot.grab(mc.gameDirectory, "autotest_chronicle_1.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                if (ticks == 70 && mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen b) b.setPage(1);
                if (ticks == 90) Screenshot.grab(mc.gameDirectory, "autotest_chronicle_2.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                if (ticks == 100 && mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen b) b.setPage(99);
                if (ticks == 120) Screenshot.grab(mc.gameDirectory, "autotest_chronicle_3.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                if (ticks == 130) finish(mc);
            }
            case MAP -> {
                if (ticks == 1 && mc.player != null) {
                    io.github.iixtapout.rebuildrome.map.MapService.send(server.getPlayerList().getPlayers().get(0));
                    command(mc, "tp @s " + (center.getX() + 40) + " " + (center.getY() + 30) + " " + (center.getZ() + 40));
                }
                if (ticks == 460) mc.setScreen(null);          // JourneyMap shows its "what's new" page on first open
                if (ticks == 400 || ticks == 480) {
                    try {   // JourneyMap fullscreen map via its UI manager (dev only, reflection keeps JM optional)
                        Class<?> ui = Class.forName("journeymap.client.ui.UIManager");
                        Object inst = ui.getField("INSTANCE").get(null);
                        ui.getMethod("getOrOpenFullscreenMap").invoke(inst);
                    } catch (ReflectiveOperationException e) {
                        RebuildRome.LOGGER.warn("[Autotest] cannot open JourneyMap: {}", e.toString());
                    }
                }
                if (ticks == 640) Screenshot.grab(mc.gameDirectory, "autotest_map.png", mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                if (ticks == 660) finish(mc);
            }
            default -> { }
        }
    }

    private static int stableTicks;

    /**
     * Takes the screenshot only once every chunk within {@code radius} chunks of the camera has arrived on the client
     * and all its sections near the camera height are compiled, and that has held for 20 ticks (no holes in the
     * picture). Gives up after 90 s and shoots anyway, logging what was missing.
     */
    private static boolean shotWhenReady(Minecraft mc, int radius, String name) {
        int missing = missingSections(mc, Math.min(radius, mc.options.getEffectiveRenderDistance() - 1));
        stableTicks = missing == 0 && mc.levelRenderer.hasRenderedAllSections() ? stableTicks + 1 : 0;
        boolean timeout = ticks > 2400;
        if (ticks % 200 == 0) RebuildRome.LOGGER.info("[Autotest] {}: waiting, missing {}", name, missing);
        if (stableTicks < 20 && !timeout) return false;
        if (timeout) RebuildRome.LOGGER.warn("[Autotest] {}: {} sections still not ready, shooting anyway", name, missing);
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
        stableTicks = 0;
        return true;
    }

    private static java.lang.reflect.Field visibleField;

    /** Chunks in the radius not yet on the client (each counts 100) plus visible sections still uncompiled. */
    private static int missingSections(Minecraft mc, int radius) {
        BlockPos cam = mc.gameRenderer.getMainCamera().getBlockPosition();
        int cx = cam.getX() >> 4, cz = cam.getZ() >> 4;
        int missing = 0;
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (dx * dx + dz * dz > radius * radius) continue;
            if (!mc.level.getChunkSource().hasChunk(cx + dx, cz + dz)) missing += 100;
        }
        try {
            if (visibleField == null) {
                visibleField = net.minecraft.client.renderer.LevelRenderer.class.getDeclaredField("visibleSections");
                visibleField.setAccessible(true);
            }
            for (Object o : (java.util.List<?>) visibleField.get(mc.levelRenderer)) {
                var section = (net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection) o;
                if (section.compiled.get() == net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection.UNCOMPILED) missing++;
            }
        } catch (ReflectiveOperationException e) {
            RebuildRome.LOGGER.warn("[Autotest] cannot read visible sections: {}", e.toString());
        }
        return missing;
    }

    private static int readyTicks, waited;

    /** For the console: true once the chunks around the camera are drawn (or after a minute). */
    static boolean pictureReady(Minecraft mc, int radius) {
        waited++;
        int missing = missingSections(mc, Math.min(radius, mc.options.getEffectiveRenderDistance() - 1));
        readyTicks = missing == 0 && mc.levelRenderer.hasRenderedAllSections() ? readyTicks + 1 : 0;
        if (readyTicks < 15 && waited < 9000) return false;
        RebuildRome.LOGGER.info("[Console] picture ready after {} ticks, {} missing, camera {}", waited, missing, mc.gameRenderer.getMainCamera().getBlockPosition().toShortString());
        readyTicks = 0;
        waited = 0;
        return true;
    }

    private static void command(Minecraft mc, String cmd) {
        mc.player.connection.sendCommand(cmd);
    }

    private static void finish(Minecraft mc) {
        state = State.DONE;
        RebuildRome.LOGGER.info("[Autotest] finished");
        mc.execute(mc::stop);
    }
}
