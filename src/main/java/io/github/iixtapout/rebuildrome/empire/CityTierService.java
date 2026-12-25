package io.github.iixtapout.rebuildrome.empire;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Optional;

/** Re-evaluates every player colony's city tier every 10 seconds and celebrates promotions. */
public final class CityTierService {
    private static final int INTERVAL = 200;

    private CityTierService() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) update(level);
    }

    /** Evaluates all colonies of the level now; returns how many were promoted. */
    public static int update(ServerLevel level) {
        int promoted = 0;
        var colonies = Integrations.colonies().colonies(level);
        // colonies deleted in MineColonies: forget their tier and army (ids can be reused)
        var alive = colonies.stream().map(ColonyAccess.ColonyInfo::id).collect(java.util.stream.Collectors.toSet());
        EmpireState empire = EmpireState.get(level);
        for (int id : empire.colonyIds()) if (!alive.contains(id)) empire.forgetColony(id);
        for (ColonyAccess.ColonyInfo c : colonies) {
            CityTierDefinition tier = CityTiers.evaluate(CityTierRegistry.INSTANCE.all(), stats(level, c));
            if (tier == null) continue;
            EmpireState state = EmpireState.get(level);
            int before = state.tierOrder(c.id());
            state.setTierOrder(c.id(), tier.order());
            if (before >= 0 && tier.order() > before) {
                promoted++;
                announce(level, c, tier);
                OfficeService.onPromotion(level, c.id(), tier);
                io.github.iixtapout.rebuildrome.senate.SenateService.onStage(level, c.id(), tier.order());
                io.github.iixtapout.rebuildrome.monument.HouseService.offer(level, c.id());
            }
        }
        return promoted;
    }

    /** Current tier of a colony (evaluated now, falls back to the lowest tier). */
    public static Optional<CityTierDefinition> tierOf(ServerLevel level, ColonyAccess.ColonyInfo colony) {
        return Optional.ofNullable(CityTiers.evaluate(CityTierRegistry.INSTANCE.all(), stats(level, colony)));
    }

    /** The colony's stats plus the prestige of its finished Roma monuments. */
    public static ColonyStats stats(ServerLevel level, ColonyAccess.ColonyInfo colony) {
        return colony.stats().withPrestige(io.github.iixtapout.rebuildrome.monument.MonumentService.bonus(level, colony.id(),
                io.github.iixtapout.rebuildrome.monument.Bonus.PRESTIGE));
    }

    private static void announce(ServerLevel level, ColonyAccess.ColonyInfo c, CityTierDefinition tier) {
        RebuildRome.LOGGER.info("Colony {} ({}) is now {}", c.name(), c.id(), tier.id());
        io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(level).addChronicle(
                io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level), "rebuildrome.chronicle.tier_up", c.name(), "#" + tier.translationKey());
        Component title = Component.translatable(tier.translationKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        Component sub = Component.translatable("rebuildrome.city_tier.promoted", c.name());
        for (var p : level.players()) {
            if (!Integrations.colonies().isMember(level, c.id(), p)) continue;
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.sendSystemMessage(Component.translatable("rebuildrome.city_tier.promoted_chat", c.name(),
                    Component.translatable(tier.translationKey()), tier.armyLimit()).withStyle(ChatFormatting.GOLD));
            level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        }
    }
}
