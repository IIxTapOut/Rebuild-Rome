package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Soldiers and merchants know which people they belong to, and there is a texture for every face. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PeopleGameTests {
    private PeopleGameTests() {}

    @GameTest(template = "empty_small", timeoutTicks = 100, batch = "people")
    public static void everybody_has_the_face_of_his_people(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        Map<Mob, String> men = new HashMap<>();
        CultureRegistry.INSTANCE.all().forEach((id, c) -> {
            Mob m = Garrison.spawnUnit(level, c.unitRoles().getFirst(), at, null);
            helper.assertTrue(m != null, "no soldier for " + id);
            helper.assertTrue(People.LOOKS.contains(id.getPath()), "no faces for the " + id);
            men.put(m, id.getPath());
        });
        helper.assertTrue(men.size() >= 7, "peoples missing");
        var trader = EntityType.WANDERING_TRADER.spawn(level, at, net.minecraft.world.entity.MobSpawnType.COMMAND);        // an ordinary one stays as he is
        List<String> missing = new ArrayList<>();
        for (String look : People.LOOKS) for (int k = 0; k < People.VARIANTS; k++)
            if (PeopleGameTests.class.getResource("/assets/rebuildrome/textures/entity/people/" + look + "_" + k + ".png") == null) missing.add(look + "_" + k);
        helper.assertTrue(missing.isEmpty(), "no texture: " + missing);
        // his face survives being saved
        Mob first = men.keySet().iterator().next();
        first.getPersistentData().putString(People.KEY, "guard#5");
        helper.runAfterDelay(5, () -> {
            men.forEach((m, look) -> helper.assertTrue(People.face(m).look().equals(look), People.of(m) + " instead of " + look));
            helper.assertTrue(trader == null || People.of(trader).isEmpty(), "the wandering trader has become " + (trader == null ? "" : People.of(trader)));
            var tag = new net.minecraft.nbt.CompoundTag();
            first.saveAsPassenger(tag);
            var copy = EntityType.create(tag, level).orElseThrow();
            helper.assertTrue(People.face(copy).equals(new People.Face("guard", 5)), "his face is lost: " + People.face(copy));
            men.keySet().forEach(m -> { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); });
            if (trader != null) trader.discard();
            helper.succeed();
        });
    }
}
