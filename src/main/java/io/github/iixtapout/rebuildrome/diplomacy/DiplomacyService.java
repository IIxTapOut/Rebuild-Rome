package io.github.iixtapout.rebuildrome.diplomacy;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

/**
 * Diplomacy between the player's empire and the settlements: actions with their costs, Recruits relations kept in
 * sync with the status (war = enemy, alliance = ally, otherwise neutral), daily reputation drift, chronicle.
 */
public final class DiplomacyService {
    private DiplomacyService() {}

    public static long day(ServerLevel level) {
        return level.getServer().overworld().getDayTime() / 24000L;
    }

    /** The player's faction id (created on first use; recruited soldiers join it). */
    public static Optional<String> playerFaction(ServerPlayer player) {
        DiplomacyState ds = DiplomacyState.get(player.serverLevel());
        String known = ds.playerFaction(player.getUUID());
        if (known != null && Integrations.factions().factionExists(known)) return Optional.of(known);
        var created = Integrations.factions().ensurePlayerFaction(player);
        created.ifPresent(f -> {
            ds.setPlayerFaction(player.getUUID(), f);
            // soldiers recruited before the faction existed join it now
            ServerLevel level = player.serverLevel();
            EmpireState empire = EmpireState.get(level);
            for (int colony : empire.colonyIds())
                for (UUID id : empire.army(colony))
                    if (level.getEntity(id) instanceof Mob m) Integrations.factions().assignToFaction(m, f);
        });
        return created;
    }

    public static Relation relation(ServerPlayer player, SettlementState s) {
        return playerFaction(player).map(f -> DiplomacyState.get(player.serverLevel()).relation(f, s.factionId())).orElse(Relation.NEUTRAL);
    }

    /** Writes a relation and mirrors its status into Recruits' diplomacy. */
    public static void set(ServerLevel level, String a, String b, Relation r) {
        DiplomacyState.get(level).setRelation(a, b, r);
        FactionAccess.Relation rr = switch (r.status()) {
            case WAR -> FactionAccess.Relation.ENEMY;
            case ALLIANCE -> FactionAccess.Relation.ALLY;
            default -> FactionAccess.Relation.NEUTRAL;
        };
        if (a != null && b != null) Integrations.factions().setRelation(a, b, rr);
    }

    public static Optional<SettlementState> settlement(ServerLevel level, UUID id) {
        return SettlementManager.get(level).get(id);
    }

    /** With Rome one deals in the senate, and nowhere else. */
    private static boolean rome(ServerLevel level, SettlementState s) {
        return io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s) && io.github.iixtapout.rebuildrome.senate.SenateService.on(level.getServer().overworld());
    }

    /** Performs a diplomatic action of the player towards a settlement; tells the player the outcome. */
    public static boolean act(ServerPlayer player, UUID settlementId, DiplomacyRules.Action action) {
        ServerLevel level = player.serverLevel();
        var s = settlement(level, settlementId);
        var pf = playerFaction(player);
        if (s.isEmpty() || pf.isEmpty() || s.get().factionId() == null) return false;
        SettlementState st = s.get();
        if (pf.get().equals(st.factionId())) return false; // conquered: own province
        if (rome(level, st)) { tell(player, Component.translatable("rebuildrome.diplomacy.blocked.rome").withStyle(ChatFormatting.RED)); return false; }
        long today = day(level);
        DiplomacyState ds = DiplomacyState.get(level);
        Relation r = ds.relation(pf.get(), st.factionId());
        String reason = DiplomacyRules.blocked(r, action, today);
        if (reason != null) {
            tell(player, Component.translatable("rebuildrome.diplomacy.blocked." + reason).withStyle(ChatFormatting.RED));
            return false;
        }
        int cost = switch (action) {
            case GIFT -> DiplomacyRules.GIFT_COST;
            case BUY_PEACE -> DiplomacyRules.peacePrice(st.rank());
            default -> 0;
        };
        if (cost > 0 && !pay(player, cost)) {
            tell(player, Component.translatable("rebuildrome.diplomacy.no_money", cost).withStyle(ChatFormatting.RED));
            return false;
        }
        Relation after = DiplomacyRules.apply(r, action, today);
        set(level, pf.get(), st.factionId(), after);
        if (st.capital()) io.github.iixtapout.rebuildrome.capital.CapitalService.follow(level, pf.get(), st, action);
        String me = player.getGameProfile().getName();
        switch (action) {
            case DECLARE_WAR -> {
                io.github.iixtapout.rebuildrome.senate.SenateService.onWarDeclared(player);
                ds.addChronicle(today, "rebuildrome.chronicle.player_war", me, st.name());
                // the settlement's culture remembers the aggression
                for (SettlementState other : SettlementManager.get(level).all()) {
                    if (other == st || other.factionId() == null || !other.culture().equals(st.culture())) continue;
                    Relation o = ds.relation(pf.get(), other.factionId());
                    set(level, pf.get(), other.factionId(), o.withReputation(o.reputation() - DiplomacyRules.WAR_PENALTY_SAME_CULTURE));
                }
            }
            case OFFER_PEACE, BUY_PEACE -> ds.addChronicle(today, "rebuildrome.chronicle.player_peace", me, st.name());
            case ALLIANCE -> {
                ds.addChronicle(today, "rebuildrome.chronicle.player_alliance", me, st.name());
                io.github.iixtapout.rebuildrome.skill.Deeds.count(player, "alliances");
            }
            case TRADE_AGREEMENT -> ds.addChronicle(today, "rebuildrome.chronicle.player_trade", me, st.name());
            default -> { }
        }
        tell(player, Component.translatable("rebuildrome.diplomacy.done." + action.name().toLowerCase(), st.name(), after.reputation())
                .withStyle(action == DiplomacyRules.Action.DECLARE_WAR ? ChatFormatting.DARK_RED : ChatFormatting.GOLD));
        RebuildRome.LOGGER.info("Diplomacy: {} {} {} → rep {}, {}", me, action, st.name(), after.reputation(), after.status());
        return true;
    }

    /** A trade with a settlement's merchant: small reputation gain (daily cap). */
    public static void onTrade(ServerPlayer player, SettlementState s) {
        var pf = playerFaction(player);
        if (pf.isEmpty() || s.factionId() == null) return;
        ServerLevel level = player.serverLevel();
        DiplomacyState ds = DiplomacyState.get(level);
        set(level, pf.get(), s.factionId(), DiplomacyRules.onTrade(ds.relation(pf.get(), s.factionId()), day(level)));
    }

    private static boolean pay(ServerPlayer player, int denarii) {
        var inv = player.getInventory();
        if (inv.countItem(RRRegistries.DENARIUS.get()) < denarii) return false;
        int left = denarii;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(RRRegistries.DENARIUS.get())) {
                int n = Math.min(left, st.getCount());
                st.shrink(n);
                left -= n;
            }
        }
        return true;
    }

    private static void tell(ServerPlayer p, Component c) {
        p.displayClientMessage(c, true);
        p.sendSystemMessage(c);
    }

    /** Once per in-game day: reputation drift (the background war simulation hooks in here too). */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 200 != 0) return;
        ServerLevel overworld = event.getServer().overworld();
        DiplomacyState ds = DiplomacyState.get(overworld);
        long today = day(overworld);
        if (ds.lastDay() < 0) { ds.setLastDay(today); return; }
        while (ds.lastDay() < today) {
            ds.setLastDay(ds.lastDay() + 1);
            newDay(overworld, ds.lastDay());
        }
    }

    static void newDay(ServerLevel level, long day) {
        DiplomacyState ds = DiplomacyState.get(level);
        for (var e : new java.util.ArrayList<>(ds.all().entrySet())) {
            String[] fs = e.getKey().split("\\|", 2);
            Relation before = e.getValue(), after = DiplomacyRules.drift(before);
            if (after.status() != before.status()) set(level, fs[0], fs[1], after);
            else ds.setRelation(fs[0], fs[1], after);
        }
        // prestige buildings (temple, theatre, circus, Pantheon …): reputation with every realm each day
        for (ServerPlayer p : level.players()) {
            int rep = io.github.iixtapout.rebuildrome.monument.MonumentService.bestBonus(p, io.github.iixtapout.rebuildrome.monument.Bonus.REPUTATION);
            var pf = playerFaction(p);
            if (rep <= 0 || pf.isEmpty()) continue;
            for (var e : new java.util.ArrayList<>(ds.all().entrySet())) {
                String[] fs = e.getKey().split("\\|", 2);
                if (!fs[0].equals(pf.get()) && !fs[1].equals(pf.get())) continue;
                Relation r = e.getValue();
                if (r.war()) continue;
                set(level, fs[0], fs[1], r.withReputation(r.reputation() + rep));
            }
        }
        WarSimulation.onNewDay(level, day);
        io.github.iixtapout.rebuildrome.military.raid.RaidService.onNewDay(level, day, new java.util.Random(level.getSeed() ^ day * 31L));
        io.github.iixtapout.rebuildrome.trade.caravan.CaravanService.onNewDay(level, day, new java.util.Random(level.getSeed() ^ day * 37L));
        io.github.iixtapout.rebuildrome.quest.QuestService.onNewDay(level, day, new java.util.Random(level.getSeed() ^ day * 41L));
        ConquestService.payTribute(level);
        io.github.iixtapout.rebuildrome.senate.SenateService.onNewDay(level, day);
    }

    // ------------------------------------------------------------------ menu data

    /** Realms tab content: every settlement with distance, status, reputation and which actions are possible. */
    public static CompoundTag realmsTag(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        CompoundTag t = new CompoundTag();
        var pf = playerFaction(player);
        long today = day(level);
        ListTag list = new ListTag();
        var all = SettlementManager.get(level).all().stream()
                .sorted(Comparator.comparingDouble(s -> s.center().distSqr(player.blockPosition()))).toList();
        for (SettlementState s : all) {
            CompoundTag r = new CompoundTag();
            r.putUUID("id", s.id());
            r.putString("name", s.name());
            r.putString("culture", s.culture());
            r.putInt("tier", s.tier());
            int dx = s.center().getX() - player.getBlockX(), dz = s.center().getZ() - player.getBlockZ();
            r.putInt("dist", (int) Math.sqrt((double) dx * dx + (double) dz * dz));
            r.putString("dir", compass(dx, dz));
            boolean own = pf.isPresent() && pf.get().equals(s.factionId());
            r.putBoolean("own", own);
            Relation rel = pf.isPresent() && s.factionId() != null ? DiplomacyState.get(level).relation(pf.get(), s.factionId()) : Relation.NEUTRAL;
            r.putInt("rep", rel.reputation());
            r.putString("status", own ? "PROVINCE" : rel.status().name());
            CompoundTag blocked = new CompoundTag();
            for (DiplomacyRules.Action a : DiplomacyRules.Action.values()) {
                String why = own ? "own" : rome(level, s) ? "rome" : DiplomacyRules.blocked(rel, a, today);
                blocked.putString(a.name(), why == null ? "" : why);
            }
            r.put("blocked", blocked);
            String noScout = own ? "own" : io.github.iixtapout.rebuildrome.scout.ScoutService.blocked(player, s);
            r.putString("noScout", noScout == null ? "" : noScout);
            r.putInt("scoutPrice", io.github.iixtapout.rebuildrome.scout.ScoutService.price(s.rank()));
            r.put("report", io.github.iixtapout.rebuildrome.scout.ScoutService.tag(level, s.id()));
            r.putInt("peacePrice", DiplomacyRules.peacePrice(s.rank()));
            r.putBoolean("capital", s.capital());
            list.add(r);
        }
        t.put("realms", list);
        t.putInt("tribute", pf.map(f -> DiplomacyState.get(level).tribute(f)).orElse(0));
        ListTag chron = new ListTag();
        var ch = DiplomacyState.get(level).chronicle();
        for (int i = Math.max(0, ch.size() - 6); i < ch.size(); i++) {
            var e = ch.get(i);
            CompoundTag c = new CompoundTag();
            c.putLong("day", e.day());
            c.putString("key", e.key());
            ListTag args = new ListTag();
            e.args().forEach(a -> args.add(StringTag.valueOf(a)));
            c.put("args", args);
            chron.add(c);
        }
        t.put("chronicle", chron);
        t.putLong("today", today);
        return t;
    }

    public static String compass(int dx, int dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        String[] dirs = {"N", "NO", "O", "SO", "S", "SW", "W", "NW"};
        return dirs[(int) Math.round(((a % 360) + 360) % 360 / 45.0) % 8];
    }

    /** Hands out collected tribute (denarii) to the player. */
    public static int collectTribute(ServerPlayer player) {
        var pf = playerFaction(player);
        if (pf.isEmpty()) return 0;
        int t = DiplomacyState.get(player.serverLevel()).takeTribute(pf.get());
        int left = t;
        while (left > 0) {
            int n = Math.min(64, left);
            ItemStack coins = new ItemStack(RRRegistries.DENARIUS.get(), n);
            if (!player.getInventory().add(coins)) player.drop(coins, false);
            left -= n;
        }
        if (t > 0) tell(player, Component.translatable("rebuildrome.diplomacy.tribute_collected", t).withStyle(ChatFormatting.GOLD));
        return t;
    }
}
