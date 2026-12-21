package io.github.iixtapout.rebuildrome.military.recruit;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.function.Predicate;

/**
 * Annona – rations for the legion: soldiers carrying less than {@link #MIN_FOOD} food get some from their colony's
 * warehouse (Recruits then eat from their own pack). Without food in the warehouse the owner is told the legion hungers.
 */
public final class Annona {
    static final int MIN_FOOD = 2, RATION = 3;
    private static final Predicate<ItemStack> FOOD = s -> s.has(DataComponents.FOOD);

    private Annona() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        int interval = RRConfig.ARMY_RATION_MINUTES.get() * 1200;
        if (event.getServer().getTickCount() % interval != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) supply(level);
    }

    /** Hands out rations in this level now; returns the number of soldiers fed. */
    public static int supply(ServerLevel level) {
        int fed = 0;
        EmpireState empire = EmpireState.get(level);
        for (int colony : empire.colonyIds()) {
            boolean hungry = false;
            for (var id : empire.army(colony)) {
                if (!(level.getEntity(id) instanceof Mob soldier) || !soldier.isAlive()) continue;
                if (Integrations.units().foodCount(soldier) >= MIN_FOOD) continue;
                int ration_n = io.github.iixtapout.rebuildrome.monument.MonumentRules.reduce(RATION, io.github.iixtapout.rebuildrome.monument.MonumentService
                        .bonus(level, colony, io.github.iixtapout.rebuildrome.monument.Bonus.RATION_SAVING));
                ItemStack ration = Integrations.colonies().takeMatching(level, colony, FOOD, ration_n);
                if (ration.isEmpty()) { hungry = true; continue; }
                if (Integrations.units().giveItem(soldier, ration)) fed++;
                else Integrations.colonies().putInStorage(level, colony, ration); // pack full: back to the warehouse
            }
            if (hungry) {
                RebuildRome.LOGGER.info("Annona: colony {} has no food for its soldiers", colony);
                for (var p : level.players())
                    if (Integrations.colonies().isMember(level, colony, p))
                        p.displayClientMessage(Component.translatable("rebuildrome.annona.hungry").withStyle(ChatFormatting.RED), false);
            }
        }
        return fed;
    }
}
