package io.github.iixtapout.rebuildrome.diplomacy;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Conquest: a settlement the player is at war with falls when its garrison is gone and a player of the warring
 * faction stands on its agora. It becomes a province: it joins the player's faction (its garrison is raised again,
 * now serving the player), keeps growing in its own style and pays tribute every in-game day.
 */
public final class ConquestService {
    private static final int INTERVAL = 100;
    static final int AGORA_RADIUS = 14;
    /** Denarii per in-game day and settlement tier. */
    public static final int TRIBUTE_PER_TIER = 10;

    private ConquestService() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) check(level);
    }

    public static int check(ServerLevel level) {
        return check(level, level.players());
    }

    public static int check(ServerLevel level, java.util.List<? extends ServerPlayer> players) {
        int conquered = 0;
        for (ServerPlayer p : players) {
            var pf = DiplomacyState.get(level).playerFaction(p.getUUID());
            if (pf == null) continue;
            var s = SettlementManager.get(level).nearest(p.blockPosition(), AGORA_RADIUS + 2);
            if (s.isEmpty() || s.get().factionId() == null || s.get().factionId().equals(pf)
                    || s.get().works() != null && s.get().works().founding) continue;                 // still being built: nobody is there to defend it
            if (!DiplomacyState.get(level).relation(pf, s.get().factionId()).war()) continue;
            if (Math.abs(p.getBlockX() - s.get().center().getX()) > AGORA_RADIUS
                    || Math.abs(p.getBlockZ() - s.get().center().getZ()) > AGORA_RADIUS) continue;
            if (io.github.iixtapout.rebuildrome.rome.civil.CivilService.contested(level, s.get(), p)) continue;      // that is fought out in rome/civil
            int[] g = Garrison.count(level, s.get().center(), s.get().id());
            if (g[0] + g[1] > 0) continue;
            conquer(level, s.get(), p, pf);
            conquered++;
        }
        return conquered;
    }

    public static void conquer(ServerLevel level, SettlementState s, ServerPlayer by, String playerFaction) {
        String old = s.factionId();
        long day = DiplomacyService.day(level);
        io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.conquered(level, s, old);
        s.setFactionId(playerFaction);
        s.setLastDefeat(-1);
        SettlementManager.get(level).setDirty();
        DiplomacyState.get(level).addChronicle(day, "rebuildrome.chronicle.conquest", by.getGameProfile().getName(), s.name());
        io.github.iixtapout.rebuildrome.military.field.TriumphService.earn(level, by, s.name());
        io.github.iixtapout.rebuildrome.skill.Deeds.count(by, "conquests");
        if (!io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s)) io.github.iixtapout.rebuildrome.rome.traces.TraceService.conquered(by, s.culture());
        RebuildRome.LOGGER.info("{} conquered {} (was {})", by.getGameProfile().getName(), s.name(), old);
        by.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
        by.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("rebuildrome.conquest.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        by.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("rebuildrome.conquest.subtitle", s.name())));
        if (!io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s)) by.sendSystemMessage(Component.translatable("rebuildrome.conquest.chat", s.name(), TRIBUTE_PER_TIER * s.rank()).withStyle(ChatFormatting.GOLD));
        SpoilsService.plunder(level, s, by);
        level.playSound(null, by.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 1f, 1.2f);
        SettlementGrowthService.reinforce(level, s); // the new garrison serves the player
        if (io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s)) io.github.iixtapout.rebuildrome.senate.Rubicon.taken(level, by);
        else io.github.iixtapout.rebuildrome.rome.civil.CivilService.glory(by);
    }

    /** Daily tribute of all provinces to their player factions. */
    public static void payTribute(ServerLevel level) {
        DiplomacyState ds = DiplomacyState.get(level);
        java.util.Set<String> playerFactions = new java.util.HashSet<>();
        level.getServer().getPlayerList().getPlayers().forEach(p -> {
            String f = ds.playerFaction(p.getUUID());
            if (f != null) playerFactions.add(f);
        });
        if (io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.on()) {                       // governed provinces: taxes, soldiers, unrest
            java.util.Random rnd = new java.util.Random(level.getSeed() ^ DiplomacyService.day(level) * 43L);
            playerFactions.forEach(f -> io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.onNewDay(level, f, rnd));
        } else payTribute(level, playerFactions);
    }

    public static void payTribute(ServerLevel level, java.util.Set<String> playerFactions) {
        DiplomacyState ds = DiplomacyState.get(level);
        for (ServerLevel l : level.getServer().getAllLevels())
            for (SettlementState s : SettlementManager.get(l).all())
                if (s.factionId() != null && playerFactions.contains(s.factionId())) ds.addTribute(s.factionId(), TRIBUTE_PER_TIER * s.rank());
    }
}
