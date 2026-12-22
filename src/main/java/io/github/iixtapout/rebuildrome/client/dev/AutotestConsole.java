package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.tactics.StancePoses;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsNetwork;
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
 * gallery &lt;path,path,…&gt; (e.g. thracia/house1; re-reads the files), building &lt;n&gt; then vcam
 * army &lt;share of the way&gt; (village 0 against village 1), column (look at the army, then vcam)
 * ready [radius]: waits until the chunks around the camera are drawn; busy: waits until nothing is under construction
 * wait &lt;ticks&gt;, shot &lt;name&gt;, order &lt;tactic order&gt;, poses (re-reads run/stances.properties), gui on|off, close, quit
 * </pre>
 */
final class AutotestConsole {
    private AutotestConsole() {}

    private static int line, wait;

    /** Returns true when the session is over. */
    static boolean tick(Minecraft mc, MinecraftServer server) {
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
            if (!s.startsWith("ready") && !s.startsWith("busy")) RebuildRome.LOGGER.info("[Console] {}", s);
            String[] p = s.split(" ", 2);
            String arg = p.length > 1 ? p[1].trim() : "";
            switch (p[0]) {
                case "scene" -> server.submit(() -> TacticsScenes.prepare(server.overworld(), server.getPlayerList().getPlayers().get(0), arg)).join();
                case "cmd" -> mc.player.connection.sendCommand(arg);
                case "cam" -> {
                    String[] c = arg.split("\\s+");
                    double[] v = new double[6];
                    for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(c[i]);
                    var o = TacticsScenes.origin;
                    double x = o.x + v[0], y = o.y + v[1], z = o.z + v[2], dx = v[3] - v[0], dy = v[4] - v[1], dz = v[5] - v[2];
                    mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y - mc.player.getEyeHeight(), z,
                            Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
                }
                case "village", "link", "walk", "gate", "centre", "grow", "roadpoint", "gallery", "building", "army", "column" -> server.submit(() -> VillageScenes.run(server.overworld(), server.getPlayerList().getPlayers().get(0), s)).join();
                case "vcam" -> {
                    String[] c = arg.split("\\s+");
                    var a = VillageScenes.at(Double.parseDouble(c[0]), Double.parseDouble(c[1]), Double.parseDouble(c[2]));
                    var b = VillageScenes.at(Double.parseDouble(c[3]), Double.parseDouble(c[4]), Double.parseDouble(c[5]));
                    double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
                    mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", a.x, a.y - mc.player.getEyeHeight(), a.z,
                            Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
                }
                case "busy" -> { if (io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.pending() > 0) { line--; wait = 20; } }
                case "wait" -> wait = Integer.parseInt(arg);
                case "ready" -> { if (!ClientAutotest.pictureReady(mc, arg.isEmpty() ? 6 : Integer.parseInt(arg))) { line--; wait = 1; } }
                case "shot" -> Screenshot.grab(mc.gameDirectory, arg + ".png", mc.getMainRenderTarget(), m -> RebuildRome.LOGGER.info("[Console] {}", m.getString()));
                case "order" -> PacketDistributor.sendToServer(new TacticsNetwork.Order(arg));
                case "skill" -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.skill.SkillNetwork.Request(arg));
                case "skillhover" -> io.github.iixtapout.rebuildrome.client.SkillScreen.devHover = arg;
                case "skillpage" -> io.github.iixtapout.rebuildrome.client.SkillScreen.devPage(Integer.parseInt(arg));
                case "retinue" -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.retinue.RetinueNetwork.Order(arg));
                case "retinuehover" -> io.github.iixtapout.rebuildrome.client.RetinueScreen.devHover = arg;
                case "settings" -> mc.setScreen(new io.github.iixtapout.rebuildrome.client.SettingsScreen(null));
                case "ride" -> server.submit(() -> {
                    var sp = server.getPlayerList().getPlayers().get(0);
                    var horses = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.horse.AbstractHorse.class, sp.getBoundingBox().inflate(24));
                    if (arg.equals("off")) sp.stopRiding();
                    else horses.stream().min(java.util.Comparator.comparingDouble(h -> h.distanceToSqr(sp))).ifPresent(h -> { h.setTamed(true); sp.startRiding(h, true); });
                }).join();
                case "keys" -> { for (var k : mc.options.keyMappings) RebuildRome.LOGGER.info("[Key] {};{};{}", k.getDefaultKey().getName(), k.getKeyModifier(), k.getName()); }
                case "poses" -> StancePoses.loadOverrides(mc.gameDirectory.toPath().resolve("stances.properties"));
                case "gui" -> mc.options.hideGui = !arg.equals("on");
                case "close" -> mc.setScreen(null);
                case "quit" -> { return true; }
                default -> RebuildRome.LOGGER.warn("[Console] unknown command {}", s);
            }
        }
        return false;
    }
}
