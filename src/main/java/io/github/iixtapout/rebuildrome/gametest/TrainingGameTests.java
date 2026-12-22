package io.github.iixtapout.rebuildrome.gametest;

import com.mojang.authlib.GameProfile;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.training.TrainingRules;
import io.github.iixtapout.rebuildrome.military.training.TrainingRules.Focus;
import io.github.iixtapout.rebuildrome.military.training.TrainingService;
import io.github.iixtapout.rebuildrome.military.veteran.VeteranService;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TrainingGameTests {
    private static BlockPos ground(GameTestHelper h, Rotation turn) {
        var bp = BlueprintLocator.load("rebuildrome/roma/" + TrainingService.BUILDING + ".blueprint").orElseThrow();
        BlockPos at = h.absolutePos(new BlockPos(4, 0, 4));
        BlueprintPlacer.place(h.getLevel(), bp, at, turn);
        return at.offset(16, 1, 15);
    }

    /** The stations are found however the builder turned the ground. */
    @GameTest(template = "empty", batch = "campus_turned", timeoutTicks = 100)
    public static void training_ground_has_its_stations(GameTestHelper h) {
        var c = TrainingService.read(h.getLevel(), ground(h, Rotation.CLOCKWISE_90));
        h.assertTrue(c.stations().get(Focus.BLADE).size() == 16, "posts: " + c.stations().get(Focus.BLADE).size());
        h.assertTrue(c.stations().get(Focus.THROW).size() == 6, "butts: " + c.stations().get(Focus.THROW).size());
        h.assertTrue(c.stations().get(Focus.SHIELD).size() == 10, "places: " + c.stations().get(Focus.SHIELD).size());
        h.assertTrue(c.stations().get(Focus.MARCH).size() == 8, "track: " + c.stations().get(Focus.MARCH).size());
        h.succeed();
    }

    /** Four men, four kinds of drill: they walk to their places, practise, and are better at it afterwards; an order ends it. */
    @GameTest(template = "empty", batch = "campus_drill", timeoutTicks = 700)
    public static void soldiers_drill_on_the_ground(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos site = ground(h, Rotation.NONE);
        level.setDayTime(2000);
        FakePlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Campidoctor"));
        p.setPos(Vec3.atBottomCenterOf(site));
        List<Mob> men = new ArrayList<>();
        Focus[] drill = {Focus.SHIELD, Focus.THROW, Focus.MARCH, Focus.BLADE};
        for (int i = 0; i < 4; i++) {
            var role = TacticsGameTests.culture("roman").unitRoles().stream().filter(r -> r.id().equals("hastati")).findFirst().orElseThrow();
            Mob m = Garrison.spawnUnit(level, role, site.offset(i * 2 - 3, 0, 6), null);
            h.assertTrue(Integrations.units().hire(m, p), "not hired");
            TrainingService.enlist(m, site, drill[i]);
            men.add(m);
        }
        double speed = men.get(2).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        h.onEachTick(() -> {
            if (h.getTick() % 10 == 0) TrainingService.drill(level, site, men, level.getGameTime() / 10 * 10);
            if (h.getTick() % 100 == 0) for (int i = 0; i < 4; i++) RebuildRome.LOGGER.info("[Drill] t{} {} at {} place {} post {}", h.getTick(), drill[i].id, men.get(i).position().subtract(Vec3.atLowerCornerOf(site)),
                    men.get(i).getPersistentData().getCompound(TrainingService.TAG).getInt("place"), Integrations.units().post(men.get(i)) == null ? null : Integrations.units().post(men.get(i)).subtract(Vec3.atLowerCornerOf(site)));
        });
        h.runAfterDelay(600, () -> {
            for (int i = 0; i < 4; i++) {
                RebuildRome.LOGGER.info("[Drill] {}: mastery {}, experience {}, at {}", drill[i].id, TrainingService.mastery(men.get(i)), VeteranService.xp(men.get(i)), men.get(i).blockPosition().subtract(site));
                h.assertTrue(TrainingService.mastery(men.get(i)) > 0.008 && TrainingService.mastery(men.get(i)) < 0.05, drill[i].id + ": " + TrainingService.mastery(men.get(i)) + " at " + men.get(i).blockPosition().subtract(site));
                h.assertTrue(VeteranService.xp(men.get(i)) > 0.3, drill[i].id + " no experience");
                TrainingService.dismiss(men.get(i));
                h.assertTrue(!TrainingService.drilling(men.get(i)), "still drilling");
            }
            // a master of the march is faster
            men.get(2).getPersistentData().getCompound(TrainingService.TAG).putDouble("mastery", 1);
            TrainingService.apply(men.get(2));
            double now = men.get(2).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            h.assertTrue(now > speed * (1 + TrainingRules.MARCH * 0.5), "march: " + speed + " -> " + now);
            men.forEach(Mob::discard);
            h.succeed();
        });
    }
}
