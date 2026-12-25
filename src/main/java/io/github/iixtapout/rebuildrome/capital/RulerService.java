package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;
import java.util.UUID;

/** The ruler on his throne: he receives whoever comes, and all dealings with his realm can be settled with him. */
public final class RulerService {
    private RulerService() {}

    /** On the ruler and his seat: id of his capital. */
    public static final String KEY = "rebuildrome_ruler";
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};

    /** {x, y, z, side he looks to} of the throne, or null. */
    public static double[] throne(ServerLevel level, Capital c) {
        CityState.City city = c.settlement == null ? null : CityState.get(level).of(c.settlement);
        CapitalDefinition d = c.definition();
        if (city == null || d == null) return null;
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().join().get(d.palace());
        for (int i = 0; i < city.plan.lots.size() && b != null; i++) {
            var lot = city.plan.lots.get(i);
            if (!lot.wish().id().equals(d.palace())) continue;
            BlockPos a = CityService.anchor(city, i, b);
            int x = d.throne()[0], z = d.throne()[2];
            for (int k = 0; k < (lot.turns() & 3); k++) { int n = -z; z = x; x = n; }
            return new double[]{a.getX() + x + 0.5, a.getY() + d.throne()[1], a.getZ() + z + 0.5, (d.throne()[3] + lot.turns()) & 3};
        }
        return null;
    }

    /** Sets the ruler on his throne, unless he sits there. */
    public static Optional<WanderingTrader> enthrone(ServerLevel level, Capital c) {
        double[] t = throne(level, c);
        if (t == null) return Optional.empty();
        AABB box = new AABB(t[0] - 3, t[1] - 3, t[2] - 3, t[0] + 3, t[1] + 4, t[2] + 3);
        var there = level.getEntitiesOfClass(WanderingTrader.class, box, e -> e.isAlive() && e.getPersistentData().contains(KEY));
        if (!there.isEmpty()) {
            if (c.definition().home()) io.github.iixtapout.rebuildrome.rome.Curia.assemble(level, c);
            return Optional.of(there.getFirst());
        }
        level.getEntitiesOfClass(ArmorStand.class, box, e -> e.getPersistentData().contains(KEY)).forEach(net.minecraft.world.entity.Entity::discard);
        boolean rome = c.definition().home();
        WanderingTrader king = seat(level, t[0], t[1], t[2], yaw((int) t[3]), rome ? "senator#0" : "king#" + kings().indexOf(c.culture),
                Component.translatable("rebuildrome.ruler.name", Component.translatable(c.definition().title()), c.ruler).withStyle(ChatFormatting.GOLD), KEY, c.settlement);
        if (king != null && rome) io.github.iixtapout.rebuildrome.rome.Curia.assemble(level, c);
        return Optional.ofNullable(king);
    }

    /** On those who sit round a ruler: id of the capital. */
    public static final String COURT = "rebuildrome_court";

    /** Side (0 north, clockwise) → yaw of somebody who looks there. */
    public static float yaw(int side) { return (float) Math.toDegrees(Math.atan2(-DX[side & 3], DZ[side & 3])); }

    /** Somebody who sits there and stays. */
    public static WanderingTrader seat(ServerLevel level, double x, double y, double z, float yaw, String look, Component name, String key, UUID settlement) {
        WanderingTrader king = EntityType.WANDERING_TRADER.spawn(level, BlockPos.containing(x, y, z), MobSpawnType.STRUCTURE);
        ArmorStand seat = EntityType.ARMOR_STAND.create(level);
        if (king == null || seat == null) return null;
        CompoundTag st = new CompoundTag();
        seat.addAdditionalSaveData(st);
        st.putBoolean("Invisible", true);
        st.putBoolean("Marker", true);
        st.putBoolean("Small", true);
        st.putBoolean("NoGravity", true);
        seat.readAdditionalSaveData(st);
        seat.setInvulnerable(true);
        seat.setNoGravity(true);
        seat.moveTo(x, y - 0.05, z, yaw, 0);
        seat.getPersistentData().putUUID(key, settlement);
        level.addFreshEntity(seat);
        king.setNoAi(true);
        king.setInvulnerable(true);
        king.setDespawnDelay(0);
        king.setPersistenceRequired();
        king.setSilent(true);
        king.setCustomName(name);
        king.setCustomNameVisible(key.equals(KEY));
        king.getPersistentData().putUUID(key, settlement);
        king.getOffers().clear();
        king.moveTo(x, y, z, yaw, 0);
        king.setYHeadRot(yaw);
        king.setYBodyRot(yaw);
        king.startRiding(seat, true);
        People.set(king, look);
        king.getPersistentData().putString(People.KEY, look);            // so that he looks the same when the world is loaded again
        return king;
    }

    /** How somebody looks who has been set on a throne before his looks were remembered. */
    public static String look(ServerLevel level, net.minecraft.world.entity.Entity e) {
        var data = e.getPersistentData();
        boolean court = data.hasUUID(COURT);
        if (!court && !data.hasUUID(KEY)) return "";
        String culture = SettlementManager.get(level).get(data.getUUID(court ? COURT : KEY)).map(SettlementState::culture).orElse("roman");
        if (court) return "senator#" + (1 + Math.floorMod(e.getUUID().hashCode(), 7));
        return culture.equals("roman") ? "senator#0" : "king#" + Math.max(0, kings().indexOf(culture));
    }

    /** Whose king looks like what: position = variant of the look "king" ({@code tools/peoples.py}). */
    public static java.util.List<String> kings() { return java.util.List.of("egyptian", "carthaginian", "greek", "gallic", "germanic", "thracian", "scythian", "illyrian"); }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof WanderingTrader t) || !(event.getEntity() instanceof ServerPlayer p)) return;
        boolean court = t.getPersistentData().hasUUID(COURT);
        if (!court && !t.getPersistentData().hasUUID(KEY)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        UUID id = t.getPersistentData().getUUID(court ? COURT : KEY);
        Capital c = CapitalState.get(p.serverLevel()).of(id);
        if (c != null && c.definition() != null && c.definition().home() && io.github.iixtapout.rebuildrome.senate.SenateService.on(p.serverLevel())) io.github.iixtapout.rebuildrome.senate.SenateService.open(p);
        else audience(p, id);
    }

    /** Opens (or refreshes) the audience. */
    public static boolean audience(ServerPlayer p, UUID settlement) {
        CompoundTag t = tag(p, settlement);
        if (t == null) return false;
        PacketDistributor.sendToPlayer(p, new CapitalNetwork.Audience(t));
        return true;
    }

    /** What the ruler thinks and has, and what can be agreed with him. */
    public static CompoundTag tag(ServerPlayer p, UUID settlement) {
        ServerLevel level = p.serverLevel();
        SettlementState s = SettlementManager.get(level).get(settlement).orElse(null);
        Capital c = CapitalState.get(level).of(settlement);
        if (s == null || c == null || c.definition() == null) return null;
        var pf = DiplomacyService.playerFaction(p);
        boolean own = pf.isPresent() && pf.get().equals(s.factionId());
        Relation r = pf.isPresent() && s.factionId() != null ? DiplomacyState.get(level).relation(pf.get(), s.factionId()) : Relation.NEUTRAL;
        long today = DiplomacyService.day(level);
        CompoundTag t = new CompoundTag();
        t.putUUID("id", s.id());
        t.putString("city", s.name());
        t.putString("culture", s.culture());
        t.putString("ruler", c.ruler);
        t.putString("title", c.definition().title());
        t.putString("wonder", c.definition().wonder().name());
        t.putString("look", c.definition().home() ? "senator#0" : "king#" + kings().indexOf(c.culture));
        t.putInt("rep", r.reputation());
        t.putString("status", own ? "PROVINCE" : r.status().name());
        int[] men = Garrison.count(level, s.center(), s.id());
        t.putInt("foot", men[0]);
        t.putInt("riders", men[1]);
        t.putInt("army", io.github.iixtapout.rebuildrome.military.campaign.CampaignRules.men(s.rank()));
        t.putInt("loyal", CapitalService.loyal(level, s).size());
        t.putInt("lost", CapitalService.lost(level, s));
        t.putInt("peacePrice", DiplomacyRules.peacePrice(s.rank()));
        CompoundTag blocked = new CompoundTag();
        for (DiplomacyRules.Action a : DiplomacyRules.Action.values()) {
            String why = own ? "own" : pf.isEmpty() ? "no_realm" : DiplomacyRules.blocked(r, a, today);
            blocked.putString(a.name(), why == null ? "" : why);
        }
        t.put("blocked", blocked);
        return t;
    }

    static void act(ServerPlayer p, UUID settlement, String action) {
        SettlementState s = SettlementManager.get(p.serverLevel()).get(settlement).orElse(null);
        if (s == null || !s.capital() || p.blockPosition().distSqr(s.center()) > 200.0 * 200.0) return;
        try {
            DiplomacyService.act(p, settlement, DiplomacyRules.Action.valueOf(action));
        } catch (IllegalArgumentException e) {
            return;
        }
        audience(p, settlement);
    }
}
