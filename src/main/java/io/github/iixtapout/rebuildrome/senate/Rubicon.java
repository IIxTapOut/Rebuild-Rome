package io.github.iixtapout.rebuildrome.senate;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.rome.civil.CivilService;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateState.Member;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** The last step: a consul marches on Rome with his own army and makes himself emperor, or fails (docs/systeme/senat.md). */
public final class Rubicon {
    private Rubicon() {}

    /** What it costs to be forgiven. */
    public static final int MERCY = 150;

    static boolean may(Member m) { return RRConfig.SENATE_RUBICON.get() && !m.crossed && !m.emperor && m.office >= Office.CONSUL.ordinal(); }

    /** War with Rome. Asked for a second time (or after a lost war) it is the plea for mercy. */
    static void cross(ServerPlayer p, Member m) {
        ServerLevel level = p.serverLevel();
        if (m.crossed) { mercy(p, m); return; }
        Capital rome = CapitalService.rome(level);
        SettlementState s = rome == null || rome.settlement == null ? null : SettlementManager.get(level).get(rome.settlement).orElse(null);
        var own = DiplomacyService.playerFaction(p);
        if (!may(m) || s == null || s.factionId() == null || own.isEmpty()) return;
        m.crossed = true;
        m.ballot = null;
        m.jobs.clear();
        m.promises.clear();
        if (m.loan != null) m.loan.until = 0;                                       // the men of the senate do not march on their own city
        m.favour(Party.OPTIMATES, -100);
        m.favour(Party.MILITARES, 25);
        relation(level, own.get(), s, true);
        SenateService.title(p, Component.translatable("rebuildrome.senate.rubicon.title"), Component.translatable("rebuildrome.senate.rubicon.sub"));
        SenateService.tell(p, Component.translatable(CivilService.on(level) ? "rebuildrome.senate.rubicon.told.war" : "rebuildrome.senate.rubicon.told").withStyle(ChatFormatting.DARK_RED));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.rubicon", p.getGameProfile().getName());
        CivilService.begin(p);
    }

    /** He does not obey the senate. */
    public static void refuse(ServerPlayer p) { Member m = SenateService.member(p); if (may(m)) cross(p, m); }

    private static void relation(ServerLevel level, String own, SettlementState rome, boolean war) {
        Relation r = DiplomacyState.get(level).relation(own, rome.factionId());
        DiplomacyService.set(level, own, rome.factionId(), r.withFlags(war, false, false).withReputation(war ? -80 : 0));
    }

    private static void mercy(ServerPlayer p, Member m) {
        ServerLevel level = p.serverLevel();
        int price = io.github.iixtapout.rebuildrome.core.Pace.price(CivilService.mercy(p, MERCY));
        var coins = io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get();
        if (p.getInventory().countItem(coins) < price && !p.getAbilities().instabuild) {
            p.displayClientMessage(Component.translatable("rebuildrome.diplomacy.no_money", price).withStyle(ChatFormatting.RED), true);
            return;
        }
        p.getInventory().clearOrCountMatchingItems(s -> s.is(coins), p.getAbilities().instabuild ? 0 : price, p.inventoryMenu.getCraftSlots());
        m.crossed = false;
        m.office = Office.QUAESTOR.ordinal();
        m.standing = 20;
        for (Party q : Party.values()) m.favour[q.ordinal()] = -10;
        Capital rome = CapitalService.rome(level);
        var own = DiplomacyService.playerFaction(p);
        if (rome != null && rome.settlement != null && own.isPresent()) SettlementManager.get(level).get(rome.settlement).ifPresent(s -> relation(level, own.get(), s, false));
        CivilService.pardoned(p);
        SenateService.befriend(p);
        p.refreshDisplayName();
        SenateService.tell(p, Component.translatable("rebuildrome.senate.mercy").withStyle(ChatFormatting.GOLD));
    }

    /** Rome has fallen to a player. */
    public static void taken(ServerLevel level, ServerPlayer by) {
        Member m = SenateState.get(level).of(by.getUUID());
        m.crossed = false;
        m.emperor = true;
        m.office = Office.EMPEROR.ordinal();
        m.standing = 100;
        for (Party q : Party.values()) m.favour[q.ordinal()] = Math.max(20, m.favour[q.ordinal()]);
        SenateState.get(level).setDirty();
        by.refreshDisplayName();
        by.refreshTabListName();
        SenateService.title(by, Component.translatable("rebuildrome.senate.emperor.title"), Component.translatable("rebuildrome.senate.emperor.sub"));
        SenateService.tell(by, Component.translatable("rebuildrome.senate.emperor.told").withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.emperor", by.getGameProfile().getName());
        CivilService.crowned(level, by);
    }
}
