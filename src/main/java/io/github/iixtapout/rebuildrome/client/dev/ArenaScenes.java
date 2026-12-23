package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.arena.ArenaProbe;
import io.github.iixtapout.rebuildrome.arena.ArenaService;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The games in the test console: {@code arena build} puts a colony with a finished amphitheatre in front of the player
 * ({@code arena wait}), {@code arena stage <bouts won> <favour>}, {@code arena menu}, {@code arena do <order>} as the
 * menu sends it, {@code arenacam <x y z  tx ty tz>} relative to the middle of the sand (x = towards the right gate, z = towards the entrance).
 */
final class ArenaScenes {
    private ArenaScenes() {}

    private static int colony = -1;
    private static BlockPos centre;
    private static PlacementQueue.Ticket ticket;

    /** Returns false while the command has to be repeated (waiting). */
    static boolean run(ServerLevel level, ServerPlayer p, String[] a) {
        switch (a[1]) {
            case "build" -> {
                BlockPos c = p.blockPosition();
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, c.getX(), c.getZ());
                BlockPos anchor = new BlockPos(c.getX(), y, c.getZ());
                for (int x = -48; x <= 48; x++) for (int z = -70; z <= 24; z++) {
                    for (int h = 30; h >= 0; h--) if (!level.getBlockState(anchor.offset(x, h, z)).isAir()) level.setBlock(anchor.offset(x, h, z), Blocks.AIR.defaultBlockState(), 2 | 16);
                    level.setBlock(anchor.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2 | 16);
                    for (int h = 2; h < 6; h++) level.setBlock(anchor.offset(x, -h, z), Blocks.DIRT.defaultBlockState(), 2 | 16);
                }
                colony = Integrations.colonies().createColonyForTest(level, anchor.offset(0, 0, 18), p, "Roma");
                var bp = BlueprintLocator.load("rebuildrome/roma/entertainment/amphitheatrum.blueprint").orElseThrow();
                int[] r = BlueprintPlacer.rotate(bp.anchor()[0], bp.anchor()[2], bp, Rotation.NONE);
                BlockPos corner = new BlockPos(anchor.getX() - r[0], anchor.getY() - bp.anchor()[1] + bp.groundLevel(), anchor.getZ() - r[1]);
                ticket = PlacementQueue.submit(level, PlacementQueue.blueprint(BlueprintPlacer.prepare(level, bp, corner, Rotation.NONE)));
                MonumentState.get(level).addBuilt(colony, new MonumentState.Site("entertainment/amphitheatrum", anchor));
                for (int i = 0; i < 6; i++) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            }
            case "wait" -> {
                if (ticket != null && !ticket.isDone()) return false;
                ArenaService.arena(level, colony).ifPresentOrElse(x -> centre = x.centre(), () -> RebuildRome.LOGGER.warn("[Arena] no arena found"));
            }
            case "over" -> { return !ArenaProbe.busy(colony); }
            case "stage" -> ArenaProbe.stage(level, colony, Integer.parseInt(a[2]), Double.parseDouble(a[3]));
            case "menu" -> ArenaService.open(p, colony);
            case "do" -> RebuildRome.LOGGER.info("[Arena] {}", ArenaService.run(p, colony, String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length))));
            default -> RebuildRome.LOGGER.warn("[Arena] unknown: {}", a[1]);
        }
        return true;
    }

    static void camera(Minecraft mc, String[] c) {
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(c[i]);
        double dx = v[3] - v[0], dy = v[4] - v[1], dz = v[5] - v[2];
        mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", centre.getX() + 0.5 + v[0], centre.getY() + v[1] - mc.player.getEyeHeight(), centre.getZ() + 0.5 + v[2],
                Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
    }
}
