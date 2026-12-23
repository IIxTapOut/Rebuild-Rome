package io.github.iixtapout.rebuildrome.military.elephant;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.hunt.BeastKind;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.cavalry.RiderRules;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * War elephants: an elephant of the Naturalist mod with a tower and a soldier in it. The animal tramples and strikes, the man
 * throws javelins. Horses shy at it, fire and heavy wounds make it bolt through friend and foe, and whoever catches one that
 * has lost its mahout may keep it. Without Naturalist the man fights on foot.
 */
public final class WarElephants {
    private WarElephants() {}

    /** On the animal: {alone, bolted, panic (until), away (course)}. */
    public static final String KEY = "rebuildrome_war_elephant";
    public static final String ROLE = "elephant";
    /** Base speed while a soldier rides it; riderless animals move by the ordinary rules and need a normal one. */
    static final double SPEED = 0.45, SPEED_ALONE = 0.2, SPEED_PLAYER = 0.36;
    private static final double LEASH_OWN = 30, LEASH_AI = 48;
    private static final int CHECK = 5, GONE = 6000, CALM = 200;
    private static final String REST = "rebuildrome_elephant_rest";
    private static final ResourceLocation BEAST = ResourceLocation.fromNamespaceAndPath("naturalist", "elephant");

    /** Loaded war elephants of each level, so that horses need not look for them everywhere. */
    private static final java.util.Map<ServerLevel, List<Mob>> LOADED = new java.util.WeakHashMap<>();

    // ------------------------------------------------------------------ queries

    public static boolean is(Entity e) { return e != null && e.getPersistentData().contains(KEY); }

    public static boolean riding(Entity e) { return e != null && is(e.getVehicle()); }

    /** Type for the counter system: the animal and the man on it count as elephant, the man on foot as infantry. */
    public static String type(Entity e, String type) {
        if (is(e) || riding(e)) return ROLE;
        return ROLE.equals(type) ? "infantry" : type;
    }

    static boolean panicking(Mob beast) { return data(beast).getLong("panic") > beast.level().getGameTime(); }

    static double away(Mob beast) { return data(beast).getDouble("away"); }

    static void turnAway(Mob beast, double yaw) { data(beast).putDouble("away", RiderRules.wrap(yaw)); }

    private static CompoundTag data(Mob beast) { return beast.getPersistentData().getCompound(KEY); }

    /** For tests: {blows with the trunk, men run over}. */
    public static int[] report(Mob beast) {
        return GoalSwap.active(beast) instanceof ElephantGoal g ? new int[]{g.blows, g.crushed} : new int[2];
    }

    /** The enemy war elephant that makes this rider's horse shy, or null. */
    public static Mob frightens(Mob rider) {
        List<Mob> all = rider.level() instanceof ServerLevel level ? LOADED.get(level) : null;
        if (all == null || all.isEmpty()) return null;
        for (Mob b : all)
            if (b.isAlive() && b.distanceToSqr(rider) < ElephantRules.SHY * ElephantRules.SHY && b.getFirstPassenger() instanceof Player p) {
                if (FormationService.hostile(rider, p)) return b;
            } else if (b.isAlive() && b.distanceToSqr(rider) < ElephantRules.SHY * ElephantRules.SHY && is(b) && (b.getTeam() == null || b.getTeam() != rider.getTeam())
                    && !(b.getFirstPassenger() instanceof Mob m && Integrations.units().owner(m) != null && Integrations.units().owner(m).equals(Integrations.units().owner(rider)))) return b;
        return null;
    }

    static LivingEntity nearestEnemy(Mob rider, Mob beast, double range) {
        LivingEntity best = null;
        double bd = range * range;
        for (LivingEntity e : beast.level().getEntitiesOfClass(LivingEntity.class, beast.getBoundingBox().inflate(range, 5, range),
                e -> e != beast && e != rider && e.isAlive() && !riding(e) && FormationService.hostile(rider, e))) {
            double d = e.distanceToSqr(beast);
            if (d < bd && beast.getSensing().hasLineOfSight(e)) { bd = d; best = e; }
        }
        return best;
    }

    static boolean mountOfEnemy(Mob rider, LivingEntity e) {
        return e.getFirstPassenger() instanceof LivingEntity on && FormationService.hostile(rider, on);
    }

    // ------------------------------------------------------------------ putting one together

    /** An elephant with tower for this soldier; null if there is no such animal (he fights on foot then). */
    public static Mob mount(ServerLevel level, Mob rider) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(BEAST).orElse(null);
        if (type == null || !(type.spawn(level, rider.blockPosition(), MobSpawnType.STRUCTURE) instanceof Mob beast)) return null;
        BeastKind.dress(beast, "{Age:0,Chested:0b}");
        beast.moveTo(rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), 0);
        base(beast, Attributes.MAX_HEALTH, ElephantRules.HEALTH);
        base(beast, Attributes.ARMOR, ElephantRules.ARMOR);
        base(beast, Attributes.KNOCKBACK_RESISTANCE, 1);
        base(beast, Attributes.FOLLOW_RANGE, 40);
        beast.setHealth(beast.getMaxHealth());
        beast.setPersistenceRequired();
        beast.getPersistentData().put(KEY, new CompoundTag());
        People.set(beast, look(rider));
        rider.startRiding(beast, true);
        keep(level, beast, level.getGameTime());
        return beast;
    }

    private static String look(Mob rider) {
        String culture = rider.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("culture");
        String look = culture.substring(culture.indexOf(':') + 1);
        return People.LOOKS.contains(look) ? look : "carthaginian";
    }

    private static void base(LivingEntity e, net.minecraft.core.Holder<Attribute> a, double v) {
        var i = e.getAttribute(a);
        if (i != null && i.getBaseValue() != v) i.setBaseValue(v);
    }

    // ------------------------------------------------------------------ ticking

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long now = level.getGameTime();
            if (now % CHECK != 1) continue;
            List<Mob> all = new ArrayList<>(level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.isAlive() && is(m)));
            for (Mob beast : all) keep(level, beast, now);
            for (Player p : level.players())                              // a player's own elephant frightens the enemy's horses as well
                if (p.getVehicle() instanceof Mob m && !(m instanceof net.minecraft.world.entity.animal.horse.AbstractHorse) && io.github.iixtapout.rebuildrome.retinue.RetinueService.is(m)) all.add(m);
            LOADED.put(level, all);
        }
    }

    private static void keep(ServerLevel level, Mob beast, long now) {
        CompoundTag t = data(beast);
        Entity on = beast.getFirstPassenger();
        if (on instanceof Player p) { tamed(beast, p); return; }
        if (GoalSwap.active(beast) == null) {                          // new, or back from an unloaded chunk
            beast.targetSelector.removeAllGoals(g -> true);
            GoalSwap.take(beast, new ElephantGoal(beast));
        }
        beast.setTarget(null);
        if (beast.isOnFire() && t.getLong("panic") < now + 60 && now > t.getLong("burnt")) {
            t.putLong("burnt", now + 600);
            panic(beast, ElephantRules.PANIC_FIRE, beast.getYRot() + 180);
        }
        if (on instanceof Mob rider && rider.isAlive()) {
            base(beast, Attributes.MOVEMENT_SPEED, SPEED);
            t.remove("alone");
            if (rider.getTeam() instanceof PlayerTeam team && beast.getTeam() != team) level.getScoreboard().addPlayerToTeam(beast.getScoreboardName(), team);
            if (now % 10 == 1) draw(level, beast, rider);
            return;
        }
        base(beast, Attributes.MOVEMENT_SPEED, SPEED_ALONE);
        if (!t.contains("alone")) t.putLong("alone", now);
        alone(level, beast, now - t.getLong("alone"));
    }

    /** Men on the ground cannot reach the tower: whoever fights the crew hand to hand goes for the animal. */
    public static void draw(ServerLevel level, Mob beast, LivingEntity rider) {
        for (Mob m : level.getEntitiesOfClass(Mob.class, beast.getBoundingBox().inflate(16, 6, 16), m -> m.isAlive() && m != beast && m.getTarget() == rider)) {
            String type = UnitOutfitter.type(m);
            if ("archer".equals(type) || "horse_archer".equals(type) || m.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem) continue;
            m.setTarget(beast);
        }
    }

    /** Without a mahout: off the field; whoever comes with an open hand may catch him, after a while he is gone. */
    private static void alone(ServerLevel level, Mob beast, long since) {
        if (panicking(beast)) return;
        if (since < 700 && beast.getNavigation().isDone()) {
            LivingEntity scare = null;
            double best = 20 * 20;
            for (Mob m : level.getEntitiesOfClass(Mob.class, beast.getBoundingBox().inflate(20, 6, 20), m -> m.isAlive() && m.getTarget() != null && UnitOutfitter.type(m) != null)) {
                double d = m.distanceToSqr(beast);
                if (d < best) { best = d; scare = m; }
            }
            if (scare == null) return;
            double yaw = Math.toRadians(RiderRules.yawTo(scare.getX(), scare.getZ(), beast.getX(), beast.getZ()) + (beast.getRandom().nextDouble() - 0.5) * 60);
            double x = beast.getX() - Math.sin(yaw) * 14, z = beast.getZ() + Math.cos(yaw) * 14, y = FormationService.ground(level, x, z, beast.getY());
            beast.getNavigation().moveTo(x, Double.isNaN(y) ? beast.getY() : y, z, 1.4);
        } else if (since > GONE && !beast.isLeashed() && level.getNearestPlayer(beast, 40) == null) beast.discard();
    }

    // ------------------------------------------------------------------ the mahout

    /** The animal may leave the orders of its mahout for this enemy: near enough to his post, and not just called back. */
    static boolean takesReins(Mob rider, LivingEntity target) {
        long now = rider.level().getGameTime();
        if (rider.getPersistentData().getLong(REST) > now) return false;
        Vec3 post = Integrations.units().post(rider);
        double leash = Integrations.units().owned(rider) ? LEASH_OWN : LEASH_AI;
        if (post != null && Math.hypot(rider.getX() - post.x, rider.getZ() - post.z) > leash) {
            rider.getPersistentData().putLong(REST, now + 120);
            return false;
        }
        return post == null || Math.hypot(target.getX() - post.x, target.getZ() - post.z) < leash + 8;
    }

    static void reins(Mob rider, boolean beast) {
        if (beast) GoalSwap.take(rider, new MahoutGoal(rider));
        else GoalSwap.giveBack(rider, MahoutGoal.class);
    }

    // ------------------------------------------------------------------ blows

    /** A blow of the animal counts as one of its rider (sides, counters, experience). */
    static boolean hit(Mob beast, Mob rider, LivingEntity e, double damage) {
        return e.hurt(beast.damageSources().mobAttack(rider != null ? rider : beast), (float) (e instanceof Player ? damage * ElephantRules.PLAYER : damage));
    }

    public static void hurl(Mob beast, LivingEntity e, double force, double up) {
        e.knockback(force, beast.getX() - e.getX(), beast.getZ() - e.getZ());
        double firm = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (firm > 0) { e.setDeltaMovement(e.getDeltaMovement().add(0, up * firm, 0)); e.hurtMarked = true; }
    }

    static void panic(Mob beast, int ticks, double away) {
        CompoundTag t = data(beast);
        t.putLong("panic", beast.level().getGameTime() + ticks);
        t.putDouble("away", RiderRules.wrap(away));
        beast.playAmbientSound();
        beast.level().playSound(null, beast, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.6f, 0.75f);
    }

    /** The tower keeps some of the arrows off its crew. */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!riding(event.getEntity()) || event.getEntity() instanceof Player) return;
        if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile && event.getEntity().getRandom().nextDouble() < ElephantRules.TOWER) {
            event.getEntity().level().playSound(null, event.getEntity(), SoundEvents.WOOD_HIT, SoundSource.HOSTILE, 0.8f, 0.8f);
            event.setCanceled(true);
        }
    }

    public static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Mob beast) || beast.level().isClientSide || !is(beast) || !beast.isAlive()) return;
        CompoundTag t = data(beast);
        if (!ElephantRules.bolts(beast.getHealth() / beast.getMaxHealth(), t.getBoolean("bolted"))) return;
        t.putBoolean("bolted", true);
        Entity by = event.getSource().getEntity();
        panic(beast, ElephantRules.PANIC, by == null ? beast.getYRot() + 180 : RiderRules.yawTo(by.getX(), by.getZ(), beast.getX(), beast.getZ()));
    }

    /** The mahout falls: nobody holds the animal any more. */
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().getVehicle() instanceof Mob beast && !beast.level().isClientSide && is(beast) && beast.isAlive())
            panic(beast, ElephantRules.PANIC_ALONE, beast.getYRot() + (beast.getRandom().nextDouble() - 0.5) * 180);
    }

    // ------------------------------------------------------------------ prize of war

    /** An animal that has lost its mahout and calmed down lets itself be caught. */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof TamableAnimal beast) || !is(beast) || !(beast.level() instanceof ServerLevel level)) return;
        CompoundTag t = data(beast);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (beast.isVehicle()) return;
        boolean calm = !panicking(beast) && t.contains("alone") && level.getGameTime() - t.getLong("alone") > CALM;
        if (!calm) {
            event.getEntity().displayClientMessage(Component.translatable("rebuildrome.elephant.wild"), true);
            return;
        }
        beast.tame(event.getEntity());
        BeastKind.dress(beast, "{Saddled:1b,Items:[{Slot:25b,id:\"minecraft:saddle\",count:1}]}");
        tamed(beast, event.getEntity());
        event.getEntity().displayClientMessage(Component.translatable("rebuildrome.elephant.caught"), true);
        level.playSound(null, beast, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 0.8f);
    }

    private static void tamed(Mob beast, Player by) {
        base(beast, Attributes.MOVEMENT_SPEED, SPEED_PLAYER);
        if (beast.getTeam() != null) beast.level().getScoreboard().removePlayerFromTeam(beast.getScoreboardName());
        beast.getPersistentData().remove(KEY);
        GoalSwap.giveBack(beast, ElephantGoal.class);
        RebuildRome.LOGGER.info("War elephant caught by {}", by.getName().getString());
    }
}
