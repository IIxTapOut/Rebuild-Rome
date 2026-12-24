package io.github.iixtapout.rebuildrome.integration.journeymap;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.client.MapMarkers;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.PolygonOverlay;
import journeymap.api.v2.client.model.MapPolygon;
import journeymap.api.v2.client.model.ShapeProperties;
import journeymap.api.v2.client.model.TextProperties;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * The realms on JourneyMap's big map: soft patches of colour with a name, over unexplored land too. Three layers, one within the other,
 * so that the colour fades towards the border: nobody knows it exactly. The small map stays clear.
 */
final class JourneyMapRealms {
    private JourneyMapRealms() {}

    private static final double[] LAYERS = {1.0, 0.85, 0.68};
    private static final List<PolygonOverlay> SHOWN = new ArrayList<>();
    private static List<MapMarkers.Realm> drawn = List.of();

    static void redraw(List<MapMarkers.Realm> realms) {
        var api = RRJourneyMapPlugin.api;
        if (api == null || realms.equals(drawn)) return;
        SHOWN.forEach(api::remove);
        SHOWN.clear();
        try {
            for (MapMarkers.Realm r : realms) {
                ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(r.dim()));
                String name = I18n.get("rebuildrome.realm." + r.culture());
                for (int k = 0; k < LAYERS.length; k++) {
                    List<BlockPos> line = new ArrayList<>();
                    for (int i = 0; i < r.xs().size(); i++)
                        line.add(new BlockPos((int) (r.x() + (r.xs().get(i) - r.x()) * LAYERS[k]), 64, (int) (r.z() + (r.zs().get(i) - r.z()) * LAYERS[k])));
                    boolean rim = k == 0, middle = k == LAYERS.length - 1;
                    PolygonOverlay o = new PolygonOverlay(RebuildRome.MOD_ID, dim, new ShapeProperties().setFillColor(r.color()).setFillOpacity(0.13f)
                            .setStrokeColor(r.color()).setStrokeOpacity(rim ? 0.55f : 0f).setStrokeWidth(rim ? 1.5f : 0.1f), new MapPolygon(line));
                    o.setOverlayGroupName("realms").setActiveUIs(Context.UI.Fullscreen).setDisplayOrder(k);
                    if (middle) o.setLabel(name).setTextProperties(new TextProperties().setColor(0xFFFFFF).setOpacity(1f).setBackgroundColor(0x101010).setBackgroundOpacity(0.55f)
                            .setScale(1.6f).setFontShadow(true).setActiveUIs(Context.UI.Fullscreen));
                    api.show(o);
                    SHOWN.add(o);
                }
            }
            drawn = realms;
            RebuildRome.LOGGER.info("JourneyMap: {} realms", realms.size());
        } catch (Throwable t) {
            RebuildRome.LOGGER.warn("JourneyMap realms failed: {}", t.toString());
        }
    }
}
