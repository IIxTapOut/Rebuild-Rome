package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.MapMarkers;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Settlements as JourneyMap waypoints (not saved to disk; recreated from the server list), coloured by status. */
public final class JourneyMapWaypoints {
    private static boolean hooked;

    private JourneyMapWaypoints() {}

    public static void hook() {
        if (hooked || RRJourneyMapPlugin.api == null) return;
        hooked = true;
        MapMarkers.listen(JourneyMapWaypoints::redraw);
        MapMarkers.listen(m -> JourneyMapRealms.redraw(MapMarkers.realms()));
    }

    private static void redraw(List<MapMarkers.Marker> markers) {
        var api = RRJourneyMapPlugin.api;
        if (api == null) return;
        try {
            api.removeAllWaypoints(RebuildRome.MOD_ID);
            for (MapMarkers.Marker m : markers) {
                ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(m.dim()));
                String label = m.name() + " · " + I18n.get("rebuildrome.culture." + m.culture()) + " · "
                        + I18n.get("rebuildrome.map.status." + m.status().toLowerCase(java.util.Locale.ROOT));
                Waypoint w = WaypointFactory.createClientWaypoint(RebuildRome.MOD_ID, new BlockPos(m.x(), m.y(), m.z()), label, dim, false);
                w.setColor(m.color());
                w.setLabelColor(m.color());
                w.setBeaconColor(m.color());
                w.setShowBeacon(false);
                api.addWaypoint(RebuildRome.MOD_ID, w);
            }
            RebuildRome.LOGGER.info("JourneyMap: {} settlement waypoints", markers.size());
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("JourneyMap waypoints failed: {}", t.toString());
        }
    }
}
