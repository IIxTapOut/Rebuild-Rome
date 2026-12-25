package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The commander of soldiers without a player: when an enemy comes in sight, nearby men of one faction form up in a
 * tactic their people knows ({@link TacticChooser}), advance or hold, and break the formation when the fight is over
 * or a charge is better.
 */
public final class TacticsAI {
    private static final int CHECK = 20;
    private static final double SIGHT = 32, GATHER = 14;
    /** Men that just left a formation fight freely for a while, or they would form up and break up all the time. */
    private static final String FREE_UNTIL = "rebuildrome_free_until";

    /** Balance tests switch the commander off to compare the same fight without tactics. */
    public static boolean enabled = true;
    /** … or lets only one side have one. */
    public static String onlyTeam;

    private static boolean commanded(Mob m) { return m.getTeam() != null && (onlyTeam == null || onlyTeam.equals(m.getTeam().getName())); }

    private TacticsAI() {}

    /** Drawn-up army of a side: blocks in the line, men in reserve, archers, riders; null without a general. */
    public static int[] army(ServerLevel level, String team) { return FieldCommand.report(level, team); }

    static void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (now % CHECK != 7 || !enabled) return;
        FormationState st = FormationState.get(level);
        FieldCommand.tick(level, st, now);
        for (Formation f : st.all()) if (f.owner == null && !FieldCommand.leads(level, f)) command(level, st, f, now);
        armies(level, st, now);

        Map<String, List<Mob>> byTeam = new HashMap<>();
        for (Mob m : level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.isAlive()
                && m.getPersistentData().contains(UnitOutfitter.UNIT_KEY) && commanded(m)
                && FormationService.linesman(m) && st.of(m.getUUID()) == null
                && io.github.iixtapout.rebuildrome.military.ai.GoalSwap.active(m) == null       // e.g. in a marching column
                && !io.github.iixtapout.rebuildrome.integration.Integrations.units().owned(m)
                && m.getPersistentData().getLong(FREE_UNTIL) < now)) {
            byTeam.computeIfAbsent(m.getTeam().getName(), k -> new ArrayList<>()).add(m);
        }
        squadrons(level, st, now);
        for (var side : byTeam.entrySet()) {
            List<Mob> team = side.getValue();
            // in a great battle handfuls do not form up on their own: they fight on beside the line
            int least = FieldCommand.fights(level, side.getKey()) ? 9 : Tactic.SHIELDWALL.minMen;
            while (team.size() >= least) {
                Mob seed = team.get(0);
                List<Mob> troop = new ArrayList<>();
                for (Mob m : team) if (m.distanceToSqr(seed) < GATHER * GATHER && Math.abs(m.getY() - seed.getY()) < 6) troop.add(m);
                team.removeAll(troop);
                if (troop.size() >= least) muster(level, troop);
            }
        }
    }

    /** Sides with enough free men on the field get a general ({@link FieldCommand}). */
    private static void armies(ServerLevel level, FormationState st, long now) {
        Map<String, List<Mob>> byTeam = new HashMap<>();
        for (Mob m : level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.isAlive() && commanded(m)
                && m.getPersistentData().contains(UnitOutfitter.UNIT_KEY) && st.of(m.getUUID()) == null
                && !io.github.iixtapout.rebuildrome.integration.Integrations.units().owned(m)
                && m.getPersistentData().getLong(FREE_UNTIL) < now)) {
            var busy = io.github.iixtapout.rebuildrome.military.ai.GoalSwap.active(m);
            if (busy == null || busy instanceof io.github.iixtapout.rebuildrome.military.cavalry.RiderGoal) byTeam.computeIfAbsent(m.getTeam().getName(), k -> new ArrayList<>()).add(m);
        }
        byTeam.forEach((team, men) -> FieldCommand.consider(level, st, team, men, now));
    }

    /** Riders of one side who see the enemy from afar close up to a wedge, if their people knows how. */
    private static void squadrons(ServerLevel level, FormationState st, long now) {
        Map<String, List<Mob>> byTeam = new HashMap<>();
        for (Mob m : level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.isAlive() && commanded(m) && "cavalry".equals(UnitOutfitter.type(m))
                && m.getVehicle() instanceof net.minecraft.world.entity.animal.horse.AbstractHorse && st.of(m.getUUID()) == null
                && !io.github.iixtapout.rebuildrome.integration.Integrations.units().owned(m) && m.getPersistentData().getLong(FREE_UNTIL) < now)) {
            var busy = io.github.iixtapout.rebuildrome.military.ai.GoalSwap.active(m);
            if (busy == null || busy instanceof io.github.iixtapout.rebuildrome.military.cavalry.RiderGoal) byTeam.computeIfAbsent(m.getTeam().getName(), k -> new ArrayList<>()).add(m);
        }
        for (List<Mob> team : byTeam.values()) {
            Mob seed = team.get(0);
            List<Mob> troop = team.stream().filter(m -> m.distanceToSqr(seed) < GATHER * GATHER && Math.abs(m.getY() - seed.getY()) < 6).toList();
            CultureDefinition culture = troop.size() < Tactic.WEDGE.minMen ? null : culture(seed);
            if (culture == null || !culture.tactics().contains(Tactic.WEDGE)) continue;
            Vec3 c = centre(troop);
            Enemy e = enemy(level, seed, c);
            if (e.near == null || e.distance < 13) continue;
            troop.forEach(io.github.iixtapout.rebuildrome.military.cavalry.RiderService::off);
            double yaw = Math.toDegrees(Math.atan2(-(e.x - c.x), e.z - c.z));
            Formation f = FormationService.form(level, null, Tactic.WEDGE, troop, c, yaw, true);
            FormationMind.engage(f, now, c.x, c.y, c.z, false);
            RebuildRome.LOGGER.info("[Tactics] {} riders of {} form a wedge", troop.size(), seed.getTeam().getName());
        }
    }

    private static void muster(ServerLevel level, List<Mob> troop) {
        Vec3 c = centre(troop);
        Enemy e = enemy(level, troop.get(0), c);
        if (e.near == null) return;
        CultureDefinition culture = culture(troop.get(0));
        if (culture == null || culture.tactics().isEmpty()) return;
        Tactic t = TacticChooser.choose(culture.tactics(), situation(troop, e, culture), Tactic.LOOSE);
        if (t == Tactic.LOOSE || e.distance < 5) return;               // too late to form up
        double yaw = Math.toDegrees(Math.atan2(-(e.x - c.x), e.z - c.z)), r = Math.toRadians(yaw);
        Formation f = FormationService.form(level, null, t, troop, new Vec3(c.x - Math.sin(r) * 1.5, c.y, c.z + Math.cos(r) * 1.5), yaw);
        RebuildRome.LOGGER.info("[Tactics] {} men of {} form a {} ({} enemies, nearest {})", troop.size(),
                troop.get(0).getTeam().getName(), t.id(), e.missiles + e.melee + e.riders, (int) e.distance);
        f.lastContact = level.getGameTime();
        if (t == Tactic.WEDGE) FormationMind.engage(f, level.getGameTime(), c.x, c.y, c.z, false);
    }

    private static void command(ServerLevel level, FormationState st, Formation f, long now) {
        List<Mob> men = new ArrayList<>();
        for (UUID u : f.men) if (level.getEntity(u) instanceof Mob m && m.isAlive()) men.add(m);
        if (men.isEmpty()) return;
        Vec3 c = new Vec3(f.x, f.y, f.z);
        Enemy e = enemy(level, men.get(0), c);
        if (e.near == null) {
            if (f.mode != Formation.Mode.ATTACK) f.hold();
            if (now - f.lastEnemy > 160) free(level, f, men, now, 0);
            return;
        }
        f.lastEnemy = now;
        if (f.mode == Formation.Mode.ATTACK) {                         // the leader in the ranks decides; a beaten enemy is hunted down one by one
            int foes = e.missiles + e.melee + e.riders;
            if (!f.mounted && foes * 3 <= men.size() && f.act != BattleMind.Act.RETREAT || men.size() < 3) free(level, f, men, now, 260);
            return;
        }
        if (f.flanked >= 45) {                                         // surrounded: out of here once, after that every man for himself
            // a phalanx cannot cut its way out: too slow, and its spears point the wrong way. Spears down, swords out
            if (f.retreats == 0 && f.cohesion() > 0.4 && f.tactic != Tactic.PHALANX) { FormationMind.cutOut(level, f, men, now); return; }
            RebuildRome.LOGGER.info("[Tactics] {} are outflanked and break ranks", men.get(0).getTeam().getName());
            free(level, f, men, now, 260);
            return;
        }
        CultureDefinition culture = culture(men.get(0));
        if (culture == null) { free(level, f, men, now, 0); return; }
        Tactic t = TacticChooser.choose(culture.tactics(), situation(men, e, culture), f.tactic);
        if (t != f.tactic && now - f.created > 60) {
            if (t == Tactic.LOOSE) { free(level, f, men, now, 200); return; }
            RebuildRome.LOGGER.info("[Tactics] {} change from {} to {}", men.get(0).getTeam().getName(), f.tactic.id(), t.id());
            f.tactic = t;
            f.created = now;
            f.dirtyLayout = true;
        }
        if (f.contact) { f.hold(); return; }
        boolean ready = f.cohesion() >= 0.8;
        boolean stale = now - f.lastContact > 200;                     // nobody comes: go and get them
        switch (f.tactic) {
            case TESTUDO -> { if (ready) f.march(e.shotX, e.near.getY(), e.shotZ); }
            case PHALANX -> { if (ready && (e.distance > 9 || stale)) f.march(e.x, e.near.getY(), e.z); else if (!ready) f.hold(); }
            default -> { if (ready && stale) f.march(e.x, e.near.getY(), e.z); }
        }
    }

    private static void free(ServerLevel level, Formation f, List<Mob> men, long now, int ticks) {
        FormationService.dissolve(level, f);
        for (Mob m : men) m.getPersistentData().putLong(FREE_UNTIL, now + ticks);
    }

    // ------------------------------------------------------------------ reconnaissance

    private static final class Enemy {
        int missiles, melee, riders;
        LivingEntity near;
        double distance = Double.MAX_VALUE, x, z, shotX, shotZ;
    }

    private static Enemy enemy(ServerLevel level, Mob scout, Vec3 at) {
        Enemy e = new Enemy();
        int n = 0;
        for (LivingEntity x : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SIGHT, 12, SIGHT), LivingEntity::isAlive)) {
            if (!(x instanceof Mob) && !(x instanceof Player)) continue;
            if (!FormationService.hostile(scout, x)) continue;
            double d = Math.hypot(x.getX() - at.x, x.getZ() - at.z);
            if (d > SIGHT) continue;
            String type = UnitOutfitter.type(x);
            boolean shoots = "archer".equals(type) || "horse_archer".equals(type) || "skirmisher".equals(type)
                    || (type == null && x.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem);
            if (shoots) {
                e.shotX += x.getX();
                e.shotZ += x.getZ();
                e.missiles++;
            } else if ("cavalry".equals(type) || x.isPassenger()) e.riders++;
            else e.melee++;
            e.x += x.getX();
            e.z += x.getZ();
            n++;
            if (d < e.distance) { e.distance = d; e.near = x; }
        }
        if (n > 0) { e.x /= n; e.z /= n; }
        if (e.missiles > 0) { e.shotX /= e.missiles; e.shotZ /= e.missiles; }
        else { e.shotX = e.x; e.shotZ = e.z; }
        return e;
    }

    private static TacticChooser.Situation situation(List<Mob> men, Enemy e, CultureDefinition culture) {
        // for a people that knows the testudo only men with the scutum count as shield bearers of a testudo
        int shields = FormationService.suited(Tactic.SHIELDWALL, men), spears = FormationService.suited(Tactic.PHALANX, men);
        return new TacticChooser.Situation(men.size(), shields, spears, e.missiles, e.melee, e.riders, e.distance, culture.personality().aggression());
    }

    static CultureDefinition culture(Mob m) {
        String id = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("culture");
        return id.isEmpty() ? null : CultureRegistry.INSTANCE.get(ResourceLocation.parse(id)).orElse(null);
    }

    static Vec3 centre(List<Mob> men) {
        double x = 0, y = 0, z = 0;
        for (Mob m : men) { x += m.getX(); y += m.getY(); z += m.getZ(); }
        return new Vec3(x / men.size(), y / men.size(), z / men.size());
    }
}
