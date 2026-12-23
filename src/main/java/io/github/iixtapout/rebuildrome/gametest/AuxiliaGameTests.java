package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.recruit.AuxiliaService;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Auxiliaries: a province and an ally send men with their own arms; they leave when the alliance breaks. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AuxiliaGameTests {
    private AuxiliaGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400, batch = "auxilia")
    public static void provinces_and_allies_send_auxiliaries(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = DiplomacyGameTests.player(level, 500);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22)), board = center.offset(0, 0, -4);
        int id = colonies.createColonyForTest(level, center, player, "Roma Auxiliaris");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        List<Mob> men = new ArrayList<>();
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(-6, 0, 0), "townhall", 2, player), "town hall");
            CityTierService.update(level);
            level.setBlockAndUpdate(board, RRRegistries.RECRUITMENT_BOARD.get().defaultBlockState());
            String own = DiplomacyService.playerFaction(player).orElseThrow(), suffix = Long.toString(System.nanoTime() % 100000);
            var province = DiplomacyGameTests.settlement(level, "thracian", "Provincia" + suffix, center.offset(900, 0, 0), 3);
            var ally = DiplomacyGameTests.settlement(level, "scythian", "Amica" + suffix, center.offset(0, 0, 900), 2);
            helper.assertTrue(people(player, board, "scythian") == null, "strangers send no men");
            province.setFactionId(own);
            DiplomacyService.set(level, own, ally.factionId(), Relation.NEUTRAL.withReputation(80).withFlags(false, true, true));

            CompoundTag thracians = people(player, board, "thracian"), scythians = people(player, board, "scythian");
            helper.assertTrue(thracians != null && scythians != null, "both peoples should send men");
            helper.assertTrue(thracians.getInt("ready") == 8 && scythians.getInt("ready") == 3, "contingents " + thracians.getInt("ready") + " / " + scythians.getInt("ready"));
            helper.assertTrue(status(thracians, "falxman").equals("OK"), "falx men: " + status(thracians, "falxman"));
            helper.assertTrue(status(thracians, "rhomphaiai").equals("TOWN_TIER"), "elites come from great towns only");
            int before = player.getInventory().countItem(RRRegistries.DENARIUS.get());

            men.add(AuxiliaService.recruit(player, board, "thracian/falxman").orElseThrow(() -> new IllegalStateException("no falx man")));
            men.add(AuxiliaService.recruit(player, board, "scythian/horse_archer").orElseThrow(() -> new IllegalStateException("no horse archer")));
            helper.assertTrue(player.getInventory().countItem(RRRegistries.DENARIUS.get()) < before, "nothing paid");
            helper.assertTrue(men.get(0).getItemBySlot(EquipmentSlot.MAINHAND).getItem().toString().contains("rhomphaia"), "arms of his people: " + men.get(0).getMainHandItem());
            helper.assertTrue(men.get(1).getVehicle() != null, "the horse archer should ride");
            helper.assertTrue(EmpireState.get(level).army(id).size() == 2 && AuxiliaService.count(level, id) == 2, "both belong to the army");
            // half of the legion's places are theirs, the legion keeps its own
            helper.assertTrue(AuxiliaService.recruit(player, board, "thracian/warrior").isEmpty(), "more auxiliaries than a vicus may lead");
            CompoundTag offer = RecruitmentService.offer(player, board).orElseThrow();
            helper.assertTrue(offer.getInt("army") == 0 && offer.getInt("auxilia") == 2, "army " + offer.getInt("army") + ", auxilia " + offer.getInt("auxilia"));
            helper.assertTrue(offer.getList("legion", Tag.TAG_COMPOUND).stream().anyMatch(t -> ((CompoundTag) t).getString("culture").equals("thracian")), "the legion page does not know his people");

            helper.assertTrue(AuxiliaService.loyalty(player) == 0, "loyal men left");
            DiplomacyService.set(level, own, ally.factionId(), Relation.NEUTRAL.withReputation(-60).withFlags(true, false, false));
            helper.assertTrue(AuxiliaService.loyalty(player) == 1, "the Scythians should go home");
            helper.assertTrue(men.get(1).isRemoved() && men.get(0).isAlive() && EmpireState.get(level).army(id).size() == 1, "the wrong man left");
        } finally {
            // provinces of this test must not pay tribute in others
            DiplomacyService.playerFaction(player).ifPresent(own -> io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all().stream().filter(s -> own.equals(s.factionId())).toList().forEach(s -> s.setFactionId(Integrations.factions().createAiFaction("Libera", "thracian").orElseThrow())));
            for (Mob m : men) {
                if (m.getVehicle() != null) m.getVehicle().discard();
                m.discard();
            }
            colonies.deleteColonyForTest(level, id);
        }
        helper.succeed();
    }

    private static CompoundTag people(net.minecraft.server.level.ServerPlayer player, BlockPos board, String culture) {
        ListTag l = RecruitmentService.offer(player, board).orElseThrow().getList("peoples", Tag.TAG_COMPOUND);
        for (Tag t : l) if (((CompoundTag) t).getString("culture").equals(culture)) return (CompoundTag) t;
        return null;
    }

    private static String status(CompoundTag people, String unit) {
        for (Tag t : people.getList("units", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("id").equals(unit)) return ((CompoundTag) t).getString("status");
        return "?";
    }
}
