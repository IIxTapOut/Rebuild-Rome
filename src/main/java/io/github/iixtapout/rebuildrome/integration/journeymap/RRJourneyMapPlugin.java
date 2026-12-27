package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;

/** Found by JourneyMap through the annotation; keeps the client API for {@link JourneyMapWaypoints}. */
@JourneyMapPlugin(apiVersion = "2.0.0")
public final class RRJourneyMapPlugin implements IClientPlugin {
    static IClientAPI api;

    @Override
    public void initialize(IClientAPI jmClientApi) {
        api = jmClientApi;
        RebuildRome.LOGGER.info("JourneyMap plugin ready");
        JourneyMapWaypoints.hook();
        JourneyMapRoads.listen();
    }

    @Override
    public String getModId() {
        return RebuildRome.MOD_ID;
    }
}
