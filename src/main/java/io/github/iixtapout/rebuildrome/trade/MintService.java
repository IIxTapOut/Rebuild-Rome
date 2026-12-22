package io.github.iixtapout.rebuildrome.trade;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.Bonus;
import io.github.iixtapout.rebuildrome.monument.MonumentService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The city's own mint: every morning it turns gold from the warehouse into denarii (docs/systeme/balance.md). */
public final class MintService {
    private MintService() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 70) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            MonumentState st = MonumentState.get(level);
            long day = level.getDayTime() / 24000L;
            if (st.lastMintDay() == day) continue;
            boolean first = st.lastMintDay() < 0;
            st.setLastMintDay(day);
            if (first) continue;                                       // not already on the day the mod is installed
            for (var c : Integrations.colonies().colonies(level)) {
                strike(level, c.id());
                double lessons = best(level, c.id(), "train_builders");
                if (lessons > 0) Integrations.colonies().trainBuilders(level, c.id(), lessons);
            }
        }
    }

    /** The highest value of a skill among the members of the colony who are online. */
    private static double best(ServerLevel level, int colony, String effect) {
        double v = 0;
        for (var p : level.players()) if (Integrations.colonies().isMember(level, colony, p)) v = Math.max(v, io.github.iixtapout.rebuildrome.skill.SkillService.value(p, effect));
        return v;
    }

    /** One day's work; returns the denarii that went into the warehouse. */
    public static int strike(ServerLevel level, int colony) {
        int capacity = MintRules.capacity(MonumentService.bonus(level, colony, Bonus.MINT), EmpireState.get(level).tierOrder(colony));
        if (capacity == 0) return 0;
        var colonies = Integrations.colonies();
        int gold = MintRules.gold(capacity, colonies.countInStorage(level, colony, Items.GOLD_INGOT)), coins = 0;
        for (int i = 0; i < gold; i++) {
            int in = colonies.putInStorage(level, colony, new ItemStack(RRRegistries.DENARIUS.get(), MintRules.COINS));
            coins += in;
            if (in > 0) colonies.takeFromStorage(level, colony, Items.GOLD_INGOT, 1);
            if (in < MintRules.COINS) break;                           // the warehouse is full
        }
        int extra = (int) Math.round(coins * best(level, colony, "mint"));   // the owner's skill gets more out of the same gold
        if (extra > 0) coins += colonies.putInStorage(level, colony, new ItemStack(RRRegistries.DENARIUS.get(), extra));
        if (coins > 0) for (var p : level.players()) if (colonies.isMember(level, colony, p))
            p.sendSystemMessage(Component.translatable("rebuildrome.mint.struck", coins, (coins + MintRules.COINS - 1) / MintRules.COINS).withStyle(ChatFormatting.GOLD));
        return coins;
    }
}
