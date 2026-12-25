package io.github.iixtapout.rebuildrome.scout;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.WarSpoils;
import io.github.iixtapout.rebuildrome.map.MapService;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.UUID;

/**
 * Scouts (docs/systeme/spaeher.md): for a few denarii somebody has a look at a foreign town and reports after some
 * minutes how strong its garrison is, what its treasury holds and what it is up to. Now and then he is caught.
 */
public final class ScoutService {
    private ScoutService() {}

    /** Days a report is shown. */
    public static final int FRESH = 6;
    static final double CAUGHT = 0.12;
    static final int CAUGHT_REP = 6;

    public static int price(int tier) { return Pace.price(4 + 2 * tier); }

    /** Two minutes and one more per 600 blocks. */
    static int minutes(double distance) { return (int) Math.min(6, 2 + distance / 600); }

    /** Why no scout can go: null = he can. */
    public static String blocked(ServerPlayer p, SettlementState s) {
        ScoutState st = ScoutState.get(p.serverLevel());
        if (st.missions.stream().anyMatch(m -> m.town().equals(s.id()))) return "under_way";
        if (p.getInventory().countItem(RRRegistries.DENARIUS.get()) < price(s.rank())) return "money";
        return null;
    }

    public static boolean send(ServerPlayer p, UUID town) {
        ServerLevel level = p.serverLevel();
        SettlementState s = SettlementManager.get(level).get(town).orElse(null);
        if (s == null || blocked(p, s) != null) return false;
        p.getInventory().clearOrCountMatchingItems(i -> i.is(RRRegistries.DENARIUS.get()), price(s.rank()), p.inventoryMenu.getCraftSlots());
        int minutes = minutes(Math.sqrt(s.center().distSqr(p.blockPosition())));
        ScoutState st = ScoutState.get(level);
        st.missions.add(new ScoutState.Mission(p.getUUID(), town, level.getGameTime() + minutes * 1200L));
        st.setDirty();
        p.sendSystemMessage(Component.translatable("rebuildrome.scout.sent", s.name(), minutes).withStyle(ChatFormatting.GOLD));
        return true;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % 40 != 9) return;
        ScoutState st = ScoutState.get(level);
        for (var m : List.copyOf(st.missions)) {
            if (m.due() > level.getGameTime()) continue;
            st.missions.remove(m);
            st.setDirty();
            SettlementState s = SettlementManager.get(level).get(m.town()).orElse(null);
            if (s != null) back(level, st, s, event.getServer().getPlayerList().getPlayer(m.player()), level.random.nextDouble() < CAUGHT);
        }
    }

    static void back(ServerLevel level, ScoutState st, SettlementState s, ServerPlayer p, boolean caught) {
        String own = p == null ? null : DiplomacyService.playerFaction(p).orElse(null);
        if (caught) {
            if (own != null && s.factionId() != null && !own.equals(s.factionId())) {
                var r = DiplomacyState.get(level).relation(own, s.factionId());
                DiplomacyService.set(level, own, s.factionId(), r.withReputation(r.reputation() - CAUGHT_REP));
            }
            if (p != null) p.sendSystemMessage(Component.translatable("rebuildrome.scout.caught", s.name(), CAUGHT_REP).withStyle(ChatFormatting.RED));
            return;
        }
        ScoutState.Report r = look(level, s, own);
        st.put(s.id(), r);
        if (p == null) return;
        p.sendSystemMessage(Component.translatable("rebuildrome.scout.back", s.name()).withStyle(ChatFormatting.GOLD));
        for (Component c : lines(tag(r))) p.sendSystemMessage(Component.literal(" ").append(c).withStyle(ChatFormatting.YELLOW));
        MapService.send(p);
    }

    /** A spy of the player himself has looked round there; he is not caught. */
    public static void arrived(ServerLevel level, SettlementState s, ServerPlayer p) {
        ScoutState st = ScoutState.get(level);
        back(level, st, s, p, false);
        st.setDirty();
    }

    /** What he sees. If the town is not loaded he counts the men it should have. */
    static ScoutState.Report look(ServerLevel level, SettlementState s, String own) {
        int foot = Garrison.strength(level, s)[0], riders = 0;
        BlockPos c = s.center();
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath("rebuildrome", s.culture()));
        if (culture.isPresent() && culture.get().unitRoles().stream().anyMatch(u -> u.mounted() && u.minTier() <= s.tier())) riders = Garrison.strength(level, s)[1];
        if (Chunks.around(level, c, 60)) {
            int[] n = Garrison.count(level, c, s.id());
            foot = n[0];
            riders = n[1];
        }
        int plan = 0, men = 0;
        String target = "";
        for (var a : CampaignState.get(level).campaigns()) if (a.attacker.equals(s.id())) { plan = 1; men = a.men; target = a.targetName; a.sighted = true; }
        if (plan == 0 && own != null && s.factionId() != null && !own.equals(s.factionId())) {
            var r = DiplomacyState.get(level).relation(own, s.factionId());
            if (r.war() || r.reputation() <= DiplomacyRules.HOSTILE_MAX) plan = 2;
        }
        return new ScoutState.Report(DiplomacyService.day(level), foot, riders, Pace.reward(WarSpoils.treasury(s.rank())), plan, target, men);
    }

    /** For the menu; empty if there is no fresh report. */
    public static CompoundTag tag(ServerLevel level, UUID town) {
        var r = ScoutState.get(level).report(town);
        return r == null || DiplomacyService.day(level) - r.day() > FRESH ? new CompoundTag() : tag(r);
    }

    private static CompoundTag tag(ScoutState.Report r) {
        CompoundTag t = new CompoundTag();
        t.putLong("day", r.day());
        t.putInt("foot", r.foot());
        t.putInt("riders", r.riders());
        t.putInt("treasury", r.treasury());
        t.putInt("plan", r.plan());
        t.putInt("men", r.men());
        t.putString("target", r.target());
        return t;
    }

    /** The report in words (client and server). */
    public static List<Component> lines(CompoundTag t) {
        return List.of(Component.translatable("rebuildrome.scout.garrison", t.getInt("foot"), t.getInt("riders")), Component.translatable("rebuildrome.scout.treasury", t.getInt("treasury")),
                t.getInt("plan") == 1 ? Component.translatable("rebuildrome.scout.army", t.getInt("men"), t.getString("target")) : Component.translatable("rebuildrome.scout.plan." + t.getInt("plan")));
    }
}
