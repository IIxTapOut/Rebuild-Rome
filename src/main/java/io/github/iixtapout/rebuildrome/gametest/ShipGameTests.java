package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.road.BridgeRules;
import io.github.iixtapout.rebuildrome.road.RoadBuilder;
import io.github.iixtapout.rebuildrome.road.RoadRules;
import io.github.iixtapout.rebuildrome.road.RoadStyle;
import io.github.iixtapout.rebuildrome.sea.Seaways;
import io.github.iixtapout.rebuildrome.sea.ShipEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Boats under the bridges as they are really built, ships that one can stand on. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipGameTests {
    private static final int WATER = 6, FLOOR = 2;

    /** Every kind of bridge in many lengths over real water: no stone where a boat has to pass, neither above her nor beside her, two of them abreast. */
    @GameTest(template = "village", timeoutTicks = 600)
    public static void boats_pass_under_every_kind_of_bridge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Seaways.Hull> boats = List.of(Seaways.hull("monoxyl"), Seaways.hull("scapha"), Seaways.hull("papyrus"), Seaways.hull("prahm"), Seaways.hull("baris"));
        RoadStyle[] styles = {RoadStyle.ROMAN, RoadStyle.GREEK, RoadStyle.EGYPTIAN, RoadStyle.PUNIC, RoadStyle.ILLYRIAN, RoadStyle.THRACIAN, RoadStyle.TRACK};
        int seen = 0;
        for (int length : new int[]{13, 16, 21, 27, 33, 52, 81, 104}) for (int n = 0; n < styles.length; n++) {
            int z0 = 20 + n * 16, x0 = 10;
            for (int x = 0; x < length + 20; x++) for (int z = z0 - 7; z <= z0 + 7; z++) for (int y = 1; y < 40; y++) {
                boolean wet = x >= 10 && x < length + 10;
                level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y <= (wet ? FLOOR : WATER + 1) ? Blocks.STONE : wet && y <= WATER ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2);
            }
            List<Seaways.Hull> here = length < 20 ? boats.subList(0, 4) : boats;
            BlockPos o = helper.absolutePos(new BlockPos(x0, WATER, z0));
            double mid = BridgeRules.opening(length, length / 2.0 + (n - 3) * length / 9.0);                        // the wide opening is not always in the middle
            BridgeRules.Span s = new BridgeRules.Span(0, length - 1, o.getY(), true, BridgeRules.lift(length, mid, here.stream().map(Seaways.Hull::outline).toList()), mid);
            List<double[]> pts = new ArrayList<>();
            int[] half = new int[length], bridge = new int[length];
            int[][] along = new int[length][];
            for (int k = 0; k < length; k++) { pts.add(new double[]{o.getX() + k + 0.5, o.getZ() + 0.5}); half[k] = BridgeRules.deck(s, k); bridge[k] = 1; along[k] = new int[]{k, length, (int) (2 * mid)}; }
            RoadRules.Terrain t = new RoadRules.Terrain() {
                @Override public int ground(int x, int z) { return o.getY() + 1; }
                @Override public int water(int x, int z) { return o.getY(); }
            };
            for (int[] c : RoadRules.cells(t, pts, half, bridge, styles[n].pave(), styles[n].curb(), styles[n].shoulder(), along)) RoadBuilder.build(level, styles[n], 7, c);
            helper.assertTrue(!level.getBlockState(new BlockPos(o.getX() + length / 2, Math.floorDiv(BridgeRules.deck(s, length / 2), 2), o.getZ())).isAir(), "no deck, " + styles[n].id() + " " + length);
            double surface = o.getY() + 0.9;
            for (Seaways.Hull h : here) {
                double lane = BridgeRules.lane(s, h.outline());
                helper.assertTrue(lane >= 0, "a " + h.name() + " finds no way under a bridge of " + length);
                for (int way = -1; way <= 1; way += 2) for (int i = 0; i < h.outline().length; i++) for (int side = -1; side <= 1; side += 2) {
                    double x = o.getX() + mid + way * lane + side * (i + 0.5) * 0.25;
                    for (int z = -6; z <= 6; z++) {
                        AABB hull = new AABB(x - 0.12, surface - 0.3, o.getZ() + z + 0.3, x + 0.12, surface + h.outline()[i] + 0.1, o.getZ() + z + 0.7);
                        helper.assertTrue(level.noCollision(hull), "a " + h.name() + " strikes the " + styles[n].id() + " bridge of " + length + " at " + helper.relativePos(BlockPos.containing(x, surface + 1, o.getZ() + z)));
                        seen++;
                    }
                }
            }
        }
        RebuildRome.LOGGER.info("[GameTest] {} pieces of hull under 56 bridges", seen);
        helper.succeed();
    }

    /** The deck is solid and lies where the model has it; nobody sinks through, and a ship is not written to the save. */
    @GameTest(template = "village", timeoutTicks = 100)
    public static void one_can_stand_on_every_ship(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Seaways.Track t : Seaways.tracks()) {
            if (Seaways.tracks().stream().filter(o -> o.hull == t.hull).findFirst().orElseThrow() != t) continue;
            ShipEntity ship = ShipEntity.of(level, t, 0);
            helper.assertTrue(ship.hull() == t.hull && ship.track() == t && ship.getParts().length > 0, t.name);
            helper.assertTrue(!ship.shouldBeSaved() && !ship.isPushable(), "a ship belongs to the clock, not to the save");
            for (var part : ship.getParts()) {
                AABB b = part.getBoundingBox();
                double[] d = {part.getX() - ship.getX(), part.getZ() - ship.getZ()};
                double a = Math.toRadians(ship.getYRot()), z = -d[0] * Math.sin(a) + d[1] * Math.cos(a);
                helper.assertTrue(Math.abs(b.maxY - ShipEntity.WATER - t.hull.deck(z)) < 0.05, t.name + ": deck at " + (b.maxY - ShipEntity.WATER) + " instead of " + t.hull.deck(z));
                helper.assertTrue(part.canBeCollidedWith() && part.isPickable(), "one can neither stand on it nor click at it");
            }
            for (double[] seat : t.hull.seats()) helper.assertTrue(Math.abs(seat[2]) < t.hull.length() / 2 && Math.abs(seat[0]) < t.hull.beam() / 2 && Math.abs(seat[1] - t.hull.deck(seat[2])) < 2.6, t.hull.name() + ": a seat beside the ship");
            ship.discard();
        }
        helper.assertTrue(RRRegistries.SHIP.get().clientTrackingRange() >= 16, "great ships are seen from afar");
        helper.succeed();
    }
}
