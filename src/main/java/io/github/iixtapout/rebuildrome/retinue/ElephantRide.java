package io.github.iixtapout.rebuildrome.retinue;

import io.github.iixtapout.rebuildrome.military.cavalry.RiderRules;
import io.github.iixtapout.rebuildrome.military.elephant.ElephantRules;
import io.github.iixtapout.rebuildrome.military.elephant.WarElephants;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.retinue.RetinueState.Companion;
import io.github.iixtapout.rebuildrome.skill.ActiveSkills;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The player on his own elephant. He steers; the animal tramples whoever stands in its way and strikes by itself with trunk and
 * tusks at the enemy before it, because nobody reaches the ground with a sword from up there.
 */
public final class ElephantRide {
    private ElephantRide() {}

    /** Weaker than a war elephant: there is a legionary's sword, a bow or a handful of pila in the saddle as well. */
    static final double TRUNK = 16, SWEEP = 0.55, TRAMPLE = 0.8, PER_LEVEL = 0.02;
    private static final int DRAW = 10;
    private static final Map<UUID, Long> NEXT = new HashMap<>(), CRUSHED = new HashMap<>();

    static void clear() {
        NEXT.clear();
        CRUSHED.clear();
    }

    /** Every other tick; {@code speed} in blocks per tick. Returns the number of enemies hit (for tests). */
    public static int tick(ServerPlayer p, Mob beast, Companion c, double speed) {
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        if (now % 200 < 2) CRUSHED.values().removeIf(t -> t < now);
        if (now % DRAW < 2) WarElephants.draw(level, beast, p);
        double rank = 1 + PER_LEVEL * (c.level() - 1);
        DamageSource blow = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.PLAYER_ATTACK), beast, p);
        return trample(p, beast, c, speed, now, rank, blow) + strike(p, beast, c, now, rank, blow);
    }

    private static int trample(ServerPlayer p, Mob beast, Companion c, double speed, long now, double rank, DamageSource blow) {
        double damage = ElephantRules.trample(speed) * TRAMPLE;
        if (damage <= 0 || speed > 3) return 0;
        int hit = 0;
        damage = (damage + c.trait("moles")) * rank;
        double yaw = Math.toRadians(beast.getYRot());
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, beast.getBoundingBox().inflate(0.35, 0, 0.35).move(-Math.sin(yaw) * 0.6, 0, Math.cos(yaw) * 0.6),
                e -> e != beast && !e.isPassenger() && foe(p, e))) {
            if (CRUSHED.getOrDefault(e.getUUID(), 0L) > now) continue;
            CRUSHED.put(e.getUUID(), now + ElephantRules.TRAMPLE_AGAIN);
            if (!e.hurt(blow, (float) damage)) continue;
            hit++;
            WarElephants.hurl(beast, e, 0.7, 0.22);
            e.getPersistentData().putLong(FormationService.SHIELD_DOWN, now + 60);
            p.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 0.1, e.getZ(), 2, 0.3, 0, 0.3, 0.01);
        }
        return hit;
    }

    private static int strike(ServerPlayer p, Mob beast, Companion c, long now, double rank, DamageSource blow) {
        if (NEXT.getOrDefault(beast.getUUID(), 0L) > now) return 0;
        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, beast.getBoundingBox().inflate(ElephantRules.REACH, 1.5, ElephantRules.REACH), e -> e != beast && foe(p, e))) {
            double dx = e.getX() - beast.getX(), dz = e.getZ() - beast.getZ(), d = Math.hypot(dx, dz) - e.getBbWidth() / 2;
            if (d > ElephantRules.REACH || d >= best || Math.abs(RiderRules.wrap(RiderRules.yawTo(0, 0, dx, dz) - beast.getYRot())) > 80) continue;
            best = d;
            target = e;
        }
        if (target == null) return 0;
        NEXT.put(beast.getUUID(), now + ElephantRules.BLOW);
        beast.swing(InteractionHand.MAIN_HAND, true);
        p.level().playSound(null, beast, SoundEvents.RAVAGER_ATTACK, SoundSource.PLAYERS, 1.1f, 0.7f);
        double damage = (TRUNK + c.trait("proboscis")) * rank;
        int hit = 0, fear = (int) (20 * c.trait("terror"));
        LivingEntity first = target;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.6, 1, 1.6), e -> e != beast && (e == first || foe(p, e)))) {
            if (!e.hurt(blow, (float) (e == first ? damage : damage * SWEEP))) continue;
            hit++;
            WarElephants.hurl(beast, e, e == first ? 1.3 : 0.7, 0.3);
            if (fear > 0) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, fear, 1));
        }
        return hit;
    }

    private static boolean foe(ServerPlayer p, LivingEntity e) { return ActiveSkills.foe(p, e); }
}
