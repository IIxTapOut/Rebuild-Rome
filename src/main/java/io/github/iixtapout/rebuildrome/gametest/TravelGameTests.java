package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.rome.travel.Carriage;
import io.github.iixtapout.rebuildrome.rome.travel.CarriageService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** The travelling wagon: room beside the town hall, the fare, and everybody who belongs to the traveller comes along. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TravelGameTests {
    private TravelGameTests() {}

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    private static double off(Entity e, BlockPos at) { return Math.hypot(e.getX() - at.getX(), e.getZ() - at.getZ()); }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "travel")
    public static void the_wagon_goes_to_rome_and_back(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("viator".getBytes()), "Viator"));
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22)), far = mid.offset(800, 0, 0);
        p.getInventory().clearContent();
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        List<Entity> all = new ArrayList<>();
        SettlementState rome = SenateGameTests.rome(level, far);
        int colony = -1, second = -1;
        try {
            colony = Integrations.colonies().createColonyForTest(level, mid, p, "Roma Viatoris");
            helper.assertTrue(colony >= 0, "no colony");
            // ---- a place for the wagon: level, free, and never where something stands
            BlockPos stand = CarriageService.stand(level, colony);
            helper.assertTrue(stand != null && Math.hypot(stand.getX() - mid.getX(), stand.getZ() - mid.getZ()) >= 7 && Math.hypot(stand.getX() - mid.getX(), stand.getZ() - mid.getZ()) < 60, "the wagon stands at " + stand + ", the town hall at " + mid);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) helper.assertTrue(level.getBlockState(stand.offset(x, 0, z)).getCollisionShape(level, stand).isEmpty(), "something in the way");
            // ---- who comes along: soldiers who follow him, on foot or on a horse, a cow on a rope; not the soldier on guard, not a strange pig
            p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
            Mob horse = EntityType.HORSE.create(level), cow = EntityType.COW.create(level), pig = EntityType.PIG.create(level);
            for (Mob m : List.of(horse, cow, pig)) { m.setNoAi(true); m.moveTo(mid.getX() + 1.5, mid.getY(), mid.getZ() + 1.5); level.addFreshEntity(m); all.add(m); }
            cow.setLeashedTo(p, false);
            Mob follows = Garrison.spawnUnit(level, BattleGameTests.role("roman", "hastati"), mid.offset(2, 0, 0), null), guards = Garrison.spawnUnit(level, BattleGameTests.role("roman", "hastati"), mid.offset(-2, 0, 0), null);
            for (Mob m : List.of(follows, guards)) { all.add(m); helper.assertTrue(Integrations.units().hire(m, p), "not hired"); }
            Integrations.units().followOwner(follows);
            Integrations.units().holdPosition(guards, guards.blockPosition());
            Mob rider = Garrison.spawnUnit(level, BattleGameTests.role("roman", "hastati"), mid.offset(3, 0, 1), null);          // a soldier on horseback brings his horse (the test player himself cannot ride)
            all.add(rider);
            helper.assertTrue(Integrations.units().hire(rider, p) && rider.startRiding(horse, true), "he falls off his horse");
            Integrations.units().followOwner(rider);
            // ---- no wagon, no money, no such place
            p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            helper.assertTrue(!CarriageService.ride(p, CarriageService.ROME), "rides without a wagon");
            Carriage c = wagon(level, mid, colony);
            all.add(c);
            helper.assertTrue(!CarriageService.ride(p, 987654) && !CarriageService.ride(p, colony), "rides to nowhere");
            p.getInventory().clearContent();
            helper.assertTrue(!CarriageService.ride(p, CarriageService.ROME), "rides for nothing");
            p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            helper.assertTrue(CarriageService.ride(p, CarriageService.ROME) && coins(p) == 64 - CarriageService.fare(800) && CarriageService.fare(800) >= 1, "paid " + (64 - coins(p)));
            helper.assertTrue(CarriageService.hurry(p) && !CarriageService.hurry(p), "no trip");
            helper.assertTrue(rider.getVehicle() == horse && off(horse, far) < 12, "the horse is at " + horse.position());
            helper.assertTrue(off(follows, far) < 16 && off(cow, far) < 16, "left behind: " + follows.position() + ", " + cow.position());
            helper.assertTrue(off(guards, mid) < 16 && off(pig, mid) < 16, "taken along: " + guards.position() + ", " + pig.position());
            helper.assertTrue(cow.getLeashHolder() == p, "the rope is torn");
            // ---- and from Rome into a city
            c.discard();
            second = Integrations.colonies().createColonyForTest(level, mid.offset(0, 0, 900), p, "Roma Ulterior");
            p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
            cow.moveTo(p.position());
            Carriage d = wagon(level, mid, CarriageService.ROME);
            all.add(d);
            helper.assertTrue(second >= 0 && CarriageService.ride(p, second) && CarriageService.hurry(p) && off(cow, mid.offset(0, 0, 900)) < 70, "not in his city: " + cow.position());
            helper.assertTrue(CarriageService.stand(level, colony).equals(stand), "the wagon wanders about");
        } finally {
            all.forEach(Entity::discard);
            for (int id : new int[]{colony, second}) if (id >= 0) Integrations.colonies().deleteColonyForTest(level, id);
            SettlementManager.get(level).remove(rome.id());
            if (before != null) CapitalState.get(level).put(before); else CapitalState.get(level).remove("roman");
        }
        helper.succeed();
    }

    private static Carriage wagon(ServerLevel level, BlockPos mid, int place) {
        Carriage c = new Carriage(RRRegistries.CARRIAGE.get(), level);
        c.place = place;
        c.moveTo(mid.getX() + 3.5, mid.getY(), mid.getZ() + 0.5, 0, 0);
        level.addFreshEntity(c);
        return c;
    }
}
