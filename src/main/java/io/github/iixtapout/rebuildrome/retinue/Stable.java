package io.github.iixtapout.rebuildrome.retinue;

import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.hunt.BeastKind;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.retinue.RetinueState.Companion;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.trade.market.CityMarket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * The player's stable: breeds he has bought and the animal he tamed himself. There is one own horse (and one own elephant) with
 * a name and a rank; which breed stands under the saddle can be changed at any time, and nothing bought is ever lost.
 */
public final class Stable {
    private Stable() {}

    /** The own, tamed animal in {@link Companion#stable}. */
    static final String OWN = "own";
    private static final int VILLAGE = 72;

    public enum Status { OK, OWNED, AFTER, PLACE, TIER, WAR, COST }

    /** Who sells here: the market of the own city (colony ≥ 0) or a village; factor on the list price, 0 = will not sell. */
    record Seller(int colony, double factor, String name) {}

    /** Who sells this breed where the player stands, or null. */
    static Seller seller(ServerPlayer p, MountBreed b) {
        ServerLevel level = p.serverLevel();
        int colony = RetinueService.colonyHere(p);
        if (colony >= 0 && CityMarket.site(level, colony).isPresent()) return new Seller(colony, CityMarket.factor(p, colony), "");
        if (level != p.getServer().overworld()) return null;
        var s = SettlementManager.get(level).nearest(p.blockPosition(), VILLAGE);
        if (s.isEmpty() || !b.peoples().contains(s.get().culture())) return null;
        double f = DiplomacyRules.priceFactor(DiplomacyService.relation(p, s.get()));
        if (DiplomacyService.playerFaction(p).map(x -> x.equals(s.get().factionId())).orElse(false)) f = 0.75;
        return new Seller(-1, f * MountBreed.AT_THE_SOURCE * RRConfig.PRICE_FACTOR.get(), s.get().name());
    }

    /** What it costs here; elsewhere the list price. */
    static int cost(ServerPlayer p, MountBreed b) {
        Seller s = seller(p, b);
        return b.cost(s == null || s.factor <= 0 ? RRConfig.PRICE_FACTOR.get() : s.factor);
    }

    static int denarii(ServerPlayer p) {
        int colony = RetinueService.colonyHere(p);
        return p.getInventory().countItem(RRRegistries.DENARIUS.get()) + (colony < 0 ? 0 : Integrations.colonies().countInStorage(p.serverLevel(), colony, RRRegistries.DENARIUS.get()));
    }

    public static Status status(ServerPlayer p, MountBreed b) {
        Companion c = RetinueState.get(p.getServer()).of(p.getUUID(), b.mount());
        if (c != null && c.owns(b.id())) return Status.OWNED;
        if (!b.after().isEmpty() && (c == null || !c.owns(b.after()))) return Status.AFTER;
        if (animal(b.mount()) == null) return Status.PLACE;
        if (p.isCreative()) return Status.OK;
        Seller s = seller(p, b);
        if (s == null) return Status.PLACE;
        if (s.factor <= 0) return Status.WAR;
        if (s.colony >= 0 && RetinueService.cityTier(p) < b.cityTier()) return Status.TIER;
        return denarii(p) < b.cost(s.factor) ? Status.COST : Status.OK;
    }

    private static EntityType<?> animal(String mount) {
        var d = RetinueRegistry.INSTANCE.byId(mount);
        return d == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(d.animal())).orElse(null);
    }

    // ------------------------------------------------------------------ buying

    /** Pays, puts the new breed into the stable and saddles it at once. */
    public static Status buy(ServerPlayer p, String id) {
        MountBreed b = MountBreed.Registry.INSTANCE.byId(id);
        if (b == null) return Status.PLACE;
        Status status = status(p, b);
        if (status != Status.OK) return status;
        RetinueState st = RetinueState.get(p.getServer());
        Companion c = st.of(p.getUUID(), b.mount());
        boolean first = c == null;
        if (first) {
            LivingEntity e = fresh(p, b);
            if (e == null) return Status.PLACE;
            c = st.add(p.getUUID(), b.mount());
            var names = c.def().names();
            c.name = names.get(p.getRandom().nextInt(names.size()));
            RetinueState.Companion other = c;
            st.of(p.getUUID()).stream().filter(o -> o != other).findFirst().ifPresent(o -> other.color = o.color);
            c.breed = id;
            c.stable.put(id, new CompoundTag());
            RetinueService.enter(c, e);
            look(c, e);
            RetinueService.dress(c, e);
            e.setHealth(e.getMaxHealth());
            RetinueService.snapshot(c, e);
        }
        if (!p.isCreative()) {
            Seller s = seller(p, b);
            int left = b.cost(s.factor) - RetinueService.take(p, RRRegistries.DENARIUS.get(), b.cost(s.factor));
            if (left > 0) Integrations.colonies().takeFromStorage(p.serverLevel(), s.colony, RRRegistries.DENARIUS.get(), left);
        }
        if (!first) saddle(p.getServer(), c, id);
        c.used = p.getServer().overworld().getGameTime();
        st.setDirty();
        if (!c.wounded()) RetinueService.call(p, c);
        RetinueService.tell(p, net.minecraft.ChatFormatting.GOLD, b.after().isEmpty() ? "bought" : "bought_armor", net.minecraft.network.chat.Component.translatable("rebuildrome.mount." + id), c.name);
        io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.info("{} bought the mount {}", p.getGameProfile().getName(), id);
        return Status.OK;
    }

    private static LivingEntity fresh(ServerPlayer p, MountBreed b) {
        ServerLevel level = p.serverLevel();
        EntityType<?> type = animal(b.mount());
        if (type == null || !(type.create(level) instanceof Mob m)) return null;
        Vec3 at = RetinueService.placeNear(level, p, 5, 12, BuiltInRegistries.ENTITY_TYPE.getKey(type).toString()).orElse(p.position());
        m.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
        tame(m, p);
        m.setPersistenceRequired();
        level.addFreshEntity(m);
        return m;
    }

    /** Tame, full grown and with a saddle on. */
    static void tame(Mob m, ServerPlayer p) {
        if (m instanceof AbstractHorse h) {
            h.setTamed(true);
            h.setOwnerUUID(p.getUUID());
            if (h.isSaddleable() && !h.isSaddled()) h.equipSaddle(new ItemStack(Items.SADDLE), null);
        } else if (m instanceof TamableAnimal t) {
            BeastKind.dress(m, "{Age:0,Saddled:1b,Items:[{Slot:25b,id:\"minecraft:saddle\",count:1}]}");
            t.setTame(true, true);
            t.setOwnerUUID(p.getUUID());
        }
    }

    // ------------------------------------------------------------------ changing the saddle

    /** Puts another breed from the stable under the saddle; the one before keeps its coat. */
    public static boolean saddle(MinecraftServer server, Companion c, String id) {
        if (c.def() == null || !c.def().horse() || c.breed.equals(id) && c.owns(id)) return false;
        if (id.isEmpty() ? !c.owns("") : MountBreed.Registry.INSTANCE.byId(id) == null) return false;
        with(server, c, e -> {
            if (c.breed.isEmpty() && !c.owns("")) remember(c, e);               // from before there was a stable
            keepCoat(c, e);
            if (!c.owns(id)) c.stable.put(id, new CompoundTag());
            c.breed = id;
            look(c, e);
            RetinueService.dress(c, e);
        });
        RetinueState.get(server).setDirty();
        return true;
    }

    /** What the tamed animal is by nature. */
    static void remember(Companion c, LivingEntity e) {
        CompoundTag t = new CompoundTag();
        t.putDouble("health", e.getAttributeBaseValue(Attributes.MAX_HEALTH));
        for (String a : List.of("movement_speed", "jump_strength", "armor")) RetinueService.attribute(e, "generic." + a).ifPresent(x -> t.putDouble(a, x.getBaseValue()));
        c.stable.put(OWN, t);
        keepCoat(c, e);
    }

    private static void keepCoat(Companion c, LivingEntity e) {
        String key = c.breed.isEmpty() ? OWN : c.breed;
        if (e instanceof Horse h && c.stable.contains(key)) c.stable.getCompound(key).putInt("coat", h.getVariant().getId() | h.getMarkings().getId() << 8);
    }

    /** Coat of the breed, or the one he chose for it. */
    private static void look(Companion c, LivingEntity e) {
        CompoundTag t = c.stable.getCompound(c.breed.isEmpty() ? OWN : c.breed);
        MountBreed b = c.breed();
        if (e instanceof Horse h) coat(h, t.contains("coat") ? t.getInt("coat") : b == null ? h.getVariant().getId() : b.coat() | b.markings() << 8);
    }

    static void coat(Horse h, int variant) {
        CompoundTag t = new CompoundTag();
        h.addAdditionalSaveData(t);
        t.putInt("Variant", variant);
        h.readAdditionalSaveData(t);
    }

    /** Strength of the breed, before rank and training. */
    static void nature(Companion c, LivingEntity e) {
        MountBreed b = c.breed();
        if (b != null) {
            RetinueService.base(e, java.util.Map.of("minecraft:generic.max_health", b.health()), false);
            RetinueService.base(e, b.attributes(), false);
        } else if (c.owns("")) {
            CompoundTag t = c.stable.getCompound(OWN);
            RetinueService.attribute(e, "generic.max_health").ifPresent(x -> x.setBaseValue(t.getDouble("health")));
            for (String a : List.of("movement_speed", "jump_strength", "armor"))
                if (t.contains(a)) RetinueService.attribute(e, "generic." + a).ifPresent(x -> x.setBaseValue(t.getDouble(a)));
        }
    }

    /** Changes the animal wherever it is: in the world, or in the saved picture of it. */
    private static void with(MinecraftServer server, Companion c, Consumer<LivingEntity> change) {
        LivingEntity e = RetinueService.live(server, c);
        if (e == null) {
            CompoundTag t = c.body.copy();
            t.remove("Passengers");
            if (!(EntityType.loadEntityRecursive(t, server.overworld(), x -> x) instanceof LivingEntity saved)) return;
            e = saved;
        }
        change.accept(e);
        RetinueService.snapshot(c, e);
    }

    // ------------------------------------------------------------------ pictures

    /** Colour and armour of the own elephant, for the renderer (attachment of {@link People}). */
    public static String gear(String color, int stage) {
        return "mount#" + (Math.clamp(stage, 0, 2) * 8 + Math.max(0, List.copyOf(RetinueService.COLORS.keySet()).indexOf(color)));
    }

    static String gear(Companion c) { return gear(c.color, c.breed() == null ? 0 : c.breed().coat()); }

    /** An animal of this breed that is nowhere, to be drawn in a menu. */
    static Entity sample(ServerPlayer p, MountBreed b, String color) {
        EntityType<?> type = animal(b.mount());
        if (type == null || !(type.create(p.serverLevel()) instanceof Mob m)) return null;
        tame(m, p);
        if (m instanceof Horse h) coat(h, b.coat() | b.markings() << 8);
        else m.getPersistentData().putString(People.KEY, gear(color, b.coat()));
        return m;
    }

}
