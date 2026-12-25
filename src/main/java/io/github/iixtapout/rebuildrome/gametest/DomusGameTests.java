package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.domus.DomusRules;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Piece;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Slot;
import io.github.iixtapout.rebuildrome.domus.DomusService;
import io.github.iixtapout.rebuildrome.domus.DomusState;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.skill.Deeds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The player's house in Rome: every wing fits every place, one walks from the street into all rooms and up all ladders, and nothing the player kept there is lost. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DomusGameTests {
    private DomusGameTests() {}

    private record Step(Slot slot, Piece piece, int level) {}

    @GameTest(template = "empty_small", timeoutTicks = 12000, batch = "domus")
    public static void house_grows_from_its_parts(GameTestHelper helper) {
        house(helper, 33000, 0, new Piece[][]{
                {Piece.BIBLIOTHECA, Piece.TURRIS, Piece.TRICLINIUM, Piece.ARMAMENTARIUM}, {Piece.BALNEUM, Piece.CUBICULA, Piece.SACRARIUM, Piece.VIRIDARIUM}, {Piece.OFFICINA, Piece.TRICLINIUM, Piece.BIBLIOTHECA, Piece.TURRIS}});
    }

    /** The same on a ground that looks to another side, with the wings on the other places. */
    @GameTest(template = "empty_small", timeoutTicks = 12000, batch = "domus_turned")
    public static void house_fits_a_turned_ground(GameTestHelper helper) {
        house(helper, 34000, 1, new Piece[][]{{Piece.ARMAMENTARIUM, Piece.SACRARIUM, Piece.CUBICULA, Piece.OFFICINA}, {Piece.VIRIDARIUM, Piece.ARMAMENTARIUM, Piece.TURRIS, Piece.BALNEUM}});
    }

    /** What the rooms are good for in the senate: gilded ones against none. */
    @GameTest(template = "empty_small", timeoutTicks = 200, batch = "senate_house")
    public static void rooms_help_the_senator(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rr_domus_senator".getBytes()), "Dominus"));
        BlockPos mid = helper.absolutePos(new BlockPos(3, 1, 3));
        p.moveTo(mid.getX(), mid.getY(), mid.getZ());
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid);
        DomusState st = DomusState.get(level);
        int wait = RRConfig.SENATE_WAIT.get();
        try {
            st.clear();
            RRConfig.SENATE_WAIT.set(0);
            double[] plain = favours(p), rich;
            st.owner = p.getUUID();
            double[][] with = new double[2][];
            for (int k = 0; k < 2; k++) {                                        // four wings at a time
                Piece[] w = k == 0 ? new Piece[]{Piece.BIBLIOTHECA, Piece.TURRIS, Piece.TRICLINIUM, Piece.OFFICINA} : new Piece[]{Piece.VIRIDARIUM, Piece.ARMAMENTARIUM, Piece.SACRARIUM, Piece.BALNEUM};
                for (int i = 0; i < 4; i++) st.put(Slot.WINGS.get(i), w[i], 2);
                with[k] = favours(p);
            }
            rich = with[0];
            RebuildRome.LOGGER.info("[GameTest] domus rooms: none {}, library/tower/dining hall/workshop {}, winter garden/armoury/shrine/bath {}", java.util.Arrays.toString(plain), java.util.Arrays.toString(with[0]), java.util.Arrays.toString(with[1]));
            helper.assertTrue(Math.abs(rich[0] / plain[0] - 1.2) < 0.01, "library: " + rich[0] / plain[0]);
            helper.assertTrue(plain[1] - rich[1] == 2, "tower: " + plain[1] + " and " + rich[1]);
            helper.assertTrue(Math.abs(rich[2] / plain[2] - 0.5) < 0.05 && rich[3] == plain[3], "dining hall: " + rich[2] / plain[2]);
            helper.assertTrue(Math.abs(rich[5] / plain[5] - 1.3) < 0.05, "workshop: " + rich[5] / plain[5]);
            helper.assertTrue(Math.abs(with[1][3] / plain[3] - 0.5) < 0.05 && Math.abs(with[1][4] / plain[4] - 0.5) < 0.05 && with[1][2] == plain[2], "winter garden or armoury");
            st.owner = java.util.UUID.randomUUID();
            helper.assertTrue(DomusService.room(p, Piece.SACRARIUM) == 0, "a stranger's shrine helps");
        } finally {
            RRConfig.SENATE_WAIT.set(wait);
            st.clear();
            CapitalState.get(level).remove("roman");
            if (before != null) CapitalState.get(level).put(before);
            SettlementManager.get(level).remove(rome.id());
            SenateState.get(level).forget(p.getUUID());
            p.getInventory().clearContent();
        }
        helper.succeed();
    }

    /** Standing for a deed, days to the next vote, prices of a gift to each party, the subsidy. */
    private static double[] favours(net.minecraft.server.level.ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        SenateState.get(level).forget(p.getUUID());
        var m = SenateService.member(p);
        m.met = true;
        m.office = 3;
        m.standing = 20;
        double[] out = new double[6];
        Deeds.count(p, "camps");
        out[0] = m.standing - 20;
        m.standing = 95;
        for (int i = 0; i < 3; i++) m.favour[i] = 50;
        SenateService.act(p, "motion SUBSIDY");
        for (var q : SenateRules.Party.values()) {
            p.getInventory().clearContent();
            for (int i = 0; i < 4; i++) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            SenateService.act(p, "gift " + q);
            out[2 + q.ordinal()] = 256 - p.getInventory().countItem(RRRegistries.DENARIUS.get());
        }
        p.getInventory().clearContent();
        SenateService.act(p, "vote");
        out[1] = m.nextVote - DiplomacyService.day(level);
        out[5] = p.getInventory().countItem(RRRegistries.DENARIUS.get());
        return out;
    }

    /** In the real Rome ({@link CapitalGameTests}): the ground is found, nobody builds without an office, a night in the chambers is worth something. */
    static void inRome(ServerLevel level) {
        DomusState st = DomusState.get(level);
        st.clear();
        DomusService.Site site = DomusService.site(level);
        CityGameTests.require(site != null, "no ground for the house of the player");
        var p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rr_domus_guest".getBytes()), "Hospes"));
        BlockPos in = site.at(10, 1, 30);
        p.setPos(in.getX() + 0.5, in.getY(), in.getZ() + 0.5);
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 640));
        CityGameTests.require(SenateService.inRome(p), "the ground is not in Rome");
        DomusService.act(p, "build HOUSE ATRIUM");
        CityGameTests.require(st.stands.isEmpty() && st.owner == null, "a tribune builds on the Palatine");
        st.owner = p.getUUID();
        st.put(Slot.FRONT_LEFT, Piece.CUBICULA, 2);
        DomusService.onWake(new net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent(p, false, true));
        CityGameTests.require(p.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION), "a night in one's own chambers is worth nothing");
        p.removeAllEffects();
        DomusService.onWake(new net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent(p, false, true));
        CityGameTests.require(!p.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION), "rested twice a day");
        RebuildRome.LOGGER.info("[GameTest] domus: ground in Rome at {}, turned {}", site.anchor().toShortString(), site.turns());
        st.clear();
        p.getInventory().clearContent();
        SenateState.get(level).forget(p.getUUID());
    }

    private static void house(GameTestHelper helper, int away, int turns, Piece[][] rounds) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = CityGameTests.middle(helper, away);
        CityGameTests.force(level, mid, 64, 0, true);
        DomusState st = DomusState.get(level);
        st.clear();
        DomusService.Site site = new DomusService.Site(turns == 0 ? mid.offset(0, 1, 22) : mid.offset(-22, 1, 0), turns);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rr_domus".getBytes()), "Dominus"));
        player.setPos(mid.getX() + 60.5, mid.getY() + 1, mid.getZ() + 60.5);
        player.getInventory().clearContent();
        // first the plain house, then it is gilded wing by wing; the house itself is rebuilt while the wings stand
        ArrayDeque<List<Step>> plan = new ArrayDeque<>();
        for (int r = 0; r < rounds.length; r++) {
            List<Step> l = new ArrayList<>();
            if (r == 0) { l.add(new Step(Slot.HOUSE, Piece.ATRIUM, 1)); l.add(new Step(Slot.COURT, Piece.PERISTYL, 1)); }
            Slot[] places = {Slot.FRONT_LEFT, Slot.BACK_LEFT, Slot.FRONT_RIGHT, Slot.BACK_RIGHT};
            for (int i = 0; i < 4; i++) l.add(new Step(places[i], rounds[r][i], 1 + (r + i) % 2));
            if (r == 1) { l.add(new Step(Slot.HOUSE, Piece.ATRIUM, 2)); l.add(new Step(Slot.COURT, Piece.PERISTYL, 2)); }
            plan.add(l);
        }
        List<PlacementQueue.Ticket> work = new ArrayList<>();
        int[] round = {0};
        BlockPos[] chest = {null};
        helper.runAfterDelay(20, () -> {
            for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z++) for (int y = -2; y <= 0; y++) level.setBlock(mid.offset(x, y, z), (y == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
            work.add(PlacementQueue.submitUrgent(level, PlacementQueue.clearBox(mid.offset(-40, 1, -40), mid.offset(40, 50, 40))));      // there may be a hill
            for (Step s : plan.peek()) work.add(set(level, site, st, s));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!work.isEmpty() && work.stream().allMatch(PlacementQueue.Ticket::isDone), "still under construction");
            try {
                if (chest[0] != null) {
                    CityGameTests.require(player.getInventory().countItem(Items.DIAMOND) == 7, "what lay in the chest is lost");
                    CityGameTests.require(level.getBlockEntity(chest[0]) == null, "the wing still stands");
                    player.getInventory().clearContent();
                    st.clear();
                    CityGameTests.force(level, mid, 64, 0, false);
                    return;
                }
                check(level, site, st, mid, turns, round[0]++);
                plan.poll();
                work.clear();
                if (plan.isEmpty()) work.add(keepsake(level, site, st, player, chest));
            } catch (IllegalStateException e) {
                RebuildRome.LOGGER.error("[GameTest] domus: {}", e.getMessage());
                st.clear();
                CityGameTests.force(level, mid, 64, 0, false);
                throw e;
            }
            if (!plan.isEmpty()) for (Step s : plan.peek()) work.add(set(level, site, st, s));
            helper.fail("next round");
        });
    }

    private static PlacementQueue.Ticket set(ServerLevel level, DomusService.Site site, DomusState st, Step s) {
        st.put(s.slot, s.piece, s.level);
        return DomusService.build(level, site, s.slot, s.piece, s.level, null);
    }

    /** A wing with something in its chest is pulled down: that has to come to the player. */
    private static PlacementQueue.Ticket keepsake(ServerLevel level, DomusService.Site site, DomusState st, net.minecraft.server.level.ServerPlayer player, BlockPos[] chest) {
        for (Slot s : Slot.WINGS) for (BlockPos p : BlockPos.betweenClosed(site.at(s.x + 1, 1, s.z + 1), site.at(s.x + 18, 20, s.z + 19))) {
            if (!(level.getBlockEntity(p) instanceof Container c) || c.getContainerSize() < 27) continue;
            chest[0] = p.immutable();
            c.setItem(0, new ItemStack(Items.DIAMOND, 7));
            st.put(s, null, 0);
            return DomusService.build(level, site, s, null, 1, player);
        }
        throw new IllegalStateException("not a single chest in the wings");
    }

    private static void check(ServerLevel level, DomusService.Site site, DomusState st, BlockPos mid, int turns, int round) {
        BlockPos street = site.at(30, 1, 47);
        Map<BlockPos, Double> feet = walk(level, street, mid);
        StringBuilder log = new StringBuilder();
        List<String> wrong = new ArrayList<>();
        for (var e : st.stands.entrySet()) {
            Slot s = e.getKey();
            int w = s.wing() ? 19 : 20, d = 20, things = 0, far = 0, top = 0;
            BlockPos lost = null;
            AABB box = AABB.encapsulatingFullBlocks(site.at(s.x, 0, s.z), site.at(s.x + w, 44, s.z + d));
            List<Map.Entry<BlockPos, Double>> here = feet.entrySet().stream().filter(f -> box.contains(f.getKey().getX() + 0.5, f.getValue() + 0.1, f.getKey().getZ() + 0.5)).toList();
            for (var f : here) top = Math.max(top, (int) Math.round(f.getValue() - street.getY()));
            for (BlockPos p : BlockPos.betweenClosed(site.at(s.x, 1, s.z), site.at(s.x + w, 40, s.z + d))) {
                BlockState b = level.getBlockState(p);
                if (!(b.getBlock() instanceof BedBlock || level.getBlockEntity(p) instanceof Container k && k.getContainerSize() > 8 || b.is(Blocks.CRAFTING_TABLE) || b.is(BlockTags.ANVIL) || b.is(Blocks.ENCHANTING_TABLE) || b.is(Blocks.LECTERN) || b.is(Blocks.LOOM) || b.is(Blocks.SMITHING_TABLE))) continue;
                things++;
                if (here.stream().noneMatch(f -> Math.abs(f.getValue() - p.getY()) < 3.1 && Math.hypot(f.getKey().getX() - p.getX(), f.getKey().getZ() - p.getZ()) < 3.3)) { far++; lost = p.immutable(); }
            }
            if (here.size() < 60) wrong.add(e.getValue() + " in " + s + ": only " + here.size() + " places to stand, is the door shut?");
            if (far > 0) wrong.add(e.getValue() + " in " + s + ": " + far + " of " + things + " things out of reach, e.g. " + lost.subtract(site.anchor()).toShortString());
            int stands = level.getEntitiesOfClass(ArmorStand.class, box).size();
            if (e.getValue() == Piece.ARMAMENTARIUM && stands < 3) wrong.add("armoury in " + s + " with " + stands + " suits of armour");
            log.append(String.format(java.util.Locale.ROOT, "%s%d %s: %d places up to %d, %d things; ", e.getValue(), st.levels.get(s), s, here.size(), top, things));
        }
        RebuildRome.LOGGER.info("[GameTest] domus turned {} round {}: {}", turns, round, log);
        if (!wrong.isEmpty()) for (int y : new int[]{1}) {                                    // a map of the ground floor: o = walked on, . = free, D = door
            StringBuilder map = new StringBuilder();
            for (int z = 0; z < DomusRules.DEPTH + 3; z++) {
                map.append('\n');
                for (int x = 0; x < DomusRules.WIDTH; x++) {
                    BlockPos p = site.at(x, y, z);
                    BlockState b = level.getBlockState(p);
                    boolean on = feet.entrySet().stream().anyMatch(f -> f.getKey().getX() == p.getX() && f.getKey().getZ() == p.getZ() && Math.abs(f.getValue() - p.getY()) < 1.1);
                    map.append(on ? 'o' : b.getBlock() instanceof DoorBlock ? 'D' : b.getCollisionShape(level, p).isEmpty() ? '.' : '#');
                }
            }
            RebuildRome.LOGGER.info("[GameTest] domus map {}", map);
        }
        CityGameTests.require(wrong.isEmpty(), String.join(" | ", wrong));
    }

    /** On foot from the street: over floors and stairs, through doors (which are left as they are) and up ladders. */
    private static Map<BlockPos, Double> walk(ServerLevel level, BlockPos from, BlockPos mid) {
        List<Map.Entry<BlockPos, BlockState>> doors = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-34, 0, -34), mid.offset(34, 44, 34))) if (level.getBlockState(p).getBlock() instanceof DoorBlock) doors.add(Map.entry(p.immutable(), level.getBlockState(p)));
        for (var d : doors) level.setBlock(d.getKey(), Blocks.AIR.defaultBlockState(), 2 | 16);
        Map<BlockPos, Double> feet = new HashMap<>();
        var q = new ArrayDeque<BlockPos>();
        double g0 = FormationService.ground(level, from.getX() + 0.5, from.getZ() + 0.5, from.getY());
        feet.put(BlockPos.containing(from.getX(), g0, from.getZ()), g0);
        q.add(BlockPos.containing(from.getX(), g0, from.getZ()));
        while (!q.isEmpty() && feet.size() < 40000) {
            BlockPos c = q.poll();
            double y = feet.get(c);
            for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c.getX() + n[0], z = c.getZ() + n[1];
                if (Math.abs(x - mid.getX()) > 36 || Math.abs(z - mid.getZ()) > 36) continue;
                double g = FormationService.ground(level, x + 0.5, z + 0.5, y);
                if (!Double.isNaN(g) && g - y <= 1.08 && y - g <= 3 && feet.putIfAbsent(BlockPos.containing(x, g, z), g) == null) q.add(BlockPos.containing(x, g, z));
                BlockPos l = new BlockPos(x, (int) Math.floor(y + 0.01), z);                  // a ladder beside: up to its end and off again on every side
                for (int k = -1; k <= 1; k++) if (level.getBlockState(l.above(k)).is(BlockTags.CLIMBABLE)) climb(level, l.above(k), feet, q);
            }
            if (level.getBlockState(c).is(BlockTags.CLIMBABLE)) climb(level, c, feet, q);
            if (level.getBlockState(c.below()).is(BlockTags.CLIMBABLE)) climb(level, c.below(), feet, q);
        }
        for (int half = 0; half < 2; half++) for (var d : doors) if ((d.getValue().getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) == (half == 0)) level.setBlock(d.getKey(), d.getValue(), 2 | 16);
        return feet;
    }

    private static void climb(ServerLevel level, BlockPos at, Map<BlockPos, Double> feet, ArrayDeque<BlockPos> q) {
        for (int dir : new int[]{1, -1}) for (BlockPos p = at; ; p = p.above(dir)) {
            boolean rung = level.getBlockState(p).is(BlockTags.CLIMBABLE);
            if (!rung && dir < 0 || !rung && !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
            for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                double g = FormationService.ground(level, p.getX() + n[0] + 0.5, p.getZ() + n[1] + 0.5, p.getY());
                BlockPos c = BlockPos.containing(p.getX() + n[0], Double.isNaN(g) ? 0 : g, p.getZ() + n[1]);
                if (!Double.isNaN(g) && Math.abs(g - p.getY()) <= 1.01 && feet.putIfAbsent(c, g) == null) q.add(c);
            }
            if (!rung) break;
        }
    }
}
