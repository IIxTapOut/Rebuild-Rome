package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * City planner in the test console: {@code city plan <x> <z> <radius> [variant]}, {@code city wait}, {@code city build <tier> [wall]},
 * {@code city fill <tier> <level>} (sets all buildings at once), {@code city menu|select <lot>|groma}, {@code citycam <x y z  tx ty tz>} relative to the crossing (y above its ground).
 */
final class CityScenes {
    private CityScenes() {}

    static CityState.City city;
    private static boolean supplied;
    static boolean drafting;

    /** Returns false while the command has to be repeated (waiting). */
    static boolean run(ServerLevel level, String[] a) {
        switch (a[1]) {
            case "shapes" -> CityCatalog.INSTANCE.buildings().join().forEach((id, b) -> RebuildRome.LOGGER.info("[Shape] {} {}", id, b.shape()));
            case "plan" -> {
                int x = Integer.parseInt(a[2]), z = Integer.parseInt(a[3]);
                level.getChunk(x >> 4, z >> 4);
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                city = null;
                drafting = true;
                long t = System.nanoTime();
                CityService.propose(level, at, Integer.parseInt(a[4]), a.length > 5 ? Integer.parseInt(a[5]) : 0, -1, (d, c) -> {
                    city = c;
                    drafting = false;
                    RebuildRome.LOGGER.info("[City] planned in {} ms: {}", (System.nanoTime() - t) / 1_000_000, c == null ? "nothing" : c.plan.lots.size() + " lots");
                });
            }
            case "wait" -> { return !drafting; }
            case "menu" -> {                                                 // the map of the last plan, as at the groma
                if (city == null) break;
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                io.github.iixtapout.rebuildrome.city.CityMenu.open(p, city.groma);
            }
            case "accept" -> {                                               // as the button does; builders get their material for nothing
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                if (!supplied) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
                    if (e.getServer().getTickCount() % 20 != 7 || city == null || city.colony < 0) return;
                    var given = io.github.iixtapout.rebuildrome.integration.Integrations.colonies().supplyForTest(e.getServer().overworld(), city.colony);
                    if (!given.isEmpty()) io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.info("[City] handed out: {}", given);
                });
                supplied = true;
                io.github.iixtapout.rebuildrome.city.CityMenu.accept(p, city);
            }
            case "report" -> {                                               // how far the builders are
                var c = io.github.iixtapout.rebuildrome.integration.Integrations.colonies();
                var s = new java.util.TreeMap<String, Integer>();
                for (int i = 0; i < city.plan.lots.size(); i++) s.merge(city.lot(i).name(), 1, Integer::sum);
                io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.info("[City] day time {}: {}, orders {}, {}", level.getGameTime(), s, c.structureOrders(level, city.colony).size(),
                        c.buildings(level, city.colony).stream().map(b -> b.hut().replace("minecolonies:blockhut", "") + " " + b.level()).toList());
            }
            case "select" -> Minecraft.getInstance().execute(() -> io.github.iixtapout.rebuildrome.client.CityPlanScreen.devSelect(Integer.parseInt(a[2])));
            case "groma" -> level.setBlockAndUpdate(city.groma, io.github.iixtapout.rebuildrome.core.RRRegistries.GROMA.get().defaultBlockState());
            case "build" -> CityService.carryOut(level, city, Integer.parseInt(a[2]), a.length > 3);
            case "fill" -> RebuildRome.LOGGER.info("[City] {} buildings", CityService.fill(level, city, Integer.parseInt(a[2]), Integer.parseInt(a[3])));
            default -> RebuildRome.LOGGER.warn("[City] unknown: {}", a[1]);
        }
        return true;
    }

    /** Camera command for a view given relative to the crossing. */
    static void camera(Minecraft mc, String[] c) {
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(c[i]);
        int y = city.plan.level[city.plan.cz * city.plan.w + city.plan.cx];
        Vec3 o = new Vec3(city.x0 + city.plan.cx + 0.5, y + 1, city.z0 + city.plan.cz + 0.5);
        double x = o.x + v[0], yy = o.y + v[1], z = o.z + v[2], dx = v[3] - v[0], dy = v[4] - v[1], dz = v[5] - v[2];
        mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, yy - mc.player.getEyeHeight(), z,
                Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
    }
}
