package io.github.iixtapout.rebuildrome.military.patrol;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.life.Crowd;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The patrols of one town while a player is there. In a foreign city they are the men of its garrison who have no post of
 * their own; in the player's city those he has sent out (menu of the legion: „Streife“).
 */
public final class Patrols {
    /** Men in a patrol on foot, and on horseback. */
    private static final int FOOT = 4, RIDERS = 2, EVERY = 100;

    private final Crowd town;
    private final List<Patrol> patrols = new ArrayList<>();
    private int age;

    public Patrols(Crowd town) { this.town = town; }

    /** Who belongs to which patrol, in all towns. */
    private static final Map<Mob, Patrol> OF = new java.util.WeakHashMap<>();

    public void tick() {
        if (age++ % EVERY == 20) muster();
        patrols.removeIf(p -> {
            if (p.tick()) return false;
            List.copyOf(p.men).forEach(Patrols::forget);
            return true;
        });
    }

    public void sleep() {
        for (Patrol p : patrols) { p.men.forEach(OF::remove); p.dismiss(); }
        patrols.clear();
        age = 0;
    }

    /** Looks for men who should be on a round and are not. */
    private void muster() {
        ServerLevel level = town.level();
        BlockPos mid = town.place().middle(town.players().isEmpty() ? 70 : (int) town.players().getFirst().getY());
        AABB all = new AABB(mid).inflate(town.place().w() / 2.0, 60, town.place().d() / 2.0);
        List<Mob> foot = new ArrayList<>(), riders = new ArrayList<>();
        java.util.UUID settlement = town.place().settlement();
        Map<Long, Integer> posts = new HashMap<>();
        List<Mob> here = new ArrayList<>(level.getEntitiesOfClass(Mob.class, all, m -> m.isAlive() && m.getPersistentData().contains(Duty.KEY)));
        here.sort(Comparator.comparing(net.minecraft.world.entity.Entity::getUUID));
        Set<Patrol> thin = new HashSet<>();
        for (Mob m : here) {
            boolean rider = m.getVehicle() instanceof Mob;
            boolean sent = Duty.kind(m).equals(Duty.STREETS);
            if (!sent && (settlement == null || !m.getPersistentData().getCompound(Garrison.GARRISON_KEY).getString("s").equals(settlement.toString()))) continue;
            if (String.valueOf(UnitOutfitter.type(m)).equals("elephant")) continue;
            if (!sent) {                                                 // the first at a post stays there
                if (Duty.kind(m).equals("patrol")) { if (!rider && posts.merge(-1L, 1, Integer::sum) <= 2) continue; }
                else if (posts.merge(Duty.post(m).asLong(), 1, Integer::sum) == 1) continue;
            }
            if (sent && Integrations.units().following(m)) { leave(m); Integrations.units().followOwner(m); continue; }                    // called by other means
            if (OF.containsKey(m)) { Patrol p = OF.get(m); if (p.men.contains(m)) { if (p.men.size() < 2) thin.add(p); continue; } OF.remove(m); }
            if (FormationService.of(m) != null || Integrations.units().inCombat(m) || !level.isPositionEntityTicking(m.blockPosition())) continue;
            (rider ? riders : foot).add(m);
        }
        for (Patrol p : thin) if (p.state() != Patrol.State.FIGHT) {     // the last of a patrol joins another one
            (p.mounted ? riders : foot).addAll(p.men);
            p.men.forEach(OF::remove);
            p.dismiss();
        }
        form(foot, FOOT, false);
        form(riders, RIDERS, true);
    }

    private void form(List<Mob> men, int size, boolean mounted) {
        while (!men.isEmpty()) {
            Mob first = men.stream().max(Comparator.comparingInt(Patrols::rank)).orElseThrow();
            List<Mob> squad = new ArrayList<>(men.stream().sorted(Comparator.comparingDouble(m -> m == first ? -1 : m.distanceToSqr(first))).limit(men.size() <= size + 1 ? size + 1 : size).toList());
            men.removeAll(squad);
            squad.removeIf(m -> m.distanceTo(first) > 40);               // he comes along when he is nearer
            if (squad.size() < 2 && squad.getFirst().getPersistentData().contains(Garrison.GARRISON_KEY)) continue;
            Patrol p = new Patrol(town, squad, mounted);
            squad.forEach(m -> OF.put(m, p));
            patrols.add(p);
        }
    }

    private static int rank(Mob m) { return m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getBoolean("officer") ? 2 : 1; }

    public static boolean on(Mob m) { return OF.containsKey(m); }

    static void forget(Mob m) {
        OF.remove(m);
        if (March.is(m)) March.free(m);
    }

    /** He gets other orders. */
    public static void leave(Mob m) {
        Patrol p = OF.remove(m);
        if (p != null) p.men.remove(m);
        if (March.is(m)) March.free(m);
        if (Duty.kind(m).equals(Duty.STREETS)) Duty.end(m);
    }

    /** Those who are led cannot step aside: a branch or a corner does them no harm. */
    public static void onDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) && event.getEntity() instanceof Mob m && !m.level().isClientSide && March.is(m)) event.setCanceled(true);
    }

    /** Whoever is struck does not go on walking in step. */
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Mob m) || m.level().isClientSide || !March.is(m) || event.getSource().getEntity() == null) return;
        Patrol p = OF.get(m);
        if (p != null) p.fight(event.getSource().getEntity() instanceof LivingEntity e && FormationService.hostile(m, e) ? e : event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player pl && !Integrations.units().isOwnedBy(m, pl.getUUID()) ? pl : null);
    }

    /** For the console and tests: patrols, men, blocks walked. */
    public String report() {
        return patrols.size() + " patrols, " + patrols.stream().mapToInt(p -> p.men.size()).sum() + " men, " + (int) patrols.stream().mapToDouble(p -> p.walked).sum() + " blocks, "
                + patrols.stream().map(p -> String.valueOf(p.state())).collect(java.util.stream.Collectors.groupingBy(s -> s, java.util.TreeMap::new, java.util.stream.Collectors.counting()));
    }

    public int count() { return patrols.size(); }
    public double walked() { return patrols.stream().mapToDouble(p -> p.walked).sum(); }
    /** Those who walk in step at the moment. */
    public List<Mob> marching() { return men().stream().filter(March::is).toList(); }
    public List<Mob> men() { return patrols.stream().flatMap(p -> p.men.stream()).toList(); }
}
