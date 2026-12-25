package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.arena.Arena;
import io.github.iixtapout.rebuildrome.arena.ArenaMatch;
import io.github.iixtapout.rebuildrome.arena.ArenaService;
import io.github.iixtapout.rebuildrome.arena.ArenaService.Fighter;
import io.github.iixtapout.rebuildrome.arena.Gladiator;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusService;
import io.github.iixtapout.rebuildrome.rome.stage.Audience;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** A day of games in the Colosseum: hunters and beasts first, then pairs, a whole troop, and at last the two best men of Rome. */
final class ColosseumShow extends Show {
    /** Middle of the sand, half its length and depth, in the blueprint (tools/roma/aeterna_ludi.py). */
    private static final double X = 51.5, Z = 43.5;
    private static final int LENGTH = 21, DEPTH = 13;
    private static final int PAUSE = 130, BETS = 260;

    private enum Act { HUNT, PAIR, TROOP, SECOND, FINAL }

    private final Arena arena;
    private final boolean great;
    private int act = -1, wait;
    private boolean prepared;
    private ArenaMatch match;
    private List<Fighter> pair = List.of();
    /** Somebody from a player's school is one of the pair. */
    private LudusService.Entry entry;
    private boolean closing;

    ColosseumShow(ServerLevel level, Venue v) {
        super(level, v, Event.GAMES, v.at(X, 1, Z), 95);
        arena = arena(v);
        great = !RomeDaysState.get(level).sponsor(RomeDays.day(level)).isEmpty();
        audience = Audience.of(level, v, middle, false);
    }

    public static Arena arena(ServerLevel level) {
        Venue v = Venue.of(level, Venue.COLOSSEUM);
        return v == null ? null : arena(v);
    }

    private static Arena arena(Venue v) { return new Arena(BlockPos.containing(v.at(X, 1, Z)), v.front(), v.block(47, 1, 91), LENGTH, DEPTH); }

    @Override
    boolean step() {
        if (audience == null) audience = Audience.of(level, venue, middle, false);
        if (audience == null) return false;
        long t = Math.floorMod(level.getDayTime(), (long) Calendar.DAY);
        if (closing) {
            if (age % 20 == 0) fill(0, 0.035);
            return audience.fill() > 0;
        }
        double most = great ? 0.97 : 0.78;
        if (act < 0 && t < event.from) {                                  // the people come
            if (age == 1) audience.fill(most * 0.75 * Math.clamp((t - (event.from - RomeDays.EARLY)) / (double) RomeDays.EARLY, 0, 1));
            if (age % 20 == 0) fill(most * 0.75, 0.012);
            return t >= event.from - RomeDays.EARLY - 200;
        }
        if (age == 1) audience.fill(most * 0.8);                          // somebody has come late: they sit there already
        if (age % 20 == 0) fill(most, 0.012);
        if (act < 0) {
            if (guests().isEmpty()) return true;
            act = 0;
            wait = 160;
            RomeDaysState.get(level).hold(event, RomeDays.day(level));
            clear(24);
            sound(RRSounds.FANFARE.get(), 1.4f, 1);
            audience.mood(Audience.Mood.ROAR, 120);
            title(Component.translatable("rebuildrome.rome.games").withStyle(ChatFormatting.GOLD), great ? Component.translatable("rebuildrome.rome.games.given", RomeDaysState.get(level).sponsor(RomeDays.day(level))) : Component.translatable("rebuildrome.rome.games.sub"), 70);
            tell(Component.translatable("rebuildrome.rome.games.program").withStyle(ChatFormatting.YELLOW).append(" ").append(RomeDays.seat("colosseum")));
            return true;
        }
        if (match != null) {
            if (ArenaService.runs(match)) return true;
            match = null;
            act++;
            prepared = false;
            wait = PAUSE;
        }
        if (act >= Act.values().length) { finish(); return true; }
        if (ArenaService.running(ArenaService.ROME) != null) return true;    // a player fights in between
        if (!prepared) { prepared = true; prepare(); }
        if (--wait > 0) return true;
        var p = guests().stream().findFirst().orElse(null);
        if (p == null) { wait = 20; return true; }
        begin(p);
        return true;
    }

    @Override String report() { return (closing ? "closing" : "act " + act) + (match != null ? " fighting" : "") + " fill " + (audience == null ? 0 : audience.fill()); }

    private long seed() { return RomeDays.day(level) * 31 + act * 7; }

    /** The next pair is made known, one can bet on it. */
    private void prepare() {
        Act a = Act.values()[act];
        pair = List.of();
        entry = null;
        if (a != Act.PAIR && a != Act.SECOND) return;
        entry = LudusService.entry(guests(), seed());
        pair = entry != null ? List.of(entry.own(), entry.foe()) : ArenaService.equals((int) (seed() % 100000));
        if (pair.size() < 2) return;
        wait = BETS;
        if (entry != null) entry.player().sendSystemMessage(Component.translatable("rebuildrome.ludus.next", name(entry.own()), name(entry.foe())).withStyle(ChatFormatting.GOLD));
        double c = entry != null ? entry.chance() : Gladiator.chance(pair.get(0).kind(), pair.get(1).kind());
        Bets.open(this, Component.translatable("rebuildrome.rome.bet.games"), List.of(new Bets.Runner(name(pair.get(0)), odds(c), 0xC23A2C), new Bets.Runner(name(pair.get(1)), odds(1 - c), 0x3E6FB4)), BETS);
    }

    private static int odds(double chance) { return io.github.iixtapout.rebuildrome.arena.ArenaRules.odds(chance); }

    private static Component name(Fighter f) { return Component.translatable("rebuildrome.arena.fighter", f.name(), Component.translatable("rebuildrome.unit." + f.kind().id())); }

    private void begin(net.minecraft.server.level.ServerPlayer p) {
        var known = Gladiator.Registry.INSTANCE;
        List<Fighter> a = new ArrayList<>(), b = new ArrayList<>();
        int n = (int) (seed() % 1000);
        switch (Act.values()[act]) {
            case HUNT -> {
                List<Gladiator> beasts = known.all().values().stream().filter(Gladiator::beast).sorted(java.util.Comparator.comparing(Gladiator::id)).toList();
                Gladiator hunter = known.get("provocator") != null ? known.get("provocator") : known.all().values().stream().filter(g -> !g.beast()).findFirst().orElse(null);
                if (beasts.isEmpty() || hunter == null) { act++; wait = 40; prepared = false; return; }
                for (int k = 0; k < 2; k++) { a.add(new Fighter(hunter, ArenaService.name(n + k * 5))); b.add(new Fighter(beasts.get((n + (great ? k : 0)) % beasts.size()), "")); }
                if (great) { a.add(new Fighter(hunter, ArenaService.name(n + 11))); b.add(new Fighter(beasts.get(n % beasts.size()), "")); }
            }
            case PAIR, SECOND -> { if (pair.size() == 2) { a.add(pair.get(0)); b.add(pair.get(1)); } }
            case TROOP -> { for (int k = 0; k < (great ? 4 : 3); k++) { var q = ArenaService.equals(n * 13 + k); if (q.size() == 2) { a.add(q.get(0)); b.add(q.get(1)); } } }
            case FINAL -> {
                Gladiator best = known.get("primus_palus");
                if (best != null) { a.add(new Fighter(best, ArenaService.name(n))); b.add(new Fighter(best, ArenaService.name(n + 7))); }
            }
        }
        if (a.isEmpty() || b.isEmpty()) { act++; wait = 40; prepared = false; return; }
        boolean bets = !pair.isEmpty();
        LudusService.Entry own = entry;
        ArenaMatch[] m = new ArenaMatch[1];
        match = m[0] = ArenaService.exhibit(level, arena, p, a, b, first -> {
            if (bets) Bets.settle(this, first ? 0 : 1);
            if (own != null) LudusService.fought(own, first, m[0] == null ? 0.5 : m[0].left(0, 0), great);
        });
        match.audience = audience;
        Component versus = Component.translatable("rebuildrome.arena.versus", match.names(true), match.names(false));
        for (var q : guests()) if (q != p) ArenaMatch.show(q, versus, match.kinds(), 60);
    }

    private void finish() {
        closing = true;
        audience.mood(Audience.Mood.ROAR, 120);
        sound(RRSounds.FANFARE.get(), 1.4f, 1);
        for (int k = 0; k < 6; k++) level.sendParticles(ParticleTypes.CHERRY_LEAVES, middle.x + Math.cos(k) * 16, middle.y + 16, middle.z + Math.sin(k) * 10, 160, 9, 2, 6, 0.01);
        title(Component.translatable("rebuildrome.rome.games.over").withStyle(ChatFormatting.GOLD), Component.empty(), 60);
        for (var p : guests()) RomeDays.attended(p, event, great);
    }

    @Override
    void end() {
        if (match != null && ArenaService.runs(match)) ArenaService.end(match);
        Bets.cancel(this);
        super.end();
    }
}
