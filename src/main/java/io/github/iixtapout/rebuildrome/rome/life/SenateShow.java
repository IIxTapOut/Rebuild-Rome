package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.life.LifeService;
import io.github.iixtapout.rebuildrome.life.Spot;
import io.github.iixtapout.rebuildrome.life.Townsman.Pose;
import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.rome.Curia;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.stage.Troupe;
import io.github.iixtapout.rebuildrome.rome.stage.Troupe.Actor;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * A meeting of the senate: the fathers come, one matter is debated, the player is asked for his advice, and then everybody walks over to
 * the side he is for. What a player has brought before the senate himself is voted on in the same way while he is in the hall.
 */
final class SenateShow extends Show {
    static final int TOPICS = 8;
    static final String[] TOPIC = {"grain", "border", "veterans", "water", "games", "pirates", "citizens", "road"};
    /** So many votes more has whoever speaks for his motion himself. */
    static final int PRESENT = 12;
    /** Middle of the hall and height of its floor in the blueprint (tools/roma/aeterna_forum.py). */
    private static final double C = 14.5, FLOOR = 1;
    private static final int NAMES = 10, ADVICE = 700;

    /** A place on the benches: side (−1, 1), row, z. */
    private record Bench(int s, int k, double z, Vec3 at, float yaw) {}

    private final class Father {
        final Actor actor;
        final Bench bench;
        final int name;
        /** Side he has gone to in a division, 0 = sits. */
        int gone;
        Father(Actor actor, Bench bench, int name) { this.actor = actor; this.bench = bench; this.name = name; }
    }

    private final Troupe troupe = new Troupe(level, (a, p) -> SenateService.open(p));
    private final List<Bench> free = new ArrayList<>();
    private final List<Father> fathers = new ArrayList<>();
    private final Random rnd = new Random();
    private final AABB hall;
    private final String topic;
    private final int seats;
    private Actor herald;
    private boolean opened, closing;
    /** Player → party he has sided with, −1 = asked. */
    private final Map<UUID, Integer> advice = new HashMap<>();
    private long asked = -1;
    private Party carried;
    /** Divisions a player waits for, so that nothing is lost if the house burns down. */
    private final List<Runnable> owed = new ArrayList<>();
    private final java.util.Set<UUID> movers = new java.util.HashSet<>();

    SenateShow(ServerLevel level, Venue v) {
        super(level, v, Event.SENATE, v.at(C, FLOOR, 18), 60);
        Vec3 a = v.at(2, 0, 2), b = v.at(27, 20, 34);
        hall = new AABB(Math.min(a.x, b.x), a.y, Math.min(a.z, b.z), Math.max(a.x, b.x), b.y, Math.max(a.z, b.z));
        topic = TOPIC[(int) Math.floorMod(RomeDays.day(level) * 5 + 3, (long) TOPICS)];
        var bp = BlueprintLocator.load(v.path() + ".blueprint");
        if (bp.isPresent()) for (int[] s : bp.get().spots()) {
            if (s[0] != Spot.Kind.SIT.ordinal()) continue;
            double z = s[3] + 0.5;
            int side = s[1] < C ? -1 : 1, row = (int) (s[2] - FLOOR);
            if (row == 0 && (s[3] == 18)) continue;                       // the seats of honour are for guests
            free.add(new Bench(side, row, z, v.at(s[1] + 0.5, s[2], z), v.yaw(s[4])));
        }
        Collections.shuffle(free, rnd);
        free.sort(java.util.Comparator.comparingInt(Bench::k));            // the front rows fill first
        seats = Math.min(free.size(), 36);
        Curia.meeting = true;
        CapitalService.rome(level);
        Curia.rise(level, hall);
    }

    @Override String report() { return (opened ? "opened" : "waiting") + (closing ? " closing" : "") + " seated " + fathers.stream().filter(f -> f.actor.sits()).count() + " of " + fathers.size() + " gone " + fathers.stream().filter(f -> f.gone != 0).count() + " asked " + advice + " carried " + carried; }

    /** Those who are in the house. */
    List<ServerPlayer> inside() { return RomeDays.players(level).stream().filter(p -> hall.contains(p.position())).toList(); }

    private Vec3 at(double x, double z) { return venue.at(x, FLOOR, z); }

    private Vec3 door() { return at(C + rnd.nextInt(3) - 1, 32.5); }

    /** The way from the door to a bench. */
    private Vec3[] way(Bench b) {
        List<Vec3> w = new ArrayList<>();
        w.add(at(C + b.s * (0.8 + rnd.nextDouble()), 29.5));
        w.addAll(up(b));
        return w.toArray(Vec3[]::new);
    }

    /** From the floor of the hall to a bench. */
    private List<Vec3> up(Bench b) {
        double lane = C + b.s * 3.4, stand = C + b.s * (5 + 2 * b.k);
        if (b.k == 0) return List.of(at(lane, b.z), at(stand - b.s * 0.3, b.z));
        double gang = List.of(14.5, 20.5, 26.5).stream().min(java.util.Comparator.comparingDouble(g -> Math.abs(g - b.z))).orElse(20.5);
        return List.of(at(lane, gang), at(stand, gang), at(stand, b.z));
    }

    private static Vec3[] back(List<Vec3> w) { List<Vec3> r = new ArrayList<>(w); Collections.reverse(r); return r.toArray(Vec3[]::new); }

    private void come(boolean seated) {
        if (free.isEmpty() || fathers.size() >= seats) return;
        Bench b = free.remove(0);
        Actor a = troupe.enter(rnd.nextInt(5) < 2 ? Wardrobe.ELDER : Wardrobe.TOGA, rnd.nextInt(16), seated ? b.at : door(), venue.yaw(180), true);
        a.pace = 0.075 + rnd.nextDouble() * 0.02;
        a.eyes = at(C, 16);
        fathers.add(new Father(a, b, fathers.size() % NAMES));
        if (seated) a.place(b.at, b.yaw, true); else a.go(way(b)).sit(b.at, b.yaw);
    }

    private void leave(Father f) {
        List<Vec3> w = new ArrayList<>(up(f.bench));
        Collections.reverse(w);
        w.add(at(C + f.bench.s * 0.7, 30));
        w.add(at(C + f.bench.s * 0.7, 34.5));
        w.add(at(C + f.bench.s * 2, 38.5));
        f.actor.drop().stay(rnd.nextInt(260), Pose.STAND).go(w.toArray(Vec3[]::new)).then(() -> {
            var t = troupe.release(f.actor);
            if (!LifeService.adopt(level, t)) t.discard();                 // on into the streets
        });
    }

    @Override
    boolean step() {
        long t = Math.floorMod(level.getDayTime(), (long) Calendar.DAY);
        if (herald == null) {
            herald = troupe.enter(Wardrobe.MAN, 3, venue.at(C, 2, 7.3), venue.yaw(0), true);
            herald.eyes = at(C, 18);
            herald.place(venue.at(C, 2, 7.3), venue.yaw(0), false);
            int there = (int) (seats * Math.clamp((t - (event.from - RomeDays.EARLY)) / (double) RomeDays.EARLY, 0, 1));
            for (int k = 0; k < there; k++) come(true);
        }
        if (fathers.size() < seats && !closing && age % Math.max(12, RomeDays.EARLY / seats - 6) == 0) come(false);
        if (closing) return fathers.stream().anyMatch(f -> troupe.has(f.actor.body));
        if (age % 110 == 60) level.playSound(null, middle.x, middle.y + 2, middle.z, RRSounds.MURMUR.get(), SoundSource.AMBIENT, asked >= 0 || !opened ? 0.22f : 0.08f, 0.85f + rnd.nextFloat() * 0.1f);
        if (!opened) {
            if (age % 90 == 0) chat();
            if (t >= event.to || t < event.from - RomeDays.EARLY - 200) { close(false); return true; }
            if (t < event.from || inside().isEmpty()) return true;       // nothing begins without a guest
            opened = true;
            RomeDaysState.get(level).hold(event, RomeDays.day(level));
            script();
        }
        if (!play()) close(true);
        return true;
    }

    // ------------------------------------------------------------------ the agenda

    private static Component t(String key, Object... args) { return Component.translatable("rebuildrome.rome.senate." + key, args); }

    private Component about(String part) { return t("topic." + topic + "." + part); }

    private static String key(Party q) { return q.name().toLowerCase(java.util.Locale.ROOT); }

    /** Heard by everybody in the hall. */
    private void hear(Component who, Component what) { for (ServerPlayer p : inside()) p.sendSystemMessage(Component.empty().append(who.copy().withStyle(ChatFormatting.GOLD)).append(": ").append(what).withStyle(ChatFormatting.WHITE)); }

    private void call(Component what, int ticks) {
        herald.say(what, ticks);
        hear(t("herald"), what);
    }

    /** Small talk before the beginning, remarks during the speeches. */
    private void chat() { sitting().ifPresent(f -> f.actor.body.say(t("talk." + rnd.nextInt(6)), 80)); }

    private void remark() { for (int k = 0; k < 2; k++) sitting().ifPresent(f -> f.actor.body.say(t("remark." + rnd.nextInt(7)), 50)); }

    private java.util.Optional<Father> sitting() {
        List<Father> l = fathers.stream().filter(f -> f.actor.sits() && f.actor.body.speech() == null).toList();
        return l.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(l.get(rnd.nextInt(l.size())));
    }

    private void script() {
        beat(130, () -> {
            for (ServerPlayer p : inside()) io.github.iixtapout.rebuildrome.arena.ArenaMatch.show(p, t("title").copy().withStyle(ChatFormatting.GOLD), about("title"), 70);
            call(t("open"), 110);
            fathers.forEach(f -> f.actor.eyes = herald.body.position());
        });
        beat(130, () -> call(about("question"), 120));
        List<Party> order = new ArrayList<>(List.of(Party.values()));
        Collections.shuffle(order, rnd);
        for (Party q : order) speech(q);
        beat(ADVICE, this::ask, () -> answered());
        beat(60, this::decide);
        beat(1, () -> between(() -> division(share(), t("motion", about(key(carried))), yes -> settle())));
        beat(200, () -> { }, () -> fathers.stream().allMatch(f -> f.gone == 0 && f.actor.sits()));
    }

    /** One of a party comes down to the middle, says what he thinks, and goes back. */
    private void speech(Party q) {
        Father[] who = new Father[1];
        Vec3 stand = at(C, 17);
        beat(240, () -> {
            List<Father> l = new ArrayList<>(fathers.stream().filter(f -> f.actor.sits() && f.bench.k == 0).toList());
            if (l.isEmpty()) l.addAll(fathers.stream().filter(f -> f.actor.sits()).toList());
            if (l.isEmpty()) return;
            Father f = who[0] = l.get(rnd.nextInt(l.size()));
            f.actor.eyes = null;
            f.actor.go(back(up(f.bench))).go(stand).face(venue.yaw(f.bench.s > 0 ? 90 : -90));
            fathers.forEach(o -> { if (o != f) o.actor.eyes = stand; });
        }, () -> who[0] == null || !who[0].actor.busy());
        beat(190, () -> {
            if (who[0] == null) return;
            Component words = about(key(q) + ".speech");
            who[0].actor.say(words, 180);
            hear(t("speaker", t("name." + who[0].name), Component.translatable("rebuildrome.senate.party." + key(q))), words);
            remark();
        });
        beat(20, () -> {
            if (who[0] == null) return;
            Father f = who[0];
            f.actor.go(up(f.bench).toArray(Vec3[]::new)).sit(f.bench.at, f.bench.yaw);
            level.playSound(null, middle.x, middle.y + 2, middle.z, RRSounds.MURMUR.get(), SoundSource.AMBIENT, 0.3f, 1);
            remark();
        });
    }

    // ------------------------------------------------------------------ the player's word

    private void ask() {
        asked = level.getGameTime();
        for (ServerPlayer p : inside()) {
            var g = RomeDaysState.get(level).guest(p.getUUID());
            if (g.counsel == RomeDays.day(level) || !SenateService.heard(p)) continue;
            advice.put(p.getUUID(), -1);
            call(t("ask", p.getDisplayName()), 120);
            p.sendSystemMessage(Component.empty().append(Bets.button("rebuildrome.rome.senate.answer", "/rom rat")));
            page(p);
        }
        fathers.forEach(f -> f.actor.eyes = inside().stream().findFirst().map(ServerPlayer::position).orElse(at(C, 17)));
    }

    private boolean answered() { return advice.values().stream().noneMatch(v -> v < 0); }

    /** Shows him the question, if it is still open. */
    boolean page(ServerPlayer p) {
        if (advice.getOrDefault(p.getUUID(), 0) != -1 || asked < 0) return false;
        CompoundTag c = new CompoundTag();
        c.putString("topic", topic);
        c.putInt("ticks", (int) Math.max(0, ADVICE - (level.getGameTime() - asked)));
        return RomeNetwork.page(p, "counsel", c);
    }

    boolean advise(ServerPlayer p, int party) {
        if (party < 0 || party > 2 || advice.getOrDefault(p.getUUID(), 0) != -1) return false;
        advice.put(p.getUUID(), party);
        RomeDaysState st = RomeDaysState.get(level);
        st.guest(p.getUUID()).counsel = RomeDays.day(level);
        st.setDirty();
        hear(p.getDisplayName(), about(key(Party.values()[party])));
        for (int k = 0; k < 4; k++) remark();
        level.playSound(null, middle.x, middle.y + 2, middle.z, RRSounds.MURMUR.get(), SoundSource.AMBIENT, 0.5f, 1);
        return true;
    }

    private void decide() {
        for (var e : advice.entrySet()) if (e.getValue() < 0) e.setValue(-2);          // he has kept silent
        asked = -1;
        double[] w = new double[3];
        for (Party q : Party.values()) w[q.ordinal()] = q.seats / 100.0;
        for (var e : advice.entrySet()) {
            ServerPlayer p = RomeDays.player(level, e.getKey());
            if (p != null && e.getValue() >= 0) w[e.getValue()] += SenateService.weight(p);
        }
        double x = rnd.nextDouble() * (w[0] + w[1] + w[2]);
        carried = x < w[0] ? Party.values()[0] : x < w[0] + w[1] ? Party.values()[1] : Party.values()[2];
    }

    private double share() { return 0.54 + rnd.nextDouble() * 0.22; }

    /** What came of it for those who have spoken. */
    private void settle() {
        for (var e : advice.entrySet()) {
            ServerPlayer p = RomeDays.player(level, e.getKey());
            if (p != null && e.getValue() >= 0) SenateService.counsel(p, Party.values()[e.getValue()], e.getValue() == carried.ordinal());
        }
    }

    // ------------------------------------------------------------------ the division

    /** Who is for it goes to one side, who is against it to the other; then the herald counts. */
    private void division(double yes, Component what, java.util.function.IntConsumer done) {
        int votes = (int) Math.round(yes * SenateRules.SEATS);
        boolean[] over = {false};
        Runnable once = () -> { if (!over[0]) { over[0] = true; done.accept(votes); } };
        owed.add(once);
        beat(110, () -> { call(what, 100); fathers.forEach(f -> f.actor.eyes = herald.body.position()); });
        beat(260, () -> {
            call(t("divide"), 110);
            List<Father> l = new ArrayList<>(fathers.stream().filter(f -> f.actor.sits()).toList());
            Collections.shuffle(l, rnd);
            int pro = (int) Math.round(l.size() * yes);
            int[] n = {0, 0};
            for (int k = 0; k < l.size(); k++) {
                Father f = l.get(k);
                f.gone = k < pro ? 1 : -1;
                f.actor.eyes = at(C, 18);
                if (f.gone == f.bench.s) {                                 // he is on the right side already: gets up
                    f.actor.stay(rnd.nextInt(30), Pose.SIT).go(at0(f)).face(f.bench.yaw);
                    continue;
                }
                int i = n[f.gone > 0 ? 1 : 0]++;
                f.actor.stay(rnd.nextInt(50), Pose.SIT).go(back(up(f.bench))).go(at(C + f.gone * (1.6 + i % 3 * 1.05), 10.6 + (i / 3) * 1.35 + i % 3 * 0.4)).face(venue.yaw(f.gone > 0 ? 90 : -90));
            }
        }, () -> fathers.stream().noneMatch(f -> f.gone != 0 && f.actor.busy()));
        beat(130, () -> {
            boolean won = SenateRules.carried(votes);
            call(t(won ? "yes" : "no", votes, SenateRules.SEATS - votes), 120);
            level.playSound(null, middle.x, middle.y + 2, middle.z, won ? RRSounds.CHEER.get() : RRSounds.GASP.get(), SoundSource.AMBIENT, 0.35f, 0.9f);
            for (int k = 0; k < 3; k++) remark();
            once.run();
            owed.remove(once);
        });
        beat(170, () -> fathers.forEach(f -> {
            if (f.gone == 0) return;
            if (f.gone == f.bench.s) f.actor.stay(rnd.nextInt(30), Pose.STAND).sit(f.bench.at, f.bench.yaw);
            else f.actor.stay(rnd.nextInt(40), Pose.STAND).go(up(f.bench).toArray(Vec3[]::new)).sit(f.bench.at, f.bench.yaw);
            f.gone = 0;
        }));
    }

    /** Before his own bench. */
    private Vec3 at0(Father f) { double x = C + f.bench.s * (5 + 2 * f.bench.k); return venue.at(x, FLOOR + f.bench.k, f.bench.z); }

    /**
     * A vote on what this player has proposed, in front of his eyes.
     *
     * @param done told the number of votes
     * @return false if it cannot be shown now
     */
    boolean divide(ServerPlayer p, double yes, Component what, java.util.function.IntConsumer done) {
        if (!opened || closing || !hall.contains(p.position())) return false;
        if (movers.add(p.getUUID())) between(() -> division(yes, t("yours", p.getDisplayName(), what), n -> { movers.remove(p.getUUID()); done.accept(n); }));
        return true;
    }

    private void close(boolean met) {
        closing = true;
        if (met) {
            call(t("close"), 100);
            for (ServerPlayer p : inside()) RomeDays.attended(p, event, false);
        }
        fathers.forEach(this::leave);
    }

    @Override
    void end() {
        for (Runnable r : List.copyOf(owed)) r.run();
        owed.clear();
        troupe.clear();
        Curia.meeting = false;
        super.end();
    }
}
