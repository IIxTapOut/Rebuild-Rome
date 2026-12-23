package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.palace.ThroneService;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** The palace of Rome: one can walk from the forum up to the throne and to the ruler's bed, sit down and rest. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PalaceGameTests {
    private PalaceGameTests() {}

    @GameTest(template = "empty_small", timeoutTicks = 6000, batch = "palace")
    public static void palace_can_be_lived_in(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = CityGameTests.middle(helper, 31000);
        CityGameTests.force(level, mid, 48, 0, true);
        var bp = BlueprintLocator.load("rebuildrome/roma/" + ThroneService.PALACE + ".blueprint").orElseThrow();
        PlacementQueue.Ticket[] done = new PlacementQueue.Ticket[1];
        helper.runAfterDelay(20, () -> {
            for (int x = -44; x <= 44; x++) for (int z = -44; z <= 44; z++) for (int y = -4; y <= 0; y++) level.setBlock(mid.offset(x, y, z), (y == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
            done[0] = PlacementQueue.submit(level, SettlementBuilder.alone(level, bp, mid, 0, Blocks.STONE_BRICKS.defaultBlockState(), new java.util.concurrent.atomic.AtomicInteger(Integer.MIN_VALUE)));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(done[0] != null && done[0].isDone(), "still under construction");
            try {
                BlockPos throne = null, bed = null;
                for (BlockPos p : BlockPos.betweenClosed(mid.offset(-27, 0, -27), mid.offset(27, 20, 27))) {
                    if (ThroneService.isThrone(level, p)) throne = p.immutable();
                    if (level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.DoorBlock) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);      // everybody opens doors, the measuring does not
                    if (level.getBlockState(p).is(Blocks.PURPLE_BED) && level.getBlockState(p).getValue(BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT) bed = p.immutable();
                }
                CityGameTests.require(throne != null, "no throne");
                CityGameTests.require(bed != null, "no bed for the ruler");
                Map<BlockPos, Double> feet = walk(level, mid.offset(0, 1, 26), mid);
                for (BlockPos goal : new BlockPos[]{throne, bed}) {
                    BlockPos g = goal;
                    CityGameTests.require(feet.entrySet().stream().anyMatch(e -> Math.abs(e.getValue() - g.getY()) < 1.6 && e.getKey().distSqr(new BlockPos(g.getX(), e.getKey().getY(), g.getZ())) < 7), "nobody can walk to " + level.getBlockState(g).getBlock() + " at " + g.toShortString() + " (" + feet.size() + " places reached)");
                }
                var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rr_throne".getBytes()), "Dominus"));
                player.setPos(throne.getX() + 0.5, throne.getY(), throne.getZ() + 2.5);
                var seat = ThroneService.seat(level, throne);                       // (a fake player cannot ride anything)
                CityGameTests.require(seat != null && Math.abs(net.minecraft.util.Mth.wrapDegrees(seat.getYRot())) < 1, "the throne does not look down the hall");
                seat.discard();
                ThroneService.rested(player);
                CityGameTests.require(player.hasEffect(MobEffects.HEALTH_BOOST), "a night in the palace is worth nothing");
                player.removeAllEffects();
                RebuildRome.LOGGER.info("[GameTest] palace: throne at {}, bed at {}, {} places to stand", throne.toShortString(), bed.toShortString(), feet.size());
            } catch (IllegalStateException e) {
                RebuildRome.LOGGER.error("[GameTest] palace: {}", e.getMessage());
                throw e;
            } finally {
                CityGameTests.force(level, mid, 48, 0, false);
            }
        });
    }

    /** On foot over floors and stairs, through open doors, over several storeys: cell (block below the feet) → height. */
    private static Map<BlockPos, Double> walk(ServerLevel level, BlockPos from, BlockPos mid) {
        Map<BlockPos, Double> feet = new HashMap<>();
        var q = new ArrayDeque<BlockPos>();
        double g0 = FormationService.ground(level, from.getX() + 0.5, from.getZ() + 0.5, from.getY());
        BlockPos start = BlockPos.containing(from.getX(), g0, from.getZ());
        feet.put(start, g0);
        q.add(start);
        while (!q.isEmpty() && feet.size() < 20000) {
            BlockPos c = q.poll();
            double y = feet.get(c);
            for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c.getX() + n[0], z = c.getZ() + n[1];
                if (Math.abs(x - mid.getX()) > 28 || Math.abs(z - mid.getZ()) > 28) continue;
                double g = FormationService.ground(level, x + 0.5, z + 0.5, y);
                if (Double.isNaN(g) || g - y > 1.08 || y - g > 3) continue;
                BlockPos p = BlockPos.containing(x, g, z);
                if (feet.putIfAbsent(p, g) == null) q.add(p);
            }
        }
        return feet;
    }
}
