package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.tomb.Legend;
import io.github.iixtapout.rebuildrome.tomb.TombService;
import io.github.iixtapout.rebuildrome.tomb.TombState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Random;

/**
 * Tombs in the test console: {@code tomb build <kind>} near the player (entrance to the south), {@code tomb wait}, {@code tomb list},
 * {@code tomb legends} (all into the inventory), {@code tombcam <x y z  tx ty tz>} relative to its middle on the ground.
 */
final class TombScenes {
    private TombScenes() {}

    private static TombState.Tomb tomb;

    static boolean run(ServerLevel level, ServerPlayer p, String[] a) {
        switch (a[1]) {
            case "build" -> {
                tomb = null;
                Random straight = new Random(5) { @Override public int nextInt(int bound) { return bound == 4 ? 0 : super.nextInt(bound); } };
                for (int r = 0; r <= 120 && tomb == null; r += 12)                      // the first fit place around
                    for (int k = 0; k < Math.max(1, r / 6) && tomb == null; k++) {
                        double w = 2 * Math.PI * k / Math.max(1, r / 6);
                        BlockPos at = new BlockPos(p.getBlockX() + (int) (r * Math.cos(w)), 0, p.getBlockZ() + (int) (r * Math.sin(w)));
                        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
                        tomb = TombService.found(level, at, straight, a[2], 6 + r / 20).orElse(null);
                    }
                RebuildRome.LOGGER.info("[Tomb] {} at {}", a[2], tomb == null ? "no fit place" : tomb.center);
            }
            case "wait" -> { return PlacementQueue.pending() == 0; }
            case "list" -> TombState.get(level).tombs().forEach(t -> RebuildRome.LOGGER.info("[Tomb] {} at {} seen {} cleared {}", t.type, t.center, t.discovered, t.cleared));
            case "legends" -> Legend.Registry.INSTANCE.all().values().forEach(l -> p.getInventory().add(l.stack(level.registryAccess())));
            case "stands" -> {                                               // the legends as they are worn and held: a row of stands south of the player, turned by the given steps of 45°
                String[][] sets = {{"galea_plutonis", "leonis_pellis", "talaria", "gladius_romuli", "ancile"}, {"cassis_ateae", "leonis_pellis", "talaria", "hasta_achillis", ""}, {"galea_plutonis", "", "", "spatha_brenni", "arcus_ulixis"},
                        {"cassis_ateae", "", "talaria", "rhomphaia_zalmoxis", ""}, {"", "leonis_pellis", "", "harpe_persei", "clava_herculis"}};
                level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, p.getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
                for (int i = 0; i < sets.length; i++) {
                    var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, p.getX() + (i - 2) * 2.2, p.getY(), p.getZ() + 5);
                    stand.moveTo(stand.getX(), stand.getY(), stand.getZ(), 180 + 45f * Integer.parseInt(a[2]), 0);
                    stand.setShowArms(true);
                    stand.setNoBasePlate(true);
                    stand.setRightArmPose(new net.minecraft.core.Rotations(-25, 0, 8));
                    stand.setLeftArmPose(new net.minecraft.core.Rotations(-25, 10, -8));
                    var slots = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.FEET,
                            net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.EquipmentSlot.OFFHAND};
                    for (int k = 0; k < 5; k++) if (!sets[i][k].isEmpty()) stand.setItemSlot(slots[k], Legend.Registry.INSTANCE.all().get(sets[i][k]).stack(level.registryAccess()));
                    level.addFreshEntity(stand);
                }
            }
            case "wear" -> {                                                 // tomb wear <head> <chest> <feet> <hand> <offhand>: "-" = nothing
                for (int k = 0; k < 5; k++) {
                    var slot = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.FEET,
                            net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.EquipmentSlot.OFFHAND}[k];
                    p.setItemSlot(slot, a[2 + k].equals("-") ? net.minecraft.world.item.ItemStack.EMPTY : Legend.Registry.INSTANCE.all().get(a[2 + k]).stack(level.registryAccess()));
                }
            }
            case "map" -> RebuildRome.LOGGER.info("[Tomb] map shows {}", TombService.reveal(p).orElse(null));
            default -> RebuildRome.LOGGER.warn("[Tomb] unknown: {}", a[1]);
        }
        return true;
    }

    static void camera(Minecraft mc, String[] c) {
        if (tomb == null) return;
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(c[i]);
        double dx = v[3] - v[0], dy = v[4] - v[1], dz = v[5] - v[2];
        mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", tomb.center.getX() + 0.5 + v[0], tomb.center.getY() + v[1] - mc.player.getEyeHeight() + 0.9, tomb.center.getZ() + 0.5 + v[2],
                Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
    }
}
