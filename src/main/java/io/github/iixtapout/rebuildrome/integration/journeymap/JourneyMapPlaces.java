package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.MapMarkers;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.model.MapImage;
import journeymap.api.v2.client.model.TextProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Towns, villages, camps, tombs and armies as symbols on both maps, with their names on the big one, whatever is set for waypoints. */
final class JourneyMapPlaces {
    private JourneyMapPlaces() {}

    private static final int TEXTURE = 72;
    private static final List<MarkerOverlay> SHOWN = new ArrayList<>();
    private static List<MapMarkers.Marker> drawn = List.of();

    static void redraw(List<MapMarkers.Marker> markers) {
        var api = RRJourneyMapPlugin.api;
        if (api == null || markers.equals(drawn)) return;
        SHOWN.forEach(api::remove);
        SHOWN.clear();
        try {
            for (MapMarkers.Marker m : markers) {
                String symbol = m.symbol();
                boolean great = symbol.equals("rome") || symbol.equals("capital") || symbol.equals("own");
                double size = great ? 26 : 20;
                MapImage icon = new MapImage(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/map/" + symbol + ".png"), TEXTURE, TEXTURE)
                        .setDisplayWidth(size).setDisplayHeight(size).setColor(m.color()).setOpacity(1).centerAnchors();
                MarkerOverlay o = new MarkerOverlay(RebuildRome.MOD_ID, new BlockPos(m.x(), m.y(), m.z()), icon);
                o.setDimension(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(m.dim()))).setOverlayGroupName("places").setLabel(m.label()).setTitle(m.label())
                        .setActiveUIs(Context.UI.Fullscreen, Context.UI.Minimap).setDisplayOrder(great ? 60 : 50)
                        .setTextProperties(new TextProperties().setColor(0xFFFFFF).setOpacity(1).setBackgroundColor(0x101010).setBackgroundOpacity(0.6f).setScale(great ? 1.2f : 1).setFontShadow(true)
                                .setOffsetY((int) size / 2 + 7).setActiveUIs(Context.UI.Fullscreen));
                api.show(o);
                SHOWN.add(o);
            }
            drawn = List.copyOf(markers);
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("JourneyMap places failed: {}", t.toString());
        }
    }
}
