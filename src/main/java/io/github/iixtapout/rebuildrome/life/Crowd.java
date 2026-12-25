package io.github.iixtapout.rebuildrome.life;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.api.Leisure;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.life.LifeRules.Role;
import io.github.iixtapout.rebuildrome.life.Townsman.Pose;
import io.github.iixtapout.rebuildrome.life.Townsman.Step;
import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The people in the streets of one town, there only while a player is. They come out of the doors and through the gates,
 * each with an errand, and go home again; the number follows the hour, the weather and the size of the town.
 */
public final class Crowd implements Leisure, Director {
    /** Players nearer to the town than this wake it up. */
    private static final int NEAR = 40;
    /** Ways longer than some 250 blocks nobody goes. */
    private static final int FARTHEST = 1700;
    /** People are about within this distance of a player, and gone when they are left farther behind. */
    private static final int REACH = 104, LEFT = 150;
    private static final int COLUMNS_PER_TICK = 1500, DOORS_PER_TICK = 2, FIELDS = 96;

    final ServerLevel level;
    final Place place;
    WalkMap map;
    private final List<Townsman> people = new ArrayList<>();
    private final List<Door> doors = new ArrayList<>();
    private final Map<Spot.Kind, List<Spot>> spots = new HashMap<>();
    private final Map<Integer, byte[]> fields = new java.util.LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, byte[]> e) { return size() > FIELDS; }
    };
    private final Random rnd = new Random();
    private int version = Integer.MIN_VALUE, scan, door, asleep;
    private List<Place.Building> buildings = List.of();
    private WalkMap next;
    private boolean ready;
    boolean broken;
    private long fear;
    /** Nanoseconds spent since the start and ticks, for the measurement. */
    long spent, spentTicks;

    public Crowd(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    /** Stands in for a player in GameTests. */
    public static ServerPlayer observer;

    public List<ServerPlayer> players() { return observer != null && observer.level() == level ? List.of(observer) : level.players(); }

    @Override public boolean has(Townsman t) { return people.contains(t); }
    public List<Townsman> people() { return Collections.unmodifiableList(people); }
    public boolean ready() { return ready; }
    public ServerLevel level() { return level; }
    public Place place() { return place; }
    /** Those one knows by name. */
    private final Regulars regulars = new Regulars(this);
    /** Where one of them is now, null if he is not about. */
    public Townsman regular(String id) { return regulars.of(id); }

    /** Soldiers on their rounds. */
    public final io.github.iixtapout.rebuildrome.military.patrol.Patrols patrols = new io.github.iixtapout.rebuildrome.military.patrol.Patrols(this);
    public List<Door> doors() { return doors; }
    public List<Spot> spots(Spot.Kind k) { return spots.getOrDefault(k, List.of()); }
    public WalkMap map() { return map; }
    /** Mean cost per tick in microseconds, for tests and the console. */
    public double cost() { return spentTicks == 0 ? 0 : spent / 1000.0 / spentTicks; }
    public void resetCost() { spent = spentTicks = 0; paths = 0; }

    // ------------------------------------------------------------------ town

    /** Once per tick. Returns false when nobody has been here for a while. */
    public boolean tick() {
        long t0 = System.nanoTime();
        try {
            boolean watched = players().stream().anyMatch(this::near);
            if (!watched) {
                if (asleep++ > 60) { people.forEach(net.minecraft.world.entity.Entity::discard); people.clear(); patrols.sleep(); }
                return asleep < 600;
            }
            if (asleep > 60) version = Integer.MIN_VALUE;                 // looked at anew after a while
            asleep = 0;
            if (!level.tickRateManager().runsNormally()) return true;     // /tick freeze
            survey();
            if (!ready) return true;
            long now = level.getGameTime();
            people.removeIf(net.minecraft.world.entity.Entity::isRemoved);
            if (now % 10 == 0) populate(now);
            if (now % 20 == 7 && !place.alarm(level) && now >= fear) regulars.tick();
            if (RRConfig.LIFE_PATROLS.get()) patrols.tick();
            if (now % 40 == 5 && place.colony() >= 0 && RRConfig.LIFE_CITIZENS.get()) Integrations.colonies().leisure(level, place.colony(), this);
            return true;
        } finally {
            spent += System.nanoTime() - t0;
            spentTicks++;
        }
    }

    private boolean near(ServerPlayer p) {
        return p.getX() > place.x0() - NEAR && p.getZ() > place.z0() - NEAR && p.getX() < place.x0() + place.w() + NEAR && p.getZ() < place.z0() + place.d() + NEAR;
    }

    /** Reads streets, squares and doors when something has changed, a little every tick. */
    private void survey() {
        if (next == null && missed && level.getGameTime() % 100 == 0 && players().stream().anyMatch(p -> near(p) && p.position().distanceToSqr(surveyed) > 40 * 40)) version = Integer.MIN_VALUE;    // there was land nobody had loaded
        if (next == null && !place.busy() && version != place.version()) {
            version = place.version();
            missed = false;
            surveyed = players().stream().filter(this::near).findFirst().map(ServerPlayer::position).orElse(Vec3.ZERO);
            next = new WalkMap(place.w(), place.d());
            scan = door = 0;
            buildings = place.buildings();
            fresh.clear();
        }
        if (next == null) return;
        int n = next.w * next.d;
        for (int left = COLUMNS_PER_TICK; scan < n && left > 0; scan++) {
            int g = place.walk(scan);
            if (g == Place.NO) continue;
            left--;
            if (!Chunks.readyAt(level, place.x0() + scan % next.w, place.z0() + scan / next.w)) { missed = true; continue; }
            next.feet[scan] = foot(scan % next.w, scan / next.w, g);
        }
        if (scan < n) return;
        for (int k = 0; k < DOORS_PER_TICK && door < buildings.size(); k++, door++) {
            Place.Building b = buildings.get(door);
            if (!Chunks.readyAt(level, b.minX() - 2, b.minZ() - 2) || !Chunks.readyAt(level, b.maxX() + 2, b.maxZ() + 2)) { missed = true; continue; }
            Door d = Door.find(level, place, next, b);
            if (d != null) fresh.add(d);
        }
        if (door < buildings.size()) return;
        for (int[] g : place.gates()) if (next.open(g[0], g[1])) fresh.add(Door.gate(next, g[1] * next.w + g[0]));
        map = next;
        next = null;
        fields.clear();
        doors.clear();
        doors.addAll(fresh);
        Map<Spot.Kind, List<Spot>> old = new HashMap<>(spots);
        spots.clear();
        for (int[] s : place.spots()) {
            Spot.Kind kind = Spot.Kind.values()[s[0]];
            int x = s[1] - place.x0(), z = s[3] - place.z0(), ax = x, az = z;
            double y = s[2];
            if (kind == Spot.Kind.SIT) {                                 // from the column in front of the bench
                ax += (int) Math.round(-Math.sin(Math.toRadians(s[4])));
                az += (int) Math.round(Math.cos(Math.toRadians(s[4])));
            } else if (map.open(x, z)) y = map.feet[z * map.w + x];
            if (!map.open(ax, az)) continue;
            Spot spot = old.getOrDefault(kind, List.of()).stream().filter(o -> Math.abs(o.x - s[1] - 0.5) < 0.1 && Math.abs(o.z - s[3] - 0.5) < 0.1).findFirst().orElse(null);
            if (spot == null || spot.access != az * map.w + ax) spot = new Spot(kind, s[1] + 0.5, y, s[3] + 0.5, s[4], az * map.w + ax);
            spots.computeIfAbsent(kind, k -> new ArrayList<>()).add(spot);
        }
        for (Townsman t : people) { t.ground = -1; if (!t.plan.isEmpty()) t.route = -1; }
        ready = !doors.isEmpty();
        corners.clear();
        for (int k = 0; place.passing() > 0 && k < 4000 && corners.size() < 70; k++) {
            int c = rnd.nextInt(map.feet.length);
            if (Float.isNaN(map.feet[c]) || corners.stream().anyMatch(d -> Math.hypot(d.access() % map.w - c % map.w, d.access() / map.w - c / map.w) < 26)) continue;
            corners.add(Door.gate(map, c));
        }
    }

    /** Places in the streets where people come into sight or go out of it: a great city is larger than what one sees of it. */
    private final List<Door> corners = new ArrayList<>();

    /** Somewhere in the streets where the player does not look; {@code or} if there is nothing of the kind. */
    private Door corner(Door or) {
        List<Door> l = new ArrayList<>(corners.stream().filter(d -> within(d.access())).toList());
        Collections.shuffle(l, rnd);
        for (Door d : l) if (!seen(place.x0() + d.access() % map.w + 0.5, map.feet[d.access()], place.z0() + d.access() / map.w + 0.5, 26)) return d;
        return or;
    }

    /** Where somebody goes who has nothing left to do here. */
    Door goal() {
        Door home = hidden(d -> d.use() == Place.Use.HOME || d.gate());
        return home == null || rnd.nextDouble() < place.passing() ? corner(home) : home;
    }

    private final List<Door> fresh = new ArrayList<>();
    /** Part of the town was not loaded when it was looked at from here. */
    private boolean missed;
    private Vec3 surveyed = Vec3.ZERO;

    /** Near enough to a player for somebody to be about there. */
    private boolean within(double x, double z, double reach) {
        for (ServerPlayer p : players()) if (Math.hypot(p.getX() - x, p.getZ() - z) < reach) return level.isPositionEntityTicking(BlockPos.containing(x, p.getY(), z));
        return false;
    }

    boolean within(int column) { return within(place.x0() + column % map.w + 0.5, place.z0() + column / map.w + 0.5, REACH); }

    private float foot(int x, int z, int ground) {
        double g = FormationService.ground(level, place.x0() + x + 0.5, place.z0() + z + 0.5, ground + 1);
        if (Double.isNaN(g) || g > ground + 2.2) return Float.NaN;            // a lantern post, a basin: nothing one steps onto
        BlockPos at = BlockPos.containing(place.x0() + x, g + 0.05, place.z0() + z);
        var s = level.getBlockState(at);
        if (!s.getFluidState().isEmpty() || s.is(net.minecraft.tags.BlockTags.CAMPFIRES) || s.is(net.minecraft.tags.BlockTags.FLOWERS) || s.is(net.minecraft.tags.BlockTags.FIRE)) return Float.NaN;
        return (float) g;
    }

    public byte[] way(int goal) {
        byte[] f = fields.get(goal);
        if (f != null) return f;
        long t0 = System.nanoTime();
        fields.put(goal, f = map.field(goal, FARTHEST));
        paths += System.nanoTime() - t0;
        return f;
    }

    /** Time spent on ways so far, and how many are known. */
    private long paths;
    public String ways() { return fields.size() + " ways in " + paths / 1000000 + " ms"; }

    public int column(double x, double z) {
        int cx = Mth.floor(x) - place.x0(), cz = Mth.floor(z) - place.z0();
        return map.in(cx, cz) ? cz * map.w + cx : -1;
    }

    // ------------------------------------------------------------------ who is out

    private void populate(long now) {
        for (Townsman t : people) if (!within(t.getX(), t.getZ(), LEFT)) { release(t); t.discard(); }
        people.removeIf(net.minecraft.world.entity.Entity::isRemoved);
        boolean alarm = place.alarm(level) || now < fear;
        if (alarm) { for (Townsman t : people) if (!t.hurry) home(t, true); return; }
        long time = level.getDayTime();
        boolean rain = level.isRaining();
        int homes = (int) doors.stream().filter(d -> d.use() == Place.Use.HOME && within(d.access())).count();
        int most = LifeRules.crowd(homes, place.tier(), place.citizens(), RRConfig.LIFE_FACTOR.get() * place.bustle(), (int) (RRConfig.LIFE_MOST.get() * Math.max(1, place.bustle())));
        int want = (int) Math.round(most * LifeRules.out(time, rain));
        boolean first = people.size() <= regulars.count() && want > 3;
        // too many at nightfall: whoever has nothing to do goes home
        int about = people.size() - regulars.count();
        if (about > want + 2 && now % 40 == 0) {
            Townsman t = people.get(rnd.nextInt(people.size()));
            if (t.role != Role.WATCH && t.leader == null && !t.hurry && t.regular == null) home(t, false);
        }
        for (int n = first ? want : 1; n > 0 && people.size() - regulars.count() < want; n--) send(now, time, rain, first);
    }

    /** One more goes out, alone or in company. {@code spread}: the town is already awake, he is somewhere on his way. */
    private void send(long now, long time, boolean rain, boolean spread) {
        double[] w = LifeRules.weights(time, rain);
        if (none(Spot.Kind.WATER)) w[Role.WATER.ordinal()] = 0;
        if (none(Spot.Kind.BUY)) w[Role.SHOPPER.ordinal()] = 0;
        if (some(Spot.Kind.SELL, now) == null) w[Role.SELLER.ordinal()] = 0;
        if (none(Spot.Kind.PLAY)) w[Role.CHILDREN.ordinal()] = 0;
        if (none(Spot.Kind.PRAY) && !any(Place.Use.SIGHT)) w[Role.WORSHIPPER.ordinal()] = 0;
        if (doors.stream().noneMatch(Door::gate)) w[Role.TRAVELLER.ordinal()] = 0;
        if (place.works().isEmpty()) w[Role.PORTER.ordinal()] = 0;
        long watch = people.stream().filter(t -> t.role == Role.WATCH).count(), kids = people.stream().filter(t -> t.role == Role.CHILDREN).count();
        if (watch >= 4) w[Role.WATCH.ordinal()] = 0;
        if (kids >= 5) w[Role.CHILDREN.ordinal()] = 0;
        Place.Rush rush = place.rush(level);
        if (rush != null && rnd.nextInt(5) < 3 && rushing(rush, now, spread)) return;
        Role role = LifeRules.choose(w, rnd);
        if (role == null) return;
        Door from = role == Role.TRAVELLER ? hidden(Door::gate) : hidden(d -> d.use() == Place.Use.HOME);
        if (from == null || role != Role.TRAVELLER && rnd.nextDouble() < place.passing()) from = corner(from);
        if (from == null) from = hidden(d -> d.use() != Place.Use.HALL);
        if (from == null) return;
        int heads = switch (role) {
            case COMPANY -> 2 + rnd.nextInt(2);
            case FAMILY -> 2 + (rnd.nextInt(3) == 0 ? 1 : 0);
            case CHILDREN -> 3 + rnd.nextInt(2);
            case WATCH -> 2;
            default -> 1;
        };
        Townsman leader = null;
        for (int k = 0; k < heads; k++) {
            Townsman t = RRRegistries.TOWNSMAN.get().create(level);
            if (t == null) return;
            t.crowd = this;
            t.role = role;
            dress(t, role, k, rain);
            t.pace = LifeRules.pace(role, t.wardrobe().child(), rnd.nextDouble());
            t.lane = 0.35 + rnd.nextDouble() * 0.4;
            if (leader != null && role != Role.CHILDREN) { t.leader = leader; t.file = k; t.pace = leader.pace; }
            if (t.leader == null) plan(t, role, from, now, time);
            if (leader == null) leader = t;
            start(t, from, spread && role != Role.CHILDREN, leader);
            people.add(t);
            level.addFreshEntity(t);
        }
    }

    /** Takes in somebody who already walks about; he goes home. */
    boolean adopt(Townsman t) {
        Door home = ready && !broken && map != null ? goal() : null;
        if (home == null) return false;
        t.crowd = this;
        t.role = Role.STROLLER;
        t.pace = LifeRules.pace(Role.STROLLER, false, rnd.nextDouble());
        t.lane = 0.35 + rnd.nextDouble() * 0.6;
        t.plan.add(Step.go(home));
        t.plan.add(Step.in(home, -1));
        people.add(t);
        return true;
    }

    /** One of those who go to the games, to the senate, or home from there. */
    private boolean rushing(Place.Rush r, long now, boolean spread) {
        Door there = doors.stream().filter(d -> d.id().equals(r.building())).findFirst().orElse(null);
        if (there == null || !within(there.access())) return false;
        Door home = goal();
        if (home == null || r.in() && map.length(way(there.access()), home.access()) < 0) return false;
        Townsman t = RRRegistries.TOWNSMAN.get().create(level);
        if (t == null) return false;
        Door from = r.in() ? home : there, to = r.in() ? there : home;
        t.crowd = this;
        t.role = Role.STROLLER;
        if (r.togas()) t.look(rnd.nextInt(4) == 0 ? Wardrobe.ELDER : Wardrobe.TOGA, rnd.nextInt(16), 0); else dress(t, rnd.nextInt(3) == 0 ? Role.STROLLER : Role.COMPANY, 0, false);
        t.pace = LifeRules.pace(Role.TRAVELLER, false, rnd.nextDouble());
        t.lane = 0.35 + rnd.nextDouble() * 0.6;
        if (!from.gate()) t.plan.add(Step.out(from));
        t.plan.add(Step.go(to));
        t.plan.add(Step.in(to, -1));
        start(t, from, spread, t);
        people.add(t);
        level.addFreshEntity(t);
        return true;
    }

    /** Puts him behind his door, or (when the player has only just come) somewhere along his way. */
    private void start(Townsman t, Door from, boolean spread, Townsman leader) {
        if (t != leader && t.leader == leader) { t.moveTo(leader.getX(), leader.getY(), leader.getZ(), leader.getYRot(), 0); t.inside = leader.inside; return; }
        Step to = t.plan.stream().filter(s -> s.what() == Step.What.GO).findFirst().orElse(null);
        if (spread && to != null) {
            byte[] f = way(to.spot() != null ? to.spot().access : to.door().access());
            int at = from.access(), n = map.length(f, at);
            if (n > 0) {
                for (int k = rnd.nextInt(n + 1); k > 0 && f[at] != WalkMap.GOAL; k--) at += WalkMap.DZ[f[at]] * map.w + WalkMap.DX[f[at]];
                double x = place.x0() + at % map.w + 0.5, z = place.z0() + at / map.w + 0.5;
                if (!seen(x, map.feet[at], z, 14)) {
                    while (!t.plan.isEmpty() && t.plan.peekFirst() != to) take(t, t.plan.pollFirst());
                    t.moveTo(x, map.feet[at], z, rnd.nextFloat() * 360, 0);
                    return;
                }
            }
        }
        double[] at = from.gate() ? new double[]{place.x0() + from.access() % map.w + 0.5, map.feet[from.access()], place.z0() + from.access() / map.w + 0.5} : from.way().getLast();
        t.moveTo(at[0], at[1], at[2], 0, 0);
        t.route = from.way().size() - 1;
        t.inside = !from.gate();
    }

    private void take(Townsman t, Step s) { t.carry(s.hand(), s.load()); }

    /** A door nobody watches at close range. */
    private Door hidden(java.util.function.Predicate<Door> which) {
        List<Door> l = new ArrayList<>(doors.stream().filter(which).filter(d -> within(d.access())).toList());
        Collections.shuffle(l, rnd);
        for (Door d : l) {
            if (d.door() != null) return d;                              // he comes out through a door, that may be seen
            double x = place.x0() + d.access() % map.w + 0.5, z = place.z0() + d.access() / map.w + 0.5;
            if (!seen(x, map.feet[d.access()], z, 20)) return d;
        }
        return null;
    }

    /** Would a player notice somebody appearing here? */
    boolean seen(double x, double y, double z, double close) {
        for (ServerPlayer p : players()) {
            Vec3 to = new Vec3(x, y + 1.2, z).subtract(p.getEyePosition());
            double far = to.length();
            if (far < close) return true;
            if (far < 90 && p.getLookAngle().dot(to.scale(1 / far)) > 0.45
                    && level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), new Vec3(x, y + 1.2, z), net.minecraft.world.level.ClipContext.Block.VISUAL,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) return true;
        }
        return false;
    }

    private void dress(Townsman t, Role role, int k, boolean rain) {
        Wardrobe w = switch (role) {
            case WATER -> rnd.nextInt(4) == 0 ? Wardrobe.MAN : rnd.nextInt(4) == 0 ? Wardrobe.GIRL : Wardrobe.WOMAN;
            case SELLER, PORTER, TRAVELLER -> rnd.nextInt(5) == 0 && role != Role.PORTER ? Wardrobe.WOMAN : Wardrobe.MAN;
            case SHOPPER -> rnd.nextInt(5) < 3 ? Wardrobe.WOMAN : Wardrobe.MAN;
            case STROLLER, WORSHIPPER -> new Wardrobe[]{Wardrobe.TOGA, Wardrobe.WOMAN, Wardrobe.MAN, Wardrobe.ELDER, Wardrobe.WOMAN}[rnd.nextInt(5)];
            case COMPANY -> rnd.nextInt(3) == 0 ? Wardrobe.TOGA : rnd.nextBoolean() ? Wardrobe.WOMAN : Wardrobe.MAN;
            case FAMILY -> k == 0 ? rnd.nextBoolean() ? Wardrobe.WOMAN : Wardrobe.MAN : rnd.nextBoolean() ? Wardrobe.BOY : Wardrobe.GIRL;
            case CHILDREN -> rnd.nextBoolean() ? Wardrobe.BOY : Wardrobe.GIRL;
            case WATCH -> Wardrobe.WATCHMAN;
        };
        t.look(w, rnd.nextInt(16), 0);
    }

    // ------------------------------------------------------------------ errands

    private boolean none(Spot.Kind k) { return spots.getOrDefault(k, List.of()).isEmpty(); }
    private boolean any(Place.Use u) { return doors.stream().anyMatch(d -> d.use() == u); }

    /** A free place of this kind, rather one of the nearer ones. */
    private Spot some(Spot.Kind k, long now) {
        List<Spot> l = spots.getOrDefault(k, List.of()).stream().filter(s -> s.free(now) && s.people.isEmpty() && within(s.access)).toList();
        return l.isEmpty() ? null : l.get(rnd.nextInt(l.size()));
    }

    private Spot some(Spot.Kind k, long now, int near) {
        Spot best = null;
        double least = Double.MAX_VALUE;
        for (int n = 0; n < 3; n++) {
            Spot s = some(k, now);
            if (s == null) return null;
            double far = Math.hypot(s.access % map.w - near % map.w, s.access / map.w - near / map.w);
            if (far < least) { least = far; best = s; }
        }
        return best;
    }

    private Door pick(Place.Use u) {
        List<Door> l = doors.stream().filter(d -> d.use() == u && within(d.access())).toList();
        return l.isEmpty() ? null : l.get(rnd.nextInt(l.size()));
    }

    private void visit(Townsman t, Spot s, int ticks, Pose pose) {
        if (s == null) return;
        s.people.add(t);                                                  // reserved until he has been there
        t.plan.add(Step.go(s));
        t.plan.add(Step.stay(s, ticks, pose));
    }

    private int some(int least, int most) { return least + rnd.nextInt(most - least + 1); }

    private void plan(Townsman t, Role role, Door from, long now, long time) {
        ItemStack none = ItemStack.EMPTY, amphora = new ItemStack(RRRegistries.AMPHORA.get());
        if (!from.gate()) t.plan.add(Step.out(from));
        int at = from.access();
        switch (role) {
            case WATER -> {
                t.carry(none, amphora);
                Spot s = some(Spot.Kind.WATER, now, at);
                visit(t, s, some(110, 180), Pose.DRAW);
                if (rnd.nextInt(3) == 0) visit(t, some(Spot.Kind.TALK, now, at), some(200, 500), Pose.TALK);
            }
            case SHOPPER -> {
                t.carry(new ItemStack(RRRegistries.BASKET.get()), null);
                for (int n = some(1, 3); n > 0; n--) visit(t, some(Spot.Kind.BUY, now), some(140, 320), Pose.TRADE);
                if (rnd.nextBoolean()) visit(t, some(Spot.Kind.VIEW, now), some(80, 200), Pose.STAND);
            }
            case SELLER -> {
                Spot s = some(Spot.Kind.SELL, now);
                int left = (int) (11800 - Math.floorMod(time, 24000L));
                visit(t, s, Math.max(400, left > 0 ? Math.min(left, some(3000, 7000)) : 400), Pose.CALL);
            }
            case STROLLER, COMPANY, FAMILY -> {
                if (rnd.nextInt(4) == 0) t.carry(new ItemStack(role == Role.FAMILY ? Items.BREAD : Items.PAPER), null);
                for (int n = some(2, 4); n > 0; n--)
                    switch (rnd.nextInt(5)) {
                        case 0, 1 -> visit(t, some(Spot.Kind.SIT, now), some(500, 1400), Pose.SIT);
                        case 2 -> visit(t, some(Spot.Kind.VIEW, now), some(120, 300), Pose.STAND);
                        case 3 -> visit(t, some(Spot.Kind.TALK, now), some(300, 900), Pose.TALK);
                        default -> {
                            Door d = pick(rnd.nextBoolean() ? Place.Use.INN : Place.Use.BATHS);
                            if (d != null) { t.plan.add(Step.go(d)); t.plan.add(Step.in(d, some(700, 2000))); t.plan.add(Step.out(d)); }
                        }
                    }
            }
            case CHILDREN -> {
                Spot s = people.stream().filter(o -> o.role == Role.CHILDREN && o.spot != null || o.role == Role.CHILDREN && !o.plan.isEmpty()).flatMap(o -> o.plan.stream()).filter(p -> p.spot() != null)
                        .map(Step::spot).filter(o -> o.free(now)).findFirst().orElseGet(() -> some(Spot.Kind.PLAY, now));
                if (s != null) {
                    s.people.add(t);
                    t.plan.add(Step.go(s));
                    t.plan.add(new Step(Step.What.PLAY, s, null, some(1200, 3000), Pose.STAND, null, null));
                }
            }
            case WORSHIPPER -> {
                Door temple = pick(Place.Use.SIGHT);
                Spot s = some(Spot.Kind.PRAY, now);
                if (s != null && (temple == null || rnd.nextBoolean())) visit(t, s, some(200, 420), Pose.PRAY);
                else if (temple != null) { t.plan.add(Step.go(temple)); t.plan.add(Step.in(temple, some(500, 1200))); t.plan.add(Step.out(temple)); }
                if (rnd.nextInt(3) == 0) visit(t, some(Spot.Kind.SIT, now), some(400, 900), Pose.SIT);
            }
            case TRAVELLER -> {
                t.carry(null, rnd.nextInt(3) > 0 ? new ItemStack(RRRegistries.BUNDLE.get()) : none);
                visit(t, some(Spot.Kind.BUY, now), some(200, 400), Pose.TRADE);
                visit(t, some(Spot.Kind.VIEW, now), some(150, 300), Pose.STAND);
                Door inn = pick(Place.Use.INN);
                if (inn != null && rnd.nextInt(3) > 0) { t.plan.add(Step.go(inn)); t.plan.add(Step.in(inn, some(900, 2400))); t.plan.add(Step.out(inn)); }
                Door out = pick(null);
                if (out != null) { t.plan.add(Step.go(out)); t.plan.add(Step.in(out, -1)); return; }
            }
            case PORTER -> {
                Door store = pick(Place.Use.STORE);
                List<int[]> sites = place.works();
                ItemStack load = new ItemStack(rnd.nextBoolean() ? Items.OAK_PLANKS : Items.BRICKS);
                for (int n = some(2, 4); n > 0; n--) {
                    int[] c = sites.get(rnd.nextInt(sites.size()));
                    if (!map.open(c[0], c[1]) || !within(c[1] * map.w + c[0])) continue;
                    if (store != null) { t.plan.add(Step.go(store)); t.plan.add(Step.in(store, some(60, 160))); t.plan.add(Step.out(store).with(null, load)); }
                    else if (n > 0) t.carry(null, load);
                    Spot site = new Spot(Spot.Kind.VIEW, place.x0() + c[0] + 0.5, map.feet[c[1] * map.w + c[0]], place.z0() + c[1] + 0.5, c[2], c[1] * map.w + c[0]);
                    visit(t, site, some(80, 160), Pose.DRAW);
                    t.plan.add(Step.stay(site, 10, Pose.STAND).with(null, none));
                }
            }
            case WATCH -> {
                t.carry(new ItemStack(Items.LANTERN), null);
                for (int n = some(4, 8); n > 0; n--) {
                    Door d = doors.get(rnd.nextInt(doors.size()));
                    if (!within(d.access())) continue;
                    t.plan.add(Step.go(d));
                    int c = d.access();
                    t.plan.add(Step.stay(new Spot(Spot.Kind.VIEW, place.x0() + c % map.w + 0.5, map.feet[c], place.z0() + c / map.w + 0.5, rnd.nextInt(360), c), some(40, 120), Pose.STAND));
                }
            }
        }
        t.plan.add(Step.go(from.gate() ? hiddenGate(from) : from));
        t.plan.add(Step.in(from, -1));
    }

    private Door hiddenGate(Door d) { return d; }

    /** Straight home, or to the next door if there is danger. */
    void home(Townsman t, boolean hurry) {
        Step now = t.plan.peekFirst();
        if (t.leader == null && !t.inside && now != null && (now.what() == Step.What.IN || now.what() == Step.What.OUT) && !now.door().gate() && t.route >= 0) {
            release(t);                                                  // on somebody's doorstep: in there, whatever he had in mind
            t.plan.clear();
            t.plan.add(Step.in(now.door(), -1));
            t.route = Math.min(t.route, now.door().way().size() - 1);
            t.hurry |= hurry;
            return;
        }
        release(t);
        if (t.leader != null && !hurry) return;
        t.leader = null;
        t.plan.clear();
        t.ticks = 0;
        t.hurry = hurry;
        t.pose(Pose.STAND);
        int c = column(t.getX(), t.getZ());
        if (t.inside) { t.discard(); return; }
        Door on = hurry || place.passing() <= 0 ? null : goal();
        if (on != null) { t.plan.add(Step.go(on)); t.plan.add(Step.in(on, -1)); return; }
        Door best = null;
        int least = Integer.MAX_VALUE;
        for (Door d : doors) {
            if (hurry && d.gate() || d.use() == Place.Use.HALL) continue;
            double far = Math.hypot(d.access() % map.w - c % map.w, d.access() / map.w - c / map.w);
            if (far * 1.0 >= least) continue;
            if (map.length(way(d.access()), c) < 0 && c >= 0 && map.open(c % map.w, c / map.w)) continue;
            least = (int) far;
            best = d;
        }
        if (best == null) { if (!seen(t.getX(), t.getY(), t.getZ(), 24)) t.discard(); return; }
        t.route = -1;
        t.plan.add(Step.go(best));
        t.plan.add(Step.in(best, -1));
    }

    void enlist(Townsman t) {
        people.add(t);
        level.addFreshEntity(t);
    }

    void release(Townsman t) {
        for (Step s : t.plan) if (s.spot() != null) s.spot().people.remove(t);
        if (t.spot != null) t.spot.people.remove(t);
        t.spot = null;
    }

    /** Somebody has raised a hand against a citizen, or an enemy is in the streets. */
    @Override public void scare(ServerLevel level, Townsman who) {
        if (level.getGameTime() < fear) return;
        fear = level.getGameTime() + 400;
        who.say(line("help", 4), 60);
        for (Townsman t : List.copyOf(people)) if (t.distanceToSqr(who) < 32 * 32) home(t, true);
    }

    public static net.minecraft.network.chat.Component line(String topic, int n) {
        return net.minecraft.network.chat.Component.translatable("rebuildrome.life." + topic + "." + java.util.concurrent.ThreadLocalRandom.current().nextInt(n));
    }

    // ------------------------------------------------------------------ places for the citizens of the colony

    private static final Map<Spot.Kind, Leisure.Kind> OFFER = Map.of(Spot.Kind.SIT, Leisure.Kind.SIT, Spot.Kind.WATER, Leisure.Kind.WATER, Spot.Kind.VIEW, Leisure.Kind.VIEW,
            Spot.Kind.BUY, Leisure.Kind.BUY, Spot.Kind.PRAY, Leisure.Kind.PRAY, Spot.Kind.TALK, Leisure.Kind.TALK);
    private static final Spot.Kind[] TASTE = {Spot.Kind.SIT, Spot.Kind.SIT, Spot.Kind.SIT, Spot.Kind.TALK, Spot.Kind.TALK, Spot.Kind.TALK, Spot.Kind.WATER, Spot.Kind.BUY, Spot.Kind.VIEW, Spot.Kind.PRAY};

    @Override
    public Seat find(BlockPos from) {
        long now = level.getGameTime();
        if (!ready || place.alarm(level) || now < fear) return null;
        Spot best = null;
        // somebody is waiting for a chat
        for (Spot s : spots(Spot.Kind.TALK)) if (s.visited(now) && s.guests.size() < 3 && s.people.isEmpty() && from.distToCenterSqr(s.x, s.y, s.z) < 70 * 70 && rnd.nextInt(3) > 0) { best = s; break; }
        double least = 100;
        for (int n = 0, seen = 0; n < 16 && seen < 5 && (best == null || least < 100); n++) {      // the nearest of a few that come to his mind
            List<Spot> l = spots(TASTE[rnd.nextInt(TASTE.length)]);
            if (l.isEmpty()) continue;
            Spot s = l.get(rnd.nextInt(l.size()));
            double far = Math.sqrt(from.distToCenterSqr(s.x, s.y, s.z));
            if (!s.people.isEmpty() || s.visited(now)) continue;
            seen++;
            if (far < least) { least = far; best = s; }
        }
        Spot.Guest g = best == null ? null : best.welcome(now);
        if (g == null) return null;
        double x = best.x, z = best.z;
        float yaw = best.yaw;
        if (best.kind == Spot.Kind.TALK) {                               // two face to face, the third beside them
            double a = Math.toRadians(best.yaw + new int[]{90, 270, 0}[g.slot]);
            x -= Math.sin(a) * 0.75;
            z += Math.cos(a) * 0.75;
            yaw = (float) Mth.wrapDegrees(Math.toDegrees(a) + 180);
        }
        BlockPos walk = BlockPos.containing(place.x0() + best.access % map.w + 0.5, map.feet[best.access] + 0.1, place.z0() + best.access / map.w + 0.5);
        return new Seat(OFFER.get(best.kind), walk, BlockPos.containing(best.x, best.y, best.z), x, best.y, z, yaw, g);
    }

    @Override public void keep(Seat s, int ticks) { ((Spot.Guest) s.mark()).until = level.getGameTime() + ticks; }
    @Override public void leave(Seat s) { ((Spot.Guest) s.mark()).spot.guests.remove(s.mark()); }
    @Override public int company(Seat s) { return ((Spot.Guest) s.mark()).spot.guests.size(); }

    // ------------------------------------------------------------------ one person, one tick

    @Override public void drive(Townsman t) {
        long t0 = System.nanoTime();
        if (broken) { t.discard(); return; }
        try {
            if (map == null) return;
            ServerPlayer p = nearest(t);
            double far = p == null ? 999 : Math.sqrt(p.distanceToSqr(t));
            // nobody looks at the far end of the town as closely
            int every = far > 96 ? 4 : far > 56 ? 2 : 1;
            if (every > 1 && (t.tickCount + t.getId()) % every != 0) return;
            for (int k = 0; k < every && !t.isRemoved(); k++) act(t);
            if (far < 6 && !t.isRemoved()) notice(t, p, far);
        } catch (RuntimeException e) {                                   // see LifeService.tick
            io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.error("[Life] {} goes home", t.describe(), e);
            release(t);
            t.discard();
        } finally {
            spent += System.nanoTime() - t0;
        }
    }

    private ServerPlayer nearest(Townsman t) {
        ServerPlayer best = null;
        double d = Double.MAX_VALUE;
        for (ServerPlayer p : players()) { double e = p.distanceToSqr(t); if (e < d) { d = e; best = p; } }
        return best;
    }

    private void act(Townsman t) {
        if (t.leader != null) {
            if (!t.leader.isRemoved()) { follow(t); return; }
            t.leader = null;                                             // the others have gone in: so does he
            t.discard();
            return;
        }
        Step s = t.plan.peekFirst();
        if (s == null) { home(t, false); if (t.plan.isEmpty()) t.discard(); return; }
        double v = t.hurry ? Math.max(0.19, t.pace * 2) : t.pace;
        boolean over = switch (s.what()) {
            case GO -> go(t, s, v);
            case DO -> stay(t, s);
            case IN -> enter(t, s, v);
            case OUT -> leave(t, s, v);
            case PLAY -> play(t, s);
        };
        if (!over) return;
        if (!t.plan.isEmpty() && t.plan.peekFirst() == s) t.plan.pollFirst();
        take(t, s);
        t.ticks = 0;
        t.there = false;
        t.route = -1;
        t.stuck = 0;
    }

    private boolean go(Townsman t, Step s, double v) {
        if (t.pose() != Pose.STAND && !(t.hurry && t.pose() == Pose.FEAR)) t.pose(t.hurry ? Pose.FEAR : Pose.STAND);
        int goal = s.spot() != null ? s.spot().access : s.door().access();
        double gx = place.x0() + goal % map.w + 0.5, gz = place.z0() + goal / map.w + 0.5;
        double left = Math.hypot(gx - t.getX(), gz - t.getZ());
        if (left < (s.spot() != null ? 1.1 : 0.5)) return true;
        return walk(t, goal, v) && false;
    }

    /** One step along the way to a column of the map. */
    private boolean walk(Townsman t, int goal, double v) {
        double lx = t.getX() - place.x0(), lz = t.getZ() - place.z0();
        double[] to = map.ahead(way(goal), lx, lz, 9);
        if (to == null) {                                                // off the streets: straight back to them
            if (t.stuck++ > 100) { lost(t); return false; }
            int cx = Mth.floor(lx), cz = Mth.floor(lz), best = -1;
            byte[] f = way(goal);
            for (int r = 1; r < 6 && best < 0; r++) for (int z = cz - r; z <= cz + r && best < 0; z++) for (int x = cx - r; x <= cx + r; x++)
                if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) == r && map.open(x, z) && f[z * map.w + x] != WalkMap.NONE) { best = z * map.w + x; break; }
            if (best >= 0) t.approach(place.x0() + best % map.w + 0.5, place.z0() + best / map.w + 0.5, map.feet[best], v, true);
            return false;
        }
        double dx = to[0] - lx, dz = to[1] - lz, far = Math.hypot(dx, dz);
        if (far > 1.2) {                                                 // everybody keeps to the right of the street, as far as it has one
            double rx = -dz / far, rz = dx / far;
            for (double k = t.lane; k > 0.1; k -= 0.25)
                if (map.straight(lx, lz, to[0] + rx * k, to[1] + rz * k)) { to[0] += rx * k; to[1] += rz * k; break; }
        }
        double[] side = aside(t, to[0] - lx, to[1] - lz);
        if (side != null && map.straight(lx, lz, lx + side[0], lz + side[1])) { to[0] = lx + side[0]; to[1] = lz + side[1]; }
        double x0 = t.getX(), z0 = t.getZ();
        double nx = place.x0() + to[0], nz = place.z0() + to[1];
        t.approach(nx, nz, height(t), v, true);
        t.lookTo(t.getYRot() + (float) (Math.sin((t.tickCount + t.getId() * 37) / 43.0) * 22));
        if (Math.hypot(t.getX() - x0, t.getZ() - z0) < v * 0.2) { if (t.stuck++ > 160) lost(t); } else t.stuck = Math.max(0, t.stuck - 2);
        if (t.tickCount % 20 == 0) blocked(t);
        return false;
    }

    /** Height of the ground under him; before a step up he lifts his foot in time, so that nobody wades through the stone. */
    private double height(Townsman t) {
        int c = column(t.getX(), t.getZ());
        if (c < 0 || Float.isNaN(map.feet[c])) return t.getY();
        double y = map.feet[c];
        if (c != t.ground) {                                             // cut the corner of something high, a lantern post say: he stays on the way he came
            boolean by = t.ground >= 0 && t.ground < map.feet.length && Math.hypot(c % map.w - t.ground % map.w, c / map.w - t.ground / map.w) < 2.6;
            if (by && Math.abs(y - map.feet[t.ground]) > WalkMap.STEP) return map.feet[t.ground];
            t.ground = c;
        }
        if (t.speed < 0.02) return y;
        double a = Math.toRadians(t.getYRot());
        int n = column(t.getX() - Math.sin(a) * 0.55, t.getZ() + Math.cos(a) * 0.55);
        return n >= 0 && n != c && map.feet[n] > y && map.feet[n] - y <= WalkMap.STEP ? map.feet[n] : y;
    }

    /** Steps aside for somebody who stands or comes in his way. */
    private double[] aside(Townsman t, double dx, double dz) {
        double far = Math.hypot(dx, dz);
        if (far < 1e-3) return null;
        double fx = dx / far, fz = dz / far;
        for (Townsman o : people) {
            if (o == t || o.leader == t || t.leader == o || o.inside) continue;
            double ox = o.getX() - t.getX(), oz = o.getZ() - t.getZ(), along = ox * fx + oz * fz;
            if (along < 0 || along > 1.5 || Math.abs(o.getY() - t.getY()) > 1.5) continue;
            double across = ox * -fz + oz * fx;
            if (Math.abs(across) > 0.6) continue;
            double s = across > 0 ? -0.75 : 0.75;                         // round him on the free side
            return new double[]{fx * 0.9 - fz * s, fz * 0.9 + fx * s};
        }
        for (ServerPlayer p : players()) {
            double ox = p.getX() - t.getX(), oz = p.getZ() - t.getZ(), along = ox * fx + oz * fz;
            if (along < 0 || along > 1.8 || Math.abs(p.getY() - t.getY()) > 2) continue;
            double across = ox * -fz + oz * fx;
            if (Math.abs(across) > 0.8) continue;
            double s = across > 0 ? -0.95 : 0.95;
            return new double[]{fx * 0.8 - fz * s, fz * 0.8 + fx * s};
        }
        return null;
    }

    /** Has somebody built something here since the streets were looked at? */
    private void blocked(Townsman t) {
        int c = column(t.getX(), t.getZ());
        if (c < 0 || next != null) return;
        byte[] f = null;
        Step s = t.plan.peekFirst();
        if (s != null && s.what() == Step.What.GO) f = way(s.spot() != null ? s.spot().access : s.door().access());
        for (int k = 0, at = c; k < 3 && f != null && f[at] >= 0 && f[at] != WalkMap.GOAL; k++) {
            at += WalkMap.DZ[f[at]] * map.w + WalkMap.DX[f[at]];
            float now = foot(at % map.w, at / map.w, Mth.floor(map.feet[at]) - 1);
            if (Float.isNaN(now) || Math.abs(now - map.feet[at]) > 0.3) { version = Integer.MIN_VALUE; return; }
        }
    }

    private void lost(Townsman t) {
        t.stuck = 0;
        if (!seen(t.getX(), t.getY(), t.getZ(), 10) || t.lost++ > 1) { release(t); t.discard(); }
        else { home(t, false); version = Integer.MIN_VALUE; }
    }

    private boolean stay(Townsman t, Step s) {
        Spot p = s.spot();
        t.spot = p;
        int k = Math.max(0, p.people.indexOf(t)), n = Math.max(1, p.people.size());
        double[] at = p.circle(k, n);
        boolean sits = s.pose() == Pose.SIT && p.kind == Spot.Kind.SIT;
        double off = Math.hypot(at[0] - t.getX(), at[1] - t.getZ());
        if (off > 0.06) t.approach(at[0], at[1], sits && off < 0.5 ? p.y : height(t), t.pace * 0.8, !sits || off > 0.5);
        else t.settle(at[0], at[1], p.y);
        if (!t.there) {                                                  // the time only counts from when he has arrived
            if (off > 0.3) return t.ticks++ > 240;
            t.there = true;
            t.ticks = 0;
        }
        t.speed = 0;
        t.turn((float) at[2]);
        if (++t.ticks == 6) t.pose(s.pose() == Pose.TALK ? n < 2 ? Pose.STAND : Pose.LISTEN : s.pose());
        if (s.pose() == Pose.TALK) converse(t, p, k, n);
        else if (s.pose() == Pose.CALL) sell(t, p);
        else if (t.ticks % 40 == 0) t.lookTo((float) at[2] + (s.pose() == Pose.PRAY || s.pose() == Pose.DRAW ? 0 : rnd.nextInt(91) - 45));
        boolean over = t.ticks >= s.ticks() || s.pose() == Pose.TALK && n < 2 && t.ticks > 260;
        if (over) { p.people.remove(t); t.spot = null; t.pose(Pose.STAND); }
        return over;
    }

    /** Whoever has the word gestures, the others look at him; now and then one hears a snatch of it. */
    private void converse(Townsman t, Spot p, int k, int n) {
        if (n < 2) return;
        int turn = (int) ((level.getGameTime() / 90 + p.access) % n);
        Townsman speaker = p.people.get(turn);
        boolean mine = speaker == t;
        Pose want = mine ? Pose.TALK : Pose.LISTEN;
        if (t.pose() != want && t.ticks > 6) t.pose(want);
        Townsman to = mine ? p.people.get((turn + 1 + (int) (level.getGameTime() / 40 % (n - 1))) % n) : speaker;
        if (to != t) t.lookTo((float) Math.toDegrees(Math.atan2(-(to.getX() - t.getX()), to.getZ() - t.getZ())));
        if (mine && level.getGameTime() % 90 == 12 && rnd.nextInt(2) == 0) say(t, "talk", 24, 9);
    }

    private void sell(Townsman t, Spot p) {
        boolean customer = people.stream().anyMatch(o -> o.spot != null && o.spot.kind == Spot.Kind.BUY && o.distanceToSqr(t) < 16);
        Pose want = customer ? Pose.TRADE : (t.ticks / 160 + p.access) % 3 == 0 ? Pose.CALL : Pose.STAND;
        if (t.pose() != want && t.ticks > 6) t.pose(want);
        if (want == Pose.CALL && t.ticks % 160 == 30) say(t, "sell", 10, 14);
        if (t.ticks % 50 == 0) t.lookTo(p.yaw + rnd.nextInt(81) - 40);
        int time = (int) Math.floorMod(level.getDayTime(), 24000L);
        if (time > 11700 && time < 23000) t.ticks += 100000;             // the market closes
    }

    /** Only if a player is near enough to read it. */
    private void say(Townsman t, String topic, int lines, double within) {
        if (t.speech() != null) return;
        for (ServerPlayer p : players()) if (p.distanceToSqr(t) < within * within) { t.say(line(topic, lines), 70); return; }
    }

    private boolean enter(Townsman t, Step s, double v) {
        Door d = s.door();
        if (d.gate()) {                                                  // on along the road, out of sight
            if (s.ticks() < 0 && (!seen(t.getX(), t.getY(), t.getZ(), 26) || t.ticks++ > 400)) { release(t); t.discard(); return false; }
            Door on = s.ticks() < 0 && t.ticks == 30 && place.passing() > 0 ? corner(null) : null;       // looked at: then round the next corner
            if (on != null) { t.plan.clear(); t.plan.add(Step.go(on)); t.plan.add(Step.in(on, -1)); t.route = -1; t.ticks = 0; t.there = false; }
            return false;
        }
        if (t.inside) {
            if (s.ticks() < 0) { release(t); t.discard(); return true; }
            return ++t.ticks >= s.ticks();
        }
        if (t.route < 0) t.route = 0;
        double[] at = d.way().get(t.route);
        if (d.door() != null && t.route >= d.way().size() - 3) d.swing(level, true);
        if (!t.approach(at[0], at[2], at[1], v * 0.9, true)) { if (t.ticks++ > 600) { t.inside = true; t.ticks = 0; } return false; }
        if (++t.route < d.way().size()) return false;
        t.inside = true;
        t.ticks = 0;
        t.setInvisible(true);
        d.swing(level, false);
        return false;
    }

    private boolean leave(Townsman t, Step s, double v) {
        Door d = s.door();
        if (t.inside) {
            t.inside = false;
            t.setInvisible(false);
            t.route = d.way().size() - 1;
            double[] a = d.way().getLast();
            t.moveTo(a[0], a[1], a[2], t.getYRot(), 0);
            d.swing(level, true);
        }
        if (t.route < 0) return true;
        double[] at = d.way().get(t.route);
        if (!t.approach(at[0], at[2], at[1], v * 0.9, true)) return t.ticks++ > 600;
        if (d.door() != null && t.route == Math.max(0, d.way().size() - 4)) d.swing(level, false);
        return --t.route < 0;
    }

    /** Runs about the square, after the others and away from them. */
    private boolean play(Townsman t, Step s) {
        t.spot = s.spot();
        if (++t.ticks > s.ticks() || level.isRaining()) { s.spot().people.remove(t); t.spot = null; return true; }
        double sx = s.spot().x - place.x0(), sz = s.spot().z - place.z0(), lx = t.getX() - place.x0(), lz = t.getZ() - place.z0();
        if (t.target == null || --t.targetTicks < 0) {
            t.target = null;
            t.targetTicks = 25 + rnd.nextInt(45);
            if (rnd.nextInt(5) == 0) { t.targetTicks = 20 + rnd.nextInt(30); t.pose(rnd.nextBoolean() ? Pose.WAVE : Pose.STAND); if (rnd.nextInt(3) == 0) say(t, "child", 8, 10); return false; }
            for (int n = 0; n < 6 && t.target == null; n++) {
                double a = rnd.nextDouble() * Math.PI * 2, r = 1.2 + rnd.nextDouble() * 4;
                double x = sx + Math.cos(a) * r, z = sz + Math.sin(a) * r;
                if (map.straight(lx, lz, x, z)) t.target = new double[]{x, z};
            }
            if (t.target == null && Math.hypot(lx - sx, lz - sz) > 1) t.target = new double[]{sx, sz};
        }
        if (t.target == null) return false;
        if (t.pose() != Pose.STAND) t.pose(Pose.STAND);
        t.lookTo(t.getYRot());
        if (t.approach(place.x0() + t.target[0], place.z0() + t.target[1], height(t), t.pace, true)) t.target = null;
        return false;
    }

    /** Beside the one he belongs to: next to him in a wide street, behind him in a narrow one, in the same conversation, on the same bench. */
    private void follow(Townsman t) {
        Townsman l = t.leader;
        if (l.inside != t.inside) {
            t.inside = l.inside;
            t.setInvisible(l.inside);
            if (!l.inside) t.moveTo(l.getX(), l.getY(), l.getZ(), l.getYRot(), 0);
        }
        if (t.inside) { t.moveTo(l.getX(), l.getY(), l.getZ(), l.getYRot(), 0); return; }
        if (l.hurry && !t.hurry) { t.leader = null; home(t, true); return; }
        Step s = l.plan.peekFirst();
        if (s != null && s.what() == Step.What.DO && l.spot != null) {
            Spot p = l.spot;
            if (t.spot == null) {
                t.spot = p.kind == Spot.Kind.SIT ? spots.get(Spot.Kind.SIT).stream().filter(o -> o.free(level.getGameTime()) && Math.hypot(o.x - p.x, o.z - p.z) < 3).findFirst().orElse(p) : p;
                if (t.spot != p || p.people.size() < p.kind.room) t.spot.people.add(t);
                t.ticks = 0;
            }
            boolean seat = t.spot != p, circle = p.kind == Spot.Kind.TALK;
            double a = Math.toRadians(p.yaw), side = (t.file % 2 == 0 ? -1 : 1) * 0.85;
            double[] at = seat || circle ? t.spot.circle(Math.max(0, t.spot.people.indexOf(t)), Math.max(1, t.spot.people.size()))
                    : p.kind == Spot.Kind.SIT ? new double[]{p.x - Math.sin(a) * 1.25 + Math.cos(a) * side * 0.5, p.z + Math.cos(a) * 1.25 + Math.sin(a) * side * 0.5, p.yaw + 180}
                    : new double[]{p.x + Math.cos(a) * side, p.z + Math.sin(a) * side, p.yaw};
            if (!seat && !circle && !map.open(Mth.floor(at[0]) - place.x0(), Mth.floor(at[1]) - place.z0())) { at[0] = t.getX(); at[1] = t.getZ(); }
            double off = Math.hypot(at[0] - t.getX(), at[1] - t.getZ());
            if (off > 0.06) t.approach(at[0], at[1], seat && off < 0.5 ? t.spot.y : height(t), t.pace, !seat || off > 0.5);
            else t.settle(at[0], at[1], seat ? t.spot.y : height(t));
            if (off > 0.3) return;
            t.speed = 0;
            t.turn((float) at[2]);
            t.ticks++;
            if (circle) converse(t, p, Math.max(0, p.people.indexOf(t)), p.people.size());
            else {
                boolean word = (level.getGameTime() / 110 + l.getId()) % 3 == t.file % 3;
                Pose want = seat ? Pose.SIT : word ? Pose.TALK : Pose.LISTEN;
                if (t.pose() != want) t.pose(want);
                if (t.ticks % 30 == 0) t.lookTo(word || !seat ? (float) Math.toDegrees(Math.atan2(-(l.getX() - t.getX()), l.getZ() - t.getZ())) : (float) at[2] + rnd.nextInt(61) - 30);
            }
            return;
        }
        if (t.spot != null) { t.spot.people.remove(t); t.spot = null; t.pose(Pose.STAND); }
        if (t.pose() != Pose.STAND) t.pose(Pose.STAND);
        double a = Math.toRadians(l.getYRot()), side = (t.file % 2 == 0 ? 1 : -1) * (t.wardrobe().child() ? 0.6 : 0.8), back = t.file > 2 ? 1 : 0.1;
        double x = l.getX() + Math.cos(a) * side + Math.sin(a) * back, z = l.getZ() + Math.sin(a) * side - Math.cos(a) * back;
        if (!map.straight(l.getX() - place.x0(), l.getZ() - place.z0(), x - place.x0(), z - place.z0())) {
            x = l.getX() + Math.sin(a) * 0.95 * t.file;
            z = l.getZ() - Math.cos(a) * 0.95 * t.file;
        }
        double off = Math.hypot(x - t.getX(), z - t.getZ());
        if (off > 9) { t.moveTo(l.getX(), l.getY(), l.getZ(), l.getYRot(), 0); return; }
        if (off > 0.12) t.approach(x, z, height(t), Math.min(0.24, l.speed * 1.02 + off * 0.05), off > 0.35);
        if (off <= 0.35) t.turn(l.getYRot());
        t.lookTo(l.speed > 0.02 && (level.getGameTime() / 70 + t.getId()) % 2 == 0 ? (float) Math.toDegrees(Math.atan2(-(l.getX() - t.getX()), l.getZ() - t.getZ())) : t.getYRot());
    }

    // ------------------------------------------------------------------ the player among them

    /** Looks up when the player comes near; now and then somebody greets him. */
    private void notice(Townsman t, ServerPlayer p, double far) {
        if (t.inside || t.hurry || p.isSpectator() || p.isInvisible()) return;
        if (far < 4.5 && t.pose() != Pose.DRAW && t.pose() != Pose.PRAY && t.role != Role.CHILDREN) t.lookTo((float) Math.toDegrees(Math.atan2(-(p.getX() - t.getX()), p.getZ() - t.getZ())));
        if (far < 3.5 && t.greeted < level.getGameTime() && !greeting(p)) {
            t.greeted = (int) level.getGameTime() + 2400;
            if (rnd.nextInt(3) > 0) return;
            greetings.put(p.getUUID(), level.getGameTime() + 160);
            var words = t.regular != null ? place.greets(p, t.regular) : LifeService.greeting(level, place, p, t.wardrobe().child());
            if (words != null) t.say(words, t.regular != null ? 80 : 60);
        }
    }

    private final Map<java.util.UUID, Long> greetings = new HashMap<>();

    /** One greeting at a time is enough. */
    private boolean greeting(ServerPlayer p) { return greetings.getOrDefault(p.getUUID(), 0L) > level.getGameTime(); }

    /** The player speaks to him. */
    @Override public void addressed(Townsman t, ServerPlayer p) {
        t.turn((float) Math.toDegrees(Math.atan2(-(p.getX() - t.getX()), p.getZ() - t.getZ())));
        if (t.regular != null) { place.addressed(p, t.regular); return; }
        t.lookTo((float) Math.toDegrees(Math.atan2(-(p.getX() - t.getX()), p.getZ() - t.getZ())));
        t.say(LifeService.answer(level, place, p, t), 110);
    }
}
