package io.github.iixtapout.rebuildrome.senate;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Task;
import io.github.iixtapout.rebuildrome.senate.SenateState.Job;
import io.github.iixtapout.rebuildrome.senate.SenateState.Member;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** How the story begins: a tribune before the gates of Rome is sent to found a city, and gets what he needs for it. */
public final class RomeWelcome {
    private RomeWelcome() {}

    private static final String GREETED = "rebuildrome_greeted";
    /** Men that go along with a founder. */
    private static final int ESCORT = 4, ESCORT_DAYS = 10;

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.server.overworld();
        Capital rome = CapitalService.rome(level);
        if (!SenateService.on(level) || rome == null || p.getPersistentData().getBoolean(GREETED)) return;
        p.getPersistentData().putBoolean(GREETED, true);
        double far = Math.hypot(p.getX() - rome.site.getX(), p.getZ() - rome.site.getZ());
        if (far < 700) {
            SenateService.title(p, Component.translatable("rebuildrome.senate.welcome.title"), Component.translatable("rebuildrome.senate.welcome.sub"));
            p.sendSystemMessage(Component.translatable("rebuildrome.senate.welcome", rome.ruler).withStyle(ChatFormatting.GOLD));
        } else p.sendSystemMessage(Component.translatable("rebuildrome.senate.summons", (int) Math.round(far / 50) * 50,
                Component.translatable("rebuildrome.direction." + DiplomacyService.compass(rome.site.getX() - p.getBlockX(), rome.site.getZ() - p.getBlockZ()))).withStyle(ChatFormatting.GOLD));
        rome.told = true;
    }

    /** Before the consuls for the first time. */
    static void first(ServerPlayer p, Member m) {
        m.met = true;
        boolean city = SenateService.tier(p) >= 0;
        if (!city && !m.equipped && RRConfig.SENATE_OUTFIT.get()) {
            m.equipped = true;
            give(p, new ItemStack(RRRegistries.GROMA_ITEM.get()));
            for (String id : new String[]{"structurize:sceptergold", "minecolonies:supplycampdeployer"})
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).filter(i -> p.getInventory().countItem(i) == 0).ifPresent(i -> give(p, new ItemStack(i)));
            give(p, new ItemStack(Items.BREAD, 24));
            give(p, new ItemStack(Items.TORCH, 32));
            give(p, new ItemStack(RRRegistries.DENARIUS.get(), Math.max(1, Pace.reward(30))));
            if (SenateService.lend(p, m, ESCORT) > 0) m.loan.until = DiplomacyService.day(p.serverLevel()) + ESCORT_DAYS;
        }
        m.jobs.removeIf(j -> j.kind == Task.FOUND);
        if (!city) {
            Job j = new Job(++m.lastJob, Task.FOUND, "", 1, Task.FOUND.standing, Task.FOUND.pay, Party.POPULARES, -1);
            j.taken = true;
            m.jobs.add(j);
            p.sendSystemMessage(Component.translatable("rebuildrome.senate.charter").withStyle(ChatFormatting.GOLD));
        } else p.sendSystemMessage(Component.translatable("rebuildrome.senate.charter_late").withStyle(ChatFormatting.GOLD));
        SenateState.get(p.serverLevel()).setDirty();
    }

    private static void give(ServerPlayer p, ItemStack s) { p.getInventory().placeItemBackInInventory(s); }
}
