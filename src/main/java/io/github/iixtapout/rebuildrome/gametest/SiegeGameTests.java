package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.build.GateBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.MainStreets;
import io.github.iixtapout.rebuildrome.siege.BatteringRam;
import io.github.iixtapout.rebuildrome.siege.GateService;
import io.github.iixtapout.rebuildrome.siege.Scaling;
import io.github.iixtapout.rebuildrome.siege.SiegeRules;
import io.github.iixtapout.rebuildrome.siege.SiegeState;
import io.github.iixtapout.rebuildrome.siege.Strongholds;
import io.github.iixtapout.rebuildrome.siege.TownGate;
import io.github.iixtapout.rebuildrome.siege.TownGateBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Sieges: gates that shut and give way, the battering ram, ladders, an army that helps itself. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SiegeGameTests {
    private SiegeGameTests() {}

    /** A wall across the field from west to east ({@code thick} deep, {@code high}), a gate in the middle that looks south. */
    private static Strongholds.Place wall(GameTestHelper h, String faction, int thick, int high, int strength) {
        TacticsGameTests.floor(h);
        for (int x = 0; x < 44; x++) for (int z = 20; z < 20 + thick; z++) for (int y = 1; y <= high; y++) if (Math.abs(x - 22) > 2 || y > 5) h.setBlock(x, y, z, Blocks.STONE_BRICKS);
        BlockPos gate = h.absolutePos(new BlockPos(22, 0, 20 + thick / 2));
        return new Strongholds.Place("test " + faction, "Probeort", faction, null, null, h.absolutePos(new BlockPos(22, 1, 8)), strength, List.of(new int[]{gate.getX(), gate.getZ(), 2, gate.getY()}));
    }

    private static String[] war(String test) {
        FactionAccess fa = Integrations.factions();
        String rome = fa.createAiFaction(test + " R", "roman").orElseThrow(), gauls = fa.createAiFaction(test + " G", "gallic").orElseThrow();
        fa.setRelation(rome, gauls, FactionAccess.Relation.ENEMY);
        return new String[]{rome, gauls};
    }

    private static TownGate gate(GameTestHelper h, Strongholds.Place p) {
        return SiegeState.get(h.getLevel()).gates().stream().filter(g -> g.place.equals(p.id())).findFirst().orElse(null);
    }

    private static void done(GameTestHelper h, Strongholds.Place p) {
        TownGate g = gate(h, p);
        if (g != null) { GateService.open(h.getLevel(), g); SiegeState.get(h.getLevel()).remove(g); }
        h.getLevel().getEntitiesOfClass(Mob.class, h.getBounds().inflate(20)).forEach(Mob::discard);
    }

    /** Shut in the face of the enemy, open again when he is gone, worn by axe and powder, mended after a day. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "siege_gate")
    public static void a_gate_shuts_wears_breaks_and_is_mended(GameTestHelper h) {
        String[] f = war("Torprobe");
        var place = wall(h, f[1], 5, 7, 140);
        var level = h.getLevel();
        long now = level.getGameTime();
        GateService.watch(level, place, now);
        h.assertTrue(gate(h, place) == null, "a gate without an enemy");
        List<Mob> men = TacticsGameTests.troop(h, "roman", f[0], 18, 34, "hastati", 6);
        GateService.watch(level, place, now);
        TownGate g = gate(h, place);
        h.assertTrue(g != null && g.closed && g.cells.size() == 25, "gate: " + (g == null ? "none" : g.closed + " " + g.cells.size()));
        BlockPos mid = g.foot.above(2);
        h.assertTrue(level.getBlockState(mid).getBlock() instanceof TownGateBlock && level.getBlockState(mid).getValue(TownGateBlock.AXIS) == Direction.Axis.X, "no leaves");
        GateService.hit(level, g, 50, men.getFirst());
        h.assertTrue(level.getBlockState(mid).getValue(TownGateBlock.WEAR) == 1, "wear " + level.getBlockState(mid));
        int left = g.left;
        level.explode(null, mid.getX() + 0.5, mid.getY(), mid.getZ() + 2.5, 4, Level.ExplosionInteraction.TNT);
        h.assertTrue(g.left < left - 20 && level.getBlockState(mid).getBlock() instanceof TownGateBlock, "powder: " + left + " -> " + g.left);
        men.forEach(Mob::discard);
        GateService.watch(level, place, now + SiegeRules.CALM - 20);
        h.assertTrue(g.closed, "opened too early");
        GateService.watch(level, place, now + SiegeRules.CALM + 20);
        h.assertTrue(!g.closed && level.getBlockState(mid).isAir(), "still shut");
        men = TacticsGameTests.troop(h, "roman", f[0], 18, 34, "hastati", 2);
        GateService.watch(level, place, now + 700);
        h.assertTrue(g.closed && g.left < 100, "not shut again");
        h.assertTrue(GateService.hit(level, g, 500, men.getFirst()) && g.broken && level.getBlockState(mid).isAir(), "not broken");
        GateService.watch(level, place, now + 720);
        h.assertTrue(!g.closed, "a broken gate shuts");
        men.forEach(Mob::discard);
        GateService.watch(level, place, now + 720 + SiegeRules.MEND + 20);
        h.assertTrue(!g.broken && g.left == 140, "not mended");
        var back = SiegeState.get(level).save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        h.assertTrue(back.getList("gates", 10).size() >= 1, "not saved");
        done(h, place);
        h.succeed();
    }

    /** Every gatehouse of the capitals (in all four directions) and of the hill forts can be shut. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "siege_gates")
    public static void every_gatehouse_can_be_shut(GameTestHelper h) {
        var level = h.getLevel();
        StringBuilder wrong = new StringBuilder();
        for (String pack : List.of("roma", "greece", "carthage", "egypt", "gallia", "germania", "thracia", "scythia", "illyria"))
            for (int side = 0; side < 4; side++) {
                TacticsGameTests.floor(h);
                for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(43, 30, 43)))) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                var b = BlueprintLocator.load("rebuildrome/" + pack + "/walls/porta.blueprint").orElseThrow();
                Rotation r = Rotation.values()[(side - 2) & 3];
                int[] a = BlueprintPlacer.rotate(b.anchor()[0], b.anchor()[2], b, r);
                BlockPos at = h.absolutePos(new BlockPos(22, 0, 22));
                BlueprintPlacer.place(level, b, new BlockPos(at.getX() - a[0], at.getY(), at.getZ() - a[1]), r);
                var place = new Strongholds.Place("test tor", "Tor", "tor", null, null, at, 340, List.of(new int[]{at.getX(), at.getZ(), side, at.getY()}));
                TownGate g = Strongholds.find(level, place, place.doors().getFirst());
                int n = g == null ? 0 : g.cells.size();
                RebuildRome.LOGGER.info("[Siege] gatehouse {} side {}: {} cells, foot {} {} {}", pack, side, n, g == null ? "-" : g.foot.getX() - at.getX(), g == null ? "-" : g.foot.getY() - at.getY(), g == null ? "-" : g.foot.getZ() - at.getZ());
                if (n < 20 || n > 45 || g.foot.getY() != at.getY() + 1) wrong.append(pack).append(side).append('=').append(n).append(' ');
            }
        for (String culture : List.of("gallic", "thracian", "illyrian"))
            for (int side = 0; side < 4; side++) {
                TacticsGameTests.floor(h);
                for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(43, 30, 43)))) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                var c = TacticsGameTests.culture(culture);
                int[] d = new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}}[side];
                BlockPos at = h.absolutePos(new BlockPos(22, 0, 22));
                GateBuilder.build(level, at, new MainStreets.Exit(0, 0, d[0], d[1]), GateBuilder.style(c.layout(), c.fortification().orElse(null), culture), culture, c.fortification().orElse(null), Blocks.GRAVEL.defaultBlockState());
                var place = new Strongholds.Place("test tor", "Tor", "tor", null, null, at, 160, List.of(new int[]{at.getX(), at.getZ(), side, Integer.MIN_VALUE}));
                TownGate g = Strongholds.find(level, place, place.doors().getFirst());
                int n = g == null ? 0 : g.cells.size();
                RebuildRome.LOGGER.info("[Siege] village gate {} side {}: {} cells, foot {}", culture, side, n, g == null ? "-" : g.foot.subtract(at).toShortString());
                if (n < 12 || n > 30 || Math.abs(g.foot.getY() - at.getY() - 1) > 1) wrong.append(culture).append(side).append('=').append(n).append(' ');
            }
        h.assertTrue(wrong.isEmpty(), "cannot be shut: " + wrong);
        h.succeed();
    }

    /** Six men and a ram before the gate of a town. */
    @GameTest(template = "empty", timeoutTicks = 3000, batch = "siege_ram")
    public static void a_ram_breaks_the_gate(GameTestHelper h) {
        String[] f = war("Rammprobe");
        var place = wall(h, f[1], 5, 7, 200);
        var level = h.getLevel();
        List<Mob> men = TacticsGameTests.troop(h, "roman", f[0], 18, 36, "hastati", 6);
        BatteringRam ram = BatteringRam.place(level, h.absolutePos(new BlockPos(22, 1, 33)).getBottomCenter(), 180, null, f[0], BatteringRam.Mode.ATTACK);
        GateService.watch(level, place, level.getGameTime());
        TownGate g = gate(h, place);
        h.assertTrue(g != null && g.closed, "gate open");
        int[] first = {0, 0};
        h.onEachTick(() -> {
            first[1] = Math.max(first[1], ram.hands());
            if (first[0] == 0 && g.left < g.full) { first[0] = (int) h.getTick(); RebuildRome.LOGGER.info("[Siege] first blow after {} ticks with {} men, {} from the gate", first[0], ram.hands(), String.format(java.util.Locale.ROOT, "%.2f", ram.position().distanceTo(g.before(0)))); }
            if (h.getTick() % 200 == 0) RebuildRome.LOGGER.info("[Siege] ram at {} ahead, {} men, gate {}", String.format(java.util.Locale.ROOT, "%.1f", ram.position().distanceTo(g.before(0))), ram.hands(), g.left);
        });
        h.succeedWhen(() -> {
            h.assertTrue(g.broken, "gate still stands with " + g.left + ", ram has " + ram.hands() + " men");
            RebuildRome.LOGGER.info("[Siege] the ram broke the gate after {} ticks, {} men at most", h.getTick(), first[1]);
            h.assertTrue(first[1] == SiegeRules.CREW, "crew " + first[1]);
            done(h, place);
        });
    }

    /** Eight men go over a town wall five blocks thick, one after the other, and stand inside. */
    @GameTest(template = "empty", timeoutTicks = 1600, batch = "siege_ladder")
    public static void men_climb_over_the_wall(GameTestHelper h) {
        String[] f = war("Leiterprobe");
        var place = wall(h, f[1], 5, 7, 200);
        var level = h.getLevel();
        for (int x = 0; x < 44; x += 2) h.setBlock(x, 8, 24, Blocks.STONE_BRICKS);                         // battlements
        List<Mob> men = TacticsGameTests.troop(h, "roman", f[0], 6, 32, "hastati", 8);
        GateService.watch(level, place, level.getGameTime());
        TownGate g = gate(h, place);
        var none = Scaling.raise(level, h.absolutePos(new BlockPos(22, 1, 34)), Direction.NORTH, f[0], null);
        h.assertTrue(none.isEmpty(), "a ladder against nothing");
        var l = Scaling.raise(level, h.absolutePos(new BlockPos(11, 1, 25)), Direction.NORTH, f[0], null);
        h.assertTrue(l.isPresent(), "no ladder");
        h.assertTrue(l.get().top - l.get().foot.getY() + 1 >= 7, "ladder too short: " + (l.get().top - l.get().foot.getY() + 1));
        h.succeedWhen(() -> {
            long in = men.stream().filter(m -> m.isAlive() && h.relativeVec(m.position()).z < 20).count();
            h.assertTrue(in == 8, "only " + in + " inside, over " + l.get().over);
            h.assertTrue(men.stream().noneMatch(m -> m.isNoGravity()), "still hanging");
            RebuildRome.LOGGER.info("[Siege] eight men over the wall after {} ticks, gate {}", h.getTick(), g.closed);
            done(h, place);
        });
    }

    /** An army without a player before a shut gate: builds its ram, leans ladders, gets in. */
    @GameTest(template = "empty", timeoutTicks = 4000, batch = "siege_army")
    public static void an_army_storms_a_walled_place_by_itself(GameTestHelper h) {
        String[] f = war("Sturmprobe");
        var place = wall(h, f[1], 5, 7, 200);
        var level = h.getLevel();
        List<Mob> men = TacticsGameTests.troop(h, "roman", f[0], 16, 32, "hastati", 14), foes = TacticsGameTests.troop(h, "gallic", f[1], 18, 8, "warrior", 5);
        int[] seen = {0, 0};
        h.onEachTick(() -> {
            if (h.getTick() % 20 == 0) GateService.watch(level, place, level.getGameTime());
            if (h.getTick() % 40 != 0) return;
            int rams = level.getEntitiesOfClass(BatteringRam.class, h.getBounds().inflate(20)).size();
            if (rams > 0 && seen[0] == 0) seen[0] = (int) h.getTick();
            if (seen[1] == 0 && men.stream().anyMatch(m -> h.relativeVec(m.position()).z < 19)) seen[1] = (int) h.getTick();
            if (h.getTick() % 400 == 0) RebuildRome.LOGGER.info("[Siege] {}: gate {} left, {} of 14 men ({} inside), {} of 5 warriors", h.getTick(), gate(h, place) == null ? -1 : gate(h, place).left, men.stream().filter(Mob::isAlive).count(),
                    men.stream().filter(m -> m.isAlive() && h.relativeVec(m.position()).z < 20).count(), foes.stream().filter(Mob::isAlive).count());
        });
        h.succeedWhen(() -> {
            h.assertTrue(foes.stream().noneMatch(Mob::isAlive), foes.stream().filter(Mob::isAlive).count() + " warriors left, ram " + seen[0] + ", inside " + seen[1]);
            RebuildRome.LOGGER.info("[Siege] taken after {} ticks: ram at {}, first man inside at {}, {} of 14 left", h.getTick(), seen[0], seen[1], men.stream().filter(Mob::isAlive).count());
            h.assertTrue(seen[0] > 0 && seen[1] > 0, "no ram or nobody over the wall");
            done(h, place);
        });
    }
}
