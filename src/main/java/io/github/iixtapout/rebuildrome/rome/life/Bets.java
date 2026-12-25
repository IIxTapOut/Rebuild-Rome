package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.arena.ArenaRules;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The bookmaker of the shows: takes bets until it begins, pays when it is decided. */
public final class Bets {
    private Bets() {}

    /** @param odds what a denarius brings, in tenths */
    public record Runner(Component name, int odds, int colour) {}

    private record Bet(int runner, int stake) {}

    private static Show show;
    private static Component title;
    private static List<Runner> runners = List.of();
    private static long until;
    private static final Map<UUID, Bet> BETS = new HashMap<>();

    static void open(Show s, Component what, List<Runner> who, int ticks) {
        if (show != null) cancel(show);
        show = s;
        title = what;
        runners = who;
        until = s.level.getGameTime() + ticks;
        s.tell(Component.translatable("rebuildrome.rome.bet.open", what).withStyle(ChatFormatting.YELLOW).append(" ").append(button("rebuildrome.rome.bet.button", "/rom wetten")));
    }

    static Component button(String key, String command) {
        return Component.translatable(key).withStyle(st -> st.withColor(ChatFormatting.GOLD).withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    static boolean open() { return show != null && show.level.getGameTime() < until; }

    /** What the player sees when he asks for the book; empty when nothing is offered. */
    static CompoundTag tag(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        if (!open()) return t;
        t.putString("title", Component.Serializer.toJson(title, p.registryAccess()));
        t.putInt("ticks", (int) (until - show.level.getGameTime()));
        t.putInt("denarii", p.getAbilities().instabuild ? 9999 : p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        Bet b = BETS.get(p.getUUID());
        t.putInt("on", b == null ? -1 : b.runner);
        t.putInt("stake", b == null ? 0 : b.stake);
        t.putBoolean("races", show instanceof CircusShow);
        t.putInt("stable", RomeDaysState.get(p.serverLevel()).guest(p.getUUID()).stable);
        ListTag l = new ListTag();
        for (Runner r : runners) {
            CompoundTag c = new CompoundTag();
            c.putString("name", Component.Serializer.toJson(r.name, p.registryAccess()));
            c.putInt("odds", r.odds);
            c.putInt("colour", r.colour);
            l.add(c);
        }
        t.put("runners", l);
        return t;
    }

    static boolean place(ServerPlayer p, int runner, int stake) {
        if (!open() || runner < 0 || runner >= runners.size() || BETS.containsKey(p.getUUID()) || java.util.Arrays.stream(ArenaRules.STAKES).noneMatch(s -> s == stake)) return false;
        var coin = RRRegistries.DENARIUS.get();
        if (!p.getAbilities().instabuild) {
            if (p.getInventory().countItem(coin) < stake) { p.displayClientMessage(Component.translatable("rebuildrome.arena.no_money").withStyle(ChatFormatting.RED), true); return false; }
            p.getInventory().clearOrCountMatchingItems(s -> s.is(coin), stake, p.inventoryMenu.getCraftSlots());
        }
        BETS.put(p.getUUID(), new Bet(runner, stake));
        p.displayClientMessage(Component.translatable("rebuildrome.rome.bet.placed", stake, runners.get(runner).name).withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    static void settle(Show s, int winner) {
        if (show != s) return;
        BETS.forEach((id, b) -> {
            ServerPlayer p = s.level.getServer().getPlayerList().getPlayer(id);
            if (p == null) return;
            if (b.runner != winner) { p.sendSystemMessage(Component.translatable("rebuildrome.rome.bet.lost", b.stake).withStyle(ChatFormatting.RED)); return; }
            int gain = ArenaRules.payout(b.stake, runners.get(winner).odds);
            give(p, gain);
            p.sendSystemMessage(Component.translatable("rebuildrome.rome.bet.won", runners.get(winner).name, gain).withStyle(ChatFormatting.GOLD));
        });
        BETS.clear();
        show = null;
    }

    /** Nothing has come of it: everybody gets his money back. */
    static void cancel(Show s) {
        if (show != s) return;
        BETS.forEach((id, b) -> { ServerPlayer p = s.level.getServer().getPlayerList().getPlayer(id); if (p != null) give(p, b.stake); });
        BETS.clear();
        show = null;
    }

    static void give(ServerPlayer p, int denarii) {
        for (int left = denarii; left > 0; left -= 64) p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left)));
    }
}
