package io.github.iixtapout.rebuildrome.skill;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.combat.PilumEntity;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Skills the player sets off with a key: war cry, shield bash, charge, volley of pila, bandage, thunder ride, and one great
 * skill per way of life. Which skill lies on which key is part of {@link SkillData}; the pauses live on the player.
 */
public final class ActiveSkills {
    private ActiveSkills() {}

    private static final String PAUSES = "rebuildrome_skill_pauses", BORROWED = "rebuildrome_borrowed_until";

    /** Somebody storming ahead, on foot or on horseback: everyone he meets is hit once. */
    private static final class Rush {
        final ServerPlayer p;
        final boolean mounted;
        final double damage;
        final Set<UUID> hit = new HashSet<>();
        int left;

        Rush(ServerPlayer p, int ticks, boolean mounted, double damage) {
            this.p = p;
            this.left = ticks;
            this.mounted = mounted;
            this.damage = damage;
        }
    }
    private static final List<Rush> RUSHES = new ArrayList<>();
    /** Arrows still to come down: when, where, how many. */
    private record Rain(ServerPlayer p, ServerLevel level, Vec3 at, int[] left, double damage) {}
    private static final List<Rain> RAINS = new ArrayList<>();

    // ------------------------------------------------------------------ who is meant

    /** Would the player want to strike this one? Enemies' soldiers, bandits, monsters – no friends, animals or citizens. */
    public static boolean foe(ServerPlayer p, LivingEntity e) {
        return e != p && e.isAlive() && !e.isAlliedTo(p) && (SkillService.worth(e, p) > 0 || e instanceof Mob m && m.getTarget() == p);
    }

    public static List<LivingEntity> foes(ServerPlayer p, double range) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> e.distanceToSqr(p) <= range * range && foe(p, e));
    }

    /** The player's own soldiers around him. */
    public static List<Mob> men(ServerPlayer p, double range) {
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range),
                m -> m.isAlive() && m.distanceToSqr(p) <= range * range && Integrations.units().isOwnedBy(m, p.getUUID()));
    }

    // ------------------------------------------------------------------ keys and pauses

    private static CompoundTag pauses(ServerPlayer p) {
        var t = p.getPersistentData();
        if (!t.contains(PAUSES)) t.put(PAUSES, new CompoundTag());
        return t.getCompound(PAUSES);
    }

    /** Ticks until the skill can be used again. */
    public static int pause(ServerPlayer p, String id) {
        return (int) Math.max(0, pauses(p).getLong(id) - p.level().getGameTime());
    }

    /** Uses the skill on this key; false if there is none, it is not ready, or it found nothing to do. */
    public static boolean use(ServerPlayer p, int slot) {
        SkillData d = SkillService.data(p);
        Skill s = SkillRegistry.INSTANCE.skills().get(d.slot(slot));
        if (s == null || !s.active() || d.rank(s) < 1 || !p.isAlive() || p.isSpectator() || !RRConfig.SKILLS_ENABLED.get()) return false;
        int wait = pause(p, s.id());
        if (wait > 0) {
            tell(p, Component.translatable("rebuildrome.skill.wait", name(s), (wait + 19) / 20));
            return false;
        }
        if (!run(p, s.effect(), s.amount() * d.rank(s))) return false;
        pauses(p).putLong(s.id(), p.level().getGameTime() + s.cooldown() * 20L);
        sync(p);
        return true;
    }

    /** Shortens all running pauses (way "Gladiator"). */
    static void quicken(ServerPlayer p, double seconds) {
        if (seconds <= 0) return;
        CompoundTag t = pauses(p);
        for (String k : t.getAllKeys()) t.putLong(k, t.getLong(k) - (long) (seconds * 20));
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        SkillData d = SkillService.data(p);
        ListTag list = new ListTag();
        for (int i = 0; i < SkillData.SLOTS; i++) {
            Skill s = SkillRegistry.INSTANCE.skills().get(d.slot(i));
            CompoundTag t = new CompoundTag();
            if (s != null && d.rank(s) > 0) {
                t.putString("id", s.id());
                t.putString("icon", s.icon());
                t.putInt("left", pause(p, s.id()));
                t.putInt("all", s.cooldown() * 20);
            }
            list.add(t);
        }
        CompoundTag bar = new CompoundTag();
        bar.put("slots", list);
        if (p.connection != null && p.connection.getConnection().isConnected()) PacketDistributor.sendToPlayer(p, new SkillNetwork.Bar(bar));
    }

    private static Component name(Skill s) {
        return Component.translatable("rebuildrome.skill." + s.id()).withStyle(ChatFormatting.GOLD);
    }

    private static void tell(ServerPlayer p, Component c) { p.displayClientMessage(c, true); }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p, s, SoundSource.PLAYERS, volume, pitch);
    }

    // ------------------------------------------------------------------ what they do

    /** @param v amount × rank */
    public static boolean run(ServerPlayer p, String effect, double v) {
        ServerLevel level = p.serverLevel();
        return switch (effect) {
            case "war_cry" -> warCry(p, level, v);
            case "shield_bash" -> bash(p, level, v);
            case "charge" -> charge(p, v);
            case "pila" -> pila(p, level, (int) Math.round(v));
            case "bandage" -> bandage(p, level, v);
            case "thunder" -> thunder(p, v);
            case "eagle_call" -> eagle(p, level, v);
            case "whirl" -> whirl(p, level, v);
            case "riders" -> riders(p, level, v);
            case "arrow_rain" -> rain(p, level, (int) Math.round(v));
            default -> {
                RebuildRome.LOGGER.warn("Unknown active skill effect {}", effect);
                yield false;
            }
        };
    }

    private static boolean nothing(ServerPlayer p, String why) {
        tell(p, Component.translatable("rebuildrome.skill.cannot." + why).withStyle(ChatFormatting.GRAY));
        return false;
    }

    private static void rings(ServerLevel level, Vec3 at, double radius, net.minecraft.core.particles.ParticleOptions what) {
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16;
            level.sendParticles(what, at.x + Math.cos(a) * radius, at.y + 0.3, at.z + Math.sin(a) * radius, 1, 0, 0.05, 0, 0);
        }
    }

    /** Clamor: own men are stronger and faster, enemies close by lose heart for half the time. */
    private static boolean warCry(ServerPlayer p, ServerLevel level, double seconds) {
        int ticks = (int) (seconds * 20);
        List<LivingEntity> foes = foes(p, 10);
        List<Mob> men = men(p, 24);
        if (foes.isEmpty() && men.isEmpty()) return nothing(p, "nobody");
        for (Mob m : men) {
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0, true, true));
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0, true, true));
        }
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0, true, true));
        for (LivingEntity e : foes) e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks / 2, 0, true, true), p);
        sound(p, SoundEvents.RAID_HORN.value(), 2.0f, 1.15f);
        rings(level, p.position(), 3, ParticleTypes.ANGRY_VILLAGER);
        return true;
    }

    /** Pulsus scuti: enemies in front are hurled back and dazed. Needs a shield in one hand. */
    private static boolean bash(ServerPlayer p, ServerLevel level, double damage) {
        if (!(p.getOffhandItem().getItem() instanceof ShieldItem) && !(p.getMainHandItem().getItem() instanceof ShieldItem)) return nothing(p, "shield");
        Vec3 look = flat(p.getLookAngle());
        List<LivingEntity> hit = foes(p, 4).stream().filter(e -> flat(e.position().subtract(p.position())).dot(look) > 0.4).toList();
        for (LivingEntity e : hit) {
            e.hurt(level.damageSources().playerAttack(p), (float) damage);
            Vec3 away = flat(e.position().subtract(p.position()));
            e.knockback(1.4, -away.x, -away.z);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2, true, true), p);
            if (e.isBlocking()) e.stopUsingItem();
        }
        Vec3 at = p.getEyePosition().add(look.scale(1.5));
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 0.6, at.z, 14, 0.5, 0.4, 0.5, 0.05);
        sound(p, SoundEvents.SHIELD_BLOCK, 1.2f, 0.6f);
        p.swing(InteractionHand.OFF_HAND, true);
        return true;
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
    }

    private static double weaponDamage(ServerPlayer p) { return p.getAttributeValue(Attributes.ATTACK_DAMAGE); }

    /** Incursus: a leap forward; whoever stands in the way is struck and thrown aside. */
    private static boolean charge(ServerPlayer p, double strength) {
        if (p.isPassenger()) return nothing(p, "riding");
        Vec3 to = flat(p.getLookAngle()).scale(1.5);
        p.setDeltaMovement(to.x, 0.28, to.z);
        p.hurtMarked = true;
        RUSHES.removeIf(r -> r.p == p);
        RUSHES.add(new Rush(p, 14, false, weaponDamage(p) * strength));
        sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7f, 1.2f);
        return true;
    }

    /** Imber pilorum: the player and his men around him throw together at the enemies ahead. */
    private static boolean pila(ServerPlayer p, ServerLevel level, int men) {
        Vec3 look = flat(p.getLookAngle());
        List<LivingEntity> foes = foes(p, 28).stream().filter(e -> flat(e.position().subtract(p.position())).dot(look) > 0.5 && p.hasLineOfSight(e))
                .sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).toList();
        if (foes.isEmpty()) return nothing(p, "target");
        List<LivingEntity> throwers = new ArrayList<>(List.of(p, p, p));
        men(p, 24).stream().filter(m -> !m.isPassenger()).limit(men).forEach(throwers::add);
        int i = 0;
        for (LivingEntity t : throwers) {
            LivingEntity foe = foes.get(i++ % Math.min(foes.size(), 6));
            PilumEntity pilum = new PilumEntity(level, t, new ItemStack(RRRegistries.PILUM.get()));
            double dx = foe.getX() - t.getX(), dz = foe.getZ() - t.getZ(), dy = foe.getY(0.5) - pilum.getY();
            pilum.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.1, dz, 1.8f, 3f);
            pilum.setBaseDamage(4.5);
            pilum.pickup = AbstractArrow.Pickup.DISALLOWED;
            level.addFreshEntity(pilum);
            t.swing(InteractionHand.MAIN_HAND, true);
        }
        sound(p, SoundEvents.TRIDENT_THROW.value(), 1.4f, 0.8f);
        return true;
    }

    /** Fomentum: heals the player, and his men close by with half of it. */
    private static boolean bandage(ServerPlayer p, ServerLevel level, double health) {
        List<Mob> hurt = men(p, 10).stream().filter(m -> m.getHealth() < m.getMaxHealth()).toList();
        if (p.getHealth() >= p.getMaxHealth() && hurt.isEmpty()) return nothing(p, "healthy");
        p.heal((float) health);
        level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY(1), p.getZ(), 5, 0.4, 0.3, 0.4, 0);
        for (Mob m : hurt) {
            m.heal((float) (health / 2));
            level.sendParticles(ParticleTypes.HEART, m.getX(), m.getY(1), m.getZ(), 2, 0.3, 0.2, 0.3, 0);
        }
        sound(p, SoundEvents.BREWING_STAND_BREW, 0.9f, 1.3f);
        return true;
    }

    /** Tonitrus: the horse storms ahead and rides down everyone in its way. */
    private static boolean thunder(ServerPlayer p, double seconds) {
        if (!(p.getVehicle() instanceof LivingEntity horse)) return nothing(p, "horse");
        int ticks = (int) (seconds * 20);
        horse.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 2, true, true));
        horse.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 1, true, false));
        RUSHES.removeIf(r -> r.p == p);
        RUSHES.add(new Rush(p, ticks, true, 5));
        sound(p, SoundEvents.HORSE_ANGRY, 1.2f, 0.9f);
        return true;
    }

    /** Way of the legate – Signum: the eagle calls, the men around stand like rocks. */
    private static boolean eagle(ServerPlayer p, ServerLevel level, double seconds) {
        List<Mob> men = men(p, 32);
        if (men.isEmpty()) return nothing(p, "men");
        int ticks = (int) (seconds * 20);
        for (Mob m : men) {
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0, true, true));
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0, true, true));
            m.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, 0, true, true));
            level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY(1) + 0.4, m.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
        }
        sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.5f);
        rings(level, p.position(), 5, ParticleTypes.END_ROD);
        return true;
    }

    /** Way of the gladiator – Turbo: one blow all around. */
    private static boolean whirl(ServerPlayer p, ServerLevel level, double strength) {
        List<LivingEntity> hit = foes(p, 3.8);
        for (LivingEntity e : hit) {
            e.hurt(level.damageSources().playerAttack(p), (float) (weaponDamage(p) * strength));
            Vec3 away = flat(e.position().subtract(p.position()));
            e.knockback(0.6, -away.x, -away.z);
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + Math.cos(a) * 2, p.getY(0.5), p.getZ() + Math.sin(a) * 2, 1, 0, 0, 0, 0);
        }
        sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 0.8f);
        p.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    /** Way of the cavalry master – Equites ad me: two riders join the fight for a while. */
    private static boolean riders(ServerPlayer p, ServerLevel level, double seconds) {
        var role = io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService.playerCulture()
                .flatMap(c -> c.unitRoles().stream().filter(r -> r.mounted()).findFirst());
        if (role.isEmpty()) return false;
        int came = 0;
        for (int side : new int[]{-1, 1}) {
            Vec3 at = p.position().add(flat(p.getLookAngle()).yRot((float) Math.toRadians(90 * side)).scale(3));
            BlockPos pos = io.github.iixtapout.rebuildrome.military.Duty.surface(level, (int) Math.floor(at.x), (int) Math.floor(at.z));
            if (Math.abs(pos.getY() - p.getY()) > 6) pos = p.blockPosition();
            Mob m = Garrison.spawnUnit(level, role.get(), pos, null);
            if (m == null) continue;
            if (!Integrations.units().hire(m, p)) { m.discard(); continue; }
            var horse = Garrison.spawnHorse(level, pos, new java.util.Random(), role.get().horse());
            Garrison.mount(m, horse);
            long until = level.getGameTime() + (long) (seconds * 20);
            m.getPersistentData().putLong(BORROWED, until);
            if (horse != null) horse.getPersistentData().putLong(BORROWED, until);
            Integrations.units().followOwner(m);
            foes(p, 24).stream().findFirst().ifPresent(m::setTarget);
            level.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 1, m.getZ(), 20, 0.8, 0.8, 0.8, 0.02);
            came++;
        }
        if (came == 0) return nothing(p, "room");
        sound(p, SoundEvents.RAID_HORN.value(), 2.0f, 1.4f);
        return true;
    }

    /** A soldier who only came for a while (no pay, no place in the legion, no loot). */
    public static boolean borrowed(Entity e) { return e.getPersistentData().contains(BORROWED); }

    /** Way of the hunter – Imber sagittarum: arrows come down where the player looks. */
    private static boolean rain(ServerPlayer p, ServerLevel level, int arrows) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(40));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 at = hit.getLocation();
        LivingEntity aimed = foes(p, 40).stream().filter(e -> e.getBoundingBox().inflate(1.2).clip(eye, end).isPresent() && p.hasLineOfSight(e))
                .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        if (aimed != null) at = aimed.position();
        RAINS.add(new Rain(p, level, at, new int[]{arrows}, 2.2));
        rings(level, at, 3.5, ParticleTypes.CRIT);
        sound(p, SoundEvents.CROSSBOW_SHOOT, 1.2f, 0.7f);
        return true;
    }

    // ------------------------------------------------------------------ over time

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Rush> it = RUSHES.iterator(); it.hasNext(); ) {
            Rush r = it.next();
            if (r.left-- <= 0 || !r.p.isAlive() || r.p.isRemoved() || r.mounted != r.p.isPassenger()) { it.remove(); continue; }
            ServerLevel level = r.p.serverLevel();
            Entity body = r.mounted ? r.p.getVehicle() : r.p;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(r.mounted ? 0.9 : 1.1), e -> e != body && foe(r.p, e))) {
                if (!r.hit.add(e.getUUID())) continue;
                e.hurt(level.damageSources().playerAttack(r.p), (float) r.damage);
                Vec3 away = flat(e.position().subtract(body.position()));
                e.knockback(r.mounted ? 1.5 : 0.9, -away.x, -away.z);
            }
            if (r.left % 3 == 0) level.sendParticles(ParticleTypes.CLOUD, body.getX(), body.getY() + 0.2, body.getZ(), 3, 0.3, 0.1, 0.3, 0.01);
        }
        for (Iterator<Rain> it = RAINS.iterator(); it.hasNext(); ) {
            Rain r = it.next();
            if (r.left[0]-- <= 0 || r.p.isRemoved()) { it.remove(); continue; }
            var rnd = r.level.getRandom();
            double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * 3.5;
            Arrow arrow = new Arrow(r.level, r.p, new ItemStack(Items.ARROW), null);
            arrow.setPos(r.at.x + Math.cos(a) * d, r.at.y + 14, r.at.z + Math.sin(a) * d);
            arrow.shoot(0, -1, 0, 2.2f, 1f);
            arrow.setBaseDamage(r.damage);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            r.level.addFreshEntity(arrow);
        }
        if (event.getServer().getTickCount() % 20 != 13) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long now = level.getGameTime();
            for (Mob m : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class), m -> borrowed(m) && m.getPersistentData().getLong(BORROWED) <= now)) {
                level.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 1, m.getZ(), 15, 0.6, 0.8, 0.6, 0.02);
                if (m instanceof AbstractHorse h) h.ejectPassengers();
                m.discard();
            }
        }
    }

    /** Fresh server: nothing carries over. */
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        RUSHES.clear();
        RAINS.clear();
    }
}
