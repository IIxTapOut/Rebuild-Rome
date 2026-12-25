package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentRules;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.military.recruit.Stipendium;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** M4: city tiers and recruitment with a real MineColonies colony (town hall, barracks, warehouse). */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EmpireGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void recruitment_board_recruits_and_pays(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Probata");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id); // the test world keeps saved data between runs; ids get reused
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(-6, 0, 0), "townhall", 2, player), "town hall");
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(6, 0, 0), "barracks", 1, player), "barracks");
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(0, 0, 6), "warehouse", 1, player), "warehouse");
            helper.assertTrue(colonies.putInStorage(level, id, new ItemStack(Items.BREAD, 10)) == 10, "bread not stored");
            helper.assertTrue(colonies.putInStorage(level, id, new ItemStack(Items.LEATHER, 4)) == 4, "leather not stored");
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 10));

            var info = colonies.colonyAt(level, center).orElseThrow();
            helper.assertTrue(info.stats().level("barracks") == 1, "barracks level " + info.stats().buildingLevels());
            CityTierService.update(level);
            helper.assertTrue(EmpireState.get(level).tierOrder(id) == 0, "new colony should be a vicus");

            BlockPos board = center.offset(0, 0, -4);
            level.setBlockAndUpdate(board, RRRegistries.RECRUITMENT_BOARD.get().defaultBlockState());
            player.moveTo(center.getX() + 500, center.getY(), center.getZ());
            helper.assertTrue(RecruitmentService.recruit(player, board, "velites").isEmpty(), "men are hired by letter");
            player.moveTo(center.getX(), center.getY(), center.getZ());
            CompoundTag offer = RecruitmentService.offer(player, board).orElseThrow();
            String velites = status(offer, "velites"), principes = status(offer, "principes"), praetorians = status(offer, "praetoriani");
            RebuildRome.LOGGER.info("[GameTest] offer in vicus: velites={} principes={} praetoriani={} army {}/{} denarii {}", velites, principes, praetorians,
                    offer.getInt("army"), offer.getInt("armyLimit"), offer.getInt("denarii"));
            helper.assertTrue(velites.equals("OK"), "velites should be recruitable, got " + velites);
            helper.assertTrue(principes.equals("CITY_TIER"), "principes need an oppidum, got " + principes);
            helper.assertTrue(praetorians.equals("CITY_TIER"), "praetorians need a municipium, got " + praetorians);
            for (var e : java.util.Map.of("hastati", 0, "principes", 1, "praetoriani", 2, "equites_singulares", 3).entrySet()) {      // Finn 24.12.: praetorians early, not only for an emperor
                int needs = RecruitmentRules.requiredTierOrder(TacticsGameTests.culture("roman").unitRoles().stream().filter(r -> r.id().equals(e.getKey())).findFirst().orElseThrow().minTier());
                helper.assertTrue(needs == e.getValue(), e.getKey() + " need city tier " + needs);
            }

            var soldier = RecruitmentService.recruit(player, board, "velites").orElseThrow();
            helper.assertTrue(BuiltInRegistries.ITEM.getKey(soldier.getItemBySlot(EquipmentSlot.HEAD).getItem()).getNamespace().equals("antiquelegacy"),
                    "velites without helmet");
            helper.assertTrue(colonies.countInStorage(level, id, Items.BREAD) == 6, "bread not paid from the warehouse: " + colonies.countInStorage(level, id, Items.BREAD));
            helper.assertTrue(colonies.countInStorage(level, id, Items.LEATHER) == 2, "leather not paid");
            helper.assertTrue(player.getInventory().countItem(RRRegistries.DENARIUS.get()) == 6, "denarii not paid");
            helper.assertTrue(EmpireState.get(level).army(id).size() == 1, "soldier not in the army");

            // second velites: enough goods once more; third: leather is gone → COST
            var second = RecruitmentService.recruit(player, board, "velites").orElseThrow();
            CompoundTag after = RecruitmentService.offer(player, board).orElseThrow();
            helper.assertTrue(status(after, "velites").equals("COST"), "expected COST, got " + status(after, "velites"));

            soldier.kill();
            helper.assertTrue(EmpireState.get(level).army(id).size() == 1, "fallen soldier still counted");

            // Annona: the remaining soldier carries no food → rations from the warehouse (2 bread left there)
            int foodBefore = Integrations.units().foodCount(second);
            int bread = colonies.countInStorage(level, id, Items.BREAD);
            int fed = io.github.iixtapout.rebuildrome.military.recruit.Annona.supply(level);
            RebuildRome.LOGGER.info("[GameTest] annona: soldier food {} -> {}, warehouse bread {} -> {}, fed {}", foodBefore,
                    Integrations.units().foodCount(second), bread, colonies.countInStorage(level, id, Items.BREAD), fed);
            if (foodBefore < 2) {
                helper.assertTrue(fed == 1 && Integrations.units().foodCount(second) > foodBefore, "soldier got no rations");
                helper.assertTrue(colonies.countInStorage(level, id, Items.BREAD) < bread, "rations not taken from the warehouse");
            }

            // Stipendium: the first morning without money is forgiven, from the second on he hits less hard until he is paid
            player.getInventory().clearOrCountMatchingItems(x -> x.is(RRRegistries.DENARIUS.get()), 999, player.inventoryMenu.getCraftSlots());
            var hits = second.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double full = hits.getValue();
            int due = Stipendium.due(level, id);
            helper.assertTrue(due == 1, "one veles gets " + due + " denarii a day");
            var there = java.util.List.of(player);
            helper.assertTrue(Stipendium.pay(level, id, there) == -1, "paid out of nothing");
            Stipendium.mood(level, id);
            helper.assertTrue(Math.abs(hits.getValue() - full) < 0.001, "he grumbles on the first day already");
            helper.assertTrue(Stipendium.pay(level, id, there) == -1, "paid out of nothing");
            Stipendium.mood(level, id);
            helper.assertTrue(Math.abs(hits.getValue() - 0.9 * full) < 0.001, "unpaid for two days he hits with " + hits.getValue() + " of " + full);
            player.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 3));
            helper.assertTrue(Stipendium.pay(level, id, there) == due && player.getInventory().countItem(RRRegistries.DENARIUS.get()) == 3 - due, "not paid from the purse");
            Stipendium.mood(level, id);
            helper.assertTrue(Math.abs(hits.getValue() - full) < 0.001 && EmpireState.get(level).unpaidDays(id) == 0, "paid, but still sour");

            // legion order: form up in front of the board (board faces north → rows north of it)
            int ordered = RecruitmentService.armyCommand(player, board, "rally");
            helper.assertTrue(ordered == 1, "rally reached " + ordered + " soldiers");
            CompoundTag withLegion = RecruitmentService.offer(player, board).orElseThrow();
            helper.assertTrue(withLegion.getList("legion", Tag.TAG_COMPOUND).size() == 1, "legion overview missing the soldier");
            RebuildRome.LOGGER.info("[GameTest] recruitment ok: paid from warehouse + purse, army tracked");
        } finally {
            colonies.deleteColonyForTest(level, id);
            EmpireState.get(level).forgetColony(id);
        }
        helper.succeed();
    }

    private static String status(CompoundTag offer, String id) {
        for (Tag t : offer.getList("units", Tag.TAG_COMPOUND)) {
            CompoundTag u = (CompoundTag) t;
            if (u.getString("id").equals(id)) return u.getString("status");
        }
        return "missing";
    }
}
