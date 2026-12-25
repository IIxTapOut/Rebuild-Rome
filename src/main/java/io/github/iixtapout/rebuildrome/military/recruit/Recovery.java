package io.github.iixtapout.rebuildrome.military.recruit;

import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The player's soldiers, their horses and his bodyguards get well by themselves as soon as the fighting is over (Finn 23.12.).
 * Abilities that heal come on top.
 */
public final class Recovery {
    private Recovery() {}

    /** Ticks without a blow given or taken before it begins, and between two steps. */
    public static final int CALM = 160, STEP = 40;

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % STEP != 17) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            EmpireState empire = EmpireState.get(level);
            for (int colony : empire.colonyIds()) {
                double faster = io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.heal(io.github.iixtapout.rebuildrome.rome.experts.ExpertService.level(level, colony, io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft.MEDICUS))
                        + io.github.iixtapout.rebuildrome.rome.places.Boons.best(level, colony, "recovery");
                for (var id : empire.army(colony)) if (level.getEntity(id) instanceof Mob m) rest(m, faster);
            }
        }
    }

    /** One step of recovery for a man and the horse under him, if nobody is fighting him. */
    public static void rest(Mob m) { rest(m, 1); }

    private static void rest(Mob m, double faster) {
        if (!m.isAlive() || !calm(m)) return;
        heal(m, faster);
        if (m.getVehicle() instanceof LivingEntity horse && horse.isAlive() && hurtLongAgo(horse)) heal(horse, faster);
    }

    /** Last blow given or taken (game time); vanilla forgets who struck after 100 ticks and never notes arrows without an archer or a fall. */
    private static final java.util.Map<LivingEntity, Long> BLOWS = new java.util.WeakHashMap<>();

    public static void onDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || event.getNewDamage() <= 0) return;
        struck(event.getEntity());
        if (event.getSource().getEntity() instanceof LivingEntity attacker) struck(attacker);
    }

    static void struck(LivingEntity e) { if (e instanceof Mob) BLOWS.put(e, e.level().getGameTime()); }

    public static boolean calm(Mob m) {
        LivingEntity foe = m.getTarget();
        return (foe == null || !foe.isAlive() || foe.distanceToSqr(m) > 40 * 40) && hurtLongAgo(m);
    }

    private static boolean hurtLongAgo(LivingEntity e) {
        Long last = BLOWS.get(e);
        return !e.isOnFire() && (last == null || e.level().getGameTime() - last > CALM);
    }

    private static void heal(LivingEntity e, double faster) {
        float max = e.getMaxHealth();
        if (e.getHealth() >= max) return;
        e.heal((float) (max * STEP / 20f / RRConfig.ARMY_RECOVERY_SECONDS.get() * faster));
        if (e.level() instanceof ServerLevel level && (e.getHealth() >= max || e.tickCount % 200 < STEP))
            level.sendParticles(e.getHealth() >= max ? ParticleTypes.HEART : ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY(0.8), e.getZ(), e.getHealth() >= max ? 2 : 4, 0.3, 0.3, 0.3, 0);
    }
}
