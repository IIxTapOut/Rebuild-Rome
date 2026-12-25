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
import net.minecraft.world.entity.EntityType;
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

    /** Sums per player, kept as long as neither his data nor the tree changed (asked several times per blow). */
    private record Sums(SkillData data, Object tree, java.util.Map<String, Double> values) {}
    private static final java.util.Map<Player, Sums> SUMS = new java.util.WeakHashMap<>();

    /** Sum of an effect the player has learnt or earned. */
    public static double value(Player p, String effect) {
        if (!(p instanceof ServerPlayer)) return 0;
        return learnt(p, effect) + io.github.iixtapout.rebuildrome.rome.places.Boons.value(p, effect);
    }

    private static double learnt(Player p, String effect) {
        if (!RRConfig.SKILLS_ENABLED.get()) return 0;
        SkillData d = data(p);
        if (d.empty()) return 0;
        Object tree = SkillRegistry.INSTANCE.skills();
        Sums s = SUMS.get(p);
        if (s == null || s.data != d || s.tree != tree)
            SUMS.put(p, s = new Sums(d, tree, SkillRules.totals(SkillRegistry.INSTANCE.skills().values(), d.ranks(), d.deeds())));
        return s.values.getOrDefault(effect, 0.0);
    }

    /** An amount (denarii, reputation …) with the player's percentage for this effect on top; at least one more if it counts at all. */
    public static int more(Player p, String effect, int base) {
        double v = value(p, effect);
        return v <= 0 || base <= 0 ? base : base + Math.max(1, (int) Math.round(base * v));
    }

    static void set(ServerPlayer p, SkillData d) {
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
        var a = check(s, d);
        if (a != SkillRules.Answer.OK) return a;
        d = d.learn(id);
        if (s.active() && !d.slots().contains(id)) {                   // a new active skill takes the first free key
            int free = 0;
            while (free < SkillData.SLOTS && !d.slot(free).isEmpty()) free++;
            if (free < SkillData.SLOTS) d = d.bind(id, free);
        }
        set(p, d);
        ActiveSkills.sync(p);
        float room = p.getMaxHealth();
        applyAttributes(p);
        if (p.getMaxHealth() > room) p.heal(p.getMaxHealth() - room);
        p.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.1f);
        return a;
    }

    private static SkillRules.Answer check(Skill s, SkillData d) {
        var reg = SkillRegistry.INSTANCE;
        return SkillRules.check(s, reg.byId(s.branch()), d.ranks(), d.free(), d.points(), reg.branches());
    }

    /** The menu's right click: the active skill goes to the next key, after the last one it comes off. */
    public static void nextSlot(ServerPlayer p, String id) {
        Skill s = SkillRegistry.INSTANCE.skills().get(id);
        SkillData d = data(p);
        if (s == null || !s.active() || d.rank(s) < 1) return;
        int now = d.slots().indexOf(id);
        set(p, d.bind(id, now + 1 >= SkillData.SLOTS ? -1 : now + 1));
        ActiveSkills.sync(p);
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
        ActiveSkills.sync(p);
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
            int rank = RRConfig.SKILLS_ENABLED.get() ? d.rank(s) : 0;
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
            bt.putString("page", b.page());
            bt.putBoolean("way", b.way());
            bt.putInt("points", b.points());
            ListTag skills = new ListTag();
            for (Skill s : b.skills()) {
                CompoundTag st = new CompoundTag();
                st.putString("id", s.id());
                st.putInt("row", s.row());
                st.putInt("column", s.column());
                st.putString("icon", s.icon());
                st.putInt("ranks", s.ranks());
                st.putInt("rank", d.rank(s));
                st.putInt("cooldown", s.cooldown());
                st.putInt("slot", d.slots().indexOf(s.id()));
                st.putInt("gate", Math.max(0, b.gate(s.row()) - SkillRules.inBranch(b, d.ranks(), s.row())));
                if (s.earned()) {
                    st.putString("deed", s.deed());
                    st.putInt("done", (int) (double) d.deeds().getOrDefault(s.deed(), 0.0));
                    st.putInt("goal", SkillRules.goal(s, Math.min(s.ranks(), d.rank(s) + 1)));
                    st.putInt("before", SkillRules.goal(s, d.rank(s)));
                }
                st.putDouble("amount", s.amount());
                st.putString("unit", s.unit());
                st.putString("answer", check(s, d).name());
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
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        applyAttributes(p);
        ActiveSkills.sync(p);
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        applyAttributes(p);
        ActiveSkills.sync(p);
        if (!e.isEndConquered()) p.setHealth(p.getMaxHealth());
    }

    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) applyAttributes(p);
    }

    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || data(p).empty()) return;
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
        if (target instanceof ServerPlayer p && attacker != null && attacker != p && !data(p).empty()) {
            if (level.getRandom().nextDouble() < value(p, "dodge")) {
                event.setCanceled(true);
                level.playSound(null, p, SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8f, 1.4f);
                p.displayClientMessage(Component.translatable("rebuildrome.skill.dodged").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            m *= 1 - value(p, direct instanceof Projectile ? "missile_guard" : "melee_guard");
            if (p.isPassenger()) m *= 1 - value(p, "mounted_guard");
            var unit = attacker.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
            if (unit.getBoolean("elite") || unit.getBoolean("officer")) m *= 1 - value(p, "elite_guard");
            if (value(p, "crowd_guard") > 0 && ActiveSkills.foes(p, 6).size() >= 4) m *= 1 - value(p, "crowd_guard");
        } else if (attacker != null && attacker != target) {
            if (target.getControllingPassenger() instanceof ServerPlayer p) m *= 1 - value(p, "horse_guard");
            ServerPlayer lead = leader(target, LEAD);
            if (lead != null) m *= 1 - value(lead, "troop_guard");
        }
        if (attacker instanceof ServerPlayer p && target != p && !data(p).empty()) m *= 1 + dealt(level, p, target, direct);
        else if (attacker != null && attacker != target) {
            ServerPlayer lead = leader(attacker, LEAD);
            if (lead != null) m *= 1 + value(lead, "troop_damage");
        }
        if (m != 1) event.setAmount((float) (event.getAmount() * m));
    }

    /** What the player's skills add to a blow or shot of his. */
    private static double dealt(ServerLevel level, ServerPlayer p, LivingEntity target, Entity direct) {
        double plus = 0;
        WeaponClass weapon = weapon(p, direct);
        if (weapon != null) plus += value(p, weapon.effect());
        if (target.isPassenger() || target.isVehicle()) plus += value(p, "vs_mounted");
        if (target instanceof Enemy && UnitOutfitter.type(target) == null) plus += value(p, "monster_damage");
        if (direct == p) {
            plus += value(p, "melee_damage");
            if (value(p, "crowd_damage") > 0) plus += value(p, "crowd_damage") * Math.min(5, ActiveSkills.foes(p, 6).size());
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

    /** The weapon behind a blow or shot of the player, or null. */
    static WeaponClass weapon(ServerPlayer p, Entity direct) {
        if (direct == p) return WeaponClass.of(BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getPath());
        if (direct instanceof PilumEntity || direct instanceof ThrownTrident) return WeaponClass.SPEAR;
        return direct instanceof AbstractArrow ? WeaponClass.BOW : null;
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
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || p == target) return;
        Entity direct = event.getSource().getDirectEntity();
        if (event.getNewDamage() >= 1 && worth(target, p) > 0) Deeds.hit(p, weapon(p, direct));
        if (data(p).ranks().isEmpty()) return;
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
            Entity direct = event.getSource().getDirectEntity();
            Deeds.killed(p, dead, event.getSource().getEntity() == p ? weapon(p, direct) : null, direct instanceof Projectile);
            ActiveSkills.quicken(p, value(p, "cooldown_kill"));
            double heal = value(p, "kill_heal"), fury = value(p, "frenzy");
            if (heal > 0) p.heal((float) heal);
            if (fury > 0) {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, (int) (fury * 20), 0, true, true));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (int) (fury * 20), 0, true, true));
            }
            return;
        }
        ServerPlayer lead = leader(killer, SHARE);
        if (lead == null) return;
        double glory = worth(dead, lead);
        gain(lead, glory * (SkillRules.SOLDIERS_SHARE + value(lead, "troop_glory")));
        if (glory > 0) Deeds.count(lead, "led");
    }

    /** The player whose victory this is: he struck himself or led the men who did; null if nobody. */
    public static ServerPlayer victor(LivingEntity dead, net.minecraft.world.damagesource.DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer p) return p;
        return dead.getKillCredit() instanceof ServerPlayer credit ? credit : source.getEntity() == null ? null : leader(source.getEntity(), SHARE);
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
        boolean soldier = type != null || dead.getPersistentData().contains(io.github.iixtapout.rebuildrome.bandits.BanditService.TAG);
        AttributeInstance blow = dead.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        double glory = SkillRules.glory(soldier, "cavalry".equals(type) || "horse_archer".equals(type), t.getBoolean("officer"), t.getBoolean("elite"), dead instanceof Enemy,
                dead.getMaxHealth(), dead.getArmorValue(), blow == null ? 0 : blow.getValue());
        if (soldier) return glory;
        return Math.max(glory, dead instanceof Enemy ? SkillRules.special(EntityType.getKey(dead.getType()).getPath()) : 0) * RRConfig.MONSTER_GLORY.get();
    }

    // ------------------------------------------------------------------ for other systems

    /** Archers of the way "Venator": the bow is drawn faster (every so often one tick counts double). */
    public static void onDraw(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem)) return;
        double faster = value(p, "draw_speed");
        if (faster <= 0) return;
        int used = event.getItem().getUseDuration(p) - event.getDuration();
        if ((int) ((used + 1) * faster) > (int) (used * faster)) event.setDuration(event.getDuration() - 1);
    }

    /** The rider's skill makes the horse under him faster. */
    public static void onMount(net.neoforged.neoforge.event.entity.EntityMountEvent event) {
        if (!(event.getEntityMounting() instanceof ServerPlayer p) || !(event.getEntityBeingMounted() instanceof LivingEntity horse)) return;
        AttributeInstance speed = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "skill/horse_speed");
        speed.removeModifier(key);
        double v = value(p, "horse_speed");
        if (event.isMounting() && v > 0) speed.addTransientModifier(new AttributeModifier(key, v, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** A finished building of the player's colony brings glory, more to master builders. */
    public static void onBuilt(ServerLevel level, int colony) {
        for (ServerPlayer p : level.players())
            if (Integrations.colonies().isMember(level, colony, p)) gain(p, SkillRules.deedGlory("buildings") + value(p, "build_glory"));
    }

    /** Percent off the recruiting price, and extra places in the legion. */
    public static int recruitDiscount(Player p) { return (int) Math.round(value(p, "recruit_discount")); }

    public static int armyLimit(Player p) { return (int) Math.round(value(p, "army_limit")); }

    /** Dev/tests/commands: sets glory directly. */
    public static void setGlory(ServerPlayer p, double glory) {
        set(p, data(p).withGlory(Math.max(0, glory)));
    }
}
