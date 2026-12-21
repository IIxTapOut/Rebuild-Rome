package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.quest.QuestService;
import io.github.iixtapout.rebuildrome.quest.QuestState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanService;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Random;

/** Caravans (appear, deliver, can be robbed) and settlement requests (delivery handed in). */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CaravanGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void caravan_delivers_and_can_be_robbed(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = DiplomacyGameTests.player(level, 0);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Mercatoria");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        var from = DiplomacyGameTests.settlement(level, "greek", "Emporion" + System.nanoTime() % 10000, center.offset(400, 0, 0), 2);
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(0, 0, 6), "warehouse", 1, player), "warehouse");
            // 1) appears and arrives with goods
            var c = CaravanService.send(level, from, null, id, center);
            BlockPos road = center.offset(10, 0, -8);
            CaravanService.materialize(level, c, from, road);
            var members = level.getEntitiesOfClass(Entity.class, new AABB(road).inflate(20),
                    e -> e.getPersistentData().getCompound(CaravanService.TAG).getString("id").equals(c.id.toString()));
            long mules = members.stream().filter(e -> e instanceof Mule).count();
            long traders = members.stream().filter(e -> e instanceof WanderingTrader).count();
            helper.assertTrue(traders == 1 && mules == 2, "caravan: " + traders + " merchants, " + mules + " mules, " + members.size() + " in all");
            Mule mule = (Mule) members.stream().filter(e -> e instanceof Mule).findFirst().orElseThrow();
            helper.assertTrue(mule.hasChest() && !mule.getSlot(500).get().isEmpty(), "mule without goods");
            CaravanService.arrive(level, c, from);
            int coins = colonies.countInStorage(level, id, RRRegistries.DENARIUS.get());
            helper.assertTrue(coins == 4 + 2 * from.tier(), "denarii delivered: " + coins);
            helper.assertTrue(!CaravanState.get(level).caravans().contains(c), "caravan still on the road");

            // 2) the player robs the next one
            String pf = DiplomacyService.playerFaction(player).orElseThrow();
            int repBefore = DiplomacyService.relation(player, from).reputation();
            var c2 = CaravanService.send(level, from, null, id, center);
            CaravanService.materialize(level, c2, from, road);
            var merchant = level.getEntitiesOfClass(WanderingTrader.class, new AABB(road).inflate(20),
                    e -> e.getPersistentData().getCompound(CaravanService.TAG).getString("id").equals(c2.id.toString())).get(0);
            merchant.hurt(level.damageSources().playerAttack(player), 1000f);
            int repAfter = DiplomacyService.relation(player, from).reputation();
            RebuildRome.LOGGER.info("[GameTest] caravan robbed: reputation {} -> {} (faction {})", repBefore, repAfter, pf);
            helper.assertTrue(repAfter == Math.max(-100, repBefore - 40), "reputation " + repBefore + " -> " + repAfter);
            helper.assertTrue(!CaravanState.get(level).caravans().contains(c2), "robbed caravan still listed");

            // 3) a delivery request handed in at the merchant
            QuestState.Quest q = null;
            for (int seed = 0; seed < 50 && (q == null || q.type() != QuestState.Type.DELIVER); seed++)
                q = QuestService.create(level, from, DiplomacyService.day(level), new Random(seed)).orElse(null);
            helper.assertTrue(q != null && q.type() == QuestState.Type.DELIVER, "no delivery request");
            QuestState.get(level).put(q);
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(q.item()), q.count()));
            helper.assertTrue(QuestService.tryDeliver(player, from), "delivery refused");
            helper.assertTrue(player.getInventory().countItem(RRRegistries.DENARIUS.get()) == q.reward(), "reward not paid");
            helper.assertTrue(QuestState.get(level).of(from.id()) == null, "request still open");
            helper.succeed();
        } finally {
            CaravanState.get(level).caravans().removeIf(x -> x.from.equals(from.id()));
            QuestState.get(level).remove(from.id());
            level.getEntitiesOfClass(Entity.class, new AABB(center).inflate(60), e -> e instanceof Mule || e instanceof WanderingTrader
                    || !e.getPersistentData().getCompound(CaravanService.TAG).isEmpty()).forEach(Entity::discard);
            SettlementManager.get(level).all().removeIf(x -> x == from);
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
        }
    }
}
