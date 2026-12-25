package io.github.iixtapout.rebuildrome.skill;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

/**
 * What a player has done: skills of the page "deeds" get their ranks from these counts instead of points. Counted are
 * riders, elites, monsters, far (kills over 24 blocks), streak (five enemies within 15 seconds), led (kills of his soldiers
 * near him), camps, conquests, triumphs, monuments, trades, alliances, arena, and practice_sword/spear/axe/bow.
 */
public final class Deeds {
    private Deeds() {}

    public static final double FAR = 24;
    /** Practice for a blow that hurts an enemy, and for the one that fells him. */
    private static final double BLOW = 1, KILL = 5;
    private static final int STREAK = 5, STREAK_TICKS = 300;
    private static final String KILLS = "rebuildrome_kill_times";

    public static void count(ServerPlayer p, String deed) { count(p, deed, 1); }

    /** Adds to a count and tells the player when that earned him a rank. */
    public static void count(ServerPlayer p, String deed, double times) {
        if (times <= 0) return;
        io.github.iixtapout.rebuildrome.senate.SenateService.deed(p, deed, times);
        if (!RRConfig.SKILLS_ENABLED.get()) return;
        SkillService.gain(p, SkillRules.deedGlory(deed) * times);
        SkillData before = SkillService.data(p), after = before.did(deed, times * RRConfig.DEED_SPEED.get());
        SkillService.set(p, after);
        for (Skill s : SkillRegistry.INSTANCE.skills().values()) {
            if (!s.deed().equals(deed) || after.rank(s) <= before.rank(s)) continue;
            SkillService.applyAttributes(p);
            p.sendSystemMessage(Component.translatable("rebuildrome.skill.earned", Component.translatable("rebuildrome.skill." + s.id())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), after.rank(s), s.ranks()));
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6f, 1.2f);
            RebuildRome.LOGGER.debug("{} earned {} {}", p.getGameProfile().getName(), s.id(), after.rank(s));
        }
    }

    /** For everyone online who belongs to this colony. */
    public static void countForColony(ServerLevel level, int colony, String deed) {
        for (ServerPlayer p : level.players()) if (Integrations.colonies().isMember(level, colony, p)) count(p, deed);
    }

    /** A blow or shot that hurt an enemy. */
    static void hit(ServerPlayer p, WeaponClass weapon) {
        if (weapon != null) count(p, weapon.deed(), BLOW);
    }

    /** An enemy the player defeated himself. */
    static void killed(ServerPlayer p, LivingEntity dead, WeaponClass weapon, boolean shot) {
        if (weapon != null) count(p, weapon.deed(), KILL);
        String type = UnitOutfitter.type(dead);
        CompoundTag unit = dead.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        if (type == null && dead instanceof Enemy) count(p, "monsters");
        if (dead.isPassenger() || "cavalry".equals(type) || "horse_archer".equals(type)) count(p, "riders");
        if (unit.getBoolean("elite") || unit.getBoolean("officer")) count(p, "elites");
        if (shot && p.distanceToSqr(dead) >= FAR * FAR) count(p, "far");
        // five in a short time
        long now = p.level().getGameTime();
        long[] old = p.getPersistentData().getLongArray(KILLS);
        long[] times = java.util.stream.LongStream.concat(java.util.Arrays.stream(old).filter(t -> t > now - STREAK_TICKS && t <= now), java.util.stream.LongStream.of(now)).toArray();
        if (times.length >= STREAK) {
            times = new long[0];
            count(p, "streak");
        }
        p.getPersistentData().putLongArray(KILLS, times);
    }
}
