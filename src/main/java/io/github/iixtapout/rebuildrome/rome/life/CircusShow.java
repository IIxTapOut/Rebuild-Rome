package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.arena.ArenaMatch;
import io.github.iixtapout.rebuildrome.arena.ArenaRules;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.race.Chariot;
import io.github.iixtapout.rebuildrome.rome.race.Race;
import io.github.iixtapout.rebuildrome.rome.race.Track;
import io.github.iixtapout.rebuildrome.rome.stage.Audience;
import io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** A day at the Circus Maximus: eight quadrigas come out of the gates, drive a lap to be seen, line up and race seven times round the spina. A player can take the reins of one. */
final class CircusShow extends Show {
    static final String[] DRIVERS = {"Scorpus", "Diocles", "Eutyches", "Fuscus", "Crescens", "Polynices", "Teres", "Epaphroditus"};
    private static final int[] COLOURS = {0xF2EEE2, 0xC23A2C, 0x3E6FB4, 0x4C9A48};
    private static final double SHOWN = 0.5, GATE = 7.5;
    /** Middle of the lanes behind the gates. */
    private static final double[] LANES = {31.5, 35.5, 39.5};

    private enum Phase { GATHER, PARADE, READY, RACE, AFTER, EMPTY }

    private Phase phase = Phase.GATHER;
    private int since, number;
    private Race race;
    private double[] form;
    private final Chariot[] cars = new Chariot[Race.CARS];
    /** Way of each on the lap before the race, and of those who leave. */
    private final double[] shown = new double[Race.CARS], leaving = new double[Race.CARS];
    private CompletableFuture<double[]> chances;
    private UUID driver;
    private int seat = -1;
    private ServerBossEvent bar;

    CircusShow(ServerLevel level, Venue v) {
        super(level, v, Event.RACES, v.at(Track.LINE, 1, Track.MID), 150);
        audience = Audience.of(level, v, middle, true);
    }

    @Override String report() { return phase + " " + since + " race " + number; }

    private void phase(Phase p) { phase = p; since = 0; }

    @Override
    boolean step() {
        if (audience == null) audience = Audience.of(level, venue, middle, true);
        if (audience == null) return false;
        since++;
        long t = Math.floorMod(level.getDayTime(), (long) Calendar.DAY);
        switch (phase) {
            case GATHER -> {
                if (age == 1) audience.fill(t >= event.from ? 0.75 : 0.62 * Math.clamp((t - (event.from - RomeDays.EARLY)) / (double) RomeDays.EARLY, 0, 1));
                if (age % 20 == 0) fill(0.7, 0.012);
                if (t < event.from) return t >= event.from - RomeDays.EARLY - 200;
                if (guests().isEmpty()) return true;
                RomeDaysState.get(level).hold(event, RomeDays.day(level));
                title(Component.translatable("rebuildrome.rome.races").withStyle(ChatFormatting.GOLD), Component.translatable("rebuildrome.rome.races.sub"), 70);
                tell(Component.translatable("rebuildrome.rome.races.program").withStyle(ChatFormatting.YELLOW).append(" ").append(RomeDays.seat("circus")));
                parade();
            }
            case PARADE -> parading();
            case READY -> {
                place();
                if (since == 50) { audience.mood(Mood.GASP, 40); title(Component.translatable("rebuildrome.rome.races.mappa").withStyle(ChatFormatting.GOLD), Component.empty(), 25); }
                if (since >= 80) {
                    sound(RRSounds.FANFARE.get(), 1.4f, 1.1f);
                    audience.mood(Mood.ROAR, 140);
                    level.sendParticles(ParticleTypes.CLOUD, middle.x, middle.y + 11, middle.z, 6, 0.3, 0.2, 0.3, 0.01);
                    phase(Phase.RACE);
                    bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
                }
            }
            case RACE -> racing();
            case AFTER -> {
                race.tick();
                race.news.clear();
                place();
                if (since % 40 == 5 && since < 400) level.sendParticles(ParticleTypes.CHERRY_LEAVES, middle.x, middle.y + 12, middle.z, 140, 18, 2, 7, 0.01);
                boolean gone = true;
                for (int i = 0; i < cars.length; i++) if (cars[i] != null) { gone = false; if (since > 900) remove(i); }
                if (gone && since > 160) {
                    if (number < 2 && t < 10400 && !guests().isEmpty()) parade();
                    else {
                        tell(Component.translatable("rebuildrome.rome.races.over").withStyle(ChatFormatting.YELLOW));
                        for (ServerPlayer p : guests()) RomeDays.attended(p, event, false);
                        gates(false);
                        phase(Phase.EMPTY);
                    }
                }
            }
            case EMPTY -> {
                if (age % 20 == 0) fill(0, 0.035);
                return audience.fill() > 0;
            }
        }
        if (phase != Phase.EMPTY && phase != Phase.GATHER && age % 20 == 0) fill(0.84, 0.01);
        return true;
    }

    // ------------------------------------------------------------------ before the start

    private void parade() {
        number++;
        long seed = RomeDays.day(level) * 97 + number;
        form = Race.form(seed);
        race = new Race(form, level.getGameTime());
        long luck = level.random.nextLong();
        double[] f = form;
        chances = CompletableFuture.supplyAsync(() -> Race.chances(f, luck, 60), net.minecraft.Util.backgroundExecutor());
        gates(true);
        clear(80);
        // who stands in front on the line comes out first
        List<Race.Car> order = race.cars.stream().sorted(java.util.Comparator.comparingDouble(c -> -c.share * 1000 + c.r)).toList();
        for (int k = 0; k < order.size(); k++) shown[order.get(k).number] = -8.5 * k;
        java.util.Arrays.fill(leaving, -1);
        driver = null;
        seat = -1;
        sound(RRSounds.FANFARE.get(), 1.4f, 1);
        audience.mood(Mood.CHEER, 160);
        phase(Phase.PARADE);
        long today = RomeDays.day(level);
        for (ServerPlayer p : guests()) {
            var g = RomeDaysState.get(level).guest(p.getUUID());
            if (g.raced != today) p.sendSystemMessage(Component.translatable("rebuildrome.rome.races.drive").withStyle(ChatFormatting.YELLOW).append(" ").append(Bets.button("rebuildrome.rome.races.drive.button", "/rom fahren")));
        }
    }

    /** Length of the way to a place on the line: out of the gate, a whole lap, up to the line. */
    private static double length(Race.Car c) { return Track.WEST - GATE + 2 * Track.STRAIGHT + 2 * Math.PI * c.r + c.share * Track.STRAIGHT; }

    private void parading() {
        if (chances != null && chances.isDone()) {
            double[] w = chances.join();
            chances = null;
            List<Bets.Runner> l = new ArrayList<>();
            for (int s = 0; s < Race.STABLES; s++) l.add(new Bets.Runner(Component.translatable("rebuildrome.rome.stable." + s), ArenaRules.odds(Math.max(0.09, w[s])), COLOURS[s]));
            Bets.open(this, Component.translatable("rebuildrome.rome.bet.races", number), l, 700);
        }
        boolean all = true;
        for (Race.Car c : race.cars) {
            int i = c.number;
            double end = length(c), left = end - shown[i];
            shown[i] = Math.min(end, shown[i] + Math.min(SHOWN, 0.06 + left * 0.06));
            if (end - shown[i] > 0.05) all = false; else shown[i] = end;
            if (shown[i] < 0) continue;
            double s = shown[i], enter = Track.WEST - GATE;
            double[] at;
            if (s < enter) {
                double k = s / enter, z0 = LANES[i % 3], z1 = Track.MID + c.r, u = Math.clamp((k - 0.25) / 0.75, 0, 1), e = u * u * (3 - 2 * u), slope = (z1 - z0) * 6 * u * (1 - u) / 0.75 / enter;
                at = new double[]{GATE + s, z0 + (z1 - z0) * e, -90 + Math.toDegrees(Math.atan(slope))};
            } else {
                s -= enter;
                int leg = 0;
                while (leg < 4 && s > Track.length(leg, c.r)) s -= Track.length(leg++, c.r);
                at = Track.at(leg % 4, s / Track.length(leg % 4, c.r), c.r);
            }
            car(c, at, 0);
        }
        // a player who wants to drive gets on when his chariot stands on the line
        if (all) {
            mount();
            phase(Phase.READY);
        }
    }

    /** The player takes the reins of a chariot of his stable (or of any, if he belongs to none). */
    boolean volunteer(ServerPlayer p) {
        var g = RomeDaysState.get(level).guest(p.getUUID());
        if (phase != Phase.PARADE || driver != null || g.raced == RomeDays.day(level) || !guests().contains(p)) {
            p.displayClientMessage(Component.translatable("rebuildrome.rome.races.drive.no").withStyle(ChatFormatting.RED), true);
            return false;
        }
        driver = p.getUUID();
        seat = (g.stable >= 0 ? g.stable : level.random.nextInt(4)) + (level.random.nextBoolean() ? 4 : 0);
        p.sendSystemMessage(Component.translatable("rebuildrome.rome.races.drive.yes", stable(seat % 4)).withStyle(ChatFormatting.GOLD));
        return true;
    }

    private void mount() {
        ServerPlayer p = driver == null ? null : RomeDays.player(level, driver);
        if (p == null || cars[seat] == null || p.level() != level) { driver = null; return; }
        p.stopRiding();
        Chariot c = cars[seat];
        p.connection.teleport(c.getX(), c.getY() + 0.8, c.getZ(), c.getYRot(), 8);
        if (!p.startRiding(c, true)) { driver = null; return; }
        race.cars.get(seat).reins = new Race.Reins();
        c.setCustomNameVisible(false);                                   // his own name would hang before his eyes
        var g = RomeDaysState.get(level).guest(driver);
        g.raced = RomeDays.day(level);
        g.races++;
        RomeDaysState.get(level).setDirty();
        ArenaMatch.show(p, Component.translatable("rebuildrome.rome.races.reins").withStyle(ChatFormatting.GOLD), Component.translatable("rebuildrome.rome.races.reins.sub"), 90);
    }

    // ------------------------------------------------------------------ the race

    private void racing() {
        ServerPlayer p = driver == null ? null : RomeDays.player(level, driver);
        Race.Car mine = driver == null ? null : race.cars.get(seat);
        if (mine != null) {
            if (p == null || cars[seat] == null || p.getVehicle() != cars[seat]) { mine.reins = null; driver = null; mine = null; }           // he has got off: somebody else drives on
            else { mine.reins.steer = p.xxa; mine.reins.whip = p.zza; }
        }
        race.tick();
        place();
        for (Race.News n : race.news) switch (n) {
            case CRASH -> {
                audience.mood(Mood.GASP, 46);
                for (Race.Car c : race.cars) if (c.down == 1 || c.down == 2) {
                    Chariot e = cars[c.number];
                    if (e == null) continue;
                    level.playSound(null, e, net.minecraft.sounds.SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.NEUTRAL, 2, 0.8f);
                    level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.6, e.getZ(), 26, 1.2, 0.4, 1.2, 0.05);
                    tell(Component.translatable("rebuildrome.rome.races.crash", name(c.number)).withStyle(ChatFormatting.GRAY));
                }
            }
            case LEAD -> audience.mood(Mood.CHEER, 90);
            case LAP -> {
                int lap = race.order().isEmpty() ? 0 : race.order().getFirst().lap;
                if (lap == Track.LAPS - 1) { sound(RRSounds.FANFARE.get(), 1.2f, 1.15f); audience.mood(Mood.ROAR, 160); title(Component.empty(), Component.translatable("rebuildrome.rome.races.last").withStyle(ChatFormatting.GOLD), 40); }
                else audience.mood(Mood.WAVE, 130);
            }
            case HOME -> { if (race.home.size() == 1) won(race.home.getFirst()); }
        }
        race.news.clear();
        bar(mine, p);
        if (mine != null && mine.down == 1) p.displayClientMessage(Component.translatable("rebuildrome.rome.races.out").withStyle(ChatFormatting.RED), false);
        if (mine != null && (mine.down > 60 || mine.place >= 0 && race.age - mine.time > 80)) { finish(p, mine); driver = null; }
        if (race.over() || race.age > 6000) {
            if (race.home.isEmpty()) Bets.cancel(this);
            result();
            phase(Phase.AFTER);
        }
    }

    private void won(Race.Car c) {
        int s = c.stable;
        boolean human = c.reins != null;
        audience.mood(Mood.ROAR, 200);
        sound(RRSounds.FANFARE.get(), 1.5f, 1);
        title(Component.translatable("rebuildrome.rome.races.wins", human ? Component.literal(player()) : stable(s)).withStyle(ChatFormatting.GOLD), Component.translatable("rebuildrome.rome.races.wins.sub", name(c.number)), 80);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, middle.x, middle.y + 12, middle.z, 320, 22, 2, 8, 0.01);
        Bets.settle(this, s);
        for (ServerPlayer p : guests()) {
            var g = RomeDaysState.get(level).guest(p.getUUID());
            if (g.stable != s) continue;
            g.wins++;
            int gift = Pace.reward(4);
            Bets.give(p, gift);
            SenateService.seen(p, SenateRules.Party.POPULARES, 2);
            p.sendSystemMessage(Component.translatable("rebuildrome.rome.races.fan", stable(s), gift).withStyle(ChatFormatting.GOLD));
        }
        RomeDaysState.get(level).setDirty();
    }

    private String player() { ServerPlayer p = driver == null ? null : RomeDays.player(level, driver); return p == null ? "?" : p.getGameProfile().getName(); }

    /** What a player gets who has driven himself. */
    private void finish(ServerPlayer p, Race.Car c) {
        c.reins = null;
        p.stopRiding();
        Vec3 out = venue.at(Track.LINE, 9, 47.5);
        p.connection.teleport(out.x, out.y, out.z, venue.yaw(180), 10);
        p.resetFallDistance();
        int place = c.place + 1;
        if (c.down > 0) { p.setHealth(Math.max(1, p.getHealth() - 6)); return; }
        var g = RomeDaysState.get(level).guest(p.getUUID());
        int purse = Pace.reward(place == 1 ? 90 : place == 2 ? 40 : place == 3 ? 20 : 8);
        Bets.give(p, purse);
        SkillService.gain(p, place == 1 ? 30 : place <= 3 ? 12 : 5);
        SenateService.seen(p, SenateRules.Party.POPULARES, place == 1 ? 10 : place <= 3 ? 4 : 1);
        if (place == 1) {
            if (g.victories++ == 0) DiplomacyState.get(level).addChronicle(RomeDays.day(level), "rebuildrome.chronicle.circus", p.getGameProfile().getName());
            p.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE));
        }
        RomeDaysState.get(level).setDirty();
        p.sendSystemMessage(Component.translatable("rebuildrome.rome.races.purse", place, purse).withStyle(ChatFormatting.GOLD));
    }

    private void result() {
        MutableComponent c = Component.translatable("rebuildrome.rome.races.result");
        for (int k = 0; k < Math.min(3, race.home.size()); k++) c.append(k == 0 ? " " : ", ").append((k + 1) + ". ").append(name(race.home.get(k).number));
        tell(c.withStyle(ChatFormatting.YELLOW));
        if (bar != null) bar.removeAllPlayers();
        bar = null;
    }

    private void bar(Race.Car mine, ServerPlayer driving) {
        if (bar == null) return;
        List<Race.Car> order = race.order();
        Race.Car first = race.home.isEmpty() ? order.isEmpty() ? null : order.getFirst() : race.home.getFirst();
        if (first != null && age % 5 == 0) {
            bar.setProgress((float) Math.clamp(first.way() / (Track.LAPS * Track.LAP + Track.way(0, Track.LINE_SHARE)), 0, 1));
            bar.setName(Component.translatable("rebuildrome.rome.races.bar", Math.min(Track.LAPS, first.lap + 1), Track.LAPS, name(first.number)));
            bar.setColor(switch (first.stable) { case 0 -> BossEvent.BossBarColor.WHITE; case 1 -> BossEvent.BossBarColor.RED; case 2 -> BossEvent.BossBarColor.BLUE; default -> BossEvent.BossBarColor.GREEN; });
            for (ServerPlayer p : RomeDays.players(level)) if (guests().contains(p)) bar.addPlayer(p); else bar.removePlayer(p);
        }
        if (mine != null && driving != null && age % 4 == 0 && mine.down == 0) {
            int place = race.home.size() + 1 + order.indexOf(mine), breath = (int) Math.round(mine.breath * 10);
            boolean fast = mine.leg % 2 == 1 && mine.drift > 0.3;
            driving.displayClientMessage(Component.translatable("rebuildrome.rome.races.hud", place, Math.min(Track.LAPS, mine.lap + 1), Track.LAPS, "▮".repeat(breath) + "▯".repeat(10 - breath)).withStyle(fast ? ChatFormatting.RED : ChatFormatting.GOLD), true);
        }
    }

    // ------------------------------------------------------------------ chariots

    /** Moves all to where the race has them. */
    private void place() {
        for (Race.Car c : race.cars) {
            int i = c.number;
            if (cars[i] == null && phase == Phase.AFTER) continue;
            if (c.down > 170) { if (cars[i] != null) { level.sendParticles(ParticleTypes.POOF, cars[i].getX(), cars[i].getY() + 0.6, cars[i].getZ(), 40, 1.5, 0.5, 1.5, 0.03); remove(i); } continue; }
            if (leaving[i] >= 0 || c.place >= 0 && c.leg == 2 && c.share > 0.985 && race.age - c.time > 60) { leave(c); continue; }
            car(c, Track.at(c.leg, c.share, c.r), (float) c.drift);
        }
    }

    /** Home, slowly: straight on into the boxes. */
    private void leave(Race.Car c) {
        int i = c.number;
        if (cars[i] == null) return;
        leaving[i] = Math.max(0, leaving[i]) + 0.42;
        double far = Track.WEST - GATE, k = leaving[i] / far, z0 = Track.MID - c.r, z1 = i % 2 == 0 ? 19.5 : 23.5;
        if (k >= 1) { remove(i); return; }
        double e = k * k * (3 - 2 * k);
        car(c, new double[]{Track.WEST - leaving[i], z0 + (z1 - z0) * e, 90 - Math.toDegrees(Math.atan((z1 - z0) * 6 * k * (1 - k) / far))}, 0);
    }

    private void car(Race.Car c, double[] at, float drift) {
        int i = c.number;
        Vec3 w = venue.at(at[0], 1, at[1]);
        if (cars[i] == null || cars[i].isRemoved()) {
            Chariot e = RRRegistries.CHARIOT.get().create(level);
            if (e == null) return;
            e.look(c.stable, i, true);
            e.setCustomName(name(i));
            e.setCustomNameVisible(true);
            e.moveTo(w.x, w.y, w.z, venue.yaw((float) at[2]), 0);
            level.addFreshEntity(e);
            cars[i] = e;
        }
        cars[i].drive(w, venue.yaw((float) at[2]), drift);
        if (cars[i].wreck() != c.down > 0) cars[i].wreck(c.down > 0);
        double v = phase == Phase.PARADE ? 0.45 : c.v;
        if (v > 0.15 && (age + i * 7) % 50 == 0 && c.down == 0) level.playSound(null, cars[i], RRSounds.CHARIOT.get(), SoundSource.NEUTRAL, (float) (0.25 + v * 0.75), (float) (0.75 + v * 0.35));
    }

    private void remove(int i) {
        if (cars[i] == null) return;
        cars[i].ejectPassengers();
        cars[i].discard();
        cars[i] = null;
    }

    static MutableComponent stable(int s) { return Component.translatable("rebuildrome.rome.stable." + s).withStyle(st -> st.withColor(COLOURS[s])); }

    private Component name(int i) { return Component.literal(driver != null && i == seat && phase != Phase.PARADE ? player() : DRIVERS[i]).withStyle(st -> st.withColor(COLOURS[i % 4])); }

    /** The twelve gates, tools/roma/aeterna_ludi.py. */
    private void gates(boolean open) {
        for (int z = 16; z <= 42; z++) {
            BlockPos at = venue.block(12, 1, z);
            var s = level.getBlockState(at);
            if (s.getBlock() instanceof FenceGateBlock && s.getValue(FenceGateBlock.OPEN) != open) level.setBlock(at, s.setValue(FenceGateBlock.OPEN, open), 2 | 16);
        }
    }

    @Override
    void end() {
        for (int i = 0; i < cars.length; i++) remove(i);
        if (bar != null) bar.removeAllPlayers();
        Bets.cancel(this);
        gates(false);
        super.end();
    }
}
