package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.music.MusicNetwork.Around;
import io.github.iixtapout.rebuildrome.music.MusicService;
import io.github.iixtapout.rebuildrome.music.Tunes;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Whose music is heard where: inside the towns of a people and nowhere else. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MusicGameTests {
    private MusicGameTests() {}

    private static Around at(ServerPlayer p, BlockPos b) { p.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5); return MusicService.test(p); }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "music")
    public static void music_only_in_the_towns_of_its_people(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("orpheus".getBytes()), "Orpheus"));
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22)), far = mid.offset(2400, 0, 0);
        SettlementState village = DiplomacyGameTests.settlement(level, "thracian", "Orpheia" + System.nanoTime() % 1000, far, 1);
        SettlementState city = DiplomacyGameTests.settlement(level, "egyptian", "Menuthis" + System.nanoTime() % 1000, far.offset(900, 0, 0), 4);
        int colony = -1;
        try {
            Around a = at(p, far);
            helper.assertTrue(a.people().equals("thracian") && a.size() == Tunes.VILLAGE && !a.hush(), "in the village: " + a);
            var foe = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(3, 2, 3));
            p.setLastHurtByMob(foe);
            helper.assertTrue(at(p, far).hush(), "it plays on while he fights");
            p.setLastHurtByMob(null);
            foe.discard();
            helper.assertTrue(!at(p, far).hush(), "it stays silent after the fight");
            a = at(p, far.offset(900, 0, 0));
            helper.assertTrue(a.people().equals("egyptian") && a.size() == Tunes.CITY, "in the city: " + a);
            a = at(p, far.offset(450, 0, 0));
            helper.assertTrue(a.equals(Around.NOTHING), "in the wilderness: " + a);
            // ---- one's own town: only among its houses, not on all its land
            BlockPos hall = mid.above(4);
            colony = Integrations.colonies().createColonyForTest(level, hall, p, "Roma Canora");
            helper.assertTrue(Integrations.colonies().addBuildingForTest(level, hall, "townhall", 1, p), "no town hall");
            a = at(p, hall.offset(6, 0, 6));
            helper.assertTrue(a.people().equals("roman") && a.size() == Tunes.VILLAGE, "at home: " + a);
            a = at(p, hall.offset(90, 0, 0));
            helper.assertTrue(a.equals(Around.NOTHING), "outside of the own town: " + a);
        } finally {
            SettlementManager.get(level).remove(village.id());
            SettlementManager.get(level).remove(city.id());
            if (colony >= 0) Integrations.colonies().deleteColonyForTest(level, colony);
        }
        helper.succeed();
    }
}
