package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.LevelEvent;

/** A new world begins before the gates of Rome: the place of the city is looked for while the world is made (docs/systeme/rom.md). */
public final class RomeStart {
    private RomeStart() {}

    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getServer() instanceof GameTestServer) return;
        if (!RRConfig.SETTLEMENTS_ENABLED.get() || !RRConfig.CAPITALS.get() || !RRConfig.ROME.get() || !RRConfig.ROME_START.get()) return;
        try {
            int[] at = CapitalService.home(level, level.getChunkSource().randomState().sampler().findSpawnPosition());
            if (at == null) return;                                             // no land for Rome near here: an ordinary start
            event.getSettings().setSpawn(new BlockPos(at[0], at[1], at[2]), new int[]{180, -90, 0, 90}[at[3]]);
            event.setCanceled(true);
        } catch (RuntimeException e) {
            RebuildRome.LOGGER.error("[Rome] no start before its gates", e);
        }
    }

    /** The game lets everybody look south at first, whatever has been asked for: whoever comes for the first time shall see the gate before him, not behind him. */
    public static void onFirstLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) || p.level().dimension() != Level.OVERWORLD) return;
        if (p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME)) > 0 || !p.blockPosition().closerThan(p.serverLevel().getSharedSpawnPos(), 40)) return;
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.serverLevel().getSharedSpawnAngle(), 0);
    }
}
