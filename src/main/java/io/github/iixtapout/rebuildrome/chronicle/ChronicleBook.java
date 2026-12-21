package io.github.iixtapout.rebuildrome.chronicle;

import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.CityTierRegistry;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.Bonus;
import io.github.iixtapout.rebuildrome.monument.MonumentService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * "Chronicle of the Empire": a book that writes itself. Opening it fills it with the current state (your cities,
 * the realms) and every chronicle entry so far, then shows the normal book screen.
 */
public final class ChronicleBook extends Item {
    private static final int ENTRIES_PER_PAGE = 4, REALMS_PER_PAGE = 7;

    public ChronicleBook(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content(sp));
            sp.containerMenu.broadcastChanges();   // the client must have the pages before the book screen opens
            // vanilla openItemGui only accepts written_book items; the client only needs the book content component
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundOpenBookPacket(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    public static WrittenBookContent content(ServerPlayer player) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (Component c : pages(player)) pages.add(Filterable.passThrough(c));
        return new WrittenBookContent(Filterable.passThrough("Chronica"), player.getGameProfile().getName(), 0, pages, true);
    }

    /** Pages: cities, realms, then the chronicle from the oldest entry to the newest. */
    public static List<Component> pages(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<Component> pages = new ArrayList<>();
        long today = DiplomacyService.day(level);
        // ---- page 1: the player's cities
        MutableComponent p1 = Component.translatable("rebuildrome.chronicle.book.title").withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_RED)
                .append(Component.literal("\n"))
                .append(Component.translatable("rebuildrome.chronicle.book.day", today + 1).withStyle(ChatFormatting.GRAY))
                .append(Component.literal("\n"))
                .append(io.github.iixtapout.rebuildrome.empire.OfficeService.officeTier(player)
                        .<Component>map(t -> Component.translatable("rebuildrome.chronicle.book.office", Component.translatable(t.officeKey()))
                                .withStyle(ChatFormatting.GOLD)).orElse(Component.empty()))
                .append(Component.literal("\n\n"));
        int cities = 0;
        for (var c : Integrations.colonies().colonies(level)) {
            if (!Integrations.colonies().isMember(level, c.id(), player)) continue;
            cities++;
            var tier = CityTierService.tierOf(level, c);
            int prestige = MonumentService.bonus(level, c.id(), Bonus.PRESTIGE);
            p1.append(Component.literal(c.name()).withStyle(ChatFormatting.BOLD)).append(Component.literal("\n"))
                    .append(tier.<Component>map(t -> Component.translatable(t.translationKey())).orElse(Component.empty()))
                    .append(Component.literal("\n"))
                    .append(Component.translatable("rebuildrome.chronicle.book.city", c.stats().citizens(),
                            EmpireState.get(level).army(c.id()).size(), prestige, MonumentState.get(level).built(c.id()).size()))
                    .append(Component.literal("\n\n"));
        }
        if (cities == 0) p1.append(Component.translatable("rebuildrome.chronicle.book.no_city").withStyle(ChatFormatting.GRAY));
        pages.add(p1);
        // ---- realms
        var pf = DiplomacyService.playerFaction(player);
        var realms = SettlementManager.get(level).all().stream().sorted(Comparator.comparing(SettlementState::name)).toList();
        for (int i = 0; i < realms.size(); i += REALMS_PER_PAGE) {
            MutableComponent p = Component.translatable("rebuildrome.chronicle.book.realms").withStyle(ChatFormatting.BOLD).append(Component.literal("\n\n"));
            for (SettlementState s : realms.subList(i, Math.min(realms.size(), i + REALMS_PER_PAGE))) {
                boolean own = pf.isPresent() && pf.get().equals(s.factionId());
                Relation rel = pf.isPresent() && s.factionId() != null ? DiplomacyState.get(level).relation(pf.get(), s.factionId()) : Relation.NEUTRAL;
                String status = own ? "province" : rel.status().name().toLowerCase(java.util.Locale.ROOT);
                p.append(Component.literal(s.name()).withStyle(ChatFormatting.BOLD)).append(Component.literal(" "))
                        .append(Component.translatable("rebuildrome.culture." + s.culture()).withStyle(ChatFormatting.GRAY))
                        .append(Component.literal("\n "))
                        .append(Component.translatable("rebuildrome.map.status." + status).withStyle(color(status)))
                        .append(Component.literal(" · " + rel.reputation() + "\n"));
            }
            pages.add(p);
        }
        // ---- requests of the settlements
        var quests = io.github.iixtapout.rebuildrome.quest.QuestState.get(level).all().values().stream().toList();
        for (int i = 0; i < quests.size(); i += 3) {
            MutableComponent p = Component.translatable("rebuildrome.chronicle.book.quests").withStyle(ChatFormatting.BOLD).append(Component.literal("\n\n"));
            for (var q : quests.subList(i, Math.min(quests.size(), i + 3))) {
                var s = SettlementManager.get(level).get(q.settlement());
                if (s.isEmpty()) continue;
                p.append(Component.literal(s.get().name()).withStyle(ChatFormatting.BOLD)).append(Component.literal("\n"))
                        .append(io.github.iixtapout.rebuildrome.quest.QuestService.describe(level, q)).append(Component.literal("\n\n"));
            }
            pages.add(p);
        }
        // ---- chronicle
        var entries = DiplomacyState.get(level).chronicle();
        if (entries.isEmpty()) {
            pages.add(Component.translatable("rebuildrome.chronicle.book.empty").withStyle(ChatFormatting.GRAY));
        }
        for (int i = 0; i < entries.size(); i += ENTRIES_PER_PAGE) {
            MutableComponent p = Component.empty();
            for (var e : entries.subList(i, Math.min(entries.size(), i + ENTRIES_PER_PAGE))) {
                p.append(Component.translatable("rebuildrome.realms.day", e.day() + 1).withStyle(ChatFormatting.DARK_RED))
                        .append(Component.literal("\n"))
                        .append(ChronicleText.line(e.key(), e.args()))
                        .append(Component.literal("\n\n"));
            }
            pages.add(p);
        }
        return pages;
    }

    private static ChatFormatting color(String status) {
        return switch (status) {
            case "war" -> ChatFormatting.RED;
            case "hostile" -> ChatFormatting.GOLD;
            case "trade" -> ChatFormatting.DARK_GREEN;
            case "alliance" -> ChatFormatting.BLUE;
            case "province" -> ChatFormatting.DARK_PURPLE;
            default -> ChatFormatting.GRAY;
        };
    }
}
