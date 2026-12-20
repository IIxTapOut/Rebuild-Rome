package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** M1 spike: AI factions without a player leader, diplomacy, and whether enemy soldiers fight each other. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecruitsGameTests {

    @GameTest(template = "empty_small")
    public static void recruits_ai_factions(GameTestHelper helper) {
        FactionAccess f = Integrations.factions();
        String greeks = f.createAiFaction("Athenai", "greek").orElseThrow();
        String gauls = f.createAiFaction("Avaricon", "gallic").orElseThrow();
        helper.assertTrue(f.factionExists(greeks) && f.factionExists(gauls), "AI factions not registered in Recruits");

        f.setRelation(greeks, gauls, FactionAccess.Relation.ENEMY);
        helper.assertTrue(f.getRelation(greeks, gauls) == FactionAccess.Relation.ENEMY, "relation A->B not ENEMY");
        helper.assertTrue(f.getRelation(gauls, greeks) == FactionAccess.Relation.ENEMY, "relation B->A not ENEMY");

        f.setRelation(greeks, gauls, FactionAccess.Relation.ALLY);
        helper.assertTrue(f.getRelation(greeks, gauls) == FactionAccess.Relation.ALLY, "relation not ALLY");
        helper.succeed();
    }

    @GameTest(template = "empty_small", timeoutTicks = 800)
    public static void recruits_enemy_soldiers_fight(GameTestHelper helper) {
        FactionAccess f = Integrations.factions();
        String a = f.createAiFaction("Sparta", "greek").orElseThrow();
        String b = f.createAiFaction("Gergovia", "gallic").orElseThrow();
        f.setRelation(a, b, FactionAccess.Relation.ENEMY);
        Mob[] s = spawnPair(helper, a, b);

        helper.succeedWhen(() -> {
            boolean targeted = s[0].getTarget() == s[1] || s[1].getTarget() == s[0];
            boolean hitByEnemy = s[0].getLastHurtByMob() == s[1] || s[1].getLastHurtByMob() == s[0];
            helper.assertTrue(targeted && hitByEnemy, "enemy soldiers have not fought each other yet (A target="
                    + name(s[0].getTarget()) + ", B target=" + name(s[1].getTarget()) + ")");
        });
    }

    /** Control: allied factions must stay peaceful. */
    @GameTest(template = "empty_small", timeoutTicks = 400)
    public static void recruits_allied_soldiers_stay_peaceful(GameTestHelper helper) {
        FactionAccess f = Integrations.factions();
        String a = f.createAiFaction("Korinthos", "greek").orElseThrow();
        String b = f.createAiFaction("Bibracte", "gallic").orElseThrow();
        f.setRelation(a, b, FactionAccess.Relation.ALLY);
        Mob[] s = spawnPair(helper, a, b);

        helper.runAtTickTime(300, () -> {
            helper.assertTrue(s[0].getLastHurtByMob() != s[1] && s[1].getLastHurtByMob() != s[0], "allies attacked each other");
            helper.assertTrue(s[0].getTarget() != s[1] && s[1].getTarget() != s[0], "allies target each other");
            helper.succeed();
        });
    }

    private static Mob[] spawnPair(GameTestHelper helper, String factionA, String factionB) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 0, z, Blocks.STONE);
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("recruits", "recruit"));
        Mob soldierA = (Mob) helper.spawn(type, 1, 1, 4);
        Mob soldierB = (Mob) helper.spawn(type, 7, 1, 4);
        Integrations.factions().assignToFaction(soldierA, factionA);
        Integrations.factions().assignToFaction(soldierB, factionB);
        return new Mob[]{soldierA, soldierB};
    }

    private static String name(LivingEntity e) {
        return e == null ? "none" : e.getName().getString();
    }
}
