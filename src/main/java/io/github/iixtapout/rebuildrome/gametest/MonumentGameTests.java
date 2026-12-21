package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.monument.Bonus;
import io.github.iixtapout.rebuildrome.monument.MonumentRegistry;
import io.github.iixtapout.rebuildrome.monument.MonumentService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** M10: a finished Roma prestige building is recognised and its bonus reaches the recruitment board. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MonumentGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void monument_gives_bonus_and_is_lost_when_destroyed(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        helper.assertTrue(!MonumentRegistry.INSTANCE.all().isEmpty(), "no monument definitions loaded");
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Monumentalis");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        MonumentState.get(level).forgetColony(id);
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(-6, 0, 0), "townhall", 1, player), "town hall");
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(6, 0, 0), "barracks", 1, player), "barracks");
            CityTierService.update(level);
            BlockPos board = center.offset(0, 0, -4);
            level.setBlockAndUpdate(board, RRRegistries.RECRUITMENT_BOARD.get().defaultBlockState());
            int limitBefore = RecruitmentService.offer(player, board).orElseThrow().getInt("armyLimit");

            // an order that was cancelled: nothing stands there → no bonus
            BlockPos site = center.offset(8, 0, 8);
            var empty = new MonumentState.Site("military/turris_limitis", site);
            helper.assertTrue(!MonumentService.finish(level, id, "Roma Monumentalis", empty), "empty site counted as built");

            // the builder finished the watchtower (placed by our placer, rotated like a builder might)
            var bp = BlueprintLocator.load("rebuildrome/roma/military/turris_limitis.blueprint").orElseThrow();
            BlueprintPlacer.place(level, bp, site, Rotation.CLOCKWISE_90);
            double done = MonumentService.measure(level, empty);
            RebuildRome.LOGGER.info("[GameTest] watchtower completeness {}", done);
            helper.assertTrue(MonumentService.finish(level, id, "Roma Monumentalis", empty), "built watchtower not recognised: " + done);
            helper.assertTrue(MonumentService.bonus(level, id, Bonus.ARMY_LIMIT) == 1, "army bonus " + MonumentService.bonuses(level, id));
            helper.assertTrue(MonumentService.bonus(level, id, Bonus.PRESTIGE) == 1, "prestige " + MonumentService.bonuses(level, id));
            int limitAfter = RecruitmentService.offer(player, board).orElseThrow().getInt("armyLimit");
            helper.assertTrue(limitAfter == limitBefore + 1, "army limit " + limitBefore + " -> " + limitAfter);

            // destroyed: the daily check removes it
            int r = Math.max(bp.sizeX(), bp.sizeZ());
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    for (int y = -3; y < bp.sizeY(); y++)
                        level.setBlock(site.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            helper.assertTrue(MonumentService.measure(level, empty) < 0.5, "destroyed tower still measured as standing");
            helper.succeed();
        } finally {
            MonumentState.get(level).forgetColony(id);
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
        }
    }

    /** Offices: the colony's tier gives the owner a title in front of the name. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void office_title_in_front_of_name(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Officiorum");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        try {
            CityTierService.update(level);
            var office = io.github.iixtapout.rebuildrome.empire.OfficeService.officeTier(player);
            helper.assertTrue(office.isPresent() && office.get().officeKey().equals("rebuildrome.office.magister_vici"),
                    "office " + office.map(o -> o.officeKey()).orElse("none"));
            player.refreshDisplayName();
            String name = player.getDisplayName().getString();
            RebuildRome.LOGGER.info("[GameTest] display name: {}", name);
            helper.assertTrue(name.contains("Magister") || name.contains("magister_vici"), "no title in name: " + name);
            helper.succeed();
        } finally {
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
            player.refreshDisplayName();
        }
    }
}
