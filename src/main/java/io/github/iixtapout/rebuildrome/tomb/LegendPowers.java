package io.github.iixtapout.rebuildrome.tomb;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What the legends can do beyond attributes and enchantments; the names are the {@code power} of their JSON files. */
public final class LegendPowers {
    private LegendPowers() {}

    /** Player and power → game time from which it works again. */
    private static final Map<UUID, Map<String, Long>> READY = new HashMap<>();
    private static boolean quaking;
    /** Without a pause nobody could come near a man behind the Ancile: eight Praetorians did not scratch him (measured 24.12.2026). */
    static final int ANCILE_PAUSE = 30;
    /** Ticks between two gifts of the founder's sword: in a crowd it healed faster than twenty praetorians could wound. */
    static final int FOUNDER_PAUSE = 100;

    private static boolean ready(LivingEntity e, String power, int cooldown) {
        long now = e.level().getGameTime();
        var m = READY.computeIfAbsent(e.getUUID(), u -> new HashMap<>());
        if (m.getOrDefault(power, 0L) > now) return false;
        m.put(power, now + cooldown);
        return true;
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { READY.remove(event.getEntity().getUUID()); }

    private static LivingEntity attacker(net.minecraft.world.damagesource.DamageSource s) {
        return s.getEntity() instanceof LivingEntity l && s.getDirectEntity() == l ? l : null;
    }

    /** pierce: four points go past every armour. */
    public static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity by = attacker(event.getSource());
        if (by == null || event.getNewDamage() <= 0) return;
        if (Legend.power(by, EquipmentSlot.MAINHAND).equals("pierce")) event.setNewDamage(event.getNewDamage() + 4);
    }

    /** petrify: every few seconds a blow turns the foe to stone for a moment; quake: a blow shakes everybody around. */
    public static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity by = attacker(event.getSource()), foe = event.getEntity();
        if (by == null || quaking || !(foe.level() instanceof ServerLevel level)) return;
        switch (Legend.power(by, EquipmentSlot.MAINHAND)) {
            case "petrify" -> {
                if (!foe.isAlive() || !ready(by, "petrify", 100)) return;
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 6), by);
                foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 9), by);
                if (foe instanceof Mob m) { m.getNavigation().stop(); m.stopUsingItem(); }
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), foe.getX(), foe.getY() + foe.getBbHeight() / 2, foe.getZ(), 40, 0.35, 0.6, 0.35, 0);
                level.playSound(null, foe.blockPosition(), SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1.5f, 0.6f);
            }
            case "quake" -> {
                if (!ready(by, "quake", 80)) return;
                quaking = true;
                try {
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, foe.getBoundingBox().inflate(3.2, 1.5, 3.2), e -> e != by && e.isAlive() && against(by, e))) {
                        if (e != foe) e.hurt(level.damageSources().mobAttack(by), event.getNewDamage() * 0.5f);
                        double dx = e.getX() - by.getX(), dz = e.getZ() - by.getZ(), far = Math.max(0.1, Math.hypot(dx, dz));
                        e.push(dx / far * 0.8, 0.45, dz / far * 0.8);
                        e.hurtMarked = true;
                    }
                } finally { quaking = false; }
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(foe.getOnPos())), foe.getX(), foe.getY() + 0.1, foe.getZ(), 90, 2, 0.1, 2, 0.1);
                level.playSound(null, foe.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7f, 1.4f);
            }
            default -> { }
        }
    }

    /** Own men, animals and bystanders are spared. */
    private static boolean against(LivingEntity by, LivingEntity e) {
        if (e instanceof Player) return false;
        if (e instanceof Mob m && (m.getTarget() == by || by instanceof Player p && !Integrations.units().isOwnedBy(m, p.getUUID()) && Integrations.units().hostile(m, by))) return true;
        return e instanceof Enemy;
    }

    /** founder: every kill gives strength back; vae_victis: the fallen pay double. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(attacker(event.getSource()) instanceof ServerPlayer p)) return;
        switch (Legend.power(p, EquipmentSlot.MAINHAND)) {
            case "founder" -> {
                if (!ready(p, "founder", FOUNDER_PAUSE)) return;
                p.heal(3);
                p.getFoodData().eat(1, 0.3f);
                p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.8, p.getZ(), 4, 0.3, 0.2, 0.3, 0);
            }
            case "vae_victis" -> {
                if (!event.getEntity().getPersistentData().contains(UnitOutfitter.UNIT_KEY) && !(event.getEntity() instanceof Enemy)) return;
                ItemStack coins = new ItemStack(RRRegistries.DENARIUS.get(), event.getEntity().getPersistentData().contains(UnitOutfitter.UNIT_KEY) ? 3 + p.getRandom().nextInt(5) : 1);
                if (!p.getInventory().add(coins)) p.drop(coins, false);
                p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4f, 0.7f);
            }
            default -> { }
        }
    }

    /** shieldbreaker: no shield stops it; ancile: who strikes the shield of Mars strikes himself. */
    public static void onBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked()) return;
        LivingEntity by = attacker(event.getDamageSource()), holder = event.getEntity();
        if (by != null && Legend.power(by, EquipmentSlot.MAINHAND).equals("shieldbreaker")) {
            event.setBlocked(false);
            if (holder instanceof Mob m) Integrations.units().disableShield(m);
            else if (holder instanceof Player p) p.disableShield();
            return;
        }
        if (holder.level() instanceof ServerLevel level && by != null && by != holder && Legend.of(holder.getUseItem()) != null
                && Legend.power(holder, holder.getUsedItemHand() == net.minecraft.world.InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND).equals("ancile")
                && ready(holder, "ancile", ANCILE_PAUSE)) {
            by.hurt(level.damageSources().thorns(holder), 3 + event.getBlockedDamage() * 0.5f);
            by.knockback(0.9, holder.getX() - by.getX(), holder.getZ() - by.getZ());
            level.playSound(null, holder.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5f, 1.8f);
        }
    }

    /** pluto: who crouches a while cannot be seen; lion: the hide protects in need; rider: the horse feels it. */
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        if (Legend.power(p, EquipmentSlot.HEAD).equals("pluto") && p.isShiftKeyDown() && !p.hasEffect(MobEffects.INVISIBILITY) && ready(p, "pluto", 700)) {
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 240, 0, false, false, true));
            for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p)) m.setTarget(null);
            p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.7, 0.3, 0.01);
            p.playNotifySound(SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1, 0.8f);
        }
        if (Legend.power(p, EquipmentSlot.CHEST).equals("lion") && p.getHealth() < p.getMaxHealth() * 0.4 && ready(p, "lion", 1200)) {
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1, 1.2f);
        }
        if (Legend.power(p, EquipmentSlot.HEAD).equals("rider") && p.getVehicle() instanceof LivingEntity horse) {
            horse.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, true, false));
            horse.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0, true, false));
        }
    }
}
