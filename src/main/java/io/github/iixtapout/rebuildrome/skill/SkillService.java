package io.github.iixtapout.rebuildrome.skill;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.combat.PilumEntity;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The player's own strength: glory for defeated enemies, points, and what the learnt skills do in the game. The tree
 * itself is data ({@link SkillRegistry}), the numbers are pure ({@link SkillRules}).
 */
public final class SkillService {
    private SkillService() {}

    /** How near the player has to be to his soldiers to lead them, and to share their glory. */
    private static final double LEAD = 24, SHARE = 48;
    private static final String RIPOSTE = "rebuildrome_riposte", LAST_STAND = "rebuildrome_last_stand", HURT = "rebuildrome_hurt", EXHAUSTION = "rebuildrome_exhaustion";
    /**
     * Life steal: at most half a heart every one and a half seconds. Armour and the half second of immunity after each hit let only about two
     * health a second through; anything more would make a well armoured player invulnerable (measured, see balance.md).
     */
    private static final float LIFESTEAL_CAP = 1f;
    private static final int LIFESTEAL_PAUSE = 30;
    private static final String STEAL = "rebuildrome_steal";

    // ------------------------------------------------------------------ data

    public static SkillData data(Player p) { return p.getData(RRRegistries.SKILLS); }

    /** Sum of an effect the player has learnt. */
    public static double value(Player p, String effect) {
        SkillData d = data(p);
        return d.ranks().isEmpty() ? 0 : SkillRules.total(SkillRegistry.INSTANCE.skills().values(), d.ranks(), effect);
    }

    private static void set(ServerPlayer p, SkillData d) {
        p.setData(RRRegistries.SKILLS, d);
    }

    /** Adds glory and tells the player about new points. */
    public static void gain(ServerPlayer p, double glory) {
        if (glory <= 0 || !RRConfig.SKILLS_ENABLED.get()) return;
        SkillData before = data(p), after = before.gain(glory * RRConfig.SKILLS_GLORY.get() * (1 + value(p, "glory")));
        set(p, after);
        if (after.points() <= before.points()) return;
        String old = SkillRules.title(before.points()), now = SkillRules.title(after.points());
        p.displayClientMessage(Component.translatable("rebuildrome.skill.point", after.free()).withStyle(ChatFormatting.GOLD), true);
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.2f);
        if (!old.equals(now)) p.sendSystemMessage(Component.translatable("rebuildrome.skill.promoted", Component.translatable("rebuildrome.skill.title." + now)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
    }

    public static SkillRules.Answer learn(ServerPlayer p, String id) {
        Skill s = SkillRegistry.INSTANCE.skills().get(id);
        if (s == null || !RRConfig.SKILLS_ENABLED.get()) return SkillRules.Answer.LOCKED;
        SkillData d = data(p);
        var a = SkillRules.check(s, d.ranks(), d.free());
        if (a != SkillRules.Answer.OK) return a;
        set(p, d.learn(id));
        float room = p.getMaxHealth();
        applyAttributes(p);
        if (p.getMaxHealth() > room) p.heal(p.getMaxHealth() - room);
        p.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.1f);
        return a;
    }

    /** Gives all points back for a few denarii. */
    public static boolean reset(ServerPlayer p) {
        SkillData d = data(p);
        if (d.ranks().isEmpty()) return false;
        var inv = p.getInventory();
        if (!p.getAbilities().instabuild) {
            if (inv.countItem(RRRegistries.DENARIUS.get()) < SkillRules.RESET_PRICE) return false;
            inv.clearOrCountMatchingItems(st -> st.is(RRRegistries.DENARIUS.get()), SkillRules.RESET_PRICE, p.inventoryMenu.getCraftSlots());
        }
        set(p, d.reset());
        applyAttributes(p);
        p.playNotifySound(SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.8f, 1f);
        return true;
    }

    /** Puts the attribute skills on the player (after login, respawn and every change). */
    public static void applyAttributes(ServerPlayer p) {
        SkillData d = data(p);
        for (Skill s : SkillRegistry.INSTANCE.skills().values()) {
            if (!s.effect().equals("attribute")) continue;
            var attr = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse(s.attribute()));
            AttributeInstance inst = attr.map(p::getAttribute).orElse(null);
            if (inst == null) { RebuildRome.LOGGER.warn("Skill {}: no attribute {}", s.id(), s.attribute()); continue; }
            ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "skill/" + s.id());
            inst.removeModifier(key);
            int rank = RRConfig.SKILLS_ENABLED.get() ? Math.min(s.ranks(), d.rank(s.id())) : 0;
            if (rank > 0) inst.addTransientModifier(new AttributeModifier(key, s.amount() * rank, operation(s.operation())));
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static AttributeModifier.Operation operation(String name) {
        for (var o : AttributeModifier.Operation.values()) if (o.getSerializedName().equals(name)) return o;
        return AttributeModifier.Operation.ADD_VALUE;
    }

    // ------------------------------------------------------------------ menu

    public static CompoundTag menu(ServerPlayer p) {
        SkillData d = data(p);
        CompoundTag t = new CompoundTag();
        int points = d.points(), free = d.free();
        t.putInt("points", points);
        t.putInt("free", free);
        t.putInt("glory", (int) d.glory());
        t.putInt("next", (int) SkillRules.towardsNext(d.glory()));
        t.putInt("cost", SkillRules.cost(points + 1));
        t.putString("title", SkillRules.title(points));
        t.putInt("reset", SkillRules.RESET_PRICE);
        t.putBoolean("mayReset", !d.ranks().isEmpty() && (p.getAbilities().instabuild || p.getInventory().countItem(RRRegistries.DENARIUS.get()) >= SkillRules.RESET_PRICE));
        ListTag branches = new ListTag();
        for (Skill.Branch b : SkillRegistry.INSTANCE.branches()) {
            CompoundTag bt = new CompoundTag();
            bt.putString("id", b.id());
            bt.putString("icon", b.icon());
            bt.putInt("color", b.color());
            ListTag skills = new ListTag();
            for (Skill s : b.skills()) {
                CompoundTag st = new CompoundTag();
                st.putString("id", s.id());
                st.putInt("row", s.row());
                st.putInt("column", s.column());
                st.putString("icon", s.icon());
                st.putInt("ranks", s.ranks());
                st.putInt("rank", d.rank(s.id()));
                st.putDouble("amount", s.amount());
                st.putString("unit", s.unit());
                st.putString("answer", SkillRules.check(s, d.ranks(), free).name());
                ListTag req = new ListTag();
                s.requires().forEach(r -> req.add(StringTag.valueOf(r)));
                st.put("requires", req);
                skills.add(st);
            }
            bt.put("skills", skills);
            branches.add(bt);
        }
        t.put("branches", branches);
        return t;
    }

    // ------------------------------------------------------------------ player life cycle

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) applyAttributes(p);
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        applyAttributes(p);
        if (!e.isEndConquered()) p.setHealth(p.getMaxHealth());
    }

    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) applyAttributes(p);
    }

    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || data(p).ranks().isEmpty()) return;
        var t = p.getPersistentData();
        long now = p.level().getGameTime();
        double saving = value(p, "hunger");
        if (saving > 0) {                                              // part of the fresh exhaustion is taken back
            float ex = p.getFoodData().getExhaustionLevel(), last = t.getFloat(EXHAUSTION);
            if (ex > last) p.getFoodData().setExhaustion(ex = (float) (last + (ex - last) * (1 - saving)));
            t.putFloat(EXHAUSTION, ex);
        }
        if (now % 100 != 0 || p.getHealth() >= p.getMaxHealth() || !p.isAlive()) return;
        double regen = value(p, "regeneration");
        if (regen > 0 && now - t.getLong(HURT) > 160) p.heal((float) regen);
    }

    // ------------------------------------------------------------------ fighting

    /** The player who leads this soldier and is near enough to matter, or null. */
    private static ServerPlayer leader(Entity soldier, double range) {
        if (!(soldier instanceof Mob m) || !(m.level() instanceof ServerLevel level) || !Integrations.units().owned(m)) return null;
        for (ServerPlayer p : level.players())
            if (p.distanceToSqr(m) < range * range && Integrations.units().isOwnedBy(m, p.getUUID())) return p;
        return null;
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level)) return;
        Entity attacker = event.getSource().getEntity(), direct = event.getSource().getDirectEntity();
        double m = 1;
        if (target instanceof ServerPlayer p && attacker != null && attacker != p && !data(p).ranks().isEmpty()) {
            if (level.getRandom().nextDouble() < value(p, "dodge")) {
                event.setCanceled(true);
                level.playSound(null, p, SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8f, 1.4f);
                p.displayClientMessage(Component.translatable("rebuildrome.skill.dodged").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            m *= 1 - value(p, direct instanceof Projectile ? "missile_guard" : "melee_guard");
        } else if (attacker != null && attacker != target) {
            if (target.getControllingPassenger() instanceof ServerPlayer p) m *= 1 - value(p, "horse_guard");
            ServerPlayer lead = leader(target, LEAD);
            if (lead != null) m *= 1 - value(lead, "troop_guard");
        }
        if (attacker instanceof ServerPlayer p && target != p && !data(p).ranks().isEmpty()) m *= 1 + dealt(level, p, target, direct);
        else if (attacker != null && attacker != target) {
            ServerPlayer lead = leader(attacker, LEAD);
            if (lead != null) m *= 1 + value(lead, "troop_damage");
        }
        if (m != 1) event.setAmount((float) (event.getAmount() * m));
    }

    /** What the player's skills add to a blow or shot of his. */
    private static double dealt(ServerLevel level, ServerPlayer p, LivingEntity target, Entity direct) {
        double plus = 0;
        if (direct == p) {
            plus += value(p, "melee_damage");
            if (target.getHealth() < target.getMaxHealth() * 0.35f) plus += value(p, "execute");
            if (p.getPersistentData().getLong(RIPOSTE) > level.getGameTime()) {
                plus += value(p, "riposte");
                p.getPersistentData().remove(RIPOSTE);
            }
        } else if (direct instanceof PilumEntity || direct instanceof ThrownTrident) plus += value(p, "spear_damage");
        else if (direct instanceof AbstractArrow) {
            plus += value(p, "bow_damage");
            if (p.distanceToSqr(target) > 18 * 18) plus += value(p, "far_shot");
            plus += value(p, "pierce") * Math.min(20, target.getArmorValue()) / 20;
        }
        if (p.isPassenger()) plus += value(p, "mounted_damage");
        return plus;
    }

    public static void onCrit(CriticalHitEvent event) {
        if (event.isCriticalHit() && event.getEntity() instanceof ServerPlayer p)
            event.setDamageMultiplier(event.getDamageMultiplier() + (float) value(p, "crit_damage"));
    }

    public static void onBlock(LivingShieldBlockEvent event) {
        if (event.getBlocked() && event.getEntity() instanceof ServerPlayer p && value(p, "riposte") > 0)
            p.getPersistentData().putLong(RIPOSTE, p.level().getGameTime() + 60);
    }

    public static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target instanceof ServerPlayer hurt) hurt.getPersistentData().putLong(HURT, hurt.level().getGameTime());
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || p == target || data(p).ranks().isEmpty()) return;
        Entity direct = event.getSource().getDirectEntity();
        if (direct == p) {
            double steal = value(p, "lifesteal");
            long now = p.level().getGameTime();
            if (steal > 0 && event.getNewDamage() > 0 && p.getPersistentData().getLong(STEAL) <= now) {
                p.getPersistentData().putLong(STEAL, now + LIFESTEAL_PAUSE);
                p.heal(Math.min(LIFESTEAL_CAP, (float) (event.getNewDamage() * steal)));
            }
        } else if (direct instanceof AbstractArrow arrow && !(direct instanceof ThrownTrident)) {
            int slow = (int) (value(p, "slow_shot") * 20);
            if (slow > 0) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slow, 1), p);
            if (arrow.pickup == AbstractArrow.Pickup.ALLOWED && p.getRandom().nextDouble() < value(p, "arrow_return")) {
                ItemStack back = arrow.getPickupItemStackOrigin().copyWithCount(1);
                if (!back.isEmpty()) p.getInventory().add(back);
            }
        }
    }

    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        if (dead instanceof ServerPlayer p) {
            if (saved(p, event)) event.setCanceled(true);
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer) && dead.getKillCredit() instanceof ServerPlayer credit) killer = credit;
        if (killer instanceof ServerPlayer p) {
            double glory = worth(dead, p);
            if (glory <= 0) return;
            gain(p, glory);
            double heal = value(p, "kill_heal"), fury = value(p, "frenzy");
            if (heal > 0) p.heal((float) heal);
            if (fury > 0) {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, (int) (fury * 20), 0, true, true));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (int) (fury * 20), 0, true, true));
            }
            return;
        }
        ServerPlayer lead = leader(killer, SHARE);
        if (lead != null) gain(lead, worth(dead, lead) * (SkillRules.SOLDIERS_SHARE + value(lead, "troop_glory")));
    }

    /** "Spiritus ultimus": once in a while a deadly blow leaves him standing. */
    private static boolean saved(ServerPlayer p, LivingDeathEvent event) {
        double pause = value(p, "last_stand");
        long now = p.level().getGameTime();
        var t = p.getPersistentData();
        if (pause <= 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || t.contains(LAST_STAND) && now < t.getLong(LAST_STAND)) return false;
        t.putLong(LAST_STAND, now + (long) (pause * 20));
        p.setHealth(4);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 3, false, true));
        p.level().playSound(null, p, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.1f);
        p.displayClientMessage(Component.translatable("rebuildrome.skill.last_stand").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /** Glory for this enemy; nothing for friends, own men, animals and monsters from spawners. */
    public static double worth(LivingEntity dead, ServerPlayer p) {
        String type = UnitOutfitter.type(dead);
        if (dead instanceof Mob m && (Integrations.units().owned(m) || m.getSpawnType() == MobSpawnType.SPAWNER)) return 0;
        if (type != null && dead.isAlliedTo(p)) return 0;
        var t = dead.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        if (type == null && dead.getPersistentData().contains(io.github.iixtapout.rebuildrome.bandits.BanditService.TAG)) type = "infantry";
        return SkillRules.glory(type, t.getBoolean("elite"), t.getBoolean("officer"), dead.getMaxHealth(), dead instanceof Enemy);
    }

    // ------------------------------------------------------------------ for other systems

    /** Percent off the recruiting price, and extra places in the legion. */
    public static int recruitDiscount(Player p) { return (int) Math.round(value(p, "recruit_discount")); }

    public static int armyLimit(Player p) { return (int) Math.round(value(p, "army_limit")); }

    /** Dev/tests/commands: sets glory directly. */
    public static void setGlory(ServerPlayer p, double glory) {
        set(p, new SkillData(Math.max(0, glory), data(p).ranks()));
    }
}
