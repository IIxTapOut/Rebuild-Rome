package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.captive.CaptiveService;
import io.github.iixtapout.rebuildrome.captive.CaptiveState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.hunt.BeastKind;
import io.github.iixtapout.rebuildrome.hunt.HuntService;
import io.github.iixtapout.rebuildrome.hunt.HuntState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.scout.ScoutProbe;
import io.github.iixtapout.rebuildrome.scout.ScoutService;
import io.github.iixtapout.rebuildrome.scout.ScoutState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Random;

/** Hunts for named beasts, captives and scouts. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HuntGameTests {
    private HuntGameTests() {}

    /** Every kind of beast appears at its lair, attacks a player and leaves a trophy. */
    @GameTest(template = "empty", timeoutTicks = 4000, batch = "hunt")
    public static void beasts_attack_and_leave_trophies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lair = new BlockPos(47000, helper.absolutePos(BlockPos.ZERO).getY(), 47000);               // open land, no walls of other tests
        for (int cz = (lair.getZ() - 60) >> 4; cz <= (lair.getZ() + 60) >> 4; cz++) for (int cx = (lair.getX() - 60) >> 4; cx <= (lair.getX() + 60) >> 4; cx++) level.setChunkForced(cx, cz, true);
        var kinds = BeastKind.Registry.INSTANCE.all().values().stream().filter(k -> k.reward() > 0).toList();
        if (kinds.size() < 3 || kinds.stream().anyMatch(k -> k.entity().isEmpty())) throw new IllegalStateException("beasts: " + kinds);
        var hero = new PlayerBalanceTests.Duelist(level);
        level.addFreshEntity(hero);
        int[] at = {0}, since = {0};
        HuntState.Beast[] now = {null};
        double[] worst = {99};
        helper.onEachTick(() -> {
            if (at[0] >= kinds.size()) return;
            BeastKind k = kinds.get(at[0]);
            if (now[0] == null) {
                now[0] = HuntService.add(level, k, lair, new Random(3));
                hero.moveTo(lair.getX() + 0.5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, lair.getX(), lair.getZ() - 12), lair.getZ() - 12, 0, 0);
                hero.setHealth(hero.getMaxHealth());
                since[0] = 0;
                worst[0] = 99;
                return;
            }
            if (hero.invulnerableTime > 0) hero.invulnerableTime--;
            worst[0] = Math.min(worst[0], hero.getHealth());
            if (hero.getHealth() < 6) hero.setHealth(20);
            Mob beast = level.getEntitiesOfClass(Mob.class, new AABB(now[0].lair).inflate(60), m -> m.getPersistentData().hasUUID(HuntService.TAG)).stream().findFirst().orElse(null);
            if (++since[0] > 900) throw new IllegalStateException(k.id() + (beast == null ? " never came" : " does not attack: " + beast.position() + " target " + beast.getTarget() + " noAi " + beast.isNoAi()));
            if (beast == null || worst[0] > 19) return;
            RebuildRome.LOGGER.info("[GameTest] {}: {} health, first bite after {} ticks, {} damage", beast.getName().getString(), beast.getMaxHealth(), since[0], 20 - worst[0]);
            beast.invulnerableTime = 0;
            beast.hurt(level.damageSources().playerAttack(hero), 5000);
            var trophy = level.getEntitiesOfClass(ItemEntity.class, beast.getBoundingBox().inflate(4), e -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).toString().equals(k.trophy()));
            if (trophy.isEmpty()) throw new IllegalStateException(k.id() + ": no trophy");
            if (HuntState.get(level).of(now[0].id) != null) throw new IllegalStateException(k.id() + ": still hunted");
            trophy.forEach(ItemEntity::discard);
            beast.discard();
            now[0] = null;
            at[0]++;
        });
        helper.succeedWhen(() -> { 
            helper.assertTrue(at[0] >= kinds.size(), "beast " + at[0]);
            hero.discard();
            for (int cz = (lair.getZ() - 60) >> 4; cz <= (lair.getZ() + 60) >> 4; cz++) for (int cx = (lair.getX() - 60) >> 4; cx <= (lair.getX() + 60) >> 4; cx++) level.setChunkForced(cx, cz, false);
        });
    }

    /** A beaten enemy surrenders, is held in the city, and can be sold, taken into service or let go; a scout reports what he sees. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "captives")
    public static void captives_and_scouts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TacticsGameTests.floor(helper);
        var colonies = Integrations.colonies();
        var hero = new PlayerBalanceTests.Duelist(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22)), board = center.offset(0, 0, -4);
        hero.moveTo(center.getX(), center.getY(), center.getZ() - 2);
        level.addFreshEntity(hero);
        hero.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 40));
        int id = colonies.createColonyForTest(level, center, hero, "Roma Captiva");
        EmpireState.get(level).forgetColony(id);
        CaptiveService.always = true;
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(-6, 0, 0), "townhall", 3, hero), "town hall");
            CityTierService.update(level);
            level.setBlockAndUpdate(board, RRRegistries.RECRUITMENT_BOARD.get().defaultBlockState());
            String own = DiplomacyService.playerFaction(hero).orElseThrow();
            var town = DiplomacyGameTests.settlement(level, "gallic", "Alesia" + System.nanoTime() % 100000, center.offset(700, 0, 0), 3);
            DiplomacyService.set(level, own, town.factionId(), Relation.NEUTRAL.withReputation(-40).withFlags(true, false, false));
            for (Mob m : TacticsGameTests.troop(helper, "gallic", town.factionId(), 16, 30, "warrior", 3)) m.hurt(level.damageSources().playerAttack(hero), 5000);
            List<CaptiveState.Captive> held = List.copyOf(CaptiveState.get(level).of(id));
            helper.assertTrue(held.size() == 3, held.size() + " captives");
            var kneeling = level.getEntitiesOfClass(Mob.class, new AABB(center).inflate(20), m -> m.getTags().contains("rebuildrome_captive"));
            helper.assertTrue(kneeling.size() == 3 && kneeling.stream().allMatch(Mob::isNoAi), kneeling.size() + " kneel");
            int coins = hero.getInventory().countItem(RRRegistries.DENARIUS.get()), rep = DiplomacyState.get(level).relation(own, town.factionId()).reputation();
            helper.assertTrue(CaptiveService.act(hero, board, held.get(0).id() + ":ransom"), "no ransom");
            helper.assertTrue(hero.getInventory().countItem(RRRegistries.DENARIUS.get()) >= coins + 8, "ransom not paid");
            helper.assertTrue(CaptiveService.act(hero, board, held.get(1).id() + ":free"), "not freed");
            helper.assertTrue(DiplomacyState.get(level).relation(own, town.factionId()).reputation() == rep + 8, "his people should be thankful");
            helper.assertTrue(CaptiveService.act(hero, board, held.get(2).id() + ":serve"), "does not serve");
            helper.assertTrue(EmpireState.get(level).army(id).size() == 1 && CaptiveState.get(level).of(id).isEmpty(), "should be in the legion now");
            level.getEntitiesOfClass(Mob.class, new AABB(center).inflate(20), m -> Integrations.units().owned(m)).forEach(Mob::discard);

            helper.assertTrue(ScoutService.send(hero, town.id()), "no scout");
            helper.assertTrue(!ScoutService.send(hero, town.id()), "one scout at a time");
            ScoutProbe.home(level, town, hero, false);
            var r = ScoutState.get(level).report(town.id());
            helper.assertTrue(r != null && r.foot() == 10 && r.treasury() > 200 && r.plan() == 2, "report " + r);
            RebuildRome.LOGGER.info("[GameTest] scout: {}", r);
            hero.discard();
            helper.succeed();
        } finally {
            CaptiveService.always = false;
            colonies.deleteColonyForTest(level, id);
        }
    }
}
