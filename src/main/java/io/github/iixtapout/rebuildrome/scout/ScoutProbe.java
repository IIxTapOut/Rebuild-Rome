package io.github.iixtapout.rebuildrome.scout;

import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Tests and pictures: the scout is back at once. */
public final class ScoutProbe {
    private ScoutProbe() {}

    public static void home(ServerLevel level, SettlementState s, ServerPlayer p, boolean caught) {
        ScoutState st = ScoutState.get(level);
        st.missions.removeIf(m -> m.town().equals(s.id()));
        ScoutService.back(level, st, s, p, caught);
    }
}
