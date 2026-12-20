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
    private static int viewIndex;
    /** {dx, dz, height above the higher of terrain/centre, look-at height offset} – yaw/pitch are computed to face the centre. */
    private static final List<int[]> VIEWS = new ArrayList<>();

    private enum State { WAIT_TITLE, LOADING, FOUNDING, BUILDING, VIEW_MOVE, VIEW_WAIT, DONE }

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

    private static void onScreenInit(ScreenEvent.Init.Post event) {
        if (state != State.WAIT_TITLE || !(event.getScreen() instanceof TitleScreen)) return;
        state = State.LOADING;
        Minecraft mc = Minecraft.getInstance();
        mc.options.hideGui = true;
        mc.options.renderDistance().set(10);
        LevelSettings settings = new LevelSettings("autotest-" + System.currentTimeMillis(), GameType.CREATIVE, false,
                Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        long seed = Long.getLong("rebuildrome.autotest.seed", 20261220L);
        WorldOptions options = new WorldOptions(seed, true, false);
        mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, options,
                reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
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
                if (ticks > 200) { state = State.FOUNDING; ticks = 0; }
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
                            if (SettlementService.found(level, c, culture, tier, 4242L + r * 31 + a, 8).isPresent()) center = c;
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
                boolean ready = mc.levelRenderer.hasRenderedAllSections() && ticks > 100;
                if (ready || ticks > 900) {
                    String name = "autotest_" + viewIndex + ".png";
                    Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> RebuildRome.LOGGER.info("[Autotest] {}", msg.getString()));
                    viewIndex++;
                    state = State.VIEW_MOVE;
                    ticks = 0;
                }
            }
            default -> { }
        }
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
