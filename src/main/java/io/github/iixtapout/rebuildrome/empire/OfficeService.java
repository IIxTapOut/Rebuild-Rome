package io.github.iixtapout.rebuildrome.empire;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Optional;

/**
 * Offices (cursus honorum): the highest city tier among a player's colonies gives the player's title – Magister vici,
 * Quaestor, Aedile, Praetor, Consul, Imperator. The title is shown in front of the name (chat, tab list); the office
 * bonuses themselves live in the tier JSONs and count per colony (see MonumentService.bonuses).
 */
public final class OfficeService {
    private OfficeService() {}

    /** The tier that defines the player's office (highest tier of a colony they belong to). */
    public static Optional<CityTierDefinition> officeTier(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        int best = -1;
        for (var c : Integrations.colonies().colonies(level))
            if (Integrations.colonies().isMember(level, c.id(), player)) best = Math.max(best, EmpireState.get(level).tierOrder(c.id()));
        return best < 0 ? Optional.empty() : CityTierRegistry.INSTANCE.byOrder(best);
    }

    /** The office the senate has given, or in a world without Rome the one that goes with the city. */
    private static Optional<String> title(ServerPlayer p) {
        return io.github.iixtapout.rebuildrome.senate.SenateService.title(p).or(() -> officeTier(p).map(CityTierDefinition::officeKey));
    }

    public static void onNameFormat(PlayerEvent.NameFormat event) {
        Player p = event.getEntity();
        if (!(p instanceof ServerPlayer sp)) return;
        title(sp).ifPresent(t -> event.setDisplayname(Component.translatable(t).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" ")).append(event.getDisplayname())));
    }

    public static void onTabName(PlayerEvent.TabListNameFormat event) {
        Player p = event.getEntity();
        if (!(p instanceof ServerPlayer sp)) return;
        title(sp).ifPresent(t -> event.setDisplayName(Component.translatable(t).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" ")).append(p.getName())));
    }

    /** After a promotion: refresh names and announce a new office if the player's title changed. */
    public static void onPromotion(ServerLevel level, int colonyId, CityTierDefinition tier) {
        if (io.github.iixtapout.rebuildrome.senate.SenateService.on(level)) return;                 // there offices are given in Rome
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (!Integrations.colonies().isMember(level, colonyId, p)) continue;
            var office = officeTier(p);
            p.refreshDisplayName();
            p.refreshTabListName();
            if (office.isPresent() && office.get().order() == tier.order()) {   // this colony made the player's best tier
                var bonuses = io.github.iixtapout.rebuildrome.monument.MonumentRules.withExtra(java.util.Map.of(), tier.officeBonuses());
                Component gain = bonuses.isEmpty() ? Component.translatable("rebuildrome.office.none")
                        : io.github.iixtapout.rebuildrome.monument.MonumentService.describe(bonuses);
                p.sendSystemMessage(Component.translatable("rebuildrome.office.new", Component.translatable(tier.officeKey()), gain)
                        .withStyle(ChatFormatting.GOLD));
                io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(level).addChronicle(
                        io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level), "rebuildrome.chronicle.office",
                        p.getGameProfile().getName(), "#" + tier.officeKey());
            }
        }
    }
}
