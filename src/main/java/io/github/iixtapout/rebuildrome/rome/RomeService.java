package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Phase;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Rome as a place one comes to (docs/systeme/rom.md): how far its building has got. */
public final class RomeService {
    private RomeService() {}

    /** Within so many blocks of the city one sees how far it has got. */
    private static final int SEEN = 650;
    private static ServerBossEvent bar;

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 9) return;
        ServerLevel level = event.getServer().overworld();
        if (level.players().isEmpty()) return;
        if (event.getServer().getTickCount() % 100 == 9) {
            io.github.iixtapout.rebuildrome.senate.SenateService.watch(level);
            io.github.iixtapout.rebuildrome.domus.DomusService.tend(level);
        }
        Capital rome = CapitalService.rome(level);
        if (rome == null || rome.phase != Phase.BUILDING) {
            if (bar != null) bar.removeAllPlayers();
            bar = null;
            return;
        }
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        float done = (float) Math.max(0, Math.min(1, CapitalService.progress(level, rome)));
        bar.setProgress(done);
        bar.setName(Component.translatable("rebuildrome.rome.building", Math.round(done * 100)));
        for (ServerPlayer p : level.players()) {
            if (Math.hypot(p.getX() - rome.site.getX(), p.getZ() - rome.site.getZ()) < SEEN) bar.addPlayer(p);
            else bar.removePlayer(p);
        }
    }

    /** So far from its walls a player's city must stay. */
    private static final int COUNTRY = 220;

    public static boolean tooNear(ServerLevel level, net.minecraft.core.BlockPos at) {
        Capital rome = level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? CapitalService.rome(level) : null;
        return rome != null && rome.definition() != null && Math.hypot(at.getX() - rome.site.getX(), at.getZ() - rome.site.getZ()) < rome.definition().radius() + COUNTRY;
    }

    public static void refuse(ServerPlayer p) {
        p.displayClientMessage(Component.translatable("rebuildrome.senate.too_near", COUNTRY).withStyle(net.minecraft.ChatFormatting.RED), true);
    }

    /** No town hall before the walls of Rome, unless the city is there already (Rome comes into an old world). */
    public static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getLevel() instanceof ServerLevel level)) return;
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).toString();
        if (!id.equals("minecolonies:blockhuttownhall") || !tooNear(level, event.getPos())) return;
        if (io.github.iixtapout.rebuildrome.integration.Integrations.colonies().colonyAt(level, event.getPos()).isPresent()) return;
        event.setCanceled(true);
        refuse(p);
    }

    public static void onServerStopped(ServerStoppedEvent event) { bar = null; }
}
