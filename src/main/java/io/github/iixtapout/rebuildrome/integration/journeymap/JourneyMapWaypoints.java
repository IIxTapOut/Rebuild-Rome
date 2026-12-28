package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.MapMarkers;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Places not too far away as JourneyMap waypoints in the world (not saved to disk; recreated from the server list), coloured by status. */
public final class JourneyMapWaypoints {
    private static boolean hooked;
    /** Blocks from which on a village is no longer marked in the world itself. */
    private static final int NEAR = 1200;

    private JourneyMapWaypoints() {}

    public static void hook() {
        if (hooked || RRJourneyMapPlugin.api == null) return;
        hooked = true;
        MapMarkers.listen(JourneyMapWaypoints::redraw);
        MapMarkers.listen(JourneyMapPlaces::redraw);
        MapMarkers.listen(m -> JourneyMapRealms.redraw(MapMarkers.realms()));
        MapMarkers.listen(m -> JourneyMapRoads.redraw(MapMarkers.roads()));
        MapMarkers.listen(m -> JourneyMapLands.redraw(MapMarkers.mare()));
    }

    private static void redraw(List<MapMarkers.Marker> markers) {
        var api = RRJourneyMapPlugin.api;
        if (api == null) return;
        try {
            api.removeAllWaypoints(RebuildRome.MOD_ID);
            var me = net.minecraft.client.Minecraft.getInstance().player;
            for (MapMarkers.Marker m : markers) {
                if (!m.important() && (me == null || Math.hypot(me.getX() - m.x(), me.getZ() - m.z()) > NEAR)) continue;
                ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(m.dim()));
                Waypoint w = WaypointFactory.createClientWaypoint(RebuildRome.MOD_ID, new BlockPos(m.x(), m.y(), m.z()), m.label(), dim, false);
                w.setColor(m.color());
                w.setLabelColor(m.color());
                w.setBeaconColor(m.color());
                w.setShowBeacon(false);
                w.setShowOnMap(false);                                    // there the symbols of JourneyMapPlaces show the way
                api.addWaypoint(RebuildRome.MOD_ID, w);
            }
            RebuildRome.LOGGER.info("JourneyMap: {} settlement waypoints", markers.size());
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("JourneyMap waypoints failed: {}", t.toString());
        }
    }
}
