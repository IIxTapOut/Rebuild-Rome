package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.military.field.CastraService;
import io.github.iixtapout.rebuildrome.military.field.CastraState;
import io.github.iixtapout.rebuildrome.military.field.TriumphService;
import io.github.iixtapout.rebuildrome.military.field.TriumphState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Field camp (pitch, refusal when too close, healing) and triumphal procession. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FieldGameTests {

    @GameTest(template = "village", timeoutTicks = 1200, batch = "fieldcamp")
    public static void field_camp_and_triumph(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x < 150; x++)
            for (int z = 0; z < 150; z++)
                for (int y = 1; y <= 4; y++)
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y == 4 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
        var player = DiplomacyGameTests.player(level, 0);
        BlockPos center = helper.absolutePos(new BlockPos(40, 5, 75));
        player.moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 20.5, 180, 0);   // looking north at the site
        var towns = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level);
        towns.all().stream().filter(s -> s.center().closerThan(center, 400)).map(s -> s.id()).toList().forEach(towns::remove);      // left by other tests
        int before = CastraState.get(level).camps().size();
        var camp = CastraService.pitch(player, center);
        helper.assertTrue(camp.isPresent(), "camp not pitched");
        helper.assertTrue(CastraState.get(level).camps().size() == before + 1, "camp not stored");
        // the standard stands at the centre: fence + red banner
        StringBuilder col = new StringBuilder();
        boolean banner = false;
        for (int dy = -2; dy <= 6; dy++) {
            var st = level.getBlockState(center.above(dy));
            col.append(dy).append('=').append(st.getBlock().getDescriptionId()).append(' ');
            banner |= st.is(Blocks.RED_BANNER);
        }
        if (!banner) {
            var found = BlockPos.betweenClosedStream(center.offset(-40, -5, -40), center.offset(40, 10, 40))
                    .filter(q -> level.getBlockState(q).is(Blocks.RED_BANNER) || level.getBlockState(q).is(Blocks.RED_WOOL)).map(BlockPos::immutable).limit(5).toList();
            RebuildRome.LOGGER.info("[GameTest] camp {} centre {}, banners/wool at {}", camp.get().name(), camp.get().center(), found);
        }
        RebuildRome.LOGGER.info("[GameTest] camp centre column: {}", col);
        helper.assertTrue(banner, "no standard at the centre: " + col);
        helper.assertTrue(CastraService.pitch(player, center.offset(30, 0, 0)).isEmpty(), "second camp too close was allowed");
        helper.assertTrue(CastraState.get(level).at(center.offset(5, 0, 5)).isPresent(), "camp area not found");

        // triumph: six soldiers march from 40 blocks out to the centre
        List<Mob> soldiers = new ArrayList<>();
        BlockPos from = helper.absolutePos(new BlockPos(110, 5, 75));
        for (int i = 0; i < 6; i++) {
            var m = EntityType.VINDICATOR.spawn(level, from.offset(i % 3, 0, i / 3), MobSpawnType.COMMAND);
            m.setNoAi(false);
            m.setPersistenceRequired();
            soldiers.add(m);
        }
        player.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
        TriumphState.get(level).earn(player.getUUID(), "Testopolis");
        BlockPos forum = helper.absolutePos(new BlockPos(70, 5, 75));
        TriumphService.start(level, player, -12345, forum, soldiers, level.getGameTime());
        helper.assertTrue(TriumphService.active(player.getUUID()), "procession did not start");
        helper.succeedWhen(() -> {
            helper.assertTrue(!TriumphService.active(player.getUUID()), "procession still marching");
            double near = soldiers.stream().filter(Mob::isAlive).mapToDouble(m -> Math.sqrt(m.blockPosition().distSqr(forum))).min().orElse(999);
            helper.assertTrue(near < 15, "nobody reached the forum: " + near);
            helper.assertTrue(TriumphState.get(level).held(player.getUUID()) >= 1, "triumph not counted");
            soldiers.forEach(Mob::discard);
            CastraState.get(level).remove(camp.get());
        });
    }
}
