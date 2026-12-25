package io.github.iixtapout.rebuildrome.diplomacy;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignRules;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Wars between AI settlements (ADR-0005, ADR-0007): once per in-game day neighbours may declare war, realms at war send
 * armies ({@link CampaignService}), a lost battle costs the prosperity or the settlement itself, and wars end after a while.
 */
public final class WarSimulation {
    private WarSimulation() {}

    public static void onNewDay(ServerLevel overworld, long day) {
        for (ServerLevel level : overworld.getServer().getAllLevels()) simulate(level, day, new Random(level.getSeed() ^ day * 31L));
    }

    /** One simulated day in one level; returns the number of events (declarations, battles, peace treaties). */
    public static int simulate(ServerLevel level, long day, Random rnd) {
        List<SettlementState> all = new ArrayList<>(SettlementManager.get(level).all());
        all.removeIf(io.github.iixtapout.rebuildrome.senate.SenateService::isRome);                 // its wars are made in the senate
        DiplomacyState ds = DiplomacyState.get(level);
        int events = declareOnPlayers(level, day, rnd, all, ds);
        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++) {
                SettlementState a = all.get(i), b = all.get(j);
                if (a.factionId() == null || b.factionId() == null || a.factionId().equals(b.factionId())) continue;
                double dist = Math.sqrt(a.center().distSqr(b.center()));
                Relation r = ds.relation(a.factionId(), b.factionId());
                String key = DiplomacyState.key(a.factionId(), b.factionId());
                if (!r.war()) {
                    double p = WarRules.declareChance(aggression(a), aggression(b), r.reputation(), a.culture().equals(b.culture()), dist);
                    if (rnd.nextDouble() < p) {
                        SettlementState attacker = aggression(a) >= aggression(b) ? a : b, defender = attacker == a ? b : a;
                        DiplomacyService.set(level, a.factionId(), b.factionId(), r.withFlags(true, false, false).withReputation(r.reputation() - 40));
                        ds.warDays(key, 0);
                        news(level, day, "rebuildrome.chronicle.ai_war", attacker.name(), defender.name());
                        events++;
                    }
                    continue;
                }
                int days = ds.warDays(key) + 1;
                ds.warDays(key, days);
                if (rnd.nextDouble() < WarRules.peaceChance(days)) {
                    DiplomacyService.set(level, a.factionId(), b.factionId(), r.withFlags(false, false, false).withReputation(Math.max(r.reputation(), -40)));
                    ds.warDays(key, -1);
                    news(level, day, "rebuildrome.chronicle.ai_peace", a.name(), b.name());
                    events++;
                    continue;
                }
                // the more aggressive side takes the field; the battle is decided when its army arrives
                if (CampaignService.between(level, a.id(), b.id())) continue;
                SettlementState first = aggression(a) + a.rank() * 0.1 >= aggression(b) + b.rank() * 0.1 ? a : b, second = first == a ? b : a;
                if (rnd.nextDouble() < CampaignRules.launchChance(aggression(first))
                        && (CampaignService.launch(level, first, second).isPresent() || CampaignService.launch(level, second, first).isPresent())) events++;
            }
        return events;
    }

    /** A battle at a settlement is over: the loser is plundered or, if the attacker won, perhaps taken. */
    public static void outcome(ServerLevel level, long day, SettlementState winner, SettlementState loser, boolean attackerWon) {
        if (attackerWon && WarRules.conquers(WarRules.ravaged(loser.lastDefeat(), day), winner.rank(), loser.rank(), level.getRandom().nextDouble())) {
            conquer(level, day, winner, loser);
            return;
        }
        loser.setProsperity(0);
        if (attackerWon) loser.setLastDefeat(day);
        winner.setProsperity(winner.prosperity() + 0.5);
        SettlementManager.get(level).setDirty();
        news(level, day, "rebuildrome.chronicle.ai_battle", winner.name(), loser.name());
    }

    /**
     * Hostile AI settlements near a player's colony may declare war on the player (garrisons then attack, trade stops).
     */
    private static int declareOnPlayers(ServerLevel level, long day, Random rnd, List<SettlementState> all, DiplomacyState ds) {
        int events = 0;
        var colonies = io.github.iixtapout.rebuildrome.integration.Integrations.colonies().colonyCenters(level);
        for (var p : level.getServer().getPlayerList().getPlayers()) {
            String pf = ds.playerFaction(p.getUUID());
            if (pf == null) continue;
            for (SettlementState s : all) {
                if (s.factionId() == null || s.factionId().equals(pf)) continue;
                Relation r = ds.relation(pf, s.factionId());
                if (r.war() || r.status() != Relation.Status.HOSTILE) continue;
                double dist = colonies.stream().mapToDouble(c -> Math.sqrt(c.distSqr(s.center()))).min().orElse(Double.MAX_VALUE);
                if (rnd.nextDouble() < WarRules.declareChance(aggression(s), aggression(s), r.reputation(), false, dist)) {
                    DiplomacyService.set(level, pf, s.factionId(), r.withFlags(true, false, false));
                    news(level, day, "rebuildrome.chronicle.ai_war_on_player", s.name(), p.getGameProfile().getName());
                    p.sendSystemMessage(Component.translatable("rebuildrome.chronicle.ai_war_on_player_warning", s.name())
                            .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
                    events++;
                }
            }
        }
        return events;
    }

    /** An AI realm takes a settlement (also a player's province): new faction, new garrison, chronicle. */
    static void conquer(ServerLevel level, long day, SettlementState winner, SettlementState loser) {
        String lostFaction = loser.factionId();
        boolean wasProvince = DiplomacyState.get(level).playerFactionIds().contains(lostFaction);
        loser.setFactionId(winner.factionId());
        loser.setProsperity(0);
        loser.setLastDefeat(-1);
        SettlementManager.get(level).setDirty();
        DiplomacyState.get(level).warDays(DiplomacyState.key(winner.factionId(), lostFaction), -1);
        news(level, day, wasProvince ? "rebuildrome.chronicle.province_lost" : "rebuildrome.chronicle.ai_conquest", winner.name(), loser.name());
        // the old garrison is gone, the conqueror's men hold the place
        if (level.isLoaded(loser.center()))
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(loser.center()).inflate(90),
                    m -> m.getPersistentData().getCompound(io.github.iixtapout.rebuildrome.military.Garrison.GARRISON_KEY)
                            .getString("s").equals(loser.id().toString())).forEach(net.minecraft.world.entity.Mob::discard);
        io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.reinforce(level, loser);
    }

    private static double aggression(SettlementState s) {
        return CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.culture()))
                .map(c -> (double) c.personality().aggression()).orElse(0.5);
    }

    private static void news(ServerLevel level, long day, String key, String... args) {
        DiplomacyState.get(level).addChronicle(day, key, args);
        Component msg = Component.translatable(key, (Object[]) args).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        level.players().forEach(p -> p.sendSystemMessage(Component.translatable("rebuildrome.chronicle.prefix").append(msg)));
        RebuildRome.LOGGER.info("Chronicle (day {}): {} {}", day, key, String.join(", ", args));
    }
}
