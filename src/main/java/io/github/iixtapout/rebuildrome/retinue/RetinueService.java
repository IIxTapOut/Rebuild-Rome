package io.github.iixtapout.rebuildrome.retinue;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.empire.CityTierRegistry;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.field.CastraState;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.retinue.RetinueState.Companion;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Markings;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The player's retinue: two Praetorian bodyguards and his own horse. None of them can die; whoever would, is carried to
 * the nearest camp or town, mends there and comes back. See docs/systeme/gefolge.md.
 */
public final class RetinueService {
    private RetinueService() {}

    /** On the entity: {owner, id, generation}. */
    public static final String TAG = "rebuildrome_retinue";
    /** On a bodyguard's horse: {owner, id}. */
    public static final String MOUNT_TAG = "rebuildrome_guard_horse";
    private static final int NEW_HORSE = 1200;
    static final double STAY = 40;
    private static final int CALL_PAUSE = 60;
    /** Colours for crest, cloak, shield and caparison: dye name → cloth colour. */
    static final Map<String, String> COLORS = new java.util.LinkedHashMap<>();
    static {
        COLORS.put("purple", "5B1F6B");
        COLORS.put("red", "9E1B1B");
        COLORS.put("blue", "1F3F8F");
        COLORS.put("cyan", "16606A");
        COLORS.put("green", "2E6B1F");
        COLORS.put("orange", "B8601A");
        COLORS.put("white", "E8E2D0");
        COLORS.put("black", "2B2B2B");
    }

    private static final Map<UUID, Long> CALLED = new HashMap<>();
    /** Horses on their way to the player: until when. */
    private static final Map<UUID, Long> COMING = new HashMap<>();
    private static final Map<UUID, long[]> SWAP = new HashMap<>();

    // ------------------------------------------------------------------ who is it

    /** The companion this entity is, or null (also for outdated copies). */
    public static Companion of(Entity e) {
        if (e == null || e.getServer() == null || !e.getPersistentData().contains(TAG)) return null;
        CompoundTag t = e.getPersistentData().getCompound(TAG);
        Companion c = RetinueState.get(e.getServer()).of(t.getUUID("owner"), t.getString("id"));
        return c != null && c.generation == t.getInt("generation") ? c : null;
    }

    public static boolean is(Entity e) {
        return e.getPersistentData().contains(TAG);
    }

    /** The entity in the world if it is loaded. */
    public static LivingEntity live(MinecraftServer server, Companion c) {
        if (c.live == null) return null;
        for (ServerLevel l : server.getAllLevels())
            if (l.getEntity(c.live) instanceof LivingEntity e && !e.isRemoved()) return e;
        return null;
    }

    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }

    static ServerPlayer owner(MinecraftServer server, Companion c) { return server.getPlayerList().getPlayer(c.owner); }

    static void tell(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        if (p != null) p.displayClientMessage(Component.translatable("rebuildrome.retinue." + key, args).withStyle(color), false);
    }

    private static void hint(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("rebuildrome.retinue." + key, args).withStyle(ChatFormatting.GOLD), true);
    }

    // ------------------------------------------------------------------ body and snapshot

    /** Remembers the entity as it is now. */
    static void snapshot(Companion c, Entity e) {
        CompoundTag t = new CompoundTag();
        if (!e.saveAsPassenger(t)) return;
        t.remove("Passengers");
        t.remove("leash");
        c.body = t;
        if (e instanceof Mob m && !c.wounded() && c.def() != null && !c.def().horse()) c.follow = Integrations.units().following(m);
        RetinueState.get(e.getServer()).setDirty();
    }

    /** Takes the entity out of the world; the snapshot stays. */
    static void putAway(Companion c, LivingEntity e) {
        if (e.getVehicle() != null && e instanceof Mob m && c.mount != null) dismount(c, m);
        e.ejectPassengers();
        e.stopRiding();
        if (e.isSleeping()) e.stopSleeping();
        snapshot(c, e);
        e.discard();
        c.live = null;
        c.generation++;
        RetinueState.get(e.getServer()).setDirty();
    }

    /** Whether the player sits on something his guards should ride beside: any horse, or his own elephant. */
    static boolean mounted(ServerPlayer p) {
        Companion c = of(p.getVehicle());
        return p.getVehicle() instanceof AbstractHorse || c != null && c.def() != null && c.def().horse();
    }

    /** A new companion steps into the world. */
    static void enter(Companion c, Entity e) { mark(c, e); }

    private static void mark(Companion c, Entity e) {
        CompoundTag t = new CompoundTag();
        t.putUUID("owner", c.owner);
        t.putString("id", c.id);
        t.putInt("generation", c.generation);
        e.getPersistentData().put(TAG, t);
        c.live = e.getUUID();
    }

    /** Sets the companion down at a place, from the snapshot; any other copy of him becomes invalid. */
    static LivingEntity restore(ServerLevel level, Companion c, Vec3 at, float yaw) {
        CompoundTag t = c.body.copy();
        t.remove("Passengers");
        for (String k : List.of("SleepingX", "SleepingY", "SleepingZ")) t.remove(k);
        t.putUUID("UUID", UUID.randomUUID());
        t.putShort("Fire", (short) -1);
        t.putFloat("FallDistance", 0);
        t.putShort("HurtTime", (short) 0);
        t.putShort("DeathTime", (short) 0);
        t.putString("id", t.getString("id"));
        Entity e = EntityType.loadEntityRecursive(t, level, x -> {
            x.moveTo(at.x, at.y, at.z, yaw, 0);
            return x;
        });
        if (!(e instanceof LivingEntity body)) {
            RebuildRome.LOGGER.error("Retinue: no body for {}", c.id);
            return null;
        }
        LivingEntity old = live(level.getServer(), c);
        if (old != null) old.discard();
        c.generation++;
        mark(c, body);
        body.setDeltaMovement(Vec3.ZERO);
        if (body instanceof Mob m) {
            m.setPersistenceRequired();
            m.setTarget(null);
            m.setNoAi(false);
        }
        body.setPose(Pose.STANDING);
        body.setHealth(c.wounded() ? (float) Math.max(1, body.getMaxHealth() * RetinueRules.health(c.woundedAt, c.healedAt, now(level.getServer())))
                : Math.max(1, body.getHealth()));
        level.addFreshEntity(body);
        ServerPlayer p = owner(level.getServer(), c);
        if (p != null && p.getTeam() != null && !c.def().horse()) Integrations.factions().assignToFaction(body, p.getTeam().getName());
        dress(c, body);
        RetinueState.get(level.getServer()).setDirty();
        return body;
    }

    /** Attributes from rank and traits, and the name above the head. */
    static void dress(Companion c, LivingEntity e) {
        RetinueDefinition d = c.def();
        if (d == null) return;
        float share = e.getHealth() / e.getMaxHealth();
        if (d.horse()) Stable.nature(c, e);
        bonus(e, "generic.max_health", "level", d.growth() * (c.level() - 1), AttributeModifier.Operation.ADD_VALUE);
        bonus(e, "generic.max_health", "trait", c.trait(d.horse() ? "cor" : "robur"), AttributeModifier.Operation.ADD_VALUE);
        bonus(e, "generic.movement_speed", "trait", c.trait(d.horse() ? "pernicitas" : "celeritas"), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (d.horse()) {
            bonus(e, "generic.jump_strength", "trait", c.trait("saltus"), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            bonus(e, "generic.armor", "trait", c.trait("cutis"), AttributeModifier.Operation.ADD_VALUE);
            if (!(e instanceof AbstractHorse)) io.github.iixtapout.rebuildrome.people.People.set(e, Stable.gear(c));
        } else {
            CompoundTag unit = e.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
            if (!d.ability().isEmpty()) unit.putInt("maxAmmo", d.ammo() + (int) c.trait("pila"));
        }
        e.setHealth(Math.max(1, share * e.getMaxHealth()));
        e.setCustomName(Component.literal(c.name).withStyle(ChatFormatting.GOLD));
        e.setCustomNameVisible(!d.horse());
    }

    private static void bonus(LivingEntity e, String attribute, String key, double value, AttributeModifier.Operation op) {
        AttributeInstance a = attribute(e, attribute).orElse(null);
        if (a == null) return;
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "retinue/" + key);
        a.removeModifier(id);
        if (value != 0) a.addPermanentModifier(new AttributeModifier(id, value, op));
    }

    static Optional<AttributeInstance> attribute(LivingEntity e, String name) {
        return BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.withDefaultNamespace(name)).map(e::getAttribute);
    }

    static void base(LivingEntity e, Map<String, Double> attributes, boolean atLeast) {
        attributes.forEach((k, v) -> {
            AttributeInstance a = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse(k)).map(e::getAttribute).orElse(null);
            if (a != null) a.setBaseValue(atLeast ? Math.max(a.getBaseValue(), v) : v);
        });
    }

    /** His face, the same for as long as the player has him: Scaeva and Dentatus have their own, a gladiator keeps the one he had in the school. */
    public static String look(Companion c) {
        var d = c.def();
        return !c.face.isEmpty() ? c.face : d != null && d.freed() ? "gladiator#" + Math.floorMod(c.owner.hashCode(), 8) : "guard#" + 4 * Math.floorMod(d == null ? 0 : d.order(), 2);
    }

    /** Guards from before there were legends get their names, unless the player has given them one of his own. */
    public static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) for (Companion c : RetinueState.get(p.getServer()).of(p.getUUID())) christen(p, c);
    }

    public static void christen(ServerPlayer p, Companion c) {
        Legend l = c.legend.isEmpty() ? Legend.in(c.id, "") : null;
        if (l == null) return;
        c.legend = l.id();
        RetinueState.get(p.getServer()).setDirty();
        if (!l.replaces(c.name)) return;
        String was = c.name;
        rename(p.getServer(), c, l.called);
        tell(p, ChatFormatting.GOLD, "christened", was, c.name);
    }

    /** Puts on the gear of his rank in the player's colour. */
    static void equip(Companion c, Mob m) {
        io.github.iixtapout.rebuildrome.people.People.set(m, look(c));
        String hex = COLORS.getOrDefault(c.color, "5B1F6B");
        UnitOutfitter.equip(m, c.def().gearAt(c.level(), c.legend).stream().map(s -> s.replace("{dye}", c.color).replace("{hex}", hex)).toList());
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) m.setDropChance(slot, 0);
    }

    // ------------------------------------------------------------------ taking somebody on

    public enum Status { OK, OWNED, TIER, PLACE, COST, HORSE }

    /** Order of the highest city tier among the player's towns, −1 without a town. */
    public static int cityTier(ServerPlayer p) {
        int best = -1;
        ServerLevel level = p.getServer().overworld();
        for (var c : Integrations.colonies().colonies(level))
            if (Integrations.colonies().isMember(level, c.id(), p)) best = Math.max(best, CityTierService.tierOf(level, c).map(t -> t.order()).orElse(-1));
        return best;
    }

    static int colonyHere(ServerPlayer p) {
        var c = Integrations.colonies().colonyAt(p.serverLevel(), p.blockPosition());
        return c.isPresent() && Integrations.colonies().isMember(p.serverLevel(), c.get().id(), p) ? c.get().id() : -1;
    }

    private static Map<Item, Integer> price(CultureDefinition.Cost cost) {
        Map<Item, Integer> m = new java.util.LinkedHashMap<>();
        if (cost.denarii() > 0) m.put(RRRegistries.DENARIUS.get(), Pace.price(cost.denarii()));
        cost.items().forEach((id, n) -> BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> m.merge(i, Pace.price(n), Integer::sum)));
        return m;
    }

    private static int have(ServerPlayer p, int colony, Item item) {
        return p.getInventory().countItem(item) + (colony < 0 ? 0 : Integrations.colonies().countInStorage(p.serverLevel(), colony, item));
    }

    static Status status(ServerPlayer p, RetinueDefinition d) {
        if (RetinueState.get(p.getServer()).of(p.getUUID(), d.id()) != null) return Status.OWNED;
        if (d.horse()) return Status.HORSE;
        if (p.isCreative()) return Status.OK;
        if (cityTier(p) < d.cityTier()) return Status.TIER;
        int colony = colonyHere(p);
        if (colony < 0) return Status.PLACE;
        for (var e : price(d.cost()).entrySet()) if (have(p, colony, e.getKey()) < e.getValue()) return Status.COST;
        return Status.OK;
    }

    /** Recruits a bodyguard; pays from the pockets first, then from the town's warehouse. */
    public static Optional<Companion> hire(ServerPlayer p, String id) {
        RetinueDefinition d = RetinueRegistry.INSTANCE.byId(id);
        if (d == null || d.horse() || d.freed()) return Optional.empty();
        Status s = status(p, d);
        if (s != Status.OK) {
            tell(p, ChatFormatting.RED, "status." + s.name().toLowerCase(java.util.Locale.ROOT));
            return Optional.empty();
        }
        return join(p, d, Legend.in(id, ""), true, "", "");
    }

    private static Optional<RetinueDefinition> freedman() { return RetinueRegistry.INSTANCE.all().stream().filter(RetinueDefinition::freed).findFirst(); }

    /** A gladiator set free walks beside this player already. */
    public static boolean hasFreed(ServerPlayer p) { return freedman().map(d -> RetinueState.get(p.getServer()).of(p.getUUID(), d.id()) != null).orElse(true); }

    /**
     * A gladiator from the player's school becomes the third man at his side; he brings what he has learned, and the people call him after a famous man
     * who fought like him.
     *
     * @param kind his way of fighting, {@code face} the look he had in the school
     */
    public static boolean freed(ServerPlayer p, String name, double glory, String kind, String face) {
        if (hasFreed(p)) { tell(p, ChatFormatting.RED, "status.owned"); return false; }
        RetinueDefinition d = freedman().orElseThrow();
        var c = join(p, d, Legend.in(d.id(), kind), false, name, face);
        c.ifPresent(x -> {
            x.xp = Math.max(x.xp, glory);
            LivingEntity e = live(p.getServer(), x);
            if (e instanceof Mob m) { equip(x, m); dress(x, m); m.setHealth(m.getMaxHealth()); snapshot(x, m); }
        });
        return c.isPresent();
    }

    /** Somebody won over in Rome (docs/systeme/leibwache.md): he has had his price already. */
    public static Optional<Companion> sworn(ServerPlayer p, String id) {
        RetinueDefinition d = RetinueRegistry.INSTANCE.byId(id);
        return d == null || RetinueState.get(p.getServer()).of(p.getUUID(), id) != null ? Optional.empty() : join(p, d, Legend.in(id, ""), false, "oath", "");
    }

    /** @param pay he is paid for in the player's own town; {@code past} and {@code face}: see {@link Companion} */
    private static Optional<Companion> join(ServerPlayer p, RetinueDefinition d, Legend who, boolean pay, String past, String face) {
        String id = d.id();
        ServerLevel level = p.serverLevel();
        Vec3 at = placeNear(level, p, 3, 6, d.entity()).orElse(p.position());
        Entity e = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(d.entity())).spawn(level, BlockPos.containing(at), net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED);
        if (!(e instanceof Mob m)) return Optional.empty();
        if (!Integrations.units().hire(m, p)) {
            m.discard();
            tell(p, ChatFormatting.RED, "status.limit");
            return Optional.empty();
        }
        if (!p.isCreative() && pay) {
            int colony = colonyHere(p);
            for (var c : price(d.cost()).entrySet()) {
                int left = c.getValue() - take(p, c.getKey(), c.getValue());
                if (left > 0) Integrations.colonies().takeFromStorage(level, colony, c.getKey(), left);
            }
        }
        RetinueState st = RetinueState.get(p.getServer());
        Companion c = st.add(p.getUUID(), id);
        c.name = who != null ? who.called : d.names().get(level.getRandom().nextInt(d.names().size()));
        c.legend = who == null ? "" : who.id();
        c.past = past;
        c.face = face;
        st.of(p.getUUID()).stream().filter(o -> o != c).findFirst().ifPresent(o -> c.color = o.color);
        body(c, m);
        mark(c, m);
        m.setPersistenceRequired();
        Integrations.units().setPassive(m, false);
        Integrations.units().followOwner(m);
        snapshot(c, m);
        m.playSound(SoundEvents.ARMOR_EQUIP_GOLD.value(), 1, 0.8f);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, m.getX(), m.getY(1), m.getZ(), 40, 0.4, 0.8, 0.4, 0.2);
        tell(p, ChatFormatting.GOLD, "sworn", c.name);
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.guard", c.name, p.getGameProfile().getName());
        RebuildRome.LOGGER.info("{} took {} ({}) into his guard", p.getGameProfile().getName(), c.name, id);
        return Optional.of(c);
    }

    /** Makes a fresh recruit this guard: attributes, unit tag, gear. Also used for the picture in the menu. */
    static void body(Companion c, Mob m) {
        RetinueDefinition d = c.def();
        AttributeInstance hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        for (var a : BuiltInRegistries.ATTRIBUTE.holders().toList()) {                             // without the random strength of a recruit
            AttributeInstance x = m.getAttributes().hasAttribute(a) ? m.getAttribute(a) : null;
            if (x != null) for (AttributeModifier mod : List.copyOf(x.getModifiers())) x.removeModifier(mod);
        }
        if (hp != null) hp.setBaseValue(d.health());
        base(m, d.attributes(), false);
        CompoundTag t = new CompoundTag();
        t.putString("id", d.id());
        t.putString("type", d.type());
        t.putString("culture", "rebuildrome:roman");
        t.putBoolean("elite", true);
        if (!d.ability().isEmpty()) {
            t.putString("ability", d.ability());
            t.putInt("ammo", d.ammo());
            t.putInt("maxAmmo", d.ammo());
        }
        m.getPersistentData().put(UnitOutfitter.UNIT_KEY, t);
        equip(c, m);
        dress(c, m);
        m.setHealth(m.getMaxHealth());
    }

    static int take(ServerPlayer p, Item item, int count) {
        int taken = 0;
        var inv = p.getInventory();
        for (int s = 0; s < inv.getContainerSize() && taken < count; s++) {
            ItemStack st = inv.getItem(s);
            if (!st.is(item)) continue;
            int n = Math.min(count - taken, st.getCount());
            st.shrink(n);
            taken += n;
        }
        return taken;
    }

    /** The place in the retinue for this animal, or null if nobody rides such a thing. */
    static RetinueDefinition place(Entity animal) {
        String id = animal instanceof AbstractHorse ? "minecraft:horse" : BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()).toString();
        for (RetinueDefinition d : RetinueRegistry.INSTANCE.mounts()) if (d.animal().equals(id)) return d;
        return null;
    }

    /**
     * Makes the tamed animal the player rides his own; if he had tamed one before, a second press swaps it. Rank and name stay,
     * and so do the breeds he has bought: they only go back into the stable.
     */
    public static Optional<Companion> claim(ServerPlayer p, Mob h) {
        RetinueDefinition d = place(h);
        if (d == null) return Optional.empty();
        if (h instanceof AbstractHorse x ? !x.isTamed() : !(h instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame())) {
            hint(p, "horse.wild");
            return Optional.empty();
        }
        RetinueState st = RetinueState.get(p.getServer());
        Companion c = st.of(p.getUUID(), d.id());
        long now = now(p.getServer());
        if (c != null) {
            if (c.breed.isEmpty() || c.owns("")) {
                long[] asked = SWAP.get(p.getUUID());
                if (asked == null || now - asked[0] > 100 || asked[1] != h.getId()) {
                    SWAP.put(p.getUUID(), new long[]{now, h.getId()});
                    hint(p, "horse.swap", c.name);
                    return Optional.empty();
                }
                SWAP.remove(p.getUUID());
                Stable.saddle(p.getServer(), c, "");
                release(p, c);
            } else {                                                                    // the bought one goes into the stable, its harness goes on the new one
                LivingEntity old = live(p.getServer(), c);
                if (old != null) putAway(c, old);
                ItemStack harness = ItemStack.parseOptional(p.registryAccess(), c.body.getCompound("body_armor_item"));
                if (!harness.isEmpty() && h.isBodyArmorItem(harness)) {
                    if (h.getBodyArmorItem().isEmpty()) h.setBodyArmorItem(harness);
                    else p.getInventory().placeItemBackInInventory(harness);
                }
            }
        } else {
            c = st.add(p.getUUID(), d.id());
            c.name = h.hasCustomName() ? h.getCustomName().getString() : d.names().get(p.getRandom().nextInt(d.names().size()));
        }
        c.woundedAt = c.healedAt = 0;
        c.place = null;
        c.generation++;
        c.breed = "";
        c.used = now;
        mark(c, h);
        if (h instanceof AbstractHorse x) x.setOwnerUUID(p.getUUID());
        h.setPersistenceRequired();
        attribute(h, "generic.max_health").ifPresent(hp -> hp.setBaseValue(Math.max(hp.getBaseValue(), d.health())));
        base(h, d.attributes(), true);
        Stable.remember(c, h);
        dress(c, h);
        h.setHealth(h.getMaxHealth());
        snapshot(c, h);
        h.playAmbientSound();
        p.serverLevel().sendParticles(ParticleTypes.HEART, h.getX(), h.getY(1), h.getZ(), 8, 0.6, 0.4, 0.6, 0);
        tell(p, ChatFormatting.GOLD, "horse.own", c.name);
        return Optional.of(c);
    }

    /** The old horse becomes an ordinary tame one beside the player. */
    private static void release(ServerPlayer p, Companion c) {
        c.woundedAt = c.healedAt = 0;
        LivingEntity old = live(p.getServer(), c);
        if (old == null) old = restore(p.serverLevel(), c, placeNear(p.serverLevel(), p, 3, 8, c.def().animal()).orElse(p.position()), p.getYRot());
        if (old == null) return;
        old.getPersistentData().remove(TAG);
        for (String a : List.of("generic.max_health", "generic.movement_speed", "generic.jump_strength", "generic.armor"))
            for (String k : List.of("level", "trait")) bonus(old, a, k, 0, AttributeModifier.Operation.ADD_VALUE);
        c.live = null;
    }

    // ------------------------------------------------------------------ calling

    /** Key "own horse": makes the ridden animal the own one, or whistles for the one he rode last (sneaking: for the other). */
    public static void whistle(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) return;
        if (p.getVehicle() instanceof Mob h && place(h) != null) {
            Companion on = of(h);
            if (on != null) hint(p, "horse.riding", on.name);
            else claim(p, h);
            return;
        }
        List<Companion> own = new ArrayList<>(RetinueState.get(p.getServer()).of(p.getUUID()).stream().filter(c -> c.def() != null && c.def().horse()).toList());
        if (own.isEmpty()) {
            hint(p, "horse.none");
            return;
        }
        own.sort(java.util.Comparator.comparingLong((Companion c) -> -c.used));
        Companion c = own.size() > 1 && (p.isShiftKeyDown() || own.getFirst().wounded() && !own.get(1).wounded()) ? own.get(1) : own.getFirst();
        p.serverLevel().playSound(null, p, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.2f, 1.6f);
        call(p, c);
    }

    /** His bodyguards who follow him on foot and are within {@code range}. */
    public static List<LivingEntity> beside(ServerPlayer p, double range) {
        List<LivingEntity> out = new ArrayList<>();
        for (Companion c : RetinueState.get(p.getServer()).of(p.getUUID()))
            if (c.def() != null && !c.def().horse() && !c.wounded() && live(p.getServer(), c) instanceof Mob m && m.level() == p.level() && m.distanceTo(p) < range && Integrations.units().following(m)) out.add(m);
        return out;
    }

    /** Key "bodyguards": calls them to the player; if they are all with him, they hold their post here. */
    public static void guards(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) return;
        List<Companion> guards = RetinueState.get(p.getServer()).of(p.getUUID()).stream().filter(c -> c.def() != null && !c.def().horse()).toList();
        if (guards.isEmpty()) {
            hint(p, "guards.none");
            return;
        }
        List<LivingEntity> here = new ArrayList<>();
        boolean allHere = true;
        for (Companion c : guards) {
            if (c.wounded()) continue;
            LivingEntity e = live(p.getServer(), c);
            if (e instanceof Mob m && e.level() == p.level() && e.distanceTo(p) < 16 && Integrations.units().following(m)) here.add(e);
            else allHere = false;
        }
        if (allHere && !here.isEmpty()) {
            for (LivingEntity e : here) Integrations.units().holdPosition((Mob) e, e.blockPosition());
            for (LivingEntity e : here) of(e).follow = false;
            hint(p, "guards.hold");
            return;
        }
        for (Companion c : guards) call(p, c);
    }

    /** Brings one companion to the player; tells why not if he is wounded. */
    public static boolean call(ServerPlayer p, Companion c) {
        MinecraftServer server = p.getServer();
        if (c.wounded()) {
            long s = Math.max(1, (c.healedAt - now(server)) / 20);
            tell(p, ChatFormatting.YELLOW, c.placeName.isEmpty() ? "recovers" : "recovers_at", c.name, String.format("%d:%02d", s / 60, s % 60), c.placeName);
            return false;
        }
        Long last = CALLED.get(live(server, c) == null ? c.owner : c.live);
        LivingEntity there = live(server, c);
        boolean near = there != null && there.level() == p.level() && there.distanceTo(p) < 16;
        if (!near && last != null && now(server) - last < CALL_PAUSE && now(server) >= last) return false;
        LivingEntity e = bring(p, c);
        if (e == null) {
            hint(p, "no_room", c.name);
            return false;
        }
        CALLED.put(c.live, now(server));
        c.follow = true;
        if (c.def().horse() && e instanceof Mob h) {
            COMING.put(h.getUUID(), now(server) + 300);
            c.used = now(server);
            h.playAmbientSound();
        } else if (e instanceof Mob m) {
            Integrations.units().followOwner(m);
            hint(p, "guards.follow");
        }
        return true;
    }

    /** Moves him near the player: on foot if he is close, else he is set down at the edge of sight. */
    static LivingEntity bring(ServerPlayer p, Companion c) {
        LivingEntity e = live(p.getServer(), c);
        boolean horse = c.def() != null && c.def().horse();
        if (e != null && e.level() == p.level() && e.distanceTo(p) < (horse ? 32 : 16)) return e;
        String type = c.body.getString("id");
        Optional<Vec3> at = placeNear(p.serverLevel(), p, horse ? 12 : 4, horse ? 18 : 8, type);
        if (at.isEmpty()) return null;
        float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - at.get().x), p.getZ() - at.get().z));
        if (e instanceof Mob m && c.mount != null) dismount(c, m);
        if (e != null && e.level() == p.level()) {
            e.ejectPassengers();
            e.stopRiding();
            e.teleportTo(at.get().x, at.get().y, at.get().z);
            e.setYRot(yaw);
            e.fallDistance = 0;
            return e;
        }
        if (e != null) snapshot(c, e);
        return restore(p.serverLevel(), c, at.get(), yaw);
    }

    /** A free spot on solid ground the player can see (or right beside him), first behind him, near the wished distance. */
    static Optional<Vec3> placeNear(ServerLevel level, ServerPlayer p, double from, double most, String typeId) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(typeId));
        List<Double> radii = new ArrayList<>();
        for (double r = from; r <= most; r += 2) radii.add(r);
        for (double r = from - 1.5; r >= 1.5; r -= 1.5) radii.add(r);
        for (double r : radii)
            for (int i = 0; i < 16; i++) {
                double turn = (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 8 + Math.PI;     // behind him first, then round both sides
                double a = Math.toRadians(p.getYRot()) + turn;
                double x = Math.floor(p.getX() - Math.sin(a) * r) + 0.5, z = Math.floor(p.getZ() + Math.cos(a) * r) + 0.5;
                for (int k = 0; k <= 10; k++) {
                    int dy = k % 2 == 0 ? k / 2 : -(k + 1) / 2;
                    BlockPos pos = BlockPos.containing(x, p.getY() + dy, z);
                    if (!level.hasChunkAt(pos) || !free(level, type, pos)) continue;
                    Vec3 spot = Vec3.atBottomCenterOf(pos);
                    if (r > 3 && level.clip(new ClipContext(p.getEyePosition(), spot.add(0, 1.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
                    return Optional.of(spot);
                }
            }
        return Optional.empty();
    }

    private static boolean free(ServerLevel level, EntityType<?> type, BlockPos pos) {
        var below = level.getBlockState(pos.below());
        if (below.getCollisionShape(level, pos.below()).isEmpty() || below.is(net.minecraft.tags.BlockTags.LEAVES) || !level.getFluidState(pos).isEmpty()) return false;
        if (below.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK) || below.is(net.minecraft.world.level.block.Blocks.CACTUS) || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.FIRE)) return false;
        AABB box = type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return level.noCollision(box);
    }

    /** Sends him to rest: he leaves the world until he is called. */
    public static void dismiss(ServerPlayer p, Companion c) {
        if (c.wounded()) return;
        LivingEntity e = live(p.getServer(), c);
        if (e != null) {
            if (e.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY(0.5), e.getZ(), 12, 0.4, 0.5, 0.4, 0.02);
            putAway(c, e);
        } else {
            c.live = null;
            c.generation++;
        }
        c.follow = false;
        RetinueState.get(p.getServer()).setDirty();
        hint(p, "dismissed", c.name);
    }

    // ------------------------------------------------------------------ wounds

    /** He would have died: carried to the nearest camp or town of his master, where he mends. */
    static void wound(Companion c, LivingEntity e) {
        if (!(e.level() instanceof ServerLevel level) || c.wounded()) return;
        MinecraftServer server = level.getServer();
        ServerPlayer p = owner(server, c);
        level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY(0.5), e.getZ(), 25, 0.5, 0.6, 0.5, 0.03);
        level.playSound(null, e, !c.def().horse() ? SoundEvents.PLAYER_HURT : e instanceof AbstractHorse ? SoundEvents.HORSE_DEATH : SoundEvents.RAVAGER_STUNNED, SoundSource.NEUTRAL, 1, 0.8f);
        putAway(c, e);
        c.place = null;
        c.placeName = "";
        double best = Double.MAX_VALUE;
        boolean home = level == server.overworld();
        for (var camp : CastraState.get(server.overworld()).of(c.owner)) {
            double d = home ? camp.center().distSqr(e.blockPosition()) : 0;
            if (d < best) { best = d; c.place = camp.center(); c.placeName = camp.name(); }
        }
        if (p != null) for (var col : Integrations.colonies().colonies(server.overworld())) {
            if (!Integrations.colonies().isMember(server.overworld(), col.id(), p)) continue;
            double d = home ? col.center().distSqr(e.blockPosition()) : 0;
            if (d < best) { best = d; c.place = col.center(); c.placeName = col.name(); }
        }
        c.woundedAt = now(server);
        c.healedAt = c.woundedAt + RetinueRules.recovery(c.def().recovery() * RRConfig.RETINUE_RECOVERY.get(), c.place != null, c.trait("medicina"));
        c.healedAt = c.woundedAt + (long) ((c.healedAt - c.woundedAt) * io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.wound(io.github.iixtapout.rebuildrome.rome.experts.ExpertService.level(server.overworld(), c.owner, io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft.MEDICUS)));
        RetinueState.get(server).setDirty();
        long min = Math.max(1, Math.round((c.healedAt - c.woundedAt) / 1200.0));
        tell(p, ChatFormatting.YELLOW, c.place == null ? "wounded" : "wounded_at", c.name, min, c.placeName);
        RebuildRome.LOGGER.info("Retinue: {} wounded, recovers {} min at {}", c.name, min, c.placeName);
    }

    /** Lets a wounded companion be seen where he recovers. */
    private static void patient(MinecraftServer server, Companion c) {
        ServerLevel level = server.overworld();
        LivingEntity e = live(server, c);
        if (e == null) {
            if (c.place == null || !level.isPositionEntityTicking(c.place) || level.getNearestPlayer(c.place.getX(), c.place.getY(), c.place.getZ(), 64, false) == null) return;
            int side = c.def().order() * 2 - 2;
            BlockPos at = null;
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(c.body.getString("id")));
            search:
            for (int r = 3; r < 12; r++)
                for (int i = 0; i < 8; i++) {
                    int x = c.place.getX() + (int) Math.round(Math.cos(i * Math.PI / 4 + side) * r), z = c.place.getZ() + (int) Math.round(Math.sin(i * Math.PI / 4 + side) * r);
                    BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
                    if (Math.abs(top.getY() - c.place.getY()) < 6 && free(level, type, top)) { at = top; break search; }
                }
            if (at == null) return;
            e = restore(level, c, Vec3.atBottomCenterOf(at), side * 40);
            if (e == null) return;
            if (e instanceof Mob m && !c.def().horse()) {
                Integrations.units().holdPosition(m, at);                         // else he would go wherever his master is carried
                bed(level, c).ifPresent(m::startSleeping);
            }
        }
        if (!(e instanceof Mob m)) return;
        double share = RetinueRules.health(c.woundedAt, c.healedAt, now(server));
        m.setNoAi(true);
        m.setTarget(null);
        m.setHealth((float) Math.max(1, m.getMaxHealth() * share));
        if (m instanceof AbstractHorse h) h.setEating(share < 0.6);
        else if (c.def().horse()) return;
        else if (share < 0.6) m.setPose(Pose.SLEEPING);
        else up(m);
    }

    /** On his feet again, beside the bed if he lay in one. */
    private static void up(Mob m) {
        if (m.isSleeping()) m.stopSleeping();
        m.setPose(Pose.STANDING);
    }

    /** A free bed in the tents of the camp; the two guards take different ones. */
    private static Optional<BlockPos> bed(ServerLevel level, Companion c) {
        if (CastraState.get(level).at(c.place).isEmpty()) return Optional.empty();
        List<BlockPos> beds = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.place.offset(-14, -2, -14), c.place.offset(14, 4, 14))) {
            var s = level.getBlockState(p);
            if (s.getBlock() instanceof net.minecraft.world.level.block.BedBlock && s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD
                    && !s.getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED)) beds.add(p.immutable());
        }
        beds.sort(java.util.Comparator.comparingDouble(b -> b.distSqr(c.place)));
        return beds.isEmpty() ? Optional.empty() : Optional.of(beds.get(0));
    }

    private static void healed(MinecraftServer server, Companion c) {
        c.healedAt = 0;
        LivingEntity e = live(server, c);
        if (e instanceof Mob m) {
            m.setNoAi(false);
            if (!c.def().horse()) {
                up(m);
                Integrations.units().followOwner(m);
            }
            m.setHealth(m.getMaxHealth());
            snapshot(c, m);
        } else c.body.putFloat("Health", 1000);                          // capped by his maximum when he is set down
        c.follow = !c.def().horse();
        RetinueState.get(server).setDirty();
        tell(owner(server, c), ChatFormatting.GREEN, c.def().horse() ? "healed_horse" : "healed", c.name);
    }

    // ------------------------------------------------------------------ on horseback

    /** Does this horse still carry its guard? Copies from old chunks do not. */
    static boolean carries(Entity horse) {
        CompoundTag t = horse.getPersistentData().getCompound(MOUNT_TAG);
        Companion c = RetinueState.get(horse.getServer()).of(t.getUUID("owner"), t.getString("id"));
        return c != null && horse.getUUID().equals(c.mount);
    }

    /** The guards mount when their master does, and get off with him; a fallen horse is replaced after a minute. */
    public static void ride(ServerPlayer p) {
        boolean riding = mounted(p);
        long now = now(p.getServer());
        for (Companion c : RetinueState.get(p.getServer()).of(p.getUUID())) {
            if (c.def() == null || c.def().horse() || c.wounded() || !(live(p.getServer(), c) instanceof Mob m) || m.level() != p.level()) continue;
            boolean up = m.getVehicle() instanceof AbstractHorse h && h.getPersistentData().contains(MOUNT_TAG);
            if (!up && c.mount != null) {                                                         // shot from under him
                sendAway(p.serverLevel(), c, m);
                c.mountAt = now + NEW_HORSE;
            }
            if (riding && !up && !m.isPassenger() && Integrations.units().following(m) && now >= c.mountAt && m.distanceTo(p) < STAY) mount(p, c, m);
            else if (!riding && up) dismount(c, m);
            else if (up) {                                                                        // beside his master, unless there is somebody to fight
                boolean fights = m.getTarget() != null && m.getTarget().isAlive() && m.getTarget().distanceTo(m) < STAY;
                Goal in = GoalSwap.active(m);
                if (in instanceof EscortGoal && (fights || !Integrations.units().following(m))) GoalSwap.giveBack(m, EscortGoal.class);
                else if (in == null && !fights && Integrations.units().following(m)) GoalSwap.take(m, new EscortGoal(m, p, c.def().order() % 2 == 0 ? 1 : -1));
            }
        }
    }

    private static void mount(ServerPlayer p, Companion c, Mob m) {
        ServerLevel level = p.serverLevel();
        if (!level.noCollision(m, EntityType.HORSE.getSpawnAABB(m.getX(), m.getY() + 0.01, m.getZ()).expandTowards(0, 1.2, 0))) return;      // no room under a low roof
        RetinueDefinition.Mount look = c.def().mount();
        var horse = io.github.iixtapout.rebuildrome.military.Garrison.spawnHorse(level, m.blockPosition(), new java.util.Random(c.owner.hashCode()),
                look.armor().replace("{dye}", c.color));
        if (horse == null) return;
        horse.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 0);
        horse.setVariant(Variant.byId(look.coat()));
        AttributeInstance speed = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED), hp = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH),
                jump = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH);
        if (speed != null && p.getVehicle() instanceof AbstractHorse master)                        // keeps up with his master
            speed.setBaseValue(Math.max(0.27, master.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) * 1.1));
        if (hp != null) hp.setBaseValue(40 + 2 * c.level());
        if (jump != null) jump.setBaseValue(0.8);
        horse.setHealth(horse.getMaxHealth());
        CompoundTag t = new CompoundTag();
        t.putUUID("owner", c.owner);
        t.putString("id", c.id);
        horse.getPersistentData().put(MOUNT_TAG, t);
        c.mount = horse.getUUID();
        RetinueState.get(p.getServer()).setDirty();
        if (!m.startRiding(horse, true)) {
            horse.discard();
            c.mount = null;
            c.mountAt = now(p.getServer()) + 100;
            return;
        }
        horse.playSound(SoundEvents.HORSE_SADDLE, 0.7f, 1);
    }

    private static void dismount(Companion c, Mob m) {
        io.github.iixtapout.rebuildrome.military.cavalry.RiderService.off(m);
        GoalSwap.giveBack(m, EscortGoal.class);
        m.stopRiding();
        if (m.level() instanceof ServerLevel l) sendAway(l, c, m);
        if (c.follow) Integrations.units().followOwner(m);
    }

    /** A groom leads the horse away. */
    private static void sendAway(ServerLevel level, Companion c, Mob m) {
        if (c.mount != null && level.getEntity(c.mount) instanceof AbstractHorse h) {
            level.sendParticles(ParticleTypes.CLOUD, h.getX(), h.getY(0.5), h.getZ(), 8, 0.5, 0.5, 0.5, 0.02);
            h.discard();
        }
        c.mount = null;
        RetinueState.get(level.getServer()).setDirty();
    }

    // ------------------------------------------------------------------ every second

    static void second(MinecraftServer server, long tick) {
        for (Companion c : RetinueState.get(server).everybody()) {
            if (c.def() == null) continue;
            if (c.wounded()) {
                if (now(server) >= c.healedAt) healed(server, c);
                else patient(server, c);
                continue;
            }
            ServerPlayer p = owner(server, c);
            LivingEntity e = live(server, c);
            if (e instanceof Mob m && e.isAlive()) {
                if (!c.def().horse()) {
                    Integrations.units().tend(m);
                    if (p != null && !Integrations.units().isOwnedBy(m, c.owner)) Integrations.units().hire(m, p);
                    c.follow = Integrations.units().following(m);
                }
                if (tick % io.github.iixtapout.rebuildrome.military.recruit.Recovery.STEP == 0) io.github.iixtapout.rebuildrome.military.recruit.Recovery.rest(m);
                if (tick % 60 == 0 && c.trait("vigor") > 0) m.heal((float) c.trait("vigor"));
                if (tick % 200 == 0) snapshot(c, m);
            }
            // guards never stay behind: they turn up beside the player wherever he goes
            if (p != null && !c.def().horse() && c.follow && p.isAlive() && !p.isSpectator() && (p.onGround() || p.isPassenger())
                    && (e == null || e.level() != p.level() || e.distanceTo(p) > STAY)) {
                LivingEntity here = bring(p, c);
                if (here instanceof Mob m) Integrations.units().followOwner(m);
            }
        }
    }

    /** The horse trots up to the player. */
    static void coming(MinecraftServer server) {
        if (COMING.isEmpty()) return;
        long now = now(server);
        COMING.entrySet().removeIf(en -> {
            for (ServerLevel l : server.getAllLevels()) {
                if (!(l.getEntity(en.getKey()) instanceof Mob h)) continue;
                Companion c = of(h);
                ServerPlayer p = c == null ? null : owner(server, c);
                if (p == null || p.level() != l || h.isVehicle() || now > en.getValue() || h.distanceTo(p) < 2 + h.getBbWidth() / 1.4) {
                    h.getNavigation().stop();
                    return true;
                }
                if (now % 10 == 0) h.getNavigation().moveTo(p, h instanceof AbstractHorse ? 2.2 : 1.2);
                if (en.getValue() - now < 160 && h.getNavigation().isDone()) {          // no way: he is simply there
                    placeNear(l, p, 2 + h.getBbWidth() / 2, 5 + h.getBbWidth(), c.def().animal()).ifPresent(v -> h.teleportTo(v.x, v.y, v.z));
                    return true;
                }
                return false;
            }
            return true;
        });
    }

    static void clear() {
        CALLED.clear();
        COMING.clear();
        SWAP.clear();
    }

    // ------------------------------------------------------------------ ranks, traits, looks

    /** Experience; a new rank brings a point, more health and from time to time new gear. */
    public static void gain(MinecraftServer server, Companion c, double xp) {
        if (xp <= 0 || c.def() == null) return;
        int before = c.level();
        c.xp += xp * RRConfig.RETINUE_XP.get();
        RetinueState.get(server).setDirty();
        int after = c.level();
        if (after == before) return;
        LivingEntity e = live(server, c);
        if (e != null) {
            if (e instanceof Mob m && c.def().stage(after) > c.def().stage(before)) equip(c, m);
            dress(c, e);
            e.setHealth(e.getMaxHealth());
            if (e.level() instanceof ServerLevel l) {
                l.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY(1), e.getZ(), 16, 0.5, 0.6, 0.5, 0);
                l.playSound(null, e, SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.7f, 1.2f);
            }
            snapshot(c, e);
        }
        tell(owner(server, c), ChatFormatting.GOLD, "rank", c.name, after);
    }

    public static RetinueRules.Answer answer(Companion c, RetinueDefinition.Trait t) {
        return RetinueRules.check(t.ranks(), t.level(), c.ranks.getOrDefault(t.id(), 0), c.level(), RetinueRules.free(c.level(), c.ranks));
    }

    public static RetinueRules.Answer learn(MinecraftServer server, Companion c, String trait) {
        var t = c.def() == null ? null : c.def().trait(trait);
        if (t == null) return RetinueRules.Answer.MAXED;
        var a = answer(c, t);
        if (a == RetinueRules.Answer.OK) {
            c.ranks.merge(trait, 1, Integer::sum);
            changed(server, c);
        }
        return a;
    }

    /** Takes a rank back; training a different way costs nothing. */
    public static void unlearn(MinecraftServer server, Companion c, String trait) {
        int r = c.ranks.getOrDefault(trait, 0);
        if (r <= 0) return;
        if (r == 1) c.ranks.remove(trait);
        else c.ranks.put(trait, r - 1);
        changed(server, c);
    }

    private static void changed(MinecraftServer server, Companion c) {
        LivingEntity e = live(server, c);
        if (e != null) {
            dress(c, e);
            snapshot(c, e);
        }
        RetinueState.get(server).setDirty();
    }

    public static void rename(MinecraftServer server, Companion c, String name) {
        String n = net.minecraft.util.StringUtil.filterText(name).trim();
        if (n.isEmpty()) return;
        c.name = n.length() > 24 ? n.substring(0, 24) : n;
        changed(server, c);
    }

    /** The colour of crest, cloak and shield, or of the horse's caparison. */
    public static void recolor(MinecraftServer server, Companion c, String color) {
        if (!COLORS.containsKey(color)) return;
        c.color = color;
        LivingEntity e = live(server, c);
        if (e instanceof Horse h) paint(h, color);
        else if (e instanceof Mob m && !c.def().horse()) equip(c, m);
        changed(server, c);
    }

    private static void paint(Horse h, String color) {
        ItemStack armor = h.getBodyArmorItem();
        if (armor.isEmpty()) return;
        ItemStack fresh = armor.copy();
        if (BuiltInRegistries.ITEM.getKey(armor.getItem()).getNamespace().equals("magistuarmory")) {
            ItemStack like = UnitOutfitter.stack(BuiltInRegistries.ITEM.getKey(armor.getItem()) + "@" + color + ";border/yellow;magistuarmory:eagle/yellow");
            fresh.copyFrom(like, net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.core.component.DataComponents.BANNER_PATTERNS);
        } else if (armor.is(net.minecraft.world.item.Items.LEATHER_HORSE_ARMOR))
            fresh.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(Integer.parseInt(COLORS.get(color), 16), true));
        h.setBodyArmorItem(fresh);
    }

    /** Next coat ({@code markings}: next white marks). */
    public static void coat(MinecraftServer server, Companion c, boolean markings) {
        if (!(live(server, c) instanceof Horse h)) return;
        int v = h.getVariant().getId(), m = h.getMarkings().getId();
        if (markings) m = (m + 1) % Markings.values().length;
        else v = (v + 1) % Variant.values().length;
        Stable.coat(h, v & 255 | m << 8 & 65280);
        dress(c, h);
        snapshot(c, h);
    }

    /** Gear and strength anew, e.g. after the rank was set by hand. */
    public static void refresh(MinecraftServer server, Companion c) {
        if (live(server, c) instanceof Mob m) {
            if (!c.def().horse()) equip(c, m);
            dress(c, m);
            m.setHealth(m.getMaxHealth());
            snapshot(c, m);
        }
    }

    /** Name of the city tier a definition asks for. */
    public static String tierKey(RetinueDefinition d) {
        return CityTierRegistry.INSTANCE.byOrder(d.cityTier()).map(t -> t.translationKey()).orElse("");
    }

    static Map<Item, int[]> priceTag(ServerPlayer p, RetinueDefinition d) {
        int colony = colonyHere(p);
        Map<Item, int[]> m = new java.util.LinkedHashMap<>();
        price(d.cost()).forEach((i, n) -> m.put(i, new int[]{n, have(p, colony, i)}));
        return m;
    }
}
