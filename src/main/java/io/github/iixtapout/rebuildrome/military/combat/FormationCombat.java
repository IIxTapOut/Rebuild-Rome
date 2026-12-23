package io.github.iixtapout.rebuildrome.military.combat;

import io.github.iixtapout.rebuildrome.military.tactics.Formation;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import io.github.iixtapout.rebuildrome.military.tactics.TacticRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Applies {@link TacticRules} to real blows and missiles. */
final class FormationCombat {
    private FormationCombat() {}

    /** Angle between the facing of the block and the attacker: 0 = straight in front, ±180 = behind. */
    private static double angle(Formation f, Entity attacker) {
        double to = Math.toDegrees(Math.atan2(-(attacker.getX() - f.x), attacker.getZ() - f.z));
        return TacticRules.wrap(to - f.yaw);
    }

    private static boolean shieldDown(LivingEntity e) {
        return e.getPersistentData().getLong(FormationService.SHIELD_DOWN) > e.level().getGameTime();
    }

    static boolean stopsMissile(LivingEntity target, Entity shooter, Entity missile) {
        if (!(target.level() instanceof ServerLevel level)) return false;
        Formation f = FormationService.protecting(target);
        double chance;
        if (f != null) chance = shieldDown(target) ? 0 : TacticRules.missileBlock(f.tactic, angle(f, shooter), f.cohesion());
        else if (target instanceof Player p && (f = FormationService.sheltering(level, p)) != null)
            chance = 0.9 * TacticRules.missileBlock(f.tactic, angle(f, shooter), f.cohesion());   // the commander under his men's shields
        else return false;
        if (f != null && chance >= 0) f.underFire(level.getGameTime());
        if (level.getRandom().nextDouble() >= chance) return false;
        level.playSound(null, target, SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.7f, 0.9f + level.getRandom().nextFloat() * 0.3f);
        // a pilum stays in the shield and drags it down – the reason the Romans threw it
        if (missile instanceof PilumEntity p && p.heavy() && !(target instanceof Player))
            target.getPersistentData().putLong(FormationService.SHIELD_DOWN, level.getGameTime() + 100);
        return true;
    }

    /** Swordsmen only beat pikemen once they are past the points: in front of an ordered phalanx they have no advantage. */
    static double counter(double m, LivingEntity attacker, LivingEntity target) {
        Formation t = FormationService.protecting(target);
        if (m > 1 && t != null && t.tactic == Tactic.PHALANX && t.cohesion() > 0.7 && Math.abs(angle(t, attacker)) <= TacticRules.FRONT) return 1;
        Formation a = FormationService.protecting(attacker);
        if (m < 1 && a != null && a.tactic == Tactic.PHALANX && a.cohesion() > 0.7 && Math.abs(angle(a, target)) <= TacticRules.FRONT) return 1;
        return m;
    }

    static double meleeTaken(LivingEntity target, LivingEntity attacker, boolean sunder) {
        Formation f = FormationService.protecting(target);
        if (f == null) return 1;
        double k = TacticRules.meleeTaken(f.tactic, angle(f, attacker), f.cohesion());
        if (k < 1 && shieldDown(target)) return 1;
        return k < 1 && sunder ? (1 + k) / 2 : k;                      // falx and rhomphaia reach round the shield
    }

    static double meleeDealt(LivingEntity attacker, LivingEntity target) {
        Formation f = FormationService.protecting(attacker);
        if (f == null && FormationService.of(attacker) instanceof Formation in && in.swing(attacker.level().getGameTime())) return TacticRules.SWING;
        return f == null || f.tactic == Tactic.LOOSE ? 1 : TacticRules.meleeDealt(f.tactic, target.isPassenger(), f.cohesion());
    }
}
