package io.github.iixtapout.rebuildrome.military.veteran;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentRules;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.retinue.RetinueService;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;
import java.util.Optional;

/**
 * Soldiers of the player who survive become better: Tiro → Miles → Veteranus → Evocatus. A Veteranus of the line moves up
 * into the next unit (Hastatus → Princeps → Triarius) with its gear, if the town may raise it. See docs/systeme/veteranen.md.
 */
public final class VeteranService {
    private VeteranService() {}

    /** On the soldier: {xp, name, bare (helmet as issued)}. */
    public static final String TAG = "rebuildrome_veteran";
    private static final double NEAR = 16;
    private static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "veteran");
    private static final String[] NAMES = {"Titus", "Gaius", "Lucius", "Marcus", "Quintus", "Publius", "Aulus", "Sextus", "Decimus", "Servius", "Appius", "Gnaeus",
            "Manius", "Spurius", "Numerius", "Tiberius", "Vibius", "Cassius", "Varro", "Rufus", "Longus", "Paullus", "Crassus", "Niger", "Celsus", "Macer"};

    /** A soldier the player recruited or hired (no bodyguard). */
    public static boolean counts(Entity e) {
        return e instanceof Mob m && m.getPersistentData().contains(UnitOutfitter.UNIT_KEY) && !RetinueService.is(m) && Integrations.units().owned(m)
                && !m.getPersistentData().contains("rebuildrome_borrowed_until");
    }

    public static double xp(Entity e) { return e.getPersistentData().getCompound(TAG).getDouble("xp"); }

    public static int rank(Entity e) { return VeteranRules.rank(xp(e)); }

    private static CompoundTag tag(Entity e) {
        var d = e.getPersistentData();
        if (!d.contains(TAG)) d.put(TAG, new CompoundTag());
        return d.getCompound(TAG);
    }

    private static ServerPlayer owner(Mob m) {
        if (!(m.level() instanceof ServerLevel l)) return null;
        for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) if (Integrations.units().isOwnedBy(m, p.getUUID())) return p;
        return null;
    }

    // ------------------------------------------------------------------ fighting

    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide) return;
        double m = 1;
        Entity by = event.getSource().getEntity();
        if (by != null && by.getPersistentData().contains(TAG) && counts(by)) m *= VeteranRules.dealt(rank(by));
        if (event.getEntity().getPersistentData().contains(TAG) && counts(event.getEntity())) m *= VeteranRules.taken(rank(event.getEntity()));
        if (m != 1) event.setAmount((float) (event.getAmount() * m));
    }

    /** A victory: all of it for who won it, a share for the comrades around. */
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        if (counts(dead) && rank(dead) >= VeteranRules.PROMOTION) {
            ServerPlayer p = owner((Mob) dead);
            if (p != null) p.sendSystemMessage(Component.translatable("rebuildrome.veteran.fallen", dead.getName()).withStyle(ChatFormatting.GRAY));
            return;
        }
        Entity killer = event.getSource().getEntity();
        ServerPlayer p = killer instanceof ServerPlayer sp ? sp : killer instanceof Mob m && Integrations.units().owned(m) ? owner(m) : null;
        if (p == null) return;
        double worth = SkillService.worth(dead, p);
        if (worth <= 0) return;
        for (Mob m : level.getEntitiesOfClass(Mob.class, dead.getBoundingBox().inflate(NEAR), m -> m.isAlive() && counts(m) && Integrations.units().isOwnedBy(m, p.getUUID())))
            gain(m, m == killer ? worth : worth * VeteranRules.COMRADES, p);
        if (killer instanceof Mob k && counts(k) && k.distanceToSqr(dead) > NEAR * NEAR) gain(k, worth, p);
    }

    /** Adds experience; tells his master about a new rank and moves him up if it is time. Returns him, or the man he became. */
    public static Mob gain(Mob m, double xp, ServerPlayer p) {
        if (xp <= 0 || !m.isAlive()) return m;
        CompoundTag t = tag(m);
        double before = t.getDouble("xp"), after = before + xp * RRConfig.RETINUE_XP.get();
        t.putDouble("xp", after);
        int rank = VeteranRules.rank(after);
        if (rank == VeteranRules.rank(before)) return m;
        Mob now = m;
        if (rank >= VeteranRules.PROMOTION) {
            var next = next(m, p);
            if (next.isPresent()) now = moveUp(m, next.get(), p);
        }
        distinguish(now);
        now.setHealth(now.getMaxHealth());
        if (now.level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER, now.getX(), now.getY(1), now.getZ(), 10, 0.4, 0.5, 0.4, 0);
            l.playSound(null, now, SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.4f, 1.4f);
        }
        if (p != null && (rank >= VeteranRules.PROMOTION)) p.sendSystemMessage((now == m && !changed(now, t) ? Component.translatable("rebuildrome.veteran.rank", now.getName(),
                Component.translatable("rebuildrome.veteran." + VeteranRules.id(rank))) : Component.translatable("rebuildrome.veteran.promoted", now.getName())).withStyle(ChatFormatting.GOLD));
        return now;
    }

    /** Experience from the training ground; brings the rank Miles, but nobody is promoted there. */
    public static void practise(Mob m, double xp) {
        if (xp <= 0 || !counts(m)) return;
        CompoundTag t = tag(m);
        double before = t.getDouble("xp");
        t.putDouble("xp", before + xp * RRConfig.RETINUE_XP.get());
        if (VeteranRules.rank(before + xp * RRConfig.RETINUE_XP.get()) > VeteranRules.rank(before)) distinguish(m);
    }

    /** Whether he just moved up without changing his body (then his experience was set back). */
    private static boolean changed(Mob m, CompoundTag t) {
        boolean c = t.getBoolean("moved");
        tag(m).remove("moved");
        return c;
    }

    // ------------------------------------------------------------------ moving up

    private static Optional<CultureDefinition.UnitRole> role(CultureDefinition c, String id) {
        return c.unitRoles().stream().filter(r -> r.id().equals(id)).findFirst();
    }

    /** The unit he would move up into, if there is one and his town may raise it. */
    static Optional<CultureDefinition.UnitRole> next(Mob m, ServerPlayer p) {
        CompoundTag unit = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        if (unit.getString("culture").isEmpty()) return Optional.empty();
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.parse(unit.getString("culture")));
        var own = culture.flatMap(c -> role(c, unit.getString("id")));
        if (own.isEmpty() || own.get().next().isEmpty()) return Optional.empty();
        var next = role(culture.get(), own.get().next());
        CompoundTag army = m.getPersistentData().getCompound(RecruitmentService.ARMY_KEY);
        if (next.isEmpty() || !army.contains("colony") || !(m.level() instanceof ServerLevel l)) return next;
        int tier = EmpireState.get(l.getServer().overworld()).tierOrder(army.getInt("colony"));
        return tier < 0 || tier >= RecruitmentRules.requiredTierOrder(next.get().minTier()) ? next : Optional.empty();
    }

    /** New gear and name; a man of another kind of body (light foot → legionary) is replaced by one. */
    private static Mob moveUp(Mob m, CultureDefinition.UnitRole to, ServerPlayer p) {
        ServerLevel level = (ServerLevel) m.level();
        CompoundTag t = tag(m).copy();
        t.putDouble("xp", VeteranRules.needed(VeteranRules.STARTS_AS));
        t.remove("bare");
        CompoundTag army = m.getPersistentData().getCompound(RecruitmentService.ARMY_KEY).copy();
        Mob now = m;
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).equals(to.entity())) {
            if (p == null) return m;
            Entity e = BuiltInRegistries.ENTITY_TYPE.get(to.entity()).spawn(level, m.blockPosition(), MobSpawnType.CONVERSION);
            if (!(e instanceof Mob fresh)) return m;
            boolean follows = Integrations.units().following(m);
            Integrations.units().dismiss(m, p);                              // makes room among the player's men first
            if (!Integrations.units().hire(fresh, p)) {
                fresh.discard();
                Integrations.units().hire(m, p);
                return m;
            }
            fresh.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 0);
            if (follows) Integrations.units().followOwner(fresh);
            else Integrations.units().holdPosition(fresh, m.blockPosition());
            if (army.contains("colony")) {
                EmpireState st = EmpireState.get(level);
                st.removeSoldier(army.getInt("colony"), m.getUUID());
                st.addSoldier(army.getInt("colony"), fresh.getUUID());
            }
            m.discard();
            now = fresh;
        } else for (EquipmentSlot s : EquipmentSlot.values()) if (s.isArmor()) now.setItemSlot(s, ItemStack.EMPTY);
        UnitOutfitter.outfit(now, to, level.getRandom().nextLong());
        now.setPersistenceRequired();
        t.putBoolean("moved", true);
        now.getPersistentData().put(TAG, t);
        if (army.contains("colony")) {
            army.putString("role", to.id());
            now.getPersistentData().put(RecruitmentService.ARMY_KEY, army);
        }
        RebuildRome.LOGGER.debug("Veteran moved up to {}", to.id());
        return now;
    }

    // ------------------------------------------------------------------ what one sees

    /** Name with stars, a little more health, a wreath on the helmet from Veteranus on. */
    public static void distinguish(Mob m) {
        CompoundTag t = tag(m), unit = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        int rank = rank(m);
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, VeteranRules.HEALTH * rank, AttributeModifier.Operation.ADD_VALUE));
        if (t.getString("name").isEmpty() && rank >= 1) t.putString("name", NAMES[m.getRandom().nextInt(NAMES.length)]);
        MutableComponent role = Component.translatable("rebuildrome.unit." + unit.getString("id"));
        m.setCustomName(rank == 0 ? role : Component.literal("★".repeat(rank) + " ").withStyle(ChatFormatting.GOLD).append(Component.translatable("rebuildrome.veteran.name",
                t.getString("name"), role).withStyle(ChatFormatting.WHITE)));
        ItemStack helmet = m.getItemBySlot(EquipmentSlot.HEAD);
        if (rank >= 2 && !helmet.isEmpty() && t.getInt("wreath") != rank) {
            var wreath = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(rank == 2 ? "antiquelegacy:laurel_wreath_decoration" : "antiquelegacy:golden_laurel_wreath_decoration"));
            if (wreath.isPresent()) {
                if (!t.contains("bare")) t.put("bare", helmet.save(m.registryAccess()));
                ItemStack fresh = ItemStack.parseOptional(m.registryAccess(), t.getCompound("bare"));
                if (!fresh.isEmpty() && Integrations.gear().decorate(fresh, new ItemStack(wreath.get()))) m.setItemSlot(EquipmentSlot.HEAD, fresh);
                t.putInt("wreath", rank);
            }
        }
    }

    /** Everyone who marched in the triumph remembers it. */
    public static void triumph(List<Mob> men, ServerPlayer p) {
        for (Mob m : List.copyOf(men)) if (counts(m)) gain(m, VeteranRules.TRIUMPH, p);
    }
}
