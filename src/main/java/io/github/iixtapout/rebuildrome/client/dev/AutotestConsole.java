package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.tactics.StancePoses;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Remote-controlled client for looking at things ({@code tools/autotest.sh -Pscene=console}): executes the lines that
 * are appended to {@code run/autotest.cmd} while the game runs, so one start (~2 min) serves many pictures.
 * <pre>
 * scene &lt;name&gt;     prepares a TacticsScenes scene
 * cmd &lt;command&gt;    Minecraft command, e.g. cmd tp @s 0 100 0 facing 5 98 5
 * cam &lt;x y z tx ty tz&gt; camera relative to the scene's origin
 * village &lt;culture&gt; &lt;tier&gt; &lt;dx&gt; &lt;dz&gt;, link, walk, gate &lt;settlement&gt; &lt;n&gt;   (see VillageScenes); vcam &lt;out right up  out right up&gt;
 * gallery &lt;path,path,…&gt; (e.g. thracia/house1 or minecolonies/ancientathens/…; re-reads the files), building &lt;n&gt; then vcam,
 * bcam &lt;n&gt; x y z  tx ty tz: camera in the coordinates of building n, fov &lt;degrees&gt;, clouds on|off
 * bigmap [steps out [x z]]: JourneyMap's big map, as soon as the realms are known
 * army &lt;share of the way&gt; (village 0 against village 1), column (look at the army, then vcam)
 * ready [radius]: waits until the chunks around the camera are drawn; busy: waits until nothing is under construction
 * city … and citycam …: the city planner, see CityScenes
 * auxilia menu|men|captives, tab &lt;n&gt;, entry &lt;n&gt;: auxiliaries and the pages of the recruitment board; arena … and arenacam …: see ArenaScenes; tomb … and tombcam …: see TombScenes
 * wait &lt;ticks&gt;, shot &lt;name&gt;, order &lt;tactic order&gt;, poses (re-reads run/stances.properties), gui on|off, close, quit
 * </pre>
 */
final class AutotestConsole {
    private AutotestConsole() {}

    private static int line, wait, late;
    /** Where the camera has been sent: no picture before it has got there. */
    private static net.minecraft.world.phys.Vec3 seat;

    /** chase <track or moored> <ship> <x> <y> <z> [y looked at]: the camera keeps beside a ship; x to port, z to the bow. */
    private static String[] chase;

    private static boolean chase(Minecraft mc) {
        int n = Integer.parseInt(chase[1]);
        double[] v = new double[chase.length];
        for (int i = 2; i < v.length; i++) v[i] = Double.parseDouble(chase[i]);
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof io.github.iixtapout.rebuildrome.sea.ShipEntity ship) || ship.now() == null) continue;
            var t = ship.track();
            if (chase[0].equals("moored") ? t != null || ship.berth() != n : t == null || !t.name.equals(chase[0]) || ship.number() != n) continue;
            double a = Math.toRadians(ship.getYRot()), x = ship.getX() + v[2] * Math.cos(a) - v[4] * Math.sin(a), z = ship.getZ() + v[2] * Math.sin(a) + v[4] * Math.cos(a), y = 62.9 + v[3], dx = ship.getX() - x, dy = 62.9 + (v.length > 5 ? v[5] : 4) - y, dz = ship.getZ() - z;
            mc.player.setPos(x, y - mc.player.getEyeHeight(), z);
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
            return true;
        }
        return false;
    }

    /** Returns true when the session is over. */
    static boolean tick(Minecraft mc, MinecraftServer server) {
        if (chase != null) chase(mc);
        if (wait-- > 0) return false;
        wait = 0;
        Path file = mc.gameDirectory.toPath().resolve("autotest.cmd");
        List<String> lines;
        try {
            if (!Files.exists(file)) return false;
            lines = Files.readAllLines(file);
        } catch (IOException e) {
            return false;
        }
        while (line < lines.size() && wait <= 0) {
            String s = lines.get(line++).trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            if (!s.startsWith("ready") && !s.startsWith("busy") && !s.startsWith("chase") && !s.startsWith("city capital") && !s.startsWith("road wait")) RebuildRome.LOGGER.info("[Console] {}", s);
            String[] p = s.split(" ", 2);
            String arg = p.length > 1 ? p[1].trim() : "";
            try {
            switch (p[0]) {
                case "scene" -> server.submit(() -> TacticsScenes.prepare(server.overworld(), server.getPlayerList().getPlayers().get(0), arg)).join();
                case "cmd" -> { if (arg.startsWith("tp ")) seat = null; mc.player.connection.sendCommand(arg); }
                case "cam" -> {
                    String[] c = arg.split("\\s+");
                    double[] v = new double[6];
                    for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(c[i]);
                    for (int i = 1; i < 6; i += 3) if (c[i].startsWith("+")) v[i] += Math.max(63, io.github.iixtapout.rebuildrome.mare.MareWorld.map().ground(v[i - 1], v[i + 1]));      // +n = above the drawn ground
                    var o = TacticsScenes.origin;
                    double x = o.x + v[0], y = o.y + v[1], z = o.z + v[2], dx = v[3] - v[0], dy = v[4] - v[1], dz = v[5] - v[2];
                    seat = new net.minecraft.world.phys.Vec3(x, y, z);
                    mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y - mc.player.getEyeHeight(), z,
                            Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
                }
                case "village", "link", "walk", "gate", "centre", "grow", "roadpoint", "gallery", "building", "army", "column" -> server.submit(() -> VillageScenes.run(server.overworld(), server.getPlayerList().getPlayers().get(0), s)).join();
                case "city" -> { if (!server.submit(() -> CityScenes.run(server.overworld(), s.split("\\s+"))).join()) { line--; wait = 20; } }
                case "chase" -> { chase = arg.equals("off") ? null : arg.split("\\s+"); if (chase != null && !chase(mc) && late++ < 1200) { line--; wait = 1; } else { if (chase != null) wait = 6; late = 0; } }
                case "bell" -> server.submit(() -> { var p0 = server.getPlayerList().getPlayers().get(0); if (arg.isEmpty() && p0.getVehicle() instanceof io.github.iixtapout.rebuildrome.sea.ShipEntity ship) io.github.iixtapout.rebuildrome.sea.ShipPassage.open(p0, ship); else io.github.iixtapout.rebuildrome.sea.ShipPassage.bell(p0, arg); }).join();
                case "view" -> mc.options.setCameraType(net.minecraft.client.CameraType.values()[Integer.parseInt(arg)]);
                case "ships" -> {                                                        // ships on|off: the setting; ships cost: what they take
                    if (!arg.equals("cost")) { io.github.iixtapout.rebuildrome.core.RRConfig.SHIPS.set(arg.equals("on")); break; }
                    int n = 0;
                    long all = 0;
                    var cam = mc.gameRenderer.getMainCamera().getPosition();
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof io.github.iixtapout.rebuildrome.sea.ShipEntity ship && ship.now() != null) {
                        for (int k = 0; k < 60; k++) try (var bytes = new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 20)) {
                            var out = net.minecraft.client.renderer.MultiBufferSource.immediate(bytes);
                            var pose = new com.mojang.blaze3d.vertex.PoseStack();
                            pose.translate(ship.getX() - cam.x, ship.getY() - cam.y, ship.getZ() - cam.z);
                            long t0 = System.nanoTime();
                            mc.getEntityRenderDispatcher().getRenderer(ship).render(ship, 0, 0.5f, pose, out, 0xF000F0);
                            if (k >= 20) all += System.nanoTime() - t0;
                        }
                        n++;
                    }
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof io.github.iixtapout.rebuildrome.sea.ShipEntity ship)
                        RebuildRome.LOGGER.info("[Console] ship {} {} at {} {} pose {} time {} ticks {} server time {}", ship.track() == null ? "moored" : ship.track().name, ship.number(), ship.getX(), ship.getZ(), ship.now(), mc.level.getGameTime(), ship.tickCount, server.overworld().getGameTime());
                    RebuildRome.LOGGER.info("[Console] {} ships in sight, {} ms a frame to draw them, {} fps, server {} ms a tick", n, String.format(java.util.Locale.ROOT, "%.3f", all / 40e6), mc.getFps(), String.format(java.util.Locale.ROOT, "%.4f", io.github.iixtapout.rebuildrome.sea.ShipService.cost()));
                }
                case "hour" -> {                                                         // hour <track> <ship> <tick of its round>: turns the clock of the world on until that ship is there
                    String[] g = arg.split("\\s+");
                    var t = io.github.iixtapout.rebuildrome.sea.Seaways.tracks().stream().filter(x -> x.name.equals(g[0])).findFirst().orElseThrow();
                    int k = Integer.parseInt(g[1]);
                    server.submit(() -> {
                        long now = server.overworld().getGameTime(), to = now + Math.floorMod(Long.parseLong(g[2]) - (long) t.hour(k, now), (long) t.period());
                        server.getWorldData().overworldData().setGameTime(to);
                        server.getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(to, server.overworld().getDayTime(), false));
                        RebuildRome.LOGGER.info("[Console] {} {} at {} {}", g[0], k, t.pose(k, to, java.util.List.of()), t.call(k, to));
                    }).join();
                }
                case "shipcam" -> {                                                      // shipcam <track> <ship> <x> <y> <z> [y looked at] [ahead]: beside a ship where she will be in `ahead` ticks; x to port, z to the bow
                    String[] g = arg.split("\\s+");
                    double[] v = new double[g.length];
                    for (int i = 2; i < g.length; i++) v[i] = Double.parseDouble(g[i]);
                    double px, pz;
                    float yaw;
                    if (g[0].equals("moored")) { var m = io.github.iixtapout.rebuildrome.sea.Seaways.moored().get(Integer.parseInt(g[1])); px = m.x(); pz = m.z(); yaw = m.yaw(); }
                    else {
                        var t = io.github.iixtapout.rebuildrome.sea.Seaways.tracks().stream().filter(x -> x.name.equals(g[0])).findFirst().orElseThrow();
                        var q = t.pose(Integer.parseInt(g[1]), server.overworld().getGameTime() + (g.length > 6 ? v[6] : 0), java.util.List.of());
                        px = q.x(); pz = q.z(); yaw = q.yaw();
                    }
                    double a = Math.toRadians(yaw), x = px + v[2] * Math.cos(a) - v[4] * Math.sin(a), z = pz + v[2] * Math.sin(a) + v[4] * Math.cos(a), y = 62.9 + v[3], dx = px - x, dy = 62.9 + (g.length > 5 ? v[5] : 4) - y, dz = pz - z;
                    seat = new net.minecraft.world.phys.Vec3(x, y, z);
                    mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y - mc.player.getEyeHeight(), z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
                }
                case "act" -> { String[] g = arg.split("\\s+"); server.submit(() -> io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.act(server.getPlayerList().getPlayers().get(0), arg)).join(); }
                case "ground" -> {                                                       // ground <x> <z> <n>: where the finished land is not the drawn one, one letter per column
                    String[] g = arg.split("\\s+");
                    int gx = Integer.parseInt(g[0]), gz = Integer.parseInt(g[1]), n = Integer.parseInt(g[2]);
                    var map = io.github.iixtapout.rebuildrome.mare.MareWorld.map();
                    StringBuilder b = new StringBuilder();
                    for (int z = gz; z < gz + n; z++) {
                        b.append('\n').append(String.format("%6d ", z));
                        for (int x = gx; x < gx + n; x++) {
                            int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                            var q = new BlockPos.MutableBlockPos(x, y, z);
                            while (y > 40 && !(mc.level.getBlockState(q.setY(y)).is(net.minecraft.tags.BlockTags.DIRT) || mc.level.getBlockState(q).is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || mc.level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.GRAVEL) || mc.level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.SAND))) y--;
                            int d = y - (int) Math.floor(map.ground(x + 0.5, z + 0.5));
                            b.append(d == 0 ? '.' : d > 0 ? (char) ('0' + Math.min(9, d)) : (char) ('a' - 1 + Math.min(20, -d)));
                        }
                    }
                    RebuildRome.LOGGER.info("[Console] ground {}", b);
                }
                case "wild" -> {                                                         // wild <kind> <x> <z> [turn]: a small place there, the camera before it
                    String[] w = arg.split("\\s+");
                    int wx = Integer.parseInt(w[1]), wz = Integer.parseInt(w[2]);
                    var at = server.submit(() -> io.github.iixtapout.rebuildrome.wild.WildService.found(server.overworld(), new BlockPos(wx, 0, wz), new java.util.Random(5) {
                        @Override public int nextInt(int n) { return n == 4 ? 0 : super.nextInt(n); }
                    }, w[0])).join();
                    RebuildRome.LOGGER.info("[Console] {} at {}", w[0], at);
                    BlockPos b = at.map(io.github.iixtapout.rebuildrome.wild.WildState.Place::at).orElse(new BlockPos(wx, server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz), wz));
                    seat = new net.minecraft.world.phys.Vec3(b.getX() + 13, b.getY() + 10, b.getZ() + 23);
                    mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", seat.x, seat.y - mc.player.getEyeHeight(), seat.z, 150.5, 14.0));
                }
                case "road" -> { if (!server.submit(() -> BridgeScenes.run(server.overworld(), s.split("\\s+"))).join()) { line--; wait = 20; } }
                case "people" -> server.submit(() -> PeopleScenes.run(server.overworld(), server.getPlayerList().getPlayers().get(0), s.split("\\s+"))).join();
                case "lightcheck" -> {                                     // dark spots right beside daylight, as the client and as the server see them
                    BlockPos at = mc.player.blockPosition();
                    int[] here = darkSpots(mc.level, at), there = server.submit(() -> darkSpots(server.overworld(), at)).join();
                    RebuildRome.LOGGER.info("[Console] dark spots beside daylight: client {} of {}, server {} of {}", here[0], here[1], there[0], there[1]);
                }
                case "far" -> { mc.options.renderDistance().set(Integer.parseInt(arg)); mc.options.broadcastOptions(); }       // else the server goes on sending the old distance
                case "scale" -> { mc.options.guiScale().set(Integer.parseInt(arg)); mc.resizeDisplay(); }
                case "free" -> {                                                        // free <path>: that building as a ghost (the page for building freely must be open); free place; free stop
                    if (arg.equals("place")) io.github.iixtapout.rebuildrome.client.FreePlacer.devPlace();
                    else if (arg.equals("stop")) io.github.iixtapout.rebuildrome.client.FreePlacer.stop();
                    else io.github.iixtapout.rebuildrome.client.TownScreen.devFree(arg);
                }
                case "fov" -> mc.options.fov().set(Integer.parseInt(arg));
                case "clouds" -> mc.options.cloudStatus().set(arg.equals("on") ? net.minecraft.client.CloudStatus.FANCY : net.minecraft.client.CloudStatus.OFF);
                case "roads" -> RoadScenes.export(mc.getSingleplayerServer().overworld(), arg);
                case "bigmap" -> { if (!openMap(mc, arg)) { line--; wait = 20; } }
                case "citycam" -> { CityScenes.camera(mc, arg.split("\\s+")); wait = 25; }
                case "incam" -> { CityScenes.inside(mc, arg.split("\\s+")); wait = 25; }
                case "vcam", "bcam" -> {
                    String[] c = arg.split("\\s+");
                    int n = p[0].equals("bcam") ? Integer.parseInt(c[0]) : -1;
                    if (n >= 0) c = java.util.Arrays.copyOfRange(c, 1, c.length);
                    double[] v = java.util.Arrays.stream(c).mapToDouble(Double::parseDouble).toArray();
                    var a = n < 0 ? VillageScenes.at(v[0], v[1], v[2]) : VillageScenes.inBuilding(n, v[0], v[1], v[2]);
                    var b = n < 0 ? VillageScenes.at(v[3], v[4], v[5]) : VillageScenes.inBuilding(n, v[3], v[4], v[5]);
                    double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
                    mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", a.x, a.y - mc.player.getEyeHeight(), a.z,
                            Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
                }
                case "busy" -> { if (server.submit(io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue::pending).join() > 0) { line--; wait = 20; } }
                case "wait" -> wait = Integer.parseInt(arg);
                case "ready" -> { if (seat != null && mc.player.getEyePosition().distanceTo(seat) > 3 && late++ < 7000 || !ClientAutotest.pictureReady(mc, arg.isEmpty() ? 6 : Integer.parseInt(arg))) { line--; wait = 1; } else { late = 0; seat = null; } }
                case "shot" -> Screenshot.grab(mc.gameDirectory, arg + ".png", mc.getMainRenderTarget(), m -> RebuildRome.LOGGER.info("[Console] {}", m.getString()));
                case "order" -> PacketDistributor.sendToServer(new TacticsNetwork.Order(arg));
                case "skill" -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.skill.SkillNetwork.Request(arg));
                case "skillhover" -> io.github.iixtapout.rebuildrome.client.SkillScreen.devHover = arg;
                case "skillpage" -> io.github.iixtapout.rebuildrome.client.SkillScreen.devPage(Integer.parseInt(arg));
                case "retinue" -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.retinue.RetinueNetwork.Order(arg));
                case "retinuehover" -> io.github.iixtapout.rebuildrome.client.RetinueScreen.devHover = arg;
                case "senate" -> { if (arg.isEmpty()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.senate.SenateNetwork.Act("")); else if (arg.startsWith("tab ")) io.github.iixtapout.rebuildrome.client.SenateScreen.devTab(Integer.parseInt(arg.substring(4))); else PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.senate.SenateNetwork.Act(arg)); }
                case "trace" -> {                                                       // trace: the page; trace pick <n> <work>; trace here <work> [office]: in front of the nearest free place, at once; trace arch; trace trophy <people>; trace see <n>
                    String[] w = arg.split(" ");
                    if (arg.startsWith("pick ")) RebuildRome.LOGGER.info("[Console] place {}", io.github.iixtapout.rebuildrome.client.TraceScreen.devPick(Integer.parseInt(w[1]), w[2]));
                    else if (arg.isEmpty() || arg.startsWith("set ") || arg.startsWith("remove ")) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.Act("trace" + (arg.isEmpty() ? "" : " " + arg)));
                    else RebuildRome.LOGGER.info("[Console] trace {}: {}", arg, server.submit(() -> io.github.iixtapout.rebuildrome.rome.traces.TraceConsole.run(server.getPlayerList().getPlayers().get(0), w)).join());
                }
                case "ludus" -> {                                                       // ludus: the page; ludus page <tab> <man> <offer> [free]; the rest see LudusConsole.run
                    String[] w = arg.split(" ");
                    if (arg.startsWith("page ")) io.github.iixtapout.rebuildrome.client.LudusScreen.devPage(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]), w.length > 4);
                    else if (arg.isEmpty()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.Act("ludus"));
                    else RebuildRome.LOGGER.info("[Console] ludus {}: {}", arg, server.submit(() -> io.github.iixtapout.rebuildrome.rome.ludus.LudusConsole.run(server.getPlayerList().getPlayers().get(0), w)).join());
                }
                case "civil" -> {                                                       // civil: the page; civil pick <general>; the rest see CivilConsole.run
                    if (arg.startsWith("pick ")) io.github.iixtapout.rebuildrome.client.CivilScreen.devPick(arg.substring(5));
                    else if (arg.isEmpty() || !server.submit(() -> io.github.iixtapout.rebuildrome.rome.civil.CivilConsole.run(server.getPlayerList().getPlayers().get(0), arg.split(" "))).join())
                        PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.Act("civil" + (arg.isEmpty() ? "" : " " + arg)));
                }
                case "conquer" -> server.submit(() -> {                                 // conquer [n]: the n nearest towns belong to the player now
                    var man = server.getPlayerList().getPlayers().get(0);
                    String own = io.github.iixtapout.rebuildrome.integration.Integrations.factions().ensurePlayerFaction(man).orElse("");
                    io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(server.overworld()).all().stream().filter(town -> town.factionId() != null && !town.factionId().equals(own) && !io.github.iixtapout.rebuildrome.senate.SenateService.isRome(town))
                            .sorted(java.util.Comparator.comparingDouble(town -> town.center().distSqr(man.blockPosition()))).limit(arg.isEmpty() ? 1 : Integer.parseInt(arg)).toList().forEach(town -> {
                                io.github.iixtapout.rebuildrome.diplomacy.ConquestService.conquer(server.overworld(), town, man, own);
                                RebuildRome.LOGGER.info("[Console] conquered {} ({}, tier {}) at {}: {}", town.name(), town.culture(), town.tier(), town.center().toShortString(), town.id());
                            });
                }).join();
                case "haunt" -> {                                                       // haunt <tavern|baths|temple|library>: in front of its door
                    BlockPos at = server.submit(() -> io.github.iixtapout.rebuildrome.rome.places.PlaceService.door(server.getPlayerList().getPlayers().get(0), io.github.iixtapout.rebuildrome.rome.places.Haunt.of(arg))).join();
                    RebuildRome.LOGGER.info("[Console] {} at {}", arg, at);
                    if (at != null) mc.player.connection.sendCommand("tp @s " + at.getX() + " " + (at.getY() + 14) + " " + at.getZ());
                }
                case "travel" -> {                                                      // travel stand <place>: goes to the wagon of a place (-1 = Rome); travel open; travel ride <place>
                    String[] a = arg.split(" ");
                    var man = server.getPlayerList().getPlayers().get(0);
                    if (a[0].equals("stand")) {
                        BlockPos at = server.submit(() -> io.github.iixtapout.rebuildrome.rome.travel.CarriageService.stand(server.overworld(), Integer.parseInt(a[1]))).join();
                        RebuildRome.LOGGER.info("[Console] wagon of {} at {}", a[1], at);
                        if (at != null) mc.player.connection.sendCommand("tp @s " + (at.getX() + 7) + " " + (at.getY() + 2) + " " + (at.getZ() + 5) + " facing " + at.getX() + " " + (at.getY() + 1) + " " + at.getZ());
                    } else if (a[0].equals("open")) server.submit(() -> server.overworld().getEntitiesOfClass(io.github.iixtapout.rebuildrome.rome.travel.Carriage.class, man.getBoundingBox().inflate(20)).stream().findFirst().ifPresent(c -> c.interact(man, net.minecraft.world.InteractionHand.MAIN_HAND))).join();
                    else server.submit(() -> io.github.iixtapout.rebuildrome.rome.travel.CarriageService.ride(man, Integer.parseInt(a[1]))).join();
                }
                case "trade" -> {                                                       // trade <page> <ware> <cargo>; trade act <command>; trade day
                    String[] a = arg.split(" ");
                    var man = server.getPlayerList().getPlayers().get(0);
                    if (a[0].equals("act")) server.submit(() -> io.github.iixtapout.rebuildrome.rome.trade.TradeService.act(man, ("trade " + arg.substring(4)).split(" "))).join();
                    else if (a[0].equals("day")) server.submit(() -> { long d = server.overworld().getDayTime() / 24000 + 1; server.overworld().setDayTime(d * 24000 + 1000); io.github.iixtapout.rebuildrome.rome.trade.TradeService.onNewDay(server.overworld(), d); }).join();
                    else if (a[0].equals("city")) server.submit(() -> {                      // a city of his own 900 blocks away, with full storehouses
                        var l = server.overworld();
                        var at = a.length > 2 ? io.github.iixtapout.rebuildrome.military.Duty.surface(l, Integer.parseInt(a[1]), Integer.parseInt(a[2])) : man.blockPosition().offset(900, 0, 0);
                        int id = io.github.iixtapout.rebuildrome.integration.Integrations.colonies().createColonyForTest(l, at, man, "Nova Roma");
                        var goods = io.github.iixtapout.rebuildrome.industry.IndustryState.get(l).of(id).goods;
                        for (var w : io.github.iixtapout.rebuildrome.rome.trade.Ware.Registry.INSTANCE.all()) goods.put(w.item(), w.pack() * (3.0 + w.id().length()));
                        RebuildRome.LOGGER.info("[Console] city {}", id);
                    }).join();
                    else io.github.iixtapout.rebuildrome.client.TradeScreen.dev(Integer.parseInt(a[0]), Integer.parseInt(a[1]), a.length > 2 ? a[2] : "");
                }
                case "music" -> {                                                       // music; music page; music <piece>
                    if (arg.equals("page")) mc.setScreen(new io.github.iixtapout.rebuildrome.client.music.MusicScreen(null));
                    else if (!arg.isEmpty()) io.github.iixtapout.rebuildrome.client.music.TownMusic.wish(io.github.iixtapout.rebuildrome.music.Tunes.of(arg));
                    RebuildRome.LOGGER.info("[Console] music: {}; server: {}", io.github.iixtapout.rebuildrome.client.music.TownMusic.report(), server.submit(() -> io.github.iixtapout.rebuildrome.music.MusicService.report(server.getPlayerList().getPlayers().get(0))).join());
                }
                case "settings" -> mc.setScreen(new io.github.iixtapout.rebuildrome.client.SettingsScreen(null, arg.equals("rome")));
                case "rome" -> {                                                        // rome <page>; rome start <event>; rome fill <share> <mood>
                    String[] a = arg.split(" ");
                    if (a[0].equals("start")) server.submit(() -> io.github.iixtapout.rebuildrome.rome.life.RomeDays.start(server.overworld(), io.github.iixtapout.rebuildrome.rome.life.Calendar.Event.valueOf(a[1]))).join();
                    else if (a[0].equals("begin")) server.submit(() -> io.github.iixtapout.rebuildrome.rome.affairs.AffairService.begin(server.getPlayerList().getPlayers().get(0), io.github.iixtapout.rebuildrome.rome.affairs.Affair.valueOf(a[1]))).join();
                    else if (a[0].equals("office")) server.submit(() -> io.github.iixtapout.rebuildrome.senate.SenateService.member(server.getPlayerList().getPlayers().get(0)).office = Integer.parseInt(a[1])).join();     // rome office <0–4>
                    else if (a[0].equals("like")) server.submit(() -> { for (var f : io.github.iixtapout.rebuildrome.rome.figures.Figure.values()) io.github.iixtapout.rebuildrome.rome.figures.FigureService.like(server.getPlayerList().getPlayers().get(0), f, Integer.parseInt(a[1])); }).join();     // rome like <by>
                    else if (a[0].equals("senators")) io.github.iixtapout.rebuildrome.client.ProvinceScreen.devChoose();
                    else if (a[0].equals("men")) server.submit(() -> {                       // rome men <n> [victory …]: soldiers and victories for a triumph
                        var sp = server.getPlayerList().getPlayers().get(0);
                        io.github.iixtapout.rebuildrome.senate.SenateService.lend(sp, io.github.iixtapout.rebuildrome.senate.SenateService.member(sp), Integer.parseInt(a[1]));
                        for (int k = 2; k < a.length; k++) io.github.iixtapout.rebuildrome.military.field.TriumphState.get(server.overworld()).owe(sp.getUUID(), a[k]);
                    }).join();
                    else if (a[0].equals("stop")) server.submit(io.github.iixtapout.rebuildrome.rome.life.RomeDays::stop).join();
                    else if (a[0].equals("fill")) server.submit(() -> { for (var e : server.overworld().getAllEntities()) if (e instanceof io.github.iixtapout.rebuildrome.rome.stage.Audience q) { q.fill(Double.parseDouble(a[1])); q.mood(io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood.valueOf(a[2]), 400); } }).join();
                    else PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.Act(arg));
                }
                case "domus" -> {                                                       // domus: the plan; domus pick <slot> [piece]; domus build <slot> <piece>
                    String[] a = arg.split(" ");
                    if (a[0].equals("pick")) io.github.iixtapout.rebuildrome.client.DomusScreen.devPick(a[1], a.length > 2 ? a[2] : null);
                    else if (a[0].equals("free")) io.github.iixtapout.rebuildrome.core.RRConfig.DOMUS_FREE.set(!a[1].equals("0"));       // not saved
                    else PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.domus.DomusNetwork.Act(arg));
                }
                case "mountcard" -> io.github.iixtapout.rebuildrome.client.RetinueScreen.devMount(Integer.parseInt(arg));
                case "stabletab" -> io.github.iixtapout.rebuildrome.client.StableScreen.devTab(Integer.parseInt(arg));
                case "press" -> {                                                       // press <key> <0|1>: e.g. forward, sprint
                    String[] k = arg.split(" ");
                    var o = mc.options;
                    (switch (k[0]) { case "sprint" -> o.keySprint; case "left" -> o.keyLeft; case "right" -> o.keyRight; case "jump" -> o.keyJump; default -> o.keyUp; }).setDown(k[1].equals("1"));
                }
                case "ride" -> server.submit(() -> {
                    var sp = server.getPlayerList().getPlayers().get(0);
                    if (arg.equals("off")) sp.stopRiding();
                    else sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(24),
                                    m -> m instanceof net.minecraft.world.entity.animal.horse.AbstractHorse || io.github.iixtapout.rebuildrome.retinue.RetinueService.of(m) instanceof io.github.iixtapout.rebuildrome.retinue.RetinueState.Companion c && c.def().horse())
                            .stream().min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(sp))).ifPresent(m -> {
                                if (m instanceof net.minecraft.world.entity.animal.horse.AbstractHorse h) h.setTamed(true);
                                sp.startRiding(m, true);
                            });
                }).join();
                case "auxilia" -> server.submit(() -> AuxiliaScenes.run(server.overworld(), server.getPlayerList().getPlayers().get(0), arg)).join();
                case "arena" -> { if (!server.submit(() -> ArenaScenes.run(server.overworld(), server.getPlayerList().getPlayers().get(0), s.split("\\s+"))).join()) { line--; wait = 20; } }
                case "tomb" -> { if (!server.submit(() -> TombScenes.run(server.overworld(), server.getPlayerList().getPlayers().get(0), s.split("\\s+"))).join()) { line--; wait = 20; } }
                case "tombcam" -> TombScenes.camera(mc, arg.split("\\s+"));
                case "arenacam" -> ArenaScenes.camera(mc, arg.split("\\s+"));
                case "entry" -> io.github.iixtapout.rebuildrome.client.RecruitmentScreen.selectEntry(Integer.parseInt(arg));
                case "tab" -> io.github.iixtapout.rebuildrome.client.RecruitmentScreen.selectTab(Integer.parseInt(arg));
                case "legionmenu" -> {                                                   // the legion page with men of every rank, without a colony
                    var t = new net.minecraft.nbt.CompoundTag();
                    var men = new net.minecraft.nbt.ListTag();
                    String[] who = {"triarii", "principes", "sagittarii", "principes", "hastati", "hastati", "velites"}, names = {"Titus", "Gaius", "Varro", "Lucius", "Macer", "", ""};
                    int[] ranks = {3, 2, 2, 1, 1, 0, 0};
                    for (int i = 0; i < who.length; i++) {
                        var s1 = new net.minecraft.nbt.CompoundTag();
                        s1.putString("role", who[i]);
                        s1.putString("name", names[i]);
                        s1.putInt("rank", ranks[i]);
                        s1.putDouble("progress", ranks[i] == 3 ? 1 : 0.15 + 0.13 * i);
                        s1.putFloat("health", 30 - 3 * i);
                        s1.putFloat("maxHealth", 34);
                        s1.putInt("dist", 4 + 3 * i);
                        s1.putInt("food", 3 + i);
                        s1.putBoolean("loaded", true);
                        men.add(s1);
                    }
                    t.put("legion", men);
                    t.putInt("army", 7);
                    t.putInt("armyLimit", 14);
                    t.putInt("pay", 6);
                    t.putInt("warehouseFood", 120);
                    io.github.iixtapout.rebuildrome.client.RecruitmentScreen.show(t);
                    io.github.iixtapout.rebuildrome.client.RecruitmentScreen.selectTab(1);
                }
                case "worksmenu" -> {                                                    // the page of the resource buildings, without a colony
                    var t = new net.minecraft.nbt.CompoundTag();
                    var works = new net.minecraft.nbt.ListTag();
                    int k = 0;
                    for (var i : io.github.iixtapout.rebuildrome.industry.Industry.Registry.INSTANCE.all()) {
                        var w = new net.minecraft.nbt.CompoundTag();
                        w.putString("id", i.id());
                        w.putString("icon", i.icon());
                        w.putInt("count", k == 4 ? 0 : 1 + k % 2);
                        var goods = new net.minecraft.nbt.ListTag();
                        for (var e : i.products().entrySet()) {
                            var g = new net.minecraft.nbt.CompoundTag();
                            g.putString("id", e.getKey());
                            g.putInt("day", (int) (e.getValue() * 1.6 * (1 + k % 2)));
                            g.putInt("stock", k == 4 ? 0 : Math.min(16384, e.getValue() * (7 + 5 * k)));
                            goods.add(g);
                        }
                        w.put("goods", goods);
                        works.add(w);
                        k++;
                    }
                    t.put("works", works);
                    t.putInt("capacity", 16384);
                    t.putInt("storehouses", 1);
                    t.putInt("keep", 640);
                    io.github.iixtapout.rebuildrome.client.RecruitmentScreen.show(t);
                    io.github.iixtapout.rebuildrome.client.RecruitmentScreen.selectTab(3);
                }
                case "marketmenu" -> {                                                   // marketmenu <counter>: the city market, without a colony
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putInt("denarii", 346);
                    t.putDouble("factor", 0.88);
                    t.putInt("off", 12);
                    t.putInt("tier", 2);
                    t.putInt("capacity", 16384);
                    t.putBoolean("rome", true);
                    t.put("groups", io.github.iixtapout.rebuildrome.trade.market.CityMarket.groups(java.util.Map.of("minecraft:stone_bricks", 5376.0, "rebuildrome:marble", 1200.0)));
                    io.github.iixtapout.rebuildrome.client.MarketScreen.show(t);
                    io.github.iixtapout.rebuildrome.client.MarketScreen.select(arg.isEmpty() ? 0 : Integer.parseInt(arg));
                }
                case "forward" -> mc.options.keyUp.setDown(arg.equals("on"));
                case "third" -> mc.options.setCameraType(arg.equals("off") ? net.minecraft.client.CameraType.FIRST_PERSON : arg.equals("front") ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                case "keys" -> { for (var k : mc.options.keyMappings) RebuildRome.LOGGER.info("[Key] {};{};{}", k.getDefaultKey().getName(), k.getKeyModifier(), k.getName()); }
                case "poses" -> StancePoses.loadOverrides(mc.gameDirectory.toPath().resolve("stances.properties"));
                case "gui" -> mc.options.hideGui = !arg.equals("on");
                case "close" -> mc.setScreen(null);
                case "save" -> server.submit(() -> server.saveEverything(false, true, true)).join();
                case "inventory" -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                case "quit" -> { return true; }
                default -> RebuildRome.LOGGER.warn("[Console] unknown command {}", s);
            }
            } catch (RuntimeException e) {                                                      // a typing error must not cost the session
                RebuildRome.LOGGER.error("[Console] {} failed", s, e);
            }
        }
        return false;
    }

    private static int[] darkSpots(net.minecraft.world.level.Level level, BlockPos at) {
        int dark = 0, all = 0;
        var p = new BlockPos.MutableBlockPos();
        for (int x = -60; x <= 60; x++) for (int z = -60; z <= 60; z++) for (int y = -30; y < 30; y++) {
            if (!level.getBlockState(p.set(at.getX() + x, at.getY() + y, at.getZ() + z)).isAir() || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
            all++;
            int own = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, p);
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (level.getBlockState(q).isAir() && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, q) - own > 3) { dark++; break; }
            }
        }
        return new int[]{dark, all};
    }

    /** JourneyMap's big map (reflection: the mod stays optional), zoomed out so many steps and moved to a place. False while no realm is known yet. */
    private static boolean openMap(Minecraft mc, String arg) {
        if (io.github.iixtapout.rebuildrome.client.MapMarkers.realms().isEmpty()) return false;
        String[] a = arg.isBlank() ? new String[0] : arg.split("\\s+");
        try {
            Class<?> ui = Class.forName("journeymap.client.ui.UIManager");
            Object map = ui.getMethod("getOrOpenFullscreenMap").invoke(ui.getField("INSTANCE").get(null));
            for (int i = 0; a.length > 0 && i < Math.abs(Integer.parseInt(a[0])); i++) map.getClass().getMethod(a[0].startsWith("-") ? "zoomIn" : "zoomOut").invoke(map);
            if (a.length > 2) map.getClass().getMethod("centerOn", double.class, double.class).invoke(map, Double.parseDouble(a[1]), Double.parseDouble(a[2]));
        } catch (ReflectiveOperationException e) {
            RebuildRome.LOGGER.warn("[Console] cannot open JourneyMap: {}", e.toString());
        }
        return true;
    }
}
