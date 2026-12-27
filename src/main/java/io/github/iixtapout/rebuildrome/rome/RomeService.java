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
    private static final int SEEN = 2600;
    private static ServerBossEvent bar;
    /** The most that has been shown: land that is put away while the player is elsewhere is no step back. */
    private static float most;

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
            if (bar != null) {
                bar.removeAllPlayers();
                if (rome != null && rome.phase == Phase.STANDING) for (ServerPlayer p : level.players()) {
                    double dx = rome.site.getX() - p.getX(), dz = rome.site.getZ() - p.getZ();
                    p.sendSystemMessage(Component.translatable("rebuildrome.rome.stands", (int) Math.round(Math.hypot(dx, dz) / 10) * 10, io.github.iixtapout.rebuildrome.city.CitySites.side(dx, dz)).withStyle(net.minecraft.ChatFormatting.GOLD));
                    level.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.RECORDS, 1.2f, 0.8f);
                }
            }
            bar = null;
            most = 0;
            return;
        }
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        float done = most = Math.max(most, (float) Math.max(0, Math.min(1, CapitalService.progress(level, rome))));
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

    public static void onServerStopped(ServerStoppedEvent event) { bar = null; most = 0; }
}
