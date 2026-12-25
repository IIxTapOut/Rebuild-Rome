package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.patrol.March;
import io.github.iixtapout.rebuildrome.military.patrol.Patrols;
import io.github.iixtapout.rebuildrome.life.LifeService;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.life.Townsman.Pose;
import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.military.field.TriumphService;
import io.github.iixtapout.rebuildrome.military.field.TriumphState;
import io.github.iixtapout.rebuildrome.rome.race.Chariot;
import io.github.iixtapout.rebuildrome.rome.stage.Audience;
import io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood;
import io.github.iixtapout.rebuildrome.rome.stage.Audience.Row;
import io.github.iixtapout.rebuildrome.rome.stage.Troupe;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * A triumph through Rome: from the gate through the arches along the Via Sacra to the foot of the Capitol, the player on the gilded quadriga,
 * trumpeters, spoils and captives before him, his soldiers behind him, the people along both sides of the street. At the end he climbs the
 * steps to the temple of Jupiter himself.
 */
final class TriumphShow extends Show {
    private static final double PACE = 0.155;
    /** Way behind the start that the soldiers need, reach of the train before the chariot, steps it may climb at the end. */
    private static final double BEHIND = 34, AHEAD = 54, STEPS = 27;
    private static final int CLIMB = 20 * 150;
    /** Soldiers who march in it get their own will back. */
    static void free(Mob m) {
        March.free(m);
        Integrations.units().followOwner(m);
    }

    /** The way of the train: a point for every half block, beyond {@code foot} up the steps. */
    static final class Route {
        final List<double[]> points = new ArrayList<>();
        /** Length up to the foot of the steps. */
        double foot;
        /** From there to the first step. */
        double gap;
        /** The streets have promenades: there people stand under the trees. */
        boolean broad;
        Vec3 temple;
        final List<List<Row>> pieces = new ArrayList<>();

        double length() { return (points.size() - 1) * 0.5; }

        /** {x, z, dx, dz} */
        double[] at(double s) {
            double k = Math.clamp(s * 2, 0, points.size() - 1.001);
            int i = (int) k;
            double[] a = points.get(i), b = points.get(i + 1);
            double f = k - i, dx = b[0] - a[0], dz = b[1] - a[1], l = Math.max(1e-6, Math.hypot(dx, dz));
            return new double[]{a[0] + dx * f, a[1] + dz * f, dx / l, dz / l};
        }
    }

    private static final class Walker {
        final Entity body;
        final Troupe.Actor actor;
        final double along, side;
        double y, wide;
        Walker(Entity body, Troupe.Actor actor, double along, double side) { this.body = body; this.actor = actor; this.along = along; this.side = side; y = body.getY(); }
    }

    private enum Phase { READY, MARCH, CLIMB, AFTER }

    private final Troupe troupe = new Troupe(level, (a, p) -> { });
    private final Route route;
    private final UUID hero;
    private final List<String> victories;
    private final List<Mob> soldiers;
    private final List<Walker> train = new ArrayList<>();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final Random rnd = new Random();
    private Chariot chariot;
    private Phase phase = Phase.READY;
    private int since;
    private double head = BEHIND, y, more;
    /** The people along the street, in pieces: one alone would be out of the player's sight at the other end of the city. */
    private final List<Audience> crowds = new ArrayList<>();

    private void mood(Mood m, int ticks) { crowds.forEach(a -> a.mood(m, ticks)); }

    private TriumphShow(ServerLevel level, Venue v, Route route, ServerPlayer hero, List<String> victories, List<Mob> soldiers) {
        super(level, v, null, start(level, route), 1e9);
        this.route = route;
        this.hero = hero.getUUID();
        this.victories = victories;
        this.soldiers = soldiers;
    }

    private static Vec3 start(ServerLevel level, Route r) { double[] q = r.at(BEHIND); return new Vec3(q[0], r.temple.y - 15, q[1]); }

    /** Whoever is near the chariot. */
    @Override
    List<ServerPlayer> guests() {
        Vec3 at = chariot == null ? middle : chariot.position();
        return RomeDays.players(level).stream().filter(p -> Math.hypot(p.getX() - at.x, p.getZ() - at.z) < 110).toList();
    }

    // ------------------------------------------------------------------ the way

    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};

    /** From the end of the main street that leads away from the Capitol straight through the city, then to the foot of the steps. */
    static Route route(ServerLevel level) {
        Capital rome = CapitalService.rome(level);
        CityState.City city = rome == null || rome.settlement == null ? null : CityState.get(level).of(rome.settlement);
        Venue capitol = Venue.of(level, Venue.CAPITOL);
        if (city == null || capitol == null) return null;
        CityPlan p = city.plan;
        Lot cap = p.lots.stream().filter(l -> l.wish().id().equals(Venue.CAPITOL)).findFirst().orElse(null);
        if (cap == null) return null;
        int ox = cap.doorX() + DX[cap.side()] * 4, oz = cap.doorZ() + DZ[cap.side()] * 4;
        for (CityPlan.Promenade q : p.promenades)                        // along the middle of the broad street before the steps
            if (q.contains(ox, oz)) { if (q.alongX() == (cap.side() % 2 == 0)) { if (q.alongX()) oz = q.rect().centerZ(); else ox = q.rect().centerX(); } }
        boolean alongX = Math.abs(ox - p.cx) >= Math.abs(oz - p.cz);
        int arm = alongX ? ox < p.cx ? 1 : 3 : oz < p.cz ? 2 : 0;
        int far = 0;
        for (int k = 1; ; k++) {
            int x = p.cx + DX[arm] * k, z = p.cz + DZ[arm] * k;
            if (x < 1 || z < 1 || x >= p.w - 1 || z >= p.d - 1 || p.streetKind[z * p.w + x] < 0) break;
            far = k;
        }
        far -= 14;                                                       // not under the gate
        if (far < 60) return null;
        double sx = city.x0 + p.cx + DX[arm] * far + 0.5, sz = city.z0 + p.cz + DZ[arm] * far + 0.5;
        double cx = alongX ? city.x0 + ox + 0.5 : city.x0 + p.cx + 0.5, cz = alongX ? city.z0 + p.cz + 0.5 : city.z0 + oz + 0.5;
        double ex = city.x0 + ox + 0.5, ez = city.z0 + oz + 0.5;
        Route r = new Route();
        r.gap = Math.max(0, DX[cap.side()] * (ox - cap.doorX()) + DZ[cap.side()] * (oz - cap.doorZ()) - 4);
        double tx = ex - DX[cap.side()] * (STEPS + 4 + r.gap), tz = ez - DZ[cap.side()] * (STEPS + 4 + r.gap);
        double bend = Math.hypot(ex - cx, ez - cz) > 12 ? 6 : 0;
        line(r, sx, sz, cx, cz, 0, bend);
        if (bend > 0) {
            curve(r, cx, cz, sx, sz, ex, ez, bend);
            line(r, cx, cz, ex, ez, bend, 0);
        }
        r.foot = r.length();
        line(r, ex, ez, tx, tz, 0.5, 0);
        int ground = cap.level() + 1;
        r.broad = !p.promenades.isEmpty();
        r.temple = capitol.at(24.5, 16, 21);
        crowd(r, sx, sz, cx, cz, ground, 4, bend + 4);
        if (bend > 0) crowd(r, cx, cz, ex, ez, ground, bend + 3, 9);
        return r;
    }

    @Override String report() { return phase + " " + since + " head " + (int) head + " of " + (int) route.foot + " train " + train.stream().filter(w -> !w.body.isRemoved()).count() + " soldiers " + soldiers.size() + " crowds " + crowds.size(); }

    /** Goes along the whole way as the chariot would: steps too high, something in the way, no ground. Empty if everything is all right. */
    static String check(ServerLevel level, Route r) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double y = r.temple.y - 14;
        StringBuilder bad = new StringBuilder();
        double[] q0 = r.at(0);
        y = Troupe.floor(level, pos, q0[0], q0[1], y);
        for (double s = 0; s < r.length() - 1; s += 0.5) {
            double[] q = r.at(s);
            double f = Troupe.floor(level, pos, q[0], q[1], y);
            if (Math.abs(f - y) > 1.05) bad.append(String.format(java.util.Locale.ROOT, " step of %.1f at %.0f (%.0f %.0f)", f - y, s, q[0], q[1]));
            y = f;
            double wide = r.broad ? s < r.foot ? 1.8 : 1.3 : s < r.foot - 40 ? 1.3 : 0.4;
            for (double side = -wide; side <= wide; side += wide) {
                double x = q[0] - q[3] * side, z = q[1] + q[2] * side;
                for (int up = 1; up < 3; up++) if (!level.getBlockState(pos.set(Mth.floor(x), Mth.floor(y + 0.1) + up, Mth.floor(z))).getCollisionShape(level, pos).isEmpty()) { bad.append(String.format(java.util.Locale.ROOT, " %s in the way at %.0f (%.0f %.0f %.0f)", level.getBlockState(pos).getBlock(), s, x, y + up, z)); up = 9; }
            }
            if (bad.length() > 600) break;
        }
        return bad.toString();
    }

    private static void line(Route r, double x0, double z0, double x1, double z1, double from, double left) {
        double far = Math.hypot(x1 - x0, z1 - z0);
        for (double s = from; s <= far - left + 1e-6; s += 0.5) r.points.add(new double[]{x0 + (x1 - x0) * s / far, z0 + (z1 - z0) * s / far});
    }

    /** Round the corner (cx, cz), coming from one point and going to another. */
    private static void curve(Route r, double cx, double cz, double x0, double z0, double x1, double z1, double b) {
        double f0 = b / Math.hypot(x0 - cx, z0 - cz), f1 = b / Math.hypot(x1 - cx, z1 - cz);
        double ax = cx + (x0 - cx) * f0, az = cz + (z0 - cz) * f0, ex = cx + (x1 - cx) * f1, ez = cz + (z1 - cz) * f1;
        int n = (int) Math.round(b * 1.62 / 0.5);
        for (int i = 1; i < n; i++) {
            double t = i / (double) n, u = 1 - t;
            r.points.add(new double[]{u * u * ax + 2 * u * t * cx + t * t * ex, u * u * az + 2 * u * t * cz + t * t * ez});
        }
    }

    /** Two rows of people on either side of a straight piece. */
    private static void crowd(Route r, double x0, double z0, double x1, double z1, double y, double from, double left) {
        double far = Math.hypot(x1 - x0, z1 - z0), dx = (x1 - x0) / far, dz = (z1 - z0) / far;
        int n = Math.max(1, (int) Math.round((far - from - left) / 48));
        for (int k = 0; k < n; k++) {
            double a = from + (far - from - left) * k / n, b = from + (far - from - left) * (k + 1) / n;
            List<Row> piece = new ArrayList<>();
            for (int s = -1; s <= 1; s += 2) for (double off : r.broad ? new double[]{4.35, 5.15, 7.9} : new double[]{3.3, 4.15}) {
                double ox = -dz * off * s, oz = dx * off * s;
                piece.add(new Row(new Vec3(x0 + dx * a + ox, y, z0 + dz * a + oz), new Vec3(x0 + dx * b + ox, y, z0 + dz * b + oz), off < 4.5 ? 0.95 : 1.15, (float) Math.toDegrees(Math.atan2(ox, -oz))));
            }
            r.pieces.add(piece);
        }
    }

    // ------------------------------------------------------------------ the train

    /** Null if there is no way for it in this city. */
    static TriumphShow of(ServerLevel level, ServerPlayer hero, List<String> victories, List<Mob> soldiers) {
        Venue v = Venue.of(level, Venue.CAPITOL);
        Route r = route(level);
        return v == null || r == null ? null : new TriumphShow(level, v, r, hero, victories, soldiers);
    }

    private ServerPlayer hero() { return RomeDays.player(level, hero); }

    private Vec3 spot(double s, double side) {
        double[] q = route.at(s);
        double x = q[0] - q[3] * side, z = q[1] + q[2] * side;
        return new Vec3(x, Troupe.floor(level, pos, x, z, y), z);
    }

    private static float yaw(double[] q) { return (float) Math.toDegrees(Math.atan2(-q[2], q[3])); }

    private Walker person(Wardrobe w, int look, double along, double side, ItemStack hand, ItemStack load) {
        Vec3 at = spot(head + along, side);
        Troupe.Actor a = troupe.enter(w, look, at, yaw(route.at(head + along)), true);
        a.led = true;
        a.body.carry(hand, load);
        Walker k = new Walker(a.body, a, along, side);
        train.add(k);
        return k;
    }

    private void beast(EntityType<? extends Mob> type, double along, double side) {
        Mob m = type.create(level);
        if (m == null) return;
        Vec3 at = spot(head + along, side);
        float yaw = yaw(route.at(head + along));
        m.moveTo(at.x, at.y, at.z, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.setNoAi(true);
        m.setInvulnerable(true);
        m.addTag(TAG);
        level.addFreshEntity(m);
        train.add(new Walker(m, null, along, side));
    }

    private void draw(ServerPlayer p) {
        y = route.temple.y - 15;
        double[] q = route.at(head);
        y = Troupe.floor(level, pos, q[0], q[1], y + 1);
        ItemStack none = ItemStack.EMPTY;
        ItemStack[] spoils = {new ItemStack(Items.GOLD_BLOCK), new ItemStack(RRRegistries.AMPHORA.get()), new ItemStack(Items.CHEST), new ItemStack(Items.LAPIS_BLOCK), new ItemStack(RRRegistries.BUNDLE.get()), new ItemStack(Items.DECORATED_POT)};
        for (int k = 0; k < 6; k++) person(Wardrobe.MAN, 4 + k % 2 * 3, 52 - k / 2 * 2.2, k % 2 == 0 ? 1 : -1, new ItemStack(Items.GOAT_HORN), none);
        for (int k = 0; k < 8; k++) person(k % 3 == 0 ? Wardrobe.ELDER : Wardrobe.TOGA, k, 44 - k / 2 * 1.8, k % 2 == 0 ? 1.1 : -1.1, none, none);
        for (int k = 0; k < Math.min(4, victories.size()); k++)          // the names of what has been won
            person(Wardrobe.MAN, 1, 35 - k * 2.4, 0, new ItemStack(Items.RED_BANNER), none).actor.body.say(Component.literal(victories.get(victories.size() - 1 - k)), 1 << 20);
        for (int k = 0; k < 6; k++) person(Wardrobe.MAN, 2 + k % 5, 24.5 - k / 2 * 2.2, k % 2 == 0 ? 1.1 : -1.1, none, spoils[k]);
        beast(EntityType.COW, 17, 0.9);
        beast(EntityType.COW, 17, -0.9);
        person(Wardrobe.ELDER, 2, 18.8, 0, new ItemStack(Items.GOLDEN_AXE), none);
        for (int k = 0; k < 4; k++) person(Wardrobe.MAN, 9, 13.6 - k / 2 * 1.8, k % 2 == 0 ? 0.8 : -0.8, none, none);
        for (int k = 0; k < 6; k++) person(Wardrobe.WATCHMAN, k % 3, 9.6 - k / 2 * 1.5, k % 2 == 0 ? 1 : -1, new ItemStack(Items.IRON_AXE), none);
        chariot = RRRegistries.CHARIOT.get().create(level);
        if (chariot == null) return;
        chariot.look(4, 4, false);
        chariot.moveTo(q[0], y, q[1], yaw(q), 0);
        chariot.drive(new Vec3(q[0], y, q[1]), yaw(q), 0);
        level.addFreshEntity(chariot);
        p.stopRiding();
        p.connection.teleport(q[0], y + 1, q[1], yaw(q), 4);
        p.startRiding(chariot, true);
        for (int i = 0; i < soldiers.size(); i++) {
            Mob m = soldiers.get(i);
            double along = -6.2 - i / 2 * 2.0, side = i % 2 == 0 ? 1.05 : -1.05;
            Vec3 at = spot(Math.max(0, head + along), side);
            m.stopRiding();
            m.teleportTo(at.x, at.y, at.z);
            m.setYRot(yaw(q));
            Patrols.leave(m);
            March.take(m);                                               // they keep step with the chariot
            train.add(new Walker(m, null, along, side));
        }
    }

    // ------------------------------------------------------------------ one tick

    private void phase(Phase p) { phase = p; since = 0; }

    @Override
    boolean step() {
        since++;
        ServerPlayer p = hero();
        if (p == null && phase != Phase.AFTER) return false;
        if (age == 1) {
            draw(p);
            if (chariot == null) return false;
            for (List<Row> piece : route.pieces) {
                Audience a = Audience.of(level, piece, piece.getFirst().from());
                if (a != null) { a.fill(0.92); crowds.add(a); }
            }
            sound(RRSounds.FANFARE.get(), 1.6f, 1);
            title(Component.translatable("rebuildrome.triumph.rome.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Component.translatable("rebuildrome.triumph.subtitle", String.join(", ", victories)), 90);
        }
        soldiers.removeIf(m -> !m.isAlive());
        crowds.forEach(Audience::keep);
        switch (phase) {
            case READY -> { if (since >= 110) phase(Phase.MARCH); }
            case MARCH -> {
                double left = route.foot - 6.5 - head;
                head += Math.min(PACE, Math.max(0.02, Math.min(PACE * since / 40.0, left * 0.06)));
                show(p);
                if (left < 0.15) {
                    phase(Phase.CLIMB);
                    title(Component.translatable("rebuildrome.triumph.rome.io").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Component.translatable("rebuildrome.triumph.rome.climb"), 110);
                    p.sendSystemMessage(Component.translatable("rebuildrome.triumph.rome.climb.text").withStyle(ChatFormatting.YELLOW));
                    mood(Mood.ROAR, 200);
                }
            }
            case CLIMB -> {
                if (since > 20) more = Math.min(9, more + PACE * 0.8);
                if (since == 100) {
                    p.stopRiding();
                    Vec3 at = spot(route.foot + 1, 0);
                    p.connection.teleport(at.x, at.y, at.z, yaw(route.at(route.foot + 3)), -8);
                }
                if (since > 110 && p.position().distanceTo(route.temple) < 7) { crown(p); phase(Phase.AFTER); }
                else if (since > CLIMB) { crown(p); phase(Phase.AFTER); }
            }
            case AFTER -> {
                if (since % 26 == 1 && since < 330) for (int k = 0; k < 2; k++) TriumphService.firework(level, route.temple.x + rnd.nextInt(33) - 16, route.temple.y + 8, route.temple.z + rnd.nextInt(33) - 16, rnd.nextBoolean());
                if (since == 420) disperse();
                if (since > 420 && age % 20 == 0) crowds.forEach(a -> a.fill(a.fill() - 0.05));
                if (since > 900) return false;
            }
        }
        move();
        return true;
    }

    /** What goes on round the chariot on its way. */
    private void show(ServerPlayer p) {
        Vec3 at = chariot.position();
        if (since % 170 == 30) {
            Mood m = rnd.nextInt(3) == 0 ? Mood.ROAR : Mood.CHEER;
            crowds.stream().min(java.util.Comparator.comparingDouble(a -> Math.hypot(a.getX() - at.x, a.getZ() - at.z))).ifPresent(a -> a.middle(at));
            mood(m, 130);
        }
        if (since % 6 == 0) level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y + 5, at.z, 7, 4, 1, 4, 0.01);
        if (since % 300 == 150) level.playSound(null, at.x, at.y + 3, at.z, RRSounds.FANFARE.get(), SoundSource.PLAYERS, 0.9f, 1.05f);
        if (since % 520 == 260 && p.getVehicle() == chariot) p.displayClientMessage(Component.translatable("rebuildrome.triumph.rome.whisper." + (since / 520) % 3).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY), true);
        if (since % 200 == 100) TriumphService.firework(level, at.x + rnd.nextInt(9) - 4, at.y + 9, at.z + rnd.nextInt(9) - 4, rnd.nextBoolean());
    }

    private void move() {
        if (chariot != null && !chariot.isRemoved()) {
            double[] q = route.at(head);
            y = y + Mth.clamp(Troupe.floor(level, pos, q[0], q[1], y) - y, -0.12, 0.12);
            chariot.drive(new Vec3(q[0], y, q[1]), yaw(q), 0);
        }
        if (phase == Phase.AFTER && since > 420) return;
        boolean stands = phase == Phase.CLIMB || phase == Phase.AFTER;
        for (Walker w : train) {
            if (w.body.isRemoved()) continue;
            double s = w.along < 0 ? Math.max(0, head + w.along) : Math.min(head + w.along + more, route.foot + route.gap + 3.5 + (STEPS - 3.5) * Math.clamp((w.along - 5) / (AHEAD - 5), 0, 1)), up = Math.clamp((s - route.foot - route.gap + 3) / 6, 0, 1);
            double[] q = route.at(s);
            // on the steps they make way: a lane for him who comes last
            double side = w.side + (Math.signum(w.side == 0 ? Math.floorMod(w.body.getId(), 2) * 2 - 1 : w.side) * (4.6 + Math.floorMod(w.body.getId(), 3) * 1.1) - w.side) * up;
            double x = q[0] - q[3] * side, z = q[1] + q[2] * side;
            float yaw = yaw(q);
            boolean still = Math.hypot(x - w.body.getX(), z - w.body.getZ()) < 0.01;
            if (still && up >= 1) yaw = (float) Math.toDegrees(Math.atan2(-(q[0] - x), q[1] - z));             // they look at the middle
            w.y += Mth.clamp(Troupe.floor(level, pos, x, z, w.y) - w.y, -0.2, 0.2);
            w.body.setPos(x, w.y, z);
            if (w.actor != null) {
                Townsman t = w.actor.body;
                t.turn(yaw);
                t.lookTo(yaw + Mth.sin((age + t.getId() * 31) * 0.03f) * 25);
                Pose want = !still ? Pose.STAND : stands && since % 200 < 120 ? Pose.WAVE : Pose.STAND;
                if (t.pose() != want) t.pose(want);
            } else {
                w.body.setYRot(yaw);
                ((Mob) w.body).setYBodyRot(yaw);
                w.body.setYHeadRot(yaw);
            }
        }
    }

    // ------------------------------------------------------------------ the end

    private void crown(ServerPlayer p) {
        level.playSound(null, p.blockPosition(), RRSounds.FANFARE.get(), SoundSource.PLAYERS, 1.6f, 1);
        level.playSound(null, p.blockPosition(), RRSounds.ROAR.get(), SoundSource.PLAYERS, 1.2f, 1);
        mood(Mood.ROAR, 300);
        RomeDays.crowned(p, victories.size());
    }

    private void disperse() {
        soldiers.forEach(TriumphShow::free);
        for (Walker w : train) {
            if (w.actor == null) { if (!(w.body instanceof Mob m) || !soldiers.contains(m)) w.body.discard(); continue; }
            w.actor.body.carry(ItemStack.EMPTY, ItemStack.EMPTY);
            w.actor.body.say(Component.empty(), 1);
            Townsman t = troupe.release(w.actor);
            if (!LifeService.adopt(level, t)) t.discard();
        }
        train.clear();
    }

    @Override
    void end() {
        soldiers.forEach(TriumphShow::free);
        train.forEach(w -> { if (!(w.body instanceof Mob m) || !soldiers.contains(m)) w.body.discard(); });
        troupe.clear();
        if (chariot != null) chariot.discard();
        crowds.forEach(Entity::discard);
        super.end();
    }
}
