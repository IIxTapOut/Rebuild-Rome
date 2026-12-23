package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.life.LifeService;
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
                    if (!given.isEmpty()) io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.info("[City] handed out {}", given);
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
            case "people" -> {                                               // who is about
                var k = LifeService.crowd(city);
                if (k == null) RebuildRome.LOGGER.info("[Life] nobody");
                else { k.people().forEach(m -> RebuildRome.LOGGER.info("[Life] {}", m.describe())); RebuildRome.LOGGER.info("[Life] {} people, {} doors, {} µs per tick", k.people().size(), k.doors().size(), k.cost()); }
            }
            case "settle" -> {                                               // a colony whose citizens have nothing to do
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                var colonies = io.github.iixtapout.rebuildrome.integration.Integrations.colonies();
                LifeService.guests = colonies.createColonyForTest(level, city.groma.above(3), p, "Roma Otiosa");
                BlockPos square = new BlockPos(city.x0 + city.plan.cx, city.plan.level[city.plan.cz * city.plan.w + city.plan.cx] + 1, city.z0 + city.plan.cz);
                var l = colonies.settleForTest(level, LifeService.guests, Integer.parseInt(a[2]));
                l.forEach(e -> e.moveTo(square.getX() + 0.5, square.getY(), square.getZ() + 0.5));
                RebuildRome.LOGGER.info("[Life] colony {}, {} citizens", LifeService.guests, l.size());
            }
            case "watch" -> {                                                // watch <SIT|TALK|…|role|citizen> <number> <distance> [height]: looks at somebody from where he can be seen
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                var k = LifeService.crowd(city);
                if (k == null) return false;
                java.util.List<net.minecraft.world.entity.Entity> l = new java.util.ArrayList<>();
                if (a[2].equals("citizen")) level.getAllEntities().forEach(e -> { if (e.getType().toString().contains("citizen") && (e.getVehicle() != null || e.getDeltaMovement().horizontalDistance() < 0.01)) l.add(e); });
                else for (var m : k.people()) if (!m.isInside() && (m.pose().name().equals(a[2]) || m.role().name().equals(a[2]) || m.wardrobe().name().equals(a[2]))) l.add(m);
                int n = Integer.parseInt(a[3]);
                if (l.size() <= n) { RebuildRome.LOGGER.info("[Life] only {} {}", l.size(), a[2]); break; }
                look(level, p, l.get(n), Double.parseDouble(a[4]), a.length > 5 ? Double.parseDouble(a[5]) : 1.9);
            }
            default -> RebuildRome.LOGGER.warn("[City] unknown: {}", a[1]);
        }
        return true;
    }

    private static void look(ServerLevel level, net.minecraft.server.level.ServerPlayer p, net.minecraft.world.entity.Entity who, double far, double up) {
        Vec3 to = who.position().add(0, 1, 0);
        for (int k = 0; k < 16; k++) {
            double a = Math.toRadians(who.getYRot() + (k % 2 == 0 ? 1 : -1) * (18 + k * 11));
            Vec3 eye = who.position().add(-Math.sin(a) * far, up, Math.cos(a) * far);
            if (!level.getBlockState(BlockPos.containing(eye)).isAir()) continue;
            if (level.clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
            Vec3 d = to.subtract(eye);
            p.teleportTo(level, eye.x, eye.y - p.getEyeHeight(), eye.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
            return;
        }
        RebuildRome.LOGGER.info("[Life] no clear view");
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
