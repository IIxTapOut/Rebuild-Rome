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
}
