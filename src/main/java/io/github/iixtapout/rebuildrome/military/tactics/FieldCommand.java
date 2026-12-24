package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The general of an army without a player. While {@link TacticsAI} forms up handfuls of men that happen to stand together, he
 * draws up the whole army when the enemy comes in sight: a line of blocks, archers behind it, a reserve, horse on the wing. The
 * line advances together; once it holds the enemy, the horse goes for his flank, and the reserve goes where a block is breaking.
 * On ground where a line cannot stand (streets, cliffs) he leaves everything to the men on the spot. Numbers: {@link FieldPlan}.
 */
final class FieldCommand {
    private FieldCommand() {}

    private enum Phase { FORM, ADVANCE, CLASH }

    private static final double SIGHT = 50, GATHER = 30;

    private static final class Block {
        final Formation f;
        final int started;
        double off;
        Block(Formation f, double off) { this.f = f; this.off = off; started = f.men.size(); }
    }

    private static final class Battle {
        final String team;
        final CultureDefinition culture;
        final List<Block> line = new ArrayList<>();
        Block reserve;
        /** Squadrons: the first on the freer wing, the second on the other. */
        final List<Block> horse = new ArrayList<>();
        double x, y, z, yaw, half;
        Phase phase = Phase.FORM;
        long since, met, seen;
        int side, shooters;
        Battle(String team, CultureDefinition culture) { this.team = team; this.culture = culture; }
    }

    private static final Map<ServerLevel, List<Battle>> BATTLES = new WeakHashMap<>();
    /** Teams that could not draw up here a moment ago. */
    private static final Map<String, Long> NOT_BEFORE = new HashMap<>();

    static List<Battle> of(ServerLevel level) { return BATTLES.computeIfAbsent(level, k -> new ArrayList<>()); }

    /** True for a block that takes its orders from a general. */
    static boolean leads(ServerLevel level, Formation f) {
        for (Battle b : of(level)) {
            if (b.reserve != null && b.reserve.f == f) return true;
            for (Block k : b.horse) if (k.f == f) return true;
            for (Block k : b.line) if (k.f == f) return true;
        }
        return false;
    }

    static boolean fights(ServerLevel level, String team) { return of(level).stream().anyMatch(b -> b.team.equals(team)); }

    static int[] report(ServerLevel level, String team) {
        for (Battle b : of(level)) if (b.team.equals(team))
            return new int[]{b.line.size(), b.reserve == null ? 0 : b.reserve.f.men.size(), b.shooters, b.horse.stream().mapToInt(k -> k.f.men.size()).sum()};
        return null;
    }

    // ------------------------------------------------------------------ drawing up

    /** @param men all free soldiers of one side, foot and horse */
    static void consider(ServerLevel level, FormationState st, String team, List<Mob> men, long now) {
        if (men.size() < FieldPlan.ARMY || fights(level, team) || NOT_BEFORE.getOrDefault(team, 0L) > now) return;
        Mob seed = men.stream().filter(FormationService::linesman).findFirst().orElse(null);
        if (seed == null) return;
        Vec3 c = seed.position();
        List<Mob> army = List.of();
        for (int k = 0; k < 3; k++) {
            Vec3 at = c;
            army = men.stream().filter(m -> Math.hypot(m.getX() - at.x, m.getZ() - at.z) < GATHER && Math.abs(m.getY() - at.y) < 10).toList();
            if (army.size() < FieldPlan.ARMY) return;
            c = TacticsAI.centre(army);
        }
        List<Mob> foot = new ArrayList<>(army.stream().filter(FormationService::linesman).toList());
        // peoples with few heavy foot put their javelin men into the line, as a block of their own on the wing
        List<Mob> light = foot.size() * 20 >= army.size() * 9 ? List.of() : army.stream().filter(m -> !m.isPassenger() && "skirmisher".equals(UnitOutfitter.type(m))).toList();
        if (light.size() < 5) light = List.of();
        CultureDefinition culture = foot.size() + light.size() < FieldPlan.LINE || foot.size() < 6 ? null : TacticsAI.culture(foot.get(0));
        if (culture == null || culture.tactics().isEmpty()) return;
        List<LivingEntity> foes = foes(level, foot.get(0), c);
        double near = nearest(foes, c.x, c.z);
        if (foes.size() < FieldPlan.LINE || near < 14) return;

        Battle b = new Battle(team, culture);
        Vec3 e = middle(foes);
        b.yaw = Math.toDegrees(Math.atan2(-(e.x - c.x), e.z - c.z));
        Formation eye = new Formation(UUID.randomUUID(), null, Tactic.LOOSE, c.x, c.y, c.z, b.yaw);          // only a pair of axes
        // the reserve: the heaviest, and of those who stand furthest back
        int held = FieldPlan.reserve(foot.size());
        foot.sort(Comparator.comparingInt((Mob m) -> "heavy_infantry".equals(UnitOutfitter.type(m)) ? 0 : 1).thenComparingDouble(m -> FormationService.local(eye, m.getX(), m.getZ())[1]));
        List<Mob> reserve = List.copyOf(foot.subList(0, held)), front = new ArrayList<>(foot.subList(held, foot.size()));
        front.sort(Comparator.comparingDouble(m -> FormationService.local(eye, m.getX(), m.getZ())[0]));
        int[] sizes = FieldPlan.blocks(front.size(), tactic(culture, front) == Tactic.PHALANX);
        List<List<Mob>> blocks = new ArrayList<>();
        for (int i = 0, at = 0; i < sizes.length; at += sizes[i++]) blocks.add(front.subList(at, at + sizes[i]));
        b.side = foes.stream().mapToDouble(x -> FormationService.local(eye, x.getX(), x.getZ())[0]).sum() > 0 ? -1 : 1;      // the horse: on the wing with fewer enemies before it
        if (!light.isEmpty() && tactic(culture, light) != Tactic.LOOSE) blocks.add(b.side < 0 ? blocks.size() : 0, light);
        else light = List.of();
        sizes = blocks.stream().mapToInt(List::size).toArray();
        Tactic[] how = new Tactic[sizes.length];
        double[] wide = new double[sizes.length];
        for (int i = 0; i < sizes.length; i++) {
            how[i] = tactic(culture, blocks.get(i));
            if (how[i] == Tactic.LOOSE) return;
            wide[i] = FormationLayout.width(how[i], FormationLayout.preferredFiles(how[i], sizes[i]));
        }
        double[] off = FieldPlan.stations(wide);
        b.half = off[off.length - 1] + wide[wide.length - 1] / 2;
        double[] mid = at(c.x, c.z, b.yaw, 0, 3);
        b.x = mid[0];
        b.z = mid[1];
        b.y = c.y;
        if (!open(level, b)) { NOT_BEFORE.put(team, now + 240); return; }

        b.since = b.seen = now;
        for (int i = 0; i < sizes.length; i++) b.line.add(new Block(form(level, b, how[i], blocks.get(i), off[i], 0, false), off[i]));
        if (!reserve.isEmpty()) {
            Tactic t = tactic(culture, reserve);
            if (t != Tactic.LOOSE) b.reserve = new Block(form(level, b, t, reserve, 0, -FieldPlan.BEHIND, false), 0);
        }
        List<Mob> horse = army.stream().filter(m -> "cavalry".equals(UnitOutfitter.type(m)) && m.getVehicle() instanceof net.minecraft.world.entity.animal.horse.AbstractHorse).toList();
        if (horse.size() >= Tactic.WEDGE.minMen && culture.tactics().contains(Tactic.WEDGE)) {
            horse.forEach(io.github.iixtapout.rebuildrome.military.cavalry.RiderService::off);
            horse = new ArrayList<>(horse);
            horse.sort(Comparator.comparingDouble(m -> -b.side * FormationService.local(eye, m.getX(), m.getZ())[0]));      // from the main wing over
            int n = FieldPlan.squadrons(horse.size());
            for (int i = 0; i < n; i++) {
                double at = (i % 2 == 0 ? b.side : -b.side) * (b.half + 8 + i / 2 * 7);
                b.horse.add(new Block(form(level, b, Tactic.WEDGE, horse.subList(horse.size() * i / n, horse.size() * (i + 1) / n), at, -3, true), at));
            }
        }
        List<Mob> inLine = light;
        List<Mob> bows = army.stream().filter(m -> !m.isPassenger() && !inLine.contains(m) && ("archer".equals(UnitOutfitter.type(m)) || "skirmisher".equals(UnitOutfitter.type(m)))).toList();
        for (Mob m : bows) {                                             // behind the block they are nearest to
            double r = FormationService.local(eye, m.getX(), m.getZ())[0];
            b.line.stream().min(Comparator.comparingDouble(k -> Math.abs(k.off - r) + k.f.support.size())).ifPresent(k -> k.f.support.add(m.getUUID()));
        }
        b.shooters = bows.size();
        of(level).add(b);
        RebuildRome.LOGGER.info("[Tactics] the general of {} draws up {} men: {} blocks ({}), {} in reserve, {} archers, {} riders", team, army.size(), sizes.length, how[0].id(), reserve.size(), bows.size(), b.horse.isEmpty() ? 0 : horse.size());
    }

    private static Tactic tactic(CultureDefinition culture, List<Mob> men) {
        var known = culture.tactics();
        int n = men.size();
        if (known.contains(Tactic.PHALANX) && n >= Tactic.PHALANX.minMen && FormationService.suited(Tactic.PHALANX, men) * 10 >= n * 7) return Tactic.PHALANX;
        boolean wall = known.contains(Tactic.SHIELDWALL) && FormationService.suited(Tactic.SHIELDWALL, men) >= Math.max(Tactic.SHIELDWALL.minMen, (n + 1) / 2);
        boolean wedge = known.contains(Tactic.WEDGE) && n >= Tactic.WEDGE.minMen;
        if (wedge && culture.personality().aggression() > 0.65) return Tactic.WEDGE;
        return wall ? Tactic.SHIELDWALL : wedge ? Tactic.WEDGE : Tactic.LOOSE;
    }

    private static Formation form(ServerLevel level, Battle b, Tactic t, List<Mob> men, double right, double forward, boolean mounted) {
        double[] p = at(b.x, b.z, b.yaw, right, forward);
        return FormationService.form(level, null, t, men, new Vec3(p[0], b.y, p[1]), b.yaw, mounted);
    }

    /** A line can stand here: no walls, no steps, no water over its whole width. */
    private static boolean open(ServerLevel level, Battle b) {
        for (double f : new double[]{-4, 4, 12}) {
            double last = b.y;
            for (int s = -1; s <= 1; s += 2) {
                double y = b.y;
                for (double r = 0; r <= b.half + 1; r += 1.5) {
                    double[] p = at(b.x, b.z, b.yaw, s * r, f);
                    double g = FormationService.ground(level, p[0], p[1], y);
                    if (Double.isNaN(g) || Math.abs(g - y) > (r == 0 ? 5 : 1.3) || !level.getFluidState(net.minecraft.core.BlockPos.containing(p[0], g + 0.1, p[1])).isEmpty()) return false;
                    y = g;
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ the battle

    static void tick(ServerLevel level, FormationState st, long now) {
        for (Battle b : List.copyOf(of(level))) if (!command(level, st, b, now)) of(level).remove(b);
    }

    /** @return false when there is nothing left to lead */
    private static boolean command(ServerLevel level, FormationState st, Battle b, long now) {
        var alive = st.all();
        b.line.removeIf(k -> !alive.contains(k.f));
        if (b.reserve != null && !alive.contains(b.reserve.f)) b.reserve = null;
        b.horse.removeIf(k -> !alive.contains(k.f));
        if (b.line.isEmpty()) return false;
        Mob scout = scout(level, b);
        if (scout == null) return false;
        double cx = 0, cz = 0;
        for (Block k : b.line) { cx += k.f.x; cz += k.f.z; }
        cx /= b.line.size();
        cz /= b.line.size();
        List<LivingEntity> foes = foes(level, scout, new Vec3(cx, b.y, cz));
        if (foes.isEmpty()) return now - b.seen < 120;                   // the field is ours: TacticsAI lets the men go
        b.seen = now;
        Vec3 e = middle(foes);
        double near = Double.MAX_VALUE;
        for (Block k : b.line) near = Math.min(near, nearest(foes, k.f.x, k.f.z));
        close(level, st, b);
        for (Block k : b.line) if (!k.f.support.isEmpty() && k.f.mode != Formation.Mode.ATTACK) TacticsOrders.placeSupport(level, k.f);      // archers do not run after a wedge into the fray

        if (b.phase == Phase.FORM) {
            double in = b.line.stream().mapToDouble(k -> k.f.cohesion()).average().orElse(1);
            if (in >= 0.75 || now - b.since > 160 || near < 13) { b.phase = Phase.ADVANCE; b.since = now; }
            else return true;
        }
        if (b.phase == Phase.ADVANCE) {
            boolean met = b.line.stream().anyMatch(k -> k.f.inContact()) || near < 8;
            int shooters = (int) foes.stream().filter(FieldCommand::shoots).count();
            if (met) {
                b.phase = Phase.CLASH;
                b.met = now;
                RebuildRome.LOGGER.info("[Tactics] the line of {} is on the enemy", b.team);
            } else if (!FieldPlan.await(b.culture.personality().aggression(), b.shooters, shooters, now - b.since)) advance(level, b, e, near);
            if (!met) return true;
        }
        long fought = now - b.met;
        if (fought > 60) for (Block k : b.line) skirmishers(level, k.f, foes);
        for (Block k : List.copyOf(b.line)) fight(level, st, k.f, foes, now);
        if (b.horse.stream().anyMatch(k -> k.f.mode != Formation.Mode.ATTACK) && FieldPlan.ride(fought, (int) foes.stream().filter(FieldCommand::shoots).count(), foes.size())) {
            for (Block k : b.horse) if (k.f.mode != Formation.Mode.ATTACK) FormationMind.engage(k.f, now, e.x, e.y, e.z, false);
            RebuildRome.LOGGER.info("[Tactics] the riders of {} go for the flank", b.team);
        }
        if (b.reserve != null) {
            Block worst = b.line.stream().min(Comparator.comparingDouble(k -> k.f.men.size() / (double) k.started)).orElseThrow();
            Block flank = b.line.stream().filter(k -> k.f.tactic != Tactic.WEDGE && k.f.flanked()).findFirst().orElse(null);      // a wedge wants to be among them
            boolean turned = flank != null;
            if (turned) worst = flank;
            if (FieldPlan.commit(worst.f.men.size() / (double) worst.started, turned, fought)) {
                RebuildRome.LOGGER.info("[Tactics] the general of {} sends in the reserve", b.team);
                b.reserve.off = worst.off;
                b.line.add(b.reserve);
                b.reserve = null;
            } else if (!b.reserve.f.inContact()) {                       // stays behind the line as it moves
                double[] p = at(cx, cz, b.yaw, 0, -FieldPlan.BEHIND);
                if (Math.hypot(p[0] - b.reserve.f.x, p[1] - b.reserve.f.z) > 4) b.reserve.f.march(p[0], b.y, p[1]);
            }
        }
        return true;
    }

    /** The whole line a few steps on, as fast as its slowest block; it wheels with the enemy as long as he is far. */
    private static void advance(ServerLevel level, Battle b, Vec3 e, double near) {
        double want = Math.toDegrees(Math.atan2(-(e.x - b.x), e.z - b.z)), turn = TacticRules.wrap(want - b.yaw);
        if (Math.abs(turn) > 8 && near > 15) b.yaw = TacticRules.wrap(b.yaw + Math.max(-12, Math.min(12, turn)));
        boolean together = b.line.stream().allMatch(k -> {
            double[] p = at(b.x, b.z, b.yaw, k.off, 0);
            return Math.hypot(p[0] - k.f.x, p[1] - k.f.z) < 4.5 && k.f.cohesion() >= 0.45;
        });
        if (together) {
            double[] p = at(b.x, b.z, b.yaw, 0, Math.min(4, Math.max(1, near - 5)));
            double g = FormationService.ground(level, p[0], p[1], b.y);
            if (!Double.isNaN(g)) { b.x = p[0]; b.z = p[1]; b.y = g; }
        }
        for (Block k : b.line) station(b, k, 0);
        if (b.reserve != null) station(b, b.reserve, -FieldPlan.BEHIND);
        for (Block k : b.horse) station(b, k, -3);
    }

    private static void station(Battle b, Block k, double forward) {
        double[] p = at(b.x, b.z, b.yaw, k.off, forward);
        if (Math.hypot(p[0] - k.f.x, p[1] - k.f.z) > 0.6) k.f.march(p[0], b.y, p[1]);
        k.f.wantYaw = b.yaw;
    }

    /** One block at the enemy: wedges are let loose, walls and phalanxes push on until shield meets shield. */
    private static void fight(ServerLevel level, FormationState st, Formation f, List<LivingEntity> foes, long now) {
        if (f.mode == Formation.Mode.ATTACK) return;                     // the leader in the ranks decides
        LivingEntity near = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity x : foes) {
            double d = x.distanceToSqr(f.x, f.y, f.z);
            if (d < best) { best = d; near = x; }
        }
        if (near == null) return;
        f.lastEnemy = now;
        if (f.tactic == Tactic.WEDGE) { FormationMind.engage(f, now, near.getX(), near.getY(), near.getZ(), false); return; }
        if (f.flanked >= 45 && f.tactic == Tactic.PHALANX) {             // long spears cannot turn round: every man for himself
            RebuildRome.LOGGER.info("[Tactics] a phalanx of {} is outflanked and breaks ranks", f.men.size());
            for (UUID u : List.copyOf(f.men)) if (level.getEntity(u) instanceof Mob m) {
                st.removeMan(f, u);
                FormationService.release(m);
                Integrations.units().setAggressive(m);
                foes.stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(m))).ifPresent(m::setTarget);
            }
            st.remove(f);
            return;
        }
        if (f.flanked >= 45 && f.retreats == 0 && f.cohesion() > 0.4) {
            List<Mob> men = new ArrayList<>();
            for (UUID u : f.men) if (level.getEntity(u) instanceof Mob m && m.isAlive()) men.add(m);
            if (!men.isEmpty()) FormationMind.cutOut(level, f, men, now);
            return;
        }
        if (f.inContact()) f.hold();
        else if (f.cohesion() >= 0.5 && Math.sqrt(best) > 2.5) f.march(near.getX(), near.getY(), near.getZ());
    }

    /** Javelin men have thrown what they had: they draw their swords and go in beside the line. Archers go on shooting over it. */
    private static void skirmishers(ServerLevel level, Formation f, List<LivingEntity> foes) {
        for (UUID u : List.copyOf(f.support)) {
            if (!(level.getEntity(u) instanceof Mob m) || !m.isAlive()) { f.support.remove(u); continue; }
            if (!"skirmisher".equals(UnitOutfitter.type(m))) continue;
            f.support.remove(u);
            Integrations.units().holdPosition(m, m.blockPosition());
            Integrations.units().setAggressive(m);
            foes.stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(m))).ifPresent(m::setTarget);
        }
    }

    /** What is left of a broken block joins its neighbour. */
    private static void close(ServerLevel level, FormationState st, Battle b) {
        for (Block k : List.copyOf(b.line)) {
            if (k.f.men.size() >= 4 || b.line.size() < 2) continue;
            Block to = b.line.stream().filter(o -> o != k && o.f.men.size() >= 4).min(Comparator.comparingDouble(o -> Math.hypot(o.f.x - k.f.x, o.f.z - k.f.z))).orElse(null);
            if (to == null || Math.hypot(to.f.x - k.f.x, to.f.z - k.f.z) > 24) continue;
            for (UUID u : List.copyOf(k.f.men)) if (level.getEntity(u) instanceof Mob m && m.isAlive()) {
                st.removeMan(k.f, u);
                st.addMan(to.f, u);
            }
            to.f.support.addAll(k.f.support);
            to.f.dirtyLayout = true;
            st.remove(k.f);
            b.line.remove(k);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static double[] at(double x, double z, double yaw, double right, double forward) {
        return FormationLayout.world(new FormationLayout.Slot(right, forward, 0, 0, Stance.NONE), x, z, yaw);
    }

    private static Mob scout(ServerLevel level, Battle b) {
        for (Block k : b.line) for (UUID u : k.f.men) if (level.getEntity(u) instanceof Mob m && m.isAlive()) return m;
        return null;
    }

    private static boolean shoots(LivingEntity x) {
        String t = UnitOutfitter.type(x);
        return "archer".equals(t) || "horse_archer".equals(t) || "skirmisher".equals(t);
    }

    private static List<LivingEntity> foes(ServerLevel level, Mob scout, Vec3 c) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(SIGHT, 14, SIGHT),
                x -> x.isAlive() && (x instanceof Mob || x instanceof Player) && Math.hypot(x.getX() - c.x, x.getZ() - c.z) < SIGHT && FormationService.hostile(scout, x));
    }

    private static double nearest(List<LivingEntity> foes, double x, double z) {
        double d = Double.MAX_VALUE;
        for (LivingEntity e : foes) d = Math.min(d, Math.hypot(e.getX() - x, e.getZ() - z));
        return d;
    }

    private static Vec3 middle(List<LivingEntity> foes) {
        double x = 0, y = 0, z = 0;
        for (LivingEntity e : foes) { x += e.getX(); y += e.getY(); z += e.getZ(); }
        return new Vec3(x / foes.size(), y / foes.size(), z / foes.size());
    }
}
