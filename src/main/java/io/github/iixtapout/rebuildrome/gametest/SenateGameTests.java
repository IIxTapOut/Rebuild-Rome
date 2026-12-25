package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.senate.Rubicon;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.skill.Deeds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The way up in Rome: before the consuls, to the first office, with a borrowed legion, and over the Rubicon. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SenateGameTests {

    /** A Rome that is there on paper: enough for everything that is settled in the senate. */
    static SettlementState rome(ServerLevel level, BlockPos at) {
        SettlementState s = DiplomacyGameTests.settlement(level, "roman", "Roma", at, 5);
        s.setCapital(true);
        CapitalState.Capital c = new CapitalState.Capital("roman");
        c.site = at;
        c.ruler = "Probatus";
        c.settlement = s.id();
        c.phase = CapitalState.Phase.STANDING;
        c.wonderBuilt = true;
        CapitalState.get(level).put(c);
        return s;
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "senate")
    public static void from_tribune_to_emperor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("senator".getBytes()), "Senator"));
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
        p.getInventory().clearContent();
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = rome(level, mid);
        SettlementState foe = DiplomacyGameTests.settlement(level, "gallic", "Alesia" + System.nanoTime() % 1000, mid.offset(500, 0, 0), 3);
        int colony = -1;
        double speed = RRConfig.SENATE_SPEED.get();
        int wait = RRConfig.SENATE_WAIT.get();
        try {
            RRConfig.SENATE_WAIT.set(0);
            helper.assertTrue(SenateService.on(level) && SenateService.inRome(p), "no senate");
            var m = SenateService.member(p);
            // ---- before the consuls: the charter, tools and four men
            helper.assertTrue(SenateService.open(p), "the senate does not open");
            helper.assertTrue(m.met && m.jobs.size() == 1 && m.jobs.getFirst().kind == SenateRules.Task.FOUND, "no order to found a city");
            helper.assertTrue(p.getInventory().countItem(RRRegistries.GROMA_ITEM.get()) == 1 && p.getInventory().countItem(Items.BREAD) >= 20, "a founder without tools");
            helper.assertTrue(m.loan != null && m.loan.of == 4, "no escort: " + (m.loan == null ? 0 : m.loan.of));
            helper.assertTrue(SenateService.title(p).orElse("").endsWith("tribune"), "title " + SenateService.title(p));
            String own = DiplomacyService.playerFaction(p).orElseThrow();
            helper.assertTrue(DiplomacyState.get(level).relation(own, rome.factionId()).alliance(), "Rome is no friend");
            // ---- a city is founded: the task is done by itself
            colony = Integrations.colonies().createColonyForTest(level, mid.offset(14, 0, 14), p, "Colonia Probata");
            EmpireState.get(level).forgetColony(colony);
            EmpireState.get(level).setTierOrder(colony, 1);
            int coins = p.getInventory().countItem(RRRegistries.DENARIUS.get());
            double standing = m.standing;
            SenateService.watch(level, java.util.List.of(p));
            helper.assertTrue(m.tasks == 1 && m.standing > standing + 5 && p.getInventory().countItem(RRRegistries.DENARIUS.get()) > coins, "founding was worth nothing: " + m.tasks + ", " + m.standing);
            // ---- goods for Rome
            SenateService.offers(level, p, m, 3);
            helper.assertTrue(m.jobs.size() == SenateRules.OFFERS, "offers: " + m.jobs.size());
            var goods = new SenateState.Job(++m.lastJob, SenateRules.Task.GOODS, "minecraft:wheat", 20, 4, 25, SenateRules.Party.POPULARES, 99);
            m.jobs.add(goods);
            SenateService.act(p, "take " + goods.id);
            SenateService.act(p, "give " + goods.id);
            helper.assertTrue(goods.have == 0, "something from nothing");
            p.getInventory().add(new ItemStack(Items.WHEAT, 32));
            SenateService.act(p, "give " + goods.id);
            helper.assertTrue(goods.done() && !m.jobs.contains(goods) && p.getInventory().countItem(Items.WHEAT) == 12, "wheat left: " + p.getInventory().countItem(Items.WHEAT));
            // ---- a deed counts for the task, for the standing and for a promise
            var camps = new SenateState.Job(++m.lastJob, SenateRules.Task.CAMPS, "", 1, 5, 35, SenateRules.Party.MILITARES, 99);
            camps.taken = true;
            m.jobs.add(camps);
            m.promises.add(new SenateState.Promise(SenateRules.Party.MILITARES, 99));
            int favour = m.favour(SenateRules.Party.MILITARES);
            Deeds.count(p, "camps");
            helper.assertTrue(camps.done() && m.promises.isEmpty() && m.favour(SenateRules.Party.MILITARES) > favour + 8, "the camp was cleared for nothing");
            // ---- election: gifts and promises win votes
            m.standing = 40;
            m.nextVote = 0;
            SenateService.act(p, "stand");
            helper.assertTrue(m.ballot != null && m.ballot.motion == null, "no election");
            p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            for (var q : SenateRules.Party.values()) { SenateService.act(p, "gift " + q); SenateService.act(p, "promise " + q); }
            helper.assertTrue(m.ballot.gifts[0] == 1 && m.ballot.promised[1], "nobody was won over");
            SenateService.act(p, "vote");
            helper.assertTrue(m.office == 1 && m.promises.size() == 3, "not elected: " + m.office);
            helper.assertTrue(SenateService.title(p).orElse("").endsWith("quaestor"), "title " + SenateService.title(p));
            // ---- a legion for a campaign, and what is lost of it
            m.office = 3;
            m.loan = null;
            m.standing = 95;
            m.nextVote = 0;
            for (int i = 0; i < 3; i++) m.favour[i] = 45;
            SenateService.act(p, "motion LEGION");
            SenateService.act(p, "vote");
            helper.assertTrue(m.loan != null && m.loan.of >= 12, "no legion: " + (m.loan == null ? 0 : m.loan.of));
            var men = level.getEntitiesOfClass(Mob.class, new AABB(mid).inflate(30), e -> e.getPersistentData().hasUUID(SenateService.LOAN));
            men.stream().filter(e -> m.loan.men.contains(e.getUUID())).limit(4).toList().forEach(Mob::kill);
            helper.assertTrue(m.loan.dead == 4, "dead: " + m.loan.dead);
            // ---- war with leave of the senate: Rome comes along and nobody minds
            m.office = 4;
            m.nextVote = 0;
            SenateService.act(p, "motion WAR " + foe.id());
            helper.assertTrue(m.ballot != null && m.ballot.targetName.equals(foe.name()), "no motion for war");
            SenateService.act(p, "vote");
            helper.assertTrue(DiplomacyState.get(level).relation(own, foe.factionId()).war() && DiplomacyState.get(level).relation(rome.factionId(), foe.factionId()).war(), "no war");
            helper.assertTrue(!DiplomacyService.act(p, rome.id(), DiplomacyRules.Action.DECLARE_WAR), "war with Rome without crossing the Rubicon");
            // ---- the Rubicon
            RRConfig.CIVIL_WAR.set(false);                                                     // the simple way: Rome's guards and the forum
            SenateService.act(p, "rubicon");
            helper.assertTrue(m.crossed && DiplomacyState.get(level).relation(own, rome.factionId()).war(), "no war with Rome");
            SenateService.watch(level, java.util.List.of(p));
            helper.assertTrue(DiplomacyState.get(level).relation(own, rome.factionId()).war(), "peace has come by itself");
            Rubicon.taken(level, p);
            helper.assertTrue(m.emperor && !m.crossed && SenateService.title(p).orElse("").endsWith("imperator"), "no emperor");
            // ---- saved and read again
            var copy = SenateState.load(SenateState.get(level).save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()), level.registryAccess()).of(p.getUUID());
            helper.assertTrue(copy.emperor && copy.office == m.office && copy.tasks == m.tasks && Math.abs(copy.standing - m.standing) < 1e-6, "not kept");
        } finally {
            RRConfig.CIVIL_WAR.set(true);
            RRConfig.SENATE_WAIT.set(wait);
            RRConfig.SENATE_SPEED.set(speed);
            level.getEntitiesOfClass(Mob.class, new AABB(mid).inflate(60), e -> e.getPersistentData().hasUUID(SenateService.LOAN)).forEach(net.minecraft.world.entity.Entity::discard);
            if (colony >= 0) { Integrations.colonies().deleteColonyForTest(level, colony); EmpireState.get(level).forgetColony(colony); }
            CapitalState.get(level).remove("roman");
            if (before != null) CapitalState.get(level).put(before);
            SettlementManager.get(level).remove(rome.id());
            SettlementManager.get(level).remove(foe.id());
            SenateState.get(level).forget(p.getUUID());
            p.getInventory().clearContent();
        }
        helper.succeed();
    }

    /** Switched off or made easy: offices come by themselves, motions need no vote, nothing is held against anybody. */
    @GameTest(template = "empty_small", timeoutTicks = 200, batch = "senate_easy")
    public static void the_senate_can_be_made_simple(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("easy".getBytes()), "Facilis"));
        BlockPos mid = helper.absolutePos(new BlockPos(3, 1, 3));
        p.moveTo(mid.getX(), mid.getY(), mid.getZ());
        SettlementState rome = rome(level, mid);
        int colony = -1;
        try {
            RRConfig.SENATE_ELECTIONS.set(false);
            RRConfig.SENATE_MOTIONS.set(false);
            RRConfig.SENATE_LENIENT.set(true);
            RRConfig.SENATE_OUTFIT.set(false);
            SenateService.open(p);
            var m = SenateService.member(p);
            helper.assertTrue(m.loan == null && p.getInventory().countItem(RRRegistries.GROMA_ITEM.get()) == 0, "tools though they are switched off");
            colony = Integrations.colonies().createColonyForTest(level, mid.offset(4, 0, 4), p, "Colonia Facilis");
            EmpireState.get(level).setTierOrder(colony, 3);
            m.standing = 60;
            SenateService.onStage(level, colony, 3, java.util.List.of(p));
            helper.assertTrue(m.office == 3, "office " + m.office + " though nothing is missing for the third");
            int coins = p.getInventory().countItem(RRRegistries.DENARIUS.get());
            m.nextVote = 0;
            SenateService.act(p, "motion SUBSIDY");
            helper.assertTrue(m.ballot == null && p.getInventory().countItem(RRRegistries.DENARIUS.get()) > coins, "no money without a vote");
            double standing = m.standing;
            SenateService.onWarDeclared(p);
            helper.assertTrue(m.standing == standing, "the lenient senate holds a war against one");
            RRConfig.SENATE.set(false);
            helper.assertTrue(!SenateService.on(level) && !SenateService.open(p) && SenateService.title(p).isEmpty(), "there is a senate though it is switched off");
        } finally {
            RRConfig.SENATE.set(true);
            RRConfig.SENATE_ELECTIONS.set(true);
            RRConfig.SENATE_MOTIONS.set(true);
            RRConfig.SENATE_LENIENT.set(false);
            RRConfig.SENATE_OUTFIT.set(true);
            if (colony >= 0) { Integrations.colonies().deleteColonyForTest(level, colony); EmpireState.get(level).forgetColony(colony); }
            CapitalState.get(level).remove("roman");
            SettlementManager.get(level).remove(rome.id());
            SenateState.get(level).forget(p.getUUID());
            p.getInventory().clearContent();
        }
        helper.succeed();
    }
}
