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
 * City planner in the test console: {@code city plan <x> <z> <radius> [variant]}, {@code city wait}, {@code city pick <x> <z>}, {@code city build <tier> [wall]},
 * {@code city fill <tier> <level>} (sets all buildings at once), {@code city menu|select <lot>|groma}, {@code citycam <x y z  tx ty tz>} relative to the crossing (y above its ground).
 */
final class CityScenes {
    private CityScenes() {}

    static CityState.City city;
    static io.github.iixtapout.rebuildrome.capital.CapitalState.Capital capital;
    private static boolean supplied, asked;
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
            case "pick" -> {                                                 // city pick <x> <z>: the nearest city of a world opened again
                BlockPos at = new BlockPos(Integer.parseInt(a[2]), 0, Integer.parseInt(a[3]));
                city = CityState.get(level).cities().stream().min(java.util.Comparator.comparingDouble(c -> Math.hypot(c.groma.getX() - at.getX(), c.groma.getZ() - at.getZ()))).orElse(null);
                RebuildRome.LOGGER.info("[City] picked {}", city == null ? "nothing" : city.groma + ", " + city.plan.lots.size() + " lots");
            }
            case "capital" -> {                                              // city capital <people> <x> <z> [city]: founds it there (0 0 = where it lies by nature); repeated until it stands
                var st = io.github.iixtapout.rebuildrome.capital.CapitalState.get(level);
                int x = Integer.parseInt(a[3]), z = Integer.parseInt(a[4]);
                capital = st.of(a[2]);
                if (capital == null && x == 0 && z == 0) return false;            // still being looked for
                if (capital == null || capital.phase == io.github.iixtapout.rebuildrome.capital.CapitalState.Phase.SITE)
                    capital = io.github.iixtapout.rebuildrome.capital.CapitalService.found(level, a[2], x == 0 && z == 0 || asked ? capital.site : new BlockPos(x, 64, z));
                asked = true;
                boolean stands = capital.settlement != null;
                if (stands) city = CityState.get(level).of(capital.settlement);
                return a.length > 5 ? stands : capital.wonderBuilt || capital.phase == io.github.iixtapout.rebuildrome.capital.CapitalState.Phase.NOWHERE;
            }
            case "audience" -> io.github.iixtapout.rebuildrome.capital.RulerService.audience(level.getServer().getPlayerList().getPlayers().get(0), capital.settlement);
            case "menu" -> {                                                 // the map of the last plan, as at the groma
                if (city == null) break;
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                io.github.iixtapout.rebuildrome.city.CityMenu.open(p, city.groma);
            }
            case "stock" -> {                                                // full storehouse and purse
                var goods = io.github.iixtapout.rebuildrome.industry.IndustryState.get(level).of(city.colony).goods;
                io.github.iixtapout.rebuildrome.industry.Industry.Registry.INSTANCE.all().forEach(i -> i.products().keySet().forEach(g -> goods.put(g, 16000.0)));
                goods.put(io.github.iixtapout.rebuildrome.town.TownService.COIN, 5000.0);
            }
            case "accept" -> io.github.iixtapout.rebuildrome.city.CityMenu.accept(level.getServer().getPlayerList().getPlayers().get(0), city);
            case "order" -> {                                                // city order <path> [level]: that building, or its next level, on the first lot for it
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                for (int i = 0; i < city.plan.lots.size(); i++) if (city.plan.lots.get(i).wish().id().endsWith(a[2]) && city.lot(i) == CityState.Lot.OPEN) {
                    RebuildRome.LOGGER.info("[City] {}: {}", a[2], io.github.iixtapout.rebuildrome.city.CityOrders.order(level, city, i, p));
                    break;
                }
            }
            case "finish" -> io.github.iixtapout.rebuildrome.town.TownService.finishAll(level, io.github.iixtapout.rebuildrome.city.CityOrders.town(level, city));
            case "live" -> io.github.iixtapout.rebuildrome.town.TownService.live(level, io.github.iixtapout.rebuildrome.city.CityOrders.town(level, city), Double.parseDouble(a[2]));
            case "report" -> {                                               // how far the builders are
                var t = io.github.iixtapout.rebuildrome.city.CityOrders.town(level, city);
                var s = new java.util.TreeMap<String, Integer>();
                for (int i = 0; i < city.plan.lots.size(); i++) s.merge(city.lot(i).name(), 1, Integer::sum);
                RebuildRome.LOGGER.info("[City] day time {}: {}, sites {}, {}", level.getGameTime(), s, t == null ? "-" : t.sites.stream().map(x -> x.house.path + " " + Math.round(100 * x.done / x.needs) + "%").toList(),
                        t == null ? "-" : t.houses.stream().map(h -> h.path + " " + h.level).toList());
            }
            case "lots" -> {                                                 // what stands or grows on every lot
                for (int i = 0; i < city.plan.lots.size(); i++) {
                    var l = city.plan.lots.get(i);
                    RebuildRome.LOGGER.info("[City] lot {} ring {} {} {} level {} {} {}", i, l.tier(), l.wish().id(), l.rect(), l.level(), city.lot(i), io.github.iixtapout.rebuildrome.city.LotGreen.describe(level, city, i));
                }
                RebuildRome.LOGGER.info("[City] opened {}", city.opened);
            }
            case "select" -> Minecraft.getInstance().execute(() -> io.github.iixtapout.rebuildrome.client.TownScreen.devSelect(a.length > 2 ? a[2] : ""));
            case "groma" -> level.setBlockAndUpdate(city.groma, io.github.iixtapout.rebuildrome.core.RRRegistries.GROMA.get().defaultBlockState());
            case "build" -> CityService.carryOut(level, city, Integer.parseInt(a[2]), a.length > 3);
            case "fill" -> RebuildRome.LOGGER.info("[City] {} buildings", CityService.fill(level, city, Integer.parseInt(a[2]), Integer.parseInt(a[3])));
            case "people" -> {                                               // who is about
                var k = LifeService.crowd(city);
                if (k == null) RebuildRome.LOGGER.info("[Life] nobody");
                else { k.people().forEach(m -> RebuildRome.LOGGER.info("[Life] {}", m.describe())); RebuildRome.LOGGER.info("[Life] {} people, {} doors, {} µs per tick", k.people().size(), k.doors().size(), k.cost()); }
            }
            case "folk" -> {                                                 // city folk <number> <distance> [height]: looks at a villager of the village the player is in
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                var v = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).nearest(p.blockPosition(), 200).orElse(null);
                var k = v == null ? null : LifeService.crowd(v.id());
                if (k == null || k.people().isEmpty()) return false;
                var l = k.people().stream().filter(m -> !m.isInside()).toList();
                RebuildRome.LOGGER.info("[Life] {}: {} people, {} outside, {} doors, {} µs per tick", v.name(), k.people().size(), l.size(), k.doors().size(), k.cost());
                if (l.size() > Integer.parseInt(a[2])) look(level, p, l.get(Integer.parseInt(a[2])), Double.parseDouble(a[3]), a.length > 4 ? Double.parseDouble(a[4]) : 1.9);
            }
            case "watch" -> {                                                // watch <SIT|TALK|…|role|citizen> <number> <distance> [height]: looks at somebody from where he can be seen
                var p = level.getServer().getPlayerList().getPlayers().get(0);
                var k = LifeService.crowd(city);
                if (k == null) return false;
                java.util.List<net.minecraft.world.entity.Entity> l = new java.util.ArrayList<>();
                if (a[2].equals("xcitizen")) level.getAllEntities().forEach(e -> { if (e.getType().toString().contains("citizen") && (e.getVehicle() != null || e.getDeltaMovement().horizontalDistance() < 0.01)) l.add(e); });
                else for (var m : k.people()) if (!m.isInside() && (m.pose().name().equals(a[2]) || m.role().name().equals(a[2]) || m.wardrobe().name().equals(a[2]) || m.regular() != null && m.regular().startsWith(a[2]))) l.add(m);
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
    /** incam &lt;part of the name&gt;[#n] x y z  tx ty tz: camera inside a building of the city, in the coordinates of its blueprint. */
    static void inside(Minecraft mc, String[] c) {
        String[] name = c[0].split("#");
        int nth = name.length > 1 ? Integer.parseInt(name[1]) : 0;
        if (name[0].equals("gate")) {                                        // the gate stands at 0 0, the land outside begins towards +z
            var g = city.plan.wall.gates().get(nth % city.plan.wall.gates().size());
            double[] v = new double[6];
            for (int k = 0; k < 6; k += 3) {
                double x = Double.parseDouble(c[1 + k]), z = Double.parseDouble(c[3 + k]);
                for (int t = 0; t < (g.side() - 2 & 3); t++) { double n = -z; z = x; x = n; }
                v[k] = city.x0 + g.x() + 0.5 + x;
                v[k + 1] = city.plan.level[g.z() * city.plan.w + g.x()] + Double.parseDouble(c[2 + k]);
                v[k + 2] = city.z0 + g.z() + 0.5 + z;
            }
            look(mc, v[0], v[1], v[2], v[3] - v[0], v[4] - v[1], v[5] - v[2]);
            return;
        }
        var all = CityCatalog.INSTANCE.buildings().join();
        for (int i = 0; i < city.plan.lots.size(); i++) {
            var lot = city.plan.lots.get(i);
            if (!lot.wish().id().contains(name[0]) || nth-- > 0) continue;
            var b = all.get(lot.wish().id());
            var bp = io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load(b.pack().path() + "/" + b.entry().path() + (b.entry().leveled() ? "5" : "") + ".blueprint")
                    .or(() -> io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load(b.pack().path() + "/" + b.entry().path() + "3.blueprint")).orElseThrow();
            BlockPos a = CityService.anchor(city, i, b);
            double[] v = new double[6];
            for (int k = 0; k < 6; k += 3) {
                double x = Double.parseDouble(c[1 + k]) - bp.anchor()[0], z = Double.parseDouble(c[3 + k]) - bp.anchor()[2];
                for (int t = 0; t < (lot.turns() & 3); t++) { double n = -z; z = x; x = n; }
                v[k] = a.getX() + 0.5 + x;
                v[k + 1] = a.getY() + Double.parseDouble(c[2 + k]) - bp.anchor()[1];
                v[k + 2] = a.getZ() + 0.5 + z;
            }
            look(mc, v[0], v[1], v[2], v[3] - v[0], v[4] - v[1], v[5] - v[2]);
            return;
        }
        RebuildRome.LOGGER.warn("[City] no building {}", c[0]);
    }

    private static void look(Minecraft mc, double x, double y, double z, double dx, double dy, double dz) {
        mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y - mc.player.getEyeHeight(), z,
                Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
    }

    static void camera(Minecraft mc, String[] c) {
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(c[i]);
        if (c.length > 6) for (int t = 0; t < capital.wonderTurns; t++) for (int k = 0; k < 6; k += 3) { double n = -v[k + 2]; v[k + 2] = v[k]; v[k] = n; }   // turned with it
        Vec3 o = c.length > 6 ? Vec3.atBottomCenterOf(capital.wonder)                // a seventh word: relative to the wonder of the capital
                : new Vec3(city.x0 + city.plan.cx + 0.5, city.plan.level[city.plan.cz * city.plan.w + city.plan.cx] + 1, city.z0 + city.plan.cz + 0.5);
        double x = o.x + v[0], yy = o.y + v[1], z = o.z + v[2], dx = v[3] - v[0], dy = v[4] - v[1], dz = v[5] - v[2];
        look(mc, x, yy, z, dx, dy, dz);
    }
}
