package io.github.iixtapout.rebuildrome.military.combat;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * The fighting side of unit types: the (mild) rock-paper-scissors bonus and the special abilities of elite units and
 * officers. Abilities are set per unit role in the culture JSON ({@code ability}, {@code ammo}):
 * <ul>
 *   <li>pilum / javelin – throws at enemies 5–18 blocks away until they are in melee range; refills out of combat</li>
 *   <li>rage – below half health: strength and speed (Gallic soldurii, Germanic berserkers: stronger)</li>
 *   <li>shieldwall – a quarter less damage from the front (Spartiates)</li>
 *   <li>rally – centurion: allies around him get resistance</li>
 *   <li>eagle – aquilifer: allies around him get strength; when he falls they lose heart</li>
 *   <li>sunder – rhomphaia/falx: +15 % against shield bearers, a blocking player's shield is knocked aside</li>
 *   <li>charge – heavy riders: speed burst for the horse and strength when an enemy is 5–16 blocks ahead</li>
 * </ul>
 */
public final class UnitAbilities {
    private UnitAbilities() {}

    private static final int CHECK = 10;

    // ------------------------------------------------------------------ damage

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        Entity src = event.getSource().getEntity();
        if (!(src instanceof LivingEntity attacker) || attacker == target) return;
        String at = io.github.iixtapout.rebuildrome.military.elephant.WarElephants.type(attacker, UnitOutfitter.type(attacker)), tt = io.github.iixtapout.rebuildrome.military.elephant.WarElephants.type(target, UnitOutfitter.type(target));
        boolean melee = event.getSource().getDirectEntity() == attacker;
        boolean spear = melee && isSpear(attacker.getMainHandItem());
        double m = CounterRules.multiplier(at, tt, spear, target.isPassenger() || io.github.iixtapout.rebuildrome.military.elephant.WarElephants.is(target));
        m = FormationCombat.counter(m, attacker, target);
        double wall = "shieldwall".equals(ability(target)) ? CounterRules.shieldwall(angleTo(target, attacker)) : 1.0;
        Entity direct = event.getSource().getDirectEntity();
        if (!melee && direct instanceof net.minecraft.world.entity.projectile.Projectile && FormationCombat.stopsMissile(target, attacker, direct)) {
            event.setCanceled(true);                                    // the arrow glances off the shields
            return;
        }
        if (melee) {
            double taken = FormationCombat.meleeTaken(target, attacker, "sunder".equals(ability(attacker)));
            m *= (taken > 1 ? taken * wall : Math.min(wall, taken)) * FormationCombat.meleeDealt(attacker, target);   // the open side of a block stays open
        }
        else m *= wall;
        if (melee && "sunder".equals(ability(attacker))) {
            // rhomphaia/falx: the curved blade reaches round the shield
            if (target.isBlocking() || target.getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem) m *= 1.15;
            if (target instanceof net.minecraft.world.entity.player.Player pl && pl.isBlocking())
                pl.getCooldowns().addCooldown(pl.getUseItem().getItem(), 60);
        }
        if (melee) m *= io.github.iixtapout.rebuildrome.military.cavalry.RiderService.chargeFactor(attacker);
        if (m != 1.0) event.setAmount((float) (event.getAmount() * m));
    }

    private static boolean isSpear(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("spear") || path.contains("doru") || path.contains("sarissa") || path.contains("pike")
                || path.contains("lance") || path.contains("halberd");
    }

    /** Angle (degrees) between where {@code e} looks and the direction of {@code other}. */
    private static double angleTo(LivingEntity e, Entity other) {
        double dx = other.getX() - e.getX(), dz = other.getZ() - e.getZ();
        double toOther = Math.toDegrees(Math.atan2(-dx, dz));
        double d = net.minecraft.util.Mth.wrapDegrees(toOther - e.getYHeadRot());
        return d;
    }

    // ------------------------------------------------------------------ abilities

    static String ability(Entity e) {
        CompoundTag t = e.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        return t.contains("ability") ? t.getString("ability") : null;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long now = level.getGameTime();
            if (now % CHECK != 0) continue;
            List<? extends Mob> units = level.getEntities(EntityTypeTest.forClass(Mob.class),
                    m -> m.isAlive() && m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).contains("ability"));
            for (Mob m : units) act(level, m, now);
        }
    }

    private static void act(ServerLevel level, Mob m, long now) {
        CompoundTag t = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        String ability = t.getString("ability");
        switch (ability) {
            case "pilum", "javelin" -> throwAt(level, m, t, now, ability.equals("pilum"));
            case "rage" -> {
                boolean elite = t.getBoolean("elite");
                if (m.getHealth() < m.getMaxHealth() * CounterRules.rageBelow(elite) && m.getTarget() != null) {
                    m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, elite ? 1 : 0, true, true));
                    if (elite) m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, true, true));
                }
            }
            case "rally" -> aura(level, m, 12, CENTURY, a -> a.getHealth() < a.getMaxHealth() * RALLIED, new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0, true, false));
            case "eagle" -> aura(level, m, 16, EAGLE, a -> true, new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 0, true, false));
            case "charge" -> charge(level, m, t, now);
            default -> { }
        }
    }

    /** Pila/javelins: thrown while the enemy is still out of melee reach; one every 2.5 s; refilled out of combat. */
    private static void throwAt(ServerLevel level, Mob m, CompoundTag t, long now, boolean pilum) {
        int ammo = t.getInt("ammo"), max = t.getInt("maxAmmo");
        LivingEntity target = m.getTarget();
        if (target == null || !target.isAlive()) {
            if (ammo < max && now - t.getLong("lastThrow") > 400) { t.putInt("ammo", ammo + 1); t.putLong("lastThrow", now); }
            return;
        }
        double dist = m.distanceTo(target);
        var formation = io.github.iixtapout.rebuildrome.military.tactics.FormationService.of(m);
        if (formation != null && formation.tactic != io.github.iixtapout.rebuildrome.military.tactics.Tactic.SHIELDWALL) return; // no room to throw
        if (ammo <= 0 || dist < 5 || dist > 18 || now < t.getLong("cooldown") || !m.hasLineOfSight(target)) return;
        m.lookAt(target, 30, 30);
        ItemStack stack = new ItemStack(pilum ? RRRegistries.PILUM.get() : RRRegistries.JAVELIN.get());
        PilumEntity p = new PilumEntity(level, m, stack);
        double dx = target.getX() - m.getX(), dz = target.getZ() - m.getZ();
        double dy = target.getY(0.5) - p.getY();
        p.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.12, dz, 1.6f, 6f);
        p.setBaseDamage(pilum ? 4.5 : 3.2);
        p.pickup = AbstractArrow.Pickup.DISALLOWED;
        level.addFreshEntity(p);
        m.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, m, net.minecraft.sounds.SoundEvents.TRIDENT_THROW.value(), net.minecraft.sounds.SoundSource.HOSTILE, 0.8f, pilum ? 0.8f : 1.1f);
        t.putInt("ammo", ammo - 1);
        t.putLong("cooldown", now + 50);
        t.putLong("lastThrow", now);
    }

    /** Heavy riders (Scythian cataphracts): a burst of speed for the horse when an enemy is 5–16 blocks ahead. */
    private static void charge(ServerLevel level, Mob m, CompoundTag t, long now) {
        LivingEntity target = m.getTarget();
        if (target == null || !target.isAlive() || now < t.getLong("cooldown")) return;
        double dist = m.distanceTo(target);
        if (dist < 5 || dist > 16) return;
        LivingEntity mount = m.getVehicle() instanceof LivingEntity v ? v : m;
        mount.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 2, true, false));
        m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 45, 0, true, false));          // for the first blows only
        level.playSound(null, m, net.minecraft.sounds.SoundEvents.HORSE_GALLOP, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.9f);
        t.putLong("cooldown", now + 240);
    }

    /** So many men an officer can lead: the nearest. Without a limit one voice carries a whole legion, and great battles tip over. */
    private static final int CENTURY = 7, EAGLE = 14;
    /** The centurion steadies those who falter: men with less than this share of their health. */
    private static final float RALLIED = 0.6f;

    private static void aura(ServerLevel level, Mob leader, double radius, int men, java.util.function.Predicate<Mob> needs, MobEffectInstance effect) {
        List<Mob> near = level.getEntitiesOfClass(Mob.class, leader.getBoundingBox().inflate(radius),
                a -> a != leader && a.isAlive() && a.getPersistentData().contains(UnitOutfitter.UNIT_KEY) && allied(leader, a) && needs.test(a));
        if (near.size() > men) near.sort(java.util.Comparator.comparingDouble(a -> a.distanceToSqr(leader)));
        for (Mob ally : near.subList(0, Math.min(men, near.size()))) ally.addEffect(new MobEffectInstance(effect));
    }

    static boolean allied(Mob a, Mob b) {
        if (a.isAlliedTo(b)) return true;
        if (a.getTeam() != null && a.getTeam() == b.getTeam()) return true;
        java.util.UUID owner = io.github.iixtapout.rebuildrome.integration.Integrations.units().owner(a);
        return owner != null && owner.equals(io.github.iixtapout.rebuildrome.integration.Integrations.units().owner(b));
    }

    /** The eagle bearer fell: the soldiers around him lose heart. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob m) || !"eagle".equals(ability(m)) || !(m.level() instanceof ServerLevel level)) return;
        for (Mob ally : level.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(16),
                a -> a != m && a.isAlive() && a.getPersistentData().contains(UnitOutfitter.UNIT_KEY) && allied(m, a))) {
            ally.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 300, 0));
        }
    }
}
