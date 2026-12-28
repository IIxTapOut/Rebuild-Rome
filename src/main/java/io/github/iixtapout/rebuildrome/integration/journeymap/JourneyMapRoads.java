package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.MapMarkers;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.PolygonOverlay;
import journeymap.api.v2.client.model.MapPolygon;
import journeymap.api.v2.client.model.ShapeProperties;
import journeymap.api.v2.common.event.ClientEventRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * The roads one knows of as lines on JourneyMap's big map, over unexplored land too: that way one sees which road leads where. Lines are narrow
 * surfaces; as wide as they are drawn on the screen, so that they are laid anew when the map is zoomed.
 */
final class JourneyMapRoads {
    private JourneyMapRoads() {}

    private static final List<PolygonOverlay> SHOWN = new ArrayList<>();
    private static List<MapMarkers.Road> drawn = List.of();
    /** Half the width of a line in blocks. */
    private static double half = 8;
    private static double shownHalf, seen;

    static void listen() {
        ClientEventRegistry.DISPLAY_UPDATE_EVENT.subscribe(RebuildRome.MOD_ID, e -> {
            if (e.uiState.ui != Context.UI.Fullscreen || !e.uiState.active || e.uiState.blockSize <= 0) return;
            if (e.uiState.blockSize != seen) RebuildRome.LOGGER.debug("JourneyMap: {} pixels for a block", seen = e.uiState.blockSize);
            JourneyMapLands.zoomed(e.uiState.blockSize);
            double wide = Math.max(2.5, 2.4 / e.uiState.blockSize);
            if (wide > half * 1.3 || wide < half / 1.3) { half = wide; redraw(MapMarkers.roads()); }
        });
    }

    static void redraw(List<MapMarkers.Road> roads) {
        var api = RRJourneyMapPlugin.api;
        if (api == null || roads.equals(drawn) && half == shownHalf) return;
        SHOWN.forEach(api::remove);
        SHOWN.clear();
        try {
            for (MapMarkers.Road r : roads) {
                List<BlockPos> band = band(r.xz(), half);
                if (band.size() < 4) continue;
                boolean paved = !r.style().equalsIgnoreCase("track");
                PolygonOverlay o = new PolygonOverlay(RebuildRome.MOD_ID, ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(r.dim())),
                        new ShapeProperties().setFillColor(paved ? 0xF6E2B0 : 0xD8A064).setFillOpacity(half > 4 ? 0.95f : 0.4f).setStrokeColor(0x2A1E12).setStrokeOpacity(0.75f).setStrokeWidth(1),
                        new MapPolygon(band));
                o.setOverlayGroupName("roads").setActiveUIs(Context.UI.Fullscreen).setDisplayOrder(10);
                api.show(o);
                SHOWN.add(o);
            }
            drawn = roads;
            shownHalf = half;
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("JourneyMap roads failed: {}", t.toString());
        }
    }

    /** Outline of a line: up along its left side and back along its right one. Points closer together than it is wide are left out. */
    private static List<BlockPos> band(List<Integer> xz, double half) {
        List<double[]> p = new ArrayList<>();
        for (int i = 0; i + 1 < xz.size(); i += 2) {
            double[] q = {xz.get(i), xz.get(i + 1)};
            boolean last = i + 3 >= xz.size();
            if (p.isEmpty() || last || Math.hypot(q[0] - p.getLast()[0], q[1] - p.getLast()[1]) > 3 * half) p.add(q);
        }
        List<BlockPos> left = new ArrayList<>(), right = new ArrayList<>();
        for (int i = 0; i < p.size(); i++) {
            double[] a = p.get(Math.max(0, i - 1)), b = p.get(Math.min(p.size() - 1, i + 1)), q = p.get(i);
            double dx = b[0] - a[0], dz = b[1] - a[1], l = Math.hypot(dx, dz);
            if (l < 0.5) continue;
            left.add(BlockPos.containing(q[0] - dz / l * half, 64, q[1] + dx / l * half));
            right.addFirst(BlockPos.containing(q[0] + dz / l * half, 64, q[1] - dx / l * half));
        }
        left.addAll(right);
        return left;
    }
}
