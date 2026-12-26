package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.retinue.RetinueState;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.figures.Oaths;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.Venue;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusConsole;
import io.github.iixtapout.rebuildrome.rome.traces.TraceConsole;
import io.github.iixtapout.rebuildrome.rome.traces.TraceRules.Work;
import io.github.iixtapout.rebuildrome.rome.traces.TraceState;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** In a Rome that stands: men practise in the Ludus Magnus, one of them fights in the Colosseum, monuments, a name on an arch and trophies really appear, and the two great soldiers are won over. */
final class RomeSchool {
    private final ServerLevel level;
    private final CityState.City city;
    private final ServerPlayer p;
    private final Map<Work, Integer> where = new HashMap<>();
    private final Map<Work, List<net.minecraft.world.level.block.state.BlockState>> before = new HashMap<>();
    private int act, since;

    RomeSchool(ServerLevel level, CityState.City city) {
        this.level = level;
        this.city = city;
        p = CivilGameTests.player(level, "Lanista");
        TraceState st = TraceState.get(level);
        st.traces.clear();
        st.honours.clear();
        st.trophies.clear();
        var m = SenateService.member(p);
        m.met = true;
        m.office = Office.CONSUL.ordinal();
        RomeDays.observer = p;
        level.setDayTime(level.getDayTime() / 24000 * 24000 + 3000);
    }

    private static void require(boolean ok, String what) { if (!ok) throw new net.minecraft.gametest.framework.GameTestAssertException(what); }

    private void next() { act++; since = 0; }

    private void talk(String to, String what) { FigureService.act(p, to, what); }

    private void at(String building, double x, double y, double z) {
        var v = Venue.of(level, building).at(x, y, z);
        p.moveTo(v.x, v.y, v.z);
    }

    private static boolean trace(ServerPlayer p, String s) { return io.github.iixtapout.rebuildrome.rome.traces.TraceService.act(p, ("trace " + s).split(" ")); }

    private List<net.minecraft.world.level.block.state.BlockState> stones(int place) {
        List<net.minecraft.world.level.block.state.BlockState> l = new ArrayList<>();
        BlockPos g = TraceConsole.ground(level, place);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-1, 1, -1), g.offset(1, 6, 1))) l.add(level.getBlockState(q));
        return l;
    }

    private long letters(BlockPos at, double reach) { return level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(at).inflate(reach)).size(); }

    /** @return true when it is over */
    boolean step() {
        since++;
        switch (act) {
            case 0 -> {
                at("rome:ludi/ludus_magnus", 22.5, 1, 32);
                require(io.github.iixtapout.rebuildrome.rome.ludus.LudusService.act(p, "ludus buy".split(" ")), "cannot buy the school");
                LudusConsole.run(p, "stage 3".split(" "));
                LudusConsole.run(p, "men 6".split(" "));
                LudusConsole.run(p, "grow 45".split(" "));
                next();
            }
            case 1 -> {                                                              // the yard
                if (since < 100) return false;
                RebuildRome.LOGGER.info("[GameTest] school: {} people in the yard", LudusConsole.yard());
                require(LudusConsole.yard() == 8, "in the yard: " + LudusConsole.yard());
                at(Venue.COLOSSEUM, 51.5, 10, 58);
                next();
            }
            case 2 -> {                                                              // two fights, one of them two against two
                if (since < 60) return false;
                require(LudusConsole.yard() == 0, "they practise although nobody looks on");
                require(LudusConsole.run(p, "offer pair".split(" ")) && LudusConsole.run(p, "match 0 0 1".split(" ")), "no fight");
                require(!LudusConsole.run(p, "match 1 2".split(" ")), "two fights at once");
                next();
            }
            case 3, 4 -> {
                if (since < 60 || LudusConsole.busy(p) && since < 5000) return false;
                var s = LudusConsole.school(p);
                int fought = s.men.stream().mapToInt(x -> x.losses).sum() + s.wins;
                RebuildRome.LOGGER.info("[GameTest] school: fight over after {} ticks, {} victories, {} in the chest", since, s.wins, s.chest);
                require(!LudusConsole.busy(p) && fought >= (act == 3 ? 2 : 3) && s.chest > 0, "the fight brought nothing: " + fought + ", chest " + s.chest + " after " + since);
                if (act == 3) require(LudusConsole.run(p, "offer duel".split(" ")) && LudusConsole.run(p, "match 0 2".split(" ")), "no second fight");
                next();
            }
            case 5 -> {                                                              // monuments
                List<Integer> places = TraceConsole.places(level);
                RebuildRome.LOGGER.info("[GameTest] traces: {} places", places.size());
                require(places.size() >= 10, "only " + places.size() + " places for monuments");
                p.getInventory().add(new net.minecraft.world.item.ItemStack(io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get(), 64));
                io.github.iixtapout.rebuildrome.military.field.TriumphState.get(level).take(p.getUUID());          // counts as held
                for (Work w : new Work[]{Work.RIDER, Work.FOUNTAIN, Work.STATUE}) {
                    for (int k : places) if (!where.containsValue(k)) {
                        List<net.minecraft.world.level.block.state.BlockState> was = stones(k);
                        if (!trace(p, "set " + k + " " + w.id())) continue;
                        where.put(w, k);
                        before.put(w, was);
                        TraceState.get(level).at(k).ready = 0;
                        break;
                    }
                    require(where.containsKey(w), "no place for " + w);
                }
                require(!trace(p, "set " + where.get(Work.STATUE) + " column"), "two on one base");
                TraceConsole.run(p, new String[]{"arch"});
                TraceConsole.run(p, "trophy gallic".split(" "));
                TraceConsole.run(p, "trophy gallic".split(" "));
                TraceConsole.run(p, "trophy greek".split(" "));
                require(TraceState.get(level).trophies.size() == 2 && TraceState.get(level).honours.size() == 1, "trophies " + TraceState.get(level).trophies.size());
                next();
            }
            case 6, 7, 8 -> {
                Work w = new Work[]{Work.RIDER, Work.FOUNTAIN, Work.STATUE}[act - 6];
                BlockPos g = TraceConsole.ground(level, where.get(w));
                p.moveTo(g.getX() + 0.5, g.getY() + 12, g.getZ() + 0.5);
                if (since < 130 || PlacementQueue.pending() > 0 && since < 600) return false;
                var t = TraceState.get(level).at(where.get(w));
                long n = letters(g, 4);
                require(t.built && t.seen && !stones(t.at).equals(before.get(w)), w + " does not stand, built " + t.built + ", seen " + t.seen);
                require(n == (w == Work.FOUNTAIN ? 1 : 3), w + ": " + n + " lines");
                if (w == Work.STATUE) require(level.getEntitiesOfClass(ArmorStand.class, new AABB(g).inflate(2, 7, 2)).size() == 1, "nobody on the base");
                next();
            }
            case 9 -> {                                                              // the arch
                var a = city.plan.arches.get(TraceState.get(level).honours.getFirst().arch());
                BlockPos g = new BlockPos(city.x0 + a.x(), a.level() + 16, city.z0 + a.z());
                p.moveTo(g.getX() + 0.5, g.getY() + 8, g.getZ() + 0.5);
                if (since < 90) return false;
                require(letters(g, 4) == 6, "lines on the arch: " + letters(g, 4));
                next();
            }
            case 10 -> {                                                             // the Capitol
                at(Venue.CAPITOL, 24, 16, 42);
                if (since < 90) return false;
                var v = Venue.of(level, Venue.CAPITOL).at(24, 14, 40);
                long n = level.getEntitiesOfClass(ArmorStand.class, new AABB(BlockPos.containing(v)).inflate(24, 4, 24), e -> !e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()).size();
                require(n == 2, n + " trophies on the Capitol");
                next();
            }
            case 11 -> {                                                             // and away with it
                BlockPos g = TraceConsole.ground(level, where.get(Work.STATUE));
                p.moveTo(g.getX() + 0.5, g.getY() + 12, g.getZ() + 0.5);
                if (since < 20) return false;
                if (since == 20) require(trace(p, "remove " + where.get(Work.STATUE)), "it stays");
                if (since < 80 || PlacementQueue.pending() > 0 && since < 600) return false;
                require(stones(where.get(Work.STATUE)).equals(before.get(Work.STATUE)) && letters(g, 3) == 0, "the old statue is not back");
                require(level.getEntitiesOfClass(ArmorStand.class, new AABB(g).inflate(2, 7, 2)).isEmpty(), "he still stands there");
                next();
            }
            case 12 -> {                                                             // Scaeva wants his shield back
                p.getAbilities().instabuild = true;                                  // speaks to them from afar
                talk("scaeva", "tale");
                talk("scaeva", "tale");
                require(Oaths.step(p, Figure.SCAEVA) == 2, "he does not say where his shield is: " + Oaths.step(p, Figure.SCAEVA));
                talk("scaeva", "shield");
                require(Oaths.step(p, Figure.SCAEVA) == 2, "he has it without anybody bringing it");
                talk("corvus", "shield");
                talk("scaeva", "shield");
                talk("scaeva", "join");
                var c = RetinueState.get(p.server).of(p.getUUID(), "custos_scuti");
                require(c != null && c.legend.equals("scaeva") && c.name.equals("Cassius Scaeva") && c.past.equals("oath") && Oaths.sworn(p, Figure.SCAEVA), "Scaeva does not come along");
                require(FigureService.where(level, Figure.SCAEVA).isEmpty(), "he is still in the streets: " + FigureService.where(level, Figure.SCAEVA));
                talk("dentatus", "tale");
                talk("dentatus", "tale");
                talk("dentatus", "join");
                require(!Oaths.sworn(p, Figure.DENTATUS), "Dentatus follows without a fight");
                level.setDayTime(level.getDayTime() / 24000 * 24000 + 3000);
                talk("dentatus", "duel");
                require(Oaths.duelling(p), "no duel");
                next();
            }
            case 13 -> {                                                             // the ninth duel
                var c = RomeDays.colosseum(level).centre();
                var foes = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(c).inflate(40, 12, 40), e -> e.getTags().contains(io.github.iixtapout.rebuildrome.arena.ArenaMatch.TAG) && !e.isNoAi());
                p.moveTo(c.getX() + 3.5, c.getY(), c.getZ() + 0.5);
                p.setHealth(p.getMaxHealth());
                if (foes.isEmpty() && since < 900 && Oaths.duelling(p) && Oaths.step(p, Figure.DENTATUS) == 2) return false;
                if (Oaths.step(p, Figure.DENTATUS) == 2) {
                    require(foes.size() == 1 && foes.getFirst().getMaxHealth() >= 45, foes.size() + " against him after " + since);
                    RebuildRome.LOGGER.info("[GameTest] duel: {} with {} health, {} armour, {} damage", foes.getFirst().getName().getString(), foes.getFirst().getMaxHealth(), foes.getFirst().getArmorValue(), foes.getFirst().getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
                    io.github.iixtapout.rebuildrome.integration.Integrations.units().disableShield(foes.getFirst());
                    foes.getFirst().invulnerableTime = 0;
                    foes.getFirst().hurt(level.damageSources().playerAttack(p), 5000);
                    require(since < 1200, "he cannot be beaten");
                    return false;
                }
                require(Oaths.step(p, Figure.DENTATUS) == 4, "won, and nothing comes of it");
                if (Oaths.duelling(p) && since < 1500) return false;
                talk("dentatus", "join");
                var d = RetinueState.get(p.server).of(p.getUUID(), "custos_gladii");
                require(d != null && d.legend.equals("dentatus") && d.name.equals("Siccius Dentatus"), "Dentatus does not come along");
                return true;
            }
        }
        return false;
    }

    void end() {
        for (var c : RetinueState.get(p.server).of(p.getUUID())) {
            var e = io.github.iixtapout.rebuildrome.retinue.RetinueService.live(p.server, c);
            if (e != null) e.discard();
        }
        RomeDays.observer = null;
        RomeDays.stop();
        TraceState st = TraceState.get(level);
        st.traces.clear();
        st.honours.clear();
        st.trophies.clear();
        LudusConsole.school(p).men.clear();
        LudusConsole.school(p).stage = 0;
        SenateService.member(p).office = 0;
        p.stopRiding();
        p.getInventory().clearContent();
    }
}
