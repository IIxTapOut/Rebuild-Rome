package io.github.iixtapout.rebuildrome.gametest;

import com.mojang.authlib.GameProfile;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.retinue.ElephantRide;
import io.github.iixtapout.rebuildrome.retinue.MountBreed;
import io.github.iixtapout.rebuildrome.retinue.RetinueNetwork;
import io.github.iixtapout.rebuildrome.retinue.RetinueService;
import io.github.iixtapout.rebuildrome.retinue.RetinueState;
import io.github.iixtapout.rebuildrome.retinue.Stable;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StableGameTests {
    private static final class Rider extends FakePlayer {
        final boolean rich;
        Entity seat;

        Rider(GameTestHelper h, boolean rich) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "Eques"));
            Vec3 p = h.absoluteVec(new Vec3(12, 1, 12));
            setPos(p.x, p.y, p.z);
            setOnGround(true);
            this.rich = rich;
            getAbilities().instabuild = rich;
        }

        @Override public Entity getVehicle() { return seat; }
        @Override public boolean isCreative() { return rich; }
    }

    private static LivingEntity live(ServerLevel l, RetinueState.Companion c) { return RetinueService.live(l.getServer(), c); }

    private static void near(GameTestHelper h, double is, double should, String what) {
        h.assertTrue(Math.abs(is - should) < 1e-3, what + ": " + is + " instead of " + should);
    }

    /** One horse with a name and a rank, many saddles: breeds change its strength and its coat, nothing is lost. */
    @GameTest(template = "empty")
    public static void breeds_change_the_horse_not_its_rank(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TacticsGameTests.floor(h);
        Rider p = new Rider(h, true);
        h.assertTrue(Stable.buy(p, "rusticus") == Stable.Status.OK, "country horse not sold");
        var c = RetinueState.get(level.getServer()).of(p.getUUID(), "equus");
        h.assertTrue(live(level, c) instanceof Horse x && x.isTamed() && x.isSaddled() && x.getVariant() == Variant.CHESTNUT, "no saddled chestnut: " + live(level, c));
        Horse horse = (Horse) live(level, c);
        near(h, horse.getMaxHealth(), 36, "health of the country horse");
        near(h, horse.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.27, "speed of the country horse");
        String name = c.name;
        RetinueService.gain(level.getServer(), c, 300);
        int rank = c.level();
        h.assertTrue(rank > 2, "no rank: " + rank);
        h.assertTrue(Stable.buy(p, "rusticus") == Stable.Status.OWNED, "sold twice");
        horse.setBodyArmorItem(new ItemStack(Items.DIAMOND_HORSE_ARMOR));
        h.assertTrue(Stable.buy(p, "nisaeus") == Stable.Status.OK, "Nisaean not sold");
        horse = (Horse) live(level, c);
        near(h, horse.getMaxHealth(), 56 + rank - 1, "health of the Nisaean");
        near(h, horse.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.34, "speed of the Nisaean");
        h.assertTrue(c.trait("calcatio") == 2 && c.trait("audacia") > 0.04, "no nature: " + c.trait("calcatio"));
        h.assertTrue(c.name.equals(name) && c.level() == rank && horse.getBodyArmorItem().is(Items.DIAMOND_HORSE_ARMOR) && horse.getVariant() == Variant.WHITE, "name, rank, harness or coat lost");
        RetinueService.coat(level.getServer(), c, false);
        Variant chosen = horse.getVariant();
        // put away, saddled anew out of sight, and called again
        RetinueService.dismiss(p, c);
        h.assertTrue(live(level, c) == null && Stable.saddle(level.getServer(), c, "rusticus"), "cannot be saddled while away");
        RetinueService.call(p, c);
        horse = (Horse) live(level, c);
        near(h, horse.getMaxHealth(), 36 + rank - 1, "health back in the old saddle");
        h.assertTrue(horse.getVariant() == Variant.CHESTNUT && c.trait("calcatio") == 0, "still a Nisaean");
        // a tamed one takes the place, the bought ones wait in the stable
        Horse wild = h.spawn(EntityType.HORSE, 14, 1, 14);
        wild.setTamed(true);
        wild.setVariant(Variant.BLACK);
        h.assertTrue(RetinueService.claim(p, wild).isPresent() && live(level, c) == wild && c.breed.isEmpty(), "not claimed at once");
        h.assertTrue(wild.getBodyArmorItem().is(Items.DIAMOND_HORSE_ARMOR) && c.owns("nisaeus") && c.owns(""), "harness or stable lost");
        double own = wild.getMaxHealth();
        Stable.saddle(level.getServer(), c, "nisaeus");
        h.assertTrue(((Horse) live(level, c)).getVariant() == chosen, "chosen coat forgotten");
        Stable.saddle(level.getServer(), c, "");
        near(h, live(level, c).getMaxHealth(), own, "health of the tamed horse");
        h.assertTrue(((Horse) live(level, c)).getVariant() == Variant.BLACK, "coat of the tamed horse");
        // survives saving
        var tag = RetinueState.get(level.getServer()).save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        h.assertTrue(tag.toString().contains("nisaeus"), "stable not saved");
        h.assertTrue(RetinueNetwork.stable(p).getList("breeds", 10).size() == MountBreed.Registry.INSTANCE.all().size(), "menu incomplete");
        live(level, c).discard();
        h.succeed();
    }

    /** Peoples sell their own breed for less, to anybody who can pay; elsewhere there is nobody to buy from. */
    @GameTest(template = "empty")
    public static void peoples_sell_their_own_breed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TacticsGameTests.floor(h);
        Rider p = new Rider(h, false);
        var b = MountBreed.Registry.INSTANCE.byId("gallicus");
        h.assertTrue(Stable.status(p, b) == Stable.Status.PLACE, "sold in the wilderness: " + Stable.status(p, b));
        String faction = Integrations.factions().createAiFaction("Horse Gauls", "gallic").orElseThrow();
        SettlementState s = new SettlementState(UUID.randomUUID(), "gallic", "Epona", p.blockPosition().offset(20, 0, 0), p.blockPosition(), 2, faction, 0);
        SettlementManager.get(level).add(s);
        try {
            h.assertTrue(Stable.status(p, b) == Stable.Status.COST, "for nothing: " + Stable.status(p, b));
            h.assertTrue(Stable.status(p, MountBreed.Registry.INSTANCE.byId("numidicus")) == Stable.Status.PLACE, "Gauls sell Numidian horses");
            p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            h.assertTrue(Stable.buy(p, "gallicus") == Stable.Status.OK, "not sold");
            int left = p.getInventory().countItem(RRRegistries.DENARIUS.get());
            h.assertTrue(left == 192 - 135, "paid " + (192 - left) + " instead of 135");
            var c = RetinueState.get(level.getServer()).of(p.getUUID(), "equus");
            near(h, live(level, c).getMaxHealth(), 54, "health of the warhorse");
            live(level, c).discard();
        } finally {
            SettlementManager.get(level).remove(s.id());
        }
        h.succeed();
    }

    /** The own elephant wears its armours one after the other, throws enemies about, and is never lost. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void own_elephant_fights_for_its_rider(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TacticsGameTests.floor(h);
        Rider p = new Rider(h, true);
        h.assertTrue(Stable.buy(p, "elephas_turris") == Stable.Status.AFTER, "tower without an elephant");
        h.assertTrue(Stable.buy(p, "elephas") == Stable.Status.OK, "elephant not sold");
        var c = RetinueState.get(level.getServer()).of(p.getUUID(), "elephas");
        Mob beast = (Mob) live(level, c);
        near(h, beast.getMaxHealth(), 140, "health");
        h.assertTrue(People.of(beast).equals(Stable.gear(c.color, 0)), "cloth: " + People.of(beast));
        h.assertTrue(Stable.buy(p, "elephas_aes") == Stable.Status.OK && Stable.buy(p, "elephas_turris") == Stable.Status.OK, "armour not sold");
        near(h, beast.getArmorValue(), 16, "armour");
        near(h, beast.getMaxHealth(), 180, "health in full armour");
        h.assertTrue(People.of(beast).equals(Stable.gear(c.color, 2)) && c.trait("proboscis") == 4, "tower: " + People.of(beast));
        Vec3 at = h.absoluteVec(new Vec3(24, 1, 20));
        beast.moveTo(at.x, at.y, at.z, 0, 0);
        beast.setYBodyRot(0);
        beast.setNoAi(true);
        p.seat = beast;
        String foes = Integrations.factions().createAiFaction("Elephant Foes", "gallic").orElseThrow();
        List<Mob> men = TacticsGameTests.troop(h, "gallic", foes, 24, 23, "warrior", 3);
        for (Mob m : men) { m.setNoAi(true); m.setTarget(p); }
        h.runAfterDelay(4, () -> {
            float before = 0, after = 0;
            for (Mob m : men) before += m.getHealth();
            int hit = ElephantRide.tick(p, beast, c, 0.2);
            for (Mob m : men) after += m.getHealth();
            h.assertTrue(hit > 0 && after < before - 10, "hit " + hit + ", health " + before + " → " + after);
            RebuildRome.LOGGER.info("[Elephant] own: {} hits, health of three warriors {} -> {}", hit, before, after);
            men.forEach(Mob::discard);
            beast.setNoAi(false);
            beast.hurt(level.damageSources().generic(), 10000);
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(c.wounded() && live(level, c) == null, "the elephant died or is still there");
            c.healedAt = level.getServer().overworld().getGameTime();
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue(!c.wounded(), "not healed");
            p.seat = null;
            RetinueService.whistle(p);
            h.assertTrue(live(level, c) instanceof Mob m && m.getHealth() == m.getMaxHealth() && People.of(m).equals(Stable.gear(c.color, 2)), "did not come: " + live(level, c));
            live(level, c).discard();
            h.succeed();
        });
    }
}
