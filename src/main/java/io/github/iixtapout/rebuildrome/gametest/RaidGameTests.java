package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.raid.RaidRules;
import io.github.iixtapout.rebuildrome.military.raid.RaidService;
import io.github.iixtapout.rebuildrome.military.raid.RaidState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Raids: a party appears, raids (aggro state 2), marches on the colony; repelled → spoils; surviving → plunder. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RaidGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void raid_party_is_repelled_or_plunders(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Obsessa");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        var attacker = DiplomacyGameTests.settlement(level, "gallic", "Gergovia" + System.nanoTime() % 10000, center.offset(600, 0, 0), 2);
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(0, 0, 6), "warehouse", 1, player), "warehouse");
            var colony = colonies.colonyAt(level, center).orElseThrow();
            long day = DiplomacyService.day(level);

            // 1) repelled
            var r1 = RaidService.announce(level, id, attacker, day);
            var party = RaidService.start(level, r1, colony, attacker, center.offset(20, 0, 0));
            helper.assertTrue(party.size() == RaidRules.partySize(2), "party size " + party.size());
            CompoundTag nbt = party.get(0).saveWithoutId(new CompoundTag());
            helper.assertTrue(nbt.getInt("AggroState") == 2, "raiders not raiding: " + nbt.getInt("AggroState"));
            party.forEach(Mob::discard);
            RaidService.update(level);
            helper.assertTrue(RaidState.get(level).raids().stream().noneMatch(r -> r.id.equals(r1.id)), "repelled raid still running");
            var ch = DiplomacyState.get(level).chronicle();
            helper.assertTrue(ch.get(ch.size() - 1).key().equals("rebuildrome.chronicle.raid_repelled"), "no repelled entry: " + ch.get(ch.size() - 1).key());
            int spoils = colonies.countInStorage(level, id, io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get());
            helper.assertTrue(spoils == RaidRules.partySize(2) * io.github.iixtapout.rebuildrome.diplomacy.WarSpoils.PER_ATTACKER, "spoils " + spoils);

            // 2) not stopped in time → plunder
            helper.assertTrue(colonies.putInStorage(level, id, new ItemStack(Items.BREAD, 20)) == 20, "bread");
            var r2 = RaidService.announce(level, id, attacker, day);
            var party2 = RaidService.start(level, r2, colony, attacker, center.offset(20, 0, 0));
            r2.startTick = level.getGameTime() - RaidRules.PLUNDER_AFTER - 1;
            RaidService.update(level);
            int bread = colonies.countInStorage(level, id, Items.BREAD);
            RebuildRome.LOGGER.info("[GameTest] raid plunder: bread 20 -> {}, retreating {}", bread, r2.retreating);
            helper.assertTrue(r2.retreating && bread < 20, "no plunder: bread " + bread);
            party2.forEach(Mob::discard);
            RaidService.update(level);
            helper.succeed();
        } finally {
            RaidState.get(level).raids().removeIf(r -> r.colony == id);
            SettlementManager.get(level).all().removeIf(x -> x == attacker);
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
        }
    }
}
